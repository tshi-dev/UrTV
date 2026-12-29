package sa.urtv.screensaver;

import java.io.IOException;

/**
 * 4.3.3 Where the apps' data files live: the data repository tshi-dev/urtv-data first, then the old data branch of this repository
 * (docs/DATA-HOST.md). One map, the same in the screensaver (this file), the launcher (sa.urtv.home.DataHost) and the page (DATA_MAP,
 * src/template.html). A caller still names the old address (CI's branches keep running for the apps already on TVs); get() asks the new
 * address first and the old one when the new answers anything but 200 or cannot be reached, so a file not moved yet costs one 404.
 * 4.4 the last door: https://data.urtv.tv, a copy of urtv-data a few hours old at another company, asked only when GitHub itself failed at every address
 * (no connection, a timeout, 403, 429, 5xx, or something else than JSON where JSON is). A 404 is an answer: the copy is not asked.
 */
final class DataHost {
    private DataHost() {}

    static final String OLD = "https://raw.githubusercontent.com/tshi-dev/UrTV/";
    static final String NEW = "https://raw.githubusercontent.com/tshi-dev/urtv-data/data/";
    static final String DOOR = "https://data.urtv.tv/";
    /** the header of a reply that came from DOOR: it may be hours older than what the TV holds */
    static final String FROM_DOOR = "x-urtv-door";
    /** {the old branch and folder, the folder in urtv-data}: the first that matches wins (the quiz before the other games) */
    static final String[][] MAP = {
        {"data-leagues/leagues/", "football/leagues/"},
        {"data-catalogue/catalogue/", "football/catalogue/"},
        {"data-archive/", "football/archive/"},
        {"data-games/quiz/", "games/quiz/"},
        {"data-games/games/", "games/"},
        {"data-markets/markets/", "markets/"},
        {"data-stations/stations/", "stations/"},
    };

    /** the addresses to try for `url`, in order: the new one first when the map knows it, then `url` itself */
    static String[] urls(String url) { return urls(OLD, NEW, url); }

    static String[] urls(String old, String now, String url) {
        if (url.startsWith(old)) {
            String rest = url.substring(old.length());
            for (String[] m : MAP) if (rest.startsWith(m[0])) return new String[] {now + m[1] + rest.substring(m[0].length()), url};
        }
        return new String[] {url};
    }

    /** where the copy of `url` is: urtv-data's folders are DOOR's; null for an address that is not of urtv-data */
    static String door(String old, String now, String door, String url) {
        String first = urls(old, now, url)[0];
        return door != null && first.startsWith(now) ? door + first.substring(now.length()) : null;
    }

    static boolean fromDoor(Net.Reply r) { return r.headers.containsKey(FROM_DOOR); }

