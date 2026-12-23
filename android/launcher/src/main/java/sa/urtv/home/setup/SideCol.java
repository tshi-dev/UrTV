package sa.urtv.home.setup;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * 4.4 (the approved pictures 480 to 485): the second column of a setup page, made fresh: a short panel and the buttons. It is as tall as what is in it (Box gives it the words' height,
 * and a panel longer than the words would be cut), and with a larger font it scrolls with the focus. The rescue app uses it too (android/rescue/build.gradle).
 */
final class SideCol {
    private SideCol() { }

    static LinearLayout fresh(sa.urtv.home.Box page) {
        LinearLayout side = page.side();
        side.removeAllViews();
        if (side.getTag() == null) {   // with no button among the words the reading area is a stop by itself, also when there is nothing to scroll: an unseen focus. Only while the words are longer than the box
            side.setTag(page);
            page.scroll.getViewTreeObserver().addOnGlobalLayoutListener(() -> { if (!page.scroll.isFocused()) page.scroll.setFocusable(page.scroll.overflows()); });
        }
        ViewGroup.LayoutParams lp = side.getLayoutParams();
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        side.setLayoutParams(lp);
        ScrollView s = new ScrollView(side.getContext());
        s.setFocusable(false);   // never a stop of its own: the buttons in it are
        s.setVerticalScrollBarEnabled(false);
        s.setClipToPadding(false);
        LinearLayout in = new LinearLayout(side.getContext());
        in.setOrientation(LinearLayout.VERTICAL);
        in.setLayoutDirection(side.getLayoutDirection());
        s.addView(in, new ViewGroup.LayoutParams(-1, -2));
        side.addView(s, new LinearLayout.LayoutParams(-1, -2));
        return in;
    }
}
