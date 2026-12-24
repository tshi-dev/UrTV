package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.5 «ختمة البيت» as a page: the thirty parts, who has each one, and the names of the family. One press takes a part for the chosen name, one more says it is read, and the same
 * press takes that back; «تراجع» undoes the last one whatever it was. The settings app keeps it all (KhatmaCall); a phone may change it while this page is open, so every press says
 * what the person saw and the page follows what comes back. Opened by the home's card, a row of the settings (a signature permission) and, once, by the home when the thirtieth part
 * was read from a phone. Nobody is late here and nobody is compared: no counts beside the names, no days gone by.
 */
public class KhatmaActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, TOP = 206, CHIP_H = 68, GRID = 300, TILE_W = 160, TILE_H = 158, TILE_LARGE = 146, GAP = 14, COLS = 10, WIDE = 1920 - 2 * EDGE, FOOT_H = 176, WORDS_W = 400, BUTTON_H = 92;
    /** «نهاية الشهر», «نهاية رمضان» as they go through the arrows */
    private static final String MONTH = "month", RAMADAN = "ramadan";
    private static final char EMPTY = 'e', GRID_MODE = 'g', WHOLE = 'w', MISSING = 'm';
    /** the name the last press was for, while this process lives: the TV is everybody's, so it is a convenience and nothing kept */
    private static int chosen;

    private KhatmaRule.State state;
    private String past = "", monthGoal = "", ramadanGoal = "";
    private String[] known = new String[0];
    /** the surah each part begins in, by its name; [0] is empty */
    private final String[] surahs = new String[KhatmaRule.PARTS + 1];
    private boolean listening;

    private TextView sub;
    /** what is under the title, for the mode shown */
    private FrameLayout body;
    private char mode;
    /** the parts of a khatma that is done, looked at from its page */
    private boolean parts;
    private long shownAt;

    private final Tile[] tiles = new Tile[KhatmaRule.PARTS + 1];
    private LinearLayout chips;
    private Ring ring;
    private TextView left, until;
    private Row undo, listen, more;
    /** the part the focus was on last: what «تراجع» and «اسمعوا» are beside */
    private int at;

    /** the last press of this visit, turned round */
    private String[] back;
    private int waiting;
    /** the ended khatma and the name taken out that one press still brings back */
    private KhatmaRule.Gone gone = new KhatmaRule.Gone();

    private final BroadcastReceiver changed = new BroadcastReceiver() {   // a phone changed it (KhatmaCall says so to the home and to this page)
        @Override public void onReceive(Context c, Intent i) { if (waiting == 0) send(null); }
    };

    @Override boolean onPhoto() { return true; }   // 4.5: the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sub = head(S.t("ختمة البيت"), "");
        sub.setMaxLines(1);
        sub.getLayoutParams().width = px(1920 - 2 * TITLE_EDGE);   // its words change with the focus
        sub.setEllipsize(TextUtils.TruncateAt.END);
        body = new FrameLayout(this);
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));
        if (b != null) { at = Math.max(0, Math.min(KhatmaRule.PARTS, b.getInt("at"))); parts = b.getBoolean("parts"); }
        final Context app = getApplicationContext();
        final boolean listens = getResources().getBoolean(R.bool.show_listening);
        io.execute(() -> {
            final String month = KhatmaCall.goal(app, MONTH), ramadan = KhatmaCall.goal(app, RAMADAN);
            final String[] names = new String[KhatmaRule.PARTS + 1];
            for (int i = 1; i < names.length; i++) names[i] = sa.urtv.home.tilawah.SurahActivity.surah(S.wrap(app), KhatmaRule.surah(i));
            final boolean on = listens && !PartsHome.off(app, "tilawah");
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                monthGoal = month;
                ramadanGoal = ramadan;
                System.arraycopy(names, 0, surahs, 0, names.length);
                listening = on;
                draw();
            });
        });
        InternalReceivers.register(this, changed, new IntentFilter(HomeCard.CHANGED));
    }

    @Override protected void onResume() { super.onResume(); send(null); }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("at", at);
        b.putBoolean("parts", parts);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(changed);
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (mode == GRID_MODE && parts && state.whole()) { parts = false; draw(); return; }
        super.onBackPressed();
    }

    // ---------------------------------------------------------------- the questions to the settings app

    /** {@code how} null: what there is now */
    private void send(final String how, final String... words) {
        if (io.isShutdown()) return;
        final Context app = getApplicationContext();
        waiting++;
        io.execute(() -> {
            final KhatmaCall.Got g = KhatmaCall.ask(app, how, words);
            runOnUiThread(() -> { waiting--; if (!isDestroyed()) answered(how, g, words); });
        });
    }

    private void answered(String how, KhatmaCall.Got g, String[] words) {
        if (g == null) {
            if (state == null) { show(MISSING); return; }
            if (how != null) { toast(S.t("ما انحفظ، جرّبوا مرة ثانية")); if (waiting == 0) send(null); }
            return;
        }
        if (how != null && !g.ok()) { back = null; toast(sorry(g, words)); }
        if (KhatmaRule.OK.equals(g.word) && "name".equals(how)) chosen = g.who;
        if (KhatmaRule.OK.equals(g.word) && "share".equals(how)) shared(g.state);
        if (KhatmaRule.OK.equals(g.word) && "drop".equals(how)) back = new String[] {"undrop", "who", value(words, "who")};
        if (waiting > 0) return;   // more of ours is on its way: the last answer has it all
        state = g.state;
        gone = g.gone;
        past = g.past;
        if (how == null) known = g.known;
        draw();
    }

    /** a press that came second, or that meant a khatma which is not there now: said kindly, and the fresh list is what is drawn */
    private String sorry(KhatmaCall.Got g, String[] words) {
        switch (g.word) {
            case KhatmaRule.LATE: {
                int n = Integer.parseInt(value(words, "part"));
                KhatmaRule.State s = g.state;
                if (s.how[n - 1] == KhatmaRule.FREE) return S.t("الجزء %s رجع فاضي قبل شوي", KhatmaCall.digits(n));
                if (s.how[n - 1] == KhatmaRule.DONE || s.who[n - 1] == 0) return S.t("الجزء %s خلص قبل شوي", KhatmaCall.digits(n));
                return S.t("الجزء %1$s صار مع %2$s قبل شوي", KhatmaCall.digits(n), KhatmaCall.name(s, s.who[n - 1]));
            }
            case KhatmaRule.OLD: return S.t("الختمة تغيّرت من جوال ثاني، وهذا الجديد");
            case KhatmaRule.FULL: return S.t("%s كحد أقصى", KhatmaCall.digits(KhatmaRule.PEOPLE));
            case KhatmaRule.UNNAMED: return S.t("اكتبوا الاسم أول");
            case KhatmaRule.NOBODY: return S.t("هذا الاسم انشال قبل شوي");
            default: return S.t("ما انحفظ، جرّبوا مرة ثانية");
        }
    }

    private static String value(String[] words, String key) {
        for (int i = 0; i + 1 < words.length; i += 2) if (words[i].equals(key)) return words[i + 1];
        return "1";
    }

    /** the press is seen at once; what the settings app answers is what stays */
    private void change(String how, String... words) {
        Map<String, String> q = new HashMap<>();
        for (int i = 0; i + 1 < words.length; i += 2) q.put(words[i], words[i + 1]);
        KhatmaRule.Out o = KhatmaRule.change(state.text(), past, how, q, "-", "");
        send(how, words);
        if (o.changed() && !o.state.whole()) { state = o.state; draw(); }   // the last part: the page of the end comes with its day
    }

    private void part(int n, String to) {
        String was = state.part(n);
        if (was.equals(to)) return;
        back = new String[] {"part", "id", state.id, "part", String.valueOf(n), "was", to, "to", was};
        change("part", "id", state.id, "part", String.valueOf(n), "was", was, "to", to);
    }

    private void shared(KhatmaRule.State s) { back = new String[] {"unshare", "id", s.id, "share", String.valueOf(s.share)}; }

    private void undo() {
        if (back == null) return;
        String[] b = back;
        back = null;
        if (b[0].equals("part")) at = Integer.parseInt(b[4]);
        change(b[0], java.util.Arrays.copyOfRange(b, 1, b.length));
        if (tiles[at] != null) tiles[at].requestFocus();
    }

    /** one press on a part: to the chosen name, then read, then back to who had it. With no names: read, and not read. */
    private void press(int n) {
        String now = state.part(n);
        int who = now.length() > 1 ? Integer.parseInt(now.substring(1)) : 0;
        if (now.equals("f")) part(n, state.people.isEmpty() ? "d0" : "t" + me());
        else if (now.charAt(0) == KhatmaRule.TAKEN) part(n, "d" + who);
        else part(n, who > 0 ? "t" + who : "f");
    }

    private int me() {
        if (state.person(chosen) == null) chosen = state.people.isEmpty() ? 0 : state.people.get(0).id;
        return chosen;
    }

    // ---------------------------------------------------------------- the four faces of the page

    private void draw() {
        if (state == null) return;
        if (state.whole() && !parts) { show(WHOLE); return; }
        if (!state.whole()) parts = false;
        show(state.active() ? GRID_MODE : EMPTY);
        chips();
        if (mode == EMPTY) return;
        for (int i = 1; i <= KhatmaRule.PARTS; i++) tiles[i].say();
        ring.set(state.done());
        left.setText(state.whole() ? S.t("تمّت ختمة البيت") : KhatmaCall.left(KhatmaRule.PARTS - state.done()));
        until.setText(KhatmaCall.until(this, state));
        until.setVisibility(until.length() == 0 ? View.GONE : View.VISIBLE);
        boolean some = undo.isFocused() && back == null;
        undo.setVisibility(back == null ? View.GONE : View.VISIBLE);
        listen.setVisibility(listening ? View.VISIBLE : View.GONE);
        beside();
        if (some) tiles[at].requestFocus();
        hint(getCurrentFocus());
    }

    private boolean shares() { return !state.people.isEmpty() && state.count(KhatmaRule.FREE) > 0; }

    /** the box under the parts follows the part the focus was on last, and ▲ from it goes back to that part */
    private void beside() {
        if (listen == null) return;
        listen.bare(S.t("اسمعوا الجزء %s", KhatmaCall.digits(at)));
        Row start = null, end = null;
        for (Row r : new Row[] {listen, undo, more}) {
            if (tiles[at] != null) r.setNextFocusUpId(tiles[at].getId());
            r.setNextFocusLeftId(View.NO_ID);
            r.setNextFocusRightId(View.NO_ID);
            if (r.getVisibility() != View.VISIBLE) continue;
            if (start == null) start = r;
            end = r;
        }
        if (Dir.rtl()) { start.setNextFocusRightId(start.getId()); end.setNextFocusLeftId(end.getId()); }   // ◀ ▶ stay in the box
        else { start.setNextFocusLeftId(start.getId()); end.setNextFocusRightId(end.getId()); }
    }

    private void show(char next) {
        if (mode == next) return;
        mode = next;
        shownAt = SystemClock.uptimeMillis();
        body.removeAllViews();
        ((View) sub.getParent()).setVisibility(next == WHOLE ? View.INVISIBLE : View.VISIBLE);   // that page says it itself, in its middle
        chips = null;
        java.util.Arrays.fill(tiles, null);
        listen = undo = more = null;
        sub.setText("");
        ground.words(next == WHOLE ? 1f : titled());   // the page of the end has its words on the photo itself
        if (next == GRID_MODE) grid();
        else if (next == EMPTY) empty();
        else if (next == WHOLE) whole();
        else {
            sub.setText(S.t("ختمة البيت تحتاج تطبيق شاشة التوقف بآخر نسخة"));
            Row r = button(S.t("رجوع"), () -> finish());
            body.addView(r, at(420, 84, Dir.start(), EDGE, TOP + 30 + lower()));
            first(r);
        }
    }

    /** where this face starts; a TV that is not on its remote yet (touch mode) comes to it with the first arrow */
    private void first(View v) { v.setFocusedByDefault(true); v.requestFocus(); }

    /** no khatma: one big press, the names, and beside them how it goes */
    private void empty() {
        sub.setText(S.t("ثلاثين جزء، وكل واحد من أهل البيت ياخذ له جزء"));
        final int top = 220 + lower();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        col.setPadding(px(24), px(4), px(24), px(24));
        col.setClipToPadding(false);
        Row go = new Row(42, 156);
        go.bare(S.t("ابدأوا ختمة"));
        go.setOnClickListener(v -> { back = null; at = 0; send("start"); });
        col.addView(go, row(156, 24));
        final String ended = gone.khatma(state);
        if (!ended.isEmpty()) col.addView(button(S.t("رجّعوا الختمة اللي أنهيتوها"), () -> { if (waiting == 0) send("unstop", "id", ended); }), row(92, 24));
        LinearLayout who = new LinearLayout(this);
        who.setOrientation(LinearLayout.VERTICAL);
        who.setLayoutDirection(Dir.layout());
        who.setPadding(px(6), px(22), px(6), px(20));
        who.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        LinearLayout.LayoutParams wp = under(12);
        wp.setMarginStart(px(20));
        wp.setMarginEnd(px(20));
        who.addView(small(S.t("مين معكم؟ تقدرون تضيفونهم بعدين")), wp);
        who.addView(strip(), new LinearLayout.LayoutParams(-1, -2));
        col.addView(who, under(24));
        col.addView(button(S.t("ابدأوها من الجوال"), this::phone), row(92, 24));
        String earlier = KhatmaCall.earlier(this, past);
        if (!earlier.isEmpty()) col.addView(plate(small(earlier)), new LinearLayout.LayoutParams(-2, -2));
        body.addView(col, at(860 + 48, -2, Dir.start(), EDGE - 24, top - 4));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(px(40), px(36), px(40), px(36));
        box.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(px(330), px(330));
        rp.bottomMargin = px(34);
        box.addView(new Ring(false), rp);
        String[] lines = {S.t("اضغطوا على الجزء ويصير لكم"), S.t("وإذا خلص، ضغطة ثانية"), S.t("والباقي يبان على الشاشة للكل")};
        for (int i = 0; i < lines.length; i++) {
            TextView t = text(lines[i], 32, i == 0 ? medium : regular, i == 0 ? look.text : look.sub);
            t.setGravity(Gravity.CENTER);
            box.addView(t, under(i == lines.length - 1 ? 0 : 14));
        }
        box.setMinimumHeight(px(660));
        body.addView(box, at(820, -2, Dir.end(), EDGE, top));
        first(go);
    }

    /** where the focus starts: the next part of the chosen name, else the first nobody has */
    private int next() {
        for (int i = 1; i <= KhatmaRule.PARTS; i++) if (state.how[i - 1] == KhatmaRule.TAKEN && state.who[i - 1] == me()) return i;
        for (int i = 1; i <= KhatmaRule.PARTS; i++) if (state.how[i - 1] == KhatmaRule.FREE) return i;
        return 1;
    }

    /** ten parts in a row, three rows over the whole width, and one wide box under them: how much is left, and two or three buttons */
    private void grid() {
        final int low = lower(), tall = big > 1.05f ? TILE_LARGE : TILE_H;
        if (at == 0) at = next();
        body.addView(small(S.t("اضغط مطوّلاً على أي جزء وتطلع خياراته")), at(-2, -2, Dir.end(), TITLE_EDGE, 80));
        HorizontalScrollView s = strip();
        body.addView(s, at(WIDE + 40, -2, Dir.start(), EDGE - 20, TOP + low - 6));
        for (int i = 1; i <= KhatmaRule.PARTS; i++) {
            tiles[i] = new Tile(i);
            body.addView(tiles[i], at(TILE_W, tall, Dir.start(), EDGE + Math.round((i - 1) % COLS * (WIDE + GAP) / (float) COLS), GRID + low + (i - 1) / COLS * (tall + GAP)));
        }

        LinearLayout box = new LinearLayout(this);
        box.setLayoutDirection(Dir.layout());
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(px(30), 0, px(30), 0);
        box.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        box.setClipToPadding(false);
        ring = new Ring(true);
        box.addView(ring, new LinearLayout.LayoutParams(px(136), px(136)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        left = text("", 38, medium, look.text);
        until = text("", 26, regular, look.sub);
        words.addView(left);
        words.addView(until);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(px(WORDS_W), -2);
        wp.setMarginStart(px(26));
        box.addView(words, wp);
        listen = side("", this::listen);
        undo = side(S.t("تراجع"), this::undo);
        more = side(S.t("خيارات الختمة"), this::more);
        for (Row r : new Row[] {listen, undo, more}) {   // two or three of them share the room: wide, whichever are there
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, px(BUTTON_H), 1f);
            p.setMarginStart(px(18));
            box.addView(r, p);
        }
        body.addView(box, at(WIDE, FOOT_H, Dir.start(), EDGE, GRID + low + 3 * tall + 2 * GAP + 22));
        first(tiles[at]);
    }

    /** the thirtieth part: a calm page, its day, and one press for a new one */
    private void whole() {
        if (!state.seen) send("seen", "id", state.id);
        int y = 130;
        Ring r = new Ring(false);
        r.set(KhatmaRule.PARTS);
        body.addView(r, middle(330, 330, y));
        TextView t = text(S.t("تمّت ختمة البيت"), 62, medium, look.text), d = text(date(state.on), 32, regular, look.sub), e = text(KhatmaCall.earlier(this, past), 26, regular, look.sub);
        for (TextView v : new TextView[] {t, d, e}) v.setGravity(Gravity.CENTER);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(t, under(8));
        if (d.length() > 0) words.addView(d, under(14));
        if (e.length() > 0) words.addView(e, under(0));
        body.addView(words, middle(1500, -2, y + 360));
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(Dir.layout());
        row.setGravity(Gravity.CENTER);
        row.setClipChildren(false);
        Row see = button(S.t("شوفوا الأجزاء"), () -> { parts = true; draw(); });
        Row[] all = {button(S.t("ابدأوا ختمة جديدة"), () -> { back = null; at = 0; send("start"); }), see, button(S.t("رجوع"), () -> finish())};
        for (int i = 0; i < all.length; i++) {
            all[i].label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(i == 0 ? 480 : 330), px(88));
            if (i > 0) p.setMarginStart(px(22));
            row.addView(all[i], p);
        }
        body.addView(row, middle(-1, 120, 830 + (big > 1.05f ? 40 : 0)));
        first(see);   // a press too many after the last part shows the parts, and nothing is lost
    }

    // ---------------------------------------------------------------- the names

    private HorizontalScrollView strip() {
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.setHorizontalFadingEdgeEnabled(true);
        s.setFadingEdgeLength(px(60));
        s.setFocusable(false);
        s.setLayoutDirection(Dir.layout());
        chips = new LinearLayout(this);
        chips.setLayoutDirection(Dir.layout());
        chips.setPadding(px(20), px(6), px(20), px(6));
        s.addView(chips, new FrameLayout.LayoutParams(-2, -2));
        return s;
    }

    private String chipsAre = "";

    /** the names as they are now; the focus stays on the one it was on */
    private void chips() {
        StringBuilder key = new StringBuilder().append(mode).append(me());
        for (KhatmaRule.Person p : state.people) key.append('|').append(p.id).append(p.name);
        if (mode == EMPTY) for (String k : known) key.append("|+").append(k);
        final KhatmaRule.Person out = state.people.size() < KhatmaRule.PEOPLE && !(mode == GRID_MODE && back != null && back[0].equals("undrop")) ? gone.name(state) : null;   // «تراجع» is there for it
        if (out != null) key.append("|-").append(out.name);
        if (chips.getChildCount() > 0 && chipsAre.contentEquals(key)) return;
        chipsAre = key.toString();
        View was = chips.getFocusedChild();
        String tag = was == null ? null : String.valueOf(was.getTag());
        int place = was == null ? -1 : chips.indexOfChild(was);
        chips.removeAllViews();
        for (final KhatmaRule.Person p : state.people) {
            final boolean mine = mode == GRID_MODE && p.id == me();
            chip(KhatmaCall.name(state, p.id), "p" + p.id, mine, () -> { if (mode == GRID_MODE && p.id != me()) { chosen = p.id; chips(); hint(getCurrentFocus()); } else askEdit(p); });
        }
        if (mode == EMPTY) for (final String k : known) if (state.people.size() < KhatmaRule.PEOPLE && !there(k)) chip("+ " + k, "k" + k, false, () -> { if (waiting == 0) send("name", "name", k); });   // a quick double press is one name
        if (out != null) chip(S.t("رجّعوا %s", out.name), "back", false, () -> { if (waiting == 0) send("undrop", "who", String.valueOf(out.id)); });
        if (state.people.size() < KhatmaRule.PEOPLE) chip(S.t("+ اسم"), "+", false, this::askName);
        if (tag == null) return;
        View to = chips.findViewWithTag(tag);
        if (to == null) to = chips.getChildAt(Math.max(0, Math.min(place, chips.getChildCount() - 1)));
        if (to != null) to.requestFocus();
    }

    private boolean there(String name) { for (KhatmaRule.Person p : state.people) if (p.name.equalsIgnoreCase(name)) return true; return false; }

    private void chip(final String words, String tag, final boolean mine, Runnable go) {
        final TextView t = text(mine ? "✓  " + words : words, 28, mine ? medium : regular, look.text);
        t.setTag(tag);
        t.setId(View.generateViewId());
        t.setSingleLine(true);
        t.setMaxWidth(px(620));
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(28), 0, px(28), 0);
        t.setFocusable(true);
        t.setClickable(true);
        t.setSelected(mine);
        t.setContentDescription(mine ? words + S.sep() + S.t("مختار") : words);
        Runnable paint = () -> {
            boolean has = t.isFocused();
            t.setBackground(GlassPaint.fill(this, has ? look.focus : mine ? PageVeil.gilt(look) : mode == EMPTY ? PageVeil.raised(look) : rest(), 11, mine && !has ? gold() : 0));
            t.setTextColor(has ? look.onFocus : look.text);
            t.setElevation(has ? px(12) : 0);
        };
        t.setOnFocusChangeListener((v, has) -> { paint.run(); if (has) hint(v); });
        t.setOnClickListener(v -> go.run());
        paint.run();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, Math.round(px(CHIP_H) * Math.min(big, 1.15f)));
        p.setMarginEnd(px(12));
        chips.addView(t, p);
    }

    private void askName() {
        Ask q = new Ask(this, R.drawable.ic_khatma, S.t("اسم جديد"), S.t("اكتبوه مثل ما تنادونه في البيت"));
        final EditText f = q.field("", S.t("الاسم"));
        f.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(KhatmaRule.NAME)});
        q.answer(S.t("أضيفوه"), () -> {
            if (KhatmaRule.clean(f.getText().toString()).isEmpty()) { toast(S.t("اكتبوا الاسم أول")); return false; }
            send("name", "name", f.getText().toString());
            return true;
        }).answer(S.t("إلغاء"), null).show();
    }

    private void askEdit(final KhatmaRule.Person p) {
        final String who = String.valueOf(p.id);
        Ask q = new Ask(this, R.drawable.ic_khatma, KhatmaCall.name(state, p.id), S.t("إذا انشال الاسم، أجزاؤه اللي ما خلصت ترجع فاضية"));
        final EditText f = q.field(p.name, S.t("الاسم"));
        f.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(KhatmaRule.NAME)});
        q.answer(S.t("احفظ"), () -> {
            if (KhatmaRule.clean(f.getText().toString()).isEmpty()) { toast(S.t("اكتبوا الاسم أول")); return false; }
            change("rename", "who", who, "name", f.getText().toString());
            return true;
        }).answer(S.t("شيلوا الاسم"), () -> { back = null; change("drop", "who", who); return true; }).warn().answer(S.t("إلغاء"), null).show();
    }

    // ---------------------------------------------------------------- the rows beside the parts

    private String[] goals() {
        java.util.List<String> all = new java.util.ArrayList<>();
        all.add("");
        if (!goalName(MONTH).isEmpty()) all.add(MONTH);   // a TV whose clock is years off has no month to say
        if (!ramadanGoal.isEmpty()) all.add(RAMADAN);
        return all.toArray(new String[0]);
    }

    private String goalNow() {
        char g = KhatmaRule.ahead(state, KhatmaCall.today(this).toString());
        return g == 'm' ? MONTH : g == 'r' ? RAMADAN : "";
    }

    private void setGoal(String kind) { change("goal", "id", state.id, "goal", kind.equals(MONTH) ? monthGoal : kind.equals(RAMADAN) ? ramadanGoal : ""); }

    private String goalName(String kind) {
        if (kind.equals(RAMADAN)) return S.t("نهاية رمضان");
        if (kind.equals(MONTH)) return KhatmaCall.day(this, state.goal.startsWith("m") ? state.goal.substring(1) : monthGoal.isEmpty() ? "" : monthGoal.substring(1), false);
        return S.t("بدون موعد");
    }

    /** what is asked for rarely, behind one button */
    private void more() {
        Ask q = new Ask(this, R.drawable.ic_khatma, S.t("خيارات الختمة"), KhatmaCall.until(this, state));
        q.answer(S.t("إلى متى"), () -> { root.post(() -> askGoal()); return true; });
        if (shares()) q.answer(state.count(KhatmaRule.FREE) == KhatmaRule.PARTS ? S.t("وزّعوا الأجزاء على الأسماء") : S.t("وزّعوا الباقي على الأسماء"),
                () -> { change("share", "id", state.id); shared(state); draw(); return true; });
        q.answer(S.t("من جوالكم"), () -> { phone(); return true; });
        q.answer(S.t("إنهاء الختمة"), () -> { root.post(() -> askStop()); return true; }).warn();
        q.answer(S.t("رجوع"), null).show();
    }

    private void askGoal() {
        Ask q = new Ask(this, R.drawable.ic_khatma, S.t("إلى متى"), S.t("موعد هادي لكم كلكم، وتقدرون تغيّرونه أي وقت"));
        for (final String kind : goals()) {
            q.answer(goalName(kind), () -> { setGoal(kind); return true; });
            if (kind.equals(goalNow())) q.safe();
        }
        q.show();
    }

    private void askStop() {
        new Ask(this, R.drawable.ic_khatma, S.t("تنهون هذه الختمة؟"), S.t("الأجزاء ترجع فاضية، والأسماء تبقى للختمة الجاية"))
                .answer(S.t("أنهوها"), () -> { back = null; parts = false; send("stop", "id", state.id); return true; }).warn()
                .answer(S.t("خلّوها"), null).safe().show();
    }

    private void options(final int n) {
        final int who = state.who[n - 1], me = me();
        final char how = state.how[n - 1];
        Ask q = new Ask(this, R.drawable.ic_khatma, S.t("الجزء %s", KhatmaCall.digits(n)), begins(n));
        if (listening) q.answer(S.t("اسمعوه"), () -> { listen(n); return true; });
        if (how == KhatmaRule.FREE && me > 0) q.answer(S.t("خلص، باسم %s", KhatmaCall.name(state, me)), () -> { part(n, "d" + me); return true; });
        if (how != KhatmaRule.FREE && me > 0 && me != who) q.answer(S.t("خلّوه مع %s", KhatmaCall.name(state, me)), () -> { part(n, "" + how + me); return true; });
        if (how != KhatmaRule.FREE) q.answer(S.t("خلّوه فاضي"), () -> { part(n, "f"); return true; });
        q.answer(S.t("رجوع"), null).show();
    }

    private void listen() { listen(at); }

    private void listen(final int n) {
        final Context app = getApplicationContext();
        if (io.isShutdown()) return;
        io.execute(() -> {
            final Intent i = sa.urtv.home.tilawah.SurahActivity.at(app, KhatmaRule.surah(n)).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);   // BACK from there comes back here
            runOnUiThread(() -> { if (!isDestroyed()) guard(ParentalPolicy.PILL_LISTEN, S.t("تلاوة وأذان"), i); });
        });
    }

    private void phone() {
        guard(ParentalPolicy.OUR_SETTINGS, S.t("الجوال"), new Intent(this, PhoneActivity.class).putExtra(PhoneActivity.EXTRA_KHATMA, true).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION));
    }

    private void guard(int path, String name, final Intent i) {
        Parental.guard(this, Parental.adhanFirst(this), name, ParentalPolicy.targets(path, null), () -> startActivity(i), () -> { });
    }

    // ---------------------------------------------------------------- words

    private String begins(int n) { return surahs[n] == null ? "" : S.t("من سورة %1$s، الآية %2$s", surahs[n], KhatmaCall.digits(KhatmaRule.ayah(n))); }

    /** the line under the title: the part the focus is on and what a press does */
    private void hint(View v) {
        if (mode != GRID_MODE) return;
        String said = "";
        if (v instanceof Tile) {
            int n = ((Tile) v).n;
            String now = state.part(n), what;
            if (now.equals("f")) what = state.people.isEmpty() ? S.t("إذا خلص اضغطوا عليه") : S.t("اضغطوا عليه ويصير مع %s", KhatmaCall.name(state, me()));
            else if (now.charAt(0) == KhatmaRule.TAKEN) what = S.t("إذا خلص اضغطوا عليه");
            else what = S.t("خلص، وضغطة ترجّعه مثل ما كان");
            said = S.t("الجزء %s", KhatmaCall.digits(n)) + " " + begins(n) + ". " + what;
        } else if (v != null && chips.indexOfChild(v) >= 0) {
            said = "+".equals(v.getTag()) ? S.t("أضيفوا أسماء أهل البيت") : "back".equals(v.getTag()) ? S.t("يرجع الاسم ومعه أجزاؤه") : v.isSelected() ? S.t("الأجزاء اللي تختارونها تصير لهذا الاسم. ضغطة ثانية تغيّره أو تشيله") : S.t("اضغطوا على الاسم، وبعده على أجزائه");
        } else if (v != null) return;
        sub.setText(said);
    }

    /** the day it was finished, as the home writes a day: with its Hijri one */
    private String date(String kept) {
        if (!KhatmaRule.day(kept)) return "";
        ConfigSnapshot cfg = ConfigSnapshot.ui(this);
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), java.util.Locale.US);
        c.clear();
        c.set(Integer.parseInt(kept.substring(0, 4)), Integer.parseInt(kept.substring(5, 7)) - 1, Integer.parseInt(kept.substring(8)), 12, 0);
        try {
            String f = cfg == null ? "" : cfg.fragment;
            return Digits.of(CouchDate.line(c, "UTC", HijriShift.fromFragment(f), Eid.moved(this, f, c), MonthNames.levant(f), DateNum.hijriOff(f), S.en()));
        } catch (RuntimeException e) { return KhatmaCall.day(this, kept, true); }
    }

    // ---------------------------------------------------------------- pieces

    private int gold() { return PageVeil.gold(look); }

    private Row button(String words, final Runnable go) {
        Row r = new Row(32, 88);
        r.bare(words);
        r.setOnClickListener(v -> { if (mode == WHOLE && SystemClock.uptimeMillis() - shownAt < 900) return; go.run(); });   // the press that read the last part, twice
        return r;
    }

    private Row side(String words, final Runnable go) {
        Row r = new Row(30, BUTTON_H);
        r.bare(words);
        r.label.setGravity(Gravity.CENTER);
        r.within();
        r.setOnClickListener(v -> go.run());
        return r;
    }

    private TextView small(String words) { return text(words, 26, regular, look.sub); }

    private LinearLayout.LayoutParams under(int px) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = px(px);
        return p;
    }

    private FrameLayout.LayoutParams middle(int w, int h, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w > 0 ? px(w) : w, h > 0 ? px(h) : h, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        p.topMargin = px(top);
        return p;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    /** thirty pieces, drawn again only when the number changed; the count in its middle */
    private final class Ring extends View {
        private int done;
        private final boolean counted;

        Ring(boolean counted) { super(KhatmaActivity.this); this.counted = counted; set(0); }

        void set(int n) {
            setContentDescription(S.t("%s من %s", KhatmaCall.digits(n), KhatmaCall.digits(KhatmaRule.PARTS)));
            if (n != done) { done = n; invalidate(); }
        }

        @Override protected void onDraw(Canvas g) {
            float h = Math.min(getWidth(), getHeight()) / 2f, cx = getWidth() / 2f, cy = getHeight() / 2f;
            CardFace.ring(g, cx, cy, h, done, gold(), look.text & 0xFFFFFF | (look.light ? 0x2E000000 : 0x38000000));
            boolean all = done == KhatmaRule.PARTS;
            if (all) { tick(g, cx, cy, h * .3f, h * .075f, gold()); return; }
            Paint a = CardFace.ink(medium, h * .56f, look.text, 1f), b = CardFace.ink(regular, h * .25f, look.sub, 1f);
            a.setTextAlign(Paint.Align.CENTER);
            b.setTextAlign(Paint.Align.CENTER);
            g.drawText(KhatmaCall.digits(counted ? done : KhatmaRule.PARTS), cx, cy + h * (counted ? .1f : .12f), a);
            g.drawText(counted ? S.t("من %s", KhatmaCall.digits(KhatmaRule.PARTS)) : S.t("جزء"), cx, cy + h * .42f, b);
        }
    }

    private static void tick(Canvas g, float cx, float cy, float r, float wide, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(wide);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        android.graphics.Path t = new android.graphics.Path();
        t.moveTo(cx - r, cy + r * .05f);
        t.lineTo(cx - r * .25f, cy + r * .75f);
        t.lineTo(cx + r, cy - r * .7f);
        g.drawPath(t, p);
    }

    /** one part: its number, who has it, and a tick when it is read (never the colour alone) */
    private final class Tile extends View {
        final int n;
        private String name = "";
        private char how = 'f';
        private boolean had;

        Tile(int n) {
            super(KhatmaActivity.this);
            this.n = n;
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setOnClickListener(v -> press(n));
            setOnLongClickListener(v -> { options(n); return true; });
            dress();
        }

        void say() {
            char h = state.how[n - 1];
            String who = state.who[n - 1] > 0 ? KhatmaCall.name(state, state.who[n - 1]) : "";
            if (had && h == how && who.equals(name)) return;
            had = true;
            how = h;
            name = who;
            String part = S.t("الجزء %s", KhatmaCall.digits(n));
            setContentDescription(part + S.sep() + (how == KhatmaRule.FREE ? S.t("فاضي") : how == KhatmaRule.DONE ? S.t("خلص") : S.t("مع %s", name)) + (how == KhatmaRule.DONE && !name.isEmpty() ? S.sep() + name : ""));
            dress();
        }

        private void dress() {
            boolean has = isFocused();
            setBackground(GlassPaint.fill(KhatmaActivity.this, has ? look.focus : how == KhatmaRule.DONE ? PageVeil.gilt(look) : how == KhatmaRule.TAKEN ? PageVeil.raised(look) : PageVeil.box(look), 11, 0));
            setElevation(has ? px(14) : 0);
            invalidate();
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress();
            if (!has) return;
            at = n;
            beside();
            hint(this);
        }

        @Override protected void onDraw(Canvas g) {
            boolean has = isFocused(), rtl = Dir.rtl();
            float w = getWidth(), pad = px(18), k = Math.min(big, 1.15f);
            int ink = has ? look.onFocus : how == KhatmaRule.FREE ? look.sub : look.text;
            Paint p = CardFace.ink(medium, px(40) * k, has ? look.onFocus : how == KhatmaRule.DONE ? gold() : ink, 1f);
            p.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            g.drawText(KhatmaCall.digits(n), rtl ? w - pad : pad, px(16) + px(36) * k, p);
            if (how == KhatmaRule.DONE) tick(g, rtl ? pad + px(13) : w - pad - px(13), px(16) + px(23) * k, px(13), px(5), has ? look.onFocus : gold());
            if (name.isEmpty()) return;
            TextPaint t = new TextPaint(CardFace.ink(regular, px(25) * Math.min(big, 1.2f), ink, 1f));
            int room = Math.round(w - 2 * pad), most = Math.round(getHeight() - px(16) - px(42) * k - px(14));
            float word = 0;
            for (String s : name.split(" ")) word = Math.max(word, t.measureText(s));
            if (word > room) t.setTextSize(t.getTextSize() * Math.max(.62f, room / word * .98f));   // a long name whole, before it is broken
            StaticLayout l = lines(t, room);
            for (int i = 0; i < 4 && (l.getHeight() > most || l.getLineCount() > 0 && l.getEllipsisCount(l.getLineCount() - 1) > 0); i++) { t.setTextSize(t.getTextSize() * .92f); l = lines(t, room); }
            g.save();
            g.translate(pad, getHeight() - px(10) - l.getHeight());
            l.draw(g);
            g.restore();
        }

        private StaticLayout lines(TextPaint t, int room) {
            return StaticLayout.Builder.obtain(name, 0, name.length(), t, room).setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END).setTextDirection(Dir.rtl() ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR).build();
        }
    }
}
