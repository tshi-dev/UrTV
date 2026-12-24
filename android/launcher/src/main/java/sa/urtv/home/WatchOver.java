package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

/**
 * The moon's page (the approved pictures, 24 Dec 2026), over the home itself and never a screen of its own: the moon goes down its arc as the children's time goes, and when it is on
 * the ground the time is over. Soft on purpose: no lock, no red, no sound. The photo is one of the night ones the app already carries, and the moon is drawn once a minute at most.
 */
final class WatchOver {
    interface Host {
        /** the white button: off with the TV, or on with the film */
        void first();
        /** a parent gives more: the PIN, then the sheet */
        void more();
        void home();
    }

    private static final String PHOTO = "night/seX13AzLqls.jpg";
    private static final int BUTTON = 520, BUTTON_THREE = 460, GAP = 28, TALL = 160, FOOT = 78, WORDS = 1180 /* between the two ends of the arc */, UNDER = 890 /* under it, where the title of the end stands: English is long */, GLASS = 0x7A121316, GLASS_LINE = 0x1FFFFFFF;

    final FrameLayout view;
    private final Context c;
    private final Host host;
    private final boolean over;
    private final WatchChip.Ui ui;
    private final Arc arc;
    private final ImageView photo;
    private final TextView head, big, line;
    private final WatchChip[] row;
    private boolean closed;

