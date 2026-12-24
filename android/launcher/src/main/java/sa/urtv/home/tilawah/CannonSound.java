package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import sa.urtv.home.R;

/** 4.5 «مدفع الإفطار»: the sound itself (res/raw/iftar_cannon.ogg, docs/SOUNDS.md), before the adhan (MusicService) and for «شوفها الحين» (RamadanActivity). It is prepared on the player's own thread; an error is silence. */
public final class CannonSound implements IftarCannon.Sound {
    private final Context c;
    private final MediaPlayer p = new MediaPlayer();

    public CannonSound(Context c) { this.c = c; }

    @Override public void start() throws Exception {
        p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        try (AssetFileDescriptor f = c.getResources().openRawResourceFd(R.raw.iftar_cannon)) {
            p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
        }
        p.setOnPreparedListener(MediaPlayer::start);
        p.setOnErrorListener((m, what, extra) -> true);
        p.prepareAsync();
    }

    @Override public void stop() { p.release(); }
}
