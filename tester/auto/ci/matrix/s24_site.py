"""24 pictures of the games while they are played, for the website: four phones made of code sit in the tent and answer (made-up names). It judges nothing but that each game began."""
import json
import re
import time
import urllib.parse
import urllib.request
from tvlib import *
from s10_games import start

GAMES = [("quran-verse", "QuranVerseActivity"), ("reciter", "QuranReciterActivity"), ("quiz", "QuizActivity"), ("closest", "ClosestActivity"), ("liar", "LiarActivity"), ("emoji", "EmojiActivity"),
         ("link", "LinkActivity"), ("logic", "LogicActivity"), ("maths", "MathActivity"), ("author", "AuthorActivity"), ("draw", "DrawActivity"), ("forehead", "ForeheadActivity"), ("night", "NightActivity")]
WHO = [("سعد", "saad"), ("نورة", "noura"), ("ماجد", "majed"), ("الجدة", "jaddah")]
SAYS = ["القهوة أول", "بعد العصر", "عند الجدة", "ولا مرة"]
HOUSE = "200,900 200,480 800,480 800,900 200,900;150,490 500,180 850,490;430,900 430,660 570,660 570,900;270,560 370,560 370,660 270,660 270,560;630,560 730,560 730,660 630,660 630,560;60,900 960,900"
SUN = "860,60 900,75 920,110 905,150 865,165 825,150 810,110 825,75 860,60;860,190 860,230;760,110 720,110;790,180 760,210;930,180 960,210"


def room(secs):
    for _ in range(secs):
        m = re.findall(r"FAKEROOM\s*: room (\d+) (\d+)", out("logcat -d -s FAKEROOM:I", 30))
        if m:
            return m[-1]
        time.sleep(1)
    return None


class Phone:
    def __init__(self, i, port, code):
        self.i, self.port, self.code, self.token, self.seen, self.at, self.done, self.drew = i, port, code, "", None, 0, None, 0

    def ask(self, path, **k):
        data = urllib.parse.urlencode(dict(k, c=self.code))
        url = f"http://127.0.0.1:{self.port}/api/{path}"
        try:
            with urllib.request.urlopen(url + "?" + data if path == "state" else urllib.request.Request(url, data.encode()), timeout=6) as r:
                return json.loads(r.read())
        except Exception as e:
            return {"ok": False, "e": repr(e)}

    def join(self):
        a = self.ask("join", n=WHO[self.i][0], k=self.i, p=WHO[self.i][1])
        self.token = a.get("t", "")
        return a

    def step(self):
        """looks at its card and answers it once, after a while of its own; says whether it had something to do"""
        s = self.ask("state", t=self.token)
        if not s.get("ok"):
            return False
        now = time.monotonic()
        if "q" in s and s.get("ph") == "question":   # «الأسرع»
            q = s["q"]
            if self.seen != q["i"]:
                self.seen, self.at = q["i"], now
            if self.done != q["i"] and now - self.at > 7 + 2 * self.i:
                self.ask("answer", t=self.token, q=q["i"], a=(q["i"] + self.i) % 4, x=q.get("x", ""))
                self.done = q["i"]
            return True
        c = s.get("card") or {}
        kind, cid = c.get("kind", ""), c.get("id")
        if kind in ("", "wait"):
            return False
        if self.seen != cid:
            self.seen, self.at, self.drew = cid, now, 0
        if kind == "draw":
            for n, x in enumerate((HOUSE, SUN)):
                if self.drew == n and now - self.at > 3 + 5 * n:
                    self.ask("draw", t=self.token, q=cid, x=x)
                    self.drew = n + 1
                    break
            return now - self.at < 45
        if self.done == cid or now - self.at < 7 + 2 * self.i:
            return True
        a, x, opts, acts = 0, "", c.get("opts") or [], c.get("acts") or []
        if kind == "vote":
            a = next(n for n in ((self.i + 1) % max(1, len(opts)), 0, 1) if n != c.get("self"))
        elif kind in ("act", "tilt", "key", "tiles", "say", "pick") and acts:
            a = acts[self.i % len(acts)] if kind in ("tiles", "pick") else acts[0]
            x = "2" if kind == "key" else ""
        elif kind == "order":
            x = ",".join(str(n) for n in range(len(opts)))
        elif kind == "text":
            m = re.search(r"(\d+)\s*([+×x*÷/−-])\s*(\d+)", c.get("text", "") + " " + c.get("note", ""))
            if m:
                p, r = int(m.group(1)), int(m.group(3))
                x = str({"+": p + r, "×": p * r, "x": p * r, "*": p * r, "÷": p // max(r, 1), "/": p // max(r, 1)}.get(m.group(2), p - r) + (self.i == 3))
            elif "رقم" in " ".join(opts) or "أقرب" in c.get("title", "") or self.numbers:
                x = str((40, 65, 90, 120)[self.i])
            else:
                x = "\n".join([SAYS[self.i]] * max(1, len(opts)))
        self.said = self.ask("answer", t=self.token, q=cid, a=a, x=x)
        if kind not in ("act", "tilt"):
            self.done = cid
        else:
            self.at = now   # an action card stays: the next word after a while
        return True


def play(name, act):
    out("logcat -c")
    if not start(act):
        result(f"24 {name}", "BROKEN", "it did not open")
        return
    time.sleep(5)
    if name == "reciter":   # «نزّل»: about 19 MB
        key("DPAD_CENTER", 8)
        time.sleep(110)
        shot("24-reciter-downloaded")
    got = None
    for _ in range(4):
        key("DPAD_CENTER", 8)
        got = room(4)
        if got:
            break
    if not got:
        shot(f"24-{name}-no-room")
        result(f"24 {name}", "BROKEN", "no room came")
        return
    port, code = got
    adb("forward", f"tcp:{port}", f"tcp:{port}")
    phones = [Phone(i, port, code) for i in range(4)]
    joined = []
    for p in phones:
        p.numbers = name == "closest"
        joined.append(p.join().get("ok"))
        time.sleep(1)
        if name in ("quran-verse", "quiz"):
            shot(f"24-{name}-tent-{p.i + 1}")
    time.sleep(3)
    shot(f"24-{name}-tent")
    key("DPAD_CENTER", 8)
    began, last, n, idle, kinds = time.monotonic(), 0, 0, time.monotonic(), set()
    while time.monotonic() - began < (150 if name in ("night", "draw", "forehead", "author", "liar") else 100):
        busy = [p.step() for p in phones]
        now = time.monotonic()
        if any(busy):
            idle = now
        elif now - idle > 13:   # the phones only wait: the TV wants its OK
            key("DPAD_CENTER", 8)
            idle = now
        if now - last > 5:
            last, n = now, n + 1
            shot(f"24-{name}-{n:02d}")
        time.sleep(.4)
    result(f"24 {name}", "PASS" if all(joined) else "FAIL", f"{sum(map(bool, joined))} phones sat down, {n} pictures; the last answers: {[getattr(p, 'said', None) for p in phones]}")
    adb("forward", "--remove", f"tcp:{port}")


def run():
    for name, act in GAMES:
        try:
            play(name, act)
        except Exception as e:
            result(f"24 {name}", "BROKEN", repr(e))
        out(f"am force-stop {SAVER}")
