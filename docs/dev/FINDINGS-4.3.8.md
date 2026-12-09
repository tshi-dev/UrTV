# 4.3.8 findings (reports 858, 859, 868)

## 858 «the Wi-Fi turns itself off» · 859 «Play Store says no Wi-Fi though the Wi-Fi works»

The reports carry no TV model or version (owner's words only), so this is from the code.

- **What the setup can turn off that Wi-Fi depends on.** (1) The setup wizard (`com.google.android.tungsten.setupwraith`): it is on
  `keep.txt`, so `disable.sh` and the TV's own setup (SetupLists.KEEP) refuse it from every list (many community lists name it, e.g.
  tcl-g05, tcl-g07, sony-*). Only `install.sh launcher` turns it off, and only when `wifi_owner` says no saved network is the wizard's
  (or after the person moved it); a Wi-Fi check follows, and the wizard goes back on if the Wi-Fi changed (exit 11). So it cannot take
  the saved network with it through a list. (2) Connectivity packages: before 4.3.7 several lists named them
  (`com.sony.dtv.networkrecommendation`, `com.android.carrierconfig`, `com.mediatek.network`, `com.xgimi.atvwifiverify`,
  `com.amazon.wifilocker`, `com.amazon.whisperjoin.wss.wifiprovisioner`, `com.sony.dtv.networkapp.wifidirect`). 4.3.7 put the
  connectivity pattern in `core.txt` (refused everywhere). Network recommendation/scoring and carrier config are what the Android
  Wi-Fi "validated"/"no internet" decision and Play's connectivity check lean on, so a TV set up with an older version and left
  with them off fits «Play says no Wi-Fi» and a Wi-Fi that drops.
- **The gap:** 4.3.7 stopped new runs turning them off but nothing turned back on the ones an older run had already turned off.
- **Fix (4.3.8):** `disable.sh` and the on-TV `SetupEngine.healed` turn back on every ledger name that matches the connectivity
  pattern and is off now (never what the maker had off); guard tests in `connectivity_keep_test.py` (setup wizard on keep and in no
  community list after our filters, restore.sh re-enables it, the heal exists) and `keep_restore_test.py` (the heal on a fake TV).
- **Not proven:** a TV where none of this applies (a setup wizard that lost its network by itself, a router problem). No evidence
  either way without a model/version in those two reports.

## 868 «5 copies of تلفزيونك after updates»

- One package (`sa.urtv.home`), no build-type or channel suffix (`applicationIdSuffix` is nowhere in the gradle files), one APK name
  in install.sh, one launcher entry for us: the `.HomeTile` activity-alias (LEANBACK_LAUNCHER, label «تلفزيونك»); `MainActivity` is
  HOME only; `SetupActivity` is «إعداد تلفزيوني». The screensaver and rescue apps have other labels («شاشة تلفزيونك», «إنقاذ تلفزيونك»).
  An update of the same package replaces it; the app code cannot add a second copy.
- Most likely cause (not reproducible here): the TV's own apps row (Google TV launcher) keeps a stale entry for an alias per update;
  or the person's updates were installed by a file manager / Downloader as separate APK files. No code change made: removing or
  renaming the alias would change which entries a stock home shows on every TV, which is not a safe change in a hotfix.
- To settle it, ask the person for a screenshot of the apps row and `pm list packages | grep urtv` from the TV (the reports page has no photo upload yet).

## «اليوم» shows «انتهت» with no score (Saudi Roshn), «أمس» shows it

- «اليوم» and «أمس» are the same list (`mpRender` ← `fbGames` ← `matchEvents`, league files `data-leagues/*.json`, 6-hourly, plus `LIVE_PATCH`).
  A game past its end that the file still holds without a score was drawn as «انتهت» with «×». «أمس» looks right later because the
  file was refreshed by then (a followed team's games get a `lookupevent` every 2 min while live; a league's other games only when
  they fall in `LEAGUE_LIVE_MAX`, and one with no result after 6 h). No page reads the archive (`data-archive`), so «من الأرشيف» is not available there.
