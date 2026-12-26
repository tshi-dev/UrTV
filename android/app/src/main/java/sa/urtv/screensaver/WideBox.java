package sa.urtv.screensaver;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The one box of this app's questions and lists (the owner, 24 Dec 2026, the approved pictures 480, 481 and 485; the home's is Box): as wide as the safe area and as low as its words.
 * A question is an icon, its words, and the buttons beside them; a list or a field has the title in one column and what to do in the other. WordsBuilder lays every AlertDialog out
 * with it: the dialog's own buttons, list and field are moved, never copied, so what they do, Back and the first focus stay. The numbers are DialogFit's (plain Java, tested).
 */
final class WideBox {
    private WideBox() { }

    /** a view of the box's own: its font and colours are the box's (SettingsActivity.dressView leaves them) */
    static final Object OWN = new Object();
    static final int[] BUTTONS = {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_NEGATIVE};

    /** a dialog as it was made, before it shows. panel: it holds a list or a view; list: that is a list, so the buttons stay under the title and the rows keep the height */
    static void lay(AlertDialog d, GlassStyle.Look look, CharSequence title, CharSequence message, int icon, boolean panel, boolean list) {
        d.create();   // its views, now; show() does not make them again
        ViewGroup content = d.findViewById(android.R.id.content);
        View own = content.getChildAt(0);
        Context c = content.getContext();
        LinearLayout buttons = column(c);
        Row box = panel ? new Row(c) : question(c, look, title, message, icon);
        boolean across = panel && !list;   // under a field or a picture the buttons stand side by side (481), else one under the other (485)
        if (across) buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button first = null;
        View bar = null;
        for (int which : BUTTONS) {
            Button b = d.getButton(which);
            if (b == null || b.getVisibility() != View.VISIBLE || b.getText().length() == 0) continue;
            if (bar == null) for (bar = b; bar != null && bar.getParent() != own; ) bar = bar.getParent() instanceof View ? (View) bar.getParent() : null;   // the dialog's own row of buttons
            ((ViewGroup) b.getParent()).removeView(b);
            dress(b, look);
            LinearLayout.LayoutParams p = across ? new LinearLayout.LayoutParams(0, -1, first == null ? 1.5f : 1f) : new LinearLayout.LayoutParams(-1, -2);
            if (first == null) first = b; else if (across) p.setMarginStart(dp(c, 10)); else p.topMargin = dp(c, 10);
            buttons.addView(b, p);
        }
        if (bar != null) bar.setVisibility(View.GONE);
        content.removeView(own);
        if (!panel) {   // the words, then the buttons beside them
            if (first != null) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, 225), -2); p.setMarginStart(dp(c, 32)); box.addView(buttons, p); }
        } else {
            box.setPadding(dp(c, 36), dp(c, 30), dp(c, 36), dp(c, 30));
            LinearLayout what = column(c), todo = column(c);
            what.addView(words(c, look, title, message), new LinearLayout.LayoutParams(-1, 0, 1f));
            FrameLayout rows = new FrameLayout(c);
            rows.setBackground(GlassPaint.fill(c, look.panel, 18, 0));
            rows.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
            rows.addView(own, new FrameLayout.LayoutParams(-1, -2));
            todo.addView(rows, new LinearLayout.LayoutParams(-1, -2, 1f));   // gives way first: the buttons are always whole
            LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2);
            under.topMargin = dp(c, 14);
            if (first != null) (list ? what : todo).addView(buttons, under);
            box.tall = what;
            box.addView(what, new LinearLayout.LayoutParams(0, -1, 1f));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1.25f);
            p.setMarginStart(dp(c, 32));
            box.addView(todo, p);
        }
        content.addView(box, new FrameLayout.LayoutParams(-1, -2));
        if (list && d.getListView() != null) at(d.getListView(), d.getListView().getCheckedItemPosition());
        // the list (on the choice of now) or the field first, a question's first button else. Asked here: the framework gives a list its rows after its own focus step, and Android 8 and 9 have no such step
        if (!(panel && own.requestFocus()) && first != null) first.requestFocus();
        if (title != null) d.getWindow().setTitle(title);   // what a screen reader says as it opens
        d.getWindow().setBackgroundDrawable(GlassPaint.fill(c, GlassStyle.over(look.dialog, look.base), 22, look.line));
        d.getWindow().setLayout(width(c), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /**
     * R-1039 (the owner's TV): a list opens on its chosen row, with the end of the one above it. With the chosen row itself at the top edge that edge's fade lay over it, nothing said that
     * there is more above, and the first UP only moved the list by the fade's height.
     */
    static void at(final android.widget.ListView list, final int position) {
        if (position < 0) return;
        final int top = position == 0 ? 0 : Math.max(list.getVerticalFadingEdgeLength(), dp(list.getContext(), 40));
        list.setSelectionFromTop(position, top);
        // a window that takes its width in the same step (the pickers with a preview): Android keeps the row, but at the place of the one before it, the top edge. Once more after that layout
        list.post(() -> { if (list.getSelectedItemPosition() == position) list.setSelectionFromTop(position, top); });
    }

    static int width(Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return DialogFit.width(dm.widthPixels, dm.density);
    }

    /** a low wide box: the icon and the words, in one row (the caller adds what stands beside them) */
    static Row question(Context c, GlassStyle.Look look, CharSequence title, CharSequence message, int icon) {
        Row box = new Row(c);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(c, 36), dp(c, 40), dp(c, 36), dp(c, 40));
        ImageView i = new ImageView(c);
        i.setImageResource(icon == 0 ? R.drawable.ic_info : icon);
        i.setColorFilter(look.accent);
        i.setBackground(GlassPaint.fill(c, (look.accent & 0x00FFFFFF) | 0x2B000000, 24, 0));
        i.setPadding(dp(c, 18), dp(c, 18), dp(c, 18), dp(c, 18));
        box.addView(i, new LinearLayout.LayoutParams(dp(c, 78), dp(c, 78)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMarginStart(dp(c, 27));
        box.addView(words(c, look, title, message), p);
        return box;
    }

    /** the big first line and the short one under it; longer than the box (a very large font), they scroll */
    private static View words(Context c, GlassStyle.Look look, CharSequence title, CharSequence message) {
        CharSequence[] two = message == null && title != null ? DialogFit.split(title.toString()) : new CharSequence[] {title, message};
        LinearLayout col = column(c);
        if (two[0] != null) {
            TextView t = line(c, two[0], DialogFit.titleSp(two[0].length()), look.text, "ThmanyahDisplay-Bold");
            if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
            col.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        if (two[1] != null) {
            TextView t = line(c, two[1], 17, look.sub, "Thmanyah-Regular");
            t.setLineSpacing(0, 1.15f);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = dp(c, 6);
            col.addView(t, p);
        }
        final ScrollView s = new ScrollView(c);
        reading(s, look);
        s.addView(col, new FrameLayout.LayoutParams(-1, -2));
        return s;
    }

    /** words that may be longer than their place: the D-pad goes on them only when they are, and it is seen there; else the box's first button has the focus (R-1046) */
    static void reading(ScrollView s, GlassStyle.Look look) {
        s.setFocusable(false);
        s.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { boolean more = v.canScrollVertically(1) || v.canScrollVertically(-1); if (v.isFocusable() != more) v.post(() -> v.setFocusable(more)); });
        s.setOnFocusChangeListener((v, has) -> v.setBackground(has ? GlassPaint.fill(v.getContext(), 0, 14, look.focus) : null));   // the D-pad is on the words: seen
    }

    private static TextView line(Context c, CharSequence s, int sp, int color, String face) {
        TextView t = new TextView(c);
        t.setTag(OWN);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(c, face));
        t.setTextDirection(Dir.text());
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return t;
    }

    /** a button of a window laid out by hand (WordsBuilder.whole): the same as the box's own, with room between two */
    static void button(Button b, GlassStyle.Look look) {
        if (b == null || b.getTag() == OWN) return;
        dress(b, look);
        b.setMinWidth(dp(b.getContext(), 110));
        if (!(b.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) b.getLayoutParams();
        p.setMarginEnd(dp(b.getContext(), 10));
        b.setLayoutParams(p);
    }

    private static void dress(Button b, GlassStyle.Look look) {
        Context c = b.getContext();
        b.setTag(OWN);
        b.setAllCaps(false);
        b.setTypeface(font(c, "Thmanyah-Medium"));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {look.onFocus, look.text}));
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 50));
        b.setMinimumHeight(dp(c, 50));
        b.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        b.setStateListAnimator(null);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, GlassPaint.focused(c, look, 15));
        s.addState(new int[] {}, GlassPaint.fill(c, look.panel, 15, look.line));
        b.setBackground(s);
    }

    private static final java.util.Map<String, Typeface> FONTS = new java.util.HashMap<>();   // the UI thread's only

    private static Typeface font(Context c, String name) {
        Typeface f = FONTS.get(name);
        if (f == null) {
            try { f = Typeface.createFromAsset(c.getAssets(), "fonts/" + name + ".otf"); } catch (RuntimeException e) { f = Typeface.DEFAULT; }
            FONTS.put(name, f);
        }
        return f;
    }

    private static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(Dir.layout());
        return l;
    }

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** a row that is never taller than the safe area */
    static final class Row extends LinearLayout {
        /** the column of the title and the buttons, match-parent beside the list: the framework does not count such a column, so a list of one or two rows cut the title and the buttons (as Box) */
        View tall;
        Row(Context c) { super(c); setLayoutDirection(Dir.layout()); setBaselineAligned(false); }
        @Override protected void onMeasure(int w, int h) {
            int most = DialogFit.boxHeight(getResources().getDisplayMetrics().heightPixels);
            if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) most = Math.min(most, MeasureSpec.getSize(h));
            int at = MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST);
            if (tall == null) { super.onMeasure(w, at); return; }
            tall.getLayoutParams().height = LayoutParams.WRAP_CONTENT;
            super.onMeasure(w, at);
            tall.getLayoutParams().height = LayoutParams.MATCH_PARENT;
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
        }
    }
}
