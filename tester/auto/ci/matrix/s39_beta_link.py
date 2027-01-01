"""39 the beta by its own link (R-1734): a person with the official release and «النسخ التجريبية» off opens the beta's link, and only the home comes. Keys only.
  ahead   our home is newer than what apk-beta holds (as on the day before a beta goes out): the rest comes up to apk-beta's own build, after one question about it
  same    apk-beta holds this very home (the link as people meet it): the rest comes with no question of ours at all
  clean   only our home on the TV, the screensaver missing: «ثبّت الجزء الثاني» brings apk-beta's file, not the official one
This machine is the release: apk-latest is 4.3.8 (built from its tag), apk-beta this tree. Every number is read from the version.txt that is served, none is written here."""
import functools
import http.server
import os
import re
import threading
import time
from tvlib import *
import s12_download as dl

OFFICIAL, OURS = "apk-latest", "apk-beta"
BUILDS = {OFFICIAL: (737, "old-"), OURS: (900, "")}   # tag: (the build the workflow gave these files, their prefix)
ASKED, LOCK = [], threading.Lock()   # (tag, file, "whole" or "look")
PAGE, SECOND = "sa.urtv.home/.UpdateActivity", "sa.urtv.home/.InstallSaverActivity"
OLD_HOME, NEW_HOME = "old-launcher-debug.apk", "next-launcher-debug.apk"


class Releases(http.server.BaseHTTPRequestHandler):
    """/rel/<tag>/<file> as GitHub answers it: a 404 for what a release does not hold, a part when a part is asked for. 4.3.8 has no add-on (R-288)"""
    def log_message(self, *a):
        pass

    def do_GET(self):
        tag, name = (self.path.split("?")[0].strip("/").split("/") + ["", "", ""])[1:3]
        rng = re.match(r"bytes=(\d+)-(\d*)$", self.headers.get("Range", ""))
        with LOCK:
            ASKED.append((tag, name, "look" if rng and rng.group(2) == "0" else "whole"))
        path = held(tag, name)
        if not path:
            return self.send_error(404)
        size = os.path.getsize(path)
        etag = f'"{tag}-{name}-{size}"'
        if rng and self.headers.get("If-Range", etag) != etag:
            rng = None
        start = int(rng.group(1)) if rng else 0
        end = min(int(rng.group(2)), size - 1) if rng and rng.group(2) else size - 1
        self.send_response(206 if rng else 200)
        self.send_header("Content-Length", str(end - start + 1))
        self.send_header("ETag", etag)
        if rng:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        with open(path, "rb") as f:
            f.seek(start)
            left = end - start + 1
            while left > 0 and (b := f.read(min(65536, left))):
                self.wfile.write(b)
                left -= len(b)


def held(tag, name):
    """the file on this machine behind a release's file, or nothing"""
    if tag not in BUILDS:
        return ""
    local = f"{APKS}/{tag}/version.txt" if name == "version.txt" else f"{APKS}/" + BUILDS[tag][1] + {"urtv-screensaver.apk": "app-debug.apk", "urtv-home.apk": "launcher-debug.apk"}.get(name, "none")
    return local if os.path.isfile(local) else ""


def serve(ours):
    BUILDS[OURS] = ours
    for tag, (build, _) in BUILDS.items():
        os.makedirs(f"{APKS}/{tag}", exist_ok=True)
        with open(f"{APKS}/{tag}/version.txt", "w", encoding="ascii") as f:
            f.write(f"3.{build}\n")


def build_in(tag):
    """the build that a release's own version.txt says"""
    with open(f"{APKS}/{tag}/version.txt", encoding="ascii") as f:
        return int(f.read().strip().split(".")[-1])


def files():
    return [a for a in list(ASKED) if a[1].endswith(".apk") and a[2] == "whole"]


def start_of(ar):
    """a line of the app up to the names in it"""
    return words(ar).split("%s")[0].strip()


def ours_on(ns):
    return [n[0].strip() for n in ns if n[7] == HOME and n[0].strip()]


def theirs(ns):
    return [n for n in ns if n[0].strip().lower() in dl.INSTALL and any(x in n[7] for x in ("packageinstaller", "vending", "gms"))]


def reach(word):
    """the remote's own way to a button: arrows until it has the focus, then OK; never a click"""
    for k in ("",) + ("DPAD_UP",) * 5 + ("DPAD_LEFT", "DPAD_RIGHT", "DPAD_RIGHT", "DPAD_UP", "DPAD_LEFT", "DPAD_LEFT", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "DPAD_RIGHT"):
        if k:
            key(k)
            time.sleep(1.2)
        if any(n[4] and n[7] == HOME and dl.first(n) == word.lower() for n in dl.nodes()):
            key("DPAD_CENTER")
            return True
    return False


