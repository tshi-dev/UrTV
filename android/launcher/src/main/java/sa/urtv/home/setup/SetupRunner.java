package sa.urtv.home.setup;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one setup run of this process. The TV's own button («جهّز كل شي» in «إعداد تلفزيوني») and, later, the phone start runs here and only read from here: ONE run at a
 * time (a second start while one runs is «busy»), a model of its steps (pending, running, done, skipped, failed, each with its reason) and a bounded
 * ring of its lines with sequence numbers, so a screen or a phone that comes back asks for «the lines since n». The run lives on its own thread (on the
 * TV a foreground service holds the process, see SetupService), so it outlives the screen that started it.
 * The full run («FULL») writes its step pointer to runner.txt BEFORE each step: a TV restart in the middle (the measurement restarts it on purpose)
 * resumes from there through the boot path (SetupBootReceiver). A step that is not safe to repeat (the home switch) is never run a second time after
 * a cut: it is reported as cut, and the person presses «جهّز كل شي» for it. Plain Java (no Android) so tests/SetupRunnerRun.java runs it on a JVM.
 * There is one way to set the TV up: the full run. After the TV's prompt is accepted and the precheck (read only) is done, the run reads what it would
 * change (the Preview: the start screen's real counts) and WAITS for the person's «ابدأ» (confirm) before anything is changed; no answer in ten minutes,
 * or «إلغاء», ends it with nothing changed. It pauses ONCE more, before the home switch, when the TV's setup wizard owns the saved Wi-Fi (install.sh's
 * step 0): the person forgets the network and joins it again, then presses «كمّل», which resumes the run at the home switch (await=wifi in runner.txt).
 * While a run goes (from the prompt to the end) our own screensaver does not start (SetupHold, asked by the screensaver), and when the prompt got no
 * answer in 20 s the screen says how to clear a prompt the TV left pending (PROMPT_LATE).
 */
final class SetupRunner {
    enum Kind { UNDO, FULL, ANSWERS }
    enum State { PENDING, RUNNING, DONE, SKIPPED, FAILED }
    enum Start { STARTED, BUSY, NOTHING }

    /** One step as a screen or the phone shows it. */
    static final class Step {
        final String id;
        State state = State.PENDING;
        String reason = "";
        long startedMs, endedMs;
        Step(String id) { this.id = id; }
        Step copy() { Step s = new Step(id); s.state = state; s.reason = reason; s.startedMs = startedMs; s.endedMs = endedMs; return s; }
    }

    /** One line of the run, with its number (1, 2, 3 … for the life of the process). */
    static final class Line {
        final long seq;
        final String text;
        Line(long seq, String text) { this.seq = seq; this.text = text; }
    }

    /** How a run ended: the sentence the screen shows, and whether it is shown as a problem (red). wifi: paused for the Wi-Fi (the screen asks, «كمّل»). */
    static final class End {
        final String text;
        final boolean bad, wifi;
        /** 4.4: the run never got in (the prompt was cancelled, or got no answer): the screen offers «جهّز كل شي» again, first */
        final boolean retry;
        End(String text, boolean bad) { this(text, bad, false); }
        End(String text, boolean bad, boolean wifi) { this.text = text; this.bad = bad; this.wifi = wifi; this.retry = CANCELLED_TEXT.equals(text) || NOT_ACCEPTED_TEXT.equals(text) || NO_DIALOG_TEXT.equals(text); }
    }

    /** What the full run would do on this TV, read (nothing changed) after the precheck: the start screen's plan and its real counts. */
    static final class Preview {
        int safe = -1;                // apps of the safe list installed and on now (-1: the TV did not say)
        boolean trial, stays;         // 4.4: the home comes by the remote's trial, or the TV keeps its own home (HomeTrial)
        boolean tested;               // 4.4: this firmware was tested with TV apps turned off (HomeKeep.tested); else nothing is turned off
        boolean saverInstalled, tvbro, smarttube, tcl, restarts, homeOurs, wifiAsk;
        java.util.List<String> have = new java.util.ArrayList<>();   // 4.3: the suggested apps already on the TV (their boxes say so)
    }

    /** What the person chose for a full run. */
    static final class Options {
        boolean extras = true;    // TV Bro and SmartTube (the owner's choice: on unless the person unticks them)
        java.util.List<String> picks;   // 4.3: the ticked apps of «تطبيقات مقترحة» (SuggestedApps ids); null = the ones ticked at first
        Map<String, Boolean> answers = new LinkedHashMap<>();   // ANSWERS: the person's yes/no to the community list's questions
        /**
         * 4.4 (a Skyworth IRIS on Android 14 stopped at 26 % every time: the «before» reading restarted the TV and the run did not come back): the full
         * measure (a restart and 3 minutes each) only when asked for; by default one quick reading before and one after, no restart, as optimize/run.sh
         */
        boolean fullMeasure;
    }

    /** One connection to the TV with an engine on it (SetupSession on the TV, a fake in the tests). */
    interface Session extends Closeable {
        SetupEngine engine();
        SetupEngine.Shell shell();
        /** `exec:` with a stream: an APK's bytes to `cmd package install -S` (AdbClient.exec). */
        String exec(String command, java.io.InputStream data, long size) throws IOException;
        @Override void close();
    }

    /** What the runner needs from the platform. */
    interface Host {
        Session open(int approvalMs, AdbClient.Approval approval, SetupEngine.Out out) throws IOException;
        SetupEngine.Store store();
        /** Runs the job on a thread that survives the screen (a foreground service holds the process on the TV). */
        void spawn(Runnable job);
        /** After EVERY end of a run, when its connection is closed (4.4: the ADB key is kept between the steps, SetupSession.keepKey; undone() deletes it). */
        void finished();
        /** 4.4: a full run ended: what went wrong in it, one line each (ProblemReport); {@code whole}: its own report was written. Only sent when the person said yes */
        default void trouble(String wrong, boolean whole) { }
        /** 4.4 review F20: «تراجع» ended and its step is done: the ADB key goes now (SetupSession.dropKey), unless something still waits for it. */
        default void undone() { }
        /**
         * Before a fresh run (a full one that does not resume, or the undo): an ADB key a run before kept (a switch was pending then) goes now when
         * nothing is pending any more, so a new run never gets in on an old «السماح دائماً» (tester step 18: the second run did not ask).
         */
        default void freshKey() { }
        /** 4.4: «إضافات تلفزيونك» learns whether the person's chosen home is ours (its watch then works without the HOME role); quiet without it */
        default void homeWanted(boolean wanted) { }
        /** R-1934: this TV takes Home back at its start, and the add-on that holds it there is not on */
        default boolean watchOpen() { return false; }
        /** 4.4, the home trial (HomeTrial): may it be offered on this TV ({@code tested}: its firmware is on tested-tvs.txt); no = the TV keeps its own home */
        default boolean trialOffered(boolean tested) { return false; }
        /** the trial goes on for at most {@code ms}; then the rescue comes by itself, also when this process is gone. False: it could not be set */
        default boolean trialArm(String id, long ms) { return false; }
        /** a new trial, right after the person's OK: its number for every other word here; "" when it could not be written or its alarm not set */
        default String trialStart(long ms) { return ""; }
        default boolean trialNote(String id, String key, String value) { return false; }
        default boolean trialPass(String id) { return false; }
        /** the trial offered to the person who picked our home by hand was not taken */
        default void trialNotTaken() { }
        /** the rescue, now */
        default void trialFail(String id, String step) { }
        /** the setup's own connection gave Home and the apps back: Android is asked, and the debt ends when it says so too */
        default void trialBack() { }
        /** 4.4 (R-409): the setup wizard owns Home here: «إضافات تلفزيونك»'s Home key catch turned on (true when the add-on said on); quiet without it */
        default boolean homeCatchOn() { return false; }
        void sleep(int ms) throws IOException;
        long now();
        /** A file of the app's assets (setup/community.txt), null when it is not there. */
        String asset(String name);
        /** A text from the internet (UAD-ng's ratings, a GitHub release list), null when it cannot be fetched. */
        String fetch(String url, int maxBytes);
        /** Downloads and reads APKs; knows this app's signer and the installed apps (PackageManager on the TV). */
        SetupInstall.Apks apks();
        /** This app's version as the screen says it («4.0 (build 151)»). */
        String appVersion();
        /** Runs r once, ms from now, on another thread (the prompt's 20 s notice); the tests run it by hand. */
        void later(int ms, Runnable r);
    }

    /** One step of a plan: what it runs, and whether it may run a second time after it was cut off (a restart, a killed process). */
    interface Body { SetupEngine.Result run(Context c) throws IOException; }

    static final class Def {
        final String id;
        final boolean repeatable;
        final Body body;
        Def(String id, boolean repeatable, Body body) { this.id = id; this.repeatable = repeatable; this.body = body; }
    }

    /** What a step gets: the engine, the shell, the store, the options, and the run's own lines. */
    static final class Context {
        final SetupEngine engine;
        Session session;
        final SetupEngine.Shell shell;
        final SetupEngine.Store store;
        final Options options;
        final SetupEngine.Out out;
        final SetupRunner runner;
        final Host host;
        SetupEngine.Result cleared, clearedMore;   // what clearApps did in this run's trial
        boolean asked;
        String rated;                              // UAD-ng's list, fetched once
        Context(SetupEngine engine, SetupEngine.Shell shell, SetupEngine.Store store, Options options, SetupEngine.Out out, SetupRunner runner, Host host) {
            this.engine = engine; this.shell = shell; this.store = store; this.options = options; this.out = out; this.runner = runner; this.host = host;
        }
    }

