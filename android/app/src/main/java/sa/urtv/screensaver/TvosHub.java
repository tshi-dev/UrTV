package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;

/**
 * 4.4 «tvOS»'s settings (the owner approved the picture tvos-set.jpg, 22 Dec 2026; docs/design/LAYOUT.md §11): one list of plain rows in groups, a name and what
 * is set now, the focused one white and a step larger; beside it the home as it is now, with one title and two short lines about the row in focus. This holds
 * the picture's numbers (px of 1920 x 1080) and makes its views; SettingsActivity says what the rows are and does what they do. On «الشكل» the same list
 * shows the ready looks, each one's picture beside it before it is chosen.
 */
final class TvosHub {
    static final int WIDTH = 1676, LIST = 860, PREVIEW = 760, TITLE = 44, TITLE_TOP = 64, LIST_TOP = 158, PREVIEW_TOP = 236;
    static final int ROW = 74, GAP = 8, GROUP = 16, PAD = 28, NAME = 30, VALUE = 26, CHEVRON = 26, RADIUS = 20;
    static final int PICTURE_RADIUS = 30, HEAD = 42, HEAD_TOP = 38, LINE = 27, LINE_TOP = 8, ICON = 150;

    /** a row of the first screen: its key, its name, the section it opens, the row it opens there ("": the section's first), a new group begins with it, and the two lines beside it */
    static final class Row {
        final String key, name, section, at, one, two;
        final boolean group, picture;
        Row(String key, String name, String section, String at, boolean group, boolean picture, String one, String two) {
            this.key = key; this.name = name; this.section = section; this.at = at; this.group = group; this.picture = picture; this.one = one; this.two = two;
        }
    }

    static final String CARDS = "cards", CLEAN = "clean", REMOTE = "remote";

    /** the approved groups; after them the three sections the picture has no place for, so nothing of the settings is without a way in; a row that opens a
     *  whole section has the section's own name (R-839; 4.4: «شاشة التوقف» is a door of «شاشتك», its row here only where that page cannot be shown), and one that opens a part of it names the screen it opens (SettingsActivity.tvosHead) */
    static final Row[] ROWS = {
        new Row(CLEAN, "الوضع البسيط", SettingsHub.SIMPLE, "", false, true, "ساعة وتطبيقاتك، وبس.", "وبضغطة ترجع شاشتك مثل ما كانت."),   // the first of all (4.4, one simple mode)
        new Row(SettingsHub.LOOK, "شاشتك", SettingsHub.LOOK, "", true, true, "الرئيسية وشاشة التوقف في مكان واحد.", "تشوف التغيير قبل ما تعتمده."),
        new Row(CARDS, "البطاقات", SettingsHub.LOOK, "البطاقة الأولى", false, true, "اختر وش يظهر على الرئيسية.", "المباراة المباشرة والصلاة القريبة تجي أول."),
        new Row(SettingsHub.PHOTOS, "صوري والخلفيات", SettingsHub.PHOTOS, "", false, true, "صورك أو مناظر السعودية ورا الرئيسية.", "وصور شاشة التوقف من هنا."),
        new Row(SettingsHub.PRAY, "الصلاة والأذان", SettingsHub.PRAY, "", true, true, "الأذان والمؤذن والتنبيهات.", "ومواقيت مدينتك وطريقة حسابها."),
        new Row(SettingsHub.CONTENT, "المباريات والأسواق", SettingsHub.CONTENT, "", false, true, "فرقك ودورياتك وأسهمك.", "وتنبيه بداية المباراة والأهداف."),
        new Row(SettingsHub.APPS, "التطبيقات", SettingsHub.APPS, "", false, true, "المفضلة وترتيبها، والتطبيقات المخفية.", "وقفل التطبيقات اللي تبيها."),
        new Row(SettingsHub.FAMILY, "العائلة والجوال", SettingsHub.FAMILY, "", true, false, "رمز يقفل التطبيقات والإعدادات.", "ووضع الأطفال، والجوالات المسموح لها."),
        new Row(REMOTE, "الريموت والأزرار", SettingsHub.APPS, "مركز التحكم", false, false, "الأزرار السريعة فوق الرئيسية.", "وأزرار الريموت وش تفتح."),
        new Row(SettingsHub.LANG, "اللغة والموقع", SettingsHub.LANG, "", false, false, "العربية أو الإنجليزية، والأرقام.", "ومدينتك للطقس ومواقيت الصلاة."),
        new Row(SettingsHub.SAVER, "شاشة التوقف", SettingsHub.SAVER, "", true, false, "متى تبدأ، وتصميمها.", "ووش يظهر بجانب الساعة."),
        new Row(SettingsHub.UPDATE, "حول والتحديث", SettingsHub.UPDATE, "", false, false, "الإصدار والتحديث والنسخة الاحتياطية.", "وإرسال تقرير."),
        new Row(SettingsHub.SEARCH, "بحث في الإعدادات", SettingsHub.SEARCH, "", false, false, "اكتب كلمة، مثل: صوت، لون، مدينة.", "وتوصل للصف على طول."),
    };

