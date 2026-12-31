package sa.urtv.screensaver;

import java.util.*;

/** For tests/howto_test.py: «طريقة اللعب» (GameHowTo, the registry's HOWTO table, the «!» focus in GameChips) on a plain JVM. Prints PASS/FAIL lines. */
public final class HowToTest {
    static int failed = 0;
    static void check(String what, boolean ok, Object why) { check(what + (ok ? "" : " " + why), ok); }
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }

    public static void main(String[] a) {
        // the registry's table
        Set<String> ids = new HashSet<>(); for (GameRegistry.Game g : GameRegistry.ALL) ids.add(g.id);
        boolean rows = GameRegistry.HOWTO.length == 22, ok = true, phonesOk = true, limits = true, packs = GameRegistry.howto("packs") == null && GameRegistry.howto("nothing") == null;
        Set<String> seen = new HashSet<>();
        for (String[] r : GameRegistry.HOWTO) {
            if (!ids.contains(r[0]) || r[0].equals("packs") || !seen.add(r[0])) ok = false;
            GameHowTo.Content c = GameHowTo.of(r);
            if (c == null) { ok = false; continue; }
            if (c.steps.size() < 3 || c.steps.size() > 5 || c.scoring.isEmpty() || c.end.isEmpty()) ok = false;
            if (c.hasPhones() != (GameRegistry.way(r[0]) == 1)) phonesOk = false;
            for (String t : r) if (t.length() > GameHowTo.TEXT_MAX || t.matches(".*[·•].*")) limits = false;
        }
        check("howto: 22 rows, one for each of the games of the list but «حزم المحتوى», each with a goal, 3 to 5 steps, the points and the end; the packs and an unknown game have none", rows && ok && packs);
        check("howto: «بالجوالات» is there for every game that can also be played with one remote, and not for the ones played with phones only (their steps say it); no text is over 400 characters, none has «·» or «•»", phonesOk && limits);
        int listed = 0; for (GameRegistry.Game g : GameRegistry.ALL) if (GameRegistry.howto(g.id) != null) listed++;
        check("howto: every ready game of the registry has its row (22 of the 23 entries)", listed == 22 && GameRegistry.ALL.length == 23);
        // GameHowTo.of
        check("howto: a row without a goal or without a step is no content", GameHowTo.of(new String[]{"x", "", "p", "s", "e", "one"}) == null && GameHowTo.of(new String[]{"x", "goal", "p", "s", "e"}) == null && GameHowTo.of(null) == null && GameHowTo.of(new String[]{"x", "g", "", "", "", "one"}) != null);
        GameHowTo.Content c = GameHowTo.of(new String[]{"x", "g", "", "s", "e", "a", "b"});
        check("howto: an empty phones text means no phones block", c != null && !c.hasPhones() && c.steps.size() == 2 && c.scoring.equals("s") && c.end.equals("e"));
        // the data file's block
        Object j = MiniJson.parse("{\"goal\":\"Win\",\"steps\":[\"One\",{\"ar\":\"اثنان\",\"en\":\"Two\"},\"\"],\"phones\":{\"ar\":\"جوال\"},\"scoring\":\"1 each\",\"end\":\"After 5\"}");
        GameHowTo.Content en = GameHowTo.fromJson(j, true), ar = GameHowTo.fromJson(j, false);
        check("howto: a howto block of a data file is read in the language asked, the other language when one is missing; an empty step is dropped",
            en != null && en.goal.equals("Win") && en.steps.equals(Arrays.asList("One", "Two")) && en.phones.equals("جوال") && ar != null && ar.steps.get(1).equals("اثنان") && ar.scoring.equals("1 each") && ar.hasPhones());
        StringBuilder many = new StringBuilder("{\"goal\":\"g\",\"steps\":["); for (int i = 0; i < 12; i++) many.append(i > 0 ? "," : "").append("\"s").append(i).append("\""); many.append("]}");
        String longText = "x".repeat(401);
        check("howto: more than 8 steps are cut to 8; a text of 401 characters, a control character, a missing goal, no steps, steps of another kind, or a block that is not an object are no content",
            GameHowTo.fromJson(MiniJson.parse(many.toString()), true).steps.size() == 8 && GameHowTo.fromJson(MiniJson.parse("{\"goal\":\"" + longText + "\",\"steps\":[\"a\"]}"), true) == null
            && GameHowTo.fromJson(MiniJson.parse("{\"goal\":\"g\\u0001h\",\"steps\":[\"a\"]}"), true) == null && GameHowTo.fromJson(MiniJson.parse("{\"steps\":[\"a\"]}"), true) == null && GameHowTo.fromJson(MiniJson.parse("{\"goal\":\"g\",\"steps\":[]}"), true) == null
            && GameHowTo.fromJson(MiniJson.parse("{\"goal\":\"g\",\"steps\":\"a\"}"), true) == null && GameHowTo.fromJson(MiniJson.parse("{\"goal\":\"g\",\"steps\":[1,2]}"), true) == null && GameHowTo.fromJson(MiniJson.parse("[1]"), true) == null && GameHowTo.fromJson(null, true) == null);
        // a game of the engine: its words come from its own definition
        String[] kinds = {"choose", "tf", "buzz", "vote", "closest"};
        int games = 0; boolean each = true;
        for (int k = 0; k < kinds.length; k++) for (String[] sc : EngineHowTo.SCORES) {
            GameDef.Def d = new GameDef.Def(); d.id = "x"; d.line = new GameDef.Text("سطر اللعبة", "The line"); d.score = sc[0]; GameDef.Item it = new GameDef.Item(); it.t = kinds[k]; d.items.add(it); d.teams = k == 0;
            GameHowTo.Content k0 = GameHowTo.of(EngineHowTo.row(d, false, x -> x)), e = GameHowTo.of(EngineHowTo.row(d, true, x -> "en")); games++;
            each &= k0 != null && k0.goal.equals("سطر اللعبة") && e.goal.equals("The line") && e.end.equals("en") && !k0.scoring.isEmpty() && k0.steps.size() == (d.teams ? 3 : 2) && k0.end.equals(sc[0].equals("bank") ? EngineHowTo.END_BANK : EngineHowTo.END);
            if (kinds[k].equals("vote")) each &= k0.scoring.equals(EngineHowTo.VOTE);
            if (kinds[k].equals("choose") && sc[0].equals("closest")) each &= k0.scoring.equals(EngineHowTo.SCORES[0][1]);   // GameEngine.scoreByTime: not a number, scored as «first»
        }
        check("howto: every game of the engine explains itself from its own definition: its line, a step for its kind of question, its points and its end (" + games + ")", each);
        boolean allKinds = EngineHowTo.STEPS.length == GameDef.BLOCKS.length && EngineHowTo.SCORES.length == GameDef.SCORES.length;
        for (String b : GameDef.BLOCKS) { boolean on = false; for (String[] r : EngineHowTo.STEPS) on |= r[0].equals(b); allKinds &= on; }
        for (String b : GameDef.SCORES) { boolean on = false; for (String[] r : EngineHowTo.SCORES) on |= r[0].equals(b); allKinds &= on; }
        // every kind at once, in teams: nothing is lost (Codex, 28 Dec: the panel stops at eight steps)
        GameDef.Def every = new GameDef.Def(); every.id = "x"; every.line = new GameDef.Text("سطر", "Line"); every.score = "first"; every.teams = true; for (String b : GameDef.BLOCKS) { GameDef.Item it = new GameDef.Item(); it.t = b; every.items.add(it); }
        GameHowTo.Content whole = GameHowTo.of(EngineHowTo.row(every, false, x -> x)); boolean told = whole.steps.size() <= GameHowTo.STEPS_MAX; String inAll = String.join(" ", whole.steps); for (String[] r : EngineHowTo.STEPS) told &= inAll.contains(r[1]); told &= inAll.contains(EngineHowTo.JOIN) && inAll.contains(EngineHowTo.TEAMS);
        check("howto: a game of the engine with every kind of question says how each is played, in eight steps at most", told);
        GameDef.Def none = new GameDef.Def(); none.id = "x"; none.line = new GameDef.Text("سطر", ""); check("howto: every kind of question and of scoring of the engine has its words; a game with no question has no panel", allKinds && EngineHowTo.row(none, false, x -> x) == null);
        // the moving part: the lines and the clock (R-1258)
        boolean lines = HowToScript.lines("nothing", HowToScript.PHONES) == null && HowToScript.lines("quiz", "x") == null; for (String[] r : HowToScript.LINES) { lines &= ids.contains(r[0]) && GameRegistry.howto(r[0]) != null && r.length == 5 && HowToScript.lines(r[0], r[1]).length == 3; for (int i = 2; i < 5; i++) lines &= r[i].length() <= 42; }
        check("moving: a game of the list has three lines for a way of playing it, none over 42 letters; an unknown game or way has none", lines);
        int[][] beats = {{100, 200}, {50, 60, 70}, {80, 90}}; HowToScript m = new HowToScript("quiz", HowToScript.PHONES, beats, new int[] {1, 2, 0}, true);
        StringBuilder way = new StringBuilder(); long at = 5000; m.tick(at); long from = at; for (int i = 0; i < 8; i++) { while (!m.tick(at)) at += 10; way.append(m.step).append(m.beat).append(' '); }
        check("moving: beat after beat, step after step, and from the last step to the first again, each beat as long as it says (" + way + ")", way.toString().equals("01 10 11 12 20 21 00 01 ") && at - from == 750 && m.whole() == 650);
        m.go(1); boolean next = m.step == 1 && m.beat == 0; int plays = 0; at += 10; m.tick(at); while (m.step == 1) { if (m.tick(at) && m.beat == 0 && m.step == 1) plays++; at += 10; }
        m.go(-3); int back = m.step; m.go(-1); check("moving: ▶ and ◀ go a step on and back, round and round; a step that was chosen plays twice, then it goes on", next && plays == 1 && m.step == (back + 2) % 3 && back == 2);
        m.wake(); check("moving: back from the rules the step begins again", m.beat == 0 && m.ms(at + 9999) == 0);
        HowToScript st = new HowToScript("quiz", HowToScript.REMOTE, beats, new int[] {1, 2, 0}, false); StringBuilder pics = new StringBuilder(st.step + "" + st.beat); at = 0; st.tick(0); for (int i = 0; i < 3; i++) { while (!st.tick(at)) at += 100; pics.append(' ').append(st.step).append(st.beat); }
        check("moving: with no movement three still pictures, one a step, 6 seconds each (" + pics + ")", pics.toString().equals("01 12 20 01") && at == 3 * HowToScript.STILL_MS);
        // what a key does while the panel is open, from state to state (R-1266): the pause of a round that is being passed to the phones is never ended from here
        HowToKeys.Act setup = HowToKeys.ok(true, false, false, false), pause = HowToKeys.ok(false, false, true, false), joining = HowToKeys.ok(false, true, true, false), alone = HowToKeys.ok(false, false, true, true), other = HowToKeys.ok(false, false, false, false);
        check("keys: OK plays from the setup page, goes on from the pause card, and only closes the panel over the phones' room, when nobody is left, or anywhere else", setup == HowToKeys.Act.START && pause == HowToKeys.Act.GO_ON && joining == HowToKeys.Act.CLOSE && alone == HowToKeys.Act.CLOSE && other == HowToKeys.Act.CLOSE);
        boolean opened = true, pausedStill = true, steps = true; int[][] walk = {{0, 0, 0, 1}, {0, 0, 0, 1}, {0, 0, 0, -1}, {0, 0, 0, 0}, {0, 0, 1, 0}, {0, 0, -1, 0}, {0, 1, 0, 0}};   // ▼ rules, ▼ down, ▲ from the top: the steps, then Back would close; over the room: OK
        HowToKeys.Act[] got = new HowToKeys.Act[walk.length];
        for (int i = 0; i < walk.length && opened; i++) { HowToKeys.Act t = HowToKeys.key(steps, !steps, true, false, walk[i][1] == 1, walk[i][2], walk[i][3], joining); got[i] = t; if (t == HowToKeys.Act.RULES) steps = false; if (t == HowToKeys.Act.STEPS) steps = true; if (t == HowToKeys.Act.CLOSE) opened = false; if (t == HowToKeys.Act.GO_ON || t == HowToKeys.Act.START) pausedStill = false; }
        check("keys: Menu over the room of a round that waits, all the rules, back to the steps, ▶, ◀, OK: the panel closes and the round is still paused " + Arrays.toString(got), !opened && pausedStill && Arrays.equals(got, new HowToKeys.Act[] {HowToKeys.Act.RULES, HowToKeys.Act.DOWN, HowToKeys.Act.STEPS, HowToKeys.Act.NONE, HowToKeys.Act.STEP_ON, HowToKeys.Act.STEP_BACK, HowToKeys.Act.CLOSE}));
        check("keys: Back closes from the steps, goes back to them from the rules, and closes a game that has words only", HowToKeys.key(true, false, true, true, false, 0, 0, setup) == HowToKeys.Act.CLOSE && HowToKeys.key(false, true, false, true, false, 0, 0, setup) == HowToKeys.Act.STEPS && HowToKeys.key(false, false, true, true, false, 0, 0, setup) == HowToKeys.Act.CLOSE && HowToKeys.key(false, true, false, false, false, 0, -1, setup) == HowToKeys.Act.UP);
        // the pictures of the phones (R-1265)
        boolean steps3 = true, whole15 = true, inside = true, readable = true; int shows = 0; List<String> bad = new ArrayList<>();
        for (String id : HowToShow.IDS) for (int lang = 0; lang < 2; lang++) {
            HowToShow.Beat[][] show = HowToShow.of(id, lang == 1, x -> x); shows++; steps3 &= show != null && show.length == 3 && HowToScript.lines(id, HowToScript.PHONES) != null; int ms = 0;
            for (HowToShow.Beat[] step : show) for (HowToShow.Beat t : step) { ms += t.ms; for (int k = 0; k < 2; k++) { HowToShow.Pic pic = k == 0 ? t.tv : t.phone; int w = k == 0 ? HowToShow.TW : HowToShow.PW, h = k == 0 ? HowToShow.TH : HowToShow.PH; for (Object[] o : pic.on) { char kind = (Character) o[0]; if ("rtsw".indexOf(kind) >= 0 && ((Float) o[1] < (id.equals("letter-hive") ? -30 : 0) || (Float) o[2] < 0 || (Float) o[1] + (Float) o[3] > w || (Float) o[2] + (Float) o[4] > h)) { inside = false; bad.add(id + " " + Arrays.toString(o)); } } } }
            if (ms > 15000) { whole15 = false; bad.add(id + " " + ms); } readable &= MiniJson.parse(HowToShow.json(show)) instanceof Map;
        }
        check("pictures: every game of HowToShow has three steps and their lines in both languages, 15 seconds at most, everything inside its box, and the phone page can read them (" + shows + ")", steps3 && whole15 && inside && readable, bad);
        // R-1382: the small TV names people where the TV does: who was right first over the answer (GameActivity.fastest; «الأقرب» has none, AskActivity.rightOrWrong), who sent the five boxes first
        List<String> nameless = new ArrayList<>(); for (String id : new String[] {"quiz", "emoji", "logic", "maths", "quran-verse", "who-said", "reciter", "closest", "khanat"}) for (int lang = 0; lang < 2; lang++) {
            HowToShow.Beat[][] show = HowToShow.of(id, lang == 1, x -> x); boolean five = id.equals("khanat"); HowToShow.Beat[] act = show[1]; HowToShow.Pic there = five ? act[act.length - 1].tv : show[2][0].tv, before = five ? act[act.length - 2].tv : act[act.length - 1].tv;
            String must = five ? "سارة" : "الأسرع: سارة، " + (id.equals("quiz") ? "5.0" : "2.4") + " ثانية"; boolean is = false, early = false; for (Object[] o : there.on) is |= must.equals(o[o.length - 1]); for (Object[] o : before.on) early |= must.equals(o[o.length - 1]);
            if (is == id.equals("closest") || early) nameless.add(id);
        }
        check("R-1382 the phone's small TV names the fastest, and the first of the five boxes, where the TV does, and not before " + nameless, nameless.isEmpty());
        // no game of the registry and no kind of the engine without the «!», the scene and the words (packs is not a game)
        List<String> lacks = new ArrayList<>(), all = new ArrayList<>(); int ways = 0; for (GameRegistry.Game g : GameRegistry.ALL) if (!g.id.equals("packs")) all.add(g.id);
        byte[] bare = "<body></body>".getBytes(); for (String[] k : HowToScript.KINDS) for (String[] w : HowToScript.WINS) all.add(HowToScript.ENGINE + k[0] + ":" + w[0]);
        for (String id : all) for (int w2 = 0; w2 < 2; w2++) {
            boolean engine = id.startsWith(HowToScript.ENGINE), phones = w2 == 0 && (engine || GameRegistry.way(id) > 0), remote = w2 == 1 && !engine && GameRegistry.way(id) < 2; if (!phones && !remote) continue; ways++;
            String[] l = HowToScript.lines(id, phones ? HowToScript.PHONES : HowToScript.REMOTE); if (l == null) { lacks.add(id + " lines " + w2); continue; }
            for (String t : l) if (t.length() > 42) lacks.add(id + " long " + t);
            if (phones && (!HowToShow.has(id) || HowToShow.of(id, false, x -> x) == null || HowToShow.of(id, true, x -> x) == null || PhoneHowTo.mark(bare, id) == bare || PhoneHowTo.file(PhoneHowTo.MARK.getBytes(), id, "0", "0") == null)) lacks.add(id + " scene");
            if (!engine && GameHowTo.of(GameRegistry.howto(id)) == null) lacks.add(id + " rules");
        }
        for (String k : GameDef.BLOCKS) if (HowToScript.lines(HowToScript.ENGINE + k + ":first", HowToScript.PHONES) == null) lacks.add("kind " + k); for (String w : GameDef.SCORES) { boolean in = false; for (String[] r : HowToScript.WINS) in |= r[0].equals(w); if (!in) lacks.add("score " + w); }
        check("every game of the registry, each way it can be played, and every kind of the engine with every scoring has the «!», the scene and its three lines, 42 letters at most (" + all.size() + " games, " + ways + " ways)", lacks.isEmpty(), lacks);
        // the phones (R-1259)
        byte[] page = "<html><body><div id=app></div></body></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8); String marked = new String(PhoneHowTo.mark(page, "quiz"), java.nio.charset.StandardCharsets.UTF_8);
        check("phone: the page the TV serves gets the «!» only for a game with the phones' steps, before </body>, and names the file the server has", marked.contains("howto.js") && marked.endsWith("</script></body></html>") && PhoneHowTo.mark(page, "packs") == page && PhoneHowTo.mark(null, "quiz") == null && PhoneHowTo.mark("x".getBytes(), "quiz").length == 1);
        String said = PhoneHowTo.words("quiz", GameHowTo.of(GameRegistry.howto("quiz")), false, x -> x); byte[] js = ("a=" + PhoneHowTo.MARK + ";").getBytes(java.nio.charset.StandardCharsets.UTF_8); String file = new String(PhoneHowTo.file(js, "quiz", said, "{}"), java.nio.charset.StandardCharsets.UTF_8);
        check("phone: the file gets the TV's own lines and the whole rules in both languages; no file, or a game without steps, is nothing", file.startsWith("a={\"id\":\"quiz\",\"ar\":{") && file.contains("\"ar\":{\"l\":[\"" + HowToScript.LINES[0][2]) && file.contains(GameHowTo.of(GameRegistry.howto("quiz")).goal) && MiniJson.parse(said) instanceof Map && PhoneHowTo.file(null, "quiz", "", "") == null && PhoneHowTo.file(js, "packs", "", "") == null);
        // the button that is offered once
        GameChips see = new GameChips().add("a", "A", new String[]{"1", "2"}, 0); see.names = true; see.see = true; see.row = 1;
        boolean three = see.move(1, 0) && see.btn == 1 && see.move(1, 0) && see.btn == 2 && !see.move(1, 0) && see.move(-1, 0) && see.btn == 1; see.names = false; see.btn = 0; boolean two = see.move(1, 0) && see.btn == 2 && see.move(-1, 0) && see.btn == 0; see.see = false; boolean gone = !see.move(1, 0) && see.btn == 0;
        check("setup: «شوفوا كيف تنلعب» stands after «ابدأ» and «الأسماء», is reached with ▶, and is not there once the game is known", three && two && gone);
        // the «!» in the chips
        GameChips plain = new GameChips().add("a", "A", new String[]{"1", "2"}, 0).add("b", "B", new String[]{"1", "2"}, 0);
        plain.row = 0; boolean upNothing = !plain.move(0, -1) && !plain.help;
        GameChips h = new GameChips().add("a", "A", new String[]{"1", "2"}, 0).add("b", "B", new String[]{"1", "2"}, 0); h.hasHelp = true;
        check("howto: a game with no panel keeps the chips as they were (up from the first row goes nowhere)", upNothing && h.row == 2);
        h.row = 0; h.col = 0;
        boolean up = h.move(0, -1) && h.help, side = !h.move(1, 0) && h.help && h.col == 0, upAgain = !h.move(0, -1) && h.help, down = h.move(0, 1) && !h.help && h.row == 0;
        check("howto: up from the first row reaches the «!», sideways and up do nothing there, down comes back to the first row; from the second row up goes to the first, not to the «!»", up && side && upAgain && down && (h.move(0, 1) && h.row == 1) && h.move(0, -1) && !h.help && h.row == 0);
        check("howto: the «!» is not saved with the chips (only keys and picks)", h.save().equals("a=0;b=0"));
        System.out.println(failed == 0 ? "DONE" : "FAILED " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
