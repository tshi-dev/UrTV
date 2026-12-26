package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewGroup;

import java.util.List;

/**
 * R-1100 the whole market under the chart: the 30 companies as blocks, green and red by the day's change (stronger for more, with its arrow), wider for more money traded
 * (MarketRules.heat). Their places are worked out once for a list of companies: a new price changes a block's colour and number, never where it is.
 */
final class MarketHeat extends ViewGroup {
    interface Host {
        void on(String code);
        void open(String code);
        void hold(String code, View block);
    }

    /** one company: its short name, its change (NaN: no price), and the money traded today */
    static final class Item {
        final String code, name;
        final double pct, money;
        Item(String code, String name, double pct, double money) { this.code = code; this.name = name; this.pct = pct; this.money = money; }
    }

    private static final int GAP = 4, PAD = 7;

    private final MarketInk ink;
    private final Host host;
    private final TextPaint name, change;
    private Item[] items = new Item[0];
    private Block[] blocks = new Block[0];
    private MarketRules.Heat plan;
    private String key = "";
    private int plannedFor;
    private float deep;

    MarketHeat(Context c, MarketInk ink, Host host) {
        super(c);
        this.ink = ink;
        this.host = host;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        name = ink.pen(ink.regular, 12.5f);
        change = ink.pen(ink.regular, 11.5f);
    }

    /** the most traded first; the same companies keep the places they have */
    void show(List<Item> now) {
        StringBuilder k = new StringBuilder();
        java.util.List<String> have = new java.util.ArrayList<>();
        for (Item i : now) have.add(i.code);
        java.util.Collections.sort(have);
        for (String s : have) k.append(s).append(',');
        if (!key.contentEquals(k)) {
            key = k.toString();
            plan = null;
            items = now.toArray(new Item[0]);
            java.util.Arrays.sort(items, (a, b) -> Double.compare(b.money, a.money));
            seat();
            requestLayout();
        } else for (Item n : now) for (int i = 0; i < items.length; i++) if (items[i].code.equals(n.code)) items[i] = n;
        for (int i = 0; i < blocks.length; i++) blocks[i].set(items[i]);
    }

    /** a block for each company of now, from those that are there: the one with the remote stays (R-1105), with its company, or with the one that has its place when that is gone */
    private void seat() {
        int n = items.length, had = focused(), at = Math.min(had, n - 1);
        java.util.ArrayDeque<Block> free = new java.util.ArrayDeque<>(java.util.Arrays.asList(blocks));
        Block[] next = new Block[n];
        if (at >= 0) {
            for (int i = 0; i < n; i++) if (items[i].code.equals(blocks[had].it.code)) at = i;
            next[at] = blocks[had];
            free.remove(blocks[had]);
        }
        for (int i = 0; i < n; i++) if (next[i] == null && (next[i] = free.poll()) == null) addView(next[i] = new Block(getContext()));
        for (Block b : free) removeView(b);
        blocks = next;
    }

    int count() { return blocks.length; }

    int focused() { for (int i = 0; i < blocks.length; i++) if (blocks[i].hasFocus()) return i; return -1; }

    boolean stand(int i) { return i >= 0 && i < blocks.length && blocks[i].requestFocus(); }

    int row(int i) { return plan == null ? 0 : plan.row[i]; }

    /** the next block of the same row in reading order (1) or back (-1); -1 at its end */
    int beside(int i, int by) { int to = i + by; return plan == null || to < 0 || to >= blocks.length || plan.row[to] != plan.row[i] ? -1 : to; }

    /** the block of {@code row} that stands at this place of the view (px from its left); -1 when there is no such row */
    int at(int row, float x) { return plan == null ? -1 : MarketRules.under(plan, row, ink.rtl ? getWidth() - x : x); }

    float middle(int i) { return (blocks[i].getLeft() + blocks[i].getRight()) / 2f; }

