"""20 the person who gets ONE link: 4.3.8 is on the TV (home and screensaver, their settings), beside the TV's own home; only the new home app is downloaded over it, on the TV.
The half-new TV has to work: the home opens with its settings, the screensaver starts, the setup runs to its end with the old screensaver (the public one is 4.3.8 too: nothing newer to fetch), and the full update later lands on both."""
import functools
import http.server
import threading
import time
import s12_download as d
from tvlib import *


def old_tv(real=d.fresh):
    real()
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result("20 the old TV", "BROKEN", f"{apk}: {o}")
    out(f"am start -W -n {HOME_ACT}", 90)
    time.sleep(12)
    saver(f"--es city '{RIYADH}' --es home_panel stocks,verse --es accent teal --es lang {LANG}")
    open_home(6)
    shot("20-before-438")
    go_home()
    time.sleep(3)


def half(tag, new="", only_home=False, real=d.get_all):
    was = saver_get()
    if not real(tag, new, only_home):
        return False
    if only_home and not STATE.get("half"):
        STATE["half"] = True
        codes = d.on_tv(HOME)[1], d.on_tv(SAVER)[1]
        saver("--es start same")
        out(f"am start -W -n {HOME_ACT}", 90)
        time.sleep(15)
        look, f = shot("20-half-home"), front()
        dump("20-half-home")
        lines = lambda t: {k: v for k, _, v in (l.partition(":" if ":" in l else "=") for l in t.splitlines()) if k.strip() in ("city", "home_panel", "accent", "lang")}
        lost = {k: (v, lines(saver_get()).get(k)) for k, v in lines(was).items() if lines(saver_get()).get(k) != v}
        good = codes[0] > codes[1] > 0 and not blank(look) and f.startswith("sa.urtv.") and not lost
        result("20 only the home app is new: the home opens with the old screensaver", "PASS" if good else "FAIL", f"home {codes[0]}, screensaver {codes[1]}; {f}, {look[0]:.0%} black; settings that changed: {lost or 'none'}")
        judge("20 remote, 20 keys, on the half-new home", walk(20))
        for name, cmd in (("settings", f"am start -W -n {SAVER}/.SettingsActivity"), ("screensaver", "cmd dreams start-dreaming || am start -W -n com.android.systemui/.Somnambulator")):
            out(cmd, 60)
            time.sleep(12)
            look, f = shot("20-half-" + name), front()
            result(f"20 the old {name} beside the new home", "FAIL" if blank(look) and name == "settings" else "INFO", f"{f} in front, {look[0]:.0%} black")
            key("BACK")
            time.sleep(3)
        d.go_home()
    return True


def run():
    d.Files.REL = {"urtv-screensaver.apk": "old-app-debug.apk", "urtv-extras.apk": "none", "urtv-home.apk": "old-launcher-debug.apk"}   # what the public channel holds before the release: no add-on yet
    d.fresh, d.get_all = old_tv, half
    STATE["off_before"] = d.off_apps()
    ok, o = install("downloader.apk")
    if not ok:
        result("20 the downloader", "BROKEN", o)
        return
    out(f"appops set {d.DL} REQUEST_INSTALL_PACKAGES allow; settings put global verifier_verify_adb_installs 0; settings put global package_verifier_user_consent -1")
    web = http.server.ThreadingHTTPServer(("0.0.0.0", d.PORT), functools.partial(d.Files, directory=APKS))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    try:
        d.setup()
    finally:
        web.shutdown()