    /** Thrown by a step that has just restarted the TV on purpose: the run stops here and resumes after the boot (runner.txt says where). */
    static final class Restarting extends IOException {
        Restarting() { super("the TV is restarting"); }
    }

    /** Thrown before the home switch when the person is asked about the Wi-Fi (nothing was changed by it): «كمّل» resumes the run at the switch. */
    static final class Paused extends IOException {
        Paused() { super("waiting for the person: the Wi-Fi network"); }
    }

    /** The person did not press «ابدأ» (cancelled, or ten minutes passed) after the precheck: the run ends, nothing changed. */
    static final class NotStarted extends IOException {
        NotStarted() { super("not started"); }
    }

    static final int PROMPT_LATE_MS = 20_000, CONFIRM_POLL_MS = 500, CONFIRM_TRIES = 1200;   // the 20 s notice; ten minutes for «ابدأ»
    static final String PROMPT_LINE = "التلفزيون يسأل عن السماح بتصحيح USB: اختر السماح دائماً بالريموت.";
    /** No answer to the prompt in 20 s: a prompt sent while the screensaver showed stays pending until the TV restarts (tester's diagnosis, 30 Oct). */
    static final String PROMPT_LATE = "ما ظهرت الرسالة؟ أعد تشغيل التلفزيون وافتح إعداد تلفزيوني واضغط ابدأ وخلك عند التلفزيون";
    /** The Wi-Fi question (install.sh's line for the person), shown with «كمّل». */
    static final String WIFI_ASK_TEXT = "قبل تبديل الشاشة الرئيسية: شبكة الواي فاي محفوظة باسم وسيط الإعداد في هذا التلفزيون، وإيقافه يمسحها. "
        + "افتح إعدادات التلفزيون ← الشبكة، واختر انسَ الشبكة، ثم اتصل بها من جديد بنفس كلمة المرور (خلّها قدامك قبل). "
        + "ما ظهر خيار انسَ الشبكة أو ما رضي (مجرّبة على شاومي)؟ اتصل أول بنقطة اتصال من جوالك، بعدها انسَ شبكة البيت وارجع اتصل بها من الإعدادات. "
        + "بعدها ارجع هنا واضغط كمّل. "
        + "ما تبي؟ اضغط كمّل بدونها، ونمشي والوسيط شغّال.";
    static final String NOT_STARTED = "ما بدأنا الإعداد، وما تغيّر شي في التلفزيون.";

    static final String STATE_FILE = "runner.txt";
    static final int RING = 400;
    static final int RESUME_TRIES = 40, RESUME_WAIT_MS = 15_000;
    /** 4.3.3: a step that may run twice is run again this many times on a new connection when the TV's adb drops in it */
    static final int RECONNECTS = 2;
    static final String RECONNECT_LINE = "انقطع الاتصال بالتلفزيون؛ نعيد الاتصال ونعيد هذه الخطوة.";
    /** 4.3.3: a full run cut off by a restart nobody asked for (IRIS TV and others at 20 to 26 %) goes on by itself at the boot, this many times per run at most */
    static final int AUTO_RESUMES = 2;   // ten minutes for the TV's adb to come back after a restart

    private static final SetupRunner INSTANCE = new SetupRunner();

    static SetupRunner get() { return INSTANCE; }

    private final ArrayDeque<Line> ring = new ArrayDeque<>();
    private long seq;
    private List<Step> steps = new ArrayList<>();
    private Kind kind;
    private boolean running;
    private End end;
    private Runnable listener;
    private Options options = new Options();
    private Options live;                 // the options of the run that is going (the extras box is read at «ابدأ»)
    private Preview preview;
    private boolean awaitingConfirm;
    private Boolean confirmed;            // null: no answer yet
    private long promptSince;             // when the TV was asked (0: not waiting for the prompt)
    private long promptClosedAt;          // 4.4: when the screen saw the prompt close (it got its focus back) while no answer had come (0: not seen)
    private boolean promptCovered;        // 4.4 (step 88): something came over the setup screen while it waited (the TV's dialog, or the person left it)
    private String promptAbort;           // 4.4: why the wait was ended (CANCELLED_TEXT, NO_DIALOG_TEXT), null while it goes on
    private boolean promptLate;

    SetupRunner() { }

    // ---- the plans --------------------------------------------------------------------------------------------------------------

    /** FULL: the whole setup (the TV's «جهّز كل شي», later the phone's). UNDO: one step. ANSWERS: the community questions. */
    static List<Def> plan(Kind k) {
        List<Def> p = new ArrayList<>();
        if (k == Kind.UNDO) {
            p.add(new Def("undo", true, c -> c.engine.undo()));
            return p;
        }
        if (k == Kind.ANSWERS) {
            p.add(new Def("answers", true, c -> c.engine.testedFirmware() ? community(c).answer(c.options.answers) : new SetupEngine.Result(SetupEngine.Status.DONE, HomeKeep.NOT_TESTED)));
            return p;
        }
        return fullPlan();
    }

    /** the add-on was turned on here and the TV did not run it: it stands in the list, so only this says that the step is still open (SetupHook.watchOpen) */
    static final String UNBOUND = "watch-unbound.txt";

    /** R-1934: said before the add-on is set up on a TV that takes Home back at its start */
    static final String HOLDS = "هذا التلفزيون يرجّع شاشته الأصلية لما يشتغل: نشغّل إضافات تلفزيونك عشان يبقى تلفزيونك.";

    /**
     * R-1934 (4.4.1, a Skyworth; R-1445 was a TCL): Home is ours now and the remote proved it, but Google TV's own home from Android 12 on takes it back at the next start of the TV. The end page
     * only offered the add-on that holds it there, and who passed that page lost UrTV after one night. Now the add-on is part of this step. What does not work out changes nothing: Home works
     * today, and the end page still offers it. Our home only, by the person's own switch (HOME_WANTED); «تراجع» takes the add-on away again (SetupInstall.remember, EXTRAS_A11Y).
     */
    static SetupEngine.Result held(Context c, SetupEngine.Result r) {
        if (r.status != SetupEngine.Status.DONE || !c.engine.trust().mayTake() || !"1".equals(String.valueOf(c.store.get(SetupEngine.HOME_WANTED)).trim()) || !c.host.watchOpen()) return r;
        try {
            c.out.line(HOLDS);
            SetupEngine.Result add = install(c).addon();
            SetupEngine.Result on = add.status == SetupEngine.Status.DONE ? c.engine.enableWatch() : add;
            c.store.put(UNBOUND, on.status == SetupEngine.Status.DONE ? "" : "1\n");
            if (on.status == SetupEngine.Status.DONE) c.host.homeWanted(true);
            else c.out.line(on.message);
        } catch (IOException | RuntimeException e) {   // the home step is done: nothing here may undo it
            c.out.line("ما قدرنا نشغّل إضافات تلفزيونك الآن، ونعرضها عليك في آخر الإعداد.");
        }
        return r;
    }

    /**
     * The whole setup, in optimize/run.sh's order but for 4.4's rule (first what cannot hurt, then the home, and only when the remote proved itself the rest), with TCL's auto-start before the home switch and after the screensaver is installed (it only covers
     * apps that are on the TV: on a TV with only the home app the screensaver arrives in install-saver). The precheck and the backup are gates: when
     * either did not finish, nothing after them runs (run.sh stops there too). Nothing is changed before the person's «ابدأ» (in the precheck step).
     */
    static List<Def> fullPlan() {
        List<Def> p = new ArrayList<>();
        p.add(new Def("precheck", true, c -> c.runner.precheckAndAsk(c)));
        p.add(new Def("backup", true, c -> new SetupPrep(c.shell, c.store, c.out).backup()));
        p.add(new Def("keep", true, c -> new SetupPrep(c.shell, c.store, c.out).keep()));
        p.add(new Def("before", true, c -> measureOrGoOn(c, "before")));
        p.add(new Def("grants", true, c -> c.engine.grants()));
        p.add(new Def("install-saver", true, c -> install(c).screensaver()));
        p.add(new Def("screensaver", true, c -> c.engine.screensaver()));
        p.add(new Def("autostart", true, c -> new SetupPrep(c.shell, c.store, c.out).autostart()));
        p.add(new Def("home", false, c -> {
            if (!c.engine.trust().mayTake() && !c.host.trialOffered(c.engine.testedFirmware())) return HomeTrial.LIVE.run(c);   // 4.4: nothing is switched here: nothing to ask
            if (c.engine.askWifi()) throw new Paused();   // before anything of the switch: the person is asked once, the run resumes here
            if (!c.engine.trust().mayTake()) return held(c, HomeTrial.LIVE.run(c));   // 4.4: the remote has not proved itself on our home: only the trial switches
            SetupEngine.Result r = c.engine.home();
            if (c.engine.watchPending()) {   // 4.4: the stock home keeps the Home key (Google TV): «إضافات تلفزيونك» installed and turned on over this adb, then the key checked again
                SetupEngine.Result add = install(c).addon();
                SetupEngine.Result on = add.status == SetupEngine.Status.DONE ? c.engine.enableWatch() : add;
                // 4.4 (step 88): the person chose our home by running the setup: the add-on is told «wanted» BEFORE the key is checked, so its watch brings
                // ours even when the TV gives the HOME role back to Google TV (after a 15/15 setup it said «role stock wanted no → ours not chosen»)
                if (on.status == SetupEngine.Status.DONE) c.host.homeWanted(true);
                r = c.engine.finishWatch(on.status == SetupEngine.Status.DONE);
                // 4.4 (R-409): the setup wizard keeps Home (TCL/Xiaomi, Android 11/14: it owns the saved Wi-Fi, so it stays on): the add-on's Home key catch is turned
                // on (the window watch looks at stock homes only, never the wizard), and the result says plainly how Home works here; the «تلفزيونك» tile stays the way in
                if (on.status == SetupEngine.Status.DONE && r.status != SetupEngine.Status.DONE && c.engine.wizardHoldsHome()) r = c.engine.wizardHome(c.host.homeCatchOn());
            }
            c.runner.wantScreen();   // the stock home and then ours come in front: our home opens this screen again
            return held(c, r);
        }));
        // 4.4: only after our home may be the TV's home (the remote proved itself, or ours was Home before): whatever changes more of the TV than our two apps
        // the extra apps: a new user's went off inside the trial (clearApps); outside it only a firmware of tested-tvs.txt loses any
        p.add(new Def("safe", true, c -> !proved(c) ? waits() : c.cleared != null ? c.cleared : clearBroke(c) ? leftOn() : clearedBefore(c, "safe") ? stillOff() : c.engine.debloat()));
        p.add(new Def("community", true, c -> !proved(c) ? waits() : c.clearedMore != null ? c.clearedMore : clearBroke(c) ? leftOn() : clearedBefore(c, "community") ? stillOff() : community(c).apply(!c.engine.testedFirmware())));
        p.add(new Def("tweaks", true, c -> proved(c) ? new SetupTweaks(c.shell, c.store, c.out).apply() : waits()));
        p.add(new Def("extras", true, c -> c.engine.trust().state == HomeTrust.State.FAILED ? waits() : install(c).extras(c.options.extras, c.options.picks, c.host)));   // apps the person ticked: they change nothing of the TV's own
        p.add(new Def("after", true, c -> measureOrGoOn(c, "after")));
        p.add(new Def("report", true, c -> report(c)));
        return p;
    }

