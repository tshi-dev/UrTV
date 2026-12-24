package sa.urtv.home;

import android.content.Context;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * 4.5 «صباح المدرسة» for the screensaver's page (tilawah.NowPlayingProvider ".../school", the same key only): the same page as the home's (SchoolRule), once a minute in its minutes. The page
 * says which day and minute it is in the city and its own weather; the answer has what it draws. On the provider's own thread, never the UI's.
 */
public final class SchoolNow {
    private SchoolNow() { }

    /** nothing now is asked again after so many minutes, for a change made meanwhile */
    private static final int MOST = 10;

    /** the switch alone, for the screensaver's copy of it: the guests' mask takes the word out of the page's address by itself */
    public static boolean on(Context c) { return School.on(c); }

    /** {"wait": minutes} when there is no page now; else {left, leave, what, whose, day, take, off, kids}: the minutes left (0: they leave), the word of the day, what to take, whether the TV can be turned off */
    public static String words(Context c, Uri asked) {
        try {
            JSONObject o = new JSONObject();
            long day = number(asked, "day", 20_000, 60_000);
            int minute = (int) number(asked, "min", 0, 1439);
            int[] hijri = {(int) number(asked, "hy", 1400, 1600), (int) number(asked, "hm", 1, 12), (int) number(asked, "hd", 1, 30)};
            SchoolRule.Plan p = School.plan(c);
            if (!on(c) || Guests.on(c) || (day + 1) * 86_400_000L < IftarPlan.CLOCK_FLOOR) return o.put("wait", MOST).toString();
            School.load(c);
            SchoolRule.Now n = SchoolRule.day(p, day, hijri, School.breaks()) == SchoolRule.SCHOOL ? SchoolRule.now(p, day, minute, hijri[1] == IftarPlan.RAMADAN) : null;
            if (n == null) {
                int wait = SchoolRule.day(p, day, hijri, School.breaks()) == SchoolRule.SCHOOL ? SchoolRule.wait(p, day, minute, hijri[1] == IftarPlan.RAMADAN, MOST) : MOST;
                return o.put("wait", Math.max(1, wait)).toString();
            }
            String[] w = SchoolRule.word(p.words[SchoolRule.weekday(day)]);
            String temp = asked.getQueryParameter("temp"), code = asked.getQueryParameter("code");
            if (temp != null && code != null) o.put("take", SchoolRule.take(Double.parseDouble(temp), Integer.parseInt(code)));
            Extras.enabledNow();   // a process that was just started for this question has not asked the add-on yet
            return o.put("left", n.left).put("leave", n.leave).put("what", S.tv(w[0])).put("whose", w[1].isEmpty() ? S.tv(CountdownActivity.DAYS[SchoolRule.weekday(day)]) : w[1])
                    .put("off", WatchTime.turnsOff()).put("kids", KidsNow.on(c)).toString();
        } catch (JSONException | RuntimeException e) {
            return "{\"wait\":" + MOST + "}";   // a question we do not know: no page
        }
    }

    private static long number(Uri u, String key, long least, long most) {
        long v = Long.parseLong(u.getQueryParameter(key));
        if (v < least || v > most) throw new IllegalArgumentException(key);
        return v;
    }

    /** a press on the screensaver's page: "gone" with the time they left at (its page closes, the TV turns off where it can), "today", "never" */
    public static void press(Context c, String what, long day, int leave) {
        if (!on(c) || Guests.on(c) || day < 20_000 || day > 60_000) return;
        if ("today".equals(what)) School.shut(c, day, SchoolRule.ALL_DAY);
        else if ("never".equals(what)) { if (!KidsNow.on(c)) School.never(c); }
        else if ("gone".equals(what)) {
            School.shut(c, day, Math.max(0, Math.min(SchoolRule.ALL_DAY, leave)));
            if (WatchTime.turnsOff()) SleepTimer.turnOff(c);   // else the page is gone and the screensaver stays: nothing here says that the TV turns off
        }
    }
}
