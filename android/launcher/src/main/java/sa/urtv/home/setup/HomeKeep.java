package sa.urtv.home.setup;

/**
 * R-560: TVs that keep their own home (optimize/lists/home-keep.txt, SetupLists.HOME_KEEP). On a TCL «Percee TV» OTT box (Android 8.0) the remote
 * stops answering while another app is the default Home and comes back with TCL's home (report rows 765 and 846), so the switch is never made there
 * and UrTV runs from its «تلفزيونك» tile. optimize/install.sh launcher reads the same list with the same rule. No Android in here: tests/HomeKeepRun.java.
 */
final class HomeKeep {
    private HomeKeep() { }

    /** Does this TV (its ro.product.device, SDK and ro.build.id) match an entry «device@sdk@build-id start»? All three must match; a blank value never does. */
    static boolean listed(String[] entries, String device, int sdk, String buildId) {
        if (entries == null || device == null || buildId == null) return false;
        String d = device.trim(), b = buildId.trim();
        if (d.isEmpty() || b.isEmpty() || sdk <= 0) return false;
        for (String e : entries) {
            String[] f = e == null ? new String[0] : e.split("@", -1);
            if (f.length != 3 || f[0].isEmpty() || f[2].isEmpty()) continue;
            if (f[0].equals(d) && f[1].equals(String.valueOf(sdk)) && b.startsWith(f[2])) return true;
        }
        return false;
    }

    /** the one line the setup says on such a TV (and the person sees on the setup screen) */
    static final String LINE = "هذا الجهاز (TCL OTT بأندرويد 8) يفقد الريموت إذا صارت شاشة غير شاشة TCL هي الرئيسية، فتركنا شاشته الرئيسية كما هي. "
        + "تلفزيونك يشتغل من أيقونة «تلفزيونك» في صف التطبيقات، وزر الرجوع يرجّعك لشاشة TCL.";
}
