package sa.urtv.home;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «بطاقاتك» (the owner's «yes» on v-cards, 22 Dec 2026): a place, then the card for it, both as pictures. A card says what it says on the home now: the person's own words, asked of
 * the cards' own page (its cardWords) while this screen is open; one that has nothing to say yet shows an example, and says that it is one. OK puts the card in the place at once
 * (the settings app checks and writes it), OK on the card that is already there takes it out. Opened from the settings and by OK on a card of the home (a signature permission).
 */
public class CardsActivity extends MiniPage {
    static final String PLACE = "place";

    /** px of the approved 1920 x 1080 picture */
    private static final int TOP = 206, CARD_H = 132, RADIUS = 28, GAP = 24, CARD_W = (1920 - 2 * TITLE_EDGE - 2 * GAP) / 3, TAB_TOP = 392, TAB_H = 58, GRID_TOP = 494, AIR = 20, FOOT = 46, VIEW_H = 506;
    private static final float GROW = 1.04f;
    /** when the page is asked for its words: it fills in steps, the kept ones first, then the first answers of the network; then it is let go */
    private static final long[] ASK_MS = {1200, 3500, 7000, 12_000};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Card[] places = new Card[CardsPlan.PLACES];
    private final List<Tab> tabs = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private FrameLayout grid;
    private TextView under, foot;
    private int place, tab;
    private List<String> shown = new ArrayList<>(), all = new ArrayList<>(), known;   // the home's cards; the person's (a part that is off keeps its own); what the settings app has
    private Map<String, CardWords> words = new HashMap<>();
    private ConfigSnapshot cfg;
    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        under = head(S.t("بطاقاتك"), S.t("اختر مكاناً، ثم اختر بطاقته"), Math.min(big, 1.15f), big > 1f ? 44 : 62);
        ConfigSnapshot k = ConfigSnapshot.known();
        cfg = (k == null ? ConfigSnapshot.ui(this) : k).own();   // the whole list, whatever the guests' mode hides: this page writes it back
        root.setClipChildren(false);   // the growth of the chosen place and of the focus
        for (int i = 0; i < places.length; i++) {
            final int at = i;
            places[i] = new Card(null, i);
            places[i].setOnClickListener(v -> { if (!cards.isEmpty()) cards.get(0).requestFocus(); });
            root.addView(places[i], at(CARD_W, CARD_H, Dir.start(), TITLE_EDGE + at * (CARD_W + GAP), TOP));
        }
        int x = TITLE_EDGE;
        for (int i = 0; i < CardExamples.TABS.length; i++) {
            Tab t = new Tab(i);
            tabs.add(t);
            t.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            FrameLayout.LayoutParams p = at(-2, TAB_H, Dir.start(), 0, TAB_TOP);
            if (Dir.rtl()) p.rightMargin = px(x); else p.leftMargin = px(x);
            root.addView(t, p);
            x += Math.round(t.getMeasuredWidth() * 1080f / getResources().getDisplayMetrics().heightPixels) + 12;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setVerticalFadingEdgeEnabled(true);   // three rows and the head of the fourth: there is more under them
        scroll.setFadingEdgeLength(px(20));
        grid = new FrameLayout(this);
        scroll.addView(grid, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout window = new FrameLayout(this);   // (the root lets its children draw outside themselves: what scrolls is cut here)
        window.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        root.addView(window, at(-1, VIEW_H, Dir.start(), 0, GRID_TOP - AIR));
        foot = text("", 24, regular, look.sub);
        FrameLayout.LayoutParams f = at(-2, -2, Dir.start(), TITLE_EDGE, 0);
        f.gravity = android.view.Gravity.BOTTOM | Dir.start();
        f.bottomMargin = px(FOOT);
        root.addView(foot, f);
        place = Math.max(0, Math.min(CardsPlan.PLACES - 1, getIntent().getIntExtra(PLACE, 0)));
        take(cfg);
        places[place].setFocusedByDefault(true);   // R-1062: a view that is not in its window yet refuses the focus on Android 13 and newer (it takes itself for a touch screen): the window's own first focus then went to the first place, whichever card was held
        places[place].requestFocus();
        final Context app = getApplicationContext();
        io.execute(() -> {
            final ConfigSnapshot now = ConfigSnapshot.read(app).own();
            final Map<String, CardWords> w = CardWords.read(app);
            final List<String> kinds = theirs(app);
            runOnUiThread(() -> { if (isDestroyed()) return; words = w; known = kinds; take(now); ask(); });
        });
    }

    /** the cards the settings app on this TV knows (an older one refuses the newer cards), null when it does not say */
    private static List<String> theirs(Context c) {
        try {
            Bundle r = c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "phone_state", null, null);
            return r == null ? null : r.getStringArrayList("panels");
        } catch (RuntimeException e) { return null; }
    }

    /** the parts that are off, «البطاقات» itself aside: with it off the cards can still be chosen, for when it is on again */
    private String parts() { return cfg.fragment == null ? "" : cfg.fragment.replaceAll("(^|&)off=cards(?=&|$)", "$1").replaceAll("((?:^|&)off=(?:[a-z,]*,)?)cards,?", "$1"); }

    private boolean couch() { return "couch".equals(cfg.homeLayout); }

    private void take(ConfigSnapshot now) {
        cfg = now;
        all = CardsPlan.list(cfg.panels());
        shown = CardsPlan.list(HomeCardChoice.withoutParts(cfg.panels(), parts()));
        which();
        fill();
    }

    private void which() {
        under.setText(HomeCardChoice.partOffIn(cfg.fragment, "cards") ? S.t("البطاقات موقفة من أجزاء UrTV، وتظهر إذا شغّلتها")
                : couch() && CouchPlan.NONE.equals(cfg.cardsPlace) ? S.t("شاشتك الآن بدون بطاقات، وإذا اخترت بطاقة ترجع")
                : couch() && CouchPlan.ONE.equals(cfg.cardsPlace) ? S.t("اختر مكاناً، ثم اختر بطاقته. الأول هو البطاقة الكبيرة")
                : "football".equals(cfg.homeLayout) && !HomeCardChoice.partOffIn(cfg.fragment, "matches") ? shown.isEmpty() ? S.t("الملعب له بطاقاته هو، وترجع إذا اخترت أي بطاقة هنا") : S.t("الملعب له بطاقاته هو، واللي تختاره هنا ما يظهر عليه")   // R-1098: what happens, in its words
                : getIntent().hasExtra(PLACE) ? S.t("هذا المكان %s من شاشتك، اختر بطاقته من تحت", Digits.of(String.valueOf(place + 1)))   // from the card itself: which one is being changed
                : S.t("اختر مكاناً، ثم اختر بطاقته"));
    }

    /** the places and the cards of the tab, as they are now; the focus stays on its card */
    private void fill() {
        for (int i = 0; i < places.length; i++) places[i].say(i < shown.size() ? shown.get(i) : null);
        List<String> kinds = CardsPlan.kinds(tab, known, parts(), couch() || "tvos".equals(cfg.homeLayout));
        while (cards.size() > kinds.size()) {
            Card gone = cards.remove(cards.size() - 1);
            if (gone.hasFocus()) tabs.get(tab).requestFocus();
            grid.removeView(gone);
        }
        while (cards.size() < kinds.size()) {
            int i = cards.size();
            Card c = new Card(kinds.get(i), -1);
            c.setOnClickListener(v -> { if (COUNTDOWN.equals(c.kind)) ownDate(); else choose(c.kind); });
            FrameLayout.LayoutParams p = at(CARD_W, CARD_H, Dir.start(), TITLE_EDGE + i % 3 * (CARD_W + GAP), AIR + i / 3 * (CARD_H + GAP));
            p.bottomMargin = px(AIR);
            grid.addView(c, p);
            cards.add(c);
        }
        for (int i = 0; i < cards.size(); i++) cards.get(i).say(kinds.get(i));
        for (Tab t : tabs) t.dress();
        hint();
    }

    private void hint() {
        View f = getCurrentFocus();
        Card c = f instanceof Card ? (Card) f : null;
        boolean mine = c != null && c.kind != null && place < shown.size() && c.kind.equals(shown.get(place));
        foot.setText(c != null && c.at >= 0 ? !couch() ? S.t("اختيار يفتح البطاقات، وعلى شاشتك طوّل الضغط على البطاقة وبدّلها") : S.t("اختيار يفتح البطاقات، وعلى شاشتك طوّل الضغط على البطاقة وحرّكها")
                : c != null && COUNTDOWN.equals(c.kind) ? S.t("اختيار يفتحها: تاريخك أنت، أو أقرب المناسبات")
                : mine ? S.t("هذي في مكانها، واختيار يشيلها")
                : c != null && c.example ? S.t("هذا مثال، وعلى شاشتك تطلع بياناتك أنت")
                : couch() ? S.t("البطاقة تظهر مثل ما بتشوفها على شاشتك") : S.t("هذا كلام البطاقة الآن، وشكلها على شاشتك حسب التخطيط"));
    }

    private static final String COUNTDOWN = "countdown";
    private static final int OWN_DATE = 1;

    /** the countdown's card has a page of its own (CountdownActivity): the person's date and name, then the card is put, kept or taken out here */
    private void ownDate() {
        startActivityForResult(new android.content.Intent(this, CountdownActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NO_USER_ACTION)   // (this page stays under it: onUserLeaveHint)
                .putExtra(CountdownActivity.THERE, place < shown.size() && COUNTDOWN.equals(shown.get(place))), OWN_DATE);
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != OWN_DATE || res == RESULT_CANCELED) return;
        boolean there = place < shown.size() && COUNTDOWN.equals(shown.get(place));
        if (there == (res == CountdownActivity.GONE)) choose(COUNTDOWN);   // put, or taken out; a card that is there already stays
        ui.removeCallbacksAndMessages(null); letGo(); words.remove(COUNTDOWN);   // the page with the old date says nothing any more
        final Context app = getApplicationContext();
        io.execute(() -> {   // its new words: the page is asked again with the new date
            CardWords.drop(app, COUNTDOWN);   // the old date's words, on the disk too: hear() reads them back from there
            final ConfigSnapshot now = ConfigSnapshot.read(app).own();
            runOnUiThread(() -> { if (isDestroyed()) return; ui.removeCallbacksAndMessages(null); letGo(); words.remove(COUNTDOWN); take(now); ask(); });
        });
    }

    private void choose(final String kind) {
        final List<String> before = shown, next = CardsPlan.put(shown, place, kind);
        final String said = CardsPlan.said(next, all, before);
        final boolean back = couch() && CouchPlan.NONE.equals(cfg.cardsPlace) && !next.isEmpty();
        shown = next;
        if (next.contains(kind)) place = next.indexOf(kind);   // past the end is the end: the choice is where the card went
        fill();
        final Context app = getApplicationContext();
        io.execute(() -> {
            final boolean ok = LayoutsActivity.write(app, "home_panel", said) && (!back || LayoutsActivity.write(app, "cards_place", CouchPlan.ROW));
            ConfigSnapshot.expire();
            final ConfigSnapshot now = ConfigSnapshot.read(app).own();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!ok) Say.make(this, S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), Toast.LENGTH_LONG).show();
                if (!ok || shown == next) take(now);   // (a later press is on its way: its own answer comes)
            });
        });
    }

    // ---------------------------------------------------------------- the arrows: every one of them said here, whatever the scroll or the direction

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT && k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            View to = next(getCurrentFocus(), k, (k == KeyEvent.KEYCODE_DPAD_LEFT) == Dir.rtl());
            if (to != null) to.requestFocus();
        }
        return true;
    }

    /** {@code on}: a side arrow goes on in the reading direction */
    private View next(View f, int k, boolean on) {
        boolean up = k == KeyEvent.KEYCODE_DPAD_UP, down = k == KeyEvent.KEYCODE_DPAD_DOWN;
        if (f instanceof Tab) {
            int i = ((Tab) f).at;
            return up ? places[place] : down ? cards.isEmpty() ? null : cards.get(0) : tabs.get(Math.max(0, Math.min(tabs.size() - 1, i + (on ? 1 : -1))));
        }
        if (!(f instanceof Card)) return places[place];
        Card c = (Card) f;
        if (c.at >= 0) return up ? null : down ? tabs.get(tab) : places[Math.max(0, Math.min(places.length - 1, c.at + (on ? 1 : -1)))];
        int i = cards.indexOf(c), n = cards.size();
        if (up) return i < 3 ? tabs.get(tab) : cards.get(i - 3);
        if (down) return i / 3 < (n - 1) / 3 ? cards.get(Math.min(n - 1, i + 3)) : null;
        int to = i + (on ? 1 : -1);
        return to < 0 || to >= n || to / 3 != i / 3 ? null : cards.get(to);
    }

    // ---------------------------------------------------------------- the cards' own page, never seen: what each card says now

    /** the page with every card the tabs have, once; its words are taken a few times, kept, and it goes */
    private int askTurn;
    private void ask() {
        if (web != null) return;
        final int turn = ++askTurn;   // a later ask (another list of cards) wins over one still on its way
        final Context app = getApplicationContext();
        final String wanted = HomeCardChoice.url(new String[] {cfg.fragment == null ? "" : parts(), String.join(",", CardsPlan.kinds(0, known, parts(), false))});
        io.execute(() -> {   // the screensaver's newer page may be copied here (over 1 MB): never on the screen's thread
            final String u = HomePage.fresh(app, wanted);
            runOnUiThread(() -> { if (turn == askTurn && !isFinishing() && !isDestroyed()) ask(u); });
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private void ask(String u) {
        if (web != null) return;
        WebView made = u == null || !u.contains("#") ? null : WebViews.make(this);
        if (made == null) return;   // no WebView on this TV: the kept words and the examples
        web = made;
        final String url = u + "&row=1&gallery=1" + HomeCard.couchQuery(this, false);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setFocusable(false);
        web.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        web.setVisibility(View.INVISIBLE);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        android.webkit.WebSettings s = web.getSettings();   // as the home's own cards (HomeCard.create)
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { if (v == web) letGo(); else v.destroy(); return true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                WebResourceResponse fixed = HomeCard.served(CardsActivity.this, r, url);
                if (fixed != null) return fixed;
                NetLog.count(r.getUrl().toString());
                return super.shouldInterceptRequest(v, r);
            }
        });
        root.addView(web, 0, at(CouchPlan.WIDTH, CouchPlan.CARD_H, Dir.start(), 0, 0));
        if (inFront) { web.onResume(); web.resumeTimers(); }   // the home's own page paused every page's timers as it left (process-wide), and onResume was before this one was made
        web.loadUrl(ScreenFit.page(web, url));
        for (int i = 0; i < ASK_MS.length; i++) {
            final boolean last = i == ASK_MS.length - 1;
            ui.postDelayed(() -> hear(last), ASK_MS[i]);
        }
    }

    private void hear(final boolean last) {
        if (web == null) return;
        final Context app = getApplicationContext();
        final WebView asked = web;
        web.evaluateJavascript("typeof cardWords==='function'?cardWords():''", v -> {
            if (asked != web || isDestroyed()) return;   // let go meanwhile: its words are of an older choice
            if (last) letGo();
            io.execute(() -> {
                CardWords.keep(app, v);
                final Map<String, CardWords> w = CardWords.read(app);
                runOnUiThread(() -> { if (!isDestroyed()) { words = w; fill(); } });
            });
        });
    }

    private void letGo() {
        if (web == null) return;
        root.removeView(web);
        web.destroy();
        web = null;
    }

    private boolean inFront;

    @Override protected void onResume() {
        super.onResume();
        inFront = true;
        if (web != null) { web.onResume(); web.resumeTimers(); }
    }

    @Override protected void onPause() {
        super.onPause();
        inFront = false;
        if (web != null) { web.onPause(); web.pauseTimers(); }
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        letGo();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- what is on the screen

    /** a card: one of the home's places ({@code at} 0 to 2) or one to choose ({@code at} -1) */
    private final class Card extends View {
        final int at;
        String kind;
        boolean example;
        private CardWords w;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Card(String kind, int at) {
            super(CardsActivity.this);
            this.at = at;
            this.kind = kind;
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(RADIUS)); } });
        }

        void say(String k) {
            kind = k;
            CardWords own = k == null ? null : words.get(k);
            String[] e = k == null || own != null ? null : CardExamples.example(k);
            example = e != null;
            String on = at < 0 && shown.contains(k) ? "✓ " : "";
            if (k == null) w = new CardWords("", S.t("مكان فاضي"));
            else if (own != null) w = new CardWords(on + ("smart".equals(k) || "today".equals(k) || "prayerrow".equals(k) ? S.tv(CardExamples.name(k)) : own.label), own.main, own.side).with(own.figure);
            else if (e == null) w = new CardWords(on, k);
            else {
                String[] side = new String[e.length - 2];
                for (int i = 0; i < side.length; i++) side[i] = Digits.of(S.tv(e[i + 2]));
                w = new CardWords(on + S.tv(e[0]) + S.sep() + S.t("مثال"), Digits.of(S.tv(e[1])), side).with(CardExamples.figure(k));
            }
            String said = k == null ? w.main : (own != null && !w.label.contains(S.tv(CardExamples.name(k))) ? S.tv(CardExamples.name(k)) + S.sep() : "") + w.label + S.sep() + w.main + (w.side.length > 0 ? S.sep() + String.join(" ", w.side) : "");
            if (!on.isEmpty()) said = said.replace(on, "") + S.sep() + S.t("على شاشتك");
            setContentDescription(at < 0 ? said : S.t("المكان %s", Digits.of(String.valueOf(at + 1))) + S.sep() + said);
            setSelected(at >= 0 && at == place);
            if (at >= 0) pose();
            invalidate();
        }

        @Override protected void onDraw(Canvas g) {
            boolean has = hasFocus();
            float k = getHeight() / (float) CARD_H, r = RADIUS * k;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(has ? look.focus : look.panel);
            g.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), r, r, paint);
            if (here() && !has) {   // R-1380: the place a card would go to: a brighter block, and bigger (pose); never a line round it
                paint.setColor(GlassStyle.chosen(look));
                g.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), r, r, paint);
            }
            int ink = has ? look.onFocus : look.text, soft = has ? look.onFocusSub : here() ? look.text : look.sub;
            float in = 28 * k, s = k * Math.min(1.15f, big);
            if (w == null) return;
            if (kind == null) CardFace.line(g, w.main, in, getWidth() - in, getHeight() / 2f, CardFace.ink(regular, 26, soft, s), true, getWidth() - 2 * in);
            else CardFace.draw(g, in, getWidth() - in, getHeight() / 2f, w, regular, medium, ink, soft, s);
        }

        private boolean here() { return at >= 0 && at == place; }

        /** the chosen place stays as large as the focus made it, until another is chosen */
        void pose() {
            float to = hasFocus() || here() ? GROW : 1f;
            animate().scaleX(to).scaleY(to).setDuration(120).start();
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            if (has && at >= 0 && at != place) { place = at; which(); for (Card c : places) { c.setSelected(c.at == place); c.pose(); c.invalidate(); } }
            pose();
            setElevation(has ? px(16) : 0);
            if (has) { hint(); if (at < 0) requestRectangleOnScreen(new android.graphics.Rect(0, -px(AIR), getWidth(), getHeight() + px(AIR))); }
            invalidate();
        }
    }

    /** a tab: the cards under it follow the focus */
    private final class Tab extends TextView {
        final int at;

        Tab(int at) {
            super(CardsActivity.this);
            this.at = at;
            setId(View.generateViewId());
            setText(S.tv(CardExamples.TABS[at]));
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(28) * Math.min(1.1f, big));
            setTypeface(medium);
            setIncludeFontPadding(false);
            setSingleLine(true);
            setGravity(android.view.Gravity.CENTER);
            setPadding(px(28), 0, px(28), 0);
            setFocusable(true);
            setClickable(true);
            setOnClickListener(v -> { if (!cards.isEmpty()) cards.get(0).requestFocus(); });
        }

        void dress() {
            boolean has = hasFocus();
            android.graphics.drawable.GradientDrawable d = GlassPaint.fill(CardsActivity.this, has ? look.focus : at == tab ? GlassStyle.chosen(look) : look.panel, 0, 0);
            d.setCornerRadius(px(24));
            setBackground(d);
            setTextColor(has ? look.onFocus : at == tab ? look.text : look.sub);
            setSelected(at == tab);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            if (has && tab != at) { tab = at; ((ScrollView) grid.getParent()).scrollTo(0, 0); fill(); } else dress();
            if (has) hint();
        }
    }
}
