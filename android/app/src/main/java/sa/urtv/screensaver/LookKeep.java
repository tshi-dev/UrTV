package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 4.4 «شكلك السابق»: the earlier looks of this TV (LookHistory has the rules), kept in the settings file, and a small picture of each in this app's own folder. Every way to change the look (a row, a ready look,
 * the panel over the home, a card held on the home, the phone, saver.sh) writes the same settings, so there is ONE place that keeps: a listener on them, a moment after the last write, off the UI thread. What is
 * compared is the look as it stands, so a process that was killed in between finds the change at its next start.
 * Kept: the layout, the background, the clock, the apps' way, the cards, the greeting, the buttons, the light, the colours, and which photos the home shows. Never: the apps, the city, the adhan, the teams, the
 * accounts, the locks.
 */
final class LookKeep {
    private LookKeep() { }

    static final String KEPT = "lookKept_";      // + "now", "at" (the sitting, how many) and 0, 1, 2…: when it was left, a new line, the look
    static final int MAX = 80 * 1024;            // a picture's limit
    private static final long SETTLE = 1000;     // a look is written in many small writes

    /** the rest of a look beside Prefs.PRESET_FIELDS: the settings as they are stored (their type, what they are when nothing is stored) */
    private static final String[][] MORE = more();
    private static String[][] more() {
        List<String[]> m = new ArrayList<>(Arrays.asList(new String[][] {{"look", "s", GlassStyle.LOOKS[0]}, {"accent", "s", ""}, {"barPercent", "i", "100"}, {"focusStyle", "s", "solid"}, {"glowMode", "s", "off"},
            {"lookSync", "b", "true"}, {"appsAlign", "s", "center"}, {"glassSize", "s", "100"}, {"glassRows", "s", "1"}, {"cardStyle", "s", "current"}, {"cardCorner", "s", "style"}, {"cardSize", "s", "m"},
            {"cardsPlace", "s", Prefs.CARDS_PLACES[0]}, {"cardGlass", "s", ""}, {OneLook.LINE, "s", ""}, {OneLook.WERE, "s", ""}, {OneLook.CLOCK, "s", ""}, {OneLook.BAR, "s", ""}, {OneLook.ICONS, "s", ""}, {OneLook.GLASS, "s", ""}, {"sideCards", "s", Prefs.SIDE_CARDS_DEFAULT}, {"iconLook", "s", "own"}, {"scenePacks", "s", ""}, {"homeMine", "s", ""}, {"homeSame", "b", "true"}, {"homePacksOn", "s", ""}, {"homeOursOn", "b", "true"}}));
        for (int i = 0; i < GlassStyle.SURFACES.length; i++) { m.add(new String[] {"surfacePercent" + i, "i", ""}); m.add(new String[] {"surfaceFill" + i, "s", ""}); }
        return m.toArray(new String[0][]);
    }
    /** kept with the look without making it another one: the screensaver's own three (the person's on every look, R-1084) */
    private static final List<String> QUIET = Arrays.asList("nightDim", "saverPanel", "clockSize");
    /** the look's own notes, as they are stored */
    private static final String[] NOTES = {"presetBefore", "presetApplied", "homePanelHidden", "homePanelMine", "settingsStyle", "settingsStyleBefore"};
    /** the settings whose change may be another look */
    private static final Set<String> WATCH = watch();
    private static Set<String> watch() {
        Set<String> s = new HashSet<>(Arrays.asList("homeLayout", "homeBg", "homeClock", "appsStyle", "homePanel", "greeting", "pillsHidden", "listenPill", "tasksPill", "searchPill", "appearance", "wallDim", "preset", "presetCombo"));
        for (String[] m : MORE) s.add(m[0]);
        return s;
    }

    // ---------------------------------------------------------------- a look as text

