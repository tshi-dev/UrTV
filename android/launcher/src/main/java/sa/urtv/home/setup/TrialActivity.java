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
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import sa.urtv.home.Digits;
import sa.urtv.home.Dir;
import sa.urtv.home.R;
import sa.urtv.home.S;

/**
 * 4.4: the page of the home trial (HomeTrial runs it on the setup's thread). It says before anything happens what will happen, starts only with OK from the remote, and then
 * asks for the moving squares, Home, and the squares again. The squares take keys only; the buttons take a mouse and a remote.
 * The approved picture 483: the words, where the person is and the two buttons on one side, the squares on the other, all in sight at once.
 */
public final class TrialActivity extends Activity implements sa.urtv.home.phone.PrivateScreen {   // a phone's keys never reach it: they prove nothing about the remote
    /** our real home stays in front this long after the person's Home, before this page comes back over it */
    static final int HOME_SHOWN_MS = 6_000;
    private static final long OK_CLICK_MS = 1_500, STRAY_MS = 3_000;
    private static final int MORE = 1, DEAD = 2, SQUARES = 3;
    private static final int GOLD = Color.rgb(0xE0, 0xB0, 0x4A), REST = Color.rgb(0x33, 0x35, 0x3A), INK = Color.rgb(0x14, 0x16, 0x1A);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private HomeTrial.Stage shown;
    private HomeTrial.Squares squares;
    private Grid grid;
    private TextView clock, hint;
    private Button more;
    private Bars bars;
    private View first;
    private long okAt, shownAt;

    @Override protected void attachBaseContext(Context b) { super.attachBaseContext(S.box(b)); }

