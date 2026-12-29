package sa.urtv.home;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The photos over the Eid's greeting on the home (EidScreen): the family's own, a few of them side by side (EidRule.strip), when they have photos of their own on the home; else one of
 * ours, from the photos this app carries, so there is always one, with no network. A guest never sees theirs. Read and decoded on the caller's thread, never the UI's, at the band's size.
 */
final class EidPhotos {
    private EidPhotos() { }

    /** ours, by the Eid and its day; the first of each is the eve's, "+" the evenings of its days (docs/PHOTO-CREDITS.md has whose they are) */
    private static final String[] FITR = {"night/yUcH008GS6A.jpg", "wallpapers/f5ZB0LHwi0s.jpg", "wallpapers/LAj90eAXOZA.jpg", "wallpapers/XDtzu1D2P8c.jpg"};
    private static final String[] ADHA = {"night/0rvKw0fDiHk.jpg", "wallpapers/XDtzu1D2P8c.jpg", "wallpapers/t3dlLOhdEzs.jpg", "wallpapers/LAj90eAXOZA.jpg", "wallpapers/f5ZB0LHwi0s.jpg"};
    private static final String EVENING = "wallpapers/9hWJs7iblh8.jpg";

    /** which part of a photo's height the band shows, 0 its top, 1 its foot: theirs a little over the middle (a head is in the upper half), ours each as it is best */
    private static float low(String ours) {
        return ours == null ? .35f : ours.contains("f5ZB0") ? .08f : ours.contains("t3dlL") ? .92f : ours.contains("XDtzu") ? .55f : ours.startsWith("night/") ? .6f : .5f;
    }

    static final class Band {
        final List<Bitmap> photos = new ArrayList<>();
        double[] widths = new double[0];
        float[] low = new float[0];
    }

    private interface Source { InputStream open() throws IOException; }

    static String ours(int eid, int n, boolean dark) {
        String[] all = eid == EidRule.FITR ? FITR : ADHA;
        return n > 0 && dark ? EVENING : all[Math.min(n, all.length - 1)];
    }

    /** one of ours at this size (never theirs) */
    static Bitmap ours(Context c, int eid, int n, boolean dark, int w, int h) { final String name = ours(eid, n, dark); return decode(c, () -> c.getAssets().open(name), w, h); }

    /** which part of its height is shown */
    static float low(int eid, int n, boolean dark) { return low(ours(eid, n, dark)); }

    /** in its view: whole across or up and down, never stretched; which part of its height is the photo's own ({@link #low}) */
    static void place(android.widget.ImageView v, Bitmap photo, float low) {
        v.setScaleType(android.widget.ImageView.ScaleType.MATRIX);
        v.setImageBitmap(photo);
        if (photo == null) return;
        v.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, or, om) -> fit(v, photo, low, r - l, b - t));
        fit(v, photo, low, v.getWidth(), v.getHeight());
    }

    private static void fit(android.widget.ImageView v, Bitmap photo, float low, float w, float h) {
        if (w <= 0 || h <= 0) return;
        float k = Math.max(w / photo.getWidth(), h / photo.getHeight());
        android.graphics.Matrix at = new android.graphics.Matrix();
        at.setScale(k, k);
        at.postTranslate((w - photo.getWidth() * k) / 2, (h - photo.getHeight() * k) * low);
        v.setImageMatrix(at);
    }

    /** @param turn  which of theirs come first: the next ones every time the greeting comes */
    static Band read(Context c, int eid, int n, boolean dark, int turn, int w, int h) {
        Band b = new Band();
        double band = (double) w / Math.max(1, h);
        int count = Guests.on(c) ? 0 : own(c), used = 0;
        List<Source> theirs = new ArrayList<>();
        double[] shapes = new double[Math.min(count, EidRule.MOST)];
        for (int i = 0; i < count && used < shapes.length; i++) {
            final Uri photo = MainActivity.OWN.buildUpon().appendPath(String.valueOf(Math.floorMod(turn * 3 + i, count) + 1)).build();
            Source s = () -> c.getContentResolver().openInputStream(photo);
            int[] size = size(s);
            if (size == null) continue;   // one that does not open leaves its place to the next
            shapes[used++] = (double) size[0] / size[1];
            theirs.add(s);
        }
        int[] own = {0};
        double[] widths = EidRule.strip(java.util.Arrays.copyOf(shapes, used), band, own);
        b.low = new float[widths.length];
        java.util.Arrays.fill(b.low, low(null));
        for (int i = 0; i < own[0]; i++) b.photos.add(decode(c, theirs.get(i), (int) Math.round(widths[i] * w), h));
        if (widths.length > own[0]) { final String name = ours(eid, n, dark); b.low[own[0]] = low(name); b.photos.add(decode(c, () -> c.getAssets().open(name), (int) Math.round(widths[own[0]] * w), h)); }
        b.widths = widths;
        return b;
    }

    /** how many photos of their own the home may show (the settings' «صوري» for the home; the same question the home's wallpaper asks) */
    private static int own(Context c) {
        try (Cursor q = c.getContentResolver().query(MainActivity.OWN, new String[] {"n", "home"}, null, null, null)) {
            if (q == null || q.getColumnIndex("n") != 0 || !q.moveToFirst()) return 0;
            int home = q.getColumnIndex("home");
            return home >= 0 && "off".equals(q.getString(home)) ? 0 : q.getInt(0);
        } catch (RuntimeException e) { return 0; }
    }

    private static int[] size(Source s) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = s.open()) { if (in == null) return null; BitmapFactory.decodeStream(in, null, o); }
        catch (IOException | RuntimeException e) { return null; }
        return o.outWidth > 0 && o.outHeight > 0 ? new int[] {o.outWidth, o.outHeight} : null;
    }

    /** no larger than it is shown (half of it on a weak TV); null: the ground's colour stands there */
    private static Bitmap decode(Context c, Source s, int w, int h) {
        int[] size = size(s);
        if (size == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        int k = 1;
        double least = Ram.tight(c) ? 0.6 : 1;
        while (size[0] / (k * 2) >= w * least && size[1] / (k * 2) >= h * least) k *= 2;
        o.inSampleSize = k;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (InputStream in = s.open()) { return in == null ? null : BitmapFactory.decodeStream(in, null, o); }
        catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }
}
