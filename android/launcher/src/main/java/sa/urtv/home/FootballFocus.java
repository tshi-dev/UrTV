package sa.urtv.home;

import android.app.Activity;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;

/**
 * The football home «الملعب» as buttons (the owner's picture, 26 Dec): the team's game, what is live beside it and the table are drawn by the page
 * (#football=1&sport=1, in HomeCard's one WebView), and a transparent focus target sits over each, as the «المهام» card's does. The page says
 * which cards there are, where, and their words for the screen reader (fsRects); the focus and OK stay Android's. A card the page has nothing for
 * has no target. OK asks the page what its card opens (fsOpen): a game, a league, the choice of a team, else the day.
 */
final class FootballFocus {
    /** What the home screen does with the cards. */
    interface Host {
        /** the cards' room, in px from the top of the screen: under the top line, and over the favourites' name */
        int top();
        int end();
        /** the home is in its light look now */
        boolean light();
        void focus(View target, String which, boolean has);
        /** OK on a card: "event:<id>", "league:<id>", "pick", or "" for the day */
        void open(String which, String what);
        /** a card came or went: the arrows are led again */
        void changed();
        /** the page has no drawing of its own build, or knows no «الملعب» (R-1097): the launcher's own page is opened */
        void missing();
        /** OK held on a card (R-1062, R-1098); leagues: "id,its name URI-encoded;…", those whose table can stand there */
        void hold(View target, String which, String leagues);
        /** what the person hid (SportChoice.HIDE), and the table's league, "" for the game's own */
        String hidden();
        String league();
    }

    /** the team's game, live now (or the other games), the table (or the coming games), and «اختر فريقك» inside the first while no team is chosen */
    static final String MT = "mt", LV = SportChoice.LV, TB = SportChoice.TB, PK = "pk";
    static final String[] KEYS = {LV, TB, MT, PK};
    /** the WebView's height at 1080p: the cards end at 716 and the shade under them fades out behind the tray */
    static final int HEIGHT_1080 = 832;

    private final Activity activity;
    private final ViewGroup parent;
    private final WebView web;
    private final FrameLayout.LayoutParams webParams;
    private final Host host;
    private final View[] targets = new View[KEYS.length];
    private final SportGlass glass;   // R-1110: the cards' ground, behind the page
    private boolean removed, drawn;
    private String again;   // the card that had the focus when the page before this one went

