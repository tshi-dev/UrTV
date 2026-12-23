package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Whose phone has the turn when one of them is not there (docs/GAMES-PHONES.md). A phone that left is out at once. One that is only silent (locked, or off the Wi-Fi) still gets its
 * turn, for phones sleep in the hand between turns, and has WAIT_MS to wake; after that it is passed over until it answers again. No Android: tests/PhoneRoomTest.java.
 */
final class PhoneTurn {
    static final long WAIT_MS = 15_000;
    private final GamePhoneRoom room; private final Set<Integer> lost = new HashSet<>(); private int waited = -1; private long silentAt;

    PhoneTurn(GamePhoneRoom room) { this.room = room; }

    private boolean here(int s) { if (room.connected(s)) lost.remove(s); return !room.left(s) && !lost.contains(s); }
    /** the `nth` turn of `seats`, which take it one after the other; -1 when none of them is there */
    int next(List<Integer> seats, int nth) {
        List<Integer> in = new ArrayList<>(); for (int s : seats) if (here(s)) in.add(s);
        waited = -1; return in.isEmpty() ? -1 : in.get(nth % in.size());
    }
    /** the phone that is waited for will not come: it left, or it has been silent for WAIT_MS while it was asked about */
    boolean gone(int s, long now) {
        if (room.left(s)) return true;
        if (room.connected(s)) { waited = -1; return false; }
        if (waited != s) { waited = s; silentAt = now; }
        if (now - silentAt < WAIT_MS) return false;
        lost.add(s); return true;
    }
}
