package sa.urtv.home;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.4 «كنبة»: where the clock stands in each scene, decided once, in the app's own scenes/couch-clock.tsv, and proven on the PC for every minute of the day in
 * both kinds of digits (tests/couch_clock_test.py): nothing is weighed on the TV. One line a scene: pack, id, the photo file's size in bytes (another photo
 * under the same name is not the one that was checked: the clock in front of it), the digits' top (px of 1080), and the scenery's cut-out (a file beside the
 * table and its box "x,y,w,h" in px of 1920 x 1080), or "-" when no scenery reaches the digits there. No Android in here.
 */
final class CouchDepth {
    final int top;
    final String cut;    // the cut-out's file; null: none
    final int[] at;      // its box
    final int tint;      // the scene's own dark for the shades and the glass; -1: from its colours (CouchPlan.tint)
    private final long bytes;

    private CouchDepth(long bytes, int top, String cut, int[] at, int tint) { this.tint = tint; this.bytes = bytes; this.top = top; this.cut = cut; this.at = at; }

    /** the clock in front of the picture, at its usual height: a photo of the person's own, a scene the table does not know */
    static final CouchDepth FRONT = new CouchDepth(0, CouchPlan.CLOCK_TOP, null, null, -1);

    /** this scene's own dark, the clock in front of it at its usual height */
    CouchDepth front() { return cut == null && top == CouchPlan.CLOCK_TOP ? this : new CouchDepth(bytes, CouchPlan.CLOCK_TOP, null, null, tint); }

    /** R-1561: the clock in its letters' own shape stands in front of the picture, whole, its foot over the scenery's top as far as the words above it let it (RoomPlan.clockTop) */
    CouchDepth natural() { return new CouchDepth(bytes, CouchPlan.naturalTop(at == null ? 1080 : at[1]), null, null, tint); }

    static Map<String, CouchDepth> parse(String tsv) {
        Map<String, CouchDepth> m = new HashMap<>();
        if (tsv == null) return m;
        for (String line : tsv.split("\n")) {
            if (line.startsWith("#") || line.trim().isEmpty()) continue;
            String[] f = line.trim().split("\t");
            if (f.length < 6) continue;
            try {
                int[] at = null;
                if (!"-".equals(f[4])) {
                    String[] b = f[5].split(",");
                    at = new int[] {Integer.parseInt(b[0]), Integer.parseInt(b[1]), Integer.parseInt(b[2]), Integer.parseInt(b[3])};
                }
                m.put(f[0] + "/" + f[1], new CouchDepth(Long.parseLong(f[2]), Integer.parseInt(f[3]), at == null ? null : f[4], at, f.length > 6 && !"-".equals(f[6]) ? Integer.parseInt(f[6], 16) : -1));
            } catch (RuntimeException e) {
                // left out: the clock in front
            }
        }
        return m;
    }

    /** the scene's line, when the photo is the one that was checked */
    static CouchDepth of(Map<String, CouchDepth> table, ScenePlan.Scene s, long photoBytes) {
        CouchDepth d = table.get(s.pack + "/" + s.id);
        return d == null || d.bytes != photoBytes ? FRONT : d;
    }
}
