package sa.urtv.screensaver.games.reciter;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * The hundred clips of «من القارئ؟» on this TV (docs/GAMES-QURAN.md; no Android, tests/ReciterTest.java runs it against a small server): which hundred, what has come, what was played. Nothing is downloaded before
 * the person says so (`accept`). One clip after the other, each written whole (a temporary name, then renamed); a cut goes on where it stopped. A played clip is not asked again; when the hundred is finished
 * a new hundred takes its place: its first clip is fetched before the old ones are deleted, so without a network nothing is lost, and the two are never on the TV together. When every clip of the table was
 * used once the order starts again, mixed anew.
 */
public final class ReciterPack {
    public static final int SIZE = 100, KNOWN = 60;
    /** nobody played for 14 days: the clips go (the packs' own rule), unless the person said «خلّه دايم» */
    public static final long UNUSED_MS = 14L * 24 * 3600 * 1000;

    /** the bytes `from`..`to` of a file of `size` bytes. An IOException: no network now, try later. Null: the server answered but this is not the file (another size, no ranges, gone). */
    public interface Fetch { byte[] get(String reciter, String name, long from, long to, long size) throws IOException; }
    /** whether the TV has room for so many bytes more */
    public interface Room { boolean ok(long bytes); }
    public enum Stop { DONE, STOPPED, NO_NETWORK, NO_ROOM }

    private final File dir; private final Map<String, ReciterClips.Clip> byId; private final List<ReciterClips.Clip> all; private final Random rnd;
    private final Set<String> pack = new LinkedHashSet<>(), next = new LinkedHashSet<>(), played = new LinkedHashSet<>(), used = new LinkedHashSet<>(), bad = new LinkedHashSet<>(), here = new LinkedHashSet<>();
    private boolean accepted, paused, keep; private long lastUsed;
    private volatile boolean stop;

    private final Executor disk;   // writes the small state file: on the TV a thread of its own, one write after the other, so no key waits for the disk

    public ReciterPack(File dir, List<ReciterClips.Clip> all, Random rnd) { this(dir, all, rnd, Runnable::run); }
    public ReciterPack(File dir, List<ReciterClips.Clip> all, Random rnd, Executor disk) { this.disk = disk; this.dir = dir; this.all = all; this.rnd = rnd; byId = ReciterClips.byId(all); load(); }

    // ---------------------------------------------------------------- the state on the disk: one small file of ids

