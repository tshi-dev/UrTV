package sa.urtv.screensaver;

import android.view.KeyEvent;
import android.webkit.WebView;

/**
 * The remote while a card (a task's, «دعاء الوسيلة») is over the page, for the screensaver and its preview: ReminderKeys says what the key is, the page does it.
 * A key can never be lost for good: when the page says it had no card, does not answer until the next press, or is gone, the mark is cleared and the key goes on
 * as it would have (Pass).
 */
final class CardKeys {
    /** the key as it would have gone with no card: the screensaver ends */
    interface Pass { void go(); }

    private final ReminderKeys keys = new ReminderKeys();
    private WebView asked;   // the page that has not answered the last press yet

    /** true: the key was the card's. Called on the UI thread, where the page answers too */
    boolean took(KeyEvent e, WebView web, Pass pass) {
        int r = keys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), NowPlayingBridge.reminderCard());
        if (r == ReminderKeys.PASS) return false;
        if (r == ReminderKeys.EAT) return true;
        if (web == null || asked == web) {
            asked = null;
            NowPlayingBridge.clearCard();
            pass.go();
            return true;
        }
        asked = web;
        web.evaluateJavascript("!!(window.reminderKey&&reminderKey('" + (r == ReminderKeys.OK ? "ok" : r == ReminderKeys.MOVE ? "move" : away(e.getKeyCode())) + "'))", v -> {
            if (asked != web) return;   // passed already, or another page's
            asked = null;
            if ("true".equals(v)) return;
            NowPlayingBridge.clearCard();
            pass.go();
        });
        return true;
    }

    /** the keys that put a card away, by name: «صباح المدرسة» has ▲ ▼ of its own, a card takes them as any other */
    private static String away(int key) { return key == KeyEvent.KEYCODE_BACK ? "back" : key == KeyEvent.KEYCODE_DPAD_UP ? "up" : key == KeyEvent.KEYCODE_DPAD_DOWN ? "down" : "away"; }
}
