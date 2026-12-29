package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 4.4 the look «كنبة» on the home (docs/design/LAYOUT.md §10): what MainActivity hands over while the layout is couch, and takes back when it is not. The backdrop
 * and the clock are CouchStage's, the glass CouchGlass's, the numbers CouchPlan's; here are the date over the clock, the greeting, the glass under the cards and
 * the notice as a card of the row. Nothing of it exists in the other looks.
 */
final class CouchHome {
    /** what MainActivity does for it */
    interface Host { void photos(boolean wanted); void digitsMoved(); int cards(); void rowChanged();
        /** R-1421: what the page's crests stand on */ void ground(View host, CardGlass glass, float[][] cards); }

    final CouchStage stage;
    /** where the cards are (CouchPlan.PLACES) and how far the clock stands from the middle for it: this home was built for them (MainActivity builds it again for others) */
    final String place;
    final int aside;
    /** R-1561: what the person chose for this look (RoomPlan); the bar's own choices may change while this home stands */
    RoomPlan room;
    final CouchGlass glass;
    final CouchShade shade = new CouchShade();   // over the photo, under the words: the scrim's background
    private final Activity a;
    private final FrameLayout hero, backdrop;
    private final Host host;
    private final int sw, sh;
    final TextView date;
    private final TextView hello;
    private final Cards cards;
    private boolean light;
    // the notice (the city's question and the others) while it is a card of the row: what it was before
    private LinearLayout notice;
    private ViewGroup noticeHome;
    private int[] noticePad;
    private ViewGroup.LayoutParams noticeWas;

    CouchHome(Activity a, FrameLayout hero, FrameLayout backdrop, int over, Typeface digits, Typeface regular, Typeface medium, String place, int aside, RoomPlan room, Host host) {
        this.place = place;
        this.room = room;
        this.aside = aside;
        this.a = a;
        this.hero = hero;
        this.backdrop = backdrop;
        this.host = host;
        Resources r = a.getResources();
        sw = r.getDisplayMetrics().widthPixels;
        sh = r.getDisplayMetrics().heightPixels;
        glass = new CouchGlass(Ram.low(a));
        stage = new CouchStage(a, Ram.tier(a), digits, new CouchStage.Home() {
            @Override public void glass(CouchGlass.Baked b, long ms) { glass.scene(b, ms); shade.set(b.tint, b.top, ms); ink(b.dark, b.night, ms); }
            @Override public void photos(boolean wanted) { host.photos(wanted); }
            @Override public void moved() { host.digitsMoved(); }
        }, aside, room.natural);
        glass.bar = room.glass;
        backdrop.addView(stage, over, new FrameLayout.LayoutParams(-1, -1));
        cards = new Cards(a);
        glass.made = cards::tell;
        hero.addView(cards, 0, new FrameLayout.LayoutParams(-1, -1));
        date = line(room.natural ? medium : regular, 0xFFFFFFFF);
        date.setGravity(Gravity.CENTER);
        hero.addView(date, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        date.setTranslationX(px(aside));
        hello = line(room.natural ? regular : medium, 0xEBFFFFFF);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | (room.natural ? Gravity.CENTER_HORIZONTAL : Dir.start()));
        if (room.natural) hello.setTranslationX(px(aside)); else hp.leftMargin = hp.rightMargin = px(CouchPlan.SIDE);
        hero.addView(hello, hp);
        words();
    }

    private int px(float v) { return CouchPlan.px(v, sh); }

    private TextView line(Typeface t, int color) {
        TextView v = new TextView(a);
        v.setTypeface(t);
        v.setTextColor(color);
        v.setSingleLine(true);
        v.setIncludeFontPadding(false);
        v.setShadowLayer(px(12), 0, px(2), 0x73000000);
        return v;
    }

    private boolean darkInk, nightInk;
    private android.animation.ValueAnimator inking;

    /** the date and the greeting: white, or dark over a pale sky, whichever reads (CouchPlan.top measured it on this photo); they turn as the scenes fade */
    private void ink(boolean dark, boolean night, long ms) {
        if (dark == darkInk && night == nightInk) return;
        darkInk = dark;
        nightInk = night;   // 4.4 «صور ليلية»: the soft white, turning with its photo
        if (inking != null) inking.cancel();
        inking = android.animation.ValueAnimator.ofObject(new android.animation.ArgbEvaluator(), date.getCurrentTextColor(), dark ? 0xFF000000 | CouchPlan.INK : night ? NightPics.INK : 0xFFFFFFFF);
        inking.setDuration(Math.max(0, ms));
        inking.addUpdateListener(v -> { int c = (int) v.getAnimatedValue(); date.setTextColor(c); hello.setTextColor(dark ? c : c & 0xEBFFFFFF); if (net != null && netInk == 0) net.setColorFilter(hello.getCurrentTextColor()); });
        inking.start();
        for (TextView v : new TextView[] {date, hello}) v.setShadowLayer(px(12), 0, dark ? 0 : px(2), dark ? 0x66FFFFFF : 0x73000000);
    }

