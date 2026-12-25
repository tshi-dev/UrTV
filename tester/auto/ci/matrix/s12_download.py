"""12 UrTV as a person gets it: an app on the TV downloads it, the TV's own installer installs it, and the person makes it the main screen on the TV itself.
It has to stay the main screen: after Home from other apps, after a wait, after restarts and after a newer build is downloaded over it.
  by hand  the person picks UrTV as the TV's Home; UrTV asks for the remote's trial, done here with keys only
  setup    only the home app is installed; «إعداد تلفزيوني» on the TV does the rest, no computer: it fetches the screensaver and the add-on, the extra apps go off inside the trial
  refuse   the same setup, but the person says «my remote does not work» after the apps went off: the TV's own home and every app come back
adb only watches and presses keys here. What the person does with a mouse or a settings switch and what had to be done by a command is said in the results."""
import adbbridge
import factory
import functools
import html
import http.server
import os
import re
import subprocess
import threading
import time
from tvlib import *

PORT = 8123
DL = "ci.urtv.downloader"
EXTRAS = "sa.urtv.extras"
TRIAL = "TrialActivity"
WAYS = {"KEYS": (7, 8, 1, 0), "KEYS_AFTER": (7, 8, 1, 0), "KEYS_LATE": (3, 0, 5, 8)}   # HomeTrial.Squares: WAYS[ordinal % 3]
INSTALL = ("install", "update", "install anyway", "تثبيت", "تحديث", "continue", "got it")
ALLOW = ("allow", "ok", "always allow", "السماح", "always allow from this computer", "yes")


class Files(http.server.SimpleHTTPRequestHandler):
    """the apks for the downloader, and this run's own «release» for the setup"""
    REL = {"urtv-screensaver.apk": "app-debug.apk", "urtv-extras.apk": "extras-debug.apk", "urtv-home.apk": "launcher-debug.apk"}

    def translate_path(self, path):
        if path.startswith("/rel/"):
            path = "/" + self.REL.get(path.rsplit("/", 1)[-1], "none")
        return super().translate_path(path)


