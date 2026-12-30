"""optimize/reset.sh: when optimize/restore.sh reports a problem (exit 1, a !! line), the reset still puts the home back and finishes, shows
that line, and then exits with restore's code. A fake TV; no TV needed.

    python3 tests/reset_restore_rc_test.py
"""
import os, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

PYSTUB = r'''#!/usr/bin/env bash
shift 2
case "$1" in
  --batch) cat > /dev/null ;;
  *resolve-activity*) echo "com.google.android.apps.tv.launcherx/.home.HomeActivity" ;;
  *"dumpsys activity"*) echo "mResumedActivity: ActivityRecord{x u0 com.google.android.apps.tv.launcherx/.home.HomeActivity t3}" ;;
  "pm list packages; echo END_OF_LIST") echo package:android; echo END_OF_LIST ;;
  "pm list packages sa.urtv.home") ;;
  "pm list packages -d") ;;
  "getprop ro.build.version.sdk") echo 30 ;;
  --id) echo "$TV_NOW" ;;
  --is-placeholder) exit 1 ;;
esac
exit 0
'''
def run(restore_exit, saved=None, now="", kept=None, mark=True, gone=False):   # saved: the id in optimize/run; now: the connected TV's; kept: a folder set aside for that id
    d = Path(tempfile.mkdtemp()); tr = d / "tree"; (tr / "optimize" / "lists").mkdir(parents=True); (tr / "optimize" / "run").mkdir()
    for f in ("reset.sh", "home-journal.sh"):
        shutil.copy(ROOT / "optimize" / f, tr / "optimize")
    for f in ("tcl-safe.txt", "tcl-optional.txt"): (tr / "optimize/lists" / f).write_text("# none\n")
    (tr / "optimize/restore.sh").write_text(f'#!/usr/bin/env bash\necho "!! restore: a file could not be read"\necho "Note: a legacy install"\necho "Restored."\nexit {restore_exit}\n'.replace('echo "Restored."', 'echo "$URTV_RUN_DIR" > "$SEEN"; echo "Restored."'))
    (tr / "optimize/run/disabled-by-us.txt").write_text("com.tcl.one\n"); (tr / "optimize/run/.done-lists").write_text("")
    if saved: (tr / "optimize/run/.tv").write_text(saved + "\n")
    if kept:
        (tr / "optimize/run-20261001-120000").mkdir(); (tr / "optimize/run-20261001-120000/.tv").write_text(kept + "\n")
        if mark: (tr / "optimize/run-20261001-120000/.aside").write_text("")
    if gone: shutil.rmtree(tr / "optimize/run")
    for f in ("keep.sh", "tweaks.sh", "settle.sh", "familydns.sh"):
        (tr / "optimize" / f).write_text("#!/usr/bin/env bash\nexit 0\n")
    for f in tr.glob("optimize/*.sh"): f.chmod(0o755)
    (tr / "optimize/offlist.py").write_text("")
    (d / "py").write_text(PYSTUB); (d / "py").chmod(0o755)
    (d / "bin").mkdir(); (d / "bin" / "sleep").write_text("#!/bin/sh\nexit 0\n"); (d / "bin" / "sleep").chmod(0o755)
    env = dict(os.environ, PY=str(d / "py"), PATH=f"{d / 'bin'}:{os.environ['PATH']}", URTV_RUN_DIR=str(tr / "optimize/run"), TV_NOW=now, SEEN=str(d / "seen"))
    r = subprocess.run(["bash", str(tr / "optimize/reset.sh")], env=env, capture_output=True, text=True, cwd=tr)
    global tree, seen
    tree, seen = tr / "optimize", Path((d / "seen").read_text().strip()).name if (d / "seen").exists() else ""
    return r.returncode, r.stdout, r.stderr

rc, out, err = run(0)
check("restore fine: the reset finishes, exit 0", rc == 0 and "Done." in out, f"{rc} {out[-300:]} {err[-300:]}")
check("... and the record is moved apart, whole", not (tree / "run").exists() and len(list(tree.glob("run-*/disabled-by-us.txt"))) == 1, list(tree.iterdir()))
rc, out, err = run(1)
check("restore reported a problem: the reset still goes through to the end (Done.), and exits with restore's code",
      rc == 1 and "4/4" in out and "Done." in out, f"{rc} {out[-400:]} {err[-300:]}")
check("...and the !! and Note lines of restore are shown (not hidden), plus a closing !! line", "!! restore: a file could not be read" in out + err and "Note: a legacy install" in out + err
      and "!! reset: everything else was done" in out + err, out + err)
check("#90 ...and the record stays for the second restore.sh, without the marks of the steps", (tree / "run/disabled-by-us.txt").read_text() == "com.tcl.one\n"
      and not list((tree / "run").glob(".done-*")) and not list(tree.glob("run-*")) and "still recorded in" in out + err, list(tree.iterdir()))

# #90: two TVs from one folder
rc, out, err = run(0, saved="LIVING1", now="BEDROOM2")
check("#90 the record is another TV's and there is none of this one: nothing is run, said", rc == 1 and seen == "" and "record of another TV" in out + err and (tree / "run/.done-lists").exists(), f"{rc} {out} {err}")
rc, out, err = run(0, saved="BEDROOM2", now="LIVING1", kept="LIVING1")
check("#90 the record set aside for this TV is the one used, and the other TV's stays", rc == 0 and seen == "run-20261001-120000" and (tree / "run/disabled-by-us.txt").exists(), f"{rc} {seen} {out} {err}")
check("R-1724 ... and once undone it is never used again", not list(tree.glob("run-*/.aside")), list(tree.iterdir()))
rc, out, err = run(0, saved="BEDROOM2", now="LIVING1", kept="LIVING1", mark=False)
check("R-1724 a record that was undone before is not undone twice", rc == 1 and seen == "", f"{rc} {seen} {out} {err}")
rc, out, err = run(0, now="LIVING1", kept="LIVING1", gone=True)
check("R-1724 the other TV was reset since, its folder is gone: this TV's own is still found", rc == 0 and seen == "run-20261001-120000", f"{rc} {seen} {out} {err}")
rc, out, err = run(0, now="THIRD3", kept="LIVING1")
check("R-1724 ... and a third TV gets nobody's: as before", rc == 0 and seen == "run", f"{rc} {seen} {out} {err}")
for a, b in (("LIVING1", "LIVING1"), ("192.0.2.7", ""), ("192.0.2.7:5555", ""), (None, ""), ("192.0.2.7", "LIVING1"), ("LIVING1", "192.0.2.7:5555"), (None, "LIVING1")):
    rc, out, err = run(0, saved=a, now=b)
    check(f"#90 the same TV, or nobody can tell ({a}, {b or 'no answer'}): as before", rc == 0 and seen == "run", f"{rc} {seen} {out} {err}")
for a in ("LIVING1", "aid:1234567890123456"):
    rc, out, err = run(0, saved=a, now="")
    check(f"R-1790 the folder has a real id ({a}) and the TV does not say which it is: nothing is run, said in one line", rc == 1 and seen == "" and "did not say which TV it is" in out + err
          and (tree / "run/.done-lists").exists() and (tree / "run/disabled-by-us.txt").exists(), f"{rc} {seen} {out} {err}")
sys.exit(1 if failed else 0)
