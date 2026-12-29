package sa.urtv.home;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * 4.4 (the owner, on the compact screens: «ONE BOX for everything»): the one box of the setup, update, install, rescue and add-on screens. As wide as the
 * safe area (Compact.BOX_W_DP) and as low as its words (the owner, 24 Dec 2026), in the middle of the screen; the title fixed at its top; what is under it
 * scrolls INSIDE the box, with a small scroll bar and a «⌄» under it while there is more. {@link #side} is the second column beside them: the panel and the buttons.
 *
 * Read before focus: when the words are longer than the box, the box's reading area takes the focus first; DOWN scrolls the words, and only when they
 * have all been seen does DOWN move to the first button under them. When everything fits, the button has the focus at once.
 * No resources: the rescue app uses it too (android/rescue/build.gradle copies this file and Compact.java).
 */
public final class Box {
    public final FrameLayout page;
    public final LinearLayout box;
    public final TextView title;
    public final ReadScroll scroll;
    public final LinearLayout content;
    public final TextView more;
    private final LinearLayout row;
    private LinearLayout side;

    private Box(Context c, Drawable boxBackground, int titleColor, int hintColor, Typeface titleFace, int direction) {
        float d = c.getResources().getDisplayMetrics().density;
        int sw = c.getResources().getDisplayMetrics().widthPixels, sh = c.getResources().getDisplayMetrics().heightPixels;
        page = new FrameLayout(c);
        int padX = Math.round(sw * 0.05f), padY = Math.round(sh * 0.05f);
        page.setPadding(padX, padY, padX, padY);
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(direction);
        box.setPadding(dp(d, 24), dp(d, 20), dp(d, 24), dp(d, 12));
        if (boxBackground != null) box.setBackground(boxBackground);
        page.addView(box, new FrameLayout.LayoutParams(width(c), -2, Gravity.CENTER));   // as low as its words, never taller than the safe area (the page's padding), where the words scroll
        row = new LinearLayout(c) {
            /** As tall as the taller column. A match-parent column is not counted by the framework beside a wrapped one: with more buttons than words the last of them were cut. */
            @Override protected void onMeasure(int w, int h) {
                android.view.ViewGroup.LayoutParams p = side == null || side.getVisibility() == GONE ? null : side.getLayoutParams();
                if (p == null || p.height != LayoutParams.MATCH_PARENT) { super.onMeasure(w, h); return; }
                p.height = LayoutParams.WRAP_CONTENT;
                super.onMeasure(w, h);
                p.height = LayoutParams.MATCH_PARENT;
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
            }
        };
        row.setLayoutDirection(direction);
        row.setBaselineAligned(false);
        box.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));   // gives way first: a line under it (the taught keys' way out) is always whole
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(direction);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1.2f));
        title = new WordsText(c);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, Compact.TITLE_SP);
        title.setTextColor(titleColor);
        if (titleFace != null) title.setTypeface(titleFace);
        title.setGravity(Gravity.START);
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.bottomMargin = dp(d, 12);
        words.addView(title, tp);
        words.setClipChildren(false); row.setClipChildren(false); box.setClipChildren(false);   // R-1520: the title's first letter is whole; the words that scroll keep their own cut (ReadScroll)
        scroll = new ReadScroll(c);
        scroll.setVerticalScrollBarEnabled(false);   // R-986: no thin line in the middle of a page (the owner's rule): the words fade where they go on, and the arrow under them says so
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(d, 28));
        scroll.setFillViewport(false);
        content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(direction);
        content.setPaddingRelative(0, 0, dp(d, 14), 0);   // R-969: the bar stands beside the words, not on their last letters
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        words.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        more = new TextView(c);
        more.setTypeface(OurFace.of(c, OurFace.REGULAR));
        more.setText("⌄");
        more.setTextSize(TypedValue.COMPLEX_UNIT_SP, Compact.SECONDARY_SP);
        more.setTextColor(hintColor);
        more.setGravity(Gravity.CENTER);
        more.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.gravity = Gravity.CENTER_HORIZONTAL;
        more.setMinWidth(dp(d, 56));
        words.addView(more, mp);
        scroll.more = more;
        settle = () -> {
            scroll.hint();
            boolean read = scroll.overflows();   // a stop of the D-pad only while there are words to read: else an unseen focus
            View now = page.findFocus();
            if (now != scroll) scroll.setFocusable(read);
            if (!read && (now == scroll || now == null) && scroll.then != null && scroll.then.isShown() && scroll.then.requestFocus()) scroll.setFocusable(false);   // the focus was given to the words before the page was laid out, or fell off a button drawn again (the update's page, 24 Dec 2026)
            else if (!read && now == scroll) scroll.setFocusable(false);   // nothing to press on this page (it downloads): no focus is better than one nobody sees
        };
        // while the words have the focus the arrow under them is a solid pill, as a focused button is: the person sees where the D-pad stands
        final GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(d, 10));
        pill.setColor(titleColor);
        final boolean lightInk = Color.red(titleColor) * 3 + Color.green(titleColor) * 6 + Color.blue(titleColor) < 1280;
        scroll.setOnFocusChangeListener((v, has) -> {
            more.setBackground(has ? pill : null);
            more.setTextColor(has ? lightInk ? 0xFFFFFFFF : 0xFF14161A : hintColor);
            scroll.hint();
            if (has) scroll.post(settle);   // the words all show: the button has the focus, however it came here (a page opened again kept it on the words)
        });
        ViewTreeObserver.OnScrollChangedListener s = scroll::hint;
        scroll.getViewTreeObserver().addOnScrollChangedListener(s);
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(settle::run);
    }

    public static Box make(Context c, Drawable boxBackground, int titleColor, int hintColor, Typeface titleFace, int direction) {
        return new Box(c, boxBackground, titleColor, hintColor, titleFace, direction);
    }

    /**
     * The second column, beside the words (24 Dec 2026, the approved pictures 480 to 485): what the person does there, a short panel and the buttons, always seen whole. It is made at the first
     * call; {@link #noSide} takes it away for a page of one column.
     */
    public LinearLayout side() {
        if (side == null) {
            Context c = page.getContext();
            side = new LinearLayout(c);
            side.setOrientation(LinearLayout.VERTICAL);
            side.setLayoutDirection(row.getLayoutDirection());
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            p.setMarginStart(dp(c.getResources().getDisplayMetrics().density, 32));
            row.addView(side, p);
            scroll.beside = side;
        }
        side.setVisibility(View.VISIBLE);
        return side;
    }

    /** A short question (picture 485): {@code v}, its icon, before the words, and the three of them in the middle of each other. Once, before the box is shown. */
    public void lead(View v) {
        float d = page.getResources().getDisplayMetrics().density;
        box.setPadding(dp(d, 24), dp(d, 28), dp(d, 24), dp(d, 28));
        more.setVisibility(View.GONE);
        scroll.more = null;
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(v.getLayoutParams());
        p.setMarginEnd(dp(d, 20));
        row.addView(v, 0, p);
        side().getLayoutParams().height = -2;
    }

    public void noSide() { if (side != null) { side.removeAllViews(); side.setVisibility(View.GONE); } }

    /** the box's width: Compact.BOX_W_DP, never wider than the 90 % safe area; over a screen of small words (a TV of a low density) at least 80 % of it */
    public static int width(Context c) {
        int sw = c.getResources().getDisplayMetrics().widthPixels;
        return Math.min(Math.max(Math.round(Compact.BOX_W_DP * c.getResources().getDisplayMetrics().density), Math.round(sw * 0.8f)), sw - 2 * Math.round(sw * 0.05f));
    }

    /** The first focus of a page: the reading area when the words are longer than the box (read before focus), else {@code button} at once. */
    public void focusFirst(final View button) {
        scroll.then = button;
        scroll.post(() -> {
            scroll.hint();
            if (scroll.overflows()) { scroll.setFocusable(true); scroll.scrollTo(0, 0); scroll.focusSelf(); }
            else if (button != null) button.requestFocus();
        });
        scroll.postDelayed(settle, SETTLE_MS);   // and once more when the window has settled
    }

    private static final int SETTLE_MS = 300;
    /** where the focus stands after a layout: on the words only while they are longer than the box, else on the page's button; never on something that does not show it */
    private final Runnable settle;

    private static int dp(float d, int v) { return Math.round(v * d); }

    /** The reading area: while it has the focus, DOWN scrolls the words; at their end DOWN moves to the first button under what is shown. */
    public static final class ReadScroll extends ScrollView {
        TextView more;
        /** the column beside the words: past their end DOWN goes to its first button */
        View beside;
        /** the button the page would have focused with fewer words: the same one after them, so a question's safe answer stays the first */
        View then;

        ReadScroll(Context c) {
            super(c);
            setFocusable(true);
            setFocusableInTouchMode(false);
            setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        }

        /** R-1520: the box no longer cuts at the edge of its columns, so the words that scroll are cut here */
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); setClipBounds(new android.graphics.Rect(0, 0, w, h)); }

        /**
         * 4.4 (build 413, T5): the reading area itself takes the focus. A plain requestFocus() on it gave the focus to its first focusable child
         * (FOCUS_AFTER_DESCENDANTS: the setup's «English» button, so one OK switched the language and the first DOWN skipped the words). The children
         * stay reachable with DOWN at the end of the words, as before.
         */
        void focusSelf() {
            setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
            requestFocus();
            setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        }

        /** the words are longer than the box */
        public boolean overflows() { return getChildCount() > 0 && getChildAt(0).getHeight() > getHeight() - getPaddingTop() - getPaddingBottom(); }

        void hint() { if (more != null) more.setVisibility(canScrollVertically(1) || isFocused() ? View.VISIBLE : View.INVISIBLE); }

        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            if (isFocused() && e.getAction() == KeyEvent.ACTION_DOWN) {
                int k = e.getKeyCode();
                if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (canScrollVertically(1)) { smoothScrollBy(0, Math.max(1, Math.round(getHeight() * 0.7f))); return true; }
                    View b = firstButtonInView();
                    if (b != null) { b.requestFocus(); return true; }
                    if (then != null && then.isShown() && then.requestFocus()) return true;
                    if (beside != null && beside.isShown() && beside.requestFocus()) return true;
                    return true;   // nothing to go to: stay on the words
                }
                if (k == KeyEvent.KEYCODE_DPAD_UP) {
                    if (canScrollVertically(-1)) { smoothScrollBy(0, -Math.max(1, Math.round(getHeight() * 0.7f))); return true; }
                    return super.dispatchKeyEvent(e);
                }
            }
            return super.dispatchKeyEvent(e);
        }

        /** the first focusable view under the top of what is shown now (the button under the words) */
        View firstButtonInView() {
            if (getChildCount() == 0) return null;
            ArrayList<View> all = new ArrayList<>();
            getChildAt(0).addFocusables(all, View.FOCUS_DOWN);
            int top = getScrollY();
            View best = null;
            int bestY = Integer.MAX_VALUE;
            int[] here = new int[2], at = new int[2];
            getLocationInWindow(here);
            for (View v : all) {
                if (v == this || !v.isShown()) continue;
                v.getLocationInWindow(at);
                int y = at[1] - here[1] + top;
                if (y >= top && y < bestY) { bestY = y; best = v; }
            }
            return best;
        }
    }
}
