package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.media.tv.TvTrackInfo;
import android.media.tv.TvView;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Spike (docs/research/HDMI-PREVIEW.md): can a non-system home show a small live picture of an HDMI input, as webOS does? A hidden test
 * screen, nothing else uses it: `adb shell am start -n sa.urtv.home/.HdmiPreviewTestActivity`. Exported only behind android.permission.DUMP
 * (the shell and the system hold it, no app can), no launcher entry. It lists the TV's inputs with their state; OK on one tunes a small TvView
 * to its passthrough URI; every TvView and TvInputManager callback goes to logcat (tag UrTV-HDMI) and to the text on the screen. The sound
 * starts muted (TvView.setStreamVolume(0)); the «Sound» row turns it on. The session is released (TvView.reset) when the screen goes away.
 * Plain English, no settings, nothing kept.
 */
public class HdmiPreviewTestActivity extends Activity {
    static final String TAG = "UrTV-HDMI";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private final StringBuilder shown = new StringBuilder();

    private TvInputManager tim;
    private TvView tv;
    private TextView logView, status;
    private LinearLayout rows;
    private String tuned;
    private boolean sound;

    private final TvInputManager.TvInputCallback inputs = new TvInputManager.TvInputCallback() {
        @Override public void onInputStateChanged(String inputId, int state) { log("input onInputStateChanged " + inputId + " state=" + state(state)); refresh(); }
        @Override public void onInputAdded(String inputId) { log("input onInputAdded " + inputId); refresh(); }
        @Override public void onInputRemoved(String inputId) { log("input onInputRemoved " + inputId); refresh(); }
        @Override public void onInputUpdated(String inputId) { log("input onInputUpdated " + inputId); refresh(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(16, 18, 22));
        root.setPadding(dp(32), dp(24), dp(32), dp(24));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(text("HDMI preview test (spike)", 22, Color.WHITE));
        status = text("", 13, Color.rgb(170, 176, 186));
        left.addView(status);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        ScrollView rowScroll = new ScrollView(this);
        rowScroll.addView(rows);
        left.addView(rowScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(left, new LinearLayout.LayoutParams(0, -1, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(24), 0, 0, 0);
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Color.BLACK);
        tv = new TvView(this);
        tv.setFocusable(false);   // the D-pad stays on the rows; the TvView would hand keys to the input's session
        tv.setCallback(callback);
        box.addView(tv, new FrameLayout.LayoutParams(-1, -1));
        right.addView(box, new LinearLayout.LayoutParams(dp(640), dp(360)));
        logView = text("", 11, Color.rgb(200, 210, 200));
        logView.setTypeface(android.graphics.Typeface.MONOSPACE);
        ScrollView logScroll = new ScrollView(this);
        logScroll.setFocusable(false);
        logScroll.addView(logView);
        right.addView(logScroll, new LinearLayout.LayoutParams(dp(640), 0, 1f));
        root.addView(right, new LinearLayout.LayoutParams(-2, -1));
        setContentView(root);

        tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        PackageManager pm = getPackageManager();
        log("start sdk=" + Build.VERSION.SDK_INT + " model=" + Build.MODEL + " live_tv=" + pm.hasSystemFeature(PackageManager.FEATURE_LIVE_TV)
                + " leanback=" + pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) + " tvInputManager=" + (tim != null));
        if (tim != null) {
            try {
                tim.registerCallback(inputs, main);
            } catch (RuntimeException e) {
                log("registerCallback failed: " + e);
            }
        }
        refresh();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (tuned != null) {   // never keep a session on an input once the screen is gone (the TV's source, CEC)
            log("onStop: reset (session released) " + tuned);
            tv.reset();
            tuned = null;
            refresh();
        }
    }

    @Override
    protected void onDestroy() {
        if (tim != null) try { tim.unregisterCallback(inputs); } catch (RuntimeException ignored) {}
        tv.reset();
        super.onDestroy();
    }

    /** The rows: each input the TV reports (passthrough or a physical socket, as the sources popup), its state; then Sound and Stop. */
    private void refresh() {
        int focus = -1;
        for (int i = 0; i < rows.getChildCount(); i++) if (rows.getChildAt(i).hasFocus() || rows.getChildAt(i).isFocused()) focus = i;
        rows.removeAllViews();
        List<TvInputInfo> list = new ArrayList<>();
        int all = 0;
        if (tim != null) {
            try {
                for (TvInputInfo t : tim.getTvInputList()) {
                    all++;
                    if (InputLabels.listed(t.isPassthroughInput(), t.getType())) list.add(t);
                }
            } catch (RuntimeException e) {
                log("getTvInputList failed: " + e);
            }
        }
        status.setText("inputs reported: " + all + ", listed: " + list.size() + (list.isEmpty() ? " (no HDMI input: a box without HDMI-in?)" : "")
                + "\nOK tunes the preview; BACK leaves. Sound: " + (sound ? "on" : "muted") + ". Tuned: " + (tuned == null ? "none" : tuned));
        for (TvInputInfo t : list) {
            final String id = t.getId();
            int st = -1;
            try { st = tim.getInputState(id); } catch (RuntimeException ignored) {}
            String label = String.valueOf(t.loadLabel(this));
            String line = (id.equals(tuned) ? "▶ " : "") + label + "  [" + type(t.getType()) + (t.isPassthroughInput() ? ", passthrough" : ", NOT passthrough")
                    + ", " + state(st) + "]\n" + id + (t.getParentId() != null ? "  parent=" + t.getParentId() : "");
            rows.addView(row(line, v -> tune(id, label)));
        }
        rows.addView(row("Sound: " + (sound ? "on (OK to mute)" : "muted (OK to turn on)"), v -> {
            sound = !sound;
            tv.setStreamVolume(sound ? 1f : 0f);
            log("setStreamVolume " + (sound ? 1 : 0));
            refresh();
        }));
        rows.addView(row("Stop (TvView.reset)", v -> {
            log("reset " + tuned);
            tv.reset();
            tuned = null;
            refresh();
        }));
        int n = rows.getChildCount();
        rows.getChildAt(Math.max(0, Math.min(focus < 0 ? 0 : focus, n - 1))).requestFocus();
    }

    private void tune(String id, String label) {
        Uri uri = TvContract.buildChannelUriForPassthroughInput(id);
        log("tune " + label + " " + id + " uri=" + uri);
        try {
            tv.setStreamVolume(sound ? 1f : 0f);
            tv.tune(id, uri);
            tuned = id;
        } catch (RuntimeException e) {   // SecurityException on a TV that keeps it for system apps
            log("tune threw " + e);
            tuned = null;
        }
        refresh();
    }

    private final TvView.TvInputCallback callback = new TvView.TvInputCallback() {
        @Override public void onConnectionFailed(String inputId) { log("onConnectionFailed " + inputId); }
        @Override public void onDisconnected(String inputId) { log("onDisconnected " + inputId); }
        @Override public void onChannelRetuned(String inputId, Uri channelUri) { log("onChannelRetuned " + inputId + " " + channelUri); }
        @Override public void onTracksChanged(String inputId, List<TvTrackInfo> tracks) {
            StringBuilder s = new StringBuilder("onTracksChanged " + inputId + " n=" + (tracks == null ? 0 : tracks.size()));
            if (tracks != null) for (TvTrackInfo t : tracks) {
                s.append(" {").append(t.getType() == TvTrackInfo.TYPE_VIDEO ? "video " + t.getVideoWidth() + "x" + t.getVideoHeight() + "@" + t.getVideoFrameRate()
                        : t.getType() == TvTrackInfo.TYPE_AUDIO ? "audio ch=" + t.getAudioChannelCount() + " " + t.getAudioSampleRate() + "Hz" : "subtitle")
                        .append(" id=").append(t.getId()).append('}');
            }
            log(s.toString());
        }
        @Override public void onTrackSelected(String inputId, int type, String trackId) { log("onTrackSelected " + inputId + " type=" + type + " id=" + trackId); }
        @Override public void onVideoSizeChanged(String inputId, int width, int height) { log("onVideoSizeChanged " + inputId + " " + width + "x" + height); }
        @Override public void onVideoAvailable(String inputId) { log("onVideoAvailable " + inputId); }
        @Override public void onVideoUnavailable(String inputId, int reason) { log("onVideoUnavailable " + inputId + " reason=" + reason + " (" + reason(reason) + ")"); }
        @Override public void onContentAllowed(String inputId) { log("onContentAllowed " + inputId); }
        @Override public void onContentBlocked(String inputId, android.media.tv.TvContentRating rating) { log("onContentBlocked " + inputId + " " + (rating == null ? "" : rating.flattenToString())); }
        @Override public void onTimeShiftStatusChanged(String inputId, int status) { log("onTimeShiftStatusChanged " + inputId + " status=" + status); }
        @Override public void onEvent(String inputId, String eventType, Bundle eventArgs) { log("onEvent " + inputId + " " + eventType + " " + eventArgs); }
    };

    /** TvInputManager.VIDEO_UNAVAILABLE_REASON_*, by number (the newer ones are not in every SDK the TV runs). */
    static String reason(int r) {
        switch (r) {
            case 0: return "UNKNOWN";
            case 1: return "TUNING";
            case 2: return "WEAK_SIGNAL";
            case 3: return "BUFFERING";
            case 4: return "AUDIO_ONLY";
            case 5: return "NOT_CONNECTED";
            case 6: return "INSUFFICIENT_RESOURCE";
            case 7: return "CAS_INSUFFICIENT_OUTPUT_PROTECTION";
            case 8: return "CAS_PVR_RECORDING_NOT_ALLOWED";
            case 9: return "CAS_NO_LICENSE";
            case 10: return "CAS_LICENSE_EXPIRED";
            case 11: return "CAS_NEED_ACTIVATION";
            case 12: return "CAS_NEED_PAIRING";
            case 13: return "CAS_NO_CARD";
            case 14: return "CAS_CARD_MUTE";
            case 15: return "CAS_CARD_INVALID";
            case 16: return "CAS_BLACKOUT";
            case 17: return "CAS_REBOOTING";
            case 18: return "CAS_UNKNOWN";
            case 19: return "STOPPED";
            default: return "?";
        }
    }

    static String state(int s) {
        switch (s) {
            case 0: return "CONNECTED";
            case 1: return "CONNECTED_STANDBY";
            case 2: return "DISCONNECTED";
            default: return "state?";
        }
    }

    static String type(int t) {
        switch (t) {
            case TvInputInfo.TYPE_HDMI: return "HDMI";
            case TvInputInfo.TYPE_TUNER: return "TUNER";
            case TvInputInfo.TYPE_COMPOSITE: return "COMPOSITE";
            case TvInputInfo.TYPE_COMPONENT: return "COMPONENT";
            case TvInputInfo.TYPE_SVIDEO: return "SVIDEO";
            case TvInputInfo.TYPE_SCART: return "SCART";
            case TvInputInfo.TYPE_VGA: return "VGA";
            case TvInputInfo.TYPE_DVI: return "DVI";
            case TvInputInfo.TYPE_DISPLAY_PORT: return "DISPLAY_PORT";
            case TvInputInfo.TYPE_OTHER: return "OTHER";
            default: return "type " + t;
        }
    }

    private void log(String s) {
        Log.i(TAG, s);
        shown.insert(0, clock.format(new Date()) + "  " + s + "\n");
        if (shown.length() > 6000) shown.setLength(6000);
        if (logView != null) logView.setText(shown);
    }

    private TextView row(String s, View.OnClickListener click) {
        TextView v = text(s, 14, Color.WHITE);
        v.setPadding(dp(12), dp(8), dp(12), dp(8));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnClickListener(click);
        v.setOnFocusChangeListener((x, has) -> x.setBackgroundColor(has ? Color.rgb(60, 90, 140) : Color.TRANSPARENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        return super.onKeyDown(code, e);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
