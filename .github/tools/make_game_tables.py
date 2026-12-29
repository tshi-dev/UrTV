#!/usr/bin/env python3
"""Writes assets/art/tables.json: the tables that lie under a game in both looks, as paths GameArt draws once (beside scenes.json, which games/art/make_art.mjs writes).
«wood»: the table of «دومينو» (docs/DOMINO.md, the drawing of 27 Dec 2026): seven planks, their grain, the light in the middle and the woven band on top.
The same numbers every time. Run: python3 .github/tools/make_game_tables.py   (--check: say when the file is not what this writes)"""
import json, random, sys
from pathlib import Path

F = Path(__file__).resolve().parents[2] / "assets/art/tables.json"
r = random.Random(27)
box = lambda x, y, w, h: f"M{x} {y}L{x + w} {y}L{x + w} {y + h}L{x} {y + h}Z"
n = lambda v: f"{v:.1f}".rstrip("0").rstrip(".")
steps = []
def lit(c, x, y):   # the light in the middle and the dark at the edges, worked into the plank's own colour: one solid gradient, so a 16 bit picture shows no coloured bands
    k = ((x - 960) ** 2 + ((y - 497) * 1.15) ** 2) ** .5 / 1150; w = [int(c[j:j + 2], 16) for j in (1, 3, 5)]
    to, a = ((255, 201, 138), .14 * (1 - k / .55)) if k < .55 else ((20, 9, 3), min(.58, .58 * ((k - .55) / .5) ** 1.3))
    return "#" + "".join(f"{round(v + (t - v) * a):02X}" for v, t in zip(w, to))
for i in range(7):
    y = i * 155; c = ["#58341B", "#5D3A1F", "#543119", "#613D22", "#56331A"][i % 5]
    steps.append({"d": box(0, y, 1920, 155), "f": {"g": "l", "v": [0, 0, 1920, 0], "s": [[round(j / 12, 4), lit(c, 160 * j, y + 77)] for j in range(13)], "m": [1, 0, 0, 1, 0, 0]}})
grain = {"#2A150826": [], "#2A150840": [], "#A8754626": []}   # the grain: long thin lenses, dark ones and a few light ones
for k in range(190):
    w, h = r.uniform(260, 1100), r.uniform(1.2, 4.2); x, y = r.uniform(-300, 1800), r.uniform(44, 1078); b = r.uniform(-3, 3)
    grain[r.choice(["#2A150826"] * 5 + ["#2A150840"] * 3 + ["#A8754626"] * 3)].append(f"M{n(x)} {n(y)}Q{n(x + w / 2)} {n(y + b - h)} {n(x + w)} {n(y + b)}Q{n(x + w / 2)} {n(y + b + h)} {n(x)} {n(y)}Z")
steps += [{"d": "".join(v), "f": c} for c, v in grain.items()]
for i in range(1, 7):
    steps += [{"d": box(0, i * 155 - 4, 1920, 4), "f": "#2B1609B0"}, {"d": box(0, i * 155, 1920, 2), "f": "#9A684055"}]
dia = lambda x, w, h: f"M{x} {20 - h}L{x + w} 20L{x} {20 + h}L{x - w} 20Z"
steps += [{"d": box(0, 0, 1920, 40), "f": "#7A1F17"}, {"d": "".join(dia(24 + 48 * i, 17, 15) for i in range(40)), "f": "#F2A93B"}, {"d": "".join(dia(24 + 48 * i, 9, 8) for i in range(40)), "f": "#16140F"}]
out = json.dumps({"places": {"wood": steps}}, ensure_ascii=False, separators=(",", ":")) + "\n"
if "--check" in sys.argv: sys.exit(0 if F.exists() and F.read_text(encoding="utf-8") == out else "assets/art/tables.json is not what .github/tools/make_game_tables.py writes: run it")
F.write_text(out, encoding="utf-8"); print("tables.json", len(out))
