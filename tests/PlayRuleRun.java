package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** tests/play_pick_test.py: «وش نلعب؟», its rule (PlayRule) and the games' facts (GameRegistry) run as they are; one line a check, and what each room of people is offered for the test to read */
final class PlayRuleRun {
    static void say(String what, boolean ok, Object got) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + got)); }

    public static void main(String[] a) {
        List<String> all = new ArrayList<>(), none = new ArrayList<>();
        for (GameRegistry.Game g : GameRegistry.ALL) { if (GameRegistry.minutes(g.id) > 0) all.add(g.id); else none.add(g.id); }
        say("every game says how long it takes, and only «حزم المحتوى» says nothing and is never offered", none.equals(Arrays.asList("packs")) && PlayRule.fitting(Arrays.asList("packs", "e:x"), 4, false, PlayRule.PHONES).isEmpty(), none);
        for (String id : all) System.out.println("GAME " + id + " " + GameRegistry.minutes(id) + " " + GameRegistry.small(id));

        // ---- who is offered what
        String bad = "", nothing = "";
        for (int n = 1; n <= PlayRule.MANY; n++) for (int s = 0; s < 2; s++) for (int way = PlayRule.NEVER; way <= PlayRule.PHONES; way++) {
            List<String> fit = PlayRule.fitting(all, n, s == 1, way);
            if (fit.size() < 2) nothing += n + "/" + s + "/" + way + " ";
            for (String id : fit) {
                int[] many = GameRegistry.players(id);
                if (n < many[0] || n > many[1] || n == PlayRule.MANY && many[1] < 10 || s == 1 && !GameRegistry.small(id) || way == PlayRule.REMOTE && !GameRegistry.remote(id)) bad += id + "@" + n + "/" + s + "/" + way + " ";
            }
            if (way == PlayRule.REMOTE) System.out.println("ROOM " + n + (s == 1 ? " small " : " big ") + fit);
        }
        say("only games of so many people, with small ones only games for them, and to people whose switch says no phones never one that needs them", bad.isEmpty(), bad);
        say("whoever they are there is a game, and «غيرها» has another one", nothing.isEmpty(), nothing);
        say("eight and more: only the games that take ten", !PlayRule.fits("maths", 8, false, PlayRule.NEVER) && PlayRule.fits("maths", 7, false, PlayRule.NEVER) && PlayRule.fits("quiz", 8, false, PlayRule.NEVER), "");
        say("one alone is never offered a game of guessing one another", !PlayRule.fits("odd-one", 1, false, PlayRule.NEVER) && !PlayRule.fits("liar", 2, false, PlayRule.NEVER) && PlayRule.fits("word5", 1, false, PlayRule.NEVER), "");

        // ---- the switch «كيف تلعبون؟», as it stands in the game opened last: no third question
        say("no game was opened yet, or only the packs were: nothing is known", PlayRule.way("", "") == PlayRule.NEVER && PlayRule.way(null, null) == PlayRule.NEVER && PlayRule.way("packs", "") == PlayRule.NEVER, "");
        say("the switch as it was kept", PlayRule.way("quiz", "phones=0;count=1") == PlayRule.REMOTE && PlayRule.way("khanat", "a=1;phones=1") == PlayRule.PHONES, "");
        say("never touched: as that game starts", PlayRule.way("quiz", "") == PlayRule.PHONES && PlayRule.way("domino", "people=2") == PlayRule.REMOTE, "");
        say("a game of the engine is played with phones", PlayRule.way("e:race", "") == PlayRule.PHONES, "");
        say("no phones, or nobody has said: a game that can opens on the one remote", PlayRule.onRemote("quiz", PlayRule.REMOTE, "phones=1") && PlayRule.onRemote("quiz", PlayRule.NEVER, "") && !PlayRule.onRemote("night", PlayRule.NEVER, ""), "");
        say("they play with phones: each game opens as its own switch says", !PlayRule.onRemote("quiz", PlayRule.PHONES, "") && PlayRule.onRemote("quiz", PlayRule.PHONES, "phones=0") && PlayRule.onRemote("domino", PlayRule.PHONES, "") && !PlayRule.onRemote("domino", PlayRule.PHONES, "phones=1"), "");

        // ---- «غيرها»
        String twice = "", late = "", first = "";
        for (int seed = 0; seed < 400; seed++) {
            Random r = new Random(seed); int n = 1 + r.nextInt(PlayRule.MANY), way = r.nextInt(3) - 1; List<String> fit = PlayRule.fitting(all, n, r.nextBoolean(), way), seen = new ArrayList<>(); String last = all.get(r.nextInt(all.size())), was = null;
            for (int round = 0; round < 3; round++) {
                Set<String> got = new LinkedHashSet<>(); boolean phones = false; if (round > 0) got.add(was);
                while (got.size() < fit.size()) {
                    String to = PlayRule.next(fit, seen, last, way, r);
                    if (to == null || !fit.contains(to) || !got.add(to)) { twice += seed + ":" + to + " "; break; }
                    if (way != PlayRule.PHONES && !to.equals(last)) { if (!GameRegistry.remote(to)) phones = true; else if (phones) late += seed + ":" + to + " "; }
                    if (round == 0 && got.size() == 1 && to.equals(last) && fit.size() > 1) first += seed + " ";
                    was = to;
                }
            }
        }
        say("no game comes twice before every fitting one was seen, round after round, and never the same one after itself", twice.isEmpty(), twice);
        say("a game that needs phones waits until the others were seen, where nobody said they play with phones", late.isEmpty(), late);
        say("the game played last is not the first one offered", first.isEmpty(), first);
        say("one game only: there is no other", PlayRule.next(new ArrayList<>(Arrays.asList("quiz")), new ArrayList<>(Arrays.asList("quiz")), "", PlayRule.NEVER, new Random(1)) == null, "");
        say("none at all", PlayRule.next(new ArrayList<>(), new ArrayList<>(), "", PlayRule.NEVER, new Random(1)) == null, "");
        List<String> seen = new ArrayList<>(Arrays.asList("night", "gone")); String to = PlayRule.next(new ArrayList<>(Arrays.asList("quiz")), seen, "", PlayRule.NEVER, new Random(1));
        say("what was seen and fits no more is no bar", "quiz".equals(to), to);

        // ---- the game opens as they answered
        GameChips c = new GameChips().add("phones", "", new String[] {"r", "p"}, 1).add("players", "", new String[] {"٣", "٤", "٥", "٦"}, 1).add("kids", "", new String[] {"لا", "نعم"}, 0).add("level", "", new String[] {"سهل", "صعب"}, 1);
        PlayRule.suit(c, 6, "٦", true);
        say("its number of players, and its words for small ones; the switch and the level stay", c.save().equals("phones=1;players=3;kids=1;level=1"), c.save());
        PlayRule.suit(c, 8, "٨", false);
        say("a number it has not stays as it was, and with no small ones it is for grown-ups", c.save().equals("phones=1;players=3;kids=0;level=1"), c.save());
        GameChips m = new GameChips().add("who", "", new String[] {"لحالي", "فرق", "أفراد"}, 1).add("sides", "", new String[] {"2", "3"}, 1).add("level", "", new String[] {"سهل", "متوسط", "صعب"}, 1);
        PlayRule.suit(m, 1, "1", true);
        say("one alone plays alone, and the sums are the easy ones for small ones", m.save().equals("who=0;sides=1;level=0"), m.save());
        PlayRule.suit(m, 4, "4", false);
        say("more than one are never left on «لحالي»", m.save().equals("who=1;sides=1;level=0"), m.save());
        m.get("who").picked = 2; PlayRule.suit(m, 4, "4", false);
        say("each for themselves stays", m.picked("who") == 2, m.save());
        GameChips t = new GameChips().add("age", "", new String[] {"للجميع", "للأطفال"}, 0); PlayRule.suit(t, 4, "4", true);
        say("«بدون كلام» has its row for them under another key", t.picked("age") == 1, t.save());
        GameChips w = new GameChips().add("sides", "", new String[] {"لحالي", "فريقين", "٣ فرق"}, 1); PlayRule.suit(w, 1, "١", false); int one = w.picked("sides"); PlayRule.suit(w, 5, "٥", false);
        say("the games whose first row of sides is «لحالي» too", one == 0 && w.picked("sides") == 1, w.save());

        // ---- one evening
        long now = 1_800_000_000_000L; PlayRule.Evening e = new PlayRule.Evening(); e.people = 6; e.small = true; e.at = now; e.seen.addAll(Arrays.asList("quiz", "emoji"));
        PlayRule.Evening k = PlayRule.Evening.of(e.save(), now + PlayRule.EVENING - 1);
        say("the answers and the games offered are kept for the evening", k != null && k.people == 6 && k.small && k.seen.equals(e.seen) && k.at == now, e.save());
        say("the next evening asks again; a clock that went back does too", PlayRule.Evening.of(e.save(), now + PlayRule.EVENING) == null && PlayRule.Evening.of(e.save(), now - 1) == null, "");
        String broken = ""; for (String s : new String[] {null, "", "|||", "6|1", "x|1|5|", "0|1|" + now + "|", "9|1|" + now + "|", "6|1|y|quiz", "6|1|" + now + "|a|b"}) if (PlayRule.Evening.of(s, now) != null) broken += s + " ";
        say("nothing kept, or something broken, is nothing", broken.isEmpty() && PlayRule.Evening.of("1|0|" + now + "|", now).seen.isEmpty(), broken);
    }
}
