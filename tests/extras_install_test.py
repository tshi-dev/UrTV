#!/usr/bin/env python3
"""R-562 (report 837, a 4.4 beta TV): «ثبّت الإضافة» said «ما قدرنا ننزّلها» every time. The home downloaded the add-on only from apk-latest, and that
release holds no urtv-extras.apk (a 404). It now tries apk-latest, then apk-beta, then apk-next (the setup's own order ends there too), each file still
checked for our package and our key. When Android's installer says no, the line names the cause and the way out (blocked: unknown sources / Play
Protect; out of space; cancelled; another key; incompatible; a broken file) instead of only «جرّب مرة ثانية». The JVM half runs
tests/ExtrasInstallRun.java on ExtrasWords, SaverInstallRule and UpdateFlow.
Run: python3 tests/extras_install_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


act = (HOME / "ExtrasActivity.java").read_text(encoding="utf-8")
GEN = "ما قدرنا نثبّتها. جرّب مرة ثانية"
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        stub = Path(tmp) / "src/sa/urtv/home"
        stub.mkdir(parents=True)
        (stub / "S.java").write_text("package sa.urtv.home; final class S { static String t(String s) { return s; } }", encoding="utf-8")
        srcs = [str(HOME / f) for f in ("ExtrasWords.java", "SaverInstallRule.java", "phone/UpdateFlow.java", "phone/UpdateRules.java", "phone/UpdateOrder.java")]
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(stub / "S.java"), str(ROOT / "tests/ExtrasInstallRun.java")] + srcs, capture_output=True, text=True)
        check("ExtrasWords, SaverInstallRule and UpdateFlow compile on a plain JVM with the runner", r.returncode == 0, r.stderr[-600:])
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ExtrasInstallRun"], capture_output=True, text=True).stdout if r.returncode == 0 else ""
    urls = [l.split(" ", 2)[2] for l in out.splitlines() if l.startswith("url ")]
    words = {int(l.split(" ", 2)[1]): l.split(" ", 2)[2] for l in out.splitlines() if l.startswith("status ")}
    base = "https://github.com/tshi-dev/UrTV/releases/download/"
    check("the add-on is looked for at the TV's own channel: stable apk-latest, beta apk-beta, test apk-next (never a chain over the others)",
          urls == [base + "apk-latest/urtv-extras.apk", base + "apk-beta/urtv-extras.apk", base + "apk-next/urtv-extras.apk"], urls)
    check("each refusal of Android's installer has its own line (blocked, cancelled, broken file, another key, no space, incompatible), none the bare «جرّب مرة ثانية»",
          len({words.get(s) for s in (2, 3, 4, 5, 6, 7)}) == 6 and all(words.get(s) and words[s] != GEN for s in (2, 3, 4, 5, 6, 7)), words)
    check("…blocked names unknown sources and Play Protect's «تثبيت على أي حال»; no space says to remove an app",
          "مصادر غير معروفة" in words.get(2, "") and "تثبيت على أي حال" in words.get(2, "") and "احذف تطبيقاً" in words.get(6, ""), words)
    check("…a plain failure and an unknown status keep the old line", words.get(1) == GEN and words.get(99) == GEN, words)
else:
    print("SKIP the JVM half: no javac")

check("ExtrasActivity downloads the file of the TV's own update channel (ExtrasWords.urlFor), never a chain over the other channels (a stable TV must not get a newer beta add-on; review F162)",
      "MirrorInstall.download(ExtrasWords.urlFor(sa.urtv.home.phone.UpdateChannel.read(getApplicationContext())), f)" in act and "ExtrasWords.URLS" not in act and "MirrorInstall.download(ExtrasWords.URL," not in act)
check("…nothing downloaded: the line says to check the internet",
      'S.t("ما قدرنا ننزّلها: تأكد أن التلفزيون متصل بالإنترنت وجرّب مرة ثانية")' in act)
check("the installer's answer is read into words: failed(SaverInstallRule.installFailed(UpdateFlow.failure(status)))",
      "failed(SaverInstallRule.installFailed(sa.urtv.home.phone.UpdateFlow.failure(status)));" in act)
check("the file is still checked before Android's installer: our package and our key",
      "SaverInstallRule.verify(ExtrasWords.PACKAGE," in act and act.index("SaverInstallRule.verify(ExtrasWords.PACKAGE,") < act.index("MirrorInstall.commit(this, f, ExtrasWords.PACKAGE, RESULT)"))
sys.exit(1 if failed else 0)
