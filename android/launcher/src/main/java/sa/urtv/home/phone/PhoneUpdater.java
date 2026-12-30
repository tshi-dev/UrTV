package sa.urtv.home.phone;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import sa.urtv.home.BuildConfig;

/**
 * «تحديث تلفزيوني», the one engine: the TV's own screen (UpdateActivity) and the phone page's button call the same code. check: reads
 * version.txt of the apk-latest release (the one optimize/install.sh uses; the apk-next test release when an agent set `saver.sh updatechannel next`, see UpdateChannel) and decides (UpdateFlow); when there is a newer version and the
 * permission is given, it downloads the APKs and refuses any that is not the same app, not newer, or signed with another certificate than the
 * installed one (UpdateRules.verify), so «available» means every check passed. install: hands the files, the screensaver app first and the
 * launcher last (UpdateOrder), one after the other to Android's own installer (PackageInstaller sessions, their status callbacks): its confirm
 * screen opens on the TV and the owner confirms with the remote. Before the launcher is replaced (this process dies with it) the «update in
 * progress» record is written (UpdateRecords), and the next start of the launcher reads it. Nothing is installed silently, nothing is
 * uninstalled. The approach (download, check the signer, PackageInstaller) is from itsAbdulelah's pull request #10.
 */
public final class PhoneUpdater {
    /** what the screensaver hold waits for during the update (SaverHold) */
    private static final String HOLD = "update install questions";
    public static final String ACTION_RESULT = "sa.urtv.home.PHONE_INSTALL_RESULT";
    private static final String TAG = "UrTVUpdate";

    private static final long STUCK_MS = 10 * 60_000L;   // an install screen nobody answers for ten minutes no longer blocks a new try
    private static String state = "idle", error = "", detail = "", why = "";
    private static int build;
    private static long since;   // SystemClock.elapsedRealtime() (4.3 A5): a TV's wall clock jumps when it first syncs, and «stuck» must not move with it
    private static File dir;      // the downloads' folder, emptied when an update ends however it ends (4.3 A5)
    private static final List<File> ready = new ArrayList<>();           // downloaded and checked, in install order
    private static final List<String> readyPackages = new ArrayList<>();
    private static final List<File> queue = new ArrayList<>();           // still to hand to the installer
    private static final List<String> queuePackages = new ArrayList<>();
    private static String installing = "";                              // the package whose session is open now
    private static int sessionId = -1;                                    // R-1587: Android's number of that session
    private static Intent confirm;                                        // the installer's confirm screen, until its answer
    private static boolean confirmShown, visible;
    private static int asks;                                              // R-1551: how many apps this run installs
    private static int openedInFront;                                     // R-1553 (UpdateAsk.openIn): how often the question was opened from the page in front
    private static long askedAt, openedAt, backAt;                        // elapsedRealtime: the box named the app, the question was opened, the page came to the front
    private static String behind = "";   // R-947: the home is current and these of our apps are not (packages, with commas); «» when the home itself is behind
    private static Runnable listener;

    private PhoneUpdater() { }

