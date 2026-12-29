package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.InputStream;

/**
 * 4.4 «شاشتك»: the home with a choice on it, drawn light: a real photo of ours, the clock, the cards by their names and the apps' row, in the shape the choice gives. It stands under the large
 * screen as the small picture of a choice, and on the large screen while the focus is on one that has no picture of its own (the home app draws the real one, and it is shown again
 * as soon as the focus is back on the row). No card's own words are drawn, so nothing here can be wrong or old. Drawn off the UI thread, in 1920 x 1080 units.
 */
final class ScreenSketch {
    private ScreenSketch() { }

    static final class Spec {
        String layout, bg, clock, apps, light;   // Prefs' own words for them
        String[] cards = {};                     // the cards' names, as shown
        int lit = -1;                            // the card the choice is about
        String time = "", sit = SitSize.USUAL;   // «مكان جلوسك»
        boolean calm;                            // «ألوان الأيقونات»: one colour for all
        int glass = -1;                          // R-1420 «زجاج البطاقات»: its level, -1: the look's own
        boolean natural, fit, wide;              // R-1561 «رَحب»: its clock, its bar as wide as the apps, its icons
        String key() { return layout + "|" + bg + "|" + clock + "|" + apps + "|" + light + "|" + android.text.TextUtils.join(",", cards) + "|" + lit + "|" + time + "|" + sit + calm + glass + natural + fit + wide; }
    }

    static final String PHOTO = "backgrounds/LAj90eAXOZA.jpg", SCENE = "scenes/saudi/riyadh.jpg";

    /** null when the TV has no room for it: the place stays as it was */
    static Bitmap draw(Context c, int w, Spec s, Typeface display, Typeface medium) {
        Bitmap photo = null;
        try {
            Bitmap out = Bitmap.createBitmap(w, w * 9 / 16, Bitmap.Config.RGB_565);
            photo = read(c, "scenes".equals(s.bg) ? SCENE : PHOTO, w);
            weak = Prefs.lowRam(c);
            Canvas v = new Canvas(out);
            v.scale(w / 1920f, w / 1920f);
            if ("auto".equals(s.light)) {   // by the day: one half light, the other dark
                one(v, photo, s, false, display, medium);
                v.save();
                v.clipRect(0, 0, 960, 1080);
                one(v, photo, s, true, display, medium);
                v.restore();
            } else one(v, photo, s, "light".equals(s.light), display, medium);
            return out;
        } catch (RuntimeException | OutOfMemoryError e) { return null; }
        finally { if (photo != null) photo.recycle(); }
    }

