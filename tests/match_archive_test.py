#!/usr/bin/env python3
"""4.3.1 the match archive offline (.github/tools/match_archive.py): the store append-only and idempotent, a corrected score lands, a finished
score never goes back, a backfilled game gives way to TheSportsDB's copy, the derived files, the guards, the live window (no request when
nothing is live), the backfill's names, and the workflow (the live run alone on its timer). Run: python3 tests/match_archive_test.py"""
import datetime as dt
import importlib.util
import json
import re
import subprocess
import sys
import tempfile
import urllib.error
from pathlib import Path
from types import SimpleNamespace

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("match_archive", ROOT / ".github/tools/match_archive.py")
ma = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ma)
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def ev(i, home, away, when, hs="", as_="", st="NS", lg="4328", season="2026-2027"):
    return {"idEvent": i, "idLeague": lg, "idHomeTeam": home, "idAwayTeam": away, "strHomeTeam": "T" + home, "strAwayTeam": "T" + away,
            "intHomeScore": hs or None, "intAwayScore": as_ or None, "strStatus": st, "strTimestamp": when, "strSeason": season,
            "strSport": "Soccer", "intRound": "1", "strPostponed": "no"}


def leagues_dir(events, lg="4328"):
    d = Path(tempfile.mkdtemp())
    (d / "english-premier-league.json").write_text(json.dumps({"league": "English Premier League", "id": lg, "events": events}))
    (d / "report.json").write_text("{}")
    return d


def build(leagues, prev, out=None, **kw):
    out = out or Path(tempfile.mkdtemp()) / "out"
    a = SimpleNamespace(leagues=str(leagues), prev=str(prev), out=str(out), live=None, live_note=None, backfill=None, backfill_report=None,
                        names=None)
    for k, v in kw.items():
        setattr(a, k, v)
    ma.build(a)
    return out


def store_events(out):
    evs = {}
    for f in (out / "store").glob("*/*.json"):
        evs.update(json.loads(f.read_text())["events"])
    return evs


empty = Path(tempfile.mkdtemp())
past, future = "2026-11-01T15:00:00", "2099-01-01T15:00:00"

# 1. the first run, then the same files again: nothing new, nothing lost
L1 = leagues_dir([ev("1", "10", "20", past, "2", "1", "FT"), ev("2", "20", "10", future)])
o1 = build(L1, empty)
h1 = json.loads((o1 / "health.json").read_text())
check("first run stores both games", h1["events"] == 2 and h1["new"] == 2, h1)
o2 = build(L1, o1)
h2 = json.loads((o2 / "health.json").read_text())
check("the same files again: idempotent", h2["events"] == 2 and h2["new"] == 0 and h2["updated_events"] == 0, h2)
check("the store's files are the same", store_events(o1) == store_events(o2))

# 2. a game the leagues no longer list stays (append-only)
o3 = build(leagues_dir([]), o2)
check("a game gone from data-leagues stays in the store", len(store_events(o3)) == 2)
check("no events read is a problem in health.json", "no events read from data-leagues" in json.loads((o3 / "health.json").read_text())["problems"])

# 3. a corrected score lands; a finished score never goes back to «not started»
o4 = build(leagues_dir([ev("1", "10", "20", past, "3", "1", "FT")]), o3)
check("a corrected score replaces the old one", store_events(o4)["1"]["hs"] == "3", store_events(o4)["1"])
o5 = build(leagues_dir([ev("1", "10", "20", past)]), o4)
check("an older «not started» copy does not undo a result", store_events(o5)["1"]["hs"] == "3" and store_events(o5)["1"]["st"] == "FT")

# 4. a backfilled game (no id) and TheSportsDB's copy of it: one game, TheSportsDB's
bf = Path(tempfile.mkdtemp()) / "bf.json"
bf.write_text(json.dumps({"events": [{"id": "", "lg": "4328", "s": "2025-2026", "t": "2026-03-01T15:00:00Z", "h": "10", "a": "30", "hn": "T10",
                                      "an": "T30", "hs": "1", "as": "1", "st": "FT", "r": "", "sp": "Soccer", "pp": False, "src": "openfootball"}]}))
o6 = build(leagues_dir([]), o5, backfill=str(bf))
check("a backfilled game is kept by date and teams", "d:2026-03-01:10:30" in store_events(o6))
o7 = build(leagues_dir([ev("99", "10", "30", "2026-03-01T15:00:00", "1", "1", "FT", season="2025-2026")]), o6)
e7 = store_events(o7)
check("TheSportsDB's copy replaces the backfilled one", "99" in e7 and "d:2026-03-01:10:30" not in e7, list(e7))
o8 = build(leagues_dir([]), o7, backfill=str(bf))
check("the backfill again does not bring the duplicate back", "d:2026-03-01:10:30" not in store_events(o8))

# 5. the derived files
t10 = json.loads((o8 / "teams" / "10.json").read_text())
check("teams/10.json: the last results, newest first", [x["id"] for x in t10["last"]] == ["1", "99"], t10["last"])
check("teams/10.json: from its side", t10["last"][0]["gf"] == "3" and t10["last"][0]["home"] is True)
check("teams/10.json: the next game", [x["id"] for x in t10["next"]] == ["2"], t10["next"])
h = json.loads((o8 / "h2h" / "10-20.json").read_text())
check("h2h/<low>-<high>.json holds the finished meetings only", [m["id"] for m in h["meetings"]] == ["1"], h)
check("h2h ids ordered by number, not text", (o8 / "h2h" / "10-30.json").is_file())
idx = json.loads((o8 / "index.json").read_text())
check("index.json lists the teams and the league", "10" in idx["teams"] and "4328" in idx["leagues"], idx)

# R-974 a game of a day to come with a score is one that has not started
far = (dt.datetime.now(dt.timezone.utc) + dt.timedelta(days=150)).strftime("%Y-%m-%dT15:00:00")
of = build(leagues_dir([ev("901", "10", "20", far, "1", "0", "FT"), ev("902", "20", "10", past, "2", "2", "FT")]), empty)
check("a result of next year is a game that has not started: not the last result, not in the table, and health.json says so",
      store_events(of)["901"]["st"] == "NS" and store_events(of)["901"]["hs"] is None and store_events(of)["902"]["hs"] == "2"
      and [x["id"] for x in json.loads((of / "teams" / "10.json").read_text())["last"]] == ["902"]
      and json.loads((of / "health.json").read_text())["ahead"] == 1, store_events(of))
