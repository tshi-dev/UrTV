#!/usr/bin/env python3
"""R-970, offline: a club's or a player's Arabic name from Wikidata or Wikipedia is shown only when it says the same name as the Latin one
(.github/tools/name_ar.py). Both are open to everybody: on 25 December 2026 a known player's Arabic label was an insult. And the tool that asks
for the names (.github/tools/honours.py) got none back, because Wikidata refuses "normalize" for more than one title.

    python3 tests/name_ar_test.py
"""
import json
import sys
import urllib.parse
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / ".github/tools"))
import honours as h   # noqa: E402
import name_ar as n   # noqa: E402
import team_ids   # noqa: E402
h.PACE = 0

failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


OTHER = "فلان الفلاني"   # stands for any words that are not the player's name
REAL = [("Aleksandar Mitrović", "ألكسندر ميتروفيتش"), ("Abderrazak Hamdallah", "عبد الرزاق حمد الله"), ("Bafétimbi Gomis", "بافتيمبي غوميز"), ("Cristiano Ronaldo", "كريستيانو رونالدو"),
        ("Mohamed Salah", "محمد صلاح"), ("Erling Haaland", "إرلينغ هالاند"), ("Robert Lewandowski", "روبرت ليفاندوفسكي"), ("Kylian Mbappé", "كيليان مبابي"), ("Omar Al Somah", "عمر السومة"),
        ("Zlatan Ibrahimović", "زلاتان إبراهيموفيتش"), ("Jamie Vardy", "جيمي فاردي"), ("Son Heung-min", "سون هيونغ مين"), ("Viktor Gyökeres", "فيكتور غيوكيريس"), ("Karim Benzema", "كريم بنزيما"),
        ("Rivaldo (footballer)", "ريفالدو"), ("Harry Kane", "هاري كين (لاعب كرة قدم)")]
bad = [(a, b) for a, b in REAL if not n.pick(a, b)]
check(f"{len(REAL)} players' real Arabic names fit", not bad, bad)
check("a title's brackets go: «هاري كين (لاعب كرة قدم)»", n.pick("Harry Kane", "هاري كين (لاعب كرة قدم)") == "هاري كين")
check("other words in the place of a name do not", not any(n.pick(a, OTHER) for a, _ in REAL), [a for a, _ in REAL if n.pick(a, OTHER)])
check("…and the Arabic article's title takes their place", n.pick("Aleksandar Mitrović", OTHER, "ألكسندر ميتروفيتش") == "ألكسندر ميتروفيتش")
check("no name, or one in Latin letters: nothing", n.pick("Harry Kane", "", None) == "" and n.pick("Harry Kane", "Harry Kane") == "")

# ---- the top scorers' names: what is asked, what is taken
asked = []


def fake(url):
    q = dict(urllib.parse.parse_qsl(urllib.parse.urlparse(url).query))
    if "wikipedia" in url:   # a season article may link a player by an old title
        return json.dumps({"query": {"redirects": [{"from": "Taty Castellanos", "to": "Valentín Castellanos"}] if "Taty" in q["titles"] else []}})
    asked.append(q)
    if "normalize" in q and "|" in q["titles"]:
        return json.dumps({"error": {"code": "params-illegal"}})
    who = {"Aleksandar Mitrović": (OTHER, "ألكسندر ميتروفيتش"), "Harry Kane": ("هاري كين", ""), "Nobody Known": (OTHER, ""), "Valentín Castellanos": ("فالنتين كاستيلانوس", "")}
    return json.dumps({"entities": {f"Q{i}": {"labels": {"ar": {"value": who[t][0]}}, "sitelinks": {"enwiki": {"title": t}, **({"arwiki": {"title": who[t][1]}} if who[t][1] else {})}}
                                    for i, t in enumerate(q["titles"].split("|"))}})


