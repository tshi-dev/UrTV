package sa.urtv.home.setup;

/**
 * 4.4 (R-475, the launcher research: no runtime keeper of the screensaver) what the keeper does when the TV's screensaver setting is read: at
 * boot, at the home's start, or live when it changes (SaverKeep's observer). Only while the person chose ours (OWNED: set by our own hand-off,
 * «إعداد تلفزيوني»'s screensaver step or dock.sh saver-keep on). A reset by the system (the value emptied, or found back at the system's default
 * at a boot or a start) puts ours back ONCE per run, only with WRITE_SECURE_SETTINGS; without it, or when it was reset again after our one
 * rewrite, the home says so once (the notice) for that value. A change the person made while the TV ran (another screensaver chosen, or the
 * screensaver turned off) or another screensaver found that is not the system's default is theirs: the flag is cleared and we never fight.
 * No Android in here (tests/SaverKeepRun.java).
 */
final class SaverKeepRule {
    private SaverKeepRule() { }

    static final String OURS = "sa.urtv.screensaver/.ScreenDream";
    static final int NONE = 0, RESTORE = 1, NUDGE = 2, RELEASE = 3;

    static boolean ours(String comps) { return comps != null && comps.contains("sa.urtv.screensaver/"); }
    static boolean blank(String v) { return v == null || v.trim().isEmpty() || v.trim().equals("null"); }

    /**
     * @param owned the person chose ours (OWNED)   @param comps screensaver_components now   @param def screensaver_default_component now
     * @param live seen by the observer while the TV ran (false: at a boot or the home's start)   @param offLive screensaver_enabled went to 0 while the TV ran
     * @param canWrite we hold WRITE_SECURE_SETTINGS   @param restored ours was put back once already in this run   @param told the notice was said for this value
     * @param busy a setup runs (it owns the screensaver then)
     */
    static int decide(boolean owned, String comps, String def, boolean live, boolean offLive, boolean canWrite, boolean restored, boolean told, boolean busy) {
        if (!owned || busy) return NONE;
        if (offLive) return RELEASE;                       // the person turned the screensaver off in the TV's settings
        if (ours(comps)) return NONE;
        boolean reset = blank(comps) || (!live && !blank(def) && comps.trim().equals(def.trim()));
        if (!reset) return RELEASE;                        // another screensaver, chosen by the person
        if (canWrite && !restored) return RESTORE;
        return told ? NONE : NUDGE;
    }
}
