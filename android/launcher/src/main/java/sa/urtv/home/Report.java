package sa.urtv.home;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * «أرسل تقرير» of the settings: a very short problem report as a link to docs/share/ (the page optimize/share.sh's QR code opens: the report
 * travels after the #, and reaches the author only when the owner presses «أرسل» there). Every line is one of share.py's fields (its
 * ALLOWED_LINE; tests/settings_report_test.py checks them against share.py itself): the apps' versions and the TV's Android and WebView, nothing
 * else (no city, name, address, network or serial is ever read here). The words of the screen are here too, in one place. No Android in it.
 * (work/safe-mode's SafeReport is the same kind of link for the safe mode; the two can become one when it is merged.)
 */
public final class Report {
    private Report() { }

    /** optimize/share.py's PAGE */
    public static final String PAGE = "https://tshi-dev.github.io/UrTV/share/";
    /** the longest link phone.QrCode.encodeLarge holds (version 40, level L, byte mode), as share.py's segno */
    public static final int MAX_BYTES = 2953;

    public static final String TITLE = S.n("أرسل تقرير");
    public static final String HOW = S.n("امسح الرمز بكاميرا الجوال، واكتب المشكلة بكلماتك في الصفحة اللي تفتح. وما يوصلنا شي إلا إذا ضغطت أرسل.");
    public static final String WHAT = S.n("وش في التقرير؟");
    public static final String CHOICES = S.n("رجوع للاختيارات");
    /** the two ways, one line each: a report comes to us, GitHub is for what others can help with */
    public static final String OURS = S.n("بلاغك يوصل لخدمتنا، وما يحتاج حساب.");
    public static final String OPEN = S.n("عندك فكرة أو عطل يقدر غيرك يساعد فيه؟ مكانه GitHub، في صفحة tshi-dev/UrTV.");
    public static final String BACK = S.n("رجوع للإعدادات");

    /** The report's lines: the apps' versions, the TV's Android and its WebView. */
    public static List<String> lines(String home, String saver, String release, int sdk, String webView) {
        List<String> l = new ArrayList<>();
        l.add("UrTV problem report, settings");
        l.add("Versions: home " + safe(home) + ", screensaver " + safe(saver));
        l.add("Device: Android " + safe(release) + ", API " + sdk);
        l.add("WebView: " + safe(webView, 64));   // 4.3.5: «package-build», longer than the other values
        return l;
    }

    /** what the report is about, one pick from a short list (slug in the report, the words on the screen): the person need not type */
    public static final String[][] TOPICS = {
        {"home", S.n("الشاشة الرئيسية")}, {"saver", S.n("شاشة التوقف")}, {"prayer", S.n("الصلاة والأذان")}, {"matches", S.n("المباريات")},
        {"sound", S.n("الصوت")}, {"phone", S.n("التحكم من الجوال")}, {"other", S.n("شي ثاني")}};
    public static final String ABOUT = S.n("وش المشكلة؟ اختر وحدة:");

    /**
     * The same with what it is about and the screen's state: «Extras: about=…», «Home: look=…, appearance=…, layout=…» and, when the home's own log has
     * them, «Extras: errors=…» (exception class names only, at most five). Each line starts with a field share.py allows; nothing but letters, digits, dots
     * and dashes goes in (no address, network name or text of a log line).
     */
    public static List<String> lines(String home, String saver, String release, int sdk, String webView, String topic, String look, String appearance, String layout, List<String> errors) {
        return lines(home, saver, release, sdk, webView, topic, look, appearance, layout, null, errors);
    }

    /** 4.4 beta 3: with «الوضع الخفيف»'s automatic state on the Home line («lite=auto-on-t2-s0-o1», LiteAuto.report); null leaves it out */
    public static List<String> lines(String home, String saver, String release, int sdk, String webView, String topic, String look, String appearance, String layout, String lite, List<String> errors) {
        List<String> l = lines(home, saver, release, sdk, webView);
        l.add("Extras: about=" + safe(topic));
        l.add("Home: look=" + safe(look) + ", appearance=" + safe(appearance) + ", layout=" + safe(layout) + (lite == null ? "" : ", lite=" + safe(lite)));
        if (errors != null && !errors.isEmpty()) {
            StringBuilder e = new StringBuilder("Extras: errors=");
            int n = 0;
            for (String x : errors) { if (n >= 5) break; e.append(n++ > 0 ? "," : "").append(name(x)); }
            l.add(e.toString());
        }
        return l;
    }

    /**
     * 4.3.3: the line that tells the nightly analysis which channel the TV was on: «channel: beta», «channel: latest» (or next, the tester's), right after
     * «Versions:». Any other word is the latest. share.py's ALLOWED_LINE has the same three words.
     */
    public static List<String> withChannel(List<String> lines, String channel) {
        List<String> l = new ArrayList<>(lines);
        String c = "beta".equals(channel) || "next".equals(channel) ? channel : "latest";
        int at = 0;
        for (int i = 0; i < l.size(); i++) if (l.get(i).startsWith("Versions:")) at = i + 1;
        l.add(at, "channel: " + c);
        return l;
    }

    /** R-1365: how the last speed test went, when it did not go well at once («no-name.ok», «answer-403.cut»: SpeedTest.how, fixed words), before the long lines a full code would drop */
    public static List<String> withSpeed(List<String> lines, String how) {
        List<String> l = new ArrayList<>(lines);
        if (how != null && !how.isEmpty() && !"ok".equals(how)) l.add(Math.min(4, l.size()), "Extras: speed=" + safe(how, 40));
        return l;
    }

    /** The link for the QR code, or null when not even the first two lines fit. */
    public static String url(List<String> lines) {
        List<String> l = new ArrayList<>(lines);
        while (l.size() >= 2) {
            String u = PAGE + "#" + quote(String.join("\n", l) + "\n");
            if (u.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES) return u;
            l.remove(l.size() - 1);
        }
        return null;
    }

    /** R-982: the side of a code of so many squares in this room: each square the same whole number of pixels, with no idle white round it (it filled 60 % of its place on a 720 lines TV) */
    static int side(int squares, int room) {
        int n = squares + 8;   // the four empty squares a code needs on each side
        return room >= n ? room / n * n : room;
    }

    /** Python's urllib.parse.quote(text): UTF-8, everything but letters, digits, _ . - ~ and / as %XX (upper case). */
    public static String quote(String text) {
        StringBuilder b = new StringBuilder();
        for (byte x : text.getBytes(StandardCharsets.UTF_8)) {
            int c = x & 0xff;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '-' || c == '~' || c == '/') b.append((char) c);
            else b.append('%').append(String.format(Locale.ROOT, "%02X", c));
        }
        return b.toString();
    }

    /** a class name: letters, digits, dots and underscores, at most 64 */
    public static String name(String s) {
        if (s == null) return "?";
        String t = s.replaceAll("[^A-Za-z0-9._]", "");
        return t.isEmpty() ? "?" : t.length() > 64 ? t.substring(t.length() - 64) : t;
    }

    /** a version or release word: letters, digits, dots and dashes only, at most 24 ("?" for none) */
    static String safe(String s) { return safe(s, 24); }

    static String safe(String s, int max) {
        if (s == null) return "?";
        String t = s.replaceAll("[^A-Za-z0-9.-]", "");
        return t.isEmpty() ? "?" : t.length() > max ? t.substring(0, max) : t;
    }
}
