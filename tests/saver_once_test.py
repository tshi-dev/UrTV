#!/usr/bin/env python3
"""R-790: the screensaver's page is built once at a start. A setting that changes the page's address while the start is on its way is already in the page when it is
made, so nothing is built again for it; the first-run city note, counted at the start, is no change either. The real show(), createPage() and rebuild of the dream and
of the preview, the real StartGate, PagePush and Prefs.screenUrl run on a JVM here. Run: python3 tests/saver_once_test.py"""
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
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    if not ok:
        failed += 1


def method(src, head):
    """a method with its body, "" when the source has none"""
    a = src.find(head)
    return "" if a < 0 else src[a:src.index("\n    }\n", a) + 7]


prefs = (APP / "Prefs.java").read_text(encoding="utf-8")
HOSTS = {"ScreenDream": ("private void rebuildIfChanged(Context c) {", "private void rebuild() {", "private void show(final boolean start) {"), "MainActivity": ("private void rebuild() {", "private void show() {")}
FAKE = {
    "android/content/Context.java": "package android.content; public class Context { }",
    "android/view/View.java": """package android.view; public class View { public static final int SYSTEM_UI_FLAG_FULLSCREEN = 1, SYSTEM_UI_FLAG_HIDE_NAVIGATION = 2, SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 4, SYSTEM_UI_FLAG_LAYOUT_STABLE = 8;
  public void setSystemUiVisibility(int f) { } }""",
    "android/webkit/WebView.java": """package android.webkit; public class WebView extends android.view.View { public final String url; public WebView(String url) { this.url = url; }
  public interface Said { void it(String r); } public void evaluateJavascript(String s, Said r) { r.it("false"); } }""",
    "android/graphics/drawable/ColorDrawable.java": "package android.graphics.drawable; public class ColorDrawable { public ColorDrawable(int c) { } }",
    "sa/urtv/screensaver/Fakes.java": """package sa.urtv.screensaver;
import android.content.Context; import android.webkit.WebView; import java.util.ArrayDeque;
class Prefs {
  static String page = "tv.html#city=riyadh"; static int notes; static boolean chosen, note;
  Prefs(Context c) { }
  final Sp sp = new Sp();
  static class Sp { int getInt(String k, int d) { return notes; } Sp edit() { return this; } Sp putInt(String k, int v) { notes = v; return this; } void apply() { } }
  String dashboardUrl(Context c) { return page; }
  boolean cityChosen() { return chosen; }
  boolean cityNoteDue() { return note && !chosen && notes < 3; }
  boolean kickoff() { return false; }
  boolean duaAdhan() { return false; }
  @PREFS@
}
class GuestsMask { static boolean on(Context c) { return false; } }
class GuestsRule { static String strip(String u) { return u; } }
class CleanMask { static int state(Context c) { return 0; } static String fragment(int s) { return ""; } }
class AsleepVeil { static void changed() { } }
class NowPlayingBridge { static void clearCard() { } static boolean kidsOn(Context c) { return false; } }
class SaverSnapshot { static final long FIRST_MS = 1; }
class ScreenView {
  interface Gone { void gone(WebView w); }
  static int built;
  static WebView create(Context c, Gone g, boolean start) { built++; return new WebView(new Prefs(c).screenUrl(c, start)); }
  static void release(WebView w) { }
}
class SaverStart {
  interface Host { Context context(); void setContent(android.view.View v); void noPage(Throwable why); WebView createPage(); boolean alive(); void drawn(); }
  static Host host;
  static void begin(Host h, String url, String homePhoto, Runnable shown) { host = h; }
}
class Net { void begins(String u) { } void contentSet() { } void noPage(Throwable t) { } }
class Queue { final ArrayDeque<Runnable> q = new ArrayDeque<>(); void post(Runnable r) { q.add(r); } void postDelayed(Runnable r, long ms) { } void removeCallbacks(Runnable r) { } }
class Window { void setBackgroundDrawable(Object o) { } }
class Screen extends Context {
  boolean attached = true, alive = true; WebView web; String shownUrl; int snapTries; final Runnable snapTick = null; final Net net = new Net(); final Queue snapHandler = new Queue(); boolean waited; final Runnable settled = () -> { }; final StartGate gate = new StartGate();
  Window getWindow() { return new Window(); } void setContentView(android.view.View v) { } void gone(WebView w) { } boolean isFinishing() { return false; } boolean passed; String homePhoto() { return ""; } void drawn() { }
}
""",
    "sa/urtv/screensaver/Host.java": """package sa.urtv.screensaver;
import android.content.Context; import android.view.View; import android.webkit.WebView;
class @HOST@ extends Screen {
@BODY@
  void changed() { if (gate.changedWhileStarting()) return; @AGAIN@; }
  void page() { if (SaverStart.host != null && SaverStart.host.alive()) { SaverStart.Host h = SaverStart.host; SaverStart.host = null; h.createPage(); } while (!snapHandler.q.isEmpty()) { snapHandler.q.poll().run(); if (SaverStart.host != null) page(); } }
  static @HOST@ fresh(boolean note, int notes) { Prefs.page = "tv.html#city=riyadh"; Prefs.chosen = false; Prefs.note = note; Prefs.notes = notes; ScreenView.built = 0; SaverStart.host = null; return new @HOST@(); }
  static void say(String what, @HOST@ s) { System.out.println(what + "=" + ScreenView.built + " " + s.web.url.equals(new Prefs(s).screenUrl(s, false)) + " " + s.web.url); }
  public static void main(String[] a) {
    @HOST@ s = fresh(false, 0); s.start(); Prefs.page += "&fix=1"; s.changed(); s.page(); say("during", s);
    s = fresh(false, 0); s.start(); Prefs.page += "&fix=1"; s.page(); s.changed(); s.page(); say("unheard", s);
    s = fresh(false, 0); s.start(); s.page(); Prefs.page += "&fix=1"; s.changed(); s.page(); say("after", s);
    s = fresh(false, 0); s.start(); s.changed(); s.page(); s.changed(); s.page(); say("nothing", s);
    s = fresh(true, 2); s.start(); s.page(); s.changed(); s.page(); say("note", s);
    s = fresh(true, 2); s.start(); s.changed(); s.page(); say("notestart", s);
    s = fresh(true, 0); s.start(); s.page(); Prefs.chosen = true; s.changed(); s.page(); say("chosen", s);
  }
}
""",
}
if not shutil.which("javac"):
    print("SKIP no javac: the run")
