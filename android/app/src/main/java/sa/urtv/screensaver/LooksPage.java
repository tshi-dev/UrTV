package sa.urtv.screensaver;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * «أشكال جاهزة» as a whole page (the owner approved the picture, 26 Dec 2026, and test44/presets/back.png on the 29th): the look of now and the earlier ones on top with their own real pictures (LookKeep), under
 * them the seven ready looks (assets/presets/KEY.jpg); the line of the one the focus is on, its picture large beside the list and its photo behind the page (bg-KEY.jpg). Drawn in 1920 x 1080 units, as the
 * picture is. Every row is laid out once, with room for its line: a press only moves rows (translation) and shows (alpha), so nothing else changes its place; the list runs along when it is longer than the
 * page. What a look sets is Prefs'; the page only asks and tells (Pick).
 */
final class LooksPage {
    interface Pick { void on(String key); }

    private static final int LIST_W = 560, SIDE = 96, TOP = 206, PIC_W = 1120, PIC_H = 630, PITCH = 94, PAD = 32, FOOT = 54, HEAD = 64;
    private static final int NOW = 0, WAS = 1, READY = 2;   // what a row is

    private final Activity a;
    private final Prefs prefs;
    private final GlassStyle.Look look;
    private final Executor io;
    private final float k, letters;
    private final boolean calm;     // «الوضع الخفيف»: nothing moves
    private final int block, ink, inkSub;   // the block under the focus and the words on it
    private final Typeface regular, medium;
    /** one row: what it is called, what stands at its far end, its line; {@code key}: the ready look whose photo is behind it (and whose picture stands while it has none of its own); {@code own}: the look itself */
    private static final class Row {
        final int kind;
        final String key, own, name, tag, line;
        Row(int kind, String key, String own, String name, String tag, String line) { this.kind = kind; this.key = key; this.own = own; this.name = name; this.tag = tag; this.line = line; }
    }
    private final List<Row> all = new ArrayList<>();
    private int n, ready;           // how many rows; the first of the ready looks
    private View[] rows, rest, lit;
    private final View[] says = new View[3];   // the two halves of the line under the picture, for each kind of row
    private View head;              // «أشكال جاهزة» over the ready ones
    private int over;               // how far the list has run up
    private boolean guests;         // their eyes: no picture of the family's own home
    private Dialog dialog;
    private Fade photo, picture;
    private int at = -1, pitch, tall;
    private volatile int asked;     // the look whose pictures are wanted now: one that comes after another was asked for is dropped

    private LooksPage(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface regular, Typeface medium) {
        this.a = a; this.prefs = prefs; this.look = look; this.io = io; this.regular = regular; this.medium = medium;
        android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
        k = Math.min(m.widthPixels / 1920f, m.heightPixels / 1080f);
        letters = Math.max(1f, S.letters(a));   // the person's own; the page is in the screen's px, so the settings' fit to a small screen (TextScale) is not asked again
        calm = Motion.lite(a);
        // the block alone says where the focus is, no line round it: a look whose own would be too close to its page has its words' colour as the block
        boolean own = GlassStyle.contrast(look.focus | 0xFF000000, look.base) >= 3;
        block = own ? look.focus | 0xFF000000 : look.text;
        ink = own ? look.onFocus : look.base;
        inkSub = own ? look.onFocusSub : GlassStyle.over((look.base & 0x00FFFFFF) | 0xD9000000, look.text);
    }

    static Dialog open(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface title, Typeface regular, Typeface medium, Pick pick, Pick back) {
        return open(a, prefs, look, io, title, regular, medium, pick, back, "");
    }

    /** {@code pick} gets a ready look's key, {@code back} an earlier look; {@code at}: the ready look the focus begins on; any other word: the one that is on */
    static Dialog open(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface title, Typeface regular, Typeface medium, Pick pick, Pick back, String at) {
        LooksPage p = new LooksPage(a, prefs, look, io, regular, medium);
        p.show(title, pick, back, at);
        return p.dialog;
    }

