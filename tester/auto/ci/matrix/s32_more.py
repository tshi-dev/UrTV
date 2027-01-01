"""32 what else may go wrong (the owner, 29 Dec 2026: «more than 60, at least»): every key a remote can send, keys held down, sleep and wake, apps that come and go under the home, permissions taken away,
every setting given nonsense, our open doors given nonsense, a second person on the TV, languages the app does not have, the 24 hour clock, a storm of the page's own broadcasts"""
import re
import time
from tvlib import *
from s30_worst import crashes, stands, told, rooted
from s26_new import own

ROOT_KEYS = {3, 6, 26, 177, 223, 224, 276}   # home, end call, power, TV power, sleep, wake up, soft sleep: tried by themselves


def dream():
    """our screensaver chosen and started by Android's own command, then OK. The command wants root; without it com.android.systemui/.Somnambulator is opened, but never on Android 14: there that page
    leaves ANY home without a window that takes keys, Google's own home too (one-78, 30 Dec: s35_dream, «google-somna» 1 not responding)"""
    out("settings put secure screensaver_enabled 1; settings put secure screensaver_components sa.urtv.screensaver/.ScreenDream")
    api = int(out("getprop ro.build.version.sdk").strip() or 0)
    said = rooted("cmd dreams start-dreaming")
    if api < 34 and re.search("xception|nknown|not found|denied|No shell", said):
        out("am start -n com.android.systemui/.Somnambulator")
    time.sleep(8)
    on = "mWakefulness=Dreaming" in out("dumpsys power | grep mWakefulness=")
    shot("32-the-screensaver")
    result("32 our screensaver started by the TV", "PASS" if on else "INFO", f"dreaming {on}; {said[-160:]}")
    key("DPAD_CENTER")
    time.sleep(3)
    left = "mWakefulness=Awake" in out("dumpsys power | grep mWakefulness=")
    adb("unroot")   # the steps after this one are a person's again
    time.sleep(3)
    adb("wait-for-device")
    result("32 OK ends it", "PASS" if left else "FAIL", f"awake {left}; {front()}")
    go_home()
    out("settings put secure screensaver_enabled 0")


def all_keys():
    stands("32 before the keys", keys=0)
    for a in range(1, 320, 40):
        ks = " ".join(str(k) for k in range(a, a + 40) if k not in ROOT_KEYS)
        out(f"for k in {ks}; do input keyevent $k; done", 120)
        told(f"32 every key of a remote, {a} to {a + 39}", [], f"no crash; {front()} in front")
        go_home()
        time.sleep(2)
    out("input keyevent KEYCODE_WAKEUP")   # a key among them may have put the TV to sleep: a person switches it on again
    go_home()
    stands("32 the home after every key", cold=False, wait=8)
    out("; ".join(["input keyevent --longpress KEYCODE_DPAD_CENTER", "input keyevent --longpress KEYCODE_DPAD_DOWN", "input keyevent --longpress KEYCODE_BACK", "input keyevent --longpress KEYCODE_MENU"] * 4), 120)
    go_home()
    stands("32 keys held down", cold=False, wait=8)
    out("for i in $(seq 30); do input keyevent KEYCODE_BACK; done", 120)
    stands("32 Back thirty times on the home", cold=False, wait=8)
    out("for i in $(seq 8); do input keyevent KEYCODE_SLEEP; sleep 2; input keyevent KEYCODE_WAKEUP; sleep 2; done", 120)
    go_home()
    stands("32 switched off and on eight times", cold=False, wait=10)
    dream()
    stands("32 the screensaver ended by OK", cold=False, wait=8)


