# UrTV handoff: cloud → owner's server (8 Dec 2026)

Read this, then STATUS.md (same `status` branch). This file is the operating manual; STATUS.md is the live log.

## 1. What we build
- **tshi-dev/UrTV**: the Arabic-first Android TV home (sa.urtv.home), screensaver + settings app (sa.urtv.screensaver), rescue (sa.urtv.rescue), add-on (sa.urtv.extras). Branches: `master` = released (4.3.7), `next` = what the owner's TV runs (apk-next), work on `work/44-*`.
- **tshi-dev/urtv-doctor**: «فحص تلفزيونك», the diagnosis app. Channels doctor-beta / doctor-latest (Downloader code 6932655). Server = an Apps Script file the owner pastes (server/dist/doctor.gs).
- **tshi-dev/UrTV-Player** (public; releases, signing) and **tshi-dev/UrTV-Player-new** (private dev). Test builds go to the public repo as *pre-releases* (v0.11.0-rcN): never "latest" until the owner says.
- **tshi-dev/urtv-data** (public data: football archive, stations, prayer, calendar), **tshi-dev/urtv-reports** (setup reports, clean/reports.jsonl).

## 2. Rules that never change
- Anything that reaches users (a release, a public post, a stable download, a Doctor promote) needs the owner's explicit OK. Small internal fixes don't.
- Commits: author/committer `tshi-dev <272740088+tshi-dev@users.noreply.github.com>`, **no** Co-Authored-By / Claude-Session lines (the attribution gate rejects them). Never force-push; use a new branch name.
- Every change: tests (`tests/run.sh`) + Checks green + an independent review record (docs/dev/reviews/4.4.md, review_gate) before it goes to `next`. Move `next` only by fast-forward, only to a green reviewed head, only between TV test rounds.
- Design gate: no screen reaches the owner until someone LOOKED at its shots against docs/design/LAYOUT.md (one grid, edges 122/1798, cards hug content, no placeholders/robots, text fits at font 1.3, both modes). THEME.md: one soft-dark theme (#1E2126) everywhere, light only when switched.
- Talk to the owner in short, plain words (Arabic or English as he writes). Message him only with real news.
- Privacy: never put the owner's or users' names, emails, IPs or Wi-Fi names in a public repo (UrTV is public).
- **Cost (owner's order): ≤50% of before.** One job at a time. Smaller model for routine work (checks, merges, re-runs), the big one only for hard bugs/design. One combined review per release, not per fix. Check-ins every 8 h at most.

## 3. The TV (now local!)
The owner's TV: TCL G08, Android 14, 2.4 GB RAM, reachable over ADB on the LAN. Tools in UrTV/optimize/: `tv.py` (connect, reboot), `install.sh`, `saver.sh` (settings: `saver.sh show`, `appearance`, `home-card`, …), `music.sh`, `dock.sh`, `diag-remote.sh`, `share.sh`.
After every test restore: screensaver idle 45000 ms, density reset (`wm density reset`; the TV puts 640 back after reboot), TV muted, the home in front, look/cards as `saver.sh show` had them. Never disable packages by hand; never type the owner's Player URLs/logins anywhere.
The old "tester" loop (work/tester STEP.md / work/tester-report) is no longer needed: do TV steps directly.

## 4. State on 8 Dec
- `next` = 856b4d1b (rc8 + adhan focus fix; apk-next 3.730, on the TV).
- **rc9** = `work/44-rc9` b5188648 = next + Percee remote fix (R-560 era) + add-on channel + user reports 832–847. Needs: merge `work/44-review-poke2` e64e46e7 (Doctor poke, F160 fixed), renumber R-rows, ONE merge-only review, Checks, then a TV round, then `next`.
- **Also for rc9 (not started):** add `sa.urtv.doctor` to optimize/autostart.sh PKGS + SetupPrep (TCL AUTO_START / APP_AUTO_START / ASSOC_START + `appops write-settings`), only when installed.
- **rc10**: `work/44-design-a` c6833d14 (layout grid, frosted cards, monogram tiles, clock contrast; 2 open items: classic layout empty quadrant, matches card «بعد يوم» lines) + `work/44-backup-a` (settings backup/restore APPROVED, «الجديد في ٤.٤» page ACCEPTED; rows under the home must be rebuilt on the design grid: no placeholder, ≥3 apps per row, no overlap).
- **Perf**: TV is memory-starved; `work/44-perf-a` d4528ba (WebView card a11y) not merged yet; needs a meminfo check on the TV.
- **Doctor**: main e782449 = build 1011 on doctor-beta. TV test passed (after-restart job armed, survives reboot, both looks sent) when TCL auto-start is allowed. Waiting for the owner's go-ahead to promote to doctor-latest. Server 1010b `via` column optional.
- **Player**: v0.11.0-rc2 (1192, same key as v0.10.0) pre-release; next = the D-pad map round on the TV (map in the rc3 report: home/tabs/channels/guide/settings/home server/add list/player).
- **Open user cases**: TCL Percee box (Android 8) remote freezes while UrTV is home: fix in rc9 + diag-remote.sh (owner sends the user the prompt); add-on 404 for beta testers fixed by the channel rule in rc9.
- **4.4 target**: was Monday 7 Dec, missed (the Saturday resume didn't run). New target: owner to confirm.
- **Standing goal, Claude for Open Source**: applied once on 2 Dec (UrTV). Never re-apply while pending. Every round: review community PRs, merge good ones with credit (aim: 20+ outside contributors with merged PRs in 12 months), keep good-first-issues, weekly public activity. Honest only.
- **Daily**: check tshi-dev/UrTV for new issues/PRs/comments; draft replies signed «— فريق UrTV»; post nothing without the owner's OK.

## 5. 4.5 list (not now)
Icon packs; HDMI live preview (spike: work/hdmi-preview-spike); news ticker in the screensaver; option to switch off Netflix/YouTube in setup; home jank deeper work.

## 6. New setup reports 848–877 (triaged 8 Dec), in priority order
1. **Setup wizard owns the saved Wi-Fi → the home switch is skipped or reverts** (850, 852, 853, 856, 864, 869, 873; also 848/849). Workaround that worked: forget the wizard-created network / re-save Wi-Fi from TV Settings, then switch. Fix: make the setup detect it and walk the person through it (or do it safely), then retry the switch.
2. **Wi-Fi turns itself off / Play Store says no Wi-Fi** (858, 859): check whether our setup disabled something Wi-Fi depends on (setupwraith, network packages) on those TVs. Highest risk.
3. **Five copies of the app after updates** (868): find how an update adds a new copy (package/variant/launcher alias) and clean up.
4. **Club crests missing on the matches card** (860 Sharp, 864 Sony): image loading on those TVs.
5. **Adhan can't be stopped from the remote; screensaver never starts by itself** (862); screensaver not auto (865); prayer times not showing (867).
6. **On-TV setup app (beta)**: fails on Xiaomi (871), stuck at step 26 then kicked out on TV boxes/TCL (872).
7. **Kids mode has no exit without ADB; Sources key ends in TV settings** (855).
8. **Player**: seasons list focus skips the middle seasons (877): check the rc3 FocusGraph.
9. **Ideas**: move cards (851), tafsir under verses/hadith (854, data exists), a way to support the project (854), kids-safe YouTube list (864), Google Home features (857), screensaver tile in the control centre (866), photo upload in reports (868).
Also: Android 14 Google TV wireless-debugging pairing fails on macOS (870): a doc note.
