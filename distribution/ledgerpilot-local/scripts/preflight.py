"""Read-only diagnostics. Never reads .env, user files, tokens or database contents."""
import argparse
import json
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request


def probe(command, args):
    path = shutil.which(command)
    if not path:
        return {"available": False}
    try:
        result = subprocess.run([path, *args], capture_output=True, text=True, timeout=10)
        output = (result.stdout or result.stderr).strip().splitlines()
        return {"available": result.returncode == 0, "version": output[0][:180] if output else "unknown"}
    except (OSError, subprocess.TimeoutExpired):
        return {"available": False, "reason": "Version probe failed"}


def health(url):
    # Fixed loopback endpoints; proxies and redirects cannot send this request off-machine.
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args, **kwargs):
            return None
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    try:
        with opener.open(url, timeout=3) as response:
            data = json.loads(response.read(8192))
            return {"reachable": True, "status": str(data.get("status", "unknown"))[:40]}
    except (OSError, ValueError):
        return {"reachable": False}


def inspect(root):
    return {
        "application_source_present": all((root / name).is_file() for name in (
            "ledgerpilot-backend/build.gradle", "ledgerpilot-frontend/package.json",
            "ledgerpilot-ai-service/requirements.lock.txt", "scripts/start-backend.ps1")),
        "private_configuration_exists": (root / "ledgerpilot-backend/.env").is_file(),
        "tools": {name: probe(command, args) for name, command, args in (
            ("java_21_required", "java", ["-version"]), ("node", "node", ["--version"]),
            ("npm", "npm.cmd" if sys.platform == "win32" else "npm", ["--version"]),
            ("mysql", "mysql", ["--version"]), ("poppler", "pdftoppm", ["-v"]))},
        "python": sys.version.split()[0],
        "health": {"backend": health("http://127.0.0.1:8080/actuator/health"),
                   "ocr": health("http://127.0.0.1:8000/health")},
        "note": "Presence/version diagnostics only. Review versions and scanner setup; no configuration or database was modified.",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1] / "assets/ledgerpilot")
    args = parser.parse_args()
    result = inspect(args.root.resolve())
    print(json.dumps(result, indent=2))
    sys.exit(0 if result["application_source_present"] else 1)
