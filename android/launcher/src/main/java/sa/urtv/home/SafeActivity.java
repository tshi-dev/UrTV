package sa.urtv.home;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

import sa.urtv.home.setup.HomeCare;
import sa.urtv.home.setup.SideCol;

/**
 * 4.3.5 (R7): what the home opens instead of its screen after it died twice right after starting (CrashLoop). Nothing here can fail the way the
 * home did: plain views (SafePage), no WebView, nothing that another app has to answer; the photo behind it is one of ours, comes after the page and never holds it (PhotoGround), and right after
 * a light home fell there is none. Our place as the default home is never touched (4.3.5 review F1: on Android 9 nothing could put it
 * back, and the setup wizard would take the Home key).
 *
 * R-716 (24 Dec 2026, the owner: «it will not be a blank screen: it goes back to the original, or recovers by itself, or says how»): it lives in the rescue's process, so what ends the home
 * leaves it, and it needs no press. First it repairs ours and tries it once more, light (LightStart), and stays under it for a while: a home that dies again uncovers it. Then
 * it says so in plain words and opens the TV's own home after OWN_S seconds, and ours rests (HomeRest). A TV without a home of its own: the person's apps are here, and ours is tried again
 * when its rest is over.
 */
public class SafeActivity extends Activity {
    static final String TITLE = S.n("لحظة وترجع شاشتك"),
            BODY = S.n("نرتّبها لك الحين. تطبيقاتك وإعداداتك مثل ما هي."),
            OWN_TITLE = S.n("نوديك لشاشة التلفزيون الأصلية"),
            OWN_BODY = S.n("شاشة UrTV ما فتحت هالمرة، والتلفزيون سليم. نرجع لك لحالنا بعد شوي."),
            SOON = S.n("تفتح لحالها بعد %s ثانية"), SOONER = S.n("تفتح لحالها بعد %s ثواني"), TWO = S.n("تفتح لحالها بعد ثانيتين"), ONE = S.n("تفتح لحالها بعد ثانية"),
            OVER_TITLE = S.n("خلص وقتهم اليوم"),   // «وقت المشاهدة»: the page while the children's time is over
            APPS_TITLE = S.n("تطبيقاتك هنا لين ترجع شاشتك"),
            APPS_BODY = S.n("نجرّبها لك لحالنا بعد شوي."),
            NOW = S.n("افتحها الحين"), STOCK = S.n("شاشة التلفزيون الأصلية"), RETRY = S.n("جرّب UrTV مرة ثانية"), UPDATE = S.n("حدّث UrTV"), SETTINGS = S.n("إعدادات التلفزيون"),
            NO_STOCK = S.n("ما قدرنا نفتح شاشة التلفزيون الأصلية. اضغط زر الإعدادات في الريموت."),
            NO_APP = S.n("ما انفتح التطبيق"), NO_SETTINGS = S.n("ما انفتحت إعدادات التلفزيون"),
            ENABLING = S.n("نشغّل شاشة التلفزيون الأصلية…"),
            MANUAL = S.n("الشاشة الأصلية مطفّية. شغّلها من: الإعدادات ← التطبيقات ← تطبيقات النظام ← %s ← تفعيل، بعدها اضغط زر الرئيسية.");
    /** MainActivity: it failed on the try after a repair; a press of Home reached it. DoorActivity: ours rests and this TV has no other home */
    public static final String TRIED = "tried", HOME = "home", APPS = "apps";

    private static final long ASIDE_MS = 1_500;
    /** the repair is seen, not a flash; the home has this long to cover us; this page stays under it for so long, then goes */
    static final long REPAIR_MS = 4_000, HOME_COMES_MS = 45_000, UNDER_MS = 90_000;
    /** the TV's own home opens by itself after this; a person who moves on the page gets more time */
    static final int OWN_S = 15, MOVED_S = 60;
    static final long STOCK_COMES_MS = 10_000;
    /** a step of the repair that failed or hangs keeps nobody on this page: then it goes on without it */
    static final long STEP_MS = 25_000;

