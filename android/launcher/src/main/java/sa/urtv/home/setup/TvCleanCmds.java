package sa.urtv.home.setup;

/** The commands «تنظيف التلفزيون» (TvClean) sends that the setup itself does not, in a file of their own: the pairing's list of allowed shapes is made from them too (tests/PairGuardRun.java). */
final class TvCleanCmds {
    private TvCleanCmds() { }

    /** the names of what runs, one to a line; the end marker tells a whole list from half a one */
    static final String RUNNING = "ps -A -o NAME 2> /dev/null; echo END_OF_LIST";
    /** whose player it is and what it does now; R-1740: with the TV's own count of the players, for the end marker comes also after a question that failed (TvClean.playing) */
    static final String PLAYING = "dumpsys media_session 2> /dev/null | grep -E '^ *(package=|state=|Sessions Stack)'; echo END_OF_LIST";

    static String kill(String pkg) { return "am kill " + pkg; }
}
