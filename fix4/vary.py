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

def ui(n=1):
    for _ in range(n): sh("uiautomator dump /sdcard/x.xml")
def gone(also=lambda: None):
    for p in ("sa.urtv.home", "sa.urtv.screensaver", "sa.urtv.extras"): sh(f"pm uninstall {p}")
    also(); time.sleep(8)
def only(): put(SVC); sh("settings put secure accessibility_enabled 1")
def v(name, on_, before=lambda: None, after_gone=lambda: None, after_install=lambda: None, during=False):
    note("vary " + name); install(); on_()
    if not bound(20): say("   not running at first:", name); reboot(); on_()
    if not bound(30): say("RESULT vary", name, ": no good state"); return
    before(); gone(after_gone); a = lst(); install(); after_install(); on_()
    if during:
        for _ in range(4): ui()
    b = bound(20); say(f"RESULT vary {name}: broken {not b}; list after the removal: {a}; now {lst()} | {line()}"); dump("vary-" + re.sub(r"\W+", "-", name))
    if not b:
        for n, f in (("off 4 s on", lambda: (put(""), time.sleep(4), only())), ("force-stop, on", lambda: (sh("am force-stop sa.urtv.extras"), time.sleep(3), only())), ("restart", lambda: (reboot(), only()))):
            f(); ok = bound(20); say(f"RESULT vary {name}: cure {n}: runs {ok}")
            if ok: break
    reboot()
say("API", sh("getprop ro.build.version.sdk"))
v("only ours in the list", only)
v("a screen reader before the removal", only, before=lambda: ui(3))
v("a screen reader while it is gone", only, after_gone=lambda: ui(3))
v("a screen reader between install and on", only, after_install=lambda: ui(3))
v("a screen reader while it turns on", only, during=True)
v("a screen reader at every step", only, before=lambda: ui(3), after_gone=lambda: ui(3), after_install=lambda: ui(3), during=True)
say("THE END")
