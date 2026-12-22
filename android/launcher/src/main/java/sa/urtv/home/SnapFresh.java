package sa.urtv.home;

/**
 * 4.4 (speed): leaving the home for an app copied the window and drew the home a second time in software, on the UI thread, while the next app waited.
 * One good picture of the same home is enough for ten minutes: what the home showed (the look, the light, the size, the language, the photo, the
 * favourites as built, the cards' page, every setting) is one word, and a picture kept for that word lately is not made again. Any change of it, a
 * picture that failed and a wiped one (HomeSnapshot.clear) make a new one at once. Its clock and scores may be some minutes old, as they already are
 * at every cold start. No Android: tests/PerfSnapRun.java.
 */
final class SnapFresh {
    private String madeFor;
    private long madeAt;
    private int wipes;

    /** a good picture of exactly this home is young enough; {@code now} and the time kept are elapsedRealtime */
    synchronized boolean has(String state, long now, long keepMs) {
        return state != null && state.equals(madeFor) && now >= madeAt && now - madeAt < keepMs;
    }

    /** counts the wipes: a picture taken before one and written after it is not kept */
    synchronized int wipes() { return wipes; }

    /** the picture of {@code state} is on the disk (only after it was written); false: it was wiped meanwhile, and must go */
    synchronized boolean kept(String state, long at, int wipesThen) {
        if (wipesThen != wipes) return false;
        madeFor = state;
        madeAt = at;
        return true;
    }

    /** the picture was wiped */
    synchronized void forget() { madeFor = null; wipes++; }
}
