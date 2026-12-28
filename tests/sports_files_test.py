#!/usr/bin/env python3
"""4.4 «الرياضة»: the sports cards' files (.github/tools/sports_files.py), offline: sports/<league>.json from the archive's store (the table
computed from the season's finished games, each club's last 5, the last 2 days, the next 7, a cup's knockout rounds; 4.5 its seasons and
champions, and each past season's own file), written by every archive build; f1/next.json from Jolpica-F1's answer, asked at most once a day, a failure keeps the last file; the workflow step.
Run: python3 tests/sports_files_test.py"""
import datetime as dt
import importlib.util
import json
import sys
import tempfile
from pathlib import Path
from types import SimpleNamespace

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / ".github/tools"))
spec = importlib.util.spec_from_file_location("match_archive", ROOT / ".github/tools/match_archive.py")
ma = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ma)
import sports_files as sf   # noqa: E402
failed = 0


def _raises(f):
    try:
        f()
    except ValueError:
        return True
    return False


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


now = dt.datetime.now(dt.timezone.utc).replace(microsecond=0)
ts = lambda d, h=15: (now + dt.timedelta(days=d)).replace(hour=h, minute=0, second=0).strftime("%Y-%m-%dT%H:%M:%S")
def ev(i, h, a, when, hs=None, as_=None, st="NS", lg="4668", r="1"):
    return {"idEvent": i, "idLeague": lg, "idHomeTeam": h, "idAwayTeam": a, "strHomeTeam": "T" + h, "strAwayTeam": "T" + a, "intHomeScore": hs,
            "intAwayScore": as_, "strStatus": st, "strTimestamp": when, "strSeason": "2026-2027", "strSport": "Soccer", "intRound": r, "strPostponed": "no"}
games = [ev("1", "10", "20", ts(-20), "2", "0", "FT"), ev("2", "30", "10", ts(-13), "1", "1", "FT"), ev("3", "20", "30", ts(-6), "0", "3", "FT"),
         ev("4", "10", "30", ts(-1), "3", "1", "FT"), ev("5", "20", "10", ts(2)), ev("6", "30", "20", ts(9), r="16"), ev("6b", "20", "30", ts(30), r="32"), ev("7", "10", "20", ts(-3), "1", "0", "FT", r="11")]
cupg = [ev("c1", "10", "40", ts(-30), "2", "1", "FT", lg="4719", r="16"), ev("c2", "40", "10", ts(-23), "0", "0", "FT", lg="4719", r="16"),
        ev("c3", "10", "50", ts(5), lg="4719", r="125"), ev("c4", "60", "70", ts(-40), "1", "0", "FT", lg="4719", r="3")]
lg_dir = Path(tempfile.mkdtemp())
(lg_dir / "saudi.json").write_text(json.dumps({"league": "Saudi-Arabian Pro League", "id": "4668", "events": games}))
(lg_dir / "afc.json").write_text(json.dumps({"league": "AFC Champions League Elite", "id": "4719", "events": cupg}))
prev = Path(tempfile.mkdtemp())
(prev / "f1").mkdir()
(prev / "f1/next.json").write_text('{"v":1,"name":"Kept GP","asked":"2000-01-01T00:00:00Z","updated":"2000-01-01T00:00:00Z","sessions":[]}')
out = Path(tempfile.mkdtemp()) / "out"
ma.build(SimpleNamespace(leagues=str(lg_dir), prev=str(prev), out=str(out), live=None, live_note=None, backfill=None, backfill_report=None, names=None))

s = json.loads((out / "sports/4668.json").read_text())
check("every archive build writes sports/<league>.json (v 1, its names and season)", s["v"] == 1 and s["id"] == "4668" and s["season"] == "2026-2027" and s["ar"] == "دوري روشن السعودي", s)
tab = [(r["id"], r["p"], r["pts"], r["gf"] - r["ga"], r["f"]) for r in s["table"]]
check("the table: 3 a win, 1 a draw, by points then goal difference; each club's last 5 newest first", tab == [("10", 4, 10, 5, "wwdw"), ("30", 3, 4, 1, "lwd"), ("20", 3, 0, -6, "lll")], tab)
check("the last 2 days' results only, newest first", [g["id"] for g in s["last"]] == ["4"], s["last"])
check("the next 7 days' games only", [g["id"] for g in s["next"]] == ["5"], s["next"])
check("a league has no cup, even with its matchdays 16 and 32 (TheSportsDB's knockout numbers)", "cup" not in s)
c = json.loads((out / "sports/4719.json").read_text())["cup"]["rounds"]
check("a cup: its knockout games by round, named, in the cup's order (a group game left out)", [(r["r"], r["ar"], [g["id"] for g in r["games"]]) for r in c]
      == [("16", "دور الـ١٦", ["c1", "c2"]), ("125", "ربع النهائي", ["c3"])], c)
