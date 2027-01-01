"""30 what may go wrong (the owner, 29 Dec 2026: «anticipate at least 20 issues, then try whether each happens»): every ready look and glass, every section of the settings walked, thousands of keys at random,
languages, letters, screens and zones changed under the home, the nights of the new year, Ramadan and the Eid, broken files of ours, a full disk, GitHub shut, the page's own process killed, the plug pulled"""
import os
import re
import time
from tvlib import *
from s26_new import own

SEEN = {"n": 0}


def rooted(cmd, timeout=60):
    """as the machine's own user: adb itself, else su; said when neither may"""
    if out("id -u").strip() != "0":
        adb("root")
        time.sleep(3)
        adb("wait-for-device")
    if out("id -u").strip() == "0":
        return out(cmd, timeout)
    return out(f"su 0 sh -c '{cmd}'", timeout)


def crashes():
    """how our apps ended since the last look, from the TV's own crash log"""
    t = out("logcat -d -v brief -b crash,main AndroidRuntime:E '*:S'", 60)
    rows = [m.start() for m in re.finditer(r"Process: sa\.urtv\.", t)]
    new = rows[SEEN["n"]:] if len(rows) >= SEEN["n"] else rows
    SEEN["n"] = len(rows)
    return [" ".join(re.sub(r"^\S+\( *\d+\): ", "", x) for x in t[a:a + 900].split("\n")[:6])[:420] for a in new]


def told(name, bad, good):   # a name that begins with its own number keeps it
    c = crashes()
    bad = [b for b in bad if b] + (["CRASH " + c[0]] if c else [])
    result(name if name.startswith("32 ") else f"30 {name}", "FAIL" if bad else "PASS", "; ".join(bad) or good)
    return not bad


def stands(name, cold=True, wait=14, keys=6, say_more=""):
    """the home, started again (cold) or as it stands: ours, with a picture, a focus and no crash"""
    if cold:   # our own force-stops look like crashes to the home's safety net (CrashLoop): what it counted is forgotten, or its plain page is what gets tried
        out(f"am force-stop {HOME}; run-as {HOME} rm -f files/crash-loop.txt files/setup/home-trial.txt")
        open_home(wait)
    else:
        time.sleep(wait)
    f, s = front(), shot("30-" + name.replace(" ", "-").replace(":", "").replace("/", "-"))
    w = walk(keys) if keys and f.startswith("sa.urtv.") else {"moves": 0}
    return told(name, ["" if f.startswith(HOME + "/.MainActivity") else f"{f} is in front, not the home itself", f"{s[0]:.0%} black" if blank(s) else "", "" if not keys or w["moves"] else "the remote moved nothing"], f"{f}, {s[0]:.0%} black, focus moved {w['moves']} of {keys} {say_more}")


def looks():
    for p in ("tv", "couch", "tvos", "sport", "family", "calm", "clean"):
        a = saver(f"--es preset {p}")
        stands(f"look {p}", say_more=a[:60])
    for g in ("dark", "clear", "liquid", "look"):
        saver("--es preset tv")
        saver(f"--es cardglass {g}")
        stands(f"glass {g}", keys=4)


def sections():
    for sec in ("pray", "photos", "look", "saver", "apps", "content", "family", "lang", "update", "search"):
        out(f"am force-stop {SAVER}")
        own(f"am start -W -n {SAVER}/.SettingsActivity --es screen {sec} --es hubAt {sec}")
        time.sleep(6)
        a = front()
        out("for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20 21 22 23 24 25; do input keyevent KEYCODE_DPAD_DOWN; done", 120)
        s = shot(f"30-section-{sec}")
        told(f"settings {sec}, walked to its end", ["" if "SettingsActivity" in a else f"{a} came", "" if front().startswith(SAVER) else f"{front()} is in front after 25 keys", f"{s[0]:.0%} black" if blank(s) else ""], "25 rows down, still there")


