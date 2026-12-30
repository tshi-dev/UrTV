package sa.urtv.screensaver;

import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;

/**
 * R-1450 the preview (MainActivity), started from our home with the photo and the clock it is already showing: nothing stands between the two (its window has no ground of its own until
 * its first frame is drawn, the theme). Only our home may start it (READ_CONFIG); every other start of the preview is MainActivity as it was.
 */
public class HomeSaverActivity extends MainActivity {
    static final String PHOTO = "home_photo";
    /** no longer than this without a picture: then the page's own ground, as every start has it */
    static final long HOLD_MS = 1_000;
    private boolean closed, content;
    private int photoNo;
    private final Runnable close = this::close;

    @Override protected void onCreate(Bundle b) {
        photoNo = SaverOpening.early(this, homePhoto(), getResources().getDisplayMetrics().widthPixels);
        super.onCreate(b);
        final View all = getWindow().getDecorView();
        final long t0 = SystemClock.uptimeMillis();
        all.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {   // nothing of this window is drawn before its picture is there: until then the TV shows the home
            @Override public boolean onPreDraw() {
                if (!content && SystemClock.uptimeMillis() - t0 < HOLD_MS) return false;
                all.getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
            }
        });
        all.postDelayed(close, 2_000);   // whatever became of the first frame: the home does not stay under this for long
    }

    @Override public void setContentView(View v) { content = true; super.setContentView(v); }

    @Override String homePhoto() {
        String p = null;
        try { p = getIntent().getStringExtra(PHOTO); } catch (RuntimeException ignored) { }   // an extra that cannot be read
        return p == null ? "" : p;
    }

    @Override void drawn() { close(); }

    @Override protected void onDestroy() {
        SaverOpening.drop(photoNo);   // left before its first frame: the photo goes with it
        getWindow().getDecorView().removeCallbacks(close);   // and nothing holds this window for its two seconds
        super.onDestroy();
    }

    /** drawn: the home under it may rest now (from Android 12 the window began see-through: Android puts a black one of its own there otherwise) */
    private void close() {
        if (closed) return;
        closed = true;
        if (Build.VERSION.SDK_INT >= 31 && !isFinishing()) try { setTranslucent(false); } catch (RuntimeException ignored) { }
    }
}
