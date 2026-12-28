#!/usr/bin/env python3
"""R-820: a page that updated itself brings its parts (sports.js, eid.js, iftar.js and the English ones) and keeps them beside it: all or nothing, but a branch that has no such part
stops nothing (PageParts, run here on folders); the updater asks its own build's branch and never on the way to the first picture, the page may read them through the file:// gate, and
the home gets them with the page.   Run: python3 tests/page_parts_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def text(p): return p.read_text(encoding="utf-8") if p.is_file() else ""
upd, prov, page, cache, parts = text(APP / "Updater.java"), text(APP / "ConfigProvider.java"), text(HOME / "HomePage.java"), text(APP / "PhotoCache.java"), text(APP / "PageParts.java")
run = upd.split("private static String checkPage(")[1].split("\n    /**")[0]
check("the page is kept only after its parts have come", 0 < run.find("PageParts.bring(") < run.find("if (parts == null) return") < run.find("PageParts.keep(") < run.find("putString(etagKey(lang)"), run[-900:])
check("and only after the page itself was found good and newer: no part is asked for otherwise", run.find("if (older) return") < run.find("PageParts.bring(") and run.find('contains("</html>")') < run.find("PageParts.bring("))
check("a page that is there but not whole (kept by an older app, or cut while it was put in its place) gets its parts at the next check", re.search(r"HTTP_NOT_MODIFIED\) \{\s*mend\(c, lang, out\);", run) is not None)
part = upd.split("static byte[] part(")[1].split("\n    }\n")[0] if "static byte[] part(" in upd else ""
check("the parts' address is the build's own branch, as the page's", 'PhotoCache.REPO + "dist/" + file' in part and "NetLog.count(" in part and "HTTP_NOT_FOUND) return null" in part, part)
check("nothing of it on the way to the first picture: only the check's own thread asks", len(re.findall(r"PageParts\.(?!all)", upd)) == len(re.findall(r"PageParts\.(?!all)", run + upd.split("private static void mend(")[-1].split("\n    }\n")[0])) == 6
      and "PageParts" not in text(APP / "Prefs.java") + text(APP / "ScreenDream.java") + text(APP / "ScreenView.java"))
serve = cache.split("static WebResourceResponse serve(")[1].split("\n    }\n")[0]
check("a part the page asks for by master's address is this build's own branch's, in a build from another one", "!url.equals(requested) && url.startsWith(PARTS)" in serve and 'PARTS = REPO + "dist/"' in cache and "Updater.part(" in serve)
check("the home gets a part only with a page that is newer than its own, by a plain name", "PageParts.file(name)" in prov and "sharedPage(c, Tr.pageName(" in prov.split("static File sharedPart(")[-1].split("\n    }\n")[0])
check("the home keeps them beside its copy of the page, and goes on without one", "PageParts.bring(" in page and "PageParts.put(" in page)
check("PageParts is the same in both apps but its package, and has no Android in it", parts != "" and parts.replace("package sa.urtv.screensaver;", "package sa.urtv.home;", 1) == text(HOME / "PageParts.java") and "import android" not in parts)
check("tests/run.sh runs this test", "tests/page_parts_test.py" in text(ROOT / "tests/run.sh"))
if not parts or not shutil.which("javac"):
    print("SKIP the run of PageParts: no javac here, or no such file")
    sys.exit(1 if failed or not parts else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "PageStamp.java"), str(APP / "PageParts.java"), str(ROOT / "tests/PagePartsRun.java")], check=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Djava.io.tmpdir=" + tmp, "-cp", tmp, "sa.urtv.screensaver.PagePartsRun", str(ROOT / "dist")], capture_output=True, encoding="utf-8", timeout=120)
    print(out.stdout, end="")
    failed += "FAIL " in out.stdout
    check("every case ran", "ALL PASS" in out.stdout, out.stderr[-400:])
sys.exit(1 if failed else 0)
