package sa.urtv.home;

/**
 * 4.4 beta 2, the owner (build 525: «the icons need to be 100% perfect»; then: «no outline, no small icons»): how an app with no TV banner fills its
 * tile. No Android in the decisions (tests/tile_art_test.py runs them on a JVM); MainActivity.composeTile draws them, off the main thread, once per
 * app, from the icon at the highest density the app has (xxxhdpi), so nothing is blurry.
 *
 * A banner fills the tile (its own art, unchanged). Every other app fills its tile too, with no frame and no tint of a colour of ours:
 *  - an adaptive icon: its BACKGROUND layer covers the whole tile and its FOREGROUND layer is drawn large in the middle (ADAPTIVE_FG of the tile's
 *    height, so the logo, the middle 72 of its 108, is about 80 % of the height): the app's own colours, edge to edge;
 *  - a legacy icon: its transparent padding trimmed first, then fitted to LEGACY_W x LEGACY_H of the tile (a tiny one enlarged at most MAX_UP),
 *    on the colour of its own edge pixels (so it looks native); an icon whose edge is transparent (a bare glyph) gets LIGHT or DARK, whichever
 *    differs more from its own lightness (so white on white never happens).
 */
final class TileArt {
    private TileArt() { }

    static final String BANNER = "banner", ADAPTIVE = "adaptive", ICON = "icon", WIDE = "wide";
    /** the two backings for a bare glyph: a warm light grey and a dark slate (never a tint of the app's colour) */
    static final int LIGHT = 0xFFECE9E3, DARK = 0xFF2B2E36;
    static final float LIGHT_LUM = 0.91f, DARK_LUM = 0.17f;
    /** an adaptive icon's foreground, as a share of the tile's height (its middle 72 of 108, the logo, about 80 % of it) */
    static final float ADAPTIVE_FG = 1.2f;
    /** a legacy icon's box on the tile: 85 % of the height (a square icon), 80 % of the width (a wide logo) */
    static final float LEGACY_W = 0.8f, LEGACY_H = 0.85f, WIDE_ASPECT = 1.3f;
    /** a small bitmap icon is enlarged at most this much */
    static final float MAX_UP = 4f;
    /** an edge with fewer opaque pixels than this share is a bare glyph's (no colour of its own to take) */
    static final float EDGE_OPAQUE = 0.6f;
    /** the highest density asked for an app's icon and banner (DisplayMetrics.DENSITY_XXXHIGH) */
    static final int DENSITY = 640;

    /** what the app shows: its banner, else its icon by its kind and shape */
    static String kind(boolean hasBanner, boolean adaptive, int iw, int ih) {
        if (hasBanner) return BANNER;
        if (adaptive) return ADAPTIVE;
        if (iw > 0 && ih > 0 && iw > ih * WIDE_ASPECT) return WIDE;
        return ICON;
    }

    /** the drawn size {w, h} on a tile of tw x th: an adaptive icon's foreground square, or a legacy icon fitted to its box */
    static int[] box(String kind, int tw, int th, int iw, int ih) {
        if (tw <= 0 || th <= 0) return new int[] {0, 0};
        if (ADAPTIVE.equals(kind)) { int s = Math.round(th * ADAPTIVE_FG); return new int[] {s, s}; }
        float maxW = tw * LEGACY_W, maxH = th * LEGACY_H;
        if (iw <= 0 || ih <= 0) { int s = Math.round(maxH); return new int[] {s, s}; }
        float f = Math.min(Math.min(maxW / iw, maxH / ih), MAX_UP);
        return new int[] {Math.max(1, Math.round(iw * f)), Math.max(1, Math.round(ih * f))};
    }

