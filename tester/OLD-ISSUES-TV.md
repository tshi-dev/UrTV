# Old issues: the TV checklist for 4.4

For the tester. Each line is an old problem that only a real TV can show. The audit is `docs/review/OLD-ISSUES-44.md`.
Report each line PASS or FAIL, with the shot or log it asks for. Do not write a serial, an address or a network name in the report.

**Rules (AGENTS.md):**
- Restart only with `optimize/venv/bin/python -I optimize/tv.py --reboot`, never a plain `reboot`.
- Never touch the Wi-Fi settings or a saved network.
- Never turn the setup wizard off.
- Never `pm uninstall`.
- Run `saver.sh show` first and compare it after, so every setting is put back.
- The TV stays muted unless a line needs the sound.
- «S-n» is that line in `tester/RELEASE-SMOKE.md`.

Unless a line says otherwise, use the owner's TCL.

## From GitHub and X

- [ ] **T1. #42, the screensaver over apps (Google TV, a TCL 65C7K if there is one; else any Google TV).** This is NOT fixed in 4.4.
  - Start the screensaver (wait for the idle time, or start it as `docs/SETTINGS.md` says). Note whether it flashes and closes.
  - Then `optimize/saver.sh overlay allow` and start it again. Then `tv.py --reboot`, wait 4 min, and start it again.
  - Record: closes or stays, before and after the allow, and after the reboot. Expected in 4.4: it works after the allow, and is lost after the reboot. That confirms the 4.5 fix is still needed.
- [ ] **T2. #56, «أكمل المشاهدة» (a Xiaomi or Google TV with YouTube or Netflix watched recently).**
  - Settings › «أكمل المشاهدة». Read what the row says.
  - Then send `logcat -d -s UrTVRows`: the permission state and the row counts only.
  - Pass: either rows show on the home, or the setting says «ما يشارك» and the log shows 0 rows with the permission granted.
- [ ] **T3. The phone QR (X, 19 Nov).**
  - Open a game or «تحكم من الجوال» that shows a QR, and scan it with an Android phone's stock camera and with Google Lens, on the same Wi-Fi.
  - Then send the phone page's request log (path and browser name only; R-353).
  - Pass: the page opens. If it does not, say whether the request reached the TV (a log line or none).

## From the tester's reports and the reviews


- [ ] **T4.** **Home jank (S-41).** `tester/auto/round.sh --only health` after a 2-minute warm-up, then 20 s of RIGHT/LEFT on the apps row with
  `dumpsys gfxinfo sa.urtv.home reset` before. Pass: janky < 15 % and p99 < 120 ms in both; send `raw/gfxinfo.txt` if not.
- [ ] **T5.** **Settings section focus and lag.** Settings › «الصلاة والأذان»: Back, open it again. Note which row has the focus (owner wants the
  first). Hold ▼ for 20 rows. Pass: the focus moves every press, `dumpsys gfxinfo sa.urtv.screensaver` janky < 15 %.
- [ ] **T6.** **«النسخ التجريبية» row.** Settings › «حول والتحديث» › «تحديث تلفزيوني». Pass: nothing drawn over the first row's title (shot).
- [ ] **T7.** **Weather card rows («كنبة», 1080p).** `saver.sh home-card weather` (or the couch strip with weather). Pass: الرياح، الرطوبة،
  المحسوسة inside the card.
- [ ] **T8.** **«sport» look.** `saver.sh preset sport`, HOME, shot. Pass: «المباريات القادمة» under the date, no overlap. Put the preset back.
- [ ] **T9.** **Frozen «كل التطبيقات».** DOWN from the apps row, then 30 keys inside the grid. Pass: every key moves the focus, `logcat -d -s
  UrTVHome | grep -c frozen-screen` is at most 1.
- [ ] **T10.** **Side cards over the grid (new, OPEN).** «كنبة» with side cards on, open «كل التطبيقات», scroll down 3 rows. Pass: no side card
  drawn over the first column (FAIL today on rc3).
- [ ] **T11.** **Radio wedge.** `music.sh radio 8`, wait 90 s, `music.sh status`; then `music.sh radio 2`. Pass: station 2 `playing=1` with the
  position moving within 20 s, no `no_answer`.
- [ ] **T12.** **Mute after a home restart.** Mute; `am force-stop sa.urtv.home`; HOME; wait 60 s. Pass: `dumpsys audio | grep -i muted` true;
  `logcat -d -s UrTVMute UrTVAdhan` says nothing unmuted it.
- [ ] **T13.** **Rescue update.** `pm dump sa.urtv.rescue | grep versionCode` after `install.sh all`. Pass (after the fix): equals the release's.
  Today: stays 460.
- [ ] **T14.** **Density after a reboot.** `wm size; wm density`; `tv.py --reboot`; wait 4 min; `wm density`. Pass: no new «Override density».
  Today: 640 comes back.
- [ ] **T15.** **League table.** Matches › a followed league › «الترتيب والنتائج» for the Saudi and the English leagues. Pass: 18/20 rows, the
  «الكل / على أرضه / خارج أرضه» row, P W D L columns, OK on a row opens the quick view (▲ ▼ steps).
- [ ] **T16.** **«نلعب بالريموت».** Games › «واحد مو معنا» › «كيف تلعبون؟» = «جوالات» › room › OK on «نلعب بالريموت». Pass: the game starts on
  one remote. Put the row back to «ريموت واحد».
- [ ] **T17.** **«الأسرع» title.** Games list shot at 1080p, zoom 4x on «الأسرع». Pass: ع and ر tails whole.
- [ ] **T18.** **USB question on a fresh «جهّز كل شي» (S-40).** After `reset.sh`, install and «جهّز كل شي». Pass: «Allow USB debugging?» shows;
  capture `logcat -d | grep -i adbd` if not (the «Invalid base64 key» line).
- [ ] **T19.** **Known-bugs visuals (S-44).** At 1080p, Arabic then English: stocks card padding 24 px (measure the shot), converter ▲/▼ stays,
  «Started …» not cut, the 3 stock buttons even, «رملي» letter index readable, reminder not over the clock, «أسعار متأخرة» wording.
- [ ] **T20.** **Control centre (S-42)** and **Setup Done / mute after restart (S-43)**, **league ticks (S-45)**, **cut-off offer (S-46)**,
  **«ما يشارك» (S-48)**, **rescue copy (S-49)**, **Android 8 remote (S-50)**, **accounts (S-58)**, **focus keep (S-59)**, **screensaver
  start with the home stopped (S-60)**, **screensaver settings after reinstall (S-61)**: as written there.
- [ ] **T21.** **Matches card after midnight.** Follow a team with an evening game; look at the home card at 05:00 with «لليوم فقط» off. Pass
  (after the fix): no finished game of yesterday.
- [ ] **T22.** **Iqama bar over the apps page.** During the iqama countdown open the apps page. Pass: the bar does not cover the first row.
- [ ] **T23.** **Dock of 3.** `dock.sh` favourites = 3 apps, HOME, shot. Pass: the bar is sized to its apps (no wide empty bar).
- [ ] **T24.** **Suggested apps.** Settings › «تطبيقات مقترحة». Pass: UrTV Player listed; the Open Shelf card inside the 5 % margin.
- [ ] **T25.** **Phone keys on YouTube's profile picker (step 10).** Open YouTube to its profile picker, use the phone page's arrows and OK. Pass:
  the picker moves and opens a profile.
- [ ] **T26.** **Update page look (owner).** Open «تحديث تلفزيوني» right after the settings; owner says if the change of style is still jarring.
