package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * 4.4 «صور ليلية»: which of the person's own photos (Own) are dark themselves. Each is measured once, small, off the UI thread, and the answer is kept by the
 * file's size and time (a photo that moves up the list keeps both). A photo not measured yet counts as bright until it is.
 */
final class OwnDark {
    private OwnDark() { }

    private static SharedPreferences kept(Context c) { return c.getSharedPreferences("own_dark", Context.MODE_PRIVATE); }

    private static String key(File f) { return f.length() + ":" + f.lastModified(); }

    /** the dark ones' numbers as known now, "1,4"; nothing is measured (the UI thread may ask) */
    static String known(Context c) {
        Map<String, ?> k = kept(c).getAll();
        StringBuilder b = new StringBuilder();
        for (int n = 1, all = Own.count(c); n <= all; n++) if (Boolean.TRUE.equals(k.get(key(Own.file(c, n))))) b.append(b.length() > 0 ? "," : "").append(n);
        return b.toString();
    }

    private static boolean complete(Context c) {
        Map<String, ?> k = kept(c).getAll();
        for (int n = 1, all = Own.count(c); n <= all; n++) if (!k.containsKey(key(Own.file(c, n)))) return false;
        return true;
    }

    /** off the UI thread: the ones not measured yet are, the answers of photos that are gone are dropped; the dark ones' numbers */
    static String list(Context c) {
        synchronized (OwnDark.class) {
            if (!complete(c)) {
                Map<String, ?> k = kept(c).getAll();
                Map<String, Boolean> now = new HashMap<>();
                for (int n = 1, all = Own.count(c); n <= all; n++) {
                    File f = Own.file(c, n);
                    Object was = k.get(key(f));
                    now.put(key(f), was instanceof Boolean ? (Boolean) was : dark(f));
                }
                SharedPreferences.Editor e = kept(c).edit().clear();
                for (Map.Entry<String, Boolean> x : now.entrySet()) e.putBoolean(x.getKey(), x.getValue());
                e.apply();
            }
        }
        return known(c);
    }

    /** measures what is not measured yet on a thread; {@code done} on that thread, only when something was */
    static void soon(final Context c, final Runnable done) {
        final Context app = c.getApplicationContext();
        if (Own.count(app) == 0 || complete(app)) return;
        new Thread(() -> { list(app); if (done != null) done.run(); }, "own-dark").start();
    }

    private static boolean dark(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / (d.inSampleSize * 2) >= 120) d.inSampleSize *= 2;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), d);
            if (b == null) return false;
            int[] px = new int[b.getWidth() * b.getHeight()];
            b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            b.recycle();
            return NightPics.dark(NightPics.light(px));
        } catch (RuntimeException | OutOfMemoryError e) {
            return false;
        }
    }
}
