package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * R-1520: a TextView whose letters are drawn whole. In our face the arm of a first «ك» and the tail of a last «ر», «ج» or «ي» stand outside the width Android measures (up to a sixth of the
 * size), and a TextView cuts its drawing at its padding: «كيف» lost its arm, «اختيار» its tail. Here the same words stand in the same place, without that cut. Words that do not fit their box
 * are left to Android, which cuts or shortens them as before.
 */
public class WordsText extends TextView {
    public WordsText(Context c) { super(c); }
    public WordsText(Context c, AttributeSet a) { super(c, a); }   // a layout file's

    @Override protected void onDraw(Canvas c) {
        if (!fits()) { super.onDraw(c); return; }
        getPaint().setColor(getCurrentTextColor()); getPaint().drawableState = getDrawableState();
        c.save(); c.translate(getCompoundPaddingLeft(), getTotalPaddingTop()); getLayout().draw(c); c.restore();
    }

    /** plain words that stand whole in their box: no more lines and no more width than there is, nothing that moves, no picture beside them */
    private boolean fits() {
        Layout l = getLayout(); if (l == null || length() == 0 || getEllipsize() == TextUtils.TruncateAt.MARQUEE || getMovementMethod() != null) return false;
        for (Drawable d : getCompoundDrawables()) if (d != null) return false;
        if (l.getHeight() > getHeight() - getCompoundPaddingTop() - getCompoundPaddingBottom()) return false;
        int w = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        for (int i = 0; i < l.getLineCount(); i++) if (l.getLineWidth(i) > w + 1) return false;
        return true;
    }

    /** the row it stands in cuts its children at their edges too: not where the row holds words and still pictures only (a list, or a photo that fills its box, needs that cut) */
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!(getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) getParent(); if (!row.getClipChildren()) return;
        for (int i = 0; i < row.getChildCount(); i++) if (!still(row.getChildAt(i))) return;
        row.setClipChildren(false);
    }

    private static boolean still(View v) {
        if (v instanceof TextView || v.getClass() == View.class) return true;
        if (v.getClass() != ImageView.class) return false;
        ImageView.ScaleType t = ((ImageView) v).getScaleType();
        return t == ImageView.ScaleType.FIT_CENTER || t == ImageView.ScaleType.CENTER_INSIDE || t == ImageView.ScaleType.FIT_XY;
    }
}
