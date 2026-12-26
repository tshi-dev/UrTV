package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The soft glass of the owner's picture (26 Dec: «find some other solution, maybe liquid glass»): a block that shows the home's own photo behind it, strongly blurred and a little
 * darker (in the light look lighter), with a soft light from its top corner. No line, no colour of its own. The blur is GlassSource's one small copy, made off the UI thread; this
 * turns it once into the glass's own small picture ({@link #make}, off the UI thread too) and draws pieces of it, so a frame costs two rounded rectangles a block. A TV with little
 * memory, or no photo known yet: a plain neutral block. How dark: as little as 0.56 of the photo, less where a bright photo needs it, so that the quiet words read at 4.5 to 1.
 */
final class SoftGlass {
    private final Bitmap picture;   // null: the plain block
    final boolean light;
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Matrix place = new Matrix();
    private final RectF own = new RectF();
    private final java.util.Map<Long, Shader> glows = new java.util.HashMap<>();   // one light for each size of block
    private BitmapShader shader;

    private SoftGlass(Bitmap picture, boolean light) {
        this.picture = picture;
        this.light = light;
        if (picture != null) photo.setShader(shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        else photo.setColor(light ? SoftTone.BLOCK_LIGHT : SoftTone.BLOCK);
    }

    /** the block a weak TV has, and every TV until its photo is known */
    static SoftGlass plain(boolean light) { return new SoftGlass(null, light); }

    /** From the home's blurred backdrop. Reads its file the first time, and works through its 32,400 points: never on the UI thread. No backdrop, or no memory: the plain block. */
    static SoftGlass make(Context c, boolean light) {
        if (Ram.low(c)) return plain(light);
        try {
            Bitmap b = GlassSource.backdrop(c);
            if (b == null) return plain(light);
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            return new SoftGlass(Bitmap.createBitmap(SoftTone.tone(px, light), w, h, Bitmap.Config.ARGB_8888), light);
        } catch (RuntimeException | OutOfMemoryError e) { return plain(light); }
    }

    boolean plain() { return picture == null; }

    /** where the view that draws stands on the screen: the picture is the whole screen's */
    void at(int x, int y, int screenW, int screenH) {
        if (shader == null) return;
        place.setScale(screenW / (float) picture.getWidth(), screenH / (float) picture.getHeight());
        place.postTranslate(-x, -y);
        shader.setLocalMatrix(place);
        photo.setShader(shader);
    }

    /** one block; alpha 0 to 255 */
    void draw(Canvas c, RectF box, float radius, int alpha) {
        photo.setAlpha((picture != null ? 255 : (light ? SoftTone.BLOCK_LIGHT : SoftTone.BLOCK) >>> 24) * alpha / 255);
        c.drawRoundRect(box, radius, radius, photo);
        if (picture == null) return;
        int w = Math.max(1, Math.round(box.width())), h = Math.max(1, Math.round(box.height()));
        Shader light1 = glows.get((long) w << 32 | h);
        if (light1 == null) {
            if (glows.size() > 12) glows.clear();   // (sizes change with a card that hides, not by the frame)
            light1 = new LinearGradient(0, 0, 0.34f * h, h, new int[] {SoftTone.white(SoftTone.LIGHT_TOP), SoftTone.white(SoftTone.LIGHT_MID), SoftTone.white(SoftTone.LIGHT_END)}, new float[] {0, 0.42f, 1}, Shader.TileMode.CLAMP);
            glows.put((long) w << 32 | h, light1);
        }
        glow.setShader(light1);
        glow.setAlpha(alpha);
        own.set(0, 0, box.width(), box.height());
        c.save();
        c.translate(box.left, box.top);
        c.drawRoundRect(own, radius, radius, glow);
        c.restore();
    }
}
