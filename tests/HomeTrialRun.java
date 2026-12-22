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
    enum Cut { NONE, ADB, KILL, POWER }

    /** the process is gone: nothing in it runs after this, no catch and no rescue of its own */
    static final class Gone extends Error { Gone() { super("gone", null, false, false); } }

    static class World extends SetupRunnerRun.Host {
        final Kind kind;
        final Cut cut;
        final int cutAt;
        int points;
        long elapsed = 1_000_000, stageAt;
        int boot = 7;
        boolean ran, adb = true, stockInFront = true, helperRuns = true, afterHome, wantedTold;
        int pass, rescues, armed;
        HomeTrial trial = new HomeTrial();
        HomeTrial.Stage last = HomeTrial.Stage.NONE;
        boolean offered = true, away, byMouse, mouseSaysNo, squaresByHand;
        long reaction = 4_000, dieAfter = -1, passedAt = -1;
        List<String> steps = new ArrayList<>();
        SetupEngine engine;

        World(Kind k, Cut c, int at, SetupEngineRun.FakeTv tv, SetupEngineRun.Mem m) { super(tv, m); kind = k; cut = c; cutAt = at; offAtFirst = new java.util.HashSet<>(tv.off); }
        final java.util.Set<String> offAtFirst;

        HomeTrust trust() { return HomeTrust.parse(store.get(HomeTrust.FILE)).at(boot, elapsed); }

        /** every place where the world can end for the run */
        void point() {
            if (cut == Cut.NONE || points++ != cutAt) return;
            if (cut == Cut.ADB) { adb = false; return; }
            throw new Gone();
        }

        @Override SetupEngine.Shell shell() { return cmd -> { point(); if (!adb) throw new IOException("Connection reset"); return tv.run(cmd); }; }
        SetupEngine.Shell rescueShell() { return cmd -> { if (!adb) throw new IOException("Connection refused"); return tv.run(cmd); }; }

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
        @Override public boolean trialArm(long ms) {
            point();
            HomeTrust was = trust();
            armed++;
            store.put(HomeTrust.FILE, (was.state == HomeTrust.State.TRIAL ? was : HomeTrust.of(HomeTrust.State.TRIAL)).with("boot", boot).with("until", elapsed + ms).text());
            helperRuns = kind != Kind.K1_HELPER;   // from the switch on nobody starts the maker's helper any more
            return true;
        }
        @Override public boolean trialNote(String k, String v) { point(); if (trust().state != HomeTrust.State.TRIAL) return false; store.put(HomeTrust.FILE, trust().with(k, v).text()); return true; }
        @Override public boolean trialPass() {
            point();
            if (HomeTrust.refused(trust(), HomeTrust.State.PASSED, false, false) != null) return false;
            store.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.PASSED).with("at", elapsed).text());
            if (dieAfter == 0) dieAfter = elapsed + 3_600_000;
            return true;
        }
        @Override public void trialFail(String step) { rescue(step); }

        /** Rescue.start on this TV */
        void rescue(String why) {
            rescues++;
            store.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).with("why", why).text());
            store.put(SetupEngine.HOME_WANTED, "");
            stock();
            give();
        }

        /** the give-back over adb, as SetupRecovery tries it */
        void give() {
            try { new SetupEngine(rescueShell(), store, x -> { }, dead, ms -> { }, "x").rescueBack(); } catch (IOException noAnswer) { }
        }

        void run() {
            ran = true;
            try {
                SetupRunner.Session s = open(0, null, x -> { });
                engine = s.engine();
                SetupRunner.Context c = new SetupRunner.Context(engine, s.shell(), store, new SetupRunner.Options(), x -> { }, new SetupRunner(), this);
                c.session = s;
                result = trial.run(c);
            } catch (IOException e) { error = true; } catch (Gone g) { gone = true; }
            passedAt = trust().state == HomeTrust.State.PASSED ? elapsed : -1;
        }
        SetupEngine.Result result;
        boolean error, gone;

        /** what comes after the run: the alarm when nobody ended the trial, or the TV's next start */
        void after() {
            if (gone && cut == Cut.POWER) restart();
            HomeTrust raw = HomeTrust.parse(store.get(HomeTrust.FILE));
            if (raw.state == HomeTrust.State.TRIAL) { elapsed = Math.max(elapsed, raw.number("until") + 1_000); rescue(trust().get("why")); }
        }

        /** the TV starts again: the maker's helper runs only when something opens the TV's own home */
        void restart() {
            boot++; elapsed = 60_000; afterHome = false; stockInFront = false; helperRuns = false;
            HomeTrust raw = HomeTrust.parse(store.get(HomeTrust.FILE)), t = trust();
            if (raw.state == HomeTrust.State.TRIAL && t.state == HomeTrust.State.FAILED) rescue(t.get("why"));
            else if (t.state == HomeTrust.State.FAILED && tv.home().startsWith("sa.urtv.home/")) give();
            homePress();
        }

        /** Android opens the home after a start, and at a press of Home */
        int homePress() {
            if (!tv.home().startsWith("sa.urtv.home/")) { stock(); return PassRule.PASS; }
            int d = PassRule.decide(true, trust(), false, true, 0);
            if (d == PassRule.PASS) stock(); else { stockInFront = false; afterHome = true; }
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
                String one = !remote() ? "DEAD" : !quiet ? "NOT_QUIET" : trust().mayTake() ? "ours" : !stockInFront ? "NO_HOME" : oursHolds ? "pass" : "stock";
                if (i == 0) e = one; else if (!one.equals(e)) e += ">" + one;
            }
            return e;
        }
    }

    static World world(Kind k, Cut c, int at) {
        SetupEngineRun.FakeTv tv = SetupEngineRun.tv();
        tv.roleHolder = tv.stockPkg;
        if (k == Kind.K2_FILTER || k == Kind.K6_MOUSE_FILTER) tv.refuseSwitch = true;   // where the add-on (and so its filter) is part of the way
        World w = new World(k, c, at, tv, new SetupEngineRun.Mem(HomeTrust.State.NONE));
        if (k == Kind.K8_LATER) w.dieAfter = 0;
        return w;
    }

    static void line(String s) { System.out.println(s); }
    static java.util.TreeMap<String, Integer> tally(java.util.function.Function<Integer, World> make, int points) {
        java.util.TreeMap<String, Integer> t = new java.util.TreeMap<>();
        for (int at = 0; at < points; at++) {
            World w = make.apply(at);
            w.run(); w.after();
            t.merge(w.end(), 1, Integer::sum);
        }
        return t;
    }

    public static void main(String[] args) {
        HomeKeep.tested = SetupLists.TESTED_TVS;
        SetupEngine.KEEP_STOCK_ON = true;
        // a TV that is fine
        World f = world(Kind.FINE, Cut.NONE, 0);
        f.run(); f.after();
        line("HEALTHY " + f.result.status + " " + f.result.message.equals(HomeTrial.PASSED) + " steps=" + String.join(",", f.steps) + " end=" + f.end() + " journal=" + f.engine.journal("state") + " wanted=" + f.store.get(SetupEngine.HOME_WANTED)
            + " sentKeys=" + f.tv.count("input keyevent") + " off=" + f.tv.count("pm disable-user") + " disarmed=" + (f.dead.disarmed > 0));
        World g = world(Kind.FINE, Cut.NONE, 0); g.tv.refuseSwitch = true;   // a Google TV: Home opens its own home until the add-on's watch is on
        g.run(); g.after();
        line("GOOGLE " + g.result.status + " steps=" + String.join(",", g.steps) + " extras=" + g.tv.installed.contains("sa.urtv.extras") + " told=" + g.wanted + " end=" + g.trust().state);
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
            for (Cut c : new Cut[] {Cut.ADB, Cut.KILL, Cut.POWER}) b.append(' ').append(c.name().toLowerCase()).append('=').append(tally(at -> { World w = world(k, c, at); if (k == Kind.K8_LATER) w.dieAfter = -1; return w; }, count.points).toString().replace(" ", ""));
            line(b.append(" points=").append(count.points).append(" vendorOff=").append(n.tv.count("pm disable-user")).toString());
        }
        // K8: the remote dies an hour after the trial passed. Nothing sees that by itself: the person's mouse, or pulling the plug three times and then the page's button
        World late = world(Kind.K8_LATER, Cut.NONE, 0); late.run(); late.after(); late.elapsed += 7_200_000;
        String before = late.remote() ? "alive" : "dead";
        ShortStarts st = new ShortStarts(late.boot, 0); int starts = 0;
        while (!st.held(-1) && starts < 9) { starts++; late.boot++; st = ShortStarts.at(st, -1, late.boot); }
        int door = PassRule.decide(true, late.trust(), st.held(-1), true, 0);
        late.rescue("person");
        line("LATE " + before + " held_after=" + starts + " page=" + (door == PassRule.HELD) + " then=" + late.trust().state + " home=" + late.tv.home().startsWith(late.tv.stockPkg) + " front=" + late.stockInFront);
        World lateCut = world(Kind.K8_LATER, Cut.NONE, 0); lateCut.run(); lateCut.after(); lateCut.adb = false; lateCut.rescue("person");
        line("LATECUT " + lateCut.trust().state + " holds=" + lateCut.tv.home().startsWith("sa.urtv.home/") + " press=" + (lateCut.homePress() == PassRule.PASS) + " front=" + lateCut.stockInFront);

        // an update of a TV where ours was the home: nothing is switched, tested or asked
        for (String from : new String[] {"4.3.8", "rc9"}) {
            SetupEngineRun.FakeTv tv = SetupEngineRun.tv(); SetupEngineRun.Mem m = new SetupEngineRun.Mem(HomeTrust.first(true, true, "done", from.equals("rc9")).state);
            World u = new World(Kind.FINE, Cut.NONE, 0, tv, m);
            tv.roleHolder = "sa.urtv.home";
            try { u.engine = u.open(0, null, x -> { }).engine(); u.result = u.engine.home(); } catch (IOException e) { u.error = true; }
            line("UPDATE_" + from + " " + u.trust().state + " " + u.result.status + " armed=" + u.armed + " changes=" + (tv.count("cmd role add") + tv.count("cmd package set-home")) + " " + u.end());
        }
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
