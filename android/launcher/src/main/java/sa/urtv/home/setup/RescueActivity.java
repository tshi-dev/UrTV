package sa.urtv.home.setup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import sa.urtv.home.S;

/**
 * 4.4: the plain page of the rescue, in the rescue's own process (no WebView, no photo, nothing of the home): «ريموتي ما يشتغل», the page after three short starts
 * (ShortStarts), and the one when the TV's own home did not open. Every button works with a mouse and with a remote. Nothing is switched without a press here.
 */
public final class RescueActivity extends Activity {
    public static final String WHY = "why", DEAD = "dead", STARTS = "starts", NO_STOCK = "no_stock";
    static final int SETTLE_MS = 8_000;

    private TextView state;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void attachBaseContext(Context b) { super.attachBaseContext(S.wrap(b)); }

    /** the page of «ريموتي ما يشتغل», from any of our screens */
    public static void open(Context c) {
        Intent i = new Intent(c, RescueActivity.class).putExtra(WHY, DEAD);
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (RuntimeException ignored) { }
    }

    @Override protected void onCreate(Bundle b) { super.onCreate(b); build(); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); build(); }

    private void build() {
        handler.removeCallbacksAndMessages(null);
        String why = String.valueOf(getIntent().getStringExtra(WHY));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        int pad = dp(48);
        col.setPadding(pad, pad, pad, pad);
        Button back = button(S.t("رجّع الشاشة الأصلية"), v -> rescue()), ours = button(S.t("افتح تلفزيونك"), v -> openOurs());
        Button first;
        if (STARTS.equals(why)) {
            col.addView(text(S.t("انطفأ التلفزيون كذا مرة بعد ما اشتغل بشوي"), 26));
            col.addView(text(S.t("إذا الريموت ما يشتغل مع تلفزيونك، رجّع الشاشة الأصلية من هنا. ما يتغير شيء إلا إذا ضغطت."), 18));
            col.addView(ours); col.addView(back);
            first = ours;
        } else if (NO_STOCK.equals(why)) {
            col.addView(text(S.t("ما انفتحت الشاشة الأصلية للتلفزيون"), 26));
            col.addView(text(S.t("جرّب مرة ثانية، أو اختر الشاشة الرئيسية من إعدادات التلفزيون."), 18));
            first = button(S.t("افتح الشاشة الأصلية"), v -> openStock());
            col.addView(first); col.addView(ours);
        } else {
            col.addView(text(S.t("ريموتك ما يشتغل؟"), 26));
            col.addView(text(S.t("نرجّع الشاشة الأصلية للتلفزيون، ويبقى تلفزيونك تطبيق تفتحه من أيقونته."), 18));
            col.addView(back); col.addView(button(S.t("إلغاء"), v -> finish()));
            first = back;
        }
        col.addView(button(S.t("إعدادات الشاشة الرئيسية"), v -> settings(Settings.ACTION_HOME_SETTINGS)));
        col.addView(button(S.t("إعدادات التلفزيون"), v -> settings(Settings.ACTION_SETTINGS)));
        state = text("", 16);
        col.addView(state);
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.rgb(0x17, 0x18, 0x1B));
        page.addView(col);
        setContentView(page);
        first.requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        HomeState.startIsFine(this);   // a key came: this start of the TV is not a short one
        return super.dispatchKeyEvent(e);
    }

    private void rescue() {
        state.setText(S.t("نرجّع الشاشة الأصلية…"));
        final Context app = getApplicationContext();
        new Thread(() -> HomeState.failByPerson(app), "rescue-asked").start();
        handler.postDelayed(() -> { if (!isFinishing()) state.setText(S.t("إذا ما ظهرت الشاشة الأصلية، اضغط «إعدادات الشاشة الرئيسية» واخترها.")); }, SETTLE_MS);
    }

    private void openStock() {
        new Thread(() -> { final ComponentName s = HomeDoor.stock(getApplicationContext()); runOnUiThread(() -> { if (!isFinishing()) openStock(s); }); }, "rescue-stock").start();
    }

    private void openStock(ComponentName s) {
        try {
            if (s != null) { startActivity(HomeDoor.intent(s)); return; }
        } catch (RuntimeException ignored) { }
        state.setText(S.t("ما لقينا شاشة أصلية مفعّلة، افتح الإعدادات من زر الإعدادات في الريموت"));
    }

    /** our home as an app (no HOME in the intent, so it is never passed on) */
    private void openOurs() {
        HomeState.startIsFine(this);
        try { startActivity(new Intent().setClassName(this, "sa.urtv.home.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish(); } catch (RuntimeException ignored) { }
    }

    private void settings(String action) {
        try { startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException none) { state.setText(S.t("ما انفتحت إعدادات التلفزيون")); }
        }
    }

    @Override protected void onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy(); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(16));
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }
}
