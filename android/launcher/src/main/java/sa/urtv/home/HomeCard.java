package sa.urtv.home;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.util.Collections;

/**
 * The optional cards on the home screen: the screensaver's page in card-only mode (#widget=1), showing
 * up to three cards picked in the screensaver's settings («البطاقة الأولى» … «الثالثة»), all in one WebView
 * whose box grows with their number (see Sizer). Off by default; while off no WebView is created. Settings
 * come from the screensaver app's ConfigProvider (same signing key).
 *
 * «المهام» among the cards is a button: a transparent focus target (live()) sits over that card inside the same
 * FrameLayout, and the page (#live=1) draws its mic mark and, while the target has the focus, its solid block (setLiveFocus), over a larger one here ({@link #block}).
 * The WebView itself stays unfocusable; the focus and OK are the Android side's, like a pill's. The target is moved over
 * the card by what the page says about where it is (liveRect), so the page stays the one place that lays the cards out.
 *
 * «الأسهم» among the cards is a button the same way (docs/PROPOSALS-NOV2.md §6): its own target (market()), the page's ring and no mark;
 * OK opens «الأسواق» (Live.markets()).
 */
final class HomeCard {
    private static final String PREFS = "homecard";   // the last settings read from the screensaver
    /** «ألبوم صوري»: not a real address; the page asks for N.jpg?s=900 and dates.json here and the screensaver app's provider answers (READ_CONFIG, read-only) */
    private static final String OWN_BASE = "https://own.urtv.invalid/";
    private static final Uri OWN_URI = Uri.parse("content://sa.urtv.screensaver.config/own");

