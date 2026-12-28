package sa.urtv.screensaver;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * The body of the moving «طريقة اللعب» (docs/GAMES-KIT.md): a TV in which the game draws its OWN screen, small, from a round that is only for show (GameActivity.howtoPose), beside it what is
 * in the hand, a phone (HowToShow) or the remote with the key that is pressed, each with its name over it, and under both the step's line in large words. HowToScript is the clock. Nothing is kept or
 * counted, no sound, no bitmap of its own. The TV, the phone, the remote and what they show never change their size or their place (R-1265): from beat to beat only what the step is about lights up.
 */
final class HowToScene extends FrameLayout {
    /** on the 1920 x 1080 design: the TV's screen, what is in the hand (drawn `SIDE_W` x `SIDE_H` and shown at `HAND` of it), the line. Air between all of them (the name, its frame, the foot, the line, the keys at 978): nothing touches */
    static final float X = 112, Y = 306, W = 832, H = 468, SIDE_X = 1088, SIDE_W = 608, SIDE_H = 588, HAND = (H + 32) / SIDE_H, LINE_Y = 846;
    private static final float EDGE = 16, NAME_Y = 212, SCALE = W / 1920;

    private final GameActivity a; final HowToScript s;
    private final Screen screen; private final FrameLayout side; private final TextView line; private final TextView[] marks = new TextView[HowToScript.STEPS];
    private int shown = -1;

