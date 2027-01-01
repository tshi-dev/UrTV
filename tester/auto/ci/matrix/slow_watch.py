"""For the fake TVs' own build only: a thread in each app that looks at the main thread four times a second and, when one piece of work holds it longer than 0.7 s, writes the stack
of that moment to the log (tag UrTVSlow, at most 400 a process). Never on a tree that is released."""
import re

CODE = '''package %s;

/** the fake TVs' own build only (tester/auto/ci/matrix/slow_watch.py) */
final class SlowWatch {
    private static volatile long beat;
    static void start() {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        beat = android.os.SystemClock.uptimeMillis();
        Thread t = new Thread(() -> {
            boolean asked = false;
            int said = 0;
            while (said < 400) {
                if (!asked || beat > 0) { asked = true; beat = 0; final long at = android.os.SystemClock.uptimeMillis(); h.postAtFrontOfQueue(() -> beat = at); lastAsk = at; }
                android.os.SystemClock.sleep(250);
                long held = android.os.SystemClock.uptimeMillis() - lastAsk;
                if (beat == 0 && held > 700) {
                    StringBuilder b = new StringBuilder("held " + held + " ms");
                    int n = 0;
                    for (StackTraceElement e : android.os.Looper.getMainLooper().getThread().getStackTrace()) { if (n++ > 45) break; b.append(" < ").append(e.getClassName().replace("android.", "a.").replace("sa.urtv.", "")).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()); }
                    android.util.Log.w("UrTVSlow", b.toString());
                    said++;
                }
            }
        }, "slow-watch");
        t.setDaemon(true);
        t.start();
    }
    private static volatile long lastAsk;
}
'''
for app, pkg, path in (("SaverApp", "sa.urtv.screensaver", "android/app/src/main/java/sa/urtv/screensaver/"), ("HomeApp", "sa.urtv.home", "android/launcher/src/main/java/sa/urtv/home/")):
    s = open(path + app + ".java", encoding="utf-8").read()
    s, n = re.subn(r"(void onCreate\(\) \{\s*super\.onCreate\(\);)", r"\1 SlowWatch.start();", s, count=1)
    assert n == 1, app
    open(path + app + ".java", "w", encoding="utf-8").write(s)
    open(path + "SlowWatch.java", "w", encoding="utf-8").write(CODE % pkg)
print("the watch of the main thread is in this build")
