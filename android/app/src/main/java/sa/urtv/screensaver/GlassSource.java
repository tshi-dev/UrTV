package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.View;

import java.io.InputStream;
import java.util.Calendar;

/**
 * The glass look's backdrop for this app's screens (the settings): the home app makes it once per photo and lends it through its
 * GlassProvider (signature permission sa.urtv.home.READ_GLASS). Read once per photo into one bitmap for the whole process; an
 * older home app, or none yet: Riyadh in the evening, which comes with this app (R-980: such a page stood on a plain colour).
 */
final class GlassSource {
    private GlassSource() { }

    static final Uri BACKDROP = Uri.parse("content://sa.urtv.home.glass/backdrop");

    private static Bitmap cached;            // the one bitmap of this process
    private static long cachedStamp = -1;
    private static float scrimDark = 0.95f, scrimLight = 0.95f;   // the glass look's, from an older home app without the bounds
    private static int hi = 0xFFFFFFFF, lo = 0xFF000000;            // the backdrop's bounds (GlassStyle.bounds): any look's veil comes from them
    private static boolean bounded;
    private static int homeLight = -1;      // what the home shows: 1 light, 0 dark, -1 not known

    /**
     * The home's answer: the stamp of its backdrop and the veils (one small query); the bitmap read again only when the stamp moved. Both are
     * cross-process work: only ever on a thread of its own (page starts one), and the lock is held for the assignments alone, so a screen's
     * draw on the UI thread never waits on the home.
     */
    private static void refresh(Context c) {
        long stamp = 0;
        float sd = 0, sl = 0;
        int hl = -1, hHi = 0, hLo = 0;
        boolean ok = false, hasBounds = false;
        try (Cursor q = c.getContentResolver().query(BACKDROP, null, null, null, null)) {
            if (q != null && q.moveToFirst()) {
                stamp = q.getLong(0);
                sd = q.getFloat(1);
                sl = q.getFloat(2);
                hl = q.getInt(3);
                int h = q.getColumnIndex("glass_hi"), l = q.getColumnIndex("glass_lo");
                hasBounds = h >= 0 && l >= 0;
                if (hasBounds) { hHi = q.getInt(h); hLo = q.getInt(l); }
                ok = true;
            }
        } catch (RuntimeException e) {   // no home app, an older one without the provider, or no permission
            stamp = 0;
        }
        long had;
        synchronized (GlassSource.class) {
            if (ok) { scrimDark = sd; scrimLight = sl; homeLight = hl; if (stamp != 0) { bounded = hasBounds; if (hasBounds) { hi = hHi; lo = hLo; } } }
            had = cached == null ? -1 : cachedStamp;
        }
        if (stamp == had) return;
        Bitmap bm = null;
        if (stamp != 0) {
            try (InputStream in = c.getContentResolver().openInputStream(BACKDROP)) {
                bm = in == null ? null : BitmapFactory.decodeStream(in);
            } catch (java.io.IOException | RuntimeException ignored) { }
        }
        int[] own = null;
        if (bm == null) try {   // none of the home's: ours, made as the home makes its own
            Bitmap small = PhotoGround.small(c, PhotoGround.DUSK);
            if (small != null) {
                int w = GlassStyle.W * 2, h = GlassStyle.H * 2;
                int[] px = new int[w * h];
                Bitmap.createScaledBitmap(small, w, h, true).getPixels(px, 0, w, 0, 0, w, h);
                px = GlassStyle.blur(GlassStyle.downscale(px, w, h), GlassStyle.W, GlassStyle.H);
                own = GlassStyle.bounds(px);
                bm = Bitmap.createBitmap(px, GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888);
                stamp = 0;
            }
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { /* the look's solid colour */ }
        synchronized (GlassSource.class) {
            cached = bm;
            cachedStamp = bm == null ? 0 : stamp;
            if (own != null) { bounded = true; hi = own[0]; lo = own[1]; }
        }
    }

    /** Light now? «المظهر» as kept here; automatic follows what the home shows, else the clock (6:00 to 18:30). */
    static boolean light(Context c) {
        String mode = new Prefs(c).appearance();
        if ("light".equals(mode)) return true;
        if (!"auto".equals(mode)) return false;
        if (homeLight >= 0) return homeLight == 1;
        Calendar now = Calendar.getInstance();
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        return m >= 6 * 60 && m < 18 * 60 + 30;
    }

    /** the veil this look needs over this backdrop; an older home app gives only the glass look's two, any other look the strongest (the lock is held) */
    private static float scrim(GlassStyle.Look l) {
        float s = rawScrim(l);
        return l.base == SLATE ? Math.max(s, bounded ? SeenVeil.least(l, hi, lo) : SeenVeil.MOST) : s;   // rc7: a page in the soft dark is the slate, not the photo's tint (docs/design/THEME.md); R-950: and the photo is seen in it
    }

    /** the soft dark's page colour */
    private static final int SLATE = 0xFF1E2126;

    private static float rawScrim(GlassStyle.Look l) {
        return bounded ? GlassStyle.scrimAlpha(hi, lo, l) : l == GlassStyle.DARK ? scrimDark : l == GlassStyle.LIGHT ? scrimLight : 0.95f;
    }

    /**
     * A screen's page: the backdrop under its veil, in the look of now. Returns that look, for the screen's own colours.
     * 4.4 QA-12/QA-13: it paints what this process already knows of the home's backdrop (the look's solid colour before the first answer) and
     * never asks the home on the UI thread; the home is asked on a thread, and when it brings another picture or veil the page is painted
     * again, under the same look (a look that changed meanwhile waits for the screen's next render, which calls this again).
     */
    static GlassStyle.Look page(final Activity a, final View root) { return page(a, root, 0); }

    /** 4.4 «كنبة» (docs/design/LAYOUT.md §10): the same one bitmap under a veil of the caller's own (`sheet`), so the scene shows through; 0: the look's page */
    private static android.graphics.drawable.Drawable drawn(Context c, Bitmap bm, GlassStyle.Look l, float scrim, int sheet) {
        if (sheet == 0) return GlassPaint.page(c, bm, l, scrim);
        android.graphics.drawable.ColorDrawable veil = new android.graphics.drawable.ColorDrawable(bm == null ? sheet | 0xFF000000 : sheet);
        if (bm == null) return veil;
        android.graphics.drawable.BitmapDrawable photo = new android.graphics.drawable.BitmapDrawable(c.getResources(), bm);
        photo.setFilterBitmap(true);
        photo.setGravity(android.view.Gravity.FILL);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {photo, veil});
    }

