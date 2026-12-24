package sa.urtv.home;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.PaintDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 4.5 «تكبير العيد» on the home (approved picture 3-card): one wide calm card along the bottom, its words large and one button. A view of the home itself, so it is never over an app or a film;
 * made the first time it is due. OK, an arrow or any other key puts it away until the next prayer (ReminderKeys: the volume, Home and power stay the TV's). No sound.
 */
final class TakbeerCard {
    private final Context c;
    private final FrameLayout view;
    private final ReminderKeys keys = new ReminderKeys();
    private String id;   // the prayer it is up for; null: it is not

    TakbeerCard(Context c, FrameLayout root, int index, Typeface display, Typeface medium) {
        this.c = c;
        view = new FrameLayout(c);
        view.setVisibility(View.GONE);
        view.setLayoutDirection(Dir.layout());
        final float fade = px(90);
        PaintDrawable shade = new PaintDrawable();   // what is under the card is quiet: from nothing to nearly the night's own
        shade.setShape(new android.graphics.drawable.shapes.RectShape());
        shade.setShaderFactory(new ShapeDrawable.ShaderFactory() {
            @Override public Shader resize(int w, int h) { return new LinearGradient(0, 0, 0, fade, 0x000E0C16, 0xE60E0C16, Shader.TileMode.CLAMP); }
        });
        view.setBackground(shade);

        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(56), px(38), px(56), px(38));
        GradientDrawable box = new GradientDrawable();
        box.setColor(0xF21E2127);
        box.setCornerRadius(px(40));
        box.setStroke(Math.max(1, px(1)), 0x24FFFFFF);
        card.setBackground(box);
        LinearLayout say = new LinearLayout(c);
        say.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(S.t("تكبير العيد"), 34, medium, 0xFFEBC77F);
        say.addView(name, new LinearLayout.LayoutParams(-2, -2));
        words = text("", 64, display, 0xFFFFFDF6);
        words.setLineSpacing(0, 1.12f);
        words.setTextDirection(View.TEXT_DIRECTION_RTL);   // Arabic in every language: its two lines begin at one edge, their own
        words.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
        words.setTextLocale(new java.util.Locale("ar"));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-2, -2);
        wp.topMargin = px(4);
        say.addView(words, wp);
        card.addView(say, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ok = text(S.t("تم"), 44, medium, 0xFF17150F);
        ok.setGravity(Gravity.CENTER);
        ok.setPadding(0, px(32), 0, px(36));
        GradientDrawable white = new GradientDrawable();
        white.setColor(0xFFFFFDF6);
        white.setCornerRadius(px(26));
        ok.setBackground(white);
        ok.setOnClickListener(v -> done());
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(px(300), -2);
        op.setMarginStart(px(50));
        card.addView(ok, op);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        cp.setMargins(px(96), px(104), px(96), px(56));
        view.addView(card, cp);
        root.addView(view, index, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private final TextView words;

    boolean up() { return id != null; }

    void show(String prayer, String text) {
        boolean was = up();
        id = prayer;   // the same prayer by its minute's correction is the same card
        words.setText(text);
        if (was) return;
        view.setAlpha(0f);
        view.setVisibility(View.VISIBLE);
        view.animate().alpha(1f).setDuration(350).start();
    }

    void hide() {
        if (!up()) return;
        id = null;
        view.animate().cancel();
        view.setVisibility(View.GONE);
    }

    private void done() {
        if (up()) Takbeer.shut(c, id);
        hide();
    }

    /** the keys while it is up: true when it took the key */
    boolean key(KeyEvent e) {
        int d = keys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), up());
        if (d == ReminderKeys.PASS) return false;
        if (d != ReminderKeys.EAT) done();
        return true;
    }

    private TextView text(String s, float size, Typeface face, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale)));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextDirection(Dir.text());
        return t;
    }

    private int px(float v) { return CouchPlan.px(v, c.getResources().getDisplayMetrics().heightPixels); }
}