cp = json.loads((out / "sports/4719.json").read_text())["cup"]
t16 = cp["rounds"][0]["ties"]
check("a two-legged tie: one tie, its legs in order, the aggregate from each club's side", len(t16) == 1 and t16[0]["a"] == "10" and t16[0]["b"] == "40"
      and [g["id"] for g in t16[0]["legs"]] == ["c1", "c2"] and t16[0]["ag"] == [2, 1], t16)
check("a tie still to be played has no aggregate", "ag" not in cp["rounds"][1]["ties"][0], cp["rounds"][1])
check("the league phase: its group's table and how far it is (matchday 3 of 3)", cp["phase"]["md"] == 3 and cp["phase"]["of"] == 3
      and [r["id"] for r in cp["phase"]["groups"][0]] == ["60", "70"], cp["phase"])

# the real shapes (urtv-data's store, 2024-25 and 2025-26): UCL's play-off is «160» of 16 games one season and a two-legged «32» the next;
# AFC Elite's league phase is two groups (west and east) that never meet; a King Cup's «32» is a real round of 32 (one leg)
def g(i, h, a, d, r, hs="1", as_="0"):
    return {"id": i, "lg": "x", "t": ts(d), "h": h, "a": a, "hn": h, "an": a, "hs": hs, "as": as_, "st": "FT", "r": r}
po = [g(f"p{k}{l}", f"A{k}", f"B{k}", -60 + 7 * l + k * .01, "160") for k in range(8) for l in range(2)]
r16 = [g(f"r{k}{l}", f"A{k}", f"C{k}", -40 + 7 * l + k * .01, "16") for k in range(8) for l in range(2)]
c1 = sf.cup(po + r16)
check("UCL 2024-25: a «160» of 16 games is the play-off, before the round of 16", [(r["r"], r["ar"], len(r["ties"])) for r in c1["rounds"]] == [("160", "الملحق", 8), ("16", "دور الـ١٦", 8)], c1["rounds"])
c2 = sf.cup([dict(x, r="32") for x in po] + r16)
check("UCL 2025-26: a two-legged «32» of 8 ties is the play-off too", c2["rounds"][0]["ar"] == "الملحق", c2["rounds"][0]["ar"])
kc = sf.cup([g(f"k{k}", f"A{k}", f"B{k}", -10 + k * .01, "32") for k in range(16)])
check("a King Cup's «32» of 16 single games stays the round of 32", kc["rounds"][0]["ar"] == "دور الـ٣٢", kc["rounds"][0]["ar"])
west = [g(f"w{k}", f"W{k}", f"W{(k + 1) % 4}", -20 + k, str(k + 1)) for k in range(4)]
east = [g(f"e{k}", f"E{k}", f"E{(k + 1) % 4}", -20 + k, str(k + 1), "0", "2") for k in range(4)]
ph = sf.cup(west + east)["phase"]
check("AFC Elite: the league phase as two groups that never meet, each with its own table", len(ph["groups"]) == 2
      and {frozenset(r["id"] for r in t) for t in ph["groups"]} == {frozenset(f"W{k}" for k in range(4)), frozenset(f"E{k}" for k in range(4))}, ph)
qual = [g(f"q{k}", f"Q{k}", f"W{k}", -80 + k * .01, "1") for k in range(4)]   # UCL's qualifying round «1», in July
ph2 = sf.cup(west + qual)["phase"]
check("a qualifying round with the same number (weeks earlier) is not in the league phase", [len(t) for t in ph2["groups"]] == [4] and ph2["md"] == 4, ph2)
late = [g(f"l{k}", f"L{2 * k}", f"L{2 * k + 1}", -30 + k * .1, "3") for k in range(8)]
late[0] = dict(late[0], t=ts(-2))   # AFC's third matchday, 2026: one game put off for weeks
ph3 = sf.cup([g(f"m{r}{k}", f"L{(2 * k + r) % 16}", f"L{(2 * k + 3 * r + 1) % 16}", -60 + 14 * r + k * .1, str(r + 1)) for r in range(2) for k in range(8)] + late)["phase"]
check("R-914: one game put off for weeks does not drop the rest of its matchday", sum(x["p"] for t in ph3["groups"] for x in t) == 2 * 24, ph3)
check("the F1 file is carried over by a build that does not ask for it", json.loads((out / "f1/next.json").read_text())["name"] == "Kept GP")
size = (out / "sports/4668.json").stat().st_size
check("the file is small", size < 20000, size)