    private static String stored(SharedPreferences sp, String[] m) {
        if (!sp.contains(m[0])) return "";
        String v = "b".equals(m[1]) ? String.valueOf(sp.getBoolean(m[0], true)) : "i".equals(m[1]) ? String.valueOf(sp.getInt(m[0], 0)) : sp.getString(m[0], "");
        return v == null || v.equals(m[2]) ? "" : v;
    }

    /** the look as it is now (under Prefs.LOOK_LOCK, the caller's) */
    static String read(Prefs p) {
        SharedPreferences sp = p.store();
        Map<String, String> m = new LinkedHashMap<>();
        m.put("preset", p.preset());   // first: an older version's «شكل كنبة» becomes the look by it
        if (!p.presetCombo().isEmpty()) m.put("presetCombo", p.presetCombo());
        for (String f : Prefs.PRESET_FIELDS) m.put((QUIET.contains(f) ? "-" : "") + f, p.presetField(f));
        for (String[] x : MORE) { String v = stored(sp, x); if (!v.isEmpty()) m.put(x[0], v); }
        for (String n : NOTES) if (sp.contains(n)) m.put("-" + n, sp.getString(n, ""));
        return LookHistory.text(m);
    }

    /** the person's own home under the ready look that is on, as a look of its own; null: there is none */
    private static String own(Prefs p, String now) {
        String before = p.store().getString("presetBefore", null);
        if (before == null || "tv".equals(p.preset())) return null;
        Map<String, String> m = LookHistory.values(now), out = new LinkedHashMap<>();
        for (String line : before.split("\n")) { int eq = line.indexOf('='); if (eq > 0) m.put(line.substring(0, eq), line.substring(eq + 1)); }
        m.put("preset", "tv");
        m.remove("presetCombo");
        if (OneLook.KEY.equals(LookHistory.values(now).get("layout")) && m.containsKey(OneLook.LINE) && !m.get(OneLook.LINE).isEmpty()) {   // R-1561: the cards were hidden for the look that is on, not in that home
            String were = m.get(OneLook.WERE);
            m.put("cardsPlace", were == null || were.isEmpty() ? Prefs.CARDS_PLACES[0] : were);
            for (String k : OneLook.KEYS) if (m.containsKey(k)) m.put(k, "");
        }
        String style = m.get("settingsStyleBefore");
        for (String n : NOTES) m.remove(n);
        if (style != null) m.put("-settingsStyle", style);   // the settings screen they had before the full design
        for (Map.Entry<String, String> e : m.entrySet()) out.put((QUIET.contains(e.getKey()) ? "-" : "") + e.getKey(), e.getValue());
        return LookHistory.text(out);
    }

