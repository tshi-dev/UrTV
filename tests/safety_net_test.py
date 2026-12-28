#!/usr/bin/env python3
"""R-713 to R-717 (24 Dec 2026, the owner: «if our software does not start, it must not be a blank screen: it goes back to the original, or recovers by itself, or says how»).
R-713 every end of the home in front counts, whatever ended it, and nothing else does; R-714 a page that stopped answering is started again; R-715 the try after a repair is a light home;
R-716 the page after a failed home repairs, tries once, then opens the TV's own home by itself, and ours rests; R-717 one bad app never empties or ends the home.
The rules run on a JVM (CrashLoop, StuckRule, HomeRest, PassRule); what holds them on Android is pinned. Run: python3 tests/safety_net_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SETUP = HOME / "setup"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")

app, main, safe, store, front, watch, care, prov, door, state, light, clean = (text(HOME / f) for f in ("HomeApp.java", "MainActivity.java", "SafeActivity.java", "CrashLoopStore.java", "Front.java",
    "StuckWatch.java", "setup/HomeCare.java", "setup/HomeStateProvider.java", "setup/HomeDoor.java", "setup/HomeState.java", "LightStart.java", "CleanMode.java"))
part = lambda s, a, b: s[s.index(a):s.index(b, s.index(a))]

# ---- R-713: counted, whatever ended it
write = part(store, "static void write(Context c, CrashLoop s) {", "\n    }\n")
check("R-713: the count is written over the file's own bytes, always as many (a full storage left it empty)", 'new java.io.RandomAccessFile(' in write and ', "rw")' in write and "Arrays.copyOf(s.text().getBytes(StandardCharsets.UTF_8), SIZE)" in write and "o.getFD().sync();" in write and "FileOutputStream" not in write)
check("R-713: the counts have a clock of their own: this start of the TV, whatever the network makes of the TV's time", "base = s.baseFor(boot, wall, on);" in store and "currentTimeMillis" not in part(store, "static void opened(Context c)", "/** the last failed starts are forgotten */").replace("return s.baseFor(sa.urtv.home.setup.HomeState.boot(c), System.currentTimeMillis(), on) + on;", ""))
check("R-713: the home tells when it leaves the front, only in its first minute, and that it lived it", "if (a instanceof MainActivity) CrashLoopStore.left(a, false);" in front and "if (a instanceof MainActivity) CrashLoopStore.left(a, true);" in front
      and "if (!livedNow && s != null && s.left != gone)" in store and "postDelayed(() -> lived(app), CrashLoop.QUICK_MS)" in store)
ex = part(store, "private static void exits(Context app) {", "/** MainActivity.onCreate")
check("R-713: Android 11 and newer: a crash outside Java and «not answering» count as the low-memory kill does; closed by the person or an update takes back what was concluded; a Java crash is not counted twice",
      all(w in ex for w in ("REASON_CRASH_NATIVE", "REASON_ANR", "REASON_USER_REQUESTED", "REASON_USER_STOPPED", "CrashLoop::lastEndWasFine")) and "REASON_CRASH |" not in ex and "REASON_CRASH;" not in ex)
check("R-713: the home counts from the first line of its screen", "CrashLoopStore.asked = true;" in main and main.index("CrashLoopStore.asked = true;") < main.index("super.onCreate(b);") and ".crashed(now(), asked && !passed);" in store)
check("R-713: a start step that throws anything (also an Error) is held on its own; after three deaths before any screen the home starts without its extras, but with its watch and its focus guard",
      "catch (RuntimeException e) { startStep(" not in app and app.index("StuckWatch.start(this)") < app.index("FocusGuard.start(this)") < app.index("if (CrashLoopStore.bare(this))") < app.index("        parts(this);") and "MuteKeep.start(app)" in part(app, "private static void parts(Application app) {", "\n    }\n"))

# ---- R-714: a page that stopped
check("R-714: any page of ours is watched from its first moment to its pause; the thread sleeps when none is there", re.search(r"making = a;\s*StuckWatch\.ring\(\);", front) and "while ((page = Front.page()) == 0) { was = 0; BELL.wait(); }" in watch)
check("R-714: written down before the end, on a thread of its own with a limit (a stuck disk does not keep the dead picture)", watch.index("CrashLoopStore.stuck(app, ago, home)") < watch.index("w.join(2_000);") < watch.index("killProcess(android.os.Process.myPid())"))
check("R-714: never with the screen off, and only another page than the home counts nothing", "if (!NetGateAndroid.displayOn(app) || android.os.Debug.isDebuggerConnected()) { rule.reset(); continue; }" in watch and "if (home) s = s.stuck(now - ago, now, !drewMarked);" in store)
check("R-714: what it logs is class and method names, never a message or a value", "getMessage" not in watch and "e.getClassName()" in watch)

# ---- R-715: the light home
check("R-715: a light home loads no last picture, no photo and no scene, makes no web card, and draws the settings' button and the network", "if (!LightStart.on() && guests == null) showSnapshot();" in main and "if (wallFront == null || LightStart.on() || guests != null) return;" in main
      and "if (scenesOn || LightStart.on()) return;" in main and "if (LightStart.on() && cfg != null) return cfg.simple(false, false);" in main and "CleanKeep.SETTINGS, CleanKeep.WIFI" in clean
      and "if (cleanShown && homeCard != null) homeCard.hide(true);" in main)
stage = text(HOME / "CouchStage.java")
plain = part(stage, "private void plain() {", "\n    }")
check("R-765: a light home has its clock: made alone, with no photo and no scene (no glass, nothing baked), asked for as the look is built and again at every minute until it is there; a photo that comes takes its place",
      "else if (LightStart.on()) stage().alone();" in main and 'boolean on = "scenes".equals(cfg.homeBg) && !LightStart.on();' in main
      and "if (!alone || over || wall != null || covers() || time.isEmpty()) return;" in plain and "wall = p;" in plain and "wallClock.setVisibility(VISIBLE);" in plain and "photo(" not in plain and "bake(" not in plain
      and plain.index("wall != null || p.art == null) return;") < plain.index("wall = p;") and "        plain();\n        show.time(time);" in stage
      and "p.baked == null ? 0 : p.baked.tint, p.baked == null ? 0f : p.baked.lift" in stage and "alone = bare == null; plain();" in stage
      and "alone = false;" in part(stage, "void wall(final Bitmap photo) {", "io.execute(") and "if (LightStart.on()) root.setBackgroundColor(GlassStyle.of(GlassSource.lookName(this), false).base);" in main)
check("R-715: nothing the person chose is written over: the mask is only read, and the switch's own page and the settings app read the person's", "return LightStart.on() || on(c);" in clean and "edit" not in light and "CleanMode.shown(" not in text(HOME / "CleanActivity.java") + text(HOME / "SimpleNow.java"))
check("R-715: the full home comes back by itself at a return, after the light time", "if (CrashLoopStore.lightOver()) { LightStart.set(false); HomeApp.whole(this); }" in main and main.index("CrashLoopStore.lightOver()") < main.index("clockFirstDone && !cleanAsked && otherHome(chosenLayout)"))

# ---- R-716: the page, by itself
man = text(ROOT / "android/launcher/src/main/AndroidManifest.xml")
entry = man[man.index('android:name=".SafeActivity"'):][:400]
check("R-716: the page lives in the rescue's process, in a task of its own under the home it tries", 'android:process=":rescue"' in entry and 'android:taskAffinity=""' in entry and 'android:launchMode="singleTask"' in entry)
check("R-716: no press is needed: repaired, tried, and the TV's own home after OWN_S seconds", "on(mine, this::tryOurs);" in safe and "if (left <= 0) { openStock(); return; }" in safe and "count(OWN_S);" in safe and "static final int OWN_S = 15" in safe)
check("R-716: it stays under the home it tried: a home that falls uncovers it, one that never came is given up", "handler.postDelayed(this::fallen, HOME_COMES_MS);" in safe and "if (fell) fallen(); else finish();" in safe and "postDelayed(this::finish, UNDER_MS)" in safe)
check("R-716: a TV's own home that does not come leaves the person's apps, never this page alone; ours is tried again when its rest is over", "if (!up || mine != asks) return;" in safe and "if (!front && waits > 1) { came(mine, waits - 1); return; }" in safe and "none(off == null ? S.tv(NO_STOCK) : manual(off));" in safe and "if (wait == 0) again();" in safe)
check("R-764: a home of the TV that did not open, or closed itself at once, is followed by the TV's next one before the apps are shown; a new round begins with all of them",
      "gone.add(sent);\n        if (stockHome() != null) { launch(); return; }" in part(safe, "private void missed() {", "\n    }") and "catch (RuntimeException e) { missed(); return; }\n                came(mine, 2);" in safe
      and "missed();\n        }, STOCK_COMES_MS);" in safe and 'sent = c.getPackageName() + "/" + c.getClassName();' in part(safe, "private void launch() {", "\n    }") and safe.count("gone.clear();") == 2)
check("R-716: the family's lock holds on this page: only the apps that need no PIN, no settings and no update", "!ParentalPolicy.visible(family, pkg) || family.pinSet && family.locked.contains(pkg)" in safe and safe.count("return family ? null : button(") == 2 and "family = true;" in safe)
cl = part(care, "private static void clean(Context c) {", "private static void caches(")
check("R-716: the repair deletes only what is made again: caches and the kept copy of the photo; never the settings, the setup's files, or through a link", "getCacheDir()" in cl and "wall-small.webp" in cl and "shared_prefs" not in care and "databases" not in care and "FileStore" not in cl
      and 'f.getName().matches(".*Cache.*")' in care and "isSymbolicLink" in care)
check("R-716: our place as the TV's home is never touched by it, and no setting is changed", not any(w in safe + care for w in ("clearPackagePreferredActivities", "setComponentEnabledSetting", "HOME_WANTED", "HomeState.fail", "Settings.Secure.put", "Settings.Global.put")))
check("R-716: while ours rests the add-on brings nothing of it (no watch, no catch, no filter), and hears when the rest begins and when it is over", "HomeState.held(c) || HomeState.resting(c);" in prov and "Rescue.tellAddon(c);" in part(care, "public static long rest(", "\n    }\n")
      and "!HomeState.SETTLE.equals(method)) Rescue.tellAddon(c);" in prov and "case HomeState.LIVES: ok = lives(c); break;" in prov and "HomeState.lives(app);" in store)
check("R-716: a press of Home meanwhile goes to the TV's own home (HomeDoor reads the rest with the state)", "l.rest = HomeState.resting(c);" in door and "PassRule.decide(homePress, rest, " in door and "case PassRule.APPS:" in text(SETUP / "DoorActivity.java"))

# ---- R-719: what two fresh reviews found in the above
mis = lambda *w: [x for x in w if x not in safe]
check("R-719: a TV with no home of its own: ours rests whichever way the list of apps came, written by the step itself (the list and ours took turns for ever)", not mis("if (plan == HomeCare.OWN) rest(app);", "HOMES.execute(() -> quiet(() -> { if (left(app) == 0) rest(app); }));", "restedAt + HomeCare.FIRST_REST_MS"), mis("if (plan == HomeCare.OWN) rest(app);"))
check("R-719: …and one that rests already does not rest longer, nor is it repaired again when Android makes the page again", "if (!r.resting(now)) { r.rest(now); HomeStateProvider.write(c, r); }" in care and "if (HomeState.resting(c)) return OWN;" in care and "begin(b != null);" in safe and "final boolean tried = !again && " in safe)
check("R-719: our home or an app over the page already: nothing is opened over it and nothing of ours is ended", safe.count("if (!up) { waits(); return; }") == 2 and "owed = true;" in part(safe, "private void waits() {", "\n    }\n") and "rests" not in part(safe, "private void waits() {", "\n    }\n"))
check("R-719: a step of the repair that fails or hangs keeps nobody on the page: it goes on without it", "handler.postDelayed(this::fallen, STEP_MS);" in part(safe, "private void repairing() {", "\n    }\n") and "handler.postDelayed(this::fallen, STEP_MS);" in part(safe, "private void uncovered() {", "\n    }\n")
      and "catch (RuntimeException | LinkageError | OutOfMemoryError e)" in safe)
check("R-719: what repairs, rests and wakes ours goes one after the other", "HOMES = java.util.concurrent.Executors.newSingleThreadExecutor(" in safe and not re.search(r"OFF\.execute\([^\n]*(HomeCare\.(repair|rest|wake)|rest\(app\))", safe))
check("R-719: a home that fell before its first picture only paused the page: it looks then too", "if (stage != TRIES || !paused) return;" in part(safe, "protected void onResume() {", "\n    }\n"))
check("R-719: the family's PIN and locks are read again in this process, not as they were when it began", safe.count("Parental.reread(c);") == 2 and 'getSharedPreferences("Parental", Context.MODE_MULTI_PROCESS)' in text(HOME / "Parental.java"))
check("R-719: a page that was covered before it ever came to the front is not watched any more", "onActivityStopped(Activity a) { if (making == a) making = null; }" in front)
check("R-719: a game or a settings page that ends the process is not held against the home, also when Android ended it for memory", "if (Front.homeFalls()) crash(app);" in store and "CrashLoopStore.front(a, a instanceof MainActivity);" in front and "page[0] != 0" in store)
check("R-719: a start that hangs before any page is ended and counted; one that dies even without its extras opens the rescue's page, only when Android has us in front",
      "began(app, main);" in watch and "end(app, StuckRule.NO_START, " in watch and "if (bareStart && !asked) page(app, true);" in store and "if (me.importance != FOREGROUND || !NetGateAndroid.displayOn(app)) return;" in store)
check("R-754: a home that stopped before its first picture is not started dark once more: the rescue's page comes at once, before the process ends; also when a start hangs before any page",
      watch.index("w.join(2_000);") < watch.index("if (why == StuckRule.NO_START || home && CrashLoopStore.safe(app)) {") < watch.index("CrashLoopStore.page(app, LightStart.on())") < watch.index("p.join(3_000);") < watch.index("killProcess(android.os.Process.myPid())")
      and "putExtra(SafeActivity.TRIED, tried)" in store and "a instanceof MainActivity || a instanceof sa.urtv.home.setup.DoorActivity; }" in part(front, "static boolean home() {", "\n"))
check("R-759: a home that answers but never draws was dark for as long as it was looked at, so a start on a slow TV is not «a late one»; and the page opens as after a press of Home: where the TV's own home was chosen that one comes",
      "end(app, r, now - rule.since(), home);" in watch and "putExtra(SafeActivity.HOME, true)" in part(store, "static void page(Context app, boolean tried) {", "\n    }\n"))
check("R-755: a light start leaves out what may have ended the process too, and it comes when the light time is over", "return light(now) || since(early, now, WINDOW_MS).length >= EARLY_LIMIT;" in text(HOME / "CrashLoop.java")
      and "if (!CrashLoopStore.bareStart) return;" in part(app, "static void whole(", "\n    }\n") and "parts((Application) c.getApplicationContext());" in app and app.index("Extras.init(this)") < app.index("if (CrashLoopStore.bare(this))"))
check("R-756: the count speaks as people do: one second, two seconds, in the digits of the setting", "left > 2 ? SOONER : left == 2 ? TWO : ONE" in safe and "Digits.of(String.format(" in safe and "Digits.reread(this);" in safe)
check("R-719: the end of the rest is told to the add-on, which does not ask again by itself after a no", "RestOverReceiver.in(c, r.until - now);" in care and "Extras.trustChanged(app)" in text(SETUP / "RestOverReceiver.java") and "Rescue.tellAddon(c);" in part(care, "public static long wake(Context c) {", "\n    }\n"))

# ---- R-718: the TV's home stays ours when our process fails
check("R-749: the page made again by Android long after, under a home that is well: it goes, nothing of ours is ended; a home that came back while the storage was cleaned is ended once more, its count is old",
      safe.index("if (again && HomeCare.homeRuns(app) && !CrashLoopStore.failed(app)) { on(mine, this::finish); return; }") < safe.index("HomeCare.plan(app, home, tried)")
      and part(care, "public static long repair(Context c) {", "\n    }\n").count("Rescue.endHome(c);") == 1)
check("R-762: a start that only passed Home on is not the home's failed try: a death in it counts as one before any screen; the next home that opens counts again",
      ".crashed(now(), asked && !passed);" in store and "if (bareStart && !asked) page(app, true);" in store and "passed = false;" in part(store, "static void opened(Context c) {", "\n    }\n")
      and main.index("CrashLoopStore.passed = true;") > main.index("if (sa.urtv.home.setup.HomeDoor.handled(this, getIntent())) {") and main.index("CrashLoopStore.passed = true;") < main.index("CrashLoopStore.opened(this);"))
ag = part(store, "static void again(Context c, long lightMs) {", "\n    }\n")
check("R-762: …and so after every repair, rest and «try ours»: the new count is written, a home that came back meanwhile is ended, and what it wrote is written over; nobody else writes that count",
      ag.count("write(c, fresh);") == 2 and ag.index("write(c, fresh);") < ag.index("HomeCare.end(c);") < ag.rindex("write(c, fresh);")
      and all(f"CrashLoopStore.again(app, HomeCare.{w}(app))" in safe for w in ("repair", "wake")) and "long light = HomeCare.rest(app);\n        CrashLoopStore.again(app, light);" in safe and store.count(".again(clock(") == 1
      and "public static void end(Context c) { Rescue.endHome(c); }" in care)
check("R-752: turning the TV's own home on again has an end: the way by hand is said after STEP_MS", "handler.postDelayed(() -> { if (mine == asks) none(manual(off)); }, STEP_MS);" in part(safe, "private void openStock() {", "\n    }\n"))
check("R-718: our process ends itself after the count (Android takes the TV's home away from an app that «crashed»), signed for Android 11 and newer, and the page that failed is closed first",
      store.index("if (Front.homeFalls()) crash(app);") < store.index("try { sign(app); }") < store.index("killProcess(android.os.Process.myPid())") < store.index("prev.uncaughtException(t, e)") and "setProcessStateSummary(new byte[] {FAILED})" in store
      and "Front.closeOther();" in part(store, "static void sign(Context app) {", "\n    }\n") and "CrashLoopStore.sign(app); }, \"stuck-write\")" in watch and "sa.urtv.home.CrashLoopStore.signed(e)" in text(SETUP / "SetupBootReceiver.java"))

# ---- R-717: one bad app
la = part(main, "private List<App> loadApps(String[] wanted, int gen) {", "\n    }\n")
check("R-717: an app whose picture cannot be read has its letter; the others are as they were", "catch (RuntimeException | LinkageError | OutOfMemoryError e) {" in la and "app = lettered(ri, given);" in la and "if (app != null) out.add(calm(app, ri, pm));" in la)
ba = part(main, "private void buildApps() {", "\n    }\n")
check("R-717: a list that failed is asked again a few times, never thrown out of the loader's thread", "if (gen == appsGen && listFails++ < LIST_TRIES) handler.postDelayed(dockRetry, LIST_AGAIN_MS);" in ba)
aa = text(HOME / "AllAppsActivity.java")
ld = part(aa, "    private void load() {", "\n    }\n")
check("R-773: the page of all apps does the same: its list that failed is asked again a few times and the page stays; nothing leaves the page's thread",
      "try { got = items(); }" in ld and "catch (RuntimeException | LinkageError | OutOfMemoryError e) {" in ld and "if (tries++ < TRIES) { grid.postDelayed(() -> { if (alive) load(); }, AGAIN_MS); return; }" in ld and "finish();" in ld
      and ld.index("try { got = items(); }") < ld.index("return;") < ld.index("all.addAll(got);") and "Dock.catalogue(" not in ld and "Dock.catalogue(this)" in part(aa, "private List<Item> items() {", "\n    }\n"))
sc = part(main, "private void refreshSideCards() {", "\n    }\n")
check("R-717: a screensaver that does not answer does not keep the row of apps empty: its settings are read on another thread than the apps", "tvLoader.execute(() -> {" in sc and "\n        loader.execute" not in sc)

if not shutil.which("javac"):
    print("SKIP the rules on a JVM: no javac"); sys.exit(1 if failed else 0)
S, M = 1_000_000_000_000, 60_000
def boots(t, b=5): return f"B {t} 470 {b}"
loop = [
    ([boots(S), f"o {S+500}", f"d {S+900}", boots(S+9000), f"o {S+9500}", f"d {S+9900}", boots(S+20000), f"q {S+20001}"], ["safe"], "R-713: two ends in front that nobody wrote down (a crash outside Java on an older TV): the safe page"),
    ([boots(S), f"o {S+500}", f"d {S+900}", boots(S+9000, 6), f"o {S+9500}", f"d {S+9900}", boots(S+20000, 7), f"q {S+20001}"], ["home"], "…the plug pulled twice is not the home's fault"),
    ([boots(S), f"o {S+500}", boots(S+9000, 6), f"o {S+9500}", boots(S+20000, 7), f"q {S+20001}"], ["home"], "…nor before its first picture"),
    ([boots(S), f"o {S+500}", f"d {S+900}", "l", boots(S+9000), f"o {S+9500}", f"d {S+9900}", "l", boots(S+20000), f"q {S+20001}"], ["home"], "…ended behind another app: normal on any TV"),
    ([boots(S), f"o {S+500}", f"d {S+900}", "l", "r", boots(S+9000), f"o {S+9500}", f"d {S+9900}", boots(S+20000), f"q {S+20001}"], ["safe"], "…left and back again, then ended: counted"),
    ([boots(S), f"o {S+500}", f"d {S+900}", "v", boots(S+90000), f"o {S+90500}", f"d {S+90900}", "v", boots(S+180000), f"q {S+180001}"], ["home"], "…after its first minute an end that says nothing is not a failed start"),
    ([boots(S), f"o {S+500}", f"d {S+900}", boots(S+9000), "f", f"o {S+9500}", f"d {S+9900}", boots(S+20000), "f", f"q {S+20001}"], ["home"], "…Android says the person or an update closed it: taken back"),
    ([boots(S), f"o {S+500}", f"d {S+900}", boots(S+9000), f"k {S+8000} 1 {S+9000}", f"q {S+9001}"], ["home"], "…one end that both say is counted once"),
    ([boots(S), f"o {S+500}", f"d {S+900}", "v"] + [x for i in range(1, 5) for x in (f"c {S+i*4*M}", boots(S+i*4*M+3000), f"o {S+i*4*M+3500}", f"d {S+i*4*M+3900}", "v")] + [f"q {S+17*M}"], ["safe"], "R-713: a home that lives a few minutes and dies, four times in half an hour: the safe page"),
    ([boots(S), f"o {S+500}", f"d {S+900}", "v"] + [x for i in range(1, 4) for x in (f"c {S+i*4*M}", boots(S+i*4*M+3000), f"o {S+i*4*M+3500}", f"d {S+i*4*M+3900}", "v")] + [f"q {S+13*M}"], ["home"], "…three times: the home"),
    ([boots(S), f"o {S+500}", f"u {S+500} {S+50000}", boots(S+53000), f"o {S+53500}", f"u {S+53500} {S+80000}", boots(S+83000), f"q {S+83001}"], ["safe"], "R-714: a home that stops answering right after its start, twice: the safe page"),
    ([boots(S), f"o {S+500}", f"d {S+900}", f"u {S+30000} {S+70000}", boots(S+73000), f"q {S+73001}", "w"], ["home", f"{S+73000}|{S+70000}|0", "0", "0|470|" + str(S), "1|5", "0", "0", "1", "0|||0", "0", "0|"], "…once: the home again, counted by when it stopped, not by when it was ended, and only once"),
    ([boots(S), f"o {S+500}", "l", boots(S+9000), f"o {S+9500}", "l", boots(S+20000), f"q {S+20001}"], ["home"], "R-719: slow to its first picture, left for an app and ended there: not a hang"),
    ([boots(S), f"o {S+500}", "v", boots(S+90000), f"o {S+90500}", "v", boots(S+180000), f"q {S+180001}"], ["home"], "…nor one that drew late and lived its minute"),
    ([boots(S), f"C {S+300}", boots(S+3000), f"C {S+3300}", boots(S+6000), f"q {S+6001}"], ["safe"], "R-713: a home that dies while its screen is being made (or at the door it goes through), twice: the safe page"),
    ([f"B {S} 470 5", f"c {S+2000}", f"B {S+4000} 470 5", f"c {S+6000}", f"B {S+8000} 470 5", f"b {S+8001}", f"c {S+10000}", f"B {S+12000} 470 5", f"q {S+12001}", f"b {S+12001}", f"b {S+15*M}"], ["whole", "home", "bare", "whole"],
     "R-713: three crashes before any screen: the start without the extras, not the safe page, and only for a while"),
    ([boots(S), f"a {S+60*M}", boots(S+3000), f"g {S+3000}", f"o {S+3500}", f"c {S+5000}", boots(S+7000), f"q {S+7001}"], ["light", "safe"], "R-715: the try after a repair is light, and one failed start is enough"),
    ([boots(S), f"a {S+60*M}", boots(S+3000), f"o {S+3500}", f"d {S+3900}", "v", f"g {S+30*M}", f"g {S+61*M}", f"c {S+30*M}", boots(S+31*M), f"g {S+31*M}", f"q {S+31*M+1}"], ["light", "full", "light", "home"], "…when it lived it stays light for its time, and a later crash is one of two again"),
    ([boots(S), f"o {S+500}", f"D {S+2000} {S+42000}", boots(S+43000), f"q {S+43001}"], ["safe"], "R-754: forty seconds without a first picture: the page comes at the first time"),
    ([boots(S), f"o {S+18000}", f"D {S+20000} {S+70000}", boots(S+71000), f"q {S+71001}"], ["safe"], "R-759: ...also when the page came late on a slow TV and answered without ever drawing (fifty seconds)"),
    ([boots(S), f"o {S+500}", f"d {S+900}", f"u {S+2000} {S+26000}", boots(S+27000), f"q {S+27001}"], ["home"], "...one that had drawn is started again"),
    ([boots(S), f"o {S+90*M}", f"D {S+90*M+2000} {S+90*M+42000}", boots(S+90*M+43000), f"q {S+90*M+43001}"], ["home"], "...a page of a process that is old is a new try"),
    ([boots(S), f"a {S+60*M}", boots(S+3000), f"b {S+3000}", f"v", f"b {S+59*M}", f"b {S+61*M}"], ["bare", "bare", "whole"], "R-755: a light start is a bare one, and whole again after its time"),
    ([boots(S), f"a {S+60*M}", f"B {S+3000} 480 5", f"g {S+3000}"], ["full"], "…a new version is tried whole"),
    ([f"n 5 {S} 1000", f"N {S-1000}", boots(S), f"N {S-1000}", f"n 5 {S+9*365*24*60*M} 61000", f"n 6 {5000} 2000", f"n 6 {S+M} 2000"], [str(S-1000), str(S-1000), str(S+1-2000), str(S+M-2000)],
     "R-713: the clock of the counts: kept through one start of the TV however its own jumps; after another start never earlier than the last thing written down"),
]
with tempfile.TemporaryDirectory() as tmp:
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in text(p)] + [HOME / f for f in ("phone/UpdateRules.java", "SuggestedApps.java", "ExtrasWords.java", "RoleBootRule.java", "StockHome.java", "CrashLoop.java", "StuckRule.java")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), *(str(ROOT / "tests" / f) for f in ("CrashLoopRun.java", "StuckRun.java", "HomeRestRun.java"))], capture_output=True, text=True)
    check("the rules compile with no Android", r.returncode == 0, r.stderr[-1500:])
    if r.returncode: sys.exit(1)
    run = lambda cls, steps: subprocess.run(["java", "-cp", tmp, cls] + steps, capture_output=True, text=True).stdout.split()
    for steps, want, name in loop:
        got = run("sa.urtv.home.CrashLoopRun", steps)
        check(name, got == want, f"{got}, want {want}")
    for steps, want, name in [
        (["y*500"], "fine", "R-714: a page that answers is never ended"),
        (["y*5", "n*11", "y", "n*11", "y*3"], "fine", "…a page that was busy for twenty seconds and came back is not either"),
        (["y*5", "n*40"], "stuck 17 24", "…no answer for 24 seconds: stuck"),
        (["nd*19", "y"], "fine", "…its first picture may take twice as long"),
        (["nd*40"], "stuck 20 40", "…but not for ever"),
        (["ndx*40"], "stuck 12 24", "…and not twice as long again when a start failed already"),
        (["y", "ns*89", "y"], "fine", "…while the setup works it is left alone for three minutes"),
        (["y", "nL*200"], "fine", "…a TV that is busy itself (the ticks come late) says nothing about our page"),
        (["n*11", "R", "n*11"], "fine", "…another page starts from the beginning"),
        (["yd*60"], "noframe 25 50", "…a home that answers but never drew is as black as a stuck one"),
        (["yd*10", "ydL*3", "yd*60"], "noframe 28 59", "R-759: ...dark since its first look, the late ones too"),
        (["yd*24", "y*50"], "fine", "…one that drew late is fine"),
    ]:
        got = " ".join(run("sa.urtv.home.StuckRun", steps))
        check(name, got == want, f"{got}, want {want}")
    H = 60 * M
    for steps, want, name in [
        ([f"R {S}", f"R {S+2*H}", f"R {S+30*H}", f"R {S+31*H}", f"R {S+31*H+8*24*H}"], ["60", "1440", "4320", "4320", "60"], "R-716: light for an hour after a repair, a day, three days; a week without one forgets"),
        ([f"r {S}", f"q {S+9*M}", f"q {S+10*M}", f"r {S+10*M}", f"r {S+3*H}", f"r {S+20*H}", f"r {S+60*H}"], ["10", "rests", "try", "120", "720", "1440", "1440"], "R-716: ours rests ten minutes, two hours, half a day, then a day each time"),
        ([f"r {S}", "w", f"q {S+1}", "o", f"r {S+M}"], ["10", "try", "open", "120"], "…the person may ask for it at once; if it fails again it rests longer"),
        ([f"r {S}", "l", "o", f"r {S+M}"], ["10", "none", "10"], "…a home that lived begins from nothing"),
        ([f"r {S}", f"q {S-H}"], ["10", "try"], "…a clock that went back ends the rest: ours is tried, never shut out"),
        ([f"r {S}", "t", f"p 6 1 5 2 {S} {S+H}", f"q {S+1}", f"p 7 1 5 2 {S} {S+H}", f"q {S+1}", "p broken line", "o"], ["10", "7", "0", "0", "1", str(S), str(S+10*M), "try", "rests", "none"], "…another version of ours (the update that repairs it) and a damaged file: nothing is held against it"),
        (["d 1 1 PASSED 0 1 0", "d 1 1 PASSED 1 1 0", "d 1 1 PASSED 0 0 0", "d 1 1 PASSED 0 1 1", "d 0 1 PASSED 0 1 0", "d 1 0 PASSED 0 1 0"], ["PASS", "PASS", "APPS", "APPS", "SHOW", "SHOW"], "R-716: while ours rests Home opens the TV's own; a TV without one, or whose own does not come, the page with the apps; our own icon always ours"),
    ]:
        got = run("sa.urtv.home.setup.HomeRestRun", steps)
        check(name, got == want, f"{got}, want {want}")
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