got = h.ar_labels_of_titles(fake, ["Harry Kane", "Aleksandar Mitrović", "Nobody Known", "Taty Castellanos"])
check("the top scorers' names are asked in a way Wikidata answers, with the Arabic article's title", asked and all("normalize" not in q and "arwiki" in q["sitefilter"] for q in asked), asked)
check("…only names that fit are taken, and a player linked by an old title is found", got == {"Harry Kane": "هاري كين", "Aleksandar Mitrović": "ألكسندر ميتروفيتش", "Taty Castellanos": "فالنتين كاستيلانوس"}, got)
lab = h.labels(lambda url: json.dumps({"entities": {"Q1": {"labels": {"en": {"value": "Al-Hilal"}, "ar": {"value": "نادي الهلال"}}}, "Q2": {"labels": {"en": {"value": "Porto"}, "ar": {"value": OTHER + " هنا"}}}}}), ["Q1", "Q2"])
check("a champion's or a player's own label too", lab["Q1"]["ar"] == "الهلال" and lab["Q2"] == {"en": "Porto", "ar": ""}, lab)
items = [{"start": f"{y}-08-01", "end": f"{y + 1}-05-30", "ts": [("Q9" if y == 2020 else "Q8", 20)], "en": "", "ar": "", "q": f"Q{y}", "win": []} for y in (2020, 2021)]
two = h.scorers("1", items, None, {"Q9": {"en": "Mbaye Diagne", "ar": ""}, "Q8": {"en": "Mbaye Diagne", "ar": "مباي دياني"}}, {}, {})[0]["seasons"]
check("a player named in one season is named in the others", [e["top"][0]["ar"] for e in two.values()] == ["مباي دياني"] * 2, two)

# ---- the clubs
teams = {"1": {"en": "Porto", "leagues": [], "lookup": {}}, "2": {"en": "Braga", "leagues": [], "lookup": {}}, "3": {"en": "Académico de Viseu", "leagues": [], "lookup": {}}}
team_ids.curated, keep = (lambda: ({}, {team_ids.team_key("Académico de Viseu"): "أكاديميكو فيسيو"}, {})), team_ids.curated
team_ids.arabic_names(teams, {"1": ("نادي " + OTHER, "نادي بورتو"), "2": ("سبورتينغ براغا", ""), "3": ("أكادميكو دي بازو", "")}, {})
team_ids.curated = keep
check("a club's label that is not its name gives way to the article's title; ours comes before both",
      [t["ar"] for t in teams.values()] == ["بورتو", "سبورتينغ براغا", "أكاديميكو فيسيو"], [t["ar"] for t in teams.values()])
for what, latin, label, title, want in (
        ("a word added to the name", "Real Madrid", "ريال مدريد " + OTHER, "ريال مدريد", "ريال مدريد"), ("a word put in the name's place", "Real Madrid", OTHER + " مدريد", "ريال مدريد", "ريال مدريد"),
        ("Latin letters in it", "Chelsea FC", "تشيلسي FC", "تشيلسي", "تشيلسي"), ("a long Latin name", "Al-Ahly Sporting Club", "الأهلي", "", "الأهلي"),
        ("a name of one consonant", "Al-Ahly", "كلمة", "", ""), ("a country", "Saudi Arabia national football team", "السعودية", "المنتخب السعودي", "السعودية"),
        ("the word for its kind in Arabic", "Wydad AC", "الوداد الرياضي", "", "الوداد الرياضي"), ("a translation both give", "FAR Rabat", "الجيش الملكي", "الجيش الملكي", "الجيش الملكي"),
        ("nothing to compare", "Yahya", "عاهة", "", "")):
    check(f"a club: {what}", n.club(latin, label, title) == want, n.club(latin, label, title))
check("a man whose name has nothing to compare keeps his Latin one", n.pick("Hao", "هو") == "", n.pick("Hao", "هو"))
ours = json.loads((ROOT / "assets/shared/teams-ar.json").read_text(encoding="utf-8"))
check("«Académico de Viseu» (Wikidata: another town's name) and «Arouca» (Wikidata: a player called Arouca da Silva) are in our own list",
      ours.get("Académico de Viseu") == "أكاديميكو فيسيو" and ours.get("Arouca") == "أروكا", ours.get("Arouca"))
shown = json.loads((ROOT / "assets/shared/teams.json").read_text(encoding="utf-8"))
shown = shown if isinstance(shown, list) else shown["teams"]
far = [(t["en"], t["ar"]) for t in shown if t.get("arFrom") == "wikidata" and n.likeness(t["en"], t["ar"]) < 0.5]
check(f"every club name in the app that came from Wikidata ({sum(t.get('arFrom') == 'wikidata' for t in shown)}) says the club's name", not far and any(t.get("arFrom") == "wikidata" for t in shown), far)
print("\nall passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
