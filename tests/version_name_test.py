#!/usr/bin/env python3
"""The release's name («4.0», the VERSION file) without breaking updates: the versionName is exactly "4.0", the versionCode is still the
run number, version.txt is still exactly "3.<run>" (an installed 3.142 reads it as before), nothing takes our own versionName apart, the
release is published under its name with the build in the body, and the screens show «4.0» alone.
(The comparison itself, an installed 3.142 fed the new version.txt, is in tests/versions_test.py.)  Run: python3 tests/version_name_test.py"""
import os
import re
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


ver = text("VERSION")
check("VERSION is one line, major.minor or major.minor.patch (4.3.2), ending in a newline (the one source of the name)", re.fullmatch(r"\d+\.\d+(\.\d+)?\n", ver) is not None, repr(ver))
name = ver.strip()

for mod in ("app", "launcher"):
    g = text(f"android/{mod}/build.gradle")
    check(f"{mod}: versionCode is still the run number",
          "versionCode((System.getenv('GITHUB_RUN_NUMBER') ?: '1') as int)" in g)
    check(f"{mod}: versionName is exactly the VERSION file («4.0», what Android's app info shows), and MARKETING is the VERSION file",
          "versionName file('../../VERSION').text.trim()" in g and "GITHUB_RUN_NUMBER') ?: '0'}\"" not in g
          and 'buildConfigField "String", "MARKETING", "\\"${file(\'../../VERSION\').text.trim()}\\""' in g and "buildConfig true" in g)
    check(f"{mod}: the VERSION path is the repository root's from the module", (ROOT / "android" / mod / "../../VERSION").resolve() == (ROOT / "VERSION").resolve())
sh = text("tests/android_compile.sh")
check("the compile check's BuildConfig has MARKETING for both modules", 'MARKETING="4.0"' in sh)

# nothing takes our own versionName apart
java = [f for f in (ROOT / "android").rglob("*.java") if "generated" not in f.parts]   # not what Gradle writes into build/generated
parse = [f.name for f in java if re.search(r"\.versionName|VERSION_NAME", f.read_text(encoding="utf-8"))]
check("no Java reads our own versionName or BuildConfig.VERSION_NAME (the build is VERSION_CODE, the name MARKETING)", not parse, parse)
check("the updater compares builds: the screensaver's settings lines, saver.sh show and the update screen all use VERSION_CODE and MARKETING",
      "int mine = BuildConfig.VERSION_CODE;" in text("android/app/src/main/java/sa/urtv/screensaver/Updater.java")
      and "Versions.displayEn(BuildConfig.MARKETING, BuildConfig.VERSION_CODE)" in text("android/app/src/main/java/sa/urtv/screensaver/SaverReceiver.java")
      and "UpdateText.versionOf(BuildConfig.MARKETING, BuildConfig.VERSION_CODE)" in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneUpdater.java")
      and "UpdateText.versionOf(BuildConfig.MARKETING, result.target)" in text("android/launcher/src/main/java/sa/urtv/home/UpdateActivity.java"))
check("the update screen's compare is by build (version.txt's build against the installed versionCode), as it was",
      "UpdateRules.buildOf(ver.text)" in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneUpdater.java") and "installedCode" in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneUpdater.java"))

# the reports say the build too (from versionCode): «4.0 (build 151)», because versionName is «4.0» for every build
for f in ("optimize/install.sh", "optimize/run.sh"):
    t = text(f)
    check(f"{f}: the Versions line takes the name from versionName and the build from versionCode",
          "grep -e versionName -e versionCode= | sed -n 1,2p" in t and "versionCode=\\([0-9][0-9]*\\)" in t and "(build $b)" in t, f)
share = text("optimize/share.py")
check("share.py reads versionName and versionCode and words them «4.0 (build 151)»",
      "grep -e versionName -e versionCode= | sed -n 1,2p" in share and 'r"versionCode=(\\d+)"' in share and '(build {code.group(1)})' in share)
