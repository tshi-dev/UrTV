package sa.urtv.home.setup;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import sa.urtv.home.Digits;
import sa.urtv.home.S;

/**
 * 4.4: the page of the home trial (HomeTrial runs it on the setup's thread). It says before anything happens what will happen, starts only with OK from the remote, and then
 * asks for the moving squares, Home, and the squares again. The squares take keys only; the buttons take a mouse and a remote.
 */
public final class TrialActivity extends Activity implements sa.urtv.home.phone.PrivateScreen {   // a phone's keys never reach it: they prove nothing about the remote
    /** our real home stays in front this long after the person's Home, before this page comes back over it */
    static final int HOME_SHOWN_MS = 6_000;
    private static final long OK_CLICK_MS = 1_500;
    private static final int MORE = 1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private HomeTrial.Stage shown;
    private HomeTrial.Squares squares;
    private Grid grid;
    private TextView clock, hint;
    private Button more;
    private long okAt;

    @Override protected void attachBaseContext(Context b) { super.attachBaseContext(S.wrap(b)); }

    /** the person picked our home by hand on a TV whose remote was never tried with it (HomeDoor): the trial's page, and its thread */
    static void byHand(final Activity from) {
        if (HomeTrial.LIVE.takeHand()) {
            final Context app = from.getApplicationContext();
            new Thread(new Runnable() { @Override public void run() { if (HomeTrial.LIVE.runByHand(new SetupHost(app))) SetupHook.oursChosen(app); } }, "hand-trial").start();
        }
        from.startActivity(new Intent(from, TrialActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** the trial of the TV's own remote goes on */
    public static boolean live() { return HomeTrial.LIVE.live(); }

    static void open(Activity a) {
        try { a.startActivity(new Intent(a, TrialActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); } catch (RuntimeException ignored) { }
    }

    /** MainActivity: our home's window has the keys. During a trial: Home brought it, so this page comes back a moment later */
    public static void homeInFront(final Activity home, boolean focused) {
        if (!focused || !HomeTrial.LIVE.live()) return;
        boolean asked = HomeTrial.home(HomeTrial.LIVE.stage());
        HomeTrial.LIVE.homeCame();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { if (HomeTrial.LIVE.live() && home.hasWindowFocus() && !home.isFinishing()) open(home); } }, asked ? HOME_SHOWN_MS : 1_000);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        HomeTrial.LIVE.back();
        HomeTrial.LIVE.setListener(new Runnable() { @Override public void run() { handler.post(new Runnable() { @Override public void run() { build(); } }); } });
        build();
        handler.post(tick);
    }

    @Override protected void onPause() { handler.removeCallbacks(tick); super.onPause(); }

    @Override protected void onStop() { HomeTrial.LIVE.away(); super.onStop(); }

    private final Runnable tick = new Runnable() { @Override public void run() { build(); time(); handler.postDelayed(this, 1000); } };

    private void time() {
        if (clock == null) return;
        int s = HomeTrial.LIVE.secondsLeft();
        clock.setText(s <= 0 ? "" : sa.urtv.home.DigitsText.convert(s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60, Digits.latin()));
        if (more != null) more.setVisibility(HomeTrial.LIVE.moreLeft() ? View.VISIBLE : View.GONE);
    }

    private void build() {
        HomeTrial.Stage s = HomeTrial.LIVE.stage();
        if (s == HomeTrial.Stage.NONE) { finish(); return; }
        if (s == shown) return;
        shown = s;
        grid = null; more = null;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        int pad = dp(32);
        col.setPadding(pad, pad, pad, pad);
        View first = null;
        switch (s) {
            case ASK: {
                boolean hand = HomeTrial.LIVE.byHand();
                col.addView(text(hand ? S.t("خلّنا نتأكد من ريموتك") : S.t("نجرّب الريموت"), 26));
                col.addView(text(hand ? S.t("اخترت تلفزيونك شاشة رئيسية. جرّب الريموت معه أول: أسهم و«اختيار» وزر الرئيسية.") : S.t("بنخلي تلفزيونك الشاشة الرئيسية كم دقيقة، وتجرّب الريموت معه: أسهم و«اختيار» وزر الرئيسية."), 18));
                col.addView(text(S.t("إذا ما اشتغل الريموت أو ما كملت التجربة، ترجع الشاشة الأصلية وحدها. خلّك قدام التلفزيون."), 18));
                Button go = button(S.t("ابدأ التجربة (اضغط «اختيار» من الريموت)"), v -> { if (SystemClock.uptimeMillis() - okAt < OK_CLICK_MS) HomeTrial.LIVE.done(HomeTrial.Stage.ASK); else HomeTrial.LIVE.byMouse(); });
                go.setFocusableInTouchMode(true);   // after a mouse nothing else has the focus, and Android spends the remote's first «اختيار» on leaving the mouse: the answer was lost
                col.addView(go);
                col.addView(button(hand ? S.t("افتح الشاشة الأصلية") : S.t("لا، خلّ الشاشة الأصلية"), v -> HomeTrial.LIVE.no()));
                first = go;
                break;
            }
            case KEYS: case KEYS_AFTER: case KEYS_LATE: {
                col.addView(text(s == HomeTrial.Stage.KEYS ? S.t("وصّل الإطار للمربع الملوّن بالأسهم، واضغط «اختيار»") : s == HomeTrial.Stage.KEYS_AFTER ? S.t("ممتاز. مرة ثانية بعد زر الرئيسية") : S.t("آخر مرة"), 24));
                squares = new HomeTrial.Squares(s.ordinal());
                hint = text("", 18);
                col.addView(hint);
                count();
                grid = new Grid(this);
                col.addView(grid, new LinearLayout.LayoutParams(dp(216), dp(216)));
                first = grid;
                break;
            }
            case HOME: case HOME_AGAIN:
                col.addView(text(S.t("اضغط زر الرئيسية في الريموت"), 26));
                col.addView(text(s == HomeTrial.Stage.HOME ? S.t("بتفتح شاشة تلفزيونك، وبعدها نرجع هنا وحدنا.") : S.t("زر الرئيسية فتح الشاشة الأصلية، فشغّلنا «إضافات تلفزيونك». اضغطه مرة ثانية."), 18));
                break;
            case WAIT:
                col.addView(text(S.t("انتظر دقيقة"), 26));
                col.addView(text(S.t("بعض الريموتات توقف بعد شوي، فنجرّب مرة أخيرة. لا تضغط شي."), 18));
                break;
            default:
                col.addView(text(S.t("لحظة…"), 26));
                break;
        }
        clock = text("", 16);
        col.addView(clock);
        if (s != HomeTrial.Stage.ASK && s != HomeTrial.Stage.WORKING) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            more = button(S.t("أعطني وقت أكثر"), v -> { HomeTrial.LIVE.more(); time(); });
            Button dead = button(S.t("ريموتي ما يشتغل"), v -> HomeTrial.LIVE.no());
            row.addView(more); row.addView(dead);
            col.addView(row);
            more.setId(MORE);
            if (grid != null) grid.setNextFocusDownId(MORE);   // one arrow too many under the squares: the harmless button first
            if (first == null) {   // «اضغط زر الرئيسية» and «انتظر دقيقة»: an OK too many must not press «ريموتي ما يشتغل», so the words hold the focus and the buttons are one arrow away
                first = col.getChildAt(0);
                first.setFocusable(true);
                first.setFocusableInTouchMode(true);
            }
        }
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.rgb(0x17, 0x18, 0x1B));
        page.addView(col);
        setContentView(page);
        if (first != null) first.requestFocus();
        time();
    }