    private void show(Typeface display, final Pick pick, final Pick back, String on) {
        final Context c = a;
        FrameLayout root = new FrameLayout(c);
        root.setLayoutDirection(Dir.layout());
        root.setBackgroundColor(look.base);
        photo = new Fade(c, ImageView.ScaleType.CENTER_CROP);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View veil = new View(c);
        veil.setBackgroundColor((look.base & 0x00FFFFFF) | (look.light ? 0xD9000000 : 0xAD000000));   // the photos are ours and quiet (look_pictures.py): the quiet names keep 4.5 to 1 on them in every look; a light page needs more
        root.addView(veil, new FrameLayout.LayoutParams(-1, -1));

        String asks = Words.of("وش شكل شاشتك؟");
        TextView title = text(asks, 76, look.text, display);
        title.setSingleLine(true);
        fit(title, Math.min(76, 88 / letters), 1728, 1, 44);   // it is large as it is: larger letters make it a little larger, never into the list
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        put(root, title, 1728, -2, SIDE, 54);

        picture = new Fade(c, ImageView.ScaleType.CENTER_CROP);
        picture.setBackgroundColor(look.panel);
        picture.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(36)); }
        });
        picture.setClipToOutline(true);
        put(root, picture, PIC_W, PIC_H, 1920 - SIDE - PIC_W, TOP);

        FrameLayout hints = new FrameLayout(c);
        says[NOW] = hint("هذا شكل شاشتك الحين", "اختر غيره من القائمة");
        says[WAS] = hint("اضغط اختيار ويرجع مثل ما كان", "وشكلك الحين ينحفظ مكانه");
        says[READY] = hint("اضغط اختيار ويصير شكل شاشتك", "وترجع لشكلك متى ما بغيت");
        for (View v : says) { v.setAlpha(0f); hints.addView(v, new FrameLayout.LayoutParams(-1, -2)); }
        put(root, hints, PIC_W, -2, 1920 - SIDE - PIC_W, TOP + PIC_H + 28);

        fill();
        FrameLayout list = new FrameLayout(c);
        list.setClipChildren(false);
        LinearLayout[] full = new LinearLayout[n];
        for (int i = 0; i < n; i++) { full[i] = full(all.get(i)); full[i].measure(View.MeasureSpec.makeMeasureSpec(px(LIST_W), View.MeasureSpec.EXACTLY), 0); tall = Math.max(tall, full[i].getMeasuredHeight()); }
        pitch = px(PITCH);
        for (int i = 0; i < n; i++) {
            final int row = i;
            final Row it = all.get(i);
            FrameLayout r = new FrameLayout(c);
            rows[i] = r;
            rest[i] = quiet(it);
            lit[i] = full[i];
            r.addView(rest[i], new FrameLayout.LayoutParams(-1, pitch));
            r.addView(full[i], new FrameLayout.LayoutParams(-1, tall));
            r.setFocusable(true);
            r.setContentDescription(Words.of(it.name) + (it.tag.isEmpty() ? "" : S.sep() + Words.of(it.tag)) + ". " + Words.of(it.line));
            if (android.os.Build.VERSION.SDK_INT >= 26) r.setDefaultFocusHighlightEnabled(false);
            r.setOnFocusChangeListener((v, has) -> { if (has) to(row); });
            r.setOnClickListener(v -> { dialog.dismiss(); if (it.kind == READY) pick.on(it.key); else if (it.kind == WAS) back.on(it.own); });
            r.setOnKeyListener((v, code, e) -> {   // the rows lie over each other's room: the list says itself which is next
                boolean down = code == KeyEvent.KEYCODE_DPAD_DOWN, up = code == KeyEvent.KEYCODE_DPAD_UP;
                if (!down && !up) return code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
                int next = row + (down ? 1 : -1);
                if (e.getAction() == KeyEvent.ACTION_DOWN && next >= 0 && next < n) rows[next].requestFocus();
                return true;
            });
            list.addView(r, new FrameLayout.LayoutParams(-1, tall));
        }
        TextView over = text("أشكال جاهزة", 28, look.sub, regular);
        over.setPadding(px(PAD), 0, px(PAD), 0);
        over.setGravity(Dir.start() | Gravity.BOTTOM);
        if (android.os.Build.VERSION.SDK_INT >= 28) over.setAccessibilityHeading(true);
        head = over;
        list.addView(over, new FrameLayout.LayoutParams(-1, px(HEAD)));
        put(root, list, LIST_W, 1080 - TOP, SIDE, TOP);

        dialog = FocusGuard.dialog(new Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen));
        dialog.setContentView(root);
        dialog.setTitle(asks);   // what a screen reader says as it opens
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(look.base));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        if (calm) w.setWindowAnimations(0);
        dialog.setOnDismissListener(d -> { asked = -1; photo.release(); picture.release(); });
        int want = java.util.Arrays.asList(Prefs.PRESETS).indexOf(on), first = want >= 0 ? ready + want : 0;
        photo.put(read(a, "presets/bg-" + all.get(first).key + ".jpg"), false);   // the small photo now: the page never opens on a plain colour
        to(first);
        if (android.os.Build.VERSION.SDK_INT >= 26) rows[first].setFocusedByDefault(true);   // the window's own first focus is the look that is on, whatever Android would take
        rows[first].requestFocus();
        dialog.setOnShowListener(d -> rows[first].requestFocus());   // Android 8 and 9, and one opened by touch: once more when it stands
        dialog.show();
        if (!guests) new Thread(() -> {   // the home kept its picture as the settings came over it: it may be here only now
            try { LookKeep.pictures(a.getApplicationContext(), prefs); } catch (RuntimeException e) { return; }
            a.runOnUiThread(() -> { if (asked == 0 && at == 0) pictures(0, false); });
        }, "looks-pictures").start();
    }

    /** the rows: the look of now, the earlier ones there are (never an empty place), the ready ones */
    private void fill() {
        guests = GuestsMask.on(a);
        long time = System.currentTimeMillis();
        java.util.TimeZone zone = ZoneFix.tvZone();
        List<LookHistory.Was> was = LookKeep.shown(prefs, time);
        String now = LookKeep.now(prefs);
        all.add(new Row(NOW, LookKeep.preset(now), now, "شكلك الحين", "الحالي", LookKeep.about(now)));
        for (int i = 0; i < was.size(); i++) {
            LookHistory.Was w = was.get(i);
            String[] when = LookHistory.when(w.left, time, zone);
            String day = LookHistory.day(w.left, time, zone), ago = when[1].isEmpty() ? when[0] : S.tv(when[0], DigitsText.convert(when[1], DigitsText.isLatin(prefs.digits())));
            boolean named = i >= LookHistory.STAY;   // after the two last each is called by its day, and says which look it is
            all.add(new Row(WAS, LookKeep.preset(w.look), w.look, i == 0 ? "شكلك السابق" : i == 1 ? "اللي قبله" : day.isEmpty() ? "شكل أقدم" : day, named ? LookKeep.name(w.look) : ago, LookKeep.about(w.look)));
        }
        ready = all.size();
        for (int i = 0; i < Prefs.PRESETS.length; i++) all.add(new Row(READY, Prefs.PRESETS[i], null, Prefs.PRESET_NAMES[i], "", prefs.presetAbout(Prefs.PRESETS[i])));
        n = all.size();
        rows = new View[n]; rest = new View[n]; lit = new View[n];
    }

    /** the line under the picture: what OK does, and what then */
    private View hint(String does, String then) {
        LinearLayout h = new LinearLayout(a);
        h.setBaselineAligned(true);
        TextView ok = text(does, 30, look.sub, regular), back = text(then, 30, look.sub, regular);
        back.setGravity(Dir.end());
        fit(ok, 30, PIC_W / 2 - 12, 1, 24);
        fit(back, 30, PIC_W / 2 - 12, 1, 24);
        float same = Math.min(ok.getTextSize(), back.getTextSize());   // one line of two halves: one size
        ok.setTextSize(TypedValue.COMPLEX_UNIT_PX, same);
        back.setTextSize(TypedValue.COMPLEX_UNIT_PX, same);
        h.addView(ok, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f);
        hp.setMarginStart(px(24));
        h.addView(back, hp);
        return h;
    }

    /** the focus on this look: its block and line at once, the rows after it make room, its picture and its photo cross over when they are here */
    private void to(final int i) {
        if (i == at) return;
        final boolean first = at < 0;
        at = i;
        // the list runs up just so far that this row stands whole, with a row before it and one after it in sight
        int room = px(1080 - FOOT - TOP), above = i == 0 ? 0 : pitch, below = i == n - 1 ? 0 : i == ready - 1 ? px(HEAD) + pitch : pitch, y0 = place(i);
        if (i == ready && ready > 0) above += px(HEAD);
        over = Math.max(0, Math.min(Math.max(over, y0 + tall + below - room), y0 - above));
        for (int r = 0; r < n; r++) {
            boolean on = r == i;
            lit[r].setAlpha(on ? 1f : 0f);
            rest[r].setAlpha(on ? 0f : 1f);
            rows[r].setTranslationZ(on ? 1f : 0f);   // over the one that is still moving out of its room (no outline: no shadow)
            float y = place(r) + (r > i ? tall - pitch + px(6) : 0) - over;
            // the last row in sight at either end is faint while there are more behind it; what is behind is not drawn
            float more = on ? 1f : y < -px(8) || y + pitch > room + px(8) ? 0f : r > 0 && y < pitch - px(8) && over > 0 || r < n - 1 && y + 2 * pitch > room + px(8) ? 0.4f : 1f;
            move(rows[r], y, more, first);
        }
        float hy = place(ready) - px(HEAD) + (i < ready ? tall - pitch + px(6) : 0) - over;
        move(head, hy, hy < -px(8) || hy + px(HEAD) > room ? 0f : 1f, first);
        for (int v = 0; v < says.length; v++) says[v].setAlpha(v == all.get(i).kind ? 1f : 0f);
        pictures(i, first);
    }

    /** where a row stands when no row before it is open and the list has not run */
    private int place(int r) { return r * pitch + (r >= ready ? px(HEAD) : 0); }

    private void move(View v, float y, float alpha, boolean first) {
        v.animate().cancel();
        if (first || calm) { v.setTranslationY(y); v.setAlpha(alpha); }
        else if (v.getTranslationY() != y || v.getAlpha() != alpha) v.animate().translationY(y).alpha(alpha).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    private void pictures(final int i, final boolean first) {
        final Row it = all.get(i);
        asked = i;
        io.execute(() -> {
            if (asked != i) return;
            Bitmap mine = it.own == null || guests ? null : LookKeep.load(a, it.own);
            final Bitmap big = mine != null ? mine : it.own == null || guests ? read(a, "presets/" + it.key + ".jpg") : standIn(a, it.own), behind = first ? null : read(a, "presets/bg-" + it.key + ".jpg");
            a.runOnUiThread(() -> {
                if (asked != i) { if (big != null) big.recycle(); if (behind != null) behind.recycle(); return; }
                picture.put(big, !calm);
                if (behind != null) photo.put(behind, !calm);
            });
        });
    }

    /** a row at rest: its name, the one that is on brighter; at the far end when it was left */
    private View quiet(Row it) {
        LinearLayout r = line();
        boolean on = it.kind == NOW;
        name(r, text(it.name, 40, on ? look.text : look.sub, on ? medium : regular), 40, it.tag, look.sub);
        return r;
    }

    /** the row the focus is on: the solid block, its name larger, its line under it */
    private LinearLayout full(Row it) {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(px(PAD), px(14), px(PAD), px(16));
        android.graphics.drawable.GradientDrawable d = GlassPaint.fill(a, block, 0, 0);
        d.setCornerRadius(px(28));
        b.setBackground(d);
        LinearLayout top = line();
        top.setPadding(0, 0, 0, 0);
        name(top, text(it.name, it.kind == READY ? 47 : 42, ink, medium), it.kind == READY ? 47 : 42, it.tag, inkSub);
        b.addView(top, new LinearLayout.LayoutParams(-1, -2));
        TextView s = text(it.line, 30, inkSub, regular);
        fit(s, 30, LIST_W - 2 * PAD, 2, 26);
        if (android.os.Build.VERSION.SDK_INT >= 23) s.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);   // two lines of about one length, never one word alone
        b.addView(s, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    private LinearLayout line() {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(PAD), 0, px(PAD), 0);
        return r;
    }

    private void name(LinearLayout r, TextView t, float size, String end, int endColor) {
        int room = LIST_W - 2 * PAD;
        TextView tag = null;
        if (!end.isEmpty()) {
            tag = text(end, 28, endColor, regular);
            tag.setSingleLine(true);
            tag.measure(0, 0);
            room -= Math.round(tag.getMeasuredWidth() / k) + 24;
        }
        t.setSingleLine(true);
        fit(t, size, room, 1, 30);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (tag != null) r.addView(tag, new LinearLayout.LayoutParams(-2, -2));
    }

    private TextView text(String s, float size, int color, Typeface face) {
        TextView t = new WordsText(a);
        t.setText(Words.of(s));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextDirection(Dir.text());
        t.setGravity(Dir.start());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k * letters);
        return t;
    }

    /** the words' size smaller, never under {@code least}, until they fit in {@code lines} lines of {@code w} units */
    private void fit(TextView t, float size, int w, int lines, float least) {
        float s = size * letters;
        while (true) {
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * k);
            if (lines == 1) { if (t.getPaint().measureText(t.getText().toString()) <= px(w) || s <= least) return; }
            else { t.measure(View.MeasureSpec.makeMeasureSpec(px(w), View.MeasureSpec.EXACTLY), 0); if (t.getLineCount() <= lines || s <= least) return; }
            s = Math.max(least, s - 1);
        }
    }

    private int px(float units) { return Math.round(units * k); }

    private void put(FrameLayout root, View v, int w, int h, int start, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), h < 0 ? h : px(h), Gravity.TOP | Gravity.START);
        p.setMarginStart(px(start));
        p.topMargin = px(top);
        root.addView(v, p);
    }

    /** the picture that stands for an earlier look (LookKeep.standIn); a home with no cards is «تلفزيونك»'s own picture with its photo back where the cards are (a small piece, not a second picture) */
    static Bitmap standIn(Context c, String look) {
        String path = LookKeep.standIn(look);
        if (!LookKeep.NO_CARDS.equals(path)) return read(c, path);
        Bitmap whole = read(c, "presets/tv.jpg"), piece = read(c, path), out = null;
        try {
            if (whole != null && piece != null && (out = whole.copy(Bitmap.Config.RGB_565, true)) != null) new android.graphics.Canvas(out).drawBitmap(piece, LookKeep.NO_CARDS_AT[0], LookKeep.NO_CARDS_AT[1], null);
        } catch (OutOfMemoryError e) { out = null; }
        if (whole != null) whole.recycle();
        if (piece != null) piece.recycle();
        return out != null ? out : read(c, "presets/bg-tv.jpg");   // no room for it: the photo alone, still no cards
    }

    static Bitmap read(Context c, String path) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;   // photos with no clear part: half the memory
        try (InputStream in = c.getAssets().open(path)) { return BitmapFactory.decodeStream(in, null, o); }
        catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    /** two pictures in one place: the new one comes up over the old (alpha only), and the old one is let go */
    static final class Fade extends FrameLayout {
        private ImageView under, over;
        private boolean gone;

        Fade(Context c, ImageView.ScaleType type) {
            super(c);
            under = new ImageView(c); over = new ImageView(c);
            for (ImageView v : new ImageView[] {under, over}) { v.setScaleType(type); addView(v, new LayoutParams(-1, -1)); }
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }

        void put(Bitmap b, boolean soft) {
            if (gone) { if (b != null) b.recycle(); return; }
            over.animate().cancel();
            over.setAlpha(1f);
            ImageView was = over;
            over = under; under = was;
            drop(over);                       // the one before the one that shows
            over.setImageBitmap(b);
            over.setTranslationZ(1f); under.setTranslationZ(0f);
            if (!soft || under.getDrawable() == null) { drop(under); return; }
            over.setAlpha(0f);
            final ImageView old = under;
            over.animate().alpha(1f).setDuration(Motion.MS).setInterpolator(Motion.ease()).withEndAction(() -> { if (old == under) drop(old); }).start();
        }

        void release() { gone = true; over.animate().cancel(); drop(over); drop(under); }

        private static void drop(ImageView v) {
            android.graphics.drawable.Drawable d = v.getDrawable();
            v.setImageDrawable(null);
            if (d instanceof android.graphics.drawable.BitmapDrawable && ((android.graphics.drawable.BitmapDrawable) d).getBitmap() != null) ((android.graphics.drawable.BitmapDrawable) d).getBitmap().recycle();
        }
    }
}
