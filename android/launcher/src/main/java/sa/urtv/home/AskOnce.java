package sa.urtv.home;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.4 speed 7: what the package manager said, for the questions the minute tick asks again and again on the UI thread (our apps' versions, the TV's search).
 * Everything is forgotten when an app is installed, updated, changed or removed, at every return to the home and after an update check (forget), and an answer
 * is never older than an hour, should a TV lose the signal. No Android: tests/PerfAskRun.java.
 */
final class AskOnce {
    interface Ask<T> { T ask(); }

    static final long KEEP_MS = 3600_000L;
    /** the packages' one (UpdateNotice, GlobalSearch) */
    static final AskOnce PACKAGES = new AskOnce();

    private static final class Kept {
        final Object value; final long at;
        Kept(Object value, long at) { this.value = value; this.at = at; }
    }
    private final ConcurrentHashMap<String, Kept> kept = new ConcurrentHashMap<>();
    private volatile int gen;

    /** the kept answer (null is an answer too), else a new one; {@code now}: elapsedRealtime. One key is always asked for one type */
    @SuppressWarnings("unchecked")
    <T> T get(String key, long now, Ask<T> q) {
        Kept k = kept.get(key);
        if (k != null && now - k.at >= 0 && now - k.at < KEEP_MS) return (T) k.value;
        int g = gen;
        T v = q.ask();
        if (g == gen) { kept.put(key, new Kept(v, now)); if (g != gen) kept.remove(key); }   // forgotten while it was asked: used now, not kept
        return v;
    }

    void forget() { gen++; kept.clear(); }
}
