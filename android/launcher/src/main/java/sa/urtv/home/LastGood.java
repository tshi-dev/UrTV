package sa.urtv.home;

/**
 * Reads that can fail for a while (the screensaver's settings: the TV kills its process and will not start it from the background): the last
 * good value is kept and handed out, marked stale, while a read fails; a stale value may be shown but must never be taken for a fresh answer
 * (it must not become a remembered place or decide the adhan alarm). Reads within shareMs of the last good one share it. No Android: tests/PlaceMemoryRun.java.
 */
public final class LastGood<T> {
    public interface Query<T> { T ask(); }   // null: no answer

    public static final class Read<T> {
        public final T value;
        public final boolean stale;
        Read(T value, boolean stale) { this.value = value; this.stale = stale; }
    }

    // R-560: peek and expire never wait. The query (a cross-process call to the screensaver's provider, which may have to cold-start or keep
    // crashing on a weak TV) runs under `asking` only; peek and expire take no lock, so the UI thread (ConfigSnapshot.ui / known / expire, on every
    // start, return, tick and some keys) never waits behind a worker's query. Readers still go one at a time and share an answer inside shareMs.
    private final Object asking = new Object();
    private volatile T last;
    private volatile long lastAt;
    private volatile boolean expired;

    /** the last good value, never a query and never a wait (null when there was none) */
    public T peek() { return last; }

    /** 4.5: the next read asks again whatever the time (a setting just changed: Prefs.LOOK_CHANGED); the last answer stays for peek. Never waits */
    public void expire() { expired = true; }

    public Read<T> read(long now, long shareMs, Query<T> query) {
        synchronized (asking) {
            T l = last;
            if (!expired && l != null && now - lastAt >= 0 && now - lastAt < shareMs) return new Read<>(l, false);
            expired = false;   // an expire() during the query below makes the next read ask again
            T v = query.ask();
            if (v != null) { lastAt = now; last = v; return new Read<>(v, false); }
            expired = true;   // 4.4 speed 6: no answer: the next read asks again, it is not handed the old one as fresh inside shareMs
            return new Read<>(last, true);   // the last good one (null when there never was one)
        }
    }
}
