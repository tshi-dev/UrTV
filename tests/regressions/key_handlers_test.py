#!/usr/bin/env python3
"""Regression gate R-KEYS (4.3.4: «تعديل المفضلة» and «تعديل التطبيقات» swallowed a remote's app, colour and maker keys; a Sony remote
only had its numbers, Home, volume and Settings). Over the home, the screensaver app and the rescue app:

1. every key method of ours (`boolean x(KeyEvent e)`, onKeyDown/onKeyUp/onKey/dispatchKeyEvent) has a way to say «not mine»: a
   `return false`, a `return super.…`, or a returned condition — a handler that can only answer true takes every key;
2. a key handler whose last word is `return true` (every key that reached its end is taken) is named in KEEPS_ALL below with its reason;
   a new one fails until a reviewer adds it (docs/dev/RELEASE.md);
3. the two edit modes still ask FavEdit.owns first (the JVM rule itself is tests/edit_keys_test.py).
Run: python3 tests/regressions/key_handlers_test.py"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import javagraph as g  # noqa: E402

ROOT = g.ROOT
SRCS = g.SRC
HANDLERS = ("onKeyDown", "onKeyUp", "onKeyLongPress", "onKey", "dispatchKeyEvent")
# app:Class.method -> why it may take every key that reaches its end
KEEPS_ALL = {
    "saver:GameActivity.dispatchKeyEvent": "a full-screen game: Back and Home are handled before the end; the game owns the rest",
    "saver:QuizGamesActivity.dispatchKeyEvent": "«الألعاب»: only the arrows and OK reach its end; every other key, Back included, went on before",
    "saver:MainActivity.dispatchKeyEvent": "the screensaver's preview: any key ends the preview (as the dream does), Back included",
    "launcher:BlackScreenActivity.dispatchKeyEvent": "4.4 «الشاشة السوداء» (the screen off while the Quran plays): any key but volume and mute closes it (BlackScreen.closesOn hands those on first); a key must never reach the player behind",
    "launcher:TrialActivity.dispatchKeyEvent": "4.4 the remote's trial: only the arrows and OK, and only while its squares have the focus (every other key, and down under the last row, went on before)",
    "launcher:CardsActivity.dispatchKeyEvent": "4.4 «البطاقات»: only the four arrows reach its end (they walk the page by hand); every other key, Back included, went on before",
    "launcher:SafePage.dispatchKeyEvent": "4.4 the page after a failed home: only the four arrows reach its end (SafePlan.go walks the page); every other key, Back included, went on before",
    "launcher:MarketRoom.dispatchKeyEvent": "4.4 «أسهمي» (R-1100): only the four arrows reach its end (they walk the room's places by hand); every other key, Back included, went on before, and OK and Back are taken only while a stock is carried",
    "launcher:DockActivity.dispatchKeyEvent": "«ترتيب المفضلة» while an app is moved: its own keys end in return true, any other key went on before (FavEdit.owns, QA-5 fixed in 4.3.4)",
    "saver:PlayPickActivity.dispatchKeyEvent": "4.4 «وش نلعب؟»: only the four arrows reach its end (they walk the boxes by hand); every other key, Back included, went on before",
    "launcher:EidGiftsActivity.onKeyDown": "4.4 «ظرف العيدية»: only the one arrow back to the envelope they came from reaches its end; every other key went on before",
    "launcher:ShowActivity.onKeyDown": "4.4 «اعرض صورك على التلفزيون»: only OK, the arrows and the media keys that turn the photos reach its end; every other key, Back included, went on before",
    "launcher:TurnActivity.dispatchKeyEvent": "4.4 «دور مين؟»: only up and down on its first page reach its end (they choose whose turn it is); every other key, Back included, went on before",
}
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

PASSES = re.compile(r"return\s+false|return\s+super\.|return\s+!?[a-z]\w*\s*;|return\s+!?[\w.]+\(|return\s+[^;]*(&&|\|\||\?|!=|==|<|>)")
no_pass, takes_all, seen = [], [], 0
for app, src in SRCS.items():
    for p in sorted(src.rglob("*.java")):
        s = g.blank(p.read_text(encoding="utf-8"))
        cls = (g._CLASS.search(s) or [None, p.stem])[1]
        heads = [(m.group(1), m.end() - 1) for m in re.finditer(r"\bboolean\s+(\w+)\s*\(\s*(?:final\s+)?KeyEvent\s+\w+\s*\)\s*\{", s)]
        heads += [(m.group(1), m.end() - 1) for m in re.finditer(r"\bboolean\s+(" + "|".join(HANDLERS) + r")\s*\([^)]*\)\s*\{", s)]
        for b0, name in {b: n for n, b in heads}.items():
            body = s[b0:g.match_paren(s, b0)]
            seen += 1
            key = f"{app}:{cls}.{name}"
            if not PASSES.search(body):
                no_pass.append(key)
            stmts = [x.strip() for x in re.split(r"[;{}]", body) if x.strip()]
            if stmts and re.fullmatch(r"return\s+true", stmts[-1]) and name in HANDLERS:
                takes_all.append(key)
check(f"the key handlers were found ({seen})", seen >= 20, seen)
check("every key method can answer «not mine» (false, super, or a condition)", not no_pass, no_pass)
new = sorted(set(takes_all) - set(KEEPS_ALL))
check("a handler that takes every key reaching its end is named in KEEPS_ALL with a reason", not new, new)
dock = g.blank((ROOT / "android/launcher/src/main/java/sa/urtv/home/DockActivity.java").read_text(encoding="utf-8"))
check("QA-5: DockActivity's move hands on what FavEdit.owns does not claim, before it takes the rest",
      "if (!FavEdit.owns(k)) return super.dispatchKeyEvent(e);" in dock)
gone = sorted(set(KEEPS_ALL) - set(takes_all))
if gone:
    print("NOTE no longer takes every key (remove from KEEPS_ALL): " + ", ".join(gone))
main = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
for fn in ("editKey", "appsEditKey"):
    body = main.split(f"private boolean {fn}(KeyEvent e) {{")[1].split("\n    }\n")[0] if f"private boolean {fn}(KeyEvent e) {{" in main else ""
    check(f"{fn} lets a key it does not use go on (FavEdit.owns)", "FavEdit.owns(k)) return false;" in body)
sys.exit(1 if failed else 0)
