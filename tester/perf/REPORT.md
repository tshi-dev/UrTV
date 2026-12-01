# perf-boot (1 Dec) — build 3.725, TV G08, 2.4 GB RAM
Measured, 5 cold boots (3 baseline + 2 bisect), 19 samples each over about 3 min after ADB came up (about 100 s after `reboot`), `top -b -n2 -d1` (CPU % of the 400% total; the TV has 4 cores), `dumpsys meminfo -s`, and a 20-key RIGHT/LEFT walk on the home at about 30, 60 and 120 s (`gfxinfo`, ~300 frames, so ±2 points of noise). Full table: summary.txt, raw samples in raw/, the script in perf-boot-measure.sh. The screen was kept awake (WAKEUP + HOME right after ADB came up).

## Table
| case | ams_ready / enable_screen (ms since boot) | idle CPU | top CPU users (avg % of 400) | jank at 30/60/120 s | p90 / p99 |
|---|---|---|---|---|---|
| base1 | 17256 / 20905 | 340% | katniss:interactor 17.1, system_server 10.6, sa.urtv.home 4.2, webview sandbox 3.4 | 12.2 / 12.1 / 13.0 % | 61 / 73 ms |
| base2 | 15585 / 19068 | 339% | katniss 16.9, system_server 8.8, sa.urtv.home 4.8 | 15.0 / 13.0 / 12.5 % | 61 / 73 |
| base3 | 15903 / 19424 | 335% | katniss 16.7, system_server 10.7, webview 4.5, sa.urtv.home 4.1 | 12.5 / 12.7 / 13.2 %, **10 min: 17.8 %** | 61 / 69, 10 min 69 / 73 |
| **a11y_off** (Extras accessibility service off) | 15723 / 19053 | **357%** | katniss 13.2, system_server **7.1**, sa.urtv.home **1.4** | 12.2 / 16.2 / 12.2 % | 57-65 / 69-73 |
| **cards_none + look clean** | 15426 / 18637 | 330% | katniss 16.7, system_server 9.5, sa.urtv.home **1.8** | 12.9 / 12.4 / 12.3 % | 57 / 69 |
| c) saver app disabled | NOT DONE | | | | I do not disable packages by hand (standing rule) |
| d) stock launcher as home | NOT DONE | | | | not switched by hand (risk of leaving the TV without a home) |

## What it says
- **The TV is short of memory, not of CPU:** total RAM 2.4 GB, about 2.35 GB used all the time, 300-420 MB of swap in use right after boot, an idle CPU of 330-357% (so the 4 cores are mostly idle). Tasks 394-417. Swap activity (a `D` state kernel thread seen in `top`) is the likely cause of the "heavy" feel; UrTV home alone holds ~340 MB RES (14% of RAM).
- **Biggest CPU cost at boot is not ours:** `com.google.android.katniss:interactor` (Google Assistant) about 17% of one core... of the 400%, then `system_server` 9-11%. `sa.urtv.home` is 4-5%.
- **Our part:** turning the Extras accessibility service off cuts `sa.urtv.home` from 4.2 to 1.4 % and `system_server` from 10.6 to 7.1 % (idle CPU +17 points, 340 → 357%): **the biggest UrTV-caused cost I could find is the accessibility service (about 6 points of one core in the first 3 minutes).** Cards off + plain look cut `sa.urtv.home` to 1.8 %, but `system_server` stayed 9.5 %.
- **Jank on the home D-pad is the same in every case (12-16 %, p90 57-65 ms, p99 69-73 ms), also with the cards off and the accessibility service off, and it is WORSE at 10 minutes (17.8 %, p90 69):** not caused by the cards or the accessibility service; it points to the GPU / the display at 1920x1080 scaled to 4K, or to memory pressure, not to anything we draw at boot.
- **Boot:** system ready at 15-17 s (`ams_ready`), screen enabled at 18.6-20.9 s; ADB answers at about 103 s of uptime. Not affected by any of the changes (spread 15.4-17.3 s is noise).
- **What wakes:** `dumpsys alarm` has 8 lines and `jobscheduler` 14 lines mentioning sa.urtv (same in every case; not analysed further). I did not capture the BOOT_COMPLETED receivers or the network fetches in the first 2 minutes (not done).
- Caveat: n = 1 per bisect case, jank ±2 points; CPU samples are 1-second windows every ~8 s.

## Not done
Step 2 BOOT_COMPLETED receiver list and boot network fetches; bisect c and d; a 10-minute steady state for the other cases.
## State
Restored: Extras accessibility service value, home card `stocks`, look `graphite`, idle 45000, density reset (it comes back to 640 after every reboot: the TV). `saver.sh show` identical to before except the build line.