def ended(p):
    """An app is stopped, and its processes are gone, before it is taken off the TV. Round one-85, Android 14: the home had come back to the front 0.1 s before its own uninstall and
    was setting an alarm when Android no longer knew it: a crash that no person can have. Turned off, not only stopped: Android starts a stopped Home again at once"""
    out(f"pm disable-user --user 0 {p}")
    out(f"am force-stop {p}")
    t = time.monotonic()
    while out(f"pidof {p} {p}:rescue").split() and time.monotonic() - t < 20:
        time.sleep(0.5)


def bare():
    for p in STATE.get("off", []):
        out(f"pm enable --user 0 {p}")
    for p in (HOME, SAVER, dl.EXTRAS):
        ended(p)
        out(f"pm uninstall {p}")
    time.sleep(3)


def may_install():
    out(f"appops set {HOME} REQUEST_INSTALL_PACKAGES allow; appops write-settings")   # the person's one-time «السماح» for this app


def finish(tag, want, limit=300):
    """our own buttons and Android's question answered with OK until the screensaver is at `want`: (done, how often we asked about the beta, Android's questions, words seen)"""
    beta, yes, now_, done = words("نسخة تجريبية"), words("حمّل"), words("حدّث الحين"), start_of("تم التحديث ✓ %s")
    asked, android, up, last, seen, shots, t = 0, 0, False, 0.0, [], 0, time.monotonic()
    pressed = ("", 0.0)
    while time.monotonic() - t < limit:
        time.sleep(2)
        ns = dl.nodes()
        mine = ours_on(ns)
        for w in mine:
            if w not in seen:
                seen.append(w)
                if shots < 10:
                    shots += 1
                    shot(f"39-{tag}-{shots:02d}")
        there = beta in mine
        asked += there and not up
        up = there
        if (q := theirs(ns)):
            if time.monotonic() - last > 8:
                android += 1
            last = time.monotonic()
            key("DPAD_CENTER") if q[0][4] else dl.tap(q[0])   # Android's own screen, not ours
            continue
        if dl.on_tv(SAVER)[1] >= want and any(w.startswith(done) for w in mine):
            return True, asked, android, seen
        lit = next((dl.first(n) for n in ns if n[4] and n[7] == HOME), "")
        if lit in (yes.lower(), now_.lower()) and (lit != pressed[0] or time.monotonic() - pressed[1] > 30):
            key("DPAD_CENTER")
            pressed = (lit, time.monotonic())
    return dl.on_tv(SAVER)[1] >= want, asked, android, seen


def offers(ns):
    """what of the home's own words still speaks of an update"""
    lines = (start_of("باقي ما تحدّث: %s"), start_of("فيه تحديث لـ %s"))
    return [w for w in ours_on(ns) if w.startswith(lines) or w == words("تحديث جديد")]