    /** {@code over}: the time is over, else it is on its way down; {@code turnsOff}: the TV can really be turned off from here */
    WatchOver(Context c, final Host host, WatchChip.Ui ui, boolean over, boolean turnsOff) {
        this.c = c;
        this.host = host;
        this.over = over;
        this.ui = ui;
        view = new FrameLayout(c);
        view.setLayoutDirection(Dir.layout());
        view.setBackgroundColor(0xFF0B0C10);   // never see-through: the home is under it
        view.setClickable(true);
        view.setFocusable(false);
        photo = new ImageView(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View veil = new View(c);
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x99060812, 0x6B060812, 0xC7060812}));
        view.addView(veil, new FrameLayout.LayoutParams(-1, -1));
        arc = new Arc(c, over);
        view.addView(arc, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_HORIZONTAL);
        head = ui.text(over ? "" : S.t("باقي لكم"), 46, ui.medium, WatchChip.GOLD);
        if (!over) words.addView(head, new LinearLayout.LayoutParams(-2, -2));
        big = ui.text(over ? S.t("القمر نام") : "", 170, ui.display, WatchChip.WHITE);
        big.setIncludeFontPadding(false);
        ui.fit(big, ui.px(WORDS));
        float wide = big.getPaint().measureText(big.getText().toString());
        if (over && wide > ui.px(UNDER)) {
            big.setTextSize(TypedValue.COMPLEX_UNIT_PX, big.getTextSize() * ui.px(UNDER) / wide);
            big.setPadding(0, ui.px(36), 0, 0);
        }
        big.setShadowLayer(ui.px(30), 0, ui.px(4), 0x80000000);
        words.addView(big, new LinearLayout.LayoutParams(-2, -2));
        line = ui.text(over ? S.t("خلص وقتنا اليوم، نشوفكم بكرة") : S.t("إذا وصل القمر للأرض نوقف ونكمل بكرة"), 46, ui.regular, 0xCCFFFDF6);
        line.setShadowLayer(ui.px(16), 0, ui.px(2), 0x99000000);
        ui.fit(line, ui.px(over ? 1120 : 1500));   // and the moon rests at the end of this line
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = ui.px(over ? 6 : 10);
        words.addView(line, lp);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        wp.topMargin = ui.px(over ? 352 : 350);
        view.addView(words, wp);

        int n = over ? 3 : 2, w = ui.px(over ? BUTTON_THREE : BUTTON);
        row = new WatchChip[n];
        row[0] = chip(w, over ? turnsOff ? S.t("أطفئ التلفزيون") : S.t("شاشة التوقف") : S.t("كمّلوا المشاهدة"), null, host::first);
        row[1] = chip(w, S.t("وقت زيادة"), S.t("برقم سري للأهل"), host::more);
        if (over) row[2] = chip(w, S.t("الشاشة الرئيسية"), S.t("الساعة وأوقات الصلاة"), host::home);
        LinearLayout foot = new LinearLayout(c);
        foot.setLayoutDirection(Dir.layout());
        for (int i = 0; i < n; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, ui.px(TALL + 70 * (ui.big - 1)));
            if (i > 0) p.setMarginStart(ui.px(GAP));
            foot.addView(row[i], p);
        }
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        fp.bottomMargin = ui.px(FOOT);
        view.addView(foot, fp);
        WatchChip.row(null, null, row);
    }

    private WatchChip chip(int w, String name, String small, final Runnable press) {
        WatchChip k = new WatchChip(c, ui, w, name, small, 46, 28, GLASS, GLASS_LINE);
        k.setOnClickListener(v -> press.run());
        return k;
    }

    static Typeface display(Context c) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); } catch (RuntimeException e) { return Typeface.create("sans-serif", Typeface.BOLD); }
    }

    /** how much is left: the words, and the moon where its share of the time is */
    void left(int minutes, float share) {
        String s = WatchWords.span(minutes);
        if (!s.contentEquals(big.getText())) {
            big.setText(s);
            big.setTextSize(TypedValue.COMPLEX_UNIT_PX, ui.px(170));
            ui.fit(big, ui.px(WORDS));
        }
        arc.to(1f - share);
    }

    /** the photo, read on {@code io} */
    void load(java.util.concurrent.Executor io) {
        final Context app = c.getApplicationContext();
        io.execute(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            if (Ram.tight(app) || ui.screenH <= 720) o.inSampleSize = 2;
            if (Ram.tight(app)) o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = null;
            try (InputStream in = app.getAssets().open(PHOTO)) { b = BitmapFactory.decodeStream(in, null, o); }
            catch (IOException | RuntimeException | OutOfMemoryError ignored) { }   // the dark page then
            final Bitmap got = b;
            view.post(() -> { if (!closed && got != null) photo.setImageBitmap(got); });
        });
    }

    void close() { closed = true; photo.setImageDrawable(null); }

    void focus() { if (!view.hasFocus()) WatchChip.focus(row[0]); }

    /**
     * the arrows between its buttons; the rest of the remote does nothing here but OK (the volume and the TV's own keys never come to us). {@code above}: the adhan's bar or a dua's card
     * over it while one plays, null else: ▲ reaches it, so OK stops it, and any arrow comes back
     */
    boolean key(KeyEvent e, View above) {
        int dir;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dir = View.FOCUS_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dir = View.FOCUS_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: if (above != null && e.getAction() == KeyEvent.ACTION_DOWN) above.requestFocus(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (e.getAction() == KeyEvent.ACTION_DOWN) focus(); return true;
            case KeyEvent.KEYCODE_MENU: return true;
            case KeyEvent.KEYCODE_BACK: if (!over && e.getAction() == KeyEvent.ACTION_UP) host.first(); return true;   // on its way: back to the film; at the end it does nothing
            default: return false;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View now = view.findFocus();
        if (now == null) { focus(); return true; }
        View to = view.findViewById(dir == View.FOCUS_LEFT ? now.getNextFocusLeftId() : now.getNextFocusRightId());
        if (to != null && to != now) to.requestFocus();
        return true;
    }

    /** the way of the moon, in the pictures' px: up from the start side, over the hill and down to the ground at the end side */
    private final class Arc extends View {
        private static final float X0 = 1670, X1 = 960, X2 = 250, Y0 = 560, Y1 = -40;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean over;
        private float at;

        Arc(Context c, boolean over) {
            super(c);
            this.over = over;
            at = over ? 1f : 0f;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void to(float t) {
            t = Math.max(0f, Math.min(1f, t));
            if (Math.abs(t - at) < 0.002f) return;
            at = t;
            invalidate();
        }

        private float x(float t) { float x = (1 - t) * (1 - t) * X0 + 2 * t * (1 - t) * X1 + t * t * X2; return (Dir.rtl() ? x : 1920 - x) - 960; }
        private float y(float t) { return (1 - t) * (1 - t) * Y0 + 2 * t * (1 - t) * Y1 + t * t * Y0; }

        @Override protected void onDraw(Canvas g) {
            float u = getHeight() / 1080f, mid = getWidth() / 2f;
            path.rewind();
            path.moveTo(mid + x(0) * u, y(0) * u);
            for (int i = 1; i <= 60; i++) { float t = at * i / 60f; path.lineTo(mid + x(t) * u, y(t) * u); }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth((over ? 5 : 7) * u);
            p.setColor(over ? 0x8CEBC77F : 0xFFEBC77F);
            g.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xB3EBC77F);
            float mx = x(at), my = y(at);
            for (float t = at; t < 1f; t += 0.014f) if (Math.hypot(x(t) - mx, y(t) - my) > 108) g.drawCircle(mid + x(t) * u, y(t) * u, 2.4f * u, p);
            if (at < 0.97f) { p.setColor(0xFFEBC77F); g.drawCircle(mid + x(1) * u, y(1) * u, 4 * u, p); }
            MoonArt.draw(g, p, mid + mx * u, my * u, 66 * u, true);
        }
    }
}
