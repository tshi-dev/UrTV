#!/usr/bin/env python3
"""4.5 honours, offline (.github/tools/honours.py, docs/HONOURS-STUDY.md): reading a season article's infobox (the champion, the top scorer
and his goals, Arabic and English); a league's champions from the archive, Wikidata and Wikipedia, with a disagreement left out and a count
only when the list is complete; the top scorers only when the sources agree; a failed source keeps the published files; the workflow.

    python3 tests/honours_test.py
"""
import json
import re
import sys
import tempfile
from pathlib import Path
from types import SimpleNamespace

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / ".github/tools"))
import honours as h  # noqa: E402
h.PACE = 0   # offline: no pause between the fake answers
LEAGUE_LIST = h.LISTS.pop("4668")   # the made-up seasons below are read without it; it has its own check

failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


# ---- the infobox
AR = "{{معلومات موسم دوري\n| البطل = [[نادي الهلال|الهلال]] (اللقب الـ19)\n| مجموع الأهداف = 840\n| هداف الدوري = {{رمز علم|البرتغال}} [[كريستيانو رونالدو]]<br>{{صغير|(35 هدف – قياسيّ)}}\n}}"
EN = "{{Infobox football league season\n| champions = [[Al Hilal SFC|Al-Hilal]]\n| league topscorer = [[Cristiano Ronaldo]]<br>(35 goals)\n| goals = 840\n}}"
check("ar: «هداف الدوري» read (not «مجموع الأهداف»): the player and 35 goals", h.scorer_value(h.field(AR, h.SCORER_FIELD["ar"])[1]) == {"names": [("كريستيانو رونالدو", "كريستيانو رونالدو")], "goals": 35},
      h.scorer_value(h.field(AR, h.SCORER_FIELD["ar"])[1]))
check("en: «league topscorer»: the player and 35 goals", h.scorer_value(h.field(EN, h.SCORER_FIELD["en"])[1]) == {"names": [("Cristiano Ronaldo", "Cristiano Ronaldo")], "goals": 35})
check("the champion: the link's text, ar and en", h.champion_value(h.field(AR, h.CHAMP_FIELD["ar"])[1]) == "الهلال" and h.champion_value(h.field(EN, h.CHAMP_FIELD["en"])[1]) == "Al-Hilal")
shared = "| league topscorer = {{flagicon|EGY}} [[Mohamed Salah]]<br>{{flagicon|KOR}} [[Son Heung-min]]<br>(23 goals each)"
check("a shared top scorer: both players, one goal count", h.scorer_value(h.field(shared, h.SCORER_FIELD["en"])[1]) == {"names": [("Mohamed Salah", "Mohamed Salah"), ("Son Heung-min", "Son Heung-min")], "goals": 23})
ucl = "| top_goal_scorer = {{nowrap|[[Erling Haaland]] ([[Manchester City F.C.|Manchester City]])}}<br>12 goals"
check("a club in brackets after the player is not a player (UCL's infobox)", h.scorer_value(h.field(ucl, h.SCORER_FIELD["en"])[1]) == {"names": [("Erling Haaland", "Erling Haaland")], "goals": 12})
check("two goal counts in one field: not plain, nothing said", h.scorer_value("[[A]] (20 goals)<br>[[B]] (16 goals)") is None)
check("no player linked: nothing said (an unlinked text is not trusted)", h.scorer_value("Kodjo Laba (28 goals)") is None)
check("an infobox on one line («| champions = | relegated = …»): an empty champion stays empty, never the next field",
      h.field("{{Infobox | champions = | relegated = [[Al-Hazem]] }}", h.CHAMP_FIELD["en"]) == (None, "")
      and h.champion_value("| relegated =") == "")
check("the club's Arabic label without «نادي»", h.ar_club("نادي الهلال") == "الهلال" and h.ar_club("النادي الأهلي") == "الأهلي")

# ---- season keys
check("a season over two years: the archive's key", h.season_key("2023-08-11", "2024-05-27", {"2023-2024"}) == "2023-2024")
check("AFC 2022 (April to February): the archive's «2022»", h.season_key("2022-04-15", "2023-02-26", {"2022", "2023"}) == "2022")
check("MLS (a calendar year): «2024»", h.season_key("2024-02-21", "2024-12-07", set()) == "2024")
check("an old season the archive does not keep: «1977-1978»", h.season_key("1977-09-01", "1978-05-01", {"2025-2026"}) == "1977-1978")

