"""14 our home broken on purpose (DebugBreak in the debug build, by files/break.txt), and nobody presses anything: is there a picture, how soon, and what is it?
A person with no computer sits in front of this. Never a black screen for long, never a page that waits for them, and ours comes back by itself."""
import os
import re
import time
import zipfile
from tvlib import *

SAFE = HOME + "/.SafeActivity"
MAIN = HOME_ACT


def broken(line):
    """the home as «what when who» says from its next start; empty: whole again. What earlier cases counted is forgotten"""
    out(f"run-as {HOME} rm -f files/crash-loop.txt files/setup/home-rest.txt files/break.txt")
    if line:
        out(f"run-as {HOME} sh -c 'echo {line} > files/break.txt'")
    got = out(f"run-as {HOME} cat files/break.txt 2> /dev/null").strip()
    return got == line


def watch(name, secs, done):
    """nobody touches the TV for so long, or until done(what is in front) held for 12 s: the story, and the longest time without a picture. Where Android shows the app from before ours
    (Android 8 and 9 do, when ours ends under it) that is a picture too: the person looks at it for 15 s and presses Home, as anybody would, and the story says so"""
    t0 = time.monotonic()
    story, dark, longest, since, seen, other, presses = [], None, 0.0, None, set(), None, 0
    while time.monotonic() - t0 < secs:
        f, now = front(), look()
        black = blank(now) if now else None
        t = time.monotonic() - t0
        short = f.split("/")[-1].split(".")[-1] if f.startswith(HOME) else f
        if not story or story[-1][1] != short:
            story.append((t, short))
        if black:
            dark = t if dark is None else dark
            longest = max(longest, t - dark)
        elif black is not None:
            dark = None
        if f == SAFE and not black:   # its pages: the repair, the TV's own home, the apps
            n = len([s for s in story if s[1] == "SafeActivity"])
            if n not in seen and t - story[-1][0] > 1.5:
                seen.add(n)
                shot(f"14-{name}-page-{n}")
        if done(f) or black or f.startswith(HOME + "/") or presses >= 5:
            other = None
        else:
            other = t if other is None else other
            if t - other > 15:
                go_home()
                presses, other = presses + 1, None
                story.append((t, "the person presses Home"))
        if done(f) and not black:
            since = t if since is None else since
            if t - since > 12:
                break
        else:
            since = None
        time.sleep(1)
    shot(f"14-{name}-end")
    return {"front": front(), "dark": longest, "took": since, "story": " > ".join(f"{s} at {t:.0f}" for t, s in story)}


def device(name):
    """what the TV itself kept of the last minutes (the log that goes over adb loses lines on Android 8), and our small files"""
    log = out("logcat -d -v threadtime -b main,events -s UrTVCrash UrTVRescue UrTVBreak UrTVWatch UrTVHome am_proc_start am_proc_died am_create_activity am_restart_activity am_resume_activity am_finish_activity am_destroy_activity am_new_intent am_kill am_on_resume_called am_on_paused_called", 60)
    files = "".join(f"== {f}\n" + out(f"run-as {HOME} cat files/{f}") + "\n" for f in ("crash-loop.txt", "setup/home-rest.txt", "setup/home-trial.txt"))
    with open(f"{OUT}/device-{name}.txt", "w", encoding="utf-8") as f:
        f.write(out("date '+%m-%d %H:%M:%S'") + "\n" + files + "\n".join(log.split("\n")[-500:]) + "\n")


