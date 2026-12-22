package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * The home in small, drawn by the app itself before a choice is made: this TV's own picture (the scene or the photo that is on it), its clock of now, its own apps and words, by the
 * same numbers (CouchPlan) and the same clock and glass (CouchStage, CouchGlass) as the home. Off the UI thread: one bitmap comes out, nothing is kept.
 */
final class HomeMini {
    /** the size it is made at; the pages show it smaller or as it is */
    static final int W = 960, H = 540;
    private static final float K = H / 1080f;

    private final Context c;
    private final ConfigSnapshot cfg;
    private final Typeface light, regular, medium;
    private final boolean pale;   // the home is in its light
    private final CouchStage.Still still;
    private final String day, shortDay;   // with the Hijri date, and without it

    /** reads the picture and makes the clock; off the UI thread */
    HomeMini(Context context, ConfigSnapshot cfg) {
        c = context.getApplicationContext();
        this.cfg = cfg;
        light = font(c, "Light");
        regular = font(c, "Regular");
        medium = font(c, "Medium");
        pale = GlassSource.light(c);
        String tz = cfg.cityZone() == null ? java.util.TimeZone.getDefault().getID() : cfg.cityZone()[1];
        Calendar now = ClockZone.at(System.currentTimeMillis(), tz);
        String time = ClockText.face(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), cfg.clock24(), Digits.latin());
        boolean photos = !"scenes".equals(cfg.homeBg);
        still = CouchStage.still(c, cfg, false, photos ? photo() : null, time, light, W, H);
        day = day(now, tz, DateNum.hijriOff(cfg.fragment));
        shortDay = day(now, tz, true);
    }

    /** Thmanyah in Light, Regular or Medium, for the pages drawn here */
    static Typeface font(Context c, String weight) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-" + weight + ".otf"); } catch (RuntimeException e) { return Typeface.create("sans-serif", Typeface.NORMAL); }
    }

    private String day(Calendar now, String tz, boolean noHijri) { return Digits.of(CouchDate.line(now, tz, HijriShift.fromFragment(cfg.fragment), MonthNames.levant(cfg.fragment), noHijri, S.en())); }

    /** the home's own photo: the small copy it keeps of the last one, else the first that comes with the app */
    private Bitmap photo() {
        Bitmap b = null;
        File f = new File(c.getFilesDir(), "wall-small.webp");
        try {
            if (f.isFile()) b = BitmapFactory.decodeFile(f.getPath());
            if (b == null) {
                String[] all = c.getAssets().list("wallpapers");
                if (all == null || all.length == 0) return null;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                try (InputStream in = c.getAssets().open("wallpapers/" + all[0])) { b = BitmapFactory.decodeStream(in, null, o); }
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
        return b;
    }

    /** the favourites as the home has them, installed ones only, {@code n} at most: each as the row draws it */
    static List<Bitmap> icons(Context c, int n, int size, boolean light) {
        List<Bitmap> out = new ArrayList<>();
        Map<String, String> apps = Dock.launchable(c);
        for (String p : Dock.shown(c, apps)) {
            if (out.size() == n) break;
            Bitmap b = null;
            String face = CouchFaces.face(p);
            if (face != null) try (InputStream in = c.getAssets().open(CouchFaces.asset(face))) { b = BitmapFactory.decodeStream(in); } catch (IOException | RuntimeException | OutOfMemoryError e) { b = null; }
            if (b == null) try { b = GlassArt.appIcon(AppArt.icon(c, p, apps.get(p), size * 2, light), size * 2); } catch (RuntimeException | OutOfMemoryError e) { b = null; }
            if (b != null) out.add(b);
        }
        return out;
    }

    /** «الوضع البسيط»: the clock, the day with what was kept, {@code icons} and the settings' gear; {@code match}: the line over them (null: none) */
    Bitmap simple(String after, String match, List<Bitmap> icons) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        back(g);
        words(g, (CleanMode.shortDay(c) ? shortDay : day) + after);
        row(g, icons, 0, false);
        if (match != null) {
            Paint p = ink(medium, CouchPlan.LINE, CouchPlan.ink(pale));
            float w = Math.min(p.measureText(match) + 60 * K, W - 2 * CouchPlan.SIDE * K), h = CouchPlan.LINE_H * K, foot = H - (CouchPlan.CARD_BOTTOM + 12) * K;
            RectF r = new RectF((W - w) / 2, foot - h, (W + w) / 2, foot);
            glass(g, r, h / 2, CouchPlan.CARD);
            middle(g, match, W / 2f, r.centerY(), p);
        }
        return b;
    }

    /** the picture, the clock in it and the shades: what every layout stands on */
    private void back(Canvas g) {
        if (still == null) { g.drawColor(0xFF1E2126); return; }
        Bitmap ph = still.photo;
        float k = Math.max(W / (float) ph.getWidth(), H / (float) ph.getHeight());
        float w = ph.getWidth() * k, h = ph.getHeight() * k;
        g.drawBitmap(ph, null, new RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
        CouchClock.paint(g, still.art, W, H);
        CouchShade shade = new CouchShade();
        shade.setBounds(new Rect(0, 0, W, H));
        shade.set(still.baked.tint, still.baked.top, 0);
        shade.draw(g);
    }

    private Paint ink(Typeface t, float size, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(t);
        p.setTextSize(size * K);
        p.setColor(color);
        return p;
    }

    /** one line, its middle at (x, y) */
    private static void middle(Canvas g, String s, float x, float y, Paint p) {
        p.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics m = p.getFontMetrics();
        g.drawText(s, x, y - (m.ascent + m.descent) / 2, p);
    }

    /** the line over the clock, white or dark as the home chooses it for this picture */
    private void words(Canvas g, String line) {
        boolean dark = still != null && still.baked.dark;
        Paint p = ink(regular, CouchPlan.DATE, dark ? 0xFF000000 | CouchPlan.INK : 0xFFFFFFFF);
        p.setShadowLayer(12 * K, 0, dark ? 0 : 2 * K, dark ? 0x66FFFFFF : 0x73000000);
        middle(g, line, W / 2f, (CouchPlan.DATE_TOP + CouchPlan.DATE / 2f) * K, p);
    }

    private void glass(Canvas g, RectF r, float radius, int kind) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap blur = still == null ? null : still.baked.blur;
        int tint = still == null ? CouchPlan.tint(null) : still.baked.tint;
        if (blur != null) {
            BitmapShader s = new BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(W / (float) blur.getWidth(), H / (float) blur.getHeight());
            s.setLocalMatrix(m);
            p.setShader(s);
            g.drawRoundRect(r, radius, radius, p);
            p.setShader(null);
        }
        p.setColor(blur == null ? CouchPlan.flat(kind, tint, pale) : CouchPlan.fill(kind, tint, pale));
        g.drawRoundRect(r, radius, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(CouchPlan.line(pale));
        g.drawRoundRect(new RectF(r.left + .5f, r.top + .5f, r.right - .5f, r.bottom - .5f), radius, radius, p);
    }

    /** the apps and the settings' gear, the first of them under the focus as the home starts */
    private void row(Canvas g, List<Bitmap> icons, int cards, boolean tray) {
        int n = icons.size() + 1;
        int[] t = CouchPlan.tray(n, cards);
        float top = H - (CouchPlan.TRAY_BOTTOM + CouchPlan.TRAY_H) * K, w = n * CouchPlan.ICON + (n - 1) * t[2];
        if (tray) glass(g, new RectF(t[0] * K, top, (t[0] + t[1]) * K, top + CouchPlan.TRAY_H * K), CouchPlan.TRAY_RADIUS * K, CouchPlan.TRAY);
        for (int i = n - 1; i >= 0; i--) {   // the focused one last: over its neighbour
            float at = (1920 - w) / 2 + (Dir.rtl() ? n - 1 - i : i) * (CouchPlan.ICON + t[2]);
            RectF r = new RectF(at * K, top + CouchPlan.TRAY_Y * K, (at + CouchPlan.ICON) * K, top + (CouchPlan.TRAY_Y + CouchPlan.ICON) * K);
            if (i == 0) {
                float grow = r.width() * (CouchPlan.FOCUS - 1) / 2;
                r.inset(-grow, -grow);
                r.offset(0, -CouchPlan.LIFT * K);
            }
            if (i == n - 1) gear(g, r); else icon(g, icons.get(i), r, i == 0);
        }
    }

    private static void icon(Canvas g, Bitmap b, RectF r, boolean focused) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(r.width() / b.getWidth(), r.height() / b.getHeight());
        m.postTranslate(r.left, r.top);
        s.setLocalMatrix(m);
        p.setShader(s);
        float radius = CouchPlan.ICON_RADIUS * K * r.width() / (CouchPlan.ICON * K);
        g.drawRoundRect(r, radius, radius, p);
        if (!focused) return;
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(CouchPlan.RING * K);
        p.setColor(0xEBFFFFFF);
        float in = CouchPlan.RING * K / 2;
        g.drawRoundRect(new RectF(r.left + in, r.top + in, r.right - in, r.bottom - in), radius - in, radius - in, p);
    }

    private void gear(Canvas g, RectF r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CouchPlan.tile(pale));
        g.drawRoundRect(r, CouchPlan.ICON_RADIUS * K, CouchPlan.ICON_RADIUS * K, p);
        Drawable d = c.getDrawable(R.drawable.ic_settings).mutate();
        d.setTint(CouchPlan.ink(pale));
        int in = Math.round(32 * K);
        d.setBounds(Math.round(r.left) + in, Math.round(r.top) + in, Math.round(r.right) - in, Math.round(r.bottom) - in);
        d.draw(g);
    }
}
