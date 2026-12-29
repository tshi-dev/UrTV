package sa.urtv.home.setup;

import java.io.IOException;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * 4.4, the remote's safety: the ONE place of this app that runs a command which changes who holds Home: given to ours, given back, the TV's own home turned off (tests/home_trust_test.py
 * fails when another one appears). Every one runs under the lock of Home, kept for the whole of it, and right before each command, inside the lock, everything the caller decided on is read
 * again: the state with its trial and its debt, who holds Home, and the person's choice. One of them is another: nothing (more) is run, and the caller is told. No lock: nothing is run.
 */
final class HomeSwitch {
    static final int LOCK_MS = 15_000;
    static final String US_ROLE = "cmd role add-role-holder --user 0 android.app.role.HOME " + SetupEngine.SELF, US_HOME = "cmd package set-home-activity --user 0 '" + SetupEngine.HOME_ACTIVITY + "'";

    /** written while a command gives ours Home: found by a give-back, its writer died in the middle, and the command may still land on the TV within {@link #LANDS_MS} */
    static final String GIVING = "home-giving.txt";
    static final int LANDS_MS = 20_000;
    /**
     * the same over the add-on (PairRoute), which is another app and may stand still as a whole: it takes no command older than PairRoute.RUN_MS and ends one after 120 s, so after this
     * nothing can come any more. The mark carries the time, on the clock every process of the TV shares: the rescue runs in a process of its own
     */
    static final int LANDS_LATE_MS = 270_000;
    /** over the add-on the look before a command may itself take minutes, and the mark's time runs from before it: a look longer than this is done again under a new mark (130 + 120 s + this stay under LANDS_LATE_MS) */
    static final int LOOK_MS = 15_000;

    private void mark() throws IOException { store.put(GIVING, e.landsMs <= LANDS_MS ? "1\n" : "1 " + (store.clock() + e.landsMs) + "\n"); }

    /** a cut command can no longer land: its time is over, or the TV was started again since (its clock is far behind) */
    static boolean settled(String mark, long clock) {
        int i = mark.indexOf(' ');
        if (i < 0) return true;
        try { long until = Long.parseLong(mark.substring(i + 1).trim()); return clock >= until || until - clock > LANDS_LATE_MS; } catch (NumberFormatException ex) { return true; }
    }

    /**
     * R-1471: the TV's own home that got Home and was not seen to stand (it did not open, or the TV did not say what is in front). While this is written, its name alone ends nothing: the
     * switch stays open, with its deadline and its debt, and the later tries only look, they press nothing over whatever the person is watching.
     */
    static final String UNSEEN = "home-unseen.txt";
    private static String unseen(SetupEngine.Store s) { String v = s.get(UNSEEN); return v == null ? "" : v.trim(); }
    private void seenNow() throws IOException { if (!unseen(store).isEmpty()) store.put(UNSEEN, ""); }

    /** what the caller decided on, taken before anything waits */
    static final class Seen {
        final HomeTrust trust;
        final String home;             // who held Home then (a component, or its package); "": a home that is not ours is never touched, also when it is the TV's own
        final BooleanSupplier still;   // more of the caller's own: the person's choice
        Seen(HomeTrust trust, String home, BooleanSupplier still) { this.trust = trust; this.home = home; this.still = still; }
        Seen(HomeTrust trust, String home) { this(trust, home, () -> true); }
    }

    /** OURS; REFUSED: the TV did not take it; STOPPED: something changed and nothing was run; CUT: it changed when a command had run already */
    enum Give { OURS, REFUSED, STOPPED, CUT }
    private enum Now { AS_SEEN, THEIRS, CHANGED }

    private final SetupEngine e;
    private final SetupEngine.Store store;
    /** the TV's own home was not seen to open, so ours was left in its place */
    boolean stockShut;

    HomeSwitch(SetupEngine e, SetupEngine.Store store) { this.e = e; this.store = store; }

