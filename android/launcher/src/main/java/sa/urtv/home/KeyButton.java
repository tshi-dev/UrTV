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

    /** may the add-on ask for this TV's remote keys for this use (KeyFilterRule: the one rule, asked by every path) */
    private static boolean may(int use) { return KeyFilterRule.may(use, TV, Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.VERSION.SDK_INT); }

    /** a key filter may be on at all on this TV: only one on the list */
    static boolean mayFilter() { return KeyFilterRule.tv(TV, Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.VERSION.SDK_INT); }

    /** a mouse or a gamepad is connected now (KeyFilterRule.pointer) */
    static boolean pointerOn() {
        boolean strict = KeyFilterRule.pointerStrict(TV, Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE, Build.BOARD);
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null) continue;
            boolean points = d.supportsSource(InputDevice.SOURCE_MOUSE) || d.supportsSource(InputDevice.SOURCE_TOUCHPAD) || d.supportsSource(InputDevice.SOURCE_GAMEPAD) || d.supportsSource(InputDevice.SOURCE_JOYSTICK);
            boolean external = Build.VERSION.SDK_INT < 29 || d.isExternal();   // before Android 10 it cannot be asked: every one counts, as before
            if (points && KeyFilterRule.pointer(true, d.isVirtual(), external, d.hasKeys(KeyEvent.KEYCODE_DPAD_CENTER)[0], strict)) return true;
        }
        return false;
    }

    /** the TV's firmware runs the remote's buttons itself (CVTE's HOTKEYSERVICE; the idea is Afnon's FirmwareKeys, MIT). Not readable = no */
    static boolean firmwareKeys() {
        try { return Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "HOTKEYSERVICE") != null; }
        catch (Throwable e) { return false; }
    }

    /** the add-on may listen for taught buttons, and to teach one, on this TV; else they work on our home only */
    static boolean taughtAllowed() { return may(KeyFilterRule.TAUGHT); }

    /** Xiaomi's burst window (one press arrives as 5 to 8), 0 elsewhere */
    static long burstMs() { return TV == RemoteButtons.XIAOMI ? RemoteButtons.XIAOMI_BURST_MS : 0; }

    /** a key filter for the remote's app buttons is safe here (a TV on the list, not TCL's Android 11, where any filter doubles the volume steps: Free My TV #325) */
    static boolean filterSafe() { return may(KeyFilterRule.APP_BUTTON); }
    /** the Home key's catch may filter keys on this TV (off on Xiaomi only, but its Google TVs on RemoteButtons.XIAOMI_GTV_HOME_CATCH: R-405) */
    static boolean homeCatchSafe() { return may(KeyFilterRule.HOME_CATCH); }
    /** a Xiaomi Google TV of RemoteButtons.XIAOMI_GTV_HOME_CATCH (R-406) */
    static boolean xiaomiGtv() { return may(KeyFilterRule.XIAOMI_GTV_BUTTON); }
}
