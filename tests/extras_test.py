"""4.3.3 «إضافات تلفزيونك» (UrTV Extras, android/extras): the optional add-on that holds the one accessibility service the home no longer has (Play Protect
blocked the home for them: «بيانات حساسة»). The Home watch on a JVM (tests/HomeWatchRun.java), then the wiring read from the source: the home has no
accessibility service, the two apps talk only through providers guarded by a signature permission, the offer opens only when a feature that needs the
add-on is asked for, the install checks our package and key, and CI builds and publishes urtv-extras.apk.

    python3 tests/extras_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
EXT = ROOT / "android/extras/src/main"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")

if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "HomeWatch.java"), str(HOME / "ExtrasWords.java"), str(ROOT / "tests/HomeWatchRun.java")], capture_output=True, text=True)
        check("HomeWatch compiles on a plain JVM (no Android in it)", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.HomeWatchRun"], capture_output=True, text=True).stdout
            for l in out.splitlines():
                if l.startswith(("ok ", "BAD ")): check("HomeWatch: " + l.split(" ", 1)[1], l.startswith("ok "))
            check("every HomeWatch case ran", "ALL PASS" in out, out[-300:])
else:
    print("SKIP the Java cases: no javac")

if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "phone/UpdateRules.java"), str(HOME / "ExtrasWords.java"), str(ROOT / "tests/ExtrasChannelRun.java")], capture_output=True, text=True)
        check("ExtrasWords.urlFor compiles on a plain JVM", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ExtrasChannelRun"], capture_output=True, text=True).stdout
            for l in out.splitlines():
                if l.startswith(("ok ", "BAD ")): check("add-on file by channel: " + l.split(" ", 1)[1], l.startswith("ok "))
            check("every add-on channel case ran", "ALL PASS" in out, out[-300:])
act_ = (HOME / "ExtrasActivity.java").read_text(encoding="utf-8")
inst_ = act_[act_.index("private void install() {"):]
check("the add-on's download takes the TV's channel (UpdateChannel.read, on the install thread, never the fixed apk-latest file) (report 837)",
      "MirrorInstall.download(ExtrasWords.urlFor(PartsChannel.of(getApplicationContext())), f)" in inst_ and "MirrorInstall.download(ExtrasWords.URL" not in act_
      and inst_.index("new Thread(() -> {") < inst_.index("PartsChannel.of("))

man, xman = text(ROOT / "android/launcher/src/main/AndroidManifest.xml"), text(EXT / "AndroidManifest.xml")
svc, prov = text(EXT / "java/sa/urtv/home/ExtrasA11yService.java"), text(EXT / "java/sa/urtv/home/ExtrasCallProvider.java")
on = svc[svc.index("if (Intent.ACTION_SCREEN_ON.equals(a)) {"):][:900]
check("R-628: after a long sleep the yes has run out: at the screen's on, and for a window that comes before it, the TV's own home is looked at again after the new answer, but not in a pause",
      "if (!mayTake() && !watch.paused(System.currentTimeMillis())) {" in on and on.index("starting = true;") < on.index("if (owed && lastPkg != null && stockPackages.contains(lastPkg)) early = true;") < on.index("askTrust(0);")
      and svc.index("if (trust.ranOut(android.os.SystemClock.elapsedRealtime())) starting = true;") < svc.index("early = HomeWatch.early("))
ask = svc[svc.index("private void askTrust("):svc.index("private void trustLater(")]
check("R-632: an older home (no such provider in the installed app, ours, turned on) is a yes as before; its yes ends at once when the home is replaced or a home that has the provider does not answer",
      "old = pi == null && olderHome();" in ask and "older || said && b.getBoolean(ExtrasWords.TAKE)" in ask and "if (!said) olderOver();" in ask and "{ olderOver(); trusted();" in ask
      and "p.applicationInfo.enabled" in ask and "own.equals(SignDigest.of(this, HOME_PKG))" in ask and "MATCH_DISABLED_COMPONENTS" in ask and "if (olderYes) { starting = true; olderOver(); trusted(); }" in svc)
check("R-610: the TV's own home that came before our home's first word is looked at again when the word comes, once, and only while it is still in front",
      "if (said) { if (early && !watch.leftAlone(System.currentTimeMillis()) && mayTake() && watchOn(this) && (wanted(this) || oursChosen())) bringOurs(21); starting = early = false; }" in svc and "early = HomeWatch.early(wasEarly, starting && !bring && !watch.leftAlone(now), homeScreen, same, cls);" in svc
      and "boolean wasEarly = early, wasMissed = missed, same = pkg.equals(lastPkg);\n            if (!keyboard) { lastPkg = pkg; early = missed = false; toldOurs = HomeWatch.toldOurs(" in svc and "starting = true;" in svc.split("void onServiceConnected()")[1][:1600])
words, ext, bridge, act = text(HOME / "ExtrasWords.java"), text(HOME / "Extras.java"), text(HOME / "ExtrasBridge.java"), text(HOME / "ExtrasActivity.java")
gradle = text(ROOT / "android/extras/build.gradle")

check("the home ships WITHOUT any accessibility service (no service, no xml, no BIND_ACCESSIBILITY_SERVICE)",
      "BIND_ACCESSIBILITY_SERVICE" not in man and "accessibilityservice" not in man and not (ROOT / "android/launcher/src/main/res/xml/type_service.xml").exists()
      and not (HOME / "TypeService.java").exists() and not (HOME / "SleepService.java").exists())
check("the add-on is its own app (sa.urtv.extras), same key as the others, in the Gradle build",
      "applicationId 'sa.urtv.extras'" in gradle and "keyAlias 'urtv'" in gradle and "':extras'" in text(ROOT / "android/settings.gradle"))
# 4.4 beta 3 (the owner: the wireless-debugging libraries in the add-on only): INTERNET is there for one thing, the TLS connection to THIS TV's own adbd and its service
# discovery on the local network (a socket needs it even to the TV itself). The guard is that nothing else of the add-on opens a connection.
_xsrc = {f.relative_to(ROOT).as_posix(): f.read_text(encoding="utf-8") for f in (ROOT / "android/extras/src/main/java").rglob("*.java")}
# (the pinned libraries, android/extras/pins.txt, are outside this scan of our own sources: pins.txt is their guard)
_net = [p for p, t in _xsrc.items() if re.search(r"HttpURLConnection|URLConnection|new URL\(|new Socket\(|new ServerSocket\(|new DatagramSocket\(|createSocket\(|SocketChannel|openConnection\(|NsdManager|\.connect\(|WebView|DownloadManager", t) and "/sa/urtv/home/pair/" not in p]
# the destination: every host given to the libraries' pair() and connect() is THIS TV's own (PairDiscovery's isOwn) or the loopback
_pc = _xsrc.get("android/extras/src/main/java/sa/urtv/home/pair/PairClient.java", "")
_pd = _xsrc.get("android/extras/src/main/java/sa/urtv/home/pair/PairDiscovery.java", "")
check("the paired route talks only to this TV: pair() and connect() get a host from PairDiscovery (its own addresses only) or the loopback",
      _pc.count("m.pair(where.host.getHostAddress()") == 1 and _pc.count("m.connect(where.host.getHostAddress()") == 1 and not re.search(r"m\.(pair|connect)\((?!where\.host\.getHostAddress\(\))", _pc)
      and "new PairDiscovery.Found(java.net.InetAddress.getLoopbackAddress(), port)" in _pc and "PairDiscovery.find(" in _pc
      and "boolean own = h != null && isOwn(h);" in _pd and "if (own) { got.set(new Found(h, info.getPort()));" in _pd and "NetworkInterface.getByInetAddress(a) != null" in _pd)
check("it has exactly one accessibility service, behind BIND_ACCESSIBILITY_SERVICE; INTERNET only for wireless debugging: no connection outside its pair package",
      xman.count("BIND_ACCESSIBILITY_SERVICE") == 1 and "<activity" not in xman and (("android.permission.INTERNET" not in xman) or (not _net and "/sa/urtv/home/pair/" in "".join(_xsrc))), _net)
perm = 'android:protectionLevel="signature"'
check("both apps declare sa.urtv.permission.EXTRAS as a signature permission, and each provider asks for it",
      perm in man and perm in xman and 'android:authorities="sa.urtv.extras.bridge"' in xman and 'android:authorities="sa.urtv.home.extras"' in man
      and re.search(r'android:name="sa\.urtv\.home\.ExtrasCallProvider"\s+android:authorities="sa\.urtv\.extras\.bridge"\s+android:exported="true"\s+android:permission="sa\.urtv\.permission\.EXTRAS"', xman)
      and re.search(r'android:name="\.ExtrasBridge"\s+android:authorities="sa\.urtv\.home\.extras"\s+android:exported="true"\s+android:permission="sa\.urtv\.permission\.EXTRAS"', man))
check("the names both sides use are one file, compiled into both", 'EXTRAS_AUTHORITY = "sa.urtv.extras.bridge", HOME_AUTHORITY = "sa.urtv.home.extras"' in words
      and "'ExtrasWords.java'" in gradle.split("def shared = ")[1].split("\n")[0] and "srcDirs += ['../launcher" not in gradle and 'SERVICE = "sa.urtv.extras/sa.urtv.home.ExtrasA11yService"' in words)
check("Android 11+ package visibility: each app names the other in <queries>", '<package android:name="sa.urtv.extras" />' in man and '<package android:name="sa.urtv.home" />' in xman)
check("the add-on's provider answers only its fixed calls (status, type, press, sleep, go_home, watch), no rows",
      all(f"case ExtrasWords.{m}:" in prov for m in ("STATUS", "TYPE", "PRESS", "SLEEP", "GO_HOME", "WATCH")) and "query(Uri u, String[] p, String s, String[] a, String o) { return null; }" in prov)
check("the home's bridge answers only the family lock's questions and the Settings key (never another key)",
      all(f"case ExtrasWords.{m}" in bridge for m in ("TYPE_CHECK", "SETTINGS_PIN", "KEY")) and "if (SettingsKey.isSettingsKey(e.getKeyCode()))" in bridge)
check("the home's calls fail soft: an add-on that is missing or does not answer is «off», never an error", "if (!ok(c)) return null;" in (XTRA_TRUST := (ROOT / "android/launcher/src/main/java/sa/urtv/home/ExtrasTrust.java").read_text(encoding="utf-8")) and "catch (RuntimeException | android.os.RemoteException e) {\n            return null;" in XTRA_TRUST and "ExtrasTrust.call(c, method, arg, extras)" in ext
      and "return r == null ? RemoteNav.OFF : r;" in ext and "return r == null ? ExtrasWords.OFF : r;" in ext)
check("the screens never ask the add-on themselves: the kept answer, asked again on a thread when older than 2 s (4.4, QA-6, R1)",
      "static final long FRESH_MS = 2000;" in ext and "android.os.SystemClock.elapsedRealtime() - askedAt < FRESH_MS" in ext
      and '"extras-status").start();' in ext and "refresh();\n        return known;" in ext)
# the offer: only when a feature that needs it was asked for
center, main, phone = text(HOME / "ControlCenter.java"), text(HOME / "MainActivity.java"), text(HOME / "PhoneApps.java")
check("the offer opens from the four places that need the add-on: «أطفئ الآن» (OK and a long OK), the line of «وقت المشاهدة» (4.5: it was the sleep timer's), the phone's keys and the phone's typing",
      center.count('Extras.intent(act, "sleep")') == 2 and 'Extras.intent(this, "sleep")' in text(HOME / "WatchTimeActivity.java") and 'Extras.offerOnce("keys")' in phone and 'Extras.offerOnce("type")' in phone)
check("the phone's keys and typing offer it at most once in two minutes", "now - lastOffer < 120_000" in ext)
# 4.4 «أزرار الريموت»: three more, each behind a press of the person: the settings' row «إضافات تلفزيونك», «علّم زر» with the add-on off, and the parental page's button
# 4.5 «وقت الأطفال كل يوم»: one more, the press under the page's own line that says it cannot turn the TV off without the add-on (KidsTimeActivity)
# the sixth is the once-only bar for whoever used «فوق تطبيق آخر» on 4.3.x (OverlayOfferRule; tests/overlay_offer_test.py pins its once-flag)
# R-1445: the bar's own button «رجّع تلفزيونك», pressed on a TV that takes Home back at its start (MainActivity.homeBack, the WATCH way only)
check("nothing else opens the offer (no start-up nag)", len(re.findall(r"Extras\.(?:offer\w*|intent)\(", "".join(text(p) for p in HOME.rglob("*.java") if p.name not in ("Extras.java",)))) == 11 and main.count('Extras.intent(this, "home")') == 1
      and 'this::homeBack' in main and 'SetupHook.WATCH && resumed) {' in main[:main.index('Extras.intent(this, "home")')][-420:] and text(HOME / "KidsTimeActivity.java").count('Extras.intent(this, "pin")') == 1)
check("the offer screen: the approved name and words, the Play Protect line, «ثبّت الإضافة» and «مو الحين»",
      all(w in act for w in ('S.t("إضافات تلفزيونك")', "يطلب بيانات حساسة", "تثبيت على أي حال", 'S.t("ثبّت الإضافة")', 'S.t("مو الحين")', "تسهيل الاستخدام")) and "تلفزيونك بلس" not in act)
check("the install is our release file only: our package and our key are checked before Android's installer",
      "SaverInstallRule.verify(ExtrasWords.PACKAGE," in act and "MirrorInstall.commit(this, f, ExtrasWords.PACKAGE, RESULT)" in act
      and 'URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-extras.apk"' in words)
check("installed but off: the button opens the TV's accessibility settings (not when they are behind the PIN)",
      "Settings.ACTION_ACCESSIBILITY_SETTINGS" in act and "ParentalPolicy.SLEEP_ACCESSIBILITY" in act)
check("the activity is exported only behind the signature permission OPEN_EXTRAS (the screensaver's «فوق تطبيق آخر» opens the offer)",
      re.search(r'android:name="\.ExtrasActivity" android:exported="true" android:permission="sa\.urtv\.home\.OPEN_EXTRAS"', man)
      and re.search(r'<permission\s+android:name="sa\.urtv\.home\.OPEN_EXTRAS"\s+android:protectionLevel="signature"', man))
# the watch
ev = svc.split("public void onAccessibilityEvent(AccessibilityEvent e) {")[1].split("\n    }\n")[0]
check("the Home watch reads of a window only its package and class, and asks HomeWatch",
      "if (!stockPackages.contains(pkg)) return;" in ev and "watch.decide(on, pkg, cls, stockHomes, chosen || wantedNow, now, fight)" in ev and not re.search(r"getText|getSource|getContentDescription", ev))
check("the watch is on by default on a Google TV home (launcherx) and wherever the setup made ours the home («Android TV Home» keeps the Home key too); a switch of the person comes first", 'if (sp.contains("watch")) return sp.getBoolean("watch", false);\n        return installed(c, "com.google.android.apps.tv.launcherx") || wanted(c);' in svc and "case ExtrasWords.WATCH:" in prov)
check("the stock homes the watch knows are never ours, the setup wizard or a settings app", "SettingsKey.stockHomeOn(java.util.Collections.singletonList(ri.activityInfo.packageName), HOME_PKG)" in svc)
# scripts and CI
wf, ins, dock = text(ROOT / ".github/workflows/android.yml"), text(ROOT / "optimize/install.sh"), text(ROOT / "optimize/dock.sh")
check("CI builds the add-on and publishes urtv-extras.apk with the others (apk-latest, the numbered release, apk-next)",
      "cp android/extras/build/outputs/apk/release/extras-release.apk urtv-extras.apk" in wf and wf.count("            urtv-extras.apk") == 4)
check("install.sh addon installs it (Play Protect line for the person), dock.sh extras-setup turns its service on",
      "push_install urtv-extras.apk sa.urtv.extras" in ins and "تثبيت على أي حال" in ins.split('if [ "$what" = addon ]; then')[1][:600]
      and 'svc="sa.urtv.extras/sa.urtv.home.ExtrasA11yService"' in dock)
check("tests/android_compile.sh compiles the add-on too", "the extras module compiles" in text(ROOT / "tests/android_compile.sh"))
# 4.4 (the tester's TCL): turned on in the TV's list but not run by Android (TclAppBoot refused the bind; a force-stop): detected and said, never assumed to work
heal = text(HOME / "A11yHeal.java")
check("4.4: «turned on but not running» = listed and not bound (Extras.enabled is the service's own answer)", "static boolean listed(Context c) { return A11yList.has(read(c, LIST), TYPE); }" in heal
      and "return A11yList.has(list, TYPE) && Boolean.FALSE.equals(Extras.enabledKnown());" in heal)   # 4.4 (QA-6): only a real «off»
check("4.4: the offer screen says the one fix (off and on again in «تسهيل الاستخدام»), after our own heal where we may write the list",
      "if (A11yHeal.listed(this))" in act and 'A11yHeal.check(getApplicationContext(), "fix-offer")' in act and "tell(S.tv(STUCK_FIX));" in act and "أطفئها وشغّلها من جديد" in act)
check("4.4: the home's bar says it too (after the TV has been up 90 s, never in kids mode, its own «لاحقاً»), OK heals it or opens the accessibility settings behind the sleep lock",
      "A11yHeal.stuck(this)" in main and "elapsedRealtime() > 90_000" in main and '"extras_later_until"' in main and 'A11yHeal.check(getApplicationContext(), "fix-nudge")' in main
      and "if (nudgeIsExtras) {" in main and "ParentalPolicy.SLEEP_ACCESSIBILITY, new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)" in main)
check("4.4: a heal from the offer or the bar is not taken for our own update (UpdateCarry is not run for «fix-…»)", '!"boot".equals(why) && !why.startsWith("fix")' in heal)
check("4.4: dock.sh extras-setup reads Android's Bound services after writing the list, turns the list off and on while ours is not bound (twice), says the person's fix if it still is not, and allows TCL's AUTO_START",
      "Bound services:" in dock and "the list was turned off and on again" in dock and "أطفئها وشغّلها من جديد" in dock and "appops set sa.urtv.extras AUTO_START allow" in dock)
check("4.4 review F9: the offer asks the add-on on a thread when it resumes and looks again on the UI thread when it answers (not only the kept answer)",
      "protected void onResume() {" in act and 'new Thread(() -> { Extras.askNow(); runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) refresh(); }); }, "extras-offer").start();' in act.split("protected void onResume() {")[1].split("}\n\n")[0] + "}")
svc = (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java").read_text(encoding="utf-8")
watch_src = (ROOT / "android/launcher/src/main/java/sa/urtv/home/HomeWatch.java").read_text(encoding="utf-8")
look = svc[svc.index("    private void lookBrought(final String before) {"):].split("\n    }\n")[0]
check("R-702: after a bring the front is looked at again, off the screen's thread, only its package; it is seen twice before ours comes, and no look is left when the screen goes off or the service ends",
      "for (int ms : HomeWatch.LOOKS_MS) main.postAtTime(() -> lookBrought(null), BROUGHT_LOOK," in svc and "LOOKS.execute(" in look and "watch.untold(" in look and "if (seen.equals(before)) { if (watch.lookBring(System.currentTimeMillis())) bringOurs(25); else toldOurs = false; }" in look and "else if (before == null) main.postAtTime(() -> lookBrought(seen), BROUGHT_LOOK," in look
      and "getText" not in look and svc.count("main.removeCallbacksAndMessages(BROUGHT_LOOK);") == 3)
event = svc[svc.index("    @Override public void onAccessibilityEvent("):].split("\n    }\n")[0]
later = svc[svc.index("    private void lookLater() {"):].split("\n    }\n")[0]
check("R-705: every coming of our home (by Android's Home too) starts the looks, not only our own bring; and a TV without a home of its own is never looked at",
      "HomeWatch.ours(pkg, cls, HOME_PKG, SAVER_PKG)) lookLater();" in event and event.count("lookLater();") == 3 and "toldOurs = HomeWatch.toldOurs(toldOurs, pkg, cls," in event
      and "if (stockPackages.isEmpty()) return;" in later and "if (running != this || !toldOurs || !watchOn(this) || !mayTake() || !screenOn()) return;" in look)
check("R-711: a window of the TV's home without a name starts the looks too when none is waiting (it never puts off the ones that are); a window of it over our home that is still resumed was opened by the person and is left alone; told to stand aside nothing is looked for; our add-on installed anew counts afresh",
      "else if (toldOurs && stockPackages.contains(pkg) && !main.hasMessages(0, BROUGHT_LOOK)) lookLater();" in event and "askHome(this, ExtrasWords.HOME_FRONT, null, null)" in look and "s.early = s.missed = s.toldOurs = false; s.watch.aside(" in svc
      and "out.putBoolean(ExtrasWords.RESULT, Front.is());" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/ExtrasBridge.java").read_text(encoding="utf-8")
      and "registerActivityLifecycleCallbacks(new Front());" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/HomeApp.java").read_text(encoding="utf-8")
      and "java.util.Arrays.fill(lookBrings, 0);" in watch_src.split("void reset() {")[1].split("\n    }")[0])
conn = svc[svc.index("    @Override protected void onServiceConnected() {"):].split("\n    }\n")[0]
check("R-1038: started with the TV itself, ours is taken for the one that belongs in front: a nameless window of the TV's own home, all we may be told when it came up before us, starts the looks; an update of the add-on in the middle of the evening does not, nor a Google TV, which may be asking who is watching",
      "toldOurs = guess = android.os.SystemClock.elapsedRealtime() < TV_START_MS && !stockPackages.contains(GOOGLE_TV_HOME);" in conn and conn.index("stockPackages = ") < conn.index("toldOurs = ") < conn.index("askTrust(0);") and "TV_START_MS = 180_000;" in svc)
check("R-1038: hours after the start with no window told (the TV stood on HDMI) nothing is taken for ours any more; a slow start whose yes came after the looks is looked at again",
      svc.index("if (guess && !keyboard) { guess = false; if (android.os.SystemClock.elapsedRealtime() >= TV_START_MS) toldOurs = false; }") < svc.index("toldOurs = HomeWatch.toldOurs(toldOurs, pkg, cls,")
      and "if (said && toldOurs && lastPkg != null && stockPackages.contains(lastPkg)) lookLater();" in svc[svc.index("private void askTrust(final int again) {"):svc.index("private boolean olderYes;")])
st = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java").read_text(encoding="utf-8")
check("R-842: the add-on's row while it is on says so in the settings, and does not throw the person out to the home", 'if (extrasOn()) toast("شغّالة. تطفيها من إعدادات التلفزيون، تسهيل الاستخدام"); else openHome("extras");' in st)
sys.exit(1 if failed else 0)