check("an item with no start date: its English title says the season («2008–09 …», «1977–1978 …», «1977 …»), a title that names none gives none",
      h.dates_of_title("2008–09 Süper Lig") == ("2008-08-01", "2009-05-31") and h.dates_of_title("1999–2000 Saudi Premier League") == ("1999-08-01", "2000-05-31")
      and h.dates_of_title("Saudi Premier League 1977–1978") == ("1977-08-01", "1978-05-31") and h.dates_of_title("1977 Copa del Rey") == ("1977-03-01", "1977-11-30")
      and h.dates_of_title("Süper Lig") == ("", "") and h.dates_of_title("2008–11 something") == ("", ""))
ENT = {"Q8": {"claims": {"P3450": [{"mainsnak": {"snaktype": "value", "datavalue": {"value": {"id": "Q485568"}}}, "rank": "normal"}]},
              "sitelinks": {"enwiki": {"title": "2008–09 Süper Lig"}}, "labels": {}}}
check("…and the season items read that way (Wikidata dates only a few of the Süper Lig's 69)", h.seasons_from_entities(ENT, {"Q8": "4339"})[0]["start"] == "2008-08-01")

# ---- champions
def item(q, start, end, win=(), ts=(), ar="", en=""):
    return {"q": q, "lg": "4668", "start": start, "end": end, "win": list(win), "ts": list(ts), "ar": ar, "en": en}
LAB = {"QH": {"en": "Al Hilal SFC", "ar": "الهلال"}, "QN": {"en": "Al-Nassr", "ar": "النصر"}, "QI": {"en": "Al Ittihad FC", "ar": "الاتحاد"},
       "QR": {"en": "Cristiano Ronaldo", "ar": "كريستيانو رونالدو"}}
ARCH = {"seasons": ["2026-2027", "2025-2026", "2024-2025"], "champs": [
    {"s": "2025-2026", "id": "136014", "n": "Al-Nassr", "ar": "النصر", "pts": 86, "gap": 2, "vs": "136013", "var": "الهلال"},
    {"s": "2024-2025", "id": "136015", "n": "Al Ittihad", "ar": "الاتحاد", "pts": 83, "gap": 8, "vs": "136013", "var": "الهلال"}]}
NAMES = {"136013": ("Al-Hilal", "الهلال"), "136014": ("Al-Nassr", "النصر"), "136015": ("Al Ittihad", "الاتحاد")}
items = [item("Q21", "2021-08-01", "2022-05-30", ["QH"]), item("Q22", "2022-08-01", "2023-05-30", ["QI"]), item("Q23", "2023-08-01", "2024-05-30", ["QH"]),
         item("Q24", "2024-08-01", "2025-05-30", [], en="2024–25 Saudi Pro League"), item("Q25", "2025-08-01", "2026-05-30", ["QN"])]
WP = {"en": {"2024–25 Saudi Pro League": EN.replace("Al Hilal SFC|Al-Hilal", "Al-Ittihad Club|Al-Ittihad")}, "ar": {}}
body, rep = h.champions("4668", items, ARCH, LAB, WP, NAMES)
got = [(r["s"], r.get("id"), r["ar"], r["src"]) for r in body["seasons"]]
check("champions: newest first; the archive and Wikidata agree (both), Wikipedia fills a season Wikidata has no winner of; ids and Arabic names",
      got == [("2025-2026", "136014", "النصر", "archive+wikidata"), ("2024-2025", "136015", "الاتحاد", "archive+wikipedia"),
              ("2023-2024", "136013", "الهلال", "wikidata"), ("2022-2023", "136015", "الاتحاد", "wikidata"), ("2021-2022", "136013", "الهلال", "wikidata")], got)
check("…the archive's points and margin carried on its seasons", body["seasons"][0].get("pts") == 86 and body["seasons"][0].get("gap") == 2)
check("…a season named from Wikipedia carries its article's address", body["seasons"][1].get("url") == ["https://en.wikipedia.org/wiki/2024%E2%80%9325_Saudi_Pro_League"], body["seasons"][1])
check("…every season named, no gap: complete, and each club's count", body["complete"] and body["titles"] == {"136014": 1, "136015": 2, "136013": 2} and not rep, (body.get("titles"), rep))
bad = items[:-1] + [item("Q25", "2025-08-01", "2026-05-30", ["QH"])]
body2, rep2 = h.champions("4668", bad, ARCH, LAB, WP, NAMES)
check("a disagreement (archive: Al-Nassr, Wikidata: Al-Hilal): the season left out, in the report; not complete, no count",
      "2025-2026" not in [r["s"] for r in body2["seasons"]] and rep2 and rep2[0]["why"] == "sources disagree" and not body2["complete"] and "titles" not in body2, rep2)
