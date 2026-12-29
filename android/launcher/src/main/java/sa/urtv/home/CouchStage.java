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
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 4.4 «كنبة» (docs/design/LAYOUT.md §10): the look's backdrop and its clock. A scene is a photo with its finished clock (CouchClock: the mountain already in front
 * of the digits), made whole off the UI thread and shown at once; the scenes fade as one picture over the other (CouchShow has the rules). Over the person's
 * own photos the same clock stands in front of them. From the scenes to the photos and back it is the same rule: the picture that is there stays, its minute
 * going on, until the new one is whole; only then is it let go, its photo and its clock (one clock is made each minute, never two). The other looks keep
 * their own scene layer and clocks as they were.
 */
final class CouchStage extends FrameLayout implements CouchShow.Hands {
    /** the home around it: the glass of the picture showing; its own photos asked for (true) or no longer under anything (false): only then may they go; the digits moved */
    interface Home { void glass(CouchGlass.Baked b, long fadeMs); void photos(boolean wanted); void moved(); }

    /** a look with no big digits on its pictures («tvOS») bakes its own glass, off the UI thread; null: «كنبة» */
    interface Baker { CouchGlass.Baked bake(Bitmap photo); }

    /** a picture, whole: the photo (null: the home's own photo is under the clock) and its finished clock */
    private static final class Picture implements CouchShow.Shot {
        ScenePlan.Scene scene;
        Bitmap photo, glass;
        CouchDepth depth;
        CouchClock.Cut cut;
        boolean pale, night;
        CouchGlass.Baked baked;
        CouchClock.Art art;
        String time = "";
        @Override public String time() { return time; }
        Picture at(String t, CouchClock.Art a) {
            Picture p = new Picture();
            p.scene = scene; p.photo = photo; p.glass = glass; p.depth = depth; p.cut = cut; p.pale = pale; p.night = night; p.baked = baked;
            p.time = t; p.art = a;
            return p;
        }
    }

    private final class Slot extends FrameLayout {
        final ImageView photo = new ImageView(getContext());
        final CouchClock.Face clock = new CouchClock.Face(getContext());
        Slot() {
            super(CouchStage.this.getContext());
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(photo, new LayoutParams(-1, -1));
            addView(clock, new LayoutParams(-1, -1));
            setVisibility(INVISIBLE);
        }
        void clear() { photo.setImageDrawable(null); clock.clear(); setVisibility(INVISIBLE); setAlpha(1f); }
    }

    private final Context app;
    private final int tier, w, h;
    private final Typeface face;
    private final Home home;
    private final Baker bare;
    private final Handler ui = new Handler(Looper.getMainLooper()), timer = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Slot[] slots = new Slot[2];
    private final CouchShow show;
    private volatile Map<String, CouchDepth> table = new HashMap<>();
    private int front, packGen;
    private List<ScenePlan.Scene> all = new ArrayList<>();
    private String packs;
    private boolean byTime, night, byWeather, fog, scenesOn, blank, leaving, over;   // blank: the scenes are on and not one of them opens; leaving: the scene fades out over the home's photo
    // over the home's own photos
    private final CouchClock.Face wallClock;
    private Picture wall;
    private int wallGen;
    private String time = "";

    /** px of 1920 the digits stand from the middle (CouchPlan.aside), for as long as this view is there */
    private final int aside;
    /** R-1561: the clock in its letters' own shape (RoomPlan.natural), for as long as this view is there */
    private final boolean natural;

    CouchStage(Context c, int tier, Typeface face, Home home, int aside, boolean natural) { this(c, tier, face, home, null, aside, natural); }
    CouchStage(Context c, int tier, Typeface face, Home home, Baker bare) { this(c, tier, face, home, bare, 0, false); }

