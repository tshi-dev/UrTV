package sa.urtv.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «كنبة» (docs/design/LAYOUT.md §10): the look's one glass, for the cards, the tray and the round button. The scene is made small, shaded as the photo is and
 * blurred ONCE when it comes (bake(), off the UI thread), and every pane draws its own piece of that one small picture under the look's tint and a fine
 * line; nothing is blurred again while a scene stays. When the scene changes the panes fade with it. A weak TV: a flat tint, no picture at all.
 */
final class CouchGlass {
    /** a scene's glass: its small blurred picture (null on a weak TV) and its own dark */
    static final class Baked {
        final Bitmap blur;
        final int tint;
        final boolean dark;   // the words at the top are dark over it (a pale sky), and how strong the shade behind them is (CouchPlan.top)
        final float top, lift;   // lift: what the digits need over a bright sky (CouchPlan.sky)
        Baked(Bitmap blur, int tint) { this(blur, tint, new float[] {0, 0, CouchPlan.SHADE_TOP}); }
        java.lang.ref.WeakReference<Bitmap> photo;   // R-1420: the picture itself, for as long as the stage shows it: the cards' own glass is made from it
        Baked of(Bitmap b) { photo = new java.lang.ref.WeakReference<>(b); return this; }
        boolean night;   // 4.4 «صور ليلية»: the words over it are in the soft white (CouchHome, TvosHome); set as it is made
        final int[] seen, soft;   // «tvOS» (TvosHome.bake): the photo under its shade, small, as it is and blurred, to measure words on; null in «كنبة»
        Baked(Bitmap blur, int tint, float[] sky) { this(blur, tint, sky, null, null); }
        Baked(Bitmap blur, int tint, int[] seen, int[] soft) { this(blur, tint, new float[] {0, 0, 0}, seen, soft); }
        private Baked(Bitmap blur, int tint, float[] sky, int[] seen, int[] soft) { this.blur = blur; this.tint = tint; lift = sky[0]; dark = sky[1] > 0; top = sky[2]; this.seen = seen; this.soft = soft; }
    }

    /** a look's own glass: what lies over the blurred picture, over a weak TV's bare photo, the fine line, and what lies under the first (0: nothing) so that words on it read */
    interface Skin {
        int fill(int kind, int tint, boolean light);
        int flat(int kind, int tint, boolean light);
        int line(boolean light);
        int under(Baked b, int kind, boolean light, float[] box);   // box: the pane, px of 1920 x 1080
    }

    private static final Skin COUCH = new Skin() {
        @Override public int fill(int kind, int tint, boolean light) { return CouchPlan.fill(kind, tint, light); }
        @Override public int flat(int kind, int tint, boolean light) { return CouchPlan.flat(kind, tint, light); }
        @Override public int line(boolean light) { return CouchPlan.line(light); }
        @Override public int under(Baked b, int kind, boolean light, float[] box) { return 0; }
    };

    private final Skin skin;
    private final boolean flat;
    private final List<Pane> panes = new ArrayList<>();
    private Baked now = new Baked(null, CouchPlan.tint(null)), was;
    private Shader nowShader, wasShader;
    private float mix = 1f;
    private boolean light;
    private ValueAnimator fade;

    CouchGlass(boolean weak) { this(weak, COUCH); }
    CouchGlass(boolean weak, Skin skin) { flat = weak; this.skin = skin; }

    Baked now() { return now; }

    /** off the UI thread: the photo as the screen shows it, small, under the look's shade, blurred once; {@code own}: the scene's own dark (-1: from its colours);
     *  {@code fill}: the blurred copy the digits are filled with, {@code pale}, {@code digitsTop}, {@code aside} and {@code natural}: how and where they are drawn */
    static Baked bake(Bitmap photo, Bitmap fill, boolean pale, int digitsTop, boolean weak, int own, boolean night, int aside, boolean natural) {
        if (photo == null) return new Baked(null, CouchPlan.tint(null));
        try {
            int w = GlassStyle.W, h = GlassStyle.H;
            Bitmap small = Bitmap.createScaledBitmap(photo, w * 2, h * 2, true);
            int[] px = new int[w * 2 * h * 2];
            small.getPixels(px, 0, w * 2, 0, 0, w * 2, h * 2);
            if (small != photo) small.recycle();
            px = GlassStyle.downscale(px, w * 2, h * 2);
            int tint = own >= 0 ? own : CouchPlan.tint(px);
            int[] in = null;
            if (fill != null) {
                Bitmap f = Bitmap.createScaledBitmap(fill, w, h, true);
                f.getPixels(in = new int[w * h], 0, w, 0, 0, w, h);
                if (f != fill) f.recycle();
            }
            float[] sky = CouchPlan.sky(px, in, w, h, tint, digitsTop, pale, Dir.rtl(), night, aside, natural);
            if (weak) return new Baked(null, tint, sky);
            px = shaded(px, w, h, tint, sky[0], sky[2]);
            return new Baked(Bitmap.createBitmap(GlassStyle.blur(px, w, h, 2), w, h, Bitmap.Config.ARGB_8888), tint, sky).of(photo);
        } catch (RuntimeException | OutOfMemoryError e) {
            return new Baked(null, CouchPlan.tint(null));
        }
    }

