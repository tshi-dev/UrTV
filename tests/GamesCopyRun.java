package sa.urtv.screensaver;

import java.util.LinkedHashMap;
import java.util.Map;

/** For tests/backup_test.py: GamesCopy there and back. */
public final class GamesCopyRun {
    static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    public static void main(String[] args) {
        Map<String, Map<String, Object>> tv = new LinkedHashMap<>();
        tv.put("games", map("sound", false, "simple", true, "night", 1, "palette", 2, "filter", 0, "chips.missing-word", "r=2", "last", "domino", "names.teams", "A", "recent.x", "1"));
        tv.put("quiz", map("cat", "mix", "level", 2, "count", 0, "kids", true, "sound", false, "rev", 9L, "recent", "1,2"));
        tv.put("gamepacks", map("quiz-a.mode", 1, "quiz-a.used", 5L, "quiz-a.ver", 2));
        Map<String, Object> flat = GamesCopy.flat(tv);
        boolean ok = flat.size() == 12 && !flat.toString().contains("teams") && !flat.toString().contains("recent");
        Map<String, Map<String, Object>> back = GamesCopy.split(flat);
        for (String f : GamesCopy.FILES) for (Map.Entry<String, Object> e : back.get(f).entrySet()) ok &= e.getValue().equals(tv.get(f).get(e.getKey()));
        ok &= back.get("games").size() == 6 && back.get("quiz").size() == 5 && back.get("gamepacks").size() == 1;
        System.out.println((ok ? "PASS " : "FAIL ") + "the games' choices go there and back; no names, no history");
        Map<String, Map<String, Object>> bad = GamesCopy.split(map("quizLevel", 9, "night", "1", "packMode_../x", 1, "chips_a.b", "x", "pass", "k"));
        System.out.println((bad.get("games").isEmpty() && bad.get("quiz").isEmpty() && bad.get("gamepacks").isEmpty() ? "PASS " : "FAIL ")
                + "out of range, another type or an unknown name: nothing written");
        Map<String, Map<String, Object>> gone = GamesCopy.split(map("night", null, "chips_missing-word", null, "packMode_quiz-a", null, "quizCat", "mix", "names_teams", null, "pass", null));
        System.out.println((gone.toString().contains("night=null") && gone.get("games").keySet().equals(new java.util.HashSet<>(java.util.Arrays.asList("night", "chips.missing-word")))
                && gone.get("gamepacks").containsKey("quiz-a.mode") && gone.get("quiz").toString().equals("{cat=mix}") ? "PASS " : "FAIL ")
                + "a choice that was not made when the backup was: removed from its own file; an unknown name never");
    }
}
