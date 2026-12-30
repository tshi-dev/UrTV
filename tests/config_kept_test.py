#!/usr/bin/env python3
"""R-936 (reports 643, 657, 878, 886): after the TV was switched on the favourites bar showed five apps though eight were chosen, until the settings
were opened: a home that starts while the screensaver app cannot answer drew the DEFAULTS (five in the bar, our first look, every button) with only
the kept city in them, over its own first picture made from the kept answer. The real ConfigSnapshot runs here on a JVM over small stand-ins for
Android (a store, a provider that answers or not). Needs javac.   python3 tests/config_kept_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


STUBS = {
    "android/net/Uri": "package android.net; public class Uri { public static Uri parse(String s) { return new Uri(); } }",
    "android/os/SystemClock": "package android.os; public class SystemClock { public static long now = 100000; public static long elapsedRealtime() { return now; } }",
    "android/database/Cursor": """package android.database; import java.util.*;
public class Cursor implements java.io.Closeable { final List<String> k = new ArrayList<>(), v = new ArrayList<>();
  public Cursor(String... kv) { for (int i = 0; i < kv.length; i += 2) { k.add(kv[i]); v.add(kv[i + 1]); } }
  public boolean moveToFirst() { return true; } public String getString(int i) { return v.get(i); } public int getColumnCount() { return k.size(); }
  public int getColumnIndex(String n) { return k.indexOf(n); } public void close() { } }""",
    "android/content/ContentResolver": """package android.content; public class ContentResolver { public static android.database.Cursor answer;
  public android.database.Cursor query(android.net.Uri u, String[] a, String b, String[] c, String d) { return answer; } }""",
    "android/content/SharedPreferences": """package android.content; public interface SharedPreferences { String getString(String k, String d); Editor edit();
  interface Editor { Editor putString(String k, String v); void apply(); } }""",
    "android/content/Context": """package android.content; import java.util.*;
public class Context { public static final int MODE_PRIVATE = 0; public static final Map<String, String> disk = new HashMap<>();
  public Context getApplicationContext() { return this; } public ContentResolver getContentResolver() { return new ContentResolver(); }
  public SharedPreferences getSharedPreferences(String n, int m) { return new SharedPreferences() {
    public String getString(String k, String d) { String v = disk.get(k); return v == null ? d : v; }
    public Editor edit() { return new Editor() { public Editor putString(String k, String v) { if (v == null) disk.remove(k); else disk.put(k, v); return this; } public void apply() { } }; } }; } }""",
    "sa/urtv/home/HomePage": "package sa.urtv.home; class HomePage { static boolean providerIsOurs(android.content.Context c) { return true; } }",
    "sa/urtv/home/PartsHome": "package sa.urtv.home; class PartsHome { static boolean offIn(String f, String part) { return false; } }",
    "sa/urtv/home/ZoneFix": "package sa.urtv.home; class ZoneFix { static void report(String s) { } static int offset(String z, long t) { return 0; } static java.util.TimeZone zone(String z) { return java.util.TimeZone.getTimeZone(z); } }",
    "sa/urtv/home/NightPics": "package sa.urtv.home; class NightPics { static final int INK = 0xFFFFFFFF, SOFT = 0xFFFFFFFF; }",
    "sa/urtv/home/Ram": "package sa.urtv.home; class Ram { static void lite(android.content.Context c, String v) { } }",
    "sa/urtv/home/LiteOfferStore": "package sa.urtv.home; class LiteOfferStore { static void answered(android.content.Context c) { } }",
    "sa/urtv/home/Guests": "package sa.urtv.home; class Guests { static boolean on(android.content.Context c) { return false; } static boolean known() { return false; } }",
    "sa/urtv/home/Digits": "package sa.urtv.home; class Digits { static void remember(android.content.Context c, ConfigSnapshot s) { } }",
    "sa/urtv/home/phone/UpdateChannel": "package sa.urtv.home.phone; public class UpdateChannel { public static void remember(String v) { } public static void settle(android.content.Context c) { } }",
    "sa/urtv/home/Run": """package sa.urtv.home;
