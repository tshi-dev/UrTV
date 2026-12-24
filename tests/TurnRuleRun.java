package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TimeZone;

/** For tests/turn_rule_test.py: TurnRule.java beside KidsDay.java, WatchRule.java and WatchClock.java, joined as WatchTime joins them. Prints one line per check: name TAB ok. */
public final class TurnRuleRun {
    static final long MIN = 60_000L, HOUR = 60 * MIN;

    static void check(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "FAIL")); }

    /** a TV with a real time, a clock somebody may move, a screen and the one alarm */
    static final class Tv {
        long real = 1_800_000_000_000L, moved, started = real - 3 * HOUR, alarm = -1;
        boolean wake, screen = true, adhan, guests, pin, kids, asleep;
        int boot = 5, looks;
        WatchRule.State s = new WatchRule.State();
        KidsDay.Day d = new KidsDay.Day();
        TurnRule.State t = new TurnRule.State();
        String said = "";
        long told;

        WatchRule.Now now() {
            WatchRule.Now n = new WatchRule.Now();
            n.wall = real + moved; n.up = real - started; n.boot = boot; n.auto = true; n.pin = pin; n.adhan = adhan; n.zone = TimeZone.getTimeZone("Asia/Riyadh");
            n.kidsMode = kids && pin; n.using = screen;
            return n;
        }
        long clock() { WatchRule.Now n = now(); return s.clock.now(n.wall, n.up, n.boot, n.auto); }
        Tv look() {
            looks++;
            s = WatchRule.parse(WatchRule.line(s));   // what is kept is all there is
            d = KidsDay.parse(KidsDay.line(d));
            t = TurnRule.parse(TurnRule.line(t));
            WatchRule.Now n = now();
            WatchRule.Do o = KidsDay.look(d, s, n);
            TurnRule.Do turn = TurnRule.look(t, n, s.clock.at, s.over == 0 && d.asked == 0 && !o.end && !o.off && !guests, o.warn > 0);
            if (turn.next >= 0 && (o.next < 0 || turn.next < o.next && (n.using || !o.wake))) o.next = turn.next;
            if (o.warn > 0) said += "w" + o.warn + " ";
            if (o.page) said += "page ";
            if (o.end) said += "end ";
            if (turn.now != null) { said += turn.was + ">" + turn.now + " "; told = real; }
            if ((o.end || o.off) && screen) { said += "off "; screen = false; }
            alarm = o.next < 0 ? -1 : real + o.next;
            wake = o.wake;
            return this;
        }
        boolean hears() { return alarm >= 0 && !(asleep && !screen && !wake); }
        Tv pass(long ms) {
            long until = real + ms;
            while (real < until) {
                boolean rang = hears() && alarm <= until;
                real = rang ? Math.max(real + 1, alarm) : until;
                if (rang) look();
            }
            return this;
        }
        Tv house(int minutes, String... names) {
            List<TurnRule.Person> p = new ArrayList<>();
            for (String x : names) p.add(new TurnRule.Person(x, TurnRule.free(p, p.size())));
            TurnRule.house(t, now(), clock(), p, minutes);
            return this;
        }
        Tv begin(int minutes, String... names) { look(); house(minutes, names); TurnRule.start(t, now(), clock()); return look(); }
        Tv start() { TurnRule.start(t, now(), clock()); return look(); }
        Tv to(int who) { TurnRule.to(t, now(), clock(), who); return look(); }
        Tv watch(int minutes, boolean theirs) { WatchRule.start(s, now(), minutes, theirs); return look(); }
        Tv off(long ms) { screen = false; pass(ms); screen = true; return look(); }
        Tv power(long ms) { real += ms; boot++; started = real - 30_000; look(); return this; }
        int left() { return WatchRule.minutes(TurnRule.left(t, now())); }
        String on() { return TurnRule.on(t).name; }
    }

    static Tv tv() { return new Tv(); }

    public static void main(String[] a) {
        off();
        turns();
        beside();
        away();
        people();
        many();
    }

    static void off() {
        Tv v = tv().look();
        check("nobody chosen: nothing is kept, nothing is looked at", TurnRule.line(v.t).isEmpty() && v.alarm < 0);
        v.house(20, "سارة", "فهد").look();
        check("names alone start nothing", !v.t.on && v.alarm < 0 && v.pass(3 * HOUR).said.isEmpty());
        v = tv().begin(20, "سارة");
        check("one name is no turn", !v.t.on && v.alarm < 0);
        v = tv().begin(20, "سارة", "فهد").pass(5 * MIN);
        TurnRule.off(v.t);
        v.look();
        check("turned off: no more looks, and nothing is told", v.alarm < 0 && v.pass(2 * HOUR).said.isEmpty());
        check("turned off: the names stay, and the one after is the first next time", v.t.people.size() == 2 && v.on().equals("فهد"));
        v.start();
        check("turned on again: a whole turn", v.on().equals("فهد") && v.left() == 20);
        v = tv().begin(0, "سارة", "فهد");
        check("with no time nothing is looked at", v.t.on && v.alarm < 0 && v.pass(5 * HOUR).said.isEmpty() && v.on().equals("سارة"));
    }

    static void turns() {
        Tv v = tv().begin(20, "سارة", "فهد", "نورة");
        check("the first turn begins with the press", v.on().equals("سارة") && v.left() == 20 && TurnRule.after(v.t).name.equals("فهد"));
        v.pass(8 * MIN);
        check("what is left goes down", v.left() == 12);
        v.pass(12 * MIN);
        check("at its end the next one is on, told once", v.said.equals("سارة>فهد ") && v.on().equals("فهد") && v.left() == 20);
        check("told at the end itself, not a minute after", v.told - 1_800_000_000_000L == 20 * MIN);
        v.pass(41 * MIN);
        check("round and round", v.said.equals("سارة>فهد فهد>نورة نورة>سارة ") && v.on().equals("سارة"));
        v.to(1);
        check("a press: the next one has a whole turn, and nothing is told", v.on().equals("فهد") && v.left() == 20 && v.said.length() == "سارة>فهد فهد>نورة نورة>سارة ".length());
        v = tv().begin(0, "سارة", "فهد");
        v.to(v.t.who + 1);
        check("with no time a press is all there is", v.on().equals("فهد") && v.alarm < 0);
        v.to(v.t.who + 1);
        check("and after the last comes the first", v.on().equals("سارة"));
        v = tv().begin(15, "سارة", "فهد").pass(14 * MIN);
        v.adhan = true;
        v.pass(4 * MIN);
        check("the adhan first: nothing is told over it", v.said.isEmpty() && v.on().equals("سارة"));
        v.adhan = false;
        v.pass(MIN);
        check("then it is told", v.said.equals("سارة>فهد "));
        v = tv().begin(15, "سارة", "فهد");
        v.adhan = true;
        v.pass(HOUR);
        check("an adhan that never ends does not hold a turn for good", v.said.startsWith("سارة>فهد "));
    }

    static void beside() {
        Tv v = tv().watch(60, false);
        v.begin(20, "سارة", "فهد");
        long end = v.s.end;
        v.pass(45 * MIN);
        check("the watching time is not moved by any turn", v.s.end == end && v.said.equals("سارة>فهد فهد>سارة w15 "));
        v.pass(16 * MIN);
        check("its end is the end: no turn is told with it or after it", v.said.equals("سارة>فهد فهد>سارة w15 w5 w1 end off ") && v.pass(2 * HOUR).said.endsWith("off "));
        v = tv().watch(30, false);
        v.begin(15, "سارة", "فهد").pass(15 * MIN + 20_000);
        check("a kind word of the watching time comes first, the turn's a little after it", v.said.equals("w15 سارة>فهد ") && v.told - 1_800_000_000_000L <= 15 * MIN + 13_000);
        v = tv();
        v.pin = true;
        v.watch(15, true);
        v.begin(30, "سارة", "فهد").pass(20 * MIN);
        check("the children's time was over: the turn stands still", v.s.over > 0 && !v.t.counted && v.said.startsWith("w5 w1 page"));
        int left = v.left();
        v.pass(20 * MIN);
        check("and still so after a while", v.left() == left && !v.said.contains(">"));
        v.screen = true;   // the TV had turned itself off after the moon's page
        WatchRule.more(v.s, v.now(), 30);
        v.look();
        v.pass(16 * MIN);
        check("a parent gives more: it goes on from there", v.said.contains("سارة>فهد"));
        v = tv().begin(20, "سارة", "فهد").pass(5 * MIN);
        v.guests = true;
        v.look();
        v.pass(30 * MIN);
        check("guests in the house: nothing is counted and nothing is told", v.left() == 15 && v.said.isEmpty());
        v.guests = false;
        v.look();
        v.pass(15 * MIN + 1000);
        check("they left: it goes on", v.said.equals("سارة>فهد "));
        v = tv();
        v.pin = true;
        v.kids = true;
        KidsDay.Day c = new KidsDay.Day();
        c.on = true; c.school = c.weekend = 60;
        v.look();
        KidsDay.choose(v.d, v.s, v.now(), c);
        v.look();
        v.begin(20, "سارة", "فهد").pass(61 * MIN);
        check("the children's every day keeps its own count beside it", v.s.over > 0 && v.said.contains("سارة>فهد") && v.said.contains("page"));
        v = tv().watch(60, false);
        v.begin(20, "سارة", "فهد").pass(5 * MIN);
        v.asleep = true;
        v.screen = false;
        v.pass(56 * MIN);
        check("a sleeping TV is woken for the watching time's end, and not each minute for a turn", v.s.end == 0 && v.looks < 16);
    }

    static void away() {
        Tv v = tv().begin(20, "سارة", "فهد").pass(8 * MIN);
        v.off(30 * MIN);
        check("the screen was off for half an hour: the turn waited", v.on().equals("سارة") && v.left() >= 11 && v.left() <= 12);
        v.off(61 * MIN);
        check("nobody for an hour: the turn that was begun is over, and nothing is told", v.on().equals("فهد") && !v.t.runs && v.said.isEmpty());
        check("the one after waits for a press, with a whole turn, and nothing is looked at", v.left() == 20 && v.alarm < 0 && v.pass(HOUR).left() == 20);
        v.start().pass(20 * MIN);
        check("the press begins it", v.said.equals("فهد>سارة "));
        v = tv().begin(20, "سارة", "فهد").pass(8 * MIN);
        v.asleep = true;
        v.off(14 * HOUR);
        check("the next day it is the one after", v.on().equals("فهد") && !v.t.runs && v.said.isEmpty());
        v = tv().begin(20, "سارة", "فهد").pass(8 * MIN + 20_000).power(3 * MIN);
        check("a power cut of a few minutes: the same turn goes on, a minute lost at most", v.on().equals("سارة") && v.t.runs && v.left() >= 12 && v.left() <= 13);
        v = tv().begin(20, "سارة", "فهد").pass(8 * MIN).power(10 * HOUR);
        check("a power cut until the next day: the one after waits", v.on().equals("فهد") && !v.t.runs);
        v = tv().begin(20, "سارة", "فهد").pass(8 * MIN);
        v.moved = 5 * HOUR;
        v.look();
        v.pass(6 * MIN);
        check("somebody moves the TV's clock: nothing is won or lost", v.on().equals("سارة") && v.left() == 6);
        v.moved = -30 * 24 * HOUR;
        v.look();
        v.pass(6 * MIN + 1000);
        check("back a month: the same", v.said.equals("سارة>فهد "));
        v = tv().begin(20, "سارة", "فهد").pass(20_000);
        v.asleep = true;
        v.off(3 * HOUR);
        check("a turn that was not begun really stays with its owner", v.on().equals("سارة") && v.left() >= 19 && !v.t.runs);
        v = tv().begin(20, "سارة", "فهد");
        for (int i = 0; i < 40; i++) { v.pass(20_000); v.screen = false; v.look(); v.screen = true; v.look(); }
        check("the screen off and on again and again wins nothing", v.left() <= 7);
        v = tv().begin(20, "سارة", "فهد").pass(4 * MIN);
        TurnRule.rest(v.t);
        v.look();
        check("resting: it waits where it was", v.alarm < 0 && v.pass(HOUR).left() == 16 && v.start().pass(16 * MIN).said.equals("سارة>فهد "));
    }

    static void people() {
        Tv v = tv().begin(20, "سارة", "فهد", "نورة").pass(20 * MIN + 1000);
        v.house(20, "نورة", "سارة", "فهد");
        check("the names moved: who is on stays on, and the time too", v.on().equals("فهد") && v.left() == 20 && v.t.runs);
        v.house(20, "نورة", "سارة");
        check("the one who was on is taken out: somebody is on", v.t.on && v.t.runs && v.t.who < 2 && v.left() == 20);
        v.house(30, "نورة", "سارة").look();
        check("another length: a whole turn of it, and it runs", v.left() == 30 && v.t.runs && v.alarm > 0);
        v.house(0, "نورة", "سارة").look();
        check("no time any more: still whose turn it is, and nothing runs", v.t.on && !v.t.runs && v.alarm < 0);
        v.pass(3 * HOUR).house(15, "نورة", "سارة").look();
        check("a time again, hours later: it runs from now", v.t.runs && v.left() == 15);
        v.house(15, "نورة").look();
        check("one name is left: no turns, and nothing falls", !v.t.on && !v.t.runs && v.alarm < 0);
        v.house(15).look();
        check("no name is left: nothing is kept", TurnRule.line(v.t).isEmpty());
        v = tv().begin(45, "أ", "ب", "ج", "د", "هـ", "و", "ز");
        check("six at most", v.t.people.size() == 6);
        v = tv().begin(45, "سارة", "سارة", "Sara", "sara");
        check("one name once", v.t.people.size() == 2);
        List<TurnRule.Person> p = new ArrayList<>(v.t.people);
        int mine = p.get(0).look, theirs = p.get(1).look;
        TurnRule.look(p, 0, theirs);
        check("a character somebody has: the two change places", p.get(0).look == theirs && p.get(1).look == mine && p.size() == 2);
        TurnRule.look(p, 0, 31);
        check("one nobody has: theirs alone", p.get(0).look == 31 && p.get(1).look == mine);
        check("no two begin alike, and the computer comes last", mine != theirs && TurnRule.free(p, 30) == 30 && TurnRule.free(p, 0) != 31);
        check("a name with the line's own signs is kept whole", TurnRule.name(" سارة;|  لولو\n").equals("سارة لولو") && TurnRule.name(null).isEmpty());
        v = tv().begin(20, "a=b", "x:y");
        check("and comes back from the line", TurnRule.parse(TurnRule.line(v.t)).people.get(0).name.equals("a=b") && TurnRule.parse(TurnRule.line(v.t)).people.get(1).name.equals("x:y"));
        check("a broken line is nobody's turn", !TurnRule.parse("on=1;min=x").on && !TurnRule.parse("on=1;who=9;people=1:a").on && !TurnRule.parse("on=1;runs=1;people=:|x").runs);
        TurnRule.State t = TurnRule.parse("on=1;min=17;who=9;left=99999999999;runs=1;people=99:a|-4:b");
        check("numbers out of their place are put right", t.on && t.minutes == 15 && t.who == 0 && t.left == 15 * MIN && t.people.get(0).look == 31 && t.people.get(1).look == 0);
        check("the lengths of the approved words", TurnRule.length(0) == 0 && TurnRule.length(20) == 20 && TurnRule.length(400) == 60 && TurnRule.length(-3) == 0);
    }

    /** 400 families, any order of everything: a turn is never longer than chosen, the watching time never moves, no more than one word at a time, and what is told is true */
    static void many() {
        boolean longer = false, moved = false, lied = false, fell = false, late = false;
        for (int seed = 0; seed < 400; seed++) {
            Random r = new Random(seed);
            Tv v = tv(), plain = tv();
            v.pin = plain.pin = r.nextBoolean();
            int len = TurnRule.LENGTHS[r.nextInt(6)];
            v.look(); plain.look();
            v.begin(len, "أ", "ب", "ج");
            try {
                for (int i = 0; i < 40; i++) {
                    int what = r.nextInt(9), m = 1 + r.nextInt(50);
                    String before = v.said;
                    if (what < 4) { v.pass(m * MIN); plain.pass(m * MIN); }
                    else if (what == 4) { v.off(m * MIN); plain.off(m * MIN); }
                    else if (what == 5) { boolean kids = r.nextBoolean() && v.pin; v.screen = plain.screen = true; v.watch(m, kids); plain.watch(m, kids); }
                    else if (what == 6) { v.to(v.t.who + 1); }
                    else if (what == 7) { v.power(m * MIN); plain.power(m * MIN); }
                    else { v.screen = plain.screen = true; v.start(); plain.look(); }
                    longer |= TurnRule.left(v.t, v.now()) > v.t.minutes * MIN;
                    moved |= Math.abs(v.s.end - plain.s.end) > 90_000 || v.s.over > 0 != plain.s.over > 0;
                    String now = v.said.substring(before.length());
                    if (len == 0) lied |= now.contains(">");
                    for (String w : now.split(" ")) if (w.contains(">")) lied |= w.charAt(0) == w.charAt(2);
                    if (what < 4 && len > 0) late |= now.split(">").length - 1 > m / len + 1;
                }
            } catch (RuntimeException e) { fell = true; }
        }
        check("400 families: no turn is longer than they chose", !longer);
        check("400 families: the watching time ends as it does with no turns", !moved);
        check("400 families: what is told is true, and with no time nothing is", !lied);
        check("400 families: never more turns than fit", !late);
        check("400 families: nothing falls", !fell);
    }
}
