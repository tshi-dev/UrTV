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
 * own photos the same clock stands in front of them. The other looks keep SceneHome, SceneClock and PhotoGlass as they were.
 */
final class CouchStage extends FrameLayout implements CouchShow.Hands {
    /** the home around it: the glass of the scene showing, and its own photos when no scene can be drawn */
    interface Home { void glass(CouchGlass.Baked b, long fadeMs); void none(boolean none); }

    /** a picture, whole: the photo (null: the home's own photo is under the clock) and its finished clock */
    private static final class Picture implements CouchShow.Shot {
        ScenePlan.Scene scene;
        Bitmap photo, glass;
        CouchDepth depth;
        CouchClock.Cut cut;
        boolean pale;
        CouchGlass.Baked baked;
        CouchClock.Art art;
        String time = "";
        @Override public String time() { return time; }
        Picture at(String t, CouchClock.Art a) {
            Picture p = new Picture();
            p.scene = scene; p.photo = photo; p.glass = glass; p.depth = depth; p.cut = cut; p.pale = pale; p.baked = baked;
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
        void clear() { photo.setImageDrawable(null); clock.clear(); setVisibility(INVISIBLE); }
    }

    private final Context app;
    private final int tier, w, h;
    private final Typeface face;
    private final Home home;
    private final Handler ui = new Handler(Looper.getMainLooper()), timer = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Slot[] slots = new Slot[2];
    private final CouchShow show;
    private volatile Map<String, CouchDepth> table = new HashMap<>();
    private int front, packGen;
    private List<ScenePlan.Scene> all = new ArrayList<>();
    private String packs;
    private boolean byTime, night, byWeather, fog, scenesOn, over;
    // over the home's own photos
    private final CouchClock.Face wallClock;
    private Picture wall;
    private int wallGen;
    private String time = "";

    CouchStage(Context c, int tier, Typeface face, Home home) {
        super(c);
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
            if (scenesOn) { show.stop(); show.scenes(new ArrayList<>()); for (Slot s : slots) s.clear(); packs = null; packGen++; }
            scenesOn = false;
            wallClock.setVisibility(VISIBLE);
            return;
        }
        scenesOn = true;
        if (String.valueOf(packSetting).equals(packs)) return;
        packs = String.valueOf(packSetting);
        read();
        for (String p : ScenePlan.packs(packs)) SceneDownload.fetchIfNeeded(app, p, () -> ui.post(() -> { if (scenesOn && !over) read(); }));   // the files not in the app, once; then the scenes are read again
    }

    private void read() {
        final int g = ++packGen;
        final String want = packs;
        io.execute(() -> {
            table = CouchDepth.parse(asset("scenes/couch-clock.tsv"));
            final List<ScenePlan.Scene> found = SceneHome.load(app, want);
            ui.post(() -> { if (g == packGen && scenesOn && !over) { all = found; turns(); } });
        });
    }

    /** «الأفق يتبع الوقت» and «الأفق يتبع الطقس» (ScenePlan.choose) */
    void mood(boolean followTime, boolean isNight, boolean followWeather, boolean isFog) {
        byTime = followTime; night = isNight; byWeather = followWeather; fog = isFog;
        if (scenesOn && !all.isEmpty()) turns();
    }

    private void turns() { show.scenes(ScenePlan.choose(all, byTime, night, byWeather, fog)); }

    void setTime(CharSequence t) {
        time = t == null ? "" : t.toString();
        show.time(time);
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
        for (Slot s : slots) s.clear();
        io.shutdownNow();
    }

    /** the home shows one of its own photos: the clock in front of it, in its colours */
    void wall(final Bitmap photo) {
        if (photo == null || over) return;
        final int g = ++wallGen;
        final String t = time;
        io.execute(() -> {
            final Picture p = new Picture();
            p.depth = CouchDepth.FRONT;
            p.baked = CouchGlass.bake(photo, Ram.low(app), -1);
            try {
                Bitmap small = Bitmap.createScaledBitmap(photo, GlassStyle.W, GlassStyle.H, true);
                int[] px = new int[GlassStyle.W * GlassStyle.H];
                small.getPixels(px, 0, GlassStyle.W, 0, 0, GlassStyle.W, GlassStyle.H);
                p.pale = PhotoGlassPlan.pale(px, GlassStyle.W, GlassStyle.H, CouchPlan.clockBox(1920, 1080), 1920, 1080);
                p.glass = Bitmap.createBitmap(GlassStyle.blur(px, GlassStyle.W, GlassStyle.H), GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888);
            } catch (RuntimeException | OutOfMemoryError e) { /* the plain light digits */ }
            p.time = t;
            p.art = art(p, t);
            ui.post(() -> {
                if (g != wallGen || over) return;
                if (p.art == null) return;   // the clock that is there stays
                wall = p;
                wallClock.art(p.art);
                if (!scenesOn || slots[front].getVisibility() != VISIBLE) home.glass(p.baked, ScenePlan.FADE_MS);
                if (!t.equals(time)) wallAgain();
            });
        });
    }

