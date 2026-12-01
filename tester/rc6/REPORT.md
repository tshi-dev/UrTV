# rc6 round (1 Dec) — build 3.715 (home 715, saver 715, rescue 715 by hand, extras 628, doctor 1008)
1. **Auto round: 87 PASS, 0 FAIL, 2 SKIP; red: jank_home_pct 23.48%** (rc5 22.39%). Files in tester/rc6/auto/.
2. **Old issues:** tester/rc6/OLD-ISSUES.md (26 lines: 10 run — 8 PASS... see the table: PASS T5 T9 T10 T11 T12 T16 T17 T24; FAIL T4 T13 T14; the rest NOT TESTED with reasons).
3. **rc5 parts not done: still NOT done** — «كامل» at 720p with large text; settings search «الأذان» (needs Arabic typing, `input text` cannot type Arabic); light mode «كل التطبيقات» focus / «ابدأ بـ»; shots of dialogs, تلاوة, أذان, an install screen. I ran out of room for them.
4. **rc6 changes: NOT TESTED** — «للصغار» with a PIN (I must never touch the family PIN); the light-mode suggestion text did not appear.
5. **Games with phones: NOT TESTED** (no phone).
Seen again (rc5 FAILs, per the note): density 640 after a reboot; the rescue app is not updated by install.sh. Fixed since rc5: the doctor now shows in «تطبيقات مقترحة»; in the phones room ▼ now reaches «نلعب بالريموت».
Restored: idle 45000, density reset, home_panel back to stocks, odd-one mode back to «ريموت واحد» (the math-race / missing-word modes from rc5 left as they were), `saver.sh show` identical except the build line. Muted all the time.
**DONE rc6-full FAIL 3 (T4, T13, T14) + the not-tested list above.**
