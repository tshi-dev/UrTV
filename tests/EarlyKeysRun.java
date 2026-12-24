package sa.urtv.home;

import java.util.Arrays;

/** For tests/early_keys_test.py: EarlyKeys.java on a plain JVM. Prints PASS/FAIL lines. */
public final class EarlyKeysRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }
    static boolean press(EarlyKeys k, int key, boolean waiting, long at) { boolean a = k.take(key, true, 0, waiting, at), b = k.take(key, false, 0, waiting, at + 5); return a && b; }

    public static void main(String[] args) {
        final int up = 19, down = 20, left = 21, right = 22, ok = 23;
        EarlyKeys k = new EarlyKeys();
        check("three times left before the apps: all three are kept from the buttons at the top", press(k, left, true, 1000) && press(k, left, true, 1100) && press(k, left, true, 1200));
        check("...and walk the row once it is there, once", Arrays.equals(k.steps(), new int[] {-1, -1, -1}) && k.steps().length == 0);
        check("with the apps there a key is the home's own, as always", !k.take(left, true, 0, false, 1300) && !k.take(left, false, 0, false, 1305) && k.steps().length == 0);

        k = new EarlyKeys();
        check("OK, up and down open nothing up there, and are not done later", press(k, ok, true, 0) && press(k, 66, true, 10) && press(k, 160, true, 20) && press(k, 96, true, 25) && press(k, up, true, 30) && press(k, down, true, 40) && k.steps().length == 0);
        check("Back, the volume, the voice key and an app's key go on", !k.take(4, true, 0, true, 50) && !k.take(24, true, 0, true, 51) && !k.take(231, true, 0, true, 52) && !k.take(191, true, 0, true, 53));

        k = new EarlyKeys();
        k.take(left, true, 0, true, 0);
        check("a held arrow is one step, its repeats stay here", k.take(left, true, 1, true, 50) && k.take(left, true, 2, true, 100) && Arrays.equals(k.steps(), new int[] {-1}));
        check("the release that comes after the apps is still ours", k.take(left, false, 0, false, 150));
        check("...but a release of a press that was not ours is not", !k.take(left, false, 0, false, 160));

        k = new EarlyKeys();
        press(k, right, true, 0); press(k, left, true, 1); press(k, left, true, 2);
        check("the order of the presses is kept", Arrays.equals(k.steps(), new int[] {1, -1, -1}));

        k = new EarlyKeys();
        press(k, left, true, 0);
        check("apps that do not come: after the wait the buttons at the top answer again, and nothing old is walked later",
              !k.take(left, true, 0, true, EarlyKeys.WAIT_MS + 1) && !k.take(ok, true, 0, true, EarlyKeys.WAIT_MS + 900) && k.steps().length == 0);

        k = new EarlyKeys();
        for (int i = 0; i < 200; i++) press(k, left, true, i);
        check("a finger that does not stop: a few steps, never an error", k.steps().length == EarlyKeys.MAX);
        check("the keys that choose a place: the arrows and every OK, not Back or a volume key", EarlyKeys.walks(up) && EarlyKeys.walks(right) && EarlyKeys.walks(ok) && EarlyKeys.walks(66) && EarlyKeys.walks(160) && EarlyKeys.walks(96) && !EarlyKeys.walks(4) && !EarlyKeys.walks(24));
        System.exit(failed == 0 ? 0 : 1);
    }
}
