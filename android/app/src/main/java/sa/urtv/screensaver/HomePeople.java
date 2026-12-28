package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The people of this home and their numbers in the games (docs/GAMES-NUMBERS.md; no Android: tests/HomePeopleTest.java). A person is an id that never changes; the name and the
 * character beside it may, and the numbers stay with the id. A guest is no person here, so a guest has no numbers. Everything is one text in this TV's own preferences (HomeStore):
 * nothing in this class knows a network, and nothing here is ever handed to one.
 */
final class HomePeople {
    /** under so many answered questions no percentage is said, only how many are left */
    static final int ENOUGH = 20;
    /** a subject counts as somebody's strongest from so many answers on */
    static final int SUBJECT = 5;
    static final int MOST = 24, SLOTS = GameNames.SLOTS;
    /** the evening ends at five in the morning: who plays past midnight is still in the same one */
    static final long DAY = 86_400_000L, EVENING = 5 * 3_600_000L;

    static final class Person {
        final String id; String name, look;
        /** the run of right answers now, and the longest there was; the numbers of the evenings that are over and that this person won (one that two won together is known again when they are joined) */
        int run, longest; final java.util.Set<Long> evenings = new java.util.LinkedHashSet<>();
        /** by subject {answered, right}; by game {played to its end, won} */
        final Map<String, int[]> subjects = new LinkedHashMap<>(), games = new LinkedHashMap<>();
        Person(String id, String name, String look) { this.id = id; this.name = name; this.look = look; }
        int asked() { return sum(subjects, 0); }
        int right() { return sum(subjects, 1); }
        int played() { return sum(games, 0); }
        int won() { return sum(games, 1); }
        /** how many answers are missing until the percentage is said; 0: it is said */
        int left() { return Math.max(0, ENOUGH - asked()); }
        /** right answers of a hundred, -1 while too few were asked */
        int percent() { return HomePeople.percent(asked(), right()); }
        /** the subject with the best share of right answers, of those with enough of them and at least one right; null: none yet */
        String strongest() {
            String best = null; int[] b = null;
            for (Map.Entry<String, int[]> e : subjects.entrySet()) {
                int[] v = e.getValue(); if (v[0] < SUBJECT || v[1] == 0) continue;
                long mine = (long) v[1] * (b == null ? 1 : b[0]), its = b == null ? 0 : (long) b[1] * v[0];
                if (mine > its || mine == its && v[0] > b[0]) { best = e.getKey(); b = v; }
            }
            return best;
        }
        /** the game won most often, then the one won with fewer rounds; null: none was won */
        String bestGame() {
            String best = null; int[] b = null;
            for (Map.Entry<String, int[]> e : games.entrySet()) { int[] v = e.getValue(); if (v[1] > 0 && (b == null || v[1] > b[1] || v[1] == b[1] && v[0] < b[0])) { best = e.getKey(); b = v; } }
            return best;
        }
        private void zero() { run = longest = 0; evenings.clear(); subjects.clear(); games.clear(); }
    }

    /** what the end of a game says about one person, at most one thing (null: nothing) */
    static final class Line {
        static final int LEFT = 0, RUN = 1, WINS = 2;
        final int kind, n; final Person who;
        Line(int kind, Person who, int n) { this.kind = kind; this.who = who; this.n = n; }
    }

    private final List<Person> people = new ArrayList<>();
    /** who plays in place 1, 2, 3… when the remote plays, "" for a guest */
    private final String[] slots = new String[SLOTS];
    /** the evenings that are over; how many times each game was played together; the evening that is on: its number, and who played together in it with how many wins */
    private int evenings; private final Map<String, Integer> together = new LinkedHashMap<>();
    private long tonight = -1; private final Map<String, Integer> tonightWins = new LinkedHashMap<>();
    /** whose run grew longer than ever in the game that is being played */
    private final Map<String, Integer> records = new LinkedHashMap<>();

    HomePeople() { java.util.Arrays.fill(slots, ""); }

    /** «١٧ جواب» and «٧ أجوبة» */
    static boolean many(int n) { int k = n % 100; return k < 3 || k > 10; }
    static int percent(int asked, int right) { return asked < ENOUGH ? -1 : (int) Math.round(100.0 * right / asked); }
    private static int sum(Map<String, int[]> m, int i) { int s = 0; for (int[] v : m.values()) s += v[i]; return s; }

    // ---------------------------------------------------------------- the people

