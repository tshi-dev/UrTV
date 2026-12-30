package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateOrder;

/**
 * R-1552: half an update is not a new release. While our apps are of different builds and the release can bring the rest, the home's bar offers to finish it («كمّل»): once in a
 * home's start (and a new day), quiet for the day after «لاحقاً» or a «no» to Android, and no more for a build whose install failed in a way that asking again does not change.
 * The rules are UpdateNoticeRule's; this only keeps the few numbers they ask for. Nothing is downloaded or installed from here.
 */
public final class UpdateFinish {
    private UpdateFinish() { }

    private static final String STOP = "finish_stop", QUIET = "finish_quiet";
    private static final long SEEN_MS = 3000;   // less on the screen than this was not seen (the update's own result opens over a home that just started)
    private static long seenDay;
    private static final HomeNudgeRule.Read READ = new HomeNudgeRule.Read();   // R-1807: only the time the bar is really on the screen
    private static boolean told;
    private static boolean asked;

    private static SharedPreferences sp(Context c) { return UpdateNotice.kept(c); }

    private static long today(long now) { return UpdateNoticeRule.day(now, ZoneFix.tvZone().getOffset(now)); }

    private static long home(Context c) { return UpdateNotice.code(c, c.getPackageName()); }
    private static long saver(Context c) { return UpdateNotice.code(c, UpdateNotice.SAVER); }
    private static long extras(Context c) { return UpdateNotice.code(c, ExtrasWords.PACKAGE); }
    private static long rescue(Context c) { return UpdateNotice.code(c, UpdateOrder.RESCUE); }

    /** asked afresh, off the main thread (the release is being read) */
    static boolean hasRescue(Context c) { return PhoneUpdater.installedCode(c, UpdateOrder.RESCUE) >= 0; }

    private static int half(Context c) {
        return UpdateNoticeRule.half(home(c), saver(c), extras(c), rescue(c), UpdateNotice.release(c), UpdateNotice.absent(c, "extras"), UpdateNotice.absent(c, "rescue"));
    }

    /** the bar's line («باقي ما تحدّث: …») while the offer is due, else null */
    static String line(Context c, long now) {
        if (PhoneUpdater.isBusy() && !PhoneUpdater.confirmKnown()) return null;   // it is running
        int left = half(c);
        int newest = UpdateNotice.release(c);
        if (!UpdateNoticeRule.finishDue(left, newest, sp(c).getInt(STOP, 0), sp(c).getLong(QUIET, 0), seenDay, today(now))) return null;
        return S.t("باقي ما تحدّث: %s", UpdateNotice.names(left));
    }

    /** the ordinary card is quiet as well: the finish failed for this very build */
    static boolean hushed(Context c) { return UpdateNoticeRule.hushed(half(c), UpdateNotice.release(c), sp(c).getInt(STOP, 0)); }

    /** R-1807: the bar with «كمّل» came on the screen or went off it (the page scrolled, a page over the home), as often as one likes */
    static void onScreen(Context c, boolean on, long upMs) {
        READ.look(on, upMs);
        if (!on || told) return;
        told = true;
        UpdateNotice.shown(c, UpdateNotice.release(c), System.currentTimeMillis());   // the ordinary card does not follow it with the same news
    }

    /** the home left the front */
    static void left(long upMs) {
        if (READ.end(upMs) >= SEEN_MS) seen();
        told = false;
    }

    /** «كمّل» was pressed, or the bar was on the screen long enough */
    static void seen() { seenDay = today(System.currentTimeMillis()); }

    /** «لاحقاً», or a «no» on Android's question: tomorrow again */
    public static void quiet(Context c) { sp(c).edit().putLong(QUIET, today(System.currentTimeMillis())).apply(); }

    /** the update stopped at a file or at the installer (why: UpdateFlow's and UpdateRules.verify's words) */
    public static void failed(Context c, int build, String why) {
        if (build > 0 && UpdateNoticeRule.lasting(why)) sp(c).edit().putInt(STOP, build).apply();
        else quiet(c);
    }

    /** the apps differ and the kept answer of the release is older than what is installed (Downloader brought the home): asked once in a process, without the 6 hours */
    static synchronized boolean readNow(Context c) {
        if (asked || !UpdateNoticeRule.mustRead(home(c), saver(c), extras(c), rescue(c), UpdateNotice.release(c))) return false;
        asked = true;
        return true;
    }
}
