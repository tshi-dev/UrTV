package sa.urtv.screensaver;

import java.util.Random;
import sa.urtv.screensaver.games.penalty.PenaltyGame;

/**
 * For tests/penalty_test.py: a kick of «ركلات الترجيح» through the real phone room, with the cards PenaltyActivity deals (penalty_test.py holds the two together). Somebody who reads every
 * message the TV sends to any phone, in both languages, writes them all down: the notes must be the same to the letter whichever of the three parts was chosen.
 */
public class PenaltyRoomTest {
    static int failed; static long now;
    static void check(String what, boolean ok, Object extra) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + extra)); if (!ok) failed++; }
    static String[] tok; static GamePhoneRoom room;
    static void open(int n) { now = 1000; room = new GamePhoneRoom("ABCD", () -> now, new Random(5)); tok = new String[n]; for (int i = 0; i < n; i++) tok[i] = room.join("ABCD", "P" + i, i, null, GamePeople.IDS[i]).player.token; room.start(2, 12); }
    static int ask(int seat, boolean keeper, int side) { return room.card(seat, GamePhoneRoom.PICK, "", keeper ? "K?" : "B?", "", new String[] {"1", "2", "3"}, new int[] {0, 1, 2}, -1, "{\"goal\":\"" + (keeper ? "k" : "b") + "\",\"side\":" + side + "}"); }
    static void wait(int seat) { room.card(seat, GamePhoneRoom.WAIT, "Ready", "Look at the TV", "", null, null, -1); }
    static String all() { StringBuilder b = new StringBuilder().append('v').append(room.version()); for (int i = 0; i < tok.length; i++) for (boolean en : new boolean[] {false, true}) b.append('\n').append(i).append(' ').append(room.stateFor(tok[i], en)); return b.append('\n').toString().replaceAll("[0-9a-f]{16,}", "T"); }

    /** the notes of one who reads everything, from before the choice until both have chosen; `first` chooses `part`, then the other one `other` */
    static String[] notes(int n, int first, int part, int other) {
        open(n); PenaltyGame g = new PenaltyGame(); int[] card = {ask(0, false, 0), ask(1, true, 1)}; for (int i = 2; i < n; i++) wait(i); StringBuilder b = new StringBuilder(all()); String own = "";
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? first : 1 - first; now += 900; room.answer(tok[s], room.stateIdOf(s), k == 0 ? part : other, ""); b.append(all());   // the answer lies in the room, the TV has not read it yet
            g.choose(s, room.reply(s, card[s])); wait(s); now += 100; b.append(all()).append(g).append(g.ballPart()).append(g.keeperPart()).append(room);
        }
        g.kick(); own = g.ballPart() + "" + g.keeperPart(); return new String[] {b.toString().replaceAll("@[0-9a-f]+", "@"), own};
    }
    public static void main(String[] a) {
        for (int n : new int[] {2, 5, 12}) for (int first = 0; first < 2; first++) {
            String same = null; boolean ok = true, counted = true; String[] v = null;
            for (int p = 0; p < 3; p++) for (int o = 0; o < 3; o++) { v = notes(n, first, p, o); if (same == null) same = v[0]; ok &= same.equals(v[0]); counted &= v[1].equals(first == 0 ? p + "" + o : o + "" + p); }
            check(n + " phones, " + (first == 0 ? "the shooter" : "the keeper") + " first: every message to every phone is the same for all nine pairs of choices, until the kick", ok, v[0]);
            check("… and the choices did arrive in the game, and there were messages to read", counted && same.contains("\"goal\"") && same.contains("Ready") && same.length() > 2000, v[1] + " " + same.length());
        }
        open(3); int c = ask(0, false, 0); ask(1, true, 1); wait(2); int id = room.stateIdOf(0); room.answer(tok[2], room.stateIdOf(2), 1, ""); check("a phone that has nothing to choose chooses nothing", room.reply(0, c) < 0, room.reply(0, c));
        room.answer(tok[0], id, 1, ""); room.answer(tok[0], id, 2, ""); check("the first choice of a phone stands", room.reply(0, c) == 1, room.reply(0, c));
        int next = ask(0, true, 0); room.answer(tok[0], id, 2, ""); check("a late answer to the kick before is not the next one's", room.reply(0, next) < 0, room.reply(0, next));
        System.exit(failed == 0 ? 0 : 1);
    }
}
