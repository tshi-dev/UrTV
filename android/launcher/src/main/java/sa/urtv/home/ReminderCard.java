package sa.urtv.home;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.TimeZone;

/**
 * «المهام» with a time, on the home screen: a white card at the top start, the task, when, and two buttons, «تم» and «ذكّرني بعد ١٠ دقائق»
 * (notes/proposals/reminder.png). It sits over the home in its own window (a view of the home's own root, so it needs no overlay permission) and
 * takes the keys while it is up (ReminderKeys: the first press goes to the card): OK presses the button that has the ring, ◀ ▶ move it, any other
 * key puts the card away until the appointment changes. Silent, but for the soft chime when the reminder asks for it.
 */
final class ReminderCard {
    static final int SNOOZE_MIN = 10;

    private final Context c;
    private final FrameLayout card;
    private final TextView title, sub, ok, later;
    private final LinearLayout box, duaBox;   // the task's card, and «دعاء الوسيلة»'s (DuaAfter): one of them shows
    private final TextView duaSub, words, source, duaOk, duaSound;
    private String dua;   // the prayer and its moment (DuaAfter.id) of the dua on the card; the last one put away is kept (SHUT), the home may be made again meanwhile
    private static final String SHUT = "dua_shut";
    private final ReminderKeys keys = new ReminderKeys();
    private ReminderPlan.Row row;
    private int focus;
    /** cards put away (a key) or answered: not shown again for the same time */
    private final java.util.Set<String> shut = new java.util.HashSet<>(), chimed = new java.util.HashSet<>();

    ReminderCard(Context c, FrameLayout root) {
        this.c = c;
        final boolean rtl = Dir.rtl();
        card = new FrameLayout(c);
        card.setVisibility(View.GONE);
        card.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(fill(0xF7FFFDFA, 14, 0, 0));
        card.addView(box, new FrameLayout.LayoutParams(-1, -2));

        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView bell = new TextView(c);
        bell.setText("🔔");
        bell.setGravity(Gravity.CENTER);
        bell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        bell.setBackground(fill(0xFFE6F3EC, 8, 0, 0));
        head.addView(bell, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout lines = new LinearLayout(c);
        lines.setOrientation(LinearLayout.VERTICAL);
        title = text(20, "Medium", 0xFF1C2420);
        title.setMaxLines(2);
        sub = text(14, "Regular", 0xFF5A645F);
        lines.addView(title, new LinearLayout.LayoutParams(-1, -2));
        lines.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.setMarginStart(dp(16));
        head.addView(lines, wp);
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));

