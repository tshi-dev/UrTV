package sa.urtv.screensaver;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebView;

/** Full-screen preview of the screensaver; any remote key or a tap closes it. */
public class MainActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(ScreenFit.fit(b)); }   // a TV that says twice its density

    private WebView web;
    private final RenderGuard guard = new RenderGuard();
    /** 4.4 R-720 the safety net, as the dream's: the plain clock where the page does not come or stands still */
    private final SaverNet net = new SaverNet(new SaverNet.Host() {
        @Override public Context context() { return MainActivity.this; }
        @Override public void put(View plain) { addContentView(plain, new android.view.ViewGroup.LayoutParams(-1, -1)); }
        @Override public WebView page() { return web; }
        @Override public void again() { gone(web); }
    }, false);
    private boolean alive;
    private final AdhanKeys adhanKeys = new AdhanKeys();
    private final CardKeys cardKeys = new CardKeys();
    /** settings were saved while this preview is open: it starts over with them (the page reads its settings once) */
    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!alive) return;
            if (gate.changedWhileStarting()) return;   // 4.4 review F1: the page is not created yet; it is looked at again when it is (createPage)
            rebuild();
        }
    };
    private final StartGate gate = new StartGate();

    /** 4.5 «ختمة البيت»: as the dream's: after the last press on a part, not at each one */
    private boolean waited;
    private final Runnable settled = () -> { waited = true; rebuild(); waited = false; };

    private void rebuild() {
        if (!alive || web == null) return;
        snapHandler.removeCallbacks(settled);
        final Prefs p = new Prefs(this);
        if (p.stillPage(this, shownUrl)) return;   // as the dream (S6): a change the page is not opened with leaves it as it is (the late prayer correction, kids mode, are in the address)
        if (!waited && PagePush.khatmaOnly(shownUrl, p.screenUrl(this, false))) { snapHandler.postDelayed(settled, PagePush.SETTLE_MS); return; }
        WebView old = web;
        web = null;
        ScreenView.release(old);
        show();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent().getBooleanExtra("guests", false)) GuestsMask.keep(getApplicationContext(), 1);   // the home says it with the start too; it can only hide, and the home's next answer is the one that stays
        // brought up by the sleep timer (sleeping): no wake lock, so the TV's own idle timer carries on to sleep from here
        if (!getIntent().getBooleanExtra("sleeping", false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        alive = true;
        net.start();
        show();
        InternalReceivers.register(this, changed, new IntentFilter(Prefs.CHANGED));
    }

    /** R-1450: the photo our home was showing when it started this («»: another start, the opening of R-757) */
    String homePhoto() { return ""; }
    /** the first frame is on the screen */
    void drawn() { }
    private boolean passed;

    private String shownUrl;
    /** with the adhan bar off the page does not ask the launcher about the adhan: the preview does, every 3 s, on a thread (see ScreenDream) */
    private final Runnable adhanWatch = new Runnable() {
        @Override public void run() {
            if (!new Prefs(MainActivity.this).adhanBar()) NowPlayingBridge.refreshAdhan(MainActivity.this);
            snapHandler.postDelayed(this, 3000);
        }
    };

    private final android.os.Handler snapHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private int snapTries;
    private final Runnable snapTick = new Runnable() {
        @Override public void run() {
            if (!alive || ++snapTries > SaverSnapshot.TRIES) return;
            if (web != null && !net.covered() && !NowPlayingBridge.reminderCard() && !Asleep.on(MainActivity.this) && SaverSnapshot.capture(MainActivity.this, getWindow(), shownUrl, web, ok -> {
                if (ok || !alive) return;
                snapHandler.removeCallbacks(this);
                snapHandler.postDelayed(this, SaverSnapshot.AGAIN_MS);   // nothing was saved: again, TRIES at most
            })) return;   // the picture for the next start (the dream's too: one page), one for this start
            snapHandler.postDelayed(this, SaverSnapshot.AGAIN_MS);
        }
    };

    /** the same start as the dream's: the last picture of the page (or the ground colour) at once, the page's view after the first frame (SaverStart) */
    private void show() {
        shownUrl = new Prefs(this).screenUrl(this, false);
        net.begins(shownUrl);
        NowPlayingBridge.clearCard();   // a new page: no card is up yet
        final int token = gate.begin();   // a start that a newer one has replaced creates nothing
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF040E09));   // the page's ground, as the dream's window: not black until the page has painted
        final String photo = passed ? "" : homePhoto();   // once: a page built again opens as always
        passed = true;
        SaverStart.begin(new SaverStart.Host() {
            @Override public Context context() { return MainActivity.this; }
            @Override public void setContent(View v) {
                setContentView(v);
                v.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
                net.contentSet();
            }
            @Override public void noPage(Throwable why) { gate.created(token); net.noPage(why); }
            @Override public WebView createPage() {
                shownUrl = new Prefs(MainActivity.this).screenUrl(MainActivity.this, false);
                web = ScreenView.create(MainActivity.this, MainActivity.this::gone, false);   // R-790: with the address noted just before, as the dream
                gate.created(token);
                if (gate.takeDirty()) snapHandler.post(MainActivity.this::rebuild);   // a change came in during the start: the preview starts over with it
                return web;
            }
            @Override public boolean alive() { return alive && !isFinishing() && gate.current(token); }
            @Override public void drawn() { MainActivity.this.drawn(); }
        }, shownUrl, photo, () -> {
            snapHandler.removeCallbacks(snapTick);
            snapTries = 0;
            snapHandler.postDelayed(snapTick, SaverSnapshot.FIRST_MS);
        });
    }

    /** The page's renderer died, or the page is silent (SaverNet): the view is thrown away; a new one at most twice in ten minutes, else the plain clock stays. */
    private void gone(WebView dead) {
        guard.gone(android.os.SystemClock.elapsedRealtime());
        if (dead == web) net.dropped(ScreenView.killed(dead));
        ScreenView.release(dead);
        if (dead != web) return;
        web = null;
        if (!alive) return;
        if (guard.mayCreate(android.os.SystemClock.elapsedRealtime())) show();
        else net.plain();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        // as in the dream: while the adhan plays, OK (or any key, with «إيقاف الأذان بأي زر») stops it and the preview stays
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        org.json.JSONObject adhan = down ? NowPlayingBridge.adhanKnown(this) : null;
        boolean live = adhan != null && adhan.optBoolean("live");
        int d = adhanKeys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), live, new Prefs(this).adhanBar() && !net.covered(), true, live && adhan.optBoolean("any"));
        if (d == AdhanKeys.STOP) NowPlayingBridge.stopAdhanSoon(this);
        if (d != AdhanKeys.PASS) return true;
        if (cardKeys.took(e, net.covered() ? null : web, this::finish)) return true;   // a card is up: the first press puts it away and the preview stays, as in the dream
        if (e.getAction() == KeyEvent.ACTION_UP) finish();
        return true;
    }

    /** a finger or a mouse (a car's screen, no remote): a tap closes the preview, as a key does */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) finish();
        return true;
    }

    @Override
    protected void onStart() {
        super.onStart();
        Showing.enter();   // the home's «الأذان على شاشة التوقف فقط»: the preview counts as the screensaver
        snapHandler.post(adhanWatch);
    }

    @Override
    protected void onStop() {
        Showing.leave();
        snapHandler.removeCallbacks(adhanWatch);
        // 4.4 (a black-video report): another app came in front (Home, then YouTube; the TV's own screensaver; the screen off after the sleep
        // timer): the page is freed and the preview closes, so no live renderer sits under a video app for hours on a weak TV. The next
        // «شاشة التوقف» builds it fresh (startSaver already clears the task). A rotation or a resize keeps it.
        if (!isChangingConfigurations()) {
            alive = false;
            net.stop();
            NowPlayingBridge.clearCard();   // the mark is the app's, not this screen's: left on, it took every key of the next screensaver
            gate.cancel();
            snapHandler.removeCallbacksAndMessages(null);
            ScreenView.release(web);
            web = null;
            finish();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (alive) NowPlayingBridge.clearCard();   // not when onStop did: a dream may be up by now with a card of its own
        alive = false;
        net.stop();
        snapHandler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(changed); } catch (IllegalArgumentException ignored) { }
        ScreenView.release(web);
        web = null;
        super.onDestroy();
    }
}
