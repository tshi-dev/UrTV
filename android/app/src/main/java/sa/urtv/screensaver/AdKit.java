package sa.urtv.screensaver;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * What the two ads share (docs/ADS.md): the drawing's 1920 x 1080 box, a word's picture, a card with its hard shadow and its focus ring, the X, the QR, and the
 * one clock that moves them. A move only sets a view's place, size, turn and alpha: nothing is drawn or laid out again, and nothing runs once it is over.
 * The same file in both apps (tests/ads_test.py).
 */
final class AdKit {
    private AdKit() { }

    // ---- the moves, as the websites' own style sheets have them

    static final Interpolator OUT = new PathInterpolator(0f, 0f, .58f, 1f), IN_OUT = new PathInterpolator(.42f, 0f, .58f, 1f);

    /** how far (0 to 1) a move that starts at `from` and takes `time` is at `ms` */
    static float part(float ms, float from, float time, Interpolator i) {
        float p = Math.max(0f, Math.min(1f, (ms - from) / time));
        return p == 0f || p == 1f ? p : i.getInterpolation(p);
    }

    /** comes up into its place while it appears */
    static void rise(View v, float p, float by) { v.setAlpha(p); v.setTranslationY((1f - p) * by); }

    /** a picture at a moment of its move */
    interface Pose { void at(float ms); }
    /** told that something plays, or may (true), or that nothing does (false); on any thread */
    interface Heard { void heard(boolean plays); }
    /**
     * Whether the Quran, the radio or an adhan plays. One look: the answer asked for now, never one from before, and after it `true` at once each time the
     * playback changes, until the look is ended. Whoever cannot tell says true.
     */
    interface Quiet { Runnable listen(Heard h); }

