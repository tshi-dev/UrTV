package sa.urtv.home;

import android.content.Context;

/** «وضع الضيوف» for the parts of this app outside its package: the provider the screensaver app asks (read only) and the phone's page, which is told on or off and whether there is a Wi-Fi, never which */
public final class GuestsNow {
    private GuestsNow() { }

    public static boolean on(Context c) { return Guests.on(c); }

    public static boolean pinSet(Context c) { return Parental.state(c).pinSet; }

    /** 4.4: a guest's phone may show its own photos now, and nothing else (ShowRule) */
    public static boolean photos(Context c) { return Guests.on(c) && Guests.photos(c); }

    public static boolean wifi(Context c) { return GuestsWifi.has(c); }

    /** from the phone: "ok" when it is kept, else what is wrong as a fixed word its page explains (no_name, long_name, short_password, long_password, odd_password) */
    public static String saveWifi(Context c, String name, String password, boolean open, boolean hidden) { return GuestsWifi.save(c, name, password, open, hidden).name().toLowerCase(java.util.Locale.ROOT); }

    public static void clearWifi(Context c) { GuestsWifi.clear(c); }
}
