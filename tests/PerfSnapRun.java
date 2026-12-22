package sa.urtv.home;

/** For tests/perf_snapshot_test.py: leaves the home many times and counts the pictures made (SnapFresh). */
public final class PerfSnapRun {
    static final long MIN = 60_000, KEEP = 10 * MIN;
    static int made;
    static void leave(SnapFresh f, String state, long at, boolean ok) { if (f.has(state, at, KEEP)) return; made++; if (ok) f.kept(state, at, f.wipes()); }
    static void say(String what) { System.out.println(what + " " + made); made = 0; }
    static final java.util.Map<String, java.util.Map<String, Object>> KEPT = new java.util.HashMap<>();
    /** one more setting, then one more leave of the same home: a picture only when the setting is one the home is drawn from */
    static void change(SnapFresh f, String what, String file, String key, Object v) {
        KEPT.computeIfAbsent(file, k -> new java.util.HashMap<>()).put(key, v);
        leave(f, HomeDrawn.word(n -> KEPT.getOrDefault(n, new java.util.HashMap<>())), 3, true);
        if (what != null) say(what);
    }
    public static void main(String[] a) {
        SnapFresh f = new SnapFresh();
        for (int i = 0; i < 9; i++) leave(f, "glass|p1", i * MIN, true);
        say("nine-leaves-in-nine-minutes");
        leave(f, "glass|p1", 10 * MIN, true);
        say("ten-minutes-old");
        leave(f, "navy|p1", 10 * MIN + 1, true); leave(f, "navy|p1", 10 * MIN + 2, true);
        say("another-look-at-once");
        leave(f, "glass|p1", 10 * MIN + 3, true);
        say("the-first-look-again");
        f.forget(); leave(f, "glass|p1", 10 * MIN + 4, true);
        say("wiped");
        SnapFresh g = new SnapFresh();
        leave(g, "x", 0, false); leave(g, "x", 1, false); leave(g, "x", 2, true); leave(g, "x", 3, true);
        say("two-failures-then-one-good");
        SnapFresh c = new SnapFresh();
        change(c, null, "clean_mode", "on", true); change(c, null, "clean_mode", "keep", "wifi,greeting"); made = 0;
        change(c, "clean-keep-changed", "clean_mode", "keep", "wifi");
        change(c, "clean-prayer-changed", "clean_mode", "prayer", "card");
        change(c, "clean-place-changed", "clean_mode", "place", "top");
        change(c, "a-setting-nobody-listed", "clean_mode", "of_next_year", 1);
        change(c, "a-lock", "Parental", "locked", "a.b");
        change(c, "the-photo-turn-only", "MainActivity", "wallpaperAt", 5L);
        SnapFresh s = new SnapFresh();
        for (int i = 0; i < 6; i++) if (WallFirstFrame.snapshotSettled(i == 0, i != 1, i != 2, i != 3, i != 4, i != 5)) leave(s, "half", i, true);
        say("not-settled");
        if (WallFirstFrame.snapshotSettled(false, true, true, true, true, true)) leave(s, "whole", 9, true);
        say("settled");
        SnapFresh h = new SnapFresh();
        int before = h.wipes(); h.forget();
        System.out.println("written-after-a-wipe " + (h.kept("x", 5, before) || h.has("x", 6, KEEP) ? 1 : 0));
    }
}
