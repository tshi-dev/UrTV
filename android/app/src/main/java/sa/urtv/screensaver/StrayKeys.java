package sa.urtv.screensaver;

/**
 * 4.4 (R-1482): a remote's call key, or the camera or search key held down, ended the app on Android 12 and later. A key that no screen used goes to Android's
 * own last answer (PhoneFallbackEventHandler), which closes the system's windows first, in OUR process, and an app for Android 12 and later may not:
 * SecurityException. So these keys, once nobody used them, end with us (StrayNet). A tap of the search key stays Android's (R-404).
 * KeyEvent's numbers are written out: no Android in here (tests/StrayKeysRun.java). The same file in both apps.
 */
final class StrayKeys {
    private StrayKeys() { }

    /** KeyEvent.KEYCODE_CALL, KEYCODE_CAMERA, KEYCODE_SEARCH; Build.VERSION_CODES.S */
    static final int CALL = 5, CAMERA = 27, SEARCH = 84, ANDROID_12 = 31;

    static boolean on(int sdk) { return sdk >= ANDROID_12; }

    /** a press that nobody used: does it end here? repeat 0 is the press itself, more is a key held down */
    static boolean stop(int sdk, int keyCode, int repeat) {
        return on(sdk) && (keyCode == CALL || keyCode == CAMERA || keyCode == SEARCH && repeat > 0);
    }
}
