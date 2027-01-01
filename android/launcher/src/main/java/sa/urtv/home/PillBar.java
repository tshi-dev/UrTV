package sa.urtv.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The top row's one bar (design/43): the buttons stand on a single panel of the look's glass (its fill and hairline, as thin as «شفافية الشريط» says), not each in a round
 * shape of its own. The bar is drawn behind the Pills and the bar's members (the network icon), the «يُتلى الآن» bubble on a panel of its own beside it (bubble), 4 dp wider than the first and last of them.
 *
 * Collapsed by default (design/43): only the main buttons (phone control, the control center) and the members (the network status) show; the other Pills have no width, no margin, no
 * alpha and no focus. When the focus comes into the bar it opens (about 220 ms, ease-out: width, margin and fade), and it closes again when the focus has left. Nothing is removed or
 * hidden (the row's index-based adding and removing is as it was); a Pill added while it is closed starts closed.
 */
final class PillBar extends LinearLayout {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final Set<View> mains = new HashSet<>(), members = new HashSet<>();
    private final Map<View, int[]> margins = new HashMap<>();   // a collapsed Pill's own start and end margins, put back as it opens
    private float open;   // 0 closed .. 1 open
    private ValueAnimator anim;
    private float applied = -1f;   // the openness the children were last shaped for
    static final long OPEN_MS = Motion.MS, CLOSE_DELAY_MS = 160;   // 4.4 the same easing everywhere (Motion)

    PillBar(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, dp));
        radius = Math.min(GlassStyle.RADIUS_OUTER / 2f, MAX_RADIUS) * dp;
        setWillNotDraw(false);
        setClipChildren(false);
    }

    // ---- «يُتلى الآن» (R-1515): the row's first child, on a panel of its own: the bar's glass, height and corners, NOW_GAP from it
    /** dp between the bar's panel and the bubble's; how much of the screen stays free between the bubble and the words at the row's other end */
    static final int NOW_GAP = 12, NOW_CLEAR = 12, PANEL = 4;
    private NowCard now;
    private CouchGlass.Pane nowGlass;
    private View words;   // what stands at the other end: the greeting's block, or the look's own words

    void now(NowCard card) {
        now = card;
        LayoutParams p = new LayoutParams(-2, Math.round(dp * Pill.HEIGHT));
        addView(card, 0, p);
        nowPlace();
    }

    private boolean nowShown() { return now != null && now.getVisibility() == VISIBLE; }

    /** the gap is between the two panels as they are drawn: the classic bar's reach PANEL over what stands on them, «كنبة»'s and «tvOS»' do not, and those two draw the row larger */
    private void nowPlace() {
        if (now == null) return;
        LayoutParams p = (LayoutParams) now.getLayoutParams();
        int end = Math.round(couch == null ? (NOW_GAP + 2 * PANEL) * dp : NOW_GAP * dp / scale()), start = couch == null ? Math.round(PANEL * dp) : 0;
        if (p.getMarginEnd() == end && p.getMarginStart() == start) return;
        p.setMarginEnd(end);
        p.setMarginStart(start);
        p.resolveLayoutDirection(Dir.layout());   // asked for while the row is measured: no new layout for it
    }

    /** the words at the row's other end: the bubble never reaches them */
    void clearOf(View v) {
        if (words == v) return;
        if (words != null) words.removeOnLayoutChangeListener(wordsMoved);
        words = v;
        if (v != null) v.addOnLayoutChangeListener(wordsMoved);
        requestLayout();
    }

    private final OnLayoutChangeListener wordsMoved = (v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol && nowShown()) post(this::requestLayout); };

    private View over;   // the greeting over the date, both in the middle («رَحب» with the usual clock): it goes and comes with the date
    void over(View v) {
        if (over == v) return;
        if (over != null) over.setAlpha(1f);
        over = v;
        aside();
    }

    /** how wide the bubble may be: the row's whole way to those words, less every button of the open row, so it is one size with the row open or shut, focused or not */
    private void nowRoom(int spec) {
        if (!nowShown()) return;
        nowPlace();
        float k = scale();
        boolean there = words != null && words.getVisibility() == VISIBLE;
        int far = there ? Math.max(words.getMeasuredWidth(), words.getWidth()) : 0, edge = 0;
        if (there && couch != null && words.getLayoutParams() instanceof MarginLayoutParams) edge = ((MarginLayoutParams) words.getLayoutParams()).rightMargin;
        float whole = couch != null ? getResources().getDisplayMetrics().widthPixels - CouchPlan.px(side, screenH) - edge
                : MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED ? Float.MAX_VALUE : MeasureSpec.getSize(spec);
        float row = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v == now || v.getVisibility() == GONE) continue;
            row += Math.max(Math.round(dp * Pill.HEIGHT), v.getMeasuredWidth()) + Math.round(dp * Pill.GAP);
        }
        LayoutParams p = (LayoutParams) now.getLayoutParams();
        int most = NowCardRule.most(whole - far - (far > 0 ? NOW_CLEAR * dp : 0), k, row + p.getMarginStart() + p.getMarginEnd());
        if (couch != null && words != null && words == date) {   // R-1673: the words are in the middle: beside the one button of the shut row the bubble ends before them
            if (over != null && over.getVisibility() == VISIBLE) far = Math.max(far, Math.max(over.getMeasuredWidth(), over.getWidth()));
            float half = getResources().getDisplayMetrics().widthPixels / 2f - Math.abs(words.getTranslationX()) - far / 2f - CouchPlan.px(side, screenH) - NOW_CLEAR * dp;
            most = Math.min(most, NowCardRule.most(half, k, Math.round(dp * Pill.HEIGHT) + Math.round(dp * Pill.GAP) + p.getMarginStart() + p.getMarginEnd()));
        }
        now.most(most);
        now.forceLayout();
    }

    /** the bubble's panel: the bar's glass at rest, focused the solid block of a focused button; t and b are the bar's own */
    private void bubble(Canvas c) {
        if (!nowShown() || now.getWidth() == 0) return;
        float more = couch == null ? PANEL * dp : 0f, round = couch == null ? radius : CouchPlan.px(20, screenH);
        r.set(now.getLeft() - more, now.getTop() - more, now.getRight() + more, now.getBottom() + more);
        if (now.hasFocus()) now.block(c, r, round);
        else if (couch != null) nowGlass.draw(c, r, round);
        else { c.drawRoundRect(r, radius, radius, fill); c.drawRoundRect(r, radius, radius, line); }
    }

    private float scale() { return couch == null ? 1f : CouchPlan.px(size, screenH) / (float) Math.round(dp * Pill.HEIGHT); }

    /** the buttons that stay when the row is closed */
    void mains(View... v) { for (View x : v) if (x != null) mains.add(x); }

    private CouchGlass.Pane couch;   // 4.4 «كنبة» (LAYOUT.md §10): one round glass button at the grid's corner; the others come out beside it as before
    private View only, date, stay;   // stay: the button the closed row was last shaped round (anchor)
    private int screenH;
    private int[] digits;   // the clock's digits on the screen: the open row keeps clear of them

    /** the look «كنبة» (its glass), with the one button that stays and the date in the middle, which gives way to the open row; null: the bar as it was */
    void couch(CouchGlass glass, View button, View date, int screenH) {
        gives(date);
        couch = glass == null ? null : glass.pane(this, CouchPlan.ROUND, 0);
        nowGlass = glass == null ? null : glass.pane(this, CouchPlan.ROUND, 0);   // of its own: a pane remembers the place it was measured for
        only = button;
        this.screenH = screenH;
        stay = anchor();
        for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof Pill) ((Pill) getChildAt(i)).couch(glass != null);
        if (glass == null) { setScaleX(1f); setScaleY(1f); setTranslationX(0f); setTranslationY(0f); }
        apply();
    }

    /** «الملعب»: what stands on the row's other half gives way to the open row */
    void beside(View v) {
        if (date == v) return;
        gives(v);
        aside();
    }

    /** the words that give way to the open row, or none. New ones are measured after the row is (a look chosen with the row open): asked again once they have their place (R-1923) */
    private void gives(View v) {
        if (date != null) { date.setAlpha(1f); if (date != v) date.removeOnLayoutChangeListener(dateLaid); }
        if (v != null && date != v) v.addOnLayoutChangeListener(dateLaid);
        date = v;
    }

    private final OnLayoutChangeListener dateLaid = (v, l, t, r, b, ol, ot, or, ob) -> { if (l != ol || r != or || t != ot || b != ob) aside(); };

    /** …and is gone: another look's words may stand there already */
    void leave(View v) { if (date == v) gives(null); }

    /** the row shows only the buttons that stay */
    boolean closed() { return open == 0f; }

    private int size = CouchPlan.BUTTON, side = CouchPlan.SIDE, up = CouchPlan.BUTTON_TOP;   // the one button and its place (px of 1080): «كنبة»'s

    /** another look's button: its size, how far from the screen's edge, how far from the top («tvOS»: beside its clock) */
    void at(int size, int side, int up) {
        if (size == this.size && side == this.side && up == this.up) return;
        this.size = size; this.side = side; this.up = up;
        corner();
        if (nowShown()) post(this::requestLayout);   // R-1760: «يُتلى الآن» is measured by this place: a wider clock leaves it less room
        invalidate();
    }

    /** «كنبة»: the digits' box on the screen {left, top, right, bottom}: another minute, another scene */
    void digits(int[] box) {
        if (java.util.Arrays.equals(box, digits)) return;
        digits = box == null ? null : box.clone();
        if (couch != null && (open > 0f || nowShown())) corner();
    }

    /** «كنبة»: its size and its corner of the screen, whatever the header's own margins are */
    private void corner() {
        if (couch == null) return;
        boolean rtl = Dir.rtl();
        float s = 1080f / screenH, k = scale(), out = nowShown() ? 1f : open, beside = 0f, top = 0f;   // the «يُتلى الآن» bubble reaches as far as an open row
        int air = air();   // the end button's own margin: the button itself stands on the edge
        if (digits != null && out > 0f) {   // a wide time reaches under the open row: the row goes up as it opens, ROW_AIR over the digits
            float w = (getWidth() - air) * k, l = rtl ? CouchPlan.px(side, screenH) : getResources().getDisplayMetrics().widthPixels - CouchPlan.px(side, screenH) - w;
            beside = (Math.min(l + w, digits[2]) - Math.max(l, digits[0])) * s;
            if (nowShown() && beside > 0f) beside = Math.max(60f, beside);   // the bubble stays there: the whole way at once
            top = digits[1] * s;
        }
        float[] shut = CouchPlan.row(size, up, strip * s, 0f, 0f), at = CouchPlan.row(size, up, strip * s, top, beside);
        float high = shut[0] + (at[0] - shut[0]) * out, y = shut[1] + (at[1] - shut[1]) * out;
        k *= high / size;
        setPivotX(rtl ? 0 : getWidth());
        setPivotY(0);
        setScaleX(k);
        setScaleY(k);
        float in = CouchPlan.px(side, screenH) - CouchPlan.px(HomeGrid.EDGE, screenH) - Math.round(4 * dp) - air * k;
        setTranslationX(rtl ? in : -in);
        setTranslationY((float) Math.floor(y / s) - Math.round(36 * dp));
    }

    private int strip;   // the foot of the adhan's strip over the top edge, px; 0: none

    /** the adhan's strip came or went: the row keeps under it (R-1515) */
    void strip(int foot) {
        if (strip == foot) return;
        strip = foot;
        corner();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { super.onLayout(changed, l, t, r, b); if (couch == null) setTranslationX(Dir.rtl() ? -air() : air()); corner(); aside(); }

    /** what the row keeps free after its last button (the end margins of the buttons, the shut ones' too): the panel's own edge stands on the grid's, not this air (R-1391) */
    private int air() {
        int air = getWidth();
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == VISIBLE && v.getWidth() > 0) air = Math.min(air, Dir.rtl() ? v.getLeft() : getWidth() - v.getRight());
        }
        return air == getWidth() ? 0 : air;
    }

    /** the open row reaches the date: the date is away until it closes */
    private void aside() {
        if (date == null || date.getWidth() == 0) return;
        int[] me = new int[2], it = new int[2];
        getLocationInWindow(me);
        date.getLocationInWindow(it);
        int wide = date.getWidth();
        if (this.over != null && this.over.getVisibility() == VISIBLE && this.over.getWidth() > wide) { this.over.getLocationInWindow(it); wide = this.over.getWidth(); }
        boolean over = me[0] < it[0] + wide && it[0] < me[0] + getWidth() * getScaleX();
        float away = open;
        if (over && nowShown()) {   // the bubble reaches it with the row shut too
            float in = Dir.rtl() ? me[0] + getWidth() * getScaleX() - it[0] : it[0] + wide - me[0];
            away = Math.max(open, Math.min(1f, in / (NOW_GAP * dp)));
        }
        date.setAlpha(over ? 1f - away : 1f);
        if (this.over != null) this.over.setAlpha(date.getAlpha());
    }

    /** one of the buttons that stay when the row is closed */
    boolean stays(View v) {
        if (couch == null) return mains.contains(v);
        View a = anchor();
        return v == a || a != only && mains.contains(v);
    }

    /** «كنبة»: the button the closed row keeps: its one, or, while that is not in the row (kids mode), the first main one, else the first there is: a closed row is never empty, and always has a way in */
    private View anchor() {
        if (couch == null) return null;
        int n = getChildCount();
        boolean[] there = new boolean[n], main = new boolean[n];
        for (int i = 0; i < n; i++) {
            View v = getChildAt(i);
            there[i] = v instanceof Pill && v.getVisibility() == VISIBLE && !members.contains(v);
            main[i] = mains.contains(v);
        }
        int at = CouchPlan.stays(there, main, only == null ? -1 : indexOfChild(only));
        return at < 0 ? null : getChildAt(at);
    }

    /** «كنبة»: the button that stays came, went or was hidden: every button shaped for the one that stays now, at once (the home looks for a button that can take the focus right after) */
    private void settle() {
        View a = anchor();
        if (couch == null || a == stay) return;
        stay = a;
        for (int i = 0; i < getChildCount(); i++) shape(getChildAt(i));
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { settle(); nowRoom(w); super.onMeasure(w, h); }

    /** a part of the bar that is not a Pill (the network status): drawn on the bar, always shown */
    void member(View v) { members.add(v); }

    private boolean locked;

    /** «الوضع البسيط»: the row stays closed whatever has the focus (only the one button that stays shows) */
    void lock(boolean on) {
        locked = on;
        if (on) { removeCallbacks(closer); if (anim != null) anim.cancel(); open = 0f; apply(); }
        else apply();   // unlocked: every button measured again at the openness of now (the row is as it was before the mask)
    }

    boolean isOpen() { return open >= 1f; }

    /** the focus came into the bar (true) or went out of it (false) */
    void focusInside(boolean inside) {
        if (locked) return;
        removeCallbacks(closer);
        if (inside) animateTo(1f);
        else if (open > 0f || anim != null && anim.isRunning()) postDelayed(closer, CLOSE_DELAY_MS);   // a short wait: moving from one button to the next is not leaving. Closed already: nothing to do (every focus step of the tray used to schedule a layout of the whole home 160 ms later)
    }

    private final Runnable closer = new Runnable() { @Override public void run() { animateTo(0f); } };

    private void animateTo(float to) {
        if (anim != null) anim.cancel();
        if (open == to) { if (applied != to) apply(); return; }   // already there and shaped: no layout, no redraw
        anim = ValueAnimator.ofFloat(open, to);
        anim.setDuration(Math.max(40, Math.round(OPEN_MS * Math.abs(to - open))));
        anim.setInterpolator(Motion.ease());
        anim.addUpdateListener(a -> { open = (float) a.getAnimatedValue(); apply(); });
        anim.start();
    }

    private void apply() { applied = open; for (int i = 0; i < getChildCount(); i++) shape(getChildAt(i)); requestLayout(); invalidate(); }

    /** one Pill at the openness of now: not a main one, not a member */
    private void shape(View v) {
        if (!(v instanceof Pill) || members.contains(v) || couch == null && stays(v) && margins.get(v) == null) return;
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (!(raw instanceof LinearLayout.LayoutParams)) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
        int[] m = margins.get(v);
        if (m == null) { lp.resolveLayoutDirection(Dir.layout()); m = new int[] {lp.getMarginStart(), lp.getMarginEnd()}; margins.put(v, m); }   // R-1515: read before the row had its direction, the gap was put back on the button's other side
        if (open >= 1f || stays(v)) { lp.width = ViewGroup.LayoutParams.WRAP_CONTENT; lp.setMarginStart(m[0]); lp.setMarginEnd(m[1]); lp.resolveLayoutDirection(Dir.layout()); v.setAlpha(1f); v.setFocusable(true); return; }
        lp.width = Math.round(dp * Pill.HEIGHT * open);
        lp.setMarginStart(Math.round(m[0] * open));
        lp.setMarginEnd(Math.round(m[1] * open));
        lp.resolveLayoutDirection(Dir.layout());   // R-1515: else the row is laid out with the gaps of before
        v.setAlpha(open);
        v.setFocusable(open > 0.5f);   // closed it cannot take the focus; opening, it can once it is mostly there
    }

    @Override public void onViewAdded(View child) {
        super.onViewAdded(child);
        settle();
        if (open < 1f) child.post(() -> { shape(child); child.requestLayout(); });   // a Pill added to a closed row starts closed (its margins are read from its params first)
    }

    @Override public void onViewRemoved(View child) {
        super.onViewRemoved(child);
        margins.remove(child);
        settle();
    }

    /** the home's material for the upper buttons now (GlassStyle.material, QUICK): with «توحيد المظهر» on, the very fill and line of the cards and the apps bar */
    void look(GlassStyle.Material m) {
        boolean none = DebugFlags.on(getContext(), "nopillpanel");   // a tester's switch (dock.sh debug nopillpanel): no panel behind the buttons
        fill.setColor(none ? 0 : m.fill);
        line.setColor(none ? 0 : m.line);
        radius = Math.min(m.radius / 2f, MAX_RADIUS) * dp;   // the material's px at 1080p, where 1 dp is 2 px; 4.4 never rounder than a panel (no pills)
        invalidate();
    }

    private float radius;
    /** 4.4 the owner (no pills): the bar is a panel with rounded corners, never a capsule round the row (its height is about 30 dp) */
    static final float MAX_RADIUS = 8f;

    @Override protected void dispatchDraw(Canvas c) {
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, rt = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof Pill || members.contains(v)) || v.getVisibility() != VISIBLE || v.getWidth() == 0) continue;
            l = Math.min(l, v.getLeft()); t = Math.min(t, v.getTop()); rt = Math.max(rt, v.getRight()); b = Math.max(b, v.getBottom());
        }
        if (l < rt && couch != null) {
            r.set(l, t, rt, b);
            float round = (b - t) / 2f, panel = CouchPlan.px(20, screenH);   // alone a round button; open a panel, never a capsule round the row
            couch.draw(c, r, round + (panel - round) * open);
        } else if (l < rt) {
            r.set(l - PANEL * dp, t - PANEL * dp, rt + PANEL * dp, b + PANEL * dp);
            c.drawRoundRect(r, radius, radius, fill);
            c.drawRoundRect(r, radius, radius, line);
        }
        bubble(c);
        super.dispatchDraw(c);
    }
}
