package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.Executor;

/**
 * 4.5 «صباح المدرسة» (the approved picture, 24 Dec 2026): how many minutes until they leave, over the whole screen, with the weather's one word, the day's word and one button. Only the
 * minute changes it: no clock of its own, no animation. A view of the home, not a screen of its own; SchoolHome says when, the settings' page (SchoolActivity) shows the same one as a look.
 */
final class SchoolScreen {
    interface Host {
        /** «طلعنا» */
        void gone();
        /** Back: not again today */
        void today();
        /** «ما نبيها»: turned off */
        void never();
    }

    /** what it says; "" is a box that is not there */
    static final class Words {
        /** the minutes, 0: they leave now */
        int left;
        String temp = "", take = "", what = "", whose = "";
        /** the button turns the TV off; else it only says goodbye. On the home the screensaver comes then */
        boolean off, saver;
        /** the page's boxes stay as they are while this does */
        String boxes() { return temp + "|" + take + "|" + what + "|" + whose + "|" + off + "|" + saver; }
    }

    private static final String PHOTO = "school/dunes.jpg";
    private static final int EDGE = 110, GAP = 22, TALL = 140, FOOT = 10, WHITE = 0xFFFFFDF6, SOFT = 0xB8FFFDF6, GLASS = 0xA8181A1F, GLASS_LINE = 0x1FFFFFFF, INK = 0xFF17150F, INK_SOFT = 0xFF5B5545;
    /** the minutes' height, and the words' that take their place at the end */
    private static final float SIZE = 340, WORDS = 200;

    final FrameLayout view;
    private final Context c;
    private final Host host;
    private final Typeface display, medium, regular;
    private final float big;   // the TV's large font, 1 to 1.3
    private final int screenW, screenH;
    private final ImageView photo;
    private final TextView label, unit, never;
    private final Big number;
    private final LinearLayout foot;
    private View gone;
    private String boxes;
    private int left = -1;
    private boolean closed;