    /**
     * The one rule for a caller that saves: true when `r` came from DOOR and must not go over `kept` (no file: false). By the "updated" of both; when that cannot
     * tell (one has none, or the same day without an hour, as in the files edited by hand) the kept one stays while it is under a day old.
     */
    static boolean stale(Net.Reply r, java.io.File kept) {
        if (!fromDoor(r) || !kept.isFile()) return false;
        String held = null;
        try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(kept, "r")) {
            byte[] b = new byte[(int) Math.min(in.length(), 4 << 20)];
            in.readFully(b);
            held = new String(b, "UTF-8");
        } catch (IOException ignored) { }   // cannot be read: only its age counts
        String a = updated(r.text()), b = updated(held);
        if (a != null && b != null && (!a.equals(b) || a.indexOf('T') > 0)) return a.compareTo(b) < 0;
        return Math.abs(System.currentTimeMillis() - kept.lastModified()) < 24 * 3600_000L;
    }

    private static final java.util.regex.Pattern UPDATED = java.util.regex.Pattern.compile("\"updated\"\\s*:\\s*\"([0-9T:+.Z-]{10,40})\"");

    private static String updated(String json) {
        java.util.regex.Matcher m = json == null ? null : UPDATED.matcher(json);
        return m != null && m.find() ? m.group(1) : null;
    }

    /** an answer that says GitHub itself failed, not that the file is missing */
    private static boolean failed(int status) { return status == 403 || status == 429 || status >= 500; }

    /** the body of a .json address begins and ends as JSON does: a sign-in page or an error page with a 200 does not */
    static boolean json(byte[] b) {
        int i = 0, j = b.length - 1;
        while (i <= j && b[i] <= ' ' && b[i] >= 0) i++;
        while (j > i && b[j] <= ' ' && b[j] >= 0) j--;
        return i < j && (b[i] == '{' && b[j] == '}' || b[i] == '[' && b[j] == ']');
    }

    /** one request to an address, within ms */
    private interface Ask { Net.Reply ask(String url, int ms) throws IOException; }

    private static Net.Reply checked(Ask how, String url, int ms) throws IOException {
        Net.Reply r = how.ask(url, ms);
        if (r.status == 200 && url.endsWith(".json") && !json(r.body)) throw new IOException("not json");
        return r;
    }

    /**
     * Each address of urls(url) in turn, the deadline shared: the first 200, else the last answer (or its IOException). DOOR comes after them, only when each
     * of them failed; it gets what is left, at least 2 s and at least a quarter of the deadline, and only its 200 counts.
     */
    private static Net.Reply first(String old, String now, String door, String url, int deadlineMs, Ask how) throws IOException {
        long end = System.nanoTime() + deadlineMs * 1_000_000L;
        String[] v = urls(old, now, url);
        Net.Reply last = null;
        IOException err = null;
        boolean down = true;
        for (int i = 0; i < v.length; i++) {
            int left = (int) ((end - System.nanoTime()) / 1_000_000L);
            if (i > 0 && left < 1000) left = 1000;   // the old address always gets its chance, at least a second
            try {
                Net.Reply r = checked(how, v[i], left);
                if (r.status == 200) return r;
                last = r;
                down &= failed(r.status);
            } catch (IOException e) {
                err = e;
            }
        }
        String copy = down ? door(old, now, door, url) : null;
        if (copy != null) {
            int left = (int) ((end - System.nanoTime()) / 1_000_000L);
            try {
                Net.Reply r = checked(how, copy, Math.max(left, Math.max(2000, deadlineMs / 4)));
                if (r.status == 200) { r.headers.put(FROM_DOOR, "1"); return r; }
            } catch (IOException ignored) { }   // what GitHub said is what the caller hears
        }
        if (last != null) return last;
        throw err != null ? err : new IOException("no address");
    }

    /** Net.get of each address of urls(url) in turn, then DOOR: first() */
    static Net.Reply get(String url, int readMs, int deadlineMs, int maxBytes) throws IOException {
        return getWith(OLD, NEW, DOOR, url, readMs, deadlineMs, maxBytes);
    }

    /** get() with the two hosts given and no copy (the test's local server) */
    static Net.Reply getWith(String old, String now, String url, int readMs, int deadlineMs, int maxBytes) throws IOException {
        return getWith(old, now, null, url, readMs, deadlineMs, maxBytes);
    }

    static Net.Reply getWith(String old, String now, String door, String url, int readMs, int deadlineMs, int maxBytes) throws IOException {
        return first(old, now, door, url, deadlineMs, (u, ms) -> Net.get(u, null, readMs, ms, maxBytes));
    }

    /**
     * get() through Net.cached (a kept copy with its ETag: an unchanged file is answered from the copy, which counts as 200). The copy is kept per address, so a
     * file that moves from the old branch to urtv-data costs one fresh download.
     */
    static Net.Reply cached(java.io.File dir, String url, int readMs, int deadlineMs, int maxBytes, long freshMs, boolean backOff) throws IOException {
        return first(OLD, NEW, DOOR, url, deadlineMs, (u, ms) -> Net.cached(dir, u, readMs, ms, maxBytes, freshMs, backOff));
    }
}
