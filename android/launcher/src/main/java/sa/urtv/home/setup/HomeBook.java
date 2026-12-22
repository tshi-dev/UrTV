package sa.urtv.home.setup;

import java.io.IOException;

/**
 * 4.4: every change of the state (HomeTrust), one at a time, each a comparison and a write under one lock. A trial has a number of its own: going on, passing and failing count only for
 * the trial that is live, so a late word or a late alarm of an older trial changes nothing. Only {@link #start} makes a trial, and only the person's own OK calls it. Used by
 * HomeStateProvider (the one process that writes) and, as it is, by the fake TVs of the tests. No Android in here.
 */
final class HomeBook {
    /** the TV's clock and alarms */
    interface Tv {
        long boot();
        long elapsed();
        long now();
        int build();
        String firmware();
        /** the trial's own time limit; its alarm carries the trial's number */
        boolean armTrial(int seconds, String id);
        void disarmTrial();
        /** the next try of the give-back; another alarm than the trial's, so neither ends the other */
        boolean armRecovery(int seconds);
    }

    /** what an alarm (or the TV's start) finds: nothing to do, a trial that still has time, a trial nobody finished (now FAILED: the rescue goes on), or a give-back that may be owed */
    enum Due { NOTHING, LIVE, RESCUE, RECOVER }

    private static final long LOCK_MS = 5_000;

    private final SetupEngine.Store store;
    private final Tv tv;

    HomeBook(SetupEngine.Store store, Tv tv) { this.store = store; this.tv = tv; }

    HomeTrust now() { return HomeTrust.parse(store.get(HomeTrust.FILE)).at(tv.boot(), tv.elapsed()); }

    private java.io.Closeable lock() { return store.lock("state", LOCK_MS); }
    private static void free(java.io.Closeable l) { if (l != null) try { l.close(); } catch (IOException ignored) { } }

    /** a new trial for at most {@code ms}: its number, or "" when nothing was started (nothing is changed then) */
    String start(long ms) {
        java.io.Closeable l = lock();
        if (l == null) return "";
        try {
            HomeTrust was = now();
            if (ms <= 0 || ms > HomeTrust.MAX_LIFE_MS || was.mayAnswer()) return "";
            String id = newId();
            if (!tv.armTrial(seconds(ms), id)) return "";
            HomeTrust t = HomeTrust.of(HomeTrust.State.TRIAL).with("id", id).with("old", was.get("old")).with("lost", was.get("lost")).with("boot", tv.boot()).with("until", tv.elapsed() + ms);
            if (save(t)) return id;
            tv.disarmTrial();
            return "";
        } finally { free(l); }
    }

    /** the same trial goes on for at most {@code ms} more */
    boolean extend(String id, long ms) {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try {
            HomeTrust t = now();
            return ms > 0 && ms <= HomeTrust.MAX_LIFE_MS && t.live(id) && tv.armTrial(seconds(ms), id) && save(t.with("until", tv.elapsed() + ms));
        } finally { free(l); }
    }

    boolean field(String id, String key, String value) {
        if (!String.valueOf(key).matches("watch|step")) return false;
        java.io.Closeable l = lock();
        if (l == null) return false;
        try { HomeTrust t = now(); return t.live(id) && save(t.with(key, value)); } finally { free(l); }
    }

    boolean pass(String id) {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try {
            HomeTrust t = now();
            if (!t.live(id) || !save(of(HomeTrust.State.PASSED, t, id))) return false;
            tv.disarmTrial();
            return true;
        } finally { free(l); }
    }

    /** FAILED, by this trial's own word ({@code id}) or by the person ("": whatever the state is). False: another trial's late word, nothing changed */
    boolean fail(String id, String why) {
        java.io.Closeable l = lock();   // no lock in time: the rescue does not wait any longer
        try { return failNow(id, why); } finally { free(l); }
    }

