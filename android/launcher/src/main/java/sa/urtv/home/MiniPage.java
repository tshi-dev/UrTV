package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What the pages that show the home in small share («الوضع البسيط», «ترتيب الشاشة», «بطاقاتك»): the approved pictures' px (1920 x 1080), their type and colours, a title with one
 * line under it, and one thread for the drawing. A page is done when Home is pressed: never left behind the home to come back to the front when the settings open later (step 47).
 */
abstract class MiniPage extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    static final int TITLE_EDGE = 122;

    final ExecutorService io = Executors.newSingleThreadExecutor();
    GlassStyle.Look look;
    Typeface regular, medium;
    /** the TV's large font, 1 to 1.3 */
    float big;
    FrameLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        regular = HomeMini.font(this, "Regular");
        medium = HomeMini.font(this, "Medium");
        big = Math.max(1f, Math.min(1.3f, getResources().getConfiguration().fontScale));
        root = new FrameLayout(this);
        look = GlassSource.page(this, root);
        setContentView(root);
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        finish();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    TextView head(String title, String under) { return head(title, under, big, 62); }

    /** the title and the line under it at the start side, at most as large as {@code k}, from {@code top}; answers the line */
    TextView head(String title, String under, float k, int top) {
        TextView t = text(title, 46, medium, look.text), sub = text(under, 26, regular, look.sub);
        if (k < big) for (TextView v : new TextView[] {t, sub}) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * k / big);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setLayoutDirection(Dir.layout());
        head.addView(t);
        head.addView(sub);
        root.addView(head, at(-2, -2, Dir.start(), TITLE_EDGE, top));
        return sub;
    }

    /** large text: the title's two lines are taller, so what is under them starts this much lower (px of 1080) */
    int lower() { return Math.round(130 * (big - 1f)); }

    FrameLayout.LayoutParams at(int w, int h, int side, int edge, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w > 0 ? px(w) : w, h > 0 ? px(h) : h, Gravity.TOP | side);
        p.leftMargin = p.rightMargin = px(edge);
        p.topMargin = px(top);
        return p;
    }

    TextView text(String s, float size, Typeface face, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * big);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    int px(float v) { return CouchPlan.px(v, getResources().getDisplayMetrics().heightPixels); }
}
