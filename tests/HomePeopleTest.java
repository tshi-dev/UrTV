package sa.urtv.screensaver;

import java.util.*;

/** The numbers of the home (docs/GAMES-NUMBERS.md) on a plain JVM, run by tests/home_people_test.py. */
public final class HomePeopleTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static final Random R = new Random(5);
    static void answers(HomePeople h, String id, String subject, int asked, int right) { for (int i = 0; i < asked; i++) h.answer(id, subject, i < right); }

    public static void main(String[] a) {
        HomePeople h = new HomePeople(); HomePeople.Person noura = h.add("نورة", "noura", R), saad = h.add("سعد", "saad", R);

        // ---- the percentage and what is left
        answers(h, noura.id, "c:geography", 19, 17);
        check("under 20 answers no percentage is said, only how many are left", noura.percent() == -1 && noura.left() == 1 && saad.left() == 20);
        h.answer(noura.id, "c:science", true);
        check("١٧ جواب, ٧ أجوبة, ٢ جواب", HomePeople.many(17) && !HomePeople.many(7) && !HomePeople.many(3) && !HomePeople.many(10) && HomePeople.many(11) && HomePeople.many(2));
        check("from the twentieth answer on: right answers of a hundred, rounded", noura.percent() == 90 && noura.left() == 0 && HomePeople.percent(200, 133) == 67 && HomePeople.percent(20, 0) == 0 && HomePeople.percent(20, 20) == 100);
        check("the strongest subject has five answers at least and the best share", "c:geography".equals(noura.strongest()) && saad.strongest() == null);
        answers(h, noura.id, "c:islamic", 5, 5); check("…a better share with five answers takes over", "c:islamic".equals(noura.strongest()));

        // ---- the longest run
        HomePeople.Person p = h.add("ريم", "reem", R); for (int i = 0; i < 7; i++) h.answer(p.id, "g:maths", true); h.answer(p.id, "g:maths", false); for (int i = 0; i < 3; i++) h.answer(p.id, "g:maths", true);
        check("the longest run stays when a wrong answer ends it, and goes over the end of a game", p.longest == 7 && p.run == 3);
        for (int i = 0; i < 5; i++) h.answer(p.id, "c:food", true); check("…and grows over two games", p.longest == 8);

        // ---- a guest
        int before = h.asked(); h.answer("", "c:geography", true); h.answer(null, "c:geography", true); h.answer("nobody", "c:geography", true);
        HomePeople.Line none = h.over("quiz", new String[] {"", ""}, new boolean[] {true, false}, 1);
        check("a guest has no numbers: no answer, no game, no evening, no line", h.asked() == before && none == null && h.evenings() == 0);

        // ---- a new name keeps the numbers
        int asked = noura.asked(); String id = noura.id;
        check("a new name keeps the id and the numbers", h.rename(id, "أم فهد") && h.byId(id).name.equals("أم فهد") && h.byId(id).asked() == asked && h.byName("نورة") == null);
        check("a name somebody else has is not taken, an empty one neither", !h.rename(id, "سعد") && !h.rename(id, "  ") && h.byId(id).name.equals("أم فهد"));
        h.rename(id, "نورة"); check("the same name in another spelling is the same person", h.byName("نوره") == noura && h.add("نـورة", "lama", R) == noura && h.byName("ساعد") == null);

        // ---- the games, the evenings, the lines
        HomePeople g = new HomePeople(); String n = g.add("نورة", "noura", R).id, s = g.add("سعد", "saad", R).id, j = g.add("الجدة", "jaddah", R).id;
        g.over("night", new String[] {n, s, j}, new boolean[] {true, false, false}, 10); g.over("quiz", new String[] {n, s}, new boolean[] {false, true}, 10); g.over("night", new String[] {n, s}, new boolean[] {true, false}, 10);
        check("three games in one night are one evening, won by who won most of it", g.evenings() == 1 && g.evenings(g.byId(n)) == 1 && g.evenings(g.byId(s)) == 0);
        g.over("night", new String[] {n, s}, new boolean[] {false, true}, 11); check("the next night is another one; level at the top is no champion", g.evenings() == 2 && g.evenings(g.byId(s)) == 1 && g.champion() == null);
        HomePeople.Line w = g.over("quiz", new String[] {n, s}, new boolean[] {true, false}, 12);
        check("the champion, the three on their blocks and the game that gathers", g.champion() == g.byId(n) && g.ranked().size() == 2 && g.ranked().get(0).id.equals(n) && "night".equals(g.gathers()));
        check("the end of a game says one thing: a win with its number", w != null && w.kind == HomePeople.Line.WINS && w.who == g.byId(n) && w.n == 3);
        int won = g.byId(n).won(); g.over("maths", new String[] {n}, new boolean[] {true}, 12); check("alone nobody is beaten: played, not won, and no evening", g.byId(n).won() == won && g.byId(n).games.get("maths")[0] == 1 && g.evenings() == 3);
        g.over("quiz", new String[] {n, s}, null, 12); check("a round that was stopped counts as played and nobody won", g.byId(n).won() == won && g.byId(n).games.get("quiz")[0] == 3);
        for (int i = 0; i < 6; i++) g.answer(s, "c:science", true); HomePeople.Line run = g.over("quiz", new String[] {n, s}, new boolean[] {true, false}, 12);
        check("…a new longest run comes before the win, and is said once", run.kind == HomePeople.Line.RUN && run.who.id.equals(s) && run.n == 6 && g.over("quiz", new String[] {s}, new boolean[] {false}, 12).kind == HomePeople.Line.LEFT);
        check("an evening ends at five in the morning", HomePeople.evening(3 * 3_600_000L, 0) == HomePeople.evening(-2 * 3_600_000L, 0) && HomePeople.evening(6 * 3_600_000L, 0) == HomePeople.evening(3 * 3_600_000L, 0) + 1);

        // ---- one person twice
        int all = g.asked(), games = g.byId(n).played() + g.byId(s).played(); String m = g.add("نوير", "lama", R).id; answers(g, m, "c:science", 10, 4); g.sit(0, m); g.sit(1, n);
        check("two that are one person: the numbers are added, the double goes, its place too", g.merge(m, n) && g.byId(m) == null && g.asked() == all + 10 && g.byId(n).subjects.get("c:science")[1] == 4 && g.slot(0) == null && g.slot(1) == g.byId(n));
        check("nobody is joined with themselves or with nobody", !g.merge(n, n) && !g.merge("x", n) && g.byId(n) != null);
        g.merge(s, n); check("…the evenings are never more than there were", g.evenings(g.byId(n)) <= g.evenings() && g.byId(n).played() == games);

        // ---- kept and read again
        g.sit(3, j); HomePeople k = HomePeople.load(g.save()); check("kept and read again it is the same", k.save().equals(g.save()) && k.byId(n).percent() == g.byId(n).percent() && k.slot(3).id.equals(j) && k.champion() != null == (g.champion() != null));
        HomePeople bad = HomePeople.load("1\np\tid1\tسعد\tsaad\t1\t2\t\ns\tid1\tc:science\tx\ty\ns\tid1\tc:food\t3\t9\nzz\np\tid1\tمرتين\tsaad\t0\t0\t\np\tid2\t\nnoura\ns\tid2\tc:food\t9\t9\ng\tid2\tquiz\t9\t9\n");
        check("a line that cannot be read is left out, the rest stays, and right is never more than asked", bad.all().size() == 1 && bad.byId("id1").asked() == 3 && bad.byId("id1").right() == 3 && HomePeople.load(null).isEmpty() && HomePeople.load("").isEmpty());

        HomePeople tie = new HomePeople(); String ta = tie.add("أ", "noura", R).id, tb = tie.add("ب", "saad", R).id, tc = tie.add("ج", "lama", R).id;
        tie.over("quiz", new String[] {ta, tb, tc}, new boolean[] {true, true, false}, 1); tie.over("quiz", new String[] {ta, tc}, new boolean[] {false, true}, 2); tie.over("quiz", new String[] {ta, tc}, new boolean[] {false, true}, 3);
        tie = HomePeople.load(tie.save()); tie.merge(ta, tb);
        check("two who won one evening together and are one person: that evening counts once, after others too", tie.evenings() == 3 && tie.evenings(tie.byId(tb)) == 1 && tie.evenings(tie.byId(tc)) == 2);

        // ---- from zero
        g.reset(n); check("one person from zero: the name and the character stay", g.byId(n).asked() == 0 && g.byId(n).played() == 0 && g.byId(n).longest == 0 && g.byId(n).look.equals("noura"));
        answers(g, j, "c:science", 30, 30); g.reset(); check("the home from zero: the people stay", g.asked() == 0 && g.evenings() == 0 && g.gathers() == null && g.all().size() == 2 && g.byId(j).name.equals("الجدة"));
        g.remove(j); check("who is removed is gone, with their place", g.byId(j) == null && g.slot(3) == null);

        // ---- the names that were kept already
        HomePeople c = new HomePeople(); c.carry(new String[] {"سعد", "", "نورة", "سعد"}, new String[] {"fahd.3", "", "", ""}, R);
        check("the players' names of before become people, in their places and with their characters; a name that was there twice is one person", c.all().size() == 2 && c.slot(0).name.equals("سعد") && c.slot(0).look.equals("fahd.3") && c.slot(1) == null && c.slot(2).name.equals("نورة") && c.slot(3) == null && !c.slot(2).look.isEmpty());
        HomePeople f = new HomePeople(); for (int i = 0; i < 40; i++) f.add("شخص " + i, "saad", R); check("a home has a most; two people have one character only when there is no other", f.all().size() == HomePeople.MOST && f.add("زايد", "", R) == null && f.all().stream().map(x -> GamePeople.index(x.look)).distinct().count() == HomePeople.MOST);
        f.sit(0, f.all().get(0).id); f.sit(1, f.all().get(1).id); f.sit(0, f.all().get(1).id); check("nobody plays in two places: they change places", f.slot(0) == f.all().get(1) && f.slot(1) == f.all().get(0));
        check("what the join page gets has names and characters, never a number", c.json().startsWith("[{\"i\":") && !c.json().contains("asked") && c.json().contains("\"p\":\"fahd.3\"") && new HomePeople().json().equals("[]"));

        // ---- the phones: who says who they are, and a guest
        final HomePeople live = new HomePeople(); final String nid = live.add("نورة", "noura", R).id;
        PhoneRoom.Homes homes = new PhoneRoom.Homes() {
            public String[] of(String i) { HomePeople.Person q = live.byId(i); return q == null ? null : new String[] {q.name, q.look}; }
            public String add(String name, String look) { HomePeople.Person q = live.add(name, look, R); return q == null ? "" : q.id; }
        };
        for (int kind = 0; kind < 2; kind++) {
            PhoneRoom room = kind == 0 ? new QuizRoom("4321", System::currentTimeMillis, new Random(1)) : new GamePhoneRoom("4321", System::currentTimeMillis, new Random(1)); String t = kind == 0 ? "الأسرع: " : "a game's room: ";
            QuizRoom.Result off = room.join("4321", "نورة", 0, null, "saad", nid); check(t + "with the numbers off an id means nothing: a guest with the name they wrote", off.ok && off.player.home.isEmpty() && off.player.name.equals("نورة"));
            if (kind == 0) ((QuizRoom) room).homes(homes); else ((GamePhoneRoom) room).homes(homes);
            QuizRoom.Result me = room.join("4321", "اسم ثاني", 1, null, "saad", nid); check(t + "who picks a person gets that person's name and character, whatever the phone says", me.ok && me.player.home.equals(nid) && GamePeople.index("noura") == (kind == 0 ? me.player.person : ((GamePhoneRoom) room).look(1)) && me.player.name.startsWith("نورة"));
            QuizRoom.Result twice = room.join("4321", "", 2, null, "", nid); check(t + "one person is on one phone", !twice.ok && "in".equals(twice.error));
            int was = live.all().size(); QuizRoom.Result guest = room.join("4321", "ضيف", 3, null, "majed", ""); check(t + "a guest stays a guest", guest.ok && guest.player.home.isEmpty() && live.all().size() == was);
            QuizRoom.Result fresh = room.join("4321", "لمى" + kind, 4, null, "lama", "new"); check(t + "a new person is kept for the next time", fresh.ok && live.all().size() == was + 1 && live.byId(fresh.player.home) != null && live.byId(fresh.player.home).name.equals("لمى" + kind));
            QuizRoom.Result wrong = room.join("4321", "غريب", 5, null, "", "zzzz"); check(t + "an id this TV does not know is a guest", wrong.ok && wrong.player.home.isEmpty());
        }
        System.exit(failed > 0 ? 1 : 0);
    }
}
