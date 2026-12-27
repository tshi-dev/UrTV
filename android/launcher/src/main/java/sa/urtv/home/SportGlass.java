package sa.urtv.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/**
 * «الملعب»'s cards as soft glass (R-1110; the owner: «the green background is just disturbing ... maybe liquid glass»): behind its page, at the places the page says (FootballFocus.place),
 * over a quiet shade on the photo. The page draws the words and the one card with the focus. The glass is the control centre's (ControlGlass: one small blurred picture, made off the UI
 * thread, a window of it for each card). Another photo or look turns over softly; a card that moves, goes or comes is followed in the same call that moves its focus. A weak TV, or no
 * photo known yet: plain neutral blocks, no motion on the weak one.
 */
final class SportGlass extends View {
    private static final int RADIUS = 36;   // of 1080, as the page's cards
    /** with no picture: a plain block, for the dark look and for the light one */
    static final int BLOCK = 0xE61E1D21, BLOCK_LIGHT = 0xEBF7F6F4;

    /** R-1127: what stands behind the cards while it is a scene of «الآفاق»; null: one of the home's wall photos, of which GlassSource keeps the small copy */
    interface Scene { Bitmap picture(); int[] frame(); }

    private final Scene behind;
    private final boolean weak;
    private final int screenW, screenH;
    private final int[] at = new int[2];
    private final Paint shade = new Paint(Paint.DITHER_FLAG);
    private ControlGlass.Sheet sheet, sheetWas;
    private ControlGlass[] now = new ControlGlass[0], was = new ControlGlass[0];   // one for each card; was: under the new ones while they fade in
    private ValueAnimator turning;
    private int[][] cards = new int[0][];
    private boolean light, lightWas;   // lightWas: of the glass that is shown
    private int asked;

    SportGlass(Context c, boolean light, Scene behind) {
        super(c);
        this.behind = behind;
        weak = Ram.low(c);
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        this.light = lightWas = light;
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setAlpha(0f);   // until the page has said where its cards are
        read();
    }

    /** the home's photo or look is another one now: its glass is made on a thread and shown when it is ready */
    void read() {
        final boolean want = light;
        if (weak) { if (want != lightWas) show(null, want); return; }
        final int mine = ++asked;
        final Context app = getContext().getApplicationContext();
        final Bitmap scene = behind.picture();
        final int[] frame = scene == null ? null : behind.frame();
        new Thread(() -> {
            ControlGlass.Sheet s = null;
            try { s = ControlGlass.home(app, ControlTint.sport(want), screenW, screenH, scene, frame); } catch (RuntimeException | OutOfMemoryError ignored) { }   // no memory for it now: the plain block
            final ControlGlass.Sheet made = s;
            post(() -> { if (mine == asked) show(made, want); });
        }, "sport-glass").start();
    }

    void light(boolean on) { if (on != light) { light = on; read(); } }

    private void show(ControlGlass.Sheet s, boolean of) {
        if (turning != null) turning.cancel();
        sheetWas = sheet;
        boolean old = lightWas;
        sheet = s;
        lightWas = of;
        shade.setShader(null);
        boolean soft = !weak && cards.length > 0 && isShown();
        was = soft ? glasses(sheetWas, old) : new ControlGlass[0];
        now = glasses(sheet, of);
        invalidate();
        if (!soft) return;
        for (ControlGlass g : now) g.setAlpha(0);
        turning = ValueAnimator.ofInt(0, 255).setDuration(600);
        turning.addUpdateListener(a -> {
            int v = (Integer) a.getAnimatedValue();
            for (ControlGlass g : now) g.setAlpha(v);
            if (v == 255) { was = new ControlGlass[0]; sheetWas = null; }   // the old picture is let go
            invalidate();
        });
        turning.start();
    }

    private ControlGlass[] glasses(ControlGlass.Sheet s, boolean of) {
        ControlGlass[] l = new ControlGlass[cards.length];
        getLocationInWindow(at);
        for (int i = 0; i < l.length; i++) {
            int[] k = cards[i];
            l[i] = new ControlGlass(RADIUS * screenH / 1080f, of ? BLOCK_LIGHT : BLOCK);
            l[i].setBounds(k[0], k[1], k[2], k[3]);
            l[i].window(s, at[0] + k[0], at[1] + k[1]);
        }
        return l;
    }

