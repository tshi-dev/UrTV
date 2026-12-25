package sa.urtv.screensaver;

import java.io.IOException;
import java.util.Collections;

/** One clip of «من القارئ؟» over the network: a range of a public mp3 and nothing else (no Android, tests/ReciterTest.java against a small server). Sends what every GET of the app sends, and which bytes. */
final class ReciterFetch {
    private ReciterFetch() {}

    /** a verse's bytes: 206 and the very file the table was made from, else null; a server without ranges sends the whole surah, which is stopped at the first look (never read) */
    static byte[] get(String server, String name, long from, long to, long size) throws IOException {
        Net.Reply r;
        try { r = Net.get(server + name, Collections.singletonMap("Range", "bytes=" + from + "-" + to), 15000, 40000, (int) (to - from + 1)); }
        catch (IOException e) { if ("too big".equals(e.getMessage())) return null; throw e; }
        if (r.status >= 500 || r.status == 429 || r.status == 408) throw new IOException("busy " + r.status);
        return r.status == 206 && ("bytes " + from + "-" + to + "/" + size).equals(r.headers.get("content-range")) ? r.body : null;
    }
}
