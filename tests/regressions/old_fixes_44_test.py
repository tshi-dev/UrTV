#!/usr/bin/env python3
"""Old fixes that had no guard that fails when they are reverted (docs/review/OLD-ISSUES-44.md, the FIXED-NO-TEST rows). One check each,
small, source or run:
- the currency view: ▲/▼ from «صرف العملات» stayed in the view (tester step 28; MarketsActivity's fxBtn focus links);
- 4.3.5 F13: after «المباريات» the home's cards turned national-day green (the visibilitychange catch-up ran tickDates and applyNight on a
  page that is not the full screensaver);
- 4.4 F126: a dead side-cards renderer left its layout listener behind (the removal must be in onRenderProcessGone itself);
- 4.4 F143: an empty screenshot kept the old PNG and said «saved» (tv.shot runs with a stub TV that captures nothing);
- 4.3.7 F1: a node_modules symlink was tracked (no symlink in the index);
- 4.3.5 F10/F11: a hidden page kept ticking the clock and turning the matches (onSecond and turn must skip while hidden);
- `saver.sh updatechannel stable` set a channel that does not exist (stable is latest);
- the rescue app's TV banner was its square icon stretched (every app's banner is @drawable/banner, a 16:9 PNG);
- the owner-TV round read Arabic station names wrong in the C locale (round.sh sets LC_ALL before any sed).
Run: python3 tests/regressions/old_fixes_44_test.py"""
import io, os, re, subprocess, sys, tempfile, types
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def src(pattern):
    return next(ROOT.glob(pattern)).read_text(encoding="utf-8")


# tester step 28: the currency buttons
mk = src("android/launcher/src/main/java/**/MarketsActivity.java")
keys = mk[mk.index("private boolean wordKey("):]
keys = keys[:keys.index("\n    }\n")]
check("«العملات»: ▼ from the words goes to the page's first button (4.4: it is one of the three words, not a button)",
      "View to = tab == 0 ? null : firstFocusable(content);" in keys and "else if (to != null) to.requestFocus();" in keys)
edge = mk[mk.index("private boolean edge("):]
edge = edge[:edge.index("\n    }\n")]
check("«العملات»: ▲ from its top buttons goes back to its own word, never to another page's (R-1104)",
      "if (go == MarketRules.WORD) { scroll.scrollTo(0, 0); to = wordOf(tab); }" in edge and "if (up) return !found ? WORD : hidden ? ANDROID : STEP;" in src("android/launcher/src/main/java/**/MarketRules.java") and "if (edge(e.getKeyCode())) return true;" in mk)
check("the words: ▲ stays on them", "if (code == KeyEvent.KEYCODE_DPAD_UP) return true;" in keys)

# 4.3.5 F13: the catch-up on visibilitychange
page = (ROOT / "src/template.html").read_text(encoding="utf-8")
m = re.search(r"document\.addEventListener\('visibilitychange', \(\) => \{\s*if\(document\.hidden \|\| !PAGE_SKIPPED\) return;(.*?)\n  \}\);", page, re.S)
body = m.group(1) if m else ""
check("the page's catch-up handler is found", bool(m))
check("F13: the catch-up runs tickDates only on the full screensaver (PAGE_FULL)",
      "PAGE_FULL && typeof tickDates === 'function'" in body and not re.search(r"\(\s*typeof tickDates", body))
check("F13: the catch-up runs applyNight only on the full screensaver (PAGE_FULL)",
      "PAGE_FULL && typeof applyNight === 'function'" in body and not re.search(r"\(\s*typeof applyNight", body))

# 4.3.5 F10/F11: no work while hidden
check("F10: the clock's second tick only marks the page as skipped while hidden",
      "const onSecond = () => { if(document.hidden) PAGE_SKIPPED = true; else tickClock();" in page)
check("F11: the matches turn only marks the page as skipped while hidden",
      "const turn = () => { if(document.hidden) PAGE_SKIPPED = true; else renderMatches(true);" in page)
check("F11: the catch-up brings the prayer card back too", "typeof tickPrayer === 'function') tickPrayer();" in body)