    /** the photo as the screen shows it, under the look's shade */
    private static int[] shaded(int[] px, int w, int h, int tint, float lift, float top) {
        px = CouchPlan.dimmed(px, w, h, tint, lift);
        int[] shade = CouchPlan.shade(tint, top);
        for (int y = 0; y < h; y++) {
            float at = (y + 0.5f) / h;
            float a = at < CouchPlan.SHADE_AT[1] ? (shade[0] >>> 24) / 255f * (1 - at / CouchPlan.SHADE_AT[1])
                    : at < CouchPlan.SHADE_AT[2] ? 0f : (shade[3] >>> 24) / 255f * (at - CouchPlan.SHADE_AT[2]) / (1 - CouchPlan.SHADE_AT[2]);
            if (a <= 0f) continue;
            int over = Math.round(a * 255) << 24 | tint;
            for (int x = 0; x < w; x++) px[y * w + x] = Look.over(over, px[y * w + x]);
        }
        return px;
    }

    // ---- R-1420 «زجاج البطاقات»: the cards alone wear the level the person chose; the tray and the buttons stay this look's glass

    /** what stands behind the cards: this look's picture under its own shade, as LiquidGlass takes it; null when it is gone. On a thread */
    static int[] small(Baked b) {
        Bitmap p = b.photo == null ? null : b.photo.get();
        int[] px = CardGlass.small(p, null, 0, 0, GlassStyle.dimPercent());
        if (px == null) return null;
        return b.seen != null ? TvosPlan.shaded(px, LiquidGlass.W, LiquidGlass.H, Dir.rtl()) : shaded(px, LiquidGlass.W, LiquidGlass.H, b.tint, b.lift, b.top);
    }

    private final CardGlass.Ground ground = new CardGlass.Ground() {
        private volatile Baked of;
        @Override public String key() { Baked b = of = now; return b.photo == null ? null : "baked" + System.identityHashCode(b) + "/" + GlassStyle.dimPercent(); }
        @Override public int[] small() { Baked b = of; return b == null ? null : CouchGlass.small(b); }
        @Override public void letGo() { of = null; }
    };

    /** the cards' glass is there, or another one: what the page's crests stand on may be said again */
    Runnable made;

    /** R-1561 «زجاج الشريط»: the tray wears the cards' own glass too (RoomPlan.glass) */
    boolean bar;
    void bar(boolean on) { if (bar != on) { bar = on; redraw(); } }

    int tint() { return now.tint; }

    /** no fade of the panes on its way */
    boolean settled() {
        if (GlassStyle.cardGlass() >= 0) for (Pane p : panes) if (p.liquid != null && p.host.isShown() && !p.liquid.settled()) return false;
        return was == null;
    }

    /** a new scene (or photo): the panes take its glass, fading as long as the scene does (0: at once) */
    void scene(Baked b, long ms) {
        if (b == null || b == now) return;
        if (fade != null) fade.cancel();
        was = now;
        wasShader = nowShader;
        now = b;
        nowShader = shader(b);
        mix = 1f;
        if (ms > 0 && !flat && was.blur != null) {
            mix = 0f;
            fade = ValueAnimator.ofFloat(0f, 1f);
            fade.setDuration(ms);
            fade.addUpdateListener(a -> { mix = (float) a.getAnimatedValue(); if (mix >= 1f) { was = null; wasShader = null; } redraw(); });
            fade.start();
        } else { was = null; wasShader = null; }
        redraw();
    }

    private Shader shader(Baked b) { return b.blur == null || flat ? null : new BitmapShader(b.blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); }

    /** the home's light, or the cards' own glass (GlassStyle.cardGlass), may be another one now */
    void light(boolean on) { light = on; redraw(); }

    /** the home goes behind an app: a fade on its way ends now */
    void still() { if (fade != null) fade.end(); }

