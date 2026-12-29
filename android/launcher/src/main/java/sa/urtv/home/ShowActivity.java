package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import sa.urtv.home.phone.PhotoShow;
import sa.urtv.home.phone.ShowRule;
import sa.urtv.home.tilawah.NowPlaying;

/**
 * 4.4 «اعرضها على التلفزيون»: a phone's photo alone over the whole screen, whose photos and which one said for a few seconds. OK and the arrows go on and back like the phone, Back is the end, and
 * so is leaving it any other way: Home, another app, the TV turned off, ten quiet minutes, a door that closed (ShowRule.closed). The adhan comes over it with our home, and the photos are back after it.
 * One photo is held at a time, read off the UI thread; nothing is written (PhotoShow). It comes only from a phone (PhoneActions.showPhoto), never by itself.
 */
public class ShowActivity extends Activity {
    private static final long TICK_MS = 2_000;
    /** px of 1920 x 1080, from the approved picture */
    private static final int EDGE = 110, FOOT = 70, NAME = 58, COUNT = 36;

    /** it is in front with the focus: what a phone's first photo waits for */
    private static volatile boolean up;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable changed = () -> ui.post(() -> follow());
    private ImageView photo, soft;
    private Bitmap held, heldSoft;
    private LinearLayout words;
    private View shade;
    private TextView whose, which;
    private int version, shown = -1;   // the photo on the screen
    private boolean reading, stopped, adhan;   // adhan: our home is over it while one sounds

    /** why a phone's photos may not be on the screen now, as the word its page explains; null when they may */
    public static String closed(Context c, boolean guestPhone) {
        return ShowRule.closed(LightStart.on(), WatchTime.over(c), KidsNow.on(c), Guests.on(c), Guests.photos(c), guestPhone);
    }

