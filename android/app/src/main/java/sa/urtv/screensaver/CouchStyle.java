package sa.urtv.screensaver;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;

/**
 * 4.4 the owner: with the look «كنبة» the settings are couch-tv's, exactly (Seagey/couch-tv, MIT: tv-home/web/app.css «Home settings»;
 * docs/mockups/settings-couchtv/, approved). Its sizes are in its rem, a 120th of the screen's width (16 px on 1920), so they are the same share
 * of any screen; its colours and its 200 ms cubic-bezier(.2,.8,.2,1). Plain numbers and three small drawings (the toggle's ring, the choice's
 * tick, the chevron); SettingsActivity builds the views with them. The other looks keep the settings as they are.
 * 22 December 2026 (the owner approved the picture settings.jpg; docs/design/LAYOUT.md §10): the same two columns with that picture's numbers, each
 * a 1080p pixel / 16: the home's scene blurred and dimmed behind, a plain list of sections at the side (one size, no line that opens under the
 * focus), rows of 86 px, the focus a white row, one line of help at the bottom.
 */
final class CouchStyle {
    final float rem;   // px of one couch-tv rem on this screen

    /** the dark one: the colours are the soft dark's (apply(false)) until the screen says its look is light */
    CouchStyle(Context c) { rem = c.getResources().getDisplayMetrics().widthPixels / 120f; apply(false); }

    int px(float r) { return Math.round(r * rem); }

    // the screen: the home under a dark veil (blurred: the backdrop is the home's photo made small and blurred); a weak TV a nearly solid one
    static int VEIL = 0xE61E2126, VEIL_LITE = 0xFF1E2126;
    /** the settings sheet's own: the home's scene, blurred, at about a third of its light; on a weak TV one flat colour */
    static int SHEET = 0xA8100E14, SHEET_LITE = 0xFF17151D;
    // sizes, in rem
    static final float SAFE_X = 6.125f, SAFE_Y = 4f, SIDE = 35f, SIDE_GROW = 0.5f, GAP = 4.875f, TOP = 11.625f, HINT_BOTTOM = 3.625f;   // TOP: the first section's and the first row's edge, 186 px
    static final float TITLE = 2.875f, TITLE_LINE = 3.75f, TITLE_TOP = 0.75f, TITLE_BOTTOM = 2.5f, TITLE_SIDE = 1.5f, FIND = 3.75f;
    static final float SEC_H = 4.5f, SEC_H_LINE = 3.9f, SEC_TEXT = 1.875f, SEC_ICON_BOX = 3.25f, SEC_ICON = 1.875f, SEC_GAP = 0.25f, SEC_RADIUS = 1.375f, SEC_ICON_RADIUS = 1f;
    static final float CRUMB = 1.3125f, CRUMB_H = 2f, HEAD = 2.375f, HEAD_LINE = 3f, PAD = 1.5f;
    static final float ROW_H = 5.375f, ROW_TEXT = 1.875f, ROW_VALUE = 1.625f, ROW_SUB = 1.25f, ROW_GAP = 0.625f, ROW_RADIUS = 1.375f, ROW_PAD_Y = 0.75f;
    static final float SHEAD = 1.5f, SHEAD_TOP = 1f, HINT = 1.5f, BOX = 2.5f, MARK = 1.875f, THUMB_W = 6.5f, THUMB_H = 3.625f, THUMB_RADIUS = 0.75f;
    static final float TYPE_TEXT = 2.25f, TYPE_LABEL = 1.3125f;
    // colours
    static int WHITE = 0xFFFFFFFF, INK = 0xFF16141C, TEXT = 0xFFFFFFFF, SEC = 0xDBFFFFFF, VALUE = 0xB3FFFFFF, SUB = 0xB3FFFFFF, DIM = 0x9EFFFFFF,
        ROW = 0x16FFFFFF, SEC_ON = 0x26FFFFFF, ICON_BOX = 0x1AFFFFFF, ICON_BOX_FOCUS = 0x12000000, INK_SUB = 0x99000000, TYPE_BG = 0x1FFFFFFF,
        GREEN = 0xFF32C75F, RING = 0x6BFFFFFF, RING_FOCUS = 0x52000000;   // GREEN never changes
    /**
     * rc7 (the owner: light when switched, the same everywhere): the settings' colours of one side. Dark is the soft dark above; light is THEME.md's light tokens: the
     * page #ECEDEF, words #14161A, rows white at 62 %, the focus a solid ink fill (#14161A) with white words (WHITE is both the brightest word and the focus
     * fill, INK the word on that fill, so in light they swap). Set when the settings draw (SettingsActivity.couchVeil); the look panel is always the dark one.
     */
    static void apply(boolean light) {
        if (light) {
            VEIL = 0xE6ECEDEF; VEIL_LITE = 0xFFECEDEF; SHEET = 0xD0ECEDEF; SHEET_LITE = 0xFFECEDEF;
            WHITE = 0xFF14161A; INK = 0xFFFFFFFF; TEXT = 0xEB14161A; SEC = 0xC214161A; VALUE = 0xB314161A; SUB = 0xB814161A; DIM = 0x9E14161A;
            ROW = 0x9EFFFFFF; SEC_ON = 0xE6FFFFFF; ICON_BOX = 0x66FFFFFF; ICON_BOX_FOCUS = 0x1FFFFFFF; INK_SUB = 0xB3FFFFFF; TYPE_BG = 0xFFFFFFFF;
            RING = 0x6B14161A; RING_FOCUS = 0x66FFFFFF;
        } else {
            VEIL = 0xE61E2126; VEIL_LITE = 0xFF1E2126; SHEET = 0xA8100E14; SHEET_LITE = 0xFF17151D;
            WHITE = 0xFFFFFFFF; INK = 0xFF16141C; TEXT = 0xFFFFFFFF; SEC = 0xDBFFFFFF; VALUE = 0xB3FFFFFF; SUB = 0xB3FFFFFF; DIM = 0x9EFFFFFF;
            ROW = 0x16FFFFFF; SEC_ON = 0x26FFFFFF; ICON_BOX = 0x1AFFFFFF; ICON_BOX_FOCUS = 0x12000000; INK_SUB = 0x99000000; TYPE_BG = 0x1FFFFFFF;
            RING = 0x6BFFFFFF; RING_FOCUS = 0x52000000;
        }
    }
    static final float SEC_SCALE = 1.02f, ROW_SCALE = 1.02f;
    static final long MS = Motion.MS;
    static android.view.animation.Interpolator ease() { return Motion.ease(); }   // couch-tv's cubic-bezier(.2,.8,.2,1), the same everywhere

