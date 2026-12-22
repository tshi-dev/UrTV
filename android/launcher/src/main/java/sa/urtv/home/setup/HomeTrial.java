package sa.urtv.home.setup;

import java.io.IOException;

/**
 * 4.4, the home trial: our home becomes this TV's home only after a person completed it with the TV's own remote. The setup's thread runs {@link #run}; the screen
 * (TrialActivity) shows {@link #stage} and says what the person did. The proof is the person finishing the moving squares with keys, several times and also after a real press
 * of Home: a single key is no proof (reports: the remote moved a moment, then nothing). Nothing here sends a key. Every stage has a time limit; the rescue's own clock
 * stands behind each one (Host.trialArm), so it also comes when this process hangs or is killed. No Android in here: tests/HomeTrialRun.java.
 */
final class HomeTrial {
    enum Stage { NONE, ASK, KEYS, HOME, HOME_AGAIN, KEYS_AFTER, WAIT, KEYS_LATE, WORKING }
    enum Answer { DONE, NO, MOUSE, NO_HOME, TIMEOUT }

    static final HomeTrial LIVE = new HomeTrial();

    static final int POLL_MS = 500, ASK_MS = 180_000, KEYS_MS = 120_000, HOME_MS = 120_000, MORE_MS = 120_000, WAIT_MS = 60_000, WATCH_MS = 240_000;
    /** the rescue comes this long after a stage's own end, when nobody ended it */
    static final int SPARE_MS = 45_000;
    /** Home was pressed and another screen is in front: ours has this long to come */
    static final int HOME_COMES_MS = 10_000;

    static final String NOT_OFFERED = "الشاشة الأصلية بقيت كما هي في هذا التلفزيون: ما جرّبنا تلفزيونك شاشة رئيسية على هذا الموديل بعد. افتح تلفزيونك من أيقونته في صف التطبيقات، وشاشة التوقف تشتغل كالعادة.",
        NOT_STARTED = "ما بدأت تجربة الريموت، فبقيت الشاشة الأصلية كما هي. افتح تلفزيونك من أيقونته في صف التطبيقات.",
        BY_MOUSE = "التجربة تبدأ بزر «اختيار» من ريموت التلفزيون. ما وصلنا منه شيء، فبقيت الشاشة الأصلية كما هي.",
        NO_STOCK = "ما شفنا الشاشة الأصلية تفتح في هذا التلفزيون، فما بدّلنا الشاشة الرئيسية. افتح تلفزيونك من أيقونته في صف التطبيقات.",
        NOT_ARMED = "ما قدرنا نضبط مفتاح الأمان، فما بدّلنا الشاشة الرئيسية.",
        PASSED = "الريموت يشتغل مع تلفزيونك، وصار هو الشاشة الرئيسية.",
        BACK = "ما اكتملت تجربة الريموت، فرجّعنا الشاشة الأصلية للتلفزيون. تلفزيونك يبقى تطبيق تفتحه من أيقونته.";

    private Stage stage = Stage.NONE;
    private Answer answer;
    private long left, awayFor = -1;
    private boolean moreUsed;
    private Runnable listener;

    synchronized Stage stage() { return stage; }
    synchronized int secondsLeft() { return (int) (left / 1000); }
    synchronized boolean moreLeft() { return !moreUsed && stage != Stage.ASK && stage != Stage.WAIT && stage != Stage.WORKING && stage != Stage.NONE; }
    synchronized boolean live() { return stage != Stage.NONE; }
    synchronized void setListener(Runnable r) { listener = r; }

    /** the person did what this stage asks; a late word of an earlier stage counts for nothing */
    synchronized void done(Stage s) { if (s == stage && answer == null) answer = Answer.DONE; }
    /** «ريموتي ما يشتغل», or «إلغاء» */
    synchronized void no() { if (stage != Stage.NONE && answer == null) answer = Answer.NO; }
    /** the start button was pressed with a mouse */
    synchronized void byMouse() { if (stage == Stage.ASK && answer == null) answer = Answer.MOUSE; }
    /** «أعطني وقت أكثر», once */
    synchronized boolean more() { if (!moreLeft()) return false; moreUsed = true; left += MORE_MS; return true; }
    /** Home was pressed: the trial's page is not in front any more */
    synchronized void away() { if (home(stage) && awayFor < 0) awayFor = 0; }
    /** our home is in front and its window has the keys (not a chooser over it) */
    synchronized void homeCame() { if (home(stage) && answer == null) answer = Answer.DONE; }

    static boolean home(Stage s) { return s == Stage.HOME || s == Stage.HOME_AGAIN; }

    private void set(Stage s, long ms) {
        Runnable l;
        synchronized (this) { stage = s; answer = null; left = ms; awayFor = -1; l = listener; }
        if (l != null) l.run();
    }

    private Answer wait(Stage s, long ms, SetupRunner.Host h, boolean arm) throws IOException {
        if (arm && !h.trialArm(ms + SPARE_MS)) throw new IOException("the trial's safety switch");
        if (arm) h.trialNote("step", s.name());
        set(s, ms);
        boolean more = false;
        while (true) {
            boolean rearm;
            long now;
            synchronized (this) {
                if (answer != null) return answer;
                if (left <= 0) return Answer.TIMEOUT;
                if (awayFor >= HOME_COMES_MS) return Answer.NO_HOME;
                rearm = arm && moreUsed && !more;
                now = left;
            }
            if (rearm) { more = true; if (!h.trialArm(now + SPARE_MS)) throw new IOException("the trial's safety switch"); }
            h.sleep(POLL_MS);
            synchronized (this) { left -= POLL_MS; if (awayFor >= 0) awayFor += POLL_MS; }
        }
    }

