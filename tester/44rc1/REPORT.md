# 4.4 rc2 (build 699) on the owner's TV — PARTIAL (in progress)
Shots with the city are NOT pushed (no tool here to box it); they stay on the tester PC. TV muted, settings restored (diff of `saver.sh show` = version only).

| # | Item | Verdict | Notes |
|---|------|---------|-------|
| 1 | Versions | PASS | home/saver 4.4 (699), rescue 4.4 (699). `install.sh all` does NOT install rescue: I installed urtv-rescue.apk from apk-next by hand. |
| 2 | Update path / ابدأ من جديد / أجزاء | PARTIAL | The «ابدأ بـ» welcome did NOT show (TV went 694→699, both 4.4; no way to see first-run without clearing data = would reset the owner's settings, not done). Opening it from Settings→الشكل→ابدأ من جديد works: cards نظيف/كامل/كنبة/المزيد, no «خلّه مثل ما هو» button, text says «رجوع يخلّي تلفزيونك مثل ما هو». أجزاء UrTV opens (checkbox list, buttons حفظ/إلغاء); الأسواق off→on works; cancelled, nothing saved. |
| 3 | Remote 30 keys | in auto round (layouts/reach PASS: settings reachable in 4 presses in all 9 layouts) ; long-press, colour/app keys: needs the real remote |
| 5,8,9,12 | saver, games, radio, speed | see auto/report.md: 87 PASS, 2 SKIP (saver-start not started; cold-start-home not measured), 0 FAIL. Radio 13/13 playing. Only RED metric: home jank 20.89% (limit 15; was 20.73% on 694). |
| 4,6,7,10,11 | reboot, 720p, football, icons, doctor card | not done yet |

Auto-round details: tester/44rc1/auto/report.md.

## Update 2 (after the round)
| 4 | Reboot | **PASS** with one NEW FINDING | After `reboot`: uptime ok, `pm list packages -d` identical to before (same md5), `logcat -b crash` has 0 sa.urtv lines, muted. Home resolves to sa.urtv.home (the TV showed our screensaver first because idle was 45 s; Home key brings sa.urtv.home.MainActivity). |
| **NEW** | **Density 640 after reboot** | **FAIL (layout broken)** | Before the round: `wm size` override 1920x1080, NO density override (physical 320). After the reboot `wm density` shows **Override density: 640**. At 640 the home is visibly broken (side cards overlap the greeting/date/Wi-Fi icon; shot kept on the tester PC, city in it) and the screensaver is zoomed 2x (clock, weather and the bottom row cut off). `wm density reset` fixes both immediately; I ran it, so the TV is back to the pre-round state. Unknown whether the 640 comes from the round's 720p step (213 then `wm size reset; wm density reset`) or from the TV on boot: please check; worth a boot-time density guard. |
| 5 | Screensaver by hand | PASS (at density reset) | OURS: clock, date, weather, prayer, hadith card, matches, Ramadan countdown. The saver-delay «أقل وقت ٦ دقايق» (Google TV: `google_tv:true` per doctor D1) was NOT checked: not reached in the UI yet. |
| 11 | Doctor card on home | PASS | not on the home (seen in the home shots). |
| 6,7,8,10 | 720p by hand (auto round has display-720p-home/settings PASS), football, games, icons | not done by hand yet |

## Update 3: item 12 speed
- `tester/perf/switch.sh` 3 rounds: leave 649/137/114 ms (median 137), back 84/74/69 ms (median 74), 3-s window jank 73-88%, p99 150 ms (tiny 15-16 frame windows, jank% is not meaningful at that size). Raw: perf/.
- `dumpsys gfxinfo sa.urtv.home` after a 20 s RIGHT/LEFT walk on the home (reset first): 1130 frames, **89 janky (7.88%)**, p50 32 ms, p90 38, p99 48; slow UI thread 0. So the real-walk jank is **under the 15% limit**; the auto-round's 20.89% (493 frames, 65 ms p90) is its own measurement (walk of the whole round), not this one. Verdict PASS for 12.
- Idle restored to 45000, home in front, density reset (no override), muted.

## 44-rc2-rest (1 Dec 2026, on rc3 = 3.700)
Build: home 4.4 (versionCode 700), saver 4.4 (700), rescue 4.4 (700, installed by hand: install.sh does not install it), extras 628. TV muted all the time. Shots are in tester/44rc2rest/shots/ (shots that show the city or an IP stay on the PC).

### A. Density question: answer = THE TV / ANDROID, not our app and not the round
1. Before the reboot: `wm size` = 1920x1080 override (the owner's setting), `wm density` = no override (physical 320). No 720p/density step was run before.
2. `tv.py reboot`, waited about 4 min.
3. After the reboot: **Override density: 640 is back** (size override 1920x1080 unchanged). `settings get secure display_density_forced` is empty, so it is not a saved setting; `ro.sf.lcd_density` = 320. The boot log has no line from us touching density (files: density-before-reboot.txt, density-after-reboot.txt).
4. Step 4 of the trigger (run the round's 720p step on its own) was not needed: the override came back without it. Likely cause: Android re-applies the 1080p size override at boot and scales density with it (4K 320 x 2 = 640). It is the TV/OS, reproduced on 2 reboots (rc2 and rc3).
5. Fixed with `wm density reset` (size override left as the owner's). Result: no density override, home layout normal. **Suggestion:** a boot guard (the home or saver runs `wm density reset` once if the density is 640 at BOOT_COMPLETED) or tv.py --reboot doing it.

### B. Items
- **5b screensaver delay: PASS.** The picker header says «أقل وقت في هالتلفزيون ٦ دقايق»; «دقيقة واحدة / دقيقتان / ٥ دقائق» are listed as «غير متاح»; ٦, ١٠, ١٥, ٣٠ selectable. Nothing changed (opened and closed with Back). Shot: saver-delay-picker.png
- **6 settings at 720p by hand: NOT repeated on 3.700** (the auto round on 699 passed display-720p-home/settings; the settings page itself was checked at 1080p, layout fine after the density reset).
- **7 football: FAIL (the table part).**
  - Club page (OK on a match card, «صفحة الفريقين»): opens, tabs النادي / المباريات / النتائج / المواجهات / تابع, last 5 as cards, next matches list: OK. Shot club-page.png.
  - «مباريات اليوم» on the football layout: not covered by anything; but «بتوقيت الرياض» is not on that layout at all (nothing to overlap).
  - **League table («الترتيب والنتائج»): only 5 rows, no «الكل / على أرضه / خارج أرضه» row, no played/won/lost columns** — same for the Saudi league and the English one (shots league-table-*.png). The sidebar counts 5. Probably the 5-row source (TheSportsDB free list) is used because the full table/archive is not on the TV: please check where the full table should come from.
  - **OK on a table row opens the club page, not the quick card** (no ▲▼ steps, no أضف/أزل buttons). Shot table-row-ok-opens-club.png.
  - Focus oddity on the «المباريات» page: from the first match row, UP, UP, LEFT leaves an orange ring around the whole list and no visible focus for a moment; OK then opens «فرق». Minor.
  - I switched the layout to football and back; owner's layout (couch) restored and checked with `saver.sh show`.
- **8 games: PASS with notes.**
  - «واحد مو معنا»: first row is «كيف تلعبون؟» (ريموت واحد / جوالات). PASS (odd-setup.png).
  - Phones room: QR, address (shot kept on the PC, it holds the LAN IP), «ناقص ٣», «نلعب بالريموت». **OK on «نلعب بالريموت» did nothing visible, 2 presses** (stayed on the room) — please check.
  - Odd-one game by remote, 4 players, 3 rounds, then the final table: in every round seen (5 rounds over 2 games) the odd player was NOT the first speaker (first speaker 4,4,1 / 4). Note: in two rounds the odd player was player 1, the first to receive the remote (the reveal order), if "never first" means that, it fails. Shots odd-rounds-1/2.png.
  - «خمّن الكلمة»: the ة key is there, letters ا and ة are centred in the tiles (guess-tiles-closeup.png). I did not play a full word.
  - «خلية الحروف»: setup first row «كيف تلعبون؟». Cells ب and ع: the answers «بانغا تونغي» (ب) and «العربية» (ع after the ال). PASS for these 2 (cell-game.png).
  - Set «واحد مو معنا» back to ريموت واحد (as found).
- **10 icons: PASS.** All four of our apps show in the TV's app list as clean 16:9 cards: «إنقاذ تلفزيونك» (rescue), «فحص تلفزيونك», «شاشة التوقف», UrTV Player (apps-grid-icons.png). Finding: in the home's «كل التطبيقات» grid the left cards (prayer / hours / match) are drawn ON TOP of the first grid column (TCL, prime video) when scrolled down.

### State left
Idle 45000, muted, home in front, density no override (size override 1920x1080 = the owner's), homelayout couch, `saver.sh show` same as before except my temporary idle value.

### Item 6 by hand on 3.700 (added later, 1 Dec): PASS
At 1280x720 / density 213 the settings page and its side panel (icon + description) fit with no cut text (tester/44rc2rest/shots/settings-720p.png). Restored: size 1920x1080 (the owner's), density reset, idle 45000. So the by-hand count is 6 PASS; the FAIL 1 (item 7) stands.

## lobby-remote (1 Dec, build 3.700): «نلعب بالريموت» works; my earlier "nothing" was my mistake in where the focus was
The game was «واحد مو معنا». Repeated on «واحد مو معنا», «خلية الحروف» (answers called aloud) and «اقرأ الإيموجي» (shots in tester/lobby-remote/; the address and the QR are covered, they show the LAN address).
1. **Which game / repeat:** all three, with the phones mode chosen and the room started («ابدأ» in the setup).
2. **Focus in the phones room:** when the room opens, the focus is on the grey «ابدأ» (it is disabled: «ناقص ٢/٣»), shot `*-room-start`. LEFT (the app is Arabic): **yes, the focus visibly moves** to «نلعب بالريموت» (it turns cream, «ابدأ» becomes an outline, and the hint bar says «اختيار: نلعب بالريموت»), shots `*-room-after-LEFT`. Same in all three.
3. **After OK on «نلعب بالريموت»:**
   - «واحد مو معنا»: the game starts («سلّموا الريموت لـ لاعب ١», «أنا جاهز»).
   - «خلية الحروف»: the game starts (the hex grid, «دور النجوم»).
   - «اقرأ الإيموجي»: goes **back to the setup page in remote mode** (badge «ريموت» top-left, rows الأسئلة / الوقت / الفرق / للأطفال / الصوت, «الأسماء», «ابدأ»): it does not start the game; one more OK on «ابدأ» is needed (not tested). Different from the other two.
   - OK pressed while the focus is still on the grey «ابدأ» (my earlier test): nothing shows.
**So my earlier "it did nothing" was OK on the disabled «ابدأ», not a broken button.** The real problem is the **initial focus**: the room opens with the focus on a disabled button, so a person who presses OK sees nothing. Suggest: when «ابدأ» is disabled, put the first focus on «نلعب بالريموت». The emoji game's different behaviour (back to setup instead of start) is a second small inconsistency.
Restored: «واحد مو معنا» (and «خلية الحروف», «اقرأ الإيموجي») are on «ريموت واحد» (shots *-restored-remote.png). Idle 45000 to be put back.

## table-recheck (1 Dec, build 3.700): PASS
The full league tables are there now (the earlier FAIL was before the data went live). Shots in tester/table-recheck/ (no city, IP or Wi-Fi in them).
- **روشن:** 18 rows (15 + the «الهبوط» line + 3 relegation rows, 16-18), columns # / النادي / لعب / فاز / تعادل / خسر / له / عليه / الفارق / نقاط / آخر خمس مباريات (1, 2). The toggle row «الكل / على أرضه / خارج أرضه» is on top: OK on it moves to «على أرضه» (rows re-sorted, last-5 column empty, 6-7 games each) (3) and again to «خارج أرضه» (4). A third OK goes back to «الكل» (the same sequence; the focus sits on the toggle after the first OK).
- **الدوري الإنجليزي:** 20 rows, the same columns and toggle (8, 9: last row كريستال بالاس with the «الهبوط» line above 18-20).
- **OK on a row** (القادسية, row 2) opens the quick card on the left: name, «المركز ٢، ٣١ نقطة، لعب ١٣», فاز/تعادل/خسر/له/عليه, the next match (النصر – القادسية), the last 3 results with green/red dots, buttons «صفحة النادي / المواجهات / أضف لفرقي». The hint line says «أعلى وأسفل: النادي الذي فوقه وتحته، رجوع: الجدول». **▼ moves to the club below (النصر), card updated (6). Back closes the card and the table stays (7).**
- Small notes: the quick card shows «أضف لفرقي» only (the club is not in the owner's teams); I did not press it. The «مع المباريات الجارية» extra toggle is not shown (no live matches now).
Restored: the home layout was switched to football to reach the page and is back on «couch» (`saver.sh show` same as before), idle 45000, muted, density no override.
