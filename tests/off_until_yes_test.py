#!/usr/bin/env python3
"""4.4, the owner's rule: a new thing is off until the person says yes, and a choice already made is kept. The kick-off alert (R-932), the rows of the
apps under the favourites in our first look (R-933) and the Friday adhan of a silent Dhuhr (R-934). The getters and setters are taken out of the two
apps' own code and run on a JVM over a small store, so a default that turns by itself fails here. Needs javac.   python3 tests/off_until_yes_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: p.read_text(encoding="utf-8")
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def take(src, *heads):
    """each method whose line starts with one of heads, whole (one line, or to its closing brace)"""
    out = []
    for h in heads:
        i = src.index("    " + h)
        line = src[i:src.index("\n", i)]
        out.append(line if line.count("{") == line.count("}") else src[i:src.index("\n    }\n", i) + 6])
    return "\n".join(out)


prefs, snap, til, rcv = read(APP / "Prefs.java"), read(HOME / "ConfigSnapshot.java"), read(HOME / "tilawah/Prefs.java"), read(HOME / "KickoffReceiver.java")
settings, hub = read(APP / "SettingsActivity.java"), read(APP / "SettingsHub.java")

if not shutil.which("javac"):
    print("SKIP the defaults on a JVM: no javac here")
else:
    column = rcv[rcv.index('String[] v = cur.getString(i).split('):rcv.index("            }\n        } catch (RuntimeException ignored) { }\n        return s;")]
    java = """
