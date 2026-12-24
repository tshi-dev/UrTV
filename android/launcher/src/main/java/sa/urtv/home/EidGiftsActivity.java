package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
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
 * 4.5 «العيدية», just for fun, from the greeting on an Eid's day (EidScreen): a grown-up writes the cards (OK goes through the ready ones, a long press writes their own words), hides and
 * mixes them, and each child opens one. No money, no network; what was written is in this app's own file for that day only (EidGifts), and goes with it.
 */
public class EidGiftsActivity extends MiniPage {
    static final String PREFS = "eid_gifts", KEPT = "cards";
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, BAND = 190, HEAD = 224, GRID = 404, FOOT = 54, GAP = 14, RING = 11, BUTTON_W = 600;
    /** the hidden cards' own colours, one after the other */
    private static final int[] TONES = {0xFF2C5E4F, 0xFF8E5A17, 0xFF24456B, 0xFF7C2F39};

    private int eid, n;
    private boolean dark, kids;
    private long day;
    private int[] paper;
    private Typeface display;
    private TextView title, line;
    private FrameLayout grid, action;
    private EidGifts box;

    /** @param kids  «وضع الأطفال», as the home knows it: asked here it could wait for the disk */
    static void open(Activity a, EidRule.Now now, boolean dark, boolean kids) { a.startActivity(new Intent(a, EidGiftsActivity.class).putExtra("eid", now.eid).putExtra("n", now.n).putExtra("dark", dark).putExtra("kids", kids)); }

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, MODE_PRIVATE); }

    /** are there hidden cards waiting: what «وضع الأطفال» may open (it writes none) */
    static boolean hidden(Context c) { String s = prefs(c).getString(KEPT, ""); return s.contains("\nh"); }

    /** nothing is kept after its day; off the UI thread */
    static void forget(Context c, long today) {
        String s = prefs(c).getString(KEPT, "");
        if (!s.isEmpty() && !s.startsWith(today + "\n")) prefs(c).edit().remove(KEPT).apply();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        eid = getIntent().getIntExtra("eid", EidRule.FITR);
        n = getIntent().getIntExtra("n", 1);
        dark = getIntent().getBooleanExtra("dark", false);
        kids = getIntent().getBooleanExtra("kids", true);
        day = today();
        box = EidGifts.read(prefs(this).getString(KEPT, ""), day);
        if (kids && !box.hidden) { finish(); return; }
        paper = EidScreen.look(eid, dark);
        display = Wide.font(this, "ThmanyahDisplay-Bold");
        root.setLayoutDirection(Dir.layout());
        root.setBackgroundColor(paper[0]);

        final ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setCropToPadding(true);   // it stays inside its band: the page's children are not cut (a focused card grows)
        photo.setBackgroundColor(eid == EidRule.FITR ? 0xFF2B3550 : 0xFF3A241B);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(photo, new FrameLayout.LayoutParams(-1, px(BAND), Gravity.TOP));
        final int w = getResources().getDisplayMetrics().widthPixels, h = px(BAND);
        io.execute(() -> { final android.graphics.Bitmap p = EidPhotos.ours(getApplicationContext(), eid, n, dark, w, h); runOnUiThread(() -> { if (!isDestroyed() && p != null) photo.setImageBitmap(p); }); });
        boolean fitr = eid == EidRule.FITR;
        int high = fitr ? EidEdge.PARAPET : EidEdge.BAND;
        EidEdge edge = fitr ? new EidEdge(this, false, paper[0]) : dark ? new EidEdge(this, true, 0xFF5E1F17, 0xFF17100D, 0xFFF6EBDD, 0xFFC8642F) : new EidEdge(this, true, 0xFF8E2F23, 0xFF1B120D, 0xFFF6EBDD, 0xFFD9822B);
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(-1, px(high), Gravity.TOP);
        ep.topMargin = px(BAND - high + 4);
        root.addView(edge, ep);

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        words.setGravity(Gravity.CENTER_VERTICAL);
        title = text("", 76, display, paper[1]);
        line = text("", 32, regular, paper[3]);
        for (TextView t : new TextView[] {title, line}) { t.setSingleLine(true); words.addView(t, new LinearLayout.LayoutParams(-1, -2)); }
        title.setIncludeFontPadding(false);
        line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(words, at(1920 - 2 * EDGE - BUTTON_W - 60, GRID - HEAD - 20, Dir.start(), EDGE, HEAD));
        action = new FrameLayout(this);
        root.addView(action, at(BUTTON_W, GRID - HEAD - 44, Dir.end(), EDGE, HEAD + 12));
        grid = new FrameLayout(this);
        grid.setClipChildren(false);
        root.setClipChildren(false);
        root.addView(grid, at(1920 - 2 * EDGE + 2 * RING, 1080 - GRID - FOOT, Dir.start(), EDGE - RING, GRID));   // a card keeps room for its ring: its own edge is the title's
        draw(0);
    }

    @Override protected void onResume() {
        super.onResume();
        if (Guests.on(this)) { finish(); return; }   // what the family wrote is not for guests
        if (today() != day) { forget(this, today()); finish(); }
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

    /** @param at  the card that has the focus; -1 the button */
    private void draw(int at) {
        grid.removeAllViews();
        action.removeAllViews();
        int count = box.cards.size(), across = EidGifts.across(count), lines = (count + across - 1) / across;
        List<Card> all = new ArrayList<>();
        int wide = 1920 - 2 * EDGE + 2 * RING, tall = 1080 - GRID - FOOT, h = lines == 1 ? Math.min(tall, 500) : (tall - GAP * (lines - 1)) / lines;
        for (int i = 0; i < count; i++) {
            int in = Math.min(across, count - i / across * across), w = (wide - GAP * (in - 1)) / in;   // the last line fills the width too
            Card c = new Card(i, px(w), px(h));
            all.add(c);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.TOP | Dir.start());
            p.setMarginStart(px(i % across * (w + GAP)));
            p.topMargin = px((lines == 1 ? (tall - h) / 2f : 0) + i / across * (h + GAP));
            grid.addView(c, p);
        }
        Go go = kids ? null : box.hidden ? new Go(S.t("بطاقات ثانية"), S.t("تنكتب من جديد"), v -> again()) : new Go(S.t("خبّها واخلطها"), S.t("وكل واحد يفتح بطاقة"), v -> hide());
        if (go != null) action.addView(go, new FrameLayout.LayoutParams(-1, -1));
        wire(all, across, go);
        say(null);
        View to = at < 0 && go != null ? go : all.get(Math.max(0, Math.min(at, count - 1)));
        if (!to.requestFocus()) to.post(to::requestFocus);   // the page is not on the window yet
    }

    /** ◀ ▶ ▲ ▼ by hand: a right to left layout looks for the focus the other way round */
    private void wire(List<Card> all, int across, Go go) {
        for (int i = 0; i < all.size(); i++) {
            View v = all.get(i), next = all.get(Math.min(all.size() - 1, i % across == across - 1 ? i : i + 1)), back = all.get(i % across == 0 ? i : i - 1);
            v.setNextFocusLeftId((Dir.rtl() ? next : back).getId());
            v.setNextFocusRightId((Dir.rtl() ? back : next).getId());
            v.setNextFocusUpId(i >= across ? all.get(i - across).getId() : go == null ? v.getId() : go.getId());
            v.setNextFocusDownId(i + across < all.size() ? all.get(i + across).getId() : i / across < (all.size() - 1) / across ? all.get(all.size() - 1).getId() : v.getId());
        }
        if (go == null) return;
        go.setNextFocusUpId(go.getId());
        go.setNextFocusLeftId(go.getId());
        go.setNextFocusRightId(go.getId());
        go.setNextFocusDownId(all.get(Math.min(all.size(), across) - 1).getId());
    }

    /** @param just  the card opened now; null: what there is to do */
    private void say(String just) {
        boolean over = box.over();
        String t = over ? S.t("عيدكم مبارك") : just != null ? S.t("عيدك مبارك") : S.t("العيدية");
        String l = over ? S.t("انفتحت البطاقات كلها") : just != null ? just : box.hidden ? S.t("كل واحد يختار بطاقة ويفتحها") : S.t("كل ضغطة تبدّل المبلغ، واضغط مطوّل وتكتب كلامك");
        put(title, t, px(76));
        put(line, l, px(32) * big);
    }

    /** whole, on one line */
    private void put(TextView v, String s, float size) {
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float room = px(1920 - 2 * EDGE - BUTTON_W - 60), now = v.getPaint().measureText(s);
        if (now > room) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * room / now * .985f);
    }

    /** what a card says */
    private static String words(String card) {
        return card.isEmpty() ? "" : card.equals(EidGifts.GIFT) ? S.t("هدية") : card.startsWith(EidGifts.OWN) ? card.substring(1) : Digits.of(S.t("%s ريال", card));
    }

    // ---------------------------------------------------------------- what is pressed

    private void hide() {
        if (box.written() == 0) { android.widget.Toast.makeText(this, S.t("اكتب بطاقة وحدة على الأقل"), android.widget.Toast.LENGTH_SHORT).show(); return; }
        keep(box.hide(new Random()));
        draw(0);
    }

    private void again() {
        new Ask(this, R.drawable.ic_eid, S.t("تكتبون بطاقات ثانية؟"), S.t("البطاقات هذي تروح"))
                .answer(S.t("نعم"), () -> { keep(EidGifts.none(day)); draw(0); return true; })
                .answer(S.t("لا"), null).safe().show();
    }

    private void own(final Card c) {
        String was = box.cards.get(c.i);
        Ask q = new Ask(this, R.drawable.ic_eid, S.t("وش في البطاقة؟"), null);
        final EditText f = q.field(was.startsWith(EidGifts.OWN) ? was.substring(1) : "", S.t("مثلاً: مشوار للبحر"));
        q.answer(S.t("احفظ"), () -> { keep(box.write(c.i, EidGifts.own(f.getText().toString()))); c.dress(); return true; }).answer(S.t("إلغاء"), null).show();
    }

    private void press(final Card c) {
        if (!box.hidden) { keep(box.write(c.i, EidGifts.step(box.cards.get(c.i)))); c.dress(); return; }
        if (box.open[c.i]) return;
        keep(box.open(c.i));
        say(S.t("البطاقة %s", Digits.of(String.valueOf(c.i + 1))) + S.sep() + words(box.cards.get(c.i)));
        c.animate().scaleX(0f).setDuration(150).withEndAction(() -> { c.dress(); c.animate().scaleX(c.isFocused() ? Card.UP : 1f).setDuration(190).start(); }).start();   // it turns over, once
    }

    // ---------------------------------------------------------------- pieces

    private final class Card extends FrameLayout {
        static final float UP = 1.03f;
        final int i, w, h;
        private final TextView face;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int fill, dots;

        Card(int i, int w, int h) {
            super(EidGiftsActivity.this);
            this.i = i;
            this.w = w;
            this.h = h;
            setId(View.generateViewId());
            setWillNotDraw(false);
            setFocusable(true);
            setClickable(true);
            face = new TextView(getContext());
            face.setGravity(Gravity.CENTER);
            face.setTypeface(display);
            face.setMaxLines(2);
            face.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
            face.setIncludeFontPadding(false);
            face.setPadding(px(34), px(40), px(34), px(40));   // the display letters reach under their line, and are cut where the view ends
            addView(face, new LayoutParams(-1, -2, Gravity.CENTER));
            setOnClickListener(v -> press(this));
            setOnLongClickListener(v -> { if (box.hidden) return false; own(this); return true; });
            dress();
        }

        void dress() {
            String card = box.cards.get(i);
            boolean shut = box.hidden && !box.open[i];
            fill = shut ? TONES[i % TONES.length] : paper[4];
            dots = shut ? 0x38FFFFFF : card.isEmpty() ? 0 : paper[2] & 0xFFFFFF | 0x66000000;
            String number = Digits.of(String.valueOf(i + 1));
            say(shut ? number : card.isEmpty() ? "+" : words(card));
            face.setTextColor(shut ? 0xFFFFFDF6 : card.isEmpty() ? paper[3] : paper[1]);
            setContentDescription(S.t("البطاقة %s", number) + (shut ? "" : S.sep() + (card.isEmpty() ? S.t("فاضية") : words(card))));
            invalidate();
        }

        /** as large as it can be on two lines, no word cut, clear of the small marks */
        private void say(String s) {
            android.text.TextPaint t = new android.text.TextPaint(face.getPaint());
            int room = w - px(68);
            float size = px(92);
            for (; size > px(30); size -= px(3)) {
                t.setTextSize(size);
                float word = 0;
                for (String one : s.split(" ")) word = Math.max(word, t.measureText(one));
                if (word > room) continue;
                android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain(s, 0, s.length(), t, room).setIncludePad(false).build();
                if (l.getLineCount() <= 2 && l.getHeight() <= h - px(130)) break;
            }
            face.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            face.setText(s);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), in = px(RING), r = px(30);
            if (isFocused()) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(px(6)); p.setColor(paper[6]); c.drawRoundRect(px(3), px(3), w - px(3), h - px(3), r + in, r + in, p); }
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            c.drawRoundRect(in, in, w - in, h - in, r, r, p);
            if (dots == 0) return;
            p.setColor(dots);
            float step = px(44), d = px(7);
            int many = (int) ((w - 2 * in - 2 * r) / step);
            for (int k = 0; k <= many; k++) for (float y : new float[] {in + px(24), h - in - px(24)}) {
                float x = w / 2 + (k - many / 2f) * step;
                path.reset(); path.moveTo(x, y - d); path.lineTo(x + d, y); path.lineTo(x, y + d); path.lineTo(x - d, y); path.close();
                c.drawPath(path, p);
            }
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            setScaleX(has ? UP : 1f);
            setScaleY(has ? UP : 1f);
            invalidate();
        }
    }

    /** the page's one button, as the greeting's */
    private final class Go extends LinearLayout {
        private final TextView name, words;
        Go(String s, String l, OnClickListener go) {
            super(EidGiftsActivity.this);
            setId(View.generateViewId());
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(34), 0, px(34), 0);
            setFocusable(true);
            setClickable(true);
            setOnClickListener(go);
            float k = Math.min(1.1f, big);
            name = text(s, 38, medium, paper[1]);
            words = text(l, 26, regular, paper[3]);
            name.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(38) * k);
            words.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(26) * k);
            for (TextView t : new TextView[] {name, words}) { t.setSingleLine(true); addView(t); }
            setContentDescription(s + S.sep() + l);
            dress(false);
        }
        private void dress(boolean has) {
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setColor(has ? paper[6] : paper[4]);
            d.setCornerRadius(px(26));
            if (!has) d.setStroke(Math.max(1, px(1)), paper[5]);
            setBackground(d);
            name.setTextColor(has ? paper[7] : paper[1]);
            words.setTextColor(has ? paper[8] : paper[3]);
        }
        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) { super.onFocusChanged(has, dir, from); dress(has); }
    }

    /** Menu writes a card's own words too, for a remote whose OK has no long press */
    @Override public boolean onKeyUp(int code, KeyEvent e) {
        View v = getCurrentFocus();
        if (code == KeyEvent.KEYCODE_MENU && v instanceof Card && !box.hidden) { own((Card) v); return true; }
        return super.onKeyUp(code, e);
    }
}
