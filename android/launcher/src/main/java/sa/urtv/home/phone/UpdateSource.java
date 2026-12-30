package sa.urtv.home.phone;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * R-1800: which release one look for an update takes: the home's notice and «تحديث تلفزيوني» ask here, so they never say two things. Each release's number is asked once in a look.
 * The person's switch decides, but for one case (R-1734): the home came by the beta's own link and an app of ours beside it is still behind; then the beta's release brings the rest.
 * No Android in here (tests/UpdateSourceRun.java).
 */
public final class UpdateSource {
    /** a release has no version.txt (a 404: there is no such release); no answer at all is -1 */
    public static final int NONE = 0;

    /** what is asked of GitHub */
    public interface Read {
        /** the build of the release "latest", "beta" or "next": NONE, or -1 without an answer */
        int build(String release);
        /** the optional apps on this TV whose file this release does not hold (UpdateOrder.EXTRAS, RESCUE) */
        Set<String> missing(String release);
    }

    /** the switch's word, or "beta" by the link: what the home speaks of from now on */
    public final String channel;
    /** the release the files come from: "beta" only while its build is the newer one and nobody said «لاحقاً» to it */
    public final String from;
    /** from's build; NONE or -1: not known */
    public final int build;
    /** the official build, the last one known where it did not answer now (NONE: never known) */
    public final int official;
    /** the beta's release is taken for the link's sake, not for the switch's */
    public final boolean linked;
    /** apps that do not keep the link alive: the beta's release has no file for them */
    public final Set<String> out;
    /** no line at this moment: again in half an hour. A beta's release that is not there is no reason for it */
    public final boolean again;

    private UpdateSource(String channel, String from, int build, int official, boolean linked, Set<String> out, boolean again) {
        this.channel = channel; this.from = from; this.build = build; this.official = official; this.linked = linked; this.out = out; this.again = again;
    }

    /** word: the switch itself, never the link; official and gone: as last known (official, out); declined: the beta build that got a «لاحقاً» and is on none of our apps (declined()) */
    public static UpdateSource choose(String word, long home, long saver, long extras, long rescue, int official, Set<String> gone, int declined, Read read) {
        if ("next".equals(word)) { int n = read.build(word); return new UpdateSource(word, word, n, official, false, Collections.emptySet(), n <= 0); }
        int latest = read.build("latest");
        int known = latest > 0 ? latest : Math.max(official, NONE);
        boolean on = "beta".equals(word);
        boolean linked = !on && UpdateRules.byLink(home, saver, extras, rescue, known);
        if (!on && !linked) return new UpdateSource("latest", "latest", latest, known, false, Collections.emptySet(), latest <= 0);
        int beta = read.build("beta");
        Set<String> out = gone;
        if (linked) {   // an app the beta cannot bring up is no reason to stay with the beta, and a beta that is not there brings nothing
            if (beta > 0 && (extras > 0 || rescue > 0)) out = new HashSet<>(read.missing("beta"));
            linked = beta != NONE && alive(home, saver, extras, rescue, known, out);
        }
        if (!on && !linked) return new UpdateSource("latest", "latest", latest, known, false, out, latest <= 0);
        if (linked && beta < 0) return new UpdateSource("beta", "beta", beta, known, true, out, true);   // no answer from the release that has the rest: what was known stays, and nobody is told that all is up to date
        boolean won = UpdateRules.betaOffered(beta, known, declined);
        int build = won ? beta : latest;
        return new UpdateSource("beta", won ? "beta" : "latest", build, known, linked, out, build <= 0);
    }

    /** the link still counts (UpdateRules.byLink) without the apps the beta's release has no file for */
    static boolean alive(long home, long saver, long extras, long rescue, int official, Set<String> out) {
        return UpdateRules.byLink(home, saver, out.contains(UpdateOrder.EXTRAS) ? 0 : extras, out.contains(UpdateOrder.RESCUE) ? 0 : rescue, official);
    }

    /** the build that got a «لاحقاً» (-1: none): over once one of our apps on this TV is of that build or newer, however it came */
    public static int declined(int no, long home, long saver, long extras, long rescue) {
        return no <= Math.max(Math.max(home, saver), Math.max(extras, rescue)) ? -1 : no;
    }
}
