package sa.urtv.home.tilawah;

import android.os.SystemClock;

import androidx.media3.common.C;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.LoadControl;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.ExoTrackSelection;
import androidx.media3.exoplayer.upstream.Allocator;

/** 4.5: ExoPlayer's two questions (begin now? read on?) answered by SteadyBuffer; the memory itself stays DefaultLoadControl's. */
final class SteadyControl implements LoadControl {
    private final DefaultLoadControl memory;
    private final SteadyBuffer rule;

    SteadyControl(DefaultLoadControl memory, SteadyBuffer rule) { this.memory = memory; this.rule = rule; }

    /** the bytes a surah may hold on this TV (a station's three minutes are 3 MB: the same on every TV) */
    static long room(android.content.Context c) { return SteadyBuffer.bytes(sa.urtv.home.Ram.memory(c) == sa.urtv.home.Ram.LOW, Runtime.getRuntime().maxMemory()); }

    @Override public boolean shouldStartPlayback(Parameters p) {
        return rule.start(C.usToMs(p.bufferedDurationUs), left(p), memory.getAllocator().getTotalBytesAllocated(), p.rebuffering, SystemClock.elapsedRealtime());
    }

    @Override public boolean shouldContinueLoading(Parameters p) {
        return rule.read(C.usToMs(p.bufferedDurationUs), memory.getAllocator().getTotalBytesAllocated(), p.playWhenReady, SystemClock.elapsedRealtime());
    }

    /** what is left of the surah in ms, -1 when it is not known */
    private static long left(Parameters p) {
        int i = p.timeline.getIndexOfPeriod(p.mediaPeriodId.periodUid);
        if (i < 0) return -1;
        long all = p.timeline.getPeriod(i, new Timeline.Period()).durationUs;
        return all == C.TIME_UNSET ? -1 : Math.max(0, C.usToMs(all - p.playbackPositionUs));
    }

    @Override public Allocator getAllocator() { return memory.getAllocator(); }
    @Override public long getBackBufferDurationUs(PlayerId id) { return memory.getBackBufferDurationUs(id); }
    @Override public boolean retainBackBufferFromKeyframe(PlayerId id) { return memory.retainBackBufferFromKeyframe(id); }
    @Override public void onPrepared(PlayerId id) { memory.onPrepared(id); }
    @Override public void onStopped(PlayerId id) { memory.onStopped(id); }
    @Override public void onReleased(PlayerId id) { memory.onReleased(id); }
    @Override public void onTracksSelected(PlayerId id, Timeline t, MediaSource.MediaPeriodId m, Renderer[] r, TrackGroupArray g, ExoTrackSelection[] s) { memory.onTracksSelected(id, t, m, r, g, s); }
}
