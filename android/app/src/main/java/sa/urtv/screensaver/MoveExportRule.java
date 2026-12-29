package sa.urtv.screensaver;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 4.4 the groundwork for «one app» (4.5 moves this app's data into the home): the list of everything to carry and the one way to read it
 * (MoveExport, ConfigProvider «move_export»). Plain Java (tests/MoveExportRun.java).
 *
 * The list is an ALLOW-LIST of names this class builds itself from known folders and settings files; a caller only ever picks one of those names,
 * so no path of a caller reaches the disk. A link out of the folder is not listed. A settings file is listed as a snapshot in the text of
 * SettingsCopyRule (every key, nothing left out). Never listed: the games' release pass and its key (they are secrets: the code is typed again),
 * and what the app downloads again by itself and holds nothing of the person's (LEFT).
 */
final class MoveExportRule {
    private MoveExportRule() { }

    static final int FORMAT = 1, MAX_FILES = 5000;

    /** the settings files that are carried */
    static final String[] PREFS = {"settings", "hub_seen", "games", "quiz", "gamepacks", "city_keep", "idle_keep", "ram", "counts", "support", "homepeople"};   // support: the supporter's code stays with the TV; ram: «الوضع الخفيف» was on by itself here before 4.4 (it stays); counts: «إحصائية الاستخدام» off stays off

    /** what is not carried, and why: "secret", or "redownload" (made or downloaded again) */
    static final String[][] LEFT = {
        {"prefs/games_release", "secret"}, {"prefs/nextmatch", "redownload"}, {"prefs/clock_check", "redownload"}, {"prefs/own_dark", "redownload"}, {"prefs/saver_net", "redownload"}, {"prefs/city_english", "redownload"},   // saver_net: which download never came up here; city_english: found again from the city
        {"files/photos", "redownload"}, {"files/web", "redownload"}, {"cache", "redownload"}, {"webview", "redownload"},
    };

    private static final String ID = "[A-Za-z0-9_][A-Za-z0-9._-]{0,63}";

    static final class Entry {
        final String name, kind, sha;
        final File file;
        final long size, mtime;
        /** the app could download it again (carried all the same: no network needed after the move) */
        final boolean redownload;
        Entry(String name, String kind, File file, long size, long mtime, String sha, boolean redownload) {
            this.name = name; this.kind = kind; this.file = file; this.size = size; this.mtime = mtime; this.sha = sha; this.redownload = redownload;
        }
    }

    /** only a caller that holds our signature permission AND is signed with our key */
    static boolean allowed(boolean holdsPermission, boolean sameKey) { return holdsPermission && sameKey; }

    /**
     * Everything to carry, by name. Off the main thread: every file is read once for its sha-256. A file deleted while the list is made is
     * left out; one that is there and cannot be read fails the whole list (a move never loses a photo without saying).
     */
    static Map<String, Entry> list(File files, File snapshots, Map<String, ? extends Map<String, ?>> prefs) throws IOException {
        Map<String, Entry> out = new LinkedHashMap<>();
        File[] old = snapshots.listFiles();
        if (old != null) for (File f : old) f.delete();
        if (!snapshots.isDirectory() && !snapshots.mkdirs()) throw new IOException("no folder for the snapshots");
        File snapRoot = snapshots.getCanonicalFile();
        for (String name : PREFS) {
            Map<String, ?> all = prefs.get(name);
            if (all == null || all.isEmpty()) continue;
            File f = new File(snapRoot, name + ".txt");
            try (OutputStream o = new FileOutputStream(f)) { o.write(SettingsCopyRule.encodeAll(all).getBytes("UTF-8")); }
            add(out, snapRoot, f.getName(), "prefs/" + name, "prefs", false);
        }
        File root = files.getCanonicalFile();
        folder(out, root, "own", "[1-9][0-9]{0,3}\\.jpg", "own", false);
        folder(out, root, "own", "[1-9][0-9]{0,3}\\.mask\\.png", "mask", false);
        folder(out, root, "packs", "index\\.json|" + ID + "\\.cover\\.jpg", "pack", true);
        File[] packs = new File(root, "packs").listFiles();
        if (packs != null) {
            java.util.Arrays.sort(packs);
            for (File d : packs) if (d.isDirectory() && d.getName().matches(ID)) folder(out, root, "packs/" + d.getName(), "[1-9][0-9]{0,3}\\.jpg|credits\\.json", "pack", true);
        }
        folder(out, root, "gamepacks", "index\\.json|" + ID + "\\.gb", "gamepack", true);
        folder(out, root, "content", ID + "\\.json", "content", true);
        folder(out, root, "", "quiz-bank\\.json|game-" + ID + "\\.json", "content", true);
        return out;
    }

    private static void folder(Map<String, Entry> out, File root, String sub, String names, String kind, boolean redownload) throws IOException {
        String[] all = (sub.isEmpty() ? root : new File(root, sub)).list();
        if (all == null) return;
        java.util.Arrays.sort(all);
        Pattern p = Pattern.compile(names);
        for (String n : all) if (p.matcher(n).matches()) {
            String rel = sub.isEmpty() ? n : sub + "/" + n;
            add(out, root, rel, rel, kind, redownload);
        }
    }

    private static void add(Map<String, Entry> out, File root, String rel, String name, String kind, boolean redownload) throws IOException {
        File f = new File(root, rel);
        if (!plain(root, f, rel)) return;
        if (out.size() >= MAX_FILES) throw new IOException("too many files");
        long mtime = f.lastModified(), size = 0;
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) { md.update(buf, 0, n); size += n; }
        } catch (IOException e) {
            if (!f.exists()) return;
            throw e;
        }
        StringBuilder sha = new StringBuilder(64);
        for (byte b : md.digest()) sha.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        out.put(name, new Entry(name, kind, f, size, mtime, sha.toString(), redownload));
    }

    /** a real file where its name says: not a link, nor under a linked folder */
    private static boolean plain(File root, File f, String rel) throws IOException {
        return f.isFile() && f.getCanonicalPath().equals(root.getPath() + File.separator + rel.replace('/', File.separatorChar));
    }

    /** the file of a listed name, unchanged since the list; null: not listed, gone, changed (list again) or now a link */
    static File open(Map<String, Entry> listed, String name) {
        Entry e = listed == null || name == null ? null : listed.get(name);
        if (e == null) return null;
        try {
            if (!e.file.isFile() || !e.file.getCanonicalPath().equals(e.file.getPath())) return null;
        } catch (IOException x) {
            return null;
        }
        return e.file.length() == e.size && e.file.lastModified() == e.mtime ? e.file : null;
    }

    /** {"format":1,"files":[{name,kind,size,mtime,sha256,redownload}],"left":[{name,why}]}; every name is one of our own patterns: nothing to escape */
    static String json(Map<String, Entry> listed) {
        StringBuilder b = new StringBuilder("{\"format\":").append(FORMAT).append(",\"files\":[");
        int i = 0;
        for (Entry e : listed.values())
            b.append(i++ > 0 ? "," : "").append("{\"name\":\"").append(e.name).append("\",\"kind\":\"").append(e.kind).append("\",\"size\":").append(e.size)
                    .append(",\"mtime\":").append(e.mtime).append(",\"sha256\":\"").append(e.sha).append("\",\"redownload\":").append(e.redownload).append('}');
        b.append("],\"left\":[");
        for (int k = 0; k < LEFT.length; k++) b.append(k > 0 ? "," : "").append("{\"name\":\"").append(LEFT[k][0]).append("\",\"why\":\"").append(LEFT[k][1]).append("\"}");
        return b.append("]}").toString();
    }
}
