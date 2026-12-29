package sa.urtv.screensaver;

/**
 * What a key does while «طريقة اللعب» is open (no Android, tests/HowToTest.java goes through it): over the setup page, over a round that is paused, or over the room of a round that is being passed to the
 * phones (`joining`). The panel never ends a pause it did not begin at the pause card: with the room open, OK only closes it, and the round waits on.
 */
final class HowToKeys {
    enum Act { NONE, CLOSE, START, GO_ON, STEP_ON, STEP_BACK, RULES, STEPS, DOWN, UP }

    /** OK under the moving part: from the setup page the round starts, from the pause card it goes on, from anywhere else the panel closes */
    static Act ok(boolean setup, boolean joining, boolean paused, boolean nobody) { return setup ? Act.START : paused && !joining && !nobody ? Act.GO_ON : Act.CLOSE; }

    /** `moving`: the three steps are on the screen; else the rules, which came from the steps when `under`; `top`: nothing more above in them */
    static Act key(boolean moving, boolean under, boolean top, boolean back, boolean ok, int dx, int dy, Act play) {
        if (moving) return back ? Act.CLOSE : ok ? play : dx > 0 ? Act.STEP_ON : dx < 0 ? Act.STEP_BACK : dy > 0 ? Act.RULES : Act.NONE;
        if (under && (back || dy < 0 && top)) return Act.STEPS;
        return back ? Act.CLOSE : dy > 0 ? Act.DOWN : dy < 0 ? Act.UP : Act.NONE;
    }
}
