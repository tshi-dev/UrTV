package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The family games' characters and places on the TV (docs/GAMES-LOOK.md). The characters are pictures (assets/art/people, listed in people.json): one picture gives the head for a small
 * place, head and chest for a middle one and the half figure for a large one, and a skin tone is laid on where the mask says. The places are the steps of scenes.json (paths, colours, woven
 * patterns, gradients, a letter). Both go into bitmaps that are kept while the screen is open and dropped with it (`close`). One per screen, no network.
 * The files are read once for all the screens (a SoftReference: a TV short of memory takes them back). Nothing waits for a picture that another thread is drawing: only the list of the
 * finished ones has a lock.
 */
final class GameArt {
    /** a character's box, whatever the cut: 220 x 230 units, from -10, 0 */
    static final float BOX_W = 220, BOX_H = 230, BOX_X = -10;

    /** one step: a path with its fill and its line, or a word */
    private static final class Step { Path path; Object fill, line; float w; boolean cap, join; float[] dash; String text; float x, y, size, turn; boolean mid; }
    /** `moods`: the faces that have a picture; `wide`: those where a hand is up beside the head; `base`: the skin's own colour in each picture */
    private static final class Person { String id, moods, wide; int back; final Map<Character, Integer> base = new HashMap<>(); }
    /** narrower than this (design pixels) a character is its head, from LARGE on it is the half figure */
    static final float SMALL = 131, LARGE = 250;
    private static final class Weave { float size, turn; List<Step> steps; }
    /** a game's card and big scene */
    static final class Game { int colour, top, low; List<Step> card, front, sign, big; List<Object[]> people = new ArrayList<>(), faces = new ArrayList<>(); }

    private static final class Data { int[] tones = new int[0]; final Map<Character, float[]> cuts = new HashMap<>(); final Map<String, Weave> weaves = new HashMap<>(); final List<Person> people = new ArrayList<>(); }
    private static final class Places { final Map<String, List<Step>> all = new HashMap<>(); final Map<String, Game> games = new HashMap<>(); List<Step> back; }

