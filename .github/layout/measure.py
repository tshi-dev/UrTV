#!/usr/bin/env python3
"""Measures the layout the emulator drew (.github/layout/shoot.sh), against docs/design/LAYOUT.md:

  1. one left edge and one right edge: every block of the home (the quick buttons, the side cards, the strip's cards, the dock) starts on the
     grid's edge within 2 px (§1);
  2. nothing escapes its container: a focused view, scaled as drawn, lies inside its parent (§5);
  3. the shape never changes on focus: the focused settings row has the corner radius of the others (§5).

It reads the lines the debug apps log, tag UrTVLayout (LayoutProbe in both apps), and the cards' page's console line UrTVRects:

  UrTVLayout block <name> <l> <t> <r> <b>                       a home block in window px
  UrTVLayout web <id> <l> <t> <r> <b>                           where the cards' page <id> (side, row, cards, football) sits
  UrTVLayout focus <name> <l> <t> <r> <b> in <l> <t> <r> <b>    a focused view as drawn (scale included) and its container
  UrTVLayout row <0|1> <radius px>                              a settings row's corner radius, 1 = focused
  UrTVRects {"id": "<id>", "dpr": <n>, "cards": [[l, t, r, b], ...]}   the page's cards in its CSS px

    python3 .github/layout/measure.py OUT_DIR [--require]

Writes OUT_DIR/measure.txt; exits 1 on a rule broken (and with --require, on a home or settings shot that logged nothing).
"""
import glob
import json
import os
import re
import sys

TOL = 2


def lines(path):
    try:
        with open(path, encoding="utf-8", errors="replace") as f:
            return f.read().splitlines()
    except OSError:
        return []


def parse(path):
    blocks, webs, rects, focus, rows, tiles = {}, {}, {}, [], [], {}
    for ln in lines(path):
        m = re.search(r"UrTVLayout:? (.*)$", ln)
        if m:
            p = m.group(1).split('"')[0].split()   # a page's console line ends in '", source: …'
            try:
                if p[0] == "block":
                    blocks[p[1]] = [int(x) for x in p[2:6]]
                elif p[0] == "web":
                    webs[p[1]] = [int(x) for x in p[2:6]]
                elif p[0] == "focus" and len(p) >= 11:
                    focus.append((p[1], [int(x) for x in p[2:6]], [int(x) for x in p[7:11]]))
                elif p[0] == "row":
                    rows.append((p[1] == "1", float(p[2])))
                elif p[0] == "clip" and len(p) >= 6:
                    blocks.setdefault("_clips", []).append((p[1], [int(x) for x in p[2:6]]))
                elif p[0] == "clock":
                    blocks["_clock"] = float(p[1])
                elif p[0] == "tile":
                    tiles[int(p[1])] = p[2]
                elif p[0] == "pad" and len(p) >= 4:
                    blocks.setdefault("_pads", []).append((p[1], float(p[2]), float(p[3])))
            except (ValueError, IndexError):
                pass
            continue
        m = re.search(r"UrTVRects (\{.*\})", ln)
        if m:
            try:
                j = json.loads(m.group(1).replace('\\"', '"'))
                rects[j["id"]] = j
            except (ValueError, KeyError):
                pass
    # the page's cards in window px: the page's own place plus its CSS rects times its pixel ratio
    for wid, j in rects.items():
        w = webs.get(wid)
        if not w or not j.get("cards"):
            continue
        d = float(j.get("dpr", 1))
        cs = [[w[0] + round(c[0] * d), w[1] + round(c[1] * d), w[0] + round(c[2] * d), w[1] + round(c[3] * d)] for c in j["cards"]]
        blocks["cards:" + wid] = [min(c[0] for c in cs), min(c[1] for c in cs), max(c[2] for c in cs), max(c[3] for c in cs)]
    blocks["_tiles"] = tiles
    return blocks, focus, rows