    /**
     * a legacy icon's tile colour from its edge pixels (its outermost opaque ring: the mean of those with alpha >= 128), or 0 when too few are
     * opaque (a bare glyph: then backing() decides)
     */
    static int edgeColour(int[] edge) {
        if (edge == null || edge.length == 0) return 0;
        long r = 0, g = 0, b = 0; int n = 0;
        for (int p : edge) {
            if (((p >>> 24) & 0xFF) < 128) continue;
            r += (p >> 16) & 0xFF; g += (p >> 8) & 0xFF; b += p & 0xFF; n++;
        }
        if (n < edge.length * EDGE_OPAQUE) return 0;
        return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    /** a picture with an opaque edge that covers less than this of its own box has gaps in its outline (a full square with round corners covers 95 % and more) */
    static final float SOLID = 0.93f;

    /**
     * R-1061 (the owner, on his TV: SmartTube's icon): an icon of separate pieces that reach its edge (a TV and the bar under it) has an opaque edge like a
     * full square, but on the colour of that edge its own shape is gone: a red TV on red. The ground such a picture stands out from, LIGHT or DARK; 0 for
     * every other icon (a full square, a circle, a bare glyph): they stay as they were. {@code px}: its pixels, w x h.
     */
    static int ground(int[] px, int w, int h) {
        int l = w, t = h, r = -1, b = -1, n = 0;
        double lum = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = px[y * w + x];
            if ((p >>> 24) < 128) continue;
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
            lum += lum(p); n++;
        }
        int bw = r - l + 1, bh = b - t + 1;
        if (n == 0 || bw < 8 || bh < 8 || n >= SOLID * bw * bh) return 0;
        int edge = 0;
        for (int x = l; x <= r; x++) { if ((px[t * w + x] >>> 24) >= 128) edge++; if ((px[b * w + x] >>> 24) >= 128) edge++; }
        for (int y = t; y <= b; y++) { if ((px[y * w + l] >>> 24) >= 128) edge++; if ((px[y * w + r] >>> 24) >= 128) edge++; }
        return edge < EDGE_OPAQUE * 2 * (bw + bh) ? 0 : backing((float) (lum / n), n / (float) (bw * bh));
    }

    /** a bare glyph's backing: whichever of LIGHT or DARK differs more from its opaque pixels' mean lightness; none read: LIGHT */
    static int backing(float meanLum, float opaqueShare) {
        if (opaqueShare <= 0f || meanLum < 0f) return LIGHT;
        return Math.abs(meanLum - LIGHT_LUM) >= Math.abs(meanLum - DARK_LUM) ? LIGHT : DARK;
    }

    /** the person's photo on a square tile is this much larger than it, so its own round corners fall outside the tile's */
    static final float OWN_FULL = 1.06f;

    /**
     * R-1121: the shape a kept picture was cut to (GlassArt.corner: square 0.06, rounded 0.24, circle 0.5 of the side), read from its clear corner:
     * on the line to the corner the edge of a round corner stands 0.29 of the corner's size in, so 0.018, 0.07 and 0.146 of the side.
     */
    static String shape(int[] px, int side) {
        if (px[at(side, 0.04f)] >>> 24 > 127) return "square";
        return px[at(side, 0.11f)] >>> 24 > 127 ? "rounded" : "circle";
    }

    private static int at(int side, float in) { int p = Math.round(side * in); return p * side + p; }

    /** R-1121: the same picture but for what a small copy of it changes (a backup's): at most 6 of 255 apart, on the whole */
    static boolean same(int[] a, int[] b) {
        if (a.length != b.length || a.length == 0) return false;
        long off = 0;
        for (int i = 0; i < a.length; i++) for (int s = 0; s < 32; s += 8) off += Math.abs((a[i] >> s & 255) - (b[i] >> s & 255));
        return off <= a.length * 4L * 6;
    }

    /**
     * R-1086: how the picture the person gave an app (IconStore: a square, its corners round or it is a circle) stands on a tile of w x h: {the ground's
     * colour, the picture's side}. The ground is the picture's own, read at the middle of its four sides. One flat colour there (an app's icon, a logo on a
     * colour): the tile goes on in it and nobody sees the picture's edge. A photo: large in the middle of a wide tile, to the edges of a square one.
     */
    static int[] own(int[] px, int pw, int ph, int w, int h) {
        int in = Math.max(1, Math.round(pw * 0.03f)), arm = Math.max(1, Math.round(pw * 0.12f)), n = 0;
        int[] seen = new int[4 * (2 * arm + 1)];
        for (int i = -arm; i <= arm; i++) for (int p : new int[] {px[in * pw + pw / 2 + i], px[(ph - 1 - in) * pw + pw / 2 + i], px[(ph / 2 + i) * pw + in], px[(ph / 2 + i) * pw + pw - 1 - in]})
            if ((p >>> 24) >= 128) seen[n++] = p;
        long r = 0, g = 0, b = 0;
        for (int i = 0; i < n; i++) { r += seen[i] >> 16 & 255; g += seen[i] >> 8 & 255; b += seen[i] & 255; }
        int ground = n == 0 ? LIGHT : 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
        boolean flat = true;
        for (int i = 0; i < n; i++) flat &= far(seen[i] | 0xFF000000, ground) <= SAME;
        if (flat) return new int[] {ground, Math.min(w, h)};
        int c = Math.round(pw * 0.1f);
        boolean circle = (px[c * pw + c] >>> 24) < 128;
        return new int[] {ground, Math.round(Math.min(w, h) * (w > h || circle ? LEGACY_H : OWN_FULL))};
    }

