package sa.urtv.home;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/** «الوضع البسيط»'s lines beside the next prayer: the weather as the greeting knows it, the followed teams' next match as the screensaver app tells it (its NextMatch: one source, asked at most every 30 minutes). */
final class SimpleLines {
    private SimpleLines() { }

    private static final Uri MATCH = Uri.parse("content://sa.urtv.screensaver.config/nextmatch");

    /** {the temperature, a short word, the city} (Greeting.now) as «١٤° صافي»; null when it is not known */
    static String weather(String[] now) { return now == null ? null : now[1] == null || now[1].isEmpty() ? now[0] : now[0] + " " + now[1]; }

    /** what goes on after the day: « · الفجر ٥:١١ · ١٤° صافي», each only when it is there */
    static String after(String prayer, String weather) {
        return (prayer == null || prayer.isEmpty() ? "" : S.sep() + prayer) + (weather == null || weather.isEmpty() ? "" : S.sep() + weather);
    }

    /** the next match of the person's teams in one line; null: no team, none coming, or not known yet. A query to the other app: off the UI thread */
    static String match(Context c) {
        try (Cursor q = c.getContentResolver().query(MATCH, null, null, null, null)) {
            return q != null && q.moveToFirst() && !q.isNull(0) ? q.getString(0) : null;
        } catch (RuntimeException e) { return null; }   // an older screensaver, or it does not answer: the line stays away
    }
}