    /** brings it up and waits until it is really in front: Android 10 and later may keep it behind another app, and the screensaver may stay over it. Never on the UI thread */
    public static boolean open(Context app) {
        if (up) return true;
        try {
            app.startActivity(new Intent(app, ShowActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            for (int i = 0; i < 60 && !up; i++) Thread.sleep(100);
        } catch (RuntimeException | InterruptedException e) {
            return false;
        }
        return up;
    }

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!PhotoShow.TV.on()) { finish(); return; }   // opened again by Android after its photos were gone
        Digits.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);   // no screensaver over it, and it takes the one that is on away
        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setLayoutDirection(Dir.layout());
        root.setFocusable(true);
        root.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (android.os.Build.VERSION.SDK_INT >= 26) root.setDefaultFocusHighlightEnabled(false);
        soft = new ImageView(this);
        soft.setScaleType(ImageView.ScaleType.FIT_XY);
        root.addView(soft, new FrameLayout.LayoutParams(-1, -1));
        photo = new ImageView(this);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x00000000, 0x8C000000}));
        root.addView(shade, new FrameLayout.LayoutParams(-1, px(324), Gravity.BOTTOM));
        words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        whose = text("Medium", NAME, 0xFFFFFDF6);
        which = text("Regular", COUNT, 0xC8FFFDF6);
        words.addView(whose);
        words.addView(which);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        p.setMarginStart(px(EDGE));
        p.setMarginEnd(px(EDGE));
        p.bottomMargin = px(FOOT);
        root.addView(words, p);
        setContentView(root);
        root.requestFocus();
        PhotoShow.TV.screen(changed);
        follow();
        ui.postDelayed(tick, TICK_MS);
    }

    private TextView text(String weight, int size, int color) {
        TextView t = new WordsText(this);
        t.setTypeface(Wide.font(this, "Thmanyah-" + weight));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * Math.max(1f, Math.min(1.3f, getResources().getConfiguration().fontScale)));
        t.setTextColor(color);
        t.setShadowLayer(px(18), 0, px(2), Color.BLACK);
        t.setSingleLine(true);
        t.setTextDirection(Dir.text());
        return t;
    }

    private int px(float v) { return CouchPlan.px(v, getResources().getDisplayMetrics().heightPixels); }

    // ---------------------------------------------------------------- the photo

    /** the photo the show stands at: read on the other thread, one at a time; presses that came meanwhile are answered with the last of them */
    private void follow() {
        if (isFinishing() || isDestroyed()) return;
        if (!PhotoShow.TV.on()) { finish(); return; }
        if (!PhotoShow.TV.quiet()) say();
        final int n = PhotoShow.TV.at(), v = PhotoShow.TV.version();
        if (reading || n == shown && v == version) return;
        reading = true;
        final int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
        final boolean small = Ram.tight(this);
        io.execute(() -> {
            final Bitmap b = decode(PhotoShow.TV.read(n), small);
            final boolean fills = b == null || ShowRule.fills(b.getWidth(), b.getHeight(), sw, sh);
            final Bitmap s = fills ? null : soft(b, sw, sh);
            ui.post(() -> {
                reading = false;
                if (isDestroyed()) return;
                final Bitmap was = held, wasSoft = heldSoft;
                held = b;
                heldSoft = s;
                shown = n;
                version = v;
                photo.setScaleType(fills ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
                photo.setImageBitmap(b);
                soft.setImageBitmap(s);
                ui.post(() -> { if (was != null) was.recycle(); if (wasSoft != null) wasSoft.recycle(); });
                follow();
            });
        });
    }

    private static Bitmap decode(byte[] jpeg, boolean small) {
        if (jpeg == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        if (small) o.inPreferredConfig = Bitmap.Config.RGB_565;
        try { return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o); } catch (OutOfMemoryError e) { return null; }
    }

    /** the middle of the photo, very small, softened once and darkened: it stands behind one that does not fill the screen */
    private static Bitmap soft(Bitmap b, int sw, int sh) {
        final int w = 96, h = 54;
        int cw = Math.min(b.getWidth(), b.getHeight() * sw / sh), ch = Math.min(b.getHeight(), cw * sh / sw), x = (b.getWidth() - cw) / 2, y = (b.getHeight() - ch) / 2;
        Bitmap s = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(s);
        c.drawBitmap(b, new Rect(x, y, x + cw, y + ch), new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] p = new int[w * h];
        s.getPixels(p, 0, w, 0, 0, w, h);
        s.setPixels(GlassStyle.blur(p, w, h), 0, w, 0, 0, w, h);
        c.drawColor(0x8C000000);
        return s;
    }

    /** whose photos and which one, for a few seconds after every change */
    private void say() {
        int n = PhotoShow.TV.at() + 1, of = PhotoShow.TV.count(SystemClock.elapsedRealtime());
        String name = PhotoShow.TV.name();
        whose.setText(name.isEmpty() ? S.t("صور من الجوال") : S.t("صور %s", name));
        which.setText(S.t("%s من %s", Digits.of(String.valueOf(n)), Digits.of(String.valueOf(of))));
        which.setVisibility(of > 1 ? View.VISIBLE : View.GONE);
        ((View) words.getParent()).setContentDescription(whose.getText() + (of > 1 ? S.sep() + which.getText() : ""));
        for (View v : new View[] {words, shade}) { v.animate().cancel(); v.setAlpha(1f); }
        ui.removeCallbacks(quiet);
        ui.postDelayed(quiet, ShowRule.SAY_MS);
    }

    private final Runnable quiet = () -> { for (View v : new View[] {words, shade}) v.animate().alpha(0f).setDuration(2 * Motion.MS); };

    // ---------------------------------------------------------------- its keys and its end

    @Override public boolean onKeyDown(int key, KeyEvent e) {
        boolean on = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BUTTON_A || key == Dir.forwardKey()
            || key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_MEDIA_NEXT;
        boolean back = key == Dir.backKey() || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_MEDIA_PREVIOUS;
        boolean play = key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || key == KeyEvent.KEYCODE_MEDIA_PLAY || key == KeyEvent.KEYCODE_MEDIA_PAUSE;
        if (play) {   // «تمشي وحدها» from the remote
            PhotoShow.TV.go(key == KeyEvent.KEYCODE_MEDIA_PAUSE || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && PhotoShow.TV.auto() ? "pause" : "play", -1, SystemClock.elapsedRealtime());
            return true;
        }
        if (!on && !back) return super.onKeyDown(key, e);
        PhotoShow.TV.go(on ? "next" : "prev", -1, SystemClock.elapsedRealtime());
        return true;
    }

    @Override public void onBackPressed() { finish(); }   // at once: Android 12 and later would ask the system first

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime();
            boolean sounds = NowPlaying.adhanLive();
            if (PhotoShow.TV.idle(now) || closed(ShowActivity.this, PhotoShow.TV.guest()) != null) { finish(); return; }
            if (sounds && !adhan) {
                adhan = true;
                startActivity(new Intent(ShowActivity.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));   // the adhan's own look is the home's
            } else if (adhan && !sounds) {
                adhan = false;
                if (stopped && !Front.home()) { finish(); return; }   // somebody went elsewhere meanwhile
                PhotoShow.TV.used(now);
                if (stopped) startActivity(new Intent(ShowActivity.this, ShowActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            }
            if (!sounds && !stopped) PhotoShow.TV.turn(now);
            ui.postDelayed(this, TICK_MS);
        }
    };

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        up = has && !isFinishing();
    }

    @Override protected void onStart() { super.onStart(); stopped = false; }

    @Override protected void onStop() {
        super.onStop();
        stopped = true;
        up = false;
        if (!adhan) finish();   // Home, another app, the TV turned off: nobody finds the photos there later
    }

    /** every end comes through here once: the photos go before the page does, and a show that began while this page was leaving is not touched */
    @Override public void finish() {
        if (!isFinishing()) {
            up = false;
            PhotoShow.TV.screen(null);
            PhotoShow.TV.end();
        }
        super.finish();
    }

    @Override protected void onDestroy() {
        if (!isFinishing()) {   // taken away by Android while it stood under the adhan: its photos go too
            PhotoShow.TV.screen(null);
            PhotoShow.TV.end();
        }
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
        if (photo != null) { photo.setImageBitmap(null); soft.setImageBitmap(null); }
        held = heldSoft = null;
    }
}
