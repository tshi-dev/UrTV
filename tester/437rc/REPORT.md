# 4.3.7 rc (apk-437rc, build 687) — TV test, 28 Nov night

TV muted throughout (Muted: true after every step). Wi-Fi/personal data left out; city boxed.

| # | Item | Result | Notes |
|---|------|--------|-------|
| 1 | Install | PASS | `APK_TAG=apk-437rc install.sh all` over beta 654. home 4.3.7 (687), screensaver 4.3.7 (687), **rescue 4.3.3 (versionCode 460) — not 4.3.7**: check whether the rc ships a newer rescue. install.sh printed "safety switch put the stock home back (ADB too slow)" but Home holder was sa.urtv.home afterwards (false alarm). |
| 2 | 30 D-pad keys + Settings | PASS (with a finding) | First try: keys hit a beta dialog «أنت على النسخة التجريبية، إذا شفت شي غريب ارسل ملاحظة» (أرسل ملاحظة / نعم) on top of the home — it stole the focus (keys-first-try-beta-dialog.png). I pressed «نعم»; then 30 keys, focus kept moving and the row scrolled (keys-30.png). Settings → BACK → HOME: home in front, no crash. A beta-channel dialog on a release candidate is worth a look. |
| 3 | Reboot | PASS on persistence; the grep condition as written FAILS | `reboot` at 21:07, checked at +2 min: HOME holder sa.urtv.home, screensaver component sa.urtv.screensaver/.ScreenDream, idle 45000, sleep_timeout and the whole disabled list identical before/after (raw/d1-*.txt). HOME pressed: our home in front (reboot-home.png). `pm list packages -d | grep partnersetup\|usercenter\|partnercustomizer` is NOT empty (partnersetup, usercenter, partnercustomizer disabled) — but identically before the reboot, so not caused by the update. wifi/connectivity/network: empty (PASS). Crash buffer only has init SIGABRT at boot 03:00:03 (pre-clock, pid 309). |
| 4 | Accounts / Assistant | PARTIAL | `android.settings.SYNC_SETTINGS` shows an Android chooser «Complete action using» with two entries both named «Settings» (accounts-chooser.png) — no error dialog, but the user must pick one. Assistant: `com.google.android.katniss/.setting.v2.SettingsActivity` does not exist on this TV, so not opened; need the right component or remote path. |
| 5 | Screensaver | PASS | start-saver.sh → dream; page drawn fully: clock, weather, stocks ticker, hadith, matches, next prayer, Ramadan count (saver.png). HOME afterwards returns to our home. |
| 6 | Radio | PASS (via music.sh) | UI path (تلاوة وأذان → الإذاعات → السعودية) not walked; `music.sh radio 0` = السعودية, played 2 min: rebuffers 0, errors 0, radio_fault empty; stopped; logcat -b crash has no new entries. |
| 7 | keep.sh | PASS | `keep.sh` → «Protected features: all on.» The `status` argument does not exist (usage: off / restore / unkeep). |

Settings: not changed except idle untouched; TV muted, home in front. `saver.sh show` before: raw saved locally (b687/show-before.txt).

## Re-check (build 690, 29 Nov ~00:40–00:55)

Scripts from origin/work/rel-437. TV muted throughout.

| Step | Result | Notes |
|------|--------|-------|
| 1 scripts | done | `git checkout origin/work/rel-437 -- optimize` |
| 2 channel + reinstall | PASS | `saver.sh updatechannel stable` is **rejected** («one of latest beta next»); used `latest`. rc is 690 (version.txt 3.690): home 690, screensaver 690, rescue 460 (4.3.3, expected). Home opened: **no «أنت على النسخة التجريبية» note** (recheck-home-690.png). |
| 3 keep.sh | PASS | «Turning back on…» named partnersetup, usercenter, partnercustomizer; then `pm list packages -d` grep was empty. |
| 3 reboot #1 | **FAIL** | After 3 min: all three were **disabled again** (grep not empty). HOME → our home in front (recheck-reboot1-home.png). Re-running keep.sh turned them back on («Turning back on…» same three). So the TV (or its boot) disabled them once after the enable. |
| 5 reboot #2 and #3 | PASS | After each (3 min up) the grep was **empty**; `logcat -b crash -d`: only the init SIGABRT at 03:00:03 (pre-clock, pid ~310), **no sa.urtv crash**. (Screen was in the dream at the check because of the 45 s idle; HOME → our home afterwards, recheck-final-home.png.) |
| channel | restored | `saver.sh updatechannel next` (was `beta` at start); autoupdate true; version 4.3.7 (build 690). |

Open question for the supervisor: why were the three packages off after reboot #1 but stayed on after #2/#3? Possibly the first enable had not been persisted/committed before the reboot, or a one-time TCL boot step. Worth one more pass: keep.sh → wait ~1 min → reboot → grep.