def case(name, line, secs, done, why, dark):
    if not broken(line):
        result(f"14 {name}", "BROKEN", "files/break.txt was not written")
        return None
    out("am start -a android.settings.SETTINGS")
    time.sleep(2)
    out(f"am force-stop {HOME}; logcat -c -b main; am start -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME_ACT}")
    r = watch(name.replace(" ", "-").replace(",", ""), secs, done)
    broke = len(re.findall(r"UrTVBreak", out("logcat -d -b main -s UrTVBreak:W")))
    said = "; ".join(sorted(set(re.findall(r"UrTVCrash\s*:\s*(.{0,60})", out("logcat -d -b main -s UrTVCrash:*")))))[:300]
    ok = r["took"] is not None and r["dark"] <= dark and broke
    result(f"14 {name}", "PASS" if ok else "FAIL", f"wanted: {why}. " + (f"there after {r['took']:.0f} s" if r["took"] is not None else f"never; {r['front']} at the end")
           + f"; longest without a picture {r['dark']:.0f} s (at most {dark}); broke {broke} times; {r['story']}; log: {said}")
    return ok


# ---- the screensaver, broken on purpose too

DREAM = SAVER + "/.ScreenDream"


def dreaming():
    """a screensaver is on, as Android's own service says"""
    names = re.findall(r"mCurrentDream(?:Name)?=(\S+)", out("dumpsys dreams"))
    return any(n not in ("null", "") for n in names)


WAYS = ["am start -n com.android.systemui/.Somnambulator", "cmd dreams start-dreaming", "su 0 cmd dreams start-dreaming"]


def start_dream():
    """the TV's own way; an image that has none of them: our preview, the same window without its count of starts"""
    out("input keyevent WAKEUP")
    for how in list(WAYS):
        out(how)
        for _ in range(4):
            time.sleep(1)
            if dreaming():
                WAYS[:] = [how]   # the way this image knows: the next start loses no time with the others
                return "dream"
    WAYS.clear()
    out(f"am start -n {SAVER}/.MainActivity")
    return "preview"


def resting(name, secs, say, why, dark, before=None, unless=None, all_said=False):
    """the screensaver comes and nobody presses anything: the longest time with nothing on it, what our net said, then one key: it goes"""
    out("logcat -c -b main")
    if before:
        before()
    if not all_said:
        out("logcat -c -b main")
    kind = start_dream()
    t0, since, longest, pictures = time.monotonic(), 0.0, 0.0, 0
    while time.monotonic() - t0 < secs:
        now = look(12)
        t = time.monotonic() - t0
        if now and now[0] < 0.995 and now[1] >= 3:   # a clock on black is a picture
            longest, since = max(longest, t - (t if since is None else since)), None
            if pictures < 2 and t > 6 and (pictures == 0 or t > secs * 0.7):
                shot(f"14-{name.replace(' ', '-').replace(',', '')}-{pictures}")
                pictures += 1
        elif now:
            since = t if since is None else since
            longest = max(longest, t - since)
        time.sleep(1)
    log = out("logcat -d -b main -s UrTVSaver:*")
    said = [x.strip() for x in re.findall(r"UrTVSaver\s*:\s*(net: .{0,70})", log)]
    on = dreaming() if kind == "dream" else SAVER in front()
    key("DPAD_LEFT")
    time.sleep(4)
    off = not dreaming() if kind == "dream" else not front().startswith(SAVER + "/.MainActivity")
    ok = longest <= dark and any(re.search(say, x) for x in said) and (off or not on)
    if unless and not ok and re.search(unless, log):
        result(f"14 {name}", "SKIP", f"it could not be broken on this image ({unless}); longest with nothing on the screen {longest:.0f} s")
        return kind
    result(f"14 {name}", "PASS" if ok else "FAIL", f"wanted: {why}. {kind}; longest with nothing on the screen {longest:.0f} s (at most {dark}); on at the end {on}, one key ends it {off}; log: {'; '.join(said)[:400] or 'nothing'}")
    return kind


