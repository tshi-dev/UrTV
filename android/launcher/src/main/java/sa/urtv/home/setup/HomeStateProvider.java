package sa.urtv.home.setup;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;
import android.os.SystemClock;

/**
 * 4.4: the one writer of HomeTrust's file, in the rescue's process (android:process=":rescue"), one change at a time. The manifest guards it with the signature permission
 * our two apps share; the add-on may only ask TRUST, every other word is this app's own. No activity, no WebView and no start-up work of the home runs in this process.
 */
public final class HomeStateProvider extends ContentProvider {
    private static final Object LOCK = new Object();

    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        Bundle out = new Bundle();
        final Context c = getContext();
        if (c == null || method == null) return out;
        if (HomeState.TRUST.equals(method)) {
            HomeTrust t = HomeState.read(c);
            boolean held = HomeState.held(c);
            out.putBoolean(HomeState.TAKE, t.mayWatch() && !held);
            out.putBoolean(HomeState.FILTER, t.mayFilter() && !held);
            return out;
        }
        if (Binder.getCallingUid() != Process.myUid()) return out;
        switch (method) {
            case HomeState.SETTLE: out.putBoolean(HomeState.RESULT, settle(c)); break;
            case HomeState.ARM: {
                long until = extras == null ? 0 : extras.getLong(HomeState.UNTIL), left = until - SystemClock.elapsedRealtime();
                if (left <= 0 || left > HomeTrust.MAX_LIFE_MS) break;
                HomeTrust was = HomeState.read(c);
                HomeTrust t = (was.state == HomeTrust.State.TRIAL ? was : HomeTrust.of(HomeTrust.State.TRIAL).with("old", was.get("old"))).with("boot", HomeState.boot(c)).with("until", until);
                boolean ok = write(c, t, false, false) && new SetupDeadman(c).arm((int) (left / 1000) + 1);
                out.putBoolean(HomeState.RESULT, ok);
                break;
            }
            case HomeState.FIELD: {
                String k = extras == null ? "" : extras.getString(HomeState.KEY, "");
                if (!k.matches("watch|step|ready|switched")) break;
                synchronized (LOCK) {
                    HomeTrust t = HomeState.read(c);
                    if (t.state != HomeTrust.State.TRIAL) break;
                    out.putBoolean(HomeState.RESULT, save(c, t.with(k, extras.getString(HomeState.VALUE, ""))));
                }
                Rescue.tellAddon(c);
                break;
            }
            case HomeState.PASS: {
                HomeTrust t = HomeState.read(c);
                boolean ok = write(c, HomeTrust.of(HomeTrust.State.PASSED).with("build", sa.urtv.home.BuildConfig.VERSION_CODE).with("fw", android.os.Build.FINGERPRINT)
                    .with("at", System.currentTimeMillis()).with("watch", t.get("watch")), false, false);
                if (ok) { new SetupDeadman(c).disarm(); Rescue.tellAddon(c); }
                out.putBoolean(HomeState.RESULT, ok);
                break;
            }
            case HomeState.FAIL: out.putBoolean(HomeState.RESULT, true); Rescue.start(c, arg, true, null); break;
            case HomeState.CLEAR: out.putBoolean(HomeState.RESULT, write(c, HomeTrust.of(HomeTrust.State.NONE), false, false)); Rescue.tellAddon(c); break;
            default: break;
        }
        return out;
    }

    /** the first state on this TV */
    static boolean settle(Context c) {
        synchronized (LOCK) {
            FileStore f = new FileStore(c);
            if (f.get(HomeTrust.FILE) != null || f.get(HomeTrust.KNOWN) != null) return true;
            HomeTrust t = HomeState.first(c, f);
            if (t.state != HomeTrust.State.FAILED) return save(c, t);
        }
        Rescue.start(c, "old_switch", false, null);   // a home switch of an older version that was cut in the middle
        return true;
    }

    /** {@code rescue}: only Rescue says true */
    static boolean write(Context c, HomeTrust t, boolean rescue, boolean first) {
        synchronized (LOCK) {
            String no = HomeTrust.refused(HomeState.read(c), t.state, rescue, first);
            if (no != null) { android.util.Log.w("UrTVRescue", "home state: refused"); return false; }
            return save(c, t);
        }
    }

    private static boolean save(Context c, HomeTrust t) {
        try {
            FileStore f = new FileStore(c);
            if (f.get(HomeTrust.KNOWN) == null) f.put(HomeTrust.KNOWN, "1\n");
            f.put(HomeTrust.FILE, t.text());
            return true;
        } catch (java.io.IOException e) {
            android.util.Log.w("UrTVRescue", "home state: not saved");
            return false;
        }
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
