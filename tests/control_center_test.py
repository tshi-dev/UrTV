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
keys, shape = src("RemoteKeys.java"), src("ControlShape.java")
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
check("one page (4.4, the owner's yes of 26 Dec 2026): the whole screen over the home's own photo, everything in its place at once, no list that scrolls; it comes in with a short fade and a small rise in the one motion (Motion: 200 ms), with «الوضع الخفيف» the fade alone; a press beside the blocks closes it",
      "OPEN_MS = (int) Motion.MS" in center and "new PopupWindow(root, W, H, true)" in center and "root.setOnClickListener(v -> dismiss());" in center
      and "photo = host.photo();" in center and "root.addView(new Behind(act, photo, l)" in center and "@Override public Bitmap photo() { return shownPhoto(); }" in main
      and "in.animate().alpha(1f).translationY(0f).setDuration(OPEN_MS).setInterpolator(Motion.ease())" in center and "final boolean fade = Ram.low(anchor.getContext());" in center and "if (!fade) in.setTranslationY(px(RISE));" in center
      and "ScrollView" not in center and "setScrollY" not in center and center.count("Bitmap.create") == 1 and "Bitmap.createBitmap(ControlTint.larger(" in center and "ControlLayout" not in center and not (HOME / "ControlLayout.java").exists())
check("four large blocks (the games with their joystick, the matches, the screensaver, the settings) and one line of eight round ones under them, each with its line (ControlShape); what there is no place for is on the second page",
      'BIG = {"games", "matches", "saver", "settings"}' in shape and 'SMALL = {"net", "sound", "bluetooth", "sleep", "speed", "city", "tv", "off", "room", "adhan", "guests", "mirror", "restart", "apps", "asleep"}' in shape and "LARGE = 4, PLACES = 8, ROUNDS = 8;" in shape
      and "new GamesMark(" in center
      and 'S.t("المزيد"), () -> showMore(null)' in center and "TruncateAt.END" in center and "decodeResource" not in center and "ControlText.networkDetail" not in center)
check("the focus: a solid fill in the look's colours with its ink, coming in over the one motion (Motion: 200 ms, couch-tv's curve)",
      "FOCUS_MS = (int) Motion.MS" in center and "anim.setInterpolator(Motion.ease());" in center and "ValueAnimator.ofArgb(shown == 0 ? target & 0x00FFFFFF : shown, target == 0 ? shown & 0x00FFFFFF : target)" in center and "anim.setDuration(FOCUS_MS)" in center and "int target = f ? FOCUSED : " in center and "ON_SUB" in center)
check("a long press on a block: «انقل» (the arrows change its place with its neighbour's, OK or Back when done), «أخفِ» (never the settings), its own shortcut first; on the second page «حطّه في الصفحة الأولى», a hidden one comes back with OK, «رجّع الترتيب الأصلي»; Back ends what is open first; kept on this TV",
      "setOnLongClickListener(v -> { openMenu(this); return true; })" in center and "S.tv(AppOptions.MOVE)" in center and 'if (!key.equals("settings")) rows.add(new Object[] {R.drawable.ic_hide, S.tv(AppOptions.HIDE)' in center
      and "code == Dir.forwardKey() ? ControlShape.AFTER : ControlShape.BEFORE" in center and "private void reset()" in center and 'getSharedPreferences("control"' in center
      and "if (menu != null) { closeMenu(); return true; }" in center and "if (moving != null) { endMove(); return true; }" in center and 'if (more) { showMain("more"); return true; }' in center
      and "if (kind == AWAY) bringBack(item.key)" in center and all(f'"{w}"' in center for w in ("حطّه في الصفحة الأولى", "رجّعه", "رجّع الترتيب الأصلي", "ضغطة طويلة على أي مربع تغيّر مكانه أو تخفيه")))
check("an older version's arrangement is read, never written over: the page keeps its own order in «blocks», and «rows» and «layout» (the old order, wide or tall) are not touched",
      'ControlShape.order(prefs().getString("blocks", ""), prefs().getString("rows", ""))' in center and 'ControlShape.hidden(prefs().getString("blocks", ""), prefs().getString("off", ""))' in center
      and 'putString("blocks"' in center and 'putString("rows"' not in center and '"layout"' not in center and 'remove("' not in center.split("private void save(")[1].split("private void reset()")[0]
      and 'keys("s", "blocks rows off known layout")' in src("BackupRule.java"))
