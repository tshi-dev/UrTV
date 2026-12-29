package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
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
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 4.4 «الجديد في ٤.٤» (WhatsNewRule): what changed for the person in this version, grouped «جديد», «تحسّن», «انصلح», from the APK's own file. Opened
 * from the screensaver's settings («حول والتحديث» ← «الجديد في التحديث», behind OPEN_PHONE, our signature) and from the home's one-time offer after an
 * update. Read only: nothing to lock. ▲ ▼ scroll it, Back closes it. The file is read on a thread of its own.
 * With pictures (27 Dec 2026): the page opens as WhatsNewPage where this version has its tiles (WhatsNewTiles), and this list is its last tile's ({@link #LIST}).
 */
public class WhatsNewActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private int GOLD, TEXT;
    /** the lines themselves, not the pictures: the last tile's */
    static final String LIST = "list";

    private Box box;
    private FrameLayout page;       // the ground the pictures come on, the same before the file is read
    private WhatsNewPage pictures;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        box = Wide.box(this);   // the home's look, light or dark, on this page; ▲ ▼ scroll its words: nothing in it is to be pressed
        GlassStyle.Look look = GlassSource.look(this);
        GOLD = look.accent; TEXT = look.text;
        box.box.setVisibility(android.view.View.INVISIBLE);   // until the file is read
        if (getIntent().getBooleanExtra(LIST, false)) setContentView(box.page);
        else { page = WhatsNewPage.ground(this); setContentView(page); }
        final Context app = getApplicationContext();
        final boolean english = S.en();
        new Thread(() -> {
            WhatsNewRule.Page p = page(app, english);
            List<String[]> tiles = page == null || p == null || !WhatsNewTiles.VERSION.equals(p.version) ? null : tiles(app);
            main.post(() -> { if (!isDestroyed()) { if (tiles != null && tiles.size() > 1) pictures(p, tiles); else show(p); } });
        }, "whatsnew-page").start();
    }

    private void show(WhatsNewRule.Page p) {
        if (p == null) { finish(); return; }   // no page for this version: nothing to show (never an empty screen)
        if (page != null) setContentView(box.page);   // no tile but the last one on this TV
        seen(this, p.version);
        box.box.setVisibility(android.view.View.VISIBLE);
        box.title.setText(WhatsNewRule.title(S.tv(WhatsNewRule.NEW_IN), p.version, Digits.latin()));
        // what is new in the first column, what got better or was fixed beside it (24 Dec 2026)
        LinearLayout both = new LinearLayout(this), first = Wide.column(this), second = Wide.column(this);
        both.setBaselineAligned(false);
        both.addView(first, new LinearLayout.LayoutParams(0, -2, 1f));
        box.content.addView(both);
        String group = null;
        LinearLayout col = first;
        for (String[] l : p.lines) {
            if (!l[0].equals(group)) {
                if (group != null && col == first) {
                    col = second;
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f);
                    sp.setMarginStart(dp(32));
                    both.addView(second, sp);
                }
                group = l[0];
                LinearLayout.LayoutParams gp = row(dp(8));
                gp.topMargin = dp(col.getChildCount() == 0 ? 0 : 18);
                col.addView(text(S.tv(group), 20, "Medium", GOLD), gp);
            }
            TextView line = text("•  " + Digits.of(l[1]), 17, "Regular", TEXT);   // a line wraps; it never shrinks or cuts (font scale 1.3)
            col.addView(line, row(dp(10)));
        }
        box.scroll.requestFocus();
    }

    private void pictures(WhatsNewRule.Page p, List<String[]> tiles) {
        pictures = new WhatsNewPage(this, page, p, tiles, this::open);
        pictures.show();
        seen(this, p.version);
    }

    /** the tiles this TV has: what is switched off, hidden, or locked by the parents has none (read on a thread) */
    private static List<String[]> tiles(Context c) {
        ParentalPolicy.State s = Parental.state(c);
        ConfigSnapshot k = ConfigSnapshot.read(c);
        boolean saver;
        try { c.getPackageManager().getPackageInfo(MainActivity.SAVER_PKG, 0); saver = true; } catch (android.content.pm.PackageManager.NameNotFoundException e) { saver = false; }
        return WhatsNewTiles.shown(s.kids, s.pinSet, saver, id -> k.partOff(id) || k.pillHidden(id),
                path -> ParentalPolicy.needsPin(s, new ParentalPolicy.Session(), ParentalPolicy.targets(path, null)));
    }

    /** the page is on the screen: this version's is never opened by itself again, and the bar does not ask about it */
    private static void seen(Context c, String version) {
        MainActivity.whatsNewSeen();
        c.getSharedPreferences(MainActivity.NUDGE_PREFS, MODE_PRIVATE).edit().putInt(WhatsNewRule.KEY, BuildConfig.VERSION_CODE).putString(WhatsNewTiles.OPENED, version).apply();
    }

    /** OK on a tile: the thing itself, behind the same lock as every way to it; Back from it is this page again («مركز التحكم» is the home's own, so the page goes) */
    private void open(String key) {
        final String saver = MainActivity.SAVER_PKG;
        final int fresh = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK;
        switch (key) {
            case WhatsNewTiles.LOOKS: case WhatsNewTiles.SPORT:   // «أشكال جاهزة», on «الملعب» for the football home
                go(ParentalPolicy.OUR_SETTINGS, S.n("الإعدادات"), new Intent().setClassName(saver, saver + ".SettingsActivity").putExtra("screen", "look").putExtra("hubAt", "look")
                        .putExtra("want", "أشكال جاهزة").putExtra("looksAt", WhatsNewTiles.SPORT.equals(key) ? "sport" : "").addFlags(fresh));
                break;
            case WhatsNewTiles.GAMES: go(ParentalPolicy.HOME_GAMES, S.n("الألعاب"), new Intent().setClassName(saver, saver + ".YourTvHubActivity").putExtra("open", "games").addFlags(fresh)); break;
            case WhatsNewTiles.STOCKS: go(ParentalPolicy.WIDGET_MATCHES, S.n("الأسواق"), new Intent(this, MarketsActivity.class)); break;
            case WhatsNewTiles.SIMPLE: go(ParentalPolicy.OUR_SETTINGS, S.n("الوضع البسيط"), new Intent(this, CleanActivity.class)); break;
            case WhatsNewTiles.CENTER:   // the home asks for its lock
                startActivity(new Intent(this, MainActivity.class).putExtra("open", "center").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
                break;
            default: startActivity(new Intent(this, WhatsNewActivity.class).putExtra(LIST, true)); break;
        }
    }

    private void go(int path, String name, Intent i) {
        Parental.guard(this, Parental.adhanFirst(this), name, ParentalPolicy.targets(path, null), () -> {
            try { startActivity(i); } catch (RuntimeException e) { Say.make(this, S.t("حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), android.widget.Toast.LENGTH_LONG).show(); }
        }, () -> { });
    }

    @Override protected void onStart() { super.onStart(); if (pictures != null) pictures.start(); }
    @Override protected void onStop() { super.onStop(); if (pictures != null) pictures.stop(); }
    @Override protected void onDestroy() { super.onDestroy(); if (pictures != null) pictures.close(); }

    /** the page of this version (its own file, else its x.y one), in the TV's language; null for none */
    static WhatsNewRule.Page page(Context c, boolean english) {
        for (String f : WhatsNewRule.files(BuildConfig.MARKETING)) {
            String text = asset(c, f);
            if (text != null) return WhatsNewRule.parse(text, english);
        }
        return null;
    }

    private static String asset(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 64 * 1024) return null; }
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        t.setLineSpacing(0, 1.15f);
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
}
