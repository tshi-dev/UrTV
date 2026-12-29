"""19 the city that changed by itself (the owner, 25 December 2026: «Riyadh, and later something else; or Bahrain, and then somewhere else»): a city is chosen once and then the TV goes through what
a TV goes through. After each of it four places must say the same: the screensaver's settings, its kept copy, the place our home counts the prayers for, and the place the adhan alarm was set for.
  it starts on 4.3.8 with Bahrain chosen, and the new build goes over it; then the settings file is lost, apps are killed, the screensaver is switched off, the TV restarts, its clock's zone is
  another country's, it has no internet; then other cities of the world, each with a restart right after the choice; and at the very end the power itself is cut."""
import os
import re
import time
import s13_pages
from tvlib import *

WANT = {}   # name, latitude, longitude, zone, method of the city chosen last
CITIES = (("الدار البيضاء", 33.5731, -7.5898, "Africa/Casablanca", 21), ("جاكرتا", -6.2146, 106.8451, "Asia/Jakarta", 20), ("نيويورك", 40.7143, -74.0060, "America/New_York", 2),
          ("صور", 22.5667, 59.5289, "Asia/Muscat", 100), ("لندن", 51.5085, -0.1257, "Europe/London", 15), ("الرياض", 24.6877, 46.7219, "Asia/Riyadh", 4))


def want(name, lat, lon, zone, method):
    WANT.update(name=name, lat=lat, lon=lon, zone=zone, method=method)


def kept(pkg, name):
    """one of the app's own small files, as it is on the disk (a debug build lets us read it)"""
    x = out(f"run-as {pkg} cat shared_prefs/{name}.xml")
    return {k: v.replace("&amp;", "&").replace("&quot;", '"') for k, v in re.findall(r'<string name="([^"]+)">(.*?)</string>', x, re.S)}


def near(a, b):
    try:
        return abs(float(a) - b) < 0.0002
    except (TypeError, ValueError):
        return False


def says():
    """what each of the four says: (all right, the words)"""
    s, k = kept(SAVER, "settings"), kept(SAVER, "city_keep")
    place = dict(p.split("=", 1) for p in kept(HOME, "place").get("fragment", "").split("&") if "=" in p)
    alarm = kept(HOME, "tilawah").get("sched_identity", "")
    a = alarm.split("|")
    al = a[0].split(",") + [""]
    w = WANT
    ok = {"settings": s.get("cityName") == w["name"] and near(s.get("cityLat"), w["lat"]) and near(s.get("cityLon"), w["lon"]),
          "kept copy": k.get("cityName") == w["name"] and near(k.get("cityLat"), w["lat"]),
          "home": near(place.get("lat"), w["lat"]) and near(place.get("lon"), w["lon"]) and place.get("tz", "").replace("%2F", "/") == w["zone"],
          "alarm": near(al[0], w["lat"]) and near(al[1], w["lon"]) and len(a) > 3 and a[1] == w["zone"] and a[3] == str(w["method"])}
    return ok, f"settings {s.get('cityName')} {s.get('cityLat')}; kept {k.get('cityName')} {k.get('cityLat')}; home {place.get('lat')} {place.get('tz')} {place.get('pm')}; alarm {alarm or 'none'}"


def check(what, secs=100, need=("settings", "kept copy", "home", "alarm")):
    """asked again until all agree or the time is over: the home looks at the alarm once a minute. A wrong CITY at any moment is what the test looks for, so it is counted too"""
    t, wrong = time.monotonic(), []
    while True:
        ok, words = says()
        if all(ok[n] for n in need):
            break
        if time.monotonic() - t > secs:
            break
        time.sleep(5)
    left = [n for n in need if not ok[n]]
    result(f"19 {what}", "FAIL" if left else "PASS", (f"not {WANT['name']}: {', '.join(left)}; " if left else f"{WANT['name']} everywhere after {time.monotonic() - t:.0f} s; ") + words)
    return not left


def restart(what, cmd=None):
    if cmd:
        sh(cmd, 15)
    else:
        adb("reboot")
    if wait_boot() is None:
        result(f"19 {what}", "SKIP", "the emulator did not come back: the machine, not the app")
        return False
    out("logcat -G 8M")
    wait_front(HOME, 90)
    time.sleep(10)
    if not front().startswith("sa.urtv."):
        open_home(8)
    return check(what)


def zone(z):
    return out(f"cmd alarm set-timezone {z}; service call alarm 3 s16 {z}; setprop persist.sys.timezone {z}; getprop persist.sys.timezone").strip().split("\n")[-1]


