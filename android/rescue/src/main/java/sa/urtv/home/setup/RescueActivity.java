package sa.urtv.home.setup;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * «إنقاذ تلفزيونك» (UrTV Rescue, 4.4): one screen, one big button «رجّع التلفزيون كما كان». Over the TV's own adb (127.0.0.1:5555, «تصحيح USB» on; the TV asks once
 * «السماح بتصحيح USB؟»), it turns back on what our setup turned off (the home's ledger where the home still answers, and in any case the TV's own homes, the setup wizard
 * and the stock home's helpers), gives Home to the stock home, takes «إضافات تلفزيونك» out of the accessibility list, and says what it did (RescuePlan decides).
 * Nothing is removed or turned off. Works with no home at all: it is opened from the TV's apps list or from Downloader.
 */
public class RescueActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(sa.urtv.home.ScreenFit.box(b)); }   // a TV that says twice its density

    private TextView state, button, all;
    /** where the build number is, per brand (the same lines as SetupActivity.DEV_HELP; tests/dev_help_test.py holds them equal) */
    static final String[] DEV_HELP = {
        "خيارات المطوّر ما تفتح؟ اضغط سبع مرات على رقم الإصدار، ومكانه حسب التلفزيون:",
        "TCL: الإعدادات ← النظام ← حول ← إصدار نظام Android TV (الأقدم: تفضيلات الجهاز ← حول ← Build)",
        "شاومي: الإعدادات ← تفضيلات الجهاز ← حول ← Build (بنظام Google TV: النظام ← حول ← إصدار نظام Android TV)",
        "سوني: الإعدادات ← النظام ← حول ← إصدار نظام Android TV (الأقدم: تفضيلات الجهاز ← حول ← Build)",
        "سكاي ورث: الإعدادات ← تفضيلات الجهاز ← حول ← Build (بنظام Google TV: النظام ← حول ← إصدار نظام Android TV)",
        "بعدها تلقى خيارات المطوّر تحت النظام أو تفضيلات الجهاز، وفيها تصحيح USB.",
    };
    private volatile boolean working;

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT);
        t.setLineSpacing(0, 1.25f);
        t.setTypeface(sa.urtv.home.OurFace.of(this, bold ? sa.urtv.home.OurFace.MEDIUM : sa.urtv.home.OurFace.REGULAR));   // R-1368
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** the theme family's colours (docs/design/THEME.md): the default, the soft dark */
    static final sa.urtv.home.Theme.Colors T = sa.urtv.home.Theme.of(sa.urtv.home.Theme.DEFAULT_LIGHT);

    /** a button of the theme family: the glass at rest, the solid focus fill and its ink while focused (as the home's GlassPaint.card) */
    static void themed(TextView b) {
        float d = b.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Math.round(sa.urtv.home.Theme.RADIUS_BUTTON_DP * d));
        g.setColor(T.button);
        b.setBackground(g);
        b.setTextColor(T.text);
        b.setOnFocusChangeListener((v, has) -> {
            g.setColor(has ? T.focus : T.button);
            b.setTextColor(has ? T.onFocus : T.text);
        });
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 4.4 (the owner: «ONE BOX for everything»): the same box as UrTV's setup (sa.urtv.home.Box, copied in), its words read before the button
        GradientDrawable face = new GradientDrawable();
        face.setColor(T.box);   // the theme family (docs/design/THEME.md): the soft dark, as every app by default; the rescue has no switch of its own
        face.setCornerRadius(dp(sa.urtv.home.Theme.RADIUS_BOX_DP));
        sa.urtv.home.Box page = sa.urtv.home.Box.make(this, face, T.text, T.sub, sa.urtv.home.OurFace.of(this, sa.urtv.home.OurFace.TITLE), View.LAYOUT_DIRECTION_RTL);
        page.page.setBackgroundColor(T.page);
        page.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sa.urtv.home.Compact.HERO_SP);
        page.title.setText("إنقاذ تلفزيونك");
        LinearLayout col = page.content;
        col.addView(text("يرجّع التلفزيون كما كان قبل UrTV: يشغّل الشاشة الأصلية ووسيط الإعداد وكل ما أوقفه إعدادنا، ويرجّع زر الرئيسية للشاشة الأصلية، ويطفي إضافات تلفزيونك. ما يحذف شيئاً.", 17, T.text, false));
        state = text("", 17, T.text, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(12);
        col.addView(state, sp);
        all = text("يحتاج تصحيح USB مفعّلاً (الإعدادات ← تفضيلات الجهاز ← حول ← اضغط Build سبع مرات ← خيارات المطوّر ← تصحيح USB). لما يسألك التلفزيون عن السماح بتصحيح USB اختر السماح دائماً.\n" + String.join("\n", DEV_HELP), 14, T.sub, false);   // 4.4: where the build number is, per brand (the setup screen has the same lines)
        all.setVisibility(View.GONE);
        col.addView(all, sp);
        // beside them (the approved pictures 480 to 485): what is needed first, for this TV alone (DevWay), and the one big button
        LinearLayout side = SideCol.fresh(page);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(T.button);
        panel.setCornerRadius(dp(18));
        LinearLayout need = new LinearLayout(this);
        need.setOrientation(LinearLayout.VERTICAL);
        need.setPadding(dp(16), dp(12), dp(16), dp(12));
        need.setBackground(panel);
        String maker = DevWay.maker(Build.MANUFACTURER, Build.BRAND);
        need.addView(text("يحتاج تصحيح USB" + (maker.isEmpty() ? "" : " في تلفزيونك " + maker), 17, T.text, true));
        String[] steps = DevWay.steps(maker, Build.VERSION.SDK_INT, googleTv());
        for (int i = 0; i < steps.length; i++) need.addView(text((i + 1) + ". " + steps[i], 14, T.sub, false));
        need.addView(text("إذا سألك التلفزيون اختر السماح دائماً.", 14, T.sub, false));
        TextView ways = button("ما لقيتها؟ كل الطرق", 14);
        ways.setOnClickListener(v -> { all.setVisibility(all.getVisibility() == View.GONE ? View.VISIBLE : View.GONE); page.scroll.scrollTo(0, 0); page.focusFirst(ways); });
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
        wp.topMargin = dp(8);
        need.addView(ways, wp);
        side.addView(need);
        button = button("رجّع التلفزيون كما كان", 17);
        button.setOnClickListener(v -> start());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(12);
        side.addView(button, bp);
        setContentView(page.page);
        page.focusFirst(button);
    }

    private TextView button(String s, int sp) {
        TextView b = text(s, sp, T.text, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));   // 4.4 compact: 44 dp
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setFocusable(true);
        b.setClickable(true);
        themed(b);
        return b;
    }

    /** Google TV's own home is on this TV: its settings have the new menu */
    private boolean googleTv() {
        try { getPackageManager().getPackageInfo(RescuePlan.LAUNCHERX, 0); return true; }
        catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** the answer to the press, in sight: the long ways are closed and the words start at their top */
    private void say(final String s) {
        runOnUiThread(() -> {
            state.setText(s);
            all.setVisibility(View.GONE);
            state.post(() -> state.requestRectangleOnScreen(new android.graphics.Rect(0, 0, state.getWidth(), state.getHeight())));
        });
    }

    private void start() {
        if (working) return;
        working = true;
        say("نتصل بالتلفزيون…");
        new Thread(this::rescue, "rescue").start();
    }

    /** nobody presses anything, and it runs in another process again and again */
    private static boolean ends(AdbClient adb, String pkg, String... seen) throws IOException {
        java.util.List<String> pids = new java.util.ArrayList<>(java.util.Arrays.asList(seen));
        while (RescueHome.more(pids)) { android.os.SystemClock.sleep(RescueHome.LOOK_MS); pids.add(adb.run(RescueHome.pid(pkg)).output); }
        return RescueHome.ends(pids);
    }

    private void rescue() {
        AdbClient adb = null;
        try {
            adb = AdbClient.connect("127.0.0.1", 5555, AdbKeys.load(this), Build.VERSION.SDK_INT, 180_000,
                () -> say("اختر السماح دائماً في رسالة التلفزيون عن تصحيح USB"), bytes -> Base64.encodeToString(bytes, Base64.NO_WRAP));
            Set<String> installed = RescuePlan.packages(adb.run("pm list packages; echo END_OF_LIST").output);
            Set<String> off = RescuePlan.packages(adb.run("pm list packages -d; echo END_OF_LIST").output);
            // R-1444: the TV's own home was removed with a computer: Android puts it back out of its system image, before anything else
            Set<String> image = RescuePlan.packages(adb.run("pm list packages -s -u; echo END_OF_LIST").output);
            String gone = RescuePlan.missing(installed, image, adb.run(RescueHome.HOMES).output);
            if (gone != null) {
                adb.run(RescuePlan.BACK + gone);
                installed = RescuePlan.packages(adb.run("pm list packages; echo END_OF_LIST").output);
                off = RescuePlan.packages(adb.run("pm list packages -d; echo END_OF_LIST").output);
            }
            if (installed == null || off == null) { say("التلفزيون ما قال قائمة تطبيقاته، فما غيّرنا شيئاً. اضغط الزر مرة ثانية."); return; }
            String fromHome = homeLedger();
            boolean fromCopy = LedgerKeep.useCopy(fromHome, LedgerReceiver.read(this));   // the home is gone, did not answer, or answered an empty ledger (a reinstall wiped its data): the copy it sent earlier
            List<String> ledger = RescuePlan.ledger(fromCopy ? LedgerReceiver.read(this) : fromHome);
            String a11y = lastLine(adb.run("settings get secure enabled_accessibility_services").output);
            // R-1526, R-1527: Home goes to the home that was the TV's own and answers; what our setup turned off comes back first, for it may be that one
            for (String c : RescuePlan.first(off, ledger)) adb.run(c);
            String homes = RescuePlan.own(adb.run(RescueHome.HOMES).output, image);
            RescuePlan.Plan p = RescuePlan.plan(installed, off, ledger, a11y, homes);
            for (String c : p.commands) adb.run(c);
            Set<String> after = RescuePlan.packages(adb.run("pm list packages -d; echo END_OF_LIST").output);
            // R-1384: seen on the screen, or nothing that keeps this TV safe is put away
            boolean opened = false, loops = false;
            for (int i = 0; i < 4 && !opened && !p.home.isEmpty(); i++) {
                if (i > 0) adb.run("input keyevent KEYCODE_HOME");
                android.os.SystemClock.sleep(2500);
                if (!RescuePlan.opened(p.home, after, adb.run(RescuePlan.LOOK).output)) continue;
                String pid = adb.run(RescueHome.pid(p.home)).output.trim();
                android.os.SystemClock.sleep(4000);   // R-1461: a home that crashes shows itself for a moment: seen again, or it does not count
                opened = RescuePlan.opened(p.home, after, adb.run(RescuePlan.LOOK).output);
                String then = adb.run(RescueHome.pid(p.home)).output.trim();   // R-1495: in front at both looks, and it ended in between
                loops = opened && (pid.isEmpty() || !pid.equals(then)) && ends(adb, p.home, pid, then);
                if (loops) opened = false;
                if (!pid.equals(then)) opened = false;   // R-1578: once is no loop, and no proof either: the next round looks twice again
            }
            if (!opened && !p.home.isEmpty()) loops |= ends(adb, p.home);   // R-1499: it may be missed on the screen each time
            if (loops) {   // Android starts it again without end, and no other screen comes up: Home goes to this app's own screen, and that home is ended
                RescueHomeReceiver.set(this, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
                for (int i = 0; i < 3 && loops; i++) {
                    for (String c : RescueHome.hold(p.home)) adb.run(c);
                    loops = ends(adb, p.home);
                }
            }
            boolean net = opened || p.home.isEmpty() || net(adb, image);
            StringBuilder said = new StringBuilder(opened ? "تم.\n" : "");
            int back = 0;
            for (String e : p.enabled) if (after == null || !after.contains(e)) back++;
            said.append(p.enabled.isEmpty() ? "ما كان شيء من تطبيقات التلفزيون موقوفاً.\n" : "شغّلنا " + back + " من " + p.enabled.size() + " تطبيقاً كان موقوفاً.\n");
            said.append(p.home.isEmpty() ? "ما عرفنا الشاشة الأصلية: اختر الشاشة الرئيسية من إعدادات التلفزيون ← التطبيقات.\n" : opened ? "زر الرئيسية يفتح الشاشة الأصلية الآن.\n" : RescuePlan.notSeen(net) + "\n");
            if (p.a11yChanged) said.append("أطفأنا إضافات تلفزيونك.\n");
            if (RescuePlan.keepsOurSaver(lastLine(adb.run("settings get secure screensaver_components").output))) said.append(RescuePlan.SAVER_KEPT).append('\n');   // 4.4 (R-471): kept, said
            if (opened) {   // 4.4 (R7): the stock home has Home again, and was seen on the screen: the fallback home steps aside (two homes would ask the person which one)
                RescueHomeReceiver.set(this, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
            }
            if (fromCopy) said.append("(استخدمنا النسخة المحفوظة من قائمة ما أوقفه الإعداد، لأن تطبيق تلفزيونك ما ردّ.)\n");
            if (ledger == null) said.append("(ما ردّ تطبيق تلفزيونك، فشغّلنا ما نعرفه من تطبيقات التلفزيون الأساسية. لو بقي تطبيق موقوفاً شغّله من إعدادات التلفزيون ← التطبيقات.)\n");
            if (RescuePlan.unknownOff(ledger, after) > 0) said.append('(').append(RescuePlan.NO_RECORD).append(")\n");   // #89
            if (p.home.isEmpty() || opened) said.append("اضغط زر الرئيسية في الريموت.");
            say(said.toString());
        } catch (IOException e) {
            String m = e.getMessage() == null ? "" : e.getMessage();
            if (m.startsWith("debugging is off")) say("تصحيح USB مطفأ. فعّله (الإعدادات ← تفضيلات الجهاز ← خيارات المطوّر ← تصحيح USB) ثم اضغط الزر مرة ثانية.");
            else if (m.contains("permission was not accepted")) say("ما قُبلت رسالة السماح بتصحيح USB. اضغط الزر مرة ثانية واختر السماح دائماً.");
            else if (m.contains("TLS")) say("هذا التلفزيون يطلب التصحيح اللاسلكي؛ فعّل تصحيح USB العادي ثم اضغط الزر مرة ثانية.");
            else say("انقطع الاتصال بالتلفزيون. اضغط الزر مرة ثانية.");
        } catch (RuntimeException e) {
            say("ما ضبطت معنا هالمرة، وما غيّرنا شي بعدها. اضغط الزر مرة ثانية.");
        } finally {
            if (adb != null) adb.close();
            working = false;
        }
    }

    /** R-1582: this app's own screen answers Home; it is turned on here where nothing of the TV's own does, and read back */
    private boolean net(AdbClient adb, Set<String> image) throws IOException {
        String homes = adb.run(RescueHome.HOMES).output;
        if (RescueHome.armed(homes)) return true;
        if (RescueHome.stockHomeOn(RescueHome.packages(RescuePlan.own(homes, image)))) return false;
        RescueHomeReceiver.set(this, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
        return RescueHome.armed(adb.run(RescueHome.HOMES).output);
    }

    /** what our setup turned off, asked of the home (our key only); null when the home is gone or did not answer */
    private String homeLedger() {
        try {
            Bundle b = getContentResolver().call(Uri.parse("content://" + sa.urtv.home.ExtrasWords.HOME_AUTHORITY), sa.urtv.home.ExtrasWords.LEDGER, null, null);
            return b == null ? null : b.getString(sa.urtv.home.ExtrasWords.RESULT);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String lastLine(String s) {
        String last = "";
        for (String l : s.replace("\r", "").split("\n")) if (!l.trim().isEmpty()) last = l.trim();
        return last;
    }
}
