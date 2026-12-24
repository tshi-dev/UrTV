package sa.urtv.screensaver;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * A settings row's words (R-836): its name, and what is set now at the far end of the same line. A value that needs more than two lines there goes under the name
 * over the row's whole width, as many lines as it has, and the row grows: nothing of a row is cut or ends in dots, whatever the look, the language and the
 * TV's letter size (tests/settings_rows_whole_test.py).
 */
final class RowText extends ViewGroup {
    /** the most lines a value takes beside the name; with more it goes under it */
    static final int BESIDE = 2;

    private final TextView name, value;   // value: null when the row has none
    private final int gap, most, side;    // px between the two, the widest the value may be beside the name (0: what is left), its own gravity there
    private boolean under;

    RowText(Context c, TextView name, TextView value, int gap, int most) {
        super(c);
        this.name = name;
        this.value = value;
        this.gap = gap;
        this.most = most;
        side = value == null ? 0 : value.getGravity();
        addView(name);
        if (value != null) addView(value);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        name.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), any);
        int h = name.getMeasuredHeight();
        if (value != null) {
            int left = w - gap - name.getMeasuredWidth();
            if (most > 0) left = Math.min(left, most);
            value.measure(any, any);
            under = name.getLineCount() > 1 || left < Math.min(value.getMeasuredWidth(), w / 4);   // a strip too narrow for a word is no room
            if (!under) {
                if (value.getGravity() != side) value.setGravity(side);
                value.measure(MeasureSpec.makeMeasureSpec(left, MeasureSpec.AT_MOST), any);
                under = value.getLineCount() > BESIDE;
            }
            if (under) {
                value.setGravity(Gravity.START);
                value.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), any);
                h += value.getMeasuredHeight();
            } else h = Math.max(h, value.getMeasuredHeight());
        }
        setMeasuredDimension(w, resolveSize(h, heightSpec));
    }

    /** the name at the line's start and the value at its end, or one under the other, both at the start */
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int w = r - l, h = b - t, nw = name.getMeasuredWidth(), nh = name.getMeasuredHeight();
        int top = value != null && under ? 0 : (h - nh) / 2;
        name.layout(rtl ? w - nw : 0, top, rtl ? w : nw, top + nh);
        if (value == null) return;
        int vw = value.getMeasuredWidth(), vh = value.getMeasuredHeight(), vt = under ? nh : (h - vh) / 2;
        boolean right = under == rtl;
        value.layout(right ? w - vw : 0, vt, right ? w : vw, vt + vh);
    }

    @Override public boolean shouldDelayChildPressedState() { return false; }
}
