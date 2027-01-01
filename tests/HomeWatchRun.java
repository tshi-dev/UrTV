package sa.urtv.home;

import java.util.Collections;
import java.util.Set;

/** tests/extras_test.py runs this: HomeWatch, the Home button on a Google TV («إضافات تلفزيونك»). Prints one line per case: «ok …» or «BAD …». */
public final class HomeWatchRun {
    static int bad;
    static void check(String name, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + name); if (!ok) bad++; }

    public static void main(String[] a) {
        String lx = "com.google.android.apps.tv.launcherx", home = lx + ".home.HomeActivity";
        Set<String> stock = Collections.singleton(lx + "/" + home);
        HomeWatch w = new HomeWatch();
        check("the stock home's HOME screen comes up while ours is the chosen home: ours is brought back", w.decide(true, lx, home, stock, true, 1_000));
        check("the watch is off: nothing", !new HomeWatch().decide(false, lx, home, stock, true, 1_000));
        check("ours is not the chosen home (the person's choice): nothing", !new HomeWatch().decide(true, lx, home, stock, false, 1_000));
        check("another screen of the stock home (not its HOME activity): nothing", !new HomeWatch().decide(true, lx, lx + ".settings.SettingsActivity", stock, true, 1_000));
        check("another app: nothing", !new HomeWatch().decide(true, "com.netflix.ninja", "com.netflix.ninja.MainActivity", stock, true, 1_000));
        check("the window names no package or class: nothing", !new HomeWatch().decide(true, null, home, stock, true, 1_000) && !new HomeWatch().decide(true, lx, null, stock, true, 1_000));
        // 4.4 R2g (step 88, build 413 T2): a fight over OUR home: one burst (0.7 s) counts once; 6 bursts within 4 s pause the watch for 30 s
        HomeWatch k = new HomeWatch();
        boolean five = true;
        for (int i = 0; i < 5; i++) five &= k.decide(true, lx, home, stock, true, 10_000 + i * 750L);
        boolean sixth = k.decide(true, lx, home, stock, true, 13_750);
        check("a firmware fighting over ours: five bursts brought, the sixth within 4 s pauses the watch (the TV's home stays)", five && !sixth && k.paused(13_750));
        check("the window is 4 s", HomeWatch.WINDOW_MS == 4_000);
        check("while paused (30 s) a fight over ours is left", !k.decide(true, lx, home, stock, true, 13_750 + 20_000));
        check("while paused, the person's press over ANOTHER app is still brought (never counted)", k.decide(true, lx, home, stock, true, 13_750 + 20_000, false));
        check("after the 30 s: ours again", k.decide(true, lx, home, stock, true, 13_750 + HomeWatch.PAUSE_MS + 1));
        HomeWatch r = new HomeWatch();
        for (int i = 0; i < 6; i++) r.decide(true, lx, home, stock, true, 200_000 + i * 750L);
        boolean wasPaused = r.paused(204_000);
        r.reset();
        String LX = "com.google.android.apps.tv.launcherx", OURS = "sa.urtv.home";
        check("4.4 beta 2, a fake resolver: Google TV's home named the default while our home holds the role (the owner's TV): ours", HomeWatch.oursChosen(LX, ExtrasWords.ROLE_OURS, OURS));
        check("4.4 beta 2, a fake resolver: Google TV's home named and the role not ours: not ours (the person's choice is left)", !HomeWatch.oursChosen(LX, ExtrasWords.ROLE_NOT, OURS));
        check("4.4 beta 2, a fake resolver: no answer from our home or Android 9: the resolver decides", !HomeWatch.oursChosen(LX, null, OURS) && !HomeWatch.oursChosen(LX, ExtrasWords.ROLE_UNKNOWN, OURS)
            && HomeWatch.oursChosen(OURS, null, OURS) && HomeWatch.oursChosen(OURS, ExtrasWords.ROLE_NOT, OURS));
        check("4.4 beta 2, a fake resolver: nothing resolved (the install's moment) but the role ours: ours", HomeWatch.oursChosen(null, ExtrasWords.ROLE_OURS, OURS) && !HomeWatch.oursChosen(null, null, OURS));
        check("4.4 beta 2: our home installed again: the pause the install's windows left is let go, the next fight brings ours", wasPaused && !r.paused(204_000) && r.decide(true, lx, home, stock, true, 204_100));
        HomeWatch m = new HomeWatch();
        boolean mash = true;
        for (int i = 0; i < 10; i++) { long t0 = 50_000 + i * 1_000L; mash &= m.decide(true, lx, home, stock, true, t0) && m.decide(true, lx, home, stock, true, t0 + 300); }
        check("build 413 T2: a person mashing Home over ours once a second, ten times (two windows each): all brought, no pause", mash && !m.paused(60_000));
        HomeWatch m2 = new HomeWatch();
        boolean mash2 = true;
        for (int i = 0; i < 10; i++) mash2 &= m2.decide(true, lx, home, stock, true, 70_000 + i * 500L);
        check("build 413 T2: then every 0.5 s, ten times: all brought, no pause", mash2 && !m2.paused(75_000));
        HomeWatch s1 = new HomeWatch();
        boolean spaced = s1.decide(true, lx, home, stock, true, 1) && s1.decide(true, lx, home, stock, true, 30_000) && s1.decide(true, lx, home, stock, true, 60_000) && s1.decide(true, lx, home, stock, true, 90_000);
        check("brings spaced over minutes (the person pressing Home now and then): every one goes", spaced);
        // 4.4 (step 86 B): Google TV's Home through another activity, or an alias; the stock home's other screens are left alone
        Set<String> alias = new java.util.HashSet<>(java.util.Arrays.asList(lx + "/" + lx + ".StartupAlias"));
        check("the HOME answers through an alias, the window is named by its real …HomeActivity: it is the home screen", HomeWatch.homeScreen(lx, home, alias) && new HomeWatch().decide(true, lx, home, alias, true, 1_000));
        check("another …HomeActivity of the stock home (launcherx shows Home through more than one): the home screen", HomeWatch.homeScreen(lx, lx + ".main.MainHomeActivity", stock));
        check("«Your apps», its search or its settings: not its home screen", !HomeWatch.homeScreen(lx, lx + ".apps.AppsActivity", stock) && !HomeWatch.homeScreen(lx, lx + ".settings.SettingsActivity", stock));
        check("a …HomeActivity of ANOTHER app is never a stock home screen", !HomeWatch.homeScreen("com.example.tv", "com.example.tv.HomeActivity", stock));
        check("a view's class (not an activity of the stock home) is not its home screen", !HomeWatch.homeScreen(lx, "android.widget.FrameLayout", stock));
        check("the stock homes' packages", HomeWatch.packages(alias).equals(Collections.singleton(lx)));
        // 4.4 R2g (step 88): one Home press = 2-3 stock windows within 0.5 s; presses over apps never counted (64 of 64 on the owner's Google TV)
        HomeWatch p = new HomeWatch();
        boolean all = true;
        for (int i = 0; i < 64; i++) { long t = 100_000 + i * 900L; all &= p.decide(true, lx, home, stock, true, t, false) && p.decide(true, lx, home, stock, true, t + 300, false) && p.decide(true, lx, home, stock, true, t + 500, false); }
        check("64 Home presses over apps, three stock windows each, 0.9 s apart: all brought, never paused", all && !p.paused(200_000));
        HomeWatch q = new HomeWatch();
        boolean b1 = q.decide(true, lx, home, stock, true, 1_000), b2 = q.decide(true, lx, home, stock, true, 1_300), b3 = q.decide(true, lx, home, stock, true, 1_600);
        check("a burst over ours (three windows within 0.7 s) is brought each time and counts once", b1 && b2 && b3);
        HomeWatch loop = new HomeWatch();
        boolean tripped = false;
        for (int i = 0; i < 40 && !tripped; i++) { loop.decide(true, lx, home, stock, true, 1_000 + i * 700L); tripped = loop.paused(1_000 + i * 700L); }
        String door = "com.google.apps.tiktok.nav.gateway.GatewayActivity";
        HomeWatch voice = new HomeWatch(), plain = new HomeWatch();
        check("#92: Google TV's window for a voice answer is known by its class, only in Google TV's home", HomeWatch.answer(lx, door) && !HomeWatch.answer(lx, home) && !HomeWatch.answer(lx, null) && !HomeWatch.answer("com.other.app", door));
        check("#92: without it that home over the voice's window, or over ours, is brought away", plain.decide(true, lx, home, stock, true, 1_490, false) && plain.decide(true, lx, home, stock, true, 1_490, true));
        voice.answering(1_000);
        check("#92: the home screen right after it is the answer: left alone, whatever was in front before", !voice.decide(true, lx, home, stock, true, 1_490, false) && !voice.decide(true, lx, home, stock, true, 1_150, true));
        check("#92: later a Home press brings ours again, over an app and over ours; nothing was paused", !voice.paused(1_490) && voice.decide(true, lx, home, stock, true, 1_000 + HomeWatch.OPENING_MS, false) && voice.decide(true, lx, home, stock, true, 1_000 + HomeWatch.OPENING_MS, true));
        HomeWatch aside = new HomeWatch();
        aside.aside(1_000);
        check("R-669: told to stand aside, the TV's own home that opens over ANOTHER app stays too", !aside.decide(true, lx, home, stock, true, 1_200, false) && !aside.decide(true, lx, home, stock, true, 5_900, false));
        check("R-629: the person opens the TV's own home from our crash page: it stays, its later windows too; over an app the press still brings ours; then the watch goes on",
              !aside.decide(true, lx, home, stock, true, 1_200) && !aside.decide(true, lx, home, stock, true, 9_000) && aside.paused(9_000) && aside.decide(true, lx, home, stock, true, 9_500, false) && aside.decide(true, lx, home, stock, true, 1_000 + HomeWatch.PAUSE_MS));
        check("a true loop over ours (back every 0.7 s, each its own burst) still trips the guard within seconds", tripped);
        check("R2g: the app Home was pressed over comes back within 1.5 s of our bring: ours once more, only once, only that app",
              HomeWatch.bringAgain("com.google.android.youtube.tv", "com.google.android.youtube.tv", 10_000, false, 10_700)
              && !HomeWatch.bringAgain("com.google.android.youtube.tv", "com.google.android.youtube.tv", 10_000, true, 10_700)
              && !HomeWatch.bringAgain("com.google.android.youtube.tv", "com.google.android.youtube.tv", 10_000, false, 4_000)   // the TV's clock was put back meanwhile (R-620)
              && !HomeWatch.bringAgain("com.google.android.youtube.tv", "com.google.android.youtube.tv", 10_000, false, 11_600)
              && !HomeWatch.bringAgain("com.netflix.ninja", "com.google.android.youtube.tv", 10_000, false, 10_700)
              && !HomeWatch.bringAgain("com.google.android.youtube.tv", null, 10_000, false, 10_700));
        Set<String> pk = HomeWatch.packages(stock);
        HomeWatch u = new HomeWatch();
        final String own = "sa.urtv.home", saver = "sa.urtv.screensaver";
        boolean told = HomeWatch.toldOurs(false, own, own + ".MainActivity", own, saver, pk);
        check("R-702: the look after a bring finds the TV's own home though the last window we were told of is ours: ours again", told && u.untold(true, true, told, lx, pk, 5_000));
        check("R-702: ours or an app in front, a window we were told of, the watch off, another home chosen, no answer: left alone",
              !u.untold(true, true, true, own, pk, 5_000) && !u.untold(true, true, true, "com.netflix.ninja", pk, 5_000)
              && !u.untold(true, true, HomeWatch.toldOurs(true, lx, home, own, saver, pk), lx, pk, 5_000) && !u.untold(true, true, HomeWatch.toldOurs(false, lx, null, own, saver, pk), lx, pk, 5_000)
              && !u.untold(false, true, true, lx, pk, 5_000) && !u.untold(true, false, true, lx, pk, 5_000) && !u.untold(true, true, true, null, pk, 5_000));
        check("R-705: the screensaver's welcome over our home is ours too; the screensaver itself and any app are not",
              HomeWatch.toldOurs(false, saver, saver + ".StartActivity", own, saver, pk) && !HomeWatch.toldOurs(true, saver, "android.service.dreams.DreamActivity", own, saver, pk)
              && !HomeWatch.toldOurs(true, "com.netflix.ninja", "com.netflix.ninja.MainActivity", own, saver, pk) && !HomeWatch.toldOurs(true, "com.netflix.ninja", "android.widget.FrameLayout", own, saver, pk));
        check("R-705: the first empty frame of the TV's own home, over ours, says nothing yet; over an app it does not make ours the one in front; its page with a name does",
              HomeWatch.toldOurs(true, lx, "android.widget.FrameLayout", own, saver, pk) && HomeWatch.toldOurs(true, lx, null, own, saver, pk) && !HomeWatch.toldOurs(false, lx, "android.widget.FrameLayout", own, saver, pk)
              && !HomeWatch.toldOurs(true, lx, lx + ".apps.YourAppsActivity", own, saver, pk));
        String tl = "com.google.android.tvlauncher"; Set<String> tv = Collections.singleton(tl);
        check("R-1038: the start of an Android TV (its own home, no name told): as if ours had been in front, the look finds that home and ours comes; without that nothing did; a named page of it stays",
              u.untold(true, true, HomeWatch.toldOurs(true, tl, "android.widget.FrameLayout", own, saver, tv), tl, tv, 5_000)
              && !u.untold(true, true, HomeWatch.toldOurs(false, tl, "android.widget.FrameLayout", own, saver, tv), tl, tv, 5_000)
              && !u.untold(true, true, HomeWatch.toldOurs(true, tl, tl + ".settings.HomeScreenSettingsActivity", own, saver, tv), tl, tv, 5_000));
        HomeWatch asked = new HomeWatch(), spoken = new HomeWatch();
        asked.aside(1_000); spoken.answering(1_000);
        check("R-1941: the TV's home the person asked for, from our page or by voice, is left alone also when our home's word comes late; afterwards not",
              asked.leftAlone(1_500) && spoken.leftAlone(1_500) && !spoken.paused(1_500) && !spoken.leftAlone(1_000 + HomeWatch.OPENING_MS) && !new HomeWatch().leftAlone(1_500));
        String frame = "android.widget.FrameLayout", who = lx + ".profile.chooser.ProfileChooserActivity";
        boolean e1 = HomeWatch.early(false, true, true, false, home), e2 = HomeWatch.early(e1, true, false, true, frame), e3 = HomeWatch.early(e2, true, false, true, null);
        check("R-1941: Google TV's home came before our home's word and put a window without a name over itself (pretend TV of 1 Jan 2027): still looked at again when the word comes", e1 && e2 && e3);
        check("R-1941: «who is watching» after it, another package's window, a nameless window with no home before it, or a word that came already: nothing to look at",
              !HomeWatch.early(e2, true, false, true, who) && !HomeWatch.early(HomeWatch.early(e2, true, false, true, who), true, false, true, frame)
              && !HomeWatch.early(e1, true, false, false, frame) && !HomeWatch.early(false, true, false, true, frame) && !HomeWatch.early(e1, false, false, true, frame) && !HomeWatch.early(true, false, true, true, home));
        int late = 0;
        for (int ms : HomeWatch.LOOKS_MS) if (ms >= 5_500) late++;
        check("R-705: Android 11 and older hold a maker's home back for 5 s after Home: two looks come after that", late >= 2 && HomeWatch.LOOKS_MS[0] <= 1_500);
        HomeWatch inst = new HomeWatch(), asks = new HomeWatch();
        boolean gone1 = inst.missed(false, true, true, false, home, 1_000), gone2 = inst.missed(gone1, false, false, true, frame, 1_100);
        check("R-1945: ours was to be brought while it was being installed: the TV's home is still in front, also through its nameless windows", gone1 && gone2 && inst.missed(gone2, false, true, true, home, 1_200));
        check("R-1945: another page of that home, an app before it, or no bringing at all: nothing is brought after the install",
              !inst.missed(gone2, false, false, true, who, 1_200) && !inst.missed(gone2, false, false, false, frame, 1_200) && !inst.missed(false, false, true, true, home, 1_200));
        asks.aside(1_000);
        check("R-1945: the person asked for the TV's home: it stays after the install too", !asks.missed(true, false, true, true, home, 1_200));
        HomeWatch said = new HomeWatch();
        said.answering(1_000);
        said.reset();
        check("R-1945: a voice answer on its way while our home is installed again keeps the TV's home", said.leftAlone(1_500) && !said.leftAlone(1_000 + HomeWatch.OPENING_MS));
        HomeWatch pins = new HomeWatch(), person = new HomeWatch();
        int brought = 0;
        for (int i = 0; i < 20 && !pins.paused(100_000 + i * 2_200L); i++) if (pins.untold(true, true, true, lx, pk, 100_000 + i * 2_200L) && pins.lookBring(100_000 + i * 2_200L)) brought++;
        check("R-711: a firmware that pins its home is brought away by the looks five times, then the watch steps aside (never a circle)", brought == 5 && pins.paused(100_000 + 5 * 2_200L) && !pins.untold(true, true, true, lx, pk, 100_000 + 5 * 2_200L));
        boolean every = true;
        for (int i = 0; i < 19; i++) every &= person.untold(true, true, true, lx, pk, 100_000 + i * 7_000L) && person.lookBring(100_000 + i * 7_000L);
        check("R-711: a person who presses Home again and again on a TV whose maker's home comes 5 s late gets ours every time", every);
        for (long gap : new long[] {4_200, 6_000, 8_400}) {
            HomeWatch slow = new HomeWatch();
            int n = 0;
            for (int i = 0; i < 100 && !slow.paused(100_000 + i * gap); i++) if (slow.lookBring(100_000 + i * gap)) n++;
            check("R-711: a firmware that brings its home back every " + gap + " ms has an end too, within three minutes", n == 19 || n == 5);
        }
        HomeWatch rare = new HomeWatch();
        boolean always = true;
        for (int i = 0; i < 200; i++) always &= rare.lookBring(100_000 + i * 20_000L);
        check("R-711: one every 20 s the whole evening is always brought", always);
        u.aside(6_000);
        check("R-702: the person asked for the TV's own home: it stays", !u.untold(true, true, true, lx, pk, 7_500) && u.untold(true, true, true, lx, pk, 6_000 + HomeWatch.PAUSE_MS));
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        System.exit(bad == 0 ? 0 : 1);
    }
}
