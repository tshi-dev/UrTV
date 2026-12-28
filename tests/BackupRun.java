package sa.urtv.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** For tests/backup_test.py: BackupRule on a plain JVM. Prints "name = value" lines; the copy text for the screensaver's own reader goes to args[0]. */
public final class BackupRun {
    static final StringBuilder out = new StringBuilder();

    static void put(String k, Object v) { out.append(k).append(" = ").append(String.valueOf(v).replace("\n", "\\n")).append('\n'); }

    /** R-1088: the pictures of apps: by package, only what reads as a picture's text; one that did not fit is not in the file and is not said to be none */
    static void icons() {
        String pic = new String(new char[9000]).replace('\0', 'A') + "_-9", big = new String(new char[BackupRule.MAX_ICON + 1]).replace('\0', 'A');
        Map<String, Map<String, ?>> all = new LinkedHashMap<>();
        all.put(BackupRule.HOME, map("names", "com.a.tv|أفلام\n"));
        all.put(BackupRule.ICONS, map("com.a.tv", pic, "com.b_1.tv", pic, "bad key/..", pic, "com.c", "<svg>", "com.d", big));
        BackupRule.Read r = BackupRule.decode(BackupRule.encode(all, "", ""));
        put("icons_read", r.values.get(BackupRule.ICONS).keySet() + " " + pic.equals(r.values.get(BackupRule.ICONS).get("com.a.tv")) + " " + r.values.get(BackupRule.HOME).get("names") + " " + r.unset.containsKey(BackupRule.ICONS));
        all.put(BackupRule.ICONS, map("com.a.tv", pic));
        r = BackupRule.decode(BackupRule.encode(all, "", ""));
        Map<String, Map<String, ?>> here = new LinkedHashMap<>();
        here.put(BackupRule.HOME, map());
        here.put(BackupRule.ICONS, map("com.a.tv", pic.replace('A', 'B'), "com.z", pic));
        Map<String, Object> w = BackupRule.toWrite(BackupRule.changes(here, r), BackupRule.ICONS);
        put("icons_back", pic.equals(w.get("com.a.tv")) + " " + w.keySet() + " " + (w.get("com.z") == null) + " " + BackupRule.summary(BackupRule.changes(here, r), true));
    }

    /** the sections added later: «مركز التحكم», the duas, the games, the taught buttons, the reciter and station, the phone message */
    static void later(Map<String, Map<String, ?>> old) {
        Map<String, Map<String, ?>> all = new LinkedHashMap<>();
        all.put(BackupRule.HOME, map("phone_message", false, "phone_message_over_apps", false));
        all.put(BackupRule.ADHAN, map("reciter", "afasy", "station", 3, "station_order", 2, "surah", 18));
        all.put(BackupRule.CONTROL, map("blocks", "net,games", "rows", "games,net", "off", "speed", "known", "apps", "layout", "tall", "sound_t", 5L));
        String duas = "[{\"id\":1,\"name\":\"" + new String(new char[9000]).replace('\0', 'x') + "\"}]";
        all.put(BackupRule.DUAS, map("items", duas));
        all.put(BackupRule.GAMES, map("sound", false, "night", 1, "chips_missing-word", "a=1", "packMode_quiz-a", 1, "names_teams", "x"));
        all.put(BackupRule.TAUGHT, map("model", "TCL A", "keys", "190:55=@settings", "names", "190:55=#1"));
        icons();
        String file = BackupRule.encode(all, "", "");
        BackupRule.Read r = BackupRule.decode(file);
        put("new_read", r.ok() && r.ignored == 0);
        put("new_control", r.values.get(BackupRule.CONTROL));
        put("new_games", r.values.get(BackupRule.GAMES));
        put("new_adhan", r.values.get(BackupRule.ADHAN));
        put("new_home", r.values.get(BackupRule.HOME));
        put("new_duas_whole", duas.equals(r.values.get(BackupRule.DUAS).get("items")));
        put("new_same", BackupRule.changes(all, r).size());

        Map<String, Map<String, ?>> fresh = new LinkedHashMap<>();
        fresh.put(BackupRule.TAUGHT, map("model", "TCL A", "keys", "", "names", ""));
        fresh.put(BackupRule.GAMES, map());
        List<BackupRule.Change> same = BackupRule.changes(fresh, r);
        put("same_model", BackupRule.toWrite(same, BackupRule.TAUGHT).keySet() + " " + BackupRule.otherModel(fresh, r));
        put("new_summary", BackupRule.summary(same, true));
        fresh.put(BackupRule.TAUGHT, map("model", "Sony B", "keys", "", "names", ""));
        put("other_model", BackupRule.toWrite(BackupRule.changes(fresh, r), BackupRule.TAUGHT) + " " + BackupRule.otherModel(fresh, r));
        fresh.remove(BackupRule.GAMES);
        put("old_saver_games", BackupRule.toWrite(BackupRule.changes(fresh, r), BackupRule.GAMES));

        Map<String, Map<String, ?>> none = new LinkedHashMap<>();
        none.put(BackupRule.DUAS, map("items", ""));
        none.put(BackupRule.TAUGHT, map("model", "TCL A", "keys", "", "names", ""));
        none.put(BackupRule.HOME, map("dock", "a.b"));
        String bare = BackupRule.encode(none, "", "");
        put("none_left_out", !bare.contains("\"duas\"") && !bare.contains("\"taught\""));
        BackupRule.Read before = BackupRule.decode("{\"urtv_backup\":1,\"home\":{\"dock\":[\"s\",\"a.b\"]}}");
        put("older_file", before.ok() + " " + before.values.keySet() + " " + BackupRule.otherModel(fresh, before));

        Map<Integer, String> here = new LinkedHashMap<>();
        here.put(3, "other");
        here.put(7, "mine");
        put("dua_sounds", BackupRule.duaSound("a:7", "mine", here) + "," + BackupRule.duaSound("a:3", "mine", here) + ",[" + BackupRule.duaSound("a:3", "gone", here)
                + "]," + BackupRule.duaSound("q:afasy:18", "", here));
    }