# 4.5 the past seasons (docs/HONOURS-STUDY.md): the store's seasons newest first, each past one its own file (final table, every result, its
# champion when the archive is sure), and the champions in the league's file
st = ma.Store()
T4 = ["10", "20", "30", "40"]
past = {f"p{h}{a}": {"id": f"p{h}{a}", "lg": "4668", "t": ts(-400 + 3 * i) + "Z", "r": str(i + 1), "h": h, "a": a, "hn": "T" + h, "an": "T" + a,
                     "hs": "2" if h == "10" else "1", "as": "0" if h == "10" else "1", "st": "FT"} for i, (h, a) in enumerate((h, a) for h in T4 for a in T4 if h != a)}
older = dict(list(past.items())[:5])   # a season the archive lacks games of: no champion said
cur = {"c1": {"id": "c1", "lg": "4668", "t": ts(-2) + "Z", "r": "1", "h": "20", "a": "10", "hn": "T20", "an": "T10", "hs": "1", "as": "0", "st": "FT"},
       "c2": {"id": "c2", "lg": "4668", "t": ts(5) + "Z", "r": "2", "h": "10", "a": "30", "hn": "T10", "an": "T30", "hs": None, "as": None, "st": "NS"}}
st.leagues = {("4668", "2024-2025"): older, ("4668", "2025-2026"): past, ("4668", "2026-2027"): cur}
o5 = Path(tempfile.mkdtemp())
sf.derive(st, o5, Path(tempfile.mkdtemp()), now, "2026-11-18T00:00:00Z", {"10": {"ar": "العاشر"}, "20": {"ar": "العشرون"}}, {"4668": "دوري روشن السعودي"},
          lambda o, p_, rel, body: (o / rel).parent.mkdir(parents=True, exist_ok=True) or (o / rel).write_text(json.dumps(body, ensure_ascii=False)))
lf = json.loads((o5 / "sports/4668.json").read_text())
check("4.5 the league's file: its seasons newest first, the current one is still the file's season", lf["seasons"] == ["2026-2027", "2025-2026", "2024-2025"]
      and lf["season"] == "2026-2027", lf.get("seasons"))
check("4.5 …and the champions the archive is sure of: the finished season's top, with points, the margin and the runner-up (Arabic names)",
      [(c["s"], c["id"], c["ar"], c["pts"], c["gap"], c["vs"], c["var"]) for c in lf["champs"]] == [("2025-2026", "10", "العاشر", 12, 7, "20", "العشرون")], lf.get("champs"))
sp = json.loads((o5 / "sports/4668/2025-2026.json").read_text())
check("4.5 a past season's own file: its final table, every result newest first, its champion", sp["season"] == "2025-2026" and sp["table"][0]["id"] == "10"
      and sp["table"][0]["pts"] == 12 and len(sp["results"]) == 12 and sp["results"][0]["t"] > sp["results"][-1]["t"] and sp["champ"]["id"] == "10", {k: sp[k] for k in ("season", "champ")})
sp2 = json.loads((o5 / "sports/4668/2024-2025.json").read_text())
check("4.5 a season with games missing: its table and results, no champion said", "champ" not in sp2 and len(sp2["results"]) == 5, sp2.get("champ"))
check("4.5 the current season has no file of its own (sports/<id>.json is it)", not (o5 / "sports/4668/2026-2027.json").exists())
check("4.5 a past season's file stays small (a full 34-round league is about 60 kB)", (o5 / "sports/4668/2025-2026.json").stat().st_size < 8000)

# 4.4 beta 5, league page phase (a) (docs/research/LEAGUE-V2-PHASE-A-PLAN.md §2): each row's movement since the last round, and the zones only from
# the hand-kept, reviewed list (.github/tools/league_zones.json), for its league and season
def mg(i, h, a, r, hs, as_, d=None, st="FT"):
    return {"id": i, "lg": "4668", "t": ts(d if d is not None else -40 + 3 * int(r)) + "Z", "r": r, "h": h, "a": a, "hn": "T" + h, "an": "T" + a, "hs": hs, "as": as_, "st": st}
# round 1: 10 beat 20 3-0, 30 beat 40 1-0 -> 10, 30, 40, 20; round 2: 20 beat 10 4-0, 40 beat 30 2-0 -> 20, 40, 10, 30 (20 up 3, 10 down 2 ...)
mvg = [mg("a", "10", "20", "1", "3", "0"), mg("b", "30", "40", "1", "1", "0"), mg("c", "20", "10", "2", "4", "0"), mg("d", "40", "30", "2", "2", "0")]
rows = sf.table(mvg, {})
mv = sf.movement(mvg, {})
check("phase a: movement is the place before the highest finished round minus the place now (up positive, down negative)",
      [r["id"] for r in rows] == ["20", "40", "10", "30"] and mv == {"20": 3, "40": 1, "10": -2, "30": -2}, ([r["id"] for r in rows], mv))
