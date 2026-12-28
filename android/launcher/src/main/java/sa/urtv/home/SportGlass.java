package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * «الملعب»'s cards as soft glass (R-1110; the owner: «the green background is just disturbing ... maybe liquid glass»): behind its page, at the places the page says (FootballFocus.place),
 * over a quiet shade on the photo. The page draws the words and the one card with the focus. R-1420: the glass is the person's own level of «زجاج البطاقات», the clear one until they choose
 * (CardGlass: one small picture a card, made off the UI thread). Another photo or level turns over softly; a card that moves, goes or comes is followed in the same call that moves its focus.
 * A weak TV, or no photo known yet: plain blocks.
 */
final class SportGlass extends View {
    private static final int RADIUS = 36;   // of 1080, as the page's cards

    /** R-1127: what stands behind the cards while it is a scene of «الآفاق»; null: one of the home's wall photos, of which GlassSource keeps the small copy */
    interface Scene { Bitmap picture(); int[] frame(); }

    private final android.webkit.WebView page;
    private final CardGlass glass;
    private final int screenH;
    private final Paint shade = new Paint();
    private final RectF box = new RectF();
    private int[][] cards = new int[0][];
    private boolean light;

    /** {@code page}: the words over it */
    SportGlass(Context c, boolean light, android.webkit.WebView page) {
        super(c);
        this.page = page;
        glass = CardGlass.home(this, this::tell);
        screenH = c.getResources().getDisplayMetrics().heightPixels;
        this.light = light;
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setAlpha(0f);   // until the page has said where its cards are
    }

    /** the level this look wears: the person's own, else the clear one */
    static int level() { int l = GlassStyle.cardGlass(); return l < 0 ? LiquidGlass.CLEAR : l; }

    /** the home's photo, its scene or the level is another one now: the glass is made on a thread and shown when it is ready */
    void read() { invalidate(); }

    /** the shade on the photo follows the home's light, as the words of its top line do; the cards' words are white in both */
    void light(boolean on) { if (on != light) { light = on; shade.setShader(null); } invalidate(); }

    /** each card's left, top, right and bottom in this view's px */
    void cards(int[][] next) {
        if (java.util.Arrays.deepEquals(next, cards)) return;
        boolean first = cards.length == 0;
        cards = next;
        glass.only(cards.length);
        invalidate();
        if (!first) return;
        if (Ram.low(getContext())) setAlpha(1f); else animate().alpha(1f).setDuration(200).start();   // with the page's own words (#fs)
    }

    /** the page is told what its crests stand on */
    void tell() {
        float[][] k = new float[cards.length][];
        for (int i = 0; i < k.length; i++) k[i] = new float[] {cards[i][0], cards[i][1], cards[i][2], cards[i][3]};
        CardGlass.tell(page, this, glass, k);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shade.setShader(null); }   // the prayer's strip makes the page lower

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (h == 0 || cards.length == 0) return;
        if (shade.getShader() == null) {
            Bitmap strip = Bitmap.createBitmap(SportShade.picture(h, light ? 0xF4F3F1 : 0x0C0A0E), SportShade.WIDE, h, Bitmap.Config.ARGB_8888);   // R-1144: made by the CPU, no gradient of the chip
            shade.setShader(new BitmapShader(strip, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP));
        }
        c.drawRect(0, 0, w, h, shade);
        for (int i = 0; i < cards.length; i++) {
            box.set(cards[i][0], cards[i][1], cards[i][2], cards[i][3]);
            glass.draw(c, i, box, RADIUS * screenH / 1080f, level());
        }
    }
}
