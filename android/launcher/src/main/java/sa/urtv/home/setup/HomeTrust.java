package sa.urtv.home.setup;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 4.4, the remote's safety: may our home be this TV's home? One small file (files/setup/home-trial.txt), one writer (HomeStateProvider, in the rescue process), read
 * by everybody before anything takes Home or keeps it; the rules are at the top of HomeBook.
 *
 * EXISTING: our home was the TV's home before 4.4 (left as it is, never called proved). TRIAL: ours is the home for a few minutes, while the person proves the remote
 * on moving targets (HomeTrial). PASSED: they did. FAILED: the trial was not finished; it stays until the person starts a new one. NONE: nothing was tried (an app and a
 * screensaver only). SAFE: the file is gone or cannot be read. Only EXISTING and PASSED may take Home. In every other state a Home press that reaches our home is passed
 * on to the TV's own (HomeDoor). No Android in here: tests/HomeTrustRun.java.
 */
final class HomeTrust {
    static final String FILE = "home-trial.txt";
    /** the rescue's debt: the whole FAILED record, written in one go when something fails, empty again when Home was given back. While it is there it is the state, whatever {@link #FILE} says */
    static final String DEBT = "home-debt.txt";

    enum State { EXISTING, TRIAL, PASSED, FAILED, NONE, SAFE }

    final State state;
    private final Map<String, String> f;

    /** the name of the last line (not a preference: the sleep timer has one of the same name) */
    private static final String LAST = "end";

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
        for (Map.Entry<String, String> e : f.entrySet()) if (!e.getKey().equals("state") && !e.getKey().equals(LAST)) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        return b.append("end=1\n").toString();
    }

    /** anything but a whole record: SAFE */
    static HomeTrust parse(String text) {
        if (text == null || !text.endsWith("\nend=1\n")) return of(State.SAFE);
        Map<String, String> m = new LinkedHashMap<>();
        for (String l : text.split("\n")) { int eq = l.indexOf('='); if (eq > 0) m.put(l.substring(0, eq), l.substring(eq + 1)); }
        State s;
        try { s = State.valueOf(m.getOrDefault("state", "")); } catch (IllegalArgumentException e) { return of(State.SAFE); }
        m.remove("state"); m.remove(LAST);
        return new HomeTrust(s, m);
    }

    /** the trial with this number is the one that goes on */
    boolean live(String id) { return state == State.TRIAL && id != null && !id.isEmpty() && id.equals(get("id")); }

    /** nothing that a switch of Home is decided on changed: the state, its trial or failure, and the debt */
    boolean same(HomeTrust o) { return state == o.state && get("id").equals(o.get("id")) && owed() == o.owed(); }

    /** the rescue still has to give Home back over adb, or to turn on again what our setup turned off */
    boolean owed() { return state == State.FAILED && "1".equals(get("owed")); }

    /** our home may take Home, keep it, take it back, and bring itself to the front */
    boolean mayTake() { return state == State.EXISTING || state == State.PASSED; }

    /** ours answers Home now: also during the trial */
    boolean mayAnswer() { return mayTake() || state == State.TRIAL; }

    /** the add-on's Home watch and catch: with mayTake, and in a trial that was found to need them */
    boolean mayWatch() { return mayTake() || trialWatch(); }

    /** a trial that goes on and was found to need the add-on's Home watch */
    boolean trialWatch() { return state == State.TRIAL && "1".equals(get("watch")); }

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
     * The first look on a TV (no file, and never one): EXISTING only when this install is an update, no switch is half done, and ours holds Home NOW. A finished switch whose Home is
     * another's now is not one: nothing an older version wrote says whether the TV took it or the person chose it, so it is left there («lost»: our app says one line and may offer the
     * trial). A half-done old switch is the rescue's. null: an update, and Android does not say who Home is yet: nothing is decided before it does.
     */
    static HomeTrust first(boolean updated, Holder home, String journalState) {
        if ("switching".equals(journalState)) return of(State.FAILED).with("why", "old_switch").with("old", updated ? 1 : 0);
        if (!updated) return of(State.NONE);
        if (home == Holder.OURS) return of(State.EXISTING);
        if (home == Holder.UNKNOWN) return null;
        return "done".equals(journalState) ? of(State.NONE).with("old", 1).with("lost", 1) : of(State.NONE).with("old", 1);
    }

    /** who holds Home: UNKNOWN is Android's chooser, a stand-in (the TV's settings, the setup wizard), or no answer */
    enum Holder { OURS, OTHER, UNKNOWN }

    /**
     * The reports' line (R-595): fixed words and numbers only: the state, the last step of the trial, what ended it, whether the add-on was needed for Home, the starts of the TV that
     * ended at once, and whether the give-back over adb is still owed.
     */
    static String reportLine(HomeTrust t, String shortStarts) {
        return "- Home trial: " + t.state + ", last step " + word(t.get("step")) + ", ended by " + word(t.get("why")) + ", add-on for Home " + ("1".equals(t.get("watch")) ? "yes" : "no")
            + ", short starts " + ShortStarts.parse(shortStarts).shorts + ", give-back " + (t.owed() ? "owed" : "nothing owed");
    }

    private static String word(String s) { return s.matches("[A-Za-z_]{1,24}") ? s : "none"; }

    static boolean open(String debt) { return debt != null && !debt.trim().isEmpty(); }

    /**
     * What a read of the disk means; the debt is read before the file (paid: the file says FAILED before the debt goes). {@code first}: what counts when nothing was ever written; null:
     * Android does not say who Home is yet («wait»: nothing is taken and nothing is passed on).
     */
    static HomeTrust read(String debt, String text, HomeTrust first) {
        if (open(debt)) { HomeTrust d = parse(debt); return (d.state == State.FAILED ? d : of(State.FAILED)).with("owed", 1); }
        return text != null ? parse(text) : first != null ? first : of(State.NONE).with("old", 1).with("wait", 1);
    }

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
