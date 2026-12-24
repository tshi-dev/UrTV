package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 4.5 «دور مين؟» (the approved picture, 24 Dec 2026): whose turn it is, large, with one of our drawn characters; who comes after, and one press to them. A face of «وقت المشاهدة», opened from
 * the end of its sheet: TurnRule is the rule, WatchTime counts and tells, and nothing here is a timer. The first time the family says who is in the house and how long a turn is, and nothing
 * of it is seen anywhere before that.
 *
 * Where the TV is the children's (WatchTime.theirs) a child may look: the names, the length, who is on, and «اللي بعده» before the time ask the family PIN. Guests never see it (GuestsRule).
 */
public class TurnActivity extends MiniPage {
    static final String NAME = S.n("دور مين؟");
    private static final int EDGE = 110, WIDE = 1920 - 2 * EDGE, GAP = 22, FOOT = 862, FOOT_H = 140, FIRST = 1110, FACE = 640, SMALL = 112, COLS = 8, PAD = 34;
    private static final char MAIN = 'm', HOUSE = 'h', LOOKS = 'l';

    private final LruCache<String, Bitmap> art = new LruCache<String, Bitmap>(8 << 20) {
        @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
    };
    private final List<TurnRule.Person> people = new ArrayList<>(), known = new ArrayList<>();
    private int minutes, choosing = -1;   // choosing: who is looked at with ▲ ▼, and is not on yet
    private char at;
    private volatile int visit;   // the pictures of a face that is gone are not asked for any more
    private boolean noArt;
    private long pressed;
    private FrameLayout body;
    private PinPrompt.Before adhan;
    private Typeface display;

    private TurnArt.Face large, small;
    private TextView word, name, left, after;
    private Box go, next;

