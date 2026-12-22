package sa.urtv.home.setup;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * For tests/home_trial_test.py: two real processes write the state at the same moment, through the real HomeBook and HomeLock, on real files (as :rescue's alarm and the home do on a TV).
 * "pass" says each trial passed, "fail" says it was not finished; for each trial exactly one of them may win, and the file says the winner. "nolock" runs the same without the lock.
 */
public final class HomeBookRun {
    static final class Files2 implements SetupEngine.Store {
        final File dir; final boolean lock;
        Files2(File d, boolean l) { dir = d; lock = l; }
        public String get(String n) { try { return new String(Files.readAllBytes(new File(dir, n).toPath()), StandardCharsets.UTF_8); } catch (IOException e) { return null; } }
        public void put(String n, String t) throws IOException {
            File tmp = File.createTempFile("put", ".tmp", dir);
            Files.write(tmp.toPath(), t.getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), new File(dir, n).toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        @Override public java.io.Closeable lock(String n, long ms) { return lock ? HomeLock.take(new File(dir, n + ".lock"), ms) : () -> { }; }
    }
    static final class Clock implements HomeBook.Tv {
        public long boot() { return 1; }
        public long elapsed() { return 1000; }
        public long now() { return System.currentTimeMillis(); }
        public int build() { return 1; }
        public String firmware() { return "fw"; }
        public boolean armTrial(int s, String id) { return true; }
        public void disarmTrial() { }
        public boolean armRecovery(int s, String word) { return true; }
        public void disarmRecovery() { }
    }

    private static String until(Files2 f, String name) throws Exception {
        long end = System.nanoTime() + 20_000_000_000L;
        for (String s; System.nanoTime() < end; Thread.onSpinWait()) if ((s = f.get(name)) != null) return s;
        throw new IOException("no " + name);
    }

    public static void main(String[] a) throws Exception {
        String who = a[0]; int rounds = Integer.parseInt(a[2]);
        Files2 f = new Files2(new File(a[1]), a.length < 4);
        HomeBook b = new HomeBook(f, new Clock());
        if (who.equals("held")) {   // takes the lock and dies with it
            f.lock("state", 5_000); System.out.println("HELD"); System.out.flush(); Runtime.getRuntime().halt(9);
        }
        int both = 0, none = 0, wrong = 0, passed = 0;
        for (int i = 0; i < rounds; i++) {
            if (who.equals("fail")) {
                String id = until(f, "round" + i);
                if (i % 10 == 1) until(f, "p" + i);   // one round in ten this one is late, one in ten the other: a busy computer cannot make every round go one way
                f.put("f" + i, String.valueOf(b.fail(id, "time") == HomeBook.Due.RESCUE));
                continue;
            }
            String id = b.start(60_000);
            if (id.isEmpty()) { System.out.println("NO_START " + i); return; }
            f.put("round" + i, id);
            if (i % 10 == 0) until(f, "f" + i);
            boolean p = b.pass(id);
            f.put("p" + i, "done");
            boolean q = Boolean.parseBoolean(until(f, "f" + i));
            HomeTrust.State s = b.now().state;
            if (p && q) both++;
            if (!p && !q) none++;
            if (p != q && s != (p ? HomeTrust.State.PASSED : HomeTrust.State.FAILED)) wrong++;
            if (p) passed++;
            f.put(HomeTrust.DEBT, "");
            f.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.NONE).text());
        }
        if (who.equals("pass")) System.out.println("RACE both=" + both + " none=" + none + " wrong=" + wrong + " mixed=" + (passed > 0 && passed < rounds));
    }
}