    private WebResourceResponse ownPhoto(String name) {
        try {
            if ("dates.json".equals(name)) {
                StringBuilder b = new StringBuilder("[");
                try (Cursor c = activity.getContentResolver().query(OWN_URI, null, null, null, null)) {
                    String d = c != null && c.moveToFirst() ? c.getString(c.getColumnIndex("dates")) : "";
                    if (d != null && !d.isEmpty()) {
                        String[] all = d.split(",");
                        for (int k = 0; k < all.length; k++) b.append(k > 0 ? "," : "").append('"').append(all[k].matches("[0-9-]{10}") ? all[k] : "").append('"');   // a photo whose day nobody knew keeps its place in the list
                    }
                }
                return new WebResourceResponse("application/json", "UTF-8", new java.io.ByteArrayInputStream(b.append(']').toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([1-9]|[1-4][0-9]|50)\\.jpg(\\?s=([0-9]{3,4}))?").matcher(name);
            if (!m.matches()) return null;
            int n = Integer.parseInt(m.group(1)), max = m.group(3) == null ? 1920 : Math.min(1920, Integer.parseInt(m.group(3)));
            // one photo at a time, decoded smaller than the screen when the card is small: the album never holds two big bitmaps
            try (java.io.InputStream in = new java.io.FileInputStream(activity.getContentResolver().openFileDescriptor(Uri.withAppendedPath(OWN_URI, String.valueOf(n)), "r").getFileDescriptor())) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(1 << 18);
                byte[] buf = new byte[16384];
                for (int r; (r = in.read(buf)) > 0; ) o.write(buf, 0, r);
                return new WebResourceResponse("image/jpeg", null, new java.io.ByteArrayInputStream(PhotoShrink.toSize(o.toByteArray(), max)));
            }
        } catch (Exception | OutOfMemoryError e) {
            return new WebResourceResponse("image/jpeg", null, 404, "Not Found", Collections.<String, String>emptyMap(), new java.io.ByteArrayInputStream(new byte[0]));
        }
    }

    static final String FONTS = "https://raw.githubusercontent.com/tshi-dev/UrTV/master/assets/fonts/";

    /** Sent inside the app when the cards were changed from the phone: the home screen in front follows at once. */
    static final String CHANGED = "sa.urtv.home.CARDS_CHANGED";
    /** 4.5 «ختمة البيت»: with CHANGED, a change that comes in presses one after another (parts taken and read, on phones too): the cards follow this long after the last one, not at each */
    static final String SETTLE = "settle";
    static final long SETTLE_MS = 4_000;

    /** The box in pixels, {width, height}, for that many cards; asked again whenever the screen is laid out. */
    /** {width, height} of the box for that many cards; with {@code row} (4.4 «التخطيط: كنبة») {width, height, its distance from the screen's bottom} of the strip above the tray */
    interface Sizer { int[] box(int cards, boolean row); }

    /** What the home screen does with the «المهام» card (and the stocks card): it gained or lost the focus, OK was pressed on it. */
    /** changed(): the focus targets are other views now (or none): the home wires its ways to them again. turned(): «كنبة», another card has its turn. lost(): «tvOS», the card in focus is no longer one to stand on. */
    interface Live { void focus(View target, boolean has); void open(); default void markets() { } default void changed() { } /** the settings were read and what they ask for is on the screen (or there is no card) */ default void landed() { } default void turned() { } default void lost() { }
        /** R-1493, in every look: OK on any other card (the games' page for a game's, else a word how to change it); OK held on any card: its menu. {@code kind}: the person's card */
        default void card(String kind) { } default void hold(View target, String kind) { }
        /** 4.5 OK on «ختمة البيت»: its page */ default void khatma() { } }

    private final Activity activity;
    private final ViewGroup parent;
    private final FrameLayout.LayoutParams params;
    private final Sizer sizer;
    private WebView web;
    /** LAYOUT.md: the frosted glass behind the cards (null: the page draws its own boxes) */
    private CardFrost frost;
    private String url;
    /** the page's address on the screen, null for none */
    String shownUrl() { return url; }
    private volatile int cards;   // how many the page in `web` shows
    /** how many cards the page shows now (0: none, or the football layout) */
    int shownCards() { return cards; }
    private volatile boolean prayerTimes;   // the audit (H5): today's prayer times are on the screen (a prayer card, or the football home's widget)
    boolean prayerTimes() { return prayerTimes; }
    private volatile boolean tasks;   // «المهام» is one of them: `target` exists
    private View target;
    private FrameLayout.LayoutParams targetParams;
    private volatile boolean stocks;   // «الأسهم» is one of them: `market` exists
    private View market;
    private FrameLayout.LayoutParams marketParams;
    private volatile boolean stocksFirst;   // the stocks card comes before «المهام» among the cards
    private final Live live;
    private final RenderGuard guard = new RenderGuard();
    private boolean resumed;
    /**
     * «المظهر ← الواجهة» is «كرة القدم» (docs/PROPOSALS-NOV2.md §1): the page shows the football home's three widgets instead of the cards,
     * from the screen's top to above the favourites' tray, and FootballFocus puts a focus target over each. Nothing else changes.
     */
    private volatile boolean football;
    /** 4.4 «التخطيط: كنبة»: the cards in one low strip above the apps tray, the screen's width (the page's #row=1); the big clock is then alone in the middle */
    private volatile boolean row;
    private volatile String place = CouchPlan.ROW;
    /** «كنبة» (not the football home): the big clock is in its fixed box whether a card is shown or not */
    private volatile boolean couch;
    /** the layout was read at least once: until then couch() is not an answer (MainActivity.firstLook has the kept one) */
    private volatile boolean layoutRead;
    boolean layoutRead() { return layoutRead; }
    /** 4.4 the look «tvOS» (layout tvos, LAYOUT.md §11): the page shows one card at a time, large (its #hero=1), and TvosCards says whose turn it is */
    private volatile boolean tvos;
    private TvosCards.Around around;   // the home's side of that look (TvosHome), while it is on
    private TvosCards hero;   // its cards' turns, while there is a page
    void around(TvosCards.Around a) {
        around = a;
        if (a != null && tvos && web != null && hero == null) { destroy(); if (resumed) refresh(); }   // the page came before its home did: made again with its turns
    }
    /** «tvOS»'s one focus target is among targets(): the arrows on it turn the card */
    boolean turns(View v) { return hero != null && hero.target == v; }
    void turnCard(int step) { if (hero != null) hero.ask(step); }
    /** the minute turned: the words may have moved, a prayer may be near */
    void minute() { if (hero != null && !loading) hero.ask(0); }
    /** a new page fills in steps, the fonts and then the first answers: it is asked at once, then after these waits. Only while the home is in front; the way back goes on where it stopped */
    private static final long[] YOUNG_MS = {0, 300, 2200, 5500};
    private int young = YOUNG_MS.length;
    private final Runnable younger = new Runnable() { @Override public void run() { young++; minute(); askYoung(); } };
    private void askYoung() {
        idle.removeCallbacks(younger);
        if (resumed && hero != null && young < YOUNG_MS.length) idle.postDelayed(younger, YOUNG_MS[young]);
    }
    /** a key was pressed anywhere on the home */
    void keyed() { if (hero != null) hero.keyed(); }
    /** the cards are in the strip above the tray (not beside the clock) */
    boolean inRow() { return row && cards > 0; }
    /** «كنبة», with cards or «بدون» */
    boolean couch() { return couch; }
    /** the strip's top in the window while it is on the screen (row, laid out), else -1: «كنبة»'s side cards keep above it (SideCards) */
    int stripTop() {
        if (web == null || !inRow() || web.getHeight() == 0 || web.getVisibility() != View.VISIBLE) return -1;
        int[] at = new int[2];
        web.getLocationInWindow(at);
        return at[1];
    }
    /** the layout the home showed last, for the report (a word, nothing else) */
    static volatile boolean footballShown;
    private FootballFocus.Host footballHost;
    private FootballFocus footballFocus;
    /** the cards' own place, put back when the home leaves the football layout */
    private final int gravity0, left0, top0, right0;

    HomeCard(Activity activity, ViewGroup parent, FrameLayout.LayoutParams params, Sizer sizer, Live live) {
        this.activity = activity;
        this.parent = parent;
        this.params = params;
        this.sizer = sizer;
        this.live = live;
        gravity0 = params.gravity; left0 = params.leftMargin; top0 = params.topMargin; right0 = params.rightMargin;
    }

    /** What the home does with the football layout's widgets (set once, before the first refresh). */
    void football(FootballFocus.Host host) { footballHost = host; }

    /** The football layout is on (the page in the WebView shows its widgets). */
    /** a page is being loaded now: the home's last picture (HomeSnapshot) stays in front of it until it has painted */
    boolean loading() { return loading; }
    private boolean loading;

    boolean isFootball() { return web != null && footballFocus != null; }

    /** the home shows another photo or scene: the cards' glass follows (UI thread) */
    /** R-1421: what stands under the page's crests */
    void ground(View host, CardGlass glass, float[][] cards) {
        CardGlass.tell(web, host, glass, cards);
        stands = glass == null || cards.length == 0 ? null : () -> CardGlass.tell(web, host, glass, cards);
    }
    private Runnable stands;
    /** the page is a new one: it is told again */
    private void standsAgain() { if (footballFocus != null) footballFocus.ground(); else if (frost != null) frost.tell(); else if (stands != null) stands.run(); }
    void photo() { if (footballFocus != null) footballFocus.photo(); if (frost != null) frost.photo(); }

    /** «الملعب»'s menu over the big game, from the settings; false: its cards are not here yet */
    boolean sportMenu() {
        if (footballFocus == null || loading || !resumed) return false;
        footballFocus.hold(FootballFocus.MT);
        return true;
    }

    /** the football home by what was read last, its page on its way or here */
    boolean footballChosen() { return football; }

    /** «الملعب» draws its letters by the TV's own size (1 to 1.3), as the rest of the home */
    private String sized(String u) {
        float k = Math.max(1f, Math.min(1.3f, activity.getResources().getConfiguration().fontScale));
        return u == null || k == 1f ? u : u + "&letters=" + String.format(java.util.Locale.ROOT, "%.2f", k);
    }

    /** A football widget's focus target ("wx", "pr", "mt"), null when the layout is off. */
    View footballTarget(String key) { return footballFocus == null ? null : footballFocus.target(key); }

    /** The home's look changed: the widgets' glass follows (the cards keep theirs). */
    void light(boolean on) { lightNow = on; if (footballFocus != null) footballFocus.light(on); }
    /** the look of the home now (GlassStyle.LOOKS): the cards' material is this look's */
    void look(String look) { lookNow = GlassStyle.look(look); }
    private volatile String lookNow = GlassStyle.LOOKS[0];

    private volatile boolean lightNow;

    /** The focus target over the «المهام» card, or null when it is not among the cards. */
    View live() { return target; }

    /** The focus target over the stocks card, or null when it is not among the cards. */
    View market() { return market; }

    /** The cards' focus targets in the cards' order (none, one or two): of the cards that are on the screen now, never of one whose turn is over. */
    java.util.List<View> targets() {
        java.util.List<View> l = new java.util.ArrayList<>();
        if (hero != null) { if (hero.target.getVisibility() == View.VISIBLE) l.add(hero.target); return l; }
        if (target != null && target.getVisibility() == View.VISIBLE) l.add(target);
        if (market != null && market.getVisibility() == View.VISIBLE) l.add(stocksFirst ? 0 : l.size(), market);
        if (spots.isEmpty()) return l;
        java.util.List<View> all = new java.util.ArrayList<>();   // «كنبة»: every card that shows, in their order
        for (String k : kinds) { View v = viewOf(k); if (v != null && v.getVisibility() == View.VISIBLE) all.add(v); }
        return all;
    }

    // ---- «كنبة» (4.4 «بطاقاتك») and, since R-1062, «كلاسيكي»: every card takes the focus, like «المهام» and the stocks card always did. R-1493 (the owner: a press must not change the card): OK opens what the card is about, OK held its menu;
    // «كنبة» has «move it» there: the card is in the hand, the arrows move it and OK puts it down. The page moves the words at once (couchSwap); the settings app is told when it is put down.

    /** the cards the page shows, in order (a kind each) */
    private volatile java.util.List<String> kinds = java.util.Collections.emptyList();
    private static final class Spot { String kind; View view; FrameLayout.LayoutParams at; }
    private final java.util.List<Spot> spots = new java.util.ArrayList<>();
    private String held;   // the card in the hand
    private String sportAgain;   // the same of «الملعب»'s cards
    /** R-1097: the downloaded page could not draw «الملعب» (no drawing of its build within reach): the launcher's own page, whole on this TV, until the next start */
    private static volatile boolean ownSport;
    void sportMissing() {
        if (ownSport || footballFocus == null || url == null || url.startsWith(HomeCardChoice.BASE) || url.startsWith(HomeCardChoice.BASE_EN)) return;
        ownSport = true;
        if (resumed) refresh();
    }
    private int again = -1;   // the place that had the focus as its page went (another card was chosen in «بطاقاتك»)

    private View viewOf(String kind) {
        if ("tasks".equals(kind)) return target;
        if ("stocks".equals(kind)) return market;
        for (Spot s : spots) if (s.kind.equals(kind)) return s.view;
        return null;
    }
    private String kindOf(View v) {
        if (v == null) return null;
        if (v == target) return "tasks";
        if (v == market) return "stocks";
        for (Spot s : spots) if (s.view == v) return s.kind;
        return null;
    }

    private void addSpots() {
        for (final String k : kinds) {
            if ("tasks".equals(k) || "stocks".equals(k)) continue;
            final boolean khatma = "khatma".equals(k);
            final Spot s = new Spot();
            s.kind = k;
            s.view = new View(activity);
            s.view.setId(View.generateViewId());
            s.view.setFocusable(true);
            s.view.setContentDescription(S.tv(CardExamples.name(k)));
            s.view.setOnFocusChangeListener((v, has) -> {
                focused(has, k);
                if (has) placeSpots();
                live.focus(v, has);
            });
            s.view.setOnClickListener(v -> { if (khatma) live.khatma(); else live.card(k); });
            s.view.setOnLongClickListener(v -> { live.hold(v, k); return true; });
            s.at = new FrameLayout.LayoutParams(params);
            parent.addView(s.view, s.at);
            spots.add(s);
        }
        for (View v : new View[] {target, market}) if (v != null) v.setOnLongClickListener(x -> { live.hold(x, kindOf(x)); return true; });
    }

    /**
     * R-1160: which card has the focus now, said to the page again. The focus target takes the focus as it is made, before its page is there (a page let go
     * behind another screen, a changed choice): what its listener said then went to an empty page, and the card stood in the focus with no sign of it.
     */
    private void sayFocus() {
        if (web == null || loading || football || hero != null) return;
        String k = null;
        for (View t : targets()) if (t.hasFocus()) k = kindOf(t);
        focused(k != null, k == null ? "tasks" : k);
    }

    /**
     * R-1383 (the owner's rule: no outlines): the card in focus is one solid block, brighter and bigger, with no line round it. The page fills the card and turns its words; a page cannot draw
     * past its own edge, so the same colour stands here between the glass and the page, a little larger than the card (more while it is in the hand). The page says the colour; one that says
     * none (one big card: its glass is the clock's too, the page draws the block inside it) has none here.
     */
    private View block;
    private int blockColor;   // 0: the page has said none yet
    static final int GROWN = 8, GROWN_HELD = 14;   // of 1080, on each side; the cards stand 22 apart or more

    private void focused(boolean has, String kind) {
        lay();   // away from the card that lost it at once, not a moment later
        final WebView of = web;
        if (of == null) return;
        of.evaluateJavascript("typeof setLiveFocus==='function'?setLiveFocus(" + has + ",'" + kind + "'):''", said -> {
            int c = blockColor(said);
            if (of != web || c == 0) return;
            blockColor = c;
            lay();
        });
    }

    /** the page's answer, "#RRGGBB" in the quotes of evaluateJavascript; 0: anything else (an older page, no card in focus) */
    static int blockColor(String said) {
        if (said == null || !said.matches("\"#[0-9A-Fa-f]{6}\"")) return 0;
        return 0xFF000000 | Integer.parseInt(said.substring(2, 8), 16);
    }

    /** the block behind the card in focus, where its target stands; none: away */
    private void lay() {
        if (block == null) return;
        View on = null;
        for (View t : targets()) if (t.hasFocus()) on = t;
        if (on == null || blockColor == 0 || on.getTag() != PLACED || !(on.getLayoutParams() instanceof FrameLayout.LayoutParams)) { block.setVisibility(View.GONE); return; }
        int h = activity.getResources().getDisplayMetrics().heightPixels, g = CouchPlan.px(held != null ? GROWN_HELD : GROWN, h);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams((FrameLayout.LayoutParams) on.getLayoutParams());
        p.leftMargin -= g; p.topMargin -= g; p.rightMargin -= g; p.bottomMargin -= g;
        p.width += 2 * g; p.height += 2 * g;
        android.graphics.drawable.GradientDrawable fill = new android.graphics.drawable.GradientDrawable();
        fill.setColor(blockColor);
        fill.setCornerRadius(CouchPlan.px(couch ? CouchPlan.CARD_RADIUS : HomeGrid.RADIUS, h) + g);
        block.setBackground(fill);
        block.setLayoutParams(p);
        block.setVisibility(View.VISIBLE);
    }
    private static final Object PLACED = new Object();   // a focus target that stands on its card (until the page has said where it is, it covers the whole box)

    private void placeSpots() { if (web != null) for (Spot s : spots) place(s.view, s.at, "liveRect('" + s.kind + "')"); }

    /** the card under that focus target is in the hand; false: it is no card, or there is nothing to change places with */
    boolean take(View v) {
        if (!movable(v)) return false;
        String k = held = kindOf(v);
        web.evaluateJavascript("typeof couchHold==='function'&&couchHold('" + k + "')", null);
        lay();
        return true;
    }
    /** R-1493: that card can be moved on the home itself: «كنبة»'s row, with another card to change places with */
    boolean movable(View v) { return couch && web != null && !loading && kindOf(v) != null && targets().size() > 1; }
    boolean holding() { return held != null; }
    java.util.List<String> order() { return kinds; }
    int placeOf(String kind) { return Math.max(0, kinds.indexOf(kind)); }

    /** the card in the hand one place on ({@code step} 1) or back among those that show; false at an end */
    boolean moveStep(int step) {
        java.util.List<View> l = targets();
        int i = l.indexOf(viewOf(held)), to = i + step;
        if (i < 0 || to < 0 || to >= l.size()) return false;
        String other = kindOf(l.get(to));
        kinds = CardsPlan.swap(kinds, held, other);
        tasksAt = kinds.indexOf("tasks");
        stocksAt = kinds.indexOf("stocks");
        stocksFirst = stocksAt >= 0 && (tasksAt < 0 || stocksAt < tasksAt);
        web.evaluateJavascript("typeof couchSwap==='function'&&couchSwap('" + held + "','" + other + "')", null);
        placeTarget();
        placeMarket();
        placeSpots();
        live.changed();
        return true;
    }

    /** put down: the page keeps running with the cards as they stand; {@code panels} is what was written (null: nothing was) */
    java.util.List<String> drop() {
        held = null;
        if (web != null) web.evaluateJavascript("typeof couchHold==='function'&&couchHold('')", null);
        lay();
        return kinds;
    }

    /** it was not written: the page is made again in the order that is kept */
    void undo() { url = ""; if (resumed) refresh(); }   // R-636: behind another app only marked: the next return (refresh) makes it again

    /** the new order was written: the page on the screen already has it, so its next address is not a reason to load it again */
    void moved() {
        final int gen = refreshGen;
        new Thread(() -> { final Read r = readUrl(); final String now = r.url; activity.runOnUiThread(() -> {
            if (web == null || now == null || gen != refreshGen) return;
            url = now;
            if (held == null) take(r);   // a card is in the hand again: its order is the hand's
        }); }, "homecard-moved").start();
    }

    // ---- «كنبة»: more cards than places (a notice took one): they take turns in the last place. The turn is told from here (couchTurn in the page), so the
    // focus targets always are those of the cards that show, and the card in focus never leaves under it.

    static final long TURN_MS = 20_000;
    private int turn;
    private volatile int tasksAt = -1, stocksAt = -1;   // their places among the cards
    private final Runnable turning = new Runnable() {
        @Override public void run() {
            if (!resumed || web == null || !couch) return;   // the next page (create) or the next return (refresh) starts it again
            idle.postDelayed(this, TURN_MS);
            if (cards <= places() || loading) return;
            if (!held(turn + 1)) return;   // the focus is on the card that would go
            turn(turn + 1);
        }
    };

    private void startTurns() { idle.removeCallbacks(turning); if (couch) idle.postDelayed(turning, TURN_MS); }

    /** the places the strip has now, as the page counts them */
    private int places() { return CouchPlan.SIDES.equals(place) ? cards : CouchPlan.places(params.width * 1080f / activity.getResources().getDisplayMetrics().heightPixels, cards); }

    /** for HomeSnapshot: whose turn it is among more cards than places */
    int turnNow() { return hero != null ? hero.now() : couch && cards > places() ? turn % (cards - places() + 1) : 0; }

    private boolean on(int at, int turn) { return at >= 0 && CouchPlan.shown(at, cards, places(), turn); }

    /** at that turn the card in focus, if one is, is still there */
    private boolean held(int turn) { 
        if (held != null) return false;   // nothing moves under the hand
        for (Spot s : spots) if (s.view.hasFocus() && !on(kinds.indexOf(s.kind), turn)) return false;
        return !(target != null && target.hasFocus() && !on(tasksAt, turn)) && !(market != null && market.hasFocus() && !on(stocksAt, turn));
    }

    private void turn(int to) {
        turn = to;
        web.evaluateJavascript("typeof couchTurn==='function'&&couchTurn(" + turn + ")", null);
        if (shownTargets()) live.turned();
        placeTarget();
        placeMarket();
        placeSpots();
    }

    /** the strip got wider or narrower: the card in focus stays among those that show */
    private void placesChanged() {
        if (!couch || web == null) return;
        int k = places(), to = cards <= k ? 0 : turn;
        if (cards > k) for (int i = 0; i <= cards - k && !held(to); i++) to = i;
        if (to != turn) turn(to); else if (shownTargets()) live.turned();
    }

    /** the focus targets follow the cards that show; true when one came or went. One that goes points nowhere: Android 8.0 follows a hidden view's own arrows round for ever */
    private boolean shownTargets() {
        boolean changed = false;
        java.util.List<View> each = new java.util.ArrayList<>(java.util.Arrays.asList(target, market));
        for (Spot s : spots) each.add(s.view);
        for (View v : each) {
            if (v == null) continue;
            int want = !couch || on(v == target ? tasksAt : v == market ? stocksAt : kinds.indexOf(kindOf(v)), turn) ? View.VISIBLE : View.GONE;
            if (v.getVisibility() == want) continue;
            if (want == View.GONE) pointNowhere(v);
            v.setVisibility(want);
            changed = true;
        }
        return changed;
    }

    static void pointNowhere(View v) {
        v.setNextFocusLeftId(View.NO_ID);
        v.setNextFocusRightId(View.NO_ID);
        v.setNextFocusUpId(View.NO_ID);
        v.setNextFocusDownId(View.NO_ID);
    }

    /** The screen was laid out again (the dock's names, the clock's width): the box may have to move. */
    void fit() {
        if (web == null) return;
        if (tvos) return;   // its place never moves
        if (footballFocus != null) { footballFocus.fit(); return; }   // the widgets' box is the screen's width, always: only where they start moves
        int[] b = sizer.box(cards, row);
        if (b[0] == params.width && b[1] == params.height && (!row || b[2] == params.bottomMargin)) return;
        place(b);
        web.setLayoutParams(params);
        placesChanged();
        placeTarget();
        placeMarket();
        idle.removeCallbacks(seat);
        idle.postDelayed(seat, 300);
    }

    /** the strip moved: the page lays its cards out a little later, and only then says where every one of them is (a pointer presses what is under it) */
    private final Runnable seat = new Runnable() { @Override public void run() { placeTarget(); placeMarket(); placeSpots(); } };

    /**
     * onResume: follow the current settings; a changed choice gets a fresh page. P1: the settings, the page's address and the copy of the screensaver's newer page are read OFF the UI
     * thread (they were a provider query and a file read in onResume, the TCL's flicker with B7): the card that is there goes on at once, with the last frame it drew, and a changed
     * address is applied when it comes.
     */
    void refresh() {
        resumed = true;
        idle.removeCallbacks(drop);
        idle.removeCallbacks(night);   // in use again: never let go now
        startTurns();
        if (hero != null) { hero.front(true); if (!loading) { hero.ask(0); askYoung(); } }
        if (web != null && !loading) { idle.removeCallbacks(kickPull); idle.postDelayed(kickPull, 5_000); }
        if (web != null) resumeWeb();
        sayFocus();
        final int gen = ++refreshGen;
        new Thread(new Runnable() {
            @Override public void run() {
                final Read now = readUrl();
                final String want = now.url;
                activity.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        final WebView before = web;
                        if (gen == refreshGen && resumed) {
                            if (want == null || !want.equals(url)) destroy();   // the old page goes with its own cards still known: the place that had the focus is kept (again)
                            take(now);
                            applyUrl(want);
                        }
                        appliedGen = gen;
                        if (web != before) live.changed();
                        if (gen == refreshGen) live.landed();
                    }
                });
            }
        }, "homecard-url").start();
    }

    private int refreshGen, appliedGen;
    /** the first cards are on their way: their address is being read (off the UI thread), so there is no card yet to go to and it is not known that there will be none */
    boolean coming() { return resumed && !hidden && web == null && appliedGen != refreshGen; }
    private volatile String previewLayout, previewCards;
    /** 4.5 «المظهر»: the layout and the cards a look under the focus would give (null: the saved ones); the next refresh shows them */
    void preview(String layout, String cards) { previewLayout = layout; previewCards = cards; previewIslam = previewOff = null; }
    private volatile String previewIslam, previewOff;
    /** R-1936: and what the page is told beside them (HomeCardChoice.tried) */
    void previewSays(String islam, String off) { previewIslam = islam; previewOff = off; }

    /** 4.5 HomeLook: the last refresh's url is in place and its page has drawn (or there is no page): the cover over a change of look may go */
    boolean settled() { return appliedGen == refreshGen && !loading && (web == null || web.getAlpha() >= 1f); }

    /** P9 (weak TVs only): the card's page is let go after this long behind another app; the return builds it again (a page is some tens of MB of the renderer's memory) */
    static final long IDLE_DROP_MS = 10 * 60 * 1000;
    private final android.os.Handler idle = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable drop = new Runnable() { @Override public void run() { if (!resumed) destroy(); } };

    /** 4.4 beta 3 (NightRebuild): when the page was built (elapsedRealtime, the TV's sleep counted) */
    private long builtAt;
    /** NightRebuild: while the home is away, the page is let go once a day at night (never in use); the next return builds it again */
    private final Runnable night = new Runnable() {
        @Override public void run() {
            if (resumed || web == null) return;
            if (NightRebuild.due(false, android.os.SystemClock.elapsedRealtime() - builtAt, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))) {
                android.util.Log.i("UrTVCard", "card rebuild=nightly");   // a fixed word
                destroy();
            } else idle.postDelayed(this, NightRebuild.CHECK_MS);
        }
    };

    /** «الوضع البسيط» without the card: its page is not made (and the one that was is let go) */
    void hide(boolean on) { hidden = on; if (on) destroy(); }
    private volatile boolean hidden;

    /** no page can stand here: nothing is counted as shown, so «كنبة» draws no glass for it and the home's message has the whole row */
    private void noCards() {
        cards = 0;
        tasks = stocks = false;
        if (couch) sizer.box(0, false);
    }

    private void applyUrl(String want) {
        if (want == null || hidden) { destroy(); if (couch || hidden) sizer.box(0, false); return; }   // «كنبة»: the row's glass goes with the last card
        if (want.equals(url)) return;
        destroy();
        // its renderer keeps dying (the cards stay off for now), or this TV has no WebView (4.3.5): the home without its cards, never a crash, and never their empty glass (R-1389)
        if (!guard.mayCreate(android.os.SystemClock.elapsedRealtime()) || !create(want)) { noCards(); return; }
        web.onResume();
        web.resumeTimers();
        ConfigSnapshot k = ConfigSnapshot.known();
        if (android.os.Build.VERSION.SDK_INT >= 23 && k != null && k.uiSmooth) {   // 4.4 beta 2 «تبديل الشكل بدون وميض»: a new page is shown from its first drawn frame (onPageCommitVisible), never as an empty (black) box while it loads
            final WebView w = web;
            w.setAlpha(0f);
            w.postDelayed(new Runnable() { @Override public void run() { w.setAlpha(1f); } }, HomeLook.WAIT_MS);   // at the latest
        }
    }

    /** the page runs again; B7 (first-frame guard): after another app the card flickered (a blank or half-drawn frame before the page painted again): it is shown once the page has drawn its first frame after the return (visual state), at the latest after 700 ms */
    private void resumeWeb() {
        web.onResume();
        web.resumeTimers();
        if (frost != null) frost.resume();
        if (guardNext && android.os.Build.VERSION.SDK_INT >= 23) {
            final WebView w = web;
            w.setAlpha(0f);
            w.postVisualStateCallback(++guardId, new WebView.VisualStateCallback() {
                @Override public void onComplete(long id) { if (w.getAlpha() < 1f) w.setAlpha(1f); dropStill(); }
            });
            w.postDelayed(new Runnable() { @Override public void run() { w.setAlpha(1f); dropStill(); } }, 700);
        } else dropStill();
        guardNext = false;
    }

    /**
     * 4.4 beta 3: the card's last frame, drawn once into a picture as an app comes in front, shown in the page's place (the same box, under it)
     * until the page has drawn again after the return: the way back shows the cards as they were, never a black or empty box. A page that cannot
     * be drawn this way leaves a clear picture (the box as before: no worse). Dropped as soon as the page is back, or with it.
     */
    private android.widget.ImageView still;
    private android.graphics.Bitmap stillBits;   // the picture's pixels, kept for the next pause of the same size

    private void keepStill() {
        if (web == null || web.getWidth() <= 0 || web.getHeight() <= 0 || !(web.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        dropStill();
        try {
            // 4.4 beta 4 (lag on the way out to an app): this runs in onPause, which the next app waits for, and a WebView drawn into a picture is drawn in
            // software. At half its size (StillSize) a quarter of the pixels, into a picture kept from the last time when it fits; it shows for at most the
            // 700 ms until the page draws again
            int w = StillSize.side(web.getWidth()), h = StillSize.side(web.getHeight());
            android.graphics.Bitmap b = stillBits != null && !stillBits.isRecycled() && stillBits.getWidth() == w && stillBits.getHeight() == h ? stillBits
                    : android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            stillBits = b;
            b.eraseColor(0);
            android.graphics.Canvas cv = new android.graphics.Canvas(b);
            cv.scale(w / (float) web.getWidth(), h / (float) web.getHeight());
            web.draw(cv);
            still = new android.widget.ImageView(activity);
            still.setImageBitmap(b);
            still.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
            still.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            still.setTranslationX(web.getTranslationX());
            still.setTranslationY(web.getTranslationY());
            parent.addView(still, parent.indexOfChild(web), new FrameLayout.LayoutParams((FrameLayout.LayoutParams) web.getLayoutParams()));
        } catch (RuntimeException | OutOfMemoryError e) {
            still = null;   // no picture: the card as before
        }
    }

    private void dropStill() {
        if (still == null) return;
        parent.removeView(still);
        still = null;
    }

    /** the card was paused (an app was in front): the next return holds the card until its first frame (B7) */
    private boolean guardNext;
    private long guardId;

    /** onPause: no timers or network while an app is in front. pauseTimers()/resumeTimers() are process-wide: safe here only because this card is the
     *  launcher's only WebView (tests/home_card_test.py checks it), so whoever adds a second WebView has to revisit both. */
    void pause() {
        resumed = false;
        idle.removeCallbacks(younger);
        if (hero != null) hero.front(false);
        if (frost != null) frost.pause();   // the perf review: no frost poll while an app is in front
        idle.removeCallbacks(kickPull);   // 4.4 the alarms already set cover the next 8 days
        idle.removeCallbacks(turning);
        guardNext = web != null;
        keepWords();
        keepStill();   // 4.4 beta 3 (users of 4.3.6: «البطاقات تصير صورة سوداء» on the way back): the last frame stays in the card's place
        if (web != null) { web.onPause(); web.pauseTimers(); }
        if (web != null && Ram.tight(activity)) idle.postDelayed(drop, IDLE_DROP_MS);   // P9: a weak TV does not keep a page it is not showing for long
        idle.removeCallbacks(night);
        if (web != null) idle.post(night);   // NightRebuild: asked now, then every half hour while away
    }

    /** the home is gone from the screen: a page that was begun again beside the look panel, after onPause, rests too */
    void left() { if (resumed) pause(); }

    /** what the cards say now, kept for the small pictures of the home (HomeMini): asked once as the home goes behind, never on a timer */
    private void keepWords() {
        if (web == null || loading || football) return;
        final Context app = activity.getApplicationContext();
        web.evaluateJavascript("typeof cardWords==='function'?cardWords():''", v -> CardWords.keep(app, v));
    }

    void destroy() {
        if (web == null) return;
        idle.removeCallbacks(younger);
        idle.removeCallbacks(kickPull);
        idle.removeCallbacks(night);
        again = -1;
        sportAgain = footballFocus == null ? null : footballFocus.focused();
        java.util.List<View> were = hero == null ? targets() : java.util.Collections.<View>emptyList();
        for (int i = 0; i < were.size(); i++) if (were.get(i).hasFocus()) again = i;   // the next page's card in that place takes it back
        for (Spot s : spots) { pointNowhere(s.view); parent.removeView(s.view); }
        spots.clear();
        if (target != null) { parent.removeView(target); target = null; targetParams = null; }
        held = null;
        if (footballFocus != null) { footballFocus.remove(); footballFocus = null; }
        if (hero != null) { TvosCards h = hero; hero = null; h.remove(); }
        if (market != null) { parent.removeView(market); market = null; marketParams = null; }
        dropStill();
        parent.removeView(web);
        if (frost != null) { parent.removeView(frost); frost = null; }
        if (block != null) { parent.removeView(block); block = null; blockColor = 0; }
        web.destroy();
        web = null;
        loading = false;   // let go while it loaded: nothing is on its way (settled: the clean home has no page)
        url = null;
    }

    /**
     * What the settings ask for, read whole off the UI thread and only then taken on it (take): the page, its cards and their focus targets are always of one read. The names are
     * the home card's own on purpose: here they are this read's.
     */
    private final class Read {
        boolean football, prayerTimes, row, couch, layoutRead, tvos, tasks, stocks, stocksFirst;
        int cards, tasksAt = -1, stocksAt = -1;
        String place = CouchPlan.ROW, url;
        java.util.List<String> kinds = java.util.Collections.emptyList();

        String url() {
            String frag = null, panel = null, layout = null, fit = "";
            ConfigSnapshot cfg = ConfigSnapshot.read(activity.getApplicationContext());   // 4.4 speed 6: the return's one answer, shared with the clock and the side cards
            if (cfg.real()) {
                frag = cfg.fragment;
                panel = cfg.panels();   // "a,b,c": every card; an older screensaver has only the first
                layout = cfg.layoutSaid() != null ? cfg.layoutSaid() : "classic";   // «المظهر ← الواجهة»; an older screensaver says nothing: classic
                fit = cfg.cardFit();   // 4.4 beta 2: each slot's decision (CardFit: "", wide, row4, picks, no); an older screensaver has none
            }   // else: the screensaver's settings are out of reach
            SharedPreferences sp = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            boolean guests = Guests.on(activity);   // «وضع الضيوف»: what is read is a guest's; it is not remembered, and what is remembered is stripped below
            if (!guests && frag != null && panel != null) {   // remember what was read, for when it can't be read; P6: written only when it changed, not at every return
                if (!frag.equals(sp.getString("frag", null)) || !panel.equals(sp.getString("panel", null)) || (layout != null && !layout.equals(sp.getString("layout", null))))
                    sp.edit().putString("frag", frag).putString("panel", panel).putString("layout", layout).apply();
            }
            if (layout == null) layout = sp.getString("layout", "classic");
            // Unreadable settings (the screensaver is missing, too old, or signed with another key, e.g. reinstalled
            // before this app): keep the last cards chosen, «بدون» included. Only with nothing remembered, the prayers.
            if (previewLayout != null) layout = previewLayout;   // 4.5 «المظهر»'s preview: what is under the focus, never saved
            if (RoomPlan.OLD.equals(layout)) layout = RoomPlan.KEY;   // R-1561: the look that was «tvOS» is the one look (ConfigSnapshot.oneLook)
            if (previewCards != null) panel = previewCards;
            if (previewIslam != null || previewOff != null) frag = HomeCardChoice.tried(frag != null ? frag : sp.getString("frag", null), previewIslam, previewOff);   // after the line was remembered: never saved
            // 4.4 «أجزاء UrTV»: the cards of a part that is off are left out (their choice is kept in the settings for when it is on), and the football
            // home is the usual one while «المباريات والأندية» is off
            String partsFrag = frag != null ? frag : sp.getString("frag", "");
            if (panel != null) panel = HomeCardChoice.withoutParts(panel, partsFrag);
            if ("football".equals(layout) && PartsHome.offIn(partsFrag, "matches")) layout = "classic";
            String keptFrag = sp.getString("frag", null), keptPanel = sp.getString("panel", null);
            if (guests) { keptFrag = GuestsRule.strip(keptFrag); keptPanel = GuestsRule.panels(keptPanel); }
            String[] choice = HomeCardChoice.pick(frag, panel, keptFrag, HomeCardChoice.withoutParts(keptPanel, partsFrag));
            football = HomeCardChoice.football(layout, choice) && footballHost != null;   // 4.3.4: «بدون» turns the football home's widgets off too
            footballShown = football;   // «أرسل تقرير» says which layout the home had
            prayerTimes = football || HomeCardChoice.hasPrayerTimes(choice);
            if (football) { cards = 0; tasks = false; stocks = false; stocksFirst = false; row = false; couch = false; layoutRead = true; tvos = false; String home = HomeCardChoice.footballUrl(choice); return withGlass(sized(ownSport ? home : HomePage.fresh(activity, home)), GlassStyle.BAR); }
            row = "couch".equals(layout);
            couch = row;
            place = couch ? cfg.cardsPlace : CouchPlan.ROW;   // 4.4 «ترتيب الشاشة»
            layoutRead = true;
            tvos = "tvos".equals(layout);
            cards = HomeCardChoice.count(choice);
            tasks = HomeCardChoice.hasTasks(choice);
            stocks = HomeCardChoice.hasStocks(choice);
            stocksFirst = HomeCardChoice.stocksFirst(choice);
            tasksAt = HomeCardChoice.place(choice, "tasks");
            stocksAt = HomeCardChoice.place(choice, "stocks");
            kinds = choice != null ? CardsPlan.list(choice[1]) : java.util.Collections.<String>emptyList();
            if (CouchPlan.NONE.equals(place)) { cards = 0; tasks = stocks = false; return null; }   // «بلا بطاقات»: no page is made; the cards chosen are kept in the settings
            String u = HomePage.fresh(activity, HomeCardChoice.liveUrl(choice));   // the screensaver's newer page when it has one
            if (tvos && u != null && u.contains("#")) return u + heroQuery(activity);
            if (couch && u != null && u.contains("#")) return u + "&row=1" + (CouchPlan.ONE.equals(place) ? "&big=1" : CouchPlan.SIDES.equals(place) ? "&col=1" : "") + couchQuery(activity, lightNow);
            if (u != null && u.contains("#")) u += "&tap=1";   // R-1062: the page rings whichever card has the focus
            return withGlass(row && u != null && u.contains("#") ? u + "&row=1" : u);
        }
    }

    private Read readUrl() { Read r = new Read(); r.url = r.url(); return r; }

    /** on the UI thread */
    private void take(Read r) {
        football = r.football; prayerTimes = r.prayerTimes; row = r.row; couch = r.couch; layoutRead = r.layoutRead; tvos = r.tvos;
        tasks = r.tasks; stocks = r.stocks; stocksFirst = r.stocksFirst; cards = r.cards; tasksAt = r.tasksAt; stocksAt = r.stocksAt;
        place = r.place; kinds = r.kinds;
    }

    /**
     * design/43 «توحيد المظهر»: the cards wear the home's one material (GlassStyle.material, CARDS), the same as the upper buttons and the apps bar, so the stocks, the prayers, the
     * games and the tasks are one family with them in every look. The page reads it as #hpanel= and #hline= (CSS html.hcard) and, with the switch on, its ink (html.hsync).
     */
    /** «كنبة»'s side cards wear the same material as the strip (the supervisor, run 23: they kept the page's own framed look, its diamonds) */
    String glassed(String u) { return withGlass(u); }

    private String withGlass(String u) { return withGlass(u, GlassStyle.CARDS); }

    /** {@code surface}: «الملعب» writes on its own glass and reads none of this (SportGlass): the bar's, so that another level of the cards' glass does not load its page again */
    private String withGlass(String u, int surface) {
        if (u == null || !u.contains("#") || DebugFlags.on(activity, "nocardglass")) return u;   // (a tester's switch: the cards keep their own look)
        return material(u, surface) + frostQuery(activity);   // LAYOUT.md: and frosted, sized in 1080p px
    }

    /** 4.4 «كنبة» (LAYOUT.md §10): the page writes the words only (html.couch), in the look's ink; the glass under them is the home's own (CouchHome) */
    static String couchQuery(Activity a, boolean light) {
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        light = GlassStyle.cardsLight(light);   // R-1420: white words on the person's own glass
        return "&couch=1&u=" + String.format(java.util.Locale.US, "%.4f", dm.heightPixels / 1080f / dm.density) + "&hink=" + GlassStyle.rgba(CouchPlan.ink(light)) + "&hsub=" + GlassStyle.rgba(CouchPlan.soft(light));
    }

    /** 4.4 «tvOS» (LAYOUT.md §11): one card at a time, its words alone on the photo; with Android's animations off a card comes with no fade */
    static String heroQuery(Activity a) {
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        boolean moves = android.provider.Settings.Global.getFloat(a.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        return "&hero=1&u=" + String.format(java.util.Locale.US, "%.4f", dm.heightPixels / 1080f / dm.density) + (moves ? "" : "&still=1");
    }

    private String material(String u, int surface) {
        return u + glassQuery(GlassStyle.material(lookNow, lightNow, surface)) + (surface == GlassStyle.CARDS && GlassStyle.cardGlass() >= 0 ? "&lg=1" : "");
    }

    /**
     * docs/design/LAYOUT.md: the cards as frosted glass (CardFrost draws the glass behind them, the page only their words), sized in 1080p px: #u= is one 1080p
     * pixel in the page's px. The tester's switch «nocardglass» (dock.sh debug) keeps the page's own boxes, as before (withGlass).
     */
    static String frostQuery(Activity a) {
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        return "&frost=1&u=" + String.format(java.util.Locale.US, "%.4f", dm.heightPixels / 1080f / dm.density);
    }

    /**
     * the cards' material as the page reads it: its fill and line always; with «توحيد المظهر» on its ink too (#hink=, #hsub=, #hacc=: the look's text, second text and accent, so on
     * a light look the cards are the white bar with dark words). Off, the cards keep the page's own words.
     */
    static String glassQuery(GlassStyle.Material m) {
        String q = "&hpanel=" + GlassStyle.rgba(m.fill) + "&hline=" + GlassStyle.rgba(m.line);
        return m.ownInk ? q + "&hink=" + GlassStyle.rgba(m.text) + "&hsub=" + GlassStyle.rgba(m.sub) + "&hacc=" + GlassStyle.rgba(m.accent) : q;
    }

    /** 4.4 the followed clubs' coming games: the app asks the page for them (spKickList, a JSON string) after it loads and every 15 minutes while the home is in
     *  front; the page is given no JavaScript interface. KickoffScheduler keeps them and sets the alarm. */
    static final long KICK_PULL_MS = 15 * 60 * 1000;
    private final Runnable kickPull = new Runnable() { @Override public void run() {
        if (web == null) return;
        web.evaluateJavascript("typeof spKickList==='function'?spKickList():''", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) {
                try {
                    Object o = v == null ? null : new org.json.JSONTokener(v).nextValue();
                    if (o instanceof String && ((String) o).startsWith("[") && ((String) o).length() < 20_000)
                        sa.urtv.home.sports.KickoffScheduler.handOver(activity.getApplicationContext(), (String) o);
                } catch (org.json.JSONException ignored) { }
            }
        });
        idle.removeCallbacks(this);
        if (resumed) idle.postDelayed(this, KICK_PULL_MS);
    } };

    /** R-1072: one question to the page for «مركز التحكم» (ControlMatch.ASK), answered on the main thread; null while there is no page */
    void ask(String js, ValueCallback<String> to) { if (web == null) to.onReceiveValue(null); else web.evaluateJavascript(js, to); }

    /** what the home's pages read from file:// and the fonts' address, answered here (S1: the page reads its own file and the assets only; the fonts from
     *  the APK); null for anything else. HomeCard's page and «كنبة»'s side cards (SideCards) both ask it, {@code page} being the page now loaded. */
    static WebResourceResponse served(Activity a, WebResourceRequest r, String page) {
        String s = r.getUrl().toString();
        if ("file".equals(r.getUrl().getScheme()) && !FileGate.allowed(r.getUrl().getPath(), page == null ? null : Uri.parse(page).getPath())) {   // S1: the page reads its own file and the assets, nothing of the app's folders
            return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", Collections.<String, String>emptyMap(), new java.io.ByteArrayInputStream(new byte[0]));
        }
        if (s.startsWith(FONTS)) {
            String name = s.substring(FONTS.length());
            if (name.matches("[A-Za-z0-9_-]+\\.woff2")) {
                try {
                    return new WebResourceResponse("font/woff2", null, 200, "OK",
                        Collections.singletonMap("Access-Control-Allow-Origin", "*"),
                        a.getAssets().open("fonts/" + name));
                } catch (java.io.IOException ignored) { }
            }
        }
        return null;
    }

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private boolean create(String u) {
        WebView made = WebViews.make(activity);
        if (made == null) return false;
        web = made;
        builtAt = android.os.SystemClock.elapsedRealtime();
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setFocusable(false);
        web.setFocusableInTouchMode(false);
        web.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setWebViewClient(new WebViewClient() {
            /** The renderer died or was killed for memory: the dead view is thrown away (never reloaded) and, if the home screen is in front, made again at most twice in ten minutes. */
            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                if (v != web) { v.destroy(); return true; }
                guard.gone(android.os.SystemClock.elapsedRealtime());
                destroy();
                if (resumed) refresh();
                return true;
            }

            /** 4.5: the new page's first frame is on the screen: the card shows from it (applyUrl hid it while it loaded) */
            @Override
            public void onPageCommitVisible(WebView v, String u) { if (v.getAlpha() < 1f) v.setAlpha(1f); }

            // the page asks GitHub for its fonts; answer from the APK
            @Override
            public void onPageFinished(WebView v, String u) {
                loading = false;
                idle.removeCallbacks(kickPull);
                v.postDelayed(() -> { if (v == web) standsAgain(); }, 1500);
                idle.postDelayed(kickPull, 20_000);   // 4.4 the page has read its games by then
                if (footballFocus != null) {   // the widgets are laid out once the page is: where they start, the look, the targets
                    footballFocus.fit();
                    for (long ms : new long[] {1500, 4000, 9000, 20_000}) v.postDelayed(() -> { if (footballFocus != null && v == web) { footballFocus.fit(); if (ms == 20_000) v.postDelayed(() -> { if (footballFocus != null && v == web && resumed) footballFocus.late(); }, 1000); } }, ms);   // the games and the table come after it: the cards with them
                    return;
                }
                if (hero != null) { if (stocks) MarketFile.warm(activity); young = 0; askYoung(); return; }
                if (couch && turn > 0) v.evaluateJavascript("typeof couchTurn==='function'&&couchTurn(" + turn + ")", null);   // the turn moved while the page was coming
                sayFocus();
                if (stocks) MarketFile.warm(activity);   // R-1163
                v.postDelayed(HomeCard.this::placeSpots, 300);
                v.postDelayed(HomeCard.this::placeSpots, 2500);
                if (target == null && market == null) return;
                // the page has laid its cards out; they may still be filling (fonts, the first rows): ask again a little later
                v.postDelayed(HomeCard.this::placeTarget, 300);
                v.postDelayed(HomeCard.this::placeTarget, 2500);
                v.postDelayed(HomeCard.this::placeMarket, 300);
                v.postDelayed(HomeCard.this::placeMarket, 2500);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String s = r.getUrl().toString();
                WebResourceResponse fixed = served(activity, r, url);   // the file gate and the fonts (the side cards' page too)
                if (fixed != null) return fixed;
                if (s.startsWith(OWN_BASE)) return ownPhoto(s.substring(OWN_BASE.length()));
                NetLog.count(s);   // G3: what the card's page asks the network (the request log)
                return super.shouldInterceptRequest(v, r);
            }
        });
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        // same as the screensaver: the page calls its data APIs directly from file://
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);   // G3: the HTTP cache (the page revalidates its data: fetchT, cache:'no-cache')
        // The page sizes its text to the screen; the TV's font size setting (Android scales WebView text by it) made
        // it larger than its boxes, so the left column spilled off screen and moved as the clock and the matches changed.
        s.setTextZoom(100);
        if (football) {   // the screen's width, from its top to the open row's end (FootballFocus.HEIGHT_1080 at 1080p)
            android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            params.gravity = android.view.Gravity.TOP | Dir.start();   // the screen's whole width: either side is the same
            params.leftMargin = params.topMargin = params.rightMargin = 0;
            params.width = dm.widthPixels;
            params.height = Math.round(FootballFocus.HEIGHT_1080 * dm.heightPixels / 1080f);
        } else place(sizer.box(cards, row));
        parent.addView(web, params);
        if (!football && u.contains("frost=1")) { frost = CardFrost.behind(web); frost.id = row ? "row" : "cards"; frost.watch(web); }   // LAYOUT.md: the glass behind the cards
        if (!football && !tvos) {   // R-1383: over the glass, under the page's words
            block = new View(activity);
            block.setFocusable(false);
            block.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            block.setVisibility(View.GONE);
            parent.addView(block, parent.indexOfChild(web), new FrameLayout.LayoutParams(params));
        }
        if (football) footballFocus = new FootballFocus(activity, parent, web, params, sportAgain, footballHost);
        sportAgain = null;
        if (tvos && around != null) {
            hero = new TvosCards(activity, parent, web, params.leftMargin, params.topMargin, around, new TvosCards.Home() {
                @Override public void focus(View t, boolean has) { live.focus(t, has); }
                @Override public void open(String kind) { if ("stocks".equals(kind)) live.markets(); else if ("khatma".equals(kind)) live.khatma(); else if ("tasks".equals(kind)) live.open(); else live.card(kind); }
                @Override public void changed() { live.changed(); }
                @Override public void lost() { live.lost(); }
                @Override public void hold(View t, String card) { live.hold(t, card); }
            });
            hero.front(resumed);
        }
        if (tasks && !tvos) addTarget();
        if (stocks && !tvos) addMarket();
        if (!tvos) addSpots();   // R-1062: every card is a button in «كلاسيكي» too
        if (!tvos && again >= 0 && !targets().isEmpty()) { java.util.List<View> l = targets(); l.get(Math.min(again, l.size() - 1)).requestFocus(); }
        again = -1;
        turn = 0;
        shownTargets();
        startTurns();
        url = u;
        loading = true;   // HomeSnapshot's picture stays until the page has painted (onPageFinished)
        web.loadUrl(ScreenFit.page(web, u));
        return true;
    }

    /** the cards' own place beside the clock, or (row) the strip above the tray: the screen's width less its margins, its distance from the bottom b[2] */
    private void place(int[] b) {
        if (tvos) {   // «tvOS»: at the start side, always the same place
            android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int h = dm.heightPixels, w = CouchPlan.px(TvosPlan.CARD_W, h);
            params.gravity = android.view.Gravity.TOP | (Dir.rtl() ? Dir.end() : Dir.start());   // the screen's left either way
            params.leftMargin = Dir.rtl() ? dm.widthPixels - CouchPlan.px(TvosPlan.SIDE, h) - w : CouchPlan.px(TvosPlan.SIDE, h);
            params.topMargin = CouchPlan.px(TvosPlan.CARD_TOP, h);
            params.rightMargin = params.bottomMargin = 0;
            params.width = w;
            params.height = CouchPlan.px(TvosPlan.CARD_H, h);
            return;
        }
        if (row && b.length > 3) {   // on the home's grid (HomeGrid): from its left edge, whichever way the words run
            params.gravity = android.view.Gravity.BOTTOM | (Dir.rtl() ? Dir.end() : Dir.start());   // the screen's left either way (the grid is the screen's)
            params.rightMargin = params.topMargin = 0;
            params.leftMargin = b[3];
            params.bottomMargin = b[2];
        } else if (row) {
            params.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL;
            params.leftMargin = params.rightMargin = params.topMargin = 0;
            params.bottomMargin = b[2];
        } else {
            params.gravity = gravity0; params.leftMargin = left0; params.topMargin = top0; params.rightMargin = right0;
            params.bottomMargin = 0;
        }
        params.width = b[0];
        params.height = b[1];
    }

    /** The transparent button over the «المهام» card: it takes the focus like a pill, and OK opens the list. */
    private void addTarget() {
        target = new View(activity);
        target.setId(View.generateViewId());
        target.setFocusable(true);
        target.setContentDescription(S.t("المهام"));
        target.setOnFocusChangeListener((v, has) -> {
            focused(has, "tasks");
            if (has) placeTarget();   // exactly over the card while it is the one in front
            live.focus(v, has);
        });
        target.setOnClickListener(v -> live.open());
        targetParams = new FrameLayout.LayoutParams(params);
        parent.addView(target, targetParams);
    }

    /** The transparent button over the stocks card: it takes the focus like a pill, and OK opens «الأسواق». */
    private void addMarket() {
        market = new View(activity);
        market.setId(View.generateViewId());
        market.setFocusable(true);
        market.setContentDescription(S.t("الأسواق"));
        market.setOnFocusChangeListener((v, has) -> {
            focused(has, "stocks");
            if (has) placeMarket();
            live.focus(v, has);
        });
        market.setOnClickListener(v -> live.markets());
        marketParams = new FrameLayout.LayoutParams(params);
        parent.addView(market, marketParams);
    }

    private void placeMarket() {
        if (web == null || market == null) return;
        place(market, marketParams, "liveRect('stocks')");
    }

    /** Puts the target over the card, where the page says it is; until it has said, it covers the whole box. */
    private void placeTarget() {
        if (web == null || target == null) return;
        place(target, targetParams, "liveRect()");
    }

    private void place(final View target, final FrameLayout.LayoutParams targetParams, String ask) {
        web.evaluateJavascript("typeof liveRect==='function'?" + ask + ":''", new ValueCallback<String>() {
            @Override public void onReceiveValue(String value) {
                if (target.getParent() == null) return;
                String[] r = value == null ? new String[0] : value.replace("\"", "").split(",");
                if (r.length != 4) return;
                try {
                    for (String n : r) {   // S11: «NaN», «Infinity» or an absurd size from the page is no place
                        float f = Float.parseFloat(n);
                        if (Float.isNaN(f) || Float.isInfinite(f) || Math.abs(f) > 20000f) return;
                    }
                    float d = activity.getResources().getDisplayMetrics().density;   // the page's px are dp
                    if (Dir.rtl() || couch) targetParams.leftMargin = params.leftMargin + Math.round(Float.parseFloat(r[0]) * d);
                    else targetParams.rightMargin = params.rightMargin + params.width   // English: the card hangs from the right (Dir.end())
                            - Math.round(Float.parseFloat(r[0]) * d) - Math.max(1, Math.round(Float.parseFloat(r[2]) * d));
                    targetParams.width = Math.max(1, Math.round(Float.parseFloat(r[2]) * d));
                    targetParams.height = Math.max(1, Math.round(Float.parseFloat(r[3]) * d));
                    int top = Math.round(Float.parseFloat(r[1]) * d);
                    // «كنبة» hangs from the screen's bottom, where a top margin says nothing: «بطاقات على الجنب» had all its targets over the lowest card
                    if ((params.gravity & android.view.Gravity.VERTICAL_GRAVITY_MASK) == android.view.Gravity.BOTTOM)
                        targetParams.bottomMargin = CouchPlan.under(params.bottomMargin, params.height, top, targetParams.height);
                    else targetParams.topMargin = params.topMargin + top;
                    target.setLayoutParams(targetParams);
                    target.setTag(PLACED);
                    if (target.hasFocus()) lay();
                } catch (NumberFormatException ignored) { }
            }
        });
    }
}
