#!/usr/bin/env python3
"""4.3.3 The data files' host (docs/DATA-HOST.md): tshi-dev/urtv-data first, the old data branch of this repository second, one map in the
screensaver, the launcher and the page, and every reader of a data file going through it. Runs DataHost on a plain JVM against a local server."""
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
fails = []


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  [{detail}]"))
    if not ok:
        fails.append(name)


def read(p):
    return Path(p).read_text(encoding="utf-8")


app, home, page = read(APP / "DataHost.java"), read(HOME / "DataHost.java"), read(ROOT / "src/template.html")
check("the launcher's DataHost is the screensaver's, the package and its own name aside",
      app.split("final class DataHost", 1)[1] == home.split("final class DataHost", 1)[1])
jmap = re.findall(r'\{"([^"]+)", "([^"]+)"\}', app)
pmap = re.findall(r"\['([^']+)', '([^']+)'\]", page.split("const DATA_MAP = ", 1)[1].split(";", 1)[0])
check("the page's DATA_MAP is the apps' MAP, in the same order", jmap == pmap and len(jmap) == 7, (jmap, pmap))
check("the same two hosts in the apps and the page",
      'OLD = "https://raw.githubusercontent.com/tshi-dev/UrTV/"' in app and 'NEW = "https://raw.githubusercontent.com/tshi-dev/urtv-data/data/"' in app
      and "DATA_OLD = 'https://raw.githubusercontent.com/tshi-dev/UrTV/', DATA_NEW = 'https://raw.githubusercontent.com/tshi-dev/urtv-data/data/'" in page)
check("the last door is the same in the apps and the page", 'DOOR = "https://data.urtv.tv/"' in app and "DATA_DOOR = 'https://data.urtv.tv/'" in page)
check("the quiz's folder comes before the other games' in the map", [m[0] for m in jmap].index("data-games/quiz/") < [m[0] for m in jmap].index("data-games/games/"))

# every reader of a data branch goes through the map; the old address stays in the code as the fallback
readers = {
    APP / "GameData.java": "DataHost.get(BASE + name + \".json\"",
    APP / "QuizBank.java": "DataHost.get(url,",   # the rev and the versioned file go through the same helper
    APP / "SettingsActivity.java": "CatalogueLeagues.URL, 15000, 12000, Bounded.JSON_MAX, 0, false)",   # DataHost.cached: the copy's ETag stays
    HOME / "MarketFile.java": "DataHost.cached(new File(c.getCacheDir(), \"net\"), url,",
}
for p, call in readers.items():
    check(f"{p.name} reads through DataHost", call in read(p))
check("no reader of a data branch calls Net.get on its own",
      not any(re.search(r"Net\.get\((BASE|URL|CatalogueLeagues\.URL|MarketData\.\w+|url), null", read(p)) for p in readers))
check("the page's league and market files go through fetchData",
      "fetchData(LEAGUE_BASE + leagueSlug(name)" in page and "fetchData(LEAGUE_BASE + 'tournaments.json'" in page and "fetchData(MARKET_URL" in page
      and not re.search(r"fetchT\((LEAGUE_BASE|MARKET_URL)", page))
check("the old addresses are kept (old data branches are the fallback)", "tshi-dev/UrTV/data-leagues/leagues/" in page and "tshi-dev/UrTV/data-markets/markets/markets.json" in page)

# 4.4 the last door is hours old: it never replaces something newer
market, contents = read(HOME / "MarketFile.java"), [read(d / "ContentFile.java") for d in (APP, HOME)]
check("R-1402 the markets' three files: a copy from the door older than the one kept is not taken",
      "DataHost.fromDoor(r) && DataHost.older(text, file(c, name)) ? null : text" in market
      and all(f"download(c, MarketData.{u}, {n});" in market for u, n in (("URL", "NAME"), ("DAILY_URL", "DAILY"), ("FX_URL", "FX"))) and market.count("download(c, ") == 3)
