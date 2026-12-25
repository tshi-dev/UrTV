#!/usr/bin/env python3
"""«مركز التحكم» (the control center): the text and the rules on a plain JVM (tests/ControlTextRun.java: the speed test's answer, the network and the sound output tiles with the real product names, and the
tiles' layout arithmetic on 1080p, 720p and 540p screens at several densities), the speed test against a server of its own on this machine
(tests/SpeedTestRun.java: one host constant, a bounded read, cancel at once), and what can only be read from the source: the pill and the panel are
behind the family lock's «@center», every tile that opens something keeps its own lock, no network is touched before the person presses the speed
test, the panel closes with the home (and stops the test), and the manifest asks only for the normal permission.
Run: python3 tests/control_center_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

def src(n): return (HOME / n).read_text(encoding="utf-8")
main, center, text, speed, policy = src("MainActivity.java"), src("ControlCenter.java"), src("ControlText.java"), src("SpeedTest.java"), src("ParentalPolicy.java")
keys = src("RemoteKeys.java")
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")

# ---- the wiring
check("the pill opens the panel only through the family lock, with the @center path", "guarded(ParentalPolicy.PILL_CENTER, null, ControlText.NAME, () -> control.open(v))" in main)
check("@center is a lock target: a pill, a path, a valid name, and it is on the lock screen's list",
      'CENTER = "@center"' in policy and "SLEEP, CENTER}" in policy and "PILL_CENTER" in policy and "case ParentalPolicy.CENTER" in src("ParentalActivity.java"))
check("the sleep timer, the Wi-Fi, the screensaver and the settings keep their own lock paths",
      all(p in main + center for p in ("ParentalPolicy.PILL_SLEEP", "ParentalPolicy.PILL_WIFI", "ParentalPolicy.PILL_SAVER", "ParentalPolicy.PILL_SAVER_SETTINGS", "ParentalPolicy.PILL_TV_SETTINGS")))
check("the panel starts nothing by itself: every launch goes through the host's launchGuarded/guarded paths (no startActivity in it)",
      "startActivity(" not in center and "host.launchGuarded(" in center)
check("the sound output opens an intent that resolves, falling back to the TV's settings",
      "resolveActivity(sound, 0) != null ? sound : new Intent(Settings.ACTION_SETTINGS)" in center)
check("the sleep timer's tile and «أطفئ الآن» end the same way (SleepTimer.turnOff: the service, else sound off and the screensaver)",
      "SleepTimer.turnOff(act)" in center and "static String turnOff(Context c)" in src("SleepTimer.java") and "String done = turnOff(c, end);" in src("SleepTimer.java")
      and "Extras.sleepNow()" in src("SleepTimer.java").split("static String turnOff")[-1])
check("«أطفئ الآن» without «إضافات تلفزيونك» (4.3.3): the tile says «يحتاج تفعيل، اضغط للتفعيل», OK opens its offer (install it, or turn it on) behind the sleep lock (ParentalPolicy.SLEEP_ACCESSIBILITY); no silent fallback to sound off and the screensaver, no notice and no delay; a long OK does the same",
      "Extras.enabled()" in center and "ParentalPolicy.SLEEP_ACCESSIBILITY" in center and 'S.t("يحتاج تفعيل، اضغط للتفعيل")' in center and center.count('Extras.intent(act, "sleep")') == 2
      and "SLEEP_OFF_NOTICE" not in center and "SLEEP_OFF_NOTICE" not in text and "offPending" not in center and "ui.postDelayed(" not in center.split("private void turnOffNow()")[1].split("// ------")[0] and "مو شغّالة" not in text)
check("our settings (the screensaver app's SettingsActivity) open through «قفل الإعدادات» (@urtv); the panel's way is «الإعدادات», only when that app is there, and no «تلفزيونك» tile (the owner, H6: two ways to the settings, not three)",
      'tile("settings", S.t("الإعدادات")' in center and 'S.t("الألعاب والمباريات والإعدادات")' not in center and "ParentalPolicy.OUR_SETTINGS, null" in main and 'SAVER_PKG + ".SettingsActivity"' in main
      and "case OUR_SETTINGS:" in policy and "t.add(OWN_SETTINGS)" in policy.split("case OUR_SETTINGS:")[1][:200]
      and center.index("if (host.saverInstalled())") < center.index('tile("settings", S.t("الإعدادات")') < center.index('"tv", S.t("إعدادات الجهاز")'))   # 4.4 beta 4: the TV's own settings tile is «إعدادات الجهاز» (the findability review)
check("the side panel: 560 px of 1920 wide inside the 5 % safe area, a clear full-screen popup it slides across in the one motion (Motion: 200 ms, couch-tv's curve; a fade with «الوضع الخفيف»), a press outside closes it, what does not fit scrolls",
      "PANEL_W = 560f / 1920f, SAFE = 0.05f" in center and "SLIDE_MS = (int) Motion.MS" in center and "new PopupWindow(root, W, H, true)" in center and "root.setOnClickListener(v -> dismiss());" in center
      and "panel.animate().translationX(0).setDuration(SLIDE_MS).setInterpolator(Motion.ease())" in center and "final boolean fade = wideNow || Ram.low(anchor.getContext());" in center and "Dir.start() | Gravity.TOP" in center
      and "new ScrollView(act)" in center and "ControlLayout" not in center and not (HOME / "ControlLayout.java").exists())
check("four round toggles on top (Bluetooth, mirroring, the sleep timer, «أطفئ الآن»), then rows with a short value each (network, sound, speed, the TV's settings, ours); ellipsized one-line values",
      'TOGGLES = {"bluetooth", "mirror", "sleep", "off"}' in center and 'ROWS = {"net", "sound", "speed", "games", "city", "adhan", "tv", "restart", "apps", "saver", "black"}' in center and "GradientDrawable.OVAL" in center
      and "t.setSingleLine(true);" in center and "TruncateAt.END" in center and "ControlText.networkDetail" not in center)
check("the focus: a solid fill in the look's colours with its ink, coming in over the one motion (Motion: 200 ms, couch-tv's curve)",
      "FOCUS_MS = (int) Motion.MS" in center and "anim.setInterpolator(Motion.ease());" in center and "ValueAnimator.ofArgb(shown, target)" in center and "anim.setDuration(FOCUS_MS)" in center and "int target = f ? FOCUSED : " in center and "ON_SUB" in center)
check("«تخصيص»: a tick per item, the arrows move a row (Left/Right by the reading direction), at most eight rows, «إعادة الضبط» (the defaults), «تم»; Back goes back to the panel's main view; kept on this TV",
      "MAX_ROWS = 10" in center and "tickedRows(now) >= MAX_ROWS" in center and "KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT" in center and "private void reset()" in center
      and 'getSharedPreferences("control"' in center and "if (code == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) showMain(); return true; }" in center
      and all(f'"{w}"' in center for w in ("تخصيص", "تم", "إعادة الضبط", "اختر ما يظهر ورتّبه بالأسهم")))
check("«شاشة التوقف» is unticked until asked for (its pill is on the home); a toggle or a row that does not exist on this TV is not in the list",
      'DEFAULT_OFF = {"saver", "apps"}' in center and "for (String k : TOGGLES) { Item it = find(k); if (it != null) out.add(it); }" in center)
check("the Wi-Fi status is next to the greeting (a small icon on its line, no focus, no press), not in the quick-button bar",
      "greetRow.addView(netIcon, sideLlp(dp(NET_ICON), dp(NET_ICON), dp(8), 0, 0, 0));" in main and "NET_ICON = 22" in main and "right.member(netIcon)" not in main
      and "right.addView(netIcon" not in main and "int ink = online ? palette().soft : NET_OFFLINE;" in main and "netIcon.setColorFilter(ink);" in main and "setFocusable" not in main.split("netIcon = new ImageView(this);")[1].split("left.addView(greetRow")[0])
check("the panel opens on the tile used last while the home is in front (the first tile of the reading order otherwise), and it is forgotten when the home comes back",
      "lastKey = item.key" in center and "item.key.equals(lastKey)" in center and "private void focusStart(" in center and "void forgetLast()" in center
      and "control.forgetLast()" in main.split("protected void onResume()")[1].split("\n    }\n")[0]
      and "control.forgetLast()" in main.split("protected void onNewIntent")[1].split("\n    }\n")[0])
check("«حرّر الذاكرة» is gone: no tile, no kill call, no permission (Android 14 gives a normal app nothing useful to do there)",
      "killBackgroundProcesses" not in center and "freeMemory" not in center and "ic_memory" not in center and "killable" not in text
      and "KILL_BACKGROUND_PROCESSES" not in manifest and not (ROOT / "android/launcher/src/main/res/drawable/ic_memory.xml").exists())
sb = center.split("static boolean soundBroken(long away, int quickBefore) {")[1].split("\n    }\n")[0]
check("4.3.3 TCL G07: a slower crash (its «keeps stopping» window) counts too: a second return within 10 s in a row marks the sound screen bad; a clock that moved back never does",
      "SOUND_SLOW_FAIL_MS = 10_000" in center and "if (away < 0) return false;" in sb and "away < SOUND_FAIL_MS || (away < SOUND_SLOW_FAIL_MS && quickBefore >= 1)" in sb
      and 'e.putInt("sound_quick", away >= 0 && away < SOUND_SLOW_FAIL_MS ? quick + 1 : 0);' in center)
check("the sound tile never fails silently: an error opening it (or an old class) opens the TV's settings instead, itself guarded",
      "catch (RuntimeException | LinkageError e) {   // A6" in center and "catch (RuntimeException | LinkageError ignored) { }" in center)
check("the sound tile reads the real devices with their product names", "d[i].getProductName()" in center and "ControlText.outputs(types, products)" in center)
check("the remote's Settings key opens our settings with a fallback to the TV's own", "OPEN_OUR_SETTINGS" in keys and "case RemoteKeys.OPEN_OUR_SETTINGS:" in main and "openOurSettings(true)" in main
      and "orTvSettings" in main and "ParentalPolicy.REMOTE_SETTINGS" in main.split("private void openOurSettings")[2].split("\n    }\n")[0])
check("kids mode: no pill and no panel (the row's own check, and the panel closes when it goes)", "private boolean centerWanted() { return !Parental.state(this).kids && !hiddenQuick.contains(\"center\"); }" in main
      and "control.dismiss();" in main.split("private void applyCenterPill")[1].split("wireFocus();")[0])
check("the pill follows the row's walk: it is in `pills` and in the row's children together, at the same place",
      "pills.add(at, centerPill);" in main and "pillRow.addView(centerPill, at + 1," in main)
check("the home closing or coming back closes the panel (its test stops with it)", main.count("control.dismiss()") >= 3 and "speed.cancel()" in center.split("setOnDismissListener")[1])
check("the panel is for the remote: no touch handling beyond the press outside it", "setOnTouchListener" not in center and "root.setOnClickListener(v -> dismiss());" in center and "panel.setClickable(true);" in center)
check("RTL: the panel sits at the start edge (right in Arabic, left in English), its own direction is set (Dir), and the toggles walk right to left with explicit focus (English mirrored)",
      "root.setLayoutDirection(Dir.layout());" in center and "int before = i == 0 ? c.getId() : toggleCells.get(i - 1).getId()" in center
      and "c.setNextFocusRightId(Dir.rtl() ? before : after);" in center and "c.setNextFocusLeftId(Dir.rtl() ? after : before);" in center and "plp.setMarginStart(margin);" in center)
check("focus goes back to the pill when it closes, and a tile has it when it opens", "anchor.requestFocus()" in center and "focusFirst.requestFocus()" in center)

check("TCL G07: a return within 3.5 s of the sound screen opening is read as its crash; the row then opens the TV's general settings for good (no crash loop)",
      "SOUND_FAIL_MS = 3500" in center and 'putLong("sound_t"' in center and 'putBoolean("sound_bad", true)' in center and 'if (prefs().getBoolean("sound_bad", false)) return new Intent(Settings.ACTION_SETTINGS);' in center
      and "soundReturned();" in center.split("void forgetLast()")[1][:80])
# ---- «انعكاس الشاشة»: the TV's own mirroring app, only when one is installed
mirror_block = text[text.index("static final String[] MIRROR_APPS = {"):text.index("};", text.index("static final String[] MIRROR_APPS = {"))]
mirror_apps = re.findall(r'"([A-Za-z0-9_.]+)"', mirror_block)
lists = "\n".join(p.read_text(encoding="utf-8") for p in (ROOT / "optimize/lists").rglob("*.txt"))
check("the mirroring apps: TCL's com.tcl.miracast first (keep.txt keeps it on, names-ar.txt names it), a short list",
      mirror_apps[:1] == ["com.tcl.miracast"] and 2 <= len(mirror_apps) <= 6 and len(set(mirror_apps)) == len(mirror_apps)
      and "com.tcl.miracast" in (ROOT / "optimize/lists/keep.txt").read_text(encoding="utf-8")
      and "com.tcl.miracast" in (ROOT / "optimize/lists/names-ar.txt").read_text(encoding="utf-8"), mirror_apps)
check("…every one of them is a package our lists name (none made up)", all(re.search(r"(?m)^" + re.escape(p) + r"\b", lists) for p in mirror_apps),
      [p for p in mirror_apps if not re.search(r"(?m)^" + re.escape(p) + r"\b", lists)])
check("…and every one is in the manifest's <queries>, so Android 11+ shows it to the home",
      all(f'<package android:name="{p}" />' in manifest.split("<queries>")[1].split("</queries>")[0] for p in mirror_apps))
check("the tile is there only when the TV can open one of them (an app missing, disabled or with no screen gives no tile)",
      "final Intent mirror = mirrorIntent();" in center and "if (mirror != null)" in center
      and "ControlText.mirrorApp(p -> launchIntent(pm, p) != null)" in center
      and "pm.getLeanbackLaunchIntentForPackage(pkg)" in center and "pm.getLaunchIntentForPackage(pkg)" in center)
check("its name «انعكاس الشاشة», its one line «من الجوال: شارك الشاشة واختر التلفزيون», its own icon",
      'MIRROR = S.n("انعكاس الشاشة")' in text and 'MIRROR_HINT = S.n("من الجوال: شارك الشاشة واختر التلفزيون")' in text
      and 'tile("mirror", ControlText.MIRROR, ControlText.MIRROR_HINT, R.drawable.ic_cast,' in center
      and (ROOT / "android/launcher/src/main/res/drawable/ic_cast.xml").exists())
check("OK opens it through the host, locked as that app's own tile is (ParentalPolicy.TILE: the app's package)",
      "host.launchGuarded(ParentalPolicy.TILE, mirror, ControlText.MIRROR)" in center and "case TILE:" in policy)
check("the tile comes after «مخرج الصوت» and before the screensaver's, so the panel's first tiles stay where they were",
      center.index('tile("sound"') < center.index('tile("mirror"') < center.index('tile("saver"'))
# ---- «البلوتوث»: the TV's remotes-and-accessories screen, only when one of its actions resolves
bt_block = text[text.index("static final String[] BLUETOOTH_ACTIONS = {"):text.index("};", text.index("static final String[] BLUETOOTH_ACTIONS = {"))]
check("the Bluetooth actions, in order: Android's BLUETOOTH_SETTINGS, then Android TV's accessories action",
      re.findall(r'"([A-Za-z0-9_.]+)"', bt_block) == ["android.settings.BLUETOOTH_SETTINGS", "com.google.android.intent.action.CONNECT_INPUT"], bt_block)
check("…each one in the manifest's <queries> (Android 11+ resolves only what it may see)",
      all(f'<action android:name="{a}" />' in manifest.split("<queries>")[1].split("</queries>")[0] for a in ("android.settings.BLUETOOTH_SETTINGS", "com.google.android.intent.action.CONNECT_INPUT")))
check("the tile is there only when one resolves, opens it behind the TV's settings' lock, and has its own icon",
      "final Intent bluetooth = bluetoothIntent();" in center and "if (bluetooth != null)" in center
      and "pm.resolveActivity(new Intent(a), 0) != null" in center
      and "host.launchFirstGuarded(ParentalPolicy.PILL_TV_SETTINGS, bluetoothTries(), ControlText.BLUETOOTH)" in center
      and 'BLUETOOTH = S.n("البلوتوث")' in text and 'BLUETOOTH_HINT = S.n("الريموت والملحقات")' in text
      and (ROOT / "android/launcher/src/main/res/drawable/ic_bluetooth.xml").exists())
# R-563 (report 837: the tile opened nothing): an answer that resolves but will not start (not exported, no CATEGORY_DEFAULT) threw inside launch() and was
# swallowed; OK now tries each Bluetooth action that resolves, then the TV's settings (the cases: bluetoothtries in tests/control_center_cases.tsv)
lfg = main[main.find("private void launchFirstGuarded("):][:400]
check("R-563: OK on «البلوتوث» tries each Bluetooth screen that resolves, then the TV's settings, the next one whenever a start throws",
      "ControlText.bluetoothTries(" in center and 'TV_SETTINGS = "android.settings.SETTINGS"' in text and "out.add(TV_SETTINGS);" in text
      and "void launchFirstGuarded(int path, java.util.List<Intent> tries, String name);" in center
      and "MainActivity.this.launchFirstGuarded(path, tries, name)" in main
      and "guarded(path, packageOf(tries.get(0)), name, () -> { for (Intent i : tries) if (launch(i)) return; });" in lfg
      and "} catch (RuntimeException e) {\n            return false;" in main[main.find("private boolean launch(Intent i) {"):][:400], lfg)
apps_block = text[text.index("static final String[] APPS_ACTIONS = {"):text.index("};", text.index("static final String[] APPS_ACTIONS = {"))]
check("PR #18 «إدارة التطبيقات»: the apps actions in order, each in the manifest's <queries>, the tile only when one resolves, behind the TV settings' lock, unticked by default and for anyone who saved the editor before it existed",
      re.findall(r'"([A-Za-z0-9_.]+)"', apps_block) == ["android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS", "android.settings.MANAGE_APPLICATIONS_SETTINGS", "android.settings.APPLICATION_SETTINGS"]
      and all(f'<action android:name="{a}" />' in manifest.split("<queries>")[1].split("</queries>")[0] for a in re.findall(r'"([A-Za-z0-9_.]+)"', apps_block))
      and "final Intent apps = appsIntent();" in center and "if (apps != null)" in center and "host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, apps, ControlText.APPS)" in center
      and 'DEFAULT_OFF = {"saver", "apps"}' in center and 'LATE_OFF = {"apps", "restart"}' in center and 'putString("known"' in center)
check("Wi-Fi and Bluetooth side by side, first (docs/UX-REVIEW.md): the network tile, then Bluetooth, then the rest",
      center.index('tile("net"') < center.index('tile("bluetooth"') < center.index('tile("sound"') < center.index('tile("speed"')
      < center.index('tile("sleep"') < center.index('tile("off"') < center.index('tile("mirror"') < center.index('tile("saver"'))
check("at most seventeen tiles: «إعادة التشغيل» (PR #65, only while the add-on is on), «الإعدادات» (4.4 beta 4), «إدارة التطبيقات» (PR #18, unticked until asked for), sleep, off, network, speed, sound, «الأذان والإقامة» (4.3.3), mirroring, Bluetooth, screensaver, the city, the games, the build line, the TV's settings, and (4.4 #62, only while something plays) the black screen",
      len(re.findall(r'tile\("[a-z]+"', center)) == 17, re.findall(r'tile\("[a-z]+"', center))
# ---- no traffic before OK
check("the only network code is the speed test's, and it is started by the tile's OK on a worker thread",
      "new SpeedTest()" in center and "HttpURLConnection" not in center and "new Thread(" in center.split("private void speedTest")[1]
      and "test.downloadMbps()" in center.split("new Thread(")[1])
check("nothing in the panel's opening reads the network: no SpeedTest, no thread before a press",
      "new SpeedTest()" not in center.split("void open(View anchor)")[1].split("// ----")[0] and "new Thread(" not in center.split("void open(View anchor)")[1].split("// ----")[0])
check("the speed test's host is named once, in SpeedTest, and the panel does not name a URL", speed.count("speed.cloudflare.com") == 1 and "cloudflare" not in center + main + text and "://" not in center.split("*/", 1)[0].split("//")[-1] + center.split("*/", 1)[1])
check("the speed test is bounded: a few MB, a measuring time, connect and read timeouts, no cache",
      "BYTES = 6_000_000" in speed and "MEASURE_NANOS" in speed and "setConnectTimeout" in speed and "setReadTimeout" in speed and "setUseCaches(false)" in speed)
check("nothing is uploaded: no output stream, no POST", "getOutputStream" not in speed and "setDoOutput" not in speed and "POST" not in speed)
check("the talkies credit headers are in the files that adapt it", all("rajupp/talkies" in s.split("*/")[0] for s in (speed, center)))
check("the manifest asks for no QUERY_ALL_PACKAGES and adds no accessibility capability",
      "QUERY_ALL_PACKAGES" not in manifest and manifest.count("android.accessibilityservice.AccessibilityService") == 0)   # 4.3.3: none in the home (the one service is the add-on «إضافات تلفزيونك»s); the Control Center adds none
check("every number goes through Digits.of (no String.valueOf of a number into a label), every format has Locale.ROOT",
      "String.valueOf" not in center and all("Locale.ROOT" in l for l in (text + speed).split("\n") if "String.format" in l))
check("no new receiver, service or alarm for it", not re.search(r"registerReceiver|startService|AlarmManager|JobScheduler", center))
check("the phone remote and the accessibility service are untouched by it (the service's name is only read for the line that says which one to turn on)", "PhoneApi" not in center and "sleep_service" not in center)

# ---- the logic
prev = (ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah/AdhanPreview.java").read_text(encoding="utf-8")
check("4.3.3 «الأذان والإقامة»: the next prayer and its iqama from the home's own times (the adhan bar's DayParts, no thread at the panel's opening); OK plays SECONDS of that prayer's muezzin (Fajr's own for Fajr; 4.4: its own choice and level) the voice picker's way",
      "final long[] times = host.adhanTimes();" in center and "ControlText.nextPrayer(times, System.currentTimeMillis())" in center and "AdhanPreview.play(act, sa.urtv.home.tilawah.AdhanPreview.prayerOf(next))" in center
      and "public static final int SECONDS = 15;" in prev and "MusicService.adhan(app, v, Adhan.name(v), SECONDS, prayer)" in prev and "p.playFor(app, prayer)" in prev and "\"adhan-preview\").start();" in prev   # 4.4 (QA-8): picked on a thread
      and "DayParts.now(MainActivity.this, lastCfg.placeFragment(), lastCfg.placeTicket())" in main)
check("PR #65 «إعادة التشغيل»: the TV's own power menu through the add-on (an app cannot restart Android), only while its service is on, asked off the UI thread; no menu: a line about the remote's power key; unticked for anyone who saved the editor before it",
      center.split('tile("restart"')[0].rstrip().endswith("if (Extras.enabled())") and 'LATE_OFF = {"apps", "restart"}' in center and 'DEFAULT_OFF = {"saver", "apps"}' in center
      and "new Thread(() -> {\n            if (Extras.powerMenu()) return;" in center and "Toast.LENGTH_LONG" in center.split("private void powerMenu()")[1].split("private int dp(")[0]
      and "call(ExtrasWords.POWER_MENU, null, null)" in src("Extras.java") and "performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)" in (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java").read_text(encoding="utf-8")
      and "case ExtrasWords.POWER_MENU:" in (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasCallProvider.java").read_text(encoding="utf-8") and "permission.REBOOT" not in manifest)
no_javac = not shutil.which("javac")
if no_javac:
    print("SKIP control center logic: no javac here")
# ---- 4.4 review F4: the black screen and the adhan row are not cut by the cap
check("the default rows (8 + adhan is among them, saver and apps off) and the black screen all fit: the cap is ten and «شاشة سوداء» is never counted or cut by it",
      "MAX_ROWS = 10" in center and 'shown >= MAX_ROWS && !it.key.equals("black")' in center and 'if (!fixed && !it.key.equals("black")) shown++;' in center
      and len([k for k in re.search(r'ROWS = \{([^}]*)\}', center).group(1).replace('"','').split(",") if k.strip() not in ("saver", "apps")]) <= 10)

# ---- 4.4 beta 4 (the tester, build 654: in «كنبة» the settings were not found from the home; «تلفزيونك» was not read as them)
check("«الإعدادات» is the panel's first row on every TV (after the build line only): never one of the person's rows, never unticked or cut by the cap, OK opens our settings screen itself",
      'tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); });' in center
      and '"settings"' not in re.search(r'ROWS = \{([^}]*)\}', center).group(1) and '"settings"' not in re.search(r'DEFAULT_OFF = \{([^}]*)\}', center).group(1)
      and 'boolean fixed = it.key.equals("update") || it.key.equals("settings");' in center
      and center.index('if (setRow != null) shownRows.add(0, setRow);') < center.index('if (updRow != null) shownRows.add(0, updRow);')
      and "void openSettings();" in center and "@Override public void openSettings() { openSettingsScreen(); }" in main
      and 'SAVER_PKG + ".SettingsActivity"' in main.split("private void openSettingsScreen()")[1].split("\n    }\n")[0]
      and "guarded(ParentalPolicy.OUR_SETTINGS" in main.split("private void openSettingsScreen()")[1].split("\n    }\n")[0])
check("from the home «مركز التحكم» is near: ▲ from the apps row, a card or the football widgets lands on it (upPill); Home and a fresh start put the focus on the first app, a place kept only once a key was pressed (emulator rounds 8-12)",
      "private View upPill() {" in main and "if (onTopRow(centerPill)) return centerPill;" in main and "int topId = card == null ? upPill().getId() : couch != null && CouchPlan.SIDES.equals(couch.place) ? targets.get(targets.size() - 1).getId() : card.getId();" in main
      and "if (to == null) to = upPill();" in main and "keyedSinceHome = false;" in main and "lastFocusedId = View.NO_ID;" in main
      and main.count("View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);") == 3   # the third: offScroll, the page itself never keeps the focus in «كنبة»
      and "if (e.getAction() == KeyEvent.ACTION_DOWN) keyedSinceHome = true;" in main)
# ---- 4.3.1: ours before the TV's, the city beside it; a saved old default order follows the new one
check("«إعدادات تلفزيونك» comes before the TV's «الإعدادات» by default, «المدينة» right after it; the old default order saved by the editor counts as never reordered",
      center.index('"speed", "games", "city", "adhan", "tv"') > 0 and 'OLD_DEFAULT = "net,sound,speed,tv,ours,saver"' in center and 'if (v.equals(OLD_DEFAULT)) v = "";' in center
      and center.index('tile("city"') < center.index('tile("games"') < center.index('tile("tv"') and 'tile("ours"' not in center and "host.openCity()" in center)
# ---- 4.3.1: «تلفزيونك» (the hub) and the build line
check("«تلفزيونك» opens the screensaver app's hub (the games one press away), «الألعاب» opens its window, an old screensaver without the hub gets its settings, and the build line comes first",
      'YourTvHubActivity"' in main and 'hub.putExtra("open", window)' in main and 'openOurSettings(false, "games")' in main and "host.openGames()" in center and "host.openUpdate()" in center
      and "shownRows.add(0, updRow)" in center and "VersionMismatchRule.which(BuildConfig.VERSION_CODE, saverBuild())" in main)
check("the hub opens a window on the extra", 'getStringExtra("open")' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/YourTvHubActivity.java").read_text(encoding="utf-8"))
if no_javac:
    sys.exit(1 if failed else 0)   # 4.3.3: the logic below used to be skipped always (this exit stood outside the if)
cases = [l.split("\t") for l in (ROOT / "tests/control_center_cases.tsv").read_text(encoding="utf-8").split("\n") if l and not l.startswith("#")]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(ROOT / "android/launcher/src/main/java/sa/urtv/home/Tr.java"), str(HOME / "ControlText.java"), str(HOME / "AdhanBarText.java"), str(HOME / "GreetingText.java"), str(HOME / "ClockText.java"), str(HOME / "PillText.java"), str(HOME / "DigitsText.java"),
                    str(HOME / "SpeedTest.java"), str(ROOT / "tests/ControlTextRun.java"), str(ROOT / "tests/SpeedTestRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.ControlTextRun", str(ROOT / "tests/control_center_cases.tsv")],
                         check=True, capture_output=True).stdout
    got = out.decode("utf-8").split("\n")
    for c, g in zip(cases, got):
        want = c[5]
        # the digits of the answers in the table are written hindi for reading; the class writes western ones
        g_hindi = g.translate(str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩"))
        check(f"control center {c[0]}: {c[6] if len(c) > 6 else ''}", g == want or (c[0] == "mbps" and g_hindi.replace(".", "٫") == want), f"{g!r}, wanted {want!r}")
    check("every case answered", len(got) > len(cases), (len(got), len(cases)))
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.SpeedTestRun"], capture_output=True, text=True)
    for l in r.stdout.splitlines():
        check("speed test: " + l.split(" ", 1)[1], l.startswith("ok "))
    check("speed test run ended well", r.returncode == 0, r.stderr[-300:])
cc = (ROOT / "android/launcher/src/main/java/sa/urtv/home/ControlCenter.java").read_text(encoding="utf-8")
check("Back inside «تخصيص» goes back to the panel's list, not out of it (the popup's own decor takes Back first, so dismiss() is overridden), «تخصيص» opens at the top with its own focus key, titles shrink before they are cut",
      "pw = new PopupWindow(root, W, H, true) {" in cc and "if (customising && !closeNow && body != null) { backFromCustom = true; showMain(); return; }" in cc
      and "void dismiss() { if (pw != null) { closeNow = true;" in cc and "custom.setOnClickListener(v -> { customKey = null; showCustom(); });" in cc and "c.item.key.equals(customKey)" in cc
      and "scroller.scrollTo(0, 0)" in cc and cc.count("setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP)") == 2 and "PANEL_W * 0.30f" in cc)
check("R-780: the line at a row's end is whole at every letter size: more lines, smaller letters after that, never dots while it can still shrink; the panel's own title shrinks beside «تخصيص» too",
      "if (act.getResources().getConfiguration().fontScale > 1.15f) { value.setSingleLine(false)" not in cc and "value.setMaxLines(3);\n            value.setAutoSizeTextTypeUniformWithConfiguration(VALUE_MIN_SP, VALUE_SP, 1, TypedValue.COMPLEX_UNIT_SP);" in cc and "VALUE_SP = 13, VALUE_MIN_SP = 9;" in cc
      and "title.setAutoSizeTextTypeUniformWithConfiguration(15, 22, 1, TypedValue.COMPLEX_UNIT_SP);" in cc and "fits(title);" in cc)
setv = cc.split("void setValue(String v) {")[1].split("\n        }\n")[0]
check("R-797: a new text in an open panel starts from the full letter size (after a long name that shrank them, a short one stayed small)",
      setv.index("AUTO_SIZE_TEXT_TYPE_NONE") < setv.index("setTextSize(VALUE_SP)") < setv.index("setText(v)") < setv.index("setAutoSizeTextTypeUniformWithConfiguration(VALUE_MIN_SP, VALUE_SP,"))
check("R-837: the value's box is measured for the new text in full letters, never the box of the text before it, up to all the room the title leaves; no text of the two rows has dots of its own",
      "if (valueView.getParent() != null) valueView.setLayoutParams(room(valueView, v));" in setv and "addView(value, room(value, item.value));" in cc
      and "full.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, VALUE_SP," in cc and "Math.min(t.getMaxWidth(), (int) Math.ceil(full.measureText(v)) + 2), -1)" in cc
      and "value.setMaxWidth(Math.max(left, " in cc and 'S.t("جاري القياس")' in cc and "…" not in text.split("static String outputLabel(")[1].split("private static boolean hasSpeaker")[0])
check("R-838, R-968: the panel has no border at all (what stood behind its edge, the tvOS look's weather card, showed in it as a line), and no line between its rows",
      "bg.setStroke(" not in cc and not re.search(r"\bLINE\b", cc) and cc.count(".setStroke(") == 3)
main_src = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
check("the tray's scroll does no avoidable work per step: the name row's fade starts only when it changes, the Wi-Fi mark is touched only when it changes",
      "if (nameShown != inBar || (!inBar && nameRow.getAlpha() > 0f && !nameHiding)) {" in main_src and "if (netShown == (online ? 1 : 0) && netInk == ink) return;" in main_src)

# ---- 4.3.1: ours before the TV's, the city beside it; a saved old default order follows the new one
check("«إعدادات تلفزيونك» comes before the TV's «الإعدادات» by default, «المدينة» right after it; the old default order saved by the editor counts as never reordered",
      center.index('"speed", "games", "city", "adhan", "tv"') > 0 and 'OLD_DEFAULT = "net,sound,speed,tv,ours,saver"' in center and 'if (v.equals(OLD_DEFAULT)) v = "";' in center
      and center.index('tile("city"') < center.index('tile("games"') < center.index('tile("tv"') and 'tile("ours"' not in center and "host.openCity()" in center)
sys.exit(1 if failed else 0)