    /** R-639: what was at its default when the file was made goes back to it */
    static void unset(String copyTo) throws Exception {
        Map<String, Map<String, ?>> then = new LinkedHashMap<>();
        then.put(BackupRule.SAVER, map("clock24", true, "keyApp_red", "a.b", "matchApp", "https://x.example/a", "tasks", "x"));
        then.put(BackupRule.HOME, map());
        then.put(BackupRule.ADHAN, map("station", 0, "station_order", 2, "iqama_sound", "a7", "ps_3", false));
        then.put(BackupRule.GAMES, map("simple", true));
        then.put(BackupRule.CONTROL, map());
        then.put(BackupRule.DUAS, map("items", "[]"));
        then.put(BackupRule.TAUGHT, map("model", "TCL A", "keys", "190:55=@settings"));
        BackupRule.Read r = BackupRule.decode(BackupRule.encode(then, "", ""));
        put("unset_named", r.ok() && r.ignored == 0 && r.unset.get(BackupRule.SAVER).contains("look") && r.unset.get(BackupRule.SAVER).contains("keyApp_*") && r.unset.get(BackupRule.HOME).contains("hidden"));
        put("unset_not_named", !r.unset.get(BackupRule.SAVER).contains("clock24") && !r.unset.get(BackupRule.SAVER).contains("matchApp") && !r.unset.get(BackupRule.SAVER).contains("startSeen")
                && !r.unset.get(BackupRule.ADHAN).contains("iqama_sound") && !r.unset.containsKey(BackupRule.DUAS) && !r.unset.containsKey(BackupRule.TAUGHT));
        put("unset_same", BackupRule.changes(then, r).size());
        put("own_sound", r.values.get(BackupRule.ADHAN));

        Map<String, Map<String, ?>> now = new LinkedHashMap<>();
        now.put(BackupRule.SAVER, map("clock24", true, "look", "glass", "cityName", "جدة", "keyApp_red", "a.b", "keyApp_blue", "c.d", "matchApp", "c.d", "tasks", "y", "updateChannel", "beta", "startSeen", true));
        now.put(BackupRule.HOME, map("dock", "a.b", "hidden", "c.d", "family_dns_last", "x"));
        now.put(BackupRule.ADHAN, map("station", 0, "station_order", 2, "iqama_sound", "a2", "ps_3", false, "ps_4", false, "adhan_own", true));
        now.put(BackupRule.GAMES, map("simple", true, "chips_a", "x"));
        now.put(BackupRule.CONTROL, map("layout", "wide"));
        now.put(BackupRule.DUAS, map("items", "[]"));
        now.put(BackupRule.TAUGHT, map("model", "TCL A", "keys", "190:55=@settings", "names", "n"));
        List<BackupRule.Change> ch = BackupRule.changes(now, r);
        List<String> keys = new ArrayList<>();
        for (BackupRule.Change c : ch) keys.add(c.section + ":" + c.key + (c.after == null ? "-" : "+"));
        put("unset_changes", keys);
        put("unset_summary", BackupRule.summary(ch, true));
        String copy = BackupRule.toCopy(BackupRule.toWrite(ch, BackupRule.SAVER));
        put("unset_copy", copy);
        if (copyTo != null) java.nio.file.Files.write(java.nio.file.Paths.get(copyTo), copy.getBytes("UTF-8"));
        now.remove(BackupRule.SAVER);
        now.remove(BackupRule.GAMES);
        put("unset_no_answer", BackupRule.toWrite(BackupRule.changes(now, r), BackupRule.SAVER).containsValue(null) || !BackupRule.toWrite(BackupRule.changes(now, r), BackupRule.GAMES).isEmpty());

        BackupRule.Read bad = BackupRule.decode("{\"urtv_backup\":1,\"unset\":{\"saver\":\"look clock24 tasks updateChannel autoUpdate pin * ps_*  startSeen\",\"home\":\"dock\",\"adhan\":[\"ps_*\"],\"Parental\":\"pin\","
                + "\"duas\":\"items\"},\"saver\":{\"clock24\":[\"b\",false]},\"duas\":{}}");
        put("unset_bad", bad.unset);
        Map<String, Map<String, ?>> tv = new LinkedHashMap<>();
        tv.put(BackupRule.SAVER, map("look", "glass", "clock24", true, "tasks", "x", "updateChannel", "beta", "pin", "1"));
        tv.put(BackupRule.HOME, map("dock", "a"));
        tv.put(BackupRule.DUAS, map("items", "[1]"));
        put("unset_bad_changes", BackupRule.toWrite(BackupRule.changes(tv, bad), BackupRule.SAVER) + " " + BackupRule.changes(tv, bad).size());
        put("unset_only", BackupRule.decode("{\"urtv_backup\":1,\"unset\":{\"home\":\"dock\"},\"home\":{}}").ok());
        BackupRule.Read odd = BackupRule.decode("{\"urtv_backup\":1,\"adhan\":{\"station\":[\"i\",\"-1\"],\"iqama_sound\":[\"s\",\"a7\"],\"adhan_on\":[\"b\",true]}}");
        put("odd_adhan", odd.values.get(BackupRule.ADHAN) + " " + BackupRule.decode("{\"urtv_backup\":1,\"adhan\":{\"iqama_sound\":[\"s\",\"chime\"],\"station\":[\"i\",\"3\"]}}").values.get(BackupRule.ADHAN));
    }

