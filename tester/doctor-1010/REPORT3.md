# doctor-1010c (2 Dec): Doctor 1010 — persisted after-restart job

Installed 1010 over 1009 (`install -r`, versionCode 1010, same key), `logcat -c`. The privacy screen already had both lines ON («إرسال التقرير» and «ونشيك مرتين…»; shot c-2).

| Step | Result |
|---|---|
| 1. install -r, logcat -c | PASS |
| 2. Full check, send | Sent: `sent true … code D-FZW4-JFDB` (shot c-1). **FAIL: no «after armed … boot_count N» and no «after job scheduled in 300 s ok» in UrTVDoctor logcat** (checked at once, and again after leaving the results screen with OK). |
| 3. `dumpsys jobscheduler` shows AfterJob, persisted | **FAIL: AfterJob not listed** (0 matches; no doctor job at all; `dumpsys alarm` 0 either). |
| 4. reboot (`tv.py --reboot`), TV up | PASS (up 3 min, density reset after) |
| 5. job right after boot | **FAIL: not listed** |
| 6. «after entry job / look 1 / waits 540 s» (or «entry receiver BOOT_COMPLETED») within ~5 min | **FAIL: no `after` line in UrTVDoctor at 5 min or 15 min.** TCL's boot manager did start the component at boot: `TclAppBoot … calleeComponent 'sa.urtv.doctor/.AfterBoot', bootType 'broadcast'` at 03:43:19 (my log line was cut before the isAllow/reason part), but the app wrote nothing. |
| 7. look 2, sent 1, sent 2, done | **FAIL: nothing** (no look, no second report) |
| 8. Poke test (done on the running TV 18 min after boot, not on a second reboot, to save 20 min) | **FAIL: TCL blocks it**: `content call --uri content://sa.urtv.doctor.after --method after_boot` → «Could not find provider: sa.urtv.doctor.after»; system log: `[TclAppBoot]:forbid start Provider … className=sa.urtv.doctor.AfterPoke`; `TclAppBootInfo{ calleeComponent 'sa.urtv.doctor/.AfterPoke', bootType 'content_provider', isAutoStart 'true', isAllow 'false', reason 'callee_does't_have_OP_AUTO_START_permission.' }` |
| 9. TclAppBootManagerImpl lines for sa.urtv.doctor | See 8: TCL denies AfterPoke for lack of OP_AUTO_START (the app's auto-start permission, which a user can grant in the TV's «auto start» list). AfterBoot broadcast at boot was dispatched by TCL (shown above). Boot-time lines beyond the first 260 chars were not kept. |

**PASS 2 FAIL 6** (steps 1, 4 pass; 2, 3, 5, 6/7, 8 fail).

Most likely cause: the after-restart code does not start. 1010 never logs «after armed» or schedules the job right after the scan, so there is no JobScheduler job to survive the reboot; and TCL denies the auto-start for the poke provider (and probably for the boot receiver's work) because sa.urtv.doctor lacks OP_AUTO_START. Please check why `armed`/`job scheduled` is not logged when the toggle is ON and the report is sent (is it only armed when the toggle is switched ON, or from a different path?). Toggle state was ON before I started (set in the earlier test); not changed.

Restored: idle 45000, density no override, muted (STREAM_MUSIC Muted true), HOME in front. Doctor 1010 stays installed.