# R-973 the crest's file name stands in the index: the hand file, over it what the last index had, over it the league files; an odd address never
CR = "https://r2.thesportsdb.com/images/media/team/badge/"
old_hand, ma.CLUB_BADGES = ma.CLUB_BADGES, Path(tempfile.mkdtemp()) / "club_badges.json"
ma.CLUB_BADGES.write_text(json.dumps({"10": "hand10.png", "30": "hand30.png", "777": "nobody.png"}))
oc = build(leagues_dir([{**ev("1", "10", "20", past, "3", "1", "FT"), "strHomeTeamBadge": CR + "feed10.png", "strAwayTeamBadge": "https://elsewhere.example/x.png"}]), o8)
tc = json.loads((oc / "index.json").read_text())["teams"]
check("the index gives a club's crest file: the feed's first, else the hand file's; an address that is not TheSportsDB's never",
      tc["10"].get("b") == "feed10.png" and tc["30"].get("b") == "hand30.png" and "b" not in tc["20"] and "777" not in tc, tc)
ma.CLUB_BADGES.write_text("{}")
check("a crest once known stays when the league files no longer show the club", json.loads((build(leagues_dir([]), oc) / "index.json").read_text())["teams"]["10"].get("b") == "feed10.png")
ma.CLUB_BADGES = old_hand

res = json.loads((o8 / "results" / "4328.json").read_text())
check("results/<league>.json: the finished games, newest first", [g["id"] for g in res["results"]] == ["1", "99"] and res["v"] == 1, res)
check("results games carry names and scores", res["results"][0]["hn"] == "T10" and res["results"][0]["hs"] == "3")
o8b = build(leagues_dir([]), o8)
check("a file a run did not change keeps its stamp, byte for byte",
      all((o8 / r).read_bytes() == (o8b / r).read_bytes() for r in ("teams/10.json", "h2h/10-20.json", "results/4328.json", "index.json")))
check("every file says its format (v)", all(json.loads(f.read_text()).get("v") == 1 for f in o8b.rglob("*.json") if f.name != "health.json"))

many = [ev(str(100 + i), "10", "40", f"2026-0{1 + i % 9}-{10 + i:02d}T15:00:00", "1", "0", "FT") for i in range(15)]
o9 = build(leagues_dir(many), o8)
check(f"teams/<id>.json keeps the last {ma.LAST}", len(json.loads((o9 / "teams" / "10.json").read_text())["last"]) == ma.LAST)
check(f"results/<league>.json keeps the last {ma.RESULTS_MAX}", len(json.loads((o9 / "results" / "4328.json").read_text())["results"]) == min(17, ma.RESULTS_MAX))
check("a changed file gets the new stamp", json.loads((o9 / "teams" / "10.json").read_text())["updated"] == json.loads((o9 / "health.json").read_text())["updated"])

# 6. the guards: a broken previous archive is a red run, never a fresh empty store
bad = Path(tempfile.mkdtemp())
(bad / "health.json").write_text(json.dumps({"events": 500}))
try:
    build(L1, bad)
    check("an unreadable archive stops the run", False, "no error")
except SystemExit as e:
    check("an unreadable archive stops the run", "refusing" in str(e), e)
broken = Path(tempfile.mkdtemp())
(broken / "store" / "4328").mkdir(parents=True)
(broken / "store" / "4328" / "x.json").write_text("{not json")
try:
    build(L1, broken)
    check("a broken store file stops the run", False, "no error")
except ValueError:
    check("a broken store file stops the run", True)

# 7. pruning: only the seasons past KEEP_SEASONS go
st = ma.Store()
for y in range(2010, 2022):
    st.put({"id": str(y), "lg": "4328", "s": f"{y}-{y + 1}", "t": f"{y}-09-01T15:00:00Z", "h": "1", "a": "2", "hn": "", "an": "", "hs": "1",
            "as": "0", "st": "FT", "r": "", "sp": "Soccer", "pp": False, "src": "tsdb"})
check("prune drops the oldest seasons only", st.prune(None) == 12 - ma.KEEP_SEASONS and ("4328", "2021-2022") in st.leagues)

# 8. the live window: nothing live, no request; a game in play is asked
calls = []
sys.modules["team_ids"] = SimpleNamespace(API="x/", STATS={"thesportsdb": 0},
                                         fetch=lambda url, pause=0: calls.append(url) or {"events": [ev("2", "20", "10", future, "1", "0", "2H")]})
note = Path(tempfile.mkdtemp()) / "note.json"
live_out = note.parent / "live.json"
ma.live(SimpleNamespace(prev=str(o9), out=str(live_out), note=str(note)))
check("nothing live: no request, no patch", calls == [] and not live_out.exists() and json.loads(note.read_text())["live_games"] == 0)
now = ma.now_utc().replace(microsecond=0)
on = (now - dt.timedelta(minutes=50)).strftime("%Y-%m-%dT%H:%M:%S")
ended = (now - dt.timedelta(hours=2, minutes=50)).strftime("%Y-%m-%dT%H:%M:%S")
long_ago = (now - dt.timedelta(hours=5)).strftime("%Y-%m-%dT%H:%M:%S")
oL = build(leagues_dir([ev("2", "20", "10", on), ev("5", "50", "60", ended), ev("6", "50", "70", long_ago)]), o9)
ma.live(SimpleNamespace(prev=str(oL), out=str(live_out), note=str(note)))
check("in play and ended within 30 minutes are asked, older not", sorted(c.split("=")[-1] for c in calls) == ["2", "5"], calls)
oL2 = build(leagues_dir([]), oL, live=str(live_out), live_note=str(note))
check("the live copy lands in the store", store_events(oL2)["2"]["hs"] == "1" and store_events(oL2)["2"]["st"] == "2H")
check("health.json says the live run", json.loads((oL2 / "health.json").read_text()).get("live_games") == 2)

