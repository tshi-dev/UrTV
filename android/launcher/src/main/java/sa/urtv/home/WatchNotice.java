package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import sa.urtv.home.tilawah.AdhanFront;

/**
 * The kind word before the time ends (15, 5 and 1 minutes): a small bar with the moon, eight seconds, in our own pages' corner; over another app the add-on
 * draws the same (Extras.notice, with the TV's permission it already has), and without it Android's own short line. No sound, never focused, nothing is asked.
 */
final class WatchNotice {
    private WatchNotice() { }

    private static final int CREAM = 0xFFFFF8EC, GOLD = 0xFFF0D48E;

    /** off the UI thread (the add-on is asked) */
    static void say(Context app, int minutes, boolean kids) {
        S.init(app);
        final String line = kids ? WatchWords.leftForKids(minutes) : WatchWords.left(minutes);
        final Activity ours = Front.now();
        if (ours != null) {
            new Handler(Looper.getMainLooper()).post(() -> { if (!ours.isFinishing() && !ours.isDestroyed()) showIn(ours, line); });
            return;
        }
        if (!kids && AdhanFront.whereNow(app) == AdhanFront.AT_SAVER) return;   // nobody is watching
        Bundle b = new Bundle();
        b.putString(ExtrasWords.HEAD, S.tv(WatchWords.NAME));
        b.putString(ExtrasWords.LINE, line);
        b.putBoolean(ExtrasWords.RTL, Dir.rtl());
        b.putBoolean(ExtrasWords.MOON, true);
        if (Extras.notice(b)) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try { Toast.makeText(app, line, Toast.LENGTH_LONG).show(); } catch (RuntimeException ignored) { }
        });
    }

    private static void showIn(Activity a, String line) {
        final ViewGroup root;
        try { root = (ViewGroup) a.getWindow().getDecorView(); } catch (RuntimeException e) { return; }
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        final View box = view(a, line, dm.heightPixels / 1080f);
        box.setFocusable(false);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Dir.start(true));   // the owner's corner, as every notice of ours
        p.rightMargin = (int) (dm.widthPixels * 0.025f);
        p.topMargin = (int) (dm.heightPixels * 0.045f);
        try { root.addView(box, p); } catch (RuntimeException e) { return; }
        final float away = dm.widthPixels * 0.4f;
        box.setTranslationX(away);
        box.animate().translationX(0).setDuration(450).start();
        new Handler(Looper.getMainLooper()).postDelayed(() -> box.animate().translationX(away).setDuration(450).withEndAction(() -> {
            if (box.getParent() == root) root.removeView(box);
        }).start(), KickoffOverlay.SHOW_MS);
    }

    static View view(Context c, String line, float u) {
        LinearLayout box = new LinearLayout(c);
        box.setLayoutDirection(Dir.layout());
        box.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0C0E12);   // as every notice of ours: flat and opaque
        bg.setCornerRadius(28 * u);
        box.setBackground(bg);
        box.setPadding((int) (28 * u), (int) (22 * u), (int) (36 * u), (int) (24 * u));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams((int) (64 * u), (int) (64 * u));
        m.setMarginEnd((int) (24 * u));
        box.addView(new MoonArt.Dot(c), m);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(c, S.tv(WatchWords.NAME), GOLD, 24 * u, false));
        words.addView(text(c, line, CREAM, 36 * u, true));
        box.addView(words);
        return box;
    }

    private static TextView text(Context c, String s, int color, float px, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        t.setSingleLine(true);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return t;
    }
}
