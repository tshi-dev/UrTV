package sa.urtv.screensaver;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 4.4 «نسخة احتياطية»: the games' settings (the choices, not what was played, never the players' names, never the release pass) as one flat map,
 * and back to their three files («games», «quiz», «gamepacks»). The names here are the backup file's (the home's BackupRule). Plain Java.
 */
final class GamesCopy {
    private GamesCopy() { }

    static final String[] FILES = {"games", "quiz", "gamepacks"};
    /** {name in the copy, file, key in the file, type b|i|s, the highest number allowed} */
    private static final String[][] KEYS = {
        {"sound", "games", "sound", "b"}, {"night", "games", "night", "i", "1"}, {"palette", "games", "palette", "i", "2"}, {"filter", "games", "filter", "i", "1"}, {"simple", "games", "simple", "b"}, {"playBox", "games", "playbox", "b"},
        {"quizCat", "quiz", "cat", "s"}, {"quizLevel", "quiz", "level", "i", "3"}, {"quizCount", "quiz", "count", "i", "2"}, {"quizKids", "quiz", "kids", "b"},
        {"quizSound", "quiz", "sound", "b"},
    };
    private static final String ID = "[a-z0-9-]{1,24}";

    private static boolean fits(Object v, String[] k) {
        if (k[3].equals("b")) return v instanceof Boolean;
        if (k[3].equals("s")) return v instanceof String && ((String) v).length() <= 200;
        return v instanceof Integer && (Integer) v >= 0 && (Integer) v <= Integer.parseInt(k[4]);
    }

    /** files: each file's values by its name */
    static Map<String, Object> flat(Map<String, ? extends Map<String, ?>> files) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String[] k : KEYS) {
            Object v = files.get(k[1]).get(k[2]);
            if (fits(v, k)) out.put(k[0], v);
        }
        for (Map.Entry<String, ?> e : files.get("games").entrySet())
            if (e.getKey().matches("chips\\." + ID) && e.getValue() instanceof String) out.put("chips_" + e.getKey().substring(6), e.getValue());
        for (Map.Entry<String, ?> e : files.get("gamepacks").entrySet())
            if (e.getKey().matches(ID + "\\.mode") && mode(e.getValue())) out.put("packMode_" + e.getKey().substring(0, e.getKey().length() - 5), e.getValue());
        return out;
    }

    private static boolean mode(Object v) { return v instanceof Integer && (Integer) v >= 0 && (Integer) v <= 1; }

    /** what to write, by file (null: remove it, it held nothing when the backup was made); anything unknown, of another type or out of range is left out */
    static Map<String, Map<String, Object>> split(Map<String, ?> flat) {
        Map<String, Map<String, Object>> out = new HashMap<>();
        for (String f : FILES) out.put(f, new LinkedHashMap<String, Object>());
        for (String[] k : KEYS) {
            Object v = flat.get(k[0]);
            if (fits(v, k) || v == null && flat.containsKey(k[0])) out.get(k[1]).put(k[2], v);
        }
        for (Map.Entry<String, ?> e : flat.entrySet()) {
            String n = e.getKey();
            if (n.matches("chips_" + ID) && (e.getValue() == null || e.getValue() instanceof String)) out.get("games").put("chips." + n.substring(6), e.getValue());
            if (n.matches("packMode_" + ID) && (e.getValue() == null || mode(e.getValue()))) out.get("gamepacks").put(n.substring(9) + ".mode", e.getValue());
        }
        return out;
    }
}
