package sa.urtv.home;

// Adapted from talkies (https://github.com/rajupp/talkies, MIT, (c) 2026 TechPP) HomeActivity.java (its quick-settings panel: free memory,
// network, speed test, sound output), see THIRD_PARTY_NOTICES.md. The page itself is written for this home screen.

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * «مركز التحكم»: the page the home screen's round pill opens (4.4, the owner's yes of 26 Dec 2026 to a picture; before it a side panel with a list
 * that slid). The whole screen over the home's own photo under a veil. R-1072 (his second picture): four large blocks that show what they are, the games
 * with their quiet picture, the matches with the followed team's game, the screensaver with a photo and the time, the settings; then one line of eight
 * round buttons (the network, the sound, Bluetooth, the sleep timer, the speed, the city, the TV's settings, «أطفئ التلفزيون»), warm gold when what they
 * stand for is on, dark when it is off, one solid block of the focus' colour under the focus. Everything is there at once, nothing scrolls. What else this TV has is on a second page («المزيد»), with what the person hid; a long press on a block moves it,
 * hides it or brings it back, and the choice is kept on this TV. What matters now comes up beside the title: an update, the black screen while
 * something plays, the adhan in its last hour. Which block stands where is ControlShape (no Android in it).
 *
 * D-pad: OK acts, Back closes (a second page, a move or a small menu first), the focus goes back to the pill. Opening it is behind the family lock's
 * «@center»; whatever opens something keeps its own lock (the sleep timer's, the Wi-Fi's, the screensaver's, our settings' «@urtv», the TV's
 * settings', the matches') through the host.
 *
 * Nothing runs until a block is pressed: no network traffic (the speed test starts on its OK only and is cancelled when the page closes)
 * and no background service. The logic that can be tested without Android is ControlText and SpeedTest.
 */
final class ControlCenter {
    /** What the panel asks of the home screen: its locks, its fonts, and the two popups it already has. */
    interface Host {
        void launchGuarded(int path, Intent i, String name);
        /** R-563: the first of these that starts (one that throws: the next), locked as launchGuarded locks the first */
        void launchFirstGuarded(int path, java.util.List<Intent> tries, String name);
        void openSaver();           // the screensaver pill's OK, locked by «@saver»
        void openSaverSettings();   // its long OK
        void openGames();           // 4.3.1 «الألعاب»: the games list of the screensaver app
        void openMatches();         // «المباريات»: our own page, locked as its button on the home is
        boolean guestsOn();         // 4.5 «وضع الضيوف»: is it on
        void guests();              // on, or «الضيوف راحوا» (the family PIN first)
        void openGuests();          // its page, locked by «@urtv»
        void openAsleep();          // «البيت نايم»: its page, never locked
        String updateLine();        // 4.3.1: the one line when the two apps are not the same build (null: they are); its row opens «تحديث تلفزيوني»
        void openUpdate();
        void openCity();            // 4.3.1 «المدينة»: the screensaver app's city chooser
        String city();              // the city's name as the settings have it, "" when not known
        Bitmap photo();             // the picture the home shows now, null when there is none; only drawn here, never changed or let go
        boolean scene();            // that picture is a scene's, not one of the home's wall photos
        /** R-1072: a photo of the screensaver's that is on this TV, about {@code w} px wide, read off the main thread and handed over on it (null: none) */
        void saverPhoto(int w, Consumer<Bitmap> to);
        /** R-1072: the followed team's game as the home's own page has it now, handed over on the main thread (null: none known) */
        void match(Consumer<ControlMatch> to);
        /** R-1120: the two clubs' large crests as the page answers ControlMatch.large; {@code may}: one that is not kept yet may be asked for */
        void crests(boolean may, Consumer<String> to);
        void openOurSettings();     // «إعدادات تلفزيونك»: the screensaver app's settings screen, locked by «@urtv»
        void openSettings();        // «الإعدادات»: our settings screen itself (not the hub before it), locked by «@urtv» too
        /** R-1562 «شكل الشاشة»: is the home on the one look with its choices; and their box */
        boolean roomHere();
        void openRoom();
        void openSleep(View anchor);   // «مؤقت النوم» popup, locked by «@sleep»
        boolean saverInstalled();
        Typeface font(String family);
        /** 4.3.3: today's Fajr, Dhuhr, Asr, Maghrib and Isha (ms) and 1 on a Friday, as the adhan bar reads them; null when unknown */
        long[] adhanTimes();
        /** a time as the home's clock writes it (the city's zone, 12 or 24 hours, the digits chosen) */
        String clock(long ms);
    }

    /** the page coming in, and the focus fill (ms) */
    static final int OPEN_MS = (int) Motion.MS, FOCUS_MS = (int) Motion.MS;   // 4.4 the same easing everywhere (Motion)
    /** the page's places in px of a 1920 x 1080 screen, as the approved picture has them; with large letters the large blocks give TIGHT px to the words under the round ones */
    private static final int EDGE = 96, HEAD = 105, TOP = 184, GAP = 24, BIG_H = 520, TIGHT = 40, ROUND_GAP = 62, DISC = 124, FOOT = 1012, FOOT_H = 52, WIDTH = 1920 - 2 * EDGE, RISE = 28;
    /** what is on is lit in this calm gold in every look, with a dark ink on it (contrast 6.9; white would have 2.6); the screensaver's photo has its own ground and light words */
    private static final int LIT = 0xFFC9954A, LIT_INK = 0xFF1D1A16, PLATE = 0xFFF3EFE6, PLATE_SUB = 0xFF55504A, INK = 0xFFFBF7EF, DIM = 0xC7FBF7EF, NIGHT = 0xFF1B1A26;
    /** the focused large block grows this much (8 px at each side of the wide one); not on a weak TV */
    private static final float GROW = 1.02f;
    /** what an older version of this app, put back, would hide by itself unless it is told that this TV has seen them */
    static final String[] LATE_OFF = {"apps", "restart"};

    // the glass look the home shows (GlassSource.look, when the page opens); the blocks its dialog colour over the photo, the focused one the solid focus fill
    private GlassStyle.Look lookNow = GlassStyle.DARK;
    private int BLOCK, FOCUSED, TEXT, SUB, ON, ON_SUB;

    private final Activity act;
    private boolean retryPending;   // #67: one open waiting for the home's window to be attached
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private PopupWindow pw;
    private SpeedTest speed;      // the one running now, or null
    private long speedAt;         // when the last one began
    private String lastKey;       // the item that had the focus last: the panel opens on it again while the home stays in front
    private View anchorView;
    private final List<Item> items = new ArrayList<>();   // everything this TV can show
    private FrameLayout page;     // the first page or the second one, over the photo
    private View menu;            // the small menu of a long press, while it is open
    private Cell menuOf;
    private Behind behind;        // the photo and its veil, under either page
    private boolean more;         // the second page is showing
    private String moving;        // the block the arrows move now
    private TextView clock;
    private ControlMatch game;    // the followed team's game, null when none is known; and whether the page's answer is still to come
    private boolean gameAsked;
    private Bitmap saverPhoto;    // only while the page is open
    private ControlGlass.Sheet sheet;   // R-1078: the one blurred picture every block is a window of; kept, it is small and the photo stays for a while
    private ExecutorService worker;     // what is made off the main thread while the page is open, one after the other: the glass, then the crests
    private String crestsOf = "";       // whose crests are ready: the two pictures as they are drawn, and the soft spot each may need
    private int[] crestsUnder;          // the ground each of them stands on
    private String crestsAsked = "";    // whose are being made or waited for
    private Runnable crestsTo;           // puts them into the block
    private final Bitmap[] crests = {null, null};
    private final int[] spots = {0, 0};
    private boolean netOn;
    private long adhanAt;         // the next prayer's adhan, 0 when not known
    private float sx = 1f, fs = 1f;   // px of this screen in one of the picture's, and the TV's letters
    private boolean closeNow;

    ControlCenter(Activity act, Host host) {
        this.act = act;
        this.host = host;
    }

    boolean showing() { return pw != null && pw.isShowing(); }

    void dismiss() { if (pw != null) { closeNow = true; try { pw.dismiss(); } finally { closeNow = false; } } }

    /** The home screen is in front again (from an app, or Home pressed): the next opening starts on the first item. */
    void forgetLast() {
        lastKey = null;
        soundReturned();
    }

    /**
     * TCL Smart TV G07 (Android 11): the TV's settings crash opening the sound screen (its SoundActivity class is missing in that build) and the home
     * comes straight back. A return as quick as that (SoundRule says which, on which TV) makes the row open the TV's general settings, which every TV has, instead of
     * the sound screen (no crash loop), until the app or the TV is updated.
     */
    private void soundReturned() {
        long t = prefs().getLong("sound_t", 0);
        if (t == 0) return;
        long now = System.currentTimeMillis(), away = now - t, since = now - prefs().getLong("sound_quick_t", 0);
        boolean crashes = SoundRule.crashes(Build.MANUFACTURER, Build.VERSION.SDK_INT);
        int quick = SoundRule.quick(crashes, away, prefs().getInt("sound_quick", 0), since);
        SharedPreferences.Editor e = prefs().edit().remove("sound_t").putInt("sound_quick", quick).putLong("sound_quick_t", now);
        if (SoundRule.broken(crashes, away, quick)) e.putBoolean("sound_bad", true).putString("sound_bad_by", soundStamp());
        e.apply();
    }

    static String soundStamp() { return SoundRule.stamp(BuildConfig.VERSION_CODE, Build.FINGERPRINT); }

    /** one thing the page can show */
    private static final class Item {
        final String key, name;
        String value;
        final int icon;
        Runnable action, hold;
        String holdName;   // what «hold» is called in the long press's menu
        int holdIcon;
        String line, brief, called;   // R-1072: the line a large block has instead, the round button's shorter one, and its shorter name (null: the same)
        boolean on;        // it runs or is connected now: its round button is lit
        String big;        // R-1365: the speed test's number, large in the round button's disc in the icon's place, until the page closes
        Cell cell;         // while it is on the screen
        Item(String key, String name, String value, int icon) { this.key = key; this.name = name; this.value = value; this.icon = icon; }
        Item as(String line, String brief, String called) { this.line = line; this.brief = brief; this.called = called; return this; }
        void setValue(String v) {
            if (v == null || v.equals(value)) return;
            value = v;
            brief = null;   // a new state is said as it is
            if (cell != null) cell.say(v);
        }
        void answer(String number, String v) {
            big = number;
            value = v;
            brief = null;
            if (cell != null) cell.say(v);
        }
        void setOn(boolean lit) {
            if (on == lit) return;
            on = lit;
            if (cell != null) cell.paint(true);
        }
    }

    /** Opens the page over the home screen; the focus returns to the anchor (the pill) when it closes. */
    void open(View anchor) { open(anchor, null); }

    /** …starting on an item (its key) or on the second page ("custom"): for the debug pictures; null is the page as the person finds it */
    void open(View anchor, String start) {
        if (showing()) return;
        // 4.4 beta 3 (GitHub #67, a TCL TV on Android 11: «Unable to add window -- token null is not valid»): opened from Settings or after the
        // PIN, the home's window may not be attached yet. Never over a finishing or gone activity; with no window token, once more when the
        // anchor's window is attached (one retry, never a loop); a refusal by the window manager is caught, never a crash.
        if (act.isFinishing() || act.isDestroyed() || anchor == null) return;
        if (anchor.getWindowToken() == null || !anchor.isAttachedToWindow()) {
            if (retryPending) return;
            retryPending = true;
            final String at = start;
            anchor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {
                    v.removeOnAttachStateChangeListener(this);
                    v.post(() -> { retryPending = false; if (v.getWindowToken() != null && !act.isFinishing() && !act.isDestroyed()) open(v, at); });
                }
                @Override public void onViewDetachedFromWindow(View v) { }
            });
            if (anchor.isAttachedToWindow()) anchor.post(() -> { retryPending = false; if (anchor.getWindowToken() != null && !act.isFinishing() && !act.isDestroyed()) open(anchor, at); });
            return;
        }
        GlassStyle.Look l = GlassSource.look(act);   // the look of now, before any row is made
        lookNow = l;
        BLOCK = l.dialog & 0x00FFFFFF | 0xC4000000;   // the photo is felt through it
        FOCUSED = GlassStyle.over(l.focus, GlassStyle.over(l.dialog, l.base));
        TEXT = l.text; SUB = l.sub; ON = l.onFocus; ON_SUB = l.onFocusSub;
        // R-1072: what is on and what has the focus never look alike: a dark look whose focus is a gold of its own has the white one here
        if (!l.light && GlassStyle.contrast(FOCUSED, LIT) < 1.7) { FOCUSED = PLATE; ON = LIT_INK; ON_SUB = PLATE_SUB; }
        game = null;
        gameAsked = false;
        saverPhoto = null;
        crestsOf = crestsAsked = "";
        worker = Executors.newSingleThreadExecutor();
        if (Ram.low(act)) sheet = null;   // a TV with little memory: plain soft blocks
        more = false;
        moving = null;
        items.clear();

        // the catalogue (docs/UX-REVIEW.md): Wi-Fi and Bluetooth first, then the sound, the speed test, the sleep timer, «أطفئ الآن», mirroring
        final Item net = tile("net", S.t("الشبكة"), networkLine(), R.drawable.ic_wifi, () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_WIFI, new Intent(Settings.ACTION_WIFI_SETTINGS), "واي فاي"); });
        net.on = netOn;
        // «البلوتوث»: the TV's remotes-and-accessories screen, only when an action for it resolves; locked as the TV's settings are
        final Intent bluetooth = bluetoothIntent();
        if (bluetooth != null)   // R-563: OK tries each Bluetooth screen that resolves, then the TV's settings: one that refuses to start is not the end
            tile("bluetooth", ControlText.BLUETOOTH, ControlText.BLUETOOTH_HINT, R.drawable.ic_bluetooth,
                    () -> { dismiss(); host.launchFirstGuarded(ParentalPolicy.PILL_TV_SETTINGS, bluetoothTries(), ControlText.BLUETOOTH); });
        tile("sound", S.t("الصوت"), S.t("مو معروف"), R.drawable.ic_sound, () -> {
            dismiss();
            try {
                Intent sound = soundIntent();
                if (Settings.ACTION_SOUND_SETTINGS.equals(sound.getAction())) prefs().edit().putLong("sound_t", System.currentTimeMillis()).apply();   // soundReturned reads it
                host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, sound, S.t("إعدادات الصوت"));
            } catch (RuntimeException | LinkageError e) {   // A6: the TCL G07 crashed here: the tile must never take the home down; the log says what it was
                android.util.Log.w("UrTVControl", "sound tile failed " + e.getClass().getSimpleName());
                try { host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), S.t("إعدادات التلفزيون")); }   // the TV's settings instead of nothing
                catch (RuntimeException | LinkageError ignored) { }
            }
        });
        sounds();   // what the sound comes out of now, and a Bluetooth speaker or headphones among it
        // 4.3.3 «الأذان والإقامة»: the next prayer's adhan and iqama times (the home's own, as its adhan bar), OK plays the muezzin it will have for a few seconds
        final long[] times = host.adhanTimes();
        final int next = ControlText.nextPrayer(times, System.currentTimeMillis());   // -1: after Isha (tomorrow's Fajr is next) or no times
        adhanAt = next >= 0 ? times[next] : 0;
        String adhanValue = ControlText.ADHAN_HINT;
        if (next >= 0) {
            sa.urtv.home.tilawah.PrayerScreen.mask(act);   // the iqama's minutes of this home are loaded with it
            long iq = ControlText.iqamaAt(times, next);
            String[] two = iq > 0 ? ControlText.twoTimes(host.clock(times[next]), host.clock(iq)) : new String[] {host.clock(times[next]), ""};
            adhanValue = ControlText.adhanLine(S.tv(ControlText.prayerName(next, times)), two[0], two[1]);
        }
        final Item adhan = tile("adhan", ControlText.ADHAN, adhanValue, R.drawable.ic_listen, null);
        final String line = adhanValue;
        final Runnable over = () -> { adhan.setOn(false); adhan.setValue(line); };   // #82: its own line, not what it said at the press: a second press while it plays read «شغّال الآن» and kept it
        adhan.action = () -> {
            try {
                sa.urtv.home.tilawah.AdhanPreview.play(act, sa.urtv.home.tilawah.AdhanPreview.prayerOf(next));   // 4.4: that prayer's own muezzin and level (Fajr's for Fajr, today's or tomorrow's)
                adhan.setValue(S.t("شغّال الآن"));
                adhan.setOn(true);
                ui.removeCallbacks(over);   // pressed again: the clip begins again, and so does its end
                ui.postDelayed(over, sa.urtv.home.tilawah.AdhanPreview.SECONDS * 1000L);
            } catch (RuntimeException e) {
                android.util.Log.w("UrTVControl", "adhan preview failed " + e.getClass().getSimpleName());
            }
        };
        Item test = tile("speed", S.t("سرعة النت"), S.t("قِسها الحين"), R.drawable.ic_speed, null);
        test.action = () -> speedTest(test);
        tile("sleep", S.tv(WatchWords.NAME), sleepLine(), R.drawable.ic_sleep, () -> { dismiss(); host.openSleep(anchor); }).on = timed();
        Item off = tile("off", S.t("أطفئ التلفزيون"), offLine(), R.drawable.ic_power, null);
        off.action = () -> turnOffNow();
        off.as(null, offBrief(), S.t("أطفئ"));
        off.hold = () -> {   // a long OK: «إضافات تلفزيونك» (install it, or turn its service on), behind the same lock as the sleep timer's own line
            dismiss();
            host.launchGuarded(ParentalPolicy.SLEEP_ACCESSIBILITY, Extras.intent(act, "sleep"), "إعدادات التلفزيون");
        };
        off.holdName = S.t("إضافات تلفزيونك");
        off.holdIcon = R.drawable.ic_power;
        // 4.4 #62 «شاشة سوداء»: only while a surah or a station is on; behind the «تلاوة وأذان» lock, as the player is
        if (sa.urtv.home.tilawah.NowPlaying.read(act).show)
            tile("black", S.t("شاشة سوداء"), S.t("الصوت يستمر والصورة تنطفئ"), R.drawable.ic_power,
                    () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_LISTEN, sa.urtv.home.tilawah.BlackScreenActivity.open(act), "تلاوة وأذان"); });
        // «انعكاس الشاشة»: the TV's own mirroring app (ControlText.MIRROR_APPS), only when one is installed; locked as that app's own tile is
        final Intent mirror = mirrorIntent();
        if (mirror != null)
            tile("mirror", ControlText.MIRROR, ControlText.MIRROR_HINT, R.drawable.ic_cast,
                    () -> { dismiss(); host.launchGuarded(ParentalPolicy.TILE, mirror, ControlText.MIRROR); });
        if (host.saverInstalled()) {
            Item saver = tile("saver", S.t("شاشة التوقف"), S.t("شغّلها الحين"), R.drawable.ic_screensaver, () -> { dismiss(); host.openSaver(); });
            saver.hold = () -> { dismiss(); host.openSaverSettings(); };   // a shortcut: its settings are in «إعدادات تلفزيونك» ← البطاقات
            saver.holdName = S.t("إعدادات شاشة التوقف");
            saver.holdIcon = R.drawable.ic_settings;
            String city = host.city();
            tile("city", S.t("المدينة"), city == null || city.isEmpty() ? S.t("للطقس والصلاة") : city, R.drawable.ic_place, () -> { dismiss(); host.openCity(); });
            tile("games", S.t("الألعاب"), S.t("بالريموت أو جوالاتكم"), R.drawable.ic_games, () -> { dismiss(); host.openGames(); });
            // the owner (the audit, H6): two ways to the settings, this panel's «الإعدادات» and the gear in the apps row; «تلفزيونك» (games,
            // matches and settings) was a third, and the games and the matches have their own ways
            tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); }).as(S.t("الشكل والبطاقات وكل شي"), null, null);
        }
        tile("matches", S.t("المباريات"), matchLine(), R.drawable.ic_matches, () -> { dismiss(); host.openMatches(); }).as(S.t("الجدول والنتائج والترتيب"), matchBrief(), null);
        if (host.roomHere()) tile("room", RoomPlan.TITLE, S.t("البطاقات والساعة والشريط"), R.drawable.ic_home, () -> { dismiss(); host.openRoom(); }).as(null, S.tv(RoomPlan.NAME), null);
        // 4.5 «وضع الضيوف»: one press; a long OK: its page (the guests' Wi-Fi, its tile in the favourites)
        Item guests = tile("guests", S.t("وضع الضيوف"), host.guestsOn() ? S.t("شغّال") : S.t("رحّب بضيوفك"), R.drawable.ic_guests, () -> { dismiss(); host.guests(); });
        guests.hold = () -> { dismiss(); host.openGuests(); };
        // 4.4 «البيت نايم»: its page; a child may turn it on, and off as well (nothing of the settings changes)
        final boolean asleep = Asleep.on(act);
        tile("asleep", S.tv(AsleepWords.NAME), asleep ? S.t("إلى الساعة %s", WatchWords.clock(Asleep.until(act))) : S.t("هدوء لين تصحّونه"), R.drawable.ic_asleep,
                () -> { dismiss(); host.openAsleep(); }).on = asleep;
        String upd = host.updateLine();
        if (upd != null) tile("update", upd, "", R.drawable.ic_update, () -> { dismiss(); host.openUpdate(); });
        tile("tv", S.t("إعدادات الجهاز"), S.t("إعدادات التلفزيون"), R.drawable.ic_center,
                () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون"); }).as(null, S.t("التلفزيون"), null);
        // PR #65 (iksasa15) «إعادة التشغيل»: an app cannot restart Android, so the add-on opens the TV's own power menu; only while its service is on
        if (Extras.enabled())
            tile("restart", S.t("إعادة التشغيل"), S.t("من قائمة الطاقة في تلفزيونك"), R.drawable.ic_restart, () -> powerMenu());
        // PR #18 «إدارة التطبيقات»: the TV's own apps screen (remove, stop, permissions); unticked until asked for, only when one of the actions resolves
        final Intent apps = appsIntent();
        if (apps != null)
            tile("apps", ControlText.APPS, ControlText.APPS_HINT, R.drawable.ic_store,
                    () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, apps, ControlText.APPS); });
        // 4.4 «أجزاء UrTV»: a part that is off takes its block with it (the games, the matches, the screensaver, the adhan with the prayers)
        String[][] partTiles = {{"games", "games"}, {"matches", "matches"}, {"saver", "saver"}, {"adhan", "prayer"}};
        for (String[] pt : partTiles) if (PartsHome.off(act, pt[1])) items.removeIf(it -> it.key.equals(pt[0]));

        android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
        final int W = dm.widthPixels, H = dm.heightPixels;
        sx = Math.min(W / 1920f, H / 1080f);
        fs = Math.max(0.85f, Math.min(1.35f, act.getResources().getConfiguration().fontScale));

        // the popup is the whole screen over the home's own picture; a press beside the blocks closes it
        FrameLayout root = FocusGuard.frame(act);
        root.setLayoutDirection(Dir.layout());   // the home is built in code: the popup's own window has no direction either
        root.setOnClickListener(v -> dismiss());
        final Bitmap photo = host.photo();
        root.addView(new Behind(act, photo, l), new FrameLayout.LayoutParams(-1, -1));
        behind = (Behind) root.getChildAt(root.getChildCount() - 1);
        page = new FrameLayout(act);
        page.setClipChildren(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) page.setAccessibilityPaneTitle(S.tv(ControlText.NAME));   // a screen reader says that the page opened
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        AsleepVeil.window(root, true);   // its own window: as dark as the home under it

        // The popup's own decor view takes Back before any view of ours does (it starts tracking on the press and dismisses on the release), so a key listener on a cell
        // never sees it: dismiss() is overridden, and Back ends what is open here first (a menu, a move, the second page); every other close is a real one (closeNow)
        pw = new PopupWindow(root, W, H, true) {
            @Override public void dismiss() {
                if (!closeNow && page != null && back()) return;
                super.dismiss();
            }
        };
        pw.setOnDismissListener(() -> {
            AsleepVeil.window(root, false);
            if (speed != null) speed.cancel();   // nothing keeps running behind a closed page
            speed = null;
            ui.removeCallbacksAndMessages(null);
            page = null;
            behind = null;
            menu = null;
            clock = null;
            for (Item it : items) it.cell = null;
            game = null;   // the crests and the photo go with the page
            saverPhoto = null;
            crests[0] = crests[1] = null;
            crestsTo = null;
            if (worker != null) worker.shutdown();
            worker = null;
            cells.clear();
            pw = null;
            anchor.requestFocus();
        });
        String on = start != null ? start : lastKey;
        if ("custom".equals(start)) showMore(null);
        else if (start != null && !keys(true).contains(start) && find(start) != null) showMore(start);
        else showMain(on);
        // the page comes in: a short fade and a small rise on the one curve; a weak TV («الوضع الخفيف») only fades. The photo is there from the first frame
        final boolean fade = Ram.low(anchor.getContext());
        final FrameLayout in = page;
        in.setAlpha(0f);
        if (!fade) in.setTranslationY(px(RISE));
        try {
            pw.showAtLocation(anchor.getRootView(), Gravity.NO_GRAVITY, 0, 0);   // the whole screen, from its corner
        } catch (android.view.WindowManager.BadTokenException | IllegalStateException e) {   // #67: the window went between the check and the show
            AsleepVeil.window(root, false);
            pw = null;
            worker.shutdown();
            worker = null;
            return;
        }
        in.post(() -> in.animate().alpha(1f).translationY(0f).setDuration(OPEN_MS).setInterpolator(Motion.ease()).withLayer().start());
        ui.postDelayed(this::tick, 60_000 - System.currentTimeMillis() % 60_000);
        if (!Ram.low(act)) glass(l, photo, W, H);
        living(find("matches"), find("saver"));
        askOff(0);
    }

    /** R-1169: only a real «off» of the add-on says that it needs turning on; not known yet (the first opening after a start) is not that */
    private static boolean offNeeds() { return Boolean.FALSE.equals(Extras.enabledKnown()); }
    private static String offLine() { return offNeeds() ? S.t("يحتاج تفعيل، اضغط للتفعيل") : S.t("ينطفي على طول"); }
    private static String offBrief() { return offNeeds() ? S.t("يحتاج تفعيل") : S.t("التلفزيون"); }

    /** …asked while the page is open, off the main thread, and what stands under «أطفئ» follows the answer: the add-on that was just started says «off» until Android runs its service */
    private void askOff(final int again) {
        final PopupWindow mine = pw;
        Extras.ask(() -> {
            if (pw != mine || mine == null) return;
            sayOff();
            if (offNeeds() && again < 2) ui.postDelayed(() -> { if (pw == mine) askOff(again + 1); }, 2000);
        });
    }

    private void sayOff() {
        Item off = find("off");
        if (off == null || offBrief().equals(off.brief)) return;
        off.value = offLine();
        off.brief = offBrief();
        if (off.cell != null) off.cell.say(off.value);
    }

    /** R-1078: the glass of the photo that shows now, from the small blurred copy the home already made of it (a scene's is made here); the last one stands until it is here (mostly it is the same) */
    private void glass(GlassStyle.Look l, Bitmap photo, int w, int h) {
        final PopupWindow mine = pw;
        final ControlGlass.Sheet was = sheet;
        final boolean scene = host.scene();
        worker.execute(() -> {
            final ControlGlass.Sheet s;
            try {
                s = ControlGlass.sheet(act, l, photo, scene, w, h, was);
                if (s == was) return;
            } catch (RuntimeException | OutOfMemoryError e) { return; }   // no glass this time: the plain blocks
            ui.post(() -> {
                if (pw != mine) return;
                sheet = s;
                for (Cell c : cells) c.glass();
                crestsOf = crestsAsked = "";   // R-1129: the soft spots under the crests were worked out from the plain block: once more, on this glass
                for (Cell c : cells) c.crested();
            });
        });
    }

    /**
     * The two clubs' crests at {@code size} px, and what each needs under it to be seen on the glass it stands on. R-1120: the large pictures when the page keeps
     * them, at once and alone; else its small copies made larger with a firm edge, and the large ones in their place when they come.
     */
    private void crests(final ControlMatch g, final int[] under, final int size, final Runnable then) {
        final String key = g.h + "|" + g.a + "|" + size;
        crestsTo = then;   // the block as it stands now: what is still on its way comes into it
        crestsUnder = under;
        if (key.equals(crestsOf)) { then.run(); return; }
        if (key.equals(crestsAsked)) return;
        crestsAsked = key;
        final PopupWindow mine = pw;
        final boolean[] small = {false};
        final Runnable first = () -> { if (pw == mine && key.equals(crestsAsked) && !small[0]) { small[0] = true; make(g, key, null, size); } };
        ui.postDelayed(first, 400);   // a page that does not answer: the small ones
        new Runnable() {
            private int left = 16;   // the page gives an address ten seconds
            @Override public void run() {
                if (pw != mine || !key.equals(crestsAsked)) return;
                host.crests(!Ram.low(act), v -> {
                    if (pw != mine || !key.equals(crestsAsked)) return;
                    if ("\"wait\"".equals(v)) { first.run(); if (--left > 0) ui.postDelayed(this, 700); return; }
                    if (v == null || v.length() < 40) { first.run(); return; }   // none kept, none to come
                    small[0] = true;
                    make(g, key, v, size);
                });
            }
        }.run();
    }

    /** the two pictures made off the main thread and shown together: the large ones in {@code answer}, the small one of a club that has none there */
    private void make(ControlMatch g, String key, String answer, int size) {
        final PopupWindow mine = pw;
        final int[] under = crestsUnder;   // the ground of now, also for an answer asked for before the glass came
        worker.execute(() -> {
            final Bitmap[] big = {null, null};
            final int[] spot = {0, 0};
            try {
                String[] large = ControlMatch.largeOf(answer);
                for (int i = 0; i < 2; i++) {
                    Bitmap b = i == 0 ? g.homeCrest : g.awayCrest;
                    int w = b.getWidth(), h = b.getHeight(), k = Math.max(1, Math.min(3, 150 / Math.max(w, h)));
                    int[] px = new int[w * h];
                    b.getPixels(px, 0, w, 0, 0, w, h);
                    spot[i] = ControlTint.spot(px, under[i]);
                    if (large != null) big[i] = ControlMatch.sharp(large[i], size);
                    if (big[i] == null) big[i] = k == 1 ? b : Bitmap.createBitmap(ControlTint.larger(px, w, k), w * k, h * k, Bitmap.Config.ARGB_8888);
                }
            } catch (RuntimeException | OutOfMemoryError e) { big[0] = g.homeCrest; big[1] = g.awayCrest; }
            ui.post(() -> {
                if (pw != mine || !key.equals(crestsAsked)) return;
                crestsOf = key;
                for (int i = 0; i < 2; i++) { crests[i] = big[i]; spots[i] = spot[i]; }
                if (crestsTo != null) crestsTo.run();
            });
        });
    }

    /** what the living pictures wait for, asked once the page is there: it opens at once and they fill in. A closed page takes nothing in. */
    private void living(Item matches, Item saver) {
        final PopupWindow mine = pw;
        if (matches != null) {
            gameAsked = true;
            Consumer<ControlMatch> got = m -> {
                if (pw != mine || !gameAsked) return;
                gameAsked = false;
                if (m != null) { game = m; matches.value = matchLine(); matches.brief = matchBrief(); }
                if (matches.cell != null) matches.cell.played();
            };
            host.match(got);
            ui.postDelayed(() -> got.accept(null), 1500);   // a page that does not answer: the names alone
        }
        if (saver != null && matters(saver)) host.saverPhoto(px(488), b -> {
            if (pw != mine || b == null) return;
            saverPhoto = b;
            if (saver.cell != null) saver.cell.photo(true);
        });
    }

    /** the block stands large on the first page: its photo is seen */
    private boolean matters(Item it) { return ControlShape.bigs(order(), hidden(), here()).contains(it.key); }

    // ---------------------------------------------------------------- what is kept on this TV

    private SharedPreferences prefs() { return act.getSharedPreferences("control", Context.MODE_PRIVATE); }

    /** the person's order: «blocks», or what the panel before this page had in «rows» */
    private List<String> order() { return ControlShape.order(prefs().getString("blocks", ""), prefs().getString("rows", "")); }

    private Set<String> hidden() { return ControlShape.hidden(prefs().getString("blocks", ""), prefs().getString("off", "")); }

    private void save(List<String> order, Set<String> off) {
        prefs().edit().putString("blocks", android.text.TextUtils.join(",", order)).putString("off", android.text.TextUtils.join(",", off))
                .putString("known", android.text.TextUtils.join(",", LATE_OFF)).apply();   // «rows» and «layout» stay as the older version left them
    }

    /** the picture's own order, nothing hidden; written down, so an older version's list is not read again */
    private void reset() { save(ControlShape.order("", ""), new java.util.LinkedHashSet<>()); }

    private boolean arranged() { return !hidden().isEmpty() || !order().equals(ControlShape.order("", "")); }

    private List<String> here() {
        List<String> out = new ArrayList<>();
        for (Item it : items) out.add(it.key);
        return out;
    }

    /** the keys of the first page's blocks (its two groups), or of the second page's */
    private List<String> keys(boolean first) {
        List<String> out = new ArrayList<>(first ? ControlShape.bigs(order(), hidden(), here()) : ControlShape.rest(order(), hidden(), here()));
        out.addAll(first ? ControlShape.first(order(), hidden(), here()) : ControlShape.away(order(), hidden(), here()));
        return out;
    }

    private Item find(String key) { for (Item it : items) if (it.key.equals(key)) return it; return null; }

    // ---------------------------------------------------------------- the two pages

    private Item tile(String key, String title, String value, int icon, Runnable action) {
        Item it = new Item(key, S.tv(title), S.tv(value), icon);   // a name or line given as our Arabic words (ControlText's) is said in «اللغة»; one already said stays
        it.action = action;
        items.add(it);
        return it;
    }

    private final List<Cell> cells = new ArrayList<>();   // what the arrows go to on this page, in reading order

    /** a page's own ground: the title at the start side ({@code room} px for it), the clock at the end side */
    private void clear(String title, int room) {
        page.removeAllViews();
        menu = null;
        menuOf = null;
        for (Item it : items) it.cell = null;
        cells.clear();
        if (!more) behind.words(0, 0, 0);
        TextView t = words(68, TEXT, "display");
        fit(t, title, 68, 38, px(room), px(120), 1);
        put(t, EDGE, HEAD - 60, room, 120);
        clock = words(44, TEXT, "sans-serif-medium");
        clock.setGravity(Dir.end() | Gravity.CENTER_VERTICAL);
        put(clock, 1920 - EDGE - 240, HEAD - 40, 240, 80);
        fit(clock, host.clock(System.currentTimeMillis()), 44, 26, px(240), px(80), 1);
    }

    /** the first page, the focus on {@code on} (a block's key, "more", or null: the matches, else the first block) */
    private void showMain(String on) {
        more = false;
        List<String> first = keys(true), rest = keys(false);
        // beside the title: only what matters now (at most two)
        List<Item> now = new ArrayList<>();
        for (String k : new String[] {"update", "black", "adhan"}) {
            Item it = find(k);
            if (it == null || now.size() == 2) continue;
            if (k.equals("adhan") && (!ControlShape.adhanNear(adhanAt, System.currentTimeMillis()) || first.contains(k) || hidden().contains(k))) continue;
            now.add(it);
        }
        int w = 460, x = 1920 - EDGE - 240 - 20 - now.size() * (w + GAP);
        clear(S.tv(ControlText.NAME), x - EDGE);
        for (Item it : now) {
            put(new Cell(Cell.HEAD, it, w, 104), x, HEAD - 52, w, 104);
            x += w + GAP;
        }
        List<String> big = ControlShape.bigs(order(), hidden(), here()), round = ControlShape.first(order(), hidden(), here());
        int high = BIG_H - (tight(round) ? TIGHT : 0);
        int[][] at = ControlShape.large(big.size(), WIDTH, high, GAP);
        for (int i = 0; i < at.length; i++) put(new Cell(Cell.LARGE, find(big.get(i)), at[i][2], at[i][3]), EDGE + at[i][0], TOP + at[i][1], at[i][2], at[i][3]);
        int[][] line = ControlShape.across(even(round.size()), WIDTH, GAP);
        int top = TOP + (big.isEmpty() ? 0 : high) + ROUND_GAP, h = FOOT - FOOT_H / 2 - (TOP + high + ROUND_GAP);
        for (int i = 0; i < line.length; i++) put(new Cell(Cell.ROUND, find(round.get(i)), line[i][1], h), EDGE + line[i][0], top, line[i][1], h);
        foot(moving != null ? S.t("حرّكه بالأسهم، واختيار إذا خلصت") : S.t("ضغطة طويلة على أي مربع تغيّر مكانه أو تخفيه"),
                rest.isEmpty() && !arranged() ? null : S.t("المزيد"), () -> showMore(null));
        wire();
        focus(on);
    }

    private static float[] even(int n) {
        float[] out = new float[n];
        java.util.Arrays.fill(out, 1f);
        return out;
    }

    /** the names under the round buttons need more room than the picture's one line: the TV's letters are large, or a name takes two lines (English) */
    private boolean tight(List<String> round) {
        if (fs > 1.1f) return true;
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(host.font("sans-serif-medium"));
        p.setTextSize(px(Cell.NAME_LEAST));
        int[][] at = ControlShape.across(even(round.size()), WIDTH, GAP);
        for (int i = 0; i < at.length; i++) if (p.measureText(called(find(round.get(i)))) > px(at[i][1])) return true;
        return false;
    }

    private static String called(Item it) { return it.called != null ? it.called : it.name; }

    /** «المزيد»: what the first page has no place for, then what is hidden, and the way back to the picture's own order */
    private void showMore(String on) {
        more = true;
        clear(S.t("المزيد"), 1200);
        List<String> rest = ControlShape.rest(order(), hidden(), here()), all = keys(false);
        grid(all, TOP + 24, all.size() - rest.size());
        foot(moving != null ? S.t("حرّكه بالأسهم، واختيار إذا خلصت") : all.isEmpty() ? S.t("كل المربعات في الصفحة الأولى") : S.t("ضغطة طويلة على المربع وحطّه في الصفحة الأولى"),
                arranged() ? S.t("رجّع الترتيب الأصلي") : null, () -> { reset(); lastKey = null; showMain(null); });
        wire();
        focus(on);
    }

    /** the second page's round buttons from {@code top}, each as wide as on the first page, from the start side; the last {@code away} of them are hidden ones */
    private void grid(List<String> keys, int top, int away) {
        int first = top, n = 0, w = (WIDTH - (ControlShape.ROUNDS - 1) * GAP) / ControlShape.ROUNDS, h = DISC + 160;
        for (int count : ControlShape.lines(keys.size())) {
            for (int i = 0; i < count; i++, n++) put(new Cell(n >= keys.size() - away ? Cell.AWAY : Cell.ROUND, find(keys.get(n)), w, h), EDGE + i * (w + GAP), top, w, h);
            top += h + GAP;
        }
        if (n == 0) { behind.words(0, 0, 0); return; }
        int across = ControlShape.lines(n)[0];   // the first line is the longest
        behind.words(px(EDGE + across * w + (across - 1) * GAP), px(first + DISC + 10), px(top - GAP));   // R-1775
    }

    /** the bottom line: what a long press does, and one quiet button at the end side */
    private void foot(String hint, String word, Runnable action) {
        int w = 0;
        if (word != null) {
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(host.font("sans-serif-medium"));
            p.setTextSize(px(26) * fs);
            w = Math.min(620, Math.round(p.measureText(word) / sx) + 2 * 36);
            Cell c = new Cell(Cell.WORD, null, w, FOOT_H);
            c.word(word, action);
            put(c, 1920 - EDGE - w, FOOT - FOOT_H / 2, w, FOOT_H);
        }
        TextView t = words(26, SUB, "sans-serif");
        int room = WIDTH - (w == 0 ? 0 : w + 40);
        fit(t, hint, 26, 18, px(room), px(FOOT_H), 1);
        put(t, EDGE, FOOT - FOOT_H / 2, room, FOOT_H);
    }

    /** the arrows: to the block that stands on that side, up and down to the nearest line, no wrapping */
    private void wire() {
        for (Cell c : cells) {
            int before = beside(c, ControlShape.BEFORE).getId(), after = beside(c, ControlShape.AFTER).getId();
            c.setNextFocusRightId(Dir.rtl() ? before : after);
            c.setNextFocusLeftId(Dir.rtl() ? after : before);
            c.setNextFocusUpId(beside(c, ControlShape.UP).getId());
            c.setNextFocusDownId(beside(c, ControlShape.DOWN).getId());
        }
    }

    /** the block an arrow goes to from this one; itself when there is none there */
    private Cell beside(Cell c, int dir) {
        int[][] at = new int[cells.size()][];
        for (int i = 0; i < at.length; i++) at[i] = cells.get(i).at;
        int to = ControlShape.to(c.at, at, dir);
        return to < 0 ? c : cells.get(to);
    }

    private void focus(String on) {
        Cell start = null, first = null;
        for (Cell c : cells) {
            if (on != null && (c.item != null ? c.item.key.equals(on) : "more".equals(on))) start = c;
            if (c.kind == Cell.LARGE && c.item.key.equals("matches") || first == null && c.kind != Cell.HEAD) first = c;   // the picture's: the matches have it first. What matters now is seen, not walked over
        }
        if (start == null) start = first;
        if (start == null) return;
        final Cell focusFirst = start;
        focusFirst.requestFocus();
        page.post(() -> { if (showing() && page != null && page.findFocus() == null) focusFirst.requestFocus(); });   // the window may take the focus after this call
    }

    /** once a minute while the page is open: its clock, and the values that change by themselves */
    private void tick() {
        if (!showing() || page == null) return;
        if (clock != null) clock.setText(host.clock(System.currentTimeMillis()));
        for (Item it : items) {
            if (it.key.equals("sleep")) { it.setValue(sleepLine()); it.setOn(timed()); }
            else if (it.key.equals("net")) { it.setValue(networkLine()); it.setOn(netOn); }
            else if (it.key.equals("off")) sayOff();
            else if (it.key.equals("saver") && it.cell != null) it.cell.minute();
        }
        sounds();
        if (moving == null && menu == null && find("matches") != null) {   // a game under way: its score and minute, as the home's page has them; one the page no longer names is over
            final PopupWindow mine = pw;
            final Item matches = find("matches");
            host.match(m -> { if (pw == mine && mine != null && (m != null || game != null && game.live)) { game = m; matches.value = matchLine(); matches.brief = matchBrief(); if (matches.cell != null) matches.cell.played(); } });
        }
        ui.postDelayed(this::tick, 60_000 - System.currentTimeMillis() % 60_000);
    }

    /** Back: what is open here goes first; false when the page itself closes */
    private boolean back() {
        if (menu != null) { closeMenu(); return true; }
        if (moving != null) { endMove(); return true; }
        if (more) { showMain("more"); return true; }
        return false;
    }

    // ---------------------------------------------------------------- a long press: move, hide, bring back

    private void openMenu(Cell c) {
        final String key = c.item.key;
        List<Object[]> rows = new ArrayList<>();   // {icon, words, what it does}
        if (c.kind == Cell.AWAY) rows.add(new Object[] {R.drawable.ic_restart, S.t("رجّعه"), (Runnable) () -> bringBack(key)});
        else {
            if (c.item.hold != null) rows.add(new Object[] {c.item.holdIcon, c.item.holdName, c.item.hold});
            if (more) rows.add(new Object[] {R.drawable.ic_apps, S.t("حطّه في الصفحة الأولى"), (Runnable) () -> toFirst(key)});
            if (group(key).size() > 1) rows.add(new Object[] {R.drawable.ic_move, S.tv(AppOptions.MOVE), (Runnable) () -> { moving = key; again(key); }});
            if (!key.equals("settings")) rows.add(new Object[] {R.drawable.ic_hide, S.tv(AppOptions.HIDE), (Runnable) () -> hide(key)});
        }
        if (rows.isEmpty()) return;
        menuOf = c;
        FrameLayout box = new FrameLayout(act);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(30));
        bg.setColor(GlassStyle.over(lookNow.dialog, lookNow.base));
        box.setBackground(bg);
        box.setClickable(true);
        box.setElevation(px(24));
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(host.font("sans-serif-medium"));
        p.setTextSize(px(30) * fs);
        int w = 340, high = Math.round(84 * Math.max(1f, fs)), pad = 14;
        for (Object[] r : rows) w = Math.max(w, Math.round(p.measureText((String) r[1]) / sx) + 40 + 24 + 2 * 28 + 2 * pad);
        List<Cell> cells = new ArrayList<>();
        for (Object[] r : rows) {
            Cell m = new Cell(Cell.MENU, null, w - 2 * pad, high);
            final Runnable go = (Runnable) r[2];
            m.row((Integer) r[0], (String) r[1], () -> { closeMenu(); go.run(); });
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w - 2 * pad), px(high), Dir.start() | Gravity.TOP);
            lp.setMarginStart(px(pad));
            lp.topMargin = px(pad + cells.size() * (high + 6));
            box.addView(m, lp);
            cells.add(m);
        }
        for (int i = 0; i < cells.size(); i++) {
            Cell m = cells.get(i);
            m.setNextFocusLeftId(m.getId());
            m.setNextFocusRightId(m.getId());
            m.setNextFocusUpId(cells.get(Math.max(0, i - 1)).getId());
            m.setNextFocusDownId(cells.get(Math.min(cells.size() - 1, i + 1)).getId());
        }
        int h = 2 * pad + rows.size() * high + (rows.size() - 1) * 6;
        int top = c.at[1], under = top + c.at[3] + 12;
        int y = under + h <= 1080 - 40 ? under : top - 12 - h >= 40 ? top - 12 - h : Math.max(40, Math.min(1080 - 40 - h, top + (c.at[3] - h) / 2));   // under the block, over it when there is no room, in it when it is a tall one
        put(box, Math.max(EDGE, Math.min(1920 - EDGE - w, c.at[0] + (c.at[2] - w) / 2)), y, w, h);
        menu = box;
        cells.get(0).requestFocus();
    }

    private void closeMenu() {
        if (menu == null) return;
        View was = menu;
        menu = null;
        if (menuOf != null) menuOf.requestFocus();
        page.removeView(was);
        menuOf = null;
    }

    /** the same page again, the focus on this block */
    private void again(String key) { if (more) showMore(key); else showMain(key); }

    /** the blocks this one may change places with: all of the first page's, large and round, or the second page's */
    private List<String> group(String key) { return more ? ControlShape.rest(order(), hidden(), here()) : keys(true); }

    private void hide(String key) {
        Set<String> off = hidden();
        off.add(key);
        List<String> was = keys(!more);
        int at = was.indexOf(key);
        String next = at < 0 || was.size() < 2 ? null : was.get(at + 1 < was.size() ? at + 1 : at - 1);
        save(order(), off);
        again(next);
    }

    private void bringBack(String key) {
        Set<String> off = hidden();
        off.remove(key);
        save(order(), off);
        if (keys(true).contains(key)) showMain(key); else again(key);   // where it went is where the focus goes
    }

    /** the last place of the first page's round buttons; the one that was there comes here */
    private void toFirst(String key) {
        List<String> first = ControlShape.first(order(), hidden(), here());
        if (!first.isEmpty()) save(ControlShape.swapped(order(), key, first.get(first.size() - 1)), hidden());
        showMain(key);
    }

    /** the arrows while a block is being moved: it changes places with the one on that side, or the nearest of the line above or below */
    private boolean moveKey(Cell c, int code, KeyEvent e) {
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean side = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT, line = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN;
        if (!ok && !side && !line) return false;
        if (ok) { if (e.getAction() == KeyEvent.ACTION_UP) endMove(); return true; }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        List<String> group = group(moving);
        String to = null;
        Cell other = beside(c, side ? (code == Dir.forwardKey() ? ControlShape.AFTER : ControlShape.BEFORE) : code == KeyEvent.KEYCODE_DPAD_UP ? ControlShape.UP : ControlShape.DOWN);
        if (other != c && other.item != null && group.contains(other.item.key)) to = other.item.key;
        if (to != null) {
            save(ControlShape.swapped(order(), moving, to), hidden());
            again(moving);
        }
        return true;
    }

    private void endMove() {
        String key = moving;
        moving = null;
        again(key);
    }

    // ---------------------------------------------------------------- the blocks

    private int px(float v) { return Math.round(v * sx); }

    /** a view at its place, px of the 1920 x 1080 picture, from the start side */
    private void put(View v, int start, int top, int w, int h) {
        if (v instanceof Cell) { ((Cell) v).at = new int[] {start, top, w, h}; cells.add((Cell) v); }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h), Dir.start() | Gravity.TOP);
        lp.setMarginStart(px(start));
        lp.topMargin = px(top);
        page.addView(v, lp);
    }

    private TextView words(int size, int color, String family) {
        TextView t = new TextView(act);
        t.setTextColor(color);
        t.setTypeface(host.font(family));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        t.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        t.setTextDirection(Dir.text());
        t.setIncludeFontPadding(false);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /**
     * R-780, R-797, R-837: the words as large as their room lets them be: the TV's own letters first, then smaller ones, and only at {@code least} is a
     * word cut. Worked out from the full size each time, so a long name before it never leaves the next one small. Returns the height they take.
     */
    private int fit(TextView t, String s, int size, int least, int w, int h, int lines) {
        float at = largest(t.getTypeface(), s, size, least, w, h, lines);
        if (at > 0) return set(t, s, at, lines, tall);
        at = Math.min(px(size) * fs, px(least));   // not whole even then: the last word is cut
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, at);
        StaticLayout l = lay(new TextPaint(t.getPaint()), s, w);
        return set(t, s, at, lines, l.getLineBottom(Math.min(lines, l.getLineCount()) - 1));
    }

    /** the words in letters already found for them ({@link #largest}); returns the height they take */
    private static int set(TextView t, String s, float at, int lines, int high) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, at);
        t.setMaxLines(lines);
        t.setText(s);
        return high;
    }

    private final TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetricsInt line = new Paint.FontMetricsInt();
    private int tall;   // the height of what largest() found

    /** the largest letters (px) with which the words are whole in this room, from {@code size} down to {@code least}; 0 when not even those. What fits on one line is only measured, never laid out */
    private float largest(Typeface face, String s, int size, int least, int w, int h, int lines) {
        pen.setTypeface(face);
        float from = px(size) * fs, to = Math.min(from, px(least));
        for (float at = from; at >= to; at = at > to ? Math.max(to, at - 2) : to - 1) {
            pen.setTextSize(at);
            if (pen.measureText(s) <= w) {
                pen.getFontMetricsInt(line);
                tall = line.descent - line.ascent;
                if (tall <= h) return at;
                continue;
            }
            if (lines == 1) continue;
            float widest = 0;
            for (String word : s.split("\\s+")) widest = Math.max(widest, pen.measureText(word));
            if (widest > w) continue;
            StaticLayout l = lay(pen, s, w);
            tall = l.getHeight();
            if (l.getLineCount() <= lines && tall <= h) return at;
        }
        return 0;
    }

    private static StaticLayout lay(TextPaint p, String s, int w) { return new StaticLayout(s, p, Math.max(1, w), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false); }

    /**
     * One block. At rest the photo is felt through it (a round button that is on: the calm gold); with the focus it is one solid block with the look's ink,
     * coming in over FOCUS_MS. A large block with a picture of its own (the games, the matches, the screensaver) keeps it, and the solid block comes under
     * its words. No outline, no line, no glow. R-1078: at rest it is glass, a window of the one blurred copy of the photo behind it.
     */
    private final class Cell extends FrameLayout {
        static final int LARGE = 0, ROUND = 1, AWAY = 2, HEAD = 3, WORD = 4, MENU = 5;
        /** the letters of a round button's name, and the smallest it is written in on one line */
        static final int NAME = 31, NAME_LEAST = 26;
        final int kind;
        final Item item;
        int[] at = {0, 0, 0, 0};   // {start, top, width, height} on the page, for the arrows
        private final int w, h, foot;   // foot: the part of a large block its words stand in
        private final ControlGlass fill;
        private final boolean living;
        private TextView name, value, saverClock, numeral;   // numeral: Item.big
        private ImageView glyph, shot;
        private View plate, disc;
        private FrameLayout face;   // the matches' picture, its two crests and the game it shows
        private final ImageView[] crest = {null, null};
        private String drawn = "";
        private int valueW, valueH;
        private final boolean night;   // it has a photo of its own, with light words on it
        private ValueAnimator anim;
        private int shown;   // the fill showing now
        private float lit;   // how far the focus has come in, for a block with its own picture

        Cell(int kind, Item item, int w, int h) {
            super(act);
            this.kind = kind;
            this.item = item;
            this.w = w;
            this.h = h;
            foot = Math.round((h >= 400 ? 158 : 118) * Math.max(1f, Math.min(h >= 400 ? 1.08f : 1.14f, fs)));
            living = kind == LARGE && h >= 240 && (item.key.equals("games") || item.key.equals("matches") || item.key.equals("saver"));
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            boolean round = kind == ROUND || kind == AWAY;
            night = living && item.key.equals("saver");
            fill = new ControlGlass(round ? -1 : px(kind == LARGE ? 38 : kind == HEAD ? 22 : 16), kind == MENU ? 0 : night ? NIGHT : BLOCK);
            if (!round) setBackground(fill);
            if (item == null) return;
            item.cell = this;
            if (living) buildLiving();
            else if (kind == LARGE) buildLarge();
            else if (round) buildRound();
            else buildHead();
            say(item.value);
            setOnClickListener(v -> { if (kind == AWAY) bringBack(item.key); else if (item.action != null) item.action.run(); });
            if (kind != HEAD) setOnLongClickListener(v -> { openMenu(this); return true; });
            setOnKeyListener((v, code, e) -> moving != null && item.key.equals(moving) && moveKey(this, code, e));
            paint(false);
        }

        private ImageView icon(int res, int size, int start, int from) {
            ImageView v = new ImageView(act);
            v.setImageDrawable(act.getDrawable(res).mutate());
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(size), px(size), Dir.start() | Gravity.TOP);
            lp.setMarginStart(px(start));
            lp.topMargin = px(from);
            addView(v, lp);
            return v;
        }

        /** the name and its line one under the other, in the middle of the block's last {@code room} px */
        private void column(int start, int end, int size, int least, int line, int room) {
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_VERTICAL);
            name = words(size, TEXT, "sans-serif-medium");
            valueW = px(w - start - end);
            int nameH = fit(name, item.name, size, least, valueW, px(room), 1);
            value = words(line, SUB, "sans-serif");
            value.setPadding(0, 0, 0, px(8));   // the tails of ج and ح go below the line
            valueH = px(room) - nameH - px(8);
            col.addView(name, new LinearLayout.LayoutParams(-1, -2));
            col.addView(value, new LinearLayout.LayoutParams(-1, -2));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, px(room), Gravity.BOTTOM);
            lp.setMarginStart(px(start));
            lp.setMarginEnd(px(end));
            addView(col, lp);
        }

        private int nameSize() { return w >= 600 ? 54 : h >= 400 ? 46 : 42; }

        /** a large block of a simple kind: its icon, its name and its line on the soft ground; in a low one the icon stands beside the words */
        private void buildLarge() {
            if (h < 240) {
                glyph = icon(item.icon, 76, 38, (h - 76) / 2);
                column(38 + 76 + 30, 26, nameSize(), 24, 28, h);
            } else {
                int side = h >= 400 ? 110 : 76;
                glyph = icon(item.icon, side, 38, h >= 400 ? 44 : 34);
                column(38, 26, nameSize(), 26, 30, foot);
            }
        }

        /** a large block with a picture: the picture over the words' part, and the solid plate of the focus under them (R-1072) */
        private void buildLiving() {
            int high = px(h) - px(foot);
            if (item.key.equals("games")) {   // R-1079: a joystick, no character of the games outside them
                View mark = new View(act);
                mark.setBackground(new GamesMark(TEXT & 0x00FFFFFF | 0xF5000000, 0.6f));
                addView(mark, new FrameLayout.LayoutParams(-1, high, Gravity.TOP));
            } else if (item.key.equals("matches")) {
                face = new FrameLayout(act);
                addView(face, new FrameLayout.LayoutParams(-1, high, Gravity.TOP));
                played();
            } else {
                shot = new ImageView(act);
                shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
                shot.setAlpha(0f);
                addView(shot, new FrameLayout.LayoutParams(-1, -1));
                View shade = new View(act);   // the photo goes darker towards the words
                shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x240A080E, 0x4D0A080E, 0xC70A080E}));
                addView(shade, new FrameLayout.LayoutParams(-1, -1));
                saverClock = words(104, INK, "display");
                saverClock.setGravity(Gravity.CENTER);
                saverClock.setShadowLayer(px(12), 0, px(3), 0x73000000);
                addView(saverClock, new FrameLayout.LayoutParams(-1, high, Gravity.TOP));
                minute();
                photo(false);
            }
            plate = new View(act);
            plate.setBackgroundColor(FOCUSED);
            plate.setAlpha(0f);
            addView(plate, new FrameLayout.LayoutParams(-1, px(foot), Gravity.BOTTOM));
            column(38, 26, nameSize(), 26, 30, foot);
            setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            setClipToOutline(true);
        }

        /** the soft square under a sign: a little light on dark glass, a little shade on pale glass */
        private int sign() { return lookNow.light ? TEXT & 0x00FFFFFF | 0x17000000 : 0x21FFFFFF; }

        /** the glass behind it now, at the place where it stands */
        void glass() { if (kind != MENU && !night) fill.window(sheet, getLeft() + (disc == null ? 0 : disc.getLeft()), getTop() + (disc == null ? 0 : disc.getTop())); }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            glass();
        }

        /** the screensaver's block shows the time as the screensaver does, large over the photo */
        void minute() {
            if (saverClock == null) return;
            String s = digits(System.currentTimeMillis());
            saverClock.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(h >= 400 ? 150 : 96));
            saverClock.setText(s);
        }

        /** the screensaver's photo, once it is read: it comes in with a short fade */
        void photo(boolean fade) {
            if (shot == null || saverPhoto == null) return;
            shot.setImageBitmap(saverPhoto);
            if (fade) shot.animate().alpha(1f).setDuration(FOCUS_MS).setInterpolator(Motion.ease()).start(); else shot.setAlpha(1f);
        }

        /** the matches' picture: the game (its crests free on the glass, or the names alone while a club has no crest here), or the matches' own sign */
        void played() {
            if (face == null) { say(item.value); return; }
            setContentDescription(item.name + S.sep() + heard());
            if (crest[0] != null && game != null && game.homeCrest != null && game.said().equals(drawn)) { crested(); return; }   // the same game, its crests are here now: only they come in
            face.removeAllViews();
            crest[0] = crest[1] = null;
            drawn = game == null ? "" : game.said();
            if (game == null) {
                int side = Math.round((h - foot) * 0.4f);
                ImageView v = new ImageView(act);
                v.setImageDrawable(act.getDrawable(R.drawable.ic_matches).mutate());
                v.getDrawable().setTint(TEXT & 0x00FFFFFF | 0xE0000000);
                GradientDrawable soft = new GradientDrawable();
                soft.setCornerRadius(px(side) * 0.26f);
                soft.setColor(sign());
                v.setBackground(soft);
                int in = px(Math.round(side * 0.24f));
                v.setPadding(in, in, in, in);
                seat(v, (w - side) / 2, (h - foot - side) / 2, side, side);
                return;
            }
            boolean tall = h >= 400, crests = game.homeCrest != null || gameAsked;   // the crests are on their way: their places are there, so nothing jumps
            int room = h - foot, side = Math.round(w * 0.09f), disc = Math.min(Math.round(room * (tall ? 0.41f : 0.5f)), Math.round(w * 0.22f)), top = Math.round(room * (tall ? 0.28f : 0.1f)), under = room - top - disc;
            if (tall) {
                TextView said = words(30, SUB, "sans-serif");
                said.setGravity(Gravity.CENTER);
                fit(said, game.live ? game.status.isEmpty() ? S.t("مباشر الآن") : S.t("مباشر الآن") + S.sep() + game.status : gameDay(), 30, 20, px(w - 2 * 38), px(60), 1);
                seat(said, 38, Math.round(room * 0.165f) - 30, w - 2 * 38, 60);
            }
            int wide = disc + 2 * side - 16;   // a name's room, its middle under the crest's
            String time = game.live && game.hs >= 0 && game.as >= 0 ? Digits.of(game.hs + " - " + game.as) : game.noTime || game.live ? "-" : digits(game.t);
            TextView centre = words(104, TEXT, "display");
            centre.setGravity(Gravity.CENTER);
            int from = crests ? side + disc + Math.round(w * 0.035f) : 8 + wide + 8;
            fitTime(centre, time, tall ? 104 : 72, px(w - 2 * from), px(disc + 40));
            seat(centre, from, top - 20, w - 2 * from, disc + 40);
            for (int i = 0; i < 2; i++) {
                int start = i == 0 ? side : w - side - disc, names = start + disc / 2 - wide / 2;
                TextView club = words(38, TEXT, "sans-serif-medium");
                club.setGravity(Gravity.CENTER);
                String s = i == 0 ? game.h : game.a;
                if (crests) {
                    ImageView v = new ImageView(act);
                    int in = disc / 5;   // room for the soft spot, which goes out round it
                    v.setPadding(px(in), px(in), px(in), px(in));
                    crest[i] = v;
                    seat(v, start - in, top - in, disc + 2 * in, disc + 2 * in);
                    fit(club, s, tall ? 38 : 28, 18, px(wide), px(Math.min(under - 8, tall ? 60 : 48)), 1);
                    seat(club, names, top + disc + 4, wide, Math.min(under - 8, tall ? 72 : 48));
                } else {
                    fit(club, s, tall ? 46 : 34, 20, px(wide), px(disc + 20), 2);
                    seat(club, names, top - 10, wide, disc + 20);
                }
            }
            crested();
        }

        /** the crests, once they are made (R-1078); one that would not be seen on this glass has a soft spot of light (or of shade) under it, going out before its rim */
        private void crested() {
            if (crest[0] == null || game == null || game.homeCrest == null) return;
            final ControlMatch of = game;
            int[] under = new int[2];
            for (int i = 0; i < 2; i++) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) crest[i].getLayoutParams();
                float x = lp.getMarginStart() + lp.width / 2f, y = lp.topMargin + lp.height / 2f;
                under[i] = GlassStyle.over(ControlTint.FALL[1], sheet == null ? GlassStyle.over(BLOCK, lookNow.base) : sheet.colour((Dir.rtl() ? getRight() - x : getLeft() + x), getTop() + y));
            }
            android.view.ViewGroup.LayoutParams seat = crest[0].getLayoutParams();
            crests(of, under, seat.width - 2 * crest[0].getPaddingLeft(), () -> {
                if (game == null || crest[0] == null || !of.h.equals(game.h) || !of.a.equals(game.a)) return;
                for (int i = 0; i < 2; i++) {
                    crest[i].setImageBitmap(crests[i]);
                    int c = spots[i];
                    if (c == 0) { crest[i].setBackground(null); continue; }
                    GradientDrawable soft = new GradientDrawable();
                    soft.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                    soft.setGradientRadius(crest[i].getLayoutParams().width / 2f);
                    soft.setColors(new int[] {c, c, c & 0x00FFFFFF});
                    crest[i].setBackground(soft);
                }
            });
        }

        private void seat(View v, int start, int top, int w, int h) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h), Dir.start() | Gravity.TOP);
            lp.setMarginStart(px(start));
            lp.topMargin = px(top);
            face.addView(v, lp);
        }

        private void fitTime(TextView t, String s, int size, int w, int h) {
            TextPaint p = new TextPaint(t.getPaint());
            float at = px(size);
            for (p.setTextSize(at); at > px(30) && (p.measureText(s) > w || p.descent() - p.ascent() > h * 1.3f); p.setTextSize(at)) at--;
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, at);
            t.setMaxLines(1);
            t.setText(s);
        }

        /** a round button: the disc with its icon, the name and the state under it */
        private void buildRound() {
            disc = new View(act);
            disc.setBackground(fill);
            addView(disc, new FrameLayout.LayoutParams(px(DISC), px(DISC), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            glyph = icon(item.icon, 54, (w - 54) / 2, (DISC - 54) / 2);
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            name = words(NAME, TEXT, "sans-serif-medium");
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            valueW = px(w);
            String s = called(item);
            int room = px(h - DISC - 10);
            float one = largest(name.getTypeface(), s, NAME, Math.round(NAME_LEAST * fs), valueW, room, 1);
            int nameH = one > 0 ? set(name, s, one, 1, tall) : fit(name, s, NAME, 20, valueW, Math.round(room * 0.62f), 2);
            value = words(26, SUB, "sans-serif");
            value.setGravity(Gravity.CENTER_HORIZONTAL);
            valueH = room - nameH;
            col.addView(name, new LinearLayout.LayoutParams(-1, -2));
            col.addView(value, new LinearLayout.LayoutParams(-1, -2));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, room, Gravity.TOP);
            lp.topMargin = px(DISC + 10);
            addView(col, lp);
        }

        /** beside the title: what matters now */
        private void buildHead() {
            glyph = icon(item.icon, 40, 24, (h - 40) / 2);
            column(24 + 40 + 18, 18, 28, 20, 24, h);
            if (item.value.isEmpty()) {   // the update's line is all it says
                name.setMaxLines(2);
                fit(name, item.name, 27, 18, valueW, px(h - 12), 2);
            }
        }

        /** a plain word: the button of the bottom line */
        void word(String s, Runnable action) {
            name = words(26, TEXT, "sans-serif-medium");
            name.setGravity(Gravity.CENTER);
            fit(name, s, 26, 18, px(w - 24), px(h), 1);
            addView(name, new FrameLayout.LayoutParams(-1, -1));
            setContentDescription(s);
            setOnClickListener(v -> action.run());
            paint(false);
        }

        /** a line of the long press's menu */
        void row(int res, String s, Runnable action) {
            glyph = icon(res, 40, 28, (h - 40) / 2);
            name = words(30, TEXT, "sans-serif-medium");
            fit(name, s, 30, 20, px(w - 28 - 40 - 24 - 20), px(h), 1);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
            lp.setMarginStart(px(28 + 40 + 24));
            lp.setMarginEnd(px(20));
            addView(name, lp);
            setContentDescription(s);
            setOnClickListener(v -> action.run());
            setOnKeyListener((v, code, e) -> code == KeyEvent.KEYCODE_DPAD_CENTER && e.getRepeatCount() > 0);   // the OK that opened the menu, still held, does nothing in it
            paint(false);
        }

        /** the line under the name, from the full letters each time */
        void say(String v) {
            boolean round = kind == ROUND || kind == AWAY;
            String big = kind == ROUND && !item.key.equals(moving) ? item.big : null;
            if (kind == ROUND) numeral(big);
            String own = big != null ? S.t("ميجابت/ث") : kind == LARGE && item.line != null && (living || !item.key.equals("matches")) ? item.line : round && item.brief != null ? item.brief : v;
            String s = item.key.equals(moving) ? S.t("حرّكه بالأسهم") : kind == AWAY ? S.t("مخفي، اضغط اختيار ويرجع") : own;
            int size = kind == HEAD ? 24 : round ? 26 : 30, least = kind == LARGE ? 20 : 17;
            value.setVisibility(s.isEmpty() ? GONE : VISIBLE);
            if (!s.isEmpty()) {   // one line; two only when smaller letters are not enough
                float one = living ? 0 : largest(value.getTypeface(), s, size, Math.round((round ? 22 : 20) * fs), valueW, valueH, 1);
                if (one > 0) set(value, s, one, 1, tall); else fit(value, s, size, least, valueW, valueH, living ? 1 : 2);
            }
            setContentDescription(v.isEmpty() ? item.name : item.name + S.sep() + (!s.equals(own) ? s : item.key.equals("matches") ? heard() : v));
        }

        /** the answer in the disc, as large as it lets it be; null: the icon again */
        private void numeral(String n) {
            glyph.setVisibility(n == null ? VISIBLE : GONE);
            if (numeral != null) numeral.setVisibility(n == null ? GONE : VISIBLE);
            if (n == null) return;
            if (numeral == null) {
                numeral = words(56, TEXT, "sans-serif-medium");
                numeral.setGravity(Gravity.CENTER);
                addView(numeral, new FrameLayout.LayoutParams(px(DISC - 14), px(DISC), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            }
            numeral.setTextColor(hasFocus() ? ON : TEXT);
            fit(numeral, n, 56, 26, px(DISC - 14), px(DISC), 1);
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            if (gained && item != null) lastKey = item.key;
            paint(true);
        }

        /** the colours of the state, the focus coming in over FOCUS_MS (ease-out) when it changed */
        void paint(boolean animate) {
            boolean f = hasFocus(), round = kind == ROUND || kind == AWAY, on = item != null && item.on;
            if (kind == LARGE && !Ram.low(act)) {   // a very small growth
                float s = f ? GROW : 1f;
                if (animate) animate().scaleX(s).scaleY(s).setDuration(FOCUS_MS).setInterpolator(Motion.ease()).start();
                else { setScaleX(s); setScaleY(s); }
            }
            if (living) { live(f, animate); return; }
            int rest = round && on ? LIT : 0;   // over the glass
            int target = f ? FOCUSED : rest;
            if (anim != null) anim.cancel();
            if (animate) {
                anim = ValueAnimator.ofArgb(shown == 0 ? target & 0x00FFFFFF : shown, target == 0 ? shown & 0x00FFFFFF : target);   // a colour comes and goes, never through black
                anim.setDuration(FOCUS_MS);
                anim.setInterpolator(Motion.ease());
                anim.addUpdateListener(a -> fill.cover((Integer) a.getAnimatedValue()));
                anim.start();
            } else fill.cover(target);
            shown = target;
            int ink = f ? ON : TEXT;
            if (name != null) name.setTextColor(round ? f ? TEXT : ControlVeil.quiet(lookNow) : ink);   // under a round button the words stand on the photo: the focus makes them brighter
            if (value != null) value.setTextColor(round ? f ? TEXT : SUB : f ? ON_SUB : SUB);
            if (numeral != null) numeral.setTextColor(ink);
            if (glyph != null) glyph.getDrawable().setTint((round || kind == LARGE) && on && !f ? LIT_INK : ink);
            if (kind == LARGE) {   // a simple block that is on: its icon stands on a lit disc of its own
                GradientDrawable lit = new GradientDrawable();
                lit.setShape(GradientDrawable.OVAL);
                lit.setColor(LIT);
                glyph.setBackground(on && !f ? lit : null);
                int in = on ? glyph.getLayoutParams().width / 5 : 0;
                glyph.setPadding(in, in, in, in);
            }
            if (kind == AWAY) for (int i = 0; i < getChildCount(); i++) getChildAt(i).setAlpha(f || getChildAt(i) == name.getParent() ? 1f : 0.6f);   // R-1775: a hidden one has a pale button; its words are read as the others are
        }

        /** the focus of a block with its own picture: the plate comes in under its words */
        private void live(boolean f, boolean animate) {
            name.setTextColor(f ? ON : night ? INK : TEXT);
            value.setTextColor(f ? ON_SUB : night ? DIM : SUB);
            if (anim != null) anim.cancel();
            float to = f ? 1f : 0f;
            if (!animate) { lit(to); return; }
            anim = ValueAnimator.ofFloat(lit, to);
            anim.setDuration(FOCUS_MS);
            anim.setInterpolator(Motion.ease());
            anim.addUpdateListener(a -> lit((Float) a.getAnimatedValue()));
            anim.start();
        }

        private void lit(float v) {
            lit = v;
            plate.setAlpha(v);
        }
    }

    /**
     * The home's own picture under a veil of the look's colour, a little under half (the approved picture), and as much more behind the title and behind the
     * round buttons' words and the bottom line as those need to be read there. The bitmap is the home's: drawn, never copied, never let go here.
     */
    private static final class Behind extends View {
        private final Bitmap photo;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG), veil = new Paint();
        private final int base, scrim;
        private final float head, foot;
        private final GlassStyle.Look look;
        private int side, from, to;   // the second page's words: how far in from the start side, from which height to which; 0 on the first page

        Behind(Context c, Bitmap photo, GlassStyle.Look l) {
            super(c);
            this.photo = photo != null && !photo.isRecycled() ? photo : GlassSource.backdropKnown();
            look = l;
            base = l.base;
            scrim = l.scrim;
            head = need(c, l, 0.06f, 0.2f);
            foot = need(c, l, 0.8f, 0.98f);
        }

        /** the veil under which the second ink reads over this part of the picture (from the home's own small blurred copy; not there yet: from the brightest and darkest of it) */
        private static float need(Context c, GlassStyle.Look l, float from, float to) {
            int[] b = GlassSource.bounds(c);
            Bitmap small = GlassSource.backdropKnown();
            if (small != null && !small.isRecycled()) {
                int w = small.getWidth(), y = Math.round(small.getHeight() * from), h = Math.max(1, Math.round(small.getHeight() * to) - y);
                int[] row = new int[w * h];
                small.getPixels(row, 0, w, 0, y, w, h);
                b = GlassStyle.bounds(row);
            }
            for (int a = 42; a < 90; a += 2)
                if (Math.min(GlassStyle.contrast(l.sub, GlassStyle.over(GlassStyle.scrimColor(l, a / 100f), b[0])), GlassStyle.contrast(l.sub, GlassStyle.over(GlassStyle.scrimColor(l, a / 100f), b[1]))) >= GlassStyle.MIN_CONTRAST) return a / 100f;
            return 0.9f;
        }

        /** R-1775 the second page's names stand on the photo itself, where the veil is at its lightest: as much more of it there as they need, none more on a photo that is dark there; {@code to} 0: the first page */
        void words(int side, int from, int to) {
            if (side == this.side && from == this.from && to == this.to) return;
            this.side = side;
            this.from = from;
            this.to = to;
            if (getWidth() > 0) onSizeChanged(getWidth(), getHeight(), 0, 0);
            invalidate();
        }

        /** where the photo stands on the page: over all of it, its middle in the middle */
        private RectF place(int w, int h) {
            float k = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight()), x = (w - photo.getWidth() * k) / 2, y = (h - photo.getHeight() * k) / 2;
            return new RectF(x, y, x + photo.getWidth() * k, y + photo.getHeight() * k);
        }

        private float behindWords(int w, int h) {
            if (photo == null || photo.isRecycled()) return ControlVeil.need(look, base, base);
            float s = ControlVeil.SMALLER * h / 1080f;
            int sw = Math.max(1, Math.round(side / s)), sh = Math.max(1, Math.round((to - from) / s));
            int[] px = GlassSource.part(photo, place(w, h), Dir.rtl() ? w - side : 0, from, s, sw, sh);
            return px == null ? ControlVeil.need(look, 0xFFFFFFFF, 0xFF000000) : ControlVeil.need(look, px, sw, sh);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            int none = scrim & 0x00FFFFFF;
            if (to > 0) {
                float words = behindWords(w, h);
                veil.setShader(new LinearGradient(0, 0, 0, h, new int[] {a(none, head), a(none, head), a(none, words), a(none, words), a(none, Math.max(0.62f, foot)), a(none, Math.max(0.78f, foot))},
                        new float[] {0, 0.17f, Math.max(0.18f, from / (float) h - 0.01f), Math.min(0.81f, to / (float) h), 0.82f, 1f}, Shader.TileMode.CLAMP));
                return;
            }
            veil.setShader(new LinearGradient(0, 0, 0, h, new int[] {a(none, head), a(none, head), a(none, 0.45f), a(none, 0.5f), a(none, Math.max(0.62f, foot)), a(none, Math.max(0.78f, foot))},
                    new float[] {0, 0.17f, 0.28f, 0.6f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        }

        private static int a(int rgb, float alpha) { return Math.round(alpha * 255) << 24 | rgb; }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (photo == null || photo.isRecycled()) c.drawColor(base);
            else {
                c.drawBitmap(photo, null, place(w, h), paint);
            }
            c.drawRect(0, 0, w, h, veil);
        }
    }

    // ---------------------------------------------------------------- what the tiles say

    /** the sleep timer runs: its button is lit */
    private boolean timed() { return SleepTimer.minutesLeft(act) > 0; }

    private String sleepLine() {
        int left = SleepTimer.minutesLeft(act);
        return left > 0 ? WatchWords.left(left) : S.t("كم نتفرّج؟");
    }

    /** a time as the two pictures write it: its digits alone, without «ص» or «م» */
    private String digits(long ms) { return host.clock(ms).replaceAll("[^\\p{Nd}:]", ""); }

    /** the game's day over it: «مباراة فريقك، الليلة» */
    private String gameDay() {
        java.util.TimeZone zone = ZoneFix.tvZone();
        int d = ControlText.daysTo(game.t, System.currentTimeMillis(), zone);
        if (d <= 0) return ControlText.night(game.t, zone) ? S.t("مباراة فريقك، الليلة") : S.t("مباراة فريقك، اليوم");
        return d == 1 ? S.t("مباراة فريقك، بكرة") : S.t("مباراة فريقك، %s", ControlText.dayOf(game.t, zone, S.en()));
    }

    /** the next of the followed teams' games the home's page handed over (a local read), so the block has it from its first frame */
    private void known(List<sa.urtv.home.sports.KickoffPlan.Game> games) {
        long now = System.currentTimeMillis();
        sa.urtv.home.sports.KickoffPlan.Game next = null;
        for (sa.urtv.home.sports.KickoffPlan.Game g : games) if (g.t > now && (next == null || g.t < next.t)) next = g;
        if (next != null) game = new ControlMatch(next.t, next.h, next.a, null, null, false, false, -1, -1, "");
    }

    /** R-1078, what a screen reader says for the matches: the game that is drawn, whatever its day */
    private String heard() {
        if (game == null || game.live) return matchLine();
        return gameDay() + S.sep() + game.h + S.sep() + game.a + (game.noTime ? "" : S.sep() + host.clock(game.t));
    }

    /** the round button's state: «الليلة ٩:٠٠», «مباشر الآن», else what is there */
    private String matchBrief() {
        if (game == null) return S.t("الجدول والنتائج");
        if (game.live) return S.t("مباشر الآن");
        java.util.TimeZone zone = ZoneFix.tvZone();
        if (game.noTime || ControlText.daysTo(game.t, System.currentTimeMillis(), zone) > 0) return S.t("الجدول والنتائج");
        return ControlText.night(game.t, zone) ? S.t("الليلة %s", host.clock(game.t)) : S.t("اليوم %s", host.clock(game.t));
    }

    /** the followed team's game of today when the home already has it (the list its own page handed over for the kick-off alert: a local read, nothing is asked), else what is there */
    private String matchLine() {
        List<sa.urtv.home.sports.KickoffPlan.Game> games = sa.urtv.home.sports.KickoffStore.games(act);
        if (game == null) known(games);
        if (game != null && game.live) return game.hs < 0 || game.as < 0 ? S.t("%s و%s، مباشر الآن", game.h, game.a) : S.t("%s و%s، مباشر الآن", game.h + " " + Digits.of(game.hs + ""), game.a + " " + Digits.of(game.as + ""));
        long[] at = new long[games.size()];
        for (int i = 0; i < at.length; i++) at[i] = games.get(i).t;
        long now = System.currentTimeMillis();
        java.util.TimeZone zone = ZoneFix.tvZone();
        int g = ControlText.today(at, now, zone);
        if (g < 0) return S.t("الجدول والنتائج");
        String time = host.clock(at[g]);
        return ControlText.night(at[g], zone) ? S.t("الليلة: %s و%s %s", games.get(g).h, games.get(g).a, time) : S.t("اليوم: %s و%s %s", games.get(g).h, games.get(g).a, time);
    }

    /** the network by name, as the TV reports it (the cable, the Wi-Fi's name, or not connected); read now, once (no polling) */
    private String networkLine() {
        boolean wired = false, wifi = false;
        String ssid = null;
        try {
            android.net.ConnectivityManager cm = act.getSystemService(android.net.ConnectivityManager.class);
            android.net.NetworkCapabilities nc = cm == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
            wired = nc != null && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET);
            wifi = nc != null && !wired && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
            if (wifi) {
                WifiManager wm = (WifiManager) act.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                android.net.wifi.WifiInfo info = wm == null ? null : wm.getConnectionInfo();   // one snapshot: two calls could answer two different networks (S8)
                if (info != null) ssid = info.getSSID();
            }
        } catch (RuntimeException e) {   // S8 (A6, the TCL G07): any failure of the network services leaves the row with what it has; the panel must open
            android.util.Log.w("UrTVControl", "network tile failed " + e.getClass().getSimpleName());
        }
        netOn = wired || wifi;
        return ControlText.network(wired, wifi, ssid);
    }

    /** the real output: what AudioManager lists as outputs, with the product name each reports (ControlText.outputs says it); a Bluetooth one lights Bluetooth's button too, with its name */
    private void sounds() {
        int[] types = new int[0];
        String[] products = null;
        try {
            AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
            AudioDeviceInfo[] d = am == null ? new AudioDeviceInfo[0] : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            int[] t = new int[d.length];
            products = new String[d.length];
            for (int i = 0; i < d.length; i++) {
                t[i] = d[i].getType();
                CharSequence p = d[i].getProductName();
                products[i] = p == null ? null : p.toString();
            }
            types = t;
        } catch (RuntimeException | LinkageError e) {   // A6 (TCL G07): the audio service may answer with anything, or an old class: the line says «غير معروف» and the panel stays
            android.util.Log.w("UrTVControl", "output line failed " + e.getClass().getSimpleName());
            products = null;
        }
        Item sound = find("sound"), bluetooth = find("bluetooth");
        if (sound != null) { sound.setValue(ControlText.outputs(types, products)); sound.setOn(ControlText.known(types)); }
        String device = ControlText.bluetooth(types, products);
        if (bluetooth != null) { bluetooth.setValue(device == null ? S.tv(ControlText.BLUETOOTH_HINT) : device); bluetooth.setOn(device != null); }
    }

    /** the first mirroring app this TV can open (ControlText.mirrorApp), as the intent that opens it; null when there is none */
    private Intent mirrorIntent() {
        android.content.pm.PackageManager pm = act.getPackageManager();
        String pkg = ControlText.mirrorApp(p -> launchIntent(pm, p) != null);
        return pkg == null ? null : launchIntent(pm, pkg);
    }

    /** the app's TV screen, else its phone one (a mirroring receiver often has only that); null when it is missing, disabled or has none */
    private static Intent launchIntent(android.content.pm.PackageManager pm, String pkg) {
        try {
            Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
            return i != null ? i : pm.getLaunchIntentForPackage(pkg);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** the first Bluetooth / accessories screen this TV can open (ControlText.bluetoothAction), or null when none resolves */
    private Intent bluetoothIntent() {
        android.content.pm.PackageManager pm = act.getPackageManager();
        String action = ControlText.bluetoothAction(a -> {
            try { return pm.resolveActivity(new Intent(a), 0) != null; } catch (RuntimeException e) { return false; }
        });
        return action == null ? null : new Intent(action);
    }

    /** R-563: the tile's tries (ControlText.bluetoothTries): each Bluetooth action that resolves, then the TV's settings */
    private java.util.List<Intent> bluetoothTries() {
        android.content.pm.PackageManager pm = act.getPackageManager();
        java.util.List<Intent> out = new java.util.ArrayList<>();
        for (String a : ControlText.bluetoothTries(x -> {
            try { return pm.resolveActivity(new Intent(x), 0) != null; } catch (RuntimeException e) { return false; }
        })) out.add(new Intent(a));
        return out;
    }

    /** the first apps screen this TV can open (ControlText.appsAction), or null when none resolves */
    private Intent appsIntent() {
        android.content.pm.PackageManager pm = act.getPackageManager();
        String action = ControlText.appsAction(a -> {
            try { return pm.resolveActivity(new Intent(a), 0) != null; } catch (RuntimeException e) { return false; }
        });
        return action == null ? null : new Intent(action);
    }

    /** the sound settings if this TV has them (the public action), else the TV's settings: never an intent that does not resolve */
    private Intent soundIntent() {
        if (SoundRule.tclPanel(Build.MANUFACTURER, Build.VERSION.SDK_INT)) {
            Intent panel = new Intent(SoundRule.TCL_PANEL);
            try { if (act.getPackageManager().resolveActivity(panel, 0) != null) return panel; } catch (RuntimeException ignored) { }
        }
        Intent sound = new Intent(Settings.ACTION_SOUND_SETTINGS);
        if (SoundRule.stands(prefs().getBoolean("sound_bad", false), prefs().getString("sound_bad_by", null), soundStamp())) return new Intent(Settings.ACTION_SETTINGS);   // this TV's sound screen crashed (SoundRule)
        try {
            return act.getPackageManager().resolveActivity(sound, 0) != null ? sound : new Intent(Settings.ACTION_SETTINGS);
        } catch (RuntimeException e) {
            return new Intent(Settings.ACTION_SETTINGS);
        }
    }

    // ---------------------------------------------------------------- «أطفئ الآن»

    /**
     * With the sleep service on the screen turns off at once. Without it the tile says «يحتاج تفعيل، اضغط للتفعيل» and OK opens the TV's accessibility settings (behind the same
     * lock as the sleep timer's own line) with a line saying which service to turn on; there is no silent fallback here any more («شاشة التوقف» next to it starts the screensaver).
     */
    private void turnOffNow() {
        if (Extras.enabled()) { dismiss(); SleepTimer.turnOff(act); return; }
        dismiss();
        host.launchGuarded(ParentalPolicy.SLEEP_ACCESSIBILITY, Extras.intent(act, "sleep"), "إعدادات التلفزيون");   // 4.3.3: the offer of «إضافات تلفزيونك»
    }

    // ---------------------------------------------------------------- «اختبار السرعة»

    /** OK starts a download of a few MB off the main thread; OK while it runs stops it, but not a double press (R-1365). Closing the panel stops it too. */
    private void speedTest(Item t) {
        long now = android.os.SystemClock.uptimeMillis();
        if (speedAt != 0 && now - speedAt < ControlText.SPEED_HOLD_MS) return;
        if (speed != null) {
            speed.cancel();
            speed = null;
            speedAt = 0;
            t.answer(null, S.t("وقف القياس، اضغط اختيار ونبدأ"));
            return;
        }
        final SpeedTest test = new SpeedTest();
        speed = test;
        speedAt = now;
        t.answer(null, S.t("جاري القياس"));
        final SharedPreferences kept = prefs();
        new Thread(() -> {
            String number = null, said;
            try {
                double v = test.downloadMbps();
                number = Digits.of(ControlText.number(v));
                said = Digits.of(ControlText.mbps(v));
            } catch (java.io.IOException | RuntimeException e) {
                said = test.cancelled() ? null : ControlText.speedFailed(test.reason());
            }
            if (!test.cancelled()) {   // fixed words only (SpeedTest.how): no address, nothing about the line or the person
                android.util.Log.i("UrTVControl", "speed test: " + test.how());
                kept.edit().putString(SPEED_HOW, test.how()).apply();
            }
            final String big = number, result = said;
            ui.post(() -> {
                if (speed != test || !showing()) return;   // cancelled, or the panel closed meanwhile
                speed = null;
                t.answer(big, result);
            });
        }, "speed-test").start();
    }

    private static final String SPEED_HOW = "speed_how";

    /** how the last speed test went, for a problem report; null when none ran */
    static String speedHow(android.content.Context c) { return c.getSharedPreferences("control", android.content.Context.MODE_PRIVATE).getString(SPEED_HOW, null); }

    // ---------------------------------------------------------------- «إعادة التشغيل»

    /** The TV's power menu, asked off the UI thread (Extras.powerMenu). A TV that has none, or an add-on older than this: a line saying to hold the remote's power key. */
    private void powerMenu() {
        dismiss();
        final Context app = act.getApplicationContext();
        new Thread(() -> {
            if (Extras.powerMenu()) return;
            ui.post(() -> android.widget.Toast.makeText(app, S.t("اضغط زر الطاقة في الريموت ضغطة طويلة، واختر إعادة التشغيل"), android.widget.Toast.LENGTH_LONG).show());
        }, "power-menu").start();
    }

}