    /**
     * the look put back as it was (under Prefs.LOOK_LOCK, the caller's), with two things as they are NOW: the person's own home under a ready look (it is the last one they made, not the one of that day), and
     * the screensaver's card, clock and night dimming where they chose another since.
     */
    private static void put(Prefs p, String look) {
        SharedPreferences sp = p.store();
        final Map<String, String> then = LookHistory.values(look);
        final String was = p.preset(), to = Arrays.asList(Prefs.PRESETS).contains(then.get("preset")) ? then.get("preset") : "tv";
        final boolean ownWas = "tv".equals(was) && p.presetCombo().isEmpty(), ownTo = "tv".equals(to) && !then.containsKey("presetCombo");
        final boolean never = ownWas ? !sp.contains("homePanel") : sp.getBoolean("homePanelNever", false);
        String under = ownWas || !sp.contains("presetBefore") ? p.presetNow() : sp.getString("presetBefore", "");   // the person's own home now
        String applied = then.containsKey("presetApplied") ? then.get("presetApplied") : "";
        Map<String, String> fields = new LinkedHashMap<>();
        for (String f : Prefs.PRESET_FIELDS) if (then.containsKey(f)) fields.put(f, then.get(f));
        for (String f : QUIET) {
            String now = line(under, f), old = ownTo || !then.containsKey("presetBefore") ? then.get(f) : line(then.get("presetBefore"), f);
            if (now == null || now.equals(old)) continue;
            fields.put(f, now);
            if (line(applied, f) != null) applied = set(applied, f, now);
        }
        if (fields.containsKey("cards")) fields.put("cards", CardFit.standIn(fields.get("cards"), Prefs.PANELS));
        for (Map.Entry<String, String> e : fields.entrySet()) p.setPresetField(e.getKey(), e.getValue());
        SharedPreferences.Editor e = sp.edit();
        for (String[] x : MORE) {
            String v = then.get(x[0]);
            if (v == null) v = "";
            if (v.equals(stored(sp, x))) continue;
            try {
                if (v.isEmpty()) e.remove(x[0]);
                else if ("b".equals(x[1])) e.putBoolean(x[0], Boolean.parseBoolean(v));
                else if ("i".equals(x[1])) e.putInt(x[0], Integer.parseInt(v));
                else e.putString(x[0], v);
            } catch (NumberFormatException bad) { /* a file somebody wrote by hand: this one value stays */ }
        }
        for (String n : new String[] {"homePanelHidden", "homePanelMine"}) if (then.containsKey(n)) e.putString(n, then.get(n)); else e.remove(n);
        if ("tv".equals(to)) e.remove("preset"); else e.putString("preset", to);
        if (then.containsKey("presetCombo")) e.putString("presetCombo", then.get("presetCombo")); else e.remove("presetCombo");
        if (ownTo) e.remove("presetBefore").remove("presetApplied");
        else e.putString("presetBefore", under).putString("presetApplied", applied).putBoolean("homePanelNever", never);
        e.putBoolean("couchOn", "couch".equals(to)).remove("couchBefore").remove("fitNote");
        // the settings screen is a part of a full design alone («رَحب»): where it brought its own, it is as it was then; anywhere else the person's own is not touched
        if (Prefs.fullDesign(was) || Prefs.fullDesign(to) || sp.contains("settingsStyleBefore") || then.containsKey("settingsStyleBefore")) for (String n : new String[] {"settingsStyle", "settingsStyleBefore"}) {
            if (then.containsKey(n)) e.putString(n, then.get(n)); else if ("settingsStyleBefore".equals(n)) e.remove(n);
        }
        e.apply();
        if (ownTo && never && p.homePanels().isEmpty()) sp.edit().remove("homePanel").apply();   // no card was ever chosen: as «تلفزيونك» leaves it (R-1014)
        GlassStyle.setTweaks(p.tweaks());
    }
    private static String line(String lines, String f) { for (String l : lines.split("\n")) if (l.startsWith(f + "=")) return l.substring(f.length() + 1); return null; }
    private static String set(String lines, String f, String v) {
        StringBuilder b = new StringBuilder();
        for (String l : lines.split("\n")) b.append(b.length() == 0 ? "" : "\n").append(l.startsWith(f + "=") ? f + "=" + v : l);
        return b.toString();
    }

    // ---------------------------------------------------------------- the list

    private static LookHistory list;   // under Prefs.LOOK_LOCK

