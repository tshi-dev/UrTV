package sa.urtv.screensaver;

import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.View;
import android.widget.TextView;

import java.util.List;

import sa.urtv.screensaver.games.emoji.EmojiGame;

/**
 * «اقرأ الإيموجي» (docs/GAMES-NEW.md): a line of emoji stands for a word, the right one of four. For 1 to 10 phones or one remote. The rules and the puzzles are EmojiGame (no Android); the puzzles
 * are the bundled bank assets/games/emoji.gb; nothing repeats on this TV. A mixed round climbs from easy to hard; an English room gets the puzzles that work in English, and a TV only those it can draw.
 */
public class EmojiActivity extends PickActivity {
    @Override protected String id() { return "emoji"; }
    @Override protected String[] kinds() { return new String[] {S.t("مزيج"), S.t("أكل"), S.t("حيوانات"), S.t("أشياء"), S.t("أماكن")}; }
    private static final String[] CATS = {null, "food", "animals", "things", "places"};
    @Override protected int many(int kind, int level) { return bank == null ? 0 : EmojiGame.of(bank, CATS[kind], QuizPick.LEVEL_VALUE[level]).size(); }
    /** «للأطفال» only while it takes something away */
    @Override protected void rows(GameChips c) { boolean all = true; if (bank != null) for (EmojiGame.Puzzle p : bank) all &= p.kids; if (!all) c.add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0); }
    @Override protected String variant() { return chips.picked("kids") + sort(); }
    @Override protected List<EmojiGame.Puzzle> load() { List<EmojiGame.Puzzle> v = EmojiGame.parse(GameBundles.load(this, "emoji")); Paint p = new Paint(); return v == null ? null : EmojiGame.playable(v, S.en(), s -> draws(p, s)); }
    /** has the TV's font this picture? Before Android 6 nobody says: a missing one is as wide and as large as the empty box, a joined one falls apart */
    private static boolean draws(Paint p, String s) {
        if (Build.VERSION.SDK_INT >= 23) return p.hasGlyph(s);
        String none = "\uDB3F\uDFFD"; float w = p.measureText(s); if (w == 0 || s.indexOf(0x200D) > 0 && w > 2 * p.measureText("m")) return false;
        if (w != p.measureText(none)) return true;
        Rect a = new Rect(), b = new Rect(); p.getTextBounds(s, 0, s.length(), a); p.getTextBounds(none, 0, none.length(), b); return !a.equals(b);
    }
    @Override protected List<EmojiGame.Puzzle> pick(int n) {
        List<EmojiGame.Puzzle> of = EmojiGame.of(bank, CATS[kind], levelValue()); boolean kids = chips.picked("kids") == 1;
        if (levelValue() != 0) return EmojiGame.pick(of, n, kids, recent(), rnd);   // the person chose the level
        if (!ids.isEmpty()) return EmojiGame.ladder(of, 0, 1, n, kids, recent(), rnd);   // more for a round that goes on (a draw, one more side): hard ones
        int sides = remoteOn(chips) ? GameTurns.sides(chips) : 1, each = QuizTeams.each(counts()[chips.picked("count")], sides);
        return EmojiGame.ladder(of, each, sides, Math.max(0, n - each * sides), kids, recent(), rnd);
    }
    @Override protected String words(String s) { return s; }
    /** the pictures as big as the card */
    @Override public View question(GameActivity a, QuizRoom.Q q, float w, float h) { TextView v = card(q.text(en), 170, GameLook.CARD, w, h, 1); v.setSingleLine(true); return v; }
}
