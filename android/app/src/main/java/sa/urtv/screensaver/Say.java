package sa.urtv.screensaver;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * R-951 (the owner, 25 Dec 2026: every page and every feature has our design): a short message in the face of our own notice (HomeNotice, SettingsActivity.notice)
 * instead of the TV's grey bubble with the TV's font: a slate rectangle with an 8 dp corner (never a pill), soft white words in Thmanyah, bottom centre, 36 dp up.
 *
 * <p>Android draws an app's own face only while the app is in front, and shows NOTHING otherwise (Android 11 and later). So it is used only from a screen of ours
 * that is on the TV; a receiver, a service, a screen that is not drawn yet or is covered gets the plain text toast, as before: the words are never lost.
 *
 * <p>This file is the SAME in both apps (only the package line differs): tests/design_everywhere_test.py fails when the two copies differ.
 */
public final class Say {
    private Say() { }

    private static Typeface face;   // the UI thread's only

    /** as Toast.makeText; the caller calls show() */
    public static Toast make(Context c, CharSequence text, int length) {
        Toast plain = Toast.makeText(c, text, length);
        if (!(c instanceof Activity) || !front((Activity) c)) return plain;
        try {
            float d = c.getResources().getDisplayMetrics().density;
            TextView v = new TextView(c);
            v.setText(text);
            v.setMaxLines(4);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            if (face == null) face = Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-Regular.otf");
            v.setTypeface(face);
            v.setTextColor(0xFFF1EBDD);
            v.setGravity(Gravity.CENTER);
            v.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
            v.setPadding(Math.round(22 * d), Math.round(12 * d), Math.round(22 * d), Math.round(12 * d));
            v.setMaxWidth(Math.round(c.getResources().getDisplayMetrics().widthPixels * 0.6f));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(8 * d);
            bg.setColor(0xF02B2E36);
            v.setBackground(bg);
            Toast ours = new Toast(c);
            ours.setDuration(length);
            ours.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, Math.round(36 * d));
            ours.setView(v);
            return ours;
        } catch (RuntimeException e) {   // no font, an odd TV: the words in the TV's own way
            return plain;
        }
    }

    /** this screen is drawn and nothing of another app is over it */
    private static boolean front(Activity a) {
        if (a.isFinishing() || a.isDestroyed() || a.getWindow() == null || a.getWindow().getDecorView().getWindowVisibility() != View.VISIBLE) return false;
        ActivityManager.RunningAppProcessInfo me = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(me);
        return me.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
    }
}
