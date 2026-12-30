#!/usr/bin/env python3
"""Arabic is the default everywhere, and «العربية | English» on the installer's start screen (owner, build 179 follow-up):
a TV whose system language is English still starts in Arabic; the switch saves lang for the whole system like `saver.sh lang en`.
python3 tests/setup_lang_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


if shutil.which("javac"):
    tmp = tempfile.mkdtemp()
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "Tr.java"), str(ROOT / "tests/SetupLangRun.java")], capture_output=True, text=True)
    check("it compiles", r.returncode == 0, r.stderr)
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SetupLangRun"], capture_output=True, text=True, timeout=60).stdout
        for line in out.splitlines():
            if line.startswith(("PASS ", "FAIL ")):
                print(line)
                failed += line.startswith("FAIL ")
        check("every language case ran", "ALL PASS" in out, out[-200:])
    tmp = Path(tempfile.mkdtemp())   # S itself, over a few small classes
    for part in text(ROOT / "tests/LangToldStubs.txt").split("=== ")[1:]:
        name, src = part.split("\n", 1)
        (tmp / name).parent.mkdir(parents=True, exist_ok=True)
        (tmp / name).write_text(src, encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp), *map(str, sorted(tmp.rglob("*.java"))), *(str(HOME / f"{n}.java") for n in ("S", "Tr", "Digits", "DigitsText", "SitSize")), str(ROOT / "tests/LangToldRun.java")], capture_output=True, text=True)
    out = subprocess.run(["java", "-cp", str(tmp), "sa.urtv.home.LangToldRun"], capture_output=True, text=True, timeout=60, encoding="utf-8").stdout if r.returncode == 0 else r.stderr
    for line in out.splitlines():
        if line.startswith(("PASS ", "FAIL ")):
            print(line)
            failed += line.startswith("FAIL ")
    check("R-1008: every case of a choice made before the screensaver came ran", "ALL PASS" in out, out[-600:])
else:
    print("SKIP the JVM cases: no javac")

# nothing reads the TV's own language to pick ours
code = [p for m in ("app", "launcher") for p in (ROOT / f"android/{m}/src/main/java").rglob("*.java")]
reads = [p.name for p in code if re.search(r"Locale\.getDefault\(|getConfiguration\(\)\.locale|getLocales\(\)|getLanguage\(\)", text(p))]
check("no source reads the TV's system language (Arabic is the default of the installer and of the system)", not reads, reads)
check("a fresh install: the kept language is Arabic and S reads «ar» when nothing was saved",
      'getString("lang", Tr.AR)' in text(HOME / "S.java") and 'sp.getString("lang", Tr.AR)' in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/Prefs.java"))
check("no values-en folder: the TV's own language never picks English strings", not [p for m in ("app", "launcher") for p in (ROOT / f"android/{m}/src/main/res").glob("values-*") if not re.fullmatch(r"values-v[0-9]+", p.name) or any("<string" in f.read_text(encoding="utf-8") for f in p.glob("*.xml"))])   # an Android version's own window looks (R-1450) hold no words
check("the installer run does not set a language (the person's choice, or the default)", "setLang" not in text(HOME / "setup/SetupEngine.java") and "saver.sh lang" not in text(HOME / "setup/SetupEngine.java"))

act = text(HOME / "setup/SetupActivity.java")
start = act[act.index("private void buildStart"):act.index("private boolean usbOn()")]
tog = act[act.index("private TextView langToggle"):act.index("private TextView consent;")]
check("the switch is on the title's line of the start screen, before all else but the title (the approved picture 480)", start.index("TextView lang = langToggle();") < start.index("head.addView(lang,") < start.index("add(text(S.t(") and start.count("langToggle()") == 1)
check("one button, the other language in its own word: «English» on the Arabic page, «العربية» on the English one", 'SetupLang.AR.equals(S.lang()) ? SetupLang.EN : SetupLang.AR;' in tog and 'button(code.equals(SetupLang.EN) ? "English" : "العربية")' in tog)
check("it is a button of the page (the D-pad and the focus fill, 44 dp at least, 14 radius) and a press chooses", "final TextView b = button(" in tog and "SetupLang.choose(SetupActivity.this, code)" in tog and "small(b);" in tog and "setCornerRadius" not in tog)
sl = text(HOME / "setup/SetupLang.java")
check("choosing keeps the language here, tells the screensaver (phone_set lang, as saver.sh lang does) and builds the screen again",
      "S.set(a, v);" in sl and "tell(app, v);" in sl and "save(app, v)" in sl and "a.recreate();" in sl and '"phone_set"' in sl and 'extras.putString("lang", Tr.norm(lang))' in sl
      and sl.index("S.set(a, v);") < sl.index("tell(app, v);") < sl.index("a.recreate();"))
check("R-1008: told on a thread; one that is not on the TV yet is told later, one that refuses keeps its own word", 'if (save(app, v) || here(app)) S.told(app, v);' in sl and '"setup-lang").start();' in sl)
check("R-1008: numbers never chosen: 0123 with English, as the screensaver has it", 'latin = sp.getBoolean("latin", S.en());' in text(HOME / "Digits.java"))
check("choosing the language already in use does nothing", "if (v.equals(S.lang())) return;" in sl)
prov = text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/ConfigProvider.java")
rec = text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/SaverReceiver.java")
check("the screensaver's side: phone_set takes lang and SaverReceiver.set saves it with Prefs.setLang (the same call as `saver.sh lang`)",
      '"idle", "lang", "favbar", "cardglass"}' in prov and "if (lang != null) p.setLang(lang);" in rec)
check("S.set keeps the choice for the next start, with only ar or en", "public static void set(Context c, String v)" in text(HOME / "S.java") and "lang = Tr.norm(v);" in text(HOME / "S.java"))
words = text(ROOT / "i18n/en/setup.tsv")
check("the labels are the same in both languages, so they need no table entry (never translated)", "العربية\t" not in words and "English\t" not in words)
check("build 180: after OK on the switch the screen is built again and the focus returns to the switch (not to «ابدأ», where a second OK would start the run)",
      tog.index("refocusLang = true;") < tog.index("SetupLang.choose(") and "static boolean refocusLang;" in act and "final TextView again = refocusLang ? lang : null;" in start and start.index("page.focusFirst(agreed ? start : consent);") < start.index("again.requestFocus();") and "refocusLang = false;" in start)
sys.exit(1 if failed else 0)
