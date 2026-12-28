#!/usr/bin/env python3
"""4.4 «إحصائية الاستخدام» (docs/COUNTS.md): the sums' rules run on a plain JVM (CountRule), and what the code around them must keep: sums only, one place that sends,
the switch asked everywhere, once a day, the games' ids and the ads' names. SKIP of the first part without javac.   Run: python3 tests/counts_test.py"""
import json, re, shutil, subprocess, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A, H = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def code(p): return re.sub(r'("(?:\\.|[^"\\\n])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", p.read_text(encoding="utf-8"), flags=re.S)

RUN = """package sa.urtv.screensaver;
import java.util.*;
public class CountRun {
  static void p(String k, Object v) { System.out.println(k + "=" + v); }
  public static void main(String[] a) {
    Map<String, Integer> b = new TreeMap<>();
    p("empty", CountRule.body(b));
    CountRule.put(b, "play.domino", 1); CountRule.put(b, "play.domino", 1); CountRule.put(b, "people.domino", 0); CountRule.put(b, "ad.takka.open", 3);
    p("body", CountRule.body(b));
    p("again", CountRule.read(CountRule.write(b)).equals(b));
    CountRule.put(b, "x\\"}", 5); CountRule.put(b, "Name", 5); CountRule.put(b, null, 5); CountRule.put(b, "play.quiz", -4);
    p("strange", b.size());
    p("broken", CountRule.read("nonsense\\nplay.quiz x\\nplay.maths 2\\n 5\\n").toString() + CountRule.read(null).size());
    CountRule.put(b, "play.domino", Integer.MAX_VALUE); p("most", b.get("play.domino"));
    Map<String, Integer> many = new TreeMap<>(); for (int i = 0; i < 500; i++) CountRule.put(many, "play.g" + i, 1000);
    p("many", many.size() <= 60 && CountRule.body(many).length() < 4096);
    Map<String, Integer> now = new TreeMap<>(), sent = new TreeMap<>(); now.put("a", 5); now.put("b", 2); sent.put("a", 3); sent.put("b", 2); sent.put("c", 1);
    CountRule.take(now, sent); p("take", now);
    p("grown", CountRule.grown(7, 4) + "," + CountRule.grown(4, 4) + "," + CountRule.grown(2, 9));
    long d = 20810, noon = d * 86400000L + 43200000L, h = 3600000L;
    p("day", CountRule.day(d * 86400000L - 1, 0) + "," + CountRule.day(d * 86400000L - 1, 3 * 3600000));
    p("due", CountRule.due(d, d, noon, 0) + "," + CountRule.due(d, d - 1, noon, 0) + "," + CountRule.due(d, d - 1, noon, noon - 5 * h) + "," + CountRule.due(d, d - 1, noon, noon - 6 * h) + "," + CountRule.due(d, d - 1, noon, noon + 999 * h) + "," + CountRule.due(3, d, 3 * 86400000L, 0));
  }
}"""
WANT = {"empty": '{"v":1,"c":{}}', "body": '{"v":1,"c":{"ad.takka.open":3,"play.domino":2}}', "again": "true", "strange": "2", "broken": "{play.maths=2}0", "most": "1000", "many": "true",
        "take": "{a=2}", "grown": "3,0,2", "day": "20809,20810", "due": "false,true,false,true,true,false"}
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as t:
        f = Path(t) / "CountRun.java"; f.write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, str(f), str(A / "CountRule.java")], capture_output=True, text=True)
        check("CountRule compiles with nothing of Android", c.returncode == 0, c.stderr[-600:])
        out = dict(l.split("=", 1) for l in subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.CountRun"], capture_output=True, text=True).stdout.splitlines()) if not c.returncode else {}
        for k, v in WANT.items(): check(f"the sums: {k}", out.get(k) == v, f"{out.get(k)} instead of {v}")
        if out: check("the body is JSON", json.loads(out["body"])["c"] == {"ad.takka.open": 3, "play.domino": 2})
else: print("SKIP CountRule on a JVM: no javac")

counts, rule = code(A / "Counts.java"), code(A / "CountRule.java")
both = counts + rule
check("nothing that names a TV or a person can get in", not re.search(r"ANDROID_ID|Settings\.Secure|Build\.|UUID|getSerial|AdvertisingId|GamePrefs|\bnames?\(\)|cityTz|VERSION|Random|setRequestProperty\(\"(?!Content-Type|User-Agent)", both), re.findall(r"ANDROID_ID|Build\.|UUID|VERSION|Random", both))
check("the request names no model of the TV", '"User-Agent", "urtv/2 (Android TV)"' in counts)
check("one address, one place that sends", re.findall(r'"(https?://[^"]+)"', both) == ["https://c.urtv.tv"] and counts.count("openConnection()") == 1 and 'HOST + "/c"' in counts)
check("the switch: nothing is added, sent or led through us with it off", all(x in counts for x in ("if (!sp.getBoolean(ON, true)) return;", "if (!on(app)) return;", 'return on(c) ? HOST + "/a/" + ad : site;')) and "edit().clear().putBoolean(ON, on)" in counts[counts.index("static void setOn"):][:300])
check("off: the home app's two sums go too, and it adds nothing while it is off", '"counts_off"' in counts and "else homeOff(app, mine);" in counts and "synchronized (HOME) { if (still(mine)) try {" in counts and "READ_NOW_PLAYING" in code(H / "tilawah/NowPlayingProvider.java").split('"counts_off"')[1][:200] and "Ads.forget(getContext());" in code(H / "tilawah/NowPlayingProvider.java")
      and 'if (link(app, "").isEmpty()) sums(app).edit().clear().apply();' in code(H / "Ads.java"))
check("only our own screensaver, with our key, says where a code leads", "if (!saverIsOurs(c)) return site;" in code(H / "Ads.java") and "SIGNATURE_MATCH" in code(H / "Ads.java") and '"sa.urtv.screensaver".equals(p.packageName)' in code(H / "Ads.java"))
check("nothing is sent with the display off", "if (!on(app) || !Updater.displayOn(app)) return;" in counts)
check("a clock that is not set yet is no first day", "if (!sp.contains(DAY) && CountRule.real(today()))" in counts)
for f, may, n in ((A / "TakkaActivity.java", "if (!a.takka) { finish(); return; }", "Counts.add("), (H / "ZadhmActivity.java", "if (!may) { finish(); return; }", "Ads.count(")):
    s = code(f); check(f"{f.stem}: an opening counts once, after the page is allowed", s.count(n) == 1 and s.index(may) < s.index("if (!counted) { counted = true; " + n) and "counted = b != null;" in s)
callers = {p.stem for p in A.rglob("*.java") if "Counts.sendIfDue(" in code(p)}
check("sent from the screensaver's start and the games page only, no job and no alarm", callers == {"ScreenView", "QuizGamesActivity"}, callers)
check("on a thread of its own", 'new Thread(' in counts and '"counts")' in counts and "send(app)" in counts)
sett = code(A / "SettingsActivity.java"); hub = code(A / "SettingsHub.java")
check("its row in the settings", 'row("إحصائية الاستخدام", Counts.on(this) ?' in sett and "Counts.setOn(SettingsActivity.this, !Counts.on(SettingsActivity.this))" in sett and hub.count('"إحصائية الاستخدام"') == 3)

names = {n for p in A.rglob("*.java") for n in re.findall(r'Counts\.add\(\w+, "([a-z.]+)"', code(p))} | set(re.findall(r'add\(app, "([a-z.]+)"', counts))
check("the ads' names", names == {"ad.takka.shown", "ad.takka.open", "ad.zadhm.shown", "ad.zadhm.open"}, names)
plays = sorted(p.stem for p in A.rglob("*.java") if "Counts.played(" in code(p))
check("a game is counted in one place, for every game", plays == ["GameActivity"], plays)
game = code(A / "GameActivity.java")
check("once a round: when it begins, not at each drawing", "if (on != counted) { counted = on; if (on && !again) Counts.played(this, countId()," in game)
check("changing between the phones and the remote is the same round, whether it goes on or starts again, also when the other way is another screen: not counted twice; the setup page ends that",
      "if (on) again = false;" in game and "restart(way); return;" in game and "if (!switching) again = false;" in game and 'putExtra("again", switching())' in code(A / "CharadesActivity.java") and "toRemote(switching() || carried != null)" in code(A / "ForeheadActivity.java") and 'putExtra("again", again)' in code(A / "ForeheadActivity.java") and 'getBooleanExtra("again", false) ? this::startAgain' in code(A / "CharadesActivity.java"))
for n in ("SETUP", "LOBBY", "END"): check(f"«على جبيني»: the pause between two players is the same game ({n})", f"screen != Screen.{n}" in re.search(r"boolean inPlay\(\) \{(.*?)\}", code(A / "ForeheadActivity.java")).group(1) and "boolean gameOn() { return inPlay(); }" in game and "gameOn" not in code(A / "ForeheadActivity.java"))
check("«الأسرع»: counted by the same rule, with its own room's phones", "int countPhones() { return room == null ? 0 : room.players().size(); }" in code(A / "QuizActivity.java") and "Counts.played(" not in code(A / "QuizActivity.java"))
check("the remote ways are counted under their game", "return lastId();" in game and 'behind ? "forehead" : id()' in code(A / "CharadesActivity.java"))
check("the switch during a send: nothing goes out, nothing new is taken away", "mine = ++turn;" in counts and "con.connect();\n            if (!still(mine)) return -1;" in counts and "if (mine != turn) return;" in counts)
check("the home app is read by one thread at a time, and an answer from before the switch is dropped", "synchronized (HOME) { zadhmNow(app, sp); }" in counts and counts.count("zadhmNow(") == 2 and "if (mine != turn || !on(app)) return;" in counts)
ids = [i for i in re.findall(r'new Game\("([^"]+)"', code(A / "GameRegistry.java")) if i != "packs"]
check("every game's id is a name the bag takes", ids and all(re.fullmatch(r"[a-z][a-z0-9.-]{0,32}", i) for i in ids), ids)

prov, ads = code(H / "tilawah/NowPlayingProvider.java"), code(H / "Ads.java")
check("the home app's two sums, read with the ads' answer", '"zadhm_shown", "zadhm_open"' in prov and '"zadhm_shown"' in counts and '"zadhm_open"' in counts and "http" not in ads)
check("the home app counts the banner and the page", "Ads.count(getContext(), Ads.SHOWN)" in code(H / "ZadhmBanner.java") and "Ads.count(app, Ads.OPEN)" in code(H / "ZadhmActivity.java"))
conf = code(A / "ConfigProvider.java"); part = conf[conf.index('"counts_on"'):][:420]
check("only our home app may ask for the link", "READ_CONFIG" in part and "SecurityException" in part)

doc = (ROOT / "docs/COUNTS.md").read_text(encoding="utf-8")
check("the docs say it", "إحصائية الاستخدام" in doc and "c.urtv.tv" in doc and "| c.urtv.tv |" in (ROOT / "docs/NETWORK.md").read_text(encoding="utf-8") and "COUNTS.md" in (ROOT / "docs/ADS.md").read_text(encoding="utf-8") and "COUNTS.md" in (ROOT / "docs/README.md").read_text(encoding="utf-8"))
print("All good." if not failed else f"{failed} failed")
raise SystemExit(1 if failed else 0)