check("…and the file says it held that season, so the page does not put the archive's champion back", body2.get("held") == ["2025-2026"], body2.get("held"))
gap = [x for x in items if x["q"] != "Q22"]
body3, rep3 = h.champions("4668", gap, {"seasons": [], "champs": []}, LAB, WP, NAMES)
check("a season missing (no item for 2022-23): not complete, no count", not body3["complete"] and "titles" not in body3 and any(r["why"] == "a gap in the seasons" for r in rep3), rep3)
nowin = items[:3] + [item("Q24", "2024-08-01", "2025-05-30", [])]
body4, rep4 = h.champions("4668", nowin, {"seasons": [], "champs": []}, LAB, {"en": {}, "ar": {}}, NAMES)
undated = items + [item("Q00", "", "")]
body5, rep5 = h.champions("4668", undated, ARCH, LAB, WP, NAMES)
check("an item no date or title places: in the report, and the list is not complete (no count)", not body5["complete"] and "titles" not in body5
      and any(r["why"] == "a season item with no date" for r in rep5), rep5)
dup = items + [item("Q26b", "2025-08-02", "2026-05-30", ["QN"])]
body6, rep6 = h.champions("4668", dup, ARCH, LAB, WP, NAMES)
check("two items for one season: the first kept, in the report, not complete", not body6["complete"] and any(r["why"] == "two Wikidata items for one season" for r in rep6), rep6)
check("an old season no source names: not complete", not body4["complete"] and any(r["why"] == "no source names a champion" for r in rep4), rep4)

under = items + [item("Q27", "2026-08-01", "2027-05-30", [], en="2026–27 Saudi Pro League")]
WPU = {"en": dict(WP["en"], **{"2026–27 Saudi Pro League": EN}), "ar": {}}
body7, _ = h.champions("4668", under, ARCH, LAB, WPU, NAMES)
check("the season under way: its article's infobox never names a champion (run 1 named «relegated =» for 2026-27)", "2026-2027" not in [r["s"] for r in body7["seasons"]],
      [r["s"] for r in body7["seasons"]][:3])

# ---- R-970: which season an item is, who won it, and an answer that is none
def ent(title, start="", end="", win=()):
    t = lambda v: [{"mainsnak": {"snaktype": "value", "datavalue": {"value": {"time": "+" + v + "T00:00:00Z"}}}, "rank": "normal"}] if v else []
    return {"claims": {"P3450": [{"mainsnak": {"snaktype": "value", "datavalue": {"value": {"id": "Q255633"}}}, "rank": "normal"}], "P580": t(start), "P582": t(end),
                       "P1346": [{"mainsnak": {"snaktype": "value", "datavalue": {"value": {"id": w}}}, "rank": "normal"} for w in win]}, "sitelinks": {"enwiki": {"title": title}}, "labels": {}}


ENTS = {"Q1": ent("2008–09 Saudi Pro League", "2008-09-13", "2009-04-12", ["QI"]), "Q2": ent("2009–10 Saudi Pro League", "2009-00-00", "2010-00-00", ["QH"]),
        "Q3": ent("2010–11 Saudi Pro League", "2010-08-14", "2010-08-23", ["QH"]), "Q4": ent("2010–11 Saudi Pro League knockout phase", "2011-02-01", "2011-05-01", ["QI"])}
its = h.seasons_from_entities(ENTS, {q: "4668" for q in ENTS})
bt, rt = h.champions("4668", its, {"seasons": [], "champs": []}, LAB, {"en": {}, "ar": {}}, NAMES)
check("the season an item's title says, not a date with only a year (2009-10 stood under 2008-09) nor one with a wrong end (2013 for 2013-14); a part of a season is not one",
      [(r["s"], r["ar"]) for r in bt["seasons"]] == [("2010-2011", "الهلال"), ("2009-2010", "الهلال"), ("2008-2009", "الاتحاد")] and not rt, ([(r["s"], r["ar"]) for r in bt["seasons"]], rt))
