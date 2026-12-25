package sa.urtv.screensaver;

/**
 * 4.4 (R-474, the launcher research): Google TV ignores an idle delay under 6 minutes (360000 ms in screen_off_timeout): the screensaver never
 * starts. On a Google TV build (its home, launcherx, is on the TV: Prefs.googleTv) every way to set the delay is held to 6 minutes at least:
 * «بدء شاشة التوقف بعد» shows the shorter ones as unavailable with LINE and offers 6; saver.sh idle, the phone page and the boot's put-back are
 * raised to 6. Every other TV is as before. Plain Java (tests/IdleFloorRun.java).
 */
final class IdleFloor {
    private IdleFloor() { }

    static final int GTV_MIN = 6;
    static final String LINE = "أقل وقت في هالتلفزيون ٦ دقايق";

    /** the minutes offered: the usual ones, and 6 on a Google TV (the shorter ones stay in the list, unavailable) */
    static String[] offered(String[] base, boolean gtv) {
        if (!gtv) return base;
        java.util.List<String> v = new java.util.ArrayList<>();
        boolean six = false;
        for (String m : base) {
            if (!six && Integer.parseInt(m) > GTV_MIN) { v.add(String.valueOf(GTV_MIN)); six = true; }
            if (Integer.parseInt(m) == GTV_MIN) six = true;
            v.add(m);
        }
        if (!six) v.add(String.valueOf(GTV_MIN));
        return v.toArray(new String[0]);
    }

    /** a choice this TV cannot keep (under 6 on a Google TV) */
    static boolean unavailable(String minutes, boolean gtv) {
        try { return gtv && Integer.parseInt(minutes) < GTV_MIN; } catch (NumberFormatException e) { return false; }
    }

    /** the minutes written: never under 6 on a Google TV */
    static String clamp(String minutes, boolean gtv) { return unavailable(minutes, gtv) ? String.valueOf(GTV_MIN) : minutes; }
}