- **Why (evidence, files read on 2026-12-08/09):** `data-leagues/leagues/*.json` carry `updated 2026-12-08T18:49:41Z` for every league, the
  run being `23 */6 * * *` (00:23, 06:23, 12:23, 18:23 UTC) plus about 45 min of API pace. A game that ends after the run read its league holds
  no score there until the next run (up to ~7 h). The archive is fresher (`data-archive/results/5627.json`: `updated 20:01Z`, and its
  commits every ~15 min), but it is made from the same TheSportsDB data and no page reads it. In the page, `loadLive` asked `lookupevent` for a
  game only from 5 min before the kick-off until its end (`durMs`), and for a finished game with no score once, **6 h after its kick-off**: a
  TV opened after the whistle showed «انتهت» + «×» for hours. Games the file had (e.g. Saudi First Division 2548411 `FT 3-2`, 14:50Z) show.
- **Fixed in the app (4.3.9):** a game over with no score is asked (`lookupevent`, the call the live games already use) as soon as it is over and
  again every 10 min (6 at most per tick, a day at most) until it has a score; meanwhile it says «انتهت» with an empty middle (no «×»,
  no «النتيجة قريباً»; the 4.3.8 placeholder is gone). Test in `football_page.test.mjs`. Not proven: that TheSportsDB's `lookupevent`
  has the final score minutes after the whistle for every league (the archive's own live window relies on the same call, 30 min after the end).
- **Data-side proposal (not applied):** in `league-fixtures.yml` the league files come only from `23 */6 * * *`. Make the live window
  (`*/15`, `match_archive.py live`) also rewrite the `events` of `data-leagues/leagues/<league>.json` whose game ended with a score
  (merge by `idEvent`, keep `updated`), or add a `41 * * * *` run of `league_fixtures.py` limited to «last day» leagues. That makes the file
  itself carry tonight's results within ~30 min for every TV, without a per-TV lookup. A data-leagues push reaches users at once: owner's decision.

## Problem report «يطردني وحده» · setup 871/872 «stuck at 26 then kicks out» (TCL / TV boxes)

- The TV side (`ReportActivity`) sends nothing: it shows the lines and a QR code. No `finish()` but «رجوع», no `System.exit`. The only
  paths that end it are an uncaught exception in `onCreate` (then the system shows it as being thrown out) or an ANR. Candidates found: `recentErrors()` runs
  `logcat -d` on the UI thread (a slow logcat on a TV box can pass 5 s), and `webView()`/`GlassSource` on a TV with no or a broken WebView.
  Neither is proven; the reports carry no model or version. The phone page has no report flow.
- 871/872: not the same code. The setup (`SetupRunner`) restarts the TV on purpose for the memory measurement (`SetupMeasure`) and the run resumes
  from `SetupBootReceiver`; a TV that does not keep ADB on port 5555 after the restart, or kills the boot receiver (TCL), would look like
  «stuck, then thrown out». Not proven: `steps.log` of those reports would say which step is 26.
- **Proposal:** read logcat on a background thread in `ReportActivity` and wrap `refresh` in a catch that shows the lines without the QR code;
  for the setup, ask the person for `optimize/share.sh --preview --problem` output from the TV after the restart. No change made: unproven.

## Apps on different builds (15 of 60 TVs)

- Causes found: (1) the rescue app was never updated by anything (a fixed Downloader link only); `install.sh` and the in-app updater
  (`UpdateRules.APKS`) cover the screensaver and the home only. (2) `install.sh saver` alone, or an in-app update where the second confirm
  («تحديث الواجهة الرئيسية») was declined, leaves the two apart; the updater already names the failed step (`UpdateText.failedStep`).
- **Fixed (install.sh):** the rescue app is updated with the others when installed, and a mismatch or a release without the rescue file is said in Arabic; `tests/install_together_test.py`.
- **Proposal (in-app updater, not done):** add `sa.urtv.rescue`/`urtv-rescue.apk` to `UpdateRules.APKS` and first in `UpdateOrder`, but as
  OPTIONAL (a missing file in apk-next/apk-beta, a failed download or a signer mismatch skips it with a line, never blocks the home). It
  touches `UpdateFlow.files`, the queue and its tests (`UpdateRun.java`), so it is left for a release with a device test.
