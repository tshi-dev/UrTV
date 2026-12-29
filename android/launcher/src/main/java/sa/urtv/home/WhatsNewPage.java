package sa.urtv.home;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * The page of what is new with pictures (the drawing of 27 Dec 2026, in its 1920 x 1080 units): one row of tiles, over it the picture and the words of the one the focus is on. A press
 * makes the tile larger at once and moves the others aside (translation); the picture and the words come in by alpha. One big picture is in memory, read off the main thread at the
 * size it is shown; one that comes after the focus moved on is dropped. On a weak TV nothing moves. What a tile opens is WhatsNewActivity's.
 */
final class WhatsNewPage {
    private static final int SIDE = 96, TOP = 146, PIC_W = 1040, PIC_H = 585, WORDS_W = 600, GAP = 22, FOOT = 54;
    private static final int W = 221, H = 216, SHOT = 136, ON_W = 270, ON_H = 254, ON_SHOT = 176;

    private final Activity a;
    private final List<String[]> tiles;
    private final Consumer<String> open;
    private final GlassStyle.Look look;
    private final float k, letters;
    private final boolean calm;
    private final int block, ink;   // the solid block under the focus and the name on it
    private final Typeface regular, medium, display;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Tile[] row;
    private final TextView big, about;
    private final LinearLayout words;
    private final FrameLayout frame;
    private final View lines;
    private ImageView front, back;
    private int at = -1;
    private volatile int asked = -1;

    /** the ground alone, until the file is read */
    static FrameLayout ground(Activity a) { FrameLayout f = new FrameLayout(a); GlassSource.page(a, f); return f; }

