package sa.urtv.screensaver;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Looper;
import android.os.Process;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** The Android side of MoveExportRule, for ConfigProvider. Read only; nothing in 4.4 calls it. */
final class MoveExport {
    private MoveExport() { }

    private static volatile Map<String, MoveExportRule.Entry> listed;

    /** the caller of the running provider call: our permission and our key */
    static boolean callerAllowed(Context c) {
        return MoveExportRule.allowed(
                c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") == PackageManager.PERMISSION_GRANTED,
                c.getPackageManager().checkSignatures(Binder.getCallingUid(), Process.myUid()) == PackageManager.SIGNATURE_MATCH);
    }

    /** the list as JSON, on the caller's binder thread (never the main one); null: not now (a restore is pending, a file cannot be read) */
    static synchronized String list(Context c) {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        new Prefs(c);
        if (SettingsCopy.pending(c)) return null;
        Map<String, Map<String, ?>> prefs = new LinkedHashMap<>();
        for (String name : MoveExportRule.PREFS) prefs.put(name, c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll());
        try {
            listed = MoveExportRule.list(c.getFilesDir(), new File(c.getCacheDir(), "move_export"), prefs);
        } catch (IOException e) {
            listed = null;
            android.util.Log.w("UrTVSaver", "move export: a file could not be read");
            return null;
        }
        return MoveExportRule.json(listed);
    }

    static File open(String name) { return MoveExportRule.open(listed, name); }
}