def by_link(tag):
    """4.3.8 whole and set up, then our home alone over it"""
    n = f"39 {tag}: "
    official, ours = build_in(OFFICIAL), build_in(OURS)
    bare()
    for apk in ("old-app-debug.apk", OLD_HOME):
        ok, o = install(apk, "-g")
        if not ok:
            return result(n + "the official release is on the TV", "FAIL", f"{apk}: {o}")
    make_default()
    open_home(12)
    key("DPAD_DOWN")   # a person with a remote was here
    switch = re.search(r"^updatechannel\s*[:=]\s*(\S+)", saver_get(), re.M)
    have = {p: dl.on_tv(p)[1] for p in (HOME, SAVER)}
    good = set(have.values()) == {official} and switch and switch.group(1) == "latest"
    result(n + "the official release is on the TV, «النسخ التجريبية» off", "PASS" if good else "FAIL", f"{have}, apk-latest {official}, apk-beta {ours}, the switch: {switch and switch.group(1)}")
    may_install()
    ASKED.clear()
    ok, o = install(NEW_HOME)
    mine = dl.on_tv(HOME)[1]
    if not ok or mine <= official:
        return result(n + "only our home goes over it", "FAIL", f"home {mine}: {o}")
    if wait_front(HOME, 25) is None:   # Android starts its Home again by itself; else as the person's press on Open. Not both: a second start counts as leaving the bar
        open_home(0)
    want, line, t = start_of("باقي ما تحدّث: %s"), "", time.monotonic()
    while time.monotonic() - t < 120 and not line:
        time.sleep(3)
        line = next((w for w in ours_on(dl.nodes()) if w.startswith(want)), "")
    shot(f"39-{tag}-bar")
    read = [a[0] for a in list(ASKED) if a[1] == "version.txt"]
    turned = OFFICIAL in read and OURS in read and read.index(OFFICIAL) < read.index(OURS)
    result(n + "the home reads apk-latest and turns to apk-beta", "PASS" if turned else "FAIL", f"home {mine}, screensaver {have[SAVER]}; version.txt of {read[:8]}")
    result(n + "the home offers the rest", "PASS" if line else "FAIL", line or f"{front()}: {ours_on(dl.nodes())[:12]}")
    if not line:
        return
    if not reach(words("كمّل")):
        shot(f"39-{tag}-no-button")
        return result(n + "the button is reached with the arrows", "FAIL", f"{front()}: {[x[0] for x in dl.nodes() if x[4]]}")
    result(n + "the button is reached with the arrows", "PASS", words("كمّل"))
    done, asked, android, seen = finish(tag, ours)
    got = dl.on_tv(SAVER)[1]
    result(n + "the screensaver is at apk-beta's build", "PASS" if done and got == ours else "FAIL", f"screensaver {got}, apk-beta/version.txt {ours}; {android} questions of Android; seen: " + " | ".join(seen)[:500])
    due = 0 if mine == ours else 1   # R-1553: a home of that very build is the person's answer already
    result(n + "one question about the beta at most", "PASS" if asked == due else "FAIL", f"asked {asked} times, {due} due (home {mine}, beta {ours})")
    wrong = [a for a in files() if a[0] != OURS]
    result(n + "the file comes from apk-beta", "PASS" if files() and not wrong else "FAIL", str(files()))
    if got != ours:
        return
    before = len(files())
    again = []
    for turn in ("the home as it returns", "the home started anew"):   # a new start forgets what this one has shown
        if turn.endswith("anew"):
            out(f"am force-stop {HOME}")
            time.sleep(4)
        if not front().startswith(HOME_ACT):
            open_home(0)
        for _ in range(8):
            time.sleep(4)
            for w in offers(dl.nodes()):
                if f"{turn}: {w}" not in again:
                    again.append(f"{turn}: {w}")
                    shot(f"39-{tag}-again-{len(again)}")
    result(n + "the home offers nothing after it", "FAIL" if again else "PASS", "; ".join(again) or "two looks of half a minute")
    out(f"am start -n {PAGE}")
    whole, page, t = start_of("تلفزيونك محدّث: %s"), [], time.monotonic()
    while time.monotonic() - t < 60 and not any(w.startswith(whole) or w in (words("حدّث الحين"), words("نسخة تجريبية")) for w in page):
        time.sleep(3)
        page = ours_on(dl.nodes())
    shot(f"39-{tag}-page")
    good = any(w.startswith(whole) for w in page) and len(files()) == before
    result(n + "the update's page says that all is there", "PASS" if good else "FAIL", f"{len(files()) - before} more files; {page[:8]}")
    key("BACK")


def clean():
    """our home alone, and the page that brings the second app"""
    n = "39 clean: "
    official, ours = build_in(OFFICIAL), build_in(OURS)
    bare()
    ok, o = install(NEW_HOME, "-g")
    if not ok:
        return result(n + "our home alone is on the TV", "FAIL", o)
    make_default()
    open_home(12)
    may_install()
    ASKED.clear()
    out(f"am start -n {SECOND}")
    time.sleep(6)
    if not reach(words("نزّل وثبّت")):
        shot("39-clean-no-button")
        return result(n + "«ثبّت الجزء الثاني» has its button under the remote", "FAIL", f"{front()}: {[x[0] for x in dl.nodes() if x[0]][:10]}")
    seen, t = [], time.monotonic()
    while time.monotonic() - t < 240 and not dl.on_tv(SAVER)[1]:
        time.sleep(2)
        ns = dl.nodes()
        for w in ours_on(ns):
            if w not in seen:
                seen.append(w)
        if (q := theirs(ns)):
            key("DPAD_CENTER") if q[0][4] else dl.tap(q[0])
    shot("39-clean-end")
    got = dl.on_tv(SAVER)[1]
    result(n + "the screensaver that comes is apk-beta's", "PASS" if got == ours else "FAIL", f"home {dl.on_tv(HOME)[1]}, screensaver {got}; apk-beta {ours}, apk-latest {official}; seen: " + " | ".join(seen)[:300])
    result(n + "only apk-beta's file was fetched", "PASS" if files() and all(a[0] == OURS for a in files()) else "FAIL", str(files()))


def run():
    missing = [f for f in ("old-app-debug.apk", OLD_HOME, "app-debug.apk", "next-app-debug.apk", NEW_HOME) if not os.path.exists(f"{APKS}/{f}")]
    if missing:
        return result("39 the beta by its own link", "FAIL" if missing[0][:3] != "old" else "SKIP", f"not built in this run: {missing}")
    web = http.server.ThreadingHTTPServer(("0.0.0.0", dl.PORT), functools.partial(Releases))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    try:
        serve((900, ""))
        by_link("ahead")
        clean()
        serve((901, "next-"))
        by_link("same")
    finally:
        web.shutdown()
        web.server_close()