def monkeys(seeds=(7, 77, 777)):
    for seed in seeds:
        stands(f"before the keys of {seed}", keys=0)
        t, o = sh(f"monkey -p {HOME} -p {SAVER} -s {seed} --throttle 50 --pct-touch 0 --pct-motion 0 --pct-trackball 0 --pct-syskeys 0 --pct-nav 50 --pct-majornav 42 --pct-appswitch 8 --pct-anyevent 0 2500", 420)
        n = re.search(r"Events injected: (\d+)", o)
        told(f"random keys, seed {seed}", ["monkey: " + " ".join(o[m.start():][:300].split()) for m in list(re.finditer(r"// (CRASH|NOT RESPONDING): sa\.urtv", o))[:1]], f"{n.group(1) if n else '?'} keys in {t:.0f} s")
        key("BACK")
        stands(f"the home after random keys {seed}", keys=6)


def under_it():
    stands("before the changes", keys=0)
    for i in range(6):
        saver(f"--es lang {('en', 'ar')[i % 2]}")
        time.sleep(2)
    saver(f"--es lang {LANG}")
    stands("language changed seven times", cold=False)
    for f in ("1.5", "2.0", "0.85"):
        out(f"settings put system font_scale {f}")
        stands(f"letters {f} under the home", cold=False)
    out("settings put system font_scale 1.0; cmd uimode night yes; sleep 3; cmd uimode night no")
    stands("day and night switched", cold=False)
    for size, dpi in (("1280x720", 213), ("3840x2160", 640)):   # another HDMI mode while the home stands
        out(f"wm size {size}; wm density {dpi}")
        stands(f"screen {size} under the home", cold=False, wait=20)
        stands(f"screen {size} cold")
    out("wm size reset; wm density reset")
    time.sleep(8)
    for z in ("America/New_York", "Asia/Tokyo", "Asia/Riyadh"):
        rooted(f"setprop persist.sys.timezone {z}; am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone {z}; cmd alarm set-timezone {z}")
        stands(f"zone {z}", cold=False, wait=8, keys=4)


def nights():
    rooted("setprop persist.sys.timezone Asia/Riyadh; cmd alarm set-timezone Asia/Riyadh")
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    out("settings put global auto_time 0")
    real = int(time.time())
    for name, at, wait in (("into 1 Jan 2027", "123123592026.35", 50), ("Ramadan 2027 before sunset", "020817102027.00", 12), ("Eid 2027 morning", "031008002027.00", 12), ("29 Feb 2028", "022912002028.00", 12), ("into 1 Jan 2028", "123123592027.35", 50)):
        rooted(f"am force-stop {HOME}; date {at}")
        if out("date +%Y").strip() not in (at[8:12], str(int(at[8:12]) + 1)):
            result(f"30 {name}", "SKIP", "the clock could not be set")
            continue
        stands(name, wait=wait, say_more=out("date").strip())
        out(f"am start -W -n {SAVER}/.MainActivity")
        time.sleep(10)
        s = shot("30-saver-" + name.replace(" ", "-"))
        told(f"{name}: the screensaver", [f"{s[0]:.0%} black" if blank(s) else ""], front())
        key("BACK")
    rooted(f"date @{real + 600}; settings put global auto_time 1")