    @Override boolean onPhoto() { return true; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        adhan = Parental.adhanFirst(this);
        display = WatchOver.display(this);
        body = new FrameLayout(this);
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));
        InternalReceivers.register(this, changed, new IntentFilter(SleepTimer.CHANGED));
        if (Guests.on(this) || WatchTime.over(this)) { finish(); return; }   // over: a parent opens the sheet first
        TurnRule.State t = WatchTime.turn(this);
        people.addAll(t.people);
        minutes = t.minutes;
        if (t.on) main(); else parent(() -> house(null), this::finish);
        final Context app = getApplicationContext();
        io.execute(() -> {
            final List<TurnRule.Person> got = TurnArt.known(app);
            runOnUiThread(() -> { if (isDestroyed()) return; known.addAll(got); if (at == HOUSE && !got.isEmpty()) house(null); });
        });
    }

    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {   // a minute has passed, a turn has ended, or the watching time is over
            if (WatchTime.over(TurnActivity.this)) finish(); else if (at == MAIN) tell();
        }
    };

    @Override protected void onResume() { super.onResume(); noArt = false; if (at == MAIN) tell(); }

    /** what the PIN opened is not there for whoever turns the TV on */
    @Override protected void onStop() { super.onStop(); if (!isChangingConfigurations()) finish(); }

    @Override protected void onDestroy() { unregisterReceiver(changed); super.onDestroy(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (adhan.take(e)) return true;
        boolean down = e.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN;
        if (at != MAIN || !down && e.getKeyCode() != KeyEvent.KEYCODE_DPAD_UP) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) choose(down ? 1 : -1);
        return true;
    }

    @Override public void onBackPressed() {
        if (at == LOOKS) house(then);
        else if (at == HOUSE && WatchTime.turn(this).on) main();
        else if (choosing >= 0) { choosing = -1; tell(); }
        else super.onBackPressed();
    }

    /** the family PIN first where the TV is the children's */
    private void parent(Runnable go, Runnable not) {
        if (WatchTime.theirs(this)) Parental.confirm(this, adhan, NAME, go, not); else go.run();
    }

    private void face(char now) {
        at = now;
        visit++;
        choosing = -1;
        body.removeAllViews();
        if (headed != null) { root.removeView(headed); headed = null; }
        ground.words(now == MAIN ? 1f : titled());
    }

    // ---------------------------------------------------------------- whose turn it is

    private void main() {
        face(MAIN);
        large = new TurnArt.Face(this, medium);
        body.addView(large, at(FACE, TurnArt.high(FACE), Dir.start(), EDGE, 144));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        words.setGravity(Gravity.CENTER_VERTICAL);
        word = text("", 52, regular, look.sub);
        name = text("", 200 / big, display, look.text);
        left = text("", 56, medium, look.text);
        for (TextView v : new TextView[] {word, name, left}) {
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(v, new LinearLayout.LayoutParams(-1, -2));
        }
        body.addView(words, at(WIDE - FACE - 90, 700, Dir.start(), EDGE + FACE + 90, 120));

        next = new Box();
        small = new TurnArt.Face(this, medium);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(px(SMALL), px(TurnArt.high(SMALL)));
        sp.setMarginEnd(px(34));
        next.addView(small, sp);
        after = next.say("", 44, medium, true);
        next.addView(after, new LinearLayout.LayoutParams(0, -2, 1f));
        next.addView(next.say(S.t("الأسماء والوقت"), 32, regular, false));
        next.setOnClickListener(v -> parent(() -> house(null), () -> { }));
        body.addView(next, at(FIRST, FOOT_H, Dir.start(), EDGE, FOOT));
        go = new Box();
        go.setGravity(Gravity.CENTER);
        go.addView(go.say("", 44, medium, true));
        go.setOnClickListener(v -> press());
        body.addView(go, at(WIDE - GAP - FIRST, FOOT_H, Dir.end(), EDGE, FOOT));
        for (Box b : new Box[] {next, go}) b.setOnLongClickListener(v -> { choose(1); return true; });
        WatchChip.row(null, null, next, go);
        tell();
        WatchChip.focus(go);
    }

    /** the words and the two characters as they are now; nothing is made anew */
    private void tell() {
        TurnRule.State t = WatchTime.turn(this);
        if (!t.on) { house(null); return; }
        if (choosing >= t.people.size()) choosing = -1;
        boolean other = choosing >= 0, waits = t.minutes > 0 && !t.runs;
        int i = other ? choosing : t.who;
        TurnRule.Person who = t.people.get(i), then = t.people.get((i + 1) % t.people.size());
        word.setText(other ? S.t("دور مين الحين؟") : waits ? S.t("الدور الجاي") : S.t("الحين"));
        name.setText(S.t("دور %1$s", who.name));
        left.setText(other ? S.t("الأسهم تغيّر الاسم، وزر الاختيار يبدأ الدور") : waits ? WatchWords.span(WatchRule.minutes(t.left)) : t.minutes > 0 ? WatchWords.left(WatchTime.turnLeft(this)) : "");
        left.setVisibility(left.length() == 0 ? View.GONE : View.VISIBLE);
        float room = px(WIDE - FACE - 90);
        shrink(name, px(200), room);
        android.graphics.Paint.FontMetrics tall = name.getPaint().getFontMetrics();
        LinearLayout.LayoutParams np = (LinearLayout.LayoutParams) name.getLayoutParams();   // the letters of this face stand in a line much taller than they are
        np.topMargin = np.bottomMargin = -Math.max(0, Math.round((tall.bottom - tall.top - name.getTextSize() * 1.25f) / 2));
        name.setLayoutParams(np);
        shrink(left, px(56) * big, room);
        after.setText(S.t("بعدين %s", then.name));
        next.setContentDescription(after.getText() + S.sep() + S.t("الأسماء والوقت"));
        go.words(other || waits ? S.t("ابدأ الدور") : S.t("اللي بعده"));
        go.setContentDescription(name.getText() + S.sep() + left.getText() + S.sep() + go.first.getText());
        picture(large, who, TurnArt.HAPPY, FACE);
        picture(small, then, TurnArt.CALM, SMALL);
        load(then, TurnArt.HAPPY, FACE, b -> { });   // the press to them shows them at once
    }

    /** one line in {@code room}: a long name gets smaller, and only then it is cut */
    private static void shrink(TextView v, float size, float room) {
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float now = v.getPaint().measureText(v.getText().toString());
        if (now > room) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(size * 0.42f, size * room / now * 0.985f));
    }

    /** ▲ ▼ or a long press: look at the others; nothing changes before OK */
    private void choose(int by) {
        TurnRule.State t = WatchTime.turn(this);
        if (!t.on) return;
        int i = Math.floorMod((choosing >= 0 ? choosing : t.who) + by, t.people.size());
        choosing = i == t.who ? -1 : i;
        tell();
        go.requestFocus();
    }

    private void press() {
        long now = SystemClock.uptimeMillis();
        if (now - pressed < 700) return;   // a double press is one: nobody is passed over
        pressed = now;
        final TurnRule.State t = WatchTime.turn(this);
        final int to = choosing >= 0 ? choosing : t.who + 1;
        if (choosing >= 0 || t.runs) parent(() -> to(to), () -> { });
        else if (t.minutes > 0) { WatchTime.turn(this, TurnRule::start); tell(); }   // the turn that waits is theirs already
        else to(to);
    }

    private void to(final int who) {
        choosing = -1;
        WatchTime.turn(this, (t, n, now) -> TurnRule.to(t, n, now, who));
        tell();
    }

    // ---------------------------------------------------------------- who is in the house, and how long a turn is

    /** {@code tag}: the box that has the focus (NEXT: the next name to add); null: the names, or the start when there are enough */
    private void house(String tag) {
        face(HOUSE);
        title(S.t("مين في البيت؟"), S.t("من اثنين إلى ستة، ولكل واحد شخصية"));
        final boolean on = WatchTime.turn(this).on, enough = people.size() >= TurnRule.LEAST;
        List<Box> cells = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            final int k = i;
            cells.add(person(people.get(i), "p" + i, () -> edit(k)));
        }
        String add = null;   // the first box that adds somebody: a name this TV has already, else a new one
        for (final TurnRule.Person p : known) if (cells.size() < TurnRule.MOST - 1 && TurnRule.find(people, p.name) < 0) {
            cells.add(button("k" + p.name, "+ " + p.name, 40, () -> add(p)));
            if (add == null) add = "k" + p.name;
        }
        if (people.size() < TurnRule.MOST) {
            Box fresh = button("+", cells.isEmpty() ? S.t("+ أول اسم") : S.t("+ اسم"), cells.isEmpty() ? 48 : 40, this::askName);
            if (cells.isEmpty()) {   // nobody yet: the one box over the whole width says what to do
                fresh.setOrientation(LinearLayout.VERTICAL);
                fresh.addView(fresh.say(S.t("اكتبوه مثل ما تنادونه في البيت"), 30, regular, false), new LinearLayout.LayoutParams(-2, -2));
            }
            cells.add(fresh);
            if (add == null) add = "+";
        }
        if (NEXT.equals(tag)) tag = add == null ? "go" : add;

        int top = 226 + lower();
        List<Box[]> rows = new ArrayList<>();
        int half = cells.size() <= 3 ? cells.size() : (cells.size() + 1) / 2;
        Box[] one = cells.subList(0, half).toArray(new Box[0]), two = cells.subList(half, cells.size()).toArray(new Box[0]);
        rows.add(one);
        line(one, top, two.length == 0 ? 340 : 159);
        if (two.length > 0) { rows.add(two); line(two, top + 159 + GAP, 159); }

        TextView how = text(S.t("كم الدور الواحد؟"), 32, medium, look.text);
        body.addView(plate(how), at(-2, -2, Dir.start(), EDGE, top + 340 + 18));
        Box[] times = new Box[TurnRule.LENGTHS.length];
        for (int i = 0; i < times.length; i++) {
            final int m = TurnRule.LENGTHS[i];
            times[i] = button("m" + m, m == 0 ? S.t("بدون وقت") : WatchWords.span(m), 34, () -> { minutes = m; keep(); house("m" + m); });
            if (m == minutes) times[i].chosen();
        }
        rows.add(times);
        line(times, top + 340 + 46 + Math.round(62 * big), 110);

        Box start = button("go", on ? S.t("نرجع للدور") : enough ? S.t("يلا نبدأ") : people.isEmpty() ? S.t("اكتبوا اسمين ونبدأ") : S.t("اسم ثاني ونبدأ"), 44, () -> {
            if (!enough) { askName(); return; }
            if (!on) WatchTime.turn(this, TurnRule::start);
            main();
        });
        Box[] foot = on ? new Box[] {start, button("off", S.t("بدون أدوار"), 44, this::off)} : new Box[] {start};
        body.addView(start, at(on ? FIRST : WIDE, FOOT_H, Dir.start(), EDGE, FOOT));
        if (on) body.addView(foot[1], at(WIDE - GAP - FIRST, FOOT_H, Dir.end(), EDGE, FOOT));
        rows.add(foot);
        wire(rows);

        View focus = tag == null ? null : body.findViewWithTag(tag);
        WatchChip.focus(focus != null ? focus : enough ? start : one[0]);
    }

    private View headed;

    private void title(String title, String under) { headed = (View) head(title, under).getParent(); }

    /** boxes of one width side by side over the whole width */
    private void line(Box[] boxes, int top, int h) {
        LinearLayout l = new LinearLayout(this);
        l.setLayoutDirection(Dir.layout());
        for (int i = 0; i < boxes.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i > 0) p.setMarginStart(px(GAP));
            l.addView(boxes[i], p);
            shrink(boxes[i].first, boxes[i].first.getTextSize(), px((WIDE - GAP * (boxes.length - 1)) / (float) boxes.length - 2 * PAD - (boxes[i].getChildAt(0) instanceof TurnArt.Face ? 130 + 26 : 0)) - 2);
        }
        body.addView(l, at(WIDE, h, Dir.start(), EDGE, top));
    }

    /** the remote's arrows by hand: ◀ ▶ stay in the row, ▲ ▼ go to the box that stands over or under this one */
    private static void wire(List<Box[]> rows) {
        for (int r = 0; r < rows.size(); r++) {
            Box[] row = rows.get(r), up = rows.get(Math.max(0, r - 1)), down = rows.get(Math.min(rows.size() - 1, r + 1));
            WatchChip.row(null, null, row);
            for (int i = 0; i < row.length; i++) {
                row[i].setNextFocusUpId(up[(2 * i + 1) * up.length / (2 * row.length)].getId());
                row[i].setNextFocusDownId(down[(2 * i + 1) * down.length / (2 * row.length)].getId());
            }
        }
    }

    private Box button(String tag, String words, float size, final Runnable press) {
        Box b = new Box();
        b.setTag(tag);
        b.setGravity(Gravity.CENTER);
        TextView t = b.say(words, size, medium, true);
        b.addView(t);
        b.setContentDescription(words);
        b.setOnClickListener(v -> press.run());
        return b;
    }

    private Box person(TurnRule.Person p, String tag, final Runnable press) {
        Box b = new Box();
        b.setTag(tag);
        TurnArt.Face f = new TurnArt.Face(this, medium);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(130), px(TurnArt.high(130)));
        lp.setMarginEnd(px(26));
        b.addView(f, lp);
        b.addView(b.say(p.name, 42, medium, true), new LinearLayout.LayoutParams(0, -2, 1f));
        b.setContentDescription(p.name);
        b.setOnClickListener(v -> press.run());
        picture(f, p, TurnArt.CALM, 130);
        return b;
    }

    /** the names and the length as they are on the page: at once, the turns go on by them */
    private void keep() {
        final List<TurnRule.Person> all = new ArrayList<>(people);
        final int m = minutes;
        WatchTime.turn(this, (t, n, now) -> TurnRule.house(t, n, now, all, m));
    }

    /** somebody new, with the character the games draw for that seat or the first one nobody has; the next press says which one is theirs */
    private void add(TurnRule.Person p) {
        if (people.size() >= TurnRule.MOST || TurnRule.find(people, p.name) >= 0) return;
        people.add(new TurnRule.Person(p.name, TurnRule.free(people, p.look)));
        keep();
        looks(people.size() - 1, NEXT);
    }

    private void askName() {
        type("", S.t("اسم جديد"), S.t("اكتبوه مثل ما تنادونه في البيت"), S.t("أضيفوه"), -1, n -> add(new TurnRule.Person(n, people.size())));
    }

    private void rename(final int i) {
        type(people.get(i).name, people.get(i).name, null, S.t("احفظ"), i, n -> { people.set(i, new TurnRule.Person(n, people.get(i).look)); keep(); house("p" + i); });
    }

    /** a name is typed: {@code mine} the person it is, -1 a new one */
    private void type(String was, String title, String line, String yes, final int mine, final Consumer<String> then) {
        Ask q = new Ask(this, R.drawable.ic_turn, title, line);
        final EditText f = q.field(was, S.t("الاسم"));
        f.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(KhatmaRule.NAME)});
        q.answer(yes, () -> {
            String n = TurnRule.name(f.getText().toString());
            int there = TurnRule.find(people, n);
            if (n.isEmpty() || there >= 0 && there != mine) { toast(n.isEmpty() ? S.t("اكتبوا الاسم أول") : S.t("%s موجود في القائمة", n)); return false; }
            then.accept(n);
            return true;
        }).answer(S.t("إلغاء"), null).show();
    }

    private void edit(final int i) {
        new Ask(this, R.drawable.ic_turn, people.get(i).name, null)
                .answer(S.t("غيّروا الشخصية"), () -> { looks(i, "p" + i); return true; })
                .answer(S.t("غيّروا الاسم"), () -> { root.post(() -> rename(i)); return true; })
                .answer(S.t("شيلوا الاسم"), () -> { people.remove(i); keep(); house(i < people.size() ? "p" + i : null); return true; }).warn()
                .answer(S.t("رجوع"), null).show();
    }

    private void off() {
        WatchTime.turn(this, (t, n, now) -> TurnRule.off(t));
        toast(S.t("وقفت الأدوار، والأسماء باقية للمرة الجاية"));
        finish();
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); }

    // ---------------------------------------------------------------- one of our characters for a name

    /** where the focus goes after it: the person, or the next name to add */
    private String then;
    private static final String NEXT = "next";

    private void looks(final int i, final String then) {
        face(LOOKS);
        this.then = then;
        title(S.t("شخصية %s", people.get(i).name), S.t("اختاروا الشخصية الأقرب"));
        int top = 226 + lower(), h = (1002 - top - 3 * GAP) / 4;
        List<Box[]> rows = new ArrayList<>();
        for (int r = 0; r < TurnRule.LOOKS / COLS; r++) {
            Box[] row = new Box[COLS];
            for (int c = 0; c < COLS; c++) {
                final int k = r * COLS + c;
                Box b = row[c] = new Box();
                b.setTag("l" + k);
                b.setGravity(Gravity.CENTER);
                b.setPadding(0, 0, 0, 0);
                b.first = b.say("", 20, regular, true);
                TurnArt.Face f = new TurnArt.Face(this, medium);
                b.addView(f, new LinearLayout.LayoutParams(px(144), px(TurnArt.high(144))));
                b.setContentDescription(S.t("شخصية %s", WatchWords.n(k + 1)));
                if (people.get(i).look == k) b.chosen();
                b.setOnClickListener(v -> { TurnRule.look(people, i, k); keep(); house(then); });
                picture(f, new TurnRule.Person(WatchWords.n(k + 1), k), TurnArt.CALM, 144);
            }
            rows.add(row);
            line(row, top + r * (h + GAP), h);
        }
        wire(rows);
        WatchChip.focus(body.findViewWithTag("l" + people.get(i).look));
    }

    // ---------------------------------------------------------------- the pictures, never on the UI thread

    private void picture(final TurnArt.Face v, final TurnRule.Person who, char face, int box) {
        String key = who.look + "/" + face + "/" + box, was = (String) v.getTag();
        v.setTag(key);
        Bitmap b = art.get(key);
        if (key.equals(was) && b == null && !noArt) return;   // on its way
        v.show(who, b, b == null && !noArt);
        if (b == null) load(who, face, box, got -> { if (key.equals(v.getTag())) v.show(who, got, false); });
    }

    private void load(final TurnRule.Person who, final char face, final int box, final Consumer<Bitmap> then) {
        final String key = who.look + "/" + face + "/" + box;
        if (noArt || art.get(key) != null || io.isShutdown()) return;
        final Context app = getApplicationContext();
        final int w = px(box), mine = visit;
        io.execute(() -> {
            if (mine != visit || art.get(key) != null) return;
            final Bitmap got = TurnArt.picture(app, who.look, face, w);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (got != null) art.put(key, got); else noArt = true;   // no settings app, or an older one: the letters, until the page is opened again
                then.accept(got);
            });
        });
    }

    // ---------------------------------------------------------------- a box

    /** a wide calm box of the page, white under the focus */
    private final class Box extends LinearLayout {
        TextView first;
        private final List<TextView> soft = new ArrayList<>();
        private boolean chosen;

        Box() {
            super(TurnActivity.this);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(PAD), 0, px(PAD), 0);
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            dress(false);
        }

        /** a line of words in this box; {@code main}: not one of the quiet ones */
        TextView say(String words, float size, Typeface face, boolean main) {
            TextView t = text(words, size, face, main ? look.text : look.sub);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            if (main) first = t; else soft.add(t);
            return t;
        }

        void words(String s) { first.setText(s); }

        /** the one that holds now: a line round it, and its name says so */
        void chosen() { chosen = true; setSelected(true); setContentDescription(getContentDescription() + S.sep() + S.t("مختار")); dress(isFocused()); }

        private void dress(boolean has) {
            setBackground(GlassPaint.fill(TurnActivity.this, has ? look.focus : chosen && ground != null ? PageVeil.raised(look) : rest(), 14, chosen ? look.accent : has ? look.ring : 0));
            if (first != null) first.setTextColor(has ? look.onFocus : chosen ? look.accent : look.text);
            for (TextView t : soft) t.setTextColor(has ? look.onFocusSub : look.sub);
            setElevation(has ? px(16) : 0);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
        }
    }
}
