package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * «الأسواق» (R-1100, the approved picture room.png of 26 Dec 2026): one page with a moving line of the world's markets on top, «أسهمي» with «محفظتي» and «العملات» beside it, and under them the
 * trading room (MarketRoom): the person's stocks, the big screen that follows the remote, the 30 companies as blocks; or the wallet, or the currencies. OK on any stock opens its card.
 * It opens with OK on the home's stocks card and from the settings («المزيد ‹ المباريات والأسواق ‹ صفحة الأسواق»).
 *
 * <p>Only data we already have: CI's markets file (MarketFile), the fixed pegs and Tadawul's public hours. What has no source we have (the sectors, the whole market's
 * turnover, dividends, the companies' announcements, news) is not on the screen at all; the volume and the 52-week range show only when CI keeps them from the same Yahoo answer.
 *
 * <p>«محفظتي» is kept by Portfolio (this app's private prefs, never anywhere else); with «اقفل محفظتي» and a parental PIN, the tab asks for it.
 * {@code am start -n sa.urtv.home/.MarketsActivity} (--es tab market|watch|portfolio).
 */
public class MarketsActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    static final String EXTRA_TAB = "tab";
    static final String[] TABS = {"market", "watch", "portfolio", "fx"};
    /** the screensaver's default watchlist (its Prefs.DEFAULT_STOCKS), for a fragment that says none */
    static final String DEFAULT_STOCKS = "2222,1120,7010,2010";
    /** the markets bar's keys a symbol can be shown as (the page's MARKETS, the screensaver's Prefs.MARKETS) */
    static final String[][] BAR_KEYS = {{"^TASI.SR", "tasi"}, {"2222", "aramco"}, {"GC=F", "gold"}, {"SI=F", "silver"}, {"BZ=F", "oil"}};
    private static final Uri SAVER = Uri.parse("content://sa.urtv.screensaver.config");
    /** the allocation bar's colours, in order (the mockups'), then again */
    private static final int[] ALLOC = {0xFF1F9D5C, 0xFF8FD3B0, 0xFFD4A82A, 0xFF9C7A52, 0xFF5B8FCF, 0xFFB9C4CF, 0xFFC47E9B, 0xFF6FB3B8};

    private GlassStyle.Look look;
    private int TEXT, DIM, ACCENT, UP, DOWN;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MarketData data;
    private int tab;
    private boolean unlocked;   // the PIN was given for «محفظتي» since this screen opened
    private final List<TextView> tabViews = new ArrayList<>();   // «أسهمي» «محفظتي» «العملات»: the words over the page, TAB_OF says whose each is
    private static final int[] TAB_OF = {0, 2, 3};               // 1 was «قائمتي»: «أسهمي» is that list and the market in one page
    private LinearLayout tabRow, actions, content;   // these two, scroll and onScreen are the shown tab's (stand)
    private FrameLayout body;
    private ScrollView scroll;
    private MarketTicker ticker;
    private MarketRoom room;
    private MarketInk ink;
    private int ticks;

    // ---- live prices: while this page (or a stock card on it) is in front, the TV asks Yahoo for the symbols on screen every 30 s (60, then 120 s after
    // failures, the 5-minute file meanwhile); a pause, a stop or turning it off (the choices of a long press) ends it. Nothing is stored: the last good answer lives in `data`.
    private boolean liveOn = true, resumed, shownLive;
    private int liveFails, liveRun;
    private long liveOkAt;
    private java.util.LinkedHashSet<String> onScreen = new java.util.LinkedHashSet<>();
    private LinearLayout cardBlock;
    private TextView cardNote;
    private int cardChart = 96;   // how high the open card's chart is: a live price draws it as high as it was (it grew, and the figures under it went out of the card)
    private String cardCode;
    private final Runnable liveTick = this::liveAsk;

    private boolean liveNow() { return liveOn && MarketData.liveFresh(liveOkAt, System.currentTimeMillis()); }

    /**
     * live mode keeps the screen awake while the page is in front (our screensaver started over it after 45 s of no key, step 27); R-1102: for 20 minutes after the last key, then the
     * screen is let go and the screensaver may come (the owner's page held his TV on all evening)
     */
    private void keepAwake() {
        long since = android.os.SystemClock.elapsedRealtime() - lastKey;
        boolean hold = MarketRules.holds(liveOn, resumed, since);
        main.removeCallbacks(letGo);
        if (hold) main.postDelayed(letGo, MarketRules.LET_GO_MS - since);
        if (hold == held) return;
        held = hold;
        if (hold) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private long lastKey = android.os.SystemClock.elapsedRealtime();
    private boolean held;
    private final Runnable letGo = this::keepAwake;

    private void setLive(boolean on) {
        if (on == liveOn) return;
        liveOn = on;
        keepAwake();
        liveRun++;
        liveFails = 0;
        main.removeCallbacks(liveTick);
        if (on) { if (resumed) main.postDelayed(liveTick, 500); return; }
        liveOkAt = 0;
        MarketData file = MarketFile.last();   // the file's own prices again (memory only)
        if (file != null) data = file;
        redraw();
        header();
    }

    private void liveAsk() {
        if (!liveOn || !resumed || isFinishing() || isDestroyed()) return;
        final int run = liveRun;
        final java.util.LinkedHashSet<String> syms = new java.util.LinkedHashSet<>();
        for (String c : onScreen) syms.add(MarketData.symbol(c));   // the file's and Yahoo's key: 2222 -> 2222.SR
        if (cardCode != null) syms.add(MarketData.symbol(cardCode));
        // a closed exchange's symbols are not asked (Tadawul after hours answers nothing, so «parsed» was never «asked»): they are answered by the file, and the log says so
        final long at0 = System.currentTimeMillis();
        int closed = 0;
        for (java.util.Iterator<String> it = syms.iterator(); it.hasNext(); ) {
            if (!MarketData.openFor(it.next(), at0)) { it.remove(); closed++; }
        }
        if (closed > 0) android.util.Log.i("UrTVMarkets", "live closed=" + closed + " asked=" + syms.size() + " reason=closed");
        if (syms.isEmpty() || data == null) { main.postDelayed(liveTick, MarketData.liveDelay(0, Ram.tier(this))); return; }
        new Thread(() -> {
            java.util.Map<String, MarketData.Live> m = MarketFile.live(syms);   // one request for all of them
            main.post(() -> liveDone(run, m));
        }, "markets-live").start();
    }

    private void liveDone(int run, java.util.Map<String, MarketData.Live> m) {
        if (run != liveRun || !resumed || !liveOn || isFinishing() || isDestroyed()) return;   // paused, stopped or switched off meanwhile: dropped
        long now = System.currentTimeMillis();
        if (m.isEmpty() || data == null) liveFails++;
        else {
            liveFails = 0;
            liveOkAt = now;
            boolean same = MarketData.liveSame(liveOf(data), m);   // nothing new (closed exchange, quiet minute): the whole tab is not built again for it
            MarketData was = data;
            data = data.withLive(m);
            if (same) { for (Kept p : kept) if (p != null && p.of == was) p.of = data; } else redraw();   // R-1105: the same prices: every page has them already
            if (!same && cardCode != null && cardBlock != null && data.of(cardCode) != null) {
                View f = cardBlock.findFocus();
                ViewGroup head = (ViewGroup) cardBlock.getChildAt(0);
                int at = f == null || head == null ? -1 : head.indexOfChild(f) - 1;
                fillChart(cardBlock, null, data.of(cardCode), 40, cardChart, at, MarketData.symbol(cardCode));
            }
        }
        if (shownLive != MarketData.liveFresh(liveOkAt, now)) redraw();   // «مباشر» to «الأسعار متأخرة» (or back) in the footer
        if (cardNote != null) { String t = sourceText(); if (!t.contentEquals(cardNote.getText())) cardNote.setText(t); }
        header();
        main.postDelayed(liveTick, MarketData.liveDelay(liveFails, Ram.tier(this)));
    }

    /** the live prices a data object holds, as a map (to put them over a newer file) */
    private static java.util.Map<String, MarketData.Live> liveOf(MarketData m) {
        java.util.Map<String, MarketData.Live> out = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<String, Long> e : m.liveAt.entrySet()) {
            MarketData.Quote q = m.quotes.get(e.getKey());
            if (q != null) out.put(e.getKey(), new MarketData.Live(q.p, q.v, e.getValue()));
        }
        return out;
    }

    private String sourceText() {
        shownLive = liveOn && MarketData.liveFresh(liveOkAt, System.currentTimeMillis());
        String name = data == null ? "Yahoo Finance" : data.sourceName();
        return shownLive ? S.t("مباشر، المصدر: %s", name) : liveOn ? S.t("الأسعار متأخرة، المصدر: %s", name) : S.t("الأسعار غير مباشرة، المصدر: %s", name);   // «عادي» is a choice, not a delay
    }

    /** a row's live label: Tadawul's «متأخرة ~١٥ د» (delayed at the source), any other market its quote's time; nothing when it is not live */
    private String liveTag(String code) {
        Long at = data == null || !liveOn || !MarketData.liveFresh(liveOkAt, System.currentTimeMillis()) ? null : data.liveAt.get(code);
        if (at == null) return "";
        if ("delayed".equals(MarketData.liveKind(code))) return S.t("متأخرة ~%s د", digits(15));
        Calendar k = Calendar.getInstance(ZoneFix.zone(zone()));
        k.setTimeInMillis(at == 0 ? System.currentTimeMillis() : at);
        return clock(k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE));
    }

    /** the page's prices again. The room takes them into the views it has; the wallet and the currencies are drawn again with the focus and the scroll where they were */
    private void redraw() {
        if (tab < 0) return;
        if (tab == 0) { show(0, false); return; }
        List<View> before = new ArrayList<>();
        collectFocusable(content, before);
        int at = before.indexOf(getCurrentFocus()), sy = scroll.getScrollY();
        if (at < 0 && focusIndexAfter >= 0) at = focusIndexAfter;   // the card that asked for this redraw had the focus: the row that opened it
        show(tab, false);
        List<View> after = new ArrayList<>();
        collectFocusable(content, after);
        if (at >= 0 && at < after.size()) after.get(at).requestFocus();
        else if (!(getCurrentFocus() != null && tabViews.contains(getCurrentFocus()))) {   // nothing of the page had the focus (a dialog just closed): the page's first button
            View to = actions.getChildCount() > 0 ? actions.getChildAt(0) : after.isEmpty() ? null : after.get(0);
            if (to != null) to.requestFocus();
        }
        scroll.post(() -> scroll.scrollTo(0, sy));
    }

    private static void collectFocusable(View v, List<View> out) {
        if (v.isFocusable() && v.getVisibility() == View.VISIBLE) out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collectFocusable(((ViewGroup) v).getChildAt(i), out);
    }

    /** the file again, on the worker, while the page stays open; the same lifecycle guard as the first load */
    private void refreshPrices() {
        final int gen = loadGen;
        new Thread(() -> deliver(gen, MarketFile.load(getApplicationContext(), false)), "markets-refresh").start();
    }

    private final Runnable minute = new Runnable() {
        @Override public void run() {
            header();
            // the phone may edit while the tab is on the screen (and, with «اقفل محفظتي», only after the PIN on this screen)
            if (tab == 2 && (unlocked || !Portfolio.locked(MarketsActivity.this) || !Parental.state(MarketsActivity.this).pinSet)) Portfolio.openEditing(Portfolio.now());
            if (++ticks % 5 == 0) refreshPrices();   // CI's file is new every 5 minutes (a late one shows its own time, no error)
            else if (tab == 0 && !ready(0)) redraw();   // the list was changed from somewhere else
            main.postDelayed(this, 60_000);
        }
    };
    private final Runnable changed = () -> main.post(() -> { if (tab == 2 && !isFinishing()) redraw(); });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        if (Ram.low(this)) liveOn = false;   // a weak TV (a user report on 4.1, lag): «عادي» at first; «مباشر» stays one press away, at most every 60 s
        FrameLayout root = new FrameLayout(this);
        look = GlassSource.pageFor(this, root);   // dark while «صفحات الأسهم والمباريات داكنة» is on (the default)
        TEXT = look.text; DIM = look.sub; ACCENT = look.light ? 0xFF166A45 : OnOff.GREEN_ON_DARK;
        UP = MarketRules.ink(1, MarketRules.ground(look, MarketRules.TILE), 0); DOWN = MarketRules.ink(-1, MarketRules.ground(look, MarketRules.TILE), 0);
        root.setLayoutDirection(Dir.layout());

        ink = new MarketInk(this, look);
        body = new FrameLayout(this);   // the tabs' own pages lie in it, one over the other; one shows (Kept)
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));
        ticker = new MarketTicker(this, ink, Ram.low(this));
        FrameLayout.LayoutParams tk = new FrameLayout.LayoutParams(-1, Math.round(dm().heightPixels * 42 / 540f));
        tk.topMargin = Math.round(dm().heightPixels * 20 / 540f);
        root.addView(ticker, tk);
        root.addView(words(), wordsAt());
        setContentView(root);

        data = MarketFile.last();   // memory only: the files are read on the worker (onResume); until then «جاري التحميل…»
        loading = data == null;
        int start = Arrays.asList(TABS).indexOf(getIntent().getStringExtra(EXTRA_TAB));
        tab = -1;
        want(start < 2 ? 0 : start);
        if (tab == 0) room.enter(); else stands(wordOf(Math.max(0, tab)));
        header();
    }

    private android.util.DisplayMetrics dm() { return getResources().getDisplayMetrics(); }

    /** «أسهمي» «محفظتي» «العملات»: the shown one larger and brighter. Each has the room of its largest size, so nothing beside it moves; the first one's letters begin where the page's do */
    private LinearLayout words() {
        tabRow = new LinearLayout(this);
        tabRow.setLayoutDirection(Dir.layout());
        tabRow.setBaselineAligned(false);
        String[] names = {S.t("أسهمي"), S.t("محفظتي"), S.t("العملات")};
        android.text.TextPaint p = ink.pen(ink.medium, WORD_SP);
        float all = 0, room = dm().heightPixels * 270 / 540f + 2 * dp(WORD_PAD);
        for (String n : names) all += p.measureText(n) + 2 * dp(WORD_PAD);
        wordScale = Math.min(1, room / all);
        p.setTextSize(p.getTextSize() * wordScale);
        wordPx = p.getTextSize();
        for (int i = 0; i < names.length; i++) {
            final int k = TAB_OF[i];
            TextView t = text(names[i], 16, "Medium", DIM);
            t.setId(View.generateViewId());
            t.setFocusable(true);
            t.setGravity(Dir.start() | Gravity.TOP);
            t.setSingleLine(true);
            t.setIncludeFontPadding(false);
            t.setPadding(dp(WORD_PAD), 0, dp(WORD_PAD), 0);
            t.setOnFocusChangeListener((v, has) -> {
                if (has && MarketRules.opens(k, tab, rebuilding, closed(k))) want(k);   // R-1104: a wallet behind the PIN only lights when the remote passes over it
                if (has && k == 0 && tab == 0 && MarketsActivity.this.room != null) MarketsActivity.this.room.on(MarketData.TASI);   // on «أسهمي» itself the big screen shows the market as a whole
                paintTabs();
            });
            t.setOnClickListener(v -> { if (k == 0 && tab == 0) stockCard(MarketData.TASI, S.t("تاسي")); else want(k); });
            final int at = i;
            t.setOnKeyListener((v, code, e) -> e.getAction() == KeyEvent.ACTION_DOWN && wordKey(at, code));
            tabViews.add(t);
            tabRow.addView(t, new LinearLayout.LayoutParams((int) Math.ceil(p.measureText(names[i])) + 2 * dp(WORD_PAD), -1));
        }
        return tabRow;
    }

    private static final int WORD_SP = 20, WORD_PAD = 8;
    private float wordScale = 1, wordPx;   // measured in pixels: from Android 14 large letters grow less than small ones, so a part of a size is not a part of its pixels

    private FrameLayout.LayoutParams wordsAt() {
        float u = dm().heightPixels / 540f;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, Math.round(35 * u), Gravity.TOP | Dir.start());
        p.topMargin = Math.round(74 * u);
        int side = Math.round(dm().widthPixels * 0.05f) - dp(WORD_PAD);
        if (Dir.rtl()) p.rightMargin = side; else p.leftMargin = side;
        return p;
    }

    private TextView wordOf(int k) { return tabViews.get(k == 3 ? 2 : k == 2 ? 1 : 0); }

    /** R-1104: an arrow from a button of the wallet or the currencies, before Android looks for the nearest thing in the window (MarketRules.arrow) */
    private boolean edge(int code) {
        boolean up = code == KeyEvent.KEYCODE_DPAD_UP;
        if (tab <= 0 || !up && code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        View at = content.findFocus();
        if (at == null) return false;
        int dir = up ? View.FOCUS_UP : code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
        View to = android.view.FocusFinder.getInstance().findNextFocus(scroll, at, dir);
        boolean row = false;
        if (to != null && !up) {
            android.graphics.Rect a = new android.graphics.Rect(0, 0, at.getWidth(), at.getHeight()), b = new android.graphics.Rect(0, 0, to.getWidth(), to.getHeight());
            scroll.offsetDescendantRectToMyCoords(at, a);
            scroll.offsetDescendantRectToMyCoords(to, b);
            row = a.top < b.bottom && b.top < a.bottom;
        }
        int go = MarketRules.arrow(up, to != null, row, scroll.canScrollVertically(-1));
        if (go == MarketRules.ANDROID) return false;   // the page scrolls to it by itself
        if (go == MarketRules.WORD) { scroll.scrollTo(0, 0); to = wordOf(tab); }
        if (go != MarketRules.STAY && to.requestFocus(dir)) to.playSoundEffect(android.view.SoundEffectConstants.getContantForFocusDirection(dir));
        return true;
    }

    /** R-1043: at the end of the words the arrow stays; down goes into the page under them, up stays */
    private boolean wordKey(int at, int code) {
        if (code == KeyEvent.KEYCODE_DPAD_UP) return true;
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (TAB_OF[at] != tab) { want(TAB_OF[at]); return true; }   // R-1104: the closed wallet asks for the PIN here, and at OK
            View to = tab == 0 ? null : firstFocusable(content);
            if (tab == 0) room.enter(); else if (to != null) to.requestFocus();
            return true;
        }
        if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        int to = at + (code == Dir.forwardKey() ? 1 : -1);
        if (to >= 0 && to < tabViews.size()) tabViews.get(to).requestFocus();
        return true;
    }

    // ---------------------------------------------------------------- R-1060: a tab is built once and kept; a press brings it back

    /** one tab as it was built: its page (measured and laid out while it is not seen: INVISIBLE, never GONE), the symbols on it, and what it was built from. The room is one view that lives as long as the page */
    private final class Kept {
        final ScrollView scroll = new ScrollView(MarketsActivity.this);
        final LinearLayout content = new LinearLayout(MarketsActivity.this), actions = new LinearLayout(MarketsActivity.this);
        final java.util.LinkedHashSet<String> codes = new java.util.LinkedHashSet<>();
        final ViewGroup page;
        MarketData of;   // the prices in it, and whether they were live
        boolean live;
        String said;

        Kept(MarketRoom room) {
            page = room != null ? room : scroll;
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setFocusable(false);   // R-1048: under an empty wallet DOWN gave the focus to the scroll itself, and no button was marked
            scroll.setClipToPadding(false);
            scroll.setVerticalFadingEdgeEnabled(true);
            scroll.setFadingEdgeLength(dp(20));
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(0, 0, 0, dp(12));
            actions.setGravity(Gravity.CENTER_VERTICAL);
            scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
            if (room == null) {   // the 5 % safe area on the sides and under it, from the real viewport; above it the line and the words
                int side = Math.round(dm().widthPixels * 0.05f);
                p.setMargins(side, Math.round(dm().heightPixels * 118 / 540f), side, Math.round(dm().heightPixels * 0.05f));
            }
            body.addView(page, p);
            shown(false, false);
            if (room == null) under(page);
        }

        /** on the screen, or away; {@code fade}: over FADE_MS, by alpha alone. A tab that goes takes no focus from the first moment */
        void shown(boolean on, boolean fade) {
            page.animate().cancel();
            page.setDescendantFocusability(on ? ViewGroup.FOCUS_AFTER_DESCENDANTS : ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            if (!fade) { page.setAlpha(1f); page.setVisibility(on ? View.VISIBLE : View.INVISIBLE); return; }
            if (on) { if (page.getVisibility() != View.VISIBLE) page.setAlpha(0f); page.setVisibility(View.VISIBLE); }
            page.animate().alpha(on ? 1f : 0f).setDuration(TabKeep.FADE_MS).withLayer().withEndAction(on ? null : () -> { page.setVisibility(View.INVISIBLE); page.setAlpha(1f); }).start();
        }

        void letGo() { page.animate().cancel(); body.removeView(page); }
    }

    private final Kept[] kept = new Kept[TABS.length];

    // ---- R-1106: the moving line and the 30 companies, each shown or not (the person's choice; kept with the list of stocks, in the screensaver's settings)
    private boolean line = true, companies = true;

    private boolean part(String id) { return MarketRules.part(param("stocks_page"), id); }

    /** the parts of the page as the person chose them; nothing is built again: the words, the pages and the room only stand where they should */
    private void parts() {
        boolean l = part("line"), c = part("companies");
        if (l == line && c == companies) return;
        line = l;
        companies = c;
        ticker.setVisibility(line ? View.VISIBLE : View.GONE);
        front();
        FrameLayout.LayoutParams w = wordsAt();
        w.topMargin -= higher();
        tabRow.setLayoutParams(w);
        for (Kept p : kept) if (p != null && p.page != room) under(p.page);
        if (room != null) room.parts(line, companies);
    }

    /** without the line everything under it begins where it was */
    private int higher() { return line ? 0 : Math.round(dm().heightPixels * MarketRoom.UP / 540f); }

    private void under(View page) {
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) page.getLayoutParams();
        p.topMargin = Math.round(dm().heightPixels * 118 / 540f) - higher();
        page.setLayoutParams(p);
    }

    private void turn(String id) {
        String was = param("stocks_page");
        saverSet("stocks_page", MarketRules.turned(was, id), was, () -> toast(S.t("تم الحفظ")), this::redraw);
        redraw();
    }

    /** the page's «content», «actions», «scroll» and «onScreen» are this tab's from now on */
    private void stand(Kept p) { scroll = p.scroll; content = p.content; actions = p.actions; onScreen = p.codes; }

    /** everything but the prices that a tab says: another language, digits or city, live chosen or not, the list of stocks, the wallet, the currencies chosen. In memory, no file is read */
    private String words(int k) {
        return S.lang() + Digits.latin() + Digits.clock24() + zone() + liveOn + loading + (data == null) + (k == 0 ? watchlist() + " " + part("companies") : k == 2 ? Portfolio.mark(this) : k == 3 ? fxChosen() + MarketFile.fxText() : "");
    }

    /** it is kept, and built again now it would say the same, but for prices that came since: good enough to come at the press */
    private boolean keeps(int k) { return kept[k] != null && words(k).equals(kept[k].said); }

    /** and with the prices of now */
    private boolean ready(int k) { return keeps(k) && kept[k].of == data && kept[k].live == liveNow(); }

    private boolean closed(int k) { return k == 2 && !unlocked && Portfolio.locked(this) && Parental.state(this).pinSet; }

    private Kept keep(int k) {
        if (kept[k] == null) {
            kept[k] = new Kept(k == 0 ? room = new MarketRoom(this, ink, Ram.low(this), roomHost) : null);
            if (k == 0) room.parts(line, companies);
        }
        return kept[k];
    }

    private void drop(int k) { if (kept[k] == null || k == 0) return;   // the room is the page's own ground, and light
        kept[k].letGo(); kept[k] = null; }

    /**
     * nobody presses: the shown tab takes the prices that came while it was away, then the tabs beside it are built, one at a time. R-1105: a price is no reason to build a hidden one
     * again (with the market open both were built every 30 seconds while the line on top moved)
     */
    private final Runnable quiet = new Runnable() {
        @Override public void run() {
            if (!resumed || loading || tab < 0 || late >= 0 || isFinishing() || isDestroyed()) return;
            if (keeps(tab) && !ready(tab)) { redraw(); return; }   // comes again by itself (show)
            boolean weak = Ram.low(MarketsActivity.this);
            boolean[] ready = new boolean[TABS.length], shut = new boolean[TABS.length];
            for (int i = 0; i < ready.length; i++) { ready[i] = keeps(i); shut[i] = i == 1 || closed(i); }   // 1: «قائمتي» is in the room
            int k = TabKeep.next(tab, ready, shut, weak);
            if (k < 0) return;
            for (int i = 0; i < kept.length; i++) if (TabKeep.drops(i, tab, k, weak)) drop(i);
            boolean live = shownLive;   // the shown tab's own word (sourceText), not this one's
            keep(k);
            build(k);
            stand(kept[tab]);
            shownLive = live;
            main.postDelayed(this, TabKeep.GAP_MS);
        }
    };

    private void quietSoon() { main.removeCallbacks(quiet); if (resumed) main.postDelayed(quiet, TabKeep.QUIET_MS); }

    /** the tab pressed that is not ready: its word lights in this frame, the page comes in the next (-1: none waits) */
    private int late = -1;
    private final Runnable lateGo = () -> {
        int k = late;
        late = -1;
        if (k >= 0 && k != tab && !isFinishing() && !isDestroyed() && wordOf(k).hasFocus()) show(k, true); else paintTabs();   // the focus went on meanwhile: that word has said its own
    };

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        pressed(e);
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && tab == 0) { if (e.getAction() == KeyEvent.ACTION_UP && !room.carrying()) hold(room.shown()); return true; }
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (late >= 0 && e.getKeyCode() != KeyEvent.KEYCODE_DPAD_LEFT && e.getKeyCode() != KeyEvent.KEYCODE_DPAD_RIGHT) lateGo.run();   // down, OK or back: the tab is there for it
            quietSoon();
            if (edge(e.getKeyCode())) return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** a key, on the page or in one of its boxes: the 20 minutes begin again */
    private void pressed(KeyEvent e) {
        lastKey = android.os.SystemClock.elapsedRealtime();
        if (!held || e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) keepAwake();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (Ram.trimNow(Ram.memory(this), level)) for (int i = 0; i < kept.length; i++) if (i != tab) drop(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Portfolio.listener = changed;
        main.removeCallbacks(minute);
        minute.run();
        resumed = true;
        lastKey = android.os.SystemClock.elapsedRealtime();   // a page that comes to the front was just asked for
        keepAwake();
        front();
        if (builtIn == null) builtIn = S.lang();
        main.removeCallbacks(langWatch);
        main.postDelayed(langWatch, 2000);
        liveRun++;
        liveFails = 0;
        main.removeCallbacks(liveTick);
        if (liveOn) main.postDelayed(liveTick, 1500);   // live while the page is in front
        final int gen = ++loadGen;
        new Thread(() -> {
            android.content.Context app = getApplicationContext();
            Portfolio.mark(app);   // its file is read here, not at the first «محفظتي»
            if (data == null) deliver(gen, MarketFile.cached(app));   // the copy on the TV first (parsed here, not on the UI thread)
            MarketFile.loadDaily(app);   // the year's closes: only here, once a day
            MarketFile.loadFx(app);      // the currencies, once a day (and into memory for the screen)
            deliver(gen, MarketFile.load(app, false));
        }, "markets").start();
    }

    /** which load may still hand its result over: a pause, a stop or a newer load makes an older one drop it */
    private int loadGen;
    private boolean loading = true;

    private void deliver(int gen, MarketData d) {
        main.post(() -> {
            if (gen != loadGen || isFinishing() || isDestroyed()) return;
            loading = false;
            for (Kept p : kept) if (p != null) p.of = null;   // the year's closes may have come with it, in the same object
            if (d != null) data = liveOn && d != data && data != null && !data.liveAt.isEmpty() ? d.withLive(liveOf(data)) : d;   // the file's news, with the live prices kept over it
            redraw();
            header();
        });
    }

    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); front(); }

    /** what moves by itself moves only while the page is in front and nothing lies over it */
    private void front() {
        boolean on = resumed && hasWindowFocus();
        ticker.front(on && line);
        if (room != null) room.front(on);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        main.removeCallbacksAndMessages(null);
        saverQueue.shutdown();   // R-1101: its thread stayed after every page that had saved something; what is in it is still done
    }

    @Override
    protected void onPause() {
        loadGen++;   // a load still running delivers nothing to a page that is not in front
        if (late >= 0) lateGo.run();
        main.removeCallbacks(quiet);
        resumed = false;   // live mode ends with the page being in front
        keepAwake();
        front();
        closeDialogs();
        main.removeCallbacks(langWatch);
        liveRun++;
        main.removeCallbacks(liveTick);
        super.onPause();
        main.removeCallbacks(minute);
        if (Portfolio.listener == changed) Portfolio.listener = null;
    }

    // ---------------------------------------------------------------- the moving line, and what the market does now

    /** the line on top and the session's words, as the prices and the minute are now; what says the same is not drawn again */
    private void header() {
        List<MarketTicker.Item> l = new ArrayList<>();
        if (data != null) {
            for (String[] m : LINE) {
                MarketData.Quote q = data.quotes.get(m[0]);
                if (q != null) l.add(new MarketTicker.Item(Digits.of(S.tv(m[1])), MarketData.show(MarketRules.price(q.p, m[2].length()), Digits.latin()), q.pct()));
            }
            MarketData.Quote gold = data.quotes.get(MarketData.GOLD);
            if (gold != null) l.add(new MarketTicker.Item(S.t("غرام الذهب"), money(gold.p * MarketData.PEG / MarketData.OUNCE_G, 0, S.t("ر.س")), Double.NaN));
        }
        java.util.Map<String, Double> rates = fxRates();
        for (String[] m : RATES) {
            double v = MarketData.convert(1, m[0], "SAR", rates);
            if (!Double.isNaN(v)) l.add(new MarketTicker.Item(S.tv(m[1]), money(v, 2, S.t("ر.س")), Double.NaN));
        }
        ticker.show(l);
        if (tab == 0 && room != null) room.minute();
    }

    /** the line's markets, as the file names them: the key, the name, and a letter for each decimal shown */
    private static final String[][] LINE = {{MarketData.TASI, S.n("تاسي"), "12"}, {MarketData.BRENT, S.n("برنت"), "12"}, {MarketData.GOLD, S.n("الذهب"), ""}, {MarketData.SILVER, S.n("الفضة"), "12"},
        {"^GSPC", S.n("الأمريكي ٥٠٠"), ""}, {"BTC-USD", S.n("بتكوين"), ""}};
    /** and the riyal's rates after them; one we have no rate for is not there */
    private static final String[][] RATES = {{"USD", S.n("الدولار")}, {"EUR", S.n("اليورو")}, {"GBP", S.n("الإسترليني")}, {"KWD", S.n("الدينار الكويتي")}, {"EGP", S.n("الجنيه المصري")}};

    /**
     * One quiet line under the stock's name: its exchange, open or closed, and until when. The prices are said to be late once, here: by how much the source holds
     * them back while the market is open, or when they were made, when nothing new came for a while.
     */
    private String session(String code) {
        String sym = MarketData.symbol(code), x = MarketData.exchange(sym);
        long now = System.currentTimeMillis();
        if (data == null || data.updated == 0) return loading ? S.t("جاري التحميل…") : S.t("ما فيه أسعار: نحتاج إنترنت");
        StringBuilder s = new StringBuilder();
        boolean open = MarketData.openFor(sym, now), us = "US".equals(x);
        if (us) s.append(open ? S.t("السوق الأمريكي مفتوح") + S.sep() + S.t("يغلق بعد %s", duration(MarketData.until(now, MarketData.usCloseAt(now)))) : S.t("السوق الأمريكي مغلق"));
        else if (open) s.append(S.t("السوق مفتوح")).append(S.sep()).append(S.t("يغلق بعد %s", duration(MarketData.until(now, MarketData.closeAt(now)))));
        else {
            long at = MarketData.nextOpen(now);
            s.append(S.t("السوق مغلق")).append(S.sep()).append(S.t("يفتح %s %s", S.tv(DAYS[Math.min(DAYS.length - 1, MarketData.weekday(at) - 1)]), clock(10, 0)));
        }
        long made = liveNow() && data.liveAt.containsKey(sym) ? liveOkAt : data.updated;
        int late = MarketRules.late(open, "delayed".equals(MarketData.liveKind(sym)), made, now);
        if (late == 1) s.append(S.sep()).append(S.t("الأسعار متأخرة %s دقيقة", digits(15)));
        else if (late == 2) {
            Calendar k = Calendar.getInstance(ZoneFix.zone(zone()));
            k.setTimeInMillis(made);
            s.append(S.sep()).append(S.t("آخر تحديث %s", stamp(k)));
        }
        return s.toString();
    }

    /** Tadawul's trading days, Sunday to Thursday (MarketData.nextOpen is always one of them) */
    private static final String[] DAYS = {S.n("الأحد"), S.n("الاثنين"), S.n("الثلاثاء"), S.n("الأربعاء"), S.n("الخميس")};

    private String duration(int[] hm) {
        return hm[0] > 0 ? S.t("%s س و%s د", digits(hm[0]), digits(hm[1])) : S.t("%s د", digits(hm[1]));
    }

    /** a moment that may not be today: «١٠:٠١ م», «أمس ١٠:٠١ م», «الخميس ١٠:٠١ م» */
    private String stamp(Calendar k) {
        String at = clock(k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE));
        int ago = MarketData.daysAgo(k.getTimeInMillis(), System.currentTimeMillis(), k.getTimeZone());
        if (ago == 0) return at;
        if (ago == 1) return S.t("أمس %s", at);
        if (ago < 7 && k.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return S.t("الجمعة %s", at);   // the day, not the prayer: its English is «Friday» here, «Jumuah» among the prayers (R-1016)
        return ago < 7 ? S.tv(WEEK[k.get(Calendar.DAY_OF_WEEK) - 1]) + " " + at : S.t("قبل أكثر من أسبوع");
    }

    private static final String[] WEEK = {S.n("الأحد"), S.n("الاثنين"), S.n("الثلاثاء"), S.n("الأربعاء"), S.n("الخميس"), S.n("الجمعة"), S.n("السبت")};

    /** a time of day as the clock setting says: 24 hours, or 12 with ص/م */
    private String clock(int h, int m) {
        String mm = (m < 10 ? "0" : "") + m;
        if (Digits.clock24()) return Digits.of(h + ":" + mm);
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return Digits.of(h12 + ":" + mm) + "\u00A0" + (h < 12 ? S.t("ص") : S.t("م"));   // no line break inside a time («10:00 / AM»)
    }

    /** the city's zone from the screensaver's settings, as the clock uses */
    private String zone() {
        String tz = param("tz");
        return ClockZone.valid(tz);
    }

    // ---------------------------------------------------------------- tabs

    /** The tab asked for: «محفظتي» behind the PIN when «اقفل محفظتي» is on and a PIN exists. */
    private void want(int k) {
        if (k == tab) return;
        if (closed(k)) {
            if (tab < 0) show(0, true);   // opened straight on a wallet with a PIN: the page itself stands behind the question
            int back = Math.max(0, tab);
            Parental.confirm(this, Parental.adhanFirst(this), S.n("محفظتي"), () -> { unlocked = true; show(2, true); wordOf(2).requestFocus(); },
                    () -> { if (tab < 0) show(0, true); wordOf(back).requestFocus(); paintTabs(); });
            return;
        }
        if (tab < 0 || keeps(k)) { late = -1; show(k, true); return; }
        boolean waits = late >= 0;
        late = k;
        if (!waits) { tabRow.invalidate(); AfterFrame.run(tabRow, lateGo); }
    }

    /** The same tab drawn again (a button pressed in it): the focus that falls on the tabs while its buttons are rebuilt must not switch the tab («أخفِ المبالغ» jumped to «السوق»). */
    private boolean rebuilding;

    /** a tab's page made (again) in its own place, as the prices and the settings are now */
    private void build(int k) {
        Kept p = kept[k];
        stand(p);
        p.of = data;
        p.live = liveNow();
        p.said = words(k);
        onScreen.clear();
        onScreen.add(MarketData.TASI);
        if (k == 0) { room(); return; }
        content.removeAllViews();
        actions.removeAllViews();
        content.addView(actions, wrap());
        if (k == 3) currencies();
        else portfolio();
        if (data != null && k != 3) content.addView(sourceNote(), gap(16));
    }

    private void show(int k, boolean top) {
        if (k < 0) return;
        final boolean again = k == tab, weak = Ram.low(this);
        final int before = tab;
        if (k == tab) {
            rebuilding = true;
            main.post(() -> main.post(() -> rebuilding = false));   // after the layout that hands the lost focus on
        }
        tab = k;
        late = -1;
        parts();
        paintTabs();
        if (k == 2) Portfolio.openEditing(Portfolio.now());
        boolean ready = !again && keeps(k);   // its prices are those of when it was last seen; the ones of now come as soon as the remote rests (quiet)
        for (int i = 0; i < kept.length; i++) if (!again && TabKeep.drops(i, k, before, weak)) drop(i);
        keep(k);
        if (!ready) build(k);
        stand(kept[k]);
        shownLive = liveNow();
        if (!again) {
            for (int i = 0; i < kept.length; i++) if (i != k && kept[i] != null && kept[i].page.getVisibility() == View.VISIBLE) kept[i].shown(false, i == before && !weak);
            kept[k].shown(true, before >= 0 && !weak);
        }
        quietSoon();
        if (top) scroll.scrollTo(0, 0);
    }

    private void paintTabs() {
        float box = dm().heightPixels * 35 / 540f;
        for (int i = 0; i < tabViews.size(); i++) {
            TextView t = tabViews.get(i);
            boolean on = TAB_OF[i] == tab;
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, MarketRules.word(wordPx, box, on));   // the shown one is larger and brighter; no bar, no line
            android.text.TextPaint p = t.getPaint();   // R-1100: with very large letters the dots of «أسهمي» were cut by the box
            t.setPadding(dp(WORD_PAD), MarketRules.lead(p.ascent(), p.descent(), MarketInk.deep(p), box), dp(WORD_PAD), 0);
            t.setTextColor(t.hasFocus() ? look.onFocus : on ? TEXT : DIM);
            t.setBackground(t.hasFocus() ? GlassPaint.focused(this, look, 12) : null);
            t.setSelected(on);
        }
    }

    /** the focus of a page or a box that is only now being made: some boxes take no focus before their first layout, and then it fell on the first thing there was */
    private static void stands(View v) { v.requestFocus(); if (!v.isFocused()) v.post(v::requestFocus); }

    private static View firstFocusable(View v) {
        if (v.isFocusable() && v.getVisibility() == View.VISIBLE) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { View f = firstFocusable(g.getChildAt(i)); if (f != null) return f; }
        }
        return null;
    }

    // ---------------------------------------------------------------- «أسهمي», the trading room

    /** the prices of now into the room's views; what is asked live: the line on top, the person's stocks and the one on the big screen */
    private void room() {
        for (String[] m : LINE) onScreen.add(m[0]);
        List<MarketRoom.Item> mine = new ArrayList<>();
        for (String code : watchlist()) {
            onScreen.add(code);
            MarketData.Quote q = quote(code);
            mine.add(new MarketRoom.Item(code, S.tv(MarketData.name(code)), q == null ? "—" : roomPrice(q.p), q == null ? Double.NaN : q.pct(), q == null ? new double[0] : q.c));
        }
        List<MarketHeat.Item> all = new ArrayList<>();
        if (companies) for (String[] t : MarketData.TADAWUL) {
            MarketData.Quote q = quote(t[0]);
            if (q != null && q.hasPrev()) all.add(new MarketHeat.Item(t[0], S.tv(t[1]), q.pct(), Double.isNaN(q.vol) ? 0 : q.vol * q.p));
        }
        room.show(mine, all);
        onScreen.add(room.shown());
    }

    private MarketData.Quote quote(String code) { return data == null ? null : data.quotes.get(MarketData.symbol(code)); }

    private String roomPrice(double v) { return MarketData.show(MarketRules.price(v, 2), Digits.latin()); }

    private final MarketRoom.Host roomHost = new MarketRoom.Host() {
        @Override public MarketBoard.Page page(String code, int period) { return board(code, period); }
        @Override public List<String[]> facts(String code) { return known(code); }
        @Override public void open(String code) { stockCard(code, MarketData.TASI.equals(code) ? S.t("تاسي") : null); }
        @Override public void hold(String code) { MarketsActivity.this.hold(code); }
        @Override public void add() { pickMine(); }
        @Override public boolean up() { return tabViews.get(0).requestFocus(); }
        @Override public void on(String code) { onScreen.add(code); }
        @Override public void move(String code, int by, boolean done) { MarketsActivity.this.move(code, by, done); }
    };

    /** a stock over a period for the big screen, from memory: a row's step costs this and one drawing */
    private MarketBoard.Page board(String code, int period) {
        MarketBoard.Page p = new MarketBoard.Page();
        MarketData.Quote q = quote(code);
        String sym = MarketData.symbol(code);
        long now = System.currentTimeMillis();
        p.code = code;
        p.name = MarketData.TASI.equals(code) ? S.t("تاسي") : S.tv(MarketData.name(code));
        p.note = session(code);
        if (q == null) {
            p.price = data == null ? "" : "—";
            if (data != null) p.note = S.t("ما عندنا سعر لهذا السهم");
            p.said = p.name + S.sep() + p.note;
            return p;
        }
        p.periods = MarketData.hasRanges(q);
        p.period = p.periods ? period : MarketData.TODAY;
        MarketData.Range r = MarketData.range(q, p.period);
        p.price = roomPrice(q.p);
        p.pct = r.pct(q.p);
        p.line = r.line;
        p.base = r.base;
        if (p.period == MarketData.TODAY) {
            p.width = MarketRules.day(sym, r.line.length, now);
            p.alive = MarketRules.alive(liveNow(), sym, data.liveAt.containsKey(sym), now);
            if (p.alive && p.line.length > 0) { p.line = p.line.clone(); p.line[p.line.length - 1] = q.p; }   // the line ends at the price beside it: Tadawul's live answer has no line of its own
        }
        String[] ends = ends(p.period, r, sym);
        p.from = ends[0];
        p.to = ends[1];
        p.said = p.name + S.sep() + p.price + (Double.isNaN(p.pct) ? "" : S.sep() + ink.said(p.pct)) + S.sep() + p.note;
        return p;
    }

    /** what is known of a stock's day and year, and nothing else; of the general index: how many of the 30 rose and fell */
    private List<String[]> known(String code) {
        List<String[]> l = new ArrayList<>();
        MarketData.Quote q = quote(code);
        if (q == null) return l;
        // the file's day line is the session before's while this exchange is open and no live answer has replaced it: its open and its ends are not today's
        if (!MarketData.staleSession(MarketData.symbol(code), q.t, System.currentTimeMillis())) {
            if (!Double.isNaN(q.open())) l.add(new String[] {S.t("الافتتاح"), roomPrice(q.open())});
            l.add(new String[] {S.t("أعلى اليوم"), roomPrice(q.high())});
            l.add(new String[] {S.t("أقل اليوم"), roomPrice(q.low())});
        }
        Object[] v = MarketRules.volume(q.vol);
        if (v != null) l.add(new String[] {(Integer) v[1] == 2 ? S.t("مليار سهم") : (Integer) v[1] == 1 ? S.t("مليون سهم") : S.t("ألف سهم"), MarketData.show((String) v[0], Digits.latin())});
        if (MarketData.TASI.equals(code)) {
            int[] b = data.breadth();
            l.add(new String[] {S.t("طلعت من %s", digits(b[0] + b[1] + b[2])), digits(b[0])});
            l.add(new String[] {S.t("نزلت من %s", digits(b[0] + b[1] + b[2])), digits(b[2])});
        } else {
            if (!Double.isNaN(q.yh)) l.add(new String[] {S.t("أعلى السنة"), roomPrice(q.yh)});
            if (!Double.isNaN(q.yl)) l.add(new String[] {S.t("أقل السنة"), roomPrice(q.yl)});
        }
        return l;
    }

    /** a long press on a stock: move it, take it off, or put it in «أسهمي»; and, out of everybody's way, the live prices' own switch */
    private void hold(String code) {
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(MarketData.TASI.equals(code) ? S.t("تاسي") : S.tv(MarketData.name(code)), 24, "Medium", TEXT), wrap());
        List<String> mine = watchlist();
        List<View> b = new ArrayList<>();
        if (mine.contains(code)) {
            if (mine.size() > 1) b.add(button(S.t("انقله"), false, v -> { d.dismiss(); room.lift(code); }));
            b.add(button(S.t("شيله من أسهمي"), false, v -> { d.dismiss(); toggleWatch(code); }));
        } else if (MarketData.validCode(code)) b.add(button(S.t("أضفه إلى أسهمي"), false, v -> { d.dismiss(); toggleWatch(code); }));
        b.add(button(S.t("أضف سهم"), false, v -> { d.dismiss(); pickMine(); }));
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < b.size(); i++) {
            LinearLayout.LayoutParams p = weight(1f, i == 0 ? 0 : 12);
            p.height = -1;   // as high as the one whose words take two lines
            row.addView(b.get(i), p);
        }
        box.addView(row, gap(16));
        box.addView(settingRow(S.t("الأسعار المباشرة"), liveOn ? S.t("مفعّلة، تتجدد وأنت على الصفحة") : S.t("متوقفة، تتجدد كل خمس دقايق"), liveOn, v -> { d.dismiss(); setLive(!liveOn); }), gap(12));
        LinearLayout parts = new LinearLayout(this);
        parts.setOrientation(LinearLayout.VERTICAL);
        two(parts, settingRow(S.t("الشريط المتحرك"), line ? S.t("ظاهر فوق الصفحة") : S.t("مخفي"), line, v -> { d.dismiss(); turn("line"); }));
        two(parts, settingRow(S.t("الشركات الكبيرة"), companies ? S.t("ظاهرة تحت الصفحة") : S.t("مخفية"), companies, v -> { d.dismiss(); turn("companies"); }));
        box.addView(parts, wrap());
        box.addView(button(S.t("رجوع"), false, v -> d.dismiss()), gap(12));
        d.show();
        stands(b.get(0));
    }

    /** the list while a stock is carried; saved once, when it is put down */
    private List<String> carried;

    private void move(String code, int by, boolean done) {
        if (!done) {
            List<String> l = MarketRules.moved(watchlist(), code, by);
            if (l == null) return;
            carried = l;
            redraw();
            return;
        }
        List<String> l = carried;
        carried = null;
        if (l == null) return;
        saverSet("stocks", String.join(",", l), param("stocks"), () -> { toast(S.t("تم الحفظ")); redraw(); }, this::redraw);
        redraw();
    }

    /** one more stock for «أسهمي»: the 30, then every other the prices file has */
    private void pickMine() {
        List<String> codes = new ArrayList<>(), mine = watchlist();
        for (String c : data == null ? new ArrayList<String>() : data.codes()) if (!mine.contains(c)) codes.add(c);
        if (codes.isEmpty()) for (String[] t : MarketData.TADAWUL) if (!mine.contains(t[0])) codes.add(t[0]);
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(S.t("أضف سهم"), 24, "Medium", TEXT), wrap());
        View first = grid(box, 300, codes, code -> { d.dismiss(); toggleWatch(code); });
        box.addView(button(S.t("رجوع"), false, v -> d.dismiss()), gap(16));
        d.show();
        if (first != null) stands(first);
    }

    /**
     * Under a chart (it runs left to right: the start at the left). «اليوم»: «١٠:٠٠ ص — الخط المتقطع: إغلاق أمس — ٣:٠٠ م»; a longer range: its
     * start («قبل أسبوع», «قبل شهر», the year's first day), «الخط المتقطع: أول الفترة», and its last day.
     */
    private View axis(int which, MarketData.Range r, String sym) {
        LinearLayout a = new LinearLayout(this);
        a.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        String[] ends = ends(which, r, sym);
        a.addView(text(ends[0], 13, "Regular", DIM), new LinearLayout.LayoutParams(-2, -2));
        TextView mid = text(which == MarketData.TODAY ? S.t("الخط المتقطع: إغلاق أمس") : S.t("الخط المتقطع: أول الفترة"), 13, "Regular", DIM);
        mid.setGravity(Gravity.CENTER);
        a.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        a.addView(text(ends[1], 13, "Regular", DIM), new LinearLayout.LayoutParams(-2, -2));
        return a;
    }

    /** the two ends of a chart's time; the day's hours are the symbol's own exchange's, in its own time (New York: 9:30 to 4:00) */
    private String[] ends(int which, MarketData.Range r, String sym) {
        boolean us = "US".equals(MarketData.exchange(sym));
        return new String[] {which == MarketData.TODAY ? (us ? S.t("%s، نيويورك", clock(9, 30)) : clock(10, 0)) : which == MarketData.WEEK ? S.t("قبل أسبوع") : which == MarketData.MONTH ? S.t("قبل شهر") : date(r.from),
            which == MarketData.TODAY ? (us ? clock(16, 0) : clock(15, 0)) : date(r.to)};
    }

    private static final String[] MONTHS = {S.n("يناير"), S.n("فبراير"), S.n("مارس"), S.n("أبريل"), S.n("مايو"), S.n("يونيو"), S.n("يوليو"),
        S.n("أغسطس"), S.n("سبتمبر"), S.n("أكتوبر"), S.n("نوفمبر"), S.n("ديسمبر")};

    /** «٣ نوفمبر» (a day of the line, kept as UTC midnight); «» when not known */
    private String date(long ms) {
        if (ms <= 0) return "";
        Calendar k = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        k.setTimeInMillis(ms);
        return Digits.of(String.valueOf(k.get(Calendar.DAY_OF_MONTH))) + " " + S.tv(MONTHS[k.get(Calendar.MONTH)]);
    }

    /** the range each card's chart shows, by its symbol, for as long as the screen is open (R-1101: by its quote it kept every price that had ever been shown) */
    private final java.util.Map<String, Integer> ranges = new java.util.HashMap<>();

    /**
     * A quote's chart with its range tabs (§6: «اليوم / أسبوع / شهر / سنة»; the three longer ones only when the file has the year's daily
     * closes): the title (null: none), the tabs, the price and its change over the range, the line and its axis. A tab redraws the block.
     */
    private View chartBlock(String title, MarketData.Quote q, float priceSp, int chartDp, String sym) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        fillChart(block, title, q, priceSp, chartDp, -1, sym);
        return block;
    }

    private void fillChart(LinearLayout block, String title, MarketData.Quote q, float priceSp, int chartDp, int focusTab, String sym) {
        block.removeAllViews();
        int which = MarketData.hasRanges(q) ? ranges.getOrDefault(sym, MarketData.TODAY) : MarketData.TODAY;
        MarketData.Range r = MarketData.range(q, which);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (title != null) head.addView(text(title, 18, "Medium", TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
        else head.addView(priceLine(q, r, priceSp), new LinearLayout.LayoutParams(0, -2, 1f));   // the card: the price and the ranges on one line, so all it knows fits without scrolling
        View focus = null;
        if (MarketData.hasRanges(q)) {
            String[] names = {S.t("اليوم"), S.t("أسبوع"), S.t("شهر"), S.t("سنة")};
            for (int i = 0; i < names.length; i++) {
                final int k = i;
                final int rest = i == which ? TEXT : DIM;   // the chosen one larger and brighter: no line under it
                TextView t = text(names[i], 17, "Medium", rest);
                t.setId(View.generateViewId());
                t.setFocusable(true);
                t.setClickable(true);
                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(16), dp(8), dp(16), dp(8));
                t.measure(0, 0);   // each has the room of its largest size: nothing beside it moves when another is chosen
                t.setMinWidth(t.getMeasuredWidth());
                t.setMinHeight(t.getMeasuredHeight());
                if (i != which) t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                t.setBackground(GlassPaint.row(this, look, 10));
                t.setOnFocusChangeListener((v, has) -> t.setTextColor(has ? look.onFocus : rest));
                t.setOnClickListener(v -> { ranges.put(sym, k); fillChart(block, title, q, priceSp, chartDp, k, sym); });
                head.addView(t, new LinearLayout.LayoutParams(-2, -2));
                if (i == focusTab) focus = t;
            }
        }
        block.addView(head, wrap());
        if (title != null) block.addView(priceLine(q, r, priceSp), gap(8));
        int c = Double.isNaN(r.pct(q.p)) ? color(q) : way(r.pct(q.p)) == 0 ? DIM : tone(way(r.pct(q.p)));
        block.addView(new MarketChart(this).line(r.line, r.base, c, DIM, true, 2.5f), sized(-1, chartDp, 8));
        block.addView(axis(which, r, sym), gap(8));
        if (focus != null) focus.requestFocus();
    }

    /** the watchlist the screensaver keeps (its «قائمة الأسهم», the stocks card's), in its order */
    private List<String> watchlist() {
        if (carried != null) return new ArrayList<>(carried);
        String raw = param("stocks");
        List<String> out = new ArrayList<>();
        for (String s : (raw == null || raw.isEmpty() ? DEFAULT_STOCKS : raw).split(",")) {
            s = s.trim().toUpperCase(java.util.Locale.ROOT);
            if (MarketData.validCode(s) && !out.contains(s)) out.add(s);
        }
        return out;
    }

    // ---------------------------------------------------------------- «صرف العملات»

    /** every currency the page knows: code and name (the first six are the pegs, the rest need CI's rate); USD and SAR are the converter's ends */
    private static final String[][] CCY = {
        {"USD", S.n("دولار أمريكي")}, {"SAR", S.n("ريال سعودي")}, {"KWD", S.n("دينار كويتي")}, {"AED", S.n("درهم إماراتي")}, {"QAR", S.n("ريال قطري")}, {"BHD", S.n("دينار بحريني")},
        {"OMR", S.n("ريال عماني")}, {"JOD", S.n("دينار أردني")}, {"EGP", S.n("جنيه مصري")}, {"EUR", S.n("يورو")}, {"GBP", S.n("جنيه إسترليني")}, {"TRY", S.n("ليرة تركية")},
        {"INR", S.n("روبية هندية")}, {"PKR", S.n("روبية باكستانية")},
        {"IQD", S.n("دينار عراقي")}, {"MAD", S.n("درهم مغربي")}, {"DZD", S.n("دينار جزائري")}, {"TND", S.n("دينار تونسي")}, {"LYD", S.n("دينار ليبي")}, {"SDG", S.n("جنيه سوداني")},
        {"YER", S.n("ريال يمني")}, {"LBP", S.n("ليرة لبنانية")}, {"SYP", S.n("ليرة سورية")}, {"MRU", S.n("أوقية موريتانية")},
        {"PHP", S.n("بيزو فلبيني")}, {"IDR", S.n("روبية إندونيسية")}, {"BDT", S.n("تاكا بنغلاديشية")}, {"LKR", S.n("روبية سريلانكية")}, {"NPR", S.n("روبية نيبالية")},
        {"MYR", S.n("رينغيت ماليزي")}, {"ETB", S.n("بر إثيوبي")}, {"KES", S.n("شلن كيني")},
        {"JPY", S.n("ين ياباني")}, {"CNY", S.n("يوان صيني")}, {"CHF", S.n("فرنك سويسري")}, {"CAD", S.n("دولار كندي")}, {"AUD", S.n("دولار أسترالي")}, {"SGD", S.n("دولار سنغافوري")},
        {"HKD", S.n("دولار هونغ كونغ")}, {"KRW", S.n("وون كوري")}, {"RUB", S.n("روبل روسي")}, {"ZAR", S.n("راند جنوب أفريقي")},
    };
    /** what shows at first, in this order (the dollar first); the rest are chosen in «اختر العملات» */
    static final String[] FX_DEFAULT = {"USD", "KWD", "AED", "QAR", "BHD", "OMR", "JOD", "EGP", "EUR", "GBP", "TRY", "INR", "PKR"};

    private android.content.SharedPreferences fxPrefs() { return getSharedPreferences("markets_fx", MODE_PRIVATE); }

    private String ccyName(String code) {
        for (String[] c : CCY) if (c[0].equals(code)) return S.tv(c[1]);
        return code;
    }

    /** the currencies chosen for the list, in the order of CCY, USD first; the defaults until the person chooses (saved on this TV only, like the stocks) */
    private List<String> fxChosen() {
        String raw = fxPrefs().getString("list", null);
        List<String> out = new ArrayList<>();
        for (String c : raw == null ? FX_DEFAULT : raw.split(",")) for (String[] k : CCY) if (k[0].equals(c.trim()) && !out.contains(k[0]) && !"SAR".equals(k[0])) out.add(k[0]);
        return out;
    }

    private java.util.Map<String, Double> fxRates() {
        String t = MarketFile.fxText();
        if (fxRead == null || t != fxOf) { fxOf = t; fxRead = MarketData.parseFx(t); }
        return fxRead;
    }

    private String fxOf;
    private java.util.Map<String, Double> fxRead;

    /** «1 دولار أمريكي = ٣٫٧٥ ريال» : the rate of one unit against the riyal, «—» when the file has none */
    private String fxVsSar(String code, java.util.Map<String, Double> rates) {
        return MarketData.show(MarketData.fxNumber(MarketData.convert(1, code, "SAR", rates)), Digits.latin());
    }

    private void currencies() {
        final java.util.Map<String, Double> rates = fxRates();
        actions.addView(button(S.t("حوّل"), true, v -> converter(fxPrefs().getString("from", "USD"), fxPrefs().getString("to", "SAR"))), buttonParams(0));
        actions.addView(button(S.t("اختر العملات"), false, v -> chooseCurrencies()), buttonParams(12));
        long at = MarketData.fxUpdated(MarketFile.fxText());
        Calendar k = Calendar.getInstance(ZoneFix.zone(zone()));
        k.setTimeInMillis(at);
        TextView made = text(S.t("الأسعار مقابل الريال السعودي") + S.sep() + (at == 0 ? S.t("ما فيه أسعار: نحتاج إنترنت") : S.t("آخر تحديث %s", stamp(k))), 14, "Regular", DIM);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -2, 1f);
        mp.setMarginStart(dp(20));
        actions.addView(made, mp);
        MarketData.Quote gq = data == null ? null : data.quotes.get(MarketData.GOLD);
        LinearLayout row = null;
        int i = 0;
        for (String code : fxChosen()) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(12), dp(16), dp(12));
            LinearLayout nm = new LinearLayout(this);   // the name and its rate on one line; what else is known has the tile's whole width under them
            nm.setGravity(Gravity.CENTER_VERTICAL);
            nm.addView(text(ccyName(code), 17, "Medium", TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(nm, wrap());
            r.addView(ltrStart(text(MarketData.pegged(code) ? code + S.sep() + S.t("مربوط بالدولار") : code, 13, "Regular", DIM)), wrap());
            double gram = MarketData.goldGram(gq == null ? Double.NaN : gq.p, code, rates);   // a gram of gold in this currency (KWD, BHD…: 4.1 reports)
            if (!Double.isNaN(gram)) r.addView(text(S.t("غرام الذهب %s", MarketData.show(MarketData.fxNumber(gram), Digits.latin())), 13, "Regular", DIM), wrap());
            TextView v = text(fxVsSar(code, rates), 22, "Medium", TEXT);
            v.setSingleLine(true);
            v.setGravity(Dir.end());
            nm.addView(ltr(v), new LinearLayout.LayoutParams(-2, -2));
            r.setId(View.generateViewId());
            r.setFocusable(true);
            r.setClickable(true);
            GlassPaint.card(r, look, 14);
            r.setOnClickListener(x -> converter(code, "SAR"));
            if (i % ACROSS == 0) { row = new LinearLayout(this); row.setBaselineAligned(false); content.addView(row, gap(i == 0 ? 14 : 8)); }
            row.addView(r, new LinearLayout.LayoutParams(0, -1, 1f));
            if (i++ % ACROSS > 0) ((LinearLayout.LayoutParams) r.getLayoutParams()).setMarginStart(dp(8));
        }
        for (; row != null && i % ACROSS > 0; i++) {   // R-1105: as high as the row like the tiles: else a row that is not full was no higher than these, nothing
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            p.setMarginStart(dp(8));
            row.addView(new View(this), p);
        }
        content.addView(text(S.t("أسعار يومية، المصدر: Yahoo Finance. الريال والدرهم والريال القطري والدينار البحريني والريال العماني والدينار الأردني مربوطة بالدولار."), 12, "Regular", DIM), gap(14));
    }

    /** currencies beside one another */
    private static final int ACROSS = 3;

    /** «اختر العملات»: each currency a row that turns on and off (the on mark), saved on this TV */
    /** the picker drawn again after a pick keeps the pick's row focused and the list where it was (it jumped to the top, step 28) */
    private String pickedCode;
    private int pickedScroll;

    private void chooseCurrencies() {
        final String keepCode = pickedCode;
        final int keepScroll = pickedScroll;
        pickedCode = null;
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(S.t("اختر العملات"), 24, "Medium", TEXT), wrap());
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rows);
        final List<String> chosen = new ArrayList<>(fxChosen());
        final boolean[] changed = {false}, again = {false};
        View first = null, kept = null;
        for (String[] c : CCY) {
            if (c[0].equals("SAR")) continue;
            final String code = c[0];
            View[] holder = new View[1];
            // the state word first and green while on, with the three green triangles at the start (toggle style I, as everywhere in the settings)
            holder[0] = settingRow(ccyName(code), (chosen.contains(code) ? S.t("مفعّلة") : S.t("متوقفة")) + S.sep() + code, chosen.contains(code), v -> {
                if (chosen.contains(code)) chosen.remove(code); else chosen.add(code);
                List<String> ordered = new ArrayList<>();
                for (String[] k : CCY) if (chosen.contains(k[0])) ordered.add(k[0]);
                fxPrefs().edit().putString("list", String.join(",", ordered)).apply();
                changed[0] = true;
                again[0] = true;
                pickedCode = code;
                pickedScroll = sv.getScrollY();
                d.dismiss();
                chooseCurrencies();   // drawn again with the mark moved
            });
            if (first == null) first = holder[0];
            if (code.equals(keepCode)) kept = holder[0];
            two(rows, holder[0]);
        }
        lastOfTwo(rows);
        box.addView(sv, sized(-1, 300, 12));   // the list leaves room for the button under it on a 1080p screen (at 380 the button was squeezed to 64 px and its label vanished)
        box.addView(button(S.t("تم"), true, v -> d.dismiss()), gap(16));
        d.setOnDismissListener(x -> {
            if (changed[0]) redraw();
            if (again[0]) return;   // a row was pressed: the list opens again, the page behind keeps what it has
            main.post(() -> { View b = actions.getChildCount() > 1 ? actions.getChildAt(1) : null; if (b != null && !isFinishing()) b.requestFocus(); });   // back on «اختر العملات»
        });
        d.show();
        if (kept != null) {
            final View k = kept;
            k.requestFocus();
            sv.post(() -> sv.scrollTo(0, keepScroll));
        } else if (first != null) first.requestFocus();
    }

    /** one currency picked from the whole list, for the converter's two ends */
    private void pickCurrency(java.util.function.Consumer<String> done) {
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(S.t("اختر العملة"), 24, "Medium", TEXT), wrap());
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rows);
        View first = null;
        for (String[] c : CCY) {
            final String code = c[0];
            View row = settingRow(ccyName(code), code, false, v -> { d.dismiss(); done.accept(code); });
            if (first == null) first = row;
            two(rows, row);
        }
        lastOfTwo(rows);
        box.addView(sv, sized(-1, 380, 12));
        d.show();
        if (first != null) stands(first);
    }

    /** the converter: an amount typed with the number pad (or the remote's digits), two currencies, the result through the dollar; the two ends are kept on this TV */
    private void converter(String from0, String to0) {
        final java.util.Map<String, Double> rates = fxRates();
        final String[] ends = {from0, to0};
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        LinearLayout[] half = halves(box);   // the amount and its two ends, the number pad beside them
        half[0].addView(text(S.t("حوّل العملات"), 24, "Medium", TEXT), wrap());
        final StringBuilder amount = new StringBuilder("1");
        final boolean[] untouched = {true};   // the first key replaces the 1 that shows at first
        final TextView shown = ltrStart(text("", 30, "Medium", TEXT)), result = ltrStart(text("", 22, "Medium", ACCENT)), fromB = (TextView) button("", false, null), toB = (TextView) button("", false, null);
        Runnable paint = () -> {
            fromB.setText(ccyName(ends[0]) + S.sep() + ends[0]);
            toB.setText(ccyName(ends[1]) + S.sep() + ends[1]);
            shown.setText(MarketData.show(MarketData.typedAmount(amount.toString()), Digits.latin()) + " " + ends[0]);
            double a = amount.length() == 0 ? 0 : Double.parseDouble(amount.toString().endsWith(".") ? amount + "0" : amount.toString());
            double r = MarketData.convert(a, ends[0], ends[1], rates);
            result.setText("= " + MarketData.show(MarketData.fxNumber(r), Digits.latin()) + " " + ends[1]);   // «—» when a rate is missing, never 0
            fxPrefs().edit().putString("from", ends[0]).putString("to", ends[1]).apply();
        };
        fromB.setOnClickListener(v -> pickCurrency(c -> { ends[0] = c; paint.run(); }));
        toB.setOnClickListener(v -> pickCurrency(c -> { ends[1] = c; paint.run(); }));
        View swap = button("⇄", false, v -> { String t = ends[0]; ends[0] = ends[1]; ends[1] = t; paint.run(); });
        half[0].addView(fromB, gap(12));
        half[0].addView(swap, gap(8));
        half[0].addView(toB, gap(8));
        half[0].addView(shown, gap(12));
        half[0].addView(result, gap(4));
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "⌫"};
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        View five = null;
        for (int r = 0; r < 4; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setLayoutDirection(Dir.layout());
            line.setBaselineAligned(false);   // every key is one box: aligned on their baselines the keys with the bigger «٫» pushed the others 8 px down and cut their bottoms (step 30)
            for (int c = 0; c < 3; c++) {
                final String key = keys[r * 3 + c];
                View b = button(padLabel(key), false, v -> {
                    if (untouched[0] && !key.equals("⌫")) { amount.setLength(0); untouched[0] = false; }
                    if (key.equals("⌫")) { untouched[0] = false; if (amount.length() > 0) amount.setLength(amount.length() - 1); }
                    else if (key.equals(".")) { if (amount.indexOf(".") < 0 && amount.length() < 12) amount.append(amount.length() == 0 ? "0." : "."); }
                    else if (amount.length() < 12) { if (amount.toString().equals("0")) amount.setLength(0); amount.append(key); }
                    paint.run();
                });
                ((TextView) b).setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
                padStyle((TextView) b, key, 22);
                if (key.equals("5")) five = b;
                line.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1f));
                if (c > 0) ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginStart(dp(8));
            }
            pad.addView(line, gap(r == 0 ? 0 : 8));
        }
        half[1].addView(pad, wrap());
        d.setOnKeyListener((di, keyCode, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) { if (untouched[0]) { amount.setLength(0); untouched[0] = false; } if (amount.length() < 12) amount.append((char) ('0' + keyCode - KeyEvent.KEYCODE_0)); paint.run(); return true; }
            if (keyCode == KeyEvent.KEYCODE_DEL) { if (amount.length() > 0) amount.setLength(amount.length() - 1); paint.run(); return true; }
            return false;
        });
        paint.run();
        d.show();
        if (five != null) five.requestFocus();
    }

    // ---------------------------------------------------------------- «محفظتي»

    private void portfolio() {
        boolean hide = Portfolio.hidden(this);
        // the wallet's own buttons, under the words: add, hide the amounts, the choices
        actions.addView(button(S.t("أضف سهمًا"), false, v -> pick()), buttonParams(0));
        final View hideBtn = button(hide ? S.t("أظهر المبالغ") : S.t("أخفِ المبالغ"), false, v -> {
            Portfolio.setHidden(this, !Portfolio.hidden(this));
            show(2, false);
            actions.getChildAt(1).requestFocus();   // «أخفِ/أظهر المبالغ» stays under the focus
        });
        actions.addView(hideBtn, buttonParams(12));
        actions.addView(button(S.t("خيارات محفظتي"), false, v -> options()), buttonParams(12));

        List<Holdings.Holding> all = Portfolio.load(this);
        if (all.isEmpty()) {
            LinearLayout e = card();
            e.addView(text(S.t("لا أسهم في محفظتك بعد"), 20, "Medium", TEXT), wrap());
            e.addView(text(S.t("اضغط أضف سهمًا، أو أضفها من جوالك: افتح التحكم من الجوال وامسح الرمز، ثم اختر محفظتي."), 15, "Regular", DIM), gap(8));
            content.addView(e, gap(14));
            content.addView(privacyNote(), gap(14));
            return;
        }
        Holdings.Totals t = Holdings.totals(all, data == null ? null : data::of);

        LinearLayout sum = card();
        LinearLayout figs = new LinearLayout(this);
        figs.addView(figure(S.t("القيمة الإجمالية"), hide ? null : money(t.value, 2, S.t("ر.س")), Double.NaN, 34), new LinearLayout.LayoutParams(0, -2, 1f));
        figs.addView(figure(S.t("الربح الكلي"), hide ? null : signedMoney(t.gain), t.gainPct, 26), new LinearLayout.LayoutParams(0, -2, 1f));
        figs.addView(figure(S.t("اليوم"), hide ? null : signedMoney(t.day), t.dayPct, 26), new LinearLayout.LayoutParams(0, -2, 1f));
        sum.addView(figs, wrap());
        float[] w = new float[t.rows.size()];
        int[] cols = new int[t.rows.size()];
        LinearLayout legend = new LinearLayout(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < t.rows.size(); i++) {
            Holdings.Row r = t.rows.get(i);
            w[i] = (float) Math.max(0, r.valueSar);
            cols[i] = ALLOC[i % ALLOC.length];
            if (i < 8) legend.addView(legendItem(cols[i], S.tv(MarketData.name(r.h.code)), t.share(r)), new LinearLayout.LayoutParams(-2, -2));
        }
        sum.addView(new MarketChart(this).bar(w, cols, 0), sized(-1, 12, 16));
        sum.addView(legend, gap(12));
        content.addView(sum, gap(14));

        LinearLayout table = card();
        table.setPadding(dp(16), dp(16), dp(16), dp(12));
        LinearLayout hd = new LinearLayout(this);
        hd.setPadding(dp(16), 0, dp(16), dp(8));
        String[] heads = {S.t("السهم"), S.t("الكمية"), S.t("متوسط التكلفة"), S.t("السعر"), S.t("القيمة"), S.t("الربح"), S.t("اليوم")};
        for (int i = 0; i < heads.length; i++) hd.addView(text(heads[i], 13, "Regular", DIM), new LinearLayout.LayoutParams(0, -2, COLS[i]));
        table.addView(hd, wrap());
        for (Holdings.Row r : t.rows) table.addView(holdingRow(r, hide), gap(4));
        LinearLayout foot = new LinearLayout(this);
        foot.setPadding(dp(16), dp(12), dp(16), 0);
        foot.addView(privacyNote(), new LinearLayout.LayoutParams(0, -2, 1f));
        boolean anyUsd = false;
        for (Holdings.Holding h : all) anyUsd |= h.usd();
        if (anyUsd) foot.addView(text(S.t("الأسهم الأمريكية بالدولار، والمجموع بالريال على سعر الربط %s", MarketData.show("3.75", Digits.latin())), 13, "Regular", DIM),
                new LinearLayout.LayoutParams(-2, -2));
        table.addView(foot, wrap());
        content.addView(table, gap(12));
    }

    /** 1 a gain, -1 a loss, 0 for what is written «0.00» or not known: nothing changed is neither green nor red, and has no sign */
    private static int way(double v) { return v >= 0.005 ? 1 : v <= -0.005 ? -1 : 0; }
    private int tone(int way) { return way > 0 ? UP : way < 0 ? DOWN : TEXT; }
    private static String plus(double v) { return way(v) == 0 && !Double.isNaN(v) ? "0.00" : MarketData.signed(v, 2); }

    private static final float[] COLS = {1.5f, 0.6f, 0.9f, 0.8f, 1.1f, 1f, 0.8f};

    private View holdingRow(Holdings.Row r, boolean hide) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(16), dp(8));
        String code = r.h.code;
        row.setTag(code);   // after «احفظ» the focus goes to this row (focusHolding)
        LinearLayout nm = new LinearLayout(this);
        nm.setOrientation(LinearLayout.VERTICAL);
        nm.addView(text(S.tv(MarketData.name(code)), 18, "Medium", TEXT), wrap());
        nm.addView(ltrStart(text(r.h.usd() ? S.t("%s، بالدولار", code) : code, 13, "Regular", DIM)), wrap());
        row.addView(nm, new LinearLayout.LayoutParams(0, -2, COLS[0]));
        String dots = "••••";
        row.addView(ltrStart(text(hide ? "••" : MarketData.show(trim(r.h.qty()), Digits.latin()), 16, "Regular", TEXT)), new LinearLayout.LayoutParams(0, -2, COLS[1]));
        row.addView(ltrStart(text(hide ? dots : price(r.h.avg()), 16, "Regular", TEXT)), new LinearLayout.LayoutParams(0, -2, COLS[2]));
        row.addView(ltrStart(text(Double.isNaN(r.price) ? "—" : price(r.price), 16, "Medium", TEXT)), new LinearLayout.LayoutParams(0, -2, COLS[3]));
        row.addView(ltrStart(text(hide ? dots : (r.h.usd() ? "$ " : "") + price(r.value), 16, "Regular", TEXT)), new LinearLayout.LayoutParams(0, -2, COLS[4]));
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        int gc = tone(way(r.gain));
        g.addView(ltrStart(text(hide ? dots : MarketData.show(plus(r.gain), Digits.latin()), 14, "Medium", gc)), wrap());
        g.addView(ltrStart(text(MarketData.show(plus(r.gainPct) + "%", Digits.latin()), 13, "Regular", gc)), wrap());
        row.addView(g, new LinearLayout.LayoutParams(0, -2, COLS[5]));
        boolean dayKnown = !Double.isNaN(r.dayPct);
        int dc = !dayKnown ? DIM : tone(way(r.day));
        String day = !dayKnown ? "—" : hide ? plus(r.dayPct) + "%" : plus(r.day);
        final TextView dayView = ltrStart(text(MarketData.show(day, Digits.latin()), 15, "Medium", dc));
        row.addView(dayView, new LinearLayout.LayoutParams(0, -2, COLS[6]));
        focusRow(row, 12);
        final TextView[] tinted = {(TextView) g.getChildAt(0), (TextView) g.getChildAt(1), dayView};
        final int[] way = {way(r.gain), way(r.gain), dayKnown ? way(r.day) : 0};
        final View.OnFocusChangeListener inks = row.getOnFocusChangeListener();
        row.setOnFocusChangeListener((v, has) -> {   // R-1103: a gain and a loss keep their colours on the solid block, in the shade that reads there
            inks.onFocusChange(v, has);
            if (has) for (int i = 0; i < 3; i++) if (way[i] != 0) tinted[i].setTextColor(MarketRules.ink(way[i], MarketRules.ground(look, MarketRules.FOCUS), 0));
        });
        row.setOnClickListener(v -> stockCard(code, null));
        return row;
    }

    private View privacyNote() {
        return text(S.t("تبقى في هذا التلفزيون بس، وما تنرسل في أي تقرير ولا تنتقل مع الإعدادات"), 13, "Regular", DIM);
    }

    /** a total: its name, the amount (null: hidden «••••»), and the percent beside it (NaN: none) */
    private View figure(String name, String amount, double pct, float sp) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.addView(text(name, 15, "Regular", DIM), wrap());
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.BOTTOM);
        int c = tone(way(pct));
        TextView big = text(amount == null ? "••••" : amount, sp, "Medium", c);
        big.setIncludeFontPadding(false);
        line.addView(ltr(big), new LinearLayout.LayoutParams(-2, -2));
        if (!Double.isNaN(pct)) {
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
            pp.setMarginStart(dp(12));
            line.addView(ltr(text(MarketData.show(plus(pct) + "%", Digits.latin()), 15, "Regular", c)), pp);
        }
        f.addView(line, gap(8));
        return f;
    }

    private View legendItem(int color, String name, double share) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        View sw = new View(this);
        sw.setBackground(GlassPaint.fill(this, color, 3, 0));
        l.addView(sw, new LinearLayout.LayoutParams(dp(12), dp(12)));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-2, -2);
        np.setMarginStart(dp(8));
        np.setMarginEnd(dp(24));
        l.addView(text(name + " " + MarketData.show(Math.round(share) + "%", Digits.latin()), 14, "Regular", TEXT), np);
        return l;
    }

    // ---------------------------------------------------------------- the stock card

    /** OK on a stock: its price, its day, the open and the day's range; the watchlist and the bar; in the portfolio, «عدّل» and «احذف». */
    private int focusIndexAfter = -1;   // see stockCard

    private void stockCard(String code, String title) {
        MarketData.Quote q = data == null ? null : code.startsWith("^") ? data.quotes.get(code) : data.of(code);
        Dialog d = dialog();
        cardCode = code;   // live mode asks for it too while the card is open
        final View from = getCurrentFocus();   // the row that opened the card: it has the focus again when the card closes (OK on «رجوع», or the remote's Back)
        {   // its place among the page's focusable things: an action that draws the page again (add, remove) puts the focus back there, not on «مباشر» (step 30)
            List<View> all = new ArrayList<>();
            collectFocusable(content, all);
            focusIndexAfter = from == null ? -1 : all.indexOf(from);
        }
        d.setOnDismissListener(x -> {
            cardCode = null; cardBlock = null; cardNote = null;
            main.post(() -> {
                focusIndexAfter = -1;
                if (from != null && !isFinishing() && !isDestroyed() && from.isAttachedToWindow() && from.isFocusable() && !from.requestFocus() && tab == 0) room.enter();   // its row is gone from the list: the one beside it
            });
        });
        LinearLayout box = dialogBox(d);
        // the card must fit the screen's 5 % safe area (y 54 to 1026 at 1080p): its text part (name, chart, figures, source) is a scroll view that gives way when the card is too tall,
        // the buttons and «رجوع» under it are always whole and on screen (step 30: the card was taller than the screen, «رجوع» never showed and the action button was squeezed to 36 px)
        final ScrollView bodyScroll = new ScrollView(this);
        bodyScroll.setVerticalScrollBarEnabled(false);
        final LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        bodyScroll.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        box.addView(bodyScroll, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.BOTTOM);
        head.addView(text(title != null ? title : S.tv(MarketData.name(code)), 26, "Medium", TEXT), new LinearLayout.LayoutParams(-2, -2));
        cardNote = (TextView) sourceNote();   // beside the name: under the figures it was the line that made the card scroll
        cardNote.setSingleLine(true);
        cardNote.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1f);
        np.setMarginStart(dp(16));
        np.setMarginEnd(dp(16));
        np.bottomMargin = dp(6);
        head.addView(cardNote, np);
        boolean us = MarketData.isUsIndex(code);
        boolean sa = !us && (code.startsWith("^") || MarketData.isSaudi(code));
        String sub = us ? S.t("%s، بالدولار", code) : code.startsWith("^") ? S.t("مؤشر السوق الرئيسية، تداول") : sa ? S.t("%s، تداول، ر.س", code) : S.t("%s، بالدولار", code);
        String tag = liveTag(code);
        head.addView(ltrStart(text(tag.isEmpty() ? sub : sub + S.sep() + tag, 14, "Regular", DIM)), new LinearLayout.LayoutParams(-2, -2));
        inner.addView(head, wrap());
        if (q != null) {
            cardChart = 96;
            cardBlock = (LinearLayout) chartBlock(null, q, 40, 96, MarketData.symbol(code));
            inner.addView(cardBlock, gap(8));
            LinearLayout stats = new LinearLayout(this);
            // the file's day line is the session before's while this exchange is open and no live answer has replaced it: «–», not yesterday's open and range
            boolean stale = MarketData.staleSession(MarketData.symbol(code), q.t, System.currentTimeMillis());
            stats.addView(stat(S.t("الافتتاح"), stale ? "–" : price(q.open())), weight(1f, 0));
            stats.addView(stat(S.t("نطاق اليوم"), stale ? "–" : price(q.low()) + " – " + price(q.high())), weight(1f, 12));
            if (!Double.isNaN(q.yl) && !Double.isNaN(q.yh)) stats.addView(stat(S.t("نطاق ٥٢ أسبوعًا"), price(q.yl) + " – " + price(q.yh)), weight(1f, 12));
            if (!Double.isNaN(q.vol) && q.vol > 0) stats.addView(stat(S.t("الكمية"), S.t("%s مليون", MarketData.show(MarketData.num(q.vol / 1e6, 1), Digits.latin()))), weight(1f, 12));
            inner.addView(stats, gap(16));
        } else {
            inner.addView(note(S.t("لا سعر لهذا الرمز في ملف الأسعار بعد")), gap(12));
        }
        LinearLayout buttons = new LinearLayout(this);
        List<View> made = new ArrayList<>();
        final android.content.Context app = getApplicationContext();
        List<Holdings.Holding> mine = Portfolio.load(this);
        int at = Holdings.find(mine, code);
        boolean inPortfolio = tab == 2 && at >= 0;
        if (inPortfolio) {
            Holdings.Holding h = mine.get(at);
            made.add(button(S.t("عدّل"), true, v -> { d.dismiss(); numberPad(code, h.qty(), h.avg()); }));
            made.add(button(S.t("احذف"), false, v -> confirm(S.t("أحذف %s من محفظتك؟", S.tv(MarketData.name(code))), () -> {
                d.dismiss();
                saverQueue.execute(() -> {
                    boolean ok = Portfolio.save(app, Holdings.remove(Portfolio.load(app), code));
                    onPage(() -> { if (!ok) toast(S.t("ما انحفظ")); redraw(); });
                });
            })));
        } else if (!code.startsWith("^")) {
            boolean listed = watchlist().contains(code);
            made.add(button(listed ? S.t("شيله من أسهمي") : S.t("أضفه إلى أسهمي"), true, v -> { d.dismiss(); toggleWatch(code); }));
        }
        String key = barKey(code);
        if (key != null) {
            boolean onBar = bar().contains(key);
            made.add(button(onBar ? S.t("أخفه من شريط الأسواق") : S.t("أظهره في شريط الأسواق"), false, v -> { d.dismiss(); toggleBar(key); }));
        }
        // «رجوع» is the last button of the same row as the actions (the card had no button to leave it by: step 28b; on its own row the footer was 62 dp taller and the chart did not fit, step 34): ◀ ▶ reach it, OK closes the card
        final View back = button(S.t("رجوع"), false, v -> d.dismiss());
        List<View> row = new ArrayList<>(made);
        row.add(back);
        for (int i = 0; i < row.size(); i++) buttons.addView(row.get(i), weight(1f, i == 0 ? 0 : 12));
        box.addView(buttons, gap(16));
        // too tall for the safe area (y 54 to 1026 at 1080p): the text part is given the height that is left once the buttons and «رجوع» have theirs, worked out BEFORE the window opens
        // (build 191: the window clipped the box, the last child was squeezed to 61 px and «رجوع» showed no label). The text part then scrolls, and its ground lights when it holds the focus.
        int sw = Box.width(this) - box.getPaddingLeft() - box.getPaddingRight();
        int wide = View.MeasureSpec.makeMeasureSpec(sw, View.MeasureSpec.EXACTLY), any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        inner.measure(wide, any);
        int foot = 0;
        buttons.measure(wide, any);
        foot += buttons.getMeasuredHeight() + dp(16);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int room = screenH - 2 * Math.round(screenH * 0.05f) - box.getPaddingTop() - box.getPaddingBottom() - foot;
        if (inner.getMeasuredHeight() > room && cardBlock != null) {   // the chart gives way first: what is known of the stock is read without scrolling
            cardChart = Math.max(52, 96 - (int) Math.ceil((inner.getMeasuredHeight() - room) / dm().density));
            fillChart(cardBlock, null, q, 40, cardChart, -1, MarketData.symbol(code));
            inner.measure(wide, any);
        }
        if (inner.getMeasuredHeight() > room) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) bodyScroll.getLayoutParams();
            lp.height = Math.max(dp(96), room);
            bodyScroll.setLayoutParams(lp);
            bodyScroll.setPadding(dp(12), dp(12), dp(12), dp(12));   // the text keeps 12 dp clear of the edge of its lit ground
            bodyScroll.setFocusable(true);   // ▲ ▼ scroll it only when it holds what the screen cannot show
            android.graphics.drawable.StateListDrawable lit = new android.graphics.drawable.StateListDrawable();
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(GlassStyle.chosen(look));   // a soft ground behind the words; the ring it had was the only outline of the page
            lit.addState(new int[] {android.R.attr.state_focused}, g);
            bodyScroll.setBackground(lit);
        }
        buttons.setMinimumHeight(buttons.getMeasuredHeight());
        d.show();
        back.requestFocus();   // never an action that changes the list: OK on a card just opened closes it (step 30: the only reachable button added a stock the person had not read)
        box.post(() -> back.requestFocus());   // and again after the first layout, which must not hand it to the scroll view
    }

    /** «الأسعار متأخرة · المصدر: Yahoo Finance»: small, in the footer's style, under the prices (the file says whose they are) */
    private View sourceNote() {
        TextView t = text(sourceText(), 12, "Regular", DIM);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        return t;
    }

    private View stat(String name, String value) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setPadding(dp(16), dp(12), dp(16), dp(12));
        s.setBackground(GlassPaint.panel(this, look, 12));
        s.addView(text(name, 14, "Regular", DIM), wrap());
        s.addView(ltrStart(text(value, 18, "Medium", TEXT)), gap(8));
        return s;
    }

    private String barKey(String code) {
        for (String[] k : BAR_KEYS) if (k[0].equals(code)) return k[1];
        return null;
    }

    // ---------------------------------------------------------------- changing the screensaver's watchlist and bar

    private List<String> bar() {
        String raw = param("markets");
        return new ArrayList<>(Arrays.asList((raw == null || raw.isEmpty() ? "tasi,spx,btc" : raw).split(",")));
    }

    private void toggleWatch(String code) {
        List<String> w = watchlist();
        if (w.contains(code)) {
            if (w.size() == 1) { toast(S.t("خلّ في قائمتك سهم واحد على الأقل")); return; }
            w.remove(code);
        } else {
            if (w.size() >= 8) { toast(S.t("قائمتك ممتلئة: %s أسهم", digits(8))); return; }
            w.add(code);
        }
        final String was = param("stocks");
        saverSet("stocks", String.join(",", w), was, () -> { toast(S.t("تم الحفظ")); show(tab, false); }, () -> show(tab, false));
    }

    private void toggleBar(String key) {
        List<String> b = bar();
        if (b.contains(key)) {
            if (b.size() == 1) { toast(S.t("خلّ في الشريط سوق واحد على الأقل")); return; }
            b.remove(key);
        } else {
            if (b.size() >= 4) { toast(S.t("الشريط ممتلئ: %s أسواق. أخفِ واحدًا أولًا", digits(4))); return; }
            b.add(key);
        }
        final String was = param("markets");
        saverSet("markets", String.join(",", b), was, () -> toast(S.t("تم الحفظ")), () -> { });
    }

    /**
     * one setting of the screensaver's, through the same checks as its own settings (ConfigProvider phone_set, SaverReceiver.set). 4.4 QA-12: the
     * call is made on a thread, not on the press: the screen takes the new value as saved at once (it is what the screen draws), and when the
     * screensaver refuses it says so, takes the value back, and draws again.
     */
    private void saverSet(final String key, final String value, final String was, final Runnable done, final Runnable undone) {
        saved.put(key, value);
        final android.content.Context app = getApplicationContext();
        saverQueue.execute(() -> {   // 4.4 review: one thread, in the order of the presses (a thread per press could reach the screensaver reordered)
            boolean ok = false;
            try {
                Bundle e = new Bundle();
                e.putString(key, value);
                Bundle r = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().call(SAVER, "phone_set", null, e);
                ok = r != null && r.getBoolean("ok");
            } catch (RuntimeException ignored) { }
            final boolean saved = ok;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                if (saved) { done.run(); return; }
                if (!value.equals(this.saved.get(key))) return;   // a later press already replaced it: that one decides, not this refusal
                if (was == null) this.saved.remove(key); else this.saved.put(key, was);
                toast(S.t("ما انحفظ: حدّث تطبيق شاشة تلفزيونك"));
                undone.run();
            });
        });
    }

    /** back on the screen's thread after a save, when the page is still there */
    private void onPage(Runnable r) { runOnUiThread(() -> { if (!isDestroyed() && !isFinishing()) r.run(); }); }

    private final java.util.concurrent.ExecutorService saverQueue = java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "saver-set"));

    /** what this screen saved a moment ago: the settings are read through a short shared cache (ConfigSnapshot.SHARE_MS) */
    private final java.util.Map<String, String> saved = new java.util.HashMap<>();

    /** one value of the screensaver's settings fragment ("a=b&c=d"), decoded; null when it is not there */
    private String param(String name) {
        if (saved.containsKey(name)) return saved.get(name);
        String f = ConfigSnapshot.ui(this).fragment;
        if (f == null) return null;
        for (String kv : f.split("&")) {
            int eq = kv.indexOf('=');
            if (eq > 0 && kv.substring(0, eq).equals(name)) return Uri.decode(kv.substring(eq + 1));
        }
        return null;
    }

    // ---------------------------------------------------------------- adding on the TV: the stock, then the number pad

    private void pick() {
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(S.t("أضف سهمًا"), 24, "Medium", TEXT), wrap());
        box.addView(text(S.t("أسهم أكبر %s شركة في تداول. لو تبي سهم أمريكي أو رمز ثاني، أضفه من الجوال.", digits(MarketData.TADAWUL.length)), 14, "Regular", DIM), gap(8));
        List<String> codes = new ArrayList<>();
        for (String[] t : MarketData.TADAWUL) codes.add(t[0]);
        for (String w : watchlist()) if (!codes.contains(w)) codes.add(w);
        View first = grid(box, 250, codes, code -> {
            d.dismiss();
            List<Holdings.Holding> mine = Portfolio.load(this);
            int at = Holdings.find(mine, code);
            numberPad(code, at >= 0 ? mine.get(at).qty() : Double.NaN, at >= 0 ? mine.get(at).avg() : Double.NaN);
        });
        View phone = button(S.t("أسهل من الجوال"), false, v -> { d.dismiss(); fromPhone(); });
        box.addView(phone, gap(16));
        d.show();
        if (first != null) stands(first);
    }

    /** the stocks to choose from, four in a row; returns the first */
    private View grid(LinearLayout box, int high, List<String> codes, java.util.function.Consumer<String> chosen) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);   // its buttons have the focus, never the list itself (as R-1048)
        sv.setVerticalFadingEdgeEnabled(true);
        sv.setFadingEdgeLength(dp(20));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        sv.addView(grid);
        gridRow(grid, codes, 0, chosen);
        for (int r = 1; r < 5; r++) gridRow(grid, codes, r * 4, chosen);
        sv.post(new Runnable() {   // the rows that are not seen yet come a few at a time in the frames after: a hundred buttons made at once kept the box waiting
            int at = 20;
            @Override public void run() {
                for (int r = 0; r < 3 && at < codes.size(); r++, at += 4) gridRow(grid, codes, at, chosen);
                if (at < codes.size() && sv.isAttachedToWindow()) sv.postOnAnimation(this);
            }
        });
        box.addView(sv, sized(-1, high, 16));
        return codes.isEmpty() ? null : ((ViewGroup) grid.getChildAt(0)).getChildAt(0);
    }

    private void gridRow(LinearLayout grid, List<String> codes, int from, java.util.function.Consumer<String> chosen) {
        if (from >= codes.size()) return;
        LinearLayout line = new LinearLayout(this);
        for (int i = from; i < from + 4; i++) {
            final String code = i < codes.size() ? codes.get(i) : null;
            line.addView(code == null ? new View(this) : button(S.tv(MarketData.name(code)), false, v -> chosen.accept(code)), weight(1f, i == from ? 0 : 8));
        }
        grid.addView(line, gap(from == 0 ? 0 : 8));
    }

    /** the large number pad for the quantity and the average cost (§7, markets-portfolio-add-tv.png) */
    private void numberPad(String code, double qty, double avg) {
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.BOTTOM);
        head.addView(text(S.tv(MarketData.name(code)), 26, "Medium", TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout[] half = halves(box);   // the two values and what to do with them, the number pad beside them
        head.addView(ltrStart(text(MarketData.isSaudi(code) ? S.t("%s، ر.س", code) : S.t("%s، بالدولار", code), 14, "Regular", DIM)), new LinearLayout.LayoutParams(-2, -2));
        half[0].addView(head, wrap());
        final StringBuilder[] values = {new StringBuilder(Double.isNaN(qty) ? "" : trim(qty)), new StringBuilder(Double.isNaN(avg) ? "" : trim(avg))};
        final int[] field = {0};
        final TextView[] shown = new TextView[2];
        final View[] boxes = new View[2];
        LinearLayout fields = new LinearLayout(this);
        String[] labels = {S.t("الكمية"), S.t("متوسط التكلفة")};
        Runnable paint = () -> {
            for (int i = 0; i < 2; i++) {
                shown[i].setText(MarketData.show(values[i].toString(), Digits.latin()) + (i == field[0] ? "|" : ""));
                boolean here = boxes[i].hasFocus();   // R-1048: the value being typed is the lighter block; the solid one is only where the remote stands
                boxes[i].setBackground(here ? GlassPaint.focused(this, look, 14) : i == field[0] ? GlassPaint.fill(this, GlassStyle.chosen(look), 14, 0) : GlassPaint.panel(this, look, 14));
                ((TextView) ((LinearLayout) boxes[i]).getChildAt(0)).setTextColor(here ? look.onFocusSub : i == field[0] ? TEXT : DIM);
                shown[i].setTextColor(here ? look.onFocus : TEXT);
            }
        };
        for (int i = 0; i < 2; i++) {
            final int k = i;
            LinearLayout f = new LinearLayout(this);
            f.setOrientation(LinearLayout.VERTICAL);
            f.setPadding(dp(16), dp(12), dp(16), dp(12));
            f.addView(text(labels[i], 14, "Regular", DIM), wrap());
            shown[i] = ltrStart(text("", 26, "Medium", TEXT));
            f.addView(shown[i], gap(8));
            f.setClickable(true);
            f.setOnClickListener(v -> { field[0] = k; paint.run(); });
            boxes[i] = f;
            fields.addView(f, weight(1f, i == 0 ? 0 : 16));
        }
        half[0].addView(fields, gap(16));
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "⌫"};
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        View five = null;
        for (int r = 0; r < 4; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setLayoutDirection(Dir.layout());
            line.setBaselineAligned(false);   // every key is one box: aligned on their baselines the keys with the bigger «٫» pushed the others 8 px down and cut their bottoms (step 30)
            for (int c = 0; c < 3; c++) {
                final String k = keys[r * 3 + c];
                View b = button(padLabel(k), false, v -> {
                    StringBuilder s = values[field[0]];
                    if (k.equals("⌫")) { if (s.length() > 0) s.setLength(s.length() - 1); }
                    else if (k.equals(".")) { if (s.indexOf(".") < 0 && s.length() < 9) s.append(s.length() == 0 ? "0." : "."); }
                    else if (s.length() < 10) s.append(k);
                    paint.run();
                });
                ((TextView) b).setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
                padStyle((TextView) b, k, 24);
                if (k.equals("5")) five = b;
                line.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1f));
                if (c > 0) ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginStart(dp(8));
            }
            pad.addView(line, gap(r == 0 ? 0 : 8));
        }
        half[1].addView(pad, wrap());
        final TextView missing = text("", 16, "Medium", look.warn);   // what «احفظ» still needs, in the dialog (a toast is not seen on every TV)
        missing.setVisibility(View.GONE);
        half[0].addView(missing, gap(12));
        final boolean[] saving = {false};
        final android.content.Context app = getApplicationContext();
        View save = button(S.t("احفظ"), true, v -> {
            Holdings.Buy b = Holdings.buy(values[0].toString(), values[1].toString());
            if (b == null) { missing.setText(Holdings.missing(values[0].toString(), values[1].toString()) == 0 ? S.t("اكتب الكمية") : Holdings.missing(values[0].toString(), values[1].toString()) == 1 ? S.t("اكتب متوسط التكلفة") : S.t("اكتب الكمية ومتوسط التكلفة")); missing.setVisibility(View.VISIBLE); return; }
            if (saving[0]) return;   // a second press while the first is being written
            saving[0] = true;
            saverQueue.execute(() -> {   // read and written in the order of the presses, off the screen's thread: a slow disk held the remote
                List<Holdings.Holding> next = Holdings.put(Portfolio.load(app), code, java.util.Collections.singletonList(b));
                boolean ok = next != null && Portfolio.save(app, next);
                onPage(() -> {
                    saving[0] = false;
                    if (next == null) { toast(S.t("المحفظة ممتلئة: %s سهمًا", digits(Holdings.MAX))); return; }
                    if (!ok) { toast(S.t("ما انحفظ")); return; }
                    d.dismiss();
                    redraw();
                    scroll.post(() -> focusHolding(code));   // after redraw's own scroll: the new holding's row, else «أضف سهمًا» (it landed on «أخفِ المبالغ», step 27)
                });
            });
        });
        half[0].addView(save, gap(16));
        half[0].addView(button(S.t("أسهل من الجوال"), false, v -> { d.dismiss(); fromPhone(); }), gap(12));
        // the remote's digits type too; ◀▶ on the fields' row moves between them; OK on the pad presses a key
        d.setOnKeyListener((di, keyCode, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
                StringBuilder s = values[field[0]];
                if (s.length() < 10) s.append((char) ('0' + keyCode - KeyEvent.KEYCODE_0));
                paint.run();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DEL) { StringBuilder s = values[field[0]]; if (s.length() > 0) s.setLength(s.length() - 1); paint.run(); return true; }
            return false;
        });
        // a field is chosen by moving up to it: two focusable tabs over the pad
        for (int i = 0; i < 2; i++) {
            final int k = i;
            boxes[i].setFocusable(true);
            boxes[i].setOnFocusChangeListener((v, has) -> { if (has) field[0] = k; paint.run(); });
        }
        paint.run();
        d.show();
        (five != null ? five : save).requestFocus();
    }

    /** the focus after a holding was saved: its row on the page, else «أضف سهمًا» */
    private void focusHolding(String code) {
        if (isFinishing() || isDestroyed() || tab != 2) return;
        View row = null;
        for (View v : focusables(content)) if (code.equals(v.getTag())) { row = v; break; }
        View to = row != null ? row : actions.getChildCount() > 0 ? actions.getChildAt(0) : null;
        if (to == null) return;
        to.requestFocus();
        if (to == row) {   // the new row is scrolled into view, a margin above and below (it stayed 8 px in at the page's end, step 28)
            final View target = row;
            scroll.post(() -> {
                android.graphics.Rect r = new android.graphics.Rect(0, 0, target.getWidth(), target.getHeight());
                content.offsetDescendantRectToMyCoords(target, r);
                int pad = dp(24), top = scroll.getScrollY(), h = scroll.getHeight();
                if (r.bottom + pad > top + h) scroll.scrollTo(0, r.bottom + pad - h);
                else if (r.top - pad < top) scroll.scrollTo(0, Math.max(0, r.top - pad));
            });
        }
    }

    private static List<View> focusables(View root) {
        List<View> l = new ArrayList<>();
        collectFocusable(root, l);
        return l;
    }

    /** «أسهل من الجوال»: the phone page's QR (pairing), opened on «محفظتي»; the phone may edit for a while */
    private void fromPhone() {
        Portfolio.openEditing(Portfolio.now());
        try {
            startActivity(new Intent(this, PhoneActivity.class).putExtra(PhoneActivity.EXTRA_PORTFOLIO, true));
        } catch (RuntimeException e) {
            toast(S.t("ما قدرنا نفتح التحكم من الجوال"));
        }
    }

    // ---------------------------------------------------------------- the tab's own options: the lock and the wipe

    private void options() {
        Dialog d = dialog();
        LinearLayout box = dialogBox(d);
        box.addView(text(S.t("خيارات محفظتي"), 24, "Medium", TEXT), wrap());
        final android.content.Context app = getApplicationContext();
        boolean pinSet = Parental.state(this).pinSet;
        boolean on = Portfolio.locked(this) && pinSet;
        View lock = settingRow(S.t("اقفل محفظتي"), on ? S.t("مفعّل، تسأل عن الرقم السري قبل فتحها") : pinSet ? S.t("متوقف") : S.t("متوقف، ضع رقمًا سريًا من الرقابة الأبوية أولًا"), on, v -> {
            if (!Parental.state(this).pinSet) { toast(S.t("ضع رقمًا سريًا من الرقابة الأبوية أولًا")); return; }
            if (Portfolio.locked(this)) {   // turning it off asks for the PIN too
                Parental.confirm(this, Parental.adhanFirst(this), S.n("محفظتي"), () -> { Portfolio.setLocked(this, false); d.dismiss(); options(); }, () -> { });
            } else {
                Portfolio.setLocked(this, true);
                unlocked = true;   // given already to be here
                d.dismiss();
                options();
            }
        });
        box.addView(lock, gap(16));
        View wipe = settingRow(S.t("احذف المحفظة"), S.t("كل الأسهم وعمليات الشراء، من هذا التلفزيون"), false, v -> confirm(S.t("تحذف المحفظة كلها من هالتلفزيون؟ ما ترجع بعدها."), () -> {
            d.dismiss();
            saverQueue.execute(() -> {   // both are done even when the page is closed at once
                Portfolio.wipe(app);
                HomeSnapshot.clear(app);
                onPage(() -> { redraw(); toast(S.t("انحذفت المحفظة")); });
            });
        }));
        box.addView(wipe, gap(8));
        d.show();
        lock.requestFocus();
    }

    /**
     * A setting's row as the settings show it (OnOff, the owner's toggle style I): no switch; the value starts with its state word, and while it is
     * on three green marks stand at the row's start and that word is green, in the green that reads on what is under it.
     */
    private View settingRow(String name, String value, boolean on, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(12), dp(16), dp(12));
        r.setId(View.generateViewId());
        r.setFocusable(true);
        r.setClickable(true);
        android.widget.ImageView marks = new android.widget.ImageView(this);
        if (on) {
            marks.setImageResource(R.drawable.ic_on);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(7), dp(22));
            mp.setMarginEnd(dp(12));
            r.addView(marks, mp);
        }
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(name, 18, "Medium", TEXT), vt = text("", 14, "Regular", DIM);
        words.addView(title, wrap());
        words.addView(vt, gap(4));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        View.OnFocusChangeListener paint = (v, has) -> {
            r.setBackground(has ? GlassPaint.focused(this, look, 14) : GlassPaint.panel(this, look, 14));
            int green = OnOff.green(has ? look.focus : look.light ? 0xFFFFFFFF : 0xFF000000);
            title.setTextColor(has ? look.onFocus : TEXT);
            SpannableStringBuilder sv = new SpannableStringBuilder(value);
            if (on) sv.setSpan(new ForegroundColorSpan(green), 0, OnOff.wordEnd(value), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            vt.setText(sv);
            vt.setTextColor(has ? look.onFocusSub : DIM);
            if (on) marks.setColorFilter(green);
        };
        r.setOnFocusChangeListener(paint);
        paint.onFocusChange(r, false);
        r.setOnClickListener(click);
        return r;
    }

    /** a question of yes or no (Ask, picture 485); the safe answer is under a stray press */
    private void confirm(String question, Runnable yes) {
        Ask q = new Ask(this, R.drawable.ic_info, question, null).answer(S.t("نعم"), () -> { yes.run(); return true; }).warn().answer(S.t("لا"), null).safe();
        dialogs.add(q.dialog);   // ended with the page, as the others
        q.show();
    }

    // ---------------------------------------------------------------- pieces

    /** the big price and its change: «٩٬٨٨٢٫٨٥  +٤٤٫٥٧ (+٠٫٤٥٪)» */
    private View priceLine(MarketData.Quote q, MarketData.Range r, float sp) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.BOTTOM);
        l.addView(ltr(text(price(q.p), sp, "Medium", TEXT)), new LinearLayout.LayoutParams(-2, -2));
        if (!Double.isNaN(r.pct(q.p))) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginStart(dp(16));
            p.bottomMargin = dp(4);
            l.addView(ltr(text(MarketData.changeLine(r.change(q.p), r.pct(q.p), Digits.latin()), sp * 0.5f, "Medium", tone(way(r.pct(q.p))))), p);
        }
        return l;
    }

    private int color(MarketData.Quote q) {
        Boolean up = q.up();
        return up == null ? DIM : up ? UP : DOWN;
    }

    private String price(double v) { return MarketData.show(MarketData.num(v, 2), Digits.latin()); }

    private String money(double v, int dec, String unit) {
        String n = MarketData.show(MarketData.num(v, dec), Digits.latin());
        return "$".equals(unit) ? "$ " + n : n + " " + unit;
    }

    private String signedMoney(double v) { return MarketData.show(plus(v), Digits.latin()); }

    private static String trim(double v) { return Holdings.plain(v); }

    private String digits(int n) { return Digits.of(String.valueOf(n)); }

    /** a panel the screen is made of */
    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(12), dp(16), dp(12), dp(16));   // 24 px at the sides (it was 40)
        c.setBackground(GlassPaint.panel(this, look, 18));
        return c;
    }

    /** a row inside a panel: nothing at rest, the focus fill while focused, its words in the focus ink */
    private void focusRow(View r, float radius) {
        r.setId(View.generateViewId());
        r.setFocusable(true);
        r.setClickable(true);
        r.setBackground(GlassPaint.row(this, look, radius));
        GlassPaint.follow(r, look);
    }

    /**
     * A number pad key's label. The Arabic zero «٠» is a dot and read as a decimal point next to the real one (step 28, the owner's photo): the zero key
     * shows a Latin-style 0, the decimal key the separator «٫» (English «.») as a large mark, and the backspace key a ⌫ that points the way text deletes.
     */
    private static String padLabel(String key) {
        if (key.equals("⌫")) return "⌫";
        if (key.equals("0") && !Digits.latin()) return "0";
        return MarketData.show(key, Digits.latin());
    }

    private void padStyle(TextView b, String key, int sp) {
        // the key's height is fixed (48 / 52 dp): the glyph is centred in it, with no padding above or below and no font padding (the bottom row's ⌫ and «٫» come from
        // fallback fonts with taller lines and were drawn low and cut at the bottom, step 29)
        b.setPadding(dp(20), 0, dp(20), 0);
        b.setIncludeFontPadding(false);
        b.setGravity(Gravity.CENTER);
        if (key.equals(".")) b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp + 10);   // the separator, large enough to read as a key
        if (key.equals("⌫") && Dir.rtl()) b.setScaleX(-1f);   // ⌫ points left (English); in Arabic the text deletes from the left, so the key points right
    }

    private View button(String label, boolean primary, View.OnClickListener click) {
        TextView b = text(label, 17, "Medium", TEXT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), dp(12), dp(20), dp(12));
        b.setId(View.generateViewId());
        b.setFocusable(true);
        b.setClickable(true);
        GlassPaint.card(b, look, 14);
        b.setOnClickListener(click);
        return b;
    }

    private LinearLayout.LayoutParams buttonParams(int startGap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(dp(startGap));
        return p;
    }

    /** the dialogs this page opened: ended with the page's pause so none leaks its window when HOME is pressed (WindowLeaked from the converter, step 27) */
    private final List<Dialog> dialogs = new ArrayList<>();

    private Dialog dialog() {
        Dialog d = FocusGuard.dialog(new Dialog(this) {
            @Override public boolean dispatchKeyEvent(KeyEvent e) { pressed(e); return super.dispatchKeyEvent(e); }   // R-1105
        });
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        for (int i = dialogs.size() - 1; i >= 0; i--) if (!dialogs.get(i).isShowing()) dialogs.remove(i);
        dialogs.add(d);
        return d;
    }

    private void closeDialogs() {
        for (Dialog d : new ArrayList<>(dialogs)) { try { if (d.isShowing()) d.dismiss(); } catch (RuntimeException ignored) { } }
        dialogs.clear();
    }

    /** the language this page was built in: a change while it is open (the setting, or `lang`) recreates it, as the other pages do not need to (it is cheap here) */
    private String builtIn;
    private final Runnable langWatch = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed()) return;
            if (builtIn != null && !builtIn.equals(S.lang())) { recreate(); return; }
            main.postDelayed(this, 2000);
        }
    };

    /** what is said, and what to press beside it (24 Dec 2026): the two columns of a dialog's box, at the start and at the end */
    private LinearLayout[] halves(LinearLayout box) {
        LinearLayout row = new LinearLayout(this), words = new LinearLayout(this), side = new LinearLayout(this);
        row.setBaselineAligned(false);
        words.setOrientation(LinearLayout.VERTICAL);
        side.setOrientation(LinearLayout.VERTICAL);
        row.addView(words, weight(1f, 0));
        row.addView(side, weight(1f, 32));
        box.addView(row, wrap());
        return new LinearLayout[] {words, side};
    }

    /** {@code row} in a list of two in a row */
    private void two(LinearLayout rows, View row) {
        LinearLayout last = rows.getChildCount() == 0 ? null : (LinearLayout) rows.getChildAt(rows.getChildCount() - 1);
        boolean start = last == null || last.getChildCount() == 2;
        if (start) {
            last = new LinearLayout(this);
            last.setBaselineAligned(false);
            rows.addView(last, gap(rows.getChildCount() == 0 ? 12 : 8));
        }
        last.addView(row, weight(1f, start ? 0 : 8));
    }

    private void lastOfTwo(LinearLayout rows) {
        LinearLayout last = (LinearLayout) rows.getChildAt(rows.getChildCount() - 1);
        if (last != null && last.getChildCount() == 1) last.addView(new View(this), weight(1f, 8));
    }

    private LinearLayout dialogBox(Dialog d) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Dir.layout());
        box.setPadding(dp(32), dp(28), dp(32), dp(28));
        // a SOLID surface (the look's dialog fill laid on its base colour: nothing of the page shows through it) and the page behind dimmed, like a dialog should be (step 27)
        box.setBackground(GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), 22, look.line));
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.6f);
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(Box.width(this), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return box;
    }

    private TextView note(String s) { return text(s, 16, "Regular", DIM); }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new WordsText(this);
        t.setText(s);   // already said in «اللغة» by the caller (S.t, S.tv)
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        t.setIncludeFontPadding(true);
        t.setTypeface(Wide.font(this, "Thmanyah-" + weight));
        return t;
    }

    /** a number or a code: its own left-to-right order, at the start of its box */
    private TextView ltrStart(TextView t) {
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        return t;
    }

    /** a number on its own: its own left-to-right order */
    private TextView ltr(TextView t) {
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        return t;
    }

    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-1, -2); }

    private LinearLayout.LayoutParams gap(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp);
        return p;
    }

    private LinearLayout.LayoutParams sized(int widthDp, int heightDp, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(widthDp < 0 ? -1 : dp(widthDp), dp(heightDp));
        p.topMargin = dp(topDp);
        return p;
    }

    private LinearLayout.LayoutParams weight(float w, int startDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, w);
        p.setMarginStart(dp(startDp));
        return p;
    }

    private void toast(String s) { Say.make(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
