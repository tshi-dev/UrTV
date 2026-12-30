#!/usr/bin/env python3
"""R-1731, R-1732 (30 Dec 2026, seen on a TV in «كمّل الآية»): our letters draw «الله» with a shadda of their own, and the text's own shadda stood on it twice.
The Quran in the games is drawn in the mushaf's own letters, whole, on the TV and on the phones; the hadith and the adhkar write the marked word without the ligature.
What a browser really draws: tests/quran_letters.test.mjs. Run: python3 tests/quran_letters_test.py"""
import hashlib, json, pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += 0 if ok else 1


ttf = ROOT / "android/app/src/main/assets/fonts/UthmanicHafs-v30.ttf"
want = "5c47602425fb4190327ab9e1a2e8ed2f53dceaf595d8ccc29ac32b8b209ad398"
check("the mushaf's font in the app is the publisher's file, unchanged (its notice names the same hash)", ttf.exists() and hashlib.sha256(ttf.read_bytes()).hexdigest() == want
      and all(want in p.read_text(encoding="utf-8") for p in (ROOT / "assets/fonts/UthmanicHafs-NOTICE.txt", ttf.with_name("UthmanicHafs-ttf-NOTICE.txt"))))
twice = [p.name for p in ttf.parent.iterdir() if (ROOT / "assets/fonts" / p.name).exists() or (ROOT / "android/launcher/src/main/assets/fonts" / p.name).exists()]
check("no file of the app's font folder has the name of one in the folders packed beside it (the build stops on two)", not twice, twice)
kit, items, view, verse = ((APP / n).read_text(encoding="utf-8") for n in ("GameActivity.java", "games/quran/QuranItems.java", "MushafText.java", "QuranVerseActivity.java"))
part = lambda name: kit[kit.index(name):].split("\n    }\n")[0]
check("a card and an answer ask first whether their words are the Quran's, and draw those in the mushaf's letters",
      "if (QuranItems.isVerse(words)) { TextView q = mushaf(words," in part("protected final TextView card(") and "verse ? mushaf(words," in part("String words, int state, float w, float hgt, float keep, float most)")
      and 'font("UthmanicHafs-v30")' in kit and 'startsWith("Uthmanic") ? ".ttf"' in kit)
check("both parts of every verse are known, exactly", "pieces.add(a.toString()); pieces.add(b.toString());" in items and "pieces.contains(s.toString())" in items)
check("the words are never shortened, cut or changed: broken at spaces only, no ellipsis", "setEllipsize" not in view and "substring" not in view and "replace(" not in view and 'split(" ")' in view)
check("the size follows the ink, so no mark is cut", "getTextBounds" in view and "h / Math.max(1, tall)" in view)
check("the surah's name is the plain one of the app's own list", '"quran/surahs.json"' in verse and "place(p.id)" in verse)

marks = r"[\u0670\u0671\u0653\u0656\u0657\u065e\u06d6-\u06ed\u08f0-\u08f3]"
page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
check("the phone's page has the mushaf's font and knows a verse by its marks", "src:url(/f/UthmanicHafs-v30.woff2)" in page and "/" + marks + "/.test(" in page and "quran(c.text + c.opts.join(''))" in page and "quran(c.note)" in page)
cards = 0; lost = []
for v in json.loads((ROOT / "assets/shared/verses.json").read_text(encoding="utf-8")):
    t = v["uthmani"].strip(); w = t.split(" ")
    if re.search("[-,]", v["ref"]) or not 6 <= len(w) <= 24:
        continue
    cards += 1
    if not re.search(marks, t): lost.append(v["ref"])
check(f"every verse of the game has one of those marks ({cards})", cards > 100 and not lost, lost[:5])
strange = [p.name for p in sorted((ROOT / "assets").rglob("*.json")) if p.name not in ("verses.json", "adhkar.json") and re.search(marks, p.read_text(encoding="utf-8"))]
check("no other text of the app has them: nothing but the Quran is written in the mushaf's letters", not strange, strange)

src = (ROOT / "src/template.html").read_text(encoding="utf-8")
check("the hadith (both places) and the adhkar go through the marked word's own way", src.count("saw(lz(esc(t)))") == 2 and "lz(esc(t)).replace(" in src and ": lz(esc(d.text));" in src and '.lz{font-feature-settings:"rlig" 0}' in src)
sys.exit(1 if failed else 0)
