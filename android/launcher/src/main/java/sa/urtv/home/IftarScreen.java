package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executor;

/**
 * 4.5 «رمضان في البيت» (the approved picture, 24 Dec 2026): the iftar's countdown over the whole screen. Every second only Count draws, in a box whose size never changes:
 * no layout, no shadow, no animation. IftarHome says when it is up and what it says; the settings page draws the same screen small.
 */
final class IftarScreen {
    private static final String PHOTO = "night/uqAUg1zvMXQ.jpg";
    private static final int EDGE = 110, GAP = 28, WHITE = 0xFFFFFDF6, SOFT = 0xB8FFFDF6, GOLD = 0xFFEBC77F, GLASS = 0x9E121316, GLASS_LINE = 0x1FFFFFFF, INK = 0xFF17150F, INK_SOFT = 0xFF5B5545;
    /** the digits' height, and in the last minute, when they are alone */
    private static final float SIZE = 300, LAST_SIZE = 400;

    final FrameLayout view;
    final View wird;   // the box that opens the listening page
    private final Context c;
    private final int w, h;
    private final float big;   // the TV's large font, 1 to 1.3
    private final Typeface display, medium, regular;
    private final ImageView photo;
    private final TextView date, place, label, line, words, hint;
    private final Count digits;
    private final LinearLayout foot;
    private final TextView[] names = new TextView[3], values = new TextView[3];
    private int phase = -1;
    private boolean closed;

