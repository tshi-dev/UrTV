package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 4.3.3 «الآفاق»: the scene home's backdrop (the owner's choice in «المظهر» ← «الواجهة»; the home as it was stays the default). Two slots,
 * each a photo, the big glass clock (SceneClock) and the scenery cut out of the photo over the clock, so the time sits behind the mountains, the
 * towers or the rocks. The scenes take turns (ScenePlan.stayMs) with a 1.6 s fade. The «آفاق السعودية» pack is in the app's assets; «آفاق عالمية»
 * is downloaded once when chosen (SceneDownload) and read from the app's files. The rules for weak TVs are ScenePlan's (docs/mockups/PERFORMANCE.md):
 * LOW keeps one photo at 1280, no cut-out, no fade, a scene every 5 minutes. Pictures are decoded off the UI thread; only the scene showing and the
 * next one are in memory, and stop() (the home behind another app) lets the timer go.
 */
final class SceneHome extends FrameLayout {
    private final Context app;
    private final int tier;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Handler packsRead = new Handler(Looper.getMainLooper());   // apart from ui: start() and stop() clear ui, and the scenes' list with it left the home black until «الآفاق» was chosen again
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Slot[] slots = new Slot[2];
    private int front = 0;
    private List<ScenePlan.Scene> all = new ArrayList<>(), scenes = new ArrayList<>();   // all: the packs' scenes; scenes: the ones taking turns now (ScenePlan.choose)
    private boolean byTime, night, byWeather, fog;
    private int index = -1, staySeconds = ScenePlan.STAY_S, gen = 0;
    private boolean on, running, cardsShown, appsRow, rtl = true, glass = true;   // appsRow: «كنبة»'s apps row under the clock (the couch layout)   // glass: «الساعة: زجاجية» (the clock and the cut-out); plain: the photo only
    private String packs = "";
    private CharSequence time = "";

    private final class Slot {
        final FrameLayout box = new FrameLayout(getContext());
        final ImageView photo = new ImageView(getContext()), mask = new ImageView(getContext());
        final SceneClock clock = new SceneClock(getContext());
        Bitmap photoBm, glassBm, maskBm;
        int[] frame;   // the part of the photo the screen shows (ScenePlan.frame)

        Slot() {
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            mask.setScaleType(ImageView.ScaleType.FIT_XY);
            box.addView(photo, new LayoutParams(-1, -1));
            box.addView(clock, new LayoutParams(-1, -1));
            box.addView(mask, new LayoutParams(0, 0));
            box.setAlpha(0f);
        }

        void release() {
            photo.setImageDrawable(null);
            mask.setImageDrawable(null);
            clock.setScene(null, null, false);
            photoBm = glassBm = maskBm = null;   // no recycle(): a frame may still be drawing them; the GC takes them
        }
    }