check("R-1402 the hand-edited files: from the door only when the kept one is a day old, checked before it is written",
      all("DataHost.fromDoor(r) && f.isFile() && System.currentTimeMillis() - f.lastModified() < DOOR_AFTER_MS) return;" in t and t.index("DOOR_AFTER_MS) return;") < t.index("new FileOutputStream(tmp)") for t in contents))
check("R-1400 every hand-edited file has the door too: no reader of urtv-data asks GitHub past DataHost, but the pictures (they have a second company)",
      all(t.count("DataHost.get(DataHost.NEW + path, 15000, 20000, MAX_BYTES)") == 2 and "Net.get(" not in t for t in contents)
      and not [p.name for d in (APP, HOME) for p in d.rglob("*.java") if re.search(r"Net\.(get|cached)\([^;]*DataHost\.", read(p)) and p.name != "DataHost.java"])
check("R-1400 the page's school calendar goes through fetchData", "fetchData(SCHOOL_URL, 15000)" in page and "fetchT(SCHOOL_URL" not in page)
check("R-1402 the page: leagues, tournaments, prices and the archive ask olderCopy before they take an answer",
      all(x in page for x in ("!olderCopy(r, j, LEAGUE_DATA[name])", "!olderCopy(r, j, LEAGUE_DATA.tournaments)", "!olderCopy(r, j, MARKET_FILE)", "olderCopy(r, j, c.j) ? c.j : j")))

