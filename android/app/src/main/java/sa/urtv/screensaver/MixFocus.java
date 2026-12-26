package sa.urtv.screensaver;

import android.view.Window;
import android.view.WindowManager;

/** 4.4 beta 2, the owner's test of build 525: a wide picker sits over the home's photo, quietly dimmed, the busy settings page away while it is open (SettingsActivity.onlyPhoto). */
final class MixFocus {
    private MixFocus() { }

    /** how much darker the photo behind the picker is (0 not, 1 black). R-969: it was 0.85, a black page; the settings themselves are away now */
    static final float DIM = 0.3f;

    static void calm(Window w) {
        if (w == null) return;
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(DIM);
    }
}
