package sa.urtv.home.setup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import sa.urtv.home.Dir;
import sa.urtv.home.S;

/**
 * 4.4: the plain page of the rescue, in the rescue's own process (no WebView, no photo, nothing of the home): «ريموتي ما يشتغل», the page after three short starts
 * (ShortStarts), and the one when the TV's own home did not open. Every button works with a mouse and with a remote. Nothing is switched without a press here.
 */
public final class RescueActivity extends Activity {
    public static final String WHY = "why", DEAD = "dead", STARTS = "starts", NO_STOCK = "no_stock", BUSY = "busy";
    static final int SETTLE_MS = 8_000;

    private TextView state;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void attachBaseContext(Context b) { S.reread(b); super.attachBaseContext(S.wrap(b)); }

    /** the page of «ريموتي ما يشتغل», from any of our screens */
    public static void open(Context c) {
        Intent i = new Intent(c, RescueActivity.class).putExtra(WHY, DEAD).putExtra(BUSY, SetupRunner.get().running());   // said by the process the setup runs in: this page lives in another
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (RuntimeException ignored) { }
    }

    @Override protected void onCreate(Bundle b) { super.onCreate(b); build(); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); build(); }

    private void build() {
        S.reread(this);   // opened again in a process that stayed: today's language
        handler.removeCallbacksAndMessages(null);
        String why = String.valueOf(getIntent().getStringExtra(WHY));
        LinearLayout words = column(), buttons = column();
        Button back = button(S.t("رجّع الشاشة الأصلية"), v -> rescue()), ours = button(S.t("افتح تلفزيونك"), v -> openOurs());
        Button first;
        if (STARTS.equals(why)) {
            words.addView(text(S.t("انطفأ التلفزيون كذا مرة بعد ما اشتغل بشوي"), 30));
            words.addView(text(S.t("إذا الريموت ما يشتغل مع تلفزيونك، رجّع الشاشة الأصلية من هنا. ما يتغير شيء إلا إذا ضغطت."), 17));
            buttons.addView(ours); buttons.addView(back);
            first = ours;
        } else if (NO_STOCK.equals(why)) {
            words.addView(text(S.t("ما انفتحت الشاشة الأصلية للتلفزيون"), 30));
            words.addView(text(S.t("جرّب مرة ثانية، أو اختر الشاشة الرئيسية من إعدادات التلفزيون."), 17));
            first = button(S.t("افتح الشاشة الأصلية"), v -> openStock());
            buttons.addView(first); buttons.addView(ours);
        } else {
            words.addView(text(S.t("ريموتك ما يشتغل؟"), 30));
            words.addView(text(S.t("نرجّع الشاشة الأصلية للتلفزيون، ويبقى تلفزيونك تطبيق تفتحه من أيقونته."), 17));
            Button no = button(S.t("إلغاء"), v -> finish());
            buttons.addView(back); buttons.addView(no);
            first = getIntent().getBooleanExtra(BUSY, false) ? no : back;   // in the middle of a setup: a stray second OK must not end it
        }
        buttons.addView(button(S.t("إعدادات الشاشة الرئيسية"), v -> settings(Settings.ACTION_HOME_SETTINGS)));
        buttons.addView(button(S.t("إعدادات التلفزيون"), v -> settings(Settings.ACTION_SETTINGS)));
        state = text("", 17);
        words.addView(state);
        // the low wide box of the setup's pages (the approved picture 485): the words on one side, the buttons on the other
        LinearLayout wide = new LinearLayout(this);
        wide.setLayoutDirection(Dir.layout());
        wide.setGravity(Gravity.CENTER_VERTICAL);
        wide.setBaselineAligned(false);
        wide.addView(words, new LinearLayout.LayoutParams(0, -2, 1.2f));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1f);
        bp.setMarginStart(dp(32));
        wide.addView(buttons, bp);
        LinearLayout col = new LinearLayout(this);
        col.setGravity(Gravity.CENTER);
        col.setPadding(0, dp(24), 0, dp(24));
        col.addView(wide, new LinearLayout.LayoutParams(sa.urtv.home.Box.width(this), -2));
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(sa.urtv.home.PlainLook.PAGE);
        page.addView(col);
        setContentView(page);
        first.setFocusableInTouchMode(true);   // after a mouse the remote's first OK counts too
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
        handler.postDelayed(() -> { if (!isFinishing()) state.setText(S.t("إذا ما ظهرت الشاشة الأصلية، اضغط إعدادات الشاشة الرئيسية واخترها.")); }, SETTLE_MS);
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

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(Dir.layout());
        return c;
    }

    private TextView text(String s, int sp) { TextView t = sa.urtv.home.PlainLook.text(this, s, sp); t.setGravity(Dir.start()); t.setTextDirection(Dir.text()); return t; }

    private Button button(String s, View.OnClickListener l) {
        Button b = sa.urtv.home.PlainLook.button(this, s);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.getLayoutParams().width = -1;
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17);
        b.setOnClickListener(l);
        return b;
    }

}