    SceneHome(Context c, int tier, Typeface digits) {
        super(c);
        app = c.getApplicationContext();
        this.tier = tier;
        for (int i = 0; i < 2; i++) {
            slots[i] = new Slot();
            slots[i].clock.setTypeface(digits);
            addView(slots[i].box, new LayoutParams(-1, -1));
        }
        setVisibility(GONE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    /** The settings, from the home's config read: the scene home on or off, the packs that are on, how long each scene stays, whether the cards are shown. */
    void set(boolean wanted, String packSetting, int seconds, boolean cards, boolean row, boolean rightToLeft, boolean glassClock) {
        boolean changed = wanted != on || !String.valueOf(packSetting).equals(packs) || seconds != staySeconds || cards != cardsShown || row != appsRow || rightToLeft != rtl || glassClock != glass;
        appsRow = row;
        glass = glassClock;
        on = wanted;
        packs = String.valueOf(packSetting);
        staySeconds = seconds;
        cardsShown = cards;
        rtl = rightToLeft;
        if (!changed) return;
        if (!on) { stop(); setVisibility(GONE); for (Slot s : slots) s.release(); all = new ArrayList<>(); scenes = all; return; }
        setVisibility(VISIBLE);
        waiting = true;
        final int g = ++gen;
        io.execute(() -> {
            final List<ScenePlan.Scene> all = load(app, packs);
            packsRead.post(() -> { if (g != gen) return; this.all = all; scenes = ScenePlan.choose(all, byTime, night, byWeather, fog); index = -1; if (running) show(); });
        });
        for (String p : ScenePlan.packs(packs))   // the files not in the app, once; when they arrive the scenes are read again
            SceneDownload.fetchIfNeeded(app, p, () -> packsRead.post(() -> { if (on) { String keep = packs; packs = ""; set(true, keep, staySeconds, cardsShown, appsRow, rtl, glass); } }));
    }

    boolean on() { return on; }

    /**
     * 4.4 beta 4 (a TV showed a black home with «الآفاق» on): when no scene can be drawn (every one of them failed to decode in a row, or the only one did),
     * the home is told (blank) to show its wall photos again; the first scene that draws tells it (drawn) to hand the backdrop back. Both on the UI thread.
     */
    interface Backdrop { void blank(); void drawn(); /** R-1127: another scene is on the screen now */ void turned(); }
    private Backdrop backdrop;
    private int failRun;
    private boolean blankSaid;
    private String drawn = "";   // the scene on the screen (pack/id)
    private boolean waiting;   // another set of scenes was asked and none of it is drawn yet
    /** for HomeSnapshot: the scene on the screen and the mood it was chosen by */
    String word() { return blankSaid ? "blank" : drawn + "|" + (byTime ? night ? "night" : "day" : "") + "|" + (byWeather && fog ? "fog" : ""); }
    /** the scene asked last is drawn and its fade is over (or none draws: the wall photos stand in) */
    boolean settled() { return blankSaid || !waiting && slots[front].photoBm != null && slots[front].box.getAlpha() >= 1f; }
    void backdrop(Backdrop b) { backdrop = b; }

    /** The scene home turned off: the timer, the pictures and the decoding thread go (MainActivity then drops the whole layer). */
    /** the picture another look left on the screen: it stands here, with no clock, until the first scene takes its place (the same slot) */
    void stand(Bitmap last) { Slot s = slots[front]; s.photo.setImageBitmap(last); s.box.setAlpha(1f); }

    /** the scene on the screen (null: none yet); shutdown() lets go of it without recycling it */
    Bitmap picture() { return slots[front].photoBm; }

    /** the part of picture() that fills the screen, x, y, w of 1920 x 1080 */
    int[] frame() { return slots[front].frame; }

    /** R-1127 for the other screens' glass, as CouchStage does it: a file is written once, when the home goes behind, never at each scene (they turn every 10 seconds at the least) */
    void keepForSettings() {
        final Bitmap b = picture();
        if (!on || blankSaid || b == null || drawn.isEmpty()) return;
        final String key = "scene:" + drawn;
        io.execute(() -> GlassSource.update(app, b, key));
    }

    void shutdown() {
        on = false;
        gen++;
        stop();
        for (Slot sl : slots) sl.release();
        all = new ArrayList<>();
        scenes = all;
        io.shutdownNow();
    }

    /**
     * «الأفق يتبع الوقت» and «الأفق يتبع الطقس», with the time of day (night: Maghrib to Fajr) and the city's weather (fog): when the scenes to show
     * change (Maghrib came, the fog lifted), the new set starts at once; else the turns go on as they were.
     */
    void mood(boolean followTime, boolean isNight, boolean followWeather, boolean isFog) {
        byTime = followTime; night = isNight; byWeather = followWeather; fog = isFog;
        if (!on || all.isEmpty()) return;
        List<ScenePlan.Scene> now = ScenePlan.choose(all, byTime, night, byWeather, fog);
        if (now.equals(scenes)) return;
        scenes = now;
        waiting = true;
        index = -1;
        if (running) { ui.removeCallbacksAndMessages(null); show(); }
    }

    /** the time as the home's clock shows it */
    /** the clock of the scene on the screen (LayoutProbe.clockContrast) */
    SceneClock clockNow() { return slots[front] == null ? null : slots[front].clock; }

    /** LAYOUT.md: the home's light: the digits dark glass on its pale veil (SceneClock.setLight) */
    void light(boolean l) { for (Slot s : slots) if (s != null) s.clock.setLight(l); }

    void setTime(CharSequence t) {
        time = t == null ? "" : t;
        for (Slot s : slots) s.clock.setTime(time);
    }

    /** the home is in front: the scenes take turns (called on every return and every minute: a running timer is left as it is) */
    void start() {
        if (running) return;
        running = true;
        if (on && index < 0 && !scenes.isEmpty()) show(); else schedule();
    }

    void stop() { running = false; ui.removeCallbacksAndMessages(null); }

    /** the system asks for memory (Ram.trimNow): the slot not showing lets its pictures go; not while the new scene still fades in over it (the fade's end does it) */
    void trim() { if (slots[front].box.getAlpha() >= 1f) slots[1 - front].release(); }

    private void schedule() {
        ui.removeCallbacksAndMessages(null);
        if (!running || !on || scenes.size() < 2) return;
        ui.postDelayed(this::show, ScenePlan.stayMs(tier, staySeconds));
    }

    /** the next scene: decoded off the UI thread into the slot behind, then faded in over the one showing */
    private void show() {
        if (!on || scenes.isEmpty()) return;
        final int at = ScenePlan.next(index, scenes.size());
        final ScenePlan.Scene sc = scenes.get(at);
        Log.i("SceneHome", "scene " + (at + 1) + " of " + scenes.size() + ": " + sc.pack + "/" + sc.id + ", the next in " + (scenes.size() < 2 ? "never (one scene)" : ScenePlan.stayMs(tier, staySeconds) / 1000 + " s")
            + ", setting " + staySeconds + " s, tier " + (tier == ScenePlan.LOW ? "LOW (every 5 minutes, no fade, whatever the setting)" : tier == ScenePlan.MID ? "MID" : "NORMAL"));
        final int w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        final int h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        final int g = gen;
        final Slot back = index < 0 ? slots[front] : slots[1 - front];
        io.execute(() -> {
            final Bitmap photo = decode(sc, ".jpg", ScenePlan.decodeWidth(tier, w), tier != ScenePlan.NORMAL);
            final boolean withClock = this.glass;   // «الساعة: عادية»: no glass copy, no cut-out (the header's clock shows)
            final Bitmap glass = withClock ? decode(sc, "-glass.jpg", 960, true) : null;
            final Bitmap cut = withClock && sc.mask != null && ScenePlan.mask(tier) ? decode(sc, "-fg.webp", 1920, false) : null;
            // the cut-out only on its own pixels (never off them), in a layout its gate lists, the digits legible there (or the owner approved it)
            final boolean draw = cut != null && alignedTo(photo, cut, sc.mask) && drawsOf(cut, sc);
            if (!draw && cut != null) cut.recycle();   // the clock in front
            final Bitmap mask = draw ? cut : null;
            final float zoom = 1f;   // the scene's frame is its zoom (the masks gate chose it); the clock never moves
            ui.post(() -> {
                if (g != gen || !on) return;
                if (photo == null || (withClock && glass == null)) {   // a missing file: the next one, never a blank home
                    failRun++;
                    Log.w("SceneHome", "scene " + sc.pack + "/" + sc.id + " could not be decoded (photo " + (photo != null) + ", glass " + (glass != null) + ", tier " + tier + "): " + failRun + " in a row");
                    if (failRun >= Math.max(1, scenes.size()) && !blankSaid && backdrop != null) { blankSaid = true; if (slots[front].photoBm == null) slots[front].photo.setImageDrawable(null); backdrop.blank(); }   // none of them draws: the wall photos
                    index = at;
                    schedule();
                    return;
                }
                failRun = 0;
                if (blankSaid && backdrop != null) { blankSaid = false; backdrop.drawn(); }
                back.photoBm = photo; back.glassBm = glass; back.maskBm = mask; back.frame = sc.frame;
                back.photo.setImageBitmap(photo);
                back.clock.setScene(glass, withClock ? ScenePlan.clockBox(sc, w, h, cardsShown, rtl) : null, sc.dark);
                back.clock.setTime(time);
                if (mask != null) {
                    float k = h / 1080f;
                    LayoutParams lp = new LayoutParams(Math.round(sc.mask[2] * k), Math.round(sc.mask[3] * k));
                    lp.leftMargin = Math.round(sc.mask[0] * k);
                    lp.topMargin = Math.round(sc.mask[1] * k);
                    back.mask.setLayoutParams(lp);
                    back.mask.setImageBitmap(mask);
                    back.mask.setVisibility(VISIBLE);
                } else back.mask.setVisibility(GONE);
                // the scene's framing (its frame), the same for the photo, its cut-out and the glass; the clock stays in its one place
                float[] f = ScenePlan.frame(sc.frame, w, h, zoom);
                for (View v : new View[] {back.photo, back.mask}) {
                    LayoutParams lpv = (LayoutParams) v.getLayoutParams();
                    float l = v == back.mask && lpv != null ? lpv.leftMargin : 0, t = v == back.mask && lpv != null ? lpv.topMargin : 0;
                    v.setPivotX(0);
                    v.setPivotY(0);
                    v.setScaleX(f[0]);
                    v.setScaleY(f[0]);
                    v.setTranslationX(f[1] + l * (f[0] - 1));
                    v.setTranslationY(f[2] + t * (f[0] - 1));
                }
                back.clock.setFrame(sc.frame, zoom);
                final Slot was = slots[front];
                boolean first = index < 0;
                index = at;
                front = back == slots[0] ? 0 : 1;
                drawn = sc.pack + "/" + sc.id;
                waiting = false;
                if (backdrop != null) backdrop.turned();
                back.box.bringToFront();
                if (first || was == back) back.box.setAlpha(1f);
                else if (!ScenePlan.fade(tier)) {
                    back.box.setAlpha(0f);   // R-1139: no fade on this TV: the scene before stands with its clock until the new clock's digits are ready, never a photo without its clock
                    back.clock.whenReady(() -> { if (back == slots[front]) { back.box.setAlpha(1f); was.box.setAlpha(0f); was.release(); } });
                } else {
                    back.box.setAlpha(0f);
                    back.box.animate().alpha(1f).setDuration(ScenePlan.FADE_MS).withEndAction(() -> { if (was != slots[front]) { was.box.setAlpha(0f); was.release(); } }).start();
                }
                schedule();
            });
        });
    }

    /**
     * this scene's cut-out here (ScenePlan.draws): its gate lists the layout (clean, couch; never with the cards beside the clock), and its scenery as
     * the scene's frame shows it leaves the clock's fixed place legible (unless the owner approved it); true when it cannot be read (the gate's word)
     */
    private boolean drawsOf(Bitmap mask, ScenePlan.Scene sc) {
        String layout = ScenePlan.layout(cardsShown, appsRow);
        try {
            int[] box = ScenePlan.clockBox(sc, 1920, 1080, cardsShown, rtl);
            return ScenePlan.draws(sc.depth, layout, sc.is(ScenePlan.OWNER_OK), ScenePlan.framed(skylineOf(mask, sc.mask, 96, false, 48), sc.frame),
                    ScenePlan.framed(skylineOf(mask, sc.mask, 384, true, 192), sc.frame), box, 1920, 1080);
        } catch (RuntimeException | OutOfMemoryError e) {
            return layout != null;
        }
    }

    /** the cut-out against the photo under it, both made small (ScenePlan.aligned); false when either cannot be read */
    static boolean alignedTo(Bitmap photo, Bitmap cut, int[] place) {
        if (photo == null) return false;
        try {
            int pw = 480, ph = 270, cw = Math.max(1, place[2] / 4), ch = Math.max(1, place[3] / 4);
            Bitmap p = Bitmap.createScaledBitmap(photo, pw, ph, true), c = Bitmap.createScaledBitmap(cut, cw, ch, true);
            int[] pp = new int[pw * ph], cp = new int[cw * ch];
            p.getPixels(pp, 0, pw, 0, 0, pw, ph);
            c.getPixels(cp, 0, cw, 0, 0, cw, ch);
            if (p != photo) p.recycle();
            if (c != cut) c.recycle();
            return ScenePlan.aligned(pp, pw, ph, cp, cw, ch, place);
        } catch (RuntimeException | OutOfMemoryError e) {
            return false;
        }
    }

    /** a cut-out's skyline in n columns, read from it made sw wide (smooth: averaged, so a spike a few px wide does not count) */
    static int[] skylineOf(Bitmap mask, int[] place, int sw, boolean smooth, int n) {
        int sh = Math.max(1, Math.round((float) sw * mask.getHeight() / mask.getWidth()));
        Bitmap small = Bitmap.createScaledBitmap(mask, sw, sh, smooth);
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);
        if (small != mask) small.recycle();
        return ScenePlan.skyline(px, sw, sh, place, n);
    }

    /**
     * The packs' scenes, in order: the Saudi pack's scene in the app (Riyadh) and its ten others when they were downloaded; the Couch TV pack when it
     * was. Nothing downloaded yet: the scene in the app.
     */
    static List<ScenePlan.Scene> load(Context app, String setting) {
        List<ScenePlan.Scene> all = new ArrayList<>();
        for (String p : ScenePlan.packs(setting)) {
            if (ScenePlan.SAUDI.equals(p)) all.addAll(ScenePlan.parse(p, readAsset(app, "scenes/saudi/scenes.tsv")));
            if (SceneDownload.have(app, p)) all.addAll(ScenePlan.parse(p, readFile(new File(SceneDownload.dir(app, p), "scenes.tsv"))));
        }
        if (all.isEmpty()) all.addAll(ScenePlan.parse(ScenePlan.SAUDI, readAsset(app, "scenes/saudi/scenes.tsv")));
        return all;
    }

    /** a scene's file: in the app's assets (the Saudi pack's own scene) or in the downloaded pack's folder */
    private InputStream open(String pack, String name) throws java.io.IOException {
        File f = new File(SceneDownload.dir(app, pack), name);
        if (f.isFile()) return new FileInputStream(f);
        return app.getAssets().open("scenes/" + pack + "/" + name);
    }

    private static String readAsset(Context app, String path) {
        try (InputStream in = app.getAssets().open(path)) { return text(in); } catch (Exception e) { return null; }
    }

    private static String readFile(File f) {
        try (InputStream in = new FileInputStream(f)) { return text(in); } catch (Exception e) { return null; }
    }

    private static String text(InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }

    /** a scene's file at no more than {@code width} px wide; RGB_565 for a picture with no transparency on a weak TV (half the memory) */
    private Bitmap decode(ScenePlan.Scene s, String suffix, int width, boolean cheap) {
        try (InputStream in = open(s.pack, s.id + suffix)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            if (cheap && !suffix.endsWith(".webp")) o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null || b.getWidth() <= width) return b;
            Bitmap scaled = Bitmap.createScaledBitmap(b, width, Math.round(b.getHeight() * (width / (float) b.getWidth())), true);
            if (scaled != b) b.recycle();   // never drawn: safe to let go at once
            return scaled;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }
}
