package sa.urtv.screensaver;

import java.util.HashMap;
import java.util.Map;

/** For tests/perf_settings_test.py: Prefs.lookChanged and lookChangedOnce on the app's own TellOnce; the signals to the home counted. */
public final class PerfTellRun {
    static final TellOnce LOOK_TOLD = new TellOnce();
    static final Map<String, Object> sp = new HashMap<>();
    static int told;
    static void lookChanged() { Map<String, Object> now = new HashMap<>(sp); told++; LOOK_TOLD.told(now); }
    static void lookChangedOnce() { if (LOOK_TOLD.due(new HashMap<>(sp))) lookChanged(); }
    static void say(String k) { System.out.println(k + "=" + told); told = 0; }
    public static void main(String[] a) {
        sp.put("look", "glass"); sp.put("teams", "x"); sp.put("on", true);
        lookChangedOnce(); say("first-close");
        for (int i = 0; i < 9; i++) lookChangedOnce();
        say("nine-more");
        sp.put("teams", "x,y"); lookChangedOnce(); say("a-club-added");
        sp.put("look", "couch"); lookChanged(); lookChangedOnce(); say("a-look-told-by-its-row");
        sp.remove("on"); lookChangedOnce(); say("one-taken-away");
        sp.put("look", "glass"); lookChangedOnce(); say("put-back");
        lookChangedOnce(); say("closed-again");
    }
}
