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
 * Off, with nothing looked at, until a PIN is set and an app is locked ({@link #on}). The home is asked once each time a locked app comes to the front,
 * never for the app's own next windows; an app the PIN opened stays open until our home is in front again (the home's own rule, Parental.SESSION), also when
 * the home's process died meanwhile. The home does not answer: nothing is done. Never a loop: MAX_BRINGS in WINDOW_MS, then a pause; and STUCK_MAX brings
 * that never got our home to the front end it until the app leaves.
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

    private final Set<String> locked = new HashSet<>(), passed = new HashSet<>();
    private final ArrayDeque<Long> brings = new ArrayDeque<>();
    private String front;
    private int stuck;

    /** the locked apps now (none: no PIN, or no app locked); {@code settings}: the package of the TV's settings, never held back */
    void locked(Collection<String> pkgs, String settings) {
        locked.clear();
        for (String p : pkgs) if (!exempt(p) && !p.equals(settings)) locked.add(p);
        passed.retainAll(locked);
    }

    boolean on() { return !locked.isEmpty(); }

    /** our home came to the front: what the PIN opened is closed again */
    void home() { front = null; passed.clear(); stuck = 0; }

    /** another app's window came to the front */
    int window(String pkg) {
        if (pkg == null || pkg.equals(front)) return NOTHING;
        front = pkg;
        stuck = 0;
        return again(pkg);
    }

    /** a while after a bring or a wait: is it still in front, and still not opened with the PIN */
    int again(String pkg) { return pkg.equals(front) && locked.contains(pkg) && !passed.contains(pkg) ? ASK : NOTHING; }

    /** the home's answer for {@code pkg} (null: none) */
    int answer(String pkg, Boolean needsPin, long now) {
        if (again(pkg) != ASK) return NOTHING;   // it left the front meanwhile, or the lock went
        if (needsPin == null) return NO_ANSWER;
        if (!needsPin) { passed.add(pkg); return NOTHING; }
        if (stuck >= STUCK_MAX) return STUCK;
        while (!brings.isEmpty() && now - brings.peekFirst() >= WINDOW_MS) brings.pollFirst();
        if (brings.size() >= MAX_BRINGS) return WAIT;
        brings.addLast(now);
        stuck++;
        return BRING;
    }
}