# 9. the backfill's names
del sys.modules["team_ids"]   # the real one again (no request: online=False)
check("clean_name drops the country and the year", ma.clean_name("Bologna FC 1909 (ITA)") == "Bologna FC" and ma.clean_name("FC Twente '65") == "FC Twente")
check("norm: the same club written two ways", ma.norm("Brighton & Hove Albion FC") == ma.norm("Brighton and Hove Albion"))
nm = ma.Names(None, online=False)
check("a backfill name maps through teams.json", nm.id("FC Bayern München", "4331") == "133664" and nm.id("Olympique de Marseille", "4334") == "133707")
check("a shared common word is not a match (Luton Town is not Ipswich Town)", nm.id("Luton Town FC", "4328") is None)
check("a European cup's names are matched exactly only", nm.id("FC Red Bull Salzburg (AUT)", "4480") is None and nm.id("AC Sparta Praha (CZE)", "4480") is None)
check("the hand file comes first", nm.id("FC Internazionale Milano (ITA)", "4480") == "133681")
calls_ = []
nm2 = ma.Names(None, online=True)
nm2.search = lambda name, lg: calls_.append(name)
for _ in range(5):
    nm2.id("Nowhere United FC", "4328")
check("a name not found is searched once a run, not once a game", len(calls_) == 1, calls_)
nm2.cache = {"Nowhere United": ""}
nm2.asked = set()
nm2.id("Nowhere United FC", "4328")
check("a miss of an earlier run is searched again (once)", len(calls_) == 2, calls_)
names = json.loads((ROOT / ".github/tools/archive_names.json").read_text())
check("archive_names.json maps names to TheSportsDB ids", isinstance(names, dict) and all(re.fullmatch(r"\d{1,7}|", str(v)) for v in names.values()))

# 10. the workflow: the archive after the fixtures, the live run alone on its timer, no key, no request in «archive»
wf = (ROOT / ".github/workflows/league-fixtures.yml").read_text()
check("the live timer runs every 15 minutes", "*/15 * * * *" in wf)
check("the fixtures job does not run on the live timer", "github.event.schedule == '23 */6 * * *'" in wf.split("fixtures:")[1].split("steps:")[0])
check("the archive job follows the fixtures, red or green", "needs: fixtures" in wf and "always() && needs.fixtures.result != 'cancelled'" in wf)
check("the archive pushes only data-archive", re.findall(r"push -q?f\S* .*?(data-\w+)", wf.split("archive:")[-1]) == ["data-archive"], wf[-400:])
src = (ROOT / ".github/tools/match_archive.py").read_text()
check("build asks no network", "urlopen" not in src.split("def build(")[1].split("\ndef ")[0] and "fetch(" not in src.split("def build(")[1].split("\ndef ")[0])
check(f"the live run asks at most {ma.LIVE_MAX}, {ma.LIVE_GAP} s apart (the free key's 30 a minute)", ma.LIVE_MAX <= 40 and 60 / ma.LIVE_GAP <= 30)
check("no Israel, no Western Sahara in the archive's names", not re.search(r"israel|western sahara|إسرائيل|الصحراء الغربية", src + wf, re.I))


# 11. history: TheSportsDB mocked (a season of 4 clubs = 12 games, 2 a round); the season list capped, the rounds fill it; a complete past
# season is not asked again; the Wikipedia check compares the scores
def fake_tsdb(capped=2):
    games = {}
    clubs = ["1", "2", "3", "4"]
    n = 0
    for season in ("2024-2025", "2025-2026", "2026-2027"):
        for i, h in enumerate(clubs):
            for j, a in enumerate(clubs):
                if h != a:
                    n += 1
                    rnd = (n - 1) % 6 + 1
                    games.setdefault(season, []).append({"idEvent": f"{season[:4]}{n}", "idLeague": "4668", "strSeason": season,
                        "idHomeTeam": h, "idAwayTeam": a, "strHomeTeam": "Al-" + h, "strAwayTeam": "Al-" + a, "intHomeScore": "1",
                        "intAwayScore": "0", "strStatus": "FT", "dateEvent": f"{season[:4]}-09-{rnd:02d}", "strTimestamp": f"{season[:4]}-09-{rnd:02d}T18:00:00",
                        "intRound": str(rnd), "strSport": "Soccer"})
    asked = []

    def fetch(url, pause=0):
        asked.append(url)
        q = dict(x.split("=", 1) for x in url.split("?", 1)[1].split("&"))
        if "search_all_seasons" in url:
            return {"seasons": [{"strSeason": s} for s in games]}
        evs = games.get(q.get("s"), [])
        if "eventsseason" in url:
            return {"events": evs[:capped]}
        if "eventsround" in url:
            return {"events": [e for e in evs if e["intRound"] == q["r"]] or None}
        return {}
    return fetch, asked


fetch, asked = fake_tsdb()
sys.modules["team_ids"] = SimpleNamespace(API="x/", STATS={"thesportsdb": 0}, PAID=False, redact=str, fetch=fetch, team_key=lambda n: n.lower(),
                                         same_team=lambda a, b: a.lower() == b.lower())
saved = ma.HISTORY
ma.HISTORY = [("4668", "Saudi Pro League", 4)]
tmp = Path(tempfile.mkdtemp())
hargs = lambda: SimpleNamespace(out=str(tmp / "h.json"), report=str(tmp / "r.json"), state=str(tmp / "state.json"), leagues="", seasons=3,
                                budget=1000, pace=0, days=False, check=False)
ma.history(hargs())
rep_ = json.loads((tmp / "r.json").read_text())
check("history: every season read in full through the rounds (12 of 12)", all(v["games"] == 12 and v["finished"] == 12 and v["expected"] == 12
      for v in rep_["4668"]["seasons"].values()), rep_)
check("history: the rounds stop once the season is full", max(int(u.split("r=")[1].split("&")[0]) for u in asked if "eventsround" in u) <= 6, asked)
first = tmp / "first.json"
first.write_text((tmp / "h.json").read_text())
n1 = len(asked)
ma.history(hargs())
again = [u for u in asked[n1:] if "s=2024-2025" in u]
check("history: a complete past season is not asked again; the current one is", again == [] and any("s=2026-2027" in u for u in asked[n1:]))
def fetch404(url, pause=0):
    if "eventsround" in url:
        raise urllib.error.HTTPError(url, 404, "Not Found", {}, None)
    return fetch(url, pause)
sys.modules["team_ids"].fetch = fetch404
ma.history(SimpleNamespace(out=str(tmp / "h404.json"), report=str(tmp / "r404.json"), state=None, leagues="", seasons=3, budget=1000, pace=0,
                           days=False, check=False))
r404 = json.loads((tmp / "r404.json").read_text())
check("history: a 404 from a round is an empty answer, counted, not a failed league", r404["requests"]["errors"].get("eventsround.php", 0) > 0
      and "4668" in r404, r404.get("requests"))
