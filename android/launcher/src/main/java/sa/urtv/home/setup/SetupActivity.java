package sa.urtv.home.setup;

import android.app.Activity;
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

import sa.urtv.home.WordsText;
import sa.urtv.home.Digits;
import sa.urtv.home.Dir;
import sa.urtv.home.S;
import sa.urtv.home.DigitsText;
import sa.urtv.home.SetupGate;
import sa.urtv.home.phone.QrCode;
import sa.urtv.home.phone.QrView;

import java.util.ArrayList;
import java.util.List;

/**
 * «إعداد تلفزيوني»: the whole setup, done by the TV itself with no computer, from ONE button, «ابدأ». The run is SetupRunner's full run (one at a
 * time, on a thread that outlives this screen); this screen only starts it and shows it, in five states (the approved pictures 480 to 484: what it is on one side, what to do on the other):
 *   start: what the person gets; beside it how USB debugging is turned on on THIS TV (or «جاهزين»), the consent box, «ابدأ»; «تراجع» under the words. The TV asks once; with no answer in 20 s the screen says how to clear a stuck prompt.
 *   plan: after the precheck (read only), what the run will do on THIS TV in a few friendly rows with its real counts, the whole list behind «التفاصيل كاملة»; the boxes for TV Bro and SmartTube, the guide's QR, «ابدأ».
 *         Nothing is changed before «ابدأ».
 *   progress: a ring with the share, the step in hand, the steps as a bar of words (SetupProgressView).
 *   wifi: the TV's setup wizard owns the saved Wi-Fi: forget the network and join it again, then «كمّل» (the run goes on at the home switch).
 *   done: how the home, the screensaver and the apps really are, «يلا نبدأ», «رجّعه زي ما كان»; the report's QR code (docs/share, the person sends it if they want), how to turn debugging off and what to do if something is wrong are behind «التفاصيل».
 * «تراجع» undoes it with the same ledger and journal rules as optimize/restore.sh. Opened from the apps row (a second launcher entry of this app),
 * so it is there right after the APK is installed with the TV's Downloader app. Nothing here logs a network name, a serial or an address.
 */
public class SetupActivity extends Activity {
    private int GOLD, INK, TEXT, DIM, RED;   // from the glass look (glass(), before anything is drawn)
    private sa.urtv.home.GlassStyle.Look look;

    private LinearLayout body, col;
    /** 4.4: the one box (sa.urtv.home.Box) */
    private sa.urtv.home.Box page;
    private int screenW;
    private TextView homeNotice, status, detail, start, undo;
    /** over the title (the done page's tick), the title's line (its end: the language), and under the words, never scrolled away: «ريموتي ما يشتغل» and the page's quiet button */
    private LinearLayout over, head, foot;
    /** the start page's rows of what the person gets (they give way to anything the page has to say), and the one line under «ابدأ» */
    private LinearLayout offers;
    private TextView note;
    /** the long words of a page behind its details button, in the place of the short ones */
    private LinearLayout longer;
    private TextView longerBy;
    private String longerLabel;
    private boolean running;     // a run is shown as going (this screen's thread only)
    private boolean extras = true;
    /** 4.3 «تطبيقات مقترحة»: the ticked boxes (SuggestedApps ids), SmartTube and TV Bro at first as before */
    private final List<String> picks = new java.util.ArrayList<>(sa.urtv.home.SuggestedApps.defaults(android.os.Build.VERSION.SDK_INT));
    private String mode = "";
    private SetupProgressView progress;                                // design/43: the phases and the main area of the progress and done screens
    private final android.os.Handler clock = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean ticking;
    private static SetupRunner.End dismissed;   // a done screen the person closed: the start screen again
    /** the done screen's QR code: a multiple of 8 dp (the packed report needs a small code, tester step 18) */
    static final int QR_DP = 160;   // 4.4 compact: smaller, but the packed report is a dense code: not under 160 dp so a phone still reads it