    @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = getWidth(), n = items.length;
        if (n == 0 || w == 0) return;
        if (plan == null || plannedFor != w) {
            plannedFor = w;
            double[] money = new double[n];
            float[] least = new float[n], full = new float[n];
            name.setTextSize(ink.sp(12.5f));
            change.setTextSize(ink.sp(11.5f));
            for (int i = 0; i < n; i++) {
                money[i] = items[i].money;
                float words = name.measureText(items[i].name) + 2 * ink.dp(PAD) + ink.dp(5), arrow = change.getTextSize() * 0.92f;
                least[i] = words + arrow;
                full[i] = words + arrow + change.measureText(ink.pct(8.88, 1) + (ink.latin ? "" : "٪"));   // as wide as a change can be: tomorrow's has the room too
            }
            plan = MarketRules.heat(money, least, full, 3, w, ink.dp(GAP));
            name.setTextSize(ink.sp(12.5f) * plan.scale);
            change.setTextSize(ink.sp(11.5f) * plan.scale);
            deep = MarketInk.deep(name);
        }
        int rows = plan.row[n - 1] + 1, h = (getHeight() - ink.dp(GAP) * (rows - 1)) / rows;
        for (int i = 0; i < n; i++) {
            int x = Math.round(plan.x[i]), bw = Math.round(plan.w[i]), y = plan.row[i] * (h + ink.dp(GAP));
            if (ink.rtl) x = w - x - bw;
            blocks[i].measure(MeasureSpec.makeMeasureSpec(bw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            blocks[i].layout(x, y, x + bw, y + h);
        }
    }

    private final class Block extends View {
        private Item it;
        private Drawable rest, lit;
        private String number = "";
        private int dir;

        Block(Context c) {
            super(c);
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setLongClickable(true);
            setOnClickListener(v -> host.open(it.code));
            setOnLongClickListener(v -> { host.hold(it.code, v); return true; });
            setOnFocusChangeListener((v, has) -> { ground(); if (has) host.on(it.code); });
        }

        void set(Item i) {
            if (it != null && it.code.equals(i.code) && Double.compare(it.pct, i.pct) == 0) { it = i; return; }
            boolean other = it != null && !it.code.equals(i.code);
            it = i;
            dir = MarketRules.dir(i.pct);
            number = Double.isNaN(i.pct) ? "" : ink.pct(i.pct, 1);
            rest = GlassPaint.fill(getContext(), MarketRules.block(i.pct), 8, 0);
            ground();
            setContentDescription(i.name + (Double.isNaN(i.pct) ? "" : S.sep() + ink.said(i.pct)));
            invalidate();
            if (other && hasFocus()) host.on(i.code);
        }

        private void ground() {
            if (hasFocus() && lit == null) lit = GlassPaint.focused(getContext(), ink.look, 8);
            setBackground(hasFocus() ? lit : rest);
        }

        @Override protected void onDraw(Canvas g) {
            boolean on = hasFocus(), pct = plan != null && plan.percent && !number.isEmpty();
            float gap = ink.dp(5), nw = name.measureText(it.name), cw = pct ? ink.changeWidth(change, number, dir) : dir == 0 ? 0 : ink.arrowWidth(change);
            float all = nw + (cw > 0 ? gap + cw : 0), left = (getWidth() - all) / 2, base = MarketRules.line(MarketInk.base(name, getHeight() / 2f), deep, getHeight() - ink.dp);
            name.setColor(on ? ink.look.onFocus : 0xFFFFFFFF);
            change.setColor(on ? ink.change(it.pct, MarketRules.FOCUS) : 0xFFFFFFFF);
            ink.start(g, it.name, ink.rtl ? left + all : left, base, name);
            if (cw <= 0) return;
            float x = ink.rtl ? left : left + nw + gap;
            if (pct) ink.change(g, change, number, dir, x, base); else ink.arrowOnly(g, change, dir, x, base);
        }
    }
}
