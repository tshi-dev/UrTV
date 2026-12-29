package sa.urtv.home;

/** R-1482: which unused keys end with us. Run by tests/stray_keys_test.py */
public final class StrayKeysRun {
    static int bad;
    static void is(String what, boolean got, boolean want) { if (got != want) bad++; System.out.println((got == want ? "PASS " : "FAIL ") + what); }
    public static void main(String[] a) {
        for (int sdk : new int[] {31, 32, 33, 34, 35}) {
            is("Android " + sdk + ": the call key", StrayKeys.stop(sdk, 5, 0), true);
            is("Android " + sdk + ": the call key held", StrayKeys.stop(sdk, 5, 3), true);
            is("Android " + sdk + ": the camera key held", StrayKeys.stop(sdk, 27, 1), true);
            is("Android " + sdk + ": the search key held", StrayKeys.stop(sdk, 84, 1), true);
            is("Android " + sdk + ": a tap of the search key stays Android's", StrayKeys.stop(sdk, 84, 0), false);
        }
        boolean old = false, other = false;
        for (int k = 0; k < 400; k++) for (int r = 0; r < 3; r++) {
            for (int sdk = 21; sdk < 31; sdk++) old |= StrayKeys.stop(sdk, k, r);
            if (k != 5 && k != 27 && k != 84) other |= StrayKeys.stop(34, k, r);
        }
        is("before Android 12 every key goes on as it did", old, false);
        is("no other key is touched (volume, media, Home, Back, voice)", other, false);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " failed");
    }
}
