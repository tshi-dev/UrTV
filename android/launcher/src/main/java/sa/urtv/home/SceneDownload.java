package sa.urtv.home;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 4.4 the scene files not in the app: «آفاق عالمية» (couch) and the Saudi pack's other ten scenes (saudi; the app has Riyadh only, the owner's
 * choice to keep the APK light), downloaded once, the first time the scenes are shown, from the data repository tshi-dev/urtv-data (branch data,
 * scenes/; the same host as DataHost, the jsDelivr copy of it when GitHub's raw host cannot be reached). scenes/<pack>.json says the zip's version,
 * sha256 and size; scenes/<pack>.zip is checked against them before anything is opened, unpacked into a work folder and moved into place whole.
 * A name in the zip that is not a scene file, a wrong digest or size, a zip over 12 MB, a list, a picture or the credits missing or not readable (good()):
 * nothing is kept, not even the work folder. A failure waits a day before the next
 * try; the scenes the app has show meanwhile (SceneHome.load).
 */
final class SceneDownload {
    private SceneDownload() { }

    /** the data repository's scene folder, then its CDN copy (docs/mockups/PERFORMANCE.md) */
    static final String[] HOSTS = {"https://raw.githubusercontent.com/tshi-dev/urtv-data/data/scenes/", "https://cdn.jsdelivr.net/gh/tshi-dev/urtv-data@data/scenes/"};
    static final int MAX_BYTES = 12 * 1024 * 1024;
    private static final long RETRY_MS = 24L * 60 * 60 * 1000;
    private static final java.util.Set<String> busy = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** the packs that can be downloaded: their names are the files' names (scenes/<pack>.json, scenes/<pack>.zip) and the folder's */
    static boolean known(String pack) { return ScenePlan.SAUDI.equals(pack) || ScenePlan.COUCH.equals(pack); }

    /**
     * the packs' files' version: a pack is kept in scenes/<pack>.<its version>, so a TV that downloaded an older one takes the new one once (couch 2: the
     * cut-outs made again with the depth model and the gate; saudi 3: six new scenes). The old folder's scenes show until the new one is in place, then it
     * goes. Raise it with the zips in urtv-data, never alone.
     */
    static int data(String pack) { return ScenePlan.SAUDI.equals(pack) ? 3 : 2; }

    /** the least "v" of the index that has those files: a host's older copy is not kept under the new name */
    static int least(String pack) { return ScenePlan.SAUDI.equals(pack) ? 6 : 1; }

    private static File folder(File files, String pack, int v) { return new File(files, v == 0 ? "scenes/" + pack : "scenes/" + pack + "." + v); }

    private static boolean whole(File folder) { return new File(folder, "scenes.tsv").isFile(); }

    /** the newest folder of the pack that is there whole (an older pack's, until the new one came); none: the new one's place */
    static File dir(File files, String pack) {
        for (int v = data(pack); v >= 0; v--) if (whole(folder(files, pack, v))) return folder(files, pack, v);
        return folder(files, pack, data(pack));
    }

    static File dir(Context c, String pack) { return dir(c.getFilesDir(), pack); }

    static boolean have(Context c, String pack) { return whole(dir(c, pack)); }

    /** a file of the zip that may be kept: the list, the credits, and a scene's photo, glass copy and cut-out */
    static boolean allowed(String name) {
        return name.equals("scenes.tsv") || name.equals("CREDITS.txt") || name.matches("[a-z][a-z0-9-]{1,23}(\\.jpg|-glass\\.jpg|-fg\\.webp)");
    }

    /** the index's sha256 and size, when they are a real digest and a size within MAX_BYTES and its version is {@code least} or newer; null for a bad index */
    static String[] index(String json, int least) {
        if (json == null) return null;
        java.util.regex.Matcher v = java.util.regex.Pattern.compile("\"v\"\\s*:\\s*(\\d{1,6})").matcher(json);
        if (least > 1 && (!v.find() || Integer.parseInt(v.group(1)) < least)) return null;
        java.util.regex.Matcher sha = java.util.regex.Pattern.compile("\"sha256\"\\s*:\\s*\"([0-9a-f]{64})\"").matcher(json);
        java.util.regex.Matcher len = java.util.regex.Pattern.compile("\"bytes\"\\s*:\\s*(\\d{1,9})").matcher(json);
        if (!sha.find() || !len.find()) return null;
        long n = Long.parseLong(len.group(1));
        return n > 0 && n <= MAX_BYTES ? new String[] {sha.group(1), len.group(1)} : null;
    }

    /** the pack's files, once, in the background; {@code done} runs on that thread when they arrived (the home takes them at once) */
    static void fetchIfNeeded(final Context app, final String pack, final Runnable done) {
        if (!known(pack) || here.contains(pack) || !busy.add(pack)) return;
        new Thread(() -> {   // the look on the disk, the old files' way out and the settings too: nothing of it on the home's own thread
            boolean ok = false;
            try { ok = work(app, pack); } finally { busy.remove(pack); }
            if (ok && done != null) done.run();
        }, "scene-pack").start();
    }

    /** the packs seen whole on the disk in this run */
    private static final java.util.Set<String> here = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** true: the pack's files came now */
    private static boolean work(Context app, String pack) {
        delete(part(app, pack));   // the TV was unplugged half way through the last one
        android.content.SharedPreferences sp = app.getSharedPreferences("scenes", Context.MODE_PRIVATE);
        File now = folder(app.getFilesDir(), pack, data(pack));
        if (whole(now) && sp.getInt("looked:" + pack, 0) != data(pack)) {   // kept by a version that looked at the list only: every picture is opened once, before an older pack goes
            boolean good;
            try { good = good(now, pack); } catch (java.io.IOException | OutOfMemoryError e) { return false; }   // not known now: nothing is taken away, asked again at the next start
            if (good) sp.edit().putInt("looked:" + pack, data(pack)).apply(); else { delete(now); if (whole(now)) return false; }   // could not be deleted: it does not count as the new pack, the older one stays
        }
        if (whole(now)) { older(app, pack); here.add(pack); return false; }
        if (System.currentTimeMillis() - sp.getLong("failedAt:" + pack, 0) < RETRY_MS) return false;
        boolean ok = false;
        try { ok = fetch(app, pack); } catch (Exception | OutOfMemoryError ignored) { }
        if (!ok) sp.edit().putLong("failedAt:" + pack, System.currentTimeMillis()).apply();
        else here.add(pack);   // the older pack's files go the next time: a scene of theirs may be on its way to the screen now
        return ok;
    }

    /** the new pack is in place: an older pack's files go */
    private static void older(Context app, String pack) { for (int v = 0; v < data(pack); v++) delete(folder(app.getFilesDir(), pack, v)); }

    /** the first host that answers 200 */
    private static byte[] get(String name, int maxBytes) {
        for (String h : HOSTS) {
            try {
                Net.Reply r = Net.get(h + name, null, 30000, 120000, maxBytes);
                if (r.status == 200) return r.body;
            } catch (java.io.IOException ignored) { }
        }
        return null;
    }

    /**
     * The pack just unpacked is whole: every line of its list is a scene, each scene's pictures are there and open (the photo, the glass copy, and the
     * cut-out where the list names one), each says whose it is, and the credits came with them. The digest only says the zip is the one that was made.
     */
    static boolean good(File folder, String pack) throws java.io.IOException {
        String list = text(new File(folder, "scenes.tsv")), credits = text(new File(folder, "CREDITS.txt"));
        if (list == null || credits == null || credits.trim().isEmpty()) return false;
        int lines = 0;
        for (String l : list.split("\n")) if (!l.trim().isEmpty() && !l.startsWith("#")) lines++;
        java.util.List<ScenePlan.Scene> scenes = ScenePlan.parse(pack, list);
        if (lines == 0 || scenes.size() != lines) return false;
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (ScenePlan.Scene s : scenes) {
            if (!ids.add(s.id) || s.credit.trim().isEmpty() || !opens(new File(folder, s.id + ".jpg")) || !opens(new File(folder, s.id + "-glass.jpg"))) return false;
            if (s.mask != null && !opens(new File(folder, s.id + "-fg.webp"))) return false;
        }
        return true;
    }

    private static String text(File f) throws java.io.IOException {
        if (!f.isFile()) return null;
        try (java.io.InputStream in = new java.io.FileInputStream(f)) { return new String(Bounded.readAll(in, 64 * 1024), "UTF-8"); }
    }

    /** the picture is read from its first byte to its last, small (an eighth): one at a time, a few KB of memory */
    private static boolean opens(File f) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inSampleSize = 8;
        android.graphics.Bitmap b = f.isFile() ? android.graphics.BitmapFactory.decodeFile(f.getPath(), o) : null;
        if (b == null) return false;
        b.recycle();
        return true;
    }

    private static File part(Context app, String pack) { return new File(app.getFilesDir(), "scenes/" + pack + ".part"); }

    private static boolean fetch(Context app, String pack) throws Exception {
        byte[] idx = get(pack + ".json", 16 * 1024);
        String[] want = index(idx == null ? null : new String(idx, "UTF-8"), least(pack));
        if (want == null) return false;
        byte[] zip = get(pack + ".zip", MAX_BYTES);
        if (zip == null || zip.length != Integer.parseInt(want[1])) return false;
        if (!hex(MessageDigest.getInstance("SHA-256").digest(zip)).equals(want[0])) return false;
        File work = part(app, pack);
        try { return unpack(app, pack, zip, work); } finally { delete(work); }   // moved into place, or nothing of it stays (a full disk stops half way)
    }

    private static boolean unpack(Context app, String pack, byte[] zip, File work) throws Exception {
        delete(work);
        if (!work.mkdirs()) return false;
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (e.isDirectory() || !allowed(e.getName())) return false;
                try (FileOutputStream out = new FileOutputStream(new File(work, e.getName()))) {
                    byte[] buf = new byte[16384];
                    for (int n; (n = z.read(buf)) > 0; ) out.write(buf, 0, n);
                }
            }
        }
        if (!good(work, pack)) return false;
        File done = folder(app.getFilesDir(), pack, data(pack));
        delete(done);
        return work.renameTo(done);
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(java.util.Locale.ROOT, "%02x", x));
        return s.toString();
    }

    private static void delete(File f) {
        File[] in = f.listFiles();
        if (in != null) for (File x : in) delete(x);
        f.delete();
    }
}
