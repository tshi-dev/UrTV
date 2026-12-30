package sa.urtv.home;

/**
 * 4.4 (R-401): the HOME role did not stick on some TVs (ignored, back to the stock home after a reboot, or a Chromecast's setup wizard took it), and the
 * home re-applied it once, then said nothing. At BOOT_COMPLETED the holder is read again (SetupHook.roleAtBoot) and logged, and while the person's home
 * is ours (HOME_WANTED) and the role is not: the role is given back once (over our own kept adb link), and when that was done already or did not hold,
 * the home says so ONCE at its next start (RoleNotice), until the role is ours again. Never over the setup wizard (setupwraith: a Chromecast's casting and
 * a TV's saved Wi-Fi hang on it; the add-on's Home catch is the way there), never while a setup runs. No Android in here (tests/RoleBootRun.java).
 */
public final class RoleBootRule {
    private RoleBootRule() { }

    public static final int NONE = 0, REASSERT = 1, NOTICE = 2;

    /** the notice file's words (SetupHook.ROLE_NOTICE): nothing, waiting for the home's next start, said */
    public static final String PENDING = "pending", TOLD = "told";

    /**
     * @param wanted the person's home is ours (HOME_WANTED)   @param ours our home holds HOME now   @param holder the package Android opens for HOME
     * @param reapplied the role was given back once since the person's last switch (HOME_REAPPLIED)   @param notice the notice file's word
     * @param busy a setup runs, the safety switch waits, or the person was offered the stock home back
     */
    public static int decide(boolean wanted, boolean ours, String holder, boolean reapplied, String notice, boolean busy) {
        if (!wanted || ours || busy) return NONE;
        boolean told = TOLD.equals(notice) || PENDING.equals(notice);
        if (StockHome.WRAITH.equals(holder)) return told ? NONE : NOTICE;
        if (!reapplied) return REASSERT;
        return told ? NONE : NOTICE;
    }

    /** a look at the start of the TV: nobody has been in its settings yet */
    public static final long START_MS = 3 * 60_000L;

    /**
     * 4.4 (R-609): Android 8 and 9 have no HOME role, and where the TV's own home asks for Home first Android names that one also right after it was given to ours; the add-on's watch is what
     * brings ours there. So it is on a later Android whose role did not take ours (a Google TV that refuses it). So the same name as at the moment the remote's trial passed is no loss: nobody took anything.
     * @param holder what Android opens for HOME now   @param atPass what it named when the trial passed ("" or null: ours, or no trial)
     */
    public static boolean neverOurs(String holder, String atPass) { return holder != null && !holder.isEmpty() && holder.equals(atPass); }

    /**
     * R-1445 (a TCL with Android 14): from Android 12 on Google TV's home names itself first for Home and takes it at every start of the TV, also while the HOME role is ours. Giving the role back
     * alone does not hold there; the add-on's Home watch does. {@code opens}: the package Android names for Home.
     */
    public static boolean needsWatch(int sdk, String opens) { return sdk >= 31 && StockHome.KNOWN[0].equals(opens); }

    /**
     * ... and it took this start of the TV: the role is ours, so Android's word alone says nothing (on such a TV Home may open ours all the same). But a TV whose home is ours opens it at its start
     * by Home, and in this start no press of Home reached us. @param boot this start's number   @param pressed the start in which one did last ("": this version has not written one yet)
     */
    public static boolean tookStart(int sdk, boolean roleOurs, String opens, boolean addon, long boot, String pressed) {
        return roleOurs && !addon && boot >= 0 && needsWatch(sdk, opens) && !pressed.isEmpty() && !pressed.equals(String.valueOf(boot));
    }

    /** who took Home from ours: nobody real holds it (the chooser, the setup wizard, a settings stand-in), the person, the TV, or it is not known */
    public static final int NOBODY = 0, PERSON = 1, TV = 2, DOUBT = 3;
    /** R-1706: Android did not answer who the home is: nothing is taken back and nothing is ended; the next look asks again */
    public static final int UNASKED = 4;