# the page's dataUrls in node
if shutil.which("node"):
    block = page.split("const DATA_OLD = ", 1)[1].split("// the first ok answer", 1)[0]
    js = "const DATA_OLD = " + block + """
for (const u of ['https://raw.githubusercontent.com/tshi-dev/UrTV/data-games/quiz/quiz.json', 'https://raw.githubusercontent.com/tshi-dev/UrTV/data-leagues/leagues/a.json',
                 'https://raw.githubusercontent.com/tshi-dev/UrTV/master/photos/a.jpg']) console.log(dataUrls(u).join(' '));"""
    out = subprocess.run(["node", "-e", js], capture_output=True, text=True).stdout.splitlines()
    check("page: the quiz, a league, and an address outside the map", out == [
        "https://raw.githubusercontent.com/tshi-dev/urtv-data/data/games/quiz/quiz.json https://raw.githubusercontent.com/tshi-dev/UrTV/data-games/quiz/quiz.json",
        "https://raw.githubusercontent.com/tshi-dev/urtv-data/data/football/leagues/a.json https://raw.githubusercontent.com/tshi-dev/UrTV/data-leagues/leagues/a.json",
        "https://raw.githubusercontent.com/tshi-dev/UrTV/master/photos/a.jpg"], out)
    block = page.split("const DATA_OLD = ", 1)[1].split("// ---- prices.", 1)[0]
    js = "const DATA_OLD = " + block + r"""
const L = DATA_OLD + 'data-leagues/leagues/a.json', S = DATA_NEW + 'calendar/sa-school.json', B = 12000;
let now = 1e12, asked, does;
Date.now = () => now;
// what each host does: a status, or 'slow' (its whole time), 'late' (the body never ends), 'cut', 'html'
globalThis.fetchT = async (u, ms) => {
  const h = u.startsWith(DATA_DOOR) ? 'd' : u.startsWith(DATA_NEW) ? 'n' : 'o', d = does[h];
  asked += h;
  if(d === 'slow'){ now += ms; throw new Error('timeout'); }
  if(d === 'cut') throw new TypeError('net');
  return {ok: d === 200 || d === 'html' || d === 'late', status: d > 0 ? d : 200, json: async () => { if(d === 'late'){ now += ms; throw new Error('timeout'); } if(d === 'html') throw new SyntaxError('<'); return {from: h}; }};
};
const go = async (u, n, o, d, ms = B) => {
  asked = ''; does = {n, o, d}; const t = now; let r;
  try{ const a = await fetchData(u, ms); r = a.status + (a.ok ? (await a.json()).from : '') + (a.door ? '!' : ''); }catch(e){ r = 'error'; }
  return [asked, r, now - t].join(' ');
};
(async () => {
  const out = {};
  for(const [n, o, d] of [[200, 200, 200], [404, 200, 200], [404, 404, 200], [503, 404, 200], [404, 503, 200], [503, 503, 200], [403, 403, 200], [429, 429, 200], ['cut', 'cut', 200], ['html', 'html', 200], ['html', 200, 200],
    [400, 400, 200], [503, 503, 404], [503, 503, 'html'], ['cut', 'cut', 'cut'], ['slow', 'slow', 200], ['slow', 'slow', 'slow'], ['late', 'late', 200]]) out[[n, o, d].join('_')] = await go(L, n, o, d);
  for(const [n, d] of [[200, 200], [404, 200], [503, 200], ['cut', 200], ['slow', 'slow']]) out['S_' + n + '_' + d] = await go(S, n, 0, d, 15000);
  out.other = await go(DATA_OLD + 'data-honours/x.json', 0, 503, 200);
  const a = {updated: '2026-12-29T09:00:00Z'}, b = {updated: '2026-12-29T11:55:00Z'}, D = {door: true};
  out.older = [olderCopy(D, a, b), olderCopy(D, b, a), olderCopy(D, a, a), olderCopy(D, a, null), olderCopy(D, {}, b), olderCopy({}, a, b)].join(' ');
  console.log(JSON.stringify(out));
})();"""
    r = subprocess.run(["node", "-e", js], capture_output=True, text=True)
    got = json.loads(r.stdout or "{}")
    want = {"200_200_200": "n 200n 0", "404_200_200": "no 200o 0", "404_404_200": "no 404 0", "503_404_200": "no 404 0", "404_503_200": "no 503 0", "503_503_200": "nod 200d! 0",
            "403_403_200": "nod 200d! 0", "429_429_200": "nod 200d! 0", "cut_cut_200": "nod 200d! 0", "html_html_200": "nod 200d! 0", "html_200_200": "no 200o 0", "400_400_200": "no 400 0",
            "503_503_404": "nod 503 0", "503_503_html": "nod 503 0", "cut_cut_cut": "nod error 0", "slow_slow_200": "nod 200d! 24000", "slow_slow_slow": "nod error 28000", "late_late_200": "nod 200d! 24000",
            "S_200_200": "n 200n 0", "S_404_200": "n 404 0", "S_503_200": "nd 200d! 0", "S_cut_200": "nd 200d! 0", "S_slow_slow": "nd error 20000", "other": "o 503 0"}
    check("R-1400 R-1401 page: each door in its turn; a 404 never goes to the last one; a page instead of JSON is a failure", all(got.get(k) == v for k, v in want.items()),
          {k: (got.get(k), v) for k, v in want.items() if got.get(k) != v} or r.stderr[-600:])
    check("page: with every host silent the wait stays under one and a half times what it was (24 s, 15 s)", 28000 < 1.5 * 24000 and 20000 < 1.5 * 15000)
    check("R-1402 page: olderCopy is true only for an older answer of the last door", got.get("older") == "true false false false false false", got.get("older"))
else:
    print("SKIP the page's run: no node")

if not shutil.which("javac"):
    print("SKIP the run: no javac")