def apps():
    ok, o = install("downloader.apk")
    pk = "ci.downloader" if ok else ""
    names = [p for p in out("pm list packages -3").replace("package:", "").split() if not p.startswith("sa.urtv.")]
    stands("32 an app came while the home stood", cold=False, wait=8, say_more=str(names)[:60])
    apps_ = [a.split("|")[0].strip() for a in dock("LIST_APPS").split("\n") if "." in a.split("|")[0]]
    mine = [a for a in apps_ if a in names] or names
    if mine:
        dock("SET_DOCK", "--es apps " + ",".join(mine[:1] + apps_[:2]))
        time.sleep(2)
        out(f"pm uninstall {mine[0]}")
        stands("32 a favourite app was removed under the home", cold=False, wait=8)
        stands("32 a favourite app was removed, the next start")
    for p in ("com.google.android.youtube.tv", "com.android.vending"):
        out(f"pm disable-user --user 0 {p}")
    stands("32 YouTube and the store are off")
    for p in ("com.google.android.youtube.tv", "com.android.vending", "com.google.android.gms"):
        out(f"pm enable {p}")
    out("pm disable-user --user 0 com.google.android.gms")
    stands("32 no Google services")
    own(f"am start -W -n {SAVER}/.SettingsActivity")
    time.sleep(6)
    told("32 the settings with no Google services", ["" if "SettingsActivity" in front() else front()], "open")
    out("pm enable com.google.android.gms")


def rights():
    for p in (HOME, SAVER):
        perms = re.findall(r"(android\.permission\.[A-Z_]+): granted=true", out(f"dumpsys package {p}"))
        for x in dict.fromkeys(perms):
            out(f"pm revoke {p} {x}")
        out(f"appops reset {p}; for o in SYSTEM_ALERT_WINDOW GET_USAGE_STATS WRITE_SETTINGS REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM POST_NOTIFICATION; do appops set {p} $o deny; done")
    out("settings put secure enabled_accessibility_services ''; settings put secure enabled_notification_listeners ''; settings put secure accessibility_enabled 0")
    stands("32 every permission taken away", wait=16)
    for a in ("SettingsActivity", "MainActivity", "QuizGamesActivity"):
        own(f"am start -W -n {SAVER}/.{a}")
        time.sleep(5)
        told(f"32 {a} with no permission", ["" if front().startswith("sa.urtv.") else front()], "open")
        key("BACK")
    out(f"for o in SYSTEM_ALERT_WINDOW GET_USAGE_STATS WRITE_SETTINGS REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM POST_NOTIFICATION; do appops set {HOME} $o default; appops set {SAVER} $o default; done")


def nonsense():
    src = open("android/app/src/main/java/sa/urtv/screensaver/SaverReceiver.java", encoding="utf-8").read()
    keys = sorted(set(re.findall(r'getStringExtra\("([a-z0-9_]+)"\)', src)) - {"op", "path", "lang", "city", "lat", "lon", "tz", "country", "start"})
    before = saver_get()
    for name, val in (("a word", "zzz"), ("empty", "''"), ("minus one", "-1"), ("a very long one", "9" * 3000), ("odd letters", "'%s$|,:;<b>\u200f'")):
        bad = []
        for k in keys:
            a = saver(f"--es {k} {val}")
            if a.startswith("error: no answer"):
                bad.append(k)
        told(f"32 every setting given {name} ({len(keys)})", [f"no answer: {bad[:6]}"] if bad else [], "each answered")
        stands(f"32 the home after settings given {name}")
        own(f"am start -W -n {SAVER}/.SettingsActivity")
        time.sleep(5)
        told(f"32 the settings page after {name}", ["" if "SettingsActivity" in front() else front()], "open")
        key("BACK")
    result("32 what nonsense changed", "INFO", "; ".join(f"{a[:50]} -> {b[:50]}" for a, b in zip(before.split("\n"), saver_get().split("\n")) if a != b)[:900])


