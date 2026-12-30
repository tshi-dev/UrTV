"""optimize/run.sh: which TV the .done-* marks and the backup belong to. A placeholder serial (unknown, 0123456789ABCDEF…) is not an id:
the address is used, so two such TVs do not keep each other's marks and backup. Cuts the block out of run.sh; no TV needed.

    python3 tests/run_identity_test.py
"""
import subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
src = (ROOT / "optimize/run.sh").read_text(encoding="utf-8")
block = src[src.index("is_placeholder() {"):src.index("# A home switch that a restart cut off")]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

# the stand-in for `python -I optimize/tv.py`: --id and --is-placeholder use the REAL functions of tv.py (one policy), fed with what the fake TV says
HELPER = f'''
import os, sys, types
for name in ["adb_shell", "adb_shell.adb_device", "adb_shell.auth", "adb_shell.auth.keygen", "adb_shell.auth.sign_pythonrsa"]:
    sys.modules[name] = types.ModuleType(name)
sys.modules["adb_shell.adb_device"].AdbDeviceTcp = object
sys.modules["adb_shell.auth.keygen"].keygen = lambda p: None
sys.modules["adb_shell.auth.sign_pythonrsa"].PythonRSASigner = lambda a, b: None
sys.path.insert(0, {str(ROOT / "optimize")!r})
import tv
a = sys.argv[3:]
if a[:1] == ["--is-placeholder"]:
    sys.exit(0 if tv.is_placeholder(a[1]) else 1)
if a == ["--id"]:
    out = "serial=%s\\nbootserial=%s\\nandroidid=%s\\nmanufacturer=TCL\\nmodel=X\\n" % (os.environ["SERIAL"], os.environ["BOOT"], os.environ["AID"])
    print(tv.unique_id(tv.parse_identity(out)))
'''

aside = []   # the folders set aside by the last run
def run(serial, host, saved=None, boot="", aid="", kept_for=None, mark=".aside"):   # kept_for: a folder set aside earlier for that id
    t = Path(tempfile.mkdtemp()); run_dir = t / "run"; run_dir.mkdir()
    (t / "optimize").mkdir(); (t / "optimize/.tv_host").write_text("")
    (t / "helper.py").write_text(HELPER)
    for f in ("backup.txt", "tweaks-journal.txt"): (run_dir / f).write_text("x\n")
    (run_dir / ".done-backup").write_text("")
    if saved is not None: (run_dir / ".tv").write_text(saved + "\n")
    if kept_for:
        (t / "run-20261001-120000").mkdir()
        for f, v in ((".tv", kept_for), (mark, ""), ("disabled-by-us.txt", "com.tcl.one")): (t / "run-20261001-120000" / f).write_text(v + "\n")
    (t / "py").write_text('#!/bin/sh\nexec python3 "' + str(t / "helper.py") + '" "$@"\n'); (t / "py").chmod(0o755)
    stub = 'PY="' + str(t / "py") + '"\ntv() { "$PY" -I optimize/tv.py "$@"; }\n'
    script = 'RUN="' + str(run_dir) + '"\ncd "' + str(t) + '"\n' + stub + block
    r = subprocess.run(["bash", "-c", script], capture_output=True, text=True, env={"PATH": "/usr/bin:/bin:" + str(Path(sys.executable).parent), "SERIAL": serial, "BOOT": boot, "AID": aid, "TV_HOST": host})
    global ledger
    ledger = (run_dir / "disabled-by-us.txt").read_text().strip() if (run_dir / "disabled-by-us.txt").exists() else ""
    aside.clear(); aside.extend(sorted(t.glob("run-*")))
    return r.stdout + r.stderr, (run_dir / "backup.txt").exists() and (run_dir / "tweaks-journal.txt").exists(), (run_dir / ".tv").read_text().strip(), (run_dir / ".done-backup").exists()

