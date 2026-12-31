package sa.urtv.home;

/**
 * When the home offers «تحديث تلفزيوني» (UpdateNotice): one of our apps (the home, the screensaver app, «إضافات تلفزيونك» where it is installed) older than another one or
 * than the newest build of the person's channel (apk-latest, or apk-next for a tester), how often the release is asked, and when the one-time card «فيه تحديث لـ …» shows.
 * No Android in here (tests/UpdateNoticeRun.java).
 */
final class UpdateNoticeRule {
    private UpdateNoticeRule() { }

    /** 4.4: the release is asked at most every 6 hours (it was 12) */
    static final long EVERY_MS = 6 * 3600_000L;
    /** the card comes back only for a newer build, or after 3 days */
    static final long AGAIN_MS = 3 * 24 * 3600_000L;
    /** behind(): which apps are behind, as bits */
    static final int HOME = 1, SAVER = 2, EXTRAS = 4, RESCUE = 8;

    /** the screensaver is installed and its build is lower than this home's (one release carries both: a TV that updated only one is half old) */
    static boolean older(long saverCode, long homeCode) { return saverCode >= 0 && homeCode > 0 && saverCode < homeCode; }

    /** the release's newest build is higher than this home's */
    static boolean newer(int newestBuild, long homeCode) { return newestBuild > 0 && homeCode > 0 && newestBuild > homeCode; }

    /** a read of the release is due: never made, or older than EVERY_MS (a clock gone back counts as due) */
    static boolean due(long lastAt, long now) { return lastAt <= 0 || now < lastAt || now - lastAt >= EVERY_MS; }

    /** R-1690: the time kept for a read that got no answer: due again in half an hour, not in 6 (one start without Wi-Fi hid half an update until the evening) */
    static final long RETRY_MS = 30 * 60_000L;
    static long failedAt(long now) { return now - EVERY_MS + RETRY_MS; }

    /** the build every app should be at: the release's newest (R-1765: an app put on by hand may be newer; no update brings the others there), and with no answer kept the highest of the installed ones (0 when nothing is known) */
    static long target(long home, long saver, long extras, int newest) { return newest > 0 ? newest : Math.max(home, Math.max(saver, extras)); }

    /**
     * Which of our apps are behind the target, as bits (HOME, SAVER, EXTRAS). A build of 0 or less is «not installed» or «not known»: never behind (a missing screensaver
     * app has its own way, «ثبّت الجزء الثاني»; a missing add-on is optional). R-1734: once the release is known, only what it can bring forward counts: an app at the release's build
     * beside a newer home was announced for ever, and the update page said that all is up to date.
     */
    static int behind(long home, long saver, long extras, int newest) { return behind(home, saver, extras, newest, false); }

    /**
     * R-288: {@code extrasAbsent}: the release holds no file for the add-on (apk-beta did not), so it can never be brought up from there and is never «behind»
     * (the home and the screensaver at the newest build are then up to date, however old the add-on is).
     */
    static int behind(long home, long saver, long extras, int newest, boolean extrasAbsent) {
        long t = target(home, saver, extras, newest);
        int b = 0;
        long top = newest > 0 ? newest : t;
        if (home > 0 && home < top) b |= HOME;
        if (saver > 0 && saver < top) b |= SAVER;
        if (extras > 0 && !extrasAbsent && extras < top) b |= EXTRAS;
        return b;
    }

    /**
     * R-1552: half an update: our installed apps are not of one build (Downloader brought the home alone, or somebody left between two questions). The answer is what the release
     * brings forward (as bits), 0 when they are of one build (that is a new release) or the release has nothing for them. The two optional apps only when the release holds their file.
     */
    static int half(long home, long saver, long extras, long rescue, int newest, boolean extrasOut, boolean rescueOut) {
        if (extrasOut) extras = 0;
        if (rescueOut) rescue = 0;
        long low = Long.MAX_VALUE, high = 0;
        for (long k : new long[] {home, saver, extras, rescue}) if (k > 0) { low = Math.min(low, k); high = Math.max(high, k); }
        if (home <= 0 || low >= high) return 0;
        int b = 0;
        if (home < newest) b |= HOME;
        if (saver > 0 && saver < newest) b |= SAVER;
        if (extras > 0 && extras < newest) b |= EXTRAS;
        if (rescue > 0 && rescue < newest) b |= RESCUE;
        return b;
    }

    /**
     * Is «كمّل» offered now? The card's 3 days are for a new release, not for this. stoppedFor: the build the finish failed for; quietDay: the day of «لاحقاً» or of a «no»;
     * seenDay: the day this home's start showed it; today: day()
     */
    static boolean finishDue(int half, int newest, int stoppedFor, long quietDay, long seenDay, long today) {
        return half != 0 && newest != stoppedFor && today != quietDay && today != seenDay;
    }

    /** the finish failed for this build: the ordinary card does not go on about the same apps; about the home itself it does (its page says what to do) */
    static boolean hushed(int half, int newest, int stoppedFor) { return half != 0 && (half & HOME) == 0 && newest == stoppedFor; }

    /** a failure that is the same tomorrow (another key, a TV that refuses, a release with nothing for it); no network, no room and a «no» are not */
    static boolean lasting(String why) {
        return why != null && java.util.Arrays.asList("other_key", "other_app", "unsigned", "not_newer", "blocked", "conflict", "incompatible", "invalid", "installer", "failed", "nothing").contains(why);
    }

    /** the TV's own day, as a number */
    static long day(long now, long zoneOffset) { return Math.floorDiv(now + zoneOffset, 24 * 3600_000L); }

    /** our apps differ and the kept answer of the release is older than the newest of them: it says nothing about them, so it is asked again now */
    static boolean mustRead(long home, long saver, long extras, long rescue, int newest) {
        long high = Math.max(Math.max(home, saver), Math.max(extras, rescue));
        boolean differ = home < high || saver > 0 && saver != home || extras > 0 && extras < high || rescue > 0 && rescue < high;
        return home > 0 && differ && newest < high;
    }

    /** R-1826: this long in view, with the remote able to reach it, and the card was seen */
    static final long SEEN_MS = 10_000L;
    /** R-1826: it was only passed by (an app was opened, the TV went off): not again before this */
    static final long PASSED_MS = 3600_000L;

    /** R-1826: may the due card stand up now? It stands already, or it did not stand for a target this high within the last hour (a clock gone back counts as old) */
    static boolean mayStand(long target, long passedTarget, long passedAt, long onScreen, long now) {
        return onScreen == target || target > passedTarget || passedAt <= 0 || now < passedAt || now - passedAt >= PASSED_MS;
    }

    /**
     * Does the one-time card show now? Something is behind and: it is on screen in this visit already ({@code onScreen} = its target), or it was never shown for a target this
     * high, or the last showing is AGAIN_MS old (a clock gone back counts as old).
     */
    static boolean cardDue(int behind, long target, long shownTarget, long shownAt, long onScreen, long now) {
        if (behind == 0 || target <= 0) return false;
        if (onScreen == target) return true;
        if (target > shownTarget) return true;
        return shownAt <= 0 || now < shownAt || now - shownAt >= AGAIN_MS;
    }
}
