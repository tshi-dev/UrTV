package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;

import java.util.concurrent.Executor;

/**
 * 4.5 «صباح المدرسة»: what the family chose, in a file of its own on this TV (off until they turn it on; it is in no backup, no report and no log, for the days' words are the children's),
 * and the ministry's breaks, the file the countdown's «إجازات المدارس» goes by too (urtv-data calendar/sa-school.json), kept here and asked for only while this is on. The home owns it, as
 * it owns «وضع الضيوف»; the screensaver has only the word that it is on (its SchoolMask) and asks for the rest in those minutes (SchoolNow).
 */
final class School {
    private School() { }

    static final String PREFS = "school";
    private static final String NAME = "sa-school.json", PATH = "calendar/sa-school.json";
    private static final long OLD_MS = 7 * 24 * 3600_000L, TRY_MS = 6 * 3600_000L;
    private static final Object TELL = new Object();
    private static final ContentFile.Kept FILE = new ContentFile.Kept(NAME);
    private static Object readOf;
    private static long[][] read;
    private static volatile long tried = -TRY_MS;

    static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getBoolean("on", false); }

    static SchoolRule.Plan plan(Context c) {
        SharedPreferences p = prefs(c);
        SchoolRule.Plan q = new SchoolRule.Plan();
        q.on = p.getBoolean("on", false);
        q.first = SchoolRule.time(p.getInt("first", SchoolRule.USUAL));
        int second = p.getInt("second", SchoolRule.NONE), ramadan = p.getInt("ramadan", SchoolRule.NONE);
        q.second = second == SchoolRule.NONE ? second : SchoolRule.time(second);
        q.ramadan = ramadan == SchoolRule.NONE ? ramadan : SchoolRule.time(ramadan);
        q.days = p.getInt("days", SchoolRule.WEEK);
        for (int i = 0; i < 7; i++) q.words[i] = p.getString("word" + i, "");
        q.free = days(p.getString("free", ""));
        q.shutDay = p.getLong("shut_day", 0);
        q.shutTo = p.getInt("shut_to", SchoolRule.NONE);
        return q;
    }

    private static long[] days(String csv) {
        java.util.List<Long> l = new java.util.ArrayList<>();
        for (String s : csv.split(",")) if (s.matches("[0-9]{1,7}")) l.add(Long.parseLong(s));
        long[] out = new long[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }

    // ---------------------------------------------------------------- what is pressed

    static void set(Context c, boolean yes) { prefs(c).edit().putBoolean("on", yes).remove("shut_day").remove("shut_to").apply(); tell(c); }

    /** «ما نبيها» on the page, here or on the screensaver: off for good, and where it is turned on again. Its times and words stay for that day */
    static void never(Context c) {
        set(c, false);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> Say.make(c, S.t("انطفى صباح المدرسة. ترجّعه من الإعدادات، العائلة والجوال"), android.widget.Toast.LENGTH_LONG).show());
    }

    static void keep(Context c, String key, int v) { prefs(c).edit().putInt(key, v).apply(); }

    static void word(Context c, int weekday, String words) { prefs(c).edit().putString("word" + weekday, SchoolRule.clean(words)).apply(); }

    /** «اليوم ما فيه مدرسة», «غداً ما فيه مدرسة» */
    static void free(Context c, long today, long day, boolean yes) {
        StringBuilder b = new StringBuilder();
        for (long f : SchoolRule.free(plan(c).free, today, day, yes)) b.append(b.length() > 0 ? "," : "").append(f);
        prefs(c).edit().putString("free", b.toString()).apply();
    }

    /** the page is closed for this day up to this time of leaving (SchoolRule.ALL_DAY: the whole of it), on the home and the screensaver */
    static void shut(Context c, long day, int to) { prefs(c).edit().putLong("shut_day", day).putInt("shut_to", to).apply(); }

    /** the Hijri year whose Ramadan was asked about */
    static int asked(Context c) { return prefs(c).getInt("asked", 0); }

    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    // ---------------------------------------------------------------- the breaks

    /** the ministry's breaks as they were last read; null: none yet. Never the disk */
    static synchronized long[][] breaks() {
        Object v = FILE.value();
        if (v == null) return null;
        if (v != readOf) { readOf = v; read = SchoolRule.breaks(v); }
        return read;
    }

    /** off the UI thread, and only while it is on: the kept file, and a new one once a week (tried again some hours after it did not come) */
    static void load(Context c) {
        final Context app = c.getApplicationContext();
        FILE.load(app);
        long at = SystemClock.elapsedRealtime();
        if (at - tried < TRY_MS) return;
        tried = at;
        ContentFile.refresh(app, PATH, NAME, OLD_MS, () -> FILE.load(app));
    }

    static void load(final Context c, Executor io) { final Context app = c.getApplicationContext(); io.execute(() -> load(app)); }

    // ---------------------------------------------------------------- the screensaver

    /** it hears at once that this is on or off, on a thread; each telling says what stands when its turn comes */
    private static void tell(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (TELL) {   // a lock of its own: the page reads the breaks under the class's, on the UI thread, and this waits for another app
                Bundle b = new Bundle();
                b.putInt("on", on(app) ? 1 : 0);
                try { Bundle told = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "school_mask", null, b); } catch (RuntimeException ignored) { }   // not installed, or older: it asks by itself
            }
        }, "school-tell").start();
    }
}
