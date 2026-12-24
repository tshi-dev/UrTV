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
import android.widget.LinearLayout;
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

    private int GOLD, TEXT;
    private Box box;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        box = Wide.box(this);   // the home's look, light or dark, on this page; ▲ ▼ scroll its words: nothing in it is to be pressed
        GlassStyle.Look look = GlassSource.page(this, box.page);
        GOLD = look.accent; TEXT = look.text;
        box.box.setVisibility(android.view.View.INVISIBLE);   // until the file is read
        setContentView(box.page);
        final Context app = getApplicationContext();
        final boolean english = S.en();
        new Thread(() -> {
            WhatsNewRule.Page p = page(app, english);
            main.post(() -> { if (!isDestroyed()) show(p); });
        }, "whatsnew-page").start();
    }

    private void show(WhatsNewRule.Page p) {
        if (p == null) { finish(); return; }   // no page for this version: nothing to show (never an empty screen)
        box.box.setVisibility(android.view.View.VISIBLE);
        box.title.setText(WhatsNewRule.title(S.tv(WhatsNewRule.NEW_IN), p.version, Digits.latin()));
        // what is new in the first column, what got better or was fixed beside it (24 Dec 2026)
        LinearLayout both = new LinearLayout(this), first = Wide.column(this), second = Wide.column(this);
        both.setBaselineAligned(false);
        both.addView(first, new LinearLayout.LayoutParams(0, -2, 1f));
        box.content.addView(both);
        String group = null;
        LinearLayout col = first;
        for (String[] l : p.lines) {
            if (!l[0].equals(group)) {
                if (group != null && col == first) {
                    col = second;
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f);
                    sp.setMarginStart(dp(32));
                    both.addView(second, sp);
                }
                group = l[0];
                LinearLayout.LayoutParams gp = row(dp(8));
                gp.topMargin = dp(col.getChildCount() == 0 ? 0 : 18);
                col.addView(text(S.tv(group), 20, "Medium", GOLD), gp);
            }
            TextView line = text("•  " + Digits.of(l[1]), 17, "Regular", TEXT);   // a line wraps; it never shrinks or cuts (font scale 1.3)
            col.addView(line, row(dp(10)));
        }
        box.scroll.requestFocus();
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
