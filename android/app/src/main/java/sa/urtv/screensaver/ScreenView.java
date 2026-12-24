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

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private static WebView build(final Context c, String url, boolean screen, final Gone gone) {
        WebView w = new WebView(c);
        w.setBackgroundColor(screen ? 0xFF040E09 : 0);   // no white flash before the page paints (a preview is the card on the picker's own background)
        final boolean hold = screen;   // the screen page is not shown until it has painted its first frame (alpha, not INVISIBLE: an undrawn view gets no visual-state callback); the dream's window is the page's colour meanwhile
        if (hold) w.setAlpha(0f);
        w.setFocusable(false);
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final Context app = c.getApplicationContext();   // the client must not keep the dream or activity alive
        final String pagePath = android.net.Uri.parse(url).getPath();   // the one file:// page this view may read besides the assets (S1)
        w.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(final WebView v, String u) {
                if (!hold) return;
                if (android.os.Build.VERSION.SDK_INT >= 23) v.postVisualStateCallback(1, new WebView.VisualStateCallback() {
                    @Override public void onComplete(long id) { v.setAlpha(1f); }
                });
                else v.setAlpha(1f);
            }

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
        if (screen) w.addJavascriptInterface(new NowPlayingBridge(c), "UrtvNative");   // the «يُتلى الآن» card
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
        if (hold) {
            final WebView late = w;
            w.postDelayed(new Runnable() { @Override public void run() { late.setAlpha(1f); } }, 1500);   // never stays hidden
        }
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