LABP = dict(LAB, QP1={"en": "Paris Saint-Germain FC", "ar": "باريس سان جيرمان"}, QP2={"en": "Paris Saint-Germain Football", "ar": ""})
two = [item("Q25", "2025-08-01", "2026-05-30", ["QP1", "QP2"])]
b2, _ = h.champions("4334", two, None, LABP, {"en": {}, "ar": {}}, {})
check("two winners that are one club: that club", [r["ar"] for r in b2["seasons"]] == ["باريس سان جيرمان"], b2["seasons"])
b2, r2 = h.champions("4668", [item("Q25", "2025-08-01", "2026-05-30", ["QH", "QI"])], None, LAB, {"en": {}, "ar": {}}, NAMES)
check("…two different clubs: nobody", not b2["seasons"] and r2[0]["why"] == "no source names a champion", (b2["seasons"], r2))
other = [item("Q15", "2015-08-01", "2016-05-30", ["QH"]), item("Q16x", "2016-01-10", "2016-04-01", ["QI"]), item("Q16", "2016-08-01", "2017-05-30", ["QH"])]
b2, r2 = h.champions("4344", other, None, LAB, {"en": {}, "ar": {}}, NAMES)
check("a year between two seasons («2016» of Brazil's Primeira Liga in Portugal's): out, said in the report", [r["s"] for r in b2["seasons"]] == ["2016-2017", "2015-2016"] and any(r["why"] == "a year between two seasons" for r in r2), (b2["seasons"], r2))
stop = [item("Q18", "2018-08-01", "2019-05-30", ["QH"]), item("Q19", "2019-08-01", "2020-05-30", [], en="E19", ar="A19"), item("Q20", "2020-08-01", "2021-05-30", ["QI"])]
b2, r2 = h.champions("4668", stop, {"seasons": ["2021-2022"], "champs": []}, LAB, {"en": {"E19": "{{x\n| champions = No title awarded\n}}"}, "ar": {"A19": "{{x\n| البطل = تم إلغاء الدوري\n}}"}}, NAMES)
check("a season stopped with no title: no row with those words, and the list is whole without it", [r["s"] for r in b2["seasons"]] == ["2020-2021", "2018-2019"] and b2["complete"] and b2["titles"] == {"136013": 1, "136015": 1}, (b2, r2))
b2, r2 = h.champions("4668", stop, {"seasons": ["2021-2022"], "champs": []}, LAB, {"en": {"E19": "{{x\n| champions = Abandoned, no title awarded\n}}"}, "ar": {"A19": "{{x\n| البطل = [[نادي الهلال|الهلال]]\n}}"}}, NAMES)
check("one article says no title was given, the other names who led: nobody is said to be champion, the season is held and the list is not whole",
      [r["s"] for r in b2["seasons"]] == ["2020-2021", "2018-2019"] and not b2["complete"] and b2.get("held") == ["2019-2020"], (b2, r2))
b2, r2 = h.champions("4668", stop, {"seasons": ["2021-2022"], "champs": []}, LAB, {"en": {"E19": "{{x\n| champions = [[Al-Riyadh SC|Al-Riyadh]]\n}}"}, "ar": {"A19": "{{x\n| البطل = -\n}}"}}, NAMES)
check("an infobox nobody filled says nothing against the other article; a champion only an English article names has our own Arabic name",
      [(r["s"], r["ar"]) for r in b2["seasons"]][1] == ("2019-2020", "الرياض") and b2["complete"], (b2, r2))
half = [item("Q20", "2020-08-01", "2021-05-30", [], en="E20", ar="A20")]
b2, r2 = h.champions("4668", half, None, LAB, {"en": {"E20": "{{x\n| champions = [[Al Hilal SFC|Al-Hilal]]\n}}"}, "ar": {"A20": "{{x\n| البطل = [[نادي الاتحاد|الاتحاد]]\n}}"}}, NAMES)
check("the English article names one club and the Arabic one another: left out, held", not b2["seasons"] and b2.get("held") == ["2020-2021"], (b2, r2))
alias = {"seasons": ["2024-2025"], "champs": [{"s": "2024-2025", "id": "7", "n": "Sporting CP", "ar": "سبورتينغ"}]}
b2, r2 = h.champions("4344", [item("Q24", "2024-08-01", "2025-05-30", ["QS"])], alias, {"QS": {"en": "Sporting CP", "ar": "لشبونة"}}, {"en": {}, "ar": {}}, {"7": ("Sporting CP", "سبورتينغ")})
check("one club in English under two Arabic names is no disagreement", [r["ar"] for r in b2["seasons"]] == ["سبورتينغ"], (b2, r2))
busy = iter([b'{"error": {"code": "cirrussearch-too-busy-error"}}', b'{"query": {"search": []}}'])
ok = h.ask(lambda u: next(busy), "x")
try:
    h.ask(lambda u: b'{"error": {"code": "cirrussearch-too-busy-error"}}', "x")
    gave = "read as an answer"
except OSError:
    gave = "raised"
check("«Search is currently too busy» is asked again, and never read as «no seasons» (a league lost its history)", ok == {"query": {"search": []}} and gave == "raised", (ok, gave))

tmpi = Path(tempfile.mkdtemp())
(tmpi / "index.json").write_text(json.dumps({"teams": {"136014": {"en": "Al-Nassr", "ar": "النصر", "leagues": ["4668"]}, "900": {"en": "Other", "ar": "آخر", "leagues": ["4328"]}}}))
check("the clubs' names from the archive's index, this league's only (urtv-data has no sports/ files yet: run 1 had no ids)",
      h.archive_names(tmpi, "4668") == {"136014": ("Al-Nassr", "النصر")})

