package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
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
 * Draws the family games' characters and places on the TV (docs/GAMES-LOOK.md): the steps of assets/art/people.json and scenes.json (paths, colours, three woven
 * patterns, gradients, a letter), into bitmaps that are kept while the screen is open and dropped with it (`close`). One per screen. No picture file, no network.
 * The files are read once for all the screens (a SoftReference: a TV short of memory takes them back). Nothing waits for a picture that another thread is drawing: only the list of the
 * finished ones has a lock.
 */
final class GameArt {
    /** a character's drawing with room for its white edge: 220 x 230 of the drawing's units, from -10, 0 */
    static final float BOX_W = 220, BOX_H = 230, BOX_X = -10;

    /** one step: a path with its fill and its line, or a word */
    private static final class Step { Path path; Object fill, line; float w; boolean cap, join; float[] dash; String text; float x, y, size, turn; boolean mid; }
    private static final class Person { int back, skin; List<int[]> tones = new ArrayList<>(); List<Step> edge = new ArrayList<>(); Map<Character, List<Step>> faces = new HashMap<>(); }
    private static final class Weave { float size, turn; List<Step> steps; }
    /** a game's card and big scene */
    static final class Game { int colour, top, low; List<Step> card, front, sign, big; List<Object[]> people = new ArrayList<>(), faces = new ArrayList<>(); }

    private static final class Data { int[] tones = new int[0]; final Map<String, Weave> weaves = new HashMap<>(); final List<Person> people = new ArrayList<>(); }
    private static final class Places { final Map<String, List<Step>> all = new HashMap<>(); final Map<String, Game> games = new HashMap<>(); List<Step> back; }

