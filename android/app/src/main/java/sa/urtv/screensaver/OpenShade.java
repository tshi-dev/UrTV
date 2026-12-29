package sa.urtv.screensaver;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * The screensaver page's own shades over its photo (.veil, .top-veil and .bottom-veil), and where it lays the photo. For the opening (SaverOpening) and, R-1450, for the home's
 * last moment before it: the two pictures must be one. The same file in both apps but its package (tests/home_to_saver_test.py).
 */
final class OpenShade {
    private OpenShade() { }
    static final int W = 192, H = 108;

    /** small, drawn as large as the screen: how much black lies over the photo, and its shade from top to bottom */
    static Bitmap of(float dark, boolean veil) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        over(new Canvas(b), dark, veil);
        return b;
    }

    static void over(Canvas g, float dark, boolean veil) {
        g.drawColor(Math.round(Math.max(0, Math.min(1, dark)) * 255) << 24);
        if (veil) {
            shade(g, new LinearGradient(0, 0, 0, H, new int[] {0x9E030A07, 0x4D030A07, 0x1F030A07, 0x6B030A07, 0xE0020604}, new float[] {0, 0.22f, 0.46f, 0.74f, 1}, Shader.TileMode.CLAMP), 0);
            shade(g, new RadialGradient(0.22f * W, 0.34f * H, W, 0x6B030E09, 0x00030E09, Shader.TileMode.CLAMP), 0);
            shade(g, new RadialGradient(0, 0, 0.5f * W, 0xD1020906, 0x00020906, Shader.TileMode.CLAMP), 0);
            shade(g, new LinearGradient(0, 0.7f * H, 0, H, new int[] {0x00020704, 0x8C020704, 0xDB020604}, new float[] {0, 0.42f, 1}, Shader.TileMode.CLAMP), 0.7f * H);
        }
    }

    private static void shade(Canvas g, Shader s, float top) {
        Paint p = new Paint();
        p.setShader(s);
        g.drawRect(0, top, W, H, p);
    }

    /** where a photo of pw x ph lies on a screen of w x h (left, top, right, bottom): 0 as the home has it (over the whole screen, its middle), 1 as the page (a quarter from its top, 3 % larger) */
    static float[] frame(int pw, int ph, int w, int h, float to) {
        float k = Math.max(w / (float) pw, h / (float) ph) * (1 + 0.03f * to), x = pw * k, y = ph * k, left = (w - x) / 2, top = (h - y) * (0.5f - 0.24f * to);
        return new float[] {left, top, left + x, top + y};
    }
}
