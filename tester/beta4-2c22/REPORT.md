# Beta 4 round, build 694 (apk-next 3.694, versionName 4.4; scripts from origin/next e66f8fe66) — 30 Nov

Installed with `APK_TAG=apk-next install.sh all` over 4.3.7 (690): home, screensaver, extras 4.4 (694); rescue stays 4.3.3. Then `round.sh --no-install --build 4.4b4-694` (it raised and restored the idle itself). TV muted throughout.

**Verdict: RED** — 52 PASS, 13 FAIL, 1 SKIP.

| Area | Result |
|---|---|
| layouts, reach (settings route by keys), settings styles, saver, display 720p, font 1.3, adhan (5 prayers × 4 states, read back from status) | all PASS |
| games-list | PASS (list on screen; badges for a person to read, shots/games-list.png) |
| radio-0 … radio-12 | **13 FAIL: «the row «» was not found on the stations tab»**. The row name is EMPTY in the message → the harness lost the Arabic station names (Windows encoding; same class as the b654 bug), not a product failure: shots/radio-4.png shows the real screen «تلاوة وأذان → الإذاعات» with stations listed. The radio itself was proven earlier by `music.sh radio 0` on 690. Needs a harness fix, then a re-run of `--only radio`. |
| jank_home_pct | **20.73 % (limit 15)** RED; previous 654 round 25.11 %. p90 65 ms, p99 73 ms, 492 frames. Better than 654 but still over. This TV is weak (doctor S2 weak_cpu, load average ~16, ram tier «low»/lite auto). Possibly includes the harness D-pad walk; not separated from the dream. |
| switch (home→Settings→back ×5) | leave 90 ms, back 66 ms median (PASS); switch jank 100 % has no limit and is the scripted walk. |
| cold-start-home | SKIP (system restarted the app after force-stop, TotalTime 0). |
| cold_start_saver | 1005 ms (limit 5000) ok. PSS home 48.7 MB (was 94.5 MB on 654), saver 24.3 MB. crashes 0, ANRs 0, frozen_lines 0. |

Restore: after the round `saver.sh show` matches the owner's data (the keys listed differ only because 4.3.7 does not print the beta keys: layout couch, settings style tvos, background scenes, etc. are the owner's, kept over the update). idle 45000, muted, display 1920×1080 / density 320 (unchanged), home in front.

Shots pushed: only games-list and radio-4 (no Pillow on this PC for city boxing; full set stays local in tester/auto/out/4.4b4-694 on the PC).

Left from the beta blocks: manual 2b/2c/2e, live channels (30 s), radio re-run after a harness fix.
