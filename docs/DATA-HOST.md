# Where the data files live (4.3.3)

The data CI makes (league files, the match archive, the league catalogue, the games' and the quiz's files, market prices, the stations'
check) is moving from this repository's `data-*` branches to the data repository **tshi-dev/urtv-data**: code and docs on its `main`, the files on its branch `data` (one commit, replaced by each writer). Its own docs
(`docs/INVENTORY.md`, `docs/SCHEMAS.md`, `docs/SERVING.md` there) list every dataset, its writer, its schedule and its form.

The apps and the page read the new place first and the old branch second, with one map, the same in three places:
`android/app/.../screensaver/DataHost.java`, `android/launcher/.../home/DataHost.java` and `DATA_MAP` in `src/template.html`
(`tests/data_host_test.py` keeps them equal).

| old branch and folder (UrTV)  | urtv-data (branch data) |
|-------------------------------|-------------------------|
| `data-leagues/leagues/`       | `football/leagues/`     |
| `data-catalogue/catalogue/`   | `football/catalogue/`   |
| `data-archive/`               | `football/archive/`     |
| `data-games/quiz/`            | `games/quiz/`           |
| `data-games/games/`           | `games/`                |
| `data-markets/markets/`       | `markets/`              |
| `data-stations/stations/`     | `stations/`             |

- A reader still names the old address; `DataHost.get` (the page: `fetchData`) asks the new one first and the old one when the new
  answers anything but 200 or cannot be reached. Until a file is published in urtv-data that costs one 404 and nothing else.
- Both are `raw.githubusercontent.com`, never the jsDelivr CDN: the market and live files change every few minutes and the CDN keeps a
  branch's file for hours.
- The old writers in this repository keep running unchanged: the apps already on TVs read only the old branches. They are retired only
  when the maintainer says so, at least three months after the apps that read urtv-data are out.
- A file moved to urtv-data keeps its form; a breaking change gets a new file name (old apps keep reading the old one).

## The last door: data.urtv.tv (4.4)

GitHub's two addresses are one company's one host. When it does not answer a TV, `https://data.urtv.tv/<folder in urtv-data>` does: the same files,
a copy a few hours old, served by Cloudflare Pages from urtv-data's branch `mirror` (its `docs/SERVING.md`).

- Asked **only** when every address at GitHub failed: no connection, a timeout, 403, 429, 5xx, or a page instead of JSON (a sign-in page with a
  200). A 404 at any of them is an answer and the copy is not asked: it can have no file that urtv-data has not.
- Time: the two GitHub addresses share the call's deadline as before; the last door gets what is left of it, at least 2 s and a quarter of the
  deadline (a third of one address's time in the page). With every host silent a call takes less than one and a half times what it took.
- Never backwards: its files may be older than what the TV holds. The markets' files, the leagues, the tournaments and the archive are taken from it only
  when they are not older (`updated`); the hand-edited files only when the kept one is a day old.
- When it fails too, the caller hears what GitHub said.

It goes with every reader of `DataHost.get`, `DataHost.cached`, `ContentFile` and the page's `fetchData`: the leagues, archive, catalogue, games, quiz,
markets, stations, notices, devices, seasonal packs, prayer corrections, the games' release, the doctor offer and the school calendar (home and page).
Not with it: the scenes and the home's cut-outs (`SceneDownload`, `PhotoGlass`: their own calls, with jsDelivr, another company, as second
address), the page's cut-outs (pictures the WebView loads by itself; without one the photo is whole), the question packs (`GamePackStore`: urtv-data's
`main`, not its `data`, so the copy has none), the honours (`data-honours`), photos and the page itself (tshi-dev/UrTV, not urtv-data).

**Android 5, 6 and 7.0** (checked 29 Dec 2026 with the certificates those versions ship): they do not trust raw.githubusercontent.com any more (its
chain ends at ISRG Root X1, which Android has from 7.1.1), and they do trust urtv.tv (Google Trust Services, cross-signed by GlobalSign
Root CA; that cross-signature ends on 28 Jan 2028). For those TVs the last door is the only one that opens.

## Hand-edited content (4.3.3)

Four small files of urtv-data's branch `data`, edited by hand in its `content/` and checked there before they are published. The apps keep
the last good copy in their files (`ContentFile`, both apps), read it at once and fetch it again in the background; no file or a bad one
means the app is as before.

| file | app | what it does | rules |
|---|---|---|---|
| `notices/announcements.json` | home (`NoticeRule`) | one short line in the home's top bar | only when the bar has nothing else to say; never while our tilawah or adhan plays, in kids mode or «الوضع البسيط»; each id once; no links; 140 characters |
| `devices/devices.json` | home (`DeviceRule`, `DeviceDefaults`) | a model's defaults at the home's start | only where nothing is set; today `sound_opens_general_settings` (the TCL G07) |
| `seasonal/seasonal.json` | screensaver (`Seasonal`, `PackStore`) | Ramadan, Eid, National Day photo packs | offered only between their days, first in the picker; the same zip checks as every pack; licensed only |
| `prayer/adjustments.json` | screensaver (`PrayerFix`, `Prefs`) | minute corrections by country or city and date | through the same `adj=` as «تعديل وقت الصلاة», so the page, the home and the adhan move together; a prayer the person moved keeps the person's minutes; the settings screen says when one applies; −20..20 |
