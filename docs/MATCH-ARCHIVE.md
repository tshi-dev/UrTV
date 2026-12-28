# The match archive (4.3.1)

Every game of the leagues and tournaments UrTV follows, kept by CI on the branch `data-archive`, and small files a client reads
when a page needs them (a club's page, a head-to-head, a league's past results). Made by `.github/tools/match_archive.py`, run by
`.github/workflows/league-fixtures.yml`. This page is the contract a client builds against.

## Where

    https://raw.githubusercontent.com/tshi-dev/UrTV/data-archive/<path>

| Path | What | Size |
|---|---|---|
| `index.json` | every team and league in the archive, with names | ~40 KB |
| `teams/<teamId>.json` | a team's last 10 results and next 5 games | ~3 KB |
| `h2h/<lowId>-<highId>.json` | every finished meeting of two teams, newest first, at most 100 | ~1–10 KB |
| `results/<leagueId>.json` | a league's last 30 finished games, newest first («النتائج السابقة») | ~8 KB |
| `store/<leagueId>/<season>.json` | the store itself: every game of a league's season | ~50–150 KB |
| `sports/<leagueId>.json` | 4.4 the sports cards: the table computed from the season (each club's last 5), the last 2 days' results, the next 7 days' games, and, for a cup only (every round a cup's: 1–8, the knockout numbers, 400), `cup.rounds` (the knockout rounds in the order played, each named, its `games` and its `ties`: the two clubs, the legs, `ag` the aggregate once every leg has a score; a 16-game «160» or a two-legged «32» of 8 ties is «الملحق») and `cup.phase` (the league or group phase: `groups`, each a table, split by who can meet whom, so AFC's west and east are apart; `md` the matchdays played of `of`; a qualifying round with the same number, weeks earlier, left out). 4.4 beta 5: `mv` on a table row, the places it moved since the highest finished round (up positive; none on a cup, after round 1, with rounds that are not numbers, or for a club's first game); `zones`, the season's zones (`from`, `to`, `k`), only from the hand-kept, reviewed `.github/tools/league_zones.json` for that league and season | ~2–25 KB |
| `f1/next.json` | 4.4 the next Formula 1 race and its sessions (UTC), from Jolpica-F1, asked at most once a day | ~1 KB |
| `health.json` | the last run: counts, size, problems (for maintainers, not for screens) | 1 KB |

Ids are TheSportsDB's (`idTeam`, `idLeague`), the same as `assets/shared/teams.json`, `data-leagues` and the screens use.
`<lowId>-<highId>`: the two team ids in numeric order (`133612-133613`, never `133613-133612`).

## Rules for a client

- **Unknown fields: ignore them.** New fields may appear in any file at any time without notice.
- **`v`** (every file but `health.json`) is the format, now `1`. It goes up only when a field changes meaning or goes away. A client
  that reads a `v` it does not know shows nothing from that file (as if it were missing), never a wrong value.
- **Missing file (404) = no data yet.** A team with no game in the archive has no `teams/<id>.json`; two teams that never met (in the
  archive) have no `h2h` file; a league with no finished game has no `results` file. Show the page's empty state, not an error.
  A file that exists may still have empty lists (`"last": []`, `"next": []`): same empty state for that list.
