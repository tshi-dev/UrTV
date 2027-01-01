#!/usr/bin/env python3
"""4.5 switching looks (docs/ui/PROPOSAL.md, approved «with a protective way»): one write and one signal, the home applies a look whole behind a
still picture with one fade (a cut in «الوضع الخفيف»), a failed change goes back to the saved look with no blank frame, the cards' page never
shows as a black box, the focus stays on the same app, and «رجّع الشكل السابق» puts the look before back. Source rules, and LastGood on a JVM.
Run: python3 tests/look_switch_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def body(src, head):
    """the method that starts with head, to its closing brace at the same indent"""
    i = src.index(head)
    return src[i:src.index("\n    }\n", i)]


prefs = (APP / "Prefs.java").read_text(encoding="utf-8")
provider = (APP / "ConfigProvider.java").read_text(encoding="utf-8")
st = (APP / "SettingsActivity.java").read_text(encoding="utf-8")
recv = (APP / "SaverReceiver.java").read_text(encoding="utf-8")
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
look = (HOME / "HomeLook.java").read_text(encoding="utf-8")
card = (HOME / "HomeCard.java").read_text(encoding="utf-8")
snap = (HOME / "ConfigSnapshot.java").read_text(encoding="utf-8")
app_man = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
home_man = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")

# ---- one write, one signal
for head in ("    void setPreset(String key) {", "    void setCombo(String key) {", "    void setLookPart(String field, String value) {", "    void restorePreviousLook() {"):
    b = body(prefs, head)
    check(f"{head.strip()[:-2]}: written under LOOK_LOCK with the look before kept, then the home told once",
          "synchronized (LOOK_LOCK)" in b and ("rememberLook();" in b or "lookPut(prev);" in b) and b.rstrip().endswith("lookChanged();"), b[-200:])
q = provider[provider.index("public Cursor query("):]
check("ConfigProvider reads the look under the same lock: never half a look", "synchronized (Prefs.LOOK_LOCK) {" in q and q.index("synchronized (Prefs.LOOK_LOCK)") < q.index('"fragment", "home_panel"'))
lc = body(prefs, "    void lookChanged() {")
check("the signal goes to the home app only, under the signature permission sa.urtv.home.LOOK; an older home simply reads at its next minute",
      'setPackage("sa.urtv.home")' in lc and "LOOK_PERMISSION" in lc and 'LOOK_PERMISSION = "sa.urtv.home.LOOK"' in prefs)
check("sa.urtv.home.LOOK is a signature permission declared by both apps (as READ_GLASS), and both hold it (the home too: the signal is sent to it under that permission, ui-measure run 6 saw «Permission Denial» without it)",
      all(re.search(r'<permission\s+android:name="sa\.urtv\.home\.LOOK"\s+android:protectionLevel="signature"', m) for m in (app_man, home_man))
      and all('<uses-permission android:name="sa.urtv.home.LOOK" />' in m for m in (app_man, home_man)))
check("the home's receiver asks for that permission (exported on 13+ only that way) and is let go in onDestroy",
      "registerReceiver(lookChanged, lf, LOOK_PERMISSION, null, Context.RECEIVER_EXPORTED)" in main and "registerReceiver(lookChanged, lf, LOOK_PERMISSION, null);" in main
      and "unregisterReceiver(lookChanged)" in main)
check("on the signal the home reads fresh (ConfigSnapshot.expire, not the 3-second copy), off the UI thread, then shows it",
      re.search(r"private void lookChangedNow\(\) \{.*?ConfigSnapshot\.expire\(\);.*clockReads\.execute\(.*ConfigSnapshot\.read\(app\).*runOnUiThread\(.*showLook\(got\)", main, re.S) is not None
      and "static void expire() { LAST.expire(); }" in snap)
check("every look row of the settings writes through setLookPart (the layout, the background, the clock, the apps' way) and leaving the settings tells the home",
      all(f'prefs.setLookPart("{f}"' in st for f in ("layout", "bg", "clock", "apps")) and re.search(r"protected void onPause\(\) \{\s*super\.onPause\(\);\s*prefs\.lookChangedOnce\(\);", st)
      and "void lookChangedOnce() { if (LOOK_TOLD.due(sp.getAll())) lookChanged(); }" in prefs)

# ---- the home: whole, behind a still picture, one fade
sl = body(main, "    private void showLook(final ConfigSnapshot cfg) {")
check("not on the screen (the settings in front): applied at once, so the return's first frame is the new look; on it: behind HomeLook's cover",
      "if (!shown || homeLook == null) { unseenLook(apply, cfg, before); return; }" in sl and body(main, "    private void unseenLook(").split("{", 1)[1].strip().startswith("try { apply.run(); }") and "homeLook.change(apply," in sl
      and re.search(r"protected void onStart\(\) \{\s*super\.onStart\(\);\s*shown = true;", main) and re.search(r"protected void onStop\(\) \{\s*shown = false;\s*(?:if \(backLayer != null\) backLayer\.left\(\);\s*)?if \(homeLook != null\) homeLook\.finishNow\(\);", main))
check("the focus stays on the same app (by its package, not its place in the row)", "final String pkg = focusedPkg();" in sl and "focusPkgAfter = pkg; applyPendingFocus();" in sl)
check("a change that throws: the look shown before is applied again, still behind the cover (no blank frame)",
      "() -> { if (before != null) updateClock(before); }" in sl and "catch (RuntimeException e)" in look and "undo.run()" in look)
ch = body(look, "    void change(final Runnable apply, final Runnable undo, final Ready ready) {")
check("the cover is on the screen before the change is made, and goes only once the new state has drawn (at most WAIT_MS), after one more frame",
      ch.index("root.addView(cover") < ch.index("run(apply, undo);\n        final ImageView mine = cover;") and "t >= MIN_MS && safe(ready)" in ch and "t < WAIT_MS" in ch and "AfterFrame.run(root, HomeLook.this::reveal)" in ch)
check("one fade of 250 ms on Motion's curve; «الوضع الخفيف» (Ram.low) a cut; the picture half size, recycled after",
      "FADE_MS = 250" in look and "setInterpolator(Motion.ease())" in look and "if (Ram.low(activity)) { done(c); return; }" in look
      and "getWidth() / 2" in look and "shot.recycle()" in look)
check("a change while one is under way waits for it (the last one wins), and a screen left with a cover up ends it at once",
      "if (busy()) { queued = () -> change(apply, undo, ready); queuedPlain = () -> run(apply, undo); return; }" in look
      and "queued = queuedPlain = null;" in look.split("void finishNow()")[1] and "if (last != null) last.run();" in look.split("void finishNow()")[1])
check("the cover waits for the apps' row (the one asked last is shown) and the cards: their url read and in place, the page drawn (HomeCard.settled)",
      "() -> appsSettled() && (homeCard == null || homeCard.settled())" in sl and "appsShownGen = gen;" in main and "private boolean appsSettled() { return appsShownGen == appsGen; }" in main
      and "boolean settled() { return appliedGen == refreshGen && !loading && (web == null || web.getAlpha() >= 1f); }" in card)
au = body(card, "    private void applyUrl(String want) {")
check("a new cards' page is hidden until its first frame is on the screen (onPageCommitVisible), at most WAIT_MS: never a black box",
      "w.setAlpha(0f);" in au and "HomeLook.WAIT_MS" in au and "public void onPageCommitVisible(WebView v, String u) { if (v.getAlpha() < 1f) v.setAlpha(1f); }" in card)

# ---- «رجّع الشكل السابق»
check("«رجّع الشكل السابق»: the first row of «المظهر», only when there is a look before that is not this one; it puts that look back",
      re.search(r'if \(prefs\.uiUndo\(\) && prefs\.hasPreviousLook\(\)\) row\("رجّع الشكل السابق", prefs\.previousLookName\(\)', st)
      and st.index('row("رجّع الشكل السابق"') < st.index('row("أشكال جاهزة"') and "prefs.restorePreviousLook(); render();" in st)
rp = body(prefs, "    void restorePreviousLook() {")
check("…whole (its fields and which look, mix and own values it was), and the look it replaced becomes the look before (pressed again, it comes back)",
      "String now = lookWhole();" in rp and "lookPut(prev);" in rp and 'putString("lookPrev", now)' in rp
      and all(k in prefs for k in ('"preset", "presetCombo", "presetBefore", "presetApplied"',)))
check("…and from the computer: optimize/saver.sh lookback (SaverReceiver's lookback=restore)", 'if ("restore".equals(i.getStringExtra("lookback"))) p.restorePreviousLook();' in recv
      and "lookback)   set1 lookback restore" in (ROOT / "optimize/saver.sh").read_text(encoding="utf-8"))

# ---- «المظهر» over the live home (LookPanelActivity, in the screensaver app) and the home's side of it
panel = (APP / "LookPanelActivity.java").read_text(encoding="utf-8")
pv = body(panel, "    private void preview(String[] p) {")
check("the preview is never saved: it is a broadcast to the home with the candidate's parts, no Prefs write in it", "sendBroadcast(i, Prefs.LOOK_PERMISSION)" in pv
      and "prefs." not in pv and "lookOf" in panel and "String[] lookOf(String key)" in prefs and "sp.edit()" not in body(prefs, "    String[] lookOf(String key) {"))
check("a look or a part is shown only once the focus rests on it (REST_MS = 330, a passing focus shows nothing), and only OK keeps it",
      "REST_MS = 330" in panel and "ui.postDelayed(r, REST_MS)" in panel and "rest(prefs.pickKey(key).equals(key) ? () -> preview(prefs.lookOf(key)) : this::previewOff);" in panel
      and "prefs.chooseLook(prefs.pickKey(key), false)" in panel and "prefs.setLookPart(PARTS[part], value)" in panel)
dk = body(panel, "    public boolean dispatchKeyEvent(KeyEvent e) {")
check("Back always puts the saved look back (the preview ended first), closes the open choices, then the panel",
      dk.index("previewOff();") < dk.index("closeChoices()") and "finish();" in dk)
check("leaving the panel any way (Back, Home, another app) ends the preview and gives the home back its size (onStop)",
      re.search(r"protected void onStop\(\) \{ ui\.removeCallbacksAndMessages\(null\); previewOff\(\); panel\(false\);", panel) is not None)
check("the choices open in place with the focus on the current value; the panel is see-through, at the end side, guarded by sa.urtv.home.LOOK",
      "if (value.equals(saved)) focus = c;" in panel and "Gravity.LEFT : Gravity.RIGHT" in panel
      and re.search(r'android:name="\.LookPanelActivity"[^>]*android:permission="sa\.urtv\.home\.LOOK"[^>]*Theme\.Translucent', app_man, re.S))
check("the home: the preview laid over every read of the saved look and over the cards' choice, never written; a kept look (LOOK_CHANGED) ends it",
      "if (lookPreview != null && cfg != null) cfg = cfg.withLook(" in main and "homeCard.preview(p[0], p[5]);" in main
      and re.search(r"private void lookChangedNow\(\) \{\s*lookPreview = null;", main) and "void preview(String layout, String cards)" in card)
check("the home moves aside while the panel is open (one transform of its root, Motion's curve, a cut when light) and back when it closes, with the saved look",
      "root.animate().scaleX(s).scaleY(s).setDuration(Motion.MS).setInterpolator(Motion.ease())" in main and "if (Ram.low(this)) { root.setScaleX(s); root.setScaleY(s); whole.run(); return; }" in main
      and 'aside(i.getBooleanExtra("open", false)); if (!i.getBooleanExtra("open", false)) previewEnd();' in main)
check("its receiver asks for the same permission", "registerReceiver(lookPanel, pf2, LOOK_PERMISSION, null, Context.RECEIVER_EXPORTED)" in main and "unregisterReceiver(lookPanel)" in main)
check("the settings open it from the first row of «المظهر» («المظهر على الرئيسية»)", 'row("المظهر على الرئيسية"' in st and "LookPanelActivity.open(SettingsActivity.this)" in st)

# R-1936: a look tried in the panel is whole: the page is told of it, the home beside it goes on as in front, and OK is read at once whatever «uiSmooth» says
choice = (HOME / "HomeCardChoice.java").read_text(encoding="utf-8")
check("R-1936 the cards' page is told what the look itself is (its own order, the parts off), after the saved line was remembered",
      '.putExtra("islam", p.length > 7 ? p[7] : null).putExtra("off", p.length > 8 ? p[8] : null)' in panel and "homeCard.previewSays(p[7], p[8]);" in main
      and ".tried(lookPreview[7], lookPreview[8], lookPreview[5]);" in main and "static String tried(String frag, String islam, String off)" in choice
      and card.index('.putString("frag", frag)') < card.index("frag = HomeCardChoice.tried("))
check("R-1936 OK tells the home at once, also with «uiSmooth» off", panel.count("kept();") == 2 and "if (prefs.uiSmooth()) return;" in body(panel, "    private void kept() {"))
check("R-1936 beside the panel the scenes and the cards go on, and stop when the home is left", "private boolean beside() { return shown && asideGround != null; }" in main
      and "if (resumed || beside()) homeCard.refresh();" in main and "if (resumed || beside()) ownStart();" in main and "if (resumed || beside()) sceneHome.start();" in main
      and "if (sceneHome != null) sceneHome.stop();" in body(main, "    protected void onStop() {")
      and "if (homeCard != null) homeCard.left();" in body(main, "    protected void onStop() {") and "if (resumed || shown) homeCard.refresh();" in main)
check("R-1936 the glass is the photo's again when a scene leaves it, and the app's name finds its place when the panel closes",
      "else photoGlassAgain();" in main and "GlassSource.update(this, b, key); readGlassBackdrop();" in body(main, "    private void photoGlassAgain() {") and "if (!open) placeName();" in main)

# R-1942: beside the panel the home is drawn at 0.61 of its size; a place read from the window there is brought back to the whole home before the home's sums use it
whole = body(main, "    private void whole(int[] at) {")
check("R-1942 the place is taken from the smaller home's own corner and made whole again, and nothing changes on the whole home",
      "if (k == 1f || k <= 0f) return;" in whole and "at[0] = Math.round((at[0] - r[0]) / k) + root.getLeft();" in whole and "at[1] = Math.round((at[1] - r[1]) / k) + root.getTop();" in whole)
check("R-1942 the app's name, the tray's top, the buttons' end, the greeting, the date and the words' shade are measured so",
      "whole(a); whole(h); whole(t);" in body(main, "    private void placeZoomName(View f) {") and all("whole(at);" in body(main, "    private " + m) for m in
      ("int dockTopInWindow() {", "int pillBarBottom() {", "int[] greetLinesBeside(int top, int bottom) {", "void shadeWords(long ms) {"))
      and main.count("date.getLocationInWindow(at);\n            whole(at);") == 2)

# R-1944: the header's clock comes back whichever way the big one left, before the tick may end early
tick = body(main, "    private void sceneTick(ConfigSnapshot cfg) {")
back = "if (!glass && clock.getVisibility() != View.VISIBLE) { clock.setVisibility(View.VISIBLE); liftDate(false); }"
check("R-1944 no big clock: the header's clock is shown, before the home without scenes ends the tick", back in tick
      and tick.index("if (sport != null) glass = false;") < tick.index("photoGlassTick(cfg, !on && glass);") < tick.index(back) < tick.index("if (!on && sceneHome == null && !scenesOn) return;"))

# ---- 4.4 beta 2 (the owner, «with a protective way»): each item its own switch, off by default and after an update (a key never stored before)
for key, getter in (("uiPanel", "uiPanel"), ("uiUndo", "uiUndo"), ("uiSmooth", "uiSmooth")):
    check(f"«{getter}»: a switch, off unless turned on (sp.getBoolean(\"{key}\", false))", f'boolean {getter}() {{ return sp.getBoolean("{key}", false); }}' in prefs)
check("each switch gates its item: the settings screen's style, the panel's row and the panel itself, the undo row (in the settings and the panel), the home's signal",
      'classic = !"couch".equals(prefs.settingsStyle());' in st and 'if (prefs.uiPanel()) row("المظهر على الرئيسية"' in st
      and "if (!new Prefs(from).uiPanel()) return;" in panel and "if (prefs.uiUndo() && prefs.hasPreviousLook()) first = row(" in panel
      and "if (ctx == null || (!uiSmooth() && !appearanceMoved())) return;" in lc)
check("…but a change of «الإضاءة» is told to the home at once with the switch off (rc8: appearanceMoved compares what was last told, never told = dark)",
      "private boolean appearanceMoved()" in prefs and 'sp.getString("appearanceTold", "dark")' in prefs and "if (now.equals(told)) return false;" in prefs and "return true;" in prefs.split("private boolean appearanceMoved()")[1].split("}")[0])
check("…and on the home, the new cards' page waits for its first frame only with «تبديل الشكل بدون وميض» on (the provider's ui_smooth; an older screensaver: off)",
      '"ui_smooth"' in provider and 'p.uiSmooth() ? "1" : "0"' in provider and "k != null && k.uiSmooth" in au and 'cur.getColumnIndex("ui_smooth")' in snap)
check("the four switches are rows of «المظهر» with a command each (saver.sh settingsstyle buttons|couch; lookpanelrow, lookundo, smoothlook on|off)",
      all(f'row("{n}"' in st for n in ("شكل شاشة الإعدادات", "لوحة المظهر على الرئيسية", "زر رجّع الشكل السابق", "تبديل الشكل بدون وميض"))
      and all(f"  {c})" in (ROOT / "optimize/saver.sh").read_text(encoding="utf-8") for c in ("settingsstyle", "lookpanelrow", "lookundo", "smoothlook")))

# ---- LastGood.expire on a JVM: the next read asks again; the answer is kept for peek
if shutil.which("javac"):
    run = """package sa.urtv.home;
public final class LastGoodExpireRun { public static void main(String[] a) {
  LastGood<String> g = new LastGood<>(); int[] n = {0};
  g.read(0, 3000, () -> "a" + (++n[0]));
  String s1 = g.read(100, 3000, () -> "a" + (++n[0])).value;
  g.expire(); String p = g.peek();
  String s2 = g.read(200, 3000, () -> "a" + (++n[0])).value;
  String s3 = g.read(300, 3000, () -> "a" + (++n[0])).value;
  System.out.print(s1 + "," + p + "," + s2 + "," + s3); } }"""
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "LastGoodExpireRun.java").write_text(run)
        subprocess.run(["javac", "-d", tmp, str(HOME / "LastGood.java"), str(Path(tmp) / "LastGoodExpireRun.java")], check=True, capture_output=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.LastGoodExpireRun"], check=True, capture_output=True, text=True).stdout
    check("LastGood.expire: the read after it asks again (a1 shared, then a2), then shares again; peek keeps the last answer meanwhile", out == "a1,a1,a2,a2", out)
else:
    print("SKIP LastGood on a JVM: no javac here")
sys.exit(1 if failed else 0)