    private void count() { hint.setText(sa.urtv.home.DigitsText.convert(squares.hits + " / " + squares.count(), Digits.latin())); }

    private static boolean okKey(int k) { return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER; }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        HomeState.startIsFine(this);
        int k = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_DOWN && okKey(k)) okAt = SystemClock.uptimeMillis();
        if (grid == null || !grid.isFocused()) return super.dispatchKeyEvent(e);
        int way = k == KeyEvent.KEYCODE_DPAD_UP ? HomeTrial.Squares.UP : k == KeyEvent.KEYCODE_DPAD_DOWN ? HomeTrial.Squares.DOWN : k == KeyEvent.KEYCODE_DPAD_LEFT ? HomeTrial.Squares.LEFT : k == KeyEvent.KEYCODE_DPAD_RIGHT ? HomeTrial.Squares.RIGHT : -1;
        if (way < 0 && !okKey(k)) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (way >= 0) {
            if (!squares.move(way) && way == HomeTrial.Squares.DOWN) return super.dispatchKeyEvent(e);   // under the last row: the buttons. At the other edges the key ends here: Android took it to «ريموتي ما يشتغل», and the next «اختيار» ended the trial
        } else if (e.getRepeatCount() == 0 && squares.ok()) {
            count();
            if (squares.done()) HomeTrial.LIVE.done(shown);
        }
        grid.invalidate();
        return true;
    }

    /** Back leaves the question; once it began, the trial ends by its buttons or its time, never by a slip */
    @Override public void onBackPressed() { if (HomeTrial.LIVE.stage() == HomeTrial.Stage.ASK) HomeTrial.LIVE.no(); }

    private final class Grid extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Grid(Context c) { super(c); setFocusable(true); setFocusableInTouchMode(true); setClickable(false); setContentDescription(S.t("مربعات تجربة الريموت")); }
        @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) { super.onFocusChanged(on, d, r); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float cell = getWidth() / 3f, gap = dp(6);
            for (int i = 0; i < 9; i++) {   // the same places in Arabic and English: the arrows are the remote's
                float x = (i % 3) * cell + gap, y = (i / 3) * cell + gap, w = cell - 2 * gap;
                p.setStyle(Paint.Style.FILL);
                p.setColor(i == squares.target() ? Color.rgb(0xE0, 0xB0, 0x4A) : Color.rgb(0x33, 0x35, 0x3A));
                c.drawRoundRect(x, y, x + w, y + w, dp(10), dp(10), p);
                if (i != squares.at || !isFocused()) continue;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(4));
                p.setColor(Color.WHITE);
                c.drawRoundRect(x, y, x + w, y + w, dp(10), dp(10), p);
            }
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(face(sp >= 24 ? "Medium" : "Regular"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(12));
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setAllCaps(false);
        b.setTypeface(face("Medium"));
        b.setMinWidth(dp(420));
        b.setPadding(dp(20), dp(10), dp(20), dp(10));
        b.setStateListAnimator(null);
        android.graphics.drawable.StateListDrawable look = new android.graphics.drawable.StateListDrawable();   // the setup's own buttons: a quiet card, white under the focus
        look.addState(new int[] {android.R.attr.state_focused}, box(Color.WHITE, Color.WHITE));
        look.addState(new int[0], box(Color.rgb(0x26, 0x29, 0x30), Color.rgb(0x3A, 0x3E, 0x47)));
        b.setBackground(look);
        b.setTextColor(new android.content.res.ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {Color.rgb(0x17, 0x18, 0x1B), Color.WHITE}));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(dp(6), dp(6), dp(6), dp(6));
        b.setLayoutParams(p);
        b.setOnClickListener(l);
        return b;
    }

    private android.graphics.drawable.GradientDrawable box(int fill, int line) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), line);
        return g;
    }

    private android.graphics.Typeface face(String weight) {
        try { return android.graphics.Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf"); } catch (RuntimeException e) { return android.graphics.Typeface.DEFAULT; }
    }
}
