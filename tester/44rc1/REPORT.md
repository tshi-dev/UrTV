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