def savers():
    out(f"settings put secure screensaver_components {DREAM}; settings put secure screensaver_enabled 1; settings put secure screensaver_activate_on_sleep 1")
    saver("--es start same")
    # the TV's own web view is off: it is being updated, or a cheap TV has a broken one
    off = []

    def no_web():
        for _ in range(3):
            m = re.search(r"Current WebView package[^:]*: \(([\w.]+)", out("dumpsys webviewupdate"))
            if not m or m.group(1) in off:
                break
            off.append(m.group(1))
            out(f"pm disable-user --user 0 {m.group(1)}")
            time.sleep(2)
        out(f"am force-stop {SAVER}")

    try:
        if old_web_view():
            result("14 screensaver, no web view", "SKIP", "this image names none")
        else:
            resting("screensaver, no web view", 30, "could not be made", "the plain clock at once", 8, no_web, "the page's view created")
    finally:
        for p in off:
            out(f"pm enable {p}")
        time.sleep(5)
    # a downloaded page that is broken: its script dies in its first line
    with zipfile.ZipFile(f"{APKS}/app-debug.apk") as z:
        page = z.read("assets/tv.html").decode("utf-8")
    bad = re.sub(r'(urtv-build" content=")[0-9]{14}', r"\g<1>29991231235959", page).replace("function boot(){", "function boot(){ throw 1;", 1)
    with open(f"{OUT}/bad.html", "w", encoding="utf-8") as f:
        f.write(bad)
    adb("push", f"{OUT}/bad.html", "/data/local/tmp/bad.html")
    os.remove(f"{OUT}/bad.html")

    def dead_page():
        out(f"chmod 644 /data/local/tmp/bad.html; run-as {SAVER} sh -c 'mkdir -p files/web; cp /data/local/tmp/bad.html files/web/tv.html; cp /data/local/tmp/bad.html files/web/tv-en.html'; am force-stop {SAVER}")

    if "29991231235959" not in bad or "throw 1;" not in bad:
        result("14 screensaver, a broken page", "BROKEN", "the page could not be broken")
    else:
        resting("screensaver, a broken page", 95, "never came up", "the plain clock in 16 seconds, then our own page", 22, dead_page)
    out(f"run-as {SAVER} rm -f files/web/tv.html files/web/tv-en.html; am force-stop {SAVER}")
    # it dies at every start, before its picture was there (a page that never lives, or a quick TV is done in two seconds and the start is a good one): the third one is the plain clock

    def dies():
        dead_page()
        for _ in range(2):
            if start_dream() != "dream":
                return
            time.sleep(1.5)
            out(f"am crash $(pidof {SAVER} || echo {SAVER})")   # by its number: by the name Android may take the web view's own process, and the screensaver lives on
            time.sleep(5)

    if not WAYS:
        result("14 screensaver, it crashes at every start", "INFO", "this image starts no dream from the shell: only its preview could be looked at, which does not count its starts")
    elif resting("screensaver, it crashes at every start", 25, "starts in a row with no picture|the app's own page from now on", "the plain clock at the third start, or before it the app's own page (a quick TV has it up between two crashes: a good start)", 10, dies, all_said=True) != "dream":
        result("14 screensaver, it crashes at every start", "INFO", "the dream did not start this time")
    out(f"run-as {SAVER} rm -f files/saver_net files/web/tv.html; am force-stop {SAVER}")
    opening("the first start ever", True)
    opening("the next start", False)


