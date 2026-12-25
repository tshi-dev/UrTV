package sa.urtv.home;

/**
 * R-715: this start of the home is a light one: the try after a repair, and a while after it (CrashLoop.light). What may have broken the home is left out: no web cards, no
 * photo but a small one that comes with the app (PhotoGround), no scene, no last picture; the clock and the person's apps, as «الوضع البسيط» draws them. Nothing the person chose is written over: the full home comes back by itself.
 */
final class LightStart {
    private LightStart() { }

    private static volatile boolean on;

    static boolean on() { return on; }

    static void set(boolean v) { on = v; }
}