    private CouchStage(Context c, int tier, Typeface face, Home home, Baker bare, int aside, boolean natural) {
        super(c);
        this.aside = aside;
        this.natural = natural;
        this.bare = bare;
        app = c.getApplicationContext();
        this.tier = tier;
        this.face = face;
        this.home = home;
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        w = dm.widthPixels;
        h = dm.heightPixels;
        for (int i = 0; i < 2; i++) addView(slots[i] = new Slot(), new LayoutParams(-1, -1));
        wallClock = new CouchClock.Face(c);
        addView(wallClock, new LayoutParams(-1, -1));
        wallClock.setVisibility(GONE);
        show = new CouchShow(this, tier);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    // ---------------------------------------------------------------- what the home says

    /** the scenes on (their packs, how long each stays), or off: the clock over the home's own photos */
    void set(boolean scenes, final String packSetting, int seconds) {
        show.stay(seconds);
        if (!scenes) {
            if (scenesOn) { show.stop(); show.scenes(new ArrayList<>()); packs = null; packGen++; }   // the scene that shows stays, whole, until the photo and its clock are ready (wall)
            scenesOn = blank = false;
            return;
        }
        scenesOn = true;
        if (String.valueOf(packSetting).equals(packs)) return;
        packs = String.valueOf(packSetting);
        read();
        for (String p : ScenePlan.packs(packs)) SceneDownload.fetchIfNeeded(app, p, () -> ui.post(() -> { if (scenesOn && !over) read(); }));   // the files not in the app, once; then the scenes are read again
    }

    private boolean reading;   // the packs are being read: what is on the screen is not yet what was asked

    /** for HomeSnapshot: what is on the screen, and the mood the scene was chosen by */
    String word() {
        Picture p = shownPicture();
        return (p == null ? "" : p.scene == null ? "photo" : p.scene.pack + "/" + p.scene.id) + "|" + (byTime ? night ? "night" : "day" : "") + "|" + (byWeather && fog ? "fog" : "");
    }

    /** R-777: ▼ to the rows of apps: the clock leaves softly, and it is back with ▲ (every one of them: a scene that comes meanwhile brings none). It fades where it
     *  stands: a mountain in front of it is cut out of its picture. At once when {@code ms} is 0. */
    void away(boolean on, long ms) {
        if (on == away) return;
        away = on;
        for (View c : new View[] {slots[0].clock, slots[1].clock, wallClock}) {
            c.animate().cancel();
            if (ms <= 0 || !c.isShown()) c.setAlpha(on ? 0f : 1f);
            else c.animate().alpha(on ? 0f : 1f).setDuration(ms).setInterpolator(Motion.ease()).start();
        }
    }
    private boolean away;

    /** the picture asked last is on the screen, whole, alone, with its clock, and says the minute of now */
    boolean settled() {
        if (over || leaving || away || wallClock.getAlpha() < 1f || slots[front].clock.getAlpha() < 1f || covers() == wantsPhoto()) return false;
        if (covers()) return !reading && wall == null && slots[front].getAlpha() >= 1f && slots[1 - front].getVisibility() != VISIBLE && show.settled();
        return wall != null && wall.time.equals(time);
    }

    private void read() {
        reading = true;
        final int g = ++packGen;
        final String want = packs;
        io.execute(() -> {
            table = CouchDepth.parse(asset(app, "scenes/couch-clock.tsv"));
            final List<ScenePlan.Scene> found = SceneHome.load(app, want);
            ui.post(() -> { if (g == packGen && scenesOn && !over) { reading = false; all = found; turns(); } });
        });
    }

    /** «الأفق يتبع الوقت» and «الأفق يتبع الطقس» (ScenePlan.choose) */
    void mood(boolean followTime, boolean isNight, boolean followWeather, boolean isFog) {
        byTime = followTime; night = isNight; byWeather = followWeather; fog = isFog;
        if (scenesOn && !all.isEmpty()) turns();
    }

    private void turns() { show.scenes(ScenePlan.choose(all, byTime, night, byWeather, fog)); }

    private Bitmap early;   // a photo that came before the first minute was said: its clock is made then

    void setTime(CharSequence t) {
        time = t == null ? "" : t.toString();
        if (early != null && !time.isEmpty()) { Bitmap b = early; early = null; wall(b); }
        plain();
        show.time(time);   // (a scene let go has no clock to make: CouchShow.forget)
        if (wall != null && !time.equals(wall.time)) wallAgain();
    }

    void start() { if (scenesOn && !over) show.start(); }

    void stop() { show.stop(); }

    /** the system asks for memory: the slot that is not showing lets its picture go; the one on the screen never */
    void trim() { Slot s = slots[1 - front]; if (s.getVisibility() != VISIBLE) s.clear(); }

    void shutdown() {
        over = true;
        packGen++;
        wallGen++;
        show.end();
        ui.removeCallbacksAndMessages(null);
        timer.removeCallbacksAndMessages(null);
        for (Slot s : slots) { s.animate().cancel(); s.clear(); }
        wall = null;
        early = null;
        wallClock.clear();
        io.shutdownNow();
    }

    /** a scene is on the screen (over the home's own photos, which may be changed under it at once) */
    boolean covers() { return slots[front].getVisibility() == VISIBLE; }

    /** the home's own photos are what is wanted now: the scenes are off, or none of them opens */
    private boolean wantsPhoto() { return !scenesOn || blank; }

    private boolean softWords;
    private Runnable atOnce;
    /** 4.4 «صور ليلية»: the photos from now on have their clock and words in the soft white; the picture that is there keeps its own until the next is whole */
    void night(boolean on) { softWords = on; }
    /** the next photo takes a scene's place with no fade and {@code then} is run (the home came back at night: nothing bright shows before it) */
    void atOnce(Runnable then) { atOnce = then; }

    /** one of the home's own photos with its glass and its clock, for a screen of w x h. Off the UI thread */
    private static Picture photo(Context app, Baker bare, Bitmap photo, String t, boolean dark, Typeface face, int w, int h, int aside, boolean natural) {
        Picture p = new Picture();
        p.night = dark;
        p.depth = natural ? CouchDepth.FRONT.natural() : CouchDepth.FRONT;
        if (bare == null) try {
            Bitmap small = Bitmap.createScaledBitmap(photo, GlassStyle.W, GlassStyle.H, true);
            int[] px = new int[GlassStyle.W * GlassStyle.H];
            small.getPixels(px, 0, GlassStyle.W, 0, 0, GlassStyle.W, GlassStyle.H);
            p.pale = !dark && PhotoGlassPlan.pale(px, GlassStyle.W, GlassStyle.H, (natural ? RoomPlan.of("clock=natural") : RoomPlan.WAS).clockBox(1920, 1080, aside), 1920, 1080);
            p.glass = Bitmap.createBitmap(GlassStyle.blur(px, GlassStyle.W, GlassStyle.H), GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888);
        } catch (RuntimeException | OutOfMemoryError e) { /* the plain light digits */ }
        p.baked = bare != null ? bare.bake(photo) : CouchGlass.bake(photo, p.glass, p.pale, p.depth.top, Ram.low(app), -1, dark, aside, natural);
        p.baked.night = dark;
        p.time = t;
        p.art = bare != null ? CouchClock.Art.NONE : art(p, t, face, w, h, aside, natural);
        return p;
    }

    /** a picture of this look, small, for the pages that show the home before it is chosen (HomeMini): the photo, its shade, glass and clock */
    static final class Still {
        final Bitmap photo;
        final CouchGlass.Baked baked;
        final CouchClock.Art art;
        Still(Bitmap photo, Picture p) { this.photo = photo; baked = p.baked; art = p.art; }
    }

    /** the first of the scenes that opens, or {@code own} (the home's own photo) when it is not null, w x h px; null: neither. Off the UI thread */
    static Still still(Context c, ConfigSnapshot cfg, boolean night, Bitmap own, String time, Typeface face, int w, int h, int aside, boolean natural) {
        Context app = c.getApplicationContext();
        if (own != null) return new Still(own, photo(app, null, own, time, night, face, w, h, aside, natural));
        Map<String, CouchDepth> table = CouchDepth.parse(asset(app, "scenes/couch-clock.tsv"));
        List<ScenePlan.Scene> list = new ArrayList<>(ScenePlan.choose(SceneHome.load(app, cfg.scenePacks), cfg.sceneByTime, night, false, false));
        final String last = Dock.prefs(app).getString("glass_key", "");   // the one that was on the home when it was left (keepForSettings) comes first
        java.util.Collections.sort(list, (a, b) -> Boolean.compare(last.equals("scene:" + b.pack + "/" + b.id), last.equals("scene:" + a.pack + "/" + a.id)));
        for (ScenePlan.Scene s : list) {
            Picture p = new Picture();
            p.scene = s;
            p = whole(app, table, ScenePlan.LOW, s, time, face, w, h, aside, natural, p);
            if (p != null) return new Still(p.photo, p);
        }
        return null;
    }

    /** the home shows one of its own photos: the clock in front of it, in its colours. A scene that was there leaves now, not before: the new picture is whole */
    void wall(final Bitmap photo) {
        if (photo == null || over || covers() && !wantsPhoto()) return;
        if (time.isEmpty()) { early = photo; return; }
        early = null;
        alone = false;   // the photo's own clock comes: no minute puts the one without a picture in its place
        final int g = ++wallGen;
        final String t = time;
        final boolean dark = softWords;
        io.execute(() -> {
            final Picture p = photo(app, bare, photo, t, dark, face, w, h, aside, natural);
            ui.post(() -> {
                if (g != wallGen || over || covers() && !wantsPhoto()) return;   // (the scenes came back meanwhile)
                if (p.art == null) return;   // the clock that is there stays
                wall = p;
                wallClock.art(p.art);
                wallClock.setVisibility(VISIBLE);
                home.glass(p.baked, atOnce != null ? 0 : ScenePlan.FADE_MS);
                home.moved();
                if (covers()) leave();
                Runnable then = atOnce;
                atOnce = null;
                if (then != null) then.run();
                if (!t.equals(time)) wallAgain();
            });
        });
    }

    private boolean alone;
    /** R-765: a light start asks for no photo and no scene, and the clock is made with a picture: here it is made alone, in plain light digits over the look's colour */
    void alone() { alone = bare == null; plain(); }

    private void plain() {
        if (!alone || over || wall != null || covers() || time.isEmpty()) return;
        final int g = ++wallGen;
        final String t = time;
        final Picture p = new Picture();
        p.night = softWords;
        p.depth = natural ? CouchDepth.FRONT.natural() : CouchDepth.FRONT;
        p.time = t;
        off(() -> {
            p.art = art(p, t);
            ui.post(() -> {
                if (g != wallGen || over || wall != null || p.art == null) return;   // a photo came after all; or no memory for it: the next minute asks again
                wall = p;
                wallClock.art(p.art);
                wallClock.setVisibility(VISIBLE);
                home.moved();
                if (!t.equals(time)) wallAgain();
            });
        });
    }

    /** the photo and its clock are whole under the scene: the scene goes, and with it its picture and its clock's minute */
    private void leave() {
        final Slot s = slots[front], under = slots[1 - front];
        under.animate().cancel();
        under.clear();   // R-637: a fade cut here never ends, and the scene it covered would stay with its stopped clock
        leaving = true;
        Runnable gone = () -> { leaving = false; s.clear(); show.forget(); };
        s.animate().cancel();
        if (atOnce == null && ScenePlan.fade(tier) && isShown()) s.animate().alpha(0f).setDuration(ScenePlan.FADE_MS).withLayer().withEndAction(gone).start(); else gone.run();
    }

    /** a scene is on the screen, whole: the home's own photo under it and its clock are let go */
    private void wallGone() {
        wallGen++;
        wall = null;
        wallClock.clear();
        wallClock.setVisibility(GONE);
        home.photos(false);
    }

    private final CouchShow.Once minute = new CouchShow.Once();

    /** the new minute's digits over the photo, once for each minute however often it is said (the home says it twice) */
    private void wallAgain() {
        final Picture of = wall;
        final String t = time;
        if (!minute.ask(of, t)) return;
        final int g = wallGen;
        off(() -> {
            final CouchClock.Art a = art(of, t);
            ui.post(() -> {
                minute.done(of, t);
                if (g != wallGen || over || a == null || wall != of) return;   // (another photo came meanwhile, with its own clock)
                wall = of.at(t, a);
                wallClock.art(a);
                home.moved();
                if (!t.equals(time)) wallAgain();
            });
        });
    }

    /** the photo on the screen, for the other screens' glass (GlassSource: the settings' blurred scene): written when the home goes behind, not at every scene */
    void keepForSettings() {
        final Picture p = shownPicture();
        if (p == null || p.photo == null) return;
        off(() -> GlassSource.update(app, p.photo, "scene:" + p.scene.pack + "/" + p.scene.id));
    }

    /** the picture on the screen (a scene's; null: none, or one of the home's own photos, which the home has itself) */
    Bitmap picture() { Picture p = shownPicture(); return p == null ? null : p.photo; }

    private Picture shownPicture() { return covers() && !leaving ? (Picture) show.shown() : wall; }

    /** the digits' box on the screen as they are drawn now, or where they will be (LayoutProbe, the reminder's card) */
    int[] digits() {
        CouchClock.Art a = covers() && !leaving ? slots[front].clock.art() : wallClock.art();
        return a != null ? a.digits : (natural ? RoomPlan.of("clock=natural") : RoomPlan.WAS).clockBox(w, h, aside);
    }

    // ---------------------------------------------------------------- CouchShow.Hands

    @Override public CouchShow.Shot make(ScenePlan.Scene s, String t) {
        Picture p = new Picture();
        p.scene = s;
        if (bare != null) {   // the photo alone
            byte[] b = bytes(app, s, ".jpg");
            p.photo = b == null ? null : decode(b, ScenePlan.decodeWidth(tier, w), tier != ScenePlan.NORMAL);
            if (p.photo == null) return miss(s, b == null ? "file" : "decode");
            p.depth = CouchDepth.FRONT;
            p.baked = bare.bake(p.photo);
            p.time = t;
            p.art = CouchClock.Art.NONE;
            return p;
        }
        return whole(app, table, tier, s, t, face, w, h, aside, natural, p);
    }

    /** the scene, its glass and its finished clock for a screen of w x h, in {@code p}; null when one of them cannot be made. Off the UI thread */
    private static Picture whole(Context app, Map<String, CouchDepth> table, int tier, ScenePlan.Scene s, String t, Typeface face, int w, int h, int aside, boolean natural, Picture p) {
        byte[] photo = bytes(app, s, ".jpg"), glass = bytes(app, s, "-glass.jpg");
        if (photo == null || glass == null) return miss(s, "file");
        p.photo = decode(photo, ScenePlan.decodeWidth(tier, w), tier != ScenePlan.NORMAL);
        p.glass = decode(glass, 480, false);
        if (p.photo == null || p.glass == null) return miss(s, "decode");
        p.depth = CouchDepth.of(table, s, photo.length);
        if (natural) p.depth = p.depth.natural();
        else if (aside != 0) p.depth = p.depth.front();   // beside the middle the clock stands in front: the table and its cut-outs are for the middle (their edges would cross the digits)
        if (p.depth.cut != null) {
            Bitmap b = null, whole = null;
            try (InputStream in = app.getAssets().open("scenes/" + p.depth.cut)) {
                whole = BitmapFactory.decodeStream(in);
                if (whole != null) b = whole.extractAlpha();   // (its own memory: a weak TV may have room for the first and not for both)
            } catch (IOException | RuntimeException | OutOfMemoryError e) { /* b stays null */ }
            if (whole != null) whole.recycle();
            if (b == null) return miss(s, "cut-out");   // never this scene without its mountain
            p.cut = new CouchClock.Cut(b, p.depth.at);
        }
        p.pale = s.dark;
        p.baked = CouchGlass.bake(p.photo, p.glass, p.pale, p.depth.top, Ram.low(app), p.depth.tint, false, aside, natural);
        p.time = t;
        p.art = art(p, t, face, w, h, aside, natural);
        return p.art == null ? miss(s, "clock") : p;
    }

    private static Picture miss(ScenePlan.Scene s, String what) {
        Log.w("CouchStage", "scene " + s.pack + "/" + s.id + ": no " + what);
        return null;
    }

    private CouchClock.Art art(Picture p, String t) { return bare != null ? CouchClock.Art.NONE : art(p, t, face, w, h, aside, natural); }

    private static CouchClock.Art art(Picture p, String t, Typeface face, int w, int h, int aside, boolean natural) { return CouchClock.draw(t, face, p.glass, p.pale, p.baked == null ? 0 : p.baked.tint, p.baked == null ? 0f : p.baked.lift, p.depth.top, p.cut, w, h, p.night, aside, natural); }

    @Override public CouchShow.Shot again(CouchShow.Shot of, String t) {
        CouchClock.Art a = art((Picture) of, t);
        return a == null ? null : ((Picture) of).at(t, a);
    }

    @Override public void off(Runnable r) { try { io.execute(r); } catch (java.util.concurrent.RejectedExecutionException e) { /* it was turned off */ } }
    @Override public void ui(Runnable r) { ui.post(() -> { if (!over) r.run(); }); }

    @Override public void show(CouchShow.Shot shot, boolean fades) {
        Picture p = (Picture) shot;
        final Slot was = slots[front], now = slots[1 - front];
        front = 1 - front;
        now.animate().cancel();
        was.animate().cancel();
        if (wall == null) was.setAlpha(1f);   // (a scene that was leaving over the photo goes on from where it is)
        leaving = blank = false;
        final boolean fade = fades || wall != null && ScenePlan.fade(tier);   // the first scene over the home's own photo
        now.photo.setImageBitmap(p.photo);
        now.clock.art(p.art);
        now.setVisibility(VISIBLE);
        now.bringToFront();
        home.glass(p.baked, fade ? ScenePlan.FADE_MS : 0);
        if (fade && isShown()) {
            now.setAlpha(0f);
            now.animate().alpha(1f).setDuration(ScenePlan.FADE_MS).withLayer().withEndAction(() -> { if (slots[front] == now) { was.clear(); wallGone(); } }).start();   // one picture over the other, each with its own clock
        } else {
            now.setAlpha(1f);
            was.clear();
            wallGone();
        }
        home.moved();
    }

    @Override public void minute(CouchShow.Shot was, CouchShow.Shot now) { slots[front].clock.art(((Picture) now).art); home.moved(); }

    @Override public void later(long ms, Runnable r) { timer.removeCallbacksAndMessages(null); timer.postDelayed(r, ms); }
    @Override public void stopLater() { timer.removeCallbacksAndMessages(null); }

    /** the last key pressed on the home (MainActivity.dispatchKey) */
    static long keyAt = -CouchShow.HAND_MS;
    @Override public long quiet() { return android.os.SystemClock.uptimeMillis() - keyAt; }

    @Override public void none(boolean none) {
        blank = none;
        if (none) home.photos(true);   // the scene that is there, if one is, stays until the photo is whole (wall); one that opens again takes the photo's place itself (show)
    }

    /** LayoutProbe and the random events' test: a photo is never on the screen without its clock */
    boolean whole() {
        if (!covers()) return (wall != null) == (wallClock.getVisibility() == VISIBLE && wallClock.art() != null);
        for (Slot s : slots) if (s.getVisibility() == VISIBLE && (s.photo.getDrawable() == null || s.clock.art() == null)) return false;
        return true;
    }

    // ---------------------------------------------------------------- the files

    private static byte[] bytes(Context app, ScenePlan.Scene s, String suffix) {
        File f = new File(SceneDownload.dir(app, s.pack), s.id + suffix);
        try (InputStream in = f.isFile() ? new FileInputStream(f) : app.getAssets().open("scenes/" + s.pack + "/" + s.id + suffix)) {
            return Bounded.readAll(in, 4 * 1024 * 1024);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private static String asset(Context app, String path) {
        try (InputStream in = app.getAssets().open(path)) { return new String(Bounded.readAll(in, 64 * 1024), "UTF-8"); } catch (IOException | RuntimeException e) { return null; }
    }

    private static Bitmap decode(byte[] data, int width, boolean cheap) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            if (cheap) o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (b == null || b.getWidth() <= width) return b;
            Bitmap s = Bitmap.createScaledBitmap(b, width, Math.round(b.getHeight() * (width / (float) b.getWidth())), true);
            if (s != b) b.recycle();
            return s;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }
}
