package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.GregorianCalendar;

/**
 * 4.4 the safety net (SaverNet): what stands on the screensaver when our page cannot: the time and the date over one night photo of ours (PhotoGround: a small copy that comes with the app,
 * or its dark colours alone), drawn by Android itself with no web page. Once a minute it is drawn again, in another place (SaverNetRule.shift), and the photo behind it moves a little the
 * other way, so nothing burns in. The city's zone, the 24-hour clock, the digits and the language are the person's; a setting that cannot be read gives the TV's own.
 */
final class PlainClock extends FrameLayout {
    /** px of 1080, as approved (24 Dec 2026): the digits' size, the date's, how much higher than the middle of the screen their box stands, and how much closer than its own line the date comes */
    private static final float TIME = 340, DATE = 44, UP = 184, NEAR = 21;
    /** the photo is this much larger than the screen, and moves by a third of what the clock does */
    private static final float LARGER = 1.05f, SLOW = -1 / 300f;

    private final PhotoGround ground;
    private final LinearLayout words;
    private final TextView time, date;
    private final Runnable tick = this::draw;

    PlainClock(Context c) {
        super(c);
        try { S.init(c); } catch (RuntimeException ignored) { /* the Arabic words */ }
        ground = PhotoGround.night(c, "saver", null);
        setBackground(ground);
        words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_HORIZONTAL);
        float k = c.getResources().getDisplayMetrics().heightPixels / 1080f;
        time = line(TIME * k, "ThmanyahDisplay-Bold", 40 * k);
        date = line(DATE * k, "Thmanyah-Regular", 16 * k);
        LayoutParams p = new LayoutParams(-2, -2, Gravity.CENTER);
        p.bottomMargin = Math.round(UP * k);
        ((LinearLayout.LayoutParams) date.getLayoutParams()).topMargin = -Math.round(NEAR * k);
        addView(words, p);
    }

    private TextView line(float px, String font, float shadow) {
        TextView t = px > 200 ? new Drawn(getContext()) : new TextView(getContext());
        t.setTextColor(0xFFFFFDF6);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setTextDirection(Dir.text());
        t.setShadowLayer(shadow, 0, shadow / 7, 0x73000000);
        t.setPadding(Math.round(shadow), 0, Math.round(shadow), 0);
        try { t.setTypeface(Typeface.createFromAsset(getContext().getAssets(), "fonts/" + font + ".otf")); } catch (RuntimeException ignored) { /* the TV's own */ }
        words.addView(t, new LinearLayout.LayoutParams(-2, -2));
        return t;
    }

    /**
     * R-1124: words of over 256 px, drawn once a minute by the CPU into a picture of their own box, which the GPU only copies: a letter that large is a path to it, and Android 8 and 9 cut
     * a path in triangles, whose thin lines crossed the digits.
     */
    private static final class Drawn extends TextView {
        private Bitmap done;
        private String of = "";

        Drawn(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            int x = getScrollX(), y = getScrollY();   // one line of Arabic is laid out far to the right and scrolled to
            String now = getText() + "/" + getWidth() + "x" + getHeight() + "/" + x + "," + y;
            if (done == null || !now.equals(of)) {
                of = now;
                try {
                    done = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas own = new Canvas(done);
                    own.translate(-x, -y);
                    super.onDraw(own);
                } catch (RuntimeException | OutOfMemoryError e) { done = null; }
            }
            if (done == null) super.onDraw(c); else c.drawBitmap(done, x, y, null);
        }
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); ground.setVisible(true, false); draw(); }

    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); ground.setVisible(false, false); super.onDetachedFromWindow(); }

    private void draw() {
        removeCallbacks(tick);
        long now = System.currentTimeMillis();
        Calendar k = new GregorianCalendar();   // the TV's zone, until the city's is read
        boolean h24 = false, latin = false;
        try {
            Prefs p = new Prefs(getContext());
            h24 = p.clock24();
            latin = DigitsText.isLatin(p.digits());
            k.setTimeZone(ZoneFix.zone(p.cityTz()));
        } catch (RuntimeException ignored) { }
        k.setTimeInMillis(now);
        int h = k.get(Calendar.HOUR_OF_DAY), h12 = h % 12 == 0 ? 12 : h % 12, m = k.get(Calendar.MINUTE);
        time.setText(DigitsText.convert(String.format(java.util.Locale.ROOT, h24 ? "%02d:%02d" : "%d:%02d", h24 ? h : h12, m), latin));
        date.setText(DigitsText.convert(S.en() ? day("EEEE d MMMM", java.util.Locale.ENGLISH, k) : day("EEEE d ", new java.util.Locale("ar"), k) + CountdownText.MONTHS[k.get(Calendar.MONTH)], latin));
        int[] at = SaverNetRule.shift(now / 60_000);
        words.setTranslationX(getResources().getDisplayMetrics().widthPixels * at[0] / 100f);
        words.setTranslationY(getResources().getDisplayMetrics().heightPixels * at[1] / 100f);
        ground.shift(at[0] * SLOW, at[1] * SLOW, LARGER);
        postDelayed(tick, 60_000 - now % 60_000 + 50);
    }

    private static String day(String pattern, java.util.Locale l, Calendar at) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(pattern, l);
        f.setTimeZone(at.getTimeZone());
        return f.format(at.getTime());
    }
}