RM = {"1": ("Real Madrid", "ريال مدريد"), "2": ("Real Betis", "ريال بيتيس"), "3": ("Real Sociedad", "ريال سوسيداد"), "4": ("Barcelona", "برشلونة")}
check("a champion's club: the best match, not any shared word («Real Madrid Club de Fútbol» is Real Madrid, not Betis or Sociedad)",
      h.unique_id(["Real Madrid Club de Fútbol"], RM) == "1" and h.unique_id(["FC Barcelona"], RM) == "4" and h.unique_id(["Real"], RM) is None)
LABX = dict(LAB, QX={"en": "Al-Hilal Club", "ar": ""})
NAMESX = dict(NAMES, **{"999": ("Hilal", "")})   # two clubs called Hilal: the 2020-21 champion «Al-Hilal Club» is not surely 136013
itemsx = [item("Q20", "2020-08-01", "2021-05-30", ["QX"])] + items
bx, _ = h.champions("4668", itemsx, ARCH, LABX, WP, NAMESX)
check("a complete list with a champion whose club is not sure: the clubs it could be lose their count (never a count too low), the others keep it",
      bx["complete"] and "136013" not in bx["titles"] and "999" not in bx["titles"] and bx["titles"].get("136015") == 2, (bx["complete"], bx.get("titles")))

# ---- 4.4 R-957: a champion's club, the whole lists, titles taken away
check("a champion's id by its exact Arabic name when its Latin one is not ours, only when one club alone has it; a name known by hand",
      h.club_id(["Paris Saint-Germain FC"], ["باريس سان جيرمان"], {"1": ("Paris SG", "باريس سان جيرمان"), "2": ("Paris FC", "باريس إف سي")}) == "1"
      and h.club_id(["X"], ["الأهلي"], {"1": ("A", "الأهلي"), "2": ("B", "الأهلي")}) is None and h.club_id(["Olympique Lyonnais"], ["أولمبيك ليون"], {}) == "133713"
      and h.club_id(["France men's national football team"], ["منتخب فرنسا لكرة القدم"], {"9": ("France", "فرنسا")}) == "9")
for w in ("لم يُحدد بعد", "أُلغيت البطولة"):
    b2, _ = h.champions("4668", [item("Q20", "2020-08-01", "2021-05-30", [], ar="A20")], None, LAB, {"en": {}, "ar": {"A20": "{{x\n| البطل = " + w + "\n}}"}}, NAMES)
    check("«" + w + "» is no champion", not b2["seasons"], b2["seasons"])
check("an infobox's club written by hand («champions_other»: the Asian champions of 2019)", h.champion_value(h.field("{{x\n| champions_other = [[Al Hilal SFC|Al-Hilal]]\n}}", h.CHAMP_FIELD["en"])[1]) == "Al-Hilal")
b2, r2 = h.champions("4332", [dict(item("Q04", "2004-08-01", "2005-05-30", ["QH"]), lg="4332"), dict(item("Q05", "2005-08-01", "2006-05-30", ["QI"]), lg="4332")], None, LAB, {"en": {}, "ar": {}}, NAMES)
check("a title taken away and given to no one is no one's", [r["s"] for r in b2["seasons"]] == ["2005-2006"] and r2[0]["why"] == "the title was taken away", (b2, r2))
b2, r2 = h.champions("4490", [dict(item("Q1", "2020-09-01", "2021-10-10", ["QH"]), lg="4490"), dict(item("Q2", "2021-10-06", "2021-10-10", ["QH"]), lg="4490")], None, LAB, {"en": {}, "ar": {}}, NAMES)
check("one cup under its season and under the year of its last games counts once", [r["s"] for r in b2["seasons"]] == ["2020-2021"], (b2, r2))
real = {"4335": [("QR1", "1")], "4346": [("QR1", None)]}
LABR = {"QR1": {"en": "Real Madrid Club de Fútbol", "ar": "ريال مدريد"}, "QG": {"en": "LA Galaxy", "ar": "لوس أنجلوس جالاكسي"}}
ri = [dict(item("QA", "2011-08-01", "2012-05-30", ["QR1"]), lg="4335"), dict(item("QB", "2011-03-01", "2011-11-30", ["QR1"]), lg="4346"), dict(item("QC", "2012-03-01", "2012-11-30", ["QG"]), lg="4346")]
_, lands = h.ids_by_item(ri, LABR, {"4335": {"1": ("Real Madrid", "ريال مدريد")}, "4346": {"2": ("LA Galaxy", "لوس أنجلوس جالاكسي")}})
check("a champion of another land (Real Madrid as America's of 2011) is a wrong item", [h.stranger(x, lands) for x in ri] == [False, True, False], lands)
import collections  # noqa: E402
import datetime  # noqa: E402
KING = {k: v for k, v in h.archive_names(Path("/nowhere"), "5649").items()}
b2, r2 = h.champions("5649", [dict(item("QK", "2022-08-01", "2023-05-12", []), lg="5649"), dict(item("QW", "2017-01-01", "2017-05-18", ["QI"]), lg="5649")], None, LAB, {"en": {}, "ar": {}}, KING)
n = collections.Counter(r["ar"] for r in b2["seasons"])
check("the King's Cup whole, from its list: 38 finals since 1966, Al-Hilal 10, Al-Ahli 8, Al-Ittihad 6, Al-Nassr 5, over an item that names another club; every one with its club's id",
      len(b2["seasons"]) == 38 and b2["first"] == "1966" and [n[x] for x in ("الهلال", "الأهلي", "الاتحاد", "النصر", "الشباب")] == [10, 8, 6, 5, 3] and all(r.get("id") for r in b2["seasons"])
      and b2["complete"] == (datetime.date.today().year <= 2027) and any(r["why"] == "the whole list names another club" for r in r2), (len(b2["seasons"]), n, b2["complete"], r2))
