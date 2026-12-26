package sa.urtv.screensaver;

/** The games' page between two games (GameShelf, no Android): what each picture does at each moment after a press, and that a press in the middle of a move starts from there. */
public class GameShelfTest {
    static int failed;
    static void check(String what, boolean ok, String extra) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + extra)); if (!ok) failed++; }
    static boolean near(float a, float b) { return Math.abs(a - b) < .01f; }
    /** couch-tv's curve, cubic-bezier(.2,.8,.2,1), as Motion.ease() gives it on the TV */
    static float ease(float t) {
        float lo = 0, hi = 1;
        for (int i = 0; i < 30; i++) { float m = (lo + hi) / 2, x = 3 * (1 - m) * (1 - m) * m * .2f + 3 * (1 - m) * m * m * .2f + m * m * m; if (x < t) lo = m; else hi = m; }
        float m = (lo + hi) / 2; return 3 * (1 - m) * (1 - m) * m * .8f + 3 * (1 - m) * m * m + m * m * m;
    }
    static int first(int sel, int n) { return Math.max(0, Math.min(sel - 2, n - 5)); }
    static final int N = 22;
    static GameShelf at(int sel) { GameShelf s = new GameShelf(GameShelfTest::ease); s.put(N, sel, first(sel, N)); return s; }
    static float gap(GameShelf s, int i) { return s.middle(i + 1) - 160 * s.scale(i + 1) - s.middle(i) - 160 * s.scale(i); }

    public static void main(String[] a) {
        GameShelf s = at(6);
        check("at rest the row stands as it always did: the first whole card 96 from the edge, 344 from card to card, the one in focus 352 wide and the ones after it 32 further", near(s.middle(4), 96 + 160) && near(s.middle(5), 440 + 160) && near(s.middle(6), 784 + 176) && near(s.middle(7), 1160 + 160) && near(s.scale(6), 1.1f) && near(s.scale(7), 1), s.middle(4) + " " + s.middle(6) + " " + s.middle(7));

        check("a press on a scene that stands: the scene crosses", s.aim(7, first(7, N), 1), "");
        s.at(0);
        check("in the frame of the press nothing has jumped: every card, the old scene whole, the new one not seen", near(s.middle(6), 960) && near(s.scale(6), 1.1f) && near(s.out(), 1) && near(s.in(), 0) && near(s.shade(), 0), s.middle(6) + " " + s.out());
        StringBuilder line = new StringBuilder(); float was = 9999, grown = 0, seen = 0; boolean one = true, gaps = true, read = true;
        for (int ms = 0; ms <= 260; ms += 10) {
            s.at(ms); float x = s.middle(7); one &= x <= was + .01f && s.grown(7) >= grown - .001f && s.in() >= seen - .001f; was = x; grown = s.grown(7); seen = s.in();
            for (int i = 3; i < 10; i++) gaps &= Math.abs(gap(s, i) - 24) < .05f;
            read &= Math.min(s.in(), s.out()) < .15f;
            if (ms == 0 || ms == 60 || ms == 120 || ms == 200 || ms == 260) line.append(String.format(java.util.Locale.ROOT, "%n     %3d ms: chosen card at %.0f, size x%.3f, ring %.2f, old scene %.2f, new scene %.2f %+.0f px, ground %.2f", ms, s.middle(7), s.scale(7), s.ring(7), s.out(), s.in(), s.inSlide(), s.shade()));
        }
        System.out.println("     one press:" + line);
        check("the row, the growth and the new scene go one way to their place, never back", one, "");
        check("two cards are 24 apart at every moment of the move", gaps, "");
        check("two titles are never read one over the other", read, "");
        check("after 260 ms all is exactly in its place", near(s.middle(7), 960) && near(s.scale(7), 1.1f) && near(s.scale(6), 1) && near(s.in(), 1) && near(s.inSlide(), 0) && near(s.out(), 0) && near(s.shade(), 1), s.middle(7) + "");
        s = at(6); s.aim(7, 5, 1); s.at(60);
        check("the choice is seen at once: 60 ms after the press the ring is whole on the new card and gone from the old one, and the row is more than half way", near(s.ring(7), 1) && near(s.ring(6), 0) && s.middle(7) < 960 + 344 / 2f, s.ring(7) + " " + s.middle(7));

        // presses in the middle of a move
        float jump = 0, dark = 1; boolean seenAlways = true; s = at(3);
        for (int press = 0; press < 14; press++) {
            int sel = 4 + press; float[] before = new float[N]; for (int i = 0; i < N; i++) before[i] = s.middle(i) + 1000 * s.scale(i) + 1000 * s.ring(i);
            float in = s.in(), out = s.out(); boolean cross = s.aim(sel, first(sel, N), 1); s.at(0);
            for (int i = 0; i < N; i++) jump = Math.max(jump, Math.abs(before[i] - s.middle(i) - 1000 * s.scale(i) - 1000 * s.ring(i)));
            jump = Math.max(jump, cross ? Math.abs(s.out() - in) : Math.abs(s.in() - in) + Math.abs(s.out() - out));
            s.at(50); float edge = s.middle(sel) + 160 * s.scale(sel); seenAlways &= edge < 1920; if (press > 2) dark = Math.min(dark, s.in() + s.out());
        }
        check("a held key (a press every 50 ms): no card, ring or scene jumps at a press; each goes on from where it is", jump < .05f, jump + "");
        check("a held key: the chosen card is whole on the page all the time", seenAlways, "");
        check("a held key: the big scene is never left empty", dark > .05f, dark + "");
        s.at(260); check("the last press is where it ends, 260 ms after it, however many came before", near(s.middle(17), 960) && near(s.scale(17), 1.1f) && near(s.in(), 1), s.middle(17) + "");
        s = at(8); s.aim(9, 7, 1); s.at(80); float x = s.middle(9); s.aim(8, 6, -1); s.at(0);
        check("a press back in the middle turns round where it is", near(s.middle(9), x), s.middle(9) + " " + x); s.at(260); check("and ends where it began", near(s.middle(8), 960) && near(s.scale(9), 1), "");
        check("the cards kept are the ones seen now or at the end, and no more than nine", s.high() - s.low() + 1 <= 9 && s.low() <= 5 && s.high() >= 11, s.low() + " " + s.high());
        System.out.println(failed == 0 ? "ok" : "failed"); System.exit(failed == 0 ? 0 : 1);
    }
}
