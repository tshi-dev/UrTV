package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.GregorianCalendar;

/**
 * 4.4 the safety net (SaverNet): what stands on the screensaver when our page cannot: the time and the date on black, drawn by Android itself with no web page. Once a
 * minute it is drawn again, in another place (SaverNetRule.shift), so nothing burns in. The city's zone, the 24-hour clock, the digits and the language are the
 * person's; a setting that cannot be read gives the TV's own.
 */
final class PlainClock extends FrameLayout {
    static final String[] DAYS = {S.n("الأحد، %s"), S.n("الاثنين، %s"), S.n("الثلاثاء، %s"), S.n("الأربعاء، %s"), S.n("الخميس، %s"), S.n("الجمعة، %s"), S.n("السبت، %s")};

    private final LinearLayout words;
    private final TextView time, date;
    private final Runnable tick = this::draw;

    PlainClock(Context c) {
        super(c);
        try { S.init(c); } catch (RuntimeException ignored) { /* the Arabic words */ }
        setBackgroundColor(Color.BLACK);
        words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_HORIZONTAL);
        int h = c.getResources().getDisplayMetrics().heightPixels;
        time = line(0xFFF6EFE0, h * 0.24f, "ThmanyahDisplay-Bold");
        date = line(0xFFC3B8A2, h * 0.05f, "Thmanyah-Regular");
        addView(words, new LayoutParams(-2, -2, Gravity.CENTER));
    }

    private TextView line(int color, float px, String font) {
        TextView t = new TextView(getContext());
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        t.setSingleLine(true);
        t.setTextDirection(Dir.text());
        try { t.setTypeface(Typeface.createFromAsset(getContext().getAssets(), "fonts/" + font + ".otf")); } catch (RuntimeException ignored) { /* the TV's own */ }
        words.addView(t, new LinearLayout.LayoutParams(-2, -2));
        return t;
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); draw(); }

    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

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
        String clock = String.format(java.util.Locale.ROOT, h24 ? "%02d:%02d" : "%d:%02d", h24 ? h : h12, m);
        SpannableString shown = new SpannableString(DigitsText.convert(h24 ? clock : clock + " " + (h < 12 ? S.t("ص") : S.t("م")), latin));
        shown.setSpan(new RelativeSizeSpan(0.3f), clock.length(), shown.length(), 0);
        time.setText(shown);
        String day = S.tv("%s " + CountdownText.MONTHS[k.get(Calendar.MONTH)] + " %s", k.get(Calendar.DAY_OF_MONTH), k.get(Calendar.YEAR));
        date.setText(DigitsText.convert(S.tv(DAYS[k.get(Calendar.DAY_OF_WEEK) - 1], day), latin));
        int[] at = SaverNetRule.shift(now / 60_000);
        words.setTranslationX(getResources().getDisplayMetrics().widthPixels * at[0] / 100f);
        words.setTranslationY(getResources().getDisplayMetrics().heightPixels * at[1] / 100f);
        postDelayed(tick, 60_000 - now % 60_000 + 50);
    }
}
