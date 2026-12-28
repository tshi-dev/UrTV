package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «كنبة»: which picture is on the screen, with no Android in it (tests/CouchShowRun.java throws a few hundred random events at it). A picture is WHOLE or
 * it is not shown: the photo and its finished clock (the digits with the scenery already cut out of them, CouchClock) come together, made off the UI thread,
 * and the one before stays on the screen until the new one is complete. So the clock never blinks at the minute, at a scene change or on the way back to the
 * home, and a scene is never shown without its mountain: a picture that cannot be made is tried once more, then the next scene comes.
 */
final class CouchShow {
    /** a whole picture: the time its digits say */
    interface Shot { String time(); }

    /** the hands of it: CouchStage on the TV, a fake in the test. make and again run off the UI thread; null: it could not be made whole */
    interface Hands {
        Shot make(ScenePlan.Scene s, String time);
        Shot again(Shot of, String time);
        void off(Runnable r);          // off the UI thread, one after another
        void ui(Runnable r);
        void show(Shot s, boolean fade);     // another scene: photo and clock at once, over the one before
        void minute(Shot was, Shot now);     // the same scene, its finished clock swapped
        void later(long ms, Runnable r);     // one timer: a new one takes the old one's place
        void stopLater();
        void none(boolean none);       // no scene can be drawn (true), one can again (false)
        long quiet();                  // how long nobody has pressed a key, in ms
    }

    private final Hands hands;
    private final int tier;
    private List<ScenePlan.Scene> scenes = new ArrayList<>();
    private int index = -1, stay = ScenePlan.STAY_S, gen, misses;
    private boolean running, loading, blank;
    private String time = "";
    private Shot shown;

    CouchShow(Hands h, int tier) { hands = h; this.tier = tier; }

    Shot shown() { return shown; }

    /** one piece of work on its way for one picture and one minute: asked for again before it came, it is not done twice */
    static final class Once {
        private Object of;
        private String at;
        boolean ask(Object of, String at) {
            if (of == this.of && at.equals(this.at)) return false;
            this.of = of;
            this.at = at;
            return true;
        }
        void done(Object of, String at) { if (of == this.of && at.equals(this.at)) this.of = this.at = null; }
    }

    /** the set asked last has a picture on the screen, and its digits say the minute of now */
    boolean settled() { return shown != null && index >= 0 && !blank && shown.time().equals(time); }

    /** how long a scene stays; HOLD: it stays for good («الوضع البسيط» without «تبديل المنظر») */
    static final int HOLD = -1;
    void stay(int seconds) { if (seconds != stay) { stay = seconds; if (running && !loading) wait4(); } }

    /** the scenes that take turns now: another set starts at once, over the picture that is showing */
    void scenes(List<ScenePlan.Scene> now) {
        if (now.equals(scenes)) return;
        scenes = now;
        index = -1;
        misses = 0;
        if (now.isEmpty()) blank = false;   // turned off: the next set says for itself whether it opens
        gen++;
        loading = false;
        if (running) next();
    }

    void start() { if (running) return; running = true; if (loading) return; if (index < 0 || waiting()) next(); else wait4(); }   // a scene that did not open is tried again, one alone too

    /** the scenes are on and none of them is on the screen: the next try is due whatever their number */
    private boolean waiting() { return !scenes.isEmpty() && (blank || shown == null); }

    /** the hands took the last picture off the screen (the home's own photos are there now): it is let go, its clock with it */
    void forget() { shown = null; }

    void stop() { running = false; hands.stopLater(); }

    /** for good: what is on its way is dropped */
    void end() { stop(); gen++; loading = false; shown = null; scenes = new ArrayList<>(); }

    void time(String t) {
        if (t == null || t.isEmpty() || t.equals(time)) return;
        time = t;
        if (shown != null) minute(shown, 0);
    }

    /** the new minute's digits, the old ones showing until they are made; failed (no memory): once more, then the next minute */
    private void minute(final Shot of, final int tries) {
        final String t = time;
        hands.off(() -> {
            final Shot s = hands.again(of, t);
            hands.ui(() -> {
                if (shown != of) return;   // another scene came meanwhile, with its own clock
                if (s == null) { if (tries == 0) minute(of, 1); return; }
                shown = s;
                hands.minute(of, s);
                if (!t.equals(time)) minute(s, 0);
            });
        });
    }

    private long every() { return ScenePlan.stayMs(tier, stay == HOLD ? ScenePlan.STAY_S : stay); }

    private void wait4() {
        hands.stopLater();
        if (running && (scenes.size() > 1 && stay != HOLD || waiting())) hands.later(every(), this::turn);
    }

    /** R-775: two whole pictures fading into each other are the dearest thing the home draws (30 pictures a second on a TCL's chip): never while somebody walks the row, it waits for a quiet hand */
    static final long HAND_MS = 3000;
    private void turn() {
        long quiet = hands.quiet();
        if (quiet < HAND_MS && !waiting()) hands.later(HAND_MS - Math.max(0, quiet), this::turn); else next();
    }

    private void next() {
        if (scenes.isEmpty() || loading || time.isEmpty()) { if (time.isEmpty() && running) hands.later(200, this::next); return; }
        load(ScenePlan.next(index, scenes.size()), 0);
    }

    private void load(final int at, final int tries) {
        loading = true;
        hands.stopLater();
        final int g = gen;
        final ScenePlan.Scene sc = scenes.get(at);
        final String t = time;
        hands.off(() -> {
            if (g != gen) return;
            final Shot s = hands.make(sc, t);
            hands.ui(() -> {
                if (g != gen) return;
                if (s != null) { adopt(s, at); return; }
                if (tries == 0) { load(at, 1); return; }
                loading = false;
                index = at;
                if (++misses < scenes.size()) { next(); return; }
                misses = 0;   // not one of them: the home's own photos, and a look again later
                if (!blank) { blank = true; hands.none(true); }
                if (running) hands.later(every(), this::next);
            });
        });
    }

    /** the picture is whole: shown, unless the minute turned while it was made; then its digits first */
    private void adopt(final Shot s, final int at) {
        if (!s.time().equals(time)) {
            final int g = gen;
            final String t = time;
            hands.off(() -> {
                final Shot fresh = hands.again(s, t);
                hands.ui(() -> { if (g == gen) { if (fresh != null) adopt(fresh, at); else put(s, at); } });
            });
            return;
        }
        put(s, at);
    }

    private void put(Shot s, int at) {
        loading = false;
        misses = 0;
        index = at;
        boolean fade = shown != null && ScenePlan.fade(tier);
        shown = s;
        if (blank) { blank = false; hands.none(false); }
        hands.show(s, fade);
        if (!s.time().equals(time)) minute(s, 0);
        wait4();
    }
}
