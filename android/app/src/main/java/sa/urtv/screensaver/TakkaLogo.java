package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * The logo of takkagames.com: the word «تَكّـ» and the alarm clock that ends it, drawn with the website's own numbers (every length is a share of the font's
 * size `f`), each moving part a view of its own so a turn costs no drawing. The word stays on the clock's right in English too: it is one Arabic word.
 */
final class TakkaLogo extends FrameLayout {
    static final int INK = 0xFF10302A, SAFFRON = 0xFFFFB020, MINT = 0xFF9FE1CB, PAPER = 0xFFF7FBF8, PALE = 0xFFE6F2EC;
    /** the website's moves: the hands and the bells once more, the whole logo from nothing */
    static final float AGAIN_MS = 1600, INTRO_MS = 2150;
    private static final float A = .36f, O = .08f, HALF = .66f, WIDE = 2.32f;   // the clock's radius and line, half of the clock's square, the word's room
    private static final Interpolator SPIN = new PathInterpolator(.3f, .1f, .3f, 1f);
    private static final float[] BELL_AT = {0, .15f, .3f, .45f, .6f, .8f, 1}, BELL_TURN = {0, 18, -14, 14, -12, 0, 0}, BELL_UP = {0, .1f, .1f, .1f, .1f, .04f, 0};
    private static final float BELL_H = .2625f;
    /** «تَكّـ» in Lemonada Bold (SIL OFL), a font of 1000, from the right end of its line: M, l, q and z of an SVG path (.github/tools/make_ad_words.py) */
    static final String WORD = "M-2142,25l25,-161l549,0l-26,161l-548,0zM-1594,25l26,-161q18,0 22,22q3,21 -3,59q-6,37 -17,59q-10,21 -28,21zM-2142,25q-18,0 -22,-22q-3,-22 3,-59q6,-37 17,-58q10,-22 28,-22l-26,161zM-1085,-820q-40,0 -58,-16q-18,-15 -23,-42q-5,-26 -7,-59q-1,-22 -3,-34q-1,-12 -2,-15q5,-6 18,-12q12,-6 29,-6q20,0 31,12q10,13 10,45q0,15 -2,31q-3,17 -8,31q11,-2 22,-13q12,-10 12,-47q0,-14 -2,-25q-1,-11 -3,-16q5,-6 17,-12q13,-6 30,-6q20,0 30,12q11,13 11,45q0,15 -2,31q-2,17 -7,31q13,0 26,-11q13,-10 13,-49q0,-14 -1,-25q-2,-11 -4,-16q5,-6 18,-12q12,-6 29,-6q22,0 31,13q10,13 10,44q0,31 -10,61q-10,29 -32,48q-21,18 -56,18q-19,0 -34,-6q-16,-5 -24,-11q-10,8 -24,13q-14,4 -35,4zM-590,25q-49,0 -72,-25q-22,-26 -22,-78l73,51l-135,0l123,-179q0,34 17,52q16,18 50,18l111,0l-26,161l-119,0zM-1593,25l26,-161l761,0l-21,21q2,-13 5,-39q2,-26 2,-42q0,-33 -11,-46q-11,-12 -34,-12l-419,0q-52,0 -96,-18q-45,-18 -72,-66q-27,-48 -27,-138q0,-37 5,-81q4,-44 10,-85q6,-41 12,-68q22,6 78,12q55,7 135,7q47,0 103,-3q55,-2 113,-4q58,-3 113,-6q55,-2 101,-2q63,0 97,7q35,7 48,26q13,19 13,56q0,24 -5,49q-4,26 -14,46q-33,-8 -90,-14q-58,-5 -123,-5q-39,0 -89,2q-49,2 -101,5q-52,2 -99,4q-46,2 -80,3q-33,1 -45,0l22,-13q-4,16 -7,39q-4,23 -4,37q0,31 17,40q17,9 41,9l465,0q65,0 103,37q39,37 39,128q0,24 -3,54q-2,29 -6,55q-3,26 -7,43l-80,123l-876,0zM-1593,25q-18,0 -21,-22q-4,-22 2,-59q6,-37 16,-58q11,-22 29,-22l-26,161zM-471,25l26,-161q18,0 21,22q4,21 -2,59q-6,37 -16,59q-11,21 -29,21zM-212,-892q-26,0 -40,-8q-13,-9 -13,-36q0,-20 6,-32q6,-13 15,-25q11,4 28,5q16,2 35,2l157,-4q43,0 58,8q15,8 15,37q0,12 -3,24q-2,12 -10,29q-6,-3 -24,-5q-18,-2 -41,-2q-18,0 -44,1q-26,1 -53,2q-28,2 -51,3q-23,1 -35,1zM-470,25l26,-161l212,0l-78,22q4,-33 10,-66q5,-33 12,-65q6,-32 13,-61q7,-29 13,-55q7,-26 12,-47l-1,53l-65,-99q45,-32 97,-54q52,-21 99,-21q40,0 58,17q18,16 18,48q0,19 -6,49q-5,30 -14,67q-9,38 -19,80q-10,42 -18,86q-8,43 -13,85l-80,122l-276,0zM-470,25q-18,0 -22,-22q-3,-22 3,-59q6,-37 17,-58q10,-22 28,-22l-26,161zM-46,-620q-41,0 -65,-22q-24,-21 -24,-55q0,-52 35,-83q34,-32 86,-32q41,0 66,22q24,21 24,56q0,51 -34,82q-35,32 -88,32zM-272,-620q-41,0 -65,-22q-24,-21 -24,-55q0,-52 35,-83q34,-32 86,-32q41,0 66,22q24,21 24,56q0,51 -34,82q-35,32 -88,32z";

