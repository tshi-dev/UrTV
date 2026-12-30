#!/usr/bin/env python3
"""Small faults a second reading found on 30 Dec 2026, each with its rule run or its wiring read:
R-1703 a reminder that waits for the adhan comes a minute later; R-1704 a file that is not there is not asked for every minute; R-1706 one failed question about the
home ends nothing; R-1707 the prayer button's small line stays one line; R-1708 the app's name stands over a short bar, not at the screen's side.   python3 tests/last_faults_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


def text(p):
    return p.read_text(encoding="utf-8")


rec = text(H / "ReminderReceiver.java")
body = rec.split("private static long deliver(")[1].split("\n    }\n")[0]
check("R-1703: the alarm is set once, from what deliver() answers", "ReminderScheduler.schedule(c, deliver(c, now));" in rec and "ReminderScheduler" not in body and "return now + ADHAN_WAIT;" in body)
check("R-1703: and with nothing waiting it is the next reminder's", "long at = retryAt > 0 ? retryAt : ReminderPlan.next(" in text(H / "ReminderScheduler.java"))
for f in (H / "ContentFile.java", ROOT / "android/app/src/main/java/sa/urtv/screensaver/ContentFile.java"):
    s = text(f)
    run = s.split("new Thread(() -> {")[1]
    check("R-1704: %s: an answer that is not kept holds the next ask back, a kept one does not, no network never does" % f.parts[-5],
          "tooSoon(failed.get(name), android.os.SystemClock.elapsedRealtime()) || !fetching.add(name)" in s and run.index("how.get()") < run.index("failed.put(") < run.index("r.status != 200")
          and "if (tmp.renameTo(f)) failed.remove(name);" in run)
sched = text(H / "ReminderScheduler.java")
check("R-1703: a task added from the phone while a card waits for the adhan does not take its minute; only the delivery ends the wait",
      "public static synchronized void schedule(Context c) { set(c, waiting(waits(c).getLong(WAITS, 0), System.currentTimeMillis())); }" in sched and "waits(c).edit().putLong(WAITS, retryAt).apply();" in sched.split("static synchronized void schedule(Context c, long retryAt) {")[1].split("    }")[0])
adhan = text(H / "tilawah/AdhanReceiver.java")
check("R-1702: an adhan nobody heard or saw does not keep its corrected time silent", adhan.index("setLastDue(due, intent") < adhan.index("AdhanNotice.show(") < adhan.index("if (due > 0 && !play && !notice) prefs.setLastDue(due, -1, where);"))
hook = text(H / "setup/SetupHook.java")
check("R-1706: a give-back that stopped because Android did not answer leaves no notice, at the boot and at the home's start",
      "if (!ok && unanswered()) reapplyTried = 0;" in hook and "if (!ok && !unanswered() && crash &&" in hook and "UNANSWERED.set(who == sa.urtv.home.RoleBootRule.UNASKED);" in hook)
gives = [p.split("    } finally {")[0] for p in hook.split("boolean ok = s.engine.reapplyHomeRole(() -> !leftToThem(app));")[1:]]
check("R-1778: …and holds no later look back for ten minutes, at the boot and at the home's start alike", len(gives) == 2 and all("if (!ok && unanswered()) reapplyTried = 0;" in g for g in gives), [g[:200] for g in gives])
check("R-1706: no answer from Android is not «not known who»: the wish for Home stays, nothing is taken", "return sa.urtv.home.RoleBootRule.UNASKED;" in hook.split("private static int took(")[1].split("\n    }\n")[0].split("catch")[1]
      and hook.index("RoleBootRule.UNASKED) return true;") < hook.index("personTookHome(app);\n        if (who"))
check("R-1706: and the home's bar says nothing for it", "RoleBootRule.UNASKED) return UNKNOWN;" in text(H / "setup/HomeLost.java"))
check("R-1779: the control centre writes its two times so", "ControlText.twoTimes(host.clock(times[next]), host.clock(iq))" in text(H / "ControlCenter.java"))
if not shutil.which("javac"):
    print("SKIP the runs: no javac")
    sys.exit(1 if failed else 0)
bare = re.search(r"static String bareTime\(.*\n", text(H / "ControlText.java")).group(0) + "static String[] twoTimes(" + text(H / "ControlText.java").split("static String[] twoTimes(")[1].split("\n    }\n")[0] + "\n    }\n"
shift = re.search(r"static float nameShift\(.*\n", text(H / "FavBar.java")).group(0)
wait = re.search(r"static long waiting\(.*\n", sched).group(0)
soon = re.search(r"static final long AGAIN_MS.*\n", text(H / "ContentFile.java")).group(0) + re.search(r"static boolean tooSoon\(.*\n", text(H / "ContentFile.java")).group(0)
with tempfile.TemporaryDirectory() as tmp:
    Path(tmp, "R.java").write_text("public class R {\n" + bare + shift + wait + soon + """
  static void out(String n, boolean ok) { System.out.println((ok ? "ok" : "bad") + "\\t" + n); }
  public static void main(String[] a) {
    out("R-1707: a time without its letter, in both kinds of numbers", bareTime("١١:٥٦ ص").equals("١١:٥٦") && bareTime("12:16 PM").equals("12:16") && bareTime("12:16\\u00a0PM").equals("12:16"));
    out("R-1707: a 24-hour time as it is", bareTime("١٣:٠٥").equals("١٣:٠٥") && bareTime("13:05").equals("13:05"));
    String n = "\\u00a0";
    out("R-1779: the adhan before noon and its iqama after it: both keep their letter, on the line of their time", String.join("|", twoTimes("١١:٥٦ ص", "١٢:١٦ م")).equals("١١:٥٦" + n + "ص|١٢:١٦" + n + "م") && String.join("|", twoTimes("11:56 AM", "12:16 PM")).equals("11:56" + n + "AM|12:16" + n + "PM"));
    out("R-1779: on one side of noon, and on a 24-hour clock: bare, as they were", String.join("|", twoTimes("٣:٠٥ م", "٣:٢٥ م")).equals("٣:٠٥|٣:٢٥") && String.join("|", twoTimes("11:56", "12:16")).equals("11:56|12:16"));
    out("R-1708: a bar of two apps in the middle: the name goes to its right edge in Arabic, its left in English", nameShift(true, 620, 1300, 122, 1798, 900) == -498 && nameShift(false, 620, 1300, 122, 1798, 900) == 498);
    out("R-1708: a full bar: where it always was", nameShift(true, 122, 1798, 122, 1798, 900) == 0 && nameShift(false, 122, 1798, 122, 1798, 900) == 0);
    out("R-1708: a short bar on the far side and a long name: as far as there is room, never off the screen", nameShift(false, 1200, 1798, 122, 1798, 640) == 640 && nameShift(true, 122, 720, 122, 1798, 640) == -640 && nameShift(false, 1200, 1798, 122, 1798, -5) == 0);
    out("R-1703: the waiting card keeps its minute; one from long ago or far ahead does not", waiting(60_000L, 1000) == 60_000L && waiting(1000, 60_000L) == 1000 && waiting(1000, 3_600_000L) == 0 && waiting(9_000_000L, 1000) == 0 && waiting(0, 1000) == 0);
    out("R-1704: twenty minutes, then again; never asked yet: at once", tooSoon(1000L, 61_000) && !tooSoon(1000L, 1000 + 20 * 60_000L) && !tooSoon(null, 5));
  }
}
""", encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(Path(tmp, "R.java"))], capture_output=True, text=True)
    check("the rules compile on their own", r.returncode == 0, r.stderr[-800:])
    if r.returncode == 0:
        rows = [x.split("\t") for x in subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "R"], capture_output=True, encoding="utf-8", timeout=60).stdout.splitlines()]
        for ok, name in rows:
            check(name, ok == "ok")
        check("every rule ran", len(rows) == 9, rows)
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
