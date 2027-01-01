package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The owner's own photos (up to MAX), kept in this app's private folder files/own as 1.jpg, 2.jpg, ... with no
 * gaps. The screensaver page gets them through PhotoCache; the launcher reads them through ConfigProvider (read
 * only, READ_CONFIG). They arrive through ADB (SaverReceiver PHOTOS, optimize/photos.sh) and, since 4.3, from a paired phone (the launcher's
 * /u page, ConfigProvider «phone_photo_add»: resized on the phone, no camera or location data).
 *
 * Every file is checked before it is kept, so the screen never decodes more than it can hold: a JPEG, at most
 * MAX_BYTES, at most MAX_SIDE a side and MAX_PIXELS in all (optimize/photos.sh sends 1920 px wide).
 */
final class Own {
    /**
     * the most kept (4.1 reports asked for more than 10; 4.3: 50); a weak TV (Prefs.lowRam) keeps MAX_LOW: each photo is decoded at full screen size.
     * Memory does not grow with the count: the page decodes one photo at a time (and the next), so 50 cost only flash: about 0.4 MB each
     * as optimize/photos.sh and the phone send them (1920 px, JPEG 85), 20 MB for 50; FREE_KEEP stays free on the TV after each one.
     */
    static final int MAX = 50, MAX_MID = 25, MAX_LOW = 10;
    static final long FREE_KEEP = 200L << 20;

    /** how many this TV keeps */
    static int max(Context c) { return Prefs.lowRam(c) ? MAX_LOW : Prefs.midRam(c) ? MAX_MID : MAX; }
    static final long MAX_BYTES = 3L << 20;
    static final int MAX_SIDE = 3840, MAX_PIXELS = 3840 * 2160;
    static final String MIX = "mix", ONLY = "only", ALBUM = "album";   // album: only the album card shows them, they stay out of the wallpaper rotation

    private Own() {}

    static File dir(Context c) { return new File(c.getFilesDir(), "own"); }

    static File file(Context c, int n) { return new File(dir(c), n + ".jpg"); }

    /** 4.4: photo n's mask for the glass clock (docs/OWN-PHOTO-MASK.md), a PNG beside it; it moves and goes with its photo */
    static File mask(Context c, int n) { return new File(dir(c), n + ".mask.png"); }

    /** 4.4: the day photo n was taken, "2026-03-14", as the phone that sent it read it; a small file beside it that moves and goes with its photo, none when nobody knew */
    private static File day(Context c, int n) { return new File(dir(c), n + ".day"); }

    /** a mask is taken only for the photo added last, and only this soon after it (the phone sends the two one after the other) */
    static final long MASK_WINDOW_MS = 2 * 60 * 1000;

