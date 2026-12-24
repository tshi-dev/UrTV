package sa.urtv.home.setup;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * 4.4: the empty page behind a press of Home that our home may not answer by itself (HomeDoor). It draws nothing: the state is read on a thread, then the TV's own home is opened (and
 * this page stays under it until it came, so a home that does not come is known), or our home, the trial's page, or the plain page.
 */
public final class DoorActivity extends Activity {
    static final String MARKED = "marked";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean front, passing;
    private int asks;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); ask(); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); ask(); }

    private void ask() {
        handler.removeCallbacksAndMessages(null);
        passing = false;
        final int mine = ++asks;
        final boolean marked = getIntent().getBooleanExtra(MARKED, false);
        final Context app = getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            final HomeDoor.Look l = HomeDoor.read(app);
            int d = l.decide(true);
            if (d == PassRule.PASS) {
                FileStore f = new FileStore(app);
                String line = PassRule.passed(f.get(HomeDoor.TRIES), marked, SystemClock.elapsedRealtime());
                try { f.put(HomeDoor.TRIES, line); } catch (java.io.IOException ignored) { }
                if (PassRule.broken(line)) d = PassRule.PAGE;
            }
            final int go = d;
            runOnUiThread(new Runnable() { @Override public void run() { if (mine == asks && !isFinishing()) go(go, l); } });
        } }, "home-door").start();
    }

    private void go(int d, HomeDoor.Look l) {
        try {
            switch (d) {
                case PassRule.PASS:
                    passing = true;
                    startActivity(HomeDoor.intent(l.stock));
                    handler.postDelayed(new Runnable() { @Override public void run() { came(true); } }, PassRule.COMES_MS);
                    return;
                case PassRule.ASK: TrialActivity.byHand(this); finish(); return;
                case PassRule.SHOW: ours(); return;
                case PassRule.APPS: startActivity(new Intent().setClassName(this, "sa.urtv.home.SafeActivity").putExtra(sa.urtv.home.SafeActivity.APPS, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish(); return;   // R-716
                default: page(d == PassRule.HELD ? RescueActivity.STARTS : RescueActivity.NO_STOCK); return;
            }
        } catch (RuntimeException e) {
            if (d == PassRule.PASS) page(RescueActivity.NO_STOCK); else ours();
        }
    }

    /** still here when the TV's own home should have covered us: one that is on its way (we are not in front) gets the same time once more */
    private void came(boolean again) {
        if (!passing) return;
        if (!front && again) { handler.postDelayed(new Runnable() { @Override public void run() { came(false); } }, PassRule.COMES_MS); return; }
        page(RescueActivity.NO_STOCK);
    }

    @Override protected void onResume() { super.onResume(); front = true; }
    @Override protected void onPause() { front = false; super.onPause(); }

    /** something covers this page: the TV's own home came */
    @Override protected void onStop() { super.onStop(); if (passing) { passing = false; finish(); } }

    private void page(String why) {
        passing = false;
        try { startActivity(new Intent(this, RescueActivity.class).putExtra(RescueActivity.WHY, why).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { ours(); return; }
        finish();
    }

    private void ours() {
        try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClassName(this, "sa.urtv.home.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
        finish();
    }

    @Override protected void onDestroy() { asks++; handler.removeCallbacksAndMessages(null); super.onDestroy(); }
}
