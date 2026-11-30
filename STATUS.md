# UrTV status

One page with the state of everything. Every session reads it first and updates it when its work changes.
Last update: 30 Nov 2026, the supervisor.

## Sessions (three only)
| Session | Job |
|---|---|
| Supervisor `session_01GQfSsAEjLK5e4Q43QBCtQD` | Talks to the owner, moves `next`, keeps this page |
| Release `session_01HRGydUbBrbEdQqENGhFkSF` | Builds, fixes, merges and tags the release |
| Reviewer `session_01HRGydVNZNJnoC3KLJUogFq` | Independent review gate (docs/dev/reviews/) |

For other work (games, sports, doctor, player), open a new session for the task and archive it when it's done. Its result goes here.

## Release
| Item | State |
|---|---|
| 4.3.7 | LIVE: v4.3.695, apk-latest 3.695, master 1b14eba7 |
| 4.4 rc3 | apk-next **3.700**, next = 8de65f48. Checks green, review gate passes |
| 4.4 final | **Wed 2 Dec**, only after the owner says OK |
| Tester on 3.700 | Trigger 44-rc2-rest: density, settings at 720p, club page, games, icons, 6-minute floor. **Not started yet** |

## Waiting on the owner
- F141: automatic light mode on weak TVs (if no answer: keep it, with a release note)
- Turn on the doctor card in 4.3.7: needs «شغّل البطاقة» (content/doctor.json on:false)
- The post text for the doctor (we can draft it)
- Couch side cards beside a strip card (a 4.5 change)
- Player: OK to merge fm-channel-seed + icons-family once their builds are green (GitHub minutes reset 1 Dec)

## Doctor
- 1008 is live on doctor-latest and doctor-beta
- 1009 (the wake fix) is on main ca8fbed, CI and emulators pass. It isn't cut yet

## 4.4.1
F135, F136, F137, F138, F140, F142, the F143 rest, F147 lows, home jank, the emulator radio step (runner has no network)

## 4.5
tvOS ideas, league home, matchweek strip, «خطوط» clock, #42, repeats, research rest

## Approval rules (draft, the owner confirms)
- Without asking the owner: small fixes on work/ branches, tests, docs, moving `next` (beta) after Checks are green
- Owner's OK needed: anything that reaches users (master, tags, apk-latest, data content, the doctor card), deleting anything, spending money
