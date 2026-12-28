package sa.urtv.home;

/**
 * How many minutes after the adhan each of the five prayers has its iqama, as this home's mosque does it. AdhanBarText.IQAMA until the person says otherwise («الإقامة»
 * on the TV, or an accepted phone). One truth in this process: the bar, the control centre and the iqama's alarm read it here; the screensaver's page asks the provider.
 * No Android in it (tests/AdhanPhoneRun.java runs it).
 */
public final class IqamaMinutes {
    private IqamaMinutes() { }

    public static final int MIN = 1, MAX = 60, COUNT = 5;

    /** Fajr, Dhuhr, Asr, Maghrib, Isha as they are before anybody changes them */
    public static int[] usual() { return AdhanBarText.IQAMA.clone(); }

    /** the five of "25,20,20,10,20"; null for anything else (a wrong text never moves an iqama) */
    public static int[] parse(String csv) {
        if (csv == null) return null;
        String[] p = csv.split(",", -1);
        if (p.length != COUNT) return null;
        int[] out = new int[COUNT];
        for (int i = 0; i < COUNT; i++) {
            if (!p[i].matches("[0-9]{1,2}")) return null;
            out[i] = Integer.parseInt(p[i]);
            if (out[i] < MIN || out[i] > MAX) return null;
        }
        return out;
    }

    public static String text(int[] v) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < COUNT; i++) b.append(i == 0 ? "" : ",").append(v[i]);
        return b.toString();
    }

    /** one prayer moved by a step, inside MIN..MAX */
    public static int[] step(int[] v, int prayer, int by) {
        int[] out = v.clone();
        out[prayer] = Math.max(MIN, Math.min(MAX, out[prayer] + by));
        return out;
    }

    /** what the bar and the control centre count with from now on (null: the usual ones) */
    public static void cache(int[] v) { AdhanBarText.iqama = v == null ? AdhanBarText.IQAMA : v.clone(); }
}
