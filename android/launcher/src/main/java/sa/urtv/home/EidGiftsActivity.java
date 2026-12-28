package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.PaintDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RectShape;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * 4.5 «العيدية», just for fun, on an Eid's day from the greeting (EidScreen), and from the Eid's own page in the settings (EidActivity): a grown-up writes the cards (OK goes through the ready
 * ones, a long press writes their own words), hides and mixes them, and each child opens one envelope (EidEnvelope draws them, EidOpening is the moment itself). No money, no network; what was
 * written is in this app's own file for that day only (EidGifts), and goes with it; written on the evenings before the Eid it waits for its first day.
 */
public class EidGiftsActivity extends MiniPage {
    static final String PREFS = "eid_gifts", KEPT = "cards";
    /** px of 1920 x 1080: the photo's foot; the chosen envelope is this much larger, and stands this much higher */
    private static final int EDGE = EidScreen.EDGE, BAND = 470, WRITE_FOOT = 846, RISE = 30;
    private static final float UP = 1.14f;

    private int eid, n;
    private boolean dark, kids, moves;
    private long day;
    private int[] paper;
    private float low;
    private Typeface display;
    private TextView title, line;
    private FrameLayout page, row;
    private ImageView photo;
    private Bitmap picture;
    private EidGifts box;
    private final List<Envelope> all = new ArrayList<>();
    private EidOpening opening;

