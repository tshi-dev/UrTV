# doctor-1010d (2 Dec): Doctor 1011 over 1010 (data kept)

install -r, versionCode 1011, `logcat -c`. Both privacy lines were ON.

## Part A (no appops)
| Step | Result |
|---|---|
| 1. Full check + send, «ونشيك مرتين» ON | **PASS.** `sent true … D-TEH3-7KEC`; «after arm arm (was armed true used false taken 0 sent 0)», «after armed D-TEH3-7KEC boot_count 274», «after job scheduled in 300 s ok», «after: a TCL (auto-start control): the persisted job is the way in». (d-a1…txt) |
| 2. jobscheduler | **PASS.** `sa.urtv.doctor/.AfterJob` listed, **PERSISTED**, min latency +5m, deadline +6m. |
| 3. Reboot (`tv.py --reboot`), job still listed | **PASS.** Listed right after boot (3 entries), still PERSISTED. |
| 4. «entry job / look 1 / waits 540 s», then look 2, sent 1/2, done | **FAIL (Part A).** No `UrTVDoctor … after` line at 5 min or 15 min after boot. The system log says why: `TclAppBoot … AfterBoot (BOOT_COMPLETED broadcast)` at 06:25:27 and `… AfterJob (bind_service_form_job)` at 06:30:33 both `isAllow='false', reason='callee_does't_have_OP_AUTO_START_permission.'`. TCL blocks both the boot receiver and the job's service. The job is retried (4 entries at 15 min, 10 later). |
| TclAppBoot lines | As above (full text in d-a3-tcl-denies.txt). |

## Part B (appops, as the supervisor wrote it: the owner allows it)
Before: `AUTO_START: ignore`. `appops set sa.urtv.doctor AUTO_START allow` ok, `ASSOC_START allow` ok, `APP_AUTO_START` → «Unknown operation string» (ignored), `write-settings` ok (d-b0-appops.txt).
- **PASS (job path).** At once, the leftover job from the Part A reboot ran: 06:43:14 «after entry job», «after look 1 via job took_over none up 1093 s», «after sent 1», «after waits 534 s». Then at 06:52:14 «after look 2 via job», «after sent 2», «after done», «after off». So with AUTO_START allowed, the persisted job does the whole sequence. (d-b1-partB-after-lines.txt)
- A note: my own manual re-scan at 06:45 (sent true, `D-4CKX-SQ79`) printed «after arm keep (was armed true used false taken 1 sent 1)» and «job scheduled in 0 s» and then «after job stopped by the system» / «the job was stopped before look 2»; the job restarted at 06:46:12 («waits 362 s») and finished. Works, but the manual scan landed in the middle of the sequence.
- **NOT TESTED: «entry receiver BOOT_COMPLETED»** (the second reboot with the fresh armed report). Two fresh reports afterwards both gave `sent false` (codes D-T3KF-2ZF6 at 06:58 and one at 07:06; d-b2-resend-failed.txt), 13 and 21 minutes after the previous successful send, so no armed state to reboot on. The network was fine (github ping 38 ms). Possible rate limit on the server for one device; the log gives no HTTP reason.

**PASS 4 FAIL 1 (+1 not tested): the persisted job works and survives reboot; TCL blocks it until AUTO_START is allowed for sa.urtv.doctor; boot receiver path untested.**
Codes: D-TEH3-7KEC (sent), D-4CKX-SQ79 (sent), D-T3KF-2ZF6 (send failed).

Suggestion: Doctor 1011 needs the owner to allow auto-start for it (TCL's auto-start list) or it will not do the after-restart check on this TV. Please say if the app can show a one-line hint (or open that TCL screen) when «after: a TCL (auto-start control)» is logged.

Restored: AUTO_START back to `ignore`, ASSOC_START `default` (the owner's original state), idle 45000, density no override, muted, HOME. Doctor 1011 stays installed (it was 1009 at the start of today's tests).