sys.modules["team_ids"].fetch = fetch
check("history: the second run gives the current season only", {e["strSeason"] for e in json.loads((tmp / "h.json").read_text())["events"]} == {"2026-2027"})
oH = build(leagues_dir([]), o9, history=str(first), history_state=str(tmp / "state.json"), history_report=str(tmp / "r.json"))
check("history's games land in the store and its files are kept", len([e for e in store_events(oH).values() if e["lg"] == "4668"]) == 36
      and (oH / "history.json").is_file() and (oH / "history-report.json").is_file())
check("history: results/4668.json, the Saudi league's last results", len(json.loads((oH / "results" / "4668.json").read_text())["results"]) == 30)
table = {("Al-1", "Al-2"): ("1", "0"), ("Al-2", "Al-1"): ("2", "2")}
real_teams_table = ma.teams_table   # back again for the club names below
ma.teams_table = lambda: {}
ma.wiki_results = lambda title: (table, None)
games = json.loads(first.read_text())["events"]
chk = ma.wiki_check([e for e in games if e["strSeason"] == "2024-2025"])
c = chk["4668 2024-2025"]
check("the Wikipedia check: same, different and missing scores counted", c["same"] == 1 and c["differ"] == 1 and c["not_in_wiki"] == 10, c)
check("the Wikipedia check names the page", c["page"] == "2024–25 Saudi Pro League")
ma.HISTORY = saved
check("HISTORY puts Saudi first and expects 306 games a season since 2023-24",
      ma.HISTORY[0][0] == "4668" and ma.expected(ma.HISTORY[0][2], "2024-2025") == (306, True) and ma.expected(ma.HISTORY[0][2], "2022-2023") == (240, True))
check("«auto» leagues: expected from the clubs seen, never a sure count", ma.expected("auto", "2024-2025", 12) == (132, False))
check("openfootball's rounds: a number from «Matchday 7», a knockout's words kept", ma.round_of("League, Matchday 7") == "7"
      and ma.round_of("Quarter-finals") == "Quarter-finals")
check("calendar-year leagues (MLS) read by year", ma.calendar_years(["2024-25", "2025-26"]) == ["2024", "2025", "2026"])
del sys.modules["team_ids"]


# 12. the followed leagues' health; the matrix's plan and merge
stH = ma.Store()
nowH = ma.now_utc()
def put_(i, days, scored_):
    t = ma.iso(nowH + dt.timedelta(days=days))
    stH.put({"id": i, "lg": "4668", "s": "2026-2027", "t": t, "h": "1", "a": "2", "hn": "", "an": "", "hs": "1" if scored_ else None,
             "as": "0" if scored_ else None, "st": "FT" if scored_ else "NS", "r": "", "sp": "Soccer", "pp": False, "src": "tsdb"})
put_("a", -20, True); put_("b", -5, False); put_("c", 5, False)
summ, probs = ma.league_health(stH, nowH, {})
check("a followed league's games played 2-10 days ago without a result are a problem", any("Saudi Pro League (4668)" in p and "have no result" in p for p in probs), probs)
put_("b", -5, True)
summ, probs = ma.league_health(stH, nowH, {"4668": {"2024-2025": {"expected": 306, "expected_sure": True, "finished": 300, "current": False}}})
check("results in the last 10 days: no freshness problem", not any("have no result" in p for p in probs if "4668" in p), probs)
stB = ma.Store()
stB.put({"id": "z", "lg": "4668", "s": "2026-2027", "t": ma.iso(nowH - dt.timedelta(days=16)), "h": "1", "a": "2", "hn": "", "an": "", "hs": "1",
         "as": "0", "st": "FT", "r": "", "sp": "Soccer", "pp": False, "src": "tsdb"})
check("an international break (no game for 16 days) is no problem", not any("4668" in p for p in ma.league_health(stB, nowH, {})[1]))
check("a past season short of its sure count is a problem", any("2024-2025: 300 results of 306" in p for p in probs), probs)
check("health lists every followed league with its newest result", summ["4668"]["results_10d"] == 1 and summ["4668"]["last_result"] and len(summ) == len(ma.HISTORY))
import io, contextlib
buf = io.StringIO()
with contextlib.redirect_stdout(buf):
    ma.plan(SimpleNamespace(leagues=""))
plan_ = json.loads(buf.getvalue())
check("the matrix: every followed league, Saudi first", plan_["league"][0] == "4668" and len(plan_["league"]) == len(ma.HISTORY))
buf = io.StringIO()
with contextlib.redirect_stdout(buf):
    ma.plan(SimpleNamespace(leagues="4339, 4668"))
check("the matrix of a rerun: only the leagues asked for, in HISTORY's order", json.loads(buf.getvalue())["league"] == ["4668", "4339"])
md = Path(tempfile.mkdtemp())
(md / "history-4668").mkdir()
(md / "history-4668" / "games.json").write_text(json.dumps({"events": [{"idEvent": "1"}]}))
(md / "history-4668" / "state.json").write_text(json.dumps({"4668": {"2025-2026": {"complete": True}}, "4339": {"x": {}}}))
(md / "history-4668" / "report.json").write_text(json.dumps({"4668": {"name": "Saudi"}, "requests": {"thesportsdb": 3}}))
prevst = md / "prev.json"
prevst.write_text(json.dumps({"4339": {"2024-2025": {"complete": True}}}))
ma.merge_history(SimpleNamespace(dir=str(md), state=str(prevst), expect="4668,4339", out=str(md / "g.json"), state_out=str(md / "s.json"),
                                 report=str(md / "r.json")))
mst, mrp = json.loads((md / "s.json").read_text()), json.loads((md / "r.json").read_text())
check("merge: a league's job replaces only its own seasons; the others' stay", mst["4668"]["2025-2026"]["complete"] and mst["4339"] == {"2024-2025": {"complete": True}}, mst)
check("merge: a league whose job failed is listed (and rerun by itself)", mrp["failed"] == ["history-4339"], mrp)
src_ti = (ROOT / ".github/tools/team_ids.py").read_text()
check("the key comes only from THESPORTSDB_KEY, the free 123 without it, and is taken out of every error",
      'os.environ.get("THESPORTSDB_KEY")' in src_ti and 'redact(url)' in src_ti and '"123"' in src_ti)


