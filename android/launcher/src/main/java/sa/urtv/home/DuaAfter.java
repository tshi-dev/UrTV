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
    static final long AFTER = 4 * 60_000L, STAY = 5 * 60_000L, EARLY = 10 * 60_000L;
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

    /**
     * The dua that shows now as its id, null for none. at: the five of today, then last night's Isha (0: not asked for): one just before midnight has its
     * adhan's end, or the minutes after it, in the new day. hide: the prayers that do not show on the screen (PrayerScreen's mask)
     */
    static String due(long now, long[] at, int hide) { return due(now, at, hide, live, ended, endedAt); }

    static String due(long now, long[] at, int hide, int live, int ended, long endedAt) {
        if (live >= 0) return null;
        for (int i = 0; i < at.length; i++) {
            if (at[i] <= 0) continue;
            int p = IDS[Math.min(i, 4)];
            boolean here = ended == p && now - endedAt < 3600_000L && endedAt > at[i] - EARLY;   // this TV's adhan of this very prayer, not one tried hours before it
            long from = here ? Math.max(at[i], endedAt) : at[i] + AFTER;
            if (now >= from && now < from + STAY) return (hide >> p & 1) != 0 ? null : id(p, at[i]);
        }
        return null;
    }

    /** a prayer of a day by its own moment, so midnight does not make another of it */
    static String id(int prayer, long at) { return prayer + "@" + at; }

    static int prayer(String id) { return Integer.parseInt(id.substring(0, id.indexOf('@'))); }

    /** the same prayer of the same day: its moment may move by minutes between two readings (the correction that comes from the network) */
    static boolean same(String a, String b) {
        if (a == null || b == null) return false;
        try { return prayer(a) == prayer(b) && Math.abs(Long.parseLong(a.substring(a.indexOf('@') + 1)) - Long.parseLong(b.substring(b.indexOf('@') + 1))) < 12 * 3600_000L; }
        catch (RuntimeException e) { return false; }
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
