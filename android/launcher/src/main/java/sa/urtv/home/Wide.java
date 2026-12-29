package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The wide, calm look of the home's pages (24 Dec 2026, the approved pictures 480 to 485), in one place: the one box (Box) over the home's photo with a big
 * first line, the soft square with an icon, a row that says one thing, a short panel, a button; and {@link #page}: a page with a list, what it is beside the list.
 */
public final class Wide {
    /** the page of a list: root is the screen, box the panel on it, head the column that says what it is, scroll and list the rows beside it */
    public final FrameLayout root;
    public final LinearLayout head, list, box;
    public final ScrollView scroll;

    private Wide(Activity a, int headDp) {
        GlassStyle.Look look = GlassSource.look(a);
        root = new FrameLayout(a);
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        root.setPadding(Math.round(w * 0.05f), Math.round(h * 0.05f), Math.round(w * 0.05f), Math.round(h * 0.05f));
        LinearLayout panel = box = new LinearLayout(a);
        panel.setLayoutDirection(Dir.layout());
        panel.setBaselineAligned(false);
        panel.setPadding(dp(a, 24), dp(a, 20), dp(a, 24), dp(a, 20));
        panel.setBackground(face(a, look));
        root.addView(panel, new FrameLayout.LayoutParams(Box.width(a), -2, Gravity.CENTER));   // as low as what it holds; a long list scrolls inside it
        head = column(a);
        ScrollView words = new ScrollView(a);   // large letters only: it scrolls to what has the focus in it
        words.setVerticalScrollBarEnabled(false);
        words.setFocusable(false);
        soft(words);
        words.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {   // words cut at the bottom: the D-pad reaches them and scrolls
            boolean more = v.canScrollVertically(1) || v.canScrollVertically(-1);
            if (v.isFocusable() != more) v.post(() -> v.setFocusable(more));
        });
        words.setOnFocusChangeListener((v, has) -> v.setBackground(has ? GlassPaint.fill(a, look.panel, Theme.RADIUS_BUTTON_DP, look.focus) : null));   // the D-pad is on the words: seen
        words.addView(head, new FrameLayout.LayoutParams(-1, -2));
        panel.addView(words, new LinearLayout.LayoutParams(dp(a, headDp), -2));
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);   // its buttons are the stops; an empty list held a focus nobody saw
        soft(scroll);
        list = new LinearLayout(a);   // its direction is the scroll's: some lists pin the other one (their D-pad ids)
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        if (Dir.rtl()) p.rightMargin = dp(a, 32); else p.leftMargin = dp(a, 32);   // not «start»: that is read in the list's own direction, which some pages turn (English lost the gap)
        panel.addView(scroll, p);
    }

    /** what goes on past the edge fades out there, never cut in the middle of a line (docs/design/LAYOUT.md §6) */
    private static void soft(ScrollView s) {
        s.setVerticalFadingEdgeEnabled(true);
        s.setFadingEdgeLength(dp(s.getContext(), 28));
    }

    /** a page with a list; {@code headDp}: how wide the words beside it are */
    public static Wide page(Activity a, int headDp) { return new Wide(a, headDp); }

    /** the big first line of the page and the calm line under it */
    public void say(String title, String line) {
        Context c = root.getContext();
        GlassStyle.Look look = GlassSource.look(c);
        head.addView(hero(c, look, title));
        head.addView(text(c, line, Compact.BODY_SP, "Regular", look.sub), under(c, 6));
    }

    /** the one box over the home's photo, its title the big first line; the screen adds {@link Box#side} for the buttons */
    public static Box box(Activity a) {
        GlassStyle.Look look = GlassSource.look(a);
        Box b = Box.make(a, face(a, look), look.text, look.sub, null, Dir.layout());
        big(b);
        GlassSource.behindBox(a, b.page);
        return b;
    }

    /** the box's title as the page's big first line */
    public static void big(Box b) {
        b.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, Compact.HERO_SP);
        Typeface f = font(b.page.getContext(), "ThmanyahDisplay-Bold");
        if (f != null) b.title.setTypeface(f);
    }

    /** the box's own face: the look's dialog glass over the page, opaque */
    public static android.graphics.drawable.Drawable face(Context c, GlassStyle.Look look) {
        return GlassPaint.fill(c, GlassStyle.over(look.dialog, look.base), Theme.RADIUS_BOX_DP, look.line);
    }

    /** a column of the look's own direction */
    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(Dir.layout());
        return l;
    }

    public static TextView hero(Context c, GlassStyle.Look look, String s) {
        TextView t = text(c, s, Compact.HERO_SP, "Medium", look.text);
        t.setTypeface(font(c, "ThmanyahDisplay-Bold"));
        return t;
    }

    /** a soft square of the accent with a simple icon in it */
    public static View icon(Context c, GlassStyle.Look look, int res, int sizeDp) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(GlassPaint.fill(c, (look.accent & 0x00FFFFFF) | 0x24000000, sizeDp * 0.28f, 0));
        ImageView i = new ImageView(c);
        i.setImageDrawable(c.getDrawable(res).mutate());
        i.setColorFilter(look.accent);
        f.addView(i, new FrameLayout.LayoutParams(dp(c, sizeDp * 0.5f), dp(c, sizeDp * 0.5f), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return f;
    }

    /** one thing said beside its icon: a line, and a quiet one under it when there is more to say */
    public static View item(Context c, GlassStyle.Look look, int icon, String title, String line) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(Dir.layout());
        r.addView(icon(c, look, icon, 40));
        LinearLayout words = column(c);
        words.addView(text(c, title, Compact.BODY_SP, "Medium", look.text));
        if (line != null) words.addView(text(c, line, Compact.SECONDARY_SP, "Regular", look.sub));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMarginStart(dp(c, 14));
        r.addView(words, p);
        return r;
    }

    /** a short panel: a line or two set apart from the words around it */
    public static LinearLayout panel(Context c, GlassStyle.Look look) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        l.setBackground(GlassPaint.fill(c, look.panel, Theme.RADIUS_BUTTON_DP, look.line));
        return l;
    }

    /** a button as wide as its column, 44 dp or as tall as its words */
    public static TextView button(Context c, GlassStyle.Look look, String label, View.OnClickListener click) {
        TextView t = text(c, label, Compact.BODY_SP, "Medium", look.text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        t.setMinHeight(dp(c, Compact.BUTTON_DP));
        t.setFocusable(true);
        t.setClickable(true);
        t.setId(View.generateViewId());
        GlassPaint.card(t, look, Theme.RADIUS_BUTTON_DP);   // the panel, the solid focus fill and its ink while focused
        t.setOnClickListener(click);
        return t;
    }

    public static TextView text(Context c, String s, float sp, String weight, int color) {
        TextView t = new WordsText(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        Typeface f = font(c, "Thmanyah-" + weight);
        if (f != null) t.setTypeface(f);
        return t;
    }

    /** a list with nothing in it: its one line in the middle of the empty side, not a small word in its corner */
    public static TextView nothing(Context c, String s) {
        TextView t = text(c, s, 20, "Medium", GlassSource.look(c).sub);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(c, 56), 0, dp(c, 56));
        return t;
    }

    public static LinearLayout.LayoutParams under(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, topDp);
        return p;
    }

    private static final java.util.Map<String, Typeface> FONTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** R-1060: each font once: from Android 10 on createFromAsset unpacks the whole file (240 kB) at every call before it looks in its own cache, so a page of 150 words read it 150 times */
    static Typeface font(Context c, String f) {
        Typeface t = FONTS.get(f);
        if (t == null) try { FONTS.put(f, t = Typeface.createFromAsset(c.getAssets(), "fonts/" + f + ".otf")); } catch (RuntimeException e) { return null; }
        return t;
    }

    private static int dp(Context c, float v) { return GlassPaint.dp(c, v); }
}