# 4.4 F126: SideCards.onRenderProcessGone
sc = src("android/launcher/src/main/java/**/SideCards.java")
g = re.search(r"onRenderProcessGone\([^)]*\)\s*\{(.*?)\n            \}", sc, re.S)
check("F126: a dead renderer takes the side cards' layout listener with it",
      bool(g) and "removeOnGlobalLayoutListener(fitter)" in g.group(1), g.group(1)[:200] if g else "no onRenderProcessGone")

# 4.4 F143: tv.shot with a TV that captures nothing
for name in ["adb_shell", "adb_shell.adb_device", "adb_shell.auth", "adb_shell.auth.keygen", "adb_shell.auth.sign_pythonrsa"]:
    sys.modules.setdefault(name, types.ModuleType(name))   # tv.py's ADB client is not needed: the TV is a stub
sys.modules["adb_shell.adb_device"].AdbDeviceTcp = object
sys.modules["adb_shell.auth.keygen"].keygen = lambda path: None
sys.modules["adb_shell.auth.sign_pythonrsa"].PythonRSASigner = object
os.environ.setdefault("TV_HOST", "tv.invalid")   # never reached: the TV below is a stub
sys.path.insert(0, str(ROOT / "optimize"))
import tv  # noqa: E402


class EmptyTv:
    def shell(self, cmd):
        return "0" if cmd.startswith("wc -c") else ""

    def call(self, *a):
        raise AssertionError("pull on an empty capture")


with tempfile.TemporaryDirectory() as d:
    local = os.path.join(d, "shot.png")
    Path(local).write_bytes(b"\x89PNG\r\n\x1a\n" + b"old" * 10)   # yesterday's screenshot
    out, err, code = io.StringIO(), io.StringIO(), None
    try:
        with redirect_stdout(out), redirect_stderr(err):
            tv.shot(EmptyTv(), local)
    except SystemExit as e:
        code = e.code
    check("F143: an empty capture is not reported as «saved»", "saved" not in out.getvalue() and code not in (None, 0), out.getvalue())
    check("F143: the old screenshot is not left to pass for the new one", not os.path.exists(local))

# saver.sh updatechannel stable
check("`saver.sh updatechannel stable` means latest", '[ "$ch" != stable ] || ch=latest; set1 updatechannel "$ch"' in
      (ROOT / "optimize/saver.sh").read_text(encoding="utf-8"))

# the TV banners: never the icon, always 16:9
import struct  # noqa: E402
bad = []
for man in sorted(ROOT.glob("android/*/src/main/AndroidManifest.xml")):
    for b in re.findall(r'android:banner="([^"]+)"', man.read_text(encoding="utf-8")):
        if b != "@drawable/banner":
            bad.append(f"{man.parent.parent.parent.name}: {b}")
pngs = sorted(ROOT.glob("android/*/src/main/res/drawable-*/banner.png"))
for png in pngs:
    head = png.read_bytes()[:24]
    w, h = struct.unpack(">II", head[16:24])
    if w * 9 != h * 16 or ("xhdpi" in png.parent.name and not "xx" in png.parent.name and (w < 320 or h < 180)):
        bad.append(f"{png.relative_to(ROOT)}: {w}x{h}")
check("every app's TV banner is @drawable/banner, a 16:9 PNG (xhdpi at least 320x180), never the stretched icon",
      not bad and any("rescue" in str(p) for p in pngs), bad)

# the owner-TV round's locale
rnd = (ROOT / "tester/auto/round.sh").read_text(encoding="utf-8")
lc, sed = rnd.find("export LC_ALL=C.UTF-8"), re.search(r"\bsed\b", rnd)
check("tester/auto/round.sh sets LC_ALL=C.UTF-8 before its first sed (Arabic station names)", lc != -1 and sed and lc < sed.start())

# 4.3.7 F1: no symlink is tracked
ls = subprocess.run(["git", "ls-files", "-s"], cwd=ROOT, capture_output=True, text=True)
links = [ln.split("\t", 1)[-1] for ln in ls.stdout.splitlines() if ln.startswith("120000 ")]
check("4.3.7 F1: no symlink is tracked (node_modules once was)", ls.returncode == 0 and not links, links)
sys.exit(1 if failed else 0)
