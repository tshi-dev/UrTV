package sa.urtv.home;

/** For tests/HomeTrialRun.java, which lives in the setup's package: the add-on's rule for its key filter at this moment. */
public final class KeyFilterProbe {
    public static boolean now(boolean awake, boolean pointer, boolean firmwareKeys) { return KeyFilterRule.now(awake, pointer, firmwareKeys); }
}
