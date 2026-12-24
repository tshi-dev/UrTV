#!/usr/bin/env python3
"""Second review pass, F121 and F122: «كنبة»'s side cards are a second WebView page. (F121) A trim of the home's memory lets it go with the home's card. (F122) «الوضع البسيط»
is bare: no side cards while the mask is on, and they come back when it goes."""
import shutil, subprocess, sys, tempfile
from pathlib import Path
s = (Path(__file__).resolve().parents[1] / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
failed = 0
def check(n, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + n); failed += not ok
trim = s.split("public void onTrimMemory(int level) {")[1].split("\n    }\n")[0]
check("F121: a trim of the memory drops the side cards beside the home's card (when the home is behind another app)", "homeCard.destroy();" in trim and "if (sideCards != null) sideCards.drop();" in trim
      and trim.index("homeCard.destroy();") < trim.index("sideCards.drop();"))
rs = s.split("private void refreshSideCards() {")[1].split("\n    }\n")[0]
check("F122: with the clean home on, refreshSideCards draws nothing and drops what is there", rs.lstrip().startswith("if (cleanShown || guestsUp() || eidUp()) { if (sideCards != null) sideCards.drop(); return; }"))
ac = s.split("private void applyClean() {")[1].split("\n    }\n")[0]
check("F122: applyClean asks for the side cards again (so they go with the mask; off is a home built again)", "refreshSideCards();" in ac and ac.index("homeCard.hide(true);") < ac.index("refreshSideCards();"))
# 4.4: the look turns «كنبة» (or the clean home comes) while the column's settings are read: the home's own refreshSideCards, its answer coming late
RUN = """public final class SideLate {
    interface Strip { int at(); }
    static final class SideCards { boolean shown; int asked; SideCards(Object... a) { } int ask() { return ++asked; } void answered(int n) { } String read() { return "u"; } void drop() { shown = false; } void show(String u) { shown = true; } }
    static final class HomeCard { String glassed(String u) { return u; } void fit() { } int stripTop() { return 0; } }
    static final class Loader { Runnable r; boolean isShutdown() { return false; } void execute(Runnable x) { r = x; } }
    SideCards sideCards; HomeCard homeCard = new HomeCard(); Loader tvLoader = new Loader(); Object couch; Object stage() { return couch; } boolean cleanShown, guests, resumed = true; boolean guestsUp() { return guests; } boolean eid; boolean eidUp() { return eid; } boolean iftar; boolean iftarUp() { return iftar; }
    boolean isFinishing() { return false; } boolean isDestroyed() { return false; } void runOnUiThread(Runnable r) { r.run(); }
    @METHOD@
    public static void main(String[] a) {
        for (int k = 0; k < 5; k++) {
            SideLate h = new SideLate();
            h.refreshSideCards();
            if (k == 1) h.couch = "couch";
            if (k == 2) h.cleanShown = true;
            if (k == 3) h.guests = true;   // 4.5 «وضع الضيوف»: their screen is over the home
            if (k == 4) h.eid = true;   // 4.5 «العيد»: its greeting is over the home
            if (k == 4) h.iftar = true;   // 4.5 «رمضان في البيت»: the countdown is
            h.tvLoader.r.run();
            System.out.print(h.sideCards.shown + " ");
        }
    }
}"""
if shutil.which("javac"):
    import re
    body = "private void refreshSideCards() {" + rs + "\n    }\n"
    body = re.sub(r"new SideCards\(this, .*\);", "new SideCards();", body)   # the column's places on the screen: not this test's matter
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "SideLate.java").write_text(RUN.replace("@METHOD@", body), encoding="utf-8")
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/SideLate.java"], capture_output=True, text=True)
        out = subprocess.run(["java", "-cp", tmp, "SideLate"], capture_output=True, text=True).stdout.split() if r.returncode == 0 else r.stderr[-400:]
    print("" if r.returncode == 0 else out)
    check("the column's late answer: shown on the home that asked, never over «كنبة», «tvOS» (either has a stage) or the clean home, the guests' screen or the Eid's greeting or the iftar's screen that came meanwhile", out == ["true", "false", "false", "false", "false"])
else:
    print("SKIP the late answer: no javac here")
sys.exit(1 if failed else 0)
