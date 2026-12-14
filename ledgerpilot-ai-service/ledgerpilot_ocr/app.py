"""Authenticated loopback document processor. No database or outbound OCR service."""
import asyncio
import hashlib
import hmac
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
from contextlib import asynccontextmanager
from pathlib import Path
from uuid import UUID

from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import JSONResponse
from starlette.concurrency import run_in_threadpool
from .containment import run_worker, containment_available

MAX_BYTES = 10 * 1024 * 1024
MEDIA = {"image/png": ".png", "image/jpeg": ".jpg", "application/pdf": ".pdf"}
gate = asyncio.Lock()
nonces: dict[str, float] = {}


def secret() -> bytes:
    value = os.environ.get("AI_SERVICE_SHARED_SECRET", "").encode()
    if len(value) < 32:
        raise RuntimeError("AI_SERVICE_SHARED_SECRET must contain at least 32 bytes")
    return value


@asynccontextmanager
async def lifespan(app):
    secret()
    yield


app = FastAPI(title="LedgerPilot local OCR", docs_url=None, redoc_url=None, openapi_url=None, lifespan=lifespan)


def scanner_command(path: Path) -> list[str]:
    configured = os.environ.get("DOCUMENT_SCANNER_PATH")
    if os.name == "nt":
        executable = configured or str(Path(os.environ.get("ProgramFiles", r"C:\Program Files")) / "Windows Defender" / "MpCmdRun.exe")
        if not Path(executable).is_file():
            raise FileNotFoundError("Scanner unavailable")
        return [executable, "-Scan", "-ScanType", "3", "-File", str(path), "-DisableRemediation"]
    executable = configured or shutil.which("clamscan")
    if not executable:
        raise FileNotFoundError("Scanner unavailable")
    return [executable, "--no-summary", str(path)]


def process_file(data: bytes, media: str) -> dict:
    with tempfile.TemporaryDirectory(prefix="ledgerpilot-quarantine-") as temporary:
        path = Path(temporary) / ("source" + MEDIA[media])
        path.write_bytes(data)
        try:
            scan = subprocess.run(scanner_command(path), capture_output=True, timeout=45,
                                  creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        except (OSError, subprocess.TimeoutExpired):
            return {"ok": False, "code": "SCANNER_UNAVAILABLE", "retryable": True, "safe": False}
        if scan.returncode != 0:
            # Non-zero is never clean, including engine/signature/permission failures.
            if os.name == "nt" and scan.returncode == 2:
                # Defender's 2 also includes scan errors, so do not claim a malware verdict.
                return {"ok": False, "code": "SCAN_NOT_CLEARED", "retryable": True, "safe": False}
            infected = os.name != "nt" and scan.returncode == 1
            return {"ok": False, "code": "SCAN_REJECTED" if infected else "SCANNER_UNAVAILABLE", "retryable": not infected, "safe": False}
        try:
            child = run_worker([sys.executable, "-m", "ledgerpilot_ocr.worker", str(path), media], timeout=120)
            if child.returncode != 0 or len(child.stdout) > 2 * 1024 * 1024:
                raise ValueError("Worker response limit")
            response = json.loads(child.stdout)
            if not isinstance(response, dict) or "ok" not in response:
                raise ValueError("Worker response invalid")
            return response
        except (OSError, ValueError, subprocess.TimeoutExpired):
            return {"ok": False, "code": "PROCESSOR_TIMEOUT_OR_FAILURE", "retryable": True, "safe": False}


@app.get("/health")
def health():
    try:
        scanner_command(Path("health-check"))
        scanner = True
    except FileNotFoundError:
        scanner = False
    contained = containment_available()
    return {"status": "UP" if scanner and contained else "DEGRADED", "localOnly": True, "scannerConfigured": scanner,
            "workerResourceContainment": contained, "workerIdentityIsolation": False, "workerNetworkIsolation": False,
            "provider": "rapidocr-onnxruntime-1.4.4"}


@app.post("/internal/v1/extract")
async def extract(request: Request):
    headers = request.headers
    try:
        timestamp = headers["x-ocr-timestamp"]
        nonce = str(UUID(headers["x-ocr-nonce"]))
        tenant = str(UUID(headers["x-tenant-id"]))
        document = str(UUID(headers["x-document-id"]))
        job = str(UUID(headers["x-job-id"]))
        media = headers["content-type"]
        digest = headers["x-content-sha256"]
        if abs(time.time() - int(timestamp)) > 300:
            raise ValueError("Expired")
        canonical = "\n".join((timestamp, nonce, tenant, document, job, media, digest))
        signature = hmac.new(secret(), canonical.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(signature, headers["x-ocr-signature"]):
            raise ValueError("Signature")
    except (KeyError, ValueError):
        raise HTTPException(401, "Invalid service authentication") from None
    if media not in MEDIA:
        raise HTTPException(415, "Unsupported media type")
    now = time.time()
    for old in [n for n, expires in nonces.items() if expires < now]:
        del nonces[old]
    if nonce in nonces:
        raise HTTPException(409, "Request already used")
    if len(nonces) >= 10_000 or gate.locked():
        raise HTTPException(503, "Processor busy")
    nonces[nonce] = now + 300
    data = bytearray()
    async with gate:
        async for chunk in request.stream():
            if len(data) + len(chunk) > MAX_BYTES:
                raise HTTPException(413, "Document too large")
            data.extend(chunk)
        if not data or not hmac.compare_digest(hashlib.sha256(data).hexdigest(), digest):
            raise HTTPException(400, "Document hash mismatch")
        response = await run_in_threadpool(process_file, bytes(data), media)
    response.update({"tenantId": tenant, "documentId": document, "jobId": job, "sha256": digest})
    return JSONResponse(response)