    static final String STAYS = "الشاشة الأصلية تبقى كما هي في هذا التلفزيون، وتلفزيونك تطبيق تفتحه من أيقونته.",
        TRIAL = "نجرّب الريموت معك دقيقتين وتلفزيونك هو الشاشة الرئيسية. إذا ما خلصت التجربة ترجع الشاشة الأصلية وحدها.";
    static final String WAITS = "تركنا هذي الخطوة: ما نغيّر شي ثاني في التلفزيون قبل ما تنجح تجربة الريموت.";

    /** first line: «trial» and its number: the extra apps went off in that trial, and the TV's timer was not taken back yet; «ok»: it passed with them off, and the timer is gone. «nothing»: none went off. Second line: the lists that were done («safe», «community»): one that failed or was left is tried again by the next setup */
    static final String CLEARED = "cleared-in-trial.txt";
    static final String LEFT_ON = "تركنا التطبيقات الزايدة شغّالة: المرة اللي قبل ما خلصت تجربة الريموت بعد إيقافها، فما نجرّبها مرة ثانية على هذا التلفزيون.";

    static final String STILL_OFF = "التطبيقات الزايدة موقوفة من تجربة الريموت.",
        KEEP_USB = "خلّ تصحيح USB شغّال لين ترجع تطبيقات التلفزيون كلها، نرجعها وحدنا.";
    private static String cleared(Context c) { return String.valueOf(c.store.get(CLEARED)).trim().split("\n")[0]; }
    private static String lists(Context c) { String[] l = String.valueOf(c.store.get(CLEARED)).trim().split("\n"); return l.length > 1 ? l[1] : ""; }
    private static void mark(Context c, String state, String list, SetupEngine.Result r) throws IOException {
        String done = (lists(c) + (r != null && r.status == SetupEngine.Status.DONE ? " " + list : "")).trim();
        c.store.put(CLEARED, state + "\n" + (done.isEmpty() ? "" : done + "\n"));
    }
    /** apps of the TV are off in a trial that did not pass, and only adb gives them back: read from the disk, for the connection may be lost in the middle of the first list */
    static boolean appsOwed(Context c) { return clearBroke(c) && !SetupEngine.ledgerNames(c.store.get(SetupCommunity.LEDGER)).isEmpty(); }

    /** the trial they went off in ended without a pass */
    private static boolean clearBroke(Context c) { String s = cleared(c); return s.startsWith("trial") && !passedWith(c, s); }
    private static boolean passedWith(Context c, String s) { HomeTrust t = c.engine.trust(); return t.state == HomeTrust.State.PASSED && !t.get("id").isEmpty() && s.equals("trial " + t.get("id")); }

    /** they went off in the trial that passed. Its end was cut before the TV's timer was taken back (adb gone, our process ended): taken back now, and the list says what is really off */
    private static boolean clearedBefore(Context c, String list) throws IOException {
        String s = cleared(c);
        boolean done = java.util.Arrays.asList(lists(c).split(" ")).contains(list);
        if (s.equals("ok")) return done;
        if (!passedWith(c, s)) return false;
        c.shell.run(ClearGuard.TAKE);
        java.util.Set<String> off = new SetupTv(c.shell).packages("pm list packages -d");
        if (off == null) return done;   // the TV did not say: the next setup looks again
        for (String f : new String[] {SetupCommunity.LEDGER, SetupCommunity.APPLIED}) {
            List<String> l = SetupEngine.ledgerNames(c.store.get(f));
            if (l.retainAll(off)) c.store.put(f, l.isEmpty() ? "" : String.join("\n", l) + "\n");
        }
        mark(c, "ok", "", null);
        return done;
    }
    private static SetupEngine.Result stillOff() { return new SetupEngine.Result(SetupEngine.Status.DONE, STILL_OFF); }
    private static SetupEngine.Result leftOn() { return new SetupEngine.Result(SetupEngine.Status.DONE, LEFT_ON); }

    /** before the trial: what clearApps needs from the internet, so the person does not wait for it in the middle */
    static void beforeClear(Context c) throws IOException { if (!clearBroke(c) && community(c).known()) rating(c, SetupCommunity.UAD, SetupCommunity.UAD_MAX); }

    private static String rating(Context c, String url, int max) {
        if (!c.asked) { c.asked = true; c.rated = c.host.fetch(url, max); }   // once: a slow no is not waited for again in the middle of the trial
        return c.rated;
    }

    /**
     * The extra apps go off in the middle of the remote's trial: Home, the squares, a minute's wait and the squares again come after it, so an app the remote needs shows itself there, and a
     * trial that ends in any other way than a pass turns all of them on again (SetupEngine.rescueBack). After such an end they are left on for good on this TV.
     */
    static void clearApps(Context c, String id, long ms) throws IOException {
        if (clearBroke(c)) { c.out.line(LEFT_ON); return; }
        c.store.put(CLEARED, "trial " + id + "\n");
        c.cleared = c.engine.debloat();
        mark(c, "trial " + id, "safe", c.cleared);
        if (!c.host.trialArm(id, ms)) return;   // the second list has its own time; a trial that is over is seen by the caller
        c.clearedMore = community(c).apply(!c.engine.testedFirmware());
        mark(c, "trial " + id, "community", c.clearedMore);
        if (SetupEngine.ledgerNames(c.store.get(SetupCommunity.LEDGER)).isEmpty()) mark(c, "nothing", "", null);   // no app went off: a trial that ends badly now says nothing about them
    }

    static void clearPassed(Context c) throws IOException {
        if (c.cleared == null) return;
        c.shell.run(ClearGuard.TAKE);
        mark(c, "ok", "", null);
    }

    private static boolean proved(Context c) { return c.engine.trust().mayTake(); }
    private static SetupEngine.Result waits() { return new SetupEngine.Result(SetupEngine.Status.DONE, WAITS); }

    /** One line per step on the progress screen. */
    static String label(String id) {
        switch (id) {
            case "precheck": return "فحص التلفزيون";
            case "backup": return "نسخة احتياطية من حالة التلفزيون";
            case "keep": return "الميزات المحمية";
            case "before": return "قياس الذاكرة قبل";
            case "grants": return "أذونات تلفزيونك";
            case "safe": return "القائمة الآمنة";
            case "community": return "قائمة المجتمع";
            case "tweaks": return "تسريع التلفزيون";
            case "install-saver": return "تثبيت شاشة التوقف";
            case "screensaver": return "تفعيل شاشة التوقف";
            case "extras": return "TV Bro و SmartTube";
            case "autostart": return "التشغيل التلقائي";
            case "home": return "الشاشة الرئيسية";
            case "after": return "قياس الذاكرة بعد";
            case "report": return "التقرير";
            case "undo": return "التراجع";
            case "answers": return "أجوبة قائمة المجتمع";
            default: return id;
        }
    }

    /** The start screen's plan, in the run's order, with this TV's counts (Western digits: the screen writes them in the person's digits). */
    static List<String> planLines(Preview p) { return planLines(p, new java.util.function.UnaryOperator<String>() { @Override public String apply(String ar) { return ar; } }); }

