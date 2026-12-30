package sa.urtv.home;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import android.content.Context;
import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateChannel;
import sa.urtv.home.phone.UpdateOrder;

/**
 * R-1800..R-1806 for tests/update_source_test.py: the home's real notice (UpdateNotice, UpdateFinish, UpdateNoticeRule), the real channel (UpdateChannel, UpdateSource, UpdateRules), the
 * updater's own way to its release and the strip's own methods (cut out of the source) over a pretend TV (Tv) and pretend releases (Hub). Apps and releases change between the looks.
 */
public final class UpdateSourceRun {
    static int failed;
    static void check(String name, boolean ok, Object got) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + got)); if (!ok) failed++; }

    static final String H = UpdateOrder.LAUNCHER, S = UpdateOrder.SAVER, E = UpdateOrder.EXTRAS, R = UpdateOrder.RESCUE;
    static final long MIN = 60_000L;
    static Context c = new Context();

    /** a TV with these builds (0: not there), the switch, the official release and the beta's (0: there is none); a new process */
    static void tv(int home, int saver, int extras, int rescue, String word, int official, int beta) {
        Tv.reset();
        put(home, saver, extras, rescue);
        Tv.word = word;
        Hub.reset();
        Hub.build("apk-latest", official); Hub.build("apk-beta", beta);
        for (String f : new String[] {"urtv-extras.apk", "urtv-rescue.apk"}) { Hub.files.add("apk-latest/" + f); Hub.files.add("apk-beta/" + f); }
        PhoneUpdater.newProcess();
        look(true);
    }
    static void put(int home, int saver, int extras, int rescue) { for (Object[] a : new Object[][] {{H, home}, {S, saver}, {E, extras}, {R, rescue}}) if ((int) a[1] > 0) Tv.apps.put((String) a[0], (Integer) a[1]); else Tv.apps.remove(a[0]); AskOnce.PACKAGES.forget(); }

    /** the home's look at the releases; anew: whatever the clock says. What was asked is in Hub.asked */
    static boolean look(boolean anew) {
        if (anew) for (String k : new ArrayList<>(Tv.numbers.keySet())) if (k.startsWith("update_notice/at_")) Tv.numbers.remove(k);
        Hub.asked.clear();
        UpdateNotice.checkIfDue(c, null);
        for (int i = 0; i < 400; i++) {
            boolean on = false;
            for (Thread t : Thread.getAllStackTraces().keySet()) on |= t.getName().equals("update-notice");
            if (!on) break;
            try { Thread.sleep(5); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
        return !Hub.asked.isEmpty();
    }
    static int asked(String what) { int n = 0; for (String s : Hub.asked) if (s.equals(what)) n++; return n; }
    static String update() { Hub.asked.clear(); return PhoneUpdater.pick(c); }
    static String said() { return UpdateChannel.cached() + " " + UpdateNotice.release(c) + " " + UpdateNotice.wanted(c) + " " + UpdateFinish.line(c, Tv.now); }
    static String speaks(boolean wanted) { return said() + (wanted == UpdateNotice.wanted(c) ? "" : " (wrong)"); }

    public static void main(String[] a) {
        no();
        optional();
        official();
        again();
        once();
        probe();
        seen();
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }

    /** 1 */
    static void no() {
        tv(776, 737, 0, 0, "latest", 737, 780);
        check("R-1734 the home came by the link: the notice and the updater take the beta", said().startsWith("beta 780 true") && update().equals("beta 780"), said() + " / " + update());
        PhoneUpdater.say(c, 780);
        look(true);
        check("a «no» to 780 holds while none of our apps is of 780", !UpdateNotice.wanted(c) && update().equals("latest 737"), said() + " / " + update());
        for (String who : new String[] {S, E, R, H}) {
            tv(776, 776, 776, 776, "latest", 737, 780);
            PhoneUpdater.say(c, 780);
            Tv.apps.put(who, 780); AskOnce.PACKAGES.forget();
            boolean held = PhoneUpdater.betaDeclined(c) == 780;
            look(true);
            check("R-1801 the «no» to 780 is over once " + who + " is of 780: the rest follows, in the notice and in the updater", held && PhoneUpdater.betaDeclined(c) == -1 && said().startsWith("beta 780 true") && update().equals("beta 780"), said() + " / " + update());
        }
        tv(776, 776, 0, 0, "latest", 737, 780);
        PhoneUpdater.say(c, 780);
        Tv.apps.put(S, 781);
        UpdateChannel.read(c);   // the home's own background read, no look at the releases yet
        check("R-1801 a newer app ends it too, already at the home's own background read", PhoneUpdater.betaDeclined(c) == -1, PhoneUpdater.betaDeclined(c));
        int before = Tv.packageAsks;
        PhoneUpdater.say(c, 790);
        PhoneUpdater.betaDeclined(c);
        check("R-1801 the question on the UI thread reads the kept number and asks the TV for no app", Tv.packageAsks == before && PhoneUpdater.betaDeclined(c) == 790, Tv.packageAsks - before);
        Tv.apps.put(S, 789);
        look(true);
        check("R-1801 an app below that build does not end it", PhoneUpdater.betaDeclined(c) == 790, PhoneUpdater.betaDeclined(c));
    }

    /** 2 */
    static void optional() {
        tv(776, 776, 737, 0, "latest", 737, 776);
        check("the add-on behind, the beta has its file: brought", said().startsWith("beta 776 true") && update().equals("beta 776"), said());
        Hub.files.remove("apk-beta/urtv-extras.apk");
        look(true);
        check("R-1802 the beta has no file for the add-on: the switch counts, nothing is offered", said().equals("latest 737 false null") && update().equals("latest 737"), said() + " / " + update());
        Hub.build("apk-beta", 780);
        look(true);
        check("R-1802 and a later beta is not offered to a TV whose switch is off", said().equals("latest 737 false null") && update().equals("latest 737"), said() + " / " + update());
        tv(776, 776, 0, 737, "latest", 737, 780);
        Hub.files.remove("apk-beta/urtv-rescue.apk");
        look(true);
        check("R-1802 the same for the rescue", said().equals("latest 737 false null") && update().equals("latest 737"), said() + " / " + update());
        tv(776, 737, 737, 0, "latest", 737, 776);
        Hub.files.remove("apk-beta/urtv-extras.apk");
        look(true);
        check("R-1802 the screensaver is behind as well: the beta brings it all the same", said().startsWith("beta 776 true") && update().equals("beta 776"), said() + " / " + update());
        put(776, 776, 737, 0);
        UpdateChannel.read(c);
        check("R-1802 the screensaver has come: over at once, without a new look at the releases", UpdateChannel.cached().equals("latest"), UpdateChannel.cached());
        tv(776, 776, 737, 0, "beta", 737, 780);
        Hub.files.remove("apk-beta/urtv-extras.apk");
        look(true);
        check("the switch on: the person's word, whatever file is missing", said().startsWith("beta 780 true") && update().equals("beta 780"), said() + " / " + update());
    }

    /** 3 */
    static void official() {
        tv(776, 737, 0, 0, "latest", 737, 776);
        Hub.build("apk-latest", 780); Hub.build("apk-beta", 800);
        String up = update();
        check("R-1803 the official 780 has reached the home's 776, the beta is 800: the updater brings 780", up.equals("latest 780"), up);
        tv(776, 737, 0, 0, "latest", 737, 776);
        Hub.build("apk-latest", 780); Hub.build("apk-beta", 800);
        look(true);
        check("R-1803 and so does the notice, in the same look", said().startsWith("latest 780 true"), said());
        tv(776, 737, 0, 0, "latest", 737, 776);
        Hub.build("apk-latest", 776); Hub.build("apk-beta", 800);
        look(true);
        check("R-1803 the official release is the home's own build: the screensaver from there", said().startsWith("latest 776 true") && update().equals("latest 776"), said() + " / " + update());
        put(776, 776, 0, 0);
        look(true);
        check("R-1803 all of one build and official: quiet, no beta", said().equals("latest 776 false null") && asked("apk-beta/version.txt") == 0, said() + Hub.asked);
        tv(737, 737, 0, 0, "latest", 737, 780);
        check("the official release whole, the switch off: the beta is not even asked", said().equals("latest 737 false null") && asked("apk-beta/version.txt") == 0, said() + Hub.asked);
        tv(776, 776, 0, 0, "next", 737, 780);
        Hub.build("apk-next", 799);
        look(true);
        check("the test channel reads its own release only", said().startsWith("next 799 true") && Hub.asked.equals(Arrays.asList("apk-next/version.txt")) && update().equals("next 799"), said() + Hub.asked);
    }

    /** 4 */
    static void again() {
        tv(776, 737, 0, 0, "latest", 737, 776);
        Hub.down.add("apk-beta");
        look(true);   // begins on the official word
        check("R-1804 the beta did not answer: the offer stays, and the updater does not take the official 737 for it", said().startsWith("beta 776 true") && update().equals("beta -1"), said() + " / " + update());
        check("R-1804 the beta did not answer: not again before half an hour", passes(29 * MIN) == false, Hub.asked);
        check("R-1804 …but then", passes(2 * MIN), Hub.asked);
        check("R-1804 the next one begins with the link known and fails too: in half an hour again, not in 6", !passes(29 * MIN) && passes(2 * MIN) && asked("apk-beta/version.txt") == 1, Hub.asked);
        Hub.down.clear();
        check("R-1804 it answers: 6 hours", passes(31 * MIN) && !passes(5 * 60 * MIN) && passes(61 * MIN), Hub.asked);
        tv(737, 737, 0, 0, "beta", 737, 0);
        check("R-1804 the switch on and no beta release there: 6 hours, not every half hour for ever", !passes(5 * 60 * MIN) && passes(61 * MIN), Hub.asked);
        tv(776, 737, 0, 0, "latest", 737, 0);
        look(false);   // the one early look of a process (UpdateFinish.readNow): the home is newer than the only release there
        check("R-1804 the link and no beta release there: the same", !passes(5 * 60 * MIN) && passes(61 * MIN) && UpdateChannel.cached().equals("latest"), Hub.asked);
        tv(737, 737, 0, 0, "beta", 737, 780);
        Hub.down.add("apk-beta");
        look(true);
        check("R-1804 the switch on, the beta without an answer, the official one there: as before, 6 hours", !passes(5 * 60 * MIN), Hub.asked);
        tv(737, 737, 0, 0, "latest", 737, 0);
        Hub.down.add("apk-latest");
        look(true);
        check("R-1690 no line: half an hour", !passes(29 * MIN) && passes(2 * MIN), Hub.asked);
    }
    /** time goes on; true: the home looked again */
    static boolean passes(long ms) { Tv.now += ms; System.out.print(""); return look(false); }

    /** 7 */
    static void once() {
        tv(776, 737, 0, 0, "latest", 737, 776);
        check("R-1806 by the link: each number once in the notice", asked("apk-latest/version.txt") == 1 && asked("apk-beta/version.txt") == 1, Hub.asked);
        update();
        check("R-1806 and once in the updater", asked("apk-latest/version.txt") == 1 && asked("apk-beta/version.txt") == 1, Hub.asked);
        look(true);
        check("R-1806 with the link known already: the same", asked("apk-latest/version.txt") == 1 && asked("apk-beta/version.txt") == 1, Hub.asked);
        tv(776, 776, 737, 737, "latest", 737, 776);
        check("R-1806 the optional files are looked for once each", asked("apk-beta/urtv-extras.apk") == 1 && asked("apk-beta/urtv-rescue.apk") == 1 && Hub.asked.size() == 4, Hub.asked);
        tv(737, 737, 0, 0, "beta", 737, 780);
        check("R-1806 the switch on: the same", asked("apk-latest/version.txt") == 1 && asked("apk-beta/version.txt") == 1, Hub.asked);
    }

    /** 6 */
    static void probe() {
        tv(776, 776, 737, 0, "latest", 737, 776);
        Hub.files.remove("apk-beta/urtv-extras.apk");
        Hub.page = 40_000;   // GitHub's 404 page is as long as it likes
        look(true);
        check("R-1805 a 404 whose page is long is a 404", said().equals("latest 737 false null"), said());
        check("R-1805 nothing of an answer's words is read for it", Hub.read == 0, Hub.read);
    }

    /** 5: Strip is the home's own methods */
    static void seen() {
        Strip s = new Strip();
        tv(737, 737, 0, 0, "latest", 776, 0);   // a new release: the ordinary card
        s.scrollY = 400;
        s.tick();
        check("R-1807 the card under a scroll is there and not on the screen", s.nudgeIsUpdate && !s.nudgeIsFinish && s.nudge.getVisibility() == android.view.View.INVISIBLE, s);
        Tv.up += 60_000; s.tick(); s.leave();
        check("R-1807 so neither its hour nor its three days are used up", Tv.numbers.get("update_notice/card_target") == null && Tv.numbers.get("update_notice/pass_target") == null, Tv.numbers);
        s.scrollY = 400; s.tick(); s.scroll(0);
        check("R-1807, R-1826 the page comes back up: now it stands, and that is not «seen» yet", Long.valueOf(776).equals(Tv.numbers.get("update_notice/pass_target")) && Tv.numbers.get("update_notice/card_target") == null && s.nudge.getVisibility() == android.view.View.VISIBLE, Tv.numbers);
        Tv.up += 4000; s.scroll(500); Tv.up += 60_000; s.look(); s.scroll(0); Tv.up += 4000; s.look();
        check("R-1807, R-1826 the minute under the scroll is no part of the ten seconds", Tv.numbers.get("update_notice/card_target") == null, Tv.numbers);
        s.leave(); s.tick();
        check("R-1826 passed by: not again at once", !s.nudgeIsUpdate, s);
        Tv.now += 61 * MIN; s.tick();
        check("R-1826 an hour later it stands again", s.nudgeIsUpdate, s);
        Tv.up += 10_000; s.look();
        check("R-1826 ten seconds on the screen: seen", Long.valueOf(776).equals(Tv.numbers.get("update_notice/card_target")), Tv.numbers);
        s.scroll(500); s.tick(); s.scroll(0); s.tick();
        check("R-1807 it stays for the visit", s.nudgeIsUpdate, s);
        s.leave(); s.tick();
        check("R-1807 the next visit within three days has no card", !s.nudgeIsUpdate, s);

        tv(776, 737, 0, 0, "latest", 776, 0);   // half an update: «كمّل»
        s = new Strip();
        s.scrollY = 400; s.tick(); Tv.up += 60_000; s.tick(); s.leave();
        s.tick();
        check("R-1807 «كمّل» a minute under a scroll was not seen: it is offered at the next return", s.nudgeIsFinish && Tv.numbers.get("update_notice/card_target") == null, s + " " + Tv.numbers);
        s.scrollY = 0; s.tick(); Tv.up += 1000; s.scroll(400); Tv.up += 60_000; s.leave(); s.tick();
        check("R-1807 one second on the screen is not seen either", s.nudgeIsFinish, s);
        s.scrollY = 0; s.tick(); Tv.up += 2000; s.scroll(400); Tv.up += 9000; s.scroll(0); Tv.up += 2000; s.tick();
        check("R-1807 it does not go while one is there", s.nudgeIsFinish, s);
        s.leave(); s.tick();
        check("R-1807 twice two seconds is seen: not again today", !s.nudgeIsFinish, s);
        Tv.now += 24 * 60 * MIN; s.tick();
        check("R-1807 tomorrow it is", s.nudgeIsFinish, s);
        s.over = true; Tv.up += 100; s.tick(); Tv.up += 60_000; s.over = false; s.leave(); s.tick();
        check("R-1807 the time under a page of ours does not count", s.nudgeIsFinish, s);
        s.leave(); s.scroll(400); s.scroll(0); Tv.up += 60_000; s.tick(); s.leave(); s.tick();
        check("R-1807 nor the time behind another app", s.nudgeIsFinish, s);
        s.leave();

        tv(737, 737, 0, 0, "latest", 776, 0);
        s = new Strip();
        s.couch = new Object(); s.scrollY = 400; s.tick(); s.leave();
        check("R-1807 «كنبة»: its card has scrolled away with the row: not shown", Tv.numbers.get("update_notice/pass_target") == null, Tv.numbers);
        s.scrollY = 400; s.tick(); s.scroll(0);
        check("R-1807 «كنبة»: back at the top it is", Long.valueOf(776).equals(Tv.numbers.get("update_notice/pass_target")), Tv.numbers);
    }
}
