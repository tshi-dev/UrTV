package sa.urtv.home;

/**
 * «التلفزيون المكتوم يبقى مكتومًا» (step 27): the TV's own audio service sets the mute off when the screen comes on (after its own sleep, after a restart; three
 * times in one day). The owner's rule: a muted TV stays muted. The home remembers «muted» when the screen goes off (and at shutdown) and, if it was, mutes
 * again after the wake, inside WINDOW_MS, never over the adhan, never after the owner moved the volume, and at most once per wake. No Android in here:
 * tests/MuteKeepRun.java runs it.
 */
final class MuteKeepRule {
    private MuteKeepRule() { }

    /** after the wake (the screen on, or the boot) the TV may still unmute: checked at these delays, the last inside WINDOW_MS */
    static final long[] CHECKS_MS = {1_500, 4_000, 9_000, 16_000, 28_000};
    static final long WINDOW_MS = 30_000;

    /**
     * After a restart the TV unmuted 30 to 40 s after boot (step 39: uptime 23 to 36 s), and the home's own process may start late: the boot's window is counted from the
     * BOOT (up to BOOT_UNTIL_MS of uptime), never shorter than WINDOW_MS, with more checks. The rest of the rules are the same.
     */
    static final long BOOT_UNTIL_MS = 90_000;
    static final long[] BOOT_CHECKS_MS = {1_500, 4_000, 9_000, 16_000, 28_000, 40_000, 55_000, 70_000};

    /** the window of a wake that began at wakeAt (uptime): the boot's runs to BOOT_UNTIL_MS of uptime, any other wake WINDOW_MS */
    static long windowFor(boolean boot, long wakeAt) { return boot ? Math.max(WINDOW_MS, BOOT_UNTIL_MS - wakeAt) : WINDOW_MS; }

    /**
     * R-1727: our process ended while the TV slept and starts again after the wake, so nobody told it of the wake (the disk still says asleep). It is taken for the wake, except when
     * something sounds already: then somebody is watching with sound, and the mute is not ours to bring back.
     */
    static boolean missedWake(boolean asleepOnDisk, boolean displayOn, boolean soundNow) { return asleepOnDisk && displayOn && !soundNow; }

    /**
     * R-1728: a TV that mutes itself on its way to sleep (the owner's TCL: 10 to 520 ms before «the screen is off» reaches us). That mute is the TV's, not the family's: remembered as
     * theirs it silenced a TV with sound at every wake. A person's own mute comes earlier: they still have to press the power key after it, and the TV takes half a second from there. Time alone cannot tell every case: a mute and the power key
     * within half a second of each other count as the TV's, and it wakes with sound, as any TV does without us. Near the screen's end, before or after it.
     */
    static final long SLEEP_MUTE_MS = 1_000;

    /** mutedAt: when the stream was last muted by somebody other than us, 0: not since this process started, or unmuted since */
    static boolean sleepMute(long mutedAt, long offAt) { return mutedAt > 0 && offAt > 0 && Math.abs(offAt - mutedAt) <= SLEEP_MUTE_MS; }

    /** the TV went to sleep again before the first check of its wake could mute it: the mute of the sleep before is still owed */
    static boolean owed(long wakeAt, long now, boolean rememberedMuted, boolean done) { return wakeAt > 0 && now >= wakeAt && now - wakeAt < CHECKS_MS[0] + 500 && rememberedMuted && !done; }

    static final String MUTE = "mute", STILL_MUTED = "still_muted";

    /**
     * What to do at a check: MUTE, STILL_MUTED (nothing to do yet, check again), or a reason to stop (not_muted_before, already_done, window_over, adhan,
     * volume_changed, no_record).
     * @param rememberedMuted the mute when the screen went off; hasRecord false when nothing was remembered
     * @param wakeAt when the wake began (ms, the same clock as now)
     */
    static String decide(boolean hasRecord, boolean rememberedMuted, int rememberedVol, boolean doneThisWake, long wakeAt, long now, boolean mutedNow, int volNow, boolean adhan) {
        return decide(hasRecord, rememberedMuted, rememberedVol, doneThisWake, wakeAt, now, mutedNow, volNow, adhan, WINDOW_MS);
    }

    static String decide(boolean hasRecord, boolean rememberedMuted, int rememberedVol, boolean doneThisWake, long wakeAt, long now, boolean mutedNow, int volNow, boolean adhan, long windowMs) {
        if (!hasRecord) return "no_record";
        if (!rememberedMuted) return "not_muted_before";
        if (doneThisWake) return "already_done";
        if (now < wakeAt || now - wakeAt > windowMs) return "window_over";
        if (adhan) return "adhan";
        if (mutedNow) return STILL_MUTED;   // before the level: a muted stream reads as 0 (#79)
        if (rememberedVol >= 0 && volNow >= 0 && volNow != rememberedVol) return "volume_changed";
        return MUTE;
    }
}
