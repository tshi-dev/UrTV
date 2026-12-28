package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * For tests/home_trial_test.py (4.4, the remote's safety): the home trial against the fake TV of SetupEngineRun, with a person, a remote that can die in the ways other
 * projects reported (K1 to K8), and a run that is cut at every point: the TV's adb gone, our process killed, the power pulled. What is the rescue's own on a TV (its alarm, its
 * process, its receiver) is played here with the same rules (HomeTrust, PassRule, SetupEngine.rescueBack). One line per scenario: "<name> <what happened>".
 */
public final class HomeTrialRun {
    /** what kills the remote */
    enum Kind { FINE, K1_HELPER, K2_FILTER, K3_AFTER_HOME, K4_CHOOSER, K5_HANG, K6_MOUSE_FILTER, K7_VENDOR_APP, K8_LATER }
    enum Cut { NONE, ADB, KILL, POWER, RESCUE }

    /** the process is gone: nothing in it runs after this, no catch and no rescue of its own */
    static final class Gone extends Error { Gone() { super("gone", null, false, false); } }

    /** the state as FileStore reads it on a TV: with the clock of this start */
    static final class Disk extends SetupEngineRun.Mem {
        World w;
        Disk(HomeTrust.State s) { super(s); }
        @Override public HomeTrust trust() { return w.trust(); }
    }

    static class World extends SetupRunnerRun.Host implements HomeBook.Tv {
        final Kind kind;
        final Cut cut;
        final int cutAt;
        int points;
        long elapsed = 1_000_000, stageAt;
        int boot = 7;
        boolean ran, adb = true, stockInFront = true, helperRuns = true, afterHome, wantedTold;
        int rescues, armed, rescueCut = -1;
        String trialAlarm = "";     // the trial's alarm: the number it was set for, "" none
        String word = "";           // what the give-back's own alarm says when it comes
        final HomeBook.Tries left = new HomeBook.Tries();
        boolean retry, struck;      // the give-back's own alarm is set; the other process wrote FAILED while the setup was in the middle
        final HomeBook book;
        public long boot() { return boot; }
        public long elapsed() { return elapsed; }
        public long now() { return 1_700_000_000_000L + elapsed; }
        public int build() { return 1; }
        public String firmware() { return "fw"; }
        public boolean armTrial(int seconds, String id) { trialAlarm = id; return true; }
        public void disarmTrial() { trialAlarm = ""; }
        @Override public void disarmRecovery() { retry = false; }
        public boolean armRecovery(int seconds, String w) { retry = true; word = w; return true; }
        HomeTrial trial = new HomeTrial();
        HomeTrial.Stage last = HomeTrial.Stage.NONE;
        boolean offered = true, away, byMouse, mouseSaysNo, squaresByHand;
        long reaction = 4_000, dieAfter = -1, passedAt = -1;
        List<String> steps = new ArrayList<>(); final List<String> said = new ArrayList<>();
        SetupEngine engine;

        World(Kind k, Cut c, int at, SetupEngineRun.FakeTv tv, SetupEngineRun.Mem m) { super(tv, m); if (m instanceof Disk) ((Disk) m).w = this; book = new HomeBook(m, this); kind = k; cut = c; cutAt = at; offAtFirst = new java.util.HashSet<>(tv.off); tv.clock = () -> elapsed; }
        final java.util.Set<String> offAtFirst;

        HomeTrust trust() { return HomeTrust.read(store.get(HomeTrust.DEBT), store.get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.SAFE)).at(boot, elapsed); }

        /** every place where the world can end for the run */
        void point() {
            if (cut == Cut.NONE || points++ != cutAt) return;
            if (cut == Cut.ADB) { adb = false; return; }
            if (cut == Cut.RESCUE) { rescueNow(); return; }
            throw new Gone();
        }

        @Override SetupEngine.Shell shell() { return cmd -> { point(); if (!adb) throw new IOException("Connection reset");
            if (cmd.startsWith("pm disable-user")) { if (!steps.contains("KEYS") || trial.stage() != HomeTrial.Stage.WORKING || tv.timers.isEmpty()) offEarly++; }
            return tv.run(cmd); }; }
        int offEarly;   // apps turned off before the first squares were done, while the person is asked something, or without the TV's own timer
        /** the rescue's process ends the trial at this moment, whatever the setup is doing (it goes on, and does not know) */
        private void rescueNow() { String id = trust().owed() ? "" : HomeTrust.parse(store.get(HomeTrust.FILE)).get("id"); if ((!id.isEmpty() || trust().mayTake()) && book.fail(id, "time") == HomeBook.Due.RESCUE) { struck = true; go(); } }
        SetupEngine.Shell rescueShell() { return cmd -> { if (rescueCut-- == 0) throw new Gone(); if (!adb || oneConnection) throw new IOException("Connection refused"); return tv.run(cmd); }; }

        /** the keys reach us: decided by what kills this TV's remote. With the TV's own home in front (and its helper running) the remote is as the maker made it */
        boolean remote() {
            HomeTrust t = trust();
            boolean ours = t.mayAnswer() && tv.roleHolder.equals("sa.urtv.home");
            boolean filter = t.mayFilter() && tv.extrasBound() && KeyFilterRule(false);
            switch (kind) {
                case K1_HELPER: return helperRuns;
                case K2_FILTER: return !filter;
                case K3_AFTER_HOME: return !(ours && afterHome);
                case K5_HANG: return true;   // the remote is fine, our screens do not answer
                case K6_MOUSE_FILTER: return !(t.mayFilter() && tv.extrasBound() && KeyFilterRule(true));
                case K7_VENDOR_APP: return tv.off.equals(offAtFirst);
                case K8_LATER: return dieAfter <= 0 || elapsed < dieAfter;
                default: return true;
            }
        }

        /** what is left of the filter with a mouse connected (the add-on drops it: KeyFilterRule.now) */
        private static boolean KeyFilterRule(boolean mouse) { return sa.urtv.home.KeyFilterProbe.now(true, mouse, false); }

        void stock() { stockInFront = true; helperRuns = true; }

        /** the person and the clock */
        @Override public void sleep(int ms) {
            point();
            super.sleep(ms);
            elapsed += ms;
            HomeTrial.Stage s = trial.stage();
            if (s != last) { last = s; stageAt = elapsed; if (s != HomeTrial.Stage.NONE) steps.add(s.name()); }
            if (s == HomeTrial.Stage.ASK && byMouse) { trial.byMouse(); return; }
            if (away || kind == Kind.K5_HANG && s != HomeTrial.Stage.ASK) return;
            if (elapsed - stageAt < reaction) return;
            if (!remote()) { if (mouseSaysNo) trial.no(); return; }
            switch (s) {
                case ASK: trial.done(s); break;
                case KEYS: case KEYS_AFTER: case KEYS_LATE: trial.done(s); break;
                case HOME: case HOME_AGAIN: {
                    boolean ours = tv.home().startsWith("sa.urtv.home/") && (!tv.refuseSwitch || trust().mayWatch());
                    if (kind == Kind.K4_CHOOSER) return;   // the chooser took the window: our home never has the focus, no key comes any more
                    if (ours) { stockInFront = false; trial.homeCame(); afterHome = true; } else { stock(); trial.away(); }
                    break;
                }
                default: break;
            }
        }

        @Override public boolean trialOffered(boolean tested) { return offered; }
        @Override public String trialStart(long ms) {
            point();
            String id = book.start(ms);
            if (!id.isEmpty()) { armed++; helperRuns = kind != Kind.K1_HELPER; }   // from the switch on nobody starts the maker's helper any more
            return id;
        }
        @Override public boolean trialArm(String id, long ms) { point(); return book.extend(id, ms); }
        @Override public boolean trialNote(String id, String k, String v) { point(); return book.field(id, k, v); }
        @Override public boolean trialPass(String id) {
            point();
            if (!book.pass(id)) return false;
            if (dieAfter == 0) dieAfter = elapsed + 3_600_000;
            return true;
        }
        @Override public void trialFail(String id, String step) { if (book.fail(id, step) == HomeBook.Due.RESCUE) go(); }
        @Override public void trialNotTaken() { book.asked(); }

        @Override public void trialBack() { if (pay()) retry = false; }
        boolean oneConnection;   // «السماح» without «دائماً»: the TV knows the setup's connection only

        /** the person's word on the plain page */
        void rescue(String why) { if (book.fail("", why) == HomeBook.Due.RESCUE) go(); }

        /** Rescue.go on this TV: the state is written already */
        void go() {
            rescues++;
            store.put(SetupEngine.HOME_WANTED, "");
            if (!tv.off.contains(tv.stockPkg)) stock();
            attempt();
        }

        /** SetupRecovery.attempt: the next alarm is set before the try, and stays until the debt is paid */
        SetupEngine.Result attempt() {
            HomeTrust t = trust();
            if (!t.owed()) { retry = false; return null; }
            word = "";
            retry = left.next(store, t.get("id")) >= 0;
            tries++;
            SetupEngine.Result r = null;
            try { r = new SetupEngine(rescueShell(), store, x -> { }, dead, ms -> { }, "x").rescueBack(); } catch (IOException noAnswer) { }
            if (r != null && r.status == SetupEngine.Status.DONE && pay()) retry = false;
            return r;
        }
        int tries;
        /** HomeSwitch.pay with what Android says on this TV */
        boolean pay() {
            return HomeSwitch.pay(store, book, new HomeSwitch.Tv() {
                @Override public String home() { return tv.home(); }
                @Override public boolean on(String p) { return tv.installed.contains(p) && !tv.off.contains(p); }
            });
        }

        /** an alarm of the rescue's process: SetupRevertReceiver */
        void alarm(String id) {
            HomeBook.Due d = book.due(id);
            if (d == HomeBook.Due.RESCUE) go(); else if (d == HomeBook.Due.RECOVER) attempt();
        }
        /** the give-back's alarms until it is paid, or nothing is set any more */
        void alarms(int most) { for (int i = 0; i < most && retry; i++) { elapsed += 600_000; retry = false; alarm(word); } }

        void run() {
            ran = true;
            try {
                SetupRunner.Session s = open(0, null, x -> { });
                engine = s.engine();
                SetupRunner.Context c = new SetupRunner.Context(engine, s.shell(), store, new SetupRunner.Options(), said::add, runner, this);
                c.session = s;
                result = trial.run(c);
            } catch (IOException e) { error = true; } catch (Gone g) { gone = true; }
            passedAt = trust().state == HomeTrust.State.PASSED ? elapsed : -1;
        }
        final SetupRunner runner = new SetupRunner();
        SetupEngine.Result result;
        boolean error, gone;
        String engineSays() { return String.valueOf(store.get("home-switch.json")).replaceAll("(?s).*\"state\": \"([a-z]*)\".*", "$1"); }

        /** what comes after the run: the alarm when nobody ended the trial, or the TV's next start */
        void after() {
            if (gone && cut == Cut.POWER) restart();
            HomeTrust raw = HomeTrust.parse(store.get(HomeTrust.FILE));
            if (raw.state == HomeTrust.State.TRIAL && !trialAlarm.isEmpty()) { elapsed = Math.max(elapsed, raw.number("until") + 1_000); alarm(trialAlarm); }
            alarms(3);
            elapsed += ClearGuard.SECONDS * 1000L; tv.tick();   // the TV's own timer, when nobody took it back
        }

        /** the TV starts again: the maker's helper runs only when something opens the TV's own home */
        void restart() {
            boot++; elapsed = 60_000; afterHome = false; stockInFront = false; helperRuns = false;
            tv.timers.clear();
            trialAlarm = ""; retry = false;   // Android keeps no alarm over a restart
            if (book.due("") == HomeBook.Due.RESCUE) go(); else attempt();   // RescueBootReceiver
            homePress();
        }

        /** Android opens the home after a start, and at a press of Home */
        int homePress() {
            if (!tv.home().startsWith("sa.urtv.home/")) { stock(); return PassRule.PASS; }
            int d = PassRule.decide(true, trust(), false, !tv.off.contains(tv.stockPkg), false);
            if (d == PassRule.PASS) stock(); else { stockInFront = false; afterHome = d == PassRule.SHOW; }
            return d;
        }

        /** how this TV ended, and whether its remote works there now and after two more starts: "stock", "pass" (ours still holds Home and passes it on), "ours" */
        String end() {
            String e = "";
            for (int i = 0; i < 3; i++) {
                if (i > 0) restart();
                boolean oursHolds = tv.home().startsWith("sa.urtv.home/");
                homePress();
                boolean quiet = trust().mayTake() || !trust().mayWatch() && !trust().mayFilter() && !"1".equals(String.valueOf(store.get(SetupEngine.HOME_WANTED)).trim());
                String one = !remote() ? "DEAD" : !trust().mayTake() && !tv.off.equals(offAtFirst) ? "APPS_OFF" : !quiet ? "NOT_QUIET" : trust().mayTake() ? "ours" : !stockInFront ? "NO_HOME" : oursHolds ? "pass" : "stock";
                if (i == 0) e = one; else if (!one.equals(e)) e += ">" + one;
            }
            return e;
        }
    }

    /** R-621, a maker's home that opens itself a moment after every press of Home, over ours: only the add-on's watch brings ours back, and the trial's page with it. {@code stubborn}: it wins over the watch too */
    static final class Maker extends World {
        final boolean stubborn; boolean over; HomeTrial.Stage was = HomeTrial.Stage.NONE;
        Maker(SetupEngineRun.FakeTv tv, boolean stubborn) { super(Kind.FINE, Cut.NONE, 0, tv, new Disk(HomeTrust.State.NONE)); this.stubborn = stubborn; }
        @Override public void sleep(int ms) {
            HomeTrial.Stage s = trial.stage();
            if (HomeTrial.home(s) && s != was) { over = false; trial.back(); trial.pageBack(); }   // the page is there again and asks for Home
            was = s;
            if (over) reaction = Long.MAX_VALUE;   // nobody can do the squares of a page that is not there
            super.sleep(ms);
            reaction = 4_000;
            if (HomeTrial.home(s) && afterHome && !over && elapsed - stageAt >= reaction) {
                afterHome = false;
                over = stubborn || !trust().mayWatch();
                trial.homeLeft();
                if (!over) { trial.homeCame(); trial.back(); trial.pageBack(); }
            }
        }
    }

    /**
     * R-1033 (fake Android 12): «ريموتي ما يشتغل», the TV's own home is opened, and our home, the setup's page and the trial's page come over it, so it was «not seen» and Home stayed with
     * ours; «السماح» without «دائماً»: no other connection could put it right. {@code covers}: how many looks find our page there although nobody asks for it any more (it was on its way)
     */
    static final class Covered extends World {
        int covers, starts, ended; boolean askedBack, cutNow;
        Covered(SetupEngineRun.FakeTv tv, int covers) { super(Kind.FINE, Cut.NONE, 0, tv, new Disk(HomeTrust.State.NONE)); this.covers = covers; oneConnection = true; }
        private boolean giving() { return trust().state == HomeTrust.State.FAILED; }
        @Override SetupEngine.Shell shell() {
            final SetupEngine.Shell to = super.shell();
            return cmd -> {
                if (giving() && cutNow) throw new IOException("Connection reset");
                if (giving() && cmd.equals("pm enable " + tv.stockPkg) && !tv.off.contains(tv.stockPkg)) ended++;   // Android ends the TV's own home, which is in front
                if (giving() && cmd.startsWith("am start -a android.intent.action.MAIN -c android.intent.category.HOME")) starts++;
                if (giving() && cmd.startsWith("dumpsys activity activities")) {
                    askedBack |= runner.takeReopen(store);   // our home was in front for a moment: does it open the setup's page again?
                    if (askedBack || trial.live() || covers-- > 0) return new AdbClient.Result("  mResumedActivity: ActivityRecord{abc u0 sa.urtv.home/.setup.TrialActivity t5}\n", 0);
                }
                return to.run(cmd);
            };
        }
        @Override boolean remote() { return trial.stage() != HomeTrial.Stage.KEYS_AFTER && super.remote(); }
    }

    static World world(Kind k, Cut c, int at) {
        SetupEngineRun.FakeTv tv = SetupEngineRun.tv();
        tv.roleHolder = tv.stockPkg;
        if (k == Kind.K2_FILTER || k == Kind.K6_MOUSE_FILTER) tv.refuseSwitch = true;   // where the add-on (and so its filter) is part of the way
        World w = new World(k, c, at, tv, new Disk(HomeTrust.State.NONE));
        if (k == Kind.K8_LATER) w.dieAfter = 0;
        return w;
    }

    static void line(String s) { System.out.println(s); }
    static java.util.TreeMap<String, Integer> tally(java.util.function.Function<Integer, World> make, int points) {
        java.util.TreeMap<String, Integer> t = new java.util.TreeMap<>();
        for (int at = 0; at < points; at++) {
            World w = make.apply(at);
            w.run(); w.after();
            String e = w.end();
            if (w.struck && e.contains("ours")) e = "OURS_AFTER_FAILED";
            t.merge(e, 1, Integer::sum);
        }
        return t;
    }

    static World switched(HomeTrust.State s) {
        SetupEngineRun.FakeTv tv = SetupEngineRun.tv(); tv.roleHolder = "sa.urtv.home";
        World w = new World(Kind.FINE, Cut.NONE, 0, tv, new Disk(s));
        w.store.put("home-switch.json", "{\n  \"state\": \"done\",\n  \"stock\": \"" + tv.stockPkg + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + tv.stockPkg + "\"\n}\n");
        return w;
    }
    static String covered(int covers, boolean cut) {
        SetupEngineRun.FakeTv tv = SetupEngineRun.tv(); tv.roleHolder = tv.stockPkg;
        Covered w = new Covered(tv, covers); w.mouseSaysNo = true; w.cutNow = cut;
        w.run();
        String page = " page=" + w.runner.takeReopen(w.store) + " live=" + w.trial.live() + " next=" + (w.trial.takeHand() && w.trial.live());   // a trial after it has its page
        if (cut) return "error=" + w.error + page;
        return w.result.status + " " + w.trust().get("why") + " role=" + (tv.roleHolder.equals(tv.stockPkg) ? "stock" : tv.roleHolder) + " owed=" + w.trust().owed() + " starts=" + w.starts + " ended=" + w.ended + page;
    }
    static boolean oursHolds(World w) { return w.tv.home().startsWith("sa.urtv.home/"); }

    /** what Codex's review of the first round asked for: one writer, late words, the rescue killed, a debt that stays, a pick by hand */
    static void more() {
        line("COVERED " + covered(0, false) + " / " + covered(2, false) + " / " + covered(9, false) + " / " + covered(0, true));
        // an alarm of a trial that passed, and of an older one while a new one lives
        World p = world(Kind.FINE, Cut.NONE, 0); p.run();
        String passed = p.trust().get("id"), before = p.store.get(HomeTrust.FILE); int cmds = p.tv.log.size();
        p.alarm(passed); p.elapsed += 3_600_000; p.alarm(passed); p.alarm("");
        line("LATE_ALARM same=" + before.equals(p.store.get(HomeTrust.FILE)) + " commands=" + (p.tv.log.size() - cmds) + " " + p.end());
        World o = world(Kind.FINE, Cut.NONE, 0);
        String a = o.book.start(60_000); o.book.fail(a, "person"); boolean refused = o.book.start(60_000).isEmpty(); o.book.paid(o.trust().get("id")); String b = o.book.start(60_000);
        o.alarm(a);
        line("OLD_ALARM whileOwed=" + (refused ? "refused" : "started") + " differ=" + !a.equals(b) + " live=" + o.trust().live(b) + " oldPass=" + o.book.pass(a) + " oldExtend=" + o.book.extend(a, 60_000) + " oldFail=" + (o.book.fail(a, "x") != HomeBook.Due.NOTHING) + " pass=" + o.book.pass(b) + " again=" + o.book.pass(b) + " " + o.trust().state);
        World f = world(Kind.FINE, Cut.NONE, 0);
        String c = f.book.start(60_000); f.elapsed += 70_000;
        line("TIME_OUT extend=" + f.book.extend(c, 60_000) + " pass=" + f.book.pass(c) + " due=" + f.book.due(c) + " extendFailed=" + f.book.extend(c, 60_000) + " " + f.trust().state + " owed=" + f.trust().owed() + " alarm=" + f.retry);
        // the rescue's process is ended at each of its own commands; only the alarm that was set before is left
        java.util.TreeMap<String, Integer> t = new java.util.TreeMap<>();
        int points = 0;
        for (int at = 0; at < 60; at++) {
            World w = switched(HomeTrust.State.PASSED); w.rescueCut = at;
            boolean killed = false;
            try { w.rescue("person"); } catch (Gone g) { killed = true; }
            if (!killed) break;
            points++;
            t.merge((w.retry ? "" : "NO_ALARM ") + (w.trust().owed() ? "" : "NOT_OWED "), 1, Integer::sum);
            w.rescueCut = -1; w.alarms(3);
            t.merge(w.end() + (w.trust().owed() ? "_owed" : ""), 1, Integer::sum);
        }
        line("RESCUE_KILLED " + t.toString().replace(" ", "") + " points=" + (points > 8));
        // the rescue in the other process during the switch of an Android 9 TV, where the last command alone gives Home
        World nine = world(Kind.FINE, Cut.KILL, Integer.MAX_VALUE); nine.tv.sdk = "28"; nine.run();
        line("RESCUE_ANDROID9 " + tally(at -> { World w = world(Kind.FINE, Cut.RESCUE, at); w.tv.sdk = "28"; return w; }, nine.points).toString().replace(" ", ""));
        // the person says the remote is dead while the home gives itself Home back (Android 9: the last command alone does it)
        java.util.TreeMap<String, Integer> back = new java.util.TreeMap<>();
        for (int at = 0; at < 4; at++) {
            World w = switched(HomeTrust.State.PASSED); w.tv.sdk = "28"; w.tv.roleHolder = w.tv.stockPkg;
            World r = new World(Kind.FINE, Cut.RESCUE, at, w.tv, w.store);
            String how;
            try { how = String.valueOf(r.open(0, null, x -> { }).engine().reapplyHomeRole(() -> true)); } catch (IOException e) { how = "io"; }
            back.merge(r.struck + "," + (oursHolds(r) ? "ours" : "stock"), 1, Integer::sum);
        }
        line("REAPPLY_STRUCK " + back.toString().replace(" ", ""));
        // an app that does not come on again: the debt stays, Home is moved once, the tries end at the cap; and paid when it comes on, or is gone from the TV
        for (String how : new String[] {"stuck", "comes", "gone"}) {
            World w = switched(HomeTrust.State.PASSED);
            w.store.put("disabled-by-us.txt", "com.vendor.a\ncom.vendor.keys\n"); w.tv.installed.add("com.vendor.a"); w.tv.installed.add("com.vendor.keys"); w.tv.off.add("com.vendor.a"); w.tv.off.add("com.vendor.keys"); w.tv.stuck.add("com.vendor.keys");
            w.rescue("person");
            boolean owed = w.trust().owed() && w.retry && String.valueOf(w.store.get("disabled-by-us.txt")).equals("com.vendor.keys\n");
            if (how.equals("comes")) w.tv.stuck.clear();
            if (how.equals("gone")) { w.tv.installed.remove("com.vendor.keys"); w.tv.off.remove("com.vendor.keys"); }
            w.alarms(100);
            line("DEBT_" + how + " after1=" + owed + " tries=" + w.tries + " owed=" + w.trust().owed() + " alarm=" + w.retry + " moves=" + w.tv.count("cmd role add") + " " + w.end());
        }
        // the TV's own home is on but does not open: ours stays the home, the debt too; it opens later: given back
        World n = switched(HomeTrust.State.PASSED); n.tv.stockNeverShows = true; n.tv.top = "com.example/.Other"; n.rescue("person");
        String first = oursHolds(n) + "," + n.trust().owed() + "," + n.retry + "," + n.engineSays();
        n.tv.stockNeverShows = false; n.alarms(2);
        line("STOCK_SHUT ours,owed,alarm,journal=" + first + " later=" + n.end() + " journal=" + n.engineSays());
        // a home the person chose after a failed trial is not moved by a late try
        World h = switched(HomeTrust.State.PASSED); h.adb = false; h.rescue("person"); h.tv.installed.add("com.other.home"); h.tv.roleHolder = "com.other.home"; h.adb = true; h.alarms(3);
        line("PERSONS_HOME " + h.tv.roleHolder + " owed=" + h.trust().owed());
        // 4.3.x with the TV's own home off and adb off: updated to 4.4 it goes on; the remote dies later: never without a home, and all is given back when adb answers
        World u = switched(HomeTrust.first(true, HomeTrust.Holder.OURS, "done").state); u.tv.off.add(u.tv.stockPkg); u.adb = false;
        u.store.put("disabled-by-us.txt", u.tv.stockPkg + "\n");
        String up = u.trust().state + "," + (u.homePress() == PassRule.SHOW) + "," + u.end();
        u.rescue("person");
        int door = u.homePress();
        String dead = u.trust().state + "," + (door == PassRule.PAGE) + "," + oursHolds(u) + "," + u.retry;
        u.adb = true; u.alarms(3);
        line("OLD_STOCK_OFF update=" + up + " dead=" + dead + " adb=" + u.end() + " off=" + u.tv.off.contains(u.tv.stockPkg));
        // a model of the block list where ours was the home before: nothing is moved, in a setup too
        World k = switched(HomeTrust.State.EXISTING); k.tv.props.put("ro.CVT_EN_COMMON_HOME_INTENT", "1");
        String kj = k.store.get("home-switch.json");
        try { SetupEngine.Result r = k.open(0, null, x -> { }).engine().home(); line("BLOCKED " + r.status + " " + r.message.equals(HomeKeep.OURS_STAYS) + " moves=" + (k.tv.count("cmd role add") + k.tv.count("cmd package set-home") + k.tv.count("pm ")- k.tv.count("pm list")) + " journal=" + kj.equals(k.store.get("home-switch.json")) + " " + k.end()); } catch (IOException e) { line("BLOCKED error"); }
        // ours picked by hand in the TV's settings, on a TV that never tried its remote
        for (Kind kind : new Kind[] {Kind.FINE, Kind.K1_HELPER, Kind.K3_AFTER_HOME}) for (String who : kind == Kind.FINE ? new String[] {"does", "ignores", "mouse"} : new String[] {"does"}) {
            World w = world(kind, Cut.NONE, 0); w.tv.roleHolder = "sa.urtv.home"; w.away = who.equals("ignores"); w.byMouse = who.equals("mouse");
            int d = w.homePress();
            boolean opened = w.trial.takeHand(), ok = w.trial.runByHand(w);
            w.after();
            line("HAND_" + kind + "_" + who + " ask=" + (d == PassRule.ASK && opened) + " " + ok + " " + w.trust().state + " again=" + (PassRule.decide(true, w.trust(), false, true, false) == PassRule.ASK) + " " + w.end());
        }
    }

    /** a command over the add-on is given up on (its process ends too), another process gives the TV back, and the command lands after all */
    static void late() throws java.io.IOException {
        final long[] clock = {1_000_000};
        SetupEngineRun.Mem m = new SetupEngineRun.Mem() { @Override public long clock() { return clock[0]; } };
        final SetupEngineRun.FakeTv tv = SetupEngineRun.tv();
        SetupEngine.Sleeper nap = ms -> clock[0] += ms;
        SetupEngine first = new SetupEngine(c -> { if (c.equals(HomeSwitch.US_ROLE)) throw new java.io.IOException("no answer in time"); return tv.run(c); }, m, x -> { }, new SetupEngineRun.Dead(), nap, "t");
        first.landsMs = HomeSwitch.LANDS_LATE_MS;
        String stock = first.resolveHome(), said = "";
        try { new HomeSwitch(first, m).give(new HomeSwitch.Seen(m.trust(), stock), false); } catch (java.io.IOException e) { said = e.getMessage(); }
        SetupEngine other = new SetupEngine(tv, m, x -> { }, new SetupEngineRun.Dead(), nap, "t");          // the rescue: another process, another way in
        HomeSwitch rescue = new HomeSwitch(other, m);
        boolean early = rescue.back(new HomeSwitch.Seen(m.trust(), other.resolveHome()), stock, "", false);
        String mark = m.get(HomeSwitch.GIVING);
        tv.run(HomeSwitch.US_ROLE); tv.run(HomeSwitch.US_HOME);          // now it lands
        boolean ours = other.resolveHome().startsWith(SetupEngine.SELF + "/");
        clock[0] += HomeSwitch.LANDS_LATE_MS;
        boolean over = rescue.back(new HomeSwitch.Seen(m.trust(), other.resolveHome()), stock, "", false);
        line("LATECMD said=" + said.equals("no answer in time") + " early=" + early + " marked=" + mark.startsWith("1 ") + " landed=" + ours + " over=" + over + " stock=" + other.resolveHome().equals(stock) + " mark=[" + m.get(HomeSwitch.GIVING) + "]");
        // the look before the command takes 100 s: the mark's time must run from the last, quick look; a TV that is always that slow gets no command at all
        for (int slow : new int[] {1, 99}) {
            final long[] at = {1_000_000}, sentAt = {-1};
            final int[] looks = {slow};
            SetupEngineRun.Mem sm = new SetupEngineRun.Mem() { @Override public long clock() { return at[0]; } };
            final SetupEngineRun.FakeTv stv = SetupEngineRun.tv();
            final boolean[] on = {false};
            SetupEngine se = new SetupEngine(c -> {
                if (c.equals(HomeSwitch.US_ROLE)) { sentAt[0] = at[0]; throw new java.io.IOException("no answer in time"); }
                if (on[0] && looks[0]-- > 0) at[0] += 100_000;
                return stv.run(c);
            }, sm, x -> { }, new SetupEngineRun.Dead(), ms -> at[0] += ms, "t");
            se.landsMs = HomeSwitch.LANDS_LATE_MS;
            String held = se.resolveHome(), how;
            on[0] = true;
            try { how = String.valueOf(new HomeSwitch(se, sm).give(new HomeSwitch.Seen(sm.trust(), held), false)); } catch (java.io.IOException e) { how = "cut"; }
            line("SLOWLOOK " + slow + " " + how + " sent=" + (sentAt[0] >= 0) + " covered=" + (sentAt[0] >= 0 && !HomeSwitch.settled(sm.get(HomeSwitch.GIVING), sentAt[0] + 130_000 + 120_000)) + " mark=" + String.valueOf(sm.get(HomeSwitch.GIVING)).startsWith("1"));
        }
        line("SETTLED " + HomeSwitch.settled("1\n", 5) + " " + HomeSwitch.settled("1 1000\n", 999) + " " + HomeSwitch.settled("1 1000\n", 1000) + " " + HomeSwitch.settled("1 9000000\n", 5) + " " + HomeSwitch.settled("1 x", 5));
        line("PAIRLATE " + sa.urtv.home.ExtrasWords.pairLate(0, 900_000) + " " + sa.urtv.home.ExtrasWords.pairLate(100, 130_099) + " " + sa.urtv.home.ExtrasWords.pairLate(100, 130_100));
    }

    public static void main(String[] args) {
        HomeKeep.tested = SetupLists.TESTED_TVS;
        SetupEngine.KEEP_STOCK_ON = true;
        try { late(); } catch (java.io.IOException e) { line("LATECMD " + e); }
        // a TV that is fine
        World f = world(Kind.FINE, Cut.NONE, 0);
        f.run(); f.after();
        line("HEALTHY " + f.result.status + " " + f.result.message.equals(HomeTrial.PASSED) + " steps=" + String.join(",", f.steps) + " end=" + f.end() + " journal=" + f.engine.journal("state") + " wanted=" + f.store.get(SetupEngine.HOME_WANTED)
            + " sentKeys=" + f.tv.count("input keyevent") + " off=" + f.tv.count("pm disable-user") + " early=" + f.offEarly + " timer=" + f.tv.backFile() + " disarmed=" + (f.dead.disarmed > 0));
        World g = world(Kind.FINE, Cut.NONE, 0); g.tv.refuseSwitch = true;   // a Google TV: Home opens its own home until the add-on's watch is on
        g.run(); g.after();
        line("GOOGLE " + g.result.status + " steps=" + String.join(",", g.steps) + " extras=" + g.tv.installed.contains("sa.urtv.extras") + " told=" + g.wanted + " end=" + g.trust().state);
        World na = world(Kind.FINE, Cut.NONE, 0); na.tv.refuseSwitch = true; na.tv.refuseBinds = 99;   // R-1000: the same TV, and it never starts the add-on
        na.run(); na.after();
        line("NOADDON " + na.result.status + " " + na.result.message.equals(HomeTrial.NO_ADDON) + " " + na.end());
        for (boolean stubborn : new boolean[] {false, true}) {
            SetupEngineRun.FakeTv tv = SetupEngineRun.tv(); tv.roleHolder = tv.stockPkg;
            World mk = new Maker(tv, stubborn); mk.run(); mk.after();
            line((stubborn ? "MAKER_STUBBORN " : "MAKER ") + mk.result.status + " steps=" + String.join(",", mk.steps) + " told=" + mk.wanted + " why=" + mk.trust().get("why") + " " + mk.end());
        }
        SetupEngineRun.FakeTv ht = SetupEngineRun.tv(); ht.roleHolder = "sa.urtv.home";   // chosen by hand: there is no adb to turn the watch on with, so it is not passed
        World mh = new Maker(ht, false); mh.homePress(); mh.trial.takeHand();
        line("MAKER_HAND " + mh.trial.runByHand(mh) + " " + mh.trust().get("why"));
        // the page is in front: our home losing the keys to it is no loss, and a slow person is not sent to Home again
        World pg = new World(Kind.FINE, Cut.NONE, 0, SetupEngineRun.tv(), new Disk(HomeTrust.State.NONE)) { @Override public void sleep(int ms) { super.sleep(ms); if (trial.stage() == HomeTrial.Stage.KEYS_AFTER && elapsed - stageAt == 1_000) { trial.homeLeft(); trial.back(); trial.pageBack(); trial.homeLeft(); } } };
        pg.tv.roleHolder = pg.tv.stockPkg; pg.reaction = 60_000; pg.run(); pg.after();
        line("PAGE_BACK " + pg.result.status + " steps=" + String.join(",", pg.steps));
        World slow = world(Kind.FINE, Cut.NONE, 0); slow.reaction = 110_000; slow.run(); slow.after();
        line("SLOW " + slow.result.status + " " + slow.end());
        World more = world(Kind.FINE, Cut.NONE, 0) ; more.reaction = 170_000;
        final World mo = more;
        World m2 = new World(Kind.FINE, Cut.NONE, 0, mo.tv, mo.store) { @Override public void sleep(int ms) { super.sleep(ms); if (trial.stage() == HomeTrial.Stage.KEYS && elapsed - stageAt > 60_000) trial.more(); if (trial.stage() == HomeTrial.Stage.HOME) reaction = 5_000; } };
        m2.reaction = 170_000; m2.run(); m2.after();
        line("MORE " + m2.result.status + " again=" + m2.trial.more() + " " + m2.end());
        World away = world(Kind.FINE, Cut.NONE, 0); away.away = true; away.run(); away.after();
        line("AWAY " + away.result.status + " " + away.result.message.equals(HomeTrial.NOT_STARTED) + " armed=" + away.armed + " changes=" + away.tv.count("cmd role add") + " " + away.trust().state + " " + away.end());
        World mouse = world(Kind.FINE, Cut.NONE, 0); mouse.byMouse = true; mouse.run(); mouse.after();
        line("MOUSE " + mouse.result.status + " " + mouse.result.message.equals(HomeTrial.BY_MOUSE) + " armed=" + mouse.armed + " changes=" + mouse.tv.count("cmd role add") + " " + mouse.end());
        World no = world(Kind.FINE, Cut.NONE, 0); no.offered = false; no.run(); no.after();
        line("UNKNOWN " + no.result.status + " " + no.result.message.equals(HomeTrial.NOT_OFFERED) + " armed=" + no.armed + " changes=" + no.tv.count("cmd role add") + " " + no.end());
        World ns = world(Kind.FINE, Cut.NONE, 0); ns.tv.stockNeverShows = true; ns.tv.top = "com.example/.Other"; ns.run(); ns.after();
        line("NOSTOCK " + ns.result.status + " " + ns.result.message.equals(HomeTrial.NO_STOCK) + " armed=" + ns.armed + " changes=" + ns.tv.count("cmd role add"));
        World keep = world(Kind.FINE, Cut.NONE, 0); keep.tv.props.put("ro.CVT_EN_COMMON_HOME_INTENT", "1"); keep.run();
        line("KEEPS " + keep.result.status + " " + keep.result.message.equals(HomeKeep.LINE) + " armed=" + keep.armed + " changes=" + keep.tv.count("cmd role add"));
        // R-1034: the TCL Percee OTT box (Android 8.0) is off home-keep.txt: tried like any TV; a remote that dies there on our home, at once, at Home or later: TCL's home by itself
        StringBuilder pc = new StringBuilder("PERCEE");
        for (Kind k : new Kind[] {Kind.FINE, Kind.K1_HELPER, Kind.K3_AFTER_HOME, Kind.K5_HANG}) {
            World p = world(k, Cut.NONE, 0); p.tv.sdk = "26"; p.tv.device = "tcl_eu"; p.tv.buildId = "OTT1.180130.001"; p.run(); p.after();
            pc.append(' ').append(k).append('=').append(p.result.status).append(',').append(p.armed > 0 ? "tried" : "never").append(',').append(p.end());
        }
        line(pc.toString());
        // a failed trial, then a new one that is fine
        World again = world(Kind.FINE, Cut.POWER, 60); again.run(); again.after(); String e1 = again.end();
        World second = new World(Kind.FINE, Cut.NONE, 0, again.tv, again.store); second.boot = again.boot; second.run(); second.after();
        line("AGAIN " + e1 + " " + second.result.status + " " + second.end());

        // each way a remote dies: nothing more happens, the person says so with a mouse, adb is gone, our process is killed, the power is pulled, at every point of the run
        for (Kind k : Kind.values()) {
            World n = world(k, Cut.NONE, 0);
            n.run(); n.after();
            StringBuilder b = new StringBuilder(k.name()).append(" alone=").append(k == Kind.K8_LATER ? "later" : n.end());
            World byHand = world(k, Cut.NONE, 0); byHand.mouseSaysNo = true; byHand.run(); byHand.after();
            b.append(" mouse=").append(k == Kind.K8_LATER ? "later" : byHand.end());
            World count = world(k, Cut.KILL, Integer.MAX_VALUE); count.run();
            for (Cut c : new Cut[] {Cut.ADB, Cut.KILL, Cut.POWER, Cut.RESCUE}) b.append(' ').append(c.name().toLowerCase()).append('=').append(tally(at -> { World w = world(k, c, at); if (k == Kind.K8_LATER) w.dieAfter = -1; return w; }, count.points).toString().replace(" ", ""));
            line(b.append(" points=").append(count.points).append(" vendorOff=").append(n.tv.count("pm disable-user")).append(" early=").append(n.offEarly).toString());
        }
        // K7: a remote that needs one of the extra apps: the first trial gives all of them back, the next one leaves them on, and passes
        World v1 = world(Kind.K7_VENDOR_APP, Cut.NONE, 0); v1.run(); v1.after(); String ve = v1.end();
        World v2 = new World(Kind.K7_VENDOR_APP, Cut.NONE, 0, v1.tv, v1.store); v2.boot = v1.boot; v2.elapsed = v1.elapsed; int offs = v1.tv.count("pm disable-user"); v2.run(); v2.after();
        line("NEEDS_APP " + ve + " " + v2.result.status + " more=" + (v1.tv.count("pm disable-user") - offs) + " " + v2.end());
        // it passed, and the adb was gone before the timer was taken back: the apps are on again, and the next setup makes the list say what is really off
        World cutAt = world(Kind.FINE, Cut.ADB, 0); boolean seen = false; String how = "";
        for (int at = 0; at < 400 && !seen; at++) {
            cutAt = world(Kind.FINE, Cut.ADB, at); cutAt.run();
            seen = cutAt.trust().state == HomeTrust.State.PASSED && !cutAt.tv.backFile().isEmpty() && cutAt.tv.count("pm disable-user") == 17;
        }
        cutAt.after(); cutAt.adb = true;
        int offNow = cutAt.tv.off.size() - cutAt.offAtFirst.size(), more7 = cutAt.tv.count("pm disable-user"), listed = SetupEngine.ledgerNames(cutAt.store.get("disabled-by-us.txt")).size();
        try {
            SetupRunner.Session s = cutAt.open(0, null, x -> { });
            SetupRunner.Context c = new SetupRunner.Context(s.engine(), s.shell(), cutAt.store, new SetupRunner.Options(), x -> { }, new SetupRunner(), cutAt);
            for (SetupRunner.Def d : SetupRunner.fullPlan()) if (d.id.equals("safe") || d.id.equals("community")) how += d.body.run(c).status + ",";
        } catch (Exception e) { how += e; }
        line("PASS_CUT seen=" + seen + " off=" + offNow + " listed=" + listed + " then=" + how + SetupEngine.ledgerNames(cutAt.store.get("disabled-by-us.txt")).size() + " more=" + (cutAt.tv.count("pm disable-user") - more7) + " mark=" + String.valueOf(cutAt.store.get(SetupRunner.CLEARED)).trim().replace("\n", "/") + " file=[" + cutAt.tv.backFile() + "]");
        // the TV takes no timer: nothing goes off, the rest goes on
        World nt = world(Kind.FINE, Cut.NONE, 0); nt.tv.noTimer = true; nt.run(); nt.after();
        line("NO_TIMER " + nt.result.status + " off=" + nt.tv.count("pm disable-user") + " " + nt.end());
        // a list that failed is not «done»: the next setup does not say it is off. The one that was done is not touched again
        World half = world(Kind.FINE, Cut.NONE, 0); half.tv.noTimer = true; half.run();
        String halfMark = String.valueOf(half.store.get(SetupRunner.CLEARED)).trim().replace("\n", "/"), halfSaid = "";
        try {
            SetupRunner.Session s = half.open(0, null, x -> { });
            SetupRunner.Context c = new SetupRunner.Context(s.engine(), s.shell(), half.store, new SetupRunner.Options(), x -> { }, new SetupRunner(), half);
            for (SetupRunner.Def d : SetupRunner.fullPlan()) if (d.id.equals("safe")) halfSaid = String.valueOf(d.body.run(c).message.equals(SetupRunner.STILL_OFF));
        } catch (Exception e) { halfSaid += e; }
        line("HALF mark=" + halfMark + " saidOff=" + halfSaid);
        // adb goes in the middle of the first list: the person is told to keep «تصحيح USB» on
        int told = 0, owed = 0;
        for (int at = 0; at < 400; at++) {
            World w = world(Kind.FINE, Cut.ADB, at); w.run();
            int offs2 = w.tv.count("pm disable-user");
            if (offs2 > 0 && offs2 < 17 && w.trust().state == HomeTrust.State.FAILED) { owed++; if (w.said.contains(SetupRunner.KEEP_USB)) told++; }
        }
        line("OWED " + (owed > 0 && told == owed) + " " + owed + "/" + told);
        World once = world(Kind.K7_VENDOR_APP, Cut.NONE, 0); once.oneConnection = true; once.run();
        line("ONCE " + once.trust().state + " owed=" + once.trust().owed() + " alarm=" + once.retry + " off=" + (once.tv.off.size() - once.offAtFirst.size()));
        // R-620: adb goes for good in the trial, the person gives the TV its own home back in the TV's settings: paid, and the switch's record is closed with it
        int open = 0, closed = 0;
        for (int at = 0; at < 400; at += 7) {
            World hand = world(Kind.FINE, Cut.ADB, at); hand.run();
            if (!hand.trust().owed() || !hand.engineSays().equals("switching")) continue;
            open++;
            hand.tv.roleHolder = hand.tv.stockPkg; hand.tv.off.clear(); hand.tv.off.addAll(hand.offAtFirst); hand.store.put(HomeSwitch.GIVING, "");
            if (hand.pay() && !hand.trust().owed() && hand.engineSays().equals("restored")) closed++;
        }
        line("HAND " + (open > 0 && open == closed) + " " + open + "/" + closed);
        // K8: the remote dies an hour after the trial passed. Nothing sees that by itself: the person's mouse, or pulling the plug three times and then the page's button
        World late = world(Kind.K8_LATER, Cut.NONE, 0); late.run(); late.after(); late.elapsed += 7_200_000;
        String before = late.remote() ? "alive" : "dead";
        ShortStarts st = new ShortStarts(late.boot, 0); int starts = 0;
        while (!st.held(-1) && starts < 9) { starts++; late.boot++; st = ShortStarts.at(st, -1, late.boot); }
        int door = PassRule.decide(true, late.trust(), st.held(-1), true, false);
        late.rescue("person");
        line("LATE " + before + " held_after=" + starts + " page=" + (door == PassRule.HELD) + " then=" + late.trust().state + " home=" + late.tv.home().startsWith(late.tv.stockPkg) + " front=" + late.stockInFront);
        World lateCut = world(Kind.K8_LATER, Cut.NONE, 0); lateCut.run(); lateCut.after(); lateCut.adb = false; lateCut.rescue("person");
        line("LATECUT " + lateCut.trust().state + " holds=" + lateCut.tv.home().startsWith("sa.urtv.home/") + " press=" + (lateCut.homePress() == PassRule.PASS) + " front=" + lateCut.stockInFront);

        // an update of a TV where ours was the home: nothing is switched, tested or asked
        for (String from : new String[] {"4.3.8", "rc9"}) {
            SetupEngineRun.FakeTv tv = SetupEngineRun.tv(); SetupEngineRun.Mem m = new Disk(HomeTrust.first(true, HomeTrust.Holder.OURS, "done").state);
            World u = new World(Kind.FINE, Cut.NONE, 0, tv, m);
            tv.roleHolder = "sa.urtv.home";
            try { u.engine = u.open(0, null, x -> { }).engine(); u.result = u.engine.home(); } catch (IOException e) { u.error = true; }
            line("UPDATE_" + from + " " + u.trust().state + " " + u.result.status + " armed=" + u.armed + " changes=" + (tv.count("cmd role add") + tv.count("cmd package set-home")) + " " + u.end());
        }
        more();
        // the moving squares
        boolean allArrows = true;
        for (int r = 0; r < 3; r++) {
            HomeTrial.Squares q = new HomeTrial.Squares(r);
            java.util.Set<Integer> used = new java.util.TreeSet<>();
            boolean early = q.ok();
            while (!q.done()) {
                int t = q.target(), way = t / 3 < q.at / 3 ? HomeTrial.Squares.UP : t / 3 > q.at / 3 ? HomeTrial.Squares.DOWN : t % 3 < q.at % 3 ? HomeTrial.Squares.LEFT : HomeTrial.Squares.RIGHT;
                if (t == q.at) q.ok(); else { used.add(way); q.move(way); }
            }
            allArrows &= used.size() == 4 && q.hits == 4 && !early;
        }
        HomeTrial.Squares edge = new HomeTrial.Squares(0); edge.move(HomeTrial.Squares.DOWN);
        line("SQUARES allArrows=" + allArrows + " edge=" + !edge.move(HomeTrial.Squares.DOWN) + " stays=" + (edge.at == 7));
    }
}
