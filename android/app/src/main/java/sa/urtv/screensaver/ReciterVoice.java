package sa.urtv.screensaver;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.File;

import sa.urtv.screensaver.games.reciter.VerseGate;

/**
 * Plays one whole verse of «من القارئ؟» from the TV's own file. The sound is asked for like any player does (the app's «تلاوة» and radio stand still meanwhile and go on after `release`), and never while an adhan or a
 * dua is on: the launcher is asked first, and one that starts later takes the sound and the verse stops at once (VerseGate has the rules).
 */
final class ReciterVoice {
    private static final int AGAIN_MS = 1500, RETRY_MS = 2000;
    private final Context app; private final AudioManager am; private final Handler h = new Handler(Looper.getMainLooper()); private final VerseGate gate = new VerseGate();
    private final AudioFocusRequest focus; private MediaPlayer mp, ready; private File file; private boolean held, adhan, asleep, broken, closed; private int asked;
    private static final AudioAttributes HOW = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    ReciterVoice(Context c) {
        app = c.getApplicationContext(); am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        focus = Build.VERSION.SDK_INT < 26 ? null : new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(HOW).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(this::changed, h).build();
    }
    /** the verse from its beginning, as soon as it may sound */
    void play(File f) { file = f; broken = false; drop(); gate.want(); ask(); }
    VerseGate.State state() { return gate.state(); }
    boolean busy() { return gate.busy(); }
    boolean needsOk() { return gate.needsOk(); }
    /** it waits because of an adhan (or a dua) */
    boolean adhan() { return adhan && gate.state() == VerseGate.State.WAIT; }
    /** …or because the house is asleep («البيت نايم»): the verse comes when it is over */
    boolean asleep() { return asleep && gate.state() == VerseGate.State.WAIT; }
    /** the file does not play on this TV: it failed twice in a row */
    boolean broken() { return broken; }
    /** OK while another app keeps the sound */
    boolean ok() { if (!gate.ok()) return false; ask(); return true; }
    /** how much of the verse was heard, 0 to 1 */
    float progress() {
        if (gate.state() == VerseGate.State.OVER) return 1;
        if (mp == null || mp != ready) return 0;   // R-1939: a player still getting ready answers a question with error -38, and its good clip was thrown away
        try { return mp.getDuration() <= 0 ? 0 : Math.min(1f, mp.getCurrentPosition() / (float) mp.getDuration()); } catch (IllegalStateException e) { return 0; }
    }

    private void ask() {
        final int n = ++asked; h.removeCallbacks(again);
        if (!gate.mayAsk() || closed) return;
        Thread t = new Thread(() -> { boolean live = NowPlayingBridge.adhanState(app).optBoolean("live", false); Asleep.sure(app); h.post(() -> { if (n == asked && !closed) answer(live); }); }, "reciter-adhan");   // the launcher is another app: never asked on the screen's thread
        t.setDaemon(true); t.start();
    }
    private final Runnable again = this::ask;
    private void answer(boolean live) {
        adhan = live;
        asleep = Asleep.on(app);
        if (!gate.mayAsk()) return;
        if (!live && !asleep && (held || am == null || take())) { held = true; if (gate.granted()) start(); return; }
        h.postDelayed(again, AGAIN_MS);
    }
    private final AudioManager.OnAudioFocusChangeListener before8 = this::changed;   // one object, so that giving it back finds it
    @SuppressWarnings("deprecation")
    private boolean take() {
        if (Build.VERSION.SDK_INT >= 26) return am.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return am.requestAudioFocus(before8, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }
    private void start() {
        drop();
        try {
            final MediaPlayer p = mp = new MediaPlayer();
            p.setAudioAttributes(HOW); p.setDataSource(file.getPath());
            p.setOnPreparedListener(m -> { if (mp == p) { ready = p; m.start(); } });
            p.setOnCompletionListener(m -> { if (mp == p) { gate.over(); drop(); } });
            p.setOnErrorListener((m, w, e) -> { if (mp == p) fail(); return true; });
            p.prepareAsync();
        } catch (Exception e) { fail(); }
    }
    private void fail() { drop(); if (gate.failed()) { h.removeCallbacks(again); h.postDelayed(again, RETRY_MS); return; } broken = true; gate.idle(); }
    private void drop() { MediaPlayer p = mp; mp = ready = null; if (p != null) try { p.release(); } catch (RuntimeException ignored) { /* gone already */ } }
    private void changed(int what) {
        if (closed) return;
        if (what == AudioManager.AUDIOFOCUS_GAIN) { held = true; if (gate.gain()) ask(); return; }
        boolean good = what == AudioManager.AUDIOFOCUS_LOSS;
        if (good) held = false;
        if (gate.loss(good)) drop();
        if (gate.state() == VerseGate.State.WAIT && !good) { asked++; look(); }
    }
    /** what took the sound, for the line on the screen */
    private void look() { final int n = asked; Thread t = new Thread(() -> { boolean live = NowPlayingBridge.adhanState(app).optBoolean("live", false); h.post(() -> { if (n == asked) adhan = live; }); }, "reciter-adhan"); t.setDaemon(true); t.start(); }

    /** silence now (the pause card, another screen); the sound goes back to who had it */
    void release() { asked++; h.removeCallbacks(again); drop(); gate.idle(); adhan = false; if (am != null) { if (Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focus); else am.abandonAudioFocus(before8); } held = false; }
    void close() { release(); closed = true; }
}