h.LISTS["4668"] = LEAGUE_LIST
b2, r2 = h.champions("4668", [dict(item("Q25", "2025-08-01", "2026-05-30", ["QN"]), lg="4668")], ARCH, LAB, {"en": {}, "ar": {}}, h.archive_names(Path("/nowhere"), "4668"))
n = collections.Counter(r["ar"] for r in b2["seasons"])
check("the Saudi league whole since 1957, as the federation documented it in 2025: Al-Hilal 21, Al-Ittihad 14, Al-Nassr 11, Al-Ahli 9, Al-Shabab 6; our own season keeps its points",
      b2["first"] == "1957-1958" and [n[x] for x in ("الهلال", "الاتحاد", "النصر", "الأهلي", "الشباب", "الاتفاق")] == [21, 14, 11, 9, 6, 2]
      and b2["titles"]["136013"] == 21, (b2["first"], n, b2.get("titles"), r2))
h.LISTS.pop("4668")
b2, _ = h.champions("5650", [], None, LAB, {"en": {}, "ar": {}}, {})
check("the Super Cup's winners since 2013, 2017 not played", len(b2["seasons"]) == 13 and b2["seasons"][0]["ar"] == "النصر" and b2["titles"]["136013"] == 5, b2)

# ---- scorers
SI = [item("Q23", "2023-08-01", "2024-05-30", ar="الدوري 2023–24", en="2023–24 Saudi Pro League"),
      item("Q24", "2024-08-01", "2025-05-30", ts=[("QR", 25)], en="2024–25 Saudi Pro League", ar="الدوري 2024–25")]
WPS = {"ar": {"الدوري 2023–24": AR, "الدوري 2024–25": AR.replace("35 هدف", "20 هدف")},
       "en": {"2023–24 Saudi Pro League": EN, "2024–25 Saudi Pro League": EN.replace("35 goals", "25 goals")}}
sb, srep = h.scorers("4668", SI, ARCH, LAB, WPS, {"Cristiano Ronaldo": "كريستيانو رونالدو"})
s23 = sb["seasons"].get("2023-2024")
check("scorers: ar and en agree (one player, 35): published, the Arabic name, the goals, both articles as its source",
      s23 and s23["top"] == [{"en": "Cristiano Ronaldo", "ar": "كريستيانو رونالدو", "goals": 35}] and len(s23["src"]) == 2 and sb["lic"] == "CC BY-SA 4.0", s23)
check("scorers: ar says 20, en and Wikidata 25: left out, in the report (UAE 2024-25's case)", "2024-2025" not in sb["seasons"] and srep and srep[0]["why"] == "scorer sources disagree", srep)
one = [item("Q26", "2025-08-01", "2026-05-30", en="2025–26 Saudi Pro League"), item("Q27", "2026-08-01", "2027-05-30", en="2026–27 Saudi Pro League")]
sb2, _ = h.scorers("4668", one, ARCH, LAB, {"en": {"2025–26 Saudi Pro League": EN.replace("35 goals", "33 goals").replace("Cristiano Ronaldo", "Julián Quiñones"),
                                                   "2026–27 Saudi Pro League": EN.replace("35 goals", "9 goals")}, "ar": {}}, {})
check("one source with a plain field: published (the Latin name when no Arabic is known)", sb2["seasons"].get("2025-2026", {}).get("top") == [{"en": "Julián Quiñones", "ar": "", "goals": 33}], sb2)
check("the season under way has no top scorer yet (an infobox's «so far» would be a week old)", "2026-2027" not in sb2["seasons"], list(sb2["seasons"]))
# 4.4 a top scorer's club («team»), for the club page's «هدّاف الدوري»: only from the English article's link after the player, and only when it
# is exactly one club of that season's table in our archive; anything less: no team (never guessed)
check("scorer_club: the link in the brackets after the player", h.scorer_club(ucl.split("=", 1)[1]) == [("Manchester City F.C.", "Manchester City")]
      and h.scorer_club("[[Cristiano Ronaldo]]<br>(35 goals)") == [])
