"""21 the person whose remote died with 4.3.8 (every button, only a mouse still works): UrTV 4.3.8 is the TV's home and the TV's own home is off, as its setup left it. Only the new home app is
downloaded over it, with the mouse; no key is ever pressed until the TV's own home is back.
  mouse   the mouse moves on our home: it asks «ريموتك ما يشتغل؟», two clicks and the TV's own home is back and on; then the setup, which tries the remote this time (CELL_FACTORY empty)
  cuts    nothing works at all: the power is cut again and again until the TV's own home is there by itself (CELL_FACTORY=cuts)"""
import functools
import http.server
import os
import subprocess
import threading
import time
import s12_download as d
import s17_dead
from tvlib import *

DEAD = ("ريموتك ما يشتغل؟", "ريموتي ما يشتغل", "رجّع الشاشة الأصلية", "رجّع الواجهة الأصلية")


def mouse(nodes, texts, last=True):
    hit = [n for n in nodes if d.first(n) in [t.lower() for t in texts]]
    if hit:
        n = hit[-1 if last else 0]
        out(f"input mouse tap {n[2]} {n[3]}")
        return n[0].split("\n")[0]
    return ""


def old_home():
    d.fresh()
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result("21 the old TV", "BROKEN", f"{apk}: {o}")
            return False
    r, _ = make_default()
    open_home(12)
    saver(f"--es city '{RIYADH}' --es home_panel stocks,verse --es lang {LANG}")
    open_home(5)
    shot("21-before-438")
    result("21 4.3.8 is the TV's home", "INFO", f"HOME resolves to {r}; the TV's own homes, off: {STATE['off']}")
    return True


def update():
    """downloaded and installed with the mouse alone"""
    before, t = d.on_tv(HOME)[0], time.monotonic()
    out(f"appops write-settings; am start -n {d.DL}/.Main --es url http://10.0.2.2:{d.PORT}/launcher-debug.apk")
    while time.monotonic() - t < 240:
        time.sleep(3)
        if d.on_tv(HOME)[0] != before:
            break
        mouse([n for n in d.nodes() if any(x in n[7] for x in ("packageinstaller", "vending", "gms"))], d.INSTALL)
    ok = d.on_tv(HOME)[0] != before
    time.sleep(6)
    mouse(d.nodes(), ("done", "تم"))
    time.sleep(15)
    shot("21-updated")
    result("21 only the new home app, with the mouse alone", "PASS" if ok and d.on_tv(HOME)[1] > d.on_tv(SAVER)[1] else "FAIL", f"home {d.on_tv(HOME)[1]}, screensaver {d.on_tv(SAVER)[1]}; {front()} in front, state {d.trust()[0]}, HOME resolves to {resolves()}")
    return ok


def by_mouse():
    names = tuple(dict.fromkeys([words(w) for w in DEAD] + list(DEAD)))
    seen, clicks, t, back = [], [], time.monotonic(), ""
    if not front().startswith(HOME):
        out(HOME_ICON, 60)   # UrTV's tile, clicked with the mouse
        time.sleep(10)
    while time.monotonic() - t < 240 and not back:
        w, h = STATE.get("wh") or (960, 400)
        out(f"input mouse motionevent MOVE {w // 2} {h // 2} 2> /dev/null; input mouse swipe {w // 2} {h // 2} {w // 2 + 60} {h // 2 + 30} 200")
        time.sleep(4)
        d.prompts()
        ns = d.nodes()
        seen += [n[0].split("\n")[0] for n in ns if n[0] and n[0].lower().startswith(tuple(x.lower() for x in names)) and n[0].split("\n")[0] not in seen]
        f = front()
        if not f.startswith("sa.urtv.") and f != "none" and "systemui" not in f and "UsbDebugging" not in f and clicks:
            time.sleep(10)
            back = front() if not front().startswith("sa.urtv.") else ""
            continue
        yes = mouse(ns, [words(DEAD[2]), DEAD[2]]) or mouse(ns, [words(DEAD[3]), DEAD[3], words(DEAD[1]), DEAD[1]]) or (mouse(ns, [words("إيه"), "إيه", words("رجّعها"), "رجّعها"]) if clicks else "")
        if yes:
            shot(f"21-click-{len(clicks)}")
            clicks.append(yes)
            time.sleep(6)
            if yes in (words(DEAD[2]), DEAD[2]):   # R-1051: one press is enough, the home that was off opens by itself when it is on (a second press only when that did not happen)
                opened = next((True for _ in range(24) if time.sleep(3) or d.prompts() or not (front().startswith("sa.urtv.") or front() == "none" or "systemui" in front() or "UsbDebugging" in front())), False)
                result("21 R-1051: one press opens the TV's own home", "PASS" if opened else "FAIL", f"{front()} in front {time.monotonic() - t:.0f} s after the start, press {len(clicks)}")
        elif len(clicks) == 0:
            shot("21-mouse-moved")
    look = shot("21-own-home-back")
    still = sorted(set(STATE["off"]) & d.off_apps())
    out("am start -a android.settings.SETTINGS")   # another page in front first, else the key proves nothing
    time.sleep(4)
    key("HOME")   # the first key: the remote lives again with the TV's own home
    time.sleep(6)
    STATE["home_key"] = "settings/" not in front()   # an image that does not answer the key (Android 8.0): the Home intent is sent from here on, in the setup's trial too (tvlib.go_home)
    if not STATE["home_key"]:
        go_home()
        time.sleep(6)
    h = front()
    good = back and not blank(look) and not still and not h.startswith(HOME)
    result("21 the mouse alone brings the TV's own home back", "PASS" if good else "FAIL", f"our words: {seen}; clicked {clicks}; {back or front()} after {time.monotonic() - t:.0f} s; the TV's own homes still off: {still or 'none'}; the Home button opens {h}; state {d.trust()}")
    return good


