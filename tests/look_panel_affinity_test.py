#!/usr/bin/env python3
"""Review F101: the «المظهر على الرئيسية» panel must not share the saver's task (NEW_TASK with the default affinity brought it over the settings, not the home)."""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
m = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
blk = re.search(r'<activity\s[^>]*android:name="\.LookPanelActivity"[^>]*>', m, re.S)
ok = bool(blk) and 'android:taskAffinity="sa.urtv.screensaver.look"' in blk.group(0)
print(("PASS" if ok else "FAIL") + " look panel: its own task affinity")
lm = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
app = re.search(r"<application\b[^>]*>", lm, re.S).group(0)
ok2 = 'android:requestLegacyExternalStorage="true"' in app
print(("PASS" if ok2 else "FAIL") + " Android 10: the home asks for the legacy storage view, so «أضف من فلاشة أو التنزيلات» and «أذاني من ملف» list the files of Downloads (review F97; the API 29 emulator step of auto-round.yml showed «لا صور هنا» without it)")
su = re.search(r'<activity\s[^>]*android:name="\.setup\.SetupActivity"[^>]*>', lm, re.S)
ok3 = bool(su) and 'android:taskAffinity="sa.urtv.home.setup"' in su.group(0)
print(("PASS" if ok3 else "FAIL") + " «إعداد تلفزيوني»: its own task, so its icon opens it also after our home came over it (R-617, fake TVs of Android 8 to 10)")
# R-981: the panel's direction, its last row, its light, and the photo behind it and behind the smaller home
p = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/LookPanelActivity.java").read_text(encoding="utf-8")
h = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
aside = h.split("private void aside(boolean open) {")[1].split("/** the panel is 700")[0]
build = p.split("private void build() {")[1].split("private View presetCard(")[0]
more = [("its rows run in the language's own direction", "root.setLayoutDirection(Dir.layout());" in p and "t.setTextDirection(Dir.text());" in p),
        ("the last row of looks keeps the others' size (empty places, never one card over the whole width)", "for (int i = Prefs.PRESETS.length; i % 3 != 0; i++)" in build and "new View(this), lp" in build),
        ("light in a light home, asked at every build, under the settings' own veil", "CouchStyle.apply(GlassSource.light(this));" in build and "CouchStyle.VEIL_LITE : CouchStyle.SHEET" in build),
        ("round the smaller home its own photo, never the bare black window; the window's ground comes back when the home covers it",
         "GlassSource.behindBox(this, window)" in aside and "window.setBackground(asideGround[0]); asideGround = null;" in aside and aside.count("whole") >= 3)]
for name, good in more: print(("PASS" if good else "FAIL") + " look panel: " + name)
sys.exit(0 if ok and ok2 and ok3 and all(g for _, g in more) else 1)
