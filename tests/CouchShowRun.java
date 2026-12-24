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

    static class World implements CouchShow.Hands {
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
        @Override public void later(long ms, Runnable x) { timer = x; wait = ms; }
        @Override public void stopLater() { timer = null; }
        @Override public void none(boolean n) { none = n; }
        long quiet = 1_000_000, wait;
        @Override public long quiet() { return quiet; }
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
        // one scene alone that does not open: tried again after its stay, after an app, and after another stay is chosen; and shown the moment it opens
        for (int how = 0; how < 3; how++) {
            final boolean[] opens = {false};
            World o = new World(1, 0, "") { @Override public CouchShow.Shot make(ScenePlan.Scene s, String t) { made++; return opens[0] ? new Shot(s.id, t, true) : null; } };
            CouchShow one = new CouchShow(o, ScenePlan.NORMAL);
            one.time("8:47"); one.scenes(scenes("night")); one.start(); o.drain();
            boolean blank = o.none && o.front == null;
            if (how == 1) { one.stop(); one.start(); o.drain(); }
            if (how == 2) one.stay(300);
            boolean due = o.timer != null;
            opens[0] = true;
            if (o.timer != null) { Runnable t = o.timer; o.timer = null; t.run(); o.drain(); }
            System.out.println("one\t" + how + "\t" + blank + "\t" + due + "\t" + (o.front != null && !o.none) + "\t" + (o.timer == null));
        }
        // the hands took the picture down: its clock is not made any more, and the next start brings a scene again
        World g = new World(1, 0, "");
        CouchShow d = new CouchShow(g, ScenePlan.NORMAL);
        d.time("8:47"); d.scenes(scenes("night")); d.start(); g.drain();
        d.stop(); d.scenes(new ArrayList<>()); d.forget(); g.minutes = 0; d.time("8:48"); g.drain();
        boolean quiet = g.minutes == 0;
        d.scenes(scenes("night")); d.start(); g.drain();
        System.out.println("gone\t" + quiet + "\t" + (g.shows == 2 && g.front.time.equals("8:48")));
        // «الوضع البسيط» without «تبديل المنظر»: of five scenes the first stays for good, its clock goes on; one that does not open is still asked for again
        World h = new World(1, 0, "");
        CouchShow k = new CouchShow(h, ScenePlan.NORMAL);
        k.stay(CouchShow.HOLD); k.time("8:47"); k.scenes(scenes("night", "golden", "water", "fog", "dawn")); k.start(); h.drain();
        boolean still = h.timer == null && h.shows == 1;
        k.time("8:48"); h.drain(); k.stop(); k.start(); h.drain();
        still &= h.timer == null && h.shows == 1 && h.front.time.equals("8:48");
        k.stay(60);
        World hb = new World(1, 1, "");
        CouchShow kb = new CouchShow(hb, ScenePlan.NORMAL);
        kb.stay(CouchShow.HOLD); kb.time("8:47"); kb.scenes(scenes("night", "golden")); kb.start(); hb.drain();
        System.out.println("hold\t" + still + "\t" + (h.timer != null) + "\t" + (hb.none && hb.timer != null));
        // R-775: the turn waits for a quiet hand: no change while keys are pressed, the change comes three quiet seconds after the last one
        World q = new World(1, 0, "");
        CouchShow t2 = new CouchShow(q, ScenePlan.NORMAL);
        t2.time("8:47"); t2.scenes(scenes("night", "golden")); t2.start(); q.drain();
        long stay = q.wait; int before = q.shows;
        q.quiet = 400; Runnable due = q.timer; q.timer = null; due.run(); q.drain();
        boolean held = q.shows == before && q.timer != null && q.wait == 2600;
        q.quiet = 0; due = q.timer; q.timer = null; due.run(); q.drain();
        held &= q.shows == before && q.timer != null && q.wait == 3000;
        q.quiet = 3000; due = q.timer; q.timer = null; due.run(); q.drain();
        System.out.println("hand\t" + (stay == 20_000) + "\t" + held + "\t" + (q.shows == before + 1 && q.wait == 20_000));
        // the minute over the home's own photo is said twice (couchMinute and CouchHome.tick): one clock is made; another photo or minute, or one that failed: again
        CouchShow.Once m = new CouchShow.Once();
        Object photo = new Object(), other = new Object();
        StringBuilder b = new StringBuilder();
        b.append(m.ask(photo, "8:47")).append(m.ask(photo, new String("8:47"))).append(m.ask(photo, "8:48")).append(m.ask(other, "8:48"));
        m.done(photo, "8:48");   // an older one came back: the one on its way still counts
        b.append(m.ask(other, "8:48"));
        m.done(other, "8:48");
        b.append(m.ask(other, "8:48"));
        System.out.println("once\t" + b);
    }
}
