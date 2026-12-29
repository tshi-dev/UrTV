#!/usr/bin/env python3
"""4.4 beta 4 (the owner: «كنبة» as couch-tv's own design), step 1 beyond the faces (tests/couch_faces_test.py): the bar in «أيقونات» ends as
couch-tv's does, with «الإعدادات» (OK opens our settings) and «كل التطبيقات» (their «المزيد»), each with its name under the bar while focused,
the size and a soft lift as the focus (no ring); a new favourite goes before them. With the big clock and the cards in their row, the date sits
centred just above the digits (couch-tv's date over its clock), the zone and prayer lines with it; other layouts keep their lift.
    python3 tests/couch_copy_test.py"""
import sys
from pathlib import Path

H = Path(__file__).resolve().parents[1] / "android/launcher/src/main/java/sa/urtv/home"
main = (H / "MainActivity.java").read_text(encoding="utf-8")
failed = 0
def check(name, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + name)
    failed += not ok

add = main[main.index("    private void addAllAppsTile() {"):]
add = add[:add.index("\n    }\n") + 6]
check("«أيقونات» ends with the two tiles too (not only «زجاجي»), «الإعدادات» first", "boolean icons = FavBar.ICONS.equals(appsLook);" in add
      and "if (!glassWay() && !gear) return;" in add and "if (gear) addSettingsTile(corner, glassWay() ? 1f : FavBar.aspect(appsLook));" in add)
check("«كنبة» (the tester, build 654: the row ended at the last app): every way of the row ends with «الإعدادات», in the apps' own card shape; «كل التطبيقات» stays the glass's and the icons'",
      "boolean gear = icons || appsCouch;" in add and "if (simpleApps > 0 || !glassWay() && !icons) { relayDock(); return; }" in add   # 4.4 «الوضع البسيط»: the row ends with «الإعدادات» there too
      
      and "boolean couchNow = couch != null;" in main and 'boolean want = "couch".equals(cfg.homeLayout), wantTv =' in main and "} else if ((gearNew || calmNew) && wayNow.equals(appsLook)) {\n            buildApps();" in main
      and "boolean couch() { return couch; }" in (H / "HomeCard.java").read_text(encoding="utf-8"))
st = main[main.index("    private void addSettingsTile(int corner, float ratio) {"):main.index("    private int sh() {")]
check("«الإعدادات»: a flat frosted square with the gear, no ring; OK opens our settings; the focus is the size and a soft lift",
      "R.drawable.ic_settings" in st and "openSettingsScreen()" in st and "setStroke" not in st and "scaleTo(v, has ? FavBar.ZOOM_SCALE : 1f);" in st)
check("their fill is clear, so the shadow of the focus is drawn whole under them: an outline said to be solid leaves a paler square in the middle (seen with the TV's own drawing)",
      all("corner); o.setAlpha(0.99f); }" in x and "translationZ(has ? dp(2 * GlowLook.LIFT_DP) : 0)" in x for x in (add, st)))
check("both keep their place at the end: re-added after a reorder, a new favourite goes before them",
      "if (settingsBox != null) dockRow.addView(settingsBox);" in main and main.index("if (settingsBox != null) dockRow.addView(settingsBox);") < main.index("if (allAppsBox != null) dockRow.addView(allAppsBox);")
      and "if (settingsBox != null || allAppsBox != null) relayDock();" in main
      and "View endFirst = settingsBox != null && settingsBox.getParent() == dockRow ? settingsBox : allAppsBox;" in main)
check("their names show under the bar while focused, as an app's", "f == allAppsCard || f == settingsCard" in main and 'f == settingsCard ? S.t("الإعدادات") : null;' in main and "zoomName.setText(said);" in main)
lift = main[main.index("    private void applyLift() {"):]
lift = lift[:lift.index("\n    }\n") + 6]
check("the date centred just above the big clock's digits in «كنبة», with the cards in their row or «بدون» (the tester, build 654: with «بدون» it went up into the weather's column), the zone and prayer lines with it; otherwise no sideways move",
      "if (bigClockOn && homeCard != null && (homeCard.inRow() || homeCard.couch()) && date.getWidth() > 0) {" in lift and "ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, false, Dir.rtl())" in lift
      and "dx = (box[0] + box[2]) / 2f - date.getWidth() / 2f - x0;" in lift and "dy = box[1] - stack - bar(HomeGrid.GAP) - y0;" in lift and "float dy = bigClockOn ?" in lift
      and "v.setTranslationX(dx);" in lift)
sys.exit(1 if failed else 0)
