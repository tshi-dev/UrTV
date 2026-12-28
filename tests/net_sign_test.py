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
start = "".join(read(H + n) for n in ("StartHome.java", "StartApp.java", "StartRule.java"))
check("the sign goes by Android's own check, not only by a network, and only on a TV whose Android has ever made it", "netSign.online(net != NetGateAndroid.NONE, net == NetGateAndroid.VALIDATED, NetGateAndroid.validates(this, net), System.currentTimeMillis() > IftarPlan.CLOCK_FLOOR," in icon and "NET_CAPABILITY_VALIDATED" in gate and "NET_CAPABILITY_INTERNET" in gate)
check("R-1311: we ask nobody whether there is internet: no request in the sign, in the gate or in what opens by itself", not any(w in t for t in (icon, gate, start, read(H + "NetSign.java")) for w in ("Net.get", "internetWorks", "HttpURLConnection", "generate_204", "DataHost", "http")))
check("what opens by itself takes the same word", "t.online = net == NetGateAndroid.VALIDATED || net == NetGateAndroid.NETWORK && !NetGateAndroid.validates(c, net);" in start and "n.online = thing.online;" in start)
check("docs/NETWORK.md says it", "NetSign" in read("docs/NETWORK.md"))
check("tests/run.sh runs this test", "tests/net_sign_test.py" in read("tests/run.sh"))
sys.exit(1 if failed else 0)
