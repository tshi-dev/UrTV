# rc7 round (1 Dec) — build 3.725: home 725, saver 725, **rescue 725 (updated by install.sh)**, extras 628, doctor 1008
0. **T13 PASS**: `install.sh all` printed «Installed urtv-rescue.apk by streaming it (no copy on the TV)»; rescue 715 → 725 without my help.
1. **Auto round: 87 PASS, 0 FAIL, 2 SKIP; red: jank_home_pct 22.18%** (rc6 23.48%). Files tester/rc7/auto/.
2. **rc7 changes**
   - Doctor is the FIRST tile in «تطبيقات مقترحة»: PASS (a2-suggested.png).
   - Slate #1E2126 (30,33,38) sampled: rescue = exactly slate; **settings now (27,30,34) = slate-ish PASS**; **«تطبيقات مقترحة»: the page edge/background is (16,18,18) near-black** (the tiles are slate) = FAIL-ish; **games (28,26,23) is still the warm dark, not slate** = FAIL. Markets page + dialog not re-sampled.
   - Light mode (after restarting the apps): home light, «كل التطبيقات» light with a clear focus (Downloader highlighted), settings light with dark text and readable unfocused rows (focused row brown), «تطبيقات مقترحة» light, **games stay dark** (not light). Rescue stays dark (accepted). Shots in tester/rc7/light/. **Note: light mode only showed after force-stopping the home and saver; right after `saver.sh appearance light` the screens stayed dark. And switching back to dark left the home's side cards light until the home was restarted.**
3. Old issues: see OLD-ISSUES.md (T13 PASS; T7/T8 explained or inconclusive; the rest NOT TESTED). Backup: `saver.sh export` kept local; nothing needed restoring (`saver.sh show` identical to before except the build line).
4. «كامل» at 720p, settings search «الأذان», shots of dialogs / تلاوة / أذان / install screen: **NOT TESTED** (no time left; Arabic typing not tried).
5. Reboots x2: PASS — up 4 min, sa.urtv crashes 0, home on top, saver ScreenDream, muted, 18 disabled packages; **density 640 back after both** (the TV), reset after each.
Restored: idle 45000, density reset, appearance dark, couch layout, home card stocks, muted.
**FAIL list (4): games not slate and not light; «تطبيقات مقترحة» edge near-black; jank 22.18% (known); density 640 (known). Plus the not-tested list.**