ENC = EN.replace("[[Cristiano Ronaldo]]<br>(35 goals)", "[[Cristiano Ronaldo]] ([[Al Nassr FC|Al-Nassr]])<br>35 goals")
POOL = {"136013": ("Al-Hilal", "الهلال"), "136014": ("Al-Nassr", "النصر"), "136015": ("Al-Ittihad", "الاتحاد")}
sc3, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": ENC}, "ar": {}}, {}, POOL, {"2023-2024": set(POOL)})
check("scorers: the club after the player, one club of that season's table: its id as «team»", sc3["seasons"]["2023-2024"]["top"][0].get("team") == "136014", sc3["seasons"])
sc4, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": ENC}, "ar": {}}, {}, POOL, {"2023-2024": {"136013", "136015"}})
sc5, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": EN}, "ar": {}}, {}, POOL, {"2023-2024": set(POOL)})
sc6, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": ENC}, "ar": {}}, {}, POOL, {})
check("scorers: no team when the club is not in that season's table, when the article names no club, or when the archive has no table of the season",
      all("team" not in x["seasons"]["2023-2024"]["top"][0] for x in (sc4, sc5, sc6)), [x["seasons"]["2023-2024"]["top"] for x in (sc4, sc5, sc6)])
shr = EN.replace("[[Cristiano Ronaldo]]<br>(35 goals)", "[[A B]] ([[Al Nassr FC|Al-Nassr]])<br>[[C D]] ([[Al Hilal SFC|Al-Hilal]])<br>35 goals each")
sc7, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": shr}, "ar": {}}, {}, POOL, {"2023-2024": set(POOL)})
check("scorers: a shared top scorer gets no team (which club is whose is not said surely)", all("team" not in t for t in (sc7["seasons"].get("2023-2024") or {"top": []})["top"]), sc7["seasons"])

# ---- a run: Wikidata does not answer -> nothing written; it answers -> the files, the licence, a league with nothing keeps its last file
tmp = Path(tempfile.mkdtemp())
(tmp / "archive/sports").mkdir(parents=True)
(tmp / "archive/sports/4668.json").write_text(json.dumps(dict(ARCH, table=[{"id": k, "n": v[0], "ar": v[1]} for k, v in NAMES.items()])))
(tmp / "prev/champions").mkdir(parents=True)
(tmp / "prev/champions/4328.json").write_text('{"v":1,"id":"4328","complete":false,"seasons":[{"s":"2025-2026","en":"Arsenal"}],"updated":"old"}')
args = SimpleNamespace(archive=str(tmp / "archive"), prev=str(tmp / "prev"), out=str(tmp / "out"))
def down(url):
    raise OSError("no network")
check("Wikidata does not answer: the run stops, nothing written (the published files stay)", h.run(args, down) == 1 and not (tmp / "out").exists())
def snak(v):
    return {"mainsnak": {"snaktype": "value", "datavalue": {"value": v}}, "rank": "normal"}
ENTS = {"Q25": {"claims": {"P3450": [snak({"id": "Q255633"})], "P580": [snak({"time": "+2025-08-01T00:00:00Z"})], "P582": [snak({"time": "+2026-05-30T00:00:00Z"})],
                           "P1346": [snak({"id": "Q1001"})]}, "sitelinks": {}},
        "Q20": {"claims": {"P3450": [snak({"id": "Q255633"})], "P580": [snak({"time": "+2024-08-01T00:00:00Z"})],
                           "P1346": [{"mainsnak": {"snaktype": "somevalue"}, "rank": "normal"}]}, "sitelinks": {}},
        "Q99": {"claims": {"P3450": [snak({"id": "Q9448"})]}, "sitelinks": {}}}   # found by the search, but of another league: not this one
asked = []
def net(url):
    asked.append(url)
    if "list=search" in url:
        return json.dumps({"query": {"search": [{"title": "Q25"}, {"title": "Q20"}, {"title": "Q99"}] if "Q255633" in url else []}}).encode()
    if "wbgetentities" in url and "claims" in url:
        return json.dumps({"entities": {q: e for q, e in ENTS.items() if q in url}}).encode()
    if "wbgetentities" in url:
        return json.dumps({"entities": {"Q1001": {"labels": {"en": {"value": "Al-Nassr"}, "ar": {"value": "نادي النصر"}}}}}).encode()
    return b'{"query":{"pages":[]}}'
