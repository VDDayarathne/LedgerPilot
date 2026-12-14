"""Windows parser process-tree resource containment, not a privilege or network sandbox."""
import ctypes
import os
import subprocess
import threading
import time
from ctypes import wintypes


class ContainmentUnavailable(OSError):
    pass


if os.name == "nt":
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)

    class BasicLimits(ctypes.Structure):
        _fields_ = [("process_time", ctypes.c_int64), ("job_time", ctypes.c_int64),
                    ("flags", wintypes.DWORD), ("min_working", ctypes.c_size_t),
                    ("max_working", ctypes.c_size_t), ("processes", wintypes.DWORD),
                    ("affinity", ctypes.c_size_t), ("priority", wintypes.DWORD),
                    ("scheduling", wintypes.DWORD)]

    class IoCounters(ctypes.Structure):
        _fields_ = [(name, ctypes.c_uint64) for name in
                    ("read_ops", "write_ops", "other_ops", "read_bytes", "write_bytes", "other_bytes")]

    class ExtendedLimits(ctypes.Structure):
        _fields_ = [("basic", BasicLimits), ("io", IoCounters),
                    ("process_memory", ctypes.c_size_t), ("job_memory", ctypes.c_size_t),
                    ("peak_process", ctypes.c_size_t), ("peak_job", ctypes.c_size_t)]

    class ThreadEntry(ctypes.Structure):
        _fields_ = [("size", wintypes.DWORD), ("usage", wintypes.DWORD),
                    ("thread", wintypes.DWORD), ("owner", wintypes.DWORD),
                    ("base", wintypes.LONG), ("delta", wintypes.LONG), ("flags", wintypes.DWORD)]

    for name, args, result in [
        ("CreateJobObjectW", [ctypes.c_void_p, wintypes.LPCWSTR], wintypes.HANDLE),
        ("SetInformationJobObject", [wintypes.HANDLE, ctypes.c_int, ctypes.c_void_p, wintypes.DWORD], wintypes.BOOL),
        ("AssignProcessToJobObject", [wintypes.HANDLE, wintypes.HANDLE], wintypes.BOOL),
        ("OpenProcess", [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD], wintypes.HANDLE),
        ("CreateToolhelp32Snapshot", [wintypes.DWORD, wintypes.DWORD], wintypes.HANDLE),
        ("Thread32First", [wintypes.HANDLE, ctypes.POINTER(ThreadEntry)], wintypes.BOOL),
        ("Thread32Next", [wintypes.HANDLE, ctypes.POINTER(ThreadEntry)], wintypes.BOOL),
        ("OpenThread", [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD], wintypes.HANDLE),
        ("ResumeThread", [wintypes.HANDLE], wintypes.DWORD),
        ("CloseHandle", [wintypes.HANDLE], wintypes.BOOL),
    ]:
        function = getattr(kernel, name)
        function.argtypes, function.restype = args, result


class WindowsJob:
    def __init__(self, memory_mib=1536, processes=4, cpu_seconds=90):
        if os.name != "nt":
            raise ContainmentUnavailable("Windows job containment requires Windows")
        if not 32 <= memory_mib <= 2048 or not 1 <= processes <= 4 or not 1 <= cpu_seconds <= 120:
            raise ValueError("Unsafe parser resource policy")
        self.handle = kernel.CreateJobObjectW(None, None)
        if not self.handle:
            raise ContainmentUnavailable("Cannot create parser job")
        limits = ExtendedLimits()
        # Kill-on-close, total job memory, process count and aggregate user CPU time; no breakaway.
        limits.basic.flags = 0x2000 | 0x200 | 0x8 | 0x4
        limits.basic.processes = processes
        limits.basic.job_time = cpu_seconds * 10_000_000
        limits.job_memory = memory_mib * 1024 * 1024
        if not kernel.SetInformationJobObject(self.handle, 9, ctypes.byref(limits), ctypes.sizeof(limits)):
            self.close()
            raise ContainmentUnavailable("Cannot enforce parser job limits")

    def attach(self, pid):
        process = kernel.OpenProcess(0x100 | 0x1, False, pid)  # SET_QUOTA | TERMINATE
        if not process:
            raise ContainmentUnavailable("Cannot access suspended parser")
        try:
            if not kernel.AssignProcessToJobObject(self.handle, process):
                raise ContainmentUnavailable("Cannot attach parser to job")
        finally:
            kernel.CloseHandle(process)

    def close(self):
        if self.handle:
            kernel.CloseHandle(self.handle)
            self.handle = None


