package sa.urtv.home;

import android.app.Activity;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.widget.Toast;
import java.util.Collection;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import sa.urtv.home.phone.LinkHost;
import sa.urtv.home.tilawah.NowPlaying;

/** Lifetime belongs to the owner's switch, independent of today's temporary Wi-Fi page. */
final class LinkedControl implements LinkedPhones.Tv {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ScheduledExecutorService WORK = Executors.newSingleThreadScheduledExecutor();
    private static volatile LinkedControl active;
    private final Application app;
    private final LinkVault vault;
    private final LinkHost host;
    private final LinkedSocket socket;
    private final LinkAnnounce announce;
    private final AtomicBoolean looking = new AtomicBoolean();
    private final AtomicBoolean ticking = new AtomicBoolean();
    private volatile boolean closed;
    private volatile String stopping;
    final LinkedPhones phones;

    private static SharedPreferences prefs(Application app) { return app.getSharedPreferences("linked", 0); }
    static LinkedControl get() { return active; }
    static void resume(Application app) {
        WORK.execute(() -> { if (prefs(app).getBoolean("enabled", false)) enable(app, null); });
    }
    static void switchTo(Activity a, boolean on, Runnable done) {
        Application app = a.getApplication();
        WORK.execute(() -> {
            if (on) enable(app, a);
            else {
                prefs(app).edit().putBoolean("enabled", false).commit();
                LinkedControl old = active;
                active = null;
                if (old != null) old.close();
            }
            MAIN.post(done);
        });
    }
    private static void enable(Application app, Activity a) {
        if (active != null) return;
        try {
            LinkVault vault = new LinkVault(prefs(app));
            if (!prefs(app).edit().putBoolean("enabled", true).commit()) return;
            active = new LinkedControl(app, a, vault);
            active.socket.start();
            app.registerReceiver(active.dark, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            active.announce.start();
            active.door(0);
        } catch (Exception e) {
            if (a != null) prefs(app).edit().putBoolean("enabled", false).commit();   // the person is here and is told; a start that failed is tried again at the next one
            if (active != null) active.close();
            active = null;
        }
    }
    private LinkedControl(Application app, Activity a, LinkVault vault) {
        this.app = app; this.vault = vault;
        S.init(app);
        host = new LinkHost(app, a, d -> answer(d, true));
        announce = new LinkAnnounce(app, () -> door(1));
        phones = new LinkedPhones(this, host.actions, vault.room, vault.saved);
        vault.saved.clear();
        socket = new LinkedSocket("wss://urtv.tv", vault.room, vault.owner, d -> answer(d, false));
    }
    private void close() {
        closed = true;
        try { app.unregisterReceiver(dark); } catch (RuntimeException ignored) { }
        announce.stop(); socket.stop(); host.close(); phones.close();
    }
    /** 4.5 (CONTRACT-45 A4): the door at home stands, and is said, before any phone asks for it: at the start and after every change of the network */
    private void door(long seconds) {
        if (!closed && looking.compareAndSet(false, true)) WORK.schedule(() -> {
            looking.set(false);
            if (closed) return;
            host.address();
            announce.at(host.port());
        }, seconds, TimeUnit.SECONDS);
    }
    /** the screen went dark: a code nobody can see is no code */
    private final BroadcastReceiver dark = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { WORK.execute(phones::cancel); }
    };
    boolean online() { return socket.up(); }
    private byte[] answer(byte[] d, boolean home) {
        if (closed) return null;
        byte[] reply = phones.answer(d, home);
        if (reply != null && ticking.compareAndSet(false, true)) WORK.schedule(this::tick, 40, TimeUnit.MILLISECONDS);
        return reply;
    }
    private void tick() {
        ticking.set(false);
        if (!closed && phones.repeat() && ticking.compareAndSet(false, true)) WORK.schedule(this::tick, 40, TimeUnit.MILLISECONDS);
    }
    public long elapsed() { return SystemClock.elapsedRealtime(); }
    public long now() { return System.currentTimeMillis(); }
    public String name(String suffix) { return S.t("جوال %s", suffix); }
    public String lan() { String a = host.address(); door(0); return a; }
    public boolean shown() { return PhoneActivity.codeInFront && NetGateAndroid.displayOn(app); }
    public boolean pin() { return Parental.pin(app).isSet(); }
    public String grant() { return Parental.linkGrant(app); }
    public boolean kids() { return Parental.state(app).kids; }
    public boolean busy() { return closed || NowPlaying.adhanLive() || LinkHost.privateScreen() || PinPrompt.showing(); }
    public Object maghrib(boolean[] ask) {
        try { return sa.urtv.home.tilawah.MaghribSettings.order(app, ask, busy()); } catch (RuntimeException e) { return "failed"; }
    }
    public boolean save(Collection<LinkedPhones.Phone> list) { return vault.save(list); }
    public boolean kidsOn() {
        if (closed || !ParentalPolicy.canStartKids(Parental.state(app))) return false;
        Parental.SESSION.clear();
        Parental.setKids(app, true);
        return kids();
    }
    public boolean stop(String id) {
        if (stopping != null || closed || !ParentalPolicy.canStartKids(Parental.state(app))) return false;
        stopping = id;
        MAIN.post(() -> {
            if (!closed) Say.make(app, S.t("باقي دقيقة ونرجع لشاشة الأطفال"), Toast.LENGTH_LONG).show();
        });
        WORK.schedule(this::finishStop, 60, TimeUnit.SECONDS);
        return true;
    }
    private void finishStop() {
        if (closed || !phones.parent(stopping)) { stopping = null; return; }
        if (NowPlaying.adhanLive()) { WORK.schedule(this::finishStop, 5, TimeUnit.SECONDS); return; }
        try {
            if (!kidsOn() || NowPlaying.adhanLive()) return;
            AudioManager audio = (AudioManager) app.getSystemService(Application.AUDIO_SERVICE);
            if (audio != null) {
                audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE));
                audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE));
            }
            app.startActivity(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } catch (RuntimeException ignored) { /* some TVs refuse background launches */ }
        finally { stopping = null; }
    }
}
