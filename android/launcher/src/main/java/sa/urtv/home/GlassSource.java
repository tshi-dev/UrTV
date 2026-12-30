package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Calendar;

/**
 * The glass look's one backdrop, for the home app's screens: the home's photo at 1/8, blurred ONCE when the photo changes
 * ({@link #update}, on the photo's own thread), kept as one small file (glass/backdrop.png) and as one bitmap for the whole process.
 * The screensaver app reads the same file through GlassProvider (signature permission). Until there is one: the look's solid colour.
 */
public final class GlassSource {
    private GlassSource() { }

    static final String FILE = "glass/backdrop.png";
    /** 4.5: the same photo as it is, small, for a page that shows it (PageGround) */
    private static final String PHOTO = "glass/photo.jpg";
    private static final int PHOTO_W = 960, PHOTO_H = 540;

    private static volatile Bitmap cached;   // the one bitmap of this process
    private static long cachedStamp = -1;

    static File file(Context c) { return new File(c.getFilesDir(), FILE); }

    static File photo(Context c) { return new File(c.getFilesDir(), PHOTO); }

    /** the photo kept is one of the family's own: not for the eyes of guests */
    static boolean own(Context c) {
        String key = prefs(c).getString("glass_key", "");
        return key.isEmpty() || key.startsWith("own:");   // no key: the photo is being changed, so nobody can say whose it is
    }

    private static volatile int kept;   // how often this process has kept a photo
    /** R-1420: which photo is kept now, for the cards' glass; null while it is being changed, and before the first */
    static String stamp(Context c) { String k = prefs(c).getString("glass_key", ""); return k.isEmpty() ? null : k + "#" + kept; }

    private static SharedPreferences prefs(Context c) { return Dock.prefs(c); }

    /** The backdrop (one bitmap for every screen of this process), read again only when the file changed; null while there is none. Reads the file: never on the UI thread. */
    static synchronized Bitmap backdrop(Context c) {
        File f = file(c);
        long stamp = f.isFile() ? f.lastModified() : 0;
        if (stamp != cachedStamp) {
            cached = stamp == 0 ? null : BitmapFactory.decodeFile(f.getPath());
            cachedStamp = stamp;
        }
        return cached;
    }

    /** 4.4 QA-13: the backdrop this process already has (memory only, never the file); null before the first read, or while there is none */
    static Bitmap backdropKnown() { return cached; }

    /**
     * The two colours that bound every pixel of the backdrop (GlassStyle.bounds), kept when it was made. Not known (a backdrop from
     * before «الشكل»): white and black, so every look takes the veil the brightest and the darkest photo would need.
     */
    static int[] bounds(Context c) {
        return new int[] {prefs(c).getInt("glass_hi", 0xFFFFFFFF), prefs(c).getInt("glass_lo", 0xFF000000)};
    }

    /** The veil this backdrop needs under this look (GlassStyle.scrimAlpha from its bounds: a few contrasts, not a pass over the photo). */
    static float scrim(Context c, GlassStyle.Look l) {
        int[] b = bounds(c);
        return GlassStyle.scrimAlpha(b[0], b[1], l);
    }

