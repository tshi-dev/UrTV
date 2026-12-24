package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Map;

/**
 * «ترتيب الشاشة» (the owner's «yes» on v-layouts, 22 Dec 2026): where the cards are, chosen by picture. Four pictures of this very home (HomeMini: its scene, clock, apps and what its
 * cards said last), OK on one keeps it (the settings app's «cardsPlace») and marks it. The cards themselves are never changed here: «بلا بطاقات» only hides them. The four are
 * «كنبة»'s; on another look the page says that a choice turns the home to it. Opened from the settings only (a signature permission).
 */
public class LayoutsActivity extends MiniPage {
    /** px of the approved picture */
    private static final int TOP = 206, CELL_W = 644, CELL_H = 414, GAP_X = 72, GAP_Y = 10, PAD = 12, SHOT_W = 620, SHOT_H = 349;

    private final Cell[] cells = new Cell[CouchPlan.PLACES.length];
    private TextView under;
    private String now;   // the place kept now; null: another look is on, none of the four

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        under = head(S.t("ترتيب الشاشة"), S.t("اضغط اختيار على الشكل اللي يعجبك"), Math.min(big, 1.15f), big > 1f ? 44 : 62);   // the four pictures fill the page: its title grows less than the rest
        String[] names = {S.t("صف بطاقات"), S.t("بطاقة كبيرة"), S.t("بطاقات على الجنب"), S.t("بلا بطاقات")};
        int left = (1920 - 2 * CELL_W - GAP_X) / 2;
        for (int i = 0; i < cells.length; i++) {
            cells[i] = new Cell(CouchPlan.PLACES[i], names[i]);
            root.addView(cells[i], at(CELL_W, CELL_H, Dir.start(), left + (i % 2) * (CELL_W + GAP_X), TOP + (i / 2) * (CELL_H + GAP_Y)));
        }
        for (int i = 0; i < cells.length; i++) {   // every arrow stays on the four
            int across = i ^ 1, down = i ^ 2;
            boolean first = i % 2 == 0;
            cells[i].setNextFocusLeftId(cells[first == Dir.rtl() ? across : i].getId());
            cells[i].setNextFocusRightId(cells[first == Dir.rtl() ? i : across].getId());
            cells[i].setNextFocusUpId(cells[i < 2 ? i : down].getId());
            cells[i].setNextFocusDownId(cells[i < 2 ? down : i].getId());
        }
        ConfigSnapshot k = ConfigSnapshot.known();
        if (k == null) k = ConfigSnapshot.ui(this);
        mark(k);
        int at = 0;
        for (int i = 0; i < cells.length; i++) if (cells[i].place.equals(now)) at = i;
        cells[at].requestFocus();
        draw();
    }

    private void mark(ConfigSnapshot k) {
        now = "couch".equals(k.homeLayout) ? k.cardsPlace : null;
        under.setText(now == null ? S.t("هذي الترتيبات لشكل كنبة، وإذا اخترت واحد يصير شكل شاشتك") : S.t("اضغط اختيار على الشكل اللي يعجبك"));
        for (Cell c : cells) c.mark(c.place.equals(now));
    }

    /** the four pictures, one after another off the UI thread: the scene is read once for the clock in the middle and once for the one beside it */
    private void draw() {
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            try {
                final ConfigSnapshot cfg = ConfigSnapshot.read(app);
                runOnUiThread(() -> { if (!isDestroyed()) mark(cfg); });
                List<Bitmap> icons = HomeMini.icons(app, 9, px(CouchPlan.ICON), GlassSource.light(app));
                Map<String, CardWords> words = CardWords.read(app);
                HomeMini mid = null;
                for (final Cell c : cells) {
                    if (isDestroyed()) return;
                    ConfigSnapshot as = cfg.placed(c.place);
                    HomeMini m = CouchPlan.aside(c.place, as.cards().size(), Dir.rtl()) != 0 ? new HomeMini(app, as) : mid == null ? mid = new HomeMini(app, as) : mid;
                    final Bitmap b = m.home(c.place, icons, words);
                    runOnUiThread(() -> { if (!isDestroyed()) c.shot.setImageBitmap(b); });
                }
            } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.w("UrTVHome", "layout pictures", e); }   // no pictures on this TV: the names work without them
        });
    }

    private void choose(final Cell c) {
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            final boolean ok = write(app, "cards_place", c.place);
            ConfigSnapshot.expire();
            final ConfigSnapshot cfg = ConfigSnapshot.read(app);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!ok) { Toast.makeText(this, S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), Toast.LENGTH_LONG).show(); return; }
                mark(cfg);
            });
        });
    }

    /** one value of the settings app, which checks it and writes it (its own rules, the same as from the computer) */
    static boolean write(android.content.Context c, String key, String value) {
        Bundle e = new Bundle();
        e.putString(key, value);
        return write(c, e);
    }

    static boolean write(android.content.Context c, Bundle e) {
        try {
            Bundle r = c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "phone_set", null, e);
            return r != null && r.getBoolean("ok");
        } catch (RuntimeException x) { return false; }
    }

    /** a picture with its name under it; white under the focus, «شاشتك الآن» on the one that is kept */
    private final class Cell extends LinearLayout {
        final String place;
        final ImageView shot = new ImageView(LayoutsActivity.this);
        private final TextView name, mark;

        Cell(String place, String called) {
            super(LayoutsActivity.this);
            this.place = place;
            setId(View.generateViewId());
            setOrientation(VERTICAL);
            setFocusable(true);
            setClickable(true);
            setPadding(px(PAD), px(PAD), px(PAD), 0);
            shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
            shot.setBackground(GlassPaint.fill(LayoutsActivity.this, look.panel, 0, 0));
            shot.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(18)); } });
            shot.setClipToOutline(true);
            shot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(shot, new LayoutParams(px(SHOT_W), px(SHOT_H)));
            FrameLayout line = new FrameLayout(LayoutsActivity.this);
            name = text(called, 28, medium, look.text);
            mark = text(S.t("شاشتك الآن"), 24, medium, 0xFF179A43);
            for (TextView t : new TextView[] {name, mark}) { t.setSingleLine(true); t.setIncludeFontPadding(false); }
            line.addView(name, side(Dir.start()));
            line.addView(mark, side(Dir.end()));
            addView(line, new LayoutParams(-1, 0, 1f));
            setOnClickListener(v -> choose(this));
            dress(false);
        }

        private FrameLayout.LayoutParams side(int g) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, g | android.view.Gravity.CENTER_VERTICAL);
            p.leftMargin = p.rightMargin = px(10);
            return p;
        }

        void mark(boolean on) {
            mark.setVisibility(on ? VISIBLE : GONE);
            setSelected(on);
            setContentDescription(name.getText() + (on ? S.sep() + mark.getText() : ""));
        }

        private void dress(boolean has) {
            setBackground(has ? GlassPaint.fill(LayoutsActivity.this, look.focus, 14, 0) : null);
            name.setTextColor(has ? look.onFocus : look.text);
            mark.setTextColor(has ? look.light ? 0xFF7FE0A0 : 0xFF12803A : look.light ? 0xFF12803A : 0xFF5FD98A);   // green that reads on both papers
            setElevation(has ? px(16) : 0);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
        }
    }
}
