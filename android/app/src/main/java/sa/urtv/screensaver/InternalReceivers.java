package sa.urtv.screensaver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * A receiver for a broadcast this app sends to itself (its own action, always with setPackage). From Android 13 a receiver registered at run time
 * says whether other apps may reach it, and an app targeting 34 that does not gets a SecurityException when it registers: these are NOT_EXPORTED.
 * (The system's own broadcasts, the minute tick and the packages, need no flag.)
 *
 * <p>R-784: Android 12 and older have no such flag, and a plain registration there is open to every app on the TV (one could hand the install pages a
 * screen of ours to open, past the family PIN). There the sender must hold {@link #INTERNAL}: a signature permission that this app alone declares and
 * holds, so our own messages arrive, and the answers of Android's installer and alarms, which it sends in our name. Not LOOK: both apps declare that one,
 * and Android takes it from the home when the screensaver app is removed.
 */
final class InternalReceivers {
    private InternalReceivers() { }

    static final String INTERNAL = "sa.urtv.screensaver.INTERNAL";

    static void register(Context c, BroadcastReceiver r, IntentFilter f) {
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        else if (c.getPackageManager().checkPermission(INTERNAL, c.getPackageName()) == PackageManager.PERMISSION_GRANTED) c.registerReceiver(r, f, INTERNAL, null);
        else c.registerReceiver(r, f);   // not held: no app can bring this about (Android gives it at the install); our own messages matter more than the door then
    }

    /** Step 41: an action our home app sends (UpdateCover's close): reachable from other apps on API 33+, but only from a holder of the signature permission. */
    static void registerFromHome(Context c, BroadcastReceiver r, IntentFilter f, String signaturePermission) {
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, f, signaturePermission, null, Context.RECEIVER_EXPORTED);
        else c.registerReceiver(r, f, signaturePermission, null);
    }
}
