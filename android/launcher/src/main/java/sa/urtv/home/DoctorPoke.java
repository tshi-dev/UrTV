package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

/**
 * 4.4: the Doctor («فحص تلفزيونك», sa.urtv.doctor) does its after-restart check from its own BOOT_COMPLETED, which TCL's boot manager holds back. Our
 * home is started at boot, so once, a little after it is up, it nudges the Doctor: a provider call (content://sa.urtv.doctor.after, «after_boot»), or when
 * the Doctor has no such provider, its AfterBoot receiver by name. Only when the Doctor is installed (a getPackageInfo), never on the main thread (a call
 * to another app can wait for it to start, and on a weak box that froze the remote: the Percee case; BootRecheck.look runs this on its own thread),
 * and never anything the person sees. Repeats are harmless: the Doctor asks once per boot itself. The Doctor's package is also in the manifest's queries.
 */
final class DoctorPoke {
    private DoctorPoke() { }

    static final String PKG = "sa.urtv.doctor", AUTHORITY = "content://sa.urtv.doctor.after", METHOD = "after_boot",
            ACTION = "sa.urtv.doctor.AFTER_BOOT", RECEIVER = "sa.urtv.doctor.AfterBoot", TAG = "UrTVDoctorPoke";

    private static final java.util.concurrent.atomic.AtomicBoolean ASKED = new java.util.concurrent.atomic.AtomicBoolean();

    /** nudge the Doctor once per process (the boot looks come twice: the first one asks); true when a nudge was sent. Off the main thread only (it does nothing on it). */
    static boolean afterBoot(Context c) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return false;
        if (!ASKED.compareAndSet(false, true)) return false;
        try {
            c.getPackageManager().getPackageInfo(PKG, 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) {
            return false;   // no Doctor on this TV: nothing is called
        }
        try {
            c.getContentResolver().call(Uri.parse(AUTHORITY), METHOD, null, null);
            Log.i(TAG, "after boot: the Doctor asked");
            return true;
        } catch (RuntimeException e) {
            try {
                c.sendBroadcast(new Intent(ACTION).setClassName(PKG, RECEIVER).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES));
                Log.i(TAG, "after boot: the Doctor's receiver asked");
                return true;
            } catch (RuntimeException ignored) {
                return false;
            }
        }
    }
}