def check(name, blocks, focus, rows):
    out, bad = [], 0
    if name.startswith("home-"):
        # the start-side edge every block shares (left) and the end edge the full-width ones share (right)
        lefts = {k: v[0] for k, v in blocks.items() if k in ("pills", "dock", "cards:side", "cards:cards", "cards:football") or (k == "cards:row" and v[0] < 960 and "cards:side" not in blocks)}   # beside the side column the strip starts at the 4th column (LAYOUT.md §1)
        rights = {k: v[2] for k, v in blocks.items() if k in ("dock", "cards:row", "cards:football", "greeting")}
        for side, d in (("left", lefts), ("right", rights)):
            if len(d) >= 2:
                spread = max(d.values()) - min(d.values())
                ok = spread <= TOL
                bad += not ok
                out.append(f"  {'ok ' if ok else 'BAD'} {side} edges {spread} px apart: " + ", ".join(f"{k} {v}" for k, v in sorted(d.items())))
        if "dock" in blocks:
            above = [v[3] for k, v in blocks.items() if k.startswith("cards:") and v[3] <= blocks["dock"][3] and v[1] < blocks["dock"][1]]
            if above:
                gap = blocks["dock"][1] - max(above)
                ok = gap >= 24
                bad += not ok
                out.append(f"  {'ok ' if ok else 'BAD'} gap above the dock {gap} px (24 at least)")
    if "cards:side" in blocks and "cards:row" in blocks and name.startswith("home-"):   # LAYOUT.md §2, «كنبة»'s shelf: the strip and the column's last card on one line
        d = abs(blocks["cards:side"][3] - blocks["cards:row"][3])
        ok = d <= 2
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} the shelf: the strip's cards and the side column's last card end {d} px apart (2 at most)")
    if "digits" in blocks and "datestack" in blocks and name.startswith("home-"):
        gap = blocks["digits"][1] - blocks["datestack"][3]
        ok = gap >= 12
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} the date's stack ends {gap} px above the big clock's digits (12 at least)")
    if "datestack" in blocks and "greetnear" in blocks and (name.startswith("home-") or name.startswith("font13-home")):
        d, g = blocks["datestack"], blocks["greetnear"]   # the greeting's lines that stand on the date's lines
        if d[1] < g[3] and g[1] < d[3]:
            gap = max(g[0] - d[2], d[0] - g[2])
            ok = gap >= 32
            bad += not ok
            out.append(f"  {'ok ' if ok else 'BAD'} the date's stack {gap} px from the greeting's column on the same lines (32 at least)")
    if "datestack" in blocks and "pillsbottom" in blocks and (name.startswith("home-") or name.startswith("font13-home")) and "pills" in blocks:
        gap = blocks["datestack"][1] - blocks["pillsbottom"][3]   # the date's stack under the buttons' panel's line, at least 16 px clear
        ok = gap >= 16
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} the date's stack {gap} px under the buttons' panel (16 at least)")
    clips = blocks.pop("_clips", [])
    seen = set()
    for what, r in clips:
        if r[2] <= 0 or r[0] >= 1920 or r[3] <= 0 or r[1] >= 1080 or (what, tuple(r)) in seen:   # off the screen: not shown
            continue
        seen.add((what, tuple(r)))
        bad += 1
        out.append(f"  BAD words cut ({what}) at {r} (LAYOUT.md §3: boxes grow, words are never cut)")
    clock = blocks.pop("_clock", None)
    if clock is not None and name.startswith("home-"):   # the home's line only (one can land while the settings open over it)
        ok = clock >= 3
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} the big clock's digits against the photo behind them {clock:.2f}:1 (3 at least)")
    tiles = blocks.pop("_tiles", {})
    if tiles:
        bad_tiles = sorted(i for i, w in tiles.items() if w == "default")
        ok = not bad_tiles
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} dock tiles drawn from the system's default icon: {bad_tiles or 'none'} ({sum(w == 'monogram' for w in tiles.values())} monograms)")
    for card, top, bottom in blocks.pop("_pads", []):
        ok = abs(top - bottom) <= 4
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} card {card}: padding top {top:.0f} bottom {bottom:.0f} (equal within 4 px)")
    for n, r, p in focus:
        ok = r[0] >= p[0] - 0 and r[1] >= p[1] and r[2] <= p[2] and r[3] <= p[3]
        bad += not ok
        out.append(f"  {'ok ' if ok else 'BAD'} focused {n} {r} inside {p}")
    if rows:
        f = {r for fo, r in rows if fo}
        u = {r for fo, r in rows if not fo}
        if f and u:
            ok = max(f | u) - min(f | u) < 0.5
            bad += not ok
            out.append(f"  {'ok ' if ok else 'BAD'} row corners: focused {sorted(f)} unfocused {sorted(u)}")
    return out, bad


def main():
    d = sys.argv[1]
    require = "--require" in sys.argv
    report, bad, empty = [], 0, []
    for png in sorted(glob.glob(os.path.join(d, "*.png"))):
        name = os.path.basename(png)[:-4]
        blocks, focus, rows = parse(os.path.join(d, name + ".layout.txt"))
        out, b = check(name, blocks, focus, rows)
        bad += b
        if not out:
            empty.append(name)
            out = ["  (nothing logged)"]
        report.append(name)
        report += out
    if require and empty:
        report.append("missing: " + ", ".join(empty))
    text = "\n".join(report) + f"\n\n{bad} rule(s) broken\n"
    with open(os.path.join(d, "measure.txt"), "w", encoding="utf-8") as f:
        f.write(text)
    print(text)
    sys.exit(1 if bad or (require and empty) else 0)


if __name__ == "__main__":
    main()
