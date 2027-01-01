#!/usr/bin/env python3
"""4.5, the door at home for a phone app on the same network (CONTRACT-45 A): who is heard, when, how often; what is announced, and only while the linked phones are switched on. The real classes on
a JVM over a small stand-in for Android (tests/LinkDoorRun.txt), then the wiring in the source. Nothing leaves this computer. Run: python3 tests/link_door_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


control, page, host, say = ((HOME / f).read_text(encoding="utf-8") for f in ("LinkedControl.java", "PhoneActivity.java", "phone/LinkHost.java", "LinkAnnounce.java"))
enable = control.split("private static void enable(")[1].split("\n    }\n")[0]
check("the door and its announcement begin with the switch, before any phone asks", -1 < enable.find("active.socket.start();") < enable.find("active.announce.start();") < enable.find("active.door(0);")
      and control.count("new LinkAnnounce(") == 1 and "LinkAnnounce" not in "".join(p.read_text(encoding="utf-8") for p in HOME.rglob("*.java") if p.name not in ("LinkedControl.java", "LinkAnnounce.java")))
close = control.split("    private void close() {")[1].split("\n    }\n")[0]
check("they end with the switch", "closed = true;" in close and "announce.stop();" in close and "host.close();" in close and "unregisterReceiver(dark)" in close)
check("a network that changed: the door is opened again and its new port said", "new LinkAnnounce(app, () -> door(1))" in control and "announce.at(host.port());" in control)
check("the code counts only in front of the person: the page sets it, a covered, left or dark screen ends the offer", "return PhoneActivity.codeInFront && NetGateAndroid.displayOn(app);" in control and "phones::cancel" in control and "ACTION_SCREEN_OFF" in control
      and "LinkedControl link = has ? null : LinkedControl.get();\n        if (link != null && offerUrl != null) { codeInFront = false; link.phones.cancel(); }" in page and "if (link != null && offerUrl != null && !link.phones.offering()) { cancelLink(); render(); }" in page and "cancelLink();" in page.split("protected void onPause() {")[1].split("\n    }\n")[0]
      and "codeInFront = false;" in page.split("private void cancelLink() {")[1].split("\n    }\n")[0] and page.count("codeInFront = true;") == 1)
check("no phone can press OK over the code: the page is a private one, and then every order is «busy»", "class PhoneActivity extends Activity implements PrivateScreen" in page and "LinkHost.privateScreen()" in control.split("public boolean busy()")[1].split("\n")[0])
check("nothing of the door is logged, and the announcement has no name of the TV, its room or a person", "Log." not in host + say and not re.search(r"Build\.|MODEL|device_name|room|getString", say.split("final class LinkAnnounce")[1]))
if not shutil.which("javac"):
    print("SKIP the door on a JVM: no javac here")
    sys.exit(1 if failed else 0)
REAL = ["LinkedPhones", "LinkCrypto", "LinkAnnounce", "phone/LinkHost", "phone/PhoneServer", "phone/RequestLog", "phone/Actions", "phone/Schema", "phone/Guard", "phone/Json", "phone/PhoneDraw", "phone/PhoneMessage", "phone/ShowRule"]
with tempfile.TemporaryDirectory() as tmp:
    for name, body in re.findall(r"^=== (\S+)\n(.*?)(?=^=== |\Z)", (ROOT / "tests/LinkDoorRun.txt").read_text(encoding="utf-8"), re.M | re.S):
        p = Path(tmp, "tv", name)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(body, encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp + "/out"] + [str(HOME / f"{f}.java") for f in REAL] + [str(x) for x in Path(tmp, "tv").rglob("*.java")], capture_output=True, text=True)
    check("the real classes compile over the stand-in", r.returncode == 0, r.stderr[-2500:])
    run = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp + "/out", "sa.urtv.home.LinkDoorRun"], capture_output=True, encoding="utf-8", timeout=100)
print(run.stdout.strip())
check("every case of the door", run.stdout.strip().endswith("ALL PASS"), run.stderr[-1500:])
sys.exit(1 if failed else 0)
