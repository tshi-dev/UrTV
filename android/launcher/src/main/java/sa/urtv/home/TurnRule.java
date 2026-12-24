package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5 «دور مين؟», every rule of it, with no Android in it (tests/TurnRuleRun.java runs it): who is in the house (two to six names, each with one of our drawn characters), how long a
 * turn is, who is on and who comes after. It is a face of «وقت المشاهدة» and not a second timer: WatchTime's one look asks it, its next look is that one's alarm, and it changes
 * nothing of the time that runs. A turn only tells: it locks nothing, ends nothing and never makes the watching time longer.
 *
 * Only what is really watched is counted (WatchRule.Now.using), by the time since the TV's start, so no clock setting moves it, and a TV that lost its power loses a minute at most.
 * Nobody there for an hour or more: a turn that was begun is over, the one after it waits for a press, and nothing is looked at until then.
 */
final class TurnRule {
    private TurnRule() { }

    static final int LEAST = 2, MOST = 6;
    /** our drawn characters (assets/art/people.json, in GamePeople's order); the last one is the computer */
    static final int LOOKS = 32;
    /** the lengths of a turn, in minutes; 0: only whose turn it is */
    static final int[] LENGTHS = {0, 15, 20, 30, 45, 60};
    /** a kind word of the watching time came in the same moment: this one a little after it */
    static final long AFTER = 12_000L;

    static final class Person {
        final String name;
        final int look;
        Person(String name, int look) { this.name = name; this.look = Math.max(0, Math.min(LOOKS - 1, look)); }
    }

    static final class State {
        /** they take turns now. The names stay when it is off, for the next time */
        boolean on;
        final List<Person> people = new ArrayList<>();
        int minutes = 20, who;
        /** what is left of this turn, and whether it was begun: else it waits for a press */
        long left;
        boolean runs;
        /** the last look with somebody at the TV: by its start, and by our clock */
        boolean counted;
        long up, seen;
        int boot, held;
    }

    /** what a look asks for */
    static final class Do {
        /** look again after this long (millis); -1: nothing is waited for */
        long next = -1;
        /** a turn has ended: whose, and who is on now; null: nothing to tell */
        String was, now;
    }

    /** One look, with {@code now} by our own clock. {@code free}: the watching time lets it count (not over, nobody is asked who is there, no guests); {@code word}: a kind word of that time is said now */
    static Do look(State t, WatchRule.Now n, long now, boolean free, boolean word) {
        Do o = new Do();
        if (!ticks(t)) { t.counted = false; return o; }
        boolean here = n.using && free, same = t.boot == n.boot && n.up >= t.up;
        long since = same ? n.up - t.up : Math.abs(now - t.seen);
        if (t.counted && same) t.left = Math.max(0, t.left - (here && since <= KidsDay.CREDIT ? since : Math.min(since, KidsDay.TICK / 2)));   // the screen went off, or the TV slept, somewhere in between
        t.counted = false;
        if (since >= KidsDay.LEFT) {
            if (begun(t)) next(t);
            t.runs = false;
            return o;
        }
        o.next = KidsDay.TICK;
        if (!here) return o;
        mark(t, n, now);
        t.counted = true;
        if (t.left == 0) {
            if ((n.adhan || word) && t.held < WatchRule.ADHAN_TIMES) { t.held++; o.next = n.adhan ? WatchRule.ADHAN : AFTER; return o; }
            o.was = on(t).name;
            next(t);
            o.now = on(t).name;
        }
        o.next = Math.max(500, Math.min(o.next, t.left));
        return o;
    }

    private static void mark(State t, WatchRule.Now n, long now) { t.up = n.up; t.boot = n.boot; t.seen = now; }

    /** there is a turn that counts */
    static boolean ticks(State t) { return t.on && t.runs && t.minutes > 0; }

    /** a minute of it was used: the next start is somebody else's */
    private static boolean begun(State t) { return t.minutes > 0 && t.minutes * WatchRule.MIN - t.left >= WatchRule.MIN; }

    static Person on(State t) { return t.people.get(t.who); }
    static Person after(State t) { return t.people.get((t.who + 1) % t.people.size()); }

    private static void next(State t) { t.who = (t.who + 1) % t.people.size(); full(t); }
    private static void full(State t) { t.left = t.minutes * WatchRule.MIN; t.held = 0; }

    // ---------------------------------------------------------------- what a person does

    /** {@code who} is on now, with a whole turn: «اللي بعده», or a grown-up's choice */
    static void to(State t, WatchRule.Now n, long now, int who) {
        if (!t.on || t.people.isEmpty()) return;
        t.who = Math.floorMod(who, t.people.size());
        full(t);
        go(t, n, now);
    }

    /** the turn that waits begins, or the family starts taking turns */
    static void start(State t, WatchRule.Now n, long now) {
        if (t.people.size() < LEAST) return;
        if (!t.on || t.left <= 0) full(t);
        t.on = true;
        go(t, n, now);
    }

    private static void go(State t, WatchRule.Now n, long now) {
        t.runs = t.minutes > 0;
        t.counted = t.runs && n.using;
        mark(t, n, now);
    }

    /** the turn stands still until a press */
    static void rest(State t) { t.runs = t.counted = false; }