def opening(name, first):
    """R-757: the screensaver whole again: how soon is there a picture, and does it stay? The first start ever has the app's own soft picture, the next one the last photo's"""
    if first:
        out(f"run-as {SAVER} rm -rf cache/saver_opening")
    out(f"am force-stop {SAVER}; input keyevent WAKEUP; am start -a android.settings.SETTINGS")
    time.sleep(3)
    how = WAYS[0] if WAYS else f"am start -n {SAVER}/.MainActivity"
    slug = "14-opening-" + ("first" if first else "next")
    t0 = time.monotonic()
    out(how)
    up, gone, took = None, 0.0, []
    while time.monotonic() - t0 < 16:
        t = time.monotonic() - t0
        n = len(took)
        if n in (0, 1, 2, 4, 7, 11):
            now = shot(f"{slug}-{n:02d}")
        else:
            now = look(12)
        ours = (dreaming() if WAYS else SAVER in front())
        good = bool(now and ours and now[0] < 0.995 and now[1] >= 6)
        took.append(f"{t:.1f}{'' if good else ' nothing' if ours else ' not up'}")
        if good and up is None:
            up = t
        if ours and not good and up is not None and up < 0.5 and n < 3:   # the first look was the app under it, before the screensaver's window came: not our picture
            up = None
        if not good and up is not None:
            gone = max(gone, t)
        time.sleep(0.3)
    said = re.findall(r"snapshot: (?:first frame[^\n]*? at|that frame is on the screen at) (\d+) ms", out("logcat -d -b main -s UrTVSaver:I"))[-2:]
    # the pictures themselves: a film of one more start (its recorder slows a fake TV down, so nothing is judged by it)
    out(f"input keyevent DPAD_LEFT; sleep 2; am force-stop {SAVER}; input keyevent WAKEUP; am start -a android.settings.SETTINGS; sleep 2; rm -f /sdcard/o.mp4; screenrecord --time-limit 12 /sdcard/o.mp4 & sleep 5; {how}; wait", 90)
    adb("pull", "/sdcard/o.mp4", f"{OUT}/shots/{slug}.mp4")
    key("DPAD_LEFT")
    time.sleep(3)
    result(f"14 screensaver opens, {name}", "PASS" if up is not None and up <= 5 and not gone else "FAIL", f"a picture after {'none' if up is None else f'{up:.1f} s'} (at most 5, a look takes a second here); "
           + ("it stayed" if not gone else f"nothing on the screen again at {gone:.1f} s") + f"; our own words: drawn and on the screen {' and '.join(said) or '?'} ms after our start" + "; looks at: " + ", ".join(took)[:300])


def old_web_view():
    return not re.search(r"Current WebView package[^:]*: \(([\w.]+)", out("dumpsys webviewupdate"))


def clock_there():
    """the light home's big digits: near-white in the middle of the screen, where nothing else of it is (R-765); the share of it in percent"""
    raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout
    if len(raw) < 20:
        return -1.0
    w, h = struct.unpack("<II", raw[:8])
    head = len(raw) - w * h * 4
    n = white = 0
    for y in range(int(h * .15), int(h * .6), 6):
        for x in range(int(w * .3), int(w * .7), 6):
            at = head + (y * w + x) * 4
            n += 1
            white += min(raw[at], raw[at + 1], raw[at + 2]) > 225
    return 100 * white / max(n, 1)


