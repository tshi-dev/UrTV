package sa.urtv.home.setup;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 4.4, the remote's safety: may our home be this TV's home? One small file (files/setup/home-trial.txt), one writer (HomeStateProvider, in the rescue process), read
 * by everybody before anything takes Home or keeps it.
 *
 * EXISTING: our home was the TV's home before 4.4 (left as it is, never called proved). TRIAL: ours is the home for a few minutes, while the person proves the remote
 * on moving targets (HomeTrial). PASSED: they did. FAILED: the trial was not finished; it stays until the person starts a new one. NONE: nothing was tried (an app and a
 * screensaver only). SAFE: the file is gone or cannot be read. Only EXISTING and PASSED may take Home. In every other state a Home press that reaches our home is passed
 * on to the TV's own (HomeDoor). No Android in here: tests/HomeTrustRun.java.
 */
final class HomeTrust {
    static final String FILE = "home-trial.txt";
    /** written with the first state: from then on a missing {@link #FILE} is a loss (SAFE), not a TV that never had one */
    static final String KNOWN = "home-trial-known.txt";

    static final String OWED = "home-rescue.txt";   // Rescue: the give-back over adb that is still to do

    enum State { EXISTING, TRIAL, PASSED, FAILED, NONE, SAFE }

    final State state;
    private final Map<String, String> f;

    private HomeTrust(State s, Map<String, String> f) { state = s; this.f = f; }

    static HomeTrust of(State s) { return new HomeTrust(s, new LinkedHashMap<>()); }

    /** the same record with one more word */
    HomeTrust with(String key, Object value) {
        Map<String, String> m = new LinkedHashMap<>(f);
        m.put(key, String.valueOf(value).replaceAll("[\\r\\n=]", " "));
        return new HomeTrust(state, m);
    }

    String get(String key) { String v = f.get(key); return v == null ? "" : v; }
    long number(String key) { try { return Long.parseLong(get(key)); } catch (NumberFormatException e) { return -1; } }

    /** the file's text; its last line says it is whole */
    String text() {
        StringBuilder b = new StringBuilder("state=").append(state).append('\n');
        for (Map.Entry<String, String> e : f.entrySet()) if (!e.getKey().equals("state") && !e.getKey().equals("end")) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        return b.append("end=1\n").toString();
    }

    /** anything but a whole record: SAFE */
    static HomeTrust parse(String text) {
        if (text == null || !text.endsWith("\nend=1\n")) return of(State.SAFE);
        Map<String, String> m = new LinkedHashMap<>();
        for (String l : text.split("\n")) { int eq = l.indexOf('='); if (eq > 0) m.put(l.substring(0, eq), l.substring(eq + 1)); }
        State s;
        try { s = State.valueOf(m.getOrDefault("state", "")); } catch (IllegalArgumentException e) { return of(State.SAFE); }
        m.remove("state"); m.remove("end");
        return new HomeTrust(s, m);
    }

    /** our home may take Home, keep it, take it back, and bring itself to the front */
    boolean mayTake() { return state == State.EXISTING || state == State.PASSED; }

    /** ours answers Home now: also during the trial */
    boolean mayAnswer() { return mayTake() || state == State.TRIAL; }

    /** the add-on's Home watch and catch: with mayTake, and in a trial that was found to need them */
    boolean mayWatch() { return mayTake() || state == State.TRIAL && "1".equals(get("watch")); }

    /** the add-on's key filter: as the watch; and on a TV that had UrTV before 4.4 as an app only (its taught buttons go on as they were) until something failed */
    boolean mayFilter() { return mayWatch() || state == State.NONE && "1".equals(get("old")); }

    /** a trial of another start of the TV, or past its time: nobody finished it. It is a failed one for every reader, also before the rescue has written so */
    HomeTrust at(long boot, long elapsedMs) {
        if (state != State.TRIAL) return this;
        boolean live = number("boot") == boot && number("until") >= elapsedMs && number("until") - elapsedMs <= MAX_LIFE_MS;
        return live ? this : new HomeTrust(State.FAILED, f).with("why", number("boot") == boot ? "time" : "restart");
    }

    /** no stage of a trial waits longer than this; a longer time in the file is not ours */
    static final long MAX_LIFE_MS = 15 * 60_000L;

    /**
     * The first look on a TV (no file, and never one): EXISTING only with a proof that ours was the home before 4.4: this install is an update, no switch is half done, and
     * ours holds Home now, or the switch was finished and the TV took the role back by itself (journal «done» and the person's word). A half-done old switch is the rescue's.
     */
    static HomeTrust first(boolean updated, boolean oursHome, String journalState, boolean wanted) {
        if ("switching".equals(journalState)) return of(State.FAILED).with("why", "old_switch").with("old", updated ? 1 : 0);
        if (updated && (oursHome || wanted && "done".equals(journalState))) return of(State.EXISTING);
        return updated ? of(State.NONE).with("old", 1) : of(State.NONE);
    }

    /**
     * The reports' line (R-595): fixed words and numbers only: the state, the last step of the trial, what ended it, whether the add-on was needed for Home, the starts of the TV that
     * ended at once, and whether the give-back over adb is still owed.
     */
    static String reportLine(HomeTrust t, String shortStarts, String owed) {
        return "- Home trial: " + t.state + ", last step " + word(t.get("step")) + ", ended by " + word(t.get("why")) + ", add-on for Home " + ("1".equals(t.get("watch")) ? "yes" : "no")
            + ", short starts " + ShortStarts.parse(shortStarts).shorts + ", give-back " + (owed == null || owed.trim().isEmpty() ? "nothing owed" : "owed");
    }

    private static String word(String s) { return s.matches("[A-Za-z_]{1,24}") ? s : "none"; }

    /** what a read of the disk means: {@code known}: a state was written here before */
    static HomeTrust read(String text, boolean known, HomeTrust first) { return text == null && !known ? first : parse(text); }

    /**
     * May this change be written? Only the rescue says FAILED; FAILED goes only by a new trial; PASSED comes only from a trial that lives. EXISTING and NONE only as the
     * first word. null: refused.
     */
    static String refused(HomeTrust now, State to, boolean rescue, boolean first) {
        switch (to) {
            case FAILED: return rescue ? null : "only the rescue";
            case PASSED: return now.state == State.TRIAL ? null : "no trial";
            case TRIAL: return null;
            case EXISTING: return first ? null : "not the first word";
            case NONE: return first || now.state != State.FAILED ? null : "a failed trial stays";
            default: return "no";
        }
    }
}