    WhatsNewPage(Activity a, FrameLayout root, WhatsNewRule.Page page, List<String[]> tiles, Consumer<String> open) {
        this.a = a; this.tiles = tiles; this.open = open;
        look = GlassSource.page(a, root);   // the settings are read by now: the ground and the words are of one look
        android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
        k = Math.min(m.widthPixels / 1920f, m.heightPixels / 1080f);
        letters = Math.max(1f, Math.min(1.3f, a.getApplicationContext().getResources().getConfiguration().fontScale));   // the person's own: the page is in the screen's px
        calm = Ram.low(a);
        // the block alone says where the focus is, no line round it: a look whose own is close to its page has its words' colour as the block (as «أشكال جاهزة»)
        boolean own = GlassStyle.contrast(look.focus | 0xFF000000, look.base) >= 3;
        block = own ? look.focus | 0xFF000000 : look.text;
        ink = own ? look.onFocus : look.base;
        regular = HomeMini.font(a, "Regular");
        medium = HomeMini.font(a, "Medium");
        Typeface d = medium;
        try { d = Typeface.createFromAsset(a.getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); } catch (RuntimeException ignored) { }
        display = d;
        root.setLayoutDirection(Dir.layout());

        TextView title = text(WhatsNewRule.title(S.t("الجديد في %s"), page.version, Digits.latin()), 48, display, look.text), hint = text(S.t("اختيار ياخذك له، ورجوع لشاشتك"), 32, regular, look.sub);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        fit(title, 48, 800, 1, 40);
        fit(hint, 32, 860, 1, 24);
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(hint, new LinearLayout.LayoutParams(-2, -2));
        put(root, top, 1920 - 2 * SIDE, TOP - 54 + 28, SIDE, 40 - 14);   // R-1572: 14 more above and under it: with very large letters the row was lower than its words, and «في» lost its dots

        big = text("", 70, display, look.text);
        about = text("", 36, regular, look.sub);
        about.setLineSpacing(0, 1.25f);
        for (TextView t : new TextView[] {big, about}) t.setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);   // lines of about one length, never one word alone
        words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(big, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = px(20);
        words.addView(about, ap);
        put(root, words, WORDS_W, PIC_H, SIDE, TOP);

        frame = new FrameLayout(a);
        round(frame, 28);
        frame.setBackgroundColor(look.panel);
        frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        front = shot(); back = shot();
        frame.addView(back, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(front, new FrameLayout.LayoutParams(-1, -1));
        lines = lines(page);
        frame.addView(lines, new FrameLayout.LayoutParams(-1, -1));
        put(root, frame, PIC_W, PIC_H, 1920 - SIDE - PIC_W, TOP);

        row = new Tile[tiles.size()];
        for (int i = 0; i < row.length; i++) root.addView(row[i] = new Tile(i));
    }

    /** the first tile has the focus: its picture first, then the small ones */
    void show() {
        if (!row[0].requestFocus()) to(0);   // with a mouse in hand Android gives no focus: the picture and the words come anyway
        final int w = px(ON_SHOT * 16 / 9f), h = px(ON_SHOT);
        for (final Tile t : row) {
            if (t.all()) continue;
            io.execute(() -> {
                final Bitmap b = read(t.key(), w, h);
                a.runOnUiThread(() -> t.shot.setImageBitmap(b));
            });
        }
    }

    /** another page is over this one: the big picture is let go, and read again on the way back */
    void stop() { asked = -1; clear(front); clear(back); }
    void start() { if (at >= 0 && front.getDrawable() == null) picture(); }
    void close() { asked = -1; io.shutdownNow(); }

    /** the focus is on this tile */
    private void to(int i) {
        if (i == at) return;
        final boolean first = at < 0;
        at = i;
        for (int n = 0; n < row.length; n++) row[n].dress(n == i, i, first || calm);
        String[] t = tiles.get(i);
        big.setText(Digits.of(S.tv(t[2])));
        about.setText(S.tv(t[3]));
        fit(big, 70, WORDS_W, 2, 40);
        for (float s = 36 * letters; ; s--) {   // the words stand beside the picture, whole: a step smaller where larger letters need more room than there is
            about.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * k);
            if (s <= 28 || tall(big) + tall(about) + px(20) <= px(PIC_H)) break;
        }
        if (!first && !calm) { words.setAlpha(0f); words.animate().alpha(1f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start(); }
        picture();
    }

    private void picture() {
        final int i = at;
        asked = i;
        final boolean all = row[i].all();
        lines.setVisibility(all ? View.VISIBLE : View.GONE);
        if (all) { clear(front); clear(back); return; }
        if (io.isShutdown()) return;
        io.execute(() -> {
            if (asked != i) return;
            final Bitmap b = read(row[i].key(), px(PIC_W), px(PIC_H));
            a.runOnUiThread(() -> { if (asked == i) cross(b); });
        });
    }

    /** the new picture comes up over the one before it, which is let go then; a weak TV never holds two */
    private void cross(Bitmap b) {
        front.animate().cancel();
        front.setAlpha(1f);
        if (calm || front.getDrawable() == null) { front.setImageBitmap(b); clear(back); return; }
        ImageView was = front;
        front = back; back = was;
        front.setImageBitmap(b);
        front.setAlpha(0f);
        frame.bringChildToFront(front);
        final ImageView old = back;
        front.animate().alpha(1f).setDuration(Motion.MS).setInterpolator(Motion.ease()).withEndAction(() -> { if (old == back) clear(old); }).start();
    }

    private static void clear(ImageView v) { v.animate().cancel(); v.setAlpha(1f); v.setImageDrawable(null); }

    /** a packed picture in the language of the page, at the size it is shown; null when it cannot be read (the ground shows, the words stay) */
    private Bitmap read(String key, int w, int h) {
        String file = "whatsnew/" + key + (S.en() ? "-en.webp" : "-ar.webp");
        BitmapFactory.Options o = new BitmapFactory.Options();
        try {
            o.inJustDecodeBounds = true;
            try (InputStream in = a.getAssets().open(file)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outHeight <= 0) return null;
            int n = 1;
            while (o.outHeight / (n * 2) >= h) n *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = n;
            if (o.outHeight / n > h) { o.inScaled = true; o.inDensity = o.outHeight / n; o.inTargetDensity = h; }
            if (calm) o.inPreferredConfig = Bitmap.Config.RGB_565;   // half the memory
            try (InputStream in = a.getAssets().open(file)) { return BitmapFactory.decodeStream(in, null, o); }
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    // ---------------------------------------------------------------- pieces

    /** a picture with its name under it; the last one has two words for a picture */
    private final class Tile extends LinearLayout {
        final int i;
        final ImageView shot;
        private final TextView mark, name;
        private float rest, on;

        Tile(int i) {
            super(a);
            this.i = i;
            setOrientation(VERTICAL);
            setFocusable(true);
            setClickable(true);
            if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
            round(this, 22);
            String[] t = tiles.get(i);
            setContentDescription(S.tv(t[1]) + ". " + (t[1].equals(t[2]) ? "" : Digits.of(S.tv(t[2])) + ". ") + S.tv(t[3]));
            shot = all() ? null : shot();
            mark = all() ? text(S.t("تحسينات") + "\n" + S.t("وإصلاحات"), 32, regular, look.sub) : null;
            if (mark != null) { mark.setGravity(Gravity.CENTER); fit(mark, 32, W - 16, 2, 22); }
            addView(shot != null ? shot : mark, new LayoutParams(-1, 0));
            name = text(S.tv(t[1]), 34, medium, look.text);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            fit(name, 34, ON_W - 20, 1, 24);
            on = name.getTextSize();
            fit(name, 30, W - 12, 1, 22);
            rest = name.getTextSize();
            addView(name, new LayoutParams(-1, 0, 1f));
            setLayoutParams(new FrameLayout.LayoutParams(px(W), px(H), Gravity.BOTTOM | Gravity.START));
            ((FrameLayout.LayoutParams) getLayoutParams()).bottomMargin = px(FOOT);
            ((FrameLayout.LayoutParams) getLayoutParams()).setMarginStart(px(SIDE + i * (W + GAP)));
            setOnFocusChangeListener((v, has) -> { if (has) to(i); });
            setOnClickListener(v -> open.accept(key()));
            setOnKeyListener((v, code, e) -> {   // one row: the arrows go along it and nowhere else
                boolean side = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
                if (!side) return code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN;
                int next = i + (code == Dir.forwardKey() ? 1 : -1);
                if (e.getAction() == KeyEvent.ACTION_DOWN && next >= 0 && next < row.length) row[next].requestFocus();
                return true;
            });
        }

        String key() { return tiles.get(i)[0]; }
        boolean all() { return WhatsNewTiles.ALL.equals(key()); }

        /** {@code focus}: the tile that has it now; those after it stand that much further on */
        void dress(boolean has, int focus, boolean still) {
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) getLayoutParams();
            p.width = px(has ? ON_W : W);
            p.height = px(has ? ON_H : H);
            View pic = shot != null ? shot : mark;
            ((LayoutParams) pic.getLayoutParams()).height = px(has ? ON_SHOT : SHOT);
            setLayoutParams(p);
            GradientDrawable d = GlassPaint.fill(a, has ? block : look.panel, 0, 0);
            d.setCornerRadius(px(22));
            setBackground(d);
            name.setTextColor(has ? ink : look.text);
            name.setTextSize(TypedValue.COMPLEX_UNIT_PX, has ? on : rest);
            if (mark != null) mark.setTextColor(has ? ink : look.sub); else shot.setAlpha(has ? 1f : 0.72f);
            float x = (i > focus ? px(ON_W - W) : 0) * (Dir.rtl() ? -1 : 1);
            animate().cancel();
            if (still) setTranslationX(x); else if (getTranslationX() != x) animate().translationX(x).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
        }
    }

    /** what got better and what was fixed, in the big place of «كل التغييرات»: as many whole lines as it has room for */
    private View lines(WhatsNewRule.Page page) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        col.setPadding(px(48), px(28), px(48), px(28));
        int room = px(PIC_H - 56);
        for (String[] l : page.lines) {
            if (WhatsNewRule.TITLES[0].equals(l[0])) continue;   // the new things have their own tiles
            TextView t = text("•  " + Digits.of(l[1]), 30, regular, look.text);
            t.measure(View.MeasureSpec.makeMeasureSpec(px(PIC_W - 96), View.MeasureSpec.EXACTLY), 0);
            room -= t.getMeasuredHeight() + px(16);
            if (room < 0) break;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = p.bottomMargin = px(8);
            col.addView(t, p);
        }
        return col;
    }

    private ImageView shot() {
        ImageView v = new ImageView(a);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        return v;
    }

    private void round(View v, final int radius) {
        v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), px(radius)); } });
        v.setClipToOutline(true);
    }

    private TextView text(String s, float size, Typeface face, int color) {
        TextView t = new WordsText(a);
        t.setText(s);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextDirection(Dir.text());
        t.setGravity(Dir.start());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k * letters);
        return t;
    }

    /** the words a step smaller, never under {@code least}, until they stand in {@code lines} lines of {@code w} units */
    private void fit(TextView t, float size, int w, int lines, float least) {
        for (float s = size * letters; ; s = Math.max(least, s - 1)) {
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * k);
            t.measure(View.MeasureSpec.makeMeasureSpec(lines == 1 ? 0 : px(w), lines == 1 ? View.MeasureSpec.UNSPECIFIED : View.MeasureSpec.EXACTLY), 0);
            if (s <= least || (lines == 1 ? t.getMeasuredWidth() <= px(w) : t.getLineCount() <= lines)) return;
        }
    }

    private int tall(TextView t) { t.measure(View.MeasureSpec.makeMeasureSpec(px(WORDS_W), View.MeasureSpec.EXACTLY), 0); return t.getMeasuredHeight(); }

    private int px(float units) { return Math.round(units * k); }

    private void put(FrameLayout root, View v, int w, int h, int start, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.TOP | Gravity.START);
        p.setMarginStart(px(start));
        p.topMargin = px(top);
        root.addView(v, p);
    }
}
