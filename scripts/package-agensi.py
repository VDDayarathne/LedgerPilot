"""Build a local, allowlisted Agensi skill archive. Does not upload or contact services."""
import hashlib
import json
from pathlib import Path
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SKILL = ROOT / "distribution/ledgerpilot-local"
OUTPUT = ROOT / "distribution/ledgerpilot-local-agensi.zip"


def candidates():
    entries = {}
    for path in SKILL.rglob("*"):
        if path.is_file() and path.suffix in {".md", ".py", ".txt"} and "__pycache__" not in path.parts:
            entries[path.relative_to(SKILL).as_posix()] = path
    trees = ["ledgerpilot-frontend/src", "ledgerpilot-frontend/public", "ledgerpilot-frontend/tests",
             "ledgerpilot-backend/src", "ledgerpilot-backend/gradle/wrapper",
             "ledgerpilot-ai-service/ledgerpilot_ocr", "ledgerpilot-ai-service/tests",
             "ledgerpilot-ai-service/scripts"]
    allowed = {".java", ".xml", ".yaml", ".yml", ".properties", ".json", ".ts", ".tsx", ".css",
               ".svg", ".js", ".mjs", ".py", ".png", ".jpg", ".pdf", ".jar"}
    for tree in trees:
        for path in (ROOT / tree).rglob("*"):
            if path.is_file() and path.suffix in allowed and not {"__pycache__", ".pytest_cache"}.intersection(path.parts):
                entries["assets/ledgerpilot/" + path.relative_to(ROOT).as_posix()] = path
    files = [".gitignore", "ledgerpilot-frontend/.gitignore", "ledgerpilot-backend/.gitignore",
             "ledgerpilot-frontend/package.json", "ledgerpilot-frontend/package-lock.json",
             "ledgerpilot-frontend/index.html", "ledgerpilot-frontend/.oxlintrc.json",
             "ledgerpilot-frontend/tsconfig.json", "ledgerpilot-frontend/tsconfig.app.json",
             "ledgerpilot-frontend/tsconfig.node.json", "ledgerpilot-frontend/vite.config.ts",
             "ledgerpilot-backend/.env.example", "ledgerpilot-backend/build.gradle",
             "ledgerpilot-backend/settings.gradle", "ledgerpilot-backend/gradlew", "ledgerpilot-backend/gradlew.bat",
             "ledgerpilot-ai-service/requirements.txt", "ledgerpilot-ai-service/requirements-dev.txt",
             "ledgerpilot-ai-service/requirements.lock.txt", "scripts/start-backend.ps1",
             "scripts/start-frontend.ps1", "scripts/start-ocr.ps1", "scripts/tooling.ps1",
             "docs/api/API_CONVENTIONS.md", "docs/workflows/ACCOUNTING_RULES.md", "docs/workflows/AI_PIPELINE.md"]
    for name in files:
        entries["assets/ledgerpilot/" + name] = ROOT / name
    return entries


def private_values():
    # Exact local secrets are checked in-memory and never included in output or diagnostics.
    path = ROOT / "ledgerpilot-backend/.env"
    values = []
    if path.is_file():
        for line in path.read_text(encoding="utf-8-sig").splitlines():
            key, sep, value = line.partition("=")
            if sep and not key.lstrip().startswith("#") and re.search("SECRET|PASSWORD|STORAGE_KEY", key) and len(value.strip()) >= 12:
                values.append(value.strip().encode())
    return values


def build():
    entries = candidates()
    secrets = private_values()
    blobs = {}
    manifest = []
    for name, path in sorted(entries.items()):
        parts = Path(name).parts
        if path.is_symlink() or any(x in parts for x in ("node_modules", "uploads", "backups", ".git", ".venv")):
            raise ValueError("Disallowed package path: " + name)
        if path.name.startswith(".env") and path.name != ".env.example":
            raise ValueError("Private configuration path rejected")
        data = path.read_bytes()
        if any(value in data for value in secrets) or re.search(rb"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----", data):
            raise ValueError("Private material rejected in " + name)
        blobs[name] = data
        manifest.append({"path": name, "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()})
    if "SKILL.md" not in blobs:
        raise ValueError("SKILL.md must be at archive root")
    blobs["manifest.json"] = json.dumps(manifest, indent=2).encode()
    # Write only after every candidate has passed the checks.
    with zipfile.ZipFile(OUTPUT, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for name, data in blobs.items():
            info = zipfile.ZipInfo(name, date_time=(2026, 12, 14, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(info, data)
    with zipfile.ZipFile(OUTPUT) as archive:
        assert archive.testzip() is None
        for item in manifest:
            assert hashlib.sha256(archive.read(item["path"])).hexdigest() == item["sha256"]
    digest = hashlib.sha256(OUTPUT.read_bytes()).hexdigest()
    OUTPUT.with_suffix(".zip.sha256").write_text(digest + "  " + OUTPUT.name + "\n", encoding="utf-8")
    print(json.dumps({"archive": str(OUTPUT), "files": len(blobs), "bytes": OUTPUT.stat().st_size,
                      "sha256": digest, "checks": "allowlist, exact configured secrets, private-key markers, CRC and manifest hashes"}))


if __name__ == "__main__":
    build()
