package sa.urtv.home;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

/**
 * 4.3.3 «إضافات تلفزيونك» (UrTV Extras): the offer (docs/mockups/433-urtv-plus-offer.png, approved with this name). It opens only when the person asked
 * for a feature that needs the add-on and the add-on cannot act: the end of «مؤقت النوم» or «أطفئ الآن» (the screen off), the phone's keys or typing in
 * another app. It says what the add-on does, why Play Protect may warn («يطلب بيانات حساسة»: an accessibility service) and that it reads nothing it keeps;
 * then one button: «ثبّت الإضافة» (our release file, checked: our package, our key, then Android's installer), or once installed «شغّلها» (the TV's
 * accessibility settings, where the person turns «إضافات تلفزيونك» on). «مو الحين» closes it; UrTV works without it.
 */
public class ExtrasActivity extends Activity {
    private static final String TAG = "UrTVExtras", RESULT = "sa.urtv.home.EXTRAS_INSTALL_RESULT";
    /** what asked: "sleep", "type", "keys", "overlay" («فوق تطبيق آخر»: the notice over another app), "home" (R-1445: a TV that takes Home back at its start) (else the plain line) */
    static final String EXTRA_FOR = "sa.urtv.home.EXTRAS_FOR";

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private TextView state, button;
    private boolean healTried;
    /** 4.4: the one fix when the add-on is turned on in the TV's list but Android does not run it */
    static final String STUCK_FIX = S.n("إضافات تلفزيونك مفعّلة لكن التلفزيون ما شغّلها: أطفئها وشغّلها من جديد من تسهيل الاستخدام");
    private boolean registered, working, askedSource, sentToSettings;
    /** «فوق تطبيق آخر» asked for the add-on: what matters is its «الظهور فوق التطبيقات» permission, not its accessibility service; the answer of the last ask (a thread) */
    private boolean forOverlay;
    private volatile boolean canDraw;

