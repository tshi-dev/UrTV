#!/usr/bin/env python3
"""R-1368 (the owner, 29 Dec 2026: every text in our letters): no word of the four apps, the TV's page or a phone page is written in another font than ours, Thmanyah.
The code is read here; what a browser really draws is asked in tests/our_letters.test.mjs (the TV's page) and tests/phone_bars.test.mjs (every state of every phone page).
Run: python3 tests/our_letters_test.py"""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += 0 if ok else 1


def code(s):   # without its comments, line for line
    s = re.sub(r'"(?:\\.|[^"\\\n])*"', lambda m: m[0].replace("//", "::").replace("/*", "::"), s)
    return re.sub(r"//[^\n]*|/\*.*?\*/", lambda m: "\n" * m[0].count("\n"), s, flags=re.S)


# The last ways out that are right: our letters are asked for first, and only when they cannot be read does the TV's own font stand in (a word in a plain font is better than none).
LAST = {
    "OurFace.java": "neither the home nor the screensaver is on this TV (the rescue app is for that day too)",
    "InkText.java": "the key of a measured letter's place, for a paint that has no face: it chooses no font",
}
WIDGETS = r"TextView|WordsText|Button|EditText|CheckBox|CheckedTextView|RadioButton|Switch|TextClock|Chronometer|InkText|AutoCompleteTextView|ToggleButton"
# Views and paints whose face is given somewhere a reader of one method cannot see: who gives it.
GIVEN = {
    ("PlainClock.java", ""): "PlainClock.line gives it, whichever of the two it makes", ("SettingsActivity.java", "n"): "SettingsActivity.offscreen: a row that is never drawn", ("SettingsActivity.java", "in"): "SettingsActivity.dressView dresses every field of a box; the code's field draws nothing (alpha 0)",
    ("MarketBoard.java", "i]"): "ink.medium, seven lines on", ("AppArt.java", "n"): "a copy of a paint that has the face",
    ("ControlCenter.java", "p"): "a copy of the view's own paint", ("CouchHome.java", "p"): "a copy of the view's own paint", ("KhatmaActivity.java", "t"): "a copy of CardFace.ink, which has it",
    ("MainActivity.java", "p"): "a copy of the view's own paint",
}
java = {p: code(p.read_text(encoding="utf-8")) for p in sorted(ROOT.glob("android/*/src/main/java/**/*.java"))}
own, bare, paints, used = [], [], [], set()
for p, s in java.items():
    lines = s.split("\n")
    classes = set(re.findall(r"\bclass (\w+)", s))   # a screen's own Button or Switch is not Android's
    for i, l in enumerate(lines):
        if re.search(r"Typeface\.(DEFAULT|DEFAULT_BOLD|SANS_SERIF|SERIF|MONOSPACE)\b|Typeface\.(create|defaultFromStyle)\(", l) and "catch" not in l and p.name not in LAST:
            own.append(f"{p.name}:{i + 1}")
        for m in re.finditer(r"(?:([\w.]+(?:\[\w+\])?)\s*=\s*(?:typed\s*=\s*)?)?new\s+(?:[\w.]+\.)?(" + WIDGETS + r")\(", l):
            v, near = m[1], "\n".join(lines[i:i + 45])
            if m[2] in classes and m[2] != "InkText" or p.name == "RemoteButtons.java":
                continue
            if v and re.search(r"\b" + re.escape(v) + r"\.setTypeface\(", near):
                continue
            if re.search(r"\b(worded|words|dress)\(new\s", l):   # GameActivity.worded, SafePage.words, SuggestedAppsActivity.dress: they give it (checked below)
                continue
            if (p.name, (v or "").split("[")[-1]) in GIVEN:
                used.add((p.name, (v or "").split("[")[-1])); continue
            bare.append(f"{p.name}:{i + 1} {l.strip()[:80]}")
        for m in re.finditer(r"(\w+)\s*=\s*new\s+(?:android\.\w+\.)*(?:TextPaint|Paint)\(", l):
            v, near = m[1], "\n".join(lines[i:i + 30])
            if re.search(r"\b" + v + r"\.setTextSize\(", near) and not re.search(r"\b" + v + r"\.setTypeface\(", near):
                if (p.name, v) in GIVEN:
                    used.add((p.name, v)); continue
                paints.append(f"{p.name}:{i + 1} {l.strip()[:80]}")
