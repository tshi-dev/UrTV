package sa.urtv.home;

import android.os.Build;
import android.view.InputDevice;
import android.view.KeyEvent;

/**
 * «أزرار الريموت»: which of this TV's remote app buttons a key event is (RemoteButtons' table), read the same way by the home (MainActivity, on our
 * screen) and by «إضافات تلفزيونك» (ExtrasA11yService, over other apps; android/extras/build.gradle copies this file). The device's ids are read only
 * where the table checks the remote (onn, the Chromecast); nothing of the key is kept or logged.
 */
final class KeyButton {
    private KeyButton() { }

    /** this TV, as RemoteButtons knows it (by maker, brand, model and Android version) */
    static final int TV = RemoteButtons.tv(Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE, Build.VERSION.SDK_INT);

    /** the button's id (RemoteButtons.idOf), or null: any other key, a gamepad's, or another remote's on onn and the Chromecast */
    static String of(KeyEvent e) {
        boolean pad = gamepad(e);
        int vendor = -1, product = -1;
        if (TV == RemoteButtons.ONN || TV == RemoteButtons.SABRINA) {
            InputDevice d = InputDevice.getDevice(e.getDeviceId());
            if (d != null && Build.VERSION.SDK_INT >= 19) { vendor = d.getVendorId(); product = d.getProductId(); }
        }
        return RemoteButtons.idOf(TV, e.getKeyCode(), e.getScanCode(), pad, vendor, product);
    }

    /** a controller's key, never a remote's */
    static boolean gamepad(KeyEvent e) {
        int src = e.getSource();
        return (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (src & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
    }

    /** 4.4 «علّم زر»: a button this remote's table has already (it has a row of its own in the settings): by its numbers alone, as the add-on hands them */
    static boolean known(int code, int scan) {
        return RemoteButtons.idOf(TV, code, scan, false, TV == RemoteButtons.ONN ? 0x0957 : 0x18d1, TV == RemoteButtons.ONN ? 0x0031 : 0x9450) != null;
    }

    /** 4.4 «علّم زر»: why this key cannot be taught (TaughtKeys.OK: it can) */
    static int refusal(KeyEvent e) {
        return TaughtKeys.refusal(e.getKeyCode(), e.getScanCode(), gamepad(e), RemoteButtons.homeKey(e.getKeyCode(), Build.MANUFACTURER, Build.BRAND));
    }

    private static final boolean XIAOMI = TaughtKeys.xiaomi(Build.MANUFACTURER, Build.BRAND);

    /** the add-on may listen for taught buttons on this TV (TaughtKeys.filterAllowed) */
    static boolean taughtAllowed() { return TaughtKeys.filterAllowed(Build.VERSION.SDK_INT, filterSafe(), XIAOMI); }

    /** 4.4: a remote nobody has read (RemoteButtons.NONE), not a Xiaomi: Android's own numbers for YouTube and Netflix (KeyApps.referenceOwn) */
    static boolean referenceTv() { return TV == RemoteButtons.NONE && !XIAOMI && Build.VERSION.SDK_INT >= SettingsKey.MIN_FILTER_SDK; }

    /** Xiaomi's burst window (one press arrives as 5 to 8), 0 elsewhere */
    static long burstMs() { return TV == RemoteButtons.XIAOMI ? RemoteButtons.XIAOMI_BURST_MS : 0; }

    /** a key filter is safe here (not TCL's Android 11, where any filter doubles the volume steps: Free My TV #325) */
    static boolean filterSafe() { return RemoteButtons.filterSafe(TV, Build.VERSION.SDK_INT); }
    /** the Home key's catch may filter keys on this TV (off on Xiaomi only, but its Google TVs on RemoteButtons.XIAOMI_GTV_HOME_CATCH: R-405) */
    static boolean homeCatchSafe() { return RemoteButtons.homeCatchSafe(TV, Build.MODEL); }
    /** a Xiaomi Google TV of RemoteButtons.XIAOMI_GTV_HOME_CATCH (R-406) */
    static boolean xiaomiGtv() { return RemoteButtons.xiaomiGtv(TV, Build.MODEL); }
}
