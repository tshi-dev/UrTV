package sa.urtv.screensaver;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Every sound of the games: the short effects (assets/sounds/*.ogg, docs/SOUNDS.md: real recordings, CC0): a tile on the table, a far wolf, a rooster; and the four tones (QuizSound). No music. A game names
 * the effects it uses (GameActivity.effects), they are read when it opens and freed when it closes. All of it plays only while the game is in front, «الصوت» is on (the caller's `on`) and neither
 * the Quran, the radio nor an adhan plays: that is asked each time the game comes to the front (AdGate.quiet, as the ads ask), and until the answer is «nothing plays» all is silent.
 */
final class GameSounds {
    static final String TILE = "tile", SHUFFLE = "shuffle", DRAW = "draw", HOWL = "howl", CRICKETS = "crickets", ROOSTER = "rooster", FLIP = "flip", TAP = "tap";
    /** the files behind one name: a tile sounds one of three ways, never the same twice running */
    private static final int TILES = 3;
    private static final long ASK_AGAIN_MS = 1500;

    private final Handler h = new Handler(Looper.getMainLooper()); private final Random rnd = new Random();
    private final Map<String, Integer> ids = new HashMap<>(); private final int[] streams = new int[4]; private int at, lastTile = -1;
    private final AdKit.Quiet quiet; private SoundPool pool; private final java.util.ArrayDeque<android.media.AudioTrack> tones = new java.util.ArrayDeque<>();   // the last few: two may sound together, and all of them are cut
    private Runnable look; private int asked; private boolean clear, front; private long askedAt;

    GameSounds(Context c, String... names) {
        quiet = AdGate.quiet(c); if (names.length == 0) return;   // a game with the tones only
        try {
            pool = new SoundPool.Builder().setMaxStreams(streams.length).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            for (String n : names) { if (n.equals(TILE)) for (int i = 1; i <= TILES; i++) load(c, n + i); else load(c, n); }
        } catch (RuntimeException e) { close(); }   // no sound on this TV: the game is as playable without
    }
    private void load(Context c, String file) {
        try (AssetFileDescriptor f = c.getAssets().openFd("sounds/" + file + ".ogg")) { ids.put(file, pool.load(f, 1)); } catch (java.io.IOException ignored) { /* this one stays silent */ }
    }

    /** the game came to the front: may it be heard? */
    void wake() { front = true; ask(); }
    /** another screen, or the pause card's way out: nothing sounds on */
    void rest() { front = false; endLook(); hush(); }
    void close() { rest(); if (pool != null) { pool.release(); pool = null; } ids.clear(); }

    private void ask() {
        endLook(); askedAt = System.currentTimeMillis(); final int mine = ++asked;
        look = quiet.listen(plays -> h.post(() -> { if (mine != asked) return; clear = !plays && front; if (plays) hush(); }));   // the answer comes on a thread of its own; a later «true» says something began
    }
    private void endLook() { asked++; clear = false; if (look != null) { look.run(); look = null; } }
    private void hush() { h.removeCallbacksAndMessages(null); if (pool != null) for (int s : streams) if (s != 0) pool.stop(s); java.util.Arrays.fill(streams, 0); while (!tones.isEmpty()) tones.poll().release(); }

    /** nothing else plays on the TV, as far as it said; not known is no */
    private boolean may() { if (!clear) { if (System.currentTimeMillis() - askedAt > ASK_AGAIN_MS) ask(); return false; } return true; }
    /** one of the four tones now, by the same rules */
    void tone(boolean on, int which) { if (!on || !front || !may()) return; android.media.AudioTrack t = QuizSound.play(which); if (t == null) return; tones.add(t); if (tones.size() > 4) tones.poll(); }
    /** one effect now, `volume` 0 to 1. While something plays (or nobody can say) it is left out, and it is asked again for the next one */
    void play(boolean on, String name, float volume) {
        if (!on || !front || pool == null) return;
        if (!may()) return;
        String file = name;
        if (name.equals(TILE)) { int v = lastTile < 0 ? rnd.nextInt(TILES) : (lastTile + 1 + rnd.nextInt(TILES - 1)) % TILES; lastTile = v; file = name + (v + 1); }
        Integer id = ids.get(file); if (id == null) return;
        streams[at] = pool.play(id, volume, volume, 1, 0, 1f); at = (at + 1) % streams.length;
    }
    /** the same a little later, unless the game left the front meanwhile */
    void after(long ms, boolean on, String name, float volume) { if (on && front) h.postDelayed(() -> play(true, name, volume), ms); }
}
