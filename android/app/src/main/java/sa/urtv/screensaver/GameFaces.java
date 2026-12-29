package sa.urtv.screensaver;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * «اختر شخصيتك» with the remote (docs/GAMES-LOOK.md): opened beside a name on the names' page. The 52 characters stand in rows of eight, five of them on the page and the rest slides in, the careers as couples side by side; the one in focus is large beside
 * them, and under them its own skin and the six tones a phone offers. OK on a character takes it and goes down to the tones, OK on a tone closes the page; Back closes it at any
 * time and what was taken stays. One that another side took is dim. A step of the arrows changes only the two boxes and the large picture; the drawings are made in a thread of
 * their own, so the first opening does not hold the keys on a weak TV. The moves are GamePeople.step (tests/GameFacesTest.java).
 */
final class GameFaces {
    interface Took { void took(int look); }

    private static final float X = 90, Y = 214, STEP_X = 152, STEP_Y = 122, TONE_Y = 832, TONE_X = 400, TONE_STEP = 118; private static final int ROWS = 5;
    private final GameActivity a; private final String name; private final String[] with; private final Took took;
    private int look, at, tone; private boolean tones;
    private final FrameLayout[] cells = new FrameLayout[GamePeople.IDS.length]; private final View[] ticks = new View[cells.length]; private FrameLayout row, grid; private int top; private View above, below; private ImageView large;
    private final ExecutorService painter = Executors.newSingleThreadExecutor(); private volatile int wanted; private boolean open = true;

    /** `look`: the character this side has now; `with`: who has each character, null where it is free */
    GameFaces(GameActivity a, String name, int look, String[] with, Took took) { this.a = a; this.name = name; this.look = look; this.with = with; this.took = took; at = GamePeople.who(look); tone = GamePeople.tone(look); }

    void close() { open = false; painter.shutdownNow(); }

