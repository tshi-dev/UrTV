package sa.urtv.home;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 4.4 «نسخة احتياطية»: what BackupRule writes and reads, on the TV. The screensaver's settings come from its ConfigProvider («settings_copy», the
 * same copy the home keeps for a reinstall: SaverSettingsCopy) and go back through «phone_backup_restore» (PHONE_SETTINGS, our signature); the
 * home's own and the adhan's are this app's files. Never on the UI thread (a provider of another app, files). A saved file is in the TV's
 * Download/UrTV (Android 10+, MediaStore, no permission), else in this app's own external folder.
 */
public final class Backup {
    private Backup() { }

    static final String SAVER_AUTHORITY = "sa.urtv.screensaver.config", SAVER_PKG = "sa.urtv.screensaver";
    static final String FOLDER = "UrTV", PREFIX = "urtv-backup-", MIME = "application/json";

    /** the sections as this TV has them now; the screensaver's two are missing (null) when it did not answer, is not ours or is older */
    static Map<String, Map<String, ?>> now(Context c) {
        Map<String, Map<String, ?>> m = new LinkedHashMap<>();
        m.put(BackupRule.SAVER, saver(c));
        m.put(BackupRule.HOME, Dock.prefs(c).getAll());
        sa.urtv.home.tilawah.BackupTilawah.migrate(c);
        m.put(BackupRule.ADHAN, c.getSharedPreferences("tilawah", Context.MODE_PRIVATE).getAll());
        m.put(BackupRule.CONTROL, c.getSharedPreferences("control", Context.MODE_PRIVATE).getAll());
        m.put(BackupRule.DUAS, Collections.singletonMap("items", sa.urtv.home.tilawah.BackupTilawah.duas(c)));
        m.put(BackupRule.GAMES, games(c));
        List<TaughtKeys.Key> keys = Dock.taught(c);
        Map<String, Object> taught = new LinkedHashMap<>();
        taught.put("model", Build.MANUFACTURER + " " + Build.MODEL);
        taught.put("keys", TaughtKeys.line(keys));
        taught.put("names", TaughtKeys.namesLine(TaughtKeys.names(Dock.prefs(c).getString("taught_names", ""), keys)));
        m.put(BackupRule.TAUGHT, taught);
        m.put(BackupRule.ICONS, IconStore.copy(c));
        return m;
    }