    /** the person picked our home by hand on a TV whose remote was never tried with it (HomeDoor): the trial's page, and its thread */
    static void byHand(final Activity from) {
        if (HomeTrial.LIVE.takeHand()) {
            final Context app = from.getApplicationContext();
            new Thread(new Runnable() { @Override public void run() { if (HomeTrial.LIVE.runByHand(new SetupHost(app))) SetupHook.oursChosen(app); } }, "hand-trial").start();
        }
        from.startActivity(new Intent(from, TrialActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** the trial of the TV's own remote goes on, or the TV's own home is being put back after it (PhoneActions: no key of a phone meanwhile) */
    public static boolean live() { return HomeTrial.LIVE.stage() != HomeTrial.Stage.NONE; }

    static void open(Activity a) {
        try { a.startActivity(new Intent(a, TrialActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); } catch (RuntimeException ignored) { }
    }

    /** MainActivity: our home's window has the keys. During a trial: Home brought it, so this page comes back a moment later */
    public static void homeInFront(final Activity home, boolean focused) {
        if (!HomeTrial.LIVE.live()) return;
        if (!focused) { HomeTrial.LIVE.homeLeft(); return; }
        boolean asked = HomeTrial.home(HomeTrial.LIVE.stage());
        HomeTrial.LIVE.homeCame();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { if (HomeTrial.LIVE.live() && home.hasWindowFocus() && !home.isFinishing()) open(home); } }, asked ? HOME_SHOWN_MS : 1_000);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        getWindow().setBackgroundDrawable(sa.urtv.home.PlainLook.photo(this, "trial"));   // R-968: its colours first, the page never waits for it
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        HomeTrial.LIVE.back();
        HomeTrial.LIVE.pageBack();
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
        String left = s <= 0 ? "" : s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
        clock.setText(left.isEmpty() ? "" : digits(shown == HomeTrial.Stage.ASK ? S.t("ننتظرك %s", left) : shown == HomeTrial.Stage.WAIT || shown == HomeTrial.Stage.WORKING ? S.t("باقي %s", left)
            : S.t("ريموتك ما يشتغل؟ لا تضغط شي، شاشتك الأصلية ترجع وحدها بعد %s", left)));
        if (more == null) return;
        boolean can = HomeTrial.LIVE.moreLeft();
        more.setVisibility(can ? View.VISIBLE : View.GONE);
        if (first != null) first.setNextFocusDownId(can ? MORE : DEAD);   // the buttons are beside the squares, not under them: the way down is said, also when only one is left
    }

    private void build() {
        HomeTrial.Stage s = HomeTrial.LIVE.stage();
        if (s == HomeTrial.Stage.NONE) { finish(); return; }
        if (s == shown) return;
        shown = s;
        shownAt = SystemClock.uptimeMillis();
        grid = null; more = null; bars = null; first = null;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        int picture = R.drawable.ln_remote;
        switch (s) {
            case ASK: {
                boolean hand = HomeTrial.LIVE.byHand();
                col.addView(text(hand ? S.t("خلّنا نتأكد من ريموتك") : S.t("نجرّب ريموتك سوا"), 30));
                col.addView(text(hand ? S.t("اخترت تلفزيونك شاشة رئيسية. جرّب الريموت معه أول: الأسهم وزر اختيار وزر الرئيسية.") : S.t("بنخلي تلفزيونك الشاشة الرئيسية كم دقيقة، وتجرّب الريموت معه: الأسهم وزر اختيار وزر الرئيسية."), 17));
                col.addView(text(S.t("إذا ما اشتغل الريموت أو ما خلصت التجربة، ترجع الشاشة الأصلية وحدها. خلّك قدام التلفزيون."), 17));
                Button go = button(S.t("ابدأ التجربة (اضغط اختيار من الريموت)"), v -> { if (SystemClock.uptimeMillis() - okAt < OK_CLICK_MS) HomeTrial.LIVE.done(HomeTrial.Stage.ASK); else HomeTrial.LIVE.byMouse(); });
                go.setFocusableInTouchMode(true);   // after a mouse nothing else has the focus, and Android spends the remote's first «اختيار» on leaving the mouse: the answer was lost
                row(col, go, button(hand ? S.t("افتح الشاشة الأصلية") : S.t("لا، خلّ الشاشة الأصلية"), v -> HomeTrial.LIVE.no()));
                first = go;
                break;
            }
            case KEYS: case KEYS_AFTER: case KEYS_LATE: {
                col.addView(text(s == HomeTrial.Stage.KEYS ? S.t("جرّب ريموتك") : s == HomeTrial.Stage.KEYS_AFTER ? S.t("ممتاز. مرة ثانية بعد زر الرئيسية") : S.t("آخر مرة"), 30));
                col.addView(text(S.t("حرّك المربع الأبيض للمربع الذهبي، واضغط اختيار."), 17));
                squares = new HomeTrial.Squares(s.ordinal());
                LinearLayout done = new LinearLayout(this);
                done.setOrientation(LinearLayout.VERTICAL);
                done.setLayoutDirection(Dir.layout());
                done.setPadding(dp(16), dp(12), dp(16), dp(16));
                done.setBackground(box(18));
                hint = text("", 17);
                hint.setPadding(0, 0, 0, dp(8));
                done.addView(hint);
                bars = new Bars(this);
                done.addView(bars, new LinearLayout.LayoutParams(-1, dp(6)));
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
                dl.bottomMargin = dp(16);
                col.addView(done, dl);
                count();
                grid = new Grid(this);
                grid.setId(SQUARES);
                first = grid;
                break;
            }
            case HOME: case HOME_AGAIN:
                picture = R.drawable.ln_home;
                col.addView(text(S.t("اضغط زر الرئيسية في الريموت"), 30));
                col.addView(text(s == HomeTrial.Stage.HOME ? S.t("بتفتح لك شاشة تلفزيونك الجديدة، وبعدها نرجع هنا وحدنا.") : S.t("زر الرئيسية فتح الشاشة الأصلية، فشغّلنا إضافات تلفزيونك. اضغطه مرة ثانية."), 17));
                break;
            case WAIT:
                col.addView(text(S.t("انتظر دقيقة"), 30));
                col.addView(text(S.t("بعض الريموتات توقف بعد شوي، فنجرّب مرة أخيرة. لا تضغط شي."), 17));
                break;
            default:
                col.addView(text(S.t("لحظة…"), 30));
                break;
        }
        clock = text("", 17);   // R-1022: what a dead remote needs to know is as big as the rest
        col.addView(clock);
        if (s != HomeTrial.Stage.ASK && s != HomeTrial.Stage.WORKING) {
            more = button(S.t("أبي وقت أكثر"), v -> { HomeTrial.LIVE.more(); time(); });
            Button dead = button(S.t("رجّع الشاشة الأصلية"), v -> {   // R-1022: named for what it does; the one with a dead remote presses nothing
                long now = SystemClock.uptimeMillis();
                if (now - okAt < OK_CLICK_MS && now - shownAt < STRAY_MS) return;   // keys still on their way from the squares, on a page that just came: not a word of the person's (a mouse always counts)
                HomeTrial.LIVE.no();
            });
            row(col, more, dead);
            more.setId(MORE);
            dead.setId(DEAD);
            if (grid != null) {
                grid.setNextFocusDownId(MORE);   // one arrow too many under the squares: the harmless button first
                more.setNextFocusUpId(SQUARES); dead.setNextFocusUpId(SQUARES);   // and the squares again from both
            }
            if (first == null) {   // «اضغط زر الرئيسية» and «انتظر دقيقة»: an OK too many must not press «رجّع الشاشة الأصلية», so the words hold the focus and the buttons are one arrow away
                first = col.getChildAt(0);
                first.setFocusable(true);
                first.setFocusableInTouchMode(true);
            }
        }
        LinearLayout wide = new LinearLayout(this);
        wide.setLayoutDirection(Dir.layout());
        wide.setGravity(Gravity.CENTER_VERTICAL);
        wide.setBaselineAligned(false);
        wide.setPadding(dp(24), dp(24), dp(24), dp(24));
        wide.setBackground(sa.urtv.home.PlainLook.panel(this));
        wide.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams other = new LinearLayout.LayoutParams(dp(SIDE), dp(SIDE));
        other.setMarginStart(dp(32));
        if (grid != null) wide.addView(grid, other);
        else {
            ImageView i = new ImageView(this);
            i.setImageResource(picture);
            i.setColorFilter(GOLD);
            i.setPadding(dp(84), dp(84), dp(84), dp(84));
            i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            wide.addView(i, other);
        }
        LinearLayout middle = new LinearLayout(this);
        middle.setGravity(Gravity.CENTER);
        middle.setPadding(0, dp(24), 0, dp(24));
        middle.addView(wide, new LinearLayout.LayoutParams(sa.urtv.home.Box.width(this), -2));
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.addView(middle);
        setContentView(page);
        if (first != null) first.requestFocus();
        time();
    }

    /** the squares' side */
    private static final int SIDE = 276;

    /** the page's two buttons beside each other, as wide as the words */
    private void row(LinearLayout col, Button a, Button b) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(Dir.layout());
        row.setBaselineAligned(false);
        for (Button x : new Button[] {a, b}) {
            x.setMinWidth(0); x.setMinimumWidth(0);
            x.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            if (x == b) p.setMarginStart(dp(12));
            row.addView(x, p);
        }
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private android.graphics.drawable.GradientDrawable box(int radius) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(Color.argb(0x10, 0xFF, 0xFF, 0xFF));
        g.setCornerRadius(dp(radius));
        return g;
    }

    private static String digits(String s) { return sa.urtv.home.DigitsText.convert(s, Digits.latin()); }

    /** «٢ من ٤»: the square in hand, and the bars of those done */
    private void count() { hint.setText(digits(S.t("%s من %s", String.valueOf(Math.min(squares.hits + 1, squares.count())), String.valueOf(squares.count())))); bars.invalidate(); }

    private static boolean okKey(int k) { return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A; }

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
        grid.say();
        grid.invalidate();
        return true;
    }

