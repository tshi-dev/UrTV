package sa.urtv.screensaver;

/** For tests/iftar_test.py: IftarSetting.java, the four settings and the words the pages and the home are told. */
public final class IftarSettingRun {
    private static void same(String name, Object got, Object want) { boolean ok = want == null ? got == null : want.equals(got); System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + got)); }

    public static void main(String[] args) {
        same("nothing chosen yet, with a city: off, not a word", IftarSetting.fragment(true, IftarSetting.LEAD, false, 0, ""), "");
        same("fifteen minutes and the cannon", IftarSetting.fragment(true, 15, true, 0, ""), "&iftar=15&cannon=1");
        same("no city chosen: not a word, so no screen and no cannon", IftarSetting.fragment(false, 15, true, 30, "20:15"), "");
        same("all off: not a word", IftarSetting.fragment(true, 0, false, 0, ""), "");
        same("the cannon alone, and the mosque's time", IftarSetting.fragment(true, 0, true, 0, "20:15"), "&cannon=1&taraweeh=20:15");
        same("before the imsak too", IftarSetting.fragment(true, 5, false, 45, ""), "&iftar=5&suhoor=45");
        same("a kept time that is broken is not told", IftarSetting.fragment(true, 15, false, 0, "8pm&x=1"), "&iftar=15");
        same("a kept number that is not offered is the default", IftarSetting.kept(600, IftarSetting.LEADS, IftarSetting.LEAD), 0);
        same("off is kept as off", IftarSetting.kept(0, IftarSetting.LEADS, IftarSetting.LEAD), 0);
        same("the words: off", IftarSetting.number("off", IftarSetting.LEADS), 0);
        same("the words: 20", IftarSetting.number("20", IftarSetting.LEADS), 20);
        same("the words: 0 is said off", IftarSetting.number("0", IftarSetting.LEADS), -1);
        same("the words: 7 is not offered", IftarSetting.number("7", IftarSetting.LEADS), -1);
        same("isha: after Isha", IftarSetting.taraweeh("isha"), "");
        same("a time", IftarSetting.taraweeh("20:15"), "20:15");
        same("not a time", IftarSetting.taraweeh("25:00"), null);
        same("no words at all is no mistake", IftarSetting.wrong(null, null, null, null), null);
        same("four good words", IftarSetting.wrong("off", "on", "30", "isha"), null);
        for (String[] w : new String[][] {{"600", null, null, null}, {null, "loud", null, null}, {null, null, "20", null}, {null, null, null, "late"}})
            same("a wrong word is said with the choices: " + (w[0] != null ? "iftar" : w[1] != null ? "cannon" : w[2] != null ? "suhoor" : "taraweeh"), String.valueOf(IftarSetting.wrong(w[0], w[1], w[2], w[3])).startsWith("error: "), true);
    }
}