check("the TV's own font is chosen nowhere except where ours could not be read", not own, own)
check("every view with words is given our face", not bare, bare)
check("every paint that writes is given our face", not paints, paints)
check("the list of faces given elsewhere has nothing old in it", not set(GIVEN) - used, set(GIVEN) - used)
J = lambda n: next(s for p, s in java.items() if p.name == n)
check("the helpers that give it do", all(re.search(r"\b" + f + r"\((?:TextView|T|InkText)\b[^{]*\{(?:(?!\n    \}).)*setTypeface\(", J(n), re.S) for n, f in (("GameActivity.java", "worded"), ("SafePage.java", "words"), ("SuggestedAppsActivity.java", "dress"))))
f = (ROOT / "android/launcher/src/main/java/sa/urtv/home/OurFace.java").read_text(encoding="utf-8")
check("the add-on and the rescue, which carry no font, read ours from the home or the screensaver",
      '{"sa.urtv.home", "sa.urtv.screensaver"}' in f and "createPackageContext(" in f and all("'OurFace.java'" in (ROOT / f"android/{a}/build.gradle").read_text(encoding="utf-8") for a in ("extras", "rescue"))
      and all('<package android:name="sa.urtv.%s" />' % x in (ROOT / "android/rescue/src/main/AndroidManifest.xml").read_text(encoding="utf-8") for x in ("home", "screensaver")))

# ---- the layouts of the Quran's screens: no font of their own, and each text is dressed by its screen (Ui)
for x in sorted(ROOT.glob("android/*/src/main/res/**/*.xml")):
    s = x.read_text(encoding="utf-8")
    if re.search(r"android:(fontFamily|typeface)=|name=\"android:(fontFamily|typeface)\"", s):
        check(f"{x.name}: a font of its own", False)
tilawah = "\n".join(s for p, s in java.items() if "/tilawah/" in str(p))
loose = [f"{x.name} {i}" for x in sorted((ROOT / "android/launcher/src/main/res/layout").glob("*.xml")) for i in re.findall(r'<(?:TextView|sa\.urtv\.home\.WordsText)\b[^>]*?android:id="@\+id/(\w+)"', x.read_text(encoding="utf-8"), re.S) if f"R.id.{i}" not in tilawah and i != "header"]
noid = [x.name for x in sorted((ROOT / "android/launcher/src/main/res/layout").glob("*.xml")) for t in re.findall(r"<(?:TextView|sa\.urtv\.home\.WordsText)\b[^>]*>", x.read_text(encoding="utf-8"), re.S) if "android:id=" not in t or 'id/header"' in t]
check("every text of a layout is known to its screen", not loose, loose)
rows = [n for n in noid if not re.search(r"R\.layout\.%s\b(?:(?!\n    \}).){0,700}?(?:setTypeface\(|Ui\.text\()" % n[:-4], tilawah, re.S)]
check("a layout that is one text (a heading, a choice of the sleep timer) is dressed where it is made", noid and not rows, rows)

# ---- the pages: ours first, wherever a font is named; the generic names only behind it
OURS = ("Thmanyah", "ThmanyahDisplay", "Th", "UthmanicHafs", "NotoMarks", "MarksOnly")
pages = [ROOT / "src/template.html", ROOT / "assets/quiz/play.html", ROOT / "assets/quiz/game.html", ROOT / "assets/quiz/howto.js", *sorted((ROOT / "src").glob("*.js")),
         *sorted((ROOT / "android/launcher/src/main/assets/phone").glob("*.html")), ROOT / "android/app/src/main/java/sa/urtv/screensaver/QuizServer.java"]
wrong = []
for p in pages:
    s = p.read_text(encoding="utf-8")
    for m in re.finditer(r"(?<![\w-])font(?:-family)?\s*:\s*([^;}{]+)", s):
        v = m[1].strip()
        if re.match(r"(inherit|var\(|\d{3}$)", v) or "font-family" not in m[0] and not re.search(r"\d(?:px|vw|vh|em|rem|%)|calc|clamp", v):
            continue
        fam = v if "family" in m[0].split(":")[0] else re.sub(r"^.*?(?:\d(?:px|vw|vh|em|rem|%)|\))(?:/[\d.]+)?\s+", "", v)
        first = fam.split(",")[0].strip().strip("'\"")
        if first not in OURS and not first.startswith("inherit"):
            wrong.append(f"{p.name}: {m[0][:90]}")
    for m in re.finditer(r"\.font\s*=\s*([^;]+);", s):   # words drawn on a canvas
        if not re.search(r"Thmanyah|\bTh\b|fontFamily", m[1]):
            wrong.append(f"{p.name}: canvas {m[0][:90]}")
check("the TV's page, its parts, the games' and the home's phone pages and the two small pages: our letters first everywhere", not wrong, wrong)
q = next(s for p, s in java.items() if p.name == "QuizServer.java")
check("a phone that is locked out still gets the letters of the page that says so, and nothing else", 'if (banned(ip) && !(rl[0].equals("GET") && rl[1].startsWith("/f/"))) {' in q)

sys.exit(1 if failed else 0)