    private final float f; private final View word, clock, left, right, hour, minute; private final Rect cut = new Rect();

    private interface Draw { void on(Canvas c, Paint p); }

    /** `cx`, `cy`: the clock's middle in this view, `f`: the word's size; all in pixels of the screen */
    TakkaLogo(Context c, float f, float cx, float cy) {
        super(c);
        this.f = f;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        final Path letters = path(WORD);
        // the word's ink: from 2.17 f left of its line's end to 0.08 f past it (the dots), 0.95 f over the line to 0.1 f under it
        word = piece(this, cx + (2.396f - 2.2f) * f, cy + (.318f - 1f) * f, WIDE * f, 1.2f * f, 2.2f, 1f, (g, p) -> { g.scale(.001f, .001f); p.setColor(INK); g.drawPath(letters, p); });
        FrameLayout box = new FrameLayout(c);
        clock = box;
        place(this, box, cx - HALF * f, cy - HALF * f, 2 * HALF * f, 2 * HALF * f);
        left = part(box, (g, p) -> bell(g, p, -38)); right = part(box, (g, p) -> bell(g, p, 38));
        part(box, (g, p) -> {
            p.setColor(INK); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(O * .8f);
            for (int s = -1; s <= 1; s += 2) g.drawLine(s * .2065f, .2949f, s * .2565f, .3649f, p);   // the feet
            p.setColor(SAFFRON); g.drawCircle(0, 0, A, p);
            p.setColor(INK); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(O); g.drawCircle(0, 0, A, p);
            p.setStrokeWidth(O * .45f);
            for (int k = 0; k < 4; k++) { g.drawLine(0, -.264f, 0, -.2f, p); g.rotate(90); }
        });
        hour = part(box, (g, p) -> { p.setColor(INK); g.drawRoundRect(-O * .375f, -A * .4f, O * .375f, 0, O * .37f, O * .37f, p); });
        minute = part(box, (g, p) -> { p.setColor(INK); g.drawRoundRect(-O * .3f, -A * .6f, O * .3f, 0, O * .3f, O * .3f, p); });
        part(box, (g, p) -> { p.setColor(INK); g.drawCircle(0, 0, O * .7f, p); });
        clock.setPivotX(HALF * f); clock.setPivotY((HALF - .0625f) * f);
        left.setPivotX((HALF - .2801f) * f); right.setPivotX((HALF + .2801f) * f);
        left.setPivotY((HALF - .2273f) * f); right.setPivotY((HALF - .2273f) * f);
        intro(INTRO_MS);
    }

