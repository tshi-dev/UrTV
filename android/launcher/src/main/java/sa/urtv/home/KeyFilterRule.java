package sa.urtv.home;

/**
 * 4.4: the ONE answer to «may the add-on ask Android for this TV's remote keys (an accessibility key filter)?». Every path that could turn the filter on, or
 * act on a key it brought, asks {@link #may} (through KeyButton), and the filter's own switch asks {@link #tv} once more before it is set. A filter puts every key
 * of the remote through our process: on cheap boxes it froze the remote (a Percee on Android 8.0, R-281), and on Xiaomi's Android 11 a mouse with a filter on
 * locks the input service. So it is never on, for anything, on a TV that is not on the list: no teaching, no taught button, no Settings key, no Home catch.
 *
 * The list is RemoteButtons' (the brands and models whose remote was read) and the Xiaomi Google TVs of RemoteButtons.XIAOMI_GTV_HOME_CATCH (each from a report
 * of that TV). A later state of the remote's safety («the trial passed», «failed») belongs in {@link #tv}: nothing else decides.
 *
 * Whether a path WANTS the filter now is its own rule (SettingsKey, KeyApps, TaughtKeys: the weak TV's limits are there). The same file is in the add-on. No
 * Android in here: tests/KeyFilterRuleRun.java.
 */
final class KeyFilterRule {
    private KeyFilterRule() { }

    /** what the filter is for: the remote's Settings key over other apps; the Home key's catch; a button of the table; a Xiaomi Google TV's own buttons; a taught button, or teaching one */
    static final int SETTINGS_KEY = 0, HOME_CATCH = 1, APP_BUTTON = 2, XIAOMI_GTV_BUTTON = 3, TAUGHT = 4;

    /** a filter may be on at all here: a TV on the list, Android 9 or newer, never a Xiaomi on Android 11 */
    static boolean tv(int tv, String manufacturer, String brand, String model, int sdk) {
        if (sdk < SettingsKey.MIN_FILTER_SDK) return false;
        if (sdk == 30 && xiaomi(tv, manufacturer, brand)) return false;
        return tv != RemoteButtons.NONE || xiaomi(tv, manufacturer, brand) && RemoteButtons.homeCatchListed(model);
    }

    static boolean may(int use, int tv, String manufacturer, String brand, String model, int sdk) {
        if (!tv(tv, manufacturer, brand, model, sdk)) return false;
        switch (use) {
            case SETTINGS_KEY: return true;
            case HOME_CATCH: return RemoteButtons.homeCatchSafe(tv, model);
            case APP_BUTTON: return RemoteButtons.filterSafe(tv, sdk);   // not TCL's Android 11 (the volume doubles), not a Xiaomi (R-310)
            case XIAOMI_GTV_BUTTON: return RemoteButtons.xiaomiGtv(tv, model);
            case TAUGHT: return RemoteButtons.filterSafe(tv, sdk) && !xiaomi(tv, manufacturer, brand);
            default: return false;
        }
    }

    /**
     * 4.4: a filter that may be on for this TV, right now. Never with the screen off, nor before the wake is over (TCL boards tc8000 and ay30a2 could not wake with one: other
     * launchers' reports); never with a mouse or a gamepad connected (it can lock the input service: Xiaomi's Android 11, FFalcon T966D5; no TV was tested with both); never where the TV's
     * firmware runs the remote's buttons itself (CVTE boards: the Android service HOTKEYSERVICE answers).
     */
    static boolean now(boolean awake, boolean pointer, boolean firmwareKeys) { return awake && !pointer && !firmwareKeys; }

    /** the TVs where a filter with a mouse is known to lock the input: there every device that can point counts, the remote's own too */
    static boolean pointerStrict(int tv, String manufacturer, String brand, String... names) {
        if (xiaomi(tv, manufacturer, brand)) return true;
        for (String n : names) if (n != null && n.toLowerCase(java.util.Locale.ROOT).contains("t966d5")) return true;
        return false;
    }

    /**
     * An input device that counts as a mouse or a gamepad. {@code points}: Android names it a mouse, a touchpad, a gamepad or a joystick. A virtual one (the phone's remote) and a
     * remote that also points (it has the OK key) do not count, nor does one built into the TV ({@code builtIn}, R-1491: TCL's boards always name a "gIrTouch_Mouse" that nobody
     * connected, and the filter never came on there); on the strict TVs only the virtual ones are left out.
     */
    static boolean pointer(boolean points, boolean virtual, boolean okKey, boolean builtIn, boolean strict) { return points && !virtual && (strict || !okKey && !builtIn); }

    /**
     * This input device is a part of the TV. Android says so from 10 on ({@code external}). Android 9 does not, and there TCL's own pointer is known by its name alone (R-1525): any
     * other device, or another maker's TV, counts as connected.
     */
    static boolean builtIn(int tv, int sdk, boolean external, String name) { return sdk >= 29 ? !external : tv == RemoteButtons.TCL && "gIrTouch_Mouse".equals(name); }

    /** made by Xiaomi, whatever the model (RemoteButtons.xiaomi knows only the ones whose remote was read) */
    static boolean xiaomi(int tv, String manufacturer, String brand) {
        return RemoteButtons.xiaomi(tv) || "Xiaomi".equalsIgnoreCase(manufacturer) || "Xiaomi".equalsIgnoreCase(brand) || "Redmi".equalsIgnoreCase(brand);
    }
}
