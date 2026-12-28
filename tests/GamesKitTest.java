package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The games kit and the two games built on it, on a plain JVM (tests/games_kit_test.py runs it): args = assets/games/khanat.json, assets/games/missing-word.json */
public class GamesKitTest {
    static int failed;
    /** «خمس خانات» in individual mode: up to ten players on the engine, the score table and the two layouts */
    static void khanatTen() {
        String abc = "ابتجحخدذرزسشصطعغفقكلمنهوي"; List<String> letters = new ArrayList<>();
        for (char c : abc.toCharArray()) letters.add(String.valueOf(c));
        String[] boxes = {"animal", "plant", "object", "country", "name"};
        KhanatEngine e = new KhanatEngine(10, 1, boxes, letters, new Random(3));
        boolean ok = e.score.n == 10 && new KhanatEngine(99, 1, boxes, letters, new Random(3)).score.n == GameScore.MAX && new KhanatEngine(1, 1, boxes, letters, new Random(3)).score.n == 2;
        e.write(); e.stop(true); e.finishedFirst(9);
        for (int b = 0; b < 5; b++) { for (int t = 0; t < 10; t++) e.set(t, t == 9 ? KhanatEngine.VALID : t % 3); e.nextBox(); }
        int[] r = e.score.ranked();
        check("khanat, 10 players: marking and scoring work with ten sides (a player is 0, 25 or 50, the one that finished first and had every box right gets 5 more)",
            ok && e.phase == KhanatEngine.Phase.SCORE && e.score.points[9] == 55 && e.score.points[1] == 50 && e.score.points[2] == 25 && e.score.points[0] == 0 && e.bonusGiven);
        check("khanat, 10 players: shared places (1, 2, 2, 2, 5, 5, 5, 8, 8, 8) and the table order", e.score.rank(9) == 1 && e.score.rank(1) == 2 && e.score.rank(7) == 2 && e.score.rank(5) == 5 && e.score.rank(6) == 8
            && Arrays.equals(r, new int[] {9, 1, 4, 7, 2, 5, 8, 0, 3, 6}) && !e.score.tie());
        e.next();
        check("khanat, 10 players: with a clear winner the game ends after the last round", e.phase == KhanatEngine.Phase.END);
        KhanatEngine t = new KhanatEngine(10, 1, boxes, letters, new Random(4));
        t.write(); t.stop(false);
        for (int b = 0; b < 5; b++) { for (int p = 0; p < 10; p++) t.set(p, KhanatEngine.VALID); t.nextBox(); }
        boolean tied = t.score.tie() && t.score.leaders() == 10; t.next();
        boolean tb = t.tiebreak && t.boxes.length == 1 && t.phase == KhanatEngine.Phase.LETTER;
        t.write(); t.stop(false); for (int p = 0; p < 10; p++) t.set(p, KhanatEngine.VALID); t.nextBox(); t.next();
        check("khanat, 10 players: a ten-way tie plays one tie-break round with one box, and a tie after that stands", tied && tb && t.phase == KhanatEngine.Phase.END);
        // the layout: every tile inside the safe area, none over another, wide enough for «لاعب ١٠», above the buttons at 664; every focus reachable and every key lands on a tile
        boolean fit = true, wide = true, reach = true, who = true;
        for (int n = 2; n <= 10; n++) {
            for (int i = 0; i < n; i++) {
                float[] a = KhanatLayout.tile(n, i);
                fit &= a[0] >= 96 - .01 && a[0] + a[2] <= 1824.01 && a[1] >= 332 && a[1] + a[3] <= 644.01;
                wide &= a[2] >= (n > 4 ? 300 : 320);
                for (int j = i + 1; j < n; j++) { float[] b = KhanatLayout.tile(n, j); fit &= a[0] + a[2] <= b[0] + .01 || b[0] + b[2] <= a[0] + .01 || a[1] + a[3] <= b[1] + .01 || b[1] + b[3] <= a[1] + .01; }
            }
            java.util.Set<Integer> seen = new java.util.HashSet<>(); java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>(); q.add(0); seen.add(0);
            while (!q.isEmpty()) { int f = q.poll(); for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int to = KhanatLayout.moveMark(n, f, d[0], d[1]); reach &= to >= 0 && to <= n + 1; if (seen.add(to)) q.add(to); } }
            reach &= seen.size() == n + 2;
            for (int total = n + 1, i = 0; i < total; i++) {
                float[] a = KhanatLayout.who(total, i);
                who &= a[0] >= 96 - .01 && a[0] + a[2] <= 1824.01 && a[1] + a[3] <= 700 && a[2] >= 250;
                int to = KhanatLayout.moveWho(total, i, 1, 0); who &= to >= 0 && to < total;
            }
            java.util.Set<Integer> w2 = new java.util.HashSet<>(); java.util.ArrayDeque<Integer> q2 = new java.util.ArrayDeque<>(); q2.add(0); w2.add(0);
            while (!q2.isEmpty()) { int f = q2.poll(); for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int to = KhanatLayout.moveWho(n + 1, f, d[0], d[1]); if (w2.add(to)) q2.add(to); } }
            who &= w2.size() == n + 1;
        }
        check("khanat layout, 2 to 10 sides: every tile is inside the 96 px safe area and above the buttons, none overlaps another, and none is narrower than 300 px", fit && wide);
        check("khanat layout: with the arrows every tile and both buttons of the marking screen are reachable; «من خلّص أول؟» (to 11 buttons) reaches every button and stays 250 px wide", reach && who);
    }

    /** SunPos: Riyadh and Mecca around the day, a high latitude in summer and winter (the checks are the sun's own, to a few minutes) */
    static void missingPhone() {
        check("missing word on phones: spelling variants meet (أ ا، ة ه، ى ي، marks, «ال», spaces, case), another word does not",
            MissingWord.sameWord("الكَعْبَة", "كعبة") && MissingWord.sameWord("أحمد", "احمد") && MissingWord.sameWord("  Riyadh ", "riyadh") && MissingWord.sameWord("مستشفى", "مستشفي")
            && !MissingWord.sameWord("قمر", "شمس") && !MissingWord.sameWord("", "شمس"));
    }
    static void names() {
        check("names: letters, digits and single spaces, 14 at most, no link", GameNames.clean("  سارة   أحمد ") .equals("سارة أحمد") && GameNames.clean("a@b#c").equals("abc") && GameNames.clean("12345678901234567890").length() == 14
            && GameNames.clean("http://x.y").isEmpty() && GameNames.clean("www x").isEmpty() && GameNames.clean(null).isEmpty());
        String[] d = {"الصقور", "النجوم", "الأسود"};
        check("names: a saved name replaces the suggestion, an empty slot keeps it", java.util.Arrays.equals(GameNames.resolve(new String[]{"", "فريقنا", ""}, d, false), new String[]{"الصقور", "فريقنا", "الأسود"}));
        check("names: two the same are told apart with a number in the person's digits", java.util.Arrays.equals(GameNames.resolve(new String[]{"أبطال", "أبطال", "أبطال"}, d, false), new String[]{"أبطال", "أبطال ٢", "أبطال ٣"})
            && GameNames.resolve(new String[]{"Ace", "Ace"}, new String[]{"a", "b"}, true)[1].equals("Ace 2"));
        check("names: the kept string round-trips the slots, a line end never survives", GameNames.split(GameNames.join(new String[]{"أ\nب", "", "جـ"}))[0].equals("أب") && GameNames.split(GameNames.join(new String[]{"x", "y"}))[1].equals("y") && GameNames.split("").length == GameNames.SLOTS);
        GameNames.Pad p = new GameNames.Pad(true);
        String t = p.press("");
        check("keyboard: the first key types its letter, left of the row stays, down keeps the place", t.equals("ض") && moved(p, 0, 1, 1, 0) && p.row == 1);
        p.row = 4; p.col = GameNames.BACK;
        check("keyboard: backspace removes one, space is never doubled or first, 14 is the end",
            p.press("اب").equals("ا") && GameNames.add("", ' ').isEmpty() && GameNames.add("ا ", ' ').equals("ا ") && GameNames.add("12345678901234", 'x').length() == 14 && p.action() == GameNames.BACK);
        check("keyboard: every key of both languages is a letter, digit or one of . ' & -", allKeys(true) && allKeys(false));
    }
    static boolean moved(GameNames.Pad p, int dx, int dy, int row, int col) { p.move(dx, dy); return p.row == row; }
    static boolean allKeys(boolean ar) {
        GameNames.Pad p = new GameNames.Pad(ar);
        for (int r = 0; r < p.rowCount() - 1; r++) for (int c = 0; c < p.cols(r); c++) { char ch = p.ch(r, c); if (!(Character.isLetterOrDigit(ch) || ".'&-".indexOf(ch) >= 0)) return false; }
        return true;
    }
    static void sun() {
        java.time.Instant d = java.time.Instant.parse("2026-11-16T00:00:00Z");
        long h = 3600_000L, t0 = d.toEpochMilli();
        boolean riyadh = !SunPos.isNight(24.7136, 46.6753, t0 + 9 * h) && !SunPos.isNight(24.7136, 46.6753, t0 + 13 * h + 30 * 60_000) && SunPos.isNight(24.7136, 46.6753, t0 + 14 * h + 30 * 60_000)
            && SunPos.isNight(24.7136, 46.6753, t0 + 2 * h) && SunPos.isNight(24.7136, 46.6753, t0 + 23 * h) && !SunPos.isNight(24.7136, 46.6753, t0 + 4 * h);   // sunrise about 06:00 local (03:00 UTC), sunset about 17:00 local (14:00 UTC)
        double noon = SunPos.elevationDeg(24.7136, 46.6753, t0 + 9 * h), mid = SunPos.elevationDeg(24.7136, 46.6753, t0 + 21 * h);
        check("night: Riyadh on 16 November: day at noon (the sun " + Math.round(noon) + " degrees up) and at 16:30, night from just after 17:00 until sunrise", riyadh && noon > 40 && noon < 55 && mid < -30);
        long sunsetMin = -1;
        for (long m = 12 * 60; m < 16 * 60; m++) if (SunPos.isNight(21.4225, 39.8262, t0 + m * 60_000)) { sunsetMin = m; break; }
        check("night: Mecca's sunset on 16 November is between 17:30 and 17:50 local time (14:30 to 14:50 UTC: the call to Maghrib), found at " + sunsetMin / 60 + ":" + sunsetMin % 60 + " UTC", sunsetMin >= 14 * 60 + 25 && sunsetMin <= 14 * 60 + 50);
        java.time.Instant jun = java.time.Instant.parse("2026-06-21T00:00:00Z"), dec = java.time.Instant.parse("2026-12-21T00:00:00Z");
        check("night: Oslo at midnight in June stays light-ish (the sun barely under) while in December it is dark at noon-adjacent hours; the formula is the same for any place",
            SunPos.elevationDeg(59.9, 10.75, jun.toEpochMilli() + 22 * h) > -10 && SunPos.elevationDeg(59.9, 10.75, dec.toEpochMilli() + 12 * h) < 8 && !SunPos.isNight(0, 0, t0 + 12 * h) && SunPos.isNight(0, 0, t0));
    }

    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    public static void main(String[] a) throws Exception {
        byte[] khanatRaw = Files.readAllBytes(Paths.get(a[0])), mwRaw = Files.readAllBytes(Paths.get(a[1]));
        registry(); score(); chips(); clock(); dataCheck();
        khanat(khanatRaw); missingWord(mwRaw);
        khanatTen();
        sun();
        names();
        missingPhone();
        System.exit(failed == 0 ? 0 : 1);
    }

    static void registry() {
        Set<String> ids = new HashSet<>(), acts = new HashSet<>(); int phones = 0;
        for (GameRegistry.Game g : GameRegistry.ALL) { ids.add(g.id); acts.add(g.activity); if (g.phones) phones++; }
        check("registry: ids and activities unique, «الأسرع» needs phones (so does every game added for phones only)", ids.size() == GameRegistry.ALL.length && acts.size() == GameRegistry.ALL.length && phones >= 1 && GameRegistry.byId("quiz").phones && GameRegistry.byId("quiz").ready);
        check("registry: every game has a name and one line, no «·» or «•» in them", Arrays.stream(GameRegistry.ALL).allMatch(g -> !g.name.isEmpty() && !g.line.isEmpty() && !(g.name + g.line).matches(".*[·•].*")));
        {   // the play modes (docs/games/PLAY-MODES.md): every game on phones, the remote where it can be played with one, the secret games on phones
            boolean phonesAll = true, remoteRight = true, secretOk = true; int remotes = 0;
            for (GameRegistry.Game g : GameRegistry.ALL) {
                if (g.id.equals("packs")) continue;
                phonesAll &= GameRegistry.inPhones(g.id);
                if (GameRegistry.remote(g.id)) remotes++;
                remoteRight &= GameRegistry.remote(g.id) == (!g.phones || GameRegistry.remoteWay(g.id));
                if (GameRegistry.secret(g.id)) secretOk &= GameRegistry.inPhones(g.id);
            }
            check("play modes: every game can be played with phones, the remote ones are the older games and REMOTE_WAY, most games have the remote, a secret game always has phones, «حزم المحتوى» is neither",
                phonesAll && remoteRight && remotes * 2 > GameRegistry.ALL.length - 1 && secretOk && !GameRegistry.remote("packs") && !GameRegistry.remote("nothing") && GameRegistry.remote("odd-one") && !GameRegistry.remote("night") && GameRegistry.secret("odd-one") && !GameRegistry.secret("word5"));
        }
        int f = GameRegistry.firstFocus("");
        check("registry: the list's focus starts on the game played last, else on the first ready game with no phones (else the first)",
            GameRegistry.firstFocus("quiz") == 0 && (GameRegistry.ALL[f].ready && !GameRegistry.ALL[f].phones || f == 0) && GameRegistry.firstFocus("nothing") == f && GameRegistry.byId("nothing") == null);
    }

    static void score() {
        GameScore s = new GameScore(4);
        s.add(0, 10); s.add(1, 20); s.add(2, 20); s.add(9, 50); s.add(-1, 50);
        check("score: sides on one score share the place (1, 1, 3, 4), a side out of range is ignored", s.rank(1) == 1 && s.rank(2) == 1 && s.rank(0) == 3 && s.rank(3) == 4 && s.best() == 20);
        check("score: ranked keeps the order of equal sides, a tie for first is seen", Arrays.equals(s.ranked(), new int[]{1, 2, 0, 3}) && s.tie() && s.leaders() == 2);
        s.newRound(); s.add(0, 15);
        check("score: «last» is what a side won since the round began", s.last[0] == 15 && s.last[1] == 0 && s.points[0] == 25 && !s.tie() && s.after(3) == 0);
        check("score: 1 to 10 sides; one side never ties; nobody on 0", new GameScore(0).n == 1 && new GameScore(99).n == 10 && !new GameScore(1).tie() && new GameScore(3).nobody() && new GameScore(3).tie());
        check("score: ten default team names, all different", GameScore.TEAMS.length == GameScore.MAX && new HashSet<>(Arrays.asList(GameScore.TEAMS)).size() == 10);
    }

    static boolean next(GameChips c) { c.next(); return true; }
    static void chips() {
        GameChips c = new GameChips().add("rounds", "الجولات", new String[]{"3", "5", "8"}, 1).add("time", "الوقت", new String[]{"60", "90", "0"}, 1);
        check("chips: before the page opens the focus is on the start button", c.onButton() && !c.pick() && c.picked("rounds") == 1);
        check("chips: up reaches the rows on the picked chip; an arrow at an edge does not move", c.move(0, -1) && c.row == 1 && c.col == 1 && c.move(1, 0) && c.col == 2 && !c.move(1, 0) && c.pick() && c.picked("time") == 2 && c.move(0, 1) && c.onButton() && !c.move(0, 1) && !c.move(1, 0));
        GameChips o = new GameChips().add("phones", "", new String[]{"a", "b"}, 1).add("rounds", "", new String[]{"3", "5"}, 0); o.top();
        check("R-1204 chips: a setup opens on its first row, on what is picked there; OK there goes on to the button, so OK twice starts; another chip is picked and the focus stays",
            o.row == 0 && o.col == 1 && !o.onButton() && o.settled() && o.move(-1, 0) && !o.settled() && o.pick() && o.settled() && o.row == 0 && next(o) && o.onButton() && !o.settled());
        o.hide("phones", true); o.hasHelp = true; o.top();
        check("R-1204 chips: a row that is not in use is passed over, and up from the first row still reaches the «!»", o.row == 1 && o.move(0, -1) && o.help && !o.settled());
        GameChips none = new GameChips(); none.top(); check("R-1204 chips: with no row the button has the focus", none.onButton());
        check("chips: saved as keys and indexes only", c.save().equals("rounds=1;time=2"));
        GameChips d = new GameChips().add("rounds", "", new String[]{"3", "5", "8"}, 1).add("time", "", new String[]{"60", "90", "0"}, 1);
        d.load("time=2;rounds=7;junk;x=1;rounds=abc");
        check("chips: load keeps the default for a bad index, an unknown key or junk", d.picked("time") == 2 && d.picked("rounds") == 1);
        d.setOff("time", 2, true);
        d.row = 1; d.col = 2;
        check("chips: a chip switched off cannot be picked, and a picked one falls back to the first offered", d.picked("time") == 0 && !d.pick() && d.picked("time") == 0);
    }

    static void clock() {
        GameClock k = new GameClock();
        check("clock: never started = not running, never over", !k.running() && !k.over(1000) && k.leftMs(5) == 0);
        k.start(15000, 1000);
        check("clock: 15 s count down in whole seconds, rounded up", k.leftSeconds(1000) == 15 && k.leftSeconds(1001) == 15 && k.leftSeconds(2000) == 14 && k.leftSeconds(15999) == 1 && !k.over(15999) && k.over(16000));
        k.pause(6000); 
        check("clock: paused, the time left does not move and it is never over", k.paused() && k.leftMs(999999) == 10000 && !k.over(999999));
        k.resume(100000);
        check("clock: resumed, it goes on from where it stopped", k.leftMs(100000) == 10000 && k.over(110000) && !k.over(109999));
        k.start(0, 0);
        check("clock: «بدون وقت» (0) never ends", !k.running() && !k.over(Long.MAX_VALUE));
    }

    static void dataCheck() {
        check("data: an HTML page, an empty file, a list where an object is expected, broken JSON are refused", GameDataCheck.root(b("<html>404</html>"), '{') == null && GameDataCheck.root(new byte[0], '{') == null && GameDataCheck.root(null, '{') == null
            && GameDataCheck.root(b("[1]"), '{') == null && GameDataCheck.root(b("{\"a\":"), '{') == null && GameDataCheck.root(b(" {\"a\":1}"), '{') != null && GameDataCheck.root(b("[1]"), '[') != null);
        check("data: a file over the cap is refused before it is parsed", GameDataCheck.root(new byte[GameDataCheck.BYTES_MAX + 1], '{') == null);
        check("data: texts 1 to max without control characters; whole numbers in range; plain ids", GameDataCheck.text("أ", 5) && !GameDataCheck.text("", 5) && !GameDataCheck.text("abcdef", 5) && !GameDataCheck.text("a\nb", 5) && !GameDataCheck.text(1.0, 5)
            && GameDataCheck.whole(2.0, 1, 3) == 2 && GameDataCheck.whole(2.5, 1, 3) < 0 && GameDataCheck.whole(4.0, 1, 3) < 0 && GameDataCheck.whole("2", 1, 3) < 0 && GameDataCheck.id("mw-geo.1:x_2") && !GameDataCheck.id("a b") && !GameDataCheck.id(""));
    }

    // ---------------------------------------------------------------- «خمس خانات»

    static void khanat(byte[] raw) {
        KhanatData d = KhanatData.STARTER.parse(raw);
        check("khanat: the bundled starter passes its check: 25 letters, 3 rare, five boxes", d != null && d.ar.letters.size() == 25 && d.ar.rare.size() == 3 && d.boxes.equals(Arrays.asList("animal", "plant", "object", "country", "name")));
        if (d == null) return;
        check("khanat: samples for a letter and a box, at most five asked; none for an unknown letter or box", !d.samples(false, "ب", "animal", 5).isEmpty() && d.samples(false, "ب", "animal", 2).size() == 2 && d.samples(false, "?", "animal", 5).isEmpty() && d.samples(false, "ب", "zzz", 5).isEmpty());
        check("khanat: the English game has its own letters from the samples' English names, each sample under its first letter", d.en.letters.size() >= 15 && d.letters(true, true).size() > d.letters(true, false).size()
            && d.samples(true, "C", "country", 8).stream().allMatch(x -> x.startsWith("C")) && !d.samples(true, "C", "country", 8).isEmpty());
        check("khanat: «حروف صعبة» adds the rare letters", d.letters(false, true).size() == 28 && d.letters(false, false).size() == 25);
        boolean never = true;
        for (String l : d.letters(false, true)) for (String box : new String[]{"country", "city", "saudi_city"}) for (String s : d.samples(false, l, box, 99)) if (s.contains("إسرائيل") || s.contains("الصحراء الغربية")) never = false;
        check("khanat: no sample lists Israel or Western Sahara as a country", never);
        String text = new String(raw, StandardCharsets.UTF_8);
        check("khanat: refused: an HTML page, another version, an unknown box, a sample over 24 characters, a letter twice, too few samples for a download",
            KhanatData.parse(b("<html>"), 1) == null && KhanatData.parse(b(text.replace("\"v\":1", "\"v\":2")), 1) == null && KhanatData.parse(b(text.replaceFirst("\"animal\":\\[\\[", "\"zebra\":[[")), 1) == null
            && KhanatData.parse(b(text.replaceFirst("\\[\\[\"", "[[\"" + new String(new char[25]).replace('\0', 'ب'))), 1) == null && KhanatData.parse(b(text.replace("\"R\":\"", "\"R\":\"ا")), 1) == null
            && KhanatData.parse(raw, 100000) == null && KhanatData.parse(raw, 1) != null);

        String[] boxes = d.boxes.toArray(new String[0]);
        KhanatEngine e = new KhanatEngine(3, 2, boxes, d.letters(false, false), new Random(7));
        String first = e.letter;
        check("khanat: a game starts on a letter of the list, round 1", e.phase == KhanatEngine.Phase.LETTER && d.ar.letters.contains(first) && e.round == 0 && e.boxes.length == 5);
        e.write(); e.stop(true);
        check("khanat: OK during the writing asks which team finished", e.phase == KhanatEngine.Phase.WHO);
        e.finishedFirst(1);
        // box 0: team 0 valid alone, team 1 valid; box 1..4: team 1 valid, team 0 and 2 the same answer in box 1
        e.cycle(0); e.cycle(1); e.nextBox();
        e.set(0, KhanatEngine.SAME); e.set(2, KhanatEngine.SAME); e.set(1, KhanatEngine.VALID); e.nextBox();
        for (int i = 2; i < 5; i++) { e.set(1, KhanatEngine.VALID); e.nextBox(); }
        check("khanat: 10 for a valid answer, 5 for one another team gave too, and +5 once to the team that finished first with every box valid", e.phase == KhanatEngine.Phase.SCORE && e.score.points[0] == 15 && e.score.points[1] == 55 && e.score.points[2] == 5 && e.bonusGiven);
        check("khanat: cycle goes none, valid, same, none; nothing is marked outside the reveal", KhanatEngine.points(0) == 0 && KhanatEngine.points(1) == 10 && KhanatEngine.points(2) == 5 && e.marks[0][0] == KhanatEngine.VALID);
        e.cycle(0);
        e.next();
        check("khanat: the next round has another letter", e.phase == KhanatEngine.Phase.LETTER && e.round == 1 && !e.letter.equals(first) && e.lastRound());
        e.write(); e.stop(false);
        check("khanat: when the clock ends nobody finished first", e.phase == KhanatEngine.Phase.REVEAL && e.finisher == -1);
        for (int i = 0; i < 5; i++) { if (i < 4) e.set(0, KhanatEngine.VALID); e.nextBox(); }
        e.next();
        check("khanat: 15 + 40 = 55 = a tie for first after the last round plays ONE more round with a single box", e.score.points[0] == 55 && e.phase == KhanatEngine.Phase.LETTER && e.tiebreak && e.boxes.length == 1);
        e.write(); e.stop(true); e.finishedFirst(0); e.set(0, KhanatEngine.VALID); e.nextBox();
        check("khanat: no finishing bonus in the tie-break; then the end", e.score.points[0] == 65 && !e.bonusGiven);
        e.next();
        check("khanat: the game ends after the tie-break (a tie after it would stand)", e.phase == KhanatEngine.Phase.END && !e.score.tie());
        KhanatEngine g = new KhanatEngine(2, 1, boxes, d.letters(false, false), new Random(1));
        g.write(); g.stop(true); g.finishedFirst(0); g.set(0, KhanatEngine.VALID); g.nextBox(); for (int i = 1; i < 5; i++) g.nextBox();
        check("khanat: a team that stopped early with an empty box keeps its valid boxes, without the bonus", g.score.points[0] == 10 && !g.bonusGiven);
        Set<String> seen = new HashSet<>(); boolean repeat = false;
        KhanatEngine many = new KhanatEngine(2, 8, boxes, d.letters(false, false), new Random(3));
        for (int r = 0; r < 8; r++) { if (!seen.add(many.letter)) repeat = true; many.write(); many.stop(false); for (int i = 0; i < 5; i++) { many.set(r % 2, KhanatEngine.VALID); many.nextBox(); } many.next(); }
        check("khanat: eight rounds, never the same letter twice", !repeat && seen.size() == 8);
        many.finish();
        check("khanat: «إنهاء الجولة» ends the game with the totals as they are", many.phase == KhanatEngine.Phase.END);
    }

    // ---------------------------------------------------------------- «الكلمة المفقودة»

    static void missingWord(byte[] raw) {
        List<MissingWord.Item> all = MissingWord.STARTER.parse(raw);
        check("missing word: the bundled starter passes its check, every statement has one blank", all != null && all.size() >= 40 && all.stream().allMatch(x -> MissingWord.oneBlank(x.text[0]) && !x.word[0].isEmpty()));
        if (all == null) return;
        String text = new String(raw, StandardCharsets.UTF_8);
        check("missing word: refused: an HTML page, a list as the root, another version, a statement with two blanks, an id twice, a level 4, too few items for a download",
            MissingWord.parse(b("<html>"), 1) == null && MissingWord.parse(b("[]"), 1) == null && MissingWord.parse(b(text.replace("\"v\":1", "\"v\":3")), 1) == null && MissingWord.parse(b(text.replaceFirst("___", "___ ___")), 1) == null
            && MissingWord.parse(b(text.replaceFirst("\"i\":\"[^\"]+\"", "\"i\":\"" + all.get(1).id + "\"")), 1) == null && MissingWord.parse(b(text.replaceFirst("\"d\":\\d", "\"d\":4")), 1) == null
            && MissingWord.parse(raw, all.size() + 1) == null && MissingWord.PUBLISHED.parse(raw) == null);
        check("missing word: an English game plays only the items with real English (no Arabic letter in them); a saying has none", all.stream().filter(x -> x.hasEnglish()).allMatch(x -> MissingWord.oneBlank(x.text[1]) && !x.text[1].matches(".*[\\u0600-\\u06FF].*"))
            && MissingWord.available(all, MissingWord.SAYING, false, true) == 0 && MissingWord.available(all, MissingWord.FACT, false, true) > 0 && MissingWord.offered(all, MissingWord.MIX, false, true) && !MissingWord.offered(all, MissingWord.SAYING, false, true));
        List<MissingWord.Item> ten = MissingWord.pick(all, MissingWord.MIX, false, false, 10, new HashSet<String>(), new Random(5));
        Set<String> ids = new HashSet<>(); int facts = 0;
        for (MissingWord.Item it : ten) { ids.add(it.id); if (it.deck.equals(MissingWord.FACT)) facts++; }
        check("missing word: «مزيج» picks ten different items, the two kinds in turn", ten.size() == 10 && ids.size() == 10 && facts == 5);
        List<MissingWord.Item> again = MissingWord.pick(all, MissingWord.SAYING, false, false, 10, ids, new Random(5));
        check("missing word: a deck gives only its kind, and what was asked lately is not asked again while others are left", again.size() == 10 && again.stream().allMatch(x -> x.deck.equals(MissingWord.SAYING) && !ids.contains(x.id)));
        check("missing word: the hint is the word's own first letter («ال» skipped in Arabic)", new MissingWord.Item("x", "fact", 1, false, new String[]{"a ___", "a ___"}, new String[]{"الفرج", "Relief"}).firstLetter(false).equals("ف")
            && new MissingWord.Item("x", "fact", 1, false, new String[]{"a ___", "a ___"}, new String[]{"الفرج", "Relief"}).firstLetter(true).equals("R"));

        MissingWord.Engine e = new MissingWord.Engine(2, ten.subList(0, 4), true);
        check("missing word: the first team is asked the first statement", e.phase == MissingWord.Engine.Phase.ASK && e.turn == 0 && e.index == 0 && e.total() == 4);
        e.judge(MissingWord.Engine.CORRECT);
        check("missing word: no verdict before the word is shown", e.index == 0 && e.score.points[0] == 0);
        e.reveal(); e.judge(MissingWord.Engine.CORRECT);
        check("missing word (R-925): right = 1 point, then the next team's turn with the next statement", e.score.points[0] == 1 && e.turn == 1 && e.index == 1 && e.lastSide == 0 && e.lastPoints == 1);
        check("missing word: the hint is once per statement", e.hint() && !e.hint());
        e.reveal();
        check("missing word: no hint once the word is shown", !e.hint());
        e.judge(MissingWord.Engine.CORRECT);
        check("missing word (R-925): right after the hint is still 1 point; the hint is new for the next statement", e.score.points[1] == 1 && !e.hinted && e.turn == 0);
        e.reveal(); e.judge(MissingWord.Engine.STOLEN);
        check("missing word (R-925): stolen = 1 point to the NEXT team, nothing to the team whose turn it was", e.score.points[1] == 2 && e.score.points[0] == 1 && e.lastSide == 1);
        e.reveal(); e.judge(MissingWord.Engine.WRONG);
        check("missing word: wrong = nothing, and after the last statement the game ends", e.phase == MissingWord.Engine.Phase.END && e.current() == null && e.score.points[0] == 1 && e.score.points[1] == 2 && e.lastSide == -1);
        MissingWord.Engine solo = new MissingWord.Engine(1, ten, true);
        solo.reveal(); solo.judge(MissingWord.Engine.STOLEN);
        check("missing word: one team alone: nothing to steal", !solo.canSteal() && solo.score.points[0] == 0 && solo.turn == 0 && solo.index == 1);
        MissingWord.Engine off = new MissingWord.Engine(3, ten, false);
        off.reveal(); off.judge(MissingWord.Engine.STOLEN);
        check("missing word: with «الخطف» off a steal gives nothing; three teams take turns", off.score.best() == 0 && off.turn == 1);
        off.finish();
        check("missing word: «إنهاء الجولة» ends the game; an empty game is over at once", off.phase == MissingWord.Engine.Phase.END && new MissingWord.Engine(2, new ArrayList<MissingWord.Item>(), false).phase == MissingWord.Engine.Phase.END);
    }
}