    /** The same, each fixed sentence given to tr first (the screen's S.tv: «اللغة»); a count is a %s in the sentence. */
    static List<String> planLines(Preview p, java.util.function.UnaryOperator<String> tr) {
        List<String> l = new ArrayList<>();
        l.add(tr.apply("نحفظ حالة التلفزيون الآن (نسخة احتياطية) قبل أي تغيير، ونرجّع أي ميزة محمية موقوفة (البث، الصوت، الريموت، المتجر)."));
        l.add(tr.apply(p.restarts ? "نقيس الذاكرة قبل الإعداد وبعده: بيطفي التلفزيون ويشتغل مرتين، ونرجع نجهّزه وحدنا بعد كل مرة."
            : "نقيس الذاكرة قبل الإعداد وبعده قراءةً سريعة، بدون إعادة تشغيل التلفزيون."));
        l.add(tr.apply("نعطي تلفزيونك أذوناته (الموقع، منبّهات الأذان، التحديثات)."));
        boolean clears = p.tested || p.trial;
        if (!clears) l.add(tr.apply(HomeKeep.NOT_TESTED));
        else if (p.safe < 0) l.add(tr.apply("نوقف تطبيقات القائمة الآمنة (إعلانات وتتبّع وعروض)، ونسجّلها لنرجعها بزر واحد."));
        else if (p.safe == 0) l.add(tr.apply("القائمة الآمنة: ما فيه شي منها شغّال في هذا التلفزيون."));
        else l.add(String.format(java.util.Locale.ROOT, tr.apply("نوقف %s تطبيقاً من القائمة الآمنة (إعلانات وتتبّع وعروض)، ونسجّلها لنرجعها بزر واحد."), p.safe));
        if (clears) l.add(tr.apply("نطابق قائمة المجتمع لطراز تلفزيونك إذا لقيناها، ونترك المشكوك فيه شغّال. بدون إنترنت نتركها."));
        if (p.trial && p.safe != 0) l.add(tr.apply("بعد إيقافها نتأكد من الريموت مرة ثانية، وإذا ما خلصت التجربة نرجعها كلها وحدنا."));
        l.add(tr.apply("نسرّع التلفزيون: حركات أقصر، ومتجر Play لا يعمل في الخلفية."));
        l.add(tr.apply(p.saverInstalled ? "نحدّث شاشة التوقف إذا فيه نسخة أحدث، ونفعّلها."
            : "نثبّت شاشة التوقف من إصداراتنا (بعد التأكد أنها موقّعة بمفتاحنا)، ونفعّلها."));
        if (p.tcl) l.add(tr.apply("نسمح لتطبيقاتنا بالعمل عند تشغيل التلفزيون (الأذان ووقت المشاهدة بعد إعادة التشغيل)."));
        if (p.homeOurs) l.add(tr.apply("تلفزيونك هو الشاشة الرئيسية أصلاً."));
        else if (p.stays) l.add(tr.apply(STAYS));
        else if (p.trial) l.add(tr.apply(TRIAL));
        else l.add(tr.apply("نخلي تلفزيونك هي الشاشة الرئيسية. إذا ما اشتغلت خلال 5 دقائق ترجع الأصلية وحدها.")
            + (p.wifiAsk ? " " + tr.apply("وقبلها نطلب منك نسيان شبكة الواي فاي والاتصال بها من جديد (هذا التلفزيون يحفظها باسم وسيط الإعداد).") : ""));
        l.add(tr.apply("نكتب تقرير بدون أي معلومة شخصية، وتقدر ترسله برمز QR إذا حبيت."));
        return l;
    }

    /** The extras box's words (TV Bro and SmartTube, on by default: the owner's choice). */
    static String extrasLine(Preview p) { return extrasLine(p, new java.util.function.UnaryOperator<String>() { @Override public String apply(String ar) { return ar; } }); }

    static String extrasLine(Preview p, java.util.function.UnaryOperator<String> tr) {
        if (p != null && p.tvbro && p.smarttube) return tr.apply("TV Bro و SmartTube مثبّتان من قبل: نتركهما.");
        return tr.apply("ثبّت أيضاً TV Bro (متصفح) و SmartTube (يوتيوب بدون إعلانات)");
    }

    /** The precheck, then what the run would change, then the person's «ابدأ» (or not): nothing is changed before it. */
    SetupEngine.Result precheckAndAsk(Context c) throws IOException {
        SetupEngine.Result r = c.engine.precheck();
        if (r.status != SetupEngine.Status.DONE) return r;
        Preview p = preview(c);
        synchronized (this) { preview = p; confirmed = null; awaitingConfirm = true; }
        changed();
        Boolean got = null;
        try {
            for (int i = 0; i <= CONFIRM_TRIES; i++) {
                synchronized (this) { got = confirmed; }
                if (got != null) break;
                if (i < CONFIRM_TRIES) c.host.sleep(CONFIRM_POLL_MS);
            }
        } finally {
            synchronized (this) { awaitingConfirm = false; }
            changed();
        }
        if (got == null || !got) throw new NotStarted();
        return r;
    }

    /** What the run would change on this TV (read only). */
    static Preview preview(Context c) throws IOException {
        Preview p = new Preview();
        List<String> safe = c.engine.safeToTurnOff();
        p.safe = safe == null ? -1 : safe.size();
        p.tested = c.engine.testedFirmware();
        SetupTv tv = new SetupTv(c.shell);
        p.saverInstalled = tv.installed(SetupEngine.SAVER);
        p.tvbro = tv.installed(SetupInstall.TVBRO);
        p.smarttube = tv.installed(SetupInstall.SMARTTUBE);
        for (sa.urtv.home.SuggestedApps.App a : sa.urtv.home.SuggestedApps.all()) if (a.inSetup() && tv.installed(a.pkg)) p.have.add(a.id);
        p.tcl = new SetupPrep(c.shell, c.store, s -> { }).isTcl();
        p.restarts = c.options != null && c.options.fullMeasure && !switching(c.store) && new SetupMeasure(c.shell, c.store, s -> { }, c.host::sleep).adbSurvivesRestart();
        p.homeOurs = c.engine.resolveHome().startsWith(SetupEngine.SELF + "/");
        boolean may = c.engine.trust().mayTake();
        p.homeOurs &= may;
        p.trial = !may && c.host.trialOffered(p.tested) && !c.engine.keepsOwnHome();
        p.stays = !may && !p.trial;
        p.wifiAsk = !p.homeOurs && !p.stays && c.engine.wizardOwnsWifi();
        return p;
    }

    /** 4.3 «ابدأ» with the ticked apps of «تطبيقات مقترحة» (none ticked = no extras). False when no run is waiting for it. */
    boolean confirm(java.util.List<String> picks) {
        java.util.List<String> ids = picks == null ? new java.util.ArrayList<String>() : new java.util.ArrayList<>(picks);
        synchronized (this) {
            if (!awaitingConfirm || confirmed != null) return false;
            if (live != null) { live.extras = !ids.isEmpty(); live.picks = ids; }
            options.extras = !ids.isEmpty();
            options.picks = ids;
            confirmed = true;
        }
        changed();
        return true;
    }

    /** «ابدأ» on the start screen: the run goes on, with or without the extras. False when no run is waiting for it. */
    boolean confirm(boolean extras) {
        synchronized (this) {
            if (!awaitingConfirm || confirmed != null) return false;
            if (live != null) live.extras = extras;
            options.extras = extras;
            confirmed = true;
        }
        changed();
        return true;
    }

    /** «إلغاء» on the start screen: the run ends, nothing changed. */
    boolean cancel() {
        synchronized (this) {
            if (!awaitingConfirm || confirmed != null) return false;
            confirmed = false;
        }
        changed();
        return true;
    }

    synchronized boolean awaitingConfirm() { return awaitingConfirm; }
    synchronized Preview preview() { return preview; }
    /** The prompt got no answer in 20 s (the screen shows PROMPT_LATE while it still waits). */
    synchronized boolean promptLate() { return promptLate && promptSince > 0; }
    synchronized boolean promptWaiting() { return promptSince > 0; }

    /** 4.4: «إلغاء» counts once the prompt has been closed this long and the TV still gave no answer (an «السماح» answers within a second or two) */
    static final int CANCEL_GRACE_MS = 6000;

    /** for the tests: the prompt is waiting since then */
    synchronized void promptStartedForTest(long since) { promptSince = since; promptClosedAt = 0; promptCovered = false; promptAbort = null; }

    /** 4.4 (step 88): the TV's dialog never came (adbd's «Invalid base64 key» on a first start): with nothing over the setup screen this long, the wait ends */
    static final int NO_DIALOG_MS = 30_000;

    /** The setup screen lost its focus (or was left) while the prompt waited: a dialog came over it, or the person went elsewhere. */
    synchronized void promptCoveredNow() { if (promptSince > 0) promptCovered = true; }

    /** why the wait ended, null while it goes on */
    synchronized String promptAbort() { return promptAbort; }

    /** The setup screen got its focus back while the prompt was waiting: the prompt was answered. If no answer comes within CANCEL_GRACE_MS, it was «إلغاء». */
    synchronized void promptClosed(long now) { if (promptSince > 0 && promptClosedAt == 0) promptClosedAt = now; }

