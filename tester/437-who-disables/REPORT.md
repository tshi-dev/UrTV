# 4.3.7: who disables partnercustomizer / partnersetup / usercenter at boot (29 Nov, build 690)

Scripts refreshed from origin/work/rel-437. TV muted. Whole boot logcat NOT pushed (can hold Wi-Fi/IP data); raw/ has only the lines matching the three packages and any disable/setComponentEnabled word, with IPs/MACs masked.

| Step | Result |
|------|--------|
| 1 grep before | **empty** (already enabled since the earlier re-check, reboots #2/#3) — so keep.sh printed no «Turning back on», it had nothing to change |
| Run A: keep.sh → reboot at once (~5 s) | after 3 min: grep **empty**. Boot logcat: the three packages start normally (BOOT_COMPLETED to usercenter, partnersetup process started); **no disable / setComponentEnabled / COMPONENT_ENABLED_STATE line** for any of them. |
| Run B: keep.sh → 30 s → `sync` → reboot | after 3 min: grep **empty**; same, no disable line. |
| Search for who disables | nothing found in the boot log of A or B (see raw/boot-hits-A.txt, -B.txt). |

Caveat: **neither run reproduces the original loss**, because both started from «already enabled», so keep.sh did not enable anything this time. The failure seen on the first reboot after the first real enable (re-check report, reboot #1) therefore remains unexplained here. To test the «written ~10 s late» idea properly the packages must be disabled first (a state I will not create myself: I never disable/enable packages by hand). If you want it, ask me to do it with your explicit OK, or give me a script that does it, and I run: disable → keep.sh → reboot at once (A) vs. disable → keep.sh → 30 s → sync → reboot (B).

TV: muted, home in front, channel `next`, build 690.
