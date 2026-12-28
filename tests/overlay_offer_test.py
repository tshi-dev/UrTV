#!/usr/bin/env python3
"""4.4: «فوق تطبيق آخر» moved to the add-on, so the home offers it once, on the first run of 4.4, to whoever used it (R-274). The rule (OverlayOfferRule:
the kick-off alert on and over other apps, the add-on cannot draw, not kids, no setup running, once per version) runs on a JVM (tests/OverlayOfferRun.java);
the wiring (a thread for the IPC and the disk, the gentle bar, the once-flag, the exclusions), the English words and the changelog line are pinned.

    python3 tests/overlay_offer_test.py
"""
import shutil, subprocess, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: Path(p).read_text(encoding="utf-8")

if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "OverlayOfferRule.java"), str(ROOT / "tests/OverlayOfferRun.java")], capture_output=True, text=True)
        check("OverlayOfferRule compiles on a plain JVM", r.returncode == 0, r.stderr[-400:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.OverlayOfferRun"], capture_output=True, text=True).stdout
            for l in out.splitlines():
                if l.startswith(("PASS ", "FAIL ")): check("rule: " + l.split(" ", 1)[1], l.startswith("PASS "))
            check("every rule case ran", "ALL PASS" in out, out[-300:])
else:
    print("SKIP the Java cases: no javac")

main = read(HOME / "MainActivity.java")
m = main.find("private void checkOverlayOffer()")
body = main[m:main.find("private void overlayAfterOffer()")]
check("the check runs on its own thread (not the clock's clockReads queue), never on the UI thread (settings, add-on and prefs are IPC and disk)",
      "new Thread(" in body and '"overlay-offer"' in body and "clockReads" not in body and "KickoffReceiver.settings(app)" in body and "Extras.canDrawKnown()" in body and "getSharedPreferences" in body.split("new Thread(")[1])
check("once per process: a real answer sets a static flag, so a TV that never gets the offer does not wake the saver and the add-on at every return",
      "private static volatile boolean overlayChecked" in main and "overlayChecked) return;" in body and body.count("overlayChecked = true") == 3 and "overlayChecking.compareAndSet(false, true)" in body)
check("a failed add-on call is not «cannot draw»: canDrawKnown gives null for it, and a null answer neither spends nor shows the offer",
      "static Boolean canDrawKnown()" in read(HOME / "Extras.java") and "if (known == null) return;" in body and "Boolean.TRUE.equals(canDrawKnown())" in read(HOME / "Extras.java"))
check("the condition is the rule's: the kick-off setting on AND the add-on cannot draw", "OverlayOfferRule.due(set[0], set[2], known, kids, setup, shown)" in body)
check("kids mode and a running setup keep it away, in the check and again in the bar",
      "Parental.state(app).kids" in body and "SetupHold.on()" in body
      and "askOverlay = (overlayDue || overlayOnScreen) && !askStock && !askUpdate && !askExtras && !kids && !quiet && !sa.urtv.home.setup.SetupHold.on()" in main)
check("once: marked seen when the bar was on screen 4 s or more and the person leaves, and «لاحقاً» or «شغّلها» mark it too (a versioned flag in the home's prefs); not on first appearance",
      "if (askOverlay && !overlayOnScreen) { overlayOnScreen = true; overlayShownAt = android.os.SystemClock.elapsedRealtime(); }" in main
      and "elapsedRealtime() - overlayShownAt >= 4000) { overlayDue = false; markOverlayOffered(); }" in main
      and "if (nudgeIsOverlay) { overlayAfterOffer(); return; }" in main
      and "putInt(OverlayOfferRule.KEY, OverlayOfferRule.VERSION)" in main
      and "static final int VERSION = 1" in read(HOME / "OverlayOfferRule.java"))
check("«شغّلها» opens the add-on's own offer for the overlay, behind the TV-settings lock", 'Extras.intent(this, overlayForKey ? "settingskey" : "overlay")' in main and "ParentalPolicy.PILL_TV_SETTINGS" in main.split("nudgeIsOverlay) { launchGuarded")[1][:80])
check("the bar says what is missing and the way (R2), and has English words",
      "التنبيه فوق تطبيق آخر صار في إضافات تلفزيونك" in main
      and "التنبيه فوق تطبيق آخر صار في إضافات تلفزيونك: شغّلها عشان يبقى يظهر لك\t" in read(ROOT / "i18n/en/home.tsv") and "\nشغّلها\t" in read(ROOT / "i18n/en/home.tsv"))
# R-564 (report 843: the remote's Settings key works on our home, not inside YouTube): outside our home only the add-on's service catches it (SettingsKey,
# Android 9+). The same bar tells it once (its own versioned flag) to whoever has the add-on missing or off; never with a stock home on, in kids mode or a setup
rule = read(HOME / "OverlayOfferRule.java")
check("R-564: the Settings-key offer has its own once-flag and the add-on's own SDK floor (SettingsKey.MIN_FILTER_SDK)",
      'KEY_KEY = "settings_key_offer_v"' in rule and "static final int KEY_VERSION = 1" in rule
      and "KEY_MIN_SDK = 28" in rule and "static final int MIN_FILTER_SDK = 28" in read(HOME / "SettingsKey.java"))
check("R-564: checked on the same thread, after the overlay offer (never both at once): the add-on asked off the UI thread (askNow), no answer is not «off»",
      "if (!overlay) {" in body and "Extras.askNow()" in body.split("new Thread(")[1] and "if (on == null) return;" in body
      and "OverlayOfferRule.keyDue(android.os.Build.VERSION.SDK_INT, on, stockHomeOn(app), kids, setup, keyShown)" in body and "overlayForKey = true;" in body
      and "keyShown >= OverlayOfferRule.KEY_VERSION) { overlayChecked = true; return; }" in body)
check("R-564: a stock home that is on answers the key itself: it reads the enabled HOME answerers through SettingsKey.stockHomeOn (unsure: not offered)",
      "return SettingsKey.stockHomeOn(pkgs, c.getPackageName());" in main and "catch (RuntimeException e) {\n            return true;" in main[main.find("private static boolean stockHomeOn(Context c)"):][:700])
check("R-564: seen (answered, «لاحقاً», or 4 s on screen) writes the Settings-key flag, not the overlay's",
      "if (forKey) e.putInt(OverlayOfferRule.KEY_KEY, OverlayOfferRule.KEY_VERSION).apply();" in main and "final boolean forKey = overlayForKey;" in main)
# 4.4: the same offer now names every button the add-on is needed for (YouTube, Netflix, Settings), not the Settings key alone
check("R-564: the bar's words, the offer screen's lead, and their English",
      'overlayForKey ? S.t("أزرار الريموت (يوتيوب، نتفليكس، الإعدادات) تحتاج إضافات تلفزيونك")' in main
      and '"settingskey".equals(what) ? S.t("أزرار الريموت (يوتيوب، نتفليكس، الإعدادات)")' in read(HOME / "ExtrasActivity.java")
      and "أزرار الريموت (يوتيوب، نتفليكس، الإعدادات) تحتاج إضافات تلفزيونك\t" in read(ROOT / "i18n/en/home.tsv"))
cl = read(ROOT / "CHANGELOG.md")
sec = cl[cl.index("## 4.4"):cl.index("## 4.3.5")]
check("the 4.4 changelog says whoever used «فوق تطبيق آخر» must turn «إضافات تلفزيونك» on again, and where, in Arabic then English",
      "خيار فوق تطبيق آخر صار في إضافات تلفزيونك" in sec and "لازم يشغّل إضافات تلفزيونك من جديد" in sec and "الإعدادات ← المباريات والأسواق ← تنبيه بداية المباراة ← فوق تطبيق آخر" in sec
      and "must turn on إضافات تلفزيونك again" in sec)

print("ALL PASS" if failed == 0 else f"{failed} FAILED")
raise SystemExit(1 if failed else 0)
