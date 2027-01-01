package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 4.4 «وش نلعب؟»: which game is offered to the people in the room (no Android here, tests/PlayRuleRun.java). Two answers, how many they are and whether small ones are with them, and the
 * switch «كيف تلعبون؟» of the game they opened last. How many play a game, how long it takes and whether small ones can is GameRegistry's. No game comes twice before every one that
 * fits was seen.
 */
final class PlayRule {
    private PlayRule() { }

    /** the last box of «كم أنتم؟»: eight or more, so only the games that take the most people */
    static final int MANY = 8, ROOM = 10;
    /** what the switch of the game opened last says; NEVER: no game was opened on this TV yet */
    static final int NEVER = -1, REMOTE = 0, PHONES = 1;
    /** the answers hold for one evening */
    static final long EVENING = 6 * 3_600_000L;

    /** the switch as a game's kept rows say it («phones=1;count=0»), or {@link #NEVER} when none was kept */
    static int kept(String chips) {
        if (chips != null) for (String kv : chips.split(";")) if (kv.equals("phones=0")) return REMOTE; else if (kv.equals("phones=1")) return PHONES;
        return NEVER;
    }

    /** the switch of the game `last` as it stands: as it was kept, else as that game starts (the phone games on the phones) */
    static int way(String last, String chips) {
        if (last != null && last.startsWith("e:")) return PHONES;   // a game of the engine is played with phones only
        if (last == null || GameRegistry.minutes(last) == 0) return NEVER;
        int k = kept(chips);
        return k != NEVER ? k : GameRegistry.needsPhones(last) ? PHONES : REMOTE;
    }

    /** does the game open on the one remote for them: always where it can, but for people who play with their phones it stays as its own switch says */
    static boolean onRemote(String id, int way, String chips) {
        if (!GameRegistry.remote(id)) return false;
        int k = kept(chips);
        return way != PHONES || (k == NEVER ? !GameRegistry.needsPhones(id) : k == REMOTE);
    }

    static boolean fits(String id, int people, boolean small, int way) {
        int[] many = GameRegistry.players(id);
        if (many == null || GameRegistry.minutes(id) == 0) return false;
        if (people >= MANY ? many[1] < ROOM : people < many[0] || people > many[1]) return false;
        if (small && !GameRegistry.small(id)) return false;
        return way != REMOTE || GameRegistry.remote(id);   // their switch says no phones
    }

    static List<String> fitting(List<String> here, int people, boolean small, int way) {
        List<String> v = new ArrayList<>();
        for (String id : here) if (fits(id, people, small, way)) v.add(id);
        return v;
    }

    /**
     * The next game to offer, added to `seen` (the one on the screen is its last); null when no other fits. All of them seen: they begin again, and the one on the screen is not the
     * first. A game that needs phones waits until the others were seen where nobody has said that they play with phones; the game played last waits too.
     */
    static String next(List<String> fitting, List<String> seen, String last, int way, Random rnd) {
        String now = seen.isEmpty() ? null : seen.get(seen.size() - 1);
        List<String> left = new ArrayList<>(fitting);
        left.removeAll(seen);
        if (left.isEmpty()) {
            left.addAll(fitting);
            left.remove(now);
            if (left.isEmpty()) return null;
            seen.clear();
            if (now != null) seen.add(now);
        }
        List<String> first = new ArrayList<>();
        for (String id : left) if (!id.equals(last) && (way == PHONES || GameRegistry.remote(id))) first.add(id);
        if (first.isEmpty()) for (String id : left) if (!id.equals(last)) first.add(id);
        if (first.isEmpty()) first = left;
        String to = first.get(rnd.nextInt(first.size()));
        seen.add(to);
        return to;
    }

    // ---------------------------------------------------------------- the game that opens

    /** what a game is opened with: how many they are, whether small ones are with them, and whether it opens on the one remote */
    static final String PEOPLE = "people", LITTLE = "small", ONE_REMOTE = "remote";

    /** a game's rows as they answered; `n`: `people` in the digits of the rows. A row the game does not have is nothing to do. */
    static void suit(GameChips c, int people, String n, boolean small) {
        GameChips.Row kids = c.get("kids") != null ? c.get("kids") : c.get("age"), level = c.get("level"), who = c.get("who") != null ? c.get("who") : c.get("sides");
        if (kids != null) GameChips.lend(kids, small ? 1 : 0); else if (small && level != null) GameChips.lend(level, 0);   // «للأطفال», or the easy level where that is what there is
        for (String key : new String[] {"people", "players"}) { GameChips.Row r = c.get(key); if (r != null) for (int i = 0; i < r.opts.length; i++) if (r.opts[i].equals(n)) GameChips.lend(r, i); }
        if (who != null) if (people == 1) GameChips.lend(who, 0); else if (who.picked == 0) GameChips.lend(who, 1);   // «لحالي» is the first, two teams the second
        GameChips.Row sides = c.get("sides"); int most = people - (c.get("who") != null ? 2 : 1);   // never more sides than people: beside «who» the row begins with two, alone it begins with «لحالي»
        if (sides != null && people > 1 && sides.picked > most) GameChips.lend(sides, Math.max(0, most));
    }

    /** two people in the room and nobody else: `phones` that came in, `told` how many they said they are in «وش نلعب؟» (0: nobody asked). Two teams of one are no teams (R-1841, R-1843). */
    static boolean pair(int phones, int told) { return phones == 2 && told <= 2; }
    /** how many turns a game has when everyone plays together: two people take `each` turns each, one after the other, so both have as many (R-1847) */
    static int turns(int each, boolean two) { return two ? 2 * each : each; }
    /** the row «الفرق» or «اللعب» for two people who said so: its chip `to`, only for this time */
    static void forTwo(GameChips c, int people, int to) { if (people == 2) GameChips.lend(c.get("teams"), to); }

    // ---------------------------------------------------------------- the evening

    static final class Evening {
        int people; boolean small; long at; final List<String> seen = new ArrayList<>();

        String save() { return people + "|" + (small ? 1 : 0) + "|" + at + "|" + String.join(",", seen); }

        /** what was kept, or null: nothing, something broken, another evening, or a clock that went back */
        static Evening of(String s, long now) {
            String[] p = s == null ? new String[0] : s.split("\\|", -1);
            if (p.length != 4) return null;
            Evening e = new Evening();
            try { e.people = Integer.parseInt(p[0]); e.small = p[1].equals("1"); e.at = Long.parseLong(p[2]); } catch (NumberFormatException broken) { return null; }
            if (e.people < 1 || e.people > MANY || now < e.at || now - e.at >= EVENING) return null;
            if (!p[3].isEmpty()) Collections.addAll(e.seen, p[3].split(","));
            return e;
        }
    }
}