    /** R-1077: a home's settings restored on this TV: what is written, as {key=value} */
    static String home(Map<String, Object> tv, String made) {
        Map<String, Map<String, ?>> now = new LinkedHashMap<>();
        now.put(BackupRule.HOME, tv);
        return String.valueOf(BackupRule.toWrite(BackupRule.changes(now, BackupRule.decode(made)), BackupRule.HOME));
    }

    static void gamesTile() {
        String head = "{\"urtv_backup\":1,\"home\":{", old = head + "\"dock\":[\"s\",\"a.b,c.d\"]}}", of439 = head + "\"dock\":[\"s\",\"a.b,c.d\"]},\"unset\":{\"home\":\"hidden\"}}";
        put("tile_old", home(map("dock", "c.d,@games", "games_tile", true), old) + " " + home(map("dock", "c.d,@games", "games_tile", true), of439));
        put("tile_old_default", home(map("dock", "c.d,@games", "games_tile", true), head + "},\"unset\":{\"home\":\"dock dock_exact\"}}"));
        put("tile_old_same_row", home(map("dock", "a.b,c.d", "games_tile", true), old));
        put("tile_never_saved", home(map("dock", "c.d"), old));
        Map<String, Map<String, ?>> mine = new LinkedHashMap<>();
        mine.put(BackupRule.HOME, map("dock", "a.b,c.d", "games_tile", true, "hidden", "@games"));
        put("tile_taken_out", home(map("dock", "c.d,@games", "games_tile", true), BackupRule.encode(mine, "2026-12-26 22:00", "4.4")));
        mine.put(BackupRule.HOME, map("dock", "a.b,c.d"));
        put("tile_updated_only", home(map("dock", "c.d,@games", "games_tile", true), BackupRule.encode(mine, "2026-12-26 22:00", "4.4")));
    }

    /** 4.5: a khatma's text: its id, how many of its parts are read, its number of the last change */
    static String khatma(String id, int read, int rev) {
        StringBuilder b = new StringBuilder("1|" + id + "|||" + rev + "|0|3|0|1:أبوي,2:نورة|");
        for (int i = 1; i <= 30; i++) b.append(i > 1 ? "," : "").append(i <= read ? "d1." + i : "f");
        return b.toString();
    }

