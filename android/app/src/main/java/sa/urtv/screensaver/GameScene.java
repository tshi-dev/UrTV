package sa.urtv.screensaver;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything on a game's screen that is only there to be looked at: the place behind, the characters, the cushions (docs/GAMES-LOOK.md). It is ONE layer: with the
 * «simple look» (`on` false, GamePrefs.simple) each call here adds nothing and the screen keeps its words, its tiles and its buttons where they are. The places are
 * written as in the approved drawing, from the left edge of the Arabic screen; English is its mirror. Nothing here takes the focus or is read aloud.
 */
final class GameScene {
    static final int STILL = 0, BOB = 1, ACT = 2;
    private boolean on; final boolean moves; private final boolean rtl; private final float scale; private final Context ctx; private final GameArt art; private FrameLayout root;
    private final List<ValueAnimator> running = new ArrayList<>(); private boolean resting;
    private String placeKey = ""; private Bitmap place;

    /** `moves`: animations are on, the TV is not a weak one and the light mode is off; else every picture stands still */
    GameScene(Context c, FrameLayout root, float scale, Typeface display, boolean on, boolean moves, boolean low, boolean rtl) {
        ctx = c; this.root = root; this.scale = scale; this.on = on; this.moves = moves; this.rtl = rtl; art = new GameArt(c, display, low);
    }
    GameArt art() { return art; }
    /** the people's pictures for a figure a game puts together itself (the keeper with the gloves, PenaltyArt); null in the simple look, like every call here */
    GameArt figures() { return on ? art() : null; }

