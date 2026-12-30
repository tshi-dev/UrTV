package ci.factory.home;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

/** the maker's home: a row of buttons for the arrows */
public final class Desk extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String habit = String.valueOf(android.provider.Settings.Global.getString(getContentResolver(), "ci_factory"));   // s30_stock: a home that Android names and that does not work
        if (habit.contains("crash")) throw new IllegalStateException("ci: crashes at its start");
        if (habit.contains("late")) new android.os.Handler(getMainLooper()).postDelayed(new Runnable() { @Override public void run() { throw new IllegalStateException("ci: crashes a moment later"); } }, 1500);
        LinearLayout row = new LinearLayout(this);
        for (String s : new String[] {"Live TV", "Media", "Apps", "Source", "Settings"}) { Button x = new Button(this); x.setText(s); row.addView(x); }
        setContentView(row);
        try { startForegroundService(new android.content.Intent(this, Keeper.class)); } catch (RuntimeException ignored) { }
    }
    @Override public void onBackPressed() { }
}
