package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * «دور مين؟», its signs: a calm disc for each person, in a colour of their own with the first letter of their name (the games' characters stay inside the games), and the names this TV already has,
 * which the settings app keeps. A TV whose settings app is missing or older offers no names, and the page works all the same.
 */
final class TurnArt {
    private TurnArt() { }

    /** earth, sea and evening; cream letters read on each of them. As many as people can take turns */
    private static final int[] TINTS = {0xFF2C5A66, 0xFF8A4B32, 0xFF35507F, 0xFF7A5A1E, 0xFF654A6E, 0xFF84404E};

    /** the names this TV has already, each with a colour. Never on the UI thread */
    static List<TurnRule.Person> known(Context c) {
        List<TurnRule.Person> out = new ArrayList<>();
        Bundle b;
        try { b = !HomePage.providerIsOurs(c) ? null : c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "turn_people", null, null); } catch (RuntimeException e) { return out; }   // not installed, or older
        List<String> names = b == null ? null : b.getStringArrayList("names");
        if (names == null) return out;
        for (String raw : names) {
            String n = TurnRule.name(raw);
            if (!n.isEmpty() && TurnRule.find(out, n) < 0) out.add(new TurnRule.Person(n, out.size() % TurnRule.LOOKS));
        }
        return out;
    }

    /** one person's disc; the large one has the time of the turn round it, a broad band that gets shorter */
    static final class Face extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF band = new RectF();
        private final Typeface face;
        private String letter = "";
        private int tint;
        private float left = -1;

        Face(Context c, Typeface face) {
            super(c);
            this.face = face;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        /** {@code left}: how much of the turn is left, 0 to 1; under 0: no time, the disc alone */
        void show(TurnRule.Person who, float left) {
            letter = who.name.isEmpty() ? "" : who.name.substring(0, who.name.offsetByCodePoints(0, 1));
            tint = TINTS[who.look % TINTS.length];
            this.left = Math.min(1, left);
            invalidate();
        }

        @Override protected void onDraw(Canvas g) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y);
            if (left >= 0) {
                float wide = r * 0.11f;
                band.set(x - r + wide / 2, y - r + wide / 2, x + r - wide / 2, y + r - wide / 2);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(wide);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0x33FFFDF6);
                g.drawOval(band, p);
                p.setColor(0xFFFFFDF6);
                if (left > 0) g.drawArc(band, -90, 360 * left, false, p);
                p.setStyle(Paint.Style.FILL);
                r -= wide * 1.7f;
            }
            p.setColor(tint);
            g.drawCircle(x, y, r, p);
            p.setColor(0xFFFFFDF6);
            p.setTypeface(face);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(r * 0.95f);
            g.drawText(letter, x, y - (p.descent() + p.ascent()) / 2, p);
        }
    }
}
