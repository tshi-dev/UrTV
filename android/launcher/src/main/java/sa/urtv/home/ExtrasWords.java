package sa.urtv.home;

/**
 * 4.3.3 «إضافات تلفزيونك» (UrTV Extras, the add-on sa.urtv.extras): the names both apps use to talk to each other, in one place (this file is compiled
 * into both, android/extras/build.gradle). The home calls the add-on's provider ({@link #EXTRAS_AUTHORITY}: what the service does: type, press a key,
 * turn the screen off, Home), the add-on calls the home's ({@link #HOME_AUTHORITY}: what only the home knows: the family lock, its own key path). Both
 * providers ask for {@link #PERMISSION}, a signature permission: only an app signed with our key can call either. No Android in here.
 */
public final class ExtrasWords {
    private ExtrasWords() { }

    public static final String PACKAGE = "sa.urtv.extras";
    /** the add-on's accessibility service, as the TV's list (enabled_accessibility_services) writes it */
    public static final String SERVICE = "sa.urtv.extras/sa.urtv.home.ExtrasA11yService";
    /** its name in Android's settings (android/extras strings.xml, service_label) */
    public static final String LABEL = "إضافات تلفزيونك";
    /** `dumpsys accessibility`'s «Bound services» line has the add-on: plain Android writes a service there by its label only, some makers by its component */
    public static boolean bound(String line) { return line != null && line.contains("Bound services:") && (line.contains(PACKAGE + "/") || line.contains("label=" + LABEL)); }
    public static final String EXTRAS_AUTHORITY = "sa.urtv.extras.bridge", HOME_AUTHORITY = "sa.urtv.home.extras";
    public static final String PERMISSION = "sa.urtv.permission.EXTRAS";
    /** the release file (the same release as the home and the screensaver) */
    public static final String URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-extras.apk";
    /**
     * The add-on's file at the TV's own update channel, the same rule as the updater (UpdateRules.baseFor): stable = apk-latest, «النسخ التجريبية» = apk-beta,
     * the test channel = apk-next. A beta TV took the add-on from apk-latest, which holds no add-on file before 4.4 (user report 837: a 404 for every beta tester).
     */
    public static String urlFor(String channel) {
        String tag = "next".equals(channel) ? "apk-next" : "beta".equals(channel) ? "apk-beta" : "apk-latest";   // UpdateRules.baseFor's three (kept equal by tests/extras_test.py); no dependency: other builds and tests compile this file alone
        return "https://github.com/tshi-dev/UrTV/releases/download/" + tag + "/urtv-extras.apk";
    }

