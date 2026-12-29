package sa.urtv.home.phone;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/** 4.4 «اعرضها على التلفزيون»: the rule (ShowRule) and what holds the photos (PhotoShow), run as they are. Each line: a check's name, a tab, ok or what was wrong. */
public final class ShowRuleRun {
    static void check(String name, boolean ok, Object detail) { System.out.println(name + "\t" + (ok ? "ok" : "bad: " + detail)); }

    /** a JPEG's head: SOI, a comment, then the frame with its size; the picture itself is noise */
    static byte[] jpeg(int w, int h, int bytes, int seed) {
        byte[] b = new byte[Math.max(bytes, 120)];
        new java.util.Random(seed).nextBytes(b);
        int[] head = {0xFF, 0xD8, 0xFF, 0xFE, 0, 6, 'h', 'e', 'y', '!', 0xFF, 0xC0, 0, 17, 8, h >> 8, h & 255, w >> 8, w & 255, 3};
        for (int i = 0; i < head.length; i++) b[i] = (byte) head[i];
        return b;
    }

    public static void main(String[] a) throws Exception {
        final long t = 1_000_000L, MIN = 60_000L;

        // ---- the doors
        check("the doors: open at home, and for a guest's phone while guests are here and the family allowed it",
            ShowRule.closed(false, false, false, false, false, false) == null && ShowRule.closed(false, false, false, false, true, false) == null && ShowRule.closed(false, false, false, true, true, true) == null, "");
        check("the children's time that is over, kids mode and a TV that started with little close it for everybody, a guest too",
            "show_over".equals(ShowRule.closed(false, true, false, false, false, false)) && "show_kids".equals(ShowRule.closed(false, false, true, false, false, false)) && "show_later".equals(ShowRule.closed(true, false, false, false, false, false))
            && "show_over".equals(ShowRule.closed(false, true, true, true, true, true)) && "show_kids".equals(ShowRule.closed(false, false, true, true, true, true)), "");
        check("with guests there the family's phones do not show their photos: the guests' code when it is allowed, after they leave when it is not",
            "show_scan".equals(ShowRule.closed(false, false, false, true, true, false)) && "show_guests".equals(ShowRule.closed(false, false, false, true, false, false)), "");
        check("a guest's phone may at no other time: the guests left, or the family no longer allows it",
            "show_left".equals(ShowRule.closed(false, false, false, false, true, true)) && "show_left".equals(ShowRule.closed(false, false, false, true, false, true)), "");

        // ---- which photo comes
        ShowRule.State s = new ShowRule.State("p", false, "", 3, t);
        s.got = 1;
        check("a show begins with photo 0 only, and goes on in order; one that came twice is not kept twice",
            "new".equals(ShowRule.piece(null, "p", 0, 3)) && "add".equals(ShowRule.piece(s, "p", 1, 3)) && "have".equals(wait(s, 2, "p", 1)) && "show_gone".equals(ShowRule.piece(s, "p", 3 - 0, 3 + 1)), ShowRule.piece(s, "p", 1, 3));
        s.got = 1;
        check("a photo that comes after the show was ended on the TV never starts it again", "show_gone".equals(ShowRule.piece(null, "p", 1, 3)) && "show_gone".equals(ShowRule.piece(null, "p", 2, 3)), "");
        check("one phone at a time: another one is told, and its later photos do not mix in", "show_busy".equals(ShowRule.piece(s, "q", 0, 2)) && "show_gone".equals(ShowRule.piece(s, "q", 1, 3)), "");
        check("the same phone may start again with other photos", "new".equals(ShowRule.piece(s, "p", 0, 5)), "");
        check("no number outside 1 to " + ShowRule.MAX, "show_refused".equals(ShowRule.piece(null, "p", 0, 0)) && "show_refused".equals(ShowRule.piece(null, "p", 0, ShowRule.MAX + 1)) && "show_refused".equals(ShowRule.piece(null, "p", -1, 3))
            && "show_refused".equals(ShowRule.piece(null, "p", 3, 3)) && "new".equals(ShowRule.piece(null, "p", 0, ShowRule.MAX)), "");

        // ---- on and back
        s = new ShowRule.State("p", false, "", 3, t);
        s.got = 2; s.came = t;
        check("on and back; the next one that is still on its way is waited for, never an empty screen",
            ShowRule.after(s, "next", -1, t) == 1 && at(s, 1, "next", -1, t) == 1 && at(s, 1, "prev", -1, t) == 0 && at(s, 0, "prev", -1, t) == 0, at(s, 1, "next", -1, t));
        check("when the rest never came, the last is followed by the first, and the count is what is here",
            at(s, 1, "next", -1, t + ShowRule.COMING_MS) == 0 && at(s, 0, "prev", -1, t + ShowRule.COMING_MS) == 1 && ShowRule.count(s, t) == 3 && ShowRule.count(s, t + ShowRule.COMING_MS) == 2, "");
        s.got = 3;
        check("all here: round and round, and a jump to any of them; a number that is none changes nothing",
            at(s, 2, "next", -1, t) == 0 && at(s, 0, "prev", -1, t) == 2 && at(s, 0, "go", 2, t) == 2 && at(s, 1, "go", 3, t) == 1 && at(s, 1, "go", -1, t) == 1, "");
        s = new ShowRule.State("p", false, "", 1, t);
        s.got = 1;
        check("one photo alone stays where it is", at(s, 0, "next", -1, t) == 0 && at(s, 0, "prev", -1, t) == 0, "");
        check("ten minutes without a key and without a press, and not a second sooner", !ShowRule.idle(s, t + 10 * MIN - 1) && ShowRule.idle(s, t + 10 * MIN), "");

        // ---- how it stands on the screen
        check("16:9 and 3:2 fill the screen; 4:3, square and upright are shown whole", ShowRule.fills(1920, 1080, 1920, 1080) && ShowRule.fills(1920, 1280, 1920, 1080) && ShowRule.fills(1920, 1000, 1280, 720)
            && !ShowRule.fills(1920, 1440, 1920, 1080) && !ShowRule.fills(1000, 1000, 1920, 1080) && !ShowRule.fills(1080, 1920, 1920, 1080) && !ShowRule.fills(1920, 400, 1920, 1080) && !ShowRule.fills(0, 0, 1920, 1080), "");

        // ---- the name, the day
        check("a name: one line, no signs that turn the line or hide in it, no more than " + ShowRule.NAME + " letters", ShowRule.name("  نورة \n ").equals("نورة") && ShowRule.name("a\u202Eb\u200Fc\u0000d").equals("abcd") && ShowRule.name("أم   خالد").equals("أم خالد")
            && ShowRule.name(null).isEmpty() && ShowRule.name("\n\t ").isEmpty() && ShowRule.name("ن".repeat(90)).length() == ShowRule.NAME && ShowRule.name("\uD83C\uDF39".repeat(30)).codePointCount(0, ShowRule.name("\uD83C\uDF39".repeat(30)).length()) == ShowRule.NAME
            && ShowRule.name("\uD83C").isEmpty(), ShowRule.name("a\u202Eb\u200Fc\u0000d"));
        long today = java.time.LocalDate.of(2026, 12, 24).toEpochDay();
        check("the day: a true one only, not before 1990 and not one that has not come", ShowRule.day("2026-12-24", today).equals("2026-12-24") && ShowRule.day("2026-12-25", today).equals("2026-12-25") && ShowRule.day("2026-12-26", today).isEmpty()
            && ShowRule.day("2024-02-29", today).equals("2024-02-29") && ShowRule.day("2025-02-29", today).isEmpty() && ShowRule.day("1970-01-01", today).isEmpty() && ShowRule.day("0000-00-00", today).isEmpty()
            && ShowRule.day(null, today).isEmpty() && ShowRule.day("2026-12-24T10:00", today).isEmpty() && ShowRule.day("../../etc", today).isEmpty() && ShowRule.day("٢٠٢٦-12-24", today).isEmpty(), "");

        // ---- what a photo is
        check("a JPEG by its own bytes, whatever it is called: its size is read", Arrays.equals(ShowRule.size(jpeg(1920, 1280, 5000, 1)), new int[] {1920, 1280}), "");
        byte[] png = jpeg(100, 100, 500, 1); png[0] = (byte) 0x89; png[1] = 'P';
        byte[] cut = Arrays.copyOf(jpeg(1920, 1280, 500, 1), 12), liar = jpeg(100, 100, 500, 1); liar[4] = 0; liar[5] = 0;
        check("no other file, no half of one, no frame that lies, none larger than " + ShowRule.SIDE, ShowRule.size(png) == null && ShowRule.size(cut) == null && ShowRule.size(liar) == null && ShowRule.size(null) == null && ShowRule.size(new byte[0]) == null
            && ShowRule.size(jpeg(ShowRule.SIDE + 1, 100, 500, 1)) == null && ShowRule.size(jpeg(65535, 65535, 500, 1)) == null && ShowRule.size(jpeg(0, 0, 500, 1)) == null && ShowRule.size("<html>".repeat(100).getBytes()) == null, "");
        java.util.Random r = new java.util.Random(7);
        boolean stands = true;
        for (int i = 0; i < 20000; i++) { byte[] b = jpeg(800, 600, 200, i); for (int k = 0; k < 6; k++) b[r.nextInt(60)] = (byte) r.nextInt(256); try { int[] z = ShowRule.size(b); stands &= z == null || z[0] <= ShowRule.SIDE && z[1] <= ShowRule.SIDE; } catch (RuntimeException e) { stands = false; } }
        check("twenty thousand broken files: none makes it fall", stands, "");

        // ---- what holds them
        File cache = Files.createTempDirectory("show").toFile();
        PhotoShow tv = new PhotoShow();
        final int[] told = {0};
        tv.screen(() -> told[0]++);
        byte[][] p = {jpeg(1920, 1080, 300_000, 1), jpeg(1080, 1920, 5_000, 2), jpeg(1600, 1200, 900_000, 3)};
        String one = tv.put(cache, "p", false, 0, 3, "نورة", "2026-12-24", p[0], t), two = tv.put(cache, "p", false, 1, 3, "", "", p[1], t);
        check("the first photo opens the show, the next ones join it", one.equals("first") && two.equals("more") && tv.on() && tv.mine("p") && !tv.mine("q") && tv.got() == 2 && tv.at() == 0 && tv.name().equals("نورة") && tv.count(t) == 3 && told[0] == 2, one + two + told[0]);
        check("R-859: while they are on the screen there is no file of theirs to find in the TV's storage", cache.list().length == 0, Arrays.toString(cache.list()));
        check("each comes back as it was sent", Arrays.equals(tv.read(0), p[0]) && Arrays.equals(tv.read(1), p[1]) && tv.read(2) == null && tv.read(-1) == null, "");
        check("sent twice (its answer was lost): kept once", tv.put(cache, "p", false, 1, 3, "", "", p[2], t).equals("more") && Arrays.equals(tv.read(1), p[1]) && tv.got() == 2, "");
        check("a file that is no photo is refused, and what is on stays", tv.put(cache, "p", false, 2, 3, "", "", png, t).equals("show_refused") && tv.got() == 2 && tv.put(cache, "p", false, 2, 3, "", "", p[2], t).equals("more") && Arrays.equals(tv.read(2), p[2]), "");
        check("another phone is refused while it is on", tv.put(cache, "q", false, 0, 1, "", "", p[0], t).equals("show_busy") && tv.mine("p"), "");
        check("the day each was taken is its own, for the album", tv.day(0).equals("2026-12-24") && tv.day(1).isEmpty() && tv.day(9).isEmpty(), "");
        check("«خلّها عندنا» once for each photo", tv.keeps(0) && !tv.keeps(7), ""); tv.kept(tv.version(), 0);
        check("and the second press has nothing left to do", !tv.keeps(0) && tv.keeps(1) && tv.anyKept(), "");
        tv.go("next", -1, t + 9 * MIN);
        check("a press on the remote or the phone goes on, and the ten minutes begin again", tv.at() == 1 && !tv.idle(t + 18 * MIN) && tv.idle(t + 19 * MIN), tv.at());
        // «تمشي وحدها»
        long g = t + 10 * MIN; tv.turn(g);
        check("they stay where they are until somebody lets them go on by themselves", tv.at() == 1 && !tv.auto(), tv.at());
        tv.go("play", -1, g); tv.turn(g + ShowRule.TURN_MS - 1); boolean waits = tv.at() == 1; tv.turn(g + ShowRule.TURN_MS);
        check("then each stays its eight seconds, and one that came by itself does not say its name again", waits && tv.auto() && tv.at() == 2 && tv.quiet(), tv.at());
        tv.go("prev", -1, g + ShowRule.TURN_MS + 5_000); tv.turn(g + 2 * ShowRule.TURN_MS);
        check("a press gives its photo the whole eight seconds, and says its name", tv.at() == 1 && !tv.quiet() && tv.auto(), tv.at());
        for (long k = g + 16_000; k < g + 10 * MIN; k += 2_000) tv.turn(k);
        check("R-860: going on by itself is no press: ten minutes after the last one it is over", tv.idle(g + ShowRule.TURN_MS + 5_000 + 10 * MIN) && !tv.idle(g + 10 * MIN), "");
        tv.go("pause", -1, g + 11 * MIN); int stays = tv.at(); tv.turn(g + 12 * MIN);
        check("and it stops where it is", tv.at() == stays && !tv.auto(), tv.at());
        int v = tv.version();
        check("the same phone picks others: the show begins again with them, and what was kept of the first is not counted", tv.put(cache, "p", true, 0, 1, "", "", p[1], t).equals("first") && tv.got() == 1 && tv.at() == 0 && tv.version() != v && tv.keeps(0) && tv.guest() && Arrays.equals(tv.read(0), p[1]), "");
        tv.end();
        check("R-859: the end, and nothing is left: no show, no photo, no name, no file", !tv.on() && !tv.mine("p") && tv.read(0) == null && tv.name().isEmpty() && tv.day(0).isEmpty() && cache.list().length == 0 && tv.idle(t), "");
        check("a photo that comes after the end does not bring it back", tv.put(cache, "p", false, 1, 3, "", "", p[1], t).equals("show_gone") && !tv.on(), "");
        tv.go("next", -1, t); tv.end(); tv.used(t);
        check("presses after the end do nothing", !tv.on() && !tv.anyKept() && tv.count(t) == 0, "");
        check("a storage that cannot be written to: a kind no, and nothing half open", tv.put(new File(cache, "none"), "p", false, 0, 1, "", "", p[1], t).equals("show_full") && !tv.on(), "");
        boolean many = true;
        for (int i = 0; i < ShowRule.MAX; i++) many &= !tv.put(cache, "p", false, i, ShowRule.MAX, "", "", jpeg(640, 480, 2_000 + i, i), t).startsWith("show_");
        boolean same = true;
        for (int i = 0; i < ShowRule.MAX; i++) same &= Arrays.equals(tv.read(i), jpeg(640, 480, 2_000 + i, i));
        check("fifty of them, each its own", many && same && tv.got() == ShowRule.MAX && tv.put(cache, "p", false, ShowRule.MAX, ShowRule.MAX, "", "", p[1], t).equals("show_refused"), "");
        // R-1323: the photo, its day and its show in one
        tv.put(cache, "p", false, 0, 2, "", "2026-12-24", p[0], t); tv.put(cache, "p", false, 1, 2, "", "", p[1], t + 9 * MIN);
        check("R-1322: a photo that arrives is no press: ten minutes after the last one it is over, however slow the phone sends", !tv.idle(t + 10 * MIN - 1) && tv.idle(t + 10 * MIN), "");
        PhotoShow.Photo same0 = tv.take("p", 0);
        check("R-1323: only the phone that sent it gets a photo back, whole and with its day", tv.take("q", 0) == null && tv.take("guest p", 0) == null && Arrays.equals(same0.jpeg, p[0]) && same0.day.equals("2026-12-24") && !same0.kept, "");
        tv.put(cache, "p", false, 0, 1, "", "", p[2], t); tv.kept(same0.show, 0);
        check("R-1323: another show began while it was kept: the new one's photo is not said to be in the album", tv.keeps(0) && !tv.anyKept(), "");
        // R-1324: the storage is slow (somebody holds it): the remote, the page's questions and the end do not wait for it
        final PhotoShow slow = tv; final boolean[] free = {false};
        tv.disk.lock();
        Thread hand = new Thread(() -> { slow.go("next", -1, t); slow.at(); slow.idle(t); slow.turn(t); slow.end(); free[0] = !slow.on(); });
        hand.start(); hand.join(5_000);
        tv.disk.unlock();
        check("R-1324: a slow storage never stops the remote, the page or the end", free[0], "");
        tv.put(cache, "p", false, 0, 1, "", "", p[1], t); tv.end();
        // a remote, a phone and the page at once
        final boolean[] fine = {true};
        Thread[] all = new Thread[4];
        for (int k = 0; k < all.length; k++) { final int me = k; all[k] = new Thread(() -> { try { for (int i = 0; i < 3000; i++) { if (me == 0) tv.go("next", -1, t); else if (me == 1) tv.put(cache, "p", false, i % 3, 3, "", "", p[1], t); else if (me == 2) { byte[] b = tv.read(tv.at()); fine[0] &= b == null || ShowRule.size(b) != null; } else if (i % 50 == 0) tv.end(); } } catch (RuntimeException e) { fine[0] = false; } }); all[k].start(); }
        for (Thread x : all) x.join();
        tv.end();
        check("the remote, the phone, the page and the end at once: never half a photo, never a fall", fine[0] && cache.list().length == 0, "");
        cache.delete();
    }

    static String wait(ShowRule.State s, int got, String who, int n) { s.got = got; return ShowRule.piece(s, who, n, s.total); }

    static int at(ShowRule.State s, int at, String op, int n, long now) { s.at = at; return ShowRule.after(s, op, n, now); }
}