    /** the file's text for what the TV has now */
    public static String file(Context c) {
        String made = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new java.util.Date());
        return BackupRule.encode(now(c), made, BuildConfig.MARKETING);
    }

    /** the screensaver's settings, or null (no answer, a fresh install still waiting for its own copy, another signer) */
    private static Map<String, Object> saver(Context c) {
        if (!saverIsOurs(c)) return null;
        try {
            Bundle b = c.getContentResolver().call(Uri.parse("content://" + SAVER_AUTHORITY), "settings_copy", null, null);
            return BackupRule.fromCopy(b == null ? null : b.getString("copy"));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** the games' settings (the screensaver's «games_copy»), or null: no answer, or a screensaver older than that call */
    private static Map<String, Object> games(Context c) {
        if (!saverIsOurs(c)) return null;
        try {
            Bundle b = c.getContentResolver().call(Uri.parse("content://" + SAVER_AUTHORITY), "games_copy", null, null);
            if (b == null || b.getString("copy") == null) return null;
            Map<String, Object> m = BackupRule.fromCopy(b.getString("copy"));
            return m != null ? m : new LinkedHashMap<String, Object>();   // nothing chosen yet
        } catch (RuntimeException e) {
            return null;
        }
    }

    static boolean saverIsOurs(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            ProviderInfo pi = pm.resolveContentProvider(SAVER_AUTHORITY, 0);
            return pi != null && SAVER_PKG.equals(pi.packageName) && pm.checkSignatures(c.getPackageName(), SAVER_PKG) == PackageManager.SIGNATURE_MATCH;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Writes what the person confirmed: the screensaver's values first (another app: if it refuses, nothing of the home's is written either),
     * then the home's and the adhan's in one commit each. Then everything that reads them is told. Null on success, else what failed
     * («saver»: the screensaver did not take its part, nothing is written; «home»: this app's files), or what alone stayed behind while the rest is
     * back («no_saver»: there is no screensaver app here; «games»: it did not take the games' part, the last of its own).
     */
    static String restore(Context c, List<BackupRule.Change> changes) {
        Map<String, Object> saver = BackupRule.toWrite(changes, BackupRule.SAVER), home = BackupRule.toWrite(changes, BackupRule.HOME),
                adhan = BackupRule.toWrite(changes, BackupRule.ADHAN);
        Map<String, Object> games = BackupRule.toWrite(changes, BackupRule.GAMES);
        String left = null;
        if (!(saver.isEmpty() && games.isEmpty()) && !saverIsOurs(c)) { saver.clear(); games.clear(); left = "no_saver"; }   // «راح يتغيّر» said so: the home's own part still comes back
        if (!saver.isEmpty() && !send(c, "phone_backup_restore", saver)) return "saver";
        if (!games.isEmpty() && !send(c, "phone_games_restore", games)) left = "games";   // the screensaver's settings are written by now: the rest goes on, never half of it
        if (!put(Dock.prefs(c), home) || !put(c.getSharedPreferences("tilawah", Context.MODE_PRIVATE), adhan)) return "home";
        if (!adhan.isEmpty()) sa.urtv.home.tilawah.BackupTilawah.refresh(c);
        if (!put(c.getSharedPreferences("control", Context.MODE_PRIVATE), BackupRule.toWrite(changes, BackupRule.CONTROL))) return "home";
        Object duas = BackupRule.toWrite(changes, BackupRule.DUAS).get("items");
        if (duas != null && !sa.urtv.home.tilawah.BackupTilawah.restoreDuas(c, (String) duas, BackupRule::duaSound)) return "home";
        Map<String, Object> taught = BackupRule.toWrite(changes, BackupRule.TAUGHT);   // only for the same model of TV (BackupRule.changes)
        if (!taught.isEmpty()) {
            List<TaughtKeys.Key> keys = taught.containsKey("keys") ? TaughtKeys.parse((String) taught.get("keys")) : Dock.taught(c);
            String names = taught.containsKey("names") ? (String) taught.get("names") : Dock.prefs(c).getString("taught_names", "");
            if (!Dock.prefs(c).edit().putString("taught_keys", TaughtKeys.line(keys))
                    .putString("taught_names", TaughtKeys.namesLine(TaughtKeys.names(names, keys))).commit()) return "home";
        }
        for (Map.Entry<String, Object> e : BackupRule.toWrite(changes, BackupRule.ICONS).entrySet()) {   // R-1088: an app's picture; one that does not read leaves the app as it is
            if (e.getValue() == null) IconStore.clear(c, e.getKey()); else IconStore.put(c, e.getKey(), (String) e.getValue());
        }
        // everything that reads them, told once
        ConfigSnapshot.expire();
        c.sendBroadcast(new Intent(Dock.CHANGED).setPackage(c.getPackageName()));   // the favourites, the order, the hidden apps
        c.sendBroadcast(new Intent(MainActivity.LOOK_CHANGED).setPackage(c.getPackageName()), MainActivity.LOOK_PERMISSION);   // the look, at once
        if (!home.isEmpty() || !taught.isEmpty()) Dock.tellExtras(c);   // the remote's buttons, to the add-on
        if (!adhan.isEmpty() || saver.containsKey("cityName") || saver.containsKey("prayerMethod") || saver.containsKey("asr")) sa.urtv.home.tilawah.AdhanSync.reschedule(c);
        return left;
    }

    /** values to the screensaver, in its copy format; false when it did not take them */
    private static boolean send(Context c, String method, Map<String, Object> vals) {
        if (!saverIsOurs(c)) return false;
        try {
            Bundle in = new Bundle();
            in.putString("copy", BackupRule.toCopy(vals));
            Bundle out = c.getContentResolver().call(Uri.parse("content://" + SAVER_AUTHORITY), method, null, in);
            return out != null && out.getInt("written", -1) >= 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean put(SharedPreferences sp, Map<String, Object> vals) {
        if (vals.isEmpty()) return true;
        Map<String, ?> have = sp.getAll();
        SharedPreferences.Editor e = sp.edit();
        for (Map.Entry<String, Object> v : vals.entrySet()) {
            Object x = v.getValue(), old = have.get(v.getKey());
            if (x == null) { e.remove(v.getKey()); continue; }   // it held nothing when the file was made
            if (old != null && old.getClass() != x.getClass()) continue;   // stored here with another type: never a value that would not read
            if (x instanceof Boolean) e.putBoolean(v.getKey(), (Boolean) x);
            else if (x instanceof Integer) e.putInt(v.getKey(), (Integer) x);
            else if (x instanceof Long) e.putLong(v.getKey(), (Long) x);
            else if (x instanceof Float) e.putFloat(v.getKey(), (Float) x);
            else if (x instanceof String) e.putString(v.getKey(), (String) x);
        }
        return e.commit();
    }

    // ---- the files on the TV

    static final class Saved {
        final String name;
        final Uri uri;     // Android 10+: its MediaStore entry
        final File file;   // older: the file itself
        final long at;
        Saved(String name, Uri uri, File file, long at) { this.name = name; this.uri = uri; this.file = file; this.at = at; }
    }

    /** a new file's name: urtv-backup-2026-12-01-1530.json */
    public static String newName() {
        return PREFIX + new java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(new java.util.Date()) + ".json";
    }

    /** Saves the text as a new file; its place as the person reads it («Download/UrTV/…»), or null when it could not be written. */
    static String save(Context c, String text) {
        String name = newName();
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver cr = c.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, MIME);
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri u = null;
            try {
                u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (u == null) return saveOwn(c, name, bytes);
                try (OutputStream o = cr.openOutputStream(u)) {
                    if (o == null) throw new java.io.IOException("no stream");
                    o.write(bytes);
                }
                if (Build.VERSION.SDK_INT >= 29) {   // the same check as above, near the call (tests/api28_compile_test.py reads a few lines up)
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    cr.update(u, done, null, null);
                }
                return android.os.Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "/" + name;
            } catch (Exception e) {
                if (u != null) try { cr.delete(u, null, null); } catch (RuntimeException ignored) { }
                return saveOwn(c, name, bytes);
            }
        }
        return saveOwn(c, name, bytes);
    }

    private static File ownDir(Context c) {
        File base = c.getExternalFilesDir(null);
        return new File(base != null ? base : c.getFilesDir(), "backups");
    }

    private static String saveOwn(Context c, String name, byte[] bytes) {
        File dir = ownDir(c);
        if (!dir.isDirectory() && !dir.mkdirs()) return null;
        File f = new File(dir, name), part = new File(dir, name + ".part");
        try (OutputStream o = new FileOutputStream(part)) {
            o.write(bytes);
        } catch (Exception e) {
            part.delete();
            return null;
        }
        return part.renameTo(f) ? f.getAbsolutePath() : null;
    }

    /** the backups this app can read on the TV, the newest first */
    static List<Saved> list(Context c) {
        List<Saved> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 29) {
            String[] cols = {MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_MODIFIED};
            try (Cursor cur = c.getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cols,
                    MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?", new String[] {PREFIX + "%.json"}, MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
                while (cur != null && cur.moveToNext()) {
                    Uri u = android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cur.getLong(0));
                    out.add(new Saved(cur.getString(1), u, null, cur.getLong(2) * 1000L));
                }
            } catch (RuntimeException ignored) { }
        }
        File[] own = ownDir(c).listFiles();
        if (own != null) for (File f : own) if (f.getName().startsWith(PREFIX) && f.getName().endsWith(".json")) out.add(new Saved(f.getName(), null, f, f.lastModified()));
        Collections.sort(out, (a, b) -> Long.compare(b.at, a.at));
        return out.size() > 20 ? new ArrayList<>(out.subList(0, 20)) : out;
    }

    /** a saved file's text, at most BackupRule.MAX_CHARS; null when it cannot be read */
    static String read(Context c, Saved s) {
        try (InputStream in = s.uri != null ? c.getContentResolver().openInputStream(s.uri) : new FileInputStream(s.file)) {
            if (in == null) return null;
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                b.write(buf, 0, n);
                if (b.size() > BackupRule.MAX_CHARS * 4) return null;
            }
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    // ---- a backup the phone sent (/api/restore): held here until the person confirms it on the TV, never longer than a few minutes

    private static String pending;
    private static long pendingAt;
    static final long PENDING_MS = 5 * 60_000L;

    static synchronized void hold(String text) { pending = text; pendingAt = android.os.SystemClock.elapsedRealtime(); }

    static synchronized String takePending() {
        String t = pending;
        pending = null;
        return t != null && android.os.SystemClock.elapsedRealtime() - pendingAt <= PENDING_MS ? t : null;
    }

    /**
     * The phone sent a backup (/api/restore): checked here (BackupRule.decode), held, and the TV's screen opened on «راح يتغيّر» for the person to
     * confirm with the remote. Null when it was asked for (from behind another app Android 10+ may not open it: PhoneActions.restore says so), else the file's fault (not_backup, newer, empty, too_big) or «failed».
     */
    public static String fromPhone(Context c, String text) {
        BackupRule.Read r = BackupRule.decode(text);
        if (!r.ok()) return r.error;
        hold(text);
        try {
            c.startActivity(new Intent(c, BackupActivity.class).putExtra(BackupActivity.EXTRA_PHONE, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            return null;
        } catch (RuntimeException e) {
            return "failed";
        }
    }

    static Set<String> sections() { return new java.util.LinkedHashSet<>(java.util.Arrays.asList(BackupRule.SECTIONS)); }
}
