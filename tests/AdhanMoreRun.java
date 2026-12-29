package sa.urtv.home.tilawah;

/** For tests/adhan_more_test.py: what plays when a recording fails, which voices are kept, a file for one prayer. One line per case, «name<TAB>ok|bad». */
public final class AdhanMoreRun {
    static void out(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "bad")); }
    static String arr(int[] a) { StringBuilder b = new StringBuilder(); for (int x : a) b.append(b.length() == 0 ? "" : ",").append(x); return b.toString(); }

    public static void main(String[] a) {
        // afterFail(own, fromCache, tried again from the network, stood in already, online)
        out("the own recording cannot play: the chosen muezzin", AdhanKeep.afterFail(true, true, false, false, false) == AdhanKeep.MUEZZIN
                && AdhanKeep.afterFail(true, true, false, false, true) == AdhanKeep.MUEZZIN);
        out("a damaged kept copy, with a network: from the network, once", AdhanKeep.afterFail(false, true, false, false, true) == AdhanKeep.STREAM
                && AdhanKeep.afterFail(false, true, true, false, true) == AdhanKeep.STAND);
        out("a damaged kept copy, no network: another saved voice", AdhanKeep.afterFail(false, true, false, false, false) == AdhanKeep.STAND);
        out("the stream failed: another saved voice, as before", AdhanKeep.afterFail(false, false, false, false, true) == AdhanKeep.STAND);
        out("the voice that stood in fails too: said as missed, no loop", AdhanKeep.afterFail(false, true, false, true, true) == AdhanKeep.MISSED);
        out("the muezzin for the own recording: Fajr's at Fajr, never a Fajr one at another prayer", AdhanKeep.insteadOfOwn(0, 3, 10) == 10 && AdhanKeep.insteadOfOwn(2, 3, 10) == 3 && AdhanKeep.insteadOfOwn(5, 3, 10) == 3);

        out("a muezzin of one prayer is kept too", arr(AdhanKeep.withEach(AdhanKeep.wanted(3, 10, 21), new String[] {"", "v7", "silent", "v3", "v15"}, 21)).equals("3,10,7,15"));
        out("nothing chosen for a prayer: the two of before", arr(AdhanKeep.withEach(AdhanKeep.wanted(3, 10, 21), new String[] {"", "", "", "", ""}, 21)).equals("3,10"));
        out("a word that is no muezzin is left out", arr(AdhanKeep.withEach(AdhanKeep.wanted(3, 10, 21), new String[] {"v99", "own", null, "f4", "vx"}, 21)).equals("3,10"));

        int general = 3;
        out("a file for one prayer while it is there", PrayerSound.valid("f12") && PrayerSound.voice("f12", 4, general, false, false, true, false) == Prefs.FILE + 12);
        out("the file is gone: the general muezzin, never silence", PrayerSound.voice("f12", 4, general, true, true, false, false) == general);
        out("a file word that is not ours is the general adhan", !PrayerSound.valid("f") && !PrayerSound.valid("f0") && !PrayerSound.valid("f1234567") && !PrayerSound.valid("f1x")
                && PrayerSound.voice("f0", 4, general, true, true, true, false) == general);
        out("the file's number", PrayerSound.fileId("f12") == 12 && PrayerSound.fileId("v12") == -1 && PrayerSound.fileId(null) == -1);
        out("the other choices as before", PrayerSound.voice("silent", 2, general, true, true, true, false) == PrayerSound.SILENT && PrayerSound.voice("silent", 2, general, true, true, true, true) == general
                && PrayerSound.voice("own", 2, general, true, true, false, false) == Prefs.OWN);
    }
}
