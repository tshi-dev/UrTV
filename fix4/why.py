"""FIX 4: break it with the real setup, then one cure after the other on the same broken TV."""
import importlib.util
#!/usr/bin/env python3
"""What starts the add-on's accessibility service again after its app was removed while it ran and installed again (Android 8 and 9)."""
import os, re, subprocess, time
SVC = "sa.urtv.extras/sa.urtv.home.ExtrasA11yService"
OTHER = "com.example.other/com.example.other.Service"   # stands for a person's own service: it has to stay in the list, whatever is done
os.makedirs("out", exist_ok=True)
LOG = open("out/probe.txt", "w")


def say(*a):
    s = " ".join(str(x) for x in a)
    print(s, flush=True); LOG.write(s + "\n"); LOG.flush()


def adb(*a, t=180):
    try:
        r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t)
        return (r.stdout + r.stderr).strip()
    except subprocess.TimeoutExpired:
        return "(timeout)"


def sh(c, t=90): return adb("shell", c, t=t)


def lst(): return sh("settings get secure enabled_accessibility_services")


def put(v): return sh("settings delete secure enabled_accessibility_services") if not v else sh(f"settings put secure enabled_accessibility_services '{v}'")


def running(): return bool(re.search(r"ServiceRecord\{[^}]*ExtrasA11yService", sh("dumpsys activity services sa.urtv.extras"))) and bool(sh("pidof sa.urtv.extras"))


def bound(s=12):
    end = time.time() + s
    while time.time() < end:
        if running():
            return True
        time.sleep(1)
    return False


def on():
    """as SetupEngine.enableWatch writes it"""
    put(f"{OTHER}:{SVC}"); sh("settings put secure accessibility_enabled 1")


def install():
    for a in ("launcher-debug", "app-debug", "extras-debug"):
        o = adb("install", "-r", "-g", f"apks/{a}.apk", t=300)
        if "Success" not in o: say("THE PROBE IS WORTH NOTHING: install", a, o[-300:]); raise SystemExit(1)


def reboot():
    adb("reboot"); time.sleep(8); adb("wait-for-device", t=240)
    end = time.time() + 240
    while time.time() < end and sh("getprop sys.boot_completed") != "1": time.sleep(2)
    time.sleep(12)


def line():
    d = sh("dumpsys accessibility")
    m = re.search(r"[^\n]*services:\{[^\n]*", d)
    return (m.group(0).strip() if m else "?")[:220]


def dump(name):
    with open(f"out/{name}.txt", "w") as f:
        f.write(sh("dumpsys accessibility") + "\n----\n" + sh("dumpsys activity services sa.urtv.extras") + "\n----\n" + adb("logcat", "-d", "-b", "events,system,main", "-t", "3000"))


def remove(way):
    if way == "off first":
        put(OTHER); time.sleep(4)
    for p in (("sa.urtv.extras",) if way == "add-on only" else ("sa.urtv.home", "sa.urtv.screensaver", "sa.urtv.extras")): sh(f"pm uninstall {p}")
    time.sleep(8)


def c_fast():
    for _ in range(2): put(OTHER); on(); time.sleep(3)
def c_slow(): put(OTHER); time.sleep(6); on()
def c_switch(): sh("settings put secure accessibility_enabled 0"); time.sleep(4); on()
def c_stop(): sh("am force-stop sa.urtv.extras"); time.sleep(4); say("   the list after the stop:", lst()); on()
def c_off_stop(): put(OTHER); time.sleep(4); sh("am force-stop sa.urtv.extras"); time.sleep(3); on()
def c_pm(): say("  ", sh("pm disable-user --user 0 sa.urtv.extras")); time.sleep(5); say("  ", sh("pm enable --user 0 sa.urtv.extras")); time.sleep(4); on()
def c_again(): say("  ", sh("pm uninstall sa.urtv.extras")); time.sleep(6); adb("install", "-r", "-g", "apks/extras-debug.apk", t=300); time.sleep(4); on()
def c_over(): adb("install", "-r", "-g", "apks/extras-debug.apk", t=300); time.sleep(5); on()
def c_reader(): sh("uiautomator dump /sdcard/x.xml"); time.sleep(3); on()
def c_reboot(): reboot(); on()
CURES = [("fast off and on (today)", c_fast), ("off, 6 s, on", c_slow), ("switch 0, then 1", c_switch), ("force-stop while in the list, then on", c_stop), ("off, force-stop, on", c_off_stop),
         ("pm disable-user, enable, on", c_pm), ("remove it now, install, on", c_again), ("install over it, on", c_over), ("a screen reader for a moment, on", c_reader), ("restart", c_reboot)]


def good():
    """a TV where it runs, as after a setup"""
    install(); on()
    if bound(20): return True
    say("   not running before the removal: a restart first"); reboot(); on()
    return bound(30)


def broken(way="all three"):
    if not good(): say("   the good state did not come"); return None
    remove(way)
    after = lst()
    install(); on()
    b = bound(15)
    say(f"   removed ({way}), the list then: {after}; installed again and on: runs {b}; list {lst()}")
    return not b



def c_gap(n):
    def f(): put(OTHER); time.sleep(n); on()
    return f