    /**
     * 4.4: keeps png as the mask of the last photo: null, or why not ("late": no photo was just added; "shape": not the photo's shape within 2 %;
     * "tones": not mostly black and white, or all one of them; "cover": the scenery too little or too much, or no sky along the top; "edge": its top
     * edge ragged; "bad": not a PNG). The shape is the photo's, the size any. The checks are MaskCheck's, the light form of our cut-outs' gate.
     */
    static synchronized String addMask(Context c, byte[] png) {
        int n = count(c);
        File photo = file(c, n);
        if (n == 0 || System.currentTimeMillis() - photo.lastModified() > MASK_WINDOW_MS) return "late";
        android.graphics.BitmapFactory.Options b = new android.graphics.BitmapFactory.Options();
        b.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length, b);
        android.graphics.BitmapFactory.Options p = new android.graphics.BitmapFactory.Options();
        p.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(photo.getPath(), p);
        if (b.outWidth <= 0 || b.outHeight <= 0 || !"image/png".equals(b.outMimeType) || p.outWidth <= 0) return "bad";
        if (!MaskCheck.sameShape(b.outWidth, b.outHeight, p.outWidth, p.outHeight)) return "shape";
        android.graphics.BitmapFactory.Options s = new android.graphics.BitmapFactory.Options();
        s.inSampleSize = Math.max(1, Math.min(b.outWidth, b.outHeight) / 120);
        android.graphics.Bitmap small = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length, s);
        if (small == null) return "bad";
        int sw = small.getWidth(), sh = small.getHeight();
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);
        small.recycle();
        if (!MaskCheck.twoTone(px)) return "tones";
        if (!MaskCheck.cover(px, sw, sh)) return "cover";
        if (!MaskCheck.smooth(px, sw, sh)) return "edge";
        File tmp = new File(dir(c), "mask.tmp");
        try (OutputStream o = new FileOutputStream(tmp)) { o.write(png); } catch (IOException e) { tmp.delete(); return "bad"; }
        if (!tmp.renameTo(mask(c, n))) { tmp.delete(); return "bad"; }
        new Prefs(c).bumpOwnRev();
        return null;
    }

    /** where ConfigProvider lets the shell write the next photo before SaverReceiver adds it */
    static File incoming(Context c) { return new File(dir(c), "in.tmp"); }

    /** how many photos are kept (1.jpg up to the first gap) */
    static int count(Context c) {
        int n = 0;
        int max = max(c);   // a weak TV shows its first MAX_LOW (more kept from elsewhere stay on disk, unused)
        while (n < max && file(c, n + 1).isFile()) n++;
        return n;
    }

    /** the mode that applies: only counts while there is a photo, else mix (nothing changes for anyone with none) */
    static String mode(Context c) {
        String m = new Prefs(c).ownMode();
        return (ONLY.equals(m) || ALBUM.equals(m)) && count(c) > 0 ? m : MIX;
    }

    /** "" when src is a photo we can keep, else why not */
    static String check(File src) {
        if (!src.isFile() || src.length() == 0) return "no such file";
        if (src.length() > MAX_BYTES) return "larger than " + (MAX_BYTES >> 20) + " MB (optimize/photos.sh shrinks it first)";
        try (InputStream in = new FileInputStream(src)) {
            if (in.read() != 0xFF || in.read() != 0xD8) return "not a JPEG";
        } catch (IOException e) {
            return "cannot read it";
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(src.getPath(), o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return "not a readable JPEG";
        if (o.outWidth > MAX_SIDE || o.outHeight > MAX_SIDE || (long) o.outWidth * o.outHeight > MAX_PIXELS)
            return "larger than 3840x2160 pixels";
        return "";
    }

    /** Keeps src as the next photo. null when done, else why not; src (in.tmp) is gone either way. */
    static String add(Context c, File src) { return add(c, src, ""); }

    /** @param taken  4.4: the day it was taken, "" when it is not known */
    static String add(Context c, File src, String taken) {
        String why = keep(c, src, taken);
        if (why != null && src.equals(incoming(c))) src.delete();   // never leave a refused file to be taken for the next one
        return why;
    }

    private static synchronized String keep(Context c, File src, String taken) {
        int twin = twin(c, src);
        if (twin > 0) {   // 4.4 beta 4: the same photo again (a phone's retry): kept once, and the add is done
            if (date(c, twin).isEmpty() && remember(c, twin, taken)) new Prefs(c).bumpOwnRev();   // 4.4: sent again, it brings the day it was taken
            if (src.equals(incoming(c))) src.delete();
            return null;
        }
        if (count(c) >= max(c)) return "already " + max(c) + " photos (delete one first)";
        String why = check(src);
        if (!why.isEmpty()) return why;
        if (c.getFilesDir().getUsableSpace() < FREE_KEEP) return "the TV is nearly full (less than " + (FREE_KEEP >> 20) + " MB free)";
        File dir = dir(c);
        if (!dir.isDirectory() && !dir.mkdirs()) return "no room to keep it";
        File dest = file(c, count(c) + 1), tmp = new File(dir, "add.tmp");
        try {
            if (src.equals(incoming(c))) {
                if (!src.renameTo(dest)) return "no room to keep it";
            } else {
                try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (!tmp.renameTo(dest)) return "no room to keep it";
            }
        } catch (IOException e) {
            return "cannot copy it (" + e.getMessage() + ")";
        } finally {
            tmp.delete();
        }
        remember(c, count(c), taken);
        new Prefs(c).bumpOwnRev();
        return null;
    }

    private static boolean remember(Context c, int n, String taken) {
        day(c, n).delete();
        if (taken == null || !taken.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return false;
        try (OutputStream o = new FileOutputStream(day(c, n))) { o.write(taken.getBytes(java.nio.charset.StandardCharsets.US_ASCII)); return true; }
        catch (IOException e) { day(c, n).delete(); return false; }   // the photo without its date
    }

    /** 4.4 beta 4: the number of the kept photo with src's bytes, 0 when none (PhotoTwin) */
    static int twin(Context c, File src) {
        int n = count(c);
        File[] kept = new File[n];
        for (int i = 0; i < n; i++) kept[i] = file(c, i + 1);
        return PhotoTwin.find(src, kept);
    }

    /** 4.4 beta 4: a photo the phone sends again while «صوري» is full is the one it has, not a refusal */
    static boolean sameBytes(Context c, byte[] jpeg) {
        File t = null;
        try {
            t = File.createTempFile("twin", ".jpg", c.getCacheDir());
            try (OutputStream o = new FileOutputStream(t)) { o.write(jpeg); }
            return twin(c, t) > 0;
        } catch (IOException e) {
            return false;
        } finally {
            if (t != null) t.delete();
        }
    }

    /** 4.3: see JpegMeta.cameraData */
    static boolean cameraData(byte[] jpeg) { return JpegMeta.cameraData(jpeg); }

    /** R-1450: still the photos of this revision; waits for a delete that is moving them (never on the main thread) */
    static synchronized boolean still(Context c, String rev) { return rev.equals(String.valueOf(new Prefs(c).ownRev())); }

    /** Removes photo n (from 1); the ones after it move up. */
    static synchronized boolean delete(Context c, int n) {
        int all = count(c);
        if (n < 1 || n > all) return false;
        file(c, n).delete();
        mask(c, n).delete();
        day(c, n).delete();
        for (int k = n + 1; k <= all; k++) {
            file(c, k).renameTo(file(c, k - 1));
            if (mask(c, k).isFile()) mask(c, k).renameTo(mask(c, k - 1));
            if (day(c, k).isFile()) day(c, k).renameTo(day(c, k - 1));
        }
        new Prefs(c).bumpOwnRev();
        return true;
    }

    /** 4.4: photo n's file time, the second half of its pick (OwnPick) */
    static long stamp(Context c, int n) { return file(c, n).lastModified(); }

    /**
     * 4.4: deletes the photo the pick names (its mask goes with it, the ones after move up, the album and the rotation see it at once: delete
     * bumps the revision). false when the pick no longer names that photo (deleted or moved meanwhile): nothing is deleted then.
     */
    static synchronized boolean deletePick(Context c, OwnPick p) {
        return p != null && p.same(count(c), stamp(c, p.n)) && delete(c, p.n);
    }

    /** 4.4: a small copy of photo n for a grid (its long side about `side` px), null when it cannot be read */
    static android.graphics.Bitmap thumb(Context c, int n, int side) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file(c, n).getPath(), o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= side) sample *= 2;
        BitmapFactory.Options d = new BitmapFactory.Options();
        d.inSampleSize = sample;
        return BitmapFactory.decodeFile(file(c, n).getPath(), d);
    }

    /** 4.4: the same as a JPEG for the phone page (about 320 px, quality 70: a few KB), null when it cannot be read */
    static byte[] thumbJpeg(Context c, int n) {
        android.graphics.Bitmap b = thumb(c, n, 320);
        if (b == null) return null;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, out);
        b.recycle();
        return out.toByteArray();
    }

    static synchronized void clear(Context c) {
        File[] all = dir(c).listFiles();
        if (all != null) for (File f : all) f.delete();
        new Prefs(c).bumpOwnRev();
    }

    /** the day photo n was TAKEN, "2026-03-14"; "" when it is not known (sent before 4.4, by a computer or from a USB stick). It was the day it was added, which a caption under a photo does not say (R-863) */
    static String date(Context c, int n) {
        byte[] b = new byte[10];
        try (java.io.DataInputStream in = new java.io.DataInputStream(new FileInputStream(day(c, n)))) { in.readFully(b); return new String(b, java.nio.charset.StandardCharsets.US_ASCII); }
        catch (IOException e) { return ""; }
    }

    /** "245 KB 1920x1080" */
    static String describe(Context c, int n) {
        File f = file(c, n);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return (f.length() + 1023) / 1024 + " KB " + o.outWidth + "x" + o.outHeight;
    }
}
