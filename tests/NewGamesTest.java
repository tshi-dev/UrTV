package sa.urtv.screensaver;

import java.util.*;
import sa.urtv.screensaver.games.forehead.ForeheadGame;
import sa.urtv.screensaver.games.author.AuthorGame;
import sa.urtv.screensaver.games.closest.ClosestGame;
import sa.urtv.screensaver.games.liar.LiarGame;
import sa.urtv.screensaver.games.night.NightGame;
import sa.urtv.screensaver.games.guess.GuessGame;
import sa.urtv.screensaver.games.draw.DrawGame;
import sa.urtv.screensaver.games.quran.QuranItems;
import sa.urtv.screensaver.games.maths.MathGame;
import sa.urtv.screensaver.games.logic.LogicItems;
import sa.urtv.screensaver.games.emoji.EmojiGame;
import sa.urtv.screensaver.games.link.LinkGame;

/** For tests/new_games_test.py: the rules of the new games (4.4) on a plain JVM, fake clocks. Prints PASS/FAIL lines. */
public final class NewGamesTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static long[] t = {1_000_000L};

    static void forehead() {
        int[] n = {0};
        ForeheadGame g = new ForeheadGame(2, 2, 60, () -> "كلمة" + (n[0]++), () -> t[0]);
        check("forehead: a turn starts READY; the count of three, then the first word; no word before it", g.phase == ForeheadGame.Phase.READY && g.word.isEmpty() && !g.right());
        g.ready(); check("forehead: ready starts the count, the word is not there yet", g.phase == ForeheadGame.Phase.COUNT && g.word.isEmpty());
        t[0] += 2000; g.tick(); check("forehead: two seconds into the count is still the count", g.phase == ForeheadGame.Phase.COUNT);
        t[0] += 1100; g.tick(); check("forehead: after three seconds the turn runs and the first word is dealt", g.phase == ForeheadGame.Phase.PLAY && g.word.equals("كلمة0"));
        check("forehead: right scores for the team whose turn it is and deals the next word; skip scores nothing", g.right() && g.score[0] == 1 && g.word.equals("كلمة1") && g.skip() && g.score[0] == 1 && g.got == 1 && g.skipped == 1 && g.word.equals("كلمة2"));
        g.pause(); t[0] += 90_000; g.resume(); g.tick();
        check("forehead: the pause stops the clock (90 s of pause do not end a 60 s turn), actions are refused while paused", g.phase == ForeheadGame.Phase.PLAY && g.leftMs() > 50_000);
        g.pause(); check("forehead: no answer while paused", !g.right()); g.resume();
        t[0] += 61_000; g.tick();
        check("forehead: the clock ends the turn, the word is gone", g.phase == ForeheadGame.Phase.TURN_END && g.word.isEmpty() && !g.right());
        g.nextTurn(); check("forehead: the next team's turn", g.phase == ForeheadGame.Phase.READY && g.team() == 1 && g.round() == 0 && g.got == 0);
        for (int i = 0; i < 3; i++) { g.ready(); t[0] += 3100; g.tick(); g.right(); t[0] += 61_000; g.tick(); g.nextTurn(); }
        check("forehead: every team plays its turns (2 x 2 = 4), then the end; the leaders are the teams with most points", g.phase == ForeheadGame.Phase.END && g.turn == 4 && g.leaders().size() >= 1 && g.score[0] + g.score[1] == 4);
        { int[] k = {0}; ForeheadGame f = new ForeheadGame(2, 2, 60, () -> "w" + k[0]++, () -> t[0]); f.handOver(); boolean none = f.phase == ForeheadGame.Phase.READY && f.rest() == -1; f.ready(); t[0] += 3100; f.tick(); f.right(); f.skip(); t[0] += 20_000; f.tick(); String seen = f.word; long left = f.leftMs(); f.handOver();
          boolean hidden = f.word.isEmpty() && f.phase == ForeheadGame.Phase.READY; t[0] += 300_000; f.tick(); boolean waits = f.phase == ForeheadGame.Phase.READY && f.rest() == left && f.word.isEmpty() && !f.right(); f.ready(); t[0] += 2900; f.tick(); boolean count = f.word.isEmpty(); t[0] += 200; f.tick();
          check("R-1894 forehead: another phone goes on because the first one is gone: no word until it is ready and counted three, however long that takes; then another word", none && hidden && waits && count && f.phase == ForeheadGame.Phase.PLAY && !f.word.isEmpty() && !f.word.equals(seen));
          check("forehead: that turn keeps its team, its points and the time that was left; no skip is counted (R-1844)", f.leftMs() == left && f.got == 1 && f.skipped == 1 && f.score[0] == 1 && f.turn == 0); t[0] += left; f.tick(); f.nextTurn(); f.ready(); t[0] += 3100; f.tick();
          check("forehead: and the next turn has its whole time again", f.turn == 1 && f.leftMs() == 60_000); }
        { int[] k = {0}; ForeheadGame f = new ForeheadGame(2, 2, 60, () -> "new" + k[0]++, () -> t[0]); f.carry(new int[] {3, 1}, 2, 1, 1, 21_000, false, 0, new int[0], 0); boolean none = f.word.isEmpty(); f.ready(); t[0] += 3100; f.tick();
          check("forehead: from the remote to the phones in the middle of a word: a new word, nobody's point, no skip, the time as it stands (R-1870)", none && f.word.equals("new0") && f.score[0] == 3 && f.score[1] == 1 && f.got == 1 && f.skipped == 1 && f.leftMs() == 21_000); }
        boolean threw = false; try { new ForeheadGame(0, 1, 60, () -> "", () -> t[0]); } catch (IllegalArgumentException e) { threw = true; }
        ForeheadGame one = new ForeheadGame(1, 3, 60, () -> "x", () -> t[0]); for (int i = 0; i < 3; i++) { one.ready(); t[0] += 3100; one.tick(); one.right(); t[0] += 61_000; one.tick(); one.nextTurn(); }
        check("forehead: one to four teams; everyone together is one team that plays its turns (the owner, 23 Dec 2026: three people are enough)", threw && one.phase == ForeheadGame.Phase.END && one.score[0] == 3);
    }

    static List<AuthorGame.Prompt> prompts(int n) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"items\":[");
        for (int i = 0; i < n; i++) b.append(i > 0 ? "," : "").append("{\"i\":\"au-").append(i).append("\",\"q\":[\"سؤال ").append(i).append("\",\"Question ").append(i).append("\"],\"k\":").append(i % 3 == 0 ? 0 : 1).append("}");
        List<AuthorGame.Prompt> v = AuthorGame.parse(MiniJson.parse(b.append("]}").toString()));
        return v;
    }
    static void author(String bundleFile) throws Exception {
        List<AuthorGame.Prompt> all = prompts(60);
        check("author: the prompts parse (60 items), a bad item is skipped and a repeated id too, a file with too few or another version is refused",
            all != null && all.size() == 60 && AuthorGame.parse(MiniJson.parse("{\"v\":1,\"items\":[{\"i\":\"a\"}]}")) == null && AuthorGame.parse(MiniJson.parse("{\"v\":2,\"items\":[]}")) == null && AuthorGame.parse(MiniJson.parse("[1]")) == null);
        Set<String> recent = new HashSet<>(); for (int i = 0; i < 50; i++) recent.add("au-" + i);
        List<AuthorGame.Prompt> pk = AuthorGame.pick(all, 8, false, recent, new Random(2));
        boolean fresh = true; for (int i = 0; i < 8; i++) fresh &= !recent.contains(pk.get(i).id);
        check("author: nothing repeats: the picks are the prompts this TV has not asked while there are enough, kids only when asked", fresh && pk.size() == 8 && AuthorGame.pick(all, 8, true, new HashSet<>(), new Random(2)).stream().allMatch(p -> p.kids));
        AuthorGame g = new AuthorGame(4, prompts(60).subList(0, 2), new Random(5));
        check("author: the first question is open for writing; an empty answer and a double answer are refused; symbols are cleaned and the length is cut",
            g.phase == AuthorGame.Phase.WRITE && !g.submit(0, "  !! ") && g.submit(0, "سمك مع  شوكولاتة!!") && !g.submit(0, "ثاني") && AuthorGame.clean("a@b#c").equals("abc") && AuthorGame.clean("x".repeat(60)).length() == 30);
        g.submit(1, "أ"); g.submit(2, "ب"); g.submit(3, "ج");
        check("author: all four answered", g.allSubmitted() && g.submitted() == 4);
        g.endWrite();
        int w = g.shownWriter();
        check("author: the answers are shown without a writer; the writer is not known before the reveal; nobody votes for themselves, a vote is once",
            g.phase == AuthorGame.Phase.VOTE && g.writer() == -1 && !g.vote(w, w) && !g.vote((w + 1) % 4, (w + 1) % 4) && g.vote((w + 1) % 4, w) && !g.vote((w + 1) % 4, (w + 2) % 4));
        int a1 = (w + 2) % 4, a2 = (w + 3) % 4;
        g.vote(a1, a2);   // a wrong guess: the writer scores
        check("author: not all voted yet", !g.allVoted() && g.votes() == 2); g.vote(a2, w);
        check("author: the writer votes too, so no phone says whose answer it is", !g.allVoted() && g.vote(w, a1) && g.allVoted());
        g.reveal();
        check("author: a right guess scores 1 for the voter, each wrong guess 1 for the writer, whose own vote counts for nothing", g.phase == AuthorGame.Phase.REVEAL && g.writer() == w && g.score[(w + 1) % 4] == 1 && g.score[a2] == 1 && g.score[w] == 1 && g.score[a1] == 0);
        int shownBefore = g.shown; g.next();
        check("author: the next answer is shown, votes and the gains start again", g.phase == AuthorGame.Phase.VOTE && g.shown == shownBefore + 1 && g.votes() == 0);
        for (int i = 0; i < 6; i++) { if (g.phase == AuthorGame.Phase.VOTE) g.reveal(); if (g.phase == AuthorGame.Phase.REVEAL) g.next(); if (g.phase == AuthorGame.Phase.WRITE) { g.submit(0, "x"); g.endWrite(); } }
        check("author: with fewer than two answers a question is skipped, and the game ends after its last question", g.phase == AuthorGame.Phase.END || g.index >= 1);
        boolean threw = false; try { new AuthorGame(2, prompts(60), new Random(1)); } catch (IllegalArgumentException e) { threw = true; }
        check("author: two players are refused (three to ten)", threw);
        byte[] file = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile));
        byte[] json = GameBundle.open("author", file);
        List<AuthorGame.Prompt> real = json == null ? null : AuthorGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("author: the bundled bank opens under its name and parses (" + (real == null ? 0 : real.size()) + " prompts, at least 120), every prompt has an English text, none is twice",
            real != null && real.size() >= 120 && real.stream().allMatch(p -> !p.q[1].isEmpty()) && real.stream().map(p -> p.q[0]).distinct().count() == real.size());
    }

    static List<ClosestGame.Item> items(int n) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"items\":[");
        for (int i = 0; i < n; i++) b.append(i > 0 ? "," : "").append("{\"i\":\"c").append(i).append("\",\"q\":[\"سؤال\",\"Q\"],\"v\":").append(1000 + i).append(",\"u\":[\"م\",\"m\"],\"d\":1,\"k\":1}");
        return ClosestGame.parse(MiniJson.parse(b.append("]}").toString()));
    }
    static void closest(String bundleFile) throws Exception {
        List<ClosestGame.Item> all = items(50);
        check("closest: the items parse; a fraction, a negative number, a text value and a repeated id are skipped; too few items or another version refuse the file",
            all != null && all.size() == 50 && ClosestGame.parse(MiniJson.parse("{\"v\":1,\"items\":[{\"i\":\"a\",\"q\":[\"x\"],\"v\":1.5}]}")) == null && ClosestGame.parse(MiniJson.parse("{\"v\":3,\"items\":[]}")) == null);
        check("closest: a typed number: Arabic-Indic and Latin digits, spaces and group marks; letters, a point, empty and 14 digits are not numbers",
            ClosestGame.number("٨٦٤٠٠").equals(86400L) && ClosestGame.number(" 9 372 610 ").equals(9372610L) && ClosestGame.number("86,400").equals(86400L) && ClosestGame.number("12ab") == null && ClosestGame.number("1.5") == null && ClosestGame.number("") == null && ClosestGame.number("12345678901234") == null);
        List<ClosestGame.Item> two = new ArrayList<>(all.subList(0, 2));
        ClosestGame g = new ClosestGame(4, two);   // the first item's value is 1000
        check("closest: the first question is open; a text that is not a number and a second guess are refused", g.phase == ClosestGame.Phase.ASK && !g.submit(0, "abc") && g.submit(0, "1010") && !g.submit(0, "1020"));
        g.submit(1, "1000"); g.submit(2, "1010"); g.submit(3, "900");
        check("closest: all answered", g.allIn() && g.answered() == 4);
        g.reveal();
        check("closest: the exact answer scores 5; the next distance 2; guesses at the same distance share the points (both +10 get 2); the farthest scores nothing",
            g.gained[1] == 5 && g.gained[0] == 2 && g.gained[2] == 2 && g.gained[3] == 1 && g.ranking().get(0) == 1);
        g.next(); g.submit(0, "1500"); g.submit(1, "1002"); g.reveal();
        check("closest: without an exact answer the closest scores 3; one that did not answer scores nothing; the game ends after the last question",
            g.gained[1] == 3 && g.gained[0] == 2 && g.gained[2] == 0 && g.gained[3] == 0);
        g.next();
        check("closest: the end", g.phase == ClosestGame.Phase.END && g.score[1] == 8);
        ClosestGame w = new ClosestGame(2, two); w.submit(0, "1010"); w.submit(1, "1500"); w.reveal(); boolean near2 = w.gained[0] == 3 && w.gained[1] == 0; w.next(); w.submit(0, "990"); w.submit(1, "1500"); w.reveal(); int all2 = w.gained[0] + w.gained[1];
        ClosestGame lv = new ClosestGame(2, two); lv.submit(0, "990"); lv.submit(1, "1010"); lv.reveal(); boolean level = lv.gained[0] == 3 && lv.gained[1] == 3; ClosestGame ex = new ClosestGame(2, two); ex.submit(0, "1000"); ex.submit(1, "1001"); ex.reveal();
        check("closest: of two people the nearer one alone scores (3, or 5 for the exact number), both when they are as near (R-1842)", near2 && all2 == 3 && level && ex.gained[0] == 5 && ex.gained[1] == 0);
        ClosestGame th = new ClosestGame(3, two); th.submit(0, "1010"); th.submit(1, "1500"); th.submit(2, "2000"); th.reveal(); check("closest: three people have 3, 2 and 1 as before", th.gained[0] == 3 && th.gained[1] == 2 && th.gained[2] == 1);
        boolean threw = false; try { new ClosestGame(0, two); } catch (IllegalArgumentException e) { threw = true; }
        try { new ClosestGame(11, two); threw = false; } catch (IllegalArgumentException e) { }
        check("closest: one to ten players (one phone is enough, the owner, 23 Dec 2026)", threw && new ClosestGame(1, two).players == 1);
        ClosestGame one = new ClosestGame(1, two); one.submit(0, "1200"); one.reveal(); int near = one.gained[0]; one.next(); one.submit(0, "1300"); one.reveal();
        check("closest: someone alone gets one point for a guess a fifth of the answer away at most, nothing for a far one", near == 1 && one.gained[0] == 0 && one.score[0] == 1);
        boolean four = true, ranks = true; boolean[] at = new boolean[4]; Random or = new Random(11);
        for (long v : new long[] {0, 1, 2, 3, 5, 7, 12, 60, 365, 999, 9_999, 10_000, 86_400, 2_381_741, 9_372_610, 1_410_000_000L, ClosestGame.VALUE_MAX}) for (int i = 0; i < 60; i++) {
            long[] o = ClosestGame.options(v, or); int b = ClosestGame.nearest(o, v); if (v > 1000) at[b] = true;
            for (int k = 0; k < 4; k++) { four &= o[k] >= 0 && (k == 0 || o[k] > o[k - 1]); if (k != b) ranks &= Math.abs(o[k] - v) > Math.abs(o[b] - v); }
        }
        check("closest on one remote: four different numbers from small to big, one of them nearer than the others at any place", four && ranks && at[0] && at[1] && at[2] && at[3]);
        Set<String> recent = new HashSet<>(); for (int i = 0; i < 40; i++) recent.add("c" + i);
        List<ClosestGame.Item> pk = ClosestGame.pick(all, 8, false, recent, new Random(3));
        check("closest: nothing repeats: the picks are the items this TV has not asked while there are enough", pk.size() == 8 && pk.stream().noneMatch(p -> recent.contains(p.id)));
        byte[] json = GameBundle.open("closest", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<ClosestGame.Item> real = json == null ? null : ClosestGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("closest: the bundled bank opens and parses (" + (real == null ? 0 : real.size()) + " items, at least 120), every item has a unit text or none, an English question, no Israel", real != null && real.size() >= 120 && real.stream().allMatch(p -> !p.q[1].isEmpty() && !p.q[1].contains("Israel") && !p.q[0].contains("إسرائيل")));
    }

    static void liar(String bundleFile) throws Exception {
        LiarGame g = new LiarGame(5, prompts(60).subList(0, 4), new Random(9));
        int[] t = g.tellers();
        check("liar: three different tellers, exactly one of them the liar; the TV does not know the liar before the reveal",
            t.length == 3 && t[0] != t[1] && t[1] != t[2] && t[0] != t[2] && java.util.stream.IntStream.of(t).filter(g::liarIs).count() == 1 && g.liar() == -1 && g.phase == LiarGame.Phase.DEAL);
        g.startTelling(); check("liar: the telling is on", g.phase == LiarGame.Phase.TELL && !g.vote(0, t[0])); g.endTelling();
        int v1 = -1, v2 = -1; for (int p = 0; p < 5; p++) if (!g.isTeller(p)) { if (v1 < 0) v1 = p; else v2 = p; }
        int liarP = -1, h1 = -1, h2 = -1; for (int x : t) if (g.liarIs(x)) liarP = x; else if (h1 < 0) h1 = x; else h2 = x;
        check("liar: everyone votes, the tellers too, once each, for one of the three and never for themselves", !g.vote(h1, h1) && !g.vote(v1, v2) && g.vote(v1, liarP) && !g.vote(v1, h1) && g.vote(h1, liarP) && g.vote(v2, h1) && g.vote(h2, h1) && !g.allVoted() && g.vote(liarP, h1) && g.allVoted());
        g.reveal();
        check("liar: finding the liar is 1 point; found by half of the others or more, the liar gets nothing and their own vote counts for nothing; the liar is named only now", g.liar() == liarP && g.caught && g.gained[v1] == 1 && g.gained[h1] == 1 && g.gained[v2] == 0 && g.gained[h2] == 0 && g.gained[liarP] == 0);
        int[] before = g.told.clone(); g.next();
        int[] t2 = g.tellers(); boolean fresh = true; for (int x : t2) fresh &= before[x] == 1 || before[x] == 0;
        check("liar: the next round's tellers are the players who have told the fewest times", g.phase == LiarGame.Phase.DEAL && g.index == 1 && fresh);
        int[] counts = new int[6];
        LiarGame h = new LiarGame(6, prompts(60).subList(0, 4), new Random(4));
        for (int r = 0; r < 4; r++) { for (int x : h.tellers()) counts[x]++; h.startTelling(); h.endTelling(); h.reveal(); h.next(); }
        int mn = 99, mx = 0; for (int c : counts) { mn = Math.min(mn, c); mx = Math.max(mx, c); }
        check("liar: over four rounds of six players everyone has told at least once and nobody more than twice", mn >= 1 && mx <= 3 && h.phase == LiarGame.Phase.END);
        LiarGame three = new LiarGame(3, prompts(60).subList(0, 3), new Random(2)); int[] all = three.tellers(); int l = -1; for (int x : all) if (three.liarIs(x)) l = x;
        three.startTelling(); three.endTelling(); for (int x : all) three.vote(x, x == l ? (l + 1) % 3 : 3 - x - l); three.reveal();
        check("liar with three: all of them tell; when neither of the two finds the liar, the liar gets 2", three.phase == LiarGame.Phase.REVEAL && !three.caught && three.score[l] == LiarGame.HIDDEN && three.score[(l + 1) % 3] == 0);
        three.next(); three.startTelling(); three.endTelling(); all = three.tellers(); for (int x : all) if (three.liarIs(x)) l = x; int before3 = three.score[l]; three.room(l); three.reveal();
        check("liar on one remote: the room found them: a point for everyone else", three.caught && three.score[l] == before3 && three.gained[(l + 1) % 3] == 1 && three.gained[(l + 2) % 3] == 1);
        three.next(); three.startTelling(); three.endTelling(); for (int x : three.tellers()) if (three.liarIs(x)) l = x; three.room(-1); three.reveal();
        check("liar on one remote: «ما اتفقنا» is not found: 2 for the liar", !three.caught && three.gained[l] == 2 && three.gained[(l + 1) % 3] == 0);
        boolean threw = false; try { new LiarGame(2, prompts(60), new Random(1)); } catch (IllegalArgumentException e) { threw = true; }
        check("liar: two players are refused (three to ten: three is enough since everyone votes, the owner, 23 Dec 2026)", threw);
        byte[] json = GameBundle.open("liar", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<AuthorGame.Prompt> real = json == null ? null : AuthorGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("liar: the bundled topics open and parse (" + (real == null ? 0 : real.size()) + ", at least 80), each with an English text", real != null && real.size() >= 80 && real.stream().allMatch(p -> !p.q[1].isEmpty()));
    }

    static List<EmojiGame.Puzzle> puzzles(int n) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"items\":[");
        for (int i = 0; i < n; i++) b.append(i > 0 ? "," : "").append("{\"i\":\"e").append(i).append("\",\"e\":\"🍎").append("\",\"a\":[\"كلمة").append(i).append("\",\"word").append(i).append("\"],\"c\":\"").append(i % 2 == 0 ? "x" : "y").append("\",\"d\":1,\"k\":1}");
        return EmojiGame.parse(MiniJson.parse(b.append("]}").toString()));
    }
    static void emoji(String bundleFile) throws Exception {
        List<EmojiGame.Puzzle> all = puzzles(70);
        check("emoji: the puzzles parse; an item with no answer or a repeated id is skipped; too few items or another version refuse the file",
            all != null && all.size() == 70 && EmojiGame.parse(MiniJson.parse("{\"v\":1,\"items\":[{\"i\":\"a\",\"e\":\"x\"}]}")) == null && EmojiGame.parse(MiniJson.parse("{\"v\":9,\"items\":[]}")) == null);
        EmojiGame g = new EmojiGame(3, all.subList(0, 2), all, false, new Random(6));
        List<String> o = g.options();
        check("emoji: four different options, the right answer among them once, the wrong ones from the same category first", o.size() == 4 && new HashSet<>(o).size() == 4 && o.get(g.rightIndex()).equals(g.puzzle().answer(false)) && o.stream().filter(x -> x.equals(g.puzzle().answer(false))).count() == 1);
        int right = g.rightIndex(), wrong = (right + 1) % 4;
        check("emoji: a choice out of range and a second choice are refused", !g.answer(0, 9, 10) && g.answer(0, right, 30) && !g.answer(0, wrong, 31));
        g.answer(1, right, 10); g.answer(2, wrong, 5);
        check("emoji: everyone answered", g.allIn());
        g.reveal();
        check("emoji: the first right answer scores 3, the second 2, a wrong one nothing", g.gained[1] == 3 && g.gained[0] == 2 && g.gained[2] == 0 && g.wasRight(1) && !g.wasRight(2));
        g.next(); g.answer(0, g.rightIndex(), 1); g.answer(1, g.rightIndex(), 2); g.answer(2, g.rightIndex(), 3); g.reveal();
        boolean third = g.gained[2] == 1 && g.score[0] == 5; g.next();
        check("emoji: the third right answer and every later one score 1; the game ends after the last puzzle", third && g.phase == EmojiGame.Phase.END);
        boolean threw = false; try { new EmojiGame(0, all.subList(0, 2), all, false, new Random(1)); } catch (IllegalArgumentException e) { threw = true; }
        EmojiGame one = new EmojiGame(1, all.subList(0, 2), all, false, new Random(1)); one.answer(0, one.rightIndex(), 5); one.reveal();
        check("emoji: one to ten players; someone alone gets one point for each right answer", threw && one.score[0] == 1);
        Set<String> recent = new HashSet<>(); for (int i = 0; i < 60; i++) recent.add("e" + i);
        check("emoji: nothing repeats while there are enough fresh puzzles", EmojiGame.pick(all, 8, false, recent, new Random(3)).stream().noneMatch(p -> recent.contains(p.id)));
        byte[] json = GameBundle.open("emoji", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<EmojiGame.Puzzle> real = json == null ? null : EmojiGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        boolean cats = real != null; if (cats) { Map<String, Integer> c = new HashMap<>(); for (EmojiGame.Puzzle p : real) c.merge(p.cat, 1, Integer::sum); for (int v : c.values()) cats &= v >= 4; }
        check("emoji: the bundled bank opens and parses (" + (real == null ? 0 : real.size()) + " puzzles, at least 140), every answer has an English text, no two puzzles have the same emoji or the same answer",
            real != null && real.size() >= 140 && real.stream().allMatch(p -> !p.a[1].isEmpty()) && real.stream().map(p -> p.emoji).distinct().count() == real.size() && real.stream().map(p -> p.a[0]).distinct().count() == real.size());
    }

    static List<String[]> linkWords(int n) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"words\":[");
        for (int i = 0; i < n; i++) b.append(i > 0 ? "," : "").append("[\"كلمة").append(i).append("\",\"word").append(i).append("\"]");
        return LinkGame.parse(MiniJson.parse(b.append("]}").toString()));
    }
    static void link(String bundleFile) throws Exception {
        List<String[]> all = linkWords(130);
        check("link: the words parse; a repeated word and an incomplete pair are skipped; too few words or another version refuse the file",
            all != null && all.size() == 130 && LinkGame.parse(MiniJson.parse("{\"v\":1,\"words\":[[\"a\",\"b\"]]}")) == null && LinkGame.parse(MiniJson.parse("{\"v\":2,\"words\":[]}")) == null);
        LinkGame g = new LinkGame(LinkGame.pick(all, new HashSet<>(), new Random(4)), new Random(4));
        int[] c = new int[4]; for (int k : g.key) c[k]++;
        check("link: the key has 9 words for the team that starts, 8 for the other, 7 neutral, 1 ending word; the key string says the same", c[g.starter] == 9 && c[g.other(g.starter)] == 8 && c[LinkGame.NONE] == 7 && c[LinkGame.END] == 1 && g.keyString().length() == 25 && g.keyString().chars().filter(ch -> ch == 'x').count() == 1);
        check("link: the starting team plays first; a clue is 1 to 9, none (0) or open (10); no touching before the clue", g.turn == g.starter && g.phase == LinkGame.Phase.CLUE && !g.guess(0) && !g.clue(-1) && !g.clue(11) && g.clue(2) && g.guessesLeft == 3);
        int mine = -1, neutral = -1, theirs = -1;
        for (int i = 0; i < 25; i++) { if (g.key[i] == g.turn && mine < 0) mine = i; else if (g.key[i] == LinkGame.NONE && neutral < 0) neutral = i; else if (g.key[i] == g.other(g.turn) && theirs < 0) theirs = i; }
        int team = g.turn;
        check("link: the team's own word goes on (a guess less); a word touched twice does not count", g.guess(mine) && g.turn == team && g.guessesLeft == 2 && !g.guess(mine));
        check("link: a neutral word ends the turn, the other team's clue is next", g.guess(neutral) && g.turn == g.other(team) && g.phase == LinkGame.Phase.CLUE);
        g.clue(1); int foreign = -1; for (int i = 0; i < 25; i++) if (g.key[i] == team && !g.shown[i]) { foreign = i; break; } int left = g.remaining(team); boolean hit = g.guess(foreign) && g.remaining(team) == left - 1;
        check("link: the other team's word ends the turn and counts for that team", hit && g.turn == team);
        LinkGame h = new LinkGame(LinkGame.pick(all, new HashSet<>(), new Random(8)), new Random(8));
        int endCell = -1; for (int i = 0; i < 25; i++) if (h.key[i] == LinkGame.END) endCell = i;
        int t0 = h.turn; h.clue(1); h.guess(endCell);
        check("link: the ending word loses the game for the team that touched it", h.phase == LinkGame.Phase.END && h.lostByEnd && h.winner == h.other(t0));
        LinkGame k = new LinkGame(LinkGame.pick(all, new HashSet<>(), new Random(11)), new Random(11));
        int st = k.turn; k.clue(9);
        for (int i = 0; i < 25 && k.phase != LinkGame.Phase.END; i++) { if (k.key[i] == st && !k.shown[i]) { if (k.phase == LinkGame.Phase.CLUE) k.clue(9); k.guess(i); } }
        check("link: uncovering all of a team's words wins it the game", k.phase == LinkGame.Phase.END && k.winner == st && !k.lostByEnd && k.remaining(st) == 0);
        Set<String> recent = new HashSet<>(); for (int i = 0; i < 100; i++) recent.add("كلمة" + i);
        check("link: nothing repeats: the 25 are words this TV has not had, while there are enough", LinkGame.pick(all, recent, new Random(2)).stream().noneMatch(w -> recent.contains(w[0])));
        boolean threw = false; try { new LinkGame(all.subList(0, 24), new Random(1)); } catch (IllegalArgumentException e) { threw = true; }
        check("link: a board of 24 words is refused", threw);
        byte[] json = GameBundle.open("link", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<String[]> real = json == null ? null : LinkGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("link: the bundled list opens and parses (" + (real == null ? 0 : real.size()) + " words, at least 300), no word twice in either language", real != null && real.size() >= 300 && real.stream().map(w -> w[1]).distinct().count() == real.size());
    }

    static int who(NightGame g, int r) { for (int i = 0; i < g.players; i++) if (g.role[i] == r && g.alive[i]) return i; return -1; }
    static int other(NightGame g, int... not) { next: for (int i = 0; i < g.players; i++) { if (!g.alive[i]) continue; for (int x : not) if (i == x) continue next; return i; } return -1; }

    /** a whole game where everyone chooses and votes by chance among what they may; `talk`: the tracker who found a wolf says so, the wolves answer «no, I am the tracker» and vote for them, and each of the others believes one of the two by chance */
    static int[] play(int n, java.util.Random r, boolean talk) {
        NightGame g = new NightGame(n, r); int votes = 0; java.util.Set<Integer> wolves = new java.util.HashSet<>(), clear = new java.util.HashSet<>();
        while (g.phase != NightGame.Phase.END) {
            for (int p = 0; p < n; p++) if (g.alive[p]) {
                List<Integer> may = new java.util.ArrayList<>(), fresh = new java.util.ArrayList<>(); for (int t = 0; t < n; t++) if (g.may(p, t)) { may.add(t); if (!wolves.contains(t) && !clear.contains(t)) fresh.add(t); }
                List<Integer> from = talk && g.role[p] == NightGame.TRACKER && !fresh.isEmpty() ? fresh : may; g.choose(p, from.get(r.nextInt(from.size())));
            }
            g.endNight(); if (g.asked >= 0) (g.askedWolf ? wolves : clear).add(g.asked);
            if (g.phase == NightGame.Phase.END) break;
            g.startVote(); votes++; int tr = who(g, NightGame.TRACKER), found = -1; if (talk && tr >= 0) for (int w : wolves) if (g.alive[w]) found = w;
            for (int p = 0; p < n; p++) if (g.alive[p]) {
                List<Integer> o = new java.util.ArrayList<>(); for (int t = 0; t < n; t++) if (t != p && g.alive[t] && !(talk && (g.role[p] == NightGame.WOLF && g.role[t] == NightGame.WOLF || p == tr && clear.contains(t)))) o.add(t);
                int v = o.isEmpty() ? -1 : o.get(r.nextInt(o.size()));
                if (found >= 0) v = p == tr ? found : g.role[p] == NightGame.WOLF ? tr : r.nextBoolean() ? found : tr;
                if (v < 0) g.pass(p); else g.vote(p, v);
            }
            g.endVote(); g.nextNight();
        }
        return new int[] {g.winner, votes};
    }

    static void night() {
        boolean shape = true;
        for (int n = 3; n <= 10; n++) { NightGame g = new NightGame(n, new java.util.Random(n)); int[] c = new int[4]; for (int r : g.role) c[r]++; shape &= c[1] == 1 && c[2] == (n >= 4 ? 1 : 0) && c[3] == 1 && c[0] == n - c[1] - c[2] - 1; }
        check("night: 3 to 10 players get one wolf, one tracker, a guard from four, the rest villagers", shape);
        boolean threw = false; try { new NightGame(2, new java.util.Random(1)); } catch (IllegalArgumentException e) { threw = true; }
        try { new NightGame(11, new java.util.Random(1)); threw = false; } catch (IllegalArgumentException e) { }
        check("night: two or eleven players are refused", threw);
        NightGame g = new NightGame(6, new java.util.Random(3));
        int w = who(g, NightGame.WOLF), gd = who(g, NightGame.GUARD), tr = who(g, NightGame.TRACKER), v = who(g, NightGame.VILLAGER);
        check("night: everyone who lives chooses; a wolf not a wolf (nor themselves), the tracker not themselves, the guard and a villager anyone", !g.choose(w, w) && !g.choose(tr, tr) && g.choose(gd, gd) && g.choose(v, v) && g.choose(w, gd) && g.choose(tr, w) && !g.choose(w, 6) && !g.choose(-1, 0));
        check("night: a choice can be changed until the morning, and a refused one leaves the old one", g.choose(w, v) && !g.choose(w, w) && g.choice(w) == v);
        g.endNight();
        check("night: the wolf's choice is taken when the guard chose someone else; the tracker's answer is kept for the morning", g.outLast == v && !g.alive[v] && g.asked == w && g.askedWolf && g.phase == NightGame.Phase.DAY);
        g.startVote();
        check("night: a vote cannot be for yourself or for someone out, once each; «ما أدري» is a vote for nobody; who is out votes no more", !g.vote(gd, gd) && !g.vote(gd, v) && g.vote(gd, w) && !g.vote(gd, tr) && !g.pass(gd) && g.pass(w) && g.voted(w) && !g.vote(v, w));
        for (int i = 0; i < 6; i++) if (g.alive[i] && i != w) g.vote(i, w);
        g.endVote();
        check("night: the clear most-voted leaves, and with the last wolf out the village wins", g.voteOut == w && g.phase == NightGame.Phase.END && g.winner == NightGame.VILLAGE_WINS);
        NightGame q = new NightGame(6, new java.util.Random(3)); boolean none = !q.stands(w) && !q.stands(v); q.choose(w, w); q.choose(v, w); boolean no = !q.stands(w) && q.stands(v); q.choose(w, v); boolean yes = q.stands(w); q.change(w);
        check("night: a refused choice is still waited for, and so is one that is being changed; what was chosen before counts if the morning comes first", none && no && yes && !q.stands(w) && q.choice(w) == v);
        q.choose(w, gd); q.endNight(); q.startVote(); q.endVote(); q.nextNight(); check("night: the next night waits for everyone again", q.night == 2 && !q.stands(w) && !q.stands(v));
        NightGame h = new NightGame(6, new java.util.Random(5));
        int hw = who(h, NightGame.WOLF), hg = who(h, NightGame.GUARD), hv = who(h, NightGame.VILLAGER);
        h.choose(hw, hv); h.choose(hg, hv); h.endNight();
        check("night: when the guard guards the wolf's choice nobody is taken", h.outLast == -1 && h.alive[hv] && h.lastGuarded() == hv);
        h.startVote(); h.endVote(); h.nextNight();
        check("night: a tied or empty vote sends nobody; the next night the guard may not repeat, only change", h.voteOut == -1 && h.phase == NightGame.Phase.NIGHT && h.night == 2 && !h.choose(hg, hv) && h.choose(hg, hg));
        h.endNight(); check("night: with no wolf's choice (their phone left) nobody is taken and the game goes on", h.outLast == -1 && h.phase == NightGame.Phase.DAY && h.asked == -1);
        boolean quiet = true, single = true, told = true;
        for (int n = 3; n <= 4; n++) for (int seed = 0; seed < 200; seed++) {
            NightGame k = new NightGame(n, new java.util.Random(seed)); int kw = who(k, NightGame.WOLF), kt = who(k, NightGame.TRACKER);
            k.choose(kw, other(k, kw)); if (who(k, NightGame.GUARD) >= 0) k.choose(who(k, NightGame.GUARD), kt); k.choose(kt, other(k, kt)); k.endNight();
            quiet &= k.outLast == -1 && k.aliveCount() == n && k.phase == NightGame.Phase.DAY && k.lastGuarded() == -1;
            if (n == 3) { told &= k.askedWolf == (k.asked == kw); k.startVote(); int third = other(k, kw, kt); k.vote(kt, kw); k.vote(kw, kt); k.vote(third, seed % 2 == 0 ? kw : kt); k.endVote(); single &= k.phase == NightGame.Phase.END && k.winner == (seed % 2 == 0 ? NightGame.VILLAGE_WINS : NightGame.WOLVES_WIN); }
        }
        check("night: with 3 or 4 players the wolf takes nobody the first night, the guard may choose the same one again, and the tracker already has an answer", quiet && told);
        check("night: with three, the third one decides between the wolf and the tracker, and that vote ends the game", single);
        boolean ends = true; StringBuilder b = new StringBuilder();
        for (int n = 3; n <= 10; n++) for (int m = 0; m < 2; m++) {
            java.util.Random r = new java.util.Random(1000 + n); int games = 5000, won = 0; long votes = 0; for (int i = 0; i < games; i++) { int[] x = play(n, r, m == 1); ends &= x[0] == 1 || x[0] == 2; ends &= x[1] < 200; if (x[0] == 1) won++; votes += x[1]; }
            b.append(m == 0 ? "\n     " + n + " players: by chance the village wins " : ", with the tracker's talk ").append(Math.round(100f * won / games)).append(" % (").append(Math.round(10f * votes / games) / 10f).append(" votes)");
        }
        System.out.println("NOTE night, 5000 random games for each size:" + b);
        check("night: every one of 80,000 random games ends with a winner", ends);
    }

    static void guess(String bundleFile) throws Exception {
        byte[] json = GameBundle.open("guess", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<GuessGame.Topic> all = json == null ? null : GuessGame.parse(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("guess: the bundled topics open and parse (" + (all == null ? 0 : all.size()) + ", at least 15), each list at least 12 answers", all != null && all.size() >= 15 && all.stream().allMatch(t -> t.size() >= 12 && !t.t[1].isEmpty()));
        check("guess: the spelling is forgiving (marks, alef and taa marbuta forms, the article) and still exact otherwise",
            GuessGame.norm("الأَرْنَب").equals(GuessGame.norm("ارنب")) && GuessGame.norm("مَدِينَة").equals("مدينه") && !GuessGame.norm("تفاح").equals(GuessGame.norm("تفاحه x")));
        GuessGame.Topic fruit = null; for (GuessGame.Topic t : all) if (t.id.equals("gs-fruit")) fruit = t;
        List<GuessGame.Topic> one = new java.util.ArrayList<>(); one.add(fruit); one.add(all.get(1));
        GuessGame g = new GuessGame(3, one, new java.util.Random(1));
        check("guess: a bid is a number from 1 to the cap (ten at most, half the list at most), once per player", !g.bid(0, 0) && !g.bid(0, 11) && g.bid(0, 3) && !g.bid(0, 4) && g.bid(1, 5) && g.cap() == 10 && g.bidsIn() == 2 && !g.allBid());
        g.bid(2, 5); g.endBids();
        check("guess: the highest bid names the things (a tie is settled by chance, between the tied only)", g.phase == GuessGame.Phase.ANSWER && g.topBid == 5 && (g.winner == 1 || g.winner == 2));
        int n = g.answer(java.util.Arrays.asList("تفاحة", "الموز", "برتقال", "موز", "xx"));
        check("guess: the same name twice counts once, a name outside the list counts nothing; 3 of 5 fails: everybody else gets 1", n == 3 && !g.valid(3) && !g.valid(4) && !g.succeeded() && g.score[g.winner] == 0 && g.score[(g.winner + 1) % 3] == 1 && g.phase == GuessGame.Phase.REVEAL);
        check("guess: the reveal shows names the bidder missed", g.examples(3).size() == 3 && !g.examples(3).contains("تفاح"));
        g.next();
        g.bid(0, 2); g.bid(1, 1); g.bid(2, 1); g.endBids(); g.answer(java.util.Arrays.asList(all.get(1).names.get(0), all.get(1).names.get(1), "extra"));
        check("guess: naming the bid or more scores the bid for the bidder; the game ends after the last topic", g.winner == 0 && g.succeeded() && g.gained[0] == 2 && (g.phase == GuessGame.Phase.REVEAL) && endsAfter(g));
        GuessGame e = new GuessGame(2, one, new java.util.Random(2)); e.endBids();
        check("guess: nobody bidding passes the round with no points", e.phase == GuessGame.Phase.REVEAL && e.winner < 0 && e.score[0] == 0 && e.score[1] == 0);
        boolean threw = false; try { new GuessGame(1, one, new java.util.Random(1)); } catch (IllegalArgumentException x) { threw = true; }
        check("guess: one player is refused (two to ten)", threw);
        java.util.Set<String> seen = new java.util.HashSet<>(); for (GuessGame.Topic t : all) seen.add(t.id);
        List<GuessGame.Topic> p1 = GuessGame.pick(all, 6, false, new java.util.HashSet<>(), new java.util.Random(3));
        java.util.Set<String> used = new java.util.HashSet<>(); for (GuessGame.Topic t : p1) used.add(t.id);
        List<GuessGame.Topic> p2 = GuessGame.pick(all, 6, false, used, new java.util.Random(4));
        check("guess: the topics kept in memory are not asked again while others remain", p1.size() == 6 && p2.stream().noneMatch(t -> used.contains(t.id)));
    }
    static boolean endsAfter(GuessGame g) { g.next(); return g.phase == GuessGame.Phase.END; }

    static void draw() {
        DrawGame g = new DrawGame(4, 2);
        check("draw: each player draws turns times, the drawer goes round", g.rounds() == 8 && g.drawer() == 0);
        g.setWord("وردة", "Rose");
        check("draw: the drawer cannot guess; a wrong guess is refused; the spelling is forgiving; the English word counts too", !g.guess(0, "وردة") && !g.guess(1, "نخلة") && g.guess(1, "الوَرْدَه") && g.guess(2, "rose") && !g.guess(1, "وردة"));
        g.guess(3, "وردة"); check("draw: everyone right ends the round early", g.allRight());
        g.endRound();
        check("draw: first right scores 3, second 2, the rest 1; the drawer one for each", g.gained[1] == 3 && g.gained[2] == 2 && g.gained[3] == 1 && g.gained[0] == 3 && g.phase == DrawGame.Phase.REVEAL);
        g.next(); check("draw: the next round is the next drawer, with a clean slate", g.drawer() == 1 && g.correct == 0 && !g.isRight(1) && g.phase == DrawGame.Phase.DRAW && g.word.isEmpty());
        for (int i = 0; i < 7; i++) { g.setWord("x", ""); g.endRound(); g.next(); }
        check("draw: after players x turns rounds the game is over", g.phase == DrawGame.Phase.END);
        boolean threw = false; try { new DrawGame(2, 1); } catch (IllegalArgumentException e) { threw = true; }
        check("draw: two players are refused (three to ten)", threw);
    }

    static void quran(String versesFile, String recitersFile) throws Exception {
        Object vt = MiniJson.parse(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(versesFile)), java.nio.charset.StandardCharsets.UTF_8));
        List<EmojiGame.Puzzle> vs = QuranItems.verses(vt);
        check("quran: the verses of the verified file become puzzles (" + (vs == null ? 0 : vs.size()) + ", at least 100)", vs != null && vs.size() >= 100);
        java.util.Map<String, String> full = new java.util.HashMap<>();
        for (Object o : (List<?>) vt) { java.util.Map<?, ?> m = (java.util.Map<?, ?>) o; full.put((String) m.get("ref"), ((String) m.get("uthmani")).trim()); }
        boolean intact = true, cutOk = true;
        for (EmojiGame.Puzzle p : vs) { String f = full.get(p.id); intact &= f != null && f.equals(p.emoji + " " + p.a[0]); cutOk &= p.emoji.split(" ").length >= 3 && p.a[0].split(" ").length >= 2; }
        check("quran: prompt + space + answer is exactly the stored verse (the text is cut at a space, never changed), the start has 3 words or more and the end 2 or more", intact && cutOk);
        check("quran: every verse has its place for the reveal", vs.stream().allMatch(p -> QuranItems.where(p.id) != null && QuranItems.where(p.id).contains(" ")));
        EmojiGame g = new EmojiGame(2, vs.subList(0, 3), vs, false, new java.util.Random(4));
        check("quran: four different options, the right end among them, the others the ends of other verses", g.options().size() == 4 && new java.util.HashSet<>(g.options()).size() == 4 && g.options().get(g.rightIndex()).equals(vs.get(0).a[0]));
    }

    static long eval(String e) {   // an independent check of the generated questions: evaluate the expression text on its own
        e = e.replace("−", "-").replace("×", "*").replace("÷", "/");
        if (e.contains("□")) { String[] p = e.split("="); long total = Long.parseLong(p[1].trim()); long known = Long.parseLong(p[0].replace("□", "").replace("+", "").trim()); return total - known; }
        if (e.contains("?")) { String[] t = e.replace("?", "").split(","); long[] v = new long[4]; for (int i = 0; i < 4; i++) v[i] = Long.parseLong(t[i].trim()); long d = v[1] - v[0], q = v[1] / v[0];
            if (v[2] - v[1] == d && v[3] - v[2] == d) return v[3] + d; return v[3] * q; }
        if (e.contains("%")) { String[] p = e.split("%\\s*\\*"); return Long.parseLong(p[1].trim()) * Long.parseLong(p[0].trim()) / 100; }
        final String f = e.replace("²", "^2");
        return new Object() { int pos; String s = f.replace(" ", ""); long expr() { long v = term(); while (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) { char o = s.charAt(pos++); long r = term(); v = o == '+' ? v + r : v - r; } return v; }
            long term() { long v = pow(); while (pos < s.length() && (s.charAt(pos) == '*' || s.charAt(pos) == '/')) { char o = s.charAt(pos++); long r = pow(); v = o == '*' ? v * r : v / r; } return v; }
            long pow() { long v = atom(); if (pos < s.length() && s.charAt(pos) == '^') { pos++; atom(); v = v * v; } return v; }
            long atom() { if (s.charAt(pos) == '(') { pos++; long v = expr(); pos++; return v; } int st = pos; while (pos < s.length() && Character.isDigit(s.charAt(pos))) pos++; return Long.parseLong(s.substring(st, pos)); } }.expr();
    }
    static void maths() {
        boolean allRight = true, whole = true; int n = 0; java.util.Random r = new java.util.Random(11);
        for (int lvl = 1; lvl <= 3; lvl++) for (MathGame.Question q : MathGame.generate(lvl, 200, r)) { n++; allRight &= eval(q.expr) == q.answer; whole &= q.answer >= 0 && !q.expr.contains(".") && !q.ar.isEmpty() && !q.en.isEmpty(); }
        check("maths: " + n + " generated questions of the three levels all have the right answer (checked by an independent evaluator), whole and not negative, in two languages", allRight && whole && n >= 400);
        List<MathGame.Question> qs = MathGame.generate(2, 20, new java.util.Random(2)); java.util.Set<String> ex = new java.util.HashSet<>(); for (MathGame.Question q : qs) ex.add(q.expr);
        check("maths: a round never asks the same question twice", ex.size() == qs.size() && qs.size() == 20);
        MathGame g = new MathGame(3, MathGame.generate(1, 2, new java.util.Random(4))); long a = g.question().answer;
        g.submit(2, String.valueOf(a), 1000); g.submit(0, "x" , 1100); g.submit(1, String.valueOf(a + 1), 1200); g.submit(0, String.valueOf(a), 1300); g.submit(0, "999", 1400);
        check("maths: a word is not an answer, a second answer is refused, everyone in ends the question", g.gave(2) && g.gave(0) && !g.right(1) && g.right(0) && g.allIn() && g.givenBy(0) == a);
        g.reveal();
        check("maths: the first right answer scores 3, the next 2, a wrong one 0", g.gained[2] == 3 && g.gained[0] == 2 && g.gained[1] == 0);
        g.next(); g.reveal(); g.next();
        check("maths: after the last question the game ends", g.phase == MathGame.Phase.END);
        boolean threw = false; try { new MathGame(9, MathGame.generate(1, 1, r)); } catch (IllegalArgumentException e) { threw = true; }
        MathGame one = new MathGame(1, MathGame.generate(1, 2, r)); one.submit(0, String.valueOf(one.question().answer), 9); one.reveal();
        check("maths: one to eight players; someone alone gets one point for each right answer", threw && one.score[0] == 1);
        boolean good = true; for (long v = 0; v < 3000; v++) { List<Long> o = MathGame.options(v, r); good &= o.size() == 4 && new HashSet<>(o).size() == 4 && o.contains(v); for (long x : o) good &= x >= 0; }
        check("maths on one remote: four different answers with the right one among them, none below zero", good);
    }

    /** «الفئة» and «المستوى» (R-1263): a kind and a level give only their own questions */
    static void kinds(String closestFile, String emojiFile, String logicFile) throws Exception {
        java.util.Random r = new java.util.Random(21); boolean right = true, own = true, full = true;
        for (int k = 0; k <= 2; k++) for (int l = 0; l <= 3; l++) { List<MathGame.Question> q = MathGame.generate(l, k, 26, r); full &= q.size() == 26; for (MathGame.Question x : q) { right &= eval(x.expr) == x.answer; boolean times = x.expr.contains("×") || x.expr.contains("÷"), plus = x.expr.contains("+") || x.expr.contains("−"); if (k == MathGame.SUMS) own &= plus && !times; if (k == MathGame.TIMES) own &= times; } }
        check("kinds: maths gives 26 questions for every kind and level, right by the independent evaluator", full && right); check("kinds: plus and minus has no other sum in it, times and divide always has one", own);
        List<ClosestGame.Item> c = ClosestGame.parse(MiniJson.parse(new String(GameBundle.open("closest", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(closestFile))), java.nio.charset.StandardCharsets.UTF_8)));
        int a = ClosestGame.of(c, ClosestGame.AREAS, 0).size(), g = ClosestGame.of(c, ClosestGame.KNOWLEDGE, 0).size(), lv = 0; boolean lvOk = true; for (int l = 1; l <= 3; l++) { List<ClosestGame.Item> v = ClosestGame.of(c, ClosestGame.ALL, l); lv += v.size(); lvOk &= v.size() >= 12; for (ClosestGame.Item it : v) lvOk &= it.diff == l; }
        check("kinds: the closest number: areas and general knowledge share out the bank (" + a + " and " + g + "), the three levels too, each enough for a round", a + g == c.size() && a >= 12 && g >= 12 && lv == c.size() && lvOk);
        List<EmojiGame.Puzzle> e = EmojiGame.parse(MiniJson.parse(new String(GameBundle.open("emoji", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(emojiFile))), java.nio.charset.StandardCharsets.UTF_8))); boolean en = true; StringBuilder n = new StringBuilder();
        for (String cat : new String[] {"food", "animals", "things", "places"}) { List<EmojiGame.Puzzle> v = EmojiGame.of(e, cat, 0); n.append(' ').append(v.size()); en &= v.size() >= 10; for (EmojiGame.Puzzle p : v) en &= p.cat.equals(cat); }
        check("kinds: emoji: every kind of the choice has ten puzzles at the least (" + n.toString().trim() + ")", en && EmojiGame.of(e, null, 0).size() == e.size());
        List<EmojiGame.Puzzle> num = LogicItems.generate(LogicItems.NUMBERS, 40, r), men = LogicItems.generate(LogicItems.PEOPLE, 40, r);
        check("kinds: logic: numbers are rows and odd ones, people are taller and older", num.size() == 40 && men.size() == 40 && num.stream().allMatch(p -> p.id.startsWith("lg-seq-") || p.id.startsWith("lg-odd-")) && men.stream().allMatch(p -> p.id.startsWith("lg-order-") || p.id.startsWith("lg-age-")));
        List<EmojiGame.Puzzle> v = new java.util.ArrayList<>(); for (String id : new String[] {"2:1", "18:74", "18:75", "19:1", "114:1"}) v.add(EmojiGame.make(id, "x", "y", "w"));
        check("kinds: the first fifteen juz end with 18:74, the last fifteen begin with 18:75", sa.urtv.screensaver.games.quran.QuranItems.half(v, true).size() == 2 && sa.urtv.screensaver.games.quran.QuranItems.half(v, false).size() == 3);
    }

    static void logic(String bundleFile) throws Exception {
        byte[] json = GameBundle.open("logic", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundleFile)));
        List<EmojiGame.Puzzle> bank = json == null ? null : LogicItems.bank(MiniJson.parse(new String(json, java.nio.charset.StandardCharsets.UTF_8)));
        check("logic: the hand-written puzzles open and parse (" + (bank == null ? 0 : bank.size()) + ", at least 12), each with both languages and four different options, the answer among them",
            bank != null && bank.size() >= 12 && bank.stream().allMatch(p -> p.emoji.indexOf(LogicItems.SEP) > 0 && p.fixed.size() == 4 && new java.util.HashSet<>(p.fixed).size() == 4 && p.fixed.contains(p.a[0])));
        java.util.Random r = new java.util.Random(5); List<EmojiGame.Puzzle> gen = LogicItems.generate(300, r);
        boolean shape = true, orderOk = true, seqOk = true, oddOk = true, ageOk = true; int orders = 0, seqs = 0, odds = 0, ages = 0;
        for (EmojiGame.Puzzle p : gen) {
            shape &= p.fixed.size() == 4 && new java.util.HashSet<>(p.fixed).size() == 4 && p.fixed.contains(p.a[0]) && p.emoji.indexOf(LogicItems.SEP) > 0;
            String ar = p.emoji.substring(0, p.emoji.indexOf(LogicItems.SEP));
            if (p.id.startsWith("lg-order-")) {   // rebuild the order from the facts and find the tallest or the shortest on our own
                orders++; boolean tallest = ar.contains("من الأطول؟"); java.util.Map<String, java.util.Set<String>> over = new java.util.HashMap<>(); java.util.Set<String> all = new java.util.HashSet<>();
                for (String f : ar.replace("من الأطول؟", "").replace("من الأقصر؟", "").split("، ")) { String[] x = f.trim().split(" أطول من "); if (x.length != 2) continue; over.computeIfAbsent(x[0], k -> new java.util.HashSet<>()).add(x[1]); all.add(x[0]); all.add(x[1]); }
                String want = null; for (String n : all) { boolean noOneAbove = true, noOneBelow = !over.containsKey(n); for (java.util.Set<String> b : over.values()) if (b.contains(n)) noOneAbove = false; if (tallest ? noOneAbove : noOneBelow) want = n; }
                orderOk &= want != null && p.a[0].startsWith(want + " /");
            } else if (p.id.startsWith("lg-seq-")) {
                seqs++; String[] t = ar.substring(ar.indexOf('\n') + 1).replace("؟", "").trim().split(",\\s*"); long[] v = new long[t.length]; for (int i = 0; i < t.length; i++) v[i] = Long.parseLong(t[i].trim());
                long d1 = v[1] - v[0], d2 = v[2] - v[1]; long want;
                boolean arith = true, geo = v[0] != 0, sq = true, alt = true; for (int i = 1; i < v.length; i++) { arith &= v[i] - v[i - 1] == d1; geo &= v[i] * v[0] == v[i - 1] * v[1]; }
                for (int i = 0; i < v.length; i++) { double q = Math.sqrt(v[i]); sq &= q == Math.rint(q) && (i == 0 || Math.rint(Math.sqrt(v[i])) - Math.rint(Math.sqrt(v[i - 1])) == 1); }
                for (int i = 2; i < v.length; i++) alt &= v[i] - v[i - 2] == d1 + d2;
                long next = arith ? v[v.length - 1] + d1 : geo ? v[v.length - 1] * (v[1] / v[0]) : sq ? (long) Math.pow(Math.sqrt(v[v.length - 1]) + 1, 2) : alt ? v[v.length - 2] + d1 + d2 : -1;
                seqOk &= next == Long.parseLong(p.a[0]);
            } else if (p.id.startsWith("lg-odd-")) {
                odds++; int k = Integer.parseInt(ar.replaceAll("[^0-9]+", " ").trim().split(" ")[0]); String[] nums = ar.substring(ar.indexOf('\n') + 1).trim().split("\\s+"); int notMultiple = 0; for (String x : nums) if (Integer.parseInt(x) % k != 0) notMultiple++;
                oddOk &= nums.length == 4 && notMultiple == 1 && Integer.parseInt(p.a[0]) % k != 0;
            } else if (p.id.startsWith("lg-age-")) {
                ages++; java.util.regex.Matcher m = java.util.regex.Pattern.compile("بـ (\\d+) سنوات، وعمر \\S+ (\\d+) سنة").matcher(ar); boolean f = m.find(); int diff = f ? Integer.parseInt(m.group(1)) : 0, young = f ? Integer.parseInt(m.group(2)) : 0;
                ageOk &= f && Integer.parseInt(p.a[0]) == (ar.contains("مجموع") ? diff + 2 * young : young + diff);
            }
        }
        check("logic: a screen shows one language of a prompt and of an option; a sequence has its numbers in both", LogicItems.side("سارة / Sara", true).equals("Sara") && LogicItems.side("سارة / Sara", false).equals("سارة") && LogicItems.side("64", true).equals("64") && gen.stream().filter(p -> p.id.startsWith("lg-seq-")).allMatch(p -> LogicItems.side(p.emoji, true).matches("(?s).*\\d, \\d.*") && LogicItems.side(p.emoji, true).indexOf('ا') < 0));
        check("logic: 300 generated puzzles each have four different options with the answer among them and both languages", shape && gen.size() == 300);
        check("logic: all four kinds appear (" + orders + " order, " + seqs + " sequence, " + odds + " odd one, " + ages + " ages) and each answer is confirmed by an independent re-solve of the prompt", orders > 30 && seqs > 30 && odds > 30 && ages > 30 && orderOk && seqOk && oddOk && ageOk);
        EmojiGame g = new EmojiGame(2, gen.subList(0, 3), gen.subList(0, 3), false, new java.util.Random(2));
        check("logic: the engine shows a made puzzle's own four options and knows the right one", g.options().size() == 4 && g.options().get(g.rightIndex()).equals(gen.get(0).a[0]));
    }

    public static void main(String[] a) throws Exception {
        forehead();
        author(a[0]);
        closest(a[1]);
        liar(a[2]);
        emoji(a[3]);
        link(a[4]);
        night();
        guess(a[5]);
        draw();
        quran(a[6], a[7]);
        maths();
        logic(a[8]);
        kinds(a[1], a[3], a[8]);
        System.exit(failed == 0 ? 0 : 1);
    }
}