    static Row of(String key) { for (Row r : ROWS) if (r.key.equals(key)) return r; return null; }

    /** «٣ بطاقات» */
    static String cards(int n, String digits) { return n == 0 ? "بدون" : n == 1 ? "بطاقة واحدة" : n == 2 ? "بطاقتين" : String.format(java.util.Locale.ROOT, "%s بطاقات", digits); }

    private final Context c;
    private final int sh;
    private final float big;
    private final boolean still;
    private final Typeface regular, medium;
    GlassStyle.Look look;

    TvosHub(Context c, GlassStyle.Look look, boolean still, Typeface regular, Typeface medium) {
        this.c = c;
        this.look = look;
        this.still = still;
        this.regular = regular;
        this.medium = medium;
        sh = c.getResources().getDisplayMetrics().heightPixels;
        big = Math.max(1f, Math.min(1.15f, c.getResources().getConfiguration().fontScale));
        CouchStyle.apply(look.light);   // one ink, one focus and one chevron for the two new looks' settings
    }

    int px(float v) { return Math.round(v * sh / 1080f); }

    TextView text(CharSequence s, Typeface t, float size, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTypeface(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * big);
        v.setTextColor(color);
        v.setTextDirection(Dir.text());
        return v;
    }

    /** the screen's name, in the middle over its list */
    TextView title(CharSequence s) {
        TextView t = text(s, medium, TITLE, CouchStyle.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setMinHeight(px(LIST_TOP - TITLE_TOP));
        t.setPadding(0, 0, 0, px(24));
        return t;
    }

    /** one row: its name, what is set now, the chevron; {@code tag} is the key the focus is kept by */
    LinearLayout card(CharSequence name, CharSequence value, String tag) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setLayoutDirection(Dir.layout());
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(PAD), 0, px(PAD), 0);
        card.setMinimumHeight(px(ROW));
        card.setFocusable(true);
        card.setClickable(true);
        card.setId(View.generateViewId());
        card.setTag(tag);
        card.setBackground(wide());
        TextView n = text(name, regular, NAME, 0);
        n.setTextColor(ink(false));
        n.setDuplicateParentStateEnabled(true);
        n.setPadding(0, px(8), 0, px(8));
        card.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = text(value, regular, VALUE, 0);
        v.setTextColor(ink(true));
        v.setDuplicateParentStateEnabled(true);
        v.setMaxWidth(px(LIST * 0.5f));   // a longer one wraps and the row grows (R-836)
        v.setPadding(0, px(8), 0, px(8));
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-2, -2);
        vp.setMarginStart(px(20));
        card.addView(v, vp);
        CouchStyle.Mark go = new CouchStyle.Mark(c, CouchStyle.Mark.CHEVRON, Dir.rtl());
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(px(CHEVRON), px(CHEVRON));
        gp.setMarginStart(px(14));
        card.addView(go, gp);
        return card;
    }

    /** a wide card over the list and the preview, in the rows' own colours (ZadhmLine) */
    android.graphics.drawable.Drawable wide() {
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(CouchStyle.LIT, box(CouchStyle.WHITE));   // R-711: as its words (CouchStyle.ink)
        bg.addState(new int[] {}, box(look.light ? CouchStyle.ROW : 0x1AFFFFFF));
        return bg;
    }
    /** a row's words: its name, or what is set now */
    android.content.res.ColorStateList ink(boolean value) {
        return value ? CouchStyle.ink(CouchStyle.VALUE, CouchStyle.VALUE, look.light ? CouchStyle.INK_SUB : 0xBF16141C) : CouchStyle.ink(CouchStyle.TEXT, CouchStyle.TEXT, CouchStyle.INK);
    }

    private GradientDrawable box(int color) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(px(RADIUS)); return g; }

    LinearLayout.LayoutParams place(boolean group) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = group ? px(GROUP) : 0;
        p.bottomMargin = px(GAP);
        return p;
    }

    /** the focus: white (the row's own state) and a step larger, over its neighbours */
    void focus(View v, boolean has) {
        float s = has && !still ? TvosStyle.GROW : 1f;
        v.setTranslationZ(has && !still ? px(8) : 0);
        v.animate().scaleX(s).scaleY(s).setDuration(still ? 0 : Motion.MS).setInterpolator(Motion.ease()).start();
    }

    /** one column: up and down go to the row before and after; at its two ends and to the sides the key ends here. No row ever points at itself: Android 8.0 follows
     *  such an arrow for ever once the row is hidden (FocusLoop) */
    static void column(java.util.List<View> rows) {
        for (int i = 0; i < rows.size(); i++) {
            final boolean first = i == 0, last = i == rows.size() - 1;
            View t = rows.get(i);
            t.setNextFocusUpId(first ? View.NO_ID : rows.get(i - 1).getId());
            t.setNextFocusDownId(last ? View.NO_ID : rows.get(i + 1).getId());
            t.setNextFocusLeftId(View.NO_ID);
            t.setNextFocusRightId(View.NO_ID);
            ends(t);
        }
    }

    /** an arrow that names no next view ends at this one: asked at the key, so a way given later (the line over the settings) is open */
    static void ends(View t) {
        t.setOnKeyListener((v, code, e) -> code == KeyEvent.KEYCODE_DPAD_UP && v.getNextFocusUpId() == View.NO_ID || code == KeyEvent.KEYCODE_DPAD_DOWN && v.getNextFocusDownId() == View.NO_ID
                || code == KeyEvent.KEYCODE_DPAD_LEFT && v.getNextFocusLeftId() == View.NO_ID || code == KeyEvent.KEYCODE_DPAD_RIGHT && v.getNextFocusRightId() == View.NO_ID);
    }

    // ---------------------------------------------------------------- the preview

    private FrameLayout frame;
    private ImageView picture, mark;
    private TextView head, lines;
    private Bitmap home;   // the home as it was last seen (its own picture, GlassProvider); null: none
    private String shown = "";

    /** the preview's views into {@code side} (the pane beside the list); {@code top}: its first px from the screen's top is the pane's own */
    void preview(LinearLayout side, int top) {
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.setPadding(px(PAD), px(top), px(PAD), px(24));   // the picture ends on the home's edge; its shadow has the room at both sides
        side.setClipToPadding(false);
        frame = new FrameLayout(c);
        frame.setBackground(null);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(PICTURE_RADIUS));
        g.setColor(look.light ? 0x66FFFFFF : 0x1AFFFFFF);
        frame.setBackground(g);
        frame.setClipToOutline(true);
        frame.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(PICTURE_RADIUS)); }
        });
        if (!still) frame.setElevation(px(14));
        picture = new ImageView(c);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        mark = new ImageView(c);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(mark, new FrameLayout.LayoutParams(px(ICON), px(ICON), Gravity.CENTER));
        side.addView(frame, new LinearLayout.LayoutParams(px(PREVIEW), px(PREVIEW * 9f / 16f)));
        head = text("", medium, HEAD, CouchStyle.TEXT);
        head.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = px(HEAD_TOP - 12);
        side.addView(head, hp);
        lines = text("", regular, LINE, CouchStyle.VALUE);
        lines.setGravity(Gravity.CENTER);
        lines.setLineSpacing(0, 1.18f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(LINE_TOP - 4);
        side.addView(lines, lp);
    }

    void words(CharSequence title, CharSequence about) { if (head == null) return; head.setText(title); lines.setText(about); }

    interface Asset { void into(ImageView v, String path); }

    /** a row that changes nothing on the home (its lock, the remote, the language): the home stays in the frame, dimmed, with the row's mark over it (R-840:
     *  the mark alone left the frame looking empty); 0: the picture as it is */
    void mark(int res) {
        if (mark == null) return;
        if (res == 0) { mark.setImageDrawable(null); picture.clearColorFilter(); return; }
        mark.setImageResource(res);
        mark.setColorFilter(0xFFFFFFFF);
        picture.setColorFilter(DIM);
    }
    private static final int DIM = 0x8C000000;   // the mark is white in the light look too: it stands on the picture

    /** the home as it is: its own last picture, or, before there is one (or after the look changed), the ready look's */
    void home(Asset assets, String preset) {
        if (home != null) { if (!"home".equals(shown)) { shown = "home"; picture.setTag(null); picture.setImageBitmap(home); } }
        else asset(assets, preset);
    }

    void asset(Asset assets, String preset) {
        if (picture == null || preset.equals(shown)) return;
        shown = preset;
        assets.into(picture, "presets/" + preset + ".jpg");
    }

    void keep(Bitmap b) { home = b; }
    void forget() { shown = ""; if (picture != null) { picture.setTag(null); picture.setImageDrawable(null); } }
    boolean isHome(Bitmap b) { return b == home; }

    static final Uri HOME = Uri.parse("content://sa.urtv.home.glass/home");

    /** off the UI thread: the home's own picture (kept by the home app for its next start), when it was taken after {@code since}; null for none, or from an older home app */
    static Bitmap homePicture(Context c, long since) {
        try (android.database.Cursor q = c.getContentResolver().query(HOME, null, null, null, null)) {
            if (q == null || !q.moveToFirst() || q.getLong(0) <= since) return null;
        } catch (RuntimeException e) { return null; }
        try (InputStream in = c.getContentResolver().openInputStream(HOME)) { return in == null ? null : BitmapFactory.decodeStream(in); }
        catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }
}
