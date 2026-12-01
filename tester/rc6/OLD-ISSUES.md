# Old issues on rc6 (3.715), 1 Dec. Honest count: 26 lines, 10 run, 16 NOT run (reasons below).
| # | result | evidence / note |
|---|---|---|
| T1 #42 saver over apps | NOT TESTED | needs idle wait + `overlay allow` + reboot cycle; skipped for time |
| T2 «أكمل المشاهدة» | NOT TESTED | `logcat -s UrTVRows` is empty (no rows logged); the setting row was not opened |
| T3 phone QR | NOT TESTED | no phone |
| T4 home jank | FAIL | auto round health: jank_home_pct **23.48%** (limit 15), p99 73 ms (rc5 22.39%). The 20 s walk by hand was not repeated |
| T5 settings focus/lag | PASS | after Back + reopen the focus is on the FIRST row «الأذان» (t5f); 20 DOWN: janky 4.39%, p99 150 ms |
| T6 «النسخ التجريبية» row | NOT TESTED | not reached |
| T7 weather card | NOT TESTED | `saver.sh home-card weather` did not show a weather card on 715 (the panel stayed «الأسهم»); put back to `stocks` |
| T8 «sport» preset | NOT TESTED | the owner's preset is «couch (custom)»; `preset sport` would overwrite it with no exact way back |
| T9 frozen «كل التطبيقات» | PASS | 30 keys in the grid, `grep -c frozen-screen` = 0 |
| T10 side cards over the grid | PASS | no side card over the first column after scrolling (t10) |
| T11 radio wedge | PASS | station 8 90 s then station 2: playing=1, pos 17778 → 33794 moving, muted unchanged (logs/T11.txt) |
| T12 mute after home restart | PASS | muted true before and 60 s after `force-stop sa.urtv.home` |
| T13 rescue update | FAIL | install.sh never touches the rescue app (nothing about it in install.log); it is 715 only because I installed it by hand |
| T14 density after reboot | FAIL | `Override density: 640` is back after the reboot (logs/T14-*.txt); no crash, home on top, muted |
| T15 league table | PASS (rc5 712, not repeated on 715) | |
| T16 «نلعب بالريموت» | PASS | in the phones room ▼ moves the focus to «نلعب بالريموت» (t16d/c), OK opens the game (top activity OddOneActivity); mode put back to «ريموت واحد» (t16h) |
| T17 «الأسرع» title | PASS | zoom: ع and ر tails whole (t17-zoom) |
| T18 USB question on a fresh setup | NOT TESTED | needs `reset.sh` + new setup (destructive) |
| T19 known-bugs visuals | NOT TESTED | |
| T20 S-42...S-61 | NOT TESTED | |
| T21 matches card after midnight | NOT TESTED | time-dependent |
| T22 iqama bar | NOT TESTED | |
| T23 dock of 3 | NOT TESTED | would change the owner's favourites |
| T24 suggested apps | PASS | UrTV Player listed, «فحص تلفزيونك» (the doctor) listed now (it was missing on rc5), Open Shelf card inside the margin (t24b) |
| T25 YouTube profile picker by phone | NOT TESTED | no phone |
| T26 update page look | NOT TESTED (owner's opinion) | |