    /**
     * The home step of a TV whose remote has not proved itself. DONE: ours is the home (PASSED), or the TV's own home was left as it is on purpose; FAILED: it was tried and given
     * back. An IOException only before the switch, or when the give-back over this connection failed (the rescue goes on by itself).
     */
    SetupEngine.Result run(SetupRunner.Context c) throws IOException {
        SetupRunner.Host h = c.host;
        SetupEngine.Result pre = c.engine.home();   // a TV that keeps its own home, or one whose home is not known: said as always, nothing switched
        if (!SetupEngine.NEEDS_TRIAL.equals(pre.message)) return pre;
        if (!h.trialOffered(c.engine.testedFirmware())) return said(c, SetupEngine.Status.DONE, NOT_OFFERED);
        if (!c.engine.stockSeen()) return said(c, SetupEngine.Status.SKIPPED, NO_STOCK);
        boolean armed = false;
        synchronized (this) { moreUsed = false; }
        try {
            Answer a = wait(Stage.ASK, ASK_MS, h, false);
            if (a == Answer.MOUSE) return said(c, SetupEngine.Status.SKIPPED, BY_MOUSE);
            if (a != Answer.DONE) return said(c, SetupEngine.Status.SKIPPED, NOT_STARTED);
            set(Stage.WORKING, 0);
            armed = true;   // from here every way out but a pass is the rescue
            if (!h.trialArm(WATCH_MS)) return failed(c, "arm", NOT_ARMED);
            SetupEngine.Result sw = c.engine.trialSwitch();
            if (sw.status != SetupEngine.Status.DONE || !c.engine.trust().mayAnswer()) return failed(c, "switch", BACK);
            if (wait(Stage.KEYS, KEYS_MS, h, true) != Answer.DONE) return failed(c, "keys", BACK);
            a = wait(Stage.HOME, HOME_MS, h, true);
            if (a == Answer.NO_HOME) {   // the TV sends Home to its own home (Google TV): the add-on's watch, or the wizard's catch, then the person presses again
                set(Stage.WORKING, 0);
                if (!h.trialArm(WATCH_MS)) return failed(c, "arm", BACK);
                if (!watch(c)) return failed(c, "watch", BACK);
                c.engine.backToSetup();   // that page opens the trial's again
                a = wait(Stage.HOME_AGAIN, HOME_MS, h, true);
            }
            if (a != Answer.DONE) return failed(c, a == Answer.NO_HOME ? "home" : "home_key", BACK);
            if (wait(Stage.KEYS_AFTER, KEYS_MS, h, true) != Answer.DONE) return failed(c, "keys_after_home", BACK);
            if (wait(Stage.WAIT, WAIT_MS, h, true) == Answer.NO) return failed(c, "keys_late", BACK);
            if (wait(Stage.KEYS_LATE, KEYS_MS, h, true) != Answer.DONE) return failed(c, "keys_late", BACK);
            if (!h.trialPass()) return failed(c, "save", BACK);
            armed = false;
            c.engine.confirmTrial();
            c.runner.wantScreen();
            return said(c, SetupEngine.Status.DONE, PASSED);
        } catch (IOException | RuntimeException e) {
            if (armed) h.trialFail("adb");
            throw e;
        } finally {
            set(Stage.NONE, 0);
        }
    }

    /** «إضافات تلفزيونك» on and allowed for the rest of the trial; where the setup wizard keeps Home, its Home catch too (R-409) */
    private static boolean watch(SetupRunner.Context c) throws IOException {
        SetupEngine.Result on = SetupRunner.install(c).addon();
        if (on.status == SetupEngine.Status.DONE) on = c.engine.enableWatch();
        if (on.status != SetupEngine.Status.DONE || !c.engine.boundWithin(SetupEngine.BOUND_WAIT_MS) || !c.host.trialNote("watch", "1")) return false;
        c.host.homeWanted(true);
        if (c.engine.wizardHoldsHome()) c.host.homeCatchOn();
        return true;
    }

    private static SetupEngine.Result failed(SetupRunner.Context c, String step, String why) throws IOException {
        c.host.trialFail(step);            // FAILED is written, the add-on told, the TV's own home opened, and the rescue goes on by itself from here
        c.runner.wantScreen();
        c.engine.rescueBack();             // the same give-back at once over the connection that is open now
        return said(c, SetupEngine.Status.FAILED, why);
    }

    private static SetupEngine.Result said(SetupRunner.Context c, SetupEngine.Status s, String m) { c.out.line(m); return new SetupEngine.Result(s, m); }

    /**
     * The moving squares: 3 by 3, one lit. The person moves the frame to it with the arrows and presses OK, and the next one lights: four squares that need all four arrows. The
     * keys are counted here, nothing of Android's focus is asked, and a mouse does nothing.
     */
    static final class Squares {
        static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3;
        private static final int[][] WAYS = {{1, 2, 7, 6}, {3, 0, 5, 8}, {7, 8, 1, 0}};   // from the middle: each way needs every arrow
        private final int[] lit;
        int at = 4, hits;

        Squares(int round) { lit = WAYS[Math.abs(round) % WAYS.length]; }

        int target() { return hits < lit.length ? lit[hits] : -1; }
        boolean done() { return hits >= lit.length; }
        int count() { return lit.length; }

        /** false: the frame is at that edge (the key may go on to the buttons) */
        boolean move(int way) {
            int r = at / 3, col = at % 3;
            if (way == UP) r--; else if (way == DOWN) r++; else if (way == LEFT) col--; else col++;
            if (r < 0 || r > 2 || col < 0 || col > 2) return false;
            at = r * 3 + col;
            return true;
        }

        /** OK: true when it was the lit one */
        boolean ok() { if (at != target()) return false; hits++; return true; }
    }
}
