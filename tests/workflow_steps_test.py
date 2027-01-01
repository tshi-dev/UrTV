#!/usr/bin/env python3
"""R-1860 to R-1864: the steps of .github/workflows that move releases and data, run here as they stand in the files, over a pretend `gh` and a pretend branch. Nothing leaves this
computer: the pretend `gh` only writes down what it was asked.   python3 tests/workflow_steps_test.py"""
import os, re, shutil, stat, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
W = ROOT / ".github/workflows"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:700]))
    failed += not ok


try: import yaml
except ImportError:
    if os.environ.get("CI"): print("FAIL PyYAML is needed in CI"); sys.exit(1)
    print("SKIP: PyYAML is not installed"); sys.exit(0)
beta, apk, league = (yaml.safe_load((W / f).read_text(encoding="utf-8")) for f in ("promote-beta.yml", "android.yml", "league-fixtures.yml"))
run = lambda doc, job, name: next(s["run"] for s in doc["jobs"][job]["steps"] if name in s.get("name", ""))
SHA, OTHER = "a1b2c3d4e5" * 4, "0f" * 20
APKS = ["urtv-screensaver.apk", "urtv-home.apk", "urtv-extras.apk", "urtv-rescue.apk"]
GH = r'''#!/usr/bin/env python3
import os, shutil, sys
from pathlib import Path
a, here = sys.argv[1:], Path(os.environ["FAKE"])
verb, rel = a[1], a[2]
opt = lambda n: a[a.index(n) + 1] if n in a else None
with open(here / "log", "a", encoding="utf-8") as f: f.write(" ".join([verb, rel] + [Path(x).name if "/" in x and "\n" not in x else x for x in a[3:]]) + "\n")
box = here / rel
if verb == "view":
    if not box.is_dir(): sys.exit(1)
    if opt("--json") == "body": print((box / "BODY").read_text(encoding="utf-8"))
    if opt("--json") == "assets": print("\n".join(sorted(p.name for p in box.iterdir() if p.name not in ("BODY", "TITLE"))))
elif verb == "download":
    if opt("--output") == "-": sys.stdout.write((box / opt("--pattern")).read_text(encoding="utf-8"))
    else:
        for p in box.iterdir():
            if p.name.endswith(".apk") or p.name == "version.txt": shutil.copy(p, opt("--dir"))
elif verb in ("create", "edit"):
    box.mkdir(exist_ok=True)
    (box / "TITLE").write_text(opt("--title"), encoding="utf-8")
    (box / "BODY").write_text(Path(opt("--notes-file")).read_text(encoding="utf-8") if opt("--notes-file") else opt("--notes"), encoding="utf-8")
elif verb == "upload":
    if os.environ.get("CUT"): sys.exit(1)
    for p in a[3:]:
        if p.endswith((".apk", ".txt")): shutil.copy(p, box)
'''
BODY = f"## What's new in 4.4\n\n- one\n- two\n\nBoth apps at version 4.4 (build 512), built from {SHA}."


def world(tmp, files=APKS, body=BODY, old=True):
    fake = Path(tmp) / "fake"; src = fake / "apk-next"; src.mkdir(parents=True)
    for f in files: (src / f).write_text("new " + f)
    (src / "version.txt").write_text("3.512\n"); (src / "BODY").write_text(body, encoding="utf-8")
    if old:
        b = fake / "apk-beta"; b.mkdir(); (b / "BODY").write_text("old notes"); (b / "TITLE").write_text("Beta 3.500"); (b / "version.txt").write_text("3.500")
    (Path(tmp) / "bin").mkdir(); g = Path(tmp) / "bin/gh"; g.write_text(GH, encoding="utf-8"); g.chmod(g.stat().st_mode | stat.S_IEXEC)
    return fake


def bash(tmp, script, **env):
    e = {"PATH": f"{tmp}/bin:" + os.environ["PATH"], "FAKE": f"{tmp}/fake", "GITHUB_REPOSITORY": "o/r", "GITHUB_ENV": f"{tmp}/env", "GITHUB_OUTPUT": f"{tmp}/out", "GITHUB_SHA": OTHER, "SRC": "apk-next", "HOME": tmp, **env}
    r = subprocess.run(["bash", "-c", script], cwd=tmp, env=e, capture_output=True, text=True, encoding="utf-8", timeout=60)
    return r.returncode, r.stdout + r.stderr


def promote(tmp, want="512", **env):
    code, said = bash(tmp, run(beta, "promote", "Check what the source"), WANT=want, SHA=SHA, **env)
    if code: return code, said
    more = dict(l.split("=", 1) for l in (Path(tmp) / "env").read_text(encoding="utf-8").splitlines() if "=" in l)
    return bash(tmp, run(beta, "promote", "Copy the files"), WANT=want, SHA=SHA, **{**more, **env})


