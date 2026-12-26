#!/usr/bin/env python3
"""4.4 «مركز التحكم» as one page: which block stands where, an older version's arrangement read into it (nothing hidden comes back, nothing is lost), the lines that
close up, and the arrows' arithmetic (tests/ControlShapeRun.java, no Android).

    python3 tests/control_shape_test.py
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "ControlShape.java"), str(ROOT / "tests/ControlShapeRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ControlShapeRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every shape rule ran", "ALL PASS" in out, out[-200:])
cc = (HOME / "ControlCenter.java").read_text(encoding="utf-8")
tsv = (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8")
check("the page is laid by ControlShape, the first page and the second one: the places, the lines and the arrows",
      cc.count("ControlShape.lines(keys.size())") == 1 and "ControlShape.large(big.size(), WIDTH, high, GAP)" in cc and "ControlShape.across(even(round.size()), WIDTH, GAP)" in cc and "ControlShape.to(c.at, at, dir)" in cc
      and cc.count("private void grid(") == 1 and "nextFocus" not in cc.split("private void wire()")[0].split("private void showMain(")[1])
cell = cc.split("private final class Cell extends FrameLayout {")[1].split("private static final class Pitch")[0]
check("R-1072: every kind of block has a large form and a round one (any of them can stand in any place), and the three with a picture keep it in the tall and the middle place",
      'living = kind == LARGE && h >= 240 && (item.key.equals("games") || item.key.equals("matches") || item.key.equals("saver"));' in cell
      and all(f"private void {m}()" in cell for m in ("buildLarge", "buildLiving", "buildRound")) and "group(String key) { return more ? ControlShape.rest(order(), hidden(), here()) : keys(true); }" in cc)
shades = {n: int(v, 16) for n, v in __import__("re").findall(r"\b(LIT|LIT_INK|PLATE|PLATE_SUB|INK|PLUM|PITCH|NIGHT) = 0xFF([0-9A-F]{6})", cc)}
def lum(c):
    f = lambda x: x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4
    return sum(k * f((c >> s & 255) / 255) for k, s in ((0.2126, 16), (0.7152, 8), (0.0722, 0)))
def contrast(a, b):
    x, y = lum(shades[a]), lum(shades[b])
    return (max(x, y) + 0.05) / (min(x, y) + 0.05)
pairs = {("LIT", "LIT_INK"): 4.5, ("PLATE", "LIT"): 1.7, ("PLATE", "LIT_INK"): 7, ("PLATE", "PLATE_SUB"): 4.5, ("INK", "PLUM"): 7, ("INK", "PITCH"): 7, ("INK", "NIGHT"): 7}
check("R-1072: the inks read on the grounds: the icon on the lit gold 4.5 or more, the words on the plum, the pitch and the white plate; the gold and the focus are never near each other",
      all(contrast(*k) >= v for k, v in pairs.items()), {k: round(contrast(*k), 2) for k in pairs})
check("R-1072: lit is what is on now (connected, an output known, a Bluetooth device, the timer running, the adhan playing), the focus is the focus' own colour over it, in every look",
      "net.on = netOn;" in cc and "netOn = wired || wifi;" in cc and "sound.setOn(ControlText.known(types));" in cc and "bluetooth.setOn(device != null);" in cc and ".on = timed();" in cc and "adhan.setOn(true);" in cc and "adhan.setOn(false);" in cc
      and "round && on ? LIT" in cell and "int target = f ? FOCUSED : rest;" in cell and "if (!l.light && (RING != 0 || GlassStyle.contrast(FOCUSED, LIT) < 1.7)) { FOCUSED = PLATE;" in cc)
gs = (HOME / "GlassStyle.java").read_text(encoding="utf-8")
looks = __import__("re").findall(r"Look (\w+) = new Look\((true|false),(.*?)\);", gs, __import__("re").S)
near = []
for name, light, body in looks:
    v = __import__("re").findall(r"0x([0-9A-F]{8})", body)
    focus = int(v[8][2:], 16)
    shades["F"] = focus
    ring = len(v) > 12   # a look with a ring round a dark focus has the page's white one
    if light == "true" and not ring and contrast("F", "LIT") < 1.7: near.append(name)
check("R-1072: no light look's focus is near the lit gold either", len(looks) >= 10 and not near, near)
check("R-1072: the matches have the focus when the page opens fresh; the pictures (the crests, the screensaver's photo) go with the page",
      'c.kind == Cell.LARGE && c.item.key.equals("matches") || first == null && c.kind != Cell.HEAD' in cc and "game = null;   // the crests and the photo go with the page\n            saverPhoto = null;" in cc.split("setOnDismissListener")[1])
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
sp = main.split("private void saverPhoto(int w")[1].split("// ---- end «مركز التحكم»")[0]
check("R-1072: the screensaver's photo is one already on this TV, read small off the main thread, with nothing asked of the network or of the screensaver's process, and none of ours for whoever shows their own",
      "new Thread(" in sp and "decode(all.get(" in sp and "download" not in sp and "getContentResolver" not in sp and "http" not in sp and 'startsWith("own:") ? shownPhoto()' in sp and "Bitmap.Config.RGB_565" in main.split("private static Bitmap decode(Source source, int w)")[1][:700])
check("R-1072: on a weak TV nothing grows and the games' colours change at once", "if (kind == LARGE && !Ram.low(act)) {" in cell and "if (!animate || art != null && Ram.low(act)) { lit(to); return; }" in cell)
check("4.3.1's «شكل اللوحة» (wide or tall) has no meaning on one page: no button for it any more and no words, the stored key is left as it was",
      '"شكل اللوحة"' not in cc and "شكل اللوحة\t" not in tsv and "isWide" not in cc and '"layout"' not in cc)
check("4.4 a large font: the letters grow with the TV's and stay inside their block", "* fs" in cc and "Math.min(1.35f, act.getResources().getConfiguration().fontScale)" in cc)
sys.exit(1 if failed else 0)
