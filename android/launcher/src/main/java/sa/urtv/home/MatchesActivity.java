package sa.urtv.home;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;


/**
 * «المباريات» (docs/PROPOSALS-NOV2.md §1): the page of the games, opened with OK on the football home's games (on the chosen one's card) and
 * from the settings («المزيد ← مباريات اليوم»). It is the screensaver's page in its #matchpage=1 mode, on the light look: the days, the
 * leagues with «فرقك» first, a game's card with its venue, its channel and its place among the prayers. The page has the focus and the keys;
 * Back closes a game's card before it leaves. Two things it asks of the app (window.UrtvMatches):
 *  - remind: «ذكّرني قبلها بنصف ساعة» adds a task (the screensaver's «المهام») with the game and its time, and a reminder: due at kick-off,
 *    «قبلها بـ» 30, silent (MatchReminder, as `saver.sh tasks add '<text>' --at '…' --before 30` does).
 *  - follow: «تابع» adds the club to the followed teams (the screensaver's provider, phone_follow: the same list as «الفرق المتابعة»);
 *    4.3.3 a league too (phone_follow_league), and with the screensaver missing or older the home keeps both (HomeFollows) until it can take them.
 *
 * <p>A second WebView of this app beside HomeCard's: pauseTimers()/resumeTimers() are process-wide, so this one resumes them in onResume and
 * pauses them in onPause, as HomeCard does; the home and this page are never both in front (tests/home_card_test.py).
 */
