package sa.urtv.home;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import sa.urtv.home.phone.PrivateScreen;

/**
 * 4.4 «نسخة احتياطية» (Backup, BackupRule): save the settings of both apps to a file on the TV or to the phone, and take them back from either,
 * always through «راح يتغيّر» (what changes, by group) and «رجّعها» / «إلغاء» (the focus on «إلغاء»). Opened from the screensaver's settings row
 * (behind OPEN_PHONE, our signature) and by the phone page's /api/restore (EXTRA_PHONE: the file is held in Backup until confirmed here). Behind
 * «قفل الإعدادات». A PrivateScreen: a phone's remote keys never reach it, so a phone cannot press «رجّعها» for itself. Files and the screensaver's
 * provider only on its own thread.
 */
public class BackupActivity extends Activity implements PrivateScreen {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    static final String EXTRA_PHONE = "from_phone";

    private int GOLD, TEXT, DIM, RED;
    private GlassStyle.Look look;
    private LinearLayout col;
    private View screen;
    private TextView status;
    private boolean verified, busy;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        FrameLayout root = new FrameLayout(this);
        glass(root);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int safe = Math.round(getResources().getDisplayMetrics().heightPixels * 0.05f);
        col.setPadding(0, Math.max(dp(28), safe), 0, Math.max(dp(16), safe));
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, new FrameLayout.LayoutParams(dp(700), -1, Gravity.CENTER_HORIZONTAL));
        root.setLayoutDirection(Dir.layout());
        setContentView(root);
        screen = root;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (verified) route();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (verified) { if (col.getChildCount() == 0) route(); return; }
        String[] targets = ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null);
        if (!Parental.needsPin(this, targets)) { verified = true; route(); return; }
        screen.setVisibility(View.INVISIBLE);
        Parental.guard(this, Parental.adhanFirst(this), S.n("نسخة احتياطية"), targets, () -> {
            verified = true;
            screen.setVisibility(View.VISIBLE);
            route();
        }, () -> finish());
    }

    @Override
    protected void onPause() {
        super.onPause();
        PinPrompt.dismiss(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        verified = false;
        col.removeAllViews();   // the PIN again next time; nothing of a file stays on the screen
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdown();   // BACK in the middle: a restore (and the adhan set again after it) or a save still ends; nothing new
    }

    /** a file from the phone waits: its «راح يتغيّر»; else the first screen */
    private void route() { if (!fromPhone(null)) first(null); }

    /** the phone's file, if one waits, on the screen ({@code said}: what the work before it ended with, shown over it). While something is being saved or read it stays held: done() asks again */
    private boolean fromPhone(String said) {
        if (!getIntent().getBooleanExtra(EXTRA_PHONE, false)) return false;
        if (busy) return true;
        getIntent().removeExtra(EXTRA_PHONE);
        String text = Backup.takePending();
        if (text == null) return false;
        confirm(text, S.n("النسخة من جوالك"), said);
        return true;
    }

    /** the worker's answer is here; true: nothing more to show for it (the screen is gone, or a file came from the phone meanwhile and is up now) */
    private boolean done(String said) {
        busy = false;
        return isDestroyed() || verified && fromPhone(said);
    }

    // ---------------------------------------------------------------- the first screen

    private void first(String said) {
        col.removeAllViews();
        col.addView(text(S.t("نسخة احتياطية"), 28, "Medium", TEXT), row(dp(8)));
        col.addView(text(S.t("تحفظ إعداداتك كلها: الشكل والمفضلة وترتيبها، والمدينة والأذان، وشاشة التوقف والمباريات. ترجّعها هنا أو على تلفزيون ثاني. ما فيها رمز الرقابة ولا صورك ولا مهامك."),
                15, "Regular", DIM), row(dp(6)));
        col.addView(text(S.t("إذا بتحذف التطبيق وتثبّته من جديد، أو تنقل لتلفزيون ثاني، احفظها في جوالك: نسخة التلفزيون ما تطلع بعدها."), 15, "Regular", DIM), row(dp(22)));
        View save = card(S.t("احفظ نسخة على التلفزيون"), v -> saveHere());
        col.addView(save, row(dp(10)));
        col.addView(card(S.t("احفظها في جوالك"), v -> toPhone()), row(dp(10)));
        col.addView(card(S.t("رجّع نسخة من التلفزيون"), v -> listHere()), row(dp(10)));
        col.addView(card(S.t("رجّع نسخة من جوالك"), v -> toPhone()), row(dp(14)));
        status = text(said == null ? "" : said, 15, "Medium", GOLD);
        col.addView(status, row(0));
        save.post(save::requestFocus);
    }

    private void say(String s) { if (status != null) status.setText(s); }

    private void saveHere() {
        if (busy) return;
        busy = true;
        say(S.t("جارٍ الحفظ…"));
        worker.execute(() -> {
            String where = Backup.save(this, Backup.file(this));
            main.post(() -> {
                String said = where == null ? S.t("ما انحفظت: مساحة التلفزيون ما تكفي أو التخزين مقفل.") : S.t("انحفظت في %s", where);
                if (!done(said)) say(said);
            });
        });
    }

    /** the phone page's /b: the QR of «تحكم من الجوال» opens it; there «نزّل النسخة» and «رجّع نسخة» */
    private void toPhone() {
        try {
            startActivity(new Intent(this, PhoneActivity.class).putExtra(PhoneActivity.EXTRA_BACKUP, true));
        } catch (RuntimeException e) {
            say(S.t("ما قدرنا نفتح صفحة الجوال."));
        }
    }

    // ---------------------------------------------------------------- the files on the TV

    private void listHere() {
        if (busy) return;
        busy = true;
        say(S.t("جارٍ البحث…"));
        worker.execute(() -> {
            List<Backup.Saved> files = Backup.list(this);
            main.post(() -> {
                if (!done(null)) showList(files);
            });
        });
    }

    private void showList(List<Backup.Saved> files) {
        col.removeAllViews();
        col.addView(text(S.t("اختر النسخة"), 28, "Medium", TEXT), row(dp(18)));
        View firstCard = null;
        for (Backup.Saved f : files) {
            String when = Digits.of(new java.text.SimpleDateFormat("yyyy/MM/dd  HH:mm", java.util.Locale.ROOT).format(new java.util.Date(f.at)));
            View c = card(when, v -> open(f));
            if (firstCard == null) firstCard = c;
            col.addView(c, row(dp(10)));
        }
        if (files.isEmpty()) col.addView(text(S.t("ما فيه نسخ محفوظة على هذا التلفزيون. احفظ وحدة أول، أو رجّعها من جوالك."), 15, "Regular", DIM), row(dp(18)));
        View back = card(S.t("رجوع"), v -> first(null));
        col.addView(back, row(0));
        View f = firstCard != null ? firstCard : back;
        f.post(f::requestFocus);
    }

    private void open(Backup.Saved f) {
        if (busy) return;
        busy = true;
        worker.execute(() -> {
            String text = Backup.read(this, f);
            main.post(() -> {
                if (done(null)) return;
                if (text == null) first(S.t("ما قدرنا نقرأ الملف."));
                else confirm(text, f.name, null);
            });
        });
    }

    // ---------------------------------------------------------------- «راح يتغيّر»

    /** reads the file and what the TV has now (its thread), then shows what changes; nothing is written before «رجّعها» */
    private void confirm(String text, String from, String said) {
        if (busy) return;
        busy = true;
        col.removeAllViews();
        col.addView(text(S.t("جارٍ القراءة…"), 18, "Medium", TEXT), row(0));
        worker.execute(() -> {
            BackupRule.Read r = BackupRule.decode(text);
            Map<String, Map<String, ?>> here = r.ok() ? Backup.now(this) : null;
            List<BackupRule.Change> changes = r.ok() ? BackupRule.changes(here, r) : null;
            boolean otherTv = r.ok() && BackupRule.otherModel(here, r);
            main.post(() -> {
                if (done(said)) return;
                if (!r.ok()) { first(why(r.error)); return; }
                showChanges(changes, from, r, otherTv, said);
            });
        });
    }

    private static String why(String error) {
        switch (error == null ? "" : error) {
            case "newer": return S.t("هذي النسخة من إصدار أحدث: حدّث تطبيقات تلفزيونك أول.");
            case "too_big": return S.t("الملف كبير، وما هو نسخة من تلفزيونك.");
            case "empty": return S.t("النسخة فاضية: ما فيها إعدادات نعرفها.");
            default: return S.t("هذا الملف مو نسخة احتياطية من تلفزيونك.");
        }
    }

    private void showChanges(List<BackupRule.Change> changes, String from, BackupRule.Read r, boolean otherTv, String said) {
        col.removeAllViews();
        if (said != null) col.addView(text(said, 15, "Medium", GOLD), row(dp(16)));
        col.addView(text(S.t("راح يتغيّر"), 28, "Medium", TEXT), row(dp(6)));
        // the file's name on its own left-to-right line, its date on its own line in words (never the two in one mixed line)
        TextView source = text(from, 14, "Regular", DIM);
        if (from.endsWith(".json")) { source.setTextDirection(View.TEXT_DIRECTION_LTR); source.setGravity(Dir.start()); }
        String when = BackupRule.madeLine(r.made, Digits.latin());
        col.addView(source, row(dp(when.isEmpty() ? 16 : 4)));
        if (!when.isEmpty()) col.addView(text(when, 14, "Regular", DIM), row(dp(16)));
        if (otherTv) col.addView(text(S.t("الأزرار اللي علّمتها ما ترجع: هذا تلفزيون من نوع ثاني."), 14, "Regular", DIM), row(dp(16)));
        if (changes.isEmpty()) {
            col.addView(text(S.t("النسخة نفس إعداداتك الحالية، ما فيه شي يتغيّر."), 17, "Regular", TEXT), row(dp(20)));
            View back = card(S.t("رجوع"), v -> first(null));
            col.addView(back, row(0));
            back.post(back::requestFocus);
            return;
        }
        for (String line : BackupRule.summary(changes, Digits.latin())) col.addView(text(S.tv(line), 18, "Regular", TEXT), row(dp(8)));
        if (!Backup.saverIsOurs(this) && !BackupRule.toWrite(changes, BackupRule.SAVER).isEmpty())
            col.addView(text(S.t("تطبيق شاشة التوقف مو مثبّت: إعداداتها ما راح ترجع."), 14, "Regular", RED), row(dp(8)));
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        View yes = card(S.t("رجّعها"), v -> apply(changes));
        View no = card(S.t("إلغاء"), v -> first(null));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMarginEnd(dp(12));
        buttons.addView(yes, p);   // the start button first: the screen reads right to left (English: left to right)
        buttons.addView(no, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams bp = row(0);
        bp.topMargin = dp(18);
        col.addView(buttons, bp);
        no.post(no::requestFocus);   // the safe answer is under a stray press
    }

    private void apply(List<BackupRule.Change> changes) {
        if (busy) return;
        busy = true;
        col.removeAllViews();
        col.addView(text(S.t("جارٍ الإرجاع…"), 18, "Medium", TEXT), row(0));
        worker.execute(() -> {
            String failed = Backup.restore(this, changes);
            main.post(() -> {
                String said = failed == null ? S.t("رجعت إعداداتك ✓") : "saver".equals(failed) ? S.t("ما رجعت: شاشة التوقف ما ردّت. حدّثها وجرّب مرة ثانية.")
                        : "no_saver".equals(failed) ? S.t("إعدادات شاشة التوقف ما رجعت: تطبيقها مو مثبّت. الباقي رجع.")
                        : "games".equals(failed) ? S.t("رجعت إعداداتك، إلا إعدادات الألعاب. جرّب مرة ثانية.")
                        : S.t("ما رجعت: ما قدرنا نكتب الإعدادات.");
                if (!done(said)) first(said);
            });
        });
    }

    // ---------------------------------------------------------------- pieces (as WatchNextActivity)

    private View card(String title, View.OnClickListener click) {
        TextView c = text(title, 18, "Medium", TEXT);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        c.setFocusable(true);
        c.setClickable(true);
        GlassPaint.card(c, look, 14);
        c.setOnClickListener(click);
        return c;
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams row(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void glass(View page) {
        look = GlassSource.page(this, page);
        GOLD = look.accent; TEXT = look.text; DIM = look.sub; RED = look.warn;
    }
}
