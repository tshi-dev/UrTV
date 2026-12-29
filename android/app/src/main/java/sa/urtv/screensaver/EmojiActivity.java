package sa.urtv.screensaver;

import android.view.View;
import android.widget.TextView;

import java.util.List;

import sa.urtv.screensaver.games.emoji.EmojiGame;

/**
 * «اقرأ الإيموجي» (docs/GAMES-NEW.md): a line of emoji stands for a word, the right one of four. For 1 to 10 phones or one remote. The rules and the puzzles are EmojiGame (no Android); the puzzles
 * are the bundled bank assets/games/emoji.gb; nothing repeats on this TV.
 */
public class EmojiActivity extends PickActivity {
    @Override protected String id() { return "emoji"; }
    @Override protected String[] kinds() { return new String[] {S.t("مزيج"), S.t("أكل"), S.t("حيوانات"), S.t("أشياء"), S.t("أماكن")}; }
    private static final String[] CATS = {null, "food", "animals", "things", "places"};
    @Override protected int many(int kind, int level) { return bank == null ? 0 : EmojiGame.of(bank, CATS[kind], QuizPick.LEVEL_VALUE[level]).size(); }
    /** «للأطفال» only while it takes something away */
    @Override protected void rows(GameChips c) { boolean all = true; if (bank != null) for (EmojiGame.Puzzle p : bank) all &= p.kids; if (!all) c.add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0); }
    @Override protected String variant() { return chips.picked("kids") + sort(); }
    @Override protected List<EmojiGame.Puzzle> load() { return EmojiGame.parse(GameBundles.load(this, "emoji")); }
    @Override protected List<EmojiGame.Puzzle> pick(int n) { return EmojiGame.pick(EmojiGame.of(bank, CATS[kind], levelValue()), n, chips.picked("kids") == 1, recent(), rnd); }
    @Override protected String words(String s) { return s; }
    /** the pictures as big as the card */
    @Override public View question(GameActivity a, QuizRoom.Q q, float w, float h) { TextView v = card(q.text(en), 170, GameLook.CARD, w, h, 1); v.setSingleLine(true); return v; }
}