    public static synchronized Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        String[] shown = UpdateFlow.shown(state, error, busy(), confirm != null);   // a «waiting» nobody is answering is a failure, not a dead end
        m.put("status", shown[0]);
        if (!shown[1].isEmpty()) m.put("reason", shown[1]);
        if (!detail.isEmpty()) m.put("detail", detail);
        if (!why.isEmpty()) m.put("why", why);
        if (build > 0) m.put("build", (long) build);
        if (!behind.isEmpty()) m.put("behind", behind);
        if (asks > 1 && shown[0].equals("waiting_owner") && !installing.isEmpty()) {
            m.put("at", (long) (asks - queue.size()));
            m.put("of", (long) asks);
        }
        return m;
    }

    /** nobody has asked yet, or the last answer was «nothing newer» (this process may be days old): the page asks by itself when it opens; an error or a found update stays as it is */
    public static synchronized boolean unasked() { return state.equals("idle") || state.equals("uptodate"); }

    /** The screen showing the update wants to hear about changes (any thread); null to stop. */
    public static synchronized void setListener(Runnable r) { listener = r; }

    // ---- what the TV's update screen draws while the files come: read-only counters, they decide nothing
    private static volatile long dlDone, dlTotal, dlAt;
    private static volatile boolean verifying, lineWeak;

    /** the line broke during the download and it waits to go on (R-1670) */
    public static boolean lineWeak() { return lineWeak; }

    /** {bytes received, bytes expected (0: not known), 1 while a file is being checked else 0}: for UpdateActivity's progress bar */
    public static long[] progress() { return new long[] {dlDone, dlTotal, verifying ? 1 : 0}; }

    private static synchronized Runnable listener() { return listener; }

    /** the screen is told of the bytes at most four times a second */
    private static void tickProgress() {
        long now = SystemClock.elapsedRealtime();   // an interval: the monotonic clock (4.3 A5)
        if (now - dlAt < 250) return;
        dlAt = now;
        Runnable r = listener();
        if (r != null) r.run();
    }

    /** The update screen is in front: the installer's confirm screen may be opened from it. */
    public static synchronized void setVisible(boolean v) {
        if (v && !visible) backAt = SystemClock.elapsedRealtime();
        visible = v;
    }

    /** the update screen, or its cover, is what the person sees */
    public static synchronized boolean inFront() { return visible || coverShown; }

    /** an update of this process is on its way: running, or waiting for an answer on Android's question */
    public static synchronized boolean midway() { return busy() || confirm != null; }

    private static void set(String s, String reason, String d) { set(s, reason, d, ""); }

    /** w: the installer's or the check's word for a failure (storage, installer, blocked…), kept for the phone page and the log. */
    private static void set(String s, String reason, String d, String w) {
        Runnable r;
        synchronized (PhoneUpdater.class) {
            state = s;
            error = reason;
            detail = d;
            why = w;
            if (!s.equals("waiting_owner") && !s.equals("downloading")) sa.urtv.home.setup.SaverHold.endIf(HOLD);   // the update's install questions are answered (or it stopped): the screensaver is free
            since = SystemClock.elapsedRealtime();
            r = listener;
        }
        if (r != null) r.run();
    }

    private static boolean busy() {
        return (state.equals("checking") || state.equals("downloading") || state.equals("waiting_owner")) && SystemClock.elapsedRealtime() - since < STUCK_MS;
    }

    /** The word for the state the screen shows. */
    public static synchronized boolean isBusy() { return busy(); }

    // ---- check

    /** The TV's own screen: reads version.txt, and when there is a newer version downloads and checks the files. */
    public static Map<String, Object> check(final Context c) { return check(c, true, false); }

    /** The phone page's «افحص التحديث»: version.txt only, nothing is downloaded until «ثبّت» (install). */
    public static Map<String, Object> checkVersion(final Context c) { return check(c, false, false); }

    /** R-1552, R-1553 «كمّل»: what is left of an update is looked up, downloaded, checked and handed to the installer in one go (the person pressed it). In the middle of one: nothing new begins. */
    public static Map<String, Object> goOn(final Context c) { return midway() ? status() : check(c, true, true); }

    private static Map<String, Object> check(final Context c, final boolean download, final boolean goOn) {
        synchronized (PhoneUpdater.class) {
            if (busy()) return status();
            goingOn = goOn;
            set("checking", "", "");
        }
        final Context app = c.getApplicationContext();
        guarded("tv-update-check", app, () -> prepare(app, download));   // no network was already told by version.txt; anything thrown is something else
        return status();
    }

    /**
     * The release the files come from: the latest, unless an agent set the test channel on the screensaver (UpdateChannel). Read ONCE per check
     * and kept, so the version, the sizes and the files of one run (the check, then the install that follows it) come from the same release even if the
     * channel is changed meanwhile.
     */
    private static volatile String releaseBase = UpdateRules.BASE;

    private static void prepare(Context c, boolean download) throws Exception {
        final boolean goOn = goingOn;
        clearReady();
        // 4.3.4: on the beta the newer of apk-beta and apk-latest (a 404 on beta, or an older beta: the latest release); R-1734, R-1800: UpdateSource
        final Map<String, Version> read = new LinkedHashMap<>();
        UpdateSource source = UpdateChannel.look(c, UpdateChannel.wordNow(c), new UpdateSource.Read() {
            @Override public int build(String release) {
                Version v = readVersion(UpdateRules.baseFor(release) + "version.txt");
                read.put(release, v);
                return v.reached && UpdateRules.assetMissing(v.code) ? UpdateSource.NONE : builtOf(v);
            }
            @Override public Set<String> missing(String release) { return missingOptional(c, UpdateRules.baseFor(release)); }
        });
        String base = UpdateRules.baseFor(source.from);
        Version ver = read.get(source.from);
        releaseBase = base;
        int newest = UpdateRules.buildOf(ver.text);
        synchronized (PhoneUpdater.class) { if (newest > 0) build = newest; }
        UpdateFlow.Verdict v = UpdateFlow.versionRead(ver.reached || validated(c), ver.code, newest, UpdateRules.BETA_BASE.equals(base));   // no apk-beta release yet: nothing newer, not «cannot»
        if (v.result == UpdateFlow.Result.UP_TO_DATE) { set("uptodate", "", ""); return; }
        if (v.result == UpdateFlow.Result.OFFLINE) { set("error", "offline", ""); return; }
        if (v.result == UpdateFlow.Result.CANNOT) { cannot(v.reason); return; }
        Set<String> gone = missingOptional(c, base);
        String late = installedCode(c, UpdateOrder.LAUNCHER) < newest ? "" : late(c, newest, gone);
        if (late.isEmpty()) late = leftOver(c, newest, gone);   // R-1553: the home itself may be what is left
        synchronized (PhoneUpdater.class) { behind = late; }
        v = UpdateFlow.first(newest, lowestInstalled(c, gone), canInstall(c));   // R-288: an add-on whose file this release lacks cannot keep «a newer build» on
        switch (v.result) {
            case OFFLINE: set("error", "offline", ""); return;
            case UP_TO_DATE:
                if (goOn) sa.urtv.home.UpdateFinish.failed(c, newest, "nothing");   // R-1554: the release has nothing for it: not offered again for this build
                set("uptodate", "", "");
                return;
            case NEED_PERMISSION: set("error", "need_permission", ""); return;
            default: break;
        }
        if (!late.isEmpty() && (goOn && UpdateOrder.has(have(c, gone), newest) || installedCode(c, UpdateOrder.LAUNCHER) == newest)) betaAgreed = newest;   // this very build is on the TV: the question was answered then
        if (UpdateFlow.plan(v, download).result == UpdateFlow.Result.FOUND) { set("found", "", ""); return; }
        if (UpdateRules.betaAsks(fromBeta(), newest, betaAgreed)) { set("found", "", ""); return; }   // 4.3.4: a beta build: the TV asks before anything is downloaded
        if (!goOn) { downloadAndVerify(c, false); return; }
        sa.urtv.home.setup.SaverHold.begin(c, sa.urtv.home.setup.SaverHoldRule.UPDATE_MS, HOLD);   // as in install()
        if (downloadAndVerify(c, true)) installNext(c);
    }

    /**
     * Newer, and allowed: what is installed here, how big the files are, is there room, then the files themselves and their checks. thenInstall:
     * the owner already pressed «ثبّت», so the queue starts (the state goes to «waiting_owner») instead of stopping at «available». False when
     * it stopped on an error (already set).
     */
    private static boolean downloadAndVerify(Context c, boolean thenInstall) throws Exception {
        final String base = releaseBase;
        Map<String, Long> installed = new LinkedHashMap<>();
        for (String[] apk : UpdateRules.APKS) if (installedCode(c, apk[0]) >= 0) installed.put(apk[0], installedCode(c, apk[0]));
        Set<String> missing = missingOptional(c, base);   // R-288: an optional file the release does not hold is skipped, not a failure
        for (String pkg : installed.keySet()) if (missing.contains(pkg)) Log.i(TAG, "skipped " + fileOf(pkg) + ": not in this release");
        installed.keySet().retainAll(UpdateRules.wanted(installed.keySet(), missing));
        Long home = installed.get(UpdateOrder.LAUNCHER);
        List<String> order = UpdateOrder.pending(installed, build);   // 4.3.9: only what is behind (an update stopped in the middle goes on with the rest)
        long[] sizes = new long[order.size()];
        long sum = 0;
        boolean known = true;
        for (int i = 0; i < sizes.length; i++) {
            long n = sizeOf(base + fileOf(order.get(i)));
            sizes[i] = n > 0 ? n : UpdateRules.MAX_APK_BYTES;   // unknown: the most a file may be
            sum += Math.max(n, 0);
            known &= n > 0;
        }
        dlDone = 0;
        dlTotal = known ? sum : 0;
        verifying = false;
        File dir = new File(c.getFilesDir(), "phone-update");
        if (!dir.isDirectory() && !dir.mkdirs()) { cannot("storage"); return false; }
        synchronized (PhoneUpdater.class) { PhoneUpdater.dir = dir; }
        clean(dir);
        UpdateFlow.Verdict v = UpdateFlow.room(wifiOrEthernet(c), dir.getUsableSpace(), sizes);
        if (v.result == UpdateFlow.Result.CANNOT) { cannot(v.reason); return false; }

        set("downloading", "", "");
        Map<String, String> verdicts = new LinkedHashMap<>();
        List<File> files = new ArrayList<>();
        List<String> pkgs = new ArrayList<>();
        for (String pkg : order) {
            File f = new File(dir, fileOf(pkg));
            boolean got;
            try {
                got = fetch(base + fileOf(pkg), f);
            } catch (java.io.IOException e) {
                Log.w(TAG, "download failed: " + e);
                got = false;
            }
            if (!got) { clean(dir); cannot(UpdateFlow.fetchFailed().reason, fileOf(pkg)); return false; }   // version.txt was read: this is not «no connection»
            verifying = true;
            String why = verify(c, pkg, f);
            verifying = false;
            verdicts.put(pkg, why);
            if (why == null) { files.add(f); pkgs.add(pkg); }
        }
        v = UpdateFlow.files(verdicts, home != null && home >= build);
        if (v.result != UpdateFlow.Result.AVAILABLE) { clean(dir); sa.urtv.home.UpdateFinish.failed(c, build, v.reason); cannot(v.reason); return false; }
        synchronized (PhoneUpdater.class) {
            ready.clear();
            ready.addAll(files);
            readyPackages.clear();
            readyPackages.addAll(pkgs);
            if (thenInstall) {
                if (!canInstall(c)) { set("error", "need_permission", ""); return false; }
                startQueue();
                return true;
            }
        }
        set("available", "", "");
        return true;
    }

    private static volatile boolean goingOn;   // this check was asked for by «كمّل» (goOn): it does not stop before the installer

    interface Job { void run() throws Exception; }

    /**
     * 4.3 A5: every thread of the update runs behind one barrier: whatever it throws (an Error too: out of memory on an 80 MB copy, a missing
     * class on an old TV) is logged and said as «can't update», the downloads are removed, and the launcher's process is never brought down by it.
     */
    private static void guarded(String name, final Context app, final Job job) {
        Thread t = new Thread(() -> {
            try {
                job.run();
            } catch (Throwable e) {
                Log.w(TAG, name + " failed: " + e);
                cleanDownloads();
                try { cannot(UpdateFlow.crashed().reason); } catch (Throwable ignored) { }
            }
        }, name);
        t.setUncaughtExceptionHandler((th, e) -> Log.w(TAG, name + " uncaught: " + e));   // the barrier's own last line
        t.start();
    }

    /** The downloaded APKs go when the update ends (done, failed, declined): nothing of 80 MB is left on a full TV (4.3 A5). */
    private static void cleanDownloads() {
        File d;
        synchronized (PhoneUpdater.class) { d = dir; }
        if (d != null) clean(d);
    }

    /** The downloaded file of a package in this update, or null. */
    private static synchronized File fileFor(String pkg) {
        if (pkg == null) return null;
        int i = readyPackages.indexOf(pkg);
        return i >= 0 && i < ready.size() ? ready.get(i) : null;
    }

    /** The TV can't update itself: the screen shows the message about the AI assistant. The reason goes to the log. */
    private static void cannot(String why) { cannot(why, ""); }

    /** file: the file that failed, when one did (the screen says «تعذّر تنزيل ملف …»); it goes to the log and the status' «why» */
    private static void cannot(String why, String file) {
        Log.w(TAG, "cannot update: " + why + (file.isEmpty() ? "" : " (" + file + ")"));
        set("error", "cannot", why, file);
    }

    private static String fileOf(String pkg) {
        for (String[] apk : UpdateRules.APKS) if (apk[0].equals(pkg)) return apk[1];
        return "";
    }

    private static synchronized void clearReady() {
        ready.clear();
        readyPackages.clear();
    }

    /** What reading version.txt gave: reached is false only when the connection itself failed (no network). */
    private static final class Version {
        boolean reached;
        int code;
        String text = "";
    }

    /** a version.txt that answered 200: its build, else -1 */
    private static int builtOf(Version v) { return v.reached && v.code == 200 ? UpdateRules.buildOf(v.text) : -1; }

    /** 4.3.4: the update found comes from apk-beta (newer than the latest release): the TV asks before it downloads */
    public static boolean fromBeta() { return UpdateRules.BETA_BASE.equals(releaseBase); }

    private static final String BETA_PREFS = "beta_update";
    private static volatile int betaAgreed = -1;   // the beta build «حمّل» was answered for (this process)

    /** R-1801: the «لاحقاً» goes once one of our apps on this TV is of that build (the beta's link or the setup brought it). Asks the TV for our apps: off the UI thread; betaDeclined() reads the kept number only. */
    static void declineOver(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences(BETA_PREFS, Context.MODE_PRIVATE);
        int no = sp.getInt("declined", -1);
        if (no > 0 && UpdateSource.declined(no, installedCode(c, UpdateOrder.LAUNCHER), installedCode(c, UpdateOrder.SAVER), installedCode(c, UpdateOrder.EXTRAS), installedCode(c, UpdateOrder.RESCUE)) < 0) sp.edit().putInt("declined", -1).apply();
    }

    /** the beta build the person answered «لاحقاً» to: not offered again; a newer beta, or any official build, is */
    public static int betaDeclined(Context c) {
        int no = c.getSharedPreferences(BETA_PREFS, Context.MODE_PRIVATE).getInt("declined", -1);
        return no <= sa.urtv.home.BuildConfig.VERSION_CODE ? -1 : no;   // R-1734: this home is that build or newer (the beta's link brought it after the «لاحقاً»): the «no» is over
    }

    /** the found update is a beta build and «نسخة تجريبية» was not answered yet for it (the TV's screen asks) */
    public static synchronized boolean betaQuestion() { return state.equals("found") && UpdateRules.betaAsks(fromBeta(), build, betaAgreed); }

    /** «حمّل» (true) or «لاحقاً» (false) for the beta build found now */
    public static void betaAnswer(Context c, boolean download) {
        int b;
        synchronized (PhoneUpdater.class) { b = build; }
        if (download) betaAgreed = b;
        else c.getSharedPreferences(BETA_PREFS, Context.MODE_PRIVATE).edit().putInt("declined", b).apply();
    }

    private static Version readVersion(String url) {
        Version v = new Version();
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            v.code = con.getResponseCode();
            v.reached = true;
            if (v.code != HttpURLConnection.HTTP_OK) return v;
            InputStream in = con.getInputStream();
            try {
                byte[] buf = new byte[64];   // "3.51\n": anything longer is not it
                int n = 0, r;
                while (n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0) n += r;
                v.text = new String(buf, 0, n, "UTF-8");
            } finally {
                in.close();
            }
        } catch (java.io.IOException e) {
            Log.w(TAG, "version.txt: " + e);   // reached stays as it was: false before any answer, true after
        } finally {
            if (con != null) con.disconnect();
        }
        return v;
    }

    /**
     * The optional packages that are installed here and whose file the release does not hold (a 404 of the probe; a network error is not «missing»: the
     * download then fails as before). Network: call off the main thread only.
     */
    private static Set<String> missingOptional(Context c, String base) {
        Set<String> out = new HashSet<>();
        for (String[] apk : UpdateRules.APKS) {
            if (UpdateRules.isRequired(apk[0]) || installedCode(c, apk[0]) < 0) continue;
            if (sizeOf(base + apk[1]) == UpdateRules.MISSING) out.add(apk[0]);
        }
        return out;
    }

    /** The size of a file without downloading it: the first byte only, and the total from Content-Range. -1 when the server doesn't say, MISSING (-2) on a 404. */
    private static long sizeOf(String url) {
        if (!UpdateRules.isReleaseUrl(url)) return -1;
        try {
            HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            con.setRequestProperty("Range", "bytes=0-0");
            try {
                int code = con.getResponseCode();
                if (code == HttpURLConnection.HTTP_PARTIAL) {
                    String range = con.getHeaderField("Content-Range");   // "bytes 0-0/12345678"
                    if (range != null && range.matches("bytes 0-0/[0-9]{1,12}")) return Long.parseLong(range.substring(range.indexOf('/') + 1));
                    return -1;
                }
                if (UpdateRules.assetMissing(code)) return UpdateRules.MISSING;   // a 404: the release does not hold this file
                return code == HttpURLConnection.HTTP_OK ? con.getContentLengthLong() : -1;
            } finally {
                con.disconnect();
            }
        } catch (Exception e) {
            return -1;
        }
    }

    // ---- install

    /** From the TV's own screen or from the phone page (fromPhone: the TV is brought to the update screen, where the owner confirms). */
    public static Map<String, Object> install(final Context c, boolean fromPhone) {
        final Context app = c.getApplicationContext();
        final boolean found;
        synchronized (PhoneUpdater.class) {
            if (busy()) return status();
            found = state.equals("found");   // the phone page only read version.txt: the files come now, with their checks
            if (found && UpdateRules.betaAsks(fromBeta(), build, betaAgreed)) {   // 4.3.4: a beta build: the TV's screen asks «نسخة تجريبية» first
                if (fromPhone) {
                    try {
                        app.startActivity(new Intent().setClassName(app.getPackageName(), "sa.urtv.home.UpdateActivity").putExtra("ask_beta", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException ignored) { }
                }
                return status();
            }
            if (!found && (!state.equals("available") || ready.isEmpty())) return status();   // the checks come first: nothing is installed that wasn't checked
            if (!canInstall(app)) {
                set("error", "need_permission", "");
                return status();
            }
            sa.urtv.home.setup.SaverHold.begin(app, sa.urtv.home.setup.SaverHoldRule.UPDATE_MS, HOLD);   // from «اضغط للتحديث» to the last answer, at most 5 minutes
            if (found) set("downloading", "", "");
            else startQueue();
        }
        if (fromPhone) {
            try {
                app.startActivity(new Intent().setClassName(app.getPackageName(), "sa.urtv.home.UpdateActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ignored) { }
        }
        guarded("tv-update", app, () -> {
            if (found && !downloadAndVerify(app, true)) return;   // stopped on an error, which is already on the screen
            installNext(app);
        });
        return status();
    }

    /** The checked files become the queue for the installer, and the state «waiting_owner». Called with the lock held. */
    private static void startQueue() {
        queue.clear();
        queuePackages.clear();
        for (String pkg : UpdateOrder.order(readyPackages)) {
            queue.add(ready.get(readyPackages.indexOf(pkg)));
            queuePackages.add(pkg);
        }
        asks = queue.size();
        confirm = null;
        confirmShown = false;
        set("waiting_owner", "", "");
    }

    /** The TV's screen where the owner allows this app to install updates; false when it can't be opened. */
    public static boolean openPermissionScreen(Context c) {
        try {
            c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean canInstall(Context c) {
        return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls();
    }

    /** The permission screen could not be opened: the same message as any other way the TV can't update itself. */
    public static void permissionScreenFailed() { cannot("permission_screen"); }

    /** Wi-Fi or Ethernet with internet, not mobile data and not nothing. */
    /** R-991: Android itself reached the internet on the network in use: a release that does not answer then is not «no internet» */
    private static boolean validated(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException e) { return false; }
    }

    private static boolean wifiOrEthernet(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        && (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return true;
            }
        } catch (RuntimeException ignored) { }
        return false;
    }

    private static void clean(File dir) {
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) gone(f);
    }

    /** The one place a file is deleted: a file of the update's own folder (clean, or one just installed). */
    private static void gone(File f) { f.delete(); }

    /** One file of our release. R-1670: over a weak line it goes on from where it stopped (ApkFetch). */
    private static boolean fetch(String url, File out) throws Exception {
        if (!UpdateRules.isReleaseUrl(url)) return false;
        try {
            return ApkFetch.get(url, out, UpdateRules.MAX_APK_BYTES, new ApkFetch.Watcher() {
                @Override public void bytes(int n) {
                    dlDone += n;
                    alive();
                    tickProgress();
                }

                @Override public void waiting(boolean on) {
                    lineWeak = on;
                    alive();
                    dlAt = 0;   // the words change now
                    tickProgress();
                }

                @Override public void sleep(long ms) throws InterruptedException { Thread.sleep(ms); }
            });
        } finally {
            lineWeak = false;
        }
    }

    /** R-1671: the download moves: «stuck» (STUCK_MS) counts from its last sign of life, not from its start. */
    private static synchronized void alive() { if (state.equals("downloading")) since = SystemClock.elapsedRealtime(); }

    // ---- the check of the file against the installed app

    private static int flags() {
        return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES | PackageManager.GET_SIGNATURES : PackageManager.GET_SIGNATURES;
    }

    private static long code(PackageInfo i) {
        return Build.VERSION.SDK_INT >= 28 ? i.getLongVersionCode() : i.versionCode;
    }

    /** The installed version code of a package, or -1 when it isn't installed. */
    public static long installedCode(Context c, String pkg) {
        try {
            return code(c.getPackageManager().getPackageInfo(pkg, 0));
        } catch (PackageManager.NameNotFoundException e) {
            return -1;
        }
    }

    /** The version of this app as the screen and the phone page name it: «4.0» (the VERSION file's name; the build, the versionCode, is in the status). */
    public static String installedName(Context c) { return UpdateText.versionOf(BuildConfig.MARKETING, BuildConfig.VERSION_CODE); }

    /** The lowest build among our apps that are installed and count: the TV is up to date only when all of them are (an optional one whose file the release lacks does not count, R-288). */
    /** our installed apps older than the release (UpdateOrder.pending), without those it has no file for */
    private static String late(Context c, long newest, Set<String> missing) { return android.text.TextUtils.join(",", UpdateOrder.pending(have(c, missing), newest)); }

    private static Map<String, Long> have(Context c, Set<String> missing) {
        Map<String, Long> have = new LinkedHashMap<>();
        for (String[] apk : UpdateRules.APKS) if (installedCode(c, apk[0]) >= 0 && !missing.contains(apk[0])) have.put(apk[0], installedCode(c, apk[0]));
        return have;
    }

    /** some of our apps have the release's build and these have not (UpdateOrder.left) */
    private static String leftOver(Context c, long newest, Set<String> missing) { return android.text.TextUtils.join(",", UpdateOrder.left(have(c, missing), newest)); }

    private static long lowestInstalled(Context c, Set<String> missing) {
        Map<String, Long> have = new LinkedHashMap<>();
        for (String[] apk : UpdateRules.APKS) have.put(apk[0], installedCode(c, apk[0]));
        return UpdateRules.lowestInstalled(have, missing);
    }

    private static Set<String> signers(PackageInfo i) throws Exception {
        Signature[] sigs = null;
        if (Build.VERSION.SDK_INT >= 28 && i.signingInfo != null) sigs = i.signingInfo.getApkContentsSigners();
        if ((sigs == null || sigs.length == 0) && i.signatures != null) sigs = i.signatures;
        Set<String> out = new HashSet<>();
        if (sigs != null) for (Signature s : sigs) out.add(UpdateRules.hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));
        return out;
    }

    /** The version code the file itself says (what the installer will make of it), or -1 when it can't be read. */
    private static long archiveCode(Context c, File f) {
        try {
            PackageInfo archive = c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
            return archive == null ? -1 : code(archive);
        } catch (Exception e) {
            return -1;
        }
    }

    /** Null when the file may be installed; else a word from UpdateRules.verify, "mixed" (UpdateRules.ofRelease), or "unreadable". */
    private static String verify(Context c, String pkg, File f) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo archive = pm.getPackageArchiveInfo(f.getAbsolutePath(), flags());
            if (archive == null || archive.packageName == null) return "unreadable";
            PackageInfo installed = pm.getPackageInfo(pkg, flags());
            return UpdateRules.ofRelease(UpdateRules.verify(pkg, archive.packageName, code(installed), code(archive), signers(installed), signers(archive)), code(archive), build);
        } catch (Exception e) {
            return "unreadable";
        }
    }

    // ---- Android's installer, one app at a time

    private static void installNext(Context c) {
        File file;
        String pkg;
        synchronized (PhoneUpdater.class) {
            if (queue.isEmpty()) {
                if (installing.isEmpty()) return;   // a late answer in a restarted process: the launcher's start reads the record and tells the owner
                installing = "";
                sessionId = -1;
                confirm = null;   // answered: nothing is «midway» any more
                cleanDownloads();
                set("done", "", "");
                return;
            }
            file = queue.remove(0);
            pkg = queuePackages.remove(0);
            installing = pkg;
            sessionId = -1;
            confirm = null;
            confirmShown = false;
            openedInFront = 0;
            askedAt = SystemClock.elapsedRealtime();
            set("waiting_owner", "", pkg);   // the TV shows Android's install screen: the owner confirms with the remote
        }
        // the file is checked again right before its turn: it is what gets installed
        String why = verify(c, pkg, file);
        if (why != null) { fail(c, "failed", pkg, why); return; }
        UpdateStore store = new UpdateStore(c);
        boolean silentSelf = UpdateOrder.replacesUs(pkg) && UpdateAsk.selfSilent(Build.VERSION.SDK_INT, c.getApplicationInfo().targetSdkVersion);
        long waited = silentSelf ? adhanOver(0) : 0;   // R-1555: the adhan is in this process
        long target = -1;
        if (UpdateOrder.replacesUs(pkg)) {
            // this process dies with the launcher: the next start of the launcher reads this and tells the owner how it went
            // the target is what the file says, not what version.txt said: the screen compares it with the build that is installed then
            target = archiveCode(c, file);
            if (target < 0 || !UpdateRecords.begin(store, (int) Math.min(target, 999_999_999L), pkg)) { fail(c, "failed", pkg, "record"); return; }
            sa.urtv.home.UpdateCarry.before(c, (int) Math.min(target, 999_999_999L));   // right before our own replace: the mute and our accessibility entry, put back if it loses them
        }
        PackageInstaller installer = null;
        int id = -1;
        try {
            installer = c.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);   // rescue too: a session that inherits must have the installed build's own number, so an update of it always failed, and the home after it never came (verify has just seen that it is installed)
            params.setAppPackageName(pkg);
            if (UpdateAsk.mayBeSilent(Build.VERSION.SDK_INT)) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);   // R-1550: the person pressed «حدّث»; where Android's conditions are not met it asks all the same
            id = installer.createSession(params);
            synchronized (PhoneUpdater.class) { sessionId = id; }
            PackageInstaller.Session session = installer.openSession(id);
            try {
                OutputStream out = session.openWrite("base.apk", 0, file.length());
                InputStream in = new FileInputStream(file);
                try {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    session.fsync(out);
                } finally {
                    in.close();
                    out.close();
                }
                Intent result = new Intent(c, PhoneInstallReceiver.class).setAction(ACTION_RESULT).putExtra("pkg", pkg).putExtra("session", id);
                int pi = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                if (silentSelf) {
                    // R-1585: the copy takes its time, and the cover too: an adhan that began meanwhile is waited for as well, within the one limit and never under the cover
                    long before = waited;
                    while (true) {
                        waited = adhanOver(waited);
                        openCover(c);   // R-1555: no question to put it under
                        if (!UpdateAsk.waitsForAdhan(sa.urtv.home.tilawah.NowPlaying.adhanLive(), waited)) break;
                        closeCover(c);
                    }
                    if (waited > before) sa.urtv.home.UpdateCarry.before(c, (int) Math.min(target, 999_999_999L));   // minutes later: the sound, and whether our page is still in front, as they are now
                }
                session.commit(PendingIntent.getBroadcast(c, id, result, pi).getIntentSender());
            } finally {
                session.close();
            }
        } catch (Exception e) {
            Log.w(TAG, "session failed: " + e);
            if (installer != null && id >= 0) {
                try { installer.abandonSession(id); } catch (Exception ignored) { }   // the session is not left open
            }
            fail(c, "failed", pkg, "installer");
        }
    }

    /** waits while the adhan sounds, at most UpdateAsk.ADHAN_MS with what was {@code waited} before; the new sum */
    private static long adhanOver(long waited) {
        for (; UpdateAsk.waitsForAdhan(sa.urtv.home.tilawah.NowPlaying.adhanLive(), waited); waited += 1000) SystemClock.sleep(1000);
        return waited;
    }

    /** A failure ends the update: nothing more is handed to the installer, and the record (if one was written) is removed, since the screen says it now. */
    private static void fail(Context c, String reason, String pkg, String why) {
        closeCover(c);
        new UpdateStore(c).clear();
        cleanDownloads();
        Log.w(TAG, "update stopped at " + pkg + ": " + why);
        sa.urtv.home.UpdateFinish.failed(c, build, why);
        synchronized (PhoneUpdater.class) {
            queue.clear();
            queuePackages.clear();
            installing = "";
            sessionId = -1;
            confirm = null;
        }
        set("error", reason, pkg, why);
    }

    /** The installer's answer (PhoneInstallReceiver): the confirm screen is needed, it went through, or it failed. */
    static void onResult(Context c, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
        String pkg = intent.getStringExtra("pkg");
        // 4.3 A5: only the answer for the package whose session is open now counts (a late answer of an earlier try, or one for another
        // package, is not ours); the installer's own package name, when it says one, must be the same
        String said = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME);
        synchronized (PhoneUpdater.class) {
            if (!UpdateRules.answerIsOurs(installing, pkg, said)) {
                Log.w(TAG, "installer answer ignored: not the package being installed");
                return;
            }
            if (!UpdateRules.sameSession(sessionId, intent.getIntExtra("session", -1), intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))) {   // R-1587: a question left open for ten minutes, answered while a new try runs
                Log.w(TAG, "installer answer ignored: an earlier session's");
                return;
            }
        }
        Log.i(TAG, "installer answered: status=" + status + " (-1 = the confirm screen is needed, 0 = installed without one)");   // a number only: tells a silent step from a confirmed one
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent screen = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (screen == null) { fail(c, "failed", pkg == null ? "" : pkg, "installer"); return; }
            boolean front;
            float asked = progress(c, intent.getIntExtra("session", -1));
            synchronized (PhoneUpdater.class) {
                askedProgress = asked;
                confirm = screen;
                confirmShown = false;
                front = visible;
            }
            if (front) {
                set("waiting_owner", "", pkg == null ? "" : pkg);   // the update screen opens it (UpdateActivity), from the front
            } else if (!uncover(c)) {
                showConfirm(c);
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            // the next install (an APK parse, a signature check, a copy of up to 80 MB) never runs inside the receiver's answer: it finishes first
            final Context app = c.getApplicationContext();
            File done = fileFor(pkg);
            if (done != null) gone(done);   // installed: its copy is not kept (4.3 A5)
            guarded("tv-update-next", app, () -> installNext(app));
        } else {
            String why = UpdateFlow.failure(status);
            if (UpdateFlow.isDeclined(why)) {
                closeCover(c);
                new UpdateStore(c).clear();
                cleanDownloads();
                sa.urtv.home.UpdateFinish.quiet(c);   // the home does not ask again today
                synchronized (PhoneUpdater.class) {
                    List<String> left = new ArrayList<>(queuePackages);   // what the page says is left, with one button to go on
                    left.add(0, pkg);
                    behind = android.text.TextUtils.join(",", left);
                    queue.clear(); queuePackages.clear(); installing = ""; sessionId = -1; confirm = null;
                }
                set("error", "declined", pkg == null ? "" : pkg);
            } else {
                fail(c, "failed", pkg == null ? "" : pkg, why == null ? "failed" : why);
            }
        }
    }

    /** Opens the installer's confirm screen (from the screen in front, or from the background where Android allows it). */
    public static synchronized boolean showConfirm(Context c) {
        if (confirm == null) return false;
        if (visible) openedInFront++;
        openedAt = SystemClock.elapsedRealtime();
        try {
            Intent screen = new Intent(confirm).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // step 41 (build 209): over our own replace the screensaver's cover goes under the confirm screen, so the app used before does not come to
            // the front while this process is gone; an older screensaver app without it, or one Android refuses: the confirm screen alone, as before
            if (UpdateOrder.replacesUs(installing) && coverThere(c)) {
                try {
                    c.startActivities(new Intent[] {cover(), screen});
                    coverShown = true;
                    confirmShown = true;
                    return true;
                } catch (RuntimeException e) {
                    Log.w(TAG, "update cover: " + e.getClass().getSimpleName());
                }
            }
            c.startActivity(screen);
            confirmShown = true;
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "confirm screen: " + e);
            return false;
        }
    }

    /** the screensaver app's UpdateCover (step 41) */
    static final String COVER_PKG = "sa.urtv.screensaver", COVER = "sa.urtv.screensaver.UpdateCover", COVER_CLOSE = "sa.urtv.screensaver.UPDATE_COVER_CLOSE",
        COVER_PERMISSION = "sa.urtv.screensaver.PHONE_SETTINGS";   // held already (same key): the cover asks for it
    private static boolean coverShown;
    /** how far the session was when Android asked (saidYes) */
    private static float askedProgress = -1;

    private static Intent cover() {
        return new Intent().setClassName(COVER_PKG, COVER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private static boolean coverThere(Context c) {
        try { return c.getPackageManager().resolveActivity(cover(), 0) != null; } catch (RuntimeException e) { return false; }
    }

    /** R-1555: our own replace without a question: the cover alone, from our page in front (never over another app), after the box was read, and up before this process goes */
    private static void openCover(Context c) {
        try {
            long read = SystemClock.elapsedRealtime() - askedAt;
            if (read < UpdateAsk.READ_MS) SystemClock.sleep(UpdateAsk.READ_MS - read);
            synchronized (PhoneUpdater.class) {
                if (!visible || !coverThere(c)) return;
                c.startActivity(cover());
                coverShown = true;
            }
            SystemClock.sleep(1200);
        } catch (RuntimeException e) {
            Log.w(TAG, "update cover: " + e.getClass().getSimpleName());
        }
    }

    /** Android asks after all: the cover goes, and the page under it opens the question as it comes back. False: no cover was open. A cover that is only just starting does not hear the first word. */
    private static boolean uncover(Context c) {
        synchronized (PhoneUpdater.class) { if (!coverShown) return false; }
        closeCover(c);
        for (int i = 0; i < 5; i++) {
            SystemClock.sleep(1000);
            synchronized (PhoneUpdater.class) {
                if (visible || confirmShown || confirm == null) return true;   // R-1687: the page has opened the question already, with a cover of its own under it: that one stays
                try { c.sendBroadcast(new Intent(COVER_CLOSE).setPackage(COVER_PKG)); } catch (RuntimeException ignored) { }
            }
        }
        return false;   // the page did not come back (Home was pressed): the question is opened from here, where Android allows it
    }

    /** the install of our own build was declined or failed: the cover closes, and the update screen under it says why */
    private static void closeCover(Context c) {
        synchronized (PhoneUpdater.class) {
            if (!coverShown) return;
            coverShown = false;
        }
        // only to the screensaver app; its cover takes it only from a holder of COVER_PERMISSION (this app)
        try { c.sendBroadcast(new Intent(COVER_CLOSE).setPackage(COVER_PKG)); } catch (RuntimeException ignored) { }
    }

    private static boolean upSent;

    /**
     * The home app is up (MainActivity.onResume, once per process): the screensaver app's update cover, if it is waiting in front for this home, closes (the broadcast does nothing when no
     * cover is open). The process that replaced itself is gone, so this is sent by the NEW one: this is what lets the cover stay until the home is really on the screen.
     */
    public static void homeIsUp(Context c) {
        synchronized (PhoneUpdater.class) {
            if (upSent) return;
            upSent = true;
        }
        try { c.sendBroadcast(new Intent(COVER_CLOSE).setPackage(COVER_PKG)); } catch (RuntimeException ignored) { }
    }

    /** In how many ms the page in front opens Android's question by itself, -1: not by itself (UpdateAsk.openIn) */
    public static synchronized long confirmIn() {
        long now = SystemClock.elapsedRealtime();
        return UpdateAsk.openIn(confirm != null, confirmShown, openedInFront, backAt > openedAt, now - askedAt, now - backAt);
    }

    /** R-1686: the question was answered with yes and Android is putting the app in (some seconds on a slow TV, and its answer comes only at the end): the session has moved on since it asked. Not known: no */
    public static boolean saidYes(Context c) {
        int id;
        float at;
        synchronized (PhoneUpdater.class) { id = sessionId; at = askedProgress; }
        float now = progress(c, id);
        return at >= 0 && now > at + UpdateAsk.MOVED;
    }

    /** how far Android says a session is, -1: it does not say */
    private static float progress(Context c, int id) {
        try {
            PackageInstaller.SessionInfo i = c.getPackageManager().getPackageInstaller().getSessionInfo(id);
            return i == null ? -1 : i.getProgress();
        } catch (RuntimeException e) { return -1; }
    }

    /** True when there is a confirm screen to open again (the owner left it, or Android didn't show it). */
    public static synchronized boolean confirmKnown() { return confirm != null; }

    /** Which app the installer is working on now ("" when none). */
    public static synchronized String installingNow() { return installing; }

    /** Back to the first screen after a result has been read. */
    public static synchronized void reset() {
        if (busy()) return;
        state = "idle";
        error = "";
        detail = "";
        why = "";
    }
}