def written():
    """our key among those the TV knows, where this image lets the computer be root"""
    subprocess.run(["adb", "root"], capture_output=True, timeout=60)
    adb("wait-for-device", timeout=60)
    adb("push", "/tmp/urtvkey.pub", "/data/local/tmp/adb_keys")
    out("(echo; cat /data/local/tmp/adb_keys; echo) >> /data/misc/adb/adb_keys; chown system:shell /data/misc/adb/adb_keys; chmod 640 /data/misc/adb/adb_keys; rm /data/local/tmp/adb*key*")
    there = open("/tmp/urtvkey.pub").read()[:60] in out("cat /data/misc/adb/adb_keys 2> /dev/null")
    subprocess.run(["adb", "unroot"], capture_output=True, timeout=60)
    time.sleep(6)
    adb("wait-for-device", timeout=60)
    return there


def asked():
    """an image as closed as a shop's TV: a second adb of this machine comes with the app's key, the TV asks, «always allow» is pressed: what the person did in 4.3.8's setup"""
    subprocess.run("rm -rf /tmp/urtvadb; mkdir -p /tmp/urtvadb/.android; cp /tmp/urtvkey /tmp/urtvadb/.android/adbkey; cp /tmp/urtvkey.pub /tmp/urtvadb/.android/adbkey.pub", shell=True)
    env = dict(os.environ, HOME="/tmp/urtvadb", ADB_LOCAL_TRANSPORT_MAX_PORT="5553", ADB_USB="0", ANDROID_ADB_SERVER_PORT="5038")
    env.pop("ADB_VENDOR_KEYS", None)
    other = lambda *a: subprocess.run(["adb", *a], env=env, capture_output=True, text=True, timeout=60).stdout
    adb("forward", "tcp:5599", "tcp:5555")
    other("connect", "127.0.0.1:5599")
    said = ""
    for _ in range(15):
        time.sleep(2)
        said = other("devices").replace("List of devices attached", "").strip()
        if said.endswith("device"):
            break
        d.prompts()
    other("kill-server")
    adb("forward", "--remove", "tcp:5599")
    return " ".join(said.split())


def known_key():
    """as after 4.3.8's setup on the TV itself: the app has a key and the TV said «always allow» to it"""
    k = "/tmp/urtvkey"
    subprocess.run(f"rm -f {k}*; adb keygen {k} && openssl pkcs8 -topk8 -nocrypt -in {k} -outform DER -out {k}.priv && openssl rsa -in {k} -pubout -outform DER -out {k}.spki", shell=True, capture_output=True, timeout=60)
    said = d.own_adb()
    for f, n in ((k + ".priv", "adbkey"), (k + ".spki", "adbkey.pub")):
        adb("push", f, "/data/local/tmp/" + n)
    out("chmod 644 /data/local/tmp/adbkey /data/local/tmp/adbkey.pub")
    for n in ("adbkey", "adbkey.pub"):
        out(f"run-as {HOME} sh -c 'mkdir -p files; cat /data/local/tmp/{n} > files/{n}'")
    said += "; written" if written() else "" if STATE.get("bridge") else f"; the TV was asked: {asked()}"
    if STATE.get("bridge"):
        import adbbridge
        adbbridge.up()
    return f"{said}; the app's files: " + " ".join(out(f"run-as {HOME} ls -l files/adbkey files/adbkey.pub").split())


def run():
    d.Files.REL = {"urtv-screensaver.apk": "old-app-debug.apk", "urtv-extras.apk": "none", "urtv-home.apk": "old-launcher-debug.apk"}
    STATE["off_before"] = d.off_apps()
    ok, o = install("downloader.apk")
    if not ok:
        result("21 the downloader", "BROKEN", o)
        return
    out(f"appops set {d.DL} REQUEST_INSTALL_PACKAGES allow; settings put global verifier_verify_adb_installs 0; settings put global package_verifier_user_consent -1; settings put global development_settings_enabled 1; settings put global adb_enabled 1")
    web = http.server.ThreadingHTTPServer(("0.0.0.0", d.PORT), functools.partial(d.Files, directory=APKS))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    try:
        if not old_home() or not update():
            return
        if os.environ.get("CELL_FACTORY") == "cuts":
            result("21 our key is one the TV let in before", "INFO", known_key())
            s17_dead.later(True)
            result("21 after the cuts", "INFO", f"the TV's own homes still off: {sorted(set(STATE['off']) & d.off_apps()) or 'none'}; HOME resolves to {resolves()}; state {d.trust()}")
            return
        result("21 this TV's own adb", "INFO", d.own_adb() or "does not answer")
        if by_mouse():
            d.fresh, d.get_all = (lambda: None), (lambda *a, **k: True)   # as it is now: 4.4 over the old screensaver, the TV's own home in front
            d.setup()
    finally:
        web.shutdown()