    /** what the page is doing: ours is being repaired; ours was asked for; the TV's own home is coming; it was asked for; the apps are listed */
    private static final int REPAIRS = 1, TRIES = 2, COUNTS = 3, LEAVES = 4, LISTS = 5;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SafePage page;
    private TextView state;   // the page's line
    private int stage, asks, left, from, next = OWN_S;   // asks: the page changed, what was on its way for the one before is dropped; next: how long the count is when the page is seen again
    private boolean up, front, paused, owed, family = true;   // family: something is behind the PIN (until it is known, yes); owed: ours was not asked for yet, something is over this page

    /** the homes of the TV that were opened from this page and did not stay ("package/class"), and the one opened last */
    private final java.util.Set<String> gone = new java.util.HashSet<>();
    private String sent;

    @Override protected void attachBaseContext(android.content.Context b) {
        S.reread(b);   // the language of now: this process may be older than the last change
        super.attachBaseContext(S.box(b));
    }

    @Override protected void onCreate(Bundle b) { super.onCreate(b); begin(b != null); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); begin(false); }

    /** {@code again}: Android made this page again after it had ended its process: what failed then is counted already */
    private void begin(boolean again) {
        S.reread(this);
        Digits.reread(this);
        handler.removeCallbacksAndMessages(null);
        asks++;
        if (page == null || !page.lang.equals(S.lang())) setContentView(page = new SafePage(this));
        gone.clear();
        if (getIntent().getBooleanExtra(APPS, false)) { apps(); return; }
        final boolean tried = !again && getIntent().getBooleanExtra(TRIED, false), home = getIntent().getBooleanExtra(HOME, false);
        if (tried) own(); else repairing();
        final int mine = asks;
        final Context app = getApplicationContext();
        HOMES.execute(() -> quiet(() -> {
            if (again && HomeCare.homeRuns(app) && !CrashLoopStore.failed(app)) { on(mine, this::finish); return; }   // R-749: a page left under our home, made again by Android long after: ours is well and is not ended
            final int plan = HomeCare.plan(app, home, tried);
            android.util.Log.i("UrTVCrash", "the safe page: " + (plan == HomeCare.PASS ? "the TV's own home at once" : plan == HomeCare.OWN ? "the TV's own home, ours rests" : "ours is repaired") + " (tried " + tried + ", Home key " + home + ", made again " + again + ")");
            if (plan == HomeCare.OWN) rest(app);   // whatever the page does meanwhile
            final boolean locks = locks(app);
            on(mine, () -> { if (stage == LISTS) return; family = locks; if (plan == HomeCare.PASS) launch(); else if (plan == HomeCare.OWN) own(); else repair(); });
        }));
    }

    // ---------------------------------------------------------------- ours, once more

    private void repairing() {
        stage = REPAIRS;
        Button stock = button(S.tv(STOCK), v -> { own(); rests(); openStock(); });
        page(TITLE, BODY, hasStock() ? new Button[] {stock} : new Button[0]);
        handler.postDelayed(this::fallen, STEP_MS);
    }

    private void repair() {
        final int mine = asks;
        final long from = SystemClock.uptimeMillis();
        final Context app = getApplicationContext();
        HOMES.execute(() -> quiet(() -> {
            CrashLoopStore.again(app, HomeCare.repair(app));
            on(mine, () -> handler.postDelayed(this::tryOurs, Math.max(0, from + REPAIR_MS - SystemClock.uptimeMillis())));
        }));
    }

    /** this page stays under our home until it lived: it is what the person sees when it falls */
    private void tryOurs() {
        if (!up) { waits(); return; }
        handler.removeCallbacksAndMessages(null);
        stage = TRIES;
        owed = paused = false;
        try { startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); } catch (RuntimeException e) { fallen(); return; }
        handler.postDelayed(this::fallen, HOME_COMES_MS);
    }

    /** something is over this page already: our home, which a press of Home opened, or an app. Nothing is opened over it and nothing of ours is ended; ours is tried when this page is seen again */
    private void waits() {
        handler.removeCallbacksAndMessages(null);
        stage = TRIES;
        owed = true;
        handler.postDelayed(this::finish, UNDER_MS);
    }

    /** ours did not come: the TV's own home, and ours rests */
    private void fallen() {
        if (!up) { waits(); return; }
        own();
        rests();
    }

    /** we are seen again after our home was asked for: it fell, or it was closed */
    private void uncovered() {
        final int mine = asks;
        final Context app = getApplicationContext();
        handler.postDelayed(this::fallen, STEP_MS);
        OFF.execute(() -> quiet(() -> {
            final boolean fell = !HomeCare.homeRuns(app) || CrashLoopStore.failed(app);
            on(mine, () -> { if (!up || stage != TRIES) return; if (fell) fallen(); else finish(); });
        }));
    }

    @Override protected void onStart() {
        super.onStart();
        up = true;
        if (stage == COUNTS) count(next);
        else if (stage == LISTS) { handler.removeCallbacksAndMessages(null); handler.postDelayed(this::rested, HOME_COMES_MS); }
    }

    @Override protected void onPause() { front = false; paused = true; super.onPause(); }

    /** in front again after something was: a home of ours that fell before its first picture never stopped this page, it only paused it */
    @Override protected void onResume() {
        super.onResume();
        front = true;
        if (stage != TRIES || !paused) return;
        handler.removeCallbacksAndMessages(null);
        if (owed) tryOurs(); else handler.postDelayed(this::uncovered, 1_000);
    }

    @Override protected void onStop() {
        super.onStop();
        up = false;
        if (stage == TRIES) { handler.removeCallbacksAndMessages(null); handler.postDelayed(this::finish, UNDER_MS); }
        else if (stage == COUNTS) { next = MOVED_S; handler.removeCallbacksAndMessages(null); }
        else if (stage == LISTS) handler.removeCallbacksAndMessages(null);
        else if (stage == LEAVES) finish();
    }

    // ---------------------------------------------------------------- the TV's own home

    private void own() {
        asks++;
        stage = COUNTS;
        handler.removeCallbacksAndMessages(null);
        // 4.3.5 review F2: no dead button. 4.4 (step 100): a known stock home that an earlier setup turned off counts too: the button turns it back on first
        boolean hasStock = hasStock();
        if (!hasStock) { apps(); return; }
        page(OWN_TITLE, OWN_BODY, button(S.tv(NOW), v -> openStock()), retry(), update(), settings());
        next = OWN_S;
        if (up) count(OWN_S);   // else when it is seen (onStart)
    }

    /** ours rests: written, the add-on told, its process ended. When it comes back it is the light one again */
    private void rests() {
        final Context app = getApplicationContext();
        HOMES.execute(() -> quiet(() -> rest(app)));
    }

    /** the last rest of ours as this process knows it: a TV with a full storage cannot write one */
    private static volatile long restedAt;

    private static void rest(Context app) {
        restedAt = SystemClock.elapsedRealtime();
        long light = HomeCare.rest(app);
        CrashLoopStore.again(app, light);
        android.util.Log.i("UrTVCrash", "ours rests, then light for " + light / 60_000 + " min in all");
    }

    private void count(int from) {
        left = this.from = from;
        handler.removeCallbacksAndMessages(null);
        tick();
    }

    private void tick() {
        if (stage != COUNTS) return;
        if (left <= 0) { openStock(); return; }
        page.count(left, from, Digits.of(String.format(S.tv(left > 10 ? SOON : left > 2 ? SOONER : left == 2 ? TWO : ONE), left)));   // the ring; the words are for who hears the page
        left--;
        handler.postDelayed(this::tick, 1_000);
    }

    /** the TV's own home (StockHome.decide): a known stock home that is off is turned back on first over our adb key, else the way by hand is said; never a silent press */
    private void openStock() {
        handler.removeCallbacksAndMessages(null);
        final int mine = ++asks;
        stage = LEAVES;
        page.count(0, 0, "");
        final String off = disabledStock();
        if (off == null && stockHome() == null && gone()) { returns(mine); return; }
        switch (StockHome.decide(off, stockHome() != null, sa.urtv.home.setup.SetupHook.hasKey(this))) {
            case StockHome.ENABLE:
                say(S.tv(ENABLING));
                final Context app = getApplicationContext();
                new Thread(() -> {
                    boolean on = sa.urtv.home.setup.SetupHook.enableStockHomeStays(app, off);   // R-1035: Android 8 and 9 forget the chosen home when a new one appears
                    on(mine, () -> { if (on && stockHome() != null) launch(); else none(manual(off)); });
                }, "safe-stock").start();
                handler.postDelayed(() -> { if (mine == asks) none(manual(off)); }, STEP_MS);   // R-752: the TV's adb may keep it waiting for minutes: the way by hand meanwhile
                return;
            case StockHome.MANUAL: if (stockHome() != null) launch(); else none(manual(off)); return;   // another home answers: it may be a stand-in that opens nothing, then the way by hand comes
            case StockHome.OPEN: launch(); return;
            default: none(S.tv(NO_STOCK));
        }
    }

    /** R-1444: the TV's own home was removed for the user, and somebody pressed its button: it is brought back over our key first */
    private boolean gone() { return sa.urtv.home.setup.SetupHook.stockGone(this) && sa.urtv.home.setup.SetupHook.hasKey(this); }

    private void returns(final int mine) {
        say(S.tv(ENABLING));
        final Context app = getApplicationContext();
        new Thread(() -> { sa.urtv.home.setup.SetupHook.returnStock(app, 0); on(mine, () -> { if (stockHome() != null) launch(); else none(S.tv(NO_STOCK)); }); }, "safe-stock").start();
        handler.postDelayed(() -> { if (mine == asks) none(S.tv(NO_STOCK)); }, STEP_MS);
    }

    private void launch() {
        handler.removeCallbacksAndMessages(null);
        stage = LEAVES;
        final ComponentName c = stockHome();
        if (c == null) { none(S.tv(NO_STOCK)); return; }
        sent = c.getPackageName() + "/" + c.getClassName();
        final int mine = asks;
        final Runnable open = new Runnable() {
            private boolean done;
            @Override public void run() {
                if (done || mine != asks || isFinishing() || isDestroyed()) return;
                done = true;
                // R-1498: without the HOME category (HomeDoor.intent)
                try { startActivity(new Intent(Intent.ACTION_MAIN).setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch (RuntimeException e) { missed(); return; }
                came(mine, 2);
            }
        };
        // R-629: the add-on is told first, or its Home watch brings ours back over it at once. On a thread, and opened anyway when it does not answer
        final Context app = getApplicationContext();
        new Thread(() -> { ExtrasTrust.call(app, ExtrasWords.WATCH, ExtrasWords.ASIDE, null); runOnUiThread(open); }, "safe-aside").start();
        state.postDelayed(open, ASIDE_MS);
    }

    /** it never covered us: said after STOCK_COMES_MS; while it is on its way (this page is paused) it has as long again */
    private void came(final int mine, final int waits) {
        handler.postDelayed(() -> {
            if (!up || mine != asks) return;
            if (!front && waits > 1) { came(mine, waits - 1); return; }
            missed();
        }, STOCK_COMES_MS);
    }

    /** R-764: that home did not open, or closed itself at once: the TV's next one, and only when none is left the apps and the way by hand */
    private void missed() {
        gone.add(sent);
        if (stockHome() != null) { launch(); return; }
        String off = disabledStock();
        none(off == null ? S.tv(NO_STOCK) : manual(off));
    }

    /** the TV's own home does not open: the apps are here (while the children's time is over only our two ways out), with what is to do by hand */
    private void none(String why) { apps(); say(why); }

    // ---------------------------------------------------------------- no home of the TV: the person's apps

    private void apps() {
        stage = LISTS;
        handler.removeCallbacksAndMessages(null);
        final int mine = ++asks;
        list(null);   // the apps are being read: their place is kept
        handler.postDelayed(this::rested, HOME_COMES_MS);
        final Context app = getApplicationContext();
        HOMES.execute(() -> quiet(() -> { if (left(app) == 0) rest(app); }));   // whichever way this list came: ours rests while it is here, or the two would take turns
        OFF.execute(() -> quiet(() -> {
            final boolean locks = locks(app), over = WatchTime.overKept(app);   // «وقت المشاهدة»: no app then, only what repairs the TV
            final ParentalPolicy.State owner = Parental.state(app);
            final boolean tv = over && !owner.kids && !owner.locked.contains(ParentalPolicy.TV_SETTINGS);
            final List<SafePage.App> row = over ? null : row(app, found(app));
            on(mine, () -> {
                if (stage != LISTS) return;
                family = locks;
                if (over) {
                    String said = String.valueOf(state.getText());
                    family = !tv;   // the TV's settings stay open while the time is over (WatchTime.locks), but where the owner locked them, and never in kids mode (R-910)
                    draw(OVER_TITLE, OWN_BODY, new java.util.ArrayList<>(), retry(), settings());   // no app is on its way: no place is kept for them
                    family = locks;
                    state.setText(said);
                    return;
                }
                String said = String.valueOf(state.getText());
                list(row);
                state.setText(said);
            });
        }));
    }

    /** ours is tried by itself when its rest is over, while this page is the one that shows */
    private void rested() {
        final int mine = asks;
        final Context app = getApplicationContext();
        OFF.execute(() -> quiet(() -> { final long wait = left(app); on(mine, () -> { if (stage != LISTS || !up) return; if (wait == 0) again(); else handler.postDelayed(this::rested, Math.max(wait, HOME_COMES_MS)); }); }));
    }

    private static long left(Context app) { return Math.max(HomeCare.left(app), restedAt == 0 ? 0 : Math.max(0, restedAt + HomeCare.FIRST_REST_MS - SystemClock.elapsedRealtime())); }

    /** the apps by their names, as the home lists them; the family's lock holds here too: only what needs no PIN */
    private static java.util.LinkedHashMap<String, Intent> found(Context c) {
        java.util.LinkedHashMap<String, Intent> out = new java.util.LinkedHashMap<>();
        try {
            Parental.reread(c);
            ParentalPolicy.State family = Parental.state(c);
            for (String kind : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
                for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(kind), 0)) {
                    String pkg = r.activityInfo == null ? "" : r.activityInfo.packageName;
                    if (pkg.isEmpty() || pkg.equals(c.getPackageName()) || !ParentalPolicy.visible(family, pkg) || family.pinSet && family.locked.contains(pkg)) continue;
                    String name = String.valueOf(r.loadLabel(c.getPackageManager())).trim();
                    if (!name.isEmpty() && !out.containsKey(name)) out.put(name, new Intent(Intent.ACTION_MAIN).addCategory(kind).setClassName(pkg, r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }
        } catch (RuntimeException ignored) { }
        return out;
    }

    /** in the home's own order: the favourites, then the others by their names */
    private static List<SafePage.App> row(Context c, java.util.Map<String, Intent> all) {
        List<SafePage.App> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, Intent> e : all.entrySet()) out.add(new SafePage.App(e.getKey(), e.getValue().getComponent().getPackageName(), e.getValue()));
        try {
            final List<String> first = Dock.saved(c);
            java.util.Collections.sort(out, (x, y) -> { int a = first.indexOf(x.pkg), b = first.indexOf(y.pkg); return a >= 0 && b >= 0 ? a - b : a >= 0 ? -1 : b >= 0 ? 1 : x.name.compareToIgnoreCase(y.name); });
        } catch (RuntimeException ignored) { }   // as they were found
        return out;
    }

    // ---------------------------------------------------------------- the buttons

    private Button retry() { return button(S.tv(RETRY), v -> again()); }

    private void again() {
        handler.removeCallbacksAndMessages(null);
        final int mine = ++asks;
        gone.clear();
        repairing();
        final Context app = getApplicationContext();
        HOMES.execute(() -> quiet(() -> { restedAt = 0; CrashLoopStore.again(app, HomeCare.wake(app)); on(mine, this::tryOurs); }));
    }

    /** a version of ours that broke: its repair is an update, and the way to it does not need the home. Behind the family's lock, as on the home */
    private Button update() { return family ? null : button(S.tv(UPDATE), v -> { try { startActivity(new Intent(this, UpdateActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { } }); }

    private Button settings() {
        return family ? null : button(S.tv(SETTINGS), v -> { try { startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { say(S.tv(NO_SETTINGS)); } });
    }

    private static boolean locks(Context c) {
        try { Parental.reread(c); ParentalPolicy.State s = Parental.state(c); return s.kids || s.pinSet && !s.locked.isEmpty(); } catch (RuntimeException e) { return true; }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        sa.urtv.home.setup.HomeState.startIsFine(this);   // a key came: this start of the TV is not a short one
        if (stage == COUNTS && e.getAction() == KeyEvent.ACTION_DOWN && left < MOVED_S - 1) count(MOVED_S);
        return super.dispatchKeyEvent(e);
    }

    @Override public void onBackPressed() { }   // nothing is behind this page but the home that fell

    @Override protected void onDestroy() { asks++; handler.removeCallbacksAndMessages(null); super.onDestroy(); }

    /** what is read, written or asked of another process: never on the page's own thread, and never the end of this process */
    private static final java.util.concurrent.ExecutorService OFF = java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "safe-step"); t.setDaemon(true); return t; });

    /** what repairs, ends, rests or wakes our home: one after the other, in the order it was asked for */
    private static final java.util.concurrent.ExecutorService HOMES = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "safe-homes"); t.setDaemon(true); return t; });

    private static void quiet(Runnable r) { try { r.run(); } catch (RuntimeException | LinkageError | OutOfMemoryError e) { android.util.Log.w("UrTVCrash", "the safe page: a step failed: " + e.getClass().getName()); } }

    private void on(final int mine, final Runnable r) { runOnUiThread(() -> { if (mine == asks && !isFinishing() && !isDestroyed()) r.run(); }); }

    /** what could not be opened and what to do by hand: in the sheet's own line, where it stays (no toast over it) */
    private void say(String s) { if (state != null) state.setText(s); }

    // ---------------------------------------------------------------- the page (SafePage: the approved pictures of 24 Dec 2026)

    private void page(String title, String body, Button... buttons) { draw(title, body, null, buttons); }

    private void list(List<SafePage.App> apps) { draw(APPS_TITLE, APPS_BODY, apps, retry(), !hasStock() && gone() ? button(S.tv(STOCK), v -> openStock()) : null, update(), settings()); }

    private void draw(String title, String body, List<SafePage.App> apps, Button... buttons) {
        state = page.line;
        page.set(stage == REPAIRS ? SafePage.WORKS : stage == LISTS ? SafePage.LISTS : SafePage.COUNTS, S.tv(title), S.tv(body), apps, this::app, buttons);
    }

    private void app(View v) { try { startActivity(((SafePage.App) v.getTag()).open); } catch (RuntimeException gone) { say(S.tv(NO_APP)); } }

    private boolean hasStock() { return stockHome() != null || disabledStock() != null; }

    private String manual(String pkg) {
        return String.format(S.tv(MANUAL), label(this, pkg));
    }

    /** an app's name as the TV's settings show it, also of one that is off */
    public static String label(Context c, String pkg) {
        String label = null;
        try { label = String.valueOf(c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS))); } catch (Exception ignored) { }
        return label == null || label.trim().isEmpty() ? "Google TV Home" : label.trim();
    }

    /** a known stock home (StockHome.KNOWN) that is installed but turned off; null when none */
    private String disabledStock() { return disabledStock(this); }

    public static String disabledStock(Context c) {
        java.util.Set<String> off = new java.util.HashSet<>();
        for (String k : StockHome.KNOWN) {
            try {
                android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(k, android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
                if (!ai.enabled) off.add(k);
            } catch (Exception notInstalled) { }
        }
        return StockHome.disabledKnown(off);
    }

    private ComponentName stockHome() {
        List<ResolveInfo> homes = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        List<String> names = new java.util.ArrayList<>();
        for (ResolveInfo r : homes) if (r.activityInfo != null) names.add(r.activityInfo.packageName + "/" + r.activityInfo.name);
        String n = StockHome.next(names, gone);   // never ours, the setup wizard or a Settings stand-in (as the setup's otherHome), nor one that was opened in vain
        return n == null ? null : ComponentName.unflattenFromString(n);
    }

    private Button button(String s, View.OnClickListener l) { return page.button(s, l); }
}
