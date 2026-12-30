package sa.urtv.home;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * 4.4 beta 4 (the owner's idea, docs/mockups/couch-side-cards/): small cards down the left of «كنبة», beside the always-centred big clock, above the
 * cards strip and the apps row. Two options, A (two cards: the next prayer with the iqama's countdown, the hours' weather) and B (three: those and the
 * followed club's next match). Off by default: the screensaver's setting «sidecards» (Prefs.SIDE_CARDS_DEFAULT, the owner's pick a one-line change)
 * travels in the page's fragment as #sidecards=a|b; with none, nothing of this exists (no view, no page, no read).
 *
 * The cards are the page's own (the same cards as the home's, in its one-column widget form, #side=1 for their small type); they never take the focus,
 * so the D-pad's ways on the home are unchanged. The settings are read off the UI thread (the caller's loader) and the view is placed on it.
 */
final class SideCards {
    /** the column in 1080p px (FavBar.px scales it): docs/design/LAYOUT.md, the grid's first three columns (HomeGrid: x 122 to 520), from y 120 (or
     *  GAP under the buttons' bar) down to HomeGrid.ROW_GAP above the dock, beside the strip (which starts at the fourth column); BOTTOM is where it ends
     *  before the dock is laid out (760 - 32) */
    static final int X = HomeGrid.EDGE, W = HomeGrid.SIDE_COLS * HomeGrid.COL + (HomeGrid.SIDE_COLS - 1) * HomeGrid.GUTTER, TOP = 120, BOTTOM = 728, GAP = HomeGrid.GAP;

    /** where the cards strip starts (window px), -1 when there is none (HomeCard.stripTop) */
    interface Strip { int top(); }

    /** the bottom edge (window px) of the quick buttons' bar, 0 when it is not there: the column starts below it (4.4 rc3, «كنبة»: the bar lay 15 px over the first card) */
    interface Floor { int bottom(); }

    /** how far the home's page is scrolled up (0 on its first screen): the column is part of the first screen only */
    interface Page { int scrollY(); }

    private final Activity activity;
    private final ViewGroup parent;
    private final Strip strip;
    private final Page page;
    private final Floor floor;
    /** the column never runs into the strip (run 22: with the plain clock the strip is higher, and the column's second card lay over it): checked at
     *  every layout of the screen, the column hidden while its whole height does not fit above the strip, never cut */
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener fitter = this::fit;
    private WebView web;
    private CardFrost frost;
    private final RenderGuard guard = new RenderGuard();   // a renderer that keeps dying: the column stays away for a while (as HomeCard's card)
    private boolean loading;   // its page has not painted yet
    private int asked, answered;
    int ask() { return ++asked; }
    void answered(int n) { answered = n; }
    /** the address asked last is in place and its page has painted (or there is no column) */
    boolean settled() { return asked == answered && !(web != null && loading); }
    /** what the column shows, for HomeSnapshot */
    String word() { return web == null || shown == null ? "" : shown; }
    private String shown;   // the page's address now on the screen, null for none

    /** the dock's top (window px, 0 while it is not laid out): the column ends HomeGrid.ROW_GAP above it */
    private Strip dock = () -> 0;

    SideCards(Activity activity, ViewGroup parent, Strip strip, Page page, Floor floor, Strip dock) {
        this(activity, parent, strip, page, floor);
        this.dock = dock;
    }

    /** the column is on the screen now (the strip then starts beside it: HomeGrid.strip) */
    boolean on() { return web != null && shown != null; }

    /** where the column ends (window px) */
    private int bottom(int h) { int d = dock.top(); return d > 0 ? HomeGrid.shelf(d, h) : FavBar.px(BOTTOM, h); }   // the shelf the strip ends on (LAYOUT.md §2)

    SideCards(Activity activity, ViewGroup parent, Strip strip, Page page, Floor floor) {
        this.activity = activity;
        this.parent = parent;
        this.strip = strip;
        this.page = page;
        this.floor = floor;
    }

    /** where the column starts (window px): its place, or GAP under the buttons' bar when that reaches lower; never so low that under 200 (1080p px) of height is left */
    static int top(int floorPx, int h) {
        int top = Math.max(FavBar.px(TOP, h), floorPx > 0 ? floorPx + FavBar.px(GAP, h) : 0);
        return Math.min(top, FavBar.px(BOTTOM - 200, h));
    }

    /** the option in a page fragment: "a", "b", or null for off (anything else is off) */
    static String option(String frag) {
        if (frag == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:^|&)sidecards=([ab])(?:&|$)").matcher(frag);
        return m.find() ? m.group(1) : null;
    }

    /** the cards of an option, in order from the top */
    static String cards(String option) {
        return "a".equals(option) ? "nextprayer,hourly" : "b".equals(option) ? "nextprayer,hourly,nextmatch" : null;
    }

    /** The page's address for the side column, or null when it is off or not for this layout (only «كنبة» has the room). Plain Java: tests run it. */
    static String url(String frag, String layout) { return url(frag, layout, null); }

    /** the same, beside the strip's own cards ({@code strip} "a,b,c", null or "none" for none): the column never repeats what the strip shows */
    static String url(String frag, String layout, String strip) {
        String opt = option(frag);
        if (opt == null || !"couch".equals(layout)) return null;
        String cards = SideTopics.beside(cards(opt), strip);
        if (cards == null) return null;   // all of it is in the strip already: no column
        String u = HomeCardChoice.url(new String[] {frag.replaceAll("(^|&)sidecards=[^&]*", ""), cards});
        return u == null ? null : u + "&side=1";
    }


    /** Off the UI thread: what the side column should show now (null: nothing). */
    String read() {
        ConfigSnapshot cfg = ConfigSnapshot.read(activity.getApplicationContext());   // 4.4 speed 6: the return's one answer (HomeCard's, the clock's), not a query of its own
        if (!cfg.real()) return null;   // the screensaver's settings are out of reach: no side cards
        String u = url(cfg.fragment, cfg.layoutSaid(), cfg.panels());   // panels: the strip's cards, as HomeCard reads them
        return u == null ? null : HomePage.fresh(activity, u);
    }

    /** On the UI thread: show what read() gave (null takes the column away whole). */
    void show(String url) {
        if (url == null) { drop(); return; }
        if (url.equals(shown) && web != null) { run(); return; }
        if (web == null) {
            if (!guard.mayCreate(android.os.SystemClock.elapsedRealtime())) return;
            web = WebViews.make(activity);
            if (web == null) return;
            setUp();
            web.setBackgroundColor(Color.TRANSPARENT);
            web.setFocusable(false);
            web.setFocusableInTouchMode(false);
            web.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            web.setVerticalScrollBarEnabled(false);
            web.setHorizontalScrollBarEnabled(false);
            web.setOverScrollMode(View.OVER_SCROLL_NEVER);
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            int h = activity.getResources().getDisplayMetrics().heightPixels;
            int top = top(floor.bottom(), h);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FavBar.px(W, h), bottom(h) - top);
            lp.leftMargin = FavBar.px(X, h);   // the screen's left in both directions (the clock is centred, the greeting is on the right)
            lp.topMargin = top;
            parent.addView(web, lp);
            frost = CardFrost.behind(web);   // LAYOUT.md: the column's cards as frosted glass
            frost.id = "side";
            parent.getViewTreeObserver().addOnGlobalLayoutListener(fitter);
        }
        shown = url;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[#&]home_panel=([a-z,]*)").matcher(url);
        android.util.Log.i("UrTVSide", "cards=" + (m.find() ? m.group(1) : "?"));   // the cards only (never the address: it holds the city)
        loading = true;
        web.loadUrl(ScreenFit.page(web, url));
        if (frost != null) frost.watch(web);
        run();
    }

    /** the home is in front (show is called from its onResume only): the page runs. pauseTimers()/resumeTimers() are process-wide, and HomeCard's
     *  card may be «بدون» (no page of its own to resume them), so the column resumes them itself (tests/home_card_test.py) */
    private void run() {
        web.onResume();
        web.resumeTimers();
        if (frost != null) frost.resume();
    }

    /** the home's onPause, with HomeCard.pause(): no timers or network while an app is in front */
    void pause() {
        if (web != null) { web.onPause(); web.pauseTimers(); }
        if (frost != null) frost.pause();   // the perf review: no frost poll while an app is in front
    }

    /** the page as HomeCard's: its script, its own file and the assets (HomeCard.served), the fonts from the APK, the TV's font size not applied;
     *  a dead renderer takes the column away, never reloaded (tests/render_gone_test.py); the next resume makes it again if the guard allows */
    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private void setUp() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) { if (v == web) loading = false; }

            @TargetApi(26)
            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (v == web) { guard.gone(android.os.SystemClock.elapsedRealtime()); parent.getViewTreeObserver().removeOnGlobalLayoutListener(fitter); parent.removeView(v); if (frost != null) parent.removeView(frost); frost = null; web = null; shown = null; }   // review F126: the layout listener goes with the dead renderer (it was added with the page)
                v.destroy();
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                WebResourceResponse fixed = HomeCard.served(activity, r, shown);
                if (fixed != null) return fixed;
                NetLog.count(r.getUrl().toString());   // G3: the request log, as the card's page
                return super.shouldInterceptRequest(v, r);
            }
        });
    }

    /** shown only on the home's first screen (not scrolled), and while the column's whole height ends GAP above the strip (or there is no strip).
     *  4.4 beta 4 (the tester, «كل التطبيقات»): the column is fixed on the window, the page scrolls under it: scrolled down, the grid's first column lay
     *  under the cards (and with the strip scrolled off its top is negative, read as «no strip»), so a scrolled page hides the column */
    static boolean fits(int scrollY, int top, int bottomPx) {
        return scrollY <= 0 && (top < 0 || bottomPx <= top);
    }

    /** the page scrolled (HomeScrollView.onScrollChanged): the same check at once, not at the next layout */
    void refit() { fit(); }

    private void fit() {
        if (web == null) return;
        int h = activity.getResources().getDisplayMetrics().heightPixels;
        int vis = fits(page.scrollY(), -1, 0) ? View.VISIBLE : View.INVISIBLE;   // LAYOUT.md: the strip is beside the column now, never under it
        if (web.getVisibility() != vis) web.setVisibility(vis);
        if (frost != null && frost.getVisibility() != vis) frost.setVisibility(vis);
        int top = top(floor.bottom(), h);   // the buttons' bar moves (a button hidden, the text larger): the column follows, only when it differs
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) web.getLayoutParams();
        int height = bottom(h) - top;
        if (lp != null && (lp.topMargin != top || lp.height != height)) { lp.topMargin = top; lp.height = height; web.setLayoutParams(lp); }
    }

    /** R-1770: the home's window is a new one: what listened to the old one's layout listens again */
    void anew() { if (web != null) parent.getViewTreeObserver().addOnGlobalLayoutListener(fitter); }

    /** the column goes, page and all */
    void drop() {
        shown = null;
        if (web == null) return;
        parent.getViewTreeObserver().removeOnGlobalLayoutListener(fitter);
        parent.removeView(web);
        if (frost != null) parent.removeView(frost);
        frost = null;
        web.destroy();
        web = null;
    }
}
