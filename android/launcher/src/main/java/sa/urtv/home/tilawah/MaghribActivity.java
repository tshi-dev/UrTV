package sa.urtv.home.tilawah;

import android.widget.Toast;

import java.util.List;

import sa.urtv.home.S;
import sa.urtv.home.Say;

/** «قبل المغرب»: off until the person turns it on; what it does, one row each (MaghribSettings, MaghribRule.fits). The same rows and focus as «الإقامة» (RowScreen). */
public class MaghribActivity extends RowScreen {
    private boolean busy;

    @Override Page first() {
        return new Page() {
            @Override public String title() { return S.t("قبل المغرب"); }
            @Override public String tagline() { return S.t("لأذان المغرب، كل يوم. واللي على HDMI والهوائي ما نغيّره"); }
            @Override public void rows(List<Row> out) {
                final android.content.Context c = MaghribActivity.this;
                final boolean on = MaghribSettings.on(c), count = MaghribSettings.count(c), hush = MaghribSettings.hush(c), back = MaghribSettings.back(c);
                out.add(Row.of(S.t("قبل المغرب"), on ? S.t("مفعّل") : S.t("متوقف"), () -> ask(!on, on || count || hush ? count : true, hush, back)));
                out.add(Row.of(S.t("العد قبل الأذان"), count ? S.t("مفعّل، سطر صغير فوق في آخر ١٠ دقائق، على شاشة UrTV وشاشة التوقف") : S.t("متوقف"), () -> ask(on && (!count || hush), !count, hush, back)));
                out.add(Row.of(S.t("هدوء وقت الأذان"), hush ? S.t("مفعّل، نوقف اللي شغّال. واللي ما يوقف نكتمه ٤ دقائق إذا الأذان مطفي") : S.t("متوقف"), () -> ask(on && (count || !hush), count, !hush, !hush)));
                out.add(Row.of(S.t("يكمل بعد الأذان"), back ? S.t("مفعّل، نكمّل اللي وقفناه بس. وبعض التطبيقات ما تكمل من نفسها") : S.t("متوقف"), () -> ask(on, count, hush || !back, !back)));
            }
        };
    }

    /** the city is a question to the screensaver, so the press is answered on a thread; the last switch that goes turns the whole off */
    private void ask(boolean on, boolean count, boolean hush, boolean back) {
        if (busy) return;
        busy = true;
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            Object r;
            try { r = MaghribSettings.order(app, new boolean[] {on, count, hush, back}, false); } catch (RuntimeException e) { r = "failed"; }
            final Object said = r;
            runOnUiThread(() -> {
                busy = false;
                if (isDestroyed() || isFinishing()) return;
                if (said instanceof String) Say.make(this, "city".equals(said) ? S.t("اختر مدينتك أول، عشان نعرف وقت المغرب عندك") : "clock".equals(said) ? S.t("وقت التلفزيون غير مضبوط. اضبطه أول") : S.t("ما اشتغل، جرّب مرة ثانية"), Toast.LENGTH_LONG).show();
                refresh();
            });
        }, "maghrib-ask").start();
    }

    @Override String hintText() { return S.t("اختيار يحدد، ورجوع يرجّعك"); }
}