    /** the check inside the lock. {@code to}: who gets Home; THEIRS: a home somebody chose since */
    private Now now(Seen s, String to) throws IOException {
        String h = e.resolveHome();
        if (!s.trust.same(store.trust()) || !s.still.getAsBoolean()) return Now.CHANGED;
        if (h.isEmpty() && !s.home.isEmpty()) return Now.CHANGED;   // the TV does not say
        return SetupEngine.realHome(h) && !pkg(h).equals(pkg(s.home)) && !pkg(h).equals(to) ? Now.THEIRS : Now.AS_SEEN;
    }

    private static String pkg(String component) { int i = component.indexOf('/'); return i < 0 ? component : component.substring(0, i); }

    /** marked, then looked, and nothing at all comes between the look and the command. False: something changed, or the TV is too slow to say: nothing is sent */
    private boolean clear(Seen s) throws IOException {
        for (int i = 0; i < 3; i++) {
            long from = store.clock();   // before the mark is written: a storage that stands still counts too
            mark();
            if (now(s, SetupEngine.SELF) != Now.AS_SEEN) return false;
            if (e.landsMs <= LANDS_MS || store.clock() - from <= LOOK_MS) return true;
        }
        return false;
    }

    /** Home is given to ours. Android 9 and older have no `cmd role`: only the second command counts there */
    Give give(Seen s, boolean noRole) throws IOException {
        try (java.io.Closeable l = store.lock("home", LOCK_MS)) {
            if (l == null) return Give.STOPPED;
            String before = String.valueOf(store.get(GIVING)).startsWith("1") ? store.get(GIVING) : "";   // of an earlier command that was cut: stays when nothing is sent here
            boolean ok = true;
            Give stop = Give.STOPPED;
            for (String c : new String[] {US_ROLE, US_HOME}) {
                if (!clear(s)) { store.put(GIVING, stop == Give.CUT ? "" : before); return stop; }
                stop = Give.CUT;
                if (e.run(c).code != 0 && !(noRole && c.equals(US_ROLE))) ok = false;
                if (c.equals(US_ROLE) && e.resolveHome().startsWith(SetupEngine.SELF + "/")) s = new Seen(s.trust, SetupEngine.HOME_ACTIVITY, s.still);   // ours has it: another home from here on is somebody's choice
            }
            store.put(GIVING, "");
            if (e.resolveHome().startsWith(SetupEngine.SELF + "/")) seenNow();   // ours has Home, read back (R-1488): what was not seen before is over
            return !s.trust.same(store.trust()) ? Give.CUT : ok ? Give.OURS : Give.REFUSED;
        }
    }

    /** the TV's own home is turned off; null: something changed, nothing was run */
    AdbClient.Result stockOff(Seen s, String stockPkg) throws IOException {
        try (java.io.Closeable l = store.lock("home", LOCK_MS)) {
            if (l == null) return null;
            String before = String.valueOf(store.get(GIVING)).startsWith("1") ? store.get(GIVING) : "";
            // it too may land late: after a rescue it would turn the TV's own home off again
            AdbClient.Result r = !clear(s) ? null : e.run("pm disable-user --user 0 " + stockPkg);
            store.put(GIVING, r == null ? before : "");
            return r;
        }
    }

    /**
     * The TV's own home (or {@code holder}, who held Home before the switch) gets Home back. True only when no command that gives ours Home still runs and Home was read back after the
     * last one: the records of the switch say so then, still under the lock. A home the person chose since stays. {@code helpers}: the stock home's helpers are turned on too.
     */
    boolean back(Seen s, String stock, String holder, boolean helpers) throws IOException {
        stockShut = false;
        try (java.io.Closeable l = store.lock("home", LOCK_MS)) {
            if (l == null || !move(s, stock, holder, helpers)) return false; seenNow();
            if (String.valueOf(store.get(GIVING)).startsWith("1")) {
                e.sleep(LANDS_MS);
                boolean late = !settled(String.valueOf(store.get(GIVING)), store.clock());   // asked BEFORE Home is read back: one that ends after this is not covered by that look
                if (!move(s, stock, holder, helpers)) return false; seenNow();
                if (late) return false;   // a command over the add-on was cut and may still land. The stock home is back, the mark, the debt and its alarm stay until it no longer can
                store.put(GIVING, "");
            }
            e.restored();
            return true;
        }
    }