else:
    for name, heads in HOSTS.items():
        src = (APP / f"{name}.java").read_text(encoding="utf-8")
        body = "".join(method(src, h).replace("private void", "void", 1) for h in heads)
        dream = name == "ScreenDream"
        body += "  void start() { show(%s); }\n" % ("true" if dream else "")
        with tempfile.TemporaryDirectory() as tmp:
            for n, s in FAKE.items():
                p = Path(tmp) / n
                p.parent.mkdir(parents=True, exist_ok=True)
                s = s.replace("@PREFS@", method(prefs, "String screenUrl(Context c, boolean start) {") + method(prefs, "boolean stillPage(")).replace("@BODY@", body)
                p.write_text(s.replace("@AGAIN@", "rebuildIfChanged(this)" if dream else "rebuild()").replace("@HOST@", name), encoding="utf-8")
            srcs = [str(p) for p in Path(tmp).rglob("*.java")] + [str(APP / "StartGate.java"), str(APP / "PagePush.java")]
            r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + srcs, capture_output=True, text=True)
            if r.returncode:
                check(f"{name}: the run compiles", False, r.stderr[-800:])
                continue
            r = subprocess.run(["java", "-cp", tmp, f"sa.urtv.screensaver.{name}"], capture_output=True, text=True)
        got = dict(ln.split("=", 1) for ln in r.stdout.splitlines())
        who = "the screensaver" if dream else "the preview"
        built = {k: v.split()[:2] for k, v in got.items()}
        check(f"{who}: a change that came in during the start is in the page already: one page, with the new address", built.get("during") == ["1", "true"], str(got) + r.stderr[-300:])
        check(f"{who}: a change nobody told of during the start: the next settings change that does not reach the page leaves it as it is", built.get("unheard") == ["1", "true"], str(got))
        check(f"{who}: a change that reaches the page after it is there still builds it again; one that does not, never", built.get("after") == ["2", "true"] and built.get("nothing") == ["1", "true"], str(got))
        check(f"{who}: the first-run city note, counted at this start, is not a change", (got.get("note", "").split() or [""])[0] == "1" and (got.get("notestart", "").split() or [""])[0] == "1"
              and got["note"].endswith("&citynote=1"), str(got))
        check(f"{who}: a city chosen while the note shows takes the note away", got.get("chosen", "").startswith("2 ") and "citynote" not in got["chosen"], str(got))

print("\nall passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
