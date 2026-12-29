package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.home.tilawah.CannonSound;
import sa.urtv.home.tilawah.NowPlaying;
import sa.urtv.home.tilawah.RamadanDay;

/**
 * 4.5 «رمضان في البيت»: the settings of the iftar's countdown, a page of the screensaver's settings: how long before Maghrib, the cannon, the mosque's taraweeh, and the same before the
 * imsak. The very screen stands beside the rows, small, with this city's times of today; «جرّبها الحين» plays it whole in a quarter of a minute, in any month. Each choice is kept at
 * once by the settings app's own checks (LayoutsActivity.write). With no city chosen there is nothing to set yet: the page says so and opens the city.
 */
public class RamadanActivity extends MiniPage {
    private static final int EDGE = 98, TOP = 220, ROWS_W = 840, ROW_H = 100, GAP = 12, SHOT_W = 800, SHOT_H = 450;
    private static final int SAMPLE_DAY = 12;
    private static final long KEEP_MS = 500;

    private final Handler handler = new Handler(android.os.Looper.getMainLooper());
    private final Runnable keep = this::keep;
    private Bundle waiting = new Bundle();   // chosen and not written yet
    private ConfigSnapshot cfg;
    private RamadanDay day;
    private int lead, suhoor;
    private boolean cannon, sounds;
    private String taraweeh;
    private IftarScreen shot, full;
    private TextView note;
    private CannonSound boom;

    @Override boolean onPhoto() { return true; }   // 4.5: the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        head(S.t("رمضان في البيت"), S.t("آخر الدقائق قبل المغرب في رمضان، عدّ كبير على شاشتك"));
        cfg = ConfigSnapshot.known();
        if (cfg == null) cfg = ConfigSnapshot.ui(this);
        cfg = cfg.own();
        day = cfg.cityChosen ? RamadanDay.of(this, cfg.fragment, cfg.placeFragment(), cfg.placeTicket()) : null;
        final int top = TOP + lower();
        if (day == null) { noCity(top); return; }
        lead = IftarPlan.lead(cfg.fragment);
        suhoor = IftarPlan.suhoor(cfg.fragment);
        cannon = IftarPlan.cannonOn(cfg.fragment);
        taraweeh = IftarPlan.taraweeh(cfg.fragment);
        sounds = RamadanDay.maghribSounds(this);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        root.addView(col, at(ROWS_W, -2, Dir.start(), EDGE, top));
        Row first = new Row(32, ROW_H);
        choice(first, ROWS_W, S.t("العدّ قبل المغرب"), () -> words(IftarPlan.LEADS), () -> String.valueOf(lead), v -> { lead = Integer.parseInt(v); put("iftar", v); }, this::before);
        col.addView(first, row(ROW_H, GAP));
        final Row boomRow = new Row(32, ROW_H);
        boomRow.label.setText(S.t("مدفع الإفطار"));
        boomRow.on(cannon);
        boomRow.setOnClickListener(v -> { cannon = !cannon; boomRow.on(cannon); put("cannon", cannon ? "on" : "off"); });
        col.addView(boomRow, row(ROW_H, GAP));
        Row prayer = new Row(32, ROW_H);
        choice(prayer, ROWS_W, S.t("التراويح"), this::times, () -> taraweeh, v -> { taraweeh = v; put("taraweeh", v.isEmpty() ? "isha" : v); }, v -> v.isEmpty() ? S.t("بعد العشاء") : clock(v));
        col.addView(prayer, row(ROW_H, GAP));
        Row night = new Row(32, ROW_H);
        choice(night, ROWS_W, S.t("العدّ قبل الإمساك"), () -> words(IftarPlan.SUHOORS), () -> String.valueOf(suhoor), v -> { suhoor = Integer.parseInt(v); put("suhoor", v); }, this::before);
        col.addView(night, row(ROW_H, GAP + 18));
        col.addView(button(S.t("شوفها الحين"), this::play), row(ROW_H, 0));

