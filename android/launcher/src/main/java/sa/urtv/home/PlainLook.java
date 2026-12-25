package sa.urtv.home;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 4.4 (the owner: every page in our own design): the words and buttons of the plain native pages: the remote's trial, «ريموتي ما يشتغل» and the page after the home died twice.
 * The setup's own look (a quiet card, white under the focus, Thmanyah) out of plain views only: no WebView, no picture, no setting is read, and a missing font is the TV's own.
 */
public final class PlainLook {
    private PlainLook() { }

    public static final int PAGE = Color.rgb(0x17, 0x18, 0x1B);
    private static final int CARD = Color.rgb(0x38, 0x3C, 0x45);

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static TextView text(Context c, String s, int sp) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(face(c, sp >= 24 ? "Medium" : "Regular"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(c, 12));
        return t;
    }

    public static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setAllCaps(false);
        b.setTypeface(face(c, "Medium"));
        b.setMinWidth(dp(c, 420));
        b.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 10));
        b.setStateListAnimator(null);
        StateListDrawable look = new StateListDrawable();
        look.addState(new int[] {android.R.attr.state_focused}, box(c, Color.WHITE));
        look.addState(new int[0], box(c, CARD));
        b.setBackground(look);
        b.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {PAGE, Color.WHITE}));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));
        b.setLayoutParams(p);
        return b;
    }

    /** the box of a plain page over its photo: dark enough for white words on any part of it */
    public static GradientDrawable panel(Context c) { GradientDrawable g = box(c, Color.argb(0xE0, 0x1B, 0x1D, 0x22)); g.setCornerRadius(dp(c, 24)); return g; }

    /** the photo behind a plain page (PhotoGround: its colours first, never waited for, never the page's end); {@code mark}: the page's own. A photo that ended the home or the safe page is not asked again here */
    public static android.graphics.drawable.Drawable photo(Context c, String mark) {
        final Context app = c.getApplicationContext();
        return PhotoGround.dusk(app, mark, () -> !PhotoGround.left(app, "home") && !PhotoGround.left(app, "safe"));
    }

    private static GradientDrawable box(Context c, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, 14));
        return g;
    }

    static Typeface face(Context c, String weight) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-" + weight + ".otf"); } catch (RuntimeException e) { return Typeface.DEFAULT; }
    }
}
