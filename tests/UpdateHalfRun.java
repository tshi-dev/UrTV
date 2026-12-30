package sa.urtv.home;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import sa.urtv.home.phone.UpdateAsk;
import sa.urtv.home.phone.UpdateOrder;
import sa.urtv.home.phone.UpdateRules;

/** R-1550..R-1556: an update that stopped half way is finished (UpdateNoticeRule.half/finishDue, UpdateAsk, UpdateOrder.left). */
public final class UpdateHalfRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }

    public static void main(String[] a) {
        int H = UpdateNoticeRule.HOME, S = UpdateNoticeRule.SAVER, E = UpdateNoticeRule.EXTRAS, R = UpdateNoticeRule.RESCUE;
        // half(home, saver, extras, rescue, newest, extrasOut, rescueOut)
        check("R-1552 half: Downloader brought the home alone: the screensaver, the add-on and the rescue are left", UpdateNoticeRule.half(700, 650, 650, 650, 700, false, false) == (S | E | R));
        check("R-1552 half: the screensaver went on, the home did not (a «no» to the second question)", UpdateNoticeRule.half(650, 700, 0, 0, 700, false, false) == H);
        check("R-1552 half: all of one build is a new release, not a half update, however old", UpdateNoticeRule.half(650, 650, 650, 650, 700, false, false) == 0);
        check("R-1552 half: all at the release: nothing left; an app that is not installed never counts", UpdateNoticeRule.half(700, 700, 0, 0, 700, false, false) == 0);
        check("R-1552 half: apart, and a newer release came meanwhile: everything behind it is brought", UpdateNoticeRule.half(700, 650, 0, 0, 710, false, false) == (H | S));
        check("R-1554 half: the release is not known, or has nothing newer for the app that is behind: no offer that cannot be kept", UpdateNoticeRule.half(700, 650, 0, 0, 0, false, false) == 0 && UpdateNoticeRule.half(700, 650, 0, 0, 650, false, false) == 0);
        check("R-1554 half: a release without the add-on's or the rescue's file (R-288): they are never left over", UpdateNoticeRule.half(700, 700, 650, 650, 700, true, true) == 0 && UpdateNoticeRule.half(700, 700, 650, 650, 700, true, false) == R);
        check("R-1554 half: no screensaver installed: its own page asks for it, not this", UpdateNoticeRule.half(700, 0, 0, 0, 700, false, false) == 0);
        // finishDue(half, newest, stoppedFor, quietDay, seenDay, today)
        check("R-1552 offer: half: offered; whole: not", UpdateNoticeRule.finishDue(S, 700, 0, 0, 0, 20) && !UpdateNoticeRule.finishDue(0, 700, 0, 0, 0, 20));
        check("R-1552 offer: once in a home's start, «لاحقاً» quiet until the next day, not for 3 days", !UpdateNoticeRule.finishDue(S, 700, 0, 0, 20, 20) && !UpdateNoticeRule.finishDue(S, 700, 0, 20, 0, 20) && UpdateNoticeRule.finishDue(S, 700, 0, 20, 20, 21));
        check("R-1552 offer: a clock gone back does not silence it", UpdateNoticeRule.finishDue(S, 700, 0, 25, 0, 20));
        check("R-1554 offer: it failed for this build: never again for it; a newer release is offered", !UpdateNoticeRule.finishDue(S, 700, 700, 0, 0, 20) && UpdateNoticeRule.finishDue(S | H, 710, 700, 0, 0, 20));
        check("R-1554 the ordinary card keeps quiet too once the finish failed for this build, but never about the home itself", UpdateNoticeRule.hushed(S, 700, 700) && !UpdateNoticeRule.hushed(S | H, 700, 700) && !UpdateNoticeRule.hushed(S, 710, 700) && !UpdateNoticeRule.hushed(0, 700, 700));
        for (String w : new String[] {"other_key", "other_app", "unsigned", "not_newer", "blocked", "conflict", "incompatible", "invalid", "installer", "failed", "nothing"})
            check("R-1554 «" + w + "» cannot get better by asking again: the offer stops for this build", UpdateNoticeRule.lasting(w));
        for (String w : new String[] {"download", "network", "space", "storage", "exception", "record", "unreadable", "declined", "permission_screen", "", null})
            check("R-1554 «" + w + "» may be fine tomorrow: the offer is only quiet for the day", !UpdateNoticeRule.lasting(w));
        // R-1734: byLink(home, saver, extras, rescue, official), partsFrom(channel, home, official, beta)
        check("R-1734 urtv.tv/apkbeta brought the home alone over 4.3.8: the rest comes from the beta", UpdateRules.byLink(776, 737, -1, -1, 737) && UpdateRules.byLink(776, 776, 737, 737, 737));
        check("R-1734 all of one build: the person's own word counts again («النسخ التجريبية» off stays off)", !UpdateRules.byLink(776, 776, 776, 776, 737) && !UpdateRules.byLink(776, 776, -1, -1, 737));
        check("R-1734 the official release is as new as this home, or was not read: from there, as always", !UpdateRules.byLink(776, 737, 737, 737, 776) && !UpdateRules.byLink(776, 737, 737, 737, 800) && !UpdateRules.byLink(776, 737, 737, 737, -1) && !UpdateRules.byLink(776, 737, 737, 737, 0));
        check("R-1734 the screensaver alone came from the beta, or a newer one than the home: the home follows it", UpdateRules.byLink(737, 776, -1, -1, 737) && UpdateRules.byLink(776, 780, -1, -1, 737));
        check("R-1734 no other app is there: nothing to bring by the link (its own page does)", !UpdateRules.byLink(776, -1, 0, -1, 737));
        check("R-1734 a part that is not there yet: a beta's home takes it from the beta, an official home from the official release", UpdateRules.partsFrom("latest", 776, 737, 776).equals("beta") && UpdateRules.partsFrom("latest", 737, 737, 776).equals("latest"));
        check("R-1734 the switch on: the newer of both; an old beta never beats the official release", UpdateRules.partsFrom("beta", 737, 737, 776).equals("beta") && UpdateRules.partsFrom("beta", 790, 790, 776).equals("latest") && UpdateRules.partsFrom("latest", 795, 790, 776).equals("latest"));
        check("R-1734 no answer from a release: the person's own channel; the test channel stays", UpdateRules.partsFrom("latest", 776, -1, 776).equals("latest") && UpdateRules.partsFrom("beta", 776, 737, -1).equals("beta") && UpdateRules.partsFrom("next", 776, 737, 776).equals("next"));
        for (String ch : new String[] {"latest", "beta", "next", "???", null})
            check("R-1734 the second part's file of the channel " + ch, SaverInstallRule.urlFor(ch).equals(UpdateRules.baseFor(ch) + "urtv-screensaver.apk") && UpdateRules.isReleaseUrl(SaverInstallRule.urlFor(ch)));
        long day = 24 * 3600_000L;
        check("R-1552 the day is the TV's own, by its time zone", UpdateNoticeRule.day(10 * day - 1, 3 * 3600_000) == 10 && UpdateNoticeRule.day(10 * day - 1, 0) == 9);
        // mustRead(home, saver, extras, rescue, newest)
        check("R-1552 the kept answer of the release is older than what is installed (Downloader was faster) and the apps differ: read now, not in 6 hours", UpdateNoticeRule.mustRead(700, 650, 0, 0, 650) && UpdateNoticeRule.mustRead(700, 650, 0, 0, 0));
        check("R-1552 no early read when the apps are the same, or the release is known", !UpdateNoticeRule.mustRead(700, 700, 0, 0, 650) && !UpdateNoticeRule.mustRead(700, 650, 0, 0, 700));
        check("R-1588 the home behind one of the others counts too, whichever that is", UpdateNoticeRule.mustRead(650, 650, 700, 0, 650) && UpdateNoticeRule.mustRead(650, 0, 0, 700, 650) && !UpdateNoticeRule.mustRead(650, 650, 700, 0, 700) && !UpdateNoticeRule.mustRead(650, 650, 0, 0, 0));

        // openIn(known, everOpened, frontOpens, backSinceOpened, askedAgo, backAgo): ms until Android's question is opened by itself, -1: not by itself
        check("R-1551 the box says which app it is for two seconds before Android's question covers it", UpdateAsk.openIn(true, false, 0, false, 500, 9000) == 1500 && UpdateAsk.openIn(true, false, 0, false, 5000, 9000) == 0);
        check("R-1553 a question asked from the background and lost is opened as the page comes back, after the time an answer on its way needs", UpdateAsk.openIn(true, true, 0, true, 60_000, 0) == 1500 && UpdateAsk.openIn(true, true, 0, true, 60_000, 1500) == 0);
        check("R-1553 Home was pressed on the question: opened again once as the page comes back", UpdateAsk.openIn(true, true, 1, true, 60_000, 2000) == 0);
        check("R-1553 never a loop: after the second time only the button opens it", UpdateAsk.openIn(true, true, 2, true, 60_000, 2000) == -1);
        check("R-1553 while the question is only just opened, a redraw does not open a second one", UpdateAsk.openIn(true, true, 1, false, 60_000, 2000) == -1);
        check("R-1553 no question waiting: nothing", UpdateAsk.openIn(false, false, 0, false, 9000, 9000) == -1);
        check("R-1550 Android 12 is the first that can be asked not to ask", !UpdateAsk.mayBeSilent(30) && UpdateAsk.mayBeSilent(31) && UpdateAsk.mayBeSilent(34));
        check("R-1550 our own replace without a question: 12 to 16 (Android 17 wants target 35, ours is 34: it asks)", !UpdateAsk.selfSilent(30, 34) && UpdateAsk.selfSilent(31, 34) && UpdateAsk.selfSilent(36, 34) && !UpdateAsk.selfSilent(37, 34) && UpdateAsk.selfSilent(37, 35) && !UpdateAsk.selfSilent(38, 35));
        check("R-1555 a replace nobody has to confirm waits for the adhan, at most 6 minutes", UpdateAsk.waitsForAdhan(true, 0) && !UpdateAsk.waitsForAdhan(false, 0) && !UpdateAsk.waitsForAdhan(true, 6 * 60_000L));

        Map<String, Long> have = new LinkedHashMap<>();
        have.put(UpdateOrder.LAUNCHER, 650L); have.put(UpdateOrder.SAVER, 700L); have.put(UpdateOrder.RESCUE, 650L);
        check("R-1553 what is left is named, the home too, in the order it is installed", UpdateOrder.left(have, 700).equals(Arrays.asList(UpdateOrder.RESCUE, UpdateOrder.LAUNCHER)));
        have.put(UpdateOrder.SAVER, 650L);
        check("R-1553 every app is behind: a new release, nothing is «left»", UpdateOrder.left(have, 700).isEmpty());
        have.put(UpdateOrder.SAVER, 720L);
        check("R-1586 «this very build» is that build, not a newer one", !UpdateOrder.has(have, 700) && UpdateOrder.has(have, 720) && UpdateOrder.has(have, 650));
        check("R-1586 a file older than the release's build: the release is only half there, also where it is just what is installed", "mixed".equals(UpdateRules.ofRelease(null, 680, 700)) && "mixed".equals(UpdateRules.ofRelease("not_newer", 650, 700)));
        check("R-1586 the release's own build, or a higher one, is fine; another word stays; it is tried again tomorrow", UpdateRules.ofRelease(null, 700, 700) == null && UpdateRules.ofRelease(null, 701, 700) == null
            && "not_newer".equals(UpdateRules.ofRelease("not_newer", 700, 700)) && "other_key".equals(UpdateRules.ofRelease("other_key", 1, 700)) && !UpdateNoticeRule.lasting("mixed"));
        check("R-1587 an answer of another session, or of none, is not ours; Android's own number must agree where it says one", UpdateRules.sameSession(9, 9, 9) && UpdateRules.sameSession(9, 9, -1) && !UpdateRules.sameSession(9, 8, 8) && !UpdateRules.sameSession(9, 9, 8)
            && !UpdateRules.sameSession(-1, -1, -1) && !UpdateRules.sameSession(9, -1, -1));
        check("R-1588 the beta with a «لاحقاً»: the home speaks of the official build; a newer beta, and any official build, as before", UpdateRules.kept(700, 650, 700) == 650 && UpdateRules.kept(710, 650, 700) == 710 && UpdateRules.kept(700, 700, 700) == 700
            && UpdateRules.kept(700, 650, -1) == 700 && UpdateRules.kept(700, 0, 700) == 0);
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
