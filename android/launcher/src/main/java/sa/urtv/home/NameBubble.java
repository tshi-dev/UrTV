package sa.urtv.home;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

/**
 * R-1561 «رَحب» with its cards hidden: the small dark ground of the focused app's name, over its icon (the approved picture). The name's view keeps one box whatever
 * its words are (R-781: no layout at an arrow), so the ground is drawn round the words in its middle. Numbers are px of 1080.
 */
final class NameBubble extends Drawable {
    static final int TEXT = 27, PAD = 24, RADIUS = 16, GAP = 8;
    static int high(float k) { return Math.round(56 * k); }

    private final TextView name;
    private final float k;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    NameBubble(TextView name, int screenH) { this.name = name; k = screenH / 1080f; paint.setColor(0xB8141220); }

    @Override public void draw(Canvas c) {
        CharSequence s = name.getText();
        if (s.length() == 0) return;
        float half = name.getPaint().measureText(s, 0, s.length()) / 2f + PAD * k, mid = getBounds().exactCenterX();
        c.drawRoundRect(mid - half, getBounds().top, mid + half, getBounds().bottom, RADIUS * k, RADIUS * k, paint);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
