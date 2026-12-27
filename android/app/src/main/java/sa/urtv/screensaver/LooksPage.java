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
import java.util.concurrent.Executor;

/**
 * «أشكال جاهزة» as a whole page (the owner approved the picture, 26 Dec 2026): the seven looks in one list by name, the line of the one the focus is on, its picture large
 * beside the list (assets/presets/KEY.jpg) and its photo behind the page (bg-KEY.jpg). Drawn in 1920 x 1080 units, as the picture is. Every row is laid out once, with room
 * for its line: a press only moves rows (translation) and shows (alpha), so nothing else changes its place. What a look sets is Prefs'; the page only asks and tells (Pick).
 */
final class LooksPage {
    interface Pick { void on(String key); }

    private static final int LIST_W = 560, SIDE = 96, TOP = 206, PIC_W = 1120, PIC_H = 630, PITCH = 96, PAD = 32, FOOT = 54;

    private final Activity a;
    private final Prefs prefs;
    private final GlassStyle.Look look;
    private final Executor io;
    private final float k, letters;
    private final boolean calm;     // «الوضع الخفيف»: nothing moves
    private final int block, ink, inkSub;   // the block under the focus and the words on it
    private final Typeface regular, medium;
    private final int n = Prefs.PRESETS.length;
    private final View[] rows = new View[n], rest = new View[n], lit = new View[n];
    private Dialog dialog;
    private Fade photo, picture;
    private int at = -1, pitch, tall;
    private volatile int asked;     // the look whose pictures are wanted now: one that comes after another was asked for is dropped

    private LooksPage(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface regular, Typeface medium) {
        this.a = a; this.prefs = prefs; this.look = look; this.io = io; this.regular = regular; this.medium = medium;
        android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
        k = Math.min(m.widthPixels / 1920f, m.heightPixels / 1080f);
        letters = Math.max(1f, a.getApplicationContext().getResources().getConfiguration().fontScale);   // the person's own; the page is in the screen's px, so the settings' fit to a small screen (TextScale) is not asked again
        calm = Motion.lite(a);
        // the block alone says where the focus is, no line round it: a look whose own is close to its page («رملي» light, «بسيط» dark: they draw a ring) has its words' colour as the block
        boolean own = GlassStyle.contrast(look.focus | 0xFF000000, look.base) >= 3;
        block = own ? look.focus | 0xFF000000 : look.text;
        ink = own ? look.onFocus : look.base;
        inkSub = own ? look.onFocusSub : GlassStyle.over((look.base & 0x00FFFFFF) | 0xD9000000, look.text);
    }

    static Dialog open(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface title, Typeface regular, Typeface medium, Pick pick) {
        return open(a, prefs, look, io, title, regular, medium, pick, "");
    }

    /** {@code at}: the look the focus begins on; any other word: the one that is on */
    static Dialog open(Activity a, Prefs prefs, GlassStyle.Look look, Executor io, Typeface title, Typeface regular, Typeface medium, Pick pick, String at) {
        LooksPage p = new LooksPage(a, prefs, look, io, regular, medium);
        p.show(title, pick, at);
        return p.dialog;
    }

