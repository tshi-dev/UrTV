package sa.urtv.home;

import java.util.Set;

/**
 * 4.3.3 «إضافات تلفزيونك»: the Home button on a Google TV. From 4.3.2 the stock home stays on (with it off some Google TVs cannot start), and on many of
 * them the Home key still opens the stock home even with ours the HOME role. The add-on's service sees which window comes to the front (only its package
 * and class, nothing in it): when the stock home's HOME screen comes up while the person chose our home, ours is brought back in front (couch-tv's «Home
 * button watch», github.com/Seagey/couch-tv, MIT). Never when ours is not the chosen home (the person's choice: 4.4, Android's default home, or the
 * setup's word that the person chose ours when the TV took the role back by itself). No Android in here (tests/HomeWatchRun.java runs it).
 *
 * 4.4 (step 88, the tester's R2g on the owner's Google TV: 64 of 64 Home presses, 3 of 3 boots, 30 minutes idle):
 * - the stock home over ANOTHER app is the person's Home press: always brought, never counted, even while paused;
 * - the stock home over OUR home is a fight: the 2-3 windows of one press (within 0.7 s) count once, and the 6th burst within 4 s pauses the
 *   watch, for 30 s. (Build 413, the tester's T2: 6 in 6 s paused a person mashing Home on our home once a second; 6 in 4 s lets a mash at 1/s or
 *   0.5/s through, and still stops a firmware that bounces its home back every 0.7 s or faster than a burst apart. A slower bounce is the price;
 *   with the add-on's Home key catch on (Google TV's default), the stock home does not start on the remote's Home at all. Presses over apps are
 *   never counted, so the 64 of 64 is unchanged.)
 */
final class HomeWatch {
    static final long WINDOW_MS = 4_000, PAUSE_MS = 30_000, BURST_MS = 700;
    static final int MAX_BRINGS = 6;

    private final long[] brings = new long[MAX_BRINGS];
    /** R-669: the time the TV's own home has to come up after we were told to stand aside for it */
    static final long OPENING_MS = 5_000;
    private long pausedUntil, openingUntil, lastBurst;

    /** the stock home replaced ours (a fight), as {@link #decide(boolean, String, String, Set, boolean, long, boolean)} with {@code fight} true */
    boolean decide(boolean on, String pkg, String cls, Set<String> stockHomes, boolean oursChosen, long now) {
        return decide(on, pkg, cls, stockHomes, oursChosen, now, true);
    }

    /**
     * A window came to the front: bring ours? {@code on}: the watch is on; {@code pkg}/{@code cls}: the window's package and class; {@code stockHomes}:
     * the stock homes' HOME activities as "package/class" (ours, the setup wizard and the settings apps never in it); {@code oursChosen}: the person's
     * home is ours; {@code fight}: the stock home came over OUR home (false: over another app, the person pressed Home there).
     */
    boolean decide(boolean on, String pkg, String cls, Set<String> stockHomes, boolean oursChosen, long now, boolean fight) {
        if (!on || !oursChosen || pkg == null || cls == null || stockHomes == null) return false;
        if (!homeScreen(pkg, cls, stockHomes)) return false;
        if (now < openingUntil) return false;   // R-669: the TV's home our own page or the rescue is opening now, over an app too
        if (!fight) return true;   // the person's press over an app: always, even while paused
        if (now < pausedUntil) return false;
        if (lastBurst > 0 && now - lastBurst < BURST_MS) return true;   // the same press's other windows: anchored to the burst's first (never extends itself)
        lastBurst = now;
        int recent = 0, oldest = 0;
        for (int i = 0; i < brings.length; i++) {
            if (brings[i] > 0 && now - brings[i] < WINDOW_MS) recent++;
            if (brings[i] < brings[oldest]) oldest = i;
        }
        if (recent >= MAX_BRINGS - 1) {   // this is the 6th burst within 4 s: ours keeps losing to the stock home (a firmware that pins it): step aside
            pausedUntil = now + PAUSE_MS;
            java.util.Arrays.fill(brings, 0);
            return false;
        }
        brings[oldest] = now;
        return true;
    }

