package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Runs SetupRunner against the fake TV of SetupEngineRun on a plain JVM. Prints one line per scenario for tests/setup_runner_test.py. */
public class SetupRunnerRun {
    /** A host on the fake TV. inline: the job runs at once on this thread; else it waits in `held` until the test runs it. */
    static class Host implements SetupRunner.Host {
        final SetupEngineRun.FakeTv tv;
        final SetupEngineRun.Mem store;
        final SetupEngineRun.Dead dead = new SetupEngineRun.Dead();
        boolean inline = true;
        String refuse;              // open() throws this message
        int opens, finished, sleeps, fresh, undone, freshAtOpen = -1;
        final List<Runnable> held = new ArrayList<>();
        SetupRunner r;              // the runner this host serves: the person's answer at the start screen is given from sleep()
        Boolean answer = true;      // «ابدأ» (true), «إلغاء» (false), nothing (null: the ten minutes run out)
        Boolean extrasAnswer;       // the extras box at «ابدأ» (null: as the run was started)
        int confirmSleeps;          // sleeps while the start screen waited
        boolean promptSilent;       // the TV's prompt never gets an answer: open() waits (the clock moves) and then fails
        long clock;                 // added to now()
        final List<Runnable> laters = new ArrayList<>();
        SetupRunner.Preview seen;   // the start screen's plan, as the person saw it
        String dropOn;              // 4.3.3: the first command containing this drops the connection (IOException), while drops are left
        final List<Boolean> wanted = new ArrayList<>();   // 4.4: what the add-on was told (homeWanted)
        public void homeWanted(boolean w) { wanted.add(w); }
        boolean googleStart;        // R-1934: Android 12+ with Google TV's own home on: it takes Home back at the next start unless the add-on is on
        public boolean watchOpen() { return googleStart && !tv.extrasBound(); }
        boolean foreign;            // the add-on on the TV is signed by somebody else
        boolean noExtras;           // the add-on cannot be downloaded
        int drops;
        int lateBy, lateAt;         // R-1037: TV Bro's install says nothing for a minute (the line is lost) and is there this many sleeps later
        String latePkg;

        Host(SetupEngineRun.FakeTv tv, SetupEngineRun.Mem store) { this.tv = tv; this.store = store; }

