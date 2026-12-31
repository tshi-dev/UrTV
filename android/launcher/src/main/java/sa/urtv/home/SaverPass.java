package sa.urtv.home;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * R-1450 (the owner's yes to test44/saver45/6-home-to-saver.mp4): the home and the screensaver as one screen. «شاشة التوقف» starts at once, as before; while Android brings it, the photo
 * stays, the apps and the words sink and fade, and the small clock grows into the place it has in the screensaver, whose first frame is this very picture (SaverOpening). It is one view
 * over the home, gone when the home is left; nothing of the home is changed but where its page stands. What the screensaver would do is asked beforehand, on a thread; any doubt: as always.
 */
final class SaverPass {
    static final String ACTIVITY = "HomeSaverActivity", PHOTO = "home_photo";
    /** of the way: where the page is gone, and where the clock begins to grow */
    private static final float PAGE_OUT = 0.36f, CLOCK_FROM = 0.14f;
    static final long MS = 360, FRESH_MS = 15 * 60_000L, LEFT_MS = 3_500;

    /** what the screensaver said about one photo */
    private static final class Said { String key; int w, h; long at; OpenClock clock; float dark; boolean veil; }

    /** what the home shows at the press */
    static final class Now {
        Bitmap photo; String key, url, hour, minute, word; int minutes;
        /** the header's clock and its «ص», or null: a home with a clock of its own; the screensaver's comes in at its place then */
        TextView clock, small;
        /** what sinks */
        View page;
        FrameLayout root;
    }

    private volatile Said said;
    private volatile int asks;
    private Moment on;
    private Runnable undo;

    /** what the screensaver is told: whether it is night here (it shows only dark photos then, as the home does) and by which Fajr and Isha, and the photo; read in HomePass */
    static String name(String key, boolean night, long fajr, long isha) { return key == null ? null : (night ? "n:" : "d:") + Math.max(0, fajr) + ":" + Math.max(0, isha) + ":" + key; }

    /** a thread made and started; false: this TV has no memory for one */
    private static boolean run(String name, Runnable what) {
        try { new Thread(what, name).start(); return true; } catch (OutOfMemoryError e) { return false; }
    }

    /** off the UI thread: whether the screensaver would open on this photo, and where its clock stands */
    void ask(Context c, String key, int w, int h) {
        final Context app = c.getApplicationContext();
        final int mine = ++asks;
        if (key == null) { said = null; return; }
        said = null;   // the answer before it is not of this question
        run("saver-pass", () -> {   // no thread: no answer, so the start of before
            Said s = null;
            try (Cursor q = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().query(at(key, w, h).build(), null, null, null, null)) {
                if (q != null && q.moveToFirst() && q.getColumnIndex("veil") >= 0) {   // an older screensaver answers everything with its settings: no such column
                    s = new Said();
                    s.key = key; s.w = w; s.h = h; s.at = SystemClock.elapsedRealtime();
                    s.clock = OpenClock.parse(q.getString(q.getColumnIndex("clock")));
                    s.dark = Float.parseFloat(q.getString(q.getColumnIndex("dark")));
                    s.veil = "1".equals(q.getString(q.getColumnIndex("veil")));
                    if (s.clock == null || s.clock.dial || !(s.dark >= 0 && s.dark <= 1)) s = null;
                }
            } catch (RuntimeException e) { s = null; }
            if (mine == asks) said = s;
        });
    }

    private static Uri.Builder at(String key, int w, int h) { return Uri.parse("content://sa.urtv.screensaver.config/opening").buildUpon().appendQueryParameter("photo", key).appendQueryParameter("w", "" + w).appendQueryParameter("h", "" + h); }

    /** the press, on a thread beside the start: the screensaver begins with the photo before its window is made. Nobody waits for it; without it the window begins with it itself */
    private static void hurry(Context c, String key, int w, int h) {
        final Context app = c.getApplicationContext();
        run("saver-pass-hurry", () -> {
            try (Cursor q = app.getContentResolver().query(at(key, w, h).appendQueryParameter("go", "1").build(), null, null, null, null)) { }
            catch (RuntimeException e) { }
        });
    }

    /** it can go from here: the screensaver knows this very photo, on this size of screen, and said so not long ago */
    boolean ready(String key, int w, int h) {
        Said s = said;
        return on == null && undo == null && s != null && s.key.equals(key) && s.w == w && s.h == h && SystemClock.elapsedRealtime() - s.at < FRESH_MS;
    }

    boolean running() { return undo != null; }

    /** the home was left */
    void forget() { asks++; said = null; }

    /** R-1757: the keys that would act on the home under the move; the volume and the TV's own keys go on */
    static boolean holds(int key) {
        return key >= KeyEvent.KEYCODE_DPAD_UP && key <= KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU;
    }

    /** the press: the move begins as soon as its letters are made (a thread); the screensaver is started by the caller, without waiting. false: no thread could be made, nothing is changed */
    boolean begin(final Activity a, final Now n) {
        final Said s = said;
        final int w = n.root.getWidth(), h = n.root.getHeight();
        final List<OpenClock.Letter> from = letters(n);
        final boolean[] over = {false};
        final int was = n.clock == null ? 0 : n.clock.getVisibility(), wasSmall = n.small == null ? 0 : n.small.getVisibility();
        undo = () -> {
            over[0] = true;
            n.root.removeCallbacks(late);
            if (on != null) { on.stop(); n.root.removeView(on); on = null; }
            n.page.animate().cancel();
            n.page.setTranslationY(0);
            if (n.clock != null && n.clock.getVisibility() == View.INVISIBLE) n.clock.setVisibility(was);
            if (n.small != null && n.small.getVisibility() == View.INVISIBLE) n.small.setVisibility(wasSmall);
        };
        n.root.postDelayed(late, LEFT_MS);   // the screensaver did not come: the home as it was
        boolean goes = run("saver-pass-letters", () -> {
            final Moment m;
            try { m = new Moment(a, n, s, from, w, h); }
            catch (RuntimeException | OutOfMemoryError e) { return; }   // no letters or no memory: the screensaver comes as always
            a.runOnUiThread(() -> {
                if (over[0] || a.isDestroyed()) return;
                on = m;
                if (n.clock != null && m.moves()) { n.clock.setVisibility(View.INVISIBLE); if (n.small != null && n.small.getVisibility() == View.VISIBLE) n.small.setVisibility(View.INVISIBLE); }
                n.root.addView(m, new FrameLayout.LayoutParams(-1, -1));
                n.page.animate().translationY(h * 0.045f).setDuration(Math.round(MS * PAGE_OUT)).setInterpolator(new PathInterpolator(0.4f, 0f, 1f, 1f)).start();
                m.start();
            });
        });
        if (!goes) { end(); return false; }
        hurry(a, n.key, w, h);
        return true;
    }

    private final Runnable late = this::end;

    /** the home as it was; harmless when nothing runs */
    void end() {
        Runnable u = undo;
        undo = null;
        if (u != null) u.run();
    }

    /** the header's clock letter by letter where it stands on the screen, in the order the screensaver has them; null: no such clock, or it is not on the screen */
    private static List<OpenClock.Letter> letters(Now n) {
        if (n.clock == null || !n.clock.isShown() || n.clock.getLayout() == null || n.clock.getAlpha() < 1f) return null;
        List<OpenClock.Letter> out = new ArrayList<>();
        int[] root = new int[2], at = new int[2];
        n.root.getLocationInWindow(root);
        n.clock.getLocationInWindow(at);
        String t = n.clock.getText().toString();
        float x = at[0] - root[0] + n.clock.getTotalPaddingLeft() + n.clock.getLayout().getLineLeft(0), y = at[1] - root[1] + n.clock.getBaseline(), size = n.clock.getTextSize();
        if (y - size < 0 || y > n.root.getHeight()) return null;   // the page is scrolled
        for (int i = 0; i < t.length(); i++) out.add(new OpenClock.Letter(t.substring(i, i + 1), x + n.clock.getPaint().measureText(t, 0, i), y, size, n.clock.getCurrentTextColor()));
        if (n.word.isEmpty()) return out;
        if (n.small == null || !n.small.isShown() || n.small.getLayout() == null) return null;
        n.small.getLocationInWindow(at);
        OpenClock.Letter word = new OpenClock.Letter(n.word, at[0] - root[0] + n.small.getTotalPaddingLeft() + n.small.getLayout().getLineLeft(0), at[1] - root[1] + n.small.getBaseline(), n.small.getTextSize(), n.small.getCurrentTextColor());
        out.add("AM".equals(n.word) || "PM".equals(n.word) ? out.size() : 0, word);
        return out;
    }

    /** the picture between the two: 0 is the home as it stands, 1 the first frame of the screensaver */
    static final class Moment extends View {
        private final Bitmap photo, shade;
        private final List<OpenClock.Letter> from, to;
        private final List<OpenStamp> stamps = new ArrayList<>();
        private final float dim;
        private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final PathInterpolator grow = new PathInterpolator(0.3f, 0.3f, 0.2f, 1f);
        private ValueAnimator go;
        private float t;

        private Moment(Context c, Now n, Said s, List<OpenClock.Letter> home, int w, int h) {
            super(c);
            photo = n.photo;
            shade = OpenShade.of(s.dark, s.veil);
            dim = OpenClock.dimPass(n.url, n.minutes);
            Typeface face = Typeface.createFromAsset(c.getAssets(), "fonts/" + s.clock.font + ".otf");
            ink.setTypeface(face);
            ink.setFontFeatureSettings("tnum");
            Paint p = new Paint(ink);
            p.setTypeface(face);
            p.setTextSize(200);
            to = s.clock.letters(n.hour, n.minute, n.word, w, h, x -> p.measureText(x) / 200);
            from = "ThmanyahDisplay-Bold".equals(s.clock.font) && same(home, to) ? home : null;   // letters of another cut do not grow into these: they come in where they stand
            for (OpenClock.Letter l : to) stamps.add(l.size > OpenStamp.FROM ? OpenStamp.of(l, face) : null);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private static boolean same(List<OpenClock.Letter> a, List<OpenClock.Letter> b) {
            if (a == null || a.size() != b.size()) return false;
            for (int i = 0; i < a.size(); i++) if (!a.get(i).text.equals(b.get(i).text)) return false;   // the minute that has just turned, too
            return true;
        }

        boolean moves() { return from != null; }

        void start() {
            go = ValueAnimator.ofFloat(0f, 1f);
            go.setDuration(MS);
            go.setInterpolator(null);
            go.addUpdateListener(a -> at((float) a.getAnimatedValue()));
            go.start();
        }

        void stop() { if (go != null) go.cancel(); }

        void at(float now) { t = now; invalidate(); }

        @Override protected void onDraw(Canvas g) {
            int w = getWidth(), h = getHeight();
            float a = Math.min(1f, t / PAGE_OUT), k = grow.getInterpolation(Math.max(0f, (t - CLOCK_FROM) / (1 - CLOCK_FROM)));   // the words fade first: the clock does not grow over them
            float[] f = OpenShade.frame(photo.getWidth(), photo.getHeight(), w, h, k);
            pic.setAlpha(Math.round(a * 255));
            r.set(f[0], f[1], f[2], f[3]);
            if (!photo.isRecycled()) g.drawBitmap(photo, null, r, pic);
            r.set(0, 0, w, h);
            g.drawBitmap(shade, null, r, pic);
            for (int i = 0; i < to.size(); i++) {
                OpenClock.Letter e = to.get(i), l = from == null ? e : from.get(i).to(e, k);
                int color = from == null ? Math.round((e.color >>> 24) * a) << 24 | e.color & 0xFFFFFF : mix(from.get(i).color, e.color, k);
                l = new OpenClock.Letter(l.text, l.x, l.base, l.size, color);
                OpenStamp s = stamps.get(i);
                if (s != null && l.size > OpenStamp.FROM) { s.draw(g, l, ink); continue; }
                ink.setTextSize(l.size);
                ink.setColor(color);
                ink.setShadowLayer(OpenStamp.reach(l.size), 0, l.size * OpenStamp.DROP, OpenStamp.SHADE);
                g.drawText(l.text, l.x, l.base, ink);
            }
            if (dim > 0) g.drawColor(Math.round(dim * a * 255) << 24);
        }

        static int mix(int a, int b, float k) {
            int c = 0;
            for (int s = 24; s >= 0; s -= 8) c |= Math.round((a >>> s & 255) * (1 - k) + (b >>> s & 255) * k) << s;
            return c;
        }
    }
}
