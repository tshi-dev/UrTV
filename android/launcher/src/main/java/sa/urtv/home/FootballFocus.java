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
        /** OK held on a card (R-1062) */
        void hold();
    }

    /** the team's game, live now (or the other games), the table (or the coming games), and «اختر فريقك» inside the first while no team is chosen */
    static final String MT = "mt", LV = "lv", TB = "tb", PK = "pk";
    static final String[] KEYS = {LV, TB, MT, PK};
    /** the WebView's height at 1080p: the cards end at 716 and the shade under them fades out behind the tray */
    static final int HEIGHT_1080 = 832;

    private final Activity activity;
    private final ViewGroup parent;
    private final WebView web;
    private final FrameLayout.LayoutParams webParams;
    private final Host host;
    private final View[] targets = new View[KEYS.length];
    private boolean removed;

    FootballFocus(Activity activity, ViewGroup parent, WebView web, FrameLayout.LayoutParams webParams, Host host) {
        this.activity = activity;
        this.parent = parent;
        this.web = web;
        this.webParams = webParams;
        this.host = host;
        for (int i = 0; i < KEYS.length; i++) {
            final String key = KEYS[i];
            View t = new View(activity);
            t.setId(View.generateViewId());
            t.setFocusable(true);
            t.setContentDescription(S.t("المباريات"));   // until the page has said its own words
            t.setVisibility(MT.equals(key) ? View.VISIBLE : View.GONE);
            t.setOnFocusChangeListener((v, has) -> {
                if (has) js("typeof fsFocus==='function'?fsFocus('" + key + "'):''", this::place);
                else v.post(() -> { if (focused() == null && !removed) js("typeof fsFocus==='function'?fsFocus(''):''", this::place); });   // the focus left the cards
                host.focus(v, key, has);
            });
            t.setOnClickListener(v -> js("typeof fsOpen==='function'?fsOpen('" + key + "'):''", what -> host.open(key, unquote(what))));
            t.setOnLongClickListener(v -> { host.hold(); return true; });
            targets[i] = t;
            parent.addView(t, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Dir.start()));
        }
    }

    /** The target of a card that is there now, null when the page has none. */
    View target(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return targets[i].getVisibility() == View.VISIBLE ? targets[i] : null;
        return null;
    }

    /** The card that has the focus now, null for none. */
    private String focused() {
        for (int i = 0; i < KEYS.length; i++) if (targets[i].hasFocus()) return KEYS[i];
        return null;
    }

    void remove() { removed = true; for (View t : targets) parent.removeView(t); }

    /** The page is loaded or the home laid out again, and each minute: the cards' room, the look, and the targets over them. */
    void fit() {
        int h = Math.max(1, activity.getResources().getDisplayMetrics().heightPixels);
        light(host.light());
        js("typeof fsBox==='function'?fsBox(" + Math.round(host.top() * 1080f / h) + "," + Math.round(host.end() * 1080f / h) + "):''", this::place);
    }

    void light(boolean on) { js("typeof fbLight==='function'?fbLight(" + on + "):''", null); }

    /** Each target exactly over its card, as the page says ("mt:l,t,w,h,<its words>;lv:…" in CSS px, the words URI-encoded); a card it leaves out has none. */
    private void place(String value) {
        String said = unquote(value);
        if (removed || said.isEmpty()) return;   // the drawing is not here yet: the first target stays 1 px
        float d = activity.getResources().getDisplayMetrics().density;   // the page's px are dp
        boolean[] there = new boolean[KEYS.length];
        for (String part : said.split(";")) {
            int colon = part.indexOf(':');
            String[] r = part.substring(colon + 1).split(",");
            for (int i = 0; i < KEYS.length; i++) if (colon > 0 && KEYS[i].equals(part.substring(0, colon)) && r.length >= 4) try {
                View t = targets[i];
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) t.getLayoutParams();
                int w = Math.max(1, Math.round(Float.parseFloat(r[2]) * d)), x = Math.round(Float.parseFloat(r[0]) * d);   // from the page's left; the targets hang from the reading start (Dir.start())
                int side = Dir.rtl() ? webParams.width - x - w : x, top = webParams.topMargin + Math.round(Float.parseFloat(r[1]) * d), high = Math.max(1, Math.round(Float.parseFloat(r[3]) * d));
                if (p.width != w || p.height != high || p.topMargin != top || (Dir.rtl() ? p.rightMargin : p.leftMargin) != side) {
                    p.width = w; p.height = high; p.topMargin = top;
                    if (Dir.rtl()) p.rightMargin = side; else p.leftMargin = side;
                    t.setLayoutParams(p);
                }
                String words = r.length > 4 ? Uri.decode(r[4]) : "";
                if (!words.isEmpty() && !words.contentEquals(t.getContentDescription())) t.setContentDescription(words);
                there[i] = true;
            } catch (NumberFormatException ignored) { }
        }
        boolean moved = false;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < KEYS.length; i++) {   // what came first, so that the focus has a place to go
            boolean want = there[i] || MT.equals(KEYS[i]), is = targets[i].getVisibility() == View.VISIBLE;
            if (want == is || want == (pass == 1)) continue;
            if (!want && targets[i].hasFocus()) targets[indexOf(MT)].requestFocus();
            targets[i].setVisibility(want ? View.VISIBLE : View.GONE);
            moved = true;
        }
        if (moved) host.changed();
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
