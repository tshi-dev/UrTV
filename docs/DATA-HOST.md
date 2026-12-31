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
- Time in the apps (background threads): the two GitHub addresses share the call's deadline as before; the last door gets what is left of it, at least
  2 s and a quarter of the deadline. With every host silent a call takes up to a quarter longer than before; the markets page, which waits, has a shorter deadline (as long in all as before).
- Time in the page: a file with two addresses at GitHub takes no longer than before (24 s when nobody answers): the last door's third of one address's
  time comes out of the second address's. The card's prices and currencies are asked side by side. The school calendar (one address, nothing waits for it) may take 20 s, not 15.
- Never backwards: its files may be older than what the TV holds. In the apps `DataHost.stale` decides for every caller that saves (the markets' files, the
  league catalogue, `ContentFile`), in the page `olderCopy` (`loadFx` for the rates): an older `updated` is not taken. Where that cannot tell (no `updated`, or the
  same day without an hour) the apps keep a copy that is under a day old. The games' files have no `updated` and are asked for only when the kept one is three days old.
- Not the quiz: its bank does not say its revision, and `rev.txt` may be newer than the copy. `QuizBank` takes no bank from the last door.
- When it fails too, the caller hears what GitHub said.

It goes with every reader of `DataHost.get`, `DataHost.cached`, `ContentFile` and the page's `fetchData`: the leagues, archive, catalogue, games,
markets, stations, notices, devices, seasonal packs, prayer corrections, the games' release, the doctor offer and the school calendar (home and page).
Not with it: the quiz's bank (above), the scenes and the home's cut-outs (`SceneDownload`, `PhotoGlass`: their own calls, with jsDelivr, another company, as second
address), the page's cut-outs (pictures the WebView loads by itself; without one the photo is whole), the question packs (`GamePackStore`: urtv-data's
`main`, not its `data`, so the copy has none), the honours (`data-honours`), photos and the page itself (tshi-dev/UrTV, not urtv-data).

**Android 5, 6 and 7.0** (checked 29 Dec 2026 with the certificates those versions ship): they do not trust raw.githubusercontent.com any more (its
chain ends at ISRG Root X1, which Android has from 7.1.1), and they do trust urtv.tv (Google Trust Services, cross-signed by GlobalSign
Root CA; that cross-signature ends on 28 Jan 2028). For those TVs the last door is the only one that opens.

## Hand-edited content (4.3.3)

Five small files of urtv-data's branch `data`, edited by hand in its `content/` and checked there before they are published. The apps keep
the last good copy in their files (`ContentFile`, both apps), read it at once and fetch it again in the background; no file or a bad one
means the app is as before.

| file | app | what it does | rules |
|---|---|---|---|
| `notices/announcements.json` | home (`NoticeRule`) | one short line in the home's top bar | only when the bar has nothing else to say; never while our tilawah or adhan plays, in kids mode or «الوضع البسيط»; each id once; no links; 140 characters |
| `devices/devices.json` | home (`DeviceRule`, `DeviceDefaults`) | a model's defaults at the home's start | only where nothing is set; today `sound_opens_general_settings` (the TCL G07) |
| `seasonal/seasonal.json` | screensaver (`Seasonal`, `PackStore`) | Ramadan, Eid, National Day photo packs | offered only between their days, first in the picker; the same zip checks as every pack; licensed only |
| `prayer/adjustments.json` | screensaver (`PrayerFix`, `Prefs`) | minute corrections by country or city and date | through the same `adj=` as «تعديل وقت الصلاة», so the page, the home and the adhan move together; a prayer the person moved keeps the person's minutes; the settings screen says when one applies; −20..20 |
| `videos-v1.json` | home (`Videos`, `VideosRule`) | the videos of «مقترحات» (4.4) | below |

### videos-v1.json (4.4)

`{"v": 1, "rev": 7, "updated": "2027-01-10T09:00:00Z", "videos": [{"id": "…", "title": "…", "minutes": 12, "kind": "nature", "age": 8, "checked": "2027-01-10", "weight": 1}]}`

- One line for each video. `id`: YouTube's 11 signs. `title`: 48 signs at most (quote marks are taken off). `minutes`: 1 to 600. `kind`: 2 to 16 small Latin
  letters; the page mixes them. `age`: 8 or 13; 13 is not shown while children are before the TV. `checked`: the day somebody watched it. `weight`: 1 to 10, 1
  when it is not there. Not needed: `ch` (a short word for the channel, 1 to 12 small Latin letters or digits: at most two of one channel on a page; never shown)
  and `title_en`. Any other field is passed over.
- `needs`: a list of words, for example `["mute"]`: what the TV must be able to do with this video. A version that does not know every word in it leaves the video
  out whole; 4.4 knows none.
- A line that breaks a rule is left out, and so is the second of two with one id. 500 lines and 192 KB at most.
- A broken file, or one without a single good line, keeps the last good copy. To put the page away on every TV: `"off": true` at the top.
- `rev` goes up with every change and `updated` says when, with the hour, in UTC: the copy at data.urtv.tv may be hours behind and never takes a newer one's
  place. Without `updated` (or with a day alone) a TV cannot tell which is newer and leaves even a newer copy from there for a day.
- A video that is taken out is gone from a TV at its next load (6 hours at most while the TV is on).