    /** each card's left, top, right and bottom in this view's px */
    void cards(int[][] next) {
        if (java.util.Arrays.deepEquals(next, cards)) return;
        boolean first = cards.length == 0;
        cards = next;
        if (turning != null) turning.cancel();
        was = new ControlGlass[0];
        now = glasses(sheet, lightWas);
        invalidate();
        if (!first) return;
        if (weak) setAlpha(1f); else animate().alpha(1f).setDuration(200).start();   // with the page's own words (#fs)
    }

    @Override protected void onDetachedFromWindow() { asked++; if (turning != null) turning.cancel(); super.onDetachedFromWindow(); }

    /** only this test round */
    static int trial() {
        try { return Integer.parseInt((String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, "debug.urtv.v", "0")); } catch (Exception e) { return 0; }
    }

    private Bitmap strip;
    /** the shade as a picture the CPU made: 32 wide, as high as the page, with the grain that hides the steps */
    private static Bitmap strip(int h, int k) {
        int wide = 32; int[] px = new int[wide * h];
        int[] bayer = {0, 32, 8, 40, 2, 34, 10, 42, 48, 16, 56, 24, 50, 18, 58, 26, 12, 44, 4, 36, 14, 46, 6, 38, 60, 28, 52, 20, 62, 30, 54, 22, 3, 35, 11, 43, 1, 33, 9, 41, 51, 19, 59, 27, 49, 17, 57, 25, 15, 47, 7, 39, 13, 45, 5, 37, 63, 31, 55, 23, 61, 29, 53, 21};
        for (int y = 0; y < h; y++) {
            float t = (y + 0.5f) / h, a = t < 0.45f ? 0x6B + (0x1F - 0x6B) * t / 0.45f : t < 0.76f ? 0x1F : 0x1F * (1 - (t - 0.76f) / 0.24f);
            for (int x = 0; x < wide; x++) px[y * wide + x] = Math.max(0, Math.min(255, (int) (a + (bayer[(y & 7) * 8 + (x & 7)] + 0.5f) / 64f))) << 24 | k;
        }
        return Bitmap.createBitmap(px, wide, h, Bitmap.Config.ARGB_8888);
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (h == 0 || cards.length == 0) return;
        int v = trial(), k = lightWas ? 0xF4F3F1 : 0x0C0A0E;
        if (v == 3 || v == 7) {
            if (strip == null || strip.getHeight() != h) strip = strip(h, k);
            Paint p = new Paint();
            if (v == 3) { p.setShader(new android.graphics.BitmapShader(strip, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); }
            else c.drawBitmap(strip, null, new android.graphics.Rect(0, 0, w, h), p);
        } else if (v == 2) {
            Paint a = new Paint(Paint.DITHER_FLAG), z = new Paint(Paint.DITHER_FLAG), m = new Paint();
            a.setShader(new LinearGradient(0, 0, 0, h * 0.45f, 0x6B000000 | k, 0x1F000000 | k, Shader.TileMode.CLAMP));
            z.setShader(new LinearGradient(0, h * 0.76f, 0, h, 0x1F000000 | k, k, Shader.TileMode.CLAMP));
            m.setColor(0x1F000000 | k);
            int one = Math.round(h * 0.45f), two = Math.round(h * 0.76f);
            c.drawRect(0, 0, w, one, a); c.drawRect(0, one, w, two, m); c.drawRect(0, two, w, h, z);
        } else {
            if (v == 1) shade.setDither(false);
            shade.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x6B000000 | k, 0x1F000000 | k, 0x1F000000 | k, k}, new float[] {0, 0.45f, 0.76f, 1}, Shader.TileMode.CLAMP));
            if (v == 4) { c.saveLayer(0, 0, w, h, null); c.drawRect(0, 0, w, h, shade); c.restore(); }
            else if (v == 6) { c.save(); for (int[] r : cards) c.clipOutRect(r[0], r[1], r[2], r[3]); c.drawRect(0, 0, w, h, shade); c.restore(); }
            else c.drawRect(0, 0, w, h, shade);
        }
        if (v == 5) { Paint p = new Paint(); p.setColor(lightWas ? BLOCK_LIGHT : BLOCK); float r = RADIUS * screenH / 1080f; for (int[] q : cards) c.drawRoundRect(q[0], q[1], q[2], q[3], r, r, p); return; }
        for (ControlGlass g : was) g.draw(c);
        for (ControlGlass g : now) g.draw(c);
    }
}