        buttons = new LinearLayout(c);
        ok = button(S.t("تم"), true);
        later = button("", false);
        buttons.addView(ok, new LinearLayout.LayoutParams(0, dp(40), 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.setMarginStart(dp(8));
        buttons.addView(later, lp);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(16);
        box.addView(buttons, bp);
        ok.setOnClickListener(v -> press(0));
        later.setOnClickListener(v -> press(1));

        duaBox = new LinearLayout(c);   // wide and low: under the clock and above the apps, with the large text too
        duaBox.setOrientation(LinearLayout.VERTICAL);
        duaBox.setPadding(dp(20), dp(12), dp(20), dp(12));
        duaBox.setBackground(fill(0xFFFFFDFA, 14, 0, 0));   // solid: nothing shows through the words
        duaBox.setVisibility(View.GONE);
        LinearLayout top = new LinearLayout(c);
        top.setBaselineAligned(true);
        TextView name = text(20, "Medium", 0xFF1C2420);
        name.setText(S.t("دعاء الوسيلة"));
        duaSub = text(14, "Regular", 0xFF5A645F);
        top.addView(name, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f);
        sp.setMarginStart(dp(12));
        top.addView(duaSub, sp);
        duaBox.addView(top, new LinearLayout.LayoutParams(-1, -2));
        words = text(20, "Regular", 0xFF1C2420);   // the hadith's own Arabic words, whatever the app's language
        words.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        words.setTextLocale(new java.util.Locale("ar"));
        words.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);   // from the side its first letter reads from
        words.setLineSpacing(0, 1.12f);
        words.setPadding(0, dp(4), 0, dp(4));
        duaBox.addView(words, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout foot = new LinearLayout(c);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        source = text(14, "Regular", 0xFF5A645F);
        foot.addView(source, new LinearLayout.LayoutParams(0, -2, 1f));
        duaOk = button(S.t("تم"), true);
        duaSound = button("", false);
        for (TextView b : new TextView[]{duaOk, duaSound}) {
            b.setMinWidth(dp(120));
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, dp(40));
            q.setMarginStart(dp(8));
            foot.addView(b, q);
        }
        duaBox.addView(foot, new LinearLayout.LayoutParams(-1, -2));
        card.addView(duaBox, new FrameLayout.LayoutParams(-1, -2));
        card.addOnLayoutChangeListener((v, l, tp, rt, b, ol, ot, or, ob) -> { if (dua != null && b - tp != ob - ot) card.post(this::place); });   // its height is known: its place from it
        duaOk.setOnClickListener(v -> press(0));
        duaSound.setOnClickListener(v -> press(1));

        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(380), -2, Dir.start() | Gravity.TOP);
        p.setMarginStart(dp(60));
        p.topMargin = dp(60);
        root.addView(card, p);
    }

    /** where the home's clock column ends (window px; -1: not known), and the big clock's digits' box while it shows (null: none) */
    interface Under { int bottom(); int[] bigClock(); int floor(); }   // floor: the apps row's top (window px; -1: not known)
    private LinearLayout buttons;

    /** the two buttons side by side, or (a narrow card, beside the big clock) one over the other, each the card's width */
    private void stack(boolean narrow) {
        if ((buttons.getOrientation() == LinearLayout.VERTICAL) == narrow) return;
        buttons.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(narrow ? -1 : 0, dp(40), narrow ? 0f : 1f);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(narrow ? -1 : 0, dp(40), narrow ? 0f : 1f);
        if (narrow) b.topMargin = dp(8); else b.setMarginStart(dp(8));
        ok.setLayoutParams(a);
        later.setLayoutParams(b);
    }
    private Under under;
    void under(Under u) { under = u; }

    /**
     * 4.4 beta 4 (the tester, step 37: in «رملي» the card lay over the clock): the card's top is 16 dp under the clock column (the greeting, the
     * weather, the clock, the date and its lines), never above 60 dp; when that would take its bottom off the screen it goes up as far as needed
     */
    private void place() {
        if (dua != null) { placeDua(); return; }
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.getLayoutParams();
        int top = dp(60), y = under == null ? -1 : under.bottom(), width = dp(380);
        if (y > 0) top = Math.max(top, y + dp(16));
        int[] big = under == null ? null : under.bigClock();
        View parent = card.getParent() instanceof View ? (View) card.getParent() : null;
        if (big != null && parent != null && parent.getWidth() > 0) {   // the emulator's shot: under the digits it lay over the apps row
            int side = Dir.rtl() ? parent.getWidth() - big[2] : big[0];   // the room beside the digits on the card's side (its start)
            int room = side - dp(60) - dp(16);
            if (room >= dp(200)) width = Math.min(width, room);   // beside them, under the clock column, as wide as that room allows
            else top = Math.max(top, big[3] + dp(16));   // too narrow there: under the digits
        }
        stack(width < dp(320));   // narrow: «تم» over «ذكّرني بعد ١٠ دقائق», never cut
        if (p.width != width || p.getMarginStart() != dp(60)) { p.width = width; p.setMarginStart(dp(60)); card.setLayoutParams(p); }
        int room = (card.getParent() instanceof View ? ((View) card.getParent()).getHeight() : 0) - card.getHeight() - dp(16);
        if (card.getHeight() > 0 && room > 0) top = Math.min(top, room);
        int floor = under == null ? -1 : under.floor();   // run 32: its bottom touched the focused tile; it ends 8 dp above the apps row when it can
        int above = floor - card.getHeight() - dp(8);     // without going back over the clock column (the bug it fixes)
        if (floor > 0 && card.getHeight() > 0 && above < top && above >= (y > 0 ? y + dp(8) : dp(16))) top = above;
        if (p.topMargin != top) { p.topMargin = top; card.setLayoutParams(p); }
    }

    /** the dua's card: under the clock column, or under the big clock's digits and in the middle of the screen as they are; its bottom 8 dp above the apps */
    private void placeDua() {
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.getLayoutParams();
        View parent = card.getParent() instanceof View ? (View) card.getParent() : null;
        if (parent == null || parent.getWidth() == 0) return;
        int width = Math.min(dp(700), parent.getWidth() - dp(120)), y = under == null ? -1 : under.bottom(), floor = under == null ? -1 : under.floor();
        int[] big = under == null ? null : under.bigClock();
        int start = big != null ? (parent.getWidth() - width) / 2 : dp(60);
        int top = big != null ? Math.max(big[3], y) + dp(16) : Math.max(dp(60), y + dp(16));
        int low = (floor > 0 ? floor - (big != null ? dp(8) : 0) : parent.getHeight() - dp(16)) - card.getHeight();
        if (card.getHeight() > 0) top = Math.max(dp(16), big != null ? low : Math.min(top, low));
        if (p.width != width || p.topMargin != top || p.getMarginStart() != start) { p.width = width; p.topMargin = top; p.setMarginStart(start); card.setLayoutParams(p); }
    }

    /**
     * 4.4 «دعاء الوسيلة»: the dua of this prayer on the card (id: DuaAfter.id), or null when it is not its time. A task's card goes first; put
     * away with any key it does not come back for this prayer. The sound's button only with a recording in the app (DuaSound).
     */
    void dua(String id, String prayer) {
        if (id == null || row != null || DuaAfter.same(id, c.getSharedPreferences("home_nudge", Context.MODE_PRIVATE).getString(SHUT, null))) { if (dua != null) hide(); return; }
        if (DuaAfter.same(id, dua)) return;
        String t = DuaAfter.text(c);
        if (t.isEmpty()) return;
        dua = id;
        focus = 0;
        duaSub.setText(S.t("بعد أذان %s", prayer));
        words.setText(t);
        source.setText(DuaAfter.source());
        duaView(true);
        paint();
        card.setVisibility(View.VISIBLE);
        place();
        card.post(this::place);
    }

    private void duaView(boolean on) {
        box.setVisibility(on ? View.GONE : View.VISIBLE);
        duaBox.setVisibility(on ? View.VISIBLE : View.GONE);
        duaSound.setVisibility(DuaSound.ready(c, DuaSound.WASEELA) ? View.VISIBLE : View.GONE);
        if (on) duaSound.setText(DuaSound.playing() ? S.t("أوقف الصوت") : S.t("شغّل الصوت"));
    }

    private void pressDua(int which) {
        if (which == 1) {
            if (DuaSound.playing()) DuaSound.stop(); else DuaSound.play(c, DuaSound.WASEELA, () -> { if (dua != null) duaView(true); });
            duaView(true);
            return;
        }
        c.getSharedPreferences("home_nudge", Context.MODE_PRIVATE).edit().putString(SHUT, dua).apply();
        hide();
    }

    boolean showing() { return card.getVisibility() == View.VISIBLE; }

    /** the card for what is due now, if there is one (called when the alarm says so and when the home comes back to the front) */
    private boolean reading, readAgain;   // one background read at a time; a refresh asked meanwhile reads once more after it

    /**
     * 4.3.4 QA-3: the tasks and the city's zone come from the screensaver's provider, a cross-process query: read on a thread of its own,
     * then shown on the UI thread (the return to the home and a key on the card never wait on the screensaver's process).
     */
    void refresh() { refresh(false); }

    /** reschedule: the reminders' alarm is set again from the same read's thread (the return to the home: the alarm follows the tasks) */
    void refresh(boolean reschedule) {
        if (reschedule) ReminderScheduler.scheduleSoon();
        if (reading) { readAgain = true; return; }
        reading = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            List<ReminderPlan.Row> rows;
            TimeZone z;
            try {
                rows = ReminderStore.read(app);
                Digits.init(app);   // «0-9» and «ساعة ٢٤» for the card's lines
                z = zone(app);
            } catch (RuntimeException e) {
                rows = new java.util.ArrayList<>();
                z = ZoneFix.tvZone();
            }
            if (ReminderScheduler.takeSoon()) ReminderScheduler.schedule(app);   // asked by the return to the home (refresh(true))
            final List<ReminderPlan.Row> got = rows;
            final TimeZone zone = z;
            card.post(() -> {
                reading = false;
                if (c instanceof android.app.Activity && ((android.app.Activity) c).isDestroyed()) return;
                show(got, zone);
                if (readAgain) { readAgain = false; refresh(); }
            });
        }, "home-reminders").start();
    }

    private void show(List<ReminderPlan.Row> rows, TimeZone zone) {
        long now = System.currentTimeMillis();
        List<ReminderPlan.Row> due = ReminderPlan.showing(rows, now);
        ReminderPlan.Row next = null;
        for (ReminderPlan.Row r : due) if (!shut.contains(ReminderPlan.key(r))) { next = r; break; }
        if (next == null) { if (dua == null) hide(); return; }
        if (dua != null) hide();   // one card at a time: the task's
        if (row == null || row.id != next.id || row.fireAt() != next.fireAt()) {
            row = next;
            focus = 0;
            title.setText(row.text);
            later.setText(ReminderText.snooze(Digits.latin()));
            paint();
            card.setVisibility(View.VISIBLE);
            if (row.sound && chimed.add(ReminderPlan.key(row))) chime();   // once for a card, not again when the home comes back
        }
        sub.setText(ReminderText.when(row, now, zone, Digits.clock24(), Digits.latin()));
        place();
        card.post(this::place);   // again once the card has its height (the bottom of a small screen)
    }

    void hide() {
        row = null;
        if (dua != null) { dua = null; DuaSound.stop(); duaView(false); }
        card.setVisibility(View.GONE);
    }

    /** the keys while the card is up: true when it took the key */
    boolean key(KeyEvent e) {
        int d = keys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), showing());
        if (d == ReminderKeys.PASS) return false;
        if (d == ReminderKeys.OK) press(focus);
        else if (d == ReminderKeys.MOVE) { if (dua == null || duaSound.getVisibility() == View.VISIBLE) { focus = 1 - focus; paint(); } else away(); }   // one button: ◀ ▶ close it, as on the page
        else if (d == ReminderKeys.AWAY) away();
        return true;
    }

    private void press(final int which) {
        if (dua != null) { pressDua(which); return; }
        if (row == null) return;
        ReminderPlan.Row r = row;
        shut.add(ReminderPlan.key(r));
        hide();
        // 4.3.4 QA-3: the task is written to the screensaver's provider and the alarm set again off the UI thread (a key never waits on it);
        // the next card, if two are due, is read after the write
        final Context app = c.getApplicationContext();
        final long id = r.id;
        new Thread(() -> {
            if (which == 0) ReminderStore.done(app, id); else ReminderStore.snooze(app, id, SNOOZE_MIN);
            ReminderScheduler.schedule(app);
            card.post(this::refresh);
        }, "home-reminder-press").start();
    }

    private void away() {
        if (dua != null) { pressDua(0); return; }
        if (row != null) shut.add(ReminderPlan.key(row));
        hide();
        refresh();
    }

    private static TimeZone zone(Context app) {   // off the UI thread (refresh)
        try {
            String[] z = ConfigSnapshot.read(app).cityZone();
            return z == null ? ZoneFix.tvZone() : ZoneFix.zone(ClockZone.valid(z[1]));
        } catch (RuntimeException e) {
            return ZoneFix.tvZone();
        }
    }

    /** the one soft sound of our notices, from any thread (the end of a turn sounds it too: WatchNotice) */
    static void chime() {
        try {
            final android.media.ToneGenerator g = new android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 35);
            g.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 400);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(g::release, 900);
        } catch (RuntimeException ignored) { }
    }

    /** the ring on the button that OK presses; «تم» is the solid green one */
    private void paint() {
        ok.setBackground(fill(0xFF23996B, 8, focus == 0 ? 0xFF1F8A5B : 0xFF23996B, focus == 0 ? 3 : 2));
        later.setBackground(fill(0xFFFFFFFF, 8, focus == 1 ? 0xFF1F8A5B : 0xFFD8DDD9, focus == 1 ? 3 : 2));
        duaOk.setBackground(ring(0xFF23996B, focus == 0));
        duaSound.setBackground(focus == 1 ? ring(0xFFE6F3EC, true) : fill(0xFFFFFFFF, 8, 0xFFD8DDD9, 2));
        duaOk.setPadding(dp(24), 0, dp(24), 0);   // after the background: the ring's insets are not the words' room
        duaSound.setPadding(dp(24), 0, dp(24), 0);
    }

    /** the button OK presses: a dark ring with a light line inside it, seen on the green too (as on the screensaver's card) */
    private android.graphics.drawable.Drawable ring(int color, boolean on) {
        if (!on) return fill(color, 8, 0, 0);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{fill(0xFF0F5C3A, 8, 0, 0),
            new android.graphics.drawable.InsetDrawable(fill(0xFFFFFDFA, 6, 0, 0), dp(3)), new android.graphics.drawable.InsetDrawable(fill(color, 4, 0, 0), dp(5))});
    }

    private TextView button(String label, boolean primary) {
        TextView t = text(16, "Medium", primary ? Color.WHITE : 0xFF1C2420);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        return t;
    }

    private TextView text(float sp, String weight, int color) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        try { t.setTypeface(Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private GradientDrawable fill(int color, float radiusDp, int line, int lineDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (lineDp > 0) g.setStroke(dp(lineDp), line);
        return g;
    }

    private int dp(float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** the one line of the notice over another app */
    static String line(Context c, ReminderPlan.Row r, long now) {
        TimeZone tz;
        try {
            String[] z = ConfigSnapshot.read(c).cityZone();
            tz = z == null ? ZoneFix.tvZone() : ZoneFix.zone(ClockZone.valid(z[1]));
        } catch (RuntimeException e) {
            tz = ZoneFix.tvZone();
        }
        return ReminderText.line(r, now, tz, Digits.clock24(), Digits.latin());
    }
}
