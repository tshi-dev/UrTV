package sa.urtv.home.tilawah;

import android.content.Intent;

import org.json.JSONObject;

import java.util.List;
import java.util.Map;

import sa.urtv.home.LinkedNames;
import sa.urtv.home.S;

/**
 * «الجوال والأذان» in the adhan's page: which phones may change the adhan (none until somebody said yes here), and the last change with its way back in one press.
 * With EXTRA_ASK it is the one question («هذا الجوال يضبط الأذان؟»), two equal answers; a yes needs the family PIN when there is one, a no is never asked again.
 * R-1684: a PrivateScreen: a phone that is the TV's remote already cannot press «نعم» for itself.
 */
public class AdhanPhoneActivity extends RowScreen implements sa.urtv.home.phone.PrivateScreen.Asks {
    static final String EXTRA_ASK = "ask";
    /** the page is there: a second question waits for it */
    static volatile boolean open;

    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        question();
    }

    /** in front or under the PIN's box; left with Home, the question may come again */
    @Override protected void onStart() { super.onStart(); open = true; }
    @Override protected void onStop() { super.onStop(); open = false; }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); question(); }

    private void question() {
        final String who = AdhanPhone.asking();
        if (!getIntent().getBooleanExtra(EXTRA_ASK, false)) return;
        if (who == null) { finish(); return; }   // too late: there is no question any more
        askedAt = hasWindowFocus() ? android.os.SystemClock.uptimeMillis() : 0;
        ask(S.t("%s يضبط الأذان؟", AdhanPhone.askingName()), S.t("الأوقات والإقامة والصوت وأذان من ملف. ترجّع أي تغيير بضغطة."), false, new String[] {S.t("نعم"), S.t("لا")},
                new Runnable[] {() -> LinkedNames.grown(this, S.n("الجوال والأذان"), () -> { answer(who, true); }, this::later), () -> answer(who, false)});
    }

    private void answer(String who, boolean yes) {
        AdhanPhone.allow(this, who, yes);
        toast(yes ? S.t("صار يقدر يضبط الأذان") : S.t("طيب، ما نسألك مرة ثانية"));
        finish();
    }

    /** no PIN given: no answer, and the page of the phones is not left open behind it */
    private void later() { AdhanPhone.askLater(); finish(); }

    private long askedAt;   // uptimeMillis: since when the question is in front (0: not yet)

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has && askedAt == 0) askedAt = android.os.SystemClock.uptimeMillis();
    }

    /** R-1827: it opens over the home by itself, on «نعم»: a key pressed before it was there for half a second is not an answer */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (getIntent().getBooleanExtra(EXTRA_ASK, false) && (sa.urtv.home.FreshAsk.ok(e.getKeyCode()) || e.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK)
            && sa.urtv.home.FreshAsk.early(e.getDownTime(), android.os.SystemClock.uptimeMillis(), askedAt)) return true;
        return super.dispatchKeyEvent(e);
    }

    /** Back on the question is no answer: it goes away, and the phone may ask another time */
    @Override public boolean onKeyDown(int code, android.view.KeyEvent e) {
        if (code == android.view.KeyEvent.KEYCODE_BACK && getIntent().getBooleanExtra(EXTRA_ASK, false)) { later(); return true; }
        return super.onKeyDown(code, e);
    }

    @Override Page first() {
        return new Page() {
            @Override public String title() { return S.t("الجوال والأذان"); }
            @Override public String tagline() { return S.t("أي جوال يقدر يضبط أوقات الأذان والإقامة وصوته"); }
            @Override public void rows(List<Row> out) {
                JSONObject was = AdhanPhone.undoOf(AdhanPhoneActivity.this);
                if (was != null) {
                    out.add(Row.head(S.t("آخر تغيير")));
                    java.text.SimpleDateFormat at = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
                    at.setTimeZone(sa.urtv.home.ZoneFix.zone(null));
                    out.add(Row.of(S.t("رجّع الأذان مثل ما كان"), S.t("غيّره %s، الساعة %s", AdhanPhone.name(was.optString("who")), PrayerTimes.clockText(at.format(new java.util.Date(was.optLong("at"))))), () ->
                        new Thread(() -> {
                            final boolean ok = AdhanPhone.back(AdhanPhoneActivity.this);
                            runOnUiThread(() -> { if (isFinishing()) return; toast(ok ? S.t("رجع الأذان مثل ما كان") : S.t("ما اشتغل، جرّب مرة ثانية")); refresh(); });
                        }, "adhan-back").start()));
                }
                out.add(Row.head(S.t("الجوالات")));
                phone(out, AdhanPhoneRule.HOME, S.t("أي جوال سمحت له من شبكة البيت"));
                Map<String, String> linked = LinkedNames.all();
                for (String id : linked.keySet()) phone(out, id, S.t("مرتبط بالموقع، من أي مكان تسمح به"));
            }
        };
    }

    private void phone(List<Row> out, String who, String line) {
        boolean on = "yes".equals(AdhanPhone.may(this, who));
        out.add(Row.of(title(AdhanPhone.name(who)), (on ? S.t("مفعّل") : S.t("متوقف")) + S.sep() + line, () -> {
            if (on) { AdhanPhone.allow(this, who, false); refresh(); }
            else LinkedNames.grown(this, S.n("الجوال والأذان"), () -> { AdhanPhone.allow(this, who, true); refresh(); }, this::refresh);
        }));
    }

    @Override String hintText() { return getIntent().getBooleanExtra(EXTRA_ASK, false) ? S.t("اختيار يجاوب، ورجوع يأجّل السؤال") : S.t("اختيار يسمح أو يوقف، ورجوع يرجّعك"); }

    /** a name that opens a line starts large in English («The home phone») */
    private static String title(String n) { return !S.en() || n.isEmpty() ? n : Character.toUpperCase(n.charAt(0)) + n.substring(1); }
}
