package sa.urtv.home;

import android.content.Context;
import android.content.pm.ProviderInfo;
import android.os.Bundle;

/**
 * 4.4 beta 4 (review F88, security): every call into the add-on's provider goes through here. The authority {@link ExtrasWords#EXTRAS_AUTHORITY} carries no permission on the
 * home's side, so ANY installed app could declare it, answer «available» and receive the pairing code the person types on the TV and the shell commands the setup sends.
 * The add-on checks its caller (ExtrasCallProvider, SignDigest.callerIs); this checks the other way: the app that owns the authority must be «sa.urtv.extras» and signed
 * with the certificate this home is signed with, else the call is not made (null: «no add-on»).
 */
public final class ExtrasTrust {
    private ExtrasTrust() { }

    /** the rule alone (no Android): the owner of the authority is the add-on's package, with a certificate, and it is OURS */
    public static boolean trusted(String providerPackage, String providerDigest, String ownDigest) {
        return ExtrasWords.PACKAGE.equals(providerPackage) && providerDigest != null && !providerDigest.isEmpty() && providerDigest.equals(ownDigest);
    }

    /** the rule alone: an app with the add-on's name is there and is not signed as this home is; several signers or none that can be read count as somebody else's */
    public static boolean foreign(boolean installed, String theirDigest, String ownDigest) { return installed && ownDigest != null && !ownDigest.equals(theirDigest); }

    /** the app that answers the add-on's authority now is the add-on, signed as this home is */
    public static boolean ok(Context c) {
        try {
            ProviderInfo pi = c.getPackageManager().resolveContentProvider(ExtrasWords.EXTRAS_AUTHORITY, 0);
            String pkg = pi == null ? null : pi.packageName;
            return trusted(pkg, pkg == null ? null : SignDigest.of(c, pkg), SignDigest.of(c, c.getPackageName()));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** an app with the add-on's name is on the TV and somebody else signed it (also when it is turned off): it is never offered to the person nor woken */
    public static boolean foreign(Context c) { return foreign(installed(c), SignDigest.of(c, ExtrasWords.PACKAGE), SignDigest.of(c, c.getPackageName())); }

    /** the add-on on the TV is ours for certain: only then is its service written into the TV's list (A11yHeal, UpdateCarry) */
    public static boolean ours(Context c) { return trusted(ExtrasWords.PACKAGE, SignDigest.of(c, ExtrasWords.PACKAGE), SignDigest.of(c, c.getPackageName())); }

    private static boolean installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(ExtrasWords.PACKAGE, 0) != null; } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** one call into the add-on's provider, only when its owner is trusted; null when it is not installed, not trusted, or does not answer */
    public static Bundle call(Context c, String method, String arg, Bundle extras) {
        try {
            if (!ok(c)) return null;
            // R-748: an unstable client: with the plain call Android ends OUR process too when the add-on's dies in the middle of it
            android.content.ContentProviderClient p = c.getContentResolver().acquireUnstableContentProviderClient(ExtrasWords.EXTRAS_AUTHORITY);
            if (p == null) return null;   // not installed (unknown authority)
            try { return p.call(method, arg, extras); } finally { p.release(); }
        } catch (RuntimeException | android.os.RemoteException e) {
            return null;   // the add-on refused, or it ended meanwhile
        }
    }
}
