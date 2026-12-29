#!/usr/bin/env python3
"""R-1670, R-1671: the update over a weak line. A break must not throw away what came, and a download longer than ten minutes is not «stuck»
(ApkFetch runs in Java against a server that breaks: tests/ApkFetchRun.java; the wiring is read from the source).

    python3 tests/apk_fetch_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "phone/ApkFetch.java"), str(ROOT / "tests/ApkFetchRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            p = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.phone.ApkFetchRun"], capture_output=True, text=True, timeout=120)
            for line in p.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every case ran", "ALL PASS" in p.stdout, (p.stdout + p.stderr)[-400:])

pu = (HOME / "phone/PhoneUpdater.java").read_text(encoding="utf-8")
ua = (HOME / "UpdateActivity.java").read_text(encoding="utf-8")
fetch = re.search(r"private static boolean fetch\(.*?\n    }\n", pu, re.S)
fetch = fetch.group(0) if fetch else ""
check("the updater downloads through ApkFetch, only from our releases", "ApkFetch.get(url, out, UpdateRules.MAX_APK_BYTES" in fetch and "UpdateRules.isReleaseUrl(url)" in fetch, fetch[:200])
alive = re.search(r"private static synchronized void alive\(\) \{(.*?)\}", pu, re.S)
check("R-1671: each byte and each try says the download is alive, so ten slow minutes are not «stuck»",
      bool(alive) and "since = SystemClock.elapsedRealtime();" in alive.group(1) and fetch.count("alive();") >= 2)
check("the page says why it waits, and keeps the bar", "PhoneUpdater.lineWeak() ? UpdateText.WEAK : UpdateText.DOWNLOADING" in ua)
sys.exit(1 if failed else 0)
