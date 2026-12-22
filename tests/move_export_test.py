#!/usr/bin/env python3
"""4.4, for the move to one app: ConfigProvider's «move_export» (MoveExportRule runs for real on a stand-in folder, tests/MoveExportRun.java), who may
call it, and that every settings file the screensaver has is either carried or named as left. Needs javac.   python3 tests/move_export_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
cp, mx, rule, manifest = read(APP / "ConfigProvider.java"), read(APP / "MoveExport.java"), read(APP / "MoveExportRule.java"), read(ROOT / "android/app/src/main/AndroidManifest.xml")

call = cp.split('if ("move_export".equals(method)) {')[1][:400]
opened = cp.split('"move".equals(seg.get(0))')[1][:400]
check("the call and the open both check the caller first", call.index("MoveExport.callerAllowed(c)") < call.index("MoveExport.list(c)")
      and "throw new SecurityException" in call and '"r".equals(mode) && MoveExport.callerAllowed(c) ?' in opened)
check("the caller: our signature permission and our key", 'checkCallingPermission("sa.urtv.screensaver.READ_CONFIG")' in mx
      and "checkSignatures(Binder.getCallingUid(), Process.myUid()) == PackageManager.SIGNATURE_MATCH" in mx)
check("that permission is a signature one, and the provider's", re.search(r'sa\.urtv\.screensaver\.READ_CONFIG"\s+android:protectionLevel="signature"', manifest))
check("never on the main thread", "if (Looper.myLooper() == Looper.getMainLooper()) return null;" in mx)

names = set()
for f in APP.glob("*.java"):
    if f.name == "MoveExport.java":   # its own loop over the carried ones
        continue
    src = read(f)
    for arg in re.findall(r"getSharedPreferences\(\s*([^,]+?)\s*,", src):
        if f.name == "ConfigProvider.java" and arg in ("f", "file.getKey()"):   # GamesCopy.FILES, checked below
            continue
        if arg.startswith('"'):
            names.add(arg.strip('"'))
        else:
            m = re.search(r'\b%s\s*=\s*"([^"]+)"' % re.escape(arg), src)
            names.add(m.group(1) if m else f"? {f.name} {arg}")
carried = set(re.findall(r'"([a-z_]+)"', rule.split("String[] PREFS = {")[1].split("}")[0]))
games = set(re.findall(r'"([a-z_]+)"', read(APP / "GamesCopy.java").split("String[] FILES = {")[1].split("}")[0]))
check("the files «games_copy» reads are carried ones", games and games <= carried, games)
left = set(re.findall(r'"prefs/([a-z_]+)"', rule))
check("every settings file of the screensaver is carried or named as left (a new one must be put in one list)", names == carried | left and not carried & left,
      (sorted(names - carried - left), sorted((carried | left) - names)))

if not shutil.which("javac"):
    print("SKIP the JVM part: no javac")
else:
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "SettingsCopyRule.java"), str(APP / "MoveExportRule.java"),
                            str(ROOT / "tests/MoveExportRun.java")], capture_output=True, text=True)
        check("MoveExportRule compiles on a plain JVM", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            r = subprocess.run(["java", "-Xmx32m", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.MoveExportRun", tmp + "/tv"], capture_output=True, text=True)
            print(r.stdout + r.stderr, end="")
            failed += r.returncode != 0 or r.stdout.count("PASS ") != 9
print("FAILED: %d" % failed if failed else "all passed")
sys.exit(1 if failed else 0)