    /** Light now? «المظهر» as the screensaver keeps it; automatic follows what the home shows (it writes it), else the clock. */
    public static boolean light(Context c) {
        String mode = ConfigSnapshot.ui(c).appearance();   // 4.4 QA-11: the kept answer on the UI thread, never a query
        if (Look.AUTO.equals(mode) && prefs(c).contains("glass_home_light")) return prefs(c).getBoolean("glass_home_light", false);
        Calendar now = Calendar.getInstance();
        return Look.light(mode, null, now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE));
    }

    /** «المظهر ← الشكل» as the screensaver keeps it (glass, graphite, navy, clean); unknown or missing: glass. */
    public static String lookName(Context c) { return GlassStyle.look(ConfigSnapshot.ui(c).look()); }

    /** the same, asked of the screensaver now: for the phone page's server threads, never the UI thread */
    static String lookNameNow(Context c) { return GlassStyle.look(ConfigSnapshot.read(c).look()); }

    /** The look of now: «الشكل» in the light or the dark of now. */
    public static GlassStyle.Look look(Context c) {
        // R-1122: a page asks several times while it is made (its box, its words, its rows), and the settings' fresh answer comes on a thread in between:
        // a dark box with dark words. One answer for a page in one turn of the main thread. The home itself turns its light in a turn: always asked
        if (!(c instanceof Activity) || c instanceof MainActivity || Looper.myLooper() != Looper.getMainLooper()) return GlassStyle.of(lookName(c), light(c));
        if (turnOf != c) {
            turnOf = c;
            turnLook = GlassStyle.of(lookName(c), light(c));
            new Handler(Looper.getMainLooper()).postAtFrontOfQueue(() -> { turnOf = null; turnLook = null; });
        }
        return turnLook;
    }

    private static Context turnOf;   // for this turn only, so no page is held
    private static GlassStyle.Look turnLook;

    /** A screen's page: the backdrop under its veil, in the look of now. Returns that look, for the screen's own colours. */
    public static GlassStyle.Look page(Activity a, View root) {
        GlassStyle.Look l = look(a);
        paint(a, root, l, pageScrim(a, l), false);
        return l;
    }

    /**
     * 4.4 QA-13: a screen's onCreate paints the backdrop this process already has (or the look's solid colour when it has none yet) and never
     * decodes the file: the file is read on a thread, and when it brings another picture (the first screen of a process, or the home changed
     * its photo) the background is painted again under the same look.
     */
    /** rc7: a page in the soft dark is the slate (docs/design/THEME.md), not the photo's tint; R-950: and the photo is seen in it, as clear as the words on it allow (SeenVeil) */
    static float pageScrim(Context c, GlassStyle.Look l) {
        float s = scrim(c, l);
        int[] b = bounds(c);
        return l.base == 0xFF1E2126 ? Math.max(s, SeenVeil.least(l, b[0], b[1])) : s;
    }

    private static void paint(final Activity a, final View root, final GlassStyle.Look l, final float veil, final boolean ours) {
        final Bitmap known = backdropKnown();
        root.setBackground(GlassPaint.page(a, known, l, veil));
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap b;
                try { b = backdrop(app); if (b == null && ours) b = riyadh(app); } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return; }
                final Bitmap now = b;
                if (now == known) return;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (a.isDestroyed() || a.isFinishing()) return;
                        root.setBackground(GlassPaint.page(a, now, l, veil));
                    }
                });
            }
        }, "glass-backdrop").start();
    }

    /**
     * R-950 the page of the one box (Wide, Box): the photo is clearly there round the box, as in the approved pictures 480 to 485; the box's own face is solid, so nothing is harder to read.
     * No photo of the home yet (the setup of a new TV): Riyadh in the evening, blurred, which comes with the app. A page with words outside its box: {@link #page}.
     */
    public static GlassStyle.Look behindBox(Activity a, View root) {
        GlassStyle.Look l = look(a);
        paint(a, root, l, SeenVeil.BOX, true);
        return l;
    }

    private static Bitmap riyadh(Context c) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;   // 240 x 135, as the home's own
        try (java.io.InputStream in = c.getAssets().open("scenes/saudi/riyadh-glass.jpg")) { return BitmapFactory.decodeStream(in, null, o); }
    }

    /**
     * «صفحات الأسهم والمباريات داكنة»: the markets and matches pages are in the dark look (GlassStyle.DARK, over the same backdrop) while the setting is on
     * (the default), else in the look of the home as every page is. The look is returned for the screen's own colours.
     */
    public static GlassStyle.Look pageFor(Activity a, View root) {
        if (!ConfigSnapshot.ui(a).pagesDark) return page(a, root);
        GlassStyle.Look l = GlassStyle.DARK;
        paint(a, root, l, pageScrim(a, l), false);
        return l;
    }

    /** The backdrop's PNG for the phone page (/api/backdrop), or null while there is none; read bounded: it is small. */
    public static byte[] png(Context c) {
        File f = file(c);
        if (!f.isFile() || f.length() > 512 * 1024) return null;   // the small PNG update() makes; anything bigger is not it
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            return Bounded.readAll(in, 512 * 1024);
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * For the phone page (/api/state): the backdrop's stamp (0: none), «الشكل», and the veils of that look in the dark and the light, in
     * thousandths (the JSON has whole numbers only).
     */
    public static java.util.Map<String, Object> phoneState(Context c) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        File f = file(c);
        String look = lookNameNow(c);
        m.put("glass_stamp", f.isFile() ? f.lastModified() : 0L);
        m.put("glass_look", look);
        m.put("glass_dark", (long) Math.round(scrim(c, GlassStyle.of(look, false)) * 1000));
        m.put("glass_light", (long) Math.round(scrim(c, GlassStyle.of(look, true)) * 1000));
        return m;
    }

    /** Two colours channel by channel: the brighter (or the darker) of each channel. */
    private static int channels(int a, int b, boolean brighter) {
        int out = 0xFF000000;
        for (int shift : new int[] {16, 8, 0}) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= (brighter ? Math.max(x, y) : Math.min(x, y)) << shift;
        }
        return out;
    }

    /** The home tells the other screens which look it shows («تلقائي» follows it). */
    static void setHomeLight(Context c, boolean light) {
        if (prefs(c).contains("glass_home_light") && prefs(c).getBoolean("glass_home_light", false) == light) return;
        prefs(c).edit().putBoolean("glass_home_light", light).apply();
    }

    /** R-1775 what of the photo is behind a part of the page (from {@code left}, {@code top}), {@code s} times smaller, w x h; {@code at}: where the photo stands. null when it cannot be read */
    static int[] part(Bitmap photo, android.graphics.RectF at, float left, float top, float s, int w, int h) {
        try {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            new android.graphics.Canvas(b).drawBitmap(photo, null, new android.graphics.RectF((at.left - left) / s, (at.top - top) / s, (at.right - left) / s, (at.bottom - top) / s), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            b.recycle();
            return px;
        } catch (RuntimeException | OutOfMemoryError e) { return null; }
    }

    /** a photo small (GlassStyle.W x H) and blurred; off the main thread */
    static int[] blurred(Bitmap photo) {
        Bitmap small = Bitmap.createScaledBitmap(photo, GlassStyle.W * 2, GlassStyle.H * 2, true);
        int[] px = new int[GlassStyle.W * 2 * GlassStyle.H * 2];
        small.getPixels(px, 0, GlassStyle.W * 2, 0, 0, GlassStyle.W * 2, GlassStyle.H * 2);
        if (small != photo) small.recycle();
        return GlassStyle.blur(GlassStyle.downscale(px, GlassStyle.W * 2, GlassStyle.H * 2), GlassStyle.W, GlassStyle.H);
    }

    /** the photo's middle, as the home fills its screen with it */
    private static void keep(Context c, Bitmap photo) throws java.io.IOException {
        Bitmap b = Bitmap.createBitmap(PHOTO_W, PHOTO_H, Bitmap.Config.RGB_565);
        float k = Math.max(PHOTO_W / (float) photo.getWidth(), PHOTO_H / (float) photo.getHeight()), w = photo.getWidth() * k, h = photo.getHeight() * k;
        new android.graphics.Canvas(b).drawBitmap(photo, null, new android.graphics.RectF((PHOTO_W - w) / 2, (PHOTO_H - h) / 2, (PHOTO_W + w) / 2, (PHOTO_H + h) / 2),
                new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG | android.graphics.Paint.DITHER_FLAG));
        File tmp = new File(photo(c).getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { b.compress(Bitmap.CompressFormat.JPEG, 85, o); }
        b.recycle();
        if (!tmp.renameTo(photo(c))) tmp.delete();
    }

    /**
     * Off the main thread, with the photo the home just showed: the backdrop made again if it is another photo ({@code key}). The
     * photo is scaled down by Android first (to 2x the backdrop), then averaged and blurred by GlassStyle: a few small arrays.
     */
    static void update(Context c, Bitmap photo, String key) {
        if (photo == null || key == null) return;
        SharedPreferences p = prefs(c);
        File f = file(c);
        if (key.equals(p.getString("glass_key", null)) && f.isFile() && photo(c).isFile()) return;
        try {
            int[] blurred = blurred(photo);
            int[] b = GlassStyle.bounds(blurred);
            Bitmap out = Bitmap.createBitmap(blurred, GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888);
            File dir = f.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            File tmp = new File(dir, "backdrop.tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { out.compress(Bitmap.CompressFormat.PNG, 100, o); }
            out.recycle();
            // while the file changes a reader may get either photo: bounds that hold both first (the stronger veil), then this photo's own
            int[] was = bounds(c);
            p.edit().putString("glass_key", "").putInt("glass_hi", channels(b[0], was[0], true)).putInt("glass_lo", channels(b[1], was[1], false)).commit();
            if (!tmp.renameTo(f)) { tmp.delete(); return; }
            keep(c, photo);
            kept++;
            p.edit().putString("glass_key", key).putInt("glass_hi", b[0]).putInt("glass_lo", b[1]).commit();
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) {
            // no backdrop this time (R-772: also when the memory is short): the screens keep the last one, or the solid colour
        }
    }
}