    private static LookHistory list(Prefs p) {
        if (list != null) return list;
        SharedPreferences sp = p.store();
        LookHistory h = new LookHistory();
        h.now = one(sp.getString(KEPT + "now", null));
        int n = 0;
        try {
            String[] at = sp.getString(KEPT + "at", "0,0").split(",");
            h.touched = Long.parseLong(at[0]);
            n = Integer.parseInt(at[1]);
        } catch (RuntimeException e) { /* nothing kept that can be read */ }
        for (int i = 0; i < n && i <= LookHistory.MOST; i++) {
            String v = sp.getString(KEPT + i, "");
            int nl = v.indexOf('\n');
            try { if (nl > 0) h.before.add(new LookHistory.Was(one(v.substring(nl + 1)), Long.parseLong(v.substring(0, nl)))); } catch (NumberFormatException e) { }
        }
        return list = h;
    }
    /** R-1561: a look kept while «tvOS» was one of its own, in today's words and order; any other as it is */
    private static String one(String look) {
        if (look == null || !look.contains("=" + OneLook.OLD)) return look;
        Map<String, String> v = LookHistory.values(look), out = new LinkedHashMap<>();
        OneLook.move(v, "layout", "preset");   // R-1766: also one with the old look only under it
        List<String> order = new ArrayList<>(Arrays.asList("preset", "presetCombo"));
        order.addAll(Arrays.asList(Prefs.PRESET_FIELDS));
        for (String[] x : MORE) order.add(x[0]);
        order.addAll(Arrays.asList(NOTES));
        List<String> quiet = new ArrayList<>(QUIET);
        quiet.addAll(Arrays.asList(NOTES));
        for (String k : order) if (v.containsKey(k)) out.put((quiet.contains(k) ? "-" : "") + k, v.get(k));
        return LookHistory.text(out);
    }
    private static void save(Prefs p, LookHistory h) {
        SharedPreferences.Editor e = p.store().edit().putString(KEPT + "now", h.now).putString(KEPT + "at", h.touched + "," + h.before.size());
        for (int i = 0; i <= LookHistory.MOST; i++) {
            if (i < h.before.size()) e.putString(KEPT + i, h.before.get(i).left + "\n" + h.before.get(i).look); else e.remove(KEPT + i);
        }
        e.apply();
    }
    /** another file of settings was put in place of this one (a backup, the first start's copy): what was read before is not it */
    static void forget() { synchronized (Prefs.LOOK_LOCK) { list = null; } }

    /** the look as it stands, taken into the list: the one place that keeps */
    static void note(Prefs p, long at) {
        synchronized (Prefs.LOOK_LOCK) {
            LookHistory h = list(p);
            String now = read(p);
            boolean first = h.now == null, moved = h.note(now, at);
            if (first) h.first(own(p, now));
            if (moved) save(p, h);
        }
    }
    /** the earlier looks for the page, the last first */
    static List<LookHistory.Was> shown(Prefs p, long at) {
        note(p, at);
        synchronized (Prefs.LOOK_LOCK) { return list(p).shown(at); }
    }
    /** what the page shows as «شكلك الحين» */
    static String now(Prefs p) { synchronized (Prefs.LOOK_LOCK) { return read(p); } }

    /** OK on an earlier look: it is put back, and the one that is on takes its place in the list */
    static void back(Prefs p, String look, long at) {
        synchronized (Prefs.LOOK_LOCK) {
            LookHistory h = list(p);
            h.note(read(p), at);
            LookHistory.Was was = null;
            for (LookHistory.Was w : h.before) if (LookHistory.same(w.look, look)) was = w;
            if (was == null) return;
            p.rememberLook();
            p.keepMine("");
            h.now = read(p);   // with what the person's own home got from it
            put(p, was.look);
            h.swap(was, at);
            h.now = read(p);
            save(p, h);
        }
        p.lookChanged();
    }

    // ---------------------------------------------------------------- the one listener

    private static SharedPreferences.OnSharedPreferenceChangeListener ear;   // the settings hold it weakly
    private static Handler ui;