def files():
    keep = saver_get()
    for pkg in (HOME, SAVER):
        d = f"/data/data/{pkg}"
        for how, cmd in (("cut in the middle", "for f in shared_prefs/*.xml; do s=$(wc -c < $f); head -c $((s / 2)) $f > x.tmp; cat x.tmp > $f; done; rm -f x.tmp"), ("empty", "for f in shared_prefs/*.xml; do : > $f; done"),
                         ("kept data are web pages", "find files cache -type f \\( -name '*.json' -o -name '*.txt' -o -name '*.tsv' \\) | while read f; do echo '<html>no</html>' > \"$f\"; done")):
            out(f"am force-stop {HOME}; am force-stop {SAVER}; run-as {pkg} sh -c 'rm -rf keep; mkdir keep; cp -r shared_prefs keep/'")
            o = out(f"run-as {pkg} sh -c '" + cmd.replace("'", "'\\''") + "'")
            stands(f"{pkg.split('.')[-1]}: files {how}", wait=18, say_more=o[:80])
            out(f"am force-stop {HOME}; am force-stop {SAVER}; run-as {pkg} sh -c 'rm -rf shared_prefs; mv keep/shared_prefs shared_prefs; rm -rf keep'")
    saver(f"--es city '{RIYADH}' --es lang {LANG}")
    # a full disk: nothing of ours may be lost when a write fails
    saver("--es accent teal")
    free = re.findall(r"\s(\d+)\s+\d+%", out("df -k /data"))
    rooted(f"fallocate -l {int(free[0]) * 1024 - 200000 if free else 0} /data/local/tmp/full || dd if=/dev/zero of=/data/local/tmp/full bs=1048576; dd if=/dev/zero of=/data/local/tmp/full2 bs=4096", 300)
    left = out("df -k /data | tail -1").split()
    a = saver("--es accent gold")
    ok = stands("the disk is full", wait=16, say_more=f"left {left[3] if len(left) > 3 else '?'} kB; {a[:60]}")
    rooted("rm -f /data/local/tmp/full /data/local/tmp/full2")
    out(f"am force-stop {SAVER}; am force-stop {HOME}")
    g = saver_get()
    told("after the full disk: the settings are there", ["" if RIYADH in g or "Riyadh" in g else "the city is gone", "" if re.search(r"accent\S*[:=]\s*(gold|teal)", g) else "the colour is neither"], "city and colour kept")
    stands("the disk has room again")


def outside():
    saver("--es preset couch")
    stands("the couch, before its page dies", keys=0)
    o = rooted('for p in $(ps -A | grep -iE "sandboxed_process|webview_service" | tr -s " " | cut -d" " -f2); do kill -9 $p; echo killed $p; done')
    stands("the page's own process killed", cold=False, wait=20, say_more=o[:80])
    ips = ("185.199.108.133", "185.199.109.133", "185.199.110.133", "185.199.111.133")
    r = "".join(rooted(f"iptables -I OUTPUT -d {i} -j REJECT") for i in ips)
    o = out(f"am force-stop {HOME}; am force-stop {SAVER}; for p in {HOME} {SAVER}; do run-as $p sh -c 'find files cache -name \"*.json\" -delete; touch files/mark'; done")
    stands("GitHub's data shut, nothing kept", wait=60, say_more=r[:60])
    n = {p: out(f"run-as {p} sh -c 'find files cache -newer files/mark -type f | head -40'") for p in (HOME, SAVER)}
    result("30 GitHub shut: what came from our own copy", "INFO", str(n)[:900])
    for i in ips:
        rooted(f"iptables -D OUTPUT -d {i} -j REJECT")
    for name, act in (("settings", "SettingsActivity"), ("screensaver", "MainActivity")):
        own(f"am start -W -n {SAVER}/.{act}")
        time.sleep(6)
        def rounds(n):
            for _ in range(n):
                key("BACK")
                own(f"am start -n {SAVER}/.{act}")
                time.sleep(1.2)
            time.sleep(5)
            return pss(SAVER)
        a = rounds(3)   # the app was force-stopped above: a cold process is no measure (one-62, api 33: 46 -> 115), so it is warm first
        b = rounds(25)
        c = rounds(25)   # a leak goes on growing, a filled cache does not
        d = rounds(25) if c > b + 30 else c   # Android 12 gives back 40 MB when it likes (one-64: 94, 84, 106; one-66: 64, 104): a leak grows this time too
        key("BACK")
        time.sleep(3)
        m = re.search(r"Activities:\s+(\d+)", out(f"dumpsys meminfo {SAVER}"))
        before = m.group(1) if m else "?"   # with what nobody has swept yet; a leak is what a sweep leaves (one-96: 54 of 54 and no memory grown)
        for _ in range(3):
            sent = out(f"run-as {SAVER} sh -c 'kill -10 $(pidof {SAVER})' 2>&1; echo sent $?")   # SIGUSR1: Android's runtime sweeps
            time.sleep(4)
        m = re.search(r"Activities:\s+(\d+)", out(f"dumpsys meminfo {SAVER}"))
        result(f"30 {name}: pages before and after a sweep", "INFO", f"{before} -> {m.group(1) if m else '?'}; {sent[-60:]}")
        alive = int(m.group(1)) if m else 0   # pages Android still holds: the leak itself, whatever the memory says
        told(f"{name} opened and left 25 times", [f"memory {a} -> {b} MB" if b > a * 1.6 + 40 else "", f"it goes on growing: {b} -> {c} -> {d} MB" if c > b + 30 and d > c + 15 else "", f"{alive} pages still held" if alive > 8 else ""], f"memory {a} -> {b} -> {c} -> {d} MB, {alive} pages held")