    HowToScene(GameActivity c, HowToScript script) {
        super(c); a = c; s = script; setLayoutDirection(Dir.layout()); setClipChildren(false);
        addView(new Tv(), a.scene.box(W + 2 * EDGE, H + 2 * EDGE + 30, 1920 - X - W - EDGE, Y - EDGE)); screen = new Screen(); addView(screen, a.scene.box(W, H, 1920 - X - W, Y));
        side = new FrameLayout(c); side.setLayoutDirection(Dir.layout()); side.setClipChildren(false); addView(side, a.at(SIDE_W, SIDE_H, SIDE_X, Y - EDGE)); side.setPivotX(a.px(SIDE_W / 2)); side.setPivotY(0); side.setScaleX(HAND); side.setScaleY(HAND);
        side.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); screen.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        name(S.t("على التلفزيون"), X, W); name(s.show != null ? S.t("على جوالك") : S.t("بالريموت"), SIDE_X, SIDE_W);
        for (int i = 0; i < marks.length; i++) { marks[i] = a.boxed(a.num(i + 1), 42, GameLook.WORD); addView(marks[i], a.at(72, 72, 96 + i * 86, LINE_Y + 12)); }
        line = a.text("", 60, GameLook.WHITE, true); line.setSingleLine(true); line.setGravity(Gravity.CENTER_VERTICAL); line.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); addView(line, a.at(1728 - 290, 100, 96 + 290, LINE_Y - 4));
        pose();
    }
    /** what this is, over it: always there */
    private void name(String t, float x, float w) { TextView v = a.centered(t, a.fitLine(t, 46, w), GameLook.LAMP, true); v.setSingleLine(true); addView(v, a.at(w, 60, x, NAME_Y)); }

    /** ten times a second while the panel is open */
    void tick() { long now = SystemClock.uptimeMillis(); if (s.tick(now)) pose(); else if (s.moves) a.howtoTick(s, s.ms(now)); }
    void go(int d) { s.go(d); pose(); }

    private void pose() {
        boolean turned = shown != s.step; shown = s.step; side.removeAllViews(); if (s.show != null) side.addView(new Phone(s.phone()), new LayoutParams(a.px(340), a.px(HowToShow.PH + 28), Gravity.CENTER));
        FrameLayout world = new FrameLayout(a); world.setLayoutDirection(Dir.layout()); a.howtoDraw(s, this, world); screen.show(world);
        if (!turned) return;
        String t = S.tv(s.lines[s.step]); line.setText(t); line.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, a.px(a.fitLine(t, 60, 1728 - 300)));
        line.setContentDescription(a.num(s.step + 1) + ", " + t);
        for (int i = 0; i < marks.length; i++) { boolean on = i == s.step; marks[i].setBackground(a.round(on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x2E), 22)); marks[i].setTextColor(on ? GameLook.WORD : GameLook.WHITE); }
    }

    /** the TV round the screen: its frame and its foot */
    private final class Tv extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Tv() { super(a); }
        @Override protected void onDraw(Canvas c) {
            c.scale(a.scale, a.scale); float w = W + 2 * EDGE, h = H + 2 * EDGE;
            p.setColor(GameLook.STONE); c.drawRect(w / 2 - 60, h - 4, w / 2 + 60, h + 18, p); c.drawRoundRect(new RectF(w / 2 - 190, h + 14, w / 2 + 190, h + 30), 8, 8, p);
            p.setColor(GameLook.CARD); c.drawRoundRect(new RectF(0, 0, w, h), 34, 34, p);
        }
    }
    /** what the TV shows: the game's screen, always whole and always at the same size */
    private final class Screen extends FrameLayout {
        private final Path edge = new Path();
        Screen() { super(a); setLayoutDirection(LAYOUT_DIRECTION_LTR); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { edge.reset(); edge.addRoundRect(new RectF(0, 0, w, h), a.px(18), a.px(18), Path.Direction.CW); }
        @Override protected void dispatchDraw(Canvas c) { int n = c.save(); c.clipPath(edge); super.dispatchDraw(c); c.restoreToCount(n); }
        void show(FrameLayout world) { removeAllViews(); world.setPivotX(0); world.setPivotY(0); world.setScaleX(SCALE); world.setScaleY(SCALE); addView(world, new LayoutParams(a.px(1920), a.px(1080), Gravity.LEFT | Gravity.TOP)); }
    }

    // ---------------------------------------------------------------- what is in the hand

    static final int NONE = 0, UP = 1, DOWN = 2, NEXT = 3, PREV = 4, OK = 5;
    /** the remote, with the key that is pressed on this beat */
    void remote(int key) {
        if (key == NEXT || key == PREV) key = (key == NEXT) == a.rtl ? 6 : 7;   // 6 the left key, 7 the right one: «next» is toward the end of the line
        Remote r = new Remote(key); side.addView(r, new LayoutParams(-1, -1));
        if (key != NONE && s.moves) { ValueAnimator v = ValueAnimator.ofFloat(0, 1); v.setDuration(260); v.addUpdateListener(x -> { r.down = (Float) x.getAnimatedValue(); r.invalidate(); }); r.down = 0; v.start(); }
    }
    private final class Remote extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int key; float down = 1;
        Remote(int key) { super(a); this.key = key; }
        @Override protected void onDraw(Canvas c) {
            c.scale(a.scale, a.scale); float x = SIDE_W / 2, y = 238, r = 128;
            p.setColor(GameLook.CARD); c.drawRoundRect(new RectF(x - 158, 0, x + 158, SIDE_H), 120, 120, p);
            p.setColor(GameLook.STONE); c.drawCircle(x, y, r, p);
            int[] keys = {UP, DOWN, 6, 7}; float[][] to = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
            for (int i = 0; i < 4; i++) {
                float ax = x + to[i][0] * 94, ay = y + to[i][1] * 94;
                if (keys[i] == key) lit(c, ax, ay, 48);
                p.setColor(GameLook.WORD); arrow(c, ax, ay, to[i][0], to[i][1], 15);
            }
            p.setColor(GameLook.CARD); c.drawCircle(x, y, 62, p); if (key == OK) lit(c, x, y, 62);
            p.setColor(GameLook.WORD); p.setTypeface(a.display()); p.setTextSize(40); float[] at = InkText.middle(p, "OK", 0, 0); c.drawText("OK", x + at[0], y + at[1], p);
            p.setColor(GameLook.STONE); for (int i = 0; i < 2; i++) { c.drawCircle(x - 62, 428 + i * 100, 32, p); c.drawCircle(x + 62, 428 + i * 100, 32, p); }
        }
        private void lit(Canvas c, float x, float y, float r) { p.setColor(GameLook.GOLD); p.setAlpha(Math.round(255 * down)); c.drawCircle(x, y, r, p); p.setAlpha(255); }
        private void arrow(Canvas c, float x, float y, float dx, float dy, float n) {
            Path t = new Path(); t.moveTo(x + dx * n, y + dy * n); t.lineTo(x - dx * n * .7f + dy * n, y - dy * n * .7f + dx * n); t.lineTo(x - dx * n * .7f - dy * n, y - dy * n * .7f - dx * n); t.close(); c.drawPath(t, p);
        }
    }

    /** a phone and what is on it (HowToShow.Pic) */
    private final class Phone extends FrameLayout {
        Phone(HowToShow.Pic pic) {
            super(a); setLayoutDirection(Dir.layout()); setBackground(a.round(GameLook.CARD, 54));
            FrameLayout in = new FrameLayout(a); in.setLayoutDirection(Dir.layout()); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {pic.top, pic.low}); g.setCornerRadius(a.px(42)); in.setBackground(g); in.setClipToOutline(true);
            addView(in, new LayoutParams(a.px(HowToShow.PW), a.px(HowToShow.PH), Gravity.CENTER)); for (Object[] o : pic.on) put(in, o);
        }
        private float f(Object o) { return (Float) o; }
        private void put(FrameLayout in, Object[] o) {
            char k = (Character) o[0];
            if (k == 'r') { View v = new View(a); v.setBackground(a.round((Integer) o[6], f(o[5]))); in.addView(v, a.at(f(o[3]), f(o[4]), f(o[1]), f(o[2]))); }
            else if (k == 'w') { String t = a.en ? (String) o[7] : DigitsText.convert((String) o[7], a.latin); TextView v = a.centered(t, a.wordSize(t, f(o[5]), f(o[3]) - 4, f(o[4]), 2, 16), (Integer) o[6], true); v.setMaxLines(2); in.addView(v, a.at(f(o[3]), f(o[4]), f(o[1]), f(o[2]))); }
            else if (k == 't' || k == 's') {
                String t = a.en ? (String) o[7] : DigitsText.convert((String) o[7], a.latin); float w = f(o[3]), size = a.fitLine(t, f(o[5]), w - 4); TextView v = k == 't' ? a.centered(t, size, (Integer) o[6], true) : a.text(t, size, (Integer) o[6], true);
                v.setSingleLine(true); v.setGravity(k == 't' ? Gravity.CENTER : Gravity.CENTER_VERTICAL | Gravity.START); in.addView(v, a.at(w, f(o[4]), f(o[1]), f(o[2])));
            } else if (k == 'c') dot(in, f(o[1]), f(o[2]), f(o[3]), (Integer) o[4]);
            else if (k == 'f') { View v = dot(in, f(o[1]), f(o[2]), 46, GameLook.soft(GameLook.WORD, 0x70)); if (s.moves) { v.setAlpha(0); v.setTranslationY(a.px(70)); v.animate().alpha(1).translationY(0).setDuration(300); } }
            else in.addView(new Lines(o), new LayoutParams(-1, -1));
        }
        private View dot(FrameLayout in, float x, float y, float r, int colour) { View v = new View(a); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(colour); v.setBackground(g); in.addView(v, a.at(2 * r, 2 * r, x - r, y - r)); return v; }
    }
    /** a line somebody draws, or a cell of the hive */
    private final class Lines extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Object[] o;
        Lines(Object[] o) { super(a); this.o = o; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas c) {
            c.scale(a.scale, a.scale); Path t = new Path();
            if ((Character) o[0] == 'h') { float x = (Float) o[1], y = (Float) o[2], r = (Float) o[3]; if (a.rtl) x = HowToShow.PW - x; for (int i = 0; i < 6; i++) { double at = Math.PI / 3 * i - Math.PI / 2; float px = x + r * (float) Math.cos(at), py = y + r * (float) Math.sin(at); if (i == 0) t.moveTo(px, py); else t.lineTo(px, py); } t.close(); p.setColor((Integer) o[4]); }
            else { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((Float) o[1]); p.setColor((Integer) o[2]); boolean first = true; for (String s : ((String) o[3]).split(" ")) { int i = s.indexOf(','); float x = Float.parseFloat(s.substring(0, i)), y = Float.parseFloat(s.substring(i + 1)); if (first) t.moveTo(x, y); else t.lineTo(x, y); first = false; } }
            c.drawPath(t, p);
        }
    }
}
