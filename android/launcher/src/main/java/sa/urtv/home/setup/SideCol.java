package sa.urtv.home.setup;

import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 4.4 (the approved pictures 480 to 485): the second column of a setup page, made fresh: a short panel and the buttons. It is as tall as what is in it (Box gives it the words' height,
 * and a panel longer than the words would be cut), and with a larger font it
 * scrolls with the focus: then its edge fades and an arrow stands at its foot, so a button under it is not missed (R-986: an arrow as on the other pages, not a thin bar). The rescue app uses it too (android/rescue/build.gradle).
 */
public final class SideCol {
    private SideCol() { }

    public static LinearLayout fresh(sa.urtv.home.Box page) {
        LinearLayout side = page.side();
        side.removeAllViews();
        ViewGroup.LayoutParams lp = side.getLayoutParams();
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        side.setLayoutParams(lp);
        ScrollView s = new ScrollView(side.getContext());
        s.setFocusable(false);   // never a stop of its own: the buttons in it are
        s.setVerticalScrollBarEnabled(false);
        s.setVerticalFadingEdgeEnabled(true);
        s.setFadingEdgeLength(Math.round(48 * side.getResources().getDisplayMetrics().density));
        LinearLayout in = new LinearLayout(side.getContext());
        in.setOrientation(LinearLayout.VERTICAL);
        in.setLayoutDirection(side.getLayoutDirection());
        s.addView(in, new ViewGroup.LayoutParams(-1, -2));
        final TextView more = new TextView(side.getContext());   // over the fade, so it takes no room and nothing moves when it comes and goes
        more.setTypeface(sa.urtv.home.OurFace.of(side.getContext(), sa.urtv.home.OurFace.REGULAR));
        more.setText("⌄");
        more.setTextSize(TypedValue.COMPLEX_UNIT_SP, sa.urtv.home.Compact.SECONDARY_SP);
        more.setTextColor(page.more.getCurrentTextColor());
        more.setVisibility(View.INVISIBLE);
        FrameLayout all = new FrameLayout(side.getContext());
        all.addView(s, new FrameLayout.LayoutParams(-1, -2));
        all.addView(more, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        final Runnable say = () -> { int v = s.canScrollVertically(1) ? View.VISIBLE : View.INVISIBLE; if (more.getVisibility() != v) more.setVisibility(v); };
        s.getViewTreeObserver().addOnScrollChangedListener(say::run);
        s.getViewTreeObserver().addOnGlobalLayoutListener(say::run);
        side.addView(all, new LinearLayout.LayoutParams(-1, -2));
        return in;
    }

    /** R-1006: the button the page is for stands UNDER what scrolls (in = fresh()'s column), always whole: with a larger font the rest scrolls above it */
    public static void foot(LinearLayout in, View button) {
        View s = (View) in.getParent().getParent();   // the scroll and its arrow stand in one frame (R-986)
        LinearLayout side = (LinearLayout) s.getParent();
        s.setLayoutParams(new LinearLayout.LayoutParams(-1, -2, 1f));   // as tall as what is in it, and it alone gives way when the column is too short
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Math.round(8 * side.getResources().getDisplayMetrics().density);
        side.addView(button, p);
    }
}
