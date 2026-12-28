package sa.urtv.home;

import android.content.Context;
import android.os.Build;

import java.util.LinkedHashMap;
import java.util.Map;

/** «وقت المشاهدة» for the phone's small page: how it stands, and the same choices as the sheet. The page's own protection (a paired phone, and the family PIN for every change) is PhoneApi's. */
public final class WatchPhone {
    private WatchPhone() { }

    /** on the phone page's server thread (the add-on is asked now) */
    public static Map<String, Object> state(Context c) {
        Map<String, Object> m = new LinkedHashMap<>();
        long left = WatchTime.left(c);
        m.put("left", left == 0 ? 0L : Math.max(1L, left / 1000));
        m.put("ends", left == 0 ? "" : WatchWords.clock(System.currentTimeMillis() + left));
        m.put("kids", WatchTime.kids(c));
        m.put("over", WatchTime.over(c));
        m.put("pin", Parental.state(c).pinSet);
        m.put("off", Build.VERSION.SDK_INT >= 28 && PhoneApps.keysEverywhere()   /* the add-on, asked now */);
        KidsDay.Day d = WatchTime.day(c);
        int day = WatchTime.dayLeft(c);
        m.put("day", (long) day);
        m.put("begin", d.press && !d.started && day > 0);
        TurnRule.State t = WatchTime.turn(c);   // «دور مين؟»: whose turn, only while they take turns, and never with guests in the house
        boolean turns = t.on && !Guests.on(c);
        m.put("turn", turns ? TurnRule.on(t).name : "");
        m.put("after", turns ? TurnRule.after(t).name : "");
        return m;
    }

    /** today's time of the children, where it waits for a parent to start it */
    public static String day(Context c) {
        if (WatchTime.dayLeft(c) <= 0) return "no_day";
        WatchTime.startDay(c);
        return "ok";
    }

    /** "ok", or a fixed word its page explains */
    public static String start(Context c, int minutes, boolean kids) {
        if (kids && !Parental.state(c).pinSet) return "no_pin";
        WatchTime.start(c, minutes, kids);
        return "ok";
    }

    public static String until(Context c, int at, boolean kids) {
        if (kids && !Parental.state(c).pinSet) return "no_pin";
        WatchTime.startUntil(c, at, kids);
        return "ok";
    }

    public static String more(Context c, int minutes) {
        if (WatchTime.left(c) == 0 && !WatchTime.over(c)) return "not_running";   // it ended while the page was open
        WatchTime.more(c, minutes);
        return "ok";
    }

    public static String stop(Context c) { WatchTime.stop(c); return "ok"; }
}