    /** @param stop  «ما نبيها» is there (not for the children, and not in a look from the settings) */
    SchoolScreen(Context c, final Host host, boolean stop, Typeface display, Typeface medium, Typeface regular) {
        this.c = c;
        this.host = host;
        this.display = display;
        this.medium = medium;
        this.regular = regular;
        big = Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
        screenW = c.getResources().getDisplayMetrics().widthPixels;
        screenH = c.getResources().getDisplayMetrics().heightPixels;
        view = new FrameLayout(c);
        view.setLayoutDirection(Dir.layout());
        view.setBackgroundColor(0xFF3B2A1C);   // never see-through: the home is under it
        view.setClickable(true);
        view.setFocusable(false);
        photo = new ImageView(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(c);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x73140E08, 0x40140E08, 0xB3140E08}));   // the minutes and the small lines are read over the bright sky too
        view.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        final int up = Math.round(60 * (big - 1f));   // with the large font the words over and under the number are taller: they stand a little apart
        label = text(S.t("باقي ونطلع"), 52, medium, WHITE);
        label.setGravity(Gravity.CENTER);
        view.addView(label, at(-1, -2, Gravity.TOP, EDGE, 150 - 2 * up));
        number = new Big(c);
        view.addView(number, at(-1, 440, Gravity.TOP, EDGE, 208));
        unit = text("", 52, medium, WHITE);
        unit.setGravity(Gravity.CENTER);
        view.addView(unit, at(-1, -2, Gravity.TOP, EDGE, 616));

        TextView back = text(S.t("زر الرجوع يخفيها اليوم"), 30, regular, SOFT);
        view.addView(back, at(-2, -2, Dir.start() | Gravity.TOP, EDGE, 66));
        never = text(S.t("ما نبيها"), 30, medium, SOFT);
        never.setFocusable(false);   // R-870: the first focus is the button's: Android gives it to the first view that takes one when the home rests, and OK here turns this off for good
        never.setClickable(true);
        never.setId(View.generateViewId());
        never.setPadding(px(26), px(8), px(26), px(12));
        never.setContentDescription(S.t("ما نبيها") + S.sep() + S.t("تطفي صباح المدرسة"));
        never.setOnClickListener(v -> host.never());
        never.setOnFocusChangeListener((v, has) -> {
            never.setBackground(round(has ? WHITE : GLASS, has ? 0 : GLASS_LINE));
            never.setTextColor(has ? INK : SOFT);
        });
        never.setBackground(round(GLASS, GLASS_LINE));
        never.setVisibility(stop ? View.VISIBLE : View.GONE);
        view.addView(never, at(-2, -2, Dir.end() | Gravity.TOP, EDGE, 56));

        foot = new LinearLayout(c);
        foot.setLayoutDirection(Dir.layout());
        foot.setBaselineAligned(false);
        view.addView(foot, at(-1, -2, Gravity.BOTTOM, EDGE, 78));
    }

    /** the word under the number, which is large and by itself: whole in English too, where the table's words are for a line («2 min») */
    static String unit(int n) { return S.en() ? n == 1 ? "minute" : "minutes" : n == 2 ? S.t("دقيقتين") : n >= 3 && n <= 10 ? S.t("دقائق") : S.t("دقيقة"); }

    void show(Words w) {
        if (w.left != left) {
            left = w.left;
            boolean now = left == 0;
            number.set(now ? S.t("يلا نطلع") : Digits.of(String.valueOf(left)), now ? WORDS : SIZE);
            label.setVisibility(now ? View.INVISIBLE : View.VISIBLE);
            unit.setVisibility(now ? View.INVISIBLE : View.VISIBLE);
            if (!now) unit.setText(unit(left));
            view.setContentDescription(now ? S.t("يلا نطلع") : S.t("باقي ونطلع") + " " + Digits.of(String.valueOf(left)) + " " + unit(left));
        }
        if (w.boxes().equals(boxes)) return;
        boxes = w.boxes();
        boolean had = gone != null && gone.hasFocus();
        if (had) never.setFocusable(false);   // nor while the boxes are made anew
        foot.removeAllViews();
        int n = 1 + (w.temp.isEmpty() ? 0 : 1) + (w.what.isEmpty() ? 0 : 1), room = (screenW - px(2 * EDGE) - (n - 1) * px(GAP)) / n - px(56);
        if (!w.temp.isEmpty()) add(new Box(w.temp, w.take, room, false));
        if (!w.what.isEmpty()) add(new Box(S.en() ? "Today: " + S.tv(w.what) : S.t("اليوم %s", w.what), w.whose, room, false));
        Box out = new Box(S.t("طلعنا"), w.off ? S.t("وينطفي التلفزيون") : w.saver ? S.t("وتشتغل شاشة التوقف") : S.t("الله يحفظكم"), room, true);
        out.setOnClickListener(v -> host.gone());
        add(out);
        gone = out;
        gone.setNextFocusUpId(never.getVisibility() == View.VISIBLE ? never.getId() : gone.getId());
        never.setNextFocusDownId(gone.getId());
        if (had) gone.requestFocus();
    }

    private void add(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Math.round(px(TALL) * (1f + (big - 1f) * 0.8f)), 1f);
        if (foot.getChildCount() > 0) p.setMarginStart(px(GAP));
        foot.addView(v, p);
    }

    /** the photo, read on {@code io}; without it the page has its own brown */
    void load(Executor io) {
        final Context app = c.getApplicationContext();
        io.execute(() -> {
            final Bitmap b = IftarScreen.read(app, PHOTO, screenW);
            if (b != null) view.post(() -> { if (!closed) photo.setImageBitmap(b); });
        });
    }

    void close() { closed = true; photo.setImageDrawable(null); }

    void focus() { if (gone != null && !view.hasFocus()) gone.requestFocus(); }

    /** true: the key was this page's. Back puts it away for today, ▲ reaches «ما نبيها» (and {@code above}, what stops an adhan or a dua over it), OK is the button's own */
    boolean key(KeyEvent e, View above) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) host.today(); return true; }
        if (k == KeyEvent.KEYCODE_MENU) return true;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (ok) {
            if (view.findFocus() != null || above != null && above.isFocused()) return false;   // its own button's press
            focus();   // never a press of something under it
            return true;
        }
        if (k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN && k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View now = view.findFocus();
        if (now == null) focus();
        else if (k == KeyEvent.KEYCODE_DPAD_UP) { if (now == gone && never.getVisibility() == View.VISIBLE) never.requestFocus(); else if (above != null) above.requestFocus(); }
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) gone.requestFocus();
        return true;
    }

    // ---------------------------------------------------------------- pieces

    /** the number (or the words at the end), its ink in the middle of its place whatever the font's own air */
    private final class Big extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect box = new Rect();
        private String now = "";

        Big(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            p.setTypeface(display);
            p.setColor(WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setShadowLayer(px(40), 0, px(6), 0x73000000);
        }

        void set(String s, float size) {
            now = s;
            p.setTextSize(px(size));
            float wide = p.measureText(s), room = screenW - px(2 * EDGE);
            if (wide > room) p.setTextSize(p.getTextSize() * room / wide);
            p.getTextBounds(s, 0, s.length(), box);
            invalidate();
        }

        @Override protected void onDraw(Canvas g) { g.drawText(now, getWidth() / 2f, getHeight() / 2f - (box.top + box.bottom) / 2f, p); }
    }

    /** a wide calm box: two words, a large one and a small one under it; the button is white under the focus */
    private final class Box extends LinearLayout {
        private final TextView title, line;
        private final boolean press;

        Box(String name, String words, int room, boolean press) {
            super(c);
            this.press = press;
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER);
            setPadding(px(28), 0, px(28), 0);
            title = text(name, 44, medium, WHITE);
            line = text(words, 28, regular, SOFT);
            for (TextView t : new TextView[] {title, line}) {
                t.setGravity(Gravity.CENTER);
                t.setSingleLine(true);
                t.setIncludeFontPadding(false);
                t.setPadding(0, 0, 0, px(FOOT));   // the dots under a last ي reach out of the line's own height: they are not cut
                t.setEllipsize(TextUtils.TruncateAt.END);
                float now = t.getPaint().measureText(t.getText(), 0, t.length());
                if (now > room) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, t.getTextSize() * Math.max(0.55f, room / now * 0.985f));   // whole words, smaller, before a cut
            }
            addView(title, new LayoutParams(-1, -2));
            LayoutParams under = new LayoutParams(-1, -2);
            under.topMargin = -px(FOOT);
            if (!words.isEmpty()) addView(line, under);
            setContentDescription(words.isEmpty() ? name : name + S.sep() + words);
            setFocusable(press);
            setClickable(press);
            if (press) setId(View.generateViewId());
            dress(false);
        }

        private void dress(boolean has) {
            setBackground(round(has ? WHITE : GLASS, has ? 0 : GLASS_LINE));
            title.setTextColor(has ? INK : WHITE);
            line.setTextColor(has ? INK_SOFT : SOFT);
        }

        @Override protected void onFocusChanged(boolean has, int dir, Rect from) {
            super.onFocusChanged(has, dir, from);
            if (!press) return;
            dress(has);
            if (has && never.getVisibility() == VISIBLE) never.setFocusable(true);   // the button had it: ▲ reaches «ما نبيها» from now on
        }
    }

    private GradientDrawable round(int color, int line) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(GlassStyle.lit(color, line));   // no line round it: its light goes into the fill
        d.setCornerRadius(px(28));
        return d;
    }

    private TextView text(String s, float size, Typeface face, int color) {
        TextView t = new WordsText(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * big);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    private FrameLayout.LayoutParams at(int w, int h, int gravity, int edge, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w > 0 ? px(w) : w, h > 0 ? px(h) : h, gravity);
        p.leftMargin = p.rightMargin = px(edge);
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = px(top); else p.topMargin = px(top);
        return p;
    }

    private int px(float v) { return CouchPlan.px(v, screenH); }
}
