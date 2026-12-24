package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 4.5 «ختمة البيت»: one reading of the Quran shared by the people of a home, thirty parts, each free, taken by a person or read. Every rule of it, with no Android in it
 * (tests/khatma_rule_test.py runs them); the file is the same in both apps but for its package: the settings app keeps the text, the home and the phones ask for changes.
 *
 * A change says what the person SAW ({@code was}) and what they want ({@code to}). When the part is no longer as they saw it, nothing changes and the answer is LATE with the
 * fresh khatma: of two people who take one part at the same time, the first keeps it. The way back is the same change turned round; the two that take something away, ending the
 * khatma and taking a name out, are noted ({@link Gone}) and come back until a new khatma starts. Nothing here counts what one person read against another, and nothing is ever late.
 */
final class KhatmaRule {
    private KhatmaRule() { }

    static final int PARTS = 30, PEOPLE = 12, NAME = 24, KEPT = 200;
    static final char FREE = 'f', TAKEN = 't', DONE = 'd';

    /** the answers to a change: done; it was so already; the part is not as this person saw it; that khatma is over; no room for a name; no name; nobody to share among; not a change */
    static final String OK = "ok", SAME = "same", LATE = "late", OLD = "old", FULL = "full", UNNAMED = "name", NOBODY = "nobody", BAD = "bad";

    /** the surah and the ayah each part begins with (checked against api.alquran.cloud/v1/meta on 24 Dec 2026: numbers only, no text) */
    private static final int[][] BEGINS = {{1, 1}, {2, 142}, {2, 253}, {3, 93}, {4, 24}, {4, 148}, {5, 82}, {6, 111}, {7, 88}, {8, 41}, {9, 93}, {11, 6}, {12, 53}, {15, 1}, {17, 1},
            {18, 75}, {21, 1}, {23, 1}, {25, 21}, {27, 56}, {29, 46}, {33, 31}, {36, 28}, {39, 32}, {41, 47}, {46, 1}, {51, 31}, {58, 1}, {67, 1}, {78, 1}};
    static int surah(int part) { return BEGINS[part - 1][0]; }
    static int ayah(int part) { return BEGINS[part - 1][1]; }

    static final class Person {
        final int id;
        final String name;
        Person(int id, String name) { this.id = id; this.name = name; }
    }

    static final class State {
        /** "" : no khatma now (the names are kept for the next one) */
        String id = "";
        /** the day the thirtieth part was read (yyyy-MM-dd); "-" when the TV's clock was not right that day; "" while it goes on */
        String on = "";
        /** "" or m / r and the day: the end of the month, the end of Ramadan */
        String goal = "";
        /** every change has a number; the last sharing out has one too, so it can be taken back whole */
        int rev, share, next = 1;
        /** the full page of a finished khatma was seen */
        boolean seen;
        final List<Person> people = new ArrayList<>();
        final char[] how = new char[PARTS];
        final int[] who = new int[PARTS], when = new int[PARTS];

        State() { wipe(); }
        private void wipe() { for (int i = 0; i < PARTS; i++) { how[i] = FREE; who[i] = when[i] = 0; } }

        boolean active() { return !id.isEmpty(); }
        boolean whole() { return active() && !on.isEmpty(); }
        int count(char c) { int n = 0; for (char x : how) if (x == c) n++; return n; }
        int done() { return count(DONE); }
        Person person(int id) { for (Person p : people) if (p.id == id) return p; return null; }
        /** a part as a change names it: f, t3, d3, d0 (read, and nobody's name on it) */
        String part(int n) { return how[n - 1] == FREE ? "f" : "" + how[n - 1] + who[n - 1]; }
        /** 1, or 2 and more for the next ones of the same name: they are told apart by it */
        int twin(int id) {
            Person me = person(id);
            int n = 1;
            for (Person p : people) { if (me == null || p == me) break; if (p.name.equalsIgnoreCase(me.name)) n++; }
            return n;
        }