check("a block that does not exist on this TV has no place: the page is laid from the ones that are here",
      "ControlShape.bigs(order(), hidden(), here())" in center and "ControlShape.first(order(), hidden(), here())" in center and "for (Item it : items) out.add(it.key);" in center)
check("the Wi-Fi status is next to the greeting (a small icon on its line, no focus, no press), not in the quick-button bar",
      "greetRow.addView(netIcon, sideLlp(dp(NET_ICON), dp(NET_ICON), dp(8), 0, 0, 0));" in main and "NET_ICON = 22" in main and "right.member(netIcon)" not in main
      and "right.addView(netIcon" not in main and "int ink = online ? palette().soft : NET_OFFLINE;" in main and "netIcon.setColorFilter(ink);" in main and "setFocusable" not in main.split("netIcon = new ImageView(this);")[1].split("left.addView(greetRow")[0])
check("the page opens on the block used last while the home is in front (the matches otherwise, R-1072), and it is forgotten when the home comes back",
      "lastKey = item.key" in center and "String on = start != null ? start : lastKey;" in center and "private void focus(String on)" in center and "void forgetLast()" in center
      and "control.forgetLast()" in main.split("protected void onResume()")[1].split("\n    }\n")[0]
      and "control.forgetLast()" in main.split("protected void onNewIntent")[1].split("\n    }\n")[0])
check("«حرّر الذاكرة» is gone: no tile, no kill call, no permission (Android 14 gives a normal app nothing useful to do there)",
      "killBackgroundProcesses" not in center and "freeMemory" not in center and "ic_memory" not in center and "killable" not in text
      and "KILL_BACKGROUND_PROCESSES" not in manifest and not (ROOT / "android/launcher/src/main/res/drawable/ic_memory.xml").exists())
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
check("the page is for the remote: no touch handling beyond the press outside it", "setOnTouchListener" not in center and "root.setOnClickListener(v -> dismiss());" in center)
check("RTL: the page is laid from the start edge (right in Arabic, left in English), its own direction is set (Dir), and the arrows walk by the reading direction with explicit focus (English mirrored)",
      "root.setLayoutDirection(Dir.layout());" in center and "Dir.start() | Gravity.TOP" in center and "lp.setMarginStart(px(start));" in center
      and "c.setNextFocusRightId(Dir.rtl() ? before : after);" in center and "c.setNextFocusLeftId(Dir.rtl() ? after : before);" in center)
check("focus goes back to the pill when it closes, and a tile has it when it opens", "anchor.requestFocus()" in center and "focusFirst.requestFocus()" in center)

check("a sound screen that crashes (SoundRule, tests/sound_rule_test.py) makes the row open the TV's general settings: no crash loop, and only while the mark stands (#81)",
      'putLong("sound_t"' in center and 'e.putBoolean("sound_bad", true).putString("sound_bad_by", soundStamp());' in center
      and 'if (SoundRule.stands(prefs().getBoolean("sound_bad", false), prefs().getString("sound_bad_by", null), soundStamp())) return new Intent(Settings.ACTION_SETTINGS);' in center
      and "SoundRule.stamp(BuildConfig.VERSION_CODE, Build.FINGERPRINT)" in center and "soundReturned();" in center.split("void forgetLast()")[1][:80])
si = center.split("private Intent soundIntent() {")[1].split("\n    }\n")[0]
check("on a TCL that has it «الصوت» opens TCL's own side panel (#81), asked for in the manifest's <queries>; anywhere else the public page, as before",
      si.index("SoundRule.tclPanel(Build.MANUFACTURER, Build.VERSION.SDK_INT)") < si.index("resolveActivity(panel, 0) != null) return panel;") < si.index("SoundRule.stands(")
      and '<action android:name="com.android.tv.action.VIEW_SOUND_SETTINGS" />' in manifest.split("<queries>")[1].split("</queries>")[0])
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
      and 'BLUETOOTH = S.n("بلوتوث")' in text and 'BLUETOOTH_HINT = S.n("سماعة وريموت")' in text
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
check("PR #18 «إدارة التطبيقات»: the apps actions in order, each in the manifest's <queries>, the block only when one resolves, behind the TV settings' lock, the last of the second page before «البيت نايم»",
      re.findall(r'"([A-Za-z0-9_.]+)"', apps_block) == ["android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS", "android.settings.MANAGE_APPLICATIONS_SETTINGS", "android.settings.APPLICATION_SETTINGS"]
      and all(f'<action android:name="{a}" />' in manifest.split("<queries>")[1].split("</queries>")[0] for a in re.findall(r'"([A-Za-z0-9_.]+)"', apps_block))
      and "final Intent apps = appsIntent();" in center and "if (apps != null)" in center and "host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, apps, ControlText.APPS)" in center
      and '"mirror", "restart", "apps", "asleep"};' in shape and 'LATE_OFF = {"apps", "restart"}' in center and 'putString("known"' in center)
