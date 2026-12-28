package sa.urtv.screensaver;

import java.security.GeneralSecurityException;
import java.nio.ByteBuffer;

public final class HomeRoundTest {
    private static int checks;
    static void check(boolean v) { if (!v) throw new AssertionError("check " + (checks + 1)); checks++; }
    public static void main(String[] args) throws Exception {
        HomeRound r = new HomeRound();
        r.begin(1000, 2);
        r.press(0, 0, 2, 250, 1250);
        check(!r.judge(1649));
        r.press(1, 0, 2, 200, 1649);
        check(r.judge(1649) && r.first == 0 && r.second == 1);
        check(!r.judge(1700));
        r.begin(0, 2);
        r.press(0, 0, 2, 800, 800);
        r.press(1, 0, 2, 0, 1201);
        check(r.judge(1201) && r.first == 1);
        r.begin(0, 2);
        r.press(1, 0, 2, 0, 1900);
        r.press(0, 0, 2, 1200, 1901);
        check(r.judge(1901) && r.first == 2);
        r.begin(0, 2);
        r.press(0, 0, 0, 10, 10);
        r.press(0, 0, 2, 11, 11);
        r.press(1, 1, 2, 15, 15);
        check(!r.judge(20_399));
        check(r.judge(20_400) && r.winner == 0);
        r.begin(0, 1);
        r.press(0, 0, 1, 42, 42);
        r.press(1, 0, 1, 42, 110);
        check(r.judge(111) && r.first == 3 && r.second == 2);
        byte[] invite = HomeWire.invite();
        for (int k = 0; k < 20; k++) {
            byte[] raw = HomeWire.invite();
            check(java.util.Arrays.equals(raw, HomeWire.parse(RelayLink.b64(raw, "-_"))));
        }
        check(HomeWire.parse("bad") == null && HomeWire.parse("abcdefghijklmnopqrstuv") == null);
        HomeWire a = new HomeWire(invite), b = new HomeWire(invite);
        check(a.agree(b.hello(), true) == b.agree(a.hello(), false));
        byte[] frame = a.seal(2, 1, 3, 450);
        ByteBuffer m = b.open(frame);
        check(m.get() == 2 && m.get() == 1 && m.get() == 3 && m.getInt() == 450);
        try { b.open(frame); throw new AssertionError(); } catch (GeneralSecurityException ok) { checks++; }
        frame = b.seal(1, 0, 0, 0); frame[0] ^= 1;
        try { a.open(frame); throw new AssertionError(); } catch (GeneralSecurityException ok) { checks++; }
        a = new HomeWire(invite); b = new HomeWire(HomeWire.invite());
        a.agree(b.hello(), true); b.agree(a.hello(), false);
        try { b.open(a.seal(1, 0, 0, 0)); throw new AssertionError(); } catch (GeneralSecurityException ok) { checks++; }
        System.out.println("PASS " + checks + " two-home timing and private wire checks");
    }
}
