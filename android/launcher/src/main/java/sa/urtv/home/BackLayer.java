package sa.urtv.home;

import android.app.ActivityManager;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.os.Handler;
import android.view.View;

/**
 * The home's backdrop (the photo, «كنبة»'s clock, the dimming, the shades) as ONE ready picture in the graphics chip, so a frame of the tray's move costs one
 * copy of it and not all of them again. A TV with room keeps it always (step 58). R-775: a TV of the MID tier (2000 to 2600 MB, Ram) had none at all, since
 * a return to the home was black once: on the owner's TV (a TCL, Mali-G52) one picture of «كنبة» cost the chip 23 to 26 ms of the 16.7 there are, and the
 * tray's move was not smooth. It has the ready picture now only while the home is in front and quiet: AFTER_MS after it came, so the first pictures of a
 * return are drawn as before, and it is let go (8 MB) as soon as the home is left or the TV runs short of memory. The LOW tier and Android's own low-RAM TVs: none, as before.
 */
final class BackLayer {
    static final int NEVER = 0, FRONT = 1, ALWAYS = 2;
    static final long AFTER_MS = 1500;

    private final View back;
    private final Handler h;
    private final int mode;
    private final Runnable on = () -> put(true);
    private boolean refused;   // the TV ran short of memory with the home in front: none until the home is made again

    BackLayer(Context c, View back, Handler h) {
        this.back = back;
        this.h = h;
        mode = mode(DebugFlags.on(c, "nobackdrop") || ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).isLowRamDevice(), Ram.tier(c));
        if (mode == ALWAYS) put(true);
    }

    /** {@code none}: a low-RAM TV, or a tester's switch */
    static int mode(boolean none, int tier) { return none || tier == Ram.LOW ? NEVER : tier == Ram.MID ? FRONT : ALWAYS; }

    /** the home came to the front */
    void came() {
        if (mode != FRONT || refused) return;
        h.removeCallbacks(on);
        h.postDelayed(on, AFTER_MS);
    }

    /** the home is not on the screen any more */
    void left() {
        if (mode != FRONT) return;
        h.removeCallbacks(on);
        put(false);
    }

    /** the system asks for memory (onTrimMemory); behind another app {@link #left} has let it go already */
    void trim(int level) {
        if (mode != FRONT || level < ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return;
        refused = true;
        left();
    }

    private void put(boolean ready) {
        int t = ready ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (back.getLayerType() != t) back.setLayerType(t, null);
    }
}
