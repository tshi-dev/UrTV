package sa.urtv.screensaver;

import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.AskRound;
import sa.urtv.screensaver.games.emoji.EmojiGame;

/** The question games whose questions come with four answers (EmojiGame, no Android): «ألغاز المنطق», «اقرأ الإيموجي», «كمّل الآية». A game loads its bank and picks from it. */
abstract class PickActivity extends AskActivity {
    protected List<EmojiGame.Puzzle> bank;
    protected abstract List<EmojiGame.Puzzle> load();
    protected abstract List<EmojiGame.Puzzle> pick(int n);
    /** where the wrong answers of a puzzle come from, when it does not name its own */
    protected List<EmojiGame.Puzzle> pool() { return bank; }
    /** false: made by code, there is nothing to remember */
    protected boolean kept(String id) { return true; }

    @Override protected void onCreate(Bundle b) { bank = load(); super.onCreate(b); }   // before the page: it says which kinds and levels there are enough of
    @Override protected boolean ready() { return bank != null; }
    @Override protected int most() { return EmojiGame.MAX_PLAYERS; }
    @Override protected int[] counts() { return EmojiGame.QUESTIONS; }
    @Override protected int[] times() { return new int[] {15, 30, 60, 0}; }

    /** the puzzles of this round in the order they are asked; `seed`: the choices keep their places as long as the round lasts, on the phones and with the remote */
    private final List<EmojiGame.Puzzle> deck = new ArrayList<>(); private long seed;
    @Override protected void deal(int n) {
        int all = ids.size() + n; if (ids.isEmpty()) { deck.clear(); seed = rnd.nextLong(); }
        for (EmojiGame.Puzzle p : pick(all)) { boolean had = deck.size() >= all; for (EmojiGame.Puzzle q : deck) had |= q.id.equals(p.id) || q.emoji.equals(p.emoji) && q.a[0].equals(p.a[0]); if (!had) { deck.add(p); ids.add(kept(p.id) ? p.id : null); } }
    }
    /** the puzzle in play, in the person's digits */
    private QuizRoom.Q q(EmojiGame g) { String[] o = new String[g.options().size()]; for (int i = 0; i < o.length; i++) o[i] = words(g.options().get(i)); return new QuizRoom.Q(words(g.puzzle().emoji), o, g.rightIndex()); }
    protected String words(String s) { return DigitsText.convert(s, latin); }
    @Override protected List<QuizRoom.Q> questions(int from) { EmojiGame g = (EmojiGame) open(1, from, deck.size()); List<QuizRoom.Q> v = new ArrayList<>(); while (!g.over()) { v.add(q(g)); g.reveal(); g.next(); } return v; }   // the same dealer as on the phones
    @Override protected AskRound open(int players, int from, int to) { return new EmojiGame(players, new ArrayList<>(deck.subList(from, to)), pool(), en, new Random(seed)); }
    @Override protected QuizRoom.Q now() { return q((EmojiGame) game); }
    @Override protected int choiceOf(int p) { return ((EmojiGame) game).choiceOf(p); }
}
