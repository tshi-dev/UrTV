package sa.urtv.home.setup;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import sa.urtv.home.Dir;
import sa.urtv.home.S;

/**
 * 4.4: the plain page of the rescue, in the rescue's own process (no WebView, nothing of the home; the photo behind it is the safe page's, which it never waits for): «ريموتي ما يشتغل», the page after three short starts
 * (ShortStarts), and the one when the TV's own home did not open. Every button works with a mouse and with a remote. Nothing is switched without a press here.
 *
 * R-736: whoever has a dead remote can press nothing here. So with no key and no mouse for ALONE_S the page after short starts opens the TV's own home by itself, for this start of
 * the TV only: Home stays as it is and no failure is written (R-1035: a home of the TV that an earlier setup turned off is turned on first, over our key). The page of a home that did not open tries it once more after AGAIN_S. Any key or touch ends the wait.
 */
public final class RescueActivity extends Activity {
    public static final String WHY = "why", DEAD = "dead", STARTS = "starts", NO_STOCK = "no_stock", BUSY = "busy";
    static final int SETTLE_MS = 8_000, LOOK_MS = 2_000, ASK_MS = 60_000;
    static final int ALONE_S = 30, AGAIN_S = 10;
    /** a home of the TV that falls down each time: not opened by itself for ever, one time after the other */
    private static final int ALONE_TIMES = 5;
    private static final long AGAIN_REST_MS = 10 * 60_000L, ALONE_REST_MS = 3 * 60_000L;

    private TextView state;
    private String why = "";
    /** somebody is there: a key, a touch or a mouse that moved since the page was opened */
    private volatile boolean here;
    private boolean front;
    /** the TV's own home is being turned on because nobody came. UI thread only */
    private boolean trying;
    /** R-1035: the TV's own home that is off (its package); null: it is on, or none is known. UI thread only */
    private String shut;
    /** seconds until the TV's own home is opened by itself; 0: nobody counts */
    private int left;
    private static int alone;
    private static long againAt, aloneAt;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void attachBaseContext(Context b) { S.reread(b); super.attachBaseContext(S.box(b)); }