    IftarScreen(Context c, int w, int h, Typeface display, Typeface medium, Typeface regular) {
        this.c = c;
        this.w = w;
        this.h = h;
        this.display = display;
        this.medium = medium;
        this.regular = regular;
        big = Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
        view = new FrameLayout(c);
        view.setLayoutDirection(Dir.layout());
        view.setBackgroundColor(0xFF070B16);   // never see-through: the home is under it
        view.setClickable(true);   // a finger or a mouse does not reach the home under it
        view.setFocusable(false);
        photo = new ImageView(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(c);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x40040814, 0x1A040814, 0xBF03050A}));
        view.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        date = text(40, medium, WHITE);
        place = text(40, regular, SOFT);
        hint = text(32, regular, SOFT);
        hint.setGravity(Gravity.CENTER);
        hint.setText(S.t("زر الرجوع يقفلها"));
        hint.setVisibility(View.INVISIBLE);
        view.addView(date, at(-2, Dir.start() | Gravity.TOP, 72));
        view.addView(place, at(-2, Dir.end() | Gravity.TOP, 72));
        view.addView(hint, at(-2, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 79));

        label = text(52, medium, GOLD);
        label.setGravity(Gravity.CENTER);
        view.addView(label, at(-1, Gravity.TOP, 290 - Math.round(93 * (big - 1f))));   // with the large font the words over and under the digits are taller: they start higher
        digits = new Count(c);
        FrameLayout.LayoutParams dp = at(-1, Gravity.TOP, 350);
        dp.height = px(LAST_SIZE);
        view.addView(digits, dp);
        line = text(42, regular, SOFT);
        line.setGravity(Gravity.CENTER);
        view.addView(line, at(-1, Gravity.TOP, 722 - Math.round(127 * (big - 1f))));
        words = text(150, display, WHITE);
        words.setGravity(Gravity.CENTER);
        words.setVisibility(View.INVISIBLE);
        view.addView(words, at(-1, Gravity.CENTER_VERTICAL, 0));

        foot = new LinearLayout(c);
        foot.setLayoutDirection(Dir.layout());
        foot.setBaselineAligned(false);
        View last = null;
        for (int i = 0; i < 3; i++) {
            LinearLayout box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutDirection(Dir.layout());
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setPadding(px(38), px(big > 1.05f ? 18 : 24), px(38), px(big > 1.05f ? 4 : 10));   // the font has its own air under its words
            box.setBackground(round(GLASS, GLASS_LINE));
            names[i] = text(30, medium, GOLD);
            values[i] = text(54, medium, WHITE);
            values[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, px(54) * valueBig());
            for (TextView t : new TextView[] {names[i], values[i]}) t.setMaxLines(1);
            box.addView(names[i], new LinearLayout.LayoutParams(-1, -2));
            box.addView(values[i], new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);   // the three as tall as the tallest: a smaller word leaves its box as it is
            if (i > 0) lp.setMarginStart(px(GAP));
            foot.addView(box, lp);
            last = box;
        }
        wird = last;
        view.addView(foot, at(-1, Gravity.BOTTOM, big > 1.05f ? 60 : 78));
    }

    /** the boxes' large words are large already: the TV's large font makes them a little larger, not all of it, so the digits keep their room */
    private float valueBig() { return Math.min(big, 1.15f); }

    void top(String day, String city) { set(date, day); set(place, city); }

    /** what is counted and said now; a change of the phase alone moves anything but the digits */
    void show(int phase, String label, String line, String[][] boxes) {
        boolean after = phase == IftarPlan.AFTER, alone = after || phase == IftarPlan.LAST;
        for (int i = 0; i < 3; i++) {
            set(names[i], boxes[i][0]);
            if (set(values[i], boxes[i][1])) fit(values[i], (w - px(2 * EDGE + 2 * GAP)) / 3 - px(80), px(54) * valueBig());
        }
        wird.setContentDescription(boxes[2][0] + S.sep() + boxes[2][1]);
        if (set(after ? words : this.label, label) && after) fit(words, w * 43 / 100, px(150));   // a longer line than the Arabic is smaller, and stays clear of the man on the photo
        set(this.line, line);
        if (this.phase == phase) return;
        this.phase = phase;
        this.label.setTranslationY(phase == IftarPlan.LAST ? -px(18) : 0);   // the last seconds are taller, and there is no box under them
        this.line.setTranslationY(phase == IftarPlan.LAST ? px(127 * (big - 1f)) : 0);
        this.label.setVisibility(after ? View.INVISIBLE : View.VISIBLE);
        digits.setVisibility(after ? View.INVISIBLE : View.VISIBLE);
        this.line.setVisibility(after ? View.INVISIBLE : View.VISIBLE);
        words.setVisibility(after ? View.VISIBLE : View.INVISIBLE);
        foot.setVisibility(alone ? View.INVISIBLE : View.VISIBLE);
        view.setContentDescription(after ? label : label + S.sep() + line);
        if (alone) wird(false);
    }

    /** the seconds left; the only thing that changes from second to second */
    void left(int left) { digits.set(DigitsText.convert(IftarPlan.digits(left, phase == IftarPlan.LAST), Digits.latin()), phase == IftarPlan.LAST ? LAST_SIZE : SIZE); }

    boolean chosen() { return hint.getVisibility() == View.VISIBLE && wird.isSelected(); }

    /** an arrow: «ورد اليوم» turns white (OK opens it), and the way out is said */
    void choose(boolean canOpen) {
        hint.setVisibility(View.VISIBLE);
        wird(canOpen && foot.getVisibility() == View.VISIBLE);
    }

    private void wird(boolean on) {
        if (wird.isSelected() == on) return;
        wird.setSelected(on);
        wird.setBackground(on ? round(WHITE, 0) : round(GLASS, GLASS_LINE));
        names[2].setTextColor(on ? INK_SOFT : GOLD);
        values[2].setTextColor(on ? INK : WHITE);
    }

    /** the night's photo, read on {@code io}: small on a TV with little memory; without it the dark blue page */
    void load(Executor io) {
        final Context app = c.getApplicationContext();
        final int wide = w;
        io.execute(() -> {
            final Bitmap b = read(app, PHOTO, wide);
            if (b != null) view.post(() -> { if (!closed) photo.setImageBitmap(b); });
        });
    }

    /** one of our photos for a whole page (SchoolScreen's too): on the caller's thread, smaller on a TV with little memory; null: the page's own colour */
    static Bitmap read(Context c, String photo, int wide) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getAssets().open(photo)) { BitmapFactory.decodeStream(in, null, o); } catch (IOException | RuntimeException e) { return null; }
        boolean tight = Ram.tight(c);
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= (tight ? wide / 2 : wide)) o.inSampleSize *= 2;
        if (tight) o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (InputStream in = c.getAssets().open(photo)) { return BitmapFactory.decodeStream(in, null, o); }
        catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    void close() { closed = true; photo.setImageDrawable(null); }

    // ---------------------------------------------------------------- the digits

    /** «٠٤:١٢»: each digit in its own place of one width, so nothing beside the one that changed moves; its box is asked for its size once */
    private final class Count extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect box = new Rect();
        private String now = "";
        private float size = -1, cell, base, colon;

        Count(Context c) { super(c); paint.setTypeface(display); }

        void set(String s, float size) {
            if (s.equals(now) && size == this.size) return;
            now = s;
            if (size != this.size) measure(size);
            invalidate();
        }

        private void measure(float size) {
            this.size = size;
            paint.setTextSize(px(size));
            cell = 0;
            String all = DigitsText.convert("0123456789", Digits.latin());
            for (int i = 0; i < 10; i++) cell = Math.max(cell, paint.measureText(all, i, i + 1));
            cell *= 0.945f;   // the widest figure's ink, not the air beside it
            paint.getTextBounds(all, 0, 10, box);
            base = -(box.top + box.bottom) / 2f;
            paint.setTextSize(px(size * 0.63f));
            colon = paint.measureText(":") + px(26);
        }

        @Override protected void onDraw(Canvas canvas) {
            int n = now.length(), at = now.indexOf(':');
            float x = (getWidth() - (at < 0 ? n * cell : (n - 1) * cell + colon)) / 2f, y = getHeight() / 2f + base;
            for (int i = 0; i < n; i++) {
                boolean dots = i == at;
                paint.setTextSize(px(dots ? size * 0.63f : size));
                paint.setColor(dots ? GOLD : WHITE);
                float wide = dots ? colon : cell;
                canvas.drawText(now, i, i + 1, x + (wide - paint.measureText(now, i, i + 1)) / 2f, dots ? y - px(size * 0.185f) : y, paint);
                x += wide;
            }
        }
    }

    // ---------------------------------------------------------------- pieces

    private static boolean set(TextView t, String s) {
        if (TextUtils.equals(t.getText(), s)) return false;
        t.setText(s);
        return true;
    }

    /** one line in {@code wide}: smaller when these words need it (the large font, English) */
    private static void fit(TextView t, int wide, float size) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float now = t.getPaint().measureText(t.getText(), 0, t.length());
        if (now > wide) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * wide / now * 0.985f);
    }

    private GradientDrawable round(int color, int line) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(GlassStyle.lit(color, line));   // no line round it: its light goes into the fill
        d.setCornerRadius(px(26));
        return d;
    }

    private TextView text(float size, Typeface face, int color) {
        TextView t = new WordsText(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * (size > 100 ? 1f : big));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    private FrameLayout.LayoutParams at(int wide, int gravity, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(wide, -2, gravity);
        p.leftMargin = p.rightMargin = px(EDGE);
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = px(top); else p.topMargin = px(top);
        return p;
    }

    private int px(float v) { return CouchPlan.px(v, h); }
}
