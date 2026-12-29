package sa.urtv.home;

import android.content.Context;
import android.graphics.Typeface;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Our own letters, Thmanyah, for every word on the TV (R-1368). The two small apps, the add-on and the rescue, carry no font of their own and are built with this file
 * copied in: they read it from the home, or from the screensaver. The TV's own font is only the last way out, when neither app is there (the rescue is for that day too).
 */
public final class OurFace {
    private OurFace() { }

    public static final String REGULAR = "Thmanyah-Regular", MEDIUM = "Thmanyah-Medium", TITLE = "ThmanyahDisplay-Bold";
    private static final String[] APPS = {"sa.urtv.home", "sa.urtv.screensaver"};
    private static final Map<String, Typeface> KEPT = new ConcurrentHashMap<>();

    public static Typeface of(Context c, String name) {
        Typeface t = KEPT.get(name);
        if (t == null) t = read(c, name);
        for (int i = 0; t == null && i < APPS.length; i++) {
            if (APPS[i].equals(c.getPackageName())) continue;
            try { t = read(c.createPackageContext(APPS[i], 0), name); } catch (Exception e) { t = null; }   // that app is not on this TV
        }
        if (t == null) return REGULAR.equals(name) ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD;   // not kept: an app that was being updated has the font a moment later
        KEPT.put(name, t);
        return t;
    }

    private static Typeface read(Context c, String name) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/" + name + ".otf"); } catch (RuntimeException e) { return null; }
    }
}