    static GlassStyle.Look page(final Activity a, final View root, final int sheet) {
        final GlassStyle.Look l = look(a);
        Bitmap bm;
        float scrim;
        synchronized (GlassSource.class) { bm = cached; scrim = scrim(l); }
        root.setBackground(drawn(a, bm, l, scrim, sheet));
        final Bitmap shown = bm;
        final float shownScrim = scrim;
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                refresh(app);
                final GlassStyle.Look now = look(app);
                final Bitmap bm2;
                final float scrim2;
                synchronized (GlassSource.class) { bm2 = cached; scrim2 = scrim(l); }
                if (now != l || (bm2 == shown && scrim2 == shownScrim)) return;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!a.isDestroyed() && !a.isFinishing()) root.setBackground(drawn(a, bm2, l, scrim2, sheet));
                    }
                });
            }
        }, "glass-refresh").start();
        return l;
    }

    /** A page in another look, for the previews of «المظهر»: the same one bitmap under the veil that look needs (no copy; what the screen's page last learned from the home). */
    static android.graphics.drawable.Drawable pageIn(Context c, GlassStyle.Look l) {
        Bitmap bm;
        float scrim;
        synchronized (GlassSource.class) { bm = cached; scrim = scrim(l); }
        return GlassPaint.page(c, bm, l, scrim);
    }

    /** The look of now: «المظهر ← الشكل» (Prefs.look, glass when unknown) in the light or the dark of now. */
    static GlassStyle.Look look(Context c) { return GlassStyle.of(new Prefs(c).look(), light(c)); }
}
