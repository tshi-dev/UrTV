package ci.factory.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { c.startForegroundService(new Intent(c, Keeper.class).putExtra("boot", true)); }
}