    /** for AdbClient: the prompt closed CANCEL_GRACE_MS ago and still no answer */
    synchronized boolean promptCancelled(long now) {
        if (promptSince <= 0) return false;
        if (promptClosedAt > 0 && now - promptClosedAt >= CANCEL_GRACE_MS) promptAbort = CANCELLED_TEXT;
        else if (!promptCovered && promptClosedAt == 0 && now - promptSince >= NO_DIALOG_MS) promptAbort = NO_DIALOG_TEXT;   // the screen was never covered: no dialog
        return promptAbort != null;
    }

    private void promptCheck(Host host) {
        boolean say;
        synchronized (this) {
            say = promptSince > 0 && !promptLate && host.now() - promptSince >= PROMPT_LATE_MS;
            if (say) promptLate = true;
        }
        if (say) line(PROMPT_LATE);
    }

    static SetupMeasure measure(Context c) { return new SetupMeasure(c.shell, c.store, c.out, c.host::sleep, () -> markRestart(c.store)); }

    /**
     * A reading never stops the run (4.2.1): one that fails (a command the TV did not answer in time) is said and left, and the setup goes on. The
     * restart it asks for still ends the run here (Restarting: it goes on after the boot).
     */
    static SetupEngine.Result measureOrGoOn(Context c, String label) throws IOException {
        try {
            return measure(c).measure(label, c.options.fullMeasure && !switching(c.store), !c.options.fullMeasure);
        } catch (Restarting r) {
            throw r;
        } catch (IOException e) {
            c.out.line(SetupMeasure.FAILED);
            return new SetupEngine.Result(SetupEngine.Status.SKIPPED, SetupMeasure.FAILED);
        }
    }

    /** runner.txt says the run waits for the TV's restart (the TV's start resumes it): written BEFORE `reboot`, which this app does not outlive. */
    static void markRestart(SetupEngine.Store store) throws IOException {
        String st = store.get(STATE_FILE);
        if (st == null || st.isEmpty() || st.contains("\nawait=restart\n")) return;   // no full run (a reading on its own) or already said
        store.put(STATE_FILE, (st.endsWith("\n") ? st : st + "\n") + "await=restart\n");
    }

    static SetupInstall install(Context c) { return new SetupInstall(c.shell, c.session::exec, c.host.apks(), c.store, c.out, c.host::sleep); }

    /** A home switch still waiting for its safety switch: the TV is not restarted then (the boot path would have to undo it first). */
    static boolean switching(SetupEngine.Store store) {
        String j = store.get("home-switch.json");
        return j != null && j.contains("\"state\": \"switching\"");
    }

    static SetupEngine.Result report(Context c) throws IOException {
        c.out.line(SetupEngine.HOME_KEY_TRY);   // R-1041: the report presses Home over the TV's settings; said first, long enough to be read
        c.host.sleep(SetupEngine.HOME_KEY_SAID_MS);
        String text = new SetupReport(c.shell, c.store).build(c.host.appVersion(), c.host.now());
        return new SetupEngine.Result(SetupEngine.Status.DONE, shareUrl(text) != null ? "كتبنا تقرير الإعداد (بلا أي معلومة شخصية)؛ تقدر ترسله للمطوّر من رمز QR إن أردت."
            : "كتبنا تقرير الإعداد (بلا أي معلومة شخصية).");
    }

    /** The link of the done screen's QR code (share.sh's docs/share page with the report), null without a report or when it is too long. */
    static String shareUrl(String report) { return report == null || report.isEmpty() ? null : SetupReport.shareUrl(report); }

    static SetupCommunity community(Context c) { return new SetupCommunity(c.shell, c.store, c.out, c.host.asset("setup/community.txt"), (url, max) -> rating(c, url, max)); }

    /** What the community list left on and asks the person about: [package, the question in Arabic]. */
    static List<String[]> questions(SetupEngine.Store store) { return SetupCommunity.questions(store); }

    /** The person's answers to those questions, through the same one-run-at-a-time rule (BUSY while a run goes). */
    Start answer(Map<String, Boolean> answers, Host host) {
        Options o = new Options();
        o.extras = false;
        if (answers != null) o.answers.putAll(answers);
        return start(Kind.ANSWERS, o, host);
    }

    /** The steps that stop the run when they did not finish: nothing has been changed before them. */
    static boolean gate(String id) { return id.equals("precheck") || id.equals("backup"); }

    // ---- reading (any thread) ---------------------------------------------------------------------------------------------------

    synchronized boolean running() { return running; }
    synchronized Kind kind() { return kind; }
    synchronized End end() { return end; }

    /**
     * R-1896: how far the setup is, one word for whoever may already ask this TV (SetupActivity.dump, over the debugging the person allowed): not_started, running, waiting (for the person: the TV's
     * question, the plan, the remote's trial, the Wi-Fi), finished, stopped (cut, or ended before its end). Nothing else of it is said.
     */
    static String word(boolean running, boolean asks, Kind kind, End end, boolean resumable, boolean restarts, boolean wifi) {
        if (running) return asks ? "waiting" : "running";
        if (wifi || end != null && end.wifi) return "waiting";
        if (end == null) return restarts ? "running" : resumable ? "stopped" : "not_started";
        if (NOT_STARTED.equals(end.text)) return "not_started";
        if (kind == Kind.UNDO) return UNDONE_TEXT.equals(end.text) ? "not_started" : "stopped";
        return !resumable && (!end.bad || end.text.startsWith(ALL_STEPS)) ? "finished" : "stopped";
    }

    /** how the end of a run begins that came to its last step and left some of them undone */
    static final String ALL_STEPS = "خلصنا، وفيه أشياء";

    String word(SetupEngine.Store store) {
        boolean run, asks; Kind k; End e;
        synchronized (this) { run = running; asks = awaitingConfirm || promptSince > 0; k = kind; e = end; }
        return word(run, asks || HomeTrial.LIVE.live(), k, e, !run && resumable(store), !run && awaitingRestart(store), !run && e == null && awaitingWifi(store));
    }

    /** 4.4 (R2): the last full run's end, kept on disk: «bad|ok|bad told» on the first line, then the sentence. Cleared when a new run starts. */
    static final String END_FILE = "setup-end.txt";

    /** The setup screen opened in a new process (the run ended at a boot, or the app was closed): the kept end is shown, not an empty screen. */
    synchronized void restoreEnd(SetupEngine.Store store) {
        if (running || end != null || store == null) return;
        String t = store.get(END_FILE);
        if (t == null || t.trim().isEmpty() || !t.contains("\n")) return;
        String first = t.substring(0, t.indexOf('\n')), text = OldWords.now(t.substring(t.indexOf('\n') + 1).trim());
        if (!text.isEmpty()) end = new End(text, first.startsWith("bad"));
    }

    /**
     * The setup screen was left behind: the home switch puts the stock home in front and then ours, and a family that pressed «ابدأ» never saw the run
     * or the done screen (step 27). The runner raises this when the switch is done and when a full run ends; our home, when it comes in front (a visible
     * window may start an activity, a service may not), takes it ONCE and opens the screen again; the screen clears it when it is shown.
     */
    private boolean reopen, checkedSavedRun, offered;
    synchronized void wantScreen() { reopen = true; }
    synchronized void screenShown() { reopen = false; checkedSavedRun = true; }
    /** true once: and the flag is down (the home opens the screen now) */
    boolean takeReopen(SetupEngine.Store store) { return takeReopen(store, 0); }

    /** bootedAt: when the TV started, given only while the boot path may still resume the run by itself ({@link #cutByRestart}); 0 after that, or when not known */
    synchronized boolean takeReopen(SetupEngine.Store store, long bootedAt) {
        // After process death only the checkpoint survives. Leave planned restarts and Wi-Fi pauses to their own paths.
        if (!checkedSavedRun && !running && kind == null) {
            String checkpoint = store.get(STATE_FILE);
            Map<String, String> saved = parseState(checkpoint);
            // 4.4: the TV went down in the middle and its start is about to go on with the run (SetupBootReceiver): not offered now, looked at again later
            if (bootedAt > 0 && cutByRestart(saved) && Long.parseLong(saved.get("time")) < bootedAt) return takeFlag();
            checkedSavedRun = true;
            if (resumable(saved) && !saved.containsKey("await") && !saved.containsKey("offered")) {
                try {
                    store.put(STATE_FILE, checkpoint + "\noffered=1\n");
                    reopen = true;
                } catch (IOException ignored) { }   // manual continue still works
            }
        }
        return takeFlag();
    }

    private boolean takeFlag() {
        boolean show = reopen;
        reopen = false;
        return show;
    }
    synchronized Options options() {
        Options o = new Options(); o.extras = options.extras; o.answers.putAll(options.answers); o.fullMeasure = options.fullMeasure;
        o.picks = options.picks == null ? null : new java.util.ArrayList<>(options.picks);
        return o;
    }

    synchronized List<Step> steps() {
        List<Step> out = new ArrayList<>();
        for (Step s : steps) out.add(s.copy());
        return out;
    }

    /** The number of the newest line (0 before any). */
    synchronized long lastSeq() { return seq; }

    /** The lines after line n that are still in the ring (the oldest ones go first when it is full). */
    synchronized List<Line> linesSince(long n) {
        List<Line> out = new ArrayList<>();
        for (Line l : ring) if (l.seq > n) out.add(l);
        return out;
    }

    /** Called (on the run's thread) after every change; the screen posts it to its own thread. */
    void setListener(Runnable r) { synchronized (this) { listener = r; } }

    // ---- writing (the run's thread) ---------------------------------------------------------------------------------------------

