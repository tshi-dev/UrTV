package sa.urtv.screensaver;

import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import sa.urtv.screensaver.games.remote.TeamTurns;

/**
 * A choice game on one remote, drawn (docs/GAMES-REMOTE.md; the approved pictures are «بدون جوالات» and the game's own): the sides stand at the two edges with their characters, the one whose question it is lit in
 * saffron with a white ring, the others dim; between them whose question it is, the game's own middle (a sentence, a verse being heard), the four options, and an extra button under them when the game has one.
 * The rules are games/remote/TeamTurns; a game keeps one of each, draws its ground, then calls `ask` or `answer`, and hands its keys to `keyAsk` / `keyAnswer`. From one side («لحالي») to ten (people who played on
 * their phones and go on with the remote).
 */
final class TeamTurnView {
    /** the middle of the screen, free for the game: from MID_X, MID_W wide; the game's own piece stands between TOP and FOOT */
    static final float MID_X = GameActivity.MID_X, MID_W = GameActivity.MID_W, TOP = 236, FOOT = 452;
    static final int NONE = 0, MOVED = 1, CONFIRMED = 2, EXTRA = 3, NEXT = 4;
    private static final int DARK = GameLook.GREEN_DEEP;
    private final GameActivity a; private final String[] names; private final int[][] men; private final int dark;
    /** the option (or the button) with the focus; `count` options, then the extra button */
    int sel;
    /** how much further down the line and the options stand, for a game whose own piece needs the room */
    float low;

    /** `men[i]`: the characters of side i (GamePeople.look); `dark`: the ground of a dim side and of an option, 0 for the green games' */
    TeamTurnView(GameActivity a, String[] names, int[][] men, int dark) { this.a = a; this.names = names; this.men = men; this.dark = dark == 0 ? DARK : dark; }

    /** «السؤال لـ %s» with a side's name; «لـ فريق النخيل» is written «لفريق النخيل», «لـ الصقور» «للصقور» */
    static String to(String words, String name) { String s = S.tv(words, name); return S.en() ? s : s.replace("لـ فريق", "لفريق").replace("لـ الل", "لل").replace("لـ ال", "لل"); }

    /** the sides at the edges (GameActivity.sides), the one whose question it is lit */
    private void sides(TeamTurns t) { String[] p = new String[t.sides]; for (int i = 0; i < p.length; i++) p[i] = a.pointsWord(t.score[i]); a.sides(names, p, men, t.turn, GamePeople.CALM); }
    /** the same line on the solid block of whose turn it is (GameActivity.speaks); someone alone has no turns. A calm face always: these games ask about a verse or a person's words */
    private void whose(TeamTurns t, String s) { if (t.sides == 1) head(s); else a.speaks("", s, men[t.turn].length > 0 ? men[t.turn][0] : GamePeople.seat(t.turn), GamePeople.CALM, a.playerColour(t.turn), MID_X, 86, MID_W, 134); }
    /** the line over the middle: whose question it is, or how it went */
    void head(String s) { TextView v = a.centered(s, a.fitLine(s, 78, MID_W), GameLook.LAMP, true); v.setSingleLine(true); a.root.addView(v, a.scene.box(MID_W, 122, MID_X, 96)); }

