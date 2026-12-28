"""4.4 the remote while a card is over the screensaver or its preview (CardKeys, on a JVM with small stand-ins for the WebView): the card's first press is the
card's, and a mark left by another screen or a page that does not answer can never keep the keys.
Run: python3 tests/card_keys_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


STUBS = {
    "android/view/KeyEvent.java": "package android.view; public class KeyEvent { public static final int KEYCODE_BACK = 4, KEYCODE_DPAD_UP = 19, KEYCODE_DPAD_DOWN = 20; final int c, a, r; public KeyEvent(int c, int a, int r) { this.c = c; this.a = a; this.r = r; } public int getKeyCode() { return c; } public int getAction() { return a; } public int getRepeatCount() { return r; } }",
    "android/webkit/ValueCallback.java": "package android.webkit; public interface ValueCallback<T> { void onReceiveValue(T t); }",
    "android/webkit/WebView.java": "package android.webkit; public class WebView { public String answer; public int asked; public ValueCallback<String> late; public void evaluateJavascript(String s, ValueCallback<String> cb) { asked++; if (answer == null) late = cb; else cb.onReceiveValue(answer); } }",
    "sa/urtv/screensaver/NowPlayingBridge.java": "package sa.urtv.screensaver; class NowPlayingBridge { static boolean card; static boolean reminderCard() { return card; } static void clearCard() { card = false; } }",
    "sa/urtv/screensaver/Run.java": """package sa.urtv.screensaver;
import android.view.KeyEvent; import android.webkit.WebView;
public class Run {
    static int passed;
    static void is(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); }
    /** a press and its release; true when both were taken */
    static boolean press(CardKeys k, WebView w, int code) { boolean d = k.took(new KeyEvent(code, 0, 0), w, () -> passed++), u = k.took(new KeyEvent(code, 1, 0), w, () -> passed++); return d && u; }
    public static void main(String[] a) {
        CardKeys k = new CardKeys(); WebView w = new WebView(); w.answer = "true";
        is("no card: the key is the screen's", !press(k, w, 4) && w.asked == 0 && passed == 0);
        NowPlayingBridge.card = true;
        is("a card the page has: the key is the card's and the screen stays", press(k, w, 4) && w.asked == 1 && passed == 0 && NowPlayingBridge.card);
        w.answer = "false";
        is("a mark left over, the page has no card: the key goes on and the mark is gone", press(k, w, 4) && passed == 1 && !NowPlayingBridge.card);
        is("and the next key is the screen's at once", !press(k, w, 4));
        for (String odd : new String[]{"null", "", "undefined"}) { NowPlayingBridge.card = true; w.answer = odd; passed = 0; press(k, w, 23); is("an answer that is not true (" + odd + "): the same", passed == 1 && !NowPlayingBridge.card); }
        NowPlayingBridge.card = true; w.answer = null; passed = 0;
        press(k, w, 21); boolean first = passed == 0; press(k, w, 21);
        is("a page that does not answer: the second press goes on", first && passed == 1 && !NowPlayingBridge.card);
        w.late.onReceiveValue("false");
        is("its late answer does nothing more", passed == 1);
        NowPlayingBridge.card = true; passed = 0; press(k, null, 4);
        is("no page: the key goes on", passed == 1 && !NowPlayingBridge.card);
        NowPlayingBridge.card = true; w.answer = "false"; passed = 0;
        is("Home, Power and the volume are Android's", !press(k, w, 3) && !press(k, w, 26) && !press(k, w, 24) && passed == 0);
    }
}"""}
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        files = []
        for name, body in STUBS.items():
            f = Path(tmp, "src", name)
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(body, encoding="utf-8")
            files.append(str(f))
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *files, str(APP / "CardKeys.java"), str(APP / "ReminderKeys.java")], capture_output=True, text=True)
        check("CardKeys compiles on a JVM", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            r = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.Run"], capture_output=True, text=True, encoding="utf-8")
            print(r.stdout, end="")
            failed += r.returncode != 0 or "FAIL" in r.stdout or r.stdout.count("PASS") != 11
else:
    print("SKIP the JVM run (no javac here)")

dream, preview = ((APP / f).read_text(encoding="utf-8") for f in ("ScreenDream.java", "MainActivity.java"))
part = lambda s, a: s.split(a)[1].split("\n    }\n")[0]
check("the screensaver and the preview both give their keys through CardKeys", all("cardKeys.took(e, net.covered() ? null : web, " in part(s, "public boolean dispatchKeyEvent(KeyEvent e) {") for s in (dream, preview)))
check("a key the page did not take ends the screensaver as any key, and closes the preview", "if (attached) super.dispatchKeyEvent(key);" in dream and "cardKeys.took(e, net.covered() ? null : web, this::finish)" in preview)
check("each new page starts with no card", all("NowPlayingBridge.clearCard();" in s.split(a)[1].split("SaverStart.begin(")[0] for s, a in ((dream, "private void show(final boolean start) {"), (preview, "private void show() {"))))
check("the preview clears the mark as it goes (onStop, or onDestroy without one)", all("NowPlayingBridge.clearCard();" in part(preview, a) for a in ("protected void onStop() {", "protected void onDestroy() {")))
sys.exit(1 if failed else 0)
