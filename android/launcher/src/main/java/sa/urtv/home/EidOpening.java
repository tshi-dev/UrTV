package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The moment an envelope of «العيدية» is opened (the approved picture 2-open): the page goes dark, the envelope comes large, its flap opens, the card rises with «عيدك مبارك» and what is on it,
 * and a few gold pieces fall once and lie still. Then nothing moves and nothing is drawn again until OK or Back. Without movement (Android's animations off, a weak TV) it stands there as it
 * ends. Its parts are drawn on the caller's thread for it ({@link Parts}); a view over the page, no screen of its own.
 */
final class EidOpening extends FrameLayout {
    /** the pictures it is made of, read or drawn off the UI thread */
    static final class Parts {
        final Bitmap back, card, front, shut;
        Parts(int i, float s, String hello, EidEnvelope.Words w, Typeface display, Typeface medium) {
            back = EidEnvelope.back(i, s);
            card = EidEnvelope.card(s, hello, w, display, medium);
            front = EidEnvelope.front(i, s);
            shut = EidEnvelope.shut(i, s);
        }
    }

    /** in ms from when its parts are there: the envelope has come, the flap is open, the card is up */
    private static final int COME = 420, FLAP = 320, CARD = 620;
    /** a second press right after the first one is not «enough»: the card has been seen first */
    private static final long SEEN = 700;

    private final int screenH, env;
    private final boolean moves;
    private final Runnable close;
    private final LinearLayout hint;
    private ImageView back, card, front, shut;
    private View inside;
    private Pieces gold;
    private boolean down, up;
    private long upAt;

    /** @param photo  the page's own, already read; null: its colour alone. {@code last}: nobody is after this one */
    EidOpening(Context c, int env, Bitmap photo, float low, int ground, boolean moves, boolean last, Typeface medium, Typeface regular, float big, Runnable close) {
        super(c);
        this.env = env;
        this.moves = moves;
        this.close = close;
        screenH = getResources().getDisplayMetrics().heightPixels;
        setBackgroundColor(ground);
        setFocusable(true);
        setClickable(true);
        setOnClickListener(v -> { if (ready()) close.run(); });   // a pointer; the remote's keys are in key()
        if (photo != null) {
            ImageView p = new ImageView(c);
            p.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            EidPhotos.place(p, photo, low);
            addView(p, new LayoutParams(-1, -1));
        }
        View veil = new View(c);
        veil.setBackgroundColor(0xBD08090E);
        addView(veil, new LayoutParams(-1, -1));

        hint = new LinearLayout(c);
        hint.setOrientation(LinearLayout.VERTICAL);
        hint.setLayoutDirection(Dir.layout());
        TextView ok = text(S.t("اضغط موافق"), 40 * big, medium, 0xFFFFFDF6), next = text(last ? S.t("كل عام وأنتم بخير") : S.t("والدور على اللي بعدك"), 34 * big, regular, 0xD9FFFDF6);
        hint.addView(ok);
        hint.addView(next);
        LayoutParams hp = new LayoutParams(-2, -2, Gravity.BOTTOM | Dir.start());
        hp.leftMargin = hp.rightMargin = px(EidScreen.EDGE);
        hp.bottomMargin = px(78);
        addView(hint, hp);
        hint.setAlpha(0f);
    }

    /** its pictures are there: it opens now, once */
    void open(Parts p) {
        gold = new Pieces(getContext());
        addView(gold, indexOfChild(hint), new LayoutParams(-1, -1));   // under the envelope: over the card nothing falls
        int x = (1920 - EidEnvelope.BIG) / 2, cx = (1920 - EidEnvelope.CARD_W) / 2, h = EidEnvelope.HINGE;
        back = part(p.back, x, EidEnvelope.TIP, EidEnvelope.BIG, h - EidEnvelope.TIP);
        inside = new View(getContext());
        inside.setBackgroundColor(EidEnvelope.inside(env));
        add(inside, x, h - 1, EidEnvelope.BIG, 154);
        card = part(p.card, cx, EidEnvelope.CARD_TOP, EidEnvelope.CARD_W, EidEnvelope.CARD_H);
        front = part(p.front, x, h, EidEnvelope.BIG, 1082 - h);
        shut = part(p.shut, x, h, EidEnvelope.BIG, EidEnvelope.SHUT + EidEnvelope.SEAL);
        if (!moves) { shut.setVisibility(GONE); hint.setAlpha(1f); gold.lie(); up(); return; }
        int from = px(1080 - h + 60);
        for (View v : new View[] {inside, front, shut}) { v.setTranslationY(from); v.animate().translationY(0).setDuration(COME).setInterpolator(Motion.ease()).withEndAction(v == shut ? () -> flap() : null).start(); }
        back.setPivotY(px(h - EidEnvelope.TIP));
        back.setScaleY(0f);
        card.setTranslationY(px(h + 156 - EidEnvelope.CARD_TOP));   // under the front, where nothing of it shows
        card.setVisibility(INVISIBLE);
        shut.setPivotY(0);
    }

    private void flap() {
        shut.animate().scaleY(0f).setDuration(FLAP / 2).withEndAction(() -> {
            shut.setVisibility(GONE);
            card.setVisibility(VISIBLE);
            back.animate().scaleY(1f).setDuration(FLAP / 2).setInterpolator(new DecelerateInterpolator()).start();
            card.animate().translationY(0).setStartDelay(FLAP / 4).setDuration(CARD).setInterpolator(Motion.ease()).withEndAction(() -> up()).start();
            hint.animate().alpha(1f).setStartDelay(CARD).setDuration(260).start();
            gold.fall();
        }).start();
    }

    private void up() { if (up) return; up = true; upAt = SystemClock.uptimeMillis(); }

    /** the card has been seen: OK closes it now */
    boolean ready() { return up && SystemClock.uptimeMillis() - upAt >= (moves ? 0 : SEEN); }

    /** true: the key was this one's, or nobody's while it is up. Back closes it at any time */
    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean leave = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE, ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_SPACE || k == KeyEvent.KEYCODE_BUTTON_A;
        if (!leave && !ok) return k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_TAB || k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT;
        if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) down = leave || ready(); return true; }   // the finger that opened it is still on OK: that is not a new press
        if (e.getAction() == KeyEvent.ACTION_UP && down && !e.isCanceled()) { down = false; close.run(); }
        return true;
    }

    /** nothing of it goes on, and its pictures are let go */
    void end() {
        for (View v : new View[] {back, inside, card, front, shut, hint}) if (v != null) v.animate().cancel();
        removeAllViews();
    }

    // ---------------------------------------------------------------- pieces

    private ImageView part(Bitmap b, int x, int y, int w, int h) {
        ImageView v = new ImageView(getContext());
        v.setImageBitmap(b);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(v, x, y, w, h);
        return v;
    }

    /** under the hint, over everything before it */
    private void add(View v, int x, int y, int w, int h) {
        LayoutParams p = new LayoutParams(px(w), px(h), Gravity.TOP | Gravity.LEFT);
        p.leftMargin = Math.round((getResources().getDisplayMetrics().widthPixels - px(w)) / 2f);
        p.topMargin = px(y);
        addView(v, indexOfChild(hint), p);
    }

    private TextView text(String s, float size, Typeface face, int color) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setSingleLine(true);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        float room = px((1920 - EidEnvelope.BIG) / 2 - EidScreen.EDGE - 30), now = t.getPaint().measureText(s);   // beside the envelope, not on it
        if (now > room) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * room / now * .985f);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    private int px(float v) { return CouchPlan.px(v, screenH); }

    /** the gold pieces, the letters' own dots: each falls to its place once, and lies there. Drawn while they fall, two seconds, and not again */
    private static final class Pieces extends View {
        private static final int[] GOLD = {0xEBC77F, 0xD9A441, 0xF4DFA6, 0xC98A2B};
        private final EidGifts.Piece[] all = EidGifts.pieces();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long from = -1;
        private boolean still;

        Pieces(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        void lie() { still = true; invalidate(); }
        void fall() { from = SystemClock.uptimeMillis(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            if (from < 0 && !still) return;
            long t = SystemClock.uptimeMillis() - from;
            float k = getHeight() / 1080f;
            c.save();
            c.translate(getWidth() / 2f, 0);
            c.scale(Dir.rtl() ? k : -k, k);   // the words below stand at the other side in English, and so does their room
            for (EidGifts.Piece o : all) {
                float at = still ? 1 : o.at(t);
                if (at <= 0) continue;
                p.setColor(GOLD[o.gold] | Math.round(255 * o.light) << 24);
                c.save();
                c.translate(o.x - 960, -40 + (o.y + 40) * at);
                c.rotate(45 + o.turn + (1 - at) * 260);
                c.drawRect(-o.half, -o.half, o.half, o.half, p);
                c.restore();
            }
            c.restore();
            if (!still) { if (t < EidGifts.FALL_MS) postInvalidateOnAnimation(); else still = true; }
        }
    }
}