check("phase a: no movement after round 1 (no table before it)", sf.movement(mvg[:2], {}) == {}, sf.movement(mvg[:2], {}))
txt = [dict(g, r="Week " + g["r"]) for g in mvg]
check("phase a: no movement when the rounds are not numbers", sf.movement(txt, {}) == {}, sf.movement(txt, {}))
same = [mg("a", "10", "20", "1", "3", "0"), mg("b", "30", "40", "1", "1", "0"), mg("c", "10", "30", "2", "1", "1"), mg("d", "20", "40", "2", "0", "0")]
check("phase a: a club in the same place: 0 (the page draws «–»)", sf.movement(same, {}).get("10") == 0, sf.movement(same, {}))
late = mvg + [mg("e", "50", "10", "2", "1", "0", d=-2)]   # club 50's first game: no place before
check("phase a: a club with no row before the round has no movement", "50" not in sf.movement(late, {}) and sf.movement(late, {}).get("20") is not None, sf.movement(late, {}))
pp = mvg + [mg("p", "10", "40", "1", "0", "1", d=-1)]   # round 1's postponed game, played after round 2: it counts in round 1
check("phase a: a postponed game played late counts in its own round (in the table before round 2, though played after it)",
      sf.movement(pp, {}) == {"40": 2, "20": 2, "30": -1, "10": -3}, sf.movement(pp, {}))
ok_z = {"4668": {"2026-2027": [{"from": 1, "to": 1, "k": "acle"}, {"from": 4, "to": 4, "k": "down"}]}}
check("phase a: the zones list is checked: overlap, past the club count, an unknown kind or a bad range are refused", sf.check_zones(ok_z) is None
      and all(_raises(lambda z=z: sf.check_zones(z)) for z in ({"1": {"s": [{"from": 1, "to": 3, "k": "ucl"}, {"from": 3, "to": 4, "k": "uel"}]}},
                                                               {"1": {"s": [{"from": 1, "to": 2, "k": "champions"}]}},
                                                               {"1": {"s": [{"from": 3, "to": 2, "k": "ucl"}]}},
                                                               {"1": {"s": [{"from": 0, "to": 2, "k": "ucl"}]}})))
zf = json.loads((ROOT / ".github/tools/league_zones.json").read_text())
# the reviewed list: each line approved by the owner and sourced (its own commit); a new line changes this test too
REVIEWED = {('4668', '2026-2027'): [(16, 18, 'down')], ('4328', '2026-2027'): [(18, 20, 'down')], ('4335', '2026-2027'): [(18, 20, 'down')], ('4332', '2026-2027'): [(18, 20, 'down')], ('4331', '2026-2027'): [(16, 16, 'po'), (17, 18, 'down')], ('4334', '2026-2027'): [(16, 16, 'po'), (17, 18, 'down')]}
check("phase a: league_zones.json passes the same check and holds the owner's approved lines only (beta 5: relegation, the places the rules fix)",
      sf.check_zones(zf) is None and {(lg, s_): [(x["from"], x["to"], x["k"]) for x in zs] for lg, by in zf.items() for s_, zs in by.items()} == REVIEWED, zf)
check("phase a: every zone in the list carries its source (an https address), and load_zones refuses one without",
      all(str(x.get("src", "")).startswith("https://") for by in zf.values() for zs in by.values() for x in zs) and sf.load_zones() == zf)
_keep = sf.ZONES_FILE
_t = Path(tempfile.mkdtemp()) / "z.json"
_t.write_text(json.dumps({"1": {"s": [{"from": 1, "to": 2, "k": "down"}]}}))
sf.ZONES_FILE = _t
check("phase a: …a zone with no source stops the build", _raises(sf.load_zones))
sf.ZONES_FILE = _keep
st2 = ma.Store()
st2.leagues = {("4668", "2026-2027"): {g["id"]: g for g in mvg}}
lf2 = sf.league_file(st2, "4668", now, "x", {}, zones=ok_z)
check("phase a: the league's file carries mv on each row and the season's zones", [r.get("mv") for r in lf2["table"]] == [3, 1, -2, -2] and lf2["zones"] == ok_z["4668"]["2026-2027"], lf2)
lf3 = sf.league_file(st2, "4668", now, "x", {}, zones={"4668": {"2025-2026": ok_z["4668"]["2026-2027"]}})
check("phase a: a list for another season: no zones (a stale rule never shows)", "zones" not in lf3 and "zones" not in sf.league_file(st2, "4668", now, "x", {}, zones={}), lf3.get("zones"))
check("phase a: a table shorter than the zones (a season's first days): no zones, and the build goes on (never stopped for every league)",
      "zones" not in sf.league_file(st2, "4668", now, "x", {}, zones={"4668": {"2026-2027": [{"from": 3, "to": 5, "k": "down"}]}}))