    /**
     * 4.4 (R-592): a home the person chose always wins, however short the TV is on, so Home is taken back only with a proof that the TV took it. The proof is that the person had no way
     * to: our home was the TV's home and in front, and was never left for another screen until this look (in the same start of the TV); or the TV went off like that and this is the
     * first look of its next start. An app somebody installed is the person's. All else is DOUBT: it is left as it is, and our app says one line.
     * @param proven a look of this process found ours as Home and in front, and our home was not left since   @param last what the last look of the start before wrote down ({@link #seen};
     * "" once our home was left)   @param boot this start's number   @param upMs how long the TV is on
     */
    public static int took(String holder, String cls, String self, boolean systemApp, boolean proven, String last, long boot, long upMs) {
        if (holder == null || holder.isEmpty() || holder.equals(self) || !StockHome.real(holder, cls)) return NOBODY;
        if (!systemApp) return PERSON;
        if (proven) return TV;
        if (boot < 0) return DOUBT;
        if (seen(boot - 1, true).equals(last) && upMs <= START_MS) return TV;
        return DOUBT;
    }

    /** R-1473: Home is given back to ours by one thread at a time, whoever asked: the start of the TV, its late looks, or our home coming up */
    public static final class Claim {
        private final java.util.concurrent.atomic.AtomicBoolean held = new java.util.concurrent.atomic.AtomicBoolean();
        /** true for one of them only, until {@link #free} */
        public boolean take() { return held.compareAndSet(false, true); }
        public void free() { held.set(false); }
        public boolean held() { return held.get(); }
    }

    /**
     * Rule D of HomeBook: the proof that nobody could have been in the TV's settings: a look found ours as Home while our home was in front, and it was not left since. It ends in the
     * moment our home is left, by that event itself (one number, on the UI thread), however late the looks and the disk are.
     */
    public static final class Proof {
        private volatile boolean front;
        private volatile int stay, proven = -1;

        public void shown() { front = true; }
        public void left() { front = false; stay++; }
        /** a look begins: this stay in front, or -1 */
        public int look() { return front ? stay : -1; }
        /** what look {@code in} found: ours is Home (or the TV was proved to have taken it: adb may answer only later) */
        public void found(int in) { if (in >= 0) proven = in; }
        public int stay() { return stay; }
        public boolean holds() { return proven == stay; }
        public boolean holds(int in) { return in == stay; }
        /** our home was not left since this process started: what the disk says of the start before still counts */
        public boolean neverLeft() { return stay == 0; }
    }

    /**
     * R-737: Android 8 and 9 keep who is Home in a list of the person's choices, and take a home that is not the TV's own out of it when it crashes again and again. So after a counted death of
     * ours, with no choice of anybody left in that list, it was Android that took Home. A later Android has the HOME role, which a crash does not end.
     * @param died a counted death of ours came before this process   @param chosen another home than ours stands in Android's list of choices for Home
     */
    public static boolean crashTook(boolean died, int sdk, boolean chosen) { return died && sdk < 29 && !chosen; }

    /** ... then Home is given back once more for each version of ours, beside the one time since the person's last switch. {@code backAt}: the version that had it */
    public static boolean crashBack(boolean crashTook, String backAt, long version) { return crashTook && !String.valueOf(version).equals(backAt); }

    /** the line of a look that found ours as Home: in front (nobody can be in the TV's settings), or not */
    public static String seen(long boot, boolean front) { return boot + (front ? " front" : " left"); }

    /** the log's word for the holder: ours, the setup wizard, a settings stand-in, a known stock home by its package, another app, none (never an app the person installed by name) */
    public static String holderWord(String pkg, String cls, String self) {
        if (pkg == null || pkg.isEmpty()) return "none";
        if (pkg.equals(self)) return "ours";
        if (pkg.equals(StockHome.WRAITH)) return "setup wizard";
        if (!StockHome.real(pkg, cls)) return "settings";
        for (String k : StockHome.KNOWN) if (k.equals(pkg)) return k;
        return "another app";
    }
}
