#!/usr/bin/env python3
"""4.4 (the owner, 22 Dec 2026): «الوضع الخفيف» never turns itself on. A TV that looks weak (little memory, few cores, a slow processor, an old graphics chip, its
own signs) gets one small message on the home's bar, «شغّله» / «مو الحين»: twice at most, never over the adhan or a video, never after an
answer; a TV that already had it keeps it. The rule runs (tests/LiteOfferRun.java), the wiring is read.
Run: python3 tests/lite_offer_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
sys.path.insert(0, str(ROOT / "tests"))
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")
def body(s, head): return s.split(head, 1)[1].split("\n    }\n", 1)[0]

ma, st, ram, cs = (text(HOME / f) for f in ("MainActivity.java", "LiteOfferStore.java", "Ram.java", "ConfigSnapshot.java"))
cp, pf = text(APP / "ConfigProvider.java"), text(APP / "Prefs.java")
nudge = body(ma, "private void updateHomeNudge(boolean takeFocus) {")
check("not the bar's quick first focus while it offers light mode", "&& notice == null && !askLite) nudge.post(" in nudge)
lf = ma.split("private final Runnable liteFocus = () -> {", 1)[1].split("\n    };\n", 1)[0]
check("R-1246 it can be pressed: the focus once, on «مو الحين» (a stray OK changes nothing), only when no key came for LiteOffer.STILL",
      "LiteOffer.STILL - (SystemClock.uptimeMillis() - CouchStage.keyAt)" in lf and "this.nudgeLater.requestFocus()" in lf and "nudgeCard" not in lf and "this.liteFocused" in lf and "hasWindowFocus()" in lf
      and "if (askLite && !liteFocused) handler.postDelayed(liteFocus, LiteOffer.STILL);" in nudge)
check("R-1246 a home with no button on the top row: ▲ from the cards and the apps is the message, ▼ from it the apps",
      "return nudgeCard;" in body(ma, "private View upPill() {") and "upPill() == nudgeCard || upPill() == pillRow) wireFocus();" in nudge
      and "pills.isEmpty()" not in body(ma, "private void wireNudge() {") and "first != nudgeCard ? first.getId()" in body(ma, "private void wireNudge() {"))
check("last of the bar's questions: only when nothing else asks, not in kids mode, not over the adhan or our recitation (quiet), a kick-off notice or the setup",
      "boolean askLite = liteAsk(show, kids, quiet);" in nudge and nudge.index("whatsNewAsk(show") < nudge.index("liteAsk(show") < nudge.index("dueNotice()")
      and "liteDue && !barBusy && !kids && !quiet && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHold.on()" in body(ma, "private boolean liteAsk("))
check("not over a video: nothing of any app may be playing", "return am == null || !am.isMusicActive();" in st)
check("each appearance is counted as it comes on the screen", "LiteOfferStore.shown(app)" in body(ma, "private boolean liteAsk(") and "p.getInt(SHOWN, 0) + 1" in st)
ask = body(ma, "private void checkLiteOffer() {")
check("decided off the UI thread, after the home's first frame, only with the screensaver on the TV (its row is the way back)",
      "AfterFrame.run(getWindow().getDecorView(), this::checkLiteOffer);" in ma and ask.index("clockReads.execute(") < ask.index("LiteOfferStore.due(app)") and "!isInstalled(SAVER_PKG)" in ask)
ans = body(ma, "private void liteAnswer(final boolean yes) {")
check("both answers go through one place and off the UI thread; Back on the bar is «مو الحين»; «شغّله» builds the home again in the light way",
      "if (nudgeIsLite) { liteAnswer(true); return; }" in ma and "if (nudgeIsLite) { liteAnswer(false); return; }" in body(ma, "private void snoozeNudge() {") and "LiteOfferStore.answer(app, yes)" in ans and "recreate()" in ans)
a = body(st, "static boolean answer(Context c, boolean yes) {")
check("the answer is kept before anything can fail, and written to the screensaver's own setting", a.index("answered(c);") < a.index('"phone_set"') and '"lite_asked"' in a and 'if (yes && ok) Ram.lite(c, "on");' in a)
check("the screensaver takes it, and says when its own question was answered; a choice in the row is an answer too",
      '"1".equals(extras.getString("lite_asked"))' in cp and '{"stocks", "markets", "lite", "cards_place", "countdown", "cdname", "cdmore"}' in cp and '"apps_align", "lite_asked", "cards_place", "look_id", "room"}' in cp and cs.count("LiteOfferStore.answered(c)") == 2)
check("who already has it keeps it: decided once from the install and update times, the same in both apps, in a file no backup carries",
      all(re.search(r'contains\("kept"\).*?' + how + r'.*?putBoolean\("kept", was\)', s, re.S) for s, how in ((ram, r"i\.lastUpdateTime > i\.firstInstallTime"), (pf, r"was = !FreshInstall\.is\(c\);"))) and 'getSharedPreferences("ram"' in body(pf, "private static boolean liteKept(Context c) {"))
check("a weak TV that waits for a yes still gives its memory back early (Ram.memory)", "Ram.trimNow(Ram.memory(this), level)" in ma)
hometsv = {l.split("\t")[0] for l in text(ROOT / "i18n/en/home.tsv").splitlines()}
check("its five lines have their English", all(w in hometsv for w in re.findall(r'S\.n\("([^"]+)"\)', st)), [w for w in re.findall(r'S\.n\("([^"]+)"\)', st) if w not in hometsv])

if not shutil.which("javac"):
    print("SKIP the rule: no javac"); sys.exit(1 if failed else 0)
src = text(ROOT / "tests/lowram_test.py")
ns = {}; exec(src[src.index("STUBS = {"):src.index("\n}\n", src.index("STUBS = {")) + 3], ns)
with tempfile.TemporaryDirectory() as tmp:
    tmp = Path(tmp)
    for rel, b in ns["STUBS"].items():
        (tmp / "s" / rel).parent.mkdir(parents=True, exist_ok=True); (tmp / "s" / rel).write_text(b)
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp / "o"), *map(str, (tmp / "s").rglob("*.java")), *[str(HOME / f) for f in ("LiteOffer.java", "Ram.java")], str(ROOT / "tests/LiteOfferRun.java")], capture_output=True, text=True)
    check("LiteOffer compiles with no Android", r.returncode == 0, r.stderr[-900:])
    if r.returncode == 0:
        r = subprocess.run(["java", "-cp", str(tmp / "o"), "sa.urtv.home.LiteOfferRun"], capture_output=True, text=True)
        print(r.stdout, end=""); failed += r.returncode != 0
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