    /** animations are on in the TV's settings and this is not a weak TV («الوضع الخفيف») */
    static boolean moves(Context c) {
        return Motion.move(c) > 0 && Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    /**
     * One move of a view, from 0 to `end` ms. It starts only after a fresh answer that nothing plays, and any change of the playback ends it. Stopped, not allowed
     * to move, or with no answer, the view stands finished. It stops by itself when its view leaves the screen.
     */
    static final class Move implements View.OnAttachStateChangeListener {
        static final long WAIT_MS = 1500;   // no answer by then: as if something plays
        private final View view; private final Pose pose; private final float end; private final Quiet quiet;
        private ValueAnimator run; private Runnable look; private int turn; private boolean waits;
        private final Runnable late = () -> { if (waits) stop(); };

        Move(View view, float end, Quiet quiet, Pose pose) { this.view = view; this.end = end; this.quiet = quiet; this.pose = pose; view.addOnAttachStateChangeListener(this); }

        boolean running() { return run != null; }

        /** the picture its move starts from, until play() (finished, where nothing may move) */
        void hold() { pose.at(moves(view.getContext()) ? 0f : end); }

        /** from its start, once the answer is there; till then the view stays as it is */
        void play() {
            over();
            if (!view.isAttachedToWindow() || !moves(view.getContext())) { pose.at(end); return; }
            final int mine = turn;
            waits = true;
            view.postDelayed(late, WAIT_MS);
            look = quiet.listen(plays -> view.post(() -> {
                if (mine != turn) return;   // stopped, or another play, meanwhile
                if (plays) stop(); else if (waits) start();
            }));
        }

        private void start() {
            waits = false;
            view.removeCallbacks(late);
            if (!view.isAttachedToWindow() || !moves(view.getContext())) { stop(); return; }
            final ValueAnimator a = ValueAnimator.ofFloat(0f, end);
            a.setDuration((long) end); a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(x -> {
                if (run != a) return;
                pose.at((Float) a.getAnimatedValue());
                if (a.getAnimatedFraction() >= 1f) over();
            });
            run = a;
            pose.at(0f);
            a.start();
        }

        /** nothing of this move is left to come: no answer, no frame */
        private void over() {
            turn++;
            waits = false;
            view.removeCallbacks(late);
            Runnable l = look; look = null;
            if (l != null) l.run();
            ValueAnimator was = run; run = null;
            if (was != null) was.cancel();
        }

        void stop() { over(); pose.at(end); }

        @Override public void onViewAttachedToWindow(View v) { }
        @Override public void onViewDetachedFromWindow(View v) { stop(); }
    }

    // ---- the pieces

    /**
     * A box of the drawing: its children by their distance from the start edge (the right in Arabic, the left in English), in pixels of a 1920 wide screen.
     * `pad`: room of its own around the drawn box for a shadow, a ring or a label. Nothing is ever drawn outside a view, so a move redraws its own place only.
     */
    static class Box extends FrameLayout {
        final float scale, pad;
        Box(Context c) { this(c, 0); }
        Box(Context c, float pad) {
            super(c);
            this.pad = pad;
            scale = c.getResources().getDisplayMetrics().widthPixels / 1920f;
            setLayoutDirection(Dir.layout());
        }
        /** on a card: the box's own size is the card's */
        Box(Context c, Card card) { this(c, card.pad); setBackground(card); }
        int px(float v) { return Math.round(v * scale); }
        <V extends View> V put(V v, float x, float y, float w, float h) {
            float own = v instanceof Box ? ((Box) v).pad : 0;
            LayoutParams p = new LayoutParams(px(w + 2 * own), px(h + 2 * own), Gravity.START | Gravity.TOP);
            p.setMarginStart(px(pad + x - own)); p.topMargin = px(pad + y - own);
            addView(v, p);
            return v;
        }
        /** words (or a logo) as a picture; colour 0: the picture's own */
        View word(int picture, int colour, float x, float y, float w, float h) {
            ImageView v = new ImageView(getContext());
            v.setImageResource(picture); v.setScaleType(ImageView.ScaleType.FIT_XY);
            if (colour != 0) v.setImageTintList(ColorStateList.valueOf(colour));
            return put(v, x, y, w, h);
        }
        /** a box inside this one, on a card */
        Box card(Card c, float x, float y, float w, float h) { return put(new Box(getContext(), c), x, y, w, h); }
    }

    /** a rounded card: a fill, a line inside its edge, a hard shadow to the right and down, and a ring around it while it has the focus */
    static final class Card extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF();
        private static final float RING = 8, WIDE = 6;
        final float pad;   // the room around the card inside its view
        private final float s, radius, line, drop; private final int fill, edge, shade; private int ring; private boolean on;
        Card(float s, int fill, float radius, float line, int edge, float drop, int shade) { this(s, fill, radius, line, edge, drop, shade, drop); }
        Card(float s, int fill, float radius, float line, int edge, float drop, int shade, float pad) {
            this.s = s; this.fill = fill; this.radius = radius; this.line = line; this.edge = edge; this.drop = drop; this.shade = shade; this.pad = pad;
        }
        /** the room a card with a ring needs */
        static float room(float drop) { return drop + RING + WIDE / 2 + 1; }
        private void rect() { r.set(getBounds()); r.inset(pad * s, pad * s); }
        Card ring(int colour) { ring = colour; invalidateSelf(); return this; }
        void focus(boolean has) { if (on != has) { on = has; invalidateSelf(); } }
        boolean focused() { return on; }
        @Override public void draw(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            if (drop > 0) { rect(); r.offset(drop * s, drop * s); p.setColor(shade); c.drawRoundRect(r, radius * s, radius * s, p); }
            rect(); p.setColor(fill); c.drawRoundRect(r, radius * s, radius * s, p);
            p.setStyle(Paint.Style.STROKE);
            if (line > 0) { float h = line * s / 2f; r.inset(h, h); p.setStrokeWidth(line * s); p.setColor(edge); c.drawRoundRect(r, radius * s - h, radius * s - h, p); }
            if (on) {
                rect(); r.right += drop * s; r.bottom += drop * s; r.inset(-RING * s, -RING * s);
                p.setStrokeWidth(WIDE * s); p.setColor(ring); c.drawRoundRect(r, (radius + RING) * s, (radius + RING) * s, p);
            }
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** an ad (or its X) that OK opens: silent, with its ring (`c` null: it shows its focus itself); it names nobody as its next focus, itself least of all (Android 8.0, FocusLoop) */
    static void button(View v, Card c, String says, View.OnClickListener ok) {
        v.setFocusable(true); v.setClickable(true); v.setSoundEffectsEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false);
        v.setContentDescription(says);
        if (c != null) v.setOnFocusChangeListener((x, has) -> c.focus(has));
        v.setOnClickListener(ok);
    }

    /** the X of a page, at the end edge: the page's one button, so it has the focus from the start */
    static View close(Box page, Card c, int ink, float width, String says, View.OnClickListener ok) {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(ink); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(width * page.scale);
        Box v = new Box(page.getContext(), c) {
            @Override protected void onDraw(Canvas g) { float m = getWidth() / 2f, a = 14.7f * page.scale; g.drawLine(m - a, m - a, m + a, m + a, p); g.drawLine(m + a, m - a, m - a, m + a, p); }
        };
        button(v, c, says, ok);
        page.put(v, 1772, 48, 92, 92);
        v.requestFocus();
        return v;
    }

    interface Dark { boolean at(int x, int y); }
    /** a QR code of n modules in the middle of its white box: whole pixels a module, three modules of white or more on every side */
    static View qr(Context c, final int n, final Dark code, int ink) {
        final Paint p = new Paint(); p.setColor(ink);
        return new View(c) {
            @Override protected void onDraw(Canvas g) {
                int cell = Math.max(1, getWidth() / (n + 6)), at = (getWidth() - cell * n) / 2;
                for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (code.at(x, y)) g.drawRect(at + x * cell, at + y * cell, at + (x + 1) * cell, at + (y + 1) * cell, p);
            }
        };
    }
}