out, kept, ident, marks = run("ABC123", "192.0.2.1")
check("a real serial is the id", ident == "ABC123", ident)
out, kept, ident, marks = run("ABC123", "192.0.2.2", saved="ABC123")
check("the same serial at another address: the same TV, nothing wiped", kept and marks and ident == "ABC123" and not aside, out)
out, kept, ident, marks = run("ABC123", "192.0.2.2", saved="ZZZ999")
check("another real serial: a different TV, its folder starts empty", not kept and not marks and "A different TV" in out, out)
check("#90 ... and the last TV's record is set aside with its id, never deleted", len(aside) == 1 and all((aside[0] / f).exists() for f in ("backup.txt", "tweaks-journal.txt"))
      and (aside[0] / ".tv").read_text().strip() == "ZZZ999" and aside[0].name in out, f"{aside} {out}")
out, kept, ident, marks = run("ABC123", "192.0.2.2", saved="ZZZ999", kept_for="ABC123")
check("R-1724 the permission another TV had for installing goes with its record", "install-appop.txt" in block.split('record="')[1].split('"')[0])
check("#90 back to a TV that was here before: its own record comes back, and the last one's is set aside", ledger == "com.tcl.one" and not kept and not marks and len(aside) == 1
      and (aside[0] / ".tv").read_text().strip() == "ZZZ999" and "its own record is back" in out, f"{ledger} {aside} {out}")
out, kept, ident, marks = run("ABC123", "192.0.2.2", saved="ZZZ999", kept_for="OTHER7")
check("#90 ... never another TV's", ledger == "" and len(aside) == 2, f"{ledger} {aside} {out}")
out, kept, ident, marks = run("ABC123", "192.0.2.2", saved="ZZZ999", kept_for="ABC123", mark="summary.md")
check("#90 ... nor one a reset already undid (it has no .aside mark)", ledger == "" and len(aside) == 2, f"{ledger} {aside} {out}")
for ph in ("unknown", "0123456789ABCDEF", "null", "1234567890", ""):
    out, kept, ident, marks = run(ph, "192.0.2.1", aid="deadbeef01234567")
    check(f"placeholder serial «{ph}»: the Android id is the id", ident == "aid:deadbeef01234567", ident)
    out, kept, ident, marks = run(ph, "192.0.2.2", saved="aid:deadbeef01234567", aid="deadbeef01234567")
    check(f"placeholder serial «{ph}»: the same Android id at another address is the same TV, nothing wiped", kept and marks, out)
    out, kept, ident, marks = run(ph, "192.0.2.2", saved="aid:0000aaaa1111bbbb", aid="deadbeef01234567")
    check(f"placeholder serial «{ph}»: another Android id is another TV, wiped", not kept and not marks, out)
out, kept, ident, marks = run("unknown", "192.0.2.1", boot="BOOT77")
check("the boot serial is tried before the Android id", ident == "BOOT77", ident)
out, kept, ident, marks = run("unknown", "192.0.2.1", aid="unknown")
check("nothing but the address: the address is the id", ident == "192.0.2.1", ident)
out, kept, ident, marks = run("unknown", "192.0.2.2", saved="192.0.2.1", aid="unknown")
check("the id is only an address and it changed (DHCP): the step marks restart, the backup and journals are KEPT", kept and not marks and ident == "192.0.2.2" and "backup and journals are kept" in out, f"{out} {kept} {marks}")
out, kept, ident, marks = run("unknown", "192.0.2.2", saved="unknown", aid="unknown")
check("an id saved by an older run that was a placeholder is replaced, nothing wiped (it said nothing about which TV it was)", kept and marks and ident == "192.0.2.2", f"{out} {kept} {ident}")
out, kept, ident, marks = run("unknown", "192.0.2.2", saved="aid:1234567890123456", aid="6543210987654321")
check("R-1791 an Android id of digits only is an id, not an address: another TV, its folder starts empty", not kept and not marks and "A different TV" in out and len(aside) == 1, f"{out} {kept} {marks} {aside}")
out, kept, ident, marks = run("unknown", "192.0.2.2", saved="aid:1234567890123456", aid="1234567890123456")
check("R-1791 ... and the same one is the same TV", kept and marks and not aside, out)
sys.exit(1 if failed else 0)
