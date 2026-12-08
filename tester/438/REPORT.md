# 438-test: 4.3.8 on the owner's TV, then 4.4 back (9 Dec 2026, ~00:55–01:40)

**Result: PASS 5, FAIL 0. 4.4 is back on the TV.**

APKs: Actions run 48167042558 (work/438-hotfix, ce2b9e69), artifact `apks`. Signing cert of all APKs matches the installed ones.

## Install
Uninstalled home and screensaver, then `install.sh all` from the branch with the local APKs: rc=0. No wizard-ownership pause.
The script updated the rescue app too, and printed nothing about versions differing.

| | check | result | shot |
|---|---|---|---|
| a | home, screensaver, rescue all 4.3.8, versionCode **736** (extras 4.4/628) | PASS | a-home-438.png |
| b | home in front, 20/20 arrows move focus, settings opens, saver starts after idle, Back works | PASS | b-*.png |
| c | «أمس»: scored game says «انتهت»; three finished games with no score say «النتيجة قريباً»; never «انتهت ×» | PASS | c-*.png |
| d | one reboot: home in front, 20/20 arrows (checked by eye), none of our apps in `logcat -b crash` | PASS | d-arrows-after-reboot.png |
| e | ping 0% loss, Play Store opens (Wi-Fi: connected) | PASS | e-play.png (avatar covered) |

For c, the Champions League was followed for a short time so «أمس» had games. Before the 2.5 h mark those games showed «بدأت», as the code intends.

## Findings
1. **4.3.8's versionCode (736) is NEWER than 4.4's (731)**, not older. install.sh keeps a newer build, so going back to 4.4 needed
   home, screensaver **and rescue** uninstalled. Anyone on 4.3.8 will not move to this 4.4 build by a plain install.
2. After an uninstall, `install.sh all` (apk-next) does not install the rescue app (it only updates one already there):
   installed apk-next urtv-rescue.apk by hand.
3. `saver.sh import` brought back 5 settings only. Look, preset/layout, settings style, background, clock, apps style, stocks list,
   card beside the clock, update channel and «start» were set again by command. After that `saver.sh show` matched the saved file exactly.
4. The reinstall also lost, and I set back: dock order, home-watch on, saver-keep on, and the home app's AUTO_START, ASSOC_START
   and REQUEST_INSTALL_PACKAGES (all `allow` before the test).
5. After the reboot in (d) the TV had **density override 640** (none before), so the UI was oversized (seen in c, d, e shots).
   `wm density reset` fixed it. Cause not found.
6. The crash log after the reboot has one `init` SIGABRT at early boot (clock still 01-01): the TV's firmware, not our apps.
7. Right after the restore the home offered an add-on update (extras). I pressed nothing; it was gone on the next Home.

## Left as
home / screensaver / rescue 4.4 (731), extras 4.4 (628), home in front, idle 45000, density 320 no override, muted, TV asleep as found.
Doctor (1011) and Player untouched. Shots: C-home-before.png, C-home-after.png (personal parts blurred).
Not checked: the adhan sound, and app data outside settings export (own photos and tasks were none before).
