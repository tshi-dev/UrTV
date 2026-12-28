package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 4.5 «تغيير الأيقونة»: an app's icon as the person made it in the editor (IconEditorActivity), kept as one small PNG in this app's own
 * files (icons/&lt;package&gt;.png, never on shared storage); every row, list and look draws it in place of the app's own (R-1086). «الأيقونة
 * الأصلية» deletes it. Read and written off the main thread.
 */
final class IconStore {
    private IconStore() {}

    /** the side of a kept icon: the wide tile's height as it is focused (R-1086; the glass bar's biggest, 96 × 150 %, was 144) */
    static final int SIZE = 240;

    static File file(Context c, String pkg) {
        String safe = pkg == null ? "" : pkg.replaceAll("[^A-Za-z0-9._]", "_");
        return new File(new File(c.getFilesDir(), "icons"), safe + ".png");
    }

    /** a stamp that changes with the kept icon (0: none), for the caches */
    static long stamp(Context c, String pkg) {
        File f = file(c, pkg);
        return f.isFile() ? f.lastModified() : 0;
    }

    /** the person's icon for this app, or null */
    static Bitmap read(Context c, String pkg) {
        File f = file(c, pkg);
        if (!f.isFile()) return null;
        try { return BitmapFactory.decodeFile(f.getPath()); }
        catch (RuntimeException | OutOfMemoryError e) { return null; }
    }

    // ---- the same pictures in memory, for the lists drawn on the main thread (a file is never read there)

    private static final java.util.Map<String, Bitmap> READY = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean warm;

    /** every kept picture into memory, once; on a worker (HomeApp as the app starts, and the apps' loader before it draws) */
    static synchronized void warm(Context c) {
        if (warm) return;
        warm = true;
        File[] all = new File(c.getFilesDir(), "icons").listFiles();
        if (all != null) for (File f : all) if (f.getName().endsWith(".png")) ready(f);
    }

    private static void ready(File f) {
        try {
            Bitmap b = BitmapFactory.decodeFile(f.getPath());
            if (b != null) READY.put(f.getName(), b);
        } catch (RuntimeException | OutOfMemoryError ignored) { }   // the app's own icon then
    }

    /** the person's icon from memory, or null: for the main thread */
    static Bitmap ready(Context c, String pkg) { return READY.get(file(c, pkg).getName()); }

    /** keeps it (written to a temporary file first, so a half-written icon is never read) */
    static boolean write(Context c, String pkg, Bitmap b) { return keep(c, pkg, out -> b.compress(Bitmap.CompressFormat.PNG, 100, out)); }

    private interface Body { boolean to(FileOutputStream out) throws java.io.IOException; }

    private static boolean keep(Context c, String pkg, Body body) {
        File f = file(c, pkg), tmp = new File(f.getPath() + ".tmp");
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) return false;
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            if (!body.to(out)) return false;
        } catch (java.io.IOException e) {
            return false;
        }
        if (!tmp.renameTo(f)) return false;
        ready(f);
        PhoneApps.invalidate();   // the phone's page keeps its icons for a while
        return true;
    }

    // ---- the backup (R-1088): each picture as text, small enough for all of them to go in the one file

    /** a picture's side, its text and all of them together, at most, in the backup */
    static final int COPY_SIDE = 192, COPY_ROOM = 100_000;

    /** the kept pictures for the backup, by package; one that does not fit is "" (it is not in the file, and the file does not say there was none) */
    static java.util.Map<String, Object> copy(Context c) {
        java.util.Map<String, Object> m = new java.util.TreeMap<>();
        File[] all = new File(c.getFilesDir(), "icons").listFiles();
        if (all == null) return m;
        java.util.Arrays.sort(all);
        int room = COPY_ROOM;
        for (File f : all) {
            if (!f.getName().endsWith(".png")) continue;
            String s = text(f);
            if (s.length() > room) s = "";
            room -= s.length();
            m.put(f.getName().substring(0, f.getName().length() - 4), s);
        }
        return m;
    }

    /** the file as it is when it is small (it came from a backup), else a smaller copy of the picture; "" when it cannot be */
    private static String text(File f) {
        try {
            byte[] b;
            if (f.length() <= BackupRule.MAX_ICON * 3 / 4 - 3) b = java.nio.file.Files.readAllBytes(f.toPath());
            else {
                Bitmap pic = BitmapFactory.decodeFile(f.getPath());
                if (pic == null) return "";
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                Bitmap.createScaledBitmap(pic, COPY_SIDE, COPY_SIDE, true).compress(Bitmap.CompressFormat.WEBP, 80, out);
                b = out.toByteArray();
            }
            String s = android.util.Base64.encodeToString(b, android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
            return s.length() > BackupRule.MAX_ICON ? "" : s;
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return ""; }
    }

    /** a picture back from a backup: only a square one of a size we make (R-1123: they are all kept in memory) */
    static boolean put(Context c, String pkg, String text) {
        try {
            byte[] b = android.util.Base64.decode(text, android.util.Base64.URL_SAFE);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(b, 0, b.length, o);
            return o.outWidth >= 48 && o.outWidth == o.outHeight && o.outWidth <= SIZE && keep(c, pkg, out -> { out.write(b); return true; });
        } catch (RuntimeException e) { return false; }
    }

    /** «الأيقونة الأصلية»: the app's own icon again */
    static void clear(Context c, String pkg) {
        File f = file(c, pkg);
        READY.remove(f.getName());
        if (f.isFile() && !f.delete()) f.deleteOnExit();
        PhoneApps.invalidate();
    }
}