    /** the page of «ريموتي ما يشتغل», from any of our screens */
    public static void open(Context c) {
        Intent i = new Intent(c, RescueActivity.class).putExtra(WHY, DEAD).putExtra(BUSY, SetupRunner.get().running());   // said by the process the setup runs in: this page lives in another
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (RuntimeException ignored) { }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setBackgroundDrawable(sa.urtv.home.PlainLook.photo(this, "rescue"));   // R-968 (the owner: a photo behind every page): its colours first, the page never waits for it
        build();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); build(); }

    private void build() {
        S.reread(this);   // opened again in a process that stayed: today's language
        sa.urtv.home.Digits.reread(this);
        handler.removeCallbacksAndMessages(null);
        here = false; left = 0; trying = false;
        why = String.valueOf(getIntent().getStringExtra(WHY));
        LinearLayout words = column(), buttons = column();
        Button back = button(S.t("رجّع الشاشة الأصلية"), v -> rescue()), ours = button(S.t("افتح تلفزيونك"), v -> openOurs());
        Button first;
        if (STARTS.equals(why)) {
            words.addView(text(S.t("انطفأ التلفزيون كذا مرة بعد ما اشتغل بشوي"), 30));
            words.addView(text(S.t("إذا الريموت ما يشتغل مع تلفزيونك، رجّع الشاشة الأصلية من هنا. إعداداتك تبقى مثل ما هي."), 17));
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
        wide.setPadding(dp(28), dp(24), dp(28), dp(24));
        wide.setBackground(sa.urtv.home.PlainLook.panel(this));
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
        page.addView(col);
        setContentView(page);
        first.setFocusableInTouchMode(true);   // after a mouse the remote's first OK counts too
        first.requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        somebody();
        HomeState.startIsFine(this);   // a key came: this start of the TV is not a short one
        return super.dispatchKeyEvent(e);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) { somebody(); return super.dispatchTouchEvent(e); }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a != MotionEvent.ACTION_HOVER_ENTER && a != MotionEvent.ACTION_HOVER_EXIT) somebody();   // a pointer that only lies there enters the page by itself
        return super.dispatchGenericMotionEvent(e);
    }

    @Override protected void onResume() { super.onResume(); front = true; waitAlone(); }

    @Override protected void onPause() { front = false; left = 0; handler.removeCallbacks(tick); super.onPause(); }

    private void somebody() {
        here = true;
        if (left == 0 && !trying) return;
        left = 0; trying = false;
        handler.removeCallbacks(tick);
        state.setText("");
    }

    /** R-736: how long this page waits for somebody before it opens the TV's own home by itself; 0: it stays */
    private int patience() {
        if (STARTS.equals(why)) {
            if (aloneAt == 0) return ALONE_S;
            if (SystemClock.elapsedRealtime() - aloneAt > ALONE_REST_MS) alone = 0;
            return alone < ALONE_TIMES ? AGAIN_S : 0;   // R-747: Home was pressed again in this start of the TV, and still no key comes: not half a minute each time
        }
        return NO_STOCK.equals(why) && (againAt == 0 || SystemClock.elapsedRealtime() - againAt > AGAIN_REST_MS) ? AGAIN_S : 0;
    }

    /** begins only when there is a home to open, or one that is off and may be turned on (asked on a thread) */
    private void waitAlone() {
        final int s = patience();
        if (here || left > 0 || s == 0) return;
        final Context app = getApplicationContext();
        final String mine = why;
        new Thread(() -> {
            final boolean none = HomeDoor.other(app) == null;
            final String off = none && AdbKeys.exists(app) ? shut(app) : null;
            if (!none || off != null) runOnUiThread(() -> { if (front && !here && left == 0 && mine.equals(why) && !isFinishing()) { shut = off; left = s; count(); } });
        }, "rescue-other").start();
    }

    /** R-1035: the TV's own home that is off, when no other home of the TV is on; null: it is on, or none is known. Asks Android: never on the UI thread */
    static String shut(Context app) {
        try {
            if (HomeDoor.stock(app) != null) return null;
            String known = sa.urtv.home.SafeActivity.disabledStock(app), was = SetupHook.field(String.valueOf(new FileStore(app).get("home-switch.json")), "stock");
            if (known != null || was.indexOf('/') <= 0) return known;
            String pkg = was.substring(0, was.indexOf('/'));   // the one the switch wrote down, a maker's home we do not know
            return app.getPackageManager().getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS).enabled ? null : pkg;
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return null; }
    }

    private final Runnable tick = () -> { left--; if (left > 0) count(); else openAlone(); };

    private void count() {
        String n = String.valueOf(left);
        if (shut != null) state.setText(S.t("إذا ما ضغطت شي، نشغّل الشاشة الأصلية ونفتحها"));   // R-1035: it changes something, so it is said; no seconds, turning it on takes its own time
        else state.setText(left <= 2 ? S.t("نفتح الشاشة الأصلية…") : sa.urtv.home.Digits.of(left > 10 ? S.t("إذا ما ضغطت شي، تفتح الشاشة الأصلية بعد %s ثانية", n) : S.t("إذا ما ضغطت شي، تفتح الشاشة الأصلية بعد %s ثواني", n)));
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1_000);
    }

    private void openAlone() {
        final boolean starts = STARTS.equals(why);
        if (starts) { alone++; aloneAt = SystemClock.elapsedRealtime(); } else againAt = SystemClock.elapsedRealtime();
        final Context app = getApplicationContext();
        final String off = shut;
        trying = off != null;
        new Thread(() -> {
            if (off != null && !SetupHook.enableStockHomeStays(app, off)) { runOnUiThread(() -> { if (trying) { trying = false; state.setText(""); } waitAlone(); }); return; }   // R-1035: there is no home to open until this one is on (a dead remote cannot turn it on); not turned on (the way there is not ready yet): again after a while, as often as patience() says
            if (off != null && here) return;   // somebody came meanwhile: the page is theirs
            if (starts) HomeState.nobodyCame(app);
            Rescue.aside(app);
            Rescue.openStock(app);
        }, "rescue-alone").start();
        if (off == null) handler.postDelayed(() -> { if (front && !here) state.setText(S.t("إذا ما ظهرت الشاشة الأصلية، اضغط إعدادات الشاشة الرئيسية واخترها.")); }, SETTLE_MS);
    }

    private void rescue() {
        state.setText(S.t("نرجّع الشاشة الأصلية…"));
        final Context app = getApplicationContext();
        final int mine = ++asks;
        handler.removeCallbacks(after);
        new Thread(() -> {
            final String off = shut(app);
            if (off == null && HomeDoor.other(app) == null && !Rescue.working()) {   // R-1444: no home but ours is there: first the TV's own is brought back, and nothing of ours ends before it is
                runOnUiThread(() -> { if (mine == asks && !isDestroyed()) state.setText(S.t("نرجّع الشاشة الأصلية، وتاخذ دقيقة تقريباً. لو سألك التلفزيون عن تصحيح USB، اضغط السماح.")); });
                final boolean back;
                synchronized (RETURNS) { back = HomeDoor.other(app) != null || SetupHook.returnStock(app, ASK_MS); }
                if (!back) { runOnUiThread(() -> { if (mine == asks && !isDestroyed()) state.setText(S.tv(SetupEngine.NO_HOME)); }); return; }
                if (mine != asks) return;   // pressed again meanwhile: that press goes on
            }
            final boolean later;
            synchronized (RescueActivity.class) {   // the call comes back after the give-back has begun (HomeStateProvider is in this process): two quick presses begin one
                boolean works = Rescue.working();
                later = works && off != null && !Rescue.asking();   // one that began by itself brings no question: once more after it
                if (works) Rescue.openStock(app);   // R-1035: pressed again while it works: it goes on, a new beginning would only end it
                else try { Rescue.askMs = off == null ? 0 : ASK_MS; HomeState.failByPerson(app); } finally { Rescue.askMs = 0; }
            }
            runOnUiThread(() -> { if (mine == asks && !isDestroyed()) { shut = off; more = later; handler.postDelayed(after, off == null ? SETTLE_MS : LOOK_MS); } });
        }, "rescue-asked").start();
    }

    private static final Object RETURNS = new Object();
    /** the press this page answers; a later one takes over */
    private volatile int asks;
    private boolean more;

    /** what comes after the press, while this page is still here. The TV's own home was off: it is being turned on (the TV may ask first), and when that did not work, the way by hand */
    private final Runnable after = this::after;
    private void after() {
        if (isFinishing() || isDestroyed()) return;
        if (shut == null) { state.setText(S.t("إذا ما ظهرت الشاشة الأصلية، اضغط إعدادات الشاشة الرئيسية واخترها.")); return; }
        if (Rescue.working()) {
            state.setText(S.t("نشغّل الشاشة الأصلية، وتاخذ دقيقة تقريباً. لو سألك التلفزيون عن تصحيح USB، اضغط السماح."));
            handler.postDelayed(after, LOOK_MS);
            return;
        }
        final Context app = getApplicationContext();
        final int mine = asks;
        new Thread(() -> {
            final String off = shut(app), name = off == null ? "" : sa.urtv.home.SafeActivity.label(app, off);
            runOnUiThread(() -> {
                if (mine != asks || isDestroyed()) return;
                shut = off;
                boolean again = more && off != null;
                more = false;
                if (again) { rescue(); return; }   // what had begun by itself did not turn it on: once more, now with Android's question
                state.setText(off == null ? S.t("إذا ما ظهرت الشاشة الأصلية، اضغط إعدادات الشاشة الرئيسية واخترها.")
                    : S.t("ما قدرنا نشغّلها من هنا. افتح إعدادات التلفزيون، بعدها التطبيقات، واختر %s، واضغط تفعيل. بعدها ارجع لهذي الصفحة واضغط رجّع الشاشة الأصلية.", name));
                if (off == null && front) openStock();   // R-1051: it was off at the press, so nothing opened then; it is on now: open it, or the page looks as if nothing had happened
            });
        }, "rescue-over").start();
    }

    private void openStock() {
        final Context app = getApplicationContext();
        new Thread(() -> {
            new FileStore(app).drop(HomeDoor.TRIES);   // the person asks for it: a home that fell down before gets a new chance (PassRule.broken)
            if (!Rescue.openStock(app)) runOnUiThread(() -> { if (!isFinishing()) state.setText(S.t("ما لقينا شاشة أصلية مفعّلة، افتح الإعدادات من زر الإعدادات في الريموت")); });
        }, "rescue-stock").start();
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