    /** what a copy with this khatma (null: a copy that knows none) and these finished days changes on a TV with that one: the keys, then whether the page says that the TV's stays */
    static String back(String tv, String tvPast, String copy, String copyPast) {
        Map<String, Map<String, ?>> then = new LinkedHashMap<>(), now = new LinkedHashMap<>();
        then.put(BackupRule.SAVER, copy == null ? map("look", "glass") : map("look", "glass", "khatma", copy, "khatmaPast", copyPast));
        now.put(BackupRule.SAVER, tv == null ? map("look", "couch") : map("look", "couch", "khatma", tv, "khatmaPast", tvPast));
        BackupRule.Read r = BackupRule.decode(BackupRule.encode(then, "", ""));
        List<String> keys = new ArrayList<>();
        for (BackupRule.Change c : BackupRule.changes(now, r)) keys.add(c.key + (c.after == null ? "-" : ""));
        return keys + " " + BackupRule.khatmaStays(now, r);
    }

    /** B1: an older copy and the khatma that is running now */
    static void khatmas() {
        String run = khatma("new", 25, 40);
        put("khatma_between", back(run, "2026-12-01", khatma("", 0, 30), ""));
        put("khatma_earlier", back(run, "2026-12-01", khatma("old", 3, 12), ""));
        put("khatma_same_older", back(run, "2026-12-01", khatma("new", 3, 12), "2026-12-01"));
        put("khatma_same_further", back(khatma("new", 3, 12), "2026-12-01", run, "2026-12-01"));
        put("khatma_none_here", back(null, null, run, "2026-12-01"));
        put("khatma_ended_here", back(khatma("", 0, 50), "2026-12-01", khatma("old", 3, 12), ""));
        put("khatma_finished_here", back(khatma("new", 30, 45).replace("|new||", "|new|2026-12-20|"), "2026-12-01", khatma("old", 3, 12), ""));
        put("khatma_same", back(run, "2026-12-01", run, "2026-12-01"));
        put("khatma_old_app", back(run, "2026-12-01", null, null));
    }

