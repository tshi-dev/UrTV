#!/usr/bin/env python3
"""Typing from the phone into other apps (the accessibility service): the pure choice (TypeInto.java on a fake screen), then source checks that
it stays inside its limits: off until the owner turns the service on, the family lock and kids mode apply, no password fields, nothing of the
screen is logged, stored or sent back (the phone gets a fixed word), and it is written down plainly in the docs and the service's description.
Needs javac for the Java cases. Run: python3 tests/type_into_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def text(p):
    return (ROOT / p).read_text(encoding="utf-8")


HOME = "android/launcher/src/main/java/sa/urtv/home/"
if shutil.which("javac") and shutil.which("java"):
    tmp = tempfile.mkdtemp()
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / HOME / "TypeInto.java"), str(ROOT / "tests/TypeIntoRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.TypeIntoRun"], capture_output=True, text=True).stdout
    for line in out.splitlines():
        if line.startswith(("PASS ", "FAIL ")):
            print(line)
            failed += line.startswith("FAIL ")
    check("every Java case ran", "ALL PASS" in out or "FAILED" in out, out[-200:])
else:
    print("SKIP the Java cases: no javac")

svc = text("android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java")   # 4.3.3: the one service is the add-on's («إضافات تلفزيونك»)
words = text(HOME + "ExtrasWords.java")
bridge = text(HOME + "ExtrasBridge.java")
ti = text(HOME + "TypeInto.java")
act = text(HOME + "phone/PhoneActions.java")
res = "android/launcher/src/main/res/"
xml = text("android/extras/src/main/res/xml/extras_service.xml")
body = svc.split("static String typeText(")[1].split("    private static String search(")[0]
ev_body = svc.split("public void onAccessibilityEvent(AccessibilityEvent e) {")[1].split("\n    }\n")[0]
man = text("android/launcher/src/main/AndroidManifest.xml")
xman = text("android/extras/src/main/AndroidManifest.xml")
check("4.3.3: the home has no accessibility service at all; the add-on has one, which reads of a window only its package and class (no text, no node)",
      "BIND_ACCESSIBILITY_SERVICE" not in man and "accessibilityservice" not in man and xman.count("BIND_ACCESSIBILITY_SERVICE") == 1 and "@xml/extras_service" in xman
      and 'canRetrieveWindowContent="true"' in xml and 'android:accessibilityEventTypes="typeWindowStateChanged"' in xml
      and "getPackageName()" in ev_body and "getClassName()" in ev_body and not re.search(r"getText|getSource|getContentDescription|getRecord", ev_body))
check("the two apps call each other only through providers guarded by a signature permission (our key): the home's bridge and, 4.4 beta 3, its one-time install files for the paired route",
      'android:protectionLevel="signature"' in man and 'android:protectionLevel="signature"' in xman and man.count('android:permission="sa.urtv.permission.EXTRAS"') == 4
      and re.search(r'<activity\s+android:name="\.WatchTimeActivity"[^>]*android:permission="sa\.urtv\.permission\.EXTRAS"', man) is not None   # 4.5: the sheet of «وقت المشاهدة», which a taught button opens over the app in front
      and re.search(r'<provider\s+android:name="\.setup\.HomeStateProvider"[^>]*android:permission="sa\.urtv\.permission\.EXTRAS"', man) is not None   # 4.4 (R-590): the add-on asks whether it may act
      and re.search(r'<provider\s+android:name="\.setup\.PairFiles"[^>]*android:permission="sa\.urtv\.permission\.EXTRAS"', man) is not None
      and "PairFiles.drop(c, token);" in text("android/launcher/src/main/java/sa/urtv/home/setup/PairRoute.java").split("SetupSession.Exec exec")[1].split("};")[0]
      and xman.count('android:permission="sa.urtv.permission.EXTRAS"') == 1 and 'PERMISSION = "sa.urtv.permission.EXTRAS"' in words)
check("it only types when the service is on, the window names its package and is not ours, and the family lock and kids mode (also for the TV's settings and Wi-Fi screens) are asked of the home first; the home not answering refuses",
      "TypeInto.allowed(s != null, pkg, ours, pkg != null && !ours && needsPin, pkg != null && !ours && hidden, pkg != null && !ours && systemScreen)" in body
      and "boolean needsPin = true, hidden = true, systemScreen = true;" in body and "askHome(c, ExtrasWords.TYPE_CHECK, pkg, null)" in body
      and body.index("TypeInto.allowed(") < body.index("TypeInto.pick(") and "ParentalPolicy.TV_SETTINGS" in bridge and "ParentalPolicy.WIFI" in bridge
      and 'pkg.equals("sa.urtv.screensaver")' in body and 'pkg.equals(HOME_PKG)' in body)
check("a password field is never typed into", "TypeInto.fieldProblem(picked)" in body and "PASSWORD" in body)
check("nothing of the screen is stored (no preferences, no file, no broadcast in the typing code)", not re.search(r"SharedPreferences|getSharedPreferences|FileOutputStream|sendBroadcast|setPrimaryClip|toString\(\)\.getBytes", body + ti))
# TV6 row 10: window-state events are declared ONLY so Android tracks the active window (else getRootInActiveWindow stays null); none is read
xml_code = re.sub(r'<!--.*?-->', '', xml, flags=re.S)
ev = re.findall(r'android:accessibilityEventTypes="([^"]*)"', xml_code)
check("the service declares exactly one event type, typeWindowStateChanged (no content or text events)",
      ev == ["typeWindowStateChanged"] and "flagRetrieveInteractiveWindows" not in xml_code
      and "typeWindowContentChanged" not in xml_code and "typeViewTextChanged" not in xml_code and "canPerformGestures" not in xml_code)
# the log: tag UrTVType, fixed words and a length only. Every log line of the typing path is checked by pattern.
logs = re.findall(r'Log\.\w\(([^;]*)\);', svc + act) + re.findall(r'(?<!void )\blog\(([^;]*)\);', svc)
check("the typing path logs (tag UrTVType) at each hop", all(w in (svc + act) for w in ('"text request: mode="', '"foreground=other"', '"service=on"', '"service=off"', '"root=present"', '"root=null"', '"field=none"', '"field=password"', '"field=found"', '"focus_class="', '"search="', '"result="')) and len(logs) >= 6, len(logs))
okline = re.compile(r'^(?:Log\.\w\()?(?:"UrTVType", |"UrTVPhone", |"UrTVWatch", |TAG, )?("[a-z= ]*"|"text request: mode=" \+ \("append"\.equals\(mode\) \? "append" : "replace"\) \+ " search=" \+ search \+ " len=" \+ \(text == null \? 0 : text\.length\(\)\)|"result=" \+ word|"home_cards sent=" \+ want\.size\(\) \+ " saved=" \+ \(got == null \? -1 : got\.size\(\)\) \+ " same=" \+ same|[a-z]+ != null \? "service=on" : "service=off"|root != null \? "root=present" : "root=null"|r == TypeInto\.Refusal\.NO_FIELD \? "field=none" : r == TypeInto\.Refusal\.PASSWORD_FIELD \? "field=password" : "field=found"|"search=" \+ how|"focus_class=" \+ AppSearch\.safeClass\(f == null \? null : f\.getClassName\(\)\)|Foreground\.current\(\) == null \? "foreground=other" : "foreground=own"|line'
                    # R-730: the add-on's own failure, by names of classes and methods of the code, nothing of a node or a window
                    r'|"window event error " \+ x\.getClass\(\)\.getName\(\)|StuckWatch\.line\(main\.getLooper\(\)\.getThread\(\)\.getStackTrace\(\)\))$')
# R-1731: the held volume's word goes through volumeSaid alone: every word given to it is fixed, or the name of the exception's class
said = re.findall(r'(?<!void )\bvolumeSaid\((.*?)\);', svc)
hold = (ROOT / "android/extras/src/main/java/sa/urtv/home/VolumeHold.java").read_text(encoding="utf-8")
whys = re.findall(r'(?<!String )\bend\(([^)]*)\)', hold) + re.findall(r'\bwhy = ([^;]*);', hold)
WORDS = r'(?:[a-z]+ \? )?"[a-z ,]*"(?: : "[a-z ,A-Z]*")?'
check("the held volume says fixed words only", len(said) >= 5 and len(whys) >= 8 and all(re.fullmatch(WORDS + r'|volume\.why|"refused " \+ e\.getClass\(\)\.getSimpleName\(\)', x) for x in said) and all(re.fullmatch(r'(?:[a-z]+ \? )?"[a-zA-Z ,]*"(?: : "[a-zA-Z ,]*")?|word', x) for x in whys), (said, whys))
logs = [l for l in logs if l != '"UrTVVolume", word']
bad = [l for l in logs if not okline.match(l.strip())]
check("no log line carries the text, a package name or anything of a node: only fixed words and the length", not bad, bad)
check("a log line has its own tag and the helper is one line", 'static final String TAG = "UrTVType";' in svc and 'static void log(String line) { Log.i(TAG, line); }' in svc)
check("the focused input field (findFocus FOCUS_INPUT) is tried first, then the tree walk",
      "root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)" in body and body.index("findFocus(") < body.index("TypeInto.pick("))
check("a field is editable by the flag, an EditText class, or taking ACTION_SET_TEXT",
      "info.isEditable() || editText(info) || canSetText(info)" in svc and "AccessibilityAction.ACTION_SET_TEXT" in svc and 'endsWith("EditText")' in svc)
check("what the field holds is used only to build the new text, in one expression, and never returned", body.count("field.getText()") == 1 and "return now" not in body and "return out" not in body)
check("the answer is one of a few fixed words", re.search(r'TYPED = "typed_other", TYPED_NO_SEARCH = "typed_other_nosearch", OFF = "service_off", LOCKED = "locked", REFUSED = "refused",\s+NO_FIELD = "no_field", PASSWORD = "password_field", FAILED = "failed", SEARCHED = "searched";', words) is not None
      and not re.search(r"return [a-z]+\.get(Text|ContentDescription|Package)", body))
check("the phone path: the service off is a failure the page explains (nothing is copied), locked, refused and password stay failures, only «no field» falls back to the clipboard",
      'default: return Result.fail(r);' in act and 'case "no_field": otherNoField[0] = true; break;' in act and 'if (Foreground.current() == null)' in act)
check("the node walk is bounded (depth and a small count)", "depth >= 40" in svc and "new int[] {500}" in svc)
check("search presses the keyboard's action only on Android 11+ and only when asked", "SDK_INT < 30" in body and "ACTION_IME_ENTER" in body and body.index("if (!search) return done(TYPED);") < body.index("ACTION_IME_ENTER"))
check("the state tells the page whether the typing service is on (its own field, apart from Back's keys_everywhere)", '"typing_service", PhoneApps.typingEnabled()' in act and '"keys_everywhere", PhoneApps.keysEverywhere()' in act)
for d in ("docs/FEATURES.md", "docs/SETTINGS.md"):
    t = text(d)
    check(f"{d} says plainly what the service sees and keeps", "الكتابة في التطبيقات الأخرى" in t or "typing into other apps" in t.lower())
    check(f"{d} names the add-on and how to turn it on", "extras-setup" in t and "إضافات تلفزيونك" in t)
strings = text("android/extras/src/main/res/values/strings.xml")
check("the add-on's own description (shown in the TV's accessibility settings) says what it sees and keeps",
      "لا ينظر في الشاشة إلا لحظة وصول نص" in strings and "لا يحفظ ولا يسجّل ولا يرسل" in strings and "ولا في تطبيق مقفول بالرقم السري" in strings)
sys.exit(1 if failed else 0)
