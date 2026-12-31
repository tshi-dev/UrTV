package sa.urtv.home;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 4.3.3 A small hand-edited file of tshi-dev/urtv-data (docs/SCHEMAS.md there: content/), kept in this app's files: read from the kept copy
 * at once (never the network on the caller's thread), and fetched again in the background at most once in {@code maxAgeMs}. Only a parsed
 * object with "v": 1 replaces the kept copy, so a bad answer leaves the last good one. No file, no network: null, and the app is as before.
 * The same as the screensaver's sa.urtv.screensaver.ContentFile.
 */
final class ContentFile {
    private ContentFile() { }

    static final int MAX_BYTES = 64 * 1024;
    private static final Set<String> fetching = Collections.synchronizedSet(new HashSet<String>());
    /** R-1704: a file that did not come is not asked for again before this (a missing one was asked for every minute, all day, by every TV) */
    static final long AGAIN_MS = 20 * 60_000L;
    private static final java.util.Map<String, Long> failed = new java.util.concurrent.ConcurrentHashMap<>();   // name -> the try's elapsedRealtime

    static boolean tooSoon(Long failedAt, long now) { return failedAt != null && now - failedAt < AGAIN_MS; }

    static File kept(Context c, String name) { return new File(new File(c.getFilesDir(), "content"), name); }

    /** the kept copy, parsed (MiniJson), when it is an object with "v": 1; else null */
    /** 4.4 (QA-10, R1): a kept copy per file, parsed again only when the file's time or size changed; read off the UI thread (Kept.load) */
    static final class Kept {
        private final String name;
        private final int max;
        private volatile Object value;
        private long at = -1, size = -1;
        Kept(String name) { this(name, MAX_BYTES); }
        Kept(String name, int max) { this.name = name; this.max = max; }

        /** what the last load found (null: nothing yet, or no valid file); never touches the disk */
        Object value() { return value; }

        /** off the UI thread: the file again when its time or size moved */
        synchronized void load(Context c) {
            File f = kept(c, name);
            long t = f.isFile() ? f.lastModified() : 0, n = f.isFile() ? f.length() : 0;
            if (t == at && n == size) return;
            value = t == 0 ? null : read(c, name, max);
            at = t;
            size = n;
        }
    }

    static Object read(Context c, String name) { return read(c, name, MAX_BYTES); }

    static Object read(Context c, String name, int max) {
        File f = kept(c, name);
        if (!f.isFile()) return null;
        try (InputStream in = new FileInputStream(f)) {
            return valid(MiniJson.parse(new String(Bounded.readAll(in, max), "UTF-8")));
        } catch (Exception e) {
            return null;
        }
    }

    static Object valid(Object o) {
        if (!(o instanceof java.util.Map)) return null;
        Object v = ((java.util.Map<?, ?>) o).get("v");
        return v instanceof Double && (Double) v == 1.0 ? o : null;
    }

    /** a background fetch of urtv-data's {@code path} into the kept {@code name} when the copy is older than {@code maxAgeMs} (or missing) */
    static void refresh(final Context c, final String path, final String name, long maxAgeMs) {
        fetch(c, name, maxAgeMs, () -> DataHost.get(DataHost.NEW + path, 15000, 20000, MAX_BYTES));
    }

    /**
     * 4.4: refresh() for a file CI still writes to an old branch of UrTV too: {@code oldUrl} is its DataHost.OLD address, and DataHost.get
     * asks urtv-data first and the old branch when urtv-data answers anything but 200 (a 404 too) or cannot be reached.
     */
    static void refreshFrom(final Context c, final String oldUrl, final String name, long maxAgeMs) {
        fetch(c, name, maxAgeMs, () -> DataHost.get(oldUrl, 15000, 20000, MAX_BYTES));
    }

    /** refresh() that tells when the attempt is over (done, failed or not needed, on a thread of its own or the caller's): the caller reads the kept copy again then; the games' release file uses it */
    static void refresh(final Context c, final String path, final String name, long maxAgeMs, final Runnable after) {
        fetch(c, name, maxAgeMs, () -> DataHost.get(DataHost.NEW + path, 15000, 20000, MAX_BYTES), after);
    }

    /** may this parsed file take the kept one's place; {@code copy}: it came from DataHost.DOOR, which may be hours behind */
    interface Good { boolean good(Object file, boolean copy); }

    /** refresh() for a longer file, with a rule of its own: one it refuses leaves the last good copy (R-1891) */
    static void refresh(final Context c, final String path, final String name, long maxAgeMs, int max, Good good) {
        fetch(c, name, maxAgeMs, () -> DataHost.get(DataHost.NEW + path, 15000, 20000, max), null, good);
    }

    private interface Fetch { Net.Reply get() throws Exception; }

    private static void fetch(final Context c, final String name, long maxAgeMs, final Fetch how) { fetch(c, name, maxAgeMs, how, null); }

    private static void fetch(final Context c, final String name, long maxAgeMs, final Fetch how, final Runnable after) { fetch(c, name, maxAgeMs, how, after, null); }

    private static void fetch(final Context c, final String name, long maxAgeMs, final Fetch how, final Runnable after, final Good good) {
        final File f = kept(c, name);
        if ((f.isFile() && Math.abs(System.currentTimeMillis() - f.lastModified()) < maxAgeMs) || after == null && tooSoon(failed.get(name), android.os.SystemClock.elapsedRealtime()) || !fetching.add(name)) { if (after != null) { try { after.run(); } catch (RuntimeException ignored) { } } return; }
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                Net.Reply r = how.get();
                failed.put(name, android.os.SystemClock.elapsedRealtime());   // an answer came: waits unless it is kept below (with no network nothing is held back)
                if (r.status != 200 || valid(MiniJson.parse(r.text())) == null) return;
                if (good != null && !good.good(MiniJson.parse(r.text()), DataHost.fromDoor(r))) return;
                if (DataHost.stale(r, f)) return;   // the copy at data.urtv.tv may be older than the one kept
                File dir = f.getParentFile();
                if (!dir.isDirectory() && !dir.mkdirs()) return;
                File tmp = new File(dir, name + ".tmp");
                try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(r.body); }
                if (tmp.renameTo(f)) failed.remove(name); else tmp.delete();
            } catch (Exception ignored) {
                // offline: the kept copy stays; tried again at the next ask
            } finally {
                fetching.remove(name);
                if (after != null) { try { after.run(); } catch (RuntimeException ignored) { } }
            }
        }, "content-" + name).start();
    }
}
