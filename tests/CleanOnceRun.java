package sa.urtv.home.setup;

import java.io.IOException;

/** R-1743: «نظّف تلفزيونك مرة وحدة» of the setup is once: a TV that restarts in the middle of the cleaning does not clean again. Prints «name<TAB>value» for tests/tv_clean_test.py. */
public final class CleanOnceRun {
    static final class Host extends SetupRunnerRun.Host {
        int trims;
        String atTrim;                       // the setup's note as it stands on the disk when the first command of the cleaning goes out
        boolean full;                        // the disk takes nothing more once the last step has begun
        final SetupEngine.Store disk = new SetupEngine.Store() {
            boolean began;
            public String get(String n) { return store.get(n); }
            public void put(String n, String t) throws IOException {
                if (full && began && n.equals(SetupRunner.STATE_FILE)) throw new IOException("no space left");
                if (n.equals(SetupRunner.STATE_FILE) && t.contains("\nat=after\nphase=started")) began = true;
                store.put(n, t);
            }
        };
        Host(SetupEngineRun.Mem m) { super(SetupEngineRun.tv(), m); }
        @Override public SetupEngine.Store store() { return disk; }
        @Override SetupEngine.Shell shell() {
            return c -> {
                if (c.startsWith("pm trim-caches")) { trims++; if (atTrim == null) atTrim = store.get(SetupRunner.STATE_FILE); }
                return tv.run(c);
            };
        }
    }

    static SetupRunner.Options ticked(boolean yes) { SetupRunner.Options o = new SetupRunner.Options(); o.clean = yes; return o; }

    public static void main(String[] a) {
        SetupEngineRun.testedTvs();
        SetupEngine.KEEP_STOCK_ON = false;
        Host h = new Host(new SetupEngineRun.Mem());
        SetupRunnerRun.go(new SetupRunner(), h, SetupRunner.Kind.FULL, ticked(true));
        System.out.println("once_first\ttrims=" + h.trims);
        SetupEngineRun.Mem cut = new SetupEngineRun.Mem();   // the power goes in that very moment: what is on the disk is all there is
        if (h.atTrim != null) cut.put(SetupRunner.STATE_FILE, h.atTrim);
        Host again = new Host(cut);
        SetupRunner r = new SetupRunner();
        again.r = r;
        System.out.println("once_again\tresumed=" + r.resume(again) + " trims=" + again.trims + " ended=" + (r.end() != null));
        Host full = new Host(new SetupEngineRun.Mem());
        full.full = true;
        SetupRunnerRun.go(new SetupRunner(), full, SetupRunner.Kind.FULL, ticked(true));
        System.out.println("once_unwritten\ttrims=" + full.trims);
        Host no = new Host(new SetupEngineRun.Mem());
        SetupRunnerRun.go(new SetupRunner(), no, SetupRunner.Kind.FULL, ticked(false));
        System.out.println("once_unticked\ttrims=" + no.trims);
    }
}
