package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * R-1100 the stocks page as a trading room: the person's stocks at the start, the big screen beside them (MarketBoard), what is known of the day under it, the whole
 * market at the bottom (MarketHeat). It is built once and lives as long as the page: a new price is set into the views that are there, and a step of the
 * remote changes the big screen in the same frame. Its own keys are here, so an arrow always goes to the place beside: the list, the periods, the market.
 */
final class MarketRoom extends ViewGroup {
    interface Host {
        /** the stock of this code over a period, ready to be drawn; from memory */
        MarketBoard.Page page(String code, int period);
        /** what is known of its day and its year: {name, value} pairs, six at the most */
        List<String[]> facts(String code);
        void open(String code);
        void hold(String code);
        void add();
        /** up from the first row: the words over the list */
        boolean up();
        /** the big screen follows this one now (live prices are asked for it too) */
        void on(String code);
        /** a row was put in another place; {@code done}: the person let it go there */
        void move(String code, int by, boolean done);
    }

    /** one of the person's stocks */
    static final class Item {
        final String code, name, price;
        final double pct;
        final double[] line;
        Item(String code, String name, String price, double pct, double[] line) { this.code = code; this.name = name; this.price = price; this.pct = pct; this.line = line; }
    }

    /** rows that stand under one another without moving */
    static final int SEEN = 6;

    private final MarketInk ink;
    private final Host host;
    private final boolean weak;
    final MarketBoard board;
    private final Facts facts;
    final MarketHeat heat;
    private final View list;   // the rows' window
    private final Shelf shelf;
    private final List<Row> rows = new ArrayList<>();
    private final TextPaint name, price, change;
    private List<Item> items = new ArrayList<>();
    private int first, period, valueWidth;
    private int seen = SEEN, up, down0;   // rows of the list, and what the room has over it and under it when a part of the page is hidden (R-1106)
    private String shown = "", moving;

