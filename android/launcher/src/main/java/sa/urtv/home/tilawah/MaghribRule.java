package sa.urtv.home.tilawah;

/**
 * 4.5 «قبل المغرب» (CONTRACT-45 chapter B): a line in the last ten minutes, and a quiet at the minute itself: what plays is asked to pause; what does not pause is muted, but only while no adhan of
 * ours sounds: film and adhan share one sound on Android, so a mute of ours is never under our adhan. No Android in here (tests/MaghribRuleRun.java).
 */
final class MaghribRule {
    private MaghribRule() { }

    static final long LATE = 60_000, COUNT = 10 * 60_000L, LOOK = 2_000, NO_ADHAN = 4 * 60_000L, CAP = 10 * 60_000L;
    /** a pause may arrive this late; this long into an adhan the screen in front may change without a hand of theirs (our own screensaver at the adhan) */
    private static final long SLOW = 10_000, SETTLE = 5_000;

    /** the four as they may be asked for: something to do when on, and nothing goes on that was not paused */
    static boolean fits(boolean on, boolean count, boolean hush, boolean back) { return (!on || count || hush) && (!back || hush); }

    /** the alarm belongs to this minute: a TV that woke later does nothing today */
    static boolean due(long now, long maghrib) { return maghrib > 0 && now >= maghrib && now - maghrib <= LATE; }

    static long next(long now, long today, long tomorrow) { return now < today + LATE ? today : tomorrow; }

    static boolean counts(long now, long maghrib) { return now < maghrib && maghrib - now <= COUNT; }

    static final int WAIT = 0, MUTE = 1, PAUSE_OWN = 2, HUSH_OWN = 3, END = 4, GO_ON = 5;

    /** what the TV says this second */
    static final class Now {
        /** since the quiet began, by the time since the TV started */
        long since;
        /** the setting and its «back», as they are now; the screen; the music stream's mute, and that it is ours */
        boolean on, back, screen, muted, marked;
        /** an adhan (or a dua) of ours loads or sounds; it sounds */
        boolean adhan, adhanSounds;
        /** our own recitation or station plays; a page of ours is in front */
        boolean ownPlaying, ourPage;
        /** how many sounds of other apps play */
        int others;
    }

    /** one evening's quiet, asked once a second */
    static final class Quiet {
        private final boolean film, ownWas;
        private boolean paused, ownPaused, heard, acted, made, hushed, page, settled;
        private int silent, plays, away;
        private long heardAt;

        Quiet(boolean film, boolean own) { this.film = film; this.ownWas = own; }

        /** what goes on after it: the other app (by the play key), or our own player */
        boolean film() { return paused; }
        boolean own() { return ownPaused; }

        int step(Now n) {
            if (!n.on || !n.screen) return END;
            if (n.since >= CAP) return n.adhan ? END : over(n);
            if (n.adhanSounds && !heard) { heard = true; heardAt = n.since; }
            if (n.since < LOOK) return WAIT;
            if (film && !paused && !made && n.others == 0 && n.since <= SLOW) paused = true;   // it took our pause. Under our mute nobody can tell it from a hand of theirs: then nothing goes on
            // the person's hand: something plays again, another thing is in front
            plays = (paused && n.others > 0) || (ownPaused && n.ownPlaying) ? plays + 1 : 0;
            if (plays >= 2) return END;
            if (!settled || n.adhan && (!heard || n.since - heardAt <= SETTLE)) { settled = true; page = n.ourPage; }
            away = n.ourPage != page ? away + 1 : 0;
            if (away >= 3) return END;
            if (n.adhan) {
                if (ownWas && heard && !n.back && !hushed) { hushed = true; return HUSH_OWN; }
                return WAIT;
            }
            if (heard) return over(n);
            if (n.since >= NO_ADHAN) return over(n);
            if (made) {
                if (!n.muted) return END;   // they unmuted
                silent = !paused && n.others == 0 ? silent + 1 : 0;
                return silent >= 3 ? END : WAIT;   // they paused or left it
            }
            if (acted) return WAIT;
            acted = true;
            if (ownWas && n.ownPlaying) { ownPaused = true; return PAUSE_OWN; }
            if (film && !paused && !n.muted) { made = true; return MUTE; }
            return WAIT;
        }

        private int over(Now n) { return n.back && (paused || ownPaused) ? GO_ON : END; }
    }
}
