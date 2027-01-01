package sa.urtv.home.setup;

import android.content.Context;
import android.widget.Toast;

import sa.urtv.home.S;

/**
 * The one door the home screen uses (a single call in MainActivity.onCreate): after a Force-stop or a restart, pressing Home starts OUR home, and a home
 * switch that was cut off must not be forgotten. If the journal says «switching», the safety switch is set again from its saved deadline and one attempt
 * to put the stock home back is made on a background thread. After too many failed attempts a notice is shown at every start until it is dealt with.
 * Never throws: it must not be able to break the home screen.
 */
public final class SetupHook {
    private SetupHook() { }

    /** 4.4 QA-13: the setup ledger's small files are read on a thread of their own, never in the home's onCreate; what they decide (the safety switch, the notice) comes a moment later */
    public static void atHomeStart(final Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() { try { atHomeStartNow(app); } catch (RuntimeException ignored) { } }
        }, "setup-home-check").start();
    }

    private static void atHomeStartNow(final Context app) {
        try {
            clearOldFails(app);
            if (sa.urtv.home.RoleBootRule.PENDING.equals(trim(new FileStore(app).get(ROLE_NOTICE)))) sa.urtv.home.RoleNotice.waiting(app);   // R-401: the TV took Home back at a boot
            SaverKeep.atHomeStart(app);   // 4.4 (R-475): the screensaver keeper: its notice, its observer (once), one read
            endNotSeen(app);   // 4.4 (R2)
            if (!SetupRecovery.pending(app)) { migrate(app); return; }
            if (!HomeState.mayTake(app)) return;   // 4.4: the give-back is the rescue's, in its own process
            SetupRecovery.rearmFromDisk(app);
            if (SetupRecovery.gaveUp(app)) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() { Toast.makeText(app, S.tv(SetupRecovery.GAVE_UP_NOTICE), Toast.LENGTH_LONG).show(); }
                });
                return;
            }
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
                    } catch (RuntimeException ignored) { }
                }
            }, "setup-home-start").start();
        } catch (RuntimeException ignored) {
            // the home screen comes first
        }
    }

    /**
     * 4.3.2: a TV switched the old way (the stock home, the wizard and its helpers turned off) gets them back ONCE (StockMigration, SetupEngine.migrateStockHome), by the journal.
     * The files say first whether there is anything to look at; only then the TV is asked (a short ADB session on a background thread), and the person is told in one line.
     */
    static void migrate(final Context app) {
        try {
            FileStore store = new FileStore(app);
            String j = store.get("home-switch.json");
            if (j == null || !StockMigration.due(field(j, "state"), field(j, "stock_before"), field(j, "wizard_before"), store.get(SetupEngine.FACTORY), store.get(StockMigration.MARK))) {
                noJournal(app, store);   // 4.4 (R7): a TV switched the old way from the PC
                return;
            }
            tellVoice(app, store);
            // with Google's home the Home key and the TV's start go to it as soon as that is on, whatever the role says: it stays as 4.3.8 left it until the add-on that
            // brings Home back to ours is running (the next starts look again). R-1036: Android TV's home (tvlauncher) too, not Google TV's alone
            if (googleHome(app) && !extrasBound(app)) return;
            new Thread(new Runnable() {
                @Override public void run() {
                    try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                        final SetupEngine.Result r = s.engine.migrateStockHome();
                        if (r != null && r.status == SetupEngine.Status.DONE) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { Toast.makeText(app, StockMigration.NOTICE, Toast.LENGTH_LONG).show(); } });
                        }
                    } catch (Exception ignored) {
                        // the TV did not answer: the next start tries again
                    }
                }
            }, "stock-migration").start();
        } catch (RuntimeException ignored) {
            // the home screen comes first
        }
    }

    /** Google TV's or Android TV's own home is on this TV (on or off) */
    private static boolean googleHome(Context c) {
        for (String p : new String[] {SetupEngine.LAUNCHERX, SetupEngine.TVLAUNCHER})
            try { c.getPackageManager().getPackageInfo(p, 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        return false;
    }

    /** Google TV's home stays off for want of the add-on: Google's voice opens nothing meanwhile (StockMigration.VOICE_OFF), said once */
    private static void tellVoice(final Context app, FileStore store) {
        boolean off;
        try { off = !app.getPackageManager().getApplicationInfo(SetupEngine.LAUNCHERX, 0).enabled; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { return; }
        if (!StockMigration.voiceDue(off, extrasBound(app), store.get(SetupEngine.FACTORY), store.get(StockMigration.VOICE_MARK))) return;
        try { store.put(StockMigration.VOICE_MARK, "told\n"); } catch (java.io.IOException e) { return; }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { Toast.makeText(app, S.tv(StockMigration.VOICE_OFF), Toast.LENGTH_LONG).show(); } });
    }

    /** «إضافات تلفزيونك» is running now: Android's list of running accessibility services has it (read only) */
    static boolean extrasBound(Context c) {
        try {
            android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (am == null) return false;
            for (android.accessibilityservice.AccessibilityServiceInfo i : am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK))
                if (i.getId() != null && i.getId().startsWith(sa.urtv.home.ExtrasWords.PACKAGE + "/")) return true;
        } catch (RuntimeException ignored) { }
        return false;
    }

    /**
     * 4.4 (R7): no stock home answers Home (asked of this app's own package manager, no adb), the person did not choose «عطّل واجهة المصنع», and nothing was done yet:
     * where this app's adb key exists (it was let in before) the stock home is turned back on (SetupEngine.migrateStockNoJournal); else the person is told the way
     * by hand, once (no «السماح بتصحيح USB؟» popping up at a home start).
     */
    private static void noJournal(final Context app, FileStore store) {
        String f = store.get(SetupEngine.FACTORY), m = store.get(StockMigration.MARK);
        if ((f != null && f.startsWith("on")) || (m != null && !m.trim().isEmpty())) return;
        java.util.List<String> homes = new java.util.ArrayList<>();
        for (android.content.pm.ResolveInfo r : app.getPackageManager().queryIntentActivities(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0))
            if (r.activityInfo != null) homes.add(r.activityInfo.packageName);
        if (RescueHome.stockHomeOn(homes)) return;
        if (!AdbKeys.exists(app)) {
            String told = store.get(StockMigration.TOLD_MARK);
            if (told != null && !told.trim().isEmpty()) return;
            try { store.put(StockMigration.TOLD_MARK, "told\n"); } catch (java.io.IOException e) { return; }
            final String words = googleHome(app) && !extrasBound(app) ? StockMigration.TOLD_FIRST : StockMigration.TOLD;   // R-1036: turned on by hand it would take Home all the same
            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { Toast.makeText(app, words, Toast.LENGTH_LONG).show(); } });
            return;
        }
        tellVoice(app, store);
        if (googleHome(app) && !extrasBound(app)) return;   // the same rule as in migrate
        new Thread(new Runnable() {
            @Override public void run() {
                try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                    final SetupEngine.Result r = s.engine.migrateStockNoJournal();
                    if (r != null && r.status == SetupEngine.Status.DONE) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { Toast.makeText(app, StockMigration.NOTICE, Toast.LENGTH_LONG).show(); } });
                    }
                } catch (Exception ignored) {
                    // the TV did not answer: the next start tries again
                }
            }
        }, "stock-migration-pc").start();
    }

    /**
     * 4.4 (R2: a Skyworth IRIS «stopped at 26 %, then the app closed by itself»): a full run that ended badly while its screen was not in front (it ended at a
     * boot, or the app was closed) is said once at the next start of UrTV, in one line, with the way on. The setup screen shows the whole end (restoreEnd).
     */
    private static void endNotSeen(final Context app) {
        try {
            FileStore store = new FileStore(app);
            String t = store.get(SetupRunner.END_FILE);
            if (setupRunning()) return;   // it goes on: nothing ended (R-625)
            if (t == null || !t.startsWith("bad\n")) return;   // ok, told already, or none
            final String text = OldWords.now(t.substring(4).trim());   // written by the version before: today's words
            store.put(SetupRunner.END_FILE, "bad told\n" + text + "\n");
            if (text.isEmpty()) return;
            S.init(app);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
                Toast.makeText(app, S.t("إعداد تلفزيوني ما خلص: %s افتحه ونمشي من وين وقفنا.", S.tv(text)), Toast.LENGTH_LONG).show();
            } });
        } catch (java.io.IOException | RuntimeException ignored) { }
    }

    /** 4.4 (step 100): this app holds an adb key the TV has let in before (no question pops up) */
    public static boolean hasKey(Context c) { return AdbKeys.exists(c); }

    /** review F147: «جهّز كل شي» is running in this process (in memory only, no disk): the home asks nothing else on top of its screens meanwhile */
    public static boolean setupRunning() { return SetupRunner.get().running(); }

    /**
     * 4.4 (step 100): the safe page's «افتح الشاشة الأصلية» on a TV whose stock home an earlier setup turned off: that one package is turned back on over this
     * app's adb key (no question pops up: only where the key exists), then read back. Only a known stock home (StockHome.KNOWN), never the setup wizard.
     * Home stays whose it was (R-1035): the safe page only lends the TV its own home, and RescueActivity may have had no press at all.
     * Blocks: call it off the UI thread. True when the TV says it is on now.
     */
    public static boolean enableStockHomeStays(Context c, String pkg) {
        if (!AdbKeys.exists(c)) return false;
        try (SetupSession s = SetupSession.openAny(c, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
            return s.engine.stockOnHomeStays(pkg, sa.urtv.home.StockHome.known());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * R-1444: no home of the TV is there, on or off, and a person asks for it: the known one that was removed for the user is brought back over the TV's adb ({@code approvalMs}: how long the TV's
     * question may stand; 0: only where our key is known already). Home stays whose it was. Blocks: off the UI thread. True: the TV has it again, turned on
     */
    public static boolean returnStock(Context c, int approvalMs) {
        if (approvalMs <= 0 && !AdbKeys.exists(c)) return false;
        try (SetupSession s = SetupSession.openAny(c, approvalMs, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
            boolean back = s.engine.stockReturns(StockState.was(stockLine(c)));
            if (back) lookStock(c);
            return back;
        } catch (Exception e) {
            return false;
        }
    }

    /** the last look at the TV's own home (StockState.FILE); before the first one: what our switch wrote down. Reads files */
    private static String stockLine(Context c) {
        FileStore f = new FileStore(c);
        return StockState.last(f.get(StockState.FILE), f.get("home-switch.json"));
    }

    /** R-1446: which home of its own the TV has now, written down when it changed. Asks Android, never on the UI thread, never throws */
    static void lookStock(Context c) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            String was = StockState.was(stockLine(c));
            java.util.Set<String> here = new java.util.HashSet<>(), off = new java.util.HashSet<>(), ask = new java.util.LinkedHashSet<>(java.util.Arrays.asList(sa.urtv.home.StockHome.known()));
            for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0))
                if (r.activityInfo != null && sa.urtv.home.StockHome.real(r.activityInfo.packageName, r.activityInfo.name) && (r.activityInfo.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) {
                    ask.add(r.activityInfo.packageName);
                    if (was.isEmpty()) was = r.activityInfo.packageName;   // a maker's own that is in no list of ours
                }
            if (!was.isEmpty()) ask.add(was);
            for (String p : ask) {
                try { here.add(p); if (!pm.getApplicationInfo(p, android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS).enabled) off.add(p); }
                catch (android.content.pm.PackageManager.NameNotFoundException e) { here.remove(p); }
            }
            String now = StockState.of(was, here, off, sa.urtv.home.StockHome.known());
            FileStore f = new FileStore(c);
            if (!now.equals(trim(f.get(StockState.FILE)))) f.put(StockState.FILE, now + "\n");
        } catch (Exception ignored) { }   // the next look
    }

    static String stockReport(Context c) { lookStock(c); return StockState.reportLine(new FileStore(c).get(StockState.FILE)); }

    /** the TV had a home of its own, it was removed, and no other is there. Reads one file */
    public static boolean stockGone(Context c) { try { return StockState.gone(new FileStore(c).get(StockState.FILE)); } catch (RuntimeException e) { return false; } }

    /** R-1445: Google TV's own home on Android 12 or later, on, and the add-on that holds Home there is not: a start of the TV may take Home back. Asks Android */
    static boolean watchOpen(Context c) {
        try {
            return android.os.Build.VERSION.SDK_INT >= 31 && c.getPackageManager().getApplicationInfo(SetupEngine.LAUNCHERX, 0).enabled && !extrasBound(c) && (!sa.urtv.home.A11yHeal.listed(c) || "1".equals(trim(new FileStore(c).get(SetupEngine.UNBOUND))));
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** the start of the TV in which a press of Home reached our home last (RoleBootRule.tookStart) */
    private static final String PRESSED = "home-pressed-boot.txt";
    private static volatile boolean pressed;

    /** a press of Home (or the TV's own start of Home) came to our home. Cheap; written once a process, on a thread */
    static void homePressed(Context c) {
        if (pressed) return;
        pressed = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> { try { new FileStore(app).put(PRESSED, HomeState.boot(app) + "\n"); } catch (Exception e) { pressed = false; } }, "home-pressed").start();
    }

    private static boolean tookStart(Context app) {
        long boot = HomeState.boot(app);
        FileStore f = new FileStore(app);
        String at = trim(f.get(PRESSED));
        if (at.isEmpty()) try { f.put(PRESSED, boot + "\n"); } catch (java.io.IOException ignored) { }   // the first look of this version: the count begins at the next start of the TV
        return !pressed && sa.urtv.home.RoleBootRule.tookStart(android.os.Build.VERSION.SDK_INT, sa.urtv.home.ExtrasWords.ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(app)), opens(app),
            extrasBound(app) || sa.urtv.home.A11yHeal.listed(app), boot, at);
    }

    static String journalState(FileStore f) { String j = f.get("home-switch.json"); return j == null ? "" : field(j, "state"); }

    static String field(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^  \"" + java.util.regex.Pattern.quote(key) + "\": \"(.*)\",?$", java.util.regex.Pattern.MULTILINE).matcher(json);
        return m.find() ? m.group(1) : "";
    }

    /** the stock interface is off by us («تخلّص من واجهة المصنع» is on): the settings' row says so through the provider (read only) */
    /** 4.4 «إنقاذ تلفزيونك»: what our setup turned off (the ledger and the community list's record), one package per line, for the rescue app (ExtrasBridge, our key only) */
    public static String ledger(Context c) {
        try {
            FileStore f = new FileStore(c);
            String a = f.get("disabled-by-us.txt"), b = f.get("community-applied.txt");
            return (a == null ? "" : a) + "\n" + (b == null ? "" : b);
        } catch (RuntimeException e) { return ""; }
    }

    // ---- 4.4 (the owner's TV, step 86 B): the switch survives, and Google TV taking the role back is answered once

    private static final String TAG = "UrTVSetup";

    /** our home is what Android opens for HOME now. The HOME role is asked first: a Google TV names its own home here although Home opens ours, and our wish for it ended right after a passed trial */
    static boolean oursIsDefault(Context c) {
        if (sa.urtv.home.ExtrasWords.ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(c))) return true;
        try {
            android.content.pm.ResolveInfo ri = c.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME),
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null && c.getPackageName().equals(ri.activityInfo.packageName);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** the person's home is ours and the remote passed its trial; where Android names another home for Home (Android 8 and 9, a Google TV) the add-on is what brings ours */
    static boolean oursWanted(Context c) {
        try { return "1".equals(trim(new FileStore(c).get(SetupEngine.HOME_WANTED))) && HomeState.mayTake(c); } catch (RuntimeException e) { return false; }
    }

    /** R-1001: the end page's facts as they are now; reads files and asks Android, so never on the UI thread */
    static EndFacts endFacts(Context c) {
        return new EndFacts(oursIsDefault(c), oursWanted(c), extrasBound(c), sa.urtv.home.Extras.installed(c), sa.urtv.home.A11yHeal.listed(c), stillOff(c)).open(watchOpen(c));
    }

    /** how many of the apps we turned off are off now: our list may still name one that is back on (seen after a give-back on Android 9); one this app may not see counts as the list says */
    private static int stillOff(Context c) {
        int n = 0;
        for (String p : SetupEngine.ledgerNames(new FileStore(c).get(SetupCommunity.LEDGER))) {
            try { if (!c.getPackageManager().getApplicationInfo(p, 0).enabled) n++; } catch (android.content.pm.PackageManager.NameNotFoundException e) { n++; }
        }
        return n;
    }

    /**
     * Our home was drawn while it is the TV's default home and a switch is still «switching» (the person left the setup page, the run died): the switch
     * works, so the safety switch is disarmed here (SetupEngine.confirmDrawn); while a run is going the run decides itself.
     */
    static void confirmIfDrawn(Context c) {
        try {
            Context app = c.getApplicationContext();
            if (!SetupRecovery.pending(app) || SetupRunner.get().running() || !oursIsDefault(app) || !HomeState.mayTake(app)) return;   // 4.4: drawn is not proved: only where ours may be the home
            if (SetupEngine.confirmDrawn(new FileStore(app), new SetupDeadman(app))) android.util.Log.i(TAG, "home switch: confirmed (our home was drawn as the TV's home); safety switch off");
        } catch (Exception ignored) {
            // the home screen comes first
        }
    }

    private static volatile long reapplyTried;
    /** R-502, R-1440, R-1473: the TV took Home and it is being given back now, by the boot's look (roleAtBoot, called again 25 s and 60 s after the boot: BootRecheck) or by the home's own (reapplyIfLost): one claim for both */
    private static final sa.urtv.home.RoleBootRule.Claim ROLE = new sa.urtv.home.RoleBootRule.Claim();
    private static void claimed(Thread t) {
        try { t.start(); } catch (RuntimeException | OutOfMemoryError e) { ROLE.free(); throw e; }   // no thread to be had: the next look may try
    }

    /**
     * The person's chosen home is ours (HOME_WANTED) and the switch is done, but Android's default home is not ours any more: the TV took the role back
     * by itself. Given back ONCE over this app's own adb (the key is kept), on a background thread; a second loss is logged and left (it may be the
     * person's own choice in the TV's settings; «تراجع» or «إعداد تلفزيوني» from there). At most one try every ten minutes while adb does not answer.
     * R-737: a loss that follows a crash of ours ({@link #lostByCrash}) has one time of its own per version; when that does not bring it back, the home says the way once (RoleNotice).
     */
    public static void reapplyIfLost(Context c) {
        try {
            final Context app = c.getApplicationContext();
            final FileStore store = new FileStore(app);
            if (!"1".equals(trim(store.get(SetupEngine.HOME_WANTED))) || !HomeState.mayTake(app) || stockBackOffered(app) || SetupRecovery.pending(app) || SetupRunner.get().running() || oursIsDefault(app)) return;
            if (neverOurs(app)) return;
            if (leftToThem(app)) return;
            final boolean crash = crashTook(app), more = sa.urtv.home.RoleBootRule.crashBack(crash, trim(store.get(CRASH_BACK)), sa.urtv.home.BuildConfig.VERSION_CODE);
            final String once = trim(store.get(SetupEngine.HOME_REAPPLIED));
            if (!once.isEmpty() && !more) {
                if (reapplyTried == 0) { reapplyTried = 1; android.util.Log.i(TAG, "home role: lost again after one re-apply; left as it is"); }
                if (crash) homeLost(app);
                return;
            }
            long now = System.currentTimeMillis();
            if (now - reapplyTried < 10 * 60_000L || !ROLE.take()) return;
            if (now - reapplyTried < 10 * 60_000L || !once.equals(trim(store.get(SetupEngine.HOME_REAPPLIED)))) { ROLE.free(); return; }   // the other one had it, and was done, since we looked
            reapplyTried = now;
            claimed(new Thread(new Runnable() {
                @Override public void run() {
                    try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                        boolean ok = s.engine.reapplyHomeRole(() -> !leftToThem(app));
                        android.util.Log.i(TAG, "home role: the TV took it back; re-applied once: " + (ok ? "ours again" : "not ours"));
                        if (!ok && unanswered()) reapplyTried = 0;   // R-1778: Android had no answer just then and nothing was tried: the next look may, as after the boot's own
                        if (more && !once.equals(trim(store.get(SetupEngine.HOME_REAPPLIED)))) {   // the crash's own time was used, not the one of the person's switch
                            store.put(CRASH_BACK, sa.urtv.home.BuildConfig.VERSION_CODE + "\n");
                            store.put(SetupEngine.HOME_REAPPLIED, once);
                        }
                        if (ok && sa.urtv.home.RoleBootRule.PENDING.equals(trim(store.get(ROLE_NOTICE)))) store.put(ROLE_NOTICE, "");
                        if (!ok && !unanswered() && crash && "1".equals(trim(store.get(SetupEngine.HOME_WANTED)))) homeLost(app);
                    } catch (Exception e) {
                        android.util.Log.i(TAG, "home role: the TV took it back; re-apply waits (adb did not answer)");
                        if (crash) homeLost(app);
                    } finally {
                        ROLE.free();
                    }
                }
            }, "home-reapply"));
        } catch (RuntimeException ignored) {
            // the home screen comes first
        }
    }

    /** the version of ours whose crash cost Home and got it back once (RoleBootRule.crashBack) */
    static final String CRASH_BACK = "home-crash-back.txt";
    private static volatile boolean died;

    /**
     * R-737: our home died, and it was counted (CrashLoop). Called in the process that starts after it, once it is known; never throws, reads nothing here. Where Android 8 or 9 took Home
     * from us for it, it is given back over adb ({@link #reapplyIfLost}); where Home is still ours, or the person chose another one, nothing happens.
     */
    public static void lostByCrash(Context c) {
        try {
            died = true;
            final Context app = c.getApplicationContext();
            LOOKS.execute(() -> { try { reapplyIfLost(app); } catch (RuntimeException ignored) { } });
        } catch (RuntimeException ignored) { }
    }

    /** after a death of ours nobody's choice for Home is written in Android's own list: Android itself took it (RoleBootRule.crashTook) */
    @SuppressWarnings("deprecation")
    private static boolean crashTook(Context app) {
        if (!died || android.os.Build.VERSION.SDK_INT >= 29) return false;
        boolean chosen = false;
        java.util.List<android.content.IntentFilter> what = new java.util.ArrayList<>();
        java.util.List<android.content.ComponentName> who = new java.util.ArrayList<>();
        try { app.getPackageManager().getPreferredActivities(what, who, null); } catch (RuntimeException e) { return false; }
        for (int i = 0; i < what.size() && i < who.size(); i++) chosen |= what.get(i).hasCategory(android.content.Intent.CATEGORY_HOME) && !app.getPackageName().equals(who.get(i).getPackageName());
        return sa.urtv.home.RoleBootRule.crashTook(true, android.os.Build.VERSION.SDK_INT, chosen);
    }

    private static volatile Boolean toldWatch;

    static final String OURS_SEEN = "home-ours-boot.txt";
    /** looks after our home was left: the person may be in the TV's settings, choosing another home */
    private static final long[] LEFT_LOOKS_MS = {60_000L, 5 * 60_000L};

    /** 4.4 (R-592): another screen came over our home: who is Home is looked at once more and written down, then again a little later. The screen going off is no leaving */
    public static void homeLeft(Context c) {
        final Context app = c.getApplicationContext();
        android.os.PowerManager p = (android.os.PowerManager) app.getSystemService(Context.POWER_SERVICE);
        if (p != null && !p.isInteractive()) return;
        PROOF.left();   // here, whenever the disk hears of it
        new Thread(() -> { written(app, -1); if (android.os.Build.VERSION.SDK_INT < 30) livedNow(app); }, "home-left").start();   // R-735: an older Android can not say that a home died: one that somebody left while it worked is a good one too
        sa.urtv.home.StartApp.fineLater(app);   // R-1443
        look(app);
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        for (long ms : LEFT_LOOKS_MS) h.postDelayed(new Runnable() { @Override public void run() { later(app); } }, ms);
    }

    /** the looks one after another, in the order they were asked: what the last one wrote is this one's proof */
    private static final java.util.concurrent.ExecutorService LOOKS = java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "home-look"));

    private static final sa.urtv.home.RoleBootRule.Proof PROOF = new sa.urtv.home.RoleBootRule.Proof();

    private static void look(final Context app) {
        final int now = PROOF.look();
        LOOKS.execute(() -> { try { reapplyIfLost(app); noteOurs(app, now); } catch (RuntimeException ignored) { } });
    }

    /** written down: ours is Home now and our home is the screen in front (the proof RoleBootRule.took needs), or not */
    private static void noteOurs(Context app, int in) {
        try {
            FileStore f = new FileStore(app);
            boolean ours = oursIsDefault(app);
            if (ours) { PROOF.found(in); oursNow(f); }
            if (ours && WANTED_BEFORE.equals(trim(f.get(SetupEngine.HOME_WANTED))) && HomeState.mayTake(app)) oursChosen(app);
            if (ours && f.get(SetupEngine.HOME_WANTED) == null && HomeState.mayTake(app)) oursChosen(app);   // R-1441: a TV from 4.3.8 has no such file: a loss there was never answered
            written(app, ours ? in : -1);
        } catch (Exception ignored) { }
    }

    /** one after another, each with what is true when it writes: a late one cannot bring the proof back */
    private static synchronized void written(Context app, int in) {
        try {
            FileStore f = new FileStore(app);
            String now = sa.urtv.home.RoleBootRule.seen(HomeState.boot(app), PROOF.holds(in));
            if (!now.equals(trim(f.get(OURS_SEEN)))) f.put(OURS_SEEN, now);
        } catch (Exception ignored) { }
    }

    /** what Android named for Home when the remote's trial passed, where that was not ours (RoleBootRule.neverOurs) */
    private static final String AT_PASS = "home-at-pass.txt";

    static void passed(Context app) {
        try { new FileStore(app).put(AT_PASS, oursIsDefault(app) ? "" : opens(app)); } catch (Exception ignored) { }
    }
    /** Android names ours: from here on another name is a home somebody chose, also when it is the one of the trial's day */
    private static void oursNow(FileStore f) { try { if (!trim(f.get(AT_PASS)).isEmpty()) f.put(AT_PASS, ""); } catch (Exception ignored) { } }
    private static boolean neverOurs(Context app) { return sa.urtv.home.RoleBootRule.neverOurs(opens(app), trim(new FileStore(app).get(AT_PASS))); }

    private static String opens(Context app) {
        try {
            android.content.pm.ResolveInfo ri = app.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return ri == null || ri.activityInfo == null ? "" : ri.activityInfo.packageName;
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** who took Home from ours (RoleBootRule) */
    private static int took(Context app) {
        try {
            android.content.pm.ResolveInfo ri = app.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null || ri.activityInfo == null || "android".equals(ri.activityInfo.packageName)) return sa.urtv.home.RoleBootRule.NOBODY;   // the chooser: nobody chose yet
            boolean system = (ri.activityInfo.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
            if (system && crashTook(app)) return sa.urtv.home.RoleBootRule.TV;
            int in = PROOF.stay();
            int who = sa.urtv.home.RoleBootRule.took(ri.activityInfo.packageName, ri.activityInfo.name, app.getPackageName(), system, PROOF.holds(), PROOF.neverLeft() ? trim(new FileStore(app).get(OURS_SEEN)) : "", HomeState.boot(app),
                android.os.SystemClock.elapsedRealtime());
            if (who == sa.urtv.home.RoleBootRule.TV) PROOF.found(in);   // adb may answer only later: it counts until our home is left
            return who;
        } catch (RuntimeException e) {
            return sa.urtv.home.RoleBootRule.UNASKED;
        }
    }

    /** true: Home is not to be taken back: the person's own choice, or nobody knows. Then our wish for it ends here; in doubt our app says so in one line */
    /** on this thread, so on this give-back alone: the last leftToThem had no answer from Android: a give-back that stopped for it is no loss, and nothing is said (R-1706) */
    private static final ThreadLocal<Boolean> UNANSWERED = new ThreadLocal<>();
    private static boolean unanswered() { return Boolean.TRUE.equals(UNANSWERED.get()); }
    private static boolean leftToThem(Context app) {
        int who = took(app);
        UNANSWERED.set(who == sa.urtv.home.RoleBootRule.UNASKED);
        if (who == sa.urtv.home.RoleBootRule.UNASKED) return true;   // one failed question ended the wish for Home for good
        if (who != sa.urtv.home.RoleBootRule.PERSON && who != sa.urtv.home.RoleBootRule.DOUBT) return false;
        personTookHome(app);
        if (who == sa.urtv.home.RoleBootRule.DOUBT) homeLost(app);
        return true;
    }

    // ---- R-1440: Home was ours and is not now (HomeLost): the home's bar says it once, with one button

    private static final long LOST_WAIT_MS = 1_500;

    private static String today() { return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date()); }

    private static HomeLost lost(FileStore f) { return HomeLost.parse(f.get(HomeLost.FILE)); }
    private static synchronized void keep(FileStore f, HomeLost was, HomeLost now) { if (now != was) try { f.put(HomeLost.FILE, now.text()); } catch (java.io.IOException ignored) { } }

    public static final int NOT_LOST = 0, WAS_OURS = 1, HALF_WAY = 2;

    /** reads files, asks Android, waits for a give-back that runs: on a thread of its own. Whether there is a loss that was not said yet, and which words are its */
    public static int lookLost(Context c) {
        try {
            final Context app = c.getApplicationContext();
            android.os.SystemClock.sleep(LOST_WAIT_MS);   // the home's own look comes first: it may give Home back
            for (int i = 0; i < 40 && ROLE.held(); i++) android.os.SystemClock.sleep(500);   // the TV took it and it is being given back right now: nothing to say, perhaps
            if (SetupRunner.get().running() || SetupRecovery.pending(app)) return NOT_LOST;
            FileStore f = new FileStore(app);
            lookStock(app);
            HomeLost.Look l = new HomeLost.Look();
            l.trust = HomeState.read(app);
            l.wanted = f.get(SetupEngine.HOME_WANTED);
            l.ours = oursIsDefault(app);
            l.atStart = l.ours && tookStart(app);
            l.neverOurs = !l.ours && neverOurs(app);
            l.addon = extrasBound(app) || sa.urtv.home.A11yHeal.listed(app);
            l.who = l.ours || !l.trust.mayTake() ? sa.urtv.home.RoleBootRule.NOBODY : took(app);
            HomeLost was = lost(f), now = was.seen(HomeLost.of(l), HomeLost.about(l.trust), today());
            keep(f, was, now);
            return !now.due() ? NOT_LOST : now.halfWay() ? HALF_WAY : WAS_OURS;
        } catch (RuntimeException e) {
            return NOT_LOST;   // the home screen comes first
        }
    }

    /** it stood on the screen, or was answered; {@code no}: «لاحقاً». On a thread */
    public static void lostTold(final Context c, final boolean no) {
        final Context app = c.getApplicationContext();
        new Thread(() -> { FileStore f = new FileStore(app); HomeLost was = lost(f); keep(f, was, was.told(no)); }, "home-lost-told").start();
    }

    /** a word for the reports */
    static void lostNote(Context c, String word) { try { FileStore f = new FileStore(c); HomeLost was = lost(f); keep(f, was, was.noted(word, today())); } catch (RuntimeException ignored) { } }

    /** «تراجع», or the TV's own home taken on our bar: their answer also to this */
    static void lostByPerson(Context c) { try { FileStore f = new FileStore(c); keep(f, lost(f), lost(f).person(HomeLost.about(HomeState.read(c)), today())); } catch (RuntimeException ignored) { } }

    static String lostLine(Context c) { return lost(new FileStore(c)).reportLine(); }

    /** what {@link #homeBack} came to: ours again; the add-on brings it at the next press of Home; the add-on has to be turned on first (R-1445); the TV's own page of homes is the way; or the setup, whose trial asks the remote first */
    public static final int HERE = 0, AT_PRESS = 1, CHOOSE = 2, SETUP = 3, WATCH = 4;

    /**
     * the button «رجّع تلفزيونك»: the easiest way that is open here and asks for nothing new. Only where our home may be the TV's home (HomeTrust: the remote proved itself, or it was the home
     * before 4.4); every other state goes to the setup, whose own trial decides. Blocks: never on the UI thread
     */
    public static int homeBack(Context c) {
        final Context app = c.getApplicationContext();
        try {
            if (!HomeState.mayTake(app) || SetupRunner.get().running() || SetupRecovery.pending(app)) return SETUP;
            if (sa.urtv.home.RoleBootRule.needsWatch(android.os.Build.VERSION.SDK_INT, opens(app))) {   // R-1445: this TV takes Home back at every start: with the role alone the same would come tomorrow
                oursChosen(app);
                if (!oursIsDefault(app)) passed(app);   // Android goes on naming its own: from here the add-on's watch is what brings ours
                return extrasBound(app) ? AT_PRESS : WATCH;
            }
            if (!neverOurs(app)) {
                oursChosen(app);
                if (AdbKeys.exists(app)) try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                    boolean ok = s.engine.reapplyHomeRole(() -> true);
                    new FileStore(app).put(SetupEngine.HOME_REAPPLIED, "");   // the person's own press: the TV's next grab is answered once again
                    if (ok && oursIsDefault(app)) { android.util.Log.i(TAG, "home lost: ours again"); return HERE; }
                } catch (Exception e) {
                    android.util.Log.i(TAG, "home lost: adb did not answer");
                }
                if (!extrasBound(app)) return CHOOSE;
                passed(app);   // Android goes on naming its own: from here the add-on's watch is what brings ours, as on a TV that never named ours
                return AT_PRESS;
            }
            if (extrasBound(app)) { oursChosen(app); return AT_PRESS; }
            return SETUP;   // the add-on was turned off: the setup turns it on again
        } catch (RuntimeException e) {
            return SETUP;
        }
    }

    /** the home's next start says once that Home opens another screen, and the way back */
    static void homeLost(Context app) {
        try { FileStore f = new FileStore(app); if (trim(f.get(ROLE_NOTICE)).isEmpty()) f.put(ROLE_NOTICE, sa.urtv.home.RoleBootRule.PENDING); } catch (Exception ignored) { }
    }

    /** the person's own choice in the TV's settings, and the remote passed its trial: ours is wanted, as after a switch of the setup */
    static void oursChosen(Context app) {
        try { FileStore f = new FileStore(app); f.put(SetupEngine.HOME_WANTED, "1"); f.put(SetupEngine.HOME_REAPPLIED, ""); f.put(ROLE_NOTICE, ""); } catch (Exception e) { return; }
        tellWatchNow(app);
    }

    /** HOME_WANTED's word (not a yes) after another home was found in our place: ours is wanted again when the person puts it back */
    private static final String WANTED_BEFORE = "before";

    /** the person chose another home: our wish for the home ends here (no give-back, no watch, no notice), until they choose ours again */
    private static void personTookHome(Context app) {
        try { new FileStore(app).put(SetupEngine.HOME_WANTED, WANTED_BEFORE); } catch (Exception e) { return; }
        android.util.Log.i(TAG, "home role: the person chose another home; left as it is");
        tellWatchNow(app);
    }

    /** 4.4 (step 88): the add-on is told HOME_WANTED now, whatever it was told before (the end of a setup or an undo); quiet without it */
    static void tellWatchNow(Context c) {
        toldWatch = null;
        tellWatch(c);
    }

    /** The add-on learns whether the person's chosen home is ours (its watch then brings ours forward even without the role); once per change */
    static void tellWatch(Context c) {
        try {
            final Context app = c.getApplicationContext();
            final boolean wanted = "1".equals(trim(new FileStore(app).get(SetupEngine.HOME_WANTED))) && HomeState.mayTake(app)
                || HomeState.read(app).trialWatch();   // R-621: our home coming up in the middle of the trial said «no» here, and the watch the trial had just turned on was off again
            if (toldWatch != null && toldWatch == wanted) return;
            toldWatch = wanted;
            new Thread(new Runnable() { @Override public void run() { if (!sa.urtv.home.Extras.homeWanted(app, wanted)) toldWatch = null; } }, "watch-wanted").start();
        } catch (RuntimeException ignored) { }
    }

    /**
     * 4.4 «بدء شاشة التوقف بعد» from the screensaver's settings (NowPlayingProvider call("set_idle"), same key only): the TV's idle delay over this
     * app's own adb, because the screensaver app may not write system settings on most TVs (a user's TV said 2147483647: its screensaver off).
     * Runs on the caller's thread (the screensaver calls from its own background thread). Answers "ok", "no_link" (no kept key, adb did not
     * answer, or the TV refused), "busy" (a setup is running) or "bad" (not one of IdleSetRule.MINUTES).
     */
    public static String setIdle(Context c, String minutes) {
        long ms = IdleSetRule.ms(minutes);
        if (ms <= 0) return "bad";
        try {
            final Context app = c.getApplicationContext();
            if (SetupRunner.get().running()) return "busy";
            if (!AdbKeys.exists(app)) { android.util.Log.i(TAG, "idle: no adb key (the setup never ran here)"); return "no_link"; }
            try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                String probe = s.run(IdleSetRule.PROBE).output;
                for (String cmd : IdleSetRule.commands(ms, probe)) {
                    if (s.run(cmd).code != 0) { android.util.Log.i(TAG, "idle: the TV refused a setting"); return "no_link"; }
                }
            }
            android.util.Log.i(TAG, "idle: set over adb");
            return "ok";
        } catch (Exception e) {
            android.util.Log.i(TAG, "idle: adb did not answer");
            return "no_link";
        }
    }

    /** R-401: the boot's notice that the TV took Home back (RoleBootRule.PENDING, then TOLD; empty once the role is ours again) */
    static final String ROLE_NOTICE = "home-role-notice.txt";

    /**
     * 4.4 (R-401): at BOOT_COMPLETED, who holds HOME is read again and logged (RoleBootRule.holderWord: never an app the person installed by name), and
     * RoleBootRule decides: the role given back once over our kept adb link (no new key is ever offered: no approval wait), or the one notice for the
     * home's next start. A role found ours again clears the notice. On its own thread; never breaks the boot.
     */
    public static void roleAtBoot(Context c) {
        try {
            final Context app = c.getApplicationContext();
            final FileStore store = new FileStore(app);
            boolean wanted = "1".equals(trim(store.get(SetupEngine.HOME_WANTED))) && HomeState.mayTake(app);
            String role = sa.urtv.home.Extras.homeRole(app);
            String pkg = null, cls = null;
            try {
                android.content.pm.ResolveInfo ri = app.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
                if (ri != null && ri.activityInfo != null) { pkg = ri.activityInfo.packageName; cls = ri.activityInfo.name; }
            } catch (RuntimeException ignored) { }
            boolean ours = sa.urtv.home.ExtrasWords.ROLE_OURS.equals(role) || (sa.urtv.home.ExtrasWords.ROLE_UNKNOWN.equals(role) && app.getPackageName().equals(pkg));
            android.util.Log.i(TAG, "home role at boot: holder " + sa.urtv.home.RoleBootRule.holderWord(pkg, cls, app.getPackageName()) + ", role " + role
                + (wanted ? ", the person's home is ours" : ", the person's home is not ours"));
            String notice = trim(store.get(ROLE_NOTICE));
            if (ours) { oursNow(store); if (!notice.isEmpty()) store.put(ROLE_NOTICE, ""); if (!trim(store.get(OURS_SEEN)).startsWith(HomeState.boot(app) + " ")) noteOurs(app, -1); return; }
            boolean busy = stockBackOffered(app) || SetupRecovery.pending(app) || SetupRunner.get().running();
            if (wanted && neverOurs(app)) return;
            if (wanted && !busy && leftToThem(app)) return;
            String before = trim(store.get(SetupEngine.HOME_REAPPLIED));
            int d = sa.urtv.home.RoleBootRule.decide(wanted, false, pkg, !before.isEmpty(), notice, busy);
            if (d == sa.urtv.home.RoleBootRule.NOTICE) {
                store.put(ROLE_NOTICE, sa.urtv.home.RoleBootRule.PENDING);
                android.util.Log.i(TAG, "home role at boot: not ours; the home says so once");
                return;
            }
            if (d != sa.urtv.home.RoleBootRule.REASSERT) return;
            if (!ROLE.take()) return;   // R-502, R-1473: a late boot look while the boot's own try still runs, or the home's own look: never two at once
            if (!before.equals(trim(store.get(SetupEngine.HOME_REAPPLIED)))) { ROLE.free(); return; }   // the other one had it, and was done, since we looked
            reapplyTried = System.currentTimeMillis();   // the home's start does not try it again at once
            claimed(new Thread(new Runnable() {
                @Override public void run() {
                    try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                        boolean ok = s.engine.reapplyHomeRole(() -> !leftToThem(app));
                        android.util.Log.i(TAG, "home role at boot: given back once: " + (ok ? "ours again" : "not ours"));
                        if (!ok && unanswered()) reapplyTried = 0;   // as with no adb: the home's start looks again
                        else if (!ok && "1".equals(trim(store.get(SetupEngine.HOME_WANTED)))) store.put(ROLE_NOTICE, sa.urtv.home.RoleBootRule.PENDING);
                    } catch (Exception e) {
                        reapplyTried = 0;   // adb not up yet: the home's start tries again (reapplyIfLost)
                        android.util.Log.i(TAG, "home role at boot: not ours; adb did not answer yet");
                    } finally {
                        ROLE.free();
                    }
                }
            }, "home-role-boot"));
        } catch (Exception ignored) {
            // the boot must not be broken by this
        }
    }

    /** R-401: the home showed the notice (RoleNotice.shown): said once */
    public static void roleNoticeTold(Context c) {
        try { new FileStore(c.getApplicationContext()).put(ROLE_NOTICE, sa.urtv.home.RoleBootRule.TOLD); } catch (Exception ignored) { }
    }

    /** 4.4 the Home doctor (DockReceiver HOME_WANTED, adb only): «on» / «off» set HOME_WANTED and tell the add-on; «status» reads it. Answers yes or no. */
    public static String homeWanted(Context c, String mode) {
        try {
            final Context app = c.getApplicationContext();
            FileStore store = new FileStore(app);
            if (!"status".equals(mode)) {
                store.put(SetupEngine.HOME_WANTED, "on".equals(mode) ? "1" : "");
                toldWatch = null;
                tellWatch(app);
            }
            return "1".equals(trim(store.get(SetupEngine.HOME_WANTED))) ? "yes" : "no";
        } catch (Exception e) {
            return "no";
        }
    }

    static String trim(String s) { return s == null ? "" : s.trim(); }

    static final String FAILS_BUILD = "home-fails-build.txt";

    /**
     * 4.4 (step 88): the count of failed home switches belongs to the build that failed. After an update (another versionCode) it is cleared once, so the
     * new build's way (on Google TV the add-on and «wanted») is tried. Quiet and cheap: two small files.
     */
    static void clearOldFails(Context app) {
        try {
            FileStore store = new FileStore(app);
            String now = String.valueOf(sa.urtv.home.BuildConfig.VERSION_CODE);
            if (now.equals(trim(store.get(FAILS_BUILD)))) return;
            String had = store.get(HomeFails.FILE);
            if (had != null && !had.trim().isEmpty()) store.put(HomeFails.FILE, "");
            store.put(FAILS_BUILD, now);
        } catch (Exception ignored) {
            // the home screen comes first
        }
    }

    public static boolean factoryOff(Context c) {
        try { String f = new FileStore(c).get(SetupEngine.FACTORY); return f != null && f.startsWith("on"); }
        catch (RuntimeException e) { return false; }
    }

    /** 4.4: the home's own check after a bad boot (SetupBootReceiver.homeGuard): our home is the TV's Home and did not come up twice in a row with a crash; the home offers «رجّع الواجهة الأصلية» first */
    static final String HOME_GUARD = "home-guard.txt", STOCK_OFFER = "home-offer.txt";

    public static boolean stockBackOffered(Context c) {
        try { String f = new FileStore(c).get(STOCK_OFFER); return f != null && f.startsWith("1"); } catch (RuntimeException e) { return false; }
    }

    /**
     * #85: an app an older setup turned off, that is on the never-turn-off list since (SetupEngine.HEAL), is off on this TV. The record may be on a computer, so the app's state is
     * all there is to go by: «turned off for this person» (pm disable-user, or the TV's settings), never one the maker ships off. Only read; blocking.
     */
    public static boolean neededOff(Context c) {
        android.content.pm.PackageManager pm = c.getPackageManager();
        for (String p : SetupEngine.HEAL) {
            try { if (pm.getApplicationEnabledSetting(p) == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER) return true; }
            catch (RuntimeException notHere) { }
        }
        return false;
    }

    /** the person answered the offer (or «لاحقاً»): it goes, and the count starts again */
    public static void clearStockBackOffer(Context c) {
        try { FileStore f = new FileStore(c); f.put(STOCK_OFFER, ""); f.put(HOME_GUARD, BootGuard.fresh(System.currentTimeMillis()).text()); } catch (Exception ignored) { }
    }

    /** 4.4 review A2-F1: the person pressed the bar to take the TV's own home: our wish for the home goes too (reapplyIfLost and the add-on's watch would undo the rescue), and the add-on is told at once */
    public static void stockTaken(Context c) {
        HomeState.answered(c);
        clearStockBackOffer(c);
        lostByPerson(c);
        try { new FileStore(c).put(SetupEngine.HOME_WANTED, ""); } catch (Exception ignored) { }
        tellWatchNow(c);
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { HomeState.clear(app); } }, "home-state").start();   // 4.4: and a Home press that still reaches ours is passed on
    }

    /** Our home is in front again (MainActivity.onResume). That it came is no proof that it works: BootGuard's count ends in {@link #homeLived} */
    public static void homeUp(final Context c) { PROOF.shown(); later(c); }

    private static void later(final Context c) {
        // 4.4 QA-13: on a thread of its own (the ledger's files, the journal, the guard), one at a time; the home's return never reads them
        if (!homeUpRunning.compareAndSet(false, true)) return;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try { homeUpNow(app); } catch (RuntimeException ignored) { } finally { homeUpRunning.set(false); }
            }
        }, "setup-home-up").start();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean homeUpRunning = new java.util.concurrent.atomic.AtomicBoolean();

    private static void homeUpNow(Context c) {
        look(c.getApplicationContext());
        confirmIfDrawn(c);
        tellWatch(c);
    }

    /**
     * R-735: our home drew and lived a minute: this start of the TV is a good one and BootGuard's count begins again (the factory step's, and the home's own). Until 4.4 its return alone
     * said so, and a home that came up and died at every start never got the TV's own screen back. On a thread of its own; never throws.
     */
    public static void homeLived(Context c) {
        try {
            final Context app = c.getApplicationContext();
            new Thread(new Runnable() { @Override public void run() { livedNow(app); } }, "home-lived").start();
        } catch (RuntimeException ignored) { }
    }

    /** R-751: our home shows its first picture (CrashLoopStore.drew, once in a process): written down only where the factory interface is off and Android cannot say how a process ends */
    public static void homeDrew(Context c) {
        if (android.os.Build.VERSION.SDK_INT >= 30) return;
        try {
            final Context app = c.getApplicationContext();
            new Thread(() -> { try { if (factoryOff(app)) { FileStore f = new FileStore(app); f.put(BootGuard.DREW, BootGuard.drew(f.get(BootGuard.DREW), HomeState.boot(app)) + "\n"); } } catch (Exception ignored) { } }, "home-drew").start();
        } catch (RuntimeException ignored) { }
    }

    private static void livedNow(Context app) {
        try {
            FileStore store = new FileStore(app);
            long boot = HomeState.boot(app);
            lived(store, HOME_GUARD, boot);
            if (factoryOff(app)) lived(store, BootGuard.FILE, boot);
        } catch (Exception ignored) {
            // the home screen comes first
        }
    }

    private static void lived(FileStore store, String file, long boot) throws java.io.IOException {
        try (java.io.Closeable l = store.lock(BootGuard.LOCK, BootGuard.LOCK_MS)) {   // the rescue's process counts the start in the same file
            BootGuard.State s = BootGuard.State.parse(store.get(file));
            if (!s.up || s.failed != 0 || s.boot != boot) store.put(file, BootGuard.homeUp(s, boot).text());
        }
    }
}
