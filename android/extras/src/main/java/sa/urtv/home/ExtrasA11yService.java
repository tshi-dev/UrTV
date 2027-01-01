package sa.urtv.home;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * «إضافات تلفزيونك» (UrTV Extras, 4.3.3): the one accessibility service of the add-on. Until 4.3.2 the home held two (SleepService, TypeService) and Play
 * Protect blocked the home for them («بيانات حساسة»); the home now has none, and asks this app, through ExtrasCallProvider, for what only such a
 * service can do. What it does, and nothing else:
 *
 * - the sleep timer's end: the screen off like the power key (GLOBAL_ACTION_LOCK_SCREEN, Android 9+);
 * - the phone remote's keys in the app in front (Back, Home, the arrows and OK: global actions, or a focus move before Android 13) and its typing into
 *   that app's text field: the screen is looked at only at that moment, only to find the field, and nothing of it is kept, logged or sent back; never a
 *   password field, never an app the family lock keeps (the home says, HOME_AUTHORITY);
 * - the remote's Settings key outside our home (SettingsKey, GitHub #37): key events are asked for only while it could act; every other key goes back at once;
 * - «أزرار الريموت» over other apps (KeyApps, RemoteButtons; GitHub #59): only while some button of this remote was given an app, and never on TCL's
 *   Android 11 (any key filter doubles its volume steps there); a chosen button's press opens its app (the family lock as its tile, the home asks), its
 *   repeats and release are eaten; every other key, and a button on its default, goes back at once, untouched;
 * - 4.4 «علّم زر» (TaughtKeys): a button the person taught opens what they chose; the next press while one is being taught (a few seconds, the home asked);
 * - 4.4 the family PIN over any way in (PinWatch): only with a PIN set and an app locked, a locked app that comes to the front brings our home to ask it;
 * - the Home button on a Google TV (HomeWatch): of the window that comes to the front it reads its package and class only, to bring our home back when
 *   the stock home's HOME screen comes up while our home is the chosen one.
 *
 * The log (UrTVType, RemoteTrace's line, UrTVWatch) has fixed words only: never a text, a package name or anything of the screen. Where this service itself stopped or failed
 * (R-730) it names classes and methods of the code.
 */
public class ExtrasA11yService extends AccessibilityService {
    private static volatile ExtrasA11yService running;
    static final String TAG = "UrTVType";
    private static final String HOME_PKG = "sa.urtv.home", SAVER_PKG = "sa.urtv.screensaver";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final SettingsKey settingsKey = new SettingsKey();
    private final HomeWatch watch = new HomeWatch();
    /** 4.4 R2g: the last app in front that is not a stock home (to tell a Home press over an app from a fight over ours), the one Home was pressed over, our last bring */
    private String prevPkg, pressedOver;
    private long broughtAt;
    private boolean broughtAgain;
    /** our home is in front (from the windows that come to the front) */
    private volatile boolean homeFront;
    private volatile boolean homeKeys;   // #87: ... and its own screen, which answers the remote's buttons itself (SettingsKey.homeScreen); false on every other page of ours
    /** a stock home answers HOME (it then answers the Settings key itself) */
    private volatile boolean stockHome;
    private volatile Boolean homeKeyLost;
    private Set<String> stockHomes = new HashSet<>();
    private final KeyApps.Outside keyApps = new KeyApps.Outside();
    /** «أزرار الريموت»: the owner's choices (the home tells us when they change, and we ask it when we start); kept so a restart needs no home */
    private volatile java.util.Map<String, String> keyChoices = new java.util.HashMap<>();
    /** 4.4 «علّم زر»: the buttons the person taught, one press of them, and until when the next press is the one being taught (0: none is) */
    private volatile List<TaughtKeys.Key> taught = new ArrayList<>();
    private final TaughtKeys.Press taughtPress = new TaughtKeys.Press();
    private volatile long teachUntil;
    /** the button just taught: its repeats and release are kept too */
    private int teachCode = -1, teachScan = -1;
    static final long TEACH_MS = 12_000;
    /** 4.4: the family PIN for a locked app however it came to the front; on the main thread only */
    private final PinWatch pinWatch = new PinWatch();
    /** 4.4: the stock homes' packages (only their windows are looked at further) */
    private Set<String> stockPackages = new HashSet<>();

    /**
     * 4.4 (R-500, LAUNCHERS-GITHUB idea 3): the service is directBootAware, so Android 11 binds it at a locked boot instead of skipping it and writing
     * accessibility_enabled=0 (a TCL then never bound it after the unlock). Our settings live in the storage that opens at the unlock, so while the
     * user is locked nothing is read: every key and window goes on untouched, and the rest of the start waits for ACTION_USER_UNLOCKED.
     */
    private android.content.BroadcastReceiver unlock;

    static boolean unlocked(Context c) {
        try {
            android.os.UserManager um = (android.os.UserManager) c.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** R-500: a locked boot: the start waits for the unlock, then runs as always (onServiceConnected again) */
    private void startAfterUnlock() {
        if (unlock != null) return;
        Log.i("UrTVWatch", "locked boot start after unlock");
        unlock = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try { unregisterReceiver(this); } catch (RuntimeException ignored) { }
                unlock = null;
                onServiceConnected();
            }
        };
        try { registerReceiver(unlock, new IntentFilter(Intent.ACTION_USER_UNLOCKED)); } catch (RuntimeException e) { unlock = null; }
    }

    @Override protected void onServiceConnected() {
        if (!unlocked(this)) { startAfterUnlock(); return; }   // R-500: nothing is read before the unlock
        running = this;
        watchReplaced();   // beta 2: our home installed again (an update) re-arms the Home key catch and the watch
        roleAnswer = getSharedPreferences("extras", MODE_PRIVATE).getString(ROLE_SEEN, null);   // beta 2 (build 574): the last answer at once, so the catch is right before the home answers
        refreshRole();   // beta 2: whether our home holds the HOME role (the resolver may name Google TV's home while it does)
        stockHomes = stockHomeActivities(this);
        keyChoices = KeyApps.parse(getSharedPreferences("extras", MODE_PRIVATE).getString(ExtrasWords.KEY_APPS, ""));
        stockPackages = HomeWatch.packages(stockHomes);
        trust.off();
        starting = true;
        early = false;
        toldOurs = guess = android.os.SystemClock.elapsedRealtime() < TV_START_MS && !stockPackages.contains(GOOGLE_TV_HOME);   // R-1038
        toldTake = toldFilter = false;
        boundAgain();   // R-1945
        askTrust(0);   // 4.4: until our home's word came, the key filter, the watch and the catch are off
        awake = screenOn();
        firmwareKeys = KeyButton.firmwareKeys();
        watchPointers();
        keepExtras();
        watchChanges();
        watchIme();
        watchLog(watchOn(this) ? (wanted(this) ? 1 : 2) : 3);
        watchLog(stockHomes.isEmpty() ? 4 : 5);
        filterKeys();
        askChoices();
    }

    private void askChoices() {
        new Thread(() -> {   // the home's choices now (it may have changed them while we were off); quiet when it does not answer
            Bundle b = askHome(this, ExtrasWords.KEY_APPS, null, null);
            String line = b == null ? null : b.getString(ExtrasWords.RESULT);
            if (line != null) fromHome(this, line, b);
        }, "extras-key-apps").start();
    }

    private static final TaughtKeys.Newest NEWEST = new TaughtKeys.Newest();

    /** the home's line and what is beside it, from its push or its answer to us: whole, one at a time, and never one read before what we keep */
    static void fromHome(Context c, String line, Bundle b) {
        synchronized (NEWEST) {
            if (!NEWEST.take(b == null ? 0 : b.getLong(ExtrasWords.READ_AT, 0))) return;
            keyApps(c, line);
            keyExtras(c, b);
        }
    }

    /** 4.4: the taught buttons and the locked apps, as the home sends them beside the choices; a home that does not know them sends none, and both are off */
    static void keyExtras(Context c, Bundle b) {
        String t = b == null ? null : b.getString(ExtrasWords.TAUGHT_ALL, b.getString(ExtrasWords.TAUGHT)), l = b == null ? null : b.getString(ExtrasWords.LOCKS);
        c.getSharedPreferences("extras", MODE_PRIVATE).edit().putString(ExtrasWords.TAUGHT, TaughtKeys.line(TaughtKeys.parse(t))).putString(ExtrasWords.LOCKS, l == null ? "" : l).apply();
        ExtrasA11yService s = running;
        if (s != null) s.main.post(() -> { s.keepExtras(); s.filterKeys(); });
    }

    /** the kept ones, on the main thread */
    private void keepExtras() {
        SharedPreferences sp = getSharedPreferences("extras", MODE_PRIVATE);
        taught = TaughtKeys.parse(sp.getString(ExtrasWords.TAUGHT, ""));
        List<String> locks = new ArrayList<>();
        for (String p : sp.getString(ExtrasWords.LOCKS, "").split(",")) if (KeyApps.chosen(p)) locks.add(p);
        pinWatch.locked(locks, locks.isEmpty() ? null : packageOf(this, SettingsKey.TV_SETTINGS_ACTIONS[0]));
        lookGone();
    }

    /** 4.4: the taught apps that cannot be opened now (removed, turned off): looked at on a thread when the buttons or the apps change, never while a key waits */
    private volatile Set<String> gone = new HashSet<>();
    private static final java.util.concurrent.ExecutorService LOOKS = java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "extras-looks"));

    private void lookGone() {
        LOOKS.execute(() -> {
            Set<String> out = new HashSet<>();
            for (TaughtKeys.Key k : taught) if (TaughtKeys.isApp(k.target) && launchIntent(this, k.target) == null) out.add(k.target);
            gone = out;
        });
    }

    /**
     * 4.4 (PinWatch): the screen, and the apps installed or removed. At the screen's off what the PIN opened is closed, here and in the home; when it comes on, the app in
     * front is looked at again (Android may give no window event for it). A locked app installed again, or our home: the same for it.
     */
    private android.content.BroadcastReceiver changes;
    /** the last app whose window came to the front, whatever it is (kept in memory only, never logged) */
    private String lastPkg;

    private void watchChanges() {
        if (changes != null) return;
        changes = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                String a = i == null ? null : i.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(a)) { awake = false; filterKeys(); }   // 4.4: no key filter in the dark
                if (Intent.ACTION_SCREEN_OFF.equals(a)) { main.removeCallbacksAndMessages(BROUGHT_LOOK); main.removeCallbacksAndMessages(WAKE_LOOK); pinWatch.sleep(); endSession(); return; }
                if (Intent.ACTION_SCREEN_ON.equals(a)) {
                    if (!mayTake() && !watch.paused(System.currentTimeMillis())) {   // R-628: the yes ran out while the TV slept: its home is looked at again after the new answer, as at our start
                        starting = true;
                        if (owed && lastPkg != null && stockPackages.contains(lastPkg)) early = true;
                    }
                    askTrust(0);
                    main.removeCallbacksAndMessages(WAKE_LOOK);
                    final int wake = pinWatch.woke();
                    for (int ms : SCREEN_ON_LOOKS) main.postAtTime(() -> lookFront(wake), WAKE_LOOK, android.os.SystemClock.uptimeMillis() + ms);
                    main.postAtTime(() -> { awake = screenOn(); filterKeys(); }, WAKE_LOOK, android.os.SystemClock.uptimeMillis() + WAKE_FILTER_MS);
                    return;
                }
                android.net.Uri d = i == null ? null : i.getData();
                String pkg = d == null ? null : d.getSchemeSpecificPart();
                if (pkg == null) return;
                if (HOME_PKG.equals(pkg)) pinWatch.sleep(); else if (!Intent.ACTION_PACKAGE_CHANGED.equals(a) && pinWatch.locks(pkg)) {   // "changed" is also an app turning a part of itself on or off, in the middle of a film
                    pinWatch.replaced(pkg); endSession();
                }
                if (!taught.isEmpty()) lookGone();
                LOOKS.execute(() -> {   // a TV's own home turned on or off while we run (the update from 4.3.8 turns Google TV's on again)
                    final Set<String> homes = stockHomeActivities(ExtrasA11yService.this);
                    main.post(() -> { if (running != ExtrasA11yService.this || homes.equals(stockHomes)) return; stockHomes = homes; stockPackages = HomeWatch.packages(homes); filterKeys(); });
                });
            }
        };
        IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_OFF), apps = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        screen.addAction(Intent.ACTION_SCREEN_ON);
        apps.addAction(Intent.ACTION_PACKAGE_REPLACED);
        apps.addAction(Intent.ACTION_PACKAGE_REMOVED);
        apps.addAction(Intent.ACTION_PACKAGE_CHANGED);
        apps.addDataScheme("package");
        try { registerReceiver(changes, screen); registerReceiver(changes, apps); } catch (RuntimeException e) { log("pin watch=failed"); }
    }

    /** the home forgets what its PIN opened; on the same one thread as askPin, so a question asked after it is answered after it. No word from it: askPin asks once more */
    private void endSession() {
        final int end = pinWatch.unsure();
        if (pinWatch.on() && end != 0) PINS.execute(() -> { if (sessionEnded()) main.post(() -> pinWatch.ended(end)); });
    }

    /** off the main thread: only a clear yes counts (an older home does not know the question) */
    private boolean sessionEnded() {
        Bundle b = askHome(this, ExtrasWords.SESSION_END, null, null);
        return b != null && b.getBoolean(ExtrasWords.RESULT, false);
    }

    /** after the screen came on, twice: a slow TV has no window yet at the first */
    /** 4.4 (KeyFilterRule.now): the key filter goes off with the screen and comes back this long after it is on, when the wake's own key is over */
    static final long WAKE_FILTER_MS = 2_500;
    private volatile boolean awake = true, pointer, firmwareKeys;
    private android.hardware.input.InputManager.InputDeviceListener pointers;

    /**
     * 4.4, the remote's safety: may our home be this TV's home (the home's HomeTrust), asked of its rescue process, which answers also while the home hangs. Without a yes that
     * still counts (TrustLease) there is no key filter, no Home watch and no Home catch: they are what could undo a rescue, or eat the keys of a remote that has not proved itself.
     */
    private final TrustLease trust = new TrustLease();
    private boolean toldTake, toldFilter;
    private long trustAt;
    /** the pauses while nobody answers; the last one goes on */
    static final int[] TRUST_AGAIN_MS = {5_000, 15_000, 60_000, 60_000, 60_000, 300_000};
    static final long TRUST_OLD_MS = 60_000;

    private boolean mayTake() { return trust.take(android.os.SystemClock.elapsedRealtime()); }
    private boolean mayFilter() { return trust.filter(android.os.SystemClock.elapsedRealtime()); }

    /** main thread only; {@code again}: how many times this question had no answer */
    private void askTrust(final int again) {
        final int ask = trust.ask();
        trustAt = android.os.SystemClock.uptimeMillis();
        main.removeCallbacksAndMessages(TRUST_TIMES);
        main.postAtTime(() -> { if (trust.late(ask)) { olderOver(); trusted(); trustLater(false, again); } }, TRUST_TIMES, android.os.SystemClock.uptimeMillis() + TrustLease.ANSWER_MS);
        new Thread(() -> {
            Bundle b = null;
            boolean old = false;
            final boolean rest = rests();   // R-730: read here, off the main thread, before any yes
            try {
                android.content.pm.ProviderInfo pi = getPackageManager().resolveContentProvider(ExtrasWords.TRUST_AUTHORITY, 0);
                if (pi != null && HOME_PKG.equals(pi.packageName)) b = ask(this, ExtrasWords.TRUST_AUTHORITY, ExtrasWords.TRUST, null, null);
                old = pi == null && olderHome();
            } catch (RuntimeException ignored) { }
            final boolean older = old, said = older || b != null && b.containsKey(ExtrasWords.TAKE), take = older || said && b.getBoolean(ExtrasWords.TAKE), filter = !rest && (older || said && b.getBoolean(ExtrasWords.FILTER));
            main.post(() -> {
                if (running != this || !trust.answer(ask, said, take, filter, android.os.SystemClock.elapsedRealtime())) return;   // too late, or a newer question goes on
                if (!said) olderOver();
                olderYes = older;
                trusted();
                if (said) { if (early && !watch.leftAlone(System.currentTimeMillis()) && mayTake() && watchOn(this) && (wanted(this) || oursChosen())) bringOurs(21); starting = early = false; }
                if (said && missed && installed) comeAgain();   // R-1945: the word came after the install
                if (said && toldOurs && lastPkg != null && stockPackages.contains(lastPkg)) lookLater();   // R-1038: a slow start: the looks were over before this yes came
                trustLater(said, again);
            });
        }, "extras-trust").start();
    }

    /** R-632: the last yes was only because the home is one from before the question */
    private boolean olderYes;

    /** that home was replaced, or does not look like one any more: its yes ends now */
    private void olderOver() { if (olderYes) { olderYes = false; trust.off(); } }

    /**
     * R-632: the add-on was updated and the home is still an older one (4.3.8, a beta of 4.4), which has no such provider and was never asked: the watch and the keys go on as they were with it.
     * Read from the installed app itself (signed as we are, turned on), its turned-off providers too; the provider is there, or anything cannot be read: no. Off the main thread.
     */
    private boolean olderHome() {
        try {
            android.content.pm.PackageInfo p = getPackageManager().getPackageInfo(HOME_PKG, PackageManager.GET_PROVIDERS | PackageManager.MATCH_DISABLED_COMPONENTS | PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE);
            if (p.providers == null || p.applicationInfo == null || !p.applicationInfo.enabled) return false;
            Set<String> doors = new HashSet<>();
            for (android.content.pm.ProviderInfo i : p.providers) if (i.authority != null) doors.addAll(java.util.Arrays.asList(i.authority.split(";")));
            String own = SignDigest.of(this, getPackageName());
            return TrustLease.older(doors, ExtrasWords.TRUST_AUTHORITY) && own != null && own.equals(SignDigest.of(this, HOME_PKG));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** the one clock of the questions: a new question clears it */
    private static final Object TRUST_TIMES = new Object();

    /** after an answer: asked again before the yes ends (one short question every few minutes, and none on a TV that said no); after none: a little later. The yes itself ends on time */
    private void trustLater(boolean said, int again) {
        long now = android.os.SystemClock.uptimeMillis(), left = trust.left(android.os.SystemClock.elapsedRealtime());
        main.removeCallbacksAndMessages(TRUST_TIMES);
        if (left > 0) main.postAtTime(this::trusted, TRUST_TIMES, now + left + 50);
        if (!said || left > 0) main.postAtTime(() -> { if (running == this) askTrust(said ? 0 : again + 1); }, TRUST_TIMES, now + (said ? TrustLease.RENEW_MS : TRUST_AGAIN_MS[Math.min(again, TRUST_AGAIN_MS.length - 1)]));
    }

    /** what the filter was last judged by changed: judged again */
    private void trusted() {
        boolean take = mayTake(), filter = mayFilter();
        if (take == toldTake && filter == toldFilter) return;
        toldTake = take;
        toldFilter = filter;
        if (take) Log.i("UrTVWatch", "our home may be the home");
        else Log.i("UrTVWatch", "our home may not be the home watch and catch off");
        if (take && !filter) Log.i("UrTVWatch", "key filter rests until the next start");   // R-730: our home never says the one without the other
        filterKeys();
    }

    /** the home says its state changed: off at once, then asked */
    static void trustChanged() {
        ExtrasA11yService s = running;
        if (s != null) s.main.post(() -> { if (!s.watch.paused(System.currentTimeMillis())) s.starting = true; s.trust.off(); s.trusted(); s.askTrust(0); });   // R-621: the TV's home that comes before the answer is looked at again after it, as at our start (R-610)
    }

    /** a mouse or a gamepad connected or gone: the filter is judged again at once */
    private void watchPointers() {
        pointer = pointerNow();
        if (pointers != null) return;
        pointers = new android.hardware.input.InputManager.InputDeviceListener() {
            private void look() { boolean p = pointerNow(); if (p != pointer) { pointer = p; filterKeys(); } }
            @Override public void onInputDeviceAdded(int id) { look(); }
            @Override public void onInputDeviceRemoved(int id) { look(); }
            @Override public void onInputDeviceChanged(int id) { look(); }
        };
        try { ((android.hardware.input.InputManager) getSystemService(Context.INPUT_SERVICE)).registerInputDeviceListener(pointers, main); }
        catch (RuntimeException e) { pointers = null; log("key filter pointers=failed"); }
    }

    /** not readable: as if one is connected (no filter) */
    private static boolean pointerNow() { try { return KeyButton.pointerOn(); } catch (RuntimeException e) { return true; } }

    private static final int[] SCREEN_ON_LOOKS = {500, 2000};
    private static final Object WAKE_LOOK = new Object();
    /** the stock home came while the screen was off: ours comes when it is on, if the stock one is still in front */
    private boolean owed;
    /**
     * 4.4 (R-610): the TV starts, its own home comes, and our home's word (may ours be the home?) is still on its way: half a second on a slow TV. The look was «off» then and nobody looked
     * again, so the TV stayed on its own home until the first Home press. {@code starting}: no word yet since we started; {@code early}: its home came meanwhile and is still in front
     */
    private boolean starting, early;
    /** R-1945: ours was to be brought over the TV's home, and that home is still in front as far as we were told (HomeWatch.missed) */
    private static boolean missed, installed;   // kept when Android binds us anew; installed: our home was replaced since
    private static long missedAt, missedWall, unboundAt;

    /** the screen is on (a screensaver counts): our home is never brought to the front of a TV that sleeps, some wake up for it */
    private boolean screenOn() {
        try {
            android.os.PowerManager p = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return p == null || p.isInteractive();
        } catch (RuntimeException e) {
            return true;
        }
    }

    private void lookFront(int wake) {
        if (running != this || !pinWatch.still(wake) || !screenOn()) return;
        if (owed && mayTake() && lastPkg != null && stockPackages.contains(lastPkg)) bringOurs(21);
        owed = false;
        if (!pinWatch.on()) return;
        final String before = lastPkg;   // what was in front before, when Android does not say
        final int visit = pinWatch.visit();
        LOOKS.execute(() -> {   // a slow app in front answers late: never waited for on the main thread, where the keys come
            String pkg = before;
            try {
                AccessibilityNodeInfo root = getRootInActiveWindow();   // its package only
                String top = root == null || root.getPackageName() == null ? null : root.getPackageName().toString();
                if (top != null && !over(top)) pkg = top;   // the keyboard over a locked app: the app under it is asked about (closing the keyboard may give no window event)
            } catch (RuntimeException ignored) { }
            final String seen = pkg;
            main.post(() -> { if (pinWatch.still(wake) && pinWatch.visit() == visit) inFront(seen); });   // a later wake, or an app that came meanwhile, knows better
        });
    }

    /** the app the look after a wake found */
    private void inFront(String pkg) {
        if (running != this || !screenOn()) return;
        if (pkg == null || over(pkg) || pkg.equals(HOME_PKG) || pkg.equals(getPackageName())) return;
        if (pinWatch.window(pkg) == PinWatch.ASK) askPin(pkg);
    }

    /** «أزرار الريموت»: the home's choices ("youtube=PKG,netflix=,…"), kept and applied (the filter on or off) */
    static void keyApps(Context c, String line) {
        java.util.Map<String, String> m = KeyApps.parse(line);
        c.getSharedPreferences("extras", MODE_PRIVATE).edit().putString(ExtrasWords.KEY_APPS, KeyApps.line(m)).apply();
        ExtrasA11yService s = running;
        if (s == null) return;
        s.keyChoices = m;
        s.main.post(s::filterKeys);
    }
    @Override public boolean onUnbind(Intent i) {
        running = null;
        if (unlock != null) { try { unregisterReceiver(unlock); } catch (RuntimeException ignored) { } unlock = null; }
        main.removeCallbacksAndMessages(WAKE_LOOK);
        main.removeCallbacksAndMessages(BROUGHT_LOOK);
        if (imeChanged != null) { try { getContentResolver().unregisterContentObserver(imeChanged); } catch (RuntimeException ignored) { } imeChanged = null; }
        if (changes != null) { try { unregisterReceiver(changes); } catch (RuntimeException ignored) { } changes = null; }
        if (pointers != null) { try { ((android.hardware.input.InputManager) getSystemService(Context.INPUT_SERVICE)).unregisterInputDeviceListener(pointers); } catch (RuntimeException ignored) { } pointers = null; }
        unboundAt = android.os.SystemClock.elapsedRealtime();   // R-1945
        if (replaced != null) { try { unregisterReceiver(replaced); } catch (RuntimeException ignored) { } replaced = null; }
        return super.onUnbind(i);
    }

    /**
     * 4.4 beta 2 (the tester, build 525: after an update of our home the FIRST Home press opened the stock home; after UrTV ran once, 3 of 3 ours): the
     * key catch is judged when our home's window comes and goes, and while our package was being replaced Android's HOME was not ours for a moment, so
     * the catch went off and nothing judged it again until our home came to the front. Now our home's install (ADDED or REPLACED of sa.urtv.home)
     * lets the watch's pause go and judges the catch again, a moment later (the install's own windows first). Fixed words in the log only.
     */
    private android.content.BroadcastReceiver replaced;

    private void watchReplaced() {
        if (replaced != null) return;
        replaced = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                android.net.Uri d = i == null ? null : i.getData();
                if (d == null || !HOME_PKG.equals(d.getSchemeSpecificPart())) return;
                Log.i("UrTVWatch", "home installed again catch judged again");
                if (watch.leftAlone(System.currentTimeMillis())) missed = false;   // before the pause is let go
                installed = missed;
                watch.reset();
                main.removeCallbacks(afterInstall);
                main.postDelayed(afterInstall, REARM_MS);
                main.postDelayed(afterInstall, 3 * REARM_MS);
                if (olderYes) { starting = true; olderOver(); trusted(); }   // the new home may know the question; R-668: the TV's home that comes before its answer is looked at again after it
                main.removeCallbacks(rearm);
                main.postDelayed(rearm, REARM_MS);
                main.postDelayed(ExtrasA11yService.this::askChoices, REARM_MS);   // 4.4: the new home may know more than the one before it (the taught buttons, the locks)
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        f.addDataSchemeSpecificPart(HOME_PKG, android.os.PatternMatcher.PATTERN_LITERAL);
        try { registerReceiver(replaced, f); } catch (RuntimeException e) { replaced = null; Log.i("UrTVWatch", "home install watch failed"); }
    }

    /** after our home's install: the windows of the install have come and gone */
    static final long REARM_MS = 1_500;
    /** R-1945: how long a bringing that went to a home being installed may be made good */
    private static final long MISSED_MS = 60_000;
    /**
     * R-1945 (the owner's TV, build 797 by adb): the TV's home came while ours was being installed, the two bringings went to a home that was not there, and it stayed in front. Once more when the
     * install is over: after a moment, when our home's word comes, and when Android binds us anew in the middle of it. Only while the TV's home is really the one in front.
     */
    private final Runnable afterInstall = this::comeAgain;

    /** unbound longer than this, and a page the person opened meanwhile may be the one in front: then nothing is made good */
    private static final long GAP_MS = 20_000;

    /** bound anew: an install that ended while nobody listened is read from Android's own record of our home */
    private void boundAgain() {
        if (!missed) return;
        if (unboundAt > 0 && android.os.SystemClock.elapsedRealtime() - unboundAt > GAP_MS) { missed = false; return; }
        try { if (getPackageManager().getPackageInfo(HOME_PKG, 0).lastUpdateTime > missedWall) installed = true; } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) { }   // not there yet: its install tells us
        main.removeCallbacks(afterInstall);
        main.postDelayed(afterInstall, REARM_MS);
    }

    private boolean mayComeAgain() {
        return running == this && missed && installed && android.os.SystemClock.elapsedRealtime() - missedAt < MISSED_MS && !watch.leftAlone(System.currentTimeMillis())
            && mayTake() && watchOn(this) && (wanted(this) || oursChosen()) && screenOn();
    }

    private void comeAgain() {
        if (!mayComeAgain()) return;
        LOOKS.execute(() -> {
            String top = null;
            try {
                AccessibilityNodeInfo root = getRootInActiveWindow();   // its package only
                if (root != null && root.getPackageName() != null) top = root.getPackageName().toString();
            } catch (RuntimeException ignored) { }
            final String seen = top;
            main.post(() -> {
                if (mayComeAgain() && seen != null && stockPackages.contains(seen) && bringOurs(27)) lookLater();   // not readable: nothing is brought, the next look may know
            });
        });
    }

    private final Runnable rearm = () -> { askTrust(0); filterKeys(); refreshRole(); };

    /** beta 2: our home's answer to «do you hold the HOME role» (ExtrasWords.ROLE_*), asked off the main thread; null until it answered */
    private volatile String roleAnswer;
    private volatile long roleAskedAt;
    private final java.util.concurrent.atomic.AtomicBoolean roleAsking = new java.util.concurrent.atomic.AtomicBoolean();
    static final long ROLE_REASK_MS = 2_000;
    static final String ROLE_SEEN = "role_seen";

    /** asks our home on a thread of its own; a changed answer judges the catch again on the main thread */
    private void refreshRole() {
        if (!roleAsking.compareAndSet(false, true)) return;
        roleAskedAt = android.os.SystemClock.uptimeMillis();
        try {
            new Thread(() -> {
                try {
                    Bundle b = askHome(this, ExtrasWords.HOME_ROLE, null, null);
                    String r = b == null ? null : b.getString(ExtrasWords.RESULT);
                    if (r == null) return;   // an older home, or no answer: the last answer stays
                    boolean changed = !r.equals(roleAnswer);
                    roleAnswer = r;
                    getSharedPreferences("extras", MODE_PRIVATE).edit().putString(ROLE_SEEN, r).apply();   // kept for the next connect (an update of this add-on)
                    if (!changed) return;
                    if (ExtrasWords.ROLE_OURS.equals(r)) Log.i("UrTVWatch", "role ours");
                    else Log.i("UrTVWatch", "role not ours");
                    main.post(this::filterKeys);
                } finally {
                    roleAsking.set(false);
                }
            }, "extras-role").start();
        } catch (RuntimeException e) {
            roleAsking.set(false);
        }
    }
    @Override public void onInterrupt() { }

    static boolean enabled() { return running != null; }

    // ---------------------------------------------------------------- the window in front: our home or not, and the Home-button watch

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        if (running != this) return;   // R-500: a locked boot, not started yet (nothing read before the unlock)
        String pkg = e.getPackageName().toString(), cls = e.getClassName() == null ? null : e.getClassName().toString();
        if (system(pkg)) return;   // a volume bar or a system dialog over the app: the app in front did not change
        try {   // R-730: as onKeyEvent: anything unexpected ends with this window, never with the service
            boolean keyboard = pinWatch.on() && keyboard(pkg);
            if (guess && !keyboard) { guess = false; if (android.os.SystemClock.elapsedRealtime() >= TV_START_MS) toldOurs = false; }   // R-1038: hours on HDMI with no window told: then nothing is taken for ours
            boolean wasEarly = early, wasMissed = missed, same = pkg.equals(lastPkg);
            if (!keyboard) { lastPkg = pkg; early = missed = false; toldOurs = HomeWatch.toldOurs(toldOurs, pkg, cls, HOME_PKG, SAVER_PKG, stockPackages); }
            String before = prevPkg;   // 4.4 R2g: the app in front before this window (kept in memory only, never logged)
            if (!stockPackages.contains(pkg)) prevPkg = pkg;
            long t = System.currentTimeMillis();
            if (!pkg.equals(HOME_PKG) && !stockPackages.contains(pkg) && HomeWatch.bringAgain(pkg, pressedOver, broughtAt, broughtAgain, t)) {
                broughtAgain = true;   // the app Home was pressed over put its own screen back right after our bring (YouTube): ours once more, once
                if (mayTake()) bringOurs(22);
                return;
            }
            if (cls != null && !cls.startsWith("android.") && HomeWatch.ours(pkg, cls, HOME_PKG, SAVER_PKG)) lookLater();   // R-705
            else if (toldOurs && stockPackages.contains(pkg) && !main.hasMessages(0, BROUGHT_LOOK)) lookLater();   // R-711: a window of the TV's home without a name, long after ours came: the one with the name may be lost
            boolean front = pkg.equals(HOME_PKG);
            if (front && cls != null && cls.equals(HOME_PKG + ".MainActivity")) pinWatch.ended(pinWatch.unsure());   // it closed its session as it came up (MainActivity.onResume)
            if (pinWatch.on() && !pkg.equals(getPackageName())) {   // 4.4: no PIN or no locked app: nothing here
                if (front) pinWatch.home();
                else if (!keyboard && pinWatch.window(pkg) == PinWatch.ASK) askPin(pkg);
            }
            boolean keys = SettingsKey.homeScreen(front, cls, HOME_PKG, homeFront, homeKeys), turned = keys != homeKeys && front == homeFront;   // #87
            homeKeys = keys;
            if (front != homeFront) {
                homeFront = front;
                came = front;
                if (android.os.SystemClock.uptimeMillis() - trustAt > TRUST_OLD_MS) askTrust(0);
                if (!front) keyApps.leftHome(android.os.SystemClock.uptimeMillis(), KeyButton.burstMs());   // Xiaomi: the rest of the press our home answered
                filterKeys();
            }
            if (turned) {   // from the home's screen to another page of ours, or back
                if (!keys) keyApps.leftHome(android.os.SystemClock.uptimeMillis(), KeyButton.burstMs());
                filterKeys();
            }
            boolean screen = (HOME_PKG + ".MainActivity").equals(cls);   // R-731: the home's screen closes what a PIN had opened as it comes back, from another app or from another page of ours
            if (front && !screen && cls != null && cls.endsWith("Activity")) came = true;
            else if (came && screen) { came = false; askLock(); }
            if (!stockPackages.contains(pkg)) return;   // any other app's window: nothing read further, nothing logged
            if (!homeKeyFiltering() && homeKeyActive()) filterKeys();   // beta 2: the catch went off while ours was being installed; on again for the next press
            if (android.os.SystemClock.uptimeMillis() - roleAskedAt > ROLE_REASK_MS) refreshRole();   // beta 2: the role asked again (a thread), for the next press
            if (HomeWatch.answer(pkg, cls)) { watch.answering(System.currentTimeMillis()); Log.i("UrTVWatch", "a voice answer left"); return; }   // #92: ours over it would hide what the person asked for
            // 4.4 (step 86 B): every decision on a stock home's window is logged (the stock home's own class only), so a tester sees why. The watch
            // brings ours while the person's home is ours: Android's default (the role), or the setup's word (WANTED) when the TV took the role back
            boolean on = watchOn(this) && mayTake(), chosen = oursChosen(), wantedNow = wanted(this), homeScreen = HomeWatch.homeScreen(pkg, cls, stockHomes);
            long now = System.currentTimeMillis();
            boolean fight = before == null || before.equals(HOME_PKG);   // 4.4 R2g: the stock home over OUR home is a fight; over another app, the person's press
            boolean bring = homeScreen && watch.decide(on, pkg, cls, stockHomes, chosen || wantedNow, now, fight);
            if (trust.ranOut(android.os.SystemClock.elapsedRealtime())) starting = true;   // R-628: it came after a long sleep, before the screen's own word
            early = HomeWatch.early(wasEarly, starting && !bring && !watch.leftAlone(now), homeScreen, same, cls);   // R-1941
            missed = watch.missed(wasMissed, bring, homeScreen, same, cls, now);   // R-1945
            if (bring) { missedAt = android.os.SystemClock.elapsedRealtime(); missedWall = now; installed = false; }
            if (!homeScreen && on && (chosen || wantedNow) && !watch.paused(now) && HomeWatch.bringAgain(pkg, pkg, broughtAt, broughtAgain, now)) {
                broughtAgain = true;   // R-616: the stock home's own notice, put over ours right after our bring (Android TV Home's first-days dialogs): nobody asked for it; once
                if (bringOurs(22)) return;
            }
            watchLog(fight ? 23 : 24);
            // fixed words only (the log never names a package or a class): which rule matched, then the decision
            watchLog(stockHomes.contains(pkg + "/" + cls) ? 6 : homeScreen ? 7 : HomeWatch.nameless(cls) ? 26 : 8);
            watchLog(chosen ? (wantedNow ? 9 : 10) : (wantedNow ? 11 : 12));
            watchLog(bring ? 13 : !homeScreen ? 14 : !on ? 15 : !(chosen || wantedNow) ? 16 : watch.paused(now) ? 17 : 18);
            if (bring && bringOurs(21)) {
                broughtAt = System.currentTimeMillis();
                broughtAgain = false;
                pressedOver = before != null && !before.equals(HOME_PKG) ? before : null;
                lookLater();
            }
        } catch (RuntimeException x) {
            Log.w("UrTVWatch", "window event error " + x.getClass().getName());   // the class only: a message may name an app
        }
    }

    private static final Object BROUGHT_LOOK = new Object();
    /**
     * R-705: as far as we were told ours is in front ({@link HomeWatch#toldOurs}). R-1038: at the TV's own start that is where ours belongs: when its own home came up before we could listen, all
     * we may be told is a window of it without a name, and that starts the looks (R-711). Not on a Google TV: it may ask «who is watching» there (a parent's gate too), and that page's name may be
     * the one that was lost.
     */
    private boolean toldOurs;
    /** toldOurs is only what we took for granted at the TV's start: the first window we are told of, if it comes soon enough, makes it count */
    private boolean guess;
    /** we are started this soon after the TV: its own start brought us */
    private static final long TV_START_MS = 180_000;
    private static final String GOOGLE_TV_HOME = "com.google.android.apps.tv.launcherx";

    /** R-702, R-705: ours came to the front, by us or by Android: is it still there a moment later? */
    private void lookLater() {
        if (stockPackages.isEmpty()) return;
        long up = android.os.SystemClock.uptimeMillis();
        main.removeCallbacksAndMessages(BROUGHT_LOOK);
        for (int ms : HomeWatch.LOOKS_MS) main.postAtTime(() -> lookBrought(null), BROUGHT_LOOK, up + ms);
    }

    /** R-702: is the TV's own home in front though as far as we were told ours is? Ours again. Only the package of the window in front is read. Seen twice, {@link HomeWatch#SURE_MS} apart: the word of a window the person just opened is that late */
    private void lookBrought(final String before) {
        if (running != this || !toldOurs || !watchOn(this) || !mayTake() || !screenOn()) return;
        LOOKS.execute(() -> {
            String top = null;
            try {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root != null && root.getPackageName() != null) top = root.getPackageName().toString();
            } catch (RuntimeException ignored) { }
            if (before != null && before.equals(top)) {   // R-711: about to bring ours: with our home still resumed under it, it is a list of sources or a quick menu of the TV's home, opened on purpose
                Bundle b = askHome(this, ExtrasWords.HOME_FRONT, null, null);
                if (b != null && b.getBoolean(ExtrasWords.RESULT)) return;
            }
            final String seen = top;
            main.post(() -> {
                if (running != this || !watch.untold(watchOn(this) && mayTake(), oursChosen() || wanted(this), toldOurs, seen, stockPackages, System.currentTimeMillis())) return;
                if (seen.equals(before)) { if (watch.lookBring(System.currentTimeMillis())) bringOurs(25); else toldOurs = false; }
                else if (before == null) main.postAtTime(() -> lookBrought(seen), BROUGHT_LOOK, android.os.SystemClock.uptimeMillis() + HomeWatch.SURE_MS);
            });
        });
    }

    /** the TV's keyboard over an app is not another app: typing in a search is not a new visit (PinWatch) */
    private boolean keyboard(String pkg) { return pkg.equals(imePkg); }

    private static boolean system(String pkg) { return pkg.equals("com.android.systemui") || pkg.equals("android"); }

    /** a window that lies over the app in front without being another app */
    private boolean over(String pkg) { return system(pkg) || keyboard(pkg); }

    /** the keyboard's package, read when we start and when the person picks another: never while a window or a key waits */
    private volatile String imePkg;
    private android.database.ContentObserver imeChanged;

    private void readIme() {
        LOOKS.execute(() -> {
            try {
                String ime = android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
                int cut = ime == null ? -1 : ime.indexOf('/');
                imePkg = cut > 0 ? ime.substring(0, cut) : null;
            } catch (RuntimeException ignored) { }
        });
    }

    private void watchIme() {
        readIme();
        if (imeChanged != null) return;
        imeChanged = new android.database.ContentObserver(main) {
            @Override public void onChange(boolean self) { readIme(); }
        };
        try {
            getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(android.provider.Settings.Secure.DEFAULT_INPUT_METHOD), false, imeChanged);
        } catch (RuntimeException e) { imeChanged = null; }
    }

    /** 4.4: a locked app is in front: the home says (on a thread) whether its PIN was just given; if not, the home comes and asks it (PinWatch decides) */
    private void askPin(final String pkg) {
        final int end = pinWatch.unsure();   // the session's end the home has not confirmed: asked for again before the question
        final int visit = pinWatch.visit();   // an answer that comes in a later visit of the same app is not for it
        PINS.execute(() -> {
            final boolean yes = end != 0 && sessionEnded();
            Bundle b = askHome(this, ExtrasWords.KEY_APP_CHECK, pkg, null);
            final Boolean needs = b == null || !b.containsKey(ExtrasWords.NEEDS_PIN) ? null : b.getBoolean(ExtrasWords.NEEDS_PIN);
            main.post(() -> { if (yes) pinWatch.ended(end); pinAnswer(pkg, visit, needs); });
        });
    }

    /** one thread: a session's end is always before the next question */
    private static final java.util.concurrent.ExecutorService PINS = java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "extras-pin"));

    private void pinAnswer(final String pkg, final int visit, Boolean needs) {
        if (running != this || !screenOn()) return;   // it is looked at again when the screen comes on
        int d = pinWatch.answer(pkg, visit, needs, android.os.SystemClock.elapsedRealtime());
        if (d == PinWatch.NO_ANSWER) log("pin watch=noanswer");   // fail safe: the app stays
        else if (d == PinWatch.STUCK) log("pin watch=stuck");
        else if (d == PinWatch.WAIT || d == PinWatch.BRING) {
            if (d == PinWatch.WAIT) log("pin watch=wait");
            else {
                try {
                    startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".MainActivity").putExtra(ExtrasWords.EXTRA_KEY_APP, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    log("pin watch=ask");
                } catch (RuntimeException e) {
                    log("pin watch=failed");
                }
            }
            main.postDelayed(() -> { if (running == this && pinWatch.again(pkg, visit) == PinWatch.ASK) askPin(pkg); }, d == PinWatch.WAIT ? PinWatch.WAIT_MS : PinWatch.RECHECK_MS);
        }
    }

    /** our home in front; {@code said}: the watchLog line on success */
    private boolean bringOurs(int said) {
        if (!screenOn()) { owed = true; Log.i("UrTVWatch", "screen off left"); return false; }
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(new ComponentName(HOME_PKG, HOME_PKG + ".MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            watchLog(said);
            return true;
        } catch (RuntimeException ex) {
            Log.i("UrTVWatch", "home=failed");
            return false;
        }
    }

    /**
     * 4.4 (step 86 B): the watch's decisions for the tester, in fixed words only (never a package or a class name of any window): `logcat -s UrTVWatch`.
     */
    private static void watchLog(int what) {
        switch (what) {
            case 1: Log.i("UrTVWatch", "service on watch on wanted yes"); break;
            case 2: Log.i("UrTVWatch", "service on watch on wanted no"); break;
            case 3: Log.i("UrTVWatch", "service on watch off"); break;
            case 4: Log.i("UrTVWatch", "stock home none"); break;
            case 5: Log.i("UrTVWatch", "stock home found"); break;
            case 6: Log.i("UrTVWatch", "stock window its home activity"); break;
            case 7: Log.i("UrTVWatch", "stock window a home activity by name"); break;
            case 8: Log.i("UrTVWatch", "stock window another screen"); break;
            case 9: Log.i("UrTVWatch", "role ours wanted yes"); break;
            case 10: Log.i("UrTVWatch", "role ours wanted no"); break;
            case 11: Log.i("UrTVWatch", "role stock wanted yes"); break;
            case 12: Log.i("UrTVWatch", "role stock wanted no"); break;
            case 13: Log.i("UrTVWatch", "decision bring ours"); break;
            case 14: Log.i("UrTVWatch", "decision not its home screen"); break;
            case 15: Log.i("UrTVWatch", "decision watch off"); break;
            case 16: Log.i("UrTVWatch", "decision ours not chosen"); break;
            case 17: Log.i("UrTVWatch", "decision paused"); break;
            case 18: Log.i("UrTVWatch", "decision left"); break;
            case 19: Log.i("UrTVWatch", "wanted=yes"); break;
            case 21: Log.i("UrTVWatch", "home=brought"); break;
            case 22: Log.i("UrTVWatch", "the app came back after our bring brought again"); break;
            case 23: Log.i("UrTVWatch", "came over ours counted"); break;
            case 25: Log.i("UrTVWatch", "stock home found by a look brought again"); break;
            case 26: Log.i("UrTVWatch", "stock window without a name"); break;
            case 27: Log.i("UrTVWatch", "home installed brought once more"); break;
            case 24: Log.i("UrTVWatch", "came over an app a press not counted"); break;
            default: Log.i("UrTVWatch", "wanted=no"); break;
        }
    }

    // ---------------------------------------------------------------- 4.4 R3: the Home key caught here (on by default on a Google TV from build 413's T9)

    /**
     * 4.4 (build 413, T9 with the owner's real remote: 3 of 3 presses caught, long press and Home in a YouTube video too, Google TV never started, the
     * Settings and Assistant keys untouched): ON by default on a TV whose stock home is Google TV's (launcherx), off elsewhere; the person's switch
     * («زر الرئيسية يفتح تلفزيونك مباشرة», or the home's DockReceiver HOME_KEY over adb) wins once set. While on, the Home key's events are ours only
     * when the person's home is ours (homeKeyActive): its release opens our home and the TV's own Home never sees it. The window watch stays as the
     * fallback for remotes and TVs whose Home never reaches the filter (adb's own key presses never do).
     */
    static boolean homeKey(Context c) {
        SharedPreferences sp = c.getSharedPreferences("extras", MODE_PRIVATE);
        if (sp.contains(ExtrasWords.HOME_KEY)) return sp.getBoolean(ExtrasWords.HOME_KEY, false);
        return installed(c, "com.google.android.apps.tv.launcherx");
    }

    /** the catch acts: on, and the person's home is ours (the setup's word, or Android's default home); never over a home the person kept */
    private boolean homeKeyActive() { return mayTake() && homeKey(this) && KeyButton.homeCatchSafe() && (wanted(this) || oursChosen()); }   // beta 3: never on Xiaomi (its remote's app buttons and volume) but its Google TVs of RemoteButtons.XIAOMI_GTV_HOME_CATCH (R-405); kept on a TCL

    /** whether Android sends us the keys now (the catch can act) */
    private boolean homeKeyFiltering() {
        AccessibilityServiceInfo info = getServiceInfo();
        return info != null && (info.flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0;
    }

    static void setHomeKey(Context c, boolean on) {
        c.getSharedPreferences("extras", MODE_PRIVATE).edit().putBoolean(ExtrasWords.HOME_KEY, on).apply();
        if (on) Log.i("UrTVWatch", "home key catch on");
        else Log.i("UrTVWatch", "home key catch off");
        ExtrasA11yService s = running;
        if (s != null) s.main.post(s::filterKeys);
    }

    /**
     * 4.4 (R-408): «فلتر أزرار الريموت», on by default. A third-party key remapper (an accessibility service that filters keys too) stopped working with ours on:
     * Android hands a key to the filtering services in turn, and the one that keeps a key (our Home catch, the Settings key, a remote button) leaves the other
     * nothing. Off: this service never asks for the remote's keys (KeyFilterSwitch); the Home window watch, the sleep timer and the phone's remote stay.
     */
    static boolean keyFilter(Context c) { return c.getSharedPreferences("extras", MODE_PRIVATE).getBoolean(ExtrasWords.KEY_FILTER, true); }

    static void setKeyFilter(Context c, boolean on) {
        c.getSharedPreferences("extras", MODE_PRIVATE).edit().putBoolean(ExtrasWords.KEY_FILTER, on).apply();
        if (on) Log.i("UrTVWatch", "key filter on");
        else Log.i("UrTVWatch", "key filter off");
        ExtrasA11yService s = running;
        if (s != null) s.main.post(s::filterKeys);
    }

    private boolean homeKeyCaught(KeyEvent e) {
        homeKeyTaken = true;
        if (e.getAction() != KeyEvent.ACTION_UP) return true;
        if (!screenOn()) { Log.i("UrTVWatch", "home key caught screen off"); return true; }
        if (e.isCanceled()) { Log.i("UrTVWatch", "home key caught cancelled"); return true; }   // the TV took the press back: not a press
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(new ComponentName(HOME_PKG, HOME_PKG + ".MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            Log.i("UrTVWatch", "home key caught ours opened");
        } catch (RuntimeException ex) {
            Log.i("UrTVWatch", "home key caught failed");
        }
        return true;
    }

    /** 4.4: the setup's word that the person's home is ours (WANTED from the home); off by «تراجع» (UNWANTED) */
    static boolean wanted(Context c) { return c.getSharedPreferences("extras", MODE_PRIVATE).getBoolean(ExtrasWords.WANTED, false); }

    static void setWanted(Context c, boolean on) {
        c.getSharedPreferences("extras", MODE_PRIVATE).edit().putBoolean(ExtrasWords.WANTED, on).apply();
        watchLog(on ? 19 : 20);
        ExtrasA11yService s = running;
        if (s != null) s.main.post(s::filterKeys);   // the Home key catch follows the person's home
    }

    /**
     * the watch's switch: the person's own word (WATCH on / off) first; without one it is on where the stock home is Google TV's, and (4.4) wherever the setup made ours the person's
     * home: «Android TV Home» (tvlauncher), the home of most cheap TVs, keeps the Home key too, and there nothing brought ours back (seven fake TVs, 23 Dec 2026)
     */
    static boolean watchOn(Context c) {
        SharedPreferences sp = c.getSharedPreferences("extras", MODE_PRIVATE);
        if (sp.contains("watch")) return sp.getBoolean("watch", false);
        return installed(c, "com.google.android.apps.tv.launcherx") || wanted(c);
    }

    /** R-629: the person opens the TV's own home from our crash page: the watch leaves it there (HomeWatch.aside) */
    static void standAside() { ExtrasA11yService s = running; if (s != null) s.main.post(() -> { s.early = missed = s.toldOurs = false; s.watch.aside(System.currentTimeMillis()); }); }

    static void setWatch(Context c, boolean on) { c.getSharedPreferences("extras", MODE_PRIVATE).edit().putBoolean("watch", on).apply(); }

    private boolean oursChosen() {
        try {
            ResolveInfo ri = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            return HomeWatch.oursChosen(ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName, roleAnswer, HOME_PKG);
        } catch (RuntimeException e) {
            return ExtrasWords.ROLE_OURS.equals(roleAnswer);
        }
    }

    /** the stock homes' HOME activities, "package/class" (not ours, not the setup wizard, not a settings app's fallback) */
    private static Set<String> stockHomeActivities(Context c) {
        Set<String> out = new HashSet<>();
        try {
            List<String> pkgs = new ArrayList<>();
            for (ResolveInfo ri : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
                if (ri.activityInfo == null) continue;
                pkgs.add(ri.activityInfo.packageName);
                if (SettingsKey.stockHomeOn(java.util.Collections.singletonList(ri.activityInfo.packageName), HOME_PKG)) {
                    out.add(ri.activityInfo.packageName + "/" + ri.activityInfo.name);
                    // 4.4: HOME often answers through an activity-alias; the window that comes to the front is named by the real activity
                    if (ri.activityInfo.targetActivity != null) out.add(ri.activityInfo.packageName + "/" + ri.activityInfo.targetActivity);
                }
            }
        } catch (RuntimeException ignored) { }
        return out;
    }

    private static boolean stockHomeOn(Context c) { return !stockHomeActivities(c).isEmpty(); }

    /** R-407: a weak TV whose stock home was turned off (filterKeys) */
    private volatile boolean stockOff;

    /** R-407: some stock home is installed but off (the HOME answerers with the disabled ones, against the enabled ones) */
    private static boolean stockHomeOff(Context c) {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            PackageManager pm = c.getPackageManager();
            List<String> all = new ArrayList<>();
            Set<String> enabled = new HashSet<>();
            for (ResolveInfo ri : pm.queryIntentActivities(home, 0)) if (ri.activityInfo != null) enabled.add(ri.activityInfo.packageName);
            for (ResolveInfo ri : pm.queryIntentActivities(home, PackageManager.MATCH_DISABLED_COMPONENTS)) if (ri.activityInfo != null) all.add(ri.activityInfo.packageName);
            return SettingsKey.stockHomeOff(all, enabled, HOME_PKG);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean installed(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    // ---------------------------------------------------------------- R-730: a frozen add-on ends itself (StuckWatch)

    /** we want the remote's keys: Android asks our main thread about each one */
    private volatile boolean filtering;
    private final java.util.concurrent.atomic.AtomicBoolean watching = new java.util.concurrent.atomic.AtomicBoolean();
    /** the times this process ended itself, with the number of the TV's start (StuckWatch.ended) */
    static final String ENDS = "stuck_ends";
    static final long WRITE_MS = 2_000;

    private boolean keysWait() { return running == this && filtering && awake; }

    /** one thread, only while keys go through us: it ends by itself at its next tick */
    private void watchMain(boolean on) {
        filtering = on;
        if (keysWait() && watching.compareAndSet(false, true)) new Thread(this::mainWatched, "extras-stuck").start();
    }

    private void mainWatched() {
        final StuckWatch w = new StuckWatch();
        long last = android.os.SystemClock.uptimeMillis();
        while (true) {
            android.os.SystemClock.sleep(StuckWatch.TICK_MS);
            if (!keysWait()) {
                watching.set(false);
                if (!keysWait() || !watching.compareAndSet(false, true)) return;   // the filter came back in between: this thread goes on, or a new one does
            }
            long now = android.os.SystemClock.uptimeMillis();
            int d = w.tick(now - last);
            last = now;
            if (d == StuckWatch.ASK) main.post(w::answered);
            else if (d == StuckWatch.END) endStuck(w);
        }
    }

    /** the end is written down first; Android binds an enabled accessibility service again by itself */
    private void endStuck(StuckWatch w) {
        Log.w("UrTVWatch", StuckWatch.line(main.getLooper().getThread().getStackTrace()));
        if (sa.urtv.home.pair.PairHost.busy()) return;   // R-748: a setup's commands go through this process: cut in the middle they leave it half done. Looked at again in a few seconds
        Boolean written = inTime(() -> {   // the main thread may hang on the storage itself: not waited for without end
            SharedPreferences sp = getSharedPreferences("extras", MODE_PRIVATE);
            return sp.edit().putString(ENDS, StuckWatch.ended(sp.getString(ENDS, ""), bootCount(), android.os.SystemClock.elapsedRealtime())).commit();
        }, WRITE_MS);
        if (w.silent() && StuckWatch.mayEnd(Boolean.TRUE.equals(written), android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()))
            android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** three ends in ten minutes: no key filter in the rest of this start of the TV. Off the main thread */
    private boolean rests() {
        try { return StuckWatch.rests(getSharedPreferences("extras", MODE_PRIVATE).getString(ENDS, ""), bootCount(), android.os.SystemClock.elapsedRealtime()); }
        catch (RuntimeException e) { return false; }
    }

    /** Android's own number of this start of the TV; -1: it does not say */
    private long bootCount() {
        try { return android.provider.Settings.Global.getInt(getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, -1); }
        catch (RuntimeException e) { return -1; }
    }

    /** asked on a thread of its own and waited for at most {@code ms}, never on the main thread; null: not in time, or it failed */
    private static <T> T inTime(java.util.concurrent.Callable<T> ask, long ms) {
        java.util.concurrent.FutureTask<T> t = new java.util.concurrent.FutureTask<>(ask);
        new Thread(t, "extras-intime").start();
        try { return t.get(ms, java.util.concurrent.TimeUnit.MILLISECONDS); }
        catch (InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) { return null; }
    }

    // ---------------------------------------------------------------- the remote's Settings key outside our home (SettingsKey)

    private void filterKeys() {
        try {
            boolean front = homeKeys, lowRam = Ram.memory(this) == Ram.LOW;   // #87: another page of ours is as any other app here
            if (!front && !lowRam) stockHome = stockHomeOn(this);   // one package query, only when the home leaves (none on a weak TV: no filter there)
            if (!front && lowRam) { stockHome = stockHomeOn(this); stockOff = stockHomeOff(this); }   // R-407: a weak TV: one query when the home leaves, for the Settings key
            if (homeKeyLost == null) homeKeyLost = homeKeyLost(this);
            boolean want = Build.VERSION.SDK_INT >= SettingsKey.MIN_FILTER_SDK && (   // 4.3.6: no key filter at all below Android 9 (a Percee OTT box on 8.0 froze)
                SettingsKey.filterWanted(front, stockHome, lowRam, homeKeyLost, Build.VERSION.SDK_INT)
                || KeyApps.filterWanted(front, KeyApps.anyChosen(keyChoices), KeyButton.filterSafe())   // «أزرار الريموت»: only for a button given an app
                || KeyApps.globalWanted(KeyButton.TV, wanted(this) || oursChosen(), KeyButton.filterSafe())   // beta 3: a TCL's YouTube, Netflix, Prime buttons (R-406)
                || KeyApps.xiaomiGtvWanted(KeyButton.xiaomiGtv(), wanted(this) || oursChosen())   // R-406: a Xiaomi Google TV's YouTube button
                || TaughtKeys.filterWanted(KeyButton.taughtAllowed(), lowRam, homeFront, !taught.isEmpty(), teaching())   // 4.4 «علّم زر»: only for a taught button, or while one is being taught
                || SettingsKey.lowRamCatch(front, stockHome, lowRam, stockOff, Build.VERSION.SDK_INT)   // R-407: a weak TV whose stock home is off: its Settings key opens Android's settings
                || homeKeyActive());   // 4.4 R3: the Home key caught here (on by default on a Google TV, only while the person's home is ours; never on Xiaomi: homeKeyActive)
            want = want && KeyButton.mayFilter();   // 4.4: never, for any of these, on a TV that is not on the list (KeyFilterRule: cheap boxes whose remote died under a filter)
            want = want && mayFilter();   // 4.4: only where our home said so (askTrust)
            want = want && KeyFilterRule.now(awake, pointer, firmwareKeys);   // 4.4: not with the screen off, a mouse or gamepad, or a firmware that runs the buttons itself
            want = KeyFilterSwitch.want(keyFilter(this), want);   // R-408: the person turned our key filter off (a key remapper of theirs)
            AccessibilityServiceInfo info = getServiceInfo();
            if (info == null) return;
            boolean has = (info.flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0;
            watchMain(want);   // R-730
            if (has == want) return;
            if (has && held.held(android.os.SystemClock.uptimeMillis())) { main.postDelayed(this::filterKeys, HeldKey.LONGEST_MS); return; }   // the UP of the press we took comes first
            info.flags = want ? info.flags | AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS : info.flags & ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
            if (want) log("settings key=watch"); else log("settings key=off");
        } catch (RuntimeException e) {
            log("settings key=failed");
        }
    }

    static boolean homeKeyLost(Context c) {
        try {
            if (!SettingsKey.homeKeyLostApplies(Build.VERSION.SDK_INT, c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK))) return false;   // 4.3.6: only an Android TV of 11 or newer (the panel action is Android 11's)
            return c.getPackageManager().queryIntentActivities(new Intent(SettingsKey.NOTIFICATION_PANEL_ACTION), 0).isEmpty();
        }
        catch (RuntimeException e) { return false; }
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        try {   // 4.3.6: never throws into Android's key dispatch; anything unexpected gives the key back untouched
            if (running != this) return false;   // R-500: a locked boot, not started yet: the key goes on untouched (our settings are not readable yet)
            long now = android.os.SystemClock.uptimeMillis();
            boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
            if (held.ours(e.getKeyCode(), down && e.getRepeatCount() == 0, now)) {
                if (held.home(e.getKeyCode())) homeKeyCaught(e); else keyEvent(e);
                if (!down && held.up(e.getKeyCode())) main.post(this::filterKeys);
                return true;
            }
            if (!KeyButton.mayFilter()) return false;   // not a TV on the list: no key is ours
            if (!mayFilter() || !KeyFilterRule.now(awake, pointer, firmwareKeys)) return false;   // a key that came while the filter was being dropped
            if (!keyFilter(this)) return false;   // R-408: off, every key goes on untouched (a key that came while the switch turned)
            homeKeyTaken = false;
            boolean took = keyEvent(e);
            if (down) held.down(e.getKeyCode(), took, homeKeyTaken, now);
            return took;
        } catch (Throwable t) {
            log("settings key=error");   // one fixed word: never the key or the exception's text
            return false;
        }
    }

    private final HeldKey held = new HeldKey();
    /** the last key was taken by the Home catch */
    private boolean homeKeyTaken;

    private boolean keyEvent(KeyEvent e) {
        if (VoiceKeys.is(e.getKeyCode())) return false;   // 4.4 (R-404): the voice / search key goes back at once, untouched (never the Home catch, an app button or the Settings key)
        if (teachKey(e)) return true;   // 4.4 «علّم زر»: the press being taught
        if (e.getKeyCode() == KeyEvent.KEYCODE_HOME && homeKeyActive()) return homeKeyCaught(e);   // 4.4 R3: on by default on a Google TV, the person's home ours
        if (e.getKeyCode() != KeyEvent.KEYCODE_HOME && RemoteButtons.homeKey(e.getKeyCode(), Build.MANUFACTURER, Build.BRAND) && homeKeyActive()) return homeKeyCaught(e);   // R-504: a Xiaomi remote's Home sends ALL_APPS
        if (appKey(e)) return true;   // «أزرار الريموت»: a button the owner gave an app; every other key goes on below, untouched
        if (taughtKey(e)) return true;   // 4.4 «علّم زر»: before the Settings key, which a person may teach too
        Boolean lost = homeKeyLost;
        int d = settingsKey.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), homeKeys, stockHome, lost != null && lost);
        if (d == SettingsKey.PASS) return false;
        if (d == SettingsKey.TO_HOME) {   // the home's own key path (a short press the TV's settings, a long one ours)
            final Bundle b = new Bundle();
            b.putInt(ExtrasWords.CODE, e.getKeyCode()); b.putInt(ExtrasWords.ACTION, e.getAction()); b.putInt(ExtrasWords.REPEAT, e.getRepeatCount());
            b.putLong(ExtrasWords.DOWN_TIME, e.getDownTime()); b.putLong(ExtrasWords.EVENT_TIME, e.getEventTime()); b.putInt(ExtrasWords.SOURCE, e.getSource()); b.putInt(ExtrasWords.DEVICE, e.getDeviceId());   // the Settings key only (TO_HOME)
            final boolean first = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
            new Thread(() -> {
                if (!first || !noPin()) askHome(this, ExtrasWords.KEY, null, b);
                else if (inTime(() -> askHome(this, ExtrasWords.KEY, null, b), HOME_MS) == null) openTvSettings();   // R-731: our home was the last in front, and nobody answers there
            }, "extras-key").start();
            return true;
        }
        if (d == SettingsKey.OPEN_TV_SETTINGS) new Thread(this::openTvSettings, "extras-settings").start();
        return true;
    }

    // ---------------------------------------------------------------- «أزرار الريموت» over other apps (KeyApps)

    /** true: a button given an app that is on this TV, answered here (its press opens the app, its repeats and release are eaten); false: as before */
    private boolean appKey(KeyEvent e) {
        if (KeyButton.xiaomiGtv()) return xiaomiGtvKey(e);   // R-406: a Xiaomi Google TV: only its buttons' own apps (owner choices stay off on Xiaomi, R-310)
        if (!KeyButton.filterSafe()) return false;   // TCL's Android 11: never (the filter is not asked for there either)
        String id = KeyButton.of(e);
        if (id == null) return false;   // every other key: untouched, nothing read or kept
        String choice = keyChoices.get(id);
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        if (press && KeyApps.chosen(choice) && launchIntent(this, choice) == null) choice = "";   // #86: its app was removed: the button's own again, looked up below (asked once a press)
        boolean global = KeyApps.globalKey(KeyButton.TV, e.getKeyCode(), wanted(this) || oursChosen());   // #86: a chosen app too: our home never sees this key
        if (!KeyApps.chosen(choice)) {   // beta 3: a TCL's YouTube button is a global key no window gets while our home is the home: its own app from here (R-406: Netflix, Prime too)
            String own = KeyApps.globalOwn(KeyButton.TV, id, wanted(this) || oursChosen());
            if (own != null) { choice = own; global = true; }
        }
        if (press && KeyApps.chosen(choice) && launchIntent(this, choice) == null) {
            log("key app=noyoutube");   // the word kept (R-306): any button's own app missing   // said, never a silent nothing: the key goes on to the TV as before
            choice = "";
        }
        int k = keyApps.decide(id, e.getKeyCode(), e.getAction(), e.getRepeatCount(), e.getEventTime(), global ? false : homeKeys, choice, KeyButton.burstMs());   // global: our screen never sees it either
        if (k == KeyApps.OPEN) {
            final String pkg = keyApps.pkg;
            new Thread(() -> openKeyApp(pkg), "extras-key-app").start();
        }
        return k != KeyApps.PASS;
    }

    /**
     * R-406: a Xiaomi Google TV (RemoteButtons.XIAOMI_GTV_HOME_CATCH, whose Home catch keeps a key filter on): a button with an app of its own (YouTube) opens it while
     * our home is the person's, as on a TCL; every other key and button goes back untouched. Xiaomi's burst is one press (KeyButton.burstMs).
     */
    private boolean xiaomiGtvKey(KeyEvent e) {
        String id = KeyButton.of(e);
        if (id == null) return false;
        String own = KeyApps.xiaomiGtvOwn(KeyButton.TV, true, id, wanted(this) || oursChosen());
        if (own != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && launchIntent(this, own) == null) { log("key app=noyoutube"); own = ""; }
        int k = keyApps.decide(id, e.getKeyCode(), e.getAction(), e.getRepeatCount(), e.getEventTime(), false, own, KeyButton.burstMs());
        if (k == KeyApps.OPEN) {
            final String pkg = keyApps.pkg;
            new Thread(() -> openKeyApp(pkg), "extras-key-app").start();
        }
        return k != KeyApps.PASS;
    }

    /** a press we kept, on a thread: with our home in front the home answers it on its own key path (the adhan and its cards first), else {@code open} */
    private void pressed(KeyEvent e, String thread, final Runnable open) {
        final boolean front = homeFront;
        final Bundle b = codes(e);
        new Thread(() -> {
            if (front) {
                Bundle r = askHome(this, ExtrasWords.TAUGHT_PRESS, null, b);
                if (r != null && r.getBoolean(ExtrasWords.RESULT, false)) { log("taught key=home"); return; }
            }
            open.run();
        }, thread).start();
    }

    // ---------------------------------------------------------------- 4.4 «علّم زر» (TaughtKeys)

    /** R-630: what drops the filter for the moment lets it on now (filterKeys): our home's word, the screen, no mouse or gamepad, no firmware that runs the buttons */
    private boolean keysNow() { return mayFilter() && KeyFilterRule.now(awake, pointer, firmwareKeys); }

    /** a taught button could work over apps here, but not now: the teach screen says so instead of blaming the TV or the button */
    static boolean keysLater(Context c) { ExtrasA11yService s = running; return s != null && KeyButton.taughtAllowed() && keyFilter(c) && !s.keysNow(); }

    private boolean teaching() { return teachUntil != 0 && android.os.SystemClock.uptimeMillis() < teachUntil; }

    /** the home's teach screen: listen for the next press (at most TEACH_MS), or stop; false: this TV gets no filter for it (at all, or now), the person's switch is off, or the service is */
    static boolean teach(Context c, boolean on) {
        final ExtrasA11yService s = running;
        if (s == null || on && (!(KeyButton.taughtAllowed() && keyFilter(c)) || !s.keysNow())) return false;
        s.teachUntil = on ? android.os.SystemClock.uptimeMillis() + TEACH_MS : 0;
        s.main.post(() -> {
            if (on) s.teachCode = s.teachScan = -1;
            s.filterKeys();
            if (on) s.main.postDelayed(s::filterKeys, TEACH_MS + 50);   // the home went away: off by itself
        });
        return true;
    }

    /** a taught button works over other apps on this TV now (TaughtKeys.overApps); asked on the provider's thread */
    static boolean keysOver(Context c) {
        ExtrasA11yService s = running;
        if (s == null || !keyFilter(c)) return false;
        if (!s.keysNow()) return false;
        boolean low = Ram.memory(c) == Ram.LOW;
        return TaughtKeys.overApps(KeyButton.taughtAllowed(), low,
            low && (SettingsKey.lowRamCatch(false, stockHomeOn(c), true, stockHomeOff(c), Build.VERSION.SDK_INT) || s.homeKeyActive()));
    }

    /** a press while one is being taught goes to the home (its numbers only); a key that is never taught goes on untouched */
    private boolean teachKey(KeyEvent e) {
        boolean first = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        if (e.getKeyCode() == teachCode && e.getScanCode() == teachScan) {
            if (!first || teaching()) { if (e.getAction() == KeyEvent.ACTION_UP && !teaching()) teachCode = teachScan = -1; return true; }
            teachCode = teachScan = -1;
        }
        if (!first || !teaching() || KeyButton.refusal(e) != TaughtKeys.OK) return false;
        teachCode = e.getKeyCode();
        teachScan = e.getScanCode();
        final Bundle b = codes(e);
        new Thread(() -> askHome(this, ExtrasWords.TAUGHT_KEY, null, b), "extras-teach").start();
        log("teach key=seen");
        return true;
    }

    private static Bundle codes(KeyEvent e) {
        Bundle b = new Bundle();
        b.putInt(ExtrasWords.CODE, e.getKeyCode());
        b.putInt(ExtrasWords.SCAN, e.getScanCode());
        return b;
    }

    /** a taught button: while our home is in front the home answers it (its adhan and its cards first), over another app this service */
    private boolean taughtKey(KeyEvent e) {
        if (taught.isEmpty() && !taughtPress.holding()) return false;
        TaughtKeys.Key k = !KeyButton.taughtAllowed() || KeyButton.refusal(e) != TaughtKeys.OK ? null : TaughtKeys.find(taught, e.getKeyCode(), e.getScanCode());
        if (k != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && TaughtKeys.isApp(k.target) && gone.contains(k.target)) { log("taught key=noapp"); k = null; }
        int d = taughtPress.decide(k != null, e.getKeyCode(), e.getScanCode(), e.getAction(), e.getRepeatCount(), e.getEventTime(), KeyButton.burstMs());
        if (d == TaughtKeys.ACT) {
            final String target = k.target;
            pressed(e, "extras-taught", () -> openTaught(target));
        }
        return d != TaughtKeys.PASS;
    }

    private void openTaught(String target) {
        switch (target) {
            case TaughtKeys.NONE: log("taught key=nothing"); return;
            case TaughtKeys.HOME: main.post(() -> { if (mayTake()) bringOurs(21); else openOurs(); }); return;
            case TaughtKeys.WATCH:   // over the app in front, which stays under it; the home's sheet asks the PIN itself where one is needed
                if (openWatchTime()) log("taught key=watch"); else log("taught key=failed");
                return;
            case TaughtKeys.SETTINGS: case TaughtKeys.CENTER: case TaughtKeys.INPUTS:   // the home opens them, behind its own locks and never in kids mode (MainActivity.openTaught)
                try {
                    startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".MainActivity").putExtra(ExtrasWords.EXTRA_KEY_TARGET, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    log("taught key=screen");
                } catch (RuntimeException e) {
                    log("taught key=failed");
                }
                return;
            default: openKeyApp(target);
        }
    }

    private boolean openWatchTime() {
        try { startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".WatchTimeActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; }
    }

    /** the home asks for it (ExtrasWords.WATCH_TIME) */
    static boolean watchTime() {
        ExtrasA11yService s = running;
        return s != null && s.openWatchTime();
    }

    /** R-631: UrTV is only an app here: its screen by its name, as its tile opens it. As a HOME press our own door would hand it on to the TV's home (HomeDoor) */
    private void openOurs() {
        try {
            startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            log("taught key=screen");
        } catch (RuntimeException e) {
            log("taught key=failed");
        }
    }

    private static Intent launchIntent(Context c, String pkg) {
        try {
            Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
            return i != null ? i : c.getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The app over the app in front. Kids mode's hidden apps stay closed; an app behind the family PIN opens our home, which asks the PIN (as for its tile)
     * and then opens it; the home not answering: the app when no PIN is set (R-731: no lock and no kids mode without one), else the home too, never the app unasked.
     */
    private void openKeyApp(String pkg) {
        Bundle r = lockWord(() -> askHome(this, ExtrasWords.KEY_APP_CHECK, pkg, null));
        try {
            if (r != null && r.getBoolean(ExtrasWords.HIDDEN, true)) { log("key app=hidden"); return; }
            if (r == null || r.getBoolean(ExtrasWords.NEEDS_PIN, true)) {
                startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".MainActivity").putExtra(ExtrasWords.EXTRA_KEY_APP, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                log("key app=pin");
                return;
            }
            Intent i = launchIntent(this, pkg);
            if (i == null) { log("key app=missing"); return; }
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            log("key app=open");
        } catch (RuntimeException e) {
            log("key app=failed");
        }
    }

    static Intent tvSettingsIntent(Context c) {
        for (String a : SettingsKey.TV_SETTINGS_ACTIONS) {
            Intent i = new Intent(a);
            if (c.getPackageManager().resolveActivity(i, 0) != null) return i;
        }
        return new Intent(SettingsKey.TV_SETTINGS_ACTIONS[SettingsKey.TV_SETTINGS_ACTIONS.length - 1]);
    }

    /** R-731: what the add-on knows by itself of the family lock, for the time our home does not answer: that no PIN is set, so nothing is locked and nothing is hidden */
    private static final LockWord LOCK = new LockWord();
    static final String NO_PIN = "no_pin";
    /** ParentalPolicy.PARENTAL: the family lock's own page asks for the PIN whenever one is set */
    static final String ANY_LOCK = "@parental";
    /** with no PIN set a key waits this long for our home, which may hang at its start */
    static final long HOME_MS = 2_500;
    /** our home came to the front, or another page of it did, and its screen was not seen yet since then; a question over its screen (the PIN's keypad) is no such page */
    private boolean came;

    /** our home's screen is in front and has just closed what a PIN had opened: is one set? */
    private void askLock() {
        final long at = android.os.SystemClock.uptimeMillis();
        new Thread(() -> {
            int n = LOCK.ask();
            Bundle b = askHome(this, ExtrasWords.SETTINGS_PIN, ANY_LOCK, null);
            Boolean pin = b == null || !b.containsKey(ExtrasWords.NEEDS_PIN) ? null : b.getBoolean(ExtrasWords.NEEDS_PIN);
            synchronized (LOCK) {
                int d = LOCK.answer(n, pin, android.os.SystemClock.uptimeMillis() - at);
                if (d != LockWord.NOTHING) keepNoPin(this, d == LockWord.OPEN);
            }
        }, "extras-lock").start();
    }

    /** the home sends its buttons and its locks: a PIN may have been set; on the provider's thread */
    static void lockChanged(Context c) { synchronized (LOCK) { LOCK.changed(); keepNoPin(c, false); } }

    /** written at once: a process that ends must not leave an old word behind */
    private static void keepNoPin(Context c, boolean on) {
        SharedPreferences sp = c.getSharedPreferences("extras", MODE_PRIVATE);
        if (sp.getBoolean(NO_PIN, false) != on) sp.edit().putBoolean(NO_PIN, on).commit();
    }

    private boolean noPin() {
        SharedPreferences sp = getSharedPreferences("extras", MODE_PRIVATE);
        return sp.getBoolean(NO_PIN, false) && sp.getString(ExtrasWords.LOCKS, "").isEmpty();
    }

    /** the family lock's word on what a key opens. The home does not answer: with no PIN set the word is known, nothing asks and nothing is hidden; else null, the home is opened and asks */
    private Bundle lockWord(java.util.function.Supplier<Bundle> ask) {
        if (!noPin()) return ask.get();
        Bundle r = inTime(ask::get, HOME_MS);
        if (r != null || !noPin()) return r;
        Bundle b = new Bundle();
        b.putBoolean(ExtrasWords.NEEDS_PIN, false);
        b.putBoolean(ExtrasWords.HIDDEN, false);
        return b;
    }

    /** the TV's settings over the app in front; when the family lock wants the PIN for them (the home says), the home asks it; the home not answering: the settings when no PIN is set (R-731), else the home too */
    private void openTvSettings() {
        final Intent i = tvSettingsIntent(this);
        Bundle r = lockWord(() -> askHome(this, ExtrasWords.SETTINGS_PIN, packageOf(this, i.getAction()), null));
        try {
            if (r == null || r.getBoolean(ExtrasWords.NEEDS_PIN, true)) {
                startActivity(new Intent().setClassName(HOME_PKG, HOME_PKG + ".MainActivity").putExtra("sa.urtv.home.SETTINGS_KEY", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                log("settings key=pin");
                return;
            }
            if (openTclPanel()) { log("settings key=panel"); return; }
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            log("settings key=open");
        } catch (RuntimeException e) {
            log("settings key=failed");
        }
    }

    /** TCL's quick settings over the app in front ({@link SettingsKey#tclPanel}); false: not this TV, or it refused, and the TV's settings page opens as before */
    private boolean openTclPanel() {
        Intent panel = new Intent(SettingsKey.TCL_PANEL_ACTION).setPackage(SettingsKey.TCL_PANEL_PACKAGE);
        try {
            ResolveInfo r = getPackageManager().resolveService(panel, 0);
            boolean open = r != null && r.serviceInfo != null && r.serviceInfo.exported && r.serviceInfo.permission == null;
            return SettingsKey.tclPanel(Build.MANUFACTURER, Build.VERSION.SDK_INT, open)
                && startService(panel.putExtra(SettingsKey.TCL_PANEL_EXTRA, SettingsKey.TCL_PANEL_TYPE)) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** a call to the home's provider (HOME_AUTHORITY); null when the home did not answer */
    static Bundle askHome(Context c, String method, String arg, Bundle extras) { return ask(c, ExtrasWords.HOME_AUTHORITY, method, arg, extras); }

    /** R-731: an unstable client: with the usual one Android ends the process that asks together with the one that dies before it answered, and the add-on went with a home that crashes at its start */
    private static Bundle ask(Context c, String authority, String method, String arg, Bundle extras) {
        try (android.content.ContentProviderClient h = c.getContentResolver().acquireUnstableContentProviderClient(authority)) { return h == null ? null : h.call(method, arg, extras); }
        catch (android.os.RemoteException | RuntimeException e) { return null; }
    }

    // ---------------------------------------------------------------- typing from the phone (TypeInto)

    private static final class Wrapped implements TypeInto.Node {
        final AccessibilityNodeInfo info;
        private final int[] budget;
        private final int depth;
        Wrapped(AccessibilityNodeInfo info, int[] budget, int depth) { this.info = info; this.budget = budget; this.depth = depth; }
        @Override public boolean editable() { return info.isEditable() || editText(info) || canSetText(info); }
        @Override public boolean focused() { return info.isFocused(); }
        @Override public boolean password() { return info.isPassword(); }
        @Override public boolean visible() { return info.isVisibleToUser(); }
        @Override public List<TypeInto.Node> children() {
            List<TypeInto.Node> out = new ArrayList<>();
            if (depth >= 40) return out;
            for (int i = 0; i < info.getChildCount() && budget[0] > 0; i++) {
                AccessibilityNodeInfo c = info.getChild(i);
                if (c == null) continue;
                budget[0]--;
                out.add(new Wrapped(c, budget, depth + 1));
            }
            return out;
        }
    }

    private static boolean editText(AccessibilityNodeInfo i) { CharSequence cn = i.getClassName(); return cn != null && cn.toString().endsWith("EditText"); }

    private static boolean canSetText(AccessibilityNodeInfo i) {
        List<AccessibilityNodeInfo.AccessibilityAction> acts = i.getActionList();
        return acts != null && acts.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT);
    }

    static void log(String line) { Log.i(TAG, line); }

    /** the words typeText answers with (ExtrasWords: the phone page knows them) */
    static final String TYPED = ExtrasWords.TYPED, TYPED_NO_SEARCH = ExtrasWords.TYPED_NO_SEARCH, OFF = ExtrasWords.OFF, LOCKED = ExtrasWords.LOCKED, REFUSED = ExtrasWords.REFUSED,
        NO_FIELD = ExtrasWords.NO_FIELD, PASSWORD = ExtrasWords.PASSWORD, FAILED = ExtrasWords.FAILED, SEARCHED = ExtrasWords.SEARCHED;

    /** The phone's text into the app in front (the same rules as the home's TypeService had; the family lock's answers come from the home). One of ExtrasWords' words. */
    static String typeText(Context c, String text, boolean append, boolean search) {
        ExtrasA11yService s = running;
        log(s != null ? "service=on" : "service=off");
        AccessibilityNodeInfo root = s == null ? null : s.getRootInActiveWindow();
        if (s != null) log(root != null ? "root=present" : "root=null");
        String pkg = root == null || root.getPackageName() == null ? null : root.getPackageName().toString();
        boolean ours = pkg != null && (pkg.equals(HOME_PKG) || pkg.equals("sa.urtv.screensaver") || pkg.equals(c.getPackageName()));
        boolean needsPin = true, hidden = true, systemScreen = true;   // the home did not answer: refused (never typed into an app it would lock)
        if (pkg != null && !ours) {
            Bundle b = askHome(c, ExtrasWords.TYPE_CHECK, pkg, null);
            if (b != null) { needsPin = b.getBoolean(ExtrasWords.NEEDS_PIN, true); hidden = b.getBoolean(ExtrasWords.HIDDEN, true); systemScreen = b.getBoolean(ExtrasWords.SYSTEM_SCREEN, true); }
        }
        TypeInto.Refusal r = TypeInto.allowed(s != null, pkg, ours, pkg != null && !ours && needsPin, pkg != null && !ours && hidden, pkg != null && !ours && systemScreen);
        if (r == TypeInto.Refusal.SERVICE_OFF) return done(OFF);
        if (r == TypeInto.Refusal.LOCKED) return done(LOCKED);
        if (r == TypeInto.Refusal.REFUSED) return done(REFUSED);
        if (AppSearch.supports(pkg)) {
            String how = search(c, pkg, text);
            log("search=" + how);
            if ("started".equals(how)) return done(SEARCHED);
        }
        TypeInto.Node picked = null;
        AccessibilityNodeInfo focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focus != null) {
            Wrapped w = new Wrapped(focus, new int[] {0}, 40);
            if (w.editable() && w.visible()) picked = w;
        }
        if (picked == null) picked = TypeInto.pick(new Wrapped(root, new int[] {500}, 0));
        r = TypeInto.fieldProblem(picked);
        log(r == TypeInto.Refusal.NO_FIELD ? "field=none" : r == TypeInto.Refusal.PASSWORD_FIELD ? "field=password" : "field=found");
        if (r == TypeInto.Refusal.NO_FIELD) {
            AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (f == null) f = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
            log("focus_class=" + AppSearch.safeClass(f == null ? null : f.getClassName()));
            return done(NO_FIELD);
        }
        if (r == TypeInto.Refusal.PASSWORD_FIELD) return done(PASSWORD);
        AccessibilityNodeInfo field = ((Wrapped) picked).info;
        CharSequence now = Build.VERSION.SDK_INT >= 26 && field.isShowingHintText() ? null : field.getText();
        String out = TypeInto.compose(now == null ? null : now.toString(), text, append);
        if (out == null) return done(FAILED);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, out);
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return done(FAILED);
        if (!search) return done(TYPED);
        if (Build.VERSION.SDK_INT < 30) return done(TYPED_NO_SEARCH);
        return done(field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()) ? TYPED : TYPED_NO_SEARCH);
    }

    private static String search(Context c, String pkg, String text) {
        String q = AppSearch.query(text);
        if (q == null) return "no_query";
        Intent[] tries = {
            new Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra(SearchManager.QUERY, q),
            new Intent(Intent.ACTION_VIEW, Uri.parse(AppSearch.webUrl(q))).setPackage(pkg)
        };
        for (Intent i : tries) {
            try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return "started"; }
            catch (RuntimeException e) { /* the next way */ }
        }
        return "no_activity";
    }

    private static String done(String word) { log("result=" + word); return word; }

    private static String packageOf(Context c, String action) {
        ResolveInfo ri = c.getPackageManager().resolveActivity(new Intent(action), 0);
        return ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName;
    }

    // ---------------------------------------------------------------- the sleep timer, Home, the phone's keys

    static boolean sleepNow() {
        ExtrasA11yService s = running;
        return s != null && Build.VERSION.SDK_INT >= 28 && s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    /** the TV's own power menu («إعادة التشغيل» is there on most TVs) */
    static boolean powerMenu() {
        ExtrasA11yService s = running;
        return s != null && s.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    static boolean goHome() {
        ExtrasA11yService s = running;
        return s != null && s.performGlobalAction(GLOBAL_ACTION_HOME);
    }

    static String press(String key) {
        ExtrasA11yService s = running;
        if (s == null) return RemoteNav.OFF;
        RemoteNav.Step st = RemoteNav.plan(key, Build.VERSION.SDK_INT, true);
        String r;
        switch (st.route) {
            case GLOBAL: r = s.performGlobalAction(st.code) ? RemoteNav.DONE : RemoteNav.FAILED; break;
            case FOCUS: r = s.moveFocus(st.code); break;
            case CLICK: r = s.clickFocused(); break;
            default: r = RemoteNav.FAILED; break;
        }
        RemoteTrace.line(key, st.route, r);
        return r;
    }

    private AccessibilityNodeInfo focusedNode(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        return f != null ? f : root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
    }

    private String moveFocus(int direction) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return RemoteNav.LIMITED;
        AccessibilityNodeInfo cur = focusedNode(root);
        AccessibilityNodeInfo next = cur == null ? firstFocusable(root, new int[] {500}, 0) : cur.focusSearch(direction);
        return next != null && next.performAction(AccessibilityNodeInfo.ACTION_FOCUS) ? RemoteNav.DONE : RemoteNav.LIMITED;
    }

    private String clickFocused() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return RemoteNav.LIMITED;
        AccessibilityNodeInfo n = focusedNode(root);
        for (int up = 0; n != null && up < 6; up++, n = n.getParent()) {
            if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK) ? RemoteNav.DONE : RemoteNav.FAILED;
        }
        return RemoteNav.LIMITED;
    }

    private static AccessibilityNodeInfo firstFocusable(AccessibilityNodeInfo n, int[] budget, int depth) {
        if (n.isFocusable() && n.isVisibleToUser() && n.isEnabled() && depth > 0) return n;
        if (depth >= 40) return null;
        for (int i = 0; i < n.getChildCount() && budget[0] > 0; i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            budget[0]--;
            AccessibilityNodeInfo hit = firstFocusable(c, budget, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }

}
