package sa.urtv.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * «إضافات تلفزيونك»: what the home asks of the add-on (ExtrasWords): status, type, press, sleep, power_menu, go_home, watch, notice (the corner notice over another app). Calls only (no rows); the manifest
 * guards it with ExtrasWords.PERMISSION, a signature permission: only our home (our key) gets in. Each answer is one fixed word or flag.
 */
public class ExtrasCallProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        Bundle out = new Bundle();
        if (getContext() == null || method == null) return out;
        // 4.4 beta 3 (the supervisor's hard condition): the paired route gives an adb shell; only our home, signed with our certificate, may use it
        if (method.startsWith("pair_") && !SignDigest.callerIs(getContext(), PairGuard.HOME)) {
            android.util.Log.w("UrTVPair", "refused: not our home");
            out.putString(ExtrasWords.ERROR, "refused");
            return out;
        }
        switch (method) {
            case ExtrasWords.STATUS:
                out.putBoolean(ExtrasWords.ON, ExtrasA11yService.enabled());
                out.putBoolean(ExtrasWords.WATCH, ExtrasA11yService.watchOn(getContext()));
                out.putBoolean(ExtrasWords.KEYS_OVER, ExtrasA11yService.keysOver(getContext()));   // 4.4 «علّم زر»: a taught button works over other apps here
                out.putBoolean(ExtrasWords.KEYS_LATER, ExtrasA11yService.keysLater(getContext()));   // R-630
                out.putBoolean(ExtrasWords.CAN_DRAW, ExtrasNotice.canDraw(getContext()));   // 4.4: the TV lets this app draw over apps (no service needed for that)
                break;
            case ExtrasWords.NOTICE:   // 4.4 «فوق تطبيق آخر»: the corner notice over the app in front
                out.putBoolean(ExtrasWords.RESULT, ExtrasNotice.show(getContext(), extras));
                break;
            case ExtrasWords.TYPE:
                out.putString(ExtrasWords.RESULT, ExtrasA11yService.typeText(getContext(), arg == null ? "" : arg,
                    extras != null && extras.getBoolean(ExtrasWords.APPEND), extras != null && extras.getBoolean(ExtrasWords.SEARCH)));
                break;
            case ExtrasWords.PRESS:
                out.putString(ExtrasWords.RESULT, ExtrasA11yService.press(arg));
                break;
            case ExtrasWords.SLEEP:
                out.putBoolean(ExtrasWords.RESULT, ExtrasA11yService.sleepNow());
                break;
            case ExtrasWords.POWER_MENU:   // «إعادة التشغيل» in «مركز التحكم»: the TV's own power menu
                out.putBoolean(ExtrasWords.RESULT, ExtrasA11yService.powerMenu());
                break;
            case ExtrasWords.GO_HOME:
                out.putBoolean(ExtrasWords.RESULT, ExtrasA11yService.goHome());
                break;
            case ExtrasWords.WATCH_TIME:   // 4.5: the home's sheet over the app in front
                out.putBoolean(ExtrasWords.RESULT, ExtrasA11yService.watchTime());
                break;
            case ExtrasWords.TRUST:   // 4.4: whether our home may be the TV's home changed (HomeTrust): off now, then asked again
                ExtrasA11yService.trustChanged();
                break;
            case ExtrasWords.WATCH:
                if ("on".equals(arg) || "off".equals(arg)) ExtrasA11yService.setWatch(getContext(), "on".equals(arg));
                if (ExtrasWords.ASIDE.equals(arg)) ExtrasA11yService.standAside();   // R-629
                if (ExtrasWords.WANTED.equals(arg) || ExtrasWords.UNWANTED.equals(arg)) ExtrasA11yService.setWanted(getContext(), ExtrasWords.WANTED.equals(arg));   // 4.4
                out.putBoolean(ExtrasWords.WATCH, ExtrasA11yService.watchOn(getContext()));
                out.putBoolean(ExtrasWords.WANTED, ExtrasA11yService.wanted(getContext()));
                if (ExtrasWords.HOME_KEY_ON.equals(arg) || ExtrasWords.HOME_KEY_OFF.equals(arg)) ExtrasA11yService.setHomeKey(getContext(), ExtrasWords.HOME_KEY_ON.equals(arg));   // 4.4 R3
                out.putBoolean(ExtrasWords.HOME_KEY, ExtrasA11yService.homeKey(getContext()) && KeyButton.homeCatchSafe());   // never «on» where this TV gets no filter (KeyFilterRule)
                if (ExtrasWords.KEY_FILTER_ON.equals(arg) || ExtrasWords.KEY_FILTER_OFF.equals(arg)) ExtrasA11yService.setKeyFilter(getContext(), ExtrasWords.KEY_FILTER_ON.equals(arg));   // R-408
                out.putBoolean(ExtrasWords.KEY_FILTER, ExtrasA11yService.keyFilter(getContext()));
                break;
            // 4.4 beta 3, wireless debugging: the home's setup only (the signature permission); each blocks the home's background thread, never a UI thread
            case ExtrasWords.PAIR_ARM: sa.urtv.home.pair.PairHost.arm(); break;
            case ExtrasWords.PAIR_DISARM: sa.urtv.home.pair.PairHost.disarm(); break;
            case ExtrasWords.PAIR_RETRY: sa.urtv.home.pair.PairHost.retry(); break;
            case ExtrasWords.PAIR_CODE: out.putString(ExtrasWords.RESULT, sa.urtv.home.pair.PairHost.submit(getContext(), arg)); break;
            case ExtrasWords.PAIR_STATUS:
                out.putString(ExtrasWords.STATE, sa.urtv.home.pair.PairHost.status());
                out.putString(ExtrasWords.WHY, sa.urtv.home.pair.PairHost.why());
                out.putBoolean(ExtrasWords.PAIRED, sa.urtv.home.pair.PairHost.paired(getContext()));
                out.putBoolean(ExtrasWords.AVAILABLE, sa.urtv.home.pair.PairHost.available());
                break;
            case ExtrasWords.PAIR_OPEN:
                try { out.putString(ExtrasWords.RESULT, sa.urtv.home.pair.PairHost.open(getContext())); }
                catch (java.io.IOException e) { out.putString(ExtrasWords.ERROR, String.valueOf(e.getMessage())); }
                break;
            case ExtrasWords.PAIR_RUN:
                try {
                    String cmd = extras == null ? null : extras.getString(ExtrasWords.COMMAND);
                    if (!PairGuard.allowed(cmd)) { android.util.Log.w("UrTVPair", "refused: not one of the setup's commands"); out.putString(ExtrasWords.ERROR, "not_allowed"); break; }
                    if (ExtrasWords.pairLate(extras.getLong(ExtrasWords.PAIR_AT), android.os.SystemClock.elapsedRealtime())) { android.util.Log.w("UrTVPair", "refused: it came too late"); out.putString(ExtrasWords.ERROR, "failed"); break; }
                    out.putString(ExtrasWords.RESULT, sa.urtv.home.pair.PairHost.run(extras.getString(ExtrasWords.PAIR_ID), cmd));
                } catch (java.io.IOException e) { out.putString(ExtrasWords.ERROR, "failed"); }
                break;
            case ExtrasWords.PAIR_EXEC:
                try {
                    android.net.Uri from = extras == null ? null : android.net.Uri.parse(extras.getString(ExtrasWords.URI, ""));
                    if (from == null || !"sa.urtv.home.pairfiles".equals(from.getAuthority())) throw new java.io.IOException("not the home's file");   // only the home's own one-time file
                    if (!PairGuard.allowed(extras.getString(ExtrasWords.COMMAND))) { android.util.Log.w("UrTVPair", "refused: not one of the setup's commands"); out.putString(ExtrasWords.ERROR, "not_allowed"); break; }
                    out.putString(ExtrasWords.RESULT, sa.urtv.home.pair.PairHost.exec(getContext(), extras.getString(ExtrasWords.PAIR_ID), extras.getString(ExtrasWords.COMMAND, ""), from, extras.getLong(ExtrasWords.SIZE)));
                } catch (java.io.IOException e) { out.putString(ExtrasWords.ERROR, "failed"); }
                break;
            case ExtrasWords.PAIR_CLOSE: sa.urtv.home.pair.PairHost.close(extras == null ? null : extras.getString(ExtrasWords.PAIR_ID)); break;
            case ExtrasWords.PAIR_FORGET: sa.urtv.home.pair.PairHost.forget(getContext()); break;
            case ExtrasWords.KEY_APPS:   // «أزرار الريموت»: the home's choices changed
                ExtrasA11yService.lockChanged(getContext());   // R-731
                ExtrasA11yService.fromHome(getContext(), arg, extras);   // 4.4: with the taught buttons and the locked apps (an older home sends none)
                break;
            case ExtrasWords.TEACH:   // 4.4 «علّم زر»: the next press goes to the home, for a few seconds
                out.putString(ExtrasWords.RESULT, ExtrasA11yService.teach(getContext(), "on".equals(arg)) ? ExtrasWords.TEACH_ON : ExtrasWords.TEACH_NOT);
                break;
            default:
                break;
        }
        return out;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
