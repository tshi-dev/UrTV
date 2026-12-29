#!/usr/bin/env python3
"""R-1212: every bundled question about the order of the surahs is checked against the app's own list of them (the answer, and that every choice is a surah).
«Which surah comes after Al-Fajr» was answered «Valletta»: a word swap meant for Malta's capital had changed سورة البلد too."""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else f"  -> {extra}"))
    failed += not ok

def plain(t):
    t = re.sub("[\u064b-\u0670\u06d6-\u06ed\u0640]", "", t)
    for a, b in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ى", "ي"), ("ة", "ه")): t = t.replace(a, b)
    return t.strip()
names = [plain(s["name"]) for s in json.loads((ROOT / "android/launcher/src/main/assets/quran/surahs.json").read_text(encoding="utf-8"))["surahs"]]
check("the app's list has 114 surahs", len(names) == len(set(names)) == 114, len(names))
digits = str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789")
for f in ("quiz/bank.json", "quiz/starter.json", "games/letter-hive.json"):
    d = json.loads((ROOT / "assets" / f).read_text(encoding="utf-8")); items = d.get("items") or list(d["q"].values()) if isinstance(d, dict) else d
    seen, wrong = 0, []
    for x in items:
        after, number = re.search("بعد سورة ([^؟]+?)(?: في المصحف)?؟", x["q"][0]), re.search("ما اسم السورة رقم ([٠-٩0-9]+)", x["q"][0])
        if not x["i"].startswith("qu-") or not (after or number): continue
        seen += 1
        at = names.index(plain(after.group(1))) + 1 if after else int(number.group(1).translate(digits)) - 1
        if names[at] != plain(x["a"][0]): wrong.append((x["i"], x["a"][0], "want " + names[at]))
        wrong += [(x["i"], w[0], "is no surah") for w in x["w"] if plain(w[0]) not in names]
    check(f"{f}: {seen} questions of the surahs' order, each with its right answer and only surahs as choices", not wrong, wrong)
sys.exit(1 if failed else 0)
