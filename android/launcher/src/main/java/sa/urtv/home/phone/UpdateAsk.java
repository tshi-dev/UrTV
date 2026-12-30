package sa.urtv.home.phone;

/**
 * «تحديث تلفزيوني», Android's question for each app: when Android may be asked not to ask, and when a question that was left or lost is opened again
 * by itself. No Android in here (tests/UpdateHalfRun.java).
 *
 * What Android says (SessionParams.setRequireUserAction, read 29 Dec 2026): with REQUEST_INSTALL_PACKAGES the question is spared from Android 12 (API 31) when the session says
 * USER_ACTION_NOT_REQUIRED, the installer declares UPDATE_PACKAGES_WITHOUT_USER_ACTION, the app being installed targets at least 29 (Android 12), 30 (13), 31 (14), 33 (15), 34 (16),
 * 35 (17), and the installer updates itself or is the installer of record of the version that is there (its update owner, where one is set). Anything else, a second update of the same app within half
 * a minute too, and Android asks as before (STATUS_PENDING_USER_ACTION).
 */
public final class UpdateAsk {
    private UpdateAsk() { }

    /** the box says which app is next at least this long before the question covers it */
    static final long READ_MS = 2000;
    /** back on the page: an answer given on the question (a «no» arrives a moment after its screen has closed) comes first */
    static final long ANSWER_MS = 1500;
    /** how often a question is opened by itself; after that the button does */
    static final int TIMES = 2;
    /** a session that moved on by more than this since it asked is being installed (Android: 0.8 when all is handed over, 0.9 once it may) */
    static final float MOVED = .05f;
    static final long ADHAN_MS = 6 * 60_000L;

    /** SessionParams.setRequireUserAction exists */
    public static boolean mayBeSilent(int sdk) { return sdk >= 31; }

    /** our own app replaces itself without a question: known up to Android 17, by the target Android wants; a later one is taken to ask */
    public static boolean selfSilent(int sdk, int target) {
        if (sdk < 31 || sdk > 37) return false;
        return target >= (sdk <= 32 ? 29 : sdk == 33 ? 30 : sdk == 34 ? 31 : sdk == 35 ? 33 : sdk == 36 ? 34 : 35);
    }

    /** nobody has to say yes to that one, so nobody would know why the adhan stopped: it waits for its end */
    public static boolean waitsForAdhan(boolean adhanLive, long waited) { return adhanLive && waited < ADHAN_MS; }

    /**
     * In how many ms the page in front opens the question by itself; -1: it does not. everOpened: it was tried already (from the background too, where Android 10 and
     * later may drop it without a word); fromFront: how often from the page in front; back: the page came back to the front since; askedAgo: since the box named the app; backAgo: since it came back.
     */
    public static long openIn(boolean known, boolean everOpened, int fromFront, boolean back, long askedAgo, long backAgo) {
        if (!known) return -1;
        if (!everOpened) return Math.max(0, READ_MS - askedAgo);
        if (fromFront >= TIMES || !back) return -1;
        return Math.max(0, ANSWER_MS - backAgo);
    }
}
