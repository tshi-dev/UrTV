package sa.urtv.screensaver;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * 4.4 «شاشتك»: one place for the home and the screensaver (the owner approved its three pictures, 27 Dec 2026: test44/settings45). Two doors, each with its real screen; in a room six or seven rows at the
 * start side, the screen large beside them, and under it the choices of the row in hand as pictures, with one plain line. The rare rows are behind the last picture, «خيارات أكثر».
 * What is in which room and where each key goes is ScreenRooms' table; the choices are RoomChoices'; every row's value and what it does stay SettingsActivity's (Host): this only draws and asks.
 * Drawn in 1920 x 1080 units over the whole screen. Every place is laid out once: a choice changes colours and pictures, never a size or a place. The pictures are read small, on the pictures'
 * thread. The large screen of the screensaver is the page itself, live, once the focus rests; on a weak TV («الوضع الخفيف») it is a still picture and no page runs.
 */
final class ScreenPage {
    /** the settings behind this page: a row by its FocusKey */
    interface Host {
        boolean has(String key);      // the row is here on this TV now
        String title(String key);     // as its row says it (its count too)
        String value(String key);     // what is set now, "" for none
        void run(String key);         // what OK on the row does
    }

    static final int EDGE = 110, ROW_W = 560, ROW_H = 92, PITCH = 106, TOP = 190, STAGE_W = 1090, STAGE_H = 612, LINE_Y = 820, STRIP_Y = 880, PIC_H = 118, SHOWN = 6;
    private static final long REST = 140, PAGE_REST = 550, STRIP_REST = 90;

    private final SettingsActivity a;
    private final Prefs prefs;
    private final Executor io;
    private final Host host;
    private final Typeface display, regular, medium;
    private final boolean calm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float k, letters;
    private GlassStyle.Look look;
    private int block, ink, inkSub, rest, lit;

    private Dialog dialog;
    private volatile boolean closed;
    private FrameLayout root, doors, room, rowsBox, moreBox, strip, stage;
    private LooksPage.Fade photo, big;
    private TextView title, line;
    private WebView web;
    private String webUrl = "";

    // where the person is
    private int mode = ScreenRooms.DOORS, at;
    private String roomKey = ScreenRooms.HOME;
    private int row;                                   // the room's row in hand
    private List<ScreenRooms.Row> rows = new ArrayList<>();
    private List<String> rare = new ArrayList<>();
    private List<RoomChoices.Choice> choices = new ArrayList<>();
    private int doorCount = 2;
    private int asked;                                 // the large screen's last question: a picture that comes later than another question is dropped
    private String shown = "";                         // what the large screen shows

    private ScreenPage(SettingsActivity a, Prefs prefs, Executor io, Host host, Typeface display, Typeface regular, Typeface medium) {
        this.a = a; this.prefs = prefs; this.io = io; this.host = host; this.display = display; this.regular = regular; this.medium = medium;
        android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
        k = Math.min(m.widthPixels / 1920f, m.heightPixels / 1080f);
        letters = Math.min(1.3f, Math.max(1f, S.letters(a)));
        calm = Motion.lite(a);
    }

    /** {@code room}: a room to stand in (null: the two doors), {@code want}: the settings' row the focus is to be on (null: the room's first) */
    static ScreenPage open(SettingsActivity a, Prefs prefs, Executor io, Host host, Typeface display, Typeface regular, Typeface medium, String room, String want) {
        ScreenPage p = new ScreenPage(a, prefs, io, host, display, regular, medium);
        p.show(room, want);
        return p;
    }

    boolean showing() { return dialog != null && dialog.isShowing(); }
    void close() { if (dialog != null) dialog.dismiss(); }

    /** the settings leave the front (Home, the screensaver, another app): the page stops at once and is let go; it comes back with the focus */
    void onPause() {
        WebView w = web;
        if (w != null) w.onPause();
        dropWeb();
    }