    private void wallAgain() {
        final Picture of = wall;
        final String t = time;
        final int g = wallGen;
        off(() -> {
            final CouchClock.Art a = art(of, t);
            ui.post(() -> {
                if (g != wallGen || over || a == null) return;
                wall = of.at(t, a);
                wallClock.art(a);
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

    private Picture shownPicture() { return scenesOn && slots[front].getVisibility() == VISIBLE ? (Picture) show.shown() : wall; }

    /** the digits' box on the screen as they are drawn now, or where they will be (LayoutProbe, the reminder's card) */
    int[] digits() {
        CouchClock.Art a = scenesOn && slots[front].getVisibility() == VISIBLE ? slots[front].clock.art() : wallClock.art();
        return a != null ? a.digits : CouchPlan.clockBox(w, h);
    }

    // ---------------------------------------------------------------- CouchShow.Hands

    @Override public CouchShow.Shot make(ScenePlan.Scene s, String t) {
        Picture p = new Picture();
        p.scene = s;
        byte[] photo = bytes(s, ".jpg"), glass = bytes(s, "-glass.jpg");
        if (photo == null || glass == null) return miss(s, "file");
        p.photo = decode(photo, ScenePlan.decodeWidth(tier, w), tier != ScenePlan.NORMAL);
        p.glass = decode(glass, 480, false);
        if (p.photo == null || p.glass == null) return miss(s, "decode");
        p.depth = CouchDepth.of(table, s, photo.length);
        if (p.depth.cut != null) {
            Bitmap b = null;
            try (InputStream in = app.getAssets().open("scenes/" + p.depth.cut)) { b = BitmapFactory.decodeStream(in); } catch (IOException | OutOfMemoryError e) { /* b stays null */ }
            if (b == null) return miss(s, "cut-out");   // never this scene without its mountain
            p.cut = new CouchClock.Cut(b.extractAlpha(), p.depth.at);
            b.recycle();
        }
        p.pale = s.dark;
        p.baked = CouchGlass.bake(p.photo, Ram.low(app), p.depth.tint);
        p.time = t;
        p.art = art(p, t);
        return p.art == null ? miss(s, "clock") : p;
    }

    private static CouchShow.Shot miss(ScenePlan.Scene s, String what) {
        Log.w("CouchStage", "scene " + s.pack + "/" + s.id + ": no " + what);
        return null;
    }

    private CouchClock.Art art(Picture p, String t) { return CouchClock.draw(t, face, p.glass, p.pale, p.baked.tint, p.depth.top, p.cut, w, h); }

    @Override public CouchShow.Shot again(CouchShow.Shot of, String t) {
        CouchClock.Art a = art((Picture) of, t);
        return a == null ? null : ((Picture) of).at(t, a);
    }

    @Override public void off(Runnable r) { try { io.execute(r); } catch (java.util.concurrent.RejectedExecutionException e) { /* it was turned off */ } }
    @Override public void ui(Runnable r) { ui.post(() -> { if (!over) r.run(); }); }

    @Override public void show(CouchShow.Shot shot, boolean fade) {
        Picture p = (Picture) shot;
        final Slot was = slots[front], now = slots[1 - front];
        front = 1 - front;
        now.animate().cancel();
        was.animate().cancel();
        was.setAlpha(1f);
        now.photo.setImageBitmap(p.photo);
        now.clock.art(p.art);
        now.setVisibility(VISIBLE);
        now.bringToFront();
        home.glass(p.baked, fade ? ScenePlan.FADE_MS : 0);
        if (fade && isShown()) {
            now.setAlpha(0f);
            now.animate().alpha(1f).setDuration(ScenePlan.FADE_MS).withLayer().withEndAction(() -> { if (slots[front] == now) was.clear(); }).start();   // one picture over the other, each with its own clock
        } else {
            now.setAlpha(1f);
            was.clear();
        }
    }

    @Override public void minute(CouchShow.Shot was, CouchShow.Shot now) { slots[front].clock.art(((Picture) now).art); }

    @Override public void later(long ms, Runnable r) { timer.removeCallbacksAndMessages(null); timer.postDelayed(r, ms); }
    @Override public void stopLater() { timer.removeCallbacksAndMessages(null); }

    @Override public void none(boolean none) {
        if (none) for (Slot s : slots) s.clear();
        wallClock.setVisibility(none || !scenesOn ? VISIBLE : GONE);
        home.none(none);
    }

    /** LayoutProbe and the random events' test: a photo is never on the screen without its clock */
    boolean whole() {
        if (!scenesOn || slots[front].getVisibility() != VISIBLE) return wallClock.getVisibility() != VISIBLE || wallClock.art() != null || wall == null;
        for (Slot s : slots) if (s.getVisibility() == VISIBLE && (s.photo.getDrawable() == null || s.clock.art() == null)) return false;
        return true;
    }

    // ---------------------------------------------------------------- the files

    private byte[] bytes(ScenePlan.Scene s, String suffix) {
        File f = new File(SceneDownload.dir(app, s.pack), s.id + suffix);
        try (InputStream in = f.isFile() ? new FileInputStream(f) : app.getAssets().open("scenes/" + s.pack + "/" + s.id + suffix)) {
            return Bounded.readAll(in, 4 * 1024 * 1024);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private String asset(String path) {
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
