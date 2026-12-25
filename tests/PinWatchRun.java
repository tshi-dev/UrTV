package sa.urtv.home;

import java.util.Arrays;
import java.util.Collections;

/** For tests/pin_watch_test.py: PinWatch, the family PIN for a locked app that came to the front by any way (4.4), one "PASS|FAIL name" line per check. */
public final class PinWatchRun {
    static final String YT = "com.google.android.youtube.tv", NF = "com.netflix.ninja", SET = "com.android.tv.settings";

    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    private static PinWatch watch(String... locked) {
        PinWatch w = new PinWatch();
        w.locked(Arrays.asList(locked), SET);
        return w;
    }

    public static void main(String[] args) {
        PinWatch w = watch();
        ok("no lock: off, and nothing asked", !w.on() && w.window(YT) == PinWatch.NOTHING);
        w = watch("sa.urtv.rescue", "sa.urtv.screensaver", SET, "com.android.settings", "com.google.android.packageinstaller", "com.google.android.permissioncontroller");
        ok("the rescue, our own apps, the settings and Android's install and permission screens are never held back", !w.on());
        w = watch(YT);
        ok("on with one locked app", w.on());
        ok("an app that is not locked is not asked about", w.window(NF) == PinWatch.NOTHING);
        ok("a locked one is asked about once, not for its next windows", w.window(YT) == PinWatch.ASK && w.window(YT) == PinWatch.NOTHING);
        ok("it needs the PIN: our home is brought", w.answer(YT, w.visit(), true, 0) == PinWatch.BRING);
        w.home();
        ok("the PIN was right: the home opens it, and it stays", w.window(YT) == PinWatch.ASK && w.answer(YT, w.visit(), false, 5000) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);
        ok("another app and back: the home is asked, it still knows, and nothing is asked of the person", w.window(NF) == PinWatch.NOTHING && w.window(YT) == PinWatch.ASK
            && w.answer(YT, w.visit(), false, 6000) == PinWatch.NOTHING && w.window(YT) == PinWatch.NOTHING);
        ok("the home's process ended meanwhile: the next visit needs the PIN, this one is left alone", w.again(YT, w.visit()) == PinWatch.NOTHING && w.window(NF) == PinWatch.NOTHING
            && w.window(YT) == PinWatch.ASK && w.answer(YT, w.visit(), true, 7000) == PinWatch.BRING);
        w.home();
        ok("after our home it is asked about again", w.window(YT) == PinWatch.ASK);

        w = watch(YT);
        w.window(YT);
        ok("the home does not answer: nothing is done but the word", w.answer(YT, w.visit(), null, 0) == PinWatch.NO_ANSWER);
        ok("... and the look a moment later may ask once more", w.again(YT, w.visit()) == PinWatch.ASK);
        w.window(NF);
        ok("an answer that comes after the app left does nothing", w.answer(YT, w.visit(), true, 0) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);

        // no loop: an app that comes back by itself each time
        w = watch(YT);
        int brings = 0, waits = 0;
        for (int t = 0; t < 7000; t += 500) {
            if (w.window(YT) != PinWatch.ASK) continue;
            int d = w.answer(YT, w.visit(), true, t);
            if (d == PinWatch.BRING) brings++;
            if (d == PinWatch.WAIT) waits++;
            w.home();
        }
        ok("an app that starts itself again: three brings in 8 seconds, then a pause", brings == PinWatch.MAX_BRINGS && waits > 0);
        w.window(YT);
        ok("after the 8 seconds it is held back again", w.answer(YT, w.visit(), true, 9000) == PinWatch.BRING);

        // our home never gets to the front
        w = watch(YT);
        w.window(YT);
        int last = 0, n = 0;
        for (long t = 0; t < 600_000; t += 1500) { if (w.again(YT, w.visit()) != PinWatch.ASK) break; last = w.answer(YT, w.visit(), true, t); if (last == PinWatch.BRING) n++; if (last == PinWatch.STUCK) break; }
        ok("our home never comes: it ends after three", last == PinWatch.STUCK && n == PinWatch.STUCK_MAX);
        w.window(NF);
        ok("... until the app leaves and comes back", w.window(YT) == PinWatch.ASK);

        w = watch(YT);
        w.window(YT);
        w.locked(Collections.<String>emptyList(), SET);
        ok("the lock went meanwhile (no PIN any more): nothing", !w.on() && w.answer(YT, w.visit(), true, 0) == PinWatch.NOTHING);
        w = watch(YT);
        w.window(YT);
        w.answer(YT, w.visit(), false, 0);
        w.locked(Collections.<String>emptyList(), SET);
        w.locked(Arrays.asList(YT), SET);
        ok("locked again: what was open before is asked about, at its next window", w.window(YT) == PinWatch.ASK);

        // each stay in front is its own (Codex, 22 December): an answer of the visit before is not for this one
        w = watch(YT);
        w.window(YT);
        int first = w.visit();
        w.window(NF);
        ok("the same app again is another visit, asked about again", w.window(YT) == PinWatch.ASK && w.visit() != first);
        ok("a late answer of the visit before opens nothing, brings nothing", w.answer(YT, first, false, 0) == PinWatch.NOTHING && w.answer(YT, first, true, 0) == PinWatch.NOTHING
            && w.again(YT, w.visit()) == PinWatch.ASK);
        ok("... nor its second look", w.again(YT, first) == PinWatch.NOTHING);
        ok("this visit's own answer opens it", w.answer(YT, w.visit(), false, 0) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);

        // the PIN's word ends with the screen, and with the app itself
        first = w.visit();
        w.sleep();
        ok("the screen went off: an answer on its way is dropped", w.answer(YT, first, false, 0) == PinWatch.NOTHING);
        ok("... and the app in front when it comes on is asked about", w.window(YT) == PinWatch.ASK);
        w.ended(w.unsure());
        w.answer(YT, w.visit(), false, 0);
        w.replaced(NF);
        ok("another app installed: nothing changes", w.window(YT) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);
        w.replaced(YT);
        ok("the app itself installed again: asked about", w.window(YT) == PinWatch.ASK);

        // the home must say that it closed what was open
        w = watch(YT);
        w.window(YT);
        w.answer(YT, w.visit(), false, 0);
        ok("nothing to confirm while nothing ended", w.unsure() == 0);
        w.sleep();
        int end = w.unsure();
        w.window(YT);
        ok("no word that the session ended (no answer, an older home): its yes is not believed, the PIN is asked", end != 0 && w.answer(YT, w.visit(), false, 20_000) == PinWatch.BRING);
        w.ended(end);
        w.home();
        ok("our home came to the front (it closes them itself), the PIN was right: open, and not asked twice", w.unsure() == 0 && w.window(YT) == PinWatch.ASK
            && w.answer(YT, w.visit(), false, 25_000) == PinWatch.NOTHING && w.window(YT) == PinWatch.NOTHING);
        w.sleep();
        end = w.unsure();
        w.sleep();
        w.ended(end);
        ok("a word for an earlier end is not for a later one", w.unsure() != 0);
        w.ended(w.unsure());
        w.window(YT);
        ok("confirmed: the home's answer counts again", w.answer(YT, w.visit(), false, 40_000) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);
        w = watch(YT, NF);
        w.window(YT);
        w.answer(YT, w.visit(), false, 0);
        w.replaced(NF);
        ok("another locked app updated during a film: the film goes on", w.window(YT) == PinWatch.NOTHING && w.again(YT, w.visit()) == PinWatch.NOTHING);
        w = watch(YT);
        w.window(YT);
        int wk = w.woke();
        ok("the screen came on: a look of this wake, and the app in front is asked about", w.still(wk) && w.window(YT) == PinWatch.ASK);
        w.sleep();
        ok("off again before the look: it is not done", !w.still(wk));
        int wk2 = w.woke();
        ok("... nor at the next wake, which has its own", !w.still(wk) && w.still(wk2));
        ok("it knows its locked apps", w.locks(YT) && !w.locks(NF));
    }
}
