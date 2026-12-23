package sa.urtv.home;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

/**
 * 4.4 the one place for the sound of a dua or the adhkar: assets/recordings/<name>.mp3 («waseela», «adhkar»; docs/SOUNDS.md, «Recordings»). No file is there
 * yet, so ready() is false and no button shows.
 */
final class DuaSound {
    static final String WASEELA = "waseela", ADHKAR = "adhkar";
    private static MediaPlayer player;

    private DuaSound() { }

    static boolean ready(Context c, String name) {
        try (AssetFileDescriptor f = c.getAssets().openFd("recordings/" + name + ".mp3")) { return f.getLength() > 0; }
        catch (java.io.IOException e) { return false; }
    }

    static boolean playing() { return player != null; }

    static void play(Context c, String name, Runnable done) {
        stop();
        try (AssetFileDescriptor f = c.getAssets().openFd("recordings/" + name + ".mp3")) {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            player.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
            player.setOnCompletionListener(p -> { stop(); done.run(); });
            player.prepare();
            player.start();
        } catch (java.io.IOException | RuntimeException e) { stop(); }
    }

    static void stop() {
        if (player == null) return;
        try { player.release(); } catch (RuntimeException ignored) { }
        player = null;
    }
}
