package sa.urtv.home;

import android.app.Activity;

/**
 * «إعداد تلفزيوني» can turn off apps and switch the home screen, and it is in the TV's own apps list, where a child can open it: with a family PIN
 * set, its buttons ask for the PIN first (whatever «قفل الإعدادات» says). Public only so the setup package can reach the package-private Parental.
 */
public final class SetupGate {
    private SetupGate() { }

    public static void guard(Activity a, Runnable allowed, Runnable cancelled) {
        if (Parental.pin(a).isSet()) Parental.confirm(a, Parental.adhanFirst(a), S.t("إعداد تلفزيوني"), allowed, cancelled);
        else allowed.run();
    }

    /** R-1938: the TV's own settings from the setup's page: behind their lock, as every other way there */
    public static void tvSettings(Activity a, Runnable allowed, Runnable cancelled) {
        android.content.ComponentName app = new android.content.Intent(android.provider.Settings.ACTION_SETTINGS).resolveActivity(a.getPackageManager());
        Parental.guard(a, Parental.adhanFirst(a), S.t("إعدادات التلفزيون"), ParentalPolicy.targets(ParentalPolicy.PILL_TV_SETTINGS, app == null ? null : app.getPackageName()), allowed, cancelled);
    }
}
