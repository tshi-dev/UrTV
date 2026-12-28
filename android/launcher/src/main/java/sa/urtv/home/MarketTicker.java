package sa.urtv.home;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.text.TextPaint;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import java.util.List;

/**
 * R-1100 the moving line on top of the stocks page: the markets of the world, one after the other, gliding slowly in reading order. It is drawn once, twice as
 * long as it is, and one translation moves it (no layout, no drawing again); a round ends where it began. It stands still on a weak TV, where the person
 * turned motion off, while the page is not in front, and when it fits as it is.
 */
final class MarketTicker extends FrameLayout {
    /** one market: its name, its price as it is shown, its change (NaN: a rate that has none) */
    static final class Item {
        final String name, price;
        final double pct;
        Item(String name, String price, double pct) { this.name = name; this.price = price; this.pct = pct; }
        boolean same(Item o) { return name.equals(o.name) && price.equals(o.price) && Double.compare(pct, o.pct) == 0; }
    }

    private static final float GAP = 29, INNER = 7;

    private final MarketInk ink;
    private final TextPaint name, price, change;
    private final Strip strip;
    private final boolean still;
    private Item[] items = new Item[0];
    private String[] number = new String[0];
    private float[] wide = new float[0];
    private float round, lead;
    private boolean front;
    private ObjectAnimator glide;

    MarketTicker(Context c, MarketInk ink, boolean weak) {
        super(c);
        this.ink = ink;
        still = weak || !ValueAnimator.areAnimatorsEnabled();
        name = ink.pen(ink.regular, 15);
        price = ink.pen(ink.medium, 17);
        change = ink.pen(ink.medium, 15);
        name.setColor(ink.look.text);
        price.setColor(ink.look.text);
        setClipChildren(true);
        setBackgroundColor(ink.look.light ? 0x66FFFFFF : 0x80050A12);
        strip = new Strip(c);
        addView(strip, new LayoutParams(-1, -1));
    }

    void show(List<Item> now) {
        boolean same = now.size() == items.length;
        for (int i = 0; same && i < items.length; i++) same = now.get(i).same(items[i]);
        if (same) return;
        items = now.toArray(new Item[0]);
        number = new String[items.length];
        wide = new float[items.length];
        round = 0;
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < items.length; i++) {
            Item t = items[i];
            number[i] = Double.isNaN(t.pct) ? null : ink.pct(t.pct, 2);
            wide[i] = name.measureText(t.name) + ink.dp(INNER) + price.measureText(t.price) + (number[i] == null ? 0 : ink.dp(INNER) + ink.changeWidth(change, number[i], MarketRules.dir(t.pct)));
            round += wide[i] + ink.dp(GAP);
            all.append(all.length() > 0 ? S.sep() : "").append(t.name).append(' ').append(t.price);
        }
        setContentDescription(all);
        strip.requestLayout();
        strip.invalidate();
        post(this::move);   // its width is known after the layout
    }

    /** the page is in front (and nothing lies over it), or not */
    void front(boolean on) {
        if (front == on) return;
        front = on;
        move();
    }

    private boolean fits() { return round <= getWidth() - lead; }

    /** from where it stands: a new price does not send it back to its beginning */
    private void move() {
        if (glide != null) { glide.cancel(); glide = null; }
        if (getWidth() == 0 || items.length == 0) return;
        if (still || fits()) { strip.setTranslationX(0); return; }
        if (!front) return;
        float at = Math.abs(strip.getTranslationX()) % round, to = ink.rtl ? round : -round;
        glide = ObjectAnimator.ofFloat(strip, View.TRANSLATION_X, 0, to);
        glide.setInterpolator(new LinearInterpolator());
        glide.setDuration(MarketRules.round(round / ink.dp));
        glide.setRepeatCount(ValueAnimator.INFINITE);
        glide.setCurrentFraction(at / round);
        glide.start();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        lead = Math.round(getWidth() * 0.05f);
        int w = Math.max(getWidth(), Math.round(round * 2 + lead)), h = b - t;
        if (ink.rtl) strip.layout(getWidth() - w, 0, getWidth(), h); else strip.layout(0, 0, w, h);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        front = false;
        if (glide != null) { glide.cancel(); glide = null; }
    }

    private final class Strip extends View {
        Strip(Context c) { super(c); }

        @Override public boolean hasOverlappingRendering() { return false; }

        @Override protected void onDraw(Canvas g) {
            float y = getHeight() / 2f, x = lead;
            int rounds = still || fits() ? 1 : 2;
            for (int k = 0; k < rounds; k++) {
                for (int i = 0; i < items.length; i++) {
                    if (still && x + wide[i] > getWidth() - lead + 1) return;   // it does not move: only what is whole
                    one(g, i, ink.rtl ? getWidth() - x : x, y);
                    x += wide[i] + ink.dp(GAP);
                }
            }
        }

        private void one(Canvas g, int i, float at, float y) {
            Item t = items[i];
            float dir = ink.rtl ? -1 : 1, base = MarketInk.base(name, y);
            ink.start(g, t.name, at, base, name);
            at += dir * (name.measureText(t.name) + ink.dp(INNER));
            ink.start(g, t.price, at, base, price);
            if (number[i] == null) return;
            at += dir * (price.measureText(t.price) + ink.dp(INNER));
            int d = MarketRules.dir(t.pct);
            float w = ink.changeWidth(change, number[i], d);
            change.setColor(ink.change(t.pct, MarketRules.TILE));
            ink.change(g, change, number[i], d, ink.rtl ? at - w : at, base);
        }
    }
}
