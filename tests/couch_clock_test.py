#!/usr/bin/env python3
"""4.4 «كنبة» (docs/design/LAYOUT.md §10): the big clock behind the mountain, proven here for every minute of the day, so nothing is weighed on the TV.

Every scene of assets/scenes/couch-clock.tsv, 1440 minutes, Arabic and Latin digits, 12 and 24 hours: the scenery hides the lowest fifth of the digits at
most, and no digit can be taken for another one: what is left to see tells it from each of the other nine.

    python3 tests/couch_clock_test.py      (Pillow and numpy; the digits' own shapes need the app's font, assets/fonts/Thmanyah-Light.woff2: not in the
                                            repository (its licence), so without it the rule on the scenery alone runs, which is the stricter one)"""
import re, sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "android/launcher/src/main"
SCENES = MAIN / "assets/scenes"
plan = (MAIN / "java/sa/urtv/home/CouchPlan.java").read_text(encoding="utf-8")
clock = (MAIN / "java/sa/urtv/home/CouchClock.java").read_text(encoding="utf-8")
num = lambda n: float(re.search(rf"\b{n} = (-?[\d.]+)f?\b", plan).group(1))
DIGIT, TALL, SPACING, COVER, TOP, TOP_MIN = (num(n) for n in ("DIGIT", "TALL", "SPACING", "COVER", "CLOCK_TOP", "CLOCK_TOP_MIN"))
W, H = 1920, 1080
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


lines = [l.split("\t") for l in (SCENES / "couch-clock.tsv").read_text(encoding="utf-8").splitlines() if l and not l.startswith("#")]
check("the table: one line a scene, seven columns", all(len(l) == 7 for l in lines) and len({(l[0], l[1]) for l in lines}) == len(lines), [l for l in lines if len(l) != 7])
want = {("saudi", s) for s in ("riyadh", "alula", "dunes", "redsea", "hisma", "tamya", "sands", "najran", "hegra", "edge", "farasan")} | {("couch", s) for s in ("night", "golden", "water", "fog", "dawn")}
check("every scene of both packs has its line", {(l[0], l[1]) for l in lines} == want, want ^ {(l[0], l[1]) for l in lines})
own = SCENES / "saudi/riyadh.jpg"
check("the photo in the app is the one that was checked (its size)", str(own.stat().st_size) == next(l[2] for l in lines if l[1] == "riyadh"), own.stat().st_size)

masks = {}
for pack, sid, size, top, cut, at, tint in lines:
    m = np.zeros((H, W), bool)
    if cut != "-":
        x, y, w, h = map(int, at.split(","))
        im = Image.open(SCENES / cut).convert("RGBA")
        check(f"{sid}: the cut-out's file has its box's shape and is small", abs(im.width / im.height - w / h) < 0.01 and (SCENES / cut).stat().st_size < 60_000, (im.size, at, (SCENES / cut).stat().st_size))
        a = np.asarray(im.resize((w, h), Image.BILINEAR))[..., 3]
        m[y:y + h, x:x + w] = a > 96
        check(f"{sid}: the scenery's edge inside its box, not cut by it (top and sides over the digits' foot)", not (a[0] > 96).any() and y + h >= int(top) + DIGIT + 20, (a[0].max(), y + h))
    masks[sid] = m
    top = int(top)
    check(f"{sid}: the digits' top between {TOP_MIN:.0f} and {TOP:.0f}", TOP_MIN <= top <= TOP, top)
    foot = top + DIGIT
    band = m[: int(round(foot - COVER * DIGIT)), 480:1440]
    check(f"{sid}: no scenery over the upper four fifths of the digits, at any place a digit can stand", not band.any(), np.argwhere(band)[:1])

minutes = [(h, m) for h in range(24) for m in range(60)]
times = lambda h, m, h24: f"{h if h24 else (h % 12 or 12)}:{m:02d}"
ARABIC = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
font_file = ROOT / "assets/fonts/Thmanyah-Light.woff2"
check("the clock draws the shapes this test draws (their size from ٨ or 8, their places one after the other)",
      'p.getTextPath(time.matches(".*[0-9].*") ? "8" : "٨", 0, 1, 0, 0, one);' in clock and "x += p.measureText(time, i, i + 1) + 200 * CouchPlan.SPACING;" in clock)
