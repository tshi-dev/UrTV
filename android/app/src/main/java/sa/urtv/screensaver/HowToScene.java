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
 * The body of the moving «طريقة اللعب» (docs/GAMES-KIT.md): a window in which the game draws its OWN screen, small, from a round that is only for show (GameActivity.howtoPose), beside it
 * what is in the hand, the phone or the remote with the key that is pressed, and under both the step's line in large words. HowToScript is the clock. Nothing is kept or counted, no sound,
 * no bitmap of its own; a beat is one drawing of a game screen, and between two beats only the window's camera and the pressed key move.
 */
final class HowToScene extends FrameLayout {
    /** on the 1920 x 1080 design */
    static final float X = 96, Y = 212, W = 1088, H = 612, SIDE_X = 1216, SIDE_W = 608, LINE_Y = 846;
    private static final int MOVE_MS = 520;

    private final GameActivity a; final HowToScript s;
    private final Window window; private final FrameLayout side; private final TextView line; private final TextView[] marks = new TextView[HowToScript.STEPS];
    private int shown = -1;
    // what the pose asked for: where the window looks (from the line's start, on the design) and how near
    private float cx = 960, cy = 540, near = 1, wasX, wasY, wasNear;

    HowToScene(GameActivity c, HowToScript script) {
        super(c); a = c; s = script; setLayoutDirection(Dir.layout());
        window = new Window(); addView(window, a.scene.box(W, H, 1920 - X - W, Y)); side = new FrameLayout(c); side.setLayoutDirection(Dir.layout()); side.setClipChildren(false); setClipChildren(false); addView(side, a.at(SIDE_W, H, SIDE_X, Y));
        side.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); window.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        for (int i = 0; i < marks.length; i++) { marks[i] = a.boxed(a.num(i + 1), 44, GameLook.WORD); addView(marks[i], a.at(76, 76, X + i * 88, LINE_Y + 6)); }
        line = a.text("", 60, GameLook.WHITE, true); line.setSingleLine(true); line.setGravity(Gravity.CENTER_VERTICAL); line.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); addView(line, a.at(1728 - 296, 100, X + 296, LINE_Y - 8));
        pose();
    }

    /** ten times a second while the panel is open */
    void tick() { long now = SystemClock.uptimeMillis(); if (s.tick(now)) pose(); else if (s.moves) a.howtoTick(s, s.ms(now)); }
    void go(int d) { s.go(d); pose(); }

    private void pose() {
        boolean turned = shown != s.step, first = shown < 0; wasX = cx; wasY = cy; wasNear = near; cx = 960; cy = 540; near = 1; shown = s.step;
        side.removeAllViews(); FrameLayout world = new FrameLayout(a); world.setLayoutDirection(Dir.layout());
        a.howtoDraw(s, this, world);
        window.show(world, turned);
        if (!turned) return;
        String t = S.tv(s.lines[s.step]); line.setText(t); line.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, a.px(a.fitLine(t, 60, 1728 - 310)));
        line.setContentDescription(a.num(s.step + 1) + ", " + t);
        for (int i = 0; i < marks.length; i++) { boolean on = i == s.step; marks[i].setBackground(a.round(on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x2E), 22)); marks[i].setTextColor(on ? GameLook.WORD : GameLook.WHITE); marks[i].setScaleX(on ? 1 : .78f); marks[i].setScaleY(on ? 1 : .78f); }
        if (s.moves && !first) { line.setAlpha(0); line.animate().alpha(1).setDuration(260); }
    }

    /** the window looks at this place, `near` times as near as the whole screen */
    void look(float x, float y, float near) { cx = x; cy = y; this.near = near; }

    private final class Window extends FrameLayout {
        private final Path edge = new Path();
        Window() { super(a); setLayoutDirection(LAYOUT_DIRECTION_LTR); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { edge.reset(); edge.addRoundRect(new RectF(0, 0, w, h), a.px(34), a.px(34), Path.Direction.CW); }
        @Override protected void dispatchDraw(Canvas c) { int n = c.save(); c.clipPath(edge); super.dispatchDraw(c); c.restoreToCount(n); }
        void show(FrameLayout world, boolean cut) {
            removeAllViews(); world.setPivotX(0); world.setPivotY(0); addView(world, new LayoutParams(a.px(1920), a.px(1080), Gravity.LEFT | Gravity.TOP));
            boolean go = s.moves && !cut && (wasX != cx || wasY != cy || wasNear != near);
            place(world, go ? wasX : cx, go ? wasY : cy, go ? wasNear : near);
            if (go) { float k = W / 1920 * near; world.animate().scaleX(k).scaleY(k).translationX(left(cx, k)).translationY(top(cy, k)).setDuration(MOVE_MS).setInterpolator(Motion.ease()); }
            else if (cut && s.moves) { world.setAlpha(0); world.animate().alpha(1).setDuration(260); }
        }
        private void place(View v, float x, float y, float near) { float k = W / 1920 * near; v.setScaleX(k); v.setScaleY(k); v.setTranslationX(left(x, k)); v.setTranslationY(top(y, k)); }
        /** never past the edge of the screen it looks at */
        private float left(float x, float k) { float at = a.rtl ? 1920 - x : x; return a.px(Math.max(W - 1920 * k, Math.min(0, W / 2 - at * k))); }
        private float top(float y, float k) { return a.px(Math.max(H - 1080 * k, Math.min(0, H / 2 - y * k))); }
    }

    // ---------------------------------------------------------------- what is in the hand

    /** the phone page's own grounds (assets/quiz): a question, the right answer, the points, a card of a game */
    static final int[] BLUE = {0xFF17396A, 0xFF2A5C96}, GREEN = {0xFF0F5B47, 0xFF1B8265}, NIGHT = {0xFF101A3A, 0xFF8F5236};

    static final int NONE = 0, UP = 1, DOWN = 2, NEXT = 3, PREV = 4, OK = 5;
    /** the remote, with the key that is pressed on this beat */
    void remote(int key) {
        if (key == NEXT || key == PREV) key = (key == NEXT) == a.rtl ? 6 : 7;   // 6 the left key, 7 the right one: «next» is toward the end of the line
        Remote r = new Remote(key); side.addView(r, new LayoutParams(-1, -1));
        if (key != NONE && s.moves) { ValueAnimator v = ValueAnimator.ofFloat(0, 1); v.setDuration(420); v.setInterpolator(Motion.ease()); v.addUpdateListener(x -> { r.down = (Float) x.getAnimatedValue(); r.invalidate(); }); r.down = 0; v.start(); }
    }
    private final class Remote extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int key; float down = 1;
        Remote(int key) { super(a); this.key = key; }
        @Override protected void onDraw(Canvas c) {
            c.scale(a.scale, a.scale); float x = SIDE_W / 2, y = 250, r = 128;
            p.setColor(GameLook.CARD); c.drawRoundRect(new RectF(x - 158, 0, x + 158, H), 120, 120, p);
            p.setColor(GameLook.STONE); c.drawCircle(x, y, r, p);
            int[] keys = {UP, DOWN, 6, 7}; float[][] to = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
            for (int i = 0; i < 4; i++) {
                boolean on = keys[i] == key; float ax = x + to[i][0] * 94, ay = y + to[i][1] * 94;
                if (on) { p.setColor(GameLook.GOLD); c.drawCircle(ax, ay, 46 + 12 * (1 - down), p); }
                p.setColor(GameLook.WORD); arrow(c, ax, ay, to[i][0], to[i][1], on ? 17 : 13);
            }
            boolean ok = key == OK; p.setColor(ok ? GameLook.GOLD : GameLook.CARD); c.drawCircle(x, y, 58 + (ok ? 6 + 14 * (1 - down) : 0), p);
            p.setColor(GameLook.WORD); p.setTypeface(a.display()); p.setTextSize(40); float[] at = InkText.middle(p, "OK", 0, 0); c.drawText("OK", x + at[0], y + at[1], p);
            p.setColor(GameLook.STONE); for (int i = 0; i < 2; i++) { c.drawCircle(x - 62, 446 + i * 108, 34, p); c.drawCircle(x + 62, 446 + i * 108, 34, p); }
        }
        private void arrow(Canvas c, float x, float y, float dx, float dy, float n) {
            Path t = new Path(); t.moveTo(x + dx * n, y + dy * n); t.lineTo(x - dx * n * .7f + dy * n, y - dy * n * .7f + dx * n); t.lineTo(x - dx * n * .7f - dy * n, y - dy * n * .7f - dx * n); t.close(); c.drawPath(t, p);
        }
    }

    /** a phone on the game's ground; what is on its screen goes into the box that comes back, 312 x 584 */
    private FrameLayout phone(int top, int low) {
        FrameLayout body = new FrameLayout(a); body.setBackground(a.round(GameLook.CARD, 54)); FrameLayout.LayoutParams p = new LayoutParams(a.px(340), a.px(H), Gravity.CENTER); side.addView(body, p);
        FrameLayout in = new FrameLayout(a); in.setLayoutDirection(Dir.layout()); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, low}); g.setCornerRadius(a.px(42)); in.setBackground(g); in.setClipToOutline(true);
        body.addView(in, new LayoutParams(a.px(312), a.px(H - 28), Gravity.CENTER)); return in;
    }
    private void put(FrameLayout in, View v, float w, float h, float x, float y) { FrameLayout.LayoutParams p = new LayoutParams(a.px(w), a.px(h), Gravity.START | Gravity.TOP); p.setMarginStart(a.px(x)); p.topMargin = a.px(y); in.addView(v, p); }

    /** the four answers on the phone: `picked` is saffron and the others go dim, `finger` is under a finger just now; -1 none */
    void answers(int[] ground, String[] words, int picked, int finger) {
        FrameLayout in = phone(ground[0], ground[1]); float w = 136, h = 250, size = 38; for (String t : words) size = Math.min(size, a.fitLine(t, 38, w - 16));
        for (int i = 0; i < 4; i++) {
            float x = 14 + (i % 2) * (w + 12), y = 36 + (i / 2) * (h + 14); boolean on = i == picked, off = picked >= 0 && !on;
            FrameLayout f = new FrameLayout(a); f.setLayoutDirection(Dir.layout()); f.setBackground(a.round(on ? GameLook.GOLD : off ? GameLook.soft(GameLook.WORD, 0x61) : GameLook.CARD, 26));
            TextView tab = a.boxed(a.letter(i), 34, GameLook.WHITE); tab.setBackground(a.round(off ? GameLook.soft(GameLook.WHITE, 0x33) : GameLook.WORD, 16)); put(f, tab, 54, 54, 12, 12);
            TextView t = a.centered(words[i], size, off ? GameLook.soft(GameLook.WHITE, 0xD0) : GameLook.WORD, true); t.setSingleLine(true); put(f, t, w, 70, 0, 124); put(in, f, w, h, x, y);
            if (i == finger) finger(in, x + w / 2, y + 176);
        }
    }
    /** one big button with a word over it, as an «act» card has it */
    void button(int[] ground, String over, String word, boolean finger) {
        FrameLayout in = phone(ground[0], ground[1]); TextView t = a.centered(over, a.fitLine(over, 50, 250), GameLook.WORD, true); t.setBackground(a.round(GameLook.CARD, 30)); t.setPadding(0, 0, 0, a.px(10)); put(in, t, 276, 150, 18, 40);
        TextView b = a.centered(word, 76, GameLook.WORD, true); b.setPadding(0, 0, 0, a.px(12)); b.setBackground(a.round(GameLook.GOLD, 34)); put(in, b, 276, 300, 18, 252); if (finger) { if (s.moves) { b.setScaleX(.95f); b.setScaleY(.95f); b.animate().scaleX(1).scaleY(1).setDuration(300); } finger(in, 156, 470); }
    }
    /** a big word and a line under it, on a ground of its own */
    void says(int[] ground, String big, String small) {
        FrameLayout in = phone(ground[0], ground[1]); TextView t = a.centered(big, a.fitLine(big, 110, 276), GameLook.WHITE, true); t.setSingleLine(true); put(in, t, 292, 170, 10, 176);
        if (small != null) { TextView u = a.centered(small, a.fitLine(small, 46, 276), GameLook.WHITE, true); u.setSingleLine(true); put(in, u, 292, 90, 10, 340); }
    }
    /** a finger comes down here: a soft round mark */
    private void finger(FrameLayout in, float x, float y) {
        View v = new View(a); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(GameLook.soft(GameLook.WORD, 0x70)); v.setBackground(g); put(in, v, 92, 92, x - 46, y - 46);
        if (s.moves) { v.setScaleX(2f); v.setScaleY(2f); v.setAlpha(0); v.animate().scaleX(1).scaleY(1).alpha(1).setDuration(300); }
    }
}
