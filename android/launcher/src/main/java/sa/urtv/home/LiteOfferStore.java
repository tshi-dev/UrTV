package sa.urtv.home;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;

/** What LiteOffer asks about this TV, its count and its answer (the «ram» preferences). due, shown and answer read the disk or the system: never on the UI thread. */
final class LiteOfferStore {
    private LiteOfferStore() { }

    static final String SHOWN = "offer_shown", SHOWN_AT = "offer_at", ANSWERED = "offer_answered";
    static final String ASK = S.n("تلفزيونك بطيء شوي؟ «الوضع الخفيف» يخفّف الحركات والصور"), YES = S.n("شغّله"), NO = S.n("مو الحين"),
            DONE = S.n("شغّلنا «الوضع الخفيف». تطفيه من الإعدادات"), FAILED = S.n("ما اشتغل «الوضع الخفيف»: شغّله من الإعدادات");

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("ram", Context.MODE_PRIVATE); }

    static boolean due(Context c) {
        try {
            SharedPreferences p = sp(c);
            long now = System.currentTimeMillis();
            String lite = p.getString("lite", "auto");
            boolean answered = p.getBoolean(ANSWERED, false);
            if (!LiteOffer.due(lite, false, true, answered, p.getInt(SHOWN, 0), p.getLong(SHOWN_AT, 0), now)) return false;   // most TVs' answer after a choice: nothing more is read
            boolean weak = LiteOffer.weak(Ram.found(c) == Ram.LOW, CpuClass.weak(Runtime.getRuntime().availableProcessors(), CpuClass.maxKhz()), gles(c), LiteAutoStore.on(c));
            if (!LiteOffer.due(lite, Ram.low(c), weak, answered, p.getInt(SHOWN, 0), p.getLong(SHOWN_AT, 0), now)) return false;
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            return am == null || !am.isMusicActive();   // a video or a song of any app plays: not over it
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int gles(Context c) {
        return ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getDeviceConfigurationInfo().reqGlEsVersion;
    }

    static void shown(Context c) {
        SharedPreferences p = sp(c);
        p.edit().putInt(SHOWN, p.getInt(SHOWN, 0) + 1).putLong(SHOWN_AT, System.currentTimeMillis()).commit();
    }

    /** the settings' own question was answered (ConfigProvider «lite_asked»), or an answer here: never asked again */
    static void answered(Context c) { if (!sp(c).getBoolean(ANSWERED, false)) sp(c).edit().putBoolean(ANSWERED, true).apply(); }

    /** the answer, kept here and in the screensaver's settings (its row «الوضع الخفيف» is the one place to change it); false: «شغّله» was not saved */
    static boolean answer(Context c, boolean yes) {
        answered(c);
        boolean ok = false;
        try {
            Bundle e = new Bundle();
            e.putString(yes ? "lite" : "lite_asked", yes ? "on" : "1");
            Bundle r = c.getApplicationContext().getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "phone_set", null, e);
            ok = r != null && r.getBoolean("ok");
        } catch (RuntimeException ignored) { }
        if (yes && ok) Ram.lite(c, "on");
        return ok || !yes;
    }
}
