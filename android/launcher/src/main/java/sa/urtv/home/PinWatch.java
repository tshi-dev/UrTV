package sa.urtv.home;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * 4.4: the family PIN for a locked app that came to the front by any way but our own PIN screen. On a TCL G08 (Android 14) the YouTube button and the
 * YouTube tile of TCL's Input panel start YouTube from the system itself, so a locked YouTube opened with no PIN. The add-on's window watch sees which app
 * comes to the front: a locked one the home has not just opened with the PIN brings our home, which asks it (ExtrasWords.EXTRA_KEY_APP); a wrong PIN or Back
 * leaves the person on our home.
 *
 * Off, with nothing looked at, until a PIN is set and an app is locked ({@link #on}). Each time an app comes to the front is a visit with its own number: a
 * locked one is asked about once in it, never for the app's own next windows, and an answer or a second look of an earlier visit does nothing. What the PIN
 * opened is kept by the home alone (Parental.SESSION: until our home is in front, the screen goes off, an install, or the home's process ends); here only that
 * this visit is open. So another app and back asks nothing of the person while the home still knows, and a home that died is a home that asks the PIN, but
 * never in the middle of a visit. The home does not answer: nothing is done.
 * Never a loop: MAX_BRINGS in WINDOW_MS, then a pause; and STUCK_MAX brings that never got our home to the front end it until the app leaves.
 *
 * The same file is in the add-on (android/extras/build.gradle). No Android in here: tests/PinWatchRun.java.
 */
final class PinWatch {
    /** nothing to do; ask the home about the app in front; bring our home with the PIN; look again after WAIT_MS; the home gave no answer; our home never came */
    static final int NOTHING = 0, ASK = 1, BRING = 2, WAIT = 3, NO_ANSWER = 4, STUCK = 5;
    static final int MAX_BRINGS = 3, STUCK_MAX = 3;
    static final long WINDOW_MS = 8_000, WAIT_MS = 3_000, RECHECK_MS = 1_500;

    /** never held back, locked or not: our own apps (the rescue too), the settings, the setup wizard, Android's install and permission screens */
    static boolean exempt(String pkg) {
        if (pkg == null || pkg.startsWith("sa.urtv.") || pkg.endsWith(".packageinstaller") || pkg.endsWith(".permissioncontroller")) return true;
        for (String s : SettingsKey.NOT_A_STOCK_HOME) if (s.equals(pkg)) return true;
        return false;
    }

    private final Set<String> locked = new HashSet<>();
    private final ArrayDeque<Long> brings = new ArrayDeque<>();
    private String front;
    private int stuck, visit;
    /** the home said, in this visit, that the PIN is not needed */
    private boolean open;
    /** the times the home's session had to end, and the last of them it is known to have ended at */
    private int ends, ended;
    private int wake;

    /** the locked apps now (none: no PIN, or no app locked); {@code settings}: the package of the TV's settings, never held back */
    void locked(Collection<String> pkgs, String settings) {
        locked.clear();
        for (String p : pkgs) if (!exempt(p) && !p.equals(settings)) locked.add(p);
        if (front != null && !locked.contains(front)) leave();   // its lock went: when it is locked again, its next window is asked about
    }

    private void leave() { front = null; open = false; stuck = 0; visit++; }

    /** the number of the app's stay in front now: handed to {@link #again} and {@link #answer} with what was asked in it */
    int visit() { return visit; }

    boolean on() { return !locked.isEmpty(); }

    boolean locks(String pkg) { return locked.contains(pkg); }

    /** our home came to the front: what the PIN opened is closed again */
    void home() { leave(); }

    /** the screen went off, or our home was installed again: whoever comes next gives the PIN again */
    void sleep() { leave(); ends++; wake++; }

    /** the screen came on: the app in front is looked at as if it just came (a window that came while it was dark was left alone); the number of this wake, for {@link #still} */
    int woke() { leave(); return ++wake; }

    /** a look planned at that wake is still wanted: the screen did not go off or on since */
    boolean still(int since) { return since == wake; }

    /** this app was installed, replaced or removed: what the PIN opened was the one before */
    void replaced(String pkg) { ends++; if (pkg != null && pkg.equals(front)) leave(); }

    /** 0, or the number of an end of the session the home has not confirmed: until then its "no PIN needed" may be from before, and is not believed */
    int unsure() { return ended == ends ? 0 : ends; }

    /** the home confirmed that end, or its own screen came to the front (it ends its session there itself, an older home too) */
    void ended(int end) { if (end > ended) ended = end; }

    /** another app's window came to the front */
    int window(String pkg) {
        if (pkg == null || pkg.equals(front)) return NOTHING;
        front = pkg;
        open = false;
        stuck = 0;
        return again(pkg, ++visit);
    }

    /** a while after a bring or a wait: is it still in front since then, and still not opened with the PIN */
    int again(String pkg, int since) { return since == visit && pkg.equals(front) && locked.contains(pkg) && !open ? ASK : NOTHING; }

    /** the home's answer for {@code pkg} (null: none), asked in the visit {@code since} */
    int answer(String pkg, int since, Boolean needsPin, long now) {
        if (again(pkg, since) != ASK) return NOTHING;   // it left the front meanwhile, or the lock went
        if (needsPin == null) return NO_ANSWER;
        if (!needsPin && unsure() == 0) { open = true; return NOTHING; }
        if (stuck >= STUCK_MAX) return STUCK;
        while (!brings.isEmpty() && now - brings.peekFirst() >= WINDOW_MS) brings.pollFirst();
        if (brings.size() >= MAX_BRINGS) return WAIT;
        brings.addLast(now);
        stuck++;
        return BRING;
    }
}
