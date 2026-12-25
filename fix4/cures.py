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


def put(v): return sh(f"settings put secure enabled_accessibility_services '{v}'")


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
say("API", sh("getprop ro.build.version.sdk"), sh("getprop ro.build.fingerprint"))
adb("root"); time.sleep(5); adb("wait-for-device")
b = broken(); say("RESULT removed while it ran: broken", b, "|", line()); dump("broken")
won = []
if b:
    for name, f in SEQ:   # one after the other on the same broken TV, until one works
        f(); ok = bound(20); say(f"RESULT in a row: {name}: runs {ok}; list {lst()} | {line()}")
        if ok: won.append((name, f)); break
    dump("after-the-row")
    reboot()
    for name, f in won * 2 + [x for x in SEQ if x[0] not in [w[0] for w in won]][:9]:   # and alone, on a TV broken afresh
        b = broken()
        if not b: say(f"RESULT alone: {name}: this time not broken ({b})"); reboot(); continue
        f(); ok = bound(20); say(f"RESULT alone: {name}: runs {ok}; list {lst()} | {line()}"); reboot()
say("THE END")