        String text() {
            StringBuilder s = new StringBuilder("1|").append(id).append('|').append(on).append('|').append(goal).append('|').append(rev).append('|').append(share).append('|').append(next)
                    .append('|').append(seen ? 1 : 0).append('|');
            for (int i = 0; i < people.size(); i++) s.append(i > 0 ? "," : "").append(people.get(i).id).append(':').append(wrap(people.get(i).name));
            s.append('|');
            for (int i = 0; i < PARTS; i++) s.append(i > 0 ? "," : "").append(part(i + 1)).append(how[i] == FREE ? "" : "." + when[i]);
            return s.toString();
        }
    }

    // ---------------------------------------------------------------- the kept text

    /** what was kept; nothing, or a text that is none, is a TV with no khatma */
    static State parse(String text) {
        State s = new State();
        String[] f = text == null ? new String[0] : text.split("\\|", -1);
        if (f.length != 10 || !"1".equals(f[0])) return s;
        try {
            String[] parts = f[9].split(",", -1);
            if (parts.length != PARTS || !f[1].matches("[0-9a-z]{0,16}")) return new State();
            s.id = f[1];
            s.on = f[2].equals("-") || day(f[2]) ? f[2] : "";
            s.goal = goal(f[3]) ? f[3] : "";
            s.rev = number(f[4]);
            s.share = number(f[5]);
            s.next = Math.max(1, number(f[6]));
            s.seen = f[7].equals("1");
            for (String p : f[8].split(",")) {
                int at = p.indexOf(':');
                if (at < 1) continue;
                int id = number(p.substring(0, at));
                String name = clean(unwrap(p.substring(at + 1)));
                if (id < 1 || name.isEmpty() || s.person(id) != null || s.people.size() >= PEOPLE) continue;
                s.people.add(new Person(id, name));
                s.next = Math.max(s.next, id + 1);
            }
            for (int i = 0; i < PARTS; i++) {
                String[] t = parts[i].split("\\.", -1);
                char c = t[0].isEmpty() ? FREE : t[0].charAt(0);
                if (c != TAKEN && c != DONE) continue;
                int who = number(t[0].substring(1));
                if (s.person(who) == null) { if (c == TAKEN) continue; who = 0; }
                s.how[i] = c;
                s.who[i] = who;
                s.when[i] = t.length > 1 ? number(t[1]) : 0;
                s.rev = Math.max(s.rev, s.when[i]);
            }
        } catch (RuntimeException broken) {
            return new State();
        }
        if (!s.active()) { s.on = s.goal = ""; s.wipe(); }
        settle(s, "-");
        return s;
    }

    private static int number(String s) { return s.matches("\\d{1,9}") ? Integer.parseInt(s) : 0; }

    /** the thirtieth part ends it, one of them taken back goes on */
    private static void settle(State s, String today) {
        boolean all = s.active() && s.done() == PARTS;
        if (all && s.on.isEmpty()) { s.on = today; s.seen = false; }
        if (!all) { s.on = ""; s.seen = false; }
    }

    static boolean day(String s) {
        if (s == null || !s.matches("2\\d{3}-\\d{2}-\\d{2}")) return false;
        int m = Integer.parseInt(s.substring(5, 7)), d = Integer.parseInt(s.substring(8));
        return m >= 1 && m <= 12 && d >= 1 && d <= 31;
    }

    private static boolean goal(String s) { return s != null && s.length() == 11 && (s.charAt(0) == 'm' || s.charAt(0) == 'r') && day(s.substring(1)); }

    /** the goal while it lies ahead (today is a day of it): "" when there is none or it has gone by, and nothing is said of that */
    static char ahead(State s, String today) { return s.goal.isEmpty() || s.whole() || (day(today) && today.compareTo(s.goal.substring(1)) > 0) ? 0 : s.goal.charAt(0); }