    List<Person> all() { return new ArrayList<>(people); }
    boolean isEmpty() { return people.isEmpty(); }
    Person byId(String id) { if (id != null && !id.isEmpty()) for (Person p : people) if (p.id.equals(id)) return p; return null; }
    /** two spellings of one name: the spaces, the small marks and the letters people write either way do not count */
    static String same(String name) {
        StringBuilder b = new StringBuilder();
        for (char c : GameNames.clean(name).toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            if (c == ' ' || c >= 0x064B && c <= 0x0652 || c == 0x0640) continue;
            b.append(c == 'أ' || c == 'إ' || c == 'آ' ? 'ا' : c == 'ى' ? 'ي' : c == 'ة' ? 'ه' : c);
        }
        return b.toString();
    }
    Person byName(String name) { String s = same(name); if (!s.isEmpty()) for (Person p : people) if (same(p.name).equals(s)) return p; return null; }

    /** «شخص جديد»: the one who has this name already, else a new person; null for an empty name or a full home. No two people have one character unless there is no other. */
    Person add(String name, String look, Random rnd) {
        String n = GameNames.clean(name); if (n.isEmpty()) return null;
        Person known = byName(n); if (known != null) return known;
        if (people.size() >= MOST) return null;
        String id; do { StringBuilder b = new StringBuilder(); for (int i = 0; i < 8; i++) b.append("0123456789abcdefghijklmnopqrstuvwxyz".charAt(rnd.nextInt(36))); id = b.toString(); } while (byId(id) != null);
        int[] used = new int[people.size()]; for (int i = 0; i < used.length; i++) used[i] = GamePeople.index(people.get(i).look);
        boolean free = GamePeople.index(look) >= 0; for (int u : used) if (free && u == GamePeople.index(look)) free = false;
        Person p = new Person(id, n, free ? look : GamePeople.id(GamePeople.free(used))); people.add(p); return p;
    }
    /** the numbers stay; false when the name is empty or somebody else has it (`merge` is for that) */
    boolean rename(String id, String name) {
        Person p = byId(id), other = byName(name); String n = GameNames.clean(name);
        if (p == null || n.isEmpty() || other != null && other != p) return false;
        p.name = n; return true;
    }
    void look(String id, String look) { Person p = byId(id); if (p != null && GamePeople.index(look) >= 0) p.look = look; }
    /** one person was here twice: `from`'s numbers go to `into`, and `from` is gone. An evening both of them won is one evening. */
    boolean merge(String from, String into) {
        Person a = byId(from), b = byId(into); if (a == null || b == null || a == b) return false;
        for (Map.Entry<String, int[]> e : a.subjects.entrySet()) { int[] v = of(b.subjects, e.getKey()); v[0] += e.getValue()[0]; v[1] += e.getValue()[1]; }
        for (Map.Entry<String, int[]> e : a.games.entrySet()) { int[] v = of(b.games, e.getKey()); v[0] += e.getValue()[0]; v[1] += e.getValue()[1]; }
        b.longest = Math.max(a.longest, b.longest); b.evenings.addAll(a.evenings);
        Integer w = tonightWins.remove(from); if (w != null) more(tonightWins, into, w);
        for (int i = 0; i < SLOTS; i++) if (slots[i].equals(from)) slots[i] = slotOf(into) >= 0 ? "" : into;
        records.remove(from); people.remove(a); return true;
    }
    void remove(String id) { Person p = byId(id); if (p == null) return; people.remove(p); records.remove(id); for (int i = 0; i < SLOTS; i++) if (slots[i].equals(id)) slots[i] = ""; }
    /** «من الصفر» for one person, and for the whole home: the people stay, with their names and characters */
    void reset(String id) { Person p = byId(id); if (p == null) return; p.zero(); records.remove(id); if (tonightWins.containsKey(id)) tonightWins.put(id, 0); }
    void reset() { for (Person p : people) p.zero(); evenings = 0; together.clear(); tonight = -1; tonightWins.clear(); records.clear(); }

    /** what the join page of the home's own Wi-Fi offers: the ids, the names, the characters. Never a number. */
    String json() {
        StringBuilder b = new StringBuilder("[");
        for (Person p : people) b.append(b.length() > 1 ? "," : "").append("{\"i\":").append(QuizRoom.esc(p.id)).append(",\"n\":").append(QuizRoom.esc(p.name)).append(",\"p\":").append(QuizRoom.esc(p.look)).append('}');
        return b.append(']').toString();
    }

