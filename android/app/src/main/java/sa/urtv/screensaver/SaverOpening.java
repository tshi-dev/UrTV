package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

/**
 * 4.4 R-757 (the owner: the screensaver's first seconds looked like a page that loads): the opening. From the very first frame the screen shows a soft copy of the photo it
 * showed last and the real clock, drawn by Android at the place and in the letters of the page's own (OpenClock). The page is made under it, and when it says it is
 * finished (NowPlayingBridge.pageReady) this fades: the photo turns sharp, the clock stays where it is, and the rest comes in. The clock goes on while the page is late.
 */
final class SaverOpening extends View {
    /** the page has this long under the opening to be drawn once it is shown; then the fade */
    static final int HOLD_MS = 250, FADE_MS = 700, GLIDE_MS = 350;
    /** the soft copy: small, it is drawn as large as the screen */
    static final int W = 192, H = 108, SOFT = 3;
    private static final String DIR = "saver_opening", PHOTO = "soft.png", NOTES = "notes";

    /** R-792: the photo of the first start's picture (assets/opening.png), one of the app's own */
    private static final String FIRST = "/9hWJs7iblh8.jpg";
    /** R-792: the photo the opening on the screen is a copy of, for the page that begins under it (NowPlayingBridge.openingPhoto); "" when there is none */
    private static volatile String shown = "";

    static String shown() { return shown; }

    /** what a start needs, read on a thread (load) */
    static final class Seen {
        Bitmap soft;
        Bitmap sharp, shade;   // R-1450: the photo our home was showing, and the page's shades over it; null: the soft copy
        OpenClock clock;
        Typeface face;
        java.util.TimeZone zone = ZoneFix.tvZone();
        boolean h24, latin;
        String home = "";   // R-1450: the home's name of that photo
        String am = "\u0635", pm = "\u0645", url = "";
        final java.util.Map<String, Stamp> stamps = new java.util.HashMap<>();   // R-1124: the big digits, made here on the thread for the minute that comes on
    }

    private final Seen seen;
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF whole = new RectF();
    private final Calendar day;
    private final Runnable minute = this::turn;
    private OpenClock clock, next;    // next: the page's own place for it, on the way there
    private float glide;
    private boolean leaving;

