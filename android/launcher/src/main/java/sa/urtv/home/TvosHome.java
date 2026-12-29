package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 4.4 the look «tvOS» on the home (docs/design/LAYOUT.md §11): what MainActivity hands over while the layout is tvos, and takes back when it is not. The backdrop is
 * CouchStage's (with no big digits), the glass CouchGlass's in this look's skin, the numbers TvosPlan's, the card's words the page's (#hero=1) and its turns
 * TvosCards'; here are the temperature, the clock, the dots, the glass under a card in focus, and the measuring of every word on the photo that shows.
 */
final class TvosHome implements TvosCards.Around {
    /** what MainActivity does for it */
    interface Host { void photos(boolean wanted); void clockMoved(int side1080); /** R-1421: what the page's crests stand on */ void ground(View host, CardGlass glass, float[][] cards); }

    final CouchStage stage;
    final CouchGlass glass;
    final TvosShade shade = new TvosShade(Dir.rtl());   // over the photo, under the words: the scrim's background
    final LinearLayout pill;
    private final Activity a;
    private final FrameLayout hero, backdrop;
    private final Host host;
    private final int sh;
    private final float big;
    private final TextView temp, sky, city, clock;
    private final Dots dots;
    private final Plate plate;
    private boolean light, night;   // night: 4.4 «صور ليلية», the words in the soft white, with the photo that is there

    TvosHome(Activity a, FrameLayout hero, FrameLayout backdrop, int over, Typeface regular, Typeface medium, Host host) {
        this.a = a;
        this.hero = hero;
        this.backdrop = backdrop;
        this.host = host;
        sh = a.getResources().getDisplayMetrics().heightPixels;
        big = CouchHome.big(a.getResources().getConfiguration().fontScale);
        final boolean weak = Ram.low(a), rtl = Dir.rtl();
        glass = new CouchGlass(weak, new Skin());
        stage = new CouchStage(a, Ram.tier(a), medium, new CouchStage.Home() {
            @Override public void glass(CouchGlass.Baked b, long ms) { glass.scene(b, stopped ? 0 : ms); if (b.night != night) { night = b.night; ink(); dots.invalidate(); } measure(ms); }
            @Override public void photos(boolean wanted) { host.photos(wanted); }
            @Override public void moved() { }
        }, photo -> bake(photo, weak, rtl));
        stage.setTime("-");   // no digits on the picture: one minute for ever
        backdrop.addView(stage, over, new FrameLayout.LayoutParams(-1, -1));
        plate = new Plate(a);
        hero.addView(plate, 0, new FrameLayout.LayoutParams(-1, -1));

        pill = new LinearLayout(a);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setLayoutDirection(Dir.layout());
        pill.setPadding(px(TvosPlan.PILL_PAD), 0, px(TvosPlan.PILL_PAD), 0);
        pill.setBackground(glass.pane(pill, TvosPlan.PILL, px(TvosPlan.BAR) / 2f));
        temp = line(medium, TvosPlan.TEMP);
        sky = line(regular, TvosPlan.SKY);
        city = line(regular, TvosPlan.SKY);
        city.setMaxWidth(px(420));   // a long name of a city ends with a dot, never over the middle
        city.setEllipsize(android.text.TextUtils.TruncateAt.END);
        for (TextView v : new TextView[] {temp, sky, city}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginStart(v == temp ? 0 : px(TvosPlan.PILL_GAP));
            int air = Math.round(v.getTextSize() * 0.3f);   // the dots under a last ي hang below the font's own line: the view clips there, so it is taller, the words stay
            v.setPadding(0, air, 0, air);
            pill.addView(v, p);
        }
        pill.setVisibility(View.GONE);
        hero.addView(pill, top(Dir.start()));
        clock = line(medium, TvosPlan.CLOCK);
        hero.addView(clock, top(Dir.end()));
        clock.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l == or - ol) return;
            host.clockMoved(TvosPlan.SIDE + Math.round((r - l) * 1080f / sh) + TvosPlan.CLOCK_GAP);
            measure(0);
        });
        dots = new Dots(a);
        hero.addView(dots, new FrameLayout.LayoutParams(-1, px(TvosPlan.DOT + 4), Gravity.TOP));
        ((FrameLayout.LayoutParams) dots.getLayoutParams()).topMargin = px(TvosPlan.DOTS_TOP);
        ink();
    }

    private int px(float v) { return CouchPlan.px(v, sh); }

    private FrameLayout.LayoutParams top(int side) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, px(TvosPlan.BAR), Gravity.TOP | side);
        p.topMargin = px(TvosPlan.TOP);
        p.leftMargin = p.rightMargin = px(TvosPlan.SIDE);
        return p;
    }

    private TextView line(Typeface t, int size) {
        TextView v = new TextView(a);
        v.setTypeface(t);
        v.setTextColor(0xFFFFFFFF);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * big);
        v.setSingleLine(true);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    /** the minute: the clock, and the temperature with its word and its city (null: not known, too old, or turned off: no pill) */
    void tick(CharSequence time, String[] weather) {
        clock.setText(time);
        pill.setVisibility(weather == null ? View.GONE : View.VISIBLE);
        if (weather == null) return;
        temp.setText(weather[0]);
        sky.setText(weather[1]);
        sky.setVisibility(weather[1].isEmpty() ? View.GONE : View.VISIBLE);
        city.setText(weather[2]);
    }

    /** light: the same picture with whiter glass and dark words on it; the photo and the words over it stay as they are */
    void light(boolean on) { light = on; glass.light(on); ink(); }

    boolean light() { return light; }

    private void ink() {
        int c = night && !light ? NightPics.INK : TvosPlan.ink(light);
        clock.setTextColor(night ? NightPics.INK : 0xFFFFFFFF);
        temp.setTextColor(c);
        sky.setTextColor(c);
        city.setTextColor(CouchPlan.alpha(TvosPlan.CITY, c));
    }

    private boolean dead, stopped = true;   // stopped: the home is not in front; nothing is measured and nothing fades until start()

    /** the home is in front (again): the shade is measured for what shows now, at once */
    void start() {
        stage.start();
        if (!stopped) return;
        stopped = false;
        measure(0);
    }

    void shutdown() {
        dead = true;
        still();
        gen++;
        stage.shutdown();
        backdrop.removeView(stage);
        for (View v : new View[] {plate, pill, clock, dots}) hero.removeView(v);
    }

    /** the home goes behind an app: no timer, no fade; the photo of now is kept for the other screens' and the settings' glass (GlassSource) */
    void stop() {
        stage.stop();
        stopped = true;
        gen++;   // a measure on its way is dropped
        asked = null;   // and made again by start()
        still();
        stage.keepForSettings();
    }

    boolean settled() { return stage.settled() && glass.settled() && shade.settled(); }

    private void still() { glass.still(); shade.still(); }

    private CouchGlass.Pane trayPane;

    CouchGlass.Pane tray(View tray) { return trayPane != null ? trayPane : (trayPane = glass.pane(tray, TvosPlan.TRAY, px(TvosPlan.TRAY_RADIUS))); }

    // ---------------------------------------------------------------- TvosCards.Around: what the page says is on the photo

    private List<TvosPlan.Line> card = new ArrayList<>();

    @Override public void words(List<TvosPlan.Line> lines) { card = lines; measure(TvosPlan.FADE_MS); }

    @Override public void dots(int n, int at) { if (dots.set(n, at)) measure(TvosPlan.FADE_MS); }

    @Override public void held(RectF box) { plate.show(box); }

    // ---------------------------------------------------------------- the shade behind the words, measured on the photo that shows

    private int gen;
    private TvosPlan.Line[] asked;
    private CouchGlass.Baked askedOf;

    private void measure(final long ms) {
        final CouchGlass.Baked b = glass.now();
        if (dead || stopped || b.seen == null) return;
        List<TvosPlan.Line> all = new ArrayList<>(card);
        if (clock.getWidth() > 0) {
            float k = 1080f / sh, h = clock.getTextSize() * k * 0.45f, mid = TvosPlan.TOP + TvosPlan.BAR / 2f;
            all.add(new TvosPlan.Line(clock.getLeft() * k, mid - h, clock.getRight() * k, mid + h, 1f, TvosPlan.WORDS_ASK));
        }
        if (dots.n > 1) { int[][] d = TvosPlan.dots(dots.n, dots.at, Dir.rtl()); all.add(new TvosPlan.Line(d[dots.at][0], TvosPlan.DOTS_TOP, d[dots.at][0] + d[dots.at][1], TvosPlan.DOTS_TOP + TvosPlan.DOT, 1f, TvosPlan.MARK_ASK)); }
        if (b.night) for (int i = 0; i < all.size(); i++) { TvosPlan.Line n = all.get(i); all.set(i, new TvosPlan.Line(n.l, n.t, n.r, n.b, n.white, n.ask * CouchPlan.NIGHT_ASK)); }
        final TvosPlan.Line[] lines = all.toArray(new TvosPlan.Line[0]);
        if (b == askedOf && Arrays.equals(lines, asked)) return;
        asked = lines;
        askedOf = b;
        final int g = ++gen;
        stage.off(() -> {
            byte[] p = null;
            Bitmap m = null;
            try {
                p = TvosPlan.patches(b.seen, GlassStyle.W, GlassStyle.H, lines);
                if (p != null) {
                    int[] argb = new int[p.length];
                    for (int i = 0; i < p.length; i++) argb[i] = (p[i] & 255) << 24;
                    m = Bitmap.createBitmap(argb, GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888).extractAlpha();
                }
            } catch (RuntimeException | OutOfMemoryError e) { /* the two gradients alone */ }
            final Bitmap out = m;
            stage.ui(() -> { if (g == gen) shade.patches(out, ms); });
        });
    }

    /** off the UI thread: a photo's glass in this look: small, under the two gradients, blurred once, a step richer; and the same not blurred, to measure the words on */
    static CouchGlass.Baked bake(Bitmap photo, boolean weak, boolean rtl) {
        if (photo == null) return new CouchGlass.Baked(null, TvosPlan.TINT);
        try {
            int w = GlassStyle.W, h = GlassStyle.H;
            Bitmap small = Bitmap.createScaledBitmap(photo, w * 2, h * 2, true);
            int[] px = new int[w * 2 * h * 2];
            small.getPixels(px, 0, w * 2, 0, 0, w * 2, h * 2);
            if (small != photo) small.recycle();
            int[] seen = TvosPlan.shaded(GlassStyle.downscale(px, w * 2, h * 2), w, h, rtl), bright = TvosPlan.shaded(TvosPlan.brightest(px, w * 2, h * 2), w, h, rtl);
            if (weak) return new CouchGlass.Baked(null, TvosPlan.TINT, bright, seen);
            int[] soft = GlassStyle.blur(seen, w, h, 3);
            for (int i = 0; i < soft.length; i++) soft[i] = TvosPlan.rich(soft[i]);
            return new CouchGlass.Baked(Bitmap.createBitmap(soft, w, h, Bitmap.Config.ARGB_8888), TvosPlan.TINT, bright, soft).of(photo);
        } catch (RuntimeException | OutOfMemoryError e) {
            return new CouchGlass.Baked(null, TvosPlan.TINT);
        }
    }

    /** this look's glass: white over the blurred photo, with as much dark under it as the words on it need */
    private static final class Skin implements CouchGlass.Skin {
        @Override public int fill(int kind, int tint, boolean light) { return TvosPlan.fill(kind, TvosPlan.light(kind, light)); }
        @Override public int flat(int kind, int tint, boolean light) { return TvosPlan.flat(kind, TvosPlan.light(kind, light)); }
        @Override public int line(boolean light) { return TvosPlan.line(light); }
        @Override public int under(CouchGlass.Baked b, int kind, boolean light, float[] box) {
            if (TvosPlan.light(kind, light) || kind == TvosPlan.TRAY || b.soft == null) return 0;   // dark words on the light glass read by themselves; the tray has no words
            float a = TvosPlan.under(b.soft, GlassStyle.W, GlassStyle.H, box, b.blur == null ? TvosPlan.flat(kind, false) : TvosPlan.fill(kind, false), kind == TvosPlan.ROUND ? 1f : kind == TvosPlan.PILL ? 0.8f : 0.86f,
                    (kind == TvosPlan.ROUND ? TvosPlan.MARK_ASK : TvosPlan.WORDS_ASK) * (b.night ? CouchPlan.NIGHT_ASK : 1f));
            return a <= 0f ? 0 : CouchPlan.alpha(a, TvosPlan.TINT);
        }
    }

    // ---------------------------------------------------------------- the dots, and the glass under the card in focus

    private final class Dots extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int n, at;
        private int[][] from;   // R-1130: where the dots stood before the turn: they slide from there; null: they stand
        private float gone;
        private android.animation.ValueAnimator slide;
        Dots(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        boolean set(int cards, int card) {
            int[] f = TvosPlan.few(cards, card);
            int n = f[0], at = f[1];
            if (n == this.n && at == this.at) return false;
            if (slide != null) slide.cancel();
            from = n == this.n && n > 1 && Motion.move(a) > 0 ? TvosPlan.dots(n, this.at, Dir.rtl()) : null;   // a weak TV: there at once
            this.n = n; this.at = at;
            if (from != null) {
                slide = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(TvosPlan.FADE_MS);
                slide.setInterpolator(Motion.ease());
                slide.addUpdateListener(v -> { gone = (float) v.getAnimatedValue(); if (gone >= 1f) from = null; invalidate(); });
                gone = 0f;
                slide.start();
            }
            invalidate();
            return true;
        }
        @Override protected void onDraw(Canvas c) {
            if (n < 2) return;
            int[][] d = TvosPlan.dots(n, at, Dir.rtl());
            for (int i = 0; i < n; i++) if (i != at || from == null) dot(c, d, i, i == at ? night ? NightPics.INK : 0xFFFFFFFF : TvosPlan.DOT_REST);
            if (from == null) return;
            int was = 0;
            for (int i = 0; i < n; i++) if (from[i][1] == TvosPlan.DOT_ON) was = i;
            p.setColor(night ? NightPics.INK : 0xFFFFFFFF);   // the long one passes over the others to its new place
            float l = from[was][0] + (d[at][0] - from[was][0]) * gone;
            c.drawRoundRect(px(l), 0, px(l + TvosPlan.DOT_ON), px(TvosPlan.DOT), px(5), px(5), p);
        }
        private void dot(Canvas c, int[][] d, int i, int color) {
            float l = from == null ? d[i][0] : from[i][1] == TvosPlan.DOT_ON ? d[i][0] : from[i][0] + (d[i][0] - from[i][0]) * gone;
            p.setColor(color);
            c.drawRoundRect(px(l), 0, px(l + d[i][1]), px(TvosPlan.DOT), px(5), px(5), p);
        }
    }

    /** the card has the focus: a pane of the look's glass comes under its words */
    private final class Plate extends View {
        private final CouchGlass.Pane pane;
        private RectF box;
        private boolean shown;
        Plate(Context c) {
            super(c);
            pane = glass.pane(this, TvosPlan.CARD, px(TvosPlan.TRAY_RADIUS));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setAlpha(0f);
            glass.made = this::tell;
        }
        void tell() { host.ground(this, pane.liquid, shown ? new float[][] {{box.left, box.top, box.right, box.bottom}} : new float[0][]); }
        void show(RectF b) {
            boolean on = b != null;
            if (on) { box = b; invalidate(); }
            shown = on;
            tell();
            if (Motion.move(a) == 0) setAlpha(on ? 1f : 0f); else animate().alpha(on ? 1f : 0f).setDuration(TvosPlan.FOCUS_MS).setInterpolator(Motion.ease()).start();
        }
        @Override protected void onDraw(Canvas c) { if (box != null) pane.draw(c, box, px(TvosPlan.TRAY_RADIUS)); }
    }
}
