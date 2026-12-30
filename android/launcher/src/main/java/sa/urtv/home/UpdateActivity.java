package sa.urtv.home;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.UpdateChannel;
import sa.urtv.home.phone.UpdateOrder;
import sa.urtv.home.phone.UpdateRules;
import sa.urtv.home.phone.UpdateRecords;
import sa.urtv.home.phone.UpdateStore;
import sa.urtv.home.phone.UpdateText;

/**
 * «تحديث تلفزيوني»: the version installed, «تحقق من التحديث», and what the check found (the decision is UpdateFlow, the work is PhoneUpdater,
 * the same code the phone page's button calls). When there is a newer version and every check passed, the line «تحديث جديد · اضغط للتحديث» is
 * the button; Android's own install screen follows and the owner confirms with the remote, nothing is installed silently. After the launcher
 * has been replaced, the first start reads the «update in progress» record and opens this screen with how it went (once). No dialogs, like
 * DockActivity. Opened from the launcher's menu or from the screensaver's settings; only our two apps can open it (the signature permission
 * sa.urtv.home.OPEN_UPDATE, so `am start` from a shell is refused).
 */
public class UpdateActivity extends Activity {
    /**
     * The words of UpdateText and UpdateOrder (plain Java, so they cannot mark their own), marked here for the table (i18n/en/home.tsv):
     * this screen says each with S.tv. tests/i18n_home_test.py keeps this list equal to theirs.
     */
    static final String[] UPDATE_WORDS = {
        S.n("تحديث تلفزيوني"),
        S.n("تحقق من التحديث"),
        S.n("ما فيه اتصال بالإنترنت"),
        S.n("التحديث من هنا ما مشى على هذا التلفزيون.\nافتح تطبيق Downloader، اكتب 9378345 وثبّت.\nإعداداتك تبقى مثل ما هي."),
        S.n("لازم تسمح لتطبيق تلفزيونك بتثبيت التحديثات."),
        S.n("فتح شاشة السماح"),
        S.n("جاري التحقق…"),
        S.n("ننزّل التحديث ونتأكد منه…"),
        S.n("الإنترنت ضعيف، ونكمّل من حيث وقفنا"),
        S.n("أكّد التثبيت على شاشة أندرويد بالريموت."),
        S.n("اعرض شاشة التثبيت"),
        S.n("ما تم التحديث"),
        S.n("ألغيت التثبيت."),
        S.n("الإصدار المثبّت %s"),
        S.n("تلفزيونك محدّث: %s"), S.n("فيه نسخة أحدث من اللي عندك"), S.n("أندرويد بيسألك عن كل تطبيق. وافق كل مرة وانتظر لين ترجع الشاشة."), S.n("باقي ما تحدّث: %s"),
        S.n("تلفزيونك على آخر نسخة، وهذا بس يلحقها. إعداداتك تبقى مثل ما هي."),
        S.n("%s من %s: %s"), S.n("إذا سألك أندرويد، وافق وانتظر."), S.n("كمّل"),
        S.n("شاشة التوقف"), S.n("إضافات تلفزيونك"), S.n("تطبيق الإنقاذ"), S.n("الشاشة الرئيسية"),
        S.n("فيه تحديث جديد"),
        S.n("تم التحديث ✓ %s"),
        S.n("الخطوة: %s"),
        S.n("تعذّر تنزيل ملف %s"),
        S.n("تعذّر تنزيل ملف التحديث"),
        S.n("التلفزيون غير متصل بالواي فاي أو الإيثرنت"),
        S.n("وصّله بالإنترنت وجرّب مرة ثانية."), S.n("جرّب مرة ثانية بعد شوي."), S.n("احذف تطبيق ما تستخدمه وجرّب مرة ثانية."), S.n("جرّب مرة ثانية. وإذا تكرر، طفّ التلفزيون من الفيش وشغّله وجرّب."),
        S.n("المساحة ما تكفي على التلفزيون"),
        S.n("الملف لا يطابق توقيع التطبيق"),
        S.n("الملف مو للتطبيق المطلوب"),
        S.n("تعذّرت قراءة الملف"),
        S.n("الملف مو أحدث من المثبّت"),
        S.n("تعذّر فتح شاشة السماح بالتثبيت"),
        S.n("صار خطأ وقت التحديث"),
        S.n("ما وصلت ملفات للتحديث"),
        S.n("تعذّر حفظ سجل التحديث"),
        S.n("نظام التلفزيون يمنع التثبيت"),
        S.n("رفض مثبّت أندرويد الملف"),
        S.n("الملف يتعارض مع نسخة مثبّتة"),
        S.n("الملف لا يناسب هذا الجهاز"),
        S.n("تحديث شاشة التوقف"),
        S.n("تحديث تطبيق الإنقاذ"),
        S.n("تحديث الواجهة الرئيسية"),
        S.n("تحديث إضافات تلفزيونك"),
        S.n("التحقق من الملفات"),
    };

    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private int GOLD, INK, TEXT, DIM, RED;   // from the glass look (glass(), before anything is drawn)
    private GlassStyle.Look look;