# 13. the owner's issue (archive_health.py): the problems, the two copies compared, one issue opened, updated, closed
spec2 = importlib.util.spec_from_file_location("archive_health", ROOT / ".github/tools/archive_health.py")
ah = importlib.util.module_from_spec(spec2)
spec2.loader.exec_module(ah)
hf = Path(tempfile.mkdtemp()) / "health.json"
hf.write_text(json.dumps({"problems": ["Saudi Pro League (4668): 9 games in the last 10 days, none with a result"]}))
ah.count_events = lambda u, b, f: {"a": 100, "b": 98}[b]
pr = ah.problems([("x/urtv-data", "a", "football/archive"), ("x/UrTV", "b", "")], str(hf))
check("health: the archive's own problems and the two copies differing", len(pr) == 2 and "differ" in pr[1] and "100" in pr[1], pr)
ah.count_events = lambda u, b, f: 100
check("health: the same games in both copies is no problem", ah.problems([("x/a", "a", ""), ("x/b", "b", "")], None) == [])
calls, state_ = [], {"open": []}
def fake_gh(*a):
    calls.append(a)
    if a[:2] == ("issue", "list"):
        return SimpleNamespace(returncode=0, stdout=json.dumps(state_["open"]), stderr="")
    if a[:2] == ("issue", "create"):
        state_["open"] = [{"number": 7, "body": a[a.index("--body") + 1]}]
    return SimpleNamespace(returncode=0, stdout="", stderr="")
ah.gh = fake_gh
ah.issue("problem one")
check("issue: opened once with the label", sum(1 for c in calls if c[:2] == ("issue", "create")) == 1 and any("data-health" in c for c in calls if c[:2] == ("issue", "create")))
calls.clear(); ah.issue("problem one")
check("issue: the same problems again change nothing (no mail)", not any(c[:2] in (("issue", "create"), ("issue", "edit")) for c in calls), calls)
calls.clear(); ah.issue("problem two")
check("issue: other problems update the one issue", any(c[:2] == ("issue", "edit") for c in calls) and not any(c[:2] == ("issue", "create") for c in calls))
calls.clear(); ah.issue("")
check("issue: healthy again closes it", any(c[:2] == ("issue", "close") for c in calls))
wf2 = (ROOT / ".github/workflows/league-fixtures.yml").read_text()
check("data-archive copies urtv-data's archive unchanged (builds only when it cannot be read)", "mirror=true" in wf2 and "steps.src.outputs.mirror != 'true'" in wf2)
check("the workflow's actions are pinned to a commit and run on ubuntu-24.04", not re.search(r"uses: actions/\w+@v\d", wf2) and "ubuntu-latest" not in wf2)

wf3 = (ROOT / ".github/workflows/archive-mirror.yml").read_text()
check("Archive mirror: its own timer, off the quarter hours, not behind the fixtures job", "'7,22,37,52 * * * *'" in wf3 and "needs:" not in wf3)
check("Archive mirror: one writer of data-archive with League fixtures' archive job", "group: data-archive" in wf3 and "group: data-archive" in wf2)
check("Archive mirror: copies urtv-data unchanged, then the count check and the one issue", "tshi-dev/urtv-data data" in wf3
      and "archive_health.py --issue" in wf3 and not re.search(r"uses: actions/\w+@v\d", wf3) and "ubuntu-24.04" in wf3)
keep = next((l.strip().split("   #")[0] for l in wf3.splitlines() if "prev/f1" in l), "")
def copied(theirs):   # the very line of the job, in a folder of its own
    with tempfile.TemporaryDirectory() as d:
        for f in ["prev/f1/next.json"] + ["out/f1/next.json"] * theirs: Path(d, f).parent.mkdir(parents=True, exist_ok=True); Path(d, f).write_text(f[:4])
        Path(d, "out").mkdir(exist_ok=True); subprocess.run(["bash", "-ec", keep], cwd=d, check=True); return Path(d, "out/f1/next.json").read_text()
check("R-782: Archive mirror: the Formula 1 file, made here once a day, stays through each copy; one from urtv-data wins",
      keep and wf3.index('cp -r "$t/football/archive/." out/') < wf3.index("prev/f1") < wf3.index("diff -rq prev out") and copied(0) == "prev" and copied(1) == "out/", keep)
doc = (ROOT / "docs/MATCH-ARCHIVE.md").read_text()
check("docs/MATCH-ARCHIVE.md describes every file a client reads", all(x in doc for x in ("index.json", "teams/&lt;teamId&gt;.json",
      "h2h/&lt;lowId&gt;-&lt;highId&gt;.json", "results/&lt;leagueId&gt;.json", "store/&lt;leagueId&gt;/&lt;season&gt;.json")))
check("the doc's format number is the code's", f"now `{ma.V}`" in doc and f"at most {ma.LAST}" in doc and f"at most {ma.RESULTS_MAX}" in doc)

# 4.4 issue #70: TheSportsDB listed MLS games of 2026 under «2026» and again under «2026-2027» (the same ids); the second copy stayed «NS»
# after the first got its result, so the health check counted «games played with no result». One copy per id, the one with a result.
import datetime as _dt   # noqa: E402
ago = lambda d: (_dt.datetime.now(_dt.timezone.utc) - _dt.timedelta(days=d)).strftime("%Y-%m-%dT%H:%M:%S")
mls = [ev("m1", "1", "2", ago(4), "3", "2", "FT", lg="4346", season="2026"), ev("m2", "3", "4", ago(3), "2", "1", "FT", lg="4346", season="2026"),
       ev("m3", "5", "6", ago(5), "1", "0", "FT", lg="4346", season="2026")]
stale = [ev("m1", "1", "2", ago(4), lg="4346", season="2026-2027"), ev("m2", "3", "4", ago(3), lg="4346", season="2026-2027")]
st = ma.Store()   # the store as urtv-data has it now: both copies (a load of two files)
for e in mls + stale:
    c = ma.compact(e)
    st.leagues.setdefault((c["lg"], c["s"]), {})[c["id"]] = c
gone = st.dedupe()
ids = {k: s_ for (lg, s_), b in st.leagues.items() for k in b}
check("#70 dedupe: a game under two seasons is kept once, the copy with its result (the stale «NS» one goes)", gone == 2 and st.total() == 3
      and all(st.leagues[("4346", "2026")][k]["st"] == "FT" for k in ("m1", "m2")) and ("4346", "2026-2027") not in st.leagues, (gone, ids))