    private void show(Typeface display, final Pick pick, String on) {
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

        LinearLayout hints = new LinearLayout(c);
        hints.setBaselineAligned(true);
        TextView ok = text(Words.of("اضغط اختيار ويصير شكل شاشتك"), 30, look.sub, regular), back = text(Words.of("وترجع لشكلك متى ما بغيت"), 30, look.sub, regular);
        back.setGravity(Dir.end());
        fit(ok, 30, PIC_W / 2 - 12, 1, 24);
        fit(back, 30, PIC_W / 2 - 12, 1, 24);
        float same = Math.min(ok.getTextSize(), back.getTextSize());   // one line of two halves: one size
        ok.setTextSize(TypedValue.COMPLEX_UNIT_PX, same);
        back.setTextSize(TypedValue.COMPLEX_UNIT_PX, same);
        hints.addView(ok, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f);
        hp.setMarginStart(px(24));
        hints.addView(back, hp);
        put(root, hints, PIC_W, -2, 1920 - SIDE - PIC_W, TOP + PIC_H + 28);

        FrameLayout list = new FrameLayout(c);
        list.setClipChildren(false);
        final String now = prefs.preset();
        LinearLayout[] full = new LinearLayout[n];
        for (int i = 0; i < n; i++) { full[i] = full(i, Prefs.PRESETS[i].equals(now)); full[i].measure(View.MeasureSpec.makeMeasureSpec(px(LIST_W), View.MeasureSpec.EXACTLY), 0); tall = Math.max(tall, full[i].getMeasuredHeight()); }
        pitch = Math.min(px(PITCH), (px(1080 - FOOT - TOP) - tall) / (n - 1));   // large letters: the rows closer, all seven still whole on the page
        for (int i = 0; i < n; i++) {
            final int row = i;
            FrameLayout r = new FrameLayout(c);
            rows[i] = r;
            rest[i] = quiet(i, Prefs.PRESETS[i].equals(now));
            lit[i] = full[i];
            r.addView(rest[i], new FrameLayout.LayoutParams(-1, px(PITCH)));
            r.addView(full[i], new FrameLayout.LayoutParams(-1, tall));
            r.setFocusable(true);
            r.setContentDescription(says(i, Prefs.PRESETS[i].equals(now)));
            if (android.os.Build.VERSION.SDK_INT >= 26) r.setDefaultFocusHighlightEnabled(false);
            r.setOnFocusChangeListener((v, has) -> { if (has) to(row); });
            r.setOnClickListener(v -> { dialog.dismiss(); pick.on(Prefs.PRESETS[row]); });
            r.setOnKeyListener((v, code, e) -> {   // the rows lie over each other's room: the list says itself which is next
                boolean down = code == KeyEvent.KEYCODE_DPAD_DOWN, up = code == KeyEvent.KEYCODE_DPAD_UP;
                if (!down && !up) return code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
                int next = row + (down ? 1 : -1);
                if (e.getAction() == KeyEvent.ACTION_DOWN && next >= 0 && next < n) rows[next].requestFocus();
                return true;
            });
            list.addView(r, new FrameLayout.LayoutParams(-1, tall));
        }
        put(root, list, LIST_W, 1080 - TOP, SIDE, TOP);

        dialog = FocusGuard.dialog(new Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen));
        dialog.setContentView(root);
        dialog.setTitle(asks);   // what a screen reader says as it opens
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(look.base));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        if (calm) w.setWindowAnimations(0);
        dialog.setOnDismissListener(d -> { asked = -1; photo.release(); picture.release(); });
        int want = java.util.Arrays.asList(Prefs.PRESETS).indexOf(on), first = want >= 0 ? want : Math.max(0, java.util.Arrays.asList(Prefs.PRESETS).indexOf(now));
        photo.put(read(a, "presets/bg-" + Prefs.PRESETS[first] + ".jpg"), false);   // the small photo now: the page never opens on a plain colour
        to(first);
        if (android.os.Build.VERSION.SDK_INT >= 26) rows[first].setFocusedByDefault(true);   // the window's own first focus is the look that is on, not the first row
        rows[first].requestFocus();
        dialog.setOnShowListener(d -> rows[first].requestFocus());   // Android 8 and 9, and one opened by touch: once more when it stands
        dialog.show();
    }

    /** the focus on this look: its block and line at once, the rows after it make room, its picture and its photo cross over when they are here */
    private void to(final int i) {
        if (i == at) return;
        final boolean first = at < 0;
        at = i;
        for (int r = 0; r < n; r++) {
            boolean on = r == i;
            lit[r].setAlpha(on ? 1f : 0f);
            rest[r].setAlpha(on ? 0f : 1f);
            rows[r].setTranslationZ(on ? 1f : 0f);   // over the one that is still moving out of its room (no outline: no shadow)
            float y = r * pitch + (r > i ? tall - pitch + px(6) : 0);
            rows[r].animate().cancel();
            if (first || calm) rows[r].setTranslationY(y);
            else if (rows[r].getTranslationY() != y) rows[r].animate().translationY(y).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
        }
        final String key = Prefs.PRESETS[i];
        asked = i;
        io.execute(() -> {
            if (asked != i) return;
            final Bitmap big = read(a, "presets/" + key + ".jpg"), behind = first ? null : read(a, "presets/bg-" + key + ".jpg");
            a.runOnUiThread(() -> {
                if (asked != i) { if (big != null) big.recycle(); if (behind != null) behind.recycle(); return; }
                picture.put(big, !calm);
                if (behind != null) photo.put(behind, !calm);
            });
        });
    }

    /** a look at rest: its name, brighter with «الحالي» when it is the one on */
    private View quiet(int i, boolean now) {
        LinearLayout r = line();
        TextView t = text(Prefs.PRESET_NAMES[i], 40, now ? look.text : look.sub, now ? medium : regular);
        name(r, t, 40, now ? look.sub : 0);
        return r;
    }

    /** the look the focus is on: the solid block, its name larger, its line under it */
    private LinearLayout full(int i, boolean now) {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(px(PAD), px(14), px(PAD), px(16));
        android.graphics.drawable.GradientDrawable d = GlassPaint.fill(a, block, 0, 0);
        d.setCornerRadius(px(28));
        b.setBackground(d);
        LinearLayout top = line();
        top.setPadding(0, 0, 0, 0);
        name(top, text(Prefs.PRESET_NAMES[i], 47, ink, medium), 47, now ? inkSub : 0);
        b.addView(top, new LinearLayout.LayoutParams(-1, -2));
        TextView s = text(prefs.presetAbout(Prefs.PRESETS[i]), 30, inkSub, regular);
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

    private void name(LinearLayout r, TextView t, float size, int nowColor) {
        int room = LIST_W - 2 * PAD;
        TextView tag = null;
        if (nowColor != 0) {
            tag = text(Words.of("الحالي"), 28, nowColor, medium);
            tag.setSingleLine(true);
            tag.measure(0, 0);
            room -= Math.round(tag.getMeasuredWidth() / k) + 24;
        }
        t.setSingleLine(true);
        fit(t, size, room, 1, 30);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (tag != null) r.addView(tag, new LinearLayout.LayoutParams(-2, -2));
    }

    private String says(int i, boolean now) {
        return Words.of(Prefs.PRESET_NAMES[i]) + (now ? S.sep() + Words.of("الحالي") : "") + ". " + Words.of(prefs.presetAbout(Prefs.PRESETS[i]));
    }

    private TextView text(String s, float size, int color, Typeface face) {
        TextView t = new TextView(a);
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

    private static Bitmap read(Context c, String path) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;   // photos with no clear part: half the memory
        try (InputStream in = c.getAssets().open(path)) { return BitmapFactory.decodeStream(in, null, o); }
        catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    /** two pictures in one place: the new one comes up over the old (alpha only), and the old one is let go */
    private static final class Fade extends FrameLayout {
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
