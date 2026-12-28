package sa.urtv.home;

import java.util.function.Consumer;

/** StartRule for real: tests/start_rule_test.py compiles it with the rule and runs it. «name<tab>ok|what came instead» a line. */
public final class StartRuleRun {
    private static void check(String name, Object got, Object want) { System.out.println(name + "\t" + (String.valueOf(want).equals(String.valueOf(got)) ? "ok" : got + ", wanted " + want)); }

    private static final long S = 1000, M = 60 * S, H = 60 * M;
    private static final String[] WORD = {"no", "wait", "net", "runs", "sleeps", "open", "gone"};

    /** one evening: the wake, what stands, and the second-by-second looks */
    private static final class Tv {
        StartRule.Wake w;
        final StartRule.Now n = new StartRule.Now();
        long t;
        Tv(StartRule.Wake w, long t) { this.w = w; this.t = t; n.there = StartRule.THERE; }
        String look() { return WORD[StartRule.look(w, n, t)]; }
        /** the looks over {@code ms}, half a second apart, each word once as it changes, with the second it came in */
        String run(long ms) {
            StringBuilder b = new StringBuilder();
            String last = "";
            for (long end = t + ms, from = t; t <= end; t += 500) {
                String s = look();
                if (!s.equals(last)) b.append(b.length() == 0 ? "" : " ").append(s).append('@').append((t - from) / 1000f);
                last = s;
                if (s.equals("no") || s.equals("open") || s.equals("gone")) break;
            }
            return b.toString().replace(".0", "");
        }
        Tv with(Consumer<StartRule.Now> c) { c.accept(n); return this; }
    }

    /** a TV that slept the night with our home in front and came on at {@code at} */
    private static Tv morning(long at) {
        StartRule.Wake w = StartRule.woke(at - 8 * H, true, at);
        StartRule.front(w, false, at);
        return new Tv(w, at);
    }
    private static Tv receiver() { return morning(20 * H).with(n -> n.source = true); }
    private static Tv youtube() { return morning(20 * H).with(n -> { n.needsNet = true; n.online = true; }); }

