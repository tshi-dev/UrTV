package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;

/**
 * The 52 characters of the family games (docs/GAMES-LOOK.md), the part with no Android in it: the ids in their fixed order, who is free, and the phone page with the
 * drawings put inside. The drawings themselves are assets/art/people.json, written from games/art/people.js; tests/game_people_test.py keeps the ids the same in all.
 */
final class GamePeople {
    private GamePeople() {}

    /** for ever: a phone keeps its own id for the next game. The careers stand in couples, a man and then a woman, from an even place, and COLS is even: a couple is never split between two rows. A new person goes before the falcon: the three animals and the computer stay last, in this order. */
    static final String[] IDS = {"saad", "noura", "majed", "reem", "fahd", "lama", "jad", "jaddah", "haya", "sultan", "aboudi", "lulwa", "turki", "shouq", "khalid", "joud", "muhandis", "muhandisa", "fannan", "fannana", "chef", "chefa", "doctor", "doctora", "captain", "captaina", "itfai", "itfaiya", "sayyad", "sayyada", "mikaniki", "mikanikiya", "hakam", "hakama", "mandoob", "mandooba", "muallim", "muallima", "raid", "raida", "nasser", "maryam", "hamza", "salma", "saeed", "nouf", "yousef", "sara", "saqr", "jamal", "qattu", "computer"};
    /** the one that plays when the TV plays: a person only gets it by choosing it */
    static final int COMPUTER = IDS.length - 1;
    /** the faces: calm, won, thinking, lost, a wink */
    static final char CALM = 'n', WON = 'h', THINK = 't', LOST = 's', WINK = 'w';
    /** where the phone page takes the drawings */
    static final String MARK = "\"@people@\"", ROOM = "\"@room@\"";

    /** the skin tones a phone can choose besides the character's own (0); the colours are in people.json */
    static final int TONES = 6;
    /** a character with its tone in one number, as the screens hand it to GameArt; on the wire it is «saad.3», and «saad» in its own colour */
    static int look(int who, int tone) { return who < 0 ? who : who + tone * 100; }
    static int who(int look) { return look < 0 ? look : look % 100; }
    static int tone(int look) { return look < 0 ? 0 : look / 100; }
    static String id(int look) { return IDS[who(look)] + (tone(look) > 0 ? "." + tone(look) : ""); }
    /** the tone in a phone's word, 0 for none or for anything that is not one of ours */
    static int tone(String id) { int n = id == null ? -1 : id.length() - 2; if (n < 1 || id.charAt(n) != '.') return 0; int t = id.charAt(n + 1) - '0'; return t >= 1 && t <= TONES ? t : 0; }

    /** how a sentence speaks of a character: 1 he, 2 she, 0 an animal, the computer or nobody */
    static int gender(String id) {
        int i = index(id); if (i < 0 || i >= COMPUTER - 3) return 0;
        return java.util.Arrays.asList("noura", "reem", "lama", "jaddah", "haya", "lulwa", "shouq", "joud", "muhandisa", "fannana", "chefa", "doctora", "captaina", "itfaiya", "sayyada", "mikanikiya", "hakama", "mandooba", "muallima", "raida", "maryam", "salma", "nouf", "sara").contains(IDS[i]) ? 2 : 1;
    }
    /** the place of an id, -1 for anything else (an older phone, no choice, another word) */
    static int index(String id) { if (tone(id) > 0) id = id.substring(0, id.length() - 2); if (id != null) for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i; return -1; }

    /** the first character nobody in `used` has (the computer last of all); with more people than characters, one is used again */
    static int free(int[] used) {
        for (int i = 0; i < IDS.length; i++) { boolean on = false; for (int u : used) if (u == i) on = true; if (!on) return i; }
        return used.length % IDS.length;
    }

    /** who sits in seat `i` when no phone chose: the people in their order; `computers` of the TV: the computer first, then the three animals */
    static int seat(int i) { return Math.max(0, i) % COMPUTER; }
    static int bot(int i) { return i <= 0 ? COMPUTER : COMPUTER - 1 - (i - 1) % 3; }

