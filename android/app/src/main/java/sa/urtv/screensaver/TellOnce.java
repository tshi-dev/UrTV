package sa.urtv.screensaver;

import java.util.Map;
import java.util.TreeMap;

/**
 * 4.4 speed 9: whether the home was already told of the settings as they are now (Prefs.lookChanged). Leaving the settings told it every time, and it read
 * everything again; now only when a setting differs from the last time it was told. Nothing told yet in this process: tell. No Android: tests/PerfTellRun.java.
 */
final class TellOnce {
    private String told;

    /** the whole of the settings, in one order */
    private static String of(Map<String, ?> all) { return new TreeMap<String, Object>(all).toString(); }

    synchronized boolean due(Map<String, ?> now) { return !of(now).equals(told); }

    synchronized void told(Map<String, ?> now) { told = of(now); }
}