    private boolean move(Seen s, String stock, String holder, boolean helpers) throws IOException {
        if (!s.trust.same(store.trust())) return false;
        String stockPkg = pkg(stock), back = holder.isEmpty() ? stockPkg : holder;
        if (!back.equals(stockPkg)) {   // R-623: a home the person had, taken off the TV since: the TV's own
            Set<String> on = e.packages("pm list packages");
            if (on == null) return false;
            if (!on.contains(back)) back = stockPkg;
        }
        if (helpers) for (String h : SetupLists.HOME_HELPERS) e.run("pm enable " + h);
        // off when the TV came to us: the maker's doing, and it would ask for Home. Nothing written down (R-620): a computer's setup may have turned it off on a TV whose home is Google's
        String wizard = e.journal("wizard_before");
        if ("enabled".equals(wizard) || !"disabled".equals(wizard) && (stockPkg.equals(SetupEngine.LAUNCHERX) || stockPkg.equals(SetupEngine.TVLAUNCHER))) e.run("pm enable " + SetupEngine.WRAITH);
        // R-1033: only what is off (or when the TV does not say). «pm enable» writes a state also for an app that is on, and Android ends that app the first time: the TV's own home, opened a
        // moment ago by the rescue, went away, and ours came up in its place
        Set<String> off = e.packages("pm list packages -d");
        for (String p : new java.util.LinkedHashSet<>(java.util.Arrays.asList(stockPkg, back))) if (off == null || off.contains(p)) e.run("pm enable " + p);
        off = e.packages("pm list packages -d");
        if (off == null) return false;
        String h = e.resolveHome();
        if (SetupEngine.realHome(h) && !pkg(h).equals(pkg(s.home)) && (s.home.isEmpty() || !pkg(h).equals(back))) {   // not ours: it stays
            // 4.4 (R-611): from Android 12 on the TV may open its own home while the role is still ours: the role goes back, whichever home opens (R-623)
            if (SetupEngine.SELF.equals(e.roleNow())) {
                if (!off.contains(back)) e.run("cmd role add-role-holder --user 0 android.app.role.HOME " + back);
                if (SetupEngine.SELF.equals(e.roleNow())) return false;   // read back: with the role still ours the next start may open ours again
            }
            Front at = stands(pkg(h));
            if (at == Front.LOOPS || at != Front.THERE && ends(pkg(h))) return loops(s, pkg(h));
            if (pkg(h).equals(unseen(store)) && !(at == Front.THERE && aside())) return false;   // R-1471
            return !off.contains(stockPkg);
        }
        // R-1495: the rescue holds Home because the TV's own one ended without end: a try of our own does not open that again over whatever the person is watching; a person's press does
        if (s.home.isEmpty() && pkg(h).equals(RescueHome.PKG) && back.equals(unseen(store))) return false;
        // before Home is moved the TV's own home must be on and seen in front; else ours stays where it is (never a TV with no home that works)
        if (off.contains(back) || !pkg(h).equals(back) && !e.opens(back, stock) && !(e.returned(back) && e.opens(back, stock))) {   // R-1444: removed for the user: brought back, then looked for again
            stockShut = true; return false; }
        String[] cmds = {"cmd role add-role-holder --user 0 android.app.role.HOME " + back, back.equals(stockPkg) ? "cmd package set-home-activity --user 0 " + SetupEngine.q(stock) : null};
        String was = unseen(store);
        store.put(UNSEEN, back + "\n");   // R-1579: written before the first command: a power cut after it leaves a home that nobody has seen stand
        boolean sent = false;
        for (String c : cmds) {
            if (c == null) continue;
            Now n = now(s, back);
            if (n != Now.AS_SEEN) { unmark(sent, back, was); return n == Now.THEIRS && aside(pkg(e.resolveHome()), stockPkg); }
            e.run(c);
            sent = true;
        }
        if (stockPkg.equals(SetupEngine.LAUNCHERX)) e.run("cmd notification allow_listener " + SetupEngine.NOTIFICATION_LISTENER);
        for (int i = 0; ; i++) {
            e.run("input keyevent KEYCODE_HOME");
            boolean has = given(back);
            Front f = has ? stands(back) : Front.OTHER;   // a quick TV is checked at once, before any wait
            if (f != Front.THERE && i < 3) {
                e.sleep(3000);
                has = given(back);
                f = has ? stands(back) : Front.OTHER;
            }
            if (f == Front.THERE) return aside() || pending(back);
            // R-1461: Home names it and something else is on the screen each time: it does not open (or ends at once). Not a home that works: nothing that keeps this TV safe goes
            // R-1471: the TV does not say what is in front: Home stays with it, and nothing brings ours back, but it is not confirmed: the later tries look again
            if (i == 3) {
                if (f == Front.LOOPS || has && ends(back)) return loops(s, back);   // R-1499: it may be missed on the screen each time and still be started again without end
                if (has) store.put(UNSEEN, back + "\n"); else unmark(true, back, was);
                if (has && f == Front.UNSAID) e.unwanted();
                return false;
            }
        }
    }

