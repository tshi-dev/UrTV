# Automatic round: emulator-36

## Health metrics

| metric | now | limit | previous | change | verdict |
|---|---|---|---|---|---|
| switch_leave_ms | 182ms |  |  |  | no limit |
| switch_back_ms | 0ms |  |  |  | no limit |
| switch_jank_pct | 0% |  |  |  | no limit |
| switch_p99_ms | 4950ms |  |  |  | no limit |
| cold_start_home_ms | 1193ms | max 20000 |  |  | ok |
| cold_start_saver_ms | 1107ms | max 20000 |  |  | ok |
| jank_home_frames | 37 |  |  |  | no limit |
| jank_home_pct | 100.0% | max 100 |  |  | ok |
| jank_home_p90_ms | 48ms |  |  |  | no limit |
| jank_home_p99_ms | 53ms |  |  |  | no limit |
| pss_home_kb | 63567KB | max 350000 |  |  | ok |
| pss_saver_kb | 43228KB | max 350000 |  |  | ok |
| crashes | 0 | zero 0 |  |  | ok |
| anrs | 0 | zero 0 |  |  | ok |
| frozen_lines | 0 | zero 0 |  |  | ok |

## Checks

| step | result | what |
|---|---|---|
| install | SKIP | left out of this round (--skip / ROUND_SKIP) |
| layouts | SKIP | left out of this round (--skip / ROUND_SKIP) |
| reach | SKIP | left out of this round (--skip / ROUND_SKIP) |
| settings | SKIP | left out of this round (--skip / ROUND_SKIP) |
| saver | SKIP | left out of this round (--skip / ROUND_SKIP) |
| radio | SKIP | left out of this round (--skip / ROUND_SKIP) |
| display | SKIP | left out of this round (--skip / ROUND_SKIP) |
| font | SKIP | left out of this round (--skip / ROUND_SKIP) |
| adhan | SKIP | left out of this round (--skip / ROUND_SKIP) |
| games | SKIP | left out of this round (--skip / ROUND_SKIP) |
| radio | SKIP | left out of this round (--skip / ROUND_SKIP) |
| switch | PASS | the home out to Settings and back, 5 times: leave_ms: median 182;back_ms: median 0;jank_pct: median 0;p99_ms: median 4950; |

## Verdict

GREEN: every metric within its limit, no step failed.
