package sa.urtv.home;

/**
 * When the home screen's own network fetches may run: only while the home screen is in front and the display is on, and a repeating
 * one not before its gap has passed. Pure (no Android), so the rule is tested on its own; the Android side asks it with
 * {@link NetGateAndroid#displayOn}. What does not ask it, on purpose: the adhan alarm itself (computed on the TV), a playback the person
 * started, the phone remote's update, and the screensaver (it is «in front and display on» by definition). docs/NETWORK.md says which is which.
 */
public final class NetGate {
    private NetGate() { }

    /** The home is in front and the display is on: the only state in which a refresh may start. */
    public static boolean allowed(boolean homeInFront, boolean displayOn) {
        return homeInFront && displayOn;
    }

    /**
     * A refresh that repeats: allowed, and the last try (lastFetchAt, 0 = never) is at least minGapMs old. A clock set back (a last try in
     * the future) counts as due, so a TV with a wrong date does not stop asking for good.
     */
    public static boolean due(boolean homeInFront, boolean displayOn, long lastFetchAt, long minGapMs, long now) {
        if (!allowed(homeInFront, displayOn)) return false;
        return lastFetchAt <= 0 || lastFetchAt > now || now - lastFetchAt >= minGapMs;
    }

    /**
     * docs/dev/PERF-BOOT.md («لمن أشغل الجهاز صار فيه ثقل»): the first BOOT_QUIET_MS of the TV's uptime (elapsedRealtime, a real boot only; a wake from
     * standby is long past it) are the system's own busiest seconds, and the home's refreshes wait them out: none of them is needed to draw the home, which
     * shows its kept copies. Each caller's own retry asks again after it (the minute tick, the next photo, the next read); a fetch of something the TV
     * does not have yet never waits (ContentFile), and the adhan's alarm never asks.
     */
    public static final long BOOT_QUIET_MS = 90_000;

    /** the TV has been up long enough for the home's refreshes ({@code uptimeMs}: SystemClock.elapsedRealtime) */
    public static boolean settled(long uptimeMs) {
        return uptimeMs >= BOOT_QUIET_MS;
    }

    /** how long a refresh asked at {@code uptimeMs} waits for the quiet to end (0: none) */
    public static long quietLeft(long uptimeMs) {
        return settled(uptimeMs) ? 0 : BOOT_QUIET_MS - Math.max(0, uptimeMs);
    }

    /** A fetch for something that must be right in the background (the adhan's times): skipped only with the display off, never for another app in front. */
    public static boolean backgroundOk(boolean displayOn) {
        return displayOn;
    }
}
