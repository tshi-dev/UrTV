package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import sa.urtv.screensaver.games.emoji.EmojiGame;
import sa.urtv.screensaver.games.emoji.EmojiGame.Puzzle;

/** «اقرأ الإيموجي» with its harder bank (4.4): the climbing round, the choices, the room's language, what the TV can draw. Run by tests/emoji_game_test.py. */
public class EmojiGameTest {
    static int bad = 0;
    static void check(String w, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + w); if (!ok) bad++; }
    static int[] steps(List<Puzzle> v) { int[] n = new int[4]; for (Puzzle p : v) n[p.diff]++; return n; }
    static boolean climbs(List<Puzzle> v) { for (int i = 1; i < v.size(); i++) if (v.get(i).diff < v.get(i - 1).diff) return false; return true; }
    static Set<String> ids(List<Puzzle> v) { Set<String> s = new HashSet<>(); for (Puzzle p : v) s.add(p.id); return s; }
    /** newer than Emoji 5 (Android 8) */
    static boolean newer(int c) { return c >= 0x1F6D5 && c <= 0x1F6DF || c >= 0x1F6F9 && c <= 0x1F6FF || c >= 0x1F7E0 && c <= 0x1F90F || c == 0x1F93F || c >= 0x1F94D && c <= 0x1F94F || c >= 0x1F96C && c <= 0x1F97F || c >= 0x1F998 && c <= 0x1F9BF || c >= 0x1F9C1 && c <= 0x1F9CF || c >= 0x1F9E7; }

    public static void main(String[] a) throws Exception {
        List<Puzzle> all = EmojiGame.parse(MiniJson.parse(new String(GameBundle.open("emoji", Files.readAllBytes(Paths.get(a[0]))), StandardCharsets.UTF_8)));
        List<Puzzle> en = EmojiGame.playable(all, true, s -> true), ar = EmojiGame.playable(all, false, s -> true);
        int[] l = steps(all), le = steps(en); Set<String> none = new HashSet<>();
        System.out.println("NOTE the bank: " + all.size() + " puzzles, easy " + l[1] + ", medium " + l[2] + ", hard " + l[3] + "; in English " + en.size() + ": " + le[1] + ", " + le[2] + ", " + le[3]);
        check("R-1820 the bank has over 100 hard and over 100 medium puzzles, and the 151 old ones are all still there", l[3] > 100 && l[2] > 100 && all.stream().filter(p -> p.id.startsWith("em-")).count() == 151);

        boolean ten = true, fair = true, up = true, twice = false;
        for (int s = 0; s < 200; s++) {
            Random r = new Random(s); List<Puzzle> v = EmojiGame.ladder(all, 10, 1, 0, false, none, r); int[] k = steps(v);
            ten &= v.size() == 10 && k[1] == 2 && k[2] == 4 && k[3] == 4; up &= climbs(v); twice |= ids(v).size() != v.size();
            for (int sides = 2; sides <= 6; sides++) for (int count : EmojiGame.QUESTIONS) {
                int each = QuizTeams.each(count, sides); List<Puzzle> w = EmojiGame.ladder(all, each, sides, sides * 3, false, none, r);
                twice |= ids(w).size() != w.size(); fair &= w.size() == QuizTeams.wanted(count, sides); up &= climbs(w);
                int[] first = null; for (int side = 0; side < sides; side++) { List<Puzzle> own = new ArrayList<>(); for (int i = side; i < each * sides; i += sides) own.add(w.get(i)); int[] m = steps(own); if (first == null) first = m; fair &= Arrays.equals(first, m) && m[3] > 0; }
                for (Puzzle p : w.subList(each * sides, w.size())) fair &= p.diff == 3;
            }
        }
        check("R-1820 a mixed round of 10 has 2 easy, 4 medium and 4 hard", ten); check("R-1820 it climbs: never an easier one after a harder one", up);
        check("R-1820 with one remote every side gets the same steps and a hard one at the least; a draw is decided by hard ones", fair); check("nothing comes twice in a round", !twice);
        boolean level = true, again = false; String where = "";   // a level nearly used up: `left` fresh ones of it, everything else fresh
        for (int sides = 2; sides <= 6; sides++) for (int count : EmojiGame.QUESTIONS) for (int low = 1; low <= 3; low++) for (int left = 0; left <= sides * 4; left++) for (int s = 0; s < 3; s++) {
            Set<String> asked = new HashSet<>(); int keep = left; for (Puzzle p : all) if (p.diff == low && keep-- <= 0) asked.add(p.id);
            int each = QuizTeams.each(count, sides); List<Puzzle> w = EmojiGame.ladder(all, each, sides, sides * 3, false, asked, new Random(s)); int[] first = null;
            boolean ok = w.size() == QuizTeams.wanted(count, sides) && ids(w).size() == w.size(); for (Puzzle p : w) again |= asked.contains(p.id);
            for (int side = 0; side < sides; side++) { List<Puzzle> own = new ArrayList<>(); for (int i = side; i < each * sides; i += sides) own.add(w.get(i)); int[] m = steps(own); if (first == null) first = m; ok &= Arrays.equals(first, m) && climbs(own); }
            for (Puzzle p : w.subList(each * sides, w.size())) ok &= p.diff == w.get(each * sides).diff;
            if (!ok && level) where = " (" + sides + " sides, " + count + " puzzles, " + left + " fresh of level " + low + ")"; level &= ok;
        }
        check("R-1820 a level nearly used up: every side still has the same steps as the others, 2 to 6 sides" + where, level); check("R-1821 and nothing asked before comes again for that", !again);
        for (int kind = 0; kind < 2; kind++) {   // an evening: rounds of 10 with four sides (24 puzzles) one after the other
            List<Puzzle> from = kind == 0 ? ar : en; Set<String> seen = new LinkedHashSet<>(); boolean fresh = true; int rounds = kind == 0 ? 12 : 10;
            for (int r = 0; r < rounds; r++) for (Puzzle p : EmojiGame.ladder(from, 3, 4, 12, false, seen, new Random(r))) fresh &= seen.add(p.id);
            check("R-1821 " + rounds + " rounds with one remote in one evening (" + seen.size() + " puzzles, " + (kind == 0 ? "Arabic" : "English") + "): none comes twice, a used up level gives way to a fresh one of another", fresh);
        }

        boolean own = true, ownEn = true, old = true, same = true; int[] at = new int[4]; Set<String> mine = new HashSet<>(); for (Puzzle p : all) if (p.fixed != null) mine.add(p.a[0]);
        for (Puzzle p : all) for (int s = 0; s < 6; s++) {
            EmojiGame g = new EmojiGame(1, Collections.singletonList(p), all, false, new Random(s)); List<String> o = g.options(); at[g.rightIndex()]++;
            own &= new HashSet<>(o).size() == 4 && o.get(g.rightIndex()).equals(p.a[0]) && (p.fixed == null || new HashSet<>(o).equals(new HashSet<>(p.fixed)));
            if (p.fixed == null) for (String x : o) old &= !mine.contains(x);
            same &= o.equals(new EmojiGame(4, Collections.singletonList(p), all, false, new Random(s)).options());
            if (!p.arOnly) { EmojiGame e = new EmojiGame(1, Collections.singletonList(p), en, true, new Random(s)); List<String> x = e.options(); ownEn &= new HashSet<>(x).size() == 4 && x.get(e.rightIndex()).equals(p.a[1]); for (String t : x) ownEn &= t.codePoints().noneMatch(c -> c >= 0x600 && c <= 0x6FF); }
        }
        check("R-1822 a new puzzle has the three wrong answers chosen for it, an old one only answers of old ones", own && old && all.stream().filter(p -> p.fixed == null).count() == 151);
        boolean even = true; for (int n : at) even &= n > all.size() * 6 / 5; check("the right answer stands in each of the four places about as often " + Arrays.toString(at), even);
        List<Puzzle> deck = EmojiGame.ladder(all, 10, 1, 0, false, none, new Random(9)); EmojiGame g = new EmojiGame(3, deck, all, false, new Random(77)); boolean stay = true;
        for (int i = 0; i < 10; i++) { stay &= new EmojiGame(1, deck.subList(i, 10), all, false, new Random(77)).options().equals(g.options()); g.reveal(); g.next(); }
        check("R-1823 a round that goes on from any question, with other players, has the same choices in the same places", stay && same);

        check("R-1824 an English room gets only puzzles that work in English, every one with four English answers; an Arabic room gets all", ownEn && en.stream().noneMatch(p -> p.arOnly) && le[1] >= 40 && le[2] >= 60 && le[3] >= 40 && ar.size() == all.size() && en.size() < all.size());

        check("R-1825 the pictures of a line: joined ones together, a sign older than Android not asked", EmojiGame.pictures("👨‍⚖️🍴🍯").equals(Arrays.asList("👨\u200D⚖", "🍴", "🍯")) && EmojiGame.pictures("7️⃣⛵🌊❌").equals(Arrays.asList("🌊")) && EmojiGame.pictures("👁️🖐🏽").equals(Arrays.asList("👁", "🖐🏽")));
        EmojiGame.Drawer oreo = s -> s.codePoints().noneMatch(EmojiGameTest::newer); List<Puzzle> o8 = EmojiGame.playable(all, false, oreo); Set<String> gone = ids(all); gone.removeAll(ids(o8));
        check("R-1825 a TV that lacks a picture never asks it: on Android 8 the old ones with a newer emoji stay away (" + gone.size() + "), all others and all new ones play", gone.size() >= 7 && gone.size() <= 9 && gone.stream().allMatch(x -> x.startsWith("em-")) && o8.size() == all.size() - gone.size());
        check("no puzzle shows two men or two women hand in hand, a flag, an alcoholic drink, dice or a crystal ball", all.stream().filter(p -> p.fixed != null).allMatch(p -> p.emoji.codePoints().noneMatch(c -> c >= 0x1F46B && c <= 0x1F46D || c >= 0x1F1E6 && c <= 0x1F1FF || c >= 0x1F377 && c <= 0x1F37B || c == 0x1F37E || c == 0x1F3B2 || c == 0x1F52E)));
        System.exit(bad > 0 ? 1 : 0);
    }
}