import android.content.*;
public class Run {
  static String say(ConfigSnapshot s) { return s.favBar + " " + s.homeLayout + " " + s.homeClock + " " + s.pillsHidden + " " + s.appearance() + " " + s.tweaks + " " + s.greetingOn + " " + s.stale + " " + (s.placeFragment() == null) + " " + s.fragment; }
  public static void main(String[] a) {
    Context c = new Context();
    if (a[0].equals("answer")) ContentResolver.answer = new android.database.Cursor("fragment", "city=Jeddah&tz=x", "home_panel", "none", "greeting", "0", "fav_bar", "8", "home_layout", "couch", "home_clock", "glass", "pills_hidden", "markets", "appearance", "light", "look_tweaks", "accent=red");
    if (a.length > 1) for (String kv : a[1].split(";")) Context.disk.put(kv.split("~")[0], kv.split("~")[1]);
    System.out.println("read = " + say(ConfigSnapshot.read(c)));
    System.out.println("first = " + say(ConfigSnapshot.ui(c)));
    if (a[0].equals("answer")) {
      ContentResolver.answer = null; android.os.SystemClock.now += 60000;
      System.out.println("later = " + say(ConfigSnapshot.read(c)));
      StringBuilder b = new StringBuilder(); for (java.util.Map.Entry<String, String> e : Context.disk.entrySet()) if (!e.getValue().isEmpty()) b.append(b.length() > 0 ? ";" : "").append(e.getKey()).append("~").append(e.getValue());
      System.out.println("disk = " + b);
    }
  }
}""",
}
REAL = ["ConfigSnapshot", "GlassStyle", "Look", "LastGood", "FragmentKeep", "CouchPlan", "RoomPlan", "FavBar", "HomeCardChoice", "ClockZone", "Tr", "GuestsRule", "tilawah/PlaceTicket"]
if not shutil.which("javac"):
    print("SKIP the kept answer on a JVM: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        files = [str(HOME / (r + ".java")) for r in REAL] + [str(ROOT / "tests/i18n_home_stub/S.java")]
        for k, v in STUBS.items():
            p = Path(tmp) / "src" / (k + ".java")
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(v, encoding="utf-8")
            files.append(str(p))
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", tmp + "/out", *files], capture_output=True, text=True)
        check("the real class compiles beside the stand-ins", r.returncode == 0, r.stderr[-1500:])
        if r.returncode == 0:
            def run(*a):
                o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp + "/out", "sa.urtv.home.Run", *a], check=True, capture_output=True, text=True).stdout
                return dict(l.split(" = ", 1) for l in o.splitlines())
            on = run("answer")
            mine = "8 couch glass markets light accent=red false"
            check("an answer is taken whole and kept", on["read"] == mine + " false false city=Jeddah&tz=x", on["read"])
            check("no answer later in the same run: the last one stays, marked old", on["later"] == mine + " true true city=Jeddah&tz=x", on["later"])
            cold = run("silent", on["disk"])
            check("R-936: the home starts and the screensaver app does not answer: eight in the bar, the person's look and buttons, never the defaults; still no place for the adhan",
                  cold["read"] == mine + " true true city=Jeddah&tz=x", cold["read"])
            check("R-936: the read says what the first picture was drawn from, so nothing on the home changes", cold["read"] == cold["first"], cold)
            new = run("silent")
            check("a TV that never had an answer: the defaults, as before", new["read"].startswith("5 classic plain  dark  true"), new["read"])
src = (HOME / "ConfigSnapshot.java").read_text(encoding="utf-8")
check("R-936: no answer never wipes the glass's colours either", "if (fragment != null) GlassStyle.setTweaks(tweaks);" in src)
sys.exit(1 if failed else 0)
