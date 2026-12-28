package sa.urtv.screensaver;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The supporter card (docs/SUPPORT.md): the rules without Android. The TV makes a random number for one payment and a random name for itself, both for this alone; the site says «paid» with
 * a signature over that name, checked here. No buyer's name, phone or card ever comes to the TV. While SITE is empty nothing of it is shown and nothing is asked of the network.
 */
final class Support {
    private Support() { }

    /** the site («https://urtv.tv») and its public key (hex of the X.509 form); empty: the whole feature is not there. Both are filled only when it goes online. */
    static final String SITE = "https://urtv.tv", KEY = "3059301306072a8648ce3d020106082a8648ce3d03010703420004347b936d2cb3249adabd8e56210beb80ac1a280c7a6676809b804a255a549b8643fea2443eb428aaab7fe03a10e8a093068a1592de1953b4ec484452c1e1d89e";
    static boolean on() { return !SITE.isEmpty() && !KEY.isEmpty(); }

    /** how often and how long the page asks whether the payment came: only while it is on the screen */
    static final long ASK_MS = 3000, ASK_FOR_MS = 15 * 60_000;

    /** the owner, 27 Dec 2026: after the fifth finished game the TV asks kindly, and after every five more, until the person supports */
    static final int GAMES = 5;
    static final long SAME_GAME_MS = 20_000;
    /** the games since the last ask, one more: a second fanfare within twenty seconds is the same game */
    static int games(int before, long last, long now) { return now - last >= 0 && now - last < SAME_GAME_MS ? before : Math.min(before + 1, GAMES); }
    static boolean due(int games) { return games >= GAMES; }

    static String random() { byte[] b = new byte[16]; new SecureRandom().nextBytes(b); return String.format(java.util.Locale.ROOT, "%032x", new BigInteger(1, b)); }
    /** what the phone opens: the number after the # is read by the page in the phone */
    static String link(String number) { return SITE + "/support#" + number; }
    static String claim() { return SITE + "/support/claim"; }
    /** the question itself goes in a header, never in the address: addresses are written into logs */
    static java.util.Map<String, String> ask(String number, String code, String tv) { return java.util.Collections.singletonMap("X-Urtv-Ask", (number != null ? "n=" + number : "c=" + clean(code)) + "&tv=" + tv); }
    /** a typed code: its eight letters and digits, or "" */
    static String clean(String code) { String c = code == null ? "" : code.toUpperCase(java.util.Locale.ROOT).replaceAll("[^0-9A-Z]", ""); return c.length() == 8 ? c : ""; }

    /** the site's answer: the code when it says yes and the signature is for this TV, else null */
    static String paid(String json, String tv, String key) {
        String code = field(json, "code", "[2-9A-Z]{4}-[2-9A-Z]{4}"), sign = field(json, "sign", "[0-9a-f]{128}");
        return code != null && sign != null && signed(sign, tv, key) ? code : null;
    }
    /** why not: «wait», «code», «full», «off», or "" */
    static String why(String json) { String e = field(json, "e", "[a-z]{1,10}"); return e == null ? "" : e; }
    private static String field(String json, String name, String form) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"(" + form + ")\"").matcher(json == null ? "" : json);
        return m.find() ? m.group(1) : null;
    }

    static boolean signed(String sign, String tv, String key) {
        try {
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(bytes(key))));
            s.update(("urtv supporter " + tv).getBytes(StandardCharsets.UTF_8));
            return s.verify(der(bytes(sign)));
        } catch (GeneralSecurityException | RuntimeException e) { return false; }
    }
    /** the web writes a signature as two numbers side by side, Java reads them in an envelope */
    private static byte[] der(byte[] rs) {
        byte[] r = new BigInteger(1, java.util.Arrays.copyOfRange(rs, 0, 32)).toByteArray(), s = new BigInteger(1, java.util.Arrays.copyOfRange(rs, 32, 64)).toByteArray(), d = new byte[6 + r.length + s.length];
        d[0] = 0x30; d[1] = (byte) (4 + r.length + s.length); d[2] = 2; d[3] = (byte) r.length; System.arraycopy(r, 0, d, 4, r.length);
        d[4 + r.length] = 2; d[5 + r.length] = (byte) s.length; System.arraycopy(s, 0, d, 6 + r.length, s.length);
        return d;
    }
    private static byte[] bytes(String hex) { byte[] b = new byte[hex.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16); return b; }
}