    static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    public static void main(String[] args) throws Exception {
        Map<String, Object> saver = new LinkedHashMap<>();
        saver.put("look", "glass");
        saver.put("clock24", true);
        saver.put("cityName", "الرياض");
        saver.put("cityLat", "24.6877");
        saver.put("hijriOffset", 1);
        saver.put("keyApp_youtube", "com.google.android.youtube.tv");
        saver.put("surfacePercent2", 70);
        saver.put("tasks", "[{\"t\":\"buy milk\"}]");        // private notes: never
        saver.put("taskSeq", 7L);
        saver.put("updateChannel", "beta");                  // never
        saver.put("autoUpdate", false);                      // never
        saver.put("pin", "1234");                            // not a known key: never
        saver.put("matchApp", "https://evil.example/x.m3u"); // a web address: never
        saver.put("look_wrong_type", 5);
        saver.put("clock24x", true);
        saver.put("keyApp_../../x", "pkg");                  // a prefix with a bad tail
        saver.put("greeting", "yes");                        // wrong type for a boolean key
        Map<String, Object> home = new LinkedHashMap<>();
        home.put("dock", "com.netflix.ninja,com.google.android.youtube.tv");
        home.put("hidden", "com.example.ads");
        home.put("dock_exact", false);
        home.put("sport_hide", "tb"); home.put("sport_league", "4668"); home.put("sport_prayer_off", true);
        home.put("key_app_netflix", "com.netflix.ninja");
        home.put("key_apps_tv", "youtube=,netflix=");          // a sync state: never
        home.put("family_dns_last", "RUNNING");
        Map<String, Object> adhan = new LinkedHashMap<>();
        adhan.put("adhan_voice", 3);
        adhan.put("adhan_on", true);
        adhan.put("pp_2", "1");
        adhan.put("ps_6", false);
        adhan.put("adhan_own", true);                        // the person's own recording: never
        adhan.put("adhan_at", 1763300000000L);              // a time of what played: never
        adhan.put("position", 1200);
        Map<String, Map<String, ?>> all = new LinkedHashMap<>();
        all.put(BackupRule.SAVER, saver);
        all.put(BackupRule.HOME, home);
        all.put(BackupRule.ADHAN, adhan);

        String file = BackupRule.encode(all, "2026-12-01 10:20", "4.4.0");
        put("file", file);
        BackupRule.Read r = BackupRule.decode(file);
        put("read_ok", r.ok());
        put("read_count", r.count());
        put("read_saver", r.values.get(BackupRule.SAVER));
        put("read_home", r.values.get(BackupRule.HOME));
        put("read_adhan", r.values.get(BackupRule.ADHAN));
        put("read_made", r.made);
        put("types", r.values.get(BackupRule.SAVER).get("hijriOffset").getClass().getSimpleName() + "," + r.values.get(BackupRule.SAVER).get("clock24").getClass().getSimpleName());

        // versioned: unknown keys and sections ignored, a newer format refused whole
        String later = file.replace("\"urtv_backup\":1", "\"urtv_backup\":1,\"photos\":{\"x\":[\"s\",\"y\"]}").replace("\"look\":", "\"lookOfTheFuture\":[\"s\",\"z\"],\"look\":");
        BackupRule.Read rl = BackupRule.decode(later);
        put("later_ok", rl.ok());
        put("later_ignored", rl.ignored);
        put("later_count_same", rl.count() == r.count());
        put("newer", BackupRule.decode(file.replace("\"urtv_backup\":1", "\"urtv_backup\":2")).error);
        put("junk", BackupRule.decode("hello").error);
        put("not_ours", BackupRule.decode("{\"a\":1}").error);
        put("empty", BackupRule.decode("{\"urtv_backup\":1,\"saver\":{\"tasks\":[\"s\",\"x\"]}}").error);
        StringBuilder big = new StringBuilder("{\"urtv_backup\":1,\"x\":\"");
        while (big.length() < BackupRule.MAX_CHARS + 10) big.append("aaaaaaaaaa");
        put("too_big", BackupRule.decode(big.append("\"}").toString()).error);
        put("bom", BackupRule.decode("\uFEFF" + file).ok());
        put("url_in_file", BackupRule.decode("{\"urtv_backup\":1,\"saver\":{\"look\":[\"s\",\"glass\"],\"matchApp\":[\"s\",\"http://x.example/a\"]}}").values.get(BackupRule.SAVER));
        put("wrong_type_in_file", BackupRule.decode("{\"urtv_backup\":1,\"saver\":{\"look\":[\"s\",\"glass\"],\"clock24\":[\"s\",\"true\"],\"hijriOffset\":[\"i\",\"x1\"]}}").values.get(BackupRule.SAVER));

        // what a restore changes
        Map<String, Object> nowSaver = new LinkedHashMap<>(saver);
        nowSaver.put("look", "couch");
        nowSaver.put("cityName", "جدة");
        nowSaver.remove("hijriOffset");
        Map<String, Object> nowAdhan = new LinkedHashMap<>(adhan);
        nowAdhan.put("adhan_voice", 5);
        Map<String, Map<String, ?>> now = new LinkedHashMap<>();
        now.put(BackupRule.SAVER, nowSaver);
        now.put(BackupRule.HOME, home);
        now.put(BackupRule.ADHAN, nowAdhan);
        List<BackupRule.Change> ch = BackupRule.changes(now, r);
        List<String> keys = new ArrayList<>();
        for (BackupRule.Change c : ch) keys.add(c.section + ":" + c.key);
        put("changes", keys);
        put("summary", BackupRule.summary(ch, false));
        put("summary_latin", BackupRule.summary(ch, true));
        put("to_write_saver", BackupRule.toWrite(ch, BackupRule.SAVER));
        put("count_1", BackupRule.count(1, false));
        put("count_2", BackupRule.count(2, false));
        put("count_5", BackupRule.count(5, false));
        put("count_11", BackupRule.count(11, true));
        put("count_103", BackupRule.count(103, true));
        put("same", BackupRule.changes(all, r).size());
        put("made_ar", BackupRule.madeLine("2026-12-01 17:38", false));
        put("made_latin", BackupRule.madeLine("2026-03-09", true));
        put("made_bad", "[" + BackupRule.madeLine("yesterday", false) + BackupRule.madeLine("2026-13-01 10:00", false) + "]");

        later(all);
        khatmas();
        unset(args.length > 1 ? args[1] : null);
        gamesTile();

        // the screensaver's copy format, both ways
        String copy = BackupRule.toCopy(BackupRule.toWrite(ch, BackupRule.SAVER));
        put("copy", copy);
        put("from_copy", BackupRule.fromCopy("b\tclock24\ttrue\ni\thijriOffset\t-1\ns\tcityName\tالرياض\\tx\nS\tset\ta\tb\nl\tlong\t9\nf\tfl\t0.5\nb\tbad\tyes\n"));
        if (args.length > 0) java.nio.file.Files.write(java.nio.file.Paths.get(args[0]), (copy + "s\tgreeting_name\tعلاء\\n\\t\\\\\n").getBytes("UTF-8"));
        System.out.print(out);
    }
}