        public SetupRunner.Session open(int approvalMs, AdbClient.Approval approval, SetupEngine.Out out) throws IOException {
            opens++;
            if (refuse != null) throw new IOException(refuse);
            if (approval != null) approval.waiting();
            if (promptSilent) {   // nobody answers: 21 s pass, the notice is due; then the 180 s run out
                clock += 21_000;
                for (Runnable l : new ArrayList<>(laters)) l.run();
                late = r != null && r.promptLate();
                StringBuilder said = new StringBuilder();
                if (r != null) for (SetupRunner.Line l : r.linesSince(0)) said.append(l.text).append('\n');
                lateLines = said.toString();
                throw new IOException("debugging permission was not accepted on the TV");
            }
            final SetupEngine.Shell base = shell();
            final SetupEngine.Shell sh = cmd -> {
                if (dropOn != null && drops > 0 && cmd.contains(dropOn)) { drops--; throw new IOException("Connection reset"); }
                return base.run(cmd);
            };
            final SetupEngine e = new SetupEngine(sh, store, out, dead, ms -> { }, "2026-10-29 12:00:00");
            return new SetupRunner.Session() {
                public SetupEngine engine() { return e; }
                public SetupEngine.Shell shell() { return sh; }
                public String exec(String command, java.io.InputStream data, long size) throws IOException {
                    execs.add(command);
                    long n = 0;
                    byte[] buf = new byte[4096];
                    int r;
                    while (n < size && (r = data.read(buf, 0, (int) Math.min(buf.length, size - n))) > 0) n += r;
                    if (n != size) return "Failure [short]\n";
                    String pkg = new String(lastApk, java.nio.charset.StandardCharsets.UTF_8);
                    if (lateBy > 0 && pkg.startsWith("com.phlox")) { latePkg = pkg; lateAt = sleeps + lateBy; throw new IOException("Read timed out"); }
                    tv.installed.add(pkg);
                    return "Success\n";
                }
                public void close() { }
            };
        }
        SetupEngine.Shell shell() { return tv; }
        public SetupEngine.Store store() { return store; }
        public void spawn(Runnable job) { if (inline) job.run(); else held.add(job); }
        public void finished() { finished++; }
        public void freshKey() { fresh++; }
        public void undone() { undone++; }
        boolean late;
        String lateLines = "";
        public void sleep(int ms) {
            sleeps++;
            if (latePkg != null && sleeps >= lateAt) { tv.installed.add(latePkg); latePkg = null; }
            if (r != null && r.awaitingConfirm()) {
                confirmSleeps++;
                if (seen == null) seen = r.preview();
                if (answer == null) return;
                if (answer) r.confirm(extrasAnswer != null ? extrasAnswer : r.options().extras); else r.cancel();
            }
        }
        public long now() { return 1_000_000L + sleeps + clock; }
        public void later(int ms, Runnable job) { laters.add(job); }
        String uad;                 // what the internet gives for UAD-ng's list (null: offline)
        public String asset(String name) {
            try { return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(System.getProperty("assets"), name)), java.nio.charset.StandardCharsets.UTF_8); }
            catch (IOException | RuntimeException e) { return null; }
        }
        public String fetch(String url, int maxBytes) {
            if (url.startsWith("https://api.github.com/repos/truefedex/tv-bro/")) return "{\"assets\": [{\"name\": \"x\", \"browser_download_url\": \"https://github.com/truefedex/tv-bro/releases/download/v2.0.1/tvbro-2.0.1-generic-geckoExcluded.apk\"}, {\"browser_download_url\": \"https://github.com/truefedex/tv-bro/releases/download/v2.0.1/tvbro-2.0.1-generic-geckoIncluded.apk\"}]}";
            if (url.startsWith("https://api.github.com/repos/yuliskov/SmartTube/")) return "{\"assets\": [{\"browser_download_url\": \"https://github.com/yuliskov/SmartTube/releases/download/29.1/SmartTube_stable_29.1_armeabi-v7a.apk\"}, {\"browser_download_url\": \"https://github.com/yuliskov/SmartTube/releases/download/29.1/SmartTube_stable_29.1_arm64-v8a.apk\"}]}";
            return uad;
        }
        final List<String> execs = new ArrayList<>(), downloads = new ArrayList<>();
        byte[] lastApk = new byte[0];
        String selfSig = "ab".repeat(32), apkSig = "ab".repeat(32);
        public SetupInstall.Apks apks() {
            return new SetupInstall.Apks() {
                public SetupInstall.Apk download(String url) {
                    downloads.add(url);
                    if (noExtras && url.endsWith("urtv-extras.apk")) return null;
                    String pkg = url.endsWith("urtv-screensaver.apk") ? "sa.urtv.screensaver" : url.endsWith("urtv-extras.apk") ? "sa.urtv.extras" : url.contains("tv-bro") ? "com.phlox.tvwebbrowser" : url.contains("SmartTube") ? "org.smarttube.stable" : "x";
                    final byte[] bytes = pkg.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    return new SetupInstall.Apk(pkg, 200, new java.util.HashSet<>(java.util.Collections.singleton(pkg.startsWith("sa.") ? apkSig : "cd".repeat(32))), bytes.length,
                        () -> { lastApk = bytes; return new java.io.ByteArrayInputStream(bytes); }, () -> { });
                }
                public java.util.Set<String> selfSigners() { return new java.util.HashSet<>(java.util.Collections.singleton(selfSig)); }
                public long installedCode(String pkg) { return tv.installed.contains(pkg) ? 100 : -1; }
                public java.util.Set<String> installedSigners(String pkg) { return foreign ? new java.util.HashSet<>(java.util.Collections.singleton("ef".repeat(32))) : selfSigners(); }
            };
        }
        public String appVersion() { return "4.0 (build 151)"; }
    }

    static String states(SetupRunner r) {
        StringBuilder b = new StringBuilder();
        for (SetupRunner.Step s : r.steps()) b.append(b.length() == 0 ? "" : ",").append(s.id).append(':').append(s.state);
        return b.toString();
    }

    static void line(String s) { System.out.println(s); }

    /** the report's «Home:» value */
    static String homeLine(String report) {
        if (report == null) return "none";
        for (String l : report.split("\n")) if (l.startsWith("Home: ")) return l.substring(6).trim();
        return "none";
    }

    /** Starts a run with the person at the TV (the host answers the start screen for them). */
    static SetupRunner.Start go(SetupRunner r, Host h, SetupRunner.Kind k, SetupRunner.Options o) {
        h.r = r;
        return r.start(k, o, h);
    }

    static boolean resume(SetupRunner r, Host h) {
        h.r = r;
        return r.resume(h);
    }

    static String FULLDONE(SetupRunner r) {
        StringBuilder b = new StringBuilder();
        for (String id : SetupRunner.ids(SetupRunner.plan(SetupRunner.Kind.FULL))) b.append(b.length() == 0 ? "" : ",").append(id).append(":DONE");
        return b.toString();
    }

    static int changes(SetupEngineRun.FakeTv t) {
        return t.count("pm disable-user") + t.count("settings put") + t.count("cmd role add") + t.count("appops set") + t.count("pm grant") + t.count("pm enable") + t.count("cmd appops set") + t.count("am set-standby-bucket");
    }

    static int indexStarting(List<String> log, String prefix) {
        for (int i = 0; i < log.size(); i++) if (log.get(i).startsWith(prefix)) return i;
        return -1;
    }

    static int count(List<SetupRunner.Line> lines, String part) {
        int n = 0;
        for (SetupRunner.Line l : lines) if (l.text.contains(part)) n++;
        return n;
    }

    /** The steps in the order they started (steps.log's «start x» lines). */
    static List<String> startedOrder(String log) {
        List<String> out = new ArrayList<>();
        if (log == null) return out;
        for (String l : log.split("\n")) {
            int i = l.indexOf(" start ");
            if (i > 0) out.add(l.substring(i + 7).trim());
        }
        return out;
    }

    /** A store that keeps every «step» the home journal was given, in order (home-journal.sh's jstep: written before the step acts). */
    static final class StepMem extends SetupEngineRun.Mem {
        final List<String> steps = new ArrayList<>();
        @Override public void put(String name, String text) {
            if (name.equals("home-switch.json")) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"step\": \"([a-z_]+)\"").matcher(text);
                if (m.find() && (steps.isEmpty() || !steps.get(steps.size() - 1).equals(m.group(1)))) steps.add(m.group(1));
            }
            super.put(name, text);
        }
    }

    public static void main(String[] a) throws Exception {
        SetupEngineRun.testedTvs();   // T3: these TVs count as tested firmwares
        SetupEngine.KEEP_STOCK_ON = false;   // these scenarios are the OLD switch's rules (the safe order, the wizard asked about the Wi-Fi); 4.3.2's keep-the-stock-home switch has its own scenarios (stockhome_test.py)
        line("PLAN " + String.join(",", SetupRunner.ids(SetupRunner.plan(SetupRunner.Kind.FULL))));
        // 1. the TV's button on a healthy TV: the five steps, in order, done; the end is the screen's old sentence; the key is let go once
        SetupRunner r = new SetupRunner();
        SetupEngineRun.FakeTv t = SetupEngineRun.tv(); SetupEngineRun.Mem m = new SetupEngineRun.Mem(); Host h = new Host(t, m);
        final int[] calls = {0};
        r.setListener(() -> calls[0]++);
        SetupRunner.Start s = go(r, h, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R1 " + s + " " + states(r) + " running=" + r.running() + " finished=" + h.finished + " bad=" + r.end().bad + " listened=" + (calls[0] > 5));
        line("R1end " + r.end().text);
        // R-1896: the one word of the setup screen's dump(): a TV never set up, this good run, and each state by itself
        SetupRunner wNew = new SetupRunner(); String wNone = wNew.word(new SetupEngineRun.Mem()); SetupRunner wLater = new SetupRunner(); wLater.restoreEnd(m);
        SetupRunner.End wLeft = new SetupRunner.End(SetupRunner.ALL_STEPS + " ما تمّت", true), wGate = new SetupRunner.End("توقّفنا قبل أي تغيير.", true), wBegun = new SetupRunner.End(SetupRunner.NOT_STARTED, false), wWifi = new SetupRunner.End("x", false, true), wBack = new SetupRunner.End(SetupRunner.UNDONE_TEXT, false);
        SetupRunner.Kind wF = SetupRunner.Kind.FULL, wU = SetupRunner.Kind.UNDO;
        line("W new=" + wNone + " done=" + r.word(m) + " reopened=" + wLater.word(m) + " going=" + SetupRunner.word(true, false, wF, null, false, false, false) + " asks=" + SetupRunner.word(true, true, wF, null, false, false, false) + " wifi=" + SetupRunner.word(false, false, wF, wWifi, true, false, false) + "," + SetupRunner.word(false, false, null, null, true, false, true)
            + " restarts=" + SetupRunner.word(false, false, wF, null, true, true, false) + " cut=" + SetupRunner.word(false, false, null, null, true, false, false) + "," + SetupRunner.word(false, false, wF, wGate, true, false, false) + " gate=" + SetupRunner.word(false, false, wF, wGate, false, false, false)
            + " left=" + SetupRunner.word(false, false, null, wLeft, false, false, false) + " no=" + SetupRunner.word(false, false, wF, wBegun, false, false, false) + " undone=" + SetupRunner.word(false, false, wU, wBack, false, false, false) + " undoing=" + SetupRunner.word(true, false, wU, null, false, false, false));
        // step 27: the home switch left the setup screen behind: the runner asks the home to open it again, once, and the screen being shown cancels the ask
        boolean ro1 = r.takeReopen(m), ro2 = r.takeReopen(m);
        r.wantScreen(); r.screenShown();
        line("R1reopen " + ro1 + " " + ro2 + " " + r.takeReopen(m));
        // tester step 18: the second run did not ask: a key a run kept is let go again BEFORE a fresh run and an undo (when nothing is pending)
        SetupRunner rk = new SetupRunner(); Host hk = new Host(SetupEngineRun.tv(), new SetupEngineRun.Mem());
        go(rk, hk, SetupRunner.Kind.FULL, new SetupRunner.Options());
        int afterFull = hk.fresh, keyFull = hk.undone;
        go(rk, hk, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        int afterUndo = hk.fresh, keyUndo = hk.undone;
        go(rk, hk, SetupRunner.Kind.ANSWERS, new SetupRunner.Options());
        line("RK " + afterFull + " " + afterUndo + " " + hk.fresh);
        line("RKD " + keyFull + " " + keyUndo + " " + hk.undone);   // 4.4 F20: the key goes at the undo, not after a done full run or the answers
        List<SetupRunner.Line> all = r.linesSince(0);
        boolean ordered = true;
        for (int i = 1; i < all.size(); i++) if (all.get(i).seq != all.get(i - 1).seq + 1) ordered = false;
        long mid = all.get(all.size() / 2).seq;
        line("R1lines " + (all.size() > 4) + " " + ordered + " " + (r.linesSince(mid).size() == all.size() - all.size() / 2 - 1) + " " + r.linesSince(r.lastSeq()).size()
            + " prompt=" + all.get(0).text.contains("السماح بتصحيح USB"));
        line("R1nostate " + m.get(SetupRunner.STATE_FILE));
        // 2. a second start while one runs is BUSY, and nothing of it happens
        SetupRunner r2 = new SetupRunner();
        Host h2 = new Host(SetupEngineRun.tv(), new SetupEngineRun.Mem()); h2.inline = false;
        SetupRunner.Start first = go(r2, h2, SetupRunner.Kind.FULL, new SetupRunner.Options());
        SetupRunner.Start second = go(r2, h2, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        SetupRunner.Start third = go(r2, h2, SetupRunner.Kind.FULL, new SetupRunner.Options());
        int queued = h2.held.size();
        SetupRunner.Kind during = r2.kind();
        h2.held.get(0).run();
        SetupRunner.Start after = go(r2, h2, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R2 " + first + " " + second + " " + third + " queued=" + queued + " kind=" + during + " after=" + after);
        // 3. the ring keeps the newest lines, with their numbers
        SetupRunner r3 = new SetupRunner();
        for (int i = 0; i < SetupRunner.RING + 50; i++) r3.line("l" + i);
        List<SetupRunner.Line> kept = r3.linesSince(0);
        line("R3 " + kept.size() + " " + kept.get(0).seq + " " + kept.get(0).text + " " + r3.lastSeq() + " " + r3.linesSince(r3.lastSeq() - 3).size());
        // 4. not an Android TV: the precheck fails, nothing else runs (no change sent), the old «stopped before any change» end
        SetupRunner r4 = new SetupRunner();
        SetupEngineRun.FakeTv t4 = SetupEngineRun.tv(); t4.silent = true; Host h4 = new Host(t4, new SetupEngineRun.Mem());
        go(r4, h4, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R4 " + states(r4) + " changes=" + (t4.count("pm disable-user") + t4.count("settings put") + t4.count("cmd role add") + t4.count("appops set") + t4.count("pm grant"))
            + " bad=" + r4.end().bad + " " + r4.end().text);
        // 5. a connection that cannot be made: the old sentences, red, the key still let go
        SetupRunner r5 = new SetupRunner();
        Host h5 = new Host(SetupEngineRun.tv(), new SetupEngineRun.Mem()); h5.refuse = "debugging is off on the TV (port 5555 closed)";
        go(r5, h5, SetupRunner.Kind.FULL, new SetupRunner.Options());
        Host h5b = new Host(SetupEngineRun.tv(), new SetupEngineRun.Mem()); h5b.refuse = "debugging permission was not accepted on the TV";
        SetupRunner r5b = new SetupRunner(); go(r5b, h5b, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R5 " + r5.end().bad + " " + h5.finished + " " + r5.end().text.startsWith("تصحيح USB مطفأ") + " " + r5b.end().text.equals(SetupRunner.NOT_ACCEPTED_TEXT) + " running=" + r5.running()
            + " retry=" + r5.end().retry + "/" + r5b.end().retry);
        // 5c. 4.4: «إلغاء» on the prompt (AdbClient ends the wait with CANCELLED): said plainly, «جهّز كل شي» again, nothing sent
        SetupEngineRun.FakeTv t5c = SetupEngineRun.tv(); Host h5c = new Host(t5c, new SetupEngineRun.Mem()); h5c.refuse = AdbClient.CANCELLED;
        SetupRunner r5c = new SetupRunner(); go(r5c, h5c, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R5c " + r5c.end().bad + " " + r5c.end().text.equals(SetupRunner.CANCELLED_TEXT) + " retry=" + r5c.end().retry
            + " changes=" + (t5c.count("pm disable-user") + t5c.count("settings put") + t5c.count("cmd role add")) + " running=" + r5c.running());
        // 5d. the rule: closed (focus back) + 6 s with no answer = «إلغاء»
        SetupRunner r5d = new SetupRunner();
        boolean d1 = r5d.promptCancelled(10_000);            // no prompt waiting
        r5d.promptStartedForTest(1_000);
        boolean d2 = r5d.promptCancelled(30_000);            // waiting, never seen closing
        r5d.promptClosed(20_000);
        boolean d3 = r5d.promptCancelled(25_000), d4 = r5d.promptCancelled(26_000);   // 5 s after it closed: not yet; 6 s: «إلغاء»
        r5d.resetForTest();
        boolean d5 = r5d.promptCancelled(40_000);            // the wait is over
        line("R5d " + d1 + " " + d2 + " " + d3 + " " + d4 + " " + d5);
        // 5e. 4.4 (step 88): the dialog never came (nothing covered the screen for 30 s): the wait ends with «ما ظهرت رسالة السماح؟…»; covered: it waits on
        SetupRunner r5e = new SetupRunner();
        r5e.promptStartedForTest(1_000);
        boolean e1 = r5e.promptCancelled(30_000), e2 = r5e.promptCancelled(31_000);
        String why5e = r5e.promptAbort();
        SetupRunner r5f = new SetupRunner();
        r5f.promptStartedForTest(1_000);
        r5f.promptCoveredNow();
        boolean f1 = r5f.promptCancelled(60_000);
        line("R5e " + e1 + " " + e2 + " " + SetupRunner.NO_DIALOG_TEXT.equals(why5e) + " covered=" + f1 + " retry=" + new SetupRunner.End(SetupRunner.NO_DIALOG_TEXT, true).retry);
        // the end sentence names what did not finish (no «التفاصيل فوق»)
        java.util.List<SetupRunner.Step> ends = new java.util.ArrayList<>();
        SetupRunner.Step sA = new SetupRunner.Step("home"); sA.state = SetupRunner.State.FAILED; sA.reason = "ما قدرنا.";
        SetupRunner.Step sB = new SetupRunner.Step("extras"); sB.state = SetupRunner.State.SKIPPED; sB.reason = "";
        SetupRunner.Step sC = new SetupRunner.Step("tweaks"); sC.state = SetupRunner.State.DONE;
        ends.add(sA); ends.add(sB); ends.add(sC);
        line("R5g " + SetupRunner.because(ends));
        // R-746: the end is said in everyday words, and the page's list is the steps that did not finish (a gate and a done step are not in it)
        SetupRunner.Step sG = new SetupRunner.Step("precheck"); sG.state = SetupRunner.State.DONE; ends.add(sG);
        java.util.function.Function<String, String> en746 = x -> x.equals("ما قدرنا.") ? "We could not." : x;
        line("R5h " + SetupRunner.endOf(SetupRunner.Kind.FULL, ends).text + " | " + SetupRunner.left(ends).size() + " | " + SetupRunner.said("ما قدرنا. جرّب.", en746));
        // 6. the undo through the runner: one step, the old sentence
        SetupRunner r6 = new SetupRunner();
        SetupEngineRun.FakeTv t6 = SetupEngineRun.tv(); SetupEngineRun.Mem m6 = new SetupEngineRun.Mem(); Host h6 = new Host(t6, m6);
        go(r6, h6, SetupRunner.Kind.FULL, new SetupRunner.Options());
        go(r6, h6, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R6 " + states(r6) + " " + t6.roleHolder + " " + r6.end().text.startsWith("تم الرجوع"));
        // 7. a full run cut in the middle of the home switch: after the restart the home switch is NOT run again (said), the rest goes on
        SetupRunner r7 = new SetupRunner();
        SetupEngineRun.FakeTv t7 = SetupEngineRun.tv(); SetupEngineRun.Mem m7 = new SetupEngineRun.Mem(); Host h7 = new Host(t7, m7);
        m7.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=0\nat=home\nphase=started\ntime=" + System.currentTimeMillis() + "\ns.precheck=DONE\tok\ns.grants=DONE\tok\ns.safe=DONE\tok\ns.screensaver=DONE\tok\n");
        boolean resumable = SetupRunner.resumable(m7);
        SetupRunner.Start s7 = go(r7, h7, SetupRunner.Kind.FULL, new SetupRunner.Options());
        m7.put("home-switch.json", "{\n  \"state\": \"done\",\n}\n");
        if (!SetupRunner.homeNotice(r7.steps(), m7, word -> word).startsWith("تلفزيونك صار الشاشة الرئيسية."))
            throw new AssertionError("interrupted Home recovered");
        line("R7 " + resumable + " " + s7 + " " + states(r7) + " roleAdds=" + t7.count("cmd role add-role-holder") + " disables=" + t7.count("pm disable-user")
            + " extras=" + r7.options().extras + " cleared=" + "".equals(m7.get(SetupRunner.STATE_FILE)) + " resumableAfter=" + SetupRunner.resumable(m7) + " opens=" + h7.opens);
        // 8. a full run cut in the middle of the safe list: that step runs again (its ledger is written before it acts), the ledger is the same
        SetupEngineRun.FakeTv t8 = SetupEngineRun.tv(); SetupEngineRun.Mem m8 = new SetupEngineRun.Mem(); Host h8 = new Host(t8, m8);
        SetupRunner r8a = new SetupRunner();
        go(r8a, h8, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String ledger1 = m8.get("disabled-by-us.txt");
        SetupRunner r8 = new SetupRunner();
        m8.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=safe\nphase=started\ntime=" + System.currentTimeMillis() + "\ns.precheck=DONE\tok\ns.grants=DONE\tok\n");
        go(r8, h8, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R8 " + states(r8) + " sameLedger=" + ledger1.equals(m8.get("disabled-by-us.txt")));
        // Drop ADB in tweaks after the safe list. A fresh process has only the saved state.
        SetupEngineRun.FakeTv tv = SetupEngineRun.tv();
        SetupEngineRun.Mem disk = new SetupEngineRun.Mem();
        SetupRunner cut = new SetupRunner();
        Host lost = new Host(tv, disk) {
            @Override SetupEngine.Shell shell() {
                return cmd -> {
                    if (states(cut).contains("tweaks:RUNNING")) throw new IOException("connection lost");
                    return tv.run(cmd);
                };
            }
        };
        go(cut, lost, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String checkpoint = disk.get(SetupRunner.STATE_FILE);
        int disabled = tv.count("pm disable-user");
        SetupRunner cold = new SetupRunner();
        boolean offer = cold.takeReopen(disk) && !cold.takeReopen(disk);
        if (new SetupRunner().takeReopen(disk) || !SetupRunner.resumable(disk)) throw new AssertionError("repeat offer");
        SetupEngineRun.Mem plan = new SetupEngineRun.Mem();
        plan.put(SetupRunner.STATE_FILE, "kind=FULL\nat=precheck\nphase=started\ntime=" + System.currentTimeMillis() + "\n");
        if (new SetupRunner().takeReopen(plan) || SetupRunner.resumable(plan)) throw new AssertionError("unconfirmed plan");
        // 4.4 (with 4.3.9's offer): the TV itself went down in the middle (live=1). While its start may still go on with the run by itself nothing is offered;
        // after that window, or when the run was written after the start, the offer comes, once
        long now = System.currentTimeMillis(), saved = now - 60_000L;
        SetupEngineRun.Mem down = new SetupEngineRun.Mem();
        down.put(SetupRunner.STATE_FILE, "kind=FULL\nat=tweaks\nphase=started\ntime=" + saved + "\nlive=1\ns.precheck=DONE\n");
        SetupRunner up = new SetupRunner();
        boolean early = up.takeReopen(down, now - 20_000L), untouched = !down.get(SetupRunner.STATE_FILE).contains("offered"), later = up.takeReopen(down), again = up.takeReopen(down);
        down.put(SetupRunner.STATE_FILE, "kind=FULL\nat=tweaks\nphase=started\ntime=" + saved + "\nlive=1\ns.precheck=DONE\n");
        line("Rboot early=" + early + " untouched=" + untouched + " later=" + later + " again=" + again + " sinceBoot=" + new SetupRunner().takeReopen(down, now - 90_000L));
        SetupEngine.Result comma = new SetupEngine.Result(SetupEngine.Status.FAILED, "reason, details");
        if (!"failed home (reason)".equals(SetupRunner.outcome("home", comma))) throw new AssertionError("comma");
        SetupRunner shown = new SetupRunner();
        shown.screenShown();
        line("Rcut " + checkpoint.contains("at=tweaks\nphase=started\n") + " live=" + cut.takeReopen(disk)
            + " cold=" + offer + " shown=" + shown.takeReopen(disk) + " disabled=" + (disabled > 0));
        go(cold, new Host(tv, disk), SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("Rcontinue " + states(cold) + " prompt=" + (count(cold.linesSince(0), SetupRunner.PROMPT_LINE) == 1)
            + " safeOnce=" + (disk.get(SetupReport.STEPS).split("start safe", -1).length == 2));
        // Kill the process just after the home switch was saved, before the next step started.
        SetupEngineRun.Mem killed = new SetupEngineRun.Mem();
        killed.put(SetupRunner.STATE_FILE, "kind=FULL\nat=home\nphase=done\ntime=" + System.currentTimeMillis() + "\n"
            + checkpoint.substring(checkpoint.indexOf("s.precheck=")) + "s.tweaks=DONE\ns.install-saver=DONE\ns.screensaver=DONE\ns.extras=DONE\ns.autostart=DONE\ns.home=DONE\n");
        SetupRunner restarted = new SetupRunner();
        boolean offered = restarted.takeReopen(killed);
        int switches = tv.count("cmd role add-role-holder");
        go(restarted, new Host(tv, killed), SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("Rkilled " + offered + " " + states(restarted) + " first=" + killed.get(SetupReport.STEPS).split("\n")[0].endsWith("start after")
            + " homeOnce=" + (switches > 0 && switches == tv.count("cmd role add-role-holder")));
        for (String wait : new String[] {"restart", "wifi"}) {
            killed.put(SetupRunner.STATE_FILE, checkpoint + "await=" + wait + "\n");
            line("Rwait" + wait + " " + new SetupRunner().takeReopen(killed));
        }
        // 9. while a home switch is still «switching» after the restart, the resumed run waits (the boot path puts the stock home back first)
        SetupEngineRun.FakeTv t9 = SetupEngineRun.tv(); SetupEngineRun.Mem m9 = new SetupEngineRun.Mem(); Host h9 = new Host(t9, m9);
        m9.put("home-switch.json", "{\n  \"state\": \"switching\",\n}\n");
        m9.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=home\nphase=started\ntime=" + System.currentTimeMillis() + "\ns.precheck=DONE\t\ns.grants=DONE\t\ns.safe=DONE\t\ns.screensaver=DONE\t\n");
        SetupRunner r9 = new SetupRunner();
        resume(r9, h9);
        line("R9 waited=" + (h9.sleeps >= SetupRunner.RESUME_TRIES) + " " + states(r9));
        // 10. the TV does not come back after the restart: tried for ten minutes, then said; the pointer is kept for «ابدأ»
        SetupEngineRun.Mem m10 = new SetupEngineRun.Mem(); Host h10 = new Host(SetupEngineRun.tv(), m10); h10.refuse = "debugging is off on the TV (port 5555 closed)";
        m10.put(SetupRunner.STATE_FILE, "await=restart\nkind=FULL\nextras=1\nat=safe\nphase=started\ntime=" + System.currentTimeMillis() + "\ns.precheck=DONE\t\n");
        SetupRunner r10 = new SetupRunner();
        resume(r10, h10);
        line("R10 opens=" + h10.opens + " " + r10.end().bad + " " + r10.end().text.startsWith("ما رجع الاتصال") + " kept=" + SetupRunner.resumable(m10) + " auto=" + SetupRunner.awaitingRestart(m10));
        // 11. a pointer older than a day is not resumed: «ابدأ» starts afresh
        SetupEngineRun.Mem m11 = new SetupEngineRun.Mem();
        m11.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=safe\nphase=started\ntime=" + (System.currentTimeMillis() - 25L * 3600_000L) + "\nawait=restart\n");
        line("R11 " + SetupRunner.resumable(m11) + " " + SetupRunner.awaitingRestart(m11));
        // 12. the backup is the gate of the full run: a package list that came back nearly empty saves nothing, and nothing after it runs
        SetupEngineRun.FakeTv t12 = SetupEngineRun.tv(); t12.installed.clear(); t12.installed.add("sa.urtv.home");
        SetupEngineRun.Mem m12 = new SetupEngineRun.Mem(); Host h12 = new Host(t12, m12);
        SetupRunner r12 = new SetupRunner();
        go(r12, h12, SetupRunner.Kind.FULL, new SetupRunner.Options());
        // 13. the full run on a TCL, then the undo through the runner: the TV is as it was (tweaks, auto-start, apps, home, screensaver), the journals retired
        SetupEngineRun.FakeTv t13 = SetupEngineRun.tv(); t13.maker = "TCL"; t13.autoStartOps = true;
        t13.settings.put("global/window_animation_scale", "1.0"); t13.settings.put("global/transition_animation_scale", "1.0"); t13.settings.put("global/animator_duration_scale", "1.0");
        String before13 = SetupEngineRun.snapshot(t13) + "|" + t13.bucket;
        SetupEngineRun.Mem m13 = new SetupEngineRun.Mem(); Host h13 = new Host(t13, m13);
        SetupRunner r13 = new SetupRunner();
        go(r13, h13, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String during13 = t13.settings.get("global/window_animation_scale") + "/" + t13.bucket + "/" + t13.appops.get("sa.urtv.home/AUTO_START");
        String states13 = states(r13);
        go(r13, h13, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R13 " + states13.equals(FULLDONE(r13)) + " during=" + during13 + " same=" + (SetupEngineRun.snapshot(t13) + "|" + t13.bucket).equals(before13) + " " + states(r13)
            + " journal=" + m13.get("tweaks-journal.txt").isEmpty() + " done=" + !m13.get("tweaks-journal.done").isEmpty() + " auto=" + m13.get("autostart-before.txt").isEmpty());
        // 14. the community questions and the answers through the runner (one run at a time)
        SetupEngineRun.FakeTv t14 = SetupEngineRun.tv(); t14.installed.add("com.example.voiceassistant"); t14.installed.add("com.example.updater");
        SetupEngineRun.Mem m14 = new SetupEngineRun.Mem(); Host h14 = new Host(t14, m14);
        m14.put("community-ask.txt", "com.example.voiceassistant\ncom.example.updater\n");
        List<String[]> qs = SetupRunner.questions(m14);
        java.util.Map<String, Boolean> ans = new java.util.LinkedHashMap<>(); ans.put("com.example.voiceassistant", true); ans.put("com.example.updater", false);
        SetupRunner r14 = new SetupRunner();
        SetupRunner.Start s14 = r14.answer(ans, h14);
        line("R14 " + qs.size() + " " + qs.get(0)[1].startsWith("نوقف com.example.voiceassistant؟") + " " + s14 + " " + states(r14) + " off=" + t14.off.contains("com.example.voiceassistant")
            + "/" + t14.off.contains("com.example.updater") + " left=[" + m14.get("community-ask.txt").trim() + "] " + r14.end().bad);
        // 15. the accurate measurement: a restart before and after, the run resumed after each boot (the runner of a new process each time)
        SetupEngineRun.FakeTv t15 = SetupEngineRun.tv(); t15.installed.remove("sa.urtv.screensaver"); t15.adbPort = "5555";
        SetupEngineRun.Mem m15 = new SetupEngineRun.Mem(); Host h15 = new Host(t15, m15);
        SetupRunner r15 = new SetupRunner();
        SetupRunner.Options o15 = new SetupRunner.Options(); o15.fullMeasure = true;   // 4.4: the full measure is asked for (the default is the quick reading)
        go(r15, h15, SetupRunner.Kind.FULL, o15);
        String first15 = r15.end() == null ? "null" : r15.end().text;
        boolean await = SetupRunner.awaitingRestart(m15);
        int rb1 = t15.reboots;
        String phase = m15.get("measure-phase.txt").split(" ")[0];
        t15.bootId = "boot-2";
        SetupRunner r15b = new SetupRunner();
        resume(r15b, h15);
        String second15 = r15b.end() == null ? "null" : r15b.end().text;
        int rb2 = t15.reboots;
        t15.bootId = "boot-3";
        SetupRunner r15c = new SetupRunner();
        resume(r15c, h15);
        line("R15 first=" + first15 + " await=" + await + " reboots=" + rb1 + " phase=" + phase + " second=" + second15 + " reboots=" + rb2 + " third=" + states(r15c) + " reboots=" + t15.reboots
            + " kinds=[" + m15.get("measure-kinds.txt").trim().replace("\n", "|") + "] rows=" + (m15.get("summary.md").contains("| before |") && m15.get("summary.md").contains("| after |")));
        line("R15i " + h15.downloads + " " + h15.execs + " installedByUs=" + SetupEngine.ledgerNames(m15.get("installed-by-us.txt")) + " saver=" + t15.settings.get("secure/screensaver_components")
            + " timeout=" + (t15.log.contains("settings put system screen_off_timeout 1800000") ? "1800000" : "?") + "->" + (t15.log.contains("settings delete system screen_off_timeout") ? "back" : "?"));
        line("R15t timeoutFile=[" + m15.get("screen-off-timeout.txt").trim() + "] value=" + t15.settings.getOrDefault("system/screen_off_timeout", "null") + " awaitAfter=" + SetupRunner.awaitingRestart(m15));
        java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("out"), "report.md"), m15.get("report.md").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        // 19. the undo of that run removes what it installed
        SetupRunner r19 = new SetupRunner();
        go(r19, h15, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R19 " + states(r19) + " saver=" + t15.installed.contains("sa.urtv.screensaver") + " tvbro=" + t15.installed.contains("com.phlox.tvwebbrowser") + " smarttube="
            + t15.installed.contains("org.smarttube.stable") + " home=" + t15.installed.contains("sa.urtv.home") + " record=[" + m15.get("installed-by-us.txt").trim() + "]");
        // 16. adb would not be on 5555 after a restart: no restart, readings at once
        SetupEngineRun.FakeTv t16 = SetupEngineRun.tv(); SetupEngineRun.Mem m16 = new SetupEngineRun.Mem(); Host h16 = new Host(t16, m16);
        SetupRunner r16 = new SetupRunner();
        go(r16, h16, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R16 " + states(r16) + " reboots=" + t16.reboots + " kinds=[" + m16.get("measure-kinds.txt").trim().replace("\n", "|") + "]");
        java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("out"), "report-now.md"), m16.get("report.md").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        // 17. the TV ignored the restart: resumed on the same boot, it is not asked again
        SetupEngineRun.FakeTv t17 = SetupEngineRun.tv(); t17.adbPort = "5555"; SetupEngineRun.Mem m17 = new SetupEngineRun.Mem(); Host h17 = new Host(t17, m17);
        SetupRunner.Options o17 = new SetupRunner.Options(); o17.fullMeasure = true;   // 4.4: the full measure asked for
        go(new SetupRunner(), h17, SetupRunner.Kind.FULL, o17);
        t17.adbPort = "";   // (so the reading after the setup does not restart either)
        SetupRunner r17 = new SetupRunner();
        resume(r17, h17);
        line("R17 reboots=" + t17.reboots + " kinds=[" + m17.get("measure-kinds.txt").trim().split("\n")[0] + "] beforeDone=" + states(r17).contains("before:DONE"));
        // 17q. 4.4 (a Skyworth IRIS, Android 14, stopped at 26 %): by default the run takes quick readings and never restarts the TV, even where adb survives a restart
        SetupEngineRun.FakeTv t17q = SetupEngineRun.tv(); t17q.adbPort = "5555"; SetupEngineRun.Mem m17q = new SetupEngineRun.Mem(); Host h17q = new Host(t17q, m17q);
        SetupRunner r17q = new SetupRunner();
        go(r17q, h17q, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String kinds17q = m17q.get("measure-kinds.txt") == null ? "" : m17q.get("measure-kinds.txt").trim().replace("\n", ",");
        line("R17q reboots=" + t17q.reboots + " kinds=[" + kinds17q + "] await=" + SetupRunner.awaitingRestart(m17q) + " ended=" + (r17q.end() != null)
            + " kept=" + String.valueOf(m17q.get(SetupRunner.END_FILE)).split("\n")[0]);
        // 17e. 4.4 (R2): the end is kept on disk; a new process's setup screen shows it; a new run lets it go
        SetupRunner r17e = new SetupRunner();
        r17e.restoreEnd(m17q);
        String e17 = r17e.end() == null ? "null" : r17e.end().text;
        SetupEngineRun.Mem m17b = new SetupEngineRun.Mem(); m17b.put(SetupRunner.END_FILE, "bad\nانقطع الاتصال.\n");
        SetupRunner r17b = new SetupRunner(); r17b.restoreEnd(m17b);
        line("R17e same=" + e17.equals(r17q.end().text) + " bad=" + (r17b.end() != null && r17b.end().bad && r17b.end().text.equals("انقطع الاتصال.")));
        // 17o (4.4, R-672). an end and a step's reason written by the version before (its « » and its button's old name) are read as today's sentences
        SetupEngineRun.Mem m17o = new SetupEngineRun.Mem(); m17o.put(SetupRunner.END_FILE, "bad\nضغطت «إلغاء». اضغط «جهّز كل شي» مرة ثانية واختر «السماح دائماً». ما تغيّر شيء في التلفزيون.\n");
        SetupRunner r17o = new SetupRunner(); r17o.restoreEnd(m17o);
        SetupEngineRun.Mem m17p = new SetupEngineRun.Mem(); m17p.put(SetupRunner.END_FILE, "ok\nانتهى الإعداد. اضغط زر الرئيسية في الريموت. ثم أطفئ «تصحيح USB» من خيارات المطوّر واختر «إلغاء تراخيص تصحيح USB» إن لم تحتجهما (التراجع من هنا يحتاجهما).\n");
        SetupRunner r17p = new SetupRunner(); r17p.restoreEnd(m17p);
        line("R17o retry=" + (r17o.end() != null && r17o.end().retry) + " done=" + (r17p.end() != null && r17p.end().text.equals(SetupRunner.endOf(SetupRunner.Kind.FULL, new java.util.ArrayList<>()).text))
            + " keep=" + HomeKeep.LINE.equals(OldWords.now("هذا التلفزيون يخرب فيه شيء مهم (الريموت أو التشغيل) إذا صارت شاشة غير شاشته هي الرئيسية، فتركنا شاشته الرئيسية كما هي. تلفزيونك يشتغل من أيقونة «تلفزيونك» في صف التطبيقات."))
            + " none=" + SetupRunner.NO_DIALOG_TEXT.equals(OldWords.now("ما ظهرت رسالة السماح؟ أعد تشغيل التلفزيون ثم اضغط «جهّز كل شي» مرة ثانية. ما تغيّر شيء في التلفزيون."))
            + " late=" + SetupRunner.NOT_ACCEPTED_TEXT.equals(OldWords.now("ما وصلنا ردّ على «السماح بتصحيح USB؟». اضغط «جهّز كل شي» مرة ثانية واختر «السماح دائماً». إذا ما ظهرت الرسالة أصلاً: أعد تشغيل التلفزيون ثم جرّب. ما تغيّر شيء في التلفزيون."))
            + " cut=" + "انقطع الاتصال بالتلفزيون، والشاشة الرئيسية كما هي (ما كنا في منتصف تبديلها). اضغط ابدأ ونمشي من وين وقفنا.".equals(OldWords.now("انقطع الاتصال بالتلفزيون، والشاشة الرئيسية كما هي (ما كنا في منتصف تبديلها). اضغط «جهّز كل شي» ليكمل من حيث توقف."))
            + " trial=" + (HomeTrial.BACK.equals(OldWords.now("ما اكتملت تجربة الريموت، فرجّعنا الشاشة الأصلية للتلفزيون. تلفزيونك يبقى تطبيق تفتحه من أيقونته.")) && SetupMeasure.FAILED.equals(OldWords.now("تعذّر القياس، كمّلنا.")) && OldWords.now(HomeTrial.BACK).equals(HomeTrial.BACK)));
        // 17f. (R-625) a cut run that goes on lets the old end go before its first step
        SetupEngineRun.Mem m17f = new SetupEngineRun.Mem(); m17f.put(SetupRunner.STATE_FILE, "kind=FULL\nat=grants\nphase=started\ntime=" + System.currentTimeMillis() + "\n"); m17f.put(SetupRunner.END_FILE, "bad\nانقطع الاتصال.\n");
        final String[] at17f = {"?"};
        Host h17f = new Host(SetupEngineRun.tv(), m17f) { @Override public void spawn(Runnable r) { at17f[0] = "[" + m17f.get(SetupRunner.END_FILE) + "]"; } };
        line("R17f resumed=" + new SetupRunner().resume(h17f) + " end=" + at17f[0]);
        // 18. a fresh install signed with another key is refused
        SetupEngineRun.FakeTv t18 = SetupEngineRun.tv(); t18.installed.remove("sa.urtv.screensaver"); SetupEngineRun.Mem m18 = new SetupEngineRun.Mem(); Host h18 = new Host(t18, m18);
        h18.apkSig = "ef".repeat(32);
        SetupRunner r18 = new SetupRunner();
        go(r18, h18, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String st18 = states(r18);
        line("R18 " + st18.substring(st18.indexOf("install-saver:"), st18.indexOf(",", st18.indexOf("install-saver:"))) + " saverInstalled=" + t18.installed.contains("sa.urtv.screensaver") + " recorded=" + SetupEngine.ledgerNames(m18.get("installed-by-us.txt")).contains("sa.urtv.screensaver"));
        // 20. no extras
        SetupEngineRun.FakeTv t20 = SetupEngineRun.tv(); t20.installed.remove("sa.urtv.screensaver"); SetupEngineRun.Mem m20 = new SetupEngineRun.Mem(); Host h20 = new Host(t20, m20);
        SetupRunner.Options o20 = new SetupRunner.Options(); o20.extras = false;
        SetupRunner r20 = new SetupRunner();
        go(r20, h20, SetupRunner.Kind.FULL, o20);
        String st20 = states(r20);
        line("R20 " + st20.substring(st20.indexOf("extras:"), st20.indexOf(",", st20.indexOf("extras:"))) + " downloads=" + h20.downloads.size());
        // 20b. 4.3 «تطبيقات مقترحة»: only TV Bro ticked (and a store app's id, which the setup never installs): TV Bro alone is fetched and installed
        SetupEngineRun.FakeTv t20b = SetupEngineRun.tv(); SetupEngineRun.Mem m20b = new SetupEngineRun.Mem(); Host h20b = new Host(t20b, m20b);
        SetupRunner.Options o20b = new SetupRunner.Options(); o20b.picks = new ArrayList<>(java.util.Arrays.asList("tvbro", "vlc"));
        SetupRunner r20b = new SetupRunner();
        go(r20b, h20b, SetupRunner.Kind.FULL, o20b);
        String st20b = states(r20b);
        line("R20b " + st20b.substring(st20b.indexOf("extras:"), st20b.indexOf(",", st20b.indexOf("extras:"))) + " github=" + h20b.downloads.stream().filter(u -> !u.contains("tshi-dev")).collect(java.util.stream.Collectors.toList())
            + " tvbro=" + t20b.installed.contains("com.phlox.tvwebbrowser") + " smarttube=" + t20b.installed.contains("org.smarttube.stable") + " vlc=" + t20b.installed.contains("org.videolan.vlc"));
        for (int lateBy : new int[] {12, 1000}) {   // R-1037: the TV still compiles our apps while it is asked to install one
            SetupEngineRun.FakeTv tl = SetupEngineRun.tv(); Host hl = new Host(tl, new SetupEngineRun.Mem()); hl.lateBy = lateBy;
            SetupRunner.Options ol = new SetupRunner.Options(); ol.picks = new ArrayList<>(java.util.Arrays.asList("tvbro"));
            SetupRunner rl = new SetupRunner();
            go(rl, hl, SetupRunner.Kind.FULL, ol);
            String stl = states(rl);
            line("R20late" + lateBy + " " + stl.substring(stl.indexOf("extras:"), stl.indexOf(",", stl.indexOf("extras:"))) + " tvbro=" + tl.installed.contains("com.phlox.tvwebbrowser") + " end=" + stl.substring(stl.indexOf("report:")));
        }
        // 20c. nothing ticked: no extras at all
        SetupEngineRun.FakeTv t20c = SetupEngineRun.tv(); SetupEngineRun.Mem m20c = new SetupEngineRun.Mem(); Host h20c = new Host(t20c, m20c);
        SetupRunner.Options o20c = new SetupRunner.Options(); o20c.picks = new ArrayList<>(); o20c.extras = false;
        SetupRunner r20c = new SetupRunner();
        go(r20c, h20c, SetupRunner.Kind.FULL, o20c);
        String st20c = states(r20c);
        line("R20c " + st20c.substring(st20c.indexOf("extras:"), st20c.indexOf(",", st20c.indexOf("extras:"))) + " github=" + h20c.downloads.stream().filter(u -> !u.contains("tshi-dev")).count());
        // 21. the start screen: after the precheck the run reads what it would change (nothing changed yet) and waits for «ابدأ»
        SetupEngineRun.FakeTv t21 = SetupEngineRun.tv(); t21.installed.remove("sa.urtv.screensaver"); SetupEngineRun.Mem m21 = new SetupEngineRun.Mem(); Host h21 = new Host(t21, m21);
        final int[] changesAtPlan = {-1};
        final SetupRunner r21 = new SetupRunner();
        r21.setListener(() -> { if (r21.awaitingConfirm() && changesAtPlan[0] < 0) changesAtPlan[0] = changes(t21); });
        h21.r = r21;
        r21.start(SetupRunner.Kind.FULL, new SetupRunner.Options(), h21);
        int sw = 0;
        for (String p : SetupEngine.filterSafe(SetupLists.SAFE)) if (t21.installed.contains(p) && !"com.tcl.bi".equals(p)) sw++;
        final int safeWant = sw;
        SetupRunner.Preview p21 = h21.seen;
        List<String> plan21 = SetupRunner.planLines(p21);
        line("R21 plan=" + (p21 != null) + " safe=" + (p21.safe == safeWant) + " saver=" + p21.saverInstalled + " homeOurs=" + p21.homeOurs + " wifiAsk=" + p21.wifiAsk
            + " changesBefore=" + changesAtPlan[0] + " asked=" + (h21.confirmSleeps > 0) + " line=" + plan21.stream().anyMatch(x -> x.startsWith("نوقف " + safeWant + " تطبيقاً"))
            + " saverLine=" + plan21.stream().anyMatch(x -> x.startsWith("نثبّت شاشة التوقف")) + " " + states(r21).equals(FULLDONE(r21)));
        // 22. «إلغاء» at the start screen, and no answer for ten minutes: the run ends, not one change, nothing to resume, the key let go
        SetupEngineRun.FakeTv t22 = SetupEngineRun.tv(); SetupEngineRun.Mem m22 = new SetupEngineRun.Mem(); Host h22 = new Host(t22, m22); h22.answer = false;
        SetupRunner r22 = new SetupRunner();
        go(r22, h22, SetupRunner.Kind.FULL, new SetupRunner.Options());
        SetupEngineRun.FakeTv t22b = SetupEngineRun.tv(); Host h22b = new Host(t22b, new SetupEngineRun.Mem()); h22b.answer = null;
        SetupRunner r22b = new SetupRunner();
        go(r22b, h22b, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R22 " + states(r22).replace("precheck:SKIPPED,", "").matches("([a-z-]+:SKIPPED,?)+") + " changes=" + changes(t22) + "/" + changes(t22b) + " end=" + r22.end().text.equals(SetupRunner.NOT_STARTED)
            + "/" + r22b.end().text.equals(SetupRunner.NOT_STARTED) + " bad=" + r22.end().bad + " waited=" + h22b.confirmSleeps + " resumable=" + SetupRunner.resumable(m22) + " finished=" + h22.finished + h22b.finished);
        // 23. the prompt gets no answer: after 20 s the notice line, then the old «not accepted» sentence with the restart advice; nothing ran
        SetupEngineRun.FakeTv t23 = SetupEngineRun.tv(); Host h23 = new Host(t23, new SetupEngineRun.Mem()); h23.promptSilent = true;
        SetupRunner r23 = new SetupRunner();
        go(r23, h23, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R23 late=" + h23.late + " said=" + h23.lateLines.contains(SetupRunner.PROMPT_LATE) + " end=" + r23.end().text.contains("أعد تشغيل التلفزيون") + " bad=" + r23.end().bad
            + " lateAfter=" + r23.promptLate() + " changes=" + changes(t23) + " holds=" + r23.running());
        // 23b. the screensaver steps aside exactly while a run goes (SetupHold reads the runner)
        SetupRunner hold = SetupRunner.get();
        hold.resetForTest();
        Host h23b = new Host(SetupEngineRun.tv(), new SetupEngineRun.Mem()); h23b.inline = false;
        boolean idle = SetupHold.on();
        go(hold, h23b, SetupRunner.Kind.FULL, new SetupRunner.Options());
        boolean holding = SetupHold.on();
        h23b.held.get(0).run();
        line("R23b " + idle + " " + holding + " " + SetupHold.on());
        hold.resetForTest();
        // 24. the setup wizard owns the saved Wi-Fi: the run pauses before the home switch (nothing of it done), the person is asked once, the key stays
        SetupEngineRun.FakeTv t24 = SetupEngineRun.tv(); t24.wizardAnswersHome = true; t24.wizardOwnsWifi = true;
        StepMem m24 = new StepMem(); Host h24 = new Host(t24, m24);
        SetupRunner r24 = new SetupRunner();
        go(r24, h24, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String st24 = states(r24);
        line("R24 wifi=" + r24.end().wifi + " bad=" + r24.end().bad + " ask=" + r24.end().text.contains("انسَ الشبكة") + " home=" + st24.substring(st24.indexOf("home:"), st24.indexOf(",", st24.indexOf("home:")))
            + " beforeHomeDone=" + st24.substring(0, st24.indexOf("home:")).replaceAll("[a-z-]+:DONE,", "").isEmpty() + " roleAdds=" + t24.count("cmd role add-role-holder")
            + " stockOff=" + t24.off.contains("com.google.android.apps.tv.launcherx") + " wizardOff=" + t24.off.contains("com.google.android.tungsten.setupwraith")
            + " asked=" + m24.get("wifi-ask.txt").startsWith("asked ") + " await=" + SetupRunner.awaitingWifi(m24) + " keyKept=" + SetupRunner.awaiting(m24) + " autoBoot=" + SetupRunner.awaitingRestart(m24));
        // 25. the person forgot the network and joined it again (it moved to Settings): «كمّل» resumes at the switch, in the safe order
        t24.wizardOwnsWifi = false; t24.savedNetworks = 2;
        SetupRunner r25 = new SetupRunner();
        SetupRunner.Start s25 = go(r25, h24, SetupRunner.Kind.FULL, new SetupRunner.Options());
        int iWiz = t24.log.indexOf("pm disable-user --user 0 com.google.android.tungsten.setupwraith"), iWifi = t24.log.lastIndexOf("cmd wifi status 2> /dev/null; echo W_END; cmd wifi list-networks 2> /dev/null; echo L_END");
        int iStart = indexStarting(t24.log, "am start -W"), iStock = t24.log.indexOf("pm disable-user --user 0 com.google.android.apps.tv.launcherx"), iRole = indexStarting(t24.log, "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home");
        line("R25 " + s25 + " " + states(r25).equals(FULLDONE(r25)) + " order=" + (iWiz >= 0 && iWiz < iWifi && iWifi < iStart && iStart < iStock && iStock < iRole) + " steps=" + m24.steps
            + " journal=" + new SetupEngine(t24, m24, x -> { }, h24.dead, ms -> { }, "").journal("state") + " home=" + t24.home() + " askCleared=" + m24.get("wifi-ask.txt").isEmpty()
            + " wifi=" + t24.wifiConnected + "/" + t24.savedNetworks + " asks=" + count(r25.linesSince(0), "انسَ الشبكة") + " keyLetGo=" + !SetupRunner.awaiting(m24));
        // 26. safe order, but the Wi-Fi went with the wizard: everything back (the wizard on, the stock home never off), said in red, never this order again
        SetupEngineRun.FakeTv t26 = SetupEngineRun.tv(); t26.wizardAnswersHome = true; t26.wizardOwnsWifi = true; t26.wifiGoesWithWizard = true;
        StepMem m26 = new StepMem(); Host h26 = new Host(t26, m26);
        go(new SetupRunner(), h26, SetupRunner.Kind.FULL, new SetupRunner.Options());
        t26.wizardOwnsWifi = false;
        SetupRunner r26 = new SetupRunner();
        go(r26, h26, SetupRunner.Kind.FULL, new SetupRunner.Options());
        java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("out"), "report26.md"), m26.get("report.md").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String st26 = states(r26);
        line("R26 home=" + st26.substring(st26.indexOf("home:"), st26.indexOf(",", st26.indexOf("home:"))) + " stockEverOff=" + t26.log.contains("pm disable-user --user 0 com.google.android.apps.tv.launcherx")
            + " wizardOn=" + !t26.off.contains("com.google.android.tungsten.setupwraith") + " roleBack=" + t26.roleHolder + " journal=" + new SetupEngine(t26, m26, x -> { }, h26.dead, ms -> { }, "").journal("state")
            + " steps=" + m26.steps + " never=" + m26.get("wifi-ask.txt").contains("wifi-changed") + " disarmed=" + (h26.dead.disarmed > 0) + " said=" + count(r26.linesSince(0), "الواي فاي ما بقي كما كان"));
        // 27. safe order, but our home does not come up in front when started: put back, the stock home never off, «تُرك» (not an error)
        SetupEngineRun.FakeTv t27 = SetupEngineRun.tv(); t27.wizardAnswersHome = true; t27.wizardOwnsWifi = true; t27.homeNotInFront = true;
        StepMem m27 = new StepMem(); Host h27 = new Host(t27, m27);
        go(new SetupRunner(), h27, SetupRunner.Kind.FULL, new SetupRunner.Options());
        t27.wizardOwnsWifi = false;
        SetupRunner r27 = new SetupRunner();
        go(r27, h27, SetupRunner.Kind.FULL, new SetupRunner.Options());
        java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("out"), "report27.md"), m27.get("report.md").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String st27 = states(r27);
        line("R27 home=" + st27.substring(st27.indexOf("home:"), st27.indexOf(",", st27.indexOf("home:"))) + " stockEverOff=" + t27.log.contains("pm disable-user --user 0 com.google.android.apps.tv.launcherx")
            + " wizardOn=" + !t27.off.contains("com.google.android.tungsten.setupwraith") + " journal=" + new SetupEngine(t27, m27, x -> { }, h27.dead, ms -> { }, "").journal("state") + " steps=" + m27.steps);
        // 28. the person did not forget the network («كمّل» anyway): asked 3 times in all (4.3.8), then not asked again, the switch as before with the wizard left on
        SetupEngineRun.FakeTv t28 = SetupEngineRun.tv(); t28.wizardAnswersHome = true; t28.wizardOwnsWifi = true;
        StepMem m28 = new StepMem(); Host h28 = new Host(t28, m28);
        go(new SetupRunner(), h28, SetupRunner.Kind.FULL, new SetupRunner.Options());
        go(new SetupRunner(), h28, SetupRunner.Kind.FULL, new SetupRunner.Options());   // 4.3.8: asked again (2 of 3)
        go(new SetupRunner(), h28, SetupRunner.Kind.FULL, new SetupRunner.Options());   // and again (3 of 3)
        SetupRunner r28 = new SetupRunner();
        go(r28, h28, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R28 " + (r28.end().wifi ? "paused-again" : "went-on") + " wizardEverOff=" + t28.log.contains("pm disable-user --user 0 com.google.android.tungsten.setupwraith")
            + " steps=" + m28.steps + " said=" + count(r28.linesSince(0), "ما زالت تتبع وسيط الإعداد") + " " + states(r28).equals(FULLDONE(r28)));
        // 29. a TV with only the home app (Downloader, one code), a TCL: the full run in order end to end, the screensaver downloaded, checked and
        //     installed, auto-start for both apps; then the undo: the TV as it was, what the run installed removed, this app kept
        SetupEngineRun.FakeTv t29 = SetupEngineRun.tv(); t29.installed.remove("sa.urtv.screensaver"); t29.maker = "TCL"; t29.autoStartOps = true;
        t29.settings.put("global/window_animation_scale", "1.0"); t29.settings.put("global/transition_animation_scale", "1.0"); t29.settings.put("global/animator_duration_scale", "1.0");
        String before29 = SetupEngineRun.snapshot(t29) + "|" + t29.bucket + "|" + new java.util.TreeSet<>(t29.installed);
        SetupEngineRun.Mem m29 = new SetupEngineRun.Mem(); Host h29 = new Host(t29, m29);
        SetupRunner r29 = new SetupRunner();
        go(r29, h29, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String order29 = String.join(",", startedOrder(m29.get("steps.log")));
        String during29 = t29.installed.contains("sa.urtv.screensaver") + "/" + t29.settings.get("secure/screensaver_components") + "/" + t29.appops.get("sa.urtv.screensaver/AUTO_START")
            + "/" + t29.appops.get("sa.urtv.home/ASSOC_START") + "/" + t29.home();
        SetupRunner r29u = new SetupRunner();
        go(r29u, h29, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R29 " + states(r29).equals(FULLDONE(r29)) + " order=" + order29.equals(String.join(",", SetupRunner.ids(SetupRunner.plan(SetupRunner.Kind.FULL)))) + " during=" + during29
            + " downloads=" + h29.downloads.get(0).endsWith("/apk-latest/urtv-screensaver.apk") + " " + states(r29u) + " same=" + (SetupEngineRun.snapshot(t29) + "|" + t29.bucket + "|" + new java.util.TreeSet<>(t29.installed)).equals(before29)
            + " home=" + t29.home() + " self=" + t29.installed.contains("sa.urtv.home"));
        // 30. the same, end to end over the real ADB client and a fake adbd (the framing, the RSA key, the prompt once, `exec:` streaming): «السماح دائماً»
        //     once, the full run, then the undo on a second connection with no second prompt
        SetupEngineRun.FakeTv t30 = SetupEngineRun.tv(); t30.installed.remove("sa.urtv.screensaver");
        String before30 = SetupEngineRun.snapshot(t30) + "|" + new java.util.TreeSet<>(t30.installed);
        AdbClientRun.FakeAdbd adbd = new AdbClientRun.FakeAdbd("accept");
        adbd.tv = t30::run;
        adbd.installed = bytes -> t30.installed.add(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
        java.security.KeyPair key = AdbClientRun.newKey();
        SetupEngineRun.Mem m30 = new SetupEngineRun.Mem();
        Host h30 = new Host(t30, m30) {
            @Override public SetupRunner.Session open(int approvalMs, AdbClient.Approval approval, SetupEngine.Out out) throws IOException {
                opens++;
                final AdbClient adb = AdbClient.connect("127.0.0.1", adbd.port(), key, 34, 5000, approval, AdbClientRun.B64);
                final SetupEngine e = new SetupEngine(adb::run, store, out, dead, ms -> { }, "2026-11-02 12:00:00");
                return new SetupRunner.Session() {
                    public SetupEngine engine() { return e; }
                    public SetupEngine.Shell shell() { return adb::run; }
                    public String exec(String command, java.io.InputStream data, long size) throws IOException { execs.add(command); return adb.exec(command, data, size); }
                    public void close() { adb.close(); }
                };
            }
        };
        SetupRunner r30 = new SetupRunner();
        go(r30, h30, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String full30 = states(r30), saver30 = t30.installed.contains("sa.urtv.screensaver") + "/" + t30.settings.get("secure/screensaver_components") + "/" + t30.home();
        int promptsAfterRun = adbd.prompts.get();
        SetupRunner r30u = new SetupRunner();
        go(r30u, h30, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R30 " + full30.equals(FULLDONE(r30)) + " " + saver30 + " execs=" + h30.execs.size() + " prompts=" + promptsAfterRun + "/" + adbd.prompts.get() + " " + states(r30u)
            + " same=" + (SetupEngineRun.snapshot(t30) + "|" + new java.util.TreeSet<>(t30.installed)).equals(before30) + " shellCmds=" + (adbd.commands.size() > 100));
        // 31. a measurement command that hangs (4.2: «قياس الذاكرة قبل» looked stuck): with the TV's toybox timeout it is cut and the run goes on;
        // without one the read times out, the step says «ما قدرنا نقيس، ومشينا بدونه.» and the run still goes on; a low-memory TV is not asked for the whole system's meminfo
        for (String mode : new String[] {"limit", "nolimit", "lowram"}) {
            SetupEngineRun.FakeTv t31 = SetupEngineRun.tv(); t31.installed.remove("sa.urtv.screensaver");
            SetupEngineRun.Mem m31 = new SetupEngineRun.Mem();
            final List<String> sent31 = new ArrayList<>();
            Host h31 = new Host(t31, m31) {
                @Override public SetupRunner.Session open(int approvalMs, AdbClient.Approval approval, SetupEngine.Out out) throws IOException {
                    final SetupRunner.Session base = super.open(approvalMs, approval, out);
                    final SetupEngine.Shell sh = cmd -> {
                        sent31.add(cmd);
                        if (cmd.startsWith("toybox timeout 2 true")) return new AdbClient.Result(mode.equals("nolimit") ? "" : "limit=yes\n", 0);
                        if (cmd.contains("dumpsys meminfo |")) {   // the whole system's meminfo never answers on this TV
                            if (cmd.contains("toybox timeout -s 9 " + SetupMeasure.COMMAND_LIMIT_S + " dumpsys meminfo |")) return new AdbClient.Result(cmd.contains("== android") ? "== android\n" : "== biggest\n", 0);
                            throw new java.net.SocketTimeoutException("Read timed out");
                        }
                        String plain = cmd.replace("toybox timeout -s 9 " + SetupMeasure.COMMAND_LIMIT_S + " ", "");
                        AdbClient.Result r = t31.run(plain);
                        if (mode.equals("lowram") && plain.contains("grep -E 'MemTotal")) return new AdbClient.Result(r.output.replace("2048000", "903000"), r.code);
                        return r;
                    };
                    return new SetupRunner.Session() {
                        public SetupEngine engine() { return base.engine(); }
                        public SetupEngine.Shell shell() { return sh; }
                        public String exec(String command, java.io.InputStream data, long size) throws IOException { return base.exec(command, data, size); }
                        public void close() { base.close(); }
                    };
                }
            };
            SetupRunner r31 = new SetupRunner();
            go(r31, h31, SetupRunner.Kind.FULL, new SetupRunner.Options());
            int bounded = 0, unbounded = 0, sysMem = 0;
            for (String c : sent31) {
                if (c.contains("toybox timeout -s 9 " + SetupMeasure.COMMAND_LIMIT_S + " dumpsys")) bounded++;
                else if (c.contains("dumpsys meminfo")) unbounded++;
                if (c.contains("dumpsys meminfo |")) sysMem++;
            }
            String ram = m31.get("ram-before.txt") == null ? "" : m31.get("ram-before.txt");
            line("R31" + mode + " " + states(r31) + " bad=" + (r31.end() != null && r31.end().bad) + " said=" + count(r31.linesSince(0), SetupMeasure.FAILED)
                + " bounded=" + (bounded > 0) + " unbounded=" + unbounded + " sysMeminfo=" + sysMem + " skipped=" + ram.contains(SetupMeasure.LOW_RAM_SKIP)
                + " timeout=" + t31.settings.getOrDefault("system/screen_off_timeout", "null") + " row=" + (m31.get("summary.md") != null && m31.get("summary.md").contains("| before |")));
        }
        // 32. the restart for the measurement: this app runs on the TV it restarts and is killed as it goes down, so what is on disk when `reboot` is
        // sent is all the TV's start has. 4.2 wrote «await=restart» only after `reboot` came back (never, on a real TV): the run never went on.
        SetupEngineRun.FakeTv t32 = SetupEngineRun.tv(); t32.installed.remove("sa.urtv.screensaver"); t32.adbPort = "5555";
        SetupEngineRun.Mem m32 = new SetupEngineRun.Mem();
        final SetupEngineRun.Mem disk32 = new SetupEngineRun.Mem(null);   // empty until the app dies
        final boolean[] saidFirst = {false};
        final SetupRunner[] cur32 = new SetupRunner[1];
        Host h32 = new Host(t32, m32) {
            @Override public SetupRunner.Session open(int approvalMs, AdbClient.Approval approval, SetupEngine.Out out) throws IOException {
                final SetupRunner.Session base = super.open(approvalMs, approval, out);
                final SetupEngine.Shell sh = cmd -> {
                    if (cmd.equals("reboot") && disk32.files.isEmpty()) disk32.files.putAll(store.files);   // the app dies here: the disk as it is now
                    return base.shell().run(cmd);
                };
                return new SetupRunner.Session() {
                    public SetupEngine engine() { return base.engine(); }
                    public SetupEngine.Shell shell() { return sh; }
                    public String exec(String command, java.io.InputStream data, long size) throws IOException { return base.exec(command, data, size); }
                    public void close() { base.close(); }
                };
            }
            @Override public void sleep(int ms) {
                if (ms == SetupMeasure.PACKAGE_SETTLE_MS && cur32[0] != null && count(cur32[0].linesSince(0), "نعيد تشغيل التلفزيون") > 0) saidFirst[0] = true;
                super.sleep(ms);
            }
        };
        SetupRunner r32 = new SetupRunner(); cur32[0] = r32;
        SetupRunner.Options o32 = new SetupRunner.Options(); o32.fullMeasure = true;   // 4.4: the full measure asked for
        go(r32, h32, SetupRunner.Kind.FULL, o32);
        boolean resumes = SetupRunner.awaitingRestart(disk32);
        t32.bootId = "boot-2";
        SetupEngineRun.Mem after32 = new SetupEngineRun.Mem(); after32.files.putAll(disk32.files);
        Host h32b = new Host(t32, after32);
        SetupRunner r32b = new SetupRunner();
        boolean resumed = SetupRunner.awaitingRestart(after32) && resume(r32b, h32b);
        String st32 = states(r32b);
        line("R32 resumesAtBoot=" + resumes + " saidBeforeWait=" + saidFirst[0] + " resumed=" + resumed + " " + st32.substring(0, st32.indexOf(",grants"))
            + " kinds=[" + (after32.get("measure-kinds.txt") == null ? "" : after32.get("measure-kinds.txt").trim().split("\n")[0]) + "]");
        // 33 (4.3.3). the TV's adb drops in the precheck (a Skyworth on Android 14, three times): a new connection, the step again, the run goes on to the end
        SetupEngineRun.FakeTv t33 = SetupEngineRun.tv(); SetupEngineRun.Mem m33 = new SetupEngineRun.Mem(); Host h33 = new Host(t33, m33);
        h33.dropOn = "getprop"; h33.drops = 1;
        SetupRunner r33 = new SetupRunner();
        go(r33, h33, SetupRunner.Kind.FULL, new SetupRunner.Options());
        StringBuilder said33 = new StringBuilder(); for (SetupRunner.Line l : r33.linesSince(0)) said33.append(l.text).append('\n');
        line("R33 opens=" + h33.opens + " done=" + states(r33).equals(FULLDONE(r33)) + " said=" + said33.toString().contains(SetupRunner.RECONNECT_LINE)
            + " stamped=" + (m33.get(SetupReport.STEPS) != null && m33.get(SetupReport.STEPS).contains("reconnect precheck (the connection)")) + " bad=" + r33.end().bad);
        // 33b. it keeps dropping: twice again at most, then it stops as before (nothing was done before the first step ended, so there is nothing to continue: 4.3.9; a cut in a later step keeps the pointer, R10)
        SetupEngineRun.Mem m33b = new SetupEngineRun.Mem(); Host h33b = new Host(SetupEngineRun.tv(), m33b); h33b.dropOn = "getprop"; h33b.drops = 99;
        SetupRunner r33b = new SetupRunner();
        go(r33b, h33b, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R33b opens=" + h33b.opens + " bad=" + r33b.end().bad + " pointer=" + SetupRunner.resumable(m33b) + " boot=" + SetupRunner.cutByRestart(m33b));
        // 33c. a drop in the home switch (not a step to run twice) is never run again by itself
        SetupEngineRun.FakeTv t33c = SetupEngineRun.tv(); SetupEngineRun.Mem m33c = new SetupEngineRun.Mem(); Host h33c = new Host(t33c, m33c);
        h33c.dropOn = "cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home"; h33c.drops = 1;
        SetupRunner r33c = new SetupRunner();
        go(r33c, h33c, SetupRunner.Kind.FULL, new SetupRunner.Options());
        line("R33c " + !states(r33c).contains("home:DONE") + " reconnects=" + (m33c.get(SetupReport.STEPS) != null && m33c.get(SetupReport.STEPS).contains("reconnect home")));
        // 34 (4.3.3). a restart nobody asked for cut a run in the middle (live=1, no await): the boot resumes it, twice at most; a run that ended is never resumed by a boot
        SetupEngineRun.Mem m34 = new SetupEngineRun.Mem();
        m34.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=tweaks\nphase=started\ntime=" + System.currentTimeMillis() + "\nlive=1\ns.precheck=DONE\t\ns.backup=DONE\t\n");
        boolean b1 = SetupRunner.resumeAtBoot(m34), b2 = SetupRunner.resumeAtBoot(m34), b3 = SetupRunner.resumeAtBoot(m34);
        SetupEngineRun.Mem m34e = new SetupEngineRun.Mem();
        m34e.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=tweaks\nphase=started\ntime=" + System.currentTimeMillis() + "\ns.precheck=DONE\t\n");
        SetupEngineRun.Mem m34w = new SetupEngineRun.Mem();
        m34w.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=1\nat=home\nphase=paused\ntime=" + System.currentTimeMillis() + "\nawait=wifi\n");
        line("R34 " + b1 + " " + b2 + " " + b3 + " keyKept=" + SetupRunner.awaiting(m34e) + "/" + SetupRunner.awaiting(new SetupEngineRun.Mem()) + " ended=" + SetupRunner.resumeAtBoot(m34e) + " wifi=" + SetupRunner.resumeAtBoot(m34w));
        // 34b. the resumed run goes on from its pointer to the end
        SetupEngineRun.FakeTv t34 = SetupEngineRun.tv(); SetupEngineRun.Mem m34r = new SetupEngineRun.Mem(); Host h34 = new Host(t34, m34r);
        m34r.put(SetupRunner.STATE_FILE, "kind=FULL\nextras=0\nat=tweaks\nphase=started\ntime=" + System.currentTimeMillis() + "\nlive=1\nauto=1\ns.precheck=DONE\t\ns.backup=DONE\t\ns.keep=DONE\t\ns.before=DONE\t\ns.grants=DONE\t\ns.safe=DONE\t\ns.community=DONE\t\n");
        boolean at34 = SetupRunner.resumeAtBoot(m34r);
        SetupRunner r34 = new SetupRunner();
        boolean res34 = resume(r34, h34);
        String st34 = states(r34);
        line("R34b " + at34 + " " + res34 + " " + st34.substring(st34.indexOf("tweaks:"), st34.indexOf(",", st34.indexOf("tweaks:"))) + " home=" + st34.substring(st34.indexOf("home:"), st34.indexOf(",", st34.indexOf("home:"))) + " cleared=" + m34r.get(SetupRunner.STATE_FILE).isEmpty());
        SetupEngine.KEEP_STOCK_ON = true;   // 4.4: the switch of today (the stock home stays on)
        // 35 (4.4). a Google TV whose launcherx keeps the Home key whatever the role says: «جهّز كل شي» installs «إضافات تلفزيونك», turns it on over the TV's adb, and the Home key is checked the person's way
        SetupEngineRun.FakeTv t35 = SetupEngineRun.tv(); t35.refuseSwitch = true; SetupEngineRun.Mem m35 = new SetupEngineRun.Mem(); Host h35 = new Host(t35, m35);
        SetupRunner r35 = new SetupRunner();
        go(r35, h35, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String st35 = states(r35);
        if (System.getProperty("debug35") != null) for (SetupRunner.Line l : r35.linesSince(0)) System.out.println("L35 " + l.text);
        line("R35 " + st35.substring(st35.indexOf("home:"), st35.indexOf(",", st35.indexOf("home:"))) + " extras=" + t35.installed.contains("sa.urtv.extras")
            + " listed=" + t35.settings.getOrDefault("secure/enabled_accessibility_services", "").contains("ExtrasA11yService") + " switch=" + t35.settings.get("secure/accessibility_enabled")
            + " role=" + t35.roleHolder + " stockOff=" + t35.off.contains(t35.stockPkg) + " wizardOff=" + t35.off.contains("com.google.android.tungsten.setupwraith")
            + " fails=" + (m35.get(HomeFails.FILE) == null ? "none" : m35.get(HomeFails.FILE).trim()) + " reportHome=" + homeLine(m35.get(SetupReport.FILE)) + " safety=" + h35.dead.armed + "/" + h35.dead.disarmed);
        // 35b. the TV refuses the first bind (TclAppBoot): the list off and on again, then it binds
        SetupEngineRun.FakeTv t35b = SetupEngineRun.tv(); t35b.refuseSwitch = true; t35b.refuseBinds = 1; SetupEngineRun.Mem m35b = new SetupEngineRun.Mem(); Host h35b = new Host(t35b, m35b);
        SetupRunner r35b = new SetupRunner();
        go(r35b, h35b, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String st35b = states(r35b);
        line("R35b " + st35b.substring(st35b.indexOf("home:"), st35b.indexOf(",", st35b.indexOf("home:"))) + " puts=" + t35b.extrasListPuts);
        line("R35w told=" + h35b.wanted + " back=" + t35b.count("am start --activity-reorder-to-front -n sa.urtv.home/.setup.SetupActivity"));
        // 35c. it never binds: said plainly, the stock home given Home back (never turned off), counted; the rest of the run done
        SetupEngineRun.FakeTv t35c = SetupEngineRun.tv(); t35c.refuseSwitch = true; t35c.refuseBinds = 99; SetupEngineRun.Mem m35c = new SetupEngineRun.Mem(); Host h35c = new Host(t35c, m35c);
        SetupRunner r35c = new SetupRunner();
        go(r35c, h35c, SetupRunner.Kind.FULL, new SetupRunner.Options());
        String st35c = states(r35c);
        StringBuilder said35c = new StringBuilder(); for (SetupRunner.Line l : r35c.linesSince(0)) said35c.append(l.text).append('\n');
        line("R35c " + st35c.substring(st35c.indexOf("home:"), st35c.indexOf(",", st35c.indexOf("home:"))) + " said=" + said35c.toString().contains("ما قدرنا نخلي زر الرئيسية يفتح تلفزيونك على هذا التلفزيون")
            + " role=" + t35c.roleHolder + " stockOff=" + t35c.off.contains(t35c.stockPkg) + " fails=" + m35c.get(HomeFails.FILE).trim() + " after=" + st35c.contains("after:DONE") + " reportHome=" + homeLine(m35c.get(SetupReport.FILE)) + " safety=" + h35c.dead.armed + "/" + h35c.dead.disarmed);
        // 35d. «تراجع» after 35: the add-on's service leaves the list (the TV had none: the switch back as it was)
        SetupRunner r35d = new SetupRunner();
        go(r35d, h35, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R35d " + states(r35d) + " listed=" + t35.settings.getOrDefault("secure/enabled_accessibility_services", "none") + " switch=" + t35.settings.getOrDefault("secure/accessibility_enabled", "none"));
        // 35f. R-1934 (a Skyworth): Home opens ours today, but this TV takes it back at its next start: the setup itself turns the add-on on. 35g: it cannot be downloaded, 35h: it never binds: the home step stays done. 35i: another TV: nothing of it
        for (String kx : new String[] {"f", "g", "h", "i", "j"}) {
            SetupEngineRun.FakeTv tv35 = SetupEngineRun.tv(); SetupEngineRun.Mem m35x = new SetupEngineRun.Mem(); Host hx = new Host(tv35, m35x);
            hx.googleStart = !"i".equals(kx); hx.noExtras = "g".equals(kx) || "j".equals(kx); if ("j".equals(kx)) { hx.foreign = true; tv35.installed.add("sa.urtv.extras"); } if ("h".equals(kx)) tv35.refuseBinds = 99;
            SetupRunner rx = new SetupRunner();
            go(rx, hx, SetupRunner.Kind.FULL, new SetupRunner.Options());
            String stx = states(rx); StringBuilder saidx = new StringBuilder(); for (SetupRunner.Line l : rx.linesSince(0)) saidx.append(l.text).append('\n');
            String one = "R35" + kx + " " + stx.substring(stx.indexOf("home:"), stx.indexOf(",", stx.indexOf("home:"))) + " bound=" + tv35.extrasBound() + " role=" + tv35.roleHolder + " stockOff=" + tv35.off.contains(tv35.stockPkg)
                + " said=" + saidx.toString().contains(SetupRunner.HOLDS) + " told=" + hx.wanted + " after=" + stx.contains("after:DONE");
            line("R35" + kx + "u open=" + String.valueOf(m35x.get(SetupRunner.UNBOUND)).trim());
            if ("f".equals(kx)) { SetupRunner u = new SetupRunner(); go(u, hx, SetupRunner.Kind.UNDO, new SetupRunner.Options()); one += " undo=" + states(u) + "/" + tv35.settings.getOrDefault("secure/enabled_accessibility_services", "none"); }
            line(one);
        }
        // 35e. 4.4 (step 88 T8): «تراجع» on a TV whose add-on was turned on elsewhere (dock.sh, an older build: nothing recorded): ours leaves the list, the TV's other service stays; the add-on hears «wanted no»
        SetupEngineRun.FakeTv t35e = SetupEngineRun.tv(); SetupEngineRun.Mem m35e = new SetupEngineRun.Mem(); Host h35e = new Host(t35e, m35e);
        t35e.settings.put("secure/enabled_accessibility_services", "com.example.keys/.Svc:" + sa.urtv.home.ExtrasWords.SERVICE);
        t35e.settings.put("secure/accessibility_enabled", "1");
        m35e.put(SetupEngine.HOME_WANTED, "1");
        SetupRunner r35e = new SetupRunner();
        go(r35e, h35e, SetupRunner.Kind.UNDO, new SetupRunner.Options());
        line("R35e listed=" + t35e.settings.get("secure/enabled_accessibility_services") + " switch=" + t35e.settings.get("secure/accessibility_enabled") + " wanted=" + m35e.get(SetupEngine.HOME_WANTED));
        SetupEngine.KEEP_STOCK_ON = false;
        line("R12 " + states(r12) + " backup=" + m12.get("backup.txt") + " changes=" + (t12.count("pm disable-user") + t12.count("settings put") + t12.count("cmd role add") + t12.count("appops set") + t12.count("pm grant") + t12.count("pm enable"))
            + " " + r12.end().bad + " " + r12.end().text);
    }
}
