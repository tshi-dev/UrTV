package sa.urtv.home;

import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import sa.urtv.home.setup.TvCleanLast;
import sa.urtv.home.setup.TvCleaner;

/**
 * 4.6: the home's button «تنظيف» (there only when the person turned it on, on the page): the temporary files and the open apps in one press. The first press says what it does and asks,
 * once. What was done stands in the cards' place for a few seconds: one line with the space before and after, as it was read (R-1540). It takes no focus, no key goes to it, nothing
 * under it moves, and it goes by itself. Without the line to the TV the button opens the page, which says what is needed.
 */
final class TvCleanPill {
    private static final int SHOWN_MS = 8000;

    private final MainActivity home;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable gone = this::hide;
    private View line;
    private boolean busy;

    TvCleanPill(MainActivity home) { this.home = home; }

    /** the button was pressed (behind the family's lock) */
    void press() {
        if (busy) return;
        if (TvCleaner.asked(home)) { go(); return; }
        new Ask(home, R.drawable.ic_clean, S.t("تنظيف بضغطة وحدة"), asks())
                .answer(S.t("نظّف"), () -> { TvCleaner.setAsked(home); if (TvCleaner.pill(home)) go(); return true; }).answer(S.t("إلغاء"), null).show();
    }

    /** what a press will do: the last way (R-1549) */
    private String asks() {
        TvCleanLast.Way w = TvCleaner.way(home);
        return w == TvCleanLast.Way.PICKS ? S.t("نمسح الملفات المؤقتة ونسكّر اللي اخترته آخر مرة. تسجيل دخولك يبقى، واللي يشتغل الحين ما نلمسه.")
                : w == TvCleanLast.Way.ALL ? S.t("نمسح الملفات المؤقتة ونسكّر كل التطبيقات المفتوحة. تسجيل دخولك يبقى، واللي يشتغل الحين ما نلمسه.")
                : S.t("نمسح الملفات المؤقتة ونسكّر التطبيقات المفتوحة غير يوتيوب ونتفلكس. تسجيل دخولك يبقى، واللي يشتغل الحين ما نلمسه.");
    }

    private void go() {
        if (busy) return;
        busy = true;
        final android.content.Context app = home.getApplicationContext();
        final GlassStyle.Look look = GlassSource.look(home);
        show(look, S.t("لحظات، ننظّف الحين"), "", null, false, false);
        new Thread(() -> {
            final boolean may = TvCleaner.line(app);
            final boolean picks = TvCleaner.way(app) == TvCleanLast.Way.PICKS;
            final TvCleaner.Done d = may ? TvCleaner.cleanAsLast(app) : null;
            final boolean none = d != null && d.trimmed && d.sorry.isEmpty() && picks && d.wanted == 0;
            handler.post(() -> {
                busy = false;
                if (home.isDestroyed() || home.isFinishing()) return;
                hide();
                if (!home.cleanLineHere()) return;   // R-1755: another screen, the apps below, the guests: what was done is not said over them
                home.askPass();   // R-1695: the photo files may be gone
                if (d == null) { home.startActivity(new android.content.Intent(home, TvCleanActivity.class)); return; }
                String did = TvCleanWords.did(d) + (none ? " " + S.t("ما فيه شي مفتوح من اللي اخترته آخر مرة") + "." : "");
                if (d.trimmed && d.sorry.isEmpty()) show(look, S.t("خلّصنا التنظيف"), did + (d.before >= 0 && d.after >= 0 && !d.freed() ? " " + S.t("المساحة ما تغيّرت") + "." : ""), d.freed() ? d : null, true, true);
                else show(look, did.isEmpty() ? S.t("ما قدرنا ننظّف") : did, d.sorry, null, true, false);
            });
        }, "tv-clean").start();
    }

    /** its line stands over the home (R-1695) */
    boolean up() { return line != null; }

    void hide() {
        handler.removeCallbacks(gone);
        if (line != null && line.getParent() != null) ((ViewGroup) line.getParent()).removeView(line);
        line = null;
    }

    private int px(float v) { return CouchPlan.px(v, home.getResources().getDisplayMetrics().heightPixels); }

    private static final int LETTERS = 12;   // R-1546: as in the page

    private TextView text(String s, float size, String face, int color) {
        TextView t = new WordsText(home);
        t.setText(s);
        t.setTypeface(OurFace.of(home, face));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(size) * Math.max(1f, Math.min(1.15f, home.getResources().getConfiguration().fontScale)));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setPadding(0, px(LETTERS), 0, px(LETTERS));
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    /** {@code d}: the two numbers at the end, or null for none; {@code timed}: it goes by itself; {@code well}: with the check */
    private void show(GlassStyle.Look look, String title, String under, TvCleaner.Done d, boolean timed, boolean well) {
        hide();
        FrameLayout root = home.findViewById(android.R.id.content);
        if (root == null) return;
        LinearLayout box = new LinearLayout(home);
        box.setLayoutDirection(Dir.layout());
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(px(32), 0, px(32), 0);
        box.setBackground(GlassPaint.fill(home, PageVeil.box(look) | 0xFF000000, 16, 0));   // nothing of the cards shows through it
        box.setFocusable(false);
        box.setClickable(false);
        ImageView mark = new ImageView(home);
        mark.setImageResource(well ? R.drawable.ic_check : R.drawable.ic_clean);
        mark.setColorFilter(look.text);
        mark.setPadding(px(20), px(20), px(20), px(20));
        mark.setBackground(GlassPaint.fill(home, look.text & 0xFFFFFF | 0x1E000000, 10, 0));
        box.addView(mark, new LinearLayout.LayoutParams(px(80), px(80)));
        LinearLayout words = new LinearLayout(home);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        words.addView(text(title, 36, OurFace.MEDIUM, look.text), new LinearLayout.LayoutParams(-1, -2));
        if (!under.isEmpty()) {
            LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, -2);
            up.topMargin = px(8 - 2 * LETTERS);
            words.addView(text(under, 27, OurFace.REGULAR, look.sub), up);
        }
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.setMarginStart(px(28));
        box.addView(words, wp);
        if (d != null) { stat(box, look, S.t("المساحة قبل"), d.before); stat(box, look, S.t("المساحة الحين"), d.after); }
        RectF at = home.cardsPlace();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round(at.width()), Math.round(at.height()), Gravity.TOP | Dir.start());
        p.leftMargin = p.rightMargin = Math.round(Dir.rtl() ? home.getResources().getDisplayMetrics().widthPixels - at.right : at.left);
        p.topMargin = Math.round(at.top);
        root.addView(line = box, p);
        box.announceForAccessibility(under.isEmpty() ? title : title + ". " + under);
        if (timed) handler.postDelayed(gone, SHOWN_MS);
    }

    private void stat(LinearLayout to, GlassStyle.Look look, String label, long bytes) {
        LinearLayout c = new LinearLayout(home);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(Dir.layout());
        c.addView(text(label, 27, OurFace.REGULAR, look.sub));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-2, -2);
        np.topMargin = px(6 - 2 * LETTERS);
        c.addView(text(TvCleanWords.size(bytes), 36, OurFace.MEDIUM, look.text), np);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(px(48));
        to.addView(c, p);
    }
}
