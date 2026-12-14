import hashlib
import hmac
import time
import subprocess
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from ledgerpilot_ocr import app as service

SECRET = "test-only-service-key-with-more-than-32-bytes"


def headers(data=b"test", timestamp=None, nonce=None):
    values = [str(timestamp or int(time.time())), str(nonce or uuid4()), str(uuid4()), str(uuid4()), str(uuid4()), "image/png", hashlib.sha256(data).hexdigest()]
    signature = hmac.new(SECRET.encode(), "\n".join(values).encode(), hashlib.sha256).hexdigest()
    return dict(zip(["X-OCR-Timestamp", "X-OCR-Nonce", "X-Tenant-ID", "X-Document-ID", "X-Job-ID", "Content-Type", "X-Content-SHA256"], values), **{"X-OCR-Signature": signature})


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_SHARED_SECRET", SECRET)
    service.nonces.clear()
    with TestClient(service.app) as value:
        yield value


def test_authentication_expiry_hash_and_replay(client, monkeypatch):
    monkeypatch.setattr(service, "process_file", lambda data, media: {"ok": True, "safe": True, "result": {"schemaVersion": 1}})
    assert client.post("/internal/v1/extract", content=b"test").status_code == 401
    assert client.post("/internal/v1/extract", content=b"test", headers=headers(timestamp=int(time.time()) - 400)).status_code == 401
    assert client.post("/internal/v1/extract", content=b"wrong", headers=headers()).status_code == 400
    signed = headers()
    response = client.post("/internal/v1/extract", content=b"test", headers=signed)
    assert response.status_code == 200
    assert response.json()["tenantId"] == signed["X-Tenant-ID"]
    assert client.post("/internal/v1/extract", content=b"test", headers=signed).status_code == 409


def test_unavailable_scanner_never_bypasses_quarantine(monkeypatch):
    def unavailable(_):
        raise FileNotFoundError()
    monkeypatch.setattr(service, "scanner_command", unavailable)
    outcome = service.process_file(b"test", "image/png")
    assert outcome == {"ok": False, "code": "SCANNER_UNAVAILABLE", "retryable": True, "safe": False}


def test_request_size_limit(client, monkeypatch):
    monkeypatch.setattr(service, "MAX_BYTES", 3)
    assert client.post("/internal/v1/extract", content=b"test", headers=headers()).status_code == 413


def test_ambiguous_scan_errors_are_retryable_but_never_clean(monkeypatch):
    monkeypatch.setattr(service, "scanner_command", lambda path: ["test-scanner", str(path)])
    monkeypatch.setattr(service.subprocess, "run", lambda *args, **kwargs: subprocess.CompletedProcess([], 2, b"", b""))
    outcome = service.process_file(b"test", "image/png")
    assert outcome["ok"] is False and outcome["safe"] is False
    assert outcome["retryable"] is True


def test_unavailable_containment_never_falls_back_to_unrestricted_worker(monkeypatch):
    from ledgerpilot_ocr.containment import ContainmentUnavailable
    monkeypatch.setattr(service, "scanner_command", lambda path: ["test-scanner"])
    monkeypatch.setattr(service.subprocess, "run", lambda *args, **kwargs: subprocess.CompletedProcess([], 0, b"", b""))

    def unavailable(*args, **kwargs):
        raise ContainmentUnavailable("Synthetic job assignment failure")

    monkeypatch.setattr(service, "run_worker", unavailable)
    outcome = service.process_file(b"synthetic", "image/png")
    assert outcome["ok"] is False and outcome["safe"] is False and outcome["retryable"] is True


def test_health_reports_containment_and_isolation_limits(client, monkeypatch):
    monkeypatch.setattr(service, "scanner_command", lambda path: ["test-scanner"])
    monkeypatch.setattr(service, "containment_available", lambda: False)
    body = client.get("/health").json()
    assert body["status"] == "DEGRADED" and body["workerResourceContainment"] is False
    assert body["workerIdentityIsolation"] is False and body["workerNetworkIsolation"] is False
