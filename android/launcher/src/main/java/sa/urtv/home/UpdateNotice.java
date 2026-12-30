package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateChannel;
import sa.urtv.home.phone.UpdateRules;
import sa.urtv.home.phone.UpdateSource;

/**
 * The home says on the TV that an update is worth opening «تحديث تلفزيوني» for (4.3; 4.4: always on, all three apps): the home, the screensaver app or «إضافات تلفزيونك»
 * (where it is installed) is older than another of them or than the newest build of the person's channel (version.txt of apk-latest, or apk-next for a tester), read at
 * start and at most every 6 hours, off the main thread, only its first 64 bytes, quietly when offline, never while our recitation or the adhan plays. Two ways say it: the
 * «تحديث» pill in the top row (while anything is behind), and once the card «فيه تحديث لـ …» (UpdateNoticeRule.cardDue: again only for a newer build or after 3 days once it was answered or
 * read, after an hour when it was only passed by: R-1826); OK
 * opens the update screen, which does everything (nothing is installed from here). The rules are plain Java (tests/UpdateNoticeRun.java).
 */
final class UpdateNotice {
    private UpdateNotice() { }

    static final String PREFS = "update_notice";
    static final String SAVER = "sa.urtv.screensaver";

    /** the card: its line and the build it asks for */
    static final class Card {
        final String line;
        final long target;
        Card(String line, long target) { this.line = line; this.target = target; }
    }

    static long code(Context c, String pkg) {   // 4.4 speed 7: asked once, not 3 times each minute and up to 6 more at each look for the card (AskOnce says when it is forgotten)
        long k = AskOnce.PACKAGES.get(pkg, android.os.SystemClock.elapsedRealtime(), () -> PhoneUpdater.installedCode(c, pkg));
        return k < 0 ? 0 : k;
    }

    private static String channel(Context c) {
        return UpdateChannel.cached();   // 4.3.3 hotfix: this runs on the UI thread (the pill, the card, the minute tick): the kept word, never a query to the screensaver
    }

    private static int newest(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int n = sp.getInt("newest_" + channel(c), 0);
        if (n != 0 && "beta".equals(channel(c))) return UpdateRules.kept(n, sp.getInt("official_beta", 0), PhoneUpdater.betaDeclined(c));   // R-1588
        if (n != 0 || sp.contains("newest_" + channel(c))) return n;
        // R-411: 4.3 kept one read as "newest" + "channel"; after the update that read counts, on its own channel only, until 4.4's first read (up to 12 h later)
        return channel(c).equals(sp.getString("channel", "")) ? sp.getInt("newest", 0) : 0;
    }

    /** R-288: the last read found no add-on file in this channel's release (a 404): the add-on is then never «behind» */
    private static boolean extrasAbsent(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("extras_absent_" + channel(c), false); }

    /** this notice's own small file; UpdateFinish keeps its few numbers there too */
    static SharedPreferences kept(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** the newest build of the person's channel, as last read (0: not known) */
    static int release(Context c) { return newest(c); }

    /** an optional app («extras», «rescue») that this channel's release cannot bring: no file there, or on a test channel nobody has looked yet */
    static boolean absent(Context c, String app) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(app + "_absent_" + channel(c), !UpdateRules.BASE.equals(UpdateRules.baseFor(channel(c))));
    }

    private static int behindNow(Context c) {
        return UpdateNoticeRule.behind(code(c, c.getPackageName()), code(c, SAVER), code(c, ExtrasWords.PACKAGE), newest(c), extrasAbsent(c));
    }

    static boolean wanted(Context c) { return behindNow(c) != 0; }

    /** «الشاشة الرئيسية وشاشة التوقف»: the apps that are behind, in the person's language */
    static String names(int behind) {
        List<String> n = new ArrayList<>();
        if ((behind & UpdateNoticeRule.HOME) != 0) n.add(S.t("الشاشة الرئيسية"));
        if ((behind & UpdateNoticeRule.SAVER) != 0) n.add(S.t("شاشة التوقف"));
        if ((behind & UpdateNoticeRule.EXTRAS) != 0) n.add(S.t("إضافات تلفزيونك"));
        if ((behind & UpdateNoticeRule.RESCUE) != 0) n.add(S.t("تطبيق الإنقاذ"));
        String out = n.isEmpty() ? "" : n.get(0);
        for (int i = 1; i < n.size(); i++) out = i == n.size() - 1 ? S.t("%s و%s", out, n.get(i)) : S.t("%s، %s", out, n.get(i));
        return out;
    }

