#!/usr/bin/env python3
"""4.4 «شكل الساعة: عقارب» (a7medghazy's idea) on «كنبة»: the dial's words, angles and gold bead (HandsPlan) for every minute of the day, the same measures as
the screensaver's page, and where the setting is read.

    python3 tests/hands_test.py      (HandsPlan runs on a JVM: needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: p.read_text(encoding="utf-8")
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


RUN = r"""
package sa.urtv.home;
public class HandsRun {
    static int bad = 0;
    static void check(String n, boolean ok, String d) { System.out.println((ok ? "PASS " : "FAIL ") + n + (ok ? "" : "  -> " + d)); if (!ok) bad++; }
    public static void main(String[] a) {
        int wrong = 0, beads = 0; String last = ""; int same = 0;
        for (int next : new int[] {-1, 312, 714, 1033, 1439}) for (int m = 0; m < 1440; m++) {
            String w = HandsPlan.words(m / 60, m % 60, next, m % 2 == 0);
            int[] r = HandsPlan.read(w);
            float h = HandsPlan.hourAt(r[0], r[1]);
            boolean shows = next >= 0 && next != m && (next - m + 1440) % 1440 < 720;
            if (!HandsPlan.is(w) || r[0] != m / 60 || r[1] != m % 60 || (r[3] == 1) != (m % 2 == 0) || Math.abs(h - m % 720 / 2f) > 1e-4 || HandsPlan.minuteAt(r[1]) != m % 60 * 6 || r[2] != (shows ? next % 720 : -1)) wrong++;
            if (shows) { beads++; if (Math.abs(HandsPlan.beadAt(r[2]) - HandsPlan.hourAt(next / 60, next % 60)) > 1e-4) wrong++; }
            if (w.equals(last)) same++;
            last = w;
        }
        check("every minute of the day, with five next prayers: the words read back, both angles, the bead where the hour hand will be; no two minutes alike", wrong == 0 && beads > 2000 && same == 0, wrong + " " + beads + " " + same);
        check("the digits' words are never taken for the hands'", !HandsPlan.is("١٠:٠٩") && !HandsPlan.is("10:09") && !HandsPlan.is("") && !HandsPlan.is(null) && !HandsPlan.is("-"), "");
        long d = 86_400_000L, h = 3_600_000L; long[] five = {5 * h, 12 * h, 15 * h, 17 * h, 19 * h};
        check("the next adhan: the coming one, after Isha tomorrow's Fajr, at the adhan itself the one after it", HandsPlan.next(6 * h, five, 0) == 12 * h && HandsPlan.next(20 * h, five, 0) == d + 5 * h && HandsPlan.next(12 * h, five, 0) == 15 * h, "");
        check("times of yesterday, or of days ago (just after midnight, a clock that jumped): still the coming one", HandsPlan.next(d + 6 * h, five, 0) == d + 12 * h && HandsPlan.next(4 * d + 20 * h, five, 0) == 5 * d + 5 * h, "");
        check("a prayer that is not shown on the screen is passed over; none shown: none", HandsPlan.next(6 * h, five, 2) == 15 * h && HandsPlan.next(6 * h, five, 31) == -1, "");
        StringBuilder s = new StringBuilder(); for (int i = 1; i <= 12; i++) s.append(HandsPlan.numeral(i, false)).append(' ').append(HandsPlan.numeral(i, true)).append(' ');
        check("the numerals in both digits", s.toString().equals("١ 1 ٢ 2 ٣ 3 ٤ 4 ٥ 5 ٦ 6 ٧ 7 ٨ 8 ٩ 9 ١٠ 10 ١١ 11 ١٢ 12 "), s.toString());
        check("the dial is under the date and over the cards, about as tall as «كنبة»'s digits", HandsPlan.TOP >= CouchPlan.DATE_TOP + CouchPlan.DATE + 4 && HandsPlan.TOP + HandsPlan.SIZE < CouchPlan.DIM_END - 200 && HandsPlan.SIZE > CouchPlan.DIGIT, "");
        System.exit(bad == 0 ? 0 : 1);
    }
}
"""
if not shutil.which("javac"):
    check("javac is here", False, "install a JDK")
else:
    with tempfile.TemporaryDirectory() as tmp:
        d = Path(tmp)
        (d / "HandsRun.java").write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", str(d / "o"), str(d / "HandsRun.java"), str(HOME / "HandsPlan.java"), str(HOME / "CouchPlan.java"), str(HOME / "DigitsText.java"), str(HOME / "NightPics.java")],
                           capture_output=True, text=True)
        if c.returncode:
            check("it compiles with no Android in it", False, c.stderr)
        else:
            r = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8", "-cp", str(d / "o"), "sa.urtv.home.HandsRun"], capture_output=True, text=True, encoding="utf-8")
            print(r.stdout, end="")
            failed += r.returncode != 0

plan, tpl = read(HOME / "HandsPlan.java"), read(ROOT / "src/template.html")
num = lambda n: float(re.search(rf"\b{n} = ([\d.]+)f?\b", plan).group(1))
g = tpl[tpl.index("function handsInit()"):tpl.index("function handsMinute(p)")]
css = lambda c, k: float(re.search(rf"\.aface \.{c}\{{[^}}]*{k}:([\d.]+)", tpl).group(1))
check("the page's dial and the home's are one: the rim, the ticks, the numerals, the hands, the pin and the bead",
      f'r="{num("RIM"):g}"' in g and f'line(i * 6, {num("TICK"):g}, {num("TICK_END"):g}' in g and f'line(i * 6, {num("TICK_HOUR"):g}, {num("TICK_END"):g}' in g
      and f"at(i * 30, la ? {num('LATIN'):g} : {num('NUM'):g})" in g and f"(la ? {num('LATIN_DROP'):g} : {num('NUM_DROP'):g})" in g and f".aface .la{{font-size:{num('LATIN_SIZE'):g}px}}" in tpl and f"500 {num('NUM_SIZE'):g}px" in tpl and f'class="hh" x1="100" y1="100" x2="100" y2="{100 - num("HOUR"):g}"' in g
      and f'class="mh" x1="100" y1="100" x2="100" y2="{100 - num("MINUTE"):g}"' in g and css("hh", "stroke-width") == num("HOUR_W") and css("mh", "stroke-width") == num("MINUTE_W")
      and f'stroke-width="{num("HOUR_W") + 2 * num("EDGE"):g}"' in g and f'stroke-width="{num("MINUTE_W") + 2 * num("EDGE"):g}"' in g and f'class="pin" cx="100" cy="100" r="{num("PIN"):g}"' in g
      and f'r="{num("BEAD"):g}"' in g and f'r="{num("HALO"):g}"' in g)
clock, stage, main, bar, mini = (read(HOME / f) for f in ("CouchClock.java", "CouchStage.java", "MainActivity.java", "AdhanBar.java", "HomeMini.java"))
hands = clock[clock.index("private static Art hands("):clock.index("private static void hand(")]
check("«كنبة» draws it as its digits are: one finished picture a minute, off the UI thread, no scenery cut out of it and no blur", "if (HandsPlan.is(time)) return hands(" in clock and "cut" not in hands and "BlurMaskFilter" not in hands and "invalidate" not in hands)
check("the home, its small pictures and the simple mode take the clock from one place; a screen reader still hears the time", "couch.stage.setTime(couchFace = AdhanBar.clock(this, cfg, clockNow));" in main and "couch.tick(clock.getText(), couchFace, day," in main
      and "String time = AdhanBar.clock(c, cfg, now);" in mini and 'date.setContentDescription(time + "، " + day + after);' in read(HOME / "CouchHome.java"))
check("digits unless the settings say hands", "if (!snap.hands()) return ClockText.face(h, mi, snap.clock24(), Digits.latin());" in bar and 'fragment.contains("&clockface=hands")' in read(HOME / "ConfigSnapshot.java"))
prefs, act, hub, rec, sh = read(APP / "Prefs.java"), read(APP / "SettingsActivity.java"), read(APP / "SettingsHub.java"), read(APP / "SaverReceiver.java"), read(ROOT / "optimize/saver.sh")
check("off by default, and the link says it only when chosen", 'sp.getString("clockFace", "digits")' in prefs and '("hands".equals(clockFace()) ? "&clockface=hands" : "")' in prefs)
check("one row, in the look's group with the seconds, for both screens; found by «عقارب»", act.count('row("شكل الساعة"') == 1 and '{"شكل الساعة", LOOK}' in hub and '{"شكل الساعة", "both"}' in hub and '{"عقارب", "شكل الساعة"}' in hub)
check("#98: with the hands chosen in a look that keeps its digits, the row says where the home shows them", 'prefs.clockFace()) + handsWhere(), R.drawable.ic_clock' in act
      and '"hands".equals(prefs.clockFace()) && !"couch".equals(prefs.homeLayout()) ? "، وعلى الرئيسية في شكل كنبة" : ""' in act)
check("the computer's command: checked twice, shown by show", "clockface) case" in sh and "digits|hands) set1 clockface" in sh and "isChoice(Prefs.CLOCK_FACES, clockFace)" in rec and '"\\nclockface: " + p.clockFace()' in rec)
check("in the backup", "clockFace" in read(HOME / "BackupRule.java"))
sys.exit(1 if failed else 0)
