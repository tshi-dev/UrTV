package sa.urtv.home;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * 4.4 «دعاء الوسيلة» on the home (off by default; an idea from issue #68): for a few minutes after the adhan its dua is on the reminder's card
 * (ReminderCard.dua). The words are the app's own hadith's (al-Bukhari 614), cut out of assets/shared/hadith.json by src/build.py into web/dua.json,
 * never typed. The same times as the screensaver's page (template.html duaCurrent): right after this TV's adhan ends, or AFTER past the prayer when
 * none played. The card is a view of the home itself, so it is never over another app.
 */
final class DuaAfter {
    static final long AFTER = 4 * 60_000L, STAY = 5 * 60_000L;
    /** the prayers' numbers (PrayerTimes) in the order of due()'s times */
    static final int[] IDS = {0, 2, 3, 4, 5};

    private static int live = -1, ended = -1;   // the adhan that plays now, and the last one that ended here
    private static long endedAt;
    private static String text;
    private static int number;

    private DuaAfter() { }

    /** each time the home hears about the player: the prayer whose adhan plays, -1 for none */
    static void heard(int prayer, long now) {
        if (live >= 0 && prayer < 0) { ended = live; endedAt = now; }
        live = prayer;
    }

    /** the prayer whose dua shows now, -1 for none. hide: the prayers that do not show on the screen (PrayerScreen's mask) */
    static int due(long now, long[] at, int hide) { return due(now, at, hide, live, ended, endedAt); }

    static int due(long now, long[] at, int hide, int live, int ended, long endedAt) {
        if (live >= 0) return -1;
        for (int i = 0; i < IDS.length && i < at.length; i++) {
            long from = ended == IDS[i] && now - endedAt < 3600_000L ? Math.max(at[i], endedAt) : at[i] + AFTER;
            if (now >= from && now < from + STAY) return (hide >> IDS[i] & 1) != 0 ? -1 : IDS[i];
        }
        return -1;
    }

    /** the dua's words, "" when the file is not there (an app built without the page): no card then */
    static synchronized String text(Context c) {
        if (text != null) return text;
        text = "";
        try (InputStream in = c.getAssets().open("web/dua.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            org.json.JSONObject o = new org.json.JSONObject(b.toString("UTF-8"));
            number = o.getInt("number");
            text = o.getString("text");
        } catch (Exception ignored) { }
        return text;
    }

    static String source() { return S.t("رواه البخاري، %s", Digits.of(String.valueOf(number))); }
}
