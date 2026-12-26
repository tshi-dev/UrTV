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
        String updateLine();        // 4.3.1: the one line when the two apps are not the same build (null: they are); its row opens «تحديث تلفزيوني»
        void openUpdate();
        void openCity();            // 4.3.1 «المدينة»: the screensaver app's city chooser
        String city();              // the city's name as the settings have it, "" when not known
        Bitmap photo();             // the picture the home shows now, null when there is none; only drawn here, never changed or let go
        /** R-1072: a photo of the screensaver's that is on this TV, about {@code w} px wide, read off the main thread and handed over on it (null: none) */
        void saverPhoto(int w, Consumer<Bitmap> to);
        /** R-1072: the followed team's game as the home's own page has it now, handed over on the main thread (null: none known) */
        void match(Consumer<ControlMatch> to);
        void openOurSettings();     // «إعدادات تلفزيونك»: the screensaver app's settings screen, locked by «@urtv»
        void openSettings();        // «الإعدادات»: our settings screen itself (not the hub before it), locked by «@urtv» too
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
    /** what is on is lit in this calm gold in every look, with a dark ink on it (contrast 6.9; white would have 2.6); a block that shows a picture has its own ground and light words */
    private static final int LIT = 0xFFC9954A, LIT_INK = 0xFF1D1A16, PLATE = 0xFFF3EFE6, PLATE_SUB = 0xFF55504A, INK = 0xFFFBF7EF, DIM = 0xC7FBF7EF, PLUM = 0xFF2B2440, PITCH = 0xFF12402F, NIGHT = 0xFF1B1A26;
    /** the focused large block grows this much (8 px at each side of the wide one); not on a weak TV */
    private static final float GROW = 1.02f;
    /** what an older version of this app, put back, would hide by itself unless it is told that this TV has seen them */
    static final String[] LATE_OFF = {"apps", "restart"};

    // the glass look the home shows (GlassSource.look, when the page opens); the blocks its dialog colour over the photo, the focused one the solid focus fill
    private GlassStyle.Look lookNow = GlassStyle.DARK;
    private int BLOCK, FOCUSED, TEXT, SUB, ON, ON_SUB, RING;

    private final Activity act;
    private boolean retryPending;   // #67: one open waiting for the home's window to be attached
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private PopupWindow pw;
    private SpeedTest speed;      // the one running now, or null
    private String lastKey;       // the item that had the focus last: the panel opens on it again while the home stays in front
    private View anchorView;
    private final List<Item> items = new ArrayList<>();   // everything this TV can show
    private FrameLayout page;     // the first page or the second one, over the photo
    private View menu;            // the small menu of a long press, while it is open
    private Cell menuOf;
    private boolean more;         // the second page is showing
    private String moving;        // the block the arrows move now
    private TextView clock;
    private ControlMatch game;    // the followed team's game, null when none is known; and whether the page's answer is still to come
    private boolean gameAsked;
    private Bitmap saverPhoto;    // only while the page is open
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
     * comes straight back. A return within SOUND_FAIL_MS of «مخرج الصوت» opening it is read as that: from then on the row opens the TV's general
     * settings, which every TV has, and never the sound screen again (no crash loop). The mark is kept on this TV.
     */
    static final long SOUND_FAIL_MS = 3500;
    /** 4.3.3: where the crash leaves its «keeps stopping» window up for a moment the return is later: two returns in a row within this are the crash too */
    static final long SOUND_SLOW_FAIL_MS = 10_000;

    private void soundReturned() {
        long t = prefs().getLong("sound_t", 0);
        if (t == 0) return;
        long away = System.currentTimeMillis() - t;
        int quick = prefs().getInt("sound_quick", 0);
        SharedPreferences.Editor e = prefs().edit().remove("sound_t");
        if (soundBroken(away, quick)) e.putBoolean("sound_bad", true);
        e.putInt("sound_quick", away >= 0 && away < SOUND_SLOW_FAIL_MS ? quick + 1 : 0);
        e.apply();
    }

    /** the sound screen crashed: back within SOUND_FAIL_MS, or within SOUND_SLOW_FAIL_MS for the second time in a row (quickBefore: such returns just before) */
    static boolean soundBroken(long away, int quickBefore) {
        if (away < 0) return false;   // the clock moved back
        return away < SOUND_FAIL_MS || (away < SOUND_SLOW_FAIL_MS && quickBefore >= 1);
    }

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
        Cell cell;         // while it is on the screen
        Item(String key, String name, String value, int icon) { this.key = key; this.name = name; this.value = value; this.icon = icon; }
        Item as(String line, String brief, String called) { this.line = line; this.brief = brief; this.called = called; return this; }
        void setValue(String v) {
            if (v == null || v.equals(value)) return;
            value = v;
            brief = null;   // a new state is said as it is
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
        TEXT = l.text; SUB = l.sub; ON = l.onFocus; ON_SUB = l.onFocusSub; RING = l.ring;
        // R-1072: what is on and what has the focus never look alike: a dark look whose focus is a gold of its own, or only a line round a dark block, has the white one here
        if (!l.light && (RING != 0 || GlassStyle.contrast(FOCUSED, LIT) < 1.7)) { FOCUSED = PLATE; ON = LIT_INK; ON_SUB = PLATE_SUB; RING = 0; }
        game = null;
        gameAsked = false;
        saverPhoto = null;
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
            long iq = ControlText.iqamaAt(times, next);
            adhanValue = ControlText.adhanLine(S.tv(ControlText.prayerName(next, times)), host.clock(times[next]), iq > 0 ? host.clock(iq) : "");
        }
        final Item adhan = tile("adhan", ControlText.ADHAN, adhanValue, R.drawable.ic_listen, null);
        adhan.action = () -> {
            try {
                sa.urtv.home.tilawah.AdhanPreview.play(act, sa.urtv.home.tilawah.AdhanPreview.prayerOf(next));   // 4.4: that prayer's own muezzin and level (Fajr's for Fajr, today's or tomorrow's)
                final String was = adhan.value;
                adhan.setValue(S.t("شغّال الآن"));
                adhan.setOn(true);
                ui.postDelayed(() -> { adhan.setOn(false); adhan.setValue(was); }, sa.urtv.home.tilawah.AdhanPreview.SECONDS * 1000L);
            } catch (RuntimeException e) {
                android.util.Log.w("UrTVControl", "adhan preview failed " + e.getClass().getSimpleName());
            }
        };
        Item test = tile("speed", S.t("سرعة النت"), S.t("قِسها الحين"), R.drawable.ic_speed, null);
        test.action = () -> speedTest(test);
        tile("sleep", S.t("مؤقت النوم"), sleepLine(), R.drawable.ic_sleep, () -> { dismiss(); host.openSleep(anchor); }).on = timed();
        Item off = tile("off", S.t("أطفئ التلفزيون"), Extras.enabled() ? S.t("ينطفي على طول") : S.t("يحتاج تفعيل، اضغط للتفعيل"),
                R.drawable.ic_power, null);
        off.action = () -> turnOffNow();
        off.as(null, Extras.enabled() ? S.t("التلفزيون") : S.t("يحتاج تفعيل"), S.t("أطفئ"));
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
            tile("games", S.t("الألعاب"), S.t("بالريموت أو جوالاتكم"), R.drawable.ic_play, () -> { dismiss(); host.openGames(); });
            // the owner (the audit, H6): two ways to the settings, this panel's «الإعدادات» and the gear in the apps row; «تلفزيونك» (games,
            // matches and settings) was a third, and the games and the matches have their own ways
            tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); }).as(S.t("الشكل والبطاقات وكل شي"), null, null);
        }
        tile("matches", S.t("المباريات"), matchLine(), R.drawable.ic_matches, () -> { dismiss(); host.openMatches(); }).as(S.t("الجدول والنتائج والترتيب"), matchBrief(), null);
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
        root.addView(new Behind(act, host.photo(), l), new FrameLayout.LayoutParams(-1, -1));
        page = new FrameLayout(act);
        page.setClipChildren(false);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // The popup's own decor view takes Back before any view of ours does (it starts tracking on the press and dismisses on the release), so a key listener on a cell
        // never sees it: dismiss() is overridden, and Back ends what is open here first (a menu, a move, the second page); every other close is a real one (closeNow)
        pw = new PopupWindow(root, W, H, true) {
            @Override public void dismiss() {
                if (!closeNow && page != null && back()) return;
                super.dismiss();
            }
        };
        pw.setOnDismissListener(() -> {
            if (speed != null) speed.cancel();   // nothing keeps running behind a closed page
            speed = null;
            ui.removeCallbacksAndMessages(null);
            page = null;
            menu = null;
            clock = null;
            for (Item it : items) it.cell = null;
            game = null;   // the crests and the photo go with the page
            saverPhoto = null;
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
            pw = null;
            return;
        }
        in.post(() -> in.animate().alpha(1f).translationY(0f).setDuration(OPEN_MS).setInterpolator(Motion.ease()).withLayer().start());
        ui.postDelayed(this::tick, 60_000 - System.currentTimeMillis() % 60_000);
        living(find("matches"), find("saver"));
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
        int n = 0, w = (WIDTH - (ControlShape.ROUNDS - 1) * GAP) / ControlShape.ROUNDS, h = DISC + 160;
        for (int count : ControlShape.lines(keys.size())) {
            for (int i = 0; i < count; i++, n++) put(new Cell(n >= keys.size() - away ? Cell.AWAY : Cell.ROUND, find(keys.get(n)), w, h), EDGE + i * (w + GAP), top, w, h);
            top += h + GAP;
        }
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
            else if (it.key.equals("saver") && it.cell != null) it.cell.minute();
        }
        sounds();
        if (moving == null && menu == null && find("matches") != null) {   // a game under way: its score and minute, as the home's page has them
            final PopupWindow mine = pw;
            final Item matches = find("matches");
            host.match(m -> { if (pw == mine && mine != null && m != null) { game = m; matches.value = matchLine(); matches.brief = matchBrief(); if (matches.cell != null) matches.cell.played(); } });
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
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(Math.min(px(size) * fs, px(least)), largest(t.getTypeface(), s, size, least, w, h, lines)));
        t.setMaxLines(lines);
        t.setText(s);
        StaticLayout l = lay(new TextPaint(t.getPaint()), s, w);
        return l.getLineBottom(Math.min(lines, l.getLineCount()) - 1);
    }

    /** the largest letters (px) with which the words are whole in this room, from {@code size} down to {@code least}; 0 when not even those */
    private float largest(Typeface face, String s, int size, int least, int w, int h, int lines) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        for (float at = px(size) * fs; at >= Math.min(px(size) * fs, px(least)); at--) {
            p.setTextSize(at);
            StaticLayout l = lay(p, s, w);
            float widest = 0;
            for (String word : s.split("\\s+")) widest = Math.max(widest, p.measureText(word));
            if (l.getLineCount() <= lines && l.getHeight() <= h && widest <= w) return at;
        }
        return 0;
    }

    private static StaticLayout lay(TextPaint p, String s, int w) { return new StaticLayout(s, p, Math.max(1, w), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false); }

    /**
     * One block. At rest the photo is felt through it (a round button that is on: the calm gold); with the focus it is one solid block with the look's ink,
     * coming in over FOCUS_MS. A large block with a picture of its own (the games, the matches, the screensaver) keeps it, and the solid block comes under
     * its words. No outline, no line, no glow.
     */
    private final class Cell extends FrameLayout {
        static final int LARGE = 0, ROUND = 1, AWAY = 2, HEAD = 3, WORD = 4, MENU = 5;
        /** the letters of a round button's name, and the smallest it is written in on one line */
        static final int NAME = 31, NAME_LEAST = 26;
        final int kind;
        final Item item;
        int[] at = {0, 0, 0, 0};   // {start, top, width, height} on the page, for the arrows
        private final int w, h, foot;   // foot: the part of a large block its words stand in
        private final GradientDrawable fill = new GradientDrawable();
        private final boolean living;
        private TextView name, value, saverClock;
        private ImageView glyph, shot;
        private View plate;
        private FrameLayout face;   // the matches' picture, its two crests and the game it shows
        private final ImageView[] crest = {null, null};
        private String drawn = "";
        private GamesArt art;
        private int valueW, valueH, ground;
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
            boolean disc = kind == ROUND || kind == AWAY;
            if (disc) fill.setShape(GradientDrawable.OVAL);   // the picture's round buttons
            else {
                fill.setCornerRadius(px(kind == LARGE ? 38 : kind == HEAD ? 22 : 16));
                setBackground(fill);
            }
            if (item == null) return;
            item.cell = this;
            if (living) buildLiving();
            else if (kind == LARGE) buildLarge();
            else if (disc) buildRound();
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
            ground = item.key.equals("games") ? PLUM : item.key.equals("matches") ? PITCH : NIGHT;
            if (item.key.equals("games")) {
                art = new GamesArt(act, R.drawable.games_wide, PLUM, 0.6f);   // drawn for this app, nobody real
                View people = new View(act);
                people.setBackground(art);
                addView(people, new FrameLayout.LayoutParams(-1, high, Gravity.TOP));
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

        /** the matches' picture: the game (crests on light discs, or the names alone while a club has no crest here), or the empty pitch */
        void played() {
            if (face == null) { say(item.value); return; }
            setContentDescription(item.name + S.sep() + item.value);
            if (crest[0] != null && game != null && game.homeCrest != null && game.said().equals(drawn)) {   // the same game, its crests are here now: only they come in
                crest[0].setImageBitmap(game.homeCrest);
                crest[1].setImageBitmap(game.awayCrest);
                return;
            }
            face.removeAllViews();
            crest[0] = crest[1] = null;
            drawn = game == null ? "" : game.said();
            if (game == null) { face.addView(new Pitch(act), new FrameLayout.LayoutParams(-1, -1)); return; }
            boolean tall = h >= 400, crests = game.homeCrest != null || gameAsked;   // the crests are on their way: their discs are there, so nothing jumps
            int room = h - foot, side = Math.round(w * 0.09f), disc = Math.min(Math.round(room * (tall ? 0.41f : 0.5f)), Math.round(w * 0.22f)), top = Math.round(room * (tall ? 0.28f : 0.1f)), under = room - top - disc;
            if (tall) {
                TextView said = words(30, DIM, "sans-serif");
                said.setGravity(Gravity.CENTER);
                fit(said, game.live ? game.status.isEmpty() ? S.t("مباشر الآن") : S.t("مباشر الآن") + S.sep() + game.status : gameDay(), 30, 20, px(w - 2 * 38), px(60), 1);
                seat(said, 38, Math.round(room * 0.165f) - 30, w - 2 * 38, 60);
            }
            int wide = disc + 2 * side - 16;   // a name's room, its middle under the crest's
            String time = game.live && game.hs >= 0 && game.as >= 0 ? Digits.of(game.hs + " - " + game.as) : game.noTime || game.live ? "-" : digits(game.t);
            TextView centre = words(104, INK, "display");
            centre.setGravity(Gravity.CENTER);
            int from = crests ? side + disc + Math.round(w * 0.035f) : 8 + wide + 8;
            fitTime(centre, time, tall ? 104 : 72, px(w - 2 * from), px(disc + 40));
            seat(centre, from, top - 20, w - 2 * from, disc + 40);
            for (int i = 0; i < 2; i++) {
                int start = i == 0 ? side : w - side - disc, names = start + disc / 2 - wide / 2;
                TextView club = words(38, INK, "sans-serif-medium");
                club.setGravity(Gravity.CENTER);
                String s = i == 0 ? game.h : game.a;
                if (crests) {
                    ImageView v = new ImageView(act);
                    GradientDrawable light = new GradientDrawable();
                    light.setShape(GradientDrawable.OVAL);
                    light.setColor(PLATE);
                    v.setBackground(light);
                    int in = Math.round(disc * 0.17f);
                    v.setPadding(px(in), px(in), px(in), px(in));
                    v.setImageBitmap(i == 0 ? game.homeCrest : game.awayCrest);
                    crest[i] = v;
                    seat(v, start, top, disc, disc);
                    fit(club, s, tall ? 38 : 28, 18, px(wide), px(Math.min(under - 8, tall ? 60 : 48)), 1);
                    seat(club, names, top + disc + 4, wide, Math.min(under - 8, tall ? 72 : 48));
                } else {
                    fit(club, s, tall ? 46 : 34, 20, px(wide), px(disc + 20), 2);
                    seat(club, names, top - 10, wide, disc + 20);
                }
            }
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
            View disc = new View(act);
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
            boolean one = largest(name.getTypeface(), s, NAME, Math.round(NAME_LEAST * fs), valueW, room, 1) > 0;
            int nameH = one ? fit(name, s, NAME, NAME_LEAST, valueW, room, 1) : fit(name, s, NAME, 20, valueW, Math.round(room * 0.62f), 2);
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
            String own = kind == LARGE && item.line != null && (living || !item.key.equals("matches")) ? item.line : round && item.brief != null ? item.brief : v;
            String s = item.key.equals(moving) ? S.t("حرّكه بالأسهم") : kind == AWAY ? S.t("مخفي، اضغط اختيار ويرجع") : own;
            int size = kind == HEAD ? 24 : round ? 26 : 30, least = kind == LARGE ? 20 : 17;
            value.setVisibility(s.isEmpty() ? GONE : VISIBLE);
            if (!s.isEmpty()) fit(value, s, size, least, valueW, valueH, !living && largest(value.getTypeface(), s, size, Math.round((round ? 22 : 20) * fs), valueW, valueH, 1) <= 0 ? 2 : 1);   // one line; two only when smaller letters are not enough
            setContentDescription(v.isEmpty() ? item.name : item.name + S.sep() + (s.equals(own) ? v : s));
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
            int rest = kind == MENU ? 0 : round && on ? LIT : BLOCK;
            int target = f ? FOCUSED : rest;
            if (anim != null) anim.cancel();
            if (animate) {
                anim = ValueAnimator.ofArgb(shown, target);
                anim.setDuration(FOCUS_MS);
                anim.setInterpolator(Motion.ease());
                anim.addUpdateListener(a -> fill.setColor((Integer) a.getAnimatedValue()));
                anim.start();
            } else fill.setColor(target);
            shown = target;
            if (RING != 0) fill.setStroke(f ? px(5) : 0, RING);   // «رملي» by day: a calm focus, a green line round a soft fill
            int ink = f ? ON : TEXT;
            if (name != null) name.setTextColor(round ? f ? TEXT : TEXT & 0x00FFFFFF | 0xE0000000 : ink);   // under a round button the words stand on the photo: the focus makes them brighter
            if (value != null) value.setTextColor(round ? f ? TEXT : SUB : f ? ON_SUB : SUB);
            if (glyph != null) glyph.getDrawable().setTint((round || kind == LARGE) && on && !f ? LIT_INK : ink);
            if (kind == LARGE) {   // a simple block that is on: its icon stands on a lit disc of its own
                GradientDrawable lit = new GradientDrawable();
                lit.setShape(GradientDrawable.OVAL);
                lit.setColor(LIT);
                glyph.setBackground(on && !f ? lit : null);
                int in = on ? glyph.getLayoutParams().width / 5 : 0;
                glyph.setPadding(in, in, in, in);
            }
            if (kind == AWAY) for (int i = 0; i < getChildCount(); i++) getChildAt(i).setAlpha(f ? 1f : 0.6f);
        }

        /** the focus of a block with its own picture: the plate comes in under its words, and the games' people get their full colours */
        private void live(boolean f, boolean animate) {
            fill.setColor(ground);
            name.setTextColor(f ? ON : INK);
            value.setTextColor(f ? ON_SUB : DIM);
            if (anim != null) anim.cancel();
            float to = f ? 1f : 0f;
            if (!animate || art != null && Ram.low(act)) { lit(to); return; }   // a weak TV: the picture's colours at once
            anim = ValueAnimator.ofFloat(lit, to);
            anim.setDuration(FOCUS_MS);
            anim.setInterpolator(Motion.ease());
            anim.addUpdateListener(a -> lit((Float) a.getAnimatedValue()));
            anim.start();
        }

        private void lit(float v) {
            lit = v;
            plate.setAlpha(v);
            if (art != null) art.quiet(1f - v);
        }
    }

    /** a calm football pitch from above, our own drawing: its lines very soft on the green */
    private static final class Pitch extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Pitch(Context c) {
            super(c);
            line.setStyle(Paint.Style.STROKE);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            line.setStrokeWidth(Math.max(1.5f, h / 120f));
            line.setShader(new LinearGradient(0, h * 0.55f, 0, h, 0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));   // going out before the words
            path.reset();
            float x = w / 2f, y = h / 2f, r = h * 0.27f, box = h * 0.6f, deep = Math.min(w * 0.17f, h * 0.42f);
            path.moveTo(x, 0);
            path.lineTo(x, h);
            path.addCircle(x, y, r, Path.Direction.CW);
            path.addRect(-9, y - box / 2, deep, y + box / 2, Path.Direction.CW);
            path.addRect(w - deep, y - box / 2, w + 9, y + box / 2, Path.Direction.CW);
            path.addRect(-9, y - box / 4, deep * 0.42f, y + box / 4, Path.Direction.CW);
            path.addRect(w - deep * 0.42f, y - box / 4, w + 9, y + box / 4, Path.Direction.CW);
            path.addArc(deep - r * 0.6f, y - r * 0.6f, deep + r * 0.6f, y + r * 0.6f, -70, 140);
            path.addArc(w - deep - r * 0.6f, y - r * 0.6f, w - deep + r * 0.6f, y + r * 0.6f, 110, 140);
        }

        @Override protected void onDraw(Canvas c) { c.drawPath(path, line); }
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

        Behind(Context c, Bitmap photo, GlassStyle.Look l) {
            super(c);
            this.photo = photo != null && !photo.isRecycled() ? photo : GlassSource.backdropKnown();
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

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            int none = scrim & 0x00FFFFFF;
            veil.setShader(new LinearGradient(0, 0, 0, h, new int[] {a(none, head), a(none, head), a(none, 0.45f), a(none, 0.5f), a(none, Math.max(0.62f, foot)), a(none, Math.max(0.78f, foot))},
                    new float[] {0, 0.17f, 0.28f, 0.6f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        }

        private static int a(int rgb, float alpha) { return Math.round(alpha * 255) << 24 | rgb; }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (photo == null || photo.isRecycled()) c.drawColor(base);
            else {
                float k = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
                float x = (w - photo.getWidth() * k) / 2, y = (h - photo.getHeight() * k) / 2;
                c.drawBitmap(photo, null, new RectF(x, y, x + photo.getWidth() * k, y + photo.getHeight() * k), paint);
            }
            c.drawRect(0, 0, w, h, veil);
        }
    }

    // ---------------------------------------------------------------- what the tiles say

    /** the sleep timer runs: its button is lit */
    private boolean timed() { return SleepTimer.minutesLeft(act) > 0; }

    private String sleepLine() {
        int left = SleepTimer.minutesLeft(act);
        return Digits.of(left > 0 ? S.t("يعمل: باقي %s د", left) : S.t("متوقف"));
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
        Intent sound = new Intent(Settings.ACTION_SOUND_SETTINGS);
        if (prefs().getBoolean("sound_bad", false)) return new Intent(Settings.ACTION_SETTINGS);   // this TV's sound screen crashed: never again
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

    /** OK starts a download of a few MB off the main thread; OK while it runs stops it. Closing the panel stops it too. */
    private void speedTest(Item t) {
        if (speed != null) {
            speed.cancel();
            speed = null;
            t.setValue(S.t("وقف القياس، اضغط اختيار ونبدأ"));
            return;
        }
        final SpeedTest test = new SpeedTest();
        speed = test;
        t.setValue(S.t("جاري القياس"));
        new Thread(() -> {
            String said;
            try {
                said = Digits.of(ControlText.mbps(test.downloadMbps()));
            } catch (java.io.IOException | RuntimeException e) {
                said = test.cancelled() ? null : S.t("تعذّر القياس: تأكد من الشبكة");
            }
            final String result = said;
            ui.post(() -> {
                if (speed != test || !showing()) return;   // cancelled, or the panel closed meanwhile
                speed = null;
                t.setValue(result);
            });
        }, "speed-test").start();
    }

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
