package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «ابدأ بـ» (the owner, docs/mockups/start-presets/ 01, 02, 08, 09): how the TV starts. Four tiles, the owner's three («الوضع البسيط», «كامل», «كنبة»)
 * and «المزيد» (the other three); under them what the focused one turns on and off. OK applies it (Prefs.applyStart); «كامل» first asks which parts
 * to take out (02); Back is «خلّه مثل ما هو» (nothing changes). A TV that got 4.4 as an update sees it once as a welcome, the focus on «خلّه مثل
 * ما هو» (EXTRA_WELCOME); a new TV on «كامل». After that it lives in «الإعدادات ← شاشتك ← الشكل ← ابدأ من جديد». The pictures are small JPGs in the
 * app (assets/starts), decoded once, off nothing heavy: a screen opened by a person, not the home.
 */
public class StartActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(ScreenFit.box(b))); }   // as large on a TV that says a low density (R-761)

    static final String EXTRA_WELCOME = "welcome";
    private Prefs prefs;
    private FrameLayout root;
    private LinearLayout page;
    private TextView on, offLine;
    private GlassStyle.Look look = GlassStyle.DARK;
    private boolean welcome, more, full;
    private final List<TextView> words = new ArrayList<>();   // the page's words and their sizes (sp), and its pictures: fitPage
    private final List<Integer> sizes = new ArrayList<>();
    private final List<ImageView> shots = new ArrayList<>();
    private final java.util.Map<String, Typeface> fonts = new java.util.HashMap<>();

    /** R-722: our home opens this page by itself, in front of it: stuck, it would hold the TV until a key; the app ends and the home is there */
    private final MainWatch watch = new MainWatch(() -> { });
    @Override protected void onStart() { super.onStart(); watch.start(); }
    @Override protected void onStop() { watch.stop(); super.onStop(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        watch.start();
        getWindow().setWindowAnimations(0);
        prefs = new Prefs(this);
        welcome = getIntent().getBooleanExtra(EXTRA_WELCOME, false);
        root = new FrameLayout(this);
        root.setLayoutDirection(Dir.layout());
        look = GlassSource.page(this, root);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(Dir.layout());
        int safeY = Math.round(getResources().getDisplayMetrics().heightPixels * 0.06f), safeX = Math.round(getResources().getDisplayMetrics().widthPixels * SIDE);
        page.setPadding(safeX, safeY, safeX, safeY);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        draw();
    }

    /** the four tiles of the first page, or of «المزيد»; or «كامل»'s list of parts */
    private void draw() {
        page.removeAllViews();
        words.clear();
        sizes.clear();
        shots.clear();
        if (full) { drawFull(); return; }
        TextView title = text(more ? "المزيد" : "ابدأ من جديد".equals(getIntent().getStringExtra(SettingsActivity.ROW)) ? "ابدأ من جديد" : "ابدأ بـ", 34, look.text, "Bold");
        page.addView(title);
        TextView sub = text("اختر كيف يبدأ تلفزيونك. تقدر تغيّره بعدين.", 17, look.sub, "Regular");
        page.addView(sub, lp(-2, -2, 4, 0));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        grid.setLayoutDirection(Dir.layout());
        String[] keys = more ? new String[] {"prayer", "sport", "kids"} : new String[] {"clean", "full", "couch", "more"};
        View first = null, focus = null;
        for (String k : keys) {
            View t = tile(k);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            p.setMarginEnd(dp(GAP));
            grid.addView(t, p);
            if (first == null) first = t;
            if (!more && !welcome && "full".equals(k)) focus = t;   // F147: a fresh TV: the focus is on «كامل» (it asks which parts to take out first), never on «نظيف» (now «الوضع البسيط»), where one reflex OK turned the adhan and the rest off
        }
        grid.setClipChildren(false);   // the focused tile grows past the page's edge: whole, not cut there
        page.setClipChildren(false);
        page.setClipToPadding(false);
        page.addView(grid, lp(-1, -2, 28, 0));
        // under the grid: what the focused one turns on, and what it leaves off (to add any time)
        LinearLayout what = new LinearLayout(this);
        what.setOrientation(LinearLayout.HORIZONTAL);
        what.setLayoutDirection(Dir.layout());
        on = text("", 15, look.text, "Regular");
        offLine = text("", 15, look.text, "Regular");
        what.addView(on, new LinearLayout.LayoutParams(0, -2, 1f));
        offLine.setPaddingRelative(dp(24), 0, 0, 0);
        what.addView(offLine, new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(what, lp(-1, -2, 24, 0));
        page.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
        if (welcome && !more) {   // a TV that was set up before 4.4: «خلّه مثل ما هو» is the one with the focus
            TextView same = button("خلّه مثل ما هو");
            same.setOnClickListener(v -> choose("same"));
            page.addView(same, lp(dp(360), -2, 0, 12));
            focus = same;
        }
        TextView hint = text(more ? "رجوع يرجّعك للبدايات الثلاث" : "رجوع يخلّي تلفزيونك مثل ما هو. وتلقى هذي الشاشة في الإعدادات ← شاشتك ← الشكل ← ابدأ من جديد", 14, look.sub, "Regular");
        page.addView(hint);
        fitPage(keys);
        View f = focus != null ? focus : first;
        if (f != null) { f.requestFocus(); if (f.getTag() instanceof String) say((String) f.getTag()); }
    }

    /** the whole page on the screen, whichever tile has the focus (its lines are under the grid): StartFit; a page that fits is not touched */
    private void fitPage(String[] keys) {
        final android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        final int whole = picture(keys.length);
        StartFit.fit(dm.heightPixels, getResources().getConfiguration().fontScale, whole, (pic, w) -> {
            for (int i = 0; i < words.size(); i++) words.get(i).setTextSize(TypedValue.COMPLEX_UNIT_SP, sizes.get(i) * w);
            for (ImageView s : shots) { s.getLayoutParams().height = dp(pic); s.setScaleType(pic == whole ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER); s.requestLayout(); }   // as wide as its tile, else smaller and still whole
            int tall = 0;
            for (String k : keys) {
                say(k);
                page.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                tall = Math.max(tall, page.getMeasuredHeight());
            }
            return tall;
        });
        on.setText("");   // measuring left the last tile's lines there; the one with the focus says its own (the button of a TV set up before has none)
        offLine.setText("");
    }

    /** the pictures' height in dp: 16:9 as wide as their tile, nothing cut away */
    private int picture(int tiles) { android.util.DisplayMetrics dm = getResources().getDisplayMetrics(); return StartFit.whole(dm.widthPixels / dm.density, dm.widthPixels * SIDE / dm.density, tiles, GAP); }

    private static final float SIDE = 0.045f;
    private static final int GAP = 16;

    /** a start's tile: its picture, its name, its line; the focus is the look's whole solid block as on every page (R-980), a little larger, no ring */
    private View tile(final String key) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setLayoutDirection(Dir.layout());
        t.setFocusable(true);
        t.setClickable(true);
        t.setTag(key);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(look.panel);   // the theme family (docs/design/THEME.md; design review B3): the look's panel, seen in light and dark (8 % white was not)
        bg.setCornerRadius(dp(14));
        t.setBackground(bg);
        t.setClipToOutline(true);
        ImageView pic = new ImageView(this);
        Bitmap bm = pics.get(key);
        if (bm != null) pic.setImageBitmap(bm); else load(key, pic);
        t.addView(pic, new LinearLayout.LayoutParams(-1, dp(StartFit.PIC_LEAST)));   // its height: fitPage
        shots.add(pic);
        String[] st = "more".equals(key) ? null : Parts.start(key);
        final TextView name = text(st == null ? "المزيد" : st[1], 22, look.text, "Bold");
        name.setPadding(dp(14), dp(10), dp(14), 0);
        t.addView(name);
        final TextView line = text(st == null ? "مصلّي، رياضة، للصغار" : st[2], 14, look.sub, "Regular");
        line.setPadding(dp(14), dp(2), dp(14), dp(12));
        t.addView(line);
        t.setOnFocusChangeListener((v, has) -> {
            v.animate().cancel();
            v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).translationZ(has ? dp(12) : 0).setDuration(150).start();
            ((GradientDrawable) v.getBackground()).setColor(has ? look.focus : look.panel);
            name.setTextColor(has ? look.onFocus : look.text);
            line.setTextColor(has ? look.onFocusSub : look.sub);
            if (has) say(key);
        });
        t.setOnClickListener(v -> choose(key));
        return t;
    }

    /** under the grid: «يشتغل» and «ما يشتغل، وتضيفه متى ما تبي» for the focused start */
    private void say(String key) {
        if (on == null) return;
        if ("more".equals(key)) { on.setText(conv("ثلاث بدايات ثانية")); offLine.setText(""); return; }
        String[] st = Parts.start(key);
        if (SIMPLE.equals(key)) {   // no part is turned off: the mode only hides, and its page says the rest
            on.setText(conv("يبقى: الساعة والتاريخ وتطبيقاتك، ومعها الصلاة والطقس لو تبي"));
            offLine.setText(conv("ينطفي في أي وقت، وترجع شاشتك مثل ما كانت"));
            return;
        }
        if (st == null || st[4] == null) { on.setText(""); offLine.setText(""); return; }
        List<String> yes = new ArrayList<>(), no = new ArrayList<>();
        for (String[] p : Parts.ALL) (Parts.off(st[4], p[0]) ? no : yes).add(p[1]);
        on.setText(conv(String.format(java.util.Locale.ROOT, "يشتغل: %s", Prefs.join(yes, "، "))));
        offLine.setText(no.isEmpty() ? "" : conv(String.format(java.util.Locale.ROOT, "ما يشتغل، وتضيفه متى ما تبي: %s", Prefs.join(no, "، "))));   // «المواقيت والأذان» in it says the adhan
    }

    private static final String SIMPLE = "clean";   // the start that is «الوضع البسيط»

    /** another start chosen while the simple mode is on: it is kept, and seen once the mode is off, so its page comes with the words for it (the family PIN is asked there) */
    private boolean simpleOn(String key) {
        if ("same".equals(key) || CleanMask.state(this) == CleanMask.OFF) return false;
        Say.make(this, conv("انحفظ. يظهر على شاشتك لما تطفّي الوضع البسيط"), android.widget.Toast.LENGTH_LONG).show();
        return true;
    }

    /** the switch, what stays and the picture of the home: the launcher's page (CleanActivity) */
    private void simplePage() {
        try { startActivity(new Intent().setClassName("sa.urtv.home", "sa.urtv.home.CleanActivity")); }
        catch (RuntimeException e) { Say.make(this, conv("حدّث تطبيق تلفزيونك أو ثبّته أولاً"), android.widget.Toast.LENGTH_LONG).show(); }
    }

    private void choose(String key) {
        if ("more".equals(key)) { more = true; draw(); return; }
        if ("full".equals(key)) { full = true; draw(); return; }
        if ("kids".equals(key)) { kidsStart(); return; }
        prefs.applyStart(key);
        if (SIMPLE.equals(key) || simpleOn(key)) simplePage();
        finish();
    }

    /**
     * «للصغار»: kids mode needs a PIN, so the start waits for it (design review S16): with one set it is applied and the family settings open on
     * «الرقابة الأبوية» for the locks; with none nothing changes, the launcher's PIN page opens, and this screen stays for the person to choose
     * «للصغار» again once the PIN is there. The launcher is asked on a thread (a provider query blocks).
     */
    private void kidsStart() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final Boolean set = NowPlayingBridge.pinAsk(app);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (Boolean.TRUE.equals(set)) {
                    prefs.applyStart("kids");
                    // review F153: the family screen asks the PIN and turns kids mode on (the tile says «والباقي مقفول»)
                    try { startActivity(new Intent().setClassName("sa.urtv.home", "sa.urtv.home.ParentalActivity").putExtra("start_kids", true)); }
                    catch (RuntimeException e) { startActivity(new Intent(this, SettingsActivity.class).putExtra("screen", SettingsHub.FAMILY).putExtra("hubAt", SettingsHub.FAMILY).putExtra("want", "الرقابة الأبوية")); }
                    finish();
                    return;
                }
                Say.make(this, conv("للصغار يحتاج رمزًا: حط الرمز، ثم اختر شكل للصغار مرة ثانية"), android.widget.Toast.LENGTH_LONG).show();
                try { startActivity(new Intent().setClassName("sa.urtv.home", "sa.urtv.home.ParentalActivity")); }
                catch (RuntimeException e) { Say.make(this, conv("ثبّت تطبيق تلفزيونك أولاً"), android.widget.Toast.LENGTH_LONG).show(); }
            });
        }, "kids-pin").start();
    }

    /** «كامل»: every part ticked; OK on one takes it out or puts it back; «كمّل» applies «كامل» with the parts taken out (docs mockup 02) */
    private void drawFull() {
        page.addView(text("كامل: وش تبي فيه؟", 34, look.text, "Bold"));
        page.addView(text("شيل الصح عن اللي ما تبيه. يختفي من كل مكان، وإعداداته تبقى لو رجّعته.", 17, look.sub, "Regular"), lp(-2, -2, 4, 0));
        final List<String> off = new ArrayList<>();
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        cols.setLayoutDirection(Dir.layout());
        LinearLayout a = column(), c = column();
        cols.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        cols.addView(c, new LinearLayout.LayoutParams(0, -2, 1f));
        View first = null;
        for (int i = 0; i < Parts.ALL.length; i++) {
            final String[] p = Parts.ALL[i];
            final TextView row = button("");
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setText(conv(p[1]));
            row.setOnClickListener(v -> {
                if (off.contains(p[0])) off.remove(p[0]); else off.add(p[0]);
                boolean gone = off.contains(p[0]);
                row.setText(conv(!gone ? p[1] : String.format(Parts.PRAYER.equals(p[0]) ? "%s (متوقف، والأذان ما يشتغل)" : "%s (متوقف)", p[1])));
                row.setAlpha(gone ? .6f : 1f);
            });
            (i % 2 == 0 ? a : c).addView(row, lp(-1, -2, 0, 10));
            if (first == null) first = row;
        }
        // R-516 (the design review S19): the list scrolls in the room between the title and «كمّل», which stays pinned under it; at 720p with large
        // text ten rows are taller than the screen, and «كمّل» was pushed off it (the D-pad cannot reach what is not drawn)
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(cols, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = dp(24);
        sp.bottomMargin = dp(12);
        page.addView(scroll, sp);
        TextView go = button("كمّل");
        go.setOnClickListener(v -> {
            prefs.applyStart("full");
            prefs.setPartsOff(Prefs.join(off, ","));
            prefs.lookChanged();
            if (simpleOn("full")) simplePage();
            finish();
        });
        page.addView(go, lp(dp(300), -2, 0, 0));
        if (first != null) first.requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP) {
            if (more || full) { more = false; full = false; draw(); return true; }
            choose("same");   // Back: «خلّه مثل ما هو», and it never shows by itself again
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ---- the parts

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPaddingRelative(0, 0, dp(16), 0); return l; }

    /** a button and a row of the list: the look's fill when focused, with dark ink (rows: the fill, docs/ui/SIMPLE.md) */
    private TextView button(String s) {
        final TextView b = text(s, 18, look.text, "Medium");
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(12), dp(18), dp(12));
        b.setFocusable(true);
        b.setClickable(true);
        final GradientDrawable bg = new GradientDrawable();
        bg.setColor(look.panel);   // the theme family (design review B3): the look's panel at rest, not 8 % white (gone on a light look)
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        b.setOnFocusChangeListener((v, has) -> { bg.setColor(has ? look.focus : look.panel); b.setTextColor(has ? look.onFocus : look.text); });
        return b;
    }

    private TextView text(String s, int sp, int color, String weight) {
        TextView t = new WordsText(this);
        t.setText(conv(s));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        words.add(t);
        sizes.add(sp);
        t.setTextColor(color);
        t.setTypeface(font(weight));
        t.setTextDirection(Dir.text());
        return t;
    }

    /** the pictures are decoded on a worker, never on the UI thread (tests/regressions/ui_thread_ipc_test.py), and kept for the redraws */
    private static final java.util.concurrent.ExecutorService decoder = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.Map<String, Bitmap> pics = new java.util.HashMap<>();   // the UI thread's only

    private void load(final String key, final ImageView pic) {
        final android.content.res.AssetManager am = getAssets();
        decoder.execute(() -> {
            final Bitmap b = picture(am, key);
            if (b != null) pic.post(() -> { pics.put(key, b); if (!isFinishing()) pic.setImageBitmap(b); });
        });
    }

    private static Bitmap picture(android.content.res.AssetManager am, String key) {
        try (java.io.InputStream in = am.open("starts/" + key + ".jpg")) { return BitmapFactory.decodeStream(in); }
        catch (java.io.IOException | RuntimeException e) { return null; }
    }

    private String conv(String s) { return DigitsText.convert(Words.of(s), "latin".equals(prefs.digits())); }

    private Typeface font(String name) {
        Typeface tf = fonts.get(name);
        if (tf == null) {
            String file = "Bold".equals(name) ? "ThmanyahDisplay-Bold" : "Thmanyah-" + name;   // Regular, Medium; the titles in the display face
            try { tf = Typeface.createFromAsset(getAssets(), "fonts/" + file + ".otf"); }
            catch (RuntimeException e) { tf = Typeface.DEFAULT; }
            fonts.put(name, tf);
        }
        return tf;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
