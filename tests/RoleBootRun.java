package sa.urtv.home;

/** For tests/role_boot_test.py: RoleBootRule (R-401: the HOME role read again at boot, given back once, else said once). */
public final class RoleBootRun {
    static int failed;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failed++;
    }

    private static boolean proofAgain(RoleBootRule.Proof p) { p.found(p.look()); return p.holds(); }

    public static void main(String[] args) {
        String g = "com.google.android.apps.tv.launcherx", w = StockHome.WRAITH;
        check("the person's home is ours, the boot gave the role to Google TV, never given back yet: given back", RoleBootRule.decide(true, false, g, false, "", false) == RoleBootRule.REASSERT);
        check("given back once already and lost again at this boot: the home says so once", RoleBootRule.decide(true, false, g, true, "", false) == RoleBootRule.NOTICE);
        check("already said (or waiting to be said): nothing more", RoleBootRule.decide(true, false, g, true, RoleBootRule.TOLD, false) == RoleBootRule.NONE
              && RoleBootRule.decide(true, false, g, true, RoleBootRule.PENDING, false) == RoleBootRule.NONE);
        check("a Chromecast's setup wizard holds Home: never taken from it, said once", RoleBootRule.decide(true, false, w, false, "", false) == RoleBootRule.NOTICE
              && RoleBootRule.decide(true, false, w, false, RoleBootRule.TOLD, false) == RoleBootRule.NONE);
        check("ours: nothing", RoleBootRule.decide(true, true, "sa.urtv.home", false, "", false) == RoleBootRule.NONE);
        check("the person kept the TV's home (not wanted): nothing, ever", RoleBootRule.decide(false, false, g, false, "", false) == RoleBootRule.NONE
              && RoleBootRule.decide(false, false, g, true, "", false) == RoleBootRule.NONE);
        check("a setup runs or the stock home was offered back: nothing", RoleBootRule.decide(true, false, g, false, "", true) == RoleBootRule.NONE);
        check("the log names a known stock home", RoleBootRule.holderWord(g, "x.Main", "sa.urtv.home").equals(g));
        check("the log says ours / setup wizard / none", RoleBootRule.holderWord("sa.urtv.home", null, "sa.urtv.home").equals("ours")
              && RoleBootRule.holderWord(w, null, "sa.urtv.home").equals("setup wizard") && RoleBootRule.holderWord(null, null, "sa.urtv.home").equals("none"));
        check("a settings stand-in is «settings»", RoleBootRule.holderWord("com.android.tv.settings", null, "sa.urtv.home").equals("settings")
              && RoleBootRule.holderWord("com.android.settings", "com.android.settings.FallbackHome", "sa.urtv.home").equals("settings"));
        check("an app the person installed is never named in the log", RoleBootRule.holderWord("com.example.mylauncher", null, "sa.urtv.home").equals("another app"));
        long min = 60_000L; String me = "sa.urtv.home", front = RoleBootRule.seen(7, true), left = RoleBootRule.seen(7, false);
        check("R-592: a home somebody installed is the person's choice, whenever it is seen", RoleBootRule.took("com.example.mylauncher", "x.Main", me, false, true, front, 7, min) == RoleBootRule.PERSON);
        boolean early = true;
        for (long up = min; up <= 12 * min; up += min) early &= RoleBootRule.took(g, "x.Main", me, true, false, left, 7, up) != RoleBootRule.TV;
        check("R-592: the TV's own home chosen in the TV's settings, one to twelve minutes after the start: never called the TV's doing", early && RoleBootRule.took(g, "x.Main", me, true, false, left, 7, 2 * min) == RoleBootRule.DOUBT);
        check("R-592: ours was the home and in front and was never left: the TV took it", RoleBootRule.took(g, "x.Main", me, true, true, front, 7, 60 * min) == RoleBootRule.TV);
        check("R-592: ... and the TV went off like that: the first look of its next start, not a late one, not two starts later", RoleBootRule.took(g, "x.Main", me, true, false, front, 8, 2 * min) == RoleBootRule.TV
              && RoleBootRule.took(g, "x.Main", me, true, false, front, 8, 9 * min) == RoleBootRule.DOUBT && RoleBootRule.took(g, "x.Main", me, true, false, front, 9, min) == RoleBootRule.DOUBT);
        check("R-592: nothing written down, or a TV that does not number its starts: not known", RoleBootRule.took(g, "x.Main", me, true, false, "", 7, min) == RoleBootRule.DOUBT && RoleBootRule.took(g, "x.Main", me, true, false, RoleBootRule.seen(-1, true), -1, min) == RoleBootRule.DOUBT);
        check("R-592: ours, the chooser, the setup wizard, a settings stand-in, nobody: nobody took it", RoleBootRule.took(me, "x.Main", me, false, false, left, 7, min) == RoleBootRule.NOBODY && RoleBootRule.took(w, "x.Main", me, true, false, left, 7, min) == RoleBootRule.NOBODY
              && RoleBootRule.took("android", "com.android.internal.app.ResolverActivity", me, true, false, left, 7, min) == RoleBootRule.NOBODY
              && RoleBootRule.took("com.android.settings", "com.android.settings.FallbackHome", me, true, false, left, 7, min) == RoleBootRule.NOBODY && RoleBootRule.took(null, null, me, false, false, left, 7, min) == RoleBootRule.NOBODY);
        check("R-609: Android 8 and 9 name the TV's own home also when it was given to ours: the same name as when the trial passed is no loss; another one is",
              RoleBootRule.neverOurs(g, g) && !RoleBootRule.neverOurs("x.other", g) && !RoleBootRule.neverOurs(g, "") && !RoleBootRule.neverOurs("", "") && !RoleBootRule.neverOurs(g, null));
        check("R-737: Android 8 and 9 take Home from a home that crashes: only after a death of ours, only there, and only when nobody's choice is written down",
              RoleBootRule.crashTook(true, 26, false) && RoleBootRule.crashTook(true, 28, false) && !RoleBootRule.crashTook(false, 28, false) && !RoleBootRule.crashTook(true, 29, false) && !RoleBootRule.crashTook(true, 28, true));
        check("R-737: ... then it is given back once more for each version of ours, never twice for one", RoleBootRule.crashBack(true, "", 44) && RoleBootRule.crashBack(true, "43", 44) && !RoleBootRule.crashBack(true, "44", 44) && !RoleBootRule.crashBack(false, "", 44));
        RoleBootRule.Proof p = new RoleBootRule.Proof();
        p.shown(); p.found(p.look());
        boolean held = p.holds();
        int late = p.look();   // a look that began in front, and is slow
        p.left();              // Settings; the TV's own home is picked there before any look or write ran
        check("rule D: the proof ends when our home is left, not when a look comes: the disk may still say front", held && !p.holds() && !p.neverLeft()
              && RoleBootRule.took(g, "x.Main", me, true, p.holds(), p.neverLeft() ? front : "", 7, min) == RoleBootRule.DOUBT);
        p.found(late); p.shown();
        check("rule D: a look that began before it brings nothing back, and what is written then says left; a new look in front does", !p.holds() && !p.holds(late) && !p.holds(-1) && RoleBootRule.seen(7, p.holds(late)).equals(left) && proofAgain(p));
        check("R-592: the same start in a new process: what the disk says is no proof", RoleBootRule.took(g, "x.Main", me, true, false, front, 7, min) == RoleBootRule.DOUBT);
        boolean one = true;
        for (int i = 0; i < 300; i++) {   // the start of the TV and our home's coming up, at the same moment
            RoleBootRule.Claim c = new RoleBootRule.Claim(); java.util.concurrent.atomic.AtomicInteger got = new java.util.concurrent.atomic.AtomicInteger(); java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
            Thread[] t = new Thread[4];
            for (int k = 0; k < t.length; k++) { t[k] = new Thread(() -> { try { go.await(); } catch (InterruptedException e) { } if (c.take()) got.incrementAndGet(); }); t[k].start(); }
            go.countDown();
            for (Thread k : t) try { k.join(); } catch (InterruptedException e) { }
            one &= got.get() == 1 && c.held(); c.free(); one &= !c.held() && c.take();
        }
        check("R-1473: Home is given back to ours by one of them only, and by the next once it is done", one);
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
