package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateChannel;

/**
 * 4.3.3, «النسخ التجريبية»: while the beta channel is on, the home asks ONCE for a note, and only in two moments: after a beta update («انت على النسخة
 * التجريبية…») and after the app died and restarted («صار خطأ، تبي ترسل تقرير؟»). Both buttons open «أرسل تقرير» (ReportActivity: its few allowed lines, the QR
 * code, nothing is sent from the TV). The crash is remembered as a class name only (the same words Report.name allows); nothing else of it is kept. Off, none
 * of this shows (the crash note is dropped at the next start).
 */
final class BetaNotes {
    private BetaNotes() { }

    static final String PREFS = "beta_notes";

    /** the process of the home died on an exception: its class name is kept (apply may be lost with the process, so commit), then the old handler does what it did */
    static void hookCrashes(final Context app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("crash", Report.name(e.getClass().getName())).commit();
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    /** from MainActivity.onResume: one question at most, once */
    static void maybeAsk(final Activity a) {
        if (!OneAsk.may()) return;   // one question at a start: this one is kept for a later visit
        try {
            SharedPreferences sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String crash = sp.getString("crash", null);
            boolean beta = "beta".equals(UpdateChannel.cached());   // 4.3.3 hotfix: onResume is the UI thread: the kept word, never a query
            long code = PhoneUpdater.installedCode(a, a.getPackageName());
            String what = BetaNotesRule.what(beta, crash, sp.getLong("seen", 0), code);
            SharedPreferences.Editor e = sp.edit().remove("crash");   // asked, or dropped (off): never twice
            if (beta) e.putLong("seen", code);
            e.apply();
            if (what.isEmpty() || a.isFinishing()) return;
            OneAsk.asked();
            final boolean crashed = "crash".equals(what);
            final String error = crash;
            new Ask(a, crashed ? R.drawable.ic_info : R.drawable.ic_note, crashed ? S.t("صار خطأ، تبي ترسل تقرير؟") : S.t("انت على النسخة التجريبية، إذا شفت شي غريب أرسل ملاحظة"), null)
                .byItself()
                .answer(crashed ? S.t("أرسل تقرير") : S.t("أرسل ملاحظة"), () -> {
                    Intent i = new Intent(a, ReportActivity.class);
                    if (crashed) i.putExtra("error", error);
                    a.startActivity(i);
                    return true;
                })
                .answer(crashed ? S.t("لا") : S.t("تمام"), null)
                .safe()   // R-1827: it comes by itself, and a quick OK opened the report
                .show();
        } catch (RuntimeException ignored) { }
    }
}