    /** R-1579: {@code back} did not get Home: the mark says again what it said before. It has it, or the TV does not say: the mark stays */
    private void unmark(boolean sent, String back, String was) throws IOException {
        String h = pkg(e.resolveHome());
        if (!sent || !h.isEmpty() && !h.equals(back)) store.put(UNSEEN, was.isEmpty() ? "" : was + "\n");
    }

    /** 4.4 (R7), R-1384, R-1461: a home that is not ours holds Home, was seen in front and stayed there: only now the rescue's own screen is not needed */
    private boolean aside() throws IOException { e.run(RescueHome.DISARM); return gone(); }

    /** R-1528: the factory step turned the rescue's screen on and then turned nothing off: it goes again. Only where the switch is over and no home of the TV waits to be seen: else it stays */
    void unarm() throws IOException {
        try (java.io.Closeable l = store.lock("home", LOCK_MS)) {
            if (l == null || !unseen(store).isEmpty() || "switching".equals(e.journal("state")) || String.valueOf(store.get(GIVING)).startsWith("1") || !pkg(e.resolveHome()).equals(SetupEngine.SELF) && !SetupEngine.realHome(e.resolveHome())) return;
            aside();
        }
    }

    /** R-1487: read back: the rescue's screen no longer answers Home. A TV that does not say: only where the rescue app is not there at all */
    private boolean gone() throws IOException {
        String homes = e.run(RescueHome.HOMES).output;
        if (RescueHome.armed(homes)) return false;
        if (!RescueHome.packages(homes).isEmpty()) return true;
        Set<String> on = e.packages("pm list packages");
        return on != null && !on.contains(RescueHome.PKG);
    }

    /** the TV's own home stands and the rescue's screen is still beside it: Home stays with it, ours is not brought back, and the later tries look and ask again (they press nothing) */
    private boolean pending(String back) throws IOException {
        store.put(UNSEEN, back + "\n");
        e.unwanted();
        return false;
    }

    /** the same for a home somebody chose meanwhile: Home stays with it either way; the rescue goes only when it stands. True: Home is not ours, and the TV's own one was seen to stand, or it is another whose own look says nothing (the rescue stays) */
    private boolean aside(String theirs, String stockPkg) throws IOException {
        boolean there = stands(theirs) == Front.THERE;
        if (there && aside() || !there && !theirs.equals(stockPkg)) return true;
        store.put(UNSEEN, theirs + "\n");
        return false;
    }

    /**
     * R-1495, R-1499: this home ends and Android starts it again without end, and no other screen comes up. Written down, Home goes to the rescue's screen (turned on first where it was not),
     * and the home is ended: read back, and done again when it still runs. It stays on, nothing of it is cleared. Never done
     */
    private boolean loops(Seen s, String theirs) throws IOException {
        pending(theirs);
        if (!RescueHome.armed(e.run(RescueHome.HOMES).output)) e.run(RescueHome.ARM);
        if (!RescueHome.armed(e.run(RescueHome.HOMES).output)) return false;   // no rescue app here: there is no other screen to give Home to
        for (int i = 0; i < 3; i++) {
            for (String c : RescueHome.hold(theirs)) {
                if (now(s, theirs) != Now.AS_SEEN) return false;
                e.run(c);
            }
            if (!ends(theirs)) return false;
        }
        return false;
    }