r = subprocess.run([sys.executable, str(ROOT / "tests/install_versions_test.py")], capture_output=True, text=True)
check("the report's «Versions:» line is written with the name and the build (tests/install_versions_test.py)", r.returncode == 0 and "FAIL" not in r.stdout, r.stdout[-300:])
check("install_versions_test feeds a name with a build too", 'code="151"' in text("tests/install_versions_test.py"))

# the workflow
wf = text(".github/workflows/android.yml")
check("version.txt is written exactly as before: \"3.<run>\" (an installed 3.142 reads the newest build from it)", 'echo "3.${{ github.run_number }}" > version.txt' in wf and wf.count("> version.txt") == 1)
check("version.txt goes to apk-latest and apk-next as before, and not to the numbered release",
      wf.count("            version.txt\n") == 2)
check("the Version step validates VERSION (major.minor, or with a patch: 4.3.2); the numbered release is tagged v<major.minor>.<run> (the tag keeps its two-part shape) and titled «UrTV <name> (build <run>)», so no two titles match; apk-latest is «UrTV <name> (latest)»",
      "id: ver" in wf and "grep -Eq '^[0-9]+\\.[0-9]+(\\.[0-9]+)?$'" in wf and "tag_name: v${{ steps.ver.outputs.tag }}.${{ github.run_number }}" in wf and 'echo "tag=$(echo "$name" | cut -d. -f1-2)"' in wf
      and "name: UrTV ${{ steps.ver.outputs.name }} (build ${{ github.run_number }})\n" in wf and "name: UrTV ${{ steps.ver.outputs.name }} (latest)\n" in wf
      and "Latest APKs" not in wf and "·" not in wf.split("Publish to the apk-latest release")[1].split("Publish to the apk-next")[0])
check("the bodies say the version and the build: apk-latest and the numbered release read the notes (the CHANGELOG section, cut to 15 lines, and each APK's SHA-256), apk-next its one line",
      'echo "Both apps at version ${NAME} (build ${GITHUB_RUN_NUMBER}), built from ${GITHUB_SHA}."' in wf and "head -n 15" in wf and "sha256sum urtv-screensaver.apk urtv-home.apk" in wf
      and wf.count("body_path: release-notes.md") == 2 and "> release-notes.md" in wf
      and wf.count('body: "Both apps at version ${{ steps.ver.outputs.name }} (build ${{ github.run_number }}), built from') == 1)
check("apk-latest is still published from master with make_latest, apk-next from next", "tag_name: apk-latest" in wf and "make_latest: true" in wf and "tag_name: apk-next" in wf)
check("a change of VERSION alone starts a build", "'VERSION'" in wf.split("paths:")[1].splitlines()[0])
check("the old v3.N tag form is gone from the workflow (new builds are v<name>.<run>)", "v3.${{" not in wf)
# docs
cl = text("CHANGELOG.md")
check("the CHANGELOG has a section for this release (the VERSION file's name) and 4.0's names the version.txt rule",
      re.search(r"^## " + re.escape(ver.strip()) + r"\b", cl, re.M) is not None and re.search(r"^## 4\.0\b", cl, re.M) is not None and "version.txt` is still exactly `3.<build>`" in cl)
check("docs/DEVELOPERS.md (linked from the README) names the release v4.0.N and says version.txt stays 3.<build>",
      "v4.0.N" in text("docs/DEVELOPERS.md") and "`3.<build>`" in text("docs/DEVELOPERS.md") and "docs/DEVELOPERS.md" in text("README.md"))
# the screens
page = text("android/launcher/src/main/assets/phone/index.html")
check("the phone page shows the installed version, and never calls the newest by a name the release does not say (R-947)", "s.version ? 'إصدار تلفزيونك: ' + s.version" in page and "u.version" not in page and 'id="ver"' in page)
check("the state carries the version, and the update status the build alone (R-947: the release says no name)", '"version", UpdateText.versionOf(BuildConfig.MARKETING, BuildConfig.VERSION_CODE)' in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneActions.java")
      and 'm.put("build", (long) build)' in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneUpdater.java")
      and 'm.put("version"' not in text("android/launcher/src/main/java/sa/urtv/home/phone/PhoneUpdater.java"))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
