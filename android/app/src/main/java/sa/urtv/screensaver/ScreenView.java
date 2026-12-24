package sa.urtv.screensaver;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.annotation.TargetApi;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** The WebView shared by the preview activity and the dream. */
final class ScreenView {
    private ScreenView() {}

    /** Told when the page's renderer process died: the view is dead and must be thrown away (release), never reloaded. */
    interface Gone { void onGone(WebView dead); }

    private static final Object KILLED = new Object();
    /** Android ended this view's renderer for memory: nothing is wrong with the page. null: there was no view (a TV with no web view) */
    static boolean killed(WebView dead) { return dead != null && dead.getTag() == KILLED; }

    /** start: the dream's own start (it counts toward the first-run note's three); false for the preview and a renderer's re-creation */
    static WebView create(final Context c, Gone gone, boolean start) { return build(c, new Prefs(c).screenUrl(c, start), true, gone); }

    /** For the settings' pickers: the page drawn live for one card (url from Prefs.previewUrl), nothing else started. null: this TV has no WebView now (R-720), the picker works without its picture. */
    static WebView createPreview(final Context c, String url, Gone gone) {
        try { return build(c, url, false, gone); }
        catch (RuntimeException | LinkageError e) { android.util.Log.w("UrTVSaver", "preview: no web view (" + e.getClass().getSimpleName() + ")"); return null; }
    }

    /** the page's own last word is at 9 s from its start (OPEN_LAST_MS in the page) */
    private static final long LATE_MS = 12_000, DRAWN_MS = 1_500;
    /** R-760: the page lives, and is not on its way to that last word any more: on a slow TV its start comes seconds after ours, so its own clock is counted (one tick a second) */
    static final String LATE = "(function(){try{var c=document.documentElement.classList,n=window.tickClock&&tickClock.n||0;if(c.contains('opens')&&!c.contains('in')&&n<16)return 0}catch(x){}return " + SaverNet.ALIVE + "})()";

    /** the page's picture is finished: it is shown, and the opening over it goes. False: it was already */
    private static boolean live(WebView w, final String clock) {
        if (w.getParent() == null || w.getAlpha() >= 1f) return false;
        w.setAlpha(1f);
        final SaverOpening over = SaverOpening.over(w);
        if (over == null) return true;
        // only once the page is drawn under it (a slow TV: the photo alone can take a second); a TV that never says so: after a while
        if (android.os.Build.VERSION.SDK_INT >= 23) w.postVisualStateCallback(1, new WebView.VisualStateCallback() {
            @Override public void onComplete(long id) { over.leave(clock); }
        });
        over.postDelayed(() -> over.leave(clock), DRAWN_MS);
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private static WebView build(final Context c, final String url, boolean screen, final Gone gone) {
        final WebView w = new WebView(c);
        w.setBackgroundColor(screen ? 0xFF040E09 : 0);   // no white flash before the page paints (a preview is the card on the picker's own background)
        if (screen) w.setAlpha(0f);   // R-757: not shown until it says it is finished (live); the opening (SaverOpening) stands over it meanwhile
        w.setFocusable(false);
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final Context app = c.getApplicationContext();   // the client must not keep the dream or activity alive
        final String pagePath = android.net.Uri.parse(url).getPath();   // the one file:// page this view may read besides the assets (S1)
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if ("file".equals(r.getUrl().getScheme()) && !FileGate.allowed(r.getUrl().getPath(), pagePath)) {   // S1: the page reads its own file and the assets, nothing of the app's folders
                    return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", new java.util.HashMap<String, String>(), new java.io.ByteArrayInputStream(new byte[0]));
                }
                WebResourceResponse res = PhotoCache.serve(app, r.getUrl().toString());
                if (res != null) return res;   // from the disk (a photo PhotoCache downloads counts there)
                NetLog.count(r.getUrl().toString());   // G3: what the page asks the network (the request log)
                return super.shouldInterceptRequest(v, r);
            }

            /** The renderer died or was killed for memory. Without this the whole app goes down with it; with it the host decides (Gone). */
            @TargetApi(26)
            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (!detail.didCrash()) v.setTag(KILLED);
                if (gone != null) gone.onGone(v);
                else release(v);
                return true;
            }
        });
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);   // the dua card's sound button: the remote's OK reaches the page by script, not as a touch
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        // lets the page call Yahoo and other APIs directly, without a CORS gateway
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);   // G3: the HTTP cache: the page asks for its data with cache:'no-cache' (fetchT), so each fetch is sent again with the copy's ETag or date and an unchanged file is a 304 (fresh data, fewer bytes); photos are cached by PhotoCache
        // The page sizes its text to the screen; the TV's font size setting (Android scales WebView text by it) made
        // it larger than its boxes, so the left column spilled off screen and moved as the clock and the matches changed.
        s.setTextZoom(100);
        if (android.os.Build.VERSION.SDK_INT >= 23 && screen) s.setOffscreenPreRaster(true);   // draw before it is shown
        final android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        final NowPlayingBridge.Ready keep = (clock, photo, dark, veil) -> {   // for the next start's opening
            Thread t = new Thread(() -> SaverOpening.keep(app, url, dm.widthPixels, dm.heightPixels, clock, photo, dark, veil), "saver-opening");
            t.setPriority(Thread.MIN_PRIORITY); t.start();
        };
        if (screen) w.addJavascriptInterface(new NowPlayingBridge(c, (clock, photo, dark, veil) -> w.post(() -> {
            live(w, clock);
            if (w.getParent() == null) return;   // R-760: one that was shown before it said so is kept for the next start too
            w.postDelayed(() -> keep.ready(clock, photo, dark, veil), 6_000);   // later, when the TV has less to do
        }), keep), "UrtvNative");   // the «يُتلى الآن» card, and when the page is ready
        if (screen) w.setWebChromeClient(new WebChromeClient() {
            private boolean logged;

            @Override public boolean onConsoleMessage(ConsoleMessage message) {
                if (logged || message.messageLevel() != ConsoleMessage.MessageLevel.ERROR) return false;
                String text = message.message();
                // Never log the URL fragment or arbitrary exception text from the page.
                boolean card = text.matches("UrTV card [a-z]{1,16}");
                if (!card && !text.startsWith("Uncaught ")) return false;
                logged = true;
                android.util.Log.w("UrTVSaver", (card ? text : "page script") + " failed at line " + message.lineNumber());
                return true;
            }
        });
        w.loadUrl(ScreenFit.page(w, url));
        if (screen) w.postDelayed(new Runnable() {   // never stays hidden: a page that lives and has not said it is ready is shown as it is; one that does not live is SaverNet's
            @Override public void run() {
                if (w.getParent() == null || w.getAlpha() >= 1f) return;
                w.evaluateJavascript(LATE, r -> { if ("1".equals(r)) live(w, ""); });
                w.postDelayed(this, 2_000);
            }
        }, LATE_MS);
        if (screen) try {   // none of these three may cost the page (R-720)
            UpdateJob.schedule(c);
            Updater.checkIfDue(c);   // the page and version check, at most every 6 hours, here and not on a timer
            Counts.sendIfDue(c);
        } catch (RuntimeException e) { android.util.Log.w("UrTVSaver", "page: " + e.getClass().getSimpleName()); }
        return w;
    }

    /** Takes the view out of its window and frees the WebView and everything it holds. */
    static void release(WebView w) {
        if (w == null) return;
        w.stopLoading();
        if (w.getParent() instanceof ViewGroup) ((ViewGroup) w.getParent()).removeView(w);
        w.destroy();
    }
}
