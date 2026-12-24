package sa.urtv.home.setup;

/**
 * The automatic restore of «تخلّص من واجهة المصنع»: while the stock interface is off, two failed boots of OUR home in a row give the factory interface back (the same one-press restore,
 * SetupEngine.restoreFactory). A boot FAILED when our home did not come up in it (R-735: it never drew and lived a minute: SetupHook.homeLived writes BootGuard.homeUp; a home that
 * resumes and dies is not up) and our process crashed in it at least once (ApplicationExitInfo, Android 11 and newer; older TVs cannot say, and a boot with no home counts). A boot where
 * the home came up, or where the TV started in an HDMI input with no crash, does not count and resets the count. One start of the TV is counted once, whoever comes first: the broadcast,
 * the second broadcast some TVs send, or our home that lived its minute before them. The rules are plain Java (tests/BootGuardRun.java); the file is FileStore's, the receiver
 * RescueBootReceiver, in the rescue's process, which no crash of the home can end.
 */
final class BootGuard {
    private BootGuard() { }

    /** failed boots in a row before the restore */
    static final int LIMIT = 2;
    static final String FILE = "boot-guard.txt", LOCK = "boot-guard", DREW = "boot-guard-drew.txt";
    static final long LOCK_MS = 2_000;

    /** what the file keeps: failed boots in a row, whether our home came up since the last boot, and when that boot was (epoch ms) */
    static final class State {
        final int failed;
        final boolean up;
        final long bootAt;
        /** Android's number of the start of the TV this was written in; -1: not known (a file of an older version) */
        final long boot;
        State(int failed, boolean up, long bootAt) { this(failed, up, bootAt, -1); }
        State(int failed, boolean up, long bootAt, long boot) { this.failed = failed; this.up = up; this.bootAt = bootAt; this.boot = boot; }

        String text() { return "failed=" + failed + "\nup=" + (up ? 1 : 0) + "\nat=" + bootAt + "\nboot=" + boot + "\n"; }

        /** a missing or damaged file is a clean state (nothing counted, the home counted as up: no false alarm after switching the step on) */
        static State parse(String t) {
            if (t == null) return new State(0, true, 0);
            int f = 0;
            boolean up = true;
            long at = 0, boot = -1;
            try {
                for (String l : t.split("\n")) {
                    if (l.startsWith("failed=")) f = Math.max(0, Integer.parseInt(l.substring(7).trim()));
                    else if (l.startsWith("up=")) up = !l.substring(3).trim().equals("0");
                    else if (l.startsWith("at=")) at = Long.parseLong(l.substring(3).trim());
                    else if (l.startsWith("boot=")) boot = Long.parseLong(l.substring(5).trim());
                }
            } catch (NumberFormatException e) {
                return new State(0, true, 0);
            }
            return new State(f, up, at, boot);
        }
    }

    static final class Decision {
        final State state;
        final boolean restore;
        Decision(State state, boolean restore) { this.state = state; this.restore = restore; }
    }

    /** the state when the step is switched on: nothing counted, the home counts as up */
    static State fresh(long now) { return new State(0, true, now); }

    /**
     * The TV has started. crashes: how many times our process crashed since the previous boot (-1: this Android cannot say). The boot that just ended failed when our home never came up in
     * it and (a crash was recorded, or none can be told). Two failures in a row restore; anything else resets the count. The new state says the home is not up yet in THIS boot.
     */
    static Decision onBoot(State prev, int crashes, long now) { return onBoot(prev, crashes, now, -1); }

    /** {@code boot}: Android's number of this start; one that was counted already, or that our home lived in, changes nothing */
    static Decision onBoot(State prev, int crashes, long now, long boot) {
        if (boot >= 0 && boot == prev.boot) return new Decision(prev, false);
        boolean failedBoot = !prev.up && (crashes < 0 || crashes >= 1);
        int failed = failedBoot ? prev.failed + 1 : 0;
        return new Decision(new State(failed, false, now, boot), failed >= LIMIT);
    }

    /**
     * R-751: Android 8 to 10 cannot say how a process ended ({@code crashes} -1), and every short start of the TV counted there: a home that showed its picture in it ({@code drew}: DREW
     * keeps the last two numbers, our home often draws before the broadcast of the same start asks about the one before) and was not found broken ({@code broke}: HomeState.broke) did not fail, the plug was pulled. One that never drew counts as before.
     */
    static int crashes(int crashes, String drew, State prev, boolean broke) { return crashes >= 0 || broke || prev.boot < 0 || drew == null || !java.util.Arrays.asList(drew.trim().split(" ")).contains(String.valueOf(prev.boot)) ? crashes : 0; }

    /** what DREW keeps when our home draws in start {@code boot}: the one before it, and this one */
    static String drew(String was, long boot) {
        String[] p = was == null ? new String[0] : was.trim().split(" ");
        String last = p.length == 0 ? "" : p[p.length - 1], now = String.valueOf(boot);
        return last.equals(now) ? was.trim() : (last + " " + now).trim();
    }

    /** our home drew and lived its first minute in this start of the TV: this boot is fine and the count starts again */
    static State homeUp(State s, long boot) { return new State(0, true, s.bootAt, boot); }
}