    /** nobody presses anything, and it runs in another process again and again. {@code seen}: the looks before this */
    private boolean ends(String pkg, String... seen) throws IOException {
        java.util.List<String> pids = new java.util.ArrayList<>(java.util.Arrays.asList(seen));
        while (RescueHome.more(pids)) { e.sleep(RescueHome.LOOK_MS); pids.add(e.run(RescueHome.pid(pkg)).output); }
        return RescueHome.ends(pids);
    }

    /** what is on the screen: THERE, and still there a moment later, in the same process; LOOPS: there at both looks, and it ends again and again; OTHER; UNSAID: the TV did not say (nothing in front, or a TV whose window cannot be read) */
    enum Front { THERE, LOOPS, OTHER, UNSAID }
    static final int STAYS_MS = 4000;

    /** R-1461: a home that crashes shows itself for a moment, or not at all, though Android names it */
    private Front stands(String pkg) throws IOException {
        Front f = front(pkg);
        if (f != Front.THERE) return f;
        String pid = e.run(RescueHome.pid(pkg)).output.trim();
        e.sleep(STAYS_MS);
        f = front(pkg);
        if (f != Front.THERE) return f;
        String then = e.run(RescueHome.pid(pkg)).output.trim();
        if (!pid.isEmpty() && pid.equals(then)) return f;
        if (ends(pkg, pid, then)) return Front.LOOPS;   // R-1499: no process at both looks: a TV that names none, or a home that dies too fast to be seen
        // R-1578: another process, once, and it lives since: it works when it is still in front. One that had a process and has none now does not
        return !pid.isEmpty() && e.run(RescueHome.pid(pkg)).output.trim().isEmpty() ? Front.OTHER : front(pkg);
    }

    private Front front(String pkg) throws IOException {
        String top = e.onScreen();
        return !top.contains("/") ? Front.UNSAID : !pkg.isEmpty() && top.contains(" " + pkg + "/") ? Front.THERE : Front.OTHER;
    }

    /** Home opens it, and the role is not ours any more (R-620: the undo asks for both too; the next start would open ours again) */
    private boolean given(String back) throws IOException { return e.resolveHome().startsWith(back + "/") && !SetupEngine.SELF.equals(e.roleNow()); }

    /** what Android itself says, with no adb */
    interface Tv {
        /** who holds Home, as a component; "" not known */
        String home();
        /** it is on the TV and turned on */
        boolean on(String pkg);
    }

    /**
     * The ONE place that pays the debt of a rescue, whoever restored the TV (the alarm, a start of the TV, «تراجع», a computer): under the lock of Home, with no command of ours that may still
     * land, a home that is not ours holds Home, and everything our setup turned off is on. False: it is not so (yet)
     */
    static boolean pay(SetupEngine.Store store, HomeBook book, Tv tv) {
        if (!store.trust().owed()) return true;
        try (java.io.Closeable l = store.lock("home", 5_000)) {
            HomeTrust t = store.trust();
            if (l == null || String.valueOf(store.get(GIVING)).startsWith("1") || !SetupEngine.realHome(tv.home())) return false;
            if (pkg(tv.home()).equals(unseen(store))) return false;   // R-1471: named, and not seen to stand yet
            for (String p : SetupEngine.turnedOff(store)) if (!tv.on(p)) return false;
            if (t.owed() && !book.paid(t.get("id"))) return false;
            String j = store.get("home-switch.json");   // R-620: the switch's own record is closed too, or every start of the TV would go on trying and at last say that nothing came back
            if (j != null && j.contains("\"state\": \"switching\"")) store.put("home-switch.json", j.replace("\"state\": \"switching\"", "\"state\": \"restored\""));
            return true;
        } catch (IOException ex) { return false; }
    }
}
