package sa.urtv.home;

import android.graphics.*;
import android.view.View;
import java.lang.ref.WeakReference;

/** tests/card_glass_test.py: the cards' glass on small stand-ins of Android: what the page is told costs the screen's thread nothing (R-1387), and a trim lets every picture go (R-1388). */
public final class CardGlassRun {
    static final class Behind implements CardGlass.Ground {
        int made; boolean let;
        @Override public String key() { return "p"; }
        @Override public int[] small() { made++; int[] p = new int[LiquidGlass.W * LiquidGlass.H]; for (int i = 0; i < p.length; i++) p[i] = 0xFF000000 | (i % LiquidGlass.W * 255 / LiquidGlass.W) << 16 | 0x4060; return p; }
        @Override public void letGo() { let = true; }
    }

    static void wait(View v, CardGlass g) throws Exception { for (int i = 0; i < 400 && !(v.run() == 0 && g.settled()); i++) Thread.sleep(10); v.run(); }
    static boolean gone(WeakReference<?> w) throws Exception { for (int i = 0; i < 60 && w.get() != null; i++) { System.gc(); Thread.sleep(10); } return w.get() == null; }

    public static void main(String[] a) throws Exception {
        GlassStyle.previewGlass("clear");
        View v = new View(new android.content.Context());
        android.webkit.WebView page = new android.webkit.WebView();
        Behind b = new Behind();
        float[][] at = {{100, 100, 700, 500}, {800, 100, 1400, 500}};
        int[] told = new int[1];
        CardGlass[] me = new CardGlass[1];
        CardGlass g = me[0] = new CardGlass(v, b, () -> { told[0]++; CardGlass.tell(page, v, me[0], at); });
        Canvas c = new Canvas();
        Runnable draw = () -> { for (int i = 0; i < 2; i++) g.draw(c, i, new RectF(at[i][0], at[i][1], at[i][2], at[i][3]), 28, LiquidGlass.CLEAR); };
        CardGlass.tell(page, v, g, at);
        String before = page.last;
        draw.run(); wait(v, g); draw.run();
        System.out.println("read=" + Bitmap.read + " told=" + told[0] + " copies=" + b.made);
        String[] cards = page.last.substring(page.last.indexOf("('") + 2, page.last.lastIndexOf("')")).split(";");
        int[] s = LiquidGlass.sheet(new Behind().small(), LiquidGlass.W, LiquidGlass.H, LiquidGlass.CLEAR);
        boolean right = cards.length == 2, block = before.contains(String.format("%06x", GlassStyle.over(GlassStyle.CARD_BLOCKS[LiquidGlass.CLEAR], 0xFF808080) & 0xFFFFFF));
        for (int i = 0; i < cards.length; i++) {
            int w = LiquidGlass.size(600), h = LiquidGlass.size(400);
            int[] px = LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, at[i][0], at[i][1], at[i][2], at[i][3], 28, LiquidGlass.CLEAR, w, h);
            StringBuilder want = new StringBuilder();
            for (int y = 0; y < 4; y++) for (int x = 0; x < 8; x++) want.append(String.format("%06x", LiquidGlass.mean(px, w, h, x / 8f, y / 4f, (x + 1) / 8f, (y + 1) / 4f) & 0xFFFFFF));
            right &= cards[i].endsWith("," + want);
        }
        System.out.println("colours=" + right + " block=" + block);
        WeakReference<Bitmap> pic = new WeakReference<>(Bitmap.last);
        Bitmap.last = null; BitmapShader.last = null;
        g.trim();
        System.out.println("trimmed=" + gone(pic) + " let=" + b.let);
        draw.run(); wait(v, g);
        System.out.println("again=" + (Bitmap.last != null) + " copies=" + b.made);
        // the home's own ground: a scene that leaves is not held by it
        View h = new View(new android.content.Context());
        CardGlass home = CardGlass.home(h, null);
        Bitmap[] one = {new Bitmap()};
        SportGlass.Scene scene = new SportGlass.Scene() { public Bitmap picture() { return one[0]; } public int[] frame() { return null; } };
        CardGlass.behind(scene);
        home.key();
        WeakReference<Bitmap> left = new WeakReference<>(one[0]);
        one[0] = null; Bitmap.last = null;
        System.out.println("scene=" + gone(left) + " " + (scene.picture() == null) + " " + home.hashCode() * 0);
        System.exit(0);
    }
}
