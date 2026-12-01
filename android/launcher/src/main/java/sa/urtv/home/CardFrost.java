package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * docs/design/LAYOUT.md §4 (a user's idea beside Glassio and Projectivy, the supervisor's job 44-design): the home's cards as frosted glass. Behind a
 * cards page (HomeCard's, «كنبة»'s side column) this view draws, at each card's place the page reports (cardRects()), the piece of the home's photo
 * behind it from the backdrop blurred once (GlassSource, as the «زجاجي» bar: never a live blur, nothing for a weak TV to redo), the cards' material
 * over it (GlassStyle.material CARDS: its fill is the transparency and tint the person set, «شفافية الشريط» and «البطاقات» under «توحيد المظهر»), and
 * a 1 px edge. A weak TV («الوضع الخفيف») and a TV with no backdrop yet draw the material alone. The page draws only the words (html.frost).
 */
final class CardFrost extends View {
    private final View page;
    private final float density;
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF box = new RectF();
    private final Rect src = new Rect();
    private final int[] at = new int[2];
    private float[][] cards = new float[0][];
    private Bitmap backdrop;
    private boolean flat;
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
    private int polls;

    /**
     * Asks the page where its cards are (cardRects()) a few times after it loads (fonts and the first rows settle the sizes), then every 20 s while it is on
     * the screen; each answer also brings the material and the backdrop of now. Ends by itself when the view leaves the window.
     */
    void watch(android.webkit.WebView w) {
        watched = w;
        polls = 0;
        removeCallbacks(poll);
        post(poll);
    }

    private final Runnable poll = new Runnable() { @Override public void run() {
        android.webkit.WebView w = watched;
        if (w == null || !isAttachedToWindow()) return;
        Context c = getContext();
        material(GlassStyle.material(GlassSource.lookName(c), GlassSource.light(c), GlassStyle.CARDS));
        Bitmap b = GlassSource.backdropKnown();
        if (b == null && !reading) { reading = true; new Thread(() -> GlassSource.backdrop(c.getApplicationContext()), "card-frost").start(); }   // read once off the UI thread
        if (b != backdrop || flat != Ram.low(c)) backdrop(b, Ram.low(c));
        w.evaluateJavascript("typeof cardRects==='function'?cardRects():''", v -> { if (cards(v)) LayoutProbe.frost(CardFrost.this); });
        polls++;
        postDelayed(this, polls < 2 ? 400 : polls < 5 ? 1500 : 20_000);
    } };

    @Override protected void onDetachedFromWindow() { removeCallbacks(poll); super.onDetachedFromWindow(); }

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

    @Override protected void onDraw(Canvas c) {
        if (cards.length == 0) return;
        getLocationInWindow(at);
        int sw = getRootView().getWidth(), sh = getRootView().getHeight();
        for (float[] k : cards) {
            box.set(k[0], k[1], k[2], k[3]);
            clip.reset();
            clip.addRoundRect(box, radius, radius, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            if (backdrop != null && !flat && sw > 0 && sh > 0) {
                float sx = backdrop.getWidth() / (float) sw, sy = backdrop.getHeight() / (float) sh;
                src.set(Math.round((at[0] + k[0]) * sx), Math.round((at[1] + k[1]) * sy), Math.round((at[0] + k[2]) * sx), Math.round((at[1] + k[3]) * sy));
                src.intersect(0, 0, backdrop.getWidth(), backdrop.getHeight());
                if (!src.isEmpty()) c.drawBitmap(backdrop, src, box, photo);
            }
            c.drawRect(box, fill);
            c.restore();
            float w = edge.getStrokeWidth();
            box.inset(w / 2f, w / 2f);
            c.drawRoundRect(box, Math.max(0, radius - w / 2f), Math.max(0, radius - w / 2f), edge);
        }
    }
}