st2 = ma.Store()   # the next run: the result first, then the stale copy under the other label: refused, never a step back
for e in mls + stale:
    st2.put(ma.compact(e))
check("#70 put: a stale copy under another season never replaces the one with a result, and is not stored twice",
      st2.total() == 3 and all(e_["st"] == "FT" for e_ in st2.events()), [(k, e_["s"], e_["st"]) for (lg, s_), b in st2.leagues.items() for k, e_ in b.items()])
st3 = ma.Store()   # the other way: the season label moves with a newer report (same or better stage): moved, one copy
st3.put(ma.compact(stale[0])); st3.put(ma.compact(mls[0]))
check("#70 put: the newer copy with a result moves the game to its season (one copy)", st3.total() == 1 and ("4346", "2026") in st3.leagues and not st3.leagues.get(("4346", "2026-2027")))
prev70 = Path(tempfile.mkdtemp())   # a whole build on a store with the duplicates: no «without result», nothing «shrank»
(prev70 / "store/4346").mkdir(parents=True)
for season, evs in (("2026", mls), ("2026-2027", stale)):
    (prev70 / f"store/4346/{season}.json").write_text(json.dumps({"id": "4346", "season": season, "league": "American Major League Soccer",
                                                                    "events": {e["idEvent"]: ma.compact(e) for e in evs}}))
o70 = build(leagues_dir([], lg="4346"), prev70)
h70 = json.loads((o70 / "health.json").read_text())
check("#70 build: the duplicates go (not a «store shrank» failure), and MLS has no game «without result»", h70["followed"]["4346"]["without_result"] == 0
      and not any("4346" in p_ for p_ in h70["problems"]) and len(store_events(o70)) == 3, {k: h70[k] for k in ("problems", "events")})
# 4.4 review F90: the duplicates arriving through put() during a whole build (the store has both copies, the feed brings the game under the
# other label with its result): put() removes a copy while the other is updated in place, so the store is one smaller; that removal must count
# as dropped, or the «store shrank» guard stops the build and nothing is pushed (urtv-data's archive froze on d6da764)
for label in ("2026-2027", "2026"):
    prevF = Path(tempfile.mkdtemp())
    (prevF / "store/4346").mkdir(parents=True)
    for season, evs in (("2026", mls), ("2026-2027", stale)):
        (prevF / f"store/4346/{season}.json").write_text(json.dumps({"id": "4346", "season": season, "league": "American Major League Soccer",
                                                                      "events": {e["idEvent"]: ma.compact(e) for e in evs}}))
    fed = [ev("m1", "1", "2", ago(4), "3", "2", "FT", lg="4346", season=label), ev("m2", "3", "4", ago(3), "2", "1", "FT", lg="4346", season=label)]
    try:
        oF = build(leagues_dir(fed, lg="4346"), prevF)
        ok, why = True, ""
    except SystemExit as x:
        ok, why = False, str(x)
    hF = json.loads((oF / "health.json").read_text()) if ok else {}
    check(f"F90: a whole build with the duplicates arriving through put() under «{label}»: no «store shrank» stop, one copy each, nothing without result",
          ok and len(store_events(oF)) == 3 and hF["followed"]["4346"]["without_result"] == 0, why or hF.get("problems"))
# R-912: one club under two ids (Espanyol): the stored games come under one, the copy the backfill wrote of the same game goes, the build does not stop
twice = {"e1": dict(ma.compact(ev("e1", "133734", "10", ago(9), "2", "1", "FT", lg="4335")), src="tsdb"),
         "e2": dict(ma.compact(ev("e2", "20", "133734", ago(8), "0", "0", "FT", lg="4335")), src="tsdb")}
other = dict(twice["e1"], id="", h="138279", hn="RCD Espanyol de Barcelona", src="openfootball")
twice[ma.key_of(other)] = other
prevE = Path(tempfile.mkdtemp())
(prevE / "store/4335").mkdir(parents=True)
(prevE / "store/4335/2026-2027.json").write_text(json.dumps({"id": "4335", "season": "2026-2027", "league": "Spanish La Liga", "events": twice}))
try:
    oE = build(leagues_dir([ev("e3", "138279", "30", ago(7), "1", "0", "FT", lg="4335")], lg="4335"), prevE)
    sE, why = store_events(oE), ""
except SystemExit as x:
    sE, why = {}, str(x)
ids = {e["h"] for e in sE.values()} | {e["a"] for e in sE.values()}
check("R-912: a club TheSportsDB has twice is one club, its doubled game one row, and the build goes on", sorted(sE) == ["e1", "e2", "e3"] and "138279" not in ids and "133734" in ids, why or sE)
tE = {r["id"]: r["p"] for r in json.loads((oE / "sports/4335.json").read_text())["table"]} if sE else {}
check("R-912: …and the table counts each of its games once", tE.get("133734") == 3 and tE.get("10") == 1, tE)
ixE = json.loads((oE / "index.json").read_text()) if sE else {"leagues": {}, "teams": {}}
check("…and the index has it once", "133734" in ixE["teams"] and "138279" not in ixE["teams"], list(ixE["teams"]))
check("every competition the archive can hold has an Arabic and an English name (a league page showed «#4482»)",
      all(ma.LEAGUE_AR.get(x) for x in ("4481", "4482", "4483", "4484", "4485", "4490", "4506", "4520", "4720", "5071", "5520", "5649", "5650"))
      and all(ma.Store().name(x) for x in ("4481", "4482", "4483", "4484", "4485", "4490", "4506", "4720", "5071", "5520", "5650")))
# 4.4 the Arabic names of the teams teams.json has none for (.github/tools/club_ar.json, Wikidata CC0): the file, and where a name of it lands
club_text = (ROOT / ".github/tools/club_ar.json").read_text(encoding="utf-8")
club_ar = json.loads(club_text)
check("club_ar.json: ids in number order, one team per line", list(club_ar) == sorted(club_ar, key=int) and len(club_text.splitlines()) == len(club_ar) + 2)
word = "[\u0621-\u063a\u0641-\u064a]+"   # Arabic letters only: no digit, bracket, dash or quote mark
wrong = {i: c for i, c in club_ar.items() if set(c) != {"ar", "en", "q"} or not re.fullmatch(f"{word}( {word})*", c["ar"])
         or not re.fullmatch(r"Q[1-9]\d*", c["q"]) or not c["en"].strip()}
