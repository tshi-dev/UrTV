package sa.urtv.home.setup;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import sa.urtv.home.CacheSweep;
import sa.urtv.home.S;

/**
 * «تنظيف التلفزيون» on this TV: {@link TvClean} over the setup's own line (SetupSession), for the page (TvCleanActivity), the home's button (TvCleanPill) and the setup (SetupClean).
 * One cleaning at a time, never while the setup runs or the remote is being tried. Every call here waits for the TV: never on a screen's thread.
 */
public final class TvCleaner {
    private TvCleaner() { }

    /** how long the TV's own question («السماح بتصحيح USB») may wait for its answer; only after the person pressed something */
    private static final int ASK_MS = 60_000;

    // ---------------------------------------------------------------- what is kept: off until chosen (R-1544)

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("tv_clean", Context.MODE_PRIVATE); }
    /** the home's button «تنظيف» */
    public static boolean pill(Context c) { return prefs(c).getBoolean("pill", false); }
    public static void setPill(Context c, boolean on) { prefs(c).edit().putBoolean("pill", on).apply(); }
    /** the person read what the home's button does and said yes */
    public static boolean asked(Context c) { return prefs(c).getBoolean("asked", false); }
    public static void setAsked(Context c) { prefs(c).edit().putBoolean("asked", true).apply(); }
    /** when the temporary files of every app were last cleared here; 0: never */
    public static long last(Context c) { return prefs(c).getLong("last", 0); }

    /** the apps the person picked the last time, without the ones removed since; only on this TV (R-1548, R-1680) */
    public static List<String> picks(Context c) {
        List<String> kept = TvCleanLast.read(prefs(c).getString("picks", "")), here = new ArrayList<>();
        for (String p : kept) try { c.getPackageManager().getApplicationInfo(p, PackageManager.MATCH_DISABLED_COMPONENTS); here.add(p); } catch (PackageManager.NameNotFoundException gone) { }   // removed since: dropped
        if (here.size() != kept.size()) {
            SharedPreferences.Editor e = prefs(c).edit().putString("picks", TvCleanLast.write(here));
            if (here.isEmpty()) e.remove("how");   // R-1753: none is left: «مثل آخر مرة» would close nothing for ever
            e.apply();
        }
        return here;
    }

    /** the last way, which the home's button repeats (R-1549) */
    public static TvCleanLast.Way way(Context c) { return TvCleanLast.way(prefs(c).getString("how", "")); }

    /** those of the last picks that are open now and do not play: they stand ticked in the list */
    public static List<String> lastNow(Context c, Look l) { return l.open == null ? new ArrayList<>() : TvCleanLast.now(picks(c), l.open, l.asked); }

    // ---------------------------------------------------------------- the apps

    /** the apps with an icon, on the TV's home or a phone's: the only ones that may be closed */
    static Collection<String> apps(Context c) {
        Set<String> p = new LinkedHashSet<>();
        PackageManager pm = c.getPackageManager();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            try { for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) if (r.activityInfo != null) p.add(r.activityInfo.packageName); }
            catch (RuntimeException ignored) { }   // a list too long for one answer: what came before it
        }
        return p;
    }

    /** the names in use that no list of ours knows: the keyboards, the services of the accessibility list (a key mapper is a remote too), the homes; null: one of them could not be read (R-1742) */
    static Collection<String> inUse(Context c) {
        List<String> boards = null, homes = null;
        String board = null, services = null;
        try { board = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD); } catch (RuntimeException ignored) { }
        try {
            List<String> l = new ArrayList<>();
            for (InputMethodInfo i : ((InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE)).getEnabledInputMethodList()) l.add(i.getPackageName());
            boards = l;
        } catch (RuntimeException ignored) { }
        services = sa.urtv.home.A11yHeal.services(c);
        // null: never written, or not read. Only the list itself tells: no cursor at all is a question that failed, one without a row is a TV that never had a service
        if (services == null) try (android.database.Cursor q = c.getContentResolver().query(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), new String[] {"value"}, null, null, null)) {
            if (q != null) services = q.moveToFirst() && q.getString(0) != null ? q.getString(0) : "";
        } catch (RuntimeException ignored) { }
        try {
            List<String> l = new ArrayList<>();
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) if (r.activityInfo != null) l.add(r.activityInfo.packageName);
            homes = l;
        } catch (RuntimeException ignored) { }
        return TvClean.inUse(board, boards, services, homes);
    }

    // ---------------------------------------------------------------- the line to the TV

    /** debugging is on (the TV's own setting), or this TV was paired through the add-on: without either there is no line, and the page has its other state */
    public static boolean line(Context c) {
        try { if (Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1) return true; } catch (RuntimeException ignored) { }
        return PairRoute.paired(c);
    }

    private interface Job { void run(SetupSession s, TvClean t) throws IOException; }

    private static final AtomicBoolean BUSY = new AtomicBoolean();

    /** runs {@code job}; "" when it ran, else why not, in the person's words. {@code ask}: the TV may ask «السماح» (the person is there) */
    private static String with(Context c, boolean ask, Job job) {
        if (SetupRunner.get().running() || new FileStore(c).trust().state == HomeTrust.State.TRIAL) return S.t("إعداد تلفزيوني شغّال الحين. جرّب بعد ما يخلص.");
        if (!BUSY.compareAndSet(false, true)) return S.t("لحظات، ننظّف الحين.");
        try (SetupSession s = open(c, ask)) {
            job.run(s, new TvClean(s::run));
            return "";
        } catch (IOException | RuntimeException e) {
            android.util.Log.i("UrTVClean", "no line: " + e.getClass().getSimpleName());
            if ("not_allowed".equals(e.getMessage())) return S.t("حدّث إضافات تلفزيونك، وجرّب مرة ثانية");
            return S.t("ما قدرنا نوصل للتلفزيون. تأكد أن تصحيح USB شغّال وجرّب مرة ثانية.");
        } finally {
            BUSY.set(false);
        }
    }

    /** R-1750: Android's question, and whether it was answered with «إلغاء» */
    private static final AskWait ASKED = new AskWait();
    /** the window of the page or of the home got the focus, or lost it to another */
    public static void focus(boolean has) { ASKED.focus(has, SystemClock.elapsedRealtime()); }
    /** Android may be asking the person now */
    public static boolean asking() { return ASKED.on(); }

    private static SetupSession open(final Context c, boolean ask) throws IOException {
        if (ask) ASKED.open();
        try {
            return SetupSession.openAny(c, ask ? ASK_MS : 0, new AdbClient.Approval() {
                @Override public void waiting() { ASKED.asked(SystemClock.elapsedRealtime()); SaverHold.begin(c); }
                @Override public boolean cancelled() { return ASKED.cancelled(SystemClock.elapsedRealtime()); }
            }, l -> { });
        } finally {
            ASKED.over();
            SaverHold.end();
        }
    }

    // ---------------------------------------------------------------- what the screens ask for

    /** the page's numbers; every one of them -1 (or null) when the TV did not say */
    public static final class Look {
        public List<String> open, off;
        /** R-1547: open too, the keep list's apps (YouTube, Netflix): closed by a pick or by «الكل»; and what plays now, shown and not offered. Read with {@code open} */
        public List<String> asked = new ArrayList<>(), playing = new ArrayList<>();
        public int back;
        /** why the TV did not say, "" when it did */
        public String sorry = "";
    }

    public static Look look(Context c, boolean ask) {
        final Look l = new Look();
        final Collection<String> apps = apps(c), use = inUse(c);
        l.sorry = with(c, ask, (s, t) -> {
            TvClean.Extra x = t.extra(new FileStore(c));
            if (x != null) { l.off = x.off; l.back = x.back; }
            TvClean.Open o = t.shown(apps, use);
            if (o != null) { l.open = o.open; l.asked = o.asked; l.playing = o.playing; }
        });
        return l;
    }

    /** what was done, only as far as it was read */
    public static final class Done {
        public boolean trimmed;
        /** bytes; -1: the TV did not say */
        public long before = -1, after = -1;
        public int closed = -1;
        /** how many of the wanted apps were open; -1: the TV did not say */
        public int wanted = -1;
        /** "" or what the person should know: the line broke, the add-on is old */
        public String sorry = "";
        public boolean freed() { return before >= 0 && after - before >= 1024 * 1024; }
    }

    /** {@code trim}: the temporary files of every app; {@code chosen}: the apps to close, null for every open one, an empty list for none */
    public static Done clean(Context c, boolean trim, List<String> chosen) { return clean(c, trim, chosen, false); }

    /** the home's button: the files, and the apps in the last way */
    public static Done cleanAsLast(Context c) {
        TvCleanLast.Way w = way(c);
        return clean(c, true, w == TvCleanLast.Way.PICKS ? picks(c) : null, w == TvCleanLast.Way.ALL);
    }

    private static Done clean(Context c, boolean trim, List<String> chosen, boolean every) {
        final Done d = new Done();
        final Collection<String> apps = apps(c), use = inUse(c);
        String no = with(c, true, (s, t) -> {
            TvClean.Result r = every ? t.all(trim, apps, use) : trim && chosen != null && chosen.isEmpty() ? t.trim() : t.clean(trim, chosen, apps, use);
            d.trimmed = r.trimmed;
            d.before = r.before < 0 ? -1 : r.before * 1024;
            d.after = r.after < 0 ? -1 : r.after * 1024;
            d.closed = r.closed;
            d.wanted = chosen != null && chosen.isEmpty() ? 0 : r.wanted;
            boolean closes = chosen == null || !chosen.isEmpty();
            if (closes && r.wanted < 0) d.sorry = S.t("ما سكّرنا شي، التلفزيون ما قال لنا وش يشتغل الحين.");   // R-1747: asked for and not done is said, on the home too
            if (r.refused) d.sorry = S.t("ما قدرنا نمسح الملفات المؤقتة. جرّب مرة ثانية.");
            if (r.end == TvClean.End.OLD_ADDON) d.sorry = S.t("حدّث إضافات تلفزيونك، وجرّب مرة ثانية");
            if (r.end == TvClean.End.CUT) d.sorry = S.t("انقطع الاتصال بالتلفزيون في النص. جرّب مرة ثانية.");
        });
        if (!no.isEmpty()) d.sorry = no;
        if (d.trimmed) prefs(c).edit().putLong("last", System.currentTimeMillis()).apply();
        return d;
    }

    /** «الكل» (R-1681); kept as «all», never as picks */
    public static Done closeAll(Context c) {
        Done d = clean(c, false, null, true);
        if (d.sorry.isEmpty() && d.closed >= 0) prefs(c).edit().putString("how", TvCleanLast.ALL).apply();
        return d;
    }

    /** the ones the person picked; they are kept as the last picks */
    public static Done closePicked(Context c, List<String> picks) {
        Done d = clean(c, false, picks);
        if (d.sorry.isEmpty() && d.closed >= 0) prefs(c).edit().putString("how", TvCleanLast.PICKS).putString("picks", TvCleanLast.write(picks)).apply();
        return d;
    }

    /** turns these on again: {the refused ones}, or null and {@code sorry} in {@code why[0]} */
    public static List<String> backOn(Context c, List<String> which, String[] why) {
        final List<String> left = new ArrayList<>();
        why[0] = with(c, true, (s, t) -> left.addAll(t.backOn(new FileStore(c), which)));
        return why[0].isEmpty() ? left : null;
    }

    /** what the setup turned off, from our own list (no line needed; the TV may have turned some on since) */
    public static int written(Context c) { return SetupEngine.turnedOff(new FileStore(c)).size(); }

    /** without a line: our own two apps' temporary files (CacheSweep), as the settings' row does. The bytes freed */
    public static long ours(Context c) {
        long n = CacheSweep.clear(c.getCacheDir());
        try {
            android.os.Bundle b = !sa.urtv.home.PhoneApps.saverIsOurs(c) ? null : c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "clear_cache", null, null);
            if (b != null) n += Math.max(0, b.getLong("bytes", 0));
        } catch (RuntimeException ignored) { }   // no screensaver on this TV, or an older one
        return n;
    }
}
