package sa.urtv.screensaver.games.reciter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The verses of «من القارئ؟» (docs/GAMES-QURAN.md; no Android, tests/ReciterTest.java): a small table made once at development, and the arithmetic that takes one whole verse out of a surah's mp3.
 * The table (assets/quran/reciter-clips.txt) holds numbers only, no sound:
 *   v1
 *   r &lt;reciter id&gt; &lt;1 = one of the best known&gt;
 *   f &lt;surah&gt; &lt;the file's bytes&gt; &lt;the first frame's place&gt; &lt;kbps&gt; &lt;Hz&gt; &lt;ayah&gt;:&lt;start&gt;:&lt;length&gt; ...     (base 36 after the surah but for kbps and Hz; times in hundredths of a second)
 * The files are constant bit rate, so a time is a place: the TV asks for the verse's own bytes, never for the surah, and keeps whole mp3 frames of what comes.
 */
public final class ReciterClips {
    private ReciterClips() {}
    public static final int MIN = 1000, SECONDS_MIN = 7, SECONDS_MAX = 18;
    /** no clip is bigger than this: what is read from the network stops here, whatever the server sends */
    public static final int CLIP_CAP = 700_000;

    public static final class Clip {
        public final String reciter, id; public final int surah, ayah, startMs, endMs, kbps, hz; public final long file, first; public final boolean known;
        public Clip(String reciter, boolean known, int surah, int ayah, int startMs, int endMs, long file, long first, int kbps, int hz) {
            this.reciter = reciter; this.known = known; this.surah = surah; this.ayah = ayah; this.startMs = startMs; this.endMs = endMs; this.file = file; this.first = first; this.kbps = kbps; this.hz = hz;
            id = reciter + "-" + surah + "-" + ayah;
        }
        /** the first and the last byte to ask for: the verse, and one frame more so that its last frame is whole */
        public long from() { return Math.min(file - 1, first + startMs * (long) kbps / 8); }
        public long to() { return Math.min(file - 1, first + endMs * (long) kbps / 8 + frame()); }
        public int bytes() { return (int) (to() - from() + 1); }
        int frame() { return (hz >= 32000 ? 144 : 72) * kbps * 1000 / hz + 1; }
        /** the surah's file under the reciter's folder */
        public String name() { return (surah < 10 ? "00" : surah < 100 ? "0" : "") + surah + ".mp3"; }
    }

    /** the table; null when it cannot be read (the game then says «قريبًا»). A line that is not right is left out, not the table. */
    public static List<Clip> parse(String text) {
        List<Clip> out = new ArrayList<>(); Set<String> ids = new HashSet<>();
        if (text == null || !text.startsWith("v1\n")) return null;
        String reciter = null; boolean known = false;
        for (String line : text.split("\n")) {
            String[] w = line.split(" ");
            if (w[0].equals("r")) { reciter = w.length == 3 && w[1].matches("[a-z0-9]{2,20}") ? w[1] : null; known = w.length == 3 && w[2].equals("1"); continue; }
            if (!w[0].equals("f") || reciter == null || w.length < 7) continue;
            try {
                int surah = Integer.parseInt(w[1]), kbps = Integer.parseInt(w[4]), hz = Integer.parseInt(w[5]); long size = Long.parseLong(w[2], 36), first = Long.parseLong(w[3], 36);
                if (surah < 1 || surah > 114 || kbps < 8 || kbps > 320 || hz < 8000 || hz > 48000 || first < 0 || size < 4000) continue;
                for (int i = 6; i < w.length; i++) {
                    String[] t = w[i].split(":"); if (t.length != 3) continue;
                    int ayah = Integer.parseInt(t[0], 36), start = Integer.parseInt(t[1], 36) * 10, len = Integer.parseInt(t[2], 36) * 10;
                    Clip c = new Clip(reciter, known, surah, ayah, start, start + len, size, first, kbps, hz);
                    if (ayah < 1 || ayah > 286 || start < 0 || len < SECONDS_MIN * 1000 || len > SECONDS_MAX * 1000 || first + (start + len) * (long) kbps / 8 > size || c.bytes() > CLIP_CAP || !ids.add(c.id)) continue;
                    out.add(c);
                }
            } catch (NumberFormatException e) { /* this line only */ }
        }
        return out.isEmpty() ? null : out;
    }
    public static Map<String, Clip> byId(List<Clip> all) { Map<String, Clip> m = new HashMap<>(); for (Clip c : all) m.put(c.id, c); return m; }

    // ---------------------------------------------------------------- the mp3 (layer 3) frames

    private static final int[] KBPS1 = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320}, KBPS2 = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[][] HZ = {{11025, 12000, 8000}, null, {22050, 24000, 16000}, {44100, 48000, 32000}};
    /** the length of the frame that begins at `i`, 0 when there is none or it is not of this file's rate */
    static int frameAt(byte[] b, int i, int kbps, int hz) {
        if (i < 0 || i + 4 > b.length || (b[i] & 255) != 255 || (b[i + 1] & 0xE0) != 0xE0) return 0;
        int v = b[i + 1] >> 3 & 3, layer = b[i + 1] >> 1 & 3, r = b[i + 2] >> 4 & 15, h = b[i + 2] >> 2 & 3;
        if (v == 1 || layer != 1 || r == 0 || r == 15 || h == 3) return 0;
        int k = (v == 3 ? KBPS1 : KBPS2)[r], f = HZ[v][h];
        if (k != kbps || f != hz) return 0;
        return (v == 3 ? 144 : 72) * k * 1000 / f + (b[i + 2] >> 1 & 1);
    }
    /** the whole frames inside what came: from the first one to the last complete one. Null when it is not the constant-rate mp3 the table knows (another file stands there now, a page, a variable rate). */
    public static byte[] frames(byte[] b, int kbps, int hz) {
        if (b == null) return null;
        int at = -1;
        for (int i = 0; i + 4 <= b.length && i < 6000; i++) {   // three in a row: the same bits can stand inside the sound by chance
            int n = frameAt(b, i, kbps, hz), m = n == 0 ? 0 : frameAt(b, i + n, kbps, hz);
            if (m > 0 && frameAt(b, i + n + m, kbps, hz) > 0) { at = i; break; }
        }
        if (at < 0) return null;
        int end = at, n;
        while ((n = frameAt(b, end, kbps, hz)) > 0 && end + n <= b.length) end += n;
        if (b.length - end > 2 * n(kbps, hz)) return null;   // the frames stop in the middle: not what the table knows
        return java.util.Arrays.copyOfRange(b, at, end);
    }
    private static int n(int kbps, int hz) { return (hz >= 32000 ? 144 : 72) * kbps * 1000 / hz + 1; }
    /** how long these frames sound, in milliseconds */
    public static int millis(byte[] frames, int kbps) { return (int) (frames.length * 8L / kbps); }
}