public class MatchesActivity extends Activity {
    static final String EXTRA_EVENT = "event", EXTRA_VIEW = "view";
    private static final Uri CONFIG = Uri.parse("content://sa.urtv.screensaver.config");
    private static final Uri TASKS = Uri.parse("content://sa.urtv.screensaver.config/tasks");
    private WebView web;
    private volatile String page;   // the address loaded (the web view's own thread reads it for the file gate)

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ConfigSnapshot cfg = ConfigSnapshot.ui(this);
        // the theme family (docs/design/THEME.md): the page in the home's look, dark unless the person switched to light; «صفحات الأسهم والمباريات داكنة» keeps it dark always
        final boolean dark = cfg.pagesDark || !GlassSource.light(this);
        final int ground = dark ? Color.rgb(0x1E, 0x21, 0x26) : Color.rgb(0xF4, 0xF2, 0xEC);   // the page's own ground (the soft dark, or sand), before its first frame
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(ground));   // and the window's, so no other colour shows while the view is not yet drawn
        web = WebViews.make(this);
        if (web == null) {   // 4.3.5: no WebView on this TV: say so and go back, never a crash
            Say.make(this, S.t("هذا التلفزيون ما فيه متصفح النظام، فالصفحة ما تفتح"), android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        web.setBackgroundColor(Color.TRANSPARENT);   // R-783: the page lies on the home's photo, as every page of ours; a page of an older build paints its own ground over it
        web.setAlpha(0f);   // not shown (alpha, not INVISIBLE: a view that is not drawn gets no visual-state callback) until the page has painted its first frame
        final Runnable reveal = () -> { if (web != null) web.setAlpha(1f); };
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);   // the leagues' files and the crests the home already keeps
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);   // G3: the HTTP cache (the page revalidates its data: fetchT, cache:'no-cache')
        s.setTextZoom(100);   // as HomeCard: the TV's font size must not push the page out of its boxes
        web.addJavascriptInterface(new Bridge(getApplicationContext(), this), "UrtvMatches");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                if (android.os.Build.VERSION.SDK_INT >= 23) v.postVisualStateCallback(1, new WebView.VisualStateCallback() {
                    @Override public void onComplete(long id) { reveal.run(); }
                });
                else reveal.run();
            }

            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (v == web) web = null;
                v.destroy();
                finish();   // the renderer died: back to the home, never a blank page
                return true;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                WebResourceResponse fixed = HomeCard.served(MatchesActivity.this, r, page);   // R-785: the file gate every page of ours has (its own file and the assets, nothing of the app's folders), and the fonts from the APK
                if (fixed != null) return fixed;
                NetLog.count(r.getUrl().toString());   // G3: the request log
                return super.shouldInterceptRequest(v, r);
            }
        });
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);   // R-783: the home's photo, blurred and under the page's veil (GlassSource.pageFor), not a plain dark screen
        GlassSource.pageFor(this, root);
        root.addView(web, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        web.postDelayed(reveal, 1500);   // a page that never finishes still shows what it has
        final String event = getIntent().getStringExtra(EXTRA_EVENT), view = getIntent().getStringExtra(EXTRA_VIEW);
        final android.content.Context syncApp = getApplicationContext();   // 4.4 (QA-9, R1): handed over on a thread (a query and calls to the screensaver)
        // 4.4 QA-12: the freshest copy of the page (a question to the screensaver and, when it carries a newer one, a file copy) is found on a thread;
        // the page loads when it is here, over the ground the screen already shows (the window and the web view are in the page's own ground colour)
        // R-976: the teams and leagues are asked for there too, not taken from the home's last answer: one changed a moment ago is on the page at its first opening
        final String look = HomeCardChoice.openAt(view) + (dark ? "&pagedark=1" : "") + "&pageglass=1";   // «صفحات الأسهم والمباريات داكنة»: the page in its dark theme
        new Thread(() -> {
            HomeFollows.sync(syncApp);   // 4.3.3 what the home kept while the screensaver could not take it goes to it first (R-963: beside the reading, a follow handed over between the two was in neither list)
            ConfigSnapshot.expire();
            String frag = HomeFollows.fragment(syncApp, ConfigSnapshot.read(syncApp).fragment);   // what the home still keeps joins the page's lists
            final String url = HomePage.fresh(syncApp, HomeCardChoice.matchesUrl(frag, event) + look);
            runOnUiThread(() -> { if (web != null && !isDestroyed()) { page = url; web.loadUrl(ScreenFit.page(web, url)); } });
        }, "matches-page").start();
        web.requestFocus();
    }

    private boolean teamsOpened;

    /** «فرقي»: the screensaver's settings open the teams chooser at once; coming back, the page is made again with the new teams */
    void openTeams() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_MAIN).setClassName("sa.urtv.screensaver", "sa.urtv.screensaver.SettingsActivity").putExtra("manageTeams", true);
        if (Parental.state(this).kids) return;   // kids mode: the settings are behind the PIN, not here
        // 4.3.2: the second app (it holds the teams and the leagues) is not installed: «ثبّت الجزء الثاني» opens, never nothing; back here the page is made again
        if (getPackageManager().resolveActivity(i, 0) == null) i = new android.content.Intent(this, InstallSaverActivity.class);
        // the teams chooser is a page of our settings, and Back from it is the settings themselves: the family PIN first, where one guards them («قفل الإعدادات», «وضع الضيوف»)
        final android.content.Intent go = i;
        Parental.guard(this, Parental.adhanFirst(this), S.t("الإعدادات"), ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null), () -> {
            teamsOpened = true;
            try { startActivity(go); } catch (RuntimeException e) { teamsOpened = false; }
        }, () -> { });
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); web.resumeTimers(); }
        if (teamsOpened) { teamsOpened = false; recreate(); }   // back from «فرقي»: the page is made again with the new teams
    }

    @Override protected void onPause() {
        super.onPause();
        if (web != null) { web.onPause(); web.pauseTimers(); }
    }

    @Override protected void onDestroy() {
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }

    /** Back: a game's card closes first (the page answers "closed"); with none open, the page is left. */
    @Override public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        web.evaluateJavascript("typeof mpBack==='function'?mpBack():'out'", v -> {
            if (!"closed".equals(FootballFocus.unquote(v))) finish();
        });
    }

    /** What the page may ask of the app: nothing else is reachable from it. */
    static final class Bridge {
        private final Context c;
        /** «شاهد المباراة» starts the Player from this activity, for a result (MatchApp's contract); held weakly, the page may outlive it */
        private final java.lang.ref.WeakReference<android.app.Activity> act;
        Bridge(Context c, android.app.Activity a) { this.c = c; this.act = new java.lang.ref.WeakReference<>(a); }

        /** 4.3.1 «فرقي»: the settings' teams chooser (the screensaver app, behind its lock like «إعدادات تلفزيونك»); the page is made again when it comes back */
        @JavascriptInterface public boolean openTeams() {
            final android.app.Activity a = act.get();
            if (!(a instanceof MatchesActivity) || a.isFinishing()) return false;
            final MatchesActivity m = (MatchesActivity) a;
            a.runOnUiThread(new Runnable() { public void run() { m.openTeams(); } });
            return true;
        }

        @JavascriptInterface public boolean remind(String text, double at) { return MatchReminder.add(c, text, (long) at); }

        /** the first of these packages (comma separated) that is installed and can be opened, else "" */
        @JavascriptInterface public String appOf(String csv) { return installedOf(c.getPackageManager(), csv); }

        /** opens the app (its TV launcher entry, else its launcher entry): no deep link is known for the match, so the app itself opens */
        @JavascriptInterface public boolean open(String csv) {
            final android.app.Activity a = act.get();
            String pkg = installedOf(c.getPackageManager(), csv);
            if (pkg.isEmpty() || a == null || a.isFinishing()) return false;
            android.content.Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
            if (i == null) i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            final android.content.Intent go = i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            guarded(a, name(pkg), new String[] {pkg}, () -> { try { a.startActivity(go); } catch (RuntimeException ignored) { } });
            return true;
        }

        /** what this page opens asks the family PIN where its tile on the home would: a locked app, or any while the children's time is over. On the UI thread: the bridge's is not that */
        private static void guarded(final android.app.Activity a, final String name, final String[] targets, final Runnable go) {
            a.runOnUiThread(() -> { if (!a.isFinishing()) Parental.guard(a, Parental.adhanFirst(a), name, targets, go, () -> { }); });
        }

        private String name(String pkg) {
            android.content.pm.PackageManager pm = c.getPackageManager();
            try { return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))); } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { return pkg; }
        }

        /** 4.3 «شاهد المباراة»: true when «تطبيق المباريات» names an app that is there now (UrTV Player only when it is ours) */
        @JavascriptInterface public boolean matchApp() { return MatchApp.chosen(c, ConfigSnapshot.read(c).matchApp) != null; }

        /** 4.3.1 «ثبّت UrTV Player للمشاهدة»: true when «تطبيق المباريات» is the Player (or unset) and it is not there (or not ours) */
        @JavascriptInterface public boolean playerOffer() {
            String v = ConfigSnapshot.read(c).matchApp;
            return (v == null || "auto".equals(v) || SuggestedApps.PLAYER.equals(v)) && MatchApp.chosen(c, v) == null && SuggestedApps.mirrorReady(SuggestedApps.PLAYER_APP);
        }

        /** …its button: «تطبيقات مقترحة», the screen that installs the Player (download, checks, Android's installer); no permission of ours */
        @JavascriptInterface public boolean installPlayer() {
            final android.app.Activity a = act.get();
            if (a == null || a.isFinishing()) return false;
            guarded(a, S.t("الإعدادات"), ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null), () -> {   // a page of our settings, and it opens apps too
                try { a.startActivity(new android.content.Intent(a, SuggestedAppsActivity.class)); } catch (RuntimeException ignored) { }
            });
            return true;
        }

        /** «شاهد المباراة»: the game's facts (MatchFacts checks them) to the chosen app; false when refused or nothing opened */
        @JavascriptInterface public boolean findMatch(String json) {
            MatchFacts f;
            try { f = MatchFacts.of(sa.urtv.home.phone.Json.parseObject(json == null ? "" : json), System.currentTimeMillis()); }
            catch (sa.urtv.home.phone.Json.Bad e) { return false; }
            final android.app.Activity a = act.get();
            final String setting = ConfigSnapshot.read(c).matchApp;
            final String pkg = f == null || a == null || a.isFinishing() ? null : MatchApp.chosen(c, setting);
            if (pkg == null) return false;
            final MatchFacts facts = f;
            guarded(a, name(pkg), new String[] {pkg}, () -> MatchApp.open(a, setting, facts));
            return true;
        }

        /** «شيل … من فرقي»: from the screensaver's list and the home's own (4.3.3), true when it was in either */
        @JavascriptInterface public boolean unfollow(String id) {
            if (id == null || !id.matches("\\d{1,9}")) return false;
            boolean home = HomeFollows.removeTeam(c, id);
            return Boolean.TRUE.equals(HomeFollows.call(c, "phone_unfollow", id)) || home;
        }

        /** 4.4 before a «تابع»: "add", "warn" (the one warning past 8 leagues or 20 clubs, not yet answered) or "full" (24 or 40); "" an older screensaver */
        @JavascriptInterface public String followCheck(String kind) { return HomeFollows.state(c, kind); }

        /** 4.4 the warning was answered «أضف»: the screensaver remembers it (never asked again, here or in its settings) */
        @JavascriptInterface public boolean followWarned(String kind) {
            return Boolean.TRUE.equals(HomeFollows.call(c, "phone_follow_warned", "leagues".equals(kind) ? "leagues" : "teams"));
        }

        /** «تابع»: the screensaver's list when it answers (its no is final: there already, or full); 4.3.3 missing or older: the home keeps it */
        @JavascriptInterface public boolean follow(String id, String name) {
            if (id == null || !id.matches("\\d{1,9}")) return false;
            Boolean saver = HomeFollows.call(c, "phone_follow", id + ":" + (name == null ? "" : name.replace(":", " ").trim()));
            return saver != null ? saver : HomeFollows.addTeam(c, id, name);
        }

        /** 4.3.3 a whole league, the same way: token is the page's word for it (a built-in league's English name, else id + its id) */
        @JavascriptInterface public boolean followLeague(String id, String ar, String en, String token) {
            if (id == null || !id.matches("\\d{1,6}")) return false;
            Boolean saver = HomeFollows.call(c, "phone_follow_league", id + "|" + FollowMerge.clean(ar) + "|" + FollowMerge.clean(en));
            return saver != null ? saver : HomeFollows.addLeague(c, id, ar, en, token);
        }

        @JavascriptInterface public boolean unfollowLeague(String id, String en) {
            if (id == null || !id.matches("\\d{1,6}")) return false;
            boolean home = HomeFollows.removeLeague(c, id);
            return Boolean.TRUE.equals(HomeFollows.call(c, "phone_unfollow_league", id + "|" + FollowMerge.clean(en))) || home;
        }
    }

    /** the bridge's other asks: «شيل … من فرقي», and the broadcaster's app («شاهد على …») */
    static String installedOf(android.content.pm.PackageManager pm, String csv) {
        if (csv == null) return "";
        for (String pkg : csv.split(",")) {
            pkg = pkg.trim();
            if (!pkg.matches("[A-Za-z0-9_.]{3,120}")) continue;
            if (pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null) return pkg;
        }
        return "";
    }

    /** «ذكّرني قبلها»: a task with the game and its time, its reminder at kick-off with «قبلها بـ» 30 and no sound (ReminderPlan.forMatch);
     *  an older screensaver app with no reminders keeps the plain task. */
    static final class MatchReminder {
        private MatchReminder() { }

        static boolean add(Context c, String text, long at) {
            String t = text == null ? "" : text.trim();
            long[] r = ReminderPlan.forMatch(at);
            if (t.isEmpty() || t.length() > 120 || r == null) return false;
            ContentValues v = new ContentValues();
            v.put("t", t);
            v.put("due", r[0]);
            v.put("bf", (int) r[1]);
            v.put("rp", (int) r[2]);
            v.put("snd", (int) r[3]);
            v.put("wh", (int) r[4]);
            try {
                boolean ok = HomePage.providerIsOurs(c) && c.getContentResolver().insert(TASKS, v) != null;
                if (ok) ReminderScheduler.schedule(c);   // the home's card and the alarm, as a task with a time from the phone
                return ok;
            } catch (RuntimeException e) {
                return false;
            }
        }
    }
}
