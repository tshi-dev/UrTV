package sa.urtv.home.setup;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

/**
 * 4.4: the one writer of HomeTrust's file, in the rescue's process (android:process=":rescue"); what may be written is HomeBook's. The manifest guards it with the signature permission
 * our two apps share; the add-on may only ask TRUST, every other word is this app's own. No activity, no WebView and no start-up work of the home runs in this process.
 */
public final class HomeStateProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        Bundle out = new Bundle();
        final Context c = getContext();
        if (c == null || method == null) return out;
        if (HomeState.TRUST.equals(method)) {
            HomeTrust t = HomeState.read(c);
            boolean held = HomeState.held(c) || HomeState.resting(c);   // R-716: while ours rests nothing of it is brought over the TV's own home
            out.putBoolean(HomeState.TAKE, t.mayWatch() && !held);
            out.putBoolean(HomeState.FILTER, t.mayFilter() && !held);
            return out;
        }
        if (Binder.getCallingUid() != Process.myUid()) return out;
        HomeBook book = HomeState.book(c);
        Bundle x = extras == null ? new Bundle() : extras;
        boolean ok;
        switch (method) {
            case HomeState.SETTLE: settle(c); ok = true; break;
            case HomeState.START: {
                String id = book.start(x.getLong(HomeState.FOR));
                out.putString(HomeState.ID, id);
                ok = !id.isEmpty();
                break;
            }
            case HomeState.EXTEND: ok = book.extend(arg, x.getLong(HomeState.FOR)); break;
            case HomeState.FIELD: ok = book.field(arg, x.getString(HomeState.KEY, ""), x.getString(HomeState.VALUE, "")); break;
            case HomeState.PASS: ok = book.pass(arg); break;
            case HomeState.FAIL: ok = Rescue.on(c, book.fail(arg, x.getString(HomeState.VALUE, "")), true, null); break;
            case HomeState.DUE: ok = Rescue.on(c, book.due(arg), true, null); break;
            case HomeState.PAID: ok = HomeState.pay(c); break;
            case HomeState.ASKED: ok = book.asked(); break;
            case HomeState.CLEAR: ok = book.clear(); break;
            case HomeState.LIVES: ok = lives(c); break;
            default: return out;
        }
        out.putBoolean(HomeState.RESULT, ok);
        if (ok) changed(c);
        if (ok && !HomeState.FAIL.equals(method) && !HomeState.DUE.equals(method) && !HomeState.EXTEND.equals(method) && !HomeState.SETTLE.equals(method)) Rescue.tellAddon(c);
        return out;
    }

    /** R-716: written here only (and by HomeCare, in this process) */
    static boolean lives(Context c) {
        HomeRest r = HomeState.rest(c);
        r.lives();
        return write(c, r);
    }

    static boolean write(Context c, HomeRest r) {
        try { new FileStore(c).put(HomeRest.FILE, r.text()); return true; } catch (java.io.IOException e) { return false; }
    }

    /** the home's screen keeps the state in memory (HomeDoor): it reads it again */
    static void changed(Context c) {
        try { c.getContentResolver().notifyChange(Uri.parse("content://" + HomeState.AUTHORITY), null); } catch (RuntimeException ignored) { }
    }

    /** the first state on this TV; an old switch that was cut in the middle is the rescue's. Later: a debt that somebody settled meanwhile (a computer) */
    static void settle(Context c) {
        FileStore f = new FileStore(c);
        if (f.get(HomeTrust.FILE) != null) { if (f.trust().owed() && HomeState.pay(c)) changed(c); return; }
        HomeTrust t = HomeState.first(c, f);
        if (Rescue.on(c, HomeState.book(c).settle(t), false, null)) return;
        if (t != null && "1".equals(t.get("lost"))) SetupHook.homeLost(c);
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