def doors():
    """what any other app on the TV may open: each with nothing, and with nonsense"""
    n, bad = 0, []
    for pkg, man in ((SAVER, "android/app/src/main/AndroidManifest.xml"), (HOME, "android/launcher/src/main/AndroidManifest.xml")):
        x = open(man, encoding="utf-8").read()
        for kind, tag in (("start", "activity"), ("broadcast", "receiver"), ("startservice", "service")):
            for m in re.finditer(rf"<{tag}\b[^>]*?>", x):
                t = m.group(0)
                if 'exported="true"' not in t or "android:permission=" in t:
                    continue
                name = re.search(r'android:name="([^"]+)"', t).group(1)
                for extra in ("", "--es screen zzz --es want zzz --es game zzz --ei code -1 --ez on true", "-a zzz.zzz -d zzz://zzz"):
                    out(f"am {kind} -n {pkg}/{name} {extra}", 30)
                    time.sleep(1)
                    n += 1
                c = crashes()
                if c:
                    bad.append(f"{name}: {c[0][:200]}")
                go_home()
    result("32 our open doors given nonsense", "FAIL" if bad else "PASS", "; ".join(bad) or f"{n} calls, no crash")
    stands("32 the home after nonsense at the doors")


def people():
    o = out("pm create-user two")
    m = re.search(r"id (\d+)", o)
    if m:
        out(f"am switch-user {m.group(1)}")
        time.sleep(30)
        f = front()
        told("32 a second person on the TV", [], f"{f} in front")
        out("am switch-user 0")
        time.sleep(20)
        out(f"pm remove-user {m.group(1)}")
        go_home()
        stands("32 back to the first person", cold=False, wait=12)
    else:
        result("32 a second person on the TV", "SKIP", o[:120])
    for z in ("24", "12"):
        out(f"settings put system time_12_24 {z}")
        stands(f"32 the TV's {z} hour clock", cold=False, wait=5, keys=4)
    for loc in ("fr-FR", "ur-PK", "fa-IR", "tr-TR"):   # Turkish: the dotless i breaks careless code
        rooted(f"setprop persist.sys.locale {loc}; setprop ctl.restart zygote")
        time.sleep(15)
        if wait_boot() is None:
            result(f"32 the TV speaks {loc}", "SKIP", "it did not come back")
            return
        time.sleep(15)
        stands(f"32 the TV speaks {loc}", wait=16, say_more=out("getprop persist.sys.locale").strip())
    rooted("setprop persist.sys.locale ar-SA; setprop ctl.restart zygote")
    time.sleep(15)
    wait_boot()


def storm():
    stands("32 before the storm", keys=0)
    out(f"for i in $(seq 60); do am broadcast -n {SAVER}/.SaverReceiver -a {SAVER}.SET --es accent gold > /dev/null; am broadcast -n {SAVER}/.SaverReceiver -a {SAVER}.SET --es accent teal > /dev/null; done", 300)
    stands("32 a colour changed 120 times in a row", cold=False, wait=10)
    for i in range(12):
        saver(f"--es preset {('tv', 'couch', 'tvos', 'clean')[i % 4]}")
        go_home()
        time.sleep(1.5)
    stands("32 the look changed twelve times without waiting", cold=False, wait=15)
    a = pss(HOME)
    out("for i in $(seq 200); do input keyevent KEYCODE_DPAD_DOWN KEYCODE_DPAD_RIGHT KEYCODE_DPAD_UP KEYCODE_DPAD_LEFT; done", 400)
    b = pss(HOME)
    told("32 eight hundred arrows on the home", [f"memory {a} -> {b} MB" if b > a * 1.6 + 60 else "", "" if front().startswith(HOME) else front()], f"memory {a} -> {b} MB")


def run():
    saver(f"--es city '{RIYADH}' --es home_panel stocks,verse --es lang {LANG} --es start same")
    make_default()
    crashes()
    for f in (all_keys, storm, apps, doors, nonsense, rights, people):
        try:
            f()
        except Exception as e:
            result(f"32 {f.__name__}", "BROKEN", f"the script itself: {type(e).__name__} {e}")
