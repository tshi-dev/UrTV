package sa.urtv.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** For tests/backup_test.py: BackupRule on a plain JVM. Prints "name = value" lines; the copy text for the screensaver's own reader goes to args[0]. */
public final class BackupRun {
    static final StringBuilder out = new StringBuilder();

    static void put(String k, Object v) { out.append(k).append(" = ").append(String.valueOf(v).replace("\n", "\\n")).append('\n'); }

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

        // the screensaver's copy format, both ways
        String copy = BackupRule.toCopy(BackupRule.toWrite(ch, BackupRule.SAVER));
        put("copy", copy);
        put("from_copy", BackupRule.fromCopy("b\tclock24\ttrue\ni\thijriOffset\t-1\ns\tcityName\tالرياض\\tx\nS\tset\ta\tb\nl\tlong\t9\nf\tfl\t0.5\nb\tbad\tyes\n"));
        if (args.length > 0) java.nio.file.Files.write(java.nio.file.Paths.get(args[0]), (copy + "s\tgreeting_name\tعلاء\\n\\t\\\\\n").getBytes("UTF-8"));
        System.out.print(out);
    }
}