    FootballFocus(Activity activity, ViewGroup parent, WebView web, FrameLayout.LayoutParams webParams, String before, Host host) {
        this.activity = activity;
        this.parent = parent;
        this.web = web;
        this.webParams = webParams;
        this.host = host;
        this.again = before;
        glass = new SportGlass(activity, host.light(), web);
        parent.addView(glass, parent.indexOfChild(web), new FrameLayout.LayoutParams(webParams));
        web.setWebChromeClient(new android.webkit.WebChromeClient() {   // the page says when a card came, went or moved: its glass and its focus follow at once
            @Override public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                if (!removed && m.message() != null && m.message().startsWith(CardFrost.SAID)) { if (drawn) js("typeof fsRects==='function'?fsRects():''", FootballFocus.this::place); else fit(); }
                return false;   // and to the log, as before
            }
        });
        for (int i = 0; i < KEYS.length; i++) {
            final String key = KEYS[i];
            View t = new View(activity);
            t.setId(View.generateViewId());
            t.setFocusable(true);
            t.setContentDescription(S.t("المباريات"));   // until the page has said its own words
            t.setVisibility(MT.equals(key) ? View.VISIBLE : View.GONE);
            t.setOnFocusChangeListener((v, has) -> {
                if (has) js("typeof fsFocus==='function'?fsFocus('" + key + "'):''", this::place);
                else { again = null; v.post(() -> { if (focused() == null && !removed) js("typeof fsFocus==='function'?fsFocus(''):''", this::place); }); }   // the focus left the cards; the person went on: nothing is taken back
                host.focus(v, key, has);
                web.removeCallbacks(watch);
                if (has) web.postDelayed(watch, WATCH_MS);
            });
            t.setOnClickListener(v -> js("typeof fsOpen==='function'?fsOpen('" + key + "'):''", what -> host.open(key, unquote(what))));
            t.setOnLongClickListener(v -> { hold(key); return true; });
            targets[i] = t;
            parent.addView(t, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Dir.start()));
        }
        if (before != null) targets[indexOf(MT)].requestFocus();   // R-1097: a team was chosen from here and the page made anew: the place stays with the cards
    }

    /** R-1097: while a card has the focus the page is asked where its cards are, so one that has gone lets it go at once and not at the next minute */
    static final long WATCH_MS = 3000;
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (removed || focused() == null) return;
            if (web.isShown() && web.hasWindowFocus()) js("typeof fsRects==='function'?fsRects():''", FootballFocus.this::place);
            web.postDelayed(this, WATCH_MS);
        }
    };

    /** The target of a card that is there now, null when the page has none. */
    View target(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return targets[i].getVisibility() == View.VISIBLE ? targets[i] : null;
        return null;
    }

    /** The card that has the focus now, null for none. */
    String focused() {
        for (int i = 0; i < KEYS.length; i++) if (targets[i].hasFocus()) return KEYS[i];
        return null;
    }

    void remove() { removed = true; web.removeCallbacks(watch); for (View t : targets) parent.removeView(t); parent.removeView(glass); }

    /** the home shows another photo */
    void photo() { glass.read(); }
    void ground() { glass.tell(); }

    /** The page is loaded or the home laid out again, and each minute: the cards' room, the look, and the targets over them. */
    void fit() {
        int h = Math.max(1, activity.getResources().getDisplayMetrics().heightPixels);
        light(host.light());
        js("typeof fsBox==='function'?fsBox(" + Math.round(host.top() * 1080f / h) + "," + Math.round(host.end() * 1080f / h) + ",'" + host.hidden() + "','" + host.league() + "'):typeof FS==='undefined'||FS.miss?'" + NONE + "':''", said -> {
            if (NONE.equals(unquote(said)) && !removed) host.missing(); else place(said);
        });
    }

    /** OK held on a card, or the settings' row (on the game) */
    void hold(String key) { js("typeof fsMenu==='function'?fsMenu():''", said -> { View t = target(key); if (!removed && t != null) host.hold(t, key, unquote(said)); }); }

    /** the page's answer when it cannot draw these cards */
    private static final String NONE = "none";

    /** the last look at a page that has had its time: still nothing drawn is as good as never */
    void late() { if (!drawn && !removed) host.missing(); }

    /** R-1420: the cards' words are white on the glass in the light look too; only the shade on the photo follows it */
    void light(boolean on) { glass.light(on); js("typeof fbLight==='function'?fbLight(false):''", null); }

    /** Each target exactly over its card, as the page says ("mt:l,t,w,h,<its words>;lv:…" in CSS px, the words URI-encoded); a card it leaves out has none. */
    private void place(String value) {
        String said = unquote(value);
        if (removed || said.isEmpty() || NONE.equals(said)) return;   // the drawing is not here yet: the first target stays 1 px
        drawn = true;
        float d = activity.getResources().getDisplayMetrics().density;   // the page's px are dp
        boolean[] there = new boolean[KEYS.length];
        java.util.List<int[]> grounds = new java.util.ArrayList<>();
        for (String part : said.split(";")) {
            int colon = part.indexOf(':');
            String[] r = part.substring(colon + 1).split(",");
            for (int i = 0; i < KEYS.length; i++) if (colon > 0 && KEYS[i].equals(part.substring(0, colon)) && r.length >= 4) try {
                View t = targets[i];
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) t.getLayoutParams();
                int[] e = SportChoice.edges(Float.parseFloat(r[0]), Float.parseFloat(r[1]), Float.parseFloat(r[2]), Float.parseFloat(r[3]), d);   // from the page's left; the targets hang from the reading start (Dir.start())
                int x = e[0], w = Math.max(1, e[2] - e[0]), high = Math.max(1, e[3] - e[1]);
                int side = Dir.rtl() ? webParams.width - x - w : x, top = webParams.topMargin + e[1];
                if (p.width != w || p.height != high || p.topMargin != top || (Dir.rtl() ? p.rightMargin : p.leftMargin) != side) {
                    p.width = w; p.height = high; p.topMargin = top;
                    if (Dir.rtl()) p.rightMargin = side; else p.leftMargin = side;
                    t.setLayoutParams(p);
                }
                String words = r.length > 4 ? Uri.decode(r[4]) : "";
                if (!words.isEmpty() && !words.contentEquals(t.getContentDescription())) t.setContentDescription(words);
                there[i] = true;
                if (!PK.equals(KEYS[i])) grounds.add(e);
            } catch (NumberFormatException ignored) { }
        }
        glass.cards(grounds.toArray(new int[0][]));
        boolean moved = false;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < KEYS.length; i++) {   // what came first, so that the focus has a place to go
            boolean want = there[i] || MT.equals(KEYS[i]), is = targets[i].getVisibility() == View.VISIBLE;
            if (want == is || want == (pass == 1)) continue;
            if (!want && targets[i].hasFocus()) targets[beside(i, there)].requestFocus();
            targets[i].setVisibility(want ? View.VISIBLE : View.GONE);
            moved = true;
        }
        if (moved) host.changed();
        if (again != null) {
            int i = indexOf(PK.equals(again) ? MT : again);   // (a team was chosen: its game)
            if (there[i] && targets[i].hasFocus()) { again = null; js("typeof fsFocus==='function'?fsFocus('" + KEYS[i] + "'):''", this::place); }   // R-1160: it took the focus before the page was there to show it
            else if (there[i]) { again = null; targets[i].requestFocus(); }   // the live card and the table may come a little later than the game
        }
    }

    /** where the focus goes from a card that has gone: the other one of its side, else the team's game */
    private static int beside(int gone, boolean[] there) {
        int other = indexOf(LV.equals(KEYS[gone]) ? TB : TB.equals(KEYS[gone]) ? LV : MT);
        return there[other] ? other : indexOf(MT);
    }

    private static int indexOf(String key) { return java.util.Arrays.asList(KEYS).indexOf(key); }

    private interface Then { void got(String value); }

    private void js(String code, Then then) {
        web.evaluateJavascript(code, then == null ? null : v -> then.got(v == null ? "" : v));
    }

    /** a JS string as evaluateJavascript hands it back ("\"1\"") to its text */
    static String unquote(String v) {
        if (v == null || v.equals("null")) return "";
        v = v.trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length() - 1);
        return v.replace("\\\"", "\"");
    }
}
