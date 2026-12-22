package sa.urtv.home.setup;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 4.4: a lock that holds between our two processes (the home and :rescue), and between the threads of one. A process that dies lets go of it by itself. Nobody waits for ever:
 * after the time given the answer is null, and the caller decides (the setup then switches nothing; the rescue goes on). Not to be taken twice by one thread. No Android in here.
 */
final class HomeLock implements java.io.Closeable {
    private static final ConcurrentHashMap<String, Semaphore> HERE = new ConcurrentHashMap<>();

    private final Semaphore here;
    private final RandomAccessFile file;
    private FileLock lock;

    private HomeLock(Semaphore here, RandomAccessFile file, FileLock lock) { this.here = here; this.file = file; this.lock = lock; }

    static HomeLock take(File f, long ms) {
        long end = System.nanoTime() + ms * 1_000_000L;
        Semaphore here = HERE.computeIfAbsent(f.getPath(), k -> new Semaphore(1));
        try { if (!here.tryAcquire(ms, TimeUnit.MILLISECONDS)) return null; } catch (InterruptedException e) { Thread.currentThread().interrupt(); return null; }
        RandomAccessFile r = null;
        try {
            r = new RandomAccessFile(f, "rw");
            while (true) {
                FileLock l = r.getChannel().tryLock();
                if (l != null) return new HomeLock(here, r, l);
                if (System.nanoTime() >= end) break;
                Thread.sleep(25);
            }
        } catch (IOException | RuntimeException e) {
            // no lock: the caller is told
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (r != null) try { r.close(); } catch (IOException ignored) { }
        here.release();
        return null;
    }

    @Override public synchronized void close() {
        if (lock == null) return;
        try { lock.release(); } catch (IOException ignored) { }
        lock = null;
        try { file.close(); } catch (IOException ignored) { }
        here.release();
    }
}
