package sa.urtv.home.setup;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** R-1006: SideCol's own code on a plain JVM (tests/setup_end_test.py), over the few view classes of tests/SideColStubs.txt: the plan's column is made, its buttons put at the foot. */
public final class SideColRun {
    public static void main(String[] a) {
        sa.urtv.home.Box page = new sa.urtv.home.Box();
        LinearLayout in = SideCol.fresh(page);
        in.addView(new View(null), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout side = page.side();
        View before = side.getChildAt(0), button = new View(null);
        String said;
        try { SideCol.foot(in, button); said = "ran"; } catch (ClassCastException e) { said = "ClassCastException"; }
        System.out.println("foot " + said + " children=" + side.getChildCount() + " last=" + (side.getChildAt(side.getChildCount() - 1) == button) + " first=" + (side.getChildAt(0) == before));
        View up = in; boolean scrolls = false;
        while (up != null && up.getParent() != side) { scrolls |= up instanceof ScrollView; up = (View) up.getParent(); }
        float weight = up != null && up.getLayoutParams() instanceof LinearLayout.LayoutParams ? ((LinearLayout.LayoutParams) up.getLayoutParams()).weight : -1;
        float foot = button.getLayoutParams() instanceof LinearLayout.LayoutParams ? ((LinearLayout.LayoutParams) button.getLayoutParams()).weight : -1;
        View b = button; boolean buttonScrolls = false;
        while (b != null) { buttonScrolls |= b instanceof ScrollView; b = (View) b.getParent(); }
        System.out.println("gives scrolls=" + scrolls + " weight=" + weight + " button=" + foot + " buttonScrolls=" + buttonScrolls);
    }
}
