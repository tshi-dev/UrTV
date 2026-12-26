package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * R-1072 (the owner, 26 Dec 2026: «keep the games a little lowkey»): the games' own picture (games/art/make_tile.mjs) as the control centre and the
 * home's tile both show it. At rest it is quiet: less colour, a little darker, going out into the plum ground under it; with the focus it is in its full
 * colours. It fills its place without cutting a face: the part that goes is above the people first, then the things on the table.
 */
final class GamesArt extends Drawable {
    /** the approved picture: this much of the colour and of the light at rest, and where the fade begins (of the height) */
    static final float COLOUR = 0.72f, LIGHT = 0.78f;
    /** what stands over the picture when it is too tall for its place, of the part that goes; and the widest it is drawn, beside its height */
    private static final float ABOVE = 0.25f, WIDEST = 2.42f;

    private final Drawable art;
    private final int ground;
    private final float from;
    private final Paint fade = new Paint(), left = new Paint(), right = new Paint();
    private final Rect in = new Rect();
    private float quiet = 1f;

    /** {@code from}: where the picture begins to go out into the ground, of its height */
    GamesArt(Context c, int res, int ground, float from) {
        art = c.getDrawable(res).mutate();
        this.ground = ground;
        this.from = from;
        quiet(1f);
    }

    /** 1 at rest, 0 with the focus */
    void quiet(float q) {
        quiet = q;
        if (q <= 0f) art.setColorFilter(null);
        else {
            ColorMatrix m = new ColorMatrix(), light = new ColorMatrix();
            m.setSaturation(1f - (1f - COLOUR) * q);
            float l = 1f - (1f - LIGHT) * q;
            light.setScale(l, l, l, 1f);
            m.postConcat(light);
            art.setColorFilter(new ColorMatrixColorFilter(m));
        }
        invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect b) {
        int w = Math.min(b.width(), Math.round(b.height() * WIDEST)), x = b.left + (b.width() - w) / 2;   // a place much wider than the picture: in its middle, going out at both sides
        in.set(x, b.top, x + w, b.bottom);
        float k = Math.max(w / (float) art.getIntrinsicWidth(), b.height() / (float) art.getIntrinsicHeight());
        int aw = Math.round(art.getIntrinsicWidth() * k), ah = Math.round(art.getIntrinsicHeight() * k);
        int ax = x - (aw - w) / 2, ay = b.top - Math.round((ah - b.height()) * ABOVE);
        art.setBounds(ax, ay, ax + aw, ay + ah);
        int none = ground & 0x00FFFFFF, side = Math.max(1, w / 6);
        fade.setShader(new LinearGradient(0, b.top + b.height() * from, 0, b.bottom, none, ground, Shader.TileMode.CLAMP));
        boolean wide = w < b.width();
        left.setShader(wide ? new LinearGradient(x, 0, x + side, 0, ground, none, Shader.TileMode.CLAMP) : null);
        right.setShader(wide ? new LinearGradient(x + w - side, 0, x + w, 0, none, ground, Shader.TileMode.CLAMP) : null);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        c.save();
        c.clipRect(in);
        art.draw(c);
        if (left.getShader() != null) {
            c.drawRect(in, left);
            c.drawRect(in, right);
        }
        if (quiet > 0f) {
            fade.setAlpha(Math.round(255 * quiet));
            c.drawRect(b.left, b.top + b.height() * from, b.right, b.bottom, fade);
        }
        c.restore();
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** a tile of the home's apps row: the picture over its ground, the name under it ({@code name} null: the picture alone, a square) */
    static void tile(Context c, Canvas on, int w, int h, String name, android.graphics.Typeface face, boolean lit) {
        on.drawColor(GamesTile.COLOR);
        GamesArt a = new GamesArt(c, name == null ? R.drawable.games_square : R.drawable.games_wide, GamesTile.COLOR, name == null ? 0.72f : 0.4f);
        a.quiet(lit ? 0f : 1f);
        a.setBounds(0, 0, w, name == null ? h : Math.round(h * GamesTile.ART));
        a.draw(on);
        if (name == null) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * GamesTile.NAME);
        Paint.FontMetrics m = p.getFontMetrics();
        on.drawText(name, w / 2f, h * GamesTile.MIDDLE - (m.ascent + m.descent) / 2f, p);
    }
}