def run():
    old = os.path.exists(f"{APKS}/old-launcher-debug.apk")
    out(f"pm uninstall {HOME}")
    out("am start -W -a android.settings.SETTINGS", 60)   # does this image answer the Home key at all (Android 8's does not)? Then go_home() sends the Home intent
    time.sleep(4)
    key("HOME")
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()
    result("19 the Home key without UrTV", "INFO", "works" if STATE["home_key"] else "this image does not answer it: the Home intent is sent instead")
    out(f"pm uninstall {SAVER}")
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk") if old else ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result("19 install", "FAIL", f"{apk}: {o}")
            return
    make_default()
    open_home(12)
    want("المنامة", 26.2154, 50.5832, "Asia/Bahrain", 8)
    said = saver(f"--es city '{WANT['name']}' --es lang {LANG}")
    out(f"am broadcast -n {HOME}/.tilawah.MusicReceiver -a {HOME}.ADHAN_ON")
    time.sleep(8)
    if old:
        check("4.3.8 with Bahrain chosen", 100, ("settings", "home", "alarm"))
        for apk in ("app-debug.apk", "launcher-debug.apk"):
            ok, o = install(apk)
            if not ok:
                result("19 the update installs", "FAIL", f"{apk}: {o}")
                return
        time.sleep(5)
        go_home()
        wait_front(HOME, 40)
        check("the new build over 4.3.8, nothing chosen again")
    else:
        say("4.3.8 is not here: " + said[:80])
        check("Bahrain chosen")
    # the settings file is lost, whole (what some TCL TVs did after a power cut)
    out(f"am force-stop {SAVER}; run-as {SAVER} rm -f shared_prefs/settings.xml shared_prefs/settings.xml.bak")
    go_home()
    out(f"am start -W -n {SAVER}/.MainActivity")
    time.sleep(25)
    shot("19-saver-after-loss")
    go_home()
    check("the screensaver's settings file was lost")
    # only the city was lost: the file is there, without its five lines
    out(f"am force-stop {SAVER}; run-as {SAVER} sed -i '/\"city[A-Z][a-z]*\"/d' shared_prefs/settings.xml")
    gone = kept(SAVER, "settings").get("cityName")
    go_home()
    out(f"am start -W -n {SAVER}/.MainActivity")
    time.sleep(20)
    go_home()
    check(f"only the city was lost from the file (then it said {gone})")
    for n in range(4):
        kill9(SAVER)
        kill9(HOME)
        go_home()
        time.sleep(5)
    check("both apps killed four times")
    # the screensaver does not answer at all: the home and the alarm stay where they were, at a cold start too
    out(f"pm disable-user --user 0 {SAVER}; am force-stop {HOME}")
    go_home()
    time.sleep(70)
    check("the screensaver switched off, the home started again", 30, ("settings", "home", "alarm"))
    if not restart_off():
        return
    was = zone("America/Los_Angeles")
    if not restart(f"the TV's own clock in another country ({was}), and a restart"):
        return
    zone("Asia/Riyadh")
    out("svc wifi disable; svc data disable")
    if not restart("no internet, and a restart"):
        return
    out("svc wifi enable; svc data enable")
    saver("--es lang en")
    time.sleep(5)
    saver("--es lang ar")
    for look in ("light", "dark"):
        saver(f"--es appearance {look}")
        time.sleep(5)
    for apk in ("next-app-debug.apk", "next-launcher-debug.apk"):
        if os.path.exists(f"{APKS}/{apk}"):
            install(apk)
    time.sleep(4)
    go_home()
    check("the language and the look changed twice, and another update over it")
    for c in CITIES:
        want(*c)
        a = saver(f"--es city '{c[0]}'")
        if a.startswith("error"):
            result(f"19 {c[0]} is chosen", "FAIL", a)
            continue
        if not restart(f"{c[0]} chosen, and the TV restarts at once"):
            return
    shot("19-riyadh")
    # R-1031: another authority's calculation and the Hanafi Asr, chosen by hand: the alarm is set for them, they stay after a restart, and automatic brings the country's own back
    want("لاهور", 31.5580, 74.3507, "Asia/Karachi", 1003)
    said = saver("--es city 'لاهور' --es prayermethod 3 --es asr hanafi")
    if said.startswith("error"):
        result("19 the Hanafi Asr and another calculation in Lahore", "FAIL", said)
    elif restart("Lahore with the World League's calculation and the Hanafi Asr, and a restart"):
        out(f"am start -W -n {SAVER}/.MainActivity")
        time.sleep(15)
        shot("19-lahore-saver")
        go_home()
        time.sleep(4)
        shot("19-lahore-home")
        s13_pages.dialogs("pray")   # the list of every calculation, and «وقت العصر», as a person opens them
        go_home()
        time.sleep(4)
        if "RescueActivity" in front():   # nine quick restarts in a row: the home asks first, as it should, and nobody else sets the alarm while it asks. A person presses its first button
            key("DPAD_CENTER")
            time.sleep(8)
        for _ in range(4):   # «وش الجديد» may stand over the home after an update: a person leaves it with Back, and only the home sets the alarm
            if front().startswith(f"{HOME}/.MainActivity"):
                break
            key("BACK")
            time.sleep(4)
        say("in front: " + front())
        WANT["method"] = 1
        saver("--es prayermethod auto --es asr standard")
        check("automatic again, and the usual Asr")
    # the power itself: no goodbye to anything, two seconds after the choice
    if "root" not in adb("root", timeout=30)[1].replace("cannot run as root", "") or out("id -u").strip() != "0":
        result("19 the power is cut two seconds after the choice", "INFO", "this image does not let the test cut the power")
        return
    want("المنامة", 26.2154, 50.5832, "Asia/Bahrain", 8)
    saver(f"--es city '{WANT['name']}'")
    time.sleep(2)
    restart("the power is cut two seconds after Bahrain is chosen", "echo 1 > /proc/sys/kernel/sysrq; echo b > /proc/sysrq-trigger")


def restart_off():
    """a restart with the screensaver still off, then on again"""
    adb("reboot")
    if wait_boot() is None:
        result("19 a restart with the screensaver off", "SKIP", "the emulator did not come back: the machine, not the app")
        return False
    out("logcat -G 8M")
    wait_front(HOME, 90)
    time.sleep(40)
    check("a restart with the screensaver still off", 60, ("settings", "home", "alarm"))
    shot("19-saver-off")
    out(f"pm enable {SAVER}")
    time.sleep(20)   # Android writes this down ten seconds later, and the next restart is a hard one: three of the first four TVs came up with the screensaver still off
    go_home()
    return check("the screensaver switched on again")
