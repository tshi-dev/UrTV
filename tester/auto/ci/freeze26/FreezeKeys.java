import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.lang.reflect.Method;

/**
 * Remote keys at exact moments, for the CI emulator only (run.py; never in an APK): «input keyevent» starts a process for every key, half a second each, and the top row
 * closes in 160 to 360 ms. It sends as «input» does (the same event, waits until the app has finished the key).
 *   CLASSPATH=freezekeys.jar app_process /system/bin FreezeKeys 8 DPAD_LEFT:250 DPAD_DOWN:260 DPAD_UP:0
 * NAME:ms = the key, and how long after its start the next one starts. Says «key NAME at MS took MS» for each and «done» at the end; «HELD NAME» (exit 7) when a key is not
 * finished in that many seconds; an unknown name or a refused key is «BAD …» (exit 3).
 */
public final class FreezeKeys {
    private static volatile long since;
    private static volatile String name = "";

    public static void main(String[] a) throws Exception {
        final long limit = Long.parseLong(a[0]) * 1000;
        int[] codes = new int[a.length];
        for (int i = 1; i < a.length; i++) {
            codes[i] = KeyEvent.keyCodeFromString("KEYCODE_" + a[i].split(":")[0]);
            if (codes[i] == KeyEvent.KEYCODE_UNKNOWN) end("BAD name " + a[i], 3);
        }
        Class<?> c = Class.forName("android.hardware.input.InputManager");
        Object im = c.getMethod("getInstance").invoke(null);
        Method inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        Thread watch = new Thread(() -> {
            while (true) {
                SystemClock.sleep(50);
                long s = since;
                if (s != 0 && SystemClock.uptimeMillis() - s > limit) end("HELD " + name, 7);
            }
        });
        watch.setDaemon(true);
        watch.start();
        long first = SystemClock.uptimeMillis(), next = first;
        for (int i = 1; i < a.length; i++) {
            SystemClock.sleep(Math.max(0, next - SystemClock.uptimeMillis()));
            long t = SystemClock.uptimeMillis();
            name = a[i].split(":")[0];
            since = t;
            for (int action : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                KeyEvent e = new KeyEvent(t, SystemClock.uptimeMillis(), action, codes[i], 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
                if (!(Boolean) inject.invoke(im, e, 2)) end("BAD refused " + name, 3);   // 2 = wait until it is finished
            }
            since = 0;
            System.out.println("key " + name + " at " + (t - first) + " took " + (SystemClock.uptimeMillis() - t));
            next = t + Long.parseLong(a[i].split(":")[1]);
        }
        end("done", 0);
    }

    private static synchronized void end(String s, int code) {
        System.out.println(s);
        System.out.flush();
        Runtime.getRuntime().halt(code);
    }
}
