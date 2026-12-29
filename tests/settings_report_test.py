#!/usr/bin/env python3
"""«أرسل تقرير» of the settings (the home's ReportActivity): a few lines and a QR code to docs/share, as optimize/share.sh makes. Every line
passes share.py's own allowlist (ALLOWED_LINE, read from it), nothing personal is ever read (no city, name, address, network or serial), odd
values are cut to letters, digits, dots and dashes, the link is share.py's page with the report after the #, quoted the same way, and it fits
the QR encoder. Needs javac.   Run: python3 tests/settings_report_test.py"""
import importlib.util, re, shutil, subprocess, sys, tempfile, urllib.parse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

spec = importlib.util.spec_from_file_location("share", ROOT / "optimize/share.py")
share = importlib.util.module_from_spec(spec)
spec.loader.exec_module(share)
src = (HOME / "Report.java").read_text(encoding="utf-8")
act = (HOME / "ReportActivity.java").read_text(encoding="utf-8")
opening = act.split("private String topic")[0]
check("loading blocks QR even on topic changes until the worker finishes or times out",
      re.search(r'if \(loading\) \{\s*shown.setText.*?return;.*?Report.lines.*?QrCode.encodeLarge.*?refresh\[0\].run.*?setContentView.*?logRead.start', opening, re.S)
      and "private boolean loading = true;" in opening and "main.postDelayed(timeout, 1500)" in opening
      and "timeout = () -> finish(new ArrayList<>())" in opening)
check("only a live screen accepts one result on the main thread",
      "new Handler(Looper.getMainLooper())" in opening and "main.post(() -> finish(recent))" in opening
      and "if (callback == null) return;" in opening and "cancel();\n            ready.accept(recent);" in opening
      and re.search(r"if \(isFinishing\(\) \|\| isDestroyed\(\)\) return;\s*loading = false;.*?errors.addAll\(recent\);.*?refresh\[0\].run", opening, re.S))
check("the background log reader detaches on close and destroys logcat even on late start",
      "static final class LogRead" in opening and "onDestroy()" in opening and "logRead.cancel();" in opening
      and "callback = null;" in opening and "main.removeCallbacks(timeout)" in opening
      and re.search(r"new Thread.*?recent = recentErrors\(\).*?void cancel.*?destroyForcibly.*?new ProcessBuilder.*?if \(cancelled\) return out;.*?finally.*?destroyForcibly", opening, re.S))
check("its page is share.py's PAGE", f'PAGE = "{share.PAGE}"' in src)
code = re.sub(r"/\*.*?\*/|//[^\n]*", "", act + src, flags=re.S)   # the code, without its comments
check("nothing personal is read: no location, account, network, serial or the screensaver's settings",
      not re.search(r"Prefs|[Cc]ity|getAccounts|WifiManager|SERIAL|getSerial|ANDROID_ID|MacAddress|Settings\.Secure|ContentResolver|getContentResolver", code))
check("the screen shows the lines as they are, and the QR code is the large kind (version 40, level L)",
      'String.join("\\n", lines)' in act and "QrCode.encodeLarge(url)" in act and "Report.MAX_BYTES = 2953" not in src and "MAX_BYTES = 2953;" in src)
check("its words are in one place (Report), Arabic, for a translation later", all(k in src for k in ("TITLE = ", "HOW = ", "WHAT = ", "BACK = ")))
if not shutil.which("javac"):
    print("SKIP report: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(ROOT / "android/launcher/src/main/java/sa/urtv/home/Tr.java"), str(HOME / "Report.java"), str(ROOT / "tests/SettingsReportRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.SettingsReportRun"], check=True, capture_output=True).stdout.decode("utf-8").split("\n")
lines = out[:4]
url = next(l[4:] for l in out if l.startswith("url "))
check("the lines: what it is, the two apps' versions, Android, WebView", lines == ["UrTV problem report, settings", "Versions: home 4.0.12, screensaver 4.0.12",
      "Device: Android 11, API 30", "WebView: 120.0.6099.230"], lines)
check("every line passes share.py's allowlist (restrict keeps them all)", share.restrict("\n".join(lines) + "\n") == "\n".join(lines) + "\n")
check("the link is share.py's page with the lines after the #, quoted as share.py quotes",
      url == share.PAGE + "#" + urllib.parse.quote("\n".join(lines) + "\n") and len(url.encode()) <= 2953, url)
odd = next(l[4:] for l in out if l.startswith("odd "))
check("odd values are cut to letters, digits, dots and dashes (no new line, no field of another kind), «?» for none",
      odd == "Versions: home 4.0betarm-rf, screensaver ? | Device: Android 11TVme, API 30 | WebView: ?", odd)
check("R-982: the code takes the room it has in whole pixels, with no idle white round it (4 pixels a square on a 720 lines TV, 6 on 1080)", "sides 372 356 558 375 100" in out, [l for l in out if l.startswith("sides")])
check("a report too long for the QR code drops its last lines until it fits", "cut true" in out)
topic = next(l[6:] for l in out if l.startswith("topic ")).split("|")
check("a report says what it is about and the screen's state (look, light or dark, layout) and the exception class names of the home's own log: three more lines, each one share.py allows",
      topic == ["Extras: about=sound", "Home: look=glass, appearance=dark, layout=football", "Extras: errors=java.lang.IllegalStateException,abTVme,x.Y"], topic)
check("R-1365: how the speed test went is one line of fixed words, only when it did not go well at once, and share.py keeps it",
      "speed Extras: speed=answer-403.no-connection | 5 4 4" in out and share.restrict("Extras: speed=answer-403.no-connection\n") != "", [l for l in out if l.startswith("speed")])
check("…and share.py keeps every one of them", share.restrict("\n".join(topic) + "\n") == "\n".join(topic) + "\n")
check("the seven topics are on the screen as rows (the home screen, the screensaver, prayer and adhan, matches, sound, phone control, something else); a pick regenerates the lines and the QR code; the errors are class names only",
      [t[0] for t in re.findall(r'\{"(\w+)", S\.n\("([^"]+)"\)\}', src)] == ["home", "saver", "prayer", "matches", "sound", "phone", "other"]
      and "refresh[0].run()" in act and "topic = Report.TOPICS[at][0]" in act and "logcat" in act and "--pid=" in act and "Exception|Error" in act)
sys.exit(1 if failed else 0)