    /** once in the process (SaverApp): from now on every change of the look is kept, and one from before this start is found */
    static void start(Context c) {
        final Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        ui = new Handler(Looper.getMainLooper());
        final Runnable soon = () -> run(app);
        ear = (sp, k) -> {
            if (k == null) forget();
            if (k != null && !WATCH.contains(k)) return;
            ui.removeCallbacks(soon);
            ui.postDelayed(soon, SETTLE);
        };
        app.getSharedPreferences("settings", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(ear);
        ui.postDelayed(soon, 5 * SETTLE);   // after the first screen has drawn
    }
    private static void run(final Context app) {
        Thread t = new Thread(() -> {
            try { Prefs p = new Prefs(app); note(p, System.currentTimeMillis()); pictures(app, p); } catch (RuntimeException e) { android.util.Log.w("UrTVLooks", "not kept: " + e.getClass().getSimpleName()); }
        }, "looks-kept");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static int open;   // UI thread: the settings of another style open before this one is gone
    static void opened(Context c) {
        if (open++ == 0) synchronized (Prefs.LOOK_LOCK) { list(new Prefs(c)).opened(); }
        if (ui != null) run(c.getApplicationContext());   // the home was in front a moment ago: its picture is of the look they may change now
    }
    static void closed(Context c) {
        if (open == 0 || --open > 0) return;
        Prefs p = new Prefs(c);
        long at = System.currentTimeMillis();
        note(p, at);
        synchronized (Prefs.LOOK_LOCK) { LookHistory h = list(p); if (h.closed(at)) save(p, h); }
    }

    // ---------------------------------------------------------------- the pictures

    /** the name of a look's picture; the home is told it with the look (ConfigProvider «look_id») and says it with its own picture */
    static String id(String look) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-1").digest(LookHistory.key(look).getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(Character.forDigit(d[i] >> 4 & 15, 16)).append(Character.forDigit(d[i] & 15, 16));
            return b.toString();
        } catch (java.security.GeneralSecurityException | java.io.UnsupportedEncodingException e) { return ""; }
    }
    private static File dir(Context c) { return new File(c.getFilesDir(), "looks"); }
    static File picture(Context c, String look) { return new File(dir(c), id(look) + ".webp"); }