if shutil.which("bash"):
    for want, good in (("512", True), ("3.512", True), (SHA[:9], True), (SHA[:9].upper(), True), ("511", False), ("12", False), (OTHER, False), ("", False)):
        with tempfile.TemporaryDirectory() as t:
            world(t); code, said = bash(t, run(beta, "source", "The commit the source"), WANT=want)
            check(f"R-1861: «{want[:12]}» asked for, build 512 there: " + ("the checks begin" if good else "said before the checks, which take half an hour"), (code == 0) == good, said)
    with tempfile.TemporaryDirectory() as t:
        fake = world(t); code, said = promote(t); b = fake / "apk-beta"; log = (fake / "log").read_text(encoding="utf-8").splitlines()
        check("the build goes to apk-beta: every file, and version.txt last of the files", code == 0 and all((b / f).exists() for f in APKS) and (b / "version.txt").read_text().strip() == "3.512"
              and [l for l in log if l.startswith("upload")][-1].count(".apk") == 0, (code, said, log))
        body = (b / "BODY").read_text(encoding="utf-8")
        check("R-1860: its notes are the source's whole notes under a line of ours, the heading at the start of its own line", body.startswith("Beta build 3.512") and "\n## What's new in 4.4\n" in body and "- two" in body, body)
        check("R-1860: the name and the notes come after the files", max(i for i, l in enumerate(log) if l.startswith("upload")) < min(i for i, l in enumerate(log) if l.startswith("edit")), log)
    with tempfile.TemporaryDirectory() as t:
        fake = world(t); code, said = promote(t, CUT="1")
        check("R-1860: an upload that fails leaves the old name over the old build", code != 0 and (fake / "apk-beta/TITLE").read_text() == "Beta 3.500", (code, said))
    with tempfile.TemporaryDirectory() as t:
        fake = world(t, old=False); code, said = promote(t); made = [l for l in (fake / "log").read_text(encoding="utf-8").splitlines() if l.startswith("create")]
        check("R-1862: the first apk-beta is made on the commit that passed the checks, not on the one the run was started from", code == 0 and len(made) == 1 and SHA in made[0] and OTHER not in made[0], (said, made))
    with tempfile.TemporaryDirectory() as t:
        fake = world(t, files=APKS[:3]); code, said = promote(t)
        check("R-1862: a source without the rescue app is not promoted (every release since 4.3.3 has it)", code != 0 and "urtv-rescue.apk" in said and not (fake / "apk-beta/urtv-home.apk").exists(), said)
    with tempfile.TemporaryDirectory() as t:
        fake = world(t, body=BODY.replace(SHA, OTHER)); code, said = promote(t)
        check("R-1862: a source replaced while the checks ran is not promoted", code != 0 and not (fake / "apk-beta/urtv-home.apk").exists(), said)
    push = run(league, "fixtures", "Push to data-leagues").split("git config")[0]
    for asked, kept in (("cancelled", True), ("success", False), ("failure", False)):
        with tempfile.TemporaryDirectory() as t:
            for d, f, x in (("prev/leagues", "spl", "old"), ("prev/leagues", "gone", "old"), ("prev/leagues", "tournaments", "cups"), ("leagues", "spl", "new"), ("leagues", "report", "{}")):
                (Path(t) / d).mkdir(parents=True, exist_ok=True); (Path(t) / d / (f + ".json")).write_text(x)
            code, said = bash(t, push, ASKED=asked); L = Path(t) / "leagues"
            check(f"R-1864: the leagues' run {asked}: " + ("a league it did not come to keeps its file" if kept else "it wrote every league itself: one that left the list is gone"),
                  code == 0 and (L / "gone.json").exists() == kept and (L / "spl.json").read_text() == "new" and (L / "tournaments.json").read_text() == "cups", (code, said))
fix = league["jobs"]["fixtures"]["steps"]
check("R-1864: the push is told how the run ended", any(s.get("id") == "ask" and "league_fixtures.py" in s.get("run", "") for s in fix) and any(s.get("env", {}).get("ASKED") == "${{ steps.ask.outcome }}" for s in fix))
c = apk.get("concurrency") or {}
check("R-1863: one build of a branch at a time, none cut, another branch not held up", c.get("cancel-in-progress") is False and "github.ref_name" in c.get("group", ""), c)
paths = apk.get("on", apk.get(True))["push"]["paths"]
check("R-1863: new English words and new notes make a build too", {"i18n/**", "CHANGELOG.md"} <= set(paths), paths)
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
