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
    /** the questions of the round; `right`: those someone alone knew; `before`: those that were over when the remote took over from the phones (its own count starts at 0) */
    protected int right, total, before;
    /** someone alone: their best result, for the end */
    private String more;
    /** the button with the focus on a screen of buttons */
    protected int sel;

    /** the cards on the game's ground */
    protected abstract int dark();

    @Override protected int inSide(int n) { return 3; }
    protected final void sides(int n) {   // the teams of the TV: their names, three characters each
        int[][] own = GamePeople.cast(chosenFaces("teams"), n, 3); String[] t = teamNames(n); names = new String[n]; men = new int[n][]; people = false;
        for (int i = 0; i < n; i++) { names[i] = team(t[i], true); men[i] = own[i]; }
    }
    protected final void toTurns(TeamTurns t, int over) { turns = t; game = null; before = over; total = over + t.total(); view = new TeamTurnView(this, names, men, dark()); }
    protected final void toPhones(PhoneChoice g) {
        game = g; turns = null; view = null; total = g.total;
        if (g.teams > 0) for (int s = 0; s < g.sides; s++) { int k = 0; for (int t : g.team) if (t == s) k++; men[s] = new int[k]; k = 0; for (int p = 0; p < g.players; p++) if (g.team[p] == s) men[s][k++] = phones.room.look(p); }
    }
    /** the question on the screen, counted from 1 over the whole round: the switch between the phones and the remote does not start it again */
    protected final int number() { return Math.min(total, over() + 1); }
    /** how many questions were over before this one */
    protected final int over() { return turns != null ? before + turns.asked : game.index; }
    protected final boolean alone() { return names.length == 1; }
    /** the answers of this question, for the numbers of the home: each phone's own, or of the one who has the remote (a team is nobody) */
    protected final void homeCount(int rightOption) {
        if (turns != null) { if (turns.chosen >= 0 && (people || alone())) homeAnswer(names[turns.turn], "g:" + id(), turns.wasRight()); }
        else for (int p = 0; p < game.players; p++) if (game.answered(p)) homeAnswer(phones.room.name(p), "g:" + id(), game.chosen(p) == rightOption);
    }
    @Override protected String placeFor(int i) { return names.length < 2 ? null : names[i % names.length]; }
    protected final boolean onPhones() { return game != null && phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    protected final boolean everyoneIn() { int n = 0; for (int p = 0; p < game.players; p++) { if (game.answered(p)) n++; else if (phones.room.connected(p)) return false; } return n > 0; }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    /** the game puts the question for show number `nth` (HowToShow.question) and its own screen in its fields: 0 it is asked, 1 its answer, 2 the end; its `put` puts them back */
    protected abstract void showScreen(int what, int nth, HowToScript s);
    protected abstract Runnable keepScreen();
    @Override protected int[][] howtoRemote() { return HowToScript.TURNS; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        TeamTurns t = turns; PhoneChoice g = game; TeamTurnView vw = view; GameScore sc = score; String[] n = names; int[][] m = men; boolean p = people; int r = right, to = total, be = before, k = sel, b = s.beat; String mo = more; Runnable put = keepScreen();
        try {
            sel = right = 0; more = null; int what = s.step < 2 ? 0 : b == 0 ? 1 : 2;
            if (s.way.equals(HowToScript.PHONES)) {
                names = new String[] {S.t("سارة"), S.t("فهد"), S.t("نورة")}; int[][] own = cast(3, false); men = new int[3][]; for (int i = 0; i < 3; i++) men[i] = new int[] {own[i][0]}; people = true; score = new GameScore(3); toPhones(new PhoneChoice(3, 0, 10, null, 0)); game.ask(4, 1, false);
                int in = s.step == 0 ? 0 : s.step == 2 || b == 3 ? 3 : b == 2 ? 1 : 0; for (int i = 0; i < in; i++) game.answer(i, i == 2 ? 0 : 1, i); if (what > 0) { game.reveal(); for (int i = 0; i < 3; i++) score.add(i, game.gained[i]); }
                showScreen(what, 0, s);
            } else {
                sides(2); score = new GameScore(2); toTurns(new TeamTurns(2, 2, new int[] {2, 1}, 0), 0); int nth = s.step == 0 && b == 1 ? 1 : 0; turns.ask(4, 1, false);
                if (s.step == 1) { view.sel = b == 0 ? 0 : 1; if (b >= 2) turns.press(1); if (b == 3) { turns.press(1); what = 1; } } else if (s.step == 2 || nth == 1) { turns.press(1); turns.press(1); if (nth == 1) { turns.next(); turns.ask(4, 0, false); } }
                if (what == 2) { score.add(0, 3); score.add(1, 2); } showScreen(what, nth, s); v.remote(s.step != 1 || b == 0 ? HowToScene.NONE : b == 1 ? HowToScene.NEXT : HowToScene.OK);
            }
            draw();
        } finally { turns = t; game = g; view = vw; score = sc; names = n; men = m; people = p; right = r; total = to; before = be; sel = k; more = mo; put.run(); }
    }

    // ---------------------------------------------------------------- drawing

    protected final TextView line(String s, float size, int colour, boolean heavy, float w, float h, float x, float y) { TextView v = oneLine(centered(s, fitLine(s, size, w), colour, heavy), w); root.addView(v, scene.box(w, h, x, y)); return v; }
    /** «السؤال ٣ من ١٠», in the corner */
    protected final void badge(String s) {
        TextView v = centered(s, 40, GameLook.WORD, true); v.setSingleLine(true); v.setBackground(round(GameLook.GOLD, 22)); v.setPadding(px(30), 0, px(30), px(8));
        FrameLayout.LayoutParams p = atEnd(10, 76, 96, 104); p.width = -2; root.addView(v, p);
    }
    /** the two teams under the tent: who sits in which, from the moment they come in */
    protected final void legend() {
        String[] t = teamNames(2); int[] in = phones.room.sitting(); float w = scene.on() ? 470 : 475, y = 954;   // down to 1026: inside the 5% that some TVs cut; R-1575: in the tent the coffee stands beside them from 1047 on, not under them
        for (int s = 0; s < 2; s++) {
            StringBuilder b = new StringBuilder(); for (int i = s; i < in.length; i += 2) b.append(b.length() == 0 ? "" : en ? ", " : "، ").append(phones.room.name(in[i]));
            String all = team(t[s], true) + (b.length() == 0 ? "" : ": " + b); boolean one = measure(all, 30) <= w - 40; TextView v = centered(all, one ? fitLine(all, 36, w - 40) : 26, GameLook.WORD, true); v.setMaxLines(one ? 1 : 2); v.setEllipsize(android.text.TextUtils.TruncateAt.END); v.setLineSpacing(0, .92f); float h = one ? 72 : 92; v.setBackground(round(s == 0 ? GameLook.GOLD : GameLook.CARD, 20)); v.setPadding(px(16), 0, px(16), px(6));
            root.addView(v, scene.box(w, h, (scene.on() ? 1034 : 1080) - w - s * (w + 20), y - (h - 72)));
        }
    }

    @Override protected boolean lobbyLow() { return lobbyChips().picked("teams") == 1; }
    @Override protected int tagButton() { return 132; }   // the two teams stand under them

    protected final void two(String a, String b, float y) {
        root.addView(pill(a, fitLine(a, 46, 300), sel == 0 || b == null, true), scene.box(380, 112, b == null ? 770 : 970, y));
        if (b != null) root.addView(pill(b, fitLine(b, 46, 300), sel == 1, false), scene.box(380, 112, 570, y));
    }
    /** who plays, at the foot: the two teams on their cards, or everyone with their name; a name turns saffron when its phone has answered, and on the answer when it was right */
    protected final void everyone(float y, boolean show) {
        if (game.teams > 0) {
            int n = game.sides; float gap = 40, w = (1728 - (n - 1) * gap) / n, h = 276;
            for (int s = 0; s < n; s++) {
                float x = 1824 - w - s * (w + gap); boolean won = show && game.gained[s] > 0; String pts = pointsWord(score.points[s]);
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
            String name = show && game.gained[i] > 0 ? names[i] + " \u2066+" + num(game.gained[i]) + "\u2069" : names[i];
            if (scene.on() && rows == 1) { float mw = 150; scene.man(men[i][0], GamePeople.CALM, x + (cw - mw) / 2, top, mw, GameScene.STILL); TextView p = plate(name, 40, on, cw - 24); root.addView(p, scene.box(cw - 24, 78, x + 12, top + 176)); }
            else if (scene.on()) { float mw = 96; scene.man(men[i][0], GamePeople.CALM, x + cw - mw - 4, top + 4, mw, GameScene.STILL); TextView p = plate(name, 34, on, cw - mw - 20); root.addView(p, scene.box(cw - mw - 20, 72, x + 8, top + 38)); }
            else { float h = rows == 1 ? 150 : 110; TextView t = tag(clip(name, fitLine(name, 48, cw - 60), cw - 60), fitLine(name, 48, cw - 60), on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x24), on ? GameLook.WORD : GameLook.WHITE, h); root.addView(t, scene.box(cw - 24, h, x + 12, top + 10)); }
        }
    }

    /** the round is over: the best result of someone alone is kept on this TV (`variant`: the way it was played) */
    protected final void keepBest(String variant) {
        more = null; if (!alone()) return;
        String k = variant + "." + total; more = bestLine(k, right, S.t("%s من %s", num(GamePrefs.best(this, id() + "." + k)), num(total)));
    }
    /** the end: the first three on their blocks, as every game's; a calm game has no jumping and nothing falling */
    protected final void endScreen() {
        gameGround(); int n = names.length; int[] order = score.ranked(), rank = new int[n], who = new int[n]; for (int i = 0; i < n; i++) { rank[i] = score.rank(i); who[i] = men[i].length > 0 ? men[i][0] : GamePeople.seat(i); }
        String sub = alone() ? S.t("جاوبت %s من %s", num(right), num(total)) : score.nobody() ? S.t("ما فاز أحد هالمرة") : score.tie() ? S.t("تعادل في المركز الأول") : TeamTurnView.to("الفوز من نصيب %s", names[order[0]]);
        stage(S.t("خلصت اللعبة"), sub, more, names, alone() ? new String[] {pointsWord(right)} : pointLines(score), who, rank, order, !calm && (alone() ? right > 0 : !score.nobody()), sel);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
}