import java.util.*;
public class Yes {
  interface SharedPreferences { interface Editor { Editor putBoolean(String k, boolean v); void apply(); } }
  static class Sp implements SharedPreferences.Editor { Map<String, Object> m = new HashMap<>();
    boolean getBoolean(String k, boolean d) { return m.containsKey(k) ? (Boolean) m.get(k) : d; }
    Sp edit() { return this; } public Sp putBoolean(String k, boolean v) { m.put(k, v); return this; } public void apply() { } }
  static class Saver { Sp sp = new Sp(); String layout = "classic"; String homeLayout() { return layout; } static final String TVOS_LAYOUT = "tvos";
""" + take(prefs, "boolean kickoff()", "void setKickoff(", "boolean kickoffWhistle()", "void setKickoffWhistle(", "boolean kickoffGoal()", "void setKickoffGoal(", "boolean kickoffEnd()",
           "void setKickoffEnd(", "boolean kickoffOver()", "void setKickoffOver(", "private SharedPreferences.Editor withKickoff(", "String kickoffColumn()", "boolean homeRows()", "static boolean rowsByLook(",
           "String rowsPart()", "void setHomeRows(") + """
  }
  static class RoomPlan { static final String KEY = "couch", OLD = "tvos"; }
  static class Home { String fragment, homeLayout = "classic"; Home(String f, String l) { fragment = f; homeLayout = l; }
""" + take(snap, "boolean rowsOn()", "static boolean rowsByLook(") + """
  }
  static class Adhan { Sp sp = new Sp();
""" + take(til, "boolean fridayDhuhr()", "void setFridayDhuhr(") + """
  }
  static boolean[] home(String column) { boolean[] s = """ + re.search(r"boolean\[\] s = (\{[a-z, ]+\});", rcv).group(1) + """;
    if (column != null) { """ + column.replace("cur.getString(i)", "column") + """ }
    return s; }
  static void p(String k, Object v) { System.out.println(k + " = " + v); }
  public static void main(String[] a) {
    Saver s = new Saver(); p("fresh", s.kickoff() + " " + s.kickoffColumn());
    s.setKickoff(true); p("yes", s.kickoff() + " " + s.kickoffColumn());
    s.setKickoff(false); s.setKickoffGoal(true); p("goal", s.kickoff() + " " + s.kickoffGoal());
    s.setKickoffGoal(false); p("goal_off", s.kickoff());
    s = new Saver(); s.setKickoffWhistle(false); p("silent_alone", s.kickoff());
    s = new Saver(); s.sp.m.put("kickoffOver", true); p("tester", s.kickoff());
    s.setKickoff(false); p("tester_no", s.kickoff());
    p("home_none", home(null)[0]); p("home_off", home("0|whistle|0")[0]); p("home_on", home("1|whistle|0")[0] + " " + home("1|whistle|0")[1] + " " + home("1|none|1")[1] + " " + home("1|none|1")[2]);
    StringBuilder b = new StringBuilder(), part = new StringBuilder(); boolean agree = true;
    for (String l : new String[] {"classic", "football", "couch"}) for (int c = -1; c < 2; c++) {
      Saver r = new Saver(); r.layout = l; if (c >= 0) r.setHomeRows(c == 1);
      agree &= new Home("city=x" + r.rowsPart() + "&z=1", l).rowsOn() == r.homeRows() && new Home("city=x" + r.rowsPart(), l).rowsOn() == r.homeRows();
      if (c < 0) { b.append(r.homeRows() ? 1 : 0); part.append(r.rowsPart()); } else agree &= r.homeRows() == (c == 1);
    }
    p("rows", b); p("rows_part", "[" + part + "]"); p("agree", agree);
    p("rows_silent_home", new Home(null, "classic").rowsOn() + " " + new Home("city=x", "classic").rowsOn() + " " + new Home(null, "couch").rowsOn() + " " + new Home("city=x", "tvos").rowsOn());
    Adhan f = new Adhan(); p("friday", f.fridayDhuhr()); f.setFridayDhuhr(true); p("friday_yes", f.fridayDhuhr());
  }
}
"""
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "Yes.java").write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/Yes.java"], check=True)
        out = subprocess.run(["java", "-cp", tmp, "Yes"], check=True, capture_output=True, text=True).stdout
    v = dict(l.split(" = ", 1) for l in out.splitlines())
    check("R-932: the kick-off alert is off until a yes, and the yes brings the whistle", v["fresh"] == "false 0|whistle|0" and v["yes"] == "true 1|whistle|0", (v["fresh"], v["yes"]))
    check("R-932: a yes to a goal, the final whistle or over another app is a yes to the alert (also one given in a test build); «بدون صوت» alone turns nothing on, a no stays a no",
          v["goal"] == "true true" and v["goal_off"] == "true" and v["tester"] == "true" and v["tester_no"] == "false" and v["silent_alone"] == "false", v)
    check("R-932: the home plays nothing when the screensaver app does not say yes (missing, older, off)", v["home_none"] == "false" and v["home_off"] == "false" and v["home_on"] == "true true false true", v)
    check("R-933: ▼ past the favourites is as in 4.3 in our first look and the football home; the rows are on in «رَحب»", v["rows"] == "001", v["rows"])
    check("R-933: the home reads what the screensaver app means in every look, chosen or not; the page's address says nothing until a choice", v["agree"] == "true" and v["rows_part"] == "[]", v)
    check("R-933: a home with no answer, or an older screensaver app, shows no rows in the first look; one that still says «tvos» (R-1561) has them on", v["rows_silent_home"] == "false false true true", v["rows_silent_home"])
    check("R-934: a silent Dhuhr stays silent on Fridays until a yes", v["friday"] == "false" and v["friday_yes"] == "true", v)

body = settings[settings.index('row("الفرق المتابعة ('):]
check("R-932: where the clubs are chosen the alert's row is the next one, in the code and in the settings' order", re.findall(r'\brow\("([^"]+)', body)[1] == "تنبيه بداية المباراة"
      and '"الفرق المتابعة", "تنبيه بداية المباراة", "صوت التنبيه", "عند الهدف", "صافرة النهاية", "فوق تطبيق آخر", "جرّب التنبيه", "حد الفرق"' in hub)
check("R-932: while the alert is off its own rows say off", all(f"ko && prefs.{g}() ?" in settings for g in ("kickoffWhistle", "kickoffGoal", "kickoffEnd", "kickoffOver")))
for f in ("docs/SETTINGS.md", "docs/FEATURES.md", "CHANGELOG.md", "optimize/saver.sh", "optimize/music.sh"):
    t = read(ROOT / f)
    bad = [w for w in ("kickoff off` (`on`, the default", "homerows off` (`on`, the default", "(**on** by default; it matters only when Dhuhr", "يعمل من الأصل). صوتها", "heard on Fridays (default on)",
                       "the followed clubs (on = the default") if w in t]
    check(f"{f} says the true default", not bad, bad)
print("FAILED: %d" % failed if failed else "all passed")
sys.exit(1 if failed else 0)