    /**
     * The question: the sides, whose it is, the options with the focus and the mark, one short line that says what to do now (`line`), and a button under the options (`extra`, null: none).
     * The caller draws its own piece between TOP and FOOT.
     */
    void ask(TeamTurns t, String head, String[] options, String line, String extra) {
        sides(t); whose(t, head);
        TextView l = a.centered(line, a.fitLine(line, 44, MID_W), GameLook.WHITE, false); l.setSingleLine(true); a.root.addView(l, a.scene.box(MID_W, 64, MID_X, FOOT + 10 + low));
        for (int i = 0; i < options.length; i++) option(options[i], sel == i, t.marked == i, t.locked() && t.marked != i, MID_X + (i % 2 == 0 ? 546 : 0), 538 + low + i / 2 * 156);
        if (extra != null) a.root.addView(a.pill(extra, a.fitLine(extra, 42, 440), sel == options.length, false), a.scene.box(522, 104, MID_X + 273, 852 + low));
    }
    private void option(String s, boolean focus, boolean on, boolean faint, float x, float y) {
        boolean two = a.measure(s, 38) > 452 && s.indexOf(' ') > 0;   // a long name takes two lines before it gets small
        TextView v = a.centered(s, two ? 40 : a.fitLine(s, 50, 452), on ? GameLook.WORD : GameLook.WHITE, true); if (two) { v.setMaxLines(2); v.setLineSpacing(0, .88f); } else v.setSingleLine(true); v.setPadding(a.px(20), 0, a.px(20), a.px(6));
        GradientDrawable in = a.round(on ? GameLook.GOLD : dark, 26);
        if (focus) { LayerDrawable d = new LayerDrawable(new android.graphics.drawable.Drawable[] {a.round(GameLook.WHITE, 36), a.round(GameLook.WORD, 30), in}); d.setLayerInset(1, a.px(8), a.px(8), a.px(8), a.px(8)); d.setLayerInset(2, a.px(13), a.px(13), a.px(13), a.px(13)); v.setBackground(d); }
        else v.setBackground(new android.graphics.drawable.InsetDrawable(in, a.px(13)));
        if (faint) v.setAlpha(.5f);
        a.root.addView(v, a.scene.box(536, 150, x - 7, y));
    }
    /** the keys of the question: arrows over the two columns, down to the extra button; OK marks, then confirms. The caller redraws on anything but NONE. */
    int keyAsk(TeamTurns t, int count, boolean extra, boolean ok, int dx, int dy) {
        if (sel > count || (sel == count && !extra)) sel = 0;
        if (ok) return sel == count ? EXTRA : t.press(sel) ? CONFIRMED : t.locked() ? NONE : MOVED;
        int to = sel;
        if (sel == count) { if (dy < 0) to = Math.max(0, count - 2); }
        else if (dx != 0) { int c = sel % 2 + dx; if (c >= 0 && c < 2 && sel / 2 * 2 + c < count) to = sel / 2 * 2 + c; }
        else if (dy > 0) to = sel + 2 < count ? sel + 2 : extra ? count : sel;
        else if (dy < 0 && sel >= 2) to = sel - 2;
        if (to == sel) return NONE;
        sel = to; return MOVED;
    }

    /** the answer: how it went, the right one large in saffron, a line under it, whose question is next, and the two buttons («كمّل» and the extra one, null: none) */
    void answer(TeamTurns t, String head, String right, String note, String next, String go, String extra) {
        sides(t); whose(t, head);
        FrameLayout f = new FrameLayout(a); f.setBackground(a.round(GameLook.GOLD, 40)); TextView v = a.centered(right, a.fitSize(right, 100, MID_W - 80, 190, 1), GameLook.WORD, true); v.setMaxLines(1); f.addView(v, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); a.root.addView(f, a.scene.box(MID_W, 210, MID_X, 262));
        if (note != null) { TextView s = a.oneLine(a.centered(note, a.fitLine(note, 56, MID_W), GameLook.LAMP, false), MID_W); a.root.addView(s, a.scene.box(MID_W, 84, MID_X, 496)); }
        if (next != null) { TextView s = a.oneLine(a.centered(next, a.fitLine(next, 48, MID_W), GameLook.WHITE, false), MID_W); a.root.addView(s, a.scene.box(MID_W, 76, MID_X, 610)); }
        a.root.addView(a.pill(go, a.fitLine(go, 48, 400), sel == 0, true), a.scene.box(470, 126, MID_X + (extra == null ? 299 : 546), 744));
        if (extra != null) a.root.addView(a.pill(extra, a.fitLine(extra, 48, 400), sel == 1, false), a.scene.box(470, 126, MID_X + 52, 744));
    }
    int keyAnswer(boolean extra, boolean ok, int dx, int dy) {
        if (sel > 1 || (sel == 1 && !extra)) sel = 0;
        if (ok) return sel == 0 ? NEXT : EXTRA;
        int d = dx != 0 ? dx : dy, to = Math.max(0, Math.min(extra ? 1 : 0, sel + d));
        if (to == sel) return NONE;
        sel = to; return MOVED;
    }
}
