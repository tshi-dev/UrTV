package ci.factory.home;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

/** the maker's home: a row of buttons for the arrows */
public final class Desk extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout row = new LinearLayout(this);
        for (String s : new String[] {"Live TV", "Media", "Apps", "Source", "Settings"}) { Button x = new Button(this); x.setText(s); row.addView(x); }
        setContentView(row);
        try { startForegroundService(new android.content.Intent(this, Keeper.class)); } catch (RuntimeException ignored) { }
    }
    @Override public void onBackPressed() { }
}