check("phase a: …and the real list with a 2-club table: no zones, no error", "zones" not in sf.league_file(st2, "4668", now, "x", {}))
check("phase a: a past season's file has no movement and no zones", all("mv" not in r for r in sp["table"]) and "zones" not in sp)
cupmv = [dict(g, lg="4719") for g in mvg] + [mg("k", "10", "40", "16", "1", "0", d=-1)]
check("phase a: a cup's file has no movement (a tournament of the list, or a file with knockout rounds); a league's first rounds keep theirs",
      sf.movement_for(cupmv, {}, True) == {} and sf.movement_for(mvg, {}, False) == mv and sf.is_cup("4480", None) and sf.is_cup("4719", None)
      and sf.is_cup("1", {"rounds": [1]}) and not sf.is_cup("4668", {"phase": {}}))
st3 = ma.Store()
st3.leagues = {("4719", "2026-2027"): {g["id"]: dict(g, lg="4719") for g in mvg}}
check("phase a: …so the AFC Elite's league phase file has no mv", all("mv" not in r for r in sf.league_file(st3, "4719", now, "x", {}, zones={})["table"]))
wfl = (ROOT / ".github/workflows/league-fixtures.yml").read_text()
check("phase a: the archive's CI job checks out the tournaments list (the cups) beside teams.json", "assets/shared/tournaments.json" in wfl)
check("phase a: docs/MATCH-ARCHIVE.md has a line on mv and on zones", all(w in (ROOT / "docs/MATCH-ARCHIVE.md").read_text() for w in ("`mv`", "`zones`", "league_zones.json")))

# 4.4 (the owner: club things in 4.4) home and away tables: each row of the league's file has hm and aw, [p, w, d, l, gf, ga, pts] of its home and
# its away games; a past season's file and a cup's groups do not
hrow = {r["id"]: r for r in lf2["table"]}
check("home/away: each row's home and away counts [p, w, d, l, gf, ga, pts] add up to its whole (club 10: won 3-0 at home, lost 0-4 away)",
      hrow["10"]["hm"] == [1, 1, 0, 0, 3, 0, 3] and hrow["10"]["aw"] == [1, 0, 0, 1, 0, 4, 0]
      and all([a + b for a, b in zip(r["hm"], r["aw"])] == [r["p"], r["w"], r["d"], r["l"], r["gf"], r["ga"], r["pts"]] for r in lf2["table"]), hrow["10"])
check("home/away: a club with no home game yet has hm all 0", sf.table(mvg[:1], {}, split=True)[-1]["hm"] == [0] * 7 or sf.table(mvg[:1], {}, split=True)[0]["aw"] == [0] * 7)
check("home/away: not in a past season's file, nor in a plain table (cups' groups)", all("hm" not in r for r in sp["table"]) and "hm" not in sf.table(mvg, {})[0])

answer = {"MRData": {"RaceTable": {"Races": [{"season": "2026", "round": "24", "raceName": "Abu Dhabi Grand Prix", "date": "2026-12-06", "time": "13:00:00Z",
          "Circuit": {"circuitName": "Yas Marina Circuit", "Location": {"country": "UAE", "locality": "Abu Dhabi"}},
          "FirstPractice": {"date": "2026-12-04", "time": "09:30:00Z"}, "Qualifying": {"date": "2026-12-05", "time": "14:00:00Z"}}]}}}
f = sf.f1_file(answer, "2026-11-16T00:00:00Z")
check("f1: the race, its Arabic name and its sessions in time order (UTC)", f["name"] == "Abu Dhabi Grand Prix" and f["ar"] == "جائزة أبوظبي الكبرى"
      and [(x["k"], x["t"]) for x in f["sessions"]] == [("fp1", "2026-12-04T09:30:00Z"), ("q", "2026-12-05T14:00:00Z"), ("race", "2026-12-06T13:00:00Z")], f)
lv = sf.f1_file({"MRData": {"RaceTable": {"Races": [dict(answer["MRData"]["RaceTable"]["Races"][0], raceName="Las Vegas Grand Prix",
     Circuit={"circuitName": "Las Vegas Strip Street Circuit", "Location": {"country": "USA", "locality": "Las Vegas"}})]}}}, "x")
