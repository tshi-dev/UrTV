package sa.urtv.home.setup;

import android.content.Context;

import java.io.IOException;

/**
 * The runner on the TV: its connection is the TV's own adb (SetupSession), its files are the app's private setup folder (FileStore), and its thread
 * runs inside a foreground service (SetupService) so that closing the setup screen does not end it. After every end the ADB key is deleted when
 * nothing is pending (no home switch waiting for its safety switch, no full run waiting for the TV to come back from a restart).
 */
final class SetupHost implements SetupRunner.Host {
    private final Context app;

    SetupHost(Context c) { app = c.getApplicationContext(); SetupEngine.runsHere = () -> SetupHook.extrasBound(app); }

    /**
     * While the TV asks «السماح بتصحيح USB؟» the screensaver is also held back by SaverHold (a screen wake lock for the wait, and the
     * ".../setup_hold" flag the screensaver asks when it starts): it begins in the Approval's waiting() and ends once the session is open,
     * or in the finally when the wait gave up or failed.
     */
    @Override public SetupRunner.Session open(int approvalMs, final AdbClient.Approval approval, SetupEngine.Out out) throws IOException {
        final SetupSession s;
        try {
            s = SetupSession.openAny(app, approvalMs, new AdbClient.Approval() {   // 4.4 beta 3: 5555 first; the paired route only when it does not answer
                @Override public void waiting() {
                    SaverHold.begin(app);   // no screensaver over the prompt: one sent under it stays stuck until a restart
                    if (approval != null) approval.waiting();
                }
                @Override public boolean cancelled() { return approval != null && approval.cancelled(); }   // 4.4: «إلغاء» on the prompt
            }, out);
            SaverHold.end();   // answered: the screensaver is free again (the run itself keeps the screen on: SetupService, SetupHold)
        } finally {
            SaverHold.end();   // a wait that gave up or failed frees the screensaver too
        }
        return new SetupRunner.Session() {
            @Override public SetupEngine engine() { return s.engine; }
            @Override public SetupEngine.Shell shell() { return s::run; }
            @Override public String exec(String command, java.io.InputStream data, long size) throws IOException { return s.exec(command, data, size); }
            @Override public void close() { s.close(); }
        };
    }

    @Override public SetupEngine.Store store() { return new FileStore(app); }

    @Override public void spawn(Runnable job) { SetupService.run(app, job); }

    @Override public void finished() {
        HomeState.answered(app);
        SetupSession.keepKey(app);
        SetupHook.tellWatchNow(app);   // 4.4 (step 88): after every end the add-on hears HOME_WANTED as it is now (set by a confirmed switch, cleared by «تراجع»)
    }

    @Override public void trouble(final String wrong, final boolean whole) {
        Thread t = new Thread(() -> ProblemSender.note(app, wrong, whole), "problem-report");
        t.setDaemon(true); t.start();
    }

    @Override public void undone() { HomeState.paid(app); HomeState.clear(app); SetupHook.lostByPerson(app); SetupSession.dropKey(app); }

    /**
     * The owner, 22 and 23 Dec 2026: every new user gets the remote's trial in the setup, so a downloaded UrTV can become the TV's home and stay it. The trial is the safety, not a list of
     * models: nobody finished it = the TV's own home comes back. A TV of home-keep.txt never gets this far (SetupEngine.home).
     */
    @Override public boolean trialOffered(boolean tested) { return true; }
    @Override public boolean trialArm(String id, long ms) { return HomeState.extend(app, id, ms); }
    @Override public String trialStart(long ms) { return HomeState.begin(app, ms); }
    @Override public boolean trialNote(String id, String key, String value) { return HomeState.field(app, id, key, value); }
    @Override public boolean trialPass(String id) {
        if (!HomeState.pass(app, id)) return false;
        SetupHook.passed(app);
        return true;
    }
    @Override public void trialBack() { HomeState.paid(app); }
    @Override public void trialFail(String id, String step) { HomeState.fail(app, id, step); }
    @Override public void trialNotTaken() { HomeState.asked(app); Rescue.openStock(app); }

    @Override public void homeWanted(boolean wanted) { sa.urtv.home.Extras.homeWanted(app, wanted); }
    @Override public java.util.Collection<String> cleanable() { return TvCleaner.apps(app); }
    @Override public java.util.Collection<String> leaveOpen() { return TvCleaner.inUse(app); }
    @Override public boolean homeCatchOn() { return Boolean.TRUE.equals(sa.urtv.home.Extras.homeKey(app, "on")); }   // R-409

    @Override public void freshKey() { SetupSession.keepKey(app); }

    @Override public void sleep(int ms) throws IOException {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("interrupted"); }
    }

    @Override public long now() { return System.currentTimeMillis(); }

    @Override public void later(final int ms, final Runnable r) {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try { Thread.sleep(ms); } catch (InterruptedException e) { return; }
                r.run();
            }
        }, "setup-later");
        t.setDaemon(true);
        t.start();
    }

    @Override public SetupInstall.Apks apks() { return new SetupApks(app); }

    @Override public String appVersion() { return sa.urtv.home.BuildConfig.MARKETING + " (build " + sa.urtv.home.BuildConfig.VERSION_CODE + ")"; }

    @Override public String asset(String name) {
        try (java.io.InputStream in = app.getAssets().open(name)) {
            return read(in, 4 * 1024 * 1024);
        } catch (IOException e) {
            return null;
        }
    }

    /** Only https, with timeouts and a size limit; null on any failure (the caller says what it skipped). */
    @Override public String fetch(String url, int maxBytes) {
        if (!url.startsWith("https://")) return null;
        java.net.HttpURLConnection con = null;
        try {
            con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            con.setConnectTimeout(10_000);
            con.setReadTimeout(30_000);
            if (con.getResponseCode() != 200) return null;
            try (java.io.InputStream in = con.getInputStream()) { return read(in, maxBytes); }
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    private static String read(java.io.InputStream in, int max) throws IOException {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) {
            if (b.size() + n > max) throw new IOException("too big");
            b.write(buf, 0, n);
        }
        return b.toString("UTF-8");
    }
}