    SaverOpening(Context c, Seen s) {
        super(c);
        seen = s;
        clock = s.clock;
        day = new GregorianCalendar(s.zone);
        if (s.face != null) ink.setTypeface(s.face);
        ink.setFontFeatureSettings("tnum");   // as the page's (tabular-nums)
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** the opening over this page, or null */
    static SaverOpening over(View page) {
        if (page == null || !(page.getParent() instanceof ViewGroup)) return null;
        ViewGroup p = (ViewGroup) page.getParent();
        for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i) instanceof SaverOpening) return (SaverOpening) p.getChildAt(i);
        return null;
    }

    boolean hasClock() { return clock != null; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); turn(); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(minute); seen.sharp = null; seen.shade = null; super.onDetachedFromWindow(); }

    private void turn() {
        removeCallbacks(minute);
        invalidate();
        postDelayed(minute, 60_000 - System.currentTimeMillis() % 60_000 + 20);
    }

    @Override protected void onDraw(Canvas g) {
        int w = getWidth(), h = getHeight();
        whole.set(0, 0, w, h);
        if (seen.sharp != null) {
            float[] at = OpenShade.frame(seen.sharp.getWidth(), seen.sharp.getHeight(), w, h, 1);
            g.drawBitmap(seen.sharp, null, new RectF(at[0], at[1], at[2], at[3]), photo);
            g.drawBitmap(seen.shade, null, whole, photo);
        } else if (seen.soft != null) g.drawBitmap(seen.soft, null, whole, photo);
        else g.drawColor(0xFF040E09);
        day.setTimeInMillis(System.currentTimeMillis());
        int hour = day.get(Calendar.HOUR_OF_DAY), min = day.get(Calendar.MINUTE);
        if (clock != null && clock.dial) dial(g, clock, hour, min, w, h);
        else if (clock != null) digits(g, hour, min, w, h);
        float dim = !seen.home.isEmpty() ? OpenClock.dimPass(seen.url, hour * 60 + min) : OpenClock.dim(seen.url, hour * 60 + min);
        if (dim > 0) g.drawColor(Math.round(dim * 255) << 24);
    }

    private void digits(Canvas g, int hour, int min, int w, int h) {
        OpenClock.Wide wide = t -> { ink.setTextSize(200); return ink.measureText(t) / 200; };
        List<OpenClock.Letter> at = letters(seen, clock, hour, min, w, h, wide), to = next == null ? at : letters(seen, next, hour, min, w, h, wide);
        for (int i = 0; i < at.size(); i++) {
            OpenClock.Letter l = next == null || to.size() != at.size() ? at.get(i) : at.get(i).to(to.get(i), glide);
            if (l.size > Stamp.FROM) {
                Stamp s = stamp(seen, at.get(i));
                if (s != null) { s.draw(g, l, ink); continue; }
            }
            ink.setTextSize(l.size);
            ink.setColor(l.color);
            ink.setShadowLayer(Stamp.reach(l.size), 0, l.size * Stamp.DROP, Stamp.SHADE);
            g.drawText(l.text, l.x, l.base, ink);
        }
    }

    private static Stamp stamp(Seen seen, OpenClock.Letter l) {
        String key = l.text + "/" + l.size;
        Stamp s = seen.stamps.get(key);
        if (s == null && !seen.stamps.containsKey(key)) seen.stamps.put(key, s = Stamp.of(l, seen.face));
        return s;
    }

    /**
     * R-1124: a large letter (the digits) as two small masks made once by the CPU: its shape at its real size, and its soft shadow at a quarter of it. A letter over 256 px is a
     * path to the GPU, and Android 8 and 9 cut a path in triangles: thin lines crossed the big clocks, and its shadow was blurred again in every frame.
     */
    static final class Stamp {
        static final float FROM = 200, DROP = 0.012f;
        static final int SHADE = 0x73000000, SMALL = 4;
        private final Bitmap shape, shadow;
        private final float size;
        private final int left, top, reach;   // the shape's corner from the letter's own foot; the room round it in the shadow's mask

        private Stamp(Bitmap shape, Bitmap shadow, float size, int left, int top, int reach) { this.shape = shape; this.shadow = shadow; this.size = size; this.left = left; this.top = top; this.reach = reach; }

        static float reach(float size) { return Math.min(60, size * 0.16f); }

        /** null: nothing to draw, or no memory for it */
        static Stamp of(OpenClock.Letter l, Typeface face) {
            try {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                if (face != null) p.setTypeface(face);
                p.setFontFeatureSettings("tnum");
                p.setTextSize(l.size);
                android.graphics.Path path = new android.graphics.Path();
                p.getTextPath(l.text, 0, l.text.length(), 0, 0, path);
                RectF b = new RectF();
                path.computeBounds(b, true);
                if (b.isEmpty()) return null;
                int left = (int) Math.floor(b.left) - 1, top = (int) Math.floor(b.top) - 1, w = (int) Math.ceil(b.right) + 2 - left, h = (int) Math.ceil(b.bottom) + 2 - top;
                int reach = (int) Math.ceil(reach(l.size) * 2 / SMALL) * SMALL;
                Bitmap shape = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
                Canvas c = new Canvas(shape);
                c.translate(-left, -top);
                c.drawPath(path, p);
                Bitmap shadow = Bitmap.createBitmap((w + 2 * reach) / SMALL + 1, (h + 2 * reach) / SMALL + 1, Bitmap.Config.ALPHA_8);
                c = new Canvas(shadow);
                c.scale(1f / SMALL, 1f / SMALL);
                float off = 2 * (w + 2 * reach);   // the letter itself stands outside the mask, only its shadow falls in it
                c.translate(reach - left - off, reach - top);
                p.setShadowLayer(reach(l.size), off, 0, 0xFF000000);
                c.drawPath(path, p);
                return new Stamp(shape, shadow, l.size, left, top, reach);
            } catch (RuntimeException | OutOfMemoryError e) { return null; }
        }

        /** at the letter's place and size: at its own size pixel for pixel, on the way to another a little larger or smaller */
        void draw(Canvas g, OpenClock.Letter l, Paint ink) {
            float k = l.size / size;
            g.save();
            if (k == 1) g.translate(Math.round(l.x), Math.round(l.base)); else { g.translate(l.x, l.base); g.scale(k, k); }
            ink.clearShadowLayer();
            ink.setFilterBitmap(true);
            ink.setColor((SHADE >>> 24) * (l.color >>> 24) / 255 << 24);   // it comes in with its letter
            float x = left - reach, y = top - reach + size * DROP;
            g.drawBitmap(shadow, null, new RectF(x, y, x + shadow.getWidth() * SMALL, y + shadow.getHeight() * SMALL), ink);
            ink.setColor(l.color);
            g.drawBitmap(shape, left, top, ink);
            g.restore();
        }
    }

    private static List<OpenClock.Letter> letters(Seen seen, OpenClock c, int hour, int min, int w, int h, OpenClock.Wide wide) {
        int h12 = hour % 12 == 0 ? 12 : hour % 12;
        String hh = seen.h24 ? two(hour) : String.valueOf(h12);
        return c.letters(DigitsText.convert(hh, seen.latin), DigitsText.convert(two(min), seen.latin), seen.h24 ? "" : hour < 12 ? seen.am : seen.pm, w, h, wide);
    }

    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    /** «عقارب»: the page's dial (handsInit), without its next-prayer mark */
    private void dial(Canvas g, OpenClock c, int hour, int min, int w, int h) {
        float r = c.radius * h, u = r / 100;
        g.save();
        g.translate(c.cx * w, c.cy * h);
        ink.clearShadowLayer();
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xA80C1012);
        g.drawCircle(0, 0, 98.5f * u, ink);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 60; i++) {
            ink.setColor(i % 5 == 0 ? 0xFFFFFDF6 : 0x80FFFDF6);
            ink.setStrokeWidth((i % 5 == 0 ? 2.8f : 1.1f) * u);
            g.save();
            g.rotate(i * 6);
            g.drawLine(0, -(i % 5 == 0 ? 86 : 90) * u, 0, -94 * u, ink);
            g.restore();
        }
        ink.setColor(0xFFFFFDF6);
        ink.setTextSize((seen.latin ? 22 : 25) * u);
        for (int i = 1; i < 13; i++) {
            double a = Math.toRadians(i * 30);
            float d = (seen.latin ? 71 : 70) * u;
            g.drawText(DigitsText.convert(String.valueOf(i), seen.latin), (float) (d * Math.sin(a)), (float) (-d * Math.cos(a)) + (seen.latin ? 7.6f : 8.6f) * u, ink);
        }
        hand(g, min * 6, 55 * u, 4.6f * u);
        hand(g, hour % 12 * 30 + min / 2f, 38 * u, 8 * u);
        ink.setColor(0xFFEBC77F);
        g.drawCircle(0, 0, 6.5f * u, ink);
        ink.setTextAlign(Paint.Align.LEFT);
        g.restore();
    }

    private void hand(Canvas g, float turn, float length, float wide) {
        g.save();
        g.rotate(turn);
        ink.setStrokeWidth(wide);
        g.drawLine(0, 0, 0, -length, ink);
        g.restore();
    }

    /** the page is finished and shown under this one: the clock goes to the page's own place if it stands elsewhere, then this fades and is gone */
    void leave(String said) {
        if (leaving) return;
        leaving = true;
        android.util.Log.i("UrTVSaver", "opening: the page is ready");   // the start is measured to here (R-1450)
        shown = "";
        final OpenClock page = OpenClock.parse(said);
        if (clock != null && !clock.dial && page != null && !page.dial) {
            next = page;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1);
            a.setDuration(GLIDE_MS);
            a.addUpdateListener(v -> { glide = (float) v.getAnimatedValue(); invalidate(); });
            a.start();
        }
        postDelayed(() -> animate().alpha(0f).setDuration(FADE_MS).withLayer().withEndAction(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        }).start(), Math.max(HOLD_MS, next == null ? 0 : GLIDE_MS));
    }

    // ---- what the last start left for this one: a small soft picture and one line about the clock, in this app's private cache

    private static File dir(Context c) { File d = new File(c.getCacheDir(), DIR); d.mkdirs(); return d; }

    private static String[] notes(Context c) {   // the clock's look, its place, the photo the picture was made of
        try (InputStream in = new java.io.FileInputStream(new File(dir(c), NOTES))) { return (new String(Bounded.readAll(in, 4096), "UTF-8") + "\n\n\n").split("\n", -1); }
        catch (Exception e) { return new String[] {"", "", "", ""}; }
    }

    /** the photo's address in the note of the picture that was made («address dark veil», keep) */
    static String photoOf(String made) {
        int veil = made.lastIndexOf(' '), dark = veil < 0 ? -1 : made.lastIndexOf(' ', veil - 1);
        return dark < 0 ? "" : made.substring(0, dark);
    }

    /** on a thread: for the page at this address on a screen of w x h. Nothing in it can stop a start: what cannot be read is left out */
    static Seen load(Context c, String url, int w, int h, String homePhoto) {
        Seen s = new Seen();
        s.url = url;
        shown = "";
        try {
            String[] n = notes(c);
            s.clock = n[0].equals(OpenClock.look(url, w, h)) ? OpenClock.parse(n[1]) : null;
            if (s.clock == null) s.clock = OpenClock.usual(url, w, h);
            final String home = homePhoto.isEmpty() || s.clock == null || s.clock.dial ? "" : HomePass.address(homePhoto, url);
            final float[] shade = HomePass.shade(n[2]);
            java.util.concurrent.FutureTask<Bitmap> photo = homePhoto.isEmpty() ? null : begun(homePhoto);   // R-1450: beside the rest, not after it
            if (home.isEmpty() || shade == null) photo = null;
            else if (photo == null) photo = read(c, home, homePhoto, w);
            File f = new File(dir(c), PHOTO);
            if (photo == null && f.isFile() && !(n[2].startsWith(PhotoCache.OWN) && OpenClock.value(url, "own").isEmpty())) s.soft = BitmapFactory.decodeFile(f.getPath());
            String of = s.soft == null ? FIRST : photoOf(n[2]);
            if (photo == null && s.soft == null) try (InputStream in = c.getAssets().open("opening.png")) { s.soft = BitmapFactory.decodeStream(in); }
            shown = s.soft == null ? "" : of;
            Prefs p = new Prefs(c);
            s.h24 = p.clock24();
            s.latin = DigitsText.isLatin(p.digits());
            s.zone = ZoneFix.zone(p.cityTz());
            if ("en".equals(OpenClock.value(url, "lang"))) { s.am = "AM"; s.pm = "PM"; }   // not S.t: that reads the whole English table before the first picture
            if (s.clock != null) s.face = Typeface.createFromAsset(c.getAssets(), "fonts/" + s.clock.font + ".otf");
            if (s.clock != null && !s.clock.dial) {   // R-1124: this minute's big digits are ready before the first frame
                Paint p200 = new Paint();
                p200.setTypeface(s.face);
                p200.setFontFeatureSettings("tnum");
                p200.setTextSize(200);
                Calendar now = new GregorianCalendar(s.zone);
                for (OpenClock.Letter l : letters(s, s.clock, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), w, h, t -> p200.measureText(t) / 200)) if (l.size > Stamp.FROM) stamp(s, l);
            }
            if (photo != null) {
                Bitmap sharp = photo.get(PHOTO_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
                s.home = homePhoto;
                if (sharp == null || !still(c, s)) return load(c, url, w, h, "");   // the photo cannot be read: the opening of R-757
                s.shade = OpenShade.of(shade[0], shade[1] > 0);
                s.sharp = sharp;   // both or none: the drawing needs the two
                shown = home;
            }
        } catch (Exception | OutOfMemoryError e) {
            android.util.Log.w("UrTVSaver", "opening: " + e.getClass().getSimpleName());
            if (!homePhoto.isEmpty()) return load(c, url, w, h, "");   // no memory, or it took too long: the opening of R-757, whole
            if (s.face == null) s.clock = null;   // no letters: the picture alone
        }
        return s;
    }

    /** R-1450: what the home handed over still holds at this moment: it is as much night here as there, and their photos are the ones its number was given under. Reads no file */
    static boolean still(Context c, Seen s) {
        if (s.home.isEmpty()) return true;
        String rev = HomePass.revision(s.home);
        Calendar now = new GregorianCalendar(s.zone);
        return HomePass.now(s.home, s.url, now.getTimeInMillis(), now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) && (rev == null || rev.equals(String.valueOf(new Prefs(c).ownRev())));
    }

    /**
     * Kept for the next start, on a thread: where the page's clock stands, and the photo on the screen, small and soft, with the page's own shades over it (dark: how much black lies
     * over the photo; veil: its shade from top to bottom). The same photo as last time is not made again. No clock said: the last one's stays.
     */
    static synchronized void keep(Context c, String url, int w, int h, String clock, String photo, float dark, boolean veil) {
        try {
            String[] was = notes(c);
            String made = photo + " " + dark + " " + veil;
            if (!made.equals(was[2]) || !new File(dir(c), PHOTO).isFile()) {
                Bitmap b = soft(c, photo, dark, veil);
                if (b == null) made = was[2];
                else {
                    File tmp = new File(dir(c), PHOTO + ".tmp");
                    try (FileOutputStream o = new FileOutputStream(tmp)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
                    b.recycle();
                    if (!tmp.renameTo(new File(dir(c), PHOTO))) made = was[2];
                }
            }
            String look = OpenClock.look(url, w, h);
            if (OpenClock.parse(clock) == null) { look = was[0]; clock = was[1]; }
            if (look.equals(was[0]) && clock.equals(was[1]) && made.equals(was[2])) return;
            try (FileOutputStream o = new FileOutputStream(new File(dir(c), NOTES))) { o.write((look + "\n" + clock + "\n" + made).getBytes("UTF-8")); }
        } catch (Exception | OutOfMemoryError e) { android.util.Log.w("UrTVSaver", "opening: not kept (" + e.getClass().getSimpleName() + ")"); }
    }

    /** R-1746: the photo of the first start's picture as a window's ground; null: it could not be read */
    static android.graphics.drawable.Drawable first(Context c) {
        try (InputStream in = c.getAssets().open("opening.png")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b == null) return null;
            android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
            d.setFilterBitmap(true);
            return d;
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    private static Bitmap soft(Context c, String photo, float dark, boolean veil) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        if (!read(c, photo, o) || o.outWidth <= 0) return null;
        o.inJustDecodeBounds = false;
        for (o.inSampleSize = 1; o.outWidth / (o.inSampleSize * 2) >= W && o.outHeight / (o.inSampleSize * 2) >= H; ) o.inSampleSize *= 2;
        int ow = o.outWidth, oh = o.outHeight;
        Bitmap[] got = new Bitmap[1];
        try (InputStream in = open(c, photo)) { got[0] = in == null ? null : BitmapFactory.decodeStream(in, null, o); }
        if (got[0] == null) return null;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        float k = Math.max(W / (float) ow, H / (float) oh) * 1.03f, pw = ow * k, ph = oh * k;   // as the page lays it: over the whole screen, a quarter from its top, 3 % larger
        g.drawBitmap(got[0], null, new RectF((W - pw) / 2, (H - ph) * 0.26f, (W + pw) / 2, (H - ph) * 0.26f + ph), new Paint(Paint.FILTER_BITMAP_FLAG));
        got[0].recycle();
        int[] px = new int[W * H];
        b.getPixels(px, 0, W, 0, 0, W, H);
        b.setPixels(GlassStyle.blur(px, W, H, SOFT), 0, W, 0, 0, W, H);
        OpenShade.over(g, dark, veil);
        return b;
    }

    /** no longer than this for the home's photo */
    private static final long PHOTO_MS = 500;
    /** its own lock: this class's is held while a picture is made and written (keep), and early() is called on the main thread */
    private static final Object BEGUN = new Object();
    private static String begunName;
    private static int begunNo;
    private static java.util.concurrent.FutureTask<Bitmap> begun;
    private static final long EARLY_MS = 5_000;

    /**
     * R-1450: the photo of the home is begun with at the press (the home's word through ConfigProvider), or at the latest while the window is still being made
     * (HomeSaverActivity), so the first frame does not wait for it. One at a time; its number, for drop(). Let go after EARLY_MS if no window came for it.
     */
    static int early(Context c, String name, int w) {
        String of = HomePass.likely(name);
        final int no;
        synchronized (BEGUN) {
            if (begun != null && name.equals(begunName)) return begunNo;
            if (begun != null) begun.cancel(false);
            begun = of.isEmpty() ? null : read(c.getApplicationContext(), of, name, w);
            begunName = name;
            no = ++begunNo;
            if (begun == null) return no;
        }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> drop(no), EARLY_MS);   // the number alone: the photo itself would stay as long as this waits
        return no;
    }

    /** the start it was begun for is over, or never came: its photo goes at once */
    static void drop(int no) {
        synchronized (BEGUN) {
            if (no != begunNo || begun == null) return;
            begun.cancel(false);
            begun = null;
        }
    }

    /** the one that was begun, once, when it is this very name (their photos' revision is in it); nothing of it is kept here */
    private static java.util.concurrent.FutureTask<Bitmap> begun(String name) {
        synchronized (BEGUN) {
            java.util.concurrent.FutureTask<Bitmap> f = name.equals(begunName) ? begun : null;
            if (f == null && begun != null) begun.cancel(false);
            begun = null;
            return f;
        }
    }

    /** a thread made and started; false: this TV has no memory for one */
    private static boolean run(String name, Runnable what) {
        try { new Thread(what, name).start(); return true; } catch (OutOfMemoryError e) { return false; }
    }

    /** null: no thread could be made (a TV out of memory) */
    private static java.util.concurrent.FutureTask<Bitmap> read(Context c, String home, String name, int w) {
        final String rev = HomePass.revision(name);
        java.util.concurrent.FutureTask<Bitmap> f = new java.util.concurrent.FutureTask<>(() -> {
            Bitmap b = sharp(c, home, w);
            return b == null || rev != null && !Own.still(c, rev) ? null : b;   // asked after it was read: a delete in between moved another photo to this number
        });
        return run("saver-photo", f) ? f : null;
    }

    /** R-1450: for the photo our home was showing, half the screen's size is read (a quarter of the work), never from the network; null: not on this TV */
    private static Bitmap sharp(Context c, String home, int w) {
        try {
            String at = home.startsWith("/") ? HomePass.REPO + "assets/backgrounds" + home : home;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = PhotoCache.disk(c, at)) { if (in == null) return null; BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            o.inJustDecodeBounds = false;
            for (o.inSampleSize = 1; o.outWidth / (o.inSampleSize * 2) >= w / 2; ) o.inSampleSize *= 2;
            try (InputStream in = PhotoCache.disk(c, at)) { return in == null ? null : BitmapFactory.decodeStream(in, null, o); }
        } catch (Exception | OutOfMemoryError e) { return null; }
    }

    /**
     * R-1450 the home asks it before anything is pressed (ConfigProvider .../opening): {the clock's place in the page, how black, the shade}, when the screensaver would open on
     * this photo of the home with a clock of digits; null otherwise. Reads one small file.
     */
    static String[] forHome(Context c, String key, int w, int h) {
        if (!new Prefs(c).homePass()) return null;   // R-1692: off until it is chosen
        Seen s = new Seen();
        s.url = new Prefs(c).screenUrl(c, false);
        s.home = String.valueOf(key);
        s.zone = ZoneFix.zone(new Prefs(c).cityTz());
        if (!still(c, s)) return null;
        String url = s.url;
        String[] n = notes(c);
        String home = HomePass.address(key, url);
        float[] shade = HomePass.shade(n[2]);
        if (home.isEmpty() || shade == null || !n[0].equals(OpenClock.look(url, w, h))) return null;
        OpenClock clock = OpenClock.parse(n[1]);
        if (clock == null || clock.dial || !PhotoCache.here(c, home.startsWith("/") ? HomePass.REPO + "assets/backgrounds" + home : home)) return null;
        return new String[] {n[1], String.valueOf(shade[0]), shade[1] > 0 ? "1" : "0"};
    }

    /** the same bytes the page got a moment ago (the app's own photos, the kept ones, the person's, a pack's); an address that is none of these: nothing */
    private static InputStream open(Context c, String photo) {
        android.webkit.WebResourceResponse r = PhotoCache.serve(c, photo);
        return r == null ? null : r.getData();
    }

    private static boolean read(Context c, String photo, BitmapFactory.Options o) throws java.io.IOException {
        try (InputStream in = open(c, photo)) { if (in == null) return false; BitmapFactory.decodeStream(in, null, o); return true; }
    }
}
