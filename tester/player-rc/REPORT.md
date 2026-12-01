# player-full (1 Dec): BLOCKED at step 1 — the build cannot upgrade the owner's Player, and the TV has no sources to play
Build: GitHub Actions run 46596796604 (work/player-rc 46f1eb6f), artifact «urtv-player-debug» = `app-debug.apk`, sha256 397a67a8141fbfa9980bfe4eaf90272a0787f135a6600d43f597934f43d762e3. **Its package is `com.urtv.player.debug`, versionCode 1, versionName 0.1.0-debug** (the owner's Player is `com.urtv.player` 0.9.16-beta17, versionCode 181). I did not back up or touch the owner's Player or its sources (names or URLs).

| step | result | note |
|---|---|---|
| 1 upgrade over the current Player | **BLOCKED / FAIL** | the debug APK installs NEXT TO the owner's Player as a separate app (`pm install -r` on the artifact reported Success but left the owner's `com.urtv.player` unchanged: same file, same lastUpdateTime 17 Nov). An in-place upgrade (sources/favourites kept) is not possible with a `.debug` package; the release build with the real package name and signing is needed |
| 1 fresh install, first-run screens | PASS (as the new package) | opens to «ما عندك قائمة بعد» with «إضافة قائمة»; soft slate dark, UrTV logo + «تجريبي» badge (p1-first.png) |
| 2 icon and banner | PARTIAL | the TV app list shows the new icon with the name «مشغّل تلفزيونك» next to «UrTV Player» (p8-applist.png, bottom row, cut off by the scroll); the banner on the stock home was not looked at |
| 3 channels, 4 radio, 5 playback, 6 keys on live TV, 11 Wi-Fi drop, 12 30 min | **NOT TESTED** | the new app has no list/sources, and I will not type the owner's source URLs or logins; need a test list (the phone page or a list URL from the supervisor) |
| 6 remote keys (menus only) | PARTIAL PASS | D-pad moves between the tabs الرئيسية / القنوات / الدليل / الإعدادات / خادم المنزل, focus is always visible, Back and Home work, no crash (`logcat -b crash` 0) |
| 7 theme | PARTIAL PASS | slate dark on the home page and the settings page (left menu: عام، القوائم، التشغيل، المظهر، الرئيسية والبداية، الرقابة الأبوية، نسخ احتياطي، عن التطبيق); light mode switch and the dialogs not checked |
| 8 phone page via the QR | NOT TESTED | no phone, and «خادم المنزل» page only opened as a tab |
| 9 720p | NOT TESTED | |
| 10 reboot | NOT TESTED | |

## What I need to continue
1. A release-signed build with package `com.urtv.player` and versionCode above 181 (so it upgrades in place), or the owner's OK to uninstall his current Player for the fresh-install steps.
2. A test list (URL) for channels/FM, or permission to use one of the owner's own lists.
State left: the debug app is still installed next to the owner's Player (its icon shows as «مشغّل تلفزيونك»); I did not uninstall anything. Idle 45000, density no override, muted.