    /** no turns: nothing of it is seen or counted any more. The names stay, and who comes next */
    static void off(State t) {
        if (t.on && !t.people.isEmpty() && begun(t)) next(t);
        rest(t);
        t.on = false;
    }

    /** who is in the house and how long a turn is, as the page has them now. Who is on stays on, also when the names moved; a turn of another length is a whole one */
    static void house(State t, WatchRule.Now n, long now, List<Person> people, int minutes) {
        String was = t.people.isEmpty() ? null : on(t).name;
        int at = t.who;
        t.people.clear();
        for (Person p : people) if (t.people.size() < MOST && !p.name.isEmpty() && find(t.people, p.name) < 0) t.people.add(p);
        int stays = was == null ? -1 : find(t.people, was);
        t.who = stays >= 0 ? stays : t.people.isEmpty() ? 0 : at % t.people.size();   // the one who was on is gone: whoever stands there now
        int m = length(minutes);
        if (m != t.minutes || stays < 0) {
            boolean ran = t.runs || t.on && t.minutes == 0;
            t.minutes = m;
            full(t);
            if (ran) go(t, n, now); else rest(t);
        }
        if (t.people.size() < LEAST) { rest(t); t.on = false; }
    }

    // ---------------------------------------------------------------- the names

    /** a name as it is kept here (KhatmaRule.clean, and none of the signs this line uses itself) */
    static String name(String raw) { return KhatmaRule.clean(raw == null ? "" : raw.replace(';', ' ').replace('|', ' ')); }

    static int find(List<Person> people, String name) {
        for (int i = 0; i < people.size(); i++) if (people.get(i).name.equalsIgnoreCase(name)) return i;
        return -1;
    }

    /** the first character nobody here has, from {@code wish} on */
    static int free(List<Person> people, int wish) {
        for (int k = 0; k < LOOKS; k++) {
            int look = Math.floorMod(wish + k, LOOKS);
            boolean taken = false;
            for (Person p : people) taken |= p.look == look;
            if (!taken) return look;
        }
        return 0;
    }

    /** the person at {@code i} gets this character; whoever had it gets theirs, so no two are alike */
    static void look(List<Person> people, int i, int look) {
        Person me = people.get(i);
        for (int k = 0; k < people.size(); k++) if (k != i && people.get(k).look == look) people.set(k, new Person(people.get(k).name, me.look));
        people.set(i, new Person(me.name, look));
    }

    static int length(int m) { int best = 0; for (int l : LENGTHS) if (Math.abs(l - m) < Math.abs(best - m)) best = l; return best; }

    // ---------------------------------------------------------------- what a screen asks

    /** what is left of this turn, in millis. Changes nothing */
    static long left(State t, WatchRule.Now n) {
        if (!t.counted || t.boot != n.boot || n.up < t.up) return t.left;
        return Math.max(0, t.left - Math.min(n.up - t.up, KidsDay.CREDIT));
    }

    // ---------------------------------------------------------------- kept as one line

    /** "" while nobody was ever chosen */
    static String line(State t) {
        if (t.people.isEmpty()) return "";
        StringBuilder p = new StringBuilder();
        for (Person x : t.people) p.append(p.length() > 0 ? "|" : "").append(x.look).append(':').append(x.name);
        return "on=" + (t.on ? 1 : 0) + ";min=" + t.minutes + ";who=" + t.who + ";left=" + t.left + ";runs=" + (t.runs ? 1 : 0) + ";counted=" + (t.counted ? 1 : 0)
                + ";up=" + t.up + ";seen=" + t.seen + ";boot=" + t.boot + ";held=" + t.held + ";people=" + p;
    }

    /** a line that is empty or broken: nobody takes turns */
    static State parse(String line) {
        State t = new State();
        if (line == null || line.isEmpty()) return t;
        try {
            for (String part : line.split(";")) {
                int eq = part.indexOf('=');
                if (eq < 0) continue;
                String key = part.substring(0, eq), v = part.substring(eq + 1);
                if (key.equals("people")) {
                    for (String s : v.split("\\|")) {
                        int at = s.indexOf(':');
                        String name = at < 0 ? "" : name(s.substring(at + 1));
                        if (!name.isEmpty() && t.people.size() < MOST) t.people.add(new Person(name, Integer.parseInt(s.substring(0, at))));
                    }
                    continue;
                }
                long l = Long.parseLong(v);
                switch (key) {
                    case "on": t.on = l == 1; break;
                    case "min": t.minutes = length((int) l); break;
                    case "who": t.who = (int) l; break;
                    case "left": t.left = Math.max(0, l); break;
                    case "runs": t.runs = l == 1; break;
                    case "counted": t.counted = l == 1; break;
                    case "up": t.up = l; break;
                    case "seen": t.seen = l; break;
                    case "boot": t.boot = (int) l; break;
                    case "held": t.held = (int) l; break;
                    default: break;
                }
            }
        } catch (NumberFormatException e) {
            return new State();
        }
        if (t.who < 0 || t.who >= t.people.size()) t.who = 0;
        t.left = Math.min(t.left, t.minutes * WatchRule.MIN);
        if (t.people.size() < LEAST) t.on = t.runs = t.counted = false;
        return t;
    }
}
