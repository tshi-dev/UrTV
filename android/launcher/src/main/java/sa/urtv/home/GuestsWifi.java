package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import sa.urtv.home.phone.QrCode;

/**
 * The guests' Wi-Fi, typed once and kept on this TV only, in a private file of its own. It is in no backup, copy, move, report or log (BackupRule, SettingsCopyRule, MoveExportRule
 * and DiagReport take named files, never this one) and in no answer of the phone's page, which is told only whether there is one. tests/guests_test.py holds each of these.
 */
final class GuestsWifi {
    private GuestsWifi() { }

    static final String PREFS = "guests_wifi";

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static String name(Context c) { return prefs(c).getString("name", ""); }
    static String password(Context c) { return prefs(c).getString("password", ""); }
    static boolean open(Context c) { return prefs(c).getBoolean("open", false); }
    static boolean hidden(Context c) { return prefs(c).getBoolean("unseen", false); }

    static boolean has(Context c) { return WifiQr.check(name(c), password(c), open(c)) == WifiQr.Check.OK; }

    /** kept only when it is a network a phone can join; the answer says what is wrong else (nothing is changed then) */
    static WifiQr.Check save(Context c, String name, String password, boolean open, boolean hidden) {
        String n = name == null ? "" : name.trim(), p = WifiQr.password(password);
        WifiQr.Check k = WifiQr.check(n, p, open);
        if (open && WifiQr.check(n, p, false) != WifiQr.Check.OK) p = "";   // an open network keeps the password it had (the code does not say it): the switch pressed by mistake is pressed again, and nothing is typed anew
        if (k == WifiQr.Check.OK) prefs(c).edit().putString("name", n).putString("password", p).putBoolean("open", open).putBoolean("unseen", hidden).apply();
        return k;
    }

    static void clear(Context c) { prefs(c).edit().clear().apply(); }

    /** the code a phone's camera reads; null when nothing is kept */
    static QrCode code(Context c) { return WifiQr.code(name(c), password(c), open(c), hidden(c)); }

    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    /** what is wrong, in words */
    static String say(WifiQr.Check k) {
        switch (k) {
            case NO_NAME: return S.t("اكتب اسم الشبكة");
            case LONG_NAME: return S.t("اسم الشبكة أطول من المسموح");
            case SHORT_PASSWORD: return S.t("الرقم السري %s خانات أو أكثر", Digits.of("8"));
            case LONG_PASSWORD: return S.t("الرقم السري أطول من المسموح");
            case ODD_PASSWORD: return S.t("اكتب الرقم السري بالإنجليزي، مو بالعربي");
            default: return "";
        }
    }
}
