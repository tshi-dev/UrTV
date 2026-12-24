package sa.urtv.home.phone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Draws a QrCode black on white with the four-module quiet zone around it, as large as the view allows (a square); or, on a card that is its quiet zone, in the card's own ink ({@link #onCard}). */
public final class QrView extends View {
    private QrCode code;
    private int ink = 0xFF000000, paper = 0xFFFFFFFF, quiet = 4;
    private final Paint paint = new Paint();

    public QrView(Context c) {
        super(c);
        paint.setAntiAlias(false);
    }

    public void setCode(QrCode q) {
        code = q;
        invalidate();
    }

    /** the card under it is the light around the code: {@code paper} is the card's colour, and at least four modules of it are left on every side by whoever places this view */
    public void onCard(int ink, int paper) {
        this.ink = ink;
        this.paper = paper;
        quiet = 0;
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        int side = Math.min(MeasureSpec.getSize(w), MeasureSpec.getSize(h) > 0 && MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED ? MeasureSpec.getSize(h) : MeasureSpec.getSize(w));
        setMeasuredDimension(side, side);
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setColor(paper);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        if (code == null) return;
        int n = code.size + 2 * quiet;   // four modules of white on each side
        int side = Math.min(getWidth(), getHeight());
        // whole pixels per module when they fit (sharp edges, every module the same size: easier for a phone's camera), centred in the view
        float cell = side >= n ? (float) Math.floor(side / (float) n) : side / (float) n;
        float x0 = (getWidth() - cell * n) / 2f + quiet * cell, y0 = (getHeight() - cell * n) / 2f + quiet * cell;
        paint.setColor(ink);
        for (int y = 0; y < code.size; y++) {
            for (int x = 0; x < code.size; x++) {
                if (code.dark(x, y)) canvas.drawRect(x0 + x * cell, y0 + y * cell, x0 + (x + 1) * cell, y0 + (y + 1) * cell, paint);
            }
        }
    }
}