    private void show(String to, String want) {
        dialog = FocusGuard.dialog(new Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen) {
            @Override public void onBackPressed() { key(ScreenRooms.BACK); }
        });
        Window w = dialog.getWindow();
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        w.setWindowAnimations(0);
        dialog.setTitle(Words.of("شاشتك"));
        build();
        if (to != null || doorCount == 1) enter(doorCount == 1 ? ScreenRooms.HOME : to, want); else go(ScreenRooms.DOORS, 0);
        dialog.setOnShowListener(d -> focus());
        dialog.setOnDismissListener(d -> { closed = true; a.sitSeen(); h.removeCallbacksAndMessages(null); asked++; dropWeb(); letGo(); SMALL.evictAll(); });
        dialog.show();
    }

    private void letGo() { photo.release(); big.release(); for (LooksPage.Fade f : doorPics) if (f != null) f.release(); }

    /** the whole page in the look of now: made when it opens, and again when the look changed under it */
    private void build() {
        look = a.look;
        boolean own = GlassStyle.contrast(look.focus | 0xFF000000, look.base) >= 3;   // as LooksPage: the block alone says where the focus is
        block = own ? look.focus | 0xFF000000 : look.text;
        ink = own ? look.onFocus : look.base;
        inkSub = own ? look.onFocusSub : GlassStyle.over((look.base & 0x00FFFFFF) | 0xD9000000, look.text);
        rest = look.light ? 0x8CFFFFFF : 0x1FFFFFFF;
        lit = look.light ? 0xD9FFFFFF : 0x47FFFFFF;
        doorCount = prefs.partOff(Parts.SAVER) ? 1 : 2;

        root = new FrameLayout(a);
        root.setLayoutDirection(Dir.layout());
        root.setBackgroundColor(look.base);
        photo = new LooksPage.Fade(a, ImageView.ScaleType.CENTER_CROP);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        final LooksPage.Fade behind = photo;
        final String its = "presets/bg-" + prefs.preset() + ".jpg";
        io.execute(() -> { final Bitmap b = LooksPage.read(a, its); a.runOnUiThread(() -> behind.put(b, false)); });   // let go meanwhile: Fade drops it
        View veil = new View(a);
        veil.setBackgroundColor((look.base & 0x00FFFFFF) | (look.light ? 0xD9000000 : 0xAD000000));
        root.addView(veil, new FrameLayout.LayoutParams(-1, -1));

        doors = layer();
        put(doors, one("شاشتك", 76, look.text, display, 1700, 44), 1700, -2, EDGE, 58);
        put(doors, one("وش ودك تغيّر؟", 32, look.sub, regular, 1700, 26), 1700, -2, EDGE, 160);
        doorViews[1] = null;
        doorPics[1] = null;
        door(0, "الشاشة الرئيسية", "الشكل والبطاقات والساعة والتطبيقات");
        if (doorCount > 1) door(1, "شاشة التوقف", "التصميم والصور والساعة والآية");

        room = layer();
        title = one("", 76, look.text, display, 1700, 44);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        put(room, title, 1700, -2, EDGE, 58);
        rowsBox = new FrameLayout(a);
        rowsBox.setClipChildren(false);
        put(room, rowsBox, ROW_W, PITCH * (SHOWN + 1), EDGE, TOP);
        moreBox = new FrameLayout(a);
        FrameLayout window = new FrameLayout(a);   // the rare rows go on under this edge
        window.addView(moreBox, new FrameLayout.LayoutParams(-1, -2));
        window.setClipBounds(new android.graphics.Rect(0, 0, px(ROW_W), px(PITCH * (SHOWN + 2) - 14)));   // the room does not cut what leaves it, and the first row went over the heading
        put(room, window, ROW_W, PITCH * (SHOWN + 2) - 14, EDGE, TOP);

        stage = new FrameLayout(a);
        stage.setBackgroundColor(look.light ? 0x66FFFFFF : 0x33000000);
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        round(stage, 36);
        big = new LooksPage.Fade(a, ImageView.ScaleType.CENTER_CROP);
        stage.addView(big, new FrameLayout.LayoutParams(-1, -1));
        put(room, stage, STAGE_W, STAGE_H, EDGE + ROW_W + 50, TOP);
        line = one("", 29, look.text, regular, STAGE_W, 22);
        line.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        put(room, line, STAGE_W, 62, EDGE + ROW_W + 50, LINE_Y - 4);   // R-1254: as high as the largest letters, its middle where it was
        strip = new FrameLayout(a);
        strip.setClipChildren(false);
        put(room, strip, STAGE_W, 190, EDGE + ROW_W + 50, STRIP_Y - 10);

        dialog.setContentView(root);
        dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(look.base));
        root.getViewTreeObserver().addOnWindowFocusChangeListener(has -> {   // a box or another screen over this one: no page runs under it
            h.removeCallbacks(away);
            if (has) { if (mode != ScreenRooms.DOORS && web == null) screen(REST); }
            else h.postDelayed(away, 300);
        });
        doorPictures();
    }

    private final Runnable away = this::dropWeb;

    private FrameLayout layer() {
        FrameLayout f = new FrameLayout(a);
        f.setClipChildren(false);
        root.addView(f, new FrameLayout.LayoutParams(-1, -1));
        return f;
    }

    // ---- the two doors

    private final View[] doorViews = new View[2];
    private final LooksPage.Fade[] doorPics = new LooksPage.Fade[2];

    private void door(final int i, String name, String says) {
        FrameLayout d = new FrameLayout(a);
        LooksPage.Fade pic = new LooksPage.Fade(a, ImageView.ScaleType.CENTER_CROP);
        pic.setBackgroundColor(rest);
        round(pic, 36);
        doorPics[i] = pic;
        put(d, pic, 774, 435, 28, 28);
        TextView n = one(name, 50, look.text, display, 774, 34), s = one(says, 29, look.sub, regular, 774, 24);
        put(d, n, 774, -2, 28, 478);
        put(d, s, 774, -2, 28, 556);
        focusable(d, says(name, says), 44, rest, () -> tap(ScreenRooms.DOORS, i), has -> { n.setTextColor(has ? ink : look.text); s.setTextColor(has ? inkSub : look.sub); });
        doorViews[i] = d;
        put(doors, d, 830, 640, EDGE + i * 870, 262);
    }

    /** the home as it was last seen, and the screensaver's design */
    private void doorPictures() {
        final LooksPage.Fade[] to = doorPics.clone();
        final int w = Math.round(774 * k);
        io.execute(() -> {
            final Bitmap one = home(), two = doorCount > 1 ? ScreenSketch.read(a, "savers/" + prefs.design() + ".jpg", w) : null;
            a.runOnUiThread(() -> { to[0].put(one, false); if (to[1] != null) to[1].put(two, false); });
        });
    }

    /** the real home, its own last picture; before there is one, the look's picture, or, when the person changed parts of it, the home drawn as it is set */
    private Bitmap home() {
        Bitmap b = TvosHub.homePicture(a.getApplicationContext(), prefs.previousLookAt());
        if (b != null) return b;
        return prefs.presetChanged().isEmpty() ? ScreenSketch.read(a, "presets/" + prefs.preset() + ".jpg", Math.round(STAGE_W * k)) : drawn(RoomChoices.spec(a, prefs), Math.round(STAGE_W * k));
    }

    private Bitmap drawn(ScreenSketch.Spec s, int w) { return ScreenSketch.draw(a, w, s, display, medium); }

    // ---- a room

    private final List<View> rowViews = new ArrayList<>(), moreViews = new ArrayList<>(), tileViews = new ArrayList<>();
    private final List<Runnable> paint = new ArrayList<>();   // the pictures under the screen: their colours by what is on

    /** into a room, on the row the settings' row {@code want} is in */
    private void enter(String to, String want) {
        if ("زجاج البطاقات".equals(want) && room()) want = "شكل الشاشة";   // one place for the look's choices, the glass among them
        ScreenRooms.Spot s = want == null ? null : ScreenRooms.find(want, to);
        roomKey = s != null && (doorCount > 1 || ScreenRooms.HOME.equals(s.row.room)) ? s.row.room : to;
        rows = new ArrayList<>();
        for (ScreenRooms.Row r : ScreenRooms.of(roomKey)) if (here(r)) rows.add(r);
        row = 0;
        if (s != null) for (int i = 0; i < rows.size(); i++) if (rows.get(i) == s.row) row = i;
        shown = "";
        dropWeb();
        fillRows();
        choices();
        if (s == null || rows.isEmpty() || rows.get(row) != s.row) { go(ScreenRooms.LIST, row); return; }
        if (s.more) {
            group = SettingsHub.groupOf(want);
            int i = rare(s.row).indexOf(want);
            if (i >= 0) { go(ScreenRooms.MORE, i); return; }
        }
        for (int i = 0; s.tile >= 0 && i < choices.size(); i++) if (want.equals(choices.get(i).opens)) { go(ScreenRooms.STRIP, i); return; }
        go(ScreenRooms.LIST, row);
    }

    /** «رَحب» is on: its own choices stand where the cards' glass alone does in the other looks */
    private boolean room() { return OneLook.KEY.equals(prefs.homeLayout()); }

    private boolean here(ScreenRooms.Row r) {
        if (room() && "glass".equals(r.id)) return false;
        if (host.has(r.main)) return true;
        for (String t : r.tiles) if (host.has(t)) return true;
        for (String m : r.more) if (host.has(m)) return true;
        return false;
    }

    private List<String> rare(ScreenRooms.Row r) {
        return ScreenRooms.rare(r, group, host::has);
    }

    /** 4.5 the rare rows of one job are one row (SettingsHub.GROUPS): its own list in the same place, null for the list it is in; the focus on {@code on}, else on the first */
    private String group;
    private void page(String to, String on) {
        group = to;
        rare = rare(rows.get(row));
        fillMore();
        title.setText("");
        go(ScreenRooms.MORE, Math.max(0, rare.indexOf(on)));
    }

    private void fillRows() {
        rowsBox.removeAllViews();
        rowViews.clear();
        for (int i = 0; i < rows.size(); i++) {
            final int n = i;
            View v = rowView(rows.get(i).name, value(rows.get(i)), () -> tap(ScreenRooms.LIST, n));
            rowViews.add(v);
            put(rowsBox, v, ROW_W, ROW_H, 0, i * PITCH);
        }
    }

    private void fillMore() {
        moreBox.removeAllViews();
        moreViews.clear();
        for (int i = 0; i < rare.size(); i++) {
            final int n = i;
            View v = rowView(host.title(rare.get(i)), host.value(rare.get(i)), () -> tap(ScreenRooms.MORE, n));
            moreViews.add(v);
            put(moreBox, v, ROW_W, ROW_H, 0, i * PITCH);
        }
        moreBox.getLayoutParams().height = px(Math.max(1, rare.size()) * PITCH);   // its whole length: measured by its window alone, the rows past the eighth were cut off
        moreBox.requestLayout();
    }

    /** what a room's row says is set in it */
    private String value(ScreenRooms.Row r) {
        switch (r.id) {
            case "cards": { int n = 0; for (String p : prefs.homePanels()) if (!"none".equals(p)) n++; return SettingsActivity.conv(TvosHub.cards(n, String.valueOf(n))); }
            case "photos": return host.value("صور شاشة التوقف");
            case "around": return host.value("المحتوى");
            case "ayah": return Words.of(prefs.saverAyah() ? "تظهر" : "مخفية");
            case "colors": return SettingsActivity.conv(Prefs.appearanceLabel(prefs.appearance()));
            case "room": return SettingsActivity.conv(prefs.roomSaid("cards").equals(OneLook.SAID[0][0]) ? "بطاقات ظاهرة" : "بطاقات مخفية");
            case "look": return SettingsActivity.conv(Prefs.presetName(prefs.preset()));
            default: return host.value(r.main);
        }
    }

    /** a value's first words: the rest of it is in the line under the screen */
    static String brief(String v) {
        int end = v.length();
        for (String cut : new String[] {"، ", ", ", " ("}) { int i = v.indexOf(cut); if (i > 0) end = Math.min(end, i); }
        return v.substring(0, end);
    }

    private static final class RowTag { TextView value; }

    private View rowView(String name, String value, Runnable ok) {
        FrameLayout r = new FrameLayout(a);
        TextView n = one(name, 34, look.text, medium, ROW_W - 64, 24), v = text("", 28, look.sub, regular);
        LinearLayout l = new LinearLayout(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(px(32), 0, px(32), 0);
        l.addView(n, new LinearLayout.LayoutParams(-2, -2));
        v.setSingleLine(true);
        v.setGravity(Dir.end());
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(0, -2, 1f);
        vp.setMarginStart(px(24));
        l.addView(v, vp);
        r.addView(l, new FrameLayout.LayoutParams(-1, -1));
        RowTag tag = new RowTag();
        tag.value = v;
        r.setTag(tag);
        n.measure(0, 0);
        v.setTag(px(ROW_W - 64 - 24) - n.getMeasuredWidth());   // the room there is beside the name
        put(v, value);
        focusable(r, says(name, value), 28, rest, ok, has -> { n.setTextColor(has ? ink : look.text); v.setTextColor(has ? inkSub : look.sub); });
        return r;
    }

    /** a row's value beside its name, smaller to fit; one with no room there is only in the line under the screen */
    private void put(TextView v, String value) {
        String s = brief(value);
        int room = (Integer) v.getTag();
        float size = 28 * letters;
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        while (v.getPaint().measureText(s) > room && size > 22) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, --size * k);
        v.setText(v.getPaint().measureText(s) > room ? "" : s);
    }

    /** the pictures of the row in hand; the ones already here stay when only what is on changed */
    private void choices() { choices(false); }

    /** {@code later}: the focus is passing over the rows: the pictures are made once it rests, the words are here at once */
    private void choices(boolean later) {
        h.removeCallbacks(fillStrip);
        List<RoomChoices.Choice> now = rows.isEmpty() ? new ArrayList<>() : RoomChoices.of(a, prefs, host, rows.get(row));
        boolean same = now.size() == choices.size() && tileViews.size() == now.size() && !rows.isEmpty() && strip.getTag() == rows.get(row);
        for (int i = 0; same && i < now.size(); i++) same = now.get(i).name.equals(choices.get(i).name) && key(now.get(i)).equals(key(choices.get(i)));
        choices = now;
        if (same) { for (Runnable r : paint) r.run(); return; }
        strip.setTag(rows.isEmpty() ? null : rows.get(row));
        if (later) { tileViews.clear(); paint.clear(); h.postDelayed(fillStrip, STRIP_REST); } else fillStrip();
    }

    private final Runnable fillStrip = this::fillStrip;

    private void fillStrip() {
        h.removeCallbacks(fillStrip);
        boolean had = strip.hasFocus();
        strip.removeAllViews();
        strip.setTranslationX(0);
        tileViews.clear();
        paint.clear();
        int w = tileW();
        for (int i = 0; i < choices.size(); i++) {
            View t = tile(i, w);
            tileViews.add(t);
            put(strip, t, w + 20, 176 + Math.round((letters - 1f) * 47), i * (w + 20) - 10, 0);   // R-1254: the tail of a large name was cut
        }
        if (had && mode == ScreenRooms.STRIP && !tileViews.isEmpty()) { at = Math.min(at, tileViews.size() - 1); slide(); tileViews.get(at).requestFocus(); }
        else if (had && mode == ScreenRooms.STRIP) go(ScreenRooms.LIST, row);   // its last picture went: the focus back on the row
    }

    private static String key(RoomChoices.Choice c) { return c.pic + "|" + (c.sketch == null ? "" : c.sketch.key()) + "|" + c.word + "|" + c.icon; }

    /** the approved pictures: 222 wide in the home's room, 202 in the screensaver's; the five choices of «شكل الشاشة» side by side under the picture, none past the screen's edge */
    private int tileW() { return ScreenRooms.HOME.equals(roomKey) && !(row < rows.size() && "room".equals(rows.get(row).id)) ? 222 : 202; }

    private View tile(final int i, int w) {
        RoomChoices.Choice c = choices.get(i);
        FrameLayout t = new FrameLayout(a);
        FrameLayout pic = new FrameLayout(a);
        pic.setBackgroundColor(rest);
        round(pic, 20);
        ImageView p = new ImageView(a);
        p.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(p, new FrameLayout.LayoutParams(-1, -1));
        ImageView mark = null; TextView word = null;   // on the block, with no picture behind them, they take the ink
        if (c.icon != 0) {
            if (c.pic != null) p.setColorFilter(0x8C000000);
            ImageView ic = new ImageView(a);
            ic.setImageDrawable(a.getDrawable(c.icon).mutate());
            ic.setColorFilter(c.pic != null ? 0xFFFFFFFF : look.text);
            if (c.pic == null) mark = ic;
            pic.addView(ic, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        }
        if (c.word != null) {
            if (c.pic != null) p.setColorFilter(0x8C000000);
            TextView big = one(c.word, 64, c.pic != null ? 0xFFFFFFFF : look.text, display, w - 24, 26);
            big.setGravity(Gravity.CENTER);
            if (c.pic == null) word = big;
            pic.addView(big, new FrameLayout.LayoutParams(-1, -1));
        }
        put(t, pic, w, PIC_H, 10, 10);
        TextView n = one(c.name, 25, look.sub, regular, w + 10, 19);
        n.setGravity(Gravity.CENTER_HORIZONTAL);
        put(t, n, w + 10, -2, 5, 10 + PIC_H + 4);
        final boolean[] in = {false};
        final ImageView sign = mark;
        final TextView said = word;
        Runnable colours = () -> {
            boolean on = choices.size() > i && choices.get(i).now;
            pic.setAlpha(in[0] || on ? 1f : 0.72f);
            n.setTextColor(in[0] ? ink : on ? look.text : look.sub);
            if (sign != null) sign.setColorFilter(in[0] ? ink : look.text);
            if (said != null) said.setTextColor(in[0] ? ink : look.text);
            n.setTypeface(in[0] || on ? medium : regular);
            t.setContentDescription(says(c.name, (on ? Words.of("الحالي") + ". " : "") + SettingsActivity.conv(c.line)));
        };
        paint.add(colours);
        focusable(t, "", 28, 0, () -> tap(ScreenRooms.STRIP, i), has -> { in[0] = has; colours.run(); });
        colours.run();
        small(p, c, w);
        return t;
    }

    /** the small pictures already made (about 90 KB each), kept while the page is open */
    private static final LruCache<String, Bitmap> SMALL = new LruCache<String, Bitmap>(5 * 1024 * 1024) { @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); } };

    private void small(final ImageView to, final RoomChoices.Choice c, int w) {
        if (c.pic == null && c.sketch == null) return;
        final int px = px(w);
        final String key = c.pic != null ? c.pic : px + c.sketch.key();
        Bitmap b = SMALL.get(key);
        if (b != null) { to.setImageBitmap(b); return; }
        io.execute(() -> {
            if (closed) return;
            final Bitmap got = c.pic != null ? ScreenSketch.read(a, c.pic, px) : drawn(c.sketch, px);
            if (got != null) a.runOnUiThread(() -> { if (closed) return; SMALL.put(key, got); to.setImageBitmap(got); });
        });
    }

    // ---- the keys: ScreenRooms says where each one goes

    private void focusable(final View v, String says, int radius, final int still, Runnable ok, Has has) {
        final GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(radius));
        g.setColor(still);
        v.setBackground(g);
        v.setFocusable(true);
        v.setClickable(true);
        v.setContentDescription(says);
        if (android.os.Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false);
        v.setOnFocusChangeListener((x, on) -> { g.setColor(on ? block : inHand(x) ? lit : still); has.on(on); });
        v.setOnClickListener(x -> ok.run());
        v.setOnKeyListener((x, code, e) -> {
            int key = code == KeyEvent.KEYCODE_DPAD_UP ? ScreenRooms.UP : code == KeyEvent.KEYCODE_DPAD_DOWN ? ScreenRooms.DOWN
                : code == Dir.forwardKey() ? ScreenRooms.TOWARD : code == Dir.backKey() ? ScreenRooms.AWAY : -1;
            if (key < 0) return false;
            if (e.getAction() == KeyEvent.ACTION_DOWN) key(key);
            return true;   // an arrow never leaves this page's own table
        });
    }

    private interface Has { void on(boolean has); }

    /** the row in hand stays a little brighter while the focus is on its pictures */
    private boolean inHand(View v) { return mode == ScreenRooms.STRIP && row < rowViews.size() && rowViews.get(row) == v; }

    /** OK on the place in focus, or a finger on any place that stands on the page */
    private void tap(int in, int i) { if (in != mode || i != at) go(in, i); key(ScreenRooms.OK); }

    private void key(int key) {
        if (mode == ScreenRooms.MORE && key == ScreenRooms.BACK && group != null) { page(null, group); return; }   // one step: the row that opened this list
        int now = 0;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).now) now = i;
        int[] to = ScreenRooms.next(mode, at, key, doorCount, rows.size(), choices.size(), rare.size(), row, now);
        if (mode == ScreenRooms.DOORS && to[0] == ScreenRooms.LIST) { enter(at == 0 ? ScreenRooms.HOME : ScreenRooms.SAVER, null); return; }
        if (to[0] == ScreenRooms.OUT || to[0] == ScreenRooms.DOORS && mode != ScreenRooms.DOORS && doorCount == 1) { close(); return; }
        if (to[2] == 1) { act(to[0], to[1]); return; }
        if (to[0] == mode && to[1] == at) return;
        go(to[0], to[0] == ScreenRooms.DOORS && mode != ScreenRooms.DOORS && ScreenRooms.SAVER.equals(roomKey) ? 1 : to[1]);
    }

    private void act(int in, int i) {
        if (in == ScreenRooms.MORE) { if (i < rare.size()) { if (SettingsHub.isGroup(rare.get(i))) page(rare.get(i), null); else host.run(rare.get(i)); } return; }
        if (i >= choices.size()) return;
        RoomChoices.Choice c = choices.get(i);
        if (RoomChoices.MORE.equals(c.opens)) go(ScreenRooms.MORE, 0);
        else if (c.opens != null) host.run(c.opens);
        else if (!c.now) c.pick.run();   // the one that is on stays: OK on it changes nothing of the person's
    }

    /** the focus to a place: the parts of the page that belong to it shown, then the focus, then the screen beside it */
    private void go(int to, int i) {
        int was = mode;
        mode = to;
        at = i;
        if (to != ScreenRooms.MORE) group = null;
        if (to == ScreenRooms.DOORS) { h.removeCallbacksAndMessages(null); asked++; dropWeb(); if (was != to) doorPictures(); }
        if (to == ScreenRooms.LIST && i != row) { row = i; choices(true); }
        if (to == ScreenRooms.STRIP && tileViews.isEmpty()) fillStrip();
        if (to == ScreenRooms.MORE && was != to) { rare = rare(rows.get(row)); at = i = Math.min(i, Math.max(0, rare.size() - 1)); fillMore(); }
        if (was != to || title.length() == 0) title.setText(Words.of(to == ScreenRooms.MORE ? group != null ? group : rows.get(row).name : ScreenRooms.HOME.equals(roomKey) ? "الشاشة الرئيسية" : "شاشة التوقف"));
        show(doors, to == ScreenRooms.DOORS);
        show(room, to != ScreenRooms.DOORS);
        show((View) moreBox.getParent(), to == ScreenRooms.MORE);
        show(strip, to != ScreenRooms.MORE);
        slide();
        focus();
        show(rowsBox, to != ScreenRooms.MORE);   // after the focus has left it: a hidden view that has it hands it to Android's own search
        if (row < rowViews.size() && was != to) ((GradientDrawable) rowViews.get(row).getBackground()).setColor(rowViews.get(row).hasFocus() ? block : inHand(rowViews.get(row)) ? lit : rest);
        if (to != ScreenRooms.DOORS) { says(); screen(REST); }
    }

    private static void show(View v, boolean on) { v.setVisibility(on ? View.VISIBLE : View.INVISIBLE); }

    private void focus() {
        List<View> of = mode == ScreenRooms.DOORS ? java.util.Arrays.asList(doorViews) : mode == ScreenRooms.LIST ? rowViews : mode == ScreenRooms.STRIP ? tileViews : moreViews;
        if (at < of.size() && of.get(at) != null) of.get(at).requestFocus();
    }

    /** a long strip or list moves under the focus: the first {@code n} places stay where they are */
    private void slide() {
        if (mode == ScreenRooms.STRIP) {
            int w = tileW() + 20, whole = (STAGE_W + 20) / w, off = Math.max(0, at - whole + 1);
            for (int i = 0; i < tileViews.size(); i++) tileViews.get(i).setAlpha(i < off ? 0f : 1f);   // R-1255: what the strip has passed never lies on the rows
            move(strip, px(off * w) * (Dir.rtl() ? 1 : -1), true);
        } else if (mode == ScreenRooms.LIST) { for (View t : tileViews) t.setAlpha(1f); move(strip, 0, true); }
        else if (mode == ScreenRooms.MORE) move(moreBox, -px(Math.max(0, at - SHOWN) * PITCH), false);
    }

    private void move(View v, float to, boolean x) {
        if ((x ? v.getTranslationX() : v.getTranslationY()) == to) return;
        v.animate().cancel();
        if (calm) { if (x) v.setTranslationX(to); else v.setTranslationY(to); return; }
        (x ? v.animate().translationX(to) : v.animate().translationY(to)).setDuration(Motion.MS).setInterpolator(Motion.ease()).start();
    }

    // ---- the line and the large screen

    private RoomChoices.Choice inFocus() {
        if (mode == ScreenRooms.STRIP && at < choices.size()) return choices.get(at);
        if (mode == ScreenRooms.LIST) for (RoomChoices.Choice c : choices) if (c.now) return c;
        return null;
    }

    private void says() {
        RoomChoices.Choice c = inFocus();
        String s;
        if (mode == ScreenRooms.MORE) {
            String key = at < rare.size() ? rare.get(at) : "", v = host.value(key), where = SettingsActivity.conv(SettingsHub.scopeWords(key));
            s = v + (where.isEmpty() ? "" : (v.isEmpty() ? "" : S.sep()) + where);
        } else s = c != null ? SettingsActivity.conv(c.line) : rows.isEmpty() ? "" : rows.get(row).main.isEmpty() ? Words.of(RoomChoices.about(rows.get(row).id)) : host.value(rows.get(row).main);
        line.setText(s);
        line.setSingleLine(true);
        if (c != null && c.seat != null && mode != ScreenRooms.MORE) {   // the live example in its true size: this line as every page will write it from there
            float t = 29 * Math.min(1.3f, SitSize.font(a.getApplicationContext().getResources().getConfiguration().fontScale, c.seat));
            line.setTextSize(TypedValue.COMPLEX_UNIT_PX, t * k);
            while (line.getPaint().measureText(s) > px(STAGE_W) && t > 22) line.setTextSize(TypedValue.COMPLEX_UNIT_PX, --t * k);
            return;
        }
        fit(line, 29, STAGE_W, 22);
        if (line.getPaint().measureText(s) > px(STAGE_W)) { line.setSingleLine(false); line.setMaxLines(2); line.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20 * k); }
    }

    /** the large screen about the place the focus is on, once it has rested there */
    private void screen(long after) {
        h.removeCallbacks(paintScreen);
        h.postDelayed(paintScreen, after);
    }

    private final Runnable paintScreen = this::paintScreen;

    private void paintScreen() {
        if (mode == ScreenRooms.DOORS || !showing()) return;
        final RoomChoices.Choice c = mode == ScreenRooms.STRIP ? inFocus() : null;
        final boolean saver = ScreenRooms.SAVER.equals(roomKey);
        final String page = !saver ? "" : prefs.saverPreview(a, c == null ? null : c.page);
        // a still picture first, at once: the choice's own, else the screen as it is set
        final String pic = c != null && c.pic != null && c.opens == null ? c.pic : saver ? "savers/" + (prefs.saverAyah() || !"clean".equals(prefs.design()) ? prefs.design() : "noayah") + ".jpg" : null;
        final ScreenSketch.Spec sketch = c != null && pic == null ? c.sketch : null;
        final String want = pic != null ? pic : sketch != null ? sketch.key() : "home";
        if (saver && web != null && page.equals(webUrl)) {   // the live page is this one already
            h.removeCallbacks(live);
            nextUrl = page;
            if (webDrawn) web.setAlpha(1f);
            return;
        }
        if (!want.equals(shown)) {
            shown = want;
            final int mine = ++asked, w = Math.round(STAGE_W * k);
            io.execute(() -> {
                if (asked != mine) return;
                final Bitmap b = pic != null ? ScreenSketch.read(a, pic, w) : sketch != null ? drawn(sketch, w) : home();
                a.runOnUiThread(() -> { if (asked != mine) { if (b != null) b.recycle(); return; } big.put(b, !calm); });
            });
        }
        if (web != null) { web.animate().cancel(); web.setAlpha(0f); }
        h.removeCallbacks(live);
        if (saver && !calm) { nextUrl = page; h.postDelayed(live, PAGE_REST); }
    }

    private String nextUrl = ""; private boolean webDrawn;
    private int loads;
    private final Runnable live = this::live;

    /** the screensaver's own page, whole and as large as the TV, drawn down into the frame */
    private void live() {
        if (!showing() || !root.hasWindowFocus() || mode == ScreenRooms.DOORS) return;
        webUrl = nextUrl;
        webDrawn = false;
        int hash = webUrl.indexOf('#');
        String u = webUrl.substring(0, hash) + "?p=" + (++loads) + webUrl.substring(hash);   // another query: a real start of the page, which reads its settings once
        if (web == null) {
            web = ScreenView.createPreview(a, u, dead -> { ScreenView.release(dead); if (web == dead) web = null; });
            if (web == null) return;   // no web view on this TV now: the still picture stays
            android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(m.widthPixels, m.heightPixels, Gravity.TOP | Gravity.LEFT);
            web.setPivotX(0);
            web.setPivotY(0);
            web.setScaleX(px(STAGE_W) / (float) m.widthPixels);
            web.setScaleY(px(STAGE_H) / (float) m.heightPixels);
            web.setAlpha(0f);
            stage.addView(web, p);
        } else web.loadUrl(ScreenFit.page(web, u));
        final WebView w = web;
        final int mine = loads;
        h.postDelayed(new Runnable() {
            int tries;
            @Override public void run() {
                if (web != w || loads != mine || !showing()) return;
                w.evaluateJavascript(DRAWN, r -> {
                    if (web != w || loads != mine) return;
                    if (!"1".equals(r)) { h.postDelayed(this, ++tries < 30 ? 400 : 3000); return; }   // R-1768: a slow TV's page came after 12 s and stayed unseen
                    h.postDelayed(() -> { if (web != w || loads != mine) return; webDrawn = true; if (webUrl.equals(nextUrl)) w.animate().alpha(1f).setDuration(Motion.MS).start(); }, 900);   // its photo comes a moment after its words
                });
            }
        }, 500);
    }
    private static final String DRAWN = "(function(){try{var c=document.querySelector('.clock');return document.readyState==='complete'&&c&&c.textContent.trim().length>2?1:0}catch(e){return 0}})()";

    private void dropWeb() {
        h.removeCallbacks(live);
        webUrl = "";
        WebView w = web;
        web = null;
        if (w != null) { w.animate().cancel(); ScreenView.release(w); }
    }

    /** the settings were drawn again (a value changed, a late answer came): what stands here follows, the focus stays where it is */
    void refresh() {
        if (!showing()) return;
        if (look.light != a.look.light || look.base != a.look.base || look.focus != a.look.focus || look.text != a.look.text || doorCount != (prefs.partOff(Parts.SAVER) ? 1 : 2)) {   // the colours changed, or the screensaver came or went: the page again, on the same place
            int m = mode, i = at;
            dropWeb();
            asked++;
            letGo();
            tileViews.clear();
            choices.clear();
            build();
            shown = "";
            title.setText("");
            if (doorCount == 1 && (m == ScreenRooms.DOORS || ScreenRooms.SAVER.equals(roomKey))) { enter(ScreenRooms.HOME, null); return; }
            if (m != ScreenRooms.DOORS) { fillRows(); choices(); }
            mode = m == ScreenRooms.MORE ? ScreenRooms.LIST : m;
            if (m == ScreenRooms.STRIP && i >= tileViews.size()) { if (tileViews.isEmpty()) { m = ScreenRooms.LIST; i = row; } else i = tileViews.size() - 1; }
            go(m, i);
            return;
        }
        if (mode == ScreenRooms.DOORS) return;
        ScreenRooms.Row inHand = rows.isEmpty() ? null : rows.get(row);
        List<ScreenRooms.Row> now = new ArrayList<>();
        for (ScreenRooms.Row r : ScreenRooms.of(roomKey)) if (here(r)) now.add(r);
        if (!now.equals(rows)) { enter(roomKey, inHand == null || inHand.main.isEmpty() ? null : inHand.main); return; }
        for (int i = 0; i < rows.size(); i++) put(((RowTag) rowViews.get(i).getTag()).value, value(rows.get(i)));
        for (int i = 0; i < rows.size(); i++) rowViews.get(i).setContentDescription(says(rows.get(i).name, value(rows.get(i))));
        choices();
        if (mode == ScreenRooms.MORE) {
            if (group != null && rare(rows.get(row)).isEmpty()) { page(null, group); return; }
            List<String> r = rare(rows.get(row));
            if (!r.equals(rare)) {   // a rare row came or went with the choice: the focus stays on the one it was on
                String on = at < rare.size() ? rare.get(at) : "";
                rare = r;
                if (r.isEmpty()) { go(ScreenRooms.LIST, row); return; }
                fillMore();
                at = Math.max(0, r.contains(on) ? r.indexOf(on) : Math.min(at, r.size() - 1));
                slide();
                focus();
            } else for (int i = 0; i < r.size(); i++) put(((RowTag) moreViews.get(i).getTag()).value, host.value(r.get(i)));
        }
        if (!shown.startsWith("savers/") && !shown.startsWith("presets/")) shown = "";   // the home may have been drawn anew
        says();
        screen(REST);
    }

    // ---- small helpers, in the picture's units

    private static String says(String name, String more) { return SettingsActivity.conv(name) + (more == null || more.isEmpty() ? "" : ". " + SettingsActivity.conv(more)); }

    private TextView text(String s, float size, int color, Typeface face) {
        TextView t = new WordsText(a);
        t.setText(SettingsActivity.conv(s));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextDirection(Dir.text());
        t.setGravity(Dir.start());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k * grown(face));
        return t;
    }

    /** one line, smaller until it fits in {@code w} units, never under {@code least} */
    private TextView one(String s, float size, int color, Typeface face, int w, float least) {
        TextView t = text(s, size, color, face);
        t.setSingleLine(true);
        fit(t, size, w, least);
        return t;
    }

    private void fit(TextView t, float size, int w, float least) {
        float s = size * grown(t.getTypeface());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * k);
        while (t.getPaint().measureText(t.getText().toString()) > px(w) && s > least) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (s = Math.max(least, s - 1)) * k);
    }

    /** the TV's large letters; a heading is large already, and grown as much as the rest it lay on the line under it */
    private float grown(Typeface face) { return face == display ? Math.min(letters, 1.1f) : letters; }

    private int px(float units) { return Math.round(units * k); }

    private void round(View v, final int radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), px(radius)); }
        });
        v.setClipToOutline(true);
    }

    private void put(FrameLayout in, View v, int w, int height, int start, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), height < 0 ? height : px(height), Gravity.TOP | Gravity.START);
        p.setMarginStart(px(start));
        p.topMargin = px(top);
        in.addView(v, p);
    }
}
