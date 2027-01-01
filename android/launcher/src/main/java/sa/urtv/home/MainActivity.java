package sa.urtv.home;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.database.Cursor;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import sa.urtv.home.setup.TvCleaner;
import sa.urtv.home.tilawah.NowPlaying;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Apple TV style home screen: clock top-left, pills top-right, the focused dock app's name over an
 * ambient glow, a dock of pinned apps, and every other app in a grid that scrolls up on Down.
 * Plain framework views only (no AndroidX). Network only for hosted wallpapers and the optional card (HomeCard).
 *
 * Adapted from github.com/mihirgupta0900/tv-home (MIT, see android/launcher/LICENSE-tv-home):
 * Arabic text and digits, Hijri date, Thmanyah fonts, the screensaver's gold palette and Saudi photos,
 * clock on the right, and a pill that starts the screensaver (a long OK opens its settings).
 */
public class MainActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) {
        android.content.res.Configuration tv = b.getResources().getConfiguration();   // the TV's own size and density, before ScreenFit: onConfigurationChanged is told the TV's too
        builtWidthDp = tv.screenWidthDp;
        builtHeightDp = tv.screenHeightDp;
        builtDensityDpi = tv.densityDpi;
        super.attachBaseContext(S.wrap(b));
    }


    // Dock, hidden apps, Live TV and grid width come from res/values/config.xml.
    private String[] dockApps;
    private String liveTvPkg, inputPickerPkg;
    private int cols;

    static final class App {
        String pkg, label, category;   // category: the one it was found with, LEANBACK_LAUNCHER or LAUNCHER
        ComponentName component;
        Drawable art;
        Drawable icon;   // 4.4 «شكل التطبيقات: أيقونات»: the launcher icon, read only for that way (art is the banner when there is one)
        boolean isBanner;
        /** 4.4 beta 2: no banner, so its art is its icon composed on a neutral tile (TileArt), drawn full-bleed like a banner */
        boolean composed;
        boolean calm;           // «ألوان الأيقونات»: its art is CalmIcon's
        boolean iconComposed;   // «أيقونات»: icon is its square composed by TileArt (full-bleed)
        boolean monogram;   // LAYOUT.md §8: no picture of its own: its monogram (AppArt), never the system's robot
        int color;
        int kind = AppKinds.CAT_UNDEFINED;   // 4.4 «صفوف تحت المفضلة»: ApplicationInfo.category, read with the rest on the loading thread (AppKinds)
    }

    private final Map<String, Integer> colorCache = new java.util.concurrent.ConcurrentHashMap<>();   // filled off the main thread
    // Banners and icons come from the apps at their own size (often 640x360 or more); the tiles are ~1/5 of the
    // screen wide, so they are kept at that size, and the cache holds a few MB at most (sized in KB).
    private final LruCache<String, Drawable> artCache = new LruCache<String, Drawable>(6 * 1024) {
        @Override protected int sizeOf(String k, Drawable d) {
            return d instanceof BitmapDrawable ? ((BitmapDrawable) d).getBitmap().getByteCount() / 1024 : 256;
        }
    };
    private final List<View> dockCards = new ArrayList<>();
    private final List<View> gridCards = new ArrayList<>();
    private final List<View> pills = new ArrayList<>();

    private HomeScrollView scroll;
    private LinearLayout content;
    private DockGrid dockRow;   // 4.5: a LinearLayout that also draws «زجاجي»'s glass and grid
    private FrameLayout hero;
    private LinearLayout grid;
    private View glow;   // null while «توهّج لون التطبيق» is off (nothing allocated, nothing animated)
    private int glowSlot;
    private FrameLayout glowRoot;
    private float glowShare = 0f;
    private GradientDrawable glowDrawable;   // the one gradient, its colours changed in place (no allocation per move)
    private float glowAlphaTo = -1f, shadeTo = 0f;
    private ImageView wallBack, wallFront;
    private boolean scenesOn;   // 4.3.3: the scene home is showing: the ordinary photos are not decoded (their memory is the scene's)
    private SceneHome sceneHome;   // 4.4 «الآفاق»: the scene backdrop with the glass clock behind its scenery; made only while chosen (null otherwise: nothing of it exists)
    private CouchHome couch;   // 4.4 the look «كنبة» (LAYOUT.md §10): its backdrop, clock, header and glass; null in every other look
    private TvosHome tv;   // 4.4 the look «tvOS» (LAYOUT.md §11): its backdrop, temperature, clock, dots and glass; null in every other look
    /** the backdrop of the two looks that draw their own; null in the others */
    private CouchStage stage() { return couch != null ? couch.stage : tv != null ? tv.stage : null; }
    private boolean ownSettled() { return couch != null ? couch.settled() : tv.settled(); }
    private PhotoGlass photoGlass;   // 4.4 «الساعة: زجاجية» over the home's own photos: made only while chosen (null otherwise: no cut-out is read or downloaded)
    private String wallShownRev = "";   // the packs' word when that photo was shown (HomeSnapshot)
    private String wallShownKey;   // the home's key of the photo on the screen (pack:, photo:, bundled:, own:), for its cut-out
    private BackLayer backLayer;   // the backdrop as one ready picture (R-775)
    private FrameLayout sceneBackdrop;   // where it goes when chosen: over the photos, under the dimming and the scrims
    private View gridShade;
    private String[] wallpapers = new String[0];
    private int wallIndex = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable rotateWallpaper = this::nextWallpaper;
    static final long WALLPAPER_INTERVAL_MS = 10 * 60 * 1000;
    private boolean dateLines;   // the two dates on two lines (English with a large font)
    private TextView greeting, weatherLine, clock, ampm, date, zoneLine, title, appsLabel, prayerLine;   // prayerLine: 4.3's next prayer under the date («الوضع البسيط» over the person's own look)
    private String langBuilt;   // S.lang() when this screen was built
    // «المظهر» (Look): the parts a light look recolours; built in the dark look's colours, so dark is exactly as it was
    private View scrim;
    private GradientDrawable dockBand;
    private View wallDimView;
    private PillBar pillBar;
    private boolean barHeld;   // the debug picture of the open row (extra bar=open): it stays open
    private final List<TextView> gridLabels = new ArrayList<>();
    private String lookNow = GlassStyle.LOOKS[0];   // «المظهر ← الشكل» as the minute tick last read it (the glass of the home's own pieces)
    private boolean lightNow;   // the look on screen now: dark until a light one is asked for
    private Pill inputsPill;        // «المصادر», for the phone remote's request
    private Pill tilawahPill;       // «تلاوة وأذان»: in the row only while the setting shows it (applyListenPill)
    private Pill tasksPill;         // «المهام»: in the row only while the screensaver app is here and the setting shows it (applyTasksPill)
    private LinearLayout pillRow;    // the top row of pills
    // [updates bell] «جرس التحديثات»: in the row only on evidence of waiting Play Store updates (applyUpdateBell)
    private Pill bellPill;
    private final UpdatesBell updatesBell = new UpdatesBell(new PlayStoreUpdates());
    private boolean bellForce = true;   // the home came to the front: ask again
    // [/updates bell]
    private Greeting greetingLine;
    private int glowColor = 0xFF3A3A3A;
    private int lastFocusedId = View.NO_ID;
    private boolean firstShow = true;
    private int packageSeq;
    /** the settings the clock last drew with (null before the first) */
    private ConfigSnapshot lastCfg;
    private PopupWindow inputsPopup;
    private HomeCard homeCard;
    private SportGlass.Scene behindCards;   // R-1420: the scene the cards' glass is made from; held here, CardGlass only looks at it
    private SideCards sideCards;   // 4.4 beta 4: «كنبة»'s small cards down the left (off by default: #sidecards=, the owner's pick)
    private NowCard nowCard;   // «يُتلى الآن»: at the right end of the pills row while a surah or a station is on
    private long nowPausedSince;   // 4.4 beta 4: when the card was first seen paused (NowCardRule), 0 while it plays
    private Pill searchPill;   // 4.3.3 «بحث»: the TV's own search inside the apps (GlobalSearch), off until the settings turn it on
    private Pill videosPill;   // «مقترحات» (Videos)
    private Pill marketsPill, matchesPill, phonePill, updatePill;   // «تحديث»: an update is worth opening the update screen for (UpdateNotice)   // «الجوال» (C14): the phone remote's page
    private ImageView netIcon;   // C15: the connection in the top row (Wi-Fi, none)   // «الأسواق» and «المباريات»: they take the look like the others («رملي»: they stayed grey, step 28)
    private Pill kidsExitPill;   // 4.4 beta 3 (a user: kids mode had no way out he could see): in the row in centerPill's place while kids mode is on
    private Pill cleanPill;   // 4.6 «تنظيف» (TvCleanPill): off until the person turns it on in «تنظيف التلفزيون»
    private TvCleanPill cleaner;
    private Pill centerPill;   // «مركز التحكم»: gold while the sleep timer runs; in the row except in kids mode (applyCenterPill)
    private ControlCenter control;   // the panel it opens
    private TextView adhanBar;
    /** 4.4: the card while a dua or reminder plays: its name and «إيقاف» (DuaCard) */
    private DuaCard duaCard;   // «أذان المغرب بعد ٨ دقائق», over the top edge; while the adhan plays «أذان المغرب · أي زر يوقف الأذان»
    private final AdhanKeys adhanKeys = new AdhanKeys();
    private ReminderCard reminder;   // the card of a task with a time, over the home; the alarm (ReminderReceiver) and a return to the home bring it
    private TakbeerCard takbeer;   // 4.5 «تكبير العيد»: null until it is first due
    /** 4.4 a followed club's kick-off: the notice on the home's page; with no page (no card), a text notice */
    private final BroadcastReceiver kickoffDue = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!resumed) return;
            String line = i.getStringExtra("line");
            // 4.4 the home draws the notice itself, at the screen's top right in its own window (the card's page is only the card's size)
            java.util.List<sa.urtv.home.sports.KickoffPlan.Game> g = sa.urtv.home.sports.KickoffPlan.parse("[" + i.getStringExtra("game") + "]");
            if ((g.isEmpty() || !KickoffOverlay.showIn(MainActivity.this, g.get(0))) && line != null) {
                try { android.widget.Toast.makeText(c, line, android.widget.Toast.LENGTH_LONG).show(); } catch (RuntimeException ignored) { }
            }
        }
    };
    private final BroadcastReceiver reminderDue = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (reminder != null && resumed && guests == null) reminder.refresh(); }
    };
    private View clockBlock, bottomBlock;   // the greeting, clock and date; the app title and the dock under it

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            // a Wi-Fi broadcast redraws only when the minute moved (ClockTick); the settings are read on clockReads first, so the redraw on the
            // UI thread finds them in ConfigSnapshot's 3-second copy and never waits on the screensaver's process (a user report on 4.1: lag)
            if (!ClockTick.redraw(WifiManager.NETWORK_STATE_CHANGED_ACTION.equals(i.getAction()), clockDrawnAt, System.currentTimeMillis())) return;
            handler.postDelayed(clockLate, CLOCK_LATE_MS);   // R-771
            final Context app = getApplicationContext();
            clockReads.execute(() -> {
                ConfigSnapshot.read(app);
                Extras.askNow();   // 4.4 (QA-6): the add-on's state for the tick's screens, read here, off the UI thread
                Videos.load(app);   // R-1890 the list of «مقترحات»
                notices.load(app); doctorFlag.load(app); DoctorOfferStore.keep(app, DoctorOfferRule.fromDoc(doctorFlag.value()));   // 4.4 (QA-10): the notices file and the doctor flag, again only when they changed
                runOnUiThread(() -> {
                    if (isDestroyed() || !resumed) return;
                    updateClock();
                    updateNowPlaying();   // the minutes left of its sleep timer
                });
            });
        }
    };
    /** the settings read of the clock's tick, off the UI thread (one at a time) */
    private final java.util.concurrent.ExecutorService clockReads = java.util.concurrent.Executors.newSingleThreadExecutor();
    /** when updateClock last drew (ms since the epoch), for ClockTick */
    private long clockDrawnAt;
    // «تلاوة» started, paused, changed or stopped a surah or a station (MusicService says so; nothing polls): the «يُتلى الآن» card follows
    private final BroadcastReceiver nowPlayingChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            updateNowPlaying();
            // the adhan began or ended: the bar names it, or goes. From the answer this process already has; only with none yet is it read, off the UI thread
            ConfigSnapshot known = ConfigSnapshot.known();
            if (known != null) { updateAdhanBar(known); return; }
            final Context app = getApplicationContext();
            clockReads.execute(() -> {
                final ConfigSnapshot got = ConfigSnapshot.read(app);
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing()) updateAdhanBar(got); });
            });
        }
    };
    // the sleep timer started, ended or was cancelled (here, or from the computer): the pill follows at once
    private final BroadcastReceiver sleepChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateSleepPill(); watchLook(false); }
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { AskOnce.PACKAGES.forget(); PhoneApps.invalidate(); if (!resumed) { appsStale = true; return; } buildApps(); }   // P2: while another app is in front the rows are built at the return, once; buildApps ends «تعديل المفضلة» and «تعديل التطبيقات» without saving: what they edit is stale
    };
    /** the apps changed while the home was not in front: the rows are built again at the return (P2) */
    private boolean appsStale;

    // favourites changed in «ترتيب المفضلة» or from ADB while the home screen is up
    /** a tester flipped a debug switch (dock.sh debug): the home starts over so it is read at once */
    private final BroadcastReceiver debugChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { recreate(); }
    };

    private final BroadcastReceiver dockChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { PhoneApps.invalidate(); dockApps = loadDock(); if (!resumed) { appsStale = true; return; } buildApps(); }
    };

    // the cards were changed from the phone while the home screen is in front: follow now, not at the next return
    private final BroadcastReceiver cardsChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            ConfigSnapshot.expire();
            handler.removeCallbacks(cardsNow);
            if (i.getBooleanExtra(HomeCard.SETTLE, false)) handler.postDelayed(cardsNow, HomeCard.SETTLE_MS); else cardsNow.run();
        }
    };
    private final Runnable cardsNow = this::cardsNow;
    private void cardsNow() { if (resumed) { homeCard.refresh(); refreshSideCards(); wireFocus(); } }   // not in front: the next return reads it all anyway

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle b) {
        CrashLoopStore.asked = true;   // R-713
        super.onCreate(b);
        // R-713: this first, before the door: a home that dies on its way through the door would never be seen. The page passes the press on where ours may not be the home (HomeCare.plan)
        if (CrashLoopStore.safe(this) && openSafePage()) {   // 4.3.5 (R7): the home died twice right after starting: the safe page, never a black screen
            safeRedirect = true;
            sa.urtv.home.setup.HomeDoor.crashed(this);   // 4.4: during the home trial that is a failed trial
            finish();
            return;
        }
        if (sa.urtv.home.setup.HomeDoor.handled(this, getIntent())) {   // 4.4: our home may not be this TV's home now (HomeTrust): the TV's own was opened, nothing is drawn here
            safeRedirect = true;
            CrashLoopStore.passed = true;   // R-762
            finish();
            return;
        }
        CrashLoopStore.opened(this);   // 4.3.5: the screen must draw its first frame within 20 s, or the next start counts a hang (CrashLoop)
        onTree(() -> getWindow().getDecorView().getViewTreeObserver().addOnDrawListener(firstDraw));
        if (DebugFlags.on(this, "keytrace")) KeyTrace.install();
        dbgFocus = DebugFlags.focusMask(this);   // a tester's switches for the tile's focus animation (dock.sh debug plainfocus ...)
        if (Ram.low(this)) dbgFocus |= DebugFlags.LIFT | DebugFlags.SHINE;   // A14 «الوضع الخفيف»: the focused tile without its elevation shadow and its shine (the scale and the highlight stay)
        FamilyDnsAndroid.status(this);   // first use in this process: undoes a Family DNS check that a crash cut short
        sa.urtv.home.setup.SetupHook.atHomeStart(this);   // a home switch that was cut off is put back (it never throws)
        Digits.init(this);   // the screensaver's «الأرقام» setting, for every number this screen writes
        { final Context app = getApplicationContext(); clockReads.execute(() -> DeviceDefaults.apply(app)); clockReads.execute(() -> { for (String[] f : HomeDrawn.FILES) app.getSharedPreferences(f[0], MODE_PRIVATE).getAll(); }); clockReads.execute(() -> Videos.warm(app)); }   // the second: our settings files in memory before the first ownSettings(); 4.3.3: this model's published defaults, only where nothing is set (devices.json); 4.4 QA-13: its file is read on a thread
        FavBar.sit = CouchPlan.sit = SitSize.things(S.sit());   // «مكان جلوسك»: before anything of the row is measured; the home is made again when it changes (S.made)
        langBuilt = S.made();   // the language and the size («مكان جلوسك») this screen is built in (updateClock rebuilds it when «اللغة» changes)
        dockApps = loadDock();
        // G4: the TV's live TV app and source picker are not looked for here (a dozen package manager calls on the main thread before the first frame): the inputs list and «التلفزيون» ask each time they open
        cols = getResources().getInteger(R.integer.columns);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        setContentView(buildUi());
        screenTold = ScreenTold.in(this);   // R-1725
        nightPeek();   // 4.4 «صور ليلية»: which half of the day the first pictures are of
        if (!LightStart.on() && guests == null) showSnapshot();   // a cold start: the home's last picture when there is a good one, at once; it fades out when the live views have painted. Never a skeleton, never black blocks
        resumeAt = SystemClock.elapsedRealtime();
        firstFrameWallpaper();   // the small copy of the last photo in the first frame
        onTree(() -> getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> { KeyTrace.focusChanged(); placeName(); }));   // FavBar: the name only in the bar
        onTree(() -> getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> {   // design/43: the top row opens while the focus is in it, and closes after
            if (pillBar == null || barHeld) return;
            View v = now;
            while (v != null && v != pillBar && v.getParent() instanceof View) v = (View) v.getParent();
            pillBar.focusInside(v == pillBar);
        }));
        onTree(() -> getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> { if (now != null && (now == nudgeCard || now == nudgeLater)) nudgeFreshAt = keyAt > 0 && SystemClock.uptimeMillis() - keyAt < 300 ? 0 : SystemClock.uptimeMillis(); }));   // R-1827
        // started by the screensaver's «الأذان» row; not again after a restore (the system hands back the same intent)
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            openRequested(getIntent());
            phoneRequested(getIntent());   // the phone remote's «افتح»
            settingsKeyRequested(getIntent());   // the Settings key outside the home, when the TV's settings need the PIN
            keyAppRequested(getIntent());   // «أزرار الريموت» over another app, when the button's app needs the PIN
            keyTargetRequested(getIntent());   // 4.4: a taught button that opens one of our screens
        }
        homeAsked = b == null && StartApp.person(getIntent(), false, false);   // 4.4 «يفتح على طول»: our tile or a page of ours opened this home, not the TV
        wantEdit = getIntent() != null && getIntent().getBooleanExtra(EXTRA_EDIT, false);   // the settings' «تعديل المفضلة»
        if (b == null) appsRequested(getIntent());   // the settings' «ترتيب كل التطبيقات» (not again after a restore)
        firstLook();
        buildApps();

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(packages, pf);
        CleanMode.listen(this, simpleChanged, true);
        Guests.listen(this, guestsChanged, true);
        if (guests != null) { GuestsWifi.listen(this, guestsWifiChanged, true); guests.load(clockReads, !LightStart.on()); }
        InternalReceivers.register(this, dockChanged, new IntentFilter(Dock.CHANGED));
        InternalReceivers.register(this, debugChanged, new IntentFilter(DebugFlags.CHANGED));
        InternalReceivers.register(this, cardsChanged, new IntentFilter(HomeCard.CHANGED));
        InternalReceivers.register(this, sleepChanged, new IntentFilter(SleepTimer.CHANGED));
        InternalReceivers.register(this, nowPlayingChanged, new IntentFilter(NowPlaying.CHANGED));
        InternalReceivers.register(this, reminderDue, new IntentFilter(ReminderReceiver.SHOW));
        InternalReceivers.register(this, kickoffDue, new IntentFilter(KickoffReceiver.SHOW));
        homeLook = new HomeLook(this);
        // 4.5 the screensaver's settings tell the home a look changed (Prefs.LOOK_CHANGED), only under our signature permission
        IntentFilter lf = new IntentFilter(LOOK_CHANGED);
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(lookChanged, lf, LOOK_PERMISSION, null, Context.RECEIVER_EXPORTED);
        else registerReceiver(lookChanged, lf, LOOK_PERMISSION, null);
        IntentFilter pf2 = new IntentFilter(LOOK_PREVIEW);
        pf2.addAction(LOOK_PANEL);
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(lookPanel, pf2, LOOK_PERMISSION, null, Context.RECEIVER_EXPORTED);
        else registerReceiver(lookPanel, pf2, LOOK_PERMISSION, null);
    }

    // ---- 4.5 (docs/ui/PROPOSAL.md, approved): a look changed shows at once and whole, behind HomeLook's cover when the home is on the screen
    static final String LOOK_CHANGED = "sa.urtv.home.LOOK_CHANGED", LOOK_PERMISSION = "sa.urtv.home.LOOK";
    private HomeLook homeLook;
    /** the home is on the screen (onStart to onStop), even under a see-through screen such as «المظهر» */
    private boolean shown;
    /** another app or the screensaver was in front and the home has not come back yet (onStop to the end of onResume): Home pressed there only comes back */
    private boolean away;
    private final BroadcastReceiver lookChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { lookChangedNow(); }
    };

    /** the saved look, read now (not the 3-second copy, not at the next minute), off the UI thread, then shown */
    private void lookChangedNow() {
        lookPreview = null;   // a look was kept (OK) or the saved one is wanted: no preview over it any more
        homeCard.preview(null, null);
        GlassStyle.previewGlass(null);   // R-1386: the glass that was only tried goes with it, whoever changed the look
        ConfigSnapshot.expire();
        final Context app = getApplicationContext();
        clockReads.execute(() -> {
            final ConfigSnapshot got = ConfigSnapshot.read(app);
            runOnUiThread(() -> { if (got != null && !isDestroyed() && !isFinishing()) showLook(got); });
        });
    }

    /**
     * The home in the look {@code cfg} says, every part of it in one go: on the screen, behind HomeLook's still picture and one fade (a change that
     * throws puts the look shown before back, still behind it); not on the screen (the settings in front), at once, so the first frame of the
     * return is already the new look (it was the old one, then the parts one by one: docs/ui/STUDY.md). The focus stays on the same app.
     */
    private void showLook(final ConfigSnapshot cfg) {
        final String pkg = focusedPkg();
        final ConfigSnapshot before = lastCfg;
        final Runnable apply = () -> {
            updateClock(cfg);
            if (resumed) homeCard.refresh();   // not in front: onResume refreshes it, and the new page shows from its first frame (HomeCard)
            applyClean();
            wireFocus();
            if (pkg != null) { focusPkgAfter = pkg; applyPendingFocus(); }
        };
        if (!shown || homeLook == null) { unseenLook(apply, cfg, before); return; }
        homeLook.change(apply, () -> { if (before != null) updateClock(before); }, () -> appsSettled() && (homeCard == null || homeCard.settled()));
    }

    /** the look the home was built again for after its change threw (unseenLook): once in this process for one look, never in a loop */
    private static String lookBuiltAgain;

    /**
     * R-1925: the change while nobody sees the home. One that throws would end the home behind the settings, and what it did until then is half of each look: the home is
     * built again, whole, in the saved look (as for «الوضع البسيط»). The same look throws again: the look before is put back as HomeLook does, and the home stays.
     */
    private void unseenLook(Runnable apply, ConfigSnapshot cfg, ConfigSnapshot before) {
        try { apply.run(); }
        catch (RuntimeException e) {
            android.util.Log.w("UrTVHome", "look change failed out of sight: " + e);
            if (cleanAsked) return;   // it is being built again already
            String look = cfg.values();
            if (!look.equals(lookBuiltAgain)) { lookBuiltAgain = look; cleanAsked = true; recreate(); return; }
            try { if (before != null) updateClock(before); } catch (RuntimeException ignored) { }
        }
    }

    // «المظهر» (LookPanelActivity, in the screensaver app, see-through over this screen): the home moves aside while it is open, and shows the
    // look under its focus before it is kept. The preview is never saved: it lays its parts over every read of the saved look (updateClock) and
    // over the cards' choice (HomeCard.preview); its end, or Back, shows the saved look again; OK saves (Prefs) and LOOK_CHANGED follows.
    static final String LOOK_PREVIEW = "sa.urtv.home.LOOK_PREVIEW", LOOK_PANEL = "sa.urtv.home.LOOK_PANEL";
    /** layout, bg, clock, apps, light, cards (null each: the saved one); null: no preview */
    private String[] lookPreview;
    private final BroadcastReceiver lookPanel = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (LOOK_PANEL.equals(i.getAction())) { aside(i.getBooleanExtra("open", false)); if (!i.getBooleanExtra("open", false)) previewEnd(); return; }
            if (!i.getBooleanExtra("on", false)) { previewEnd(); return; }
            String[] p = {i.getStringExtra("layout"), i.getStringExtra("bg"), i.getStringExtra("clock"), i.getStringExtra("apps"), i.getStringExtra("light"), i.getStringExtra("cards"), i.getStringExtra("glass")};
            if (java.util.Arrays.equals(p, lookPreview)) return;
            lookPreview = p;
            homeCard.preview(p[0], p[5]);
            GlassStyle.previewGlass(p[6]);   // R-1420
            ConfigSnapshot saved = ConfigSnapshot.known();
            if (saved != null) showPreview(saved);
        }
    };

    /** the preview shown, behind HomeLook's cover; the cards' page follows it even though this screen is paused under the panel */
    private void showPreview(final ConfigSnapshot saved) {
        final String pkg = focusedPkg();
        final ConfigSnapshot before = lastCfg;
        Runnable apply = () -> { updateClock(saved); homeCard.refresh(); applyClean(); if (pkg != null) { focusPkgAfter = pkg; applyPendingFocus(); } };
        if (!shown || homeLook == null) { apply.run(); return; }
        homeLook.change(apply, () -> { lookPreview = null; homeCard.preview(null, null); GlassStyle.previewGlass(null); if (before != null) updateClock(before); }, () -> appsSettled() && (homeCard == null || homeCard.settled()));
    }

    /** no preview any more (Back, the panel closed, or OK and its LOOK_CHANGED): the saved look, read fresh */
    private void previewEnd() {
        if (lookPreview == null) return;
        lookPreview = null;
        lookChangedNow();
    }

    /** the whole home a little smaller beside the panel (one transform of its root, no layout), or back; a cut in «الوضع الخفيف» */
    private void aside(boolean open) {
        View root = findViewById(android.R.id.content);
        if (root == null) return;
        float s = open ? ASIDE_SCALE : 1f;
        float edge = root.getWidth() * ASIDE_MARGIN / (1f - ASIDE_SCALE);   // the pivot that leaves that margin once scaled: p + (W - p) s = W - m
        root.setPivotX(Dir.rtl() ? root.getWidth() - edge : edge);
        root.setPivotY(root.getHeight() / 2f);
        root.animate().cancel();
        // R-981: round the smaller home stands its own photo, blurred, in the light or the dark of now (it was the bare black window); the window's own ground comes back once the home covers it again
        final View window = getWindow().getDecorView();
        if (open && asideGround == null) { asideGround = new android.graphics.drawable.Drawable[] {window.getBackground()}; GlassSource.behindBox(this, window); }
        Runnable whole = () -> {
            if (!open && asideGround != null) { window.setBackground(asideGround[0]); asideGround = null; }
            if (!open) { nudgeFitOf = null; keepNudgeClear(); }   // R-1016: a notice measured on the smaller home is measured again
        };
        if (Ram.low(this)) { root.setScaleX(s); root.setScaleY(s); whole.run(); return; }
        root.animate().scaleX(s).scaleY(s).setDuration(Motion.MS).setInterpolator(Motion.ease()).withEndAction(whole).start();
    }
    /** the window's own ground while the panel is open (null: closed); one place, as the ground itself may be none */
    private android.graphics.drawable.Drawable[] asideGround;
    /** the panel is 700 of 1920 at the start side's other end; the home, scaled, keeps 40 px (of 1920) from its own edge */
    static final float ASIDE_SCALE = 0.6146f, ASIDE_MARGIN = 40f / 1920f;

    /** the app whose tile has the focus, null when the focus is elsewhere */
    private String focusedPkg() {
        View f = getCurrentFocus();
        for (Map.Entry<String, View> e : cardByPkg.entrySet()) {
            for (View v = f; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) if (v == e.getValue()) return e.getKey();
        }
        return null;
    }

    /** the photos were let go: decoding the next one starts HERE, at the start of the return (off the main thread, at screen size), not after the first frame's provider queries */
    @Override
    protected void onStart() {
        super.onStart();
        shown = true;
        SaverSettingsCopy.refreshSoon(this);   // 4.4: the copy of the screensaver's settings kept fresh, at most every 30 min, on a thread
        nightPeek();
        if (wallTrimmed) { wallTrimmed = false; if (!showKept()) returnWallpaper(); }   // 4.4 beta 4: the photo kept through a light trim, back before the first frame (WallKeep)
    }

    /** the photo's own bitmap, kept through a light trim (WallKeep), and its key */
    private Bitmap wallKept;
    private String wallKeptKey;

    /** 4.4 beta 4: puts the kept photo back as it was, at once (no stand-in, no fade); false when there is none or the return shows another */
    private boolean showKept() {
        long at = prefs().getLong("wallpaperAt", 0), now = System.currentTimeMillis();
        Bitmap b = wallKept;
        if (!WallKeep.reuse(b != null && !b.isRecycled() && wallKeptKey != null && wallFront != null, WallTurn.due(at, now, WALLPAPER_INTERVAL_MS), scenesOn)) return false;
        wallFront.animate().cancel();
        wallFront.setImageBitmap(b);
        wallFront.setAlpha(1f);
        wallShownKey = wallKeptKey;
        fullPhotoShown = true;
        if (stage() != null) stage().wall(b);
        if (photoGlass != null) photoGlass.show(b, wallKeptKey, NetGate.allowed(resumed, NetGateAndroid.displayOn(this)));
        android.util.Log.i("UrTVHome", "trim: the kept photo is back at once");
        scheduleWallpaper(WallTurn.left(at, now, WALLPAPER_INTERVAL_MS));
        return true;
    }

    @Override
    protected void onStop() {
        shown = false;
        if (backLayer != null) backLayer.left();
        if (homeLook != null) homeLook.finishNow();   // a cover still up when the screen was left: the change is complete, nothing to fade
        if (cleaner != null) cleaner.hide();
        away = true;
        if (!isChangingConfigurations()) updateCardOnScreen = -1;   // R-1826: another screen is over the home: the card «فيه تحديث لـ …» was passed by
        saverPass.forget();   // R-1756: what it said is of before; the return asks again
        saverPass.end();   // R-1450: the screensaver is in front: the home under it stands whole again
        if (guests != null && guestsAside) guestsFront(true);   // back from an app: the guests' screen again
        watchAside = false;   // and the moon's page (its look is at the return)
        if (watch != null || guests != null) settle();
        super.onStop();
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        sa.urtv.home.setup.TrialActivity.homeInFront(this, has);   // 4.4: Home brought our home during the remote's trial
        handler.post(cardLater);   // R-1826: a dialog over the card: its time does not run
        sa.urtv.home.setup.TvCleaner.focus(has);   // R-1750
        if (!has && cleaner != null) cleaner.hide();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // the Activity only stopped: its live views are all still there, so NO overlay (the picture is for a cold start only)
        resumeAt = SystemClock.elapsedRealtime();
        photoLogged = false;
        sharpLogged = false;
        firstFrameWallpaper();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        saverPass.end();
        visits++;
        if (eid != null) { eid.resumed(); school.resumed(); }
        if (CrashLoopStore.lightOver()) { LightStart.set(false); HomeApp.whole(this); }   // R-715: the light time is over: otherHome() below draws the full one
        sa.urtv.home.setup.HomeDoor.resumed(this, () -> resumed);   // 4.4: the rescue came while our home was up
        if (sceneHome != null) sceneHome.start();
        if (sceneTurned) sceneGlass();
        if (resumeAt == 0) resumeAt = SystemClock.elapsedRealtime();
        firstFrameWallpaper();   // (a return that did not restart: the photo may have been let go by onTrimMemory)
        if (backLayer != null) backLayer.came();
        AfterFrame.run(getWindow().getDecorView(), this::checkLiteOffer);   // 4.4: «الوضع الخفيف» is offered to a weak TV, never turned on by itself
        handler.postDelayed(snapTick, HomeSnapshot.IDLE_MS);
        lookBlind();   // R-1725
        if (sa.urtv.home.setup.SetupReopen.take(this)) {   // show a displaced setup or offer to continue an interrupted one
            try { guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("إعداد تلفزيوني"), () -> launch(new Intent(this, sa.urtv.home.setup.SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))); } catch (RuntimeException ignored) { }   // the person opened this screen already (its own lock was passed then)
        }
        ownStart();
        checkCuts();   // R-1022: a start after a power cut, and no key
        AfterFrame.run(getWindow().getDecorView(), this::checkHomeOffer);   // R-1018: a TV that opens on its own home is asked once
        AfterFrame.run(getWindow().getDecorView(), this::checkLost);   // R-1440
        Extras.refresh();   // 4.4 (QA-6): the add-on's state, asked on a thread (the screens read the kept answer)
        if (RoleNotice.pending() != null) AfterFrame.run(getWindow().getDecorView(), this::roleNotice);   // 4.4 (R-401): a boot found the TV took Home back
        if (sa.urtv.home.setup.SaverKeep.pending() != null) AfterFrame.run(getWindow().getDecorView(), this::saverKeepNotice);   // 4.4 (R-475): the TV reset the screensaver
        checkOverlayOffer();   // 4.4: once, for whoever used «فوق تطبيق آخر» on 4.3.x (the settings and the add-on are asked on a thread)
        { final Context app = getApplicationContext(); clockReads.execute(() -> { notices.load(app); doctorFlag.load(app); DoctorOfferStore.keep(app, DoctorOfferRule.fromDoc(doctorFlag.value())); }); clockReads.execute(() -> Videos.load(app)); }   // 4.4 (QA-10): the notices file, off the UI thread
        sa.urtv.home.phone.PhoneUpdater.homeIsUp(getApplicationContext());   // an update cover waiting in front for this home closes now
        sa.urtv.home.setup.SetupHook.homeUp(this);   // «تخلّص من واجهة المصنع»: this boot's home came up (BootGuard)
        UpdateCarry.homeShown = true;   // the carry-over after our update asks whether our home is in front
        if (!Parental.state(this).kids && guests == null) BetaNotes.maybeAsk(this);   // 4.3.3: only on the beta channel, once: after a beta update, or after a crash
        front = new java.lang.ref.WeakReference<>(this);   // TypeService's key hand-over (keyFromService)
        backExit.reset(); backGuarded = false;   // «الخروج من تلفزيونك»: a new visit, its count and its hint start again
        sa.urtv.home.tilawah.AdhanFront.home(true);   // «الأذان على شاشة التوقف فقط»: the adhan's alarm asks what is in front
        try { sa.urtv.home.tilawah.MusicService.keepForeground(this); } catch (RuntimeException ignored) { }   // 4.3.3 G1: a surah started from the background gets its foreground notice now
        ReceiverHeal.onStart(this);   // R-501: our own boot receivers turned off by a TV's startup manager are put back (once per process, then 5 s and 15 s)
        A11yHeal.onStart(this);   // once per process: our accessibility service listed but not bound after an update (see A11yHeal)
        Parental.SESSION.clear();   // the home screen is in front again: an app opened with the PIN asks again next time
        if (control != null) control.forgetLast();   // «مركز التحكم» opens on its first tile again
        bellForce = true;   // [updates bell]
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        tf.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(tick, tf);
        if (clockFirstDone && !cleanAsked && otherHome(chosenLayout)) { cleanAsked = true; recreate(); }   // back from «الوضع البسيط»: the other home at once, no work for this one. A return only (a screen just made is what the switch said), so never one after the other
        if (cleanAsked) return;   // (here: onPause takes the receiver off)
        ConfigSnapshot.expire(); AskOnce.PACKAGES.forget();   // 4.4 speed 6, 7: a return asks once, fresh, and all share it
        if (appsStale) { appsStale = false; buildApps(); }   // an app was installed, removed or the favourites changed while another app was in front
        if (iftar != null) iftar.resume();
        updateClock();
        updateNowPlaying();
        homeCard.refresh();
        refreshSideCards();
        applyClean();   // «الوضع البسيط» changed while another screen was in front (after the card refresh: applyClean may hide the card)
        if (reminder != null && guests == null) reminder.refresh(true);   // a card that came due while another app was in front; the alarm follows the tasks (both off the UI thread: QA-3)
        readAnimationScale();
        loadTvRows();   // what one watched since: «كمّل المشاهدة» moves on
        showUpdateResult();
        wireFocus();   // the «المهام» card may have come or gone with the settings
        View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);
        final boolean kept = last != null;
        if (last == null && !dockCards.isEmpty()) last = dockCards.get(0);
        if (last != null) last.requestFocus();
        focusTop();
        WatchTime.resumed(this);
        AfterFrame.run(getWindow().getDecorView(), () -> { if (resumed && guests == null) sa.urtv.home.tilawah.AdhanPhone.resumed(this); });   // «الجوال والأذان»: a phone's question, or one line of what it changed
        watchLook(true);   // 4.5 «وقت المشاهدة»: the moon's page while the children's time is over
        if ("open".equals(getIntent().getStringExtra("bar")) && pillBar != null) { barHeld = true; pillBar.focusInside(true); }   // a picture of the open row (DebugBarShot); nothing else sets it
        updateHomeNudge(!kept);   // R-1168: someone who comes back to their place keeps it; the bar takes the focus only where nothing had it. The bar: an update of ours (4.4), the city, a notice (no bar asks to make UrTV the home any more)
        // Catch installs/removals that happened while another app was in front. G4: asked after the return's first frame (a package manager call), not before it
        AfterFrame.run(getWindow().getDecorView(), () -> { if (resumed && !isDestroyed()) askPass(); });   // R-1450: what the screensaver would open with
        AfterFrame.run(getWindow().getDecorView(), () -> { if (resumed && !isDestroyed() && getPackageManager().getChangedPackages(packageSeq) != null) buildApps(); });
        if (firstShow) {   // the entrance plays once the favourites are on screen (they come from the loader thread)
            firstShow = false;
            if (appsShown) playEntrance(); else entranceDue = true;
        }
        // New photo on return only if the current one has been up for the full interval (WallTurn: the wall clock kept in the prefs); a photo let go
        // (a trim) or a home started again shows the one it left
        if (wallTrimmed || wallIndex < 0 || WallTurn.due(prefs().getLong("wallpaperAt", 0), System.currentTimeMillis(), WALLPAPER_INTERVAL_MS)) { wallTrimmed = false; returnWallpaper(); }
        else {
            scheduleWallpaper(WallTurn.left(prefs().getLong("wallpaperAt", 0), System.currentTimeMillis(), WALLPAPER_INTERVAL_MS));
            checkOwnChanged();   // the owner added or removed photos while another app was in front
        }
        if (start != null) start.resumed(homeAsked);   // 4.4 «يفتح على طول»: last, the home as it is
        homeAsked = false;
        away = false;
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        sa.urtv.home.setup.SetupHook.homeLeft(this);   // 4.4: here, not in onStop: a TV's settings may open beside our home, over a part of it
        if (overlayOnScreen) {   // it was on the screen: after a few seconds it counts as seen (once); sooner, it comes again at the next visit
            if (android.os.SystemClock.elapsedRealtime() - overlayShownAt >= 4000) { overlayDue = false; markOverlayOffered(); }
            overlayOnScreen = false;
        }
        lostLeft();
        homeDue = homeOnScreen = false;   // R-1018: asked again at the next return, three visits in all
        noticeOnScreen = null;   // 4.3.3: a notice was seen on this visit; it does not come back
        if (iftar != null) iftar.pause();
        if (start != null) start.paused(isChangingConfigurations());
        if (couch != null) couch.stop();
        if (tv != null) tv.stop();
        if (sceneHome != null) sceneHome.stop();   // no timer and no fade while another screen is in front
        if (sceneHome != null) sceneHome.keepForSettings();   // R-1127
        cardLook();   // R-1826: its time stops here
        if (nudgeIsFinish || cardCounted) updateCardOnScreen = -1;   // 4.4: the same for the card «فيه تحديث لـ …», once it was read; before that Home (a pause and back) leaves it standing (R-1826)
        UpdateFinish.left(SystemClock.elapsedRealtime());
        UpdateCarry.homeShown = false;   // a slow photo check that answers now must not start the 10-minute rotation again
        sa.urtv.home.tilawah.AdhanFront.home(false);
        remoteKeys.reset();   // a shortcut key opened an app: its release went there, not here
        PinPrompt.dismiss(this);
        if (edit != null) leaveEdit();   // another screen came up: what was arranged is saved
        if (appsEdit != null) leaveAppsEdit();   // the same for «تعديل التطبيقات»
        handler.removeCallbacks(rotateWallpaper);
        handler.removeCallbacks(whatsNewOpen);
        handler.removeCallbacks(stuckLook);
        handler.removeCallbacks(snapTick);
        handler.removeCallbacks(blindLook); handler.removeCallbacks(blindSure); blindLooks = false;
        if (calmWindow.left()) blindAt = 0;   // R-1770: cut off in the middle: the next visit looks at once
        calmWindow.close();
        if (guests == null && snapOverlay == null && WallFirstFrame.snapshotWorthKeeping(backShown(), appsShown, wallTrimmed) && snapSettled() && !HomeSnapshot.fresh(snapState())) HomeSnapshot.capture(this, homeRoot, snapState(), lookId(), null);   // the picture the next cold start draws first: never one without the photo or the apps bar
        unregisterReceiver(tick);
        if (inputsPopup != null) inputsPopup.dismiss();
        if (control != null) control.dismiss();   // its speed test stops with it
        if (roomBox != null) roomBox.dismiss();
        if (appOptions != null) { appOptions.dismiss(); appOptions = null; }
        if (cardPopup != null) { cardPopup.dismiss(); cardPopup = null; }
        if (homeCard.holding()) putCardDown();   // an app comes in front of a card in the hand: it stays where it stands
        cardUp = false;
        upFrom = null; upHeld = false; handler.removeCallbacks(upLate);
        early.steps();   // R-769: the same for what waited for the favourites
        homeCard.pause();
        if (sideCards != null) sideCards.pause();
        if (reminder != null) reminder.hide();
        if (takbeer != null) takbeer.hide();
    }

    /**
     * A tight TV (Ram.tight: LOW or MID) with another app in front: the home's photos and its card page let go, so the app in front has that memory (a user report
     * on 4.1: lag). onResume brings them back (a fresh photo at once, the card page through HomeCard.refresh). On other TVs nothing changes.
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        android.util.Log.i("UrTVHome", "trim level " + level + " (resumed=" + resumed + ", ram tier " + Ram.tier(this) + ")");
        if (resumed && level >= TRIM_MEMORY_RUNNING_LOW && level < TRIM_MEMORY_UI_HIDDEN) LiteAutoStore.note(this, LiteAuto.TRIM);   // 4.4 beta 3: memory ran low with the home in front
        if (backLayer != null) backLayer.trim(level);
        if (resumed || !Ram.trimNow(Ram.memory(this), level)) return;   // only when the system really asks (LOW: behind another app; MID: MODERATE and worse; NORMAL: never)
        homeCard.destroy();
        if (sideCards != null) sideCards.drop();   // review F121: «كنبة»'s side cards are a second page in memory: let go with the first (onResume makes it again)
        if (stage() != null) stage().trim();
        if (couch != null) couch.glass.trim(); if (tv != null) tv.glass.trim();   // R-1388: their cards' own glass too
        if (sceneHome != null) sceneHome.trim();   // the scene not showing lets its pictures go
        if (!WallKeep.keep(level)) { wallKept = null; wallKeptKey = null; }   // 4.4 beta 4: the photo's bitmap stays through a light trim (WallKeep), for an instant return
        thinWallpaper();   // the photos go, one tiny stand-in stays so the way back is not black until the next photo decodes
        wallTrimmed = true;
        firstWallpaper = true;   // the short fade when it comes back
    }
    // ---------------------------------------------------------------- the last picture (HomeSnapshot)

    private FrameLayout homeRoot;
    /** what the home shows now, for SnapFresh: another word, another picture (this screen, its favourites as built, the photo or the scene, the cards' pages, the screensaver's settings, our own (HomeDrawn), the views that show) */
    private String snapState() {
        return HomeSnapshot.key(this, homeRoot.getWidth(), homeRoot.getHeight()) + "|" + System.identityHashCode(this) + "|" + appsShownGen + "|" + wallShownKey + "|" + wallShownRev + "|" + (stage() != null ? stage().word() + "|" + homeCard.turnNow() : sceneHome == null ? "" : sceneHome.word()) + "|" + homeCard.shownUrl() + "|" + (sideCards == null ? "" : sideCards.word())
                + "|" + (lastCfg == null ? "" : lastCfg.fragment + "|" + lastCfg.values()) + "|" + cleanShown + "|" + Ram.tier(this) + "|" + drawnWith + "|" + HomeSnapshot.shape(homeRoot, 1) + "|" + lookId() + "|" + (cleanPillWanted() ? TvCleaner.way(this) : "");   // R-1698: the button «تنظيف» changes its name
    }
    /** 4.4 «شكلك السابق»: which of the person's looks this home is; "" for the simple one, the guests', the night's and a look only tried */
    private String lookId() { return lastCfg == null || cleanShown || guests != null || lookPreview != null ? "" : lastCfg.lookId; }
    private String drawnWith;   // our own settings (HomeDrawn) as they were when the home was last drawn from them (updateClock)
    private String ownSettings() { return HomeDrawn.word(f -> getSharedPreferences(f, MODE_PRIVATE).getAll()); }
    /** the photo in full, or a scene in its place: a start straight into the scenes never shows a photo (snapSettled waits for the scene's own picture) */
    private boolean backShown() { if (stage() != null && scenesOn) return true; return fullPhotoShown || scenesOn && sceneHome != null; }
    /** nothing on the screen is on its way: a picture taken in the middle of a change would stand for the finished home for ten minutes */
    private boolean snapSettled() {
        if (eidUp() || schoolUp()) return false;   // the home's last picture is of the home, not of a greeting over it
        if (iftarUp()) return false;   // 4.5: the next cold start does not open on yesterday's iftar
        if (watchUp()) return false;   // nor on the children's moon
        if (Asleep.on(this)) return false;   // 4.4 «البيت نايم»: nor on a darker one
        if (saverPass.running()) return false;   // R-1450: nor on its last moment before the screensaver
        if (takbeer != null && takbeer.up()) return false;
        if (scrollGliding || scroll != null && scroll.getScrollY() > 0) return false;   // R-1492: nor on the list of all apps (the look page shows this picture as the person's own look)
        boolean back = stage() != null && (scenesOn || !ownSettled()) ? ownSettled() : scenesOn && sceneHome != null ? sceneHome.settled() : wallFront.getDrawable() != null && wallFront.getAlpha() >= 1f;   // the fade is over
        return WallFirstFrame.snapshotSettled(homeLook != null && homeLook.busy() || snapGoing != null && snapGoing.getParent() != null, back, homeCard.settled(), sideCards == null || sideCards.settled(),
                appsSettled() && simpleDrawn == simpleAsked && prayerDrawn == prayerAsked, ownSettings().equals(drawnWith));
    }
    private View snapGoing;   // it fades out: still over the live views while it has a parent
    private View snapOverlay;   // the picture or skeleton in front while the live views load
    private long snapShownAt;
    private final Runnable snapTick = new Runnable() {   // while the home is in front and idle: a fresh picture every ten minutes
        @Override public void run() {
            if (resumed && guests == null && snapOverlay == null && WallFirstFrame.snapshotWorthKeeping(backShown(), appsShown, wallTrimmed) && snapSettled()) HomeSnapshot.capture(MainActivity.this, homeRoot, snapState(), lookId(), null);
            handler.postDelayed(this, HomeSnapshot.IDLE_MS);
        }
    };
    private final Runnable snapCheck = new Runnable() {
        @Override public void run() {
            if (snapOverlay == null) return;
            long waited = android.os.SystemClock.elapsedRealtime() - snapShownAt;
            boolean live = waited >= HomeSnapshot.MIN_MS && !(homeCard != null && homeCard.loading());
            if (getIntent() != null && "hold".equals(getIntent().getStringExtra("snap"))) { handler.postDelayed(this, 500); return; }   // DebugSnapShot: the picture stays for a picture of it
            if (live || waited >= HomeSnapshot.LIVE_WAIT_MS) hideSnapshot();
            else handler.postDelayed(this, 120);
        }
    };

    /** the last picture of the home (half size, from the cache), else the skeleton in the look's colours, over everything until the live frame is there */
    private void showSnapshot() {
        if (snapOverlay != null || homeRoot == null) return;
        final android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        final long asked = SystemClock.elapsedRealtime();
        // 4.4 QA-13: the picture (a 300 KB WebP in this app's cache) is decoded on a thread and put over the home when it is here; one that comes
        // after the live frame (SNAP_LATE_MS) is not shown, as when there is none (the live views and the look's own colour, never black blocks)
        clockReads.execute(() -> {
            final Bitmap b = HomeSnapshot.load(this, dm.widthPixels, dm.heightPixels);
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing() || snapOverlay != null || homeRoot == null) return;
                if (b == null || SystemClock.elapsedRealtime() - asked > SNAP_LATE_MS) {
                    android.util.Log.i("UrTVHome", "snapshot overlay: none (no usable picture)");
                    return;
                }
                ImageView v = new ImageView(this);
                v.setScaleType(ImageView.ScaleType.FIT_XY);
                v.setImageBitmap(b);
                v.setFocusable(false);
                homeRoot.addView(v, new FrameLayout.LayoutParams(-1, -1));
                snapOverlay = v;
                snapShownAt = android.os.SystemClock.elapsedRealtime();
                android.util.Log.i("UrTVHome", "snapshot overlay: picture shown");
                handler.removeCallbacks(snapCheck);
                handler.postDelayed(snapCheck, 120);
            });
        });
    }

    private static final long SNAP_LATE_MS = 400;

    private void hideSnapshot() {
        final View v = snapOverlay;
        if (v == null) return;
        snapOverlay = null;
        snapGoing = v;
        android.util.Log.i("UrTVHome", "snapshot overlay: gone after " + (android.os.SystemClock.elapsedRealtime() - snapShownAt) + " ms");
        v.animate().alpha(0f).setDuration(HomeSnapshot.FADE_MS).withEndAction(() -> { if (homeRoot != null) homeRoot.removeView(v); }).start();
        // 4.4 beta 3: the fade's end may never come (no frames: the screen off, a stalled start); the picture goes anyway, a little after it
        handler.postDelayed(() -> { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }, HomeSnapshot.FADE_MS + 400);
    }

    // ---- 4.4 beta 3, the frozen screen (the owner's TV, 21 Nov, and the tester's «كل التطبيقات»: keys reached the home, OK opened an app,
    // the screen stood still, no ANR): a picture left over the working home. Every cover has a hard end (HomeLook.HARD_MS, the start picture's
    // own); and the watchdog: a key with nothing drawn for FROZEN_MS after it, or a cover older than its end at a key, drops every cover,
    // draws again and logs the fixed word «frozen-screen recovered».
    static final long FROZEN_MS = 2000;
    private long lastDrawAt, keyAt;
    private boolean drawWatch, frozenLogged;   // frozenLogged: the quiet recovery (no cover) was logged once this run
    static final long FROZEN_ASK_MS = 500;
    private final Runnable frozenSure = () -> { if (lastDrawAt < keyAt && this.resumed) recoverFrozen("no frame after a key"); };
    private final Runnable frozenCheck = () -> {
        if (lastDrawAt >= keyAt) return;
        if (this.homeLook != null && this.homeLook.since() > 0 || this.snapOverlay != null) { recoverFrozen("no frame after a key"); return; }   // a cover is up: it goes at once
        // R-1169: a key that changed nothing here (it opened «مركز التحكم», which draws in its own window) leaves nothing to draw. The home is asked to draw, as the
        // recovery does; only when no frame comes even then is the screen frozen
        redrawHome();
        handler.postDelayed(frozenSure, FROZEN_ASK_MS);
    };
    // R-1725: a window that believes in a dark screen while the TV is on draws nothing, whatever is asked of it (ScreenTold). Two looks, then a new window: the calm way (CalmWindow), or the home built again in it (ScreenTold.anew)
    private ScreenTold screenTold;
    private static long blindAt;
    private boolean blindFirst, blindLooks;   // blindLooks: a look is running, the next key does not put it off
    private final Runnable blindSure = () -> {
        blindLooks = false;
        if (!BlindRule.anew(blindFirst, screenTold != null && screenTold.blind(), this.resumed && !isFinishing() && !isDestroyed(), SystemClock.elapsedRealtime(), blindAt)) return;
        blindAt = SystemClock.elapsedRealtime();
        android.util.Log.w("UrTVHome", "frozen-screen recovered (Android held this window's screen for off: made new)");
        if (!this.calmWindow.begin()) ScreenTold.anew(this);
    };
    private final Runnable blindLook = () -> {
        blindFirst = screenTold != null && screenTold.blind();
        if (blindFirst) handler.postDelayed(blindSure, BlindRule.SURE_MS); else blindLooks = false;
    };
    // R-1770: whatever listens to the window itself loses it when the window is made new: said through here, it is said again to the new one
    private final java.util.List<Runnable> treeEars = new java.util.ArrayList<>();
    private void onTree(Runnable listen) { treeEars.add(listen); listen.run(); }
    private final CalmWindow calmWindow = new CalmWindow(this, handler, new CalmWindow.Home() {
        @Override public View root() { return homeRoot; }
        @Override public ScreenTold told() { return screenTold; }
        @Override public void out() {   // of onPause: what a press or a page holds on to the window
            remoteKeys.reset();
            upFrom = null; upHeld = false; handler.removeCallbacks(upLate);
            // R-1787: one that opened in this very moment (its window has no focus yet) goes as it does when the home is left: Android would take it with the window, and its button would believe in it
            if (inputsPopup != null) inputsPopup.dismiss();
            if (control != null) control.dismiss();   // its speed test stops with it
            if (roomBox != null) roomBox.dismiss();
            if (appOptions != null) { appOptions.dismiss(); appOptions = null; }
            if (cardPopup != null) { cardPopup.dismiss(); cardPopup = null; }
            homeCard.pause();
            if (sideCards != null) sideCards.pause();
            if (homeRoot != null) homeRoot.dispatchWindowFocusChanged(false);   // a tile held down lets go
        }
        @Override public void in() {
            for (Runnable listen : treeEars) listen.run();
            drawWatch = false;   // the next key listens again
            if (sideCards != null) sideCards.anew();
            cardsNow();
        }
    });
    private void lookBlind() {
        if (calmWindow.steps.on()) return;
        blindLooks = true;
        handler.removeCallbacks(blindLook);
        handler.removeCallbacks(blindSure);
        handler.postDelayed(blindLook, BlindRule.LOOK_MS);
    }

    private void redrawHome() {
        if (homeRoot != null) homeRoot.invalidate();
        if (getWindow() != null) getWindow().getDecorView().invalidate();
    }

    private void watchKey() {
        if (!drawWatch && getWindow() != null) {
            drawWatch = true;
            getWindow().getDecorView().getViewTreeObserver().addOnDrawListener(() -> lastDrawAt = SystemClock.uptimeMillis());
            getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((o, n) -> lastDrawAt = SystemClock.uptimeMillis());   // 4.4 beta 4: a focus move is drawn by the render thread (a zoom needs no draw pass): not a frozen screen
        }
        long now = SystemClock.uptimeMillis();
        keyAt = now;
        if (!blindLooks && screenTold != null && screenTold.blind()) lookBlind();   // R-1725: the key may be the first sign of it
        if (coverStuck(now)) { recoverFrozen("a cover past its end"); return; }
        handler.removeCallbacks(frozenCheck);
        handler.removeCallbacks(frozenSure);
        handler.postDelayed(frozenCheck, FROZEN_MS);
    }

    /** a cover still up after the longest it may stay */
    private boolean coverStuck(long now) {
        boolean look = homeLook != null && homeLook.since() > 0 && now - homeLook.since() > HomeLook.HARD_MS;
        boolean snap = snapOverlay != null && SystemClock.elapsedRealtime() - snapShownAt > HomeSnapshot.LIVE_WAIT_MS + HomeSnapshot.FADE_MS + 400;
        return look || snap;
    }

    private void recoverFrozen(String why) {
        boolean any = homeLook != null && homeLook.drop();
        if (snapOverlay != null) { View v = snapOverlay; snapOverlay = null; v.animate().cancel(); if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); any = true; }
        if (homeRoot != null) homeRoot.invalidate();
        if (getWindow() != null) getWindow().getDecorView().invalidate();
        // 4.4 beta 4 (the tester's TCL, build 620: one line every few seconds with nothing dropped, its frames unseen by the listener): the redraw
        // runs every time; the line is written when a cover was dropped, and only once a run when nothing was
        if (any || !frozenLogged) android.util.Log.w("UrTVHome", "frozen-screen recovered (" + why + (any ? ", a cover dropped" : "") + ")");
        if (!any) frozenLogged = true;
    }

    /** 4.3.1 hotfix: the small (480 px) copy of the photo in front: in memory and on disk, drawn in the first frame of a start or a return when no photo is in a view (WallFirstFrame) */
    private volatile Bitmap smallPhoto;
    private boolean fullPhotoShown, photoLogged, sharpLogged;
    private long resumeAt;
    private static final String WALL_SMALL = "wall-small.webp";
    private volatile String smallOf;   // the photo the small copy on the disk is of (null: not known in this process)

    private void firstFrameWallpaper() {
        if (wallFront == null || LightStart.on() || guests != null) return;   // R-715: no photo, the look's colour; «وضع الضيوف»: the copy may be of their own photo
        boolean has = wallFront.getDrawable() != null;
        // 4.4 QA-13: only the copy in memory is drawn in the first frame; the copy on disk is decoded on a thread and drawn when it is here (the
        // look's colour stays behind it meanwhile, never black), and only when no photo has come in the view by then
        if (!has && prefs().getBoolean("wallSmallNight", false) != nightOn) { logFirstPhoto("none, the look's colour"); return; }   // «صور ليلية»: the small copy is of the other half of the day
        int how = WallFirstFrame.source(has, smallPhoto != null, true);
        if (how == WallFirstFrame.MEMORY) {
            Bitmap b = smallPhoto;
            wallFront.setImageBitmap(b);
            wallFront.setAlpha(1f);
            logFirstPhoto("small copy, memory");
            return;
        }
        if (how == WallFirstFrame.DISK) {
            if (wallDiskLoading) return;
            wallDiskLoading = true;
            final java.io.File f = new java.io.File(getFilesDir(), WALL_SMALL);
            clockReads.execute(() -> {
                final Bitmap b = f.isFile() ? android.graphics.BitmapFactory.decodeFile(f.getPath()) : null;
                runOnUiThread(() -> {
                    wallDiskLoading = false;
                    if (b == null || isDestroyed() || wallFront == null || wallFront.getDrawable() != null) { logFirstPhoto("none, the look's colour"); return; }
                    if (smallPhoto == null) smallPhoto = b;
                    wallFront.setImageBitmap(b);
                    wallFront.setAlpha(1f);
                    logFirstPhoto("small copy, disk");
                });
            });
            return;
        }
        logFirstPhoto(has ? "photo kept" : "none, the look's colour");
    }

    private boolean wallDiskLoading;

    /** one line per return for the tester: the time from the home coming back to the first photo frame (tag UrTVHome) */
    private void logFirstPhoto(String how) {
        if (photoLogged) return;
        photoLogged = true;
        android.util.Log.i("UrTVHome", "resume to first photo frame: " + (SystemClock.elapsedRealtime() - resumeAt) + " ms (" + how + "), ram tier " + Ram.tier(this));
    }

    /** the small copy of a photo just shown, made off the main thread */
    private synchronized void saveSmallPhoto(Bitmap src, String photo) {
        if (!WallFirstFrame.smallDue(photo, smallOf, smallPhoto != null)) return;   // the same photo again: every return on a weak TV
        try {
            smallOf = null;
            int w = WallFirstFrame.SMALL_W, h = WallFirstFrame.smallHeight(src.getWidth(), src.getHeight());
            Bitmap small = Bitmap.createScaledBitmap(src, w, h, true);
            smallPhoto = small;
            if (nightOn || prefs().contains("wallSmallNight")) prefs().edit().putBoolean("wallSmallNight", photo != null && nightOn).apply();
            java.io.File tmp = new java.io.File(getFilesDir(), WALL_SMALL + ".tmp");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) { small.compress(Bitmap.CompressFormat.WEBP, 80, out); }
            if (tmp.renameTo(new java.io.File(getFilesDir(), WALL_SMALL))) smallOf = photo; else tmp.delete();
        } catch (Exception | OutOfMemoryError ignored) { }
    }

    /**
     * both wallpaper bitmaps are let go but a stand-in always stays (never a bare view): the small copy when there is one, else a 480 px copy of whatever the view draws (a BitmapDrawable or any
     * other drawable, rendered small); when no copy can be made (out of memory) the photos are left as they are, not nulled. CENTER_CROP stretches it soft until the next photo fades in over it.
     */
    private void thinWallpaper() {
        Bitmap thumb = smallPhoto;
        if (thumb == null) {
            android.graphics.drawable.Drawable d = wallFront == null ? null : wallFront.getDrawable();
            try {
                if (d instanceof android.graphics.drawable.BitmapDrawable) {
                    Bitmap b = ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
                    if (b != null && b.getWidth() > 0 && b.getHeight() > 0) thumb = Bitmap.createScaledBitmap(b, WallFirstFrame.SMALL_W, Math.max(1, WallFirstFrame.SMALL_W * b.getHeight() / b.getWidth()), true);
                } else if (d != null && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
                    thumb = Bitmap.createBitmap(WallFirstFrame.SMALL_W, Math.max(1, WallFirstFrame.SMALL_W * d.getIntrinsicHeight() / d.getIntrinsicWidth()), Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas cv = new android.graphics.Canvas(thumb);
                    d.setBounds(0, 0, thumb.getWidth(), thumb.getHeight());
                    d.draw(cv);
                }
            } catch (RuntimeException | OutOfMemoryError e) { thumb = null; }
        }
        if (thumb == null) {   // nothing to leave behind: keep what is there rather than a bare view
            android.util.Log.i("UrTVHome", "trim: no stand-in could be made, the photos stay");
            return;
        }
        fullPhotoShown = false;
        for (ImageView v : new ImageView[] {wallFront, wallBack}) if (v != null) v.setImageDrawable(null);   // both photos (not the fade's end: tilawah_test)
        if (wallFront != null) wallFront.setImageBitmap(thumb);
    }
    /** the photos were let go (onTrimMemory): the next onResume shows one at once */
    private boolean wallTrimmed;

    /** the quick buttons' bar's lower edge in window px (0 while it is hidden or not laid out): the side cards start below it */
    /** the dock's tray top in the window, 0 while it is not laid out (LAYOUT.md: the rows above it end HomeGrid.ROW_GAP over it) */
    private int dockTopInWindow() {
        if (tray == null || tray.getHeight() == 0) return 0;
        int[] at = new int[2];
        tray.getLocationInWindow(at);
        return Math.round(at[1] - tray.getTranslationY());   // its resting place (a lowered tray comes back before anything above it moves)
    }

    private long clockProbedAt;

    /** the greeting column's lines (the greeting, the weather, the sun) that stand on the lines top..bottom (window px), as one rect; null for none */
    private int[] greetLinesBeside(int top, int bottom) {
        View row = greeting == null ? null : (View) greeting.getParent();
        if (row == null || !(row.getParent() instanceof ViewGroup)) return null;
        ViewGroup col = (ViewGroup) row.getParent();
        int[] u = null, at = new int[2];
        for (int i = 0; i < col.getChildCount(); i++) {
            View v = col.getChildAt(i);
            if (v.getVisibility() != View.VISIBLE || v.getWidth() == 0 || v == date || v == zoneLine || v == prayerLine || v == clock.getParent()) continue;
            v.getLocationInWindow(at);
            if (at[1] >= bottom || at[1] + v.getHeight() <= top) continue;
            if (u == null) u = new int[] {at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight()};
            else { u[0] = Math.min(u[0], at[0]); u[1] = Math.min(u[1], at[1]); u[2] = Math.max(u[2], at[0] + v.getWidth()); u[3] = Math.max(u[3], at[1] + v.getHeight()); }
        }
        return u;
    }

    /** a debug build: the home's blocks for the layout check (LayoutProbe logs only what changed) */
    private void probeLayout() {
        LayoutProbe.clipped(getWindow().getDecorView());   // LAYOUT.md §3: no word cut at the TV's large font
        if (pillBar != null && pillBar.isShown() && pillBar.getWidth() > 0) {
            android.graphics.Rect r = LayoutProbe.drawn(pillBar);
            int o = dp(4);   // the panel is drawn 4 dp round the buttons (PillBar.dispatchDraw)
            LayoutProbe.block("pills", r.left - o, r.top - o, r.right + o, r.bottom + o);
        }
        LayoutProbe.block("dock", tray);
        if (bigClockOn) {   // LAYOUT.md §7: the date's stack (the date, the zone, the prayer line) and the digits' box, for the gap between them
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int[] box = couch != null ? couch.stage.digits() : ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, false, Dir.rtl());
            if (homeCard != null && (homeCard.inRow() || homeCard.couch())) LayoutProbe.block("digits", box[0], box[1], box[2], box[3]);
            int l = Integer.MAX_VALUE, t = Integer.MAX_VALUE, r = Integer.MIN_VALUE, b = Integer.MIN_VALUE;
            for (View v : new View[] {date, zoneLine, prayerLine}) {
                if (v == null || !v.isShown() || v.getWidth() == 0) continue;
                android.graphics.Rect d = LayoutProbe.drawn(v);
                l = Math.min(l, d.left); t = Math.min(t, d.top); r = Math.max(r, d.right); b = Math.max(b, d.bottom);
            }
            if (r > l) LayoutProbe.block("datestack", l, t, r, b);
            int[] near = r > l ? greetLinesBeside(t, b) : null;   // the greeting's lines on the same lines as the date's stack (LAYOUT.md §3)
            int pb = pillBarBottom();
            if (r > l && pb > 0) LayoutProbe.block("pillsbottom", 0, pb - 1, 1, pb);
            if (near != null) LayoutProbe.block("greetnear", near[0], near[1], near[2], near[3]);
        }
        long now = android.os.SystemClock.uptimeMillis();
        if (bigClockOn && now - clockProbedAt > 3000) {   // the big clock's contrast as the screen shows it (LayoutProbe.clockContrast), every few seconds at most
            clockProbedAt = now;
            SceneHome sc = sceneHome;
            PhotoGlass pg = photoGlass;
            SceneClock ck = sc != null && sc.isShown() ? sc.clockNow() : pg != null ? pg.clockNow() : null;
            float seen = 1f;   // a scene fading in or out is no measure of the clock (round 6: 1.07:1 mid cross-fade, 4.57:1 before it)
            for (View v = ck; v != null && v != hero; v = v.getParent() instanceof View ? (View) v.getParent() : null) seen *= v.getAlpha();
            if (ck != null && seen > 0.99f) LayoutProbe.clockContrast(this, ck, ck::digitMask, ck.box());
        }
        PackageManager pm = getPackageManager();
        for (int i = 0; i < dockCards.size(); i++) {
            Object t = dockCards.get(i).getTag();
            if (!(t instanceof App)) continue;
            App a = (App) t;
            LayoutProbe.tile(i, a.monogram ? "monogram" : AppArt.isDefault(pm, a.art) || AppArt.isDefault(pm, a.icon == null ? a.art : a.icon) ? "default" : "art");
        }
        View greetRow = greeting == null ? null : (View) greeting.getParent();   // the greeting's column (its words keep their 4 dp optical inset inside it)
        if (greetRow != null && greetRow.getParent() instanceof View) LayoutProbe.block("greeting", (View) greetRow.getParent());
    }

    private int pillBarBottom() {
        if (pillBar == null || pillBar.getVisibility() != View.VISIBLE || pillBar.getHeight() == 0) return 0;
        int[] at = new int[2];
        pillBar.getLocationInWindow(at);
        return at[1] + pillBar.getHeight();
    }

    /** 4.4 beta 4 SideCards: the screensaver's settings read on the loader, the column placed (or taken away) on the UI thread */
    private void refreshSideCards() {
        if (cleanShown || overHome() != OverHome.HOME) { if (sideCards != null) sideCards.drop(); return; }   // review F122: «الوضع البسيط» is bare: no side cards
        if (stage() != null) { if (sideCards != null) sideCards.drop(); return; }   // LAYOUT.md §10: «كنبة» has one row of cards, no side column
        if (sideCards == null) sideCards = new SideCards(this, (android.view.ViewGroup) findViewById(android.R.id.content), () -> homeCard == null ? -1 : homeCard.stripTop(), () -> scroll == null ? 0 : scroll.getScrollY(), this::pillBarBottom, this::dockTopInWindow);
        final SideCards side = sideCards;
        if (tvLoader.isShutdown()) return;
        final int asked = side.ask();
        tvLoader.execute(() -> {   // R-717: not the apps' thread: a screensaver that does not answer kept the row empty
            final String u = side.read();
            runOnUiThread(() -> { if (stage() != null || cleanShown || overHome() != OverHome.HOME) side.drop();   // «كنبة» or «الوضع البسيط» came while the settings were read: a late answer never puts the column over them
                else if (!isFinishing() && !isDestroyed() && resumed) side.show(u == null || homeCard == null ? u : homeCard.glassed(u)); side.answered(asked); if (homeCard != null) homeCard.fit(); });   // the strip beside the column or across (HomeGrid.strip)   // never after onPause (it resumes the page's timers)
        });
    }

    @Override
    protected void onDestroy() {
        if (safeRedirect) { super.onDestroy(); return; }   // nothing of the screen was made (CrashLoop)
        if (sideCards != null) sideCards.drop();
        handler.removeCallbacks(cutsOver);
        if (iftar != null) iftar.destroy();
        if (start != null) start.destroy();
        unregisterReceiver(packages);
        CleanMode.listen(this, simpleChanged, false);
        Guests.listen(this, guestsChanged, false);
        if (guests != null) { GuestsWifi.listen(this, guestsWifiChanged, false); guests.close(); }
        if (eid != null) { eid.close(); school.close(); }
        if (watch != null) watch.close();
        KeyTrace.release();
        unregisterReceiver(dockChanged);
        try { unregisterReceiver(debugChanged); } catch (IllegalArgumentException ignored) { }
        unregisterReceiver(cardsChanged);
        unregisterReceiver(sleepChanged);
        unregisterReceiver(nowPlayingChanged);
        unregisterReceiver(reminderDue);
        unregisterReceiver(kickoffDue);
        try { unregisterReceiver(lookChanged); } catch (IllegalArgumentException ignored) { }
        try { unregisterReceiver(lookPanel); } catch (IllegalArgumentException ignored) { }
        loader.shutdownNow();
        tvLoader.shutdownNow();
        clockReads.shutdownNow();
        homeCard.destroy();
        if (photoGlass != null) photoGlass.shutdown();
        if (stage() != null) stage().shutdown();
        super.onDestroy();
    }

    private boolean safeRedirect;   // 4.3.5: this instance only opened SafeActivity and finished

    /** 4.3.5: the first frame of the home screen was drawn: marked once (off the draw itself), then the listener goes */
    private final android.view.ViewTreeObserver.OnDrawListener firstDraw = new android.view.ViewTreeObserver.OnDrawListener() {
        @Override public void onDraw() {
            final android.view.ViewTreeObserver.OnDrawListener self = this;
            handler.post(() -> {
                CrashLoopStore.drew(MainActivity.this);
                android.view.ViewTreeObserver o = getWindow().getDecorView().getViewTreeObserver();
                if (o.isAlive()) o.removeOnDrawListener(self);
            });
        }
    };

    /** 4.3.5 (R7): never behind the family lock: a home that keeps dying cannot ask for the PIN, and the page only offers the TV's own home */
    private boolean openSafePage() {
        return launch(new Intent(this, SafeActivity.class).putExtra(SafeActivity.TRIED, LightStart.on()).putExtra(SafeActivity.HOME, sa.urtv.home.setup.HomeDoor.homePress(getIntent())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** only this screen, never an address from outside: the new one asks the family lock itself, as at any start */
    private void askSelfAgain(Intent asked) {
        Intent again = new Intent(asked).setClass(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        again.setSelector(null);
        launch(again);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (safeRedirect) {   // 4.4: Home pressed twice at a cold start: this one drew nothing and is closing; what it opened (the door, the safe page) answers the press
            if (intent != null && !intent.hasCategory(Intent.CATEGORY_HOME)) askSelfAgain(intent);   // what was asked of this screen is asked again
            return;
        }
        if (sa.urtv.home.setup.HomeDoor.handled(this, intent)) return;   // 4.4: passed on to the TV's own home
        if (StartApp.person(intent, !away, start != null && start.box())) {   // 4.4 «يفتح على طول»: somebody asked for the home; with its box up the press is the box's and nothing else
            homeAsked = true;
            if (!away && start != null && start.home() && sa.urtv.home.setup.HomeDoor.homePress(intent)) return;
        }
        logHomeCaller(intent);   // 4.4 (R-412): who started HOME (fixed words; a TCL A11's settings sent the person here)
        Parental.SESSION.clear();
        if (edit != null) leaveEdit();   // Home while editing: the order so far is kept
        if (appsEdit != null) leaveAppsEdit();
        if (intent != null && intent.getBooleanExtra(EXTRA_EDIT, false)) {   // the settings' «تعديل المفضلة»
            wantEdit = true;
            if (appsShown) beginPendingEdit();
            return;
        }
        if (appsRequested(intent)) return;   // the settings' «ترتيب كل التطبيقات»
        openRequested(intent);   // the screensaver's «الأذان» row (open=adhan)
        phoneRequested(intent);   // the phone remote opened an app that asks for the PIN, or one of the pills
        settingsKeyRequested(intent);   // the Settings key outside the home, when the TV's settings need the PIN
        keyAppRequested(intent);   // «أزرار الريموت» over another app, when the button's app needs the PIN
        keyTargetRequested(intent);   // 4.4: a taught button that opens one of our screens
        if (iftar != null && !away) iftar.home();   // 4.5: Home pressed at the iftar's screen is the home itself: it is closed for this evening. From an app or the screensaver it is only the way back, and the countdown is still there
        if (guests != null && guestsAside) guestsFront(true);   // «وضع الضيوف»: Home is the guests' screen
        if (eidUp() && !away) eid.aside();   // «العيد»: the same
        if (schoolUp() && !away) school.aside();   // «صباح المدرسة»: the same
        if (watch != null && watchAside) { watchAside = false; watchLook(false); }   // «وقت المشاهدة»: Home is the moon's page while the time is over
        // Home pressed while already home: jump back to the first dock app.
        if (inputsPopup != null) inputsPopup.dismiss();
        if (control != null) { control.dismiss(); control.forgetLast(); }
        if (roomBox != null) roomBox.dismiss();
        early.steps();   // what waited is forgotten
        keyedSinceHome = false;   // Home: the first app, not the place the focus had before (onResume and the apps' build would put it back)
        lastFocusedId = View.NO_ID;
        if (!dockCards.isEmpty()) {
            dockCards.get(0).requestFocus();
            final View first = dockCards.get(0);   // 4.4 beta 4 (the emulator's rounds 9-10): the window gave the focus back to the top row's last button
            handler.post(() -> { if (first.isAttachedToWindow() && !first.hasFocus()) first.requestFocus(); });   // after it came back from another app
        }
        glideTo(0);
    }

    @Override
    public void onBackPressed() {
        if (nudge != null && nudge.getVisibility() == View.VISIBLE && (nudgeCard.hasFocus() || nudgeLater.hasFocus())) { snoozeNudge(); return; }   // Back on the bar hides it
        // Home has nowhere to go back to; Back from the grid returns to the dock.
        boolean scrolled = scroll.getScrollY() > 0 && !dockCards.isEmpty();
        if (scrolled) dockCards.get(0).requestFocus();
        else if (watch != null && watchAside) { watchAside = false; watchLook(false); }   // «وقت المشاهدة»: from the home back to the moon's page
        else if (guests != null && guestsAside) guestsFront(true);   // «وضع الضيوف»: from the apps back to the guests' screen
        // opened from its tile while the TV keeps its own home: Back at the top leaves, to the home that opened it
        else if (HomeBack.leaves(isDefaultHome(), false)) finish();
        // «الرجوع يفتح شاشة التوقف» (off by default): nothing to go back to, so the screensaver, behind its own lock as on its pill
        else if (HomeBack.startsSaver(Dock.backSaver(this), true, false, isInstalled(SAVER_PKG))) guarded(ParentalPolicy.PILL_SAVER, SAVER_PKG, "شاشة التوقف", this::startSaver);
        // 4.4 beta 3 «رجوع مرتين يفتح شاشة التوقف» (on by default): a second Back within a second starts the screensaver; the first does nothing more than before
        else {
            long now = android.os.SystemClock.uptimeMillis();
            if (HomeBack.twice(backTwice, now, lastBack, true, false, Parental.state(this).kids, isInstalled(SAVER_PKG))) {
                lastBack = 0;
                guarded(ParentalPolicy.PILL_SAVER, SAVER_PKG, "شاشة التوقف", this::startSaver);
            } else lastBack = now;
        }
    }

    private long lastBack;   // «رجوع مرتين»: when the last Back that did nothing came
    private volatile boolean backTwice = false;   // ConfigSnapshot.backTwice, taken with the settings

    /** Is this app the home the TV goes to on Home? (Not when the stock home is kept and this was opened from its tile.) */
    private boolean isDefaultHome() {
        ResolveInfo ri = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        String named = ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName;
        // #88: on a Google TV whose own home stays on, Android names that one even while the role is ours (HomeWatch.oursChosen): Back closed ours there. Asked only when the first answer is no
        return HomeBack.isDefaultHome(named, getPackageName()) || HomeWatch.oursChosen(named, Extras.homeRole(this), getPackageName());
    }

    // ---------------------------------------------------------------- layout

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        glowRoot = root;
        root.setBackgroundColor(GlassSource.look(this).base);   // the look's own solid colour, never black while something loads
        if (LightStart.on()) root.setBackgroundColor(GlassStyle.of(GlassSource.lookName(this), false).base);   // R-765: no photo comes over it, and the clock and the words are light: the look's dark one, in the light look too
        homeRoot = root;
        // The home is built in code, so it inherits no direction from the window: set it here and
        // the pills, the favourites and the app rows all read from right to left.
        root.setLayoutDirection(Dir.layout());

        // Wallpaper: two stacked layers so a new photo can crossfade in over the old one.
        // The backdrop (the photos, the dimming and the scrims) is one view that holds them, kept as ONE hardware layer (BackLayer: when) unless the TV is low on RAM or a tester turned it off (dock.sh debug nobackdrop):
        // every frame of the tray's focus move then blits one texture instead of drawing a photo and three translucent full-screen layers (the render thread's cost was 14-18 ms issue + 18-28 ms gpu per frame)
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setClipChildren(false);
        backLayer = new BackLayer(this, backdrop, handler);
        if (LightStart.on()) { final Context app = getApplicationContext(); backdrop.setBackground(PhotoGround.home(this, "home", () -> !sa.urtv.home.setup.HomeCare.fell(app))); }   // one photo of ours, small, after the first picture; none when a light home fell with it
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        wallBack = wallpaperLayer();
        wallFront = wallpaperLayer();
        backdrop.addView(wallBack, new FrameLayout.LayoutParams(-1, -1));
        backdrop.addView(wallFront, new FrameLayout.LayoutParams(-1, -1));
        sceneBackdrop = backdrop;   // 4.4: the scene layer is made in sceneTick only when «الآفاق» is chosen
        // Scrim: darker at the top (clock, pills) and bottom (dock) so text stays readable.
        scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB3000000, 0x40000000, 0x26000000, 0x8C000000, 0xE6000000}));
        wallDimView = new View(this);   // «تعتيم الخلفية»: extra black over the photo, 0 as it was
        wallDimView.setBackgroundColor(Color.BLACK);
        wallDimView.setAlpha(0f);
        backdrop.addView(wallDimView, new FrameLayout.LayoutParams(-1, -1));
        backdrop.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        gridShade = new View(this);
        gridShade.setBackgroundColor(0xB3000000);
        gridShade.setAlpha(0f);
        backdrop.addView(gridShade, new FrameLayout.LayoutParams(-1, -1));
        try {
            wallpapers = getAssets().list("wallpapers");
        } catch (java.io.IOException ignored) { }

        glowSlot = root.getChildCount();   // «توهّج لون التطبيق»: off by default, then no view is made at all; on, it takes this place
        applyGlowMode();

        scroll = new HomeScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        scroll.setOnFocusChangeListener((v, has) -> { if (has) handler.post(this::offScroll); });
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> { if (sideCards != null) sideCards.refit(); if (!scrollGliding) couchAway(y); nudgeAway(y); });   // «كنبة»'s side cards leave with the first screen, the notice strip too
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        if (Guests.on(this)) {   // over the home, under what may come over it (the adhan's bar, the dua's card, a goal)
            guests = new GuestsScreen(this, guestsHost(), font("display"), font("medium"), font("regular"));
            root.addView(guests.view, new FrameLayout.LayoutParams(-1, -1));
        }
        if (!LightStart.on()) {   // 4.5 «العيد»: an empty place over both, until there is an Eid (EidHome)
            eid = new EidHome(this, pageHost(OverHome.EID));
            root.addView(eid.slot, new FrameLayout.LayoutParams(-1, -1));
            school = new SchoolHome(this, pageHost(OverHome.SCHOOL));   // «صباح المدرسة»: the same, empty until its minutes
            root.addView(school.slot, new FrameLayout.LayoutParams(-1, -1));
        }

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));

        // the slim bar before the adhan, over the home screen's top edge (the header starts 36 dp down)
        adhanBar = text(12, "sans-serif-medium", 0xFFFFE9B8);
        adhanBar.setGravity(Gravity.CENTER);
        adhanBar.setMaxLines(1);   // «إقامة العشاء بعد ١٣ دقيقة» is the longest: one line, even at 960×540
        adhanBar.setOnFocusChangeListener((v, focused) -> paintAdhanBar());   // the bar is focusable only while the adhan plays: it lights up when OK would stop it
        paintAdhanBar();
        adhanBar.setVisibility(View.GONE);
        root.addView(adhanBar, new FrameLayout.LayoutParams(-1, dp(26), Gravity.TOP));
        duaCard = new DuaCard(this);
        root.addView(duaCard.view, duaCard.place(this));
        buildEditViews(root);
        buildHomeNudge(root);

        // Hero: exactly one screen tall, header on top, title + dock at the bottom.
        hero = new FrameLayout(this);
        hero.setClipChildren(false);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        content.addView(hero, new LinearLayout.LayoutParams(-1, screenH));

        hero.addView(buildHeader(), lp(-1, -2, Gravity.TOP, bar(HomeGrid.EDGE), dp(36), bar(HomeGrid.EDGE), 0));   // LAYOUT.md: the greeting and the buttons' panel on the grid's edges
        // optional card under the pills, same size as beside the screensaver's clock
        homeCard = new HomeCard(this, hero, lp(dp(461), dp(250), Dir.end() | Gravity.TOP, Dir.rtl() ? bar(HomeGrid.EDGE) : 0, dp(84), Dir.rtl() ? 0 : bar(HomeGrid.EDGE), 0), this::homeCardBox, new HomeCard.Live() {   // LAYOUT.md: on the grid's edge
            @Override public void focus(View target, boolean has) {   // «المهام» on the card takes the focus like a pill
                if (has) { lastFocusedId = target.getId(); glideTo(0); fadeGlow(1f); }
            }
            @Override public void open() {   // OK: the list, with the focus on «تكلّم» so one more OK starts the voice adding
                launchGuarded(ParentalPolicy.CARD_TASKS, new Intent(MainActivity.this, TasksActivity.class).putExtra(TasksActivity.EXTRA_MIC, true), S.t("المهام"));
            }
            @Override public void markets() {   // OK on the stocks card: «الأسواق» («محفظتي» there has its own lock)
                if (!cleanShown) launch(new Intent(MainActivity.this, MarketsActivity.class));   // «الوضع البسيط»: no way into the markets page
            }
            @Override public void khatma() { if (!cleanShown) khatmaPage(); }   // OK on «ختمة البيت»: its page
            @Override public void turned() { wireFocus(); }   // «كنبة»: another card has its turn: the arrows lead to the cards that show
            @Override public void lost() { if (isDestroyed()) return; View to = dockCards.isEmpty() ? upPill() : dockCards.get(0); if (to != null) to.requestFocus(); }   // «tvOS»: the card that had the focus is gone
            @Override public void card(String kind) { openCard(kind); }
            @Override public void hold(View v, String kind) { holdCard(v, kind); }
            @Override public void changed() { if (!isDestroyed()) wireFocus(); }   // the cards come after onResume's own wiring (their address is read on a thread): the new ones had no ▲ of theirs
            @Override public void landed() { clockByCards(); upGo(); }
        });
        final SportGlass.Scene behind = new SportGlass.Scene() {   // R-1127
            @Override public Bitmap picture() { return scenesOn && sceneHome != null ? sceneHome.picture() : null; }
            @Override public int[] frame() { return sceneHome.frame(); }
        };
        behindCards = behind;
        CardGlass.behind(behind);   // R-1420
        homeCard.football(new FootballFocus.Host() {   // «المظهر ← الواجهة ← كرة القدم»: «الملعب»
            @Override public int top() {   // under the top line, 176 of 1080 as in the picture; lower where the buttons' row ends lower
                View head = pillRow == null ? null : (View) pillRow.getParent();
                return head == null || head.getHeight() == 0 ? bar(176) : Math.max(bar(176), head.getTop() + pillRow.getBottom() + bar(24));
            }
            @Override public int end() {   // over the favourites' name, 716 of 1080; higher over a taller way of the apps
                return bottomBlock == null || bottomBlock.getHeight() == 0 ? bar(716) : Math.min(bar(716), bottomBlock.getTop() - bar(8));
            }
            @Override public boolean light() { return lightNow; }
            @Override public void focus(View target, String which, boolean has) {
                if (!has) return;
                lastFocusedId = target.getId(); glideTo(0); fadeGlow(1f);
            }
            @Override public void open(String which, String what) {
                sportOpen(what);
            }
            @Override public void changed() { if (!isDestroyed()) wireFocus(); }
            @Override public void missing() { if (homeCard != null) homeCard.sportMissing(); }
            @Override public void hold(View target, String which, String leagues) { sportMenu(target, which, leagues); }   // R-1098: its own choices; «بطاقاتك» are the other looks' cards
            @Override public String hidden() { return SportChoice.hidden(Dock.prefs(MainActivity.this).getString(SportChoice.HIDE, "")); }
            @Override public String league() { return SportChoice.league(Dock.prefs(MainActivity.this).getString(SportChoice.LEAGUE, "")); }
        });
        hero.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> homeCard.fit());
        if (BuildConfig.DEBUG) LayoutProbe.reset();
        if (BuildConfig.DEBUG) {   // docs/design/LAYOUT.md's check on the emulator (LayoutProbe, .github/layout/measure.py): where the blocks are, where the focus is drawn
            onTree(() -> hero.getViewTreeObserver().addOnGlobalLayoutListener(this::probeLayout));
            onTree(() -> hero.getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> {
                if (now == null) return;
                boolean tile = dockCards.contains(now) || now == settingsCard || now == allAppsCard;
                LayoutProbe.focus(tile ? "dock-tile" : now.getClass().getSimpleName(), now, tile ? tray : (View) now.getParent());
            }));
        }

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setClipChildren(false);
        bottom.setClipToPadding(false);
        hero.addView(bottom, lp(-1, -2, Gravity.BOTTOM, bar(FavBar.SIDE), 0, bar(FavBar.SIDE), bar(FavBar.REST_BOTTOM)));   // the tray's place (FavBar)
        bottomBlock = bottom;

        title = text(34, "sans-serif-medium", Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, bar(FavBar.NAME_PX * SitSize.words(S.sit())));   // FavBar: 30 px at 1080p, scaled by the screen's height
        title.setShadowLayer(dp(18), 0, 0, 0x66000000);
        title.setSingleLine(true);
        // the favourite's name, and beside it the quiet hint for the first few times (optionsHint): «اضغط مطوّلاً للخيارات»
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.TOP);
        titleRow.addView(title, new LinearLayout.LayoutParams(-2, -2));
        optionsHint = text(16, "sans-serif-medium", Color.WHITE);   // 18 sp in the name's own colour: at 14 sp and 85 % in the soft tone it read as a rendering bug (step 28)
        optionsHint.setText(S.tv(OPTIONS_HINT));
        optionsHint.setSingleLine(true);
        optionsHint.setAlpha(0f);
        optionsHint.setShadowLayer(dp(3), 0, dp(1), 0x66000000);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, -2);
        hp.setMarginStart(dp(16));
        titleRow.addView(optionsHint, hp);
        titleRow.setBaselineAligned(true);   // the hint stands on the name's own baseline (it sat 8 px higher and was clipped at the top, step 28)
        titleRow.setBaselineAlignedChildIndex(0);
        titleRow.setClipChildren(false);
        bottom.addView(titleRow, new LinearLayout.LayoutParams(-2, -2));
        ((LinearLayout.LayoutParams) titleRow.getLayoutParams()).setMargins(0, 0, 0, bar(FavBar.NAME_GAP));
        ((LinearLayout.LayoutParams) titleRow.getLayoutParams()).setMarginStart(bar(FavBar.PAD_SIDE));   // in line with the tray's inner padding, at its start edge
        nameRow = titleRow;
        titleRow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> placeName());   // a new name, a new width: centred again

        // the favourites bar (docs/PROPOSALS-NOV2.md §1, FavBar): a tray 218 high, the same on every look and layout; five 304×170 tiles
        // show, the first on the right, and more scroll inside it; the row never leaves it
        dockRow = new DockGrid(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        dockRow.setGravity(Gravity.CENTER);   // 4.4 (the owner): the row centred in every way; a long one fills the tray and scrolls with the focus
        dockRow.setLayoutDirection(Dir.layout());   // the first favourite on the right in Arabic, on the left in English (tester step 20)
        dockRow.setClipChildren(false);
        dockRow.setClipToPadding(false);
        dockRow.setPadding(bar(FavBar.PAD_SIDE), bar(FavBar.PAD_TOP), bar(FavBar.PAD_SIDE), bar(FavBar.PAD_TOP));
        GradientDrawable band = dockBand = new GradientDrawable();
        band.setCornerRadius(bar(FavBar.RADIUS));
        GlassStyle.Material bandNow = GlassStyle.material(lookNow, lightNow, GlassStyle.BAR);   // the home's one material (applyLook repaints it)
        band.setColor(bandNow.fill);
        band.setStroke(Math.max(1, bar(1)), bandNow.line);
        tray = new TraySnap(this);
        tray.setHorizontalScrollBarEnabled(false);
        tray.setFillViewport(true);
        tray.setClipToPadding(true);   // a tile scrolled half out is cut at the tray's edge, never drawn over the photo
        tray.setClipChildren(true);
        tray.setOutlineProvider(new android.view.ViewOutlineProvider() {   // build 180: a sixth tile was drawn outside the tray; everything the tray holds is cut to its rounded outline
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), bar(tv != null ? TvosPlan.TRAY_RADIUS : FavBar.RADIUS)); }
        });
        tray.setClipToOutline(true);
        tray.setBackground(band);
        tray.addView(dockRow, new FrameLayout.LayoutParams(-2, -1));
        dockRow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (!trayFitQueued) { trayFitQueued = true; handler.post(this::fitTray); } });   // the bar follows its tiles
        tray.setOnScrollChangeListener((v, x, y, ox, oy) -> placeName());
        tray.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (l != ol || r != or) placeName(); });   // R-1708: apps came or went
        onTree(() -> tray.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> tray.wholeOnly()));   // the focused tile is the one that may stand partly out
        bottom.addView(tray, new LinearLayout.LayoutParams(-1, bar(FavBar.TRAY_H)));

        // «كمّل المشاهدة»: its own row below the first screen (the owner: the tray never moves for it), ▼ from the tray scrolls the home up
        // to it and ▲ brings the tray back; the tray's sides and padding, so its cards sit exactly under the favourites' cells
        tvRowsBox = new LinearLayout(this);
        tvRowsBox.setOrientation(LinearLayout.VERTICAL);
        tvRowsBox.setClipChildren(false);
        tvRowsBox.setClipToPadding(false);
        tvRowsBox.setPadding(bar(FavBar.PAD_SIDE), 0, bar(FavBar.PAD_SIDE), 0);   // the tray's own padding: its cells are the favourites' cells, a card a tile's size

        content.addView(tvRowsBox, llp(-1, -2, bar(FavBar.SIDE), 0, bar(FavBar.SIDE), 0));
        // 4.4 «صفوف تحت المفضلة» (AppKinds): empty until ▼ is pressed on the favourites (revealKindRows), the same sides and cells as the row above
        kindRowsBox = new LinearLayout(this);
        kindRowsBox.setOrientation(LinearLayout.VERTICAL);
        kindRowsBox.setClipChildren(false);
        kindRowsBox.setClipToPadding(false);
        kindRowsBox.setPadding(bar(FavBar.PAD_SIDE), 0, bar(FavBar.PAD_SIDE), 0);
        content.addView(kindRowsBox, llp(-1, -2, bar(FavBar.SIDE), 0, bar(FavBar.SIDE), 0));

        appsLabel = text(11, "sans-serif-medium", 0x99FFFFFF);
        appsLabel.setText(S.t("كل التطبيقات"));
        appsLabel.setTextColor(GOLD);
        content.addView(appsLabel, llp(-2, -2, dp(68), dp(8), dp(68), dp(18)));   // inset like the grid on both sides: in RTL it starts over the first tile

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        content.addView(grid, llp(-1, -2, dp(68), 0, dp(68), dp(160)));
        reminder = new ReminderCard(this, root);   // «المهام» with a time: its card is the topmost view
        reminder.under(new ReminderCard.Under() {   // under the clock column, never over it (the tester, step 37), and clear of the big clock's digits
            @Override public int bottom() {
                if (clockBlock == null || clockBlock.getHeight() == 0 || !clockBlock.isShown()) return -1;
                int[] at = new int[2];
                clockBlock.getLocationInWindow(at);
                return at[1] + (clockBlock instanceof ViewGroup ? shownBottom((ViewGroup) clockBlock) : clockBlock.getHeight());   // with the big clock the small one is INVISIBLE and the date lifted: its box ends far below
            }
            @Override public int[] bigClock() {
                if (!bigClockOn) return null;
                if (couch != null) return couch.stage.digits();
                android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
                boolean beside = homeCard != null && homeCard.shownCards() > 0 && !homeCard.inRow();
                return ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, beside, Dir.rtl());
            }
            @Override public int floor() {
                if (tray == null || tray.getHeight() == 0 || !tray.isShown()) return -1;
                int[] at = new int[2];
                tray.getLocationInWindow(at);
                return at[1];
            }
        });
        iftar = new IftarHome(this, root, clockReads, iftarHost(root));   // 4.5 «رمضان في البيت»
        if (!LightStart.on()) start = new StartHome(this, root, startHost(root));   // 4.4 «يفتح على طول»
        if (guests != null) guestsFront(true);
        return root;
    }

    // ---- 4.5: ONE full page at a time over this home. OverHome says in which order (the children's moon, the guests' screen, the iftar's countdown, the school morning, the Eid's greeting); each page knows by
    // itself when it wants to come. Here the lower ones step down for a higher one and come back by themselves when it has gone, the home rests under whichever is up and is itself again
    // after the last, and the focus is on what is seen. Whoever comes or goes says it here and nowhere else.
    private boolean homeRests, settling;
    private int settledTop = OverHome.HOME;

    private int overHome() { return OverHome.top(watchUp(), guestsUp(), iftarUp(), schoolUp(), eidUp()); }

    private void settle() {
        if (settling || scroll == null || isDestroyed()) return;
        settling = true;   // the page that steps down says so here again
        int top = overHome();
        if (iftarUp() && OverHome.comes(top, OverHome.IFTAR)) iftar.hush();
        if (schoolUp() && OverHome.comes(top, OverHome.SCHOOL)) school.hush();
        if (eidUp() && OverHome.comes(top, OverHome.EID)) eid.hush();
        settling = false;
        if (watch != null) watch.view.setVisibility(watchAside ? View.GONE : View.VISIBLE);
        if (guests != null) guests.view.setVisibility(guestsAside ? View.GONE : top == OverHome.GUESTS ? View.VISIBLE : View.INVISIBLE);
        scroll.setAlpha(top == OverHome.IFTAR ? 0f : 1f);
        scroll.setImportantForAccessibility(top == OverHome.IFTAR ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        boolean rests = OverHome.rests(top), gone = top == OverHome.HOME && settledTop != OverHome.HOME;
        settledTop = top;
        if (rests != homeRests) { homeRests = rest(rests); } else refreshSideCards();
        updateHomeNudge(false);
        if (lastCfg != null) updateAdhanBar(lastCfg);
        focusTop();
        if (gone && eid != null) handler.post(() -> { school.again(); eid.again(); });   // whoever waited comes now, not at the next minute (the iftar's screen looks by itself each second)
    }

    /** the home under a page: nothing of it runs, is in the hand or takes the focus; and as it was again */
    private boolean rest(boolean yes) {
        if (yes) {
            if (edit != null) leaveEdit();
            if (appsEdit != null) leaveAppsEdit();
            if (homeCard != null && homeCard.holding()) putCardDown();
            if (inputsPopup != null) inputsPopup.dismiss();
            if (control != null) control.dismiss();
            if (roomBox != null) roomBox.dismiss();
            if (appOptions != null) { appOptions.dismiss(); appOptions = null; }
            if (scroll.getDescendantFocusability() != ViewGroup.FOCUS_BLOCK_DESCENDANTS) scrollFocus = scroll.getDescendantFocusability();
            scroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            scroll.setVisibility(View.INVISIBLE);
            scroll.scrollTo(0, 0);
            if (homeCard != null) homeCard.hide(true);
            if (sideCards != null) sideCards.drop();
            return true;
        }
        scroll.setVisibility(View.VISIBLE);
        scroll.setDescendantFocusability(scrollFocus);
        if (isFinishing()) return false;
        if (homeCard != null) { homeCard.hide(cleanShown); if (resumed) homeCard.refresh(); }   // behind another app the card's page waits for the return (onResume)
        refreshSideCards();
        applyClean();
        wireFocus();
        if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
        return false;
    }

    /** the focus on the page that is seen; what stops an adhan or a dua keeps it. The iftar's screen has the keys without a focus, and the home has its own */
    private void focusTop() {
        View f = getCurrentFocus();
        if (f != null && f.isShown() && (f == adhanBar || duaCard != null && f == duaCard.stop)) return;
        int top = overHome();
        if (top == OverHome.MOON) watch.focus();
        else if (top == OverHome.GUESTS) guests.focus();
        else if (top == OverHome.SCHOOL) school.focus();
        else if (top == OverHome.EID) eid.focus();
    }

    /** the adhan's bar or a dua's card over a full page while one plays, null else: ▲ reaches it, so OK stops it */
    private View above() { return duaCard != null && duaCard.showing() ? duaCard.stop : adhanBar.getVisibility() == View.VISIBLE && adhanBar.isFocusable() ? adhanBar : null; }

    /** «تعديل المفضلة» and «ترتيب كل التطبيقات» are on the home itself, and their lock was asked: the page over it steps aside */
    private void homeForEdit() {
        if (overHome() == OverHome.HOME) return;
        if (watchUp()) watchAside = true;
        if (guests != null) guestsAside = true;
        if (iftarUp()) iftar.hush();
        if (schoolUp()) school.hush();
        if (eidUp()) eid.hush();
        settle();
    }

    // ---- 4.5 «رمضان في البيت» (IftarHome, IftarPlan, IftarScreen): the iftar's countdown over this home for some minutes of a Ramadan evening; what is under it stays as it was
    private IftarHome iftar;

    private boolean iftarUp() { return iftar != null && iftar.up(); }

    private IftarHome.Host iftarHost(final FrameLayout root) {
        return new IftarHome.Host() {
            @Override public boolean free() { return OverHome.comes(OverHome.IFTAR, overHome()) && hasWindowFocus() && edit == null && appsEdit == null && lookPreview == null && snapOverlay == null && guestsAsk == null; }
            @Override public int place() { return root.indexOfChild(adhanBar); }
            @Override public void cover(boolean up) { settle(); }
            @Override public boolean canOpen() { return getResources().getBoolean(R.bool.show_listening) && !Parental.state(MainActivity.this).kids; }
            @Override public void wird(int surah) {
                if (tvLoader.isShutdown()) return;
                final Context app = getApplicationContext();
                tvLoader.execute(() -> {   // the reciters' list is read from the disk the first time: never here
                    final Intent i = sa.urtv.home.tilawah.SurahActivity.at(app, surah);
                    runOnUiThread(() -> { if (resumed && !isDestroyed()) launchGuarded(ParentalPolicy.PILL_LISTEN, i, "تلاوة وأذان"); });
                });
            }
            @Override public void khatma() { khatmaPage(); }
            @Override public Typeface font(String name) { return MainActivity.this.font(name); }
        };
    }

    // ---- 4.4 «يفتح على طول» (StartRule, StartApp, StartHome): what the person chose opens by itself when the TV wakes on this home, after a box that any button stops
    private StartHome start;   // null: a light start opens nothing by itself
    private boolean homeAsked;   // a person asked for the home since it was in front last

    private StartHome.Host startHost(final FrameLayout root) {
        return new StartHome.Host() {
            @Override public boolean never() {
                return LightStart.on() || CrashLoopStore.suspect() || nudgeIsRemote || Parental.state(MainActivity.this).kids || guests != null || Guests.on(MainActivity.this) || WatchTime.over(MainActivity.this)
                        || sa.urtv.home.setup.SetupHook.setupRunning() || lastCfg != null && !lastCfg.startSeen()
                        || Asleep.on(MainActivity.this);   // «البيت نايم»: nothing opens by itself, and nothing sounds
            }
            @Override public boolean page() { return overHome() != OverHome.HOME; }
            @Override public boolean busy() {
                return !appsShown || lastCfg == null || page() || iftar != null && iftar.due() || !hasWindowFocus() || edit != null || appsEdit != null || lookPreview != null || snapOverlay != null
                        || reminder != null && reminder.showing() || KickoffOverlay.showing() || takbeer != null && takbeer.up();
            }
            @Override public boolean prayer() { return AdhanBar.prayer(MainActivity.this, lastCfg); }
            @Override public int place() { return root.indexOfChild(adhanBar); }
            @Override public String name(String entry) {
                for (View c : dockCards) if (c.getTag() instanceof App && entry.equals(((App) c.getTag()).pkg)) return ((App) c.getTag()).label;
                return null;
            }
            @Override public boolean open(String entry, String name) {
                if (!InputFav.isInput(entry)) { guarded(ParentalPolicy.TILE, entry, name, () -> openPackage(entry)); return PinPrompt.showing(); }
                App in = new App();
                in.pkg = entry;
                in.label = name;
                openFavouriteInput(in);
                return PinPrompt.showing();
            }
            @Override public void tell(String line) { HomeNotice.show(homeRoot, line, font("regular"), Ram.low(MainActivity.this)); }
            @Override public Typeface font(String family) { return MainActivity.this.font(family); }
        };
    }

    /** the box of an app or a source in the favourites: this one opens when the TV starts, or no longer; one choice only, and nothing until somebody makes it */
    private void startChoice(AppOptions.Spec o, String entry, String name) {
        o.startNow = entry.equals(StartApp.chosen(this));
        o.start = () -> {
            boolean on = !entry.equals(StartApp.chosen(this));
            StartApp.choose(this, on ? entry : null, name);
            Say.make(this, on ? S.t("إذا بدأ التلفزيون من شاشتنا نفتح لك %s", name) : S.t("ما نفتح شي أول ما يشتغل التلفزيون"), Toast.LENGTH_LONG).show();
        };
    }

    // ---- 4.5 «وضع الضيوف» (Guests, GuestsRule, GuestsScreen): while it is on this home is built with the guests' screen over it, and what is under it is the home as ConfigSnapshot
    // gives it then: nothing of the family. The switch builds the screen again, so off is the very home a start draws. The apps show the home under it for a while.
    private GuestsScreen guests;   // null: the mode is off (this screen was built without it)
    private boolean guestsAside;   // the guests are at the apps
    private int scrollFocus;
    private android.app.Dialog guestsAsk;

    private boolean guestsUp() { return guests != null && !guestsAside; }

    /** the switch, whoever pressed it (this screen, its page, the phone): the other home now when this one is in front, else at the return (otherHome) */
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener guestsChanged = (p, key) -> handler.post(() -> {
        if (this.resumed && !isDestroyed() && !this.cleanAsked && Guests.on(this) != (guests != null)) { cleanAsked = true; recreate(); }
        else if (guests != null) guests.photos(Guests.photos(this));
    });
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener guestsWifiChanged = (p, key) -> { if (guests != null && !clockReads.isShutdown()) guests.load(clockReads, false); };

    /** the guests' screen over the home (no card's page runs under it), or the home without what is the family's */
    private void guestsFront(boolean up) {
        guestsAside = !up;
        settle();
    }

    // ---- 4.5 «العيد» (EidHome, EidRule, EidScreen): when its greeting comes over this home and what it says is EidHome's; here the home only rests under it
    private EidHome eid;   // null: a light start draws nothing of it

    private boolean eidUp() { return eid != null && eid.up(); }

    // ---- 4.5 «صباح المدرسة» (SchoolHome, SchoolRule, SchoolScreen): the minutes before they leave on a school day, only when the family turned it on; it comes and goes as the greeting does
    private SchoolHome school;   // there when eid is

    private boolean schoolUp() { return school != null && school.up(); }

    /** what the home is to one of the two: {@code page} is OverHome's. The simple mode has no greeting; the school's minutes were asked for */
    private EidHome.Host pageHost(final int page) {
        return new EidHome.Host() {
            @Override public boolean free(boolean came) {   // {@code came}: the home is just coming to the front, its window has no focus yet; later, no focus is a question or a list over it
                return resumed && OverHome.comes(page, overHome()) && (page != OverHome.EID || !cleanShown) && edit == null && appsEdit == null && !adhan() && (takbeer == null || !takbeer.up()) && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHook.setupRunning() && (came || hasWindowFocus());
            }
            @Override public boolean adhan() { return NowPlaying.adhanLive(); }
            @Override public boolean kids() { return Parental.state(MainActivity.this).kids; }
            @Override public void front(boolean up) { settle(); }
            @Override public void focus() { focusTop(); }
            @Override public Typeface font(String family) { return MainActivity.this.font(family); }
            @Override public java.util.concurrent.ExecutorService io() { return clockReads; }
        };
    }

    private GuestsScreen.Host guestsHost() {
        return new GuestsScreen.Host() {
            @Override public void games() { guestGames(); }
            @Override public void apps() { guestsFront(false); }
            @Override public void leave() { guestsGone(); }
            @Override public void wifi() { openGuestsPage(); }
            @Override public void photos() { launch(new Intent(MainActivity.this, PhoneActivity.class).putExtra(PhoneActivity.EXTRA_SHOW, true)); }   // a guest's own photos, after a yes there (PhoneActivity.guestDoor)
        };
    }

    // ---- 4.5 «وقت المشاهدة» (WatchTime, WatchRule, WatchOver): while the children's time is over the moon's page is over this home, until 04:00 or the PIN. The home under it stays
    // whole, and its button shows it: the clock, the prayers, the screensaver and the TV's settings; what plays asks the PIN (Parental.needsPin).
    private WatchOver watch;   // null: nothing to show
    private boolean watchOver;   // it is the end's page; else the moon on its way, in the last quarter of an hour
    private boolean watchAside;   // the home is shown beside the end's page for a while
    private int watchSeen = WatchRule.NONE;   // the last of 15, 5 and 1 the children have seen here

    private final Runnable watchTick = () -> watchLook(false);

    private boolean watchUp() { return watch != null && !watchAside; }

    /** the page comes, stays or goes, as the time says now: at each change and each minute, and {@code back}: at each return, when the moon on its way may come (once for 15, for 5 and for 1) */
    private void watchLook(boolean back) {
        if (scroll == null || isDestroyed() || isFinishing()) return;
        boolean light = LightStart.on(), over = !light && WatchTime.over(this);
        long ms = over || light || !WatchTime.kids(this) ? 0 : WatchTime.left(this);
        int left = WatchRule.minutes(ms);
        if (left == 0 || left > WatchRule.WARN[0]) { left = 0; watchSeen = WatchRule.NONE; }
        boolean way = left > 0 && (watch != null && !watchOver || back && WatchRule.stage(left) < watchSeen);
        if (watch != null && (over != watchOver || !over && !way)) {
            homeRoot.removeView(watch.view);
            watch.close();
            watch = null;
            watchAside = false;
            if (!over && !way) settle();
        }
        if (!over && !way) return;
        boolean came = watch == null;
        if (came) {
            watchOver = over;
            watch = new WatchOver(this, new WatchOver.Host() {
                @Override public void first() { if (watchOver) SleepTimer.turnOff(MainActivity.this); else watchOn(); }
                @Override public void more() { showWatch(); }
                @Override public void home() { watchAside = true; settle(); }
            }, new WatchChip.Ui(this, font("display"), font("medium"), font("regular")), over, WatchTime.turnsOff());
            homeRoot.addView(watch.view, homeRoot.indexOfChild(guests != null ? guests.view : scroll) + 1, new FrameLayout.LayoutParams(-1, -1));   // under the adhan's bar, as the guests' screen
            watch.load(clockReads);
            watchAside = false;
        } else if (watchAside) return;
        if (way) {
            watch.left(left, WatchRule.share(ms, WatchTime.copy(this).total));
            handler.removeCallbacks(watchTick);   // one look on its way, however often it is asked (R-910)
            handler.postDelayed(watchTick, 15_000);
        }
        if (came || back || !homeRests) settle(); else focusTop();
    }

    /** «كمّلوا المشاهدة»: the home again, until the next of the kind words */
    private void watchOn() {
        watchSeen = WatchRule.stage(Math.max(1, WatchRule.minutes(WatchTime.left(this))));
        homeRoot.removeView(watch.view);
        watch.close();
        watch = null;
        settle();
    }

    /** the games, never behind the PIN (ParentalPolicy's names lock the settings app, not its games) but while the children's time is over: straight to their list, and Back from it is this screen */
    private void guestGames() {
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".YourTvHubActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("open", "games").putExtra("guests", true);
        if (getPackageManager().resolveActivity(i, 0) == null) openSaverInstall();
        else if (PartsHome.off(this, "games")) toast(S.t("الألعاب مطفية من الإعدادات"));
        else if (WatchTime.over(this)) guarded(ParentalPolicy.GRID, SAVER_PKG, S.t("الألعاب"), () -> launch(i));
        else launch(i);
    }

    private void openGuestsPage() { guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("وضع الضيوف"), () -> launch(new Intent(this, GuestsActivity.class))); }

    /** one press: the mode on; while it is on, «الضيوف راحوا» (the family PIN first when one is set, whatever was opened with it before) */
    private void guestsSwitch() {
        if (Guests.on(this)) guestsGone(); else Guests.set(this, true);
    }

    private void guestsGone() {
        Runnable go = () -> { Guests.set(this, false); toast(S.t("رجعت شاشتك مثل ما كانت")); };
        if (Parental.state(this).pinSet) Parental.confirm(this, this::adhanTakes, S.t("وضع الضيوف"), go, () -> { }); else go.run();
    }

    /** the morning after: asked once, and a stray OK leaves everything as it is */
    private void askGuestsGone(java.util.TimeZone city) {
        if (guests == null || !resumed || !OverHome.quiet(overHome(), true) || WatchTime.over(this) || guestsAsk != null || NowPlaying.adhanLive() || KickoffOverlay.showing() || !OneAsk.may() || !Guests.asksNow(this, city)) return;
        Guests.asked(this);
        OneAsk.asked();
        guestsAsk = new Ask(this, R.drawable.ic_guests, S.t("الضيوف راحوا؟"), S.t("وضع الضيوف شغّال من أمس")).byItself()
                .answer(S.t("إيه، راحوا"), () -> { guestsGone(); return true; })
                .answer(S.t("باقي عندنا ضيوف"), null).safe().show();
    }

    /** 4.5 «ختمة البيت»: its thirtieth part was read from a phone: the page of its end once, while the home itself is in front with nothing over it; seen there, the settings app remembers it */
    private void khatmaEnd(ConfigSnapshot cfg) {
        if (!KhatmaCall.unseen(cfg.fragment)) { khatmaSaid = false; return; }
        if (khatmaSaid || !resumed || !OverHome.quiet(overHome(), false) || WatchTime.over(this) || cleanShown || guests != null || LightStart.on() || !hasWindowFocus() || NowPlaying.adhanLive() || KickoffOverlay.showing() || KidsNow.on(this)) return;
        khatmaSaid = true;
        khatmaPage();
    }

    /** for everybody in the house: no family lock here; the listening and the phone's code have theirs on the page */
    private void khatmaPage() {
        launch(new Intent(this, KhatmaActivity.class));
    }
    private static boolean khatmaSaid;   // once, even when the settings app could not keep that it was seen

    /**
     * The WebView's box for that many cards, in pixels. One card is the size it always was. Two or three need room: a pair is
     * 58% of the screen wide (at 1920 that is 560 + 22 + 540), kept clear of the greeting and clock block at the right; the third
     * card goes under the pair. The box ends above the dock, or above the app title when the longest title of the favourites
     * would reach into it. Before the screen is laid out the numbers come from the screen's size alone.
     */
    private int[] homeCardBox(int cards, boolean row) {
        if (date != null) handler.post(this::applyLift);   // 4.4 beta 4 (run 28: the date beside the weather for the first minute): the cards placed, the date follows now, not at the next tick
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int clockLeft = 0, titleTop = 0, dockTop = 0, wide = 0;
        if (clockBlock != null && clockBlock.getWidth() > 0) clockLeft = ((View) clockBlock.getParent()).getLeft() + clockBlock.getLeft();
        // English: the clock is at the left and the card at the right, so the same gap measured from the right edge
        if (!Dir.rtl() && clockBlock != null && clockBlock.getWidth() > 0) clockLeft = dm.widthPixels - ((View) clockBlock.getParent()).getLeft() - clockBlock.getRight();
        if (bottomBlock != null && bottomBlock.getHeight() > 0 && dockRow != null) {
            titleTop = bottomBlock.getTop();
            dockTop = titleTop + tray.getTop();   // the tray's top (FavBar): the cards above end before it
            for (View c : dockCards) wide = Math.max(wide, Math.round(title.getPaint().measureText(((App) c.getTag()).label)));
        }
        if (couch != null) { couch.row(); if (row) return couch.pageBox(); }
        if (row) return CardBox.row(dm.widthPixels, dm.heightPixels, dm.density, titleTop, bigClockOn ? ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, false, Dir.rtl())[3] : -1,
                dockTop, sideCards != null && sideCards.on());   // LAYOUT.md: on the grid, above the dock, beside «كنبة»'s side column
        return CardBox.box(cards, dm.widthPixels, dm.heightPixels, dm.density, clockLeft, titleTop, dockTop, wide);
    }

    private View buildHeader() {
        FrameLayout header = new FrameLayout(this);
        header.setClipChildren(false);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        // Top right (top left in English), stacked tight: greeting, clock, date. Dir.start(), not START: the views' own direction is not always ours.
        greeting = text(15, "medium", GOLD);
        greeting.setSingleLine(true);
        // the connection is a small status next to the greeting on its line (not a button: it takes no focus, a press does nothing)
        netIcon = new ImageView(this);
        netIcon.setImageResource(R.drawable.ic_wifi);
        netIcon.setContentDescription(S.t("الاتصال بالشبكة"));
        netIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout greetRow = new LinearLayout(this);
        greetRow.setOrientation(LinearLayout.HORIZONTAL);
        greetRow.setGravity(Gravity.CENTER_VERTICAL);
        greetRow.addView(greeting, new LinearLayout.LayoutParams(-2, -2));
        greetRow.addView(netIcon, sideLlp(dp(NET_ICON), dp(NET_ICON), dp(8), 0, 0, 0));
        left.addView(greetRow, sideLlp(-2, -2, dp(4), 0, 0, 0));
        // under it: the weather of the city and the next sunrise or sunset (shown only when the greeting is on and there is an answer)
        weatherLine = text(12, "regular", 0xFFC6BBA4);
        weatherLine.setMaxLines(2);
        weatherLine.setVisibility(View.GONE);
        left.addView(weatherLine, sideLlp(-2, -2, dp(4), dp(1), 0, 0));
        weatherLine.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> keepNudgeClear());   // 4.4: the nudge strip keeps NUDGE_CLEAR_PX from it
        greetingLine = new Greeting(this, greeting, weatherLine, () -> resumed);
        greetingLine.prayersShown(() -> homeCard != null && homeCard.prayerTimes());   // H5: no «الغروب» beside the prayer card's «المغرب»

        LinearLayout clockRow = new LinearLayout(this);
        clockRow.setGravity(Gravity.BOTTOM);
        clockRow.setGravity(Gravity.TOP);
        clock = text(58, "display", 0xFFFFFDF6);
        clock.setIncludeFontPadding(false);
        ampm = text(16, "medium", GOLD);
        // the row reads from the right: the time first, then the ص or the م on its left
        clockRow.addView(clock);
        clockRow.addView(ampm, sideLlp(-2, -2, dp(8), dp(6), 0, 0));
        left.addView(clockRow, llp(-2, -2, 0, dp(-2), 0, 0));

        date = text(14, "regular", 0xFFC6BBA4);
        // 4.4: with a large font the English date is wider than the room beside the cards: two lines then, the two dates one under the other
        dateLines = S.en() && getResources().getConfiguration().fontScale > 1.05f;
        if (dateLines) date.setMaxLines(2); else date.setSingleLine(true);
        left.addView(date, sideLlp(-2, -2, dp(4), dp(-6), 0, 0));   // the display font leaves a deep gap under its digits
        // «بتوقيت دبي» (with «· حساب الخليج» when the calculation is not Umm al-Qura), when the city's clock is not the TV's or the
        // calculation is not Umm al-Qura: ClockZone.showLine
        zoneLine = text(12, "regular", GOLD);
        zoneLine.setSingleLine(true);
        zoneLine.setVisibility(View.GONE);
        left.addView(zoneLine, sideLlp(-2, -2, dp(4), dp(1), 0, 0));
        prayerLine = text(14, "regular", 0xFFC6BBA4);   // 4.3: the next prayer, one line under the date (only while 4.3's mask is on and «سطر» is chosen)
        prayerLine.setSingleLine(true);
        prayerLine.setVisibility(View.GONE);
        left.addView(prayerLine, sideLlp(-2, -2, dp(4), dp(2), 0, 0));
        for (TextView t : new TextView[]{greeting, weatherLine, clock, ampm, date, zoneLine, prayerLine}) t.setShadowLayer(dp(3), 0, dp(1), 0x80000000);
        left.setGravity(Dir.start());
        for (TextView t : new TextView[]{greeting, weatherLine, date, zoneLine, prayerLine}) t.setGravity(Dir.start());
        header.addView(left, new FrameLayout.LayoutParams(-2, -2, Dir.start() | Gravity.TOP));
        clockBlock = left;
        left.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> shadeWords(350));   // R-979: a line came or went

        final PillBar right = new PillBar(this);   // the top row: one bar behind its buttons (design/43)
        pillBar = right;
        right.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> keepNudgeClear());   // 4.4: the nudge strip keeps NUDGE_CLEAR_PX from the opening row
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.setClipChildren(false);
        Pill inputs = pill(S.t("المصادر"), R.drawable.ic_input);
        inputsPill = inputs;
        inputs.setOnClickListener(v -> showInputs(v, ParentalPolicy.PILL_INPUTS));
        Pill tasks = pill(S.t("المهام"), R.drawable.ic_mic);   // the list lives in the screensaver app
        tasks.setOnClickListener(v -> launchGuarded(ParentalPolicy.PILL_TASKS, new Intent(this, TasksActivity.class), "المهام"));
        // the «تلاوة وأذان» pill: the Quran, the radio and the adhan are part of this app, so it opens them right here
        Pill tilawah = pill(S.t("تلاوة وأذان"), R.drawable.ic_listen);
        tilawah.setOnClickListener(v -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.MainActivity.class), "تلاوة وأذان"));
        // ---- «مركز التحكم» (ControlCenter): the sleep timer, the screensaver, the network and the TV's settings pills went into its panel
        control = new ControlCenter(this, controlHost());
        centerPill = pill(ControlText.NAME, R.drawable.ic_center);
        centerPill.setOnClickListener(v -> {
            if (cleanShown) openOurSettings(false);   // «الوضع البسيط»: the one button that stays is the settings
            else guarded(ParentalPolicy.PILL_CENTER, null, ControlText.NAME, () -> control.open(v));
        });
        cleaner = new TvCleanPill(this);
        cleanPill = pill(S.t("تنظيف"), R.drawable.ic_clean);
        cleanPill.setOnClickListener(v -> guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("تنظيف التلفزيون"), cleaner::press));
        // 4.4 beta 3: kids mode shows its way out where the control centre was: «الرقابة الأبوية» (it asks the PIN when one is set)
        kidsExitPill = pill(S.t("الخروج من وضع الأطفال"), R.drawable.ic_lock);
        kidsExitPill.setOnClickListener(v -> openParental());
        // ---- end «مركز التحكم»
        // «الأسواق» and «المباريات»: the markets page and the games page, two more round buttons (step 27, the owner's TV photos)
        Pill marketsBtn = pill(S.t("الأسواق"), R.drawable.ic_markets);
        marketsPill = marketsBtn;
        marketsBtn.setOnClickListener(v -> { if (!cleanShown) guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("الأسواق"), () -> launch(new Intent(this, MarketsActivity.class))); });   // our own page: no app of the lists
        Pill matchesBtn = pill(S.t("المباريات"), R.drawable.ic_matches);
        matchesPill = matchesBtn;
        matchesBtn.setOnClickListener(v -> { if (!cleanShown) launchGuarded(ParentalPolicy.WIDGET_MATCHES, new Intent(this, MatchesActivity.class), "المباريات"); });
        // «الجوال» (C14): a round button to the phone remote's page (the QR and the pairing), after «المباريات»
        phonePill = pill(S.t("الجوال"), R.drawable.ic_phone);
        phonePill.setOnClickListener(v -> launchGuarded(ParentalPolicy.OUR_SETTINGS, new Intent(this, PhoneActivity.class), "الجوال"));
        // R-1890 «مقترحات»: in the row only while it is turned on in the settings and there is a list (Videos.wanted); locked as the app that plays them
        videosPill = pill(S.t("مقترحات"), R.drawable.ic_videos);
        videosPill.setOnClickListener(v -> { if (!cleanShown) guarded(ParentalPolicy.TILE, Videos.app(this), S.t("مقترحات"), () -> launch(new Intent(this, VideosActivity.class))); });
        // 4.3.3 «بحث»: in the row only while the settings' «زر البحث» is on and the TV has a search inside the apps (applyQuickPill)
        searchPill = pill(S.t("بحث"), R.drawable.ic_search);
        searchPill.setOnClickListener(v -> {
            Intent s = GlobalSearch.intent(getPackageManager());
            if (s != null && !Parental.state(this).kids) launchGuarded(ParentalPolicy.TILE, s, "بحث");   // locked as the search app's own tile
        });
        // 4.3: the update screen's pill, in the row only while UpdateNotice says so (the screensaver is older than this home, or a newer build is out)
        updatePill = pill(S.t("تحديث جديد"), R.drawable.ic_update);
        updatePill.setAccent(true);
        updatePill.setOnClickListener(v -> launchGuarded(ParentalPolicy.PILL_UPDATES, new Intent(this, UpdateActivity.class), "تحديث تلفزيوني"));
        List<Pill> row = new ArrayList<>(Arrays.asList(inputs));
        tasksPill = tasks;
        if (isInstalled(SAVER_PKG) && ConfigSnapshot.ui(this).tasksPillOn()) row.add(tasks);   // «زر المهام»: hidden in the screensaver's settings, it is not in the row
        if (centerWanted()) row.add(centerPill);
        row.add(marketsBtn);
        row.add(matchesBtn);
        row.add(phonePill);
        tilawahPill = tilawah;
        pillRow = right;
        // [updates bell] built here, put in the row by applyUpdateBell only while it has a reason to be there
        bellPill = pill(S.t("تحديثات التطبيقات"), R.drawable.ic_bell);
        bellPill.setOnClickListener(v -> guarded(ParentalPolicy.PILL_UPDATES, UpdatesBell.PLAY_STORE, S.t("متجر Play"), this::openUpdates));
        // [/updates bell]
        if (listenPillWanted(ConfigSnapshot.ui(this).listenPillOn)) row.add(tilawah);   // «زر تلاوة وأذان»: hidden in the screensaver's settings, it is simply not in the row
        for (Pill p : row) {
            right.addView(p, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));
            pills.add(p);
        }
        // «يُتلى الآن»: the first child of the row, so it sits at its right end and the pills keep their places when it comes
        nowCard = new NowCard(this, font("medium"), font("regular"), getDrawable(R.drawable.ic_play), getDrawable(R.drawable.ic_pause));
        nowCard.setId(View.generateViewId());
        nowCard.setVisibility(View.GONE);
        nowCard.setOnClickListener(v -> NowPlaying.toggle(this));   // OK: pause or play
        nowCard.setOnLongClickListener(v -> { launchGuarded(ParentalPolicy.PILL_LISTEN, NowPlaying.player(this), "تلاوة وأذان"); return true; });   // a long OK: the player, behind the same lock as the «تلاوة وأذان» pill
        final float[] nowDown = {0f};
        nowCard.setOnTouchListener((v, ev) -> {   // a finger or a mouse has no ◀ ▶: a swipe does what they do on this card (Professor-uae's idea); a tap still pauses or plays
            if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) nowDown[0] = ev.getX();
            if (ev.getActionMasked() == android.view.MotionEvent.ACTION_MOVE && Math.abs(ev.getX() - nowDown[0]) >= dp(24)) v.cancelLongPress();   // a slow swipe is not a long press
            if (ev.getActionMasked() != android.view.MotionEvent.ACTION_UP) return false;
            float dx = ev.getX() - nowDown[0];
            if (Math.abs(dx) < dp(48)) return false;
            NowPlaying.State s = NowPlaying.read(this);
            if (!s.show || s.radio) return false;
            v.cancelLongPress();
            v.setPressed(false);
            if ((dx > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT) == Dir.backKey()) NowPlaying.prev(this); else NowPlaying.next(this);
            return true;   // a swipe, not a tap
        });
        nowCard.setOnKeyListener((v, code, ev) -> {   // 4.4 #62: the menu key on the card: «شاشة سوداء», behind the same lock
            if (code != KeyEvent.KEYCODE_MENU) return false;
            if (ev.getAction() == KeyEvent.ACTION_UP) launchGuarded(ParentalPolicy.PILL_LISTEN, sa.urtv.home.tilawah.BlackScreenActivity.open(this), "تلاوة وأذان");
            return true;
        });
        nowCard.setOnFocusChangeListener((v, has) -> {
            if (has) { lastFocusedId = v.getId(); glideTo(0); fadeGlow(1f); }
        });
        right.now(nowCard);   // R-1515: as tall as the bar, on a panel of its own beside it
        right.clearOf(left);
        right.mains(centerPill, phonePill, kidsExitPill);   // the row is closed to these until the focus comes in (kids mode: its way out always shows)
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-2, -2, Dir.end() | Gravity.TOP);
        barLp.setMarginEnd(dp(4));   // LAYOUT.md: the bar's panel is drawn 4 dp round its buttons (PillBar): its edge, not the buttons', is on the grid
        header.addView(right, barLp);
        return header;
    }

    /** «تلاوة وأذان» opened on its adhan tab: the adhan's settings, the same screen and the same prefs as the player's. */
    private Intent adhanSettingsIntent() {
        return new Intent(this, sa.urtv.home.tilawah.MainActivity.class).putExtra(sa.urtv.home.tilawah.MainActivity.EXTRA_OPEN, "adhan");
    }

    /**
     * The screensaver's settings row «الأذان» brings the home to the front with open=adhan: the adhan settings open from here, behind the same
     * family lock as the «تلاوة وأذان» button (it asks for the PIN when that is locked), whether the button is shown or hidden.
     * The same way: open=listen («تلاوة وأذان» itself) and open=center («مركز التحكم», behind its pill's lock). An unknown word does nothing.
     */
    private void openRequested(Intent i) {
        String what = i == null ? null : i.getStringExtra("open");
        if (what == null) return;
        i.removeExtra("open");
        switch (what) {
            case "adhan":
                if (getResources().getBoolean(R.bool.show_listening)) handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, adhanSettingsIntent(), S.t("إعدادات الأذان")));
                break;
            case "photos":   // the settings' «أضف من فلاشة أو التنزيلات» under «صوري»: the photos of a stick or of Downloads, added to «صوري»
                handler.post(() -> launchGuarded(ParentalPolicy.PILL_SAVER_SETTINGS, new Intent(this, PhotoAddActivity.class), S.t("أضف من فلاشة أو التنزيلات")));   // behind the lock of the screensaver's settings
                break;
            case "voice": case "duas": case "sounds": {   // the settings' «المؤذن», «الأدعية والتذكيرات», «صوتياتي»: the تلاوة app's screens, behind the same lock as the adhan's settings
                final String cls = "voice".equals(what) ? "AdhanActivity" : "duas".equals(what) ? "DuaActivity" : "AudioActivity";
                final String shown = "voice".equals(what) ? S.t("المؤذن") : "duas".equals(what) ? S.t("الأدعية والتذكيرات") : S.t("صوتياتي");
                if (getResources().getBoolean(R.bool.show_listening))
                    handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent().setClassName(getPackageName(), "sa.urtv.home.tilawah." + cls), shown));
                break;
            }
            case "sport":   // the settings' «بطاقاتك» while the home is «الملعب» (R-1098)
                handler.postDelayed(() -> sportFromSettings(20), 500);
                break;
            case "maghrib":   // 4.5 the settings' «قبل المغرب»: behind the same lock as the adhan's settings
                if (getResources().getBoolean(R.bool.show_listening))
                    handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.MaghribActivity.class), S.t("قبل المغرب")));
                break;
            case "prayers":   // the settings' «الأذان لكل صلاة»: sound and screen for each of the five, behind the same lock as the adhan's settings
                if (getResources().getBoolean(R.bool.show_listening))
                    handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.PrayerSoundActivity.class), S.t("الأذان لكل صلاة")));
                break;
            case "ownadhan":   // 4.4 beta 4 the settings' «أذاني من ملف» (the emulator's count: inside «المؤذن» it was ~37 presses): «صوتياتي» asking for the file that becomes the adhan
                if (getResources().getBoolean(R.bool.show_listening))
                    handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.AudioActivity.class)
                        .putExtra(sa.urtv.home.tilawah.AudioActivity.EXTRA_USE, "own"), S.t("أذاني من ملف")));
                break;
            case "teach": {   // 4.4 the settings' «علّم زر جديد» and the taught buttons' rows (key = "CODE:SCAN"), behind «قفل الإعدادات»; never in kids mode
                final Intent teach = new Intent(this, TeachKeyActivity.class).putExtra(TeachKeyActivity.EXTRA_KEY, i.getStringExtra("key"));
                i.removeExtra("key");
                if (!Parental.state(this).kids) handler.post(() -> launchGuarded(ParentalPolicy.OUR_SETTINGS, teach, "أزرار الريموت"));
                break;
            }
            case "extras":   // 4.4 the settings' «إضافات تلفزيونك» under «أزرار الريموت»: the add-on's own screen, behind the same lock as the home's hint
                if (!Parental.state(this).kids) handler.post(() -> launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, Extras.intent(this, KeyButton.mayFilter() ? "settingskey" : "pin"), "إضافات تلفزيونك"));
                break;
            case "listen":   // the settings' «تلاوة وأذان» ← «افتح تلاوة وأذان»: the same as the button
                if (getResources().getBoolean(R.bool.show_listening))
                    handler.post(() -> launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.MainActivity.class), "تلاوة وأذان"));
                break;
            case "center":   // the settings' «مركز التحكم» button: the panel, behind the same lock as its pill; the focus goes back to the pill
                if (control != null && centerPill != null && !Parental.state(this).kids) {   // kids mode has no pill, so no panel either
                    final String ccview = i.getStringExtra("ccview");   // DebugControlShot only: an item or "custom" to start on
                    i.removeExtra("ccview");
                    handler.post(() -> guarded(ParentalPolicy.PILL_CENTER, null, ControlText.NAME, () -> control.open(centerAnchor(), ccview)));
                }
                break;
            default:
                break;
        }
    }

    /**
     * The phone remote asks for something (PhoneApps.EXTRA_LAUNCH): an app's package or a pill's name. It goes through the very guard a tap
     * goes through, so a locked one asks for the PIN here, on the TV; the request is only acted on for what the phone may list (an app of the
     * favourites row, one of the pills) and never twice (the extra is taken off the intent).
     */
    private void phoneRequested(Intent i) {
        if (i == null) return;
        final String t = i.getStringExtra(PhoneApps.EXTRA_LAUNCH);
        if (t == null) return;
        i.removeExtra(PhoneApps.EXTRA_LAUNCH);
        if (t.startsWith("@") && !"@parental".equals(t) && Parental.state(this).kids) return;   // kids mode shows no pills: the phone cannot open one either (its way out it can)
        handler.post(() -> {
            switch (t) {
                    case "@guests": guestsSwitch(); break;   // «وضع الضيوف» on, or off after the PIN on the TV
                case "@parental": openParental(); break;   // 4.4 beta 3: kids mode's way out from the phone; the PIN is asked on the TV
                case "@tasks": if (guests == null) launchGuarded(ParentalPolicy.PILL_TASKS, new Intent(this, TasksActivity.class), "المهام"); break;
                case "@saver": guarded(ParentalPolicy.PILL_SAVER, SAVER_PKG, "شاشة التوقف", this::startSaver); break;
                case "@inputs": if (inputsPill != null) showInputs(inputsPill.getParent() == pillRow || pills.isEmpty() ? inputsPill : pills.get(0), ParentalPolicy.PILL_INPUTS); break;   // «زر المصادر» hidden: the list from the first button
                case "@settings": launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), S.t("إعدادات التلفزيون")); break;
                case "@listen":
                    if (getResources().getBoolean(R.bool.show_listening)) launchGuarded(ParentalPolicy.PILL_LISTEN, new Intent(this, sa.urtv.home.tilawah.MainActivity.class), "تلاوة وأذان");
                    break;
                default: {
                    boolean shown = false;
                    for (String[] a : PhoneApps.apps(this)) shown |= a[0].equals(t);
                    if (shown) guarded(ParentalPolicy.REMOTE_APP, t, labelOf(t), () -> openPackage(t));
                }
            }
        });
    }

    /** TypeService.openTvSettings: the remote's Settings key was pressed in another app and the TV's settings are behind the PIN: asked here. */
    static final String EXTRA_SETTINGS_KEY = "sa.urtv.home.SETTINGS_KEY";

    /**
     * «أزرار الريموت» over another app: the add-on found the button's app behind the family PIN and opened the home with it; asked here, as for its tile,
     * then opened. Only an app one of this remote's buttons opens (given, taught, or its own), or a locked one that came to the front past us (PinWatch); an
     * intent with any other package does nothing.
     */
    private void keyAppRequested(Intent i) {
        final String pkg = i == null ? null : i.getStringExtra(ExtrasWords.EXTRA_KEY_APP);
        if (pkg == null) return;
        i.removeExtra(ExtrasWords.EXTRA_KEY_APP);
        if (WatchTime.over(this)) return;   // «وقت المشاهدة»: the moon's page is the answer, not a PIN for each app; a parent has the button on it
        if (!KeyApps.chosen(pkg) || !keyAppKnown(pkg) || !ParentalPolicy.visible(Parental.state(this), pkg)) return;
        handler.post(() -> guarded(ParentalPolicy.REMOTE_APP, pkg, labelOf(pkg), () -> openPackage(pkg)));
    }

    private boolean keyAppKnown(String pkg) {
        if (Dock.keyApps(this).containsValue(pkg) || ParentalPolicy.lockedApps(Parental.state(this)).contains(pkg)) return true;
        for (TaughtKeys.Key k : Dock.taught(this)) if (pkg.equals(k.target)) return true;
        return Arrays.asList(RemoteKeys.PACKAGES).contains(pkg);
    }

    /** 4.4 «علّم زر»: a taught button over another app that opens one of our screens; only a target some taught button has */
    private void keyTargetRequested(Intent i) {
        final String t = i == null ? null : i.getStringExtra(ExtrasWords.EXTRA_KEY_TARGET);
        if (t == null) return;
        i.removeExtra(ExtrasWords.EXTRA_KEY_TARGET);
        for (TaughtKeys.Key k : Dock.taught(this)) if (k.target.equals(t)) { handler.post(() -> openTaught(t)); return; }
    }

    /** what a taught button opens, behind the same locks as its tile or its pill; kids mode: its apps only, as on the home */
    private void openTaught(String t) {
        boolean kids = Parental.state(this).kids;
        switch (t) {
            case TaughtKeys.NONE: case TaughtKeys.HOME: return;   // on our home already
            case TaughtKeys.SETTINGS: if (!kids) launchGuarded(ParentalPolicy.REMOTE_SETTINGS, Extras.tvSettingsIntent(this), "إعدادات التلفزيون"); return;
            case TaughtKeys.CENTER: if (!kids && control != null && centerPill != null) guarded(ParentalPolicy.PILL_CENTER, null, ControlText.NAME, () -> control.open(centerAnchor())); return;
            case TaughtKeys.INPUTS: if (!kids && inputsAnchor() != null) showInputs(inputsAnchor(), ParentalPolicy.PILL_INPUTS); return;
            case TaughtKeys.WATCH: guarded(ParentalPolicy.PILL_SLEEP, null, WatchWords.NAME, this::showWatch); return;   // in kids mode too: the sheet asks the PIN itself
            default:
                if (isInstalled(t) && ParentalPolicy.visible(Parental.state(this), t)) guarded(ParentalPolicy.REMOTE_APP, t, labelOf(t), () -> openPackage(t));
        }
    }

    private void settingsKeyRequested(Intent i) {
        if (i == null || !i.getBooleanExtra(EXTRA_SETTINGS_KEY, false)) return;
        i.removeExtra(EXTRA_SETTINGS_KEY);
        final Intent tv = Extras.tvSettingsIntent(this);
        handler.post(() -> launchGuarded(ParentalPolicy.REMOTE_SETTINGS, tv, "إعدادات التلفزيون"));
    }

    /** The button is wanted: the screensaver's setting says shown, and this build has the listening part at all. */
    private boolean listenPillWanted(boolean setting) { return setting && getResources().getBoolean(R.bool.show_listening); }

    /** This build has the listening part, but its button is hidden by the setting: the app menu then has a way in. */
    private boolean listenPillHidden() {
        return getResources().getBoolean(R.bool.show_listening) && (tilawahPill == null || tilawahPill.getParent() != pillRow);
    }

    /**
     * «زر تلاوة وأذان» shown or hidden by the setting, while the screen is up (the minute tick). Hiding takes the button OUT of the row (a
     * hidden view would stop the walk along the row, which needs every sibling visible) and out of `pills`; the focus moves to the pill before
     * it. It comes back at the end of the row, where it always was. Nothing else changes: the adhan, its bar, the card and the Quran stay.
     */
    private void applyListenPill(boolean setting) {
        if (tilawahPill == null || pillRow == null) return;
        boolean want = listenPillWanted(setting), has = tilawahPill.getParent() == pillRow;
        if (want == has) return;
        if (want) {
            pillRow.addView(tilawahPill, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));
            pills.add(tilawahPill);
        } else {
            boolean hadFocus = tilawahPill.hasFocus();
            pills.remove(tilawahPill);
            pillRow.removeView(tilawahPill);
            if (hadFocus && !pills.isEmpty()) pills.get(pills.size() - 1).requestFocus();
        }
        wireFocus();   // the row changed: up/down from the pills follow it
    }

    /**
     * «زر المهام» shown or hidden by the screensaver's setting, while the screen is up (the minute tick), the way «زر تلاوة وأذان» is: taken
     * OUT of the row and out of `pills` (never just hidden: the walk along the row needs every sibling visible), the focus to the pill before
     * it; it comes back where it always was, right after «المصادر». Only with the screensaver app here (the list lives in it). The tasks, the
     * «المهام» card and the phone's way in do not change.
     */
    private void applyTasksPill(boolean setting) {
        if (tasksPill == null || pillRow == null || inputsPill == null) return;
        boolean has = tasksPill.getParent() == pillRow;
        if (setting == has) return;   // as it should be: the package manager is not asked every minute
        boolean want = setting && isInstalled(SAVER_PKG);
        if (want == has) return;
        if (want) {
            boolean inputsIn = inputsPill.getParent() == pillRow;   // «زر المصادر» hidden: «المهام» first, after «يُتلى الآن» (child 0)
            pillRow.addView(tasksPill, inputsIn ? pillRow.indexOfChild(inputsPill) + 1 : 1, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));
            pills.add(inputsIn ? pills.indexOf(inputsPill) + 1 : 0, tasksPill);
        } else {
            boolean hadFocus = tasksPill.hasFocus();
            pills.remove(tasksPill);
            pillRow.removeView(tasksPill);
            if (hadFocus) { if (inputsPill.getParent() == pillRow) inputsPill.requestFocus(); else if (!pills.isEmpty()) pills.get(0).requestFocus(); }
        }
        wireFocus();   // the row changed: up/down from the pills follow it
    }

    // [updates bell]
    /**
     * «جرس التحديثات» in or out of the row, with the minute tick (and so on every return to the front); the source is asked on a return and
     * at most every 6 hours after that (UpdatesBell), and only while the setting is on, the store is here and may be opened, and it is not
     * kids mode. Like the «تلاوة» button it is taken out of the row and out of `pills`, never just hidden, so the walk along the row and
     * wireFocus stay right; it joins at the end of the row.
     */
    private void applyUpdateBell(boolean setting) {
        if (bellPill == null || pillRow == null) return;
        boolean force = bellForce;
        bellForce = false;
        ParentalPolicy.State family = Parental.state(this);
        boolean usable = !family.kids && ParentalPolicy.visible(family, UpdatesBell.PLAY_STORE) && isInstalled(UpdatesBell.PLAY_STORE);
        UpdatesBell.Evidence e = setting && usable ? updatesBell.evidence(force, SystemClock.elapsedRealtime()) : UpdatesBell.Evidence.UNKNOWN;
        boolean want = UpdatesBell.shown(setting, family.kids, usable, e), has = bellPill.getParent() == pillRow;
        if (want == has) return;
        if (want) {
            pillRow.addView(bellPill, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));
            pills.add(bellPill);
        } else {
            boolean hadFocus = bellPill.hasFocus();
            pills.remove(bellPill);
            pillRow.removeView(bellPill);
            if (hadFocus && !pills.isEmpty()) pills.get(pills.size() - 1).requestFocus();
        }
        wireFocus();
    }

    // ---- «مركز التحكم»: the pill's row membership and what the panel may ask of this screen

    /** Kids mode has no «مركز التحكم»: neither its pill nor its panel (the other pills' functions stay behind their locks, outside kids mode). */
    private boolean centerWanted() { return !Parental.state(this).kids && !hiddenQuick.contains("center"); }

    /** 4.6 «تنظيف»: only when the person turned it on, never for children or guests, nor in «الوضع البسيط» */
    private boolean cleanPillWanted() { return TvCleaner.pill(this) && !Parental.state(this).kids && guests == null && !cleanShown; }

    /** R-1755: the home's first screen is what the person looks at now */
    boolean cleanLineHere() { return resumed && hasWindowFocus() && cleanPillWanted() && !Guests.on(this) && overHome() == OverHome.HOME && scroll.getScrollY() <= dp(60); }

    /** where the line of «تنظيف» stands: over the cards of the row (it hides them whole while it shows), else a strip right above the favourites. In the window's px */
    android.graphics.RectF cardsPlace() {
        float w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        android.graphics.RectF r = new android.graphics.RectF();
        int[] at = new int[2];
        if (homeCard != null && homeCard.inRow()) for (View v : homeCard.targets()) if (v.getWidth() > 0 && v.isShown()) { v.getLocationInWindow(at); r.union(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight()); }
        if (r.width() > w * 0.6f && r.height() < h * 0.4f && r.top > h * 0.2f) return r;
        float low = h * 0.77f, left = w * 0.0974f, right = w * 0.9026f;
        if (dockRow != null && dockRow.getHeight() > 0) { View tray = dockRow.getParent() instanceof View ? (View) dockRow.getParent() : dockRow; tray.getLocationInWindow(at); if (at[1] > h * 0.4f && at[1] < h * 0.9f) { low = at[1] - h * 0.026f; left = Math.min(left, at[0]); right = Math.max(right, at[0] + tray.getWidth()); } }   // never narrower than the row under it: it would cut the name over a tile in two
        android.graphics.RectF line = new android.graphics.RectF(left, low - h * 0.117f, right, low);
        if (!r.isEmpty() && r.height() < h * 0.2f && r.top > h * 0.5f) line.union(r);   // one card alone is covered whole: no strip of it shows over the line
        return line;
    }

    /** the quick buttons hidden in the settings (#52), read with the minute tick */
    private final java.util.Set<String> hiddenQuick = new java.util.HashSet<>();

    /**
     * The pill comes into the row or leaves it as kids mode changes (the minute tick and a return to the home): it goes out of the row and out
     * of `pills` like the «تلاوة وأذان» one (a hidden view would stop the walk), before the «تلاوة وأذان» pill when that is in the row.
     */
    private void applyCenterPill() {
        if (centerPill == null || pillRow == null) return;
        applyKidsExit();
        boolean want = centerWanted(), has = centerPill.getParent() == pillRow;
        if (want == has) return;
        if (want) {
            int at = quickIndex(cleanPill, marketsPill, matchesPill, phonePill, updatePill, tilawahPill);   // before «الأسواق» and «المباريات» (and «تلاوة وأذان»): where it always was
            pills.add(at, centerPill);
            pillRow.addView(centerPill, at + 1, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));   // child 0 is «يُتلى الآن»
        } else {
            control.dismiss();
            boolean hadFocus = centerPill.hasFocus();
            int at = pills.indexOf(centerPill);
            pills.remove(centerPill);
            pillRow.removeView(centerPill);
            if (hadFocus && !pills.isEmpty()) pills.get(Math.max(0, Math.min(at, pills.size()) - 1)).requestFocus();
        }
        wireFocus();
    }

    /** 4.4 beta 3: kids mode's way out is a button in the row while kids mode is on (never a dead end); gone when it is off */
    private void applyKidsExit() {
        if (kidsExitPill == null || pillRow == null) return;
        boolean want = Parental.state(this).kids, has = kidsExitPill.getParent() == pillRow;
        if (want == has) return;
        if (want) {
            pills.add(0, kidsExitPill);
            pillRow.addView(kidsExitPill, 1, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));   // the first button (child 0 is «يُتلى الآن»)
        } else {
            boolean hadFocus = kidsExitPill.hasFocus();
            pills.remove(kidsExitPill);
            pillRow.removeView(kidsExitPill);
            if (hadFocus && !pills.isEmpty()) pills.get(0).requestFocus();
        }
        wireFocus();
    }

    private static final int NET_ICON = 22, NET_OFFLINE = 0xFFFF6B5E;   // dp; the offline colour
    private int netShown = -1, netInk;   // what the Wi-Fi mark shows now
    private static final NetSign netSign = new NetSign();   // of the process: a home made again knows what the last one knew (the UI thread only)

    /** C15: the Wi-Fi icon says whether the TV is online (a wired TV counts as online too), with the minute tick */
    private void updateNetIcon() {
        if (netIcon == null) return;
        if (DebugFlags.on(this, "nowifimark")) { netIcon.setVisibility(View.GONE); return; }   // a tester's switch
        final int net = NetGateAndroid.network(this);
        boolean online = netSign.online(net != NetGateAndroid.NONE, net == NetGateAndroid.VALIDATED, NetGateAndroid.validates(this, net), System.currentTimeMillis() > IftarPlan.CLOCK_FLOOR, SystemClock.elapsedRealtime());   // 4.5: the router is on with its line cut (NetSign); Android's own word, nothing is asked by us
        int ink = online ? palette().soft : NET_OFFLINE;   // the look's secondary ink; red when the TV is off the network
        if (netShown == (online ? 1 : 0) && netInk == ink) return;   // unchanged: nothing is touched, nothing is redrawn (it runs with every tick)
        netShown = online ? 1 : 0; netInk = ink;
        netIcon.setImageResource(online ? R.drawable.ic_wifi : R.drawable.ic_wifi_off);
        netIcon.setColorFilter(ink);
        netIcon.setAlpha(online ? 1f : 0.85f);
    }

    /** where a quick button comes back in the row: before the first of the buttons that follow it which is in the row, else at the end */
    private int quickIndex(View... later) {
        int at = pills.size();
        for (View l : later) if (l != null && pills.contains(l)) at = Math.min(at, pills.indexOf(l));
        return at;
    }

    /** «الأسواق» and «المباريات» in or out of the row by the setting (#52): out of the row and out of `pills` (a hidden view would stop the walk), back before the buttons that follow them */
    private void applyQuickPill(View p, boolean want, View... later) {
        if (p == null || pillRow == null) return;
        boolean has = p.getParent() == pillRow;
        if (want == has) return;
        if (want) {
            int at = quickIndex(later);
            pills.add(at, p);
            pillRow.addView(p, at + 1, sideLlp(-2, dp(Pill.HEIGHT), 0, 0, dp(Pill.GAP), 0));   // child 0 is «يُتلى الآن»
        } else {
            boolean hadFocus = p.hasFocus();
            int at = pills.indexOf(p);
            pills.remove(p);
            pillRow.removeView(p);
            if (hadFocus && !pills.isEmpty()) pills.get(Math.max(0, Math.min(at, pills.size()) - 1)).requestFocus();
        }
        wireFocus();
    }

    /** OK on the bell: the Play Store's updates screen (its own «my apps» link), else the store itself. */
    private void openUpdates() {
        for (String uri : UpdatesBell.OPEN_URIS) {
            Intent i = uri == null ? getPackageManager().getLeanbackLaunchIntentForPackage(UpdatesBell.PLAY_STORE)
                    : new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(UpdatesBell.PLAY_STORE);
            if (i == null || (uri != null && getPackageManager().resolveActivity(i, 0) == null)) continue;
            if (launch(i)) return;
        }
    }
    // [/updates bell]

    // ---- R-1562 «شكل الشاشة»: the choices of the one look, over the home that follows them

    private RoomBox roomBox;

    /** the look is the person's own now and its app knows the choices: not in the simple mode, for the guests or the children */
    private boolean roomy() { return couch != null && lastCfg != null && lastCfg.room != null && !cleanShown && guests == null && lookPreview == null && !Parental.state(this).kids; }

    private void openRoom() {
        if (!roomy() || centerPill == null || isFinishing() || isDestroyed() || roomBox != null && roomBox.showing()) return;
        roomBox = new RoomBox(this, new RoomBox.Host() {
            @Override public CouchGlass glass() { return couch == null ? null : couch.glass; }
            @Override public void drawn(ConfigSnapshot cfg) { updateClock(cfg); if (homeCard != null && resumed) homeCard.refresh(); }
            @Override public Typeface font(String family) { return MainActivity.this.font(family); }
            @Override public void closed() {
                roomBox = null;
                if (centerPill != null) centerPill.lit(false);
                if (pillBar != null && !cleanShown) { pillBar.lock(false); if (pillRow.hasFocus()) pillBar.focusInside(true); }
            }
        }, lastCfg);
        if (roomBox.show(centerPill)) { pillBar.lock(true); centerPill.lit(true); }   // the row stays closed under it, so the home is seen as it will be
        else roomBox = null;
    }

    private ControlCenter.Host controlHost() {
        return new ControlCenter.Host() {
            @Override public void launchGuarded(int path, Intent i, String name) { MainActivity.this.launchGuarded(path, i, name); }
            @Override public void launchFirstGuarded(int path, java.util.List<Intent> tries, String name) { MainActivity.this.launchFirstGuarded(path, tries, name); }
            @Override public void openSaver() { guarded(ParentalPolicy.PILL_SAVER, SAVER_PKG, "شاشة التوقف", MainActivity.this::startSaver); }   // OK starts it, as optimize/start-saver.sh --preview does
            @Override public void openSaverSettings() { guarded(ParentalPolicy.PILL_SAVER_SETTINGS, SAVER_PKG, "شاشة التوقف", () -> openPackage(SAVER_PKG)); }   // a long OK: its settings
            @Override public void openOurSettings() { MainActivity.this.openOurSettings(false); }
            @Override public void openSettings() { openSettingsScreen(); }
            @Override public void openCity() { MainActivity.this.openCity(); }
            @Override public void openGames() { if (guests != null) guestGames(); else MainActivity.this.openOurSettings(false, "games"); }
            @Override public void openMatches() { launchGuarded(ParentalPolicy.WIDGET_MATCHES, new Intent(MainActivity.this, MatchesActivity.class), "المباريات"); }
            @Override public String city() {
                String[] zone = lastCfg == null || !lastCfg.cityChosen ? null : lastCfg.cityZone();
                return zone == null ? "" : S.tv(zone[0]);
            }
            @Override public Bitmap photo() { return shownPhoto(); }
            @Override public boolean scene() { return scenePicture() != null; }
            @Override public void saverPhoto(int w, java.util.function.Consumer<Bitmap> to) { MainActivity.this.saverPhoto(w, to); }
            @Override public void match(java.util.function.Consumer<ControlMatch> to) { if (homeCard == null) to.accept(null); else homeCard.ask(ControlMatch.ASK, v -> to.accept(ControlMatch.read(v))); }
            @Override public void crests(boolean may, java.util.function.Consumer<String> to) { if (homeCard == null) to.accept(null); else homeCard.ask(ControlMatch.large(may), to::accept); }
            @Override public boolean guestsOn() { return Guests.on(MainActivity.this); }
            @Override public void guests() { guestsSwitch(); }
            @Override public void openGuests() { openGuestsPage(); }
            @Override public void openAsleep() { launch(new Intent(MainActivity.this, AsleepActivity.class)); }
            @Override public String updateLine() { return MainActivity.this.buildMismatchLine(); }
            @Override public void openUpdate() { launchGuarded(ParentalPolicy.PILL_UPDATES, new Intent(MainActivity.this, UpdateActivity.class), "تحديث تلفزيوني"); }
            @Override public boolean roomHere() { return roomy(); }
            @Override public void openRoom() { guarded(ParentalPolicy.OUR_SETTINGS, null, RoomPlan.TITLE, MainActivity.this::openRoom); }
            @Override public void openSleep(View anchor) { guarded(ParentalPolicy.PILL_SLEEP, null, WatchWords.NAME, () -> showWatch()); }
            @Override public boolean saverInstalled() { return isInstalled(SAVER_PKG); }
            @Override public long[] adhanTimes() {   // 4.3.3 «الأذان والإقامة»: the adhan bar's own times
                if (lastCfg == null) return null;
                try {
                    sa.urtv.home.tilawah.DayParts d = sa.urtv.home.tilawah.DayParts.now(MainActivity.this, lastCfg.placeFragment(), lastCfg.placeTicket());
                    return new long[] {d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha, d.friday ? 1 : 0};
                } catch (RuntimeException e) { return null; }
            }
            @Override public String clock(long ms) { return cityClock(ms); }
            @Override public Typeface font(String family) { return MainActivity.this.font(family); }
        };
    }

    /** the picture on the screen now: the couch's or the TV look's own, a scene's, or the photo; null when there is none (the look's colour) */
    private Bitmap shownPhoto() {
        Bitmap b = scenePicture();
        Drawable d = b != null || wallFront == null ? null : wallFront.getDrawable();
        if (d instanceof BitmapDrawable) b = ((BitmapDrawable) d).getBitmap();
        return b == null || b.isRecycled() ? null : b;
    }

    /** the scene on the home (كنبة, tvOS, «الآفاق»), null while one of its wall photos shows */
    private Bitmap scenePicture() {
        Bitmap b = stage() != null ? stage().picture() : null;
        return b == null && scenesOn && sceneHome != null ? sceneHome.picture() : b;
    }

    /**
     * R-1072 the screensaver's picture on its block: one of the photos both it and the home show, already on this TV (kept from the network, else in the app),
     * another one than the home shows now, a new one each hour; read small and off the main thread, nothing asked of the network or of the screensaver's
     * process. Whoever has their own photo on the home sees that one: their choice may be theirs alone.
     */
    private void saverPhoto(int w, java.util.function.Consumer<Bitmap> to) {
        final Bitmap theirs = wallShownKey != null && wallShownKey.startsWith("own:") ? shownPhoto() : null;
        if (theirs != null) { to.accept(theirs); return; }
        final String now = wallShownKey;
        final long hour = System.currentTimeMillis() / 3_600_000L;
        new Thread(() -> {
            Bitmap b = null;
            try {
                List<Source> all = new ArrayList<>();
                java.io.File[] kept = new java.io.File(getFilesDir(), "photos").listFiles((d, n) -> n.endsWith(".jpg") && !("photo:" + n).equals(now));
                if (kept != null) { Arrays.sort(kept); for (java.io.File f : kept) all.add(() -> new java.io.FileInputStream(f)); }
                if (all.isEmpty()) for (String n : wallpapers) if (!("bundled:wallpapers/" + n).equals(now)) all.add(() -> getAssets().open("wallpapers/" + n));
                if (!all.isEmpty()) b = decode(all.get((int) (hour % all.size())), w);
            } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }   // no picture: the block keeps its dark ground and its clock
            final Bitmap got = b;
            runOnUiThread(() -> to.accept(got));
        }, "saver-photo").start();
    }
    // ---- end «مركز التحكم»

    /** Shows or hides the «يُتلى الآن» card by what «تلاوة» is doing: a surah or a station (playing or paused), else nothing. */
    private void updateNowPlaying() {
        if (nowCard == null) return;
        if (cleanShown) { nowCard.setVisibility(View.GONE); return; }   // «الوضع البسيط»
        if (ConfigSnapshot.ui(this).partOff("tilawah")) { nowCard.setVisibility(View.GONE); return; }   // 4.4 «أجزاء UrTV»: تلاوة وأذان off
        NowPlaying.State s = NowPlaying.read(this);
        long now = System.currentTimeMillis();
        nowPausedSince = NowCardRule.pausedSince(s.show, s.playing, nowPausedSince, now);   // 4.4 beta 4: paused for 10 minutes, the card goes (the clock's tick looks again every minute)
        if (!NowCardRule.visible(s.show, s.playing, nowPausedSince, now)) {
            if (nowCard.getVisibility() == View.VISIBLE && nowCard.hasFocus() && !pills.isEmpty()) pills.get(0).requestFocus();   // it went with the playback
            nowCard.setVisibility(View.GONE);
            return;
        }
        nowCard.bind(s);
        nowCard.setVisibility(View.VISIBLE);
    }

    /** Pill button: its icon only; the one with the focus widens to show its name (see Pill). */
    private Pill pill(String label, int icon) {
        Pill p = new Pill(this, label, icon, font("sans-serif-medium"));
        p.setId(View.generateViewId());
        p.setOnFocusChangeListener((v, has) -> {
            if (has) {
                lastFocusedId = v.getId(); lastPillId = v.getId(); glideTo(0); fadeGlow(1f);
                if (homeCard != null && pillBar != null && pillBar.stays(v)) for (View card : homeCard.targets()) card.setNextFocusUpId(v.getId());   // up from the «المهام» (or stocks) card goes back to the pill it came from
            }
        });
        return p;
    }

    // ---------------------------------------------------------------- apps

    /** One small thread loads the apps' names, banners and glow colours, so the first frame (the clock, the pills, the wallpaper) never waits for them. */
    private final java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile int appsGen;   // (read by the loader too) each buildApps() is a new generation: an older load that finishes late is dropped
    private boolean appsShown, entranceDue;
    static final int BATCH_ROWS = 2;   // grid rows added per pass of the UI thread

    private int dockRetries;
    /** R-717: the apps' list failed this many times in a row; how often and how soon it is asked again */
    private volatile int listFails;
    private static final int LIST_TRIES = 10;
    private static final long LIST_AGAIN_MS = 3_000;
    private final Runnable dockRetry = () -> { if (!isDestroyed() && !isFinishing()) retryApps(); };

    /** R-770: never under a person who is arranging the favourites or the apps (a build drops an order that is not saved, R-635): asked again a little later, until they are done */
    private void retryApps() {
        if (edit != null || appsEdit != null) handler.postDelayed(dockRetry, LIST_AGAIN_MS);
        else buildApps();
    }

    /** 4.5 the last buildApps' row is shown (HomeLook waits for it: a new way of the apps is never seen half built) */
    private int appsShownGen;
    private boolean appsSettled() { return appsShownGen == appsGen; }

    private void buildApps() {
        if (edit != null) abandonEdit();
        if (appsEdit != null) abandonAppsEdit();   // the grid it edits is stale: nothing saved, as «تعديل المفضلة»
        relightOwed = false;
        gridDone = false;
        PackageManager pm = getPackageManager();
        android.content.pm.ChangedPackages changed = pm.getChangedPackages(packageSeq);
        if (changed != null) { packageSeq = changed.getSequenceNumber(); artCache.evictAll(); }   // an app may have a new icon
        final int gen = ++appsGen;
        final String[] wanted = dockApps.clone();
        if (loader.isShutdown()) return;
        loader.execute(() -> {
            IconStore.warm(this);   // R-1086: the person's pictures, once, here on the loader
            if (FavBar.ICONS.equals(appsLook)) loadFaces(getPackageManager());   // 4.4 beta 4: couch-tv's faces, once, here on the loader
            final List<App> all;
            try { all = loadApps(wanted, gen); }
            catch (RuntimeException | LinkageError | OutOfMemoryError e) {   // R-717: the list itself failed (the TV's package manager was busy): asked again, a home without its apps is not one
                android.util.Log.w("UrTVHome", "the apps could not be listed: " + e.getClass().getName());
                if (gen == appsGen && listFails++ < LIST_TRIES) handler.postDelayed(dockRetry, LIST_AGAIN_MS);
                return;
            }
            listFails = 0;
            if (all == null) return;   // a newer build was asked meanwhile: it is next on this thread
            runOnUiThread(() -> { if (gen == appsGen && !isDestroyed()) showApps(all, wanted, gen); });
        });
    }

    /**
     * 4.4 speed 2: the apps' way, the light and the layout the first build is made for, from the answer in memory or the one kept on disk (never a query), before
     * it is asked: the first updateClock then finds nothing changed and the row is built once, not again for the way, the glass bar's size, the light and «كنبة»'s gear.
     */
    private void firstLook() {
        ConfigSnapshot k = ConfigSnapshot.known();
        if (k == null) k = ConfigSnapshot.ui(this);
        k = simple(k);
        cleanShown = CleanMode.shown(this);
        cleanOwn = cleanShown && !k.simple;   // the row is built once, for this home, and the cards' page is never made
        simpleApps = fewApps(k);
        if (cleanShown && homeCard != null) homeCard.hide(true);
        lookNow = k.look();
        iconsCalm = CalmIcon.on(k.fragment);
        lightNow = GlassSource.light(this);   // what the home last showed; applyLook still paints everything (paletteLook is null) and builds again only if it was wrong
        appsCouch = "couch".equals(k.homeLayout);
        if (couchTick(k)) { ownLight(lightNow); lightNow = false; }   // «كنبة»: its whole look before the row is built (its tray, its gear, its light), so the first minute finds nothing to turn
        glassK = FavBar.sized(k.glassSize);
        glassRowsN = FavBar.glassRowsFit(getResources().getDisplayMetrics().heightPixels, glassK, FavBar.glassRows(k.glassRows));
        appsZoom = FavBar.zoom(k.appsStyle);
        appsLook = ownWay(k);
        if (tv != null || !FavBar.TILES.equals(appsLook)) applyAppsLook();
    }

    /** Off the main thread: every launchable app with its label, art and colour (nothing here touches a view); null when a newer build was asked meanwhile. */
    private List<App> loadApps(String[] wanted, int gen) {
        PackageManager pm = getPackageManager();
        List<App> out = new ArrayList<>();
        Map<String, String> given = AppNames.given(this);   // names the owner's agent set (dock.sh name)
        ParentalPolicy.State family = Parental.state(this);   // «وضع الأطفال»: only the allowed apps, when it is on
        for (ResolveInfo ri : Dock.catalogue(this)) {
            if (gen != appsGen) return null;   // its result would be dropped: the newer build starts now, not after this one
            ActivityInfo ai = ri.activityInfo;
            if (!ParentalPolicy.visible(family, ai.packageName)) continue;
            App app;
            try {
                app = appOf(ri, pm, given);   // its art only for an app that shows
                if (FavBar.GLASS.equals(appsLook) || FavBar.SQUARES.equals(appsLook)) glassIcon(app, ri, pm);   // R-1494 «tvOS»: the same pictures
            } catch (RuntimeException | LinkageError | OutOfMemoryError e) {   // R-717: one app's picture that cannot be read (broken, or far too big) ended the whole home at every start: that app has its letter
                android.util.Log.w("UrTVHome", "an app's picture could not be read: " + e.getClass().getName());
                app = lettered(ri, given);
            }
            if (app != null) out.add(calm(app, ri, pm));
        }
        for (String w : wanted) {   // an input the owner put in the favourites («أسماء المصادر»): a tile of its own (InputFav)
            App in = InputFav.isInput(w) ? inputApp(w) : null;
            if (in != null) out.add(calm(in, null, pm));
        }
        if (Dock.gamesHere(this)) {   // «الألعاب»: in the row where it stands, else with «كل التطبيقات»
            try { out.add(calm(gamesApp(), null, pm)); } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.w("UrTVHome", "the games' picture could not be read: " + e.getClass().getName()); }
        }
        return out;
    }

    /**
     * 4.4 «ألوان الأيقونات»: the app's pictures in the one calm form (CalmIcon), made here on the loader once and kept as the others are. The picture the
     * person gave an app is theirs: it stays. A banner that is a scene: the app's icon and its name in its place, else the banner without its colours.
     */
    private App calm(App a, ResolveInfo ri, PackageManager pm) {
        if (!iconsCalm || a == null || IconStore.stamp(this, a.pkg) != 0) return a;
        try {
            String key = "c:" + a.pkg + ":" + a.label + ":" + S.en() + ":" + (a.monogram && lightNow);
            Drawable wide = artCache.get(key);
            if (wide == null) {
                wide = calmArt(a.art, false);
                if (wide == null && ri != null && a.isBanner) wide = calmArt(composeTile(sharpIcon(ri, pm), a.label), false);
                if (wide == null) wide = calmArt(a.art, true);
                if (wide != null) artCache.put(key, wide);
            }
            Drawable square = a.icon == null ? null : artCache.get(key + ":" + appsLook);
            if (square == null && a.icon != null) {
                square = calmArt(a.icon, false);
                if (square == null) square = calmArt(a.icon, true);
                if (square != null) artCache.put(key + ":" + appsLook, square);
            }
            if (wide == null || a.icon != null && square == null) return a;
            a.art = wide;
            a.icon = square;
            a.calm = a.composed = true;
            a.iconComposed = square != null;
            a.color = 0xFF9AA0A8;   // the light under it has no colour of its own either
        } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.w("UrTVHome", "an app's calm picture could not be made: " + e.getClass().getName()); }
        return a;
    }

    private Drawable calmArt(Drawable d, boolean grey) {
        if (d == null) return null;
        Bitmap b = GlassArt.bitmapOf(d, 480);
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int[] out = grey ? CalmIcon.grey(px, w, h) : CalmIcon.calm(px, w, h);
        return out == null ? null : new BitmapDrawable(getResources(), Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888));
    }

    /** «الألعاب» as a tile (GamesTile): a joystick with its name on a wide tile, alone in a square (GamesMark); a screen reader hears the name */
    private App gamesApp() {
        App a = new App();
        a.pkg = GamesTile.PKG;
        a.label = S.t("الألعاب");
        a.category = Intent.CATEGORY_LEANBACK_LAUNCHER;
        a.color = GamesTile.COLOR;
        a.composed = a.iconComposed = true;
        boolean glass = FavBar.GLASS.equals(appsLook) || FavBar.SQUARES.equals(appsLook), square = glass || !FavBar.TILES.equals(appsLook) && !FavBar.BANNERS.equals(appsLook);
        a.art = games("games:", a.label, false);
        if (square) a.icon = games(glass ? "games:g:" + squareArt() + ":" : "games:q:", null, glass);
        return a;
    }

    /** the tile's picture, made once for the language: wide with the name, or a square (the glass look's squircle) */
    private Drawable games(String key, String name, boolean glass) {
        String k = key + (S.en() ? "en" : "ar");
        Drawable d = artCache.get(k);
        if (d == null) artCache.put(k, d = gamesArt(name, glass));
        return d;
    }

    /** as big as a composed icon's (composeTile) */
    private Drawable gamesArt(String name, boolean glass) {
        int w = Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f), h = name == null ? w = Math.min(w, 320) : w * 9 / 16;
        Bitmap tile = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        GamesMark.tile(new Canvas(tile), w, h, name, font("sans-serif-medium"), font("display"));
        Drawable d = new BitmapDrawable(getResources(), tile);
        return glass ? new BitmapDrawable(getResources(), GlassArt.appIcon(d, squareArt())) : d;
    }

    /** R-717: the app with its letter only; null when even that fails */
    private App lettered(ResolveInfo ri, Map<String, String> given) {
        try {
            App a = new App();
            a.pkg = ri.activityInfo.packageName;
            a.label = AppNames.label(this, ri, given);
            a.component = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            a.category = Dock.isTv(ri) ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER;
            a.kind = ri.activityInfo.applicationInfo.category;
            return monogramApp(a);
        } catch (RuntimeException | OutOfMemoryError e) { return null; }
    }

    /**
     * A favourite input as a tile: its name (the owner's, else the CEC device's, else the TV's), the sources icon composed on a tile as an app
     * with no banner is. Null when the TV no longer reports it (it keeps its place, as an app that is gone for now). On the loading thread.
     */
    private App inputApp(String entry) {
        if (InputFav.GUESTS.equals(entry)) return tileApp(entry, S.t("وضع الضيوف"), R.drawable.ic_guests);
        String id = InputFav.idOf(entry);
        TvInputInfo found = null;
        try {
            for (TvInputInfo t : InputLabels.reported(this)) if (InputLabels.key(t).equals(id)) { found = t; break; }
        } catch (RuntimeException e) {
            return null;
        }
        return found == null ? null : tileApp(entry, InputLabels.label(this, found, InputLabels.given(this)), R.drawable.ic_input);
    }

    /** a tile of ours in the favourites: its name and its mark on a tile, as an app with no banner is */
    private App tileApp(String entry, String label, int mark) {
        App a = new App();
        a.pkg = entry;
        a.label = label;
        a.category = Intent.CATEGORY_LEANBACK_LAUNCHER;
        Drawable icon = getDrawable(mark);
        Drawable t = composeTile(icon);
        a.art = t != null ? t : icon;
        a.composed = t != null;
        boolean squares = FavBar.SQUARES.equals(appsLook);
        if (FavBar.ICONS.equals(appsLook) || FavBar.GLASS.equals(appsLook) || squares) {
            int side = squares ? squareArt() : Math.round(getResources().getDisplayMetrics().heightPixels * FavBar.ICON / 1080f * FavBar.ROOM_SCALE);
            Drawable q = composeTile(getDrawable(mark), side, side);
            a.icon = q != null ? q : icon;
            a.iconComposed = q != null;
        }
        a.color = sampleColor(entry, a.art);
        return a;
    }

    /** OK on a favourite input: that input, behind the same family lock as the «المصادر» button (it is the same switch). */
    private void openFavouriteInput(App app) {
        if (InputFav.GUESTS.equals(app.pkg)) { if (guests != null) guestsFront(true); else guestsSwitch(); return; }   // «وضع الضيوف» in the favourites: one press
        String id = InputFav.idOf(app.pkg);
        guarded(ParentalPolicy.PILL_INPUTS, null, app.label, () -> {
            for (TvInputInfo t : InputLabels.reported(this)) {
                if (!InputLabels.key(t).equals(id)) continue;
                if (t.getType() == TvInputInfo.TYPE_TUNER) openLiveTv(); else openPassthroughInput(t);
                return;
            }
            Say.make(this, S.t("التلفزيون ما عاد يعرض هذا المصدر"), Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * 4.5 «زجاجي»: the person's own icon (IconStore), else the app's icon as a smooth squircle (GlassArt), cached by package and the kept icon. Only
     * from loadApps, the loader's thread (a file and a render: never on the main thread; one app brought back on it shows in the grid, which has no glass).
     */
    /** the side of a smooth square's picture: the biggest it is ever drawn, the glass bar's at 150 % or «tvOS»'s icon in focus */
    private int squareArt() { return FavBar.SQUARES.equals(appsLook) ? bar(TvosPlan.ART) : FavBar.glassCell(getResources().getDisplayMetrics().heightPixels, 1.5f); }

    private void glassIcon(App a, ResolveInfo ri, PackageManager pm) {
        int size = squareArt();   // made once at the biggest size, drawn smaller
        String key = "g:" + size + ":" + (a.monogram ? lightNow + ":" + a.label + ":" : "") + a.pkg + ":" + IconStore.stamp(this, a.pkg);
        a.icon = artCache.get(key);
        if (a.icon != null) return;
        Bitmap own = IconStore.read(this, a.pkg);
        if (own == null && OwnArt.is(a.pkg)) own = GlassArt.appIcon(OwnArt.square(this, size, 0), size);   // R-1063
        boolean bare = own == null && (AppArt.bare(ri) || AppArt.isDefault(pm, ri.loadIcon(pm)));   // LAYOUT.md §8: never the system's robot
        artCache.put(key, a.icon = new BitmapDrawable(getResources(), own != null ? own : bare ? GlassArt.appIcon(AppArt.monogram(this, a.label, size, size, lightNow), size) : GlassArt.appIcon(ri.loadIcon(pm), size)));
    }

    /** One app's name, art and colour (off the main thread for the whole list; on it for the one app «المخفية» brings back). */
    /** 4.4 beta 4: couch-tv's faces (CouchFaces) of the installed apps, decoded once on the apps' loader thread, never on the UI thread; appOf only reads them */
    private final java.util.Map<String, android.graphics.Bitmap> faces = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean facesRead;

    private void loadFaces(PackageManager pm) {
        if (facesRead) return;
        facesRead = true;
        for (String[] f : CouchFaces.FACES) {
            try { pm.getPackageInfo(f[0], 0); } catch (PackageManager.NameNotFoundException e) { continue; }   // only an installed app
            try (java.io.InputStream in = getAssets().open(CouchFaces.asset(f[1]))) {
                android.graphics.Bitmap fb = android.graphics.BitmapFactory.decodeStream(in);
                if (fb != null) faces.put(f[0], fb);
            } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
        }
    }

    private App appOf(ResolveInfo ri, PackageManager pm, Map<String, String> given) {
        ActivityInfo ai = ri.activityInfo;
        App a = new App();
        a.pkg = ai.packageName;
        a.label = AppNames.label(this, ri, given);
        a.component = new ComponentName(ai.packageName, ai.name);
        a.category = Dock.isTv(ri) ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER;
        a.kind = ai.applicationInfo.category;
        if (ownArt(a)) return a;   // R-1086: the person's picture before the app's own, in every look
        boolean drawn = OwnArt.is(a.pkg);   // R-1063: our own drawing for it, on the wide tile and the square
        boolean arabic = S.en() && AppNames.SAVER.equals(a.pkg);   // R-1362: our screensaver's picture says «شاشة التوقف»: in English its icon and its English name
        Drawable banner = arabic ? null : artCache.get("b:" + a.pkg);
        if (banner == null && drawn) artCache.put("b:" + a.pkg, banner = OwnArt.wide(this, Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f)));
        if (banner == null && !arabic) {
            banner = ai.loadBanner(pm);
            if (banner == null) banner = ai.applicationInfo.loadBanner(pm);
            if (banner != null) artCache.put("b:" + a.pkg, banner = fitted(banner, true));
        }
        a.isBanner = banner != null;
        if (banner == null && (AppArt.bare(ri) || AppArt.isDefault(pm, ri.loadIcon(pm)))) return monogramApp(a);   // LAYOUT.md §8: never the system's robot
        Drawable raw = null;
        if (banner != null) a.art = banner;
        else {
            a.art = artCache.get("i:" + a.pkg);
            if (a.art == null) artCache.put("i:" + a.pkg, a.art = fitted(raw = ri.loadIcon(pm), false));
        }
        if (FavBar.ICONS.equals(appsLook)) {   // B: the launcher icon even where there is a banner, cached and sized as the art (fitted)
            if (!a.isBanner) a.icon = a.art;
            else {
                a.icon = artCache.get("i:" + a.pkg);
                if (a.icon == null) artCache.put("i:" + a.pkg, a.icon = fitted(ri.loadIcon(pm), false));
            }
            // 4.4 beta 2 (the owner, build 570: small logos in squares, wide ones squeezed): the icon composed on its own square by TileArt's rules,
            // as the tiles are (an adaptive icon's layers edge to edge, a legacy one trimmed and large on its edge colour), drawn full-bleed
            Drawable q = artCache.get("q:" + a.pkg);
            if (q == null) { android.graphics.Bitmap fb = faces.get(a.pkg); if (fb != null) artCache.put("q:" + a.pkg, q = new BitmapDrawable(getResources(), fb)); }   // 4.4 beta 4: couch-tv's face (decoded on the loader: loadFaces)
            if (q == null) {
                int side = Math.round(getResources().getDisplayMetrics().heightPixels * FavBar.ICON / 1080f * FavBar.ROOM_SCALE);
                if (drawn) q = OwnArt.square(this, side, 0);
                else q = composeTile(sharpIcon(ri, pm), side, side);
                if (q != null) artCache.put("q:" + a.pkg, q);
            }
            if (q != null) { a.icon = q; a.iconComposed = true; }
        }
        a.color = sampleColor(a.pkg, a.art);
        if (!a.isBanner) {   // 4.4 beta 2 (the owner's test of 525): its own icon, large, on a neutral tile; never a dark tint of its colour
            Drawable t = artCache.get("t:" + a.pkg + ":" + a.label);
            if (t == null) {
                t = composeTile(sharpIcon(ri, pm), a.label);
                if (t != null) artCache.put("t:" + a.pkg + ":" + a.label, t);
            }
            if (t != null) { a.art = t; a.composed = true; }
        }
        return a;
    }

    /** R-1086: the picture the person gave the app (IconStore), on the wide tile and, for the rows of icons, the square (AppArt.own); false: none, the app's own. The glass row has its own (glassIcon) */
    private boolean ownArt(App a) {
        long at = IconStore.stamp(this, a.pkg);
        if (at == 0) return false;
        boolean square = FavBar.ICONS.equals(appsLook);
        String wide = "ow:" + a.pkg + ":" + at, sq = "oq:" + a.pkg + ":" + at;
        a.art = artCache.get(wide);
        a.icon = square ? artCache.get(sq) : null;
        if (a.art == null || square && a.icon == null) {
            Bitmap own = IconStore.ready(this, a.pkg);
            if (own == null) return false;
            int w = Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f), side = Math.round(getResources().getDisplayMetrics().heightPixels * FavBar.ICON / 1080f * FavBar.ROOM_SCALE);
            artCache.put(wide, a.art = AppArt.own(this, own, w, w * 9 / 16));
            if (square) artCache.put(sq, a.icon = AppArt.own(this, own, side, side));
        }
        a.composed = true;
        a.iconComposed = square;
        a.color = sampleColor(wide, a.art);
        return true;
    }

    /** LAYOUT.md §8: an app with no picture of its own: its monogram on the theme's box, as a 16:9 tile and (for «أيقونات») a square, in the light of now */
    private App monogramApp(App a) {
        String key = (lightNow ? "ml:" : "md:") + a.pkg + ":" + a.label;   // R-1087: the tile says the name
        Drawable t = artCache.get(key);
        if (t == null) {
            int w = Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f);
            artCache.put(key, t = AppArt.monogram(this, a.label, w, w * 9 / 16, lightNow));
        }
        a.art = t;
        a.composed = true;
        Drawable q = artCache.get("q" + key);
        if (q == null) {
            int side = Math.round(getResources().getDisplayMetrics().heightPixels * FavBar.ICON / 1080f * FavBar.ROOM_SCALE);
            artCache.put("q" + key, q = AppArt.monogram(this, a.label, side, side, lightNow));
        }
        a.icon = q;
        a.iconComposed = true;
        a.monogram = true;
        a.color = Monogram.fill(lightNow);
        return a;
    }

    /**
     * An app with no banner: its icon filling a 16:9 tile of the focused size, by TileArt's rules (an adaptive icon's background over the whole tile
     * and its foreground large in the middle; a legacy icon trimmed, fitted large, on its own edge colour, or on LIGHT or DARK when its edge is bare).
     * On the apps' loading thread; null (the old way) when it cannot be drawn.
     */
    private Drawable composeTile(Drawable icon) { return composeTile(icon, null); }

    private Drawable composeTile(Drawable icon, String name) {
        int w = Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f);
        return composeTile(icon, w, w * 9 / 16, name);
    }

    /** R-1166: where the small logo of an adaptive icon stands in its front layer (TileArt.small), null for one that is large enough */
    private static float[] smallLogo(Drawable front) {
        Bitmap s = Bitmap.createBitmap(108, 108, Bitmap.Config.ARGB_8888);
        front.setBounds(0, 0, 108, 108);
        front.draw(new Canvas(s));
        int[] px = new int[108 * 108];
        s.getPixels(px, 0, 108, 0, 0, 108, 108);
        s.recycle();
        return TileArt.small(px, 108);
    }

    /** …{@code name}: the app's, written beside a logo that would stand small in a wide tile; null where no name belongs */
    private Drawable composeTile(Drawable icon, int w, int h) { return composeTile(icon, w, h, null); }

    /** the same rules on a tile of w x h (a square for «أيقونات»: the owner, build 570, «the square icons are not nice») */
    private Drawable composeTile(Drawable icon, int w, int h, String name) {
        if (icon == null || w <= 0 || h <= 0) return null;
        try {
            Bitmap tile = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(tile);
            if (icon instanceof android.graphics.drawable.AdaptiveIconDrawable) {   // the app's own layers, edge to edge
                android.graphics.drawable.AdaptiveIconDrawable ad = (android.graphics.drawable.AdaptiveIconDrawable) icon;
                Drawable bg = ad.getBackground(), fg = ad.getForeground();
                if (bg != null) { bg.setBounds(0, (h - w) / 2, w, (h - w) / 2 + w); bg.draw(c); }   // a square layer covering the 16:9 tile
                else c.drawColor(TileArt.LIGHT);
                float[] logo = fg == null || name == null || name.trim().isEmpty() || !Monogram.withName(w, h) ? null : smallLogo(fg);
                if (logo != null) {   // R-1166
                    float lum = 0;
                    for (int i = 0; i < 64; i++) lum += TileArt.lum(tile.getPixel((i % 8 * 2 + 1) * w / 16, (i / 8 * 2 + 1) * h / 16)) / 64;   // the ground alone is drawn yet
                    AppArt.named(this, c, w, h, fg, logo, name, Monogram.ink(lum > 0.5f));
                    return new BitmapDrawable(getResources(), tile);
                }
                int[] box = TileArt.box(TileArt.ADAPTIVE, w, h, 0, 0);
                if (fg != null) { fg.setBounds((w - box[0]) / 2, (h - box[1]) / 2, (w + box[0]) / 2, (h + box[1]) / 2); fg.draw(c); }
                return new BitmapDrawable(getResources(), tile);
            }
            int iw = icon.getIntrinsicWidth(), ih = icon.getIntrinsicHeight();
            Drawable cut = iw > 0 && ih > 0 ? trimmed(icon, iw, ih) : null;   // its transparent padding off first
            if (cut != null) { icon = cut; iw = icon.getIntrinsicWidth(); ih = icon.getIntrinsicHeight(); }
            int[] box = TileArt.box(TileArt.kind(false, false, iw, ih), w, h, iw, ih);
            Bitmap glyph = Bitmap.createBitmap(Math.max(1, box[0]), Math.max(1, box[1]), Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, box[0], box[1]);
            icon.draw(new Canvas(glyph));
            int gw = glyph.getWidth(), gh = glyph.getHeight();
            // its own edge: the outermost pixels of the trimmed icon (a native-looking tile); a bare glyph: the backing it stands out from
            int[] edge = new int[2 * gw + 2 * gh];
            int k = 0;
            for (int x = 0; x < gw; x++) { edge[k++] = glyph.getPixel(x, 0); edge[k++] = glyph.getPixel(x, gh - 1); }
            for (int y = 0; y < gh; y++) { edge[k++] = glyph.getPixel(0, y); edge[k++] = glyph.getPixel(gw - 1, y); }
            int bg = TileArt.edgeColour(edge);
            if (bg != 0) {   // R-1061: separate pieces that reach the edge: its colour would swallow them
                int[] px = new int[gw * gh];
                glyph.getPixels(px, 0, gw, 0, 0, gw, gh);
                int own = TileArt.ground(px, gw, gh);
                if (own != 0) bg = own;
            }
            if (bg == 0) {
                double lum = 0; int n = 0, all = 0;
                int step = Math.max(1, Math.min(gw, gh) / 24);
                for (int y = 0; y < gh; y += step) for (int x = 0; x < gw; x += step) {
                    int p = glyph.getPixel(x, y);
                    all++;
                    if (Color.alpha(p) < 128) continue;
                    lum += TileArt.lum(p); n++;
                }
                bg = TileArt.backing(n == 0 ? -1f : (float) (lum / n), all == 0 ? 0f : n / (float) all);
            }
            c.drawColor(bg);
            c.drawBitmap(glyph, (w - gw) / 2f, (h - gh) / 2f, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG | android.graphics.Paint.ANTI_ALIAS_FLAG));
            glyph.recycle();
            return new BitmapDrawable(getResources(), tile);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** a legacy icon cut to its opaque pixels (TileArt.trim decides), or null when it has no margin worth cutting */
    private Drawable trimmed(Drawable icon, int iw, int ih) {
        float k = Math.min(1f, 512f / Math.max(iw, ih));
        int w = Math.max(1, Math.round(iw * k)), h = Math.max(1, Math.round(ih * k));
        try {
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, w, h);
            icon.draw(new Canvas(bm));
            int l = w, t = h, r = -1, btm = -1;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (Color.alpha(bm.getPixel(x, y)) > 16) { l = Math.min(l, x); t = Math.min(t, y); r = Math.max(r, x); btm = Math.max(btm, y); }
            int[] cut = TileArt.trim(w, h, l, t, r, btm);
            if (cut == null) { bm.recycle(); return null; }
            Bitmap c = Bitmap.createBitmap(bm, cut[0], cut[1], cut[2], cut[3]);
            if (c != bm) bm.recycle();
            return new BitmapDrawable(getResources(), c);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** the app's icon at the highest density it has (TileArt.DENSITY, xxxhdpi), so a tile is never drawn from a small picture; else the usual one */
    private Drawable sharpIcon(ResolveInfo ri, PackageManager pm) {
        try {
            int id = ri.getIconResource();
            if (id != 0) {
                Drawable d = pm.getResourcesForApplication(ri.activityInfo.applicationInfo).getDrawableForDensity(id, TileArt.DENSITY, null);
                if (d != null) return d;
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException | OutOfMemoryError ignored) { }
        return ri.loadIcon(pm);
    }

    /** On the main thread: the dock first, then the grid a few rows at a time, so a long list never holds up a frame. */
    private void showApps(List<App> all, String[] wanted, int gen) {
        Map<String, App> byPkg = new HashMap<>();
        for (App a : all) byPkg.put(a.pkg, a);
        List<App> dock = new ArrayList<>();
        for (String p : wanted) if (byPkg.containsKey(p)) dock.add(byPkg.remove(p));
        long again = DockRetry.next(dockRetries, wanted.length, dock.size());   // some chosen favourites not in the system's list yet (a cold start): the row is built again soon
        if (again >= 0) { dockRetries++; handler.postDelayed(dockRetry, again); android.util.Log.i("UrTVHome", "favourites: " + dock.size() + " of " + wanted.length + " found, building the row again in " + again + " ms"); }
        // 4.4 (a report: «the focus jumps and another app opens»): the app that has the focus is kept by its package, not by the view's id: every tile
        // gets a new id here, so the old id was never found and the focus fell to the first favourite, where the next OK opened it (FocusKeep)
        if (cardByPkg.isEmpty() && !walkedEarly) keyedSinceHome = false;   // R-769: no app was on the home until now: a key pressed meanwhile chose no place (a button of the top row only had Android's first focus)
        walkedEarly = false;
        String keepPkg = FocusKeep.keep(keyedSinceHome, focusedPkg(), focusPkgAfter);
        boolean onBar = roomBox != null || FocusKeep.bar(nudgeCard != null && (nudgeCard.hasFocus() || nudgeLater.hasFocus()), nudgeIsHome, !cardByPkg.isEmpty());
        cardByPkg.clear();
        List<App> rest = new ArrayList<>(byPkg.values());   // by name, then in the owner's order (inSavedOrder)
        Collections.sort(rest, (x, y) -> x.label.compareToIgnoreCase(y.label));
        // Fewer than MIN_DOCK of the chosen apps installed: top the dock up from the rest, in the order of their package names, never of their labels: a
        // label follows the screen's language (Downloader in Arabic where English said Apple TV, build 180), the dock must not.
        {
            List<String> have = new ArrayList<>(), other = new ArrayList<>();
            for (App d : dock) have.add(d.pkg);
            for (App x : rest) other.add(x.pkg);
            other.remove(GamesTile.PKG);   // the person took it out: it never fills the row
            int least = tv != null && !Dock.chosen(this) ? TvosPlan.tiles() : GamesTile.floor(have, java.util.Arrays.asList(wanted), Dock.gamesPlaced(this), MIN_DOCK);   // R-1075: nor does another app in its place
            for (String p : AppsEdit.topUp(have, other, AppsEdit.floor(Dock.exact(this), have.size(), least))) for (App x : new ArrayList<>(rest)) if (x.pkg.equals(p)) { rest.remove(x); dock.add(x); }   // AppsEdit.topUp: by package, not by label
        }
        dockAll = new ArrayList<>();
        for (App d : dock) dockAll.add(d.pkg);
        dockAll = GamesTile.second(dockAll, Dock.gamesPlaced(this));
        for (App d : new ArrayList<>(dock)) if (GamesTile.is(d.pkg)) {   // a TV that updated: second of the tiles that show; «الوضع البسيط» keeps its few apps and has it with the others
            dock.remove(d);
            if (simpleApps > 0) rest.add(d); else dock.add(dockAll.indexOf(d.pkg), d);
        }
        if (simpleApps > 0 && dock.size() > simpleApps) {   // «الوضع البسيط»: the first of them; the others stay favourites and are in «كل التطبيقات»
            rest.addAll(dock.subList(simpleApps, dock.size()));
            dock = new ArrayList<>(dock.subList(0, simpleApps));
        }
        rest = inSavedOrder(rest);   // «تعديل التطبيقات»: the owner's order, new apps at the end; nothing saved, by name as always

        emptied(dockRow, grid);
        dockCards.clear(); tileEdges.clear();
        gridCards.clear();
        gridLabels.clear();

        for (int i = 0; i < dock.size(); i++) {
            View tile = tile(dock.get(i), true);
            dockRow.addView(tile, dockCell(i, dock.size()));
        }
        addAllAppsTile();
        applyTrayHeight();
        appsRest = rest.size();
        appsTitle();
        wireFocus();
        if (simpleApps == 0 && IconsNote.due(Dock.prefs(this).getBoolean(IconsNote.KEY, false), resumed && !isFinishing(), homeGrid(), rest.size())) {   // report 847: once, where the other apps went
            Dock.prefs(this).edit().putBoolean(IconsNote.KEY, true).apply();
            Say.make(this, S.t("باقي تطبيقاتك في كل التطبيقات، آخر الصف"), Toast.LENGTH_LONG).show();
        }
        if (!dock.isEmpty()) { title.setText(dock.get(0).label); setGlow(dock.get(0).color); }
        keepPkg = FocusKeep.seen(keepPkg, cardByPkg.containsKey(keepPkg), homeGrid());   // only the bar's tiles are in cardByPkg here
        focusPkgAfter = keepPkg;   // FocusKeep: the same app gets the focus back once its tile exists (a grid app comes with its row, addGridRows)
        View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);
        if (last != null && !onBar) last.requestFocus();
        else if (!onBar && !dockCards.isEmpty() && (keepPkg == null || cardByPkg.containsKey(keepPkg))) dockCards.get(0).requestFocus();
        if (!dockCards.isEmpty()) dockCards.get(0).setFocusedByDefault(true);   // R-769: where Android itself looks for a first focus (a key while nothing has it), it is this app and not the top row's first button
        handler.post(() -> earlyGo());   // once the row is laid out
        appsShown = true;
        appsShownGen = gen;   // 4.5 HomeLook: the row asked last is on the screen
        if (entranceDue) { entranceDue = false; playEntrance(); }
        applyPendingFocus();
        beginPendingEdit();
        if (!tvShown.isEmpty() && tvCells != filmCells()) tvRowsAgain();   // the favourites came (or changed): the row's cells follow
        kindApps = new ArrayList<>(dock);   // «صفوف تحت المفضلة»: the favourites first, then «كل التطبيقات» in its order
        kindApps.addAll(rest);
        if (kindRevealed) showKindRows();   // revealed once: they follow the apps (built again only when what they show changed)
        addGridRows(rest, 0, gen);
        nightTiles();
    }

    private int appsRest;   // how many apps the list under the favourites has

    /** the list's own title. «tvOS» (R-779): only once the rows by kind stand over it, as one of theirs (without them its first row looks in under the tray, the approved picture) */
    private void appsTitle() {
        appsLabel.setVisibility(appsRest == 0 || !homeGrid() || tv != null && kindCards.isEmpty() ? View.GONE : View.VISIBLE);
        ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) appsLabel.getLayoutParams();
        int over = dp(tv != null ? 14 : 8), under = dp(tv != null ? 10 : 18);
        if (p.topMargin == over && p.bottomMargin == under) return;
        p.topMargin = over;
        p.bottomMargin = under;
        appsLabel.setLayoutParams(p);
        appsLabel.setShadowLayer(tv != null ? dp(3) : 0, 0, dp(1), palette().shadow);
    }

    /**
     * The rows without their tiles. Android gives the focus of a tile that goes to the first thing on the screen that takes it, a button of the top row: that one
     * widened and pushed its neighbours aside until the new tile had the focus, and a click just then opened the wrong one. So nothing takes it meanwhile.
     */
    private void emptied(ViewGroup... rows) {
        final ViewGroup all = findViewById(android.R.id.content);
        final int was = all.getDescendantFocusability();
        all.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        try { for (ViewGroup r : rows) r.removeAllViews(); } finally { all.setDescendantFocusability(was); }
    }

    private void addGridRows(List<App> rest, int from, int gen) {
        if (gen != appsGen || isDestroyed()) return;
        int to = Math.min(rest.size(), from + BATCH_ROWS * cols);
        LinearLayout row = null;
        for (int i = from; i < to; i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                grid.addView(row, llp(-1, -2, 0, 0, 0, tv != null ? bar(TvosPlan.ROW_GAP) : dp(26)));
            } else if (row == null) {
                row = (LinearLayout) grid.getChildAt(grid.getChildCount() - 1);
            }
            View tile = tile(rest.get(i), false);
            row.addView(tile, rowCell(i % cols, cols, -2));
        }
        if (to < rest.size()) {
            wireFocus();
            handler.post(() -> addGridRows(rest, to, gen));
            return;
        }
        if (from > 0) nightTiles();
        // Pad the last row so tiles keep their width.
        if (row != null) for (int i = rest.size() % cols; i != 0 && i < cols; i++) row.addView(new View(this), rowCell(i, cols, 1));
        wireFocus();
        applyPendingFocus();
        if (focusPkgAfter != null && getCurrentFocus() == null && !dockCards.isEmpty()) dockCards.get(0).requestFocus();   // FocusKeep: the kept app is gone, the first favourite as before
        focusPkgAfter = null;   // not found (the app is gone): never take the focus later
        if (dockCards.isEmpty() && getCurrentFocus() == null) { View pill = upPill(); if (pill != null) pill.requestFocus(); }   // no app at all (kids mode before a parent allows one): a button of the top row, never nothing
        gridDone = true;
        beginPendingAppsEdit();
    }

    /** «كل التطبيقات» (given by name) in the order «تعديل التطبيقات» saved (AppsEdit.arrange). */
    private List<App> inSavedOrder(List<App> byName) {
        Map<String, App> by = new HashMap<>();
        List<String> names = new ArrayList<>();
        for (App a : byName) { by.put(a.pkg, a); names.add(a.pkg); }
        List<App> out = new ArrayList<>();
        for (String p : AppsEdit.arrange(names, Dock.appsOrder(this))) out.add(by.get(p));
        return out;
    }

    /**
     * The place of cell {@code i} of {@code n} in a row of the dock or the grid: equal shares, 20 dp between two cells and none at the
     * row's two ends. Start and end, not left and right: the home is right to left, so the first cell's edge is the row's right edge,
     * under the start of «كل التطبيقات» (left and right margins put the outer gap inside and the row a step off, the owner's photo).
     */
    /** A favourite's cell (FavBar): 304 wide (its 16:9 banner 170 high), 24 between two, none at the row's two ends. */
    private LinearLayout.LayoutParams dockCell(int i, int n) { return dockCell(i, n, n, appsLook); }

    /** cell {@code i} of {@code n} in a row whose tiles are as wide as the tray's when {@code favs} favourites are shown (the watch-next rows share the tray's cells) */
    private LinearLayout.LayoutParams dockCell(int i, int n, int favs) { if (tv != null) return tvCell(i, n, TvosPlan.wideW(), TvosPlan.wideGap()); return dockCell(i, n, favs, FavBar.TILES); }   // «كمّل المشاهدة»: the tray's cells, whatever the way

    private LinearLayout.LayoutParams dockCell(int i, int n, int favs, String way) {
        int h = getResources().getDisplayMetrics().heightPixels, gap = FavBar.gap(way, h);   // 4.4 «شكل التطبيقات»: each way its own cell
        if (FavBar.GLASS.equals(way)) {   // 4.5 «زجاجي»: the squircle at the person's size (the grid of DockGrid places it when there are rows)
            int c = FavBar.glassCell(h, glassK), g = FavBar.glassGap(h, glassK);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(c, -2);
            p.setMarginStart(i == 0 ? 0 : g / 2);
            p.setMarginEnd(i == n - 1 ? 0 : g - g / 2);
            return p;
        }
        if (tv != null) return tvCell(i, n, TvosPlan.tile(), TvosPlan.tileGap());   // «tvOS»: always the same square
        if (couch != null && way.equals(appsLook)) gap = bar(couchBar()[2]);   // «رَحب»: the icons spread over the tray's width
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(couch != null && FavBar.ICONS.equals(way) ? bar(i < n - ownTiles() ? couch.room.cell() : couch.room.icon()) : FavBar.cellW(way, h, FavBar.seated(FavBar.shown(barSetting, favs)), i), -2);   // «كنبة»: the icon its tray is measured for
        p.setMarginStart(i == 0 ? 0 : gap / 2);
        p.setMarginEnd(i == n - 1 ? 0 : gap - gap / 2);
        return p;
    }

    /** «رَحب»: the row's own squares after the apps («الإعدادات», «كل التطبيقات»), and the tray's box (RoomPlan.tray) */
    private int ownTiles() { return couch == null ? 0 : (settingsBox != null && settingsBox.getParent() == dockRow ? 1 : 0) + (allAppsBox != null && allAppsBox.getParent() == dockRow ? 1 : 0); }
    private int[] couchBar() { int own = ownTiles(); return couch.room.tray(dockRow.getChildCount() - own, own, couch.cardsInRow()); }

    private LinearLayout.LayoutParams tvCell(int i, int n, int wide, int between) {
        int gap = bar(between);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(bar(wide), -2);
        p.setMarginStart(i == 0 ? 0 : gap / 2);
        p.setMarginEnd(i == n - 1 ? 0 : gap - gap / 2);
        return p;
    }

    /** «تطبيقات في الشريط» (the screensaver's setting, read with the rest): how many tiles the tray shows whole; the count of favourites matters for "all" */
    private String barSetting = "5";

    private int barShown() { return tv != null ? TvosPlan.tiles() : FavBar.seated(FavBar.shown(barSetting, dockCards.size())); }

    private int lift() { return FavBar.lift(getResources().getDisplayMetrics().heightPixels, barShown()); }

    private int appsRowH() {
        int sh = getResources().getDisplayMetrics().heightPixels;
        if (couch != null) return bar(couch.room.trayH());
        if (tv != null) return bar(TvosPlan.TRAY_H);
        return glassWay() ? FavBar.glassRowH(sh, glassK, glassRowsN, dockRow == null ? 1 : dockRow.getChildCount()) : FavBar.rowH(appsLook, sh, barShown());
    }

    /** the tray is as high as its tiles with the same 24 above and below them (FavBar.trayH): its bottom stays where it was, its top follows */
    private void applyTrayHeight() {
        if (tray == null) return;
        int h = appsRowH();
        android.view.ViewGroup.LayoutParams lp = tray.getLayoutParams();
        if (lp != null && lp.height != h) { lp.height = h; tray.setLayoutParams(lp); }
    }

    /** the setting changed (or the favourites did): every cell gets its new width, and the tray shows the same favourites in the new size */
    private void applyBarSize(String setting) {
        if (setting == null) return;
        boolean changed = !setting.equals(barSetting);
        barSetting = setting;
        if (dockRow == null) return;
        int n = dockRow.getChildCount();
        if (changed) for (int i = 0; i < n; i++) dockRow.getChildAt(i).setLayoutParams(dockCell(i, n));
        applyTrayHeight();
    }

    /** a length of FavBar's 1080p spec on this screen (scaled by its height, so 720p is two thirds) */
    private int bar(float px1080) { return FavBar.px(px1080, getResources().getDisplayMetrics().heightPixels); }

    private LinearLayout.LayoutParams rowCell(int i, int n, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, 1f);
        int half = tv != null ? bar(TvosPlan.tileGap() / 2f) : dp(6);   // «tvOS»: under the tray's own tiles
        p.setMarginStart(i == 0 ? 0 : half);   // 6 + 6 dp = 24 px apart at 1080p: the same gap as the favourites tray (FavBar.GAP)
        p.setMarginEnd(i == n - 1 ? 0 : half);
        return p;
    }

    /** After «إضافة إلى المفضلة» and the like: the focus goes to the app that was changed, once its tile exists (the loads are in the background). */
    private String focusPkgAfter;
    private void applyPendingFocus() {
        if (roomBox != null) focusPkgAfter = null;   // R-1562: the box is open: the button it came from keeps the home's focus
        if (focusPkgAfter == null) return;
        View c = cardByPkg.get(focusPkgAfter);
        if (c == null) return;
        focusPkgAfter = null;
        if (gridCards.contains(c) && !homeGrid()) c = dockCards.isEmpty() ? null : dockCards.get(0);   // R-768: its tile is in the grid this look does not show
        if (c != null) c.requestFocus();
    }

    /** A 16:9 card with the app's banner; the name shows under it while focused. */
    private View tile(App app, boolean inDock) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);

        AspectFrame card = new AspectFrame(this);
        final boolean icons = inDock && FavBar.ICONS.equals(appsLook) && app.icon != null && (couch == null || !couch.room.wide);   // B: the icon's rounded square
        if (icons) card.ratio = FavBar.aspect(FavBar.ICONS);
        final boolean glassy = (inDock && glassWay() || tv != null) && app.icon != null;   // 4.5 «زجاجي»: the squircle made off the main thread (appOf), drawn whole; «tvOS» too (R-1494), in the rows under its tray as well
        if (glassy || tv != null) card.ratio = 1f;
        final int corner = tv != null ? bar(TvosPlan.tileRadius()) : couch != null && inDock ? bar(couch.room.radius()) : glassy ? FavBar.glassRadius(getResources().getDisplayMetrics().heightPixels, glassK) : inDock ? FavBar.radius(icons ? FavBar.ICONS : FavBar.TILES, getResources().getDisplayMetrics().heightPixels) : dp(10);
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setTag(app);
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), corner);
                if (stage() != null && inDock) o.setAlpha(0.99f);   // a face with clear parts (YouTube): its shadow whole under it, not a hole with an edge
            }
        });
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(app.isBanner && !icons && !app.calm ? 0xFF1C1C1E : app.composed && !icons || icons && app.iconComposed ? 0 : TileArt.LIGHT);   // 4.4 beta 2 (the owner): never a dark tint of the app's colour
        if (glassy) bg.setColor(0);   // the squircle has its own colour
        card.setBackground(bg);

        ImageView img = new ImageView(this);
        img.setImageDrawable(icons ? app.icon : app.art);
        if (glassy) {
            img.setImageDrawable(app.icon);
            img.setScaleType(ImageView.ScaleType.FIT_XY);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else if (icons && app.iconComposed) {   // B: its square composed by TileArt (beta 2), full-bleed like the tiles
            img.setScaleType(ImageView.ScaleType.FIT_XY);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else if (icons) {   // B: the icon filling its square, a little inside (only when it could not be composed)
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
            img.setPadding(dp(10), dp(10), dp(10), dp(10));
        } else if (app.isBanner || app.composed) {   // a banner, or the icon already composed on its tile (TileArt): full-bleed
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else {
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
            img.setPadding(dp(22), dp(14), dp(22), dp(14));
        }

        // Focus ring and sheen, drawn above the art.
        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(corner);
        ring.setStroke(inDock ? trayRingW() : dp(2), inDock ? trayRing() : 0xE6FFFFFF);
        ring.setOrientation(GradientDrawable.Orientation.TL_BR);
        ring.setColor(0);   // the ring only (the owner, 19 Nov: no glow, no decoration)
        View shine = new View(this);
        shine.setBackground(couch != null && inDock ? couchRing() : ring);   // shown only while an app is carried in «تعديل المفضلة» (liftCard), never as the focus: the owner, «no outline»
        shine.setAlpha(0f);
        card.addView(shine, new FrameLayout.LayoutParams(-1, -1));
        addEditMarks(card, ring, shine);   // the × of «تعديل المفضلة» and «تعديل التطبيقات», shown only in the mode
        if (inDock && guests == null && app.pkg.equals(StartApp.chosen(this)) && !Parental.state(this).kids) card.addView(startMark(app), lp(bar(34), bar(34), Gravity.TOP | Gravity.END, bar(7), bar(7), bar(7), 0));   // 4.5: a small quiet sign: this one opens when the TV starts
        if (inDock && !glassy && couch == null && (tv == null || tv.light())) {   // LAYOUT.md §5: every tile has an edge, so a white tile (Netflix) on the light dock is still a tile
            GradientDrawable edge = new GradientDrawable();
            edge.setCornerRadius(corner);
            edge.setColor(0);
            edge.setStroke(Math.max(1, bar(1.5f)), tileEdge(lightNow || ownLight()));
            card.setForeground(edge);
            tileEdges.add(edge);
        }

        box.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView label = text(11, "sans-serif-medium", Color.WHITE);
        label.setText(app.label);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);   // R-1087: a long name ends in «…», never cut at both its ends
        label.setGravity(Gravity.CENTER);
        label.setAlpha(0f);
        if (!inDock) {
            box.addView(label, tv != null ? llp(-1, -2, -bar(TvosPlan.NAME_OUT), dp(10), -bar(TvosPlan.NAME_OUT), 0) : llp(-1, -2, 0, dp(10), 0, 0));   // «tvOS»: a name is wider than its square
            gridLabels.add(label);
            if (lightNow || nightOn || "sand".equals(lookNow)) label.setTextColor(palette().ink);
        }

        if (InputFav.isInput(app.pkg)) card.setOnClickListener(v -> openFavouriteInput(app));   // a favourite input (InputFav): switch to it
        else if (GamesTile.is(app.pkg)) card.setOnClickListener(v -> guarded(ParentalPolicy.HOME_GAMES, null, app.label, () -> openOurSettings(false, "games")));   // as «الألعاب» of «مركز التحكم», behind its lock too (one question for both)
        else card.setOnClickListener(v -> guarded(inDock ? ParentalPolicy.TILE : ParentalPolicy.GRID, app.pkg, app.label, () -> launch(new Intent(Intent.ACTION_MAIN)
                .addCategory(app.category)
                .setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))));
        card.setOnFocusChangeListener((v, has) -> {
            if (stage() != null && inDock) { if (tv != null) tvFocus(v, has); else couchFocus(v, has); if (has) optionsHint(false); return; }   // R-781: no words for the name above the tray here: nobody sees it in these looks, and each new one laid the whole home out again
            final int dbg = dbgFocus;   // 0 normally: every switch below is off (dock.sh debug nolift|noglow|noshine|noscale|notitle|plainfocus)
            final boolean zoom = inDock && appsZoom;   // 4.4 «شكل التطبيقات: تكبير وظل»: larger with a soft shadow, no ring, the name under it
            float s = has ? (inDock ? (zoom ? FavBar.ZOOM_SCALE : FavBar.FOCUS_SCALE) : 1.1f) : 1f;   // the owner (19 Nov): the focus is the size, also on a weak TV and in «tvOS» (no ring); a weak TV sets it at once (Motion)
            if ((dbg & DebugFlags.SCALE) == 0) scaleTo(v, s);   // a spring: a held arrow keeps its speed from card to card
            float z = (dbg & DebugFlags.LIFT) != 0 ? 0 : has ? dp(zoom ? 2 * GlowLook.LIFT_DP : GlowLook.LIFT_DP) : 0;
            if ((dbg & DebugFlags.PLAIN) == 0) {
                if (inDock) v.animate().translationY(has ? -lift() : 0).translationZ(z)
                        .setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
                else v.animate().translationZ(z).setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
                if ((dbg & DebugFlags.SHINE) == 0) shine.setAlpha(0f);   // the owner (19 Nov): no outline, the focus is the size, the lift and the shadow
                if (!inDock) label.animate().alpha(has ? 1f : 0f).translationY(has ? dp(4) : 0).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
            } else if ((dbg & DebugFlags.SHINE) == 0) shine.setAlpha(0f);
            if (glassy && Ram.low(MainActivity.this)) { v.animate().cancel(); v.setScaleX(s); v.setScaleY(s); }   // 4.4 beta 2 (the owner: no outline): on a weak TV the tvOS icon grows too, set at once (nothing else shows the focus)
            if (!has) return;
            lastFocusedId = v.getId();
            optionsHint(inDock);
            if (inDock) {
                cardsLeadTo(v);
                nameCard = v;
                if ((dbg & DebugFlags.TITLE) == 0) {
                    nameSet(app.label);
                    placeName();
                    fadeTitle(1f);
                }
                if ((dbg & DebugFlags.GLOW) == 0) { animateGlow(app.color); fadeGlow(1f); }
                if ((dbg & DebugFlags.PLAIN) == 0) glideTo(0);
            } else {
                if ((dbg & DebugFlags.GLOW) == 0) fadeGlow(0.35f);
                if ((dbg & DebugFlags.TITLE) == 0) fadeTitle(0f);
                scrollToRow(box);
            }
        });

        // a long OK (or the remote's Menu key, dispatchKeyEvent): the app's options (AppOptions); each of them is in the settings too
        card.setOnLongClickListener(v -> { optionsHintUsed(); showAppMenu(v, app.pkg, inDock); return true; });
        cardByPkg.put(app.pkg, card);

        (inDock ? dockCards : gridCards).add(card);
        return box;
    }

    private View startMark(App app) {
        ImageView m = new ImageView(this);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(0xA6101318);
        m.setBackground(round);
        m.setImageResource(R.drawable.ic_power);
        m.setColorFilter(0xF2FFFDF6);
        m.setPadding(bar(8), bar(8), bar(8), bar(8));
        m.setContentDescription(S.t("يفتح أول ما يشتغل التلفزيون"));
        return m;
    }

    /** «كنبة»: the focused icon grows, comes up a little and has a white ring; its name under the tray (LAYOUT.md §10) */
    private void couchFocus(View v, boolean has) {
        final RoomPlan room = couch.room;
        final CouchRing ring = room.ring() ? CouchRing.of(v, sh()) : null;
        long ms = Motion.move(this) == 0 || !motionOn() ? 0 : CouchPlan.FOCUS_MS;
        float s = has ? room.focus() : 1f;
        scaleSprings.remove(v);   // one mover at a time: this animation here, the spring while a tile is carried (scaleTo)
        v.animate().scaleX(s).scaleY(s).translationY(has ? -bar(room.lift()) : 0).translationZ(has ? dp(2 * GlowLook.LIFT_DP) : 0)
                .setInterpolator(Motion.ease()).setStartDelay(0).setDuration(ms).setUpdateListener(ring == null ? null : a -> ring.show(has ? a.getAnimatedFraction() : 1f - a.getAnimatedFraction()))
                .withEndAction(() -> { v.animate().setUpdateListener(null); if (ring != null) ring.show(v.hasFocus() ? 1f : 0f); if (has) placeName(); }).start();
        if (!has) return;
        lastFocusedId = v.getId();
        cardsLeadTo(v);
        nameCard = v;
        fadeGlow(1f);   // the scene as it is: only the grid of apps dims it
        glideTo(0);
        placeName();
    }

    /** the white ring of a focused icon of «كنبة» (drawn inside the icon's edge: the tray's clip never cuts it) */
    private GradientDrawable couchRing() {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(bar(CouchPlan.ICON_RADIUS));
        g.setColor(0);
        g.setStroke(bar(CouchPlan.RING), 0xEBFFFFFF);
        return g;
    }

    /** Explicit D-pad targets: one row per press, ends of rows and of the top bar don't wrap. */
    private int dbgFocus;
    private int lastPillId = View.NO_ID, lastTileId = View.NO_ID;
    /** R-1209: a favourite has the focus: ▼ from the home's cards comes back to it */
    private void cardsLeadTo(View tile) {
        if (!dockCards.contains(tile)) return;
        lastTileId = tile.getId();
        if (homeCard != null) for (View card : homeCard.targets()) for (View c : dockCards) if (card.getNextFocusDownId() == c.getId()) { card.setNextFocusDownId(lastTileId); break; }
    }
    /**
     * 4.4 beta 4 (the emulator's «reach» round 12: after Home the focus stood on «الجوال», three buttons from «مركز التحكم»): before the apps
     * came, the top row's first button took the window's first focus and was kept as «the last place»; until the person presses a key after
     * the home opens (or Home), the place is the first app
     */
    private boolean keyedSinceHome;   // the pill that had the focus last: ▲ from a home card goes back to it

    /**
     * 4.4 beta 4 (the emulator's «reach» rounds 8-10: ▲ from the apps row or a card went to the first button of the top row, four buttons away from
     * «مركز التحكم» in «كنبة»): the button ▲ lands on from below is «مركز التحكم» while it is on the top row (our settings are its first row),
     * else a button that stays when the row is closed, else no button at all (the row itself has no id, so Android looks by place): never a button
     * that closes, whose own ▲ is itself (Android 8.0 went round for ever there, FocusLoop)
     */
    private View upPill() {
        if (onTopRow(centerPill)) return centerPill;   // in the row and not hidden (isShown is false before the window is there: the first wiring)
        for (View p : pills) if (onTopRow(p) && pillBar.stays(p)) return p;
        if (couch == null && nudge != null && nudge.getVisibility() == View.VISIBLE && !noticeFixed) return nudgeCard;   // R-1246: every button is hidden: ▲ is the message
        return pillRow;
    }

    private boolean onTopRow(View p) {
        return p != null && pills.contains(p) && p.getParent() == pillRow && (pillBar == null || pillBar.getVisibility() == View.VISIBLE) && p.getVisibility() == View.VISIBLE && p.isFocusable();   // in a row the mask hid there is no button to go to
    }

    /** a card of «الملعب» (null: not there now): its neighbours toward the reading start and end, over it and under it (null: none, the focus stays) */
    private static void sportArrows(View v, View toStart, View toEnd, View up, View down) {
        if (v == null) return;
        v.setNextFocusRightId((Dir.rtl() ? toStart : toEnd).getId());
        v.setNextFocusLeftId((Dir.rtl() ? toEnd : toStart).getId());
        v.setNextFocusUpId(up == null ? v.getId() : up.getId());
        v.setNextFocusDownId(down == null ? v.getId() : down.getId());
    }

    private void wireFocus() {
        footballHeader();   // the home card was just made again (or not): «الواجهة» may have changed with it
        boolean onHome = homeGrid();
        grid.setVisibility(onHome ? View.VISIBLE : View.GONE);
        if (!onHome) appsLabel.setVisibility(View.GONE);
        int d = dockCards.size(), g = onHome ? gridCards.size() : 0;
        // the «المهام» card (and the stocks card), when among the home cards, is a stop between the pills and the dock
        List<View> targets = homeCard == null ? new ArrayList<View>() : new ArrayList<>(homeCard.targets());
        if (couch != null && nudge != null && nudge.getVisibility() == View.VISIBLE) for (View v : new View[] {nudgeCard, nudgeLater}) if (v.getVisibility() == View.VISIBLE) targets.add(v);   // «كنبة»: the notice is the row's last card
        if (couch != null) for (View v : new View[] {nudgeCard, nudgeLater}) if (v != null && !targets.contains(v)) HomeCard.pointNowhere(v);   // hidden: it leads nowhere (Android 8.0 follows a hidden view's own arrows for ever)
        View card = targets.isEmpty() ? null : targets.get(0);
        View tile = d > 0 ? dockCards.get(Math.min(d - 1, d / 2)) : null;
        for (View c : dockCards) if (c.getId() == lastTileId) tile = c;   // R-1209: ▼ goes back to the favourite the person was on; the middle one can stand off the screen
        int dockId = tile != null ? tile.getId() : View.NO_ID;
        // «الملعب» (FootballFocus): at the start side what is live over the table, the team's game at the end side with «اختر فريقك» in it while no team is chosen
        View fMt = homeCard == null ? null : homeCard.footballTarget(FootballFocus.MT);
        if (fMt != null) {
            View fLv = homeCard.footballTarget(FootballFocus.LV), fTb = homeCard.footballTarget(FootballFocus.TB), fPk = homeCard.footballTarget(FootballFocus.PK);
            View up = upPill(), side = fLv != null ? fLv : fTb != null ? fTb : fMt, low = fTb != null ? fTb : side;
            View dock = tile;
            sportArrows(fMt, side, fMt, up, fPk != null ? fPk : dock);
            sportArrows(fPk, low, fPk, fMt, dock);
            sportArrows(fLv, fLv, fMt, up, fTb != null ? fTb : dock);
            sportArrows(fTb, fTb, fMt, fLv != null ? fLv : up, dock);
            card = fMt;   // the buttons and «يُتلى الآن» go down to the team's game; the tray goes up to it
        }
        for (int i = 0; i < pills.size(); i++) {
            View p = pills.get(i);
            p.setNextFocusLeftId(i == 0 ? p.getId() : pills.get(i - 1).getId());
            p.setNextFocusRightId(i == pills.size() - 1 ? p.getId() : pills.get(i + 1).getId());
            p.setNextFocusUpId(p.getId());
            p.setNextFocusDownId(card != null ? card.getId() : dockId != View.NO_ID ? dockId : p.getId());
        }
        wireNudge();   // the bar above the top row (when it shows): UP from the buttons reaches it
        final boolean two = couch == null && tv == null && targets.size() == 3;   // «كلاسيكي» with three cards: two beside each other and the third under them, as wide as both (html.widget .mid.n3)
        int topId = card == null ? upPill().getId() : couch != null && CouchPlan.SIDES.equals(couch.place) && !targets.isEmpty() ? targets.get(targets.size() - 1).getId() : card.getId();   // a column: up from the apps is its lowest card. R-1924: none yet while the page of «الملعب» is still the one there
        if (two) topId = targets.get(2).getId();
        if (fMt != null && homeCard.footballTarget(FootballFocus.PK) != null) topId = homeCard.footballTarget(FootballFocus.PK).getId();   // «الملعب» with no team: ▲ from the tray is «اختر فريقك», over it the game
        if (nowCard != null) {   // the «يُتلى الآن» card: down to the cards or the dock, left and up to the pills (right: the end of the row)
            nowCard.setNextFocusLeftId(pills.isEmpty() ? View.NO_ID : pills.get(0).getId());   // every button can be hidden: the home crashed here, with or without the card on screen
            nowCard.setNextFocusUpId(upPill().getId());
            nowCard.setNextFocusRightId(nowCard.getId());
            nowCard.setNextFocusDownId(card != null ? card.getId() : dockId != View.NO_ID ? dockId : nowCard.getId());
        }
        final boolean column = couch != null && CouchPlan.SIDES.equals(couch.place);
        for (int i = 0; i < targets.size(); i++) {
            View t = targets.get(i);
            // the next card in reading order with the arrow that goes on (left in Arabic), the one before with the other; at an end: stay on it
            View next = i + 1 < targets.size() ? targets.get(i + 1) : t, prev = i > 0 ? targets.get(i - 1) : t;
            if (Dir.rtl()) { t.setNextFocusLeftId(next.getId()); t.setNextFocusRightId(prev.getId()); }
            else { t.setNextFocusRightId(next.getId()); t.setNextFocusLeftId(prev.getId()); }
            final View above = two ? i == 2 ? targets.get(0) : null : column && i > 0 && t != nudgeCard && t != nudgeLater ? prev : null;   // «بطاقات على الجنب»: one under the other
            t.setNextFocusUpId(above != null ? above.getId() : upPill().getId());   // a pill's own focus moves this to that pill, see pill()
            t.setOnKeyListener((v, keyCode, ev) -> {   // ▲ from a home card is a pill that is on screen: the pill it last came from may be gone (the bell leaves the row), and the focus then stayed on the card (step 28b)
                if (keyCode != KeyEvent.KEYCODE_DPAD_UP) return false;
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return true;
                View to = above;
                if (to == null) for (View pv : pills) if (pv.isShown() && pv.isFocusable() && pv.getId() == lastPillId) { to = pv; break; }
                if (to == null) to = upPill();
                return to != null && to.requestFocus();
            });
            t.setNextFocusDownId(column && next != t ? next.getId() : dockId != View.NO_ID ? dockId : t.getId());
            if (two && i < 2) t.setNextFocusDownId(targets.get(2).getId());
            if (tv != null) for (int dir : new int[] {View.FOCUS_LEFT, View.FOCUS_RIGHT, View.FOCUS_UP, View.FOCUS_DOWN}) if (FocusLoop.id(t, dir) == t.getId()) FocusLoop.id(t, dir, View.NO_ID);   // «tvOS»: no arrow to itself; its left and right are its own turns (dispatchKeyEvent)
        }
        for (int i = 0; i < d; i++) {
            View c = dockCards.get(i);
            c.setNextFocusUpId(topId);
            c.setNextFocusLeftId(i == 0 ? c.getId() : dockCards.get(i - 1).getId());
            c.setNextFocusRightId(i == d - 1 ? c.getId() : dockCards.get(i + 1).getId());
            c.setNextFocusDownId(!tvCards.isEmpty() ? tvCards.get(0).get(Math.min(i, tvCards.get(0).size() - 1)).getId()
                    : g > 0 ? gridCards.get(Math.min(i, g - 1)).getId() : c.getId());
        }
        if (allAppsCard != null && d > 0) {   // «زجاجي»: «كل التطبيقات» goes up and down as the last favourite
            View last = dockCards.get(d - 1);
            allAppsCard.setNextFocusUpId(topId);
            allAppsCard.setNextFocusDownId(last.getNextFocusDownId() == last.getId() ? allAppsCard.getId() : last.getNextFocusDownId());   // nothing under the row: down stays, it does not step aside
        }
        if (settingsCard != null) {   // «الإعدادات» at the end of the row: up and down as the last favourite; where that one stays, it stays
            View end = d > 0 ? dockCards.get(d - 1) : settingsCard;
            settingsCard.setNextFocusUpId(topId);
            settingsCard.setNextFocusDownId(end.getNextFocusDownId() == end.getId() || end == settingsCard ? settingsCard.getId() : end.getNextFocusDownId());
        }
        if (glassWay() && dockRow != null && dockRow.rows() > 1) {   // «زجاجي» in rows: ▲ ▼ inside the grid first (FavBar.glassUpDown), then the home's own
            int n = dockRow.getChildCount();
            for (int i = 0; i < n; i++) {
                View c = ((ViewGroup) dockRow.getChildAt(i)).getChildAt(0);
                int up = FavBar.glassUpDown(i, n, dockRow.rows(), false), dn = FavBar.glassUpDown(i, n, dockRow.rows(), true);
                if (up >= 0) c.setNextFocusUpId(((ViewGroup) dockRow.getChildAt(up)).getChildAt(0).getId());
                if (dn >= 0) c.setNextFocusDownId(((ViewGroup) dockRow.getChildAt(dn)).getChildAt(0).getId());
            }
        }
        for (int r = 0; r < tvCards.size(); r++) {   // «كمّل المشاهدة»: a row up to the one above (the favourites), down to the next (the apps)
            List<View> row = tvCards.get(r);
            for (int i = 0; i < row.size(); i++) {
                View c = row.get(i);
                c.setNextFocusUpId(r > 0 ? tvCards.get(r - 1).get(Math.min(i, tvCards.get(r - 1).size() - 1)).getId()
                        : d > 0 ? dockCards.get(Math.min(i, d - 1)).getId() : topId);
                c.setNextFocusDownId(r < tvCards.size() - 1 ? tvCards.get(r + 1).get(Math.min(i, tvCards.get(r + 1).size() - 1)).getId()
                        : g > 0 ? gridCards.get(Math.min(i, g - 1)).getId() : c.getId());
                c.setNextFocusLeftId(i == row.size() - 1 ? c.getId() : row.get(i + 1).getId());   // the row reads from the right
                c.setNextFocusRightId(i == 0 ? c.getId() : row.get(i - 1).getId());
            }
        }
        int lastRow = (g - 1) / cols;
        for (int j = 0; j < g; j++) {
            View c = gridCards.get(j);
            int r = j / cols, col = j % cols;
            List<View> lastTv = tvCards.isEmpty() ? null : tvCards.get(tvCards.size() - 1);
            c.setNextFocusUpId(r == 0
                    ? (lastTv != null ? lastTv.get(Math.min(col, lastTv.size() - 1)).getId()
                       : d > 0 ? dockCards.get(Math.min(col, d - 1)).getId() : topId)
                    : gridCards.get(j - cols).getId());
            c.setNextFocusDownId(j + cols < g ? gridCards.get(j + cols).getId()
                    : r < lastRow ? gridCards.get(g - 1).getId() : c.getId());
            c.setNextFocusLeftId(col == 0 ? c.getId() : gridCards.get(j - 1).getId());
            c.setNextFocusRightId(col == cols - 1 || j == g - 1 ? c.getId() : gridCards.get(j + 1).getId());
        }
        wireKindRows();   // 4.4 «صفوف تحت المفضلة»: between the row above and the apps, when built
        if (edit != null) wireEditFocus();   // a rewiring while «تعديل المفضلة» is on (the row, the pills) keeps the mode's own
        if (appsEdit != null) wireAppsEditFocus();
    }

    /**
     * While «تعديل المفضلة» is on, Android's own focus search never leaves the row: UP from a tile is «تراجع» while it shows (else the
     * tile itself), DOWN its ×, and from the chip DOWN is the tile and the other ways stay on it. editKey moves the focus itself; this is
     * the net under it, for a key that reaches the views (on the TV the UP to the chip went astray and the seconds ran out).
     */
    private void wireEditFocus() {
        FavEdit e = edit;
        if (e == null || dockCards.isEmpty()) return;
        boolean chip = undoChip.getVisibility() == View.VISIBLE;
        for (View c : dockCards) {
            TextView x = xByCard.get(c);
            c.setNextFocusUpId(chip ? undoChip.getId() : c.getId());
            c.setNextFocusDownId(x != null ? x.getId() : c.getId());
            if (x != null) { x.setNextFocusUpId(c.getId()); x.setNextFocusDownId(x.getId()); }
        }
        View tile = dockCards.get(Math.min(e.at(), dockCards.size() - 1));
        undoChip.setNextFocusDownId(tile.getId());
        undoChip.setNextFocusUpId(undoChip.getId());
        undoChip.setNextFocusLeftId(undoChip.getId());
        undoChip.setNextFocusRightId(undoChip.getId());
    }

    // ---------------------------------------------------------------- motion
    // The focused card's size and the page's scroll run on springs (Spring: from talkies and Free My TV, MIT, THIRD_PARTY_NOTICES.md):
    // a new target keeps the speed it has, so held arrows glide and the rows slide on without a stop at each card. One frame callback
    // steps them all and stops once they have settled. With the TV's animations off (animator scale 0) everything goes straight there.
    private final java.util.Map<View, Spring> scaleSprings = new java.util.WeakHashMap<>();
    private final Spring scrollSpring = new Spring(0.34f, 1f, 0, 0.25f);   // no bounce: a page that overshoots looks wrong
    private boolean motionPosted, scrollGliding;
    private long motionNanos;

    /** The size of a card, by its spring (a little bounce, as the focus had). */
    private void scaleTo(View v, float scale) {
        if (!motionOn()) { scaleSprings.remove(v); v.setScaleX(scale); v.setScaleY(scale); return; }
        if (stage() != null) v.animate().cancel();
        Spring sp = scaleSprings.get(v);
        if (sp == null) scaleSprings.put(v, sp = new Spring(0.34f, 0.74f, v.getScaleX()));
        sp.target = scale;
        startMotion();
    }

    /** The page's scroll, by its spring; from where the page is now when nothing was moving it. */
    private void glideTo(int y) {
        couchAway(y);
        if (!motionOn()) { scrollSpring.snap(y); scroll.scrollTo(0, y); return; }
        if (!scrollGliding) scrollSpring.snap(scroll.getScrollY());   // from where the page is (nothing was gliding it)
        scrollSpring.target = y;
        scrollGliding = true;
        startMotion();
    }

    /** R-777 «كنبة»: the big clock leaves as the page goes down to the rows, and is there again as it goes back up */
    private void couchAway(int y) { if (couch != null) couch.away(y > 0, motionOn() ? Motion.move(this) : 0); }

    private boolean animationsOn = true;   // the TV's animator scale, read on each return to the front (not on every key)
    private final android.view.Choreographer.FrameCallback motionFrame = this::doMotion;   // one callback, posted again and again

    private boolean motionOn() { return animationsOn; }

    private void readAnimationScale() {
        animationsOn = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    private void startMotion() {
        if (motionPosted) return;
        motionPosted = true;
        motionNanos = 0;
        android.view.Choreographer.getInstance().postFrameCallback(motionFrame);
    }

    /** One frame: every spring a step, applied; posts itself again while any still moves. */
    private void doMotion(long now) {
        if (isDestroyed()) { motionPosted = false; return; }
        float dt = motionNanos == 0 ? 1 / 60f : Math.min(0.05f, (now - motionNanos) / 1e9f);
        motionNanos = now;
        boolean moving = scrollSpring.step(dt);
        if (moving || scrollGliding) scroll.scrollTo(0, Math.round(scrollSpring.value));   // and once more as it settles, on its target
        scrollGliding = moving;
        for (java.util.Iterator<java.util.Map.Entry<View, Spring>> it = scaleSprings.entrySet().iterator(); it.hasNext(); ) {
            java.util.Map.Entry<View, Spring> e = it.next();
            Spring sp = e.getValue();
            boolean m = sp.step(dt);
            e.getKey().setScaleX(sp.value);
            e.getKey().setScaleY(sp.value);
            if (m) moving = true;
            else if (sp.target == 1f) it.remove();   // at rest at its own size: nothing to keep
        }
        if (moving) android.view.Choreographer.getInstance().postFrameCallback(motionFrame);
        else motionPosted = false;
    }

    // ---------------------------------------------------------------- «كمّل المشاهدة»
    private LinearLayout tvRowsBox;
    private final List<List<View>> tvCards = new ArrayList<>();   // the row's cards, in order (the focus wiring; one row at most)
    private int tvRowsGen;   // a load that finishes after a newer one started is dropped
    private final List<TextView> tvNames = new ArrayList<>();   // «المظهر» recolours the row's name

    // their own thread: a slow provider or picture never holds up the apps' loader (the dock, the grid)
    private final java.util.concurrent.ExecutorService tvLoader = java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final long TV_PICTURES_MS = 8000;   // the pictures of one visit; what is not there by then keeps its title
    private String tvShownSig = "";
    private List<TvRows.Row> tvShown = new ArrayList<>();
    private int tvCells;   // the cells «كمّل المشاهدة» was cut into (rowCells() then): built again when that changes
    private final java.util.Map<TvRows.Item, ImageView> tvPics = new java.util.HashMap<>();
    private final java.util.Map<TvRows.Item, TextView> tvPlain = new java.util.HashMap<>();
    private final java.util.Set<TvRows.Item> tvPictured = new java.util.HashSet<>();

    /** The rows' words first (quick), shown; then their pictures as they come, within TV_PICTURES_MS. */
    private void loadTvRows() {
        if (tvRowsBox == null || cleanShown) return;   // «الوضع البسيط»: no extra rows
        final int gen = ++tvRowsGen;
        if (tvLoader.isShutdown()) return;
        tvLoader.execute(() -> {
            // G4: the setting is read here, on the row's own thread: a return no longer waits on the main thread for the screensaver's provider (a cross-process query)
            if (!TvRows.allowed(this) || !ConfigSnapshot.read(getApplicationContext()).watchNextOn) {   // not allowed, or turned off in the settings: no row
                runOnUiThread(() -> { if (gen == tvRowsGen && !isDestroyed() && tvRowsBox.getChildCount() > 0) { tvShownSig = ""; showTvRows(new ArrayList<>()); } });
                return;
            }
            List<TvRows.Row> rows = TvRows.load(this);
            String sig = tvSignature(rows);
            final List<TvRows.Row>[] on = new List[1];
            try {
                java.util.concurrent.CountDownLatch shown = new java.util.concurrent.CountDownLatch(1);
                runOnUiThread(() -> {
                    if (gen == tvRowsGen && !isDestroyed()) {
                        if (!sig.equals(tvShownSig)) { tvShownSig = sig; showTvRows(rows); }   // the same rows: nothing is built again
                        on[0] = tvShown;
                    }
                    shown.countDown();
                });
                shown.await();
            } catch (InterruptedException e) {
                return;
            }
            if (on[0] == null) return;
            List<TvRows.Row> missing = new ArrayList<>();   // only the cards still without their picture
            for (TvRows.Row r : on[0]) {
                TvRows.Row m = new TvRows.Row();
                for (TvRows.Item it : r.items) if (!tvPictured.contains(it)) m.items.add(it);
                missing.add(m);
            }
            TvRows.pictures(this, missing, TV_PICTURES_MS, (it, b) -> runOnUiThread(() -> {
                if (gen != tvRowsGen || isDestroyed()) { b.recycle(); return; }
                ImageView img = tvPics.get(it);
                if (img == null) { b.recycle(); return; }
                img.setImageBitmap(b);
                img.setVisibility(View.VISIBLE);
                TextView plain = tvPlain.get(it);
                if (plain != null) plain.setVisibility(View.GONE);
                tvPictured.add(it);
            }));
        });
    }

    /** What the rows say: a row's key, its cards' titles, lines, links, pictures and progress. */
    private static String tvSignature(List<TvRows.Row> rows) {
        List<String[]> parts = new ArrayList<>();
        for (TvRows.Row r : rows) {
            List<String> p = new ArrayList<>();
            p.add(r.key);
            p.add(r.title);
            for (TvRows.Item it : r.items) p.add(it.title + "\n" + it.meta + "\n" + it.link + "\n" + it.artUri + "\n" + it.progress);
            parts.add(p.toArray(new String[0]));
        }
        return TvRowsPick.signature(parts);
    }

    /**
     * «كمّل المشاهدة»: its name, then as many cards as there are favourites, each a favourite's width right under one (MainActivity.rowCell,
     * the band's padding): no row that runs off the screen, nothing cut. Fewer cards keep the favourites' widths, the rest is empty.
     */
    private void showTvRows(List<TvRows.Row> rows) {
        boolean had = getCurrentFocus() != null && isInTvRows(getCurrentFocus());
        int hadAt = had && !tvCards.isEmpty() ? Math.max(0, tvCards.get(0).indexOf(getCurrentFocus())) : 0;
        tvShown = rows;
        tvShownSig = tvSignature(rows);
        tvPics.clear();
        tvPlain.clear();
        tvPictured.clear();
        tvRowsBox.removeAllViews();
        tvCards.clear();
        tvNames.clear();
        int n = filmCells();
        tvCells = n;
        rowsCouch = couch != null;
        for (TvRows.Row r : rows) {
            TextView name = text(11, "sans-serif-medium", lightNow || nightOn || "sand".equals(lookNow) ? palette().gold : GOLD);
            rowHalo(name);
            name.setText(S.tv(TvRowsPick.WATCH_NEXT_TITLE));   // our words, whatever the apps call it
            tvNames.add(name);
            tvRowsBox.addView(name, rowTitle());
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setClipChildren(false);
            line.setClipToPadding(false);
            List<View> cards = new ArrayList<>();
            int shown = Math.min(n, r.items.size());
            for (int i = 0; i < shown; i++) {
                View box = tvCard(r.items.get(i));
                line.addView(box, underCell(i, n));
                cards.add(((ViewGroup) box).getChildAt(0));
            }
            for (int i = shown; i < n; i++) line.addView(new View(this), underCell(i, n));   // fewer cards: still a favourite's width each
            tvRowsBox.addView(line, llp(-1, -2, 0, 0, 0, couch != null ? bar(CouchPlan.ROW_NAME_GAP + CouchPlan.ROW_NAME) : 0));   // «كنبة»: as far from the next row as the rows of apps
            tvCards.add(cards);
        }
        wireFocus();
        if (had && !tvCards.isEmpty()) tvCards.get(0).get(Math.min(hadAt, tvCards.get(0).size() - 1)).requestFocus();   // the same card
        else if (had && !dockCards.isEmpty()) dockCards.get(0).requestFocus();   // the row went: back to the favourites
        fitTray();   // the bar is the screen's width while the row is under it, its tiles' width without it
    }

    /** R-796: the same rows in other cells: new cards have no picture yet, so they are asked for again (the words are not) */
    private void tvRowsAgain() {
        showTvRows(tvShown);
        loadTvRows();
    }

    /** how many cards a row under the tray holds: never one (TvRowsPick.cells), at most the cells a tray shows: no scroll here, no card cut */
    private int rowCells() { return stage() != null ? barShown() : Math.min(barShown(), TvRowsPick.cells(dockCards.size(), MIN_DOCK)); }

    /** «كمّل المشاهدة»: the same, but «tvOS» keeps its films wide */
    private int filmCells() { return tv != null ? TvosPlan.wides() : rowCells(); }

    /** card {@code i} of {@code n}: a favourite's cell; «كنبة» (R-777): the row fills the width between the look's two edges, whatever the tray's own */
    private LinearLayout.LayoutParams underCell(int i, int n) {
        if (couch == null) return dockCell(i, n, dockCards.size());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMarginStart(i == 0 ? 0 : bar(CouchPlan.CELL_GAP));
        return p;
    }

    /** the place of a row's title over its cards */
    private LinearLayout.LayoutParams rowTitle() { return couch != null ? llp(-2, -2, 0, bar(CouchPlan.ROW_TOP), 0, bar(CouchPlan.ROW_TITLE_GAP)) : llp(-2, -2, 0, dp(14), 0, dp(10)); }

    /** a halo in the light look, as the clock's lines; «كنبة»: a darker one, its rows' titles stand on the sky itself once the clock and its shade have left */
    private void rowHalo(TextView name) { name.setShadowLayer(dp(couch != null ? 5 : 3), 0, dp(1), couch != null ? 0xCC000000 : palette().shadow); }

    private boolean rowsCouch;   // «كمّل المشاهدة» was built with «كنبة»'s cells

    /** the rows' own room: «كنبة»'s cards stand on its edges, and the page can go far enough for the last row to be whole (CouchPlan.rowsY) */
    private void rowsRoom() {
        if (tvRowsBox == null || kindRowsBox == null) return;
        int side = couch != null ? 0 : bar(FavBar.PAD_SIDE), foot = couch != null ? bar(CouchPlan.ROWS_FOOT) : 0;
        boolean kinds = kindRowsBox.getChildCount() > 0;
        tvRowsBox.setPadding(side, 0, side, kinds || tvRowsBox.getChildCount() == 0 ? 0 : foot);
        kindRowsBox.setPadding(side, 0, side, kinds ? foot : 0);
        if (rowsCouch != (couch != null) && !tvShown.isEmpty()) { rowsCouch = couch != null; handler.post(() -> { if (!isDestroyed()) tvRowsAgain(); }); }
    }

    /** «كنبة»: the page for one row under the tray (R-776): whole, with its title and its app's name; false: another look */
    private boolean scrollToCouchRow(View line) {
        if (couch == null) return false;
        List<int[]> rows = new ArrayList<>();
        int at = 0;
        for (LinearLayout box : new LinearLayout[] {tvRowsBox, kindRowsBox}) for (int i = 1; i < box.getChildCount(); i += 2) {   // each row's name, then its cards
            ViewGroup cards = (ViewGroup) box.getChildAt(i);
            if (cards == line) at = rows.size();
            int y = box.getTop() + cards.getTop(), high = ((ViewGroup) cards.getChildAt(0)).getChildAt(0).getHeight();
            rows.add(new int[] {box.getTop() + box.getChildAt(i - 1).getTop(), y + high, y + cards.getHeight()});
        }
        if (rows.isEmpty()) return false;
        int[] top = new int[rows.size()], foot = new int[top.length], bottom = new int[top.length];
        for (int i = 0; i < top.length; i++) { top[i] = rows.get(i)[0]; foot[i] = rows.get(i)[1]; bottom[i] = rows.get(i)[2]; }
        glideTo(Math.max(0, Math.min(CouchPlan.rowsY(couch.over(), top, foot, bottom, at, sh()), Math.max(0, content.getHeight() - scroll.getHeight()))));
        return true;
    }

    private boolean isInTvRows(View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) if (p == tvRowsBox) return true;
        return false;
    }

    /**
     * A card: the picture (or its title on a plain card until it comes), a gold line of how far in. On the focus it is like a favourite:
     * the page stays at the top with the clock and the photo, and its name (and the episode) is the line above the favourites.
     */
    private View tvCard(TvRows.Item it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        FrameLayout card = new AspectFrame(this);
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(10)); }
        });
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1C1C1E);
        card.setBackground(bg);
        TextView plain = text(13, "sans-serif-medium", Color.WHITE);   // the title on the plain card, until (unless) the picture comes
        plain.setText(it.title);
        plain.setGravity(Gravity.CENTER);
        plain.setPadding(dp(12), dp(8), dp(12), dp(8));
        card.addView(plain, new FrameLayout.LayoutParams(-1, -1));
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setVisibility(View.GONE);
        card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        tvPics.put(it, img);
        tvPlain.put(it, plain);
        if (it.progress >= 0) {   // how far in: a gold line at the foot, from the right
            View track = new View(this);
            track.setBackgroundColor(0x66000000);
            card.addView(track, new FrameLayout.LayoutParams(-1, dp(4), Gravity.BOTTOM));
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(-1, dp(4), Gravity.BOTTOM | Dir.start());
            View fill = new View(this);
            fill.setBackgroundColor(GOLD);
            card.addView(fill, fp);
            card.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, or, ob) -> {
                int w = Math.round((rr - l) * it.progress);
                if (fill.getLayoutParams().width != w) { fill.getLayoutParams().width = w; fill.requestLayout(); }
            });
        }
        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(dp(10));
        ring.setStroke(dp(2), 0xE6FFFFFF);
        View shine = new View(this);
        shine.setBackground(ring);
        shine.setAlpha(0f);
        card.addView(shine, new FrameLayout.LayoutParams(-1, -1));
        box.addView(card, new LinearLayout.LayoutParams(-1, -2));
        if (!it.empty) card.setOnClickListener(v -> guarded(ParentalPolicy.GRID, it.pkg, it.title, () -> TvRows.open(this, it)));   // the app's own lock first; the «ما يشارك» card opens nothing
        card.setOnFocusChangeListener((v, has) -> {
            scaleTo(v, has ? 1.12f : 1f);   // as a favourite
            v.animate().translationZ(has ? dp(GlowLook.LIFT_DP) : 0).setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
            shine.animate().alpha(has ? 1f : 0f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
            if (!has) return;
            lastFocusedId = v.getId();
            fadeGlow(1f);
            View line = (View) box.getParent();
            int at = tvRowsBox.indexOfChild(line) / 2;   // the box holds each row's name, then its cards
            if (at >= 0 && at < tvNames.size()) tvNames.get(at).setText(S.tv(TvRowsPick.WATCH_NEXT_TITLE) + S.sep() + (it.meta.isEmpty() ? it.title : it.title + S.sep() + it.meta));
            scrollToTvRow(line);   // below the first screen: the home slides up to the row; ▲ to the tray slides it back (glideTo(0))
        });
        return box;
    }

    /** «كمّل المشاهدة» below the first screen: the row (its name over it) a little above the screen's middle. */
    private void scrollToTvRow(View line) {
        if (!line.isLaidOut()) {   // R-793: the row was built again under the focus: its place is known after the next layout (before it the page went to a wrong one, the card under the screen)
            line.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    line.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    if (!isDestroyed() && line.hasFocus()) scrollToTvRow(line);
                }
            });
            return;
        }
        if (scrollToCouchRow(line)) return;
        int y = tvRowsBox.getTop() + line.getTop();
        int max = Math.max(0, content.getHeight() - scroll.getHeight());
        glideTo(Math.max(0, Math.min(y - (int) (getResources().getDisplayMetrics().heightPixels * 0.42f), max)));
    }

    // ---------------------------------------------------------------- 4.4 «صفوف تحت المفضلة» (AppKinds)
    // The home stays as it is: nothing of these rows exists until ▼ is pressed on the favourites (or on the last row of «كمّل المشاهدة»); then
    // they are built on the spot from the apps already in memory (no query, no picture to fetch: each card shows a copy of its tile's art), wired
    // between the row above and «كل التطبيقات», and the key goes on to them. ▲ goes back up row by row to the favourites, Back at once.
    private LinearLayout kindRowsBox;
    private final List<List<View>> kindCards = new ArrayList<>();   // each row's cards, in order
    private final List<TextView> kindNames = new ArrayList<>();
    private List<App> kindApps = new ArrayList<>();   // the favourites, then «كل التطبيقات», as showApps last had them
    private String kindSig = "";   // what the rows on the screen were built from: the same, nothing is built again (the focus keeps its card)
    private boolean kindRevealed;   // ▼ was pressed below the favourites in this process: the rows follow the apps from now on
    static final String KIND_TAG = "kind-row";
    private boolean kindToldOnce;   // the «not from the tray» log line, once per screen

    /** the setting («صفوف تحت المفضلة», ConfigSnapshot.rowsOn; before the first answer: by the look on the screen), never in «الوضع البسيط» or an edit mode */
    private boolean kindRowsWanted() {
        if (kindRowsBox == null || cleanShown || edit != null || appsEdit != null) return false;
        ConfigSnapshot s = ConfigSnapshot.known();   // never a query: this is the key's own thread
        return s == null ? couch != null || tv != null : s.rowsOn();
    }

    /** ▼ on a favourite, or on the last row of «كمّل المشاهدة»: the rows are built now, so the focus finds them */
    /**
     * True when this ▼ is taken here: the rows were just built, so the focus moves to them only once they are laid out (a card with no place
     * yet left the page where it was, the emulator's run 60); the page then slides to them as on any later ▼.
     */
    private boolean revealKindRows(View from) {
        if (from == null || !kindRowsWanted()) return false;
        boolean onTray = dockCards.contains(from) || (from == allAppsCard && allAppsCard != null) || (from == settingsCard && settingsCard != null);
        boolean onLastTv = !tvCards.isEmpty() && tvCards.get(tvCards.size() - 1).contains(from);
        if (!onTray && !onLastTv) {
            if (!kindRevealed && !kindToldOnce) { kindToldOnce = true; android.util.Log.i("UrTVHome", "kind rows: down not from the tray or the last row above, nothing built"); }   // once
            return false;
        }
        if (onTray && trayBelow(from)) return false;   // R-634
        kindRevealed = true;
        boolean had = !kindCards.isEmpty();
        showKindRows();
        android.util.Log.i("UrTVHome", "kind rows: " + kindCards.size() + " built from " + kindApps.size() + " apps (down from " + (onTray ? "the tray" : "watch next") + ")");   // counts only
        if (had || kindCards.isEmpty() || (onTray && !tvCards.isEmpty())) return false;   // laid out already, nothing to go to, or «كمّل المشاهدة» is the next row
        final int at = Math.max(0, (onTray ? dockCards : tvCards.get(tvCards.size() - 1)).indexOf(from));
        kindRowsBox.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                kindRowsBox.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                if (kindCards.isEmpty() || isDestroyed()) return;
                List<View> first = kindCards.get(0);
                View f = getCurrentFocus();
                if (f == from || f == null) first.get(Math.min(at, first.size() - 1)).requestFocus();   // the person has not moved on meanwhile
            }
        });
        return true;   // the focus stays on the tray this one frame; never lost
    }

    /** «زجاجي» in rows: ▼ on this tile goes to another tile of the tray */
    private boolean trayBelow(View c) {
        int id = c.getNextFocusDownId();
        if (id == View.NO_ID || id == c.getId()) return false;
        for (View t : dockCards) if (t.getId() == id) return true;
        return allAppsCard != null && allAppsCard.getId() == id || settingsCard != null && settingsCard.getId() == id;
    }

    private void clearKindRows() {
        if (kindRowsBox == null) return;
        boolean had = getCurrentFocus() != null && isIn(kindRowsBox, getCurrentFocus());
        kindRowsBox.removeAllViews();
        kindCards.clear();
        kindNames.clear();
        kindSig = "";
        kindRevealed = false;
        rowsRoom();
        appsTitle();
        wireFocus();
        if (had && !dockCards.isEmpty()) dockCards.get(0).requestFocus();   // never lost: back to the favourites
    }

    /** The rows from the apps in memory (AppKinds.rows): at most as many cards as the tray shows whole, each a favourite's width, none cut. */
    private void showKindRows() {
        if (!kindRowsWanted()) { if (!kindSig.isEmpty() || kindRowsBox.getChildCount() > 0) clearKindRows(); return; }
        ConfigSnapshot snap = ConfigSnapshot.known();
        String match = snap == null || "auto".equals(snap.matchApp) || "none".equals(snap.matchApp) ? null : snap.matchApp;
        int n = rowCells();
        Map<String, App> by = new HashMap<>();
        List<String> pkgs = new ArrayList<>(), kinds = new ArrayList<>();
        for (App a : kindApps) {
            if (a == null || a.pkg == null || InputFav.isInput(a.pkg) || GamesTile.is(a.pkg) || by.containsKey(a.pkg)) continue;
            by.put(a.pkg, a);
            pkgs.add(a.pkg);
            kinds.add(AppKinds.of(a.pkg, a.kind, match));
        }
        List<String[]> rows = AppKinds.rows(pkgs, kinds, n);
        StringBuilder sig = new StringBuilder().append(n).append(';').append(dockCards.size()).append(';').append(lookNow).append(lightNow).append(couch != null);
        for (String[] r : rows) sig.append('|').append(String.join(",", r));
        if (sig.toString().equals(kindSig)) return;   // the same rows: the cards (and the focus on one) stay
        View f = getCurrentFocus();
        int hadRow = -1, hadAt = 0;
        for (int r = 0; f != null && r < kindCards.size(); r++) if (kindCards.get(r).contains(f)) { hadRow = r; hadAt = kindCards.get(r).indexOf(f); }
        kindSig = sig.toString();
        kindRowsBox.removeAllViews();
        kindCards.clear();
        kindNames.clear();
        for (String[] r : rows) {
            TextView name = text(11, "sans-serif-medium", lightNow || nightOn || "sand".equals(lookNow) ? palette().gold : GOLD);
            rowHalo(name);
            name.setText(S.tv(AppKinds.title(r[0])));
            kindNames.add(name);
            kindRowsBox.addView(name, rowTitle());
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setClipChildren(false);
            line.setClipToPadding(false);
            List<View> cards = new ArrayList<>();
            int shown = r.length - 1;
            for (int i = 0; i < shown; i++) {
                View box = kindCard(by.get(r[i + 1]), r[0]);
                line.addView(box, tv != null ? dockCell(i, n) : underCell(i, n));
                cards.add(((ViewGroup) box).getChildAt(0));
            }
            for (int i = shown; i < n; i++) line.addView(new View(this), tv != null ? dockCell(i, n) : underCell(i, n));   // fewer apps: still a favourite's width each
            kindRowsBox.addView(line, llp(-1, -2, 0, 0, 0, tv != null ? bar(TvosPlan.TILE_GAP) : 0));   // «tvOS»: the same step from every row to the next title
            kindCards.add(cards);
        }
        nightTiles();
        rowsRoom();
        appsTitle();
        wireFocus();
        if (hadRow >= 0) {   // the card had the focus and was built again: the same place, or the nearest one left
            if (hadRow < kindCards.size()) kindCards.get(hadRow).get(Math.min(hadAt, kindCards.get(hadRow).size() - 1)).requestFocus();
            else if (!kindCards.isEmpty()) kindCards.get(kindCards.size() - 1).get(0).requestFocus();
            else if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
        }
    }

    private static boolean isIn(View box, View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) if (p == box) return true;
        return false;
    }

    /** One app of a row: its tile's art (a copy: a drawable has one view), the focus as «كمّل المشاهدة»'s card; OK opens it behind its own lock. */
    private View kindCard(App app, String kind) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        AspectFrame card = new AspectFrame(this);
        final boolean squares = tv != null;   // R-1494 «tvOS»: the tray's own squares, in its cells
        final int corner = squares ? bar(TvosPlan.tileRadius()) : dp(10);
        if (squares) card.ratio = 1f;
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setTag(KIND_TAG);
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), corner); }
        });
        GradientDrawable bg = new GradientDrawable();
        final Drawable face = squares && app.icon != null ? app.icon : app.art;
        bg.setColor(face == app.icon && squares ? 0 : app.isBanner && !app.calm ? 0xFF1C1C1E : app.composed ? 0 : TileArt.LIGHT);   // as the apps' own tiles
        card.setBackground(bg);
        Drawable.ConstantState cs = face == null ? null : face.getConstantState();
        Drawable art = cs == null ? null : cs.newDrawable(getResources());
        if (art != null) {
            ImageView img = new ImageView(this);
            img.setImageDrawable(art);
            if (squares || app.isBanner || app.composed) img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            else { img.setScaleType(ImageView.ScaleType.FIT_CENTER); img.setPadding(dp(22), dp(14), dp(22), dp(14)); }
            card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        } else {   // no art to copy: its name on the plain card
            TextView plain = text(13, "sans-serif-medium", Color.WHITE);
            plain.setText(app.label);
            plain.setGravity(Gravity.CENTER);
            plain.setPadding(dp(12), dp(8), dp(12), dp(8));
            card.addView(plain, new FrameLayout.LayoutParams(-1, -1));
        }
        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(dp(10));
        ring.setStroke(dp(2), 0xE6FFFFFF);
        View shine = new View(this);
        shine.setBackground(ring);
        shine.setAlpha(0f);
        card.addView(shine, new FrameLayout.LayoutParams(-1, -1));
        box.addView(card, new LinearLayout.LayoutParams(-1, -2));
        final TextView under = stage() == null ? null : rowName(app.label);   // R-776 «كنبة»: the focused app's name under it, as under the tray; «tvOS» too since its icons are squares
        final int out = bar(squares ? TvosPlan.NAME_OUT : CouchPlan.ROW_NAME_OUT);
        if (under != null) box.addView(under, llp(-1, -2, -out, bar(CouchPlan.ROW_NAME_GAP), -out, 0));
        final String pkg = app.pkg, label = app.label, category = app.category;
        final ComponentName component = app.component;
        card.setOnLongClickListener(v -> { optionsHintUsed(); showAppMenu(v, pkg, dockPackages().contains(pkg)); return true; });   // R-1729: held, the app's own menu, here as everywhere
        card.setOnClickListener(v -> guarded(ParentalPolicy.GRID, pkg, label, () -> launch(new Intent(Intent.ACTION_MAIN)
                .addCategory(category)
                .setComponent(component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))));
        card.setOnFocusChangeListener((v, has) -> {
            scaleTo(v, has ? 1.12f : 1f);   // as a favourite, as «كمّل المشاهدة»
            v.animate().translationZ(has ? dp(GlowLook.LIFT_DP) : 0).setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
            if (!squares) shine.animate().alpha(has ? 1f : 0f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();   // «tvOS»: no line round it, the focus is its size, as in the tray
            if (under != null) under.animate().alpha(has ? 1f : 0f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
            if (!has) return;
            lastFocusedId = v.getId();
            fadeGlow(1f);
            View line = (View) box.getParent();
            // the row's label is its kind only (the supervisor's review: «أفلام ومسلسلات، يوتيوب» repeated the card)
            scrollToKindRow(line);
        });
        return box;
    }

    /** an app's name in a row of «كنبة»: laid out with the row (no work at a key), seen while its card has the focus; a little wider than the card, so a long one is whole */
    private TextView rowName(String label) {
        TextView t = text(24, "sans-serif-medium", nightOn ? palette().ink : Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, bar(CouchPlan.NAME) * CouchHome.big(getResources().getConfiguration().fontScale));
        t.setShadowLayer(dp(12), 0, 0, 0x99000000);   // as the name under the tray (zoomLabel)
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setAlpha(0f);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    /** the row (its name over it) a little above the screen's middle, as «كمّل المشاهدة»; a row just built is placed once it is laid out */
    private void scrollToKindRow(View line) {
        if (!line.isLaidOut() || !kindRowsBox.isLaidOut()) {
            line.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    v.removeOnLayoutChangeListener(this);
                    if (v.findFocus() != null) scrollToKindRow(line);
                }
            });
            return;
        }
        if (scrollToCouchRow(line)) return;
        int y = kindRowsBox.getTop() + line.getTop();
        int max = Math.max(0, content.getHeight() - scroll.getHeight());
        glideTo(Math.max(0, Math.min(y - (int) (getResources().getDisplayMetrics().heightPixels * 0.42f), max)));
    }

    /**
     * The rows' own D-pad targets (one row per press, the row reads from the right as «كمّل المشاهدة»), then the rows around them lead in:
     * the last row above (the favourites, or «كمّل المشاهدة») goes down to the first of these, the first apps row comes up from the last.
     */
    private void wireKindRows() {
        if (kindCards.isEmpty()) return;
        int d = dockCards.size(), g = homeGrid() ? gridCards.size() : 0, last = kindCards.size() - 1;
        List<View> above = !tvCards.isEmpty() ? tvCards.get(tvCards.size() - 1) : null;
        for (int r = 0; r <= last; r++) {
            List<View> row = kindCards.get(r);
            for (int i = 0; i < row.size(); i++) {
                View c = row.get(i);
                c.setNextFocusUpId(r > 0 ? kindCards.get(r - 1).get(Math.min(i, kindCards.get(r - 1).size() - 1)).getId()
                        : above != null ? above.get(Math.min(i, above.size() - 1)).getId()
                        : d > 0 ? dockCards.get(Math.min(i, d - 1)).getId() : c.getId());
                c.setNextFocusDownId(r < last ? kindCards.get(r + 1).get(Math.min(i, kindCards.get(r + 1).size() - 1)).getId()
                        : g > 0 ? gridCards.get(Math.min(i, g - 1)).getId() : c.getId());
                c.setNextFocusLeftId(i == row.size() - 1 ? c.getId() : row.get(i + 1).getId());   // the row reads from the right
                c.setNextFocusRightId(i == 0 ? c.getId() : row.get(i - 1).getId());
            }
        }
        List<View> first = kindCards.get(0), bottom = kindCards.get(last);
        if (above != null) {
            for (int i = 0; i < above.size(); i++) above.get(i).setNextFocusDownId(first.get(Math.min(i, first.size() - 1)).getId());
        } else {
            for (int i = 0; i < d; i++) {   // «زجاجي» in rows: a card whose ▼ stays in the tray keeps it
                View c = dockCards.get(i);
                if (!trayBelow(c)) c.setNextFocusDownId(first.get(Math.min(i, first.size() - 1)).getId());
            }
            int end = first.get(Math.max(0, Math.min(d, first.size()) - 1)).getId();
            if (allAppsCard != null && d > 0 && !trayBelow(allAppsCard)) allAppsCard.setNextFocusDownId(end);
            if (settingsCard != null && !trayBelow(settingsCard)) settingsCard.setNextFocusDownId(end);
        }
        for (int j = 0; j < Math.min(cols, g); j++) gridCards.get(j).setNextFocusUpId(bottom.get(Math.min(j, bottom.size() - 1)).getId());
    }

    /** the first grid row on the screen while the focus is in the grid (GridWindow): the page moves a whole row at a time */
    private int gridFirst;

    private void scrollToRow(View tileBox) {
        View row = (View) tileBox.getParent();
        int at = grid.indexOfChild(row);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int max = Math.max(0, content.getHeight() - scroll.getHeight());
        if (at == 0 && tvCards.isEmpty() && kindCards.isEmpty()) {   // the first grid row: the dock band slides up to the top edge (the tray, then the row under it); with rows between them it is a row like the others (R-779: it was under the screen)
            gridFirst = 0;
            // 4.4 beta 4 (the tester, step 71: the iqama bar over the apps page's first row): the bar keeps the top edge, the tray stops under it
            int barH = adhanBar.getVisibility() == View.VISIBLE ? Math.max(adhanBar.getHeight(), dp(26)) : 0;
            glideTo(Math.max(0, Math.min(hero.getTop() + bottomBlock.getTop() + tray.getTop() - barH, max)));
            return;
        }
        // 4.4 beta 2 (the owner's test of 525: the first row cut at the top, the focused one partly off): whole rows only, the focused one always
        // whole between a safe top and a safe bottom; the page moves only when the focus leaves the rows shown (GridWindow)
        int n = grid.getChildCount();
        int[] tops = new int[n], bottoms = new int[n];
        for (int i = 0; i < n; i++) { View c = grid.getChildAt(i); tops[i] = grid.getTop() + c.getTop(); bottoms[i] = grid.getTop() + c.getBottom(); }
        gridFirst = GridWindow.first(tops, bottoms, at, gridFirst, Math.round(screenH * GridWindow.SAFE_TOP), screenH - Math.round(screenH * GridWindow.SAFE_BOTTOM));
        glideTo(Math.max(0, Math.min(tops[gridFirst] - Math.round(screenH * GridWindow.SAFE_TOP), max)));
    }

    // ---------------------------------------------------------------- inputs

    // ---------------------------------------------------------------- dock editing

    private final Map<String, View> cardByPkg = new HashMap<>();
    static final int MIN_DOCK = Dock.MIN, MAX_DOCK = Dock.MAX;

    /**
     * After «تحديث تلفزيوني» replaced this app, the first start finds the «update in progress» record: the update screen opens once and says how it
     * went (it removes the record). Nothing happens without a record, so a normal start costs one missing-file check.
     */
    private static long updateResultAt;   // when the update screen was last opened from here (the singleTop UpdateActivity is the other half: step 47 saw two within 0.16 s)

    private void showUpdateResult() {
        if (android.os.SystemClock.elapsedRealtime() - updateResultAt < 3000) return;   // asked twice in a row (a resume and the one after it): once
        final android.content.Context app = getApplicationContext();
        // G4: the package manager and the update record are read off the main thread (every return asked them before its first frame); the screen opens after, on it
        new Thread(() -> {
            boolean due;
            try {
                if (sa.urtv.home.phone.PhoneUpdater.isBusy()) return;   // an update running in this very process: its own screen says how it goes
                if (sa.urtv.home.phone.PhoneUpdater.confirmKnown()) return;   // an install confirm is still pending: the record stays unread until it is answered
                long mine = sa.urtv.home.phone.PhoneUpdater.installedCode(app, app.getPackageName());
                due = sa.urtv.home.phone.UpdateRecords.peek(new sa.urtv.home.phone.UpdateStore(app), mine).kind != sa.urtv.home.phone.UpdateRecords.Kind.NONE;
            } catch (RuntimeException e) {
                return;
            }
            if (due) runOnUiThread(() -> {
                if (!resumed || isDestroyed() || android.os.SystemClock.elapsedRealtime() - updateResultAt < 3000) return;
                updateResultAt = android.os.SystemClock.elapsedRealtime();
                try {
                    launchGuarded(ParentalPolicy.UPDATE_SCREEN, new Intent(this, UpdateActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), S.t("تحديث تلفزيوني"));   // the result of an update: behind «قفل الإعدادات» like the rest of the screen
                } catch (RuntimeException ignored) { }
            });
        }, "home-update-result").start();
    }

    /** The launcher's settings file, shared with DockReceiver. */
    private android.content.SharedPreferences prefs() { return Dock.prefs(this); }

    /** The user's dock if they edited it, else res/values/config.xml. */
    private String[] loadDock() {
        String saved = prefs().getString("dock", null);
        List<String> row = GamesTile.read(java.util.Arrays.asList(saved != null ? (saved.isEmpty() ? new String[0] : saved.split(","))
                             : getResources().getStringArray(R.array.dock_apps)), Dock.gamesPlaced(this));
        gamesShown = Dock.gamesHere(this);
        if (!gamesShown) row.remove(GamesTile.PKG);   // off, or kids mode: no tile and no room for one
        return row.toArray(new String[0]);
    }

    /** «الألعاب» was there to be a tile when the row was last read (Dock.gamesHere) */
    private boolean gamesShown;

    /** the games were turned on or off, kids mode began or ended, or the app that has them came: the row is read again (true: build it) */
    private boolean gamesTurned() {
        if (Dock.gamesHere(this) == gamesShown) return false;
        dockApps = loadDock();
        return true;
    }


    // ---------------------------------------------------------------- «تعديل المفضلة»

    /** The settings' «تعديل المفضلة» asks the home screen for this mode with this extra (FavEdit has the rules). */
    static final String EXTRA_EDIT = "edit_favourites";
    private static final int CORAL = 0xFFEE8B70;

    private FavEdit edit;                 // null: the mode is off
    private List<String> editStart = new ArrayList<>();   // the row the mode started with (the inputs it showed: one of them taken out is the person's choice)
    private boolean wantEdit;             // asked for from the settings, waiting for the favourites to be on screen
    private TextView editHint, undoChip;
    private final Map<View, TextView> xByCard = new HashMap<>();
    private final Map<View, GradientDrawable> ringByCard = new HashMap<>();
    /** LAYOUT.md §5: the dock tiles' 1.5 px edges, recoloured with the light (applyLook) */
    private final List<GradientDrawable> tileEdges = new ArrayList<>();
    static int tileEdge(boolean light) { return light ? 0x2E14161A : 0x24FFFFFF; }
    private final Map<View, View> shineByCard = new HashMap<>();
    private long lastEditStep;
    private final Runnable undoExpiry = () -> { if (edit != null) { edit.expire(SystemClock.uptimeMillis()); paintEdit(); } };

    private void buildEditViews(FrameLayout root) {
        editHint = text(13, "sans-serif-medium", 0xFFFFFFFF);
        editHint.setText(S.tv(FavEdit.HINT));
        editHint.setSingleLine(true);
        editHint.setGravity(Gravity.CENTER);
        editHint.setPadding(dp(18), dp(6), dp(18), dp(6));
        editHint.setVisibility(View.GONE);   // its glass: paintEditChrome, as each mode starts
        root.addView(editHint, lp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(30), 0, 0));

        undoChip = undoChipView();
        undoChip.setOnClickListener(v -> { if (edit != null) applyEdit(edit.undo(SystemClock.uptimeMillis())); });
        root.addView(undoChip, lp(-2, -2, Gravity.BOTTOM | Dir.end(), Dir.rtl() ? dp(68) : 0, 0, Dir.rtl() ? 0 : dp(68), dp(150)));

        appsUndoChip = undoChipView();   // «تعديل التطبيقات»: under the hint line, UP from the grid's first row
        appsUndoChip.setOnClickListener(v -> { if (appsEdit != null) applyAppsEdit(appsEdit.undo(SystemClock.uptimeMillis())); });
        root.addView(appsUndoChip, lp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(78), 0, 0));
    }

    // ---------------------------------------------------------------- «خلّ تلفزيونك يفتح على UrTV»

    static final String NUDGE_PREFS = "home_nudge";
    private LinearLayout nudge;
    private TextView nudgeCard, nudgeLater, nudgeAsk;   // nudgeAsk: «وين أنت؟…», the city question's words before its two buttons

    /**
     * the bar at the top while we are not the TV's Home (HomeNudgeRule): ONE short line, so it never covers a card (the first version was a two-line card with a button under it, over the
     * prayer card); OK on it opens «إعداد تلفزيوني» (behind its lock like every way in), «لاحقاً» hides it for 7 days, then 30, then for good. It is reachable with the remote: it takes the
     * focus the first time it shows, UP from the top row reaches it (wireNudge), and Back while it is focused hides it.
     */
    private void buildHomeNudge(FrameLayout root) {
        nudge = new LinearLayout(this);
        nudge.setOrientation(LinearLayout.HORIZONTAL);
        nudge.setLayoutDirection(Dir.layout());
        nudge.setGravity(Gravity.CENTER_VERTICAL);
        nudgeCard = text(NUDGE_SP, "sans-serif-medium", 0xFFFFFFFF);
        nudgeCard.setText(S.t("خلّ تلفزيونك يفتح على UrTV"));
        nudgeCard.setGravity(Gravity.CENTER);
        nudgeCard.setSingleLine(true);
        nudgeCard.setPadding(dp(10), dp(4), dp(10), dp(4));
        nudgeCard.setMaxWidth(dp(420));
        nudgeCard.setFocusable(true);
        nudgeCard.setClickable(true);
        nudgeCard.setId(View.generateViewId());
        nudgeCard.setOnClickListener(v -> {
            if (nudgeIsNotice) { dismissNotice(); return; }   // 4.3.3: «تم» on a notice
            if (nudgeIsWhatsNew) { whatsNewAnswered(); guarded(ParentalPolicy.GRID, null, S.t("الجديد في التحديث"), () -> launch(new Intent(this, WhatsNewActivity.class))); return; }   // 4.4 «شوف»: the page (read only: no app of the lists, nothing it locks)
            if (nudgeIsLite) { liteAnswer(true); return; }   // 4.4: «الوضع الخفيف»
            if (nudgeIsDoctor) { doctorCodeShown = true; updateHomeNudge(false); return; }   // 4.3.7: «ثبّته» says Downloader's code on the same bar (nothing is installed by us)
            if (nudgeIsResume) { guarded(ParentalPolicy.PILL_LISTEN, null, "تلاوة وأذان", () -> { sa.urtv.home.tilawah.MusicService.resumeCutOff(this); updateHomeNudge(false); }); return; }   // goes on only when the person pressed it
            if (nudgeIsUpdate) cardCount();
            if (nudgeIsUpdate) { launchGuarded(ParentalPolicy.PILL_UPDATES, new Intent(this, UpdateActivity.class).putExtra("finish", nudgeIsFinish), "تحديث تلفزيوني"); return; }
            if (nudgeIsCity) { openCity(); return; }   // 4.3.1: the same bar asks for the city while it is due
            if (nudgeIsRemote) { SetupGate.guard(this, () -> sa.urtv.home.setup.RescueActivity.open(this), () -> { }); return; }   // 4.4 (R-594): its page asks first
            if (nudgeIsStock) {   // 4.4: the TV's own «Home app» choice (no adb needed); where the TV has none, «إعداد تلفزيوني» and its «تراجع»
                sa.urtv.home.setup.SetupHook.stockTaken(this);   // review A2-F1: HOME_WANTED goes too
                Intent hs = new Intent(android.provider.Settings.ACTION_HOME_SETTINGS);
                if (getPackageManager().resolveActivity(hs, 0) != null) launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, hs, "إعدادات التلفزيون");
                else guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("إعداد تلفزيوني"), () -> launch(new Intent(this, sa.urtv.home.setup.SetupActivity.class)));
                return;
            }
            if (nudgeIsLost) { SetupGate.guard(this, this::homeBack, () -> { }); return; }   // R-1440
            if (nudgeIsOverlay) { launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, Extras.intent(this, overlayForKey ? "settingskey" : "overlay"), "إضافات تلفزيونك"); overlayAfterOffer(); return; }   // 4.4: the add-on's own offer for «فوق تطبيق آخر»; the bar is done either way
            if (nudgeIsExtras) {   // 4.4: we heal it where we may write the list; else the TV's accessibility settings, behind the sleep lock
                if (A11yHeal.canHeal(this)) { A11yHeal.check(getApplicationContext(), "fix-nudge"); Say.make(this, S.t("شغّلنا إضافات تلفزيونك من جديد"), android.widget.Toast.LENGTH_LONG).show(); handler.postDelayed(() -> updateHomeNudge(false), 4000); return; }
                Say.make(this, S.tv(ExtrasActivity.STUCK_FIX), android.widget.Toast.LENGTH_LONG).show();
                launchGuarded(ParentalPolicy.SLEEP_ACCESSIBILITY, new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS), "إعدادات التلفزيون");
                return;
            }
            if (nudgeIsHeal) healDue = healOnScreen = false;   // #85: the setup below turns it on
            try { guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("إعداد تلفزيوني"), () -> launch(new Intent(this, sa.urtv.home.setup.SetupActivity.class))); } catch (RuntimeException ignored) { }
        });
        nudgeLater = text(NUDGE_SP, "sans-serif-medium", 0xFFFFFFFF);
        nudgeLater.setText(S.t("لاحقاً"));
        nudgeLater.setGravity(Gravity.CENTER);
        nudgeLater.setPadding(dp(10), dp(4), dp(10), dp(4));
        nudgeLater.setFocusable(true);
        nudgeLater.setClickable(true);
        nudgeLater.setId(View.generateViewId());
        nudgeLater.setOnClickListener(v -> snoozeNudge());
        nudgeAsk = text(NUDGE_SP, "regular", 0xFFFFFFFF);   // 4.4 the owner («make it small»): the home's secondary size
        nudgeAsk.setText(S.tv(CITY_ASK));
        nudgeAsk.setMaxLines(2);   // never «…»: the city question is one short line; a longer notice wraps (keepNudgeClear keeps the strip to NUDGE_MAX of the screen)
        nudgeAsk.setPadding(dp(10), dp(4), dp(6), dp(4));
        nudgeAsk.setGravity(Gravity.CENTER);
        nudgeAsk.setVisibility(View.GONE);
        nudge.addView(nudgeAsk, new LinearLayout.LayoutParams(-2, -2));
        nudge.addView(nudgeCard, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-2, -2);
        lp2.setMarginStart(dp(2));
        nudge.addView(nudgeLater, lp2);
        nudge.setPadding(dp(4), dp(2), dp(4), dp(2));
        nudge.setVisibility(View.GONE);
        root.addView(nudge, lp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(30), 0, 0));
        nudge.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> keepNudgeClear());   // and the weather line's own (where it is made)
        onTree(() -> { nudge.getViewTreeObserver().addOnPreDrawListener(() -> { nudgeFollows(); return true; }); });
    }

    /** 4.4 the sweep: px at 1080p between the nudge strip and what stands beside it (the top row of buttons, the weather line under «صباح الخير») */
    static final int NUDGE_CLEAR_PX = 16;
    /** 4.4 the owner («the notification, make it small»): the strip's text size (the home's secondary size), its widest share of the screen */
    static final int NUDGE_SP = 12;
    static final float NUDGE_MAX = 0.40f;
    /** the city question, short enough for one line of the compact strip (never cut with «…») */
    static final String CITY_ASK = S.n("اختر مدينتك للطقس والصلاة");

    /**
     * The compact strip sits on the top row: right after the row of round buttons (on its end side), its middle on the row's middle, NUDGE_CLEAR_PX
     * from it, at most NUDGE_MAX of the screen wide (a longer notice wraps to two lines), and never over the greeting, the weather line or the clock beside it, nor
     * over the buttons: what does not fit between them is said shorter (NudgeFit).
     */
    private final int[] nudgeBeside = new int[14], nudgeBesideNow = new int[14];

    /** R-969: the row moves without a new layout too (the home coming in, «tvOS»'s larger button, the page's scroll): the strip goes with it, looked at before each picture while it is shown */
    private void nudgeFollows() {
        if (nudge == null || couch != null || nudge.getVisibility() != View.VISIBLE) return;
        int[] at = new int[2];
        int i = 0;
        for (View v : new View[] {pillBar, tv != null ? tv.pill : sport != null ? sport.line : weatherLine, tv != null || sport != null ? null : (View) greeting.getParent()}) {
            if (v != null) v.getLocationInWindow(at); else at[0] = at[1] = 0;
            nudgeBesideNow[i++] = at[0];
            nudgeBesideNow[i++] = at[1];
            nudgeBesideNow[i++] = v == null || v.getVisibility() != View.VISIBLE ? 0 : Math.round(v.getWidth() * v.getScaleX());
            nudgeBesideNow[i++] = v == null ? 0 : Math.round(v.getHeight() * v.getScaleY());
        }
        nudgeBesideNow[i++] = nudge.getWidth();
        nudgeBesideNow[i] = nudge.getHeight();
        if (java.util.Arrays.equals(nudgeBeside, nudgeBesideNow)) return;
        System.arraycopy(nudgeBesideNow, 0, nudgeBeside, 0, nudgeBeside.length);
        keepNudgeClear();
    }

    private int nudgeFit = NudgeFit.WHOLE;   // R-978: how the strip fits on the row now, kept while the same words are up (nudgeFitOf)
    private String nudgeFitOf;

    private void keepNudgeClear() {
        if (nudge == null || couch != null) return;   // «كنبة»: a card of the row (CouchHome)
        if (nudge.getTranslationX() != 0f) nudge.setTranslationX(0f);
        if (nudge.getTranslationY() != 0f) nudge.setTranslationY(0f);
        if (nudge.getVisibility() != View.VISIBLE || nudge.getWidth() == 0) return;
        int screenW = getResources().getDisplayMetrics().widthPixels, gap = Math.round(NUDGE_CLEAR_PX * screenW / 1920f);
        float[] bar = pillBar == null || pillBar.getVisibility() != View.VISIBLE || pillBar.getWidth() == 0 ? null : across(pillBar);
        float[] words = null;   // the greeting and the weather line; «tvOS»: its own temperature stands there
        for (View v : sport != null ? new View[] {sport.line} : tv != null ? new View[] {tv.pill} : new View[] {weatherLine, (View) greeting.getParent()}) {
            if (v == null || v.getVisibility() != View.VISIBLE || v.getWidth() == 0) continue;
            float[] w = across(v);
            words = words == null ? w : new float[] {Math.min(words[0], w[0]), Math.max(words[1], w[1])};
        }
        boolean has = nudgeAsk.length() > 0;   // every notice has words; without them the strip is its buttons
        int buttons = nudge.getWidth() - (nudgeAsk.getVisibility() == View.VISIBLE ? nudgeAsk.getWidth() : 0), askMax = Math.max(dp(120), Math.round(screenW * NUDGE_MAX) - buttons);
        if (bar != null && has) {
            float widest = 0;   // a notice may be two sentences, each on its own line
            for (String part : nudgeAsk.getText().toString().split("\n")) widest = Math.max(widest, nudgeAsk.getPaint().measureText(part));
            float line = widest + nudgeAsk.getPaddingLeft() + nudgeAsk.getPaddingRight() + 1;
            String of = nudgeAsk.getText() + "|" + nudgeCard.getText() + (tv != null ? "|tv" : "");
            if (!of.equals(nudgeFitOf)) { nudgeFitOf = of; nudgeFit = NudgeFit.WHOLE; }
            nudgeFit = NudgeFit.pick(nudgeFit, NudgeFit.room(bar, words, screenW, bar(HomeGrid.EDGE), gap), buttons + Math.min(line, askMax), line, buttons, nudgeIsCity || nudgeIsUpdate || nudgeIsStock && !noticeFixed || nudgeIsResume);
            if (nudgeFit == NudgeFit.SHORT && nudgeAsk.getText().toString().indexOf('\n') >= 0) nudgeFit = NudgeFit.UNDER;   // its two lines are both needed: a line of its own under the row, never half as wide
            if (nudgeFit == NudgeFit.SHORT) askMax = Math.min(askMax, Math.round(line * NudgeFit.HALF));
            int seen = nudgeFit == NudgeFit.BUTTONS ? View.GONE : View.VISIBLE;
            if (nudgeAsk.getVisibility() != seen) { nudgeAsk.setVisibility(seen); return; }   // laid out again, then placed
        }
        if (nudgeAsk.getVisibility() == View.VISIBLE && nudgeAsk.getMaxWidth() != askMax) { nudgeAsk.setMaxWidth(askMax); nudge.requestLayout(); return; }   // laid out again, then placed
        int[] n = new int[2];
        nudge.getLocationInWindow(n);
        float dx = 0f, dy = 0f;
        if (bar != null) {
            int[] b = new int[2];
            pillBar.getLocationInWindow(b);
            float barH = pillBar.getHeight() * pillBar.getScaleY();   // «tvOS» draws it larger than it is laid out
            boolean barLeft = (bar[0] + bar[1]) / 2 < screenW / 2f, under = nudgeFit == NudgeFit.UNDER;
            dx = barLeft ? (under ? bar[0] : bar[1] + gap) - n[0] : (under ? bar[1] : bar[0] - gap) - (n[0] + nudge.getWidth());
            dy = under ? b[1] + barH + gap - n[1] : b[1] + barH / 2f - (n[1] + nudge.getHeight() / 2f);
        } else if (words != null) {   // no buttons (kids mode hid them): only never over the weather line
            float left = n[0], right = left + nudge.getWidth();
            if ((words[0] + words[1]) / 2 > (left + right) / 2) dx = Math.min(0f, words[0] - gap - right); else dx = Math.max(0f, words[1] + gap - left);
        }
        if (dx != 0f) nudge.setTranslationX(dx);
        if (dy != 0f) nudge.setTranslationY(dy);
    }

    /** a view's left and right on the screen, as it is drawn */
    private static float[] across(View v) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        return new float[] {at[0], at[0] + v.getWidth() * v.getScaleX()};
    }

    /** «لاحقاً» (or Back on the bar): hidden for 7 days, then 30 after a second press, then never; the number of presses is kept */
    private void snoozeNudge() {
        if (nudgeIsNotice) { if (!noticeFixed) dismissNotice(); return; }   // 4.3.3: Back on a notice is «تم»
        if (nudgeIsDoctor) { DoctorOfferStore.dismiss(this, BuildConfig.VERSION_CODE); doctorCodeShown = false; updateHomeNudge(false); return; }   // 4.3.7: «لاحقاً» = never again for this build
        if (nudgeIsLost) { if (!lostWorks) { lostSaid(true); updateHomeNudge(false); } return; }   // R-1440 «لاحقاً»: not for this loss again
        if (nudgeIsHome) { homeDue = homeOnScreen = false; homeOffered(true); updateHomeNudge(false); return; }   // R-1018 «لا» (or Back on it)
        if (nudgeIsLite) { liteAnswer(false); return; }   // «مو الحين»: never asked again (Back on it too)
        if (nudgeIsHeal) { healDue = healOnScreen = false; healSeen(Integer.MAX_VALUE); updateHomeNudge(false); return; }   // #85 «لاحقاً»: the person knows, and wants it so
        if (nudgeIsWhatsNew) { whatsNewAnswered(); return; }   // 4.4 «لاحقاً»: never again for this build; the settings' row stays the way in
        android.content.SharedPreferences sp = getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
        if (nudgeIsResume) { sa.urtv.home.tilawah.MusicService.forgetCutOff(this); updateHomeNudge(false); return; }   // «لاحقاً»: the offer is dropped
        if (nudgeIsOverlay) { overlayAfterOffer(); return; }   // 4.4: «لاحقاً» counts as shown: the offer is made once
        if (nudgeIsRemote) { sp.edit().putBoolean("remote_no", true).apply(); remoteAsk = false; updateHomeNudge(false); return; }
        if (nudgeIsStock) { sa.urtv.home.setup.SetupHook.clearStockBackOffer(this); updateHomeNudge(false); return; }   // 4.4: «لاحقاً»: not asked again until two more bad boots
        if (nudgeIsFinish) { UpdateFinish.quiet(this); updateCardOnScreen = -1; updateHomeNudge(false); return; }   // R-1552: tomorrow again
        if (nudgeIsUpdate) cardCount();   // R-1826: answered
        if (nudgeIsUpdate) { updateCardOnScreen = -1; updateHomeNudge(false); return; }   // 4.4: «لاحقاً» (and Back) hides it (it comes back for a newer build or after 3 days)
        String k = nudgeIsCity ? "city_" : nudgeIsExtras ? "extras_" : "";   // the city question and the add-on's fix wait on their own counts
        int presses = sp.getInt(k + "later_count", 0);
        sp.edit().putLong(k + "later_until", HomeNudgeRule.laterUntil(System.currentTimeMillis(), presses)).putInt(k + "later_count", presses + 1).apply();
        updateHomeNudge(false);
    }

    // R-1440: our home was the TV's home and is not now, or its step was cut half way (HomeLost): said once per loss, one button
    private boolean nudgeIsLost, lostLooks, lostLooked, lostWorks, lostChose;
    private int lost;
    private final HomeNudgeRule.Read lostRead = new HomeNudgeRule.Read();

    private void checkLost() {
        if (!resumed || lostLooks) return;
        lostLooks = true;
        final Context app = getApplicationContext();
        new Thread(() -> {
            final int found = sa.urtv.home.setup.SetupHook.lookLost(app);
            runOnUiThread(() -> {
                lostLooks = false;
                lostLooked = true;
                if (!resumed || isDestroyed() || isFinishing()) return;
                if (lost != found) { lost = found; updateHomeNudge(found != 0 && !keyedSinceHome); }
                if (RoleNotice.pending() != null) { if (nudgeIsLost) RoleNotice.shown(); else roleNotice(); }   // the bar says the same, with the button
            });
        }, "home-lost").start();
    }

    /** on its bar long enough to be read, and left without an answer: said */
    private void lostLeft() {
        boolean read = lostRead.end(SystemClock.elapsedRealtime()) >= 4000;
        if (read && lost != 0 && !lostChose && !lostWorks) lostSaid(false);
    }

    /** R-1591: only the time it is on the screen counts: not under a scroll, not while a page is over the home */
    private void lostSeen() { lostRead.look(nudgeIsLost && nudge.getVisibility() == View.VISIBLE, SystemClock.elapsedRealtime()); }

    /** the strip with the update's card or «كمّل» is really there: down in the rows it is not */
    private boolean updateStripOn() { return resumed && nudge != null && nudgeIsUpdate && nudge.getVisibility() == View.VISIBLE && (scroll == null || scroll.getScrollY() <= dp(60)); }

    /** R-1807: the card «فيه تحديث لـ …» and «كمّل» stand only from then on; whether the card was seen is another matter (R-1826, cardLook) */
    private void updateSeen() {
        boolean on = updateStripOn();
        if (on && !nudgeIsFinish && updateCardOnScreen != updateCardDue) {
            updateCardOnScreen = updateCardDue;
            cardRead.end(SystemClock.elapsedRealtime());
            cardCounted = false;
            UpdateNotice.stood(this, updateCardDue, System.currentTimeMillis());
        }
        cardLook();
    }

    private void lostSaid(boolean no) { lost = 0; sa.urtv.home.setup.SetupHook.lostTold(this, no); }

    // R-1826: the card «فيه تحديث لـ …» is used up (3 days) by an answer or by SEEN_MS in view, not by having appeared
    private final HomeNudgeRule.Read cardRead = new HomeNudgeRule.Read();
    private boolean cardCounted;
    private final Runnable cardLater = this::cardLook;

    private void cardLook() {
        final long now = SystemClock.elapsedRealtime();
        final boolean there = hasWindowFocus() && updateStripOn(), seen = there && !nudgeIsFinish;
        UpdateFinish.onScreen(this, there && nudgeIsFinish, now);   // R-1828: under a dialog «كمّل» is not seen either
        cardRead.look(seen, now);
        handler.removeCallbacks(cardLater);
        if (!seen) return;
        final long left = UpdateNoticeRule.SEEN_MS - cardRead.soFar(now);
        if (left > 0) { handler.postDelayed(cardLater, left); return; }
        cardCount();
        if (whatsNewPage == null) return;
        final long moving = 3000 - (SystemClock.uptimeMillis() - keyAt);   // «وش الجديد» waits behind it: read now, it makes room, but not under a walking hand
        if (moving > 0) { handler.postDelayed(cardLater, moving); return; }
        updateCardOnScreen = -1;
        updateHomeNudge(false);
    }

    private void cardCount() {
        if (nudgeIsFinish || cardCounted || updateCardOnScreen <= 0) return;   // «كمّل» has its own days (UpdateFinish)
        cardCounted = true;
        UpdateNotice.shown(this, updateCardOnScreen, System.currentTimeMillis());
    }

    /** «رجّع تلفزيونك» */
    private void homeBack() {
        if (lostWorks) return;
        final Runnable setup = () -> guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("إعداد تلفزيوني"), () -> { lostSaid(false); launch(new Intent(this, sa.urtv.home.setup.SetupActivity.class)); });
        if (lost == sa.urtv.home.setup.SetupHook.HALF_WAY || lostChose) { lostChose = false; setup.run(); return; }
        lostWorks = true;
        updateHomeNudge(false);
        final Context app = getApplicationContext();
        new Thread(() -> {
            final int way = sa.urtv.home.setup.SetupHook.homeBack(app);
            runOnUiThread(() -> {
                lostWorks = false;
                if (isDestroyed() || isFinishing()) return;
                Intent homes = new Intent(android.provider.Settings.ACTION_HOME_SETTINGS);
                if (way == sa.urtv.home.setup.SetupHook.HERE || way == sa.urtv.home.setup.SetupHook.AT_PRESS) {
                    lostSaid(false);
                    Say.make(this, way == sa.urtv.home.setup.SetupHook.HERE ? S.t("رجع تلفزيونك، وإعداداتك مثل ما هي") : S.t("اضغط زر الرئيسية، ويفتح لك تلفزيونك"), android.widget.Toast.LENGTH_LONG).show();
                } else if (way == sa.urtv.home.setup.SetupHook.WATCH && resumed) {   // R-1445: this TV takes Home back at every start: the add-on's page says why, and turns the watch on when they want it
                    lostSaid(false);
                    launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, Extras.intent(this, "home"), "إضافات تلفزيونك");
                } else if (!resumed) { }   // they went on: it is asked at the next return
                else if (way == sa.urtv.home.setup.SetupHook.CHOOSE && getPackageManager().resolveActivity(homes, 0) != null) {
                    lostChose = true;   // still another home when they are back: the button opens the setup
                    Say.make(this, S.t("اختر تلفزيونك من القائمة"), android.widget.Toast.LENGTH_LONG).show();
                    launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, homes, "إعدادات التلفزيون");   // the TV's settings, behind their own lock
                } else setup.run();
                if (resumed) updateHomeNudge(false);
            });
        }, "home-back").start();
    }

    private boolean nudgeIsDoctor;    // 4.3.7: the bar offers «فحص تلفزيونك» after an update (DoctorOfferRule); OK says Downloader's code
    private boolean nudgeIsWhatsNew;  // 4.4: the bar offers «الجديد في التحديث» once after an update (WhatsNewRule)
    private static volatile boolean whatsNewDue;   // decided on a thread (checkWhatsNew), per process
    private static volatile boolean whatsNewChecked;
    private static final java.util.concurrent.atomic.AtomicBoolean whatsNewChecking = new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * 4.4 «الجديد في التحديث»: once per process, on a thread: this build against the one last decided for (WhatsNewRule.decide). An update with a page
     * offers it; a fresh install, or a version with no page, is only remembered. The build is written as decided when the offer is first SHOWN, so it
     * is offered on one visit only, whatever the answer.
     */
    private void checkWhatsNew() {
        if (whatsNewChecked || !whatsNewChecking.compareAndSet(false, true)) return;
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                android.content.SharedPreferences np = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
                int d = WhatsNewRule.decide(np.getInt(WhatsNewRule.KEY, 0), BuildConfig.VERSION_CODE, DoctorOfferStore.updated(app), WhatsNewActivity.page(app, false) != null);
                if (WhatsNewTiles.justNow(np.getLong(WhatsNewTiles.OPENED_AT, 0), System.currentTimeMillis())) whatsNewVisit = Math.max(visits, 1) - 1;   // the TV ended the home behind the page: this is the way back from it, also when this answer is there before the visit is counted (R-1490)
                whatsNewPage = d == WhatsNewRule.SHOW && WhatsNewTiles.opens(np.getString(WhatsNewTiles.OPENED, ""), WhatsNewActivity.page(app, false).version) ? WhatsNewTiles.VERSION : null;
                whatsNewChecked = true;
                if (d != WhatsNewRule.SHOW) runOnUiThread(() -> { if (resumed && !isDestroyed() && lastCfg != null && !whatsNewFirst()) askStart(lastCfg); });   // it waited for this answer
                if (d == WhatsNewRule.RECORD) np.edit().putInt(WhatsNewRule.KEY, BuildConfig.VERSION_CODE).apply();
                if (d != WhatsNewRule.SHOW) return;
                whatsNewDue = true;
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing() && resumed) updateHomeNudge(false); });
            } catch (RuntimeException ignored) {
            } finally { whatsNewChecking.set(false); }
        }, "whatsnew-check").start();
    }

    /**
     * The bar's question about «الجديد في التحديث»: once after an update, only when the bar has nothing else to ask (it waits, unseen: it is marked
     * seen when it first shows), never in kids mode, over the adhan or the recitation, or during a setup. Starts the decision too (once per process).
     */
    private boolean whatsNewAsk(boolean barBusy, boolean kids, boolean quiet) {
        checkWhatsNew();
        if (whatsNewPage != null) { whatsNewSoon(); return false; }   // the page itself comes first; the question is for a page that did not open
        boolean ask = whatsNewDue && !barBusy && !kids && !quiet && !sa.urtv.home.setup.SetupHold.on();
        if (ask && !whatsNewOnScreen) { whatsNewOnScreen = true; whatsNewShown(); }
        return ask;
    }

    private static volatile String whatsNewPage;   // the version whose page with pictures this home opens by itself, once; null: none (any more)
    private static int visits;                      // how often the home came to the front in this process
    private static volatile int whatsNewVisit = -9;          // the visit that opened the page

    /** «ابدأ بـ» waits: the page of what is new is still to come, or this visit is the one that opened it or the way back from it */
    private boolean whatsNewFirst() {
        checkWhatsNew();
        if (whatsNewPage != null) whatsNewSoon();
        return !whatsNewChecked || whatsNewPage != null || visits <= whatsNewVisit + 1;
    }

    private void whatsNewSoon() { whatsNewIn(1500); }

    private void whatsNewIn(long ms) {
        handler.removeCallbacks(whatsNewOpen);
        handler.postDelayed(whatsNewOpen, ms);
    }

    /** nothing is in front of the home and nothing asks, speaks or runs: no adhan, no recitation, no setup, no dialog or number pad (they take the window's focus), no question, no arranging */
    private boolean whatsNewCalm() {
        return resumed && hasWindowFocus() && !LightStart.on() && !StartRule.waits(StartApp.wake()) && !isDestroyed() && !isFinishing() && appsShown && snapOverlay == null && !cleanShown && edit == null && appsEdit == null
            && !Parental.state(this).kids && !sa.urtv.home.tilawah.MusicService.carryOurPlaying() && !sa.urtv.home.tilawah.NowPlaying.adhanLive()
            && !sa.urtv.home.setup.SetupHold.on() && !KickoffOverlay.showing() && !(control != null && control.showing()) && noticeOnScreen == null
            && RoleNotice.pending() == null && sa.urtv.home.setup.SaverKeep.pending() == null && (nudge == null || nudge.getVisibility() != View.VISIBLE);
    }

    /**
     * After an update to 4.4 the page of what is new opens by itself, once: at the first moment the home is in front and calm and nobody is pressing. That it was opened is on disk before
     * it is there (as R-1142), so no press, no power cut and no home ended behind it brings it again; what did not open leaves the bar's question. Not calm: looked at again every ten seconds while the home is in front (onPause ends that).
     */
    private final Runnable whatsNewOpen = () -> {
        final String version = whatsNewPage;
        if (version == null || !this.resumed) return;
        if (!whatsNewCalm()) { whatsNewIn(10_000); return; }
        if (SystemClock.uptimeMillis() - keyAt < 3000) { whatsNewSoon(); return; }
        whatsNewPage = null;
        final android.content.SharedPreferences np = getApplicationContext().getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
        new Thread(() -> {
            final boolean kept = np.edit().putString(WhatsNewTiles.OPENED, version).putLong(WhatsNewTiles.OPENED_AT, System.currentTimeMillis()).commit();
            runOnUiThread(() -> {
                if (kept && whatsNewCalm()) {
                    whatsNewVisit = visits;
                    final boolean[] up = {false};
                    guarded(ParentalPolicy.GRID, null, S.t("الجديد في التحديث"), () -> up[0] = launch(new Intent(this, WhatsNewActivity.class)));   // as from the bar's question: no lock stands before it
                    if (up[0]) return;
                    whatsNewVisit = -9;
                } else if (kept) {   // something came first: nobody saw it, so it is not counted
                    np.edit().remove(WhatsNewTiles.OPENED).remove(WhatsNewTiles.OPENED_AT).apply();
                    whatsNewPage = version;
                    if (this.resumed) whatsNewIn(10_000);
                    return;
                }
                updateHomeNudge(false);   // it did not open: the bar asks
            });
        }, "whatsnew-open").start();
    };

    /** the page is on the screen, by itself or from the settings: nothing is left to offer */
    static void whatsNewSeen() { whatsNewPage = null; whatsNewDue = false; }

    /** the offer is on the screen for the first time: this build is decided (never offered again, whatever the answer) */
    private void whatsNewShown() {
        final Context app = getApplicationContext();
        clockReads.execute(() -> app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).edit().putInt(WhatsNewRule.KEY, BuildConfig.VERSION_CODE).apply());
    }

    /** «شوف» or «لاحقاً»: the bar lets it go */
    private void whatsNewAnswered() {
        whatsNewDue = false;
        whatsNewOnScreen = false;
        updateHomeNudge(false);
    }

    private boolean whatsNewOnScreen;

    // ---- #85: an app this TV needs was turned off by an older setup: said once after an update, on the bar, and «إعداد تلفزيوني» turns it on again. Nothing is turned on by itself:
    // the person may have turned it off
    private static final String HEAL_KEY = "heal_seen";   // NUDGE_PREFS: the build it was last looked at for; «لاحقاً»: Integer.MAX_VALUE, never again
    private static volatile boolean healDue, healChecked;
    private static final java.util.concurrent.atomic.AtomicBoolean healChecking = new java.util.concurrent.atomic.AtomicBoolean();
    private boolean nudgeIsHeal, healOnScreen;

    /** once per process, on a thread; nothing to say is remembered for this build */
    private void checkHeal() {
        if (healChecked || !healChecking.compareAndSet(false, true)) return;
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                android.content.SharedPreferences np = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
                boolean due = np.getInt(HEAL_KEY, 0) < BuildConfig.VERSION_CODE && sa.urtv.home.setup.SetupHook.neededOff(app);
                healChecked = true;
                if (!due) { if (np.getInt(HEAL_KEY, 0) < BuildConfig.VERSION_CODE) np.edit().putInt(HEAL_KEY, BuildConfig.VERSION_CODE).apply(); return; }
                healDue = true;
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing() && resumed) updateHomeNudge(false); });
            } catch (RuntimeException ignored) {
            } finally { healChecking.set(false); }
        }, "heal-check").start();
    }

    /** R-1748: «تنظيف التلفزيون» turned some on again: what was found before is of before */
    static void healAgain() { healDue = healChecked = false; }

    /** the bar's line, when it has nothing else to say; its first showing decides this build */
    private boolean healAsk(boolean barBusy, boolean kids, boolean quiet) {
        checkHeal();
        boolean ask = healDue && !barBusy && !kids && !quiet && !sa.urtv.home.setup.SetupHold.on();
        if (ask && !healOnScreen) { healOnScreen = true; healSeen(BuildConfig.VERSION_CODE); }
        return ask;
    }

    private void healSeen(int build) {
        final Context app = getApplicationContext();
        clockReads.execute(() -> app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).edit().putInt(HEAL_KEY, build).apply());
    }

    private boolean nudgeIsHome, homeDue, homeOnScreen;   // R-1018: the bar asks whether the TV should open on UrTV (HomeNudgeRule.offer)

    /** R-1018: decided on a thread at each return */
    private void checkHomeOffer() {
        if (!resumed || homeDue) return;
        final Context app = getApplicationContext();
        clockReads.execute(() -> {
            android.content.SharedPreferences np = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
            if (HomeNudgeRule.offer(isDefaultHome(), sa.urtv.home.setup.HomeState.untried(app), np.getInt("home_offer", 0), np.getLong("later_until", 0)))
                runOnUiThread(() -> { if (resumed && !isDestroyed() && !isFinishing()) { homeDue = true; updateHomeNudge(!keyedSinceHome); } });   // it comes late on a slow TV: it takes no focus from someone who is moving already
        });
    }

    /** one visit that shows it is counted as it comes on the screen */
    private boolean homeAsk(boolean barBusy, boolean kids, boolean quiet) {
        boolean ask = homeDue && !barBusy && !kids && !quiet && !whatsNewOnScreen && noticeOnScreen == null && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHold.on();
        if (ask && !homeOnScreen) { homeOnScreen = true; homeOffered(false); }
        return ask;
    }

    /** «لا»: never again; the settings' row «خلّ UrTV هي الشاشة الرئيسية» stays the way in */
    private void homeOffered(final boolean refused) {
        final Context app = getApplicationContext();
        clockReads.execute(() -> {
            android.content.SharedPreferences np = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
            np.edit().putInt("home_offer", refused ? HomeNudgeRule.REFUSED : np.getInt("home_offer", 0) + 1).apply();
        });
    }

    // 4.4 «الوضع الخفيف» offered to a TV that looks weak (LiteOffer): decided on a thread at each return, at most twice ever
    private boolean nudgeIsLite, liteDue, liteOnScreen, liteFocused;
    /** R-1246: the focus once, on «مو الحين», when no key came for LiteOffer.STILL: an OK that was on its way changes nothing, and every home look has a way to it */
    private final Runnable liteFocus = () -> {
        if (!this.nudgeIsLite || this.liteFocused || !this.resumed || !hasWindowFocus() || this.nudge.getVisibility() != View.VISIBLE) return;
        long wait = LiteOffer.STILL - (SystemClock.uptimeMillis() - CouchStage.keyAt);
        if (wait > 0) { this.handler.postDelayed(this.liteFocus, wait); return; }
        this.liteFocused = this.nudgeLater.requestFocus();
    };

    private void checkLiteOffer() {
        if (!resumed || liteDue || guests != null || !isInstalled(SAVER_PKG)) return;   // the row that turns it off again is the screensaver's
        final Context app = getApplicationContext();
        clockReads.execute(() -> {
            if (LiteOfferStore.due(app)) runOnUiThread(() -> { if (resumed && !isDestroyed() && !isFinishing()) { liteDue = true; updateHomeNudge(false); } });
        });
    }

    /** one appearance of the offer is counted as it comes on the screen */
    private boolean liteAsk(boolean barBusy, boolean kids, boolean quiet) {
        boolean ask = liteDue && !barBusy && !kids && !quiet && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHold.on();
        if (ask && !liteOnScreen) {
            liteOnScreen = true;
            final Context app = getApplicationContext();
            clockReads.execute(() -> LiteOfferStore.shown(app));
        } else if (!ask && liteOnScreen) liteDue = liteOnScreen = false;   // something more important came: this visit's offer is over
        return ask;
    }

    private void liteAnswer(final boolean yes) {
        liteDue = liteOnScreen = false;
        updateHomeNudge(false);
        final Context app = getApplicationContext();
        clockReads.execute(() -> {
            final boolean ok = LiteOfferStore.answer(app, yes);
            if (yes) runOnUiThread(() -> {
                android.widget.Toast.makeText(app, S.tv(ok ? LiteOfferStore.DONE : LiteOfferStore.FAILED), android.widget.Toast.LENGTH_LONG).show();
                if (ok && resumed && !isDestroyed() && !isFinishing()) recreate();   // the home built again in the light way, now
            });
        });
    }
    private boolean doctorCodeShown;  // «ثبّته» was pressed: the bar says the code
    private final ContentFile.Kept doctorFlag = new ContentFile.Kept(DoctorOfferStore.NAME);   // 4.4 (QA-10): the flag's file, loaded off the UI thread
    private boolean nudgeIsResume;    // the bar offers «كمّل الإذاعة» / «كمّل التلاوة»: the sound was cut off with the home's process (ResumeOffer)
    private boolean nudgeIsCity;      // the bar is asking for the city (CityAskRule), not for «إعداد تلفزيوني»
    private boolean nudgeIsUpdate;    // 4.4: the bar is the card «فيه تحديث لـ …» (UpdateNotice.card); OK opens «تحديث تلفزيوني»
    private boolean nudgeIsFinish;    // R-1552: … and it finishes half an update (UpdateFinish)
    private boolean nudgeIsRemote;    // 4.4 (R-594): the bar offers the TV's own home to a person who has only a mouse
    private static boolean remoteKeyed;    // a key came to our home in this process
    private static long mouseAt;           // the first mouse move on it (elapsedRealtime)
    private static boolean remoteAsk;
    private static int remoteCuts;         // R-1022: how often more the power has to go before the TV's own home comes by itself; 0: the mouse asks, or nobody
    private static boolean cutsSeen;       // looked at in this process
    private boolean cutsAsked;             // this page's look is on its way
    private final Runnable cutsOver = () -> { if (this.nudgeIsRemote && this.resumed && !isDestroyed()) updateHomeNudge(false); };   // R-1028: the count began again (ten minutes on): the line goes

    /** R-1022 (the owner: a dead remote presses no button): the power was just cut and still no key comes: the bar says how the TV's own home comes without one. Words only, gone at the first key */
    private void checkCuts() {
        if (nudgeIsRemote) updateHomeNudge(false);   // R-1028: back on the home: its ten minutes may be over by now
        if (remoteKeyed || cutsSeen || cutsAsked) return;
        cutsAsked = true;
        handler.postDelayed(() -> {
            cutsAsked = false;
            if (remoteKeyed || !resumed) return;   // they left: the next visit looks again
            cutsSeen = true;
            final Context app = getApplicationContext();
            new Thread(() -> {
                int left = sa.urtv.home.setup.HomeState.cutsLeft(app);
                if (left > 0) runOnUiThread(() -> { remoteCuts = left; if (!remoteKeyed && resumed && !isDestroyed()) updateHomeNudge(false); });
            }, "remote-cuts").start();
        }, HomeNudgeRule.MOUSE_ONLY_MS);
    }

    /** 4.4 (R-594): a mouse is used on our home. Looked at once more later: still no key, and ours is the TV's home = the bar asks */
    private void mouseUsed(MotionEvent e) {
        if (remoteKeyed || mouseAt != 0 || !e.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) return;
        mouseAt = Math.max(1, SystemClock.elapsedRealtime());
        handler.postDelayed(() -> {
            if (remoteKeyed) return;
            if (!resumed) { mouseAt = 0; return; }   // they left: the next move starts again
            final Context app = getApplicationContext();
            new Thread(() -> {
                boolean ask = HomeNudgeRule.remoteDead(mouseAt, remoteKeyed, app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).getBoolean("remote_no", false), SystemClock.elapsedRealtime()) && sa.urtv.home.setup.HomeState.mayTake(app);
                if (ask) runOnUiThread(() -> { remoteAsk = true; if (resumed && !isDestroyed()) updateHomeNudge(false); });
            }, "remote-ask").start();
        }, HomeNudgeRule.MOUSE_ONLY_MS + 500);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { mouseUsed(e); return start != null && start.touch(e) || super.dispatchGenericMotionEvent(e); }

    @Override public boolean dispatchTouchEvent(MotionEvent e) { mouseUsed(e); return start != null && start.touch(e) || super.dispatchTouchEvent(e); }

    private boolean nudgeIsStock;     // 4.4: the bar offers «رجّع الواجهة الأصلية» after two bad boots of ours (SetupHook.stockBackOffered)
    private boolean nudgeIsOverlay;   // 4.4: the bar offers the add-on for «فوق تطبيق آخر» once (OverlayOfferRule)
    private static volatile boolean overlayDue;   // set on a thread (checkOverlayOffer); read on the UI thread by the bar; per process, so a recreated home still shows it
    private static volatile boolean overlayChecked;   // a real answer was got in this process: not asked again
    private static volatile boolean overlayForKey;   // R-564 (report 843): the bar's offer is for the remote's Settings key inside other apps, not «فوق تطبيق آخر»
    private static final java.util.concurrent.atomic.AtomicBoolean overlayChecking = new java.util.concurrent.atomic.AtomicBoolean();
    private long overlayShownAt;   // when this visit first showed the bar (elapsedRealtime)
    private boolean overlayOnScreen;   // this visit shows the offer (it was marked seen as it first appeared)
    private static long stuckSince;   // the first look that found the add-on's service stopped (elapsedRealtime), 0: it runs
    private final Runnable stuckLook = () -> { if (this.resumed && !isDestroyed()) Extras.ask(() -> { if (this.resumed && !isDestroyed()) updateHomeNudge(false); }); };
    /** R-1366: only when a second look two minutes later finds it so too (after an update the TV starts it by itself, a little late); the line goes as soon as it runs */
    private boolean stuckStill(boolean kids, boolean wanted, long upMs) {
        boolean fresh = Extras.fresh();
        stuckSince = HomeNudgeRule.stuckSince(stuckSince, !kids && android.os.SystemClock.elapsedRealtime() > 90_000 && A11yHeal.stuck(this), upMs);
        boolean says = HomeNudgeRule.stuckSays(stuckSince, fresh || nudgeIsExtras, upMs);
        handler.removeCallbacks(stuckLook);
        if (stuckSince > 0) handler.postDelayed(stuckLook, HomeNudgeRule.stuckLookIn(stuckSince, fresh, says, wanted, upMs));
        return says;
    }
    private boolean nudgeIsExtras;    // 4.4: the bar says «إضافات تلفزيونك» is on but not running (A11yHeal.stuck), OK fixes it
    private long updateCardDue = -1;        // R-1807: the build of the card the strip holds now, on the screen or not
    private static long updateCardOnScreen = -1;   // 4.4: the build the card asks for while this visit shows it (-1: none); it stays up for the visit, and over a home built anew in it (static, R-1826)
    private boolean nudgeIsNotice, noticeFixed;   // 4.3.3: the bar shows a published notice (NoticeRule); fixed: one that is not dismissible (no button)
    private String noticeOnScreen;   // the notice's id while this visit shows it; null once the home goes behind (it was seen) or «تم»

    /** 4.3.3 the notice due now (NoticeRule), never while our tilawah or adhan plays; its id is marked seen as it first appears */
    /** 4.4 (QA-10, R1): the notices file, loaded off the UI thread (the minute tick's reads, and each return) */
    private final ContentFile.Kept notices = new ContentFile.Kept(NoticeRule.NAME);

    private NoticeRule.Notice dueNotice() {
        if (sa.urtv.home.tilawah.MusicService.carryOurPlaying()) return null;   // never over playback
        ContentFile.refresh(getApplicationContext(), NoticeRule.PATH, NoticeRule.NAME, 3 * 3600_000L);
        android.content.SharedPreferences np = getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
        java.util.Set<String> seen = np.getStringSet("notice_seen", java.util.Collections.<String>emptySet());
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        NoticeRule.Notice n = NoticeRule.pick(notices.value(), day, BuildConfig.MARKETING, seen, noticeOnScreen);   // 4.4 (QA-10): the kept copy (loaded on the tick's thread)
        if (n != null && !n.id.equals(noticeOnScreen)) {
            noticeOnScreen = n.id;
            java.util.Set<String> s = new java.util.HashSet<>(seen);
            s.add(n.id);
            np.edit().putStringSet("notice_seen", s).apply();   // once per id: this visit only
        }
        return n;
    }

    private void dismissNotice() {
        noticeOnScreen = null;
        updateHomeNudge(false);
    }

    /** the build (versionCode) of the screensaver app, 0 when it is not installed */
    private long saverBuild() {
        try {
            android.content.pm.PackageInfo p = getPackageManager().getPackageInfo(SAVER_PKG, 0);
            return android.os.Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : (long) p.versionCode;
        } catch (Exception e) { return 0; }
    }

    /** 4.3.1: the one line when the home and the screensaver are not the same build (a Downloader update brings the home alone); null when they are, or no screensaver */
    private String buildMismatchLine() {
        int m = VersionMismatchRule.which(BuildConfig.VERSION_CODE, saverBuild());
        return m == VersionMismatchRule.SAVER_OLDER ? S.t("حدّث شاشة التوقف عشان تطلع الألعاب والمزايا الجديدة")
            : m == VersionMismatchRule.HOME_OLDER ? S.t("حدّث الشاشة الرئيسية عشان تعمل مزايا شاشة التوقف الجديدة") : null;
    }
    private boolean cityChosenNow = true;   // from the screensaver's last answer: true when it said nothing, so nobody is asked
    private boolean nudgeFocused;   // the bar took the focus once in this run of the home
    private long nudgeFreshAt;   // R-1827: when the focus came to it by itself (uptimeMillis; 0: a key brought it, the person is there)

    /** R-1827: OK pressed before the bar had the focus for half a second was for the app under the hand: not an answer */
    private boolean nudgeTooFresh(KeyEvent e) {
        return nudgeFreshAt > 0 && FreshAsk.ok(e.getKeyCode()) && (nudgeCard.hasFocus() || nudgeLater.hasFocus()) && FreshAsk.early(e.getDownTime(), SystemClock.uptimeMillis(), nudgeFreshAt);
    }

    /**
     * the remote's way to the bar: UP from every top-row button reaches «خلّ تلفزيونك…», DOWN from the bar goes back to the first button, and the bar's own two buttons are side by side (the order
     * follows the screen's direction). Called whenever the bar shows or hides and after wireFocus sets the buttons' own ids.
     */
    private void wireNudge() {
        if (nudge != null && couch != null) { couch.row(); return; }   // a card of the row: its glass and place here (with no button on the top row too), its arrows in wireFocus
        if (nudge == null || pills == null) return;
        boolean on = nudge.getVisibility() == View.VISIBLE && !noticeFixed;   // a notice without a button: nothing up there to reach
        for (View p : pills) p.setNextFocusUpId(on ? nudgeCard.getId() : p.getId());
        if (!on) { HomeCard.pointNowhere(nudgeCard); HomeCard.pointNowhere(nudgeLater); return; }   // hidden: it leads nowhere (Android 8.0 follows a hidden view's own arrows for ever)
        View first = upPill();   // the first one may be closed: DOWN then fell through the row to the card
        int pill0 = first != nudgeCard ? first.getId() : dockCards.isEmpty() ? View.NO_ID : dockCards.get(0).getId();   // R-1246: no button on the top row: the apps
        nudgeCard.setOnKeyListener(null);
        nudgeLater.setOnKeyListener(null);
        nudgeCard.setNextFocusUpId(first == nudgeCard ? nudgeCard.getId() : pill0);   // R-1364: ▲ too, whether the strip stands beside the buttons or under them
        nudgeLater.setNextFocusUpId(first == nudgeCard ? nudgeLater.getId() : pill0);
        nudgeCard.setNextFocusDownId(pill0);
        nudgeLater.setNextFocusDownId(pill0);
        boolean rtl = Dir.rtl();   // the card is first in the row: at the start side (the right in Arabic)
        nudgeCard.setNextFocusRightId(rtl ? nudgeCard.getId() : nudgeLater.getId());
        nudgeCard.setNextFocusLeftId(rtl ? nudgeLater.getId() : nudgeCard.getId());
        nudgeLater.setNextFocusRightId(rtl ? nudgeCard.getId() : nudgeLater.getId());
        nudgeLater.setNextFocusLeftId(rtl ? nudgeLater.getId() : nudgeCard.getId());
    }

    /**
     * 4.4: the overlay offer, decided OFF the UI thread (the screensaver's settings and the add-on are IPC, the prefs are disk): the kick-off alert is on and set to
     * «فوق تطبيق آخر», and the add-on cannot draw. The result is applied on the UI thread; the bar then shows it (once, not in kids mode, not during a setup).
     */
    private void checkOverlayOffer() {
        final Context app = getApplicationContext();
        if (overlayDue || overlayOnScreen || overlayChecked) return;   // once per process: a real answer is kept, so a TV that never gets the offer does not wake the saver and the add-on at every return
        if (!overlayChecking.compareAndSet(false, true)) return;
        new Thread(() -> {   // its own thread: a cold start of the saver's or the add-on's process must not hold up the clock and the photo queued on the home's reads thread
            try {
                int shown = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).getInt(OverlayOfferRule.KEY, 0);
                int keyShown = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).getInt(OverlayOfferRule.KEY_KEY, 0);
                if (shown >= OverlayOfferRule.VERSION && keyShown >= OverlayOfferRule.KEY_VERSION) { overlayChecked = true; return; }   // the cheap check first: no IPC for a TV that was offered
                boolean kids = Parental.state(app).kids, setup = sa.urtv.home.setup.SetupHold.on();
                boolean overlay = false;
                if (shown < OverlayOfferRule.VERSION) {
                    boolean[] set = KickoffReceiver.settings(app);
                    Boolean known = set[0] && set[2] && !kids && !setup ? Extras.canDrawKnown() : Boolean.FALSE;
                    if (known == null) return;   // the add-on gave no answer: not «cannot draw»; asked again at the next return
                    overlay = OverlayOfferRule.due(set[0], set[2], known, kids, setup, shown);
                }
                if (!overlay) {   // R-564 (report 843): else, once, the remote's Settings key inside other apps needs the add-on
                    Boolean on = keyShown < OverlayOfferRule.KEY_VERSION && !kids && !setup && android.os.Build.VERSION.SDK_INT >= OverlayOfferRule.KEY_MIN_SDK && KeyButton.mayFilter() ? Extras.askNow() : Boolean.TRUE;
                    if (on == null) return;   // no real answer from the add-on yet: asked again at the next return
                    overlayChecked = true;
                    if (!OverlayOfferRule.keyDue(android.os.Build.VERSION.SDK_INT, on, stockHomeOn(app), kids, setup, keyShown)) return;
                    overlayForKey = true;
                }
                overlayChecked = true;
                overlayDue = true;
                runOnUiThread(() -> { if (!isDestroyed() && !isFinishing() && resumed) updateHomeNudge(false); });
            } catch (RuntimeException ignored) {
            } finally { overlayChecking.set(false); }
        }, "overlay-offer").start();
    }

    /** our home became the person's while this process ran (the setup turned the stock home off): the offer's conditions are looked at again, once */
    static void offerAgain() { overlayChecked = false; }

    /** R-564: a stock home of the TV is on: it answers the Settings key itself (SettingsKey passes it), so the add-on is not needed for it; unsure reads as «on» */
    private static boolean stockHomeOn(Context c) {
        try {
            List<String> pkgs = new ArrayList<>();
            for (ResolveInfo ri : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
                if (ri.activityInfo != null) pkgs.add(ri.activityInfo.packageName);
            return SettingsKey.stockHomeOn(pkgs, c.getPackageName());
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** the offer was answered («شغّلها» or «لاحقاً»): never again for this version */
    private void overlayAfterOffer() {
        overlayDue = false;
        overlayOnScreen = false;
        markOverlayOffered();
        updateHomeNudge(false);
    }

    private void markOverlayOffered() {
        final Context app = getApplicationContext();
        final boolean forKey = overlayForKey;   // R-564: the Settings-key offer keeps its own flag
        clockReads.execute(() -> {
            android.content.SharedPreferences.Editor e = app.getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE).edit();
            if (forKey) e.putInt(OverlayOfferRule.KEY_KEY, OverlayOfferRule.KEY_VERSION).apply();
            else e.putInt(OverlayOfferRule.KEY, OverlayOfferRule.VERSION).apply();
        });
    }

    /** R-969: the strip stands over the first screen only ({@code y}: how far the page is scrolled). Down in the rows it lay over the apps' cards */
    private boolean nudgeBelow(int y) { return couch == null && y > dp(60); }   // until then it goes up with the top row (nudgeFollows)

    private void nudgeAway(int y) {
        lineAway(y);
        if (couch != null && nudge != null) updateSeen();   // its card
        if (nudge == null || couch != null || nudge.getVisibility() == View.GONE) return;
        int want = nudgeBelow(y) ? View.INVISIBLE : View.VISIBLE;
        if (nudge.getVisibility() == want) return;
        nudge.setVisibility(want);
        lostSeen();
        java.util.Arrays.fill(nudgeBeside, -1);   // R-971 back on the screen it is placed anew, whatever has moved
        wireNudge();   // hidden: the top row's UP leads nowhere; back: to the strip
        updateSeen();
    }

    /** R-1755: down at the apps the line of the cleaning goes */
    private void lineAway(int y) { if (cleaner != null && y > dp(60)) cleaner.hide(); }

    /** R-1552: half an update, not a new release: the bar offers to finish it («كمّل», UpdateFinish) in the card's place; {@code no}: kids mode, our recitation, the adhan, or something is wrong with the home */
    private UpdateNotice.Card finishCard(UpdateNotice.Card card, boolean no, long nowMs) {
        String left = no || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null : UpdateFinish.line(this, nowMs);
        nudgeIsFinish = left != null;
        if (nudgeIsFinish) return new UpdateNotice.Card(left, updateCardOnScreen);
        return card != null && UpdateFinish.hushed(this) ? null : card;
    }

    /** as the home comes to the front: show or hide the bar; {@code takeFocus} puts the focus on it the first time it appears (after the home has laid out and put its own focus), so OK is all it takes */
    private void updateHomeNudge(boolean takeFocus) {
        if (nudge == null) return;
        lostRead.look(false, SystemClock.elapsedRealtime());
        UpdateFinish.onScreen(this, false, SystemClock.elapsedRealtime());
        cardRead.look(false, SystemClock.elapsedRealtime());
        if (overHome() != OverHome.HOME) { nudge.setVisibility(View.GONE); wireNudge(); return; }   // 4.5: a full page is over the home: said when it has gone
        if (cleanShown || guests != null) { nudge.setVisibility(View.GONE); wireNudge(); return; }   // «الوضع البسيط»: no notices; «وضع الضيوف»: they are for the owner, and are said when the guests have left
        if (edit != null) { nudge.setVisibility(View.GONE); return; }   // the favourites are being arranged
        android.content.SharedPreferences np = getSharedPreferences(NUDGE_PREFS, MODE_PRIVATE);
        long nowMs = System.currentTimeMillis();
        boolean kids = Parental.state(this).kids;
        String mismatch = kids ? null : buildMismatchLine();
        // 4.4: «فيه تحديث لـ …», always on: any of our apps behind another or the person's channel (UpdateNotice), once (again for a newer build or after 3 days), never
        // in kids mode, never over our recitation or the adhan
        boolean quiet = sa.urtv.home.tilawah.MusicService.carryOurPlaying() || sa.urtv.home.tilawah.NowPlaying.adhanLive();
        // 4.4: after two bad boots of ours in a row (SetupBootReceiver.homeGuard) «رجّع الواجهة الأصلية» comes first, before anything else the bar has to say
        boolean askStock = sa.urtv.home.setup.SetupHook.stockBackOffered(this);
        long upMs = SystemClock.elapsedRealtime();
        boolean cutWords = remoteCuts > 0 && !remoteAsk && !remoteKeyed && !kids && upMs < sa.urtv.home.setup.HomeState.CUTS_MS;   // R-1022: with a mouse its buttons are the better way
        handler.removeCallbacks(cutsOver);
        if (cutWords) handler.postDelayed(cutsOver, sa.urtv.home.setup.HomeState.CUTS_MS - upMs + 500);
        nudgeIsRemote = (remoteAsk || cutWords) && !remoteKeyed;   // 4.4 (R-594): a mouse, and no key ever: the same bar and place, its own words and page
        askStock |= nudgeIsRemote;
        final boolean lostWas = nudgeIsLost;
        nudgeIsLost = lost != 0 && !askStock && !kids && !quiet && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHold.on();   // R-1440: before everything but a home that does not open
        askStock |= nudgeIsLost;   // the same place in the order
        UpdateNotice.Card card = kids || quiet || askStock || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null : UpdateNotice.card(this, updateCardOnScreen, nowMs);
        card = finishCard(card, kids || quiet || askStock, nowMs);
        boolean askUpdate = card != null;
        updateCardDue = card == null ? -1 : card.target;   // R-1807: it counts as shown when the strip is on the screen (updateSeen)
        // 4.4: «إضافات تلفزيونك» turned on but Android does not run it (a TCL refused the bind; a force-stop): the one-line fix, once the TV has been up a while
        boolean extrasWanted = !askStock && !askUpdate && HomeNudgeRule.show(false, false, np.getLong("extras_later_until", 0), nowMs);
        boolean askExtras = stuckStill(kids, extrasWanted, upMs) && extrasWanted;
        // 4.4: «فوق تطبيق آخر» moved to the add-on: offered once to whoever used it (checkOverlayOffer), after the problems above, before the city
        boolean askOverlay = (overlayDue || overlayOnScreen) && !askStock && !askUpdate && !askExtras && !kids && !quiet && !sa.urtv.home.setup.SetupHold.on();
        if (askOverlay && !overlayOnScreen) { overlayOnScreen = true; overlayShownAt = android.os.SystemClock.elapsedRealtime(); }   // marked seen when the person answers it or leaves after a few seconds of seeing it (onPause), not on first appearance
        boolean askResume = !askStock && !askUpdate && !askExtras && !askOverlay && !kids && !cleanShown && sa.urtv.home.tilawah.MusicService.cutOff(this);   // the sound was cut off (the process ended): offered, never started by itself
        boolean askCity = !askStock && !askUpdate && !askExtras && !askOverlay && !askResume && mismatch == null && CityAskRule.show(isInstalled(SAVER_PKG), cityChosenNow, java.util.TimeZone.getDefault().getID(), kids, np.getLong("city_later_until", 0), nowMs);
        // 4.3.7 «فحص تلفزيونك»: after an update, once, only while urtv-data's flag is on (DoctorOfferRule); after the problems and the city, before the notices
        DoctorOfferStore.refresh(this);
        DoctorOfferRule.Flag doctorOn = DoctorOfferRule.fromDoc(doctorFlag.value());
        boolean askDoctor = !askStock && !askUpdate && !askExtras && !askOverlay && !askResume && !askCity && !quiet && !cleanShown
            && DoctorOfferRule.show(doctorOn, isInstalled(DoctorOfferRule.PKG), DoctorOfferStore.updated(this), kids, DoctorOfferStore.dismissed(this), BuildConfig.VERSION_CODE);
        boolean show = askStock || askUpdate || askExtras || askOverlay || askResume || askCity || askDoctor;
        boolean askHome = homeAsk(show, kids, quiet);   // R-1018: open on UrTV? Once, after what is wrong and the city; then the settings' row «خلّ UrTV هي الشاشة الرئيسية» is the way in
        show |= askHome;
        boolean askWhatsNew = whatsNewAsk(show, kids, quiet);   // 4.4 «الجديد في التحديث»
        show |= askWhatsNew;   // never two at once: the stock home back, the update, the add-on, then the city, then the doctor
        boolean askHeal = healAsk(show, kids, quiet);   // #85
        show |= askHeal;
        boolean askLite = liteAsk(show, kids, quiet);   // 4.4 «الوضع الخفيف»
        show |= askLite;
        NoticeRule.Notice notice = show || kids ? null : dueNotice();   // 4.3.3: a notice only when the bar has nothing else to say
        show |= notice != null;
        nudgeIsCity = askCity;
        boolean was = nudge.getVisibility() == View.VISIBLE;
        final String asked = String.valueOf(nudgeCard.getText());
        nudgeIsUpdate = askUpdate;
        nudgeIsExtras = askExtras;
        nudgeIsOverlay = askOverlay;
        nudgeIsResume = askResume;
        nudgeIsStock = askStock && !nudgeIsLost;
        nudgeIsDoctor = askDoctor;
        nudgeIsWhatsNew = askWhatsNew;
        nudgeIsHeal = askHeal;
        nudgeIsLite = askLite;
        nudgeIsHome = askHome;
        nudgeLater.setText(askHome ? S.t("لا") : askLite ? S.tv(LiteOfferStore.NO) : S.t("لاحقاً"));
        if (!askDoctor) doctorCodeShown = false;
        nudgeIsNotice = notice != null;
        noticeFixed = notice != null && !notice.dismissible || cutWords;
        nudgeCard.setText(notice != null ? S.t("تم") : askHome ? S.t("إيه، خلّه") : nudgeIsLost ? lostWorks ? S.t("لحظة…") : lost == sa.urtv.home.setup.SetupHook.HALF_WAY ? S.t("كمّل") : S.t("رجّع تلفزيونك") : askStock ? S.t("رجّع الواجهة الأصلية") : askResume ? (sa.urtv.home.tilawah.MusicService.cutOffWasRadio(this) ? S.t("كمّل الإذاعة") : S.t("كمّل التلاوة")) : askUpdate ? nudgeIsFinish ? S.t("كمّل") : S.t("حدّث الآن") : askExtras ? S.t("أصلحها") : askOverlay ? S.t("شغّلها") : askDoctor ? S.t("ثبّته") : askWhatsNew ? S.t("شوف") : askHeal ? S.t("إعداد تلفزيوني") : askLite ? S.tv(LiteOfferStore.YES) : askCity ? S.t("اختر المدينة") : S.t("خلّ تلفزيونك يفتح على UrTV"));
        if (notice != null) nudgeAsk.setText(notice.text(S.en()));
        else if (cutWords) nudgeAsk.setText(remoteCuts > 1 ? S.t("ريموتك ما يشتغل؟ افصل كهرباء التلفزيون وشغّله مرتين، وترجع شاشته الأصلية وحدها") : S.t("ريموتك ما يشتغل؟ افصل كهرباء التلفزيون وشغّله مرة ثانية، وترجع شاشته الأصلية وحدها"));
        else if (nudgeIsRemote) nudgeAsk.setText(S.t("ريموتك ما يشتغل؟"));
        else if (nudgeIsLost) nudgeAsk.setText((lost == sa.urtv.home.setup.SetupHook.HALF_WAY ? S.t("ما اكتملت خطوة الشاشة الرئيسية. إعداداتك محفوظة.") : S.t("التلفزيون رجع لواجهة المصنع. إعداداتك محفوظة.")).replaceFirst("\\. ", ".\n"));   // two short sentences, a line each
        else if (askStock) nudgeAsk.setText(S.t("تلفزيونك ما فتح بعد آخر تشغيلين للتلفزيون"));
        else if (askResume) nudgeAsk.setText(sa.urtv.home.tilawah.MusicService.cutOffWasRadio(this) ? S.t("وقفت الإذاعة") : S.t("وقفت التلاوة"));
        else if (askDoctor) nudgeAsk.setText(doctorCodeShown ? S.t("افتح Downloader واكتب الرمز") + " " + doctorOn.code : S.t("ساعدنا نحسّن UrTV، ثبّت فحص تلفزيونك، مجاني"));
        else if (askHome) nudgeAsk.setText(S.t("تبي تلفزيونك يفتح على UrTV؟"));
        else if (askLite) nudgeAsk.setText(S.tv(LiteOfferStore.ASK));
        else if (askWhatsNew) nudgeAsk.setText(S.t("تحدّث تلفزيونك، شوف وش الجديد"));
        else if (askHeal) nudgeAsk.setText(S.t("فيه تطبيقات يحتاجها تلفزيونك موقوفة، والإعداد يرجّعها"));
        else if (askUpdate) nudgeAsk.setText(card.line); else if (askExtras) nudgeAsk.setText(S.tv(ExtrasActivity.STUCK_FIX)); else if (askOverlay) nudgeAsk.setText(overlayForKey ? S.t("أزرار الريموت (يوتيوب، نتفليكس، الإعدادات) تحتاج إضافات تلفزيونك") : S.t("التنبيه فوق تطبيق آخر صار في إضافات تلفزيونك: شغّلها عشان يبقى يظهر لك")); else if (askCity) nudgeAsk.setText(S.tv(CITY_ASK));
        nudgeAsk.setVisibility(askStock || askUpdate || askExtras || askOverlay || askResume || askWhatsNew || askHeal || askLite || askHome || askCity || askDoctor || notice != null ? View.VISIBLE : View.GONE);
        if ((noticeFixed && nudgeCard.hasFocus() || (notice != null || cutWords) && nudgeLater.hasFocus()) && !dockCards.isEmpty()) dockCards.get(0).requestFocus();   // R-1028: the button goes: the focus goes to the first app
        nudgeCard.setVisibility(noticeFixed ? View.GONE : View.VISIBLE);
        nudgeLater.setVisibility(notice != null || cutWords ? View.GONE : View.VISIBLE);
        if (couch != null) { nudge.setBackground(null); couch.noticeWords(nudgeAsk, nudgeCard, nudgeLater); }
        else if (show) {   // each time: the home may have changed its light since
            GlassStyle.Look l = homeGlass();
            // 4.4 the owner (no pills): ONE glass strip, plain words in it; only the focused choice has a fill (the focus ring), none a capsule
            nudge.setBackground(GlassPaint.fill(this, opaque(l.dialog), NUDGE_RADIUS, l.line));
            nudgeAsk.setBackground(null);
            nudgeAsk.setTextColor(l.text);
            nudgeCard.setBackground(focusOnly(NUDGE_FOCUS_RADIUS));
            nudgeCard.setTextColor(GlassPaint.focusColors(l.text, l.onFocus));
            nudgeLater.setBackground(focusOnly(NUDGE_FOCUS_RADIUS));
            nudgeLater.setTextColor(GlassPaint.focusColors(l.text, l.onFocus));
        }
        nudge.setVisibility(!show ? View.GONE : nudgeBelow(scroll == null ? 0 : scroll.getScrollY()) ? View.INVISIBLE : View.VISIBLE);
        if (was && (nudgeCard.hasFocus() || nudgeLater.hasFocus()) && (lostWas != nudgeIsLost || !asked.contentEquals(nudgeCard.getText()))) nudgeFreshAt = SystemClock.uptimeMillis();   // R-1829: another question under the same hand: an OK meant for the one before is no answer to it. R-1835: two questions say «كمّل», the update's and the home's
        lostSeen();
        updateSeen();
        if (couch != null) { couch.row(); wireFocus(); }
        else if (upPill() == nudgeCard || upPill() == pillRow) wireFocus();   // R-1246: no button on the top row: the cards' and the apps' ▲ is the message, or nothing again
        else wireNudge();
        handler.removeCallbacks(liteFocus);
        if (askLite && !liteFocused) handler.postDelayed(liteFocus, LiteOffer.STILL);
        if (show && takeFocus && !nudgeFocused && notice == null && !askLite) nudge.post(() -> { if (nudge.getVisibility() == View.VISIBLE && !nudgeFocused) { nudgeFocused = true; nudgeCard.requestFocus(); } });
        else if (!show && was && (nudgeCard.hasFocus() || nudgeLater.hasFocus()) && !dockCards.isEmpty()) dockCards.get(0).requestFocus();
    }

    /** «تراجع»: a gold chip, filled while it has the focus. */
    private TextView undoChipView() {
        TextView chip = text(14, "sans-serif-medium", 0xFFFFFFFF);
        chip.setText(S.t("تراجع"));
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(22), dp(8), dp(22), dp(8));
        chip.setFocusable(true);
        chip.setClickable(true);
        chip.setId(View.generateViewId());
        chip.setVisibility(View.GONE);   // its glass: paintEditChrome
        return chip;
    }

    // ---------------------------------------------------------------- the glass of the home's own small pieces

    /**
     * The glass look of the home's hint line, «تراجع», «المخفية» and its menus, in the look the home shows. They sit over the home's
     * photo as it is (not the blurred backdrop), so their fills are made opaque over the look's solid colour: GlassStyle checks exactly that.
     */
    private GlassStyle.Look homeGlass() { return GlassStyle.of(lookNow, lightNow); }

    private int opaque(int fill) { return GlassStyle.over(fill, homeGlass().base); }

    /** a piece's background: the opaque dialog glass at rest, the solid focus fill while focused */
    private android.graphics.drawable.StateListDrawable opaqueTile(float radiusDp) {
        GlassStyle.Look l = homeGlass();
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, GlassPaint.focused(this, l, GlassStyle.over(l.focus, opaque(l.dialog)), radiusDp));
        s.addState(new int[] {}, GlassPaint.fill(this, opaque(l.dialog), radiusDp, l.line));
        return s;
    }

    /** 4.4: the nudge strip's corners and its choices' focus fill: a rounded panel, never a capsule (half its height) */
    static final float NUDGE_RADIUS = 8, NUDGE_FOCUS_RADIUS = 6;   // 4.4: the compact strip is about 24 dp tall: 8 dp corners, never a capsule

    /** a plain word's background: nothing at rest, the solid focus fill while focused (its focus ring) */
    private android.graphics.drawable.StateListDrawable focusOnly(float radiusDp) {
        GlassStyle.Look l = homeGlass();
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, GlassPaint.focused(this, l, GlassStyle.over(l.focus, opaque(l.dialog)), radiusDp));
        s.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0));
        return s;
    }

    /** As a mode starts: the hint line, the two «تراجع» and «المخفية» in the look of now. */
    private void paintEditChrome() {
        GlassStyle.Look l = homeGlass();
        editHint.setBackground(GlassPaint.fill(this, opaque(l.hint), 18, l.line));
        editHint.setTextColor(l.text);
        for (TextView chip : new TextView[] {undoChip, appsUndoChip}) {
            chip.setBackground(opaqueTile(20));
            chip.setTextColor(GlassPaint.focusColors(l.text, l.onFocus));
        }
        if (hiddenCard != null) dressHiddenCard();
    }

    /** A small × in the corner of a favourite's card; it shows, and takes the focus, only while the row is being edited. */
    private void addEditMarks(FrameLayout card, GradientDrawable ring, View shine) {
        TextView x = text(16, "sans-serif-medium", 0xFFFFFFFF);
        x.setText("×");
        x.setGravity(Gravity.CENTER);
        x.setIncludeFontPadding(false);
        x.setFocusable(false);
        x.setVisibility(View.GONE);
        x.setId(View.generateViewId());
        GradientDrawable xb = new GradientDrawable();
        xb.setShape(GradientDrawable.OVAL);
        x.setBackground(xb);
        x.setOnFocusChangeListener((v, has) -> {
            xb.setColor(has ? CORAL : 0xB3000000);
            xb.setStroke(dp(2), has ? 0xFFFFD9CF : 0x66FFFFFF);
            x.animate().scaleX(has ? 1.3f : 1f).scaleY(has ? 1.3f : 1f).setDuration(Motion.move(MainActivity.this)).setInterpolator(Motion.ease()).start();
        });
        x.getOnFocusChangeListener().onFocusChange(x, false);
        card.addView(x, lp(dp(26), dp(26), Gravity.TOP | Gravity.START, dp(6), dp(6), dp(6), 0));
        xByCard.put(card, x);
        ringByCard.put(card, ring);
        shineByCard.put(card, shine);
    }

    /** The favourites, by package: as the row shows them now. */
    private List<String> dockPackages() {
        if (simpleApps > 0) return new ArrayList<>(dockAll);   // «الوضع البسيط» shows a few: what is saved from here never loses the others
        List<String> out = new ArrayList<>();
        for (View c : dockCards) out.add(((App) c.getTag()).pkg);
        return out;
    }

    /** «تعديل المفضلة» from the long-press menu (on the app that was pressed) or from the settings (pkg null). The family lock asks first. */
    private void beginEdit(String pkg) {
        if (kidsNoEdit() || simpleNoEdit()) return;
        guarded(ParentalPolicy.MENU_ARRANGE, null, S.t("تعديل المفضلة"), () -> startEdit(pkg));
    }

    /**
     * Kids mode edits nothing (AppsEdit.allowed): it shows only the allowed apps, so a row or an order saved from it would lose the
     * others. True, with a word on the screen, when that is so.
     */
    private boolean kidsNoEdit() {
        if (AppsEdit.allowed(Parental.state(this).kids)) return false;
        Say.make(this, S.t("ما فيه تعديل في وضع الأطفال"), Toast.LENGTH_SHORT).show();
        return true;
    }

    /** «الوضع البسيط» shows a few of the apps: an order is made on the whole row, not on them */
    private boolean simpleNoEdit() {
        if (simpleApps == 0) return false;
        Say.make(this, S.t("أطفئ الوضع البسيط أول، ثم رتّب تطبيقاتك"), Toast.LENGTH_LONG).show();
        return true;
    }

    /** From the settings: once the favourites are on screen. */
    private void beginPendingEdit() {
        if (!wantEdit || dockCards.isEmpty()) return;
        wantEdit = false;
        beginEdit(null);
    }

    private void startEdit(String pkg) {
        if (edit != null || appsEdit != null || dockCards.isEmpty()) return;
        homeForEdit();
        List<String> row = dockPackages();
        int focus = pkg != null ? row.indexOf(pkg) : -1;
        if (focus < 0) {
            View f = getCurrentFocus();
            for (int i = 0; i < dockCards.size(); i++) if (dockCards.get(i) == f) focus = i;
        }
        editStart = new ArrayList<>(row);
        edit = new FavEdit(row, MIN_DOCK, Math.max(0, focus));
        updateHomeNudge(false);   // the bar waits: this mode's own line stands where it does
        glideTo(0);
        editHint.setText(S.tv(FavEdit.HINT));
        paintEditChrome();
        editHint.setVisibility(View.VISIBLE);
        paintEdit();
    }

    /** Back: the order is saved where «ترتيب المفضلة» and dock.sh keep it, and the row is built again from it. */
    private void leaveEdit() {
        FavEdit e = edit;
        if (e.carrying()) e.back(SystemClock.uptimeMillis());   // an app still in the hand goes back where it was
        List<String> row = e.row();
        int at = row.isEmpty() ? 0 : Math.min(e.at(), row.size() - 1);
        edit = null;
        syncRow(row);
        endEditUi(at);
        if (e.changed()) {
            focusPkgAfter = row.isEmpty() ? null : row.get(at);
            relightOwed = false;   // built from the save
            Dock.save(this, InputFav.keepInputs(InputFav.unreported(Dock.saved(this), editStart), row, GamesTile.max(row, Dock.MAX)));   // a saved input the TV did not report is not lost (review F100, second pass); one the person removed is   // the same store as «ترتيب المفضلة» and dock.sh; its broadcast builds the row from it
        }
    }

    /** The row changed under the mode (an app came or went, or dock.sh set it): nothing is saved, the new row is built. */
    private void abandonEdit() {
        edit = null;
        endEditUi(0);
    }

    private void endEditUi(int focus) {
        handler.removeCallbacks(undoExpiry);
        editHint.setVisibility(View.GONE);
        undoChip.setVisibility(View.GONE);
        for (View c : dockCards) {
            TextView x = xByCard.get(c);
            if (x != null) { x.setVisibility(View.GONE); x.setFocusable(false); }
        }
        updateHomeNudge(false);   // what the bar had to say comes back
        wireFocus();   // the row's own ways again (up to the pills, down to the apps)
        if (!dockCards.isEmpty()) dockCards.get(Math.min(focus, dockCards.size() - 1)).requestFocus();
        for (View c : dockCards) liftCard(c, false);
        if (relightOwed) handler.post(() -> { if (relightOwed) relight(); });
    }

    /** One key while the mode is on. True: it is ours (FavEdit.owns: the arrows, OK, Back and what would move the focus; every other key goes on). */
    private boolean editKey(KeyEvent e) {
        int k = e.getKeyCode();
        if (AdhanKeys.reserved(k) || !FavEdit.owns(k)) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;   // a release does nothing; it must not click the tile under the focus
        long now = SystemClock.uptimeMillis();
        int rep = e.getRepeatCount();
        int d = FavEdit.step(k, dockRow.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        if (d != 0) {
            if (!FavEdit.stepAllowed(rep, lastEditStep, e.getEventTime(), SIDE_REPEAT_MS)) return true;
            lastEditStep = e.getEventTime();
            applyEdit(edit.move(d, now));
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (!FavEdit.stepAllowed(rep, lastEditStep, e.getEventTime(), SIDE_REPEAT_MS)) return true;
            lastEditStep = e.getEventTime();
            applyEdit(edit.up(0, now));
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (!FavEdit.stepAllowed(rep, lastEditStep, e.getEventTime(), SIDE_REPEAT_MS)) return true;
            lastEditStep = e.getEventTime();
            applyEdit(edit.down(now));
        } else if (AdhanKeys.isOk(k)) {
            if (FavEdit.oncePerPress(rep)) applyEdit(edit.ok(now));
        } else if (k == KeyEvent.KEYCODE_BACK) {
            if (FavEdit.oncePerPress(rep)) applyEdit(edit.back(now));
        }
        return true;
    }

    private void applyEdit(int result) {
        if (edit == null) return;
        switch (result) {
            case FavEdit.EXIT:
                leaveEdit();
                return;
            case FavEdit.TOO_FEW:
                Say.make(this, S.t("المفضلة لا تقل عن %s تطبيقات", arabicDigits(String.valueOf(MIN_DOCK))), Toast.LENGTH_SHORT).show();
                break;
            case FavEdit.REMOVED:
                handler.removeCallbacks(undoExpiry);
                handler.postDelayed(undoExpiry, FavEdit.UNDO_MS + 50);
                break;
            default:
                break;
        }
        paintEdit();
    }

    /** Draws the model: the tiles in its order, the × on each, the lifted one, the chip, and the focus where the model has it. */
    private void paintEdit() {
        FavEdit e = edit;
        if (e == null) return;
        long now = SystemClock.uptimeMillis();
        e.expire(now);
        syncRow(e.row());
        boolean chip = e.undoAvailable(now);
        if (chip) {
            int dockTop = bottomBlock.getTop() + tray.getTop();
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) undoChip.getLayoutParams();
            p.bottomMargin = Math.max(dp(8), getResources().getDisplayMetrics().heightPixels - dockTop + dp(8));
            undoChip.setLayoutParams(p);
        }
        undoChip.setVisibility(chip ? View.VISIBLE : View.GONE);
        for (View c : dockCards) {
            TextView x = xByCard.get(c);
            if (x != null) { x.setVisibility(View.VISIBLE); x.setFocusable(true); }
        }
        if (dockCards.isEmpty()) return;
        wireEditFocus();
        // the focus first: a card gaining it animates to the ordinary focus size, and the lifted one must come after
        View target = e.onUndo() && chip ? undoChip : e.onX() ? xByCard.get(dockCards.get(e.at())) : dockCards.get(e.at());
        if (target != null && !target.isFocused() && !target.requestFocus() && target == undoChip)
            undoChip.post(() -> { if (edit != null && edit.onUndo() && undoChip.getVisibility() == View.VISIBLE) undoChip.requestFocus(); });   // once laid out
        for (int i = 0; i < dockCards.size(); i++) liftCard(dockCards.get(i), e.carrying() && i == e.at());
    }

    /** The dock row in this order of packages (tiles already built; a removed one stays out of the row but keeps its tile for «تراجع»). */
    private void syncRow(List<String> order) {
        List<View> now = new ArrayList<>(dockCards);
        boolean same = order.size() == now.size();
        for (int i = 0; same && i < order.size(); i++) same = ((App) now.get(i).getTag()).pkg.equals(order.get(i));
        if (same) return;
        emptied(dockRow);
        dockCards.clear(); tileEdges.clear();
        for (int i = 0; i < order.size(); i++) {
            View card = cardByPkg.get(order.get(i));
            if (card == null) continue;
            View box = (View) card.getParent();
            if (box.getParent() instanceof ViewGroup) ((ViewGroup) box.getParent()).removeView(box);
            dockRow.addView(box, dockCell(i, order.size()));
            dockCards.add(card);
        }
        if (settingsBox != null) dockRow.addView(settingsBox);   // «أيقونات» (couch-tv): «الإعدادات» then «كل التطبيقات», the last two
        if (allAppsBox != null) dockRow.addView(allAppsBox);   // «زجاجي»: «كل التطبيقات» stays the last
        if (settingsBox != null || allAppsBox != null) relayDock();   // «كنبة»: «الإعدادات» alone at the end in the other ways
        wireFocus();
    }

    /** Picked up: bigger, a gold outline and a little off the row. Dropped: as any tile. */
    private void liftCard(View card, boolean lifted) { liftCard(card, lifted, FavBar.FOCUS_SCALE); }

    private void liftCard(View card, boolean lifted, float focusScale) {
        GradientDrawable ring = ringByCard.get(card);
        View shine = shineByCard.get(card);
        boolean fav = dockCards.contains(card);
        if (ring != null) ring.setStroke(lifted ? dp(4) : fav ? trayRingW() : dp(2), lifted ? GOLD : fav ? trayRing() : 0xE6FFFFFF);
        if (shine != null && lifted) shine.setAlpha(1f);
        if (lifted) {
            scaleTo(card, fav ? FavBar.LIFTED_SCALE : 1.25f);   // a favourite stays inside its tray
            card.animate().translationY(fav ? -lift() : -dp(10)).translationZ(dp(GlowLook.LIFT_DP)).setDuration(Motion.move(MainActivity.this)).setInterpolator(Motion.ease()).start();
        } else {
            boolean has = card.isFocused();
            float s = has ? focusScale : 1f;
            scaleTo(card, s);
            card.animate().translationY(has && fav ? -lift() : 0).translationZ(has ? dp(GlowLook.LIFT_DP) : 0).setDuration(Motion.move(MainActivity.this)).setInterpolator(Motion.ease()).start();
            if (shine != null) shine.setAlpha(has ? 1f : 0f);
        }
    }

    // ---------------------------------------------------------------- «تعديل التطبيقات»

    /** The settings' «ترتيب كل التطبيقات» asks the home screen for the mode, or for the order by name again, with these extras. */
    static final String EXTRA_EDIT_APPS = "edit_apps", EXTRA_RESET_APPS = "reset_apps_order";
    /** 4.3.4, with edit_apps: the settings' «التطبيقات المخفية»: the mode opens on «المخفية» with its list (people found no way back to a hidden app) */
    static final String EXTRA_APPS_HIDDEN = "apps_hidden";
    private boolean wantHiddenList;       // asked for with EXTRA_APPS_HIDDEN, waiting for the mode

    private AppsEdit appsEdit;            // null: the mode is off
    private boolean wantAppsEdit;         // asked for from the settings, waiting for the whole grid to be on screen
    private boolean gridDone;             // every row of the grid is built (addGridRows ran to the end)
    private TextView appsUndoChip;
    private LinearLayout hiddenBox;       // «المخفية»: the grid's last place while the mode is on and something is hidden
    private FrameLayout hiddenCard;
    private TextView hiddenCount;
    private final Map<String, ResolveInfo> hiddenFound = new HashMap<>();   // the apps hidden before the mode began
    private long lastAppsStep;
    private View appsLifted;              // the carried tile, drawn lifted
    private final Runnable appsUndoExpiry = () -> { if (appsEdit != null) { appsEdit.expire(SystemClock.uptimeMillis()); paintAppsEdit(); } };

    /** From the settings: the mode (edit_apps) or «رجوع للترتيب الأصلي» (reset_apps_order). True when the intent asked for one. */
    private boolean appsRequested(Intent i) {
        if (i == null) return false;
        if (i.getBooleanExtra(EXTRA_RESET_APPS, false)) {
            if (kidsNoEdit()) return true;
            guarded(ParentalPolicy.MENU_ARRANGE, null, S.t("ترتيب كل التطبيقات"), () -> {
                Dock.resetAppsOrder(this);   // its broadcast builds the grid again, by name
                Say.make(this, S.t("رجع ترتيب كل التطبيقات للأصل (حسب الاسم)"), Toast.LENGTH_SHORT).show();
            });
            return true;
        }
        if (!i.getBooleanExtra(EXTRA_EDIT_APPS, false)) return false;
        wantAppsEdit = true;
        wantHiddenList = i.getBooleanExtra(EXTRA_APPS_HIDDEN, false);
        // 4.3.4: an app changed while the settings were in front: onResume (after this) would build the grid again and end the mode at once,
        // so the grid is built now and the mode starts when it is done
        if (appsStale) { appsStale = false; buildApps(); }
        beginPendingAppsEdit();
        return true;
    }

    /** «تعديل التطبيقات» from the long-press menu (on the app that was pressed) or from the settings (pkg null). The family lock asks first. */
    private void beginAppsEdit(String pkg) {
        if (pkg != null) wantHiddenList = false;   // 4.3.4 review F1: a settings ask for the hidden list that a PIN or kids mode stopped is not the long press's
        if (kidsNoEdit() || simpleNoEdit()) return;
        guarded(ParentalPolicy.MENU_ARRANGE, null, S.t("تعديل التطبيقات"), () -> startAppsEdit(pkg));
    }

    /** From the settings: once the whole grid is on screen. */
    private void beginPendingAppsEdit() {
        if (!wantAppsEdit || !gridDone) return;
        wantAppsEdit = false;
        beginAppsEdit(null);
    }

    /** The grid as it shows now, by package. */
    private List<String> gridPackages() {
        List<String> out = new ArrayList<>();
        for (View c : gridCards) out.add(((App) c.getTag()).pkg);
        return out;
    }

    private void startAppsEdit(String pkg) {
        if (appsEdit != null || edit != null) return;
        if (!gridDone) { wantAppsEdit = true; return; }   // the grid's last rows are still being built: once they are
        List<String> order = gridPackages();
        hiddenFound.clear();
        for (ResolveInfo ri : Dock.hiddenApps(this)) hiddenFound.put(ri.activityInfo.packageName, ri);
        if (Dock.gamesOn(this) && !Dock.gamesListed(this)) hiddenFound.put(GamesTile.PKG, null);   // «الألعاب» is brought back as an app is
        boolean toHidden = wantHiddenList;
        wantHiddenList = false;
        if (toHidden && hiddenFound.isEmpty()) {
            Say.make(this, S.t("ما فيه تطبيقات مخفية"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (order.isEmpty() && hiddenFound.isEmpty()) {
            Say.make(this, S.t("كل تطبيقاتك في المفضلة"), Toast.LENGTH_SHORT).show();
            return;
        }
        int focus = toHidden ? order.size() : pkg != null ? order.indexOf(pkg) : -1;   // order.size(): «المخفية» (AppsEdit)
        if (focus < 0) {
            View f = getCurrentFocus();
            for (int i = 0; i < gridCards.size(); i++) if (gridCards.get(i) == f) focus = i;
        }
        homeForEdit();
        appsEdit = new AppsEdit(order, new ArrayList<>(hiddenFound.keySet()), cols, dockCards.size(), GamesTile.max(dockPackages(), MAX_DOCK), Math.max(0, focus));
        editHint.setText(S.tv(AppsEdit.HINT));
        paintEditChrome();
        editHint.setVisibility(View.VISIBLE);
        paintAppsEdit();
        if (toHidden) grid.post(() -> { if (appsEdit != null && appsEdit.onHiddenList() && hiddenCard != null) showHiddenList(); });   // its list at once, once laid out
    }

    /** Back: the order, what was hidden or shown and the favourites are kept (Dock.saveApps, one broadcast that builds the screen again). */
    private void leaveAppsEdit() {
        AppsEdit e = appsEdit;
        if (e.carrying()) e.back(SystemClock.uptimeMillis());   // an app still in the hand goes back where it was
        List<String> order = e.order();
        appsEdit = null;
        syncGrid(order, false);
        String at = order.isEmpty() ? null : order.get(Math.min(e.at(), order.size() - 1));
        endAppsEditUi(at);
        if (!e.changed()) return;
        List<String> row = null;
        if (!e.toFavourites().isEmpty()) {   // at the end of the favourites, as many as they have room for
            row = dockPackages();
            for (String p : e.toFavourites()) if (!row.contains(p) && GamesTile.mayCome(row, p, MAX_DOCK)) row.add(p);
        }
        focusPkgAfter = at;
        relightOwed = false;   // built from the save
        Dock.saveApps(this, e.moved() ? order : null, e.hiddenNow(), e.shownNow(), row);
    }

    /** The grid changed under the mode (an app came or went): nothing is saved, the new grid is built. */
    private void abandonAppsEdit() {
        appsEdit = null;
        endAppsEditUi(null);
    }

    private void endAppsEditUi(String focusPkg) {
        handler.removeCallbacks(appsUndoExpiry);
        editHint.setVisibility(View.GONE);
        appsUndoChip.setVisibility(View.GONE);
        if (hiddenBox != null && hiddenBox.getParent() instanceof ViewGroup) ((ViewGroup) hiddenBox.getParent()).removeView(hiddenBox);
        for (View c : gridCards) {
            TextView x = xByCard.get(c);
            if (x != null) { x.setVisibility(View.GONE); x.setFocusable(false); }
        }
        if (appsLifted != null) liftCard(appsLifted, false, 1.1f);
        appsLifted = null;
        wireFocus();   // the grid's own ways again
        View f = focusPkg == null ? null : cardByPkg.get(focusPkg);
        if (f != null && gridCards.contains(f) && homeGrid()) f.requestFocus();
        else if (!dockCards.isEmpty()) dockCards.get(0).requestFocus();
        if (relightOwed) handler.post(() -> { if (relightOwed) relight(); });
    }

    /**
     * 4.4 beta 4 (couch-tv, build 620: one DOWN on the home landed in the apps): «أيقونات» is one row ending with «كل التطبيقات», so the home has
     * no apps grid under it; DOWN from the row goes to the cards row or stays. «تعديل التطبيقات» shows the grid while it is on.
     */
    static boolean homeGrid(String appsLook, boolean appsEditOn) { return appsEditOn || !FavBar.ICONS.equals(appsLook); }

    private boolean homeGrid() { return homeGrid(appsLook, appsEdit != null); }

    /** One key while the mode is on. True: it is ours (FavEdit.owns), as in «تعديل المفضلة». */
    private boolean appsEditKey(KeyEvent e) {
        int k = e.getKeyCode();
        if (AdhanKeys.reserved(k) || !FavEdit.owns(k)) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;   // a release does nothing; it must not click the tile under the focus
        long now = SystemClock.uptimeMillis();
        int rep = e.getRepeatCount();
        int d = FavEdit.step(k, grid.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        boolean arrow = d != 0 || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN;
        if (arrow) {
            if (!FavEdit.stepAllowed(rep, lastAppsStep, e.getEventTime(), SIDE_REPEAT_MS)) return true;
            lastAppsStep = e.getEventTime();
            applyAppsEdit(d != 0 ? appsEdit.move(d, now) : k == KeyEvent.KEYCODE_DPAD_UP ? appsEdit.up(now) : appsEdit.down(now));
        } else if (AdhanKeys.isOk(k)) {
            if (FavEdit.oncePerPress(rep)) applyAppsEdit(appsEdit.ok(now));
        } else if (k == KeyEvent.KEYCODE_BACK) {
            if (FavEdit.oncePerPress(rep)) applyAppsEdit(appsEdit.back(now));
        }
        return true;
    }

    private void applyAppsEdit(int result) {
        AppsEdit e = appsEdit;
        if (e == null) return;
        switch (result) {
            case AppsEdit.EXIT:
                leaveAppsEdit();
                return;
            case AppsEdit.HIDDEN:
                handler.removeCallbacks(appsUndoExpiry);
                handler.postDelayed(appsUndoExpiry, FavEdit.UNDO_MS + 50);
                break;
            case AppsEdit.FAVOURITES_FULL:
                Say.make(this, S.t("المفضلة ممتلئة (%s تطبيقات): احذف واحدًا منها أولاً من تعديل المفضلة", arabicDigits(String.valueOf(MAX_DOCK))), Toast.LENGTH_LONG).show();
                break;
            case AppsEdit.TO_FAVOURITES: {
                List<String> to = e.toFavourites();
                View card = cardByPkg.get(to.get(to.size() - 1));
                if (card != null) toFavouritesRow((App) card.getTag());
                break;
            }
            case AppsEdit.LIST:
                showHiddenList();
                return;
            default:
                break;
        }
        paintAppsEdit();
    }

    /** UP from the first row: the app's tile leaves the grid and a favourite's tile for it comes at the end of the row (kept on Back). */
    private void toFavouritesRow(App app) {
        View card = cardByPkg.get(app.pkg);
        View oldBox = card == null ? null : (View) card.getParent();
        if (oldBox != null && oldBox.getParent() instanceof ViewGroup) ((ViewGroup) oldBox.getParent()).removeView(oldBox);
        gridCards.remove(card);
        View added = tile(app, true);   // tile() puts it in dockCards and cardByPkg
        View endFirst = settingsBox != null && settingsBox.getParent() == dockRow ? settingsBox : allAppsBox;   // before the end tiles
        dockRow.addView(added, endFirst != null && endFirst.getParent() == dockRow ? dockRow.indexOfChild(endFirst) : dockRow.getChildCount());   // before «كل التطبيقات» of «زجاجي»
        nightTiles();
        for (int i = 0; i < dockRow.getChildCount(); i++) dockRow.getChildAt(i).setLayoutParams(dockCell(i, dockRow.getChildCount()));
        Say.make(this, S.t("انضاف للمفضلة: %s", app.label), Toast.LENGTH_SHORT).show();
    }

    /** «المخفية»: the hidden apps by name; one chosen comes back where the saved grid will show it. */
    private void showHiddenList() {
        AppsEdit e = appsEdit;
        Map<String, String> given = AppNames.given(this);
        List<MenuBox.Line> rows = new ArrayList<>();
        for (String p : e.hidden()) {
            rows.add(new MenuBox.Line(R.drawable.ic_apps, appLabel(p, given), () -> {
                if (appsEdit == null) return;
                if (!ensureTile(p)) return;
                applyAppsEdit(appsEdit.show(p, placeFor(p), SystemClock.uptimeMillis()));
            }));
        }
        if (!rows.isEmpty()) MenuBox.show(this, hiddenCard, 1f, homeGlass(), font("sans-serif-medium"), rows, Collections.<MenuBox.Line>emptyList(), 0, false);
    }

    private String appLabel(String pkg, Map<String, String> given) {
        View c = cardByPkg.get(pkg);
        if (c != null && c.getTag() instanceof App) return ((App) c.getTag()).label;
        if (GamesTile.is(pkg)) return S.t("الألعاب");
        ResolveInfo ri = hiddenFound.get(pkg);
        return ri != null ? AppNames.label(this, ri, given) : pkg;
    }

    /** An app hidden before the mode has no tile yet: it gets one, the same as the grid's. */
    private boolean ensureTile(String pkg) {
        if (cardByPkg.containsKey(pkg)) return true;
        if (GamesTile.is(pkg)) { tile(gamesApp(), false); return true; }
        ResolveInfo ri = hiddenFound.get(pkg);
        if (ri == null) return false;
        App back = appOf(ri, getPackageManager(), AppNames.given(this));
        tile(back, false);   // not in a row yet: syncGrid places it
        if (tv != null) squareLate(back, ri);
        return true;
    }

    /** R-1494 «tvOS»: its square is made on the loader's thread, as every other app's, and comes to its tile when it is there */
    private void squareLate(App back, ResolveInfo ri) {
        if (loader.isShutdown()) return;
        final App made = new App();
        made.pkg = back.pkg;
        made.label = back.label;
        made.monogram = back.monogram;
        loader.execute(() -> {
            try { glassIcon(made, ri, getPackageManager()); } catch (RuntimeException | LinkageError | OutOfMemoryError e) { return; }   // its own picture stays, whole in the square
            runOnUiThread(() -> {
                View card = cardByPkg.get(back.pkg);
                if (isDestroyed() || card == null || card.getTag() != back || !(((ViewGroup) card).getChildAt(0) instanceof ImageView)) return;
                back.icon = made.icon;
                ImageView img = (ImageView) ((ViewGroup) card).getChildAt(0);
                img.setPadding(0, 0, 0, 0);
                img.setScaleType(ImageView.ScaleType.FIT_XY);
                img.setImageDrawable(made.icon);
                GradientDrawable none = new GradientDrawable();
                none.setColor(0);
                card.setBackground(none);
            });
        });
    }

    /** Where the grid will show an app brought back once saved: by name while no order is kept, else at the end (AppsEdit.arrange). */
    private int placeFor(String pkg) {
        if (Dock.appsOrder(this) != null || appsEdit.moved()) return -1;
        String label = ((App) cardByPkg.get(pkg).getTag()).label;
        int at = 0;
        for (View c : gridCards) if (((App) c.getTag()).label.compareToIgnoreCase(label) < 0) at++;
        return at;
    }

    /** Draws the model: the grid in its order, the × on each tile, «المخفية», the lifted one, the chip, and the focus where the model has it. */
    private void paintAppsEdit() {
        AppsEdit e = appsEdit;
        if (e == null) return;
        long now = SystemClock.uptimeMillis();
        e.expire(now);
        syncGrid(e.order(), e.hiddenListShown());
        if (gridCards.isEmpty() && !e.hiddenListShown()) { leaveAppsEdit(); return; }   // the last app went to the favourites
        boolean chip = e.undoAvailable(now);
        appsUndoChip.setVisibility(chip ? View.VISIBLE : View.GONE);
        for (View c : gridCards) {
            TextView x = xByCard.get(c);
            if (x != null) { x.setVisibility(View.VISIBLE); x.setFocusable(true); }
        }
        if (hiddenCount != null) hiddenCount.setText(arabicDigits(String.valueOf(e.hidden().size())));
        wireAppsEditFocus();
        View tile = e.onHiddenList() ? hiddenCard : gridCards.get(Math.min(e.at(), gridCards.size() - 1));
        View target = e.onUndo() && chip ? appsUndoChip : e.onX() && !e.onHiddenList() ? xByCard.get(tile) : tile;
        if (target != null && !target.isFocused() && !target.requestFocus() && target == appsUndoChip)
            appsUndoChip.post(() -> { if (appsEdit != null && appsEdit.onUndo() && appsUndoChip.getVisibility() == View.VISIBLE) appsUndoChip.requestFocus(); });   // once laid out
        // only the carried tile and the one dropped are drawn again; the carried one each time, after the focus (a tile moved to
        // another row loses the focus and takes it again, and its focus size must not undo the lift)
        View lifted = e.carrying() && !e.onHiddenList() ? tile : null;
        if (appsLifted != null && appsLifted != lifted) liftCard(appsLifted, false, 1.1f);
        if (lifted != null) liftCard(lifted, true, 1.1f);
        appsLifted = lifted;
        View box = (View) tile.getParent();
        grid.post(() -> { if (appsEdit != null && box.getParent() != null) scrollToRow(box); });   // the carried tile may have changed rows
    }

    /** While the mode is on, Android's own focus search stays put: appsEditKey moves the focus itself; this is the net under it. */
    private void wireAppsEditFocus() {
        AppsEdit e = appsEdit;
        if (e == null) return;
        for (View c : gridCards) {
            TextView x = xByCard.get(c);
            stay(c);
            if (x != null) { stay(x); x.setNextFocusUpId(c.getId()); c.setNextFocusDownId(x.getId()); }
        }
        if (hiddenCard != null) stay(hiddenCard);
        stay(appsUndoChip);
    }

    private static void stay(View v) {
        v.setNextFocusUpId(v.getId());
        v.setNextFocusDownId(v.getId());
        v.setNextFocusLeftId(v.getId());
        v.setNextFocusRightId(v.getId());
    }

    /**
     * The grid in this order of packages, «المخفية» last when asked (tiles already built; a hidden one stays out of the grid but keeps its
     * tile for «تراجع»). Only the rows that differ are built again, so a step of the carried app redraws one or two rows.
     */
    private void syncGrid(List<String> order, boolean withHidden) {
        List<View> boxes = new ArrayList<>();
        gridCards.clear();
        for (String p : order) {
            View c = cardByPkg.get(p);
            if (c == null) continue;
            boxes.add((View) c.getParent());
            gridCards.add(c);
        }
        if (withHidden) boxes.add(hiddenBox());
        int rows = (boxes.size() + cols - 1) / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row;
            if (r < grid.getChildCount()) row = (LinearLayout) grid.getChildAt(r);
            else {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                grid.addView(row, llp(-1, -2, 0, 0, 0, tv != null ? bar(TvosPlan.ROW_GAP) : dp(26)));
            }
            boolean same = row.getChildCount() == cols;
            for (int i = 0; same && i < cols; i++) {
                int j = r * cols + i;
                View has = row.getChildAt(i);
                same = j < boxes.size() ? has == boxes.get(j) : !(has instanceof LinearLayout);   // the end of the last row: padding
            }
            if (same) continue;
            row.removeAllViews();
            for (int i = 0; i < cols; i++) {
                int j = r * cols + i;
                if (j >= boxes.size()) { row.addView(new View(this), rowCell(i, cols, 1)); continue; }
                View b = boxes.get(j);
                if (b.getParent() instanceof ViewGroup) ((ViewGroup) b.getParent()).removeView(b);
                row.addView(b, rowCell(i, cols, -2));
            }
        }
        while (grid.getChildCount() > Math.max(rows, 0)) grid.removeViewAt(grid.getChildCount() - 1);
        appsLabel.setVisibility(boxes.isEmpty() ? View.GONE : View.VISIBLE);
        wireFocus();
    }

    /** «المخفية»: a tile like the apps', with the count of the hidden apps on it. */
    private LinearLayout hiddenBox() {
        if (hiddenBox != null) { ((AspectFrame) hiddenCard).ratio = tv != null ? 1f : 9f / 16f; return hiddenBox; }
        hiddenBox = new LinearLayout(this);
        hiddenBox.setOrientation(LinearLayout.VERTICAL);
        hiddenBox.setClipChildren(false);
        hiddenBox.setClipToPadding(false);
        hiddenCard = new AspectFrame(this);
        if (tv != null) ((AspectFrame) hiddenCard).ratio = 1f;   // R-1494: a square among squares
        hiddenCard.setId(View.generateViewId());
        hiddenCard.setFocusable(true);
        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setGravity(Gravity.CENTER);
        hiddenCount = text(26, "sans-serif-medium", Color.WHITE);
        hiddenCount.setGravity(Gravity.CENTER);
        TextView name = text(13, "sans-serif-medium", 0xCCFFFFFF);
        name.setText(S.tv(AppsEdit.HIDDEN_TITLE));
        name.setGravity(Gravity.CENTER);
        in.addView(hiddenCount);
        in.addView(name);
        hiddenCard.addView(in, new FrameLayout.LayoutParams(-1, -1));
        hiddenCard.setOnFocusChangeListener((v, has) -> scaleTo(v, has ? 1.1f : 1f));
        dressHiddenCard();
        hiddenBox.addView(hiddenCard, new LinearLayout.LayoutParams(-1, -2));
        TextView room = text(11, "sans-serif-medium", Color.WHITE);   // 4.4 beta 2: the room of a tile's name under it, so its row is as tall as the others
        room.setText(" ");
        room.setAlpha(0f);
        room.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hiddenBox.addView(room, llp(-1, -2, 0, dp(10), 0, 0));
        return hiddenBox;
    }

    /** «المخفية» in the glass of now: the opaque glass, the solid focus fill and its ink while focused. */
    private void dressHiddenCard() {
        GlassStyle.Look l = homeGlass();
        hiddenCard.setBackground(opaqueTile(10));
        ViewGroup in = (ViewGroup) hiddenCard.getChildAt(0);
        ((TextView) in.getChildAt(0)).setTextColor(l.text);
        ((TextView) in.getChildAt(1)).setTextColor(l.sub);
        GlassPaint.follow(hiddenCard, l);
    }

    /** Only installed apps are kept, so the dock never holds a removed app's slot. */
    private void saveDock(List<String> dock, String focusPkg) {
        List<String> installed = new ArrayList<>();
        for (String p : dock) if (isInstalled(p) || InputFav.isInput(p) || GamesTile.is(p)) installed.add(p);   // a favourite input stays (InputFav), and «الألعاب»
        String dockNow = android.text.TextUtils.join(",", installed);
        if (!dockNow.equals(prefs().getString("dock", null)) || !Dock.gamesPlaced(this)) {   // P6: written when it changed, not at every build
            android.content.SharedPreferences.Editor e = prefs().edit();
            Dock.putRow(this, e, installed);
            e.apply();
        }
        dockApps = installed.toArray(new String[0]);
        focusPkgAfter = focusPkg;
        buildApps();
    }

    private void showAppMenu(View anchor, String pkg, boolean inDock) {
        if (InputFav.GUESTS.equals(pkg) || InputFav.isInput(pkg) && Parental.state(this).kids) return;   // no source and no app: its own page has its switch
        guarded(ParentalPolicy.MENU, null, S.t("قائمة التطبيق"), () -> showAppMenuNow(anchor, pkg, inDock));
    }

    /**
     * The app's options (AppOptions, docs/UX-REVIEW.md): «انقل», «أخفِ», «اقفل», then ★ (in or out of the favourites) and ⓘ (the app's
     * details). What the old long-press menu also had lives where it can be seen: «تعديل المفضلة» and «تعديل التطبيقات» are «انقل»,
     * the update, «تلاوة وأذان» and the adhan are in the settings, the default favourites in «ترتيب المفضلة», the family lock in
     * «إعدادات تلفزيونك» ← المزيد and in «مركز التحكم». Kids mode moves and hides nothing (kidsNoEdit).
     */
    private void showAppMenuNow(View anchor, String pkg, boolean inDock, AllAppsActivity window) {
        List<String> dock = dockPackages();
        int i = dock.indexOf(pkg);
        boolean kids = Parental.state(this).kids, games = GamesTile.is(pkg), source = InputFav.isInput(pkg), app = !games && !source;   // 4.4: a source is moved, taken out of the favourites and opened when the TV starts, and has nothing else of an app. «الألعاب» is no app: no details, lock (it has the settings' own), store or icon
        AppOptions.Spec o = new AppOptions.Spec();
        if (!kids && !games && guests == null && (inDock || pkg.equals(StartApp.chosen(this)))) startChoice(o, pkg, anchor.getTag() instanceof App ? ((App) anchor.getTag()).label : labelOf(pkg));   // 4.4 «يفتح على طول»
        if (!kids) {
            if (simpleApps > 0) o.allApps = this::openAllApps;   // «الوضع البسيط»: the way to the others
            else o.move = () -> { if (inDock) beginEdit(pkg); else beginAppsEdit(pkg); };
            if (!source) o.hide = () -> {
                if (inDock && !GamesTile.mayGo(dock, pkg, MIN_DOCK)) { toast(S.t("المفضلة لا تقل عن %s", arabicDigits(String.valueOf(MIN_DOCK)))); return; }
                if (inDock) { dock.remove(pkg); saveDock(dock, GamesTile.beside(dock, i)); }
                Dock.hideOrShow(this, Collections.singletonList(pkg), true);   // back from «تعديل التطبيقات» ← «المخفية»
                toast(S.t("اختفى. ترجّعه من التطبيقات المخفية في الإعدادات"));   // 4.3.4: the old line named a button the menu does not have
            };
        }
        ParentalPolicy.State family = Parental.state(this);
        o.locked = family.locked.contains(pkg);
        if (app) o.lock = () -> {
            if (!Parental.state(this).pinSet) {   // no PIN yet: the family lock's own page sets one first
                launchGuarded(ParentalPolicy.PARENTAL_SCREEN, new Intent(this, ParentalActivity.class), "الرقابة الأبوية");
                return;
            }
            boolean now = Parental.state(this).locked.contains(pkg);
            Parental.confirm(this, this::adhanTakes, S.t("الرقابة الأبوية"), () -> {
                Parental.setLocked(this, pkg, !now);
                toast(now ? S.t("فُتح القفل") : S.t("قُفل، ويطلب الرمز"));
            }, null);
        };
        if (kids) {   // 4.3.3: in kids mode a lock per app means nothing (only the allowed apps show): the slot is the way out, «الرقابة الأبوية» behind the PIN
            o.lockLabel = KIDS_EXIT;
            o.lock = this::openParental;
        }
        o.favouriteNow = inDock;
        o.favourite = () -> {
            if (inDock) {
                if (!GamesTile.mayGo(dock, pkg, MIN_DOCK)) { toast(S.t("المفضلة لا تقل عن %s", arabicDigits(String.valueOf(MIN_DOCK)))); return; }
                dock.remove(pkg);
                saveDock(dock, GamesTile.beside(dock, i));
            } else if (!GamesTile.mayCome(dock, pkg, MAX_DOCK)) {
                toast(S.t("%s كحد أقصى", arabicDigits(String.valueOf(MAX_DOCK))));   // the 11th is refused with its hint (the tray holds ten at most)
            } else {
                dock.add(pkg);
                saveDock(dock, pkg);
            }
        };
        Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null));
        if (app) o.info = () -> guarded(ParentalPolicy.MENU_APP, pkg, AppActions.DETAILS, () -> launch(details));
        if (!kids && app && AppStore.canUninstall(this, pkg)) {   // «إلغاء التثبيت»: Android's own question (never for a system app, ours, or in kids mode); the family PIN first when it asks
            Intent del = new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null)).putExtra(Intent.EXTRA_RETURN_RESULT, false);
            o.uninstall = () -> guarded(ParentalPolicy.MENU_APP, pkg, S.t("إلغاء التثبيت"), () -> launch(del));
        }
        Intent shop = !app ? null : AppStore.storeIntent(this, pkg);
        if (!kids && shop != null) o.store = () -> guarded(ParentalPolicy.MENU_APP, pkg, S.t("صفحته في المتجر"), () -> launch(shop));
        if (!kids && app) o.icon = () -> editIcon(pkg);   // «الاسم والأيقونة»: R-1086, in every look and every kind of row
        if (window != null) {   // R-1510: over the app in the window of every app; what is chosen is done here, once the window has gone
            if (window.isFinishing() || !anchor.isAttachedToWindow()) return;
            o.allApps = null;   // it is that window
            o.each(r -> () -> { afterWindow = r; window.finish(); });
            window.options(anchor, o);
            return;
        }
        if (appOptions != null) appOptions.dismiss();
        appOptions = AppOptions.show(this, anchor, inDock ? 1.12f : 1.1f, homeGlass(), font("sans-serif-medium"), o);
    }

    private void showAppMenuNow(View anchor, String pkg, boolean inDock) { showAppMenuNow(anchor, pkg, inDock, null); }

    private Runnable afterWindow;   // what was chosen in an app's menu over the window of every app, until this home has its result

    /** R-1510: OK held (or the Menu key) on an app in «كل التطبيقات»: the same menu, behind the same lock, which asks over that window; Back is the window again, on the same app */
    static void menuInWindow(AllAppsActivity window, View cell, String pkg) {
        final MainActivity a = front.get();
        if (a == null || a.isDestroyed()) return;
        a.optionsHintUsed();
        guarded(window, ParentalPolicy.MENU, S.t("قائمة التطبيق"), () -> { if (!a.isDestroyed()) a.showAppMenuNow(cell, pkg, a.dockPackages().contains(pkg), window); });
    }

    static final String KIDS_EXIT = S.n("الرقابة الأبوية");

    /**
     * 4.3.3: kids mode always has a way out on the TV: «الرقابة الأبوية» (ParentalActivity asks the PIN itself, and «الخروج من وضع الأطفال» there asks
     * it again), from the long OK's box on any app, the Menu key, the star key, and a long Settings key where the screensaver app (its other door) is missing.
     */
    private void openParental() {
        launchGuarded(ParentalPolicy.PARENTAL_SCREEN, new Intent(this, ParentalActivity.class), "الرقابة الأبوية");
    }

    // ---- the hint beside a favourite's name: «اضغط مطوّلاً للخيارات», the first few times only (OPTIONS_HINT_TIMES), never after the box was opened

    /** how many times the hint shows at most, a favourite focused each time */
    static final int OPTIONS_HINT_TIMES = 6;
    /** the hint's line beside the name (built with the title) */
    private TextView optionsHint;
    static final String OPTIONS_HINT = S.n("اضغط مطوّلاً للخيارات");

    /** the count is per language: the six times in Arabic had used up the English home's hint (step 27: «Hold OK for options» never showed) */
    private static String hintKey() { return S.en() ? "options_hint_en" : "options_hint"; }

    /** the hint for this focus: shown while it has times left, counted once per favourite that takes the focus */
    private void optionsHint(boolean show) {
        if (optionsHint == null) return;
        if (prefs().getInt("options_hint_v", 0) < 2)   // the hint was made legible (step 28): everyone sees it again, six times, in either language (the Arabic count of a TV in use was long spent, step 29)
            prefs().edit().putInt("options_hint", 0).putInt("options_hint_en", 0).putInt("options_hint_v", 2).apply();
        int seen = prefs().getInt(hintKey(), 0);
        boolean on = show && seen < OPTIONS_HINT_TIMES && edit == null && appsEdit == null;
        if (on) prefs().edit().putInt(hintKey(), seen + 1).apply();
        optionsHint.setTextColor(palette().text);
        optionsHint.setShadowLayer(dp(3), 0, dp(1), palette().titleShadow);   // R-1143: the name's own, none that is dark under dark letters
        optionsHint.animate().alpha(on ? 1f : 0f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    /** the box was opened: the hint has done its job */
    private void optionsHintUsed() {
        prefs().edit().putInt("options_hint", OPTIONS_HINT_TIMES).putInt("options_hint_en", OPTIONS_HINT_TIMES).apply();   // the box was opened, in either language: the person knows
        if (optionsHint != null) optionsHint.animate().alpha(0f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    // ---- the favourites bar (FavBar): its tray, and the name over the focused tile

    private TraySnap tray;
    private View nameRow, nameCard;

    /** The name (and the hint beside it) centred over the focused favourite, as it scrolls too; hidden when the focus is not in the bar. */
    private boolean nameShown;   // what the name row is fading to (placeName)
    private boolean nameHiding;  // the row is fading out now (placeName runs on every scroll step: one fade, not one per step)
    private float titleTo = 1f;   // where the name's fade goes (or stands)

    /** 4.4 speed 3: the name's fade starts only when it goes somewhere else: from favourite to favourite it was a whole animation from 1 to 1 at each key */
    private void fadeTitle(float to) {
        if (titleTo == to) return;
        titleTo = to;
        title.animate().alpha(to).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    /** the same name again (back from the top row, the row built again) asks no new layout */
    private void nameSet(String name) { if (!name.contentEquals(title.getText())) title.setText(name); }

    private void placeName() {
        if (nameRow == null || nameRow.getWidth() == 0) return;
        View f = getCurrentFocus();
        boolean inBar = f != null && (dockCards.contains(f) || f == allAppsCard || f == settingsCard) && edit == null;
        // 4.4 beta 4 (the supervisor, run 23: «يوتيوب» drawn over the match card): with the big clock the strip comes down to the apps row, over the place
        // of the name above the tray, so the name goes under the tile as in «تكبير وظل»
        boolean under = appsZoom || (bigClockOn && homeCard != null && homeCard.inRow());
        if (stage() != null) under = true;
        placeZoomName(under && inBar ? f : null);
        if (under) inBar = false;   // «تكبير وظل»: the name is under the tile, not above the tray
        // this runs on every step of the tray's scroll: a new animator each step (cancel and restart, an invalidation each) is exactly what makes a scroll janky;
        // the name's fade starts only when it has to change
        if (nameShown != inBar || (!inBar && nameRow.getAlpha() > 0f && !nameHiding)) {   // 4.4 beta 2: the row also fades when it was never shown (the zoom ways: it stayed beside the name over the icon)
            nameShown = inBar;
            nameHiding = !inBar;
            nameRow.animate().alpha(inBar ? 1f : 0f).setDuration(FavBar.MS).withEndAction(() -> nameHiding = false).start();
        }
        if (!inBar || nameCard == null) return;
        // the name has ONE place: above the tray at its start edge (right in Arabic, left in English), never following a tile (build 180). R-1708: the tray's edge, not the
        // screen's: a dock of two or three apps is narrower and stands in the middle, and the name was far off at the side
        View room = tray.getParent() instanceof View && tray.getWidth() > 0 ? (View) tray.getParent() : null;
        int roomLeft = room == null ? 0 : room.getPaddingLeft(), roomRight = room == null ? 0 : room.getWidth() - room.getPaddingRight();
        nameRow.setTranslationX(room == null ? 0 : FavBar.nameShift(Dir.rtl(), tray.getLeft(), tray.getRight(), roomLeft, roomRight, Dir.rtl() ? nameRow.getLeft() - roomLeft : roomRight - nameRow.getRight()));
    }

    /** 4.4 «شكل التطبيقات: تكبير وظل»: the focused app's name under the tray, centred on its tile (null: hidden); made the first time it is needed */
    private TextView zoomName;
    private int zoomWaits;   // frames waited for the row's first layout (placeZoomName)
    private volatile boolean appsZoom;
    /** 4.4 «شكل التطبيقات»: FavBar.BANNERS, ICONS or TILES (today's tray); read off the main thread by appOf */
    private volatile String appsLook = FavBar.TILES;
    private volatile boolean iconsCalm;   // «ألوان الأيقونات»: CalmIcon

    /** A and B have no tray (the row stands on the photo); C wears the home's material as always; the row's height is the way's own */
    private void applyAppsLook() {
        if (tray == null) return;
        tray.setBackground(FavBar.TILES.equals(appsLook) ? dockBand : null);
        if (couch != null) tray.setBackground(simpleApps > 0 ? null : couch.tray(tray));   // «الوضع البسيط»: the icons stand on the picture
        if (tv != null) tray.setBackground(tv.tray(tray));
        tray.invalidateOutline();
        tray.setClipToOutline(couch == null);   // «tvOS» too: the focused tile's shadow stays inside the round corner. «كنبة»: the ring of the first icon comes near the tray's corner; the tray's own bounds clip what scrolls
        couchTray();
        int side = FavBar.padSide(appsLook, getResources().getDisplayMetrics().heightPixels);
        int sh = getResources().getDisplayMetrics().heightPixels;
        if (dockRow != null && glassWay()) {   // 4.5 «زجاجي»: the glass round the icons, room for the focused one to grow, the grid's rows
            int edge = FavBar.glassPad(sh, glassK) + FavBar.glassGrow(sh, glassK);
            dockRow.setPadding(edge, edge, edge, edge);
            glassBar.radius(FavBar.glassBarRadius(sh, glassK));
            glassBar.light(lightNow);
            glassBar.flat(Ram.low(this));   // a weak TV: a flat fill and its edge, no picture behind
            dockRow.glass(glassBar, glassRowsN, FavBar.glassCell(sh, glassK), FavBar.glassGap(sh, glassK), FavBar.glassPad(sh, glassK));
            readGlassBackdrop();
        } else if (dockRow != null) {
            dockRow.glass(null, 1, 0, 0, 0);
            dockRow.setPadding(side, bar(FavBar.PAD_TOP), side, bar(FavBar.PAD_TOP));
            if (couch != null) dockRow.setPadding(bar(couch.room.trayX()), bar(couch.room.trayY()), bar(couch.room.trayX()), bar(couch.room.trayY()));
            if (tv != null) dockRow.setPadding(bar(TvosPlan.TRAY_X), bar(TvosPlan.trayY()), bar(TvosPlan.TRAY_X), bar(TvosPlan.trayY()));
        }
        applyTrayHeight();
        fitTray();
    }

    // ---- 4.5 «زجاجي»: the bar's size and rows, its glass, and its last tile «كل التطبيقات»

    /** the bar's size factor and rows (FavBar.glassK, glassRows, from «حجم الشريط الزجاجي» and «صفوف الشريط الزجاجي») */
    /**
     * 4.4 beta 2 (the owner): «محاذاة التطبيقات», the apps row in the middle (the default), at the right or at the left of the screen, in every look
     * (the side is the screen's, the same in Arabic and English); a row wider than the screen scrolls with the focus as before. The clock never moves.
     */
    private String appsAlignNow = "center";
    private void alignApps(String align) {
        if (couch != null) align = "center";   // «كنبة»: one axis, the screen's middle
        if (dockRow == null || align == null || align.equals(appsAlignNow)) return;
        appsAlignNow = align;
        dockRow.setGravity(FavBar.alignGravity(align));
        fitTray();
    }

    private boolean trayFitQueued;

    /**
     * 4.4 beta 4 (the tester, step 76: a dock of three apps left a wide empty bar): in «بطاقات», the one way with a bar, the bar is as wide as its
     * tiles and its own padding, placed where the apps are (the centre, the right or the left); a row wider than the screen keeps the full width and
     * scrolls as before. «كمّل المشاهدة» under it moves by the same amount (the same side margins, the same frame), so its cards stay under the cells.
     */
    private void fitTray() {
        trayFitQueued = false;
        if (tray == null || dockRow == null || !(tray.getLayoutParams() instanceof LinearLayout.LayoutParams) || !(tray.getParent() instanceof View)) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tray.getLayoutParams();
        View parent = (View) tray.getParent();
        int want = -1;
        int room = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        if ((FavBar.TILES.equals(appsLook) || tv != null) && parent.getWidth() > 0) {
            int w = dockRow.getPaddingLeft() + dockRow.getPaddingRight();
            for (int i = 0; i < dockRow.getChildCount(); i++) {
                View c = dockRow.getChildAt(i);
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) c.getLayoutParams();
                w += c.getMeasuredWidth() + m.leftMargin + m.rightMargin;
            }
            if (w > dockRow.getPaddingLeft() + dockRow.getPaddingRight() && w < room) want = w;
        }
        if (couch != null && dockRow.getChildCount() > 0) {
            want = bar(couchBar()[1]);
            {   // as wide as its apps on this very screen, whatever was chosen: at 720 each of them rounds up a little, and the sum of the numbers alone left the last one half a step out (R-1561)
                int w = dockRow.getPaddingLeft() + dockRow.getPaddingRight();
                for (int i = 0; i < dockRow.getChildCount(); i++) { ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) dockRow.getChildAt(i).getLayoutParams(); w += m.width + m.getMarginStart() + m.getMarginEnd(); }
                if (Math.abs(w - want) <= dockRow.getChildCount() * 2 && (w > want || want < bar(CouchPlan.WIDTH))) want = w;   // a wide bar is never made narrower
            }
            if (want >= room) want = -1;
        }
        int g = FavBar.alignGravity(appsAlignNow) & Gravity.HORIZONTAL_GRAVITY_MASK;
        if (lp.width != want || lp.gravity != g) { lp.width = want; lp.gravity = g; tray.setLayoutParams(lp); }
        if (tvRowsBox != null && tvRowsBox.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {   // the row under it, the bar's own start and end
            int free = want < 0 ? 0 : Math.max(0, room - want);
            int left = FavBar.alignedLeft(appsAlignNow) ? 0 : FavBar.alignedRight(appsAlignNow) ? free : free / 2;   // the screen's own left and right (absolute, as alignGravity): named by FavBar, not written as a side here
            ViewGroup.MarginLayoutParams t = (ViewGroup.MarginLayoutParams) tvRowsBox.getLayoutParams();
            int l = bar(FavBar.SIDE) + left, r = bar(FavBar.SIDE) + free - left;
            if (couch != null) l = r = bar(CouchPlan.SIDE);   // R-777: its rows stand on the look's own edges
            else if (tv != null) l = r = bar(TvosPlan.SIDE);   // R-1494: in the full rows' cells, however few favourites the tray holds
            rowsRoom();
            if (t.leftMargin != l || t.rightMargin != r) { t.leftMargin = l; t.rightMargin = r; tvRowsBox.setLayoutParams(t); }
            if (kindRowsBox != null && kindRowsBox.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {   // «صفوف تحت المفضلة»: the same
                ViewGroup.MarginLayoutParams k = (ViewGroup.MarginLayoutParams) kindRowsBox.getLayoutParams();
                if (k.leftMargin != l || k.rightMargin != r) { k.leftMargin = l; k.rightMargin = r; kindRowsBox.setLayoutParams(k); }
            }
        }
    }

    /** «الوضع البسيط»: how many of the favourites show (0: it is off, all of them); the favourites themselves stay as they are (dockAll) */
    private int simpleApps;
    private List<String> dockAll = new ArrayList<>();
    private volatile float glassK = 1f;
    private int glassRowsN = 1;
    private final GlassBar glassBar = new GlassBar();
    /** «كل التطبيقات», the bar's last tile in «زجاجي» (not a favourite: never in dockCards); null in the other ways */
    private View allAppsBox, allAppsCard, settingsBox, settingsCard;
    /** «كنبة» (HomeCard.couch, known once the home's card is read): the row ends with «الإعدادات» in every way; a change builds the row again */
    private boolean appsCouch;
    static final int REQ_ALL_APPS = 451, REQ_ICON = 452;

    private boolean glassWay() { return FavBar.GLASS.equals(appsLook); }

    /** the bar's picture: the home's backdrop (GlassSource), read off the main thread, given to the bar on it */
    private void readGlassBackdrop() {
        runOnUiThread(() -> { if (homeCard != null && !isDestroyed()) homeCard.photo(); });   // R-1110 «الملعب»'s cards are glass over the same photo
        if (!glassWay() || loader.isShutdown() || Ram.low(this)) return;   // a weak TV draws the bar flat: no picture read
        loader.execute(() -> {
            Bitmap b = GlassSource.backdrop(this);
            runOnUiThread(() -> { glassBar.backdrop(b); if (dockRow != null) dockRow.invalidate(); });
        });
    }

    private boolean sceneTurned;   // R-1127: a scene came while another screen was in front

    /** R-1127 another scene shows: «الملعب»'s cards take its glass, once the home is in front */
    private void sceneGlass() {
        sceneTurned = !resumed;
        if (resumed && homeCard != null) homeCard.photo();
    }

    private int ownSide() { return couch != null ? CouchPlan.SIDE : tv != null ? TvosPlan.SIDE : FavBar.SIDE; }

    /** the tray's place on the screen: «كنبة»'s own edges and height over the screen's bottom, or the home's as it was */
    private void couchTray() {
        if (bottomBlock == null || !(bottomBlock.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        int side = bar(ownSide()), under = bar(couch != null ? couch.room.trayBottom() : tv != null ? TvosPlan.TRAY_BOTTOM : sport != null ? FavBar.BOTTOM : FavBar.REST_BOTTOM);   // «الملعب»: 40 lower, the cards over it are taller
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) bottomBlock.getLayoutParams();
        if (p.leftMargin == side && p.rightMargin == side && p.bottomMargin == under) return;
        p.leftMargin = p.rightMargin = side;
        p.bottomMargin = under;
        bottomBlock.setLayoutParams(p);
    }

    /** every cell of the row its place again (the last has no end margin) */
    private void relayDock() {
        int n = dockRow.getChildCount();
        for (int i = 0; i < n; i++) dockRow.getChildAt(i).setLayoutParams(dockCell(i, n));
    }

    /** «زجاجي»: «كل التطبيقات» at the bar's end, a frosted squircle with a grid of four, its name over it while focused; OK opens the glass window */
    private void addAllAppsTile() {
        allAppsBox = null;
        allAppsCard = null;
        settingsBox = null;
        settingsCard = null;
        boolean icons = FavBar.ICONS.equals(appsLook);   // 4.4 beta 4 (couch-tv): «أيقونات» ends with «الإعدادات» and «كل التطبيقات» (their «المزيد») too
        // 4.4 beta 4 (the tester, build 654: «كنبة» with «تكبير», the row ended at the last app and nothing on the home said «الإعدادات»): in «كنبة»
        // every way of the row ends with «الإعدادات»
        boolean gear = icons || appsCouch;
        if (!glassWay() && !gear) return;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int corner = couch != null ? bar(couch.room.radius()) : icons ? FavBar.radius(FavBar.ICONS, sh) : glassWay() ? FavBar.glassRadius(sh, glassK) : FavBar.radius(appsLook, sh);
        if (gear) addSettingsTile(corner, glassWay() ? 1f : FavBar.aspect(appsLook));
        if (simpleApps > 0 || !glassWay() && !icons) { relayDock(); return; }   // «كل التطبيقات» stays the glass's and the icons' own
        AspectFrame card = new AspectFrame(this);
        card.ratio = 1f;
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setContentDescription(S.t("كل التطبيقات"));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), corner); o.setAlpha(0.99f); }   // its fill is clear: the shadow whole under it, not one with a paler square in the middle
        });
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(corner);
        bg.setColor(lightNow ? 0x1F14161A : 0x38FFFFFF);   // LAYOUT.md §5: on the light veil a quiet ink, not white on white
        bg.setStroke(Math.max(1, bar(1.5f)), lightNow ? 0x2E14161A : 0x59FFFFFF);
        card.setBackground(bg);
        AllAppsMark mark = new AllAppsMark(this);
        mark.dots = couch != null;
        if (couch != null) { bg.setColor(CouchPlan.tile(couch.barLight())); bg.setStroke(0, 0); mark.ink(CouchPlan.ink(couch.barLight())); }
        if (lightNow) mark.ink(palette().ink);
        card.addView(mark, new FrameLayout.LayoutParams(-1, -1));
        card.setOnClickListener(v -> openAllApps());
        card.setOnFocusChangeListener((v, has) -> {
            if (couch != null) { couchFocus(v, has); return; }
            scaleTo(v, has ? FavBar.ZOOM_SCALE : 1f);   /* the owner (19 Nov, no ring): the size is the focus, also on a weak TV */   // a weak TV: nothing grows
            v.animate().translationZ(has ? dp(2 * GlowLook.LIFT_DP) : 0).setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
            if (!has) return;
            lastFocusedId = v.getId();
            nameCard = v;
            fadeGlow(0.35f);
            placeName();
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        box.addView(card, new LinearLayout.LayoutParams(-1, -2));
        allAppsBox = box;
        allAppsCard = card;
        dockRow.addView(box);
        relayDock();
    }

    /** 4.4 beta 4 (couch-tv's bar ends with its settings and «More»): «الإعدادات» in «أيقونات», a quiet square with the gear, OK opens our settings */
    private void addSettingsTile(int corner, float ratio) {
        AspectFrame card = new AspectFrame(this);
        card.ratio = ratio;   // a square in «أيقونات» and «زجاجي», the apps' own card in the other ways
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setClickable(true);
        card.setContentDescription(S.t("الإعدادات"));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), corner); o.setAlpha(0.99f); }   // as «كل التطبيقات»: the shadow whole under a clear fill
        });
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(corner);
        bg.setColor(lightNow ? 0x1F14161A : 0x38FFFFFF);   // a flat frosted fill, no ring (the owner's rule); LAYOUT.md §5: a quiet ink on the light veil
        card.setBackground(bg);
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        gear.setColorFilter(lightNow ? palette().ink : Color.WHITE);
        gear.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = Math.round(FavBar.px(FavBar.ICON, sh()) * 0.3f);
        gear.setPadding(pad, pad, pad, pad);
        card.addView(gear, new FrameLayout.LayoutParams(-1, -1));
        card.setOnClickListener(v -> openSettingsScreen());
        if (couch != null) { bg.setColor(CouchPlan.tile(couch.barLight(), simpleApps > 0)); gear.setColorFilter(CouchPlan.ink(couch.barLight())); gear.setPadding(bar(32), bar(32), bar(32), bar(32)); }
        card.setOnFocusChangeListener((v, has) -> {
            if (couch != null) { couchFocus(v, has); return; }
            scaleTo(v, has ? FavBar.ZOOM_SCALE : 1f);
            v.animate().translationZ(has ? dp(2 * GlowLook.LIFT_DP) : 0).setInterpolator(Motion.ease()).setDuration(Motion.move(MainActivity.this)).start();
            if (has) { lastFocusedId = v.getId(); nameCard = v; title.setText(S.t("الإعدادات")); placeName(); }   // the name above the tray is its own (run 21: the last app's stayed)
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        box.addView(card, new LinearLayout.LayoutParams(-1, -2));
        settingsBox = box;
        settingsCard = card;
        dockRow.addView(box);
    }

    private int sh() { return getResources().getDisplayMetrics().heightPixels; }

    /** «الاسم والأيقونة» (IconEditorActivity); the bar is made again when it saved */
    private void editIcon(String pkg) {
        try { startActivityForResult(new Intent(this, IconEditorActivity.class).putExtra(IconEditorActivity.PKG, pkg).putExtra(IconEditorActivity.LOOK, lookNow).putExtra(IconEditorActivity.LIGHT, lightNow || ownLight()), REQ_ICON); }
        catch (RuntimeException e) { android.util.Log.w("UrTVHome", "icon editor", e); }
    }

    /** the glass window of every app (AllAppsActivity); the app chosen there opens here, through its own tile (the family lock, kids mode, the same launch) */
    private void openAllApps() {
        try { startActivityForResult(new Intent(this, AllAppsActivity.class).putExtra(AllAppsActivity.LOOK, lookNow).putExtra(AllAppsActivity.LIGHT, lightNow || ownLight()), REQ_ALL_APPS); }
        catch (RuntimeException e) { android.util.Log.w("UrTVHome", "all apps", e); }
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_ICON && result == RESULT_OK) { buildApps(); return; }   // «الاسم والأيقونة»: the bar again with the new icon
        if (req == REQ_ALL_APPS && afterWindow != null) { Runnable go = afterWindow; afterWindow = null; handler.post(go); return; }   // R-1510: in front first, then the choice
        if (req != REQ_ALL_APPS || result != RESULT_OK || data == null) return;
        String pkg = data.getStringExtra(AllAppsActivity.PKG);
        View c = pkg == null ? null : cardByPkg.get(pkg);
        if (c != null) c.performClick();
    }

    /** the four small squares of «كل التطبيقات» (drawn: no image) */
    static final class AllAppsMark extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        AllAppsMark(Context c) { super(c); p.setColor(0xF2FFFFFF); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void ink(int color) { p.setColor(color); invalidate(); }
        boolean dots;   // «كنبة»: three dots in a row
        @Override protected void onDraw(Canvas c) {
            if (dots) {
                float s = getWidth() / 112f, y = getHeight() / 2f;
                for (int i = -1; i <= 1; i++) c.drawCircle(getWidth() / 2f + i * 12 * s, y, 4 * s, p);
                return;
            }
            float w = getWidth(), s = w * 0.17f, g = w * 0.08f, x0 = (w - 2 * s - g) / 2f, y0 = (getHeight() - 2 * s - g) / 2f, r = s * 0.3f;
            for (int i = 0; i < 4; i++) {
                float x = x0 + (i % 2) * (s + g), y = y0 + (i / 2) * (s + g);
                c.drawRoundRect(x, y, x + s, y + s, r, r, p);
            }
        }
    }

    /** LAYOUT.md §5: the focused app's name under the tray reads in both modes: the light's ink with a soft white halo, or white with a dark one (it was white on the light veil) */
    private void zoomLabel(boolean light) {
        if (nameOver()) { zoomName.setTextColor(0xFFFFFFFF); zoomName.setShadowLayer(0, 0, 0, 0); return; }   // on its own dark ground
        zoomName.setTextColor(light || nightOn ? palette().ink : Color.WHITE);
        zoomName.setShadowLayer(dp(light ? 8 : 12), 0, 0, light ? 0xB3FFFFFF : 0x99000000);
    }

    /**
     * R-781 «كنبة»: the name under the tray has one box, its words in the middle: another app's name draws this one view again. A box as wide as its words asked for a layout of the
     * whole home at every arrow, twice (the words, and once more as the icon had come up). The other looks' name keeps its own width (its back, its place over «زجاجي»).
     */
    private boolean nameBox() {
        boolean fixed = couch != null && !glassWay();
        ViewGroup.LayoutParams p = zoomName.getLayoutParams();
        int w = fixed ? bar(CouchPlan.NAME_W) : -2, high = !fixed ? -2 : nameOver() ? bar(NameBubble.high(CouchHome.big(getResources().getConfiguration().fontScale))) : bar(CouchPlan.NAME_H);
        if (p.width == w && p.height == high && nameOver() == zoomName.getBackground() instanceof NameBubble) return fixed;
        zoomName.setSingleLine(!fixed);
        if (fixed) zoomName.setMaxLines(1);
        zoomName.setGravity(nameOver() ? Gravity.CENTER : fixed ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.TOP | Gravity.START);
        zoomName.setBackground(nameOver() ? new NameBubble(zoomName, sh()) : null);
        zoomLabel(lightNow);
        p.width = w;
        p.height = high;
        zoomName.setLayoutParams(p);
        return fixed;
    }

    /** R-1561: «رَحب» with its cards hidden has the name over the icon, on a small dark ground of its own (NameBubble) */
    private boolean nameOver() { return couch != null && couch.room.line; }

    private void placeZoomName(View f) {
        if (f == null) { if (zoomName != null && zoomName.getAlpha() > 0f) zoomName.animate().alpha(0f).setDuration(FavBar.MS).start(); return; }
        if (zoomName == null) {
            zoomName = text(24, "sans-serif-medium", Color.WHITE);
            zoomName.setTextSize(TypedValue.COMPLEX_UNIT_PX, bar(FavBar.NAME_PX * SitSize.words(S.sit())) * 0.8f);
            zoomLabel(lightNow);
            zoomName.setSingleLine(true);
            zoomName.setAlpha(0f);
            zoomName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // the tile says its name itself
            hero.addView(zoomName, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP));   // R-1089: no side = the left in both directions, where setX starts; with START the name was a screen away in Arabic until it was laid out
            final View first = f;
            zoomName.post(() -> { if (first.hasFocus()) placeZoomName(first); });   // 4.4 beta 2: setX is right only once the name is laid out (its left was 0, and in Arabic it stood 140 px off its icon)
        }
        if (!f.isLaidOut() || f.getWidth() == 0 || !tray.isLaidOut()) {   // 4.4 beta 4 (run 27: «يوتيوب» at the screen's corner): the first focus came before the row was laid out
            if (zoomWaits++ < 30) f.post(() -> { if (f.hasFocus()) placeZoomName(f); });   // a few frames at most, never a loop
            return;
        }
        zoomWaits = 0;
        Object tag = f.getTag();
        String said = tag instanceof App ? ((App) tag).label : f == allAppsCard ? S.t("كل التطبيقات") : f == settingsCard ? S.t("الإعدادات") : null;
        boolean fixed = nameBox();
        if (said != null && !said.contentEquals(zoomName.getText())) zoomName.setText(said);
        zoomName.setTextSize(TypedValue.COMPLEX_UNIT_PX, bar(stage() != null ? (nameOver() ? NameBubble.TEXT : CouchPlan.NAME) * CouchHome.big(getResources().getConfiguration().fontScale) : FavBar.NAME_PX * 0.8f * SitSize.words(S.sit())));
        zoomName.setIncludeFontPadding(stage() == null);
        nameBack();
        if (fixed && zoomName.getWidth() != zoomName.getLayoutParams().width) zoomName.post(() -> { if (zoomName.getWidth() != zoomName.getLayoutParams().width) zoomName.requestLayout(); });   // R-1256: asked for inside a layout pass the box's width was lost, and the name stood letter under letter
        if (!fixed) zoomName.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int[] a = new int[2], h = new int[2], t = new int[2];
        f.getLocationInWindow(a);
        hero.getLocationInWindow(h);
        tray.getLocationInWindow(t);
        float centre = a[0] + f.getWidth() * f.getScaleX() / 2f;   // the tile grows about its centre
        float words = (fixed ? zoomName.getPaint().measureText(zoomName.getText().toString()) : zoomName.getMeasuredWidth()) / 2f + bar(24);   // R-1087: a long name under a tile at the edge stays whole on the screen
        zoomName.setX(Math.max(words, Math.min(hero.getWidth() - words, centre - h[0])) - (fixed ? zoomName.getLayoutParams().width : zoomName.getMeasuredWidth()) / 2f);   // its place on the screen, whichever side it starts from
        if (glassWay()) zoomName.setTranslationY(t[1] - h[1] + FavBar.glassGrow(getResources().getDisplayMetrics().heightPixels, glassK) - zoomName.getMeasuredHeight() - bar(10));   // «زجاجي»: over the bar, alone
        else if (nameOver()) zoomName.setTranslationY(t[1] - h[1] - bar(NameBubble.GAP) - zoomName.getLayoutParams().height);
        else zoomName.setTranslationY(t[1] - h[1] + tray.getHeight() + bar(couch != null ? CouchPlan.NAME_GAP : tv != null ? TvosPlan.NAME_GAP : 8));
        if (zoomName.getAlpha() < 1f) zoomName.animate().alpha(1f).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    /** the app's options while they show (closed when the home goes) */
    private PopupWindow appOptions;

    // ---- 4.4 «بطاقاتك»: the cards of the home by picture (CardsActivity), and a card moved on the home itself

    private void openCards(int at) {
        if (cleanShown || guests != null || Parental.state(this).kids) return;
        guarded(ParentalPolicy.MENU, null, S.t("بطاقاتك"), () -> startCards(at));
    }

    private void startCards(int at) { launch(new Intent(this, CardsActivity.class).putExtra(CardsActivity.PLACE, at)); }

    /**
     * 4.4 «كنبة»: ▲ from the apps goes to the cards, always. The cards come a moment after the apps (their address is read on a thread, a second or more on a slow TV); until then
     * the apps' ▲ was «مركز التحكم», so an early press jumped over the cards. The press now waits for them and goes to the card; with no card to come, or none after UP_WAIT_MS, to
     * the button as before. Another key meanwhile: the person went on, the press is forgotten.
     */
    private static final long UP_WAIT_MS = 3000;
    private View upFrom;   // where the focus was as ▲ was pressed; null: nothing waits
    private boolean upHeld;   // its release is ours too
    private final Runnable upLate = this::upGo;

    private boolean upEarly(KeyEvent e) {
        if (homeRests) return false;   // a full page is over the home: ▲ is that page's
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (e.getKeyCode() != KeyEvent.KEYCODE_DPAD_UP) { if (down) { upFrom = null; handler.removeCallbacks(upLate); } return false; }
        if (!down) { boolean ours = upHeld; upHeld = false; return ours; }
        if (upFrom != null) return true;   // held, or pressed again while it waits
        View f = getCurrentFocus();
        if (couch == null || cleanShown || edit != null || appsEdit != null || homeCard == null || f == null) return false;
        boolean onTray = dockCards.contains(f) || f == allAppsCard || f == settingsCard;
        if (!(onTray && homeCard.coming() && f.getNextFocusUpId() == upPill().getId() || f == scroll && (homeCard.coming() || dockCards.isEmpty()))) return false;
        upFrom = f;
        upHeld = true;
        handler.removeCallbacks(upLate);
        handler.postDelayed(upLate, UP_WAIT_MS);
        return true;
    }

    /** the cards are there (or will not come): the ▲ that waited goes where ▲ leads now, if the focus is still where it was pressed */
    private void upGo() {
        View from = upFrom, now = getCurrentFocus();
        upFrom = null;
        handler.removeCallbacks(upLate);
        if (from == null || isDestroyed() || now != from && !(from == scroll && dockCards.contains(now))) return;
        View to = now == scroll ? homeCard == null || homeCard.targets().isEmpty() ? null : homeCard.targets().get(0) : findViewById(now.getNextFocusUpId());
        if (to == null) to = upPill();
        if (to != null) to.requestFocus();
    }

    /** R-769: the arrows and OK while the home starts (EarlyKeys); not on the bar, which may have the focus before the apps come, and not when the apps' list failed */
    private final EarlyKeys early = new EarlyKeys();
    private boolean walkedEarly;   // an arrow or OK went through while no app was there (the bar had the focus, the list failed, or it took longer than EarlyKeys waits): the place they stand on is theirs

    private boolean earlyKey(KeyEvent e) {
        boolean waits = nudgeCard != null && !homeRests && !appsShown && listFails == 0 && !nudgeCard.hasFocus() && !nudgeLater.hasFocus();   // a full page over the home (the time is over, the guests' welcome) takes its own keys at once
        if (!early.take(e.getKeyCode(), e.getAction() == KeyEvent.ACTION_DOWN, e.getRepeatCount(), waits, SystemClock.uptimeMillis())) {
            if (!appsShown && e.getAction() == KeyEvent.ACTION_DOWN && EarlyKeys.walks(e.getKeyCode())) walkedEarly = true;
            return false;
        }
        handler.removeCallbacks(frozenCheck);   // nothing is drawn for it: not a frozen screen
        return true;
    }

    /** the favourites are there: left and right that waited walk the row, from its first app */
    private void earlyGo() {
        int[] steps = early.steps();
        if (steps.length == 0 || edit != null || appsEdit != null || !dockRow.hasFocus()) return;
        keyedSinceHome = true;
        for (int s : steps) moveFocusSideways(s > 0);
    }

    /** «كنبة» (the other looks stay as 4.3): the page itself never keeps the focus (it took the window's first one when the apps were built before the window was there, and ▲ then went by place, to the top row) */
    private void offScroll() {
        if (couch == null || isDestroyed() || !scroll.isFocused() || dockCards.isEmpty() || edit != null || appsEdit != null) return;
        View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);
        if (last == null || !last.requestFocus()) dockCards.get(0).requestFocus();
    }

    private java.util.List<String> cardsBefore;   // as they stood when one was taken in the hand
    private boolean cardUp;   // the press that put it down is still held: its release is not a click
    /** R-1493: OK on a card that is not the tasks, the stocks or the khatma: the games' page for a game's card, else one short word, and nothing on the screen changes */
    private void openCard(String kind) {
        if ("matches".equals(CardsPlan.page(kind))) { sportOpen(""); return; }
        if (cleanShown || guests != null || Parental.state(this).kids) return;   // held, it does nothing here either
        toast(S.t("اضغط اختيار مطوّلًا وتغيّر البطاقة"));
    }

    /** R-1493 OK held on a card, in every look with cards: the small menu, to change the card (its place in «بطاقاتك») or, in «كنبة», to move it on the home. One line is still a menu: holding never surprises */
    private void holdCard(final View v, final String kind) {
        if (cleanShown || guests != null || Parental.state(this).kids) return;   // «وضع الضيوف»: the row is not the whole one, so its order is not the person's
        guarded(ParentalPolicy.MENU, null, S.t("بطاقاتك"), () -> {
            if (homeCard == null || !v.isAttachedToWindow() || v.getVisibility() != View.VISIBLE) return;
            List<MenuBox.Line> rows = new ArrayList<>();
            rows.add(new MenuBox.Line(R.drawable.ic_image, S.t("غيّر البطاقة"), () -> startCards(homeCard.placeOf(kind))));
            if (homeCard.movable(v)) rows.add(new MenuBox.Line(R.drawable.ic_move, S.t("انقل البطاقة"), () -> takeCard(v)));
            cardMenu(v, rows, 0);
        });
    }

    /** «كنبة»: the card is in the hand: the arrows move it, OK or Back puts it down */
    private void takeCard(View v) {
        cardsBefore = homeCard.order();
        if (!homeCard.take(v)) return;   // the cards changed meanwhile: they stay as they are
        v.requestFocus();
        toast(couch != null && CouchPlan.SIDES.equals(couch.place) ? S.t("فوق وتحت يحرّكها، واختيار يثبّتها") : S.t("يمين ويسار يحرّكها، واختيار يثبّتها"));
    }

    /** the keys while a card is in the hand; the press that puts it down does nothing else */
    private boolean cardKey(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER, back = k == KeyEvent.KEYCODE_BACK, down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (cardUp && (ok || back)) { if (!down) cardUp = false; return true; }
        if (homeCard == null || !homeCard.holding()) return false;
        if (ok || back) {
            if (!down || e.getRepeatCount() > 0) return back;
            cardUp = true;
            putCardDown();
            return true;
        }
        if (k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT && k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN) return false;
        boolean column = couch != null && CouchPlan.SIDES.equals(couch.place), side = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (down && column != side && (e.getRepeatCount() == 0 || e.getEventTime() - lastSideMove >= 2 * SIDE_REPEAT_MS)) {
            lastSideMove = e.getEventTime();
            homeCard.moveStep(column ? k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1 : (k == KeyEvent.KEYCODE_DPAD_LEFT) == Dir.rtl() ? 1 : -1);
        }
        return true;
    }

    /** put down where it stands: the settings app is told, and the page stays as it is */
    private void putCardDown() {
        final java.util.List<String> now = homeCard.drop(), was = cardsBefore;
        if (now.equals(was)) return;
        final android.content.Context app = getApplicationContext();
        final HomeCard card = homeCard;
        new Thread(() -> {
            final boolean ok = LayoutsActivity.write(app, "home_panel", CardsPlan.said(now, CardsPlan.list(ConfigSnapshot.read(app).panels()), was));
            ConfigSnapshot.expire();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (ok) card.moved(); else { if (resumed) toast(S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية")); card.undo(); }
            });
        }, "cards-order").start();
    }

    private void toast(String text) { Say.make(this, text, Toast.LENGTH_SHORT).show(); }

    private PopupWindow cardPopup;   // a card's menu while it is there

    /** a card's menu (MenuBox): inside a large card of the football look at its reading start, else over the card («كلاسيكي»: under it); the row {@code at} has the focus */
    private void cardMenu(View card, List<MenuBox.Line> rows, int at) {
        if (cardPopup != null) cardPopup.dismiss();
        final PopupWindow pw = MenuBox.show(this, card, 1f, homeGlass(), font("sans-serif-medium"), rows, Collections.<MenuBox.Line>emptyList(), at, homeCard != null && homeCard.isFootball());
        cardPopup = pw;
        pw.setOnDismissListener(() -> { if (cardPopup == pw) cardPopup = null; });
    }

    /** where the Sources dropdown hangs: the first pill, or the first dock card when every quick button is hidden (review F21); null: nothing to hang it on */
    private View inputsAnchor() {
        if (!pills.isEmpty()) return pills.get(0);
        return dockCards.isEmpty() ? null : dockCards.get(0);
    }

    /** where «مركز التحكم» hangs: its button, or while that is hidden (#52) what the Sources hang on, or the window itself: never a view that is not on the screen (R-633) */
    private View centerAnchor() {
        if (centerPill != null && centerPill.getParent() == pillRow) return centerPill;
        View v = inputsAnchor();
        return v != null ? v : getWindow().getDecorView();
    }

    private void showInputs(View anchor, int path) {
        guarded(path, null, "المصادر", () -> showInputsNow(anchor));
    }

    private void showInputsNow(View anchor) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        list.setBackground(GlassPaint.fill(this, opaque(homeGlass().dialog), 16, homeGlass().line));   // the glass of a dialog

        PopupWindow pw = new PopupWindow(FocusGuard.box(list), dp(200), -2, true);
        List<TextView> rows = new ArrayList<>();

        findTvApps();   // asked again each time: the TV's own apps can arrive with an update
        List<TvInputInfo> inputs = InputLabels.reported(this);   // in the TV's own names' order, so a name the owner gave moves nothing
        Map<String, String> given = InputLabels.given(this);
        for (TvInputInfo t : inputs) {
            // the tuner is not an HDMI input: opened as a passthrough link it ended on the last HDMI (TCL G10), so «the TV» has its own way (openLiveTv)
            rows.add(inputRow(InputLabels.rowLabel(this, t, given), () -> { if (t.getType() == TvInputInfo.TYPE_TUNER) openLiveTv(); else openPassthroughInput(t); }));   // + the CEC device's name and its standby mark
        }
        if (liveTvPkg != null) rows.add(inputRow(S.t("البث التلفزيوني"), () -> openLiveTv()));
        if (inputs.isEmpty() && inputPickerPkg != null) rows.add(inputRow(S.t("كل المصادر"), () -> guarded(ParentalPolicy.INPUT_PICKER, TvVendor.pkg(inputPickerPkg), "كل المصادر", () -> openPackage(inputPickerPkg))));
        Intent panel = inputPickerPkg == null ? systemInputs() : null;   // #54: no picker of the TV's own: the system's inputs panel, when it answers
        if (panel != null) rows.add(inputRow(S.t("كل المصادر"), () -> launchGuarded(ParentalPolicy.INPUT_PICKER, panel, "كل المصادر")));

        // 4.4 beta 3 (a beta user: no HDMI 1, HDMI 2 or aerial): with no input reported and no picker or panel of the TV's own, the TV's settings are offered even beside
        // «البث التلفزيوني», never a list without a way to the inputs
        if (rows.isEmpty() || (inputs.isEmpty() && inputPickerPkg == null && panel == null))
            rows.add(inputRow(S.t("الإعدادات"), () -> launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون")));
        for (TextView r : rows) {
            r.setOnClickListener(v -> { pw.dismiss(); ((Runnable) v.getTag()).run(); });
            list.addView(r, new LinearLayout.LayoutParams(-1, dp(36)));
        }
        for (int i = 0; i < rows.size(); i++) {
            TextView r = rows.get(i);
            r.setNextFocusUpId(rows.get(Math.max(0, i - 1)).getId());
            r.setNextFocusDownId(rows.get(Math.min(rows.size() - 1, i + 1)).getId());
            r.setNextFocusLeftId(r.getId());
            r.setNextFocusRightId(r.getId());
        }
        pw.setOutsideTouchable(true);
        pw.setElevation(dp(16));
        pw.setOnDismissListener(() -> { inputsPopup = null; anchor.requestFocus(); });
        inputsPopup = pw;
        pw.showAsDropDown(anchor, 0, dp(8), Gravity.START);
        rows.get(0).requestFocus();
    }

    /** «وقت المشاهدة» (4.5; «مؤقت النوم» before it): the one sheet at the bottom: how long, more of it, or an end to it */
    private void showWatch() {
        launch(new Intent(this, WatchTimeActivity.class));
    }

    /** a moment as the city's clock on this home shows it (12 or 24 hours, the person's digits) */
    private String cityClock(long ms) {
        String[] zone = lastCfg == null ? null : lastCfg.cityZone();
        Calendar at = ClockZone.at(ms, zone == null ? java.util.TimeZone.getDefault().getID() : zone[1]);
        return ClockText.time(at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE), Digits.clock24(), Digits.latin());
    }

    /** «مركز التحكم»'s pill is gold while the timer runs (its tile says how long is left). */
    private void updateSleepPill() {
        if (centerPill == null) return;
        centerPill.setAccent(SleepTimer.minutesLeft(this) > 0);   // gold while the timer runs; the minutes are in the panel's tile
    }

    private TextView inputRow(String label, Runnable action) {
        TextView r = text(13, "sans-serif", Color.WHITE);
        r.setText(label);
        r.setTextColor(GlassPaint.focusColors(homeGlass().text, homeGlass().onFocus));   // the glass look's ink, the focus ink on the fill
        r.setSingleLine(true);   // a name the owner gave may be long: one line, cut at the end
        r.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        r.setTag(action);
        r.setId(View.generateViewId());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), 0, dp(14), 0);
        r.setFocusable(true);
        r.setBackground(GlassPaint.row(this, homeGlass(), 10));   // nothing at rest, the solid focus fill while focused
        return r;
    }

    // ---------------------------------------------------------------- status

    // The two date formats are made once and given the city's zone when it changes: the tick runs every minute.
    private android.icu.text.SimpleDateFormat hijriFormat, hijriWeekday, hijriDay;
    private SimpleDateFormat gregFormat, gregYear;
    private String formatZone = "";

    /** Between sunrise and Maghrib in the screensaver's city (the prayer times', as the line under the greeting); null when not known. */
    private Boolean dayBySun(ConfigSnapshot cfg) {
        if (!Look.AUTO.equals(cfg.appearance())) return null;   // only the automatic look asks
        try {
            return "الغروب".equals(sa.urtv.home.tilawah.DayParts.now(this, cfg.placeFragment(), cfg.placeTicket()).sunLabel);   // «الغروب» is next: the sun is up
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The home in the light or the dark look; nothing is touched while the look stays the same. */
    /** the home's own colours now: the light or the dark, and «رملي»'s own pair when that look is chosen (Look.of) */
    private Look.Palette palette() { Look.Palette p = Look.of(lookNow, lightNow); return nightOn ? Look.night(p) : p; }
    /** the look applyLook last painted (a change of look repaints even when the light stays) */
    private String paletteLook = "";

    /** the focused favourite's ring: the material's (the look's focus colour or the chosen accent, in the focus style), kept by applyLook so a focus step reads two fields */
    private int trayRingColor = 0xFFFFFFFF, trayRingPx = FavBar.RING;
    private int trayRing() { return trayRingColor; }
    private int trayRingW() { return bar(trayRingPx); }

    /**
     * The veil over the photo (the look's scrim, top to bottom). LAYOUT.md §6 (the supervisor: the clock ≥ 3:1 against the photo behind it, measured): with
     * the big glass clock on, the band its digits stand in is veiled no more than Look.CLOCK_BAND, so the light's cream no longer greys the dark digits
     * (1.45:1 measured) and the dark's black no longer sinks them; the top and the bottom, where the words are, keep their veil.
     */
    private void paintScrim() {
        if (scrim == null) return;
        if (couch != null) {   // the scene's own dark, at the top and the bottom only, the same in light and dark (never a white wash over the photo)
            if (scrim.getBackground() != couch.shade) scrim.setBackground(couch.shade);   // it follows the scene by itself
            return;
        }
        if (tv != null) { if (scrim.getBackground() != tv.shade) scrim.setBackground(tv.shade); return; }
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Look.scrim(palette().scrim, bigClockOn)));
        shadeWords(350);
    }

    /** R-979: the words at the top over a photo as light as they are (or, in the light look, as dark): the veil a little stronger behind them, as much as this photo asks for (WordsShade) */
    private final WordsShade wordsShade = new WordsShade();

    private void shadeWords(long ms) {
        if (scrim == null || clockBlock == null) return;
        if (scrim.getForeground() != wordsShade) scrim.setForeground(wordsShade);
        Drawable d = wallFront.getDrawable();
        if (stage() != null || bigClockOn || scenesOn || !(d instanceof BitmapDrawable) || clockBlock.getWidth() == 0) { wordsShade.none(); return; }   // the other looks measure their own; the big glass clock wants its band thin (paintScrim)
        List<WordsPlan.Line> lines = new ArrayList<>();
        float k = 1920f / getResources().getDisplayMetrics().widthPixels;
        int[] at = new int[2], page = new int[2];
        hero.getLocationInWindow(page);   // the home's first screen, wherever the page is scrolled to now
        for (TextView t : sport != null ? new TextView[] {sport.words, sport.prayer, sport.clock} : new TextView[] {greeting, weatherLine, clock, ampm, date, zoneLine, prayerLine}) {
            if (t.getVisibility() != View.VISIBLE || !(t.getParent() instanceof View) || t.getWidth() == 0 || t.length() == 0) continue;
            t.getLocationInWindow(at);
            int l = Math.round((at[0] - page[0]) * k), top = Math.round((at[1] - page[1]) * k), air = Math.round(t.getHeight() * k / 6f);
            lines.add(new WordsPlan.Line(l, top + air, l + Math.round(t.getWidth() * k), top + Math.round(t.getHeight() * k) - air, t.getCurrentTextColor(), t == clock || sport != null && t == sport.clock ? WordsPlan.DIGITS : WordsPlan.WORDS));
        }
        wordsShade.ask(handler, ((BitmapDrawable) d).getBitmap(), lines.toArray(new WordsPlan.Line[0]), palette().scrim, GlassStyle.dimPercent() / 100f, Motion.move(this) == 0 ? 0 : ms);
    }

    private boolean relightOwed;
    /** the apps' tiles made again in the new light; while they are being arranged it waits for the end of it (R-635: a new build throws the unsaved order away) */
    private void relight() {
        relightOwed = edit != null || appsEdit != null;
        if (!relightOwed) buildApps();
    }

    private void applyLook(boolean light) {
        GlassSource.setHomeLight(this, light);   // «تلقائي» on the other screens follows the home (kept only when it changes)
        String key = lookNow + "|" + GlassStyle.barPercent() + "|" + GlassStyle.dimPercent() + "|" + GlassStyle.focusStyle() + "|" + GlassStyle.of(lookNow, false).accent + "|" + GlassStyle.materialKey();   // a touch of «اللون والتحكم» repaints too
        if (stage() != null) key += (tv != null ? "|tvos" : "|couch") + light;
        if (nightOn) key += "|night";
        final boolean cardsLight = light;
        if (stage() != null) { if (ownLight() != light) { ownLight(light); handler.post(this::relight); } light = false; }   // LAYOUT.md §10: only its glass turns light; the photo, the clock and the words over it stay
        if (light == lightNow && key.equals(paletteLook)) return;
        applyGlowMode();
        if (stage() != null) ownLight(cardsLight);   // R-1420: the cards' own glass may be another one: they and their words are drawn again
        boolean lightTurned = light != lightNow;
        if (asideGround != null) GlassSource.behindBox(this, getWindow().getDecorView());   // R-981: a look kept in the panel may turn the light of what stands round the smaller home too
        lightNow = light;
        paletteLook = key;
        Look.Palette p = palette();
        clock.setTextColor(p.text);
        title.setTextColor(p.ink);
        title.setShadowLayer(dp(18), 0, 0, p.titleShadow);
        if (zoomName != null) zoomLabel(light);
        for (GradientDrawable e : tileEdges) e.setStroke(Math.max(1, bar(1.5f)), tileEdge(light));
        if (lightTurned) handler.post(this::relight);   // LAYOUT.md §5, §8: the gear, «كل التطبيقات» and the monograms are in the light's own ink: made again once, after this repaint
        SceneHome scenes = sceneHome;   // LAYOUT.md: the big clock reads on the light veil too (only while the layer exists)
        if (scenes != null) scenes.light(light);
        PhotoGlass photoClock = photoGlass;
        if (photoClock != null) photoClock.light(light);
        for (TextView t : new TextView[]{weatherLine, date, prayerLine}) t.setTextColor(p.soft);
        for (TextView t : new TextView[]{greeting, ampm, zoneLine, appsLabel}) t.setTextColor(p.gold);
        for (TextView t : new TextView[]{greeting, weatherLine, clock, ampm, date, zoneLine, prayerLine}) t.setShadowLayer(dp(3), 0, dp(1), p.shadow);
        sportInk();
        for (TextView t : gridLabels) t.setTextColor(p.ink);
        for (TextView t : tvNames) { t.setTextColor(p.gold); rowHalo(t); }
        for (TextView t : kindNames) { t.setTextColor(p.gold); rowHalo(t); }
        paintScrim();
        gridShade.setBackgroundColor(p.shade);
        boolean noGlass = DebugFlags.on(this, "traynoglass");   // a tester's switch (dock.sh debug traynoglass): no fill and no line behind the tiles
        GlassStyle.Material m = GlassStyle.material(lookNow, light, GlassStyle.BAR);   // «توحيد المظهر»: the apps bar wears the home's one material, as the upper buttons and the cards do
        dockBand.setColor(noGlass ? 0 : m.fill);
        dockBand.setStroke(Math.max(1, bar(1)), noGlass ? 0 : m.line);
        glassBar.light(light);   // 4.5 «زجاجي»: the bar's tint follows the home's light
        trayRingColor = m.ring; trayRingPx = m.ringWidth;
        if (wallDimView != null) wallDimView.setAlpha(GlassStyle.dimPercent() / 100f);
        shadeWords(350);
        for (View c : dockCards) { GradientDrawable r = ringByCard.get(c); if (r != null) r.setStroke(trayRingW(), trayRing()); }
        if (homeCard != null) { homeCard.look(lookNow); homeCard.light(light); if (stage() != null) homeCard.light(cardsLight); homeCard.photo(); if (resumed) homeCard.refresh(); }   // the cards' page takes the new material now (its address changed), not at the next return   // the football home's widgets: the same light or dark glass
        updateNetIcon();   // its colour is the look's secondary ink
        paintAdhanBar();
    }

    // ---------------------------------------------------------------- «الوضع البسيط» (CleanMode)

    private boolean cleanOwn;   // the mode is on, and it is 4.3's mask over the person's own look (CleanKeep.masks)
    private boolean cleanShown, cleanAsked;   // the mask is on the screen now; this screen is being built again for the other home

    /** the switch or what stays was changed (its page, the computer): drawn now when the home is in front, else at the return */
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener simpleChanged = (p, key) -> handler.post(() -> { if (this.resumed && !isDestroyed()) updateClock(); });

    /**
     * «الوضع البسيط»: the home is a clock and a few apps, as a mask over what is there (nothing is deleted or written over). The clock, the background and the apps' row come from
     * ConfigSnapshot.simple; here the rest is hidden: the buttons, the greeting, the notices, the extra rows and every card (their pages are not even made). A screen is built for
     * one of the two homes (cleanShown, firstLook): the switch builds it again (updateClock), so off is the very home a start draws, not one put back piece by piece. Idempotent.
     */
    private boolean cleanWired;   // the arrows were set for what the mask leaves

    private void applyClean() {
        if (!cleanShown) return;
        java.util.Set<String> ticks = CleanMode.shownTicks(this);
        boolean gear = ticks.contains(CleanKeep.SETTINGS), wifi = ticks.contains(CleanKeep.WIFI), bar = cleanOwn || gear && centerPill != null && centerPill.getParent() == pillRow;
        boolean wire = pillBar != null && (pillBar.getVisibility() != (bar ? View.VISIBLE : View.GONE) || bar && centerPill != null && centerPill.getVisibility() != (gear ? View.VISIBLE : View.GONE) || !cleanWired);
        cleanWired = true;
        if (pillBar != null) { pillBar.lock(true); pillBar.setVisibility(bar ? View.VISIBLE : View.GONE); }   // the row stays closed: only the one button
        if (centerPill != null) {   // the control centre's button is the settings button here
            centerPill.setIcon(R.drawable.ic_settings);
            centerPill.setLabel(S.t("الإعدادات"));
            centerPill.setVisibility(gear ? View.VISIBLE : View.GONE);
        }
        for (View v : new View[] {phonePill, nowCard, weatherLine, zoneLine, nudge, tvRowsBox}) if (v != null) v.setVisibility(View.GONE);
        if (netIcon != null) netIcon.setVisibility(wifi ? View.VISIBLE : View.GONE);
        if (couch != null) couch.net(wifi && netIcon != null ? netIcon.getDrawable() : null, netShown == 0 ? NET_OFFLINE : 0);
        footballHeader();
        tvMinute(lastCfg);
        clearKindRows();
        if (homeCard != null) homeCard.hide(true);   // no card, and no page for one in memory
        if (couch != null) couch.row();
        refreshSideCards();   // review F122: nor the side cards
        if (wire) wireFocus();   // the mask just hid buttons that ▲ pointed to
        updateSimpleLines(lastCfg);
    }

    private SportTop sport;   // «الملعب»'s top line while that home is on, else null

    /** the football home is what shows: by what its page was made for, and before the first reading by what the settings say, so that nothing moves when it comes */
    private boolean sportNow() {
        if (cleanShown || stage() != null || homeCard == null) return false;
        if (homeCard.layoutRead()) return homeCard.footballChosen();
        ConfigSnapshot c = lastCfg;
        return c != null && c.fragment != null && "football".equals(c.homeLayout) && !c.partOff("matches") && !c.partOff("cards") && !"none".equals(c.panels());
    }

    /** «الملعب»: its own top line in place of the greeting, the clock and the date (they stay laid out and unseen, as in «كنبة»: the minute's text is read from them); the tray 40 lower */
    private void sportTop() {
        boolean want = sportNow();
        if (want != (sport != null)) {
            FrameLayout header = (FrameLayout) clockBlock.getParent();
            if (want) {
                sport = new SportTop(this, header, pillBar, dp(Pill.HEIGHT), font("regular"), font("medium"));
                sportInk();
            } else {
                sport.remove(dp(4));   // LAYOUT.md: as buildHeader has it
                sport = null;
            }
            clockBlock.setVisibility(want || stage() != null ? View.INVISIBLE : View.VISIBLE);
            couchTray();
            shadeWords(0);
            if (homeCard != null) handler.post(homeCard::fit);
        }
        if (sport == null) return;
        pillBar.beside(sport.line);
        if (lastCfg != null) sport.tick(clock.getText(), ampm.getVisibility() == View.VISIBLE ? ampm.getText() : "", greeting.getText(), greetingLine.now(lastCfg));
    }

    private void sportInk() {
        Look.Palette p = palette();
        if (sport != null) sport.ink(p.text, p.soft, p.shadow, dp(3), dp(1));
    }

    private int sportAsked;

    /** the next prayer beside the greeting: read off the UI thread (it asks the screensaver for the place), on the minute */
    private void sportPrayer(ConfigSnapshot cfg) {
        final int asked = ++sportAsked;
        if (sport == null) return;
        if (cfg.partOff("prayer") || Dock.prefs(this).getBoolean(SportChoice.NO_PRAYER, false)) { sport.prayer(""); return; }
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final String line = sa.urtv.home.tilawah.NowPlaying.nextPrayer(app);
            runOnUiThread(() -> { if (asked == sportAsked && sport != null && !isDestroyed()) sport.prayer(line == null ? "" : arabicDigits(line)); });
        }, "sport-prayer").start();
    }

    /** OK on a card of «الملعب»: the games' page on that game, league or the choice of a team */
    private void sportOpen(String what) {
        if (cleanShown) return;   // «الوضع البسيط»: no way into the games page
        Intent games = new Intent(MainActivity.this, MatchesActivity.class);
        if (what.startsWith("event:")) games.putExtra(MatchesActivity.EXTRA_EVENT, what.substring(6));
        else if (!what.isEmpty()) games.putExtra(MatchesActivity.EXTRA_VIEW, what);
        guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t("المباريات"), () -> launch(games));   // our own page: no app of the lists
    }

    /** R-1098 OK held on a card of «الملعب» (or the settings' row, over the big game): what can be changed there, in the menu every app has; kids mode changes nothing, the menu's lock asks first */
    private void sportMenu(View card, String which, String leagues) {
        if (Parental.state(this).kids || cleanShown) return;
        guarded(ParentalPolicy.MENU, null, S.t("بطاقاتك"), () -> {
            if (sport == null || !card.isAttachedToWindow() || card.getVisibility() != View.VISIBLE) return;
            final android.content.SharedPreferences p = Dock.prefs(this);
            final String hidden = SportChoice.hidden(p.getString(SportChoice.HIDE, ""));
            final String[] offer = leagues.isEmpty() ? new String[0] : leagues.split(";");
            final boolean noPrayer = p.getBoolean(SportChoice.NO_PRAYER, false), noTeam = homeCard != null && homeCard.footballTarget(FootballFocus.PK) != null;
            List<MenuBox.Line> rows = new ArrayList<>();
            for (int line : SportChoice.menu(which, hidden, offer.length, lastCfg != null && !lastCfg.partOff("prayer"), noPrayer)) switch (line) {
                case SportChoice.CHANGE_TEAM: rows.add(new MenuBox.Line(R.drawable.ic_matches, noTeam ? S.t("اختر فريقك") : S.t("غيّر فريقك"), () -> sportOpen("pick"))); break;
                case SportChoice.PICK_LEAGUE: rows.add(new MenuBox.Line(R.drawable.ic_matches, S.t("غيّر الدوري"), () -> sportLeagues(card, offer))); break;
                case SportChoice.HIDE_THIS: rows.add(new MenuBox.Line(R.drawable.ic_hide, S.t("أخفِ هذه البطاقة"), () -> { sportKeep(SportChoice.HIDE, SportChoice.with(hidden, which, true)); toast(S.t("اختفت. وترجّعها بضغطة طويلة على أي بطاقة")); })); break;
                case SportChoice.BACK_LV: rows.add(new MenuBox.Line(R.drawable.ic_restart, S.t("رجّع بطاقة المباريات"), () -> sportKeep(SportChoice.HIDE, SportChoice.with(hidden, FootballFocus.LV, false)))); break;
                case SportChoice.BACK_TB: rows.add(new MenuBox.Line(R.drawable.ic_restart, S.t("رجّع بطاقة الترتيب"), () -> sportKeep(SportChoice.HIDE, SportChoice.with(hidden, FootballFocus.TB, false)))); break;
                default: rows.add(new MenuBox.Line(noPrayer ? R.drawable.ic_restart : R.drawable.ic_hide, noPrayer ? S.t("أظهر الصلاة القادمة") : S.t("أخفِ الصلاة القادمة"), () -> { p.edit().putBoolean("sport_prayer_off", !noPrayer).apply(); if (lastCfg != null) sportPrayer(lastCfg); }));
            }
            cardMenu(card, rows, 0);
        });
    }

    /** the table's league: the one of the big game (as it always was), or one of the followed */
    private void sportLeagues(View card, String[] offer) {
        if (sport == null || !card.isAttachedToWindow()) return;
        final String now = SportChoice.league(Dock.prefs(this).getString(SportChoice.LEAGUE, ""));
        List<MenuBox.Line> rows = new ArrayList<>();
        rows.add(new MenuBox.Line(R.drawable.ic_matches, S.t("دوري المباراة الكبيرة"), () -> sportKeep(SportChoice.LEAGUE, "")));
        int at = 0;
        for (String o : offer) {
            final String[] l = o.split(",", 2);
            if (l.length < 2 || SportChoice.league(l[0]).isEmpty()) continue;
            if (l[0].equals(now)) at = rows.size();
            rows.add(new MenuBox.Line(R.drawable.ic_matches, Uri.decode(l[1]), () -> sportKeep(SportChoice.LEAGUE, l[0])));
        }
        cardMenu(card, rows, at);
    }

    /** kept (nothing kept is the home as it always was), and drawn at once */
    private void sportKeep(String key, String v) {
        android.content.SharedPreferences.Editor e = Dock.prefs(this).edit();
        if (v.isEmpty()) e.remove(key);
        else if (SportChoice.LEAGUE.equals(key)) e.putString("sport_league", v);
        else e.putString("sport_hide", v);
        e.apply();
        if (homeCard != null) homeCard.fit();
    }

    /** the settings' «بطاقاتك» on this look: the menu over the big game, once its cards are here (a cold start takes some seconds) */
    private void sportFromSettings(int tries) {
        if (isDestroyed()) return;
        if (tries <= 0) { if (resumed && hasWindowFocus()) openCards(0); return; }   // R-1128: its cards did not come: the page of the cards, which says why, never nothing
        if (!resumed || sport == null || !hasWindowFocus() || homeCard == null || !homeCard.sportMenu()) { handler.postDelayed(() -> sportFromSettings(tries - 1), 500); return; }
        View game = homeCard.footballTarget(FootballFocus.MT);
        if (game != null) game.requestFocus();
    }

    /** The football home has its own top line (sportTop), so the greeting and its weather line are not shown there. */
    private void footballHeader() {
        if (greeting == null) return;
        sportTop();
        if (cleanShown) {   // «الوضع البسيط»: the greeting only when the person kept it, never its weather line (the new look has the weather in the clock's line)
            greeting.setVisibility(CleanMode.shownTicks(this).contains(CleanKeep.GREETING) ? View.VISIBLE : View.GONE);
            weatherLine.setVisibility(View.GONE);
            return;
        }
        boolean football = sport != null;
        // R-989: «صورة فقط» says «ولا تحية»: with the big glass clock (new in 4.4) and «التحية والطقس» off, no greeting stands either; the plain clock keeps its short one, as always
        boolean alone = lastCfg != null && !lastCfg.greetingOn && "glass".equals(lastCfg.homeClock);
        greeting.setVisibility(football ? View.GONE : View.VISIBLE);
        if (alone) greeting.setVisibility(View.GONE);
        if (football) weatherLine.setVisibility(View.GONE);
    }

    /**
     * The minute tick. P3: the screensaver's settings are read off the UI thread (a cross-process query that starts its process again when the TV killed it), one read at a time, and
     * the tick runs with them when they come; the first tick of this screen reads at once (nothing is drawn yet). A tick asked while one is being read is that one.
     */
    private boolean clockReading, clockFirstDone;

    /**
     * R-771: another app that holds the answer (the screensaver's process starting for ever, stuck or frozen by the TV) must not hold the time: when the minute has
     * moved and nothing was drawn for it, it is drawn from the last answer this process has. The answer that comes later is drawn as always.
     */
    private static final long CLOCK_LATE_MS = 2_000;
    private final Runnable clockLate = () -> {
        if (isDestroyed() || isFinishing() || !this.resumed || !ClockTick.redraw(true, clockDrawnAt, System.currentTimeMillis())) return;
        ConfigSnapshot known = ConfigSnapshot.known();
        updateClock(known != null ? known : ConfigSnapshot.ui(this));
    };

    private void updateClock() {
        if (!clockFirstDone) {
            clockFirstDone = true;
            // 4.3.4 QA-1: a home made again (a language change, recreate) draws at once from the answer this process already has, and the
            // fresh read below goes off the UI thread; only the process's very first draw asks the screensaver here (nothing is on screen yet)
            ConfigSnapshot known = ConfigSnapshot.known();
            // 4.4 QA-11: a cold process draws this once from the last real answer kept on disk (marked old, never a query); the read below follows at once
            updateClock(known != null ? known : ConfigSnapshot.ui(this));
        }
        if (clockReading) clockLate.run();
        if (clockReading) return;
        clockReading = true;
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final ConfigSnapshot got = ConfigSnapshot.read(app);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        clockReading = false;
                        if (!isDestroyed() && !isFinishing()) updateClock(got);
                    }
                });
            }
        }, "home-config").start();
    }

    /**
     * 4.3.3 «الآفاق» (the owner's choice in «المظهر ← الواجهة»): the scene and its big glass clock take the place of the photo and of the
     * header's clock (the greeting, the date and the rest of the home stay as they are); any other layout: the home as it was.
     */
    /** «الساعة: زجاجية» as drawn now: the setting, but never while cards show (in any layout they can cover part of it) */
    static boolean glassClock(String homeClock, boolean cardsShown, boolean inRow) { return GlassClockRule.glass(homeClock, cardsShown, inRow); }

    private boolean sceneBlank;   // no scene could be drawn: the wall photos are shown under the scene layer (SceneHome.Backdrop)

    /**
     * The layout is «كنبة» (or no longer): its whole look made or taken away (CouchHome), before anything of this tick is drawn. The old header (the greeting's
     * column with the small clock) stays laid out and unseen under it: the minute's text is read from it. «tvOS» (TvosHome) the same way; from one of the two
     * to the other the first is taken away whole, its last picture staying as a photo until the new one's is there.
     */
    private boolean couchTick(ConfigSnapshot cfg) {
        boolean want = "couch".equals(cfg.homeLayout), wantTv = "tvos".equals(cfg.homeLayout);
        final int aside = want ? CouchPlan.aside(cfg.cardsPlace, cfg.simple ? 0 : cfg.cards().size(), Dir.rtl()) : 0;
        boolean moved = want && couch != null && !(couch.place.equals(cfg.cardsPlace) && couch.aside == aside && couch.room.sameScene(cfg.room()));   // «ترتيب الشاشة»: another place for the cards, the look made again for it
        if (hero == null || sceneBackdrop == null || want == (couch != null) && wantTv == (tv != null) && !moved) return false;
        if (couch != null && (wantTv || moved) || tv != null && want) { ownLeave(cfg); sceneFrom = null; }
        if (want || wantTv) {
            if (sceneHome != null) {   // its last picture stays, as a photo, until the first one of this look is whole: never a black home between the two
                Bitmap last = sceneHome.picture();
                sceneHome.shutdown();
                sceneBackdrop.removeView(sceneHome);
                sceneHome = null;
                scenesOn = false;
                photoStays(last);
                if (!"scenes".equals(cfg.homeBg)) nextWallpaper();   // couchMinute sees no change of the background, so the home's own photo is asked for here
            }
            if (photoGlass != null) { photoGlass.shutdown(); sceneBackdrop.removeView(photoGlass); photoGlass = null; }
            sceneBlank = false;
            if (wantTv) tvEnter(); else couch = new CouchHome(this, hero, sceneBackdrop, sceneBackdrop.indexOfChild(wallFront) + 1, font("light"), font("regular"), font("medium"), cfg.cardsPlace, aside, cfg.room(), new CouchHome.Host() {
                @Override public void photos(boolean wanted) { couchPhotos(wanted); }
                @Override public void digitsMoved() { if (couch != null && pillBar != null) pillBar.digits(couch.stage.digits()); }
                @Override public void rowChanged() { handler.post(() -> { if (couch == null || isDestroyed()) return; if (homeCard != null) homeCard.fit(); if (dockRow != null) relayDock(); fitTray(); wireFocus(); }); }
                @Override public int cards() { return homeCard == null || cleanShown ? 0 : homeCard.shownCards(); }
                @Override public void ground(View host, CardGlass glass, float[][] cards) { if (homeCard != null) homeCard.ground(host, glass, cards); }
            });
            if (couch != null) { couch.noticeIn(nudge); couchAway(scroll.getScrollY()); }
            stage().night(nightOn);   // R-638: before its first photo, or that one has the day's glass and words
            Drawable d = wallFront.getDrawable();
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) stage().wall(((BitmapDrawable) d).getBitmap());
            else if (LightStart.on()) stage().alone();   // R-765: no photo comes
        } else ownLeave(cfg);
        clockBlock.setVisibility(want || wantTv ? View.INVISIBLE : View.VISIBLE);
        if (wantTv) { pillBar.digits(null); pillBar.at(TvosPlan.BAR, TvosPlan.SIDE + TvosPlan.CLOCK_GAP + 90, TvosPlan.TOP); }   // beside its clock: TvosHome says where as the clock's width is known
        else { RoomPlan r = cfg.room(); pillBar.at(r.button(), r.side(), r.buttonTop()); }
        pillBar.couch(want ? couch.glass : wantTv ? tv.glass : null, centerPill, want ? couch.date : null, sh());
        boolean middle = want && couch.room.natural;   // R-1673: the greeting and the date are both in the middle
        pillBar.over(middle ? couch.hello : null);
        pillBar.clearOf(middle ? couch.date : want ? couch.hello : wantTv ? tv.pill : clockBlock);
        bigClockOn = want;
        paletteLook = "";   // every colour again
        if (sideCards != null) sideCards.drop();
        updateHomeNudge(false);
        if (homeCard != null) handler.post(homeCard::fit);
        return true;
    }

    /** «كنبة» or «tvOS» is taken away: its last picture stays as a photo */
    private void ownLeave(ConfigSnapshot cfg) {
        Bitmap last = stage().picture();
        boolean photo = wallFront.getDrawable() != null;
        if (couch != null) couch.shutdown(); else tvLeave();
        if (homeCard != null) homeCard.ground(null, null, new float[0][]);
        couch = null;
        tv = null;
        scenesOn = false;
        photoStays(last);
        Drawable d = wallFront.getDrawable();
        if ("scenes".equals(cfg.homeBg)) sceneFrom = last != null ? last : d instanceof BitmapDrawable ? ((BitmapDrawable) d).getBitmap() : null;   // for the scene layer sceneTick makes now
        else if (!photo) nextWallpaper();
    }

    /** «tvOS» (LAYOUT.md §11): its views, the page's one card, the apps a step down in the tray's own cells (their first row looks in at the screen's foot) */
    private void tvEnter() {
        tv = new TvosHome(this, hero, sceneBackdrop, sceneBackdrop.indexOfChild(wallFront) + 1, font("regular"), font("medium"), new TvosHome.Host() {
            @Override public void photos(boolean wanted) { couchPhotos(wanted); }
            @Override public void ground(View host, CardGlass glass, float[][] cards) { if (homeCard != null) homeCard.ground(host, glass, cards); }
            @Override public void clockMoved(int side) { if (tv != null && pillBar != null) { pillBar.at(TvosPlan.BAR, side, TvosPlan.TOP); keepNudgeClear(); } }
        });
        homeCard.around(tv);
        cols = TvosPlan.tiles();
        appsGrid(bar(TvosPlan.SIDE + TvosPlan.TRAY_X), -bar(1080 - TvosPlan.ROW2_TOP), bar(TvosPlan.TRAY_X));
    }

    private void tvLeave() {
        homeCard.around(null);
        tv.shutdown();
        cols = getResources().getInteger(R.integer.columns);
        appsGrid(dp(68), 0, bar(FavBar.PAD_SIDE));
    }

    /** the apps under the first screen: their sides, how far they reach up into it, and the inner sides of the rows between */
    private void appsGrid(int side, int up, int inner) {
        ((ViewGroup.MarginLayoutParams) tvRowsBox.getLayoutParams()).topMargin = up;
        tvRowsBox.setPadding(inner, 0, inner, 0);
        kindRowsBox.setPadding(inner, 0, inner, 0);
        for (View v : new View[] {appsLabel, grid}) {
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            p.leftMargin = p.rightMargin = side;
        }
        tvRowsBox.requestLayout();
    }

    /** «tvOS»: the focused tile grows on its place with a shadow, no ring; its name under the tray only where its picture does not say it */
    private void tvFocus(View v, boolean has) {
        float s = has ? TvosPlan.FOCUS : 1f;
        scaleSprings.remove(v);
        v.animate().scaleX(s).scaleY(s).translationZ(has ? dp(2 * GlowLook.LIFT_DP) : 0).setInterpolator(Motion.ease()).setStartDelay(0)
                .setDuration(Motion.move(this) == 0 || !motionOn() ? 0 : TvosPlan.FOCUS_MS).withEndAction(has ? this::placeName : null).start();
        if (!has) return;
        lastFocusedId = v.getId();
        nameCard = v;
        fadeGlow(1f);
        glideTo(0);
        placeName();
    }

    /** the name under the tray stands on the bare photo: a small dark ground of its own in «tvOS» */
    private void nameBack() {
        if (nameOver()) return;
        boolean want = tv != null;
        if (want == (zoomName.getBackground() != null)) return;
        GradientDrawable g = null;
        if (want) { g = new GradientDrawable(); g.setCornerRadius(bar(14)); g.setColor(TvosPlan.NAME_BACK); }
        zoomName.setBackground(g);
        zoomName.setPadding(want ? bar(12) : 0, want ? bar(2) : 0, want ? bar(12) : 0, want ? bar(7) : 0);   // under: the dots of a last ي
    }

    private void ownStart() { if (couch != null) couch.stage.start(); if (tv != null) tv.start(); }
    private boolean ownLight() { return couch != null ? couch.light() : tv != null && tv.light(); }
    private void ownLight(boolean on) { if (couch != null) couch.light(on); if (tv != null) tv.light(on); }

    /** the way of the apps' row: the two looks have their own, whatever the other looks' is */
    private String ownWay(ConfigSnapshot cfg) { return couch != null ? FavBar.ICONS : tv != null ? FavBar.SQUARES : FavBar.look(cfg.appsStyle); }

    private Bitmap sceneFrom;   // the picture «كنبة» left on the screen: the classic scenes begin over it

    /** the photos' two layers show again; with none in them, {@code last} (a scene's picture; null: none) stands there until the next photo is ready */
    private void photoStays(Bitmap last) {
        wallBack.setVisibility(View.VISIBLE);
        wallFront.setVisibility(View.VISIBLE);
        if (wallFront.getDrawable() != null || last == null) return;
        wallFront.animate().cancel();
        wallFront.setImageBitmap(last);
        wallFront.setAlpha(1f);
    }

    /** {it is night by the city's Maghrib and Fajr, there is fog}: only what the two settings ask */
    private boolean[] sceneMood(ConfigSnapshot cfg) {
        boolean night = false, fog = false;
        if (cfg.sceneByTime) try {   // the city's Maghrib to its Fajr (the same prayer times as the adhan)
            sa.urtv.home.tilawah.DayParts d = sa.urtv.home.tilawah.DayParts.now(this, cfg.placeFragment(), cfg.placeTicket());
            long t = System.currentTimeMillis();
            night = t >= d.maghrib || t < d.fajr;
        } catch (RuntimeException ignored) { }
        if (cfg.sceneByWeather) {   // the greeting's last weather answer (kept 30 minutes; none while the greeting is off)
            android.content.SharedPreferences g = getSharedPreferences("greeting", MODE_PRIVATE);
            fog = System.currentTimeMillis() - g.getLong("at", 0) < 2 * 60 * 60 * 1000L && ScenePlan.fog(g.getInt("code", -1));
        }
        return new boolean[] {night, fog};
    }

    /** «كنبة»: no scene can be drawn, so the home's own photos under its clock (true); a scene is on the screen, whole, and nothing of them shows any more (false): only now do they go */
    private void couchPhotos(boolean wanted) {
        sceneBlank = wanted;
        scenesOn = !wanted;
        for (ImageView w : new ImageView[] {wallBack, wallFront}) { if (!wanted) w.setImageDrawable(null); w.setVisibility(wanted ? View.VISIBLE : View.INVISIBLE); }
        if (wanted) nextWallpaper(); else { handler.removeCallbacks(rotateWallpaper); wallGen++; wallKept = null; wallKeptKey = null; }
    }

    private String couchFace = "";
    private Calendar clockNow;   // the city's moment, as tick() read it

    /** «كنبة»'s minute: the scenes (or the home's own photos), the digits, the date and the greeting */
    private void couchMinute(ConfigSnapshot cfg) {
        boolean on = "scenes".equals(cfg.homeBg) && !LightStart.on();   // R-715: a light start has no scene
        if (couch != null) couch.stage.setTime(couchFace = AdhanBar.clock(this, cfg, clockNow));
        stage().set(on, cfg.scenePacks, cfg.still ? CouchShow.HOLD : ScenePlan.stay(cfg.sceneStay));
        if (on) { boolean[] m = sceneMood(cfg); stage().mood(cfg.sceneByTime, m[0], cfg.sceneByWeather, m[1]); }
        if (on != scenesOn && !(on && sceneBlank)) {
            scenesOn = on;
            sceneBlank = false;
            if (on) { handler.removeCallbacks(rotateWallpaper); wallGen++; }   // no other photo; the one that shows stays, with its clock, until the first scene is whole (couchPhotos)
            else { for (ImageView w : new ImageView[] {wallBack, wallFront}) w.setVisibility(View.VISIBLE); nextWallpaper(); }   // under the scene, which leaves once the photo and its clock are whole (CouchStage.wall)
        }
        if (resumed) ownStart();
    }

    /** «tvOS»'s minute: its clock and its temperature (none under «الوضع البسيط»), and the page is asked again where its words are */
    private void tvMinute(ConfigSnapshot cfg) {
        if (tv == null) return;
        tv.tick(clock.getText(), cleanShown || cfg == null ? null : greetingLine.now(cfg));
        if (resumed) homeCard.minute();
    }

    /** R-1042: where the cards are is known only once their address was read (on a thread): the big clock's rule is asked again then, not at the next minute */
    private void clockByCards() {
        if (isDestroyed() || lastCfg == null || stage() != null || !"glass".equals(lastCfg.homeClock)) return;
        ampm.setVisibility(lastCfg.clock24() ? View.GONE : View.VISIBLE);   // as the minute does before it (updateClock): the big clock hides it, the small one needs it
        sceneTick(lastCfg);
    }

    private void sceneTick(ConfigSnapshot cfg) {
        boolean on = "scenes".equals(cfg.homeBg);   // 4.4 «الخلفية ← الآفاق» (any layout); the glass clock is «الساعة»'s own choice
        // 4.4 the owner (sweep 2, option 2; sweep 3: every layout): the cards (the couch strip under the clock, or the box beside it, which can reach
        // the glass clock's box) would sit over the glass clock, so while any card shows the header's regular clock takes its place (the scene stays);
        // the glass clock comes back when the cards are off. Read every minute (updateClock).
        boolean glass = glassClock(cfg.homeClock, homeCard != null && homeCard.shownCards() > 0, homeCard != null && homeCard.inRow());
        if (sport != null) glass = false;   // «الملعب» has its clock in the top line, and its cards where the glass one stands
        photoGlassTick(cfg, !on && glass);
        if (!on && sceneHome == null && !scenesOn) return;   // the home as it was (the default): nothing of the scenes is made, read, timed or downloaded
        if (on && sceneHome == null && nightGen >= 0 && wallFront.getDrawable() instanceof BitmapDrawable) sceneFrom = ((BitmapDrawable) wallFront.getDrawable()).getBitmap();   // the morning after «صور ليلية»: over its photo
        if (on && sceneHome == null) {   // chosen: the layer is made now, over the photos and under the dimming and the scrims
            sceneBlank = false;   // review F111: a new layer starts not blank
            sceneHome = new SceneHome(this, Ram.tier(this), font("display"));
            sceneHome.light(lightNow);   // LAYOUT.md: a light home from its first frame
            if (sceneFrom != null) { sceneHome.stand(sceneFrom); sceneFrom = null; }
            sceneHome.backdrop(new SceneHome.Backdrop() {   // 4.4 beta 4: no scene draws: the wall photos instead of a black home
                @Override public void turned() { sceneGlass(); }
                @Override public void blank() { sceneBlank = true; scenesOn = false; wallBack.setVisibility(View.VISIBLE); wallFront.setVisibility(View.VISIBLE); nextWallpaper(); }
                @Override public void drawn() { sceneBlank = false; scenesOn = true; wordsShade.none(); handler.removeCallbacks(rotateWallpaper); wallGen++; for (ImageView w : new ImageView[] {wallBack, wallFront}) { w.setImageDrawable(null); w.setVisibility(View.INVISIBLE); } }
            });
            sceneBackdrop.addView(sceneHome, sceneBackdrop.indexOfChild(wallFront) + 1, new FrameLayout.LayoutParams(-1, -1));
        }
        if (on) {
            sceneHome.set(true, cfg.scenePacks, ScenePlan.stay(cfg.sceneStay), homeCard != null && homeCard.shownCards() > 0 && !homeCard.inRow(), homeCard != null && homeCard.inRow(), Dir.rtl(), glass);   // «كنبة»: the cards are under it, the clock in the middle
            boolean[] mood = sceneMood(cfg);
            sceneHome.mood(cfg.sceneByTime, mood[0], cfg.sceneByWeather, mood[1]);
        } else if (sceneHome != null) {   // turned off: the layer goes whole (its views, its pictures, its timer and its thread)
            if (nightOn) photoStays(sceneHome.picture());   // «صور ليلية»: the scene stays as a photo until the dark one is here, never a black home between
            sceneHome.shutdown();
            sceneBackdrop.removeView(sceneHome);
            sceneHome = null;
            sceneBlank = false;   // review F111: the layer is gone, so is its blank
        }
        if (on != scenesOn && !sceneBlank) {   // (blank: the wall photos stand in until a scene draws)
            scenesOn = on;
            if (on) {   // the ordinary photos let go: no rotation, a photo on its way is not shown, the two layers emptied
                wordsShade.none();   // and what the last one asked for behind the words (R-1016)
                handler.removeCallbacks(rotateWallpaper);
                wallGen++;
                for (ImageView w : new ImageView[] {wallBack, wallFront}) w.setImageDrawable(null);
            } else nextWallpaper();   // back to the home as it was: its photo again
        }
        int show = on && !sceneBlank ? View.INVISIBLE : View.VISIBLE;   // INVISIBLE: the header keeps its size, nothing under it moves
        boolean bigClock = glass;   // the glass clock (the scene's, or the photo's) takes the header clock's place; with «الساعة: عادية» the header clock stays
        clock.setVisibility(bigClock ? View.INVISIBLE : View.VISIBLE);
        if (bigClock) ampm.setVisibility(View.INVISIBLE);
        liftDate(bigClock);
        wallBack.setVisibility(show);
        wallFront.setVisibility(show);
        if (on) { sceneHome.setTime(clock.getText()); if (resumed) sceneHome.start(); }
    }

    /**
     * 4.4 «الساعة: زجاجية خلف الصورة» with «الخلفية: صوري وحزم الصور»: the big glass clock over the photo, and the photo's scenery over the clock when
     * it is one of ours with a cut-out (never «الحرمين», never the person's own). With «الساعة: عادية» (the default) nothing of it exists.
     */
    private void photoGlassTick(ConfigSnapshot cfg, boolean want) {
        if (!want) {
            if (photoGlass == null) return;   // the default: nothing made, read or downloaded
            photoGlass.shutdown();
            sceneBackdrop.removeView(photoGlass);
            photoGlass = null;
            clock.setVisibility(View.VISIBLE);   // the header clock back (sceneTick sets it again when the scenes are on)
            liftDate(false);
            return;
        }
        boolean cards = homeCard != null && homeCard.shownCards() > 0 && !homeCard.inRow();   // «كنبة»: the cards are in the strip under it, the clock in the middle
        boolean row = homeCard != null && homeCard.inRow();
        if (photoGlass == null) {   // over the two photo layers (showWallpaper keeps them at 0 and 1), under the dimming and the scrims
            photoGlass = new PhotoGlass(this, Ram.tier(this), font("display"));
            photoGlass.light(lightNow);
            photoGlass.onZoom(this::zoomWall);
            sceneBackdrop.addView(photoGlass, sceneBackdrop.indexOfChild(wallFront) + 1, new FrameLayout.LayoutParams(-1, -1));
            photoGlass.place(cards, Dir.rtl(), row);
            Drawable d = wallFront.getDrawable();
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) photoGlass.show(((BitmapDrawable) d).getBitmap(), wallShownKey, NetGate.allowed(resumed, NetGateAndroid.displayOn(this)));
        } else photoGlass.place(cards, Dir.rtl(), row);
        photoGlass.setTime(clock.getText());
        clock.setVisibility(View.INVISIBLE);
        ampm.setVisibility(View.INVISIBLE);
        liftDate(true);
    }

    /**
     * 4.4 the owner (the date ran into the big clock's «2»): while the big glass clock takes the header clock's place, the lines under the header
     * clock (the date, the zone, the prayer) move up into its empty row, clear of the big digits; the header keeps its size (nothing else moves)
     */
    private boolean bigClockOn;   // the big glass clock is on the screen (the scenes' or the photo's): the cards' strip stays clear of its digits

    private void liftDate(boolean up) {
        if (up != bigClockOn) { bigClockOn = up; if (homeCard != null) handler.post(homeCard::fit); paintScrim(); }   // the strip moves clear of the digits (or back); the veil's middle (paintScrim)
        if (clock == null || date == null) return;
        if (!liftWatch) {   // 4.4 beta 2 (the owner's TV, build 574: the date drawn over «مساء الخير»): the lift is measured again whenever the lines
            liftWatch = true;   // above it move (the weather line coming, going or wrapping, the greeting row): a lift measured once went stale
            View.OnLayoutChangeListener again = (v, l, t, r, b, ol, ot, or, ob) -> { if (t != ot || b != ob) applyLift(); };
            date.addOnLayoutChangeListener(again);
            clock.addOnLayoutChangeListener(again);
        }
        if (up && clock.getHeight() == 0) clock.post(this::applyLift); else applyLift();
    }

    private boolean liftWatch;

    /** the lines under the header clock at the clock's own row while the big clock is on (never above it: the greeting and the weather stay clear), else in place */
    private void applyLift() {
        if (clock == null || date == null || stage() != null) return;   // «كنبة» has its own date over the digits (CouchHome)
        // 4.4 beta 4 (the tester, build 629, «بدون» as the home card: the date drawn over «مساء الخير» and the Wi-Fi icon): the clock is in its own row
        // (clockRow), the date in the column: the clock's top in the column's own measure is its row's top plus its own, never its own alone (that was 0, so
        // the date went up to the top of the column, over the greeting)
        int clockTop = (clock.getParent() instanceof View ? ((View) clock.getParent()).getTop() : 0) + clock.getTop();
        float dy = bigClockOn ? -Math.max(0, date.getTop() - clockTop) : 0f, dx = 0f;
        // 4.4 beta 4 (the owner: «كنبة» as couch-tv): with the big clock and the cards in their row, the date sits centred just above the digits
        // (couch-tv's date over its clock); the zone and prayer lines follow it. Anything else: the lift as before, no sideways move.
        // 4.4 beta 4 (the tester, build 654, «كنبة» with «بدون»: the date went up into the weather's column, one line under «الشروق»): the big clock is
        // in the same box with no card, so the date sits over it the same way
        if (bigClockOn && homeCard != null && (homeCard.inRow() || homeCard.couch()) && date.getWidth() > 0) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int[] box = ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, false, Dir.rtl());
            int[] at = new int[2];
            date.getLocationInWindow(at);
            float x0 = at[0] - date.getTranslationX(), y0 = at[1] - date.getTranslationY();   // where the date is laid out, before any move
            dx = (box[0] + box[2]) / 2f - date.getWidth() / 2f - x0;
            // LAYOUT.md §2 (the supervisor, round 1: «بتوقيت الرياض» ran into the digits): the whole stack under the date (the zone, the prayer line) ends
            // HomeGrid.GAP above the digits, not the date alone
            int stack = date.getHeight();
            for (View v : new View[] {zoneLine, prayerLine}) if (v != null && v.getVisibility() == View.VISIBLE && v.getParent() == date.getParent()) stack = Math.max(stack, v.getBottom() - date.getTop());
            dy = box[1] - stack - bar(HomeGrid.GAP) - y0;
            // LAYOUT.md §3 (the TV's large font, a user's report): the centred date grows toward the greeting's column on the same lines; it keeps
            // HomeGrid.ROW_GAP clear of it, moved toward the screen's middle (or the other way in English), never under it
            int[] near = greetLinesBeside(Math.round(y0 + dy), Math.round(y0 + dy + stack));
            if (near != null) {
                float left = x0 + dx, right = left + date.getWidth(), gap = bar(HomeGrid.ROW_GAP);
                if (Dir.rtl() && right > near[0] - gap) dx -= right - (near[0] - gap);
                else if (!Dir.rtl() && left < near[2] + gap) dx += near[2] + gap - left;
            }
        }
        // LAYOUT.md §3 (the TV's large font): with the big clock the stack must fit between the buttons' panel (16 under it) and the digits (12 over them);
        // when it does not, it is drawn smaller as one block (never under 0.75; its words stay whole), its bottom on the line over the digits
        float k = 1f;
        int stackH = 0;
        if (bigClockOn && homeCard != null && (homeCard.inRow() || homeCard.couch()) && date.getWidth() > 0 && pillBarBottom() > 0) {
            for (View v : new View[] {date, zoneLine, prayerLine}) if (v != null && v.getVisibility() == View.VISIBLE && v.getParent() == date.getParent()) stackH = Math.max(stackH, v.getBottom() - date.getTop());
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int[] box = ScenePlan.fixedBox(dm.widthPixels, dm.heightPixels, false, Dir.rtl());
            int[] at = new int[2];
            date.getLocationInWindow(at);
            float y0 = at[1] - date.getTranslationY();
            float room = box[1] - bar(12) - (pillBarBottom() + bar(16));
            if (stackH > 0 && y0 + dy < pillBarBottom() + bar(16)) {   // the stack would reach the panel: closer to the digits first, then smaller
                dy = box[1] - bar(12) - stackH - y0;
                if (y0 + dy < pillBarBottom() + bar(16)) k = Math.max(0.75f, room / stackH);
            }
        }
        for (View v : new View[] {date, zoneLine, prayerLine}) {
            if (v == null) continue;
            float o = v.getParent() == date.getParent() ? v.getTop() - date.getTop() : 0;
            float ty = k < 1f ? dy + (1f - k) * (stackH - o) : dy;   // each line keeps its place in the block, the block's bottom fixed
            v.setPivotY(0);
            v.setPivotX(date.getWidth() / 2f - (v.getLeft() - date.getLeft()));   // about the date's centre
            if (v.getScaleX() != k) { v.setScaleX(k); v.setScaleY(k); }
            if (v.getTranslationY() != ty) v.setTranslationY(ty);
            if (v.getTranslationX() != dx) v.setTranslationX(dx);
        }
    }

    /** 4.4: the photo on the screen framed as its cut-out over the glass clock is (PhotoGlass: its crop, then the zoom k about the top centre); the one fading out keeps its own */
    private void zoomWall(int[] crop, float k) {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float[] f = ScenePlan.frame(crop, dm.widthPixels, dm.heightPixels, k);
        wallFront.setPivotX(0);
        wallFront.setPivotY(0);
        wallFront.setScaleX(f[0]);
        wallFront.setScaleY(f[0]);
        wallFront.setTranslationX(f[1]);
        wallFront.setTranslationY(f[2]);
    }

    /** «الوضع البسيط» is on: the settings as its home reads them (ConfigSnapshot.simple); off: as they are */
    private ConfigSnapshot simple(ConfigSnapshot cfg) {
        if (LightStart.on() && cfg != null) return cfg.simple(false, false);   // R-715
        if (!CleanMode.on(this) || CleanKeep.masks(CleanMode.look(this), cfg.homeLayout)) return cfg;   // 4.3's mask: the person's own look, as it is
        java.util.Set<String> keep = CleanMode.keep(this);
        return cfg.simple(keep.contains(CleanKeep.WEATHER), keep.contains(CleanKeep.SCENES));
    }

    /** «الوضع البسيط» shows this many apps (0: all of them, as on a light start: R-715) */
    private int fewApps(ConfigSnapshot cfg) { return cfg.simple && !LightStart.on() ? CleanMode.apps(this) : 0; }

    /** the home on the screen is not the one the switch says now */
    private boolean otherHome(String layout) { return Guests.on(this) != (guests != null) || CleanMode.shown(this) != cleanShown || cleanShown && !LightStart.on() && layout != null && CleanKeep.masks(CleanMode.look(this), layout) != cleanOwn; }
    private String chosenLayout;   // «شكل الشاشة» as it is in the settings: lastCfg has the simple home's own instead

    private void updateClock(ConfigSnapshot cfg) {
        if (otherHome(cfg == null ? null : cfg.homeLayout)) {   // «الوضع البسيط» was turned on or off, or draws its other look: the other home, built as a start builds it; nothing of this one changes on the way
            if (!cleanAsked) { cleanAsked = true; recreate(); }
            return;
        }
        if (cfg != null) chosenLayout = cfg.homeLayout;
        if (lookPreview != null && cfg != null) cfg = cfg.withLook(lookPreview[0], lookPreview[1], lookPreview[2], lookPreview[3], lookPreview[4]);   // 4.5 «المظهر»: what is under the focus, never saved
        cfg = nightTick(simple(cfg));
        lastCfg = cfg;   // «مركز التحكم»'s «الأذان والإقامة» reads the times from it
        long ms = System.currentTimeMillis();
        clockDrawnAt = ms;
        String tvTz = java.util.TimeZone.getDefault().getID();
        // one read of the screensaver's settings (its ConfigProvider, same signing key) for the whole tick; null zone = it is missing: the TV's own
        Digits.remember(this, cfg);   // a change of the setting reaches the next tick
        if (langBuilt != null && !langBuilt.equals(S.made())) {   // «اللغة» changed while this screen was up (tester step 20: the words, the
            langBuilt = S.made();                                 // favourites' direction and the names stayed as built): built again in it
            recreate();
            return;
        }
        String[] zone = cfg.cityZone();
        if (cfg.cityChosen != cityChosenNow) { cityChosenNow = cfg.cityChosen; updateHomeNudge(false); }   // 4.3.1: the question follows the screensaver's answer
        String tz = zone == null ? tvTz : zone[1];
        Calendar now = ClockZone.at(ms, tz);   // the city's time, like the prayer times beside it
        int h = now.get(Calendar.HOUR_OF_DAY);
        greetingLine.update(h, cfg);
        footballHeader();
        lookNow = cfg.look();
        boolean couchTurned = couchTick(cfg);
        if (stage() != null) stage().night(nightOn);
        nightVeil(nightOn && stage() == null);
        applyLook(Look.light(cfg.appearance(), dayBySun(cfg), h * 60 + now.get(Calendar.MINUTE)));
        GlassStyle.Look glassNow = ownLight() ? GlassStyle.of(lookNow, true) : homeGlass();   // «كنبة» in light: dark marks on its light button
        glassNow = nightGlass(glassNow);
        for (Pill p : new Pill[] {inputsPill, tasksPill, tilawahPill, centerPill, cleanPill, marketsPill, matchesPill, videosPill, searchPill, phonePill, updatePill, bellPill}) if (p != null) p.look(glassNow);   // «رملي»: its own buttons
        if (pillBar != null) pillBar.look(GlassStyle.material(glassNow, lookNow, GlassStyle.QUICK));
        if (nowCard != null) nowCard.look(glassNow);
        for (View v : pills) if (v instanceof Pill) ((Pill) v).look(glassNow);   // and every pill of the row, whatever else is added to it: six buttons, one style (step 28: two stayed grey circles)
        boolean h24 = cfg.clock24();   // «ساعة ٢٤»: off (12-hour with the ص or م) unless the owner turned it on
        clock.setText(ClockText.face(h, now.get(Calendar.MINUTE), h24, Digits.latin()));
        ampm.setText(ClockText.suffix(h, h24));
        ampm.setVisibility(h24 ? View.GONE : View.VISIBLE);
        clockNow = now;
        if (guests != null) {
            guests.clock(clock.getText() + (h24 ? "" : " " + ampm.getText()), arabicDigits(CouchDate.line(now, tz, 0, MonthNames.levant(cfg.fragment), true, S.en())));
            if (guestsUp() && getCurrentFocus() == null) focusTop();
            askGuestsGone(ZoneFix.zone(tz));
        }
        if (eid != null) { school.tick(cfg, now); eid.tick(cfg, now, tz); }
        khatmaEnd(cfg);
        if (stage() != null) couchMinute(cfg); else sceneTick(cfg);
        if (photoGlass != null) photoGlass.soft(nightOn ? NightPics.INK : 0);
        if (nightGen >= 0) { if (!scenesOn && nightGen == wallGen && wallFront != null) nextWallpaper(); nightGen = -1; }   // it turned and nothing asked for the other photos yet
        alignApps(cfg.appsAlign);   // 4.4 beta 2 «محاذاة التطبيقات»
        String wayNow = ownWay(cfg);   // «كنبة»: one glass tray of icons, whatever the other looks' way is
        boolean couchNow = couch != null;
        boolean gearNew = couchNow != appsCouch;   // the layout turned «كنبة» (or left it): «الإعدادات» joins the row's end (or leaves it)
        appsCouch = couchNow;
        gearNew |= gamesTurned();   // «الألعاب» came to the row or left it
        float kNow = FavBar.sized(cfg.glassSize);
        int rowsNow = FavBar.glassRowsFit(getResources().getDisplayMetrics().heightPixels, kNow, FavBar.glassRows(cfg.glassRows));   // as many as fit at this size
        boolean glassNew = FavBar.GLASS.equals(wayNow) && wayNow.equals(appsLook) && (kNow != glassK || rowsNow != glassRowsN);   // 4.5 «زجاجي»: another size or rows
        glassK = kNow;
        glassRowsN = rowsNow;
        if (couchTurned) appsLook = "";   // the row, its tray and its place made again
        boolean calmNew = iconsCalm != CalmIcon.on(cfg.fragment);   // «ألوان الأيقونات» turned: the row's art again
        iconsCalm = CalmIcon.on(cfg.fragment);
        int few = fewApps(cfg);   // «الوضع البسيط» came, went or has another number of apps
        boolean fewNew = few != simpleApps;
        simpleApps = few;
        RoomPlan roomWas = couchTurned || couch == null ? null : couch.room;   // R-1561: the bar's own choices, on the home that stands
        if (roomWas != null && !roomWas.same(cfg.room())) {
            couch.bar(cfg.room());
            if (roomWas.wide != couch.room.wide || roomWas.glass != couch.room.glass) calmNew = true;   // the apps' other pictures, the signs' other ink: the row again
            applyAppsLook();
            relayDock();
        }
        if (glassNew || fewNew && wayNow.equals(appsLook)) {
            applyAppsLook();
            buildApps();
        } else if ((gearNew || calmNew) && wayNow.equals(appsLook)) {
            buildApps();
        } else if (!wayNow.equals(appsLook)) {   // 4.4 «شكل التطبيقات»: another way of the row: its tray, its cells and their art made again
            appsLook = wayNow;
            appsZoom = FavBar.zoom(cfg.appsStyle);
            applyAppsLook();
            buildApps();
        } else if (appsZoom != FavBar.zoom(cfg.appsStyle)) {   // «شكل التطبيقات» changed: the focused tile takes the new look now
            appsZoom = FavBar.zoom(cfg.appsStyle);
            View f = getCurrentFocus();
            if (f != null && dockCards.contains(f) && f.getOnFocusChangeListener() != null) f.getOnFocusChangeListener().onFocusChange(f, true);
            placeName();
        }
        String cal = zone == null ? "" : ClockZone.calendar(zone[1], zone[2]);
        boolean other = zone != null && ClockZone.showLine(ClockZone.differs(tvTz, tz, ms), cal);
        boolean zoneWas = zoneLine.getVisibility() == View.VISIBLE;
        zoneLine.setVisibility(other ? View.VISIBLE : View.GONE);
        if (other) zoneLine.setText(ClockZone.label(zone[0], cal));
        if (zoneWas != other && homeCard != null) handler.post(homeCard::fit);
        if (gregFormat == null) {
            gregFormat = new SimpleDateFormat("d MMMM", new Locale("ar"));   // 4.3.3: with the year, as the screensaver's line; 4.4 rc3: the year apart, joined by GregDate (the space between month and year was lost on «كنبة»)
            gregYear = new SimpleDateFormat("y", new Locale("ar"));
            try {
                hijriFormat = new android.icu.text.SimpleDateFormat("EEEE، d MMMM y", new android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura"));
                hijriDay = new android.icu.text.SimpleDateFormat("d MMMM y", new android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura"));
            } catch (Exception ignored) { }
        }
        {   // every tick: ZoneFix's offset (issue #55: the TV's own tz data can be older than the page's) may move with the page's word
            gregFormat.setTimeZone(ZoneFix.zone(tz));
            gregYear.setTimeZone(ZoneFix.zone(tz));
            if (hijriFormat != null) hijriFormat.setTimeZone(ZoneIcu.of(tz));
            if (hijriDay != null) hijriDay.setTimeZone(ZoneIcu.of(tz));
            formatZone = tz;
        }
        String hijri = "";
        int[] moved = Eid.moved(this, cfg.fragment, now);   // 4.5: the day their answer to «العيد بكرة؟» made of it; null on every other day
        try {
            int shift = HijriShift.fromFragment(cfg.fragment);   // «فرق التاريخ الهجري»: 0 unless the settings say so
            if (hijriFormat != null && shift == 0 && moved == null) hijri = hijriFormat.format(now.getTime()).replaceAll("\\s*هـ\\s*$", "") + " هـ";
            else if (hijriFormat != null) {   // the day, month and year move by the offset; the weekday is today's
                if (hijriWeekday == null) hijriWeekday = new android.icu.text.SimpleDateFormat("EEEE", new android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura"));
                hijriWeekday.setTimeZone(ZoneIcu.of(tz));
                hijri = hijriWeekday.format(now.getTime()) + "، " + (moved != null ? MonthNames.house(moved, false) : hijriDay.format(HijriShift.date(now, shift)).replaceAll("\\s*هـ\\s*$", "")) + " هـ";
            }
        } catch (Exception ignored) { }
        String greg = MonthNames.of(GregDate.line(gregFormat.format(now.getTime()), gregYear.format(now.getTime())), MonthNames.levant(cfg.fragment));   // «تشرين الأول» when chosen
        if (DateNum.on(cfg.fragment)) {   // 4.3.3 «التاريخ بالأرقام»: 06/06/1448 هـ and 16/11/2026, in the digits chosen
            String n = numericDates(now, tz, HijriShift.fromFragment(cfg.fragment), moved, DateNum.hijriOff(cfg.fragment));
            if (n != null) { hijri = ""; greg = n; }
        }
        if (DateNum.hijriOff(cfg.fragment)) hijri = "";   // GitHub #15 «التاريخ الهجري» off: the Gregorian date alone
        date.setText(arabicDigits(hijri.isEmpty() ? greg : hijri + "  –  " + greg));
        if (S.en()) date.setText(arabicDigits(englishDate(now, tz, HijriShift.fromFragment(cfg.fragment), moved, DateNum.on(cfg.fragment), DateNum.hijriOff(cfg.fragment))).replace("  –  ", couch != null ? "  –  " : dateLines ? "\n" : "  –  "));   // the same line in English (MonthNames.hijriEn)
        if (couch != null) {
            String day = DateNum.on(cfg.fragment) ? date.getText().toString() : arabicDigits(CouchDate.line(now, tz, HijriShift.fromFragment(cfg.fragment), moved, MonthNames.levant(cfg.fragment), DateNum.hijriOff(cfg.fragment) || cfg.simple && CleanMode.shortDay(this), S.en()));
            String brief = !couch.room.line || DateNum.on(cfg.fragment) ? day : arabicDigits(CouchDate.line(now, tz, HijriShift.fromFragment(cfg.fragment), moved, MonthNames.levant(cfg.fragment), true, S.en()));
            couch.tick(clock.getText(), couchFace, day, brief, greeting.getText(), greeting.getVisibility() == View.VISIBLE);
            if (couch.room.line && !cleanShown) updateSimpleLines(cfg);   // the weather and the next prayer after the day
        }
        tvMinute(cfg);
        sportTop();
        sportPrayer(cfg);
        if (sport != null) homeCard.fit();   // a card of «الملعب» may have come or gone
        updateAdhanBar(cfg);
        applyListenPill(cfg.listenPillOn);
        applyTasksPill(cfg.tasksPillOn());
        Dock.followBackSaver(this, cfg.backSaver());   // «الرجوع يفتح شاشة التوقف» changed in the screensaver's settings: read at the next Back
        if (passOn != cfg.homePass()) { passOn = cfg.homePass(); if (resumed) askPass(); }   // R-1692
        backTwice = cfg.backTwice();   // 4.4 beta 3 «رجوع مرتين يفتح شاشة التوقف»
        saverPart(cfg.partOff("saver"));   // 4.4 «أجزاء UrTV»: the TV's own screensaver while ours is off
        if (!whatsNewFirst()) askStart(cfg);   // 4.4 «ابدأ بـ»: once, on a TV that has not answered it; the page of what is new comes before it, never both on one visit
        Dock.followKeyApps(this, cfg.keyApps);   // «أزرار الريموت» changed in the screensaver's settings: read at the next key (and told to the add-on)
        applyUpdateBell(cfg.updateBellOn);   // [updates bell]
        applyBarSize(cfg.favBar);   // «تطبيقات في الشريط»
        if (kindRevealed && !cfg.rowsOn()) clearKindRows();   // «صفوف تحت المفضلة» turned off in the settings: gone at once (on again: the next ▼)
        hiddenQuick.clear();
        for (String k : new String[] {"markets", "matches", "center", "phone", "inputs"}) if (cfg.pillHidden(k)) hiddenQuick.add(k);
        if (cfg.partOff("markets")) hiddenQuick.add("markets");
        if (cfg.partOff("matches")) hiddenQuick.add("matches");
        applyQuickPill(inputsPill, !hiddenQuick.contains("inputs"), tasksPill, tilawahPill, centerPill, marketsPill, matchesPill, videosPill, searchPill, phonePill, updatePill);   // «زر المصادر» (4.4)
        applyQuickPill(marketsPill, !hiddenQuick.contains("markets"), matchesPill, videosPill, phonePill, updatePill, tilawahPill);
        applyQuickPill(matchesPill, !hiddenQuick.contains("matches"), videosPill, phonePill, updatePill, tilawahPill);
        applyQuickPill(phonePill, !hiddenQuick.contains("phone"), updatePill, tilawahPill);
        applyQuickPill(videosPill, !cleanShown && Videos.wanted(this, cfg), searchPill, phonePill, updatePill, tilawahPill);
        applyQuickPill(searchPill, GlobalSearch.wanted(cfg.fragment, Parental.state(this).kids, cleanShown) && GlobalSearch.intent(getPackageManager()) != null, phonePill, updatePill, tilawahPill);   // 4.3.3 «زر البحث»: before «الجوال»
        applyQuickPill(updatePill, !Parental.state(this).kids && guests == null && UpdateNotice.wanted(this), tilawahPill);
        UpdateNotice.checkIfDue(getApplicationContext(), () -> runOnUiThread(() -> { applyQuickPill(updatePill, !Parental.state(this).kids && guests == null && UpdateNotice.wanted(this), tilawahPill); if (resumed) updateHomeNudge(false); if (resumed && nudgeIsFinish) updateHomeNudge(!keyedSinceHome); }));   // 4.4: the card too, as soon as a newer build is known
        updateNetIcon();
        applyCenterPill();   // kids mode may have been turned on or off, or the button hidden
        if (cleanPillWanted()) switch (TvCleaner.way(this)) {   // R-1549: its name says which
            case ALL: cleanPill.setLabel(S.t("تنظيف الكل")); break;
            case PICKS: cleanPill.setLabel(S.t("تنظيف مثل آخر مرة")); break;
            default: cleanPill.setLabel(S.t("تنظيف"));
        }
        applyQuickPill(cleanPill, cleanPillWanted(), marketsPill, matchesPill, videosPill, searchPill, phonePill, updatePill, tilawahPill);
        sa.urtv.home.tilawah.AdhanSync.onConfig(this, cfg.placeFragment(), cfg.placeTicket());   // «تعديل وقت الصلاة» changed on the TV: the alarm follows
        updateSleepPill();
        if (iftar != null) iftar.tick(cfg);   // 4.5 «رمضان في البيت»
        applyClean();   // «الوضع البسيط» (a mask over what the settings above just applied)
        drawnWith = ownSettings();
    }

    /** R-1026: the bar's gold and its words as the look and the focus want them (WordsPlan.strip): its words read over any photo */
    private void paintAdhanBar() {
        int mid = WordsPlan.strip(lightNow, adhanBar.isFocused());
        adhanBar.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{mid & 0xFFFFFF, mid, mid, mid & 0xFFFFFF}));
        adhanBar.setTextColor(WordsPlan.stripInk(lightNow, adhanBar.isFocused()));
    }

    /** Once a minute with the clock: the bar before the adhan shows in the last 10 minutes, and until the iqama. */
    private void updateAdhanBar(ConfigSnapshot cfg) {
        String words = cfg.partOff("prayer") || iftar != null && iftar.counts() && !NowPlaying.adhanLive() ? null : AdhanBar.text(this, cfg);   // 4.4 «أجزاء UrTV»: no prayer part, no bar
        int was = adhanBar.getVisibility(), now = words == null ? View.GONE : View.VISIBLE;
        adhanBar.setVisibility(now);
        if (pillBar != null) pillBar.strip(words == null ? 0 : dp(26));
        View f = getCurrentFocus();   // the bar came (or went) while the apps page's first row is up: the page makes room under it (or takes it back)
        if (was != now && f != null && gridCards.contains(f) && f.getParent() instanceof View && gridFirst == 0) scrollToRow((View) f.getParent());
        if (words != null) adhanBar.setText(words);
        // any key stops the adhan (AdhanKeys) and the focus stays where it was; with «إيقاف الأذان بأي زر» off the bar is focusable (UP reaches it) and OK on it stops it
        adhanBar.setFocusable(words != null && AdhanBar.playing(cfg));
        showDuaAfter(cfg);
        showTakbeer(cfg);
        if (duaCard != null) duaCard.show(NowPlaying.duaName(), getCurrentFocus());   // 4.4: a dua's card, with the focus on «إيقاف»
        if (homeRests && getCurrentFocus() == null) focusTop();   // the bar or the card that had it went
    }

    /** 4.4 «دعاء الوسيلة» for a few minutes after the adhan (DuaAfter; off by default): not in kids mode, not while the adhan or a dua plays, not for a prayer that does not show */
    private void showDuaAfter(ConfigSnapshot cfg) {
        boolean plays = NowPlaying.adhanLive();
        if (plays && schoolUp()) school.hush();
        if (plays && eidUp()) eid.hush();   // the home itself while the adhan plays, its bar and what stops it
        DuaAfter.heard(plays && NowPlaying.duaName() == null ? NowPlaying.adhanPrayer() : -1, System.currentTimeMillis());
        if (reminder == null) return;
        String due = null;
        if (cfg.duaAdhan() && resumed && !plays && !cfg.partOff("prayer") && !Parental.state(this).kids) try {
            sa.urtv.home.tilawah.DayParts d = sa.urtv.home.tilawah.DayParts.now(this, cfg.placeFragment(), cfg.placeTicket());
            due = DuaAfter.due(System.currentTimeMillis(), new long[]{d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha, d.ishaBefore}, sa.urtv.home.tilawah.PrayerScreen.mask(this));
            if (due != null) reminder.dua(due, AdhanBarText.prayer(DuaAfter.prayer(due), d.friday));
        } catch (RuntimeException ignored) { }
        if (due == null) reminder.dua(null, null);
    }

    /**
     * 4.5 «تكبير العيد» after the prayer (Takbeer; off by default), once a minute with the clock: over the home, the guests' screen or «الوضع البسيط», never over an adhan, another card, a goal, the
     * iftar's or the children's page, and it comes only when nobody is in the middle of something. The Eid's greeting steps down for it, as for the adhan, and is back at a quiet minute after it.
     */
    private void showTakbeer(ConfigSnapshot cfg) {
        if (eid == null) return;   // a light start has none
        final boolean up = takbeer != null && takbeer.up();
        int top = overHome();
        boolean may = resumed && top != OverHome.IFTAR && top != OverHome.MOON && !NowPlaying.adhanLive() && !reminder.showing() && !KickoffOverlay.showing()
                && (up || (start == null || !start.box()) && eid.still() && hasWindowFocus() && edit == null && appsEdit == null && lookPreview == null && snapOverlay == null && !sa.urtv.home.setup.SetupHook.setupRunning());
        String due = null;
        if (may) try { due = Takbeer.due(this, cfg); } catch (RuntimeException ignored) { }
        String words = due == null ? "" : Takbeer.text(this, clockReads, () -> handler.post(() -> { if (lastCfg != null && !isDestroyed()) showTakbeer(lastCfg); }));
        if (words == null) return;   // it comes when they are read
        if (words.isEmpty()) { if (up) takbeer.hide(); return; }
        if (takbeer == null) takbeer = new TakbeerCard(this, homeRoot, homeRoot.indexOfChild(eid.slot) + 1, font("display"), font("medium"));
        takbeer.show(due, words);
        if (eidUp()) eid.hush();
    }

    /**
     * «الوضع البسيط»: its lines, each only when it is asked for: the next prayer and the weather after the day, the team's match over the apps. The prayer and the match are read off
     * the UI thread (they ask the screensaver), once a minute with the clock; a line that is off asks nobody anything.
     */
    private int simpleAsked, simpleDrawn;   // the lines asked last are on the screen when they are the same (snapSettled)

    private void updateSimpleLines(final ConfigSnapshot cfg) {
        if (couch == null) { updatePrayerLine(); return; }   // 4.3's mask: its own line, or the strip
        final java.util.Set<String> keep = cleanShown && !LightStart.on() && cfg != null ? CleanMode.keep(this) : java.util.Collections.<String>emptySet();
        final boolean line = !cleanShown && couch.room.line && cfg != null && !LightStart.on();   // R-1561: the cards are hidden: the weather and the next prayer in the clock's line, by their own rules (off or not known: left out)
        final boolean prayer = line ? !cfg.partOff("prayer") : cleanShown && cfg != null && CleanKeep.LINE.equals(CleanMode.prayer(this)), match = keep.contains(CleanKeep.MATCH);
        updatePrayerLine();
        final String[] wx = line || keep.contains(CleanKeep.WEATHER) ? greetingLine.now(cfg) : null;
        final int asked = ++simpleAsked;
        if (!prayer && !match) { couch.lines(null, SimpleLines.weather(wx), null); placePrayerCard(); simpleDrawn = asked; return; }
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final String p = prayer ? sa.urtv.home.tilawah.NowPlaying.nextPrayer(app) : null, m = match ? SimpleLines.match(app) : null;
            runOnUiThread(() -> {
                if (asked != simpleAsked) return;   // an older answer that comes late
                simpleDrawn = asked;
                if ((cleanShown || line && couch != null && couch.room.line) && couch != null && !isFinishing() && !isDestroyed()) { couch.lines(p == null ? null : arabicDigits(p), SimpleLines.weather(wx), m); placePrayerCard(); }
            });
        }, "simple-lines").start();
    }

    /**
     * «الصلاة القادمة» in «الوضع البسيط» (4.3's «بطاقة الصلاة» of «UrTV النظيف»): the next prayer in the clock's line (updateSimpleLines), or today's five as one strip placed by PrayerCardBox
     * («مكان البطاقة»), or nothing; never both. Read off the UI thread (it asks the screensaver for the place), on the minute tick; the strip is one view that is filled again, nothing is drawn per frame.
     */
    private int prayerAsked, prayerDrawn;   // the strip asked last is on the screen when they are the same (snapSettled)
    private LinearLayout prayerCard;   // today's five in one strip, built on first use
    /** 4.3's dark strip; in the new look a little darker: there it lies over the scene itself, with no shade of the home's under it */
    static final int STRIP_43 = 0x66000000, STRIP = 0xB3000000;

    private void updatePrayerLine() {
        final int asked = ++prayerAsked;
        final String mode = cleanShown ? CleanMode.prayer(this) : CleanKeep.NONE;
        final boolean card = CleanKeep.CARD.equals(mode), under = cleanOwn && CleanKeep.LINE.equals(mode);
        if (!under) prayerLine.setVisibility(View.GONE);
        if (!card && prayerCard != null) prayerCard.setVisibility(View.GONE);
        if (!card && !under) { prayerDrawn = asked; return; }
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final String line = under ? sa.urtv.home.tilawah.NowPlaying.nextPrayerLine(app) : "";
            final String[] five = card ? sa.urtv.home.tilawah.NowPlaying.todayCard(app) : null;
            runOnUiThread(() -> {
                if (asked != prayerAsked) return;   // an older answer that comes late
                prayerDrawn = asked;
                if (!cleanShown || isFinishing() || isDestroyed() || !mode.equals(CleanMode.prayer(this))) return;
                if (card) { showPrayerCard(five); return; }
                prayerLine.setText(arabicDigits(line));
                prayerLine.setVisibility(line.isEmpty() ? View.GONE : View.VISIBLE);
            });
        }, "clean-prayer").start();
    }

    private final TextView[] cardNames = new TextView[5], cardTimes = new TextView[5];

    private void showPrayerCard(String[] five) {
        if (five == null) { if (prayerCard != null) prayerCard.setVisibility(View.GONE); return; }
        if (prayerCard == null) {
            prayerCard = new LinearLayout(this);
            prayerCard.setOrientation(LinearLayout.HORIZONTAL);
            prayerCard.setLayoutDirection(Dir.layout());
            prayerCard.setGravity(Gravity.CENTER);
            prayerCard.setPadding(dp(8), dp(8), dp(8), dp(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(cleanOwn ? STRIP_43 : STRIP);
            bg.setCornerRadius(dp(16));
            prayerCard.setBackground(bg);
            for (int k = 0; k < 5; k++) {
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cardNames[k] = text(12, "regular", 0xFFC6BBA4);
                cardTimes[k] = text(15, "sans-serif-medium", 0xFFFFFFFF);
                cardNames[k].setGravity(Gravity.CENTER);
                cardTimes[k].setGravity(Gravity.CENTER);
                cardNames[k].setSingleLine(true);
                cardTimes[k].setSingleLine(true);
                cell.addView(cardNames[k]);
                cell.addView(cardTimes[k]);
                prayerCard.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            prayerCard.setFocusable(false);
            hero.addView(prayerCard, new FrameLayout.LayoutParams(dp(PrayerCardBox.W), dp(PrayerCardBox.H), Gravity.TOP | (Dir.rtl() ? Gravity.RIGHT : Gravity.LEFT)));
            hero.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> placePrayerCard());
        }
        int next = Integer.parseInt(five[10]);
        float wide = 0, sp = 15 * getResources().getDisplayMetrics().scaledDensity;
        for (int k = 0; k < 5; k++) {   // the next one in the gold, the others quiet
            cardNames[k].setText(five[2 * k]);
            cardTimes[k].setText(arabicDigits(five[2 * k + 1]));
            wide = Math.max(wide, cardTimes[k].getPaint().measureText(cardTimes[k].getText().toString()) / cardTimes[k].getTextSize());
            cardNames[k].setTextColor(k == next ? GOLD : 0xFFC6BBA4);
            cardTimes[k].setTextColor(k == next ? GOLD : 0xFFFFFFFF);
        }
        for (TextView t : cardTimes) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Math.min(sp, dp(PrayerCardBox.CELL) / wide));   // «11:52 AM» with the TV's large font: all five a step smaller, never into the next one
        prayerCard.setVisibility(View.VISIBLE);
        placePrayerCard();
    }

    /** a view's box in the hero's coordinates {left, top, right, bottom}, or null when it is not under the hero */
    private int[] boxInHero(View v) {
        int l = 0, t = 0;
        View at = v;
        while (at != hero) {
            l += at.getLeft(); t += at.getTop();
            if (!(at.getParent() instanceof View)) return null;
            at = (View) at.getParent();
        }
        return new int[] {l, t, l + v.getWidth(), t + v.getHeight()};
    }

    /** the strip's place (PrayerCardBox) between the clock and the apps of «الوضع البسيط»: the digits' own box, the line over the clock, the match's line and the bar before the adhan; only when it moved */
    private void placePrayerCard() {
        if (prayerCard == null || prayerCard.getVisibility() != View.VISIBLE || clockBlock == null || bottomBlock == null || clockBlock.getWidth() == 0) return;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int h = dm.heightPixels;
        java.util.List<int[]> others = new java.util.ArrayList<>();
        // what stands on the top of the home, which the strip must clear: the day over the big clock, the settings button, the Wi-Fi mark
        for (View v : couch != null ? new View[] {couch.date, pillBar} : new View[] {pillBar, pillRow, netIcon}) {
            int[] b = v == null || v.getVisibility() != View.VISIBLE || v.getWidth() == 0 ? null : boxInHero(v);
            if (b != null && b[3] > 0 && b[1] < bottomBlock.getTop()) others.add(b);
        }
        View header = (View) clockBlock.getParent();
        int[] clockBox = couch != null ? couch.room.clockBox(dm.widthPixels, h, 0)
                : new int[] {header.getLeft() + clockBlock.getLeft(), header.getTop() + clockBlock.getTop(), header.getLeft() + clockBlock.getRight(), header.getTop() + clockBlock.getBottom()};
        if (adhanBar.getVisibility() == View.VISIBLE) others.add(new int[] {0, 0, dm.widthPixels, dp(26)});   // the bar before the adhan, over the top edge
        int[] r = PrayerCardBox.place(CleanMode.place(this), Dir.rtl(), dm.widthPixels, h, dm.density, clockBox, others.toArray(new int[0][]), couch != null ? CouchPlan.linesFoot(h, couch.matchShown()) : bottomBlock.getTop());
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) prayerCard.getLayoutParams();
        int edge = Dir.rtl() ? dm.widthPixels - r[2] : r[0];   // the margin from the side the card is pinned to
        if ((Dir.rtl() ? p.rightMargin : p.leftMargin) == edge && p.topMargin == r[1] && p.width == r[2] - r[0]) return;
        if (Dir.rtl()) p.rightMargin = edge; else p.leftMargin = edge;
        p.topMargin = r[1];
        p.width = r[2] - r[0];
        p.height = r[3] - r[1];
        prayerCard.setLayoutParams(p);
    }

    private static String arabicDigits(String s) { return Digits.of(s); }   // the setting's digits (hindi or latin)

    /**
     * The date line in English, as the English page writes it: «Monday, 22 Jumada al-Awwal 1448 AH  –  2 November». The Hijri day comes
     * from the TV's Umm al-Qura calendar, moved by «فرق التاريخ الهجري» as the Arabic line; without that calendar, the Gregorian day alone.
     */
    /**
     * 4.3.3 «التاريخ بالأرقام»: «الاثنين، 06/06/1448 هـ  –  16/11/2026», day/month/year in Latin digits (arabicDigits turns them to the digits chosen);
     * null when the TV's ICU has no Umm al-Qura calendar (the line stays in words).
     */
    private String numericDates(Calendar now, String tz, int shift, int[] moved, boolean noHijri) {
        String n = numericParts(now, tz, shift, moved);
        if (n == null) return null;
        SimpleDateFormat day = new SimpleDateFormat("EEEE", new Locale("ar"));
        day.setTimeZone(ZoneFix.zone(tz));
        return noHijri ? DateNum.lineGreg(day.format(now.getTime()), n, true) : DateNum.line(day.format(now.getTime()), n, true);
    }

    /** "06/06/1448|16/11/2026" (Hijri moved by the offset), or null without an Umm al-Qura calendar */
    private static String numericParts(Calendar now, String tz, int shift, int[] moved) {
        try {
            android.icu.util.Calendar h = android.icu.util.Calendar.getInstance(ZoneIcu.of(tz), new android.icu.util.ULocale("en@calendar=islamic-umalqura"));
            if (!"islamic-umalqura".equals(h.getType())) return null;
            h.setTime(shift == 0 ? now.getTime() : HijriShift.date(now, shift));
            Calendar g = Calendar.getInstance(ZoneFix.zone(tz));
            g.setTimeInMillis(now.getTimeInMillis());
            return (moved != null ? DateNum.ddmmyyyy(moved[2], moved[1], moved[0]) : DateNum.ddmmyyyy(h.get(android.icu.util.Calendar.DAY_OF_MONTH), h.get(android.icu.util.Calendar.MONTH) + 1, h.get(android.icu.util.Calendar.YEAR)))
                    + "|" + DateNum.ddmmyyyy(g.get(Calendar.DAY_OF_MONTH), g.get(Calendar.MONTH) + 1, g.get(Calendar.YEAR));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String englishDate(Calendar now, String tz, int shift, int[] moved, boolean numeric, boolean noHijri) {
        java.util.TimeZone zone = ZoneFix.zone(tz);
        SimpleDateFormat greg = new SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH), day = new SimpleDateFormat("EEEE", Locale.ENGLISH);   // 4.3.3: with the year
        greg.setTimeZone(zone);
        day.setTimeZone(zone);
        String g = greg.format(now.getTime());
        if (numeric) {
            String n = numericParts(now, tz, shift, moved);
            if (n != null) return noHijri ? DateNum.lineGreg(day.format(now.getTime()), n, false) : DateNum.line(day.format(now.getTime()), n, false);
        }
        if (noHijri) return day.format(now.getTime()) + ", " + g;
        if (moved != null) return MonthNames.hijriEn(day.format(now.getTime()), moved[2], moved[1] - 1, moved[0]) + "  –  " + g;
        try {
            android.icu.util.Calendar h = android.icu.util.Calendar.getInstance(ZoneIcu.of(tz),
                    new android.icu.util.ULocale("en@calendar=islamic-umalqura"));
            if (!"islamic-umalqura".equals(h.getType())) return g;
            h.setTime(shift == 0 ? now.getTime() : HijriShift.date(now, shift));
            String hijri = MonthNames.hijriEn(day.format(now.getTime()), h.get(android.icu.util.Calendar.DAY_OF_MONTH),
                    h.get(android.icu.util.Calendar.MONTH), h.get(android.icu.util.Calendar.YEAR));
            return hijri.isEmpty() ? g : hijri + "  –  " + g;
        } catch (RuntimeException e) {
            return g;
        }
    }

    // ---------------------------------------------------------------- glow

    /** «توهّج لون التطبيق»: off (default) makes no view and no gradient, light is a third of the strength, on is full. Applies at once, from the look's repaint. */
    private void applyGlowMode() {
        float share = GlowLook.share(GlassStyle.glowMode());
        if (share == glowShare && (share == 0f) == (glow == null)) return;
        glowShare = share;
        if (share == 0f) {
            if (glow != null) { glow.animate().cancel(); glowRoot.removeView(glow); glow = null; glowDrawable = null; glowAlphaTo = -1f; }
            return;
        }
        if (glow == null) {
            glow = new View(this);
            glowRoot.addView(glow, Math.min(glowSlot, glowRoot.getChildCount()), new FrameLayout.LayoutParams(-1, -1));
            glowAlphaTo = -1f;
        }
        setGlow(glowColor);
        glow.setAlpha(glowAlphaTo < 0 ? 1f : glowAlphaTo);
    }

    private void setGlow(int color) {
        glowColor = color;
        if (glow == null) return;
        if (glowDrawable == null) {
            glowDrawable = new GradientDrawable();
            glowDrawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            glowDrawable.setGradientCenter(0.5f, 0.78f);
            glowDrawable.setGradientRadius(getResources().getDisplayMetrics().widthPixels * GlowLook.RADIUS);
            glow.setBackground(glowDrawable);
        }
        glowDrawable.setColors(new int[]{withAlpha(color, GlowLook.CENTRE_ALPHA * glowShare), withAlpha(color, GlowLook.MID_ALPHA * glowShare), Color.TRANSPARENT});
    }

    /**
     * The glow takes the focused tile's colour at once: ONE repaint per move. (Step 31 made it a 450 ms fade, a new full-screen gradient on every frame; the cross-fade of two
     * full-screen layers that replaced it made the tray janky on 193: 31 % against 19.6 %. No fade, nothing stacked.) The same colour again does nothing.
     */
    private void animateGlow(int to) {
        if (to != glowColor) setGlow(to);
    }

    private void fadeGlow(float alpha) {
        // each move between tiles asks again for the same values: an animator is started only when the target changes (a held arrow started two every step)
        if (glow != null && glowAlphaTo != alpha) { glowAlphaTo = alpha; glow.animate().alpha(alpha).setDuration(Motion.MS).setInterpolator(Motion.ease()).start(); }
        // The grid sits over the photo's busiest middle part, so dim it while browsing apps.
        float shade = alpha < 1f ? 1f : 0f;
        if (shadeTo != shade) { shadeTo = shade; gridShade.animate().alpha(shade).setDuration(Motion.MS).setInterpolator(Motion.ease()).start(); }
        if (tv != null) tv.tray(tray).dim(shade > 0f ? palette().shade : 0);
    }

    // ---------------------------------------------------------------- 4.4 «صور ليلية» (NightPics): dark photos and soft words from Isha to Fajr

    private long nightFajr, nightIsha;   // the times nightOn was worked out by (0: none), for the screensaver's own sum (SaverPass.name)
    private boolean nightOn;   // it is night now and the setting is on; false for everyone who never turned it on
    private int nightGen = -1;   // the night came or went and its photo is still to be asked for: wallGen as it was then

    /** is it night by this settings fragment? {@code place}, {@code ticket}: as for the prayer times (ConfigSnapshot.placeFragment); off: nothing is worked out */
    private boolean nightNow(String fragment, String place, long ticket) {
        String said = NightPics.said(fragment);
        nightFajr = nightIsha = 0;
        if (said == null) return false;
        long now = System.currentTimeMillis(), fajr = 0, isha = 0;
        if (NightPics.TIMES.equals(said)) try {
            sa.urtv.home.tilawah.DayParts d = sa.urtv.home.tilawah.DayParts.now(this, place, ticket);
            fajr = d.fajr;
            isha = d.isha;
            nightFajr = fajr; nightIsha = isha;
        } catch (RuntimeException ignored) { }   // its times are not known: by the clock
        String[] zone = ClockZone.parse(fragment);
        Calendar c = ClockZone.at(now, zone == null ? java.util.TimeZone.getDefault().getID() : zone[1]);
        return NightPics.night(said, now, fajr, isha, c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE));
    }

    /** before a return or a start draws anything: by the settings as this process last knew them */
    private void nightPeek() { String f = ConfigSnapshot.lastFragment(this); nightSet(nightNow(f, null, 0)); }

    private void nightSet(boolean on) {
        if (on == nightOn) return;
        nightOn = on;
        HomeSnapshot.night = on;
        nightGen = wallGen;
        wallKept = null; wallKeptKey = null;   // a photo kept for the return is the other half of the day's
        CouchRing.ink(on ? NightPics.INK : 0xFFFFFFFF);
        nightTiles();
        // the home was not in front (it slept, the clock moved, another app was up): nothing bright is shown first, the backdrop comes with its dark photo
        boolean bright = wallFront != null && (wallFront.getDrawable() != null || stage() != null && stage().covers() || sceneHome != null);
        if (on && !resumed && bright && sceneBackdrop != null) {
            nightQuick = true;
            sceneBackdrop.setAlpha(0f);
            if (stage() != null) stage().atOnce(this::nightReady);
            handler.postDelayed(nightShown, 3000);
        }
    }

    private boolean nightQuick;
    /** the backdrop back, with the dark photo on it (or without one after 3 s: never hidden for good) */
    private final Runnable nightShown = () -> { nightQuick = false; if (sceneBackdrop != null) sceneBackdrop.setAlpha(1f); };
    private void nightReady() { if (nightQuick) { handler.removeCallbacks(nightShown); nightShown.run(); } }

    /** the minute: the settings the home is drawn from now, at night on dark photos and in the dark light */
    private ConfigSnapshot nightTick(ConfigSnapshot cfg) {
        nightSet(nightNow(cfg.fragment, cfg.placeFragment(), cfg.placeTicket()));
        return nightOn ? cfg.atNight() : cfg;
    }

    /** the apps' tiles at 72 percent of their light at night, whole again by day; asked again when a row was built */
    private final java.util.Map<View, Drawable> nightShades = new java.util.WeakHashMap<>();
    private void nightTiles() {
        if (!nightOn && nightShades.isEmpty()) return;
        for (Map.Entry<View, Drawable> e : nightShades.entrySet()) if (e.getKey() != null) e.getKey().getOverlay().remove(e.getValue());
        nightShades.clear();
        if (nightOn) for (View box : new View[] {dockRow, grid, kindRowsBox}) if (box != null) nightTiles(box);
    }
    private void nightTiles(View v) {
        if (v.getClipToOutline() && v.isFocusable()) {   // a tile: the shade in its overlay is cut by its own rounded edge
            Drawable d = new android.graphics.drawable.ColorDrawable(NightPics.TILE);
            d.setBounds(0, 0, 4000, 4000);
            v.getOverlay().add(d);
            nightShades.put(v, d);
        } else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) nightTiles(((ViewGroup) v).getChildAt(i));
    }

    /** the classic home's cards have no glass of their own: at night a shade over the photo behind them, so a starry sky keeps the soft words at 4.5 to 1 */
    private Drawable nightVeil;
    private void nightVeil(boolean on) {
        if (on == (nightVeil != null) || sceneBackdrop == null) return;
        if (!on) { sceneBackdrop.getOverlay().remove(nightVeil); nightVeil = null; return; }
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        nightVeil = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x80000000, 0x80000000, 0x80000000, 0x00000000});
        nightVeil.setBounds(0, 0, dm.widthPixels, Math.round(dm.heightPixels * 0.85f));
        sceneBackdrop.getOverlay().add(nightVeil);
    }

    /** the quick buttons' look with the soft words */
    private GlassStyle.Look nightGlass(GlassStyle.Look l) {
        return !nightOn ? l : new GlassStyle.Look(l.light, l.base, l.scrim, l.scrimMin, NightPics.INK, NightPics.SOFT, NightPics.INK, l.warn, l.panel, l.line, l.dialog, l.focus, l.onFocus, l.onFocusSub, l.hint);
    }

    /** nextWallpaper at night: our dark photos (in the app) and the person's own that are dark; theirs alone when they asked for theirs only and enough are (NightPics.alone) */
    private void nightWallpaper(int gen, boolean stay) {
        scheduleWallpaper(WALLPAPER_INTERVAL_MS);
        new Thread(() -> {
            Object[] own = ownInfo();
            prefs().edit().putLong("ownRev", (Long) own[2]).putString("homePacksRev", (String) homePackInfo()[2]).apply();   // seen (checkOwnChanged)
            if (wallIndex < 0) wallIndex = Math.max(0, prefs().getInt("wallpaper", 0));   // the day's turn, kept for the morning
            int all = (Integer) own[0];
            int[] dark = NightPics.numbers((String) own[3], all);
            List<String> ours = new ArrayList<>();
            try { for (String f : getAssets().list("night")) if (f.endsWith(".jpg")) ours.add("night/" + f); } catch (java.io.IOException ignored) { }
            int base = NightPics.alone(dark.length, all, "only".equals(own[1])) ? 0 : ours.size(), total = base + dark.length;
            if (total == 0) return;
            int at = prefs().getInt("wallNight", -1);
            at = at < 0 ? 0 : (stay ? at : at + 1) % (total * 4096);
            prefs().edit().putInt("wallNight", at).apply();
            int idx = WallShuffle.of(total, at / total)[at % total];
            Bitmap bm = null;
            String key = null;
            if (idx >= base) {
                int n = dark[idx - base];
                try { bm = decode(() -> getContentResolver().openInputStream(OWN.buildUpon().appendPath(String.valueOf(n)).build())); key = "own:" + n + ":" + own[2]; } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
            }
            for (int i = 0; bm == null && i < ours.size(); i++) {
                String f = ours.get((idx + i) % ours.size());
                try { bm = decode(() -> getAssets().open(f)); key = "bundled:" + f; } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
            }
            showWallpaperIfCurrent(bm, gen, key);
            if (gen == wallGen && bm != null) { GlassSource.update(this, bm, key); readGlassBackdrop(); }
        }, "night-photo").start();
    }

    // ---------------------------------------------------------------- wallpaper

    private ImageView wallpaperLayer() {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        return v;
    }

    // Hosted photos (photos/index.json in the repo) join the bundled ones. Each is downloaded once into
    // files/photos and reused; offline or on any failure the next bundled photo is shown instead.
    static final String PHOTO_BASE = "https://raw.githubusercontent.com/tshi-dev/UrTV/master/photos/";
    static final long INDEX_MAX_AGE_MS = 24 * 3600 * 1000L;

    static final int PHOTO_SET = 5, PHOTO_PERIOD_DAYS = 4;

    /** This 4-day period's 5 hosted photos: the same Park-Miller draw as photoSet() in the screensaver page. */
    private String[] remotePhotos() {
        String s = prefs().getString("photoIndex", "");
        if (s.isEmpty()) return new String[0];
        String[] all = s.split(",");
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
        java.util.Calendar utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH));
        long day = Math.floorDiv(utc.getTimeInMillis(), 86400000L);
        long seed = (Math.floorDiv(day, PHOTO_PERIOD_DAYS) % 2147483646L) + 1;
        List<String> pick = new ArrayList<>();
        for (int guard = 0; pick.size() < Math.min(PHOTO_SET, all.length) && guard < 1000; guard++) {
            seed = (seed * 48271L) % 2147483647L;
            String f = all[(int) (seed % all.length)];
            if (!pick.contains(f)) pick.add(f);
        }
        return pick.toArray(new String[0]);
    }

    /** Keep only the current set on disk. */
    private void pruneCachedPhotos(String[] keep) {
        java.io.File[] files = new java.io.File(getFilesDir(), "photos").listFiles();
        if (files == null) return;
        java.util.Set<String> k = new java.util.HashSet<>(Arrays.asList(keep));
        for (java.io.File f : files) if (!k.contains(f.getName())) f.delete();
    }

    /** a photo or the index that failed is not asked for again for this long: not at every rotation of the wallpaper */
    static final long RETRY_MS = 60 * 60 * 1000L;
    private final Map<String, Long> photoFailed = new HashMap<>();

    private boolean failedRecently(String what) {
        Long at = photoFailed.get(what);
        return at != null && System.currentTimeMillis() - at < RETRY_MS;
    }

    /** Off the main thread: refresh the hosted photo list once a day (after a failure, again in an hour). */
    private void refreshPhotoIndex() {
        if (System.currentTimeMillis() - prefs().getLong("photoIndexAt", 0) < INDEX_MAX_AGE_MS) return;
        if (failedRecently("index.json")) return;
        try {
            org.json.JSONArray a = new org.json.JSONArray(new String(download(PHOTO_BASE + "index.json", Bounded.JSON_MAX), "UTF-8"));
            List<String> names = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                String f = a.getJSONObject(i).optString("f");
                if (f.matches("[A-Za-z0-9_-]+\\.jpg")) names.add(f);
            }
            if (!names.isEmpty()) prefs().edit()
                    .putString("photoIndex", android.text.TextUtils.join(",", names))
                    .putLong("photoIndexAt", System.currentTimeMillis()).apply();
        } catch (Exception ignored) {
            photoFailed.put("index.json", System.currentTimeMillis());
        }
    }

    /** At most max bytes (Bounded): the photo list is JSON_MAX, a photo IMAGE_MAX; a longer answer is an IOException and nothing is kept. */
    private static byte[] download(String url, int max) throws java.io.IOException {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        NetLog.count(String.valueOf(c.getURL()));   // G3: the request log (NetLog)
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        try {
            if (c.getResponseCode() != 200) throw new java.io.IOException("HTTP " + c.getResponseCode());
            if (c.getContentLength() > max) throw new java.io.IOException("too large");
            try (java.io.InputStream in = c.getInputStream()) { return Bounded.readAll(in, max); }
        } finally {
            c.disconnect();
        }
    }

    /** Whether these bytes are a picture that decodes (its size is read, not the pixels) and is not absurdly large. */
    private static boolean validImage(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        return o.outWidth > 0 && o.outHeight > 0 && o.outWidth <= 12000 && o.outHeight <= 12000;
    }

    /** Opens the same photo again: the first pass reads only its size. */
    private interface Source { java.io.InputStream open() throws java.io.IOException; }

    /** a photo at about {@code w} px, for a small place */
    private static Bitmap decode(Source source, int w) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (java.io.InputStream in = source.open()) { BitmapFactory.decodeStream(in, null, o); }
        o.inJustDecodeBounds = false;
        o.inSampleSize = Bounded.sampleSize(o.outWidth, w);
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (java.io.InputStream in = source.open()) { return BitmapFactory.decodeStream(in, null, o); }
    }

    /** A photo at about the screen's width: a 4000 px original is not held in memory to be shown on 1920 px. */
    private Bitmap decode(Source source) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (java.io.InputStream in = source.open()) {
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, o);
        }
        o.inJustDecodeBounds = false;
        o.inSampleSize = Bounded.sampleSize(o.outWidth, getResources().getDisplayMetrics().widthPixels);
        int[] to = Ram.low(this) ? WallFirstFrame.decodeTo(o.outWidth, o.inSampleSize, PhotoShrink.LOW) : null;   // 4.4 speed 4, «الوضع الخفيف»: 1280 wide at most, as the hosted photos are kept there
        if (to != null) { o.inScaled = true; o.inDensity = to[0]; o.inTargetDensity = to[1]; }
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (java.io.InputStream in = source.open()) {
            Bitmap b = in == null ? null : BitmapFactory.decodeStream(in, null, o);
            if (b != null && to != null) b.setDensity(getResources().getDisplayMetrics().densityDpi);   // its density was only the way to scale it: drawn px for px as before
            return b;
        }
    }

    // The owner's own photos («صوري»), read from the screensaver app's ConfigProvider (READ_CONFIG, read only).
    static final Uri OWN = Uri.parse("content://sa.urtv.screensaver.config/own");

    /** {how many, mode, rev, the dark ones' numbers}: none, mix and 0 when the screensaver app has none or does not answer */
    private Object[] ownInfo() {
        if (guests != null) return new Object[] {0, "mix", prefs().getLong("ownRev", 0), ""};   // «وضع الضيوف»: our photos only; the same revision, so nothing looks changed
        try (Cursor c = getContentResolver().query(OWN, new String[] {"n", "mode", "rev", "home", "dark"}, null, null, null)) {   // no "dates": the screensaver app does not stat every photo for the home's wallpaper
            // an older screensaver app answers any path with its settings instead: no "n" column, no photos
            if (c != null && c.getColumnIndex("n") == 0 && c.moveToFirst()) {
                int h = c.getColumnIndex("home");   // the home's own choice for «صوري» («مع صورنا», «فقط», «بدون»); an older screensaver says only the mode
                String home = h >= 0 && c.getString(h) != null ? c.getString(h) : c.getString(1);
                int d = c.getColumnIndex("dark");   // 4.4 «صور ليلية»: the numbers of the dark ones; an older screensaver says nothing: none
                return new Object[] {"off".equals(home) ? 0 : c.getInt(0), "off".equals(home) ? "mix" : home, c.getLong(2), d >= 0 ? c.getString(d) : ""};
            }
        } catch (RuntimeException ignored) { }
        return new Object[] {0, "mix", 0L, ""};
    }

    // 4.3: the packs the home's wallpaper rotates (the screensaver app's «المظهر والخلفيات»): which packs and how many photos each, whether «صورنا» is in, and a revision
    static final Uri HOME_PACKS = Uri.parse("content://sa.urtv.screensaver.config/homepacks");
    static final Uri HOME_PACK = Uri.parse("content://sa.urtv.screensaver.config/homepack");

    /** {id -> photos (LinkedHashMap), ours (Boolean), rev (String)}; no packs, ours on and no revision when the screensaver app is older or does not answer */
    private Object[] homePackInfo() {
        java.util.Map<String, Integer> packs = new java.util.LinkedHashMap<>();
        boolean ours = true;
        String rev = "";
        try (Cursor c = getContentResolver().query(HOME_PACKS, null, null, null, null)) {
            if (c != null && c.getColumnIndex("id") >= 0) {   // an older screensaver answers any path with its settings: no such column
                int id = c.getColumnIndex("id"), n = c.getColumnIndex("n"), o = c.getColumnIndex("ours"), r = c.getColumnIndex("rev");
                while (c.moveToNext()) {
                    String pack = c.getString(id);
                    if (pack != null && !pack.isEmpty() && c.getInt(n) > 0) packs.put(pack, c.getInt(n));
                    ours = c.getInt(o) != 0;
                    rev = c.getString(r);
                }
            }
        } catch (RuntimeException ignored) { }
        return new Object[] {packs, ours, rev};
    }

    /** Off the main thread: when the owner's photos or the home's packs changed since the wallpaper was last chosen, show one now. */
    private void checkOwnChanged() {
        new Thread(() -> {
            long rev = (Long) ownInfo()[2];
            String packsRev = (String) homePackInfo()[2];
            if (rev != prefs().getLong("ownRev", 0) || !packsRev.equals(prefs().getString("homePacksRev", ""))) runOnUiThread(() -> { if (!isDestroyed() && resumed) nextWallpaper(); });
        }).start();
    }

    private boolean wallStay;   // 4.4 beta 4: the next nextWallpaper() shows the photo it showed (returnWallpaper), not the next one

    /**
     * 4.4 beta 4 (Xiaomi A14: a new photo at every return to the home): the return's photo. The next one only when the interval is up (WallTurn),
     * else the one shown before (decoded again when it was let go), and the timer keeps the rest of its interval.
     */
    private void returnWallpaper() {
        long at = prefs().getLong("wallpaperAt", 0), now = System.currentTimeMillis();
        if (WallTurn.due(at, now, WALLPAPER_INTERVAL_MS)) { nextWallpaper(); return; }
        wallStay = true;
        nextWallpaper();
        scheduleWallpaper(WallTurn.left(at, now, WALLPAPER_INTERVAL_MS));
    }

    /** Decode the next photo off the main thread, then crossfade it in over the current one (the same one again after returnWallpaper). */
    private void nextWallpaper() {
        final boolean stay = wallStay || lastCfg != null && lastCfg.still;   // «الوضع البسيط» without «تبديل المنظر»: the same photo
        wallStay = false;
        handler.removeCallbacks(rotateWallpaper);
        if (scenesOn || LightStart.on()) return;   // 4.3.3 «الآفاق»: no ordinary photo is decoded while the scene home shows. R-715: nor on a light start
        if (wallpapers.length == 0) return;
        if (!stay) prefs().edit().putLong("wallpaperAt", System.currentTimeMillis()).apply();   // the interval starts now (on this thread: the return's check sees it at once)
        final int gen = ++wallGen;   // a photo that arrives after a newer request is not shown
        if (nightOn) { nightWallpaper(gen, stay); return; }
        new Thread(() -> {
            // 4.3.1 hotfix: what is on the device (the screensaver app's provider, the disk) is read HERE, off the main thread: a dead screensaver process cold-starts for the first query and used to block the home's return
            final Object[] own = ownInfo();
            final int ownCount = (Integer) own[0];
            final boolean only = ownCount > 0 && "only".equals(own[1]);
            final Object[] hp = homePackInfo();
            @SuppressWarnings("unchecked") final java.util.Map<String, Integer> packs = only ? new java.util.LinkedHashMap<String, Integer>() : (java.util.Map<String, Integer>) hp[0];
            if ((Long) own[2] != prefs().getLong("ownRev", 0) || !((String) hp[2]).equals(prefs().getString("homePacksRev", ""))) prefs().edit().putLong("ownRev", (Long) own[2]).putString("homePacksRev", (String) hp[2]).apply();
            final String[] remote = only ? new String[0] : remotePhotos();
            int packSum = 0;
            for (int n : packs.values()) packSum += n;
            // ours (bundled and hosted) come first, then the owner's, then the packs'; ours is out when the setting says so, but never when nothing else is there
            final int base = only ? 0 : ((Boolean) hp[1] || ownCount + packSum == 0) ? wallpapers.length + remote.length : 0;
            final int packBase = base + ownCount;
            final int total = only ? ownCount : packBase + packSum;
            if (wallIndex < 0) wallIndex = prefs().getInt("wallpaper", -1);
            if (!stay || wallIndex < 0) {   // the next one; a return within the interval keeps its own (wallIndex % total below: the same photo)
                wallIndex = (wallIndex + 1) % (total * 4096);   // a counter: the position inside a round, and the round
                prefs().edit().putInt("wallpaper", wallIndex).apply();
            } else wallIndex %= total * 4096;
            final int idx = only ? wallIndex % total : WallShuffle.of(total, wallIndex / total)[wallIndex % total];
            final String fallback = "wallpapers/" + wallpapers[idx % wallpapers.length];
            // 1. what is on the device now, at once: the owner's photo, the hosted one already kept, else the bundled one
            Bitmap bm = null;
            java.io.File f = null;
            String packKey = null;
            if (!only && idx >= packBase) {   // a pack's photo: the screensaver app's provider serves it (read only)
                int k = idx - packBase;
                for (java.util.Map.Entry<String, Integer> e : packs.entrySet()) {
                    if (k < e.getValue()) {
                        final Uri photo = HOME_PACK.buildUpon().appendPath(e.getKey()).appendPath(String.valueOf(k + 1)).build();
                        try { bm = decode(() -> getContentResolver().openInputStream(photo)); packKey = "pack:" + e.getKey() + ":" + (k + 1); } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
                        break;
                    }
                    k -= e.getValue();
                }
            } else if (idx >= base) {
                final Uri photo = OWN.buildUpon().appendPath(String.valueOf(idx - base + 1)).build();
                try {
                    bm = decode(() -> getContentResolver().openInputStream(photo));
                } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
            } else if (idx >= wallpapers.length && idx - wallpapers.length < remote.length) {
                f = new java.io.File(getFilesDir(), "photos/" + remote[idx - wallpapers.length]);
                if (f.isFile()) {
                    final java.io.File kept = f;
                    try { bm = decode(() -> new java.io.FileInputStream(kept)); } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
                }
            }
            final boolean needsDownload = f != null && bm == null;
            String key = bm == null ? null : packKey != null ? packKey : idx >= base ? "own:" + (idx - base + 1) + ":" + own[2] : f != null ? "photo:" + f.getName() : null;
            if (bm == null) {
                try { bm = decode(() -> getAssets().open(fallback)); key = "bundled:" + fallback; }
                catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }   // R-772: no memory for a photo now: the one on the screen stays (it ended the whole home)
            }
            showWallpaperIfCurrent(bm, gen, key);
            if (gen == wallGen) GlassSource.update(this, bm, key);   // the glass look's backdrop: made again only for another photo
            if (gen == wallGen) readGlassBackdrop();   // 4.5 «زجاجي»: the bar's glass follows it
            if (only) return;   // no network while only the owner's photos show
            if (!NetGate.allowed(resumed, NetGateAndroid.displayOn(this))) return;   // another app came up, or standby: no network; the next rotation on return asks
            // 2. then the network: the photo list (once a day), the cache pruned, and the hosted photo if it was missing
            refreshPhotoIndex();
            pruneCachedPhotos(remotePhotos());
            if (!needsDownload || !Arrays.asList(remotePhotos()).contains(f.getName()) || failedRecently(f.getName())) return;
            try {
                byte[] data;
                try { data = download(PHOTO_BASE + f.getName(), Bounded.IMAGE_MAX); }
                catch (java.io.IOException e) { photoFailed.put(f.getName(), System.currentTimeMillis()); throw e; }
                if (!validImage(data)) { photoFailed.put(f.getName(), System.currentTimeMillis()); return; }   // not kept, not asked for again for an hour
                java.io.File dir = f.getParentFile();
                if (dir.isDirectory() || dir.mkdirs()) {
                    java.io.File tmp = new java.io.File(dir, f.getName() + ".tmp");
                    data = PhotoShrink.toSize(data, Ram.low(this) ? PhotoShrink.LOW : PhotoShrink.screenMax(this));   // P8: kept at screen size; G3: the TV's own (1280 on a 720p screen), 1280 on a weak TV («خفيف»)
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) { out.write(data); }
                    if (!tmp.renameTo(f)) tmp.delete();
                }
                final java.io.File got = f;
                Bitmap fresh = got.isFile() ? decode(() -> new java.io.FileInputStream(got)) : null;
                showWallpaperIfCurrent(fresh, gen, "photo:" + got.getName());
                if (gen == wallGen) GlassSource.update(this, fresh, "photo:" + got.getName());
                if (gen == wallGen) readGlassBackdrop();
            } catch (java.io.IOException | RuntimeException | OutOfMemoryError ignored) { }
        }).start();
        scheduleWallpaper(WALLPAPER_INTERVAL_MS);
    }

    private int wallGen;   // counts the requests for a wallpaper (main thread)

    /** From the loading thread: shown only if no newer request has been made since this one started. */
    private void showWallpaperIfCurrent(Bitmap bm, int gen, String key) {
        if (bm != null) runOnUiThread(() -> { if (gen == wallGen) showWallpaper(bm, key); });
    }

    private void showWallpaper(Bitmap bm, String key) {
        if (bm == null || isDestroyed()) return;
        wallShownKey = key;
        wallShownRev = prefs().getString("homePacksRev", "");   // a pack's photo keeps its number when the pack changes
        if (resumed) askPass();
        wallKept = bm; wallKeptKey = key;   // 4.4 beta 4: kept for the return after a light trim (WallKeep)
        // Swap roles: the old front becomes the back, the new photo fades in on top.
        final ImageView old = wallFront;
        wallFront = wallBack;
        wallBack = old;
        ViewGroup root = (ViewGroup) wallFront.getParent();
        root.removeView(wallFront);
        root.addView(wallFront, 1, new FrameLayout.LayoutParams(-1, -1));
        wallFront.setImageBitmap(bm);
        wallFront.setScaleX(1f);   // a layer never comes back with the zoom of the photo it showed before (PhotoGlass zooms the new one when it has a cut-out)
        wallFront.setScaleY(1f);
        wallFront.setTranslationX(0);   // nor its crop (PhotoGlass frames the new one)
        wallFront.setTranslationY(0);
        if (stage() != null) stage().wall(bm);
        if (photoGlass != null) photoGlass.show(bm, key, NetGate.allowed(resumed, NetGateAndroid.displayOn(this)));   // after the swap: its zoom is the new photo's
        fullPhotoShown = true;
        logFirstPhoto("full photo");
        if (!sharpLogged) { sharpLogged = true; android.util.Log.i("UrTVHome", "resume to sharp photo: " + (SystemClock.elapsedRealtime() - resumeAt) + " ms"); }
        final Bitmap forSmall = bm;
        final String photo = key == null ? null : key + "|" + prefs().getString("homePacksRev", "");   // a pack's photo keeps its number when the pack changes
        if (WallFirstFrame.smallDue(photo, smallOf, smallPhoto != null)) new Thread(() -> saveSmallPhoto(forSmall, photo), "wall-small").start();
        wallFront.setAlpha(0f);
        final ImageView shown = wallFront;
        shown.animate().alpha(1f).setDuration(nightQuick ? 0 : firstWallpaper ? 600 : 2000).withEndAction(() -> {
            // release the previous photo: the view this fade was above, not whichever is behind by now (a newer photo may have swapped them)
            if (old != wallFront && old != shown) old.setImageDrawable(null);
        }).start();
        shadeWords(nightQuick ? 0 : firstWallpaper ? 600 : 2000);   // R-979: turns with the photo
        firstWallpaper = false;
        if (stage() == null) nightReady();   // (a look with its own stage: when its picture is whole)
        if (stage() != null && stage().covers()) { shown.animate().cancel(); shown.setAlpha(1f); old.setImageDrawable(null); }   // «كنبة»: a scene is over it and fades out itself: never two half pictures over black
    }

    private boolean firstWallpaper = true;

    private volatile boolean resumed;   // (read by the photo thread too) home is in front: only then does the photo rotation run

    private void scheduleWallpaper(long delay) {
        handler.removeCallbacks(rotateWallpaper);
        if (!resumed) return;
        if (lastCfg != null && lastCfg.still) return;   // «الوضع البسيط» without «تبديل المنظر»
        handler.postDelayed(rotateWallpaper, Math.max(1000, delay));
    }

    /** The art redrawn at the size a tile shows it (never enlarged); a banner fills the 16:9 card, an icon fits inside it. */
    private Drawable fitted(Drawable d, boolean banner) {
        int w = Math.round(getResources().getDisplayMetrics().widthPixels / (float) MIN_DOCK * 1.12f), h = w * 9 / 16;   // the focused tile grows 12%
        int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) return d;
        boolean whole = banner && BannerFit.contain(iw, ih, w, h);   // 4.4 beta 4: a banner of another shape is shown whole, not cut by the tile's fill
        float f = whole ? Math.min(w / (float) iw, h / (float) ih) : banner ? Math.max(w / (float) iw, h / (float) ih) : Math.min(h / (float) iw, h / (float) ih);
        try {
            if (banner && !whole) {   // R-1061: a small emblem on one flat colour: drawn as large as an icon is, its own ground going on round it
                Bitmap s = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888);
                d.setBounds(0, 0, 160, 90);
                d.draw(new Canvas(s));
                int[] px = new int[160 * 90];
                s.getPixels(px, 0, 160, 0, 0, 160, 90);
                s.recycle();
                float[] at = TileArt.emblem(px, 160, 90);
                if (at != null) {
                    Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    bm.eraseColor(px[0]);
                    float full = 1 / at[2];
                    d.setBounds(Math.round(-at[0] * full * w), Math.round(-at[1] * full * h), Math.round((1 - at[0]) * full * w), Math.round((1 - at[1]) * full * h));
                    d.draw(new Canvas(bm));
                    return new BitmapDrawable(getResources(), bm);
                }
            }
            if (f >= 1f && !whole) return d;
            int bw = banner ? w : Math.max(1, Math.round(iw * f)), bh = banner ? h : Math.max(1, Math.round(ih * f));   // a whole banner: 16:9, the picture in its middle
            Bitmap bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            int dw = Math.round(iw * f), dh = Math.round(ih * f);
            d.setBounds((bw - dw) / 2, (bh - dh) / 2, (bw - dw) / 2 + dw, (bh - dh) / 2 + dh);
            d.draw(c);
            return new BitmapDrawable(getResources(), bm);
        } catch (RuntimeException | OutOfMemoryError e) {
            return d;
        }
    }

    /** Average the banner's vivid pixels, then push saturation so the glow reads as a colour. */
    private int sampleColor(String pkg, Drawable d) {
        Integer cached = colorCache.get(pkg);
        if (cached != null) return cached;
        int color = 0xFF3A3A3A;
        try {
            Bitmap bm = Bitmap.createBitmap(24, 14, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            d.setBounds(0, 0, 24, 14);
            d.draw(c);
            float[] hsv = new float[3];
            double r = 0, g = 0, b = 0, w = 0;
            for (int y = 0; y < 14; y++) for (int x = 0; x < 24; x++) {
                int p = bm.getPixel(x, y);
                if (Color.alpha(p) < 128) continue;
                Color.colorToHSV(p, hsv);
                double weight = 0.05 + hsv[1] * hsv[2];
                r += Color.red(p) * weight; g += Color.green(p) * weight; b += Color.blue(p) * weight; w += weight;
            }
            bm.recycle();
            if (w > 0) {
                Color.colorToHSV(Color.rgb((int) (r / w), (int) (g / w), (int) (b / w)), hsv);
                if (hsv[1] > 0.12f) { hsv[1] = Math.max(hsv[1], 0.75f); hsv[2] = 0.85f; }
                else { hsv[1] = 0f; hsv[2] = 0.45f; }
                color = Color.HSVToColor(hsv);
            }
        } catch (RuntimeException ignored) { }
        colorCache.put(pkg, color);
        return color;
    }

    // ---------------------------------------------------------------- entrance

    private void playEntrance() {
        View header = hero.getChildAt(0);
        header.setAlpha(0f);
        header.setTranslationY(-dp(12));
        header.animate().alpha(1f).translationY(0).setDuration(500).setStartDelay(80).start();
        title.setAlpha(0f);
        titleTo = 1f;
        title.animate().alpha(1f).setDuration(500).setStartDelay(200).start();
        for (int i = 0; i < dockRow.getChildCount(); i++) {
            View t = dockRow.getChildAt(i);
            t.setAlpha(0f);
            t.setTranslationY(dp(24));
            t.animate().alpha(1f).translationY(0).setInterpolator(new DecelerateInterpolator(2f))
                    .setDuration(450).setStartDelay(160 + i * 60L).start();
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Switch to a passthrough input (HDMI1, HDMI2, AV, …). The standard
     *  TvContract passthrough URI only resolves when a Live-TV app registers
     *  it as implicit; some vendor TV apps (TCL's com.tcl.tv/.TVActivity on
     *  this hardware) handle it only when the intent names the component
     *  explicitly. Try the implicit intent first, then every VIEW activity of
     *  each live TV app this TV has (TvVendor: TCL, CultraView, MediaTek…),
     *  then the TV's own source picker, then its live TV app, then Settings. */
    private void openPassthroughInput(TvInputInfo t) {
        Uri uri = TvContract.buildChannelUriForPassthroughInput(t.getId());
        Intent base = new Intent(Intent.ACTION_VIEW, uri);
        base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (launch(base)) return;
        for (String live : TvVendor.usable(getString(R.string.live_tv_package), TvVendor.LIVE_TV, c -> isInstalled(TvVendor.pkg(c)))) {
            // Query every activity in the Live-TV package that advertises VIEW
            // and try each with the URI.
            Intent probe = new Intent(Intent.ACTION_VIEW).setPackage(TvVendor.pkg(live));
            List<ResolveInfo> handlers = getPackageManager().queryIntentActivities(probe,
                    PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo ri : handlers) {
                Intent explicit = new Intent(Intent.ACTION_VIEW, uri);
                explicit.setClassName(ri.activityInfo.packageName, ri.activityInfo.name);
                explicit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (launch(explicit)) return;
            }
        }
        Intent panel = systemInputs();
        Intent signal = cvteSignal();
        String step = TvVendor.inputFallback(inputPickerPkg != null, panel != null, signal != null, liveTvPkg != null);   // #54: Skyworth, MediaTek: no app took the link
        String fallback = inputPickerPkg != null ? inputPickerPkg : liveTvPkg;
        if ("inputs".equals(step)) {
            launchGuarded(ParentalPolicy.INPUT_PICKER, panel, "كل المصادر");
        } else if ("signal".equals(step)) {
            launchGuarded(ParentalPolicy.INPUT_PICKER, signal, "كل المصادر");   // a CVTE board's own source screen (PR #17)
        } else if (fallback != null) {
            guarded(ParentalPolicy.INPUT_PICKER, TvVendor.pkg(fallback), "كل المصادر", () -> openPackage(fallback));
        } else {
            launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون");
        }
    }

    /** A CVTE board's own source screen (TvVendor.CVTE_SIGNAL), or null when nothing on this TV answers it. */
    private Intent cvteSignal() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(TvVendor.CVTE_SIGNAL));
        try {
            return getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY) != null ? i : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The TV system's own inputs panel (TvVendor.SYSTEM_INPUTS), or null when nothing on this TV answers it. */
    private Intent systemInputs() {
        Intent i = new Intent(TvVendor.SYSTEM_INPUTS);
        try {
            return getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY) != null ? i : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * «The TV»: the tuner. Where the TV's live TV app only resumes the last input used (TCL's: the last HDMI, GitHub #54) the TV's own source picker opens instead of the wrong
     * input; elsewhere the live TV app opens as it always did (TvVendor.tvStep); with neither, the TV's settings. Behind the same locks as the inputs list.
     */
    private void openLiveTv() {
        findTvApps();
        Intent panel = systemInputs();
        String step = TvVendor.tvStep(TvVendor.pkg(liveTvPkg), inputPickerPkg != null, liveTvPkg != null, panel != null);
        if ("inputs".equals(step)) launchGuarded(ParentalPolicy.INPUT_PICKER, panel, "كل المصادر");
        else if ("live".equals(step)) guarded(ParentalPolicy.INPUT_LIVE_TV, TvVendor.pkg(liveTvPkg), "البث التلفزيوني", () -> openPackage(liveTvPkg));
        else if ("picker".equals(step)) guarded(ParentalPolicy.INPUT_PICKER, TvVendor.pkg(inputPickerPkg), "كل المصادر", () -> openPackage(inputPickerPkg));
        else launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون");
    }

    /** This TV's live TV app and source picker (TvVendor): the configured one if the TV has it, else the first known one it has; null for none. */
    private void findTvApps() {
        liveTvPkg = TvVendor.first(getString(R.string.live_tv_package), TvVendor.LIVE_TV, this::canOpen);
        inputPickerPkg = TvVendor.first(getString(R.string.input_picker_package), TvVendor.PICKERS, this::canOpen);
    }

    /** Can this candidate (a package, or package/activity) be opened on this TV? */
    private boolean canOpen(String candidate) {
        String pkg = TvVendor.pkg(candidate), cls = TvVendor.cls(candidate);
        if (!isInstalled(pkg)) return false;
        PackageManager pm = getPackageManager();
        if (cls != null) return pm.resolveActivity(new Intent().setClassName(pkg, cls), 0) != null;
        return pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null
                || !pm.queryIntentActivities(new Intent(Intent.ACTION_VIEW).setPackage(pkg), PackageManager.MATCH_DEFAULT_ONLY).isEmpty();
    }

    // ---------------------------------------------------------------- the family lock (Parental)

    /**
     * Everything the home screen opens for a person comes through here: it runs {@code go} now, or after the PIN when one of the
     * path's targets is locked (ParentalPolicy). With nothing set it is a plain call.
     */
    private void guarded(int path, String pkg, String name, Runnable go) {
        String[] t = ParentalPolicy.targets(path, pkg);
        if (guests != null) {   // «وضع الضيوف»: the settings by their app's own tile, and the screensaver's by a long OK, ask as the settings do (Parental.needsPin)
            boolean theirs = pkg != null && pkg.equals(packageOf(new Intent(Settings.ACTION_SETTINGS)));
            if (theirs || path == ParentalPolicy.PILL_SAVER_SETTINGS) { t = Arrays.copyOf(t, t.length + 1); t[t.length - 1] = theirs ? ParentalPolicy.TV_SETTINGS : ParentalPolicy.OWN_SETTINGS; }
        } else if (path == ParentalPolicy.PILL_SAVER_SETTINGS && WatchTime.over(this)) {   // «وقت المشاهدة» is over: the screensaver starts, its settings (the games are there) ask
            t = Arrays.copyOf(t, t.length + 1);
            t[t.length - 1] = ParentalPolicy.OWN_SETTINGS;
        }
        Parental.guard(this, this::adhanTakes, name, t, go, () -> { });
    }

    /** the same question over the window of every app, which is in front (R-1510) */
    private static void guarded(AllAppsActivity window, int path, String name, Runnable go) { Parental.guard(window, Parental.adhanFirst(window), name, ParentalPolicy.targets(path, null), go, () -> { }); }

    /** An intent behind a pill or the menu: locked by the pill's own name, or by the app it opens. */
    private void launchGuarded(int path, Intent i, String name) {
        guarded(path, packageOf(i), name, () -> launch(i));
    }

    /**
     * R-563 (report 837): the first of these that starts. launch() swallows a refusal (an activity that resolves but is not exported, or has no
     * CATEGORY_DEFAULT: ActivityNotFoundException / SecurityException), so the tile did nothing; now the next one is tried. Locked as launchGuarded locks the first.
     */
    private void launchFirstGuarded(int path, java.util.List<Intent> tries, String name) {
        if (tries == null || tries.isEmpty()) return;
        guarded(path, packageOf(tries.get(0)), name, () -> { for (Intent i : tries) if (launch(i)) return; });
    }

    private String packageOf(Intent i) {
        if (i.getComponent() != null) return i.getComponent().getPackageName();
        ResolveInfo ri = getPackageManager().resolveActivity(i, 0);
        return ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName;
    }

    private boolean launch(Intent i) { return launch(i, null); }

    private boolean launch(Intent i, Bundle how) {
        try {
            if (!i.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i, how);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean isInstalled(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Opens an app by its launcher entry; "package/activity" (TvVendor) opens that activity. */
    private void openPackage(String pkg) {
        String cls = TvVendor.cls(pkg);
        if (cls != null) {
            launch(new Intent(Intent.ACTION_MAIN).setClassName(TvVendor.pkg(pkg), cls));
            return;
        }
        Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) launch(i);
    }

    /**
     * Our settings: the screensaver app's settings screen, behind «قفل الإعدادات» (@urtv), as the control center's tile and the remote's
     * Settings key ask for it. Without that app (or an old one without the screen) the key falls back to the TV's own settings.
     */
    /** 4.3.1 «المدينة»: the screensaver app's settings, which open its city chooser at once (the same chooser as its first row) */
    private void openCity() {
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".SettingsActivity")).putExtra("pickCity", true);
        if (getPackageManager().resolveActivity(i, 0) != null) guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("المدينة"), () -> launch(i));
        else openSaverInstall();   // 4.3.2: the second app is not here: «ثبّت الجزء الثاني», never nothing
    }

    /** 4.3.2 «ثبّت الجزء الثاني»: the screen that installs the screensaver app (the settings) when a TV has only the home (SaverInstallRule) */
    void openSaverInstall() {
        guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("ثبّت الجزء الثاني"), () -> launch(new Intent(this, InstallSaverActivity.class)));
    }

    private void openOurSettings(boolean orTvSettings) { openOurSettings(orTvSettings, null); }

    /**
     * 4.3.1 «تلفزيونك»: the screensaver app's hub (markets, matches, games, settings): what the control center's row, the remote's Settings key and the
     * clean home's button open now, so the games are one press away. {@code window}: "games" opens that window at once. A screensaver of 4.2 has no hub: its settings, as before.
     */
    private void openOurSettings(boolean orTvSettings, String window) {
        Intent hub = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".YourTvHubActivity"));
        // 4.4: «تلفزيونك» always starts at its own root (a fresh task): the screensaver app keeps ONE task, so a hub resumed after Home came back with the
        // games still on top of it (4.3.4: the same for a screensaver task left open with its settings or preview)
        hub.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (window != null) hub.putExtra("open", window);
        Intent i = getPackageManager().resolveActivity(hub, 0) != null ? hub
                : new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".SettingsActivity"));
        if (getPackageManager().resolveActivity(i, 0) != null) {
            guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("تلفزيونك"), () -> launch(i));
        } else if (orTvSettings) {
            launchGuarded(ParentalPolicy.REMOTE_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون");
        } else {
            openSaverInstall();   // 4.3.2: «تلفزيونك», the clean home's button, the pill: the second app is missing, so it is offered, never nothing
        }
    }

    /**
     * 4.4 beta 4 (the tester, build 654: in «كنبة» nothing on the home said «الإعدادات», and «تلفزيونك» in the control centre was not read as them):
     * «الإعدادات» of the control centre and of the apps row open our settings screen itself, a fresh task (Back is the home), under the same lock as
     * «تلفزيونك». No settings screen (the second app missing): what «تلفزيونك» does.
     */
    private void openSettingsScreen() {
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".SettingsActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (getPackageManager().resolveActivity(i, 0) == null) { openOurSettings(false); return; }
        guarded(ParentalPolicy.OUR_SETTINGS, null, S.t("الإعدادات"), () -> launch(i));
    }

    /** The screensaver now: its full-screen preview (the same page; Home or Back leaves it). An older app without it opens its settings. */
    private void startSaver() {
        if (saverPass.running()) return;   // a second OK while the first start is on its way (R-1450; 2.5 s at the most)
        Intent i = new Intent().setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + ".MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);   // fresh each time, with today's settings
        if (Guests.on(this)) i.putExtra("guests", true);   // its first page knows, whatever became of the telling
        if (passToSaver()) return;
        Guests.whenTold(() -> { if (getPackageManager().resolveActivity(i, 0) != null) launch(i); else openPackage(SAVER_PKG); });
    }

    // ---- R-1450 the home and the screensaver as one screen (SaverPass)
    private final SaverPass saverPass = new SaverPass();
    private boolean passOn;   // R-1692 «حركة فتح شاشة التوقف» (ConfigSnapshot.homePass), taken with the settings: off until the person chooses it

    /** asked on a thread at every return and for every new photo: nothing is asked at the press */
    void askPass() {
        if (!passOn) { saverPass.ask(this, null, 0, 0); return; }   // R-1692: off until it is chosen; nothing is asked, and an answer from before is dropped
        saverPass.ask(this, animationsOn && Motion.move(this) > 0 && guests == null && !cleanShown && !scenesOn && homeRoot != null ? SaverPass.name(wallShownKey, nightOn, nightFajr, nightIsha) : null, homeRoot == null ? 0 : homeRoot.getWidth(), homeRoot == null ? 0 : homeRoot.getHeight());
    }

    /** the home as it stands, when the screensaver can go on from it; null: any doubt */
    private SaverPass.Now passNow() {
        if (!passOn) return null;
        if (screenTold != null && screenTold.blind()) return null;   // R-1748: a window Android does not draw (R-1725) moves nothing
        if (calmWindow.steps.on()) return null;   // nor one that is being made new behind its own picture (R-1770)
        if (!resumed || !hasWindowFocus() || lastCfg == null || !lastCfg.real() || !animationsOn || Motion.move(this) == 0 || guests != null || Guests.on(this) || cleanShown || scenesOn || sport != null && !clock.isShown()) return null;
        if (!Guests.told() || cleaner != null && cleaner.up()) return null;   // R-1694 the guests' switch is still on its way to the screensaver; R-1695 the line of «تنظيف» stands over the home
        if (overHome() != OverHome.HOME || asideGround != null || nightVeil != null || Asleep.on(this) || NowPlaying.adhanLive() || edit != null || appsEdit != null || Parental.state(this).kids || WatchTime.over(this)) return null;
        if (stage() != null && stage().covers() || wallFront.getAlpha() < 1f || wallFront.getScaleX() != 1f || wallFront.getTranslationX() != 0 || wallFront.getTranslationY() != 0 || !wallFront.isShown()) return null;   // a photo on its way, or laid otherwise (PhotoGlass)
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (homeRoot.getWidth() != dm.widthPixels || homeRoot.getHeight() != dm.heightPixels || !(wallFront.getDrawable() instanceof BitmapDrawable) || clockNow == null) return null;
        SaverPass.Now n = new SaverPass.Now();
        n.photo = ((BitmapDrawable) wallFront.getDrawable()).getBitmap();
        n.key = SaverPass.name(wallShownKey, nightOn, nightFajr, nightIsha);
        if (n.key == null || n.photo == null || n.photo.isRecycled() || !saverPass.ready(n.key, dm.widthPixels, dm.heightPixels)) return null;
        int h = clockNow.get(Calendar.HOUR_OF_DAY), at = String.valueOf(clock.getText()).indexOf(':');
        if (at < 1) return null;   // hands
        n.hour = clock.getText().toString().substring(0, at);
        n.minute = clock.getText().toString().substring(at + 1);
        n.word = ClockText.suffix(h, lastCfg.clock24());
        n.minutes = h * 60 + clockNow.get(Calendar.MINUTE);
        n.url = "#" + lastCfg.fragment;
        boolean header = stage() == null && !bigClockOn && clock.isShown();
        n.clock = header ? clock : null;
        n.small = header ? ampm : null;
        n.page = scroll;
        n.root = homeRoot;
        return n;
    }

    /** the same start as startSaver's, the home's last moment played over it; false: not from here, nothing was done */
    private boolean passToSaver() {
        SaverPass.Now n = passNow();
        if (n == null) return false;
        Intent i = new Intent().setComponent(new ComponentName(SAVER_PKG, SAVER_PKG + "." + SaverPass.ACTIVITY)).putExtra(SaverPass.PHOTO, n.key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (!saverPass.begin(this, n)) return false;
        if (launch(i, android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())) return true;   // no movement of Android's own between the two
        saverPass.end();   // an older screensaver without it
        return false;
    }

    static final int GOLD = 0xFFD6AF6B;
    static final String SAVER_PKG = "sa.urtv.screensaver";

    /** 4.4 «أجزاء UrTV»: «شاشة التوقف» off hands the TV back its own screensaver (on: ours again, only after our own hand-off); off the UI thread */
    private Boolean saverPartWas;
    private void saverPart(boolean off) {
        Boolean was = saverPartWas;
        saverPartWas = off;
        if (was != null ? was == off : !off) return;   // nothing changed (and on, at the first read: nothing to do)
        final Context app = getApplicationContext();
        new Thread(() -> android.util.Log.i("UrTVParts", "screensaver part " + (off ? "off: " : "on: ") + sa.urtv.home.setup.SaverHandoff.apply(app, off)), "saver-part").start();
    }

    /**
     * 4.4 «ابدأ بـ» (the owner): once on a TV that has not answered it, on the screensaver's own screen: a new TV with the focus on «كامل» (review F147: one OK on «نظيف» turned the adhan and more off), a TV
     * that got 4.4 as an update as a welcome with the focus on «خلّه مثل ما هو». Never in kids mode or «الوضع البسيط», never twice in a run
     * of the app (R-1126: kept by the page itself, a home that Android built again behind the question asked it a second time, also right after the answer).
     * Only a real answer of the screensaver may open it (R-1138): the copy kept on disk, which a cold start draws from, can be from before the person answered.
     * Left without an answer it waits 12 hours, also over a new start of the home or a power cut (R-1142, StartAsk).
     */
    private static boolean startAsked;
    private void askStart(ConfigSnapshot cfg) {
        if (startAsked || !cfg.real() || cfg.startSeen() || !resumed || cleanShown || guests != null || Parental.state(this).kids || sa.urtv.home.setup.SetupHook.setupRunning()) return;   // F147: never on top of a setup's screens (asked again at the next resume)
        android.content.SharedPreferences kept = getSharedPreferences("start_ask", MODE_PRIVATE);
        long now = System.currentTimeMillis();
        int may = StartAsk.now(kept.getLong("askedAt", 0), now, android.os.SystemClock.elapsedRealtime());   // R-1142: left unanswered, not again for 12 hours, whoever ended the home meanwhile
        if (may == StartAsk.LATER) return;
        startAsked = true;   // also when it is too early: this run does not open it in the middle of an evening
        if (may == StartAsk.NOT) return;
        boolean fresh;
        try {
            android.content.pm.PackageInfo i = getPackageManager().getPackageInfo(getPackageName(), 0);
            fresh = i.firstInstallTime == i.lastUpdateTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { fresh = false; }
        // it changes the TV's settings, so it is behind the same family lock as the screensaver's settings (with no lock it just opens)
        final Intent page = new Intent().setClassName(SAVER_PKG, SAVER_PKG + ".StartActivity").putExtra("welcome", !fresh);
        new Thread(() -> {
            kept.edit().putLong("askedAt", now).commit();   // on disk before the page is there: the TV may end the home behind it. Off the UI thread
            runOnUiThread(() -> {
                if (this.resumed && !isDestroyed()) launchGuarded(ParentalPolicy.PILL_SAVER_SETTINGS, page, "ابدأ من جديد");
                else { kept.edit().remove("askedAt").apply(); startAsked = false; }   // another app came first, or this page was built again: nobody saw it, so it is not counted
            });
        }, "start-ask").start();
    }
    private final Map<String, Typeface> fonts = new HashMap<>();

    /** Thmanyah from assets/fonts; any old family name maps to the nearest weight. */
    /** 4.4 (R-401): the TV took Home back at a boot: said once, after the first frame, never over the adhan or a kick-off notice (then at the next resume) */
    private void roleNotice() {
        String text = RoleNotice.pending();
        if (text == null || !resumed || guests != null || isDestroyed() || isFinishing()) return;
        if (!lostLooked) return;   // R-1440: checkLost first: its bar says the same, with the button
        if (NowPlaying.adhanLive() || KickoffOverlay.showing()) return;
        if (HomeNotice.show(homeRoot, text, font("regular"), Ram.low(this))) RoleNotice.shown();
    }

    /** 4.4 (R-475): the TV reset the screensaver the person chose and we may not put it back: said once, as roleNotice */
    private void saverKeepNotice() {
        String text = sa.urtv.home.setup.SaverKeep.pending();
        if (text == null || !resumed || guests != null || isDestroyed() || isFinishing()) return;
        if (NowPlaying.adhanLive() || KickoffOverlay.showing() || RoleNotice.pending() != null) return;
        if (HomeNotice.show(homeRoot, text, font("regular"), Ram.low(this))) sa.urtv.home.setup.SaverKeep.shown();
    }

    /** R-412: a HOME start of our home: the kind of app that asked for it (HomeCaller), one fixed-word line */
    private void logHomeCaller(Intent intent) {
        try {
            if (intent == null || intent.getCategories() == null || !intent.getCategories().contains(Intent.CATEGORY_HOME)) return;
            android.net.Uri r = android.os.Build.VERSION.SDK_INT >= 22 ? getReferrer() : null;
            String pkg = r != null && "android-app".equals(r.getScheme()) ? r.getHost() : null;
            android.util.Log.i("UrTVHomeCaller", "home started by: " + HomeCaller.word(pkg));
        } catch (RuntimeException ignored) { }
    }

    private Typeface font(String family) {
        String file = family.contains("display") ? "ThmanyahDisplay-Bold"
                : family.contains("thin") || family.contains("light") ? "Thmanyah-Light"
                : family.contains("medium") ? "Thmanyah-Medium" : "Thmanyah-Regular";
        Typeface tf = fonts.get(file);
        if (tf == null) {
            try { tf = Typeface.createFromAsset(getAssets(), "fonts/" + file + ".otf"); }
            catch (RuntimeException e) { tf = Typeface.create("sans-serif", Typeface.NORMAL); }
            fonts.put(file, tf);
        }
        return tf;
    }

    private TextView text(float sp, String family, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(font(family));
        t.setTextColor(color);
        return t;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static FrameLayout.LayoutParams lp(int w, int h, int gravity, int l, int t, int r, int b) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, gravity);
        p.setMargins(l, t, r, b);
        return p;
    }

    private static LinearLayout.LayoutParams llp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    /** llp with the side margins by reading order: start is the right in Arabic (exactly llp(w, h, end, t, start, b)), the left in English */
    private static LinearLayout.LayoutParams sideLlp(int w, int h, int start, int t, int end, int b) {
        return Dir.rtl() ? llp(w, h, end, t, start, b) : llp(w, h, start, t, end, b);
    }

    private static int withAlpha(int c, float a) {
        return Color.argb(Math.round(a * 255), Color.red(c), Color.green(c), Color.blue(c));
    }


    /** The adhan's rule for a key; the PIN keypad (a dialog, with a key path of its own) asks it first too, so nothing in the family lock can hold the adhan. */
    private boolean adhanTakes(KeyEvent e) {
        boolean adhan = NowPlaying.adhanLive();
        boolean card = duaCard != null && duaCard.showing();   // 4.4: a dua's card is the bar for the keys: OK on its «إيقاف» stops it
        int stop = adhanKeys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), adhan, adhanBar.getVisibility() == View.VISIBLE || card,
                getCurrentFocus() == adhanBar || (card && getCurrentFocus() == duaCard.stop), adhan && NowPlaying.adhanStopKey(this));
        if (stop == AdhanKeys.STOP) NowPlaying.stopAdhan(this);
        return stop != AdhanKeys.PASS;
    }

    /** the home in front (onResume to onPause), for keyFromService */
    private static java.lang.ref.WeakReference<MainActivity> front = new java.lang.ref.WeakReference<>(null);

    /** TypeService saw the Settings key while this home is in front, on a TV whose system keeps it from us (SettingsKey.TO_HOME): our key path */
    static void keyFromService(KeyEvent e) {
        MainActivity a = front.get();
        if (a != null && a.resumed && !a.isDestroyed()) a.dispatchKeyEvent(e);
    }

    /** `dock.sh key learn`: the teach screen over this home, behind «قفل الإعدادات» as from the settings; false: this home is not in front, or kids mode is on */
    static boolean openTeach() {
        final MainActivity a = front.get();
        if (a == null || !a.resumed || a.isDestroyed() || Parental.state(a).kids) return false;
        a.handler.post(() -> a.launchGuarded(ParentalPolicy.OUR_SETTINGS, new Intent(a, TeachKeyActivity.class), "أزرار الريموت"));
        return true;
    }

    /** 4.4 «علّم زر»: the add-on saw a taught button while this home is in front: one press on our own key path. False: another screen of ours is in front. */
    static boolean pressFromService(int code, int scan) {
        final MainActivity a = front.get();
        if (a == null || !a.resumed || a.isDestroyed()) return false;
        final long t = SystemClock.uptimeMillis();
        a.handler.post(() -> {
            keyFromService(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, 0, -1, scan));
            keyFromService(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, 0, -1, scan));
        });
        return true;
    }

    /**
     * 4.4 beta 4 (the tester: `wm size 1280x720` at runtime left the home with only the clock and the weather; the app row and the card were laid out in
     * the old size, off the new screen): the home declares configChanges for the screen's size and density, so Android does not make it again; the
     * layout is built from the screen's pixels, so a change of size or of density makes the home again (what a restart does). Nothing else (the dark
     * look, the keyboard) does. Both sides are the TV's own numbers (attachBaseContext keeps them), never ours after ScreenFit: a TV at density 640
     * would else make its home again on every change of anything.
     */
    private int builtWidthDp, builtHeightDp, builtDensityDpi;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (safeRedirect) return;   // it drew nothing
        if (builtWidthDp == 0) return;
        if (c.screenWidthDp != builtWidthDp || c.screenHeightDp != builtHeightDp || c.densityDpi != builtDensityDpi) recreate();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) watchKey();   // 4.4 beta 3: the frozen-screen watchdog
        sa.urtv.home.setup.HomeState.startIsFine(this);   // 4.4: a key came: this start of the TV is not a short one (ShortStarts)
        if (!remoteKeyed) { remoteKeyed = true; if (nudgeIsRemote) updateHomeNudge(false); }   // 4.4 (R-594): a key came: the remote lives
        CouchStage.keyAt = e.getEventTime();   // R-775: a scene does not change under a walking hand
        if (e.getAction() == KeyEvent.ACTION_DOWN) keyedSinceHome = true;   // the person has moved: their place is kept from now on
        if (eid != null) { eid.pressed(); school.pressed(); }   // somebody is doing something: the greeting waits for a quiet moment
        if (e.getAction() != KeyEvent.ACTION_DOWN || !DebugFlags.on(this, "keytrace")) return dispatchKey(e);
        KeyTrace trace = KeyTrace.begin(this, e);   // debug only: where the time of this key goes (dock.sh debug keytrace on)
        boolean r = dispatchKey(e);
        trace.dispatched();
        return r;
    }

    private boolean dispatchKey(KeyEvent e) {
        // while the adhan plays: OK on its bar stops it, and with «إيقاف الأذان بأي زر» any key does; that press is consumed whole
        if (adhanTakes(e)) return true;
        if (saverPass.running() && SaverPass.holds(e.getKeyCode())) return true;   // R-1757: the screensaver is on its way over the home: nothing under it is pressed any more
        if (start != null && start.key(e)) return true;   // 4.4 «يفتح على طول»: any button keeps the home, and that press does nothing else
        if (reminder != null && reminder.key(e)) return true;   // a reminder's card is up: the first press is the card's
        if (takbeer != null && takbeer.key(e)) return true;   // «تكبير العيد»: any key puts it away until the next prayer
        if (iftar != null && iftar.key(e)) return true;   // 4.5: the iftar's screen has the arrows, OK and Back while it is up
        if (nudgeTooFresh(e)) return true;
        if (cardKey(e)) return true;   // «كنبة»: a card is in the hand
        if (upEarly(e)) return true;   // «كنبة»: ▲ before the cards are there
        if (earlyKey(e)) return true;   // R-769: the arrows and OK before the favourites are there
        if (tv != null) homeCard.keyed();   // «tvOS»: a pressed key gives the card another whole turn
        if (VoiceKeys.is(e.getKeyCode())) return super.dispatchKeyEvent(e);   // 4.4 (R-404): the voice / search key is Android's, untouched by everything below
        // the remote's shortcut keys (YouTube, Netflix, Settings, the star): with the stock launcher off nothing else answers them
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0)
            android.util.Log.d("UrTVKeys", "key=" + e.getKeyCode() + " scan=" + e.getScanCode());   // for the TV test: does the shortcut key reach the home screen at all? (codes only)
        if (watchUp() && watch.key(e, above())) return true;   // «وقت المشاهدة»: the moon's page has the arrows; OK is its buttons'
        // «أزرار الريموت»: a button of this remote the owner gave an app that is on the TV opens it here, first (Xiaomi's burst is one press; kids mode's
        // hidden app opens nothing; the family PIN as for its tile). A button on its default goes to RemoteKeys below, exactly as before anyone chose.
        String keyId = KeyButton.of(e);
        String keyChoice = keyId == null ? null : Dock.keyApp(this, keyId);
        if (KeyApps.chosen(keyChoice) && isInstalled(keyChoice) || homeButtons.holding(e.getKeyCode())) {
            int k = homeButtons.decide(keyId, e.getKeyCode(), e.getAction(), e.getRepeatCount(), e.getEventTime(), false, keyChoice, KeyButton.burstMs());
            if (k == KeyApps.OPEN) {
                final String pkg = homeButtons.pkg;
                if (ParentalPolicy.visible(Parental.state(this), pkg)) guarded(ParentalPolicy.REMOTE_APP, pkg, labelOf(pkg), () -> openPackage(pkg));
            }
            if (k != KeyApps.PASS) return true;
        }
        // 4.4 «علّم زر»: a button the person taught, before the shortcut keys' own answers. One whose app is gone does what it did before
        TaughtKeys.Key taught = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && KeyButton.refusal(e) == TaughtKeys.OK
                ? TaughtKeys.find(Dock.taught(this), e.getKeyCode(), e.getScanCode()) : null;
        if (taught != null && TaughtKeys.isApp(taught.target) && !isInstalled(taught.target)) taught = null;
        int tk = taughtPress.decide(taught != null, e.getKeyCode(), e.getScanCode(), e.getAction(), e.getRepeatCount(), e.getEventTime(), KeyButton.burstMs());
        if (tk == TaughtKeys.ACT) {
            if (edit != null) leaveEdit();
            if (appsEdit != null) leaveAppsEdit();
            android.util.Log.i("UrTVKeys", "taught key=" + e.getKeyCode() + " scan=" + e.getScanCode());   // codes only
            openTaught(taught.target);
        }
        if (tk != TaughtKeys.PASS) return true;
        RemoteKeys.Decision key = remoteKeys.decide(e.getKeyCode(), e.getScanCode(), e.getAction(), e.getRepeatCount(), e.getEventTime() - e.getDownTime(),
                RemoteKeys.opensApp(e.getKeyCode()) ? remoteInstalled() : Collections.<String>emptySet());
        if (key.kind == RemoteKeys.PASS && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && RemoteKeys.unmapped(e.getKeyCode()))
            android.util.Log.i("UrTVKeys", "unmapped key=" + e.getKeyCode() + " scan=" + e.getScanCode());   // codes only: for the next report (RemoteKeys.unmapped)
        if (key.kind != RemoteKeys.PASS) {
            if (key.kind != RemoteKeys.EAT) {
                if (edit != null) leaveEdit();   // a shortcut key in «تعديل المفضلة»: what was arranged is saved, as with Home, then the key acts
                if (appsEdit != null) leaveAppsEdit();   // and in «تعديل التطبيقات»
                openRemoteKey(key);
            }
            return true;
        }
        if (eid != null && (school.key(e, above()) || eid.key(e, above()))) return true;   // «العيد» and «صباح المدرسة»: the greeting's arrows and Back; every other key as it was
        if (guestsUp()) {   // «وضع الضيوف»: the guests' screen has the arrows, OK and Back only
            if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && backExitTakes(e)) return true;
            return guests.key(e) || guests.arrow(e, above()) || super.dispatchKeyEvent(e);
        }
        if (edit != null && editKey(e)) return true;   // «تعديل المفضلة»: the keys it uses (FavEdit.owns); the rest go on
        if (appsEdit != null && appsEditKey(e)) return true;   // «تعديل التطبيقات»: the same
        // the Menu key on an app: its options (the long OK's box); anywhere else the Inputs dropdown, as before
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP && edit == null && appsEdit == null
                && getCurrentFocus() != null && (getCurrentFocus().getTag() instanceof App || getCurrentFocus().getTag() == KIND_TAG)) {
            View f = getCurrentFocus();
            if (f.getTag() == KIND_TAG) return f.performLongClick();   // R-1729
            optionsHintUsed();
            showAppMenu(f, ((App) f.getTag()).pkg, dockCards.contains(f));
            return true;
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && edit == null && appsEdit == null && nowCard != null && getCurrentFocus() == nowCard && !Parental.state(this).kids) {
            // 4.4 review F5 (R3): the card's own listener never saw the key (this method takes it first): Menu on «يُتلى الآن» is «شاشة سوداء», behind the same lock
            if (e.getAction() == KeyEvent.ACTION_UP) launchGuarded(ParentalPolicy.PILL_LISTEN, sa.urtv.home.tilawah.BlackScreenActivity.open(this), "تلاوة وأذان");
            return true;
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP && edit == null && appsEdit == null && inputsAnchor() != null && !Parental.state(this).kids) {   // 4.3.4 review F2: not over an edit mode; 4.4 review F21: no pills, the first dock card holds the place
            showInputs(inputsAnchor(), ParentalPolicy.MENU_KEY);
            return true;
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP && Parental.state(this).kids) {
            openParental();   // 4.3.3: kids mode has no pills, and maybe no app left to hold OK on: the Menu key is always a way out (the PIN first)
            return true;
        }
        // 4.4 beta 4: Back on the «يُتلى الآن» card closes it: what it holds stops (paused or playing), the focus goes to the pills; the press and its release are both taken here
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && nowCard != null && getCurrentFocus() == nowCard && nowCard.getVisibility() == View.VISIBLE) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) {
                NowPlaying.close(this);
                if (!pills.isEmpty()) pills.get(0).requestFocus();
                nowCard.setVisibility(View.GONE);   // at once; the service's word (CHANGED) follows
            }
            return true;
        }
        // On the «يُتلى الآن» card the back key (Dir: ▶ in Arabic, ◀ in English) is the previous surah and the forward key the next (a station has none: ◀ goes back to the pills as on any pill)
        if (e.getAction() == KeyEvent.ACTION_DOWN && nowCard != null && getCurrentFocus() == nowCard
                && (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT || e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            NowPlaying.State s = NowPlaying.read(this);
            if (s.show && !s.radio) {
                if (e.getRepeatCount() == 0) {
                    if (e.getKeyCode() == Dir.backKey()) NowPlaying.prev(this); else NowPlaying.next(this);   // 4.4: as the surah grid and the tabs (Arabic: ▶ back)
                }
                return true;
            }
        }
        if (tv != null && homeCard.turns(getCurrentFocus()) && (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT || e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) {   // «tvOS»: the arrows on the large card are the next and the one before; a held one a step at a time
            if (e.getAction() == KeyEvent.ACTION_DOWN && (e.getRepeatCount() == 0 || e.getEventTime() - lastSideMove >= 2 * SIDE_REPEAT_MS)) { lastSideMove = e.getEventTime(); homeCard.turnCard(e.getKeyCode() == Dir.backKey() ? -1 : 1); }
            return true;
        }
        // In a right to left layout Android looks for the focus the other way round, so the rows are
        // walked by hand here: «right» always moves the highlight to the right. A held key too: its repeats
        // used to reach Android's own search, which went the other way and raced the opening pill.
        if (e.getAction() == KeyEvent.ACTION_DOWN
                && (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT || e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (e.getRepeatCount() > 0 && sideRow()) {
                if (e.getEventTime() - lastSideMove < SIDE_REPEAT_MS) return true;   // a step at a time while held
            }
            if (moveFocusSideways(e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                lastSideMove = e.getEventTime();
                return true;
            }
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && backExitTakes(e)) return true;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN && revealKindRows(getCurrentFocus())) return true;   // built now; just built: the focus follows once they are laid out
        return super.dispatchKeyEvent(e);
    }

    private final BackExit backExit = new BackExit();
    private boolean backGuarded;   // the Back now pressed goes through BackExit (decided on its first event)

    /**
     * «الخروج من تلفزيونك» (one Back by default, as always): with «ضغطة رجوع مطوّلة» or «ثلاث ضغطات رجوع», on a TV that keeps its own home,
     * Back at the top of ours leaves only when held or pressed three times; the first ignored one of a visit says so. False: Back as always.
     */
    private boolean backExitTakes(KeyEvent e) {
        int r;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            String mode = BackExit.fromFragment(ConfigSnapshot.lastFragment(this));   // 4.3.4 follow-up: never a query to the screensaver on a key (the UI thread)
            if (guests != null && guestsAside || watch != null && watchAside) return false;   // «وضع الضيوف»: Back from the apps is the guests' screen; «وقت المشاهدة»: and from the home the moon's page (R-910)
            boolean scrolled = scroll.getScrollY() > 0 && !dockCards.isEmpty();
            backGuarded = BackExit.guards(mode, isDefaultHome(), scrolled);
            if (!backGuarded) return false;
            r = backExit.press(mode, e.getEventTime());
        } else if (!backGuarded) {
            return false;
        } else if (e.getAction() == KeyEvent.ACTION_DOWN) {
            r = backExit.repeat(e.getEventTime(), e.getDownTime());
        } else if (e.getAction() == KeyEvent.ACTION_UP) {
            r = backExit.release(e.getEventTime(), e.getDownTime());
            backGuarded = false;
        } else {
            return true;
        }
        if (r == BackExit.LEAVE) finish();
        else if (r == BackExit.HINT)
            Say.make(this, BackExit.THREE.equals(backExit.mode()) ? S.t("للخروج من تلفزيونك اضغط رجوع ثلاث مرات")
                    : S.t("للخروج من تلفزيونك اضغط رجوع مطوّلًا"), Toast.LENGTH_SHORT).show();
        return true;
    }

    private final RemoteKeys remoteKeys = new RemoteKeys();
    private final KeyApps.Outside homeButtons = new KeyApps.Outside();
    private final TaughtKeys.Press taughtPress = new TaughtKeys.Press();

    /** The apps a shortcut key opens that are installed, and that kids mode shows (one it hides counts as not there: the key then does nothing). */
    private Set<String> remoteInstalled() {
        Set<String> out = new HashSet<>();
        ParentalPolicy.State family = Parental.state(this);
        for (String pkg : RemoteKeys.PACKAGES) if (isInstalled(pkg) && ParentalPolicy.visible(family, pkg)) out.add(pkg);
        return out;
    }

    private String labelOf(String pkg) {
        String mine = AppNames.given(this).get(pkg);
        if (mine != null) return mine;   // R-1087: the PIN's question too
        try {
            return String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)));
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /** Opens what a shortcut key asked for, behind the same family lock as the tile, the pill or the Menu key it stands for. */
    private void openRemoteKey(RemoteKeys.Decision key) {
        switch (key.kind) {
            case RemoteKeys.OPEN_APP:
                guarded(ParentalPolicy.REMOTE_APP, key.pkg, labelOf(key.pkg), () -> openPackage(key.pkg));
                break;
            case RemoteKeys.OPEN_OUR_SETTINGS:   // a long press of the Settings key: OUR settings (the TV's own if our app is missing)
                if (Parental.state(this).kids && !isInstalled(SAVER_PKG)) openParental();   // 4.3.3: kids mode with no screensaver app: its «الرقابة الأبوية» row is missing, so the screen itself
                else openOurSettings(true);
                break;
            case RemoteKeys.OPEN_SETTINGS: {   // a short press of the Settings / Quick Settings key: the TV's own quick panel when it has one (behind @tvsettings), else OUR Control Center (#51), else the TV's settings
                Intent panel = new Intent(SettingsKey.NOTIFICATION_PANEL_ACTION);
                if (getPackageManager().resolveActivity(panel, 0) != null) launchGuarded(ParentalPolicy.REMOTE_SETTINGS, panel, "إعدادات التلفزيون");
                else if (control != null && centerPill != null && !Parental.state(this).kids) {
                    guarded(ParentalPolicy.PILL_CENTER, null, ControlText.NAME, () -> control.open(centerAnchor()));
                } else launchGuarded(ParentalPolicy.REMOTE_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون");
                break;
            }
            case RemoteKeys.OPEN_INPUTS:
                if (inputsAnchor() != null && !Parental.state(this).kids) showInputs(inputsAnchor(), ParentalPolicy.MENU_KEY);
                else if (Parental.state(this).kids) openParental();   // 4.3.3: the star key in kids mode: the way out, as the Menu key
                break;
            case RemoteKeys.OPEN_LIVE_TV:   // the TV button (TCL's 4001): the tuner, as «البث التلفزيوني» opens it
                openLiveTv();
                break;
            default:
                break;
        }
    }

    /** While a left/right key is held, the highlight moves one item per this many ms (the pill opens in 150). */
    private static final long SIDE_REPEAT_MS = 120;
    private long lastSideMove;

    /** Whether the focus is in a row that moveFocusSideways walks (a pill or an app tile). */
    private boolean sideRow() {
        View focused = getCurrentFocus();
        ViewParent p = focused == null ? null : focused.getParent();
        if (isHorizontalRow(p)) return true;
        return p instanceof ViewGroup && isHorizontalRow(((ViewGroup) p).getParent());
    }

    private static boolean isHorizontalRow(ViewParent p) {
        return p instanceof LinearLayout && ((LinearLayout) p).getOrientation() == LinearLayout.HORIZONTAL;
    }

    /** Moves the focus to the next item of the row, on the right (true) or on the left (false). */
    private boolean moveFocusSideways(boolean right) {
        View focused = getCurrentFocus();
        if (focused == null) return false;
        ViewGroup parent = focused.getParent() instanceof ViewGroup ? (ViewGroup) focused.getParent() : null;
        if (parent == null) return false;
        if (couch != null && couch.holds(parent)) {   // «كنبة»: the notice is a card of the row, not a row of its own: its two buttons lead on to the cards beside it (wireFocus)
            View to = findViewById(right ? focused.getNextFocusRightId() : focused.getNextFocusLeftId());
            if (to != null && to.isFocusable() && to.isShown()) to.requestFocus();
            return true;
        }

        ViewGroup row = null;
        View item = null;
        if (parent instanceof LinearLayout && ((LinearLayout) parent).getOrientation() == LinearLayout.HORIZONTAL) {
            // the focus is on an item of the row itself (a pill)
            row = parent;
            item = focused;
        } else {
            // the app tiles: the focus is on the card inside its box, the row is above the box
            ViewGroup above = parent.getParent() instanceof ViewGroup ? (ViewGroup) parent.getParent() : null;
            if (above instanceof LinearLayout && ((LinearLayout) above).getOrientation() == LinearLayout.HORIZONTAL) {
                row = above;
                item = parent;
            }
        }
        if (row == null) return false;
        int index = row.indexOfChild(item);
        if (index < 0) return false;
        // the row reads from the right in Arabic, so the item before the focused one is the one on the right; in English the left
        boolean rtl = row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;   // the row as it is drawn (Dir.layout() when it was built)
        int next = FavBar.sideStep(index, row.getChildCount(), right, rtl);
        if (row instanceof DockGrid && ((DockGrid) row).rows() > 1) next = FavBar.glassSideStep(index, row.getChildCount(), ((DockGrid) row).rows(), right, rtl);   // «زجاجي» in rows: never round to the next row
        if ((row == pillRow || row == nudge) && couch == null) {   // R-1364: past what is not there (the «يُتلى الآن» card) and the strip's own words, to the other of the two
            while (next >= 0 && (row.getChildAt(next).getVisibility() == View.GONE || row == nudge && !row.getChildAt(next).isFocusable())) next = FavBar.sideStep(next, row.getChildCount(), right, rtl);
            if (next < 0) { View over = overTheEnd(row == nudge, right); if (over != null) over.requestFocus(); return true; }
        }
        if (next < 0) return true;   // the edge of the row: stay put
        View target = row.getChildAt(next);
        if (target == null || target.getVisibility() != View.VISIBLE) return true;
        View toFocus = target;
        if (target instanceof ViewGroup) {
            ViewGroup box = (ViewGroup) target;
            for (int i = 0; i < box.getChildCount(); i++) {
                View child = box.getChildAt(i);
                if (child.isFocusable() && child.getVisibility() == View.VISIBLE) {
                    toFocus = child;
                    break;
                }
            }
        }
        if (!toFocus.isFocusable() || toFocus.getVisibility() != View.VISIBLE) return true;
        toFocus.requestFocus();
        return true;
    }

    /** R-1364: the button of the other one, the strip or the row of buttons, that ◀ ▶ goes on to; null: there is none this way */
    private View overTheEnd(boolean fromStrip, boolean right) {
        if (nudge == null || pillRow == null || nudge.getVisibility() != View.VISIBLE || noticeFixed || pillBar.getVisibility() != View.VISIBLE) return null;
        float[] bar = across(pillBar);
        boolean barLeft = (bar[0] + bar[1]) / 2 < getResources().getDisplayMetrics().widthPixels / 2f;   // as keepNudgeClear
        if (!NudgeFit.toward(fromStrip, barLeft, right)) return null;
        LinearLayout to = fromStrip ? pillRow : nudge;
        int n = to.getChildCount();
        float[] x = new float[n];
        boolean[] can = new boolean[n];
        for (int i = 0; i < n; i++) {
            View v = to.getChildAt(i);
            float[] at = across(v);
            x[i] = (at[0] + at[1]) / 2;
            can[i] = v.isFocusable() && v.getVisibility() == View.VISIBLE;   // a button of the closed row cannot (PillBar.shape)
        }
        int door = NudgeFit.door(x, can, right);
        return door < 0 ? null : to.getChildAt(door);
    }

    /** 16:9 container. */
    static final class AspectFrame extends FrameLayout {
        float ratio = 9f / 16f;   // its height over its width: 16:9, or 1 for «أيقونات»' square
        AspectFrame(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.round(width * ratio), MeasureSpec.EXACTLY));
        }
    }

    /** The favourites tray: a focused tile is brought whole into view with the tray's 24 px inset (FavBar.scrollDelta), never flush with the edge and never beside a sliver. */
    final class TraySnap extends android.widget.HorizontalScrollView {
        TraySnap(Context c) { super(c); }
        /** a tile is whole or not drawn: one only partly inside the tray (a rounding pixel of the next tile, or a half-scrolled one) is clipped away, the focused one never */
        void wholeOnly() {
            if (getChildCount() == 0 || !(getChildAt(0) instanceof android.view.ViewGroup)) return;
            android.view.ViewGroup row = (android.view.ViewGroup) getChildAt(0);
            int s = getScrollX(), w = getWidth();
            for (int i = 0; i < row.getChildCount(); i++) {
                View c = row.getChildAt(i);
                boolean whole = c.getLeft() >= s && c.getRight() <= s + w, out = c.getRight() <= s || c.getLeft() >= s + w;
                boolean clip = !(whole || out || c.hasFocus());
                if (clip != (c.getClipBounds() != null)) c.setClipBounds(clip ? NOTHING : null);   // only a tile that changes state is touched (this runs on every scroll step and focus move)
            }
        }
        private final android.graphics.Rect NOTHING = new android.graphics.Rect(0, 0, 0, 0);
        private final android.graphics.Paint chev = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path chevPath = new android.graphics.Path();
        /**
         * «more favourites this way»: a small triangle (the Sadu mark) in the tray's 24 px inset on a side that has tiles out of view, centred on the tiles. Drawn over
         * the children, never over a tile (the inset is empty) nor the focus ring (6 px wide from 2 px in; a grown focused tile and its ring come within 9 px of the edge
         * at five). Physical sides, so in Arabic «more» is at the left: the first tile is at the right and the rest lie to the left.
         */
        @Override protected void dispatchDraw(android.graphics.Canvas c) {
            if (stage() == null) super.dispatchDraw(c);
            else {   // «كنبة»: a tile scrolled out ends at the tray's edge; over and under it there is room for the focused one's ring and shadow
                c.save();
                c.clipRect(getScrollX(), -bar(60), getScrollX() + getWidth(), getHeight() + bar(60));
                super.dispatchDraw(c);
                c.restore();
            }
            boolean more = canScrollHorizontally(1), before = canScrollHorizontally(-1);
            if (!more && !before) return;
            chev.setStyle(android.graphics.Paint.Style.FILL);
            chev.setColor(lightNow || "sand".equals(lookNow) ? (palette().ink & 0x00FFFFFF) | 0xCC000000 : 0xCCFFFFFF);
            float cy = getHeight() / 2f, tw = bar(6), th = bar(14), off = bar(2), sx = getScrollX(), w = getWidth();
            if (more) {
                chevPath.reset();
                chevPath.moveTo(sx + w - off, cy);
                chevPath.lineTo(sx + w - off - tw, cy - th / 2);
                chevPath.lineTo(sx + w - off - tw, cy + th / 2);
                chevPath.close();
                c.drawPath(chevPath, chev);
            }
            if (before) {
                chevPath.reset();
                chevPath.moveTo(sx + off, cy);
                chevPath.lineTo(sx + off + tw, cy - th / 2);
                chevPath.lineTo(sx + off + tw, cy + th / 2);
                chevPath.close();
                c.drawPath(chevPath, chev);
            }
        }
        @Override protected void onScrollChanged(int l, int t, int ol, int ot) { super.onScrollChanged(l, t, ol, ot); wholeOnly(); }
        private boolean stood;   // it had its first place once
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            boolean first = !isLaidOut();
            int at0 = getScrollX();
            super.onLayout(changed, l, t, r, b);
            if (first && stood && Dir.rtl()) scrollTo(at0, 0);   // R-1781: our window went out and in (CalmWindow): Android takes the next layout for the first one and turns the place round in Arabic. The row stays where it stood
            stood = true;
            // R-1071: Android turns the first place round in Arabic even after it went to the focused tile (HorizontalScrollView.onLayout): with more tiles than
            // the tray shows, a home whose apps came before its first layout opened at the row's end, its first app out of view under the focus
            View f = first && Dir.rtl() ? findFocus() : null;
            if (f != null && f != this) {
                android.graphics.Rect at = new android.graphics.Rect();
                f.getDrawingRect(at);
                offsetDescendantRectToMyCoords(f, at);
                scrollBy(computeScrollDeltaToGetChildRectOnScreen(at), 0);
            }
            if (roomBox != null && getChildCount() > 0) scrollTo(Dir.rtl() ? Math.max(0, getChildAt(0).getWidth() - getWidth()) : 0, 0);   // R-1562: the row made again under the box shows its first apps
            wholeOnly();
        }
        @Override protected int computeScrollDeltaToGetChildRectOnScreen(android.graphics.Rect r) {
            if (getChildCount() == 0) return 0;
            return FavBar.scrollDelta(r.left, r.right, getScrollX(), getWidth(), bar(FavBar.PAD_SIDE), getChildAt(0).getWidth());
        }
    }

    /** ScrollView that never auto-scrolls to the focused child; the activity scrolls it by row. */
    static final class HomeScrollView extends android.widget.ScrollView {
        HomeScrollView(Context c) { super(c); }
        @Override protected int computeScrollDeltaToGetChildRectOnScreen(android.graphics.Rect r) { return 0; }
    }

    /** The lowest edge, in the group, of what is drawn in it: INVISIBLE and GONE children skipped, translations counted. */
    static int shownBottom(ViewGroup g) {
        int low = drawnBottom(g);
        return low == 0 ? g.getHeight() : low;
    }

    private static int drawnBottom(ViewGroup g) {   // 0: nothing drawn in it
        int low = 0;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE || c.getHeight() == 0) continue;
            int inner = c instanceof ViewGroup ? drawnBottom((ViewGroup) c) : c.getHeight();
            if (inner == 0) continue;
            low = Math.max(low, Math.round(c.getTop() + inner + c.getTranslationY()));
        }
        return low;
    }
}
