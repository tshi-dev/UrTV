package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «الملعب»'s top line (the owner's picture, 26 Dec): the greeting with the weather at the start, the next prayer small and quiet beside it (that home had it
 * before), the clock at the end; the quick buttons stand beside the clock (MainActivity.sportTop). On the line of the buttons, over the page's cards. No focus, nothing asked for: the words are the home's own.
 */
final class SportTop {
    static final int WORDS = 32, CLOCK = 60, GAP = 44, BY_CLOCK = 40, OVER = 20;   // px of 1080

    /** the greeting's line and the clock, in the header */
    final LinearLayout line;
    final TextView words, prayer, clock;
    private final FrameLayout header;
    private final PillBar bar;
    private String[] ways = {""};   // the words, each shorter than the one before
    private String pray = "";

    SportTop(Activity a, FrameLayout header, PillBar bar, int high, Typeface regular, Typeface medium) {
        this.header = header;
        this.bar = bar;
        int sh = a.getResources().getDisplayMetrics().heightPixels;
        float big = CouchHome.big(a.getResources().getConfiguration().fontScale);
        words = text(a, regular, CouchPlan.px(WORDS, sh) * big);
        prayer = text(a, regular, CouchPlan.px(WORDS, sh) * big);
        clock = text(a, medium, CouchPlan.px(CLOCK, sh) * big);
        words.setEllipsize(TextUtils.TruncateAt.END);
        line = new LinearLayout(a);
        line.setLayoutDirection(Dir.layout());
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(words, new LinearLayout.LayoutParams(-2, -1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -1);
        p.setMarginStart(CouchPlan.px(GAP, sh));
        line.addView(prayer, p);
        int over = CouchPlan.px(OVER, sh);   // taller than the buttons by as much above and below: the م of the time hangs under its line, and a view cuts what it does not hold
        for (View v : new View[] {line, clock}) {
            FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(-2, high + 2 * over, (v == line ? Dir.start() : Dir.end()) | Gravity.TOP);
            f.topMargin = -over;
            header.addView(v, f);
        }
        gap = CouchPlan.px(BY_CLOCK, sh);
        clock.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol) v.post(this::place); });
        bar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol && bar.closed()) v.post(this::place); });
        bar.beside(line);
    }

    private final int gap;
    private boolean gone;

    private static TextView text(Activity a, Typeface t, float px) {
        TextView v = new TextView(a);
        v.setTypeface(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        v.setSingleLine(true);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    /** the minute: the time with its ص or م, the greeting, the weather ({the temperature, a short word, the city}; null: off, not known or too old) */
    void tick(CharSequence time, CharSequence half, CharSequence greeting, String[] w) {
        set(clock, half.length() == 0 ? time.toString() : time + "\u00A0" + half);
        ways = ways(greeting.toString(), w);
        place();
    }

    /** the next prayer and its time («العشاء ٦:٤٥ م»); "" when it is not known or its part is off */
    void prayer(String p) { pray = p == null ? "" : p; place(); }

    static String[] ways(String hello, String[] w) {
        if (w == null || w[0].isEmpty()) return new String[] {hello};
        String sky = w[1].isEmpty() ? w[0] : w[0] + " " + w[1];
        return w[2].isEmpty() ? new String[] {S.t("%s، %s", hello, sky), sky, hello} : new String[] {S.t("%s، %s في %s", hello, sky, w[2]), S.t("%s، %s", hello, sky), sky};
    }

    /** the buttons beside the clock, and the longest words that stand between the line's start and them: with the prayer, else a step shorter, and last without it */
    private void place() {
        if (gone) return;
        int by = clock.getWidth() == 0 ? Math.round(clock.getPaint().measureText(clock.getText().toString())) : clock.getWidth();
        FrameLayout.LayoutParams b = (FrameLayout.LayoutParams) bar.getLayoutParams();
        if (b.getMarginEnd() != by + gap) { b.setMarginEnd(by + gap); bar.setLayoutParams(b); }
        int room = header.getWidth() - by - gap - (bar.closed() ? closed = bar.getWidth() : closed) - gap, at = 0;
        float with = pray.isEmpty() ? 0 : prayer.getPaint().measureText(pray) + ((LinearLayout.LayoutParams) prayer.getLayoutParams()).getMarginStart() + 2;
        if (header.getWidth() == 0) room = Integer.MAX_VALUE;
        while (at < ways.length - 1 && words.getPaint().measureText(ways[at]) + with > room) at++;
        boolean say = with > 0 && words.getPaint().measureText(ways[at]) + with <= room;
        set(words, ways[at]);
        set(prayer, pray);
        int seen = say ? View.VISIBLE : View.GONE;
        if (prayer.getVisibility() != seen) prayer.setVisibility(seen);
        int most = room == Integer.MAX_VALUE ? room : Math.max(0, room);
        if (words.getMaxWidth() != most) words.setMaxWidth(most);
    }

    private int closed;

    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    void ink(int text, int soft, int shadow, float blur, float down) {
        clock.setTextColor(text);
        words.setTextColor(text);
        prayer.setTextColor(soft);
        for (TextView t : new TextView[] {clock, words, prayer}) t.setShadowLayer(blur, 0, down, shadow);
    }

    /** the home is another one: the buttons go back to the line's end */
    void remove(int end) {
        gone = true;
        bar.leave(line);
        FrameLayout.LayoutParams b = (FrameLayout.LayoutParams) bar.getLayoutParams();
        b.setMarginEnd(end);
        bar.setLayoutParams(b);
        header.removeView(line);
        header.removeView(clock);
    }
}