- **Strings, not numbers**: ids, scores (`"2"`) and rounds are strings, as TheSportsDB gives them. A score is `null` when not known.
- **Times** (`t`): UTC, `YYYY-MM-DDTHH:MM:SSZ`. Show them in the city's zone (ZoneFix on the TV).
- **Names**: `en` from TheSportsDB or teams.json; `ar` from teams.json, and for a team it has none for from
  `.github/tools/club_ar.json` (Wikidata's Arabic names, CC0); empty when neither has one: fall back to `en`. The Arabic name
  of the other team in a game comes from `index.json` (`teams[id].ar`), else the game's own English name.

## Freshness and caching

- `updated` in a file is **when that file's content last changed**, not when CI last ran: a run that changes nothing in a file
  leaves it byte for byte the same (same stamp, same ETag on raw.githubusercontent.com). So a client may keep a copy and compare
  `updated` to know if anything is new.
- raw.githubusercontent.com caches for about 5 minutes. Ask a file again at most every 15 minutes while a page is open (the live
  run is every 15 minutes); a team page opened once a day needs one request.
- When the data changes: after every fixtures run (every 6 hours) and every 15 minutes while a game is in play or ended in the
  last 30 minutes. Mondays a clean-up rebuilds every derived file (stamps change only where content changed).

## The files

### index.json

```json
{"v": 1, "updated": "2026-11-13T15:02:10Z",
 "teams":   {"133612": {"en": "Manchester United", "ar": "مانشستر يونايتد", "leagues": ["4328", "4480"], "b": "xzqdr11517660252.png"}},
 "leagues": {"4328": {"en": "English Premier League", "ar": "الدوري الإنجليزي"}}}
```

`leagues` of a team: every league id it has a game in (in the archive). `b` (4.4, when known): the file name of its crest at TheSportsDB, under `https://r2.thesportsdb.com/images/media/team/badge/`; add `/tiny` or `/small` for a small copy. A team or league missing from `index.json` has no files.

### teams/&lt;teamId&gt;.json

```json
{"v": 1, "id": "133612", "en": "Manchester United", "ar": "مانشستر يونايتد", "updated": "2026-11-13T15:02:10Z",
 "last": [{"id": "2267081", "lg": "4328", "s": "2026-2027", "t": "2026-11-08T16:30:00Z", "home": false, "vs": "133600",
           "vsn": "Fulham", "gf": "1", "ga": "1", "st": "FT", "r": "11"}],
 "next": [{"id": "2267101", "lg": "4328", "s": "2026-2027", "t": "2026-11-22T15:00:00Z", "home": true, "vs": "133613",
           "vsn": "Manchester City", "gf": null, "ga": null, "st": "NS", "r": "12"}]}
```

- `last`: finished games (a final status and both scores), newest first, at most 10.
- `next`: games not started, not postponed, from 3 hours ago on, soonest first, at most 5. A game in play is in neither list.
- From the team's side: `home` (true when it plays at home), `vs`/`vsn` the other team's id and English name, `gf` its goals, `ga`
  the other's. Win/draw/loss = compare `gf` and `ga` as numbers.
- `st`: TheSportsDB's status (`FT`, `AET`, `PEN`, `NS`…). It sometimes stops telling: a game with a score, over 6 hours old, whose status is empty, `ET`,
  `P` or `AWD` is given as `FT`, `AET`, `PEN`, `FT`, and the store's `was` keeps the source's word. A game that stopped in the middle keeps its word (`1H`,
  `HT`, `2H`, `Q1`…`Q4`, `OT`…): its score is not the result. **A status that is none of `FT`, `AET`, `PEN`, `AP`, `AOT` on a game more than 4 hours old means
  «no result»**; no table, form or list of results counts it, and `health.json` lists its id in `stopped`. `r`: the round, may be empty. `s`: the season, `2026-2027` (or `2026`).
- `id`: TheSportsDB's `idEvent`; an id starting `d:` (`d:2026-09-20:133600:133612`) is a past game imported from openfootball
  (public domain), with no TheSportsDB event behind it: show it, but do not ask TheSportsDB about it. Its time is the local kick-off
  converted to UTC (12:00 local when the source had no time).

### h2h/&lt;lowId&gt;-&lt;highId&gt;.json

```json
{"v": 1, "pair": "133612-133613", "updated": "2026-11-13T15:02:10Z",
 "meetings": [{"id": "d:2026-09-13:133612:133613", "lg": "4328", "s": "2026-2027", "t": "2026-09-13T15:30:00Z", "r": "",
               "h": "133612", "a": "133613", "hn": "Manchester United", "an": "Manchester City", "hs": "0", "as": "1", "st": "FT"}]}
```

Finished meetings only, newest first, at most 100, every competition. `h`/`a` the home and away ids, `hs`/`as` their scores.

### results/&lt;leagueId&gt;.json

```json
{"v": 1, "id": "4328", "en": "English Premier League", "ar": "الدوري الإنجليزي", "updated": "2026-11-13T15:02:10Z",
 "results": [ /* games as in h2h, newest first, at most 30 */ ]}
```

### store/&lt;leagueId&gt;/&lt;season&gt;.json

```json
{"v": 1, "league": "English Premier League", "id": "4328", "season": "2026-2027", "updated": "…",
 "events": {"2267081": {"id": "2267081", "lg": "4328", "s": "2026-2027", "t": "…", "h": "…", "a": "…", "hn": "…", "an": "…",
                        "hs": "1", "as": "1", "st": "FT", "r": "11", "sp": "Soccer", "pp": false, "src": "tsdb"}}}
```

Every game of the season, keyed by `idEvent` (or the `d:` key), in kick-off order. `pp`: postponed. `src`: `tsdb` or `openfootball`.
For tools and for building new derived files, and since 4.4 for one screen: the season's schedule (a league's «المباريات», a club's season,
the clubs of a season). It reads a season's file only when a person opens that schedule, one per competition, and keeps at most eight in
memory; no card, home or screensaver may read it (it is the large one).

