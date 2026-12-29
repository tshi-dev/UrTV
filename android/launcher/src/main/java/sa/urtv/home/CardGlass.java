package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.SoftReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * R-1420 «زجاج البطاقات»: the cards of one view in the glass of LiquidGlass. Each card has one small picture (a quarter of its size), made on one thread the whole app shares when the photo,
 * the level or the card's place changes, and drawn stretched to the card's own box with its own corners: the glass, its light and the card are one shape. Until a new one is ready the last one
 * is shown in the new box; another photo or level turns over softly. A weak TV, or no photo yet: a plain block in the level's tint, nothing made and nothing kept.
 */
final class CardGlass {
    /** What stands behind the cards. */
    interface Ground {
        /** which picture it is now, made of what it shows: another word, another glass. Main thread, cheap. null: none yet */
        String key();
        /** the screen as LiquidGlass.W x H px with the look's own shade on it, null when it cannot be had. On a thread */
        int[] small();
        /** the memory is short: what it still holds is let go. Main thread */
        void letGo();
    }

    static final long TURN_MS = 600;
    /** a card on its way (it grows with the focus, its row slides) has its picture made when it has stood this long */
    private static final long STOOD_MS = 90;

    private static final ExecutorService MAKER = maker();
    private static ExecutorService maker() {
        ThreadPoolExecutor e = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> { Thread t = new Thread(r, "card-glass"); t.setPriority(Thread.MIN_PRIORITY + 1); return t; });
        e.allowCoreThreadTimeOut(true);
        return e;
    }

    /** the last screen's copy, blurred: the cards of a page are cut out of the same one (the maker's thread only) */
    private static String sheetOf = "";
    private static SoftReference<int[]> sheet = new SoftReference<>(null);

    private static final class Card {
        Bitmap now, was;
        BitmapShader nowShader, wasShader;
        String ground;   // the colours of {@code now}, as the page is told them
        String made = "", wanted = "", look = "";   // made: what the picture is of; look: its photo and level
        long since, turned;   // since when it has been wanted; when the last turn began (0: none on its way)
    }

    private final View host;
    private final Ground ground;
    private final boolean weak;
    private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), plain = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix place = new Matrix();
    private final int[] at = new int[2];
    private Card[] cards = new Card[0];
    private final Runnable made;

    /** over the home's own photo, or the scene that stands there */
    static CardGlass home(View host, Runnable made) { return new CardGlass(host, new Home(host.getContext()), made); }

    /** what stands behind the cards now, as one word */
    String key() { return String.valueOf(weak ? null : ground.key()); }

    /** {@code made}: a card's glass is there, or another one (the page is told what its crests stand on); null: nobody asks */
    CardGlass(View host, Ground ground, Runnable made) {
        this.host = host;
        this.ground = ground;
        this.made = made;
        weak = Ram.low(host.getContext());
    }

    /** card {@code i} of the view, in {@code box} (the host's px), with this level's glass */
    void draw(Canvas c, int i, RectF box, float radius, int level) {
        String key = weak ? null : ground.key();
        Card k = weak || key == null && i >= cards.length ? null : card(i);
        if (key == null) {   // the photo is being changed: the last glass stays until the next one's word is there
            if (k == null || k.now == null) plain(c, box, radius, level); else show(c, k.nowShader, k.now, box, radius, 255);
            return;
        }
        host.getLocationInWindow(at);
        View root = host.getRootView();
        float to = 1080f / Math.max(1, root.getHeight()), across = 1920f / Math.max(1, root.getWidth());
        float l = (at[0] + box.left) * across, t = (at[1] + box.top) * to, r = (at[0] + box.right) * across, b = (at[1] + box.bottom) * to;
        String look = key + "/" + level, want = look + "/" + Math.round(l) + "," + Math.round(t) + "," + Math.round(r) + "," + Math.round(b);
        long now = SystemClock.uptimeMillis();
        if (!want.equals(k.made)) ask(k, want, look, new float[] {l, t, r, b, radius * to}, level, now);
        if (k.now == null) { plain(c, box, radius, level); return; }
        float in = k.turned == 0 ? 1f : Math.min(1f, (now - k.turned) / (float) TURN_MS);
        if (in >= 1f) { k.was = null; k.wasShader = null; k.turned = 0; }
        if (in < 1f) {
            if (k.was != null) show(c, k.wasShader, k.was, box, radius, 255); else plain(c, box, radius, level);
            host.postInvalidateOnAnimation();
        }
        show(c, k.nowShader, k.now, box, radius, Math.round(255 * in));
    }

    private Card card(int i) {
        if (i >= cards.length) { cards = java.util.Arrays.copyOf(cards, i + 1); for (int n = 0; n <= i; n++) if (cards[n] == null) cards[n] = new Card(); }
        return cards[i];
    }

    /** only the first {@code n} cards are there: the pictures of the others are let go */
    void only(int n) { if (cards.length > n) { cards = java.util.Arrays.copyOf(cards, n); picture.setShader(null); } }

    /** the memory is short: every picture is let go, and made again when a card is next drawn */
    void trim() {
        for (Card k : cards) k.wanted = "";   // one on its way is not kept when it comes
        cards = new Card[0];
        picture.setShader(null);   // R-1388: the last drawn picture was held by its paint until the next drawing
        ground.letGo();
        MAKER.execute(() -> { sheetOf = ""; sheet = new SoftReference<>(null); });
    }

    /** no turn of the glass and no picture on its way */
    boolean settled() {
        for (Card k : cards) if (k.turned != 0 || !k.wanted.equals(k.made)) return false;
        return true;
    }

    private void ask(Card k, String want, String look, float[] box, int level, long now) {
        if (want.equals(k.wanted)) return;   // on its way
        k.wanted = want;
        boolean first = k.now == null || !look.equals(k.look);
        Runnable go = () -> {
            if (!want.equals(k.wanted)) return;   // it went on
            MAKER.execute(() -> {
                Made b = null;
                try { b = make(look, box, level); } catch (RuntimeException | OutOfMemoryError ignored) { }   // no memory for it now: the last one, or the plain block
                final Bitmap pic = b == null ? null : b.picture;
                final String colours = b == null ? null : b.ground;
                host.post(() -> {
                    if (!want.equals(k.wanted)) return;
                    if (pic == null) { k.made = want; return; }   // asked again with the next photo or place, not at every drawing
                    boolean turn = !look.equals(k.look) && host.isShown();
                    k.was = turn ? k.now : null;
                    k.wasShader = turn ? k.nowShader : null;
                    k.now = pic;
                    k.ground = colours;
                    k.nowShader = new BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    k.made = want;
                    k.look = look;
                    k.turned = turn ? SystemClock.uptimeMillis() : 0;
                    host.invalidate();
                    if (this.made != null) this.made.run();
                });
            });
        };
        if (first) go.run(); else host.postDelayed(go, STOOD_MS);
    }

    private static final class Made {
        final Bitmap picture; final String ground;
        Made(Bitmap picture, String ground) { this.picture = picture; this.ground = ground; }
    }

    private Made make(String look, float[] k, int level) {
        int[] s = look.equals(sheetOf) ? sheet.get() : null;
        if (s == null) {
            s = ground.small();
            if (s == null) return null;
            LiquidGlass.sheet(s, LiquidGlass.W, LiquidGlass.H, level);
            sheetOf = look;
            sheet = new SoftReference<>(s);
        }
        int w = LiquidGlass.size(k[2] - k[0]), h = LiquidGlass.size(k[3] - k[1]);
        int[] px = LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, k[0], k[1], k[2], k[3], k[4], level, w, h);
        return new Made(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), made == null ? null : LiquidGlass.grounds(px, w, h, ACROSS, DOWN));
    }

    /** one card's picture out of a sheet; px of 1920 x 1080 */
    static Bitmap picture(int[] sheet, float l, float t, float r, float b, float radius, int level) {
        int w = LiquidGlass.size(r - l), h = LiquidGlass.size(b - t);
        return Bitmap.createBitmap(LiquidGlass.card(sheet, LiquidGlass.W, LiquidGlass.H, l, t, r, b, radius, level, w, h), w, h, Bitmap.Config.ARGB_8888);
    }

    private void plain(Canvas c, RectF box, float radius, int level) {
        plain.setColor(GlassStyle.CARD_BLOCKS[level]);
        c.drawRoundRect(box, radius, radius, plain);
    }

    private void show(Canvas c, BitmapShader s, Bitmap b, RectF box, float radius, int alpha) { show(c, picture, place, s, b, box, radius, alpha); }

    static void show(Canvas c, Paint p, Matrix m, BitmapShader s, Bitmap b, RectF box, float radius, int alpha) {
        m.setScale(box.width() / b.getWidth(), box.height() / b.getHeight());
        m.postTranslate(box.left, box.top);
        s.setLocalMatrix(m);
        p.setShader(s);
        p.setAlpha(alpha);
        c.drawRoundRect(box, radius, radius, p);
    }

    /** R-1387: the colours of a card's glass as the page is told them, read on the glass's thread when its picture was made; none yet, or a weak TV: its block over a middle grey */
    private String ground(int i, int level) {
        String g = i < cards.length ? cards[i].ground : null;
        return g != null ? g : BLOCKS[level] != null ? BLOCKS[level] : (BLOCKS[level] = LiquidGlass.grounds(new int[] {GlassStyle.over(GlassStyle.CARD_BLOCKS[level], 0xFF808080)}, 1, 1, ACROSS, DOWN));
    }
    private static final String[] BLOCKS = new String[GlassStyle.CARD_BLOCKS.length];

    /** how finely the page is told of the ground: a card in this many pieces across and down */
    static final int ACROSS = 8, DOWN = 4;

    /**
     * The page is told what its crests stand on (glassGround in template.html): each card's box in the page's own px and its glass's colours, so that a dark blue crest on blue glass gets a
     * soft light behind it. {@code cards}: left, top, right, bottom in {@code host}'s px.
     */
    static void tell(android.webkit.WebView page, View host, CardGlass glass, float[][] cards) {
        if (page == null) return;
        if (glass == null || cards.length == 0) { page.evaluateJavascript("typeof glassGround==='function'&&glassGround('')", null); return; }   // the look's own glass, or no card: no light is needed
        float d = host.getResources().getDisplayMetrics().density;
        int[] h = new int[2], p = new int[2];
        host.getLocationInWindow(h);
        page.getLocationInWindow(p);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < cards.length; i++) {
            float[] k = cards[i];
            s.append(i == 0 ? "" : ";").append(Math.round((k[0] + h[0] - p[0]) / d)).append(',').append(Math.round((k[1] + h[1] - p[1]) / d)).append(',').append(Math.round((k[2] - k[0]) / d)).append(',').append(Math.round((k[3] - k[1]) / d)).append(',');
            s.append(glass.ground(i, GlassStyle.cardGlass() < 0 ? LiquidGlass.CLEAR : GlassStyle.cardGlass()));
        }
        page.evaluateJavascript("typeof glassGround==='function'&&glassGround('" + s + "')", null);
    }

    // ---------------------------------------------------------------- what stands behind

    /** the scene on the home's screen, if one is (MainActivity); held by the home alone */
    private static java.lang.ref.WeakReference<SportGlass.Scene> behind = new java.lang.ref.WeakReference<>(null);
    static void behind(SportGlass.Scene s) { behind = new java.lang.ref.WeakReference<>(s); }

    /** {@code b} as the whole screen shows it (it covers it, in its middle; {@code at}: where the whole picture stands on a screen of w x h), darkened by {@code dim} percent */
    static int[] small(Bitmap b, float[] at, int w, int h, int dim) {
        if (b == null || b.isRecycled()) return null;
        int sw = LiquidGlass.W, sh = LiquidGlass.H;
        Bitmap in = b, half = null;
        while (in.getWidth() >= sw * 4) {   // by halves: a scaling in one step leaves out px, and a light in the photo would jump
            Bitmap n = Bitmap.createScaledBitmap(in, in.getWidth() / 2, in.getHeight() / 2, true);
            if (half != null) half.recycle();
            in = half = n;
        }
        Bitmap out = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        RectF to;
        if (at != null) to = new RectF(at[0] * sw / w, at[1] * sh / h, at[2] * sw / w, at[3] * sh / h);
        else {
            float k = Math.max(sw / (float) b.getWidth(), sh / (float) b.getHeight()), pw = b.getWidth() * k, ph = b.getHeight() * k;
            to = new RectF((sw - pw) / 2, (sh - ph) / 2, (sw + pw) / 2, (sh + ph) / 2);
        }
        Canvas c = new Canvas(out);
        c.drawColor(0xFF000000);
        c.drawBitmap(in, null, to, new Paint(Paint.FILTER_BITMAP_FLAG));
        if (dim > 0) c.drawColor(Math.round(dim * 2.55f) << 24);
        if (half != null) half.recycle();
        int[] px = new int[sw * sh];
        out.getPixels(px, 0, sw, 0, 0, sw, sh);
        out.recycle();
        return px;
    }

    /** the home's own photo (GlassSource keeps a small copy), or the scene that stands there now */
    private static final class Home implements Ground {
        private final Context app;
        private final android.util.DisplayMetrics dm;
        Home(Context c) { app = c.getApplicationContext(); dm = c.getResources().getDisplayMetrics(); }
        private java.lang.ref.WeakReference<Bitmap> shown;   // the scene of the last key, null: the photo. Looked at only: the scene itself holds it (R-1388)
        private int[] frame;
        @Override public String key() {
            SportGlass.Scene scene = behind.get();
            Bitmap s = scene == null ? null : scene.picture();
            int[] f = s == null ? null : scene.frame();
            synchronized (this) { if (s == null) shown = null; else if (shown == null || shown.get() != s) shown = new java.lang.ref.WeakReference<>(s); frame = f; }
            String dim = "/" + GlassStyle.dimPercent();
            if (s != null) return "scene" + System.identityHashCode(s) + "." + s.getGenerationId() + java.util.Arrays.toString(f) + dim;
            String k = GlassSource.stamp(app);
            return k == null ? null : k + dim;
        }
        @Override public int[] small() {
            Bitmap s = null; int[] f;
            synchronized (this) {
                if (shown != null && (s = shown.get()) == null) return null;   // that scene is gone: never the photo in its name
                f = frame;
            }
            int dim = GlassStyle.dimPercent();
            if (s != null) return CardGlass.small(s, ScenePlan.under(s.getWidth(), s.getHeight(), f, dm.widthPixels, dm.heightPixels), dm.widthPixels, dm.heightPixels, dim);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap p = BitmapFactory.decodeFile(GlassSource.photo(app).getPath(), o);
            if (p == null) p = GlassSource.backdrop(app);   // from before the photo's own copy: the blurred one
            return CardGlass.small(p, null, 0, 0, dim);
        }
        @Override public synchronized void letGo() { shown = null; frame = null; }
    }
}
