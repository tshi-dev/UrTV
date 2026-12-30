package sa.urtv.home.tilawah;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Looper;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;

/**
 * 4.3: every live station through Media3 ExoPlayer (A2: the HLS ones; a user report on 4.2 for the rest: an Icecast stream with ICY headers
 * that drops after a few seconds stopped for good on the TV's MediaPlayer). An .m3u8 address plays as HLS, any other as a progressive stream
 * (MP3 or AAC, its ICY metadata read and skipped by ExoPlayer itself); the end of a live stream is handed to the service as an input/output
 * error, so RadioPolicy joins it again. Errors reach MusicService as MediaPlayer's numbers (RadioPolicy.extraForExo).
 * Live HLS through Media3 ExoPlayer, behind Playback's MediaPlayer-shaped calls (MusicService does not know which plays). Kept
 * in src/exo/java (the Gradle build adds it with the Media3 dependency); Playback.create loads it by name and falls back to MediaPlayer, so the
 * javac compile of src/main/java (tests/android_compile.sh) needs no Media3. What it changes for a station like SBA's (a 12 s live window of 4 s
 * segments, a new connection per segment): a segment that fails is retried (8 times) instead of the stream failing; a playlist that fell behind
 * the live window starts again at the live edge quietly; the buffer starts after 2.5 s and keeps as much as the window holds.
 */
public final class ExoPlayback extends Playback {
    /**
     * 4.4 (the owner: a bigger buffer for live audio, and a pre-buffer before it plays): it starts once START_MS is in (5 s, was 2.5 s), and after a
     * rebuffer once RESTART_MS is (10 s); it keeps 30 to 120 s ahead when the stream gives it (an audio stream of 128 kbps: about 2 MB at most).
     */
    static final int MIN_BUFFER_MS = 30_000, MAX_BUFFER_MS = 120_000, START_MS = 5_000, RESTART_MS = 10_000, RETRIES = 8;
    /**
     * 4.4 (a user report on 4.3: «تقطيع» in a surah within a minute, the stations fine): a surah file (mp3quran) through ExoPlayer too, with a
     * file's buffer: up to four minutes read ahead, so a slow or dropped connection is heard minutes later or never. A read that drops is
     * retried (FILE_RETRIES, with Media3's growing wait) from the byte it stopped at (an HTTP Range request), not from the start.
     */
    static final int FILE_MIN_BUFFER_MS = 120_000, FILE_MAX_BUFFER_MS = 300_000, FILE_START_MS = 5_000, FILE_RESTART_MS = 10_000, FILE_RETRIES = 12;
    // 4.4 beta 4 (Xiaomi A9: a surah stuttered while the stations played well): was 60 / 240 / 2.5 / 5 s. It reads again once less than two
    // minutes are ahead (a minute and more without a connection is not heard), keeps up to five (128 kbps: under 5 MB), and starts and restarts
    // with as much in as a station (tests/surah_buffer_test.py plays two hours of a surah over a weak connection with these numbers)
    static final String UA = "UrTV (Android TV)";

    private final ExoPlayer exo;
    private String url;
    private OnPrepared onPrepared;
    private OnInfo onInfo;
    private OnCompletion onCompletion;
    private OnError onError;
    private boolean prepared, rebuffering;
    private long quietSince;
    private int quiet;

    /** true: a live station (as before); false: a file that ends (a surah) */
    private final boolean live;

    public ExoPlayback(Context c) { this(c, true); }

