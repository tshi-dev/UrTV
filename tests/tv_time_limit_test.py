"""URTV_UNTIL gives optimize/tv.py a limit in real time: a connect or a command that hangs ends too (exit 124), and home-journal.sh's one check of
«restored» says 1 (no answer) then, never 16 (the TV answered and it is not so). Real processes, a fake adb library, no TV.

    python3 tests/tv_time_limit_test.py
"""
import os, subprocess, sys, tempfile, time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RUN = r'''
import os, runpy, sys, time, types
class Dev:
    def __init__(self, *a, **k): pass
    def connect(self, **k):
        if os.environ["HANG"] == "connect": time.sleep(60)
        if os.environ["HANG"] == "refused": raise ConnectionRefusedError("no")
    def close(self): pass
    def shell(self, cmd, **k):
        if os.environ["HANG"] == "command": time.sleep(60)
        return "fine\n"
for n in ("adb_shell", "adb_shell.adb_device", "adb_shell.auth", "adb_shell.auth.keygen", "adb_shell.auth.sign_pythonrsa"): sys.modules[n] = types.ModuleType(n)
sys.modules["adb_shell.adb_device"].AdbDeviceTcp = Dev
sys.modules["adb_shell.auth.keygen"].keygen = lambda p: [open(p + e, "w").close() for e in ("", ".pub")]
sys.modules["adb_shell.auth.sign_pythonrsa"].PythonRSASigner = lambda a, b: None
args = sys.argv[1:]
if args[:1] == ["-I"]: args = args[1:]
sys.argv = args
runpy.run_path(args[0], run_name="__main__")
'''
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

with tempfile.TemporaryDirectory() as t:
    (Path(t) / "run.py").write_text(RUN)
    py = Path(t) / "py"; py.write_text(f'#!/bin/sh\nexec "{sys.executable}" "{t}/run.py" "$@"\n'); py.chmod(0o755)
    def go(cmd, hang, secs):
        env = dict(os.environ, HANG=hang, PY=str(py), TV_HOST="192.0.2.5", URTV_HOME=t, URTV_RUN_DIR=t)
        env.pop("URTV_UNTIL", None)
        if secs: env["URTV_UNTIL"] = str(int(time.time()) + secs)
        a = time.time()
        r = subprocess.run(cmd, cwd=ROOT, env=env, capture_output=True, text=True, timeout=50)
        return r.returncode, r.stdout + r.stderr, time.time() - a
    one = [str(py), "-I", "optimize/tv.py", "echo x"]
    for hang, what in (("connect", "the connection hangs"), ("command", "the command hangs"), ("refused", "every connection is refused (the retries and their pauses)")):
        c, o, s = go(one, hang, 3)
        check(f"{what}: it ends at the limit with exit 124", c == 124 and s < 10, f"exit {c}, {s:.0f} s, {o}")
    c, o, s = go(one, "", 30)
    check("a TV that answers in time: as without a limit", c == 0 and "fine" in o and s < 10, f"exit {c}, {s:.0f} s, {o}")
    back = ["bash", "-c", '. optimize/home-journal.sh; jback com.acme.home']
    c, o, s = go(back, "command", 5)
    check("the check of «restored» with a TV that hangs: 1 (no answer), at the limit", c == 1 and s < 14 and "is not its home" not in o, f"exit {c}, {s:.0f} s, {o}")
sys.exit(1 if failed else 0)