check("club_ar.json: every team has an Arabic name, an English one and its Wikidata item", club_ar and not wrong, wrong)
check("club_ar.json: no Wikidata item twice", len({c["q"] for c in club_ar.values()}) == len(club_ar))
# the archive's own names of a few of them (index.json, 24 Dec 2026)
ARCHIVE_EN = {"133642": "Rangers", "133970": "SV Salzburg", "134033": "Olimpija Ljubljana", "136402": "Wydad Casablanca", "136404": "Raja Casablanca",
              "136475": "DR Congo", "136480": "Congo", "137425": "RS Berkane", "139016": "Al-Shorta SC", "139094": "Al-Hilal Omdurman",
              "139529": "Al-Faisaly SC", "140375": "Al-Zawraa", "140405": "Al-Ain", "141296": "Al-Quwa Al-Jawiya"}
check("club_ar.json: a team's en is the archive's name of that id", {i: club_ar.get(i, {}).get("en") for i in ARCHIVE_EN} == ARCHIVE_EN,
      {i: club_ar.get(i, {}).get("en") for i in ARCHIVE_EN})
ma.teams_table = real_teams_table
reviewed = ma.teams_table()
check("club_ar.json: only teams teams.json has no Arabic name for", len(reviewed) > 300 and not [i for i in club_ar if reviewed.get(i, {}).get("ar")])
oN = build(leagues_dir([ev("n1", "140375", "141296", past, "2", "0", "FT", lg="5056"), ev("n2", "140375", "999999", future, lg="5056")], lg="5056"), empty)
iN = json.loads((oN / "index.json").read_text())["teams"]
check("a team without a teams.json name gets it in index.json", iN["140375"]["ar"] == "الزوراء" and iN["141296"]["ar"] == "القوة الجوية", iN)
check("its English name stays the game's own", iN["140375"]["en"] == "T140375", iN["140375"])
check("a team in neither file keeps an empty ar", iN["999999"]["ar"] == "", iN["999999"])
check("and in teams/<id>.json", json.loads((oN / "teams/140375.json").read_text())["ar"] == "الزوراء")
check("and in the league's table", {r["id"]: r["ar"] for r in json.loads((oN / "sports/5056.json").read_text())["table"]}
      == {"140375": "الزوراء", "141296": "القوة الجوية"})
keep_file = ma.CLUB_AR
ma.CLUB_AR = Path(tempfile.mkdtemp()) / "club_ar.json"
ma.CLUB_AR.write_text(json.dumps({"136013": {"ar": "اسم آخر", "en": "Al-Hilal", "q": "Q1"}}), encoding="utf-8")
oR = build(leagues_dir([ev("r1", "136013", "140375", past, "1", "0", "FT", lg="4668")], lg="4668"), empty)
check("a reviewed name of teams.json always wins", json.loads((oR / "index.json").read_text())["teams"]["136013"]["ar"] == "الهلال"
      and json.loads((oR / "teams/136013.json").read_text())["ar"] == "الهلال"
      and {r["id"]: r["ar"] for r in json.loads((oR / "sports/4668.json").read_text())["table"]}.get("136013") == "الهلال")
ma.CLUB_AR.write_text("{not json", encoding="utf-8")
check("a broken club_ar.json leaves the reviewed names, never stops the run", ma.with_club_ar(reviewed) == reviewed)
ma.CLUB_AR = keep_file
check("the Moroccan league has its Arabic name", ma.LEAGUE_AR.get("4520") == "الدوري المغربي")
# R-919 a game the source stopped telling about: the word it stopped at, and what the files say of it
def froze(i, st, hs="2", as_="1", hours=30, h="10", a="20", **k):
    return dict(ev(i, h, a, (now - dt.timedelta(hours=hours)).strftime("%Y-%m-%dT%H:%M:%S"), hs, as_, st, lg="4483"), intRound="32", **k)
words = {"z1": ("", "FT"), "z2": ("ET", "AET"), "z3": ("P", "PEN"), "z4": ("AWD", "FT"), "z5": ("Q3", "Q3"), "z6": ("1H", "1H"), "z7": ("2H", "2H"), "z8": ("HT", "HT"), "z9": ("ABD", "ABD")}
oZ = build(leagues_dir([froze(i, st, hours=30 + 24 * k, h=str(100 + k), a=str(200 + k)) for k, (i, (st, _)) in enumerate(words.items())]
                       + [froze("y1", "", hours=5, h="300", a="301"), froze("y2", "AWD", "0", "0", h="302", a="303")], lg="4483"), empty)
sZ = store_events(oZ)
check("R-919: over 6 hours old with a score, no word, ET, P or an award is a result; a game stopped in the middle keeps the source's word", {i: sZ[i]["st"] for i in words} == {i: w for i, (_, w) in words.items()}
      and sZ["z3"]["was"] == "P" and "was" not in sZ["z5"], {i: sZ[i]["st"] for i in words})
check("R-919: …a game of five hours ago is left as it is, and a level award is no result", sZ["y1"]["st"] == "" and sZ["y2"]["st"] == "AWD")
last_ = lambda o, t: [x["id"] for x in json.loads((o / f"teams/{t}.json").read_text())["last"]]
check("R-919: a cup game with no word is its club's last result, one stopped at Q3 is not", last_(oZ, "100") == ["z1"] and last_(oZ, "102") == ["z3"] and last_(oZ, "104") == [])
check("R-919: health.json names the stopped ones, the newest first", json.loads((oZ / "health.json").read_text())["stopped"] == ["z5", "z6", "z7", "z8"])
oZ2 = build(leagues_dir([froze("z3", "P", hours=78, h="102", a="202")], lg="4483"), oZ)
check("R-919: the next run changes nothing", store_events(oZ2) == sZ and json.loads((oZ2 / "health.json").read_text())["updated_events"] == 0, json.loads((oZ2 / "health.json").read_text())["updated_events"])
oZ3 = build(leagues_dir([froze("z2", "ET", "3", "1", hours=54, h="101", a="201"), froze("z3", "FT", "3", "3", hours=78, h="102", a="202")], lg="4483"), oZ)
check("R-919: a newer copy still lands, a later score of extra time and the source's last word", store_events(oZ3)["z2"]["hs"] == "3" and store_events(oZ3)["z3"]["st"] == "FT" and "was" not in store_events(oZ3)["z3"])
lateg = (now - dt.timedelta(hours=100)).strftime("%Y-%m-%dT%H:%M:%S")
oQ = build(leagues_dir([ev("q1", "1", "2", lateg), ev("q2", "3", "4", lateg, "9", "8", "Q1"), ev("q3", "5", "6", lateg, "1", "0", "FT"), ev("q4", "7", "8", lateg, st="CANC"),
                        ev("q5", "9", "10", on, "1", "0", "1H"), ev("q6", "11", "12", ended, "1", "1", "P"), ev("q7", "13", "14", lateg, "1", "1", "P")]), empty)
