package sa.urtv.screensaver.games.reciter;

/**
 * When the verse may sound and when it must be silent (docs/GAMES-QURAN.md; no Android, tests/ReciterTest.java). An adhan, a call or another player takes the sound: the verse stops AT ONCE and waits; when the
 * sound is given back it starts again from its beginning, because a verse is never continued from the middle. When another app keeps the sound for good, nothing is taken back until the person presses OK.
 */
public final class VerseGate {
    public enum State { IDLE, WAIT, PLAYING, OVER }
    private State state = State.IDLE; private boolean away, forGood, tried;

    public State state() { return state; }
    /** a verse is asked for: it waits until it may sound. Someone has just moved the game on, so a sound that was taken for good before may be asked for again. */
    public void want() { state = State.WAIT; tried = false; if (forGood) away = forGood = false; }
    /** nobody took the sound from us: it may be asked for now */
    public boolean mayAsk() { return state == State.WAIT && !away; }
    /** the sound was given: the verse starts from its beginning */
    public boolean granted() { if (!mayAsk()) return false; state = State.PLAYING; return true; }
    /** the player gave up on the file: true the first time, when the verse waits to be tried once more (a busy decoder, not a bad file) */
    public boolean failed() { if (state != State.PLAYING || tried) return false; tried = true; state = State.WAIT; return true; }
    /** the sound was taken: true when the verse was playing and must stop now */
    public boolean loss(boolean good) { away = true; forGood = good; if (state != State.PLAYING) return false; state = State.WAIT; return true; }
    /** the sound came back: true when a verse waits for it */
    public boolean gain() { away = forGood = false; return state == State.WAIT; }
    /** another app keeps the sound: only the person brings the verse back */
    public boolean needsOk() { return away && forGood && state == State.WAIT; }
    /** OK while it waits for good: true when it may be asked for again */
    public boolean ok() { if (!needsOk()) return false; away = forGood = false; return true; }
    /** it was heard to its end */
    public boolean over() { if (state != State.PLAYING) return false; state = State.OVER; return true; }
    public void idle() { state = State.IDLE; away = forGood = false; }
    /** the time to answer stands still: a verse waits or sounds, or an adhan is on */
    public boolean busy() { return (away && !forGood) || state == State.WAIT || state == State.PLAYING; }
}
