package sa.urtv.screensaver;

import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * What the party games with rounds share (docs/GAMES-LOOK.md): «واحد يكذب», «مين كتبها؟», «ارسم وخمّن», «على جبيني»: the clock of a screen, the people in a row and the keys of the end.
 * The rules are each game's own class (no Android), and so are its screens.
 */
abstract class PartyActivity extends GameActivity {
    protected GameChips chips; protected GameScore score; protected String[] names = new String[0]; protected int[][] who = new int[0][]; protected int sel; protected TimeBar bar;
    protected final Random rnd = new Random(); private long phaseAt, pausedAt;

    @Override protected GameChips lobbyChips() { return chips; }
    protected final boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    protected final String[] onOff() { return new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}; }
    protected final String[] nums(int[] v) { String[] s = new String[v.length]; for (int i = 0; i < s.length; i++) s[i] = num(v[i]); return s; }
    protected final String[] seconds(int[] v) { String[] s = new String[v.length]; for (int i = 0; i < s.length; i++) s[i] = v[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(v[i])); return s; }

    /** a new screen: its time starts now */
    protected final void mark() { phaseAt = System.currentTimeMillis(); sel = 0; }
    /** how long this screen has been up; it stands still while the pause card is open */
    protected final long age() { return (pausedAt != 0 ? pausedAt : System.currentTimeMillis()) - phaseAt; }
    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) pausedAt = now; else if (pausedAt != 0) { phaseAt += now - pausedAt; pausedAt = 0; } }
    /** nobody waits for player `p`: their phone has left the room */
    protected final boolean away(int p) { return onPhones() && p < phones.room.count() && phones.room.left(p); }

    /** the keys of the end: play again, change the settings, out */
    protected final void keyEnd(boolean back, boolean ok, int dx, Runnable again, Runnable settings) {
        if (back) { finish(); return; }
        int v = keyButtons(sel, 3, ok, dx);
        if (v >= 0) { if (v != sel) { sel = v; redraw(); } } else if (v == -1) again.run(); else if (v == -2) { closePhones(); settings.run(); } else finish();
    }

    // ---------------------------------------------------------------- the pieces

    /** the line at the top of a round's screen, and a smaller one at its end side */
    protected final void head(String big, String small) {
        float w = small == null ? 1728 : 1180; root.addView(text(big, fitLine(big, 66, w), GameLook.LAMP, true), at(w, 104, 96, 84));
        if (small != null) { TextView t = text(small, fitLine(small, 44, 520), GameLook.WHITE, false); t.setGravity(Gravity.CENTER_VERTICAL | Gravity.END); t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); t.setSingleLine(true); root.addView(t, atEnd(530, 80, 96, 96)); }
    }
    /** the time of a screen as a bar (`x` from the left): it only shows the time, `onTick` says when it is over */
    protected final void time(float x, float w, float y, long total) { if (total > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, x, y), GameLook.soft(GameLook.WORD, 0x66), total); bar.set(Math.max(0, total - age())); } }
    protected final String join(List<Integer> ps) { StringBuilder b = new StringBuilder(); for (int p : ps) b.append(b.length() > 0 ? en ? ", " : "، " : "").append(names[p]); return b.toString(); }

    /**
     * People side by side with their names, the first at the start side of a room `room` wide that begins `x` from the start edge: the characters (`w` wide at most) stand on `y`, the names under
     * them. `lit`: whose name is saffron; `dim`: who is faint; `over`: a line over each head; each may be null. The simple look has the names alone, in their colours.
     */
    protected final void people(int[] ps, float x, float room, float y, float w, char face, IntPredicate lit, IntPredicate dim, String[] over) {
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
    protected final int[] all() { int[] v = new int[names.length]; for (int i = 0; i < v.length; i++) v[i] = i; return v; }
    /** everyone in one row over the line of keys: faint until `in` says they are done */
    protected final void row(IntPredicate in) { float room = Math.min(1728, names.length * 260); people(all(), 960 - room / 2, room, scene.on() ? 896 : 866, 124, GamePeople.CALM, in, p -> !in.test(p), null); }
    /** the points after a round, with what each has just won */
    protected final void points(String big, String small) { gameGround(); int[] v = new int[who.length]; for (int i = 0; i < v.length; i++) v[i] = who[i][0]; scores(big, small, score, names, v, true, -1); }
}
