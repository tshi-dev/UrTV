package sa.urtv.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * «الملعب»'s cards as soft glass (R-1110): behind its page, at the places the page says (FootballFocus.place), over a quiet shade on the photo. The page draws the words and the one
 * card with the focus. Another photo or look turns over softly; a card that moves, goes or comes is followed in the same call that moves its focus. A weak TV: plain blocks, no motion.
 */
final class SportGlass extends View {
    private static final int RADIUS = 36;   // of 1080, as the page's cards
    private final boolean weak;
    private final int[] at = new int[2];
    private final RectF box = new RectF();
    private final Paint shade = new Paint(Paint.DITHER_FLAG);
    private SoftGlass now, was;
    private float turn = 1f;   // 0 to 1: from the glass before to this one
    private ValueAnimator turning;
    private float[][] cards = new float[0][];
    private boolean light;
    private int asked;

    SportGlass(Context c, boolean light) {
        super(c);
        weak = Ram.low(c);
        this.light = light;
        now = SoftGlass.plain(light);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setAlpha(0f);   // until the page has said where its cards are
        read();
    }

    /** the home's photo or look is another one now: its glass is made on a thread and shown when it is ready */
    void read() {
        if (weak) { if (now.light != light) show(SoftGlass.plain(light)); return; }
        final int mine = ++asked;
        final boolean want = light;
        final Context app = getContext().getApplicationContext();
        new Thread(() -> { SoftGlass g = SoftGlass.make(app, want); post(() -> { if (mine == asked) show(g); }); }, "sport-glass").start();
    }

    void light(boolean on) { if (on != light) { light = on; shade.setShader(null); read(); } }

    private void show(SoftGlass g) {
        if (turning != null) turning.cancel();
        was = now;
        now = g;
        if (weak || cards.length == 0 || !isShown()) { turn = 1f; was = null; invalidate(); return; }
        turn = 0f;
        turning = ValueAnimator.ofFloat(0f, 1f).setDuration(600);
        turning.addUpdateListener(a -> { turn = (Float) a.getAnimatedValue(); if (turn >= 1f) was = null; invalidate(); });
        turning.start();
    }

    /** each card's left, top, right and bottom in this view's px */
    void cards(float[][] next) {
        if (java.util.Arrays.deepEquals(next, cards)) return;
        boolean first = cards.length == 0;
        cards = next;
        invalidate();
        if (!first) return;
        if (weak) setAlpha(1f); else animate().alpha(1f).setDuration(200).start();   // with the page's own words (#fs)
    }

    @Override protected void onDetachedFromWindow() { asked++; if (turning != null) turning.cancel(); super.onDetachedFromWindow(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shade.setShader(null); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || cards.length == 0) return;
        if (shade.getShader() == null) {
            int k = light ? 0xF4F3F1 : 0x0C0A0E;
            shade.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x6B000000 | k, 0x1F000000 | k, 0x1F000000 | k, k}, new float[] {0, 0.45f, 0.76f, 1}, Shader.TileMode.CLAMP));
        }
        c.drawRect(0, 0, w, h, shade);
        getLocationInWindow(at);
        int sw = getRootView().getWidth(), sh = getRootView().getHeight();
        float radius = RADIUS * getResources().getDisplayMetrics().heightPixels / 1080f;
        if (was != null) was.at(at[0], at[1], sw, sh);
        now.at(at[0], at[1], sw, sh);
        for (float[] k : cards) {
            box.set(k[0], k[1], k[2], k[3]);
            if (was != null) was.draw(c, box, radius, 255);
            now.draw(c, box, radius, was == null ? 255 : Math.round(turn * 255));
        }
        if (was != null && turn >= 1f) was = null;
    }
}
