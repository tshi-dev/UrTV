package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 4.4 «الجديد في ٤.٤» (WhatsNewRule): what changed for the person in this version, grouped «جديد», «تحسّن», «انصلح», from the APK's own file. Opened
 * from the screensaver's settings («حول والتحديث» ← «الجديد في التحديث», behind OPEN_PHONE, our signature) and from the home's one-time offer after an
 * update. Read only: nothing to lock. ▲ ▼ scroll it, Back closes it. The file is read on a thread of its own.
 */
public class WhatsNewActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    private int GOLD, TEXT, DIM;
    private LinearLayout col;
    private ScrollView scroll;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        FrameLayout root = new FrameLayout(this);
        GlassStyle.Look look = GlassSource.page(this, root);   // the home's look, light or dark, on this page
        GOLD = look.accent; TEXT = look.text; DIM = look.sub;
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(true);   // ▲ ▼ scroll the page: nothing in it is to be pressed
        scroll.setFocusableInTouchMode(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int safe = Math.round(getResources().getDisplayMetrics().heightPixels * 0.05f);
        col.setPadding(0, Math.max(dp(28), safe), 0, Math.max(dp(28), safe));
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, new FrameLayout.LayoutParams(dp(760), -1, Gravity.CENTER_HORIZONTAL));
        root.setLayoutDirection(Dir.layout());
        setContentView(root);
        final Context app = getApplicationContext();
        final boolean english = S.en();
        new Thread(() -> {
            WhatsNewRule.Page p = page(app, english);
            main.post(() -> { if (!isDestroyed()) show(p); });
        }, "whatsnew-page").start();
    }

    private void show(WhatsNewRule.Page p) {
        col.removeAllViews();
        if (p == null) { finish(); return; }   // no page for this version: nothing to show (never an empty screen)
        col.addView(text(WhatsNewRule.title(p.version, Digits.latin()), 28, "Medium", TEXT), row(dp(18)));
        String group = null;
        for (String[] l : p.lines) {
            if (!l[0].equals(group)) {
                group = l[0];
                LinearLayout.LayoutParams gp = row(dp(8));
                gp.topMargin = dp(group.equals(p.lines.get(0)[0]) ? 0 : 18);
                col.addView(text(S.tv(group), 20, "Medium", GOLD), gp);
            }
            TextView line = text("•  " + Digits.of(l[1]), 17, "Regular", TEXT);   // a line wraps; it never shrinks or cuts (font scale 1.3)
            col.addView(line, row(dp(10)));
        }
        scroll.requestFocus();
    }

    /** the page of this version (its own file, else its x.y one), in the TV's language; null for none */
    static WhatsNewRule.Page page(Context c, boolean english) {
        for (String f : WhatsNewRule.files(BuildConfig.MARKETING)) {
            String text = asset(c, f);
            if (text != null) return WhatsNewRule.parse(text, english);
        }
        return null;
    }

    private static String asset(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 64 * 1024) return null; }
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        t.setLineSpacing(0, 1.15f);
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams row(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