check("f1: a race named for its city keeps it (Las Vegas, Jolpica's real answer of 2026-11-17), not its country's name", lv["ar"] == "جائزة لاس فيغاس الكبرى", lv["ar"])
check("f1: no race in the answer: none", sf.f1_file({"MRData": {"RaceTable": {"Races": []}}}, "x") is None)
asked = []
fetch = lambda url: (asked.append(url), json.dumps(answer).encode())[1]
o2 = Path(tempfile.mkdtemp())
sf.f1(SimpleNamespace(prev=str(out), out=str(o2)), fetch)
n1 = json.loads((o2 / "f1/next.json").read_text())
check("f1: a stale file is asked again and replaced (Jolpica's «current/next»)", asked == [sf.F1_URL] and n1["name"] == "Abu Dhabi Grand Prix" and n1.get("asked"), n1)
o3 = Path(tempfile.mkdtemp())
sf.f1(SimpleNamespace(prev=str(o2), out=str(o3)), fetch)
check("f1: asked at most once a day (a fresh file is kept, no request)", asked == [sf.F1_URL] and json.loads((o3 / "f1/next.json").read_text())["name"] == "Abu Dhabi Grand Prix")
def boom(url):
    raise OSError("no network")
o4 = Path(tempfile.mkdtemp())
sf.f1(SimpleNamespace(prev=str(out), out=str(o4)), boom)
check("f1: no answer keeps the last file", json.loads((o4 / "f1/next.json").read_text())["name"] == "Kept GP")
# after the season's last race Jolpica's «next» is empty: the next season's first race
over = {"MRData": {"RaceTable": {"season": "2026", "round": "24", "Races": []}}}
first = {"MRData": {"RaceTable": {"season": "2027", "Races": [dict(answer["MRData"]["RaceTable"]["Races"][0], season="2027", round="1", raceName="Australian Grand Prix",
         date="2027-03-14", time="05:00:00Z", Circuit={"circuitName": "Albert Park", "Location": {"country": "Australia"}}, FirstPractice={"date": "2027-03-12", "time": "01:30:00Z"},
         Qualifying={"date": "2027-03-13", "time": "05:00:00Z"})]}}}
urls = []
two = lambda url: (urls.append(url), json.dumps(over if url == sf.F1_URL else first).encode())[1]
nx = sf.f1_next(two, "x")
check("f1: after the season's last race, the next season's first race (Jolpica's 2027/1)", urls == [sf.F1_URL, "https://api.jolpi.ca/ergast/f1/2027/1.json"]
      and nx["name"] == "Australian Grand Prix" and nx["ar"] == "جائزة أستراليا الكبرى" and nx["sessions"][-1]["t"] == "2027-03-14T05:00:00Z", (urls, nx))
check("f1check: ok on a real-shaped answer, refused (exit 1) on none", sf.f1_check(lambda url: json.dumps(answer).encode()) == 0
      and sf.f1_check(lambda url: json.dumps({"MRData": {"RaceTable": {"Races": []}}}).encode()) == 1)
fc = (ROOT / ".github/workflows/f1-check.yml").read_text(encoding="utf-8")
check("CI checks the real Jolpica when the F1 code changes, and writes nothing (no push, read-only token)", "sports_files.py f1check" in fc and "contents: read" in fc
      and "git push" not in fc and "sports_files.py" in fc.split("paths:", 1)[1])
wf = (ROOT / ".github/workflows/league-fixtures.yml").read_text(encoding="utf-8")
check("the workflow asks for F1 after the build, before the push, and a failure never fails the run",
      wf.index("match_archive.py build") < wf.index("sports_files.py f1 --prev prev --out out || echo") < wf.index("Push to data-archive"))
# R-918 the NBA and the NFL: no table, place or points (the archive has a part of their games, and they do not count 3 points a win)
def files(lg, games, season="2025-2026", at=None, prev_=None):
    """a league's file of one season: (the season as the running one, the same as a past one)"""
    s_ = ma.Store()
    s_.leagues = {(lg, season): {e["id"]: dict(e, lg=lg, s=season, t=e["t"].rstrip("Z") + "Z") for e in games}}
    s_.settle(at or now)
    return sf.league_file(s_, lg, at or now, "x", {}, zones={}), sf.season_file(s_, lg, season, at or now, "x", {}), s_
