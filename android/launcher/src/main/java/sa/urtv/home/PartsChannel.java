package sa.urtv.home;

import android.content.Context;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateChannel;
import sa.urtv.home.phone.UpdateRules;

/**
 * R-1734: urtv.tv/apkbeta brings only the home. A screensaver or an add-on that is put on the TV after it comes from the same release as the home, not always from the official one:
 * a beta's home beside the official screensaver is half a version. The rule is UpdateRules.partsFrom. Reads two small files: never on the UI thread.
 */
public final class PartsChannel {
    private PartsChannel() { }

    /** "latest", "beta" or "next" */
    public static String of(Context c) {
        String word = UpdateChannel.read(c);
        if ("next".equals(word)) return word;
        return UpdateRules.partsFrom(word, PhoneUpdater.installedCode(c, c.getPackageName()), UpdateNotice.newestAt(UpdateRules.baseFor("latest")), UpdateNotice.newestAt(UpdateRules.baseFor("beta")));
    }
}