    /** the card due now, or null; {@code onScreen}: the target of the card this visit shows already (-1: none) */
    static Card card(Context c, long onScreen, long now) {
        int b = behindNow(c);
        long t = UpdateNoticeRule.target(code(c, c.getPackageName()), code(c, SAVER), code(c, ExtrasWords.PACKAGE), newest(c));
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!UpdateNoticeRule.cardDue(b, t, sp.getLong("card_target", 0), sp.getLong("card_at", 0), onScreen, now)
            || !UpdateNoticeRule.mayStand(t, sp.getLong("pass_target", 0), sp.getLong("pass_at", 0), onScreen, now)) return null;
        return new Card(S.t("فيه تحديث لـ %s", names(b)), t);
    }

    /** R-1826: the card stood up. That alone is not «seen»: it may come again for this build in an hour */
    static void stood(Context c, long target, long now) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("pass_target", target).putLong("pass_at", now).apply();
    }

    /** the card was answered, or stood in view long enough to be read (R-1826): it is not shown again for this build until 3 days pass */
    static void shown(Context c, long target, long now) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("card_target", target).putLong("card_at", now).apply();
    }

    /** one release's version.txt: its build, or -1 (no answer, not 200) */
    static int newestAt(String base) {
        return ReleaseBuild.at(base, u -> Net.get(u, null, 10000, 12000, 512));   // IPv4 first, 4 s per address, 12 s in all (Net)
    }

    /** the same for one look (UpdateSource): a release that is not there (a 404) is told apart from no answer */
    private static int buildAt(String base) {
        final int[] last = {0};
        int n = ReleaseBuild.at(base, u -> { Net.Reply r = Net.get(u, null, 10000, 12000, 512); last[0] = r.status; return r; });
        return n < 0 && UpdateRules.assetMissing(last[0]) ? UpdateSource.NONE : n;
    }

    /** 404 on an optional app's file at a release: true (absent), false (there: 200 or 206), null (no answer or anything else: what was known stays) */
    private static Boolean absentAt(String base, String file) {
        try {
            int status = Net.status(base + file, java.util.Collections.singletonMap("Range", "bytes=0-0"), 10000, 12000);   // R-1805: the answer's first line; what a 404 page says is not read
            if (UpdateRules.assetMissing(status)) return Boolean.TRUE;
            return status == 200 || status == 206 || (status >= 300 && status < 400) ? Boolean.FALSE : null;   // Net follows no redirect: a 302 to the file's host means the file is there
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /** one look at the releases for the notice: each file is asked once, and only for an optional app that is on the TV */
    private static final class Look implements UpdateSource.Read {
        private final Context app;
        private final java.util.Map<String, Boolean> absent = new java.util.HashMap<>();
        Look(Context app) { this.app = app; }

        @Override public int build(String release) { return buildAt(UpdateRules.baseFor(release)); }

        /** true, false, or null without an answer; {@code release}'s file for {@code pkg} */
        Boolean absent(String release, String pkg, String file) {
            if (PhoneUpdater.installedCode(app, pkg) < 0) return Boolean.FALSE;   // R-288: only where the app is installed
            String key = release + " " + file;
            if (!absent.containsKey(key)) absent.put(key, absentAt(UpdateRules.baseFor(release), file));
            return absent.get(key);
        }
        Boolean extras(String release) { return absent(release, ExtrasWords.PACKAGE, "urtv-extras.apk"); }
        Boolean rescue(String release) { return absent(release, sa.urtv.home.phone.UpdateOrder.RESCUE, "urtv-rescue.apk"); }   // R-1554: the same for the rescue

        @Override public java.util.Set<String> missing(String release) {
            java.util.Set<String> out = new java.util.HashSet<>();
            if (Boolean.TRUE.equals(extras(release))) out.add(ExtrasWords.PACKAGE);
            if (Boolean.TRUE.equals(rescue(release))) out.add(sa.urtv.home.phone.UpdateOrder.RESCUE);
            return out;
        }
    }

    /** reads version.txt of the person's channel when one is due (off the main thread; {@code done} runs on that thread after a good read). Offline: nothing said. */
    static void checkIfDue(final Context app, final Runnable done) {
        final SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        final String asked = channel(app);
        if (sa.urtv.home.tilawah.MusicService.carryOurPlaying() || sa.urtv.home.tilawah.NowPlaying.adhanLive()) return;   // never during playback or the adhan: the next start asks. Before readNow(), which answers yes only once (R-1588)
        if (!UpdateNoticeRule.due(sp.getLong("at_" + asked, 0), System.currentTimeMillis()) && !UpdateFinish.readNow(app)) return;   // per channel: switching to the beta asks at once, not in 6 hours
        sp.edit().putLong("at_" + asked, System.currentTimeMillis()).apply();   // asked: the next try is in 6 hours; no answer: in half an hour (below)
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // 4.3.4: on «النسخ التجريبية» the newer of apk-beta and apk-latest; R-1734: the beta's as well while the home came by its link and the rest is behind (UpdateSource)
                    Look look = new Look(app);
                    UpdateSource s = UpdateChannel.look(app, look);
                    String ch = s.channel;
                    int build = s.build;
                    long at = s.again ? UpdateNoticeRule.failedAt(System.currentTimeMillis()) : System.currentTimeMillis();   // R-1690: no line at that moment
                    SharedPreferences.Editor e = sp.edit().putLong("at_" + asked, at).putLong("at_" + ch, at);   // this was the read of both words
                    if (s.official > 0) e.putInt("official_beta", s.official);
                    if (build <= 0) { e.apply(); return; }
                    Boolean absent = look.extras(s.from), noRescue = look.rescue(s.from);
                    e.putInt("newest_" + ch, build);
                    if (absent != null) e.putBoolean("extras_absent_" + ch, absent);
                    if (noRescue != null) e.putBoolean("rescue_absent_" + ch, noRescue);
                    e.apply();
                    AskOnce.PACKAGES.forget();
                    if (done != null) done.run();
                } catch (RuntimeException ignored) {   // buildAt answers its own IOException (-1)
                    // offline or the release did not answer: quietly, the next try in half an hour
                }
            }
        }, "update-notice").start();
    }
}
