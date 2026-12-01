# Automatic round: emulator-37

## Health metrics

| metric | now | limit | previous | change | verdict |
|---|---|---|---|---|---|
| switch_leave_ms | 216ms |  |  |  | no limit |
| switch_back_ms | 0ms |  |  |  | no limit |
| switch_jank_pct | 0% |  |  |  | no limit |
| switch_p99_ms | 4950ms |  |  |  | no limit |
| cold_start_home_ms | 1451ms | max 20000 |  |  | ok |
| cold_start_saver_ms | 1445ms | max 20000 |  |  | ok |
| jank_home_frames | 37 |  |  |  | no limit |
| jank_home_pct | 100.0% | max 100 |  |  | ok |
| jank_home_p90_ms | 57ms |  |  |  | no limit |
| jank_home_p99_ms | 65ms |  |  |  | no limit |
| pss_home_kb | 63714KB | max 350000 |  |  | ok |
| pss_saver_kb | 44694KB | max 350000 |  |  | ok |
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
| switch | PASS | the home out to Settings and back, 5 times: leave_ms: median 216;back_ms: median 0;jank_pct: median 0;p99_ms: median 4950; |

## Verdict

GREEN: every metric within its limit, no step failed.