def plug():
    """the plug pulled: the machine starts again with nothing written out by Android"""
    for rest in (12, 1):
        saver("--es accent teal --es home_panel stocks,verse --es preset tv")
        time.sleep(15)
        saver("--es accent gold")
        time.sleep(rest)
        go_home()   # nothing left in front by the random keys
        was = out("cat /proc/sys/kernel/random/boot_id").strip()
        rooted("echo 1 > /proc/sys/kernel/sysrq; echo b > /proc/sysrq-trigger", 8)
        if wait_boot() is None:
            result("30 the plug pulled", "SKIP", "the emulator did not come back")
            return
        now = out("cat /proc/sys/kernel/random/boot_id").strip()   # a new number with every start of the machine
        if not was or not now or now == was:
            result("30 the plug pulled", "SKIP", "this machine did not let us")
            return
        out("logcat -G 8M")
        SEEN["n"] = 0
        came = wait_front(HOME, 60)
        g = saver_get()
        m = re.search(r"accent\S*[:=]\s*(\S+)", g)
        stands(f"the plug pulled {rest} s after a change", cold=False, wait=15, say_more=f"ours after {came}; accent {m and m.group(1)}")
        told(f"the plug pulled {rest} s after a change: the settings", ["" if RIYADH in g or "Riyadh" in g else "the city is gone: " + g[:120], "" if m and (m.group(1).startswith("gold") or rest < 5 and m.group(1).startswith("teal")) else f"accent is {m and m.group(1)}"], "kept")


def leak(tag, n=12):
    """every opening of the screensaver page on its own count, then a picture of its memory"""
    own(f"am force-stop {SAVER}")
    own(f"am start -W -n {SAVER}/.MainActivity")
    time.sleep(6)
    for _ in range(n):
        key("BACK")
        own(f"am start -n {SAVER}/.MainActivity")
        time.sleep(1.5)
    key("BACK")
    time.sleep(4)
    counts = []
    for _ in range(4):
        m = re.search(r"Activities:\s+(\d+)", out(f"dumpsys meminfo {SAVER}"))
        counts.append(m.group(1) if m else "?")
        rooted(f"kill -10 $(pidof {SAVER})")
        time.sleep(3)
    web = re.search(r"versionName=(\S+)", out("dumpsys package com.google.android.webview") + out("dumpsys package com.android.webview"))
    result(f"30 {tag}: pages held, before and after sweeps", "INFO", f"{n + 1} openings: {' -> '.join(counts)}; WebView {web.group(1) if web else '?'}")
    m = re.search(r"(?s)Objects.*?(?=SQL|DATABASES|$)", out(f"dumpsys meminfo {SAVER}"))
    result(f"30 {tag}: objects", "INFO", re.sub(r"\s+", " ", m.group(0))[:500] if m else "?")


def run():
    leak("this build")
    rooted("rm -f /data/local/tmp/s.hprof")
    out(f"am dumpheap -g $(pidof {SAVER}) /data/local/tmp/s.hprof", timeout=120)
    time.sleep(25)
    rooted("chmod 644 /data/local/tmp/s.hprof")
    adb("pull", "/data/local/tmp/s.hprof", f"{OUT}/s.hprof", timeout=180)
    import subprocess
    subprocess.run(["curl", "-fsSL", "-o", "/tmp/s794.apk", "https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-screensaver.apk"], timeout=180)
    out(f"pm uninstall {SAVER}")
    import shutil
    shutil.copy("/tmp/s794.apk", f"{APKS}/s794.apk")
    result("30 the public 4.4", "INFO", str(install("s794.apk", "-g"))[:200])
    leak("the public 4.4")