    private static void bell(Canvas g, Paint p, float turn) {
        double a = Math.toRadians(turn - 90);
        p.setColor(INK); g.translate((float) Math.cos(a) * (A + .08f), (float) Math.sin(a) * (A + .08f)); g.rotate(turn);
        g.drawArc(-.13f, .05f - .13f, .13f, .05f + .13f, 180, 180, true, p);
    }
    private View part(FrameLayout box, Draw d) { return piece(box, 0, 0, 2 * HALF * f, 2 * HALF * f, HALF, HALF, d); }
    /** a view that draws in shares of f, its zero at (ox, oy) */
    private View piece(FrameLayout in, float x, float y, float w, float h, float ox, float oy, Draw d) {
        View v = new View(getContext()) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas g) { p.reset(); p.setAntiAlias(true); g.scale(f, f); g.translate(ox, oy); d.on(g, p); }
        };
        return place(in, v, x, y, w, h);
    }
    private static View place(FrameLayout in, View v, float x, float y, float w, float h) {
        LayoutParams p = new LayoutParams(Math.round(w), Math.round(h), android.view.Gravity.LEFT | android.view.Gravity.TOP);
        p.leftMargin = Math.round(x); p.topMargin = Math.round(y);
        in.addView(v, p);
        return v;
    }

    /** the logo comes: the word is written from its right, the clock pops, the hands spin to their place, the bells ring */
    void intro(float ms) {
        float w = AdKit.part(ms, 0, 250, AdKit.OUT);
        if (w >= 1f) word.setClipBounds(null);
        else { int wide = Math.round(WIDE * f); cut.set(Math.round(wide * (1.2f - 1.4f * w)), 0, wide * 2, Math.round(1.2f * f)); word.setClipBounds(cut); }
        float pop = Math.max(0f, Math.min(1f, (ms - 250) / 300));
        float s = pop < .7f ? 1.15f * AdKit.OUT.getInterpolation(pop / .7f) : 1.15f - .15f * AdKit.OUT.getInterpolation((pop - .7f) / .3f);
        clock.setScaleX(s); clock.setScaleY(s);
        again(ms - 550);
    }

    /** the hands and the bells alone */
    void again(float ms) {
        float back = 1f - AdKit.part(ms, 0, 1000, SPIN);
        minute.setRotation(-720 * back); hour.setRotation(-60 * back);   // two hours go by, and both stop on 12 exactly as the bells ring (Takka's owner)
        float p = Math.max(0f, Math.min(1f, (ms - 1000) / 600));
        int k = 0;
        while (k < BELL_AT.length - 2 && p >= BELL_AT[k + 1]) k++;
        float q = AdKit.IN_OUT.getInterpolation(Math.min(1f, (p - BELL_AT[k]) / (BELL_AT[k + 1] - BELL_AT[k])));
        float turn = BELL_TURN[k] + (BELL_TURN[k + 1] - BELL_TURN[k]) * q, up = -(BELL_UP[k] + (BELL_UP[k + 1] - BELL_UP[k]) * q) * BELL_H * f;
        left.setRotation(-turn); right.setRotation(turn);
        left.setTranslationY(up); right.setTranslationY(up);
    }

    /** M (from the zero), l, q and z (from the last point), whole numbers */
    static Path path(String d) {
        Path p = new Path();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([Mlqz])([^Mlqz]*)").matcher(d);
        while (m.find()) {
            String[] n = m.group(2).trim().split("[ ,]");
            switch (m.group(1)) {
                case "M": p.moveTo(Float.parseFloat(n[0]), Float.parseFloat(n[1])); break;
                case "l": p.rLineTo(Float.parseFloat(n[0]), Float.parseFloat(n[1])); break;
                case "q": p.rQuadTo(Float.parseFloat(n[0]), Float.parseFloat(n[1]), Float.parseFloat(n[2]), Float.parseFloat(n[3])); break;
                default: p.close();
            }
        }
        return p;
    }
}
