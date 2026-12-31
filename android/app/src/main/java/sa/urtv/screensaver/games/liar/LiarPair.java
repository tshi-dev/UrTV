package sa.urtv.screensaver.games.liar;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.screensaver.games.author.AuthorGame;

/**
 * «واحد يكذب» for two people: the rules (no Android, tests/PairGamesTest.java). One tells three stories on three topics and makes one of them up, the one they chose in secret; the other asks and
 * says which. Found: 2 points for the one who guessed; not found: 1 for the one who told (a blind guess is right one time in three). They tell in turn, each as often. Three to ten people
 * are LiarGame. docs/GAMES-NEW.md.
 */
public final class LiarPair {
    public static final int PLAYERS = 2, STORIES = 3, FOUND = 2, HIDDEN = 1;
    public enum Phase { PICK, TELL, GUESS, REVEAL, END }

    public final int total; public final int[] score = new int[PLAYERS], gained = new int[PLAYERS];
    public Phase phase = Phase.PICK; public int index;
    private final List<AuthorGame.Prompt> deck; private int at, invented = -1, guess = -1; private final List<String> told = new ArrayList<>();

    /** `rounds` as picked on the row; an odd one loses one, so that both tell as often. `deck`: every topic there is for them, the ones not asked lately first. */
    public LiarPair(int rounds, List<AuthorGame.Prompt> deck) {
        if (rounds < 2) throw new IllegalArgumentException("rounds");
        total = rounds - rounds % PLAYERS; this.deck = deck; if (deck.size() < STORIES) phase = Phase.END;
    }
    public int teller() { return index % PLAYERS; }
    public int other() { return 1 - teller(); }
    public boolean last() { return index + 1 >= total; }
    /** the topic of story `i` (0 to 2) of this round */
    public AuthorGame.Prompt topic(int i) { return deck.get((at + i) % deck.size()); }
    /** three other topics, before the teller has chosen */
    public void others() { if (phase == Phase.PICK) at = (at + STORIES) % deck.size(); }
    /** the teller chose which story they make up */
    public boolean invent(int i) { if (phase != Phase.PICK || i < 0 || i >= STORIES) return false; invented = i; for (int k = 0; k < STORIES; k++) told.add(topic(k).id); phase = Phase.TELL; return true; }
    public void endTelling() { if (phase == Phase.TELL) phase = Phase.GUESS; }
    public boolean guess(int p, int i) { if (phase != Phase.GUESS || p != other() || i < 0 || i >= STORIES || guess >= 0) return false; guess = i; return true; }
    public void reveal() {
        if (phase != Phase.GUESS) return;
        gained[teller()] = found() ? 0 : HIDDEN; gained[other()] = found() ? FOUND : 0;
        for (int p = 0; p < PLAYERS; p++) score[p] += gained[p];
        phase = Phase.REVEAL;
    }
    public boolean found() { return guess >= 0 && guess == invented; }
    /** who has the points of this round */
    public int winner() { return found() ? other() : teller(); }
    /** the story that was made up; -1 before the answer is shown (the TV never asks before) */
    public int invented() { return phase == Phase.REVEAL ? invented : -1; }
    public void next() { if (phase != Phase.REVEAL) return; index++; at = (at + STORIES) % deck.size(); invented = guess = -1; phase = index >= total ? Phase.END : Phase.PICK; }
    public void finish() { phase = Phase.END; }
    /** the topics that were told, not the ones they sent away */
    public List<String> asked() { return new ArrayList<>(told); }
}