    /** a picture of ours at about {@code w} px wide, RGB_565; null when it cannot be read */
    static Bitmap read(Context c, String path, int w) {
        if (path.startsWith("savers/") && !path.startsWith("savers/en/") && S.en()) {   // R-1479: an English page showed the Arabic screensaver
            Bitmap en = read(c, "savers/en/" + path.substring(7), w);
            if (en != null) return en;
        }
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getAssets().open(path)) { BitmapFactory.decodeStream(in, null, o); }
            int n = 1;
            while (o.outWidth / (n * 2) >= w) n *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = n;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream in = c.getAssets().open(path)) { return BitmapFactory.decodeStream(in, null, o); }
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    private static final int[] TILES = {0xFFD9A441, 0xFF2F6FDE, 0xFF7A4FD0, 0xFFE08A2E, 0xFF1F8A9E, 0xFF4B5A6B, 0xFFB0568F};

    private static void one(Canvas v, Bitmap photo, Spec s, boolean light, Typeface display, Typeface medium) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        v.drawColor(light ? 0xFFECEDEF : 0xFF1E2126);
        if (photo != null) {
            float k = Math.max(1920f / photo.getWidth(), 1080f / photo.getHeight());
            int w = Math.round(1920 / k), h = Math.round(1080 / k), x = (photo.getWidth() - w) / 2, y = (photo.getHeight() - h) / 2;
            v.drawBitmap(photo, new Rect(x, y, x + w, y + h), new RectF(0, 0, 1920, 1080), p);
        }
        int veil = light ? 0xF5F6F8 : 0x0A0C12;
        v.drawColor(light ? 0x66F5F6F8 : 0x330A0C12);
        p.setShader(new LinearGradient(0, 480, 0, 1080, veil, veil | 0xB3000000, Shader.TileMode.CLAMP));
        v.drawRect(0, 480, 1920, 1080, p);
        p.setShader(null);
        int ink = light ? 0xFF14161A : 0xFFFFFFFF, sub = light ? 0x8014161A : 0x99FFFFFF, panel = light ? 0x9EFFFFFF : 0x59262A30, lit = light ? 0xFFFFFFFF : 0x80FFFFFF;
        final float letters = SitSize.words(s.sit), things = SitSize.things(s.sit);
        boolean couch = "couch".equals(s.layout), glass = "glass".equals(s.clock) || couch;

        p.setTypeface(display);
        p.setColor(glass ? (light ? 0xCC14161A : 0xCCFFFFFF) : ink);
        p.setTextSize(glass ? s.natural ? 250 : 330 : 150 * letters);
        p.setTextAlign(glass ? Paint.Align.CENTER : Paint.Align.RIGHT);
        v.drawText(s.time, glass ? 960 : 1795, glass ? s.natural ? 350 : 380 : 270, p);
        p.setColor(sub);
        if (!glass) { box(v, p, 1455, 320, 1795, 340, 10); box(v, p, 1595, 362, 1795, 380, 9); }

        int cards = Math.min(3, s.cards.length), top = couch ? 520 : 440;
        int[] sheet = s.glass >= 0 && cards > 0 && !weak ? sheet(photo, light, s.glass) : null;
        for (int i = 0; i < cards; i++) {
            int r = 1795 - i * 560;
            boolean on = i == s.lit;
            if (s.glass >= 0 && !on) glass(v, p, sheet, r - 530, top, r, top + 230 * Math.min(1.1f, things), 34, s.glass);
            else { p.setColor(on ? lit : panel); box(v, p, r - 530, top, r, top + 230 * Math.min(1.1f, things), 34); }
            int words = on && !light ? 0xFF16140F : s.glass >= 0 && !on ? 0xFFFFFFFF : ink;
            p.setColor(words);
            p.setTypeface(medium);
            p.setTextAlign(Paint.Align.RIGHT);
            float size = 46 * letters;
            p.setTextSize(size);
            while (size > 26 && p.measureText(s.cards[i]) > 470) p.setTextSize(--size);
            v.drawText(s.cards[i], r - 30, top + 78, p);
            p.setColor((words & 0x00FFFFFF) | 0x66000000);
            box(v, p, r - 380, top + 122, r - 30, top + 142, 10);
            box(v, p, r - 260, top + 168, r - 30, top + 186, 9);
        }

        String apps = couch ? "icons" : s.apps;
        boolean tv = "glass".equals(apps), icons = "icons".equals(apps), tiles = "tiles".equals(apps);
        int n = couch && s.wide ? 5 : icons ? 7 : tiles ? 6 : 5, gap = couch && s.wide ? 34 : icons ? 70 : 26, h = icons ? 136 : 160, w = couch && s.wide ? 242 : icons ? 136 : (1610 - gap * (n - 1)) / n;
        if (things != 1f) { h = Math.round(h * things); w = Math.round(w * things); n = Math.min(n + (things < 1f ? 1 : 0), (1610 + gap) / (w + gap)); }
        int start = 1920 / 2 + (n * w + (n - 1) * gap) / 2, end = couch && s.fit ? Math.min(1795, start + 40) : 1795;
        p.setColor(tv ? (light ? 0xCCFFFFFF : 0x73FFFFFF) : panel);
        box(v, p, 1920 - end, 770, end, 985, tv ? 56 : 34);
        for (int i = 0; i < n; i++) {
            int r = start - i * (w + gap), grow = i == 0 ? 10 : 0, y = 877 - h / 2;
            p.setColor(s.calm ? 0xFF34383E : tiles || tv ? TILES[i % TILES.length] : 0xFFF4F4F2);
            box(v, p, r - w - grow, y - grow, r + grow, y + h + grow, icons || tv ? 38 : 18);
            if (tiles || tv) { p.setColor(0xE6FFFFFF); v.drawCircle(r - w / 2f, 877, 30, p); continue; }
            p.setColor(s.calm ? 0xFFF4F4F2 : TILES[(i + 1) % TILES.length]);
            v.drawCircle(icons ? r - w / 2f : r - 58, 877, 32, p);
            if (!icons) { p.setColor(s.calm ? 0xB3F4F4F2 : 0xB316140F); box(v, p, r - w + 36, 866, r - 110, 888, 11); }
        }
    }

    private static volatile boolean weak;

    /** R-1420: the very glass of the home (LiquidGlass) under the sketch's cards; {@code sheet} null (a weak TV, no photo): its plain block, as the home has it there */
    private static int[] sheet(Bitmap photo, boolean light, int level) {
        if (photo == null) return null;
        Bitmap b = Bitmap.createBitmap(LiquidGlass.W, LiquidGlass.H, Bitmap.Config.ARGB_8888);
        float k = Math.max(LiquidGlass.W / (float) photo.getWidth(), LiquidGlass.H / (float) photo.getHeight()), w = photo.getWidth() * k, h = photo.getHeight() * k;
        Canvas c = new Canvas(b);
        c.drawBitmap(photo, null, new RectF((LiquidGlass.W - w) / 2, (LiquidGlass.H - h) / 2, (LiquidGlass.W + w) / 2, (LiquidGlass.H + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[LiquidGlass.W * LiquidGlass.H];
        b.getPixels(px, 0, LiquidGlass.W, 0, 0, LiquidGlass.W, LiquidGlass.H);
        b.recycle();
        return LiquidGlass.sheet(px, LiquidGlass.W, LiquidGlass.H, level);
    }

    private static void glass(Canvas v, Paint p, int[] sheet, float l, float t, float r, float b, float radius, int level) {
        if (sheet == null) { p.setColor(GlassStyle.CARD_BLOCKS[level]); box(v, p, l, t, r, b, radius); return; }
        int w = LiquidGlass.size(r - l), h = LiquidGlass.size(b - t);
        Bitmap c = Bitmap.createBitmap(LiquidGlass.card(sheet, LiquidGlass.W, LiquidGlass.H, l, t, r, b, radius, level, w, h), w, h, Bitmap.Config.ARGB_8888);
        android.graphics.BitmapShader s = new android.graphics.BitmapShader(c, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale((r - l) / w, (b - t) / h);
        m.postTranslate(l, t);
        s.setLocalMatrix(m);
        p.setColor(0xFF000000);
        p.setShader(s);
        box(v, p, l, t, r, b, radius);
        p.setShader(null);
    }

    private static void box(Canvas v, Paint p, float l, float t, float r, float b, float radius) { v.drawRoundRect(new RectF(l, t, r, b), radius, radius, p); }
}
