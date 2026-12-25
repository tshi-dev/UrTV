#!/usr/bin/env python3
"""A TV that used 4.3's «UrTV النظيف» and updates to 4.4 («الوضع البسيط») loses nothing: the real CleanMode, CleanKeep and SimpleNow of the home and the real CleanMask of the settings app run on a JVM
over 4.3's own preference files (tests/CleanUpdate43Run.java; Android's few classes are small stand-ins). Every tick, prayer and place, on, off and on again, and each tick both ways.
Run: python3 tests/clean_update_43_test.py   (the runs need javac)"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def src(n): return (HOME / n).read_text(encoding="utf-8")
def body(s, sig):
    i = s.index(sig); return s[i:s.index("\n    }\n", i) + 7]
main, act, now = src("MainActivity.java"), src("CleanActivity.java"), src("tilawah/NowPlaying.java")

# ---- what the home draws from it
line, card = body(main, "private void updatePrayerLine()"), body(main, "private void showPrayerCard(")
check("«سطر» in 4.3's look is 4.3's whole line under the date; the short word over the big clock is the new look's only",
      "under = cleanOwn && CleanKeep.LINE.equals(mode)" in line and "NowPlaying.nextPrayerLine(app)" in line and "if (couch == null) { updatePrayerLine(); return; }" in body(main, "private void updateSimpleLines(")
      and 'S.t("الصلاة القادمة: %s %s، %s", ' in body(now, "public static String nextPrayerLine(Context c)") and "PrayerTimes.remaining(" in body(now, "public static String nextPrayerLine(Context c)"))
check("the strip has 4.3's own darkness in 4.3's look; only the new look's is darker", "STRIP_43 = 0x66000000, STRIP = 0xB3000000;" in main and "bg.setColor(cleanOwn ? STRIP_43 : STRIP);" in card)
check("4.3's look is the person's own settings as they are: nothing of the new home is laid over them",
      "if (!CleanMode.on(this) || CleanKeep.masks(CleanMode.look(this), cfg.homeLayout)) return cfg;" in body(main, "private ConfigSnapshot simple(ConfigSnapshot cfg)"))
page = act.split("أشياء ثانية", 1)
check("the page: the ticks are behind the last row, «أشياء ثانية», with 4.3's words", len(page) == 2 and all(w in act for w in ("علامة الواي فاي", "التحية", "زر الإعدادات", "الشكل", "ساعة كبيرة", "شكل شاشتي")) and "CleanMode.setTicks(" in act and "CleanMode.setLook(" in act)
if not shutil.which("javac"):
    print("SKIP the runs: no javac"); sys.exit(1 if failed else 0)

STUBS = {
"android/content/SharedPreferences.java": """package android.content;
public interface SharedPreferences {
    interface OnSharedPreferenceChangeListener { void onSharedPreferenceChanged(SharedPreferences p, String k); }
    interface Editor { Editor putString(String k, String v); Editor putBoolean(String k, boolean v); Editor putInt(String k, int v); void apply(); }
    java.util.Map<String, ?> getAll(); String getString(String k, String d); boolean getBoolean(String k, boolean d); int getInt(String k, int d); Editor edit();
    void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l); void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l);
}""",
"android/content/Context.java": """package android.content;
public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public abstract SharedPreferences getSharedPreferences(String n, int m); public abstract ContentResolver getContentResolver(); public abstract void sendBroadcast(Intent i);
    public Context getApplicationContext() { return this; } public String getPackageName() { return "x"; }
}""",
"android/content/Intent.java": "package android.content; public class Intent { public Intent(String a) { } public Intent setPackage(String p) { return this; } }",
"android/content/ContentResolver.java": "package android.content; public interface ContentResolver { android.database.Cursor query(android.net.Uri u, String[] a, String b, String[] c, String d); default android.os.Bundle call(android.net.Uri u, String m, String a, android.os.Bundle b) { return null; } }",
"android/os/Bundle.java": "package android.os; public class Bundle { public void putInt(String k, int v) { } }",
"android/database/Cursor.java": "package android.database; public interface Cursor { boolean moveToFirst(); int getColumnIndex(String n); int getInt(int i); void close(); }",
"android/net/Uri.java": "package android.net; public class Uri { public static Uri parse(String s) { return new Uri(); } }",
"sa/urtv/screensaver/Prefs.java": 'package sa.urtv.screensaver; final class Prefs { static final String CHANGED = "changed"; }',
"sa/urtv/screensaver/Saver.java": """package sa.urtv.screensaver;
public final class Saver {   // the mask as this app has it once the home answered: its thread is waited for
    public static int state(android.content.Context c) throws Exception {
        java.lang.reflect.Field f = CleanMask.class.getDeclaredField("busy"); f.setAccessible(true);
        CleanMask.state(c);
        for (int i = 0; i < 5000 && f.getBoolean(null); i++) Thread.sleep(1);
        if (f.getBoolean(null)) throw new IllegalStateException("no answer");
        int s = CleanMask.state(c);
        for (int i = 0; i < 5000 && f.getBoolean(null); i++) Thread.sleep(1);
        return s;
    }
    public static String link(int s) { return CleanMask.fragment(s); }
}""",
}
with tempfile.TemporaryDirectory() as tmp:
    files = []
    for n, t in STUBS.items():
        p = Path(tmp) / "src" / n; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(t, encoding="utf-8"); files.append(str(p))
    files += [str(HOME / n) for n in ("CleanMode.java", "LightStart.java", "CleanKeep.java", "PrayerCardBox.java", "SimpleNow.java")] + [str(APP / "CleanMask.java"), str(ROOT / "tests/CleanUpdate43Run.java")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp + "/out", *files], capture_output=True, text=True)
    check("the apps' own classes compile here", r.returncode == 0, r.stderr[-900:])
    if r.returncode: sys.exit(1)
    r = subprocess.run(["java", "-cp", tmp + "/out", "sa.urtv.home.CleanUpdate43Run"], capture_output=True, text=True)
got = dict(l.split(" ", 2)[0:1] + [l.split(" ", 2)[1:]] for l in r.stdout.splitlines() if l)
def ran(key, n, name):
    g = got.get(key, ["0", r.stderr[-600:]])
    check(f"{name} ({n})", g == [str(n), "ok"], g)
ran("after", 144, "the first start after the update: on, in the person's own look, with 4.3's exact ticks, prayer and place; the settings app says the same")
ran("off", 144, "off: every choice of 4.3's is in the file as it was, no other file of the home is touched, and the screensaver's link has nothing of the mode")
ran("again", 144, "on again: the very home it was before")
ran("tick", 432, "each tick turned over and back: only that one changes, the others, the prayer and the place stay, and off keeps it")
ran("wasoff", 9, "4.3's clean mode was used and is off at the update: it stays off, and turning it on brings that home and those ticks")
ran("fresh", 6, "a TV that never used it: the big clock with no ticks, also after the first writes, off and on; and it can choose the other look and come back")
ran("later", 4, "«كنبة» and «tvOS», which 4.3 did not have, have the new home; the other looks 4.3's")
sys.exit(1 if failed else 0)