    // the add-on's calls (the home asks)
    public static final String STATUS = "status", TYPE = "type", PRESS = "press", SLEEP = "sleep", GO_HOME = "go_home", WATCH = "watch", POWER_MENU = "power_menu";
    /** 4.5 «وقت المشاهدة»: opens its sheet over the app in front (RESULT: it did); an older add-on answers nothing */
    public static final String WATCH_TIME = "watch_time";
    /** «أزرار الريموت»: both ways. The home tells the add-on the owner's choices when they change ("youtube=PKG,netflix=,…", KeyApps.line); the add-on asks the home for them when it starts */
    public static final String KEY_APPS = "key_apps";
    /**
     * 4.4 «علّم زر» and the PIN over any way in, beside KEY_APPS' line and never in it (an app that does not know them reads the line as before): TAUGHT, the buttons
     * the person taught (TaughtKeys.line), and LOCKS, the apps the family PIN locks ("" with no PIN: PinWatch is off). In the extras of the home's KEY_APPS call, and
     * in the home's answer to the add-on's.
     */
    public static final String TAUGHT = "taught", LOCKS = "locks";
    /** the taught buttons whole; TAUGHT then holds what an older add-on may have (TaughtKeys.forOlder), and an add-on that knows this one reads it first */
    public static final String TAUGHT_ALL = "taught_all";
    /** beside them, both ways: when the home read them (elapsedRealtimeNanos, 0 from an older home). The add-on keeps the newest only (TaughtKeys.Newest) */
    public static final String READ_AT = "read_at";
    /** the add-on saw the screen go off, or a locked app installed again: what the PIN opened is closed (Parental.SESSION) */
    public static final String SESSION_END = "session_end";
    /**
     * TEACH (arg "on" or "off"): the add-on listens for the next press for a few seconds; RESULT TEACH_ON, or TEACH_NOT (never a key filter on this TV, or the person's
     * switch is off). It hands the button to the home with TAUGHT_KEY (CODE, SCAN). STATUS answers KEYS_OVER: a taught button works over other apps on this TV.
     */
    public static final String TEACH = "teach", TEACH_ON = "on", TEACH_NOT = "not", TAUGHT_KEY = "taught_key", KEYS_OVER = "keys_over";
    /** R-630, in STATUS: it could work over other apps on this TV, but not now (a mouse or a gamepad is connected, our home may not have the keys yet); an older add-on says nothing */
    public static final String KEYS_LATER = "keys_later";
    /** a taught button pressed while our home is in front (CODE, SCAN): RESULT true when the home took it */
    public static final String TAUGHT_PRESS = "taught_press";
    /** the add-on opens the home with this extra (TaughtKeys' «@» targets) for a taught button that opens one of our screens */
    public static final String EXTRA_KEY_TARGET = "sa.urtv.home.KEY_TARGET";
    /**
     * 4.4 beta 2 (the owner's Google TV: Google TV's home stays on, and Android's HOME resolver names it the default even while our home holds the HOME
     * role): the add-on asks the home whether it holds the role; RESULT is ROLE_OURS, ROLE_NOT or ROLE_UNKNOWN (no role before Android 10, or no answer)
     */
    /**
     * beta 2 (the owner's TV, build 574: home, screensaver and add-on installed over the last build with adb; the FIRST Home opened the stock home): the add-on's own update
     * unbinds its accessibility service and this TV binds it again only when the home heals it at the home's start. The add-on, at its MY_PACKAGE_REPLACED, asks the
     * home to heal it now (A11yHeal, after its settle, on a thread); answers at once.
     */
    public static final String HEAL = "heal";
    /** R-711: is a page of our home's app the resumed one now? A window of the TV's own home over it is then no page, but something the person opened */
    public static final String HOME_FRONT = "home_front";
    public static final String HOME_ROLE = "home_role", ROLE_OURS = "ours", ROLE_NOT = "not", ROLE_UNKNOWN = "unknown";
    /**
     * 4.4 beta 3, wireless debugging (the libraries live in the add-on only; the home's setup asks through these). PAIR_ARM / PAIR_DISARM / PAIR_RETRY: the TV's factory
     * page; PAIR_CODE (arg: the six digits, never logged): the phone page through the home, RESULT "ok", "not_armed", "busy" or "bad_code"; PAIR_STATUS: STATE, WHY,
     * PAIRED, AVAILABLE; PAIR_OPEN: RESULT the connection's handle, or ERROR ("old_android", "not_paired", "no_port", "refused", "busy"); PAIR_RUN (extras PAIR_ID, COMMAND):
     * RESULT the output with its URTV_RC marker; PAIR_EXEC (PAIR_ID, COMMAND, URI of the home's one-time file, SIZE): RESULT what the TV printed; PAIR_CLOSE (PAIR_ID);
     * PAIR_FORGET. A failed run, exec or open answers ERROR, never an empty RESULT.
     */
    public static final String PAIR_ARM = "pair_arm", PAIR_DISARM = "pair_disarm", PAIR_RETRY = "pair_retry", PAIR_CODE = "pair_code", PAIR_STATUS = "pair_status",
            PAIR_OPEN = "pair_open", PAIR_RUN = "pair_run", PAIR_EXEC = "pair_exec", PAIR_CLOSE = "pair_close", PAIR_FORGET = "pair_forget";
    /** PAIR_RUN: when the home asked (elapsedRealtime, 0: an older home); a command older than PAIR_LATE_MS is refused, the home has given up on it and may have undone it */
    public static final String PAIR_AT = "pair_at";
    public static final long PAIR_LATE_MS = 130_000;
    public static boolean pairLate(long at, long now) { return at > 0 && now - at >= PAIR_LATE_MS; }
    public static final String PAIR_ID = "pair_id", COMMAND = "command", URI = "uri", SIZE = "size", STATE = "state", WHY = "why", PAIRED = "paired", AVAILABLE = "available",
            ERROR = "error";
    /** 4.4: the home's word that its state changed (HomeTrust); the add-on then asks TRUST_AUTHORITY for {@link #TRUST}: TAKE (the watch, the catch), FILTER (the key filter) */
    public static final String TRUST = "trust", TRUST_AUTHORITY = "sa.urtv.home.trust", TAKE = "take", FILTER = "filter";

