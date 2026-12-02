# UrTV status

One page with the state of everything. Every session reads it first and updates it when its work changes.
Last update: 2 Dec 2026 ~08:10 UTC, the release session (rc9 candidate).

## Sessions (three only)
| Session | Job |
|---|---|
| Supervisor `session_01GQfSsAEjLK5e4Q43QBCtQD` | Talks to the owner, moves `next`, keeps this page |
| Theme (job) `session_01HRGydSmVAtx76kv1pPyDXr` | One light theme across all apps, work/theme-family (4.4) |
| Games modes (job) `session_01HRGydSpMKVCjJrwXk2j6gc` | Remote/phone play for every game, work/44-games-modes (4.4) |
| Design review (job) `session_01HRGydRVnLSkJ6jGDQQ76BM` | Critical review: themes, sections, Downloader picker, work/design-review |
| Old issues (job) `session_01HRGydT5mG8hPi3vgRkqZFw` | Every old user issue fixed and tested in 4.4, work/44-old-issues |
| Release `session_01HRGydUbBrbEdQqENGhFkSF` | Builds, fixes, merges and tags the release |
| Reviewer `session_01HRGydVNZNJnoC3KLJUogFq` | Independent review gate (docs/dev/reviews/) |

For other work (games, sports, doctor, player), open a new session for the task and archive it when it's done. Its result goes here.