def run():
    if "com.android.sdksetup" in others():   # a TV at home had its first run: this image's helper for it answers Home until it ran once, then turns itself off
        out("am start -W -n com.android.sdksetup/.DefaultActivity", 30)
        time.sleep(5)
    out("am start -W -a android.settings.SETTINGS", 60)   # before UrTV is there: does this image answer the Home key at all (s1_fresh)?
    time.sleep(4)
    key("HOME")
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()
    own_home = os.environ.get("CELL_FACTORY") == "own"
    for apk in ("app-debug.apk", "launcher-debug.apk") + (("extras-debug.apk",) if own_home else ()):
        ok, o = install(apk)
        if not ok:
            result("14 install", "FAIL", f"{apk}: {o}")
            return
    stock = [p for p in others() if "setupwraith" not in p]
    if own_home:   # the TV's own home stays on beside ours, as the setup leaves it on many TVs: the person passed the remote's trial and turned our add-on on, which brings ours back at Home
        out(f"run-as {HOME} sh -c 'mkdir -p files/setup; printf \"state=PASSED\\nend=1\\n\" > files/setup/home-trial.txt'")
        out("settings put secure enabled_accessibility_services sa.urtv.extras/sa.urtv.home.ExtrasA11yService; settings put secure accessibility_enabled 1")
        out(f"cmd role add-role-holder --user 0 android.app.role.HOME {HOME}; cmd package set-home-activity --user 0 {HOME_ACT}")
    else:
        make_default()
        stock = []
    first = resolves().startswith(HOME)
    if own_home:   # the setup's last words: the person's home is ours (SetupEngine.confirmOurs), and what Android named for Home when the trial passed (SetupHook.passed): the same name later is nobody's choice
        named = "" if first else resolves().split("/")[0]
        out(f"run-as {HOME} sh -c 'printf 1 > files/setup/home-wanted.txt; printf \"{named}\" > files/setup/home-at-pass.txt'")
    result("14 the TV", "INFO", f"HOME resolves to {resolves()}; its own home {'is on: ' + ', '.join(stock) if stock else 'is off'}")
    open_home(15)
    saver("--es start same")
    out(f"am force-stop {SAVER}")   # its settings answer opened a screen of its own under the home on Android 8: it came up when ours went
    kept = first
    if own_home:
        out("am start -a android.settings.SETTINGS")
        time.sleep(4)
        go_home()
        time.sleep(10)
        kept = front() == MAIN
        result("14 ours is kept at the Home key beside the TV's own home", "PASS" if kept else "FAIL", f"{front()} is in front; the state: " + out(f"run-as {HOME} cat files/setup/home-trial.txt"))
        open_home(8)
    own = lambda f: any(f.startswith(p + "/") for p in stock) if stock else f == SAFE
    where = "the TV's own home by itself" if stock else "the page with the person's apps"
    ours = lambda f: f == MAIN
    back = ours if kept else lambda f: ours(f) or own(f)   # where nothing brings ours back, the TV's own home is a good picture too
    case("crash, only the full home", "crash create full", 120, back, "ours again by itself, the light one", 25)
    if front() == MAIN:
        there = clock_there()
        result("14 the light home has its clock", "PASS" if there > 1 else "FAIL", f"near-white in the middle: {there:.1f} percent")
    case("crash at every start", "crash create always", 180, own, where, 25)
    dump("14-crash-at-every-start-end")
    device("after-every-start")
    # ours rests now; the fault is gone
    out(f"run-as {HOME} rm -f files/break.txt")   # a process that waits behind sees it too (DebugBreak.act)
    go_home()
    time.sleep(8)
    f = front()
    result("14 Home while ours rests", "PASS" if own(f) else "FAIL", f"{f} is in front")
    out(f"am start -n {HOME_ACT}")
    r = watch("our-icon-while-it-rests", 60, ours)
    result("14 our own icon opens ours", "PASS" if r["took"] is not None else "FAIL", r["story"])
    device("after-our-icon")
    time.sleep(70)   # it lives its minute: the rest is over
    out("am start -a android.settings.SETTINGS")
    time.sleep(4)
    go_home()
    r = watch("home-after-it-lived", 40, back)
    result("14 Home is ours again after it lived a minute", "PASS" if r["took"] is not None else "FAIL", r["story"])
    case("ended outside Java, at every start", "native 2000 always", 200, own, where, 25)
    case("frozen before its first picture, at every start", "freeze create always", 330, own, where, 50)
    if own_home:   # the case before leaves ours resting, and then the TV's own home is what Home opens: here ours was well for a while first (our icon opens it, it lives its minute, the rest is over)
        out(f"run-as {HOME} rm -f files/break.txt")   # only the fault: the end of the rest is the home's own, or the add-on would not hear of it
        out(f"am force-stop {HOME}; am start -n {HOME_ACT}")
        time.sleep(80)
    case("frozen later, once", "freeze 15000 once", 120, lambda f: back(f) and "UrTVBreak" in out("logcat -d -b main -s UrTVBreak:W"), "ours started again by itself", 40)
    case("a part that crashes with the process", "crash process always", 150, back, "ours without its extras", 40)
    broken("")
    out(f"am force-stop {HOME}")
    open_home(12)
    judge("14 whole again: remote, 12 keys", walk(12))
    savers()
