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

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (h == 0 || cards.length == 0) return;
        int v = trial();
        if (v == 1) return;
        if (shade.getShader() == null) {
            int k = lightWas ? 0xF4F3F1 : 0x0C0A0E;
            shade.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x6B000000 | k, 0x1F000000 | k, 0x1F000000 | k, k}, new float[] {0, 0.45f, 0.76f, 1}, Shader.TileMode.CLAMP));
        }
        if (v != 3) c.drawRect(0, 0, w, h, shade);
        if (v == 2) return;
        for (ControlGlass g : was) g.draw(c);
        for (ControlGlass g : now) g.draw(c);
    }
}
