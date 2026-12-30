package sa.urtv.home.phone;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/**
 * Which release «تحديث تلفزيوني» reads: "latest", "beta" («النسخ التجريبية» is on) or "next", the test build. The screensaver keeps the
 * word (`optimize/saver.sh updatechannel`, no screen shows it) and tells it through its ConfigProvider (same key); an older screensaver, or
 * any answer but "next", is the latest.
 */
public final class UpdateChannel {
    private UpdateChannel() { }

    /** «النسخ التجريبية» is on: reports and the beta notes of the home are for this channel only. Asks the screensaver: never on the UI thread (cached()) */
    public static boolean beta(Context c) { return "beta".equals(read(c)); }

    /**
     * 4.3.3 hotfix (a TCL report: «الريموت يعلق» since 4.3.3): the last channel read, with no question to the screensaver. The home's minute tick and
     * its return to the front asked read() on the UI thread, a cross-process query that starts the screensaver's process again when the TV killed it
     * (the reason the tick's own read moved off the UI thread, P3): on a TCL that held the remote for seconds. ConfigSnapshot, read off the UI thread,
     * keeps the word here; "latest" until the first read.
     */
    public static String cached() {
        String k = known;
        return k == null || "latest".equals(k) ? linked ? "beta" : "latest" : k;
    }

    private static volatile String known;
    private static volatile boolean linked;   // R-1734: UpdateSource.linked of the last look
    private static volatile int official;     // the official release's build as last read (0: not yet)
    private static volatile java.util.Set<String> out = java.util.Collections.emptySet();   // UpdateSource.out

    /**
     * R-1734, R-1800: one look at the releases: the switch as it stands ({@code word}), or the beta's release while the home came alone by its link (urtv.tv/apkbeta) and the rest is
     * still behind. The look before this one decides nothing: once the official release has them, or all are of one build, the person's word counts at once. Off the UI thread.
     */
    public static UpdateSource look(Context c, String word, UpdateSource.Read read) {
        settle(c);
        UpdateSource s = UpdateSource.choose(word, code(c, UpdateOrder.LAUNCHER), code(c, UpdateOrder.SAVER), code(c, UpdateOrder.EXTRAS), code(c, UpdateOrder.RESCUE), official, out, PhoneUpdater.betaDeclined(c), read);
        official = s.official;
        out = s.out;
        linked = s.linked;
        return s;
    }

    /** ConfigSnapshot's background read, and before each look: the apps may be of one build by now; and a «لاحقاً» is over once its build is on the TV (R-1801) */
    public static void settle(Context c) {
        PhoneUpdater.declineOver(c);
        if (linked) linked = UpdateSource.alive(code(c, UpdateOrder.LAUNCHER), code(c, UpdateOrder.SAVER), code(c, UpdateOrder.EXTRAS), code(c, UpdateOrder.RESCUE), official, out);
    }

    /** the switch's own word as last read, whatever the link says */
    static String word() { return known == null ? "latest" : known; }

    /** the same, asked now */
    static String wordNow(Context c) {
        String v = ask(c);
        remember(v);
        return word();
    }

    /** one look for the home's notice: the word as last read */
    public static UpdateSource look(Context c, UpdateSource.Read read) { return look(c, word(), read); }

    private static long code(Context c, String pkg) { return PhoneUpdater.installedCode(c, pkg); }

    /** what the screensaver said (ConfigSnapshot's background read, or read()) */
    public static void remember(String v) { known = "next".equals(v) || "beta".equals(v) ? v : "latest"; }

    public static String read(Context c) {
        wordNow(c);
        settle(c);
        return cached();
    }

    private static String ask(Context c) {
        try (Cursor cur = !sa.urtv.home.PhoneApps.saverIsOurs(c) ? null : c.getContentResolver().query(Uri.parse("content://sa.urtv.screensaver.config"), null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex("update_channel");
                if (i >= 0) {
                    String v = cur.getString(i);
                    if ("next".equals(v) || "beta".equals(v)) return v;
                }
            }
        } catch (RuntimeException ignored) {
            // the screensaver is missing or signed with another key: the latest
        }
        return "latest";
    }
}
