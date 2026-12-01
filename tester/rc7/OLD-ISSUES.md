# Old issues on rc7 (3.725), 1 Dec — what I did in this round (the full 26 lines are in tester/rc6/OLD-ISSUES.md for T4-T5, T9-T12, T15-T17, T24, which I did NOT repeat)
| # | result | note |
|---|---|---|
| T13 rescue update | **PASS** | install.sh printed «Installed urtv-rescue.apk by streaming it (no copy on the TV)»; rescue went 715 → 725 by itself |
| T14 density after reboot | FAIL (the TV, known) | `Override density: 640` after both reboots (logs/reboots.txt) |
| T7 weather card | PARTIAL | `home-card` takes card ids (verse,hourly,year); there is no id «weather», so `home-card weather` shows nothing: that is why nothing showed on 715. The weather rows (الرياح/الرطوبة/المحسوسة) are in the football layout's weather card; `homelayout football` did NOT switch the layout this time (still couch), so not re-shot on 725 |
| T8 sport preset | INCONCLUSIVE | `preset sport` changed nothing visible and `saver.sh show` still says «couch (custom)» |
| T4 jank | FAIL (known) | 22.18% (limit 15) |
| T1, T2, T6, T19, T20, T22, T23, T25 | NOT TESTED | I ran out of time/room in this round (they need long idle waits or many navigation steps); T3, T18, T25 also need a phone / reset |
