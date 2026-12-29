package sa.urtv.home.setup;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 4.4 (step 100): the safe page's «افتح الشاشة الأصلية» where an earlier setup turned the stock home off: that one package (a known stock home, never the setup
 * wizard) is turned back on, then the TV is asked which packages are off. R-1444: the same where it was removed for the user (a computer's «pm uninstall --user 0», which people advise): it is
 * still in the system image, so Android itself puts it back. Never the other way round: nothing of ours removes a stock home. No Android in here (tests/SafeStockRun.java and
 * tests/NoStockRun.java on SetupEngineRun's fake TV).
 */
final class StockEnable {
    private StockEnable() { }

    static final String WRAITH = "com.google.android.tungsten.setupwraith";

    /** {@code known}: the known stock homes (StockHome.known(), passed in: this file stays free of the home package for the pure tests) */
    static boolean run(SetupEngine.Shell sh, String pkg, String[] known) throws IOException {
        if (pkg == null || pkg.equals(WRAITH) || known == null || !Arrays.asList(known).contains(pkg)) return false;
        Set<String> here = list(sh, "pm list packages");
        if (here != null && !here.contains(pkg)) {   // removed for the user, or never on this TV: only what stands in the system image can come back
            Set<String> image = list(sh, "pm list packages -s -u");
            if (image == null || !image.contains(pkg)) return false;
            sh.run("cmd package install-existing --user 0 " + pkg);
            here = list(sh, "pm list packages");
            if (here == null || !here.contains(pkg)) return false;
        }
        sh.run("pm enable " + pkg);
        Set<String> off = list(sh, "pm list packages -d");
        return off != null && !off.contains(pkg);
    }

    /** the known stock home that was removed for the user and is still in the system image: {@code was} (the one this TV had) first, else in the list's order; null: none, or the TV did not say */
    static String removed(SetupEngine.Shell sh, String[] known, String was) throws IOException {
        Set<String> here = list(sh, "pm list packages"), image = here == null ? null : list(sh, "pm list packages -s -u");
        if (image == null) return null;
        image.removeAll(here);
        image.remove(WRAITH);
        if (Arrays.asList(known).contains(was) && image.contains(was)) return was;
        for (String k : known) if (image.contains(k)) return k;
        return null;
    }

    /** null: the TV did not say (no end marker) */
    private static Set<String> list(SetupEngine.Shell sh, String command) throws IOException {
        String o = sh.run(command + "; echo END_OF_LIST").output;
        if (o == null || !o.contains("END_OF_LIST")) return null;
        Set<String> s = new LinkedHashSet<>();
        for (String l : o.replace("\r", "").split("\n")) if (l.startsWith("package:")) s.add(l.substring(8).trim());
        return s;
    }
}