SEQ = [("fast off and on (today)", c_fast), ("off, 1 s, on", c_gap(1)), ("off, 4 s, on", c_gap(4)), ("off, 10 s, on", c_gap(10)), ("switch 0, then 1", c_switch), ("force-stop while in the list, on", c_stop),
       ("off, force-stop, on", c_off_stop), ("pm disable-user, enable, on", c_pm), ("a screen reader for a moment, on", c_reader), ("install over it, on", c_over), ("remove it now, install, on", c_again), ("restart", c_reboot)]

import threading
def keep_log():
    with open("out/logcat.txt", "ab") as f:
        while True:
            p = subprocess.Popen(["adb", "logcat", "-v", "threadtime", "-b", "main,system,events", "-T", "1"], stdout=f, stderr=subprocess.DEVNULL); p.wait(); time.sleep(1)
threading.Thread(target=keep_log, daemon=True).start()
def note(s): sh(f"log -t FIX4 '{s}'")

MINE = dict(adb=adb, sh=sh)
import os, sys, threading, http.server, functools, subprocess, time
sys.path.insert(0, "tester/auto/ci/matrix")
os.makedirs(os.environ.get("OUT", "out"), exist_ok=True)
import s12_download as s
import tvlib as tv
tv.adb("wait-for-device")
if tv.out("getprop ro.kernel.qemu").strip() != "1" and tv.out("getprop ro.boot.qemu").strip() != "1": raise SystemExit("not an emulator")
tv.quiet_tv()
tv.out(f"settings put system font_scale {os.environ.get('CELL_FONT', '1.0')}")
tv.STATE["off_before"] = s.off_apps()
print(tv.install("downloader.apk"))
tv.out(f"appops set {s.DL} REQUEST_INSTALL_PACKAGES allow; settings put global verifier_verify_adb_installs 0; settings put global package_verifier_user_consent -1")
web = http.server.ThreadingHTTPServer(("0.0.0.0", s.PORT), functools.partial(s.Files, directory=tv.APKS))
threading.Thread(target=web.serve_forever, daemon=True).start()
tv.out("am start -W -a android.settings.SETTINGS", 60); time.sleep(3); tv.key("HOME"); time.sleep(4)
tv.STATE["home_key"] = "settings/" not in tv.front()
real_shot = s.shot
n = [0]
s.shot = lambda name: real_shot(f"round{n[0]}-{name}")
s.restart = s.site_filter = s.update = lambda *a: None   # a restart would heal what is asked here

s.stays = lambda *a: None
real = tv.result
def off(): put("")
def only(): put(SVC); sh("settings put secure accessibility_enabled 1")
def w(n): return lambda: (off(), time.sleep(n), only())
ROW = [("nothing but on", only), ("off 4 s, on", w(4)), ("off 15 s, on", w(15)), ("switch 0, 4 s, 1", lambda: (sh("settings put secure accessibility_enabled 0"), time.sleep(4), only())),
       ("off, force-stop, on", lambda: (off(), time.sleep(3), sh("am force-stop sa.urtv.extras"), time.sleep(3), only())), ("force-stop in the list, on", lambda: (sh("am force-stop sa.urtv.extras"), time.sleep(4), only())),
       ("pm disable-user, enable, on", lambda: (off(), sh("pm disable-user --user 0 sa.urtv.extras"), time.sleep(5), sh("pm enable --user 0 sa.urtv.extras"), time.sleep(5), only())),
       ("the service itself off and on again", lambda: (off(), sh("su 0 pm disable " + SVC), time.sleep(5), sh("su 0 pm enable " + SVC), time.sleep(5), only())),
       ("install over it", lambda: (adb("install", "-r", "-g", "apks/extras-debug.apk", t=300), time.sleep(6), only())),
       ("remove it, install, on", lambda: (sh("pm uninstall sa.urtv.extras"), time.sleep(6), adb("install", "-r", "-g", "apks/extras-debug.apk", t=300), time.sleep(6), only())),
       ("restart", lambda: (reboot(), only()))]
def row(tag):
    for n, f in ROW:
        note(f"cure {tag} {n}"); f(); ok = bound(20); say(f"RESULT {tag}: {n}: runs {ok}; list {lst()} | {line()}"); dump(re.sub(r"\\W+", "-", tag + "-" + n))
        if ok: return n
def ready(): return [sh(f"pm path {p}")[:60] for p in ("sa.urtv.home", "sa.urtv.screensaver", "sa.urtv.extras")]
for r in (1, 2):
    note(f"round {r} good setup"); s.setup(); say(f"RESULT round {r}: the first setup, {tv.out('run-as sa.urtv.home cat files/setup/home-trial.txt').split()[:6]}; runs {running()} | {line()}")
    note(f"round {r} removal"); s.fresh(); say("   removed; list", lst(), "|", line()); dump(f"r{r}-removed")
    if r == 1:   # is it the removal that breaks it? the apps by hand, no setup
        install(); only(); ok = bound(25); say(f"RESULT round 1: installed again by hand and on: runs {ok} | {line()}"); dump("r1-by-hand")
        if not ok: say("RESULT cured by:", row("by hand after the setup")); reboot(); continue
        s.fresh()
    note(f"round {r} second setup"); s.setup(); st = tv.out('run-as sa.urtv.home cat files/setup/home-trial.txt').split()[:6]; say(f"RESULT round {r}: the second setup, {st}; runs {running()} | {line()}"); dump(f"r{r}-second")
    if not running(): say("RESULT cured by:", row("after the second setup"))
    reboot()
say("THE END")
