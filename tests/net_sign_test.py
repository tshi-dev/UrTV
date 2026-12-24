#!/usr/bin/env python3
"""The internet sign on the home: a router that is on with its line cut is not «online», and a TV whose maker never validates a network is not «cut». NetSign runs for
real (tests/NetSignRun.java), then who asks and when, in the source.
Run: python3 tests/net_sign_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: (ROOT / p).read_text(encoding="utf-8")
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "NetSign.java"), str(ROOT / "tests/NetSignRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.NetSignRun"], check=True, capture_output=True).stdout.decode()
    rows = [l.split("\t") for l in out.split("\n") if l]
    for name, res in rows:
        check(name, res == "ok", res)
    want = read("tests/NetSignRun.java").count('        check("')
    check(f"every check ran ({len(rows)} of {want})", len(rows) == want)
else:
    print("SKIP the rule itself: no javac here")
H = "android/launcher/src/main/java/sa/urtv/home/"
main, gate = read(H + "MainActivity.java"), read(H + "NetGateAndroid.java")
icon = main.split("private void updateNetIcon() {", 1)[1].split("\n    }\n", 1)[0]
check("the sign asks Android's own check too, not only for a network", "NetSign" in main and "netSign.online(net != NetGateAndroid.NONE, net == NetGateAndroid.VALIDATED, now)" in icon and "NET_CAPABILITY_VALIDATED" in gate and "NET_CAPABILITY_INTERNET" in gate)
check("our own question: only with the home in front and the display on, on a thread, with a clock that is right",
      "netSign.due(System.currentTimeMillis() > IftarPlan.CLOCK_FLOOR, now) && NetGate.allowed(resumed, NetGateAndroid.displayOn(this))" in icon and "new Thread(" in icon and icon.index("new Thread(") < icon.index("NetGateAndroid.reaches("))
reach = gate.split("static boolean reaches(", 1)[1].split("\n    }\n", 1)[0]
check("two different hosts we already ask, any answer is a yes", "internetWorks(ms)) return true;" in reach and "Net.get(DataHost.NEW" in reach and "status > 0" in reach)
check("docs/NETWORK.md says it", "NetSign" in read("docs/NETWORK.md"))
check("tests/run.sh runs this test", "tests/net_sign_test.py" in read("tests/run.sh"))
sys.exit(1 if failed else 0)
