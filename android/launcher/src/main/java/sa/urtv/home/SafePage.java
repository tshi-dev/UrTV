package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * 4.4 how the page after a failed home looks (the approved pictures of 24 Dec 2026): a photo of ours over the whole screen, the date and the clock where the home has them, and one wide sheet of
 * words at the foot; over the person's apps, where the TV has no home of its own, the sheet stands higher. What the page does is SafeActivity's. The view is kept from one page to the next:
 * the photo and the clock stand still, only the sheet's words change. Plain views, nothing that another app has to answer: the zone, the digits and the next prayer are what this app kept.
 */
final class SafePage extends ViewGroup {
    /** an app of the row */
    static final class App {
        final String name, pkg;
        final Intent open;
        App(String name, String pkg, Intent open) { this.name = name; this.pkg = pkg; this.open = open; }
    }

    /** what the sheet has beside its words: the gold line; the ring of the seconds; the row of apps under it */
    static final int WORKS = 1, COUNTS = 2, LISTS = 3;

    static final int CREAM = 0xFFFFFDF6, INK = 0xFF17150F, GOLD = 0xFFEBC77F, SOFT = 0xCCFFFDF6, SHEET = 0xEB14121E, EDGE = 0x29FFFFFF, FAINT = 0x29FFFFFF, KEY = 0x1AFFFFFF, TRAY = 0xB8201C2C;

    /** the language it was built in */
    final String lang = S.lang();
    /** the sheet's line: what the page is for, or, in gold, what could not be opened and what to do by hand */
    final TextView line;

    private final float k, font;   // k: px of 1080 to the screen's; font: the TV's own font size
    private final boolean rtl = Dir.rtl();
    private final PhotoGround ground;
    private final Face face;
    private final Sheet sheet;
    private final TextView title, name;
    private final Fill fill;
    private final Ring ring;
    private final Tray tray;
    private final LinearLayout cells;
    private final Typeface regular, medium;
    private int kind = WORKS, lastButton, lastApp, icons;
    private String body = "";
    private boolean refit = true;   // the words changed: their size is chosen again (and on another screen: fitW, fitH)
    private int fitW, fitH;
    private View want;
    private boolean walked;   // an arrow moved the focus on this page

    SafePage(Context c) {
        super(c);
        k = c.getResources().getDisplayMetrics().heightPixels / 1080f;
        font = Math.max(0.85f, Math.min(1.6f, c.getResources().getConfiguration().fontScale));
        regular = PlainLook.face(c, "Regular");
        medium = PlainLook.face(c, "Medium");
        setLayoutDirection(Dir.layout());
        final Context app = c.getApplicationContext();
        ground = PhotoGround.dusk(c, "safe", () -> !PhotoGround.left(app, "home"));   // a light home that ended with its photo: the colours alone here
        setBackground(ground);
        face = new Face(c);
        addView(face);
        sheet = new Sheet(c);
        addView(sheet);
        title = words(new TextView(c), medium, CREAM);
        line = words(new TextView(c) {
            @Override protected void onTextChanged(CharSequence s, int start, int before, int count) {
                refit = true;
                setTextColor(String.valueOf(s).equals(body) ? SOFT : GOLD);
            }
        }, regular, SOFT);
        line.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        fill = new Fill(c);
        ring = new Ring(c);
        tray = new Tray(c);
        cells = new LinearLayout(c);
        cells.setLayoutDirection(Dir.layout());
        cells.setClipChildren(false);
        cells.setClipToPadding(false);
        int side = px(CouchPlan.TRAY_X - CouchPlan.ICON_GAP / 2f);
        cells.setPadding(side, 0, side, 0);
        tray.addView(cells, new ViewGroup.LayoutParams(-2, -1));
        addView(tray);
        name = words(new TextView(c), medium, CREAM);
        name.setSingleLine(true);
        name.setGravity(Gravity.CENTER);
        name.setShadowLayer(8 * k, 0, 2 * k, 0xB3000000);
        name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the icon says it
        addView(name);
    }

    private int px(float v) { return Math.round(v * k); }

