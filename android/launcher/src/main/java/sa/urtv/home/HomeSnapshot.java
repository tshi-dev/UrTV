package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;

/**
 * The home never shows a blank frame while its page and cards load: the last picture of the home is kept (half size, WebP, in this app's private
 * cache) and drawn at once when the home starts again, until the live views have painted their first real frame; then it fades out. Without a
 * usable picture (none, older than 24 h, another look, size or language) a skeleton in the look's own colours stands in.
 * The picture never leaves the cache folder. The rules (key, age, size, the swap) are plain and tested in tests/home_snapshot_test.py.
 */
final class HomeSnapshot {
    private HomeSnapshot() {}

    static final long MAX_AGE_MS = 24L * 60 * 60 * 1000;   // an older picture is not shown: the skeleton is
    static final int MAX_BYTES = 300 * 1024;               // the file's limit; the quality steps down until it fits
    static final int FADE_MS = 220, LIVE_WAIT_MS = 2500;   // the cross-fade; the longest the picture waits for the live frame
    static final long MIN_MS = 400, IDLE_MS = 10 * 60 * 1000;   // the picture stays at least this long; an idle home takes a new one this often
    static final float SCALE = 0.5f;

    private static final String DIR = "home_snapshot", FILE = "home.webp", META = "home.key", LOOK = "home.look", WIPED = "wiped";

    /** what a picture is good for: the look, the light or dark, the screen size and the language; any change and the picture is not used */
    /** 4.4 «صور ليلية» is on the home now (MainActivity): a picture of the day is not drawn at night, nor the other way */
    static volatile boolean night;

    static String key(Context c, int w, int h) {
        return GlassSource.lookName(c) + "|" + (GlassSource.light(c) ? "l" : "d") + "|" + w + "x" + h + "|" + S.made() + (night ? "|night" : "");
    }

    /** true when a picture made at {@code madeAt} with {@code madeKey} may be drawn now under {@code nowKey} */
    static boolean usable(String madeKey, long madeAt, String nowKey, long now) {
        return madeKey != null && madeKey.equals(nowKey) && madeAt > 0 && now - madeAt >= 0 && now - madeAt <= MAX_AGE_MS;
    }

    private static File dir(Context c) { File d = new File(c.getCacheDir(), DIR); d.mkdirs(); return d; }

    private static final SnapFresh FRESH = new SnapFresh();

    /** a picture of this very home ({@code state}: MainActivity.snapState) was kept less than IDLE_MS ago: leaving need not make another */
    static boolean fresh(String state) { return FRESH.has(state, android.os.SystemClock.elapsedRealtime(), IDLE_MS); }