    /** 4.4 R2g: the app Home was pressed over came back this soon after our bring (YouTube puts its screen back about 0.7 s later): ours once more */
    static final long COME_BACK_MS = 1_500;

    /** the app ({@code pkg}) is the one Home was pressed over, within COME_BACK_MS of our bring, and ours was not brought again yet */
    static boolean bringAgain(String pkg, String pressedOver, long broughtAt, boolean already, long now) {
        return pkg != null && pkg.equals(pressedOver) && broughtAt > 0 && now >= broughtAt && now - broughtAt < COME_BACK_MS && !already;
    }

    /**
     * R-702 (a fake TV of 24 Dec 2026, a maker's home that opens itself at every press of Home): two windows within a tenth of a second reach the add-on as one, the last of them. Ours came,
     * the maker's came over it, and a late word hid that: nothing brought ours back. So the front is looked at again these times after ours came. R-705: after every coming of ours, not only
     * after our own bring; and at 6 s, as Android 11 and older hold such a maker's home back for 5 s after the Home key.
     */
    static final int[] LOOKS_MS = {1_500, 4_000, 6_000, 8_500};
    static final int SURE_MS = 400;
    /**
     * R-711: ours brought by a look so many times in so long is a firmware that pins its home: the watch steps aside, as in a fight. The first pair is a quick one (a person's own
     * presses of Home come 7 s apart at the soonest there), the second a slow one, which would change the picture every few seconds for ever.
     */
    static final int LOOK_BRINGS = 6, LOOK_BRINGS_LONG = 20;
    static final long LOOK_WINDOW_MS = 30_000, LOOK_WINDOW_LONG_MS = 300_000;
    private final long[] lookBrings = new long[LOOK_BRINGS_LONG - 1];

    /** a look is about to bring ours: may it? */
    boolean lookBring(long now) {
        int recent = 0, all = 0, oldest = 0;
        for (int i = 0; i < lookBrings.length; i++) {
            if (lookBrings[i] > 0 && now - lookBrings[i] < LOOK_WINDOW_MS) recent++;
            if (lookBrings[i] > 0 && now - lookBrings[i] < LOOK_WINDOW_LONG_MS) all++;
            if (lookBrings[i] < lookBrings[oldest]) oldest = i;
        }
        if (recent >= LOOK_BRINGS - 1 || all >= LOOK_BRINGS_LONG - 1) {
            pausedUntil = now + PAUSE_MS;
            java.util.Arrays.fill(lookBrings, 0);
            return false;
        }
        lookBrings[oldest] = now;
        return true;
    }

    /** our home, or the screensaver's welcome over it */
    static boolean ours(String pkg, String cls, String home, String saver) {
        return pkg != null && (pkg.equals(home) || pkg.equals(saver) && (saver + ".StartActivity").equals(cls));
    }

    /**
     * R-705: is ours in front as far as we were told? {@code was}: the answer before this window. A window of the TV's own home that comes without its own name (its first empty frame) says
     * nothing yet: the one with the name may be lost, so the look decides.
     */
    static boolean toldOurs(boolean was, String pkg, String cls, String home, String saver, Set<String> stockPackages) {
        if (ours(pkg, cls, home, saver)) return true;
        return was && stockPackages.contains(pkg) && nameless(cls);
    }

    /** a window without its own name: a first empty frame, or a part that lies over the page already there */
    static boolean nameless(String cls) { return cls == null || cls.startsWith("android."); }

    /**
     * R-610, R-1941: the TV's home came while our home's word was still on its way ({@code waiting}): is it still the one to look at again when the word comes? Yes from its home screen on, also
     * through the nameless windows that home then puts over itself ({@code same}: of the package in front before). Any page of it with another name ends it («who is watching» after a start), and so does an app.
     */
    static boolean early(boolean was, boolean waiting, boolean homeScreen, boolean same, String cls) { return waiting && (homeScreen || was && same && nameless(cls)); }

    /**
     * R-1945: ours was to be brought over the TV's home ({@code bring}) and no other window came since: that home is still in front. While our home is being installed again there is nothing to
     * bring, and the TV's home gives no new window afterwards; so ours is brought once more when the install is over. Another page of that home, an app, or a home the person asked for ends it.
     */
    boolean missed(boolean was, boolean bring, boolean homeScreen, boolean same, String cls, long now) { return bring || was && same && (homeScreen || nameless(cls)) && !leftAlone(now); }