    public static void main(String[] a) {
        // ---- the whole of it
        check("the box comes after two seconds, runs five and opens", receiver().run(30 * S), "wait@0 runs@2 open@7");
        check("an app with the internet there: the same", youtube().run(30 * S), "wait@0 runs@2 open@7");
        Tv tv = receiver();
        tv.run(30 * S);
        tv.t += 5 * S;
        check("once per wake: after it opened nothing comes again", tv.run(H), "no@0");
        StartRule.left(tv.w); StartRule.front(tv.w, false, tv.t);
        check("nor when they come back from it", tv.run(H), "no@0");

        // ---- what a wake is
        check("a standby of a minute is not a new wake", StartRule.woke(H, true, H + M) == null, true);
        check("nor one of two minutes less a second", StartRule.woke(H, true, H + 2 * M - S) == null, true);
        check("two minutes are", StartRule.woke(H, true, H + 2 * M) != null, true);
        check("a wake nobody heard the sleep of is not one", StartRule.woke(-1, true, H) == null, true);
        check("a sleep from another start of the TV is not one", StartRule.woke(9 * H, true, H) == null, true);
        check("the TV's start: the first process of ours, a minute after it", StartRule.started(false, false, M) != null, true);
        check("our process started again in the same start is not", StartRule.started(true, false, M) == null, true);
        check("the power was just cut and no key came to the home before it: the remote may be dead, the home stays", StartRule.started(false, true, M) == null, true);
        StartRule.Wake o = StartRule.started(false, false, M);
        boolean before = StartRule.waits(o);
        StartRule.front(o, false, M + 5 * S);
        check("a page that comes over the home by itself waits while the wake is open, not before our home is there", !before && StartRule.waits(o), true);
        StartRule.pressed(o, true, M + 9 * S);
        check("and no longer once somebody pressed a button, nor with no wake at all", !StartRule.waits(o) && !StartRule.waits(null), true);
        check("a process that starts an hour after the TV did is not", StartRule.started(false, false, H) == null, true);
        StartRule.Wake blink = StartRule.woke(H, true, 9 * H);
        long off = StartRule.slept(blink, H, 9 * H + 4 * S);
        check("a TV that goes dark for a second as it wakes: the sleep before it goes on", StartRule.woke(off, true, 9 * H + 5 * S) != null, true);
        check("dark again after a minute is a sleep of its own", StartRule.slept(blink, H, 9 * H + M), 9 * H + M);
        blink.spent = true;
        check("and one after it opened something too", StartRule.slept(blink, H, 9 * H + 9 * S), 9 * H + 9 * S);

        // ---- who brought the home
        StartRule.Wake w = StartRule.woke(H, false, 9 * H);
        StartRule.front(w, false, 9 * H + 3 * S);
        check("they slept on an app and the TV wakes on the home: it is the wake's", w.arrived, true);
        w = StartRule.woke(H, false, 9 * H);
        StartRule.front(w, false, 9 * H + 6 * S);
        check("the TV woke on the app and they came home six seconds later: never", w.arrived + " " + w.spent, "false true");
        w = StartRule.woke(H, false, 9 * H);
        StartRule.front(w, true, 9 * H + 3 * S);
        check("the Home button after three seconds: never", w.spent, true);
        w = StartRule.woke(H, true, 9 * H);
        StartRule.front(w, true, 9 * H + S);
        check("the Home button that woke the TV is the wake's", w.arrived, true);
        w = StartRule.woke(H, true, 9 * H);
        StartRule.front(w, false, 9 * H + 25 * S);
        check("our home slept and a slow TV brings it after 25 seconds: it is", w.arrived, true);
        w = StartRule.woke(H, true, 9 * H);
        StartRule.front(w, false, 9 * H + 40 * S);
        check("after 40 seconds it is a person", w.spent, true);
        w = StartRule.started(false, false, 40 * S);
        StartRule.front(w, false, 100 * S);
        check("a weak TV draws the home a minute after its process: the start's", w.arrived, true);
        w = StartRule.started(false, false, 40 * S);
        StartRule.front(w, false, 40 * S + 2 * M);
        check("the maker's home, and ours two minutes later: a person", w.spent, true);
        StartRule.Wake b = StartRule.started(false, false, 40 * S);
        check("our tile, a page of ours: a person", StartRule.person(b, false, false, false, false, false, 45 * S), true);
        check("the Home button, as Android marks it: a person", StartRule.person(b, true, true, false, false, false, 45 * S), true);
        check("the TV itself: not", StartRule.person(b, true, false, false, false, false, 45 * S), false);
        check("Android asks for the home twice at a start: not", StartRule.person(b, true, false, false, true, false, 44 * S), false);
        check("asked while it is in front, later: somebody pressed Home", StartRule.person(b, true, false, false, true, false, 70 * S), true);
        check("we brought it ourselves after the start: not, even through the Home button", StartRule.person(b, true, true, true, true, false, 60 * S), false);
        check("Home on a home that is in front, after a sleep: a person", StartRule.person(StartRule.woke(H, true, 9 * H), true, false, false, true, false, 9 * H + 4 * S), true);

        check("Android asks twice at a start, but with the box up the press is the box's (R-1310)", StartRule.person(b, true, false, false, true, true, 44 * S), true);
        check("and what we brought ourselves takes no box away", StartRule.person(b, true, true, true, true, true, 60 * S), false);

        // ---- it was left before it opened
        tv = receiver();
        tv.run(3 * S);
        StartRule.left(tv.w);
        check("another app came over the box: it waits for nothing", tv.look(), "no");
        tv.t += 20 * S;
        StartRule.front(tv.w, false, tv.t);
        check("and back from that app it does not come", tv.run(M), "no@0");
        w = StartRule.started(false, false, 30 * S);
        StartRule.front(w, false, 35 * S);
        StartRule.left(w);
        StartRule.front(w, false, 45 * S);
        tv = new Tv(w, 45 * S).with(n -> n.source = true);
        check("at a start the maker's page covers ours for a while and the TV brings it back: it goes on", tv.run(30 * S), "runs@0 open@5");

        // ---- any button
        tv = receiver();
        tv.run(4 * S);
        check("a button while the box is up is the box's alone", StartRule.pressed(tv.w, true, tv.t), true);
        check("and the home stays for the whole wake", tv.run(H), "no@0");
        tv = receiver();
        check("the button that woke the TV stops nothing", StartRule.pressed(tv.w, false, tv.t + S) + " " + tv.run(30 * S), "false wait@0 runs@2 open@7");
        tv = morning(20 * H).with(n -> { n.source = true; n.busy = true; });
        tv.run(5 * S);
        check("somebody is at it before the box came: it is their button, and no box comes", StartRule.pressed(tv.w, false, tv.t) + " " + tv.look(), "false no");
        tv = youtube().with(n -> n.online = false);
        tv.run(6 * S);
        check("a button stops the wait for the internet too", StartRule.pressed(tv.w, true, tv.t) + " " + tv.look(), "true no");
        check("no wake, no press of ours", StartRule.pressed(null, false, H), false);

        // ---- never
        tv = receiver().with(n -> n.never = true);
        check("kids mode, the watching time over, guests, a light start, a setup: never", tv.run(M), "no@0");
        tv.n.never = false;
        check("nor when that ends later in the same wake", tv.run(M), "no@0");
        tv = receiver();
        tv.run(4 * S);
        tv.n.never = true;
        check("the children's time ends while the line runs: it stops", tv.look(), "no");

        // ---- first the adhan, a page, a question
        tv = receiver().with(n -> n.prayer = true);
        check("the adhan first", tv.run(4 * M), "wait@0");
        tv.n.prayer = false;
        check("then the box", tv.run(30 * S), "runs@0 open@5");
        tv = receiver();
        tv.run(4 * S);
        tv.n.prayer = true;
        check("the adhan begins while the line runs: the box steps aside", tv.look(), "wait");
        tv.n.prayer = false;
        tv.t += 3 * M;
        check("and begins again from its start", tv.run(30 * S), "runs@0 open@5");
        tv = receiver().with(n -> n.busy = true);
        check("a page or a question that stands ten minutes: nothing opens any more", tv.run(H), "wait@0 no@600.5");

        // ---- the internet
        tv = youtube().with(n -> n.online = false);
        check("no internet: the box says so for twenty seconds, then the app says its own", tv.run(M), "wait@0 net@2 runs@22 open@27");
        tv = youtube().with(n -> n.online = false);
        tv.run(7 * S);
        tv.n.online = true;
        check("it came: the line runs at once", tv.run(M), "runs@0 open@5");
        tv = youtube();
        tv.run(3 * S);
        tv.n.online = false;
        check("lost while the line runs: no going back and forth", tv.run(M), "runs@0 open@3.5");
        check("a source waits for no internet", receiver().with(n -> { n.needsNet = true; n.online = false; }).run(M), "wait@0 runs@2 open@7");
        check("an app that uses none neither", morning(20 * H).run(M), "wait@0 runs@2 open@7");

        // ---- a source whose device sleeps
        tv = receiver().with(n -> n.asleep = true);
        check("the device is off: the box says it for a minute, and the home stays", tv.run(H), "wait@0 sleeps@2 no@62");
        tv = receiver().with(n -> n.asleep = true);
        tv.run(20 * S);
        tv.n.asleep = false;
        check("they turned it on: it opens", tv.run(M), "runs@0 open@5");
        check("a TV that says nothing about the device opens it", receiver().with(n -> n.asleep = false).run(M), "wait@0 runs@2 open@7");

        // ---- not there
        tv = morning(20 * H).with(n -> n.there = StartRule.LOST);
        check("the app is gone: no box, and after twenty seconds it is said, once", tv.run(M) + " " + tv.look(), "wait@0 gone@22 no");
        tv = morning(20 * H).with(n -> n.there = StartRule.LOST);
        tv.run(8 * S);
        tv.n.there = StartRule.THERE;
        check("it was only being updated: it opens", tv.run(M), "runs@0 open@5");
        tv = receiver().with(n -> n.there = StartRule.AWAY);
        check("a source the TV has not listed: twenty seconds in silence, then nothing", tv.run(M), "wait@0 no@22");
        tv = receiver().with(n -> n.there = StartRule.AWAY);
        tv.run(9 * S);
        tv.n.there = StartRule.THERE;
        check("the TV lists it late: it opens", tv.run(M), "runs@0 open@5");
        check("nobody has looked yet: it waits", morning(20 * H).with(n -> n.there = StartRule.UNKNOWN).run(5 * S), "wait@0");

        // ---- the line
        tv = receiver();
        check("before the box the line is whole", tv.w.gone(tv.t), 0.0f);
        tv.run(2 * S);
        check("half of it after two seconds and a half", tv.w.gone(tv.w.ran + 2500), 0.5f);
        check("never more than all", tv.w.gone(tv.w.ran + H), 1.0f);
        check("no wake: nothing to look at", WORD[StartRule.look(null, new StartRule.Now(), H)], "no");
    }
}