    private final Context ctx; private final Typeface face; private final long room;
    private volatile Data data; private volatile Places places; private volatile boolean closed;
    /** a thread's own pen: the page's painter and the screen may draw at the same moment */
    private final ThreadLocal<Paint> pens = new ThreadLocal<Paint>() { @Override protected Paint initialValue() { return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); } };
    private final Map<String, Bitmap> weaves = new java.util.concurrent.ConcurrentHashMap<>();
    private final LinkedHashMap<String, Bitmap> kept = new LinkedHashMap<>(32, .75f, true); private long bytes;

    /** `low`: a TV with little memory keeps about half as many bitmaps, but never fewer than the games' page shows at once (7.6 MB at 1080p: with less, every picture was drawn again at every key; tests/game_people_test.py) */
    GameArt(Context c, Typeface display, boolean low) { ctx = c.getApplicationContext(); face = display; room = (low ? 8L : 14L) << 20; }

    // ---------------------------------------------------------------- the bitmaps

    /** the character `who` (GamePeople.look: with its skin tone) with a face, `w` pixels for the 200 units of the drawing; null when the drawings cannot be read */
    Bitmap person(int who, char look, int w) {
        if (closed || w < 8) return null;
        String key = "p" + who + look + w; Bitmap b = kept(key);
        if (b != null) return b;
        Data d = data(); int tone = GamePeople.tone(who); who = GamePeople.who(who);
        if (d == null || who < 0 || who >= d.people.size()) return null;
        Person p = d.people.get(who); List<Step> steps = p.faces.get(look);
        if (steps == null) steps = p.faces.get('n');
        if (tone > 0 && tone < p.tones.size()) steps = tinted(steps, p.tones.get(0), p.tones.get(tone));
        float k = w / 200f;
        b = blank(Math.round(BOX_W * k), Math.round(BOX_H * k), true); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(k, k); c.translate(-BOX_X, 0);
        draw(c, p.edge, k); draw(c, steps, k);
        return keep(key, b);
    }
    /** the same steps with the skin's colours in another tone; the paths are shared */
    private static List<Step> tinted(List<Step> steps, int[] own, int[] tone) {
        List<Step> r = new ArrayList<>(steps.size());
        for (Step s : steps) {
            Object f = tint(s.fill, own, tone), l = tint(s.line, own, tone); if (f == s.fill && l == s.line) { r.add(s); continue; }
            Step t = new Step(); t.path = s.path; t.fill = f; t.line = l; t.w = s.w; t.cap = s.cap; t.join = s.join; t.dash = s.dash; t.text = s.text; t.x = s.x; t.y = s.y; t.size = s.size; t.turn = s.turn; t.mid = s.mid; r.add(t);
        }
        return r;
    }
    private static Object tint(Object c, int[] own, int[] tone) { if (c instanceof Integer) for (int i = 0; i < own.length; i++) if (own[i] == (Integer) c) return tone[i]; return c; }
    /** the colour behind a character */
    int back(int who) { Data d = data(); who = GamePeople.who(who); return d == null || who < 0 || who >= d.people.size() ? 0xFF55585E : d.people.get(who).back; }

    /** the character's own skin, 0 for one that has no tones (an animal, the computer) */
    int skin(int who) { Data d = data(); who = GamePeople.who(who); return d == null || who < 0 || who >= d.people.size() ? 0 : d.people.get(who).skin; }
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
        Data d = data(); int who = GamePeople.index((String) f[0]); if (d == null || who < 0) return;
        float s = ((Number) f[3]).floatValue() / 200; Person p = d.people.get(who);
        c.save(); c.translate(((Number) f[1]).floatValue(), ((Number) f[2]).floatValue()); c.scale(s, s);
        draw(c, p.edge, k * s); draw(c, p.faces.get(((String) f[4]).charAt(0)), k * s); c.restore();
    }

    /** leaving the screen: everything goes (the screen has already taken its views away) */
    synchronized void close() {
        closed = true;
        for (Bitmap b : kept.values()) b.recycle();
        kept.clear(); weaves.clear(); bytes = 0; data = null; places = null;   // a woven cell may be in the painter's hand now: let go, not recycled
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
    /** reads them (about 600 KB of text), from a thread */
    void read() { data(); places(); }

    private Object json(String name) {
        try (java.io.InputStream in = ctx.getAssets().open("art/" + name)) { return MiniJson.parse(new String(Bounded.readAll(in, 1 << 20), StandardCharsets.UTF_8)); }
        catch (Exception e) { return null; }
    }
    private Data readPeople() {
        Object o = json("people.json"); if (!(o instanceof Map)) return null;
        Data d = new Data(); Map<?, ?> all = (Map<?, ?>) o; List<?> tn = (List<?>) all.get("tones"); d.tones = new int[tn.size()]; for (int i = 0; i < d.tones.length; i++) d.tones[i] = parse((String) tn.get(i));
        for (Map.Entry<?, ?> e : ((Map<?, ?>) all.get("pat")).entrySet()) { Map<?, ?> v = (Map<?, ?>) e.getValue(); Weave w = new Weave(); w.size = num(v.get("size")); w.turn = num(v.get("turn")); w.steps = steps(v.get("o")); d.weaves.put((String) e.getKey(), w); }
        for (Object x : (List<?>) all.get("people")) {
            Map<?, ?> v = (Map<?, ?>) x; Person p = new Person(); p.back = parse((String) v.get("b"));
            for (Object y : (List<?>) v.get("sil")) { Step s = new Step(); s.path = path((String) ((List<?>) y).get(0)); s.w = num(((List<?>) y).get(1)); s.fill = s.line = 0xFFFFFDF7; s.cap = s.join = true; p.edge.add(s); }
            if (v.get("k") instanceof List) for (Object row : (List<?>) v.get("k")) { List<?> l = (List<?>) row; int[] c = new int[l.size()]; for (int i = 0; i < c.length; i++) c[i] = parse((String) l.get(i)); p.tones.add(c); }
            if (p.tones.size() > 1 && v.get("s") instanceof String) p.skin = parse((String) v.get("s"));
            List<Step> own = steps(v.get("o"));
            for (Map.Entry<?, ?> f : ((Map<?, ?>) v.get("e")).entrySet()) { List<Step> l = new ArrayList<>(); for (Object n : (List<?>) f.getValue()) l.add(own.get(((Number) n).intValue())); p.faces.put(((String) f.getKey()).charAt(0), l); }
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