    private File state() { return new File(dir, "state.txt"); }
    private File file(String id) { return new File(dir, id + ".mp3"); }
    private static void ids(Set<String> into, String line, Map<String, ReciterClips.Clip> known) { for (String s : line.split(" ")) if (known.containsKey(s)) into.add(s); }
    private void load() {
        String t = "";
        File f = state();
        if (f.isFile() && f.length() < 300_000) try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()]; int n = 0, k; while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; t = new String(b, 0, n, StandardCharsets.UTF_8);
        } catch (IOException ignored) { /* as if new */ }
        for (String l : t.split("\n")) {
            int c = l.indexOf(':'); if (c < 0) continue; String k = l.substring(0, c), v = l.substring(c + 1);
            switch (k) {
                case "pack": ids(pack, v, byId); break;
                case "next": ids(next, v, byId); break;
                case "played": ids(played, v, byId); break;
                case "used": ids(used, v, byId); break;
                case "bad2": ids(bad, v, byId); break;   // R-1939: "bad" of 4.4 had good clips in it: every one of them has a second chance
                case "on": accepted = v.contains("a"); paused = v.contains("p"); keep = v.contains("k"); break;
                case "at": try { lastUsed = Long.parseLong(v); } catch (NumberFormatException e) { lastUsed = 0; } break;
                default: break;
            }
        }
        File[] fs = dir.listFiles();   // what is on the disk decides, not what was written about it
        if (fs != null) for (File x : fs) {
            String n = x.getName();
            if (n.equals("state.txt")) continue;
            String id = n.endsWith(".mp3") ? n.substring(0, n.length() - 4) : "";
            if (pack.contains(id) && x.length() > 0) here.add(id); else x.delete();   // half a clip, or one of an older table
        }
        if (pack.isEmpty()) accepted = false;
    }
    private void save() {
        dir.mkdirs();
        final String t = "pack:" + String.join(" ", pack) + "\nnext:" + String.join(" ", next) + "\nplayed:" + String.join(" ", played) + "\nused:" + String.join(" ", used) + "\nbad2:" + String.join(" ", bad)
            + "\non:" + (accepted ? "a" : "") + (paused ? "p" : "") + (keep ? "k" : "") + "\nat:" + lastUsed + "\n";
        disk.execute(() -> write(state(), t.getBytes(StandardCharsets.UTF_8)));
    }
    private static boolean write(File f, byte[] b) {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(b); } catch (IOException e) { tmp.delete(); return false; }
        if (tmp.renameTo(f)) return true;
        tmp.delete(); return false;
    }

    // ---------------------------------------------------------------- which hundred

    /**
     * A hundred nobody has heard here yet: the best known reciters give KNOWN of them, the others the rest, each reciter as often as the next one. What was played before stays out until every clip was used once;
     * then the order starts again, with the clips that were played last still out of the first new hundred.
     */
    private Set<String> plan() {
        Set<String> out = new LinkedHashSet<>(); List<String> before = new ArrayList<>(used);
        deal(out, true, KNOWN, used); deal(out, false, SIZE, used); deal(out, true, SIZE, used);
        if (out.size() < SIZE) {   // the table is through
            Set<String> not = new LinkedHashSet<>(before.subList(Math.max(0, before.size() - SIZE), before.size())); not.addAll(out);
            used.clear();
            deal(out, true, Math.max(KNOWN, out.size()), not); deal(out, false, SIZE, not); deal(out, true, SIZE, not); deal(out, true, SIZE, out); deal(out, false, SIZE, out);
        }
        List<String> v = new ArrayList<>(out); Collections.shuffle(v, rnd); return new LinkedHashSet<>(v);
    }
    /** adds clips of the known (or the other) reciters until `out` has `upTo`, one of each reciter in turn */
    private void deal(Set<String> out, boolean known, int upTo, Collection<String> not) {
        Map<String, List<String>> by = new HashMap<>();
        for (ReciterClips.Clip c : all) if (c.known == known && !not.contains(c.id) && !out.contains(c.id) && !bad.contains(c.id)) { List<String> own = by.get(c.reciter); if (own == null) by.put(c.reciter, own = new ArrayList<>()); own.add(c.id); }
        List<String> rs = new ArrayList<>(by.keySet()); Collections.sort(rs); Collections.shuffle(rs, rnd);
        for (String r : rs) { Collections.sort(by.get(r)); Collections.shuffle(by.get(r), rnd); }
        for (boolean any = true; any && out.size() < upTo; ) {
            any = false;
            for (String r : rs) { List<String> l = by.get(r); if (!l.isEmpty() && out.size() < upTo) { out.add(l.remove(l.size() - 1)); any = true; } }
        }
    }
    private static long bytes(Collection<String> ids, Map<String, ReciterClips.Clip> by) { long n = 0; for (String s : ids) n += by.get(s).bytes(); return n; }

    /** the size of the hundred that would come now, for the question before the download: it is chosen here and stays the one that comes */
    public synchronized long offerBytes() {
        if (accepted && !finished()) return bytes(pack, byId);
        if (next.isEmpty()) { next.addAll(plan()); save(); }
        return bytes(next, byId);
    }
    public synchronized int offerCount() { return accepted && !finished() ? pack.size() : Math.max(next.size(), 1); }

    // ---------------------------------------------------------------- what the screens read

    /** the person said yes once and the clips were not deleted since */
    public synchronized boolean accepted() { return accepted; }
    public synchronized boolean paused() { return paused; }
    public synchronized int size() { return pack.size(); }
    public synchronized int count() { return here.size(); }
    public synchronized boolean complete() { return accepted && here.size() >= pack.size(); }
    /** every clip of the hundred came and was played */
    public synchronized boolean finished() { return accepted && complete() && played.containsAll(pack); }
    /** the bytes on the disk, by the table: the screens ask at every drawing, a hundred files are not looked at for it */
    public synchronized long onDisk() { return bytes(here, byId); }
    /** what is left to come */
    public synchronized long missingBytes() { List<String> v = new ArrayList<>(pack); v.removeAll(here); return bytes(v, byId); }
    /** clips on the TV nobody has heard yet; `easy`: of the best known reciters only */
    public synchronized int ready(boolean easy) { int n = 0; for (String s : here) if (!played.contains(s) && (!easy || byId.get(s).known)) n++; return n; }
    /** the same with those that are still to come */
    public synchronized int coming(boolean easy) { int n = 0; for (String s : pack) if (!played.contains(s) && (!easy || byId.get(s).known)) n++; return n; }

    /** a clip nobody has heard, not one of `not`, and not the reciter of the question before when there is another; null when there is none */
    public synchronized ReciterClips.Clip take(boolean easy, Collection<String> not, String notReciter) {
        ReciterClips.Clip second = null;
        for (String s : pack) {
            ReciterClips.Clip c = byId.get(s); if (!here.contains(s) || played.contains(s) || not.contains(s) || (easy && !c.known)) continue;
            if (!c.reciter.equals(notReciter)) return c;
            if (second == null) second = c;
        }
        return second;
    }
    public synchronized File file(ReciterClips.Clip c) { return file(c.id); }
    /** its answer was shown: it is not asked again */
    public synchronized void played(ReciterClips.Clip c, long now) { played.add(c.id); used.remove(c.id); used.add(c.id); lastUsed = now; save(); }
    /** the file does not play on this TV: it goes, and another one will come */
    public synchronized void broken(ReciterClips.Clip c) { file(c.id).delete(); here.remove(c.id); bad.add(c.id); pack.remove(c.id); refill(); save(); }

    // ---------------------------------------------------------------- the person's choices

    /** «نزّل» */
    public synchronized void accept(long now) { if (!accepted) { offerBytes(); pack.clear(); pack.addAll(next); next.clear(); played.clear(); accepted = true; } paused = false; lastUsed = now; save(); }
    /** «وقّف التنزيل» and «كمّل» */
    public void pause() { stop = true; synchronized (this) { paused = true; save(); } }
    /** the game's screen is gone: the download stops, and goes on by itself the next time */
    public void rest() { stop = true; }
    public synchronized void touch(long now) { if (accepted) { lastUsed = now; save(); } }
    public synchronized boolean keep() { return keep; }
    public synchronized void keep(boolean v) { keep = v; save(); }
    /** «احذفها»: the files go; what was heard is still remembered, so the next hundred is another one */
    public synchronized void delete() {
        stop = true;
        for (String s : new ArrayList<>(here)) file(s).delete();
        here.clear(); pack.clear(); played.clear(); next.clear(); accepted = false; paused = false; save();
    }
    /** nobody played for 14 days (the games' list calls it) */
    public synchronized boolean sweep(long now) { if (!accepted || keep || lastUsed <= 0 || now - lastUsed <= UNUSED_MS) return false; delete(); return true; }

    // ---------------------------------------------------------------- the download (one thread of the screen runs it)

    /** one clip more in the place of one that cannot be had */
    private void refill() { Set<String> not = new LinkedHashSet<>(used); not.addAll(pack); int n = pack.size(); Set<String> one = new LinkedHashSet<>(); deal(one, rnd.nextInt(SIZE) < KNOWN, 1, not); if (one.isEmpty()) { deal(one, true, 1, not); deal(one, false, 1, not); } if (n < SIZE) pack.addAll(one); }
    /** the bytes of one clip as whole frames; null when what stands there is not what the table says */
    static byte[] clip(ReciterClips.Clip c, Fetch net) throws IOException {
        byte[] b = net.get(c.reciter, c.name(), c.from(), c.to(), c.file); if (b == null || b.length != c.bytes()) return null;
        byte[] f = ReciterClips.frames(b, c.kbps, c.hz); if (f == null) return null;
        return Math.abs(ReciterClips.millis(f, c.kbps) - (c.endMs - c.startMs)) <= 200 ? f : null;
    }
    /**
     * The clips that are missing, one by one, until all are here, the person stops it, or the network is gone (twice in a row). `renew`: a finished hundred gives its place to a new one. `each` runs after every clip.
     */
    public Stop download(boolean renew, Fetch net, Room room, Runnable each) {
        stop = false;
        byte[] first = null; String firstId = null;
        if (renew) {
            List<String> plan; synchronized (this) { if (next.isEmpty()) { next.addAll(plan()); save(); } plan = new ArrayList<>(next);   // also when only the easy ones of the old hundred are through
                if (!room.ok(bytes(plan, byId))) return Stop.NO_ROOM; }
            for (int i = 0, lost = 0; i < plan.size() && first == null; i++) {   // the first of the new ones is fetched before anything is deleted
                if (stop) return Stop.STOPPED;
                try { first = clip(byId.get(plan.get(i)), net); if (first != null) firstId = plan.get(i); else synchronized (this) { bad.add(plan.get(i)); next.remove(plan.get(i)); } }
                catch (IOException e) { if (++lost == 2) return Stop.NO_NETWORK; i--; }
            }
            if (first == null) return Stop.NO_NETWORK;
            synchronized (this) {
                if (stop || !next.contains(firstId)) return Stop.STOPPED;   // deleted, or the screen left, while the first one was coming: nothing is accepted for the person
                for (String s : new ArrayList<>(here)) file(s).delete();
                here.clear(); played.clear(); pack.clear(); pack.addAll(next); next.clear(); accepted = true; paused = false; while (pack.size() < SIZE) { int n = pack.size(); refill(); if (pack.size() == n) break; }
                if (write(file(firstId), first)) here.add(firstId);
                save();
            }
            if (each != null) each.run();
        } else synchronized (this) { if (!accepted) return Stop.STOPPED; if (!room.ok(missingBytes())) return Stop.NO_ROOM; }
        int lost = 0, wrong = 0;
        while (true) {
            ReciterClips.Clip c = null;
            synchronized (this) { for (String s : pack) if (!here.contains(s)) { c = byId.get(s); break; } }
            if (stop) return Stop.STOPPED;
            if (c == null) return Stop.DONE;
            byte[] b;
            try { b = clip(c, net); lost = 0; } catch (IOException e) { if (++lost >= 2 || stop) return stop ? Stop.STOPPED : Stop.NO_NETWORK; continue; }
            synchronized (this) {
                if (stop || !pack.contains(c.id)) return Stop.STOPPED;   // deleted while it was coming
                if (b == null) { if (++wrong > 12) return Stop.NO_NETWORK; bad.add(c.id); pack.remove(c.id); refill(); save(); continue; }   // a page of a hotel's Wi-Fi, a server that has changed: not the whole table is thrown away for it
                if (!write(file(c.id), b)) return Stop.NO_ROOM;
                here.add(c.id);
            }
            if (each != null) each.run();
        }
    }
    /** for the tests: what is in the hundred, in its order */
    synchronized List<String> ids() { return new ArrayList<>(pack); }
    synchronized Set<String> usedIds() { return new LinkedHashSet<>(used); }
    static List<String> sorted(Collection<String> v) { String[] a = v.toArray(new String[0]); Arrays.sort(a); return Arrays.asList(a); }
}
