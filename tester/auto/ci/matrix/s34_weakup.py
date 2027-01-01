"""34 the update of 4.4 by its own page («تحديث تلفزيوني»), keys only, from this machine's own «release»:
  weak    900 to 901 over a line that is slow, breaks in the middle of each file three times and is away for a minute: it goes on from where it stopped and ends whole
  again   901 to 902 on a good line: the second update by the same page; from Android 12 on no question should come any more
  home    900 to 901 again from new, and Home is pressed at Android's first question: the page finishes the rest
Counted: Android's questions, the seconds, the bytes asked for twice."""
import functools
import http.server
import os
import threading
import time
from tvlib import *
import s12_download as dl
import s16_button as up

LINE = {"rate": 0, "cuts": (), "away": 0}
SENT, DEAD = {}, [0.0]
LOCK = threading.Lock()


class Weak(dl.Files):
    """the release as GitHub gives it: an ETag, a Content-Range, a 206; and the line's troubles"""
    def log_message(self, *a):
        pass

    def do_GET(self):
        path = self.translate_path(self.path)
        name = self.path.rsplit("/", 1)[-1]
        if not os.path.isfile(path):
            return self.send_error(404)
        if time.monotonic() < DEAD[0]:
            self.close_connection = True
            return self.connection.close()
        size, start, tag = os.path.getsize(path), 0, f'"{os.path.basename(path)}-{os.path.getsize(path)}"'
        r = self.headers.get("Range", "")
        if r.startswith("bytes=") and self.headers.get("If-Range", tag) == tag:
            start = int(r[6:].split("-")[0])
        self.send_response(206 if start else 200)
        self.send_header("Content-Length", str(size - start))
        self.send_header("ETag", tag)
        if start:
            self.send_header("Content-Range", f"bytes {start}-{size - 1}/{size}")
        self.end_headers()
        with LOCK:
            row = SENT.setdefault(name, {"size": size, "bytes": 0, "asks": 0, "from": [], "cut": 0})
            row["asks"] += 1
            row["from"].append(start)
        with open(path, "rb") as f:
            f.seek(start)
            at = start
            while (b := f.read(65536)):
                cut = LINE["cuts"][row["cut"]] if size > 300000 and row["cut"] < len(LINE["cuts"]) else None
                if cut is not None and at >= size * cut:
                    row["cut"] += 1
                    if row["cut"] == 2 and LINE["away"]:
                        DEAD[0] = time.monotonic() + LINE["away"]
                    self.close_connection = True
                    return self.connection.close()
                self.wfile.write(b)
                at += len(b)
                row["bytes"] += len(b)
                if LINE["rate"]:
                    time.sleep(len(b) / LINE["rate"])


def fresh():
    for p in STATE.get("off", []):
        out(f"pm enable --user 0 {p}")
    out(f"pm uninstall {HOME}")
    out(f"pm uninstall {SAVER}")
    time.sleep(3)
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result("34 this build is on the TV", "FAIL", f"{apk}: {o}")
            return False
    make_default()
    open_home(12)
    saver(f"--es city '{up.RIYADH}' --es home_panel stocks,verse --es accent teal --es clock24 on --es lang {LANG} --es start same")
    out(f"appops set {HOME} REQUEST_INSTALL_PACKAGES allow")
    time.sleep(3)
    return True