    /** a name as it is kept: one line, no signs that are not seen, at most {@link #NAME} letters; "" when nothing is left */
    static String clean(String raw) {
        if (raw == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) { if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' '); continue; }
            int t = Character.getType(cp);
            if (cp != 0x200C && cp != 0x200D && (t == Character.CONTROL || t == Character.FORMAT || t == Character.PRIVATE_USE || t == Character.SURROGATE || t == Character.UNASSIGNED)) continue;
            b.appendCodePoint(cp);
        }
        String s = b.toString().trim();
        return s.codePointCount(0, s.length()) <= NAME ? s : s.substring(0, s.offsetByCodePoints(0, NAME)).trim();
    }

    /** the signs the kept text uses itself */
    private static final String OURS = "%|,:/;~";
    static String wrap(String name) {
        StringBuilder b = new StringBuilder();
        for (char c : name.toCharArray()) if (OURS.indexOf(c) < 0) b.append(c); else b.append('%').append(Integer.toHexString(c).toUpperCase(java.util.Locale.ROOT));
        return b.toString();
    }
    private static String unwrap(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '%' && i + 2 < s.length() && s.substring(i + 1, i + 3).matches("[0-9A-F]{2}")) { b.append((char) Integer.parseInt(s.substring(i + 1, i + 3), 16)); i += 2; }
            else b.append(s.charAt(i));
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- the changes

    /**
     * What one press can still bring back, until a new khatma starts: the khatma that was ended last, and the name that was taken out last with the khatma as it was before that. A third
     * text beside the two, never in a backup.
     */
    static final class Gone {
        private State ended, out;
        private int who;

        /** the number of the khatma that can come back; "" for none, and while one goes on */
        String khatma(State now) { return ended == null || now.active() ? "" : ended.id; }
        /** the person who can come back; null for nobody */
        Person name(State now) { return out == null || now.person(who) != null ? null : out.person(who); }

        String text() { return ended == null && out == null ? "" : (ended == null ? "" : ended.text()) + "/" + (out == null ? "" : who + "~" + out.text()); }   // both signs are wrapped in a name
    }

    static Gone gone(String text) {
        Gone g = new Gone();
        String[] f = text == null ? new String[0] : text.split("/", -1);
        if (f.length != 2) return g;
        State k = parse(f[0]);
        if (k.active()) g.ended = k;
        int at = f[1].indexOf('~'), who = at < 1 ? 0 : number(f[1].substring(0, at));
        State o = at < 1 ? new State() : parse(f[1].substring(at + 1));
        if (o.person(who) != null) { g.out = o; g.who = who; }
        return g;
    }

    /** what is kept, and the days the khatmas before it were finished (comma separated, "-" for a day nobody knows) */
    static final class Out {
        final String word, past;
        final State state;
        /** the new person's number, after a name was added */
        final int who;
        Gone gone = new Gone();
        Out(String word, State state, String past, int who) { this.word = word; this.state = state; this.past = past; this.who = who; }
        boolean changed() { return OK.equals(word); }
    }

    /**
     * One change. {@code how}: start, stop, unstop, seen, name, rename, drop, undrop, part, share, unshare, goal; {@code q} its words (id, part, was, to, who, name, goal, share);
     * {@code today} yyyy-MM-dd or "-"; {@code fresh} a new khatma's id.
     */
    static Out change(String kept, String past, String how, Map<String, String> q, String today, String fresh) { return change(kept, past, "", how, q, today, fresh); }

    /** {@code gone} the third text ({@link Gone}) */
    static Out change(String kept, String past, String gone, String how, Map<String, String> q, String today, String fresh) {
        Gone g = gone(gone);
        Out o = change(parse(kept), past(past), g, how, q, today, fresh);
        o.gone = g;
        return o;
    }

    private static Out change(State s, String old, Gone lost, String how, Map<String, String> q, String today, String fresh) {
        String day = day(today) ? today : "-";
        if (how == null) return new Out(BAD, s, old, 0);
        switch (how) {   // the names are there before a khatma and after it
            case "start": {
                if (s.active() && !s.whole()) return new Out(SAME, s, old, 0);   // two people start it at the same time: one khatma
                if (s.whole()) old = add(old, s.on);
                String id = fresh == null || !fresh.matches("[0-9a-z]{1,16}") ? "k" : fresh;
                if (id.equals(s.id)) id = id.length() < 16 ? id + "a" : id.substring(1);
                blank(s, id);
                lost.ended = lost.out = null;
                return new Out(OK, s, old, 0);
            }
            case "unstop": {   // the khatma that was ended last, as it was; the names are the ones there are now
                State k = lost.ended;
                if (s.active()) return new Out(s.id.equals(q.get("id")) ? SAME : OLD, s, old, 0);   // pressed twice, or on two phones
                if (k == null || !k.id.equals(q.get("id"))) return new Out(OLD, s, old, 0);
                if (k.whole() && ("," + old).endsWith("," + k.on)) old = old.substring(0, Math.max(0, old.length() - k.on.length() - 1));   // its day went to the ones before
                s.id = k.id;
                s.on = k.on;
                s.goal = k.goal;
                s.share = k.share;
                s.seen = k.seen;
                s.rev++;
                for (int i = 0; i < PARTS; i++) {
                    boolean there = k.who[i] == 0 || s.person(k.who[i]) != null;
                    s.how[i] = !there && k.how[i] == TAKEN ? FREE : k.how[i];
                    s.who[i] = there ? k.who[i] : 0;
                    s.when[i] = s.how[i] == FREE ? 0 : k.when[i];
                }
                if (lost.out != null && s.person(lost.who) == null && k.person(lost.who) != null) {   // taken out after the end: what they had was in this one
                    k.people.set(k.people.indexOf(k.person(lost.who)), lost.out.person(lost.who));
                    lost.out = k;
                }
                lost.ended = null;
                return new Out(OK, s, old, 0);
            }
            case "undrop": {   // the name that was taken out last, at its place, with what it had and nobody has touched since
                int who = num(q.get("who"));
                if (s.person(who) != null) return new Out(SAME, s, old, who);
                if (lost.out == null || lost.who != who) return new Out(OLD, s, old, 0);
                if (s.people.size() >= PEOPLE) return new Out(FULL, s, old, 0);
                Person p = lost.out.person(who);
                s.people.add(Math.min(lost.out.people.indexOf(p), s.people.size()), p);
                s.next = Math.max(s.next, who + 1);
                s.rev++;
                give(s, lost.out, who);
                if (lost.ended != null && lost.ended.person(who) == null) { lost.ended.people.add(p); give(lost.ended, lost.out, who); }   // taken out before the end: theirs again when that one comes back
                lost.out = null;
                return new Out(OK, s, old, who);
            }
            case "name": {
                String n = clean(q.get("name"));
                if (n.isEmpty()) return new Out(UNNAMED, s, old, 0);
                if (s.people.size() >= PEOPLE) return new Out(FULL, s, old, 0);
                Person p = new Person(s.next++, n);
                s.people.add(p);
                s.rev++;
                return new Out(OK, s, old, p.id);
            }
            case "rename": {
                String n = clean(q.get("name"));
                int at = s.people.indexOf(s.person(num(q.get("who"))));
                if (n.isEmpty()) return new Out(UNNAMED, s, old, 0);
                if (at < 0) return new Out(NOBODY, s, old, 0);
                if (s.people.get(at).name.equals(n)) return new Out(SAME, s, old, 0);
                s.people.set(at, new Person(s.people.get(at).id, n));
                s.rev++;
                return new Out(OK, s, old, s.people.get(at).id);
            }
            case "drop": {   // what they had taken is free again; what they read stays read
                int who = num(q.get("who"));
                Person p = s.person(who);
                if (p == null) return new Out(SAME, s, old, 0);
                lost.out = parse(s.text());
                lost.who = who;
                s.people.remove(p);
                s.rev++;
                for (int i = 0; i < PARTS; i++) if (s.who[i] == who) { if (s.how[i] == TAKEN) set(s, i, FREE, 0); else s.who[i] = 0; }
                return new Out(OK, s, old, 0);
            }
            default: break;
        }
        if (!s.active() || !s.id.equals(q.get("id"))) return new Out(OLD, s, old, 0);
        switch (how) {
            case "stop":
                if (s.whole()) old = add(old, s.on);
                lost.ended = parse(s.text());
                blank(s, "");
                return new Out(OK, s, old, 0);
            case "seen":
                if (!s.whole() || s.seen) return new Out(SAME, s, old, 0);
                s.seen = true;
                return new Out(OK, s, old, 0);
            case "goal": {
                String g = q.get("goal") == null ? "" : q.get("goal");
                if (!g.isEmpty() && !goal(g)) return new Out(BAD, s, old, 0);
                if (g.equals(s.goal)) return new Out(SAME, s, old, 0);
                s.goal = g;
                return new Out(OK, s, old, 0);
            }
            case "part": {
                int n = num(q.get("part"));
                String was = q.get("was"), to = q.get("to");
                if (n < 1 || n > PARTS || was == null || to == null || !to.matches("f|t[1-9]\\d{0,8}|d\\d{1,9}")) return new Out(BAD, s, old, 0);
                if (s.part(n).equals(to)) return new Out(SAME, s, old, 0);   // pressed twice, or on two phones
                if (!s.part(n).equals(was)) return new Out(LATE, s, old, 0);
                int who = to.length() > 1 ? num(to.substring(1)) : 0;
                if (who > 0 && s.person(who) == null) return new Out(NOBODY, s, old, 0);
                s.rev++;
                set(s, n - 1, to.charAt(0), who);
                settle(s, day);
                return new Out(OK, s, old, 0);
            }
            case "share": {
                if (s.people.isEmpty()) return new Out(NOBODY, s, old, 0);
                if (s.count(FREE) == 0) return new Out(SAME, s, old, 0);
                int[] due = due(s);
                s.share = ++s.rev;
                for (int i = 0, p = 0; i < PARTS; i++) {
                    if (s.how[i] != FREE) continue;
                    while (due[p] == 0) p++;
                    due[p]--;
                    set(s, i, TAKEN, s.people.get(p).id);
                }
                return new Out(OK, s, old, 0);
            }
            case "unshare": {   // only what that press gave and nobody has touched since
                int share = num(q.get("share"));
                if (share < 1 || share != s.share) return new Out(SAME, s, old, 0);
                s.rev++;
                for (int i = 0; i < PARTS; i++) if (s.how[i] == TAKEN && s.when[i] == share) set(s, i, FREE, 0);
                s.share = 0;
                return new Out(OK, s, old, 0);
            }
            default: return new Out(BAD, s, old, 0);
        }
    }

    private static int num(String s) { return s == null ? 0 : number(s); }
    private static void set(State s, int i, char how, int who) { s.how[i] = how; s.who[i] = who; s.when[i] = how == FREE ? 0 : s.rev; }
    /** what this person had in the khatma as it {@code was}, where nobody has touched it since */
    private static void give(State s, State was, int who) {
        if (!s.active() || !s.id.equals(was.id)) return;
        for (int i = 0; i < PARTS; i++) {
            if (was.who[i] != who) continue;
            if (was.how[i] == TAKEN && s.how[i] == FREE) { s.how[i] = TAKEN; s.who[i] = who; s.when[i] = was.when[i]; }
            else if (was.how[i] == DONE && s.how[i] == DONE && s.who[i] == 0 && s.when[i] == was.when[i]) s.who[i] = who;
        }
    }
    private static void blank(State s, String id) { s.id = id; s.on = s.goal = ""; s.seen = false; s.share = 0; s.wipe(); }

    /** how many of the free parts each person gets: whoever has fewest first, in the order of the names, so it comes out even whatever was taken by hand */
    private static int[] due(State s) {
        int[] has = new int[s.people.size()], due = new int[has.length];
        for (int i = 0; i < PARTS; i++) for (int p = 0; p < has.length; p++) if (s.how[i] != FREE && s.who[i] == s.people.get(p).id) has[p]++;
        for (int left = s.count(FREE); left > 0; left--) {
            int least = 0;
            for (int p = 1; p < has.length; p++) if (has[p] < has[least]) least = p;
            has[least]++;
            due[least]++;
        }
        return due;
    }

    /** the kept days, each a day or "-" */
    static String past(String raw) {
        StringBuilder b = new StringBuilder();
        if (raw != null) for (String d : raw.split(",")) if (d.equals("-") || day(d)) b.append(b.length() > 0 ? "," : "").append(d);
        return b.toString();
    }
    static String[] days(String past) { String p = past(past); return p.isEmpty() ? new String[0] : p.split(","); }
    private static String add(String past, String day) {
        String all = past.isEmpty() ? day : past + "," + day;
        String[] l = all.split(",");
        for (int over = l.length - KEPT; over > 0; over--) all = all.substring(all.indexOf(',') + 1);
        return all;
    }

    /** where it is kept; {@link #run} is the only way a change gets in, one at a time, whoever asks (the remote, two phones) */
    interface Shelf {
        String state();
        String past();
        String gone();
        /** false: it could not be kept */
        boolean keep(String state, String past, String gone);
    }

    static synchronized Out run(Shelf shelf, String how, Map<String, String> q, String today, String fresh) {
        Out o = change(shelf.state(), shelf.past(), shelf.gone(), how, q, today, fresh);
        if (o.changed() && !shelf.keep(o.state.text(), o.past, o.gone.text())) return new Out(BAD, parse(shelf.state()), past(shelf.past()), 0);
        return o;
    }

    // ---------------------------------------------------------------- the card

    /** the people the card names, at most {@code max}, each once: who read a part last, then who has one now (the first of theirs), the newest change first */
    static List<Integer> lines(State s, int max) {
        List<Integer> parts = new ArrayList<>(), said = new ArrayList<>();
        newest(s, DONE, parts, said, 1);
        newest(s, TAKEN, parts, said, max);
        newest(s, DONE, parts, said, max);
        return parts;
    }
    private static void newest(State s, char how, List<Integer> parts, List<Integer> said, int max) {
        while (parts.size() < max) {
            int best = -1;
            for (int i = 0; i < PARTS; i++) if (s.how[i] == how && s.who[i] > 0 && !said.contains(s.who[i]) && (best < 0 || s.when[i] > s.when[best])) best = i;
            if (best < 0) return;
            said.add(s.who[best]);
            if (how == TAKEN) for (int i = 0; i < PARTS; i++) if (s.how[i] == TAKEN && s.who[i] == s.who[best]) { best = i; break; }   // the first of theirs is the one to read now
            parts.add(best + 1);
        }
    }

    /** the next part nobody has read yet, the first of them; 0 with no khatma, or one that is finished */
    static int next(State s) {
        if (s.active()) for (int i = 0; i < PARTS; i++) if (s.how[i] != DONE) return i + 1;
        return 0;
    }

    /**
     * What the page's address says for the card: read;goal and its day;finished day;name~twin~part~how,…;the next part nobody has read yet ("" while there is no khatma). Three people at most: the card is a card,
     * the page has them all. A finished one nobody has seen the end of on this TV says «!» there: the home opens its page once.
     */
    static String card(State s) {
        if (!s.active()) return "";
        StringBuilder b = new StringBuilder().append(s.done()).append(';').append(s.goal).append(';').append(s.on).append(';');
        String sep = "";
        if (s.whole()) b.append(s.seen ? "" : "!");
        else {
            for (int n : lines(s, 3)) {
                Person p = s.person(s.who[n - 1]);
                b.append(sep).append(wrap(p.name)).append('~').append(s.twin(p.id)).append('~').append(n).append('~').append(s.how[n - 1]);
                sep = ",";
            }
            b.append(';').append(next(s));
        }
        return b.toString();
    }
}