    private final Context ctx; private final Typeface face; private final long room; private final float unit;
    private volatile Data data; private volatile Places places; private volatile boolean closed;
    /** a thread's own pen: the page's painter and the screen may draw at the same moment */
    private final ThreadLocal<Paint> pens = new ThreadLocal<Paint>() { @Override protected Paint initialValue() { return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); } };
    private final Map<String, Bitmap> weaves = new java.util.concurrent.ConcurrentHashMap<>();
    private final LinkedHashMap<String, Bitmap> kept = new LinkedHashMap<>(32, .75f, true); private long bytes;

    /** `low`: a TV with little memory keeps about half as many bitmaps, but never fewer than the games' page shows at once (7.6 MB at 1080p: with less, every picture was drawn again at every key; tests/game_people_test.py) */
    GameArt(Context c, Typeface display, boolean low) { ctx = c.getApplicationContext(); face = display; unit = c.getResources().getDisplayMetrics().widthPixels / 1920f; room = (low ? 8L : 14L) << 20; }

    // ---------------------------------------------------------------- the bitmaps

    /** the character `who` (GamePeople.look: with its skin tone) with a face, `w` pixels for 200 units of its box; a face with no picture is the calm one, a picture that cannot be read a plain figure (R-1430); null only when the screen is closed or there is no memory at all */
    Bitmap person(int who, char look, int w) {
        if (closed || w < 8) return null;
        Data d = data(); int tone = GamePeople.tone(who); who = GamePeople.who(who);
        if (d == null || who >= d.people.size()) return who >= 0 ? nobody(who, w) : null;
        if (who < 0) return null;
        Person p = d.people.get(who); char mood = mood(p, look); tone = tone(d, p, mood, tone);
        String key = key(who, mood, tone, w); Bitmap b = kept(key); if (b != null) return b;
        char cut = w < SMALL * unit ? p.wide.indexOf(mood) >= 0 ? 'b' : 's' : w < LARGE * unit ? 'b' : 'h'; float[] part = d.cuts.get(cut);
        int bw = Math.round(BOX_W * w / 200), bh = Math.round(BOX_H * w / 200); String file = p.id + (mood == GamePeople.CALM ? "" : "-" + mood);
        if (cut == 's' && mood == GamePeople.CALM) { file = "small/" + file; part = WHOLE; }
        b = cutOut(file + ".webp", part, bw, bh); if (b == null) return closed ? null : mood == GamePeople.CALM ? nobody(who, w) : person(GamePeople.look(who, tone), GamePeople.CALM, w);   // not kept: the next drawing tries the picture again
        if (tone > 0) { Bitmap skin = cutOut(file + ".m.webp", part, bw, bh); if (skin != null) { toned(b, skin, p.base.get(mood), d.tones[tone - 1]); skin.recycle(); } }
        if (cut == 'h') fade(b);
        return keep(key, b);
    }
    /** the same when it is there already, else null: nothing is read or drawn, so the screen's own thread may ask */
    Bitmap personKept(int who, char look, int w) {
        Data d = data != null ? data : inHand(oldData); int id = GamePeople.who(who);
        if (closed || w < 8 || d == null || id < 0 || id >= d.people.size()) return null;
        Person p = d.people.get(id); char mood = mood(p, look); return kept(key(id, mood, tone(d, p, mood, GamePeople.tone(who)), w));
    }
    private static char mood(Person p, char look) { return p.moods.indexOf(look) >= 0 ? look : GamePeople.CALM; }
    /** does its picture with this face have a hand up beside the head (a glove goes over that one)? A face with no picture is the calm one. */
    boolean hand(int who, char look) { Data d = data(); who = GamePeople.who(who); if (d == null || who < 0 || who >= d.people.size()) return false; Person p = d.people.get(who); char m = mood(p, look); return m != GamePeople.CALM && p.wide.indexOf(m) >= 0; }
    private static int tone(Data d, Person p, char mood, int tone) { return tone > d.tones.length || !p.base.containsKey(mood) ? 0 : tone; }
    private static String key(int who, char mood, int tone, int w) { return "p" + who + mood + tone + "." + w; }
    /** head and shoulders in one soft colour, for a character whose picture cannot be read: the seat is never empty, and the character's own box and name still say who it is */
    private Bitmap nobody(int who, int w) {
        Bitmap b = blank(Math.round(BOX_W * w / 200), Math.round(BOX_H * w / 200), true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(w / 200f, w / 200f); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFB9AF9C); c.drawRoundRect(new RectF(28, 150, 192, 330), 70, 70, p); c.drawRect(92, 120, 128, 165, p);
        p.setColor(0xFFD8CFBD); c.drawOval(new RectF(66, 34, 154, 142), p); return b;
    }
    /** a half figure stands free on the page: its lower end goes out softly, never in a cut line */
    private static void fade(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(); Paint pen = new Paint(); pen.setShader(new LinearGradient(0, h * .88f, 0, h, 0xFF000000, 0, Shader.TileMode.CLAMP));
        pen.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)); new Canvas(b).drawRect(0, h * .88f, w, h, pen);
    }
    private static final float[] WHOLE = {0, 0, 1, 1};
    /** a part of a picture file, w x h pixels, read no larger than that needs */
    private Bitmap cutOut(String file, float[] part, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        try {
            try (java.io.InputStream in = ctx.getAssets().open("art/people/" + file)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0) return null;
            o.inJustDecodeBounds = false; o.inScaled = false; o.inSampleSize = 1; while (o.outWidth * part[2] / (o.inSampleSize * 2) >= w) o.inSampleSize *= 2;
            Bitmap all; try (java.io.InputStream in = ctx.getAssets().open("art/people/" + file)) { all = BitmapFactory.decodeStream(in, null, o); }
            Bitmap b = all == null ? null : blank(w, h, true);
            if (b != null) {
                int W = all.getWidth(), H = all.getHeight(); Paint pen = new Paint(Paint.FILTER_BITMAP_FLAG); Matrix m = new Matrix();
                m.setTranslate(-part[0] * W, -part[1] * H); m.postScale(w / (part[2] * W), h / (part[3] * H)); new Canvas(b).drawBitmap(all, m, pen);
            }
            if (all != null) all.recycle();
            return b;
        } catch (java.io.IOException | OutOfMemoryError e) { return null; }   // a TV with no room left shows the screen without the person, never a crash
    }
    /** puts a tone on the skin: as much as the mask's grey says, its shadows and lips follow, nothing else changes. The same table is in games/art/people_cut.js and the phones' pages. */
    private static void toned(Bitmap b, Bitmap mask, int own, int tone) {
        int w = b.getWidth(), h = b.getHeight(); int[] row = new int[w], m = new int[w], t = new int[768];
        for (int c = 0; c < 3; c++) { int s = 16 - 8 * c, from = own >> s & 255, to = tone >> s & 255; for (int v = 0; v < 256; v++) t[c << 8 | v] = v <= from || to <= from ? Math.min(255, v * to / Math.max(1, from)) : to + (v - from) * (255 - to) / Math.max(1, 255 - from); }
        for (int y = 0; y < h; y++) {
            mask.getPixels(m, 0, w, 0, y, w, 1); boolean any = false; for (int v : m) if ((v & 255) > 8) { any = true; break; }
            if (!any) continue;
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) {
                int k = m[x] & 255, v = row[x]; if (k <= 8 || v >>> 24 == 0) continue; int R = v >> 16 & 255, G = v >> 8 & 255, B = v & 255;
                row[x] = v & 0xFF000000 | R + (t[R] - R) * k / 255 << 16 | G + (t[256 | G] - G) * k / 255 << 8 | B + (t[512 | B] - B) * k / 255;
            }
            b.setPixels(row, 0, w, 0, y, w, 1);
        }
    }
    /** the colour behind a character */
    int back(int who) { Data d = data(); who = GamePeople.who(who); return d == null || who < 0 || who >= d.people.size() ? 0xFF55585E : d.people.get(who).back; }

    /** the character's own skin, 0 for one that has no tones (an animal, the computer) */
    int skin(int who) { Data d = data(); who = GamePeople.who(who); return d == null || who < 0 || who >= d.people.size() || !d.people.get(who).base.containsKey(GamePeople.CALM) ? 0 : d.people.get(who).base.get(GamePeople.CALM); }
    /** the colour of a tone, 1 to GamePeople.TONES */
    int tone(int i) { Data d = data(); return d == null || i < 1 || i > d.tones.length ? 0xFF55585E : d.tones[i - 1]; }

    /** a whole place, its layers one over the other; `flip`: seen from the other side (English); not kept: the screen holds it */
    Bitmap place(int w, int h, boolean flip, boolean solid, String... names) {
        Places p = closed ? null : places(); if (p == null) return null;
        Bitmap b = blank(w, h, !solid); if (b == null) return null;
        Canvas c = new Canvas(b); float k = w / 1920f;
        if (flip) { c.translate(w, 0); c.scale(-1, 1); }
        c.scale(k, k);
        for (String n : names) if (p.all.get(n) != null) draw(c, p.all.get(n), k);
        return b;
    }
    /** a small piece of a place (a cushion, the empty seat), `uw` x `uh` units at `w` pixels wide */
    Bitmap piece(String name, float uw, float uh, int w) {
        if (closed || w < 2) return null;
        String key = "s" + name + w; Bitmap b = kept(key);
        if (b != null) return b;
        Places p = places(); if (p == null || p.all.get(name) == null) return null;
        float k = w / uw; b = blank(w, Math.round(uh * k), true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(k, k); draw(c, p.all.get(name), k);
        return keep(key, b);
    }
    Game game(String id) { Places p = closed ? null : places(); if (p == null) return null; Game g = p.games.get(id); return g != null ? g : p.games.get("other"); }
    /** the drawing on a game's card (the colour under it is the card's own), `w` pixels wide for 352 units */
    Bitmap card(String id, int w, int h) {
        String key = "c" + id + w; Bitmap b = kept(key);
        if (b != null) return b;
        Game g = game(id); if (g == null) return null;
        float k = w / 352f; b = blank(w, h, true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(k, k);
        corners(c, 352, h / k, 33);
        for (Object[] f : g.faces) figure(c, f, k);
        draw(c, g.card, k);
        return keep(key, b);
    }
    /** the wall of the big scene (the woven band, the stars, the lamp), the same for every game */
    Bitmap heroWall(int w, int h, boolean flip) {
        String key = "hw" + w + flip; Bitmap b = kept(key);
        if (b != null) return b;
        Places p = closed ? null : places(); if (p == null) return null;
        float k = w / 1728f; b = blank(w, h, true); if (b == null) return null;
        Canvas c = new Canvas(b); if (flip) { c.translate(w, 0); c.scale(-1, 1); } c.scale(k, k); corners(c, 1728, h / k, 43); draw(c, p.back, k);
        return keep(key, b);
    }
    /** a game's table and what is on it, 900 x 440 units: it stands before the people */
    Bitmap hero(String id, int w, int h) {
        String key = "h" + id + w; Bitmap b = kept(key);
        if (b != null) return b;
        Game g = game(id); if (g == null) return null;
        float k = w / 900f; b = blank(w, h, true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(k, k);
        draw(c, g.front, k);
        return keep(key, b);
    }
    /** the big signs reach from -4 to 300 in their 290: drawn this much smaller they stand whole (R-1207) */
    static final float BIG = .93f;
    /** the simple look: a game's one flat sign (200 x 150 units), or the big one of the page's top (720 x 290) */
    Bitmap sign(String id, int w, boolean large) {
        String key = (large ? "b" : "g") + id + w; Bitmap b = kept(key);
        if (b != null) return b;
        Game g = game(id); if (g == null) return null;
        float k = w / (large ? 720f : 240f); b = blank(w, Math.round((large ? 290 : 170) * k), true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(k, k); if (large) { c.translate(25, 7); c.scale(BIG, BIG); } else c.translate(20, 8);
        draw(c, large ? g.big : g.sign, large ? k * BIG : k);
        return keep(key, b);
    }
    /** nothing is drawn outside the box's round corners (the view cuts them too; this holds where a TV does not) */
    private static void corners(Canvas c, float w, float h, float r) { Path p = new Path(); p.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW); c.clipPath(p); }
    private void figure(Canvas c, Object[] f, float k) {
        float w = ((Number) f[3]).floatValue(), s = w / 200, x = ((Number) f[1]).floatValue() + BOX_X * s, y = ((Number) f[2]).floatValue();
        Bitmap b = person(GamePeople.index((String) f[0]), ((String) f[4]).charAt(0), Math.round(w * k)); if (b != null) c.drawBitmap(b, null, new RectF(x, y, x + BOX_W * s, y + BOX_H * s), pens.get());
    }

    /** leaving the screen: everything goes. Let go, not recycled: the painter may still have a picture in its hand (a view that is drawn once more, a cell that is being woven), and a recycled one ends the app there */
    synchronized void close() {
        closed = true;
        kept.clear(); weaves.clear(); bytes = 0; data = null; places = null;
    }
    synchronized long bytesKept() { return bytes; }

    private synchronized Bitmap kept(String key) { return closed ? null : kept.get(key); }
    private synchronized Bitmap keep(String key, Bitmap b) {
        if (closed) return b;   // the screen went while it was being drawn
        Bitmap was = kept.put(key, b); if (was != null) bytes -= was.getByteCount();
        bytes += b.getByteCount();
        java.util.Iterator<Map.Entry<String, Bitmap>> it = kept.entrySet().iterator();   // the oldest first; a view may still show it, so it is let go and not recycled
        while (bytes > room && kept.size() > 1 && it.hasNext()) { Bitmap old = it.next().getValue(); if (old == b) continue; bytes -= old.getByteCount(); it.remove(); }
        return b;
    }
    static Bitmap blank(int w, int h, boolean clear) {
        try { return Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), clear ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565); }
        catch (OutOfMemoryError e) { return null; }   // a TV with no room left shows the plain screen, never a crash
    }

    // ---------------------------------------------------------------- the drawing

    private void draw(Canvas c, List<Step> steps, float k) { if (steps != null) for (Step s : steps) step(c, s, k); }
    private void step(Canvas c, Step s, float k) {
        Paint paint = pens.get();
        if (s.text != null) {
            paint.setShader(null); paint.setPathEffect(null); paint.setStyle(Paint.Style.FILL); paint.setColor((Integer) s.fill);
            paint.setTypeface(face); paint.setTextSize(s.size); paint.setTextAlign(Paint.Align.CENTER);
            c.save(); c.rotate(s.turn, s.x, s.y); float[] at = s.mid ? InkText.middle(paint, s.text, 0, 0) : new float[2]; c.drawText(s.text, s.x + at[0], s.y + at[1], paint); c.restore();   // a letter in a box: by its ink (R-1185)
            return;
        }
        if (s.fill != null && colour(s.fill, k)) { paint.setPathEffect(null); paint.setStyle(Paint.Style.FILL); c.drawPath(s.path, paint); }
        if (s.line != null && colour(s.line, k)) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(s.w); paint.setStrokeCap(s.cap ? Paint.Cap.ROUND : Paint.Cap.BUTT); paint.setStrokeJoin(s.join ? Paint.Join.ROUND : Paint.Join.MITER);
            paint.setPathEffect(s.dash == null ? null : new DashPathEffect(s.dash, 0));
            c.drawPath(s.path, paint);
        }
        paint.setShader(null);
    }
    /** a colour, a gradient, or a woven pattern; false when it cannot be made */
    private boolean colour(Object v, float k) {
        Paint paint = pens.get(); paint.setShader(null);
        if (v instanceof Integer) { paint.setColor((Integer) v); return true; }
        @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) v;
        Matrix at = matrix(floats(m.get("m")));
        paint.setColor(0xFF000000);
        if (m.get("g") != null) {
            float[] a = floats(m.get("v")); List<?> st = (List<?>) m.get("s"); int[] cs = new int[st.size()]; float[] ps = new float[cs.length];
            for (int i = 0; i < cs.length; i++) { List<?> x = (List<?>) st.get(i); ps[i] = ((Number) x.get(0)).floatValue(); cs[i] = parse((String) x.get(1)); }
            Shader sh = "l".equals(m.get("g")) ? new LinearGradient(a[0], a[1], a[2], a[3], cs, ps, Shader.TileMode.CLAMP) : new RadialGradient(a[0], a[1], a[2], cs, ps, Shader.TileMode.CLAMP);
            sh.setLocalMatrix(at); paint.setShader(sh); return true;
        }
        String name = (String) m.get("p"); int alpha = 255;
        if (name.startsWith("stars") && name.length() > 5) { alpha = Integer.parseInt(name.substring(5)) * 255 / 100; name = "stars"; }
        Data d = data(); Weave w = d == null ? null : d.weaves.get(name); if (w == null) return false;
        float[] f = floats(m.get("m")); float grow = (float) Math.sqrt(Math.abs(f[0] * f[3] - f[1] * f[2])) * k;
        int cell = Math.max(4, Math.min(320, Math.round(w.size * grow)));   // the cell at the size it is seen, a whole number of pixels: sharp, and no seam
        Bitmap b = cell(name, w, cell); if (b == null) return false;
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix q = new Matrix(); q.setScale(w.size / cell, w.size / cell); q.postRotate(w.turn); q.postConcat(at);
        sh.setLocalMatrix(q); paint.setShader(sh); paint.setAlpha(alpha);
        return true;
    }
    private Bitmap cell(String name, Weave w, int cell) {
        String key = name + cell; Bitmap b = weaves.get(key);
        if (b == null) {
            b = blank(cell, cell, true); if (b == null) return null;
            Canvas c = new Canvas(b); c.scale(cell / w.size, cell / w.size);
            Paint paint = pens.get(), was = new Paint(paint); draw(c, w.steps, cell / w.size); paint.set(was);
            weaves.put(key, b);
        }
        return b;
    }
    /** one cell of a woven pattern, to be repeated by a drawable: a whole wall costs a few kilobytes */
    Bitmap weave(String name, int px) { Data d = closed ? null : data(); Weave w = d == null ? null : d.weaves.get(name); return w == null ? null : cell(name, w, Math.max(4, px)); }
    private static Matrix matrix(float[] f) { Matrix m = new Matrix(); m.setValues(new float[] {f[0], f[2], f[4], f[1], f[3], f[5], 0, 0, 1}); return m; }

    // ---------------------------------------------------------------- the files

    private static final Object PEOPLE = new Object(), PLACES = new Object();
    private static volatile java.lang.ref.SoftReference<Data> oldData; private static volatile java.lang.ref.SoftReference<Places> oldPlaces;   // nothing in them changes once they are read
    private Data data() {
        Data d = data; if (d != null) return d;
        synchronized (PEOPLE) { d = inHand(oldData); if (d == null && (d = readPeople()) != null) oldData = new java.lang.ref.SoftReference<>(d); }
        if (!closed) data = d;
        return d;
    }
    private Places places() {
        Places p = places; if (p != null) return p;
        synchronized (PLACES) { p = inHand(oldPlaces); if (p == null && (p = readPlaces()) != null) oldPlaces = new java.lang.ref.SoftReference<>(p); }
        if (!closed) places = p;
        return p;
    }
    private static <T> T inHand(java.lang.ref.SoftReference<T> r) { return r == null ? null : r.get(); }
    /** both files are in memory: a screen can be drawn without waiting for them (and this never waits for a thread that reads them now) */
    boolean ready() {
        if (data == null) data = inHand(oldData);
        if (places == null) places = inHand(oldPlaces);
        return data != null && places != null;
    }
    /** reads them (about 250 KB of text), from a thread */
    void read() { data(); places(); }

    private Object json(String name) {
        try (java.io.InputStream in = ctx.getAssets().open("art/" + name)) { return MiniJson.parse(new String(Bounded.readAll(in, 1 << 20), StandardCharsets.UTF_8)); }
        catch (Exception e) { return null; }
    }
    private Data readPeople() {
        Object o = json("people.json"); if (!(o instanceof Map)) return null;
        Data d = new Data(); Map<?, ?> all = (Map<?, ?>) o; List<?> tn = (List<?>) all.get("tones"); d.tones = new int[tn.size()]; for (int i = 0; i < d.tones.length; i++) d.tones[i] = parse((String) tn.get(i));
        for (Map.Entry<?, ?> e : ((Map<?, ?>) all.get("pat")).entrySet()) { Map<?, ?> v = (Map<?, ?>) e.getValue(); Weave w = new Weave(); w.size = num(v.get("size")); w.turn = num(v.get("turn")); w.steps = steps(v.get("o")); d.weaves.put((String) e.getKey(), w); }
        for (Map.Entry<?, ?> e : ((Map<?, ?>) all.get("cuts")).entrySet()) d.cuts.put(((String) e.getKey()).charAt(0), floats(e.getValue()));
        for (Object x : (List<?>) all.get("people")) {
            Map<?, ?> v = (Map<?, ?>) x; Person p = new Person(); p.back = parse((String) v.get("b"));
            p.id = (String) v.get("id"); p.moods = String.valueOf(v.get("m")); p.wide = v.get("u") instanceof String ? (String) v.get("u") : "";
            if (v.get("s") instanceof String) for (char m : p.moods.toCharArray()) { Object own = v.get("t") instanceof Map ? ((Map<?, ?>) v.get("t")).get(String.valueOf(m)) : null; p.base.put(m, parse((String) (own instanceof String ? own : v.get("s")))); }
            d.people.add(p);
        }
        return d;
    }
    private Places readPlaces() {
        Object o = json("scenes.json"); if (!(o instanceof Map)) return null;
        Places p = new Places(); Map<?, ?> all = (Map<?, ?>) o; p.back = steps(all.get("back"));
        for (Map.Entry<?, ?> e : ((Map<?, ?>) all.get("places")).entrySet()) p.all.put((String) e.getKey(), steps(e.getValue()));
        Object t = json("tables.json"); if (t instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) ((Map<?, ?>) t).get("places")).entrySet()) p.all.put((String) e.getKey(), steps(e.getValue()));   // the tables that lie under a game (.github/tools/make_game_tables.py)
        Object box = json("play.json");   // «وش نلعب؟», the box that is no game: drawn beside the games' own file, which comes from games/art
        for (Object o2 : new Object[] {all, box}) if (o2 instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) ((Map<?, ?>) o2).get("games")).entrySet()) {
            Map<?, ?> v = (Map<?, ?>) e.getValue(); Game g = new Game(); List<?> two = (List<?>) v.get("g");
            g.colour = parse((String) v.get("c")); g.top = parse((String) two.get(0)); g.low = parse((String) two.get(1)); g.card = steps(v.get("card")); g.front = steps(v.get("front")); g.sign = steps(v.get("sign")); g.big = steps(v.get("big"));
            for (Object f : (List<?>) v.get("people")) g.people.add(((List<?>) f).toArray());
            for (Object f : (List<?>) v.get("faces")) g.faces.add(((List<?>) f).toArray());
            p.games.put((String) e.getKey(), g);
        }
        return p;
    }
    private static List<Step> steps(Object list) {
        List<Step> r = new ArrayList<>();
        for (Object x : (List<?>) list) {
            Map<?, ?> v = (Map<?, ?>) x; Step s = new Step();
            s.fill = v.get("f") instanceof String ? (Object) parse((String) v.get("f")) : v.get("f");
            if (v.get("t") != null) { s.text = (String) v.get("t"); s.x = num(v.get("x")); s.y = num(v.get("y")); s.size = num(v.get("z")); s.turn = num(v.get("r")); s.mid = v.get("i") != null; r.add(s); continue; }
            s.path = path((String) v.get("d")); s.line = v.get("s") instanceof String ? (Object) parse((String) v.get("s")) : v.get("s");
            s.w = num(v.get("w")); s.cap = v.get("c") != null; s.join = v.get("j") != null; s.dash = v.get("k") == null ? null : floats(v.get("k"));
            r.add(s);
        }
        return r;
    }
    private static float num(Object v) { return v instanceof Number ? ((Number) v).floatValue() : 0; }
    private static float[] floats(Object v) { List<?> l = (List<?>) v; float[] f = new float[l.size()]; for (int i = 0; i < f.length; i++) f[i] = num(l.get(i)); return f; }
    /** #RRGGBB or #RRGGBBAA */
    static int parse(String c) { long v = Long.parseLong(c.substring(1), 16); return c.length() > 7 ? (int) ((v >>> 8) | (v & 0xFF) << 24) : (int) (v | 0xFF000000L); }
    /** the absolute M L Q C Z the tool writes */
    static Path path(String d) {
        Path p = new Path(); float[] v = new float[6]; int i = 0, n = d.length();
        while (i < n) {
            char c = d.charAt(i++);
            if (c == 'Z') { p.close(); continue; }
            int need = c == 'C' ? 6 : c == 'Q' ? 4 : 2;
            for (int k = 0; k < need; k++) { while (d.charAt(i) == ' ') i++; int st = i; while (i < n && "-.0123456789".indexOf(d.charAt(i)) >= 0) i++; v[k] = Float.parseFloat(d.substring(st, i)); }
            if (c == 'M') p.moveTo(v[0], v[1]); else if (c == 'L') p.lineTo(v[0], v[1]); else if (c == 'Q') p.quadTo(v[0], v[1], v[2], v[3]); else p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]);
        }
        p.computeBounds(new RectF(), true);   // kept inside the path: found now, while one thread has it
        return p;
    }
}
