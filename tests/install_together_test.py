"""4.3.8: install.sh keeps the apps of one release on one build: the rescue app (when the TV has it) is updated with the others and a TV whose
apps differ is told in Arabic. The block of install.sh against a fake tv.py, no TV needed.   python3 tests/install_together_test.py"""
import os, subprocess, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
src = (ROOT / "optimize/install.sh").read_text(encoding="utf-8")
block = src[src.index("# 4.3.8: the apps of one release stay on one build."):src.index("# The report's «Versions:»")]
fn = src[src.index("update_rescue() {"):]; fn = fn[:fn.index("\n}\n") + 3]   # 4.4: the update itself is one function, called right after the home and here for «saver»
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + detail)); failed += not ok

def run(codes, rescue=True, has_file=True, what="saver"):
    tmp = Path(tempfile.mkdtemp()); stub = tmp / "py"
    stub.write_text('#!/usr/bin/env bash\ncase "$*" in\n*"pm list packages"*) [ -n "$RESCUE" ] && echo package:sa.urtv.rescue;;\n'
                    '*"dumpsys package sa.urtv.home"*) echo "    versionCode=$H";;\n*"dumpsys package sa.urtv.screensaver"*) echo "    versionCode=$S";;\n'
                    '*"dumpsys package sa.urtv.rescue"*) [ -n "$RESCUE" ] && echo "    versionCode=$R";;\nesac\n', encoding="utf-8")
    stub.chmod(0o755)
    h, s, r = codes
    pre = 'curl_get() { [ -n "$HASFILE" ]; }\npush_install() { echo "PUSH $1 $2"; }\n'
    env = {**os.environ, "PY": str(stub), "what": what, "REL": "x", "H": str(h), "S": str(s), "R": str(r),
           "RESCUE": "1" if rescue else "", "HASFILE": "1" if has_file else ""}
    p = subprocess.run(["bash", "-c", pre + fn + block], env=env, capture_output=True, text=True, cwd=ROOT)
    return p.returncode, p.stdout

rc, out = run((200, 200, 150))
check("an older rescue app: updated with the others", rc == 0 and "PUSH urtv-rescue.apk sa.urtv.rescue" in out and "ما فيها ملفه" not in out, out)
rc, out = run((200, 200, 200))   # 4.4: a rescue app already on the home's build is not pushed again (4.3.9 pushed it every time)
check("same builds: nothing pushed, nothing said", rc == 0 and out == "", out)
rc, out = run((200, 200, 150), has_file=False)
check("a release without the rescue file: said in Arabic, and the builds that differ are said too", rc == 0 and "PUSH" not in out and out.count("تنبيه") == 2, out)
rc, out = run((200, 200, 150), what="all")
check("with the home the update was done right after it: not pushed twice, a TV still behind is told", rc == 0 and "PUSH" not in out and out.count("تنبيه") == 1, out)
at = src.index("push_install urtv-home.apk sa.urtv.home")
check("the home's install is followed by the rescue's", "\n  update_rescue" in src[at:at + 400], src[at:at + 400])
rc, out = run((200, 190, 0), rescue=False)
check("no rescue app: it is not installed, and saver/home that differ are said", rc == 0 and "PUSH" not in out and "تنبيه" in out and "rescue=" not in out, out)
rc, out = run((200, 200, 0), rescue=False)
check("no rescue app, the two others equal: nothing said", rc == 0 and out == "", out)
raise SystemExit(1 if failed else 0)
