#!/usr/bin/env python3
"""R-1895: what the TV gives a phone's own app, with no new door and no word on the network: on the page of the allowed phones the TV's name and home address, Android's developer
options and how a phone's permission is taken back there: only shown, not for guests or children. (How far the setup is, R-1896: tests/setup_runner_test.py.)
Run: python3 tests/phone_tv_side_test.py"""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def code(p): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", Path(p).read_text(encoding="utf-8"), flags=re.S))
def method(s, head): return s[s.index(head):].split("\n    }\n")[0]


page = code(H / "PhoneActivity.java")
part = method(page, "private void thisTv()") + method(page, "private void openDeveloper()") + method(page, "private String tvName()")
check("it stands on the page of the allowed phones, while control is off; not on the pages for the photos, the backup, the guests or the khatma",
      "if (!portfolio && !backup && !show && !guests && !khatma) thisTv();" in page and page.count("thisTv()") == 2
      and page.index("if (!control.isOn()) {", page.index("LinearLayout under")) < page.index("khatma) thisTv();") < page.index("focus = renderOn();"))
fit = method(page, "private void fitScreen()") + method(page, "private void smaller(")
check("a card like the one on top (the same glass, corners and edges), the button where «تشغيل» stands, nothing loose on the page",
      'question(R.drawable.ic_tv, S.t("هذا التلفزيون"))' in part and "two[1].addView(button(" in part and "col.addView(" not in part)
check("both cards on one screen at every «مكان جلوسك»: room first, then the lines; the titles and the address keep their size",
      "fitScreen();" in part and "if (!control.isOn()) fitScreen();" in page and fit.index("setPadding(") < fit.index("else smaller(col)") and "getTextSize() < dp(26)" in fit)
check("not with guests in the house and not in children's time, before anything is read", re.match(r"private void thisTv\(\) \{\s+if \(Guests\.on\(this\) \|\| Videos\.children\(this\)\) return;", part) is not None)
check("only shown: nothing is kept, logged, sent or turned on", not re.search(r"SharedPreferences|\.edit\(|put(String|Int|Boolean)\(|Log\.|HomeLog|CrashLog|Net\.|Socket|NsdManager|turnOn|sendBroadcast|setPrimaryClip", part + code(H / "PhoneNames.java")))
others = [f.name for f in H.rglob("*.java") if f.name not in ("PhoneActivity.java", "PhoneNames.java") and re.search(r'PhoneNames\.|"device_name"', code(f))]
check("nobody else reads the name or writes the address: in no report, log or backup", not others, others)
check("the address comes on a thread, and with no network one line says so and its place is gone", "new Thread(() -> {" in part and part.index("new Thread(") < part.index("PhoneHost.address(this)") and 'home == null ? S.t("%s مو متصل بشبكة البيت، فما له عنوان.")' in part.replace(', name(tvName()))', ')') and "at.setVisibility(home == null ? View.GONE : View.VISIBLE)" in part)
check("the developer options open behind the lock of the TV's settings, else the TV's settings", "Parental.guard(this," in part and "ParentalPolicy.PILL_TV_SETTINGS" in part
      and part.index("Parental.guard(") < part.index("ACTION_APPLICATION_DEVELOPMENT_SETTINGS") < part.index("startActivity(all)")
      and "PILL_TV_SETTINGS, app == null ? null : app.getPackageName())" in part and "resolveActivity(getPackageManager())" in part and part.index("if (asking) return;") < part.index("asking = true;") < part.index("Parental.guard("))
check("R-1921: guests or children's time on an open page: the TV's name and address go; a late address touches no page drawn since",
      page.index("if (aboutTv && !asking && (Guests.on(this) || Videos.children(this))) { render(); return; }", page.index("private void update()")) < page.index("if (managing) {", page.index("private void update()"))
      and "if (isDestroyed() || mine != drawn) return;" in part and re.search(r"removeAllViews\(\);\s+drawn\+\+;\s+aboutTv = false;", page) is not None)
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
check("no new door and no word on the network", "_urtv._tcp" not in manifest + page and "NsdManager" not in page and "tv/phone" not in manifest)

with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "PhoneNames.java"), str(ROOT / "tests/PhoneNamesRun.java")], check=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.PhoneNamesRun"], capture_output=True, encoding="utf-8", timeout=60).stdout.splitlines()
check("the name the person gave, else the model, on one short line; the address in Latin digits", out == ["تلفزيون الصالة", "65C 845|Android TV|a b c", "40 true true", "192." + "168.0.255"], out)
print("\nall passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
