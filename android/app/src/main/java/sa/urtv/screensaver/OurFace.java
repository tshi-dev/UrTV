package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Typeface;

/** Our own letters from the app's assets, for a view that has no font of its own at hand (R-1368); the TV's when the file cannot be read. Nothing else in here: it needs no resource and no other class. */
final class OurFace {
    private OurFace() {}

    private static final java.util.Map<String, Typeface> KEPT = new java.util.HashMap<>();   // the UI thread's only

    static Typeface of(Context c, String name) {
        Typeface f = KEPT.get(name);
        if (f == null) {
            try { f = Typeface.createFromAsset(c.getAssets(), "fonts/" + name + ".otf"); } catch (RuntimeException e) { f = Typeface.DEFAULT; }
            KEPT.put(name, f);
        }
        return f;
    }
}
