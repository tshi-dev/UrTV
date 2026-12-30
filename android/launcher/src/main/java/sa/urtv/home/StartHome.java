package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 4.4 «يفتح على طول» on the home (the approved picture, 24 Dec 2026): the home comes as always, and one wide box at its foot says what opens, and a soft lighter ground grows across
 * the whole of it in five seconds. Any button takes the box away and does nothing else. StartRule decides; this looks twice a second while a wake is open, and not at all on every other day of the home.
 */
final class StartHome {
    interface Host {
        /** nothing may open by itself on this home now, and not later in this wake either */
        boolean never();
        /** something stands over the home, or it is not drawn yet */
        boolean busy();
        /** a page of the home's own is over it: its buttons are its own */
        boolean page();
        /** the adhan, a dua, or the time to the iqama */
        boolean prayer();
        /** its place among the home's views: under the adhan's bar */
        int place();
        /** the name on its box in the favourites; null: it is not among them */
        String name(String entry);
        /** as OK on its box: the family's PIN asks when it is locked (true: it asks now) */
        boolean open(String entry, String name);
        /** one line of the home's own */
        void tell(String line);
        Typeface font(String family);
    }

    private static final int WHITE = 0xFFFFFDF6, SOFT = 0xC8FFFDF6;
    private static final long STEP = 500, READ = 1_000;

    private final Activity a;
    private final ViewGroup root;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable look = this::look, close = this::close;
    private final StartRule.Now n = new StartRule.Now();
    private boolean front, opened, reading;
    private StartApp.Thing thing;
    private StartRule.Wake of;   // the wake that {@link #thing} was read for
    private long readAt, closedAt = -STEP;
    private int eat = -1;
    private boolean eatTouch;

    private FrameLayout view;   // null: it is not up
    private TextView title;
    private Box box;
    private int shown;

    StartHome(Activity a, ViewGroup root, Host host) { this.a = a; this.root = root; this.host = host; }

    /** the home came to the front; {@code person}: somebody asked for it */
    void resumed(boolean person) { front = true; StartApp.front(this, person); look(); }

    /** something else is in front; {@code again}: only this screen is being made again */
    void paused(boolean again) {
        front = false;
        handler.removeCallbacks(look);
        if (view != null) closedAt = SystemClock.uptimeMillis();
        close();
        if (!again) StartApp.left(this, StartApp.chosen(a) != null && !NetGateAndroid.displayOn(a));
    }

    // ---------------------------------------------------------------- what the person does