if not font_file.is_file():
    print("NOTE the app's font is not here: the digits' own shapes were not drawn")
else:
    # the digits at four times the size, then down to the screen's: the same outlines CouchClock.digits makes
    S = 4
    X0, X1, Y0, Y1 = 300, 1620, 60, 480   # the part of the screen the digits are in
    f = ImageFont.truetype(str(font_file), 200 * S)
    shapes, wide = {}, {}
    for digits, eight in (("0123456789:", "8"), ("٠١٢٣٤٥٦٧٨٩:", "٨")):
        l, t, r, b = f.getbbox(eight, anchor="ls")
        tall = DIGIT / ((b - t) / S)
        for ch in digits:
            x0, y0, x1, y1 = f.getbbox(ch, anchor="ls")
            im = Image.new("L", (x1 - x0 + 8, y1 - y0 + 8))
            ImageDraw.Draw(im).text((4 - x0, 4 - y0), ch, font=f, fill=255, anchor="ls")
            kx, ky = tall / TALL / S, tall / S
            im = im.resize((round(im.width * kx), round(im.height * ky)), Image.LANCZOS)
            shapes[eight, ch] = (np.asarray(im) > 127, (x0 - 4) * kx, (y0 - 4 - t) * ky)
            wide[eight, ch] = (f.getlength(ch) / S + 200 * SPACING) * tall / TALL

    def put(eight, ch, x, top):
        a, dx, dy = shapes[eight, ch]
        out = np.zeros((Y1 - Y0, X1 - X0), bool)
        l, t = int(round(x + dx)) - X0, int(round(top + dy)) - Y0
        out[t:t + a.shape[0], l:l + a.shape[1]] = a
        return out

    # how much tells two digits apart, whole: the measure for what is left of it behind the mountain
    def apart(eight, a, b, x, top, seen):
        xa, xb = x + wide[eight, a] / 2, x + wide[eight, b] / 2   # about one middle: a digit is read in its place, not by its left edge
        mid = max(xa, xb)
        d = put(eight, a, x + mid - xa, top) ^ put(eight, b, x + mid - xb, top)
        return (d & seen).sum(), d.sum()

    for sid in (l[1] for l in lines):
        m, top = masks[sid][Y0:Y1, X0:X1], int(next(l[3] for l in lines if l[1] == sid))
        done, worst_cover, worst_left, widest = {}, (0, ""), (1, ""), 0
        for h24 in (False, True):
            for eight in ("8", "٨"):
                for h, mi in minutes:
                    t = times(h, mi, h24)
                    if eight == "٨": t = t.translate(ARABIC)
                    xs, x = [], 0.0
                    for ch in t: xs.append(x); x += wide[eight, ch]
                    left = min(xs[i] + shapes[eight, c][1] for i, c in enumerate(t)); right = max(xs[i] + shapes[eight, c][1] + shapes[eight, c][0].shape[1] for i, c in enumerate(t))
                    x0 = round(W / 2 - (left + right) / 2)
                    widest = max(widest, right - left)
                    for i, ch in enumerate(t):
                        if ch == ":" or not m.any(): continue
                        key = (eight, ch, round(x0 + xs[i]))
                        if key in done: continue
                        done[key] = True
                        ink = put(eight, ch, key[2], top)
                        gone = (ink & m).sum() / ink.sum()
                        if gone > worst_cover[0]: worst_cover = (gone, t)
                        if gone == 0: continue
                        for other in ("0123456789" if eight == "8" else "٠١٢٣٤٥٦٧٨٩"):
                            if other == ch: continue
                            left_, whole = apart(eight, ch, other, key[2], top, ~m)
                            if left_ / whole < worst_left[0]: worst_left = (left_ / whole, f"{t}: {ch} / {other}")
        check(f"{sid}: 1440 minutes, both digits, 12 and 24 hours: the widest time inside the look's edges", widest < 1920 - 2 * 330, widest)
        if m.any():
            check(f"{sid}: no digit loses more than a third of its ink (most: {worst_cover[0]:.0%}, {worst_cover[1]})", worst_cover[0] <= 0.34, worst_cover)
            check(f"{sid}: no digit can be taken for another: of what tells two apart at least half is seen (least: {worst_left[0]:.0%}, {worst_left[1]})", worst_left[0] >= 0.5, worst_left)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