        small(top);
        note = text("", 28, regular, look.sub);
        note.setLineSpacing(px(8), 1f);
        note.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        note.setPadding(px(32), px(24), px(32), px(26));
        root.addView(note, at(SHOT_W, -2, Dir.end(), TITLE_EDGE, top + SHOT_H + 24));
        draw();
        first.requestFocus();
    }

    /** the screen itself beside the rows, small */
    private void small(int top) {
        shot = new IftarScreen(this, px(SHOT_W), px(SHOT_H), Wide.font(this, "ThmanyahDisplay-Bold"), medium, regular);
        shot.load(io);
        shot.view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        shot.view.setClickable(false);
        shot.view.setClipToOutline(true);
        shot.view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(26)); }
        });
        FrameLayout back = new FrameLayout(this);   // when it is off its picture is faint: over this ground, not over the page's photo
        back.setBackground(GlassPaint.fill(this, 0xFF10131C, 13, 0));
        back.addView(shot.view, new FrameLayout.LayoutParams(-1, -1));
        root.addView(back, at(SHOT_W, SHOT_H, Dir.end(), TITLE_EDGE, top));
    }

    /** nothing is guessed: without the city there is no Maghrib to count to */
    private void noCity(int top) {
        TextView t = text(S.t("اختر مدينتك أول، عشان نعرف وقت المغرب عندك"), 34, regular, look.text);
        t.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        t.setPadding(px(32), px(24), px(32), px(26));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        root.addView(col, at(ROWS_W, -2, Dir.start(), EDGE, top));
        col.addView(t, new LinearLayout.LayoutParams(-1, -2));
        Row r = button(S.t("اختر مدينتك"), () -> {
            Intent i = new Intent(Intent.ACTION_MAIN).setClassName(SAVER, SAVER + ".SettingsActivity").putExtra("pickCity", true);
            if (getPackageManager().resolveActivity(i, 0) == null) i = new Intent(this, InstallSaverActivity.class);
            final Intent go = i;
            Parental.guard(this, Parental.adhanFirst(this), S.t("الإعدادات"), ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null), () -> { startActivity(go); finish(); }, () -> { });   // a page of our settings: asked where they are
        });
        LinearLayout.LayoutParams rp = row(ROW_H, 0);
        rp.topMargin = px(24);
        col.addView(r, rp);
        r.requestFocus();
        small(top);
        shot.show(IftarPlan.LAST, IftarText.label(IftarPlan.LAST), "", new String[][] {{"", ""}, {"", ""}, {"", ""}});   // its last seconds: no time of day is in them
        shot.left(27);
    }
    private static final String SAVER = "sa.urtv.screensaver";

    private Row button(String words, final Runnable go) {
        Row r = new Row(32, ROW_H);
        r.bare(words);
        r.setOnClickListener(v -> go.run());
        return r;
    }

    private static String[] words(int[] n) {
        String[] out = new String[n.length];
        for (int i = 0; i < n.length; i++) out[i] = String.valueOf(n[i]);
        return out;
    }

    private String before(String minutes) {
        int n = Integer.parseInt(minutes);
        return n == 0 ? S.t("متوقف") : n <= 10 ? S.t("آخر %s دقائق", Digits.of(minutes)) : S.t("آخر %s دقيقة", Digits.of(minutes));
    }

    /** «بعد العشاء», then the clock in steps of five minutes for the two hours after today's Isha; a time kept before stays among them */
    private String[] times() {
        List<String> l = new ArrayList<>();
        l.add("");
        if (!taraweeh.isEmpty()) l.add(taraweeh);
        int isha = Integer.parseInt(day.ishaClock.substring(0, 2)) * 60 + Integer.parseInt(day.ishaClock.substring(3, 5));
        for (int m = (isha + 9) / 5 * 5, i = 0; i < 24; i++, m += 5) {
            String v = String.format(java.util.Locale.US, "%02d:%02d", m / 60 % 24, m % 60);
            if (!l.contains(v)) l.add(v);
        }
        java.util.Collections.sort(l);   // "" stays first
        return l.toArray(new String[0]);
    }

    private String clock(String hhmm) { return ClockText.time(hhmm, cfg.clock24(), Digits.latin()); }

    // ---------------------------------------------------------------- the screen, small and whole

    private void dress(IftarScreen s, int phase) {
        boolean now = day.month == IftarPlan.RAMADAN;
        String[] zone = cfg.cityZone(), air = Greeting.now(this, cfg);
        String city = zone == null ? "" : S.tv(zone[0]);
        s.top(IftarText.date(now ? day.day : SAMPLE_DAY, day.month > IftarPlan.RAMADAN ? day.year + 1 : day.year, Digits.latin()), air == null ? city : GreetingText.isolate(city) + S.sep() + air[0]);
        s.show(phase, IftarText.label(phase), IftarText.line(phase, day.fajrClock, day.maghribClock, cfg.clock24(), Digits.latin()),
                IftarText.boxes(phase, phase == IftarPlan.SUHOOR ? day.fajrClock : day.nextFajrClock, day.maghribClock, day.ishaClock, taraweeh, now ? day.day : SAMPLE_DAY, now && IftarPlan.lastEvening(day.tomorrowsMonth), KhatmaCall.next(cfg.fragment), cfg.clock24(), Digits.latin()));
    }

    private void draw() {
        boolean only = lead == 0 && suhoor > 0;   // only the one before the imsak
        dress(shot, only ? IftarPlan.SUHOOR : IftarPlan.IFTAR);
        shot.left((only ? suhoor : lead == 0 ? IftarPlan.LEADS[3] : lead) * 60 - 1);
        shot.view.setAlpha(lead == 0 && suhoor == 0 ? 0.35f : 1f);
        note.setText(cannon && !sounds ? S.t("ما راح تسمع المدفع، لأن أذان المغرب عندك بدون صوت") : lead == 0 && suhoor == 0 ? S.t("ما يطلع شي على شاشتك قبل المغرب")
                : S.t("يطلع وحده على شاشتك وشاشة التوقف، وفوق تطبيق ثاني ما يطلع"));
    }

    /** the whole of it in a quarter of a minute: a few seconds as they come, the last ten, the cannon if it is on, the calm line */
    private void play() {
        if (full != null) return;
        full = new IftarScreen(this, getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels, Wide.font(this, "ThmanyahDisplay-Bold"), medium, regular);
        full.load(io);
        root.addView(full.view, new FrameLayout.LayoutParams(-1, -1));
        step(0);
    }

    private void step(final int second) {
        if (full == null) return;
        if (second == 0) dress(full, IftarPlan.IFTAR);
        if (second < 4) full.left((lead == 0 ? IftarPlan.LEADS[3] : lead) * 60 - second);
        if (second == 4) dress(full, IftarPlan.LAST);
        if (second >= 4 && second < 14) full.left(14 - second);
        if (second == 14) { if (cannon) boom(); dress(full, IftarPlan.AFTER); }
        if (second == 19) { stopPlay(); return; }
        handler.postDelayed(() -> step(second + 1), 1000);
    }

    private boolean stopPlay() {
        if (full == null) return false;
        handler.removeCallbacksAndMessages(null);
        if (!waiting.isEmpty()) handler.postDelayed(keep, KEEP_MS);
        root.removeView(full.view);
        full.close();
        full = null;
        quiet();
        return true;
    }

    /** heard here at the TV's own volume; never over an adhan */
    private void boom() {
        quiet();
        if (NowPlaying.adhanLive()) return;
        try { boom = new CannonSound(this); boom.start(); } catch (Exception e) { quiet(); }   // no player: the picture alone
    }

    private void quiet() {
        if (boom != null) try { boom.stop(); } catch (RuntimeException ignored) { }
        boom = null;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (full != null) {   // any key ends the show; the volume stays Android's
            int k = e.getKeyCode();
            if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) return super.dispatchKeyEvent(e);
            if (e.getAction() == KeyEvent.ACTION_UP && started) { started = false; stopPlay(); }
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) started = true;
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private boolean started;   // the press that ends the show began in it (not the OK that opened it)

    // ---------------------------------------------------------------- kept at once

    private void put(String key, String value) {
        waiting.putString(key, "0".equals(value) ? "off" : value);
        draw();
        handler.removeCallbacks(keep);
        handler.postDelayed(keep, KEEP_MS);   // a held arrow writes once
    }

    private void keep() {
        handler.removeCallbacks(keep);
        if (waiting.isEmpty() || io.isShutdown()) return;
        final Bundle e = waiting;
        waiting = new Bundle();
        final Context app = getApplicationContext();
        io.execute(() -> {
            final boolean ok = LayoutsActivity.write(app, e);
            ConfigSnapshot.expire();
            if (!ok) handler.post(() -> Toast.makeText(app, S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), Toast.LENGTH_LONG).show());
        });
    }

    @Override protected void onPause() { super.onPause(); keep(); stopPlay(); }

    @Override protected void onDestroy() {
        if (shot != null) shot.close();
        quiet();
        super.onDestroy();
    }
}
