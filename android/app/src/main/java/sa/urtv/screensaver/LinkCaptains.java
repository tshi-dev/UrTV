package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * «اربط الكلمات» with phones: which seat is each team's captain (even seats are team 0, odd ones team 1). Whoever was sent the key has seen it for the whole round, so they may be the
 * captain again but never guess; they are known by name, for a switch to the remote and back gives new seats. A captain stays the captain while the phone only sleeps: another one is
 * looked for when their clue is waited for and the phone has left, or was silent for PhoneTurn.WAIT_MS. It is one who knows the key, or else a guesser, but only when the team then still has one
 * who has not seen it. With neither the seat is -1 and the clue is given with the remote. No Android: tests/PhoneRoomTest.java.
 */
final class LinkCaptains {
    final int[] seat = {-1, -1}; private final Set<String> told = new HashSet<>(); private GamePhoneRoom room; private PhoneTurn turn;

    /** a new board: nobody has seen its key */
    void round() { told.clear(); seat[0] = seat[1] = -1; }
    /** the phones of `r` play this board */
    void room(GamePhoneRoom r) { room = r; turn = new PhoneTurn(r); seat[0] = seat[1] = -1; }
    /** the key was sent to `s` */
    void tell(int s) { told.add(room.name(s)); }
    boolean knows(int s) { return told.contains(room.name(s)); }

    /** true when a captain changed; `team`: whose clue is waited for, or -1 */
    boolean settle(int team, long now) {
        boolean moved = false;
        for (int t = 0; t < 2; t++) if (seat[t] < 0 || t == team && turn.gone(seat[t], now)) { int n = next(t); if (n != seat[t]) { seat[t] = n; moved = true; } }
        return moved;
    }
    private int next(int t) {
        List<Integer> free = new ArrayList<>(); int awake = -1;
        for (int s = t; s < room.count(); s += 2) {
            if (room.left(s) || s == seat[t]) continue;
            if (knows(s)) { if (room.connected(s)) return s; } else { free.add(s); if (awake < 0 && room.connected(s)) awake = s; }
        }
        return free.size() < 2 ? -1 : awake;
    }
}
