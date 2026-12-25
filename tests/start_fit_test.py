#!/usr/bin/env python3
"""4.4 (the emulator matrix, the TV's font at 1.3): the first screen («ابدأ بـ») is one page with no scrolling and its last lines fell off the screen.
StartFit: a page that fits is not touched; a taller one gives up the growth of its words, then picture height, and ends on the screen. R-980: the pictures are whole.
    python3 tests/start_fit_test.py   (needs javac)"""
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
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


RUN = r'''package sa.urtv.screensaver;
public final class StartFitRun {
    static final int PIC = StartFit.whole(960, 960 * 0.045f, 4, 16);
    public static void main(String[] a) {
        System.out.println("whole " + PIC + " " + StartFit.whole(960, 960 * 0.045f, 3, 16));
        // a page: what does not change, two lines of pictures, and words that grow with the font
        for (int h : new int[] {720, 1080, 2160}) for (float font : new float[] {0.85f, 1f, 1.15f, 1.3f}) for (int words : new int[] {150, 210, 230}) {
            final float d = h / 540f;
            final float[] last = {0, 0, 0};
            StartFit.Page p = (pic, w) -> { last[0] = pic; last[1] = w; return Math.round(last[2] = (40 + 2 * pic + words * font * w) * d); };
            int plain = p.height(PIC, 1f);
            float[] f = StartFit.fit(h, font, PIC, p);
            System.out.println(h + " " + font + " " + words + " " + plain + " " + f[0] + " " + f[1] + " " + last[0] + " " + last[1] + " " + last[2]);
        }
    }
}
'''
if not shutil.which("javac"):
    print("SKIP StartFit: no javac here")
else:
    with tempfile.TemporaryDirectory() as d:
        (Path(d) / "StartFitRun.java").write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(APP / "StartFit.java"), d + "/StartFitRun.java"], capture_output=True, text=True)
        check("StartFit compiles as plain Java", c.returncode == 0, c.stderr[-500:])
        out = subprocess.run(["java", "-cp", d, "sa.urtv.screensaver.StartFitRun"], capture_output=True, text=True).stdout.splitlines()
        PIC, three = map(int, out[0].split()[1:])
        rows = [list(map(float, l.split())) for l in out[1:]]
    check("R-980: a picture as wide as its tile is 16:9 high, of four and of three", PIC == int((960 * .91 / 4 - 16) * 9 / 16) and three == int((960 * .91 / 3 - 16) * 9 / 16), (PIC, three))
    check("the run", len(rows) == 36, len(rows))
    check("a page that fits stays as it is drawn", all(r[4:6] == [PIC, 1] for r in rows if r[3] <= r[0]) and any(r[3] <= r[0] for r in rows), "")
    big = [r for r in rows if r[3] > r[0]]
    check(f"a taller one ends on the screen ({len(big)} cases)", big and all(r[8] <= r[0] for r in big), [r for r in big if r[8] > r[0]][:3])
    check("the size it answers is the one that was laid out last", all(r[4:6] == r[6:8] for r in rows), "")
    check("words are never smaller than at the normal font, and the pictures only get smaller after they are at it", all(r[1] * r[5] >= min(1, r[1]) - .001 and (r[4] == PIC or r[1] * r[5] <= 1.001) for r in rows), "")

s = (APP / "StartActivity.java").read_text(encoding="utf-8")
draw = s[s.index("private void draw()"):].split("\n    }\n")[0]
fit = s[s.index("private void fitPage("):].split("\n    }\n")[0]
check("the page is fitted after its last line is in it, measured with every tile's words under the grid", 0 < draw.find("page.addView(hint)") < draw.find("fitPage(keys)") and "for (String k : keys)" in fit and "say(k);" in fit, "")
check("…with the TV's own font size and screen height", "StartFit.fit(dm.heightPixels, getResources().getConfiguration().fontScale" in fit, "")
tile = s[s.index("private View tile("):].split("\n    }\n")[0]
check("R-980: the pictures are never cut: as wide as the tile at their own shape, else smaller and whole", "pic == whole ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER" in fit and "setScaleType" not in tile, "")
check("R-980: the focused start is the look's whole solid block with its own ink, as on every page", "setColor(has ? look.focus : look.panel);" in tile and "name.setTextColor(has ? look.onFocus : look.text);" in tile and "line.setTextColor(has ? look.onFocusSub : look.sub);" in tile, "")
g = (APP / "GlassSource.java").read_text(encoding="utf-8")
check("R-980: no photo of the home's yet (or an older home): Riyadh from this app, never a bare colour; made on the thread, and the home's own takes its place", "PhotoGround.small(c, PhotoGround.DUSK)" in g.split("private static void refresh(", 1)[1].split("\n    }\n", 1)[0]
      and "had = cached == null ? -1 : cachedStamp;" in g and "if (stamp != 0) { bounded = hasBounds;" in g, "")
sys.exit(1 if failed else 0)
