package sa.urtv.home.tilawah;

import android.app.Activity;
import android.content.Context;
import android.util.Log;

/**
 * What a page of ours shows of the screensaver's settings (the place) and of the person's files is read here, on a thread: the page is drawn at once from what was known (Place.seen,
 * AudioStore.seen) and made again only when that was not right any more. The remote never waits for another app or for the disk (R-1624 to R-1626).
 */
final class Fresh {
    private Fresh() { }

    /** {@code again} runs on the screen's thread, when something changed and the screen is still there */
    static void look(final Activity a, final Runnable again) {
        final Context app = a.getApplicationContext();
        final String was = known(app);   // as the page was just drawn
        new Thread(() -> {
            try {
                Place.get(app);
                AudioStore.look(app);
                if (known(app).equals(was)) return;
            } catch (RuntimeException e) {
                Log.w("Listening", "a page's facts: " + e.getClass().getSimpleName());
                return;
            }
            a.runOnUiThread(() -> { if (!a.isFinishing() && !a.isDestroyed()) again.run(); });
        }, "tilawah-look").start();
    }

    private static String known(Context c) { return Place.seen(c).identity() + "|" + AudioStore.seen(c).size(); }
}