    private final BroadcastReceiver result = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent screen = i.getParcelableExtra(Intent.EXTRA_INTENT);
                try {
                    if (screen != null) { startActivity(screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); say(S.t("وافق على التثبيت في الشاشة اللي ظهرت، ولو سألك Play Protect اختر تثبيت على أي حال")); return; }
                } catch (RuntimeException e) { Log.w(TAG, "confirm: " + e.getClass().getSimpleName()); }
                failed();
                return;
            }
            if (status == PackageInstaller.STATUS_SUCCESS) { working = false; runOnUiThread(ExtrasActivity.this::refresh); return; }
            failed(SaverInstallRule.installFailed(sa.urtv.home.phone.UpdateFlow.failure(status)));   // R-562: what stopped it and what to do, not only «جرّب مرة ثانية»
        }
    };

    private TextView text(String s, int sp, int color, String font, int gravity) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setLineSpacing(0, 1.25f);
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/" + font + ".otf")); } catch (RuntimeException ignored) { }
        return t;
    }

    /** the line that names what asked for the add-on */
    static String lead(String what) {
        if ("home".equals(what)) return S.t("هذا التلفزيون ممكن يرجّع شاشته الأصلية لما يشتغل. إضافات تلفزيونك ترجّعك لتلفزيونك، وما نحذف منه شي.");   // R-1445
        String f = "sleep".equals(what) ? S.t("إطفاء الشاشة") : "type".equals(what) ? S.t("الكتابة من الجوال") : "keys".equals(what) ? S.t("أزرار الجوال داخل التطبيقات") : "pin".equals(what) ? S.t("الرمز مع أزرار الريموت") : "overlay".equals(what) ? S.t("التنبيه فوق تطبيق آخر") : "settingskey".equals(what) ? S.t("أزرار الريموت (يوتيوب، نتفليكس، الإعدادات)") : S.t("هذه الميزة");
        return S.t("عشان %s تحتاج إضافة صغيرة منّا، وتجيك معها:", f);
    }

    private Typeface font(String f) { try { return Typeface.createFromAsset(getAssets(), "fonts/" + f + ".otf"); } catch (RuntimeException e) { return null; } }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int start = Dir.start();
        // 4.4 (the owner: «ONE BOX for everything»): the same box as the setup's (Box), the offer's words scrolling inside it, read before the buttons
        // the theme family (docs/design/THEME.md): the look of now, the soft dark unless the person switched, as the setup's and the update's box
        final GlassStyle.Look look = GlassSource.look(this);
        Box page = Box.make(this, GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), Theme.RADIUS_BOX_DP, look.line), look.text, look.sub, font("Thmanyah-Medium"), Dir.layout());
        GlassSource.behindBox(this, page.page);
        page.title.setText(S.t("إضافات تلفزيونك"));
        Wide.big(page);
        LinearLayout col = page.content;
        forOverlay = getIntent() != null && "overlay".equals(getIntent().getStringExtra(EXTRA_FOR));
        col.addView(text(lead(getIntent() == null ? null : getIntent().getStringExtra(EXTRA_FOR)), 17, look.text, "Thmanyah-Medium", start), lp(0));
        // two columns (24 Dec 2026, the approved pictures): what comes with it, each beside its icon; then what Android asks, and the buttons
        final boolean forHome = getIntent() != null && "home".equals(getIntent().getStringExtra(EXTRA_FOR));   // the line above says it already, and the page fits without a scroll
        if (!forHome) col.addView(Wide.item(this, look, R.drawable.ic_home, S.t("زر الرئيسية يرجّعك لتلفزيونك"), S.t("لو فتح التلفزيون شاشته الأصلية (أجهزة Google TV)")), lp(10));
        col.addView(Wide.item(this, look, R.drawable.ic_phone, S.t("تكتب من جوالك داخل التطبيقات الثانية"), S.t("ووقت المشاهدة يطفي التلفزيون")), lp(8));
        col.addView(KeyButton.mayFilter() ? Wide.item(this, look, R.drawable.ic_settings, S.t("زر الإعدادات في الريموت يشتغل"), S.t("وأنت تشاهد فيديو HDR"))
            : Wide.item(this, look, R.drawable.ic_lock, S.t("التطبيق المقفل يطلب الرمز"), S.t("لو فتحه زر في الريموت")), lp(8));
        col.addView(Wide.item(this, look, R.drawable.ic_bell, S.t("تنبيه المباراة والإقامة"), S.t("يظهر فوق التطبيق اللي تشاهده")), lp(8));
        col.addView(text(S.t("بعدها نفتح لك تسهيل الاستخدام عشان تشغّلها. تقدر تحذفها متى ما تبي، وتلفزيونك يشتغل بدونها."), 14, look.sub, "Thmanyah-Regular", start), lp(10));
        LinearLayout side = sa.urtv.home.setup.SideCol.fresh(page);   // it scrolls when large letters make it longer than the screen
        LinearLayout ask = Wide.panel(this, look);
        ask.addView(text(S.t("لو سألك Play Protect اختر تثبيت على أي حال. يسأل لأن الإضافة تستخدم تسهيل الاستخدام عشان تعرف أي تطبيق قدامك، وما تقرأ اللي تكتبه ولا ترسل شي."),
            14, look.text, "Thmanyah-Regular", start));
        side.addView(ask, lp(0));
        state = text("", 17, look.accent, "Thmanyah-Regular", start);
        side.addView(state, lp(6));
        state.setVisibility(View.GONE);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        button = text(S.t("ثبّت الإضافة"), 17, look.text, "Thmanyah-Medium", Gravity.CENTER);
        TextView later = text(S.t("مو الحين"), 17, look.text, "Thmanyah-Medium", Gravity.CENTER);
        for (TextView t : new TextView[] {button, later}) {
            t.setFocusable(true);
            t.setClickable(true);
            t.setMinHeight(dp(Compact.BUTTON_DP));   // 4.4 compact: 44 dp, taller when large letters need a second line
            t.setPadding(dp(16), dp(4), dp(16), dp(4));
            row.addView(t, lp(t == button ? 0 : 8));
        }
        GlassPaint.card(button, look, Theme.RADIUS_BUTTON_DP);   // both: the panel, the solid focus fill and its ink while focused
        GlassPaint.card(later, look, Theme.RADIUS_BUTTON_DP);
        button.setOnClickListener(v -> act());
        later.setOnClickListener(v -> finish());
        side.addView(row, lp(8));
        setContentView(page.page);
        page.focusFirst(button);
        InternalReceivers.register(this, result, new IntentFilter(RESULT));
        registered = true;
    }

    private LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void say(String s) { runOnUiThread(() -> tell(s)); }

    /** the line over the buttons; with nothing to say it takes no room (large letters need it for the buttons) */
    private void tell(String s) { state.setText(s); state.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }

    private void failed() { failed(S.t("ما قدرنا نثبّتها. جرّب مرة ثانية")); }

    private void failed(String why) { working = false; runOnUiThread(() -> { tell(why); button.setText(S.t("جرّب مرة ثانية")); }); }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        // 4.4 review F9: the kept answer can be old (the person just turned it on in Android's settings): ask on a thread, and look again on the UI thread when it answers
        new Thread(() -> { Extras.askNow(); runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) refresh(); }); }, "extras-offer").start();
        if (forOverlay) new Thread(() -> { canDraw = Extras.canDraw(); runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) refresh(); }); }, "extras-overlay").start();   // the add-on's «الظهور فوق التطبيقات», on a thread
        if (askedSource && !working && canInstall()) { askedSource = false; install(); }   // back from Android's «allow this source» screen
    }

    /** the button says what is next: install, or turn the service on; once it runs, the screen closes */
    private void refresh() {
        if (working) return;
        if (!Extras.installed(this)) { button.setText(S.t("ثبّت الإضافة")); if (forOverlay) tell(S.t("التنبيه فوق تطبيق آخر يحتاج إضافات تلفزيونك، وهي غير مثبّتة")); return; }
        if (ExtrasTrust.foreign(this)) { button.setText(S.t("افتح إعدادات التلفزيون")); tell(S.t("الإضافة اللي على التلفزيون مو من UrTV: احذفها من إعدادات التلفزيون، ثم ثبّتها من هنا")); return; }   // F210
        if (forOverlay) {   // the notice needs the add-on's «الظهور فوق التطبيقات», not its accessibility service
            if (canDraw) {
                Say.make(this, S.t("التنبيه فوق تطبيق آخر جاهز"), android.widget.Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            button.setText(S.t("اسمح بالظهور فوق التطبيقات"));
            tell(S.t("الإضافة مثبّتة: بقي السماح لها بالظهور فوق التطبيقات"));
            return;
        }
        if (Extras.enabled()) {
            Say.make(this, S.t("إضافات تلفزيونك شغّالة"), android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        button.setText(S.t("شغّلها من تسهيل الاستخدام"));
        if (A11yHeal.listed(this)) {   // 4.4: turned on, but Android does not run it (a TCL refused the first bind; a force-stop): the one fix, after our own try where we may
            if (!healTried && A11yHeal.canHeal(this)) { healTried = true; A11yHeal.check(getApplicationContext(), "fix-offer"); state.postDelayed(this::refresh, 4000); }
            tell(S.tv(STUCK_FIX));
            return;
        }
        tell(sentToSettings ? S.t("اختر إضافات تلفزيونك وشغّلها، ثم ارجع") : S.t("الإضافة مثبّتة: بقي تشغيلها"));
    }

    private void act() {
        if (working) return;
        if (!Extras.installed(this)) { install(); return; }
        if (Parental.needsPin(this, ParentalPolicy.targets(ParentalPolicy.SLEEP_ACCESSIBILITY, null))) { say(S.t("إعدادات التلفزيون مقفولة بالرقم السري: افتحها من مركز التحكم واختر إضافات تلفزيونك")); return; }
        if (ExtrasTrust.foreign(this)) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (RuntimeException ignored) { } return; }
        if (forOverlay) { allowOverlay(); return; }
        try {
            sentToSettings = true;
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Say.make(this, S.t("فعّل إضافات تلفزيونك"), android.widget.Toast.LENGTH_LONG).show();
        } catch (RuntimeException e) {
            say(S.t("افتح إعدادات التلفزيون ← تسهيل الاستخدام، وشغّل إضافات تلفزيونك"));
        }
    }

    /** the TV's own «الظهور فوق التطبيقات» screen for the add-on; a TV that hides it: the computer's command, said once */
    private void allowOverlay() {
        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ExtrasWords.PACKAGE));
        try {
            if (getPackageManager().resolveActivity(i, 0) != null) { startActivity(i); return; }
        } catch (RuntimeException ignored) { }
        say(S.t("هالتلفزيون يخفي الإذن، ويتفعّل من الكمبيوتر"));
    }

    private boolean canInstall() { return Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls(); }

    private void install() {
        if (!canInstall()) {
            askedSource = true;
            say(S.t("اسمح لـ UrTV بالتثبيت في الشاشة اللي ظهرت، ثم ارجع"));
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); return; }
            catch (RuntimeException e) { askedSource = false; }
        }
        working = true;
        say(S.t("ينزّل…"));
        new Thread(() -> {
            File f = new File(getCacheDir(), "extras-install.apk");
            try {
                String sha = MirrorInstall.download(ExtrasWords.urlFor(PartsChannel.of(getApplicationContext())), f);   // off the UI thread (this is the install thread): the TV's channel, not always apk-latest (report 837)
                if (sha == null) { f.delete(); working = false; say(S.t("ما قدرنا ننزّلها: تأكد أن التلفزيون متصل بالإنترنت وجرّب مرة ثانية")); return; }   // report 837: the words of the reports branch
                int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES | PackageManager.GET_SIGNATURES : PackageManager.GET_SIGNATURES;
                PackageInfo info = getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), flags);
                Set<String> signers = new HashSet<>();
                if (info != null) {
                    android.content.pm.Signature[] sigs = null;
                    if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) sigs = info.signingInfo.getApkContentsSigners();
                    if ((sigs == null || sigs.length == 0) && info.signatures != null) sigs = info.signatures;
                    if (sigs != null) for (android.content.pm.Signature s : sigs) signers.add(SuggestedApps.hex(java.security.MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));
                }
                String no = SaverInstallRule.verify(ExtrasWords.PACKAGE, info == null ? null : info.packageName, MirrorInstall.signers(getPackageManager(), getPackageName()), signers);
                if (no != null) { f.delete(); working = false; say("other_key".equals(no) ? S.t("الملف مو موقّع بمفتاح UrTV، فما ثبّتناه") : S.t("الملف ما هو من إضافات تلفزيونك، فما ثبّتناه")); return; }
                say(S.t("يثبّت…"));
                MirrorInstall.commit(this, f, ExtrasWords.PACKAGE, RESULT);
            } catch (Exception e) {
                Log.w(TAG, "install: " + e.getClass().getSimpleName());
                f.delete();
                failed();
            }
        }, "extras-install").start();
    }

    @Override protected void onDestroy() {
        if (registered) try { unregisterReceiver(result); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