    private TextView words(TextView t, Typeface f, int color) {
        t.setTypeface(f);
        t.setTextColor(color);
        t.setTextDirection(Dir.text());
        t.setGravity(Dir.start());
        t.setIncludeFontPadding(false);
        t.setPadding(0, 0, 0, px(SafePlan.TAIL));   // the font's lowest letters (ي at the end of a line) reach under its own line
        return t;
    }

    /** a button as the picture has it, for {@link #set} */
    Button button(String s, View.OnClickListener l) {
        Button b = new Button(getContext());
        b.setText(s);
        b.setAllCaps(false);
        b.setTypeface(medium);
        b.setSingleLine(true);
        b.setIncludeFontPadding(false);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setStateListAnimator(null);
        StateListDrawable look = new StateListDrawable();
        look.addState(new int[] {android.R.attr.state_focused}, box(CREAM, 0, SafePlan.BUTTON_RADIUS));
        look.addState(new int[] {android.R.attr.state_pressed}, box(CREAM, 0, SafePlan.BUTTON_RADIUS));
        look.addState(new int[0], box(KEY, 0, SafePlan.BUTTON_RADIUS));
        b.setBackground(look);
        b.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}}, new int[] {INK, INK, CREAM}));
        b.setOnClickListener(l);
        return b;
    }

    private GradientDrawable box(int color, int edge, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * k);
        if (edge != 0) g.setStroke(Math.max(1, px(1)), edge);
        return g;
    }

    /** the page: its words and buttons (null: one that is hidden, it leaves no gap); {@code apps} null: they are on their way, their place is kept. The first app has the focus, else the first button */
    void set(int kind, String head, String text, List<App> apps, View.OnClickListener open, Button... buttons) {
        if (kind == WORKS && this.kind != WORKS || fill.since == 0) fill.since = SystemClock.uptimeMillis();
        int theirs = walked && this.kind == kind ? sheet.keys.indexOf(findFocus()) : -1;   // the apps came while they stood on a button they had walked to: it stays theirs
        if (this.kind != kind) walked = false;
        this.kind = kind;
        body = text;
        title.setText(head);
        line.setText(text);
        sheet.fill(buttons);
        row(apps, open);
        tray.setVisibility(cells.getChildCount() == 0 ? INVISIBLE : VISIBLE);
        keep = kind == LISTS && (apps == null || !apps.isEmpty());
        ring.set(0, 0, "");
        lastButton = lastApp = 0;
        want = stop(theirs >= 0 && theirs < sheet.keys.size() ? theirs : SafePlan.first(sheet.keys.size(), cells.getChildCount()));
        refit = true;
        requestLayout();
    }

    private boolean keep;   // the row's place is under the sheet

    /** the seconds of the ring; {@code left} 0: none */
    void count(int left, int from, String spoken) { ring.set(left, from, spoken); }

    // ---------------------------------------------------------------- where everything stands

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        face.measure(exactly(w), exactly(h));
        int side = Math.round(w * SafePlan.EDGE), most = w - 2 * side;
        if (refit || w != fitW || h != fitH) {   // the words as drawn; a longer message, a larger font or a narrower screen: smaller step by step, until all of it is on the screen
            fitW = w; fitH = h;
            int room = foot(h) - px(SafePlan.DIGITS_TOP + SafePlan.DIGITS_LEAST + SafePlan.UNDER);
            for (float s = 1f; ; s -= 0.05f) {
                sheet.size(s);
                sheet.measure(exactly(most), MeasureSpec.UNSPECIFIED);
                if (sheet.getMeasuredHeight() <= room || s < 0.55f) break;
            }
            refit = false;
        } else sheet.measure(exactly(most), MeasureSpec.UNSPECIFIED);
        tray.measure(exactly(Math.min(px(SafePlan.tray(cells.getChildCount(), 100_000)), Math.min(most, px(CouchPlan.WIDTH)))), exactly(px(CouchPlan.TRAY_H)));
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, CouchPlan.NAME * k * font);
        name.measure(MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
    }

    private int foot(int h) { return keep ? h - px(SafePlan.SHEET_OVER) : h - Math.round(h * SafePlan.EDGE); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t, foot = foot(h), x = (w - sheet.getMeasuredWidth()) / 2, top = foot - sheet.getMeasuredHeight();
        sheet.layout(x, top, x + sheet.getMeasuredWidth(), foot);
        face.room(top);
        face.layout(0, 0, w, h);
        int tw = tray.getMeasuredWidth(), end = h - px(CouchPlan.TRAY_BOTTOM);
        tray.layout((w - tw) / 2, end - tray.getMeasuredHeight(), (w - tw) / 2 + tw, end);
        label();
        final View v = want;
        want = null;
        if (v != null) post(() -> { if (v.isAttachedToWindow() && v.requestFocus()) label(); });
    }

    private static int exactly(int n) { return MeasureSpec.makeMeasureSpec(n, MeasureSpec.EXACTLY); }

    /** the focused app's name, under its icon and inside the screen */
    private void label() {
        View f = cells.getFocusedChild();
        name.setVisibility(f instanceof Cell ? VISIBLE : INVISIBLE);
        if (!(f instanceof Cell)) return;
        String s = ((Cell) f).app.name;
        if (!s.contentEquals(name.getText())) name.setText(s);
        name.measure(MeasureSpec.makeMeasureSpec(Math.round(getWidth() * (1 - 2 * SafePlan.EDGE)), MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
        int side = Math.round(getWidth() * SafePlan.EDGE), w = name.getMeasuredWidth(), mid = tray.getLeft() + f.getLeft() + f.getWidth() / 2 - tray.getScrollX();
        int x = Math.max(side, Math.min(getWidth() - side - w, mid - w / 2)), y = tray.getBottom() + px(CouchPlan.NAME_GAP);
        name.layout(x, y, x + w, y + name.getMeasuredHeight());
    }

    // ---------------------------------------------------------------- the D-pad: SafePlan says where, and no search of Android's is asked

    private View stop(int at) {
        int n = sheet.keys.size();
        return at < 0 ? null : at < n ? sheet.keys.get(at) : cells.getChildAt(at - n);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int way;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: way = SafePlan.UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: way = SafePlan.DOWN; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: way = e.getKeyCode() == Dir.forwardKey(rtl) ? SafePlan.FORWARD : SafePlan.BACK; break;
            default: return super.dispatchKeyEvent(e);
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View now = findFocus();
        int n = sheet.keys.size(), at = sheet.keys.indexOf(now);
        if (at < 0 && cells.indexOfChild(now) >= 0) at = n + cells.indexOfChild(now);
        if (at >= n) lastApp = at - n; else if (at >= 0) lastButton = at;
        int to = SafePlan.go(at, way, n, cells.getChildCount(), lastButton, lastApp);
        View v = stop(to);
        if (v != null && to != at && v.requestFocus()) { walked = true; playSoundEffect(way == SafePlan.UP ? SoundEffectConstants.NAVIGATION_UP : way == SafePlan.DOWN ? SoundEffectConstants.NAVIGATION_DOWN
                : e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT ? SoundEffectConstants.NAVIGATION_LEFT : SoundEffectConstants.NAVIGATION_RIGHT); }
        return true;
    }

    // ---------------------------------------------------------------- the sheet

    private final class Sheet extends ViewGroup {
        final List<Button> keys = new ArrayList<>();
        private int[] wide = {};   // the buttons' widths
        private boolean beside;   // they stand beside the words, not under them
        private float size = 1f;

        Sheet(Context c) { super(c); setBackground(box(SHEET, EDGE, SafePlan.RADIUS)); setLayoutDirection(Dir.layout()); }

        void fill(Button[] buttons) {
            removeAllViews();
            keys.clear();
            addView(title);
            addView(line);
            if (kind == WORKS) addView(fill);
            if (kind == COUNTS) addView(ring);
            for (Button b : buttons) if (b != null) { keys.add(b); addView(b); }
        }

        void size(float s) {
            size = s;
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, (kind == LISTS ? SafePlan.TITLE_APPS : SafePlan.TITLE) * k * font * s);
            line.setTextSize(TypedValue.COMPLEX_UNIT_PX, SafePlan.LINE * k * font * s);
        }

        private int high() { return px(kind == LISTS ? SafePlan.BUTTON_H_APPS : SafePlan.BUTTON_H); }

        private float natural(TextView t) { return t.getPaint().measureText(String.valueOf(t.getText())); }

        private final Paint ruler = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float words;   // the size of the buttons' words, as widths() found it (set on them once, in onMeasure: a view that changes its size while it is measured is measured for ever)

        /** the buttons' widths beside the words (each as wide as its own), or in a row {@code room} wide; their words are a little smaller where they have to be */
        private int[] widths(int room, boolean row) {
            int[] w = new int[keys.size()];
            ruler.setTypeface(medium);
            for (float s = Math.min(1f, size + 0.2f); ; s -= 0.05f) {
                int all = 0;
                words = (kind == LISTS ? SafePlan.BUTTON_TEXT_APPS : SafePlan.BUTTON_TEXT) * k * font * s;
                ruler.setTextSize(words);
                for (int i = 0; i < w.length; i++) {
                    w[i] = (int) Math.ceil(ruler.measureText(String.valueOf(keys.get(i).getText()))) + 2 * px(SafePlan.BUTTON_PAD);
                    if (kind == WORKS) w[i] = Math.max(w[i], px(SafePlan.BUTTON_ONE));
                    all += w[i];
                }
                if (!row) return w;
                int[] r = SafePlan.row(w, room, px(SafePlan.BUTTON_GAP));
                if (r != null) return r;
                if (s < 0.4f) { for (int i = 0; i < w.length; i++) w[i] = w[i] * (room - px(SafePlan.BUTTON_GAP) * (w.length - 1)) / all; return w; }
            }
        }

        private int sum(int[] w) { int n = Math.max(0, w.length - 1) * px(SafePlan.BUTTON_GAP); for (int x : w) n += x; return n; }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), room = w - 2 * px(SafePlan.PAD_X), part = room;
            beside = false;
            if (kind != COUNTS && !keys.isEmpty()) {
                wide = widths(room, false);
                int left = room - sum(wide) - px(SafePlan.PAD_X);
                beside = natural(title) <= left && natural(line) <= left * 1.8f;
            }
            if (beside) part = room - sum(wide) - px(SafePlan.PAD_X);
            else if (!keys.isEmpty()) wide = widths(room, true);
            if (kind == COUNTS) part = room - px(SafePlan.RING + SafePlan.PAD_X / 2f);
            title.measure(exactly(part), MeasureSpec.UNSPECIFIED);
            line.measure(exactly(part), MeasureSpec.UNSPECIFIED);
            fill.measure(exactly(room), exactly(Math.max(2, px(SafePlan.FILL_H))));
            ring.measure(exactly(px(SafePlan.RING)), exactly(px(SafePlan.RING)));
            for (Button b : keys) b.setTextSize(TypedValue.COMPLEX_UNIT_PX, words);
            for (int i = 0; i < keys.size(); i++) keys.get(i).measure(exactly(wide[i]), exactly(high()));
            setMeasuredDimension(w, px(SafePlan.PAD_TOP) + head() + (kind == WORKS ? px(SafePlan.PART_GAP + SafePlan.FILL_H) : 0) + (beside || keys.isEmpty() ? 0 : px(SafePlan.PART_GAP) + high()) + px(SafePlan.PAD_FOOT));
        }

        private int text() { return title.getMeasuredHeight() + px(SafePlan.LINE_GAP - 2 * SafePlan.TAIL) + line.getMeasuredHeight(); }

        private int head() { return Math.max(text(), Math.max(beside ? high() : 0, kind == COUNTS ? px(SafePlan.RING) : 0)); }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, pad = px(SafePlan.PAD_X), y = px(SafePlan.PAD_TOP), head = head(), top = y + (head - text()) / 2;
            at(title, pad, top, w);
            at(line, pad, top + title.getMeasuredHeight() + px(SafePlan.LINE_GAP - SafePlan.TAIL), w);
            at(ring, w - pad - ring.getMeasuredWidth(), y + (head - ring.getMeasuredHeight()) / 2, w);
            int x = beside ? w - pad - sum(wide) : pad, row = y + (head - high()) / 2;
            y += head;
            if (kind == WORKS) { y += px(SafePlan.PART_GAP); at(fill, pad, y, w); y += fill.getMeasuredHeight(); }
            if (!beside) row = y + px(SafePlan.PART_GAP);
            for (Button key : keys) { at(key, x, row, w); x += key.getMeasuredWidth() + px(SafePlan.BUTTON_GAP); }
        }

        /** {@code x}: from the side where the words start */
        private void at(View v, int x, int y, int w) {
            int left = rtl ? w - x - v.getMeasuredWidth() : x;
            v.layout(left, y, left + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }

    /** the gold line: it fills while the page works and is never full (SafePlan.filled) */
    private final class Fill extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        long since;

        Fill(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), h = getHeight(), on = Math.max(h, w * SafePlan.filled(SystemClock.uptimeMillis() - since));
            p.setColor(FAINT);
            g.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(GOLD);
            g.drawRoundRect(rtl ? w - on : 0, 0, rtl ? w : on, h, h / 2, h / 2, p);
            postInvalidateDelayed(33);   // drawn only while it is seen
        }
    }

    /** the seconds that are left, in a small ring */
    private final class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private int left, from;

        Ring(Context c) { super(c); t.setTypeface(regular); t.setTextAlign(Paint.Align.CENTER); t.setColor(CREAM); }

        void set(int left, int from, String spoken) { this.left = left; this.from = from; setContentDescription(spoken); setVisibility(left > 0 ? VISIBLE : INVISIBLE); invalidate(); }

        @Override protected void onDraw(Canvas g) {
            float s = SafePlan.RING_STROKE * k, w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s);
            p.setColor(0x2EFFFFFF);
            g.drawCircle(w / 2, h / 2, (w - s) / 2 - k, p);
            p.setColor(GOLD);
            p.setStrokeCap(Paint.Cap.ROUND);
            float a = 360 * SafePlan.ring(left, from);
            g.drawArc(s / 2 + k, s / 2 + k, w - s / 2 - k, h - s / 2 - k, -90, a, false, p);
            t.setTextSize(SafePlan.RING_TEXT * k);
            Paint.FontMetrics m = t.getFontMetrics();
            g.drawText(Digits.of(String.valueOf(left)), w / 2, h / 2 - (m.ascent + m.descent) / 2, t);
        }
    }

    // ---------------------------------------------------------------- the person's apps

    private void row(List<App> apps, View.OnClickListener open) {
        icons++;
        cells.removeAllViews();
        if (apps == null || apps.isEmpty()) return;
        for (App a : apps) {
            Cell v = new Cell(getContext(), a);
            v.setOnClickListener(open);
            cells.addView(v, new LinearLayout.LayoutParams(px(SafePlan.CELL), -1));
        }
        final int mine = icons, size = px(CouchPlan.ICON * CouchPlan.FOCUS);
        final Context app = getContext().getApplicationContext();
        final List<Cell> all = new ArrayList<>();
        for (int i = 0; i < cells.getChildCount(); i++) all.add((Cell) cells.getChildAt(i));
        try {
            new Thread(() -> {
                for (final Cell v : all) {   // one after the other, each for itself: an app whose picture cannot be read keeps its letter
                    if (mine != icons) return;
                    final Bitmap b = icon(app, v.app, size);
                    if (b != null) post(() -> v.icon(b));
                }
            }, "safe-icons").start();
        } catch (OutOfMemoryError | RuntimeException ignored) { }   // no thread to be had: the letters
    }

    /** an app's picture as the home's row draws it */
    private static Bitmap icon(Context c, App a, int size) {
        String face = CouchFaces.face(a.pkg);
        if (face != null) try (InputStream in = c.getAssets().open(CouchFaces.asset(face))) { Bitmap b = BitmapFactory.decodeStream(in); if (b != null) return rounded(b, size); } catch (IOException | RuntimeException | OutOfMemoryError e) { /* its own icon */ }
        try { return GlassArt.appIcon(AppArt.icon(c, a.pkg, a.name, size, false), size); } catch (RuntimeException | LinkageError | OutOfMemoryError e) { return null; }
    }

    /** a face with the row's corners, no larger than it is drawn */
    private static Bitmap rounded(Bitmap b, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(size / (float) b.getWidth(), size / (float) b.getHeight());
        s.setLocalMatrix(m);
        p.setShader(s);
        float r = size * CouchPlan.ICON_RADIUS / (float) CouchPlan.ICON;
        new Canvas(out).drawRoundRect(0, 0, size, size, r, r, p);
        return out;
    }

    /** the glass of the row; the focused app is brought whole into it with the row's own margin */
    private final class Tray extends HorizontalScrollView {
        Tray(Context c) {
            super(c);
            setBackground(box(TRAY, EDGE, CouchPlan.TRAY_RADIUS));
            setClipToOutline(true);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setFocusable(false);
            setLayoutDirection(Dir.layout());
        }

        @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) { return getChildCount() == 0 ? 0 : FavBar.scrollDelta(r.left, r.right, getScrollX(), getWidth(), px(CouchPlan.TRAY_X - CouchPlan.ICON_GAP / 2f), getChildAt(0).getWidth()); }

        @Override protected void onScrollChanged(int l, int t, int ol, int ot) { super.onScrollChanged(l, t, ol, ot); label(); }
    }

    private final class Cell extends View {
        final App app;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF at = new RectF();
        private Bitmap icon;

        Cell(Context c, App a) {
            super(c);
            app = a;
            setTag(a);
            setFocusable(true);
            setContentDescription(a.name);
        }

        void icon(Bitmap b) { icon = b; invalidate(); }

        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }

        @Override protected void onFocusChanged(boolean on, int way, Rect from) {
            super.onFocusChanged(on, way, from);
            float s = on ? CouchPlan.FOCUS : 1f;
            animate().scaleX(s).scaleY(s).translationY(on ? -CouchPlan.LIFT * k : 0).setDuration(CouchPlan.FOCUS_MS).start();
            invalidate();
            SafePage.this.post(SafePage.this::label);
        }

        @Override protected void onDraw(Canvas g) {
            float s = CouchPlan.ICON * k, r = CouchPlan.ICON_RADIUS * k;
            at.set((getWidth() - s) / 2, (getHeight() - s) / 2, (getWidth() + s) / 2, (getHeight() + s) / 2);
            p.setStyle(Paint.Style.FILL);
            if (icon != null) g.drawBitmap(icon, null, at, p);
            else {
                p.setColor(Monogram.fill(false));
                g.drawRoundRect(at, r, r, p);
                p.setColor(Monogram.ink(false));
                p.setTypeface(medium);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(s * Monogram.LETTER);
                Paint.FontMetrics m = p.getFontMetrics();
                g.drawText(Monogram.letter(app.name), at.centerX(), at.centerY() - (m.ascent + m.descent) / 2, p);
            }
            if (!isFocused()) return;
            float w = CouchPlan.RING * k / CouchPlan.FOCUS;
            at.inset(-w / 2, -w / 2);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w);
            p.setColor(CREAM);
            g.drawRoundRect(at, r + w / 2, r + w / 2, p);
        }
    }

    // ---------------------------------------------------------------- the date and the clock

    private final class Face extends View {
        private final Paint words = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface display;
        private final String zone, kept;
        private String time = "", date = "", prayer = "";
        private float big = 1f;
        private Path digits;
        private Bitmap drawn;   // R-1124: the digits as a finished picture, made once a minute by the CPU: a path this large with a shader is cut in triangles by the GPU of Android 8 and 9, and lines cross it
        private final RectF ends = new RectF();   // the digits' own box, from the first one's foot
        private int asks;

        Face(Context c) {
            super(c);
            Typeface d;
            try { d = Typeface.createFromAsset(c.getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); } catch (RuntimeException e) { d = medium; }
            display = d;
            words.setTypeface(regular);
            words.setColor(CREAM);
            words.setTextAlign(Paint.Align.CENTER);
            words.setShadowLayer(12 * k, 0, 2 * k, 0x73000000);
            String f = null;
            try { f = c.getSharedPreferences("config_last", Context.MODE_MULTI_PROCESS).getString("fragment", null); } catch (RuntimeException ignored) { }   // the settings as the home kept them; none: the TV's own zone
            kept = f;
            String[] city = ClockZone.parse(f);
            zone = city == null ? java.util.TimeZone.getDefault().getID() : city[1];
        }

        /** the sheet begins here: the digits keep over it */
        void room(int top) {
            float to = SafePlan.digits(top / k);
            if (to == big && digits != null) return;
            big = to;
            shape();
        }

        private final Runnable tick = this::minute;

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); minute(); }

        @Override protected void onDetachedFromWindow() { removeCallbacks(tick); asks++; super.onDetachedFromWindow(); }

        @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) minute(); else removeCallbacks(tick); }

        private void minute() {
            removeCallbacks(tick);
            long now = System.currentTimeMillis();
            postDelayed(tick, Math.min(10_000, 60_000 - now % 60_000 + 50));   // looked at more often than it changes: a TV sets its clock a moment after it starts
            try {
                Calendar at = ClockZone.at(now, zone);
                String t = ClockText.face(at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE), Digits.clock24(), Digits.latin());
                if (t.equals(time)) return;
                time = t;
                date = Digits.of(CouchDate.line(at, zone, 0, MonthNames.levant(kept), true, S.en()));
                shape();
                prayer();
            } catch (RuntimeException e) { android.util.Log.w("UrTVCrash", "the safe page: no date: " + e.getClass().getName()); }
        }

        /** the next prayer beside the date, from the place this app kept: nobody is asked. None when no place was ever read, or that part of UrTV is off */
        private void prayer() {
            final int mine = ++asks;
            final Context app = getContext().getApplicationContext();
            if (kept == null || PartsHome.offIn(kept, "prayer")) return;
            try {
                new Thread(() -> {
                    String s = null;
                    try { s = sa.urtv.home.tilawah.NowPlaying.keptPrayer(app); } catch (RuntimeException | LinkageError | OutOfMemoryError ignored) { }
                    final String said = s == null ? "" : s;
                    post(() -> { if (mine != asks || said.equals(prayer)) return; prayer = said; say(); });
                }, "safe-prayer").start();
            } catch (OutOfMemoryError | RuntimeException ignored) { }   // the date alone
        }

        private String shown() { return prayer.isEmpty() ? date : date + S.sep() + prayer; }

        private void say() { setContentDescription(shown() + S.sep() + time); invalidate(); }

        /** the digits as outlines, each beside the other: Android measures large text a few px off and spaces Arabic digits as it likes (CouchClock.digits) */
        private void shape() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            p.setTypeface(display);
            p.setTextSize(SafePlan.DIGITS * k * big);
            Path all = new Path(), one = new Path();
            float x = 0;
            for (int i = 0; i < time.length(); i++) {
                one.reset();
                p.getTextPath(time, i, i + 1, x, 0, one);
                all.addPath(one);
                x += p.measureText(time, i, i + 1);
            }
            digits = all;
            all.computeBounds(ends, true);
            float high = SafePlan.DIGITS_H * big * k;
            ink.setShader(new LinearGradient(0, -1.28f * high, 0, 0.24f * high, 0xFFD9B9CF, 0xFFFFFAF2, Shader.TileMode.CLAMP));
            try {
                Bitmap b = ends.isEmpty() ? null : Bitmap.createBitmap((int) Math.ceil(ends.width()) + 4, (int) Math.ceil(ends.height()) + 4, Bitmap.Config.ARGB_8888);
                if (b != null) {
                    Canvas c = new Canvas(b);
                    c.translate(2 - (float) Math.floor(ends.left), 2 - (float) Math.floor(ends.top));
                    c.drawPath(all, ink);
                }
                drawn = b;
            } catch (RuntimeException | OutOfMemoryError e) { drawn = null; }   // no memory for it: the outlines themselves, as before
            say();
        }

        @Override protected void onDraw(Canvas g) {
            float mid = getWidth() / 2f, size = CouchPlan.DATE * k * Math.min(1.25f, font);
            String s = shown();
            words.setTextSize(size);
            float w = words.measureText(s), most = getWidth() * (1 - 2 * SafePlan.EDGE);
            if (w > most) words.setTextSize(size * most / w);
            Paint.FontMetrics m = words.getFontMetrics();
            g.drawText(s, mid, (CouchPlan.DATE_TOP + CouchPlan.DATE / 2f) * k - (m.ascent + m.descent) / 2, words);
            if (digits == null) return;
            float x = mid - ends.centerX(), foot = (SafePlan.DIGITS_TOP + SafePlan.DIGITS_H * big) * k;
            if (drawn != null) { g.drawBitmap(drawn, Math.round(x + (float) Math.floor(ends.left) - 2), Math.round(foot + (float) Math.floor(ends.top) - 2), null); return; }
            g.save();
            g.translate(x, foot);
            g.drawPath(digits, ink);
            g.restore();
        }
    }
}