check("a run with answers: 0", h.run(args, net) == 0)
c = json.loads((tmp / "out/champions/4668.json").read_text())
check("…champions/4668.json: the archive's two seasons, 2025-26 confirmed by Wikidata; an «unknown value» winner is no one",
      [(r["s"], r["src"]) for r in c["seasons"]] == [("2025-2026", "archive+wikidata"), ("2024-2025", "archive")] and c["updated"], c)
check("…the archive's seasons alone are not a complete history (nothing older): no count", not c["complete"] and "titles" not in c, c)
check("…a league with nothing new keeps its last file", json.loads((tmp / "out/champions/4328.json").read_text())["seasons"][0]["en"] == "Arsenal")
lic = (tmp / "out/LICENSE.md").read_text()
check("…LICENSE.md: scorers CC BY-SA 4.0, champions CC BY 4.0 with Wikidata CC0", "CC BY-SA 4.0" in lic and "CC BY 4.0" in lic and "CC0" in lic)
check("…report.json written", "left_out" in json.loads((tmp / "out/report.json").read_text()))
check("…Wikidata through its API, never the query service (it refuses a busy client for many minutes)", not any("query.wikidata.org" in u for u in asked) and any("haswbstatement" in u for u in asked))
check("…a user agent that names the project, as Wikimedia asks", "github.com/tshi-dev/UrTV" in h.UA)

# ---- R-1013
NM = {"136404": ("Raja Casablanca", "الرجاء"), "136403": ("FAR Rabat", "الجيش الملكي"), "136402": ("Wydad AC", "الوداد")}
two = lambda en, ar: {"en": {"E": "{{x\n| champions = [[%s]]\n}}" % en}, "ar": {"A": "{{x\n| البطل = [[%s]]\n}}" % ar}}
raja = [item("Q1", "2023-08-01", "2024-05-30", [], en="E", ar="A")]
b3, _ = h.champions("4520", raja, {"seasons": ["2023-2024"], "champs": [{"s": "2023-2024", "id": "136404", "n": "Raja Casablanca", "ar": "الرجاء"}]}, LAB, two("Raja CA", "الجيش الملكي"), NM)
check("R-1013: the results and the English article agree: the Arabic article's champion of last year does not take the title away", [(r["s"], r["id"], r["ar"]) for r in b3["seasons"]] == [("2023-2024", "136404", "الرجاء")], b3)
b3, _ = h.champions("4520", [item("Q1", "2020-08-01", "2021-05-30", [], en="E", ar="A")], None, LAB, two("Wydad AC", "الرجاء الرياضي"), NM)
check("R-1013: a season settled by hand says its club", [(r["s"], r["id"], r["ar"]) for r in b3["seasons"]] == [("2020-2021", "136402", "الوداد")], b3)
sc8, _ = h.scorers("4668", [SI[0]], ARCH, LAB, {"en": {"2023–24 Saudi Pro League": EN.replace("Cristiano Ronaldo", "Mbaye Diagne")}, "ar": {}}, {}, {}, {})
check("R-1013: a top scorer whose Arabic name no source has gets it from our small list", [x["ar"] for e in sc8["seasons"].values() for x in e["top"]] == ["مباي دياني"], sc8)

# ---- R-1015
h.LISTS["4668"] = LEAGUE_LIST
wl = LEAGUE_LIST; s0 = next(iter(wl["seasons"])); y0 = int(s0[:4])
b4, r4 = h.champions("4668", [item("Q1", f"{y0}-08-01", f"{y0 + 1}-05-30", [], en="E", ar="A")], None, LAB, two(wl["seasons"][s0][0], "نادي آخر"), NAMES)
check("R-1015: the whole list names the champion, one article with another club does not hold that season", s0 in [r["s"] for r in b4["seasons"]] and s0 not in (b4.get("held") or []), (s0, b4.get("held")))
h.LISTS.pop("4668")
got4, lands4 = h.ids_by_item([{"lg": "4346", "win": ["QF"]}], {"QF": {"en": "Olympique Lyonnais", "ar": ""}}, {"4346": {"1": ("Miami", "ميامي")}})
check("R-1015: a name known everywhere says no land", got4 == {"QF": "133713"} and not lands4, (got4, lands4))

# ---- the workflow
wf = (ROOT / ".github/workflows/honours.yml").read_text(encoding="utf-8")
check("the workflow: weekly, by hand, its actions pinned to a commit", "schedule:" in wf and "workflow_dispatch" in wf
      and all(re.search(r"@[0-9a-f]{40}\b", line) for line in wf.splitlines() if "uses:" in line))
check("…reads urtv-data's archive first, data-archive else; pushes only data-honours, only when it changed",
      wf.index("urtv-data") < wf.index("origin data-archive") and "data-honours" in wf and "already the same" in wf and "git push" in wf and wf.count("git push") == 1)
sys.exit(1 if failed else 0)
