package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What the party games with rounds share (docs/GAMES-LOOK.md): «واحد يكذب», «مين كتبها؟», «ارسم وخمّن», «على جبيني»: the clock of a screen, the people in a row and the keys of the end.
 * The rules are each game's own class (no Android), and so are its screens.
 */
abstract class PartyActivity extends GameActivity {
    protected GameChips chips; protected GameScore score; protected String[] names = new String[0]; protected int[][] who = new int[0][]; protected int sel; protected TimeBar bar;
    protected final Random rnd = new Random(); private long phaseAt, pausedAt; private final AnswerClock answers = new AnswerClock();

    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    /** a new turn, question or answer: a card on the table */
    protected final void turned() { effect(GameSounds.FLIP, .5f, 0); }
    /** an answer or a vote came in from a phone */
    protected final void came() { effect(GameSounds.TAP, .4f, 0); }
    protected final boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    protected final String[] onOff() { return new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}; }
    protected final String[] nums(int[] v) { String[] s = new String[v.length]; for (int i = 0; i < s.length; i++) s[i] = num(v[i]); return s; }
    protected final String[] seconds(int[] v) { String[] s = new String[v.length]; for (int i = 0; i < s.length; i++) s[i] = v[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(v[i])); return s; }

    /** a new screen: its time starts now */
    protected final void mark() { phaseAt = System.currentTimeMillis(); answers.start(phaseAt); sel = 0; }
    /** how long this screen has been up; it stands still while the pause card is open */
    protected final long age() { return (pausedAt != 0 ? pausedAt : System.currentTimeMillis()) - phaseAt; }
    /** how long player `p` took for what their phone sent: by the press, not by when the TV read it */
    protected final long tookOf(int p) { return answers.elapsed(phones.room.repliedAt(p)); }
    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) answers.pause(now); else answers.resume(now); if (paused) pausedAt = now; else if (pausedAt != 0) { phaseAt += now - pausedAt; pausedAt = 0; } }
    /** the time of this screen stood still for `ms` (somebody was answering aloud) */
    protected final void stood(long ms) { phaseAt += Math.max(0, ms); }
    /** nobody waits for player `p`: their phone has left the room */
    protected final boolean away(int p) { return onPhones() && p < phones.room.count() && phones.room.left(p); }

    /** the keys of the end: play again, change the settings, out */
    protected final void keyEnd(boolean back, boolean ok, int dx, Runnable again, Runnable settings) {
        if (back) { finish(); return; }
        int v = keyButtons(sel, 3, ok, dx);
        if (v >= 0) { if (v != sel) { sel = v; redraw(); } } else if (v == -1) again.run(); else if (v == -2) { closePhones(); settings.run(); } else finish();
    }

    // ---------------------------------------------------------------- for the moving «طريقة اللعب»: what every party game puts aside while a round for show is drawn (howtoPose)

    private long showAge;
    /** three people (or `people`), no points yet and a screen that has been up for `age`; the answer puts everything back */
    protected final Runnable aside(long age) { return aside(age, 3); }
    protected final Runnable aside(long age, int people) {
        final String[] n = names; final int[][] w = who; final GameScore sc = score; final long at = phaseAt, p = pausedAt; final int k = sel;
        names = showNames(people); who = GamePeople.cast(null, people, 1); score = new GameScore(people); sel = 0; pausedAt = 0; phaseAt = System.currentTimeMillis() - age; showAge = age;
        return () -> { names = n; who = w; score = sc; phaseAt = at; pausedAt = p; sel = k; };
    }
    /** the bar of a show goes on between two beats */
    protected final void showBar(long total, long ms) { if (bar != null) bar.set(Math.max(0, total - showAge - ms)); }

    // ---------------------------------------------------------------- the pieces

    /** the line at the top of a round's screen, and a smaller one at its end side */
    protected final void head(String big, String small) {
        float w = small == null ? 1728 : 1180; root.addView(text(big, fitLine(big, 66, w), GameLook.LAMP, true), at(w, 104, 96, 84));
        if (small != null) { TextView t = text(small, fitLine(small, 44, 520), GameLook.WHITE, false); t.setGravity(Gravity.CENTER_VERTICAL | Gravity.END); t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); t.setSingleLine(true); root.addView(t, atEnd(530, 80, 96, 96)); }
    }
    /** the time of a screen as a bar (`x` from the left): it only shows the time, `onTick` says when it is over */
    protected final void time(float x, float w, float y, long total) { if (total > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, x, y), GameLook.soft(GameLook.WORD, 0x66), total); bar.set(Math.max(0, total - age())); } }
    protected final String join(List<Integer> ps) { StringBuilder b = new StringBuilder(); for (int p : ps) b.append(b.length() > 0 ? S.sep() : "").append(names[p]); return b.toString(); }

    /**
     * People side by side with their names, the first at the start side of a room `room` wide that begins `x` from the start edge: the characters (`w` wide at most) stand on `y`, the names under
     * them. `lit`: whose name is saffron; `dim`: who is faint; `over`: a line over each head; each may be null. The simple look has the names alone, in their colours.
     */
    protected final void people(int[] ps, float x, float room, float y, float w, char face, Who lit, Who dim, String[] over) {
        int n = ps.length; float each = room / n, mw = Math.min(w, each - 14), nw = Math.min(each - 14, 420); boolean big = mw >= 180, full = scene.on(); float ph = full ? big ? 84 : 58 : big ? 150 : 84, size = full ? big ? 48 : 34 : big ? 64 : 40, top = full ? y + ph - 18 - mw * 1.11f : y;
        for (int k = 0; k < n; k++) {
            int p = ps[k]; boolean on = lit != null && lit.test(p), off = dim != null && dim.test(p); float at = x + each * (k + .5f), left = 1920 - at;
            View m = scene.man(who[p][0], face, left - mw / 2, top, mw, big ? GameScene.BOB : GameScene.STILL);
            TextView t = full ? plate(names[p], size, on, nw) : tag(clip(names[p], size, nw - 40), fitLine(clip(names[p], size, nw - 40), size, nw - 40), on ? GameLook.GOLD : playerColour(p), GameLook.WORD, ph);
            root.addView(t, scene.box(nw, ph, left - nw / 2, y));
            if (over != null && over[p] != null) root.addView(centered(over[p], fitLine(over[p], 46, each - 10), GameLook.WHITE, true), scene.box(each - 8, 66, left - each / 2 + 4, top - 66));
            if (off) { if (m == null) t.setAlpha(.55f); else m.setAlpha(.4f); }
        }
    }
    /** is it so for player p? (Android 5 has no java.util.function, R-1260) */
    protected interface Who { boolean test(int p); }
    protected final int[] all() { int[] v = new int[names.length]; for (int i = 0; i < v.length; i++) v[i] = i; return v; }
    /** everyone in one row over the line of keys: faint until `in` says they are done */
    protected final void row(Who in) { float room = Math.min(1728, names.length * 260); people(all(), 960 - room / 2, room, scene.on() ? 896 : 866, 124, GamePeople.CALM, in, p -> !in.test(p), null); }
    /** the same row on a page that has the room: the characters large, their names readable from the sofa; ten people go back to the small one */
    protected final void bigRow(Who in) {
        int n = names.length; float room = Math.min(1728, n * 340); boolean big = Math.min(200, room / n - 14) >= 180;
        people(all(), 960 - room / 2, room, scene.on() ? big ? 872 : 896 : big ? 800 : 866, big ? 200 : 158, GamePeople.CALM, in, p -> !in.test(p), null);
    }
    /** the points after a round, with what each has just won */
    protected final void points(String big, String small) { gameGround(); int[] v = new int[who.length]; for (int i = 0; i < v.length; i++) v[i] = who[i][0]; scores(big, small, score, names, v, true, -1); }

    // ---------------------------------------------------------------- a drawing («ارسم وخمّن» and the engine's «draw»)

    protected Board board;
    /** the drawing: the strokes of the drawer's card, scaled from the phone's 0 to 1000 to the board (a square, as on the phone) */
    static final class Board extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private List<int[]> strokes = new ArrayList<>();
        Board(Context c) { super(c); pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); }
        void set(List<int[]> s) { strokes = s; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            pen.setColor(GameLook.WORD); pen.setStrokeWidth(Math.max(4f, getWidth() / 90f));
            float sx = getWidth() / 1000f, sy = getHeight() / 1000f;
            for (int[] st : strokes) {
                if (st.length < 2) continue;
                Path p = new Path(); p.moveTo(st[0] * sx, st[1] * sy);
                if (st.length == 2) p.lineTo(st[0] * sx + 0.1f, st[1] * sy);
                for (int i = 2; i + 1 < st.length; i += 2) p.lineTo(st[i] * sx, st[i + 1] * sy);
                c.drawPath(p, pen);
            }
        }
    }
    protected static final float PAPER = 868, LEFT = 96, ROOM = 820;
    /** the paper with the drawing at the end side; what is said and who plays at the start side */
    protected final void paper(List<int[]> ink) {
        gameGround(); FrameLayout f = new FrameLayout(this); f.setBackground(scene.on() ? raised(GameLook.CARD, 36, 12) : round(GameLook.CARD, 36));
        board = new Board(this); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(PAPER - 40), px(PAPER - 40)); p.setMargins(px(20), px(14), px(20), 0); f.addView(board, p); board.set(ink); root.addView(f, atEnd(PAPER, PAPER, 96, 84));
    }
    /** who draws now, on the block of whose turn it is, and what the others do */
    protected final void drawer(int d) { speaks(S.t("الرسم عند"), names[d], who[d][0], GamePeople.THINK, playerColour(d), 1920 - LEFT - ROOM, 84, ROOM, 226); line(S.t("خمّنوا من جوالاتكم"), 58, GameLook.WHITE, 372, 90); }
    /** the ones who guess what `drawer` draws, in one row or two; saffron when they have the word */
    protected final void guessers(int drawer, Who right, String[] over) {
        List<Integer> v = new ArrayList<>(); for (int p = 0; p < names.length; p++) if (p != drawer) v.add(p);
        int n = v.size(), first = n > 5 ? (n + 1) / 2 : n; int[] a = new int[first], b = new int[n - first]; for (int i = 0; i < n; i++) if (i < first) a[i] = v.get(i); else b[i - first] = v.get(i);
        boolean two = b.length > 0, full = scene.on(); float room = two ? ROOM : Math.min(ROOM, n * 260), y = two ? full ? 676 : 700 : full ? 800 : 760;
        people(a, LEFT + (ROOM - room) / 2, room, y, two ? 118 : 176, GamePeople.THINK, right, this::away, two ? null : over); if (two) people(b, LEFT, ROOM, full ? 842 : 820, 118, GamePeople.THINK, right, this::away, null);   // two rows have no room for a line over the heads: the points are on the next screen
    }
    /** a line over the start side */
    protected final void line(String s, float size, int colour, float y, float h) { root.addView(centered(s, fitLine(s, size, ROOM), colour, true), at(ROOM, h, LEFT, y)); }
}
