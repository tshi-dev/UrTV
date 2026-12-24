package sa.urtv.home;

// Adapted from talkies (https://github.com/rajupp/talkies, MIT, (c) 2026 TechPP) HomeActivity.java (its quick-settings panel: free memory,
// network, speed test, sound output), see THIRD_PARTY_NOTICES.md. The panel itself is written for this home screen.

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * «مركز التحكم»: the panel the home screen's round pill opens, a glass side panel at the start edge of the screen (inside the 5 % safe area,
 * 560 px wide on a 1080p TV, sliding in for 220 ms): four round toggles on top (Bluetooth, the screen mirroring app, the sleep timer,
 * «أطفئ الآن»), then rows with a short value each (the network, the sound output, the speed test, the TV's settings, ours), walked with
 * the D-pad: OK acts, Back closes, the focus goes back to the pill. «تخصيص» (the first line's small button) is a second view of the
 * same panel: a tick for what shows, the arrows (Left and Right) to move a row up or down, at most six rows, «إعادة الضبط» for the
 * defaults; the choice is kept on this TV. Opening it is behind the family lock's «@center»; whatever opens something keeps its own lock (the sleep timer's,
 * the Wi-Fi's, the screensaver's, our settings' «@urtv», the TV's settings') through the host.
 *
 * Nothing runs until a row is pressed: no network traffic (the speed test starts on its OK only and is cancelled when the panel closes)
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
        String updateLine();        // 4.3.1: the one line when the two apps are not the same build (null: they are); its row opens «تحديث تلفزيوني»
        void openUpdate();
        void openCity();            // 4.3.1 «المدينة»: the screensaver app's city chooser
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

    /** the panel: 560 px of 1920 wide, inside the 5 % safe area (x from 96, y from 54 to 1026 at 1080p) */
    static final float PANEL_W = 560f / 1920f, SAFE = 0.05f;
    /** the slide-in, and the focus fill coming in (ms) */
    static final int SLIDE_MS = (int) Motion.MS, FOCUS_MS = (int) Motion.MS;   // 4.4 the same easing everywhere (Motion)
    /** the most rows the panel shows; the four round toggles are not counted */
    static final int MAX_ROWS = 10;   // 4.3.1: ours, the games and the city joined the six; 4.4 review F4: ten, the default eight plus «الأذان والإقامة» and «شاشة سوداء» (the panel scrolls)
    /** the round toggles, in this order; every other item is a row */
    static final String[] TOGGLES = {"bluetooth", "mirror", "sleep", "off"};
    /** the rows' order before the person moves any; «شاشة التوقف» is unticked until they ask for it (its own pill is on the home) */
    static final String[] ROWS = {"net", "sound", "speed", "games", "city", "adhan", "tv", "restart", "apps", "saver", "black"};   // 4.3.1: ours before the TV's, the city beside it; 4.3.3: «الأذان والإقامة»; 4.4 #62: the black screen
    /** the order before 4.3.1 (ours after the TV's): saved by anyone who opened the editor, never a choice, so it follows the new default */
    static final String OLD_DEFAULT = "net,sound,speed,tv,ours,saver";
    static final String[] DEFAULT_OFF = {"saver", "apps"};
    /** rows added after 4.4 that stay unticked for anyone who saved the editor before they existed (their `known` list lacks them): PR #18's «إدارة التطبيقات», PR #65's «إعادة التشغيل» */
    static final String[] LATE_OFF = {"apps", "restart"};

    // the glass look the home shows (GlassSource.look, when the panel opens): the panel opaque over the look's solid colour (it sits over the
    // home's photo as it is), the rows a glass panel on it, the focused one the solid focus fill; GlassStyle checks each of them
    private int PANEL, LINE, FOCUSED, TILE, TEXT, SUB, ON, ON_SUB, ACCENT, RING;

    private final Activity act;
    private boolean retryPending;   // #67: one open waiting for the home's window to be attached
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final float density;
    private PopupWindow pw;
    private SpeedTest speed;      // the one running now, or null
    private String lastKey;       // the item that had the focus last: the panel opens on it again while the home stays in front
    private TextView title;
    private View anchorView;
    private final List<Item> items = new ArrayList<>();   // everything this TV can show, in the default order
    private FrameLayout body;     // what the panel shows now: the main view or «تخصيص»
    private boolean customising;
    /** 4.3.1 «شكل لوحة التحكم» (ControlShape): «طولي» (the default) or «عريض»; set in «تخصيص», read when the panel opens */
    static final String LAYOUT_WIDE = ControlShape.WIDE, LAYOUT_TALL = ControlShape.TALL;
    private float grow = 1f;   // the tall panel's width with a large font (ControlShape.grow)
    private int rowW;   // px of one row in it
    private boolean wideNow = true;
    static boolean isWide(String saved) { return ControlShape.isWide(saved); }

    ControlCenter(Activity act, Host host) {
        this.act = act;
        this.host = host;
        density = act.getResources().getDisplayMetrics().density;
    }

    boolean showing() { return pw != null && pw.isShowing(); }

    private boolean closeNow, backFromCustom;
    private String customKey;   // the row just changed in «تخصيص»: where its list starts; null = the top of the list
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

    private static final int VALUE_SP = 13, VALUE_MIN_SP = 9;   // a row's value: its letters, and how small they may get before a word is cut (R-780)

    /** one thing the panel can show: a round toggle or a row */
    private static final class Item {
        final String key, name;
        String value;
        final int icon;
        Runnable action, hold;
        TextView valueView;   // while it is on the screen
        Item(String key, String name, String value, int icon) { this.key = key; this.name = name; this.value = value; this.icon = icon; }
        boolean toggle() { return Arrays.asList(TOGGLES).contains(key); }
        void setValue(String v) {
            value = v;
            if (valueView == null) return;
            // R-797: a wrap-content line that once shrank for a long name keeps the small letters for every shorter text after it: each new text starts from the full size
            valueView.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
            valueView.setTextSize(VALUE_SP);
            valueView.setText(v);
            valueView.setAutoSizeTextTypeUniformWithConfiguration(VALUE_MIN_SP, VALUE_SP, 1, TypedValue.COMPLEX_UNIT_SP);
            if (valueView.getParent() != null) valueView.setLayoutParams(room(valueView, v));
        }
    }
    /**
     * R-837: the box of a row's value is as wide as its text in full letters, up to the row's free width, and as high as the row. Wrapped round
     * the text, the new one was made to fit the box of the one before it: small letters to the end, and dots where even they did not fit.
     */
    private static LinearLayout.LayoutParams room(TextView t, String v) {
        android.text.TextPaint full = new android.text.TextPaint(t.getPaint());
        full.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, VALUE_SP, t.getResources().getDisplayMetrics()));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.min(t.getMaxWidth(), (int) Math.ceil(full.measureText(v)) + 2), -1);
        lp.setMarginStart(Math.round(8 * t.getResources().getDisplayMetrics().density));
        return lp;
    }

    /** Opens the panel over the home screen; the focus returns to the anchor (the pill) when it closes. */
    void open(View anchor) { open(anchor, null); }

    /** …starting on an item (its key) or on «تخصيص» ("custom"): for the debug pictures; null is the panel as the person finds it */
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
        PANEL = GlassStyle.over(l.dialog, l.base); LINE = l.line; FOCUSED = l.focus; TILE = l.panel; TEXT = l.text; SUB = l.sub;
        ON = l.onFocus; ON_SUB = l.onFocusSub; ACCENT = l.accent; RING = l.ring;
        anchorView = anchor;
        customising = false;
        items.clear();

        // the catalogue (docs/UX-REVIEW.md): Wi-Fi and Bluetooth first, then the sound, the speed test, the sleep timer, «أطفئ الآن», mirroring
        Item net = tile("net", S.t("الشبكة"), networkLine(), R.drawable.ic_wifi, () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_WIFI, new Intent(Settings.ACTION_WIFI_SETTINGS), "واي فاي"); });
        // «البلوتوث»: the TV's remotes-and-accessories screen, only when an action for it resolves; locked as the TV's settings are
        final Intent bluetooth = bluetoothIntent();
        if (bluetooth != null)   // R-563: OK tries each Bluetooth screen that resolves, then the TV's settings: one that refuses to start is not the end
            tile("bluetooth", ControlText.BLUETOOTH, ControlText.BLUETOOTH_HINT, R.drawable.ic_bluetooth,
                    () -> { dismiss(); host.launchFirstGuarded(ParentalPolicy.PILL_TV_SETTINGS, bluetoothTries(), ControlText.BLUETOOTH); });
        tile("sound", S.t("مخرج الصوت"), outputLine(), R.drawable.ic_sound, () -> {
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
        String adhanValue = ControlText.ADHAN_HINT;
        if (next >= 0) {
            long iq = ControlText.iqamaAt(times, next);
            adhanValue = ControlText.adhanLine(S.tv(ControlText.prayerName(next, times)), host.clock(times[next]), iq > 0 ? host.clock(iq) : "");
        }
        final Item adhan = tile("adhan", ControlText.ADHAN, adhanValue, R.drawable.ic_listen, null);
        adhan.action = () -> {
            try {
                sa.urtv.home.tilawah.AdhanPreview.play(act, sa.urtv.home.tilawah.AdhanPreview.prayerOf(next));   // 4.4: that prayer's own muezzin and level (Fajr's for Fajr, today's or tomorrow's)
                adhan.setValue(S.t("يُسمع الآن"));
            } catch (RuntimeException e) {
                android.util.Log.w("UrTVControl", "adhan preview failed " + e.getClass().getSimpleName());
            }
        };
        Item test = tile("speed", S.t("اختبار السرعة"), S.t("اضغط اختيار للبدء"), R.drawable.ic_speed, null);
        test.action = () -> speedTest(test);
        tile("sleep", S.t("مؤقت النوم"), sleepLine(), R.drawable.ic_sleep, () -> { dismiss(); host.openSleep(anchor); });
        Item off = tile("off", S.t("أطفئ الآن"), Extras.enabled() ? S.t("تنطفي على طول") : S.t("يحتاج تفعيل، اضغط للتفعيل"),
                R.drawable.ic_power, null);
        off.action = () -> turnOffNow();
        off.hold = () -> {   // a long OK: «إضافات تلفزيونك» (install it, or turn its service on), behind the same lock as the sleep timer's own line
            dismiss();
            host.launchGuarded(ParentalPolicy.SLEEP_ACCESSIBILITY, Extras.intent(act, "sleep"), "إعدادات التلفزيون");
        };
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
            Item saver = tile("saver", S.t("شاشة التوقف"), S.t("ابدأها الآن"), R.drawable.ic_screensaver, () -> { dismiss(); host.openSaver(); });
            saver.hold = () -> { dismiss(); host.openSaverSettings(); };   // a shortcut: its settings are in «إعدادات تلفزيونك» ← البطاقات
            tile("city", S.t("المدينة"), S.t("للطقس والصلاة"), R.drawable.ic_place, () -> { dismiss(); host.openCity(); });
            tile("games", S.t("الألعاب"), S.t("العب مع العائلة"), R.drawable.ic_play, () -> { dismiss(); host.openGames(); });
            // the owner (the audit, H6): two ways to the settings, this panel's «الإعدادات» and the gear in the apps row; «تلفزيونك» (games,
            // matches and settings) was a third, and the games and the matches have their own ways
            tile("settings", S.t("الإعدادات"), S.t("كل الخيارات"), R.drawable.ic_settings, () -> { dismiss(); host.openSettings(); });
        }
        String upd = host.updateLine();
        if (upd != null) tile("update", upd, "", R.drawable.ic_update, () -> { dismiss(); host.openUpdate(); });
        tile("tv", S.t("إعدادات الجهاز"), S.t("إعدادات التلفزيون"), R.drawable.ic_settings,
                () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, new Intent(Settings.ACTION_SETTINGS), "إعدادات التلفزيون"); });
        // PR #65 (iksasa15) «إعادة التشغيل»: an app cannot restart Android, so the add-on opens the TV's own power menu; only while its service is on
        if (Extras.enabled())
            tile("restart", S.t("إعادة التشغيل"), S.t("من قائمة الطاقة في تلفزيونك"), R.drawable.ic_restart, () -> powerMenu());
        // PR #18 «إدارة التطبيقات»: the TV's own apps screen (remove, stop, permissions); unticked until asked for, only when one of the actions resolves
        final Intent apps = appsIntent();
        if (apps != null)
            tile("apps", ControlText.APPS, ControlText.APPS_HINT, R.drawable.ic_store,
                    () -> { dismiss(); host.launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, apps, ControlText.APPS); });
        // 4.4 «أجزاء UrTV»: a part that is off takes its tile with it (the games, the screensaver, the adhan with the prayers)
        String[][] partTiles = {{"games", "games"}, {"saver", "saver"}, {"adhan", "prayer"}};
        for (String[] pt : partTiles) if (PartsHome.off(act, pt[1])) items.removeIf(it -> it.key.equals(pt[0]));

        android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
        final int W = dm.widthPixels, H = dm.heightPixels;
        final int margin = Math.round(W * SAFE), top = Math.round(H * SAFE);
        wideNow = isWide(prefs().getString("layout", LAYOUT_TALL));
        final int[] sz = ControlShape.size(W, H, wideNow);
        grow = ControlShape.grow(act.getResources().getConfiguration().fontScale, wideNow);
        final int panelW = Math.round(sz[0] * grow), panelH = sz[1];
        rowW = wideNow ? (panelW - dp(16 + 16 + 8)) / 2 : panelW - dp(16 + 16);
        final boolean rtl = Dir.rtl();

        // the popup is the whole screen, clear: the panel slides across it from its own edge, a press outside closes it
        FrameLayout root = FocusGuard.frame(act);
        root.setLayoutDirection(Dir.layout());   // the home is built in code: the popup's own window has no direction either
        root.setOnClickListener(v -> dismiss());
        LinearLayout panel = new LinearLayout(act);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClickable(true);   // a press on the panel itself is not a press outside it
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(PANEL);
        bg.setStroke(dp(1), GlassStyle.over(LINE, PANEL));   // R-838: a border you see through showed the edge of the weather card behind it as a line along the top
        panel.setBackground(bg);
        body = new FrameLayout(act);
        panel.addView(body, new LinearLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams plp = wideNow ? new FrameLayout.LayoutParams(panelW, panelH, Gravity.CENTER) : new FrameLayout.LayoutParams(panelW, panelH, Dir.start() | Gravity.TOP);
        if (!wideNow) { plp.setMarginStart(margin); plp.topMargin = top; }
        root.addView(panel, plp);

        // The popup's own decor view takes Back before any view of ours does (it starts tracking on the press and dismisses on the release), so a key listener on a cell
        // never sees it: «تخصيص» is left by overriding dismiss(): Back there goes back to the panel's list (focus on «تخصيص»), every other close is a real one (closeNow)
        pw = new PopupWindow(root, W, H, true) {
            @Override public void dismiss() {
                if (customising && !closeNow && body != null) { backFromCustom = true; showMain(); return; }
                super.dismiss();
            }
        };
        pw.setElevation(dp(24));
        pw.setOnDismissListener(() -> {
            if (speed != null) speed.cancel();   // nothing keeps running behind a closed panel
            speed = null;
            ui.removeCallbacksAndMessages(null);
            title = null;
            body = null;
            for (Item it : items) it.valueView = null;
            pw = null;
            anchor.requestFocus();
        });
        if ("custom".equals(start)) { customKey = null; showCustom(); }
        else {
            if (start != null) lastKey = start;
            showMain();
        }
        // the slide: from beyond its own edge to its place in Motion.MS on the one curve; a weak TV («الوضع الخفيف») and the wide page fade in where they stand
        final boolean fade = wideNow || Ram.low(anchor.getContext());
        if (fade) panel.setAlpha(0f); else panel.setTranslationX((rtl ? 1 : -1) * (panelW + margin));
        try {
            pw.showAtLocation(anchor.getRootView(), Gravity.NO_GRAVITY, 0, 0);   // the whole screen, from its corner
        } catch (android.view.WindowManager.BadTokenException | IllegalStateException e) {   // #67: the window went between the check and the show
            pw = null;
            return;
        }
        panel.post(() -> { if (fade) panel.animate().alpha(1f).setDuration(SLIDE_MS).setInterpolator(Motion.ease()).start();
            else panel.animate().translationX(0).setDuration(SLIDE_MS).setInterpolator(Motion.ease()).start(); });
    }

    // ---------------------------------------------------------------- what is kept on this TV

    private SharedPreferences prefs() { return act.getSharedPreferences("control", Context.MODE_PRIVATE); }

    private Set<String> unticked() {
        String v = prefs().getString("off", null);
        Set<String> off = new HashSet<>(Arrays.asList(v == null ? DEFAULT_OFF : v.isEmpty() ? new String[0] : v.split(",")));
        if (v != null) {   // saved before a late row existed: it joins unticked, not on top of what they chose
            String known = prefs().getString("known", "");
            for (String k : LATE_OFF) if (!Arrays.asList(known.split(",")).contains(k)) off.add(k);
        }
        return off;
    }

    /** the rows this TV can show, in the person's order (the default order for any they have not placed) */
    private List<Item> rowsInOrder() {
        List<String> order = new ArrayList<>();
        String v = prefs().getString("rows", "");
        if (v.equals(OLD_DEFAULT)) v = "";   // never reordered
        if (!v.isEmpty()) order.addAll(Arrays.asList(v.split(",")));
        for (String k : ROWS) if (!order.contains(k)) order.add(k);
        List<Item> out = new ArrayList<>();
        for (String k : order) { Item it = find(k); if (it != null) out.add(it); }
        return out;
    }

    private List<Item> togglesPresent() {
        List<Item> out = new ArrayList<>();
        for (String k : TOGGLES) { Item it = find(k); if (it != null) out.add(it); }
        return out;
    }

    private Item find(String key) { for (Item it : items) if (it.key.equals(key)) return it; return null; }

    private int tickedRows(Set<String> off) {
        int n = 0;
        for (Item it : rowsInOrder()) if (!off.contains(it.key)) n++;
        return n;
    }

    private void save(List<Item> rows, Set<String> off) {
        StringBuilder r = new StringBuilder(), o = new StringBuilder();
        for (Item it : rows) r.append(r.length() > 0 ? "," : "").append(it.key);
        for (String k : off) o.append(o.length() > 0 ? "," : "").append(k);
        prefs().edit().putString("rows", r.toString()).putString("off", o.toString()).putString("known", android.text.TextUtils.join(",", LATE_OFF)).apply();
    }

    private void reset() { prefs().edit().remove("rows").remove("off").apply(); }

    // ---------------------------------------------------------------- the main view

    /** a round toggle's height: its circle, and its one or two lines as tall as the TV's letters (76 and 92 dp at the usual size) */
    private int toggleHigh(boolean two) { return dp(56) + Math.round(dp(two ? 36 : 20) * Math.max(1f, act.getResources().getConfiguration().fontScale)); }

    /** a row's height: 48 dp, and with large letters as much taller as they are (its value takes two lines then) */
    private int rowHigh() { return Math.round(dp(48) * Math.max(1f, Math.min(1.35f, act.getResources().getConfiguration().fontScale))); }

    /** «أطفئ الآن» while the sleep service is off: its round toggle says so under the name */
    private static boolean needsOn(Item it) { return it != null && it.key.equals("off") && !Extras.enabled(); }

    private Item tile(String key, String title, String value, int icon, Runnable action) {
        Item it = new Item(key, S.tv(title), S.tv(value), icon);   // a name or line given as our Arabic words (ControlText's) is said in «اللغة»; one already said stays
        it.action = action;
        items.add(it);
        return it;
    }

    private void showMain() {
        customising = false;
        body.removeAllViews();
        for (Item it : items) it.valueView = null;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        body.addView(col, new FrameLayout.LayoutParams(-1, -1));
        List<View> focusables = new ArrayList<>();
        Set<String> off = unticked();

        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        title = text(S.tv(ControlText.NAME), 22, TEXT, "sans-serif-medium");
        fits(title);   // «Control Centre» beside «Customise»
        title.setAutoSizeTextTypeUniformWithConfiguration(15, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        Cell custom = new Cell(Cell.PILL, null);
        custom.label(S.t("تخصيص"), ACCENT);
        custom.setOnClickListener(v -> { customKey = null; showCustom(); });
        head.addView(custom, new LinearLayout.LayoutParams(-2, dp(32)));
        head.setMinimumHeight(dp(48));
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));
        focusables.add(custom);

        // the round toggles: four across, each its icon in a circle and its name under it
        List<Item> toggles = new ArrayList<>();
        for (Item it : togglesPresent()) if (!off.contains(it.key)) toggles.add(it);
        List<Cell> toggleCells = new ArrayList<>();
        if (!toggles.isEmpty()) {
            LinearLayout strip = new LinearLayout(act);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            strip.setGravity(Gravity.CENTER_HORIZONTAL);
            for (Item it : toggles) {
                Cell c = new Cell(Cell.TOGGLE, it);
                strip.addView(c, wideNow ? new LinearLayout.LayoutParams(dp(152), toggleHigh(needsOn(it))) : new LinearLayout.LayoutParams(0, toggleHigh(needsOn(it)), 1f));
                focusables.add(c);
                toggleCells.add(c);
            }
            col.addView(strip, new LinearLayout.LayoutParams(-1, -2));
            View line = new View(act);
            line.setBackgroundColor(LINE);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
            llp.topMargin = dp(8);
            llp.bottomMargin = dp(8);
            col.addView(line, llp);
        }
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        List<Cell> rowCells = new ArrayList<>();
        int shown = 0;
        List<Item> shownRows = new ArrayList<>(rowsInOrder());
        Item updRow = find("update"), setRow = find("settings");
        if (setRow != null) shownRows.add(0, setRow);   // 4.4 beta 4 (the tester, build 654): «الإعدادات» always first, on every TV, never one of the person's rows
        if (updRow != null) shownRows.add(0, updRow);   // the build mismatch comes first and is not one of the person's rows
        for (Item it : shownRows) {
            boolean fixed = it.key.equals("update") || it.key.equals("settings");
            if (!fixed && (off.contains(it.key) || (shown >= MAX_ROWS && !it.key.equals("black")))) continue;   // «شاشة سوداء» is only here while something plays: never behind the cap
            if (!fixed && !it.key.equals("black")) shown++;
            Cell c = new Cell(Cell.ROW, it);
            if (wideNow) {   // two to a line, the first at the start side
                if (rowCells.size() % 2 == 0) {
                    LinearLayout line = new LinearLayout(act);
                    line.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, rowHigh());
                    if (!rowCells.isEmpty()) llp.topMargin = dp(4);
                    list.addView(line, llp);
                }
                LinearLayout line = (LinearLayout) list.getChildAt(list.getChildCount() - 1);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1f);
                if (rowCells.size() % 2 == 1) clp.setMarginStart(dp(8));
                line.addView(c, clp);
            } else {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, rowHigh());
                if (!rowCells.isEmpty()) lp.topMargin = dp(4);
                list.addView(c, lp);
            }
            focusables.add(c);
            rowCells.add(c);
        }
        ScrollView scroller = new ScrollView(act);   // a short screen scrolls what does not fit, with the focus
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(list, new ScrollView.LayoutParams(-1, -2));
        col.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1f));

        // D-pad: the toggles walk along their strip (the first is the start one: the right one in Arabic), up and down by the lines, no wrapping
        for (int i = 0; i < toggleCells.size(); i++) {
            Cell c = toggleCells.get(i);
            int before = i == 0 ? c.getId() : toggleCells.get(i - 1).getId(), after = i == toggleCells.size() - 1 ? c.getId() : toggleCells.get(i + 1).getId();
            c.setNextFocusRightId(Dir.rtl() ? before : after);
            c.setNextFocusLeftId(Dir.rtl() ? after : before);
            c.setNextFocusUpId(custom.getId());
            c.setNextFocusDownId(rowCells.isEmpty() ? c.getId() : rowCells.get(0).getId());
        }
        custom.setNextFocusUpId(custom.getId());
        custom.setNextFocusDownId(!toggleCells.isEmpty() ? toggleCells.get(0).getId() : rowCells.isEmpty() ? custom.getId() : rowCells.get(0).getId());
        for (int i = 0; i < rowCells.size(); i++) {
            Cell c = rowCells.get(i);
            int[] g = ControlShape.go(i, rowCells.size(), wideNow, Dir.rtl());
            c.setNextFocusRightId(g[0] < 0 ? c.getId() : rowCells.get(g[0]).getId());
            c.setNextFocusLeftId(g[1] < 0 ? c.getId() : rowCells.get(g[1]).getId());
            c.setNextFocusUpId(g[2] == ControlShape.ABOVE ? (toggleCells.isEmpty() ? custom.getId() : toggleCells.get(0).getId()) : g[2] < 0 ? c.getId() : rowCells.get(g[2]).getId());
            c.setNextFocusDownId(g[3] < 0 ? c.getId() : rowCells.get(g[3]).getId());
        }
        if (backFromCustom) {   // Back from «تخصيص»: the focus is on the button that opened it
            backFromCustom = false;
            final View fc = custom;
            fc.requestFocus();
            body.post(() -> { if (showing() && !fc.hasFocus()) fc.requestFocus(); });
        } else focusStart(focusables);
    }

    // ---------------------------------------------------------------- «تخصيص»

    private void showCustom() {
        customising = true;
        body.removeAllViews();
        for (Item it : items) it.valueView = null;
        title = null;
        final Set<String> off = unticked();
        final List<Item> rows = rowsInOrder();
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        body.addView(col, new FrameLayout.LayoutParams(-1, -1));
        List<View> focusables = new ArrayList<>();

        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Cell back = new Cell(Cell.BACK, null);
        back.setOnClickListener(v -> showMain());
        head.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));
        focusables.add(back);
        TextView t = text(S.t("تخصيص"), 22, TEXT, "sans-serif-medium");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.setMarginStart(dp(8));
        head.addView(t, tlp);
        TextView count = text(Digits.of(S.t("%s من %s", tickedRows(off), MAX_ROWS)), 14, SUB, "sans-serif");
        head.addView(count, new LinearLayout.LayoutParams(-2, -2));
        col.addView(head, new LinearLayout.LayoutParams(-1, dp(48)));
        TextView hint = text(S.t("اختر ما يظهر ورتّبه بالأسهم"), 13, SUB, "sans-serif");
        hint.setMaxLines(2);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.bottomMargin = dp(8);
        col.addView(hint, hlp);

        final Cell shape = new Cell(Cell.PILL, null);   // «شكل لوحة التحكم»: wide or tall, from the next time the panel opens
        shape.label(S.t("شكل اللوحة") + ": " + (isWide(prefs().getString("layout", LAYOUT_TALL)) ? S.t("عريض") : S.t("طولي")), TEXT);
        shape.setOnClickListener(v -> {
            prefs().edit().putString("layout", isWide(prefs().getString("layout", LAYOUT_TALL)) ? LAYOUT_TALL : LAYOUT_WIDE).apply();
            customKey = "shape";
            showCustom();
        });
        LinearLayout.LayoutParams shp = new LinearLayout.LayoutParams(-1, dp(44));
        shp.bottomMargin = dp(8);
        col.addView(shape, shp);
        focusables.add(shape);

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        List<Cell> cells = new ArrayList<>();
        List<Item> all = new ArrayList<>(rows);
        all.addAll(togglesPresent());
        for (int i = 0; i < all.size(); i++) {
            final Item it = all.get(i);
            final int at = i;
            Cell c = new Cell(Cell.CHECK, it);
            c.ticked = !off.contains(it.key);
            c.paint(false);
            c.setOnClickListener(v -> {
                Set<String> now = unticked();
                if (now.contains(it.key)) {
                    if (!it.toggle() && tickedRows(now) >= MAX_ROWS) return;   // the sixth row is the last
                    now.remove(it.key);
                } else now.add(it.key);
                save(rowsInOrder(), now);
                customKey = it.key;
                showCustom();
            });
            c.setOnKeyListener((v, code, e) -> {
                if (code == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) showMain(); return true; }
                boolean up = code == (Dir.rtl() ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT), down = code == (Dir.rtl() ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
                if (!up && !down) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN && !it.toggle()) {   // the arrows move a row; a toggle keeps its place
                    List<Item> now = rowsInOrder();
                    int p = now.indexOf(it), q = p + (up ? -1 : 1);
                    if (q >= 0 && q < now.size()) {
                        now.remove(p);
                        now.add(q, it);
                        save(now, unticked());
                        customKey = it.key;
                        showCustom();
                    }
                }
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            if (i > 0) lp.topMargin = dp(4);
            list.addView(c, lp);
            cells.add(c);
            focusables.add(c);
        }
        ScrollView scroller = new ScrollView(act);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(list, new ScrollView.LayoutParams(-1, -2));
        col.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout foot = new LinearLayout(act);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        Cell done = new Cell(Cell.PRIMARY, null);
        done.label(S.t("تم"), 0);
        done.setOnClickListener(v -> showMain());
        Cell reset = new Cell(Cell.PILL, null);
        reset.label(S.t("إعادة الضبط"), TEXT);
        reset.setOnClickListener(v -> { reset(); lastKey = null; customKey = null; showCustom(); });
        // «تم» first (the start side), «إعادة الضبط» after it, 16 px apart
        foot.addView(done, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, dp(48));
        rlp.setMarginStart(dp(12));
        foot.addView(reset, rlp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = dp(12);
        col.addView(foot, flp);
        focusables.add(done);
        focusables.add(reset);

        // up and down by the lines: back, the list, the footer; no wrapping; left and right stay where they are (the arrows move a row)
        List<View> walk = new ArrayList<>();
        walk.add(back);
        walk.add(shape);
        walk.addAll(cells);
        walk.add(done);
        for (int i = 0; i < walk.size(); i++) {
            View c = walk.get(i);
            c.setNextFocusUpId(i == 0 ? c.getId() : walk.get(i - 1).getId());
            c.setNextFocusDownId(i == walk.size() - 1 ? c.getId() : walk.get(i + 1).getId());
            if (c != done) { c.setNextFocusLeftId(c.getId()); c.setNextFocusRightId(c.getId()); }
            if (c == shape) c.setOnKeyListener((vv, code, e) -> {
                if (code != KeyEvent.KEYCODE_BACK) return false;
                if (e.getAction() == KeyEvent.ACTION_UP) showMain();
                return true;
            });
        }
        done.setNextFocusLeftId(Dir.rtl() ? reset.getId() : done.getId());
        done.setNextFocusRightId(Dir.rtl() ? done.getId() : reset.getId());
        reset.setNextFocusLeftId(Dir.rtl() ? reset.getId() : done.getId());
        reset.setNextFocusRightId(Dir.rtl() ? done.getId() : reset.getId());
        reset.setNextFocusUpId(cells.isEmpty() ? back.getId() : cells.get(cells.size() - 1).getId());
        reset.setNextFocusDownId(reset.getId());
        // Back from any button here goes back to the main view, not out of the panel
        for (View v : new View[] {done, reset}) v.setOnKeyListener((vv, code, e) -> {
            if (code != KeyEvent.KEYCODE_BACK) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) showMain();
            return true;
        });
        back.setOnKeyListener((vv, code, e) -> {
            if (code != KeyEvent.KEYCODE_BACK) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) showMain();
            return true;
        });
        // the focus: the row just changed, else the first line of the list
        View start = "shape".equals(customKey) ? shape : null;
        for (Cell c : cells) if (c.item != null && c.item.key.equals(customKey)) start = c;
        if (start == null) start = cells.isEmpty() ? back : cells.get(0);
        start.requestFocus();
        if (start == (cells.isEmpty() ? back : cells.get(0))) scroller.post(() -> scroller.scrollTo(0, 0));   // opened at the top: the first row whole, not half hidden
        final View fs = start;
        body.post(() -> { if (showing() && !fs.hasFocus()) fs.requestFocus(); });
    }

    /** the focus on the item used last while the home stays in front, else the first line of the list (the first row, else a toggle) */
    private void focusStart(List<View> focusables) {
        View start = null;
        for (View v : focusables) if (v instanceof Cell && ((Cell) v).item != null && ((Cell) v).item.key.equals(lastKey)) start = v;
        if (start == null) for (View v : focusables) if (v instanceof Cell && ((Cell) v).kind == Cell.TOGGLE) { start = v; break; }
        if (start == null) start = focusables.get(0);
        final View focusFirst = start;
        focusFirst.requestFocus();
        body.post(() -> { if (showing() && !focusFirst.hasFocus()) focusFirst.requestFocus(); });   // the window may take the focus after this call
    }

    private TextView text(String s, int sp, int color, String family) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(host.font(family));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        return t;
    }

    /** R-711: one line that may shrink (setAutoSizeText…): Android looks at the width only when the text is not a «single line» one */
    private static void fits(TextView t) { t.setSingleLine(false); t.setMaxLines(1); }

    // ---------------------------------------------------------------- the cells

    /** One focusable thing in the panel; its fill comes in over FOCUS_MS when it has the focus, solid, with the look's ink over it. */
    private final class Cell extends LinearLayout {
        static final int TOGGLE = 0, ROW = 1, CHECK = 2, PILL = 3, PRIMARY = 4, BACK = 5;
        /** 4.4: «تخصيص», «شكل لوحة التحكم», «إعادة الترتيب», «تم»: plain words at rest (no outline), an 8 dp rounded fill on focus, never a capsule */
        static final int WORD_RADIUS = 8;
        final int kind;
        final Item item;
        boolean ticked;
        private final GradientDrawable fill = new GradientDrawable();
        private final GradientDrawable circle = new GradientDrawable();
        private TextView name, value, own;
        private ImageView glyph, mark, chevron, chevron2;
        private ValueAnimator anim;
        private int shown;   // the fill showing now

        Cell(int kind, Item item) {
            super(act);
            this.kind = kind;
            this.item = item;
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            fill.setCornerRadius(dp(kind == PILL || kind == PRIMARY ? WORD_RADIUS : 12));   // 4.4 the owner (no pills): a word, its focus a rounded square
            if (kind == TOGGLE) buildToggle();
            else if (kind == ROW) buildRow();
            else if (kind == CHECK) buildCheck();
            else if (kind == BACK) buildBack();
            if (kind != TOGGLE) setBackground(fill);
            if (item != null) {
                setContentDescription(needsOn(item) ? item.name + ", " + item.value : item.name);
                setOnClickListener(v -> { if (item.action != null) item.action.run(); });
                if (item.hold != null) setOnLongClickListener(v -> { item.hold.run(); return true; });
            }
            paint(false);
        }

        void label(String s, int ink) {
            setGravity(Gravity.CENTER);
            setPadding(dp(16), 0, dp(16), 0);
            own = text(s, 15, ink == 0 ? ON : ink, "sans-serif-medium");
            own.setGravity(Gravity.CENTER);
            own.setSingleLine(true);
            addView(own, new LayoutParams(-2, -2));
            labelInk = ink;
            setContentDescription(s);
            paint(false);
        }
        private int labelInk;

        private void buildToggle() {
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout disc = new FrameLayout(act);
            disc.setBackground(circle);
            glyph = icon(item.icon, 24);
            disc.addView(glyph, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            addView(disc, new LayoutParams(dp(44), dp(44)));
            name = text(item.name, 12, TEXT, "sans-serif");
            name.setGravity(Gravity.CENTER);
            name.setPadding(dp(2), 0, dp(2), 0);
            LayoutParams nlp = new LayoutParams(-1, -2);
            nlp.topMargin = dp(4);
            addView(name, nlp);
            if (needsOn(item)) {   // a round toggle shows its name only: the state «needs turning on» is its second line, so it is seen before OK is pressed
                TextView note = text(S.t("يحتاج تفعيل"), 11, ACCENT, "sans-serif");
                note.setGravity(Gravity.CENTER);
                note.setPadding(dp(2), 0, dp(2), 0);
                fits(note);
                note.setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, TypedValue.COMPLEX_UNIT_SP);
                addView(note, new LayoutParams(-1, Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18, act.getResources().getDisplayMetrics()))));
            }
            circle.setShape(GradientDrawable.OVAL);
        }

        private void buildRow() {
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), 0, dp(12), 0);
            glyph = icon(item.icon, 24);
            addView(glyph, new LayoutParams(dp(24), dp(24)));
            name = text(item.name, 16, TEXT, "sans-serif-medium");
            fits(name);
            name.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);   // the title shrinks to fit before it is cut («إعدادات تلفزيونك» in a 280 dp panel)
            LayoutParams nlp = new LayoutParams(0, -1, 1f);
            nlp.setMarginStart(dp(12));
            addView(name, nlp);
            value = text(item.value, VALUE_SP, SUB, "sans-serif");
            boolean opens = item.key.equals("tv") || item.key.equals("ours");   // these open another screen: a chevron on the end side
            int left = rowW - dp(12 + 24 + 12 + 8 + 12) - (opens ? dp(8 + 16) : 0) - (int) Math.ceil(name.getPaint().measureText(item.name));   // R-837: what this title leaves is the value's
            value.setMaxWidth(Math.max(left, Math.round(act.getResources().getDisplayMetrics().widthPixels * PANEL_W * 0.30f * grow)));   // never the title's room
            value.setGravity(Dir.end() | Gravity.CENTER_VERTICAL);
            value.setSingleLine(false);   // R-780: more lines, and smaller letters after that («HDMI ARC» with a sound bar's long name), before a word is cut
            value.setMaxLines(3);
            value.setAutoSizeTextTypeUniformWithConfiguration(VALUE_MIN_SP, VALUE_SP, 1, TypedValue.COMPLEX_UNIT_SP);
            item.valueView = value;
            if (!item.value.isEmpty()) addView(value, room(value, item.value));
            if (opens) {
                chevron = icon(R.drawable.ic_chevron, 16);
                chevron.setScaleX(Dir.rtl() ? 1f : -1f);
                LayoutParams clp = new LayoutParams(dp(16), dp(16));
                clp.setMarginStart(dp(8));
                addView(chevron, clp);
            }
        }

        private void buildCheck() {
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), 0, dp(12), 0);
            mark = icon(R.drawable.ic_check, 16);
            addView(mark, new LayoutParams(dp(24), dp(24)));
            glyph = icon(item.icon, 24);
            LayoutParams glp = new LayoutParams(dp(24), dp(24));
            glp.setMarginStart(dp(12));
            addView(glyph, glp);
            name = text(item.name, 16, TEXT, "sans-serif-medium");
            fits(name);
            name.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);
            LayoutParams nlp = new LayoutParams(0, -1, 1f);
            nlp.setMarginStart(dp(12));
            addView(name, nlp);
            chevron2 = icon(R.drawable.ic_chevron, 16);   // the two arrows shown on the focused row, in the order of the keys: «˄» (Right in Arabic) then «˅»
            chevron = icon(R.drawable.ic_chevron, 16);
            addView(chevron2, new LayoutParams(dp(16), dp(16)));
            LayoutParams clp = new LayoutParams(dp(16), dp(16));
            clp.setMarginStart(dp(8));
            addView(chevron, clp);
        }

        private void buildBack() {
            setGravity(Gravity.CENTER);
            glyph = icon(R.drawable.ic_chevron, 16);
            glyph.setRotation(Dir.rtl() ? 180f : 0f);   // «<» is back in English, «>» in Arabic
            addView(glyph, new LayoutParams(dp(16), dp(16)));
        }

        private ImageView icon(int res, int size) {
            ImageView v = new ImageView(act);
            v.setImageDrawable(act.getDrawable(res).mutate());
            return v;
        }

        @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect previouslyFocusedRect) {
            super.onFocusChanged(gained, direction, previouslyFocusedRect);
            if (gained && item != null) lastKey = item.key;
            paint(true);
        }

        /** the colours of the state, the fill coming in over FOCUS_MS (ease-out) when the focus changed */
        void paint(boolean animate) {
            boolean f = hasFocus();
            int target = f ? FOCUSED : kind == TOGGLE ? TILE : kind == PRIMARY ? ACCENT : 0;
            int ink = f ? ON : TEXT;
            GradientDrawable shape = kind == TOGGLE ? circle : fill;
            if (anim != null) anim.cancel();
            if (animate) {
                anim = ValueAnimator.ofArgb(shown, target);
                anim.setDuration(FOCUS_MS);
                anim.setInterpolator(Motion.ease());
                anim.addUpdateListener(a -> shape.setColor((Integer) a.getAnimatedValue()));
                anim.start();
            } else shape.setColor(target);
            shown = target;
            if (RING != 0) shape.setStroke(f ? dp(3) : kind == TOGGLE ? Math.max(1, dp(1)) : 0, f ? RING : LINE);   // «رملي»: a calm focus, a green line round a soft fill
            else if (kind == TOGGLE && !f) shape.setStroke(Math.max(1, dp(1)), SleepTimer.minutesLeft(act) > 0 && item.key.equals("sleep") ? ACCENT : LINE);
            else shape.setStroke(0, 0);
            if (name != null) name.setTextColor(kind == TOGGLE ? TEXT : ink);
            if (value != null) value.setTextColor(f ? ON_SUB : SUB);
            if (glyph != null) glyph.getDrawable().setTint(ink);
            if (chevron != null) {
                chevron.getDrawable().setTint(f ? ON_SUB : SUB);
                if (kind == CHECK) {   // the focused row shows its two arrows (a toggle does not move)
                    int vis = f && !item.toggle() ? View.VISIBLE : View.INVISIBLE;
                    chevron2.setVisibility(vis);
                    chevron.setVisibility(vis);
                    chevron2.getDrawable().setTint(f ? ON_SUB : SUB);
                    chevron2.setRotation(90f);    // «<» turned a quarter clockwise points up: the first arrow, the key that moves the row up
                    chevron.setRotation(-90f);    // …counter-clockwise, down
                }
            }
            if (own != null) own.setTextColor(kind == PRIMARY || f ? ON : labelInk);
            if (mark != null) {   // the tick: a box in the row's colours, the check inside it when ticked
                mark.setBackground(box(f));
                mark.getDrawable().setTint(ticked ? (f ? FOCUSED : PANEL) : 0);
                mark.setImageAlpha(ticked ? 255 : 0);
                mark.setPadding(dp(3), dp(3), dp(3), dp(3));
            }
        }

        private GradientDrawable box(boolean f) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(6));
            g.setColor(ticked ? (f ? ON : ACCENT) : 0);
            g.setStroke(Math.max(1, dp(2)), ticked ? (f ? ON : ACCENT) : (f ? ON_SUB : SUB));
            return g;
        }
    }

    // ---------------------------------------------------------------- what the tiles say

    private String sleepLine() {
        int left = SleepTimer.minutesLeft(act);
        return Digits.of(left > 0 ? S.t("يعمل: باقي %s د", left) : S.t("١٥ إلى ٩٠ دقيقة"));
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
            t.setValue(S.t("أُلغي، اضغط اختيار للبدء"));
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

    private int dp(float v) { return Math.round(v * density); }
}
