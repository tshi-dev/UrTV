package sa.urtv.home.setup;

/** For tests/factory_test.py: BootGuard on a plain JVM. One line per scenario. */
public final class BootGuardRun {
    public static void main(String[] a) {
        BootGuard.State s = BootGuard.fresh(100);
        // first boot after switching on: the home counted as up, nothing counts
        BootGuard.Decision d = BootGuard.onBoot(s, 0, 200);
        System.out.println("b1 " + d.state.failed + " " + d.state.up + " " + d.restore);
        // that boot ended with no home and one crash: it fails (1), the next boot with the same: 2 = restore
        d = BootGuard.onBoot(d.state, 1, 300);
        System.out.println("b2 " + d.state.failed + " " + d.restore);
        d = BootGuard.onBoot(d.state, 2, 400);
        System.out.println("b3 " + d.state.failed + " " + d.restore);
        // a home that came up resets
        d = BootGuard.onBoot(d.state, 0, 500);
        BootGuard.State up = BootGuard.homeUp(d.state, -1);
        d = BootGuard.onBoot(up, 5, 600);
        System.out.println("reset " + d.state.failed + " " + d.restore);
        // a boot with no home and no crash (the TV started in an HDMI input) does not count
        d = BootGuard.onBoot(new BootGuard.State(1, false, 1), 0, 700);
        System.out.println("hdmi " + d.state.failed + " " + d.restore);
        // an Android that cannot say crashes (-1): a boot with no home counts
        d = BootGuard.onBoot(new BootGuard.State(1, false, 1), -1, 800);
        System.out.println("unknown " + d.state.failed + " " + d.restore);
        // R-751: ... but not one whose home showed its picture and was not found broken (the plug was pulled); never drew, found broken, another start's number, or no number: as before
        BootGuard.State p7 = new BootGuard.State(1, false, 1, 7), p0 = new BootGuard.State(1, false, 1);
        System.out.println("drew " + BootGuard.crashes(-1, "7\n", p7, false) + " " + BootGuard.crashes(-1, null, p7, false) + " " + BootGuard.crashes(-1, "7\n", p7, true) + " " + BootGuard.crashes(-1, "6\n", p7, false)
            + " " + BootGuard.crashes(-1, "-1\n", p0, false) + " " + BootGuard.crashes(2, "7\n", p7, false) + " " + BootGuard.crashes(-1, BootGuard.drew(BootGuard.drew(BootGuard.drew(null, 7), 7), 8), p7, false)
            + " " + BootGuard.crashes(-1, "7 8 9", p7, false) + " " + BootGuard.drew("7 8\n", 9));
        // R-735: one start of the TV (its number) is counted once: a second broadcast adds nothing and asks for nothing again
        BootGuard.State n = new BootGuard.State(1, false, 1, 7);
        BootGuard.Decision one = BootGuard.onBoot(n, 1, 900, 8), two = BootGuard.onBoot(one.state, -1, 901, 8);
        System.out.println("twice " + one.state.failed + " " + one.restore + " " + two.state.failed + " " + two.restore + " " + two.state.boot);
        // our home lived its minute before the broadcast came (a TV that holds it back): this start stays a good one, and the next one counts nothing
        BootGuard.State before = BootGuard.homeUp(n, 8);
        BootGuard.Decision late = BootGuard.onBoot(before, 3, 902, 8), next = BootGuard.onBoot(late.state, 3, 903, 9);
        System.out.println("early " + late.state.failed + " " + late.state.up + " " + late.restore + " " + next.state.failed + " " + next.state.up);
        // a home that comes and dies in every start (its return writes nothing): the second start restores
        BootGuard.State loop = BootGuard.fresh(0);
        StringBuilder b = new StringBuilder("dies");
        for (int boot = 20; boot < 24; boot++) { d = BootGuard.onBoot(loop, 2, boot, boot); loop = d.state; b.append(' ').append(d.restore); }
        System.out.println(b);
        // the file: round trip, and a damaged one is clean
        BootGuard.State r = BootGuard.State.parse(new BootGuard.State(1, false, 123).text());
        System.out.println("file " + r.failed + " " + r.up + " " + r.bootAt);
        BootGuard.State r9 = BootGuard.State.parse(new BootGuard.State(1, false, 123, 9).text()), old = BootGuard.State.parse("failed=1\nup=0\nat=123\n");
        System.out.println("number " + r9.boot + " " + r9.failed + " " + old.boot + " " + old.failed);
        BootGuard.State bad = BootGuard.State.parse("failed=x\nup=0\n");
        System.out.println("damaged " + bad.failed + " " + bad.up);
        System.out.println("none " + BootGuard.State.parse(null).up);
    }
}