calls.clear()
keep_ti = sys.modules.get("team_ids")
sys.modules["team_ids"] = SimpleNamespace(API="x/", STATS={"thesportsdb": 0}, fetch=lambda url, pause=0: calls.append(url) or {"events": [
    ev(url.split("=")[-1], "3", "4", lateg, "110", "101", "FT")] if url.endswith("q2") else []})
patch = note.parent / "again.json"
ma.again(SimpleNamespace(prev=str(oQ), out=str(patch)))
check("R-919: every past game without its end is asked by its id, those with a score first; not a finished, called-off or running one", [c.split("=")[-1] for c in calls][2:] == ["q1"]
      and {c.split("=")[-1] for c in calls[:2]} == {"q2", "q7"}, calls)
oQ2 = build(leagues_dir([]), oQ, live=str(patch))
check("R-919: …and its end lands through build --live", store_events(oQ2)["q2"]["hs"] == "110" and last_(oQ2, "3") == ["q2"] and json.loads((oQ2 / "health.json").read_text())["stopped"] == [])
many = ma.Store()
many.leagues = {("1", "2"): {str(i): {"id": str(i), "lg": "1", "s": "2", "t": lateg + "Z", "h": "1", "a": "2", "hs": None, "as": None, "st": "NS"} for i in range(100)}}
many.write(note.parent / "many", note.parent / "none", "x")
calls.clear()
ma.again(SimpleNamespace(prev=str(note.parent / "many"), out=str(patch)))
check("R-919: at most AGAIN_MAX requests a run", len(calls) == ma.AGAIN_MAX, len(calls))
sys.modules.pop("team_ids") if keep_ti is None else sys.modules.update(team_ids=keep_ti)

# R-938 one game under two ids with its clubs the other way round
d1, d2 = "2026-11-12T15:00:00", "2026-04-19T15:00:00"
oT = build(leagues_dir([ev("51", "1", "2", d1, "1", "4", "FT"), ev("52", "2", "1", d1, "1", "4", "FT"), ev("53", "1", "2", d2, "1", "1", "FT"), ev("54", "3", "4", d1, "1", "0", "FT"),
                        ev("55", "4", "3", d1), ev("56", "5", "6", d1, "1", "0", "FT"), ev("57", "5", "6", d2, "1", "0", "FT")]), empty)
check("R-938: one copy stays: the one whose home side is not the other game's too, or the finished one", sorted(store_events(oT)) == ["52", "53", "54", "56", "57"], sorted(store_events(oT)))
oT2 = build(leagues_dir([ev("51", "1", "2", d1, "1", "4", "FT")]), oT)
check("R-938: the copy the source sends again goes again, and the build does not stop", sorted(store_events(oT2)) == ["52", "53", "54", "56", "57"])

# R-941 games the source has wrong, by hand
fx = json.loads((ROOT / ".github/tools/archive_fixes.json").read_text(encoding="utf-8"))
check("R-941: every hand-corrected game says why and where it was read", fx and ma.fixes() == fx and all(x["why"] and i.isdigit() and x["lg"] and x["s"] for i, x in fx.items()))
keep_fixes = ma.FIXES
ma.FIXES = note.parent / "fixes.json"
ma.FIXES.write_text(json.dumps({"61": {"set": {"a": "9", "an": "T9"}, "src": "https://a"}, "62": {"set": {"hs": "0", "as": "3"}, "src": "https://a"}}))
prevX = build(leagues_dir([ev("61", "1", "2", d1, "1", "0", "FT"), ev("62", "3", "4", d1, "2", "1", "FT")]), empty)
check("R-941: a corrected game comes in corrected: another club, an awarded score", (store_events(prevX)["61"]["a"], store_events(prevX)["62"]["as"]) == ("9", "3") and last_(prevX, "9") == ["61"] and not (prevX / "teams/2.json").exists())
again_ = build(leagues_dir([ev("62", "3", "4", d1, "2", "1", "FT")]), prevX)
check("R-941: …and the source's old copy does not undo it", store_events(again_)["62"]["as"] == "3" and json.loads((again_ / "health.json").read_text())["updated_events"] == 0)
for bad_ in ({"set": {"t": "x"}, "src": "https://a"}, {"set": {"hs": "1"}}, {"src": "https://a"}):
    ma.FIXES.write_text(json.dumps({"1": bad_}))
    try:
        ma.fixes(); ok = False
    except ValueError:
        ok = True
    check(f"R-941: a wrong correction is refused: {bad_}", ok)
ma.FIXES = keep_fixes

# R-944 two clubs called «العروبة», and names that were written by sound
check("R-944: the Emirates' club has its country, the Saudi one its name alone", club_ar["142320"]["ar"] == "العروبة الإماراتي" and reviewed["149111"]["ar"] == "العروبة")
import name_ar   # noqa: E402
ours_ = {**{i: r["ar"] for i, r in reviewed.items() if r.get("ar")}, **{i: c["ar"] for i, c in club_ar.items()}}
check("R-944: no other club has the name of one added now, and each name says the club's", all(name_ar.club(club_ar[i]["en"], club_ar[i]["ar"]) == club_ar[i]["ar"] and list(ours_.values()).count(club_ar[i]["ar"]) == 1
      for i in ("135977", "136857", "137790", "137792", "137897", "138025", "138086", "138241", "138822", "138823", "138827", "139503", "140353", "142515", "144250", "147035", "147036", "147562", "147875",
                "150225", "150488", "152523", "153208", "142320")))
# 4.4 the goals' files are made by another tool: a build carries them over
(prevX / "goals/4328").mkdir(parents=True)
(prevX / "goals/4328/2026-2027.json").write_text('{"v":1}')
check("a build carries goals/ over as it is", (build(leagues_dir([]), prevX) / "goals/4328/2026-2027.json").read_text() == '{"v":1}')
print("\n%s" % ("ALL PASS" if not failed else f"{failed} FAILED"))
sys.exit(1 if failed else 0)