    /** «اللغة» (docs/ENGLISH.md): the done screen's own words in English when it is set (i18n/en/setup.tsv) */
    @Override protected void attachBaseContext(android.content.Context b) {
        S.refresh(b);   // 4.4 (step 88): the screensaver's language now, before the configuration (the page came up in English while the home was Arabic)
        super.attachBaseContext(S.box(b));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SetupRunner.get().restoreEnd(new FileStore(this));   // 4.4 (R2): a run that ended while this screen was gone (a boot, the app closed) is said here
        Digits.init(this);
        // 4.4 (the owner, step 86 B: «The window is tooooo big… scrollable in a small fit in center window. And the QR to the left.»): a SMALL window
        // in the middle of the screen, inside the 5 % safe area, never taller than it; its title stays, and what is under it scrolls INSIDE the
        // window. Before, the whole page scrolled and the card was centred in it: a card taller than the screen began above its top edge (the title
        // cut off) and «جهّز كل شي» sat at the bottom edge.
        // 4.4 (the owner: «ONE BOX for everything»): the same box as every setup, update, install and rescue screen (sa.urtv.home.Box): one size always,
        // the title fixed at its top, the page under it scrolling inside with a scroll bar and «⌄»; long words are read before the focus goes to a button
        glass(null);   // the glass look's colours, before the box is made with them
        int sw = getResources().getDisplayMetrics().widthPixels;
        screenW = sw;
        page = sa.urtv.home.Box.make(this, sa.urtv.home.GlassPaint.fill(this, sa.urtv.home.GlassStyle.over(look.dialog, look.base), 22, look.line), TEXT, DIM, typeface("Medium"), Dir.layout());
        glass(page.page);   // the home's photo behind it, Riyadh on a new TV
        setTitle(S.t("إعداد تلفزيوني"));
        this.col = page.box;
        page.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sa.urtv.home.Compact.HERO_SP);
        Typeface big = hero();
        if (big != null) page.title.setTypeface(big);
        LinearLayout words = (LinearLayout) page.title.getParent();
        words.removeView(page.title);
        over = row();
        head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(head, 0, right(dp(4)));
        words.addView(over, 0, right(0));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        page.content.addView(body, right(0));
        longer = column();
        page.content.addView(longer, right(0));
        status = text("", 17, "Medium", GOLD);
        page.content.addView(status, right(dp(8)));
        detail = text("", 14, "Regular", DIM);
        page.content.addView(detail, right(0));
        detail.setVisibility(View.GONE);   // empty: no line of its own (it pushed the start page over its box: the words had the focus and nothing showed it)
        foot = row();
        words.addView(foot, right(0));
        FrameLayout frame = page.page;
        setContentView(frame);
        if (b != null && b.containsKey("picks")) { picks.clear(); picks.addAll(b.getStringArrayList("picks")); }   // the same page made again (the language, a remote that connects): the person's own ticks (R-626)
        if (b != null && b.containsKey("agreed")) { boxShown = true; agreed = b.getBoolean("agreed"); }
        show();
        if (b == null) ProblemSender.opened(this);
        if (b == null && getIntent().getBooleanExtra("deadRemote", false)) deadRemote();   // the settings' row «ريموتي ما يشتغل»
        if (SetupRecovery.pending(this) && SetupRecovery.gaveUp(this)) {
            say(S.tv(SetupRecovery.GAVE_UP_NOTICE) + S.t(": اضغط تراجع."), RED);
        } else if (SetupRecovery.pending(this) && !SetupRunner.get().running()) {
            // a home switch was cut off (the app was closed, the TV restarted): the safety switch is set again from its saved deadline, and one attempt is made now
            say(S.t("بدينا قبل نبدّل الشاشة الرئيسية وما خلصنا. نرجّع الشاشة الأصلية الحين، وإذا ما ظهرت وحدها اضغط تراجع."), GOLD);
            new Thread(new Runnable() {
                @Override public void run() {
                    SetupRecovery.rearmFromDisk(SetupActivity.this);   // 4.4 QA-13: the saved deadline is read on this thread (the safety switch is set again first)
                    SetupEngine.Result r = SetupRecovery.attempt(SetupActivity.this, new SetupEngine.Out() { @Override public void line(String t) { SetupActivity.this.line(t); } });
                    if (r != null) {
                        final String m = S.tv(r.message);
                        runOnUiThread(new Runnable() { @Override public void run() { say(m, GOLD); } });
                    }
                }
            }, "setup-recover").start();
        }
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putStringArrayList("picks", new ArrayList<>(picks));
        if (boxShown) b.putBoolean("agreed", agreed);
    }

    /** Back leaves the long words first */
    @Override public void onBackPressed() { if (longer.getVisibility() == View.VISIBLE) details(false); else super.onBackPressed(); }

    /** «ريموتي ما يشتغل»: in the trial it ends the trial (the TV's own home comes back); else the rescue's page, which asks first */
    private void deadRemote() {
        if (HomeTrial.LIVE.stage() != HomeTrial.Stage.NONE) { HomeTrial.LIVE.no(); return; }   // (said already, and being put back: nothing more to ask)
        // with a family PIN set, the PIN first: the page gives the TV's own home and settings back (a child could leave kids mode with it)
        SetupGate.guard(this, () -> RescueActivity.open(this), () -> { });
    }

    @Override protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        if (i != null && i.getBooleanExtra("deadRemote", false)) deadRemote();
    }

    /** R-1896: `dumpsys activity sa.urtv.home/.setup.SetupActivity`: one word, SetupRunner.word; not Android's own long answer about the page (no super) */
    @Override public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter out, String[] args) {
        String word;
        try { word = SetupRunner.get().word(new FileStore(this)); } catch (RuntimeException e) { word = "stopped"; }
        out.println(prefix + "setup=" + word);
    }

    // ---- what the screen shows ----------------------------------------------------------------------------------------------------

    /** The state the runner is in decides the screen; it is built again only when that state changes, otherwise its lines are updated. */
    private void show() {
        SetupRunner r = SetupRunner.get();
        if (resumedNow) r.screenShown();   // it is in front: the home need not open it again
        String want = decide(r);
        if (!want.equals(mode)) {
            mode = want;
            body.removeAllViews();
            clear();
            homeNotice = null;
            progress = null;
            clock.removeCallbacks(secondTick);
            ticking = false;
            page.scroll.scrollTo(0, 0);   // 4.4: the box never changes its size (Box); a new page starts at its top
            detail("");
            if (want.equals("plan")) buildPlan(r);
            else if (want.equals("progress")) buildProgress(r);
            else if (want.equals("wifi")) buildWifi();
            else if (want.equals("done")) buildDone(r);
            else buildStart(r);
        } else if (homeNotice != null) homeNotice.setText(digits(SetupRunner.homeNotice(r.steps(), new FileStore(this), TR)));
        if (mode.equals("progress")) updateProgress(r);
        busy(r.running());
        if (resumedNow && r.running() && HomeTrial.LIVE.live()) TrialActivity.open(this);   // 4.4: the remote's trial has a page of its own
    }

    private String decide(SetupRunner r) {
        if (r.running()) return r.awaitingConfirm() ? "plan" : "progress";
        SetupRunner.End e = r.end();
        if ((e != null && e.wifi) || (e == null && SetupRunner.awaitingWifi(new FileStore(this)))) return "wifi";
        if (e == null || e == dismissed || SetupRunner.NOT_STARTED.equals(e.text)) return "start";
        if (r.kind() == SetupRunner.Kind.FULL && !ran(r)) return "start";   // it ended before any step (the prompt, the connection): said on the start screen
        if ((r.kind() == SetupRunner.Kind.FULL || r.kind() == null) && SetupRunner.resumable(new FileStore(this))) return "start";   // 4.3.9: cut in the middle (also kept from before the app closed: restoreEnd): continue it
        return "done";
    }

    /** True when a step of the full run ran (the precheck at least). */
    private static boolean ran(SetupRunner r) {
        for (SetupRunner.Step s : r.steps()) if (s.state != SetupRunner.State.PENDING) return true;
        return false;
    }

    /** 4.4 (user report «ماهو راضي يفعل تصحيح USB»): Developer options open from the build number, whose place differs per brand; one line each */
    static final String[] DEV_HELP = {
        S.n("خيارات المطوّر ما تفتح؟ اضغط سبع مرات على رقم الإصدار، ومكانه حسب التلفزيون:"),
        S.n("TCL: الإعدادات ← النظام ← حول ← إصدار نظام Android TV (الأقدم: تفضيلات الجهاز ← حول ← Build)"),
        S.n("شاومي: الإعدادات ← تفضيلات الجهاز ← حول ← Build (بنظام Google TV: النظام ← حول ← إصدار نظام Android TV)"),
        S.n("سوني: الإعدادات ← النظام ← حول ← إصدار نظام Android TV (الأقدم: تفضيلات الجهاز ← حول ← Build)"),
        S.n("سكاي ورث: الإعدادات ← تفضيلات الجهاز ← حول ← Build (بنظام Google TV: النظام ← حول ← إصدار نظام Android TV)"),
        S.n("بعدها تلقى خيارات المطوّر تحت النظام أو تفضيلات الجهاز، وفيها تصحيح USB."),
    };

    static String devHelp() {
        StringBuilder b = new StringBuilder();
        for (String line : DEV_HELP) b.append(b.length() == 0 ? "" : "\n").append(S.tv(line));
        return b.toString();
    }

    private void buildStart(SetupRunner r) {
        String row = getIntent().getStringExtra("row");   // R-839: opened from a row of the settings, it has that row's name; the first time, its welcome
        hero("إعداد تلفزيوني".equals(row) ? S.t("إعداد تلفزيوني") : "خلّ UrTV هي الشاشة الرئيسية".equals(row) ? S.t("خلّ UrTV هي الشاشة الرئيسية") : S.t("خلّنا نجهّز تلفزيونك"), S.t("دقايق قليلة، وتلفزيونك يصير أحلى وأسرع."));
        TextView lang = langToggle();
        head.addView(lang, new LinearLayout.LayoutParams(-2, -2));
        FileStore files = new FileStore(this);
        boolean goesOn = SetupRunner.resumable(files);
        if (goesOn) add(text(S.t("بدينا قبل وما خلصنا. اضغط ابدأ ونمشي من وين وقفنا."), 17, "Medium", GOLD), dp(12));
        boolean helped = computerHelp();   // 4.4: the switch failed twice here: the computer's way (the rest of the setup still runs, without the home step)
        offers = column();
        offers.addView(fact(sa.urtv.home.R.drawable.ln_home, S.t("شاشة رئيسية جديدة"), S.t("تطبيقاتك وصلاتك ومبارياتك قدامك")), right(dp(8)));
        offers.addView(fact(sa.urtv.home.R.drawable.ln_moon, S.t("شاشة توقّف حلوة"), S.t("صور وساعة إذا ارتاح التلفزيون")), right(dp(8)));
        offers.addView(fact(sa.urtv.home.R.drawable.ln_fast, S.t("تلفزيون أخف"), S.t("نوقف التطبيقات الزايدة")), right(dp(8)));
        offers.addView(fact(sa.urtv.home.R.drawable.ln_back, S.t("ترجع متى ما بغيت"), S.t("بضغطة، ولو ما اشتغل ريموتك ترجع وحدها")), right(0));
        if (!goesOn && !helped) add(offers, 0);
        reportNumber();
        undo = under(S.t("تراجع"));
        undo.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go(true); } });
        // beside the words: the one thing to do before, the consent, «ابدأ»
        LinearLayout side = SideCol.fresh(page);
        usbShown = usbOn();
        devShown = devOn();
        opener = null;
        side.addView(usbPanel(), right(dp(8)));
        start = button(S.t("ابدأ"));
        start.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go(false); } });
        consent = consentBox();
        side.addView(consent, right(dp(8)));
        note = text("", 14, "Medium", GOLD);   // over the button: under it, large letters pushed it out of sight
        note.setVisibility(View.GONE);
        side.addView(note, right(dp(8)));
        side.addView(start, right(0));
        // «ابدأ» has the focus once the screen is laid out (asked before that, the TV's first OK only put the focus on it: nothing happened)
        final TextView again = refocusLang ? lang : null;
        refocusLang = false;
        page.focusFirst(!agreed ? consent : opener != null ? opener : start);   // 4.4: long words are read first (Box)
        if (again != null) page.scroll.post(new Runnable() { public void run() { again.requestFocus(); } });   // on the language again after it changed; the box still leads to the tick box, never back here
        SetupRunner.End e = r.end();
        if (e != null && e != dismissed) say(S.tv(e.text), e.bad ? RED : GOLD);
        else say("", GOLD);
    }

    /** the TV's «USB debugging» is on now (Android's own setting, no permission asked) */
    private boolean usbOn() {
        try { return android.provider.Settings.Global.getInt(getContentResolver(), android.provider.Settings.Global.ADB_ENABLED, 0) == 1; }
        catch (RuntimeException e) { return false; }
    }
    private boolean usbShown;

    /** R-1938: «خيارات المطوّر» are open on this TV already (the seven presses are done) */
    private boolean devOn() {
        try { return android.provider.Settings.Global.getInt(getContentResolver(), android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1; }
        catch (RuntimeException e) { return false; }
    }
    private boolean devShown, usbAsked, opening;
    private TextView opener;

    /** R-1938: the very page of the next step: «حول» with the build number, then «خيارات المطوّر»; a TV without it: its settings */
    private void openUsb() {
        if (opening) return;
        opening = true;
        final String page = devOn() ? android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS : android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS;
        SetupGate.tvSettings(this, new Runnable() { @Override public void run() {
            opening = false;
            for (String a : new String[] {page, android.provider.Settings.ACTION_SETTINGS})
                try { startActivity(new android.content.Intent(a)); return; } catch (RuntimeException e) { }   // none here, or not ours to open: the next
            note(S.t("افتح إعدادات التلفزيون بالريموت، وامش على الخطوات."));
        } }, new Runnable() { @Override public void run() { opening = false; } });
    }

    /** the way to «تصحيح USB» on this TV alone (DevWay); every other maker's is one press away (DEV_HELP). Already on: «جاهزين» */
    private View usbPanel() {
        LinearLayout p = column();
        p.setPadding(dp(16), dp(12), dp(16), dp(12));
        p.setBackground(sa.urtv.home.GlassPaint.panel(this, look, 18));
        if (usbShown) {
            p.addView(fact(sa.urtv.home.R.drawable.ic_check, S.t("جاهزين"), S.t("تصحيح USB شغّال. إذا سألك التلفزيون عنه اختر السماح دائماً.")), right(0));
            return p;
        }
        String maker = DevWay.maker(android.os.Build.MANUFACTURER, android.os.Build.BRAND);
        p.addView(text(S.t("قبلها خطوة وحدة"), 17, "Medium", TEXT), right(0));
        p.addView(text(maker.isEmpty() ? S.t("شغّل تصحيح USB في تلفزيونك") : S.t("شغّل تصحيح USB في تلفزيونك %s", S.tv(maker)), 14, "Regular", DIM), right(dp(8)));
        String[] steps = DevWay.steps(maker, android.os.Build.VERSION.SDK_INT, googleTv());
        if (!devShown) for (int i = 0; i < steps.length; i++) p.addView(numbered(i + 1, digits(S.tv(steps[i])), 14), right(dp(8)));   // R-1938: the seven presses done, only the line over them is left to do
        opener = button(devShown ? S.t("افتح خيارات المطوّر") : S.t("افتح صفحة حول"));
        small(opener);
        opener.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openUsb(); } });
        LinearLayout both = row();
        both.addView(opener, new LinearLayout.LayoutParams(-2, -2));
        final TextView ways = quiet(S.t("ما لقيتها؟ كل الطرق"));
        small(ways);
        ways.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (longer.getChildCount() == 0) {
                longer.addView(text(digits(S.t("قبل البدء: فعّل تصحيح USB (الإعدادات ← تفضيلات الجهاز ← حول ← اضغط Build سبع مرات ← خيارات المطوّر ← تصحيح USB). وخلك عند التلفزيون: لما تطلع الرسالة اختر السماح دائماً.")), 14, "Regular", TEXT), right(dp(12)));
                longer.addView(text(devHelp(), 14, "Regular", TEXT), right(dp(8)));   // 4.4: where the build number is, per brand (DEV_HELP)
            }
            details(longer.getVisibility() != View.VISIBLE);
        } });
        longerBy = ways;
        longerLabel = S.t("ما لقيتها؟ كل الطرق");
        LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(-2, -2);
        beside.setMarginStart(dp(8));
        both.addView(ways, beside);
        p.addView(both, right(0));
        return p;
    }

    /** Google TV's own home is on this TV: its settings have the new menu */
    private boolean googleTv() {
        try { getPackageManager().getPackageInfo(RescuePlan.LAUNCHERX, 0); return true; }
        catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** the language was just changed here: the screen is built again, and the focus goes back to its button (not to «ابدأ», where a second OK would start the run) */
    static boolean refocusLang;

    /** «English» on the Arabic page, «العربية» on the English one, small at the end of the title's line: OK saves the language for the whole system and builds the screen again in it (SetupLang). Arabic until the person says else. */
    private TextView langToggle() {
        final String code = SetupLang.AR.equals(S.lang()) ? SetupLang.EN : SetupLang.AR;
        final TextView b = button(code.equals(SetupLang.EN) ? "English" : "العربية");
        small(b);
        b.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { refocusLang = true; SetupLang.choose(SetupActivity.this, code); } });
        return b;
    }

    private TextView consent;
    private boolean agreed;   // the box is ticked (kept here too: a TV whose disk is full can still be set up)
    private boolean boxShown;   // from then on what the box says counts, not the file

    /** 4.4 (the owner, 23 Dec 2026): a tick box over «ابدأ»: a problem's details are sent to us. Ticked, the setup starts; not ticked, it does not. Never ticked by us; OK takes the tick away again. */
    private TextView consentBox() {
        final FileStore s = new FileStore(this);
        if (!boxShown) agreed = ProblemReport.allowed(s);
        boxShown = true;
        final TextView row = button("");
        row.setText(two(S.t("أوافق: إذا تعثّر الإعداد توصلكم تفاصيله"), S.t("نوع التلفزيون وخطوات الإعداد ووين وقف. بدون اسمك ولا حساباتك ولا تطبيقاتك ولا شبكتك، وإذا مشى تمام ما يوصل شي.")));
        row.setGravity(Gravity.CENTER_VERTICAL | Dir.start());
        row.setCompoundDrawablePadding(dp(16));
        final Runnable paint = new Runnable() { public void run() {
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(new TickBox(agreed, look.accent, look.sub, look.light ? 0xFFFFFFFF : 0xFF14161A), null, null, null);
            if (android.os.Build.VERSION.SDK_INT >= 30) row.setStateDescription(agreed ? S.t("معلّم") : S.t("غير معلّم"));
            start.setAlpha(agreed ? 1f : 0.45f);
        } };
        row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            agreed = !agreed;
            if (!agreed) try { ProblemReport.choose(s, false); } catch (java.io.IOException ignored) { }   // the yes is written when the setup starts, after the family's PIN; taking it away is anybody's, at once
            note("");
            paint.run();
            if (agreed) start.post(new Runnable() { public void run() { start.requestRectangleOnScreen(new android.graphics.Rect(0, 0, start.getWidth(), start.getHeight())); } });   // ticked: «ابدأ» comes into view (large letters)
        } });
        paint.run();
        return row;
    }
    private void reportNumber() {
        String n = ProblemReport.number(new FileStore(this));
        if (!n.isEmpty()) add(text(digits(S.t("وصلتنا تفاصيل آخر خلل، ورقمها %s.", n)), 14, "Regular", DIM), dp(8));
    }

    private void buildPlan(SetupRunner r) {
        SetupRunner.Preview got = r.preview();
        final SetupRunner.Preview p = got == null ? new SetupRunner.Preview() : got;
        hero(S.t("هذا اللي بنسويه"), S.t("نحفظ وضع تلفزيونك الحالي أول، وبعدها نبدأ."));
        // what is special about this TV is said here, never only in the details
        if (p.wifiAsk) add(fact(sa.urtv.home.R.drawable.ln_wifi, S.t("خطوة منك في الواي فاي"), S.t("تنسى الشبكة وتتصل بها من جديد، فخلّ كلمة المرور قدامك")), dp(12));
        if (p.homeOurs) add(fact(sa.urtv.home.R.drawable.ln_home, S.t("تلفزيونك هو الشاشة الرئيسية"), S.t("من قبل، ويبقى كما هو")), dp(12));
        else if (p.stays) add(fact(sa.urtv.home.R.drawable.ln_home, S.t("الشاشة الأصلية تبقى كما هي"), S.t("وتفتح تلفزيونك من أيقونته في صف التطبيقات")), dp(12));
        else add(fact(sa.urtv.home.R.drawable.ln_home, S.t("تلفزيونك يصير الشاشة الرئيسية"), p.trial ? S.t("بعد ما نجرّب ريموتك سوا، وإذا ما خلصت التجربة ترجع الأصلية وحدها")
            : digits(S.t("وإذا ما اشتغلت ترجع الأصلية وحدها خلال 5 دقائق"))), dp(12));
        add(fact(sa.urtv.home.R.drawable.ln_moon, p.saverInstalled ? S.t("نشغّل شاشة التوقف") : S.t("نثبّت شاشة التوقف ونشغّلها"), S.t("ونعطيها أذوناتها: الموقع والأذان")), dp(12));
        boolean clears = p.tested || p.trial;
        add(fact(sa.urtv.home.R.drawable.ln_fast, !clears ? S.t("ما نوقف أي تطبيق في تلفزيونك") : p.safe < 0 ? S.t("نوقف التطبيقات الزايدة") : p.safe == 0 ? S.t("ما لقينا تطبيقات زايدة نوقفها") : digits(appsOff(p.safe)),
            !clears ? S.t("ما جرّبنا هذا الموديل بعد، فنخلّي تطبيقاته شغّالة") : p.safe == 0 ? S.t("ولو فيه قائمة لطراز تلفزيونك نطابقها") : S.t("إعلانات وتتبّع وعروض، وترجع بزر واحد")), dp(12));
        if (p.restarts) add(fact(sa.urtv.home.R.drawable.ln_again, S.t("بيطفي التلفزيون ويشتغل مرتين"), S.t("ونرجع نجهّزه وحدنا بعد كل مرة")), dp(12));
        detailsButton(S.t("التفاصيل كاملة"), new Runnable() { public void run() {
            // the whole plan, each line numbered by a quiet accent number (design/43), and the way back with no computer
            List<String> plan = SetupRunner.planLines(p, TR);
            for (int i = 0; i < plan.size(); i++) longer.addView(numbered(i + 1, digits(plan.get(i)), 17), right(dp(8)));
            rescueWords();
        } });
        LinearLayout side = SideCol.fresh(page);
        // 4.3: a box per suggested app the setup can install (OK ticks or unticks it); one already on the TV says so and is left
        side.addView(text(S.t("تبي معها؟"), 17, "Medium", TEXT), right(dp(8)));
        final TextView summary = text("", 14, "Regular", DIM);
        final java.util.Set<String> haveIds = new java.util.HashSet<>(p.have);
        for (final sa.urtv.home.SuggestedApps.App a : sa.urtv.home.SuggestedApps.forSetup(android.os.Build.VERSION.SDK_INT)) {
            // design/43: a row per app (a button(): its guard against overlays, the look's focus fill), a tick box at its start in the accent when ticked, its name and its line; OK ticks or unticks
            final boolean have = p.have.contains(a.id);
            final TextView row = button("");
            row.setText(two(a.name, have ? S.t("مثبّت من قبل: نتركه") : TR.apply(a.why)));
            row.setGravity(Gravity.CENTER_VERTICAL | Dir.start());
            row.setContentDescription(a.name);
            row.setCompoundDrawablePadding(dp(16));
            final Runnable paint = new Runnable() { public void run() {
                boolean on = !have && picks.contains(a.id);
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(new TickBox(on, look.accent, look.sub, look.light ? 0xFFFFFFFF : 0xFF14161A), null, null, null);
                if (android.os.Build.VERSION.SDK_INT >= 30) row.setStateDescription(on ? S.t("معلّم") : S.t("غير معلّم"));
                int n = chosenCount(picks, haveIds);
                summary.setText(n == 1 ? S.t("تطبيق واحد مختار") : n == 2 ? S.t("تطبيقين مختارين") : digits(S.t("%s تطبيقات مختارة", String.valueOf(n))));   // 4.4 (step 88): an app already on the TV is not «chosen» (it said 2 with both boxes empty)
                summary.setVisibility(n == 0 ? View.GONE : View.VISIBLE);   // R-1005: «٠» looked like a dot; the boxes say it already
            } };
            paint.run();
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (have) return;
                    if (!picks.remove(a.id)) picks.add(a.id);
                    paint.run();
                }
            });
            side.addView(row, right(dp(8)));
        }
        side.addView(summary, right(dp(8)));
        rescueFirst(side);   // 4.4: the way back with no computer, before anything is changed
        LinearLayout both = row();
        final TextView begin = button(S.t("ابدأ"));
        begin.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { SetupRunner.get().confirm(new java.util.ArrayList<>(picks)); } });
        both.addView(begin, share(2, 0));
        TextView no = button(S.t("إلغاء"));
        no.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { SetupRunner.get().cancel(); } });
        both.addView(no, share(1, dp(12)));
        SideCol.foot(side, both);
        page.focusFirst(begin);
        say("", GOLD);
    }

    /** «نوقف ٦ تطبيقات ما تحتاجها», the count said as Arabic says it */
    private static String appsOff(int n) {
        return n == 1 ? S.t("نوقف تطبيق واحد ما تحتاجه") : n == 2 ? S.t("نوقف تطبيقين ما تحتاجها") : n <= 10 ? S.t("نوقف %s تطبيقات ما تحتاجها", String.valueOf(n)) : S.t("نوقف %s تطبيق ما تحتاجها", String.valueOf(n));
    }

    private static String appsAreOff(int n) {
        return n == 1 ? S.t("خفّفنا تطبيق واحد") : n == 2 ? S.t("خفّفنا تطبيقين") : n <= 10 ? S.t("خفّفنا %s تطبيقات", String.valueOf(n)) : S.t("خفّفنا %s تطبيق", String.valueOf(n));
    }

    static final int RESULT_RECHECK = 10;

    /** the result page's rows that can change while it shows (R-746, R-1001): null on every other page */
    private EndLook endLook;
    /** R-1445: the end page was built with the add-on as its next step */
    private boolean watchLeft;

    /**
     * The home, the add-on and the apps as they are now (EndFacts), never as they were when the page was built: once a second for RESULT_RECHECK looks, then every five seconds while the
     * page is in front, and at once when it comes back (the rescue may have given everything back meanwhile). The facts are read on a thread.
     */
    private final class EndLook implements Runnable {
        private final TextView role = text(" ", 14, "Regular", DIM), watch = text("", 14, "Regular", DIM), apps = text(" ", 17, "Medium", TEXT), appsLine = text(" ", 14, "Regular", DIM);
        /** the home step did not finish (its words are on the page) */
        private final boolean failed;
        /** the page's line «كل شي اشتغل», which must not stand beside an add-on that stopped; null on a page that does not say it */
        private final TextView fine;
        private final String fineWords;
        private int left = RESULT_RECHECK, missed, other;
        private boolean reading;

        EndLook(boolean failed, TextView fine) { this.failed = failed; this.fine = fine; fineWords = fine == null ? "" : fine.getText().toString(); }

        @Override public void run() {
            role.removeCallbacks(this);
            if (endLook != this || !resumedNow || reading || isFinishing() || isDestroyed()) return;   // not in front: onResume looks again
            reading = true;
            final android.content.Context app = getApplicationContext();
            new Thread(new Runnable() { @Override public void run() {
                final EndFacts f = SetupHook.endFacts(app);
                runOnUiThread(new Runnable() { @Override public void run() { reading = false; if (endLook == EndLook.this) show(f); } });
            } }, "end-facts").start();
        }

        private void show(EndFacts f) {
            missed = f.missed(missed);
            other = f.other(watchLeft, other);
            if (other >= EndFacts.TWICE) { mode = ""; SetupActivity.this.show(); return; }   // R-1445, R-1385: the add-on was turned on (or off) meanwhile: the page says what is so now
            boolean ours = f.ours(missed), stopped = f.stopped(missed);
            role.setText(!ours ? S.t("الشاشة الأصلية للتلفزيون") : failed ? S.t("ما خلص تبديلها") : S.t("تلفزيونك"));
            String w = watchLeft ? S.t("باقي تشغيل إضافات تلفزيونك") : f.bound && ours ? S.t("إضافات تلفزيونك شغّالة، وهي اللي ترجّعك لتلفزيونك من زر الرئيسية") : stopped && (ours || f.wanted) ? S.t("إضافات تلفزيونك مثبّتة لكنها ما هي شغّالة")
                : ours && failed && !f.extras ? S.t("إضافات تلفزيونك ما هي مثبّتة") : "";   // the TV's own home is the home by the person's wish: the add-on has nothing to do there
            watch.setText(w);
            watch.setVisibility(w.isEmpty() ? View.GONE : View.VISIBLE);
            watch.setTextColor(f.bound ? DIM : GOLD);
            if (fine != null) fine.setText(stopped && (ours || f.wanted) ? S.t("باقي شي واحد: إضافات تلفزيونك وقفت. أعد تشغيل التلفزيون وترجع تشتغل.") : fineWords);
            apps.setText(f.off == 0 ? S.t("تطبيقات تلفزيونك") : digits(appsAreOff(f.off)));
            appsLine.setText(f.off == 0 ? S.t("ما أوقفنا منها شي") : S.t("ترجع متى ما بغيت"));
            if (left > 0) left--;
            role.postDelayed(this, left > 0 ? 1000 : 5000);
        }
    }

    /** the boxes that are ticked: picked AND not already on the TV (those show an empty box and are left) */
    static int chosenCount(java.util.Collection<String> picks, java.util.Set<String> have) {
        int n = 0;
        for (String id : picks) if (!have.contains(id)) n++;
        return n;
    }

    /** 4.4 (RescueInfo): the guide on the person's phone before anything changes: a QR to docs/RESCUE.md and Downloader's code for «إنقاذ تلفزيونك»; its three steps are in the details */
    private void rescueFirst(LinearLayout side) {
        LinearLayout words = column();
        words.addView(text(S.t("الدليل في جوالك"), 17, "Medium", TEXT), right(0));
        words.addView(text(S.t("صوّر الكود، وخلّه عندك"), 14, "Regular", DIM), right(0));
        if (RescueInfo.hasCode()) words.addView(text(S.t("كود Downloader: %s", RescueInfo.DOWNLOADER_CODE), 14, "Regular", DIM), right(0));   // in Latin digits, as Downloader asks it
        LinearLayout p = column();
        p.setPadding(dp(12), dp(8), dp(12), dp(8));
        p.setBackground(sa.urtv.home.GlassPaint.panel(this, look, 18));
        p.addView(qrBeside(words, RescueInfo.DOC_URL, sa.urtv.home.Compact.QR_DP), right(0));
        side.addView(p, right(dp(4)));
    }

    /** the three steps to «إنقاذ تلفزيونك», and a photo of them asked for */
    private void rescueWords() {
        longer.addView(text(S.tv(RescueInfo.TITLE), 17, "Medium", GOLD), right(dp(4)));
        longer.addView(text(digits(S.tv(RescueInfo.STEP1)), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(RescueInfo.hasCode() ? digits(S.tv(RescueInfo.STEP2_CODE, "%s")).replace("%s", RescueInfo.DOWNLOADER_CODE) : digits(S.tv(RescueInfo.STEP2_DOC)), 14, "Regular", TEXT), right(dp(4)));   // the step's number in the person's digits, the code in Latin ones, as Downloader asks it
        longer.addView(text(digits(S.tv(RescueInfo.STEP3)), 14, "Regular", TEXT), right(dp(8)));
        longer.addView(text(S.tv(RescueInfo.PHOTO), 14, "Regular", GOLD), right(dp(8)));
    }

    /**
     * 4.4 (the owner: «And the QR to the left»): the words and their QR side by side, the QR on the LEFT of the screen in both languages (the row is laid
     * out left to right; the words keep their own direction), so the page stays short.
     */
    private View qrBeside(LinearLayout words, String url, int qrDp) {
        LinearLayout row = row();
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setGravity(Gravity.CENTER_VERTICAL);
        try {
            QrView qr = new QrView(this);
            qr.setCode(QrCode.encodeLarge(url));
            LinearLayout card = new LinearLayout(this);
            int quiet = dp(qrDp >= QR_DP ? 16 : 8);   // the dense report's code keeps a wide quiet zone
            card.setGravity(Gravity.CENTER);
            card.setPadding(quiet, quiet, quiet, quiet);
            android.graphics.drawable.GradientDrawable white = new android.graphics.drawable.GradientDrawable();
            white.setColor(0xFFFFFFFF);
            white.setCornerRadius(dp(12));
            card.setBackground(white);
            card.addView(qr, new LinearLayout.LayoutParams(dp(qrDp), dp(qrDp)));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(16);
            row.addView(card, cp);
        } catch (IllegalArgumentException ignored) { }
        row.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** RescueInfo's words, said in «اللغة» (S.tv above) */
    @SuppressWarnings("unused") private static final String[] RESCUE_WORDS = {
        S.n("قبل ما نبدأ: لو صار شي"), S.n("1. اضغط زر الإعدادات في الريموت ← التطبيقات ← Downloader ← فتح."), S.n("2. اكتب الكود %s وثبّت إنقاذ تلفزيونك."),
        S.n("2. ثبّت إنقاذ تلفزيونك برابطه في الدليل (امسح الرمز)."), S.n("3. افتحه واضغط رجّع التلفزيون كما كان."), S.n("صوّر هذه الشاشة بجوالك الحين، عشان تكون عندك لو احتجتها."),
    };

    /** HomeKeep's words, said in «اللغة» (the runner's lines and the home notice go through S.tv) */
    @SuppressWarnings("unused") private static final String[] HOME_KEEP_WORDS = {
        S.n("هذا التلفزيون (ريموته أو تشغيله) ما يضبط إلا مع شاشته الأصلية، فخلّيناها هي الرئيسية. افتح تلفزيونك من أيقونته في صف التطبيقات."),
        S.n("ما أوقفنا أي تطبيق في هذا التلفزيون: ما جرّبنا نظامه بعد، وبعض التطبيقات يحتاجها الريموت أو المداخل."),
        S.n("ما نعطّل واجهة المصنع في هذا التلفزيون: ما جرّبنا نظامه بعد، وتعطيلها في بعض التلفزيونات يوقف الريموت أو التشغيل. ما تغيّر شي."),
    };

    /** 4.4 HomeTrial's words, and the rescue's, said in «اللغة» (S.tv) */
    @SuppressWarnings("unused") private static final String[] TRIAL_WORDS = {
        S.n("الشاشة الأصلية بقيت كما هي: تلفزيونك ما يصير الشاشة الرئيسية إلا بعد تجربة الريموت. افتحه من أيقونته في صف التطبيقات."),
        S.n("الشاشة الأصلية بقيت كما هي في هذا التلفزيون: ما جرّبنا تلفزيونك شاشة رئيسية على هذا الموديل بعد. افتح تلفزيونك من أيقونته في صف التطبيقات، وشاشة التوقف تشتغل كالعادة."),
        S.n("ما بدأت تجربة الريموت، فبقيت الشاشة الأصلية كما هي. افتح تلفزيونك من أيقونته في صف التطبيقات."),
        S.n("التجربة تبدأ بزر اختيار من ريموت التلفزيون. ما وصلنا منه شي، فبقيت الشاشة الأصلية مثل ما هي."),
        S.n("ما شفنا الشاشة الأصلية تفتح في هذا التلفزيون، فما بدّلنا الشاشة الرئيسية. افتح تلفزيونك من أيقونته في صف التطبيقات."),
        S.n("ما قدرنا نضبط مفتاح الأمان، فما بدّلنا الشاشة الرئيسية."),
        S.n("الريموت يشتغل مع تلفزيونك، وصار هو الشاشة الرئيسية."),
        S.n("ما خلصت تجربة الريموت، فرجّعنا الشاشة الأصلية للتلفزيون. تلفزيونك يبقى تطبيق تفتحه من أيقونته."),
        S.n("إضافات تلفزيونك ما اشتغلت، فرجّعنا الشاشة الأصلية للتلفزيون. تأكد من الإنترنت وأعد تشغيل التلفزيون، ثم جهّزه مرة ثانية."),
        S.n("التطبيقات الزايدة موقوفة من تجربة الريموت."),
        S.n("خلّ تصحيح USB شغّال لين ترجع تطبيقات التلفزيون كلها، نرجعها وحدنا."),
        S.n("تركنا التطبيقات الزايدة شغّالة: المرة اللي قبل ما خلصت تجربة الريموت بعد إيقافها، فما نجرّبها مرة ثانية على هذا التلفزيون."),
        S.n("ما قدرنا نضبط الرجوع التلقائي للتطبيقات، فتركناها كلها شغّالة."),
        S.n("انتهت تجربة الريموت، فرجّعنا التطبيقات كلها."),
        S.n("باقي نرجّع الشاشة الأصلية من التجربة السابقة، وبعدها تقدر تجرّب الريموت من جديد. خلّ التلفزيون شغال وجرّب بعد شوي."),
        S.n("تلفزيونك هو الشاشة الرئيسية في هذا التلفزيون من قبل ويشتغل، فتركناه كما هو."),
        S.n("الشاشة الأصلية للتلفزيون ما انفتحت، فتركنا تلفزيونك مكانها عشان ما يبقى التلفزيون بدون شاشة رئيسية. بنعيد المحاولة تلقائياً."),
        S.n("توقف تبديل الشاشة الرئيسية، والشاشة الأصلية للتلفزيون هي اللي تبقى."),
        S.n("رجعت الشاشة الأصلية، وباقي تطبيقات ما رجعت تشتغل؛ سنعيد المحاولة تلقائياً."),
        S.n("تركنا هذي الخطوة: ما نغيّر شي ثاني في التلفزيون قبل ما تنجح تجربة الريموت."),
        S.n("الشاشة الأصلية تبقى كما هي في هذا التلفزيون، وتلفزيونك تطبيق تفتحه من أيقونته."),
        S.n("نجرّب الريموت معك دقيقتين وتلفزيونك هو الشاشة الرئيسية. إذا ما خلصت التجربة ترجع الشاشة الأصلية وحدها."),
        S.n("رجّعنا الشاشة الأصلية للتلفزيون وتأكدنا منها."),
        S.n("ما فيه شاشة أصلية على هذا التلفزيون نرجع لها، فخلّينا تلفزيونك مكانها. لا تحذفه من الإعدادات قبل ما ترجع الأصلية، عشان ما يبقى التلفزيون بدون شاشة رئيسية."),
        S.n("الشاشة الأصلية ما رجعت، افتح إعداد تلفزيوني"),
        S.n("أوامر المايك ما تفتح شي، لأن شاشة Google TV موقوفة. شغّل إضافات تلفزيونك من الإعدادات عشان ترجع."),
        S.n("ما تأكدنا أن الشاشة الأصلية رجعت، ونعيد المحاولة وحدنا. إذا ما ظهرت اضغط تراجع مرة ثانية."),
        S.n("ما تأكدنا أن الشاشة الأصلية رجعت، ونعيد المحاولة وحدنا."),
        S.n("ما تأكدنا من رجوع الشاشة الرئيسية الأصلية. إذا ما ظهرت اضغط تراجع مرة ثانية."),
        S.n("ما تأكدنا من رجوع الشاشة الأصلية. اضغط رجّع واجهة المصنع مرة ثانية."),
        S.n("حاولنا نرجّع الشاشة الأصلية وما تأكدنا منها للحين، وبنحاول مرة ثانية لحالنا."),
        S.n("ما عرفنا الشاشة الرئيسية الأصلية لهذا التلفزيون. افتح إعدادات التلفزيون، التطبيقات، ثم التطبيقات الافتراضية."),
    };

    /** HomeFails' words, said in «اللغة» (S.tv above) */
    @SuppressWarnings("unused") private static final String[] HOME_FAILS_WORDS = {
        S.n("جرّب الإعداد بمساعد ذكي من الكمبيوتر"),
        S.n("على هذا التلفزيون ما نجح تبديل الشاشة الرئيسية من هنا مرتين. افتح على الكمبيوتر مساعداً ذكياً (مثل Claude Code) في مجلد UrTV، واطلب منه يقرأ docs/SETUP-PROMPT.md ويجهّز تلفزيونك. امسح الرمز لترى الدليل."),
    };

    /** 4.4 (HomeFails): where the home switch was tried twice and did not make UrTV the home, the one way that works on such a TV: an AI helper on a computer, and a QR to its guide. False: not such a TV */
    private boolean computerHelp() {
        if (!HomeFails.givenUp(new FileStore(this).get(HomeFails.FILE))) return false;
        LinearLayout words = column();
        words.addView(text(S.tv(HomeFails.LINE), 17, "Medium", GOLD), right(dp(4)));
        words.addView(text(S.tv(HomeFails.GUIDE), 14, "Regular", TEXT), right(0));
        add(qrBeside(words, HomeFails.GUIDE_URL, sa.urtv.home.Compact.QR_DP), dp(12));
        return true;
    }

    private void buildProgress(SetupRunner r) {
        page.noSide();
        page.title.setVisibility(View.GONE);   // the step in hand is this page's big line
        progress = new SetupProgressView(this, look, hero(), typeface("Medium"), typeface("Regular"));
        body.addView(progress, right(dp(16)));
        updateProgress(r);
    }

    /** the five words of the bar and which steps belong to each, in the run's own order (the undo has one of its own); the screen shows these, not the fourteen steps */
    private static final String[][] PHASES = {
        {"حفظ وضعك", "precheck", "backup", "keep", "before"},
        {"شاشة التوقف", "grants", "install-saver", "screensaver", "autostart"},
        {"الشاشة الرئيسية", "home"},
        {"تخفيف التلفزيون", "safe", "community", "tweaks", "extras"},
        {"جاهز", "after", "report"},
    };

    /** the step in hand as the page's big line */
    private static String now(String id) {
        switch (id) {
            case "precheck": return S.t("نفحص تلفزيونك");
            case "backup": case "keep": case "before": return S.t("نحفظ وضع تلفزيونك");
            case "grants": case "install-saver": case "screensaver": case "autostart": return S.t("نجهّز شاشة التوقف");
            case "home": return S.t("نجهّز الشاشة الرئيسية");
            case "safe": case "community": case "tweaks": return S.t("نخفّف التلفزيون");
            case "extras": return S.t("نثبّت التطبيقات اللي اخترتها");
            case "after": case "report": return S.t("نكتب التقرير");
            case "undo": return S.t("نرجّع تلفزيونك زي ما كان");
            default: return S.t("نجهّز تلفزيونك");
        }
    }

    private static int phaseOf(String id) {
        for (int i = 0; i < PHASES.length; i++) for (int j = 1; j < PHASES[i].length; j++) if (PHASES[i][j].equals(id)) return i;
        return -1;
    }

    /** every second while the work is shown: only the elapsed time moves; and the remote's trial, when it began after this screen was in front again (Android 13: its page never came, the person saw «جارٍ الإعداد» until its time was over) */
    private final Runnable secondTick = new Runnable() {
        @Override public void run() {
            SetupRunner r = SetupRunner.get();
            if (progress != null && mode.equals("progress") && r.running()) {
                progress.tick(elapsedText(r, false));
                if (resumedNow && HomeTrial.LIVE.live()) TrialActivity.open(SetupActivity.this);
                clock.postDelayed(this, 1000);
            } else ticking = false;
        }
    };

    private String elapsedText(SetupRunner r, boolean total) {
        long first = 0, last = 0;
        for (SetupRunner.Step s : r.steps()) {
            if (s.startedMs > 0 && (first == 0 || s.startedMs < first)) first = s.startedMs;
            if (s.endedMs > last) last = s.endedMs;
        }
        if (first == 0) return "";
        long ms = (total && last > first ? last : System.currentTimeMillis()) - first;
        long sec = Math.max(0, ms / 1000);
        String t = String.format(java.util.Locale.ROOT, "%02d:%02d", sec / 60, sec % 60);
        return digits(total ? S.t("استغرق %s", t) : S.t("مرّ %s", t));
    }

    /** one look at the run for the progress view: the phases, the step in hand, the line it is saying, the share, the time, and (the TV is asking for USB debugging) the instruction card */
    private SetupProgressView.Model modelOf(SetupRunner r) {
        List<SetupRunner.Step> steps = r.steps();
        boolean undoRun = r.kind() == SetupRunner.Kind.UNDO || r.kind() == SetupRunner.Kind.ANSWERS;
        SetupProgressView.Model m = new SetupProgressView.Model();
        m.phases = new ArrayList<>();
        int done = 0;
        SetupRunner.Step now = null;
        if (undoRun) {
            SetupRunner.State st = steps.isEmpty() ? SetupRunner.State.PENDING : steps.get(0).state;
            int ps = st == SetupRunner.State.RUNNING ? SetupProgressView.NOW : st == SetupRunner.State.FAILED ? SetupProgressView.FAILED : st == SetupRunner.State.PENDING ? SetupProgressView.WAIT : SetupProgressView.DONE;
            m.phases.add(new SetupProgressView.Phase(S.tv(SetupRunner.label(steps.isEmpty() ? "undo" : steps.get(0).id)), ps));
        } else {
            for (String[] ph : PHASES) m.phases.add(new SetupProgressView.Phase(S.tv(ph[0]), SetupProgressView.WAIT));
        }
        for (SetupRunner.Step s : steps) {
            boolean fin = s.state != SetupRunner.State.PENDING && s.state != SetupRunner.State.RUNNING;
            if (fin) done++;
            if (s.state == SetupRunner.State.RUNNING) now = s;
        }
        if (!undoRun) {
            for (int i = 0; i < PHASES.length; i++) {
                int total = 0, fin = 0;
                boolean running = false, failed = false;
                for (SetupRunner.Step s : steps) {
                    if (phaseOf(s.id) != i) continue;
                    total++;
                    if (s.state == SetupRunner.State.FAILED) failed = true;
                    if (s.state == SetupRunner.State.RUNNING) running = true;
                    if (s.state != SetupRunner.State.PENDING && s.state != SetupRunner.State.RUNNING) fin++;
                }
                m.phases.get(i).state = failed ? SetupProgressView.FAILED : running ? SetupProgressView.NOW : total > 0 && fin == total ? SetupProgressView.DONE : SetupProgressView.WAIT;
            }
            boolean anyNow = false;
            for (SetupProgressView.Phase p : m.phases) anyNow |= p.state == SetupProgressView.NOW;
            if (!anyNow) for (SetupProgressView.Phase p : m.phases) if (p.state == SetupProgressView.WAIT) { p.state = SetupProgressView.NOW; break; }   // between two steps: the next phase is the one in hand
        }
        m.percent = steps.isEmpty() ? 0 : 100 * done / steps.size();
        m.counts = digits(S.t("%s من %s خطوة", String.valueOf(done), String.valueOf(steps.size())));
        m.elapsed = elapsedText(r, false);
        m.share = digits(m.percent + (Dir.rtl() ? "٪" : "%"));
        m.stepName = now != null ? now(now.id) : r.kind() == SetupRunner.Kind.UNDO ? now("undo") : now("");
        List<SetupRunner.Line> lines = r.linesSince(Math.max(0, r.lastSeq() - 1));
        m.doing = lines.isEmpty() ? "" : digits(doing(lines.get(lines.size() - 1).text));
        SetupRunner.Preview pv = r.preview();
        boolean restarting = now != null && ("before".equals(now.id) || "after".equals(now.id)) && pv != null && pv.restarts;
        m.restart = restarting ? S.t("بيطفي التلفزيون ويشتغل، ونرجع نجهّزه وحدنا.") : "";
        m.prompt = r.promptWaiting();
        m.promptLate = r.promptLate();
        m.promptTitle = S.tv(SetupRunner.PROMPT_LINE);
        // 4.4 (step 88): the TV's focus starts on the box «السماح دائماً», and DOWN lands on «إلغاء»: the four keys in order (the drawing shows them)
        m.promptHint = S.t("على الريموت: اختيار (يعلّم السماح دائماً) ← تحت ← يسار ← اختيار (على السماح)");
        m.artOk = S.t("اختيار");
        m.artAlways = S.t("السماح دائماً من هذا الكمبيوتر");
        m.promptLateText = S.tv(SetupRunner.PROMPT_LATE);
        m.artTitle = S.t("السماح بتصحيح USB؟");
        m.artCancel = S.t("إلغاء");
        m.artAllow = S.t("السماح");
        m.calm = r.kind() == SetupRunner.Kind.UNDO ? S.t("لا تطفي التلفزيون لين نخلّص.") : S.t("تقدر ترتاح، ما نحتاج منك شي الحين. بس لا تطفي التلفزيون.");
        return m;
    }

    /** R-1041: the run's newest line in «اللغة»; one the table does not have stays off an English screen (it stood there in Arabic) */
    private static String doing(String line) {
        String said = SetupRunner.said(line, TR);
        return S.en() && said.matches("(?s).*[\\u0600-\\u06FF].*") ? "" : said;
    }

    private void updateProgress(SetupRunner r) {
        if (progress == null) return;
        progress.show(modelOf(r));
        say("", GOLD);   // the page says it all itself
        detail("");
        if (!ticking && r.running()) { ticking = true; clock.postDelayed(secondTick, 1000); }
    }

    private void buildWifi() {
        hero(S.t("خطوة منك قبل الشاشة الرئيسية"), "");
        add(text(S.tv(SetupRunner.WIFI_ASK_TEXT), 17, "Regular", TEXT), dp(8));
        LinearLayout side = SideCol.fresh(page);
        final TextView more = button(S.t("كمّل"));
        more.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go(false); } });
        side.addView(more, right(dp(12)));
        undo = button(S.t("تراجع"));
        undo.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go(true); } });
        side.addView(undo, right(0));
        page.focusFirst(more);
        say("", GOLD);
    }

    /** Every fixed sentence SetupRunner shows (labels, the plan, the prompt lines, the Wi-Fi question), marked for the table: tests/setup_i18n_test.py checks the list against the runner. */
    static final String[] WORDS = {
        S.n("فحص التلفزيون"),
        S.n("نسخة احتياطية من حالة التلفزيون"),
        S.n("الميزات المحمية"),
        S.n("قياس الذاكرة قبل"),
        S.n("أذونات تلفزيونك"),
        S.n("القائمة الآمنة"),
        S.n("قائمة المجتمع"),
        S.n("تسريع التلفزيون"),
        S.n("تثبيت شاشة التوقف"),
        S.n("حفظ وضعك"), S.n("شاشة التوقف"), S.n("تخفيف التلفزيون"), S.n("جاهز"),   // the words of the progress screen's bar
        S.n("شاومي"), S.n("سوني"), S.n("سكاي ورث"),   // DevWay: the makers and the ways
        S.n("الإعدادات، ثم النظام، ثم حول"), S.n("الإعدادات، ثم تفضيلات الجهاز، ثم حول"), S.n("اضغط على إصدار نظام Android TV 7 مرات"), S.n("اضغط على Build 7 مرات"), S.n("شغّل تصحيح USB من خيارات المطوّر"),
        S.n("تفعيل شاشة التوقف"),
        S.n("TV Bro و SmartTube"),
        S.n("التشغيل التلقائي"),
        S.n("الشاشة الرئيسية"),
        S.n("قياس الذاكرة بعد"),
        S.n("التقرير"),
        S.n("التراجع"),
        S.n("أجوبة قائمة المجتمع"),
        S.n("نحفظ حالة التلفزيون الآن (نسخة احتياطية) قبل أي تغيير، ونرجّع أي ميزة محمية موقوفة (البث، الصوت، الريموت، المتجر)."),
        S.n("نقيس الذاكرة قبل الإعداد وبعده: بيطفي التلفزيون ويشتغل مرتين، ونرجع نجهّزه وحدنا بعد كل مرة."),
        S.n("نقيس الذاكرة قبل الإعداد وبعده قراءةً سريعة، بدون إعادة تشغيل التلفزيون."),
        S.n("نعطي تلفزيونك أذوناته (الموقع، منبّهات الأذان، التحديثات)."),
        S.n("نوقف تطبيقات القائمة الآمنة (إعلانات وتتبّع وعروض)، ونسجّلها لنرجعها بزر واحد."),
        S.n("القائمة الآمنة: ما فيه شي منها شغّال في هذا التلفزيون."),
        S.n("نوقف %s تطبيقاً من القائمة الآمنة (إعلانات وتتبّع وعروض)، ونسجّلها لنرجعها بزر واحد."),
        S.n("نطابق قائمة المجتمع لطراز تلفزيونك إذا لقيناها، ونترك المشكوك فيه شغّال. بدون إنترنت نتركها."),
        S.n("بعد إيقافها نتأكد من الريموت مرة ثانية، وإذا ما خلصت التجربة نرجعها كلها وحدنا."),
        S.n("نسرّع التلفزيون: حركات أقصر، ومتجر Play لا يعمل في الخلفية."),
        S.n("نحدّث شاشة التوقف إذا فيه نسخة أحدث، ونفعّلها."),
        S.n("نثبّت شاشة التوقف من إصداراتنا (بعد التأكد أنها موقّعة بمفتاحنا)، ونفعّلها."),
        S.n("نسمح لتطبيقاتنا بالعمل عند تشغيل التلفزيون (الأذان ووقت المشاهدة بعد إعادة التشغيل)."),
        S.n("تلفزيونك هو الشاشة الرئيسية أصلاً."),
        S.n("نخلي تلفزيونك هي الشاشة الرئيسية. إذا ما اشتغلت خلال 5 دقائق ترجع الأصلية وحدها."),
        S.n("وقبلها نطلب منك نسيان شبكة الواي فاي والاتصال بها من جديد (هذا التلفزيون يحفظها باسم وسيط الإعداد)."),
        S.n("نكتب تقرير بدون أي معلومة شخصية، وتقدر ترسله برمز QR إذا حبيت."),
        // R-1041: the run's lines every setup shows, and the one that asks for something
        S.n("Play Protect ما قبل التثبيت، فوقّفنا فحصه لهذا التثبيت بس ونرجّعه بعده على طول. إذا طلعت لك رسالة منه اضغط تثبيت على أي حال."),
        S.n("نشوف ذاكرة تلفزيونك، لحظات."),
        S.n("المساحة في تلفزيونك تكفي."),
        S.n("المساحة قليلة، فنظّفنا الملفات المؤقتة."),
        S.n("نجرّب زر الرئيسية: تطلع إعدادات التلفزيون لحظة وترجع وحدها. لا تضغط شي."),
        S.n("TV Bro و SmartTube مثبّتان من قبل: نتركهما."),
        S.n("ثبّت أيضاً TV Bro (متصفح) و SmartTube (يوتيوب بدون إعلانات)"),
        S.n("التلفزيون يسأل عن السماح بتصحيح USB: اختر السماح دائماً بالريموت."),
        S.n("ما ظهرت الرسالة؟ أعد تشغيل التلفزيون وافتح إعداد تلفزيوني واضغط ابدأ وخلك عند التلفزيون"),
        S.n("ما بدأنا الإعداد، وما تغيّر شي في التلفزيون."),
        S.n("قبل تبديل الشاشة الرئيسية: شبكة الواي فاي محفوظة باسم وسيط الإعداد في هذا التلفزيون، وإيقافه يمسحها. افتح إعدادات التلفزيون ← الشبكة، واختر انسَ الشبكة، ثم اتصل بها من جديد بنفس كلمة المرور (خلّها قدامك قبل). ما ظهر خيار انسَ الشبكة أو ما رضي (مجرّبة على شاومي)؟ اتصل أول بنقطة اتصال من جوالك، بعدها انسَ شبكة البيت وارجع اتصل بها من الإعدادات. بعدها ارجع هنا واضغط كمّل. ما تبي؟ اضغط كمّل بدونها، ونمشي والوسيط شغّال."),
    };

    // Home results are translated one sentence at a time, including after a restart.
    static final String[] HOME_WORDS = {
        S.n("تلفزيونك صار الشاشة الرئيسية."),
        S.n("اضغط ابدأ ونرجع لها."),
        S.n("انقطعت هذه الخطوة (التلفزيون اشتغل من جديد أو التطبيق تقفّل) فما أعدناها وحدها."),
        S.n("التلفزيون ما عطانا قائمة تطبيقاته، فما بدّلنا الشاشة الرئيسية."),
        S.n("ما عرفنا ما الشاشة الرئيسية الأصلية لهذا التلفزيون، فتركناها كما هي."),
        S.n("ما عرفنا أي تطبيق هو الشاشة الرئيسية الآن، فما بدّلناها."),
        S.n("ما قدرنا نضبط مفتاح الأمان، فما بدّلنا الشاشة الرئيسية."),
        S.n("ما قبل التلفزيون تعيين تلفزيونك شاشة رئيسية."),
        S.n("هذا الجهاز لا يسمح بإيقاف شاشته الرئيسية الأصلية."),
        S.n("ما قبل التلفزيون إيقاف الشاشة الرئيسية الأصلية."),
        S.n("الشاشة الرئيسية ما فتحت تلفزيونك."),
        S.n("الواي فاي ما بقي كما كان بعد إيقاف وسيط الإعداد، فأوقفنا التبديل."),
        S.n("تلفزيونك ما ظهر في الواجهة لما شغّلناه."),
        S.n("تركنا وسيط الإعداد شغّالاً عشان ما تضيع شبكة الواي فاي المحفوظة باسمه."),
        S.n("رجّعنا الشاشة السابقة وتأكدنا أن تلفزيونك مو الشاشة الرئيسية."),
        S.n("ما تأكدنا أي شاشة تفتح الآن، ومفتاح الأمان بيحاول يرجّع السابقة."),
        S.n("افتح تلفزيونك من صف التطبيقات."),
        S.n("اضغط زر الرئيسية في الريموت للتأكد."),
        S.n("انتظر 5 دقائق ثم اضغط زر الرئيسية في الريموت."),
        S.n("إذا انقطع الواي فاي اتصل به من إعدادات التلفزيون ← الشبكة."),
        S.n("زر الرئيسية ما زال يفتح الشاشة الأصلية، فما عطّلناها."),   // R-1528: the factory step
        S.n("شغّل إضافات تلفزيونك من إعداد تلفزيوني أول، وبعدها ارجع هنا."),
        S.n("هذا التلفزيون يرجّع شاشته الأصلية لما يشتغل: نشغّل إضافات تلفزيونك عشان يبقى تلفزيونك."),   // R-1934
        S.n("ما قدرنا نشغّل إضافات تلفزيونك الآن، ونعرضها عليك في آخر الإعداد."),
    };

    /** Why it stopped before any change (SetupEngine.precheck, SetupPrep.backup), shown on that page (R-703). */
    static final String[] STOPS = {
        S.n("هذا الجهاز يشتغل بنظام الجوالات مو نظام التلفزيونات، فما غيّرنا فيه شي. تقدر تختار تلفزيونك من إعدادات الشاشة الرئيسية."),
        S.n("ما قال لنا التلفزيون وش هو، فما غيّرنا شي. انتظر دقيقة وجرّب مرة ثانية."),
        S.n("ما قال لنا التلفزيون وش تطبيقاته، فما غيّرنا شي. جرّب مرة ثانية."),
        S.n("ما قدرنا نحفظ وضع تلفزيونك الحالي، فما غيّرنا شي. اضغط ابدأ مرة ثانية."),
        S.n("صار شي ما توقعناه ووقفنا عنده. اضغط تراجع وجرّب من جديد."),   // SetupRunner's own fault, on the same page
    };

    /** R-996: an end that is the connection's own word (SetupRunner.friendly, cutText): a cancelled or unanswered question, a cut line */
    static final String[] CUTS = {
        S.n("ما ظهرت رسالة السماح؟ أعد تشغيل التلفزيون ثم اضغط ابدأ مرة ثانية. ما تغيّر شي في التلفزيون."),
        S.n("ضغطت إلغاء. اضغط ابدأ مرة ثانية واختر السماح دائماً. ما تغيّر شي في التلفزيون."),
        S.n("ما وصلنا ردّ على سؤال السماح بتصحيح USB. اضغط ابدأ مرة ثانية واختر السماح دائماً. إذا ما ظهرت الرسالة أصلاً: أعد تشغيل التلفزيون ثم جرّب. ما تغيّر شي في التلفزيون."),
        S.n("انقطع الاتصال بالتلفزيون. إذا كنا في نص تبديل الشاشة الرئيسية ترجع الأصلية وحدها بعد 5 دقائق. جرّب مرة ثانية."),
        S.n("انقطع الاتصال بالتلفزيون أثناء تبديل الشاشة الرئيسية. مفتاح الأمان يرجّع الشاشة الأصلية وحده خلال 5 دقائق. إذا ما رجعت اضغط تراجع. وبعدها اضغط ابدأ ونمشي من وين وقفنا."),
        S.n("انقطع الاتصال بالتلفزيون، والشاشة الرئيسية كما هي (ما كنا في منتصف تبديلها). اضغط ابدأ ونمشي من وين وقفنا."),
        S.n("تصحيح USB مطفأ في التلفزيون. فعّله (خيارات المطوّر ← تصحيح USB) ثم اضغط ابدأ."),
        S.n("هذا التلفزيون يطلب التصحيح اللاسلكي؛ استخدم تصحيح USB العادي."),
        S.n("ما رجع الاتصال بالتلفزيون بعد إعادة تشغيله. تأكد أن تصحيح USB ما زال مفعّلاً، ثم اضغط ابدأ ونمشي من وين وقفنا."),
    };

    /** The ends SetupRunner.endOf says in fixed words, marked for the table (the done screen shows them with S.tv; tests/tester_fixes_test.py). */
    static final String[] ENDS = {
        S.n("تم الرجوع. أطفئ تصحيح USB من خيارات المطوّر، واختر إلغاء تراخيص تصحيح USB لتنظيف التلفزيون."),
        S.n("انتهى الرجوع مع ملاحظات"),
        S.n("توقّفنا قبل أي تغيير."),
        S.n("انتهى الإعداد. اضغط زر الرئيسية في الريموت. ثم أطفئ تصحيح USB من خيارات المطوّر واختر إلغاء تراخيص تصحيح USB إذا ما تحتاجها (التراجع من هنا يحتاجها)."),
    };

    private static SetupRunner.State stateOf(List<SetupRunner.Step> steps, String id) {
        for (SetupRunner.Step s : steps) if (s.id.equals(id)) return s.state;
        return null;
    }

    /** Android's own page to choose the home; a TV without it: its settings */
    private void homeSettings() {
        for (String a : new String[] {android.provider.Settings.ACTION_HOME_SETTINGS, android.provider.Settings.ACTION_SETTINGS})
            try { startActivity(new android.content.Intent(a)); return; } catch (RuntimeException e) { }   // none here, or not ours to open: the next
    }

    private void buildDone(SetupRunner r) {
        final SetupRunner.End e = r.end();
        final boolean undone = r.kind() == SetupRunner.Kind.UNDO, full = r.kind() == SetupRunner.Kind.FULL;
        page.noSide();
        if (e.retry) {   // 4.4: «إلغاء» on the prompt, or no answer: nothing changed; the same job again, first and focused (a full run shows this on the start screen)
            hero(S.t("ما بدأنا بعد"), S.tv(e.text));
            final TextView again = button(undone ? S.t("تراجع") : S.t("ابدأ"));
            again.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dismissed = e; go(undone); } });
            add(again, dp(12));
            page.focusFirst(again);
            say("", GOLD);
            return;
        }
        final List<SetupRunner.Step> steps = r.steps();
        final FileStore files = new FileStore(this);
        final boolean whole = !e.bad && SetupRunner.DONE_TEXT.equals(e.text), good = whole || undone && SetupRunner.UNDONE_TEXT.equals(e.text);
        final boolean named = SetupHook.oursIsDefault(this), wanted = SetupHook.oursWanted(this), ours = named || wanted;   // R-1001: Android 8 and 9 and a Google TV name their own home also when Home opens ours
        watchLeft = (full || whole) && EndFacts.left(SetupHook.watchOpen(this), named, wanted);
        String title, line;
        if (whole && watchLeft) {   // R-1445: it works today; this TV would take Home back at its next start, so it is not called done
            title = S.t("باقي خطوة وحدة");
            line = watchLine();
        } else if (whole) {
            title = S.t("تلفزيونك جاهز");
            boolean remote = HomeTrust.read(files.get(HomeTrust.DEBT), files.get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.NONE)).state == HomeTrust.State.PASSED;
            line = !ours ? S.t("كل شي جاهز، وتفتح تلفزيونك من أيقونته في صف التطبيقات.") : remote ? S.t("كل شي اشتغل، والريموت تمام.") : S.t("كل شي اشتغل.");
        } else {
            title = good ? S.t("رجع تلفزيونك زي ما كان") : undone ? S.t("ما رجع كل شي") : r.kind() == SetupRunner.Kind.ANSWERS ? S.t("تم") : e.bad ? S.t("ما خلصنا الإعداد كله") : S.t("خلّصنا، وتركنا كم شي");
            line = S.tv(e.text);
        }
        final List<SetupRunner.Step> left = SetupRunner.left(steps);
        final boolean count = !good && r.kind() != SetupRunner.Kind.ANSWERS && e.text.indexOf(':') > 0 && !left.isEmpty();   // R-746: how many, then each one on a line of its own; it was one long sentence of counts, Arabic in English too
        if (count) line = undone ? S.t("رجّعنا اللي قدرنا عليه، وفيه شي ما رجع. اضغط تراجع مرة ثانية.") : leftLine(left.size());
        android.widget.ImageView badge = icon(good && !watchLeft ? sa.urtv.home.R.drawable.ic_check : sa.urtv.home.R.drawable.ic_info, 56, good && !watchLeft);
        over.addView(badge, new LinearLayout.LayoutParams(dp(56), dp(56)));
        final TextView said = hero(title, digits(line));
        if (!good) for (SetupRunner.Step s : steps) if (SetupRunner.gate(s.id) && s.state == SetupRunner.State.FAILED && !s.reason.isEmpty()) add(text(digits(S.tv(s.reason)), 14, "Regular", DIM), dp(12));   // it stopped before any change: why
        String home = full ? SetupRunner.homeNotice(steps, files, TR) : "";
        if (!home.isEmpty()) {
            homeNotice = text(digits(home), 17, "Medium", GOLD);
            add(homeNotice, dp(12));
        }
        if (count) {
            int n = 0;
            for (SetupRunner.Step s : left) {
                if (!home.isEmpty() && "home".equals(s.id)) continue;   // its words are just above
                if (n++ == 2) break;   // the rest is in the details
                String why = s.reason == null ? "" : SetupRunner.said(s.reason.trim(), TR);
                add(text(digits(undone ? why : S.tv(SetupRunner.label(s.id)) + (why.isEmpty() ? "" : ": " + why)), 14, "Regular", DIM), dp(8));
            }
        }
        TextView hold = null;
        if (watchLeft) {
            if (!whole) add(text(watchLine(), 17, "Medium", GOLD), dp(12));
            hold = button(S.t("شغّل إضافات تلفزيونك"));
            hold.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                SetupGate.guard(SetupActivity.this, () -> startActivity(new android.content.Intent(SetupActivity.this, sa.urtv.home.ExtrasActivity.class).putExtra("sa.urtv.home.EXTRAS_FOR", "home")), () -> { });
            } });
            add(hold, dp(12));
        }
        computerHelp();
        if (whole && !watchLeft && usbOn()) add(text(S.t("تقدر تطفي تصحيح USB الحين، والطريقة في التفاصيل."), 14, "Regular", DIM), dp(12));
        LinearLayout both = row();
        TextView again = null;
        if ((full || r.kind() == null) && e.bad) {   // its lines say «اضغط ابدأ مرة ثانية»: the button is here (no kind: the end of a full run read back after the app was closed)
            boolean phones = false;
            for (SetupRunner.Step s : steps) phones |= SetupEngine.NOT_A_TV.equals(s.reason);
            final boolean noTv = phones;   // R-703: starting again ends the same way there; Android's own choice of a home works
            again = button(noTv ? S.t("إعدادات الشاشة الرئيسية") : S.t("ابدأ"));
            again.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (noTv) SetupGate.guard(SetupActivity.this, () -> homeSettings(), () -> { }); else go(false); } });
            both.addView(again, share(noTv ? 2 : 1.3f, 0));
        }
        final TextView ok = button(whole ? S.t("يلا نبدأ") : S.t("تم"));
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dismissed = e;
                // it ends the setup: the home opens and this screen goes (build 208: nothing happened, the screen stayed in front)
                startActivity(new android.content.Intent(SetupActivity.this, sa.urtv.home.MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
                finish();
            }
        });
        both.addView(ok, share(1, again != null ? dp(12) : 0));
        undo = button(whole ? S.t("رجّعه زي ما كان") : S.t("تراجع"));
        undo.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go(true); } });
        both.addView(undo, share(1, dp(12)));
        add(both, dp(8));
        if (full || whole) facts(steps, whole && !watchLeft ? said : null);
        readReport(files);
        if (full && stateOf(steps, "extras") == SetupRunner.State.FAILED) {   // R-1004: the apps that did not come have a page of their own, with a button each
            TextView apps = under(S.t("جرّب التطبيقات مرة ثانية"));
            apps.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                SetupGate.guard(SetupActivity.this, () -> startActivity(new android.content.Intent(SetupActivity.this, sa.urtv.home.SuggestedAppsActivity.class)), () -> { });
            } });
        }
        detailsButton(S.t("التفاصيل والتقرير"), new Runnable() { public void run() { doneDetails(full || whole, steps, elapsedText(SetupRunner.get(), true)); } });
        if (hold != null && again == null) page.focusFirst(hold);   // a setup that stopped says «ابدأ» first (R-692); the add-on is the next step after a whole one
        else page.focusFirst(again != null ? again : ok);
        say("", GOLD);
    }

    /** R-1445: the next step's one line, with its button */
    private static String watchLine() { return S.t("هذا التلفزيون ممكن يرجّع شاشته الأصلية لما يشتغل. شغّل إضافات تلفزيونك، وترجّعك لتلفزيونك وحدها."); }

    private static String leftLine(int n) {
        return n == 1 ? S.t("فيه شي واحد ما تم، والباقي تمام. تبي ترجّع كل شي؟ اضغط تراجع.") : n == 2 ? S.t("فيه خطوتين ما تمّت، والباقي تمام. تبي ترجّع كل شي؟ اضغط تراجع.")
             : S.t("فيه %s أشياء ما تمّت، والباقي تمام. تبي ترجّع كل شي؟ اضغط تراجع.", String.valueOf(n));
    }

    /** beside the result: the home, the screensaver and the apps as they really are now */
    private void facts(List<SetupRunner.Step> steps, TextView fine) {
        LinearLayout p = column();
        p.setPadding(dp(16), dp(16), dp(16), dp(4));
        p.setBackground(sa.urtv.home.GlassPaint.panel(this, look, 18));
        endLook = new EndLook(stateOf(steps, "home") == SetupRunner.State.FAILED, fine);
        p.addView(fact(sa.urtv.home.R.drawable.ln_home, S.t("الشاشة الرئيسية"), endLook.role, endLook.watch), right(dp(12)));
        SetupRunner.Step saver = null;
        for (SetupRunner.Step s : steps) if ("screensaver".equals(s.id)) saver = s;
        if (saver != null) p.addView(fact(sa.urtv.home.R.drawable.ln_moon, S.t("شاشة التوقف"), saver.state == SetupRunner.State.DONE ? S.t("شغّالة")
            : SetupEngine.asksWebView(saver.reason) ? S.t("تنتظر تحديث Android System WebView من متجر Play") : stateOf(steps, "install-saver") == SetupRunner.State.FAILED ? S.t("ما تثبّتت بعد") : S.t("ما اشتغلت، وتقدر تختارها من إعدادات التلفزيون")), right(dp(12)));   // R-1002: one reason, the same as beside it
        p.addView(fact(sa.urtv.home.R.drawable.ln_fast, endLook.apps, endLook.appsLine), right(dp(12)));
        endLook.run();
        SideCol.fresh(page).addView(p, right(0));
    }

    /** the last report's address for its code: read from the disk when the result's page is built, on a thread, long before «التفاصيل والتقرير» is pressed */
    private volatile String reportUrl;

    private void readReport(final FileStore files) {
        reportUrl = null;
        new Thread(new Runnable() { @Override public void run() {
            String report = files.get(SetupReport.FILE);
            if (report != null && !report.isEmpty()) reportUrl = SetupRunner.shareUrl(report);
        } }, "setup-report").start();
    }

    private void doneDetails(boolean full, List<SetupRunner.Step> steps, String took) {
        String url = full ? reportUrl : null;
        if (url != null) {
            // the owner: «too big and dense». The packed report (SetupReport.pack) needs a far smaller code; it sits in a white card (its quiet zone), its words beside it
            LinearLayout words = column();
            words.addView(text(S.t("امسح الرمز بجوالك وتشوف تقرير الإعداد، وترسله للمطوّر إذا حبيت (بدون أي معلومة شخصية)."), 14, "Regular", TEXT), right(dp(8)));
            if (!took.isEmpty()) words.addView(text(took, 14, "Regular", DIM), right(0));
            longer.addView(qrBeside(words, url, QR_DP), right(dp(16)));
        }
        longer.addView(text(S.t("بعد الإعداد أطفئ التصحيح:"), 17, "Medium", TEXT), right(dp(4)));
        longer.addView(text(digits(S.t("1. الإعدادات ← تفضيلات الجهاز ← خيارات المطوّر.")), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(digits(S.t("2. اختر إلغاء تراخيص تصحيح USB.")), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(digits(S.t("3. أطفئ تصحيح USB. وإذا بغيت التراجع من هنا، شغّله قبل.")), 14, "Regular", TEXT), right(dp(12)));
        longer.addView(text(S.t("إذا احتجت شي:"), 17, "Medium", TEXT), right(dp(4)));
        if (homeNotice == null) longer.addView(text(digits(S.t("زر الرئيسية ما فتح تلفزيونك؟ انتظر 5 دقائق ترجع الأصلية وحدها، أو اضغط %s.", undo.getText())), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(S.t("تطبيق تحتاجه صار موقوف؟ اضغط %s ويرجع كل اللي أوقفناه.", undo.getText()), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(S.t("انقطع الواي فاي؟ اتصل به من إعدادات التلفزيون ← الشبكة."), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(S.t("تبي التلفزيون زي ما كان؟ شغّل تصحيح USB واضغط %s.", undo.getText()), 14, "Regular", TEXT), right(dp(4)));
        longer.addView(text(S.t("تبي تحذف تلفزيونك؟ اضغط %s أول، عشان ترجع الشاشة الأصلية قبل.", undo.getText()), 14, "Regular", TEXT), right(dp(8)));
    }

    // ---- the buttons --------------------------------------------------------------------------------------------------------------

    private void go(final boolean undoIt) {
        if (running) return;
        if (!undoIt && !agreed && !mode.equals("wifi") && (boxShown || !ProblemReport.allowed(new FileStore(this)))) {   // «تراجع» never waits for the box, nor does a run that only waits for the Wi-Fi (begun by a version without it)
            if (!mode.equals("start")) { dismissed = SetupRunner.get().end(); show(); }   // «again» on the result page: the box is on the start page
            if (consent != null) consent.requestFocus();
            note(S.t("علّم المربع أول، وبعدها نبدأ الإعداد."));
            return;
        }
        if (!undoIt && !mode.equals("wifi") && !usbOn() && !usbAsked) {   // R-1938: a run now would only end with «USB is off». Once: a TV that says it wrongly still starts at the second press
            usbAsked = true;
            if (!mode.equals("start")) { dismissed = SetupRunner.get().end(); show(); }
            if (opener != null) opener.requestFocus();
            note(S.t("شغّل تصحيح USB أول، وبعدها نبدأ الإعداد."));
            return;
        }
        // with a family PIN set, the PIN first
        SetupGate.guard(this, new Runnable() { @Override public void run() { goAfterPin(undoIt); } }, new Runnable() { @Override public void run() { } });
    }

    private void goAfterPin(final boolean undoIt) {
        if (running) return;
        if (!undoIt && agreed) try { ProblemReport.choose(new FileStore(this), true); } catch (java.io.IOException ignored) { }   // not written: the setup goes on, nothing is sent
        // the run itself is the runner's (one at a time, on a thread that outlives this screen): this screen starts it and shows what it says
        SetupRunner.Options o = new SetupRunner.Options();
        o.extras = extras;
        o.picks = new java.util.ArrayList<>(picks);
        o.fullMeasure = sa.urtv.home.DebugFlags.on(this, "fullmeasure");   // 4.4: a tester's switch (dock.sh debug fullmeasure on): the full measure with its restarts
        SetupRunner.Start s = SetupRunner.get().start(undoIt ? SetupRunner.Kind.UNDO : SetupRunner.Kind.FULL, o, new SetupHost(this));
        if (s != SetupRunner.Start.STARTED) {
            say(S.t("يعمل إعداد آخر الآن؛ انتظر حتى ينتهي."), GOLD);
            return;
        }
        dismissed = null;
        show();
    }

    /** While a run is going: the screen stays on (the screensaver would cut it; SetupService also holds it, and our screensaver steps aside). */
    private void busy(boolean on) {
        if (on && !running) {
            running = true;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);   // only while a run is going (the screensaver would cut it)
        } else if (!on && running) {
            running = false;
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    /** the small line under the page's words; empty, it takes no room */
    private void detail(String t) { detail.setText(t); detail.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE); }

    /** the one line over «ابدأ» (the box is not ticked) */
    private void note(String t) {
        if (note == null) return;
        note.setText(t);
        note.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void say(String t, int color) {
        status.setText(digits(t));
        status.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
        if (offers != null) offers.setVisibility(t.isEmpty() ? View.VISIBLE : View.GONE);   // what is said now comes before what the setup brings
        status.setTextColor(color);
        // the answer to the press is in sight even when the plan above pushes it under the screen's edge
        if (!t.isEmpty()) status.post(new Runnable() { @Override public void run() { status.requestRectangleOnScreen(new android.graphics.Rect(0, 0, status.getWidth(), status.getHeight())); } });
    }

    private boolean resumedNow;

    @Override protected void onResume() {
        super.onResume();
        resumedNow = true;
        SetupRunner.get().setListener(new Runnable() {
            @Override public void run() { runOnUiThread(new Runnable() { @Override public void run() { show(); } }); }
        });
        SetupRunner.get().screenShown();   // the home need not open this screen again
        if (mode.equals("start") && (usbOn() != usbShown || devOn() != devShown)) {   // back from the TV's settings: the page says so
            mode = "";
            SetupRunner.End e = SetupRunner.get().end();
            usbAsked = false;
            if (!usbShown && usbOn() && e != null && e.text.startsWith("تصحيح USB مطفأ")) dismissed = e;   // it is on now: the line that says it is off goes
        }
        show();   // a run started before this screen was opened (or while it was closed) is shown as it is now
        if (endLook != null) endLook.run();   // the result page came back: its rows as they are now
    }

    /**
     * 4.4 (step 86 B): the TV's «السماح بتصحيح USB؟» is a window over this screen. When it closes this screen gets its focus back; if the run was still
     * waiting for the answer, the runner counts it as «إلغاء» unless the TV answers within a few seconds (SetupRunner.promptClosed). The screen never
     * closes by itself: it says «ضغطت «إلغاء»…» and offers «ابدأ» again.
     */
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        SetupRunner r = SetupRunner.get();
        if (!hasFocus && r.promptWaiting()) { promptCovered = true; r.promptCoveredNow(); }
        else if (hasFocus && promptCovered) {
            promptCovered = false;
            if (r.promptWaiting()) r.promptClosed(System.currentTimeMillis());
        }
    }

    private boolean promptCovered;

    @Override protected void onPause() {
        resumedNow = false;
        if (SetupRunner.get().promptWaiting()) SetupRunner.get().promptCoveredNow();   // the dialog over this screen, or the person left it: not «no dialog»
        SetupRunner.get().setListener(null);
        super.onPause();
    }

    /** A line of the recovery attempt at the start of this screen (not a run: the runner's lines are shown by show()). */
    private void line(final String t) {
        runOnUiThread(new Runnable() { @Override public void run() { detail(digits(t)); } });
    }

    // ---- views --------------------------------------------------------------------------------------------------------------------

    /** the runner's fixed Arabic sentences, in the person's language (WORDS lists them for the table) */
    private static final java.util.function.UnaryOperator<String> TR = new java.util.function.UnaryOperator<String>() { @Override public String apply(String ar) { return S.tv(ar); } };

    private String digits(String s) { return DigitsText.convert(s, Digits.latin()); }

    private void add(View v, int bottom) { body.addView(v, right(bottom)); }

    /** a new page: nothing of the one before in the title's line, over it, under the words or behind the details */
    private void clear() {
        over.removeAllViews();
        head.removeAllViews();
        head.addView(page.title, new LinearLayout.LayoutParams(0, -2, 1f));
        page.title.setVisibility(View.VISIBLE);
        longer.removeAllViews();
        longer.setVisibility(View.GONE);
        body.setVisibility(View.VISIBLE);
        longerBy = null;
        offers = null;
        endLook = null;
        note = null;
        foot.removeAllViews();
        dead = null;
        if (mouse) deadButton();
    }

    /**
     * R-594, R-1022 (the owner: a remote that is dead cannot press it): «ريموتي ما يشتغل» stands under the words of every page from the moment a mouse moves here. Without one there is
     * nothing to press: before the remote's trial nothing is changed yet, and the trial gives the TV's own home back by itself.
     */
    private void deadButton() {
        dead = under(S.t("ريموتي ما يشتغل"));
        dead.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { deadRemote(); } });
    }

    private TextView dead;
    private boolean mouse;

    private void mouseHere(android.view.MotionEvent e) {
        if (mouse || foot == null || !e.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) return;
        mouse = true;
        if (dead == null) deadButton();
    }

    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent e) { mouseHere(e); return super.dispatchGenericMotionEvent(e); }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { mouseHere(e); return super.dispatchTouchEvent(e); }

    /** the page's big first line and the short one under it */
    private TextView hero(String title, String line) {
        page.title.setText(title);
        TextView t = text(line, 17, "Regular", DIM);
        if (!line.isEmpty()) add(t, dp(16));
        return t;
    }

    /** a quiet button in the row under the words */
    private TextView under(String label) {
        TextView t = quiet(label);
        small(t);
        foot.addView(t, share(1, foot.getChildCount() == 0 ? 0 : dp(8)));
        return t;
    }

    private void small(TextView t) { t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14); t.setPadding(dp(12), dp(8), dp(12), dp(8)); }

    /** the button at the page's foot that opens its long words ({@code fill} makes them, once) and closes them again */
    private void detailsButton(String label, final Runnable fill) {
        longerBy = under(label);
        longerLabel = label;
        longerBy.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (longer.getChildCount() == 0) fill.run();
            details(longer.getVisibility() != View.VISIBLE);
        } });
    }

    private void details(boolean open) {
        longer.setVisibility(open ? View.VISIBLE : View.GONE);
        body.setVisibility(open ? View.GONE : View.VISIBLE);
        if (longerBy != null) longerBy.setText(open ? S.t("رجوع") : longerLabel);
        page.scroll.scrollTo(0, 0);
        page.focusFirst(longerBy);   // the long words are read first, then the button
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(Dir.layout());
        return c;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutDirection(Dir.layout());
        r.setBaselineAligned(false);
        return r;
    }

    private LinearLayout.LayoutParams share(float weight, int before) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, weight);
        p.setMarginStart(before);
        return p;
    }

    /** a line icon in the accent on its soft tile; {@code full}: the other way round, for the tick of a good ending */
    private android.widget.ImageView icon(int res, int sizeDp, boolean full) {
        android.widget.ImageView i = new android.widget.ImageView(this);
        i.setImageResource(res);
        i.setColorFilter(full ? (look.light ? 0xFFFFFFFF : 0xFF14161A) : GOLD);
        i.setBackground(sa.urtv.home.GlassPaint.fill(this, full ? GOLD : (GOLD & 0x00FFFFFF) | 0x2B000000, sizeDp / 4f + 2, 0));
        int pad = dp(sizeDp / 5f);
        i.setPadding(pad, pad, pad, pad);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return i;
    }

    private View fact(int res, String big, String small) { return fact(res, big, text(small, 14, "Regular", DIM)); }

    /** an icon and what it says: a few words, and a shorter line or two under them */
    private View fact(int res, String big, TextView... small) { return fact(res, text(big, 17, "Medium", TEXT), small); }
    private View fact(int res, TextView big, TextView... small) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon(res, 40, false), new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout words = column();
        words.addView(big, right(0));
        for (TextView t : small) words.addView(t, right(0));
        r.addView(words, share(1, dp(16)));
        return r;
    }

    private View numbered(int n, String line, int sp) {
        LinearLayout r = row();
        TextView no = text(digits(String.valueOf(n)), sp, "Medium", GOLD);
        no.setMinWidth(dp(24));
        r.addView(no, new LinearLayout.LayoutParams(-2, -2));
        r.addView(text(line, sp, "Regular", TEXT), share(1, 0));
        return r;
    }

    /** two lines of one button: the name, and a smaller line under it */
    private CharSequence two(String big, String small) {
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(big).append("\n");
        int at = b.length();
        b.append(small);
        b.setSpan(new android.text.style.AbsoluteSizeSpan(Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()))), at, b.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    /** the big first line's face (the display cut), else the medium one */
    private Typeface hero() {
        try { return Typeface.createFromAsset(getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); }
        catch (RuntimeException ignored) { return typeface("Medium"); }
    }

    /** a button in the glass look: the panel, the solid focus fill and its ink while focused; another window over this screen cannot press it */
    private TextView button(String label) {
        TextView t = text(label, 17, "Medium", TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));   // 4.4 compact: 44 dp, the main button of a screen
        t.setFocusable(true);
        t.setClickable(true);
        t.setFilterTouchesWhenObscured(true);
        sa.urtv.home.GlassPaint.card(t, look, 14);
        return t;
    }

    /** the tick box at the start of a row: a rounded square, filled with the accent and a tick when on, only its line when off. On the focus fill in the focus ink, its tick in the fill's colour: the accent and the dim line do not read there (R-627) */
    private final class TickBox extends android.graphics.drawable.Drawable {
        private final boolean on;
        private final int fill, line, ink;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        TickBox(boolean on, int fill, int line, int ink) { this.on = on; this.fill = fill; this.line = line; this.ink = ink; }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] s) { invalidateSelf(); return true; }
        @Override public int getIntrinsicWidth() { return dp(28); }
        @Override public int getIntrinsicHeight() { return dp(28); }
        @Override public void draw(android.graphics.Canvas c) {
            boolean focused = false;
            for (int s : getState()) focused |= s == android.R.attr.state_focused;
            android.graphics.Rect b = getBounds();
            android.graphics.RectF r = new android.graphics.RectF(b.left + dp(1), b.top + dp(1), b.right - dp(1), b.bottom - dp(1));
            p.setStyle(on ? android.graphics.Paint.Style.FILL : android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(focused ? look.onFocus : on ? fill : line);
            c.drawRoundRect(r, dp(8), dp(8), p);
            if (!on) return;
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setColor(focused ? look.focus | 0xFF000000 : ink);
            float w = b.width(), h = b.height();
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(b.left + w * 0.26f, b.top + h * 0.52f);
            path.lineTo(b.left + w * 0.43f, b.top + h * 0.69f);
            path.lineTo(b.left + w * 0.74f, b.top + h * 0.32f);
            c.drawPath(path, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());   // right in Arabic, left in English («اللغة»)
        t.setTextDirection(Dir.text());
        Typeface f = typeface(weight);
        if (f != null) t.setTypeface(f);
        return t;
    }

    private Typeface typeface(String weight) {
        try { return Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf"); }
        catch (RuntimeException ignored) { return null; }
    }

    /** a second choice beside the primary button: no panel at rest, the dim words; the focus fill and its ink when focused (the one filled button of a screen is the main one) */
    private TextView quiet(String label) {
        final TextView t = button(label);
        final android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_focused}, sa.urtv.home.GlassPaint.focused(this, look, 14));
        bg.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0));
        t.setBackground(bg);
        t.setTextColor(DIM);
        t.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean has) { t.setTextColor(has ? INK : DIM); } });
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
        look = page == null ? sa.urtv.home.GlassSource.look(this) : sa.urtv.home.GlassSource.behindBox(this, page);
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub; RED = look.warn;
    }
}
