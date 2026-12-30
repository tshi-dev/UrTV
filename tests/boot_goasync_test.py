#!/usr/bin/env python3
"""F133 (the 4.4 review, batch 1): the boot receiver calls goAsync() ONCE per broadcast (a second call returns null; finishing it threw a NullPointerException in a
thread: a crash at boot on a TV with a pending safety switch or a factory restore). One goAsync, shared by every task through AsyncCount (tests/AsyncCountRun.java,
plain Java).   python3 tests/boot_goasync_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SETUP / "AsyncCount.java"), str(ROOT / "tests/AsyncCountRun.java")], capture_output=True, text=True)
        check("AsyncCount compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.AsyncCountRun"], capture_output=True, text=True, encoding="utf-8").stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
else:
    print("FAIL no javac or java")
    failed += 1

# R-1467: the looks of the boot ran on the thread that draws, in the moment the home makes its first picture. The real receiver, over stand-ins (tests/BootOrderRun.java)
STAND = {
    "android/os/Looper": "package android.os; public class Looper { public static Looper getMainLooper() { return null; } }",
    "android/os/Handler": "package android.os; public class Handler { public static long after; public static Runnable what; public Handler(Looper l) { } public boolean postDelayed(Runnable r, long ms) { what = r; after = ms; return true; } }",
    "sa/urtv/home/setup/SetupRevertReceiver": "package sa.urtv.home.setup; public class SetupRevertReceiver { static final int HOLD_MS = " + re.search(r"HOLD_MS = ([\d_]+)", (SETUP / "SetupRevertReceiver.java").read_text(encoding="utf-8"))[1] + "; }",
    "android/content/Context": "package android.content; public class Context { public static final String ACTIVITY_SERVICE = \"activity\"; public Context getApplicationContext() { return this; } public String getPackageName() { return \"sa.urtv.home\"; } public Object getSystemService(String n) { return null; } public android.content.pm.PackageManager getPackageManager() { return new android.content.pm.PackageManager(); } }",
    "android/content/Intent": "package android.content; public class Intent { public static final String ACTION_MAIN = \"m\", CATEGORY_HOME = \"h\"; public Intent(String a) { } public Intent addCategory(String c) { return this; } }",
    "android/content/BroadcastReceiver": "package android.content; public abstract class BroadcastReceiver { public static Runnable ended; public static class PendingResult { public void finish() { ended.run(); } } public final PendingResult goAsync() { return new PendingResult(); } public abstract void onReceive(Context c, Intent i); }",
    "android/content/pm/PackageManager": "package android.content.pm; public class PackageManager { public static final int MATCH_DEFAULT_ONLY = 0; public ResolveInfo resolveActivity(android.content.Intent i, int f) { return null; } }",
    "android/content/pm/ResolveInfo": "package android.content.pm; public class ResolveInfo { public ActivityInfo activityInfo; }",
    "android/content/pm/ActivityInfo": "package android.content.pm; public class ActivityInfo { public String packageName; }",
    "android/os/Build": "package android.os; public class Build { public static class VERSION { public static int SDK_INT = 28; } }",
    "android/app/ActivityManager": "package android.app; public class ActivityManager { public java.util.List<ApplicationExitInfo> getHistoricalProcessExitReasons(String p, int a, int b) { return null; } }",
    "android/app/ApplicationExitInfo": "package android.app; public class ApplicationExitInfo { public static final int REASON_CRASH = 4, REASON_CRASH_NATIVE = 5, REASON_ANR = 6, REASON_INITIALIZATION_FAILURE = 7; public int getReason() { return 0; } public long getTimestamp() { return 0; } }",
    "sa/urtv/home/BootHome": "package sa.urtv.home; public class BootHome { public static final long DELAY_MS = 1; public static boolean on(android.content.Context c) { sa.urtv.home.setup.Say.it(\"bootHome\"); return false; } public static void bring(android.content.Context c, boolean a, boolean b) { } }",
    "sa/urtv/home/CrashLoopStore": "package sa.urtv.home; public class CrashLoopStore { public static boolean signed(android.app.ApplicationExitInfo e) { return false; } }",
    "sa/urtv/home/setup/Say": "package sa.urtv.home.setup; public class Say { public static void it(String s) { BootOrderRun.say(s); } }",
    "sa/urtv/home/setup/SetupHook": "package sa.urtv.home.setup; import android.content.Context; public class SetupHook { static final String HOME_GUARD = \"g\", STOCK_OFFER = \"o\"; static boolean oursIsDefault(Context c) { return false; } static void tellWatch(Context c) { Say.it(\"watch\"); } public static void roleAtBoot(Context c) { if (BootOrderRun.bad) throw new IllegalStateException(\"made up\"); Say.it(\"role\"); } public static void reapplyIfLost(Context c) { Say.it(\"reapply\"); } }",
    "sa/urtv/home/setup/SaverKeep": "package sa.urtv.home.setup; public class SaverKeep { public static void atBoot(android.content.Context c) { Say.it(\"saver\"); } }",
    "sa/urtv/home/setup/HomeState": "package sa.urtv.home.setup; public class HomeState { static boolean mayTake(android.content.Context c) { return true; } static long boot(android.content.Context c) { return 1; } }",
    "sa/urtv/home/setup/FileStore": "package sa.urtv.home.setup; public class FileStore { static boolean first = true; FileStore(android.content.Context c) { } String get(String n) { if (first) { first = false; try { BootOrderRun.GO.await(); } catch (InterruptedException e) { } Say.it(\"guard\"); } return null; } void put(String n, String t) throws java.io.IOException { } }",
    "sa/urtv/home/setup/SetupEngine": "package sa.urtv.home.setup; public class SetupEngine { static final String HOME_WANTED = \"w\", FACTORY = \"f\"; interface Out { void line(String t); } }",
    "sa/urtv/home/setup/SetupHost": "package sa.urtv.home.setup; public class SetupHost { SetupHost(android.content.Context c) { } }",
    "sa/urtv/home/setup/SetupRunner": "package sa.urtv.home.setup; public class SetupRunner { static boolean awaitingRestart(FileStore f) { return false; } static boolean cutByRestart(FileStore f) { return false; } static boolean resumeAtBoot(FileStore f) throws java.io.IOException { return true; } static SetupRunner get() { return new SetupRunner(); } boolean resume(SetupHost h) { Say.it(\"resume\"); return true; } }",
    "sa/urtv/home/setup/SetupRecovery": "package sa.urtv.home.setup; public class SetupRecovery { static boolean pending(android.content.Context c) { return true; } static void rearmFromDisk(android.content.Context c) { Say.it(\"rearm\"); } static void attempt(android.content.Context c, SetupEngine.Out o) { Say.it(\"attempt\"); } }",
}
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        files = [str(SETUP / f) for f in ("SetupBootReceiver.java", "AsyncCount.java", "BootGuard.java")] + [str(ROOT / "tests/BootOrderRun.java")]
        for name, text in STAND.items():
            f = Path(tmp) / "src" / (name + ".java")
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(text, encoding="utf-8")
            files.append(str(f))
        r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *files], capture_output=True, text=True)
        check("R-1467: the boot receiver compiles over the stand-ins", r.returncode == 0, r.stderr[-900:])
        seen = 0
        for arg in ([], ["bad"], ["bad", "long"]) if r.returncode == 0 else ():
            try:
                out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.BootOrderRun", *arg], capture_output=True, text=True, encoding="utf-8", timeout=40).stdout
            except subprocess.TimeoutExpired:
                out = "FAIL the first look holds the thread that draws: onReceive never came back"
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    seen += 1
                    print(line[:5] + "R-1467: " + line[5:])
                    failed += line.startswith("FAIL ")
        check("R-1467: every one of its checks ran", seen == 10, seen)

src = (SETUP / "SetupBootReceiver.java").read_text(encoding="utf-8")
code = "\n".join(l for l in src.splitlines() if not l.lstrip().startswith(("*", "//", "/*")))
check("the boot receiver calls goAsync() exactly once (in onReceive)", len(re.findall(r"\bgoAsync\(\)", code)) == 1 and code.index("goAsync()") < code.index("homeGuard(app);"))
work = (SETUP / "RescueBootReceiver.java").read_text(encoding="utf-8")
check("R-735: ... and the rescue's own, which holds the factory guard now, through the one place that holds a broadcast", "goAsync(" not in work and work.count("SetupRevertReceiver.work(this,") == 1
      and work.index("SetupRevertReceiver.work(this,") < work.index("factoryGuard(app);") and "factoryGuard" not in code)
check("every task takes a hold before its thread and lets go in finally; onReceive lets go once at its end",
      code.count("count.hold();") >= 2 and code.count("count.release();") >= 3 and "pending.finish()" in code and code.count("pending.finish()") == 1)
holds = re.findall(r"count\.hold\(\);\s*try \{\s*new Thread\(.*?\.start\(\);\s*\} catch \(RuntimeException \| OutOfMemoryError e\) \{\s*count\.release\(\);", code, re.S)
check("R-1475: a thread that can not be started keeps no hold: every start of the receiver lets go then", len(holds) == code.count("count.hold();") == code.count(".start();") == 2, len(holds))
sys.exit(1 if failed else 0)
