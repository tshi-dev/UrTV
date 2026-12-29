package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * docs/design/LAYOUT.md §4 (a user's idea beside Glassio and Projectivy, the supervisor's job 44-design): the home's cards as frosted glass. Behind a
 * cards page (HomeCard's, «كنبة»'s side column) this view draws, at each card's place the page reports (cardRects()), the piece of the home's photo
 * behind it from the backdrop blurred once (GlassSource, as the «زجاجي» bar: never a live blur, nothing for a weak TV to redo), the cards' material
 * over it (GlassStyle.material CARDS: its fill is the transparency and tint the person set, «شفافية الشريط» and «البطاقات» under «توحيد المظهر»), and
 * a 1 px edge. R-1420: with a level of «زجاج البطاقات» chosen the cards are that glass instead (CardGlass), with no edge. A weak TV («الوضع الخفيف») and a TV with no backdrop yet draw the material alone. The page draws only the words (html.frost).
 */
final class CardFrost extends View {
    private final View page;
    private final float density;
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final int[] at = new int[2], drawnAt = new int[2];   // drawnAt: where the last drawing stood in the window
    private float[][] cards = new float[0][];
    private Bitmap backdrop;
    private boolean flat;
    private CardGlass glass;   // only while the person has chosen a level
    private String glassOf = "";
    private float radius;

