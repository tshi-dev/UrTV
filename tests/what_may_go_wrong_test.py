#!/usr/bin/env python3
"""What the two lists of 29 Dec 2026 («what may go wrong») found by reading, and that no test held:
R-1464 a fresh screensaver taking its settings back: a full disk keeps the wait, a choice made meanwhile stays; R-1465 a damaged file of the setup is never read whole into memory;
R-1466 a kept file dated in the future (the TV's clock was wrong) is asked for again, not held for years.   python3 tests/what_may_go_wrong_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
read = lambda p: p.read_text(encoding="utf-8")
fails = 0


def check(name, ok, extra=""):
    global fails
    fails += not ok
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {extra}"))


sc = read(APP / "SettingsCopy.java")
check("R-1464: settings that could not be written keep the wait, so the home's good copy is not written over", "if (!e.commit()) { notWritten = true; return; }" in sc and "putBoolean(PENDING, starts < MAX_STARTS)" in sc)
check("R-1464: a key saved while the home is asked is the person's own and stays", "(keepOwn || !first.contains(v.getKey())) && SettingsCopyRule.staysOwn(" in sc and "first = new java.util.HashSet<>(ownKeys)" in sc)
fs = read(HOME / "setup/FileStore.java")
get = fs.split("public synchronized String get(")[1].split("@Override public void put(")[0]
check("R-1465: the size is looked at before the file is read, and what cannot be read is SAFE or a debt", get.find("f.length() > MAX_BYTES) return unreadable(name)") in range(1, get.find("new FileInputStream")) and '? "?" : null' in get)
bad = [f"{p.name}:{i}" for d in (APP, HOME) for p in d.rglob("*.java") for i, l in enumerate(read(p).split("\n"), 1) if re.search(r"(?<!Math\.abs\()System\.currentTimeMillis\(\) - \w+\.lastModified\(\)\)? < ", l)]
check("R-1466: the age of a kept file is never negative and so «fresh» for years", not bad, bad)
check("R-1466: the weather's greeting too", "Math.abs(System.currentTimeMillis() - at) < STALE_MS" in read(HOME / "Greeting.java"))
print("all passed" if not fails else f"{fails} failed")
sys.exit(bool(fails))