    /** Back leaves the question; once it began, the trial ends by its buttons or its time, never by a slip */
    @Override public void onBackPressed() { if (HomeTrial.LIVE.stage() == HomeTrial.Stage.ASK) HomeTrial.LIVE.no(); }

    private final class Grid extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Grid(Context c) { super(c); setFocusable(true); setFocusableInTouchMode(true); setClickable(false); setContentDescription(words()); }
        /** for a person who listens (TalkBack): where the gold square is from the white one */
        private String words() {
            int t = squares.target(), r = t / 3 - squares.at / 3, c = t % 3 - squares.at % 3;
            String where = t < 0 ? "" : r == 0 && c == 0 ? S.t("أنت على المربع الذهبي، اضغط اختيار") : r < 0 ? S.t("المربع الذهبي فوق") : r > 0 ? S.t("المربع الذهبي تحت") : c < 0 ? S.t("المربع الذهبي يسار") : S.t("المربع الذهبي يمين");
            return where.isEmpty() ? S.t("مربعات تجربة الريموت") : S.t("مربعات تجربة الريموت") + S.sep() + where;
        }
        void say() {
            String w = words();
            if (w.contentEquals(getContentDescription())) return;
            setContentDescription(w);
            android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
            if (am != null && am.isTouchExplorationEnabled()) announceForAccessibility(w);
        }
        @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) { super.onFocusChanged(on, d, r); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float edge = dp(4), w = (getWidth() - 2 * edge) * 78 / 276f, step = w * 99 / 78f;   // the bigger square of an outer place stays whole
            for (int i = 0; i < 9; i++) {   // the same places in Arabic and English: the arrows are the remote's
                boolean here = i == squares.at && isFocused(), gold = i == squares.target();
                float x = edge + (i % 3) * step, y = edge + (i / 3) * step, grow = here ? edge : 0;   // R-1003: the person's square is a whole white one, a little bigger; no frame
                p.setColor(here ? Color.WHITE : gold ? GOLD : REST);
                c.drawRoundRect(x - grow, y - grow, x + w + grow, y + w + grow, dp(18) + grow, dp(18) + grow, p);
                if (!here || !gold) continue;   // on the gold one: its gold stays in the middle, with the remote's OK in dark ink on it
                float mid = w / 2, in = w * 0.3f;
                p.setColor(GOLD);
                c.drawRoundRect(x + mid - in, y + mid - in, x + mid + in, y + mid + in, dp(12), dp(12), p);
                p.setColor(INK);
                c.drawCircle(x + mid, y + mid, w * 0.11f, p);
            }
        }
    }

    /** a bar per square, gold for each one done, from the start side */
    private final class Bars extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Bars(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            int n = squares.count();
            float gap = dp(8), w = (getWidth() - gap * (n - 1)) / n;
            for (int i = 0; i < n; i++) {
                float x = (Dir.rtl() ? n - 1 - i : i) * (w + gap);
                p.setColor(i < squares.hits ? GOLD : REST);
                c.drawRoundRect(x, 0, x + w, getHeight(), dp(3), dp(3), p);
            }
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sp) { TextView t = sa.urtv.home.PlainLook.text(this, s, sp); t.setGravity(Dir.start()); t.setTextDirection(Dir.text()); return t; }

    private Button button(String s, View.OnClickListener l) { Button b = sa.urtv.home.PlainLook.button(this, s); b.setOnClickListener(l); return b; }
}
