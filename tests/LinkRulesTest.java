package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

import sa.urtv.screensaver.games.link.LinkClue;
import sa.urtv.screensaver.games.link.LinkGame;
import sa.urtv.screensaver.games.link.LinkPicks;

/** «الكلمة المخفية» on a plain JVM (tests/link_rules_test.py): the rules, may this clue be given, who points at what, the captains in turn, whole games by chance, the bundled words. */
public class LinkRulesTest {
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static int find(LinkGame g, int kind) { for (int i = 0; i < 25; i++) if (g.key[i] == kind && !g.shown[i]) return i; return -1; }
    static LinkGame game(List<String[]> all, int seed, int first, boolean together) { return new LinkGame(LinkGame.pick(all, new LinkedHashSet<>(), new Random(seed)), new Random(seed), first, together); }

    public static void main(String[] a) throws Exception {
        List<String[]> all = LinkGame.parse(MiniJson.parse(new String(GameBundle.open("link", Files.readAllBytes(Paths.get(a[0]))), StandardCharsets.UTF_8)));
        rules(all); clues(all); picks(); captains(); chance(all); words(all);
        System.out.println(failed == 0 ? "OK" : failed + " failed"); System.exit(failed == 0 ? 0 : 1);
    }

    static void rules(List<String[]> all) {
        boolean starts = true; for (int s = 0; s < 40; s++) for (int f = 1; f <= 2; f++) { LinkGame g = game(all, s, f, false); int[] c = new int[4]; for (int k : g.key) c[k]++; starts &= g.starter == f && g.turn == f && c[f] == 9 && c[3 - f] == 8 && c[0] == 7 && c[3] == 1; }
        check("board: the team that starts has 9 words, the other 8, 7 are nobody's, 1 is forbidden; who starts can be told", starts);
        LinkGame g = game(all, 1, 1, false);
        check("clue: no word is opened before it; below 0 and above «مفتوح» are refused", !g.guess(0) && !g.clue(-1) && !g.clue(11) && g.phase == LinkGame.Phase.CLUE);
        g.clue(2); check("clue: a number gives one try more", g.guessesLeft == 3 && !g.open() && !g.mayStop());
        g.guess(find(g, 1)); check("turn: an own word goes on, and now the team may stop", g.turn == 1 && g.guessesLeft == 2 && g.mayStop());
        g.guess(find(g, 1)); g.guess(find(g, 1)); check("turn: after the number and one more it is the others' turn", g.turn == 2 && g.phase == LinkGame.Phase.CLUE && g.remaining(1) == 6 && !g.mayStop());
        g.clue(0, "شي"); boolean free = g.open(); for (int i = 0; i < 5; i++) g.guess(find(g, 2)); check("clue 0: as many as they like", free && g.turn == 2 && g.phase == LinkGame.Phase.GUESS && g.remaining(2) == 3 && g.clueWord.equals("شي"));
        g.pass(); check("stop: the turn goes on to the other team and the clue is gone", g.turn == 1 && g.phase == LinkGame.Phase.CLUE && g.clueWord.isEmpty() && g.clueNumber == 0);
        g.clue(LinkGame.UNLIMITED); check("clue «مفتوح»: as many as they like too", g.open()); g.guess(find(g, 0)); check("turn: a word that is nobody's ends it", g.turn == 2);
        g.clue(1); int before = g.remaining(1); g.guess(find(g, 1)); check("turn: the other team's word ends it and counts for them", g.turn == 1 && g.remaining(1) == before - 1);
        g.clue(1); g.guess(find(g, 3)); check("the forbidden word: whoever opens it has lost at once", g.phase == LinkGame.Phase.END && g.lostByEnd && g.winner == 2 && !g.guess(find(g, 1)) && !g.clue(1));
        LinkGame h = game(all, 5, 2, false); h.clue(9); for (int i = 0; i < 9; i++) h.guess(find(h, 2)); check("win: all nine words", h.phase == LinkGame.Phase.END && h.winner == 2 && !h.lostByEnd);
        LinkGame k = game(all, 6, 1, false); while (k.remaining(2) > 1) { if (k.turn == 1) { k.clue(1); k.guess(find(k, 0) >= 0 ? find(k, 0) : find(k, 1)); } else { k.clue(9); while (k.turn == 2 && k.remaining(2) > 1) k.guess(find(k, 2)); if (k.turn == 2) k.pass(); } }
        if (k.turn == 2) k.pass(); k.clue(1); k.guess(find(k, 2)); check("win: a team's last word opened by the other team wins it for its owner", k.winner == 2 && !k.lostByEnd);
        String open = k.openString(), key = k.keyString(); boolean same = open.length() == 25 && key.length() == 25; for (int i = 0; i < 25; i++) same &= k.shown[i] ? open.charAt(i) == key.charAt(i) : open.charAt(i) == '.'; check("what the team's phones get names no word that is not open", same);
        String few = ""; for (int n = 2; n <= 10; n++) few += LinkGame.tooFew(true, n) ? "s" : "t"; check("two or three phones play together though two teams are picked, four to ten are two teams as before (R-1840)", few.equals("ssttttttt") && !LinkGame.tooFew(false, 2) && !LinkGame.tooFew(false, 8));
        LinkGame t = game(all, 7, 2, true); int[] c = new int[4]; for (int x : t.key) c[x]++; check("together: 9 words to find, 15 nobody's, 1 forbidden", t.starter == 1 && c[1] == 9 && c[2] == 0 && c[0] == 15 && c[3] == 1);
        t.clue(1); t.guess(find(t, 0)); boolean again = t.turn == 1 && t.phase == LinkGame.Phase.CLUE; t.clue(9); for (int i = 0; i < 9; i++) t.guess(find(t, 1)); check("together: a wrong word only costs the clue; all nine win", again && t.winner == 1 && t.clues == 2);
        LinkGame u = game(all, 8, 0, true); u.timeUp(); LinkGame v = game(all, 8, 0, true); v.clue(1); v.guess(find(v, 3)); check("together: the time or the forbidden word, nobody wins", u.lostByTime && u.winner == 0 && u.phase == LinkGame.Phase.END && v.lostByEnd && v.winner == 0);
    }

