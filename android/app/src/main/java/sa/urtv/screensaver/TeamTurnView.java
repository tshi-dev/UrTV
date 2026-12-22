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
    static final float MID_X = 426, MID_W = 1068, TOP = 236, FOOT = 452;
    static final int NONE = 0, MOVED = 1, CONFIRMED = 2, EXTRA = 3, NEXT = 4;
    private static final int DARK = GameLook.GREEN_DEEP;
    private final GameActivity a; private final String[] names; private final int[][] men; private final int dark;
    /** the option (or the button) with the focus; `count` options, then the extra button */
    int sel;

    /** `men[i]`: the characters of side i (GamePeople.look); `dark`: the ground of a dim side and of an option, 0 for the green games' */
    TeamTurnView(GameActivity a, String[] names, int[][] men, int dark) { this.a = a; this.names = names; this.men = men; this.dark = dark == 0 ? DARK : dark; }

    /** «نقطة», «نقطتين», «٣ نقاط» */
    static String points(GameActivity a, int n) { return n == 1 ? S.t("نقطة وحدة") : n == 2 ? S.t("نقطتين") : n >= 3 && n <= 10 ? S.t("%s نقاط", a.num(n)) : S.t("%s نقطة", a.num(n)); }

    /** «السؤال لـ %s» with a side's name; «لـ فريق النخيل» is written «لفريق النخيل» */
    static String to(String words, String name) { String s = S.tv(words, name); return S.en() ? s : s.replace("لـ فريق", "لفريق"); }

    /** the sides at the edges: the first on the right in Arabic, then left, right, left */
    void sides(TeamTurns t) {
        int n = t.sides, rows = (n + 1) / 2; float gap = 18, h = (836 - (rows - 1) * gap) / rows;
        for (int i = 0; i < n; i++) side(i, i == t.turn, t.score[i], i % 2 == 0 ? 1534 : 96, 104 + i / 2 * (h + gap), 290, h, rows);
    }
    private void side(int i, boolean lit, int points, float x, float y, float w, float h, int rows) {
        GameScene scene = a.scene; int words = lit ? GameLook.WORD : GameLook.WHITE; float dim = lit ? 1f : .55f;
        View box = new View(a);
        if (lit) { LayerDrawable d = new LayerDrawable(new android.graphics.drawable.Drawable[] {a.round(GameLook.WHITE, 44), a.round(GameLook.GOLD, 36)}); d.setLayerInset(1, a.px(8), a.px(8), a.px(8), a.px(8)); box.setBackground(d); }
        else box.setBackground(a.round(GameLook.soft(dark, 0xB0), 40));
        box.setContentDescription(names[i] + ": " + points(a, points));
        a.root.addView(box, scene.box(w, h, x, y));
        float words1 = rows > 3 ? 40 : 46, low = rows > 2 ? h * .52f : 136, room = h - low; int[] m = i < men.length ? men[i] : new int[0];
        if (scene.on() && rows < 3 && m.length > 0) {
            if (rows == 1) { int k = Math.min(3, m.length); float mw = k == 1 ? 230 : k == 2 ? 200 : 150, step = Math.min(room / k, mw * 1.3f), top = y + 22 + (room - 22 - step * k) / 2; for (int j = 0; j < k; j++) fade(scene.man(m[j], GamePeople.CALM, x + (w - mw) / 2, top + j * step, mw * .94f, GameScene.STILL), dim); }
            else { int k = Math.min(2, m.length); float mw = k == 1 ? 180 : 128; for (int j = 0; j < k; j++) fade(scene.man(m[j], GamePeople.CALM, x + w / 2 - (k * mw) / 2 + (k - 1 - j) * mw, y + 24 + (room - 24 - mw * 1.28f) / 2, mw * .94f, GameScene.STILL), dim); }
        } else { low = Math.min(h, rows > 2 ? h : 200); room = (h - low) / 2; }
        float nh = low * .54f, ph = low * .46f, top = y + room + (low - nh - ph) / 2 - 4;
        TextView nm = a.nameIn(names[i], words1, w - 40, words); nm.setAlpha(lit ? 1f : .8f); a.root.addView(nm, scene.box(w - 24, nh + 12, x + 12, top - 6));
        String p = points(a, points); TextView pt = a.centered(p, a.fitLine(p, 38, w - 50), words, false); pt.setSingleLine(true); pt.setAlpha(lit ? 1f : .8f); a.root.addView(pt, scene.box(w - 24, ph, x + 12, top + nh - 4));
    }
    private static void fade(View v, float k) { if (v != null) v.setAlpha(k); }
    /** the line over the middle: whose question it is, or how it went */
    void head(String s) { TextView v = a.centered(s, a.fitLine(s, 78, MID_W), GameLook.LAMP, true); v.setSingleLine(true); a.root.addView(v, a.scene.box(MID_W, 122, MID_X, 96)); }

    /**
     * The question: the sides, whose it is, the options with the focus and the mark, one short line that says what to do now (`line`), and a button under the options (`extra`, null: none).
     * The caller draws its own piece between TOP and FOOT.
     */
    void ask(TeamTurns t, String head, String[] options, String line, String extra) {
        sides(t); head(head);
        TextView l = a.centered(line, a.fitLine(line, 44, MID_W), GameLook.WHITE, false); l.setSingleLine(true); a.root.addView(l, a.scene.box(MID_W, 64, MID_X, FOOT + 10));
        for (int i = 0; i < options.length; i++) option(options[i], sel == i, t.marked == i, t.locked() && t.marked != i, MID_X + (i % 2 == 0 ? 546 : 0), 538 + i / 2 * 156);
        if (extra != null) a.root.addView(a.pill(extra, a.fitLine(extra, 42, 440), sel == options.length, false), a.scene.box(522, 104, MID_X + 273, 852));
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
        sides(t); head(head);
        FrameLayout f = new FrameLayout(a); f.setBackground(a.round(GameLook.GOLD, 40)); TextView v = a.centered(right, a.fitSize(right, 100, MID_W - 80, 190, 1), GameLook.WORD, true); v.setMaxLines(1); f.addView(v, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); a.root.addView(f, a.scene.box(MID_W, 210, MID_X, 262));
        if (note != null) { TextView s = a.centered(note, a.fitLine(note, 56, MID_W), GameLook.LAMP, false); s.setSingleLine(true); a.root.addView(s, a.scene.box(MID_W, 84, MID_X, 496)); }
        if (next != null) { TextView s = a.centered(next, a.fitLine(next, 48, MID_W), GameLook.WHITE, false); s.setSingleLine(true); a.root.addView(s, a.scene.box(MID_W, 76, MID_X, 610)); }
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
