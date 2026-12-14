import ctypes
import json
import os
import subprocess
import sys
from pathlib import Path

import pytest

from ledgerpilot_ocr.containment import ContainmentUnavailable, WindowsJob, run_worker

pytestmark = pytest.mark.skipif(os.name != "nt", reason="Windows OS resource containment")


def test_normal_output_and_error_streams():
    result = run_worker([sys.executable, "-c", "import sys;print('ok');print('diagnostic',file=sys.stderr)"])
    assert result.returncode == 0 and result.stdout.strip() == b"ok"
    assert result.stderr.strip() == b"diagnostic"


def test_worker_does_not_inherit_application_credentials(monkeypatch):
    names = ["AI_SERVICE_SHARED_SECRET", "DB_PASSWORD", "DOCUMENT_STORAGE_KEY", "AUTH_JWT_SECRET", "PYTHONPATH"]
    for name in names:
        monkeypatch.setenv(name, "synthetic-test-value")
    result = run_worker([sys.executable, "-c", f"import os,json;print(json.dumps([x for x in {names!r} if x in os.environ]))"])
    assert result.returncode == 0 and json.loads(result.stdout) == []


@pytest.mark.parametrize("stream", [1, 2])
def test_output_flood_is_bounded(stream):
    with pytest.raises(ValueError, match="output limit"):
        run_worker([sys.executable, "-c", f"import os;os.write({stream},b'x'*200000)"],
                   stdout_limit=1024, stderr_limit=1024)


def test_memory_limit_rejects_large_allocation():
    result = run_worker([sys.executable, "-c", "x=bytearray(256*1024*1024);print('unexpected')"],
                        memory_mib=64)
    assert result.returncode != 0 and b"unexpected" not in result.stdout


def test_aggregate_cpu_time_is_limited():
    result = run_worker([sys.executable, "-c", "while True: pass"], cpu_seconds=1, timeout=15)
    assert result.returncode != 0


def test_process_count_limits_fanout():
    program = ("import subprocess,sys\nchildren=[]\ntry:\n"
               " for i in range(8): children.append(subprocess.Popen([sys.executable,'-c','import time;time.sleep(60)']))\n"
               "except OSError: print('LIMITED')\nelse: print('UNEXPECTED')")
    result = run_worker([sys.executable, "-c", program])
    assert result.returncode == 0 and b"LIMITED" in result.stdout and b"UNEXPECTED" not in result.stdout


def test_wall_timeout_kills_descendant_tree(tmp_path):
    record = tmp_path / "child-pid.txt"
    program = ("import subprocess,sys,time;from pathlib import Path;"
               "p=subprocess.Popen([sys.executable,'-c','import time;time.sleep(60)']);"
               f"Path({str(record)!r}).write_text(str(p.pid));time.sleep(60)")
    with pytest.raises(subprocess.TimeoutExpired):
        run_worker([sys.executable, "-c", program], timeout=3)
    assert record.exists()
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel.OpenProcess.argtypes = [ctypes.c_ulong, ctypes.c_int, ctypes.c_ulong]
    kernel.OpenProcess.restype = ctypes.c_void_p
    kernel.GetExitCodeProcess.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_ulong)]
    kernel.CloseHandle.argtypes = [ctypes.c_void_p]
    handle = kernel.OpenProcess(0x1000, False, int(record.read_text()))
    if handle:
        try:
            code = ctypes.c_ulong()
            assert kernel.GetExitCodeProcess(handle, ctypes.byref(code))
            assert code.value != 259  # STILL_ACTIVE
        finally:
            kernel.CloseHandle(handle)


def test_attachment_failure_never_runs_parser(monkeypatch, tmp_path):
    marker = tmp_path / "must-not-run.txt"

    def denied(self, pid):
        raise ContainmentUnavailable("Synthetic assignment denial")

    monkeypatch.setattr(WindowsJob, "attach", denied)
    with pytest.raises(ContainmentUnavailable):
        run_worker([sys.executable, "-c", f"from pathlib import Path;Path({str(marker)!r}).write_text('bad')"])
    assert not marker.exists()


def test_unsafe_resource_policy_is_rejected():
    for policy in [dict(memory_mib=0), dict(processes=0), dict(processes=5), dict(cpu_seconds=0)]:
        with pytest.raises(ValueError):
            WindowsJob(**policy)


@pytest.mark.parametrize("extension,media", [("png", "image/png"), ("jpg", "image/jpeg"), ("pdf", "application/pdf")])
def test_real_ocr_inside_os_limits(extension, media):
    source = Path(__file__).parent / "fixtures" / f"sample-receipt.{extension}"
    result = run_worker([sys.executable, "-m", "ledgerpilot_ocr.worker", str(source), media])
    assert result.returncode == 0, result.stderr[:200]
    outcome = json.loads(result.stdout)
    assert outcome["ok"] and outcome["result"]["fields"]["total"]["value"] == "118.00"
