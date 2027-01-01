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
    /** R-1746: no longer than this without a picture (the home stands there with its photo as long: SaverPass.LEFT_MS); then one of our own photos, never the dark ground alone */
    static final long HOLD_MS = 2_500;
    private boolean closed, content, again;
    private int photoNo;
    private final Runnable close = this::close;

    @Override protected void onCreate(Bundle b) {
        again = b != null;
        // R-1756: Android made the window anew (another screen, a keyboard): a start like every other, not the home's photo of then
        if (!again) photoNo = SaverOpening.early(this, homePhoto(), getResources().getDisplayMetrics().widthPixels);
        super.onCreate(b);
        if (again) { close(); return; }
        final View all = getWindow().getDecorView();
        final long t0 = SystemClock.uptimeMillis();
        all.postDelayed(late, HOLD_MS);
        all.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {   // nothing of this window is drawn before its picture is there: until then the TV shows the home
            @Override public boolean onPreDraw() {
                if (!content && SystemClock.uptimeMillis() - t0 < HOLD_MS) return false;
                all.getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
            }
        });
        all.postDelayed(close, HOLD_MS + 500);   // after it, or Android 12 would take the home away under an empty window; whatever became of the first frame: the home does not stay under this for long
    }

    /** the picture is still being read: the small soft photo that is in the app itself (8 KB, the opening of a first start) becomes the window's ground, and the window is drawn */
    private final Runnable late = this::late;

    private void late() {
        if (content || isFinishing()) return;
        android.graphics.drawable.Drawable d = SaverOpening.first(this);
        if (d != null) getWindow().setBackgroundDrawable(d);
        getWindow().getDecorView().invalidate();
    }

    @Override public void setContentView(View v) { content = true; super.setContentView(v); }

    @Override String homePhoto() {
        String p = null;
        if (again || !new Prefs(this).homePass()) return "";   // switched off a moment ago: the opening of before
        try { p = getIntent().getStringExtra(PHOTO); } catch (RuntimeException ignored) { }   // an extra that cannot be read
        return p == null ? "" : p;
    }

    @Override void drawn() { close(); }

    @Override protected void onDestroy() {
        SaverOpening.drop(photoNo);   // left before its first frame: the photo goes with it
        getWindow().getDecorView().removeCallbacks(late);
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