    /** the look found {@code top} in front though as far as we were told ({@link #toldOurs}) ours is: the TV's home nobody told us about; never while the person asked for it */
    boolean untold(boolean on, boolean oursChosen, boolean toldOurs, String top, Set<String> stockPackages, long now) {
        return on && oursChosen && toldOurs && top != null && stockPackages.contains(top) && now >= openingUntil && now >= pausedUntil;
    }

    /** R-629: the person asked for the TV's own home from our own page: it is no fight, so it stays as in a pause */
    void aside(long now) { pausedUntil = now + PAUSE_MS; openingUntil = now + OPENING_MS; }

    /**
     * #92: the window through which Google's voice opens Google TV's home («افتح يوتيوب», a search): it comes just before that home's own screen, which then shows the
     * answer (on a TCL 65Q6C, G08, Android 14: 0.5 s and 0.15 s before). The Home key does not go through it.
     */
    static boolean answer(String pkg, String cls) {
        return "com.google.android.apps.tv.launcherx".equals(pkg) && "com.google.apps.tiktok.nav.gateway.GatewayActivity".equals(cls);
    }

    /** #92: the home screen that comes next is the voice's answer, which the person asked for: left alone (no pause: after it every Home press is brought as before) */
    void answering(long now) { openingUntil = now + OPENING_MS; }

    boolean paused(long now) { return now < pausedUntil; }
    /** R-1941: in a pause, or the TV's home coming up is one the person asked for (our own page, a voice answer): not looked at again either when our home's word comes */
    boolean leftAlone(long now) { return now < pausedUntil || now < openingUntil; }

    /**
     * 4.4 beta 2: the person's home is ours: Android's HOME resolver names ours, OR our home says it holds the HOME role. On a Google TV whose own home
     * stays on, the resolver names Google TV's home the default even while the role is ours (the owner's TV: launcherx isDefault, priority 2), so the
     * resolver alone said «not ours» there. An unknown or missing answer from our home is not «ours».
     */
    static boolean oursChosen(String resolvedPkg, String roleAnswer, String ours) {
        return (ours != null && ours.equals(resolvedPkg)) || ExtrasWords.ROLE_OURS.equals(roleAnswer);
    }

    /**
     * 4.4 beta 2 (the tester's first Home after an update): our home was replaced (installed again). The windows of the install (ours gone a moment, the
     * stock home shown by Android meanwhile) are no fight of a firmware: the pause and the counted bursts they left are let go.
     */
    void reset() {
        pausedUntil = 0;   // R-1945: openingUntil stays, it is no fight: the TV's home the person asked for (a voice answer, our own page) may still be on its way
        lastBurst = 0;
        java.util.Arrays.fill(brings, 0);
        java.util.Arrays.fill(lookBrings, 0);
    }

    /** the packages of the stock homes' HOME activities ("package/class") */
    static Set<String> packages(Set<String> stockHomes) {
        Set<String> out = new java.util.HashSet<>();
        if (stockHomes != null) for (String s : stockHomes) { int i = s.indexOf('/'); if (i > 0) out.add(s.substring(0, i)); }
        return out;
    }

    /**
     * 4.4 (step 86 B): is this window of a stock home its HOME screen? Its HOME activity (or the alias's real one), or, on Google TV, any of its
     * activities named …HomeActivity (launcherx shows Home through more than one: the role went back to it and the add-on never answered). A window of
     * the stock home that is not a home screen («Your apps», its search, its settings) is left alone.
     */
    static boolean homeScreen(String pkg, String cls, Set<String> stockHomes) {
        if (pkg == null || cls == null || stockHomes == null) return false;
        if (stockHomes.contains(pkg + "/" + cls)) return true;
        if (!packages(stockHomes).contains(pkg)) return false;
        String simple = cls.substring(cls.lastIndexOf('.') + 1);
        return cls.startsWith(pkg + ".") && simple.endsWith("HomeActivity");
    }
}