    static LinkClue.Say say(String w, LinkGame g) { return LinkClue.check(w, g); }
    static void clues(List<String[]> all) {
        List<String[]> w = new ArrayList<>(); w.add(new String[] {"مدرسة", "School", "k", ""}); w.add(new String[] {"نخلة", "Palm tree", "k", ""}); for (String[] x : all) if (w.size() < 25 && !x[0].contains("بحر") && !x[1].contains("Sea") && !x[0].equals("مدرسة") && !x[0].equals("نخلة") && !x[0].contains("سفر")) w.add(x);
        LinkGame g = new LinkGame(w, new Random(1));
        boolean on = true; for (String s : new String[] {"مدرسة", "المدرسه", "مدرسات", "مَدرسة", "school", "Schools", "نخلات", "palm", "بالمدرسة"}) on &= say(s, g) == LinkClue.Say.ON_BOARD;
        check("clue: a word on the board is given back, with «ال», an ending, marks, in English too", on);
        check("clue: another word is fine; two words and none are told apart", say("سفر", g) == LinkClue.Say.FINE && say("voyage", g) == LinkClue.Say.FINE && say("سفر بعيد", g) == LinkClue.Say.TWO_WORDS && say("  ", g) == LinkClue.Say.EMPTY && say("؟!", g) == LinkClue.Say.EMPTY && say(null, g) == LinkClue.Say.EMPTY && say(" سفر ", g) == LinkClue.Say.FINE);
        g.shown[0] = true; check("clue: a word that is open may be said again", say("مدرسة", g) == LinkClue.Say.FINE);
        int wrong = 0, n = 0; for (int s = 0; s < 60; s++) { LinkGame b = game(all, s, 0, false); for (String c : new String[] {"سفر", "حب", "بارد", "كبير", "فرح", "طويل", "عيد", "رمضان", "سريع", "قديم"}) { n++; if (say(c, b) != LinkClue.Say.FINE) wrong++; } }
        check("clue: everyday clues are hardly ever refused (" + wrong + " of " + n + ")", wrong * 20 < n);
    }

    static void picks() {
        LinkPicks p = new LinkPicks(); List<Integer> here = Arrays.asList(2, 4, 6); p.point(2, 7);
        check("point: one finger is not enough, the others are named", !p.opens(2, here, true) && p.missing(2, here).equals(Arrays.asList(4, 6)) && p.opens(2, here, false));
        p.point(4, 7); p.point(6, 9); check("point: a finger elsewhere still waits, everybody sees who is where", !p.opens(2, here, true) && p.on(7).equals(Arrays.asList(2, 4)) && p.on(9).equals(Collections.singletonList(6)));
        p.point(6, 7); check("point: all on one word open it", p.opens(6, here, true)); p.point(4, 7); check("point: the same word again takes the finger away", p.of(4) == -1 && !p.opens(2, here, true) && !p.opens(4, here, false));
        check("point: a phone that is asleep or gone holds nobody up", p.opens(2, Arrays.asList(2, 6), true)); p.clear(); check("point: a new word starts with no finger", p.of(2) == -1 && p.on(7).isEmpty());
    }

