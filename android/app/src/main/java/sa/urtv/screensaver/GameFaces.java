package sa.urtv.screensaver;

import android.graphics.Bitmap;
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
 * «اختر شخصيتك» with the remote (docs/GAMES-LOOK.md): opened beside a name on the names' page. The 32 characters stand in four rows of eight, the one in focus large beside
 * them, and under them its own skin and the six tones a phone offers. OK on a character takes it and goes down to the tones, OK on a tone closes the page; Back closes it at any
 * time and what was taken stays. One that another side took is dim. A step of the arrows changes only the two boxes and the large picture; the drawings are made in a thread of
 * their own, so the first opening does not hold the keys on a weak TV. The moves are GamePeople.step (tests/GameFacesTest.java).
 */
final class GameFaces {
    interface Took { void took(int look); }

    private static final float X = 90, Y = 214, STEP_X = 152, STEP_Y = 150, TONE_Y = 832, TONE_X = 400, TONE_STEP = 118;
    private final GameActivity a; private final String name; private final String[] with; private final Took took;
    private int look, at, tone; private boolean tones;
    private final FrameLayout[] cells = new FrameLayout[GamePeople.IDS.length]; private FrameLayout row; private ImageView large;
    private final ExecutorService painter = Executors.newSingleThreadExecutor(); private volatile int wanted; private boolean open = true;

    /** `look`: the character this side has now; `with`: who has each character, null where it is free */
    GameFaces(GameActivity a, String name, int look, String[] with, Took took) { this.a = a; this.name = name; this.look = look; this.with = with; this.took = took; at = GamePeople.who(look); tone = GamePeople.tone(look); }

    void close() { open = false; painter.shutdownNow(); }

    void draw() {
        a.page(S.t("اختر شخصيتك"), name);
        for (int i = 0; i < cells.length; i++) {
            FrameLayout f = cells[i] = new FrameLayout(a); ImageView v = new ImageView(a); v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(a.px(124), a.px(124), Gravity.CENTER); f.addView(v, p); final int who = i; if (with[i] != null) v.setAlpha(.3f);
            paint(v, who, 112, -1); f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); back(i);
            a.root.addView(f, a.at(STEP_X, STEP_Y, X + i % GamePeople.COLS * STEP_X, Y + i / GamePeople.COLS * STEP_Y));
        }
        large = new ImageView(a); large.setScaleType(ImageView.ScaleType.FIT_CENTER); large.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); a.root.addView(large, a.atEnd(420, 440, 96, 330)); show();
        row = new FrameLayout(a); a.root.addView(row, a.at(GamePeople.COLS * STEP_X, 120, X, TONE_Y)); toneRow();
        a.hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("تم"));
    }
    /** a character's box in its own colour: the ring on the one in focus, a saffron line round the one this side has */
    private void back(int i) {
        GradientDrawable g = a.round(a.scene.art().back(i), 24); boolean focus = i == at && !tones;
        if (i == GamePeople.who(look)) g.setStroke(a.px(9), GameLook.GOLD);
        cells[i].setBackground(a.rimmed(g, focus));
    }
    private void show() { paint(large, GamePeople.look(at, tone), 380, ++wanted); }
    private void toneRow() {
        row.removeAllViews(); int own = a.scene.art().skin(at); if (own == 0) return;   // an animal and the computer have no skin to choose
        String word = S.t("لون البشرة"); android.widget.TextView t = a.centered(word, a.fitLine(word, 46, TONE_X - X - 20), GameLook.LAMP, true); row.addView(t, a.at(TONE_X - X - 20, 110, 0, 0));
        for (int i = 0; i <= GamePeople.TONES; i++) {
            GradientDrawable g = a.round(i == 0 ? own : a.scene.art().tone(i), 24); if (GamePeople.look(at, i) == look) g.setStroke(a.px(9), GameLook.GOLD);
            View v = new View(a); v.setBackground(a.rimmed(g, tones && i == tone)); row.addView(v, a.at(TONE_STEP, 110, TONE_X - X + i * TONE_STEP, 0));
        }
    }
    /** `turn`: the large picture's number, an older one is not shown any more; -1 for a box */
    private void paint(ImageView into, int who, float w, int turn) {
        try { painter.execute(() -> { if (turn >= 0 && turn != wanted) return; Bitmap b = a.scene.art().person(who, GamePeople.CALM, a.px(w)); a.runOnUiThread(() -> { if (open && b != null && !b.isRecycled() && (turn < 0 || turn == wanted)) into.setImageBitmap(b); }); }); }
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
        at = to; tone = at == GamePeople.who(look) ? GamePeople.tone(look) : 0; back(was); back(at); toneRow(); show();
        return false;
    }
}
