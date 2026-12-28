package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * 4.4 the safe pages (the owner, 24 Dec 2026: a picture behind them, not a grey box on black): one photo that comes with the app behind the page after a failed home, the light home and the
 * screensaver's plain clock. The page never waits for it and never fails with it: its colours are drawn first, by themselves; after that first picture one small copy (960 x 540 at
 * most, two bytes a pixel) is read on a thread and comes in over them, and it is let go when nobody sees it. Nothing is asked of the network, of a cache or of another app.
 * What cannot be read leaves the colours. What ends the whole process while it is read or first drawn (a decoder or a graphics driver that falls) leaves its {@link #mark} behind (the
 * version and the process that wrote it), and this version of the app draws the colours alone there from then on.
 * Each app has its own copy (the screensaver's is the same file, tests/safe_look_test.py).
 */
final class PhotoGround extends Drawable {
    /** asked on the thread, right before the photo is read */
    interface May { boolean photo(); }

    /** Riyadh after sunset (docs/PHOTO-CREDITS.md): its rows' own colours from the top down, and the dark over them that the words stand on */
    static final String DUSK = "scenes/saudi/riyadh.jpg";
    static final int[] DUSK_COLORS = {0xFF885F87, 0xFF765D85, 0xFF675D83, 0xFF605F82, 0xFF5E6080, 0xFF5E5B70, 0xFF69575B, 0xFF5E524F, 0xFF694E41}, DUSK_SHADE = {0x4D0C081C, 0x1A0C081C, 0x8C0C081C};
    static final float DUSK_AT = 0.45f;
    /** the tent under the mountains of NEOM */
    static final String NIGHT = "night/seX13AzLqls.jpg";
    static final int[] NIGHT_COLORS = {0xFF232623, 0xFF2C2E2B, 0xFF353431, 0xFF2F2823, 0xFF201610, 0xFF1F1712, 0xFF30261E, 0xFF2E241C, 0xFF1B1511}, NIGHT_SHADE = {0x59060812, 0x0D060812, 0x8C060812};
    static final float NIGHT_AT = 0.5f;
    /** a man lifts a small flame under the stars (docs/PHOTO-CREDITS.md): the support page */
    static final String FLAME = "night/rVC6O_gDE0Q.jpg";
    static final int[] FLAME_COLORS = {0xFF1B1C19, 0xFF1F211D, 0xFF232520, 0xFF282A24, 0xFF2C2D27, 0xFF2E2D26, 0xFF29251C, 0xFF1D1911, 0xFF1B1309}, FLAME_SHADE = {0x33070912, 0x1A070912, 0x33070912};

    static final int MOST_W = 960, MOST_H = 540;
    static final long FADE_MS = 250;
    /** the photo was on the screen for so long: what was afraid of it may forget */
    static final long PROVEN_MS = 2_000;

    private final Context c;
    private final String asset;
    private final int[] colors, shades;
    private final float at;
    private final May may;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Paint ground = new Paint(Paint.DITHER_FLAG), shade = new Paint(Paint.DITHER_FLAG), copy = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF to = new RectF();
    private Bitmap photo;
    private long since;
    private int asks;   // the page went: what is on its way for the one before is dropped
    private boolean asked;
    private float dx, dy, more = 1f;

    /** {@code mark}: a file's name of this page's own (two processes never share one) */
    private final String mark;

    PhotoGround(Context c, String asset, int[] colors, int[] shades, float at, String mark, May may) {
        this.c = c.getApplicationContext() == null ? c : c.getApplicationContext();
        this.asset = asset; this.colors = colors; this.shades = shades; this.at = at; this.mark = mark; this.may = may;
    }

    static PhotoGround dusk(Context c, String mark, May may) { return new PhotoGround(c, DUSK, DUSK_COLORS, DUSK_SHADE, DUSK_AT, mark, may); }

    /** the same photo behind the light home, which lays its own shade over it */
    static PhotoGround home(Context c, String mark, May may) { return new PhotoGround(c, DUSK, DUSK_COLORS, new int[] {0, 0, 0}, DUSK_AT, mark, may); }

    static PhotoGround night(Context c, String mark, May may) { return new PhotoGround(c, NIGHT, NIGHT_COLORS, NIGHT_SHADE, NIGHT_AT, mark, may); }
    static PhotoGround flame(Context c, String mark, May may) { return new PhotoGround(c, FLAME, FLAME_COLORS, FLAME_SHADE, 0.5f, mark, may); }

    /** another page's photo ({@code mark}) ended its process, or stood there for less than two seconds when that ended: this version's */
    static boolean left(Context c, String mark) {
        try { File f = new File(c.getFilesDir(), "photo-" + mark); return f.isFile() && text(f).startsWith(BuildConfig.VERSION_CODE + " "); } catch (IOException | RuntimeException e) { return true; }
    }

    boolean hasPhoto() { return photo != null; }

    /** the photo stands a little beside its place (parts of the screen, small ones) and is that much larger: nothing of it burns in on a page that stays up all night */
    void shift(float x, float y, float larger) { dx = x; dy = y; more = larger; invalidateSelf(); }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        canvas.drawRect(b, ground);
        Bitmap p = photo;
        if (p != null) {
            float k = Math.max(b.width() / (float) p.getWidth(), b.height() / (float) p.getHeight()) * more, w = p.getWidth() * k, h = p.getHeight() * k;
            float x = Math.max(b.width() - w, Math.min(0, (b.width() - w) / 2 + dx * b.width())), y = Math.max(b.height() - h, Math.min(0, (b.height() - h) / 2 + dy * b.height()));
            to.set(b.left + x, b.top + y, b.left + x + w, b.top + y + h);
            float in = Math.min(1f, (SystemClock.uptimeMillis() - since) / (float) FADE_MS);
            copy.setAlpha(Math.round(255 * in));
            canvas.save();
            canvas.clipRect(b);
            canvas.drawBitmap(p, null, to, copy);
            canvas.restore();
            if (in < 1f) ui.post(again);
        }
        canvas.drawRect(b, shade);
        if (!asked) { asked = true; final int mine = asks; ui.post(new Runnable() { @Override public void run() { if (mine == asks) read(); } }); }   // after this picture
    }

    private final Runnable again = new Runnable() { @Override public void run() { invalidateSelf(); } };

    private void read() {
        final int mine = asks;
        try {
            Thread t = new Thread(new Runnable() { @Override public void run() { file(mine); } }, "photo-ground");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            t.start();
        } catch (OutOfMemoryError | RuntimeException e) { said(e); }   // no thread to be had: the colours
    }

    private int readers;   // two may stand beside each other (hidden and seen again within PROVEN_MS): the mark goes with the last one
    private File marked;

    private void file(final int mine) {
        synchronized (this) { readers++; }
        try {
            if (may != null && !may.photo()) return;
            File f = new File(c.getFilesDir(), "photo-" + mark);
            String now = BuildConfig.VERSION_CODE + " " + android.os.Process.myPid(), left = f.isFile() ? text(f) : now;
            if (left.startsWith(BuildConfig.VERSION_CODE + " ") && !left.equals(now)) { android.util.Log.w(TAG, "the photo ended this page once: the colours alone"); return; }
            synchronized (this) { marked = f; }
            write(f, now);
            final Bitmap b = small(c, asset);
            if (b == null) return;
            ui.post(new Runnable() { @Override public void run() { if (mine != asks) return; photo = b; since = SystemClock.uptimeMillis(); invalidateSelf(); } });
            SystemClock.sleep(PROVEN_MS);
        } catch (IOException | RuntimeException | LinkageError | OutOfMemoryError e) { said(e); }
        finally { synchronized (this) { if (--readers == 0 && marked != null) { marked.delete(); marked = null; } } }
    }

    private static final String TAG = "UrTVPhoto";

    private static void said(Throwable e) { android.util.Log.w(TAG, "no photo, the colours alone: " + e.getClass().getName()); }

    private static String text(File f) throws IOException { try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { byte[] b = new byte[32]; int n = in.read(b); return n <= 0 ? "" : new String(b, 0, n, "US-ASCII"); } }

    private static void write(File f, String s) throws IOException { try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(s.getBytes("US-ASCII")); o.getFD().sync(); } }

    /** the packed photo at MOST_W x MOST_H or under, two bytes a pixel; null when it is no picture */
    static Bitmap small(Context c, String asset) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getAssets().open(asset)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        o.inSampleSize = sample(o.outWidth, o.outHeight);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        o.inScaled = false;
        try (InputStream in = c.getAssets().open(asset)) { return BitmapFactory.decodeStream(in, null, o); }
    }

    /** the least halving that brings w x h under the most */
    static int sample(int w, int h) { int n = 1; while (w / n > MOST_W || h / n > MOST_H) n *= 2; return n; }

    private void drop() {
        asks++;
        asked = false;
        photo = null;   // the last picture that shows it may still be on its way to the screen: Android lets it go with that one
        ui.removeCallbacks(again);
        invalidateSelf();
    }

    /** nobody sees the page: the photo is let go; it is read again when the page is seen again */
    @Override public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (!visible) drop(); else if (changed) invalidateSelf();
        return changed;
    }

    @Override protected void onBoundsChange(Rect b) {
        ground.setShader(b.height() <= 0 ? null : new LinearGradient(0, b.top, 0, b.bottom, colors, null, Shader.TileMode.CLAMP));
        shade.setShader(b.height() <= 0 ? null : new LinearGradient(0, b.top, 0, b.bottom, shades, new float[] {0f, at, 1f}, Shader.TileMode.CLAMP));
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