    void line(String text) {
        synchronized (this) {
            ring.addLast(new Line(++seq, text));
            while (ring.size() > RING) ring.removeFirst();
        }
        changed();
    }

    void changed() {
        Runnable r;
        synchronized (this) { r = listener; }
        if (r != null) {
            try { r.run(); } catch (RuntimeException ignored) { }
        }
    }

    private synchronized Step step(String id) {
        for (Step s : steps) if (s.id.equals(id)) return s;
        return null;
    }

    private void set(String id, State st, String reason, Host host) {
        synchronized (this) {
            Step s = step(id);
            if (s == null) return;
            s.state = st;
            s.reason = reason == null ? "" : reason;
            if (st == State.RUNNING) s.startedMs = host.now(); else s.endedMs = host.now();
        }
        changed();
    }

    // ---- starting ---------------------------------------------------------------------------------------------------------------

    /**
     * Starts a run; BUSY when one is running (nothing else happens then). A full run that was cut off (or paused for the Wi-Fi) goes on from where it
     * stopped. The undo abandons a full run that was cut off or paused: after it, «جهّز كل شي» starts afresh.
     */
    Start start(Kind k, Options o, Host host) {
        if (k == Kind.FULL && resumable(host.store())) return resume(host, true) ? Start.STARTED : Start.BUSY;
        synchronized (this) {
            if (running) return Start.BUSY;
            running = true;
            offered = false;
            kind = k;
            end = null;
            preview = null;
            promptSince = 0;
            promptLate = false;
            options = o == null ? new Options() : o;
            steps = new ArrayList<>();
            for (Def d : plan(k)) steps.add(new Step(d.id));
        }
        try { host.store().put(END_FILE, ""); } catch (IOException ignored) { }   // a new run: the last one's kept end is let go
        changed();
        final Options opts = options();
        synchronized (this) { live = opts; }
        if (k == Kind.UNDO) {
            try { host.store().put(STATE_FILE, ""); } catch (IOException ignored) { }
        }
        if (k == Kind.FULL) {
            try { host.store().put(SetupReport.STEPS, ""); } catch (IOException ignored) { }
        }
        if (k == Kind.FULL || k == Kind.UNDO) {
            try { host.freshKey(); } catch (RuntimeException ignored) { }
        }
        host.spawn(() -> run(k, opts, host, null, true));
        return Start.STARTED;
    }

    /** At the TV's start (and when «جهّز كل شي» is pressed with a full run cut off): a full run goes on from runner.txt. False when one is running. */
    boolean resume(Host host) { return resume(host, false); }

    /** byPerson: «جهّز كل شي» was pressed, so somebody is there to answer the TV's prompt (a cut run's key may have been let in once only) */
    private boolean resume(Host host, boolean byPerson) {
        Map<String, String> saved = readState(host.store());
        if (!"FULL".equals(saved.get("kind"))) return false;
        Options o = new Options();
        o.extras = !"0".equals(saved.get("extras"));
        o.fullMeasure = "1".equals(saved.get("measure"));   // 4.4: the full measure only when the run was started with it
        if (saved.containsKey("picks")) o.picks = sa.urtv.home.SuggestedApps.parse(saved.get("picks"));   // a run saved before 4.3 has none: the first ticks
        synchronized (this) {
            if (running) return false;
            running = true;
            offered = saved.containsKey("offered");
            kind = Kind.FULL;
            end = null;
            preview = null;
            promptSince = 0;
            promptLate = false;
            options = o;
            live = o;
            steps = new ArrayList<>();
            for (Def d : plan(Kind.FULL)) {
                Step s = new Step(d.id);
                String was = saved.get("s." + d.id);
                if (was != null) {
                    int tab = was.indexOf('\t');
                    try { s.state = State.valueOf(tab < 0 ? was : was.substring(0, tab)); } catch (IllegalArgumentException e) { s.state = State.PENDING; }
                    s.reason = tab < 0 ? "" : OldWords.now(was.substring(tab + 1));
                }
                steps.add(s);
            }
        }
        try { host.store().put(END_FILE, ""); } catch (IOException ignored) { }   // as start(): it goes on, its old end is not said meanwhile (R-625)
        changed();
        final String at = saved.get("at"), phase = saved.get("phase");
        final boolean ask = byPerson && !awaitingRestart(host.store()) && !awaitingWifi(host.store());
        host.spawn(() -> run(Kind.FULL, o, host, new String[] {at, phase}, ask));
        return true;
    }

    /** True when a full run was cut off within the last day (runner.txt has a step pointer): «جهّز كل شي» goes on from there. */
    static boolean resumable(SetupEngine.Store store) {
        return resumable(readState(store));
    }

    private static boolean resumable(Map<String, String> s) {
        if (!"FULL".equals(s.get("kind")) || s.get("at") == null || s.get("at").isEmpty()) return false;
        if ("precheck".equals(s.get("at")) && "started".equals(s.get("phase"))) return false;
        try { return Math.abs(System.currentTimeMillis() - Long.parseLong(s.get("time"))) < 24L * 3600_000L; } catch (NumberFormatException e) { return false; }
    }

    /** True when the run restarted the TV on purpose and waits for it: only then does the TV's start resume it by itself. */
    static boolean awaitingRestart(SetupEngine.Store store) {
        return resumable(store) && "restart".equals(readState(store).get("await"));
    }

    /**
     * 4.3.3: a full run was still running when the TV went down (no end was written: «live=1» stays, no await), within the last day, and a boot has not
     * resumed it {@link #AUTO_RESUMES} times already: the TV restarted by itself in the middle (IRIS TV and others stopped at 20 to 26 % and restarted),
     * so the boot resumes it. A run that ended (done, or stopped by a cut connection the person was told about) has no «live» and waits for «جهّز كل شي».
     */
    static boolean cutByRestart(SetupEngine.Store store) { return cutByRestart(readState(store)); }

    private static boolean cutByRestart(Map<String, String> s) {
        if (!resumable(s) || !"1".equals(s.get("live")) || s.get("await") != null) return false;
        int n;
        try { n = Integer.parseInt(s.getOrDefault("auto", "0")); } catch (NumberFormatException e) { n = AUTO_RESUMES; }
        return n < AUTO_RESUMES;
    }

    /** The boot resumes the run (planned restart, or {@link #cutByRestart}): the count of resumes on their own goes up first, so a run that keeps restarting the TV stops. */
    static boolean resumeAtBoot(SetupEngine.Store store) throws IOException {
        if (awaitingRestart(store)) return true;
        if (!cutByRestart(store)) return false;
        Map<String, String> s = readState(store);
        int n;
        try { n = Integer.parseInt(s.getOrDefault("auto", "0")); } catch (NumberFormatException e) { n = 0; }
        String t = store.get(STATE_FILE);
        StringBuilder b = new StringBuilder();
        for (String l : t.split("\n")) if (!l.startsWith("auto=") && !l.isEmpty()) b.append(l).append('\n');
        store.put(STATE_FILE, b.append("auto=").append(n + 1).append('\n').toString());
        return true;
    }

    /** True when the run paused for the Wi-Fi (the person forgets the network and joins it again, then «كمّل»). */
    static boolean awaitingWifi(SetupEngine.Store store) {
        return resumable(store) && "wifi".equals(readState(store).get("await"));
    }

    /** The ADB key stays only while a run waits: for the TV's restart, or for the person's «كمّل» (no second prompt then). */
    static boolean awaiting(SetupEngine.Store store) { return awaitingRestart(store) || awaitingWifi(store) || cutByRestart(store); }

    static Map<String, String> readState(SetupEngine.Store store) {
        return parseState(store.get(STATE_FILE));
    }

    private static Map<String, String> parseState(String t) {
        Map<String, String> out = new LinkedHashMap<>();
        if (t == null) return out;
        for (String l : t.split("\n")) {
            int eq = l.indexOf('=');
            if (eq > 0) out.put(l.substring(0, eq), l.substring(eq + 1));
        }
        return out;
    }

    /** The pointer and every finished step, written before a step starts and after it ends (all or nothing: FileStore). */
    private void writeState(SetupEngine.Store store, Options o, String at, String phase) throws IOException {
        String auto = readState(store).get("auto");   // how many times a boot resumed this run by itself (kept across the run's writes)
        StringBuilder b = new StringBuilder("kind=FULL\nextras=" + (o.extras ? "1" : "0") + (o.fullMeasure ? "\nmeasure=1" : "") + (o.picks == null ? "" : "\npicks=" + sa.urtv.home.SuggestedApps.join(o.picks)) + "\nat=" + at + "\nphase=" + phase + "\ntime=" + System.currentTimeMillis() + "\nlive=1\n"
            + (auto == null || auto.isEmpty() ? "" : "auto=" + auto + "\n"));
        if (offered) b.append("offered=1\n");
        for (Step s : steps()) {
            if (s.state == State.DONE || s.state == State.SKIPPED || s.state == State.FAILED) b.append("s.").append(s.id).append('=').append(s.state).append('\t').append(oneLine(s.reason)).append('\n');
        }
        store.put(STATE_FILE, b.toString());
    }

