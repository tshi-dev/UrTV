package sa.urtv.screensaver.games.liar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.author.AuthorGame;

/**
 * «واحد يكذب»: the rules (no Android, tests/NewGamesTest.java). Each round three players tell a short story on one topic; two stories are true and one is made up. Then EVERYONE votes on who
 * lied, the tellers too (never for themselves; the liar's own vote is taken like the others, so their phone says nothing, and counts for nothing): that is what makes it a game for three. Who
 * finds the liar gets 1 point; the liar gets 2 when fewer than half of the others found them. The three are the players who have told the fewest times (ties by chance), the liar is one of
 * the three by chance. With one remote the room points and speaks with one voice (`room`). The topics are AuthorGame's prompt file (the same form). docs/GAMES-NEW.md.
 */
public final class LiarGame {
    public static final int MIN_PLAYERS = 3, MAX_PLAYERS = 10, FOUND = 1, HIDDEN = 2;
    public static final int[] ROUNDS = {3, 5, 6}, TELL_SECONDS = {60, 90, 120, 0};

    public enum Phase { DEAL, TELL, VOTE, REVEAL, END }
    public final int players, total; public final List<AuthorGame.Prompt> topics; public final int[] score, gained, told;
    public Phase phase = Phase.DEAL; public int index; public boolean caught;
    private int[] tellers = new int[3]; private int liar; private final int[] vote; private final Random rnd;

    public LiarGame(int players, List<AuthorGame.Prompt> topics, Random rnd) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players");
        this.players = players; this.topics = topics; this.total = topics.size(); this.rnd = rnd;
        score = new int[players]; gained = new int[players]; told = new int[players]; vote = new int[players];
        if (total == 0) phase = Phase.END; else choose();
    }
    public AuthorGame.Prompt topic() { return phase == Phase.END ? null : topics.get(index); }
    public int[] tellers() { return tellers.clone(); }
    public boolean isTeller(int p) { for (int t : tellers) if (t == p) return true; return false; }
    /** whether `p` is the liar: for the phone of that player only (the TV never asks before the reveal) */
    public boolean liarIs(int p) { return tellers[liar] == p; }
    public int liar() { return phase == Phase.REVEAL ? tellers[liar] : -1; }

    private void choose() {
        List<Integer> order = new ArrayList<>();
        for (int p = 0; p < players; p++) order.add(p);
        Collections.shuffle(order, rnd);
        Collections.sort(order, (a, b) -> Integer.compare(told[a], told[b]));   // the fewest turns first; the shuffle breaks the ties
        for (int i = 0; i < 3; i++) { tellers[i] = order.get(i); told[order.get(i)]++; }
        liar = rnd.nextInt(3);
        Arrays.fill(vote, -1); Arrays.fill(gained, 0);
        phase = Phase.DEAL;
    }

    /** the three have seen their roles: the telling starts */
    public void startTelling() { if (phase == Phase.DEAL) phase = Phase.TELL; }
    public void endTelling() { if (phase == Phase.TELL) phase = Phase.VOTE; }

    /** a vote: which of the three lied (once each, never yourself) */
    public boolean vote(int p, int guess) {
        if (phase != Phase.VOTE || p < 0 || p >= players || p == guess || !isTeller(guess) || vote[p] >= 0) return false;
        vote[p] = guess; return true;
    }
    /** one remote: the room pointed at `accused` (a teller), or did not agree (-1): the same verdict for everyone but the liar */
    public void room(int accused) {
        if (phase != Phase.VOTE || accused >= 0 && !isTeller(accused)) return;
        int l = tellers[liar]; for (int p = 0; p < players; p++) vote[p] = p == l || accused < 0 ? -1 : accused;
    }
    public int votes() { int n = 0; for (int v : vote) if (v >= 0) n++; return n; }
    public boolean allVoted() { return votes() == players; }
    public int voteOf(int p) { return vote[p]; }

    public void reveal() {
        if (phase != Phase.VOTE) return;
        int l = tellers[liar];
        Arrays.fill(gained, 0);
        int found = 0; for (int p = 0; p < players; p++) if (p != l && vote[p] == l) { gained[p] = FOUND; found++; }
        caught = found * 2 >= players - 1; if (!caught) gained[l] = HIDDEN;
        for (int p = 0; p < players; p++) score[p] += gained[p];
        phase = Phase.REVEAL;
    }
    public void next() {
        if (phase != Phase.REVEAL) return;
        index++;
        if (index >= total) phase = Phase.END; else choose();
    }
    public void finish() { phase = Phase.END; }
    public List<String> asked() { List<String> v = new ArrayList<>(); for (int i = 0; i < Math.min(total, index + 1); i++) v.add(topics.get(i).id); return v; }
}
