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

/**
 * «مركز التحكم»: the page the home screen's round pill opens (4.4, the owner's yes of 26 Dec 2026 to a picture; before it a side panel with a list
 * that slid). The whole screen over the home's own photo under a veil: the games with their picture, the matches, the screensaver and the settings,
 * then eight small blocks (the network, the sound, Bluetooth, the sleep timer, the speed, the city, the TV's settings, «أطفئ التلفزيون»). Everything is
 * there at once, nothing scrolls. What else this TV has is on a second page («المزيد»), with what the person hid; a long press on a block moves it,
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
    /** the page's places in px of a 1920 x 1080 screen, as the approved picture has them */
    private static final int EDGE = 96, TOP = 230, GAP = 24, BIG_H = 330, SMALL_TOP = 588, SMALL_H = 150, FOOT = 990, WIDTH = 1920 - 2 * EDGE, RISE = 28;
    /** the games' own purple under their name (the picture's ground, games/art/make_tile.mjs) */
    private static final int PURPLE = 0xFF46307A;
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
    private int bigName = 46;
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
        Cell cell;         // while it is on the screen
        Item(String key, String name, String value, int icon) { this.key = key; this.name = name; this.value = value; this.icon = icon; }
        void setValue(String v) {
            if (v == null || v.equals(value)) return;
            value = v;
            if (cell != null) cell.say(v);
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
        anchorView = anchor;
        more = false;
        moving = null;
        items.clear();

        // the catalogue (docs/UX-REVIEW.md): Wi-Fi and Bluetooth first, then the sound, the speed test, the sleep timer, «أطفئ الآن», mirroring
        Item net = tile("net", S.t("الشبكة"), networkLine(), R.drawable.ic_wifi, () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_WIFI, new Intent(Settings.ACTION_WIFI_SETTINGS), "واي فاي"); });
        // «البلوتوث»: the TV's remotes-and-accessories screen, only when an action for it resolves; locked as the TV's settings are
        final Intent bluetooth = bluetoothIntent();
        if (bluetooth != null)   // R-563: OK tries each Bluetooth screen that resolves, then the TV's settings: one that refuses to start is not the end
            tile("bluetooth", ControlText.BLUETOOTH, ControlText.BLUETOOTH_HINT, R.drawable.ic_bluetooth,
                    () -> { dismiss(); host.launchFirstGuarded(ParentalPolicy.PILL_TV_SETTINGS, bluetoothTries(), ControlText.BLUETOOTH); });
        tile("sound", S.t("الصوت"), outputLine(), R.drawable.ic_sound, () -> {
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
                adhan.setValue(S.t("شغّال الآن"));
            } catch (RuntimeException e) {
                android.util.Log.w("UrTVControl", "adhan preview failed " + e.getClass().getSimpleName());
            }
        };
        Item test = tile("speed", S.t("سرعة النت"), S.t("قِسها الحين"), R.drawable.ic_speed, null);
        test.action = () -> speedTest(test);
        tile("sleep", S.t("مؤقت النوم"), sleepLine(), R.drawable.ic_sleep, () -> { dismiss(); host.openSleep(anchor); });
        Item off = tile("off", S.t("أطفئ التلفزيون"), Extras.enabled() ? S.t("ينطفي على طول") : S.t("يحتاج تفعيل، اضغط للتفعيل"),
                R.drawable.ic_power, null);
        off.action = () -> turnOffNow();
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
            tile("games", S.t("الألعاب"), S.t("العبوا بالريموت أو جوالاتكم"), R.drawable.ic_play, () -> { dismiss(); host.openGames(); });
            // the owner (the audit, H6): two ways to the settings, this panel's «الإعدادات» and the gear in the apps row; «تلفزيونك» (games,
            // matches and settings) was a third, and the games and the matches have their own ways
            tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); });
        }
        tile("matches", S.t("المباريات"), matchLine(), R.drawable.ic_matches, () -> { dismiss(); host.openMatches(); });
        String upd = host.updateLine();
        if (upd != null) tile("update", upd, "", R.drawable.ic_update, () -> { dismiss(); host.openUpdate(); });
        tile("tv", S.t("إعدادات الجهاز"), S.t("إعدادات التلفزيون"), R.drawable.ic_center,
                () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون"); });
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
    }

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

    private List<List<Cell>> walk = new ArrayList<>();   // the page's lines, top to bottom, for the D-pad

    /** a page's own ground: the title at the start side ({@code room} px for it), the clock at the end side */
    private void clear(String title, int room) {
        page.removeAllViews();
        menu = null;
        menuOf = null;
        for (Item it : items) it.cell = null;
        walk = new ArrayList<>();
        TextView t = words(76, TEXT, "display");
        fit(t, title, 76, 40, px(room), px(120), 1);
        put(t, EDGE, 137 - 60, room, 120);
        clock = words(32, SUB, "sans-serif");
        clock.setGravity(Dir.end() | Gravity.CENTER_VERTICAL);
        put(clock, 1920 - EDGE - 240, 137 - 40, 240, 80);
        fit(clock, host.clock(System.currentTimeMillis()), 32, 20, px(240), px(80), 1);
    }

    /** the first page, the focus on {@code on} (a block's key, "more", or null: the first block) */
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
        if (!now.isEmpty()) {
            List<Cell> line = new ArrayList<>();
            for (Item it : now) {
                Cell c = new Cell(Cell.HEAD, it, w, 104);
                put(c, x, 137 - 52, w, 104);
                line.add(c);
                x += w + GAP;
            }
            walk.add(line);
        }
        List<String> big = ControlShape.bigs(order(), hidden(), here());
        if (!big.isEmpty()) {
            float[] share = new float[big.size()];
            for (int i = 0; i < share.length; i++) share[i] = big.get(i).equals("games") ? ControlShape.WIDE : 1f;
            int[][] at = ControlShape.across(share, WIDTH, GAP);
            List<Cell> line = new ArrayList<>();
            bigName = 46;   // one size for the names of this line: what the longest one fits in
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(host.font("sans-serif-medium"));
            for (int i = 0; i < share.length; i++)
                for (p.setTextSize(px(bigName) * fs); bigName > 28 && p.measureText(find(big.get(i)).name) > px(at[i][1] - 34 - 26); p.setTextSize(px(bigName) * fs)) bigName--;
            for (int i = 0; i < share.length; i++) {
                Cell c = new Cell(big.get(i).equals("games") ? Cell.GAMES : Cell.BIG, find(big.get(i)), at[i][1], BIG_H);
                put(c, EDGE + at[i][0], TOP, at[i][1], BIG_H);
                line.add(c);
            }
            walk.add(line);
        }
        grid(ControlShape.first(order(), hidden(), here()), big.isEmpty() ? TOP : SMALL_TOP, 0);
        foot(moving != null ? S.t("حرّكه بالأسهم، وOK إذا خلصت") : S.t("ضغطة طويلة على أي مربع تغيّر مكانه أو تخفيه"),
                rest.isEmpty() && !arranged() ? null : S.t("المزيد"), () -> showMore(null));
        wire();
        focus(on);
    }

    /** «المزيد»: what the first page has no place for, then what is hidden, and the way back to the picture's own order */
    private void showMore(String on) {
        more = true;
        clear(S.t("المزيد"), 1200);
        List<String> rest = ControlShape.rest(order(), hidden(), here()), all = keys(false);
        grid(all, TOP, all.size() - rest.size());
        foot(moving != null ? S.t("حرّكه بالأسهم، وOK إذا خلصت") : all.isEmpty() ? S.t("كل المربعات في الصفحة الأولى") : S.t("ضغطة طويلة على المربع وحطّه في الصفحة الأولى"),
                arranged() ? S.t("رجّع الترتيب الأصلي") : null, () -> { reset(); lastKey = null; showMain(null); });
        wire();
        focus(on);
    }

    /** the small blocks, four to a line at most, from {@code top}; the last {@code away} of them are hidden ones */
    private void grid(List<String> keys, int top, int away) {
        int n = 0;
        for (int count : ControlShape.lines(keys.size())) {
            float[] share = new float[count];
            java.util.Arrays.fill(share, 1f);
            int[][] at = ControlShape.across(share, WIDTH, GAP);
            List<Cell> line = new ArrayList<>();
            for (int i = 0; i < count; i++, n++) {
                Item it = find(keys.get(n));
                Cell c = new Cell(n >= keys.size() - away ? Cell.AWAY : Cell.SMALL, it, at[i][1], SMALL_H);
                put(c, EDGE + at[i][0], top, at[i][1], SMALL_H);
                line.add(c);
            }
            walk.add(line);
            top += SMALL_H + GAP;
        }
    }

    /** the bottom line: what a long press does, and one quiet button at the end side */
    private void foot(String hint, String word, Runnable action) {
        int w = 0;
        if (word != null) {
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(host.font("sans-serif-medium"));
            p.setTextSize(px(28) * fs);
            w = Math.min(620, Math.round(p.measureText(word) / sx) + 2 * 36);
            Cell c = new Cell(Cell.WORD, null, w, 72);
            c.word(word, action);
            put(c, 1920 - EDGE - w, FOOT - 36, w, 72);
            List<Cell> line = new ArrayList<>();
            line.add(c);
            walk.add(line);
        }
        TextView t = words(28, SUB, "sans-serif");
        int room = WIDTH - (w == 0 ? 0 : w + 40);
        fit(t, hint, 28, 20, px(room), px(84), 2);
        put(t, EDGE, FOOT - 42, room, 84);
    }

    /** the arrows: along a line by the reading direction, up and down to the nearest block, no wrapping */
    private void wire() {
        for (int r = 0; r < walk.size(); r++) {
            List<Cell> line = walk.get(r);
            for (int i = 0; i < line.size(); i++) {
                Cell c = line.get(i);
                int before = line.get(Math.max(0, i - 1)).getId(), after = line.get(Math.min(line.size() - 1, i + 1)).getId();
                c.setNextFocusRightId(Dir.rtl() ? before : after);
                c.setNextFocusLeftId(Dir.rtl() ? after : before);
                c.setNextFocusUpId(r == 0 ? c.getId() : nearest(c, walk.get(r - 1)).getId());
                c.setNextFocusDownId(r == walk.size() - 1 ? c.getId() : nearest(c, walk.get(r + 1)).getId());
            }
        }
    }

    private static Cell nearest(Cell c, List<Cell> line) {
        int[][] at = new int[line.size()][];
        for (int i = 0; i < at.length; i++) at[i] = line.get(i).at;
        return line.get(ControlShape.near(c.at, at));
    }

    private void focus(String on) {
        Cell start = null;
        for (List<Cell> line : walk) for (Cell c : line) if (on != null && (c.item != null ? c.item.key.equals(on) : "more".equals(on))) start = c;
        if (start == null) for (List<Cell> line : walk) for (Cell c : line) if (start == null && c.kind != Cell.HEAD) start = c;   // what matters now is seen, not walked over: the first block has the focus
        if (start == null) return;
        final Cell focusFirst = start;
        focusFirst.requestFocus();
        page.post(() -> { if (showing() && page != null && page.findFocus() == null) focusFirst.requestFocus(); });   // the window may take the focus after this call
    }

    /** once a minute while the page is open: its clock, and the values that change by themselves */
    private void tick() {
        if (!showing() || page == null) return;
        if (clock != null) clock.setText(host.clock(System.currentTimeMillis()));
        for (Item it : items) if (it.key.equals("sleep")) it.setValue(sleepLine()); else if (it.key.equals("net")) it.setValue(networkLine()); else if (it.key.equals("sound")) it.setValue(outputLine());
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
        int y = c.top + c.high + 12 + h <= 1080 - 40 ? c.top + c.high + 12 : Math.max(40, c.top - 12 - h);   // under the block, over it when there is no room
        put(box, Math.max(EDGE, Math.min(1920 - EDGE - w, c.at[0] + (c.at[1] - w) / 2)), y, w, h);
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

    /** the blocks this one may change places with: the big ones, the small ones of the first page, or the second page's */
    private List<String> group(String key) {
        return ControlShape.big(key) ? ControlShape.bigs(order(), hidden(), here()) : more ? ControlShape.rest(order(), hidden(), here()) : ControlShape.first(order(), hidden(), here());
    }

    private void hide(String key) {
        Set<String> off = hidden();
        off.add(key);
        List<Cell> line = null;
        int at = 0;
        for (List<Cell> l : walk) for (int i = 0; i < l.size(); i++) if (l.get(i).item != null && l.get(i).item.key.equals(key)) { line = l; at = i; }
        String next = line == null || line.size() < 2 ? null : line.get(at + 1 < line.size() ? at + 1 : at - 1).item.key;
        save(order(), off);
        again(next);
    }

    private void bringBack(String key) {
        Set<String> off = hidden();
        off.remove(key);
        save(order(), off);
        if (keys(true).contains(key)) showMain(key); else again(key);   // where it went is where the focus goes
    }

    /** the last place of the first page's small blocks; the one that was there comes here */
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
        for (int r = 0; r < walk.size(); r++) {
            int i = walk.get(r).indexOf(c);
            if (i < 0) continue;
            int q = side ? i + (code == Dir.forwardKey() ? 1 : -1) : -1, up = r + (code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            Cell other = side ? (q >= 0 && q < walk.get(r).size() ? walk.get(r).get(q) : null) : up >= 0 && up < walk.size() ? nearest(c, walk.get(up)) : null;
            if (other != null && other.item != null && group.contains(other.item.key)) to = other.item.key;
        }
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
        if (v instanceof Cell) { ((Cell) v).at = new int[] {start, w}; ((Cell) v).top = top; ((Cell) v).high = h; }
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

    /** One block: the photo is felt through it at rest; with the focus it is one solid block with the look's ink, coming in over FOCUS_MS. No outline, no line, nothing moves. */
    private final class Cell extends FrameLayout {
        static final int BIG = 0, GAMES = 1, SMALL = 2, AWAY = 3, HEAD = 4, WORD = 5, MENU = 6;
        final int kind;
        final Item item;
        int[] at = {0, 0};   // {start, width} on the page, for the arrows
        int top, high;
        private final int w, h;
        private final GradientDrawable fill = new GradientDrawable();
        private TextView name, value;
        private ImageView glyph;
        private int valueW, valueH;
        private ValueAnimator anim;
        private int shown;   // the fill showing now

        Cell(int kind, Item item, int w, int h) {
            super(act);
            this.kind = kind;
            this.item = item;
            this.w = w;
            this.h = h;
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            fill.setCornerRadius(px(kind == BIG || kind == GAMES ? 34 : kind == SMALL || kind == AWAY ? 30 : 22));
            setBackground(fill);
            if (item == null) return;
            item.cell = this;
            if (kind == GAMES) buildGames();
            else if (kind == BIG) buildBig();
            else buildSmall();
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

        /** the name and its line one under the other: {@code foot} px over the block's foot, or in its middle when it is below 0. Returns the room under the line's top */
        private LinearLayout column(int start, int end, int size, int least, int line, int room, int foot) {
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            name = words(size, TEXT, "sans-serif-medium");
            valueW = px(w - start - end);
            int nameH = fit(name, item.name, size, least, valueW, px(room), 1);
            value = words(line, SUB, "sans-serif");
            value.setPadding(0, 0, 0, px(8));   // the tails of ج and ح go below the line
            valueH = px(room) - nameH - px(8);
            col.addView(name, new LinearLayout.LayoutParams(-1, -2));
            col.addView(value, new LinearLayout.LayoutParams(-1, -2));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, foot < 0 ? Gravity.CENTER_VERTICAL : Gravity.BOTTOM);
            lp.setMarginStart(px(start));
            lp.setMarginEnd(px(end));
            if (foot >= 0) lp.bottomMargin = px(foot);
            addView(col, lp);
            return col;
        }

        private void buildBig() {
            glyph = icon(item.icon, 66, 32, 32);
            column(34, 26, bigName, 26, 28, h - 32 - 66 - 16 - 22, 22);
        }

        /** the games: their own picture over their name (drawn for this app, nobody real); under the focus the name's half is the solid block */
        private void buildGames() {
            ImageView art = new ImageView(act);
            art.setImageResource(R.drawable.games_wide);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout col = column(34, 26, bigName, 26, 28, 178, 12);
            fit(value, item.value, 28, 20, valueW, valueH, 1);
            col.measure(View.MeasureSpec.makeMeasureSpec(valueW, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
            int artH = Math.max(px(h) / 2, Math.min(px(214), px(h) - col.getMeasuredHeight() - px(12 + 12)));   // the picture gives way to large letters
            addView(art, 0, new FrameLayout.LayoutParams(-1, artH, Gravity.TOP));
            setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            setClipToOutline(true);
        }

        private void buildSmall() {
            boolean head = kind == HEAD;
            int side = head ? 40 : 50, start = head ? 24 : 32, gap = head ? 18 : 26;
            glyph = icon(item.icon, side, start, (h - side) / 2);
            column(start + side + gap, head ? 18 : 24, head ? 28 : 34, 20, head ? 24 : 27, h - (head ? 12 : 20), -1);
            if (item.value.isEmpty()) {   // the update's line is all it says
                name.setMaxLines(2);
                fit(name, item.name, 27, 18, valueW, px(h - 12), 2);
            }
        }

        /** a plain word: the button of the bottom line */
        void word(String s, Runnable action) {
            name = words(28, TEXT, "sans-serif-medium");
            name.setGravity(Gravity.CENTER);
            fit(name, s, 28, 18, px(w - 24), px(h), 1);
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
            String s = item.key.equals(moving) ? S.t("حرّكه بالأسهم") : kind == AWAY ? S.t("مخفي، اضغط OK ويرجع") : v;
            value.setVisibility(s.isEmpty() ? GONE : VISIBLE);
            boolean tall = kind == BIG || kind == GAMES;   // one line, so the names beside each other stand on one height; two only when smaller letters are not enough
            if (!s.isEmpty()) fit(value, s, kind == HEAD ? 24 : tall ? 28 : 27, tall ? 20 : 17, valueW, valueH, tall && (kind == GAMES || largest(value.getTypeface(), s, 28, 20, valueW, valueH, 1) > 0) ? 1 : 2);
            setContentDescription(s.isEmpty() ? item.name : item.name + S.sep() + s);
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            if (gained && item != null) lastKey = item.key;
            paint(true);
        }

        /** the sleep timer runs: its block stands out */
        private boolean timed() { return item != null && item.key.equals("sleep") && SleepTimer.minutesLeft(act) > 0; }

        /** the colours of the state, the fill coming in over FOCUS_MS (ease-out) when the focus changed */
        void paint(boolean animate) {
            boolean f = hasFocus();
            int rest = kind == GAMES ? PURPLE : kind == MENU ? 0 : timed() ? GlassStyle.lit(BLOCK, GlassStyle.chosen(lookNow)) : BLOCK;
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
            if (RING != 0) fill.setStroke(f ? px(5) : 0, RING);   // «رملي»: a calm focus, a green line round a soft fill
            int ink = f ? ON : kind == GAMES ? 0xFFFFFFFF : TEXT;
            if (name != null) name.setTextColor(ink);
            if (value != null) value.setTextColor(f ? ON_SUB : kind == GAMES ? 0xFFE6DEF6 : SUB);
            if (glyph != null) glyph.getDrawable().setTint(ink);
            if (kind == AWAY) for (int i = 0; i < getChildCount(); i++) getChildAt(i).setAlpha(f ? 1f : 0.6f);
        }
    }

    /**
     * The home's own picture under a veil of the look's colour, about half (the approved picture), and as much more behind the title and behind the bottom
     * line as their words need to be read there. The bitmap is the home's: drawn, never copied, never let go here.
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
            foot = need(c, l, 0.86f, 0.98f);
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
            for (int a = 50; a < 90; a += 2)
                if (Math.min(GlassStyle.contrast(l.sub, GlassStyle.over(GlassStyle.scrimColor(l, a / 100f), b[0])), GlassStyle.contrast(l.sub, GlassStyle.over(GlassStyle.scrimColor(l, a / 100f), b[1]))) >= GlassStyle.MIN_CONTRAST) return a / 100f;
            return 0.9f;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            int none = scrim & 0x00FFFFFF;
            veil.setShader(new LinearGradient(0, 0, 0, h, new int[] {a(none, head), a(none, head), a(none, 0.52f), a(none, 0.56f), a(none, Math.max(0.58f, foot)), a(none, Math.max(0.58f, foot))},
                    new float[] {0, 0.17f, 0.3f, 0.78f, 0.88f, 1f}, Shader.TileMode.CLAMP));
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

    private String sleepLine() {
        int left = SleepTimer.minutesLeft(act);
        return Digits.of(left > 0 ? S.t("يعمل: باقي %s د", left) : S.t("متوقف"));
    }

    /** the followed team's game of today when the home already has it (the list its own page handed over for the kick-off alert: a local read, nothing is asked), else what is there */
    private String matchLine() {
        List<sa.urtv.home.sports.KickoffPlan.Game> games = sa.urtv.home.sports.KickoffStore.games(act);
        long[] at = new long[games.size()];
        for (int i = 0; i < at.length; i++) at[i] = games.get(i).t;
        long now = System.currentTimeMillis();
        int g = ControlText.today(at, now, java.util.TimeZone.getDefault());
        if (g < 0) return S.t("الجدول والنتائج");
        String time = host.clock(at[g]);
        return ControlText.night(at[g], java.util.TimeZone.getDefault()) ? S.t("الليلة: %s و%s %s", games.get(g).h, games.get(g).a, time) : S.t("اليوم: %s و%s %s", games.get(g).h, games.get(g).a, time);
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
        return ControlText.network(wired, wifi, ssid);
    }

    /** the real output: what AudioManager lists as outputs, with the product name each reports (ControlText.outputs says it) */
    private String outputLine() {
        try {
            AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
            AudioDeviceInfo[] d = am == null ? new AudioDeviceInfo[0] : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            int[] types = new int[d.length];
            String[] products = new String[d.length];
            for (int i = 0; i < d.length; i++) {
                types[i] = d[i].getType();
                CharSequence p = d[i].getProductName();
                products[i] = p == null ? null : p.toString();
            }
            return ControlText.outputs(types, products);
        } catch (RuntimeException | LinkageError e) {   // A6 (TCL G07): the audio service may answer with anything, or an old class: the line says «غير معروف» and the panel stays
            android.util.Log.w("UrTVControl", "output line failed " + e.getClass().getSimpleName());
            return ControlText.outputs(new int[0], null);
        }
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