    private static String oneLine(String s) { return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ').replace('\t', ' '); }

    // ---- the run ------------------------------------------------------------------------------------------------------------------

    private void run(Kind k, Options o, Host host, String[] resumeAt, boolean ask) {
        End e;
        String crash = null;
        boolean complete = false;
        try {
            e = runSteps(k, o, host, resumeAt, ask);
            complete = true;
        } catch (Restarting r) {
            e = null;   // the TV is restarting on purpose: the run goes on after the boot (runner.txt says where), nothing ends here
            try { markRestart(host.store()); } catch (IOException ignored) { }   // (said already before `reboot`; here only if it was not)
        } catch (Paused p) {
            e = new End(WIFI_ASK_TEXT, false, true);   // the person is asked; «كمّل» resumes the run at the home switch
            try {
                String st = host.store().get(STATE_FILE);
                host.store().put(STATE_FILE, (st == null ? "" : st.replace("live=1\n", "")) + "await=wifi\n");
            } catch (IOException ignored) { }
        } catch (NotStarted n) {
            e = new End(NOT_STARTED, false);
            complete = true;
        } catch (IOException ex) {
            String why;
            synchronized (this) { why = promptAbort; promptAbort = null; }
            e = new End(why != null && AdbClient.cancelled(ex.getMessage()) ? why : cutText(ex.getMessage(), host.store()), true);
        } catch (RuntimeException ex) {
            crash = ProblemReport.crash(ex);
            e = new End("صار شي ما توقعناه ووقفنا عنده. اضغط تراجع وجرّب من جديد.", true);
        }
        if (k == Kind.FULL && e != null && !e.wifi) {   // 4.4 (R2): the end is kept, so a run that ended while nobody looked (a boot, the app closed) is still said
            try { host.store().put(END_FILE, (e.bad ? "bad" : "ok") + "\n" + e.text + "\n"); } catch (IOException ignored) { }
        }
        if (k == Kind.FULL && e != null && !e.wifi) {
            try {
                // the run is over: nothing to resume. Cut off (the connection dropped): the pointer stays for «جهّز كل شي», but nothing resumes by itself at a boot
                if (complete) host.store().put(STATE_FILE, "");
                else {
                    String st = host.store().get(STATE_FILE);
                    if (st != null) host.store().put(STATE_FILE, st.replace("await=restart\n", "").replace("live=1\n", ""));   // ended here: no boot resumes it by itself
                }
            } catch (IOException ignored) { }
        }
        try { host.finished(); } catch (RuntimeException ignored) { }
        if (k == Kind.FULL && e != null && !e.wifi) {
            try {
                Step rep = step("report");
                HomeTrust t = HomeTrust.read(host.store().get(HomeTrust.DEBT), host.store().get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.NONE));
                String wrong = ProblemReport.wrong(e, steps(), t.state, crash);
                if (!wrong.isEmpty()) host.trouble(wrong, rep != null && rep.state == State.DONE);
            } catch (RuntimeException ignored) { }   // a report is never worth a run
        }
        boolean undone;
        synchronized (this) { undone = k == Kind.UNDO && complete && !steps.isEmpty() && steps.get(0).state == State.DONE; }
        if (undone) { try { host.undone(); } catch (RuntimeException ignored) { } }
        synchronized (this) {
            running = false;
            end = e;
            promptSince = 0;
            awaitingConfirm = false;
            if (k == Kind.FULL && e != null && !e.wifi) reopen = true;   // the done screen is shown even when the person is looking at another screen
        }
        changed();
    }

    private End runSteps(Kind k, Options o, Host host, String[] resumeAt, boolean ask) throws IOException {
        SetupEngine.Out out = this::line;
        Session s;
        // The person continues a run that was cut: the normal approval prompt again (4.3.9). The TV's start (nobody may be there, its adb takes minutes) tries quietly
        if (ask) {
            try {
                s = host.open(180_000, new AdbClient.Approval() {
                    @Override public void waiting() {
                        line(PROMPT_LINE);
                        synchronized (SetupRunner.this) { promptSince = host.now(); promptLate = false; promptClosedAt = 0; promptCovered = false; promptAbort = null; }
                        changed();
                        host.later(PROMPT_LATE_MS, () -> promptCheck(host));
                    }
                    @Override public boolean cancelled() { return promptCancelled(host.now()); }
                }, out);
            } finally {
                synchronized (this) { promptSince = 0; promptClosedAt = 0; }
            }
            changed();
        } else {
            s = openAgain(host, out);
        }
        try {
            if (resumeAt != null) waitForHome(host);
            Context c = new Context(s.engine(), s.shell(), host.store(), o, out, this, host);
            c.session = s;
            for (Def d : plan(k)) {
                Step cur = step(d.id);
                if (cur == null || cur.state != State.PENDING) continue;    // finished before a restart (runner.txt)
                if (resumeAt != null && d.id.equals(resumeAt[0]) && "started".equals(resumeAt[1]) && !d.repeatable) {
                    // cut off in the middle, and not a step to run twice by itself: said, and left to the person
                    String why = "انقطعت هذه الخطوة (التلفزيون اشتغل من جديد أو التطبيق تقفّل) فما أعدناها وحدها. اضغط ابدأ ونرجع لها.";
                    line(why);
                    set(d.id, State.FAILED, why, host);
                    writeState(host.store(), o, d.id, "done");
                    stamp(host, "failed " + d.id + " (interrupted)");
                    continue;
                }
                if (stopped()) {
                    set(d.id, State.SKIPPED, "توقّفنا قبل أي تغيير.", host);
                    continue;
                }
                if (k == Kind.FULL) { writeState(host.store(), o, d.id, "started"); stamp(host, "start " + d.id); }
                set(d.id, State.RUNNING, "", host);
                SetupEngine.Result r;
                for (int again = 0; ; again++) {
                try {
                    r = d.body.run(c);
                    break;
                } catch (Restarting e) {
                    if (k == Kind.FULL) stamp(host, "stopped " + d.id + " (the TV restarts for the measurement)");
                    throw e;
                } catch (Paused e) {
                    // nothing of the switch was done: the step is pending again, and its pointer says «paused» (not «started»: it is run again)
                    set(d.id, State.PENDING, "ننتظر الواي فاي: انسَ الشبكة واتصل بها من جديد، ثم اضغط كمّل.", host);
                    writeState(host.store(), o, d.id, "paused");
                    stamp(host, "paused " + d.id + " (waiting for the person: the Wi-Fi network)");
                    throw e;
                } catch (NotStarted e) {
                    set(d.id, State.SKIPPED, NOT_STARTED, host);
                    for (Step st : steps()) if (st.state == State.PENDING) set(st.id, State.SKIPPED, NOT_STARTED, host);
                    if (k == Kind.FULL) stamp(host, "stopped " + d.id + " (not started: no «ابدأ»)");
                    throw e;
                } catch (IOException e) {
                    // 4.3.3: the connection dropped (the TV's adb went quiet: a Skyworth SWTV-22AE on Android 14 stopped the precheck three times so).
                    // A step that may run twice is run again on a new connection (the key is known: no prompt), twice at most; any other stops as before.
                    if (!d.repeatable || again >= RECONNECTS) {
                        if (k == Kind.FULL) stamp(host, "stopped " + d.id + " (the connection)");
                        throw e;
                    }
                    if (k == Kind.FULL) stamp(host, "reconnect " + d.id + " (the connection)");
                    line(RECONNECT_LINE);
                    try { s.close(); } catch (RuntimeException ignored) { }
                    s = openAgain(host, out);
                    c = new Context(s.engine(), s.shell(), host.store(), o, out, this, host);
                    c.session = s;
                } catch (RuntimeException e) {
                    if (k == Kind.FULL) stamp(host, "stopped " + d.id + " (an error)");
                    throw e;
                }
                }
                set(d.id, r.status == SetupEngine.Status.DONE ? State.DONE : r.status == SetupEngine.Status.SKIPPED ? State.SKIPPED : State.FAILED, r.message, host);
                if (k == Kind.FULL) {
                    writeState(host.store(), o, d.id, "done");   // resume past any returned result
                    stamp(host, outcome(d.id, r));
                }
            }
        } finally {
            s.close();
        }
        return endOf(k, steps());
    }

    static String outcome(String id, SetupEngine.Result r) {
        if (r.status == SetupEngine.Status.DONE) return "done " + id;
        // Only the app's opening clause. Package lists, permission names and installer output follow : or (.
        String reason = r.message.split("[،,؛.:(\\r\\n]", 2)[0].trim();
        return r.status.name().toLowerCase(java.util.Locale.ROOT) + " " + id
            + " (" + reason.substring(0, Math.min(80, reason.length())) + ")";
    }