def update(tag, target, limit, home_at_question=False):
    """(done, Android's questions, words seen, seconds)"""
    seen, asked, shots, last, t, left = [], 0, 0, 0.0, time.monotonic(), home_at_question
    out(f"am start -n {up.PAGE}")
    pressed = ("", 0.0)
    while time.monotonic() - t < limit:
        time.sleep(2)
        now = {p: dl.on_tv(p)[1] for p in (SAVER, HOME)}
        if all(v >= target for v in now.values()):
            time.sleep(12)
            return True, asked, seen, round(time.monotonic() - t)
        ns = dl.nodes()
        for w in [n[0] for n in ns if n[0]]:
            if w not in seen and len(seen) < 60:
                seen.append(w)
                if shots < 16:
                    shots += 1
                    shot(f"34-{tag}-{shots:02d}")
        theirs = [n for n in ns if n[0].strip().lower() in dl.INSTALL and any(x in n[7] for x in ("packageinstaller", "vending", "gms"))]
        if theirs:
            if time.monotonic() - last > 8:
                asked += 1
            last = time.monotonic()
            if left:
                left = False
                key("HOME")
                time.sleep(8)
                shot(f"34-{tag}-home-pressed")
                result(f"34 {tag}: Home at Android's question", "INFO", f"{front()} in front; {[n[0] for n in dl.nodes() if n[0]][:10]}")
                out(f"am start -n {up.PAGE}")
                continue
            if theirs[0][4]:
                key("DPAD_CENTER")
            else:
                dl.tap(theirs[0])
            continue
        ours = [n for n in ns if n[4] and n[7] == HOME and n[0]]
        if ours and front().endswith("UpdateActivity"):
            if ours[0][0] != pressed[0] or time.monotonic() - pressed[1] > 30:
                key("DPAD_CENTER")
                pressed = (ours[0][0], time.monotonic())
        elif time.monotonic() - t > 60 and not front().startswith(("sa.urtv.home/.UpdateActivity", "com.android.packageinstaller", "com.google.android.packageinstaller")) and not any("installer" in n[7] for n in ns):
            out(f"am start -n {up.PAGE}")
    return False, asked, seen, limit


def said(seen):
    return " | ".join(seen)[:600]


def whole(tag, was):
    now = up.facts()
    lost = [f"{k}: «{str(was[k])[:200]}» became «{str(now[k])[:200]}»" for k in was if was[k] is not None and was[k] != now[k]]
    result(f"34 {tag}: everything is kept", "FAIL" if lost else "PASS", "; ".join(lost))
    t = time.monotonic()
    key("HOME")
    while time.monotonic() - t < 40 and not resolves().startswith("sa.urtv."):
        time.sleep(1)
    w = walk(12)
    result(f"34 {tag}: the remote after it", "PASS" if not w["away"] and w["moves"] >= 5 else "FAIL", f"{front()}, focus moved {w['moves']} of {w['n']}, slowest {w['max']:.1f} s {w['away']}")


def serve(build):
    pre = {901: "next-", 902: "third-"}[build]
    dl.Files.REL.update({"urtv-screensaver.apk": f"{pre}app-debug.apk", "urtv-home.apk": f"{pre}launcher-debug.apk", "version.txt": "version.txt"})
    dl.Files.NEXT = {"none": "none"}
    with open(f"{APKS}/version.txt", "w", encoding="ascii") as f:
        f.write(f"3.{build}\n")
    SENT.clear()


def run():
    api = int(out("getprop ro.build.version.sdk").strip() or 0)
    web = http.server.ThreadingHTTPServer(("0.0.0.0", dl.PORT), functools.partial(Weak, directory=APKS))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    out("am start -W -a android.settings.SETTINGS", 60)
    time.sleep(3)
    key("HOME")
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()
    try:
        serve(901)
        if not fresh():
            return
        was = up.facts()
        LINE.update(rate=1_500_000, cuts=(0.3, 0.6, 0.85), away=60)
        ok, asked, seen, secs = update("weak", 901, 900)
        big = {n: r for n, r in SENT.items() if r["size"] > 300000}
        twice = {n: round(r["bytes"] / r["size"], 2) for n, r in big.items()}
        result("34 weak: the update ends whole over a line that breaks", "PASS" if ok else "FAIL", f"{secs} s, {asked} questions of Android; sent {twice} times the file, asked from {[r['from'] for r in big.values()]}; seen: {said(seen)}")
        result("34 weak: no byte is fetched twice", "PASS" if big and all(v < 1.15 for v in twice.values()) else "FAIL", str(twice))
        if not ok:
            shot("34-weak-stuck")
            return
        whole("weak", was)
        LINE.update(rate=0, cuts=(), away=0)
        serve(902)
        ok, asked, seen, secs = update("again", 902, 420)
        good = ok and (asked == 0 or api < 31)
        result("34 again: the second update by the page", "PASS" if good else "FAIL", f"Android API {api}: {asked} questions, {secs} s; seen: {said(seen)}")
        whole("again", was)
        serve(901)
        if not fresh():
            return
        was = up.facts()
        ok, asked, seen, secs = update("home", 901, 600, home_at_question=True)
        result("34 home: Home at the question, and the page finishes it", "PASS" if ok else "FAIL", f"{asked} questions, {secs} s; seen: {said(seen)}")
        whole("home", was)
    finally:
        web.shutdown()
        web.server_close()
