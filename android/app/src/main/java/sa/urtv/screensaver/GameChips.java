package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * The quick setup of a game (no Android, tests/GamesKitTest.java): a few rows of chips and one start button. The focus STARTS ON THE FIRST ROW, on what is picked
 * there (the owner, 27 December 2026: `top`). OK on what is picked already goes on to the button (`next`), so OK twice starts a round with the choices of last time,
 * however many rows there are. Up and down go through the rows; left and right move along a row and OK picks. A chip can be switched off («قريبًا», dashed) by the game. What was picked is one short string (`save`), kept by GamePrefs.
 */
final class GameChips {
    static final class Row {
        final String key, label; final String[] opts; final int def; int picked; boolean[] off; boolean hidden;
        /** what is remembered in place of `picked`, which is only for this time (`lend`); -1: `picked` itself */
        int kept = -1;
        /** what its place says while the row is hidden; null: the place goes too */
        String why;
        /** the chips from here on are not drawn: this way of playing never has them (`offer`) */
        int end;
        Row(String key, String label, String[] opts, int def) { this.key = key; this.label = label; this.opts = opts; this.def = def; this.picked = def; this.off = new boolean[opts.length]; this.end = opts.length; }
    }

    final List<Row> rows = new ArrayList<>();
    /** the focus: row == rows.size() is the start button */
    int row, col;
    /** the first row shown when there are more rows than fit above the start button */
    int scroll;
    /** the buttons of the last line: 0 the start button, 1 the names button (only when the game has names to write: `names`) */
    int btn; boolean names;
    /** the third button, 2: «شوفوا كيف تنلعب», only until this game was seen or played once */
    boolean see;
    /** the small «!» above the first row (the how-to panel): `hasHelp` when the game has one, `help` when it has the focus (up from the first row reaches it, down leaves it) */
    boolean hasHelp, help;

    GameChips add(String key, String label, String[] opts, int def) { rows.add(new Row(key, label, opts, Math.max(0, Math.min(opts.length - 1, def)))); row = rows.size(); return this; }