def nodes():
    """(text, id, x, y, focused, checked, clickable, package) of what is on the screen"""
    x = ""
    for _ in range(3):
        out("rm -f /sdcard/m.xml; uiautomator dump /sdcard/m.xml", 60)
        x = out("cat /sdcard/m.xml", 30)
        if "<node " in x:
            break
        time.sleep(1)
    r = []
    for n in re.findall(r"<node [^>]*>", x):
        g = dict(re.findall(r'([\w-]+)="([^"]*)"', n))
        b = [int(v) for v in re.findall(r"-?\d+", g.get("bounds", ""))]
        if len(b) == 4 and b[2] > b[0] and b[3] > b[1]:
            r.append((re.sub("[\u200b-\u200f\u202a-\u202e\u2066-\u2069]", "", html.unescape(g.get("text", "") or g.get("content-desc", ""))), g.get("resource-id", ""), (b[0] + b[2]) // 2, (b[1] + b[3]) // 2, g.get("focused") == "true", g.get("checked") == "true", g.get("clickable") == "true", g.get("package", "")))
    return r


def tap(n):
    out(f"input tap {n[2]} {n[3]}")


def first(n):
    """a node's own words: the first line (the setup's rows say more under it)"""
    return n[0].strip().split("\n")[0].strip().lower()


def press(texts, tries=25):
    """the button with one of these words: OK when it has the focus, a click when it is on the screen, else one step down"""
    texts = [t.lower() for t in texts]
    for _ in range(tries):
        ns = nodes()
        hit = [n for n in ns if first(n) in texts]
        if hit:
            if hit[-1][4]:
                key("DPAD_CENTER")
            else:
                tap(hit[-1])
            return True
        key("DPAD_DOWN")
        time.sleep(0.4)
    return False


def tap_up(texts, tries=25):
    """press(), the other way: the button is above"""
    texts = [t.lower() for t in texts]
    for _ in range(tries):
        hit = [n for n in nodes() if first(n) in texts]
        if hit:
            key("DPAD_CENTER") if hit[-1][4] else tap(hit[-1])
            return True
        key("DPAD_UP")
        time.sleep(0.4)
    return False


def on_tv(pkg):
    """(when it was last installed, its versionCode): only the values, dumpsys writes «Broken pipe» beside them now and then (R-1007)"""
    d = out(f"dumpsys package {pkg}", 60)
    when, code = re.search(r"lastUpdateTime=([\d: -]+)", d), re.search(r"versionCode=(\d+)", d)
    return when.group(1).strip() if when else "", int(code.group(1)) if code else 0


def download(apk, pkg):
    """the TV's own way: fetched by an app on the TV, installed by the TV's installer after the person's OK. True, or what was seen"""
    before = on_tv(pkg)[0]
    out(f"am start -n {DL}/.Main --es url http://10.0.2.2:{PORT}/{apk}")
    seen, t = [], time.monotonic()
    while time.monotonic() - t < 240:
        time.sleep(3)
        now = on_tv(pkg)[0]
        if now and now != before:
            time.sleep(4)
            press(("done", "تم"), 1)
            return True, ""
        for n in nodes():
            if n[0] and n[0] not in seen:
                seen.append(n[0])
            if n[0].strip().lower() in INSTALL and any(x in n[7] for x in ("packageinstaller", "vending", "gms")):   # the installer's own buttons, or Play Protect's over it
                if n[4]:
                    key("DPAD_CENTER")
                else:
                    tap(n)
                break
    shot("12-install-stuck-" + pkg)
    return False, " | ".join(seen)[:300]


def trust():
    """the state UrTV itself keeps (HomeTrust): state and the trial's step"""
    d, t = [dict(re.findall(r"^(\w+)=(.*)$", out(f"run-as {HOME} cat files/setup/{n}.txt 2> /dev/null"), re.M)) for n in ("home-debt", "home-trial")]
    f = d if d.get("state") else t   # an open debt speaks first (HomeTrust.read)
    return f.get("state", "none"), f.get("step", ""), f.get("why", "")


def squares(step):
    """to the corner first, so a key that was lost changes nothing; then the lit ones in their order"""
    for k in ("UP", "UP", "LEFT", "LEFT"):
        key("DPAD_" + k)
    at = 0
    for to in WAYS[step]:
        r, c = to // 3 - at // 3, to % 3 - at % 3
        for k in ["DOWN" if r > 0 else "UP"] * abs(r) + ["RIGHT" if c > 0 else "LEFT"] * abs(c):
            key("DPAD_" + k)
        key("DPAD_CENTER")
        at = to


def counted(ns):
    """the squares' own count is on the page: «٢ / ٤», since 24 Dec «٢ من ٤»"""
    return any("/" in n[0] and len(n[0].strip()) < 8 or re.fullmatch(r"\S{1,2} (?:من|of) \S{1,2}", n[0].strip()) for n in ns)


def trial_step(done):
    """one look at the trial, and what the person would do now; done: the steps already answered"""
    f = front()
    state, step, _ = trust()
    if TRIAL not in f and not (state == "TRIAL" and step in ("HOME", "HOME_AGAIN")):
        return
    if state != "TRIAL":
        if TRIAL in f and done.get("ask", 0) < 3:
            time.sleep(1.5)
            shot(f"12-trial-ask{done.get('ask', 0) or ''}")
            key("DPAD_CENTER")
            done["ask"] = done.get("ask", 0) + 1   # more than one: an OK was lost
            time.sleep(6)
        return
    if step in WAYS and TRIAL in f:
        time.sleep(1.5 if not done.get(step) else 8)   # answered already: the app is at work and its next page comes, a second set of keys would land there
        if done.get(step) and (trust()[1] != step or TRIAL not in front() or not counted(nodes())):
            return
        if done.get(step, 0) == 0:
            shot("12-trial-" + step.lower())
        squares(step)
        done[step] = done.get(step, 0) + 1
    elif step in ("HOME", "HOME_AGAIN") and done.get(step, 0) < 3 and TRIAL in f:
        time.sleep(1.5)
        go_home()
        done[step] = done.get(step, 0) + 1
        time.sleep(8)


def do_trial(secs=600):
    done, t = {}, time.monotonic()
    while time.monotonic() - t < secs:
        state, step, why = trust()
        if state in ("PASSED", "FAILED"):
            return state, f"{why or step} after {time.monotonic() - t:.0f} s, {done}"
        if done and state == "NONE" and TRIAL not in front():
            return "NONE", f"the trial was left, {done}"
        trial_step(done)
        time.sleep(2)
    return trust()[0], f"no end in {secs} s, {done}, {front()}"


def ours_in_front(secs=20):
    ours = (HOME + "/.MainActivity", SAVER + "/.StartActivity")   # our home, or our welcome over it until the person went through it
    t = time.monotonic()
    while time.monotonic() - t < secs and not front().startswith(ours):
        time.sleep(1)
    time.sleep(4)   # one that came and was taken away again does not count
    f = front()
    if f.startswith(ours) and STATE.get("factory") and "key" in STATE["factory"]["habit"]:   # Android 11 and older hold this maker's home back for 5 s after Home: it comes now, and ours has to come back over it
        time.sleep(7)
        f = front()
    return f.startswith(ours), f


def stays(tag):
    """Home from another app, three times, then after two minutes"""
    bad, asked = [], 0
    for n in range(4):
        if n == 3:
            time.sleep(120)
        out("am start -W -a android.settings.SETTINGS", 60)
        time.sleep(4)
        go_home()
        ok, f = ours_in_front()
        if not ok and ".profile.chooser." in f and holder() == HOME and not asked:   # Google TV's «who is watching» in place of its home (as after a start, below): nobody answers it here; one more press has to bring ours
            asked += 1
            go_home()
            ok, f = ours_in_front()
        if not ok:
            bad.append(f"press {n + 1}: {f}")
    look = shot(f"12-{tag.replace(' ', '-').replace(':', '')}")
    if blank(look):
        bad.append(f"{look[0]:.0%} black")
    result(f"12 {tag}: Home opens UrTV", "FAIL" if bad else "PASS", "; ".join(bad) or f"4 of 4 presses, the last after two minutes{', once after Google TV asked who is watching' if asked else ''}; HOME resolves to {resolves()}, held by {holder()}, state {trust()[0]}")
    return not bad


def restart(tag):
    adb("reboot")
    if wait_boot() is None:
        result(f"12 {tag}", "SKIP", "the emulator did not come back: the machine, not the app")
        return False
    out("logcat -G 8M")
    if STATE.get("bridge"):
        adbbridge.up()
    ok, f = ours_in_front(90)
    time.sleep(40)   # what our boot receivers do, and the TV's own home, have had their time
    f = front()
    ok = f.startswith((HOME + "/.MainActivity", SAVER + "/.StartActivity"))
    maker = STATE.get("factory") and "boot" in STATE["factory"]["habit"] and f.startswith(STATE["factory"]["home"])   # this maker opens its own home by itself after a start: the Home key has to bring ours (stays)
    chooser = ".profile.chooser." in f and holder() == HOME   # Google TV asks who is watching after a start (a parent's gate too, so ours does not cover it): one press of Home from there has to bring ours
    if chooser:
        shot(f"12-{tag.replace(' ', '-').replace(',', '')}-who-is-watching")
        go_home()
        chooser = ours_in_front(15)[0]
        f += f", Google TV's question; then Home opens ours: {chooser};"
    result(f"12 {tag}: UrTV comes up by itself", "PASS" if ok else "INFO" if maker or chooser else "FAIL", f"{f} in front, HOME resolves to {resolves()}, held by {holder()}, state {trust()[0]}")
    return ok


def off_apps():
    return set(re.findall(r"^package:(\S+)", out("pm list packages -d", 60), re.M))


def fresh():
    for p in off_apps() - STATE.get("off_before", off_apps()):
        out(f"pm enable {p}")
    out("rm -f /data/local/tmp/urtv-apps-back")
    if not STATE.get("factory"):
        out("pm enable com.google.android.tvlauncher; pm enable com.google.android.apps.tv.launcherx")   # the TV's own home first, whatever the setup did
    for p in (HOME, SAVER, EXTRAS):
        out(f"pm uninstall {p}")
    if STATE.get("factory"):
        own = STATE["factory"]["home"]
        out(f"cmd role add-role-holder --user 0 android.app.role.HOME {own}; cmd package set-home-activity --user 0 {own}/ci.factory.home.Desk")
    time.sleep(3)
    go_home()
    time.sleep(5)


def get_all(tag, new="", only_home=False):
    out(f"appops set {DL} REQUEST_INSTALL_PACKAGES allow; appops write-settings")   # a TV that is switched off soon after may forget the switch (Android 14, factory g)
    for apk, pkg in (("app-debug.apk", SAVER), ("launcher-debug.apk", HOME))[only_home:]:
        was = on_tv(pkg)[1]
        ok, why = download(new + apk, pkg)
        if ok and new == "next-" and on_tv(pkg)[1] <= was:
            ok, why = False, f"installed, but the version is still {on_tv(pkg)[1]}"
        if not ok:
            result(f"12 {tag}: downloaded and installed on the TV", "FAIL", f"{new}{apk}: the installer did not finish: {why}; the TV reaches this machine: {bool(out(f'echo GET / | toybox nc -w 4 10.0.2.2 {PORT} | head -c 9', 15).strip())}, online {online()}")
            return False
    how = " ".join(out(f"dumpsys package {HOME} | grep -iE 'installerPackageName|installInitiat|packageSource|versionCode'").split())
    result(f"12 {tag}: downloaded and installed on the TV", "FAIL" if "installerPackageName=null" in how.replace(" ", "") else "PASS", how[:300])
    return True


def holder():
    """who holds the HOME role (Android 10+): a Google TV resolves HOME to its own home whoever holds it"""
    h = out("cmd role get-role-holders android.app.role.HOME 2> /dev/null").strip()
    if re.fullmatch(r"[\w.]+", h):
        return h
    m = re.search(r"name=android\.app\.role\.HOME\s+(?:fallback\S*\s+)?holders=([\w.]+)", out("dumpsys role 2> /dev/null", 60))   # Android 10 to 13: no such command
    return m.group(1) if m else "not known"


def ours_is_home():
    return resolves().startswith(HOME) or HOME in holder()


def pick_by_hand():
    """the person makes UrTV the TV's Home in the TV's own settings; an image with no such page: the same choice by a command, and said so"""
    names = ("تلفزيونك", "urtv")
    for act in ("android.settings.HOME_SETTINGS", "android.settings.MANAGE_DEFAULT_APPS_SETTINGS"):
        o = out(f"am start -W -a {act}", 60)
        time.sleep(4)
        if "Error" in o or "unable to resolve" in o:
            continue
        for _ in range(12):
            hit = [n for n in nodes() if n[0].strip().lower().startswith(names) and "sa.urtv" not in n[7]]
            if hit:
                shot("12-pick")
                tap(hit[0])
                time.sleep(3)
                press(ALLOW, 1)
                if ours_is_home():
                    return "in the TV's settings"
                break
            key("DPAD_DOWN")
    out(f"cmd role add-role-holder --user 0 android.app.role.HOME {HOME}; cmd package set-home-activity --user 0 {HOME_ACT}")
    return "by a command (this image has no page for it)"


def prompts():
    """the TV's own «Allow USB debugging?»"""
    f = front()
    if "UsbDebugging" not in f and "systemui" not in f:
        return
    ns = nodes()
    for n in ns:
        if n[0].lower().startswith("always allow") and not n[5]:
            tap(n)
            time.sleep(1)
    for n in ns:
        if n[0].strip().lower() in ("allow", "ok", "السماح"):
            tap(n)
            return


def own_adb():
    """does this TV's adb answer on its own port, as a real TV's does with «USB debugging» on? An emulator's may listen for the computer only: then it is told to listen there too"""
    probe = "cat /proc/net/tcp /proc/net/tcp6 2> /dev/null | grep -q ':15B3 .* 0A ' && echo OPEN; (toybox nc -w 3 127.0.0.1 5555 < /dev/null > /dev/null 2>&1 && echo OPEN) || echo CLOSED"
    if "OPEN" in out(probe, 15):
        return "open"
    for cmd in ("setprop service.adb.listen_addrs vsock:5555,tcp:5555", "setprop service.adb.tcp.port 5555"):
        subprocess.run(["adb", "root"], capture_output=True, timeout=60)
        adb("wait-for-device", timeout=60)
        out(f"su 0 {cmd} || {cmd}; (sleep 1; su 0 setprop ctl.restart adbd || setprop ctl.restart adbd) > /dev/null 2>&1 &")
        time.sleep(10)
        adb("wait-for-device", timeout=60)
        if "OPEN" in out(probe, 15):
            subprocess.run(["adb", "unroot"], capture_output=True, timeout=60)   # a person's TV gives the app a plain shell, never root
            time.sleep(6)
            adb("wait-for-device", timeout=60)
            if "OPEN" in out(probe, 15):
                return "opened with " + cmd
    adbbridge.start()   # Android 11 and older images: their adb hears the computer only
    STATE["bridge"] = True
    return "through the computer (no permission question)" if "OPEN" in out(probe, 15) else ""


def by_hand():
    fresh()
    if not get_all("by hand"):
        return
    out(f"am start -W -n {HOME_ACT}", 90)   # its tile among the apps
    time.sleep(15)
    shot("12-first-open")
    how = pick_by_hand()
    go_home()
    time.sleep(8)
    shot("12-first-home")
    f = front()
    if not f.startswith(HOME):   # the TV's own home stands above every other for the Home button (its priority), whatever the person picked
        out(f"am start -W -n {HOME_ACT}", 60)
        ok, app = ours_in_front()
        result("12 by hand", "INFO" if ok else "FAIL", f"UrTV picked {how}, holder {holder() or 'not known'}, but this TV's Home button opens {f}; UrTV opens as an app: {app}. The setup is the way")
        return
    state, why = do_trial()
    result("12 by hand: the remote's trial", "PASS" if state == "PASSED" else "FAIL", f"UrTV picked {how}; {state}: {why}; now {front()}, HOME resolves to {resolves()}, held by {holder()}")
    if state != "PASSED":
        return
    stays("by hand")
    restart("by hand, restart 1")
    stays("by hand after a restart")
    update("by hand")


def update(tag):
    if os.path.exists(f"{APKS}/next-launcher-debug.apk") and get_all(tag + ", a newer build over it", "next-"):
        go_home()
        stays(tag + " after the update")
        restart(tag + " after the update, restart 2")
        stays(tag + " after the update and the restart")


def old_web():
    """the WebView's version when it is older than the 58 our screensaver needs (such a TV keeps its own screensaver, and the setup says so)"""
    m = re.search(r"WebView package \(name, version\): \(\S+, (\d+)", out("dumpsys webviewupdate"))
    return m.group(1) if m and int(m.group(1)) < 58 else ""


def to_no():
    """«رجّع الشاشة الأصلية» on the trial's page («ريموتي ما يشتغل» before 25 December), with a mouse"""
    names = ("ريموتي ما يشتغل", "رجّع الشاشة الأصلية")
    ns = [n for n in nodes() if n[0].strip() in names + tuple(words(x) for x in names)]
    if ns:
        tap(ns[0])
    return bool(ns)


# the setup's words, the pages before 24 Dec 2026 and the wide ones after them; each also in this emulator's language
def said_as(*ar):
    return tuple(dict.fromkeys(w for a in ar for w in (words(a), a)))


GO = ("جهّز كل شي", "ابدأ")
BOX = ("أوافق: لو صار خلل في الإعداد، تنرسل لكم تفاصيله عشان تصلحونه", "أوافق: إذا تعثّر الإعداد توصلكم تفاصيله")
PLAN = ("هذا ما سنفعله", "هذا اللي بنسويه", "what we")
DONE = ("تم", "يلا نبدأ")
NOTHING_DONE = ("توقّفنا قبل أي تغيير", words("توقّفنا قبل أي تغيير."))


def setup(refuse=False):
    tag = "refuse" if refuse else "setup"
    fresh()
    out("settings put global development_settings_enabled 1; settings put global adb_enabled 1")
    port = own_adb()
    if not port:
        result("12 setup on the TV", "SKIP", "this emulator's adb does not answer on the TV itself: the image, not the app; " + " ".join(out("getprop | grep -E 'adb|build.type'; id; cat /proc/net/tcp /proc/net/tcp6 | grep ' 0A '").split())[:600])
        return
    before = off_apps()
    if not get_all(tag, only_home=True):
        return
    out(f"am start -W -n {HOME}/.setup.SetupActivity", 90)
    time.sleep(8)
    shot(f"12-{tag}-start")
    go, box = said_as(*GO), said_as(*BOX)
    was = trust()
    press(go)   # the box is not ticked: nothing may start
    time.sleep(3)
    shot(f"12-{tag}-no-tick")
    seen_now = " ".join(n[0] for n in nodes())
    asked = any(w in seen_now for w in ("علّم المربع أول، وبعدها نبدأ الإعداد.", words("علّم المربع أول، وبعدها نبدأ الإعداد.")))
    held = "UsbDebugging" not in front() and trust() == was
    result(f"12 {tag}: without the tick the setup does not start, and says why", "PASS" if asked and held else "FAIL", f"said why {asked}, nothing started {held}")
    out("input keyevent KEYCODE_MOVE_HOME")
    ticked = press(box) or tap_up(box)
    time.sleep(1)
    shot(f"12-{tag}-ticked")
    began = ticked and press(go)   # (a fake TV's report goes nowhere: the build has another address)
    time.sleep(3)
    said, done, t, start, end = [], {}, time.monotonic(), False, ""
    seen, again, timer, refused, went = time.monotonic(), 0, "", False, set()
    while began and time.monotonic() - t < 25 * 60:
        time.sleep(3)
        if adb("get-state", timeout=20)[0] != 0:   # the setup restarted the TV
            wait_boot()
            if STATE.get("bridge"):
                adbbridge.up()
            continue
        prompts()
        if trust()[1] == "KEYS_AFTER" and not timer:   # the apps are off now, and the TV's own timer has to be running by itself
            went = off_apps() - before
            timer = "timer runs" if "sleep 1500" in out("ps -A -o ARGS 2> /dev/null") else "NO TIMER"
            shot(f"12-{tag}-after-clearing")
        if refuse and not refused and timer and trust()[1] == "KEYS_AFTER":   # the page may be under the maker's home for a moment: the person waits for it, and answers nothing else there
            time.sleep(2)
            refused = STATE["dead"]() if STATE.get("dead") else to_no()   # s17: nothing at all is pressed
        elif not refused:
            trial_step(done)
        f = front()
        if "SetupActivity" in f or TRIAL in f or trust()[0] == "TRIAL":
            seen = time.monotonic()
        elif start and time.monotonic() - seen > 90 and again < 3:   # the setup's page is gone: the person opens it again
            shot(f"12-{tag}-gone{again or ''}")
            result(f"12 {tag}: the setup's page went away", "INFO", f"{f} in front after {time.monotonic() - t:.0f} s; our process: {out(f'pidof {HOME}').strip() or 'not running'}")
            out(f"am start -W -n {HOME}/.setup.SetupActivity", 90)
            again, seen = again + 1, time.monotonic()
        if "SetupActivity" not in f:
            continue
        ns = nodes()
        for n in ns:
            if len(n[0]) > 12 and n[0] not in said:
                said.append(n[0])
        w = [first(n) for n in ns]
        if not start and any(x in n[0] for n in ns for x in NOTHING_DONE):   # before «ابدأ» is looked for: that page has one too
            end = "the setup itself said no before any change: " + " / ".join(said)[:300]
            break
        plan = any(p in n[0].lower() for n in ns for p in PLAN) or any(x in w for x in ("start", "ابدأ")) and not any(x.lower() in w for x in box)   # the start page's own button says «ابدأ» too: there the box stands over it
        if not start and plan:
            shot(f"12-{tag}-plan")
            start = press(("start", "ابدأ"))
        elif start and any(x.lower() in w for x in ("done",) + said_as(*DONE)):
            end = "finished"
            break
    shot(f"12-{tag}-end")
    with open(f"{OUT}/{tag}-said.txt", "w", encoding="utf-8") as x:
        x.write("\n".join(said))
    state, step, why = trust()
    left = off_apps() - before
    if refuse:
        time.sleep(20)
        left = off_apps() - before
        go_home()
        time.sleep(8)
        for _ in range(15):   # «it does not work» was pressed a moment ago
            if trust()[0] != "TRIAL":
                break
            time.sleep(2)
        state, step, why = trust()[:3]
        left = off_apps() - before
        if end.startswith("the setup itself") or os.environ.get("CELL_FACTORY") == "box" and state in ("NONE", "none") and not left:
            result("12 refuse: the remote «does not work» after the apps went off", "INFO" if os.environ.get("CELL_FACTORY") == "box" else "FAIL", f"{end}; off {sorted(left) or 'none'}")
            return
        ok = refused and state == "FAILED" and went and not left and not front().startswith(HOME) and holder() != HOME
        result("12 refuse: the remote «does not work» after the apps went off: everything comes back", "PASS" if ok else "INFO" if not refused and state == "FAILED" and not left and not front().startswith(HOME) else "FAIL",   # INFO: the trial ended before the apps, and the TV is as it was
               f"said so {refused}; {state} {step} {why}; {len(went)} apps were off, still off: {sorted(left) or 'none'}; {timer}; Home opens {front()}, held by {holder()}; on now and off before us: {sorted(before - off_apps()) or 'none'}")
        for n in range(9):   # this branch only: does it come right by itself, and when
            result("12 refuse, later", "INFO", f"{n * 20} s: {trust()[:3]}, held by {holder()}, HOME resolves to {resolves()}, in front {front()}")
            time.sleep(20)
        go_home()
        time.sleep(6)
        result("12 refuse, Home once more", "INFO", f"{front()}, held by {holder()}")
        return
    ok = state == "PASSED"
    no = os.environ.get("CELL_FACTORY") == "box" and end.startswith("the setup itself") and not left   # a box that is no Android TV: UrTV is an app there, and the home of whoever picks it in Android's own question
    have = {p: out(f"pm path {p}").strip().startswith("package:") for p in (SAVER, EXTRAS)}
    dream = out("settings get secure screensaver_components").strip()
    result("12 setup: the home app alone brought the screensaver", "PASS" if have[SAVER] and SAVER in dream else "INFO" if no or have[SAVER] and old_web() else "FAIL", f"WebView {old_web() or '58 or newer'}; installed {have[SAVER]}, chosen {dream}; the add-on installed {have[EXTRAS]}")
    result("12 setup: the extra apps are off", "PASS" if ok and left and timer == "timer runs" and not out("cat /data/local/tmp/urtv-apps-back-1 /data/local/tmp/urtv-apps-back-2 2> /dev/null").strip().isdigit() else "FAIL" if ok else "INFO",
           f"{len(left)} off: {' '.join(sorted(left))}; {timer or 'not reached'}; opened again {again}")
    result("12 setup on the TV makes UrTV the main screen", "PASS" if ok else "INFO" if no else "FAIL",
           f"adb on the TV: {port}; pressed {began}, plan accepted {start}, {end or 'no end page'} after {time.monotonic() - t:.0f} s; {state} {step} {why}, trial {done}; HOME resolves to {resolves()}, held by {holder()}; last words: {' / '.join(said[-3:])[:300]}")
    if STATE.get("factory") and not ok:   # an odd TV may refuse; then it has to be as it was
        go_home()
        time.sleep(10)
        f = front()
        asks = no and "ResolverActivity" in f   # two homes and nobody chose yet: Android asks, as it does after any second home
        own = "key" in STATE["factory"]["habit"] and f.startswith(STATE["factory"]["home"])   # the maker's home opens itself at Home, with us or without
        fine = (f.startswith(STATE["factory"]["was"]) or asks or own) and not left and state != "TRIAL"
        result("12 factory TV: UrTV did not become the home, and the TV is as it was", "PASS" if fine else "FAIL", f"Home opens {f}, still off {sorted(left) or 'none'}, state {state}; UrTV opens as an app: {out(f'am start -W -n {HOME_ACT}', 90) and ours_in_front()[1]}")
    if ok:
        press(("done",) + said_as(*DONE), 3)
        if STATE.get("dead_later"):
            STATE["dead_later"]()
            return
        stays("setup")
        restart("setup, restart")
        stays("setup after a restart")
        site_filter()
        update("setup")


def site_filter():
    """R-712: the family's site filter without a computer: the first press on its switch asks the TV for the permission over the app's own adb, then it is on; a second press gives the TV's own setting back"""
    mode = lambda: out("settings get global private_dns_mode").strip()
    given = lambda: "android.permission.WRITE_SECURE_SETTINGS: granted=true" in out(f"dumpsys package {HOME}", 60)
    was, had, words = mode(), given(), []
    out(f"su 0 am start -W -n {HOME}/.FamilyDnsActivity || am start -W -n {HOME}/.FamilyDnsActivity", 60)
    time.sleep(3)
    if "FamilyDnsActivity" not in front():
        result("12 the site filter from the TV alone", "INFO", f"its page did not open from here: {front()}")
        return
    pressed = press(("turn protection on", "تفعيل الحماية"), 4)
    for _ in range(30):
        time.sleep(3)
        prompts()
        words = [n[0] for n in nodes() if n[7] == HOME and n[0]]
        if mode() == "hostname" and any(first((w,)) in ("turn protection off", "إيقاف الحماية") for w in words) or any("couldn\u2019t" in w.lower() or "internet stopped" in w.lower() or "ما قدرنا" in w or "فرجّعنا" in w or "ما يسمح" in w for w in words):
            break
    shot("12-site-filter")
    if int(out("getprop ro.build.version.sdk").strip() or 0) < 28:   # Android 8 has no private DNS: the page says so, and nothing is asked or changed
        said = any("غير مدعومة" in w or "not supported" in w.lower() for w in words)
        result("12 the site filter from the TV alone", "PASS" if said and not pressed and given() == had and mode() == was else "FAIL", f"this Android has none; its page says so {said}")
        return
    on, ok = mode() == "hostname", given()
    if on:
        press(("turn protection off", "إيقاف الحماية"), 4)
        time.sleep(4)
    result("12 the site filter from the TV alone", "PASS" if ok and on and mode() == was else "INFO" if ok and mode() == was else "FAIL",
           f"pressed {pressed}; the permission before {had}, now {ok}; on {on}; the TV's setting {was} -> {mode()}; its words: {' / '.join(words)[-200:]}")
    go_home()
    ours_in_front(20)
    time.sleep(6)   # a person opens the next app when our home is there: opened in the same instant as Home is pressed, ours comes over it


def run():
    if os.environ.get("CELL_FACTORY"):
        factory.make()
    STATE["off_before"] = off_apps()
    ok, o = install("downloader.apk")
    if not ok:
        result("12 the downloader", "BROKEN", o)
        return
    out(f"appops set {DL} REQUEST_INSTALL_PACKAGES allow; settings put global verifier_verify_adb_installs 0; settings put global package_verifier_user_consent -1")   # «let this app install apps», the switch a person turns on once
    web = http.server.ThreadingHTTPServer(("0.0.0.0", PORT), functools.partial(Files, directory=APKS))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    out("am start -W -a android.settings.SETTINGS", 60)
    time.sleep(3)
    key("HOME")   # does this image answer the Home key at all (s1_fresh)?
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()
    result("12 the TV before UrTV", "INFO", f"Home key {'works' if STATE['home_key'] else 'not answered by this image: the Home intent is sent'}; its own home: {resolves()}")
    try:
        if os.environ.get("BY_HAND"):
            by_hand()
        if os.environ.get("ONLY_REFUSE"):
            for _ in range(3):
                setup(refuse=True)
        else:
            setup()
            setup(refuse=True)
    finally:
        web.shutdown()
