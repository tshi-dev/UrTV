package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/**
 * For tests/home_storm_test.py (4.4, the remote's safety): the real HomeBook, HomeTrial, SetupEngine and PassRule on a TV where time is a number and one thing happens after the other, in any
 * order: a write or a command stands still for a while, a process is killed (its locks go, a command it sent may still land), the power goes, an alarm comes early, late or twice, the
 * person passes, refuses, says the remote is dead or picks another home, the adb goes and comes back, the disk takes no word. "replay" plays the orders Codex found by hand; "storm FROM
 * COUNT" plays COUNT random ones, each from its seed, and looks at two things when all is quiet: a home that works is in front, and ours does not hold Home after FAILED.
 */
public final class HomeStormRun {
    static final long FAR = Long.MAX_VALUE / 4;
    static final int SHOW = Integer.getInteger("show", 10);
    static final String US = "sa.urtv.home", OTHER = "com.other.home";

    /** a process of ours; what is running in it ends where it stands when it is killed */
    static final class Proc { boolean dead; final HomeTrial trial = new HomeTrial(); HomeBook book; boolean warm; final HomeBook.Tries tries = new HomeBook.Tries(); boolean opened; }
    static final class Killed extends Error { final Proc p; Killed(Proc p) { super("killed", null, false, false); this.p = p; } }
    static final class Actor { final Semaphore go = new Semaphore(0); final ArrayDeque<Proc> in = new ArrayDeque<>(); long wake, began; String op = ""; boolean may, sees; String saw = ""; }
    static class Event { long at; Runnable what; Event(long at, Runnable what) { this.at = at; this.what = what; } }
    static final class Alarm { long at; String word; Alarm(long at, String word) { this.at = at; this.word = word; } }

