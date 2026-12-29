package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

import sa.urtv.home.phone.QrCode;
import sa.urtv.home.phone.QrView;

/**
 * «وضع الضيوف» (the approved picture, 24 Dec 2026): what the home shows while the mode is on, over the home itself: a welcome, the guests' Wi-Fi as a code for their phones, the games,
 * the apps, and the way back. A view of the home, not a screen of its own: Home and Back land on it, and the adhan's bar, the dua's card and a goal come over it as over the home.
 * Nothing here knows anything of the family: the photo is ours (assets/guests), and the network's name is never written, only drawn inside the code.
 */
final class GuestsScreen {
    interface Host {
        void games();
        void apps();
        void leave();
        void wifi();
        void photos();
    }

    private static final String PHOTO = "guests/rijal-almaa.webp";
    static final int EDGE = 110, FOOT = 78, SIDE_W = 560, WORDS_W = 1000, GAP = 28;
    private static final int PAPER = 0xFFFBF7EC, INK = 0xFF17150F, INK_SOFT = 0xFF5B5545, WHITE = 0xFFFFFDF6, SOFT = 0xB8FFFDF6, GOLD = 0xFFEBC77F, GLASS = 0x9E121316, GLASS_LINE = 0x1FFFFFFF;

    final FrameLayout view;
    private final Context c;
    private final Typeface display, medium, regular;
    private final float big;   // the TV's large font, 1 to 1.3
    private final int screenH;
    private final TextView time, day;
    private final ImageView photo;
    private final LinearLayout code;
    private final QrView qr;
    private final View add;
    private final Button games, apps, gone, photos;
    private boolean closed;   // the view's end: a photo or a code that comes later is dropped

