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
    @Override protected void rows(GameChips c) { c.add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0); }
    @Override protected String variant() { return String.valueOf(chips.picked("kids")); }
    @Override protected List<EmojiGame.Puzzle> load() { return EmojiGame.parse(GameBundles.load(this, "emoji")); }
    @Override protected List<EmojiGame.Puzzle> pick(int n) { return EmojiGame.pick(bank, n, chips.picked("kids") == 1, recent(), rnd); }
    @Override protected String words(String s) { return s; }
    /** the pictures as big as the card */
    @Override public View question(GameActivity a, QuizRoom.Q q, float w, float h) { TextView v = card(q.text(en), 170, GameLook.CARD, w, h, 1); v.setSingleLine(true); return v; }
}
