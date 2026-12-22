package sa.urtv.screensaver;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import sa.urtv.screensaver.games.remote.PhoneChoice;
import sa.urtv.screensaver.games.remote.TeamTurns;

/**
 * What the choice games share on the screen («من القارئ؟», «من قالها؟»; docs/GAMES-REMOTE.md): one question, four answers, one of the two engines at a time (PhoneChoice on the phones, TeamTurns on one remote),
 * and the sides (teams or people) with their names, characters and points, which stay when the round goes from one to the other. The question itself, its screens and its keys are the game's own.
 */
abstract class ChoiceActivity extends GameActivity {
    protected TeamTurns turns; protected PhoneChoice game; protected TeamTurnView view; protected GameScore score; protected String[] names = new String[0]; protected int[][] men = new int[0][]; protected boolean people;
    /** the questions of the round; `right`: those someone alone knew */
    protected int right, total;
    /** the button with the focus on a screen of buttons */
    protected int sel;

    /** the cards on the game's ground */
    protected abstract int dark();

    protected final String side(String team) { return team.startsWith("فريق") || team.toLowerCase(java.util.Locale.ROOT).startsWith("team") ? team : S.t("فريق %s", team); }
    protected final void sides(int n) {   // the teams of the TV: their names, three characters each
        String[] t = teamNames(n); names = new String[n]; men = new int[n][]; people = false;
        for (int i = 0; i < n; i++) { names[i] = side(t[i]); men[i] = new int[] {GamePeople.seat(i * 3), GamePeople.seat(i * 3 + 1), GamePeople.seat(i * 3 + 2)}; }
    }
    protected final void toTurns(TeamTurns t) { turns = t; game = null; total = t.total(); view = new TeamTurnView(this, names, men, dark()); }
    protected final void toPhones(PhoneChoice g) {
        game = g; turns = null; view = null; total = g.total;
        if (g.teams > 0) for (int s = 0; s < g.sides; s++) { int k = 0; for (int t : g.team) if (t == s) k++; men[s] = new int[k]; k = 0; for (int p = 0; p < g.players; p++) if (g.team[p] == s) men[s][k++] = phones.room.look(p); }
    }
    protected final boolean alone() { return names.length == 1; }
    @Override protected String placeFor(int i) { return names.length < 2 ? null : names[i % names.length]; }
    protected final boolean onPhones() { return game != null && phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    protected final boolean everyoneIn() { int n = 0; for (int p = 0; p < game.players; p++) { if (game.answered(p)) n++; else if (phones.room.connected(p)) return false; } return n > 0; }

    // ---------------------------------------------------------------- drawing

    /** the game's colour, the woven band over it, quiet stars: the approved pictures; the simple look is the colour alone */
    protected final void ground(int flat, int top, int low) {
        onGround(flat); root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, low}));
        View stars = scene.weave("stars", 150), band = scene.weave("sadu", 60);
        if (stars != null) { stars.setAlpha(.09f); root.addView(stars, new FrameLayout.LayoutParams(-1, -1)); }
        if (band != null) root.addView(band, at(-1, 60, 0, 0));
    }
    protected final TextView line(String s, float size, int colour, boolean heavy, float w, float h, float x, float y) { TextView v = oneLine(centered(s, fitLine(s, size, w), colour, heavy), w); root.addView(v, scene.box(w, h, x, y)); return v; }
    /** «السؤال ٣ من ١٠», in the corner */
    protected final void badge(String s) {
        TextView v = centered(s, 40, GameLook.WORD, true); v.setSingleLine(true); v.setBackground(round(GameLook.GOLD, 22)); v.setPadding(px(30), 0, px(30), px(8));
        FrameLayout.LayoutParams p = atEnd(10, 76, 96, 104); p.width = -2; root.addView(v, p);
    }
    /** the two teams under the tent: who sits in which, from the moment they come in */
    protected final void legend() {
        String[] t = teamNames(2); int[] in = phones.room.sitting(); float w = scene.on() ? 560 : 475, y = scene.on() ? 954 : 986;
        for (int s = 0; s < 2; s++) {
            StringBuilder b = new StringBuilder(); for (int i = s; i < in.length; i += 2) b.append(b.length() == 0 ? "" : en ? ", " : "، ").append(phones.room.name(in[i]));
            String all = side(t[s]) + (b.length() == 0 ? "" : ": " + b); boolean one = measure(all, 30) <= w - 40; TextView v = centered(all, one ? fitLine(all, 36, w - 40) : 26, GameLook.WORD, true); v.setMaxLines(one ? 1 : 2); v.setEllipsize(android.text.TextUtils.TruncateAt.END); v.setLineSpacing(0, .92f); float h = one ? 72 : 92; v.setBackground(round(s == 0 ? GameLook.GOLD : GameLook.CARD, 20)); v.setPadding(px(16), 0, px(16), px(6));
            root.addView(v, scene.box(w, h, (scene.on() ? 1240 : 1080) - w - s * (w + 20), y - (h - 72)));
        }
    }

    protected final void two(String a, String b, float y) {
        root.addView(pill(a, fitLine(a, 46, 300), sel == 0 || b == null, true), scene.box(380, 112, b == null ? 770 : 970, y));
        if (b != null) root.addView(pill(b, fitLine(b, 46, 300), sel == 1, false), scene.box(380, 112, 570, y));
    }
    /** who plays, at the foot: the two teams on their cards, or everyone with their name; a name turns saffron when its phone has answered, and on the answer when it was right */
    protected final void everyone(float y, boolean show) {
        if (game.teams > 0) {
            int n = game.sides; float gap = 40, w = (1728 - (n - 1) * gap) / n, h = 276;
            for (int s = 0; s < n; s++) {
                float x = 1824 - w - s * (w + gap); boolean won = show && game.gained[s] > 0; String pts = TeamTurnView.points(this, score.points[s]);
                if (scene.on()) {
                    FrameLayout card = new FrameLayout(this); card.setBackground(round(dark(), 40)); root.addView(card, scene.box(w, h, x, y));
                    int k = men[s].length; float mw = Math.min(150, (w - 40) / Math.max(1, k) - 8); for (int i = 0; i < k; i++) scene.manBehind(men[s][i], GamePeople.CALM, x + w / 2 + (k * (mw + 8)) / 2 - (i + 1) * (mw + 8) + 4, y + 14 + (150 - mw) * .8f, mw, y + h - 88, GameScene.STILL);
                }
                FrameLayout foot = new FrameLayout(this); GradientDrawable g = round(won ? GameLook.GOLD : GameLook.CARD, 0); float r = px(40); boolean f = scene.on(); g.setCornerRadii(new float[] {f ? 0 : r, f ? 0 : r, f ? 0 : r, f ? 0 : r, r, r, r, r}); foot.setBackground(g); float fh = f ? 92 : 170, fy = f ? y + h - 92 : y + 50;
                root.addView(foot, scene.box(w, fh, x, fy)); foot.setContentDescription(names[s] + ": " + pts);
                float pw = Math.min(260, w * .38f); TextView nm = nameIn(names[s], f ? 44 : 60, w - pw - 70, GameLook.WORD); root.addView(nm, scene.box(w - pw - 50, fh, x + pw + 30, fy - 4));
                TextView pt = centered(pts, fitLine(pts, 36, pw - 40), GameLook.WORD, true); pt.setSingleLine(true); pt.setBackground(round(won ? GameLook.CARD : GameLook.GOLD, 18)); pt.setPadding(px(12), 0, px(12), px(6)); root.addView(pt, scene.box(pw, 62, x + 24, fy + (fh - 62) / 2));
            }
            return;
        }
        int n = game.players, rows = n > 5 ? 2 : 1, cols = (n + rows - 1) / rows; float cw = Math.min(400, 1728f / cols), ch = 280f / rows;
        for (int i = 0; i < n; i++) {
            int c = i % cols, r = i / cols, in = Math.min(cols, n - r * cols); float x = 960 + (in / 2f - c - 1) * cw, top = y + r * ch; boolean on = show ? game.gained[i] > 0 : game.answered(i);
            String name = show && game.gained[i] > 0 ? names[i] + " +" + num(game.gained[i]) : names[i];
            if (scene.on() && rows == 1) { float mw = 150; scene.man(men[i][0], GamePeople.CALM, x + (cw - mw) / 2, top, mw, GameScene.STILL); TextView p = plate(name, 40, on, cw - 24); root.addView(p, scene.box(cw - 24, 78, x + 12, top + 176)); }
            else if (scene.on()) { float mw = 96; scene.man(men[i][0], GamePeople.CALM, x + cw - mw - 4, top + 4, mw, GameScene.STILL); TextView p = plate(name, 34, on, cw - mw - 20); root.addView(p, scene.box(cw - mw - 20, 72, x + 8, top + 38)); }
            else { float h = rows == 1 ? 150 : 110; TextView t = tag(clip(name, fitLine(name, 48, cw - 60), cw - 60), fitLine(name, 48, cw - 60), on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x24), on ? GameLook.WORD : GameLook.WHITE, h); root.addView(t, scene.box(cw - 24, h, x + 12, top + 10)); }
        }
    }

    /** the end, over the game's ground: the scores of the sides, or what someone alone knew and their best (`face`: their character's) */
    protected final void endScreen(boolean newBest, int best, char face) {
        if (!alone()) {
            int[] first = score.ranked(), who = new int[names.length]; for (int i = 0; i < who.length; i++) who[i] = men[i].length > 0 ? men[i][0] : GamePeople.seat(i);
            scores(S.t("خلصت اللعبة"), score.nobody() ? S.t("لا فائز هذه المرة") : score.tie() ? S.t("تعادل في المركز الأول") : TeamTurnView.to("الفوز لـ %s", names[first[0]]), score, names, who, false, sel);
        } else {
            moment(S.t("عرفت"), S.t("%s من %s", num(right), num(total)), newBest ? S.t("هذي أفضل نتيجة لك") : S.t("أفضل نتيجة لك: %s من %s", num(best), num(total)), men[0][0], face, null);
            String[] l = endLabels(); float bw = scene.on() ? 366 : 560; for (int i = 0; i < l.length; i++) root.addView(pill(l[i], fitLine(l[i], 42, bw - 60), sel == i, i == 0), at(bw, 108, 96 + i * (bw + 16), 838));
        }
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
}
