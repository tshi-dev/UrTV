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

    static final int POLL_MS = 500, ASK_MS = 180_000, KEYS_MS = 120_000, ASK_HAND_MS = 90_000, HOME_MS = 120_000, MORE_MS = 120_000, WAIT_MS = 60_000, WATCH_MS = 240_000;
    /** the rescue comes this long after a stage's own end, when nobody ended it */
    static final int SPARE_MS = 45_000;
    /** Home was pressed and another screen is in front: ours has this long to come */
    static final int HOME_COMES_MS = 10_000;

    static final String NOT_OFFERED = "الشاشة الأصلية بقيت كما هي في هذا التلفزيون: ما جرّبنا تلفزيونك شاشة رئيسية على هذا الموديل بعد. افتح تلفزيونك من أيقونته في صف التطبيقات، وشاشة التوقف تشتغل كالعادة.",
        NOT_STARTED = "ما بدأت تجربة الريموت، فبقيت الشاشة الأصلية كما هي. افتح تلفزيونك من أيقونته في صف التطبيقات.",
        BY_MOUSE = "التجربة تبدأ بزر اختيار من ريموت التلفزيون. ما وصلنا منه شي، فبقيت الشاشة الأصلية مثل ما هي.",
        NO_STOCK = "ما شفنا الشاشة الأصلية تفتح في هذا التلفزيون، فما بدّلنا الشاشة الرئيسية. افتح تلفزيونك من أيقونته في صف التطبيقات.",
        NOT_ARMED = "ما قدرنا نضبط مفتاح الأمان، فما بدّلنا الشاشة الرئيسية.",
        OWED = "باقي نرجّع الشاشة الأصلية من التجربة السابقة، وبعدها تقدر تجرّب الريموت من جديد. خلّ التلفزيون شغال وجرّب بعد شوي.",
        PASSED = "الريموت يشتغل مع تلفزيونك، وصار هو الشاشة الرئيسية.",
        NO_ADDON = "إضافات تلفزيونك ما اشتغلت، فرجّعنا الشاشة الأصلية للتلفزيون. تأكد من الإنترنت وأعد تشغيل التلفزيون، ثم جهّزه مرة ثانية.",
        BACK = "ما خلصت تجربة الريموت، فرجّعنا الشاشة الأصلية للتلفزيون. تلفزيونك يبقى تطبيق تفتحه من أيقونته.";

    private Stage stage = Stage.NONE;
    private Answer answer;
    private long left, awayFor = -1;
    private boolean moreUsed, hand, refused;
    /** the trial did not pass and the TV's own home is being put back: no page of ours comes over it any more (R-1033) */
    private boolean over;
    /** R-621: the trial's page is in front; our home came at Home and another screen took its place; the add-on's watch may still be tried for that */
    private boolean page, gone, watchLeft;
    /** this trial's number (HomeBook): every word about it carries it, so a word that comes late counts for no other trial. Only the trial's own thread uses it */
    private String id = "";
    private Runnable listener;

    synchronized Stage stage() { return stage; }
    synchronized int secondsLeft() { return (int) (left / 1000); }
    synchronized boolean moreLeft() { return !moreUsed && stage != Stage.ASK && stage != Stage.WAIT && stage != Stage.WORKING && stage != Stage.NONE; }
    synchronized boolean live() { return stage != Stage.NONE && !over; }
    /** the person picked our home by hand in the TV's settings; this is no part of a setup */
    synchronized boolean byHand() { return hand; }
    /** the state, with the person's no to the trial by hand: it counts from the moment they said it, also while the disk does not take the word */
    synchronized HomeTrust asked(HomeTrust t) {
        if (!refused || t.state != HomeTrust.State.NONE && t.state != HomeTrust.State.SAFE) return t;
        if (!"1".equals(t.get("asked"))) return t.with("asked", 1);
        refused = false;
        return t;
    }
    private void notTaken(SetupRunner.Host h) { synchronized (this) { refused = true; } h.trialNotTaken(); }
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
    synchronized void away() { page = false; if (home(stage) && awayFor < 0) awayFor = 0; }
    /** the trial's page is in front again: a leave of before (the setup's page over it) counts no longer */
    synchronized void back() { awayFor = -1; }
    synchronized void pageBack() { page = true; gone = false; }
    /** our home is in front and its window has the keys (not a chooser over it) */
    synchronized void homeCame() { page = false; gone = false; if (home(stage) && answer == null) answer = Answer.DONE; }
    /** our home was in front and lost the keys, and not to this trial's page (some makers' homes open themselves a moment after every press of Home) */
    synchronized void homeLeft() { if (!page) gone = true; }

    static boolean home(Stage s) { return s == Stage.HOME || s == Stage.HOME_AGAIN; }

    private void set(Stage s, long ms) {
        Runnable l;
        synchronized (this) { stage = s; answer = null; left = ms; awayFor = -1; if (s == Stage.NONE) over = false; l = listener; }
        if (l != null) l.run();
    }

    private Answer wait(Stage s, long ms, SetupRunner.Host h, boolean arm) throws IOException {
        if (arm && !h.trialArm(id, ms + SPARE_MS)) throw new IOException("the trial's safety switch");
        if (arm) h.trialNote(id, "step", s.name());
        set(s, ms);
        boolean more = false;
        while (true) {
            boolean rearm;
            long now;
            synchronized (this) {
                if (answer != null) return answer;
                if (left <= 0) return Answer.TIMEOUT;
                if (s == Stage.KEYS_AFTER && watchLeft) awayFor = !gone ? -1 : Math.max(awayFor, 0);
                if (awayFor >= HOME_COMES_MS) return Answer.NO_HOME;
                rearm = arm && moreUsed && !more;
                now = left;
            }
            if (rearm) { more = true; if (!h.trialArm(id, now + SPARE_MS)) throw new IOException("the trial's safety switch"); }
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
        if (c.engine.trust().owed()) return said(c, SetupEngine.Status.SKIPPED, OWED);
        if (!c.engine.stockSeen()) return said(c, SetupEngine.Status.SKIPPED, NO_STOCK);
        SetupRunner.beforeClear(c);
        boolean armed = false;
        synchronized (this) { moreUsed = false; hand = false; }
        try {
            Answer a = wait(Stage.ASK, ASK_MS, h, false);
            if (a == Answer.MOUSE) return said(c, SetupEngine.Status.SKIPPED, BY_MOUSE);
            if (a != Answer.DONE) return said(c, SetupEngine.Status.SKIPPED, NOT_STARTED);
            set(Stage.WORKING, 0);
            id = h.trialStart(WATCH_MS);   // the one place of a setup that starts a trial: after the person's OK
            if (id.isEmpty()) return said(c, SetupEngine.Status.SKIPPED, NOT_ARMED);   // nothing was written, nothing is switched
            armed = true;   // from here every way out but a pass is the rescue
            SetupEngine.Result sw = c.engine.trialSwitch(id);
            if (sw.status != SetupEngine.Status.DONE || !c.engine.trust().mayAnswer()) return failed(c, "switch", BACK);
            String broke = proof(h, c);
            if (broke != null) return failed(c, broke, "watch".equals(broke) ? NO_ADDON : BACK);
            armed = false;
            try {
                c.engine.confirmTrial();
                SetupRunner.clearPassed(c);
            } catch (IOException e) { c.out.line(PASSED); throw e; }   // it passed: only the last words to the TV did not arrive, the next setup says them (SetupRunner.clearedBefore)
            c.runner.wantScreen();
            return said(c, SetupEngine.Status.DONE, PASSED);
        } catch (IOException | RuntimeException e) {
            if (armed) h.trialFail(id, "adb");
            if (armed && SetupRunner.appsOwed(c)) c.out.line(SetupRunner.KEEP_USB);
            throw e;
        } finally {
            set(Stage.NONE, 0);
        }
    }

    /** what the person does with the remote, from the squares to the last ones. null: all of it, and PASSED is written; else the step where it ended. {@code c} null: no setup (byHand) */
    private String proof(SetupRunner.Host h, SetupRunner.Context c) throws IOException {
        if (wait(Stage.KEYS, KEYS_MS, h, true) != Answer.DONE) return "keys";
        if (c != null) {   // the remote works on our home: now the extra apps go off, and everything after this asks the remote again without them
            set(Stage.WORKING, 0);
            if (!h.trialArm(id, WATCH_MS)) return "arm";
            SetupRunner.clearApps(c, id, WATCH_MS);
            if (!c.engine.trust().live(id)) return "clear";   // the rescue ended it meanwhile
        }
        Answer a = wait(Stage.HOME, HOME_MS, h, true);
        boolean came = a == Answer.DONE;
        if (came) { synchronized (this) { watchLeft = c != null; } a = wait(Stage.KEYS_AFTER, KEYS_MS, h, true); }
        if (a == Answer.NO_HOME && c != null) {   // the TV sends Home to its own home (Google TV), or that home opens itself over ours a moment later (R-621): the add-on's watch, or the wizard's catch, then the person presses again
            set(Stage.WORKING, 0);
            if (!h.trialArm(id, WATCH_MS)) return "arm";
            if (!watch(c)) return "watch";
            c.engine.backToSetup();   // that page opens the trial's again
            a = wait(Stage.HOME_AGAIN, HOME_MS, h, true);
            came = a == Answer.DONE;
            if (came) { synchronized (this) { watchLeft = false; } a = wait(Stage.KEYS_AFTER, KEYS_MS, h, true); }   // only once: what the watch cannot hold is not passed
        }
        if (a != Answer.DONE) return came ? "keys_after_home" : a == Answer.NO_HOME ? "home" : "home_key";
        if (wait(Stage.WAIT, WAIT_MS, h, true) == Answer.NO) return "keys_late";
        if (wait(Stage.KEYS_LATE, KEYS_MS, h, true) != Answer.DONE) return "keys_late";
        return h.trialPass(id) ? null : "save";
    }

    /** the page of {@link #runByHand} may open: false when a trial goes on already */
    synchronized boolean takeHand() {
        if (stage != Stage.NONE) return false;
        hand = true; moreUsed = false; stage = Stage.ASK; answer = null; left = ASK_HAND_MS; awayFor = -1;
        return true;
    }

    /**
     * The person picked our home by hand in the TV's settings, and this TV's remote was never tried with it: the same proof, with nothing to switch (Home is ours already) and no adb
     * needed. Not started (no answer, «افتح الشاشة الأصلية», a mouse): from then on a Home press is passed on to the TV's own home. Failed: the rescue. After {@link #takeHand}. True: passed.
     */
    boolean runByHand(SetupRunner.Host h) {
        id = "";
        try {
            if (wait(Stage.ASK, ASK_HAND_MS, h, false) == Answer.DONE) {
                set(Stage.WORKING, 0);
                id = h.trialStart(WATCH_MS);
                if (!id.isEmpty()) {
                    String broke = proof(h, null);
                    if (broke != null) h.trialFail(id, broke);
                    return broke == null;
                }
            }
            notTaken(h);
        } catch (IOException | RuntimeException e) {
            if (id.isEmpty()) notTaken(h); else h.trialFail(id, "error");
        } finally {
            set(Stage.NONE, 0);
        }
        return false;
    }

    /** «إضافات تلفزيونك» on and allowed for the rest of the trial; where the setup wizard keeps Home, its Home catch too (R-409) */
    private boolean watch(SetupRunner.Context c) throws IOException {
        SetupEngine.Result on = SetupRunner.install(c).addon();
        if (on.status == SetupEngine.Status.DONE) on = c.engine.enableWatch();
        if (on.status != SetupEngine.Status.DONE || !c.engine.boundWithin(SetupEngine.BOUND_WAIT_MS) || !c.host.trialNote(id, "watch", "1")) return false;
        c.host.homeWanted(true);
        if (c.engine.wizardHoldsHome()) c.host.homeCatchOn();
        return true;
    }

    private SetupEngine.Result failed(SetupRunner.Context c, String step, String why) throws IOException {
        synchronized (this) { over = true; }   // R-1033: our own pages came back over the TV's home while it was looked for, so it was «not seen», and Home stayed with ours
        c.host.trialFail(id, step);            // FAILED is written, the add-on told, the TV's own home opened, and the rescue goes on by itself from here
        SetupEngine.Result back;
        try { back = c.engine.rescueBack(); }   // the same give-back at once over the connection that is open now
        finally { c.runner.wantScreen(); }      // only now: our home opens the setup's page again as soon as it is asked for
        if (back.status == SetupEngine.Status.DONE) c.host.trialBack();   // the rescue's own connection may never open: «السماح» without «دائماً» counts for this one only (R-618)
        if (SetupRunner.appsOwed(c) && back.status != SetupEngine.Status.DONE && c.engine.trust().owed()) c.out.line(SetupRunner.KEEP_USB);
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