    /** run.sh's steps.log: when each step started, ended or stopped (the report turns it into how long each took). A new full run starts it afresh. */
    private static void stamp(Host host, String what) throws IOException {
        String old = host.store().get(SetupReport.STEPS);
        String line = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date(host.now())) + " " + what + "\n";
        host.store().put(SetupReport.STEPS, (old == null ? "" : old) + line);
    }

    /** A gate (the precheck, the backup) ran and did not finish: the rest is skipped. */
    private synchronized boolean stopped() {
        for (Step s : steps) if (gate(s.id) && s.state != State.PENDING && s.state != State.RUNNING && s.state != State.DONE) return true;
        return false;
    }

    /** After a restart a home switch that was cut off is put back by the boot path first (SetupRecovery): the run waits for it, ten minutes at most. */
    private void waitForHome(Host host) throws IOException {
        for (int i = 0; i < RESUME_TRIES; i++) {
            String j = host.store().get("home-switch.json");
            if (j == null || !j.contains("\"state\": \"switching\"")) return;
            host.sleep(RESUME_WAIT_MS);
        }
    }

    /** After a restart the TV's adb takes a while: tried every 15 s for ten minutes (the key is known by then: no prompt). */
    private Session openAgain(Host host, SetupEngine.Out out) throws IOException {
        IOException last = null;
        for (int i = 0; i < RESUME_TRIES; i++) {
            try {
                return host.open(5000, null, out);
            } catch (IOException e) {
                last = e;
                host.sleep(RESUME_WAIT_MS);
            }
        }
        throw new IOException("the TV did not come back after the restart" + (last == null ? "" : ": " + last.getMessage()));
    }

    static String homeNotice(List<Step> steps, SetupEngine.Store store, java.util.function.Function<String, String> tr) {
        for (Step s : steps) {
            if (gate(s.id) && s.state != State.DONE) return "";
            if ("home".equals(s.id) && (s.state == State.FAILED || s.state == State.SKIPPED)) {
                String reason = s.reason;
                // Only reconcile an unfinished switch. Earlier refusals may have an old journal.
                int pending = reason.indexOf("ما تأكدنا أي شاشة");
                if (pending >= 0 || reason.startsWith("انقطعت هذه الخطوة")) {
                    String journal = store.get("home-switch.json");
                    if (journal != null && journal.contains("\"state\": \"done\"")) reason = "تلفزيونك صار الشاشة الرئيسية. اضغط زر الرئيسية في الريموت للتأكد.";
                    if (journal != null && journal.contains("\"state\": \"restored\"")) reason = reason.substring(0, Math.max(0, pending))
                            + "رجّعنا الشاشة السابقة وتأكدنا أن تلفزيونك مو الشاشة الرئيسية. افتح تلفزيونك من صف التطبيقات.";
                }
                return said(reason, tr);
            }
        }
        return "";
    }

    /** a step's reason in the person's language: as one text where the table has it whole (the add-on's watch, HomeKeep, WizardHome), else sentence by sentence */
    static String said(String reason, java.util.function.Function<String, String> tr) {
        String whole = tr.apply(reason);
        if (!whole.equals(reason)) return whole;
        StringBuilder text = new StringBuilder();
        for (String sentence : reason.split("(?<=\\.) ")) {
            if (text.length() > 0) text.append(' ');
            text.append(tr.apply(sentence));
        }
        return text.toString();
    }

    /** the steps that did not finish, the gates aside: what the result page counts and names */
    static List<Step> left(List<Step> steps) {
        List<Step> out = new ArrayList<>();
        for (Step s : steps) if (!gate(s.id) && (s.state == State.FAILED || s.state == State.SKIPPED)) out.add(s);
        return out;
    }

    /** the ends with nothing left to say: the whole setup, the whole undo */
    static final String DONE_TEXT = "انتهى الإعداد. اضغط زر الرئيسية في الريموت. ثم أطفئ تصحيح USB من خيارات المطوّر واختر إلغاء تراخيص تصحيح USB إذا ما تحتاجها (التراجع من هنا يحتاجها).",
        UNDONE_TEXT = "تم الرجوع. أطفئ تصحيح USB من خيارات المطوّر، واختر إلغاء تراخيص تصحيح USB لتنظيف التلفزيون.";

    /** The sentence at the end, exactly the one the setup screen always showed. */
    static End endOf(Kind k, List<Step> steps) {
        if (k == Kind.ANSWERS) {
            boolean ok = !steps.isEmpty() && steps.get(0).state == State.DONE;
            return new End(ok ? steps.get(0).reason : "ما تمّت الأجوبة" + because(steps), !ok);
        }
        if (k == Kind.UNDO) {
            boolean ok = !steps.isEmpty() && steps.get(0).state == State.DONE;
            return new End(ok ? UNDONE_TEXT : "انتهى الرجوع مع ملاحظات" + because(steps), false);
        }
        int failed = 0, skipped = 0;
        boolean apps = false;   // R-1004: only the apps the person ticked did not come: the TV is set up
        for (Step s : steps) {
            if (gate(s.id)) {
                if (s.state != State.DONE) return new End("توقّفنا قبل أي تغيير.", true);
                continue;
            }
            if (s.state == State.FAILED && "extras".equals(s.id)) apps = true;
            else if (s.state == State.FAILED) failed++;
            else if (s.state == State.SKIPPED) skipped++;
        }
        if (failed == 0 && skipped == 0 && !apps) {
            return new End(DONE_TEXT, false);
        }
        // R-746: kept for the report and for a page opened later; the result page itself says it from the steps, in the person's language (SetupActivity.leftLine)
        return new End("خلصنا، وفيه أشياء ما تمّت" + because(steps) + " زر التراجع يرجّع كل شي.", failed > 0);
    }

    /**
     * 4.4 (step 88): the steps that did not finish, named with their reason, in the end sentence itself (the old «details above» pointed to details the page does
     * not show). Two at most, each reason cut to 160 characters; ends with a full stop.
     */
    static String because(List<Step> steps) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Step s : steps) {
            if (s.state != State.FAILED && s.state != State.SKIPPED) continue;
            if (n++ == 2) { b.append("، وغيرها"); break; }
            String why = s.reason == null ? "" : s.reason.trim();
            if (why.length() > 160) why = why.substring(0, 159) + "…";
            while (why.endsWith(".")) why = why.substring(0, why.length() - 1);
            b.append(n == 1 ? ": " : "؛ ").append(label(s.id)).append(why.isEmpty() ? "" : " (" + why + ")");
        }
        return b.append('.').toString();
    }

    /**
     * A cut connection said from what is TRUE (install.sh's home_stop_line, in the app): with a home switch still waiting for its safety switch (the
     * journal says «switching») the stock home comes back by itself within 5 minutes; with none, the home screen was not touched.
     */
    static String cutText(String m, SetupEngine.Store store) {
        String f = friendly(m);
        if (!f.equals(CUT)) return f;
        if (switching(store)) return "انقطع الاتصال بالتلفزيون أثناء تبديل الشاشة الرئيسية. مفتاح الأمان يرجّع الشاشة الأصلية وحده خلال 5 دقائق. إذا ما رجعت اضغط تراجع. وبعدها اضغط ابدأ ونمشي من وين وقفنا.";
        return "انقطع الاتصال بالتلفزيون، والشاشة الرئيسية كما هي (ما كنا في منتصف تبديلها). اضغط ابدأ ونمشي من وين وقفنا.";
    }

    /** 4.4 (the owner's words): «إلغاء» on the prompt; nothing changed, and the screen offers «جهّز كل شي» again */
    /** 4.4 (step 88, the owner's words): the TV's dialog never came; after a restart it comes at once */
    static final String NO_DIALOG_TEXT = "ما ظهرت رسالة السماح؟ أعد تشغيل التلفزيون ثم اضغط ابدأ مرة ثانية. ما تغيّر شي في التلفزيون.";
    static final String CANCELLED_TEXT = "ضغطت إلغاء. اضغط ابدأ مرة ثانية واختر السماح دائماً. ما تغيّر شي في التلفزيون.";
    /** no answer to the prompt in time (it may never have shown) */
    static final String NOT_ACCEPTED_TEXT = "ما وصلنا ردّ على سؤال السماح بتصحيح USB. اضغط ابدأ مرة ثانية واختر السماح دائماً. إذا ما ظهرت الرسالة أصلاً: أعد تشغيل التلفزيون ثم جرّب. ما تغيّر شي في التلفزيون.";   // a prompt left unanswered (e.g. under the screensaver) blocks every later one until adbd restarts: TV test, 30 Oct

    static final String CUT = "انقطع الاتصال بالتلفزيون. إذا كنا في نص تبديل الشاشة الرئيسية ترجع الأصلية وحدها بعد 5 دقائق. جرّب مرة ثانية.";

    /** What a connection error means for the person. */
    static String friendly(String m) {
        String cut = CUT;
        if (m == null) return cut;
        if (m.startsWith("debugging is off")) return "تصحيح USB مطفأ في التلفزيون. فعّله (خيارات المطوّر ← تصحيح USB) ثم اضغط ابدأ.";
        if (AdbClient.cancelled(m)) return CANCELLED_TEXT;
        if (m.contains("permission was not accepted")) return NOT_ACCEPTED_TEXT;   // a prompt left unanswered (e.g. under the screensaver) blocks every later one until adbd restarts: TV test, 30 Oct
        if (m.contains("TLS")) return "هذا التلفزيون يطلب التصحيح اللاسلكي؛ استخدم تصحيح USB العادي.";
        if (m.startsWith("the TV did not come back")) return "ما رجع الاتصال بالتلفزيون بعد إعادة تشغيله. تأكد أن تصحيح USB ما زال مفعّلاً، ثم اضغط ابدأ ونمشي من وين وقفنا.";
        return cut;
    }

    /** For the tests: a fresh runner state (the process-wide one is never reset on the TV). */
    synchronized void resetForTest() {
        reopen = checkedSavedRun = false;
        ring.clear(); seq = 0; steps = new ArrayList<>(); kind = null; running = false; end = null; listener = null; options = new Options();
        live = null; preview = null; awaitingConfirm = false; confirmed = null; promptSince = 0; promptLate = false; promptClosedAt = 0; promptCovered = false; promptAbort = null;
    }

    static List<String> ids(List<Def> plan) {
        List<String> out = new ArrayList<>();
        for (Def d : plan) out.add(d.id);
        return Collections.unmodifiableList(out);
    }
}