    // ---- who plays in which place, when the remote plays

    Person slot(int i) { return i < 0 || i >= SLOTS ? null : byId(slots[i]); }
    private int slotOf(String id) { for (int i = 0; i < SLOTS; i++) if (!id.isEmpty() && slots[i].equals(id)) return i; return -1; }
    /** `id` sits in place i ("" a guest); one who sat somewhere else changes places with the one who was here, so nobody plays twice */
    void sit(int i, String id) {
        if (i < 0 || i >= SLOTS) return;
        if (byId(id) == null) id = "";
        int was = slotOf(id); if (was >= 0) slots[was] = slots[i];
        slots[i] = id;
    }

    // ---------------------------------------------------------------- the numbers

    /** Map.merge and List.sort are Android 7's; this app runs from 5 on */
    private static void more(Map<String, Integer> m, String k, int n) { Integer was = m.get(k); m.put(k, was == null ? n : was + n); }
    private static int[] of(Map<String, int[]> m, String k) { int[] v = m.get(k); if (v == null) m.put(k, v = new int[2]); return v; }

    /** one question that somebody answered; who gave no answer is not counted, a guest never */
    void answer(String id, String subject, boolean right) {
        Person p = byId(id); if (p == null || subject == null || subject.isEmpty()) return;
        int[] v = of(p.subjects, subject); v[0]++; if (right) v[1]++;
        p.run = right ? p.run + 1 : 0;
        if (p.run > p.longest) { p.longest = p.run; records.put(id, p.run); }
    }

    static long evening(long now, long zone) { return Math.floorDiv(now + zone - EVENING, DAY); }