    /** the memory is short: the cards' own glass is let go, and made again when they are next drawn (R-1388) */
    void trim() { for (Pane p : panes) if (p.liquid != null) p.liquid.trim(); }

    private void redraw() { for (Pane p : panes) p.invalidateSelf(); }

    /** the glass behind {@code host} (its background), a rounded box of the look; {@code radius} in screen px */
    Pane pane(View host, int kind, float radius) {
        Pane p = new Pane(host, kind, radius);
        panes.add(p);
        return p;
    }

    /** a pane of another window over the home (RoomBox): drawn when that window draws, never redrawn from here */
    Pane loose(View host) { return new Pane(host, CouchPlan.ROUND, 0); }

    final class Pane extends Drawable {
        private final View host;
        private final int kind;
        private final float radius, stroke;
        private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final Matrix place = new Matrix();
        private final int[] at = new int[2];

        Pane(View host, int kind, float radius) {
            this.host = host;
            this.kind = kind;
            this.radius = radius;
            Context c = host.getContext();
            stroke = Math.max(1f, c.getResources().getDisplayMetrics().heightPixels / 1080f);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(stroke);
        }

        @Override public void draw(Canvas c) { box.set(getBounds()); draw(c, box, radius); }

        void draw(Canvas c, RectF r, float radius) { draw(c, 0, r, radius); }

        CardGlass liquid;   // a card's, while the person has chosen a level

        /** the glass in {@code r} (the host's own px); {@code i}: which of the host's cards */
        void draw(Canvas c, int i, RectF r, float radius) {
            int level = kind == CouchPlan.CARD || bar && kind == CouchPlan.TRAY ? GlassStyle.cardGlass() : -1;
            if (level >= 0) {
                if (liquid == null) liquid = new CardGlass(host, ground, () -> { if (made != null) made.run(); });
                liquid.draw(c, i, r, radius, level);
                if (dim != 0) { fill.setColor(dim); c.drawRoundRect(r, radius, radius, fill); }
                return;
            }
            liquid = null;
            if (nowShader != null) {
                host.getLocationInWindow(at);
                if (wasShader != null && mix < 1f) picture(c, r, radius, wasShader, was.blur, 255);
                picture(c, r, radius, nowShader, now.blur, wasShader == null ? 255 : Math.round(255 * mix));
            }
            if (now.soft != null) {
                int under = under(r);
                if (under != 0) { fill.setColor(under); c.drawRoundRect(r, radius, radius, fill); }
            }
            fill.setColor(nowShader == null ? skin.flat(kind, now.tint, light) : skin.fill(kind, now.tint, light));
            c.drawRoundRect(r, radius, radius, fill);
            if (dim != 0) { fill.setColor(dim); c.drawRoundRect(r, radius, radius, fill); }
            edge.setColor(skin.line(light));
            float in = stroke / 2f;
            c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, radius - in, radius - in, edge);
        }

        /** the blurred picture alone, for a ground of the caller's own; false: there is none */
        boolean behind(Canvas c, RectF r, float radius) {
            if (nowShader == null) return false;
            host.getLocationInWindow(at);
            picture(c, r, radius, nowShader, now.blur, 255);
            return true;
        }

        private int dim;
        /** the picture behind it is dimmed («tvOS» over the page of apps): the glass too (0: no) */
        void dim(int color) { if (dim != color) { dim = color; invalidateSelf(); } }

        private Baked underOf;
        private boolean underLight;
        private int underColor;
        private final RectF underBox = new RectF();

        /** measured once for a picture and a place, not at every draw */
        private int under(RectF r) {
            if (underOf == now && underLight == light && underBox.equals(r)) return underColor;
            underOf = now;
            underLight = light;
            underBox.set(r);
            host.getLocationInWindow(at);
            float k = 1080f / host.getResources().getDisplayMetrics().heightPixels;
            return underColor = skin.under(now, kind, light, new float[] {(at[0] + r.left) * k, (at[1] + r.top) * k, (at[0] + r.right) * k, (at[1] + r.bottom) * k});
        }

        private void picture(Canvas c, RectF r, float radius, Shader s, Bitmap b, int alpha) {
            View root = host.getRootView();
            place.setScale(root.getWidth() / (float) b.getWidth(), root.getHeight() / (float) b.getHeight());
            place.postTranslate(-at[0], -at[1]);
            s.setLocalMatrix(place);
            picture.setShader(s);
            picture.setAlpha(alpha);
            c.drawRoundRect(r, radius, radius, picture);
        }

        @Override public void invalidateSelf() { super.invalidateSelf(); host.invalidate(); }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
