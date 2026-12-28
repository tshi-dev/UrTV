package sa.urtv.screensaver;

import android.content.Context;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import sa.urtv.screensaver.games.reciter.ReciterClips;
import sa.urtv.screensaver.games.reciter.ReciterPack;

/**
 * The Android side of the clips of «من القارئ؟»: one pack for the app (the game and «حزم المحتوى» see the same), the reciters' names and folders from the list «تلاوة» uses, and the one thread that downloads.
 * The TV takes each clip itself from mp3quran's own files, only the bytes of the verse. The rules are ReciterPack (plain Java, tested).
 */
final class ReciterStore {
    static final class Reciter { final String ar, en, server; Reciter(String ar, String en, String server) { this.ar = ar; this.en = en; this.server = server; } String name(boolean e) { return e && !en.isEmpty() ? en : ar; } }

    private static ReciterStore one;
    final ReciterPack pack; final List<ReciterClips.Clip> clips; final Map<String, Reciter> reciters; private final Context app;
    private Thread thread; private volatile ReciterPack.Stop last; private volatile int version;

    /** null when the table or the list cannot be read */
    static synchronized ReciterStore of(Context c) {
        if (one != null) return one;
        try {
            Map<String, Reciter> r = reciters(MiniJson.parse(asset(c, "quran/reciters.json", 1_000_000)));
            List<ReciterClips.Clip> all = clips(asset(c, "quran/reciter-clips.txt", 200_000), r);
            return all == null ? null : (one = new ReciterStore(c.getApplicationContext(), new ReciterPack(dir(c), all, new Random(), java.util.concurrent.Executors.newSingleThreadExecutor(r1 -> { Thread t = new Thread(r1, "reciter-state"); t.setDaemon(true); return t; })), all, r));
        } catch (Exception e) { return null; }
    }
    private ReciterStore(Context app, ReciterPack pack, List<ReciterClips.Clip> clips, Map<String, Reciter> reciters) { this.app = app; this.pack = pack; this.clips = clips; this.reciters = reciters; }
    private static String asset(Context c, String n, int cap) throws Exception { try (java.io.InputStream in = c.getAssets().open(n)) { return new String(Bounded.readAll(in, cap), StandardCharsets.UTF_8); } }
    private static File dir(Context c) { return new File(c.getFilesDir(), "reciter"); }

    static Map<String, Reciter> reciters(Object tree) {
        Map<String, Reciter> m = new LinkedHashMap<>();
        if (tree instanceof Map && ((Map<?, ?>) tree).get("reciters") instanceof List) for (Object o : (List<?>) ((Map<?, ?>) tree).get("reciters")) {
            if (!(o instanceof Map)) continue; Map<?, ?> r = (Map<?, ?>) o; Object id = r.get("id"), ar = r.get("name"), en = r.get("en"), s = r.get("server");
            if (id instanceof String && ar instanceof String && s instanceof String && ((String) s).startsWith("https://") && ((String) s).endsWith("/")) m.put((String) id, new Reciter((String) ar, en instanceof String ? (String) en : "", (String) s));
        }
        return m;
    }
    /** the table's clips whose reciter is in the list */
    static List<ReciterClips.Clip> clips(String table, Map<String, Reciter> r) {
        List<ReciterClips.Clip> v = ReciterClips.parse(table); if (v == null) return null;
        for (java.util.Iterator<ReciterClips.Clip> it = v.iterator(); it.hasNext(); ) if (!r.containsKey(it.next().reciter)) it.remove();
        return v.size() < ReciterPack.SIZE ? null : v;
    }
    /** changes whenever a clip came or the download ended: the screens draw again then */
    int version() { return version; }
    synchronized boolean loading() { return thread != null; }
    /** how the last download ended; null while one runs or before the first */
    ReciterPack.Stop last() { return last; }
    void download(boolean renew) {
        synchronized (this) {
            if (thread != null) return;
            last = null;
            thread = new Thread(() -> {
                ReciterPack.Stop s = ReciterPack.Stop.NO_NETWORK;
                try { s = pack.download(renew, (id, name, a, b, size) -> ReciterFetch.get(reciters.get(id).server, name, a, b, size), need -> GamePacks.canDownload(app.getFilesDir().getUsableSpace(), need), () -> version++); }
                catch (Throwable t) { /* also no memory: the clips that came stay */ }
                synchronized (ReciterStore.this) { thread = null; last = s; version++; }
            }, "reciter-clips");
            thread.setPriority(Thread.MIN_PRIORITY); thread.setDaemon(true); thread.start();
        }
        version++;
    }
    /** the clips nobody played for 14 days go with the packs (the games' list calls it); nothing is read when there are none */
    static void sweep(Context c) { final Context app = c.getApplicationContext(); Thread t = new Thread(() -> { if (!new File(dir(app), "state.txt").isFile()) return; ReciterStore s = of(app); if (s != null) s.pack.sweep(System.currentTimeMillis()); }, "reciter-sweep"); t.setDaemon(true); t.start(); }
}
