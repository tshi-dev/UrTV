package sa.urtv.screensaver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** For tests/move_export_test.py: MoveExportRule on a stand-in folder (args[0], empty). Prints PASS / FAIL lines. */
public final class MoveExportRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }

    static File put(File root, String rel, byte[] b, long mtime) throws Exception {
        File f = new File(root, rel);
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(b); }
        f.setLastModified(mtime);
        return f;
    }

    static String sha(byte[] b) throws Exception {
        return String.format("%064x", new java.math.BigInteger(1, MessageDigest.getInstance("SHA-256").digest(b)));
    }

    public static void main(String[] args) throws Exception {
        File base = new File(args[0]), files = new File(base, "files"), snaps = new File(base, "cache/move_export");
        Map<String, Map<String, Object>> prefs = new LinkedHashMap<>();
        files.mkdirs();
        Map<String, MoveExportRule.Entry> l = MoveExportRule.list(files, snaps, prefs);
        check("an empty TV: an empty list", l.isEmpty() && MoveExportRule.json(l).startsWith("{\"format\":1,\"files\":[],"));

        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("cityName", "الرياض\tx");
        settings.put("updateChannel", "beta");
        settings.put("clock24", true);
        settings.put("taskSeq", 7L);
        settings.put("set", new java.util.LinkedHashSet<>(java.util.Arrays.asList("a", "b")));
        prefs.put("settings", settings);
        Map<String, Object> pass = new LinkedHashMap<>();
        pass.put("key", "SECRETKEY");
        prefs.put("games_release", pass);
        String[] want = {"own/1.jpg", "own/1.mask.png", "own/2.jpg", "packs/index.json", "packs/sea.cover.jpg", "packs/sea/1.jpg", "packs/sea/credits.json",
                "gamepacks/quiz-a.gb", "content/games-release.json", "quiz-bank.json", "game-khanat.json"};
        int i = 0;
        for (String n : want) put(files, n, ("bytes of " + n).getBytes("UTF-8"), 1700000000000L + 1000 * i++);
        for (String n : new String[] {"own/in.tmp", "own/add.tmp", "photos/x.jpg", "web/tv.html", "packs/sea/note.txt", "secret.json"}) put(files, n, new byte[] {1}, 1700000000000L);
        File outside = put(base, "outside/secret", "not ours".getBytes("UTF-8"), 1700000000000L);
        Files.createSymbolicLink(new File(files, "own/3.jpg").toPath(), outside.toPath());
        put(base, "outside/pack/1.jpg", new byte[] {2}, 1700000000000L);
        Files.createSymbolicLink(new File(files, "packs/linked").toPath(), new File(base, "outside/pack").toPath());

        l = MoveExportRule.list(files, snaps, prefs);
        StringBuilder names = new StringBuilder();
        for (String n : want) names.append(n).append(' ');
        java.util.Set<String> expected = new java.util.TreeSet<>(java.util.Arrays.asList(want));
        expected.add("prefs/settings");
        check("listed: exactly the carried files (no temporary, cache or unknown file, no link out, no secret)", new java.util.TreeSet<>(l.keySet()).equals(expected));
        boolean same = true;
        for (String n : want) {
            MoveExportRule.Entry e = l.get(n);
            File f = MoveExportRule.open(l, n), copy = new File(base, "copy/" + n);
            if (e == null || f == null) { same = false; continue; }
            byte[] b = Files.readAllBytes(f.toPath());
            put(new File(base, "copy"), n, b, e.mtime);
            same &= java.util.Arrays.equals(b, ("bytes of " + n).getBytes("UTF-8")) && sha(b).equals(e.sha) && e.size == b.length
                    && copy.lastModified() == new File(files, n).lastModified();
        }
        check("round trip: every listed file byte equal, its sha-256, size and date right", same);
        byte[] snap = Files.readAllBytes(MoveExportRule.open(l, "prefs/settings").toPath());
        Map<String, Object> back = SettingsCopyRule.decode(new String(snap, "UTF-8"));
        check("round trip: the settings come back with every key and type but the two the reader never takes (the channel is still in the text)",
                sha(snap).equals(l.get("prefs/settings").sha) && back.get("cityName").equals("الرياض\tx") && back.get("taskSeq").equals(7L)
                && back.get("set").equals(settings.get("set")) && back.get("clock24").equals(true) && new String(snap, "UTF-8").contains("updateChannel\tbeta"));
        String json = MoveExportRule.json(l);
        check("the list: the kinds, what downloads again, what is left and why; no secret in it",
                json.contains("\"name\":\"own/1.mask.png\",\"kind\":\"mask\"") && json.contains("\"kind\":\"gamepack\"")
                && json.contains("{\"name\":\"prefs/games_release\",\"why\":\"secret\"}") && !json.contains("SECRETKEY")
                && l.get("packs/sea/1.jpg").redownload && !l.get("own/1.jpg").redownload && !l.get("prefs/settings").redownload);

        boolean refused = true;
        for (String bad : new String[] {null, "", "own/3.jpg", "own/in.tmp", "secret.json", "../outside/secret", "own/../secret.json", "own/./1.jpg", "/etc/hosts",
                "packs/linked/1.jpg", "prefs/games_release", "prefs/../settings", "shared_prefs/settings.xml", "OWN/1.JPG"})
            refused &= MoveExportRule.open(l, bad) == null;
        check("bad names refused: only a listed name opens", refused && MoveExportRule.open(null, "own/1.jpg") == null);

        put(files, "own/1.jpg", "another photo now".getBytes("UTF-8"), 1700000000000L);
        new File(files, "own/2.jpg").delete();
        new File(files, "quiz-bank.json").delete();
        Files.createSymbolicLink(new File(files, "quiz-bank.json").toPath(), outside.toPath());
        check("changed, gone or turned into a link between the list and the open: refused",
                MoveExportRule.open(l, "own/1.jpg") == null && MoveExportRule.open(l, "own/2.jpg") == null && MoveExportRule.open(l, "quiz-bank.json") == null);

        File big = new File(files, "own/4.jpg");
        try (RandomAccessFile r = new RandomAccessFile(big, "rw")) { r.setLength(300L << 20); }
        l = MoveExportRule.list(files, snaps, prefs);
        check("a 300 MB file is listed in a 32 MB heap (read as a stream)", Runtime.getRuntime().maxMemory() < (64L << 20) && l.get("own/4.jpg").size == 300L << 20);

        check("a caller without our permission, or signed with another key, is refused",
                MoveExportRule.allowed(true, true) && !MoveExportRule.allowed(true, false) && !MoveExportRule.allowed(false, true) && !MoveExportRule.allowed(false, false));
        System.exit(failed == 0 ? 0 : 1);
    }
}