nba = [dict(g(f"b{k}", f"{k % 4}", f"{(k + 1) % 4}", -30 + k, "0", "101", "99"), sp="Basketball") for k in range(8)]
nfl = [dict(g(f"n{k}", f"{k % 4}", f"{(k + 1) % 4}", -30 + k, str(k + 1), "21", "7"), sp="American Football") for k in range(8)]
for name, lg, gs in (("the NBA", "4387", nba), ("the NFL", "4391", nfl)):
    f_, p_, _ = files(lg, gs)
    check(f"R-918: {name} has no table and no cup's groups, its games stay", f_["table"] == [] and p_["table"] == [] and "cup" not in f_ and "cup" not in p_ and not f_["champs"]
          and len(p_["results"]) == 8, (f_["table"], p_.get("cup")))

# R-930 the Saudi Super Cup: the source gives its three games round 0
sup = [g("s1", "1", "2", -30, "0", "0", "2"), g("s2", "3", "4", -29, "0", "2", "0"), g("s3", "2", "3", -26, "0", "1", "3")]
f_, p_, _ = files("5650", sup, "2026")
check("R-930: a super cup is a cup, its last game the final, the final's winner its champion", [(r["r"], len(r["games"])) for r in f_["cup"]["rounds"]] == [("150", 2), ("200", 1)]
      and [(c["id"], c["score"], c["vs"]) for c in f_["champs"]] == [("3", [3, 1], "2")] and p_["champ"]["id"] == "3", (f_["cup"], f_["champs"]))
f_, _, _ = files("5650", sup[:2], "2026")
check("R-930: before the final its two games are the semi-finals, no champion", [r["r"] for r in f_["cup"]["rounds"]] == ["150"] and f_["champs"] == [], f_["cup"])
check("R-930: with one game known nothing is said about its round", files("5650", sup[:1], "2026")[0]["cup"] == {})