    /** 4.4: WATCH's other two arguments: the person's chosen home is ours (the setup confirmed it) or not any more («تراجع»); WANTED is also the bundle's key */
    public static final String WANTED = "wanted", UNWANTED = "unwanted";
    /** R-629, WATCH's argument: the person opens the TV's own home from our crash page; the watch lets it be, once (an older add-on ignores it) */
    public static final String ASIDE = "aside";
    /** 4.4 (step 88, R3; on by default on a Google TV from build 413): the add-on catches the remote's Home key itself and opens our home; WATCH's arguments, HOME_KEY the bundle's key */
    public static final String HOME_KEY_ON = "homekey_on", HOME_KEY_OFF = "homekey_off", HOME_KEY = "home_key";
    /** 4.4 (R-408): «فلتر أزرار الريموت» (on by default): off, the add-on never asks Android for the remote's keys (a key remapper the person uses gets them all); WATCH's arguments, KEY_FILTER the bundle's key */
    public static final String KEY_FILTER_ON = "keyfilter_on", KEY_FILTER_OFF = "keyfilter_off", KEY_FILTER = "key_filter";
    /**
     * 4.4 the over-other-apps notice lives in the add-on (SYSTEM_ALERT_WINDOW is held by it, not by the home: Play Protect): NOTICE draws it (the bundle's
     * HEAD, LINE, SUB, C1, C2, RTL; answer RESULT true when it was added to the screen), and STATUS also answers CAN_DRAW (the TV lets the add-on draw over apps).
     */
    public static final String NOTICE = "notice", CAN_DRAW = "can_draw", HEAD = "head", LINE = "line", SUB = "sub", C1 = "c1", C2 = "c2", RTL = "rtl";
    /** beside them: a small moon stands before the words («وقت المشاهدة»); an older add-on shows the words alone */
    public static final String MOON = "moon";
    // the home's calls (the add-on asks)
    public static final String TYPE_CHECK = "type_check", SETTINGS_PIN = "settings_pin", KEY = "key", LEDGER = "ledger";
    /** «أزرار الريموت» over another app: the family lock's answer for the app a button opens (NEEDS_PIN, HIDDEN) */
    public static final String KEY_APP_CHECK = "key_app_check";
    /** the add-on opens the home with this extra (the package) when that app is behind the PIN: the home asks it, then opens the app */
    public static final String EXTRA_KEY_APP = "sa.urtv.home.KEY_APP";
    /** 4.4 «إنقاذ تلفزيونك» (UrTV Rescue): its package and release file */
    public static final String RESCUE_PACKAGE = "sa.urtv.rescue", RESCUE_URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-rescue.apk";
    // the bundle's keys
    public static final String RESULT = "result", ON = "on", APPEND = "append", SEARCH = "search", NEEDS_PIN = "needs_pin", HIDDEN = "hidden", SYSTEM_SCREEN = "system_screen",
        CODE = "code", ACTION = "action", REPEAT = "repeat", DOWN_TIME = "down_time", EVENT_TIME = "event_time", SCAN = "scan", META = "meta", SOURCE = "source", DEVICE = "device";

    /** the words typing answers with (the phone page knows them): the same as before 4.3.3, when the home held the service */
    public static final String TYPED = "typed_other", TYPED_NO_SEARCH = "typed_other_nosearch", OFF = "service_off", LOCKED = "locked", REFUSED = "refused",
        NO_FIELD = "no_field", PASSWORD = "password_field", FAILED = "failed", SEARCHED = "searched";
}
