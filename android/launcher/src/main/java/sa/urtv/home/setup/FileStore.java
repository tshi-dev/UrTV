package sa.urtv.home.setup;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * The setup's ledger and journals as small files in the app's private folder (files/setup/): disabled-by-us.txt, home-switch.json,
 * screensaver-before.txt and install-appop.txt, the names optimize/run uses on a computer. Written all or nothing.
 */
final class FileStore implements SetupEngine.Store {
    @Override public long clock() { return android.os.SystemClock.elapsedRealtime(); }

    private final File dir;
    private final Context context;

    FileStore(Context c) {
        context = c.getApplicationContext() == null ? c : c.getApplicationContext();
        dir = new File(c.getFilesDir(), "setup");
        dir.mkdirs();
    }

    @Override public synchronized String get(String name) {
        File f = file(name);
        if (!f.isFile()) return null;
        if (f.length() > MAX_BYTES) return unreadable(name);   // R-1465: damaged: our longest file is a few kB, and the whole of it in memory would end the home at every start
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toString("UTF-8");
        } catch (IOException e) {
            return unreadable(name);
        }
    }

    static final long MAX_BYTES = 2L << 20;

    /** it is there and cannot be read: SAFE, or a debt; never «nothing was written yet» */
    private static String unreadable(String name) { return name.equals(HomeTrust.FILE) || name.equals(HomeTrust.DEBT) ? "?" : null; }

    @Override public void put(String name, String text) throws IOException {
        synchronized (FileStore.class) { write(name, text); }   // every thread of this process, whichever FileStore it has: one temporary name
    }

    @Override public void drop(String name) { synchronized (FileStore.class) { file(name).delete(); } }

    private void write(String name, String text) throws IOException {
        File f = file(name), tmp = new File(f.getPath() + "." + android.os.Process.myPid() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new IOException("could not save " + name);
    }

    @Override public java.io.Closeable lock(String name, long ms) { return HomeLock.take(file(name + ".lock"), ms); }

    /** asks Android for the number of this start: not on the UI thread */
    @Override public HomeTrust trust() { return HomeTrust.read(get(HomeTrust.DEBT), get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.SAFE)).at(HomeState.boot(context), android.os.SystemClock.elapsedRealtime()); }

    private File file(String name) {
        if (!name.matches("[a-z0-9.-]+")) throw new IllegalArgumentException(name);
        return new File(dir, name);
    }
}
