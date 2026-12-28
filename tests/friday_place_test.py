#!/usr/bin/env python3
"""4.5, the two small ones. «مكان الصورة»: a photo's place is written only when its own title in docs/PHOTO-CREDITS.md says it (nothing guessed), in both languages; the switch.
Friday's line for Surah al-Kahf: a plain reminder in the adhkar card, never a text of the surah or a hadith. The pages themselves: tests/friday_place.test.mjs."""
import json, re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
text = lambda p: (ROOT / p).read_text(encoding="utf-8")
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}")); failed += not ok
doc, page = text("docs/PHOTO-CREDITS.md"), text("src/template.html")

# what a title must say for a place to be written: every word of the place that a title could be wrong about
SAYS = {"الرياض": r"Riyadh", "البلد، جدة": r"Jeddah.*Balad", "العلا": r"al-Ula", "جبل الفيل، العلا": r"Elephant rock.*Ula", "حي الطريف، الدرعية": r"At-Turaif",
        "أبراج البيت، مكة المكرمة": r"Abraj al Bait", "المسجد الحرام، مكة المكرمة": r"Kaaba|Great Mosque of Mecca|Masjidul-Haram", "مكة المكرمة": r"^Mecca$",
        "المسجد النبوي، المدينة المنورة": r"Mosque of the Prophet|Masjid e Na|masjid nabavi|Masjid-e-Nabawi|Prophet’s Holy Mosque|المسجد النبوي", "مسجد قباء، المدينة المنورة": r"Quba Mosque",
        "المدينة المنورة": r"^Almadina", "برج المملكة، الرياض": r"kingdom-centre-skyscraper-in-riyadh", "صحراء حسمى": r"hisma-desert"}
place_of = dict(re.findall(r"([a-z]):'([^']+)'", re.search(r"const PLACE_OF = \{(.*?)\};", page).group(1)))
packs = dict(re.findall(r"'?([a-z-]+)'?:'([a-z-]+)'", re.search(r"const PACK_PLACES = \{(.*?)\};", page).group(1)))
index = {p["id"]: p for p in json.loads(text("photos/packs.json"))["packs"]}
check("the two Saudi packs and no other: the rest of our packs are not of the Kingdom", sorted(packs) == ["haramain", "ksa-cities"], packs)
for pid, letters in packs.items():
    titles = [t for _, t in re.findall(r"^\| (\d+) \| \[(.*?)\]\(", doc.split(f"(`photos-{pid}`)")[1].split("\n### ")[0].split("\n## ")[0], re.M)]
    check(f"{pid}: a letter a photo, as many as the pack holds and its credits list", len(letters) == len(titles) == index[pid]["count"], (len(letters), len(titles), index[pid]["count"]))
    bad = [(i + 1, t, place_of.get(l)) for i, (l, t) in enumerate(zip(letters, titles)) if l != "-" and not re.search(SAYS.get(place_of.get(l), r"$^"), t, re.I)]
    check(f"{pid}: every place is what the photo's own title says", not bad, bad)
check("a title that names no place has none (JadFauW)", packs["ksa-cities"][5] == "-")
listed = json.loads(text("photos/index.json"))
bad = [p["f"] for p in listed if ("p" in p) != ("pe" in p) or "p" in p and not re.search(SAYS.get(p["p"], r"$^"), next(l for l in doc.splitlines() if l.startswith(f"| `photos/{p['f']}`")), re.I)]
check("the hosted set: a place only where the photo's own address says it, always in both languages", not bad and sum("p" in p for p in listed) >= 2, bad)
by = {p["f"]: p for p in listed}
bundled = json.loads(text("assets/backgrounds/backgrounds.json"))
check("a bundled photo says what the hosted one does", all((b.get("place"), b.get("place_en")) == (by[b["file"]].get("p"), by[b["file"]].get("pe")) for b in bundled), bundled)
check("no Arabic in the English places, no quote marks in any", not re.search(r"[\u0600-\u06ff]", "".join(p.get("pe", "") for p in listed)) and not re.search("[«»\"']", "".join(place_of.values()) + "".join(p.get("p", "") for p in listed)))
check("the person's own photos have no place: theirs are {url, b: {}} still", "({url: OWN_BASE + (k + 1) + '.jpg', b: {}})" in page)

prefs, st, hub, rcv = (text(f"android/app/src/main/java/sa/urtv/screensaver/{n}.java") for n in ("Prefs", "SettingsActivity", "SettingsHub", "SaverReceiver"))
check("the switch: off by default (the owner, 28 Dec 2026), a row of «صوري والخلفيات», said to the page only while it is on (a page beside an older app stays as it was)",
      'boolean photoPlace() { return sp.getBoolean("photoPlace", false); }' in prefs and '(photoPlace() ? "&place=1" : "")' in prefs and 'row("مكان الصورة", prefs.photoPlace()' in st
      and '{"مكان الصورة", PHOTOS}' in hub and '{"مكان الصورة", "saver"}' in hub and "place: _Q.get('place') === '1'" in page)
sh, mv = text("optimize/saver.sh"), text("optimize/settings_move.py")
check("saver.sh photoplace on|off, validated, shown by `show`, moved by settings_move and kept in a backup", "  photoplace) " in sh and '"\\nphotoplace: "' in rcv and "error: photoplace is one of on off" in rcv
      and 's["photo_place"]' in mv and 'es("photoplace", flag(v))' in mv and " photoPlace " in text("android/launcher/src/main/java/sa/urtv/home/BackupRule.java"))

line = re.search(r"now < mins\('Maghrib'\) \? '([^']+)'", page).group(1)
check("Friday: the reminder is the repo's own words («سورة الكهف يوم الجمعة», «الأدعية والتذكيرات» has the same), with no verse, hadith or promise in it",
      line == "سورة الكهف يوم الجمعة" and f'S.t("{line}")' in text("android/launcher/src/main/java/sa/urtv/home/tilawah/DuaActivity.java"), line)
check("Friday: off until the person turns it on, its own row, command and backup key, and the page asks for its word",
      'sp.getBoolean("fridayKahf", false)' in prefs and '(fridayKahf() ? "&kahf=1" : "")' in prefs and 'row("تذكير سورة الكهف", prefs.fridayKahf()' in st and '{"تذكير سورة الكهف", PRAY}' in hub and '{"تذكير سورة الكهف", "both"}' in hub
      and "  kahf) " in sh and "error: kahf is one of on off" in rcv and 'es("kahf", flag(v))' in mv and " fridayKahf " in text("android/launcher/src/main/java/sa/urtv/home/BackupRule.java") and "if(!CONFIG.kahf ||" in page and "kahf: _Q.get('kahf') === '1'" in page)
check("Friday: only in the adhkar card (both of its forms), so it is on where they are on", page.count("...kahfRow()]") == 2 and all("...kahfRow()]" in page.split(f"function {f}(")[1].split("\n}\n")[0] for f in ("adhkarWait", "adhkarCard")))
print(f"{failed} FAILED" if failed else "ALL PASS")
sys.exit(1 if failed else 0)
