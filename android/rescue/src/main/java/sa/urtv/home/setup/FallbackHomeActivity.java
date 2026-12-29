package sa.urtv.home.setup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 4.4 (R7): the fallback home of «إنقاذ تلفزيونك» (RescueHome, the alias that opens this screen). The TV shows it when UrTV is gone and the stock home is off: three ways
 * out, and nothing else. «رجّع واجهة المصنع» opens the rescue's own screen (it turns the stock home back on over the TV's adb); «افتح الإعدادات» opens the TV's settings,
 * where the stock home is turned on by hand (the way is written here); and the TV's apps, so the TV can be used meanwhile. When a stock home answers Home again, it
 * is opened, and only once it was seen to stand (R-1462, StepAside) the alias turns itself off. R-735: UrTV opens it too while it is there but not working and the TV's own home is off (HomeDoor.fallback): then it says so, calmly.
 */
public class FallbackHomeActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(sa.urtv.home.ScreenFit.box(b)); }   // a TV that says twice its density

    private LinearLayout col;
    private boolean withUrtv, shut;   // shut: the TV's own home is on and did not open
    private StepAside aside;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable stood = () -> { if (aside.stands(now()) && stock() != null) gone(); };

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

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

    private TextView button(String s, View.OnClickListener click) {
        TextView b = text(s, 17, T.text, true);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        RescueActivity.themed(b);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(44));
        p.topMargin = dp(12);
        b.setLayoutParams(p);
        return b;
    }

    private static LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = top;
        return p;
    }

    private static final sa.urtv.home.Theme.Colors T = RescueActivity.T;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        GradientDrawable face = new GradientDrawable();
        face.setColor(T.box);   // the theme family (docs/design/THEME.md): the soft dark, as every app by default; the rescue has no switch of its own
        face.setCornerRadius(dp(sa.urtv.home.Theme.RADIUS_BOX_DP));
        sa.urtv.home.Box page = sa.urtv.home.Box.make(this, face, T.text, T.sub, sa.urtv.home.OurFace.of(this, sa.urtv.home.OurFace.TITLE), View.LAYOUT_DIRECTION_RTL);
        page.page.setBackgroundColor(T.page);
        page.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sa.urtv.home.Compact.HERO_SP);
        final Intent ours = ours();
        withUrtv = ours != null;
        aside = new StepAside(getSharedPreferences("step-aside", MODE_PRIVATE).getString("s", ""), Settings.Global.getInt(getContentResolver(), "boot_count", -1), now());
        shut = aside.shut(stock() != null);
        page.title.setText(ours != null ? "هذي تطبيقاتك لين يرجع UrTV" : "تلفزيونك بدون شاشة رئيسية");
        col = page.content;
        col.addView(text(shut ? "الشاشة الأصلية لتلفزيونك شغّالة، بس جرّبنا نفتحها وما ثبتت. خلّينا هذي الشاشة احتياطاً، عشان ما يبقى تلفزيونك بدون شاشة رئيسية."
            : ours != null ? "افتح تطبيقاتك من هنا مثل دايم. وإذا تبي الشاشة الأصلية لتلفزيونك، اضغط رجّع واجهة المصنع."
            : "الشاشة الرئيسية الأصلية لتلفزيونك موقوفة، وUrTV ما عاد موجوداً. هذي الشاشة الاحتياطية من إنقاذ تلفزيونك حتى ترجّعها.", 17, T.text, false));
        TextView first = button("رجّع واجهة المصنع", v -> open(new Intent(this, RescueActivity.class)));
        LinearLayout side = SideCol.fresh(page);   // the ways out beside the words, first; the TV's apps under them
        side.addView(first);
        if (shut) side.addView(button("افتح الشاشة الأصلية", v -> openStock(true)));
        side.addView(button("افتح الإعدادات", v -> open(new Intent(Settings.ACTION_SETTINGS))));
        if (!shut) col.addView(text("بدون كمبيوتر: الإعدادات ← التطبيقات ← كل التطبيقات (أو إظهار تطبيقات النظام) ← الشاشة الرئيسية الأصلية (Google TV أو Android TV Home أو شاشة الشركة) ← تفعيل، ثم اضغط زر الرئيسية.", 14, T.sub, false), lp(dp(16)));
        if (ours != null) side.addView(button("افتح UrTV", v -> open(ours)));
        List<Intent> apps = apps();
        if (!apps.isEmpty()) {
            TextView h = text("تطبيقات التلفزيون", 17, T.text, true);
            side.addView(h, lp(dp(16)));
            for (Intent i : apps) side.addView(button(i.getStringExtra(LABEL), v -> open(i)));
        }
        setContentView(page.page);
        page.focusFirst(first);
    }

    @Override protected void onResume() {
        super.onResume();
        if (withUrtv != (ours() != null)) { recreate(); return; }   // UrTV was removed, or came back, while this page stayed: other words
        main.removeCallbacks(stood);
        // a stock home answers Home again (turned on by hand, or by «رجّع واجهة المصنع»): opened, and this screen steps aside for good only when it stood (R-1462)
        StepAside.Do what = aside.front(stock() != null, now());
        keep();
        if (what == StepAside.Do.GONE) { if (gone()) openHome(); return; }
        if (what == StepAside.Do.OPEN && openStock(false)) return;
        if (shut != aside.shut(stock() != null)) recreate();   // other words
    }

    @Override protected void onStop() {
        super.onStop();
        android.os.PowerManager p = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        aside.covered(p != null && p.isInteractive(), now());
        keep();
        main.removeCallbacks(stood);
        main.postDelayed(stood, StepAside.STAYS_MS + 500);   // a process that Android puts to sleep meanwhile asks the same when this screen comes back
    }

    @Override protected void onDestroy() { main.removeCallbacks(stood); super.onDestroy(); }

    private static long now() { return android.os.SystemClock.elapsedRealtime(); }
    private void keep() { getSharedPreferences("step-aside", MODE_PRIVATE).edit().putString("s", aside.text(now())).apply(); }

    /** the TV's own home that is on, null for none */
    private String stock() { return RescueHome.stockHome(homePackages()); }

    /** the TV's own home by its name, whoever holds Home; false: it could not even be started */
    private boolean openStock(boolean person) {
        String pkg = stock();
        if (pkg == null) return false;
        aside.opened(person);
        keep();
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (RuntimeException e) { aside.other(); keep(); return false; }
    }

    private void openHome() {
        try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    /** the TV's own home stood: this fallback is off, until a setup turns it on again; false: Android did not take it, it stays until the next time */
    private boolean gone() {
        try {
            getPackageManager().setComponentEnabledSetting(new ComponentName(this, RescueHome.ALIAS_CLASS), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        } catch (RuntimeException e) { return false; }
        finish();
        return true;
    }

    @Override public void onBackPressed() { }   // a home: Back goes nowhere

    private void open(Intent i) {
        aside.other();
        keep();
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    private List<String> homePackages() {
        List<String> out = new ArrayList<>();
        for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            if (r.activityInfo != null) out.add(r.activityInfo.packageName);
        return out;
    }

    /** the home itself by its tile: its plain LAUNCHER entry is the setup, and the setup is in the tiles too. null: UrTV is not on this TV */
    private Intent ours() {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(HOME);
        if (i == null || i.getComponent() == null) return pm.getLaunchIntentForPackage(HOME);
        return i.getComponent().getClassName().startsWith(HOME + ".setup.") ? new Intent(i).setClassName(HOME, HOME + ".HomeTile") : i;
    }

    private static final String HOME = "sa.urtv.home", LABEL = "sa.urtv.rescue.LABEL";

    /** the TV's apps (Android TV's row, then the plain launcher's), by name; never this app */
    private List<Intent> apps() {
        PackageManager pm = getPackageManager();
        Set<String> seen = new TreeSet<>();
        List<Intent> out = new ArrayList<>();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                String pkg = r.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat).setClassName(pkg, r.activityInfo.name);
                i.putExtra(LABEL, String.valueOf(r.loadLabel(pm)));
                out.add(i);
            }
        }
        java.util.Collections.sort(out, (a, c) -> a.getStringExtra(LABEL).compareToIgnoreCase(c.getStringExtra(LABEL)));   // (List.sort is Android 7)
        return out;
    }
}
