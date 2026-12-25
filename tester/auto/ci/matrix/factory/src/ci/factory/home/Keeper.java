package ci.factory.home;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

/** the habits of the settings key ci_factory: «boot» opens its own home twice after a start, «key» opens it at every press of Home, whoever is the TV's home */
public final class Keeper extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private BroadcastReceiver keys;

    private boolean habit(String w) { return String.valueOf(Settings.Global.getString(getContentResolver(), "ci_factory")).contains(w); }
    private void mine(String why) {
        Log.i("CIFactory", "own home opened: " + why);
        try { startActivity(new Intent().setClassName(this, "ci.factory.home.Desk").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { Log.i("CIFactory", "refused"); }
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("f", "f", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "f").setSmallIcon(android.R.drawable.ic_menu_view).build());
        if (i != null && i.getBooleanExtra("boot", false) && habit("boot")) for (int s : new int[] {6, 20}) h.postDelayed(new Runnable() { @Override public void run() { mine("boot"); } }, s * 1000L);
        if (keys == null) {
            keys = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent k) { if ("homekey".equals(k.getStringExtra("reason")) && habit("key")) h.postDelayed(new Runnable() { @Override public void run() { mine("key"); } }, 300); }
            };
            registerReceiver(keys, new IntentFilter("android.intent.action.CLOSE_SYSTEM_DIALOGS"));
        }
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
