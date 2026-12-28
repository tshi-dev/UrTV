#!/usr/bin/env python3
"""4.4 «إظهار الآية والحديث»: the ayah's and the hadith's area of the screensaver, shown or hidden. One value: the row, the agent's
command, the backup and the page (#ayah=0; what the page does with it is in saver_designs.test.mjs) all speak of the same."""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
J = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: (p if isinstance(p, pathlib.Path) else ROOT / p).read_text(encoding="utf-8")
prefs, st, hub, receiver = (read(J / f) for f in ("Prefs.java", "SettingsActivity.java", "SettingsHub.java", "SaverReceiver.java"))
page, sh, rule = read("src/template.html"), read("optimize/saver.sh"), read("android/launcher/src/main/java/sa/urtv/home/BackupRule.java")
fails = 0


def check(name, ok, extra=""):
    global fails
    fails += not ok
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {extra}"))


get = re.search(r"boolean saverAyah\(\) \{([^}]*)\}", prefs)
put = re.search(r"void setSaverAyah\(boolean \w+\) \{([^}]*)\}", prefs)
check("Prefs: kept as saverAyah, shown until somebody hides it", get and put and '"saverAyah", true' in get[1] and '"saverAyah"' in put[1])
check("Prefs: hidden puts &ayah=0 in the page's address, shown puts nothing", '(saverAyah() ? "" : "&ayah=0")' in prefs)
check("the page: ayah=0 turns the area off", "sdAyah: _Q.get('ayah') !== '0'" in page and "e.hidden = !CONFIG.sdAyah;" in page)
row = st[st.index('row("إظهار الآية والحديث"'):]
check("the row: one press turns it round and draws the row again", "prefs.setSaverAyah(!prefs.saverAyah()); render();" in row[:400])
check("the row: stands with the screensaver's rows, found by three other words", '"إظهار الآية والحديث"' in hub and re.search(r'\{"إظهار الآية والحديث", SAVER\}', hub) and all(w in hub for w in ("قرآن", "حديث")))
check("the agent: only on or off, checked before anything is saved", re.search(r'\{"occasion", occasion\}, \{"ayah", ayah\}', receiver) and receiver.index('{"ayah", ayah}') < receiver.index('if (ayah != null) p.setSaverAyah("on".equals(ayah));') and "\\nayah: " in receiver)
check("saver.sh: ayah on|off", re.search(r"\bayah\)\s+set1 ayah ", sh))
check("the backup carries it", '"saverAyah"' in rule or "saverAyah" in rule)
check("both languages", "إظهار الآية والحديث\t" in read("i18n/en/saver.tsv"))
check("the docs", "### إظهار الآية والحديث" in read("docs/FEATURES.md") and "saver.sh ayah off" in read("docs/SETTINGS.md"))
print(f"\n{fails} failed" if fails else "\nall passed")
sys.exit(bool(fails))
