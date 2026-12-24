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
    """nobody touches the TV for so long, or until done(what is in front) held for 12 s: the story, and the longest time without a picture"""
    t0 = time.monotonic()
    story, dark, longest, since, seen = [], None, 0.0, None, set()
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
        if done(f) and not black:
            since = t if since is None else since
            if t - since > 12:
                break
        else:
            since = None
        time.sleep(1)
    shot(f"14-{name}-end")
    return {"front": front(), "dark": longest, "took": since, "story": " > ".join(f"{s} at {t:.0f}" for t, s in story)}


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


def start_dream():
    """the TV's own way; an image that has none of them: our preview, the same window without its count of starts"""
    out("input keyevent WAKEUP")
    for how in ("am start -n com.android.systemui/.Somnambulator", "cmd dreams start-dreaming"):
        out(how)
        for _ in range(4):
            time.sleep(1)
            if dreaming():
                return "dream"
    out(f"am start -n {SAVER}/.MainActivity")
    return "preview"


def resting(name, secs, say, why, dark, before=None):
    """the screensaver comes and nobody presses anything: the longest time with nothing on it, what our net said, then one key: it goes"""
    out("logcat -c -b main")
    if before:
        before()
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
    said = [x.strip() for x in re.findall(r"UrTVSaver\s*:\s*(net: .{0,70})", out("logcat -d -b main -s UrTVSaver:*"))]
    on = dreaming() if kind == "dream" else SAVER in front()
    key("DPAD_LEFT")
    time.sleep(4)
    off = not dreaming() if kind == "dream" else not front().startswith(SAVER + "/.MainActivity")
    ok = longest <= dark and any(say in x for x in said) and (off or not on)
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
            resting("screensaver, no web view", 30, "could not be made", "the plain clock at once", 8, no_web)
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
        out(f"chmod 644 /data/local/tmp/bad.html; run-as {SAVER} sh -c 'mkdir -p files/web; cp /data/local/tmp/bad.html files/web/tv.html'; am force-stop {SAVER}")

    if "29991231235959" not in bad or "throw 1;" not in bad:
        result("14 screensaver, a broken page", "BROKEN", "the page could not be broken")
    else:
        resting("screensaver, a broken page", 95, "never came up", "the plain clock in 16 seconds, then our own page", 22, dead_page)
    out(f"run-as {SAVER} rm -f files/web/tv.html; am force-stop {SAVER}")
    # it dies at every start: the third one is the plain clock

    def dies():
        for _ in range(2):
            if start_dream() != "dream":
                return
            time.sleep(1.5)
            out(f"am crash {SAVER}")
            time.sleep(5)

    if resting("screensaver, it crashes at every start", 25, "starts in a row with no picture", "the plain clock at the third start", 10, dies) != "dream":
        result("14 screensaver, it crashes at every start", "INFO", "this image starts no dream from the shell: only its preview was looked at, which does not count its starts")
    out(f"run-as {SAVER} rm -f files/saver_net")


def old_web_view():
    return not re.search(r"Current WebView package[^:]*: \(([\w.]+)", out("dumpsys webviewupdate"))


def run():
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("14 install", "FAIL", f"{apk}: {o}")
            return
    stock = [p for p in others() if "setupwraith" not in p]
    if os.environ.get("CELL_FACTORY") == "own":   # the TV's own home stays on beside ours, as the setup leaves it on many TVs
        out(f"cmd role add-role-holder --user 0 android.app.role.HOME {HOME}; cmd package set-home-activity --user 0 {HOME_ACT}")
    else:
        make_default()
        stock = []
    first = resolves().startswith(HOME)
    result("14 the TV", "INFO", f"HOME resolves to {resolves()}; its own home {'is on: ' + ', '.join(stock) if stock else 'is off'}")
    open_home(15)
    saver("--es start same")
    own = lambda f: any(f.startswith(p + "/") for p in stock) if stock else f == SAFE
    where = "the TV's own home by itself" if stock else "the page with the person's apps"
    ours = lambda f: f == MAIN
    back = ours if first else lambda f: ours(f) or own(f)   # where Android itself puts the TV's own home first, that one is a good picture too
    case("crash, only the full home", "crash create full", 120, back, "ours again by itself, the light one", 25)
    case("crash at every start", "crash create always", 180, own, where, 25)
    dump("14-crash-at-every-start-end")
    # ours rests now; the fault is gone
    out(f"run-as {HOME} rm -f files/break.txt")
    go_home()
    time.sleep(8)
    f = front()
    result("14 Home while ours rests", "PASS" if own(f) else "FAIL", f"{f} is in front")
    out(f"am start -n {HOME_ACT}")
    r = watch("our-icon-while-it-rests", 60, ours)
    result("14 our own icon opens ours", "PASS" if r["took"] is not None else "FAIL", r["story"])
    time.sleep(70)   # it lives its minute: the rest is over
    out("am start -a android.settings.SETTINGS")
    time.sleep(4)
    go_home()
    r = watch("home-after-it-lived", 40, back)
    result("14 Home is ours again after it lived a minute", "PASS" if r["took"] is not None else "FAIL", r["story"])
    case("ended outside Java, at every start", "native 2000 always", 200, own, where, 25)
    case("frozen before its first picture, at every start", "freeze create always", 330, own, where, 65)
    case("frozen later, once", "freeze 15000 once", 120, lambda f: back(f) and "UrTVBreak" in out("logcat -d -b main -s UrTVBreak:W"), "ours started again by itself", 40)
    case("a part that crashes with the process", "crash process always", 150, back, "ours without its extras", 40)
    broken("")
    out(f"am force-stop {HOME}")
    open_home(12)
    judge("14 whole again: remote, 12 keys", walk(12))
    savers()