else:
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "DataHost.java"), str(APP / "Net.java"), str(APP / "NetLog.java"), str(ROOT / "tests/DataHostRun.java")],
                           capture_output=True, text=True)
        check("DataHost compiles on a plain JVM", r.returncode == 0, r.stderr[-800:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.DataHostRun"], capture_output=True, text=True, timeout=60).stdout
            urls = [l[5:].split(" ") for l in out.splitlines() if l.startswith("URLS ")]
            N, O = "https://raw.githubusercontent.com/tshi-dev/urtv-data/data/", "https://raw.githubusercontent.com/tshi-dev/UrTV/"
            want = [N + "football/leagues/saudi-arabian-pro-league.json", N + "football/catalogue/catalogue.json", N + "football/archive/h2h/1-2.json",
                    N + "games/quiz/quiz.json", N + "games/odd-one.json", N + "markets/markets.json", N + "stations/stations.json"]
            check("each dataset: urtv-data first, then the old address", [u[0] for u in urls[:7]] == want and all(len(u) == 2 and u[1].startswith(O + "data-") for u in urls[:7]), urls)
            check("an address outside the map is asked alone", urls[7:] == [[O + "master/photos/x.jpg"], ["https://example.com/data-games/games/x.json"]], urls[7:])
            check("get: the new address answers, the old is not asked", 'NEWFIRST ["got /new/markets/markets.json"]' in out, out)
            check("get: a 404 at the new address, the old one answers", 'FALLBACK ["got /old/data-games/games/missing.json"]' in out, out)
            asked = out.split("ASKED ", 1)[1].splitlines()[0].split()
            check("get: asked in that order, nothing more", asked == ["/new/markets/markets.json", "/new/games/missing.json", "/old/data-games/games/missing.json"], asked)

            rows = {l.split()[1].rsplit(".", 1)[0]: l.split()[2:] for l in out.splitlines() if l.startswith("DOOR ")}
            want = {"200_200_200": ("n", "200"), "404_200_200": ("no", "200"), "404_404_200": ("no", "404"), "503_404_200": ("no", "404"), "404_503_200": ("no", "503"),
                    "503_503_200": ("nod", "200door"), "403_403_200": ("nod", "200door"), "429_429_200": ("nod", "200door"), "500_429_200": ("nod", "200door"), "cut_cut_200": ("nod", "200door"),
                    "html_html_200": ("nod", "200door"), "half_200_200": ("no", "200"), "html_404_200": ("no", "404"), "400_400_200": ("no", "400"), "302_302_200": ("no", "302"),
                    "503_503_404": ("nod", "503"), "503_503_html": ("nod", "503"), "503_503_cut": ("nod", "503"), "cut_cut_503": ("nod", "error"), "html_html_html": ("nod", "error"),
                    "200_x_200": ("n", "200"), "404_x_200": ("n", "404"), "503_x_200": ("nd", "200door"), "cut_x_200": ("nd", "200door"), "html_x_200": ("n", "200"), "x_503_200": ("o", "503"),
                    "slow_slow_200": ("nod", "200door"), "slow_slow_slow": ("nod", "error"), "slow_x_slow": ("nd", "error")}
            check("R-1400 R-1401 get: each door in its turn; a 404 never goes to the last one; a page instead of JSON is a failure", all(tuple(rows.get(k, [])[:2]) == v for k, v in want.items()) and len(rows) == len(want),
                  {k: (rows.get(k), v) for k, v in want.items() if tuple(rows.get(k, [])[:2]) != v})
            ms = {k: int(v[2]) for k, v in rows.items()}
            check("every host silent: the last door gets its 2 s, and the wait stays under one and a half times the 7 s (and 8 s) it was",
                  8900 <= ms.get("slow_slow_slow", 0) < 10500 and 9900 <= ms.get("slow_x_slow", 0) < 12000, ms)
            check("nobody listens at GitHub's address: the last door", "DEAD [1]" in out, out)
            check("the last door's addresses: urtv-data's folders, also for a file named at the old branch; none for the app's own photos; a file of urtv-data has one address at GitHub",
                  "REAL https://data.urtv.tv/games/quiz/quiz.json https://data.urtv.tv/calendar/sa-school.json null 1" in out, out)
            check("R-1402 older: only when both say when they were made and the new one is older", "OLDER true false false false false" in out, out)

print(f"\n{len(fails)} failed" if fails else "\nall passed")
sys.exit(1 if fails else 0)
