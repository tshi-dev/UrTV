# Doctor 1008 quick check (30 Nov)
APK sha256 4c1d80aa...fb31 verified, installed over 1007 (`pm install -r`), left installed (versionName 1.0.0, build 1008). TV muted throughout.

| # | Item | Verdict | Notes |
|---|------|---------|-------|
| 1 | Unattended run: A1 not «other_key», `done` has apps:ok | **FAIL (partly)** | A1 no longer says other_key (fixed). But A1 = **WARN behind**, so `done` has `"apps":"problem"`, not ok. The WARN is real on this TV: rescue is 4.3.3 (build 460), extras build 628, home/saver build 694. `done {"apps":"problem","clock":"ok","home":"ok","pages":"ok","protected":"ok","radio":"problem","remote":"ok","saver":"ok","speed":"problem","tv":"ok","wifi":"ok"}` (raw/auto-1008.txt). radio:problem is Q1 `some_slow` (WARN). |
| 2 | Remote run: results page must not list «تطبيقاتنا» | **FAIL** | The results page shows the «تطبيقاتنا» card («فيه تحديث أحدث لتطبيقاتنا / حدّث تلفزيونك»), plus الريموت, السرعة, إذاعة القرآن (4 things need attention). Shot: shots-1008/results-remote.png. Expected once the TV is on rc2 (rescue 4.4); if the intent is that it never shows, the card/A1 WARN needs hiding. |
| 3 | Leave 1008 installed | PASS | |

## Extra findings
- **First unattended run (right after install) gave N1 FAIL offline / N2 FAIL no_internet and no `done` line; the screen fell asleep mid-run** (mWakefulness=Asleep, process still alive). The TV had internet (ping ok, network VALIDATED). Second unattended run (screen woken with KEYCODE_WAKEUP first) finished in ~70 s: N1 strong, N2 ok, N3 ok, `done` present, screen Awake until the daydream started (Dreaming at the end, idle 45 s). So: the network checks fail when the screen is asleep at start. Not reproduced when awake.
- Remote run: the keys test is timing-bound (8 s per key). My adb key presses were not in step with the prompts, so down/left/ok/back/colour/app/settings/voice show missing/skipped: an artefact of the tester's latency, not a real remote fault (right=got). The physical app/settings/mic/colour keys need the real remote.
- Nothing was sent (send=false for unattended; remote run not sent, as instructed).