check("Wi-Fi and Bluetooth side by side, first (docs/UX-REVIEW.md): the network tile, then Bluetooth, then the rest",
      center.index('tile("net"') < center.index('tile("bluetooth"') < center.index('tile("sound"') < center.index('tile("speed"')
      < center.index('tile("sleep"') < center.index('tile("off"') < center.index('tile("mirror"') < center.index('tile("saver"'))
check("twenty-one things at most: «شكل الشاشة» (R-1562, only while the look is «رَحب»), «البيت نايم» (4.4), «المباريات» (4.4, the one page), «إعادة التشغيل» (PR #65, only while the add-on is on), «الإعدادات» (4.4 beta 4), «إدارة التطبيقات» (PR #18), sleep, off, network, speed, sound, «الأذان والإقامة» (4.3.3), mirroring, Bluetooth, screensaver, the city, the games, «وضع الضيوف» (4.5), the build line, the TV's settings, and (4.4 #62, only while something plays) the black screen",
      len(re.findall(r'tile\("[a-z]+"', center)) == 21, re.findall(r'tile\("[a-z]+"', center))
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
      and "public static final int SECONDS = 15;" in prev and "MusicService.adhan(app, v, Adhan.name(app, v), SECONDS, prayer)" in prev and "p.playFor(app, prayer)" in prev and "\"adhan-preview\").start();" in prev   # 4.4 (QA-8): picked on a thread
      and "DayParts.now(MainActivity.this, lastCfg.placeFragment(), lastCfg.placeTicket())" in main)
tile = center.split("final Item adhan = tile(")[1].split('Item test = tile("speed"')[0]
check("#82 the adhan's tile gets its own line back when the clip ends, however many times it was pressed (never «شغّال الآن» read back from the tile), and one end at a time",
      "final String line = adhanValue;" in tile and "adhan.setValue(line); };" in tile and "adhan.value" not in tile and tile.index("ui.removeCallbacks(over);") < tile.index("ui.postDelayed(over, "))