    static long now = 1_000_000;
    static void captains() {
        for (int people : new int[] {4, 7, 10}) {
            GamePhoneRoom r = new GamePhoneRoom("4321", () -> now, new Random(2)); QuizRoom.Player[] p = new QuizRoom.Player[people]; for (int i = 0; i < people; i++) { now += 4000; p[i] = r.join("4321", "P" + i, i, null).player; } for (QuizRoom.Player x : p) r.stateFor(x.token, false); r.start();
            LinkCaptains c = new LinkCaptains(); c.room(r); int[] times = new int[people]; boolean own = true;
            for (int board = 0; board < people; board++) { c.round(board, 2); c.settle(0, now); own &= c.seat[0] % 2 == 0 && c.seat[1] % 2 == 1; times[c.seat[0]]++; times[c.seat[1]]++; }
            boolean fair = true; for (int t = 0; t < 2; t++) { int lo = 99, hi = 0; for (int s = t; s < people; s += 2) { lo = Math.min(lo, times[s]); hi = Math.max(hi, times[s]); } fair &= hi - lo <= 1 && lo >= 1; }
            check("captains: with " + people + " phones everybody is the captain of their own team in turn", own && fair);
            int[] once = new int[people]; for (int board = 0; board < people; board++) { c.round(board, 1); c.settle(0, now); once[c.seat[0]]++; own &= c.seat[1] == -1; } boolean each = own; for (int n : once) each &= n == 1; check("captains: together, each of " + people + " once", each);
        }
    }

    static void chance(List<String[]> all) {
        int ends = 0, black = 0, two = 0; boolean sane = true; Random rnd = new Random(9);
        for (int s = 0; s < 3000; s++) {
            LinkGame g = game(all, s, 0, s % 3 == 0); int steps = 0;
            while (g.phase != LinkGame.Phase.END && steps++ < 400) {
                if (g.phase == LinkGame.Phase.CLUE) { g.clue(rnd.nextInt(11)); continue; }
                if (g.mayStop() && rnd.nextInt(4) == 0) { g.pass(); continue; }
                int cell = rnd.nextInt(25); boolean was = g.shown[cell]; int t = g.turn, k = g.key[cell]; if (g.guess(cell) == was) sane = false;
                if (!was && g.phase != LinkGame.Phase.END && k != t && !g.together && g.turn == t) sane = false;
            }
            if (g.phase == LinkGame.Phase.END) ends++; if (g.lostByEnd) black++; if (g.winner == 2) two++; if (g.together && g.winner == 2 || !g.together && g.winner == 0) sane = false;
        }
        check("3000 games by chance: every one ends, with a winner between two teams (" + black + " by the forbidden word, " + two + " won by the second team)", ends == 3000 && sane && two > 500);
    }

    static void words(List<String[]> all) {
        List<String[]> kids = LinkGame.kids(all); Set<String> en = new HashSet<>(); for (String[] w : all) en.add(w[1].toLowerCase(Locale.ROOT));
        check("words: " + all.size() + " (at least 400), " + kids.size() + " for children (at least 250), none twice in either language", all.size() >= 400 && kids.size() >= 250 && en.size() == all.size());
        int longest = 0; for (String[] w : all) longest = Math.max(longest, Math.max(w[0].length(), w[1].length())); check("words: short enough for a card (the longest has " + longest + " letters)", longest <= 16);
        for (List<String[]> list : Arrays.asList(all, kids)) {
            LinkedHashSet<String> recent = new LinkedHashSet<>(); Set<String> seen = new HashSet<>(); boolean fresh = true, roots = true; int boards = list.size() / 25;
            for (int b = 0; b < boards; b++) {
                List<String[]> w = LinkGame.pick(list, recent, new Random(b)); Set<String> r = new HashSet<>(); for (String[] x : w) { fresh &= seen.add(x[0]); roots &= x[3].isEmpty() || r.add(x[3]); }
                List<String> line = new ArrayList<>(); for (String[] x : w) line.add(x[0]); line.addAll(recent); recent = new LinkedHashSet<>(line);
            }
            check("words: " + boards + " boards without one word again; two words of one root never lie together (but on the last board of a run, when nothing else is left)", fresh && (roots || boards > 1 && lateTwins(list)));
            List<String[]> w = LinkGame.pick(list, recent, new Random(99)); Set<String> old = new HashSet<>(new ArrayList<>(recent).subList(Math.max(0, recent.size() - 90), recent.size())); int back = 0; for (String[] x : w) if (old.contains(x[0]) || !recent.contains(x[0])) back++;
            check("words: when all were there, the ones from longest ago come first (" + back + " of 25)", back == 25);
        }
    }
    /** only the very last board of a run through the list may hold two of one root (nothing else is left): the first four fifths never */
    static boolean lateTwins(List<String[]> list) {
        LinkedHashSet<String> recent = new LinkedHashSet<>();
        for (int b = 0; b < list.size() / 25 - 1; b++) { List<String[]> w = LinkGame.pick(list, recent, new Random(b)); Set<String> r = new HashSet<>(); for (String[] x : w) if (!x[3].isEmpty() && !r.add(x[3])) return false; for (String[] x : w) recent.add(x[0]); }
        return true;
    }
}
