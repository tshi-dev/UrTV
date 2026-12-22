package sa.urtv.home;

/** For tests/wall_first_frame_test.py: WallFirstFrame's rules. One line per check: name TAB ok|FAIL. */
public final class WallFirstFrameRun {
    static void check(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "FAIL")); }

    public static void main(String[] a) {
        check("a view that has a photo keeps it", WallFirstFrame.source(true, true, true) == WallFirstFrame.KEEP && WallFirstFrame.source(true, false, false) == WallFirstFrame.KEEP);
        check("resume with the bitmap gone: the small copy in memory first, else the one on disk", WallFirstFrame.source(false, true, true) == WallFirstFrame.MEMORY && WallFirstFrame.source(false, true, false) == WallFirstFrame.MEMORY
            && WallFirstFrame.source(false, false, true) == WallFirstFrame.DISK);
        check("a cold start with neither: nothing (the look's solid colour stays behind, never black)", WallFirstFrame.source(false, false, false) == WallFirstFrame.NONE);
        check("the small copy keeps the screen's shape", WallFirstFrame.smallHeight(1920, 1080) == 270 && WallFirstFrame.smallHeight(1280, 720) == 270 && WallFirstFrame.smallHeight(0, 0) == 270 && WallFirstFrame.smallHeight(1000, 1) == 1);
        check("a picture of the home is kept only with the full photo, the apps bar and no trim", WallFirstFrame.snapshotWorthKeeping(true, true, false) && !WallFirstFrame.snapshotWorthKeeping(false, true, false)
            && !WallFirstFrame.snapshotWorthKeeping(true, false, false) && !WallFirstFrame.snapshotWorthKeeping(true, true, true));
        // 4.4 speed 4: how often the small copy is made (scaled, encoded, written), as MainActivity.saveSmallPhoto keeps smallOf
        String of = null; boolean mem = false; int made = 0;
        for (int i = 0; i < 20; i++) if (WallFirstFrame.smallDue("bundled:a|", of, mem)) { made++; of = "bundled:a|"; mem = true; }
        check("20 returns to the same photo make the small copy once", made == 1);
        check("another photo, a pack whose photos changed (its rev) or a photo changed by its owner makes it at once", WallFirstFrame.smallDue("bundled:b|", of, true)
            && WallFirstFrame.smallDue("pack:x:1|2", "pack:x:1|1", true) && WallFirstFrame.smallDue("own:1:200|", "own:1:100|", true));
        check("a photo with no key, a copy that failed (nothing noted) or none in memory: made", WallFirstFrame.smallDue(null, null, true) && WallFirstFrame.smallDue("a", null, true) && WallFirstFrame.smallDue("a", "a", false));
        int[] t = WallFirstFrame.decodeTo(1920, 1, 1280), u = WallFirstFrame.decodeTo(4000, 2, 1280);
        check("a photo comes out 1280 wide on a weak TV (1920 and 4000)", t != null && 1920 * t[1] / t[0] == 1280 && u != null && 2000 * u[1] / u[0] == 1280);
        check("never enlarged, never touched when small enough", WallFirstFrame.decodeTo(1280, 1, 1280) == null && WallFirstFrame.decodeTo(900, 1, 1280) == null && WallFirstFrame.decodeTo(-1, 1, 1280) == null && WallFirstFrame.decodeTo(1920, 1, 0) == null);
        System.exit(0);
    }
}
