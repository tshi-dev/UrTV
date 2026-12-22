package sa.urtv.home;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * For tests/couch_show_test.py: the couch look's scenes and clock (CouchShow, the real one) under random events, with the screen and the threads played here:
 * the drawing thread's work and the screen's own come one at a time in any mix, files fail to open now and then. After every single step the picture on
 * the screen is whole: a photo with ITS clock and, where the scene has a mountain, the mountain cut out of that clock.
 */
public final class CouchShowRun {
    static final class Shot implements CouchShow.Shot {
        final String scene, time; final boolean cut;
        Shot(String s, String t, boolean c) { scene = s; time = t; cut = c; }
        @Override public String time() { return time; }
    }

    static final class World implements CouchShow.Hands {
        final Random r; final double fail; final String broken;
        final ArrayDeque<Runnable> off = new ArrayDeque<>(), ui = new ArrayDeque<>();
        Runnable timer; Shot front; String photo; boolean none; int shows, minutes, made, sameBroken, brokenRow;
        final List<String> bad = new ArrayList<>();
        World(long seed, double fail, String broken) { r = new Random(seed); this.fail = fail; this.broken = broken; }
        @Override public CouchShow.Shot make(ScenePlan.Scene s, String t) {
            made++;
            if (s.id.equals(broken)) { sameBroken++; brokenRow = Math.max(brokenRow, sameBroken); return null; }
            sameBroken = 0;
            return r.nextDouble() < fail ? null : new Shot(s.id, t, true);
        }
        @Override public CouchShow.Shot again(CouchShow.Shot of, String t) { return r.nextDouble() < fail ? null : new Shot(((Shot) of).scene, t, ((Shot) of).cut); }
        @Override public void off(Runnable x) { off.add(x); }
        @Override public void ui(Runnable x) { ui.add(x); }
        @Override public void show(CouchShow.Shot s, boolean fade) { shows++; front = (Shot) s; photo = front.scene; }
        @Override public void minute(CouchShow.Shot was, CouchShow.Shot now) {
            minutes++;
            if (!((Shot) now).scene.equals(photo)) bad.add("the clock of " + ((Shot) now).scene + " on the photo of " + photo);
            front = (Shot) now;
        }
        @Override public void later(long ms, Runnable x) { timer = x; }
        @Override public void stopLater() { timer = null; }
        @Override public void none(boolean n) { none = n; }
        void step() { if (!off.isEmpty() && (ui.isEmpty() || r.nextBoolean())) off.poll().run(); else if (!ui.isEmpty()) ui.poll().run(); }
        void drain() { while (!off.isEmpty() || !ui.isEmpty()) step(); }
        void whole(String after, boolean began) {
            if (!began) return;
            if (front == null && !none) bad.add("nothing on the screen after " + after);
            if (front != null && (!front.cut || front.time.isEmpty() || !front.scene.equals(photo))) bad.add("half a picture after " + after);
        }
    }

    static List<ScenePlan.Scene> scenes(String... ids) {
        StringBuilder b = new StringBuilder();
        for (String i : ids) b.append(i).append("\tا\tA\t266\t542\t-\t0\tx\n");
        return ScenePlan.parse("couch", b.toString());
    }

    public static void main(String[] a) {
        String[] tiers = {"normal", "mid", "low"};
        for (int tier : new int[] {ScenePlan.NORMAL, ScenePlan.MID, ScenePlan.LOW}) for (int mode = 0; mode < 3; mode++) {
            int bad = 0, shows = 0, minutes = 0, late = 0, brokenRow = 0;
            String first = "";
            for (int seed = 0; seed < 50; seed++) {
                World w = new World(seed, mode == 0 ? 0 : 0.2, mode == 2 ? "golden" : "");
                CouchShow s = new CouchShow(w, tier);
                List<ScenePlan.Scene> all = scenes("night", "golden", "water", "fog", "dawn"), few = scenes("night", "golden"), one = scenes("night");
                int minute = w.r.nextInt(1440);
                s.time(minute / 60 + ":" + minute % 60);
                s.scenes(all);
                s.start();
                w.drain();
                boolean began = w.front != null, open = true;
                for (int e = 0; e < 250; e++) {
                    String what;
                    switch (w.r.nextInt(8)) {
                        case 0: case 1: what = "a minute"; minute = (minute + 1) % 1440; s.time(minute / 60 + ":" + minute % 60); break;
                        case 2: what = "the next scene"; if (w.timer != null) { Runnable t = w.timer; w.timer = null; t.run(); } break;
                        case 3: what = "another set of scenes"; s.scenes(new List[] {all, few, one}[w.r.nextInt(3)]); break;
                        case 4: what = "an app opened or closed"; if (open) s.stop(); else s.start(); open = !open; break;
                        case 5: what = "how long a scene stays"; s.stay(new int[] {20, 60, 300}[w.r.nextInt(3)]); break;
                        case 6: what = "work off the screen's thread"; w.step(); break;
                        default: what = "all the work"; w.drain(); break;
                    }
                    began |= w.front != null;
                    w.whole(what, began);
                    if (w.r.nextInt(3) > 0) { w.step(); w.whole(what + ", one step of work", began); }
                }
                if (!open) s.start();
                w.drain();
                w.whole("the end", began);
                if (mode == 0 && !w.front.time.equals(minute / 60 + ":" + minute % 60)) late++;
                bad += w.bad.size(); if (first.isEmpty() && !w.bad.isEmpty()) first = w.bad.get(0);
                shows += w.shows; minutes += w.minutes; brokenRow = Math.max(brokenRow, w.brokenRow);
            }
            System.out.println(tiers[tier == ScenePlan.NORMAL ? 0 : tier == ScenePlan.LOW ? 2 : 1] + "\t" + mode + "\t" + bad + "\t" + late + "\t" + shows + "\t" + minutes + "\t" + brokenRow + "\t" + first);
        }
        // not one scene opens: the home's own photos (none), and the scenes again when one does
        World w = new World(1, 1, "");
        CouchShow s = new CouchShow(w, ScenePlan.NORMAL);
        s.time("8:47"); s.scenes(scenes("night", "golden")); s.start(); w.drain();
        System.out.println("none\t" + w.none + "\t" + w.made + "\t" + (w.timer != null));
    }
}
