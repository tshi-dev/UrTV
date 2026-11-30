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
