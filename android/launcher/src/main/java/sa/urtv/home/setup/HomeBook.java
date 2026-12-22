package sa.urtv.home.setup;

import java.io.IOException;

/**
 * 4.4: every change of the state (HomeTrust), one at a time, each a comparison and one write under one lock. Only {@link #start} makes a trial, and only the person's own OK calls it. Used
 * by HomeStateProvider and the rescue's receivers (one process) and, as it is, by the fake TVs of the tests. No Android in here. What the remote's safety stands on:
 *
 * A. Nobody changes the state without the lock. Not got in time: nothing is changed, the alarm is set and tries again (LATER). Meanwhile the rescue does what needs no state: the TV's own
 *    home opened, the add-on told to drop its keys.
 * B. Who holds Home changes in one place, under one lock, and what was decided before a wait is read again after it, right before each command (HomeSwitch). A rescue is finished only when
 *    Home was read back there after the last writer let go; one place pays its debt then, whoever restored the TV (HomeSwitch.pay). Until then its alarm stays set.
 * C. One record, one write. The first state is its own mark that this TV was looked at. The debt of a rescue is a file of its own (HomeTrust.DEBT): no trial can erase it, and none starts
 *    while it is open.
 * D. The proof that the TV, not the person, took Home is dropped the moment our home is left, by the event itself. No fresh proof: Home is never taken back (SetupHook, RoleBootRule).
 * E. The computer's switch says «restored» only after it read back: the TV's own home is on, in front, and holds Home (optimize/install.sh, stock_back).
 * F. The add-on: a press whose DOWN it took is its own until the UP, whatever ends in between (HeldKey); it asks for its yes again and again, with pauses (TrustLease).
 * G. Tries are counted in memory too, so a disk that takes no word cannot make them endless (Tries); a no to the trial counts in memory at once (HomeTrial.asked).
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
        /** the next try of the give-back; another alarm than the trial's, so neither ends the other. {@code word}: what {@link #due} is told then */
        boolean armRecovery(int seconds, String word);
        void disarmRecovery();
    }

    /** what a word finds: nothing to do, a trial that still has time, a failure (written now: the rescue goes on), a give-back that may be owed, or no lock or no disk (rule A) */
    enum Due { NOTHING, LIVE, RESCUE, RECOVER, LATER }

    /** the alarm's word of a failure that may not be written yet; after it the trial's number, or (the person's own word, whatever the state is) "=" and the number of the state they said it about */
    static final String FAIL = "!";
    private static final long LOCK_MS = 5_000;

    private final SetupEngine.Store store;
    private final Tv tv;

    HomeBook(SetupEngine.Store store, Tv tv) { this.store = store; this.tv = tv; }

    private HomeTrust raw() { return HomeTrust.read(store.get(HomeTrust.DEBT), store.get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.SAFE)); }
    HomeTrust now() { return raw().at(tv.boot(), tv.elapsed()); }

    private java.io.Closeable lock() { return store.lock("state", LOCK_MS); }
    private static void free(java.io.Closeable l) { if (l != null) try { l.close(); } catch (IOException ignored) { } }

    /** a new trial for at most {@code ms}: its number, or "" when nothing was started (nothing is changed then) */
    String start(long ms) {
        java.io.Closeable l = lock();
        if (l == null) return "";
        try {
            HomeTrust was = now();
            if (ms <= 0 || ms > HomeTrust.MAX_LIFE_MS || was.mayAnswer() || was.owed()) return "";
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

    /** something failed: this trial ({@code id}), or the person says so ("": whatever the state is). NOTHING: another trial's late word */
    Due fail(String id, String why) {
        java.io.Closeable l = lock();
        HomeTrust raw = raw();
        String word = FAIL + (id == null || id.isEmpty() ? "=" + raw.get("id") : id);
        if (l == null) return later(word);
        try { return failNow(raw, word, why); } finally { free(l); }
    }

    /** the failure is about the state there is: a trial that is over, or another one, is not failed any more, and its word is never set again */
    private static boolean about(HomeTrust raw, String word) { String id = word.substring(FAIL.length()); return id.startsWith("=") ? raw.get("id").equals(id.substring(1)) : raw.live(id); }

    private Due failNow(HomeTrust raw, String word, String why) {
        if (!about(raw, word)) return Due.NOTHING;
        again(0, word);   // before the word is written: whoever is killed between the two is called again
        if (!save(HomeTrust.DEBT, of(HomeTrust.State.FAILED, raw, newId()).with("why", why == null ? "" : why).with("step", raw.get("step")).with("old", raw.get("old")).with("lost", raw.get("lost")))) return later(word);
        try { store.put(Tries.FILE, ""); } catch (IOException ignored) { }
        tv.disarmTrial();
        lates = 0;
        return Due.RESCUE;
    }

    /** how often a word was put off since the last failure that was written: a disk that takes no word at all must not wake the TV for ever */
    private int lates;

    /** rule A: nothing was changed; the same word comes again, a little later each time */
    private Due later(String word) { again(lates++, word); return Due.LATER; }

    private void again(int n, String word) {
        if (n >= Tries.CAP || lates > Tries.CAP) return;
        int s = SetupEngine.backoffSeconds(n);
        if (word.isEmpty() || word.startsWith(FAIL)) tv.armRecovery(s, word); else tv.armTrial(s, word);
    }

    /** an alarm came ({@code word}: the trial it was set for, a failure to write, "" the give-back's own) or the TV started */
    Due due(String word) {
        String w = word == null ? "" : word;
        HomeTrust found = raw();
        if (!found.owed() && !w.isEmpty() && !(w.startsWith(FAIL) ? about(found, w) : found.state == HomeTrust.State.TRIAL)) return Due.NOTHING;   // of a trial that is over
        if (found.owed()) again(0, "");   // the alarm that came is used up: whoever is killed from here on is called again
        else if (w.startsWith(FAIL)) again(0, w);
        else if (found.state == HomeTrust.State.TRIAL) again(0, found.get("id"));
        java.io.Closeable l = lock();
        if (l == null) return later(w);
        try {
            HomeTrust raw = raw(), t = raw.at(tv.boot(), tv.elapsed());
            if (raw.owed()) return Due.RECOVER;
            if (w.startsWith(FAIL)) return failNow(raw, w, "late");
            if (raw.state != HomeTrust.State.TRIAL) return w.isEmpty() ? Due.RECOVER : Due.NOTHING;
            if (t.state != HomeTrust.State.TRIAL) return failNow(raw, FAIL + raw.get("id"), t.get("why"));
            tv.armTrial(seconds(Math.max(1_000, t.number("until") - tv.elapsed())), raw.get("id"));   // another trial, or more time, since that alarm was set
            return Due.LIVE;
        } finally { free(l); }
    }

    /** only for HomeSwitch.pay, which checked it: the state says FAILED by itself first, then the debt goes, with its count of tries and its alarm */
    boolean paid(String id) {
        java.io.Closeable l = lock();
        if (l == null) return false;
        try {
            HomeTrust t = now();
            if (!t.owed() || !t.get("id").equals(id) || !save(HomeTrust.FILE, t.with("owed", ""))) return false;
            store.put(HomeTrust.DEBT, "");
            tv.disarmRecovery();
            store.put(Tries.FILE, "");
            return true;
        } catch (IOException e) { return false; } finally { free(l); }
    }

    /** the tries of one debt: on the disk for the next process, and in memory for a disk that takes no word */
    static final class Tries {
        static final String FILE = "home-retries.txt";
        static final int CAP = 40;
        private String debt = "";
        private int n;

        static int written(SetupEngine.Store s) { try { return Integer.parseInt(String.valueOf(s.get(FILE)).trim()); } catch (NumberFormatException e) { return 0; } }

        /** the wait before the try after this one, in seconds; -1: that was the last */
        int next(SetupEngine.Store s, String id) {
            int before;
            synchronized (this) {
                before = Math.max(id.equals(debt) ? n : 0, written(s));
                debt = id;
                n = Math.min(CAP, before + 1);
            }
            if (before >= CAP) return -1;
            try { s.put(FILE, (before + 1) + "\n"); } catch (IOException ignored) { }
            return SetupEngine.backoffSeconds(before);
        }

        void over(SetupEngine.Store s) { synchronized (this) { n = 0; } try { s.put(FILE, ""); } catch (IOException ignored) { } }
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

    /** the first state on this TV; {@code first} null: Android did not say yet who Home is, so nothing is written. RESCUE: an old switch was cut in the middle */
    Due settle(HomeTrust first) {
        java.io.Closeable l = lock();
        if (l == null) return Due.NOTHING;   // the next start of our home, or of the TV, asks again
        try {
            if (first == null || store.get(HomeTrust.FILE) != null || raw().owed()) return Due.NOTHING;
            if (first.state == HomeTrust.State.FAILED) return failNow(first, FAIL + "=", first.get("why"));
            save(first);
            return Due.NOTHING;
        } finally { free(l); }
    }

    private HomeTrust of(HomeTrust.State s, HomeTrust was, String id) {
        return HomeTrust.of(s).with("id", id).with("watch", was.get("watch")).with("build", tv.build()).with("fw", tv.firmware()).with("at", tv.now());
    }

    private String newId() { return Long.toString(tv.now(), 36) + "-" + Integer.toString(new java.security.SecureRandom().nextInt(1 << 30), 36); }
    private static int seconds(long ms) { return (int) (ms / 1000) + 1; }

    private boolean save(HomeTrust t) { return save(HomeTrust.FILE, t); }

    private boolean save(String file, HomeTrust t) { try { store.put(file, t.text()); return true; } catch (IOException | RuntimeException e) { return false; } }
}