    /** the TV's large font: the words at the top a step larger, never into the digits or each other */
    static float big(float fontScale) { return Math.max(1f, Math.min(1.15f, fontScale)); }

    /** the date in the middle and the greeting beside it, each on its line: both whole, whatever their length (the greeting may carry a name) */
    private void words() {
        float k = big(a.getResources().getConfiguration().fontScale);
        if (room.natural) {   // R-1561: the two in the middle, the greeting over the date, both clear of the one button
            boolean both = hello.getVisibility() == View.VISIBLE && hello.length() > 0;
            for (TextView v : new TextView[] {hello, date}) {
                v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(RoomPlan.WORDS) * k);
                fit(v, sw - 2 * px(RoomPlan.SIDE + RoomPlan.BUTTON + 40 + Math.abs(aside)));
                middle(v, Math.round(RoomPlan.WORDS_MID + (!both ? 0 : (v == date ? 0.5f : -0.5f) * RoomPlan.WORDS_PITCH * k)));
            }
            return;
        }
        date.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(CouchPlan.DATE) * k);
        hello.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(CouchPlan.HELLO) * k);
        fit(date, sw - 2 * px(CouchPlan.SIDE + CouchPlan.BUTTON + 40 + Math.abs(aside)));
        float dw = date.getPaint().measureText(date.getText().toString());
        fit(hello, Math.round(sw / 2f + px(Math.abs(aside)) - dw / 2f - px(CouchPlan.SIDE + 40)));   // (the date never stands nearer to it than the middle)
        middle(date, CouchPlan.DATE_TOP + CouchPlan.DATE / 2);
        middle(hello, CouchPlan.HELLO_TOP + 1 + CouchPlan.HELLO / 2);
    }

    /** the word's middle on the line at {@code y} (px of 1080), at any size */
    private void middle(TextView v, int y) {
        v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) v.getLayoutParams();
        int top = Math.max(px(8), px(y) - v.getMeasuredHeight() / 2);
        if (p.topMargin != top) { p.topMargin = top; v.setLayoutParams(p); }
    }

    /** smaller until it fits, to two thirds at most; then it ends with a dot */
    private static void fit(TextView v, int room) {
        float w = v.getPaint().measureText(v.getText().toString());
        if (w > room && room > 0) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * Math.max(0.66f, room / w));
        v.setMaxWidth(room > 0 ? room : Integer.MAX_VALUE);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
    }

    // ---- «الوضع البسيط»: the lines the person kept (MainActivity.updateSimpleLines)

    private String day = "", shortDay = "", after = "";
    private TextView match;

    /** the next prayer and the weather go on after the day in its own line, the team's match is one small glass line over the apps; null: not there */
    void lines(String prayer, String weather, String game) {
        String more = room.line ? SimpleLines.after(weather, prayer) : SimpleLines.after(prayer, weather);   // R-1561: the weather first, as approved
        if (!more.equals(after)) { after = more; say(); }
        if (game == null || game.isEmpty()) { if (match != null) match.setVisibility(View.GONE); return; }
        if (match == null) {
            match = line(hello.getTypeface(), 0xFFFFFFFF);
            match.setGravity(Gravity.CENTER);
            match.setShadowLayer(0, 0, 0, 0);
            match.setPadding(px(30), 0, px(30), 0);
            match.setBackground(glass.pane(match, CouchPlan.CARD, px(CouchPlan.LINE_H / 2f)));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, px(CouchPlan.LINE_H), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            p.bottomMargin = px(CouchPlan.CARD_BOTTOM + 12);
            hero.addView(match, p);
        }
        match.setText(game);
        match.setTextColor(CouchPlan.ink(GlassStyle.cardsLight(light)));
        match.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(CouchPlan.LINE) * big(a.getResources().getConfiguration().fontScale));
        fit(match, sw - 2 * px(CouchPlan.SIDE));
        match.setVisibility(View.VISIBLE);
    }

    private android.widget.ImageView net;
    private int netInk;

    /** «الوضع البسيط»: the Wi-Fi mark at the start edge, after the greeting when that was kept too; {@code ink} 0: the greeting's own; {@code d} null: not there */
    void net(android.graphics.drawable.Drawable d, int ink) {
        if (d == null) { if (net != null) net.setVisibility(View.GONE); return; }
        int size = px(CouchPlan.HELLO + 8);
        netInk = ink;
        if (net == null) {
            net = new android.widget.ImageView(a);
            net.setContentDescription(S.t("الاتصال بالشبكة"));
            hero.addView(net, new FrameLayout.LayoutParams(size, size, Dir.start() | Gravity.TOP));
        }
        net.setImageDrawable(d.getConstantState() == null ? d : d.getConstantState().newDrawable(a.getResources()).mutate());
        net.setColorFilter(ink != 0 ? ink : hello.getCurrentTextColor());
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) net.getLayoutParams();
        hello.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        p.leftMargin = p.rightMargin = px(CouchPlan.SIDE) + (hello.getVisibility() == View.VISIBLE ? hello.getMeasuredWidth() + px(16) : 0);
        p.topMargin = px(CouchPlan.HELLO_TOP + 1 + CouchPlan.HELLO / 2f) - size / 2;
        net.setLayoutParams(p);
        net.setVisibility(View.VISIBLE);
    }

    boolean matchShown() { return match != null && match.getVisibility() == View.VISIBLE; }

    private void say() { date.setText(line()); words(); }
    /** the day with what goes on after it; R-1561: beside the weather and the prayer it is the short one, with no Hijri date */
    private String line() { return (room.line && !after.isEmpty() ? shortDay : day) + after; }

    /** the minute: the clock ({@code face}: AdhanBar.clock, its digits or its hands; {@code time}: as it is read aloud), the date over them, the greeting */
    void tick(CharSequence time, CharSequence face, CharSequence day, CharSequence shortDay, CharSequence greeting, boolean greetingShown) {
        stage.setTime(face);
        CharSequence g = greeting == null ? "" : greeting;
        this.day = day.toString();
        this.shortDay = shortDay.toString();
        int seen = greetingShown && g.length() > 0 ? View.VISIBLE : View.GONE;
        boolean same = line().contentEquals(date.getText()) && g.toString().contentEquals(hello.getText()) && seen == hello.getVisibility();
        date.setText(line());
        hello.setText(g);
        date.setContentDescription(time + "، " + line());   // the big clock is a picture: a screen reader hears the time with the date
        hello.setVisibility(seen);
        if (!same) words();
    }

    /** light: the same picture with lighter glass, dark words on it; the photo, the clock and the words over it stay as they are */
    void light(boolean on) {
        light = on;
        glass.light(on);
        if (match != null) match.setTextColor(CouchPlan.ink(GlassStyle.cardsLight(on)));
        if (notice != null) paintNotice();
    }

    boolean light() { return light; }

    void shutdown() {
        noticeOut();
        still();
        stage.shutdown();
        backdrop.removeView(stage);
        hero.removeView(cards);
        hero.removeView(date);
        if (match != null) hero.removeView(match);
        hero.removeView(hello);
        if (net != null) hero.removeView(net);
    }

    /** the page is down at the rows of apps (R-777), or back up */
    void away(boolean on, long ms) { stage.away(on, ms); }

    /** what stands over the rows on the page, {top, bottom} on the first screen: the cards' glass and the tray */
    int[][] over() {
        int[][] o = new int[cards.at.length + 1][];
        for (int i = 0; i < cards.at.length; i++) o[i] = new int[] {px(cards.at[i][1]), px(cards.at[i][1] + cards.at[i][3])};
        o[cards.at.length] = new int[] {sh - px(room.trayBottom() + room.trayH()), sh - px(room.trayBottom())};
        return o;
    }

    /** the home goes behind an app: no timer, no fade; the photo of now is kept for the other screens' and the settings' glass (GlassSource) */
    void stop() {
        stage.stop();
        still();
        stage.keepForSettings();
    }

    /** for HomeSnapshot: the scene (or the photo) with its clock is whole and no fade of it, of the glass, the shade or the words is on its way */
    boolean settled() { return stage.settled() && glass.settled() && shade.settled() && (inking == null || !inking.isRunning()); }

    private void still() { glass.still(); shade.still(); if (inking != null) inking.end(); }

    // ---------------------------------------------------------------- the row of cards

    private boolean noticeOn() { return notice != null && notice.getVisibility() == View.VISIBLE; }

    private int page() { return CouchPlan.pageCards(place, host.cards(), noticeOn()); }

    /** the tray's own width follows the cards that stand on it (CouchPlan.over, tray) */
    int cardsInRow() { return CouchPlan.over(place, page(), noticeOn()); }

    /** the page's box, as HomeCard places it: {width, height, its distance from the bottom, its left}; the notice has the last place of a row */
    int[] pageBox() {
        int[] b = CouchPlan.page(place, page(), noticeOn(), Dir.rtl());
        return new int[] {px(b[0] + b[2]) - px(b[0]), px(b[3]), sh - px(b[1] + b[3]), px(b[0])};
    }

    private RectF rect(int[] b) { return new RectF(px(b[0]), px(b[1]), px(b[0] + b[2]), px(b[1] + b[3])); }

    /** the page's cards or the notice came or went: the glass, the notice's place and the tray (its icons' room) follow */
    void row() {
        int[][] now = CouchPlan.panes(place, page(), noticeOn(), Dir.rtl());
        if (noticeOn()) { now = java.util.Arrays.copyOf(now, now.length + 1); now[now.length - 1] = CouchPlan.noticeBox(place, page(), Dir.rtl()); }
        boolean changed = !java.util.Arrays.deepEquals(cards.at, now);
        cards.at(now);
        placeNotice();
        if (changed) host.rowChanged();
    }

    /** R-1561: another width, glass or pictures of the bar: this home stays as it is, the tray follows (MainActivity.applyAppsLook) */
    void bar(RoomPlan now) { room = now; glass.bar(now.glass); }
    /** the tray is a light one: its signs are dark (white on the glass the person chose, as on the cards: R-1420) */
    boolean barLight() { return room.glass ? GlassStyle.cardsLight(light) : light; }

    private CouchGlass.Pane trayPane;

    /** the tray's glass */
    CouchGlass.Pane tray(View tray) { return trayPane != null ? trayPane : (trayPane = glass.pane(tray, CouchPlan.TRAY, px(CouchPlan.TRAY_RADIUS))); }

    /** the glass under the row's words: drawn from the scene's one blurred picture, moving with the home's page */
    private final class Cards extends View {
        private int[][] at = new int[0][];
        private final CouchGlass.Pane pane;
        Cards(Context c) {
            super(c);
            pane = glass.pane(this, CouchPlan.CARD, px(CouchPlan.CARD_RADIUS));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void at(int[][] now) { if (!java.util.Arrays.deepEquals(at, now)) { at = now; if (pane.liquid != null) pane.liquid.only(at.length); tell(); invalidate(); } }
        void tell() {
            float[][] k = new float[at.length][];
            for (int i = 0; i < k.length; i++) { RectF r = rect(at[i]); k[i] = new float[] {r.left, r.top, r.right, r.bottom}; }
            host.ground(this, pane.liquid, k);
        }
        @Override protected void onDraw(Canvas c) { for (int i = 0; i < at.length; i++) { int[] b = at[i]; pane.draw(c, i, rect(b), px(b[3] == CouchPlan.BIG_H ? CouchPlan.BIG_RADIUS : CouchPlan.CARD_RADIUS)); } }
    }

    // ---------------------------------------------------------------- the notice as a card

    /** the home's one notice (the city's question, an update…) leaves its place beside the buttons and is the row's last card, with the same two buttons */
    void noticeIn(LinearLayout n) {
        if (notice != null || n == null) return;
        notice = n;
        noticeHome = (ViewGroup) n.getParent();
        noticeWas = n.getLayoutParams();
        for (int i = 0; i < n.getChildCount(); i++) if (n.getChildAt(i) instanceof TextView) were.add(new Was((TextView) n.getChildAt(i)));
        noticePad = new int[] {n.getPaddingLeft(), n.getPaddingTop(), n.getPaddingRight(), n.getPaddingBottom()};
        noticeHome.removeView(n);
        n.setTranslationX(0);
        n.setTranslationY(0);
        n.setBackground(null);
        n.setPadding(px(24), 0, px(20), 0);
        hero.addView(n, new FrameLayout.LayoutParams(px(CouchPlan.card(3)), px(CouchPlan.CARD_H), Gravity.TOP | Dir.start(false)));   // from the screen's left edge: card() has chosen the side already
        placeNotice();
    }

    private void noticeOut() {
        if (notice == null) return;
        LinearLayout n = notice;
        notice = null;
        hero.removeView(n);
        for (Was w : were) w.back();
        were.clear();
        n.setPadding(noticePad[0], noticePad[1], noticePad[2], noticePad[3]);
        noticeHome.addView(n, noticeWas);
    }

    boolean holds(View v) { return notice == v && v != null; }

    void placeNotice() {
        if (notice == null) return;
        RectF r = rect(CouchPlan.noticeBox(place, page(), Dir.rtl()));
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) notice.getLayoutParams();
        if (p.leftMargin == (int) r.left && p.topMargin == (int) r.top && p.width == (int) r.width() && p.height == (int) r.height()) return;
        p.leftMargin = (int) r.left; p.topMargin = (int) r.top; p.width = (int) r.width(); p.height = (int) r.height();
        notice.setLayoutParams(p);
    }

    private void paintNotice() {
        for (int i = 0; i < notice.getChildCount(); i++) if (notice.getChildAt(i) instanceof TextView) word((TextView) notice.getChildAt(i));
    }

    /** the words of the notice's card: its text two lines at most beside its one or two small buttons; alone (no question before it) the first is the text itself */
    void noticeWords(TextView ask, TextView ok, TextView later) {
        if (notice == null) return;
        boolean asks = ask.getVisibility() == View.VISIBLE;
        float k = big(a.getResources().getConfiguration().fontScale);
        for (TextView t : new TextView[] {ask, ok, later}) {
            boolean main = t == ask || t == ok && !asks;
            t.setSingleLine(false);
            t.setMaxLines(main ? 3 : 1);
            t.setMaxWidth(Integer.MAX_VALUE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(main ? 26 : 24) * k);
            t.setIncludeFontPadding(false);
            t.setGravity(main ? Gravity.CENTER_VERTICAL | Dir.start() : Gravity.CENTER);
            t.setPadding(px(main && t == ask ? 4 : 18), px(10), px(main && t == ask ? 12 : 18), px(10));
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) t.getLayoutParams();
            p.width = main ? 0 : -2;
            p.weight = main ? 1 : 0;
            p.setMarginStart(t == ask ? 0 : px(8));
            t.setLayoutParams(p);
            float size = t.getTextSize();
            if (main && notice.getLayoutParams().width > 0) {   // a long notice: smaller until its lines hold it, never cut
                int others = 0;
                for (TextView o : new TextView[] {ok, later}) if (o != t && o.getVisibility() == View.VISIBLE) others += o.getPaint().measureText(o.getText().toString()) + px(8 + 36);
                int room = notice.getLayoutParams().width - notice.getPaddingLeft() - notice.getPaddingRight() - others - t.getPaddingLeft() - t.getPaddingRight() - px(4);
                while (size > px(17) && lines(t, size, room) * size * 1.32f > px(CouchPlan.CARD_H - 20)) size -= 1f;
                t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            }
            word(t);
        }
        row();
    }

    private static int lines(TextView t, float size, int room) {
        android.text.TextPaint p = new android.text.TextPaint(t.getPaint());
        p.setTextSize(size);
        return new android.text.StaticLayout(t.getText(), p, Math.max(1, room), android.text.Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false).getLineCount();
    }

    /** a button of the notice: white under the focus (the look's one focus), a quiet box at rest */
    private void word(TextView t) {
        boolean light = GlassStyle.cardsLight(this.light);   // R-1420: white words on the person's own glass
        int ink = CouchPlan.ink(light);
        if (!t.isFocusable()) { t.setBackground(null); t.setTextColor(ink); return; }
        int on = light ? 0xFF16141C : 0xFFFFFFFF, onInk = light ? 0xFFFFFFFF : 0xFF16141C, focused = android.R.attr.state_focused;
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[] {focused}, box(on));
        s.addState(new int[] {}, box(light ? 0x1416141C : 0x21FFFFFF));
        t.setBackground(s);
        t.setTextColor(new android.content.res.ColorStateList(new int[][] {{focused}, {}}, new int[] {onInk, ink}));
    }

    private GradientDrawable box(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(16));
        g.setColor(color);
        return g;
    }

    /** a word of the notice as it was before the look (its size, room and place in its bar), put back when the look goes */
    private static final class Was {
        final TextView t;
        final float size, weight;
        final int l, tp, r, b, gravity, lines, width, start;
        final boolean pad;
        Was(TextView t) {
            this.t = t;
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) t.getLayoutParams();
            size = t.getTextSize(); l = t.getPaddingLeft(); tp = t.getPaddingTop(); r = t.getPaddingRight(); b = t.getPaddingBottom();
            gravity = t.getGravity(); lines = t.getMaxLines(); pad = t.getIncludeFontPadding(); width = p.width; weight = p.weight; start = p.getMarginStart();
        }
        void back() {
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) t.getLayoutParams();
            p.width = width; p.weight = weight; p.setMarginStart(start);
            t.setLayoutParams(p);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            t.setPadding(l, tp, r, b);
            t.setGravity(gravity);
            t.setIncludeFontPadding(pad);
            t.setMaxLines(lines);
            t.setSingleLine(lines == 1);
        }
    }

    private final java.util.List<Was> were = new java.util.ArrayList<>();
}
