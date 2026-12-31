package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/** Pulls the latest page from GitHub so screen changes reach the TV without a new APK. */
final class Updater {
    static final String URL_PAGE =
        PhotoCache.REPO + "dist/tv.html";
    static final long INTERVAL_MS = 6L * 3600 * 1000;
    /** R-1769: 6 hours since the last check; a clock that went back counts as due (one that had been years ahead kept every check away for years) */
    static boolean due(long last, long now) { return now < last || now - last >= INTERVAL_MS; }

    /** «النسخ التجريبية» turned off while the TV runs a beta newer than the normal build: it stays, and goes back by itself later */
    static final String BACK_LINE = "بترجع للنسخة العادية لما توصل لنفس الرقم أو أعلى";
    private static final String OFF = "التحديث التلقائي متوقف";
    private static final String RECENT = "تم الفحص مؤخراً";
    private static final String LATEST_URL = "https://github.com/tshi-dev/UrTV/releases/latest";
    private static final String VERSION_URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-latest/version.txt";
    private static final String BETA_VERSION_URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-beta/version.txt";
    private static final String NEXT_VERSION_URL = "https://github.com/tshi-dev/UrTV/releases/download/apk-next/version.txt";

    private Updater() {}

    static File pageFile(Context c) { return new File(c.getFilesDir(), "web/tv.html"); }

    /**
     * «اللغة» (docs/ENGLISH.md): each language has its own page, Tr.pageName(lang), the same name in dist/, in the APK's assets and in web/
     * (tv.html, Arabic, exactly as before; tv-en.html), each with its own stamp and its own ETag.
     */
    static String pageUrl(String lang) { return Tr.AR.equals(Tr.norm(lang)) ? URL_PAGE : PhotoCache.REPO + "dist/" + Tr.pageName(lang); }
    static File pageFile(Context c, String lang) { return Tr.AR.equals(Tr.norm(lang)) ? pageFile(c) : new File(c.getFilesDir(), "web/" + Tr.pageName(lang)); }
    private static String etagKey(String lang) { return Tr.AR.equals(Tr.norm(lang)) ? "etag" : "etag:" + Tr.pageName(lang); }
    /**
     * Each page is checked on its own clock: "lastCheck" + this ("" for Arabic, the key as always). A TV switched to English asks for
     * tv-en.html at the next screensaver start, not six hours after the last Arabic check.
     */
    static String checkSuffix(String lang) { return Tr.AR.equals(Tr.norm(lang)) ? "" : ":" + Tr.pageName(lang); }

    /** the build stamp of the page the app carries ("" if it cannot be read) */
    static String assetStamp(Context c) {
        try { return PageStamp.read(c.getAssets().open("tv.html")); } catch (Exception e) { return ""; }
    }

    /** the same for a language's page ("" when the APK has none: an APK built without the English page) */
    static String assetStamp(Context c, String lang) {
        if (Tr.AR.equals(Tr.norm(lang))) return assetStamp(c);
        try { return PageStamp.read(c.getAssets().open(Tr.pageName(lang))); } catch (Exception e) { return ""; }
    }

    /** does the APK carry this language's page? */
    static boolean hasAsset(Context c, String lang) {
        if (Tr.AR.equals(Tr.norm(lang))) return true;
        try { c.getAssets().open(Tr.pageName(lang)).close(); return true; } catch (Exception e) { return false; }
    }

    /**
     * The page the screensaver loads for «اللغة» (Prefs.pageBase): the language's downloaded copy when its stamp is newer than the APK's
     * own, else the APK's own. English with neither (an APK without tv-en.html, nothing downloaded yet) is the Arabic page, chosen the
     * same way. Arabic is exactly what it always was.
     */
    static String pageBase(Context c, String lang, boolean autoUpdate) {
        if (!Tr.AR.equals(Tr.norm(lang))) {
            File remote = pageFile(c, lang);
            if (autoUpdate && remote.isFile() && !SaverNet.bad(c, remote)) {
                try { if (PageStamp.newer(fileStamp(remote), assetStamp(c, lang))) return android.net.Uri.fromFile(remote).toString(); }
                catch (Exception ignored) { }
            }
            if (hasAsset(c, lang)) return "file:///android_asset/" + Tr.pageName(lang);
        }
        return null;   // Arabic: Prefs.pageBase's own lines, unchanged
    }

