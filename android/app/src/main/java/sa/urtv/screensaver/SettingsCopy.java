package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import android.os.Bundle;
import java.util.Map;
import java.util.Set;

/**
 * 4.4 (a report: «a reinstall of the screensaver reset its preferences»). The home keeps a copy of this app's settings (it asks ConfigProvider's
 * «settings_copy», READ_CONFIG, and keeps the text in its own files: sa.urtv.home.SaverSettingsCopy). A fresh install of this app, with nothing of its
 * own saved yet, asks the home for it once («saver_settings_copy» on its now-playing provider, READ_NOW_PLAYING), on a thread, only from a home that
 * carries our own signature, and takes it in whole (SettingsCopyRule.decode) or not at all.
 */
final class SettingsCopy {
    private SettingsCopy() { }

    static final String HOME_PKG = "sa.urtv.home";
    static final String HOME_AUTHORITY = "sa.urtv.home.nowplaying";
    static final String TRIED = "settings_copy_tried", PENDING = "settings_copy_pending";
    private static final java.util.concurrent.atomic.AtomicBoolean BUSY = new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile boolean later;   // later: the home did not answer in this process, the next start of the app asks again
    static final String STARTS = "settings_copy_starts";
    static final int MAX_STARTS = 5;

    /**
     * ConfigProvider's answer to the home: the settings as text; null while a fresh install has not asked for the home's copy yet (the home must not
     * keep a fresh install's defaults over the person's settings before they came back)
     */
    static String export(Context c) {
        new Prefs(c);   // a fresh install starts its restore here when this is its first question
        if (BUSY.get() || c.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).getBoolean(PENDING, false)) return null;
        return SettingsCopyRule.encode(c.getSharedPreferences("settings", Context.MODE_PRIVATE).getAll());
    }

    /** a restore was asked for and has not been tried yet (the process ended before its thread ran) */
    static boolean pending(Context c) {
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        return app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).getBoolean(PENDING, false);
    }

    static final String GUESSED = "settings_style_guess";
    /** R-1767: the settings' style was written by the app itself (Prefs.settingsStyle) while the home's copy is still to come: not a choice of the person's, so the copy may write over it */
    static void guessed(Context c, String style) {
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        if (pending(app)) app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).edit().putString(GUESSED, style).apply();
    }

    /** Prefs' first start on a fresh install: the home's copy is asked for on a thread, once; never on the UI thread */
    static void restoreSoon(Context c, Set<String> ownKeys, boolean lost) {
        final Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        final SharedPreferences seen = app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE);
        if (BUSY.get() || later) return;
        final boolean pending = seen.getBoolean(PENDING, false);
        if (!pending && !lost && !SettingsCopyRule.shouldRestore(ownKeys, seen.getBoolean(TRIED, false))) return;
        if (!BUSY.compareAndSet(false, true)) return;   // Prefs is made on the UI thread and on the provider's
        if (!pending) seen.edit().putBoolean(PENDING, true).putBoolean(TRIED, true).apply();   // once per install: a person who resets the settings later is not overruled
        final Set<String> first = new java.util.HashSet<>(ownKeys);   // R-1464: what is saved while the home is asked is the person's own choice
        Thread t = new Thread(() -> {
            boolean noAnswer = false, notWritten = false;
            try {
                Bundle b = null;
                int tries = 0;
                while (b == null && tries < 4) {   // F138: a home that is being updated, starting or slow is asked again (5, 10, 20 s); null = it died while answering
                    if (tries > 0) Thread.sleep(2500L << tries);
                    tries++;
                    if (!homeIsOurs(app)) continue;   // also a home that is being replaced by an update right now: looked for again
                    try { b = app.getContentResolver().call(Uri.parse("content://" + HOME_AUTHORITY), "saver_settings_copy", null, null); } catch (RuntimeException ignored) { }
                }
                if (b == null) { noAnswer = true; return; }
                boolean keepOwn = lost || pending || tries > 1;   // not the first moment of a fresh install: what is here already (the kept city, a choice made meanwhile) stays
                Map<String, Object> vals = SettingsCopyRule.decode(b.getString("copy"));
                if (vals == null) return;
                SharedPreferences sp = app.getSharedPreferences("settings", Context.MODE_PRIVATE);
                SharedPreferences.Editor e = sp.edit();
                boolean guess = SettingsCopyRule.guess(seen.getString(GUESSED, null), sp.getString("settingsStyle", null));
                for (Map.Entry<String, Object> v : vals.entrySet()) {
                    if (guess && SettingsCopyRule.STYLE.contains(v.getKey())) { e.putString(v.getKey(), String.valueOf(v.getValue())); continue; }
                    if ((keepOwn || !first.contains(v.getKey())) && SettingsCopyRule.staysOwn(v.getKey(), sp.contains(v.getKey()))) continue;
                    Object x = v.getValue();
                    if (x instanceof Boolean) e.putBoolean(v.getKey(), (Boolean) x);
                    else if (x instanceof Integer) e.putInt(v.getKey(), (Integer) x);
                    else if (x instanceof Long) e.putLong(v.getKey(), (Long) x);
                    else if (x instanceof Float) e.putFloat(v.getKey(), (Float) x);
                    else if (x instanceof String) e.putString(v.getKey(), (String) x);
                    else if (x instanceof Set) { @SuppressWarnings("unchecked") Set<String> s = (Set<String>) x; e.putStringSet(v.getKey(), s); }
                }
                if (!e.commit()) { notWritten = true; return; }   // R-1464: a full disk: nothing came back, so the home's good copy stays and the next start asks again
                LookKeep.forget();
                CityKeep.again(app, sp);
                android.util.Log.i("UrTVSaver", "settings restored from the home's copy: " + vals.size() + " values");
                app.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(app.getPackageName()));   // a dream or a page already up starts over with them
            } catch (RuntimeException | InterruptedException ignored) {   // refused: the defaults stay
            } finally {
                int starts = SettingsCopyRule.startsAfter(seen.getInt(STARTS, 0), MAX_STARTS, !noAnswer, notWritten);
                later = noAnswer || notWritten;
                // answered (or no home of ours): from now on the home may keep a copy of what is here. No answer: its good copy is not written over, the next starts ask again
                seen.edit().putBoolean(PENDING, starts < MAX_STARTS).putInt(STARTS, starts < MAX_STARTS ? starts : 0).commit();
                BUSY.set(false);
            }
        }, "settings-restore");
        t.setDaemon(true);
        t.start();
    }

    /** keys a backup never writes here, whatever the home sends: the copy's own NEVER, the tasks, the updates' own */
    static final Set<String> BACKUP_NEVER = new java.util.LinkedHashSet<>(java.util.Arrays.asList("tasks", "taskSeq", "autoUpdate", "latestChannel", "latestVersion"));

    /**
     * 4.4 «نسخة احتياطية»: the values the person confirmed on the home's screen (ConfigProvider «phone_backup_restore», PHONE_SETTINGS: our signature
     * only). Taken whole or not at all (one commit); a key stored here with another type, a NEVER key, the tasks and the updates' keys are left out;
     * a key that held nothing when the file was made is removed. The written count, or -1 when nothing was (no copy, a bad one, the write failed).
     */
    static int applyBackup(Context c, String text) {
        Map<String, Object> vals = SettingsCopyRule.decodeBackup(text);
        if (vals == null) return -1;
        SharedPreferences sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        Map<String, ?> have = sp.getAll();
        SharedPreferences.Editor e = sp.edit();
        int n = 0;
        boolean removed = false;
        for (Map.Entry<String, Object> v : vals.entrySet()) {
            String k = v.getKey();
            Object x = v.getValue(), old = have.get(k);
            if (SettingsCopyRule.NEVER.contains(k) || BACKUP_NEVER.contains(k)) continue;
            if (x == null) { e.remove(k); removed = true; n++; continue; }
            if (x instanceof Set || old != null && old.getClass() != x.getClass()) continue;
            if (x instanceof Boolean) e.putBoolean(k, (Boolean) x);
            else if (x instanceof Integer) e.putInt(k, (Integer) x);
            else if (x instanceof Long) e.putLong(k, (Long) x);
            else if (x instanceof Float) e.putFloat(k, (Float) x);
            else if (x instanceof String) e.putString(k, (String) x);
            else continue;
            n++;
        }
        // before the removal: with no city, or next to nothing left, the next Prefs would take the settings for lost ones and bring back the kept city and the home's copy
        if (removed && !c.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).edit().putBoolean(TRIED, true).commit()) return -1;
        if (vals.containsKey("cityName") && vals.get("cityName") == null && !CityKeep.forget(c)) return -1;
        if (!e.commit()) return -1;
        LookKeep.forget();   // the earlier looks are the file's now
        CityKeep.again(c, sp);
        android.util.Log.i("UrTVSaver", "settings restored from a backup: " + n + " values");
        c.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(c.getPackageName()));   // a dream or a page already up starts over with them
        return n;
    }

    /** the provider is the home's, and the home is signed with our key (a squatting app cannot hand us settings) */
    static boolean homeIsOurs(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            ProviderInfo pi = pm.resolveContentProvider(HOME_AUTHORITY, 0);
            return pi != null && HOME_PKG.equals(pi.packageName) && pm.checkSignatures(c.getPackageName(), HOME_PKG) == PackageManager.SIGNATURE_MATCH;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