    /** a margin share under which an icon is drawn as it is; over it, its opaque part only */
    static final float TRIM_MIN = 0.06f;

    /**
     * the part of a w x h icon to keep, {x, y, w, h}, from its opaque pixels' bounds (l, t, r, b inclusive): null when nothing is opaque or the
     * empty margin is small (under TRIM_MIN of the side on every side)
     */
    static int[] trim(int w, int h, int l, int t, int r, int b) {
        if (r < l || b < t || w <= 0 || h <= 0) return null;
        int ml = l, mt = t, mr = w - 1 - r, mb = h - 1 - b;
        if (Math.max(Math.max(ml, mr) / (float) w, Math.max(mt, mb) / (float) h) < TRIM_MIN) return null;
        return new int[] {l, t, r - l + 1, b - t + 1};
    }

    /** R-1166: an adaptive icon whose logo would stand lower than this of the tile (most stand at 0.6 to 0.8) is a small picture in an empty box */
    static final float SMALL = 0.55f;
    /** …it is drawn this high (at most NAMED_W of the tile's width), its app's name beside it in the room that is left */
    static final float NAMED_H = 0.62f, NAMED_W = 0.4f, NAMED_GAP = 0.05f, NAMED_WORDS = 0.86f;

    /**
     * R-1166: the logo in an adaptive icon's front layer, {left, top, right, bottom} as parts of the layer, when it is so small there that the tile looks empty;
     * null for every other one (drawn as before). {@code px}: the layer alone at any small size, w x w.
     */
    static float[] small(int[] px, int w) {
        int l = w, t = w, r = -1, b = -1;
        for (int y = 0; y < w; y++) for (int x = 0; x < w; x++) {
            if ((px[y * w + x] >>> 24) < 64) continue;
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
        }
        if (r < 0 || Math.max(r - l + 1, b - t + 1) * ADAPTIVE_FG >= SMALL * w) return null;
        return new float[] {l / (float) w, t / (float) w, (r + 1) / (float) w, (b + 1) / (float) w};
    }

    /** an emblem: hardly wider than tall (a wordmark is much wider), and small in its banner; it is then drawn as large as an icon is on its tile (LEGACY_W, LEGACY_H) */
    static final float EMBLEM_ASPECT = 1.6f, EMBLEM_W = 0.55f, EMBLEM_H = 0.7f;
    /** a channel this close to the ground's is the ground; one this far is the picture (between them: soft edges) */
    private static final int SAME = 10, OTHER = 24;

    /** R-1592: the size of a picture of {@code w} x {@code h} (0 or less: it has none of its own) inside {@code max} x {@code max}: one factor for both sides, never larger than it is */
    static int[] within(int w, int h, int max) {
        if (w <= 0) w = max;
        if (h <= 0) h = max;
        float f = Math.min(1f, max / (float) Math.max(w, h));
        return new int[] {Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f))};
    }

    /**
     * R-1061 (the owner, on his TV: SmartTube's tile): a banner that is one flat colour with a small emblem in its middle looks like a small icon in a box
     * beside the others. The part of such a banner that fills the tile, {x, y, width} of it as parts of its width and height (x and y may be under 0: the
     * ground goes on), or null for every other banner: art to the edges, a wordmark, an emblem that is large already. {@code px}: it at any small size, w x h.
     */
    static float[] emblem(int[] px, int w, int h) {
        if (w < 16 || h < 9 || (px[0] >>> 24) < 250) return null;
        int g = px[0], l = w, t = h, r = -1, b = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int d = far(px[y * w + x], g);
            if ((x == 0 || y == 0 || x == w - 1 || y == h - 1) && d > SAME) return null;   // its ground is not one colour all round
            if (d <= OTHER) continue;
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
        }
        if (r < 0) return null;
        float cw = (r - l + 1) / (float) w, ch = (b - t + 1) / (float) h;
        if (r - l + 1 > (b - t + 1) * EMBLEM_ASPECT || cw > EMBLEM_W || ch > EMBLEM_H) return null;
        float part = Math.max(cw / LEGACY_W, ch / LEGACY_H);   // what of the banner is seen: the emblem fills its box
        return new float[] {(l + r + 1) / 2f / w - part / 2, (t + b + 1) / 2f / h - part / 2, part};
    }

    private static int far(int p, int g) {
        if ((p >>> 24) < 250) return 255;
        return Math.max(Math.abs((p >> 16 & 255) - (g >> 16 & 255)), Math.max(Math.abs((p >> 8 & 255) - (g >> 8 & 255)), Math.abs((p & 255) - (g & 255))));
    }

    /** a pixel's lightness (Rec. 709 luma of its sRGB channels, 0..1) */
    static float lum(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
    }
}