def resume_primary_thread(pid):
    snapshot = kernel.CreateToolhelp32Snapshot(0x4, 0)
    if snapshot == ctypes.c_void_p(-1).value:
        raise ContainmentUnavailable("Cannot inspect suspended parser thread")
    try:
        entry = ThreadEntry()
        entry.size = ctypes.sizeof(entry)
        found = kernel.Thread32First(snapshot, ctypes.byref(entry))
        while found:
            if entry.owner == pid:
                thread = kernel.OpenThread(0x2, False, entry.thread)  # SUSPEND_RESUME
                if not thread:
                    break
                try:
                    if kernel.ResumeThread(thread) != 0xFFFFFFFF:
                        return
                finally:
                    kernel.CloseHandle(thread)
                break
            found = kernel.Thread32Next(snapshot, ctypes.byref(entry))
    finally:
        kernel.CloseHandle(snapshot)
    raise ContainmentUnavailable("Cannot resume contained parser")


def run_worker(command, timeout=120, stdout_limit=2 * 1024 * 1024, stderr_limit=64 * 1024,
               memory_mib=1536, processes=4, cpu_seconds=90):
    """Start suspended, attach limits, then execute. Close job on every exit to kill descendants."""
    job = WindowsJob(memory_mib, processes, cpu_seconds)
    child = None
    readers = []
    overflow = threading.Event()
    output, errors = bytearray(), bytearray()

    def drain(pipe, target, limit):
        while chunk := pipe.read(8192):
            if len(target) + len(chunk) > limit:
                overflow.set()
                return
            target.extend(chunk)

    try:
        # The parser has no reason to inherit signing keys, DB passwords or storage keys.
        allowed = {"SYSTEMROOT", "WINDIR", "PATH", "PATHEXT", "TEMP", "TMP", "PDFTOPPM_PATH"}
        environment = {name: value for name, value in os.environ.items() if name.upper() in allowed}
        environment.update(PYTHONIOENCODING="utf-8", PYTHONUTF8="1", PYTHONDONTWRITEBYTECODE="1")
        child = subprocess.Popen(command, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                                 stderr=subprocess.PIPE, creationflags=0x4 | 0x08000000, env=environment)
        job.attach(child.pid)
        for pipe, target, limit in [(child.stdout, output, stdout_limit), (child.stderr, errors, stderr_limit)]:
            thread = threading.Thread(target=drain, args=(pipe, target, limit), daemon=True)
            thread.start()
            readers.append(thread)
        resume_primary_thread(child.pid)
        deadline = time.monotonic() + timeout
        while child.poll() is None:
            if overflow.is_set():
                raise ValueError("Parser output limit")
            if time.monotonic() >= deadline:
                raise subprocess.TimeoutExpired(command, timeout)
            time.sleep(0.01)
        job.close()  # Remaining renderers/descendants must not outlive the parser.
        for thread in readers:
            thread.join(2)
        if any(thread.is_alive() for thread in readers):
            raise ContainmentUnavailable("Parser pipe did not close")
        if overflow.is_set():
            raise ValueError("Parser output limit")
        return subprocess.CompletedProcess(command, child.returncode, bytes(output), bytes(errors))
    finally:
        job.close()
        if child is not None:
            if child.poll() is None:
                child.kill()
            child.wait(timeout=5)
            for thread in readers:
                thread.join(2)
            if child.stdout:
                child.stdout.close()
            if child.stderr:
                child.stderr.close()


def containment_available():
    try:
        job = WindowsJob()
        job.close()
        return True
    except (OSError, ValueError):
        return False
