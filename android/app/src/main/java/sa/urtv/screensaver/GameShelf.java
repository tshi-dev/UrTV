package sa.urtv.screensaver;

/**
 * How the games' page moves from one game to the next (no Android: tests/GameShelfTest.java). The choice is made at the press; this only says where the pictures are on
 * their way there: the row glides, the card chosen grows while the one before it shrinks, and the big scene crosses over. A press in the middle of a move starts from where
 * everything is at that moment, so nothing is queued, waits or jumps back. Numbers are design pixels, from the edge the language starts at.
 */
final class GameShelf {
    /** the whole move; inside it the ring of the focus goes over first, the scene's people and words leave, and the new ones come */
    static final int MS = 260, IN_MS = 200, OUT_MS = 90, RING_MS = 60;
    /** a card at rest is 320 wide, 24 from the next, the first one 96 from the edge; the one chosen grows by a tenth */
    static final float EDGE = 96, CARD = 320, GAP = 24, GROW = .1f, SLIDE = 56;
    interface Curve { float at(float t); }
    private final Curve curve;
    GameShelf(Curve curve) { this.curve = curve; }

    /** something that goes from where it is to where it should be */
    private static final class Way { float a, now, to; void set(float v) { a = now = to = v; } void aim(float v) { a = now; to = v; } void at(float p) { now = a + (to - a) * p; } }
    private final Way first = new Way(), shade = new Way(), slideIn = new Way(), slideOut = new Way(); private Way[] big = new Way[0], ring = new Way[0];
    private float in = 1, inFrom = 1, out, outFrom, outMs = OUT_MS;   // both keep their pace when a new press comes: they start again from where they are

    /** everything in its place at once: `n` games, `sel` chosen, `from` the first of the row */
    void put(int n, int sel, int from) {
        big = new Way[n]; ring = new Way[n]; for (int i = 0; i < n; i++) { big[i] = new Way(); ring[i] = new Way(); big[i].set(i == sel ? 1 : 0); ring[i].set(big[i].to); }
        first.set(from); shade.set(1); slideIn.set(0); slideOut.set(0); in = inFrom = 1; out = outFrom = 0; outMs = OUT_MS;
    }
    /**
     * Another game is chosen, `dir` 1 further along the row or -1 back. True: the scene that is up goes out and the new one comes in. False: the scene that is up had hardly come in
     * (a held key), so the new one takes its place where it is, and the page is never empty in between.
     */
    boolean aim(int sel, int from, int dir) {
        first.aim(from); for (int i = 0; i < big.length; i++) { big[i].aim(i == sel ? 1 : 0); ring[i].aim(big[i].to); }
        shade.set(0); shade.aim(1);
        boolean cross = in >= .7f;
        if (cross) { outFrom = out = in(); outMs = OUT_MS; slideOut.set(slideIn.now); slideOut.aim(-dir * SLIDE / 2); in = inFrom = 0; slideIn.set(dir * SLIDE); slideIn.aim(0); }
        else { inFrom = in; slideIn.aim(0); outMs = outFrom > 0 ? Math.max(1, outMs * out / outFrom) : 1; outFrom = out; slideOut.aim(slideOut.to); }
        return cross;
    }
    /** `ms` after the last choice */
    void at(float ms) {
        float t = Math.max(0, Math.min(1, ms / MS)), p = t >= 1 ? 1 : curve.at(t);
        first.at(p); for (Way w : big) w.at(p); for (Way w : ring) w.at(Math.min(1, ms / RING_MS)); slideIn.at(p); slideOut.at(p); shade.at(Math.min(1, ms / IN_MS));
        in = Math.min(1, inFrom + ms / IN_MS); out = outFrom * (1 - Math.min(1, ms / outMs));
    }

    /** how much of a card's growth it has, and of its ring, 0 to 1 */
    float grown(int i) { return i < 0 || i >= big.length ? 0 : big[i].now; }
    float ring(int i) { return i < 0 || i >= ring.length ? 0 : ring[i].now; }
    float scale(int i) { return 1 + GROW * grown(i); }
    /** the middle of card `i`: the cards before it are as wide as they are now, so the gap between two is 24 at every moment */
    float middle(int i) { float x = EDGE + (i - first.now) * (CARD + GAP); for (int k = 0; k < i; k++) x += CARD * GROW * grown(k); return x + CARD * scale(i) / 2; }
    /** the scene that comes and the one that goes: how visible, how far from its place; and the new scene's colours over the ones before. The new one starts slowly, so two titles are never read one over the other. */
    float in() { return in * in; } float inSlide() { return slideIn.now; } float out() { return out; } float outSlide() { return slideOut.now; } float shade() { return shade.now; }
    /** the cards that can be seen now or at the end of the move */
    int low() { return (int) Math.floor(Math.min(first.now, first.to)) - 1; }
    int high() { return (int) Math.ceil(Math.max(first.now, first.to)) + 5; }
}