    /** @param kids  «وضع الأطفال», as the home knows it: asked here it could wait for the disk */
    static void open(Activity a, EidRule.Now now, boolean dark, boolean kids) { a.startActivity(new Intent(a, EidGiftsActivity.class).putExtra("eid", now.eid).putExtra("n", now.n).putExtra("first", now.first).putExtra("dark", dark).putExtra("kids", kids)); }

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, MODE_PRIVATE); }

    /** are there hidden cards waiting: what «وضع الأطفال» may open (it writes none) */
    static boolean hidden(Context c) { String s = prefs(c).getString(KEPT, ""); return s.contains("\nh"); }

    /** nothing is kept after its day (EidGifts.gone); off the UI thread */
    static void forget(Context c, long today) {
        if (EidGifts.gone(prefs(c).getString(KEPT, ""), today)) prefs(c).edit().remove(KEPT).apply();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        eid = getIntent().getIntExtra("eid", EidRule.FITR);
        n = getIntent().getIntExtra("n", 1);
        dark = getIntent().getBooleanExtra("dark", false);
        kids = getIntent().getBooleanExtra("kids", true);
        day = today();
        box = EidGifts.read(prefs(this).getString(KEPT, ""), day, getIntent().getLongExtra("first", 0));
        if (kids && !box.hidden) { finish(); return; }
        moves = AdKit.moves(this) && Ram.memory(this) != Ram.LOW;   // animations off in the TV's settings, «الوضع الخفيف» or a TV with little memory: everything is where it ends at once
        paper = EidScreen.look(eid, dark);
        low = EidPhotos.low(eid, n, dark);
        display = Wide.font(this, "ThmanyahDisplay-Bold");
        root.setLayoutDirection(Dir.layout());
        root.setBackgroundColor(paper[0]);
        page = new FrameLayout(this);
        page.setLayoutDirection(Dir.layout());
        page.setClipChildren(false);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout band = new FrameLayout(this);   // the photo is cut at the band's foot, whatever the page's other children do
        band.setBackgroundColor(night());
        photo = new ImageView(this);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        band.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(this);
        shade.setBackground(shade());
        band.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        page.addView(band, new FrameLayout.LayoutParams(-1, px(BAND), Gravity.TOP));
        boolean fitr = eid == EidRule.FITR;
        int high = fitr ? EidEdge.PARAPET : EidEdge.BAND;
        EidEdge edge = fitr ? new EidEdge(this, false, paper[0], dark ? 0xFFEBC77F : 0xFFC98A2B) : dark ? new EidEdge(this, true, 0xFF5E1F17, 0xFF17100D, 0xFFF6EBDD, 0xFFC8642F) : new EidEdge(this, true, 0xFF8E2F23, 0xFF1B120D, 0xFFF6EBDD, 0xFFD9822B);
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(-1, px(high), Gravity.TOP);
        ep.topMargin = px(BAND - high + 2);
        page.addView(edge, ep);

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        title = text("", 126, display, 0xFFFFFDF6);
        line = text("", 38, regular, 0xF2FFFDF6);
        title.setIncludeFontPadding(false);
        title.setPadding(0, px(10), 0, px(10));   // the display letters reach over and under their line
        for (TextView t : new TextView[] {title, line}) { t.setSingleLine(true); words.addView(t, new LinearLayout.LayoutParams(-2, -2)); }
        line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(words, at(-2, -2, Dir.start(), EDGE, 34));
        row = new FrameLayout(this);
        row.setClipChildren(false);
        page.addView(row, new FrameLayout.LayoutParams(-1, -1));
        draw(box.next());

        final int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        io.execute(() -> { final Bitmap p = EidPhotos.ours(getApplicationContext(), eid, n, dark, w, h); runOnUiThread(() -> { if (!isDestroyed() && p != null) EidPhotos.place(photo, picture = p, low); }); });   // the same one stands behind an opening, over the whole screen
    }

    @Override protected void onResume() {
        super.onResume();
        if (Guests.on(this)) { finish(); return; }   // what the family wrote is not for guests
        if (!kids && Parental.state(this).kids) { finish(); return; }   // «وضع الأطفال» came on meanwhile: the writing is not for them
        if (today() != day) { forget(this, today()); finish(); }
    }

    @Override protected void onDestroy() {
        if (opening != null) opening.end();
        for (Envelope e : all) e.face = null;
        if (photo != null) photo.setImageDrawable(null);
        picture = null;
        super.onDestroy();
    }

    private long today() {
        ConfigSnapshot cfg = ConfigSnapshot.known();
        String[] zone = (cfg == null ? ConfigSnapshot.ui(this) : cfg).cityZone();
        Calendar c = ClockZone.at(System.currentTimeMillis(), zone == null ? java.util.TimeZone.getDefault().getID() : zone[1]);
        return LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).toEpochDay();
    }

    private void keep(EidGifts now) {
        box = now;
        prefs(this).edit().putString(KEPT, now.pack()).apply();
    }

    // ---------------------------------------------------------------- the page as it stands

    /** until the photo is read, and when it cannot be */
    private int night() { return eid == EidRule.FITR ? 0xFF2B3550 : 0xFF3A241B; }

    /** the title is read over any photo: dark at its side as far as its words go, the photo clear beside it */
    private PaintDrawable shade() {
        PaintDrawable d = new PaintDrawable();
        d.setShape(new RectShape());
        final boolean rtl = Dir.rtl();
        d.setShaderFactory(new ShapeDrawable.ShaderFactory() {
            @Override public Shader resize(int w, int h) {
                return new LinearGradient(rtl ? w : 0, 0, rtl ? 0 : w, 0, new int[] {0xC408090C, 0x9908090C, 0x3808090C, 0x5208090C}, new float[] {0, .38f, .66f, 1}, Shader.TileMode.CLAMP);
            }
        });
        return d;
    }

    /** @param at  the envelope that has the focus */
    private void draw(int at) {
        row.removeAllViews();
        all.clear();
        int many = box.cards.size();
        float foot = box.hidden ? EidGifts.foot(many) + (eid == EidRule.ADHA && many <= 6 ? 24 : 0) : WRITE_FOOT - (big > 1.05f ? 26 : 0);
        for (int i = 0; i < many; i++) all.add(new Envelope(i, many, foot));
        Go go = kids ? null : box.hidden ? new Go(S.t("ظروف ثانية"), true, v -> again()) : new Go(S.t("خبّها واخلطها"), false, v -> hide());
        if (box.hidden) { if (go != null) row.addView(go, at(-2, Math.round(92 * big), Dir.end(), EDGE, 92)); }
        else {
            LinearLayout under = new LinearLayout(this);
            under.setLayoutDirection(Dir.layout());
            under.setGravity(Gravity.CENTER_VERTICAL);
            under.addView(go, new LinearLayout.LayoutParams(0, px(92 * big), 1.5f));
            TextView hint = text("", 32, regular, paper[3]);
            hint.setSingleLine(true);
            hint.setGravity(Dir.end());
            put(hint, S.t("ضغطة طويلة تكتب كلامك"), px(32) * big, 640);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f);
            hp.setMarginStart(px(24));
            under.addView(hint, hp);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
            p.leftMargin = p.rightMargin = px(EDGE);
            p.bottomMargin = px(big > 1.05f ? 52 : 64);
            row.addView(under, p);
        }
        wire(go);
        say();
        View to = all.get(Math.max(0, Math.min(at, many - 1)));
        if (!to.requestFocus()) to.post(() -> to.requestFocus());   // the page is not on the window yet
    }

    /** ◀ ▶ by hand: a right to left layout looks for the focus the other way round. The page's one button is over the row, or under it while the cards are written */
    private void wire(Go go) {
        for (int i = 0; i < all.size(); i++) {
            View v = all.get(i), next = all.get(Math.min(all.size() - 1, i + 1)), back = all.get(Math.max(0, i - 1));
            v.setNextFocusLeftId((Dir.rtl() ? next : back).getId());
            v.setNextFocusRightId((Dir.rtl() ? back : next).getId());
            v.setNextFocusUpId(go != null && box.hidden ? go.getId() : v.getId());
            v.setNextFocusDownId(go != null && !box.hidden ? go.getId() : v.getId());
        }
        if (go == null) return;
        go.setNextFocusLeftId(go.getId());
        go.setNextFocusRightId(go.getId());
        go.setNextFocusUpId(go.getId());
        go.setNextFocusDownId(go.getId());
        go.way = box.hidden ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_UP;
    }

    private void say() {
        boolean over = box.over();
        put(title, over ? S.t("عيدكم مبارك") : S.t("العيدية"), px(126), 1180);
        put(line, over ? S.t("انفتحت الظروف كلها") : box.hidden ? S.t("كل واحد يختار ظرفه ويفتحه") : S.t("اكتبوا البطاقات قبل يجون الصغار"), px(38) * big, 1180);
    }

    /** whole, on one line of at most {@code room} px of 1920 */
    private void put(TextView v, String s, float size, float room) {
        if (s.contentEquals(v.getText())) return;
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float now = v.getPaint().measureText(s);
        if (now > px(room)) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * px(room) / now * .985f);
    }

    /** what a card says */
    private static EidEnvelope.Words words(String card) {
        if (card.equals(EidGifts.GIFT)) return new EidEnvelope.Words(S.t("هدية"), null);
        if (card.startsWith(EidGifts.OWN)) return new EidEnvelope.Words(card.substring(1), null);
        return new EidEnvelope.Words(Digits.of(card), S.t("%s ريال", "").trim());   // the word alone is a football club in the table
    }

    private static String said(String card) { EidEnvelope.Words w = words(card); return w.small == null ? w.large : w.large + " " + w.small; }

    // ---------------------------------------------------------------- what is pressed

    private void hide() {
        if (box.written() == 0) { Say.make(this, S.t("اكتب بطاقة وحدة على الأقل"), android.widget.Toast.LENGTH_SHORT).show(); return; }
        keep(box.hide(new Random()));
        draw(0);
    }

    private void again() {
        new Ask(this, R.drawable.ic_eid, S.t("تكتبون بطاقات ثانية؟"), S.t("البطاقات هذي تروح"))
                .answer(S.t("نعم"), () -> { keep(EidGifts.none(box.day)); draw(0); return true; })
                .answer(S.t("لا"), null).safe().show();
    }

    private void own(final Envelope c) {
        String was = box.cards.get(c.i);
        Ask q = new Ask(this, R.drawable.ic_eid, S.t("وش في البطاقة؟"), null);
        final EditText f = q.field(was.startsWith(EidGifts.OWN) ? was.substring(1) : "", S.t("مثلاً: مشوار للبحر"));
        f.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(EidGifts.LONG)});   // what does not fit is not typed: nothing is cut off afterwards
        q.answer(S.t("احفظ"), () -> { keep(box.write(c.i, EidGifts.own(f.getText().toString()))); c.dress(); return true; }).answer(S.t("إلغاء"), null).show();
    }

    private void press(final Envelope c) {
        if (opening != null) return;
        if (!box.hidden) { keep(box.write(c.i, EidGifts.step(box.cards.get(c.i)))); c.dress(); return; }
        boolean first = !box.open[c.i];
        if (first) keep(box.open(c.i));   // kept before it is seen: after a power cut it is an open one
        show(c, first && moves);   // one that is open already is seen large again, at once
    }

    /** the moment itself, over the page; the page under it is not drawn meanwhile */
    private void show(final Envelope c, final boolean move) {
        final int env = c.i;
        final String hello = S.t("عيدك مبارك"), card = box.cards.get(env);
        final EidEnvelope.Words w = words(card);
        final EidOpening o = opening = new EidOpening(this, env, picture, low, night(), move, box.over(), medium, regular, Math.min(big, 1.2f), () -> back(c));
        o.setContentDescription(hello + S.sep() + said(card));
        root.addView(o, new FrameLayout.LayoutParams(-1, -1));
        o.requestFocus();
        final Runnable covered = () -> { if (opening == o) { page.setVisibility(View.INVISIBLE); c.dress(); } };   // not before: its card would be seen in the row for a moment
        if (move) { o.setAlpha(0f); o.animate().alpha(1f).setDuration(260).withEndAction(covered).start(); } else covered.run();
        final float s = getResources().getDisplayMetrics().heightPixels / 1080f;
        io.execute(() -> {
            EidOpening.Parts p = null;
            try { p = new EidOpening.Parts(env, s, hello, w, display, medium); } catch (OutOfMemoryError e) { }   // then its card is read in the row
            final EidOpening.Parts parts = p;
            runOnUiThread(() -> { if (opening == o) { if (parts == null) back(c); else o.open(parts); } });
        });
    }

    /** back in the row: the envelope open, its card in it */
    private void back(Envelope c) {
        final EidOpening o = opening;
        if (o == null) return;
        opening = null;
        page.setVisibility(View.VISIBLE);
        c.dress();
        say();
        c.requestFocus();
        Runnable gone = () -> { root.removeView(o); o.end(); };
        o.animate().cancel();
        if (moves) o.animate().alpha(0f).setDuration(180).withEndAction(gone).start(); else gone.run();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && !isFinishing() && today() != day) { forget(this, today()); finish(); return true; }   // midnight passed while it stood there
        return opening != null && opening.key(e) || super.dispatchKeyEvent(e);
    }

    // ---------------------------------------------------------------- pieces

    /** one envelope of the row and the name under it. Its picture is drawn once, off the UI thread, as large as it is under the focus (EidEnvelope); at rest the same one stands a little smaller */
    private final class Envelope extends View {
        final int i;
        Bitmap face;
        private final TextView name;
        private final float k;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private volatile int turn;
        private String shown;

        Envelope(int i, int many, float foot) {
            super(EidGiftsActivity.this);
            this.i = i;
            k = px(EidGifts.wide(many) * UP) / EidEnvelope.W;
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setOnClickListener(v -> press(this));
            setOnLongClickListener(v -> { if (box.hidden) return false; own(this); return true; });
            float mid = getResources().getDisplayMetrics().widthPixels / 2f + (Dir.rtl() ? -1 : 1) * px(EidGifts.middle(i, many) - 960);
            float cx = (EidEnvelope.SIDE + EidEnvelope.W / 2) * k, cy = (EidEnvelope.UP + EidEnvelope.H) * k;
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(Math.round(2 * cx), Math.round(cy + EidEnvelope.DOWN * k), Gravity.TOP | Gravity.LEFT);
            at.leftMargin = Math.round(mid - cx);
            at.topMargin = Math.round(px(foot) - cy);
            setPivotX(cx);
            setPivotY(cy);
            row.addView(this, at);
            float step = Math.min(300, EidGifts.wide(many) + EidGifts.gap(many) + (many == 1 ? 60 : 0));
            name = text("", 32, medium, paper[3]);
            name.setSingleLine(true);
            name.setPadding(px(28), 0, px(28), 0);
            name.setGravity(Gravity.CENTER);
            name.setIncludeFontPadding(false);
            name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout hold = new FrameLayout(getContext());
            hold.addView(name, new FrameLayout.LayoutParams(-2, px(56 * big), Gravity.CENTER_HORIZONTAL));
            FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(px(step), -2, Gravity.TOP | Gravity.LEFT);
            np.leftMargin = Math.round(mid - px(step) / 2f);
            np.topMargin = px(foot + (box.hidden ? 16 : 6));
            row.addView(hold, np);
            room = step - 56;
            stand(true);
            dress();
        }
        private final float room;

        private boolean shut() { return box.hidden && !box.open[i]; }

        /** its picture as it is now; a closed one has nothing of its card in it, not even for a screen reader */
        void dress() {
            final String card = box.cards.get(i), now = shut() ? "shut" : "=" + card;
            final String own = EidEnvelope.name(i);
            setContentDescription(own + S.sep() + (shut() ? S.t("افتحه") : card.isEmpty() ? S.t("فاضية") : said(card)));
            call();
            if (now.equals(shown) || io.isShutdown()) return;
            shown = now;
            final EidEnvelope.Words w = shut() || card.isEmpty() ? null : words(card);
            final int mine = ++turn;
            if (now.equals("=")) { face = null; invalidate(); return; }   // an empty place: a plain block and a plus (onDraw)
            io.execute(() -> {
                if (mine != turn) return;   // pressed on meanwhile
                Bitmap b = null;
                try { b = EidEnvelope.draw(i, k, w, display, medium); } catch (OutOfMemoryError e) { }   // then its plain colour stands there
                final Bitmap done = b;
                runOnUiThread(() -> { if (mine == turn && !isDestroyed()) { face = done; invalidate(); } });
            });
        }

        /** the word under it */
        private void call() {
            boolean has = isFocused();
            name.setVisibility(has || box.hidden ? VISIBLE : INVISIBLE);
            put(name, !box.hidden ? box.cards.get(i).isEmpty() ? S.t("اكتبها") : S.t("غيّرها") : has && shut() ? S.t("افتحه") : EidEnvelope.name(i), px(32) * big, room);
            name.setTextColor(has ? paper[7] : paper[3]);
            name.setBackground(has ? round(paper[6], 18) : null);
        }

        /** the chosen one stands a little higher, and over the ones beside it */
        private void stand(boolean now) {
            boolean has = isFocused();
            float s = has ? 1f : 1 / UP, y = has ? -px(box.hidden ? RISE : RISE - 8) : 0;
            setTranslationZ(has ? 1 : 0);
            animate().cancel();
            if (moves && !now) { animate().scaleX(s).scaleY(s).translationY(y).setDuration(160).setInterpolator(Motion.ease()).start(); return; }
            setScaleX(s);
            setScaleY(s);
            setTranslationY(y);
        }

        @Override protected void onDraw(Canvas c) {
            float in = EidEnvelope.SIDE * k, top = EidEnvelope.UP * k, w = EidEnvelope.W * k, h = EidEnvelope.H * k;
            if (face != null) { p.setColor(0xFFFFFFFF); c.drawBitmap(face, 0, 0, p); return; }
            boolean empty = "=".equals(shown);
            p.setColor(!empty ? EidEnvelope.BASE[i] : isFocused() ? paper[6] : paper[4]);
            c.drawRoundRect(in, top, in + w, top + h, 14 * k, 14 * k, p);
            if (!empty) return;
            p.setColor(isFocused() ? paper[7] : paper[2]);
            for (float a = 22, b = 3; a > 0; a -= 19, b += 19) c.drawRoundRect(in + w / 2 - a * k, top + h / 2 - b * k, in + w / 2 + a * k, top + h / 2 + b * k, 3 * k, 3 * k, p);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            if (has) last = i;
            stand(false);
            call();
            invalidate();
        }
    }

    private int last;

    /** the page's one button: over the photo while the envelopes are opened, wide under them while the cards are written */
    private final class Go extends TextView {
        private final boolean over;
        /** the way back to the row */
        int way;
        Go(String s, boolean over, OnClickListener go) {
            super(EidGiftsActivity.this);
            this.over = over;
            setId(View.generateViewId());
            setText(s);
            setSingleLine(true);
            setTypeface(medium);
            setTextSize(TypedValue.COMPLEX_UNIT_PX, px(38) * big);
            setGravity(Gravity.CENTER);
            setTextDirection(Dir.text());
            setPadding(px(40), 0, px(40), 0);
            setIncludeFontPadding(false);
            setFocusable(true);
            setClickable(true);
            setOnClickListener(go);
            dress(false);
        }
        private void dress(boolean has) {
            setBackground(round(has ? over ? 0xFFFFFDF6 : paper[6] : over ? 0x9E0E1016 : paper[4], 26));
            setTextColor(has ? over ? 0xFF17150F : paper[7] : over ? 0xFFFFFDF6 : paper[1]);
        }
        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) { super.onFocusChanged(has, dir, from); dress(has); }
        @Override public boolean onKeyDown(int code, KeyEvent e) {   // back to the envelope they came from
            if (code != way) return super.onKeyDown(code, e);
            all.get(Math.min(last, all.size() - 1)).requestFocus();
            return true;
        }
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(r));
        return d;
    }

    /** Menu writes a card's own words too, for a remote whose OK has no long press */
    @Override public boolean onKeyUp(int code, KeyEvent e) {
        View v = getCurrentFocus();
        if (code == KeyEvent.KEYCODE_MENU && v instanceof Envelope && !box.hidden) { own((Envelope) v); return true; }
        return super.onKeyUp(code, e);
    }
}