    /** off the UI thread: the home's own last picture is kept when it is of a look in the list (or of this one), and the pictures of looks that are gone go */
    static synchronized void pictures(Context c, Prefs p) {
        Set<String> want = new HashSet<>();
        synchronized (Prefs.LOOK_LOCK) {
            LookHistory h = list(p);
            want.add(id(h.now));
            for (LookHistory.Was w : h.before) want.add(id(w.look));
        }
        long stamp = 0, wiped = 0;
        String id = "";
        try (android.database.Cursor q = c.getContentResolver().query(TvosHub.HOME, null, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getColumnIndex("look_id") >= 0) {   // an older home says neither
                stamp = q.getLong(0);
                id = q.getString(q.getColumnIndex("look_id"));
                wiped = q.getLong(q.getColumnIndex("wiped"));
            }
        } catch (RuntimeException e) { /* no home of ours, or it does not answer */ }
        File[] had = dir(c).listFiles();
        if (had != null) for (File f : had) if (!f.getName().endsWith(".webp") || !want.contains(f.getName().replace(".webp", "")) || f.lastModified() <= wiped) f.delete();   // «wiped»: the home let its picture go because something private was hidden (the wallet)
        if (stamp <= 0 || id == null || !want.contains(id)) return;
        File to = new File(dir(c), id + ".webp");
        if (to.isFile() && to.lastModified() >= stamp) return;
        Bitmap b = TvosHub.homePicture(c, 0);
        if (b == null) return;
        byte[] small = small(b);
        if (small == null) return;
        dir(c).mkdirs();
        File tmp = new File(dir(c), id + ".tmp");
        try {
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(small); }
            if (tmp.renameTo(to)) to.setLastModified(stamp);
        } catch (java.io.IOException | RuntimeException e) { tmp.delete(); }
    }
    @SuppressWarnings("deprecation")
    private static byte[] small(Bitmap b) {
        try {
            for (int w : new int[] {960, 640}) {
                if (b.getWidth() > w) { Bitmap s = Bitmap.createScaledBitmap(b, w, Math.max(1, b.getHeight() * w / b.getWidth()), true); if (s != b) b.recycle(); b = s; }
                for (int q = 70; q >= 30; q -= 10) {
                    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                    b.compress(Bitmap.CompressFormat.WEBP, q, o);
                    if (o.size() > 0 && o.size() <= MAX) return o.toByteArray();
                }
            }
        } catch (RuntimeException | OutOfMemoryError e) { /* no picture: the ready look's own stands there */ }
        finally { b.recycle(); }
        return null;
    }
    /** off the UI thread: the look's own picture; null: none (yet) */
    static Bitmap load(Context c, String look) {
        File f = picture(c, look);
        if (!f.isFile()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try { return BitmapFactory.decodeFile(f.getPath(), o); } catch (RuntimeException | OutOfMemoryError e) { return null; }
    }

    // ---------------------------------------------------------------- the words

    /** the key of the look's or the mix's name, for its ready picture and photo */
    static String preset(String look) { String v = LookHistory.values(look).get("preset"); return Arrays.asList(Prefs.PRESETS).contains(v) ? v : "tv"; }

    /** the cards each ready look's picture shows (assets/presets), in the order of Prefs.PRESETS */
    private static final String[] PICTURED = {"nextprayer,nextmatch", Prefs.COUCH_CARDS, "livenow,nextmatches,minitable", Prefs.ISLAM_CARDS, "nextprayer", "none"};
    /** the photo's piece that lies over the cards of presets/tv.jpg, and where */
    static final String NO_CARDS = "presets/tv-none.jpg";
    static final int[] NO_CARDS_AT = {56, 88};
    /** the picture that stands for a look of theirs with no picture of its own (R-1392): the ready look's only while it shows the very cards of the look; a home with no cards has one without;
     *  for any other the look's photo alone, never cards that are not theirs beside a line that says so */
    static String standIn(String look) {
        String key = preset(look), cards = cards(look);
        if (cards.equals(PICTURED[Arrays.asList(Prefs.PRESETS).indexOf(key)])) return "presets/" + key + ".jpg";
        return "tv".equals(key) && "none".equals(cards) ? NO_CARDS : "presets/bg-" + key + ".jpg";
    }

    /** the cards the look shows; none where they are hidden in «رَحب» */
    private static String cards(String look) {
        Map<String, String> v = LookHistory.values(look);
        String cards = v.get("cards");
        return cards == null || cards.isEmpty() || OneLook.KEY.equals(v.get("layout")) && "none".equals(v.get("cardsPlace")) ? "none" : cards;
    }

    private static final String[][] SHORT = {{"shows", "المسلسلات"}, {"prayers", "الصلوات"}, {"prayerrow", "الصلوات"}, {"nextprayer", "الصلاة الجاية"}, {"forecast", "الطقس"}, {"hourly", "الطقس"}, {"matches", "المباريات"},
        {"nextmatch", "المباريات"}, {"matchday", "المباريات"}, {"nextmatches", "المباريات"}, {"yesterday", "المباريات"}, {"weekend", "المباريات"}, {"livenow", "المباشر"}, {"adhkar", "الأذكار"},
        {"national", "المنتخب"}, {"cuppath", "الكأس"}, {"wisdom", "الحكمة"}, {"verse", "آية اليوم"}, {"hadith", "الحديث"}};

    static String name(String look) {
        String mix = LookHistory.values(look).get("presetCombo");
        String[] c = mix == null ? null : Prefs.combo(mix);
        return Words.of(c != null ? c[1] : Prefs.presetName(preset(look)));
    }
    /** «كنبة، مع الأسهم والمباريات» */
    static String about(String look) {
        List<String> of = new ArrayList<>();
        of.add(name(look));
        for (String k : cards(look).split(",")) {
            if (k.isEmpty() || "none".equals(k)) continue;
            String n = Prefs.panelName(k);
            for (String[] s : SHORT) if (s[0].equals(k)) n = s[1];
            n = Words.of(n);
            if (!of.contains(n) && of.size() < 4) of.add(n);
        }
        Object[] w = of.toArray();
        return w.length == 1 ? S.t("%s، بدون بطاقات", w) : w.length == 2 ? S.t("%1$s، مع %2$s", w) : w.length == 3 ? S.t("%1$s، مع %2$s و%3$s", w) : S.t("%1$s، مع %2$s و%3$s و%4$s", w);
    }
}
