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
