package sa.urtv.home;

import sa.urtv.home.phone.UpdateRules;

/**
 * R-1735: the build a release holds, from its version.txt. GitHub answers a release file's address with a 302 to its file host, and Net follows none: from 4.3.4 on (17 Nov 2026) the
 * home took that 302 for «no answer», so no TV was ever told of a new version unless somebody opened the update page. One redirect, only to https of githubusercontent.com.
 * No Android in here (tests/UpdateNoticeRun.java).
 */
final class ReleaseBuild {
    private ReleaseBuild() { }

    interface Get { Net.Reply get(String url) throws java.io.IOException; }

    /** -1: no answer, anything but a 200, a redirect to somewhere else, or no number in the file */
    static int at(String base, Get net) {
        try {
            Net.Reply r = net.get(base + "version.txt");
            String to = r.status / 100 == 3 ? r.headers.get("location") : null;
            if (PlayerUpdate.redirectOk(to)) r = net.get(to);
            return r.status == 200 ? UpdateRules.buildOf(r.text()) : -1;
        } catch (java.io.IOException | RuntimeException e) {
            return -1;
        }
    }
}