    /** the build stamp of a downloaded page file */
    static String fileStamp(File f) {
        try { return PageStamp.read(new java.io.FileInputStream(f)); } catch (Exception e) { return ""; }
    }

    private static final AtomicBoolean DUE_RUNNING = new AtomicBoolean();

    /**
     * Called when the screensaver starts: if auto-update is on and the last check is 6 hours old or more, checks on a
     * background thread (one at a time). Does nothing otherwise, so the TV asks the network only when it is used.
     */
    static void checkIfDue(Context c) {
        final Context app = c.getApplicationContext();
        Prefs prefs = new Prefs(app);
        if (!prefs.autoUpdate()) return;
        if (!displayOn(app)) return;   // standby: not now; the next screensaver start asks (lastCheck is not touched)
        if (!due(prefs.raw().getLong("lastCheck" + checkSuffix(prefs.lang()), 0), System.currentTimeMillis())) return;
        if (!DUE_RUNNING.compareAndSet(false, true)) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    check(app, false);
                } finally {
                    DUE_RUNNING.set(false);
                }
            }
        }).start();
    }

    /** PowerManager.isInteractive(); true when it cannot be read (a check is not lost for that). */
    static boolean displayOn(Context c) {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** Blocking; call off the main thread. Returns an Arabic status line for the settings screen. */
    static synchronized String check(Context c, boolean force) {
        String msg = checkPage(c, force);
        if (!OFF.equals(msg) && !RECENT.equals(msg)) checkLatest(c);
        return msg;
    }

    private static String checkPage(Context c, boolean force) {
        Prefs prefs = new Prefs(c);
        SharedPreferences sp = prefs.raw();
        if (!prefs.autoUpdate() && !force) return OFF;
        long now = System.currentTimeMillis();
        String lang = prefs.lang();   // the page of the language the TV shows (Tr.pageName): tv.html as always, or tv-en.html
        if (!force && !due(sp.getLong("lastCheck" + checkSuffix(lang), 0), now)) return RECENT;

        File out = pageFile(c, lang);
        new File(out.getParentFile(), "urtv.html").delete();   // the old, heavier page
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(pageUrl(lang)).openConnection();
            NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
            con.setConnectTimeout(15000);
            con.setReadTimeout(30000);
            String etag = sp.getString(etagKey(lang), null);
            if (etag != null && out.isFile()) con.setRequestProperty("If-None-Match", etag);
            int code = con.getResponseCode();
            sp.edit().putLong("lastCheck" + checkSuffix(lang), now).apply();
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                mend(c, lang, out);
                return "الصفحة محدثة";
            }
            // no English page published yet (before it reaches master): the APK's own is used, which is no failure to show
            if (code == HttpURLConnection.HTTP_NOT_FOUND && !Tr.AR.equals(lang)) return "الصفحة محدثة";
            if (code != HttpURLConnection.HTTP_OK) return "تعذر التحديث (" + code + ")";

            byte[] body = PageParts.all(con.getInputStream());
            String head = new String(body, 0, Math.min(body.length, 4096), "UTF-8");
            String tail = new String(body, Math.max(0, body.length - 4096), Math.min(body.length, 4096), "UTF-8");
            // never swap in a truncated or wrong file
            if (body.length < 30_000 || !head.contains("<html") || !tail.contains("</html>")) return "ملف التحديث خربان";
            // a copy older than the page the app carries (a CDN serves old ones for minutes) is not kept, whatever its file time will be
            boolean older = Tr.AR.equals(lang) ? PageStamp.newer(assetStamp(c), PageStamp.of(head)) : PageStamp.newer(assetStamp(c, lang), PageStamp.of(head));
            if (older) return "الصفحة المرفقة أحدث من المنزّلة";

            File dir = out.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) return "ما انحفظ";
            // R-820: its parts come with it (Ramadan's countdown, the Eid, the matches): one that did not arrive leaves the old page, whole, until the next check
            java.util.Map<String, byte[]> parts = PageParts.bring(new String(body, "UTF-8"), !Tr.AR.equals(lang), Updater::part);
            if (parts == null) return "تعذر التحديث";
            if (!PageParts.keep(out, body, parts)) return "ما انحفظ";
            sp.edit().putString(etagKey(lang), con.getHeaderField("ETag")).apply();
            return "تم التحديث";
        } catch (Exception e) {
            return "ما قدرنا نوصل، جرّب مرة ثانية";
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** one of the page's parts, from the build's own branch as the page is; null when that branch has none */
    static byte[] part(String file) throws java.io.IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(PhotoCache.REPO + "dist/" + file).openConnection();
        NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
        try {
            con.setConnectTimeout(15000);
            con.setReadTimeout(30000);
            int code = con.getResponseCode();
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (code != HttpURLConnection.HTTP_OK) throw new java.io.IOException(String.valueOf(code));
            return PageParts.all(con.getInputStream());
        } finally {
            con.disconnect();
        }
    }

    /** the page is the newest but has not all its parts (an older app kept it, or the TV went off in the middle): they are asked for again, while it is the page that is shown */
    private static void mend(Context c, String lang, File page) {
        boolean en = !Tr.AR.equals(lang);
        if (!PageStamp.newer(fileStamp(page), assetStamp(c, lang)) || PageParts.whole(page, en)) return;
        java.util.Map<String, byte[]> parts = PageParts.bring(PageParts.read(page), en, Updater::part);
        if (parts != null) PageParts.put(page.getParentFile(), parts);
    }

    /**
     * The newest version: the version.txt the master build attaches to apk-latest (the release /releases/latest points to,
     * so its tag is not a version), else the numbered tag /releases/latest points to. Keeps the old value on any failure.
     */
    static String checkLatest(Context c) {
        String ch = new Prefs(c).updateChannel();
        boolean next = "next".equals(ch), beta = "beta".equals(ch);   // beta and next: their own release's version.txt, never the latest's redirect
        String v = latestFromAsset(next ? NEXT_VERSION_URL : beta ? BETA_VERSION_URL : VERSION_URL);
        if (v == null && !next && !beta) v = latestFromRedirect();
        if (beta) {   // 4.3.4: the newer of apk-beta and apk-latest; a beta user is never left behind an official release (a 404 on beta: the latest)
            String l = latestFromAsset(VERSION_URL);
            if (l == null) l = latestFromRedirect();
            v = Versions.newerOf(v, l);
        }
        if (v == null) return null;
        new Prefs(c).raw().edit().putString("latestVersion", v).putString("latestChannel", ch).putLong("latestCheck", System.currentTimeMillis()).apply();
        return v;
    }

    /** After the update channel was changed (agents only): read the newest version of the new channel's release in the background. */
    static void refreshLatestAsync(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { checkLatest(app); } }).start();
    }

    private static String latestFromAsset(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();   // GitHub redirects to its CDN: followed
            NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            if (con.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            InputStream in = con.getInputStream();
            try {
                byte[] buf = new byte[64];   // "3.51\n": anything longer is not it
                int n = 0, r;
                while (n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0) n += r;
                return Versions.fromText(new String(buf, 0, n, "UTF-8"));
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    private static String latestFromRedirect() {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(LATEST_URL).openConnection();
            NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            con.getResponseCode();
            return Versions.fromTag(con.getHeaderField("Location"));
        } catch (Exception e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    private static String arabic(String v) {
        StringBuilder b = new StringBuilder();
        for (char ch : v.toCharArray()) {
            if (ch >= '0' && ch <= '9') b.append(DigitsText.convert(String.valueOf(ch), false));
            else if (ch == '.') b.append('٫');
            else b.append(ch);
        }
        return b.toString();
    }

    /** The three lines under the settings: this app's version, the newest release, and how to update. */
    static String[] versionLines(Context c) {
        int mine = BuildConfig.VERSION_CODE;   // the build; the name is the VERSION file's («4.0»), never taken apart
        int newest = Versions.buildOf(new Prefs(c).latestVersion());   // version.txt is "3.<build>": the build is what grows
        String available = newest < 0 ? "ما فحصنا للحين"
            : newest <= mine ? "ما فيه أحدث" : arabic(Versions.display(BuildConfig.MARKETING, newest));
        boolean back = newest >= 0 && newest < mine && !"next".equals(new Prefs(c).updateChannel());   // a beta newer than the normal build: never downgraded
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        out.add("الإصدار الحالي: " + arabic(Versions.withBuild(BuildConfig.MARKETING, mine)));   // «٤٫٢ (١٧٤)»: the name, then the build
        out.add("الإصدار المتاح: " + available);
        if (back) out.add(BACK_LINE);
        out.add("طريقة التحديث: من تحديث تلفزيوني، وإعداداتك كلها تبقى.");
        return out.toArray(new String[0]);
    }
}