    /** which views show, in their order: a pill, a card or a line that came or went is another home, whatever setting or answer moved it (never their words: the clock's change every minute) */
    static int shape(View v, int h) {
        h = 31 * h + v.getVisibility();
        if (v.getVisibility() == View.VISIBLE && v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) h = shape(g.getChildAt(i), h);
            h = 31 * h + 7;
        }
        return h;
    }

    static void clear(Context c) {
        FRESH.forget();
        File[] f = dir(c).listFiles();
        if (f != null) for (File x : f) x.delete();
        c.getSharedPreferences("home_snapshot", Context.MODE_PRIVATE).edit().putLong(WIPED, System.currentTimeMillis()).apply();   // the screensaver app lets its small ones of before go too (LookKeep.pictures)
    }

    static File picture(Context c) { return new File(dir(c), FILE); }
    static long taken(Context c) { File f = picture(c); return f.isFile() && new File(dir(c), META).isFile() ? f.lastModified() : 0L; }

    /** the look the picture is of; "" when nobody can say */
    static String look(Context c) { try { return new String(java.nio.file.Files.readAllBytes(new File(dir(c), LOOK).toPath()), "UTF-8"); } catch (java.io.IOException | RuntimeException e) { return ""; } }
    /** when the pictures were last let go because something private was hidden; 0: never */
    static long wiped(Context c) { return c.getSharedPreferences("home_snapshot", Context.MODE_PRIVATE).getLong(WIPED, 0); }

    /** the picture to draw, or null (none, stale, another key, unreadable) */
    static Bitmap load(Context c, int w, int h) {
        if (DebugFlags.on(c, "nosnapshot")) return null;   // a tester's switch
        try {
            File img = new File(dir(c), FILE), meta = new File(dir(c), META);
            if (!img.isFile() || !meta.isFile()) return null;
            String madeKey = new String(java.nio.file.Files.readAllBytes(meta.toPath()), "UTF-8");
            if (!usable(madeKey, img.lastModified(), key(c, w, h), System.currentTimeMillis())) return null;
            return BitmapFactory.decodeFile(img.getPath());
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    /** 4.4 «شكلك السابق»: {@code look}: the screensaver's name for the look on the picture (ConfigSnapshot.lookId), "" for none; kept beside it, so the picture stands for no other look. */
    /** Takes the picture of the window now (API 26 PixelCopy, off the UI thread's drawing) and keeps it; any failure keeps the old one. */
    static void capture(Activity a, View root, String state, String look, Runnable done) {
        final int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0 || a.isFinishing() || DebugFlags.on(a, "nosnapshot")) return;
        try {
            final Bitmap full = Bitmap.createBitmap(Math.round(w * SCALE), Math.round(h * SCALE), Bitmap.Config.ARGB_8888);
            final String key = key(a, w, h);
            final Context app = a.getApplicationContext();
            final int wipes = FRESH.wipes();
            final long at = android.os.SystemClock.elapsedRealtime();
            final int[] own = ownGrid(root);   // 4.4 beta 4: the home's own views, drawn small, to hold the copy against (SnapshotOwn)
            PixelCopy.request(a.getWindow(), null, full, r -> {
                if (r == PixelCopy.SUCCESS && own != null && !SnapshotOwn.same(grid(full), own)) {   // the copy holds another app's screen: the old picture stays
                    android.util.Log.i("UrTVHome", "snapshot capture failed: the copy is not the home's own screen");
                    full.recycle();
                    return;
                }
                if (r == PixelCopy.SUCCESS) new Thread(() -> { if (save(app, full, key, look) && !FRESH.kept(state, at, wipes)) clear(app); if (done != null) new Handler(Looper.getMainLooper()).post(done); }, "home-snapshot").start();
                else { android.util.Log.i("UrTVHome", "snapshot capture failed: PixelCopy result " + r); full.recycle(); }
            }, new Handler(Looper.getMainLooper()));
        } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.i("UrTVHome", "snapshot capture failed: " + e.getClass().getSimpleName()); }
    }

    /** the samples of a bitmap on SnapshotOwn's grid, each the middle of its cell */
    static int[] grid(Bitmap b) {
        int[] out = new int[SnapshotOwn.GRID * SnapshotOwn.ROWS];
        for (int y = 0; y < SnapshotOwn.ROWS; y++) for (int x = 0; x < SnapshotOwn.GRID; x++)
            out[y * SnapshotOwn.GRID + x] = b.getPixel((2 * x + 1) * b.getWidth() / (2 * SnapshotOwn.GRID), (2 * y + 1) * b.getHeight() / (2 * SnapshotOwn.ROWS));
        return out;
    }

    /** the home's own views drawn into a small bitmap (View.draw: only this window's views, never another app's), on the grid; null when it cannot be drawn (then the copy is kept, as before) */
    static int[] ownGrid(View root) {
        Bitmap b = null;
        try {
            b = Bitmap.createBitmap(SnapshotOwn.GRID * 4, SnapshotOwn.ROWS * 4, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(b);
            c.scale(b.getWidth() / (float) root.getWidth(), b.getHeight() / (float) root.getHeight());
            root.draw(c);
            return grid(b);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;   // a view that cannot draw into a plain canvas
        } finally {
            if (b != null) b.recycle();
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean save(Context c, Bitmap b, String key, String look) {
        try {
            byte[] best = null;
            for (int q = 70; q >= 30; q -= 10) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                b.compress(Bitmap.CompressFormat.WEBP, q, o);
                best = o.toByteArray();
                if (best.length <= MAX_BYTES) break;
            }
            if (best == null || best.length > MAX_BYTES) { android.util.Log.i("UrTVHome", "snapshot capture failed: too heavy (" + (best == null ? 0 : best.length) + " bytes)"); return false; }   // too heavy even at the lowest quality: nothing is kept
            File tmp = new File(dir(c), FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(best); }
            File img = new File(dir(c), FILE);
            File of = new File(dir(c), LOOK);
            of.delete();   // first: never the new picture under the old look's name
            if (tmp.renameTo(img)) try (FileOutputStream m = new FileOutputStream(new File(dir(c), META))) { m.write(key.getBytes("UTF-8")); try (FileOutputStream l = new FileOutputStream(of)) { l.write(look.getBytes("UTF-8")); } android.util.Log.i("UrTVHome", "snapshot capture ok (" + best.length + " bytes)"); return true; }
        } catch (Exception e) { android.util.Log.i("UrTVHome", "snapshot capture failed: " + e.getClass().getSimpleName());
        } finally { b.recycle(); }
        return false;
    }

    /** the stand-in when there is no usable picture: soft blocks where the card and the tray are, in the look's own panel colour (no shimmer) */
    static View skeleton(Context c, GlassStyle.Look l) {
        return new View(c) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                float w = getWidth(), h = getHeight(), s = w / 1920f;
                p.setColor(l.base);
                cv.drawRect(0, 0, w, h, p);
                p.setColor(l.panel);
                cv.drawRoundRect(new RectF(96 * s, 54 * s, 360 * s, 126 * s), 20 * s, 20 * s, p);       // the top row
                cv.drawRoundRect(new RectF(96 * s, 178 * s, 656 * s, 496 * s), 28 * s, 28 * s, p);      // the card
                cv.drawRoundRect(new RectF(96 * s, 858 * s, 1824 * s, 1026 * s), 28 * s, 28 * s, p);    // the tray
            }
        };
    }
}
