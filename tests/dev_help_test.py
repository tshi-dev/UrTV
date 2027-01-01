#!/usr/bin/env python3
"""User report «ماهو راضي يفعل تصحيح USB»: Developer options open from the build number, whose place differs per brand. The setup's box (under
«قبل البدء») and the rescue app's box list the path for TCL, Xiaomi, Sony and Skyworth, one line each, the same lines in both, each with its English.
Run: python3 tests/dev_help_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

def read(p): return (ROOT / p).read_text(encoding="utf-8")
act = read("android/launcher/src/main/java/sa/urtv/home/setup/SetupActivity.java")
res = read("android/rescue/src/main/java/sa/urtv/home/setup/RescueActivity.java")
def lines(src): return re.findall(r'(?:S\.n\()?"([^"]*)"\)?,\n', src.split("static final String[] DEV_HELP = {")[1].split("};")[0])
setup, rescue = lines(act), lines(res)
check("the setup has the lines", len(setup) == 6, setup)
for brand in ("TCL:", "شاومي:", "سوني:", "سكاي ورث:"):
    check("a line for " + brand, any(l.startswith(brand) and "حول" in l for l in setup))
check("each brand line names both places (System and Device Preferences)", all("النظام ← حول" in l and "تفضيلات الجهاز ← حول ← Build" in l for l in setup[1:5]))
check("the rescue app's box has the very same lines", setup == rescue)
check("no pills or dots as separators", not any("·" in l or "•" in l for l in setup))
start = act.split("private void buildStart(SetupRunner r) {")[1].split("\n    }\n")[0]
panel = act.split("private View usbPanel() {")[1].split("\n    }\n")[0]
check("beside the start's words, before «ابدأ»: the way of THIS TV alone, and every way behind one button (R-673)", start.index("side.addView(usbPanel()") < start.index('button(S.t("ابدأ"))')
      and "DevWay.maker(android.os.Build.MANUFACTURER, android.os.Build.BRAND)" in panel and "DevWay.steps(maker, android.os.Build.VERSION.SDK_INT, googleTv())" in panel
      and panel.index('quiet(S.t("ما لقيتها؟ كل الطرق"))') < panel.index("قبل البدء") < panel.index("longer.addView(text(devHelp(), 14"))
check("USB debugging on already: only «جاهزين» instead; the page is made again when the person comes back from the TV's settings", panel.index("if (usbShown) {") < panel.index('S.t("جاهزين")') < panel.index("return p;") < panel.index("DevWay.maker(")
      and 'if (mode.equals("start") && (usbOn() != usbShown || devOn() != devShown)) {' in act and 'mode = "";' in act.split("devOn() != devShown)) {")[1][:120] and "Settings.Global.ADB_ENABLED, 0) == 1" in act)
check("the rescue app: the same way of this TV, every way behind its button", "DevWay.maker(Build.MANUFACTURER, Build.BRAND)" in res and "DevWay.steps(maker, Build.VERSION.SDK_INT, googleTv())" in res and "all.setVisibility(View.GONE);" in res and "'DevWay.java'" in read("android/rescue/build.gradle"))
go = act.split("private void go(final boolean undoIt) {")[1].split("\n    }\n")[0]
opn = act.split("private void openUsb() {")[1].split("\n    }\n")[0]
gate = read("android/launcher/src/main/java/sa/urtv/home/SetupGate.java")
check("R-1938: «ابدأ» with USB debugging off starts nothing the first time: a line says what is missing and the focus goes to the button that opens it; «تراجع» and the wait for the Wi-Fi are never held",
      'if (!undoIt && !mode.equals("wifi") && !usbOn() && !usbAsked) {' in go and go.index("!agreed") < go.index("!usbAsked") < go.index("SetupGate.guard(") and "opener.requestFocus();" in go and "return;" in go.split("!usbAsked")[1])
check("R-1938: the button opens the very page: «حول», and «خيارات المطوّر» once they are open; else the TV's settings; behind the family PIN whenever one is set (kids mode too)",
      opn.index("devOn() ? android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS : android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS") < opn.index("SetupGate.guard(") < opn.index("startActivity(") and "android.provider.Settings.ACTION_SETTINGS}" in opn
      and "if (Parental.pin(a).isSet()) Parental.confirm(" in gate and opn.count("opening = false;") == 2)
way = read("android/launcher/src/main/java/sa/urtv/home/setup/DevWay.java")
check("each word of the ways is in the table (S.n)", all('S.n("' + w + '")' in act for w in set(re.findall(r'"([^"]*[\u0600-\u06ff][^"]*)"', way))))
check("each line is marked (S.n) and shown through S.tv", "append(S.tv(line))" in act and all('S.n("' + l + '")' in act for l in setup))
check("the rescue box shows it after its debugging line", res.index("يحتاج تصحيح USB مفعّلاً") < res.index('String.join("\\n", DEV_HELP)'))
en = read("i18n/en/setup.tsv")
check("each line has its English", all(any(x.startswith(l + "\t") for x in en.splitlines()) for l in setup))
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as t:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", t, str(ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/DevWay.java"), str(ROOT / "tests/DevWayRun.java")], check=True)
        out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8", "-cp", t, "sa.urtv.home.setup.DevWayRun"], capture_output=True, text=True, encoding="utf-8", timeout=60).stdout
    got = dict(l.split("=", 1) for l in out.splitlines())
    check("the maker is read from the manufacturer, else the brand; one we do not know has the general way", got["makers"] == "[TCL][شاومي][شاومي][سوني][سكاي ورث][سكاي ورث][TCL][][][][]", got["makers"])
    check("the new menu: TCL and Sony since Android 11, every Google TV and Android 12; the old one for the others", got["steps"] == "new old new old new old old new new" and got["three"] == "33", got["steps"])
else: print("SKIP DevWay on a JVM: no javac")
sys.exit(1 if failed else 0)