    void draw() {
        a.page(S.t("اختر شخصيتك"), name); int rows = (cells.length + GamePeople.COLS - 1) / GamePeople.COLS;
        FrameLayout frame = new FrameLayout(a); a.root.addView(frame, a.at(GamePeople.COLS * STEP_X, ROWS * STEP_Y, X, Y)); grid = new FrameLayout(a); frame.addView(grid, a.at(GamePeople.COLS * STEP_X, rows * STEP_Y, 0, 0));   // the frame cuts what stands outside it
        for (int i = 0; i < cells.length; i++) {
            FrameLayout f = cells[i] = new FrameLayout(a); ImageView v = new ImageView(a); v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(a.px(108), a.px(108), Gravity.CENTER); f.addView(v, p); ticks[i] = tick(f, 34, 6); final int who = i; if (with[i] != null) v.setAlpha(.3f);
            paint(v, who, 108, -1); f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); back(i);
            grid.addView(f, a.at(STEP_X, STEP_Y, i % GamePeople.COLS * STEP_X, i / GamePeople.COLS * STEP_Y));
        }
        a.root.addView(above = a.centered("▲", 34, GameLook.LAMP, true), a.at(64, 40, X + GamePeople.COLS * STEP_X, Y + 40)); a.root.addView(below = a.centered("▼", 34, GameLook.LAMP, true), a.at(64, 40, X + GamePeople.COLS * STEP_X, Y + ROWS * STEP_Y - 80));   // more rows, as on the ready screen
        slide();
        large = new ImageView(a); large.setScaleType(ImageView.ScaleType.FIT_CENTER); large.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); a.root.addView(large, a.atEnd(420, 440, 96, 330)); show();
        row = new FrameLayout(a); a.root.addView(row, a.at(GamePeople.COLS * STEP_X, 120, X, TONE_Y)); toneRow();
        a.hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("تم"));
    }
    /** the rows slide by whole rows, at once: one move of one layer, nothing is drawn again */
    private void slide() { top = GamePeople.top(at, top, ROWS); grid.setTranslationY(-a.px(top * STEP_Y)); above.setVisibility(top > 0 ? View.VISIBLE : View.INVISIBLE); below.setVisibility((top + ROWS) * GamePeople.COLS < cells.length ? View.VISIBLE : View.INVISIBLE); }
    /** a character's box in its own colour; the one in focus is a whole block of soft white, the one this side has is a whole block of saffron with a check, and both stand a little bigger */
    private void back(int i) {
        boolean focus = i == at && !tones, mine = i == GamePeople.who(look); View man = cells[i].getChildAt(0);
        cells[i].setBackground(focus ? a.round(GameLook.CARD, 24) : mine ? a.round(GameLook.GOLD, 24) : new InsetDrawable(a.round(a.scene.art().back(i), 18), a.px(6)));
        man.setScaleX(focus || mine ? 1.1f : 1f); man.setScaleY(man.getScaleX()); ticks[i].setVisibility(mine ? View.VISIBLE : View.GONE);
    }
    /** the check of what is chosen, in the box's corner: never the colour alone */
    private View tick(FrameLayout in, float size, float edge) {
        View v = new View(a) {
            private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path line = new Path();
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(); pen.setStyle(Paint.Style.FILL); pen.setColor(GameLook.WORD); c.drawCircle(w / 2, w / 2, w / 2, pen);
                line.rewind(); line.moveTo(w * .28f, w * .52f); line.lineTo(w * .44f, w * .68f); line.lineTo(w * .73f, w * .35f);
                pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); pen.setStrokeWidth(w * .12f); pen.setColor(GameLook.GOLD); c.drawPath(line, pen);
            }
        };
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(a.px(size), a.px(size), Gravity.TOP | Gravity.LEFT); p.leftMargin = p.topMargin = a.px(edge); in.addView(v, p); return v;
    }
    private void show() { paint(large, GamePeople.look(at, tone), 380, ++wanted); }
    private void toneRow() {
        row.removeAllViews(); int own = a.scene.art().skin(at); if (own == 0) return;   // an animal and the computer have no skin to choose
        String word = S.t("لون البشرة"); android.widget.TextView t = a.centered(word, a.fitLine(word, 46, TONE_X - X - 20), GameLook.LAMP, true); row.addView(t, a.at(TONE_X - X - 20, 110, 0, 0));
        for (int i = 0; i <= GamePeople.TONES; i++) {
            GradientDrawable g = a.round(i == 0 ? own : a.scene.art().tone(i), 18); boolean focus = tones && i == tone; FrameLayout v = new FrameLayout(a);
            if (focus) { LayerDrawable d = new LayerDrawable(new Drawable[] {a.round(GameLook.CARD, 24), g}); d.setLayerInset(1, a.px(16), a.px(16), a.px(16), a.px(16)); v.setBackground(d); } else v.setBackground(new InsetDrawable(g, a.px(10)));
            if (GamePeople.look(at, i) == look) tick(v, 38, 36);
            row.addView(v, a.at(TONE_STEP, 110, TONE_X - X + i * TONE_STEP, 0));
        }
    }
    /** `turn`: the large picture's number, an older one is not shown any more; -1 for a box */
    private void paint(ImageView into, int who, float w, int turn) {
        try { painter.execute(() -> { if (turn >= 0 && turn != wanted) return; Bitmap b = a.scene.art().person(who, GamePeople.CALM, a.px(w)); a.runOnUiThread(() -> { if (open && (turn < 0 || turn == wanted)) into.setImageBitmap(b != null && !b.isRecycled() ? b : null); }); }); }
        catch (RejectedExecutionException closed) { /* the page is gone */ }
    }

    /** true: the page is done */
    boolean key(boolean back, boolean ok, int dx, int dy) {
        if (back) return true;
        if (ok) {
            if (with[at] != null) { a.toast(S.t("هذي الشخصية مع %s", with[at])); return false; }
            int was = GamePeople.who(look); boolean done = tones || a.scene.art().skin(at) == 0;
            look = GamePeople.look(at, tone); took.took(look);
            if (done) return true;
            tones = true; back(was); back(at); toneRow(); return false;
        }
        if (tones) {
            if (dy < 0) { tones = false; back(at); toneRow(); return false; }
            int to = Math.max(0, Math.min(GamePeople.TONES, tone + dx)); if (to != tone) { tone = to; toneRow(); show(); }
            return false;
        }
        int to = GamePeople.step(at, dx, dy), was = at;
        if (to == at) { if (dy > 0 && with[at] == null && a.scene.art().skin(at) != 0) { tones = true; back(at); toneRow(); } return false; }
        at = to; tone = at == GamePeople.who(look) ? GamePeople.tone(look) : 0; slide(); back(was); back(at); toneRow(); show();
        return false;
    }
}