check("PR #65 «إعادة التشغيل»: the TV's own power menu through the add-on (an app cannot restart Android), only while its service is on, asked off the UI thread; no menu: a line about the remote's power key; on the second page",
      center.split('tile("restart"')[0].rstrip().endswith("if (Extras.enabled())") and 'LATE_OFF = {"apps", "restart"}' in center and '"mirror", "restart", "apps", "asleep"};' in shape
      and "new Thread(() -> {\n            if (Extras.powerMenu()) return;" in center and "Toast.LENGTH_LONG" in center.split("private void powerMenu()")[1]
      and "call(ExtrasWords.POWER_MENU, null, null)" in src("Extras.java") and "performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)" in (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java").read_text(encoding="utf-8")
      and "case ExtrasWords.POWER_MENU:" in (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasCallProvider.java").read_text(encoding="utf-8") and "permission.REBOOT" not in manifest)
no_javac = not shutil.which("javac")
if no_javac:
    print("SKIP control center logic: no javac here")
# ---- 4.4 review F4: the black screen and the adhan are not cut by any cap
check("what matters now is beside the title and never on a second page: the update's line, then «شاشة سوداء» while something plays, then the adhan in its last hour (unless the first page has it, or it was hidden); two at most, so the first two are never cut",
      'for (String k : new String[] {"update", "black", "adhan"})' in center and "now.size() == 2" in center
      and 'k.equals("adhan") && (!ControlShape.adhanNear(adhanAt, System.currentTimeMillis()) || first.contains(k) || hidden().contains(k))' in center
      and '"black"' not in shape.split("SMALL = ")[1].split(";")[0] and '"update"' not in shape)

# ---- 4.4 beta 4 (the tester, build 654: in «كنبة» the settings were not found from the home; «تلفزيونك» was not read as them)
check("«الإعدادات» is one of the four large blocks on every TV: it can be moved, never hidden, and OK opens our settings screen itself",
      'tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); })' in center
      and 'BIG = {"games", "matches", "saver", "settings"}' in shape and 'out.remove("settings");' in shape and 'if (!key.equals("settings")) rows.add(new Object[] {R.drawable.ic_hide' in center
      and "void openSettings();" in center and "@Override public void openSettings() { openSettingsScreen(); }" in main
      and 'SAVER_PKG + ".SettingsActivity"' in main.split("private void openSettingsScreen()")[1].split("\n    }\n")[0]
      and "guarded(ParentalPolicy.OUR_SETTINGS" in main.split("private void openSettingsScreen()")[1].split("\n    }\n")[0])
check("from the home «مركز التحكم» is near: ▲ from the apps row, a card or the football widgets lands on it (upPill); Home and a fresh start put the focus on the first app, a place kept only once a key was pressed (emulator rounds 8-12)",
      "private View upPill() {" in main and "if (onTopRow(centerPill)) return centerPill;" in main and "int topId = card == null ? upPill().getId() : couch != null && CouchPlan.SIDES.equals(couch.place) && !targets.isEmpty() ? targets.get(targets.size() - 1).getId() : card.getId();" in main
      and "if (to == null) to = upPill();" in main and "keyedSinceHome = false;" in main and "lastFocusedId = View.NO_ID;" in main
      and main.count("View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);") == 3   # the third: offScroll, the page itself never keeps the focus in «كنبة»
      and "if (e.getAction() == KeyEvent.ACTION_DOWN) keyedSinceHome = true;" in main)
# ---- 4.3.1: ours before the TV's, the city beside it; a saved old default order follows the new one
check("the city is beside the TV's own settings; the old default order saved by the editor counts as never reordered",
      '"speed", "city", "tv", "off"' in shape and 'OLD_DEFAULT = "net,sound,speed,tv,ours,saver"' in shape and "if (OLD_DEFAULT.equals(rows) || sorted(theirs)) return out;" in shape
      and 'tile("ours"' not in center and "host.openCity()" in center and "host.city()" in center)
# ---- 4.3.1: «تلفزيونك» (the hub) and the build line
check("«تلفزيونك» opens the screensaver app's hub (the games one press away), «الألعاب» opens its window, an old screensaver without the hub gets its settings, and the build line comes first",
      'YourTvHubActivity"' in main and 'hub.putExtra("open", window)' in main and 'openOurSettings(false, "games")' in main and "host.openGames()" in center and "host.openUpdate()" in center
      and 'new String[] {"update", "black", "adhan"}' in center and "VersionMismatchRule.which(BuildConfig.VERSION_CODE, saverBuild())" in main)
check("«المباريات» opens our own page behind the lock its button on the home has; its line names a game only from the list the home already has (KickoffStore: a local read, nothing asked), and only one of this evening",
      'launchGuarded(ParentalPolicy.WIDGET_MATCHES, new Intent(MainActivity.this, MatchesActivity.class), "المباريات")' in main and "host.openMatches()" in center
      and "KickoffStore.games(act)" in center and "ControlText.today(at, now" in center and 'S.t("الجدول والنتائج")' in center and "nextmatch" not in center and "getContentResolver" not in center)
check("the hub opens a window on the extra", 'getStringExtra("open")' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/YourTvHubActivity.java").read_text(encoding="utf-8"))
if no_javac:
    sys.exit(1 if failed else 0)   # 4.3.3: the logic below used to be skipped always (this exit stood outside the if)
cases = [l.split("\t") for l in (ROOT / "tests/control_center_cases.tsv").read_text(encoding="utf-8").split("\n") if l and not l.startswith("#")]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(ROOT / "android/launcher/src/main/java/sa/urtv/home/Tr.java"), str(HOME / "ControlText.java"), str(HOME / "AdhanBarText.java"), str(HOME / "GreetingText.java"), str(HOME / "ClockText.java"), str(HOME / "PillText.java"), str(HOME / "DigitsText.java"),
                    str(HOME / "SpeedTest.java"), str(HOME / "phone/UpdateRules.java"), str(ROOT / "tests/ControlTextRun.java"), str(ROOT / "tests/SpeedTestRun.java")], check=True, capture_output=True)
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
_sp = cc.split("private void speedTest(Item t) {")[1].split("\n    }\n")[0]
check("R-1365: a double press starts the speed test and does not stop it: what comes within 2 s of the start is dropped before anything else is asked; a later OK stops it",
      "SPEED_HOLD_MS = 2000;" in text and 0 < _sp.index("if (speedAt != 0 && now - speedAt < ControlText.SPEED_HOLD_MS) return;") < _sp.index("speed.cancel();"))
check("R-1365: its answer stands large in the disc until the page closes, in the icon's place, with the unit under the name; TalkBack still hears the whole of it",
      "t.answer(big, result);" in _sp and "numeral(big);" in cc and "fit(numeral, n, 56, 26, px(DISC - 14), px(DISC), 1);" in cc and cc.count(".big = ") + cc.count(" big = number;") == 1 and "S.t(\"ميجابت/ث\")" in cc)
check("R-1365: why it failed goes into the log and the report as fixed words, never an address or an exception's text",
      '"speed test: " + test.how()' in _sp and "putString(SPEED_HOW, test.how())" in _sp and "getMessage" not in _sp + speed and "speedFailed(test.reason())" in _sp)
check("Back inside a menu, a move or the second page goes back to the page, not out of it (the popup's own decor takes Back first, so dismiss() is overridden); every other close is a real one",
      "pw = new PopupWindow(root, W, H, true) {" in cc and "if (!closeNow && page != null && back()) return;" in cc and "void dismiss() { if (pw != null) { closeNow = true;" in cc)
check("R-780: a block's line is whole at every letter size: smaller letters, then a second line, never dots while it can still shrink; the title and the names shrink before they are cut too",
      "if (widest > w) continue;" in cc and "if (l.getLineCount() <= lines && tall <= h) return at;" in cc and "if (tall <= h) return at;" in cc and "int size = kind == HEAD ? 24 : round ? 26 : 30, least = kind == LARGE ? 20 : 17;" in cc and "fit(t, title, 68, 38," in cc and "fit(name, item.name, size, least, valueW, px(room), 1)" in cc)
say = cc.split("void say(String v) {")[1].split("\n        }\n")[0]
check("R-797: a new text in an open page starts from the full letter size (after a long name that shrank them, a short one stayed small)",
      "if (cell != null) cell.say(v);" in cc.split("void setValue(String v) {")[1].split("\n        }\n")[0] and "fit(value, s, size, least, valueW, valueH," in say and "float from = px(size) * fs," in cc and "for (float at = from; at >= to;" in cc and "setAutoSizeText" not in cc)
check("R-837: a value's letters are worked out for the new text in the block's own room, never in the box of the text before it",
      "valueW = px(w - start - end);" in cc and "valueH = px(room) - nameH - px(8);" in cc and "value.getWidth()" not in cc
      and 'S.t("جاري القياس")' in cc and "…" not in text.split("static String outputLabel(")[1].split("private static boolean hasSpeaker")[0])
check("R-838, R-968: no border and no line anywhere on the page (R-1078, R-1383: «رملي» has a solid focus of its own, as every look)",
      ".setStroke(" not in cc and "fill.ring(" not in cc and "l.ring" not in cc and "FOCUSED = GlassStyle.over(l.focus," in cc and not re.search(r"\bLINE\b", cc))
cm = (ROOT / "android/launcher/src/main/java/sa/urtv/home/ControlMatch.java").read_text(encoding="utf-8")
late = cc.split("sheet = s;\n")[1].split("});")[0]
check("R-1129: the glass that comes after the crests: their soft spots are worked out again on it, and one still being made takes the ground of then",
      'crestsOf = crestsAsked = "";' in late and "for (Cell c : cells) c.crested();" in late and "crestsUnder = under;" in cc and "final int[] under = crestsUnder;" in cc and "if (crest[0] == null || game == null || game.homeCrest == null) return;" in cc)
check("R-1120: the large crests: none asked for in the light mode, made off the main thread at the size they are drawn at, the small ones meanwhile, gone with the page",
      "host.crests(!Ram.low(act), v -> {" in cc and "ControlMatch.sharp(large[i], size)" in cc.split("worker.execute(() -> {")[2] and "ui.postDelayed(first, 400);" in cc
      and "crests[0] = crests[1] = null;" in cc and "createScaledBitmap(" in cm and "openConnection" not in cm)
main_src = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
check("the tray's scroll does no avoidable work per step: the name row's fade starts only when it changes, the Wi-Fi mark is touched only when it changes",
      "if (nameShown != inBar || (!inBar && nameRow.getAlpha() > 0f && !nameHiding)) {" in main_src and "if (netShown == (online ? 1 : 0) && netInk == ink) return;" in main_src)

sys.exit(1 if failed else 0)
