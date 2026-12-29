package sa.urtv.home.tilawah;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import sa.urtv.home.R;

/**
 * Now playing. With the remote the whole screen is the control surface: OK, arrows, down for the sleep timer. By touch or a mouse (a car's screen, the phone's
 * mouse) the same by hand (Professor-uae's idea): the three buttons, the bar tapped or dragged, and «مؤقت النوم» shown under them. Nothing here takes the focus,
 * so the remote's keys and the look on a TV stay as they were.
 */
public class PlayerActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(sa.urtv.home.S.box(b)); }


    private final Handler handler = new Handler(Looper.getMainLooper());
    private Catalog cat;
    private TextView kind, title, artist, live, pos, dur, sleepInfo, hint;
    private final SeekPace seekPace = new SeekPace();   // a held left/right: one seek per 250 ms
    private View progressBlock, prev, next;
    private ProgressBar progress;
    private ImageView play;
    private long openedAt;
    private boolean dragging;   // a finger on the bar: render() leaves it alone until it lifts

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle state) {
        setTheme(Ui.theme(this));   // «المظهر»: the look and the light of now, before anything is drawn
        super.onCreate(state);
        Ui.oneLanguage(this);
        sa.urtv.home.Digits.init(this);   // the screensaver's «الأرقام» setting
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);
        Ui.localize(this);   // «اللغة»: English reads left to right, the layout's words in English
        Ui.glassPage(this, R.id.bg);   // the glass page
        cat = Catalog.get(this);
        openedAt = SystemClock.elapsedRealtime();
        NotifyAsk.once(this);   // Android 13+: the notifications permission, asked once, now that something plays (see NotifyAsk)

        kind = findViewById(R.id.kind);
        title = findViewById(R.id.title);
        artist = findViewById(R.id.artist);
        live = findViewById(R.id.live);
        pos = findViewById(R.id.pos);
        dur = findViewById(R.id.dur);
        sleepInfo = findViewById(R.id.sleepInfo);
        progressBlock = findViewById(R.id.progressBlock);
        progress = findViewById(R.id.progress);
        play = findViewById(R.id.play);
        prev = findViewById(R.id.prev);
        next = findViewById(R.id.next);
        hint = findViewById(R.id.hint);

        Ui.text(kind, "Thmanyah-Medium.otf", 15, R.color.gold);
        Ui.text(title, "ThmanyahDisplay-Bold.otf", 46, R.color.sand);
        Ui.text(artist, "Thmanyah-Regular.otf", 22, R.color.dim);
        Ui.text(live, "Thmanyah-Medium.otf", 14, R.color.gold);
        Ui.text(pos, "Thmanyah-Regular.otf", 14, R.color.dim);
        Ui.text(dur, "Thmanyah-Regular.otf", 14, R.color.dim);
        Ui.text(sleepInfo, "Thmanyah-Medium.otf", 14, R.color.gold);
        Ui.text(hint, "Thmanyah-Regular.otf", 14, R.color.dim);

        play.setOnClickListener(v -> MusicService.toggle(this));
        ((View) hint.getParent()).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) v.post(this::whole); });   // its first size
        prev.setOnClickListener(v -> { if (!adhanPlaying()) MusicService.prevAction(this); });
        next.setOnClickListener(v -> { if (!adhanPlaying()) MusicService.nextAction(this); });
        sleepInfo.setOnClickListener(v -> showSleep());
        progressBlock.setOnTouchListener((v, e) -> seekTouch(e));
    }

    /** The bar under a finger: it follows the drag, and the surah jumps there when the finger lifts (one seek, not dozens). */
    private boolean seekTouch(MotionEvent e) {
        int duration = MusicService.currentDuration();
        boolean can = duration > 0 && MusicService.currentSource() != Prefs.SOURCE_RADIO && !adhanPlaying();
        if (!can) { dragging = false; return false; }
        int part = SeekTouch.per1000(e.getX(), progress.getLeft(), progress.getWidth(), progress.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                dragging = true;
                progress.setProgress(part);
                pos.setText(Ui.digits(Ui.time(SeekTouch.at(part, duration))));
                return true;
            case MotionEvent.ACTION_UP:
                dragging = false;
                MusicService.seekBy(this, SeekTouch.at(part, duration) - MusicService.currentPosition());
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    @Override protected void onResume() {
        super.onResume();
        MusicService.keepForeground(this);   // 4.3.3 G1: the player in front may ask for the foreground notice Android refused earlier
        handler.removeCallbacks(refresh);
        handler.post(refresh);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
        dragging = false;
    }

    /** R-1574: with very large letters, or a name of two lines, the keys' line at the foot was cut: the name gives way (never under 24 sp), and all of it stands on the screen */
    private void whole() {
        View column = (View) hint.getParent();
        int w = column.getWidth(), h = column.getHeight();
        String now = w + "x" + h + "/" + title.getText() + "/" + artist.getText() + "/" + sleepInfo.getVisibility() + kind.getVisibility() + progressBlock.getVisibility();
        if (w == 0 || now.equals(fitted)) return;
        fitted = now;
        for (float size = 46; ; size -= 2) {
            title.setTextSize(size);
            column.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), 0);
            if (size <= 24 || column.getMeasuredHeight() <= h) break;
        }
        column.requestLayout();
    }

    private String fitted;

    private void render() {
        int source = MusicService.currentSource();
        if (source == Prefs.SOURCE_NONE) {
            if (SystemClock.elapsedRealtime() - openedAt > 4000) finish();
            return;
        }

        boolean adhan = source == Prefs.SOURCE_ADHAN;
        boolean radio = source == Prefs.SOURCE_RADIO;
        // an adhan is not a track: no skipping and no seeking, only stop/play and the sleep timer
        prev.setVisibility(adhan ? View.GONE : View.VISIBLE);
        next.setVisibility(adhan ? View.GONE : View.VISIBLE);
        hint.setText(Ui.str(this, adhan ? R.string.hint_adhan : R.string.hint_player));
        if (radio) {
            int index = MusicService.currentStation();
            if (index >= 0 && index < cat.stations.size()) title.setText(cat.stations.get(index).name);
            artist.setText("");
            kind.setVisibility(View.GONE);
            live.setVisibility(View.VISIBLE);
            progressBlock.setVisibility(View.GONE);
        } else if (source == Prefs.SOURCE_ADHAN) {
            title.setText(Ui.str(this, R.string.adhan));
            artist.setText(MusicService.adhanName() != null ? MusicService.adhanName() : "");
            kind.setVisibility(View.GONE);
            live.setVisibility(View.GONE);
            progressBlock.setVisibility(View.GONE);
        } else {
            title.setText(sa.urtv.home.S.t("سورة %s", cat.surahName(MusicService.currentSurah())));
            int index = MusicService.reciterIndex();
            if (index >= 0 && index < cat.reciters.size()) artist.setText(cat.reciters.get(index).name);
            if (!MusicService.ownTitle(this).isEmpty()) { title.setText(MusicService.ownTitle(this)); artist.setText(sa.urtv.home.S.t("من صوتياتي")); }   // a recording of the person's own
            kind.setText(Ui.str(this, R.string.now_playing));
            kind.setVisibility(View.VISIBLE);
            live.setVisibility(View.GONE);
            progressBlock.setVisibility(View.VISIBLE);

            int duration = MusicService.currentDuration();
            int position = MusicService.currentPosition();
            if (!dragging) pos.setText(Ui.digits(Ui.time(position)));
            dur.setText(duration > 0 ? Ui.digits(Ui.time(duration)) : "--:--");
            if (!dragging) progress.setProgress(duration > 0 ? (int) Math.min(1000L, 1000L * position / duration) : 0);
        }

        String error = MusicService.currentError();
        if (error != null) artist.setText(error);
        else if (MusicService.isBuffering()) artist.setText(Ui.str(this, R.string.buffering));
        play.setImageResource(MusicService.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);

        long left = MusicService.sleepAt() - System.currentTimeMillis();
        if (left > 0) {
            sleepInfo.setText(Ui.str(this, R.string.sleep_left, Ui.arabic((int) Math.ceil(left / 60000.0))));
            sleepInfo.setVisibility(View.VISIBLE);
        } else if (sleepInfo.isInTouchMode()) {   // no «down» key under a finger or a mouse: the words themselves open it
            sleepInfo.setText(Ui.str(this, R.string.sleep_timer));
            sleepInfo.setVisibility(View.VISIBLE);
        } else {
            sleepInfo.setVisibility(View.GONE);
        }
        whole();
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                if (event.getRepeatCount() == 0) MusicService.toggle(this);
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (event.getRepeatCount() == 0) MusicService.toggle(this);
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                MusicService.resume(this);
                return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                MusicService.pause(this);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (adhanPlaying()) return true;
                if (seekPace.due(event.getRepeatCount(), event.getEventTime())) MusicService.seekBy(this, 10_000);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (adhanPlaying()) return true;
                if (seekPace.due(event.getRepeatCount(), event.getEventTime())) MusicService.seekBy(this, -10_000);
                return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if (adhanPlaying()) return true;
                MusicService.nextAction(this);
                return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if (adhanPlaying()) return true;
                MusicService.prevAction(this);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (event.getRepeatCount() == 0) showSleep();
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    private boolean adhanPlaying() {
        return MusicService.currentSource() == Prefs.SOURCE_ADHAN;
    }

    private void showSleep() {
        final Dialog dialog = sa.urtv.home.FocusGuard.dialog(new Dialog(this));
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_sleep);
        Ui.say(dialog.findViewById(android.R.id.content));   // «اللغة»: the dialog's words

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.62f);
            window.setLayout(sa.urtv.home.Box.width(this),   // wide and low (24 Dec 2026): its choices two in a row
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        Ui.text((TextView) dialog.findViewById(R.id.sleep_title), "ThmanyahDisplay-Bold.otf", 27, R.color.sand);
        Ui.text((TextView) dialog.findViewById(R.id.sleep_subtitle), "Thmanyah-Regular.otf", 14, R.color.dim);

        LinearLayout items = dialog.findViewById(R.id.sleep_items);
        final String[] labels = {
                Ui.digits(Ui.str(this, R.string.sleep_30)), Ui.digits(Ui.str(this, R.string.sleep_60)), Ui.digits(Ui.str(this, R.string.sleep_90)),
                Ui.str(this, R.string.sleep_off), sa.urtv.home.S.t("شاشة سوداء"), Ui.str(this, R.string.stop_now)   // 4.4 #62: the picture off, the sound on
        };
        LinearLayout pair = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 2 == 0) {
                pair = new LinearLayout(this);
                pair.setLayoutDirection(sa.urtv.home.Dir.layout());   // R-1049: the first choice stands first: on the right in Arabic
                items.addView(pair, new LinearLayout.LayoutParams(-1, -2));
            }
            TextView row = (TextView) getLayoutInflater().inflate(R.layout.item_sleep, items, false);
            row.setText(labels[i]);
            Ui.text(row, "Thmanyah-Medium.otf", 20, i == labels.length - 1 ? R.color.red : R.color.sand);
            final int which = i;
            row.setOnClickListener(v -> {
                applySleep(which);
                dialog.dismiss();
            });
            LinearLayout.LayoutParams at = (LinearLayout.LayoutParams) row.getLayoutParams();
            at.width = 0;
            at.weight = 1f;
            if (i % 2 == 1) at.setMarginStart(Math.round(12 * getResources().getDisplayMetrics().density));
            pair.addView(row, at);
        }

        dialog.setOnShowListener(d -> {
            View first = items.getChildAt(0);
            if (first != null) first.requestFocus();
        });
        dialog.show();
    }

    private void applySleep(int which) {
        switch (which) {
            case 0:
            case 1:
            case 2: {
                int minutes = new int[]{30, 60, 90}[which];
                MusicService.sleep(this, minutes);
                sa.urtv.home.Say.make(this, Ui.str(this, R.string.sleep_left, Ui.arabic(minutes)),
                        Toast.LENGTH_SHORT).show();
                break;
            }
            case 3:
                MusicService.sleep(this, 0);
                break;
            case 4:   // 4.4 #62 «شاشة سوداء»: the player is already behind the «تلاوة وأذان» lock
                startActivity(new android.content.Intent(this, BlackScreenActivity.class));
                break;
            case 5:
                MusicService.stopAction(this);
                finish();
                break;
            default:
                break;
        }
    }
}