    MarketRoom(Context c, MarketInk ink, boolean weak, Host host) {
        super(c);
        this.ink = ink;
        this.host = host;
        this.weak = weak;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);   // every place in it is worked out for the language here
        name = ink.pen(ink.medium, 17.5f);
        price = ink.pen(ink.medium, 17);
        change = ink.pen(ink.medium, 13);
        list = shelf = new Shelf(c);
        addView(list);
        board = new MarketBoard(c, ink, weak, new MarketBoard.Host() {
            @Override public void period(int k) { period = k; big(true); }
            @Override public void open() { if (!shown.isEmpty()) host.open(shown); }
        });
        addView(board);
        facts = new Facts(c);
        addView(facts);
        heat = new MarketHeat(c, ink, new MarketHeat.Host() {
            @Override public void on(String code) { MarketRoom.this.on(code); }
            @Override public void open(String code) { host.open(code); }
            @Override public void hold(String code, View v) { host.hold(code); }
        });
        addView(heat);
    }

    // ---------------------------------------------------------------- what it shows

    /** R-1106: the line over the page and the companies under the chart, shown or not. The list and the chart take the room of what is hidden, in as many rows as fit at their own height */
    void parts(boolean line, boolean companies) {
        up = line ? 0 : UP;
        down0 = companies ? 0 : DOWN;
        seen = MarketRules.rows(line, companies);
        heat.setVisibility(companies ? VISIBLE : GONE);
        requestLayout();
    }

    /** the room of the moving line, and of the companies with the gap over them, in the picture's dp */
    static final int UP = 47, DOWN = 94;

    /** the prices as they are now, in the views that are there */
    void show(List<Item> mine, List<MarketHeat.Item> market) {
        int at = focusedRow();
        items = mine;
        valueWidth = ink.dp(58);
        for (Item i : mine) {
            float w = Math.max(price.measureText(i.price), Double.isNaN(i.pct) ? 0 : ink.changeWidth(change, ink.pct(i.pct, 2), MarketRules.dir(i.pct)));
            valueWidth = Math.max(valueWidth, (int) Math.ceil(w));
        }
        int n = mine.size() + 1;   // the last row adds one
        while (rows.size() < n) { Row r = new Row(getContext()); rows.add(r); shelf.addView(r); }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (i >= n) { r.setVisibility(GONE); continue; }
            r.setVisibility(VISIBLE);
            r.set(i < mine.size() ? mine.get(i) : null);
        }
        if (at >= n - 1 && at > 0 && !rows.get(Math.min(at, n - 1)).hasFocus()) rows.get(Math.max(0, n - 2)).requestFocus();   // the stock that stood there is gone: the one before it
        glide(MarketRules.first(first, Math.max(0, focusedRow() < 0 ? first : focusedRow()), n, seen), false);
        boolean below = heat.focused() >= 0;
        heat.show(market);
        if (shown.isEmpty() || !has(shown)) shown = mine.isEmpty() ? MarketData.TASI : mine.get(0).code;
        shelf.requestLayout();
        if (below && heat.focused() < 0) enter();   // no block is left
        big(false);
    }

    private boolean has(String code) {
        if (MarketData.TASI.equals(code)) return true;
        for (Item i : items) if (i.code.equals(code)) return true;
        for (String[] t : MarketData.TADAWUL) if (t[0].equals(code)) return true;
        return false;
    }

    /** the big screen shows this one, in this frame */
    void on(String code) {
        if (code == null || code.equals(shown)) return;
        shown = code;
        host.on(code);
        big(true);
    }

    String shown() { return shown; }

    private void big(boolean soft) {
        board.show(host.page(shown, period), soft);
        facts.show(host.facts(shown));
        for (Row r : rows) r.mark();
    }

    /** the session's words and the breath of the last point, as the minute goes */
    void minute() { big(false); }

    void front(boolean on) { board.front(on); if (!on && moving != null) drop(); }

    // ---------------------------------------------------------------- the remote

    private int focusedRow() { for (int i = 0; i < rows.size(); i++) if (rows.get(i).getVisibility() == VISIBLE && rows.get(i).hasFocus()) return i; return -1; }

    private int count() { return items.size() + 1; }

    /** down from the words, or back from a card: the row of the stock that is shown, else the first */
    boolean enter() {
        for (int i = 0; i < items.size(); i++) if (items.get(i).code.equals(shown)) return stand(i);
        return stand(0);
    }

    boolean stand(int i) {
        i = Math.max(0, Math.min(count() - 1, i));
        if (i >= rows.size()) return false;
        glide(MarketRules.first(first, i, count(), seen), true);
        return rows.get(i).requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (moving != null && carry(e)) return true;
        int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN && k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View was = findFocus();
        if (was == null) return super.dispatchKeyEvent(e);
        if (step(k) && findFocus() != was) playSoundEffect(SoundEffectConstants.getContantForFocusDirection(k == KeyEvent.KEYCODE_DPAD_UP ? FOCUS_UP : k == KeyEvent.KEYCODE_DPAD_DOWN ? FOCUS_DOWN : k == KeyEvent.KEYCODE_DPAD_LEFT ? FOCUS_LEFT : FOCUS_RIGHT));
        return true;   // at an edge the arrow stays where it is
    }

    private boolean step(int k) {
        boolean up = k == KeyEvent.KEYCODE_DPAD_UP, down = k == KeyEvent.KEYCODE_DPAD_DOWN, on = k == Dir.forwardKey();
        int row = focusedRow(), block = heat.focused();
        if (row >= 0) {
            if (up) return row > 0 ? stand(row - 1) : host.up();
            if (down) return row < count() - 1 ? stand(row + 1) : heat.stand(heat.at(0, list.getLeft() + list.getWidth() / 2f - heat.getLeft()));
            return on && row < items.size() && times();
        }
        if (block >= 0) {
            if (up) {
                if (heat.row(block) > 0) return heat.stand(heat.at(heat.row(block) - 1, heat.middle(block)));
                float x = heat.getLeft() + heat.middle(block);
                return x >= list.getLeft() && x <= list.getRight() || !times() ? stand(Math.min(count(), first + seen) - 1) : true;
            }
            if (down) return heat.stand(heat.at(heat.row(block) + 1, heat.middle(block)));
            return heat.stand(heat.beside(block, on ? 1 : -1));
        }
        for (int i = 0; i < board.words.length; i++) {
            if (!board.words[i].hasFocus()) continue;
            if (down) return heat.stand(heat.at(0, board.getLeft() + (board.words[i].getLeft() + board.words[i].getRight()) / 2f - heat.getLeft()));
            if (up) return false;
            if (on) return i < board.words.length - 1 && board.words[i + 1].requestFocus();
            return i > 0 ? board.words[i - 1].requestFocus() : enter();
        }
        return false;
    }

    /** the periods, at the one that is chosen: nothing changes by going there */
    private boolean times() { return board.page().periods && board.words[period].requestFocus(); }

    // ---------------------------------------------------------------- a stock put in another place

    /** the row is picked up: up and down carry it, OK or Back puts it down */
    void lift(String code) {
        moving = code;
        for (int i = 0; i < items.size(); i++) if (items.get(i).code.equals(code)) stand(i);
        for (Row r : rows) { r.mark(); r.invalidate(); }   // R-1165: its ground stays the same, so only this draws the arrows
    }

    private void drop() {
        String code = moving;
        moving = null;
        for (Row r : rows) { r.mark(); r.invalidate(); }
        host.move(code, 0, true);
    }

    private boolean carry(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BACK, arrow = k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!ok && !arrow) return false;
        if (e.getAction() == KeyEvent.ACTION_UP) { if (ok && down) { down = false; drop(); } return true; }
        if (ok) { if (e.getRepeatCount() == 0) down = true; return true; }   // the press that opened the choice is over first
        int by = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (by == 0) return true;
        String code = moving;
        host.move(code, by, false);   // the list comes back in its new order (show)
        for (int i = 0; i < items.size(); i++) if (items.get(i).code.equals(code)) stand(i);
        return true;
    }

    private boolean down;

    boolean carrying() { return moving != null; }

    // ---------------------------------------------------------------- places (the picture: 1920 x 1080, half of it in dp)

    @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }

    private static void put(View v, int x, int y, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(x, y, x + w, y + h);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = getWidth();
        float u = getHeight() / 540f;   // the page is as high as the screen
        int side = Math.round(w * 0.05f), start = Math.round(270 * u), gap = Math.round(13 * u), big = w - 2 * side - start - gap, top = Math.round(up * u), low = Math.round(down0 * u);
        put(list, ink.rtl ? w - side - start : side, Math.round(112.5f * u) - top, start, Math.round(313.5f * u) + top + low);
        int x = ink.rtl ? side : side + start + gap;
        put(board, x, Math.round(78 * u) - top, big, Math.round(290 * u) + top + low);
        put(facts, x, Math.round(376 * u) + low, big, Math.round(50 * u));
        put(heat, side, Math.round(436 * u), w - 2 * side, Math.round(84 * u));
    }

    // ---------------------------------------------------------------- the list

    private float pitch() { return (shelf.getHeight() + ink.dp(4.5f)) / (float) seen; }

    private void glide(int to, boolean soft) {
        if (to == first && soft) return;
        first = to;
        shelf.glide(-to * pitch(), soft && !weak);
    }

    /** the rows under one another; the ones that do not fit come by one translation of them all, a whole row at a time */
    private final class Shelf extends ViewGroup {
        Shelf(Context c) { super(c); setClipChildren(true); setLayoutDirection(LAYOUT_DIRECTION_LTR); }

        void glide(float y, boolean soft) {
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                v.animate().cancel();
                if (soft) v.animate().translationY(y).setDuration(Motion.MS).setInterpolator(Motion.ease()).start(); else v.setTranslationY(y);
            }
        }

        @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < rows.size(); i++) put(rows.get(i), 0, Math.round(i * pitch()), getWidth(), Math.round(pitch() - ink.dp(4.5f)));
            if (changed) glide(-first * pitch(), false);
        }
    }

    private final class Row extends View {
        private Item it;
        private Drawable rest, chosen, lit;
        private String label = "", number = "";
        private final Path path = new Path();
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int dir, laid;

        Row(Context c) {
            super(c);
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setLongClickable(true);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(ink.dp * 2);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            rest = GlassPaint.panel(c, ink.look, 13);
            setBackground(rest);
            setOnClickListener(v -> { if (it == null) host.add(); else host.open(it.code); });
            setOnLongClickListener(v -> { if (it == null) host.add(); else host.hold(it.code); return true; });
            setOnFocusChangeListener((v, has) -> { mark(); if (has && it != null) on(it.code); });
        }

        void set(Item i) {
            it = i;
            dir = i == null ? 0 : MarketRules.dir(i.pct);
            number = i == null || Double.isNaN(i.pct) ? "" : ink.pct(i.pct, 2);
            laid = 0;
            setContentDescription(i == null ? S.t("أضف سهم") : i.name + S.sep() + i.price + (number.isEmpty() ? "" : S.sep() + ink.said(i.pct)));
            mark();
            invalidate();
        }

        /** the focus is the solid block; the stock that the big screen shows while the remote is elsewhere is a lighter one */
        void mark() {
            boolean has = hasFocus();
            if (has && lit == null) lit = GlassPaint.focused(getContext(), ink.look, 13);
            if (chosen == null) chosen = GlassPaint.fill(getContext(), GlassStyle.chosen(ink.look), 13, 0);
            Drawable d = has ? lit : it != null && it.code.equals(shown) ? chosen : rest;
            if (getBackground() != d) setBackground(d);
        }

        /** the words and the small line for this width: once for a price, not at every drawing */
        private void lay() {
            if (laid == getWidth()) return;
            laid = getWidth();
            float pad = ink.dp(14), room = laid - 2 * pad;
            path.rewind();
            if (it == null) { label = ink.fit(name, 17.5f, S.t("أضف سهم"), room - ink.dp(26)); return; }
            float left = room - valueWidth - ink.dp(9), small = Math.min(ink.dp(60), left * 0.4f);
            label = ink.fit(name, 17.5f, it.name, left - small - ink.dp(8));
            double[] v = it.line;
            if (v.length < 2) return;
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (double a : v) { lo = Math.min(lo, a); hi = Math.max(hi, a); }
            if (hi - lo < 1e-9) { hi += 1; lo -= 1; }
            float h = ink.dp(22), top = (getHeight() - h) / 2, x0 = ink.rtl ? pad + valueWidth + ink.dp(13) : laid - pad - valueWidth - ink.dp(13) - small;
            for (int i = 0; i < v.length; i++) {
                float x = x0 + small * i / (v.length - 1), y = (float) (top + h - (v[i] - lo) / (hi - lo) * h);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { laid = 0; }

        @Override protected void onDraw(Canvas g) {
            lay();
            boolean on = hasFocus();
            float w = getWidth(), h = getHeight(), pad = ink.dp(14), start = ink.rtl ? w - pad : pad, end = ink.rtl ? pad : w - pad;
            int words = on ? ink.look.onFocus : ink.look.text, ground = on ? MarketRules.FOCUS : it != null && it.code.equals(shown) ? MarketRules.SHOWN : MarketRules.TILE;
            name.setTextSize(ink.sp(17.5f));
            if (it == null) {   // the row that adds one: a plus and its words, quiet
                stroke.setColor(on ? ink.look.onFocus : ink.look.sub);
                float cx = start + (ink.rtl ? -1 : 1) * ink.dp(7), r = ink.dp(6);
                g.drawLine(cx - r, h / 2, cx + r, h / 2, stroke);
                g.drawLine(cx, h / 2 - r, cx, h / 2 + r, stroke);
                name.setColor(on ? ink.look.onFocus : ink.look.sub);
                ink.start(g, label, start + (ink.rtl ? -1 : 1) * ink.dp(24), MarketInk.base(name, h / 2), name);
                return;
            }
            name.setColor(words);
            String said = moving != null && moving.equals(it.code) ? null : label;
            if (said != null) {
                label = ink.fit(name, 17.5f, label, w);   // the pen as large as this name was laid
                ink.start(g, said, start, MarketInk.base(name, h / 2), name);
                stroke.setColor(ink.line(it.pct, ground));
                g.drawPath(path, stroke);
            } else {   // picked up: what the arrows do now
                float cx = start + (ink.rtl ? -1 : 1) * ink.dp(7);
                change.setColor(words);
                ink.arrowOnly(g, change, 1, cx - ink.arrowWidth(change) / 2, h / 2 - ink.dp(2));
                ink.arrowOnly(g, change, -1, cx - ink.arrowWidth(change) / 2, h / 2 + ink.dp(11));
                ink.start(g, label, start + (ink.rtl ? -1 : 1) * ink.dp(24), MarketInk.base(name, h / 2), name);
            }
            price.setColor(words);
            float k = ink.letters();
            if (number.isEmpty()) { ink.end(g, it.price, end, MarketInk.base(price, h / 2), price); return; }
            ink.end(g, it.price, end, MarketInk.base(price, h / 2 - ink.dp * 8.5f * k), price);
            change.setColor(ink.change(it.pct, ground));
            float cw = ink.changeWidth(change, number, dir);
            ink.change(g, change, number, dir, ink.rtl ? end : end - cw, MarketInk.base(change, h / 2 + ink.dp * 10 * k));
        }
    }

    // ---------------------------------------------------------------- what is known of the day

    /** the open, the day's and the year's ends, the volume: only what is known; the boxes share the width */
    private final class Facts extends View {
        private final TextPaint small = ink.pen(ink.regular, 13), value = ink.pen(ink.medium, 16);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<String[]> now = new ArrayList<>();

        Facts(Context c) {
            super(c);
            small.setTextAlign(Paint.Align.CENTER);
            value.setTextAlign(Paint.Align.CENTER);
            small.setColor(ink.look.sub);
            value.setColor(ink.look.text);
            fill.setColor(GlassStyle.lit(ink.look.panel, ink.look.line));
        }

        void show(List<String[]> f) {
            now = f;
            StringBuilder s = new StringBuilder();
            for (String[] x : f) s.append(s.length() > 0 ? S.sep() : "").append(x[0]).append(' ').append(x[1]);
            setContentDescription(s);
            invalidate();
        }

        @Override protected void onDraw(Canvas g) {
            int n = now.size();
            if (n == 0) return;
            float gap = ink.dp(6), w = (getWidth() - gap * (n - 1)) / n, k = ink.letters(), h = Math.min(getHeight(), ink.dp * 44 * k), r = ink.dp(12);
            float s = h / (44 * ink.sp(13) / 13);   // R-1573: with very large letters the box cannot grow as they do: both lines a little smaller, never the one on the other
            for (int i = 0; i < n; i++) {
                float x = ink.rtl ? getWidth() - (i + 1) * w - i * gap : i * (w + gap);
                g.drawRoundRect(x, 0, x + w, h, r, r, fill);
                String a = ink.fit(small, 13 * s, now.get(i)[0], w - ink.dp(8)), v = ink.fit(value, 16 * s, now.get(i)[1], w - ink.dp(8));
                g.drawText(a, x + w / 2, MarketInk.base(small, h * 0.27f), small);
                g.drawText(v, x + w / 2, MarketInk.base(value, h * 0.7f), value);
            }
        }
    }
}