    /**
     * The characters of `n` sides with `each` in a side, when the remote plays. `chosen` («saad.3», one a side, null or anything else: none) are the ones picked on the names' page: a
     * side's first character. Whoever chose nothing keeps the one of the list; only where somebody chose that one does the next free person come instead. Nobody is there twice.
     */
    static int[][] cast(String[] chosen, int n, int each) {
        int[][] v = new int[n][each]; boolean[] used = new boolean[IDS.length];
        for (int[] s : v) java.util.Arrays.fill(s, -1);
        for (int i = 0; chosen != null && i < n && i < chosen.length; i++) { int p = index(chosen[i]); if (p >= 0 && !used[p]) { used[p] = true; v[i][0] = look(p, tone(chosen[i])); } }
        for (int i = 0; i < n; i++) for (int k = 0; k < each; k++) { int p = seat(i * each + k); if (v[i][k] < 0 && !used[p]) { used[p] = true; v[i][k] = p; } }
        int next = n * each;
        for (int i = 0; i < n; i++) for (int k = 0; k < each; k++) if (v[i][k] < 0) {
            int t = 0; while (t < COMPUTER && used[seat(next)]) { next++; t++; }
            v[i][k] = seat(next); used[v[i][k]] = true;
        }
        return v;
    }
    /** the same for a table with `bots` that the TV plays: the computer and the animals sit there, but not one that a person chose */
    static int[] table(String[] chosen, int people, int bots) {
        int[][] in = cast(chosen, people, 1); int[] v = new int[people + bots]; for (int i = 0; i < people; i++) v[i] = in[i][0];
        for (int i = 0, b = 0; i < bots; i++, b++) { for (int t = 0; t < 4; t++, b++) { boolean on = false; for (int k = 0; k < people + i; k++) on |= who(v[k]) == bot(b); if (!on) break; } v[people + i] = bot(b); }
        return v;
    }

    /** the page where the remote chooses one: rows of COLS; a step stays on the page, `dx` is toward the end of the line */
    static final int COLS = 8;
    /** the first row to be seen when `at` has the focus: `rows` stand on the page, it slides only as far as it must, and the row before or after the focus is always seen with it */
    static int top(int at, int top, int rows) { int r = at / COLS, last = (IDS.length - 1) / COLS; if (r - 1 < top) top = r - 1; if (r + 1 > top + rows - 1) top = r + 2 - rows; return Math.max(0, Math.min(top, last - rows + 1)); }
    static int step(int at, int dx, int dy) {
        if (dy != 0) { int to = at + (dy > 0 ? COLS : -COLS); return to < 0 ? at : to < IDS.length ? to : at / COLS < (IDS.length - 1) / COLS ? IDS.length - 1 : at; }   // the last row is short: down from beside it goes to its last one
        int to = at + Integer.signum(dx); return to < 0 || to >= IDS.length || to / COLS != at / COLS ? at : to;
    }

    /** the same with the TV's look now and the game's name: the page a phone opens to join already knows them */
    static byte[] page(byte[] page, byte[] people, boolean simple, String game) { return page(page, people, "", simple, game); }
    /** `home`: the people of the home as a JSON list (HomePeople.json), "" while their numbers are off */
    static byte[] page(byte[] page, byte[] people, String home, boolean simple, String game) {
        byte[] b = page(page, people); if (b == null) return null;
        String p = new String(b, StandardCharsets.UTF_8); int at = p.indexOf(ROOM); if (at < 0) return b;
        String both = game == null ? "" : game.replace("<", ""), ar = QuizRoom.half(both, false), name = QuizRoom.half(both, true);   // the game's name in the page's own language
        return (p.substring(0, at) + "{\"sm\":" + (simple ? 1 : 0) + ",\"g\":" + QuizRoom.esc(ar) + (name.equals(ar) ? "" : ",\"e\":" + QuizRoom.esc(name)) + (home.isEmpty() ? "" : ",\"h\":" + home.replace("<", "\\u003c")) + "}" + p.substring(at + ROOM.length())).getBytes(StandardCharsets.UTF_8);
    }
    /** the page with the drawings inside it; a page or drawings that cannot be read leave the page as it is (it then shows names only) */
    static byte[] page(byte[] page, byte[] people) {
        if (page == null || people == null) return page;
        String p = new String(page, StandardCharsets.UTF_8), d = new String(people, StandardCharsets.UTF_8).trim();
        int at = p.indexOf(MARK);
        if (at < 0 || d.contains("<")) return page;   // our own file has no «<»: nothing in it can end the page's script
        return (p.substring(0, at) + d + p.substring(at + MARK.length())).getBytes(StandardCharsets.UTF_8);
    }
}