    /** the row `key` moves to the top: «كيف تلعبون؟» is the first thing a game asks (the save is keyed, so the order does not matter to it) */
    GameChips first(String key) { Row r = get(key); if (r != null && rows.indexOf(r) > 0) { rows.remove(r); rows.add(0, r); } row = rows.size(); return this; }
    /** a row that does not apply now is not drawn and the focus passes over it (the number of players while the phones decide it) */
    void hide(String key, boolean hidden) { hide(key, hidden, null); }
    /** the same, and its place stays: `why` stands there in a few words, so no other row moves or changes its size (R-1052) */
    void hide(String key, boolean hidden, String why) { Row r = get(key); if (r != null) { r.hidden = hidden; r.why = why; } }
    /** the rows that can be used now, by index */
    List<Integer> shown() { List<Integer> v = new ArrayList<>(); for (int i = 0; i < rows.size(); i++) if (!rows.get(i).hidden) v.add(i); return v; }
    /**
     * The page's places from the top, each with the row that stands there now, by index: a row in use, or a hidden one with its `why`. As many whatever is picked, so the page's
     * measure comes from here and never from `shown` (of two rows that take turns in one place, «المقاطع» and «لكل فريق», one is always hidden without a `why`).
     */
    List<Integer> places() {
        List<Integer> v = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) { Row r = rows.get(i); if (!r.hidden || r.why != null) v.add(i); }
        return v;
    }
    /** the next drawn row from `from` in the direction `d` (the start button, `rows.size()`, is always there), or `from` when there is none */
    private int step(int from, int d) {
        for (int i = from + d; i >= 0 && i <= rows.size(); i += d) if (i == rows.size() || !rows.get(i).hidden) return i;
        return from;
    }

    Row get(String key) { for (Row r : rows) if (r.key.equals(key)) return r; return null; }
    int picked(String key) { Row r = get(key); return r == null ? 0 : r.picked; }
    boolean onButton() { return row >= rows.size(); }

    /** an arrow: true when the focus moved. `dx` is toward the end of the line (the caller has turned it for Arabic). */
    boolean move(int dx, int dy) {
        if (dy != 0) {
            if (help) { if (dy < 0) return false; help = false; return true; }
            if (dy < 0 && step(row, -1) == row && hasHelp) { help = true; return true; }
            int to = step(row, dy < 0 ? -1 : 1);
            if (to == row) return false;
            row = to; col = onButton() ? 0 : rows.get(row).picked; btn = 0;
            return true;
        }
        if (help) return false;
        if (onButton()) { int b = dx > 0 ? btn < 1 && names ? 1 : see ? 2 : btn : dx < 0 ? btn == 2 && names ? 1 : 0 : btn; if (b == btn) return false; btn = b; return true; }
        if (dx == 0) return false;
        int to = Math.max(0, Math.min(rows.get(row).end - 1, col + dx));
        if (to == col) return false;
        col = to;
        return true;
    }

    /** the page was not drawn yet: its first drawing puts the focus with `top` */
    boolean opens;
    /** the page opens: the focus is on the first row in use, on its picked chip (on the button when there is no row) */
    void top() { help = false; btn = 0; scroll = 0; row = step(-1, 1); col = onButton() ? 0 : rows.get(row).picked; }

    /** the focus is on the chip that is picked already: OK has nothing to pick there, it goes on to the start button */
    boolean settled() { return !help && !onButton() && col == rows.get(row).picked && !rows.get(row).off[col]; }
    void next() { row = rows.size(); col = 0; btn = 0; }

    /** OK on a chip: picks it (false when it is switched off, or when the focus is on the button: the caller starts the game then) */
    boolean pick() {
        if (onButton()) return false;
        Row r = rows.get(row);
        if (r.off[col]) return false;
        r.picked = col; r.kept = -1;   // chosen here by hand: this one is remembered
        return true;
    }

    /** a chip the game cannot offer now; a picked one falls back to the row's first offered chip */
    void setOff(String key, int i, boolean off) {
        Row r = get(key);
        if (r == null || i < 0 || i >= r.opts.length) return;
        r.off[i] = off;
        if (off && r.picked == i) for (int k = 0; k < r.opts.length; k++) if (!r.off[k]) { r.picked = k; break; }
    }

    /** the row offers its chips `from` to `to` in this way of playing: the ones after `to` are not drawn (the ones before it stand dashed, so no chip changes its place) */
    void offer(String key, int from, int to) {
        Row r = get(key); if (r == null) return;
        for (int i = Math.max(0, from); i <= to; i++) setOff(key, i, false);   // first what there is, so a picked chip that goes has one to fall back to
        for (int i = 0; i < r.opts.length; i++) if (i < from || i > to) setOff(key, i, true);
        r.end = Math.max(1, Math.min(r.opts.length, to + 1));
    }

    /** the row begins with `to` this time (what «وش نلعب؟» was told); what is remembered stays as it was until somebody picks in this row */
    static void lend(Row r, int to) { if (r.picked == to) return; if (r.kept < 0) r.kept = r.picked; r.picked = to; }
    private static int kept(Row r) { return r.kept >= 0 ? r.kept : r.picked; }
    int kept(String key) { Row r = get(key); return r == null ? 0 : kept(r); }

    /** "key=index;key=index": only the keys, never a name or a score */
    String save() {
        StringBuilder b = new StringBuilder();
        for (Row r : rows) { if (b.length() > 0) b.append(';'); b.append(r.key).append('=').append(kept(r)); }
        return b.toString();
    }

    /** what `save` wrote; an unknown key, a bad number or an index out of the row is ignored (the default stays) */
    void load(String s) {
        if (s == null) return;
        for (String kv : s.split(";")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            Row r = get(kv.substring(0, eq));
            if (r == null) continue;
            try { int v = Integer.parseInt(kv.substring(eq + 1)); if (v >= 0 && v < r.opts.length) r.picked = v; } catch (NumberFormatException ignored) { /* the default */ }
        }
    }
}