    private LinearLayout col;              // the box's content: steps, progress, the message, one button (the title is the box's own)
    private Box box;                       // 4.4: the one box
    private String preview;                // debug builds only: draw a state without the network (CI's pictures of this screen)
    private UpdateRecords.Outcome result;   // what the record of an earlier update says, until the owner checks again
    private boolean askedPermission;
    /** the home's «كمّل» (UpdateFinish): straight to what is left of the update */
    static final String FINISH = "finish";
    private boolean goesOn, wentOn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        if (BuildConfig.DEBUG) preview = getIntent().getStringExtra("preview");
        // 4.4 (the owner: «ONE BOX for everything»): the same box as the setup and install screens (Box): one size, the title fixed, the rest scrolls inside
        glass(null);   // the glass look's colours, before the box is made with them
        box = Box.make(this, GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), 22, look.line), TEXT, DIM, face("Medium"), Dir.layout());
        glass(box.page);   // the home's photo behind it
        box.title.setText(S.tv(UpdateText.TITLE));
        Wide.big(box);   // what is going on, in one big line; the buttons beside it (24 Dec 2026)
        col = box.content;
        setContentView(box.page);
        // the record of an update that replaced the launcher: shown here once, then removed
        // R-1553: the page was closed on Android's question about the home and opened again: that record is of an update still on its way
        UpdateRecords.Outcome o = PhoneUpdater.midway() ? null : UpdateRecords.take(new UpdateStore(this), PhoneUpdater.installedCode(this, getPackageName()));
        goesOn = b == null && getIntent().getBooleanExtra(FINISH, false);
        if (o != null && o.kind != UpdateRecords.Kind.NONE) result = o;
        else asks = b == null && preview == null;   // R-1019: whoever opens this page wants the answer, not a button to ask for it
    }

    @Override
    protected void onResume() {
        super.onResume();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);   // the update and install steps must not be cut by the screensaver while this screen is shown
        PhoneUpdater.setVisible(true);
        PhoneUpdater.setListener(new Runnable() {
            @Override public void run() { runOnUiThread(new Runnable() { @Override public void run() { render(); } }); }
        });
        // back from the system screen where the owner allowed it: check again
        if (askedPermission && PhoneUpdater.canInstall(this)) {
            askedPermission = false;
            result = null;
            if (wentOn) PhoneUpdater.goOn(this); else PhoneUpdater.check(this);
        }
        if (goesOn) { goesOn = asks = false; goOnGuarded(); }
        if (asks && PhoneUpdater.unasked()) PhoneUpdater.check(this);
        asks = false;
        render();
    }

    private boolean asks;   // opened just now, with no result of an update to show

    @Override
    protected void onPause() {
        super.onPause();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        PhoneUpdater.setVisible(false);
        PhoneUpdater.setListener(null);
        col.removeCallbacks(home);
        col.removeCallbacks(opener);
    }

    private final Runnable home = this::toHome;

    // ---------------------------------------------------------------- screen

    private void render() {
        col.removeAllViews();
        box.noSide();
        title(S.tv(UpdateText.TITLE), TEXT);
        box.scroll.scrollTo(0, 0);
        col.addView(text(UpdateText.installed(Digits.of(PhoneUpdater.installedName(this)), S::tv), 17, "Regular", DIM, Dir.start()), right(dp(16)));
        if (!PhoneUpdater.isBusy() && UpdateOrder.buildsDiffer(UpdateRules.baseFor(UpdateChannel.cached()), BuildConfig.VERSION_CODE,
                PhoneUpdater.installedCode(this, UpdateOrder.SAVER), PhoneUpdater.installedCode(this, UpdateOrder.RESCUE), PhoneUpdater.installedCode(this, UpdateOrder.EXTRAS))) {
            col.addView(text(S.t("تطبيقات تلفزيونك على إصدارات مختلفة"), 14, "Regular", GOLD, Dir.start()), right(dp(16)));
        }
        View focus;
        if (result != null) {
            focus = renderRecord();
        } else {
            focus = renderState();
        }
        if (focus != null) {
            box.focusFirst(focus);   // 4.4: long words read before the focus goes to the button (Box)
        }
    }

    /** the state in the box's big first line */
    private void title(String s, int color) {
        box.title.setText(s);
        box.title.setTextColor(color);
    }

    /** 4.3.4: «نسخة تجريبية»: the found update is a beta build. «حمّل» downloads and installs it; «لاحقاً» skips this build (an official one is still offered) */
    static final String BETA_TITLE = S.n("نسخة تجريبية"), BETA_TEXT = S.n("هذا التحديث نسخة تجريبية: فيها مزايا جديدة وقد تكون فيها أخطاء. تبي تحمّلها؟"),
            BETA_YES = S.n("حمّل"), BETA_LATER = S.n("لاحقاً");

    private void askBeta() {
        if (isFinishing() || isDestroyed()) return;
        new Ask(this, R.drawable.ic_update, S.tv(BETA_TITLE), S.tv(BETA_TEXT))
            .answer(S.tv(BETA_YES), () -> { PhoneUpdater.betaAnswer(this, true); installGuarded(); return true; })
            .answer(S.tv(BETA_LATER), () -> {
                PhoneUpdater.betaAnswer(this, false);
                result = null;
                PhoneUpdater.reset();
                PhoneUpdater.check(this);   // again without this build: an official update, or «لا يوجد أحدث»
                render();
                return true;
            })
            .show();
    }

    /** with a family PIN set and «قفل الإعدادات» on, an install from the TV's own screen asks for it too (the phone's does, PhoneApi) */
    private void installGuarded() {
        Parental.guard(UpdateActivity.this, Parental.adhanFirst(UpdateActivity.this), "تحديث تلفزيوني",
                ParentalPolicy.targets(ParentalPolicy.UPDATE_SCREEN, null), new Runnable() {
                    @Override public void run() { PhoneUpdater.install(UpdateActivity.this, false); }
                }, new Runnable() { @Override public void run() { } });
    }

    /** R-1553: Android's question, opened by itself when it is time and this page is in front */
    private final Runnable opener = this::openQuestion;

    private void openQuestion() {
        col.removeCallbacks(opener);
        long in = PhoneUpdater.confirmIn();
        if (in == 0 && PhoneUpdater.saidYes(this)) col.postDelayed(opener, 2000);   // R-1686: a slow TV is still putting the app in: not asked again
        else if (in == 0) PhoneUpdater.showConfirm(this);
        else if (in > 0) col.postDelayed(opener, in);
    }

    /** «كمّل»: what is left, straight from the download on; behind the same lock as «حدّث الحين» */
    private void goOnGuarded() {
        UpdateFinish.seen();
        Parental.guard(this, Parental.adhanFirst(this), "تحديث تلفزيوني", ParentalPolicy.targets(ParentalPolicy.UPDATE_SCREEN, null), () -> {
            result = null;
            wentOn = true;
            PhoneUpdater.goOn(this);
            render();
        }, () -> { });
    }

    private View goOnButton() { return button(S.tv(UpdateText.GO_ON), GOLD, v -> goOnGuarded()); }

    /** the apps' names («شاشة التوقف، الشاشة الرئيسية») of a list of packages with commas */
    private static String names(String packages) {
        String out = null;
        for (String pkg : packages.split(",")) out = (out == null ? "" : out + S.t("، ")) + S.tv(UpdateOrder.name(pkg));
        return out;
    }

    @Override protected void onNewIntent(android.content.Intent i) {   // singleTop: the phone page's «ثبّت» while this screen is up
        super.onNewIntent(i);
        setIntent(i);
        goesOn = i.getBooleanExtra(FINISH, false);   // onResume follows
        render();
    }

    private View renderRecord() {
        if (result.kind == UpdateRecords.Kind.SUCCESS) {
            steps(4);
            title(UpdateText.done(Digits.of(UpdateText.versionOf(BuildConfig.MARKETING, result.target)), S::tv), GOLD);
            col.removeCallbacks(home);
            col.postDelayed(home, 6000);   // R-1020: nothing to answer here, so nobody has to press: the home comes by itself
            return doneButton();
        } else {
            title(S.tv(UpdateText.NOT_DONE), RED);
            col.addView(text(UpdateText.failedStep(S.tv(UpdateOrder.label(result.step)), S::tv), 14, "Regular", DIM, Dir.start()), right(dp(14)));
            aiMessage();
        }
        return checkButton();
    }

    private View renderState() {
        Map<String, Object> st = status();
        String s = (String) st.get("status");
        String why = st.containsKey("reason") ? (String) st.get("reason") : "";
        String detail = st.containsKey("detail") ? (String) st.get("detail") : "";
        Object b = st.get("build");
        String newest = Digits.of(UpdateText.versionOf(BuildConfig.MARKETING, b == null ? 0 : ((Long) b).intValue()));
        switch (s) {
            case "checking":
                title(S.tv(UpdateText.WORKING), GOLD);
                return null;
            case "downloading": {
                long[] pr = progress();
                steps(pr[2] == 1 ? 1 : 0);
                title(S.tv(PhoneUpdater.lineWeak() ? UpdateText.WEAK : UpdateText.DOWNLOADING), GOLD);
                bar(pr[0], pr[1]);
                return null;
            }
            case "uptodate":
                title(UpdateText.upToDate(Digits.of(PhoneUpdater.installedName(this)), S::tv), GOLD);
                return checkButton();
            case "found":       // the phone page only read version.txt: pressing downloads, checks, then installs
            case "available": {
                steps(-1);
                if (getIntent().getBooleanExtra("ask_beta", false)) {   // 4.3.4: the phone page's «ثبّت» on a beta build: the question here, once
                    getIntent().removeExtra("ask_beta");
                    if (PhoneUpdater.betaQuestion()) col.post(new Runnable() { @Override public void run() { askBeta(); } });
                }
                String apps = st.containsKey("behind") ? names((String) st.get("behind")) : null;
                boolean home = apps != null && ((String) st.get("behind")).contains(UpdateOrder.LAUNCHER);
                title(UpdateText.found(apps, S::tv), TEXT);
                col.addView(text(UpdateText.foundWhy(apps, home, S::tv), 17, "Regular", DIM, Dir.start()), right(dp(8)));
                col.addView(text(S.tv(sa.urtv.home.phone.UpdateAsk.mayBeSilent(android.os.Build.VERSION.SDK_INT) ? UpdateText.AGREE : UpdateText.ASKS), 17, "Medium", TEXT, Dir.start()), right(dp(16)));   // R-1020: half an update is someone who left after the first question
                View go = button(S.t("حدّث الحين"), GOLD, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (PhoneUpdater.betaQuestion()) { askBeta(); return; }   // 4.3.4: a beta build asks first (BETA_TITLE)
                        installGuarded();
                    }
                });
                button(S.t("بعدين"), GOLD, new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });   // as Back
                return go;
            }
            case "waiting_owner":
                steps(2);
                // R-1551: which app, and how many, before Android's question covers this page
                if (detail.isEmpty()) title(S.tv(UpdateText.CONFIRM), GOLD);
                else {
                    title(st.containsKey("of") ? UpdateText.stepOf(Digits.of(String.valueOf(st.get("at"))), Digits.of(String.valueOf(st.get("of"))), S.tv(UpdateOrder.name(detail)), S::tv)
                        : S.tv(UpdateOrder.label(detail)), GOLD);
                    col.addView(text(S.tv(UpdateText.AGREE), 17, "Medium", TEXT, Dir.start()), right(dp(14)));
                }
                if (preview == null) openQuestion();
                if (preview != null || PhoneUpdater.confirmKnown()) {
                    return button(S.tv(UpdateText.SHOW_CONFIRM), GOLD, new View.OnClickListener() {
                        @Override public void onClick(View v) { PhoneUpdater.showConfirm(UpdateActivity.this); }
                    });
                }
                return null;
            case "done":
                steps(4);
                title(UpdateText.done(newest, S::tv), GOLD);
                return doneButton();
            case "error":
                return renderError(why, detail, st.containsKey("why") ? (String) st.get("why") : "");   // «why»: the installer's word for «failed», the file for «cannot»
            default:
                return checkButton();
        }
    }

    private View renderError(String why, String detail, String extra) {
        switch (why) {
            case "offline":
                title(S.tv(UpdateText.OFFLINE), RED);
                return checkButton();
            case "need_permission":
                title(S.tv(UpdateText.NEED_PERMISSION), TEXT);
                return button(S.tv(UpdateText.OPEN_PERMISSION), GOLD, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (PhoneUpdater.openPermissionScreen(UpdateActivity.this)) askedPermission = true;
                        else PhoneUpdater.permissionScreenFailed();   // the screen isn't there: the TV can't do this itself
                    }
                });
            case "declined":
                title(S.tv(UpdateText.NOT_DONE), RED);
                col.addView(text(S.tv(UpdateText.DECLINED), 14, "Regular", DIM, Dir.start()), right(dp(8)));
                if (status().containsKey("behind")) col.addView(text(S.tv(UpdateText.BEHIND, names((String) status().get("behind"))), 17, "Medium", TEXT, Dir.start()), right(dp(16)));
                return goOnButton();   // R-1553: a «no» is for now; one button goes on with what is left
            case "failed":
                title(S.tv(UpdateText.NOT_DONE), RED);
                col.addView(text(UpdateText.failedStep(S.tv(UpdateOrder.label(detail)), S::tv), 14, "Regular", DIM, Dir.start()), right(dp(14)));
                reasonLine(extra, "");
                nextLine(extra);
                return checkButton();
            default:   // "cannot", and anything this screen doesn't know: what failed when known (R-288), then the AI assistant line
                reasonLine(detail, extra);
                nextLine(detail);
                return checkButton();
        }
    }

    /** R-288: what failed, in a sentence of its own above the AI assistant line (nothing when the word is not known) */
    private void reasonLine(String word, String file) {
        String line = UpdateText.reason(word, file, S::tv);
        if (line != null) col.addView(text(line, 17, "Medium", RED, Dir.start()), right(dp(8)));
    }

    /** R-745: what to do now: something the person can do here, else the AI assistant line */
    private void nextLine(String word) {
        String line = UpdateText.hint(word, S::tv);
        if (line == null) aiMessage();
        else col.addView(text(line, 17, "Medium", TEXT, Dir.start()), right(dp(18)));
    }

    /** The message that sends the owner to their AI assistant, with the repository address small under it. */
    private void aiMessage() {
        col.addView(text(S.tv(UpdateText.AI_MESSAGE), 17, "Medium", TEXT, Dir.start()), right(dp(8)));
        TextView repo = text("⁦" + UpdateText.REPO + "⁩", 14, "Regular", DIM, Dir.start());
        col.addView(repo, right(dp(18)));
    }

    /** «تم»: the end of an update goes to the home itself (the screen that stayed in front after the home install was this one, not the home; step 27) */
    private View doneButton() {
        return button(S.t("تم"), GOLD, new View.OnClickListener() {
            @Override public void onClick(View v) { toHome(); }
        });
    }

    private void toHome() {
        startActivity(new android.content.Intent(this, MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    /** Back from the screen that says the update is done leaves for the home, not for whatever app was in front before */
    @Override
    public void onBackPressed() {
        boolean done = (result != null && result.kind == UpdateRecords.Kind.SUCCESS) || "done".equals(PhoneUpdater.status().get("status"));
        if (done) toHome(); else super.onBackPressed();
    }

    private View checkButton() {
        return button(S.tv(UpdateText.CHECK), GOLD, new View.OnClickListener() {
            @Override public void onClick(View v) {
                result = null;
                PhoneUpdater.reset();
                PhoneUpdater.check(UpdateActivity.this);
                render();
            }
        });
    }

    // ---------------------------------------------------------------- the steps and the progress

    /** the status of the update: PhoneUpdater's, or in a debug build asked for a picture, the state named by the extra "preview" */
    private Map<String, Object> status() {
        if (preview == null) return PhoneUpdater.status();
        Map<String, Object> m = new HashMap<>();
        m.put("status", preview.equals("failed") ? "error" : preview);
        if (preview.equals("waiting_owner")) { m.put("detail", UpdateOrder.SAVER); m.put("at", 1L); m.put("of", 2L); }
        if (preview.equals("declined")) { m.put("status", "error"); m.put("reason", "declined"); m.put("behind", UpdateOrder.LAUNCHER); }
        if (preview.equals("failed")) { m.put("reason", "failed"); m.put("detail", sa.urtv.home.phone.UpdateOrder.LAUNCHER); m.put("why", "network"); }
        m.put("build", 1L);
        return m;
    }

    private long[] progress() { return preview == null ? PhoneUpdater.progress() : new long[] {12_600_000L, 28_000_000L, 0}; }

    /** «تنزيل · تحقق · تثبيت · تم»: where the update is. at: the step in progress (0 to 3), 4: all done, -1: none begun. Four dots, no line between them (R-986). */
    private void steps(int at) {
        String[] names = {S.t("تنزيل"), S.t("تحقق"), S.t("تثبيت"), S.t("تم")};
        col.addView(new Stepper(names, at), right(dp(24)));
    }

    /** the calm bar: a 8 dp track, the share received in the accent colour, and under it «٤٥٪ · ١٢٫٦ من ٢٨٫٠ م.ب» (nothing under it when the size is not known) */
    private void bar(long done, long total) {
        if (total <= 0) return;
        double share = Math.max(0, Math.min(1, done / (double) total));
        CalmBar track = new CalmBar(this, look.line, GOLD);
        track.setShare(share);
        col.addView(track, new LinearLayout.LayoutParams(-1, dp(8)));
        String mb = S.t("%s من %s م.ب", MarketData.show(MarketData.num(done / 1e6, 1), Digits.latin()), MarketData.show(MarketData.num(total / 1e6, 1), Digits.latin()));
        String pct = Digits.of(String.valueOf(Math.round(share * 100))) + (Digits.latin() ? "%" : "٪");
        TextView t = text(pct + S.sep() + mb, 14, "Regular", DIM, Dir.start());
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        col.addView(t, right(0));
    }

    /** the four steps: a full light for what is done and for the step now (larger), a dim one for what is left; the labels under them, laid out the way the language reads */
    private final class Stepper extends View {
        private final String[] names;
        private final int at;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface regular, medium;

        Stepper(String[] names, int at) {
            super(UpdateActivity.this);
            this.names = names;
            this.at = at;
            Typeface r = null, m = null;
            try { r = Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Regular.otf"); m = Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Medium.otf"); }
            catch (RuntimeException ignored) { }
            regular = r;
            medium = m;
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(52)); }   // 4.4 compact

        @Override protected void onDraw(Canvas c) {
            int n = names.length;
            float col = getWidth() / (float) n, y = dp(8), dot = dp(5);
            boolean rtl = Dir.rtl();
            for (int i = 0; i < n; i++) {
                float x = rtl ? getWidth() - (i + 0.5f) * col : (i + 0.5f) * col;
                boolean done = i < at, now = i == at;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(done || now ? GOLD : (DIM & 0x00FFFFFF) | 0x4D000000);
                c.drawCircle(x, y, now ? dot + dp(3) : dot, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()));
                paint.setTypeface(now ? medium : regular);
                paint.setColor(now ? TEXT : done ? TEXT : DIM);
                c.drawText(names[i], x, y + dp(34), paint);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private View button(String label, final int accent, View.OnClickListener click) {
        final TextView p = text(label, 17, "Medium", accent == RED ? RED : TEXT, Gravity.CENTER);   // the warning colour for RED
        p.setFocusable(true);
        p.setClickable(true);
        GlassPaint.card(p, look, 14);   // the panel, the solid focus fill and its ink while focused
        p.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(Compact.BUTTON_DP));   // the one button of a state: 44 dp (4.4 compact), as wide as its column, 16 dp under another
        LinearLayout side = box.side();   // beside the words, in the middle of them (24 Dec 2026)
        side.setGravity(Gravity.CENTER_VERTICAL);
        if (side.getChildCount() > 0) lp.topMargin = dp(16);
        side.addView(p, lp);
        return p;
    }

    private Typeface face(String weight) {
        try { return Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf"); } catch (RuntimeException e) { return null; }
    }

    private TextView text(String s, float sp, String weight, int color, int gravity) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(gravity);
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams right(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** The glass look on this page (GlassSource: the home's photo under its veil, or the look's solid colour), and this screen's colours from it. */
    private void glass(View page) {
        look = page == null ? GlassSource.look(this) : GlassSource.behindBox(this, page);
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub; RED = look.warn;
    }
}