One club, one id: TheSportsDB has a few clubs twice (`SAME_CLUB` in `match_archive.py`); the second id is written as the first when a game comes in
and when a stored season is read. A season's file also holds the league's play-offs (rounds 0 and above 60): a table counts the matchdays
alone, each game once (`honours_study.league_games`).

## What a table says, and when there is none (4.4)

- `sports/<league>.json` and `sports/<league>/<season>.json` have `"table": []` for the NBA and the NFL, and for a finished season whose games are not whole
  (clubs more than 2 games apart, two clubs meeting more often than the season has them meet, a whole club missing: `CLUBS`): then no `champ` either. The
  results stay. A cup always has `cup`, `{}` when it has neither a round nor whole groups to show; `cup.phase` is left out when its groups are in pieces.
- `ded` on a row: points taken away from the club, already out of `pts`. By hand in `.github/tools/league_points.json`, each with the page it was read on.
- Clubs level on points: by the games between them first in `MEETINGS_FIRST` (Italy, Spain, Turkey, Portugal, Morocco, Saudi Arabia, the Emirates), in France
  after the goal difference, elsewhere goal difference and goals. A league that parts in two after its first stage (Egypt) is given half by half.
- The Saudi Super Cup (`5650`): the source gives all its games round 0; the archive writes 150 and 200, so its final and winner are known.

## How the store is kept (for maintainers)

- Games the source has wrong (an awarded score, another club) are corrected in `.github/tools/archive_fixes.json`, by the game's id, with the page that says
  so. Read off the season's results table; a season's corrections went in only when its whole table then equalled the page's.
- `again` (after every fixtures and tournaments run): each past game without a final word is asked by its id, at most 60 a run, until the source says its end.
- One game under two ids, its clubs the other way round on the same day: one copy stays (`Store.twins`).

- Append-only and idempotent: a game is never removed (except seasons past the last 8 of a league, on every run); running again
  with the same input changes nothing. A newer copy replaces an older one unless it is less far on (finished > in play > not started),
  so a corrected score lands and a finished score is never undone.
- A backfilled game gives way to TheSportsDB's copy of the same game (same date and teams).
- A red run means the archive itself broke (an unreadable store, a store that shrank); nothing is pushed then. Problems that are not
  breakage are listed in `health.json` (`problems`).
- Backfill: dispatch «League fixtures» with `mode=backfill`. Names it could not match are in `backfill.json` on the branch; map them
  by hand in `.github/tools/archive_names.json` (`"openfootball name": "TheSportsDB id"`) and dispatch again.
- Requests: the archive build asks nothing; the live run asks one `lookupevent` per game in its window (at most 40 a run, 2.5 s apart)
  and nothing when no game is live.

## Sources

| Source | What | Licence / terms |
|---|---|---|
| [TheSportsDB](https://www.thesportsdb.com) (free key) | every game of the current seasons (fixtures, live window) and the last seasons of the followed leagues (`mode=history`: the season list, then round by round, then day by day where a season is still short) | free API key, about 30 requests a minute; credited as the source |
| [openfootball/football.json](https://github.com/openfootball/football.json) | past seasons of the big European leagues, the Champions League (only the seasons it has) and the MLS | public domain (CC0) |
| [Wikipedia](https://en.wikipedia.org) season pages | **not stored**: each Saudi Pro League season is checked against the page's results table (`history-report.json`, `check`) | CC BY-SA; read only to compare scores, nothing copied |

History: tshi-dev/urtv-data's workflow «Football history» (`.github/workflows/football-history.yml` there): one job per followed league
(`HISTORY` in the tool, Saudi Pro League first: 306 games a season since 2023-24, 240 before), then one job that merges, rebuilds and
publishes. Nightly it reads each league's current season again (so every finished game of a followed league lands) and skips the past
seasons already complete. The key is the secret `THESPORTSDB_KEY` (a paid month: a whole season in one request, 5 seasons) or else the free
key (3 seasons, round by round); it is never printed. `history.json` lists each league's seasons (games read, finished, expected, complete);
`history-report.json` says how each season was read and the Wikipedia check (same scores, different, not in Wikipedia).
`r` (the round) is a number for a league's matchday; a knockout round may be TheSportsDB's code (125 quarter-finals, 150 semi-finals,
200 final) or openfootball's words ("Quarter-finals").

One archive, two addresses: urtv-data's `football/archive` is where it is made; UrTV's archive-mirror.yml (every 15 minutes, on its own) and league-fixtures.yml (job «archive») copy it to
`data-archive` unchanged for the apps up to 4.3.2, checks both hold the same games (`archive_health.py`) and keeps one issue labelled
`data-health` open while there is a problem: a followed league in its season with no result in 10 days, a past season short of its sure
expected count, the two copies differing. It closes itself when healthy again.
