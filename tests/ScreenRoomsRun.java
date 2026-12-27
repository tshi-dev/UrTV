package sa.urtv.screensaver;

import java.util.*;

/** «شاشتك»'s table and its keys, for tests/screen_rooms_test.py: prints the rows, where each settings' row is, and walks every place with every key */
public class ScreenRoomsRun {
    public static void main(String[] a) {
        for (ScreenRooms.Row r : ScreenRooms.ROWS) System.out.println("row\t" + r.room + "\t" + r.id + "\t" + r.name + "\t" + r.main + "\t" + String.join("|", r.tiles) + "\t" + String.join("|", r.more));
        for (String[] r : SettingsHub.ROWS) {
            String room = SettingsHub.SAVER.equals(r[1]) ? ScreenRooms.SAVER : ScreenRooms.HOME;
            ScreenRooms.Spot s = ScreenRooms.find(r[0], room);
            boolean found = false;
            for (String[] f : SettingsHub.search(r[0])) if (f[0].equals(r[0])) found = true;
            System.out.println("find\t" + r[0] + "\t" + r[1] + "\t" + (s == null ? "-" : s.row.room + "/" + s.row.id + (s.more ? "/more" : "")) + "\t" + found);
        }
        for (ScreenRooms.Row r : ScreenRooms.ROWS) {   // 4.5: the rare rows as the page lists them, and each group's own list
            System.out.println("rare\t" + r.room + "\t" + r.id + "\t-\t" + String.join("|", ScreenRooms.rare(r, null, k -> true)));
            for (String k : r.more) if (SettingsHub.isGroup(k)) System.out.println("rare\t" + r.room + "\t" + r.id + "\t" + k + "\t" + String.join("|", ScreenRooms.rare(r, k, x -> true)));
        }
        System.out.println("empty\t" + ScreenRooms.rare(ScreenRooms.ROWS[0], null, SettingsHub::isGroup).isEmpty());
        // every place reachable from the doors, for every number of doors, rows, pictures and rare rows a TV can have: the answer is always a real place, and Back always gets out
        String bad = "";
        long walked = 0;
        for (int doors = 1; doors <= 2; doors++) for (int rows = 1; rows <= 6; rows++) for (int tiles = 0; tiles <= 9; tiles++) for (int more = 0; more <= 14; more++) {
            if (more > 0 && tiles == 0) continue;   // the rare rows are behind the strip's last picture
            for (int mode = ScreenRooms.DOORS; mode <= ScreenRooms.MORE; mode++) {
                int n = new int[] {doors, rows, tiles, more}[mode];
                for (int at = 0; at < n; at++) for (int row = 0; row < rows; row++) for (int now = -1; now < tiles; now++) for (int key = 0; key < 6; key++) {
                    if (mode == ScreenRooms.LIST && at != row) continue;
                    int[] t = ScreenRooms.next(mode, at, key, doors, rows, tiles, more, row, now);
                    walked++;
                    int room = t[0] == ScreenRooms.OUT ? 1 : new int[] {doors, rows, tiles, more}[t[0]];
                    if (t[1] < 0 || t[1] >= room) bad = "mode " + mode + " at " + at + " key " + key + " of " + rows + "/" + tiles + "/" + more + " -> " + Arrays.toString(t);
                    if (t[2] == 1 && key != ScreenRooms.OK) bad = "an arrow did something: mode " + mode + " key " + key;
                    if (key != ScreenRooms.BACK && t[0] == ScreenRooms.OUT) bad = "an arrow left the page";
                    if (mode == ScreenRooms.MORE && key != ScreenRooms.BACK && t[0] != ScreenRooms.MORE) bad = "an arrow left the rare rows";
                }
                for (int at = 0; at < n; at++) {   // Back, from anywhere: out in at most four presses
                    int[] t = {mode, at, 0};
                    int k = 0;
                    while (t[0] != ScreenRooms.OUT && k < 9) { t = ScreenRooms.next(t[0], t[1], ScreenRooms.BACK, doors, rows, tiles, more, Math.min(at, rows - 1), 0); k++; }
                    if (k > 4) bad = "Back does not get out of mode " + mode;
                }
                for (int at = 0; at < n; at++) for (int want = 0; want < n; want++) {   // every place of a list is reached from every other with the arrows
                    int[] t = {mode, at, 0};
                    int fwd = mode == ScreenRooms.DOORS || mode == ScreenRooms.STRIP ? ScreenRooms.TOWARD : ScreenRooms.DOWN, bwd = fwd == ScreenRooms.TOWARD ? ScreenRooms.AWAY : ScreenRooms.UP;
                    for (int k = 0; k < n && t[1] != want; k++) t = ScreenRooms.next(t[0], t[1], t[1] < want ? fwd : bwd, doors, rows, tiles, more, 0, 0);
                    if (t[0] != mode || t[1] != want) bad = "mode " + mode + ": " + want + " not reached from " + at;
                }
            }
        }
        System.out.println("walk\t" + walked + "\t" + bad);
    }
}