    /** R-707: lit only while this window has the keys: under a question the row it came from stood out white past the question's round corner */
    private static final int[] LIT = {android.R.attr.state_focused, android.R.attr.state_window_focused};

    /** a card: white when focused, else `rest` (a section: SEC_ON when it is the one shown) */
    Drawable card(int rest, int selected, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(LIT, round(WHITE, radius));
        s.addState(new int[] {android.R.attr.state_selected}, round(selected, radius));
        s.addState(new int[] {}, rest == 0 ? new ColorDrawable(0) : round(rest, radius));
        return s;
    }
    GradientDrawable round(int color, float radius) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(px(radius)); return g; }

    /** a text's colour: ink on the white focus, else its own (a section's brighter while it is the one shown) */
    static ColorStateList ink(int rest, int selected, int focused) {
        return new ColorStateList(new int[][] {LIT, {android.R.attr.state_selected}, {}}, new int[] {focused, selected, rest});
    }

    /** the focus: a short scale over the neighbours, couch-tv's curve */
    static void focus(View v, boolean has, float scale) {
        v.setTranslationZ(has ? 8f : 0f);
        v.animate().scaleX(has ? scale : 1f).scaleY(has ? scale : 1f).setDuration(Motion.lite(v.getContext()) ? 0 : MS).setInterpolator(ease()).start();
    }

    /** a toggle's ring (green with a tick when on), a choice's tick, a link's chevron: drawn in its row's colours, mirrored for Arabic */
    static final class Mark extends View {
        static final int RING_ON = 1, RING_OFF = 2, TICK = 3, CHEVRON = 4;
        final int kind; final boolean rtl;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Mark(Context c, int kind, boolean rtl) { super(c); this.kind = kind; this.rtl = rtl; setDuplicateParentStateEnabled(true); }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h);
            boolean focused = hasWindowFocus() && (isFocused() || (getParent() instanceof View && ((View) getParent()).isFocused()));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (kind == RING_ON || kind == RING_OFF) {
                if (kind == RING_ON) { p.setStyle(Paint.Style.FILL); p.setColor(GREEN); c.drawCircle(w / 2, h / 2, s / 2, p); }
                else { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s / 12f); p.setColor(focused ? RING_FOCUS : RING); c.drawCircle(w / 2, h / 2, s / 2 - s / 24f, p); }
                if (kind == RING_ON) tick(c, w / 2, h / 2, s * 0.62f, 0xFFFFFFFF, s * 0.075f);
                return;
            }
            int color = focused ? INK : TEXT;
            if (kind == TICK) { tick(c, w / 2, h / 2, s, color, s * 0.075f); return; }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * 0.075f); p.setColor(color); p.setAlpha(Math.round(255 * 0.45f));
            Path a = new Path(); float d = s * 0.25f, x = w / 2, y = h / 2;
            if (rtl) { a.moveTo(x + d / 2, y - d); a.lineTo(x - d / 2, y); a.lineTo(x + d / 2, y + d); }   // toward the page: left in Arabic
            else { a.moveTo(x - d / 2, y - d); a.lineTo(x + d / 2, y); a.lineTo(x - d / 2, y + d); }
            c.drawPath(a, p);
        }
        private void tick(Canvas c, float x, float y, float s, int color, float stroke) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setColor(color);
            Path t = new Path();
            t.moveTo(x - s * 0.29f, y + s * 0.02f); t.lineTo(x - s * 0.1f, y + s * 0.21f); t.lineTo(x + s * 0.29f, y - s * 0.19f);
            c.drawPath(t, p);
        }
    }
}