    GuestsScreen(Context c, final Host host, Typeface display, Typeface medium, Typeface regular) {
        this.c = c;
        this.display = display;
        this.medium = medium;
        this.regular = regular;
        big = Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
        screenH = c.getResources().getDisplayMetrics().heightPixels;
        view = new FrameLayout(c);
        view.setLayoutDirection(Dir.layout());
        view.setBackgroundColor(0xFF0B0C0E);   // never see-through: the home is under it
        view.setClickable(true);   // a finger or a mouse does not reach the home under it
        view.setFocusable(false);   // and the remote's focus is always on one of its buttons
        photo = new ImageView(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View veil = new View(c);   // darkest under the words
        veil.setBackground(new GradientDrawable(Dir.rtl() ? GradientDrawable.Orientation.RIGHT_LEFT : GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0xD108090A, 0x8C08090A, 0x8408090A, 0x9E08090A}));
        view.addView(veil, new FrameLayout.LayoutParams(-1, -1));

        time = text("", 40, medium, WHITE);
        day = text("", 40, regular, WHITE);   // over the sky, the lightest part of the photo
        view.addView(time, at(-2, -2, Dir.start() | Gravity.TOP, EDGE, 80));
        view.addView(day, at(-2, -2, Dir.end() | Gravity.TOP, EDGE, 80));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        TextView hello = text(S.t("حياكم الله"), 230, display, WHITE);
        hello.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(hello, S.t("حياكم الله"), px(1920 - 2 * EDGE - SIDE_W - 90), px(230)));   // one line beside the code, never over it; the large font leaves it: it is the largest thing there already
        hello.setShadowLayer(px(40), 0, px(6), 0x73000000);
        hello.setIncludeFontPadding(false);
        hello.setPadding(0, px(70), 0, px(10));   // room for the small alif over the name of God: it stands above the font's own line
        words.addView(hello, new LinearLayout.LayoutParams(-2, -2));
        TextView under = text(S.t("نوّرتوا البيت"), 52, regular, GOLD);
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-2, -2);
        up.topMargin = px(14);
        words.addView(under, up);
        view.addView(words, at(-2, -2, Dir.start() | Gravity.TOP, EDGE, big > 1.05f ? 180 : 232));

        LinearLayout foot = new LinearLayout(c);
        foot.setLayoutDirection(Dir.layout());
        foot.setBaselineAligned(false);
        games = new Button((WORDS_W - GAP) / 2, S.t("نلعب؟"), S.t("دومينو، الذيب بيننا، من القارئ"), v -> host.games());
        gone = new Button((WORDS_W - GAP) / 2, S.t("الضيوف راحوا"), S.t("ترجع شاشتك مثل ما كانت"), v -> host.leave());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -1, 1f), other = new LinearLayout.LayoutParams(0, -1, 1f);
        half.setMarginEnd(px(GAP));
        foot.addView(games, half);
        foot.addView(gone, other);
        view.addView(foot, at(WORDS_W, -2, Dir.start() | Gravity.BOTTOM, EDGE, FOOT));

        // the side: the code on its card (or, with no network kept, the way to add one), and the apps under it
        LinearLayout end = new LinearLayout(c);
        end.setOrientation(LinearLayout.VERTICAL);
        end.setLayoutDirection(Dir.layout());
        code = new LinearLayout(c);
        code.setOrientation(LinearLayout.VERTICAL);
        code.setGravity(Gravity.CENTER_HORIZONTAL);
        code.setPadding(px(20), px(52), px(20), px(38));
        code.setBackground(round(PAPER, 34, 0));
        qr = new QrView(c);
        qr.onCard(INK, PAPER);
        qr.setContentDescription(S.t("مربع واي فاي الضيوف"));
        int side = big > 1.05f ? 364 : 420;   // the large font: the words under it need the room
        code.addView(qr, new LinearLayout.LayoutParams(px(side), px(side)));
        TextView net = text(S.t("واي فاي الضيوف"), 42, medium, INK), how = text(S.t("صوّر المربع بجوالك وتتصل على طول"), 30, regular, INK_SOFT);
        net.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(net, net.getText(), px(SIDE_W - 50), px(42) * big));
        how.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(how, how.getText(), px(SIDE_W - 50), px(30) * big));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-2, -2), hp = new LinearLayout.LayoutParams(-2, -2);
        np.topMargin = px(22);
        hp.topMargin = px(4);
        code.addView(net, np);
        code.addView(how, hp);
        code.setVisibility(View.GONE);
        end.addView(code, new LinearLayout.LayoutParams(-1, -2));
        add = new Button(SIDE_W, S.t("أضف واي فاي الضيوف"), S.t("تكتبه مرة، ويطلع مربع يصوّره ضيفك"), v -> host.wifi());
        add.setVisibility(View.GONE);
        end.addView(add, new LinearLayout.LayoutParams(-1, -2));
        apps = new Button(SIDE_W, S.t("التطبيقات"), null, v -> host.apps());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = px(24);
        // 4.4 «اعرضها على التلفزيون»: beside the apps, and only when the family turned it on («وضع الضيوف» in the settings)
        LinearLayout two = new LinearLayout(c);
        two.setLayoutDirection(Dir.layout());
        boolean shows = Guests.photos(c);
        photos = new Button((SIDE_W - 24) / 2, S.t("اعرض صورك"), null, v -> host.photos());
        photos.setVisibility(shows ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams one = new LinearLayout.LayoutParams(0, -1, 1f), late = new LinearLayout.LayoutParams(0, -1, 1f);
        late.setMarginStart(px(24));
        two.addView(apps, one);
        two.addView(photos, late);
        end.addView(two, ap);
        view.addView(end, at(SIDE_W, -2, Dir.end() | Gravity.BOTTOM, EDGE, FOOT));

        for (View v : new View[] {games, gone, add, apps, photos}) v.setId(View.generateViewId());
        // ◀ ▶ by hand: a right to left layout looks for the focus the other way round
        int forward = Dir.rtl() ? View.FOCUS_LEFT : View.FOCUS_RIGHT, back = Dir.rtl() ? View.FOCUS_RIGHT : View.FOCUS_LEFT;
        way(games, forward, gone); way(games, back, games); way(games, View.FOCUS_UP, games); way(games, View.FOCUS_DOWN, games);
        way(gone, forward, apps); way(gone, back, games); way(gone, View.FOCUS_UP, gone); way(gone, View.FOCUS_DOWN, gone);
        way(apps, forward, photos); way(apps, back, gone); way(apps, View.FOCUS_UP, apps); way(apps, View.FOCUS_DOWN, apps);
        way(photos, forward, photos); way(photos, back, apps); way(photos, View.FOCUS_UP, photos); way(photos, View.FOCUS_DOWN, photos);
        way(add, forward, add); way(add, back, gone); way(add, View.FOCUS_UP, add); way(add, View.FOCUS_DOWN, apps);
    }

    private static void way(View from, int dir, View to) {
        if (dir == View.FOCUS_LEFT) from.setNextFocusLeftId(to.getId());
        else if (dir == View.FOCUS_RIGHT) from.setNextFocusRightId(to.getId());
        else if (dir == View.FOCUS_UP) from.setNextFocusUpId(to.getId());
        else from.setNextFocusDownId(to.getId());
    }

    void clock(CharSequence time, CharSequence day) {
        if (!TextUtils.equals(this.time.getText(), time)) this.time.setText(time);
        if (!TextUtils.equals(this.day.getText(), day)) this.day.setText(day);
    }

    /** the photo and the code, both read and made on {@code io}; again when the network was changed */
    void load(java.util.concurrent.Executor io, final boolean withPhoto) {
        final Context app = c.getApplicationContext();
        io.execute(() -> {
            final QrCode q = GuestsWifi.code(app);
            final Bitmap b = withPhoto ? read(app) : null;
            view.post(() -> {
                if (closed) return;
                network(q);
                if (b != null) photo.setImageBitmap(b);
            });
        });
    }

    private void network(QrCode q) {
        boolean onAdd = add.hasFocus();
        qr.setCode(q);
        code.setVisibility(q == null ? View.GONE : View.VISIBLE);
        add.setVisibility(q == null ? View.VISIBLE : View.GONE);
        way(apps, View.FOCUS_UP, q == null ? add : apps);
        way(photos, View.FOCUS_UP, q == null ? add : photos);
        if (onAdd && q != null) apps.requestFocus();
    }

    private static Bitmap read(Context c) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        if (Ram.tight(c) || c.getResources().getDisplayMetrics().heightPixels <= 720) o.inSampleSize = 2;
        if (Ram.tight(c)) o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (InputStream in = c.getAssets().open(PHOTO)) { return BitmapFactory.decodeStream(in, null, o); }
        catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }   // the dark page then
    }

    /** the family turned the guests' photos on or off: the button beside the apps comes or goes */
    void photos(boolean on) {
        if (!on && photos.hasFocus()) apps.requestFocus();
        photos.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    void close() { closed = true; photo.setImageDrawable(null); }

    /** the first button, unless one of ours has the focus already */
    void focus() { if (!view.hasFocus()) games.requestFocus(); }

    /** the keys the home would answer in its own way: the arrows and OK are this screen's views', Menu opens nothing here */
    boolean key(KeyEvent e) { return e.getKeyCode() == KeyEvent.KEYCODE_MENU; }

    /** {@code above}: the adhan's bar or a dua's card over the screen while one plays, null else: up from the top button reaches it, so OK stops it; any arrow comes back */
    boolean arrow(KeyEvent e, View above) {
        int dir;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dir = View.FOCUS_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dir = View.FOCUS_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: dir = View.FOCUS_UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dir = View.FOCUS_DOWN; break;
            default: return false;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View now = view.findFocus();
        if (now == null) { focus(); return true; }
        int id = dir == View.FOCUS_LEFT ? now.getNextFocusLeftId() : dir == View.FOCUS_RIGHT ? now.getNextFocusRightId() : dir == View.FOCUS_UP ? now.getNextFocusUpId() : now.getNextFocusDownId();
        View to = id == View.NO_ID ? null : view.findViewById(id);
        if (to != null && to != now && to.getVisibility() == View.VISIBLE) to.requestFocus();
        else if (dir == View.FOCUS_UP && above != null) above.requestFocus();
        return true;
    }

    // ---------------------------------------------------------------- pieces

    /** a wide calm button: glass, and white under the focus */
    private final class Button extends LinearLayout {
        private final TextView title, line;

        Button(int wide, String name, String words, View.OnClickListener go) {
            super(c);
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(true);
            setClickable(true);
            setOnClickListener(go);
            setPadding(px(38), px(words == null ? 14 : 26), px(38), px(words == null ? 14 : 26));
            title = text(name, words == null ? 36 : 44, medium, WHITE);
            if (words == null) title.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(title, name, px(wide - 78), px(36) * big));
            title.setMaxLines(2);
            addView(title);
            line = words == null ? null : text(words, 28, regular, SOFT);
            if (line != null) {
                float whole = fit(line, words, px(wide - 78), px(28) * big);
                line.setTextSize(TypedValue.COMPLEX_UNIT_PX, whole >= px(28) * big * 0.82f ? whole : px(28) * big);   // one line when a small step makes it one
                LayoutParams p = new LayoutParams(-1, -2);
                p.topMargin = px(4);
                addView(line, p);
            }
            setContentDescription(words == null ? name : name + S.sep() + words);
            dress(false);
        }

        private void dress(boolean has) {
            setBackground(round(has ? WHITE : GLASS, 26, has ? 0 : GLASS_LINE));
            title.setTextColor(has ? INK : WHITE);
            if (line != null) line.setTextColor(has ? INK_SOFT : SOFT);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
        }
    }

    private GradientDrawable round(int color, float radius, int line) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(GlassStyle.lit(color, line));   // no line round it: its light goes into the fill
        d.setCornerRadius(px(radius));
        return d;
    }

    private TextView text(CharSequence s, float size, Typeface face, int color) {
        TextView t = new WordsText(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * (size > 100 ? 1f : big));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    /** the size, at most {@code size}, at which these words are {@code w} wide or less */
    private static float fit(TextView t, CharSequence s, int w, float size) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float now = t.getPaint().measureText(s, 0, s.length());
        return now <= w ? size : size * w / now * 0.985f;
    }

    private FrameLayout.LayoutParams at(int w, int h, int gravity, int edge, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w > 0 ? px(w) : w, h > 0 ? px(h) : h, gravity);
        p.leftMargin = p.rightMargin = px(edge);
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = px(top); else p.topMargin = px(top);
        return p;
    }

    private int px(float v) { return CouchPlan.px(v, screenH); }
}
