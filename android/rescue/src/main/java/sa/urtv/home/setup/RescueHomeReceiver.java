package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/**
 * R-1477: turns this app's own home screen (the alias RescueHome) on and off when the TV's adb says so (RescueHome.ARM, DISARM). Android lets its shell turn whole apps on and off, never one
 * part of an app («Shell cannot change component state»); an app may do that to its own parts. The manifest lets only a sender with android.permission.DUMP in: the TV's shell, never a plain app.
 */
public final class RescueHomeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (RescueHome.ON.equals(a)) set(c, PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
        else if (RescueHome.OFF.equals(a)) set(c, PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
    }

    static void set(Context c, int state) {
        try { c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, RescueHome.ALIAS_CLASS), state, PackageManager.DONT_KILL_APP); }
        catch (RuntimeException ignored) { }   // whoever asked reads the TV's homes back
    }
}
