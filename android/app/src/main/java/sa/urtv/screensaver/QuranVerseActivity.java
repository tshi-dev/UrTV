package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.screensaver.games.emoji.EmojiGame;
import sa.urtv.screensaver.games.quran.QuranItems;

/**
 * «كمّل الآية» (docs/GAMES-QURAN.md): the start of a verse, and its end among four. For 1 to 10 phones or one remote. The text is the mushaf text the project already verifies
 * (assets/shared/verses.json, field `uthmani`), cut at a space and shown as it is stored: never edited, never shortened, its digits never changed. No sound at all in this game, and no jokes.
 */
public class QuranVerseActivity extends PickActivity {
    /** an end longer than this does not stand on one line of an answer at a size that is read from the sofa: that verse is not asked */
    static final int WORDS_MOST = 7;
    @Override protected String id() { return "quran-verse"; }
    @Override protected boolean quiet() { return true; }
    @Override protected boolean facesOn() { return false; }
    @Override protected List<EmojiGame.Puzzle> load() {
        List<EmojiGame.Puzzle> all;
        try (java.io.InputStream in = getAssets().open("shared/verses.json")) { all = QuranItems.verses(MiniJson.parse(new String(Bounded.readAll(in, 4_000_000), java.nio.charset.StandardCharsets.UTF_8))); } catch (Exception e) { all = null; }
        if (all == null) return null;
        List<EmojiGame.Puzzle> v = new ArrayList<>(); for (EmojiGame.Puzzle p : all) if (p.answer(false).split(" ").length <= WORDS_MOST) v.add(p);
        return v;
    }
    @Override protected List<EmojiGame.Puzzle> pick(int n) { return EmojiGame.pick(bank, n, false, recent(), rnd); }
    @Override protected String words(String s) { return s; }   // the text as it is stored
    @Override public boolean lines() { return true; }
    @Override public float size() { return 70; }
    @Override public String note(QuizRoom.Q q) { for (EmojiGame.Puzzle p : bank) if (p.emoji.equals(q.text(false)) && p.answer(false).equals(q.opt(q.correct, false))) { String w = QuranItems.where(p.id); return w == null ? null : DigitsText.convert(w, latin); } return null; }
}
