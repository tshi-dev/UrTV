package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

import sa.urtv.home.tilawah.AsleepAdhan;

/**
 * «البيت نايم» (the approved picture, 6-asleep): how long, in one press, and the page goes: the home is a step darker with a small moon on it. Opened again while it is on it says until
 * when, and «صحّيناه» ends it. It promises only what is ours: no sound of UrTV; the adhan is said as it will be, and the first time the family is asked about it, once.
 */
public class AsleepActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int EDGE = 110, FOOT = 78, GAP = 22, TALL = 140, MOON = 760, FILL = 0xD0282C34;
    private static final String PHOTO = "asleep/kafd-night.webp";
    // MOON: as wide as a name in the middle may be before it reaches the moon of the photo (1362)
    /** the boxes wait for Fajr's time this long, then stand without it: they never move after that */
    private static final long WAIT_MS = 1500;

    private WatchChip.Ui ui;
    private ImageView photo;
    private TextView line;
    private boolean drawn, heard;
    private long fajr;
    private Ask ask;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new WatchChip.Ui(this, WatchOver.display(this), medium, regular);
        root.setBackgroundColor(0xFF07080C);
        root.setLayoutDirection(Dir.layout());
        photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View veil = new View(this);
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x7303040A, 0x5903040A, 0xCC03040A}));
        root.addView(veil, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = ui.text(S.tv(AsleepWords.NAME), 180, ui.display, WatchChip.WHITE);
        title.setIncludeFontPadding(false);
        ui.fit(title, px(1600));
        words.addView(title, new LinearLayout.LayoutParams(-2, -2));
        line = ui.text("", 46, regular, 0xD9FFFDF6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = px(16);
        words.addView(line, lp);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        wp.topMargin = px(title.getPaint().measureText(title.getText().toString()) > px(MOON) ? 110 : 300);   // a long name stands over the moon, not on it
        root.addView(words, wp);

        heard = AsleepAdhan.heard(this);
        final Context app = getApplicationContext();
        io.execute(() -> {
            long at = 0;
            try {
                if (ConfigSnapshot.read(app).cityChosen && !PartsHome.off(app, "prayer")) at = AsleepAdhan.nextFajr(app);
            } catch (RuntimeException ignored) { }   // no times: the page without that box
            final long got = at;
            runOnUiThread(() -> draw(got));
        });
        root.postDelayed(() -> draw(0), WAIT_MS);
        load();
    }

    private void draw(long nextFajr) {
        if (drawn || isDestroyed() || isFinishing()) return;
        drawn = true;
        long now = System.currentTimeMillis(), toFajr = AsleepRule.untilFajr(nextFajr, now);
        fajr = toFajr > 0 ? nextFajr : 0;
        boolean on = Asleep.on(this);
        long until = Asleep.until(this);
        String first = on ? AsleepWords.until(WatchWords.clock(until), fajr > 0 && Math.abs(until - fajr) < 2 * AsleepRule.MIN) : S.t("ما يطلع منا أي صوت، وشاشتنا أهدى للعين");
        line.setText(first);
        ui.fit(line, px(1700));
        LinearLayout words = (LinearLayout) line.getParent();
        TextView more = ui.text(heard ? S.t("الأذان: %s. وصوت تطبيقاتك الثانية ما يتغيّر", AsleepWords.adhan(this, Asleep.adhanMode(this))) : S.t("وصوت تطبيقاتك الثانية ما يتغيّر"), 32, regular, 0xC7FFFDF6);
        ui.fit(more, px(1700));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.topMargin = px(10);
        words.addView(more, mp);

        int n = 2 + (fajr > 0 ? 1 : 0) + (on ? 1 : 0), w = (getResources().getDisplayMetrics().widthPixels - 2 * px(EDGE) - (n - 1) * px(GAP)) / n;
        WatchChip[] row = new WatchChip[n];
        int i = 0;
        row[i++] = chip(w, WatchWords.hour(), null, () -> choose(AsleepRule.HOUR, false));
        row[i++] = chip(w, WatchWords.hours(2), null, () -> choose(2 * AsleepRule.HOUR, false));
        if (fajr > 0) row[i++] = chip(w, S.t("إلى الفجر"), WatchWords.clock(fajr), () -> choose(AsleepRule.untilFajr(fajr, System.currentTimeMillis()), true));
        if (on) row[i] = chip(w, S.t("صحّيناه"), null, this::wake);
        LinearLayout foot = new LinearLayout(this);
        foot.setLayoutDirection(Dir.layout());
        for (int k = 0; k < n; k++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, px(TALL + 110 * (ui.big - 1)));
            if (k > 0) p.setMarginStart(px(GAP));
            foot.addView(row[k], p);
        }
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        fp.bottomMargin = px(FOOT);
        root.addView(foot, fp);
        WatchChip.row(null, null, row);
        WatchChip.focus(row[on ? n - 1 : fajr > 0 ? 2 : 0]);
    }

    private WatchChip chip(int w, String name, String small, final Runnable press) {
        WatchChip k = new WatchChip(this, ui, w, name, small, 44, 28, FILL, 0);
        k.setOnClickListener(v -> press.run());
        return k;
    }

    private void choose(long length, boolean toFajr) {
        if (length <= 0) { recreate(); return; }   // Fajr is too near now, the page stood open: the same page without that box
        Asleep.set(this, length, toFajr);
        if (heard && !Asleep.asked(this) && mayAsk()) question(toFajr); else done(toFajr);
    }

    /** the adhan is the family's: never a guest's question, nor one of a child's TV or of a TV whose adhan is behind the PIN (it stays as it is, and may be asked another day) */
    private boolean mayAsk() { return AsleepNow.family(this) && !Parental.needsPin(this, ParentalPolicy.LISTEN); }

    private void question(final boolean toFajr) {
        Asleep.asked(this, AsleepRule.ASIS);   // seen is answered: Back, Home or a power cut now leave it as it is
        boolean fixed = AsleepWords.fixed(this);
        ask = new Ask(this, R.drawable.ic_asleep, S.t("الأذان وهم نايمين؟"),
                (fixed ? S.t("القصير أول التكبير بس.") : S.t("الهادي أول التكبير بس، بصوت واطي.")) + " " + S.t("البطاقة تكتب وقت الصلاة بدون صوت.") + " " + S.t("وتقدر تغيّره من إعدادات الأذان."));
        for (final int m : new int[] {AsleepRule.SOFT, AsleepRule.CARD, AsleepRule.ASIS})
            ask.answer(AsleepWords.adhan(this, m), () -> { Asleep.asked(this, m); return true; });
        ask.safe().show().setOnDismissListener(d -> { if (!isDestroyed() && !isFinishing()) done(toFajr); });
    }

    private void done(boolean toFajr) {
        String until = WatchWords.clock(Asleep.until(this));
        Say.make(this, toFajr ? S.t("البيت نايم إلى الفجر، %s", until) : S.t("البيت نايم إلى الساعة %s", until), android.widget.Toast.LENGTH_LONG).show();
        finish();
    }

    private void wake() {
        Asleep.set(this, 0, false);
        Say.make(this, S.t("صحي البيت، ورجعت شاشتك مثل ما كانت"), android.widget.Toast.LENGTH_LONG).show();
        finish();
    }

    private void load() {
        final Context app = getApplicationContext();
        io.execute(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            if (Ram.tight(app) || ui.screenH <= 720) o.inSampleSize = 2;
            if (Ram.tight(app)) o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = null;
            try (InputStream in = app.getAssets().open(PHOTO)) { b = BitmapFactory.decodeStream(in, null, o); }
            catch (IOException | RuntimeException | OutOfMemoryError ignored) { }   // the dark page then
            final Bitmap got = b;
            runOnUiThread(() -> { if (!isDestroyed() && got != null) photo.setImageBitmap(got); });
        });
    }

    @Override protected void onDestroy() {
        if (ask != null) { ask.dialog.setOnDismissListener(null); if (ask.dialog.isShowing()) ask.dialog.dismiss(); }
        photo.setImageDrawable(null);
        super.onDestroy();
    }
}