    static final ExecutorService POOL = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "storm"); t.setDaemon(true); return t; });

    @SuppressWarnings("unchecked") static <T extends Throwable> void raise(Throwable t) throws T { throw (T) t; }

    static final class Tv extends SetupRunnerRun.Host {
        final Random r;
        final boolean wild;             // the faults of the storm; off: only what a replay asks for
        long now, bootAt = -3_600_000;
        int boot = 7;
        final List<Actor> actors = new ArrayList<>();
        final List<Event> events = new ArrayList<>();
        Actor cur = new Actor();        // the driver
        Proc home = new Proc(), rescue = new Proc();
        Alarm giveBack, ofTrial;
        final java.util.Map<String, Proc> locks = new java.util.HashMap<>();
        boolean adb = true, disk = true, quiet;
        String front = "";
        int alarms;
        Throwable broke;
        final StringBuilder log = new StringBuilder();
        void say(String s) { if (LOG) log.append(now).append(' ').append(s).append('\n'); }
        static boolean LOG;

        // what a replay asks for, once each
        String stallCmd, stallPut, killPut, stallLock;
        long stallMs;
        Runnable whenStalled, whenLanded;

        Tv(long seed, boolean wild) {
            super(SetupEngineRun.tv(), null);
            r = new Random(seed); this.wild = wild;
            actors.add(cur); cur.wake = 0;
            tv.roleHolder = tv.stockPkg; tv.installed.add(OTHER);
            tv.installed.add("com.vendor.keys");
        }

        // ---- time, and who goes on
        boolean chance(double p) { return wild && !quiet && r.nextDouble() < p; }
        long some(long most) { return 1 + (long) (r.nextDouble() * most); }
        void at(long ms, Runnable what) { events.add(new Event(now + ms, what)); }

        /** the one that runs waits; whoever is next (and what is due before) goes on */
        void pause(long ms) {
            Actor me = cur;
            me.wake = Math.min(FAR, now + ms);
            next(me);
            check(me);
        }
        private void check(Actor me) { for (Proc p : me.in) if (p == me.in.peek() && p.dead) throw new Killed(p); }

        private void next(Actor me) {
            while (true) {
                long first = FAR;
                Event e = null;
                for (Event x : events) if (x.at < first) { first = x.at; e = x; }
                if (giveBack != null && giveBack.at < first) { first = giveBack.at; Alarm a = giveBack; e = new Event(a.at, () -> { giveBack = null; fire(a.word); }); }
                if (ofTrial != null && ofTrial.at < first) { first = ofTrial.at; Alarm a = ofTrial; e = new Event(a.at, () -> { ofTrial = null; fire(a.word); }); }
                List<Actor> ready = new ArrayList<>();
                for (Actor a : actors) { if (a.wake < first) { first = a.wake; ready.clear(); e = null; } if (a.wake == first && e == null) ready.add(a); }
                now = Math.max(now, first);
                if (e != null) { events.remove(e); e.what.run(); continue; }
                Actor go = ready.get(ready.size() == 1 ? 0 : r.nextInt(ready.size()));
                if (go == me) return;
                cur = go;
                go.go.release();
                if (me != null) me.go.acquireUninterruptibly();
                return;
            }
        }

        void spawn(Proc p, String name, Runnable what) {
            Actor a = new Actor();
            a.in.push(p); a.wake = now; a.began = now; a.op = name;
            actors.add(a);
            POOL.execute(() -> {
                a.go.acquireUninterruptibly();
                try { check(a); what.run(); } catch (Killed k) { say("ended " + name); } catch (Throwable t) { if (broke == null) broke = t; }
                actors.remove(a);
                next(null);
            });
        }

        void kill(Proc p) {
            if (p.dead) return;
            p.dead = true;
            locks.values().removeIf(x -> x == p);
            for (Actor a : actors) if (a.in.peek() == p) a.wake = now;
            if (p == home) home = new Proc(); else rescue = new Proc();
        }

        void power() {
            say("power");
            kill(home); kill(rescue); events.removeIf(e -> e instanceof Landing); giveBack = ofTrial = null; locks.clear();
            boot++; bootAt = now; front = ""; tv.top = null;   // R-1471: what adb says is in front is what the person sees there
            at(some(60_000), () -> spawn(rescue, "boot", () -> {   // RescueBootReceiver
                settle();
                HomeBook.Due d = book().due("");
                if (d == HomeBook.Due.RECOVER && !trust().mayAnswer() && pending()) attempt();
                on(d, false);
            }));
            at(some(90_000), this::press);
        }

        // ---- the disk, its locks and the alarms
        final SetupEngineRun.Mem disks = new SetupEngineRun.Mem(null) {
            @Override public void put(String name, String text) {
                if (name.equals(killPut)) { killPut = null; Proc p = cur.in.peek(); kill(p); check(cur); }
                if (name.equals(stallPut)) { stallPut = null; if (whenStalled != null) whenStalled.run(); pause(stallMs); }
                if (chance(0.03)) pause(some(60_000));
                if (!disk) HomeStormRun.<RuntimeException>raise(new IOException("no space"));
                super.put(name, text);
                if (name.startsWith("home-trial") || name.startsWith("home-debt")) say(name + " " + text.replace('\n', ' '));
                if (name.equals(HomeTrust.FILE) || name.equals(HomeTrust.DEBT)) stateAt = now;
                pause(1);
            }
            /** a wait at each edge of a lock: before it is asked for, while it is held, and after it is let go */
            public java.io.Closeable lock(String name, long ms) {
                if (name.equals(stallLock)) { stallLock = null; whenStalled.run(); pause(stallMs); }
                if (chance(0.1)) pause(some(60_000));
                long end = now + ms;
                while (locks.containsKey(name)) { if (now >= end) return null; pause(Math.min(500, end - now)); }
                Proc p = cur.in.peek();
                locks.put(name, p);
                if (chance(0.03)) pause(some(20_000));
                return () -> { if (locks.get(name) == p && !p.dead) locks.remove(name); if (chance(0.05)) pause(some(20_000)); };
            }
            public HomeTrust trust() { return Tv.this.trust(); }
        };
        @Override public SetupEngine.Store store() { return disks; }
        HomeTrust trust() { return HomeTrust.read(disks.get(HomeTrust.DEBT), disks.get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.SAFE)).at(boot, now - bootAt); }

        HomeBook book() {
            Proc p = cur.in.peek();
            if (p.book == null) p.book = new HomeBook(disks, new HomeBook.Tv() {
                public long boot() { return boot; }
                public long elapsed() { return now - bootAt; }
                public long now() { return 1_700_000_000_000L + now; }
                public int build() { return 1; }
                public String firmware() { return "fw"; }
                public boolean armTrial(int s, String id) { ofTrial = alarm(s, id); return true; }
                public void disarmTrial() { ofTrial = null; }
                public void disarmRecovery() { giveBack = null; }
                public boolean armRecovery(int s, String word) { giveBack = alarm(s, word); return true; }
            });
            return p.book;
        }
        private Alarm alarm(int s, String word) { return new Alarm(now + s * 1000L + (chance(0.2) ? some(300_000) : chance(0.05) ? -some(s * 1000L) : 0), word); }
        final SetupEngine.Deadman dead = new SetupEngine.Deadman() {
            public boolean arm(int s) { giveBack = alarm(s, ""); return true; }
            public void disarm() { giveBack = null; }
            public boolean exact() { return true; }
        };

        /** SetupRevertReceiver */
        void fire(String word) {
            alarms++;
            say("alarm " + word);
            if (chance(0.1)) at(some(90_000), () -> fire(word));
            spawn(rescue, "alarm", () -> {
                HomeBook.Due d = book().due(word);
                if (d == HomeBook.Due.RECOVER) attempt();
                on(d, false);
            });
        }

        // ---- what may never happen on the way: a command that moves Home on what was true before a wait
        /** (a person who goes away from a home and back to the same one is not told from one who never moved)   no check is newer than this when its command goes: the answer of one adb read */
        static final long GAP = 1_500;
        long stateAt = -FAR, pickedAt = -FAR; String picked = "", moved = "";
        boolean tvTook;
        /** the person picks another home in the TV's settings */
        void pick(String pkg) { if (tv.roleHolder.equals(pkg)) return; tv.roleHolder = front = picked = pkg; tv.top = null; pickedAt = now; tvTook = false; say("picked " + pkg); }
        private void judge(String cmd) {
            Actor a = cur;
            if (!cmd.contains("add-role-holder") && !cmd.contains("set-home-activity")) return;
            boolean us = cmd.contains(US), changed = stateAt >= now - GAP;
            HomeTrust t = trust();
            HomeTrust raw = HomeTrust.parse(disks.get(HomeTrust.FILE));
            if (raw.state == HomeTrust.State.TRIAL && t.state != raw.state && raw.number("until") >= now - bootAt - GAP) changed = true;   // its time ended just now
            String w = "";
            if (us && !t.mayAnswer() && !changed) w = "gives ours Home while " + t.state;
            if (!us && a.op.equals("attempt") && !a.may && t.mayAnswer() && !changed) w = "an old rescue takes Home from " + t.state;
            if (tv.roleHolder.equals(picked) && !cmd.contains(picked) && pickedAt < now - GAP && (a.op.equals("attempt") || pickedAt > a.began && !picked.equals(a.saw))) w = "moves Home from the person's later choice";
            if (!w.isEmpty() && moved.isEmpty()) { moved = a.op + " " + w; say(moved); }
        }

        // ---- the TV's adb
        static class Landing extends Event { AdbClient.Result got; Landing(long at) { super(at, null); } }
        SetupEngine.Shell adb() {
            return cmd -> {
                judge(cmd);
                Actor me = cur;
                boolean first = me.sees && cmd.startsWith("cmd package resolve-activity");   // what this run decides on is what this answer says
                if (first) { me.sees = false; me.began = now; }
                boolean asked = stallCmd != null && cmd.startsWith(stallCmd);
                if (!adb) { pause(200); throw new IOException("Connection refused"); }
                long takes = asked ? stallMs : chance(0.01) ? some(90_000) : 50;
                if (takes == 50 && !wild) { pause(50); return tv.run(cmd); }
                Landing l = new Landing(now + takes);
                Runnable after = asked ? whenLanded : null;
                l.what = () -> { l.got = tv.run(cmd); if (first) { me.began = now; me.saw = tv.roleHolder; } if (cmd.contains(US)) say("landed " + cmd); if (after != null) after.run(); };
                events.add(l);
                if (asked) { stallCmd = null; if (whenStalled != null) whenStalled.run(); }
                try {
                    while (l.got == null) { pause(Math.max(1, Math.min(1_000, l.at - now))); if (!adb) { l.at = Math.min(l.at, now + some(15_000)); throw new IOException("Connection reset"); } }
                } catch (Killed k) { if (l.got == null) l.at = Math.min(l.at, now + some(15_000)); throw k; }   // the TV goes on with it for a moment
                return l.got;
            };
        }
        SetupEngine engine() { return new SetupEngine(adb(), disks, x -> { }, dead, this::sleep, "x"); }

        // ---- HomeStateProvider, Rescue, SetupRecovery, HomeDoor: the same steps
        interface Ask<T> { T get(); }
        <T> T ask(T none, Ask<T> what) {
            Actor me = cur; Proc p = rescue;
            me.in.push(p);
            T got;
            try { pause(1); got = what.get(); } catch (Killed k) { if (k.p != p) throw k; got = none; } finally { me.in.remove(p); }
            check(me);
            return got;
        }
        boolean on(HomeBook.Due d, boolean byHome) {
            if (d == HomeBook.Due.RESCUE) {
                try { disks.put(SetupEngine.HOME_WANTED, ""); } catch (RuntimeException e) { if (!((Throwable) e instanceof IOException)) throw e; } catch (Throwable e) { if (e instanceof Error) throw (Error) e; }
                openStock();
                spawn(cur.in.peek(), "attempt", this::attempt);
                return true;
            }
            if (d == HomeBook.Due.LATER && (byHome || !cur.in.peek().opened && !trust().mayAnswer())) { cur.in.peek().opened = true; openStock(); }
            return false;
        }
        void openStock() { if (!tv.off.contains(tv.stockPkg)) front = tv.stockPkg; }
        boolean pending() { HomeTrust t = trust(); return t.state != HomeTrust.State.TRIAL && (t.owed() || String.valueOf(disks.get("home-switch.json")).contains("\"state\": \"switching\"")); }
        void attempt() {
            cur.op = "attempt"; cur.may = trust().mayAnswer();
            if (!pending()) { giveBack = null; return; }
            HomeSwitch.Seen was = new HomeSwitch.Seen(trust(), "");
            int wait = cur.in.peek().tries.next(disks, was.trust.get("id"));
            if (wait >= 0) dead.arm(wait); else dead.disarm();
            try {
                pause(some(chance(0.1) ? 90_000 : 3_000));
                settle();   // SetupSession.openAny
                if (!adb) return;
                SetupEngine.Result x = was.trust.mayTake() ? engine().recoverIfCutOff() : engine().rescueBack(was);
                if (x != null && x.status == SetupEngine.Status.DONE) ask(false, this::pay);
                if (x != null && !pending()) { giveBack = null; cur.in.peek().tries.over(disks); }
            } catch (IOException | RuntimeException noAnswer) { }
        }
        void settle() { if (disks.get(HomeTrust.FILE) == null) on(book().settle(first), false); pay(); }
        // what this build does (the replays of a review run the same orders on the build it was made on)
        boolean pay() {
            return HomeSwitch.pay(disks, book(), new HomeSwitch.Tv() {
                public String home() { return tv.roleHolder + "/.Home"; }
                public boolean on(String p) { return !tv.off.contains(p); }
            });
        }
        @Override public void undone() { pay(); book().clear(); }
        boolean reapply() throws IOException { return engine().reapplyHomeRole(() -> tvTook); }

        /** «تراجع» */
        void undo() {
            Proc p = home;
            for (Actor a : actors) if (a.in.peek() == p && (a.op.equals("undo") || a.op.equals("setup"))) return;   // SetupRunner: one run at a time
            spawn(p, "undo", () -> { cur.sees = true; try { if (engine().undo().status == SetupEngine.Status.DONE) ask(0, () -> { undone(); return 1; }); } catch (IOException | RuntimeException gone) { } });
        }
        /** the TV took Home by itself: SetupHook gives it back once, unless the person chose */
        void lost() {
            if (!oursHolds() || !trust().mayTake()) return;
            tv.roleHolder = front = tv.stockPkg; tv.top = null; tvTook = true;
            spawn(home, "reapply", () -> { pause(some(chance(0.3) ? 60_000 : 3_000)); if (tvTook) try { reapply(); } catch (IOException | RuntimeException gone) { } });
        }
        /** optimize/restore-home.sh on the computer */
        void computer() { tv.off.clear(); tv.roleHolder = front = tv.stockPkg; tv.top = null; tvTook = false; }
        HomeTrust first = HomeTrust.of(HomeTrust.State.NONE);

        /** HomeDoor.warm: the start of our home's process, from Home or from its tile */
        void warm(Proc p) { if (p.warm) return; p.warm = true; ask(0, () -> { settle(); if (trust().owed()) book().due(""); return 1; }); }

        /** Home: Android opens who holds it; ours asks HomeDoor */
        void press() {
            if (!oursHolds()) { front = tv.roleHolder; tv.top = null; Proc p = home; if (p.trial.stage() == HomeTrial.Stage.HOME) p.trial.away(); return; }
            Proc p = home;
            spawn(p, "press", () -> {
                warm(p);
                pause(100);
                HomeTrust t = trust(), l = p.trial.asked(t);
                if (l != t) ask(false, () -> book().asked());
                HomeTrust raw = HomeTrust.parse(disks.get(HomeTrust.FILE));
                if (l.state == HomeTrust.State.FAILED && !l.owed() && raw.state == HomeTrust.State.TRIAL) ask(false, () -> on(book().due(raw.get("id")), true));
                int d = PassRule.decide(true, l, false, !tv.off.contains(tv.stockPkg), false);
                door = d;
                if (d == PassRule.PASS) openStock();
                else front = US;
                if (d == PassRule.SHOW) p.trial.homeCame();
                if (d == PassRule.ASK && p.trial.takeHand()) p.trial.runByHand(this);
            });
        }
        int door = -1;
        boolean oursHolds() { return tv.roleHolder.equals(US); }
        void person(String why) { spawn(rescue, "person", () -> on(book().fail("", why), true)); }

        // ---- SetupHost
        @Override public boolean trialOffered(boolean t) { return true; }
        @Override public String trialStart(long ms) { cur.sees = true; return ask("", () -> book().start(ms)); }
        @Override public boolean trialArm(String id, long ms) { return ask(false, () -> book().extend(id, ms)); }
        @Override public boolean trialNote(String id, String k, String v) { return ask(false, () -> book().field(id, k, v)); }
        @Override public boolean trialPass(String id) { return ask(false, () -> book().pass(id)); }
        @Override public void trialFail(String id, String step) { ask(false, () -> on(book().fail(id, step), true)); }
        @Override public void trialNotTaken() { ask(false, () -> book().asked()); openStock(); }
        @Override public boolean homeCatchOn() { return true; }

        /** the setup's home step, in the home's process */
        void setup() {
            Proc p = home;
            for (Actor a : actors) if (a.in.peek() == p && (a.op.equals("undo") || a.op.equals("setup"))) return;
            if (p.trial.stage() != HomeTrial.Stage.NONE) return;
            spawn(p, "setup", () -> {
                cur.sees = true;
                SetupEngine e = engine();
                SetupRunner.Context c = new SetupRunner.Context(e, adb(), disks, new SetupRunner.Options(), x -> { }, new SetupRunner(), this);
                try { if (trust().mayTake()) e.home(); else p.trial.run(c); } catch (IOException | RuntimeException gone) { }
            });
        }

        /** the person in front of the trial: does what it asks, or says no, or is gone. By the stage, from the run's own dice */
        String does = "";
        HomeTrial.Stage seen = HomeTrial.Stage.NONE; long since;
        @Override public void sleep(int ms) {
            HomeTrial t = cur.in.peekLast().trial;
            HomeTrial.Stage s = t.stage();
            if (s != seen) { seen = s; since = now; does = !wild ? "yes" : r.nextInt(20) < 17 ? "yes" : r.nextBoolean() ? "no" : "gone"; }
            pause(ms);
            if (s == HomeTrial.Stage.NONE || s == HomeTrial.Stage.WORKING || t.stage() != s || now - since < 3_000 || does.equals("gone")) return;
            if (does.equals("no")) { t.no(); return; }
            if (HomeTrial.home(s)) { since = now; press(); } else if (s != HomeTrial.Stage.WAIT) t.done(s);
        }

        // ---- the end
        /** nothing goes wrong any more: everybody finishes, every alarm that is set comes */
        void calm() {
            quiet = true; adb = true; disk = true;
            for (int i = 0; i < 400 && (actors.size() > 1 || !events.isEmpty() || giveBack != null || ofTrial != null); i++) pause(60_000);
        }
        /** "" or what is wrong */
        String wrong() {
            if (broke != null) { java.io.StringWriter w = new java.io.StringWriter(); broke.printStackTrace(new java.io.PrintWriter(w)); return "broke " + w; }
            if (!moved.isEmpty()) return moved;
            if (giveBack != null || ofTrial != null) return "an alarm that never ends, word=" + (giveBack != null ? giveBack.word : ofTrial.word);
            spawn(home, "start", () -> { home.warm = false; warm(home); }); press(); pause(5_000); calm();   // the next start of our app
            if (trust().owed() && !oursHolds() && java.util.Collections.disjoint(tv.off, java.util.Arrays.asList(tv.stockPkg, "com.vendor.keys"))) return "the TV is as it was and the debt is open";
            door = -1; press(); pause(5_000);
            if (door == PassRule.ASK) { pause(1_800_000); calm(); press(); pause(5_000); }   // ours was picked by hand and never tried: the trial is offered once, to its end
            HomeTrust t = trust();
            boolean works = front.equals(US) ? oursHolds() && t.mayAnswer() : !front.isEmpty() && !tv.off.contains(front);
            String w = (works ? "" : "no home that works in front (" + front + ") ") + (t.state == HomeTrust.State.FAILED && oursHolds() ? "ours holds Home after FAILED" : "");
            for (Proc p : new Proc[] {home, rescue}) kill(p);
            for (int i = 0; i < 100 && actors.size() > 1; i++) pause(1_000);
            return w.isEmpty() ? "" : w + " state=" + t.state + " owed=" + t.owed() + " holder=" + tv.roleHolder + " alarms=" + alarms;
        }
    }

    // ---------------------------------------------------------------- the storm

    static Tv storm(long seed) {
        Tv w = new Tv(seed, true);
        int kind = w.r.nextInt(5);
        String journal = "{\n  \"state\": \"done\",\n  \"stock\": \"" + w.tv.stockPkg + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + w.tv.stockPkg + "\"\n}\n";
        if (w.r.nextInt(4) == 0) w.tv.sdk = "28";
        if (kind < 2) { w.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text()); w.setup(); }
        else if (kind < 4) {   // ours is the home: passed, or from before 4.4 (then the first look is still to come)
            w.tv.roleHolder = US; w.front = US; w.disks.files.put("home-switch.json", journal);
            w.disks.files.put(SetupEngine.HOME_WANTED, "1");
            if (w.r.nextBoolean()) { w.disks.files.put("disabled-by-us.txt", "com.vendor.keys\n"); w.tv.off.add("com.vendor.keys"); }
            if (kind == 2) w.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.PASSED).with("id", "old").text());
            else { w.first = HomeTrust.first(true, HomeTrust.Holder.OURS, "done"); w.spawn(w.rescue, "first", w::settle); }
        } else { w.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text()); w.tv.roleHolder = US; w.press(); }
        long last = 0;
        for (int i = 3 + w.r.nextInt(8); i > 0; i--) {
            long t = w.some(w.r.nextInt(3) == 0 ? 60_000 : 900_000);
            last = Math.max(last, t);
            int what = w.r.nextInt(17);
            w.at(t, () -> {
                w.say("event " + what);
                switch (what) {
                    case 0: w.kill(w.home); break;
                    case 1: w.kill(w.rescue); break;
                    case 2: w.power(); break;
                    case 3: w.adb = false; w.at(w.some(600_000), () -> w.adb = true); break;
                    case 4: w.disk = false; w.at(w.some(200_000), () -> w.disk = true); break;
                    case 5: case 6: w.person("person"); break;
                    case 7: w.pick(OTHER); break;
                    case 8: if (!w.tv.off.contains(w.tv.stockPkg)) w.pick(w.tv.stockPkg); break;
                    case 9: w.press(); break;
                    case 10: w.setup(); break;
                    case 11: case 12: w.lost(); break;
                    case 13: w.undo(); break;
                    case 14: w.computer(); break;
                    case 15: if (w.oursHolds()) { w.lost(); w.at(w.some(20_000), () -> w.pick(OTHER)); } break;
                    default: if (w.ofTrial != null) w.fire(w.ofTrial.word); else if (w.giveBack != null) w.fire(w.giveBack.word); break;   // early
                }
            });
        }
        w.pause(Math.max(last, 900_000) + w.some(300_000));
        w.calm();
        return w;
    }

    // ---------------------------------------------------------------- what Codex found, played by hand

    static Tv passed(boolean wanted) {
        Tv w = new Tv(1, false);
        w.tv.roleHolder = US; w.front = US;
        w.disks.files.put("home-switch.json", "{\n  \"state\": \"done\",\n  \"stock\": \"" + w.tv.stockPkg + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + w.tv.stockPkg + "\"\n}\n");
        w.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.PASSED).with("id", "old").text());
        return w;
    }

    static void replays() {
        // 1: the command that gives us Home stands still for a minute; the trial fails meanwhile; the setup is killed the moment the command lands (and, "after", it is killed before that)
        for (String how : new String[] {"at", "before"}) {
            Tv w = new Tv(1, false);
            w.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text());
            w.stallCmd = HomeSwitch.US_ROLE; w.stallMs = 60_000;
            w.whenStalled = () -> { w.at(1_000, () -> w.person("person")); if (how.equals("before")) w.at(2_000, () -> w.kill(w.home)); };
            w.whenLanded = () -> w.kill(w.home);
            w.setup(); w.pause(600_000); w.calm();
            String e = w.wrong();
            System.out.println("R1_" + how + " " + w.trust().state + " ours=" + w.oursHolds() + " " + e);
        }
        // 2: the write of PASSED stands still over the trial's end; its alarm comes
        Tv p = passed(true);
        String[] id = {""}; boolean[] said = {false};
        p.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text());
        p.spawn(p.rescue, "start", () -> { id[0] = p.book().start(10_000); p.pause(5_000); p.stallPut = HomeTrust.FILE; p.stallMs = 40_000; p.whenStalled = () -> { p.whenStalled = null; p.stallPut = HomeTrust.FILE; }; said[0] = p.book().pass(id[0]); });
        p.pause(120_000); p.calm();
        System.out.println("R2 passed=" + said[0] + " " + p.trust().state + " " + p.wrong());
        // 3: a working 4.3.x TV is updated; the first look's process is killed at each of its writes, and comes again
        StringBuilder b = new StringBuilder("R3");
        for (String at : new String[] {HomeTrust.FILE, "home-trial-known.txt"}) {
            Tv w = passed(true);
            w.disks.files.remove(HomeTrust.FILE);
            w.first = HomeTrust.first(true, HomeTrust.Holder.OURS, "done");
            w.killPut = at;
            w.spawn(w.rescue, "first", w::settle); w.pause(10_000);
            w.spawn(w.rescue, "again", w::settle); w.pause(10_000);
            b.append(' ').append(w.trust().state);
        }
        System.out.println(b);
        // 6: an app that does not come on again; a new trial before the next try
        Tv d = passed(true);
        d.disks.files.put("disabled-by-us.txt", "com.vendor.keys\n"); d.tv.off.add("com.vendor.keys"); d.tv.stuck.add("com.vendor.keys");
        d.person("person"); d.pause(20_000);
        String[] id6 = {""};
        d.spawn(d.rescue, "trial", () -> { id6[0] = d.book().start(60_000); if (!id6[0].isEmpty()) d.book().pass(id6[0]); });
        d.pause(1_000); d.tv.stuck.clear(); d.calm();
        System.out.println("R6 started=" + !id6[0].isEmpty() + " ledger=" + String.valueOf(d.disks.get("disabled-by-us.txt")).trim() + " owed=" + d.trust().owed() + " " + d.wrong());
        // 8: the counter is never written, the adb is gone
        Tv c = passed(true); c.adb = false;
        c.person("person"); c.pause(20_000); c.disk = false; c.pause(48 * 3_600_000L);
        System.out.println("R8 alarms=" + c.alarms + " set=" + (c.giveBack != null));
        Tv v = new Tv(1, false); boolean[] began = {false};
        v.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text());
        v.spawn(v.rescue, "trial", () -> { began[0] = !v.book().start(60_000).isEmpty(); v.disk = false; }); v.pause(48 * 3_600_000L);
        System.out.println("R8b began=" + began[0] + " bounded=" + (v.alarms > 10 && v.alarms <= 80) + " set=" + (v.giveBack != null || v.ofTrial != null) + " mayAnswer=" + v.trust().mayAnswer());
        // found by the storm: an alarm came, and the process is killed before the next one is set
        Tv q = passed(true); q.adb = false; q.person("person"); q.pause(20_000); q.killPut = "home-retries.txt"; q.pause(60_000); q.calm();
        System.out.println("R10 " + q.trust().state + " ours=" + q.oursHolds() + " owed=" + q.trust().owed());
        // the tries ran out; then «تراجع» restores the TV, or a computer does and our app starts: a new trial may start
        for (String how : new String[] {"undo", "computer"}) {
            Tv u = passed(true); u.adb = false; u.person("person"); u.pause(48 * 3_600_000L);
            boolean out = u.giveBack == null && u.trust().owed(); String[] idu = {""};
            u.adb = true; if (how.equals("undo")) u.undo(); else { u.computer(); u.spawn(u.rescue, "start", u::settle); }
            u.pause(120_000); u.spawn(u.rescue, "trial", () -> idu[0] = u.book().start(60_000)); u.pause(1_000);
            System.out.println("R11_" + how + " out=" + out + " trial=" + !idu[0].isEmpty() + " tries=" + String.valueOf(u.disks.get("home-retries.txt")).trim());
        }
        // a failure's alarm that comes after its trial passed; and the person's own word, after a new trial passed
        Tv m = new Tv(1, false); String[] idm = {""};
        m.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text());
        m.spawn(m.rescue, "trial", () -> { idm[0] = m.book().start(60_000); m.book().pass(idm[0]); }); m.pause(1_000);
        m.alarms = 0; m.fire(HomeBook.FAIL + idm[0]); m.pause(3_600_000); int one = m.alarms;
        System.out.println("R12 alarms=" + one + " set=" + (m.giveBack != null) + " " + m.trust().state);
        // 9: no to the trial by hand, and the disk takes no word; Home again; then the disk is well
        Tv n = new Tv(1, false);
        n.disks.files.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text()); n.tv.roleHolder = US; n.disk = false;
        n.press(); n.pause(1_000); int first = n.door; n.home.trial.no(); n.pause(5_000);
        n.press(); n.pause(5_000); int second = n.door; n.disk = true; n.press(); n.pause(5_000); n.press(); n.pause(5_000);
        System.out.println("R9 first=" + (first == PassRule.ASK) + " again=" + (second == PassRule.ASK) + " written=" + "1".equals(n.trust().get("asked")) + " front=" + n.front.equals(n.tv.stockPkg));
    }

    public static void main(String[] a) {
        HomeKeep.tested = SetupLists.TESTED_TVS;
        SetupEngine.KEEP_STOCK_ON = true;
        if (a[0].equals("replay")) { replays(); System.exit(0); }
        long from = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]), bad = 0;
        Tv.LOG = count == 1;
        java.util.TreeMap<String, Integer> ends = new java.util.TreeMap<>();
        for (long s = from; s < from + count; s++) {
            Tv w = storm(s);
            String e = w.wrong();
            if (Tv.LOG) System.out.println(w.log);
            if (!e.isEmpty() && bad++ < SHOW) System.out.println("BAD seed " + s + ": " + e);
            ends.merge(w.trust().state + (w.oursHolds() ? "/ours" : "/other"), 1, Integer::sum);
        }
        System.out.println("STORM seeds " + from + " to " + (from + count - 1) + " orders=" + count + " bad=" + bad + " " + ends);
        System.exit(0);
    }
}
