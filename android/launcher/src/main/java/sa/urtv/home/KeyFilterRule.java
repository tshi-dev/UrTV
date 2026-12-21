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

    /** made by Xiaomi, whatever the model (RemoteButtons.xiaomi knows only the ones whose remote was read) */
    static boolean xiaomi(int tv, String manufacturer, String brand) {
        return RemoteButtons.xiaomi(tv) || "Xiaomi".equalsIgnoreCase(manufacturer) || "Xiaomi".equalsIgnoreCase(brand) || "Redmi".equalsIgnoreCase(brand);
    }
}