    /** True: the press is the box's, whole (its repeats and its release too) */
    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (eat == k && (!down || e.getRepeatCount() > 0)) { if (!down) eat = -1; return true; }
        if (!down) return false;
        eat = -1;
        if (AdhanKeys.reserved(k)) return false;   // the TV's own volume, mute and power: they do their work, the count goes on
        if (!pressed()) return false;
        eat = k;
        return true;
    }

    /** a mouse's click or wheel, a finger; its moves alone are nothing */
    boolean touch(MotionEvent e) {
        int k = e.getActionMasked();
        if (eatTouch) { if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) eatTouch = false; return true; }
        if (k != MotionEvent.ACTION_DOWN && k != MotionEvent.ACTION_SCROLL || !pressed()) return false;
        eatTouch = k == MotionEvent.ACTION_DOWN;
        return true;
    }

    /** the box is up, or was a moment ago */
    boolean box() { return view != null || SystemClock.uptimeMillis() - closedAt < 1000; }

    /** Home was pressed on the home. True: the box was up, and the press was for it (Android takes the home from the front for a moment first, and the box with it) */
    boolean home() {
        boolean mine = StartRule.pressed(StartApp.wake(), box(), SystemClock.elapsedRealtime());
        close();
        return mine;
    }

    private boolean pressed() {
        if (opened) return view != null;   // it is opening: nothing under it is pressed by a late button
        if (view == null && host.page()) return false;
        if (!StartRule.pressed(StartApp.wake(), view != null, SystemClock.elapsedRealtime())) return false;
        close();
        return true;
    }

    // ---------------------------------------------------------------- the look, twice a second while a wake is open

    void look() {
        handler.removeCallbacks(look);
        StartRule.Wake w = StartApp.wake();
        String entry = !front || w == null || w.spent ? null : StartApp.chosen(a);
        if (entry == null) { if (!opened) close(); return; }
        if (of != w) { of = w; thing = null; readAt = 0; }
        long now = SystemClock.elapsedRealtime();
        if (!reading && (thing == null || now - readAt >= READ)) read(entry, w);
        n.never = host.never();
        n.busy = host.busy();
        n.prayer = !n.busy && host.prayer();
        n.there = thing == null ? StartRule.UNKNOWN : thing.there;
        if (thing != null) {
            n.source = thing.source;
            n.asleep = thing.asleep;
            n.needsNet = thing.needsNet;
            n.online = thing.online;
        }
        int say = StartRule.look(w, n, now);
        switch (say) {
            case StartRule.NO: close(); return;
            case StartRule.WAIT: close(); break;
            case StartRule.GONE: {
                String was = StartApp.name(a);
                StartApp.choose(a, null, null);
                close();
                host.tell(S.t("%s ما عاد موجود، فما نفتح شي أول ما يشتغل التلفزيون", was));
                return;
            }
            case StartRule.OPEN:
                show(StartRule.RUNS, name(entry));
                opened = true;   // the box stays until the other screen is there, so the home under it does not blink
                handler.postDelayed(close, 1500);
                StartApp.opens(a);
                if (host.open(entry, name(entry))) close();
                return;
            default: show(say, name(entry));
        }
        handler.postDelayed(look, say == StartRule.RUNS ? Math.max(16, Math.min(STEP, StartRule.RUN - (now - w.ran))) : STEP);
    }

    private String name(String entry) {
        String s = host.name(entry);
        if (s == null && thing != null) s = thing.name;
        return s == null ? StartApp.name(a) : s;
    }

    private void read(final String entry, final StartRule.Wake w) {
        reading = true;
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            final StartApp.Thing got = StartApp.look(app, entry);
            handler.post(() -> {
                reading = false;
                readAt = SystemClock.elapsedRealtime();
                if (of != w) return;
                boolean first = thing == null;
                thing = got;
                if (first) look();
            });
        }, "start-look").start();
    }

    // ---------------------------------------------------------------- the box

    private void show(int say, String name) {
        String words = say == StartRule.NET_WAIT ? S.t("نستنى النت ونفتح لك %s", name) : say == StartRule.SLEEPS ? S.t("%s مطفي، شغّله من ريموته", name) : S.t("نفتح لك %s", name);
        if (view == null) build();
        if (!words.contentEquals(title.getText())) {
            title.setText(words);
            title.setSingleLine(true);
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
            ui.fit(title, room);
            if (title.getPaint().measureText(words) > room) { title.setSingleLine(false); title.setMaxLines(2); }
            view.announceForAccessibility(words + S.sep() + S.t("أي زر يخلّيك هنا"));
        }
        shown = say;
        box.runs(say == StartRule.RUNS);
    }

    private WatchChip.Ui ui;
    private float size;
    private int room;

    private void build() {
        ui = new WatchChip.Ui(a, host.font("display"), host.font("medium"), host.font("regular"));
        view = new FrameLayout(a);
        view.setLayoutDirection(Dir.layout());
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        veil(new int[] {0x0D060812, 0x33060812, 0xB3060812}, -1, 0);   // the photo and the clock stay, a little darker down
        veil(new int[] {0x000F0C1A, 0xFB0F0C1A}, ui.px(100), ui.px(390));   // and the favourites under the box are not read through it
        veil(new int[] {0xFB0F0C1A, 0xFB0F0C1A}, ui.px(390), 0);

        box = new Box(a, ui.px(40));
        box.setLayoutDirection(Dir.layout());
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(ui.px(60), ui.px(34), ui.px(60), ui.px(34));
        title = ui.text("", 58, ui.medium, WHITE);
        size = title.getTextSize();
        TextView hint = ui.text(S.t("أي زر يخلّيك هنا"), 36, ui.regular, SOFT);
        room = ui.screenW - 2 * ui.px(96 + 60) - ui.px(48) - Math.round(hint.getPaint().measureText(hint.getText().toString()));
        box.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, -2);
        hp.setMarginStart(ui.px(48));
        box.addView(hint, hp);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bp.setMargins(ui.px(96), 0, ui.px(96), ui.px(54));
        view.addView(box, bp);
        root.addView(view, host.place(), new FrameLayout.LayoutParams(-1, -1));
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(Motion.MS).start();
    }

    private void veil(int[] colors, int tall, int up) {
        View v = new View(a);
        v.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, tall, Gravity.BOTTOM);
        p.bottomMargin = up;
        view.addView(v, p);
    }

    private void close() {
        handler.removeCallbacks(close);
        opened = false;
        shown = 0;
        if (view == null) return;
        root.removeView(view);
        view = null;
        title = null;
        box = null;
    }

    void destroy() { front = false; StartApp.forget(this); handler.removeCallbacksAndMessages(null); close(); }

    /** The box and its time: a soft lighter ground that grows across the whole of it from where the words begin, in its own round corners. By the clock, not by an animation: a TV with its animations off still has its five seconds */
    private static final class Box extends LinearLayout {
        private static final int GROUND = 0xF01E2127, GONE = 0x2EFFFDF6;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF all = new RectF();
        private final int radius;
        private boolean runs;
        Box(Context c, int radius) { super(c); this.radius = radius; setWillNotDraw(false); }
        void runs(boolean now) { if (now != runs) { runs = now; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            all.set(0, 0, getWidth(), getHeight());
            p.setColor(GROUND);
            c.drawRoundRect(all, radius, radius, p);
            StartRule.Wake w = StartApp.wake();
            if (!runs || w == null) return;
            float gone = w.gone(SystemClock.elapsedRealtime()), x = getWidth() * gone;
            c.save();
            if (Dir.rtl()) c.clipRect(getWidth() - x, 0, getWidth(), getHeight()); else c.clipRect(0, 0, x, getHeight());
            p.setColor(GONE);
            c.drawRoundRect(all, radius, radius, p);
            c.restore();
            if (gone < 1f) { if (Ram.low(getContext())) postInvalidateDelayed(100); else postInvalidateOnAnimation(); }
        }
    }
}
