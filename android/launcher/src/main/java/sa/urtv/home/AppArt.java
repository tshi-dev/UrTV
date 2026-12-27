package sa.urtv.home;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * docs/design/LAYOUT.md §8: an app's picture for every place the home draws one (the dock, «كل التطبيقات», the favourites' and the family's lists,
 * the suggested apps, the phone page). An app that ships no icon and no banner would be drawn as the system's default robot: it is its monogram
 * instead (Monogram: its first letter, large, in Thmanyah, and on a wide tile its name under it, on the theme's box). Never the robot, never empty.
 */
final class AppArt {
    private AppArt() { }

    /** debug: how many tiles of the screen were monograms, and whether any default icon got through (LayoutProbe reads it) */
    static volatile int monograms;

    /** the app has no picture of its own: no icon on its activity or its application (Android then hands out its default robot) */
    static boolean bare(ActivityInfo ai) {
        return ai != null && ai.icon == 0 && ai.banner == 0 && (ai.applicationInfo == null || (ai.applicationInfo.icon == 0 && ai.applicationInfo.banner == 0));
    }

    static boolean bare(ResolveInfo ri) { return ri != null && ri.getIconResource() == 0 && bare(ri.activityInfo); }

    /** the drawable is the system's default activity icon itself (an app can also name it as its own) */
    static boolean isDefault(PackageManager pm, Drawable d) {
        if (d == null) return true;
        try {
            Drawable def = pm.getDefaultActivityIcon();
            return def != null && d.getConstantState() != null && d.getConstantState().equals(def.getConstantState());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** an app's icon for the lists: the picture the person gave it (IconStore), else the app's own */
    static Drawable icon(Context c, String pkg, String label, int size, boolean light) { return icon(c, pkg, label, size, light, true); }

    /** an installed app's icon by its package, or its monogram (the lists that showed getApplicationIcon); {@code own}: the person's picture first (R-1086) */
    static Drawable icon(Context c, String pkg, String label, int size, boolean light, boolean own) {
        Bitmap theirs = own ? IconStore.ready(c, pkg) : null;
        if (theirs != null) return new BitmapDrawable(c.getResources(), theirs);
        PackageManager pm = c.getPackageManager();
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            if (OwnArt.is(pkg)) return OwnArt.square(c, size, OwnArt.CORNER);
            Drawable d = pm.getApplicationIcon(ai);
            if (ai.icon != 0 && !isDefault(pm, d)) return d;
            return monogram(c, label != null ? label : String.valueOf(pm.getApplicationLabel(ai)), size, size, light);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return monogram(c, label != null ? label : pkg, size, size, light);
        }
    }

    /**
     * R-1086: the picture the person gave an app, on a tile of w x h, never stretched: the tile takes the picture's own ground to its edges (TileArt.own),
     * the picture stands whole in the middle. No word on it: the name is under the tile, as every app's that has no banner.
     */
    static Drawable own(Context c, Bitmap pic, int w, int h) {
        int side = pic.getWidth();
        int[] px = new int[side * pic.getHeight()];
        pic.getPixels(px, 0, side, 0, 0, side, pic.getHeight());
        int[] how = TileArt.own(px, side, pic.getHeight(), w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.eraseColor(how[0]);
        float x = (w - how[1]) / 2f, y = (h - how[1]) / 2f;
        new Canvas(b).drawBitmap(pic, null, new android.graphics.RectF(x, y, x + how[1], y + how[1]), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return new BitmapDrawable(c.getResources(), b);
    }

    /**
     * R-1166: on a wide tile whose ground is drawn already: the small logo of an app without a banner made large, and the app's name beside it (as SmartTube's tile,
     * R-1063), both together in the middle. The name is one line, or two when it has a space and one would be small. {@code logo}: TileArt.small of {@code front}.
     */
    static void named(Context c, Canvas cv, int w, int h, Drawable front, float[] logo, String label, int ink) {
        String name = label.trim();
        float lw = logo[2] - logo[0], lh = logo[3] - logo[1], full = Math.min(h * TileArt.NAMED_H / lh, w * TileArt.NAMED_W / lw);   // the whole layer's side
        float mw = lw * full, gap = w * TileArt.NAMED_GAP, room = w * TileArt.NAMED_WORDS - mw - gap;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face(c));
        p.setColor(ink);
        String[] lines = {name};
        float size = fit(p, lines, room, h * 0.2f);
        if (size < h * 0.155f && name.indexOf(' ') > 0) {
            int cut = -1;   // the space nearest the middle
            for (int i = name.indexOf(' '); i >= 0; i = name.indexOf(' ', i + 1)) if (cut < 0 || Math.abs(2 * i - name.length()) < Math.abs(2 * cut - name.length())) cut = i;
            String[] two = {name.substring(0, cut).trim(), name.substring(cut + 1).trim()};
            float s2 = fit(p, two, room, h * 0.18f);
            if (s2 > size) { lines = two; size = s2; }
        }
        p.setTextSize(size);
        float tw = 0;
        for (String s : lines) tw = Math.max(tw, p.measureText(s));
        boolean rtl = false;
        for (int i = 0; i < name.length() && !rtl; i++) rtl = Character.getDirectionality(name.charAt(i)) == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC;
        float x = (w - mw - gap - tw) / 2, mx = rtl ? x + tw + gap : x, my = (h - lh * full) / 2;
        int l = Math.round(mx - logo[0] * full), t = Math.round(my - logo[1] * full), side = Math.round(full);
        front.setBounds(l, t, l + side, t + side);
        front.draw(cv);
        p.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
        Paint.FontMetrics fm = p.getFontMetrics();
        float step = size * 1.25f, y = h / 2f - (fm.ascent + fm.descent) / 2f - step * (lines.length - 1) / 2f;
        for (String s : lines) { cv.drawText(s, rtl ? x + tw : x + mw + gap, y, p); y += step; }
    }

    /** the largest size, up to {@code most}, at which each line fits the room */
    private static float fit(Paint p, String[] lines, float room, float most) {
        p.setTextSize(most);
        float w = 1;
        for (String s : lines) w = Math.max(w, p.measureText(s));
        return Math.min(most, most * room / w);
    }

    private static Typeface face;

    private static Typeface face(Context c) {
        if (face == null) {
            try { face = Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-Medium.otf"); }
            catch (RuntimeException e) { face = Typeface.create("sans-serif-medium", Typeface.NORMAL); }
        }
        return face;
    }

    /** the monogram tile, w x h px: the theme's box, the letter large in the middle, and on a wide tile the name under it (one line, never cut by «…»: it shrinks) */
    static Drawable monogram(Context c, String label, int w, int h, boolean light) {
        w = Math.max(8, w); h = Math.max(8, h);
        try {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            cv.drawColor(Monogram.fill(light));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            p.setTypeface(face(c));
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(Monogram.ink(light));
            boolean named = Monogram.withName(w, h) && label != null && !label.trim().isEmpty();
            p.setTextSize(h * Monogram.LETTER);
            Paint.FontMetrics fm = p.getFontMetrics();
            float letterY = (named ? h * 0.44f : h / 2f) - (fm.ascent + fm.descent) / 2f;
            cv.drawText(Monogram.letter(label), w / 2f, letterY, p);
            if (named) {
                Paint n = new Paint(p);
                n.setColor(Monogram.sub(light));
                float size = h * Monogram.NAME;
                n.setTextSize(size);
                String name = label.trim();
                while (n.measureText(name) > w * 0.86f && size > h * 0.07f) { size *= 0.92f; n.setTextSize(size); }   // smaller, never «…»
                Paint.FontMetrics nm = n.getFontMetrics();
                cv.drawText(name, w / 2f, h * 0.80f - (nm.ascent + nm.descent) / 2f, n);
            }
            monograms++;
            return new BitmapDrawable(c.getResources(), b);
        } catch (RuntimeException | OutOfMemoryError e) {
            return new android.graphics.drawable.ColorDrawable(Monogram.fill(light));
        }
    }
}