    /** made behind {@code page} in its parent, at its place; follows it when it moves or changes size */
    static CardFrost behind(View page) {
        ViewGroup parent = (ViewGroup) page.getParent();
        CardFrost f = new CardFrost(page.getContext(), page);
        parent.addView(f, parent.indexOfChild(page), copy(page.getLayoutParams()));
        page.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> f.follow());
        return f;
    }

    private CardFrost(Context c, View page) {
        super(c);
        this.page = page;
        density = c.getResources().getDisplayMetrics().density;
        radius = FavBar.px(HomeGrid.RADIUS, c.getResources().getDisplayMetrics().heightPixels);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, density / 2f));
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
    }

    private static ViewGroup.LayoutParams copy(ViewGroup.LayoutParams p) {
        if (p instanceof FrameLayout.LayoutParams) return new FrameLayout.LayoutParams((FrameLayout.LayoutParams) p);
        if (p instanceof ViewGroup.MarginLayoutParams) return new ViewGroup.MarginLayoutParams((ViewGroup.MarginLayoutParams) p);
        return new ViewGroup.LayoutParams(p);
    }

    private android.webkit.WebView watched;
    private boolean reading;
    private int polls, waits;

    /**
     * Asks the page where its cards are (cardRects()) a few times after it loads (fonts and the first rows settle the sizes), then every 20 s while it is on
     * the screen; each answer also brings the material and the backdrop of now. Ends by itself when the view leaves the window. Between them the page says when a
     * card's place or size changed (sayRects: one console line a change, none while nothing moves), and it is asked at once: data that comes late never stands outside its glass.
     */
    void watch(android.webkit.WebView w) {
        watched = w;
        polls = 0;
        w.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                if (w == watched && m.message() != null && m.message().startsWith(SAID)) ask(w);
                return false;   // and to the log, as before
            }
        });
        removeCallbacks(poll);
        post(poll);
    }

    /** how the page's line starts (sayRects in template.html) */
    static final String SAID = "UrTVRects ";

    private void ask(android.webkit.WebView w) {
        w.evaluateJavascript("typeof cardRects==='function'?cardRects():''", v -> { cards(v); LayoutProbe.frost(CardFrost.this); });   // the probe says it once per home screen (LayoutProbe.reset)
    }

    private final Runnable poll = new Runnable() { @Override public void run() {
        android.webkit.WebView w = watched;
        if (w == null) return;
        if (!isAttachedToWindow()) {   // not in the window yet (made and asked in the same frame): ask again shortly, a few times at most, never a loop
            if (waits++ < 20) postDelayed(this, 250);
            else if (BuildConfig.DEBUG) android.util.Log.i(LayoutProbe.TAG, "frost " + id + " never attached");
            return;
        }
        waits = 0;
        Context c = getContext();
        material(GlassStyle.material(GlassSource.lookName(c), GlassSource.light(c), GlassStyle.CARDS));
        Bitmap b = GlassSource.backdropKnown();
        if (b == null && !reading) { reading = true; new Thread(() -> GlassSource.backdrop(c.getApplicationContext()), "card-frost").start(); }   // read once off the UI thread
        if (b != backdrop || flat != Ram.low(c)) backdrop(b, Ram.low(c));
        String of = glassNow();
        if (!of.equals(glassOf)) { glassOf = of; invalidate(); }   // another level, photo or scene
        getLocationInWindow(at);
        if (at[0] != drawnAt[0] || at[1] != drawnAt[1]) invalidate();   // moved with no layout (a slide of its parent): the photo behind it is another piece
        ask(w);
        polls++;
        postDelayed(this, polls < 2 ? 400 : polls < 5 ? 1500 : 20_000);
    } };

    @Override protected void onDetachedFromWindow() { removeCallbacks(poll); super.onDetachedFromWindow(); }

    /** the home went behind an app: no poll while it is not seen (the perf review); resume() asks again at once */
    void pause() { removeCallbacks(poll); }

    void resume() { if (watched != null) { removeCallbacks(poll); polls = 0; waits = 0; post(poll); } }

    /** onTrimMemory: let go of the backdrop and its shader (GlassSource's copy stays the one bitmap; the next poll takes it back if it is still there) */
    void trim() { if (glass != null) glass.trim(); backdrop = null; shader = null; shaderFor = null; photo.setShader(null); invalidate(); }

    /** the level and what stands behind the cards, as one word; "": the look's own glass */
    private String glassNow() {
        if (GlassStyle.cardGlass() < 0) { if (glass != null) { glass = null; CardGlass.tell(watched, this, null, cards); } return ""; }
        if (glass == null) glass = CardGlass.home(this, this::tell);
        return GlassStyle.cardGlass() + "/" + glass.key();
    }

    /** R-1421: the page is told what its crests stand on */
    void tell() { if (glass != null) CardGlass.tell(watched, this, glass, cards); }

    /** the scene behind is another one, or the level: not at the next look but now */
    void photo() { glassOf = glassNow(); invalidate(); }

    /** which page this is, for the layout check: side, row, cards */
    String id = "cards";

    /** the page moved or changed size: the glass takes its place again (only when it differs) */
    void follow() {
        ViewGroup.LayoutParams p = page.getLayoutParams(), mine = getLayoutParams();
        if (p == null || mine == null) return;
        boolean same = p.width == mine.width && p.height == mine.height;
        if (p instanceof FrameLayout.LayoutParams && mine instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams a = (FrameLayout.LayoutParams) p, b = (FrameLayout.LayoutParams) mine;
            same &= a.gravity == b.gravity && a.leftMargin == b.leftMargin && a.topMargin == b.topMargin && a.rightMargin == b.rightMargin && a.bottomMargin == b.bottomMargin;
        }
        if (getVisibility() != page.getVisibility()) setVisibility(page.getVisibility());
        if (!same) setLayoutParams(copy(p));
        else invalidate();
    }

    /** the cards' material: its fill and line (GlassStyle.material, CARDS) */
    void material(GlassStyle.Material m) {
        if (fill.getColor() == m.fill && edge.getColor() == m.line) return;   // 4.4 speed 8: said again at each poll (every 20 s): drawn again only when it changed
        fill.setColor(m.fill);
        edge.setColor(m.line);
        invalidate();
    }

    /** the home's backdrop blurred once (null: none yet), and a weak TV's flat glass */
    void backdrop(Bitmap b, boolean weak) { backdrop = b; flat = weak; invalidate(); }

    /** the page's report: "l,t,r,b;…" in its px (its density's); an empty or bad one draws nothing. Returns whether it changed. */
    boolean cards(String report) {
        float[][] next = parse(report, density);
        if (java.util.Arrays.deepEquals(next, cards)) return false;
        cards = next;
        if (glass != null) glass.only(cards.length);
        invalidate();
        return true;
    }

    /** the report in this view's px; anything that is not four numbers a card is left out. Plain Java: tests/CardFrostRun.java runs it. */
    static float[][] parse(String report, float density) {
        if (report == null) return new float[0][];
        String s = report.trim();
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) s = s.substring(1, s.length() - 1);   // evaluateJavascript's JSON string
        if (s.isEmpty()) return new float[0][];
        java.util.List<float[]> out = new java.util.ArrayList<>();
        for (String one : s.split(";")) {
            String[] p = one.split(",");
            if (p.length != 4) continue;
            try {
                float l = Float.parseFloat(p[0]) * density, t = Float.parseFloat(p[1]) * density, r = Float.parseFloat(p[2]) * density, b = Float.parseFloat(p[3]) * density;
                if (r - l >= 1 && b - t >= 1 && out.size() < 8) out.add(new float[] {l, t, r, b});
            } catch (NumberFormatException ignored) { }
        }
        return out.toArray(new float[0][]);
    }

    /** where the cards are in the window (px), for the layout check (LayoutProbe) */
    int[][] cardsInWindow() {
        getLocationInWindow(at);
        int[][] r = new int[cards.length][];
        for (int i = 0; i < cards.length; i++) r[i] = new int[] {at[0] + Math.round(cards[i][0]), at[1] + Math.round(cards[i][1]), at[0] + Math.round(cards[i][2]), at[1] + Math.round(cards[i][3])};
        return r;
    }

    /**
     * The perf review (work/44-perf-a): no clipPath (costly, and not anti-aliased on many TVs' GPUs). The backdrop is a BitmapShader placed on the screen once
     * per draw (a matrix, no copy), and each card is three drawRoundRect: the picture, the material over it, the edge. It draws only when invalidated (a
     * new report, material or backdrop), never per frame, and holds no bitmap of its own: the backdrop is GlassSource's one small blurred copy.
     */
    private android.graphics.BitmapShader shader;
    private Bitmap shaderFor;
    private final android.graphics.Matrix place = new android.graphics.Matrix();

    @Override protected void onDraw(Canvas c) {
        if (cards.length == 0) return;
        getLocationInWindow(at);
        drawnAt[0] = at[0];
        drawnAt[1] = at[1];
        int level = GlassStyle.cardGlass();
        if (level >= 0) {
            glassOf = glassNow();
            for (int i = 0; i < cards.length; i++) { box.set(cards[i][0], cards[i][1], cards[i][2], cards[i][3]); glass.draw(c, i, box, radius, level); }
            return;
        }
        int sw = getRootView().getWidth(), sh = getRootView().getHeight();
        boolean picture = backdrop != null && !flat && sw > 0 && sh > 0;
        if (picture) {
            if (shaderFor != backdrop) { shader = new android.graphics.BitmapShader(backdrop, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP); shaderFor = backdrop; }
            place.setScale(sw / (float) backdrop.getWidth(), sh / (float) backdrop.getHeight());   // the backdrop is the whole screen
            place.postTranslate(-at[0], -at[1]);   // in this view's coordinates
            shader.setLocalMatrix(place);
            photo.setShader(shader);
        }
        for (float[] k : cards) {
            box.set(k[0], k[1], k[2], k[3]);
            if (picture) c.drawRoundRect(box, radius, radius, photo);
            c.drawRoundRect(box, radius, radius, fill);
            float w = edge.getStrokeWidth();
            box.inset(w / 2f, w / 2f);
            c.drawRoundRect(box, Math.max(0, radius - w / 2f), Math.max(0, radius - w / 2f), edge);
        }
    }
}