    /**
     * A game reached its end. `ids`: the people in it (a guest is ""), `won`: who won, null when it was stopped early or nobody did. With two people of the home or more it was played
     * together: it counts for the evening. Returns the one thing the end screen may say.
     */
    Line over(String game, String[] ids, boolean[] won, long evening) {
        List<Person> in = new ArrayList<>(); List<Person> first = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) { Person p = byId(ids[i]); if (p == null || in.contains(p)) continue; in.add(p); if (won != null && i < won.length && won[i]) first.add(p); }
        for (Person p : in) { int[] v = of(p.games, game); v[0]++; if (first.contains(p) && ids.length > 1) v[1]++; }
        if (in.size() > 1) {
            if (evening != tonight) { close(); tonight = evening; }
            for (Person p : in) more(tonightWins, p.id, first.contains(p) ? 1 : 0);
            more(together, game, 1);
        }
        Line say = null;
        for (Person p : in) { Integer r = records.get(p.id); if (r != null && r == p.longest && r >= 5 && (say == null || r > say.n)) say = new Line(Line.RUN, p, r); }
        if (say == null && ids.length > 1 && first.size() == 1 && first.get(0).won() > 1) say = new Line(Line.WINS, first.get(0), first.get(0).won());
        if (say == null) for (Person p : in) if (p.asked() > 0 && p.left() > 0 && (say == null || p.left() < say.n)) say = new Line(Line.LEFT, p, p.left());
        records.clear();
        return say;
    }
    /** the evening before is over: who won most in it has one more */
    private void close() { if (tonightWins.size() > 1) { evenings++; for (String id : ahead()) byIdOrNone(id).evenings.add(tonight); } tonightWins.clear(); }
    private Person byIdOrNone(String id) { Person p = byId(id); return p != null ? p : new Person("", "", ""); }
    /** who has the most wins of the evening that is on; more than one when they are level, nobody without a win */
    private List<String> ahead() {
        int most = 0; for (int v : tonightWins.values()) most = Math.max(most, v);
        List<String> r = new ArrayList<>(); if (most > 0) for (Map.Entry<String, Integer> e : tonightWins.entrySet()) if (e.getValue() == most) r.add(e.getKey());
        return r;
    }

    // ---- the home

    /** the evenings two or more of the home played together, this one too */
    int evenings() { return evenings + (tonightWins.size() > 1 ? 1 : 0); }
    int evenings(Person p) { return p.evenings.size() + (tonightWins.size() > 1 && ahead().contains(p.id) ? 1 : 0); }
    /** the people by evenings won, then by games won; only who won something */
    List<Person> ranked() {
        List<Person> v = new ArrayList<>(); for (Person p : people) if (evenings(p) > 0 || p.won() > 0) v.add(p);
        java.util.Collections.sort(v, (a, b) -> evenings(a) != evenings(b) ? evenings(b) - evenings(a) : b.won() - a.won()); return v;
    }
    /** the one who won the most evenings; null while nobody did, or two are level */
    Person champion() { List<Person> v = ranked(); return v.isEmpty() || evenings(v.get(0)) == 0 || v.size() > 1 && evenings(v.get(1)) == evenings(v.get(0)) ? null : v.get(0); }
    int asked() { int s = 0; for (Person p : people) s += p.asked(); return s; }
    int right() { int s = 0; for (Person p : people) s += p.right(); return s; }
    int percent() { return percent(asked(), right()); }
    /** the game that was played together most often, null: none yet */
    String gathers() { String b = null; int n = 0; for (Map.Entry<String, Integer> e : together.entrySet()) if (e.getValue() > n) { n = e.getValue(); b = e.getKey(); } return b; }

    // ---------------------------------------------------------------- the text it is kept as: one thing a line, its parts between tabs (a name has neither: GameNames.clean)

    String save() {
        StringBuilder b = new StringBuilder("1");
        for (Person p : people) {
            StringBuilder won = new StringBuilder(); for (long e : p.evenings) won.append(won.length() > 0 ? "," : "").append(e);
            line(b, "p", p.id, p.name, p.look, p.run, p.longest, won);
            for (Map.Entry<String, int[]> e : p.subjects.entrySet()) line(b, "s", p.id, e.getKey(), e.getValue()[0], e.getValue()[1]);
            for (Map.Entry<String, int[]> e : p.games.entrySet()) line(b, "g", p.id, e.getKey(), e.getValue()[0], e.getValue()[1]);
        }
        line(b, "o", String.join(",", slots));
        line(b, "e", evenings, tonight);
        for (Map.Entry<String, Integer> e : tonightWins.entrySet()) line(b, "n", e.getKey(), e.getValue());
        for (Map.Entry<String, Integer> e : together.entrySet()) line(b, "t", e.getKey(), e.getValue());
        return b.toString();
    }
    private static void line(StringBuilder b, Object... v) { for (int i = 0; i < v.length; i++) b.append(i == 0 ? '\n' : '\t').append(v[i]); }

    /** a line that cannot be read is left out: the rest stays */
    static HomePeople load(String s) {
        HomePeople h = new HomePeople();
        for (String l : s == null ? new String[0] : s.split("\n")) {
            String[] v = l.split("\t", -1);
            try {
                switch (v[0]) {
                    case "p": { String n = GameNames.clean(v[2]); if (v[1].isEmpty() || n.isEmpty() || h.byId(v[1]) != null || h.people.size() >= MOST) break; Person at = new Person(v[1], n, GamePeople.index(v[3]) >= 0 ? v[3] : GamePeople.IDS[0]); at.run = count(v[4]); at.longest = count(v[5]); h.people.add(at); for (String e : v[6].split(",")) if (!e.isEmpty()) at.evenings.add(Long.parseLong(e)); } break;
                    case "s": case "g": { Person at = h.byId(v[1]); if (at != null && !v[2].isEmpty()) { int all = count(v[3]); (v[0].equals("s") ? at.subjects : at.games).put(v[2], new int[] {all, Math.min(all, count(v[4]))}); } } break;   // whose it is stands in the line: with their own line broken it is nobody's
                    case "o": { String[] o = v[1].split(",", -1); for (int i = 0; i < SLOTS && i < o.length; i++) h.slots[i] = o[i]; } break;
                    case "e": h.evenings = count(v[1]); h.tonight = Long.parseLong(v[2]); break;
                    case "n": h.tonightWins.put(v[1], count(v[2])); break;
                    case "t": h.together.put(v[1], count(v[2])); break;
                    default: break;
                }
            } catch (RuntimeException broken) { /* this line only */ }
        }
        for (int i = 0; i < SLOTS; i++) if (h.byId(h.slots[i]) == null) h.slots[i] = "";
        return h;
    }
    private static int count(String s) { return Math.max(0, Integer.parseInt(s)); }

    /** the names this TV kept before there were people («الأسماء»), place by place with their characters: each becomes a person and keeps the place */
    void carry(String[] names, String[] looks, Random rnd) {
        for (int i = 0; i < names.length && i < SLOTS; i++) {
            Person p = add(names[i], i < looks.length ? looks[i] : "", rnd); if (p == null) continue;
            if (slots[i].isEmpty() && slotOf(p.id) < 0) slots[i] = p.id;
        }
    }
}