    /** the TV's decoders for a type, in DecoderOrder's order (MP3: the platform's software one first; any other type as the TV lists them) */
    static final androidx.media3.exoplayer.mediacodec.MediaCodecSelector SURAH_DECODERS = (mime, secure, tunneling) -> {
        java.util.List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> all = androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling);
        if (all.size() < 2) return all;
        java.util.List<String> names = new java.util.ArrayList<>();
        for (androidx.media3.exoplayer.mediacodec.MediaCodecInfo i : all) names.add(i.name);
        java.util.List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> out = new java.util.ArrayList<>();
        for (int k : DecoderOrder.order(mime, names)) out.add(all.get(k));
        return out;
    };

    /** 4.5: what the TV's line has been through, for stations and for surahs (SteadyBuffer): kept while the app lives, over every new player */
    private static final SteadyBuffer.Line STATIONS = new SteadyBuffer.Line(), SURAHS = new SteadyBuffer.Line();
    private final SteadyBuffer steady;
    private String station;   // setStation
    private volatile boolean heard;   // it was ready once: from then on a surah's connection is asked for again without an end
    private int from = -1;

    /** 4.5: after `n` tries in a row: Media3's own waits (up to 5 s), then a quieter pace */
    static long patientMs(int n, long usual) { return n > 60 ? 30_000 : n > 20 ? 15_000 : usual; }

    /** an answer that will not change by asking again (404 and the like); «too many» and «took too long» do change */
    static boolean refused(int status) { return status >= 400 && status < 500 && status != 408 && status != 429; }

    private static int status(Throwable t) {
        for (; t != null; t = t.getCause()) if (t instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) return ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) t).responseCode;
        return 0;
    }

    public ExoPlayback(Context c, boolean live) {
        this.live = live;
        steady = new SteadyBuffer(live, live ? STATIONS : SURAHS, live ? SteadyBuffer.ROOM : SteadyControl.room(c));
        DefaultHttpDataSource.Factory net = new DefaultHttpDataSource.Factory()
                .setUserAgent(UA)
                .setConnectTimeoutMs(10_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(false);   // https stays https (the app allows cleartext for radiojar.com only)
        androidx.media3.datasource.DataSource.Factory http = () -> new SteadyHttp(net.createDataSource(), live && station != null && !StallWatch.isHls(url) ? station : null);
        // 4.4 beta 4: a surah's MP3 decoded by the platform's software decoder first (DecoderOrder: a vendor decoder with the wrong sample rate plays it slowed)
        exo = (live ? new ExoPlayer.Builder(c) : new ExoPlayer.Builder(c, new androidx.media3.exoplayer.DefaultRenderersFactory(c).setMediaCodecSelector(SURAH_DECODERS)))
                .setLooper(Looper.getMainLooper())
                .setLoadControl(new SteadyControl(live ? new DefaultLoadControl.Builder().setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_MS, RESTART_MS).build()
                        : new DefaultLoadControl.Builder().setBufferDurationsMs(FILE_MIN_BUFFER_MS, FILE_MAX_BUFFER_MS, FILE_START_MS, FILE_RESTART_MS)
                            .setPrioritizeTimeOverSizeThresholds(true).build(), steady))   // a surah: the time read ahead counts, not the bytes; 4.5: SteadyBuffer says when and how far
                .setMediaSourceFactory((live ? new DefaultMediaSourceFactory(c).setDataSourceFactory(http)
                        // a surah: a file path too, and an MP3 without a seek table can still be sought (CBR): «متابعة» and a resume go on from the place
                        : new DefaultMediaSourceFactory(new androidx.media3.datasource.DefaultDataSource.Factory(c, http),
                            new androidx.media3.extractor.DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true).setConstantBitrateSeekingAlwaysEnabled(true)))
                        .setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(live ? RETRIES : FILE_RETRIES) {
                            // 4.5: a surah that was heard is never ended by the line: its connection is asked for again, quietly, for as long as it takes
                            @Override public int getMinimumLoadableRetryCount(int type) { return !live && heard ? Integer.MAX_VALUE : super.getMinimumLoadableRetryCount(type); }
                            @Override public long getRetryDelayMsFor(LoadErrorInfo i) {
                                long usual = super.getRetryDelayMsFor(i);
                                return live || usual == C.TIME_UNSET ? usual : refused(status(i.exception)) ? C.TIME_UNSET : patientMs(i.errorCount, usual);
                            }
                        }))
                .setHandleAudioBecomingNoisy(false)
                .build();
        exo.setPlayWhenReady(false);
        exo.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    if (!prepared) {
                        prepared = true;
                        heard = true;
                        if (onPrepared != null) onPrepared.onPrepared(ExoPlayback.this);
                    } else if (rebuffering) {
                        rebuffering = false;
                        if (onInfo != null) onInfo.onInfo(ExoPlayback.this, MediaPlayer.MEDIA_INFO_BUFFERING_END, 0);
                    }
                } else if (state == Player.STATE_BUFFERING && prepared && !rebuffering) {
                    rebuffering = true;
                    if (onInfo != null) onInfo.onInfo(ExoPlayback.this, MediaPlayer.MEDIA_INFO_BUFFERING_START, 0);
                } else if (state == Player.STATE_ENDED && !live) {   // a surah's end: the next one (MusicService), as MediaPlayer's completion
                    if (onCompletion != null) onCompletion.onCompletion(ExoPlayback.this);
                } else if (state == Player.STATE_ENDED) {   // a live stream has no end: the server closed it, joined again (RadioPolicy)
                    if (onError != null) onError.onError(ExoPlayback.this, MediaPlayer.MEDIA_ERROR_UNKNOWN, PlayerFault.IO);
                    else if (onCompletion != null) onCompletion.onCompletion(ExoPlayback.this);
                }
            }

            @Override public void onPlayerError(PlaybackException e) {
                httpCode = 0;
                decoder = "";
                for (Throwable c = e.getCause(); c != null; c = c.getCause()) {
                    if (c instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) { httpCode = ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) c).responseCode; break; }
                }
                if (e instanceof androidx.media3.exoplayer.ExoPlaybackException && ((androidx.media3.exoplayer.ExoPlaybackException) e).rendererName != null) decoder = ((androidx.media3.exoplayer.ExoPlaybackException) e).rendererName;
                boolean stuck = false;   // 4.3.1 a playlist that stopped moving or was reset is the same as falling behind: back to the live edge, quietly (a few times a minute)
                for (Throwable c = e.getCause(); c != null; c = c.getCause()) if (c.getClass().getSimpleName().startsWith("Playlist")) stuck = true;
                long nowMs = android.os.SystemClock.elapsedRealtime();
                if (nowMs - quietSince > 60_000) { quietSince = nowMs; quiet = 0; }
                if (live && (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW || stuck) && ++quiet <= 6) {   // fell out of the 12 s window: back to the live edge, quietly
                    exo.seekToDefaultPosition();
                    exo.prepare();
                    return;
                }
                if (onError != null) onError.onError(ExoPlayback.this, MediaPlayer.MEDIA_ERROR_UNKNOWN, RadioPolicy.extraForExo(e.errorCode));
            }
        });
    }

    @Override String kind() { return "exo"; }

    @Override void setAudioAttributes(android.media.AudioAttributes a) {
        // the same as MEDIA_ATTRS (USAGE_MEDIA, music); the service asks for audio focus itself, so ExoPlayer does not
        exo.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false);
    }

    @Override void setWakeMode(Context c, int mode) { exo.setWakeMode(C.WAKE_MODE_NETWORK); }   // the CPU and the Wi-Fi stay up while it plays
    @Override void setVolume(float left, float right) { exo.setVolume(Math.max(left, right)); }
    @Override int getAudioSessionId() { return exo.getAudioSessionId(); }
    @Override void setOnPreparedListener(OnPrepared l) { onPrepared = l; }
    @Override void setOnInfoListener(OnInfo l) { onInfo = l; }
    @Override void setOnCompletionListener(OnCompletion l) { onCompletion = l; }
    @Override void setOnErrorListener(OnError l) { onError = l; }
    @Override void setDataSource(String u) { url = u; }
    @Override void prepareAsync() {
        MediaItem.Builder item = new MediaItem.Builder().setUri(url);
        if (live) item.setLiveConfiguration(new MediaItem.LiveConfiguration.Builder().setMinPlaybackSpeed(1f).setMaxPlaybackSpeed(1f).build());   // 4.3.1 never speeds up to chase the live edge: a 12 s window leaves no room to starve
        if (StallWatch.isHls(url)) item.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8);   // an .m3u8 behind a query string too
        if (!live && from > 0) exo.setMediaItem(item.build(), from); else exo.setMediaItem(item.build());   // 4.5: filled from the place it goes on from, not from the beginning first
        exo.prepare();
    }
    @Override void start() { exo.play(); }
    @Override void pause() { exo.pause(); }
    @Override void seekTo(int ms) {
        boolean there = ms == from;   // prepared at that very place: a seek would throw away what was filled
        from = -1;
        if (!there) exo.seekTo(ms);
    }
    @Override void startAt(int ms) { from = ms > 0 ? ms : -1; }   // (0 stays a real step: the key that goes back to the beginning)
    @Override void setStation(String address) { station = address; }
    @Override long bufferedMs() { return Math.max(0, exo.getTotalBufferedDuration()); }
    @Override boolean slowLine() { return steady.slow(); }
    /**
     * R-1691: a live HLS station's position is counted from its window, and the window walks with the time. With more in than the window is long (twelve seconds at SBA) it
     * stayed below zero, read as 0: «position still», and StallWatch started a station again that was being heard. So a station's is counted from its beginning (the period).
     */
    @Override int getCurrentPosition() {
        long ms = exo.getCurrentPosition();
        if (live) {
            androidx.media3.common.Timeline t = exo.getCurrentTimeline();
            int i = exo.getCurrentPeriodIndex();
            if (i >= 0 && i < t.getPeriodCount()) ms -= t.getPeriod(i, new androidx.media3.common.Timeline.Period()).getPositionInWindowMs();
        }
        return (int) Math.max(0, ms);
    }
    @Override int getDuration() { long d = exo.getDuration(); return d == C.TIME_UNSET ? -1 : (int) d; }
    @Override void reset() { exo.stop(); prepared = false; rebuffering = false; }
    @Override void release() { exo.release(); }
}