    /** the characters' own painter: a picture is read and cut there, never on the screen's thread; one that is there already is shown at once. A test may set `painter` to one that runs at once. */
    static java.util.concurrent.Executor painter; private java.util.concurrent.ExecutorService own; private boolean closed;
    void fill(ImageView v, int who, char look, int w) {
        Bitmap b = art.personKept(who, look, w); if (b != null) { v.setTag(null); v.setImageBitmap(b); return; }
        Object turn = new Object(); v.setTag(turn); java.util.concurrent.Executor with = with(); if (with != null) with.execute(() -> put(v, turn, art.person(who, look, w)));
    }
    interface Making { Bitmap make(); }
    /** a picture that has to be made: on the painter, then into its view; none at all leaves the view empty, never with the picture it had before */
    void later(ImageView v, Making m) {
        Object turn = new Object(); v.setTag(turn); java.util.concurrent.Executor with = with(); if (with != null) with.execute(() -> put(v, turn, m.make()));
    }
    /** the painter; null when the screen is closed */
    private java.util.concurrent.Executor with() {
        if (painter != null) return painter;
        if (closed) return null;
        if (own == null) own = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "game-people"); t.setPriority(Thread.NORM_PRIORITY - 1); t.setDaemon(true); return t; });
        return own;
    }
    /** on the painter: shows what was made, if the view still waits for it */
    private void put(ImageView v, Object turn, Bitmap made) {
        Runnable show = () -> { if (!closed && v.getTag() == turn) v.setImageBitmap(made != null && !made.isRecycled() ? made : null); }; if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) show.run(); else main.post(show);
    }
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    /** a view for a character, filled when its picture is there */
    private ImageView man(int who, char look, int w) { ImageView v = picture(null); fill(v, who, look, w); return v; }
    /** true: the full look; false: the simple one */
    boolean on() { return on; }
    /** «طريقة اللعب» shows a screen of the game in a box of its own, drawn as in the simple look: no people outside the game. Undone right after (GameActivity.howtoDraw). */
    private boolean was; void into(FrameLayout r, boolean plain) { root = r; if (plain) { was = on; on = false; } else on = was; }
    void on(boolean v) { if (v != on) { stop(); on = v; place = null; placeKey = ""; } }
    private int px(float v) { return Math.round(v * scale); }

    /** a box of the drawing: `x` from the left edge in Arabic, mirrored in English */
    FrameLayout.LayoutParams box(float w, float h, float x, float y) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.LEFT | Gravity.TOP);
        p.leftMargin = px(rtl ? x : 1920 - x - w); p.topMargin = px(y); return p;
    }

    /** the place behind everything, drawn once while the screen stays in it; false when there is none (the simple look, or no memory for it): the caller's plain ground shows */
    boolean place(String... names) { return on && table(names); }
    /** a place that is the game itself (a table to play on): the simple look keeps it and loses only the people (R-1261) */
    boolean table(String... names) {
        String key = String.join("+", names);
        if (!key.equals(placeKey)) { place = null; place = art.place(px(1920), px(1080), !rtl, true, names); placeKey = place == null ? "" : key; }
        if (place == null) return false;
        root.addView(picture(place), new FrameLayout.LayoutParams(-1, -1));
        return true;
    }
    /** a woven pattern over a whole box, cells of `cell` design pixels: the page's quiet stars, the band under it */
    View weave(String name, float cell) { return on ? ground(name, cell) : null; }
    /** the same as the ground a game is played on: the simple look keeps it (R-1262) */
    View ground(String name, float cell) {
        Bitmap b = art.weave(name, px(cell)); if (b == null) return null;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(ctx.getResources(), b);
        d.setTargetDensity(ctx.getResources().getDisplayMetrics()); b.setDensity(ctx.getResources().getDisplayMetrics().densityDpi); d.setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
        View v = new View(ctx); v.setBackground(d); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return v;
    }
    private ImageView picture(Bitmap b) {
        ImageView v = new ImageView(ctx); if (b != null) v.setImageBitmap(b); v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); v.setFocusable(false); return v;
    }
    /** a character with its shoulders at y + 222/200 of `w`; `move`: it stands, breathes, or jumps for its turn. Null in the simple look. */
    View man(int who, char look, float x, float y, float w, int move) {
        if (!on) return null;
        ImageView v = man(who, look, px(w)); float k = w / 200;
        root.addView(v, box(GameArt.BOX_W * k, GameArt.BOX_H * k, x + GameArt.BOX_X * k, y));
        if (move != STILL) sway(v, move, who);
        return v;
    }
    /** the same, sitting behind something whose edge is at `edge`: the drawing ends there, also while the character moves; the box to take away when the screen changes */
    View manBehind(int who, char look, float x, float y, float w, float edge, int move) {
        if (!on) return null;
        ImageView v = man(who, look, px(w)); float k = w / 200, over = 40;   // room above for a jump
        FrameLayout f = new FrameLayout(ctx); f.setClipChildren(true); f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(GameArt.BOX_W * k), px(GameArt.BOX_H * k), Gravity.LEFT | Gravity.TOP); p.topMargin = px(over); p.bottomMargin = -px(GameArt.BOX_H * k);
        f.addView(v, p); root.addView(f, box(GameArt.BOX_W * k, edge - y + over, x + GameArt.BOX_X * k, y - over));
        if (move != STILL) sway(v, move, who);
        return f;
    }
    /** the same inside a card, its middle at `mid` from the card's left edge and its shoulders a little under `foot`, where the card cuts it; it stands still */
    void manIn(FrameLayout card, int who, char look, float mid, float foot, float w) {
        if (!on) return;
        float k = w / 200; FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(GameArt.BOX_W * k), px(GameArt.BOX_H * k), Gravity.LEFT | Gravity.TOP); p.leftMargin = px(mid - GameArt.BOX_W * k / 2); p.topMargin = px(foot + 12) - p.height; card.addView(man(who, look, px(w)), p);
    }
    /** a cushion c0 to c3 or the empty seat, `uw` x `uh` units */
    View piece(String name, float uw, float uh, float x, float y, float w) {
        if (!on) return null;
        Bitmap b = art.piece(name, uw, uh, px(w)); if (b == null) return null;
        View v = picture(b); root.addView(v, box(w, w * uh / uw, x, y)); return v;
    }
    /** the small move of someone who sits, or waits for their turn; nothing on a TV where nothing moves */
    void sway(View v, int move, int who) {
        if (!moves || resting) return;
        v.setPivotX(px(1) + v.getLayoutParams().width / 2f); v.setPivotY(v.getLayoutParams().height);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v, PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0, -px(move == ACT ? 20 : 8)), PropertyValuesHolder.ofFloat(View.ROTATION, 0, move == ACT ? -2f : 1.2f));
        a.setDuration(move == ACT ? 550 : 1700); a.setRepeatMode(ValueAnimator.REVERSE); a.setRepeatCount(ValueAnimator.INFINITE); a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start(); a.setCurrentPlayTime((SystemClock.uptimeMillis() + who * 600L) % (a.getDuration() * 2));   // the same beat after the screen is drawn again: nobody jumps back
        running.add(a);
    }
    /** someone has just sat down: the view pops up once */
    void pop(View v) {
        if (v == null || !moves || resting) return;
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v, PropertyValuesHolder.ofFloat(View.SCALE_X, .2f, 1), PropertyValuesHolder.ofFloat(View.SCALE_Y, .2f, 1));
        a.setDuration(420); a.setInterpolator(new OvershootInterpolator(1.6f)); once(a, () -> { v.setScaleX(1); v.setScaleY(1); });
    }
    /** a move that ends by itself. `end` puts everything in its place, also when the screen stops it half way; behind another screen it goes there at once */
    void once(ValueAnimator a, Runnable end) {
        if (resting) { end.run(); return; }
        a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { running.remove(a); end.run(); } });
        running.add(a); a.start();
    }
    /** what sways in `group` stops: it leaves the screen while the rest stays */
    void still(android.view.ViewGroup group) {
        for (ValueAnimator a : new ArrayList<>(running)) { Object v = a instanceof ObjectAnimator ? ((ObjectAnimator) a).getTarget() : null; if (v instanceof View && ((View) v).getParent() == group) { running.remove(a); a.cancel(); } }
    }
    /** nothing moves any more: the screen is about to be drawn again, or left the front */
    void stop() { List<ValueAnimator> was = new ArrayList<>(running); running.clear(); for (ValueAnimator a : was) a.cancel(); }
    /** another screen is in front: what moves stops, and nothing drawn from here on moves (a late answer may still draw) until wake() */
    void rest() { resting = true; stop(); }
    void wake() { resting = false; }
    int moving() { return running.size(); }
    /** the screen is closed: its bitmaps go */
    void close() { closed = true; if (own != null) own.shutdownNow(); stop(); place = null; placeKey = ""; art.close(); }
}
