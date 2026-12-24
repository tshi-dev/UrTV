package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5 «دور مين؟», its pictures: our drawn characters, drawn by the settings app (GameArt, the games' one engine) and brought here small, and the names that app already has. A TV whose settings app
 * is missing or older shows a calm disc with the name's first letter, and the page works all the same.
 */
final class TurnArt {
    private TurnArt() { }

    /** a character is drawn in a box this wide and high, for a width of 200 (GameArt.BOX_W, BOX_H); here it stands on the page, so the white line under its foot is not shown */
    private static final float BOX_W = 220, BOX_H = 230, SEEN = 222;
    static final char CALM = 'n', HAPPY = 'h';

    static int high(int w) { return Math.round(w * SEEN / BOX_W); }

    /** a character in a box {@code w} px wide; null when it cannot be had. Never on the UI thread */
    static Bitmap picture(Context c, int look, char face, int w) {
        Bundle b = ask(c, look + "/" + face + "/" + Math.round(w * 200 / BOX_W));
        return b == null ? null : (Bitmap) b.getParcelable("picture");
    }

    /** the names this TV has already, each with a character; {@code look} -1: none of its own. Never on the UI thread */
    static List<TurnRule.Person> known(Context c) {
        List<TurnRule.Person> out = new ArrayList<>();
        Bundle b = ask(c, null);
        List<String> names = b == null ? null : b.getStringArrayList("names");
        List<Integer> looks = b == null ? null : b.getIntegerArrayList("looks");
        if (names == null || looks == null) return out;
        for (int i = 0; i < names.size() && i < looks.size(); i++) {
            String n = TurnRule.name(names.get(i));
            if (!n.isEmpty() && TurnRule.find(out, n) < 0) out.add(new TurnRule.Person(n, looks.get(i) < 0 ? TurnRule.free(out, i) : looks.get(i)));
        }
        return out;
    }

    private static Bundle ask(Context c, String arg) {
        try { return c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "turn_people", arg, null); } catch (RuntimeException e) { return null; }   // not installed, or older
    }

    /** one character on the page: the letter's disc until its picture is there */
    static final class Face extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF to = new RectF();
        private final Rect from = new Rect();
        private final Typeface face;
        private Bitmap picture;
        private String letter = "";
        private boolean waits;

        Face(Context c, Typeface face) {
            super(c);
            this.face = face;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        /** {@code waits}: its picture is asked for and not here yet, so nothing else is drawn meanwhile */
        void show(TurnRule.Person who, Bitmap b, boolean waits) {
            letter = who.name.isEmpty() ? "" : who.name.substring(0, who.name.offsetByCodePoints(0, 1));
            picture = b;
            this.waits = waits;
            invalidate();
        }

        @Override protected void onDraw(Canvas g) {
            int w = getWidth(), h = getHeight();
            if (picture != null) {
                int foot = Math.round(picture.getHeight() * SEEN / BOX_H);
                float k = Math.min(w / (float) picture.getWidth(), h / (float) foot), pw = picture.getWidth() * k, ph = foot * k;
                from.set(0, 0, picture.getWidth(), foot);
                to.set((w - pw) / 2, h - ph, (w + pw) / 2, h);   // it stands on the box's foot
                p.setColor(0xFF000000);
                g.drawBitmap(picture, from, to, p);
                return;
            }
            if (waits) return;
            float r = Math.min(w, h) * 0.42f;
            p.setColor(0xFF2C5A66);
            g.drawCircle(w / 2f, h / 2f, r, p);
            p.setColor(0xFFFFFDF6);
            p.setTypeface(face);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(r * 0.95f);
            g.drawText(letter, w / 2f, h / 2f - (p.descent() + p.ascent()) / 2, p);
        }
    }
}