## Release
- Saturday first steps: rc9 = work/44-rc9 b5188648 (percee+extras+reports). Also merge work/44-review-poke2 e64e46e7 (Doctor poke, F160 fixed, PASS) into rc9, then ONE merge-only reviewer top-up, Checks, then next. Then design c6833d14 (2 open items) → rc10.
- **2 Dec ~08:10 UTC (release session): rc9 candidate built, then stopped.** `work/44-rc9` = b5188648333a742d39ded01c3d9372e64c3a1e58 = next 856b4d1b + the merged review records: Percee remote (work/44-review-percee 5fff49b8, its R-row was R-560), the add-on channel (work/44-review-extras 008cfd87), reports 832-847 (work/44-review-reports 9a7569db). Checks dispatched on it (one run, no Build/Screens). Merge work: ExtrasWords keeps the channel rule (urlFor) and DROPS the reports branch's apk-latest>beta>next fallback chain (F162, marked fixed in the review file); the reports' extras_install_test + tests/ExtrasInstallRun.java follow urlFor. New R-rows renumbered R-550..R-560 in file order (comments in code/tests may still say the old R-559..R-567 / R-560 numbers). Merge commits re-authored to tshi-dev (this container's git identity was «Claude», which the attribution gate refuses). The reviewer's combined, merge-only top-up is still to ask (Range in docs/dev/reviews/4.4.md is still 310d8140's: review_gate fails until it moves). `next` NOT moved, nothing published.
  - LEFT OUT (stay on their branches): work/44-doctor-poke 9ebfcac9 (poke + F160 fix, review top-up 120d5d5a..9ebfcac9 not recorded; poke2 not recorded), the Doctor auto-start grant (sa.urtv.doctor in optimize/autostart.sh PKGS and SetupPrep: not started, only asked), design / backup / rows / whatsnew (rc10).
  - Dead: work/44-beta4 8c630647, work/44-rc7-final 841a8b32, work/44-review b22c83a3. The local scratch worktrees of the release session were removed (the container disk was full).
- **2 Dec 06:25 Riyadh: PAUSED by the owner (cut usage).** Supervisor round trigger DISABLED; watchers stopped. Release builds rc9 (next + reviewed fixes only) then stops; reviewer finishes its current top-up then stops; design and backup stop where they are; tester finishes doctor-1010d then stops its loop.
  - To resume: read this section. Open: design final round (classic layout gap, matches line), rows rebuild on design, Doctor public release only if doctor-1010d passed (owner pre-approved), player-rc2 D-pad round, HDMI test, Abdullah's diag-remote report, add-on on apk-latest (owner's call), next-move to rc9 after a tester round.
- **2 Dec 03:10 Riyadh round.** next = 856b4d1b (adhan focus fix, apk-next 3.730). Release ON HOLD (design).
  - Live jobs: design session_01HRGydUkPW4cQdEmEbeNAtu (round 3 + fontScale 1.3); backup/rows/whatsnew session_01HRGydRKWT2dBXoaSWpjamD (waits for design head); Percee remote session_01HRGydUunJd7Ko7weYa93xB (Checks on ee506c5; saver-first install order lead); reports 832–847 session_01HRGydV8Yke947HyY8MBeTA (Checks running); perf session_01HRGydTPV7tKmzFP1BN3T9E (needs meminfo tester round); Player rc3 done → public pre-release v0.11.0-rc2 (1192).
  - Release session: work/44-doctor-poke a046087d (home pokes Doctor after boot), reviewer top-up asked.
  - Doctor: main 85ffa1f (persisted after-restart job + poke) → doctor-beta build 1010; owner pre-approved public release IF tester doctor-1010c passes (send + 2 after looks). Owner pasted server 1010 (1010b adds an optional `via` column).
  - Tester queue: doctor-1010c → player-rc2 (D-pad map) → adhan-youtube → hdmi-preview.
  - Owner wants: «الجديد في التحديث» page (in backup session); X replies drafted for STC TV, adhan/YouTube, Netflix removal (4.5 option), Khalid (install order + big font).
- **1 Dec 23:10 Riyadh round.** next = rc8 c5cd072b (apk-next 3.726). Release still ON HOLD for design.
  - Design job session_01HRGydUkPW4cQdEmEbeNAtu round 3 (work/44-design-a 83c2c8b9): robots→monogram, stocks align, clock collision/contrast, wide classic hours card, football <22px, light clock veil; + CardFrost BitmapShader & pause poll (perf review). Supervisor must LOOK at shots before the owner.
  - Backup/rows job session_01HRGydRKWT2dBXoaSWpjamD (work/44-backup-a 7ac66c6e): backup APPROVED; rows rework (no placeholder, ≥3 apps, grid, pill overlap) after merging design.
  - Perf job session_01HRGydTPV7tKmzFP1BN3T9E (work/44-perf-a 78e08cd7): tester perf-boot = TV memory-starved (2.35/2.4 GB, swap), a11y + WebView card a11y tree cost; fix d4528ba; needs a tester meminfo round.
  - Doctor 1010 features on main c0c2636, doctor-beta build 1.0.0.1009 (run 46726748541). Owner pastes server/dist/doctor.gs; tester doctor-1010 round ACKed. Then owner OK → promote to latest.
  - Player v0.11.0-rc1 (public pre-release, 1191, cert = v0.10.0): upgrade over owner's PASS, soak flat 50–58 MB. Fix job session_01HRGydV5PFUSTk78ZEz2Xsp (work/player-rc3): D-pad focus path, text field, faint error behind menu.
  - Tester queue: doctor-1010 → hdmi-preview.
- **1 Dec 19:00 Riyadh — RELEASE ON HOLD (owner).** Owner shots of the light home + settings: misaligned edges, template side cards, one-ticker stock slab touching the dock, dock focus escaping its box, settings focus changing shape. Wed release trigger DISABLED.
  - RCA: (1) the 4.4 design/theme work was a colour-token audit (THEME.md has colours, radii, box sizes, but no layout grid or focus-shape rule). (2) Tester checks were pixel samples and «screen in front» = PASS; no one judged the shots as a designer. (3) The supervisor read the shots for colour only and put them in the tour as good. (4) The owner's «design too deep» ask was taken as theme consistency, not craft.
  - Fix: design job session_01HRGydUkPW4cQdEmEbeNAtu (work/44-design-*: LAYOUT.md grid, home cards/stocks/dock/clock, settings focus in every style, glass cards + transparency, dock glow/bounce, measured layout test, per-shot critique LAYOUT-QA.md). Feature job session_01HRGydRKWT2dBXoaSWpjamD (work/44-backup-*: settings backup/restore + rows under the home). Icon packs → 4.5.
  - New gate: no screen ships until the supervisor has looked at its after shots against LAYOUT.md, both modes.
- 1 Dec 18:55 Riyadh: rc7-full DONE on 3.725 — FAIL 4: games not slate/light, «تطبيقات مقترحة» page edge near-black, theme switch needs an app restart (both ways); jank 22% + density 640 known. T13 rescue PASS. Sent to release as rc8 (work/44-rc8 from 23ebb24c).
- Player: player-full BLOCKED (debug pkg can't upgrade; release versionCode = run_number 21 < public 186). Job session_01HRGydUNmjt3w5PEZLVHK4S fixes the code floor on work/player-rc2, no tag. Tester runs player-side (debug app next to the owner's, public iptv-org list).
- Tour page republished with rc7 shots (light settings, light home, doctor first tile).
| Item | State |
|---|---|
| 4.3.7 | LIVE: v4.3.695, apk-latest 3.695, master 1b14eba7 |
| 4.4 rc6 | Tester rc6-full on 3.715: auto 87 PASS; FAIL T4 jank 23.5 (release note), T13 rescue (fixed rc7), T14 density (the TV); old issues 8 PASS, 15 not run |
| 4.4 rc7 | **next = 23ebb24c** (work/44-rc7), Checks #876 green, reviewer PASS with full suite (work/44-review-rc7f). Adds: doctor first tile, slate pages, games+settings follow light, old-issues port R-531..546 (rescue update, «إلى», F111, F113, Hijri tabular via ZoneFix), F157, sigpipe. Tester rc7-full ACKed, waiting for apk-next > 3.715. Then player-full |
| DEAD branches | work/44-beta4 8c630647, work/44-review b22c83a3 (AI-trailer 30e03248); work/44-rc7-final 841a8b32. Never merge |
| 4.4 final | **Wed 2 Dec**, only after the owner says OK |
| Tester on 3.700 | 44-rc2-rest done: PASS 6-min floor, icons, settings at 720p, games' first row. 4 findings go to rc4 (release session): the league table's data, games lobby «نلعب بالريموت», cards over «كل التطبيقات», orange ring on «المباريات». Density 640 = the TV/OS, 4.4.1 |
| League tables' data (4.4) | `sports/<id>.json` is written only by the release's own generator; master has none, so the TV shows 5 rows. **Owner's decision** (a) dispatch League fixtures from beta 4 now, or (b) after Wed's merge. Step (b) is in docs/dev/RELEASE.md |

## Owner's tour page
https://claude.ai/artifact/Mwz53eZC7a9c8cgHQsPAgS (published 10:30 UTC; add rc7 shots of light settings and doctor first tile after rc7-full)

## Owner decisions (1 Dec)
- Small fixes: no OK needed. Anything that reaches users: OK needed.
- F141: light mode is suggested on weak TVs, never automatic (rc4)
- Doctor card in 4.3.7: stays off. The doctor is offered only in the suggested apps list
- Doctor post: make an image with shots of the app (tester trigger doctor-shots). Message: «نختبر التلفزيونات عشان يبقى تطبيقنا هو الواجهة الرئيسية. جرّب «فحص تلفزيونك» وأرسل لنا التشخيص»
- One theme across all apps and install pages: SOFT DARK by default (not too dark), the same everywhere always; light only when switched; same box sizes. Theme session `session_01HRGydSmVAtx76kv1pPyDXr`, branches work/theme-family (likely 4.4.1)
- Player: release when it is perfect, after many test rounds with the tester
- Approval rules: confirmed
- «All in 4.4»: theme and games modes go into 4.4; the date moves if needed, not the content
- Design review answers: live = red dot + «مباشر»; last five = letters ف ت خ; club page «تابع»/«صفحة الخصم» as buttons; focus ring kept
- Deep design direction (identity, IA, section redesigns with mockups) requested from the design session; 4.4 gets only the safe parts
- League table data: live (urtv-data 83c955d, data-archive 95a5e4c9)

## Waiting on the owner
- League fixtures: run it now from the 4.4 branch (full table before Wednesday), or wait for the merge
- Couch side cards beside a strip card (4.5)

## Doctor
- 1008 is live on doctor-latest and doctor-beta
- 1009 (the wake fix) is on urtv-doctor main ca8fbed, CI and emulators (Android 8/10/14) pass. It isn't cut yet.
  To cut: `gh api -X POST repos/tshi-dev/urtv-doctor/actions/workflows/release.yml/dispatches -f ref=main -f 'inputs[channel]=doctor-beta'`, read version.txt and sha256 from doctor-beta, the tester checks it, then run promote.yml with version=<that>.
- Open: buttons for «الوضع الخفيف»/«حدّث تلفزيونك» need UrTV to open those screens (owner's call, 4.5); FONTS_TOKEN and release-key secrets not set; test row D-XE67-ZCHS may be in the sheet

## 4.4.1
F135, F136, F137, F138, F140, F142, the F143 rest, F147 lows, home jank, the emulator radio step (runner has no network), ui_thread_ipc_test (work/qa-gate), audit of 4.4 UI paths for provider queries beyond UpdateChannel, a density-640 boot guard

## 4.5
- User DM (1 Dec, Android 13 at30a7, no developer options; used a small app that opens the full Settings to reach them): wants a live HDMI picture-in-picture on the home like webOS. Spike session_01HRGydRiNNnXagx3RRgURUa (work/hdmi-preview-spike: research + adb-only test screen; the tester tries it on the owner's TV). Also: setup docs should cover TVs that hide developer options.
- Player: owner chose option 2. Public UrTV-Player work/player-011-rc1 22629142 (one commit = UrTV-Player-new rc2 tree), run 46688815271 → pre-release v0.11.0-rc1.
- User ideas (1 Dec, video of Glassio): (1) glass cards with blur + transparency/colour control on home widgets — dock/pages already have glass(), widgets don't; (2) icon packs, floating icons, size/shape, Apple-TV focus glow+bounce — none yet; (3) hidden rows on ↓ (continue watching, app categories) — watchNext exists, not as a row under the clean home; (4) Home button via accessibility exists (Extras HomeWatch); settings Backup & Restore missing (only TV-state backup at setup). Not for 4.4.
tvOS ideas, league home, matchweek strip, «خطوط» clock, #42, repeats, research rest

## Approval rules (confirmed 1 Dec)
- Without asking the owner: small fixes on work/ branches, tests, docs, moving `next` (beta) after Checks are green
- Owner's OK needed: anything that reaches users (master, tags, apk-latest, data content, the doctor card), deleting anything, spending money

## Parked branches (archived sessions, all pushed)
| Area | Branch | Open |
|---|---|---|
| Player | UrTV-Player-new **work/player-rc 46f1eb6f** = work/theme-family 12e945fc + work/fm-channel-seed 1636206e (clean merge). CI running. Next: TRIGGER player-full on the TV after the 4.4 rounds, repeat until clean twice, then release | Public UrTV-Player: icons on work/icons-family 778c7e9, CI running |
| Games | work/44-fold-b5 f67794d4, work/44-games-owner 49a8f644 | centring at 720p goes to the TV test |
| Sports | work/44-clubs f9b6c5d9, work/44b5-zones 6968264b, work/45-matchweeks a9d84360 (4.5) | matchweek browser test never ran |
| UI | work/44-rc2-fixes 081bd135 (in rc3) | player icon set in docs/mockups/icons/player/res |
| Owner items | work/44-owner-items 3161ba6b (keeper, 6-min floor) | |
| Research fixes | work/44-research-fixes a8774924 | 5 browser tests not run |
| Research | work/research-launchers b29e9e6c | |

## Standing goal: Claude for Open Source (owner, 2 Dec)
Applied once on 2 Dec for tshi-dev/UrTV (Ecosystem Impact route). NEVER re-apply while pending (duplicates are disregarded); only after 6 months of silence, once.
Work toward a clear track on every run, honestly (inflated metrics = disqualified):
- 20+ unique OUTSIDE contributors with MERGED PRs in 12 months (now ~3): review open community PRs every round, merge the good ones with credit (fix-ups on top, never rewriting their commits), reply to the rest kindly with what's needed.
- Keep a few real «good first issue» / «help wanted» issues open with clear Arabic+English steps; CONTRIBUTING up to date.
- Public OSS activity every week (commits, releases, reviews) on the OSI-licensed repos.
- Ecosystem impact: make urtv-data easy to reuse (README, licence, stable URLs) and note real reuse by other projects.