    private boolean failNow(String id, String why) {
        HomeTrust raw = HomeTrust.parse(store.get(HomeTrust.FILE));
        boolean person = id == null || id.isEmpty();
        if (!person && !(raw.state == HomeTrust.State.TRIAL && raw.get("id").equals(id))) return false;
        tv.armRecovery(SetupEngine.backoffSeconds(0));   // before the word is written: whoever is killed between the two is called again
        HomeTrust f = of(HomeTrust.State.FAILED, raw, raw.get("id").isEmpty() ? newId() : raw.get("id")).with("why", why == null ? "" : why).with("step", raw.get("step")).with("old", raw.get("old")).with("lost", raw.get("lost")).with("owed", 1);
        if (!save(f)) return false;
        try { store.put("home-retries.txt", ""); } catch (IOException ignored) { }
        tv.disarmTrial();
        return true;
    }

    /** an alarm came ({@code id}: the trial it was set for, "" the give-back's own) or the TV started */
    Due due(String id) {
        java.io.Closeable l = lock();
        try {
            HomeTrust raw = HomeTrust.parse(store.get(HomeTrust.FILE)), t = now();
            if (id != null && !id.isEmpty() && !id.equals(raw.get("id"))) return Due.NOTHING;
            if (raw.state != HomeTrust.State.TRIAL) return t.mayTake() && id != null && !id.isEmpty() ? Due.NOTHING : Due.RECOVER;
            if (t.state == HomeTrust.State.TRIAL) {   // it was given more time since that alarm was set
                tv.armTrial(seconds(Math.max(1_000, t.number("until") - tv.elapsed())), raw.get("id"));
                return Due.LIVE;
            }
            return failNow(raw.get("id"), t.get("why")) ? Due.RESCUE : Due.NOTHING;
        } finally { free(l); }
    }

    /** Home was read back as the TV's own and everything we turned off is on again */
    boolean paid(String id) {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try {
            HomeTrust t = now();
            return t.state == HomeTrust.State.FAILED && t.get("id").equals(id) && save(t.with("owed", ""));
        } finally { free(l); }
    }

    /** the person who picked ours by hand did not take the trial: from now on a Home press is passed on */
    boolean asked() {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try {
            HomeTrust t = now();
            if (t.state != HomeTrust.State.NONE && t.state != HomeTrust.State.SAFE) return false;
            return save((t.state == HomeTrust.State.NONE ? t : HomeTrust.of(HomeTrust.State.NONE)).with("asked", 1));
        } finally { free(l); }
    }

    /** «تراجع», or the person took the TV's own home: nothing is tried any more (a failed trial stays failed) */
    boolean clear() {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try { return HomeTrust.refused(now(), HomeTrust.State.NONE, false, false) == null && save(HomeTrust.of(HomeTrust.State.NONE)); } finally { free(l); }
    }

    /** the first state on this TV; {@code first} null: Android did not say yet who Home is, so nothing is written. True: this TV needs the rescue (an old switch cut in the middle) */
    boolean settle(HomeTrust first) {
        java.io.Closeable l = lock();
        try {
            if (l == null || first == null || store.get(HomeTrust.FILE) != null || store.get(HomeTrust.KNOWN) != null) return false;
            if (first.state == HomeTrust.State.FAILED) { tv.armRecovery(SetupEngine.backoffSeconds(0)); return save(first.with("id", newId()).with("owed", 1)); }
            save(first);
            return false;
        } finally { free(l); }
    }

    private HomeTrust of(HomeTrust.State s, HomeTrust was, String id) {
        return HomeTrust.of(s).with("id", id).with("watch", was.get("watch")).with("build", tv.build()).with("fw", tv.firmware()).with("at", tv.now());
    }

    private String newId() { return Long.toString(tv.now(), 36) + "-" + Integer.toString(new java.security.SecureRandom().nextInt(1 << 30), 36); }
    private static int seconds(long ms) { return (int) (ms / 1000) + 1; }

    private boolean save(HomeTrust t) {
        try {
            if (store.get(HomeTrust.KNOWN) == null) store.put(HomeTrust.KNOWN, "1\n");
            store.put(HomeTrust.FILE, t.text());
            return true;
        } catch (IOException | RuntimeException e) { return false; }
    }
}