# R-931 a season the archive does not have whole gives no final table and no champion; one still played is not judged
def league(clubs, start=-400, lg="4520"):
    ps = [(h, a) for h in clubs for a in clubs if h != a]
    return [dict(g(f"{lg}{h}{a}", h, a, start + 2 * i, str(i // (len(clubs) // 2) + 1), "2" if h < a else "0", "0" if h < a else "1"), lg=lg) for i, (h, a) in enumerate(ps)]
six = league(list("123456"))
f_, p_, _ = files("4520", six)
check("R-931: a whole season keeps its table", len(p_["table"]) == 6 and len(f_["table"]) == 6, p_["table"])
gone = [e for e in six if not (e["h"] == "6" and e["a"] in "123")]
check("R-931: a club three games short: no final table, no champion, the results stay", files("4520", gone)[1]["table"] == [] and "champ" not in files("4520", gone)[1]
      and len(files("4520", gone)[1]["results"]) == 27, files("4520", gone)[1]["table"])
thrice = six + [dict(six[0], id="again", t=ts(-300))]
check("R-931: two clubs who meet three times where all others meet twice: no final table", files("4520", thrice)[1]["table"] == [])
check("R-931: …while the season is still played its table stays", len(files("4520", [dict(e, t=ts(-20 + i * .5)) for i, e in enumerate(gone)])[0]["table"]) == 6)
check("R-931: MLS's clubs do not all meet equally often: not judged", len(files("4346", thrice, "2025")[1]["table"]) == 6)
check("R-931: a cup in pieces (three clubs here, two there) has no groups, and still says it is a cup",
      files("4481", [g("e1", "1", "2", -9, "5"), g("e2", "2", "3", -9, "6"), g("e3", "4", "5", -9, "6")])[0]["cup"] == {})
few = [g(f"f{k}", str(k), str(k + 1), -9, "6") for k in range(4)]
check("R-931: …nor one group with most of its games missing", files("4481", few)[0]["cup"] == {})
check("R-931: a season the source lacks a whole club of is known by hand", all(n > 10 and s_ < "2024-2025" for (_, s_), n in sf.CLUBS.items()))

# R-939 clubs level on points: by the games between them where the league says so, once they are all played
lv = [dict(g("l1", "1", "2", -90, "1", "1", "0"), lg="x"), g("l2", "2", "1", -80, "2", "0", "0"), g("l3", "2", "3", -70, "3", "5", "0"), g("l4", "3", "1", -60, "4", "1", "0")]
order = lambda lg, gs: [r["id"] for r in sf.table([dict(e, lg=lg) for e in gs], {})]
check("R-939: Spain, Italy, the Saudi league: their own games come before the goal difference (1 and 2 level on 4, 2 has the better difference)",
      order("4335", lv) == order("4332", lv) == order("4668", lv) == ["1", "2", "3"], order("4335", lv))
check("R-939: England, Germany: the goal difference", order("4328", lv) == order("4331", lv) == ["2", "1", "3"], order("4328", lv))
check("R-939: before both of their games are played, the goal difference everywhere", order("4335", lv[:1] + [dict(lv[2]), g("l5", "3", "1", -50, "5", "1", "0")])[0] == "2")
fr = [g("m1", "1", "2", -90, "1", "2", "3"), g("m2", "2", "1", -80, "2", "1", "2"), g("m3", "1", "3", -70, "3", "4", "4")]
fr += [g("m4", "2", "3", -60, "4", "0", "0")]
check("R-939: France: level on the difference too, the goals scored away between them", order("4334", fr)[:2] == ["2", "1"] and order("4328", fr)[:2] == ["1", "2"], order("4334", fr))
deal = league(list("123456"), lg="4332")
for e in deal:   # 5 and 6 level on everything between them
    e["hs"], e["as"] = ("0", "0") if {e["h"], e["a"]} == {"5", "6"} else (e["hs"], e["as"])
pair = [r["id"] for r in files("4332", deal)[1]["table"]]
low = [x for x in pair if x in "56"]
tie = [r["pts"] for r in files("4332", deal)[1]["table"] if r["id"] in "56"]
extra = dict(g("play", low[1], low[0], -300, "0", "3", "1"), lg="4332")
got_ = [r["id"] for r in files("4332", deal + [extra])[1]["table"] if r["id"] in "56"]
check("R-939: two clubs level on points who played one more game for the place: its winner stands first", tie[0] == tie[1] and got_ == low[::-1], (tie, low, got_))

# R-940 points taken away, a list kept by hand
pts = json.loads((ROOT / ".github/tools/league_points.json").read_text(encoding="utf-8"))
check("R-940: every row of league_points.json has its club, points and an https source", sf.check_points(pts) is pts and pts["4332"]["2022-2023"][0]["points"] == 10)
for bad_ in ({"club": "1", "points": 3}, {"club": "x", "points": 3, "src": "https://a"}, {"club": "1", "points": -3, "src": "https://a"}, {"club": "1", "points": True, "src": "https://a"}):
    check(f"R-940: a wrong row is refused: {bad_}", _raises(lambda: sf.check_points({"1": {"2": [bad_]}})))
eng = league(["1", "2", "3", "133615"], lg="4328")
f_, p_, _ = files("4328", eng, "2023-2024")
free = {r["id"]: r["pts"] for r in files("4328", eng, "2022-2023")[1]["table"]}
row = next(r for r in p_["table"] if r["id"] == "133615")
check("R-940: the points are out of the club's total, the row says how many, the order follows", row["pts"] == free["133615"] - 8 and row["ded"] == 8 and [r["id"] for r in p_["table"]] == ["1", "2", "133615", "3"]
      and all("ded" not in r for r in p_["table"] if r["id"] != "133615"), p_["table"])

# R-943 Egypt since 2024-25: after one round the league parts in two, and the lower half's first is under the upper half's last
ten = [str(x) for x in range(1, 11)]
one = [g(f"o{h}{a}", h, a, -300 + i, str(i // 5 + 1), "1" if int(h) < int(a) else "0", "0" if int(h) < int(a) else "1") for i, (h, a) in
       enumerate((h, a) for i_, h in enumerate(ten) for a in ten[i_ + 1:])]
rnd = {}
for i, e in enumerate(one):
    e["r"] = str(next(r for r in range(1, 60) if not rnd.get((r, e["h"])) and not rnd.get((r, e["a"])))); rnd[(int(e["r"]), e["h"])] = rnd[(int(e["r"]), e["a"])] = 1
two_ = []
for half, base in ((ten[:5], 0), (ten[5:], 1)):
    seen_ = {}
    for i, (h, a) in enumerate((h, a) for i_, h in enumerate(half) for a in half[i_ + 1:]):
        r_ = next(r for r in range(1, 60) if not seen_.get((r, h)) and not seen_.get((r, a))); seen_[(r_, h)] = seen_[(r_, a)] = 1
        two_.append(g(f"t{h}{a}", h, a, -200 + i, str(r_), "1" if base else "0", "0"))
parted = [dict(e, lg="4829") for e in one + two_]
t_ = files("4829", parted)[1]["table"]
check("R-943: the halves in their order, though the lower one's first has more points than the upper one's last", {r["id"] for r in t_[:5]} == set(ten[:5]) and t_[5]["pts"] > t_[4]["pts"], [(r["id"], r["pts"]) for r in t_])
check("R-943: a league of one stage has no halves", sf.second_stage(six) == {} and sf.movement(parted, {}) == {})
sys.exit(1 if failed else 0)
