package sa.urtv.home;

import android.app.Activity;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «tvOS» (docs/design/LAYOUT.md §11): whose turn it is among the home's cards. The page has them all and shows one (#hero=1, heroTurn); this asks it for the next
 * one every TvosPlan.TURN_MS while nobody presses a key, the card has no focus, the home is in front and Android's animations are on, and for the one before or
 * after when the person presses the arrows on it. Every answer says where the card's words are: the shade behind them (TvosHome) and the one focus target over
 * them follow. A single card with nothing to open takes no focus. Lives as long as the page does (HomeCard).
 */
final class TvosCards {
    /** what is round the card: its words (px of 1920 x 1080), the dots, the glass under it while it has the focus (px of the screen; null: none) */
    interface Around { void words(List<TvosPlan.Line> lines); void dots(int n, int at); void held(RectF box); }

    /** what the home does: the focus, OK on a card that opens something, the target came or went, the target goes while it has the focus */
    interface Home { void focus(View target, boolean has); void open(String kind); void changed(); void lost(); void hold(String card); }

    private final Activity a;
    private final ViewGroup parent;
    private final WebView web;
    private final Around around;
    private final Home home;
    private final Handler ui = new Handler(Looper.getMainLooper());
    final View target;
    private final FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(1, 1, android.view.Gravity.TOP);   // its margins count from the left in both languages, as the words' places do
    private final int sh, left, top;
    private boolean front, animations = true, gone;
    private int n, at, asked;
    private String kind = "", card = "";   // what shows, and the person's card that shows it («البطاقة الذكية» shows others)
    private RectF box;
    private long keyAt = -TvosPlan.TURN_MS;

    TvosCards(Activity a, ViewGroup parent, WebView web, int left, int top, Around around, Home home) {
        this.a = a;
        this.parent = parent;
        this.web = web;
        this.around = around;
        this.home = home;
        this.left = left;
        this.top = top;
        sh = a.getResources().getDisplayMetrics().heightPixels;
        target = new View(a);
        target.setId(View.generateViewId());
        target.setFocusable(true);
        target.setVisibility(View.GONE);
        target.setOnFocusChangeListener((v, has) -> { around.held(has ? box : null); home.focus(v, has); later(); });
        target.setOnClickListener(v -> { if (opens(kind)) home.open(kind); else ask(1); });   // a card that opens nothing: OK is the next one
        target.setOnLongClickListener(v -> { home.hold(card); return true; });   // 4.4 «بطاقاتك»: this card's place
        parent.addView(target, place);
    }

    /** the kinds with a page of their own behind OK, as in the other looks */
    static boolean opens(String kind) { return "tasks".equals(kind) || "stocks".equals(kind) || "khatma".equals(kind); }

    int now() { return at; }

    void front(boolean on) {
        front = on;
        if (!on) asked++;   // an answer on its way is for a home that is not there: the way back asks again (HomeCard.refresh)
        if (on) animations = Settings.Global.getFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        later();
    }

    /** a key of the remote, whatever it was: the card stays for another whole turn */
    void keyed() { keyAt = SystemClock.uptimeMillis(); later(); }

    private final Runnable turning = this::turn;

    private void later() {
        ui.removeCallbacks(turning);
        if (!gone && front && animations && n > 1 && !target.hasFocus()) ui.postDelayed(turning, TvosPlan.TURN_MS);
    }

    private void turn() {
        if (gone) return;
        if (TvosPlan.turns(n, front, animations, target.hasFocus(), SystemClock.uptimeMillis() - keyAt)) ask(2);
        later();
    }

    /** 0: what is there now (the page has loaded, the minute turned); 1, -1: by hand; 2: by itself */
    void ask(int step) {
        if (gone || !front) return;
        final int g = ++asked;
        web.evaluateJavascript("typeof heroTurn==='function'?heroTurn(" + step + "," + target.hasFocus() + "):''", v -> { if (!gone && g == asked) said(v); });
    }

    /** the page's answer (heroTurn) */
    private void said(String value) {
        try {
            Object o = value == null ? null : new JSONTokener(value).nextValue();
            if (!(o instanceof String) || !((String) o).startsWith("{") || ((String) o).length() > 60_000) return;
            JSONObject j = new JSONObject((String) o);
            n = Math.max(0, Math.min(12, j.getInt("n")));
            at = Math.max(0, Math.min(n - 1, j.getInt("i")));
            kind = j.optString("k");
            card = j.optString("c", kind);
            float d = a.getResources().getDisplayMetrics().density, k = 1080f / sh;   // the page's px are dp
            List<TvosPlan.Line> lines = new ArrayList<>();
            RectF all = new RectF();
            JSONArray r = j.getJSONArray("r");
            for (int i = 0; i < r.length() && i < 24; i++) {
                JSONArray q = r.getJSONArray(i);
                float l = (float) q.getDouble(0) * d, t = (float) q.getDouble(1) * d, w = (float) q.getDouble(2) * d, h = (float) q.getDouble(3) * d, white = (float) q.getDouble(4);
                if (!(w > 0 && h > 0 && w < 20000 && h < 20000 && Math.abs(l) < 20000 && Math.abs(t) < 20000 && white > 0.3f && white <= 1f)) continue;   // S11: an absurd place from the page is no place
                all.union(left + l, top + t, left + l + w, top + t + h);
                lines.add(new TvosPlan.Line((left + l) * k, (top + t + h * 0.12f) * k, (left + l + w) * k, (top + t + h * 0.88f) * k, white, TvosPlan.WORDS_ASK));
            }
            target.setContentDescription(j.optString("say"));
            if (all.isEmpty()) all.set(left, top, left + CouchPlan.px(TvosPlan.CARD_W, sh), top + CouchPlan.px(TvosPlan.CARD_H, sh));   // a photo: its place
            put(all);
            around.words(lines);
            around.dots(n, at);
            if (target.hasFocus()) around.held(box);
            later();
        } catch (JSONException | RuntimeException e) { /* nothing understood: what is there stays */ }
    }

    /** the target over the words with air round them; it is there while there is something to do on it */
    private void put(RectF words) {
        float x = CouchPlan.px(32, sh), y = CouchPlan.px(22, sh);
        box = new RectF(words.left - x, words.top - y, words.right + x, Math.min(words.bottom + y, CouchPlan.px(TvosPlan.DOTS_TOP - 8, sh)));
        place.leftMargin = Math.round(box.left);
        place.topMargin = Math.round(box.top);
        place.width = Math.max(1, Math.round(box.width()));
        place.height = Math.max(1, Math.round(box.height()));
        target.setLayoutParams(place);
        int want = n > 1 || opens(kind) ? View.VISIBLE : View.GONE;
        if (target.getVisibility() == want) return;
        if (want == View.GONE) hide(); else { target.setVisibility(View.VISIBLE); home.changed(); }
    }

    /** gone, and never with the focus on it: it goes on to a view that is there first, and points nowhere (Android 8.0 follows a hidden view's own arrows for ever) */
    private void hide() {
        boolean had = target.hasFocus();
        HomeCard.pointNowhere(target);
        target.setVisibility(View.GONE);
        home.changed();
        if (had) home.lost();
    }

    /** the page goes (another card was chosen, the look changed, the home is let go) */
    void remove() {
        gone = true;
        ui.removeCallbacksAndMessages(null);
        around.held(null);
        around.words(new ArrayList<>());
        around.dots(0, 0);
        boolean had = target.hasFocus();
        HomeCard.pointNowhere(target);
        parent.removeView(target);
        if (had) home.lost();
    }
}
