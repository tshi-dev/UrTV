#!/usr/bin/env python3
"""4.5, the words a family reads: each of these lines was read one way and meant another.
R-853: in English the minutes before Maghrib said «Time to iftar», which a fasting person reads as «eat now» (the same app says «Time for iftar» when it is time).
R-854: the phone's pages sent people to a code that is not there: the only code on the TV's guests page is the guests' Wi-Fi, and the khatma's page shows none until its options.
R-855: the khatma asked «in whose name do you read?» and called a juz of the Quran empty.
R-856: the children's page said «we» for the parents, where «we» is the app everywhere else, and had two names for the children.
R-857: the name «مؤقت النوم» was left where «وقت المشاهدة» is meant, a list named a row by a name the TV does not have, and the evening they look for the moon was called the night before it.
Run: python3 tests/plain_words_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
PHONE = ROOT / "android/launcher/src/main/assets/phone"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:400]))
    failed += not ok


def read(p): return p.read_text(encoding="utf-8")
def table(n): return dict(l.split("\t")[:2] for l in read(ROOT / "i18n/en" / (n + ".tsv")).splitlines() if "\t" in l and not l.startswith("#"))
def code(p): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", read(p), flags=re.S))
def said(p): return re.findall(r'S\.[tn]\("((?:[^"\\]|\\.)*)"', code(p))                          # what a screen of the TV says
def shown(p): return re.findall(r"'((?:[^'\\]|\\.)*)'|>([^<>]+)<", code(p).split("</style>", 1)[1])   # what a page of the phone says


home, page = table("home"), table("page")
guests_tv, khatma_tv, kids_tv, watch_tv = (HOME / (n + "Activity.java") for n in ("Guests", "Khatma", "KidsTime", "WatchTime"))
guests, khatma, watch = (read(PHONE / (n + ".html")) for n in ("guests", "khatma", "watch"))

# ---- R-853
for n, t in (("home", home), ("screensaver", page)):
    for ar in ("باقي على الإفطار", "باقي على الإمساك"):
        check(f"R-853: the {n} says in English how long is left, and never «time to»", t[ar].startswith("Time left to "), t[ar])
check("R-853: «Time for iftar» is said only when it is time", page["حان وقت الإفطار"] == "Time for iftar" and [k for k, v in {**home, **page}.items() if v == "Time for iftar"] == ["حان وقت الإفطار"])


# ---- R-854: the way to the phone's code is told by the buttons the TV really has, in both languages
def way(html, key):   # the line as the page has it: [English, Arabic]
    en = re.search(key + r": '((?:[^'\\]|\\.)*)'", html).group(1)
    ar = re.findall(key + r": '((?:[^'\\]|\\.)*)'", html)[1:] or re.findall(rf'id="{key}">([^<]+)<', html)
    return en, ar[0]


for name, html, key, tv, buttons in (("guests", guests, "t9", guests_tv, ["اكتبها من جوالك"]), ("khatma", khatma, "noneT", khatma_tv, ["خيارات الختمة", "من جوالكم"])):
    en, ar = way(html, key)
    check(f"R-854: the {name} page of the phone names the buttons that open its code on the TV", all(b in said(tv) and b in ar and home[b] in en for b in buttons), (en, ar))

# ---- R-855
check("R-855: the khatma's page on the phone asks for the name, not in whose name one reads", "باسم مين" not in khatma and "reading for" not in khatma and "whoT: 'اختر اسمك'" in khatma)
words = said(khatma_tv) + [a or b for a, b in shown(PHONE / "khatma.html")]
check("R-855: a juz nobody took is متاح, never empty", not [w for w in words if "فاضي" in w] and "متاح" in words, [w for w in words if "فاضي" in w])

# ---- R-856
kids = said(kids_tv) + said(watch_tv)
check("R-856: on the children's page the parents are أنتم; «we» is the app", not [w for w in kids if "إحنا" in w or "يختار الأهل" in w], [w for w in kids if "إحنا" in w or "يختار الأهل" in w])
check("R-856: the children have one name", not [w for w in kids if "العيال" in w] and "الأطفال" in kids, [w for w in kids if "العيال" in w])
check("R-856: the phone asks the same question as the TV", "كم نتفرّج؟" in said(watch_tv) and '<b id="t3">كم نتفرّج؟</b>' in watch and f"t3: '{home['كم نتفرّج؟']}'" in watch)

# ---- R-857
places = [ROOT / "android/extras/src/main/res/values/strings.xml"] + [HOME / "setup" / (n + ".java") for n in ("SetupActivity", "SetupPrep", "SetupRunner")]
check("R-857: the TV's timer has its new name in the add-on's description and in the setup", not [p.name for p in places if "مؤقت النوم" in code(p)] and "انتهى وقت المشاهدة" in read(places[0]), [p.name for p in places if "مؤقت النوم" in code(p)])
rows = re.search(r'WATCH_NEXT_TITLE = S\.n\("([^"]+)"\)', read(HOME / "TvRowsPick.java")).group(1)
hides = [w for w in said(guests_tv) if w.startswith("صورك وألبوماتك")]
check("R-857: what hides from the guests is named as the home names it", len(hides) == 1 and rows in hides[0], hides)
news = read(ROOT / "CHANGELOG.md").split("## 4.4\n", 1)[1].split("\n## ", 1)[0] + read(ROOT / "docs/FEATURES.md")
check("R-857: they look for the moon in the evening of the 29th; the night of the 29th is the one before that day", "ليلة ٢٩ رمضان" not in news and "مساء يوم ٢٩ رمضان" in news)

print("\nALL PASS" if not failed else f"\n{failed} FAILED")
sys.exit(1 if failed else 0)
