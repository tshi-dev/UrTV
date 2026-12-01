# rc5 full round (1 Dec) — build 3.712 (home 712, saver 712, rescue 712, extras 628, doctor 1008)
Install: `install.sh all` with apk-next 3.712 (the rescue app by hand, install.sh does not do it). TV muted all the time. Shots in tester/rc5/ (the home shots that show the city are NOT pushed).

## 1. Auto round: 87 PASS, 0 FAIL, 2 SKIP; one red metric
Red: **jank_home_pct 22.39%** (limit 15; rc2 699 had 20.89%, so +1.5; a real walk was 7.88% on 699). SKIP: cold-start-home (the system restarted it), saver-start. crashes 0, ANRs 0, frozen 0, home p99 73 ms. Files: tester/rc5/auto/.

## 2. Theme
- **Slate #1E2126 (30,33,38) seen on:** «إنقاذ تلفزيونك» (rescue), the football pages (matches, league tables, club page, quick card). Focus there is a clear green fill + a green bar at the row edge; the matches page and table rows are readable.
- **NOT slate (still near-black / the old warm dark):** the settings page (14,17,18), «تطبيقات مقترحة» (16,18,18), the markets page and its dialog (about 14-17), and the games (28,26,23, warm dark; its own 3 palettes, one is slate-blue 18,22,28). So «everything is a soft dark slate» is only true for part of the screens.
- **Light mode (`saver.sh appearance light`):** the home and «تطبيقات مقترحة» go light and readable. **The rescue app and the games stay dark (they do not follow).** **Settings in light: grey background with white/light text on the unfocused rows = low contrast (hard to read)**, only the focused row is clear (theme-light-settings-low-contrast.png). I did not reach «كل التطبيقات» focus / «ابدأ بـ» in light. Switched back to dark afterwards.
- Dialogs/تلاوة/أذان/install screens/phone pages: not checked one by one.

## 3. Football: PASS
Roshn (18 rows) and the Spanish league (I hit La Liga, not the Premier League, the league list order differs; the Premier League was PASS on 3.700): full rows, الكل/على أرضه/خارج أرضه, the last five as **boxed letters ف ت خ** (green/grey/red), quick card with the last results as boxed letters, club page with buttons **«تابع كاشيوا ريسول» and «صفحة كونغ آن هانوي» (the opponent)**. Focus ring on the La Liga table is an orange frame around the whole table block (the page focus), row focus is the green fill. No live game today (no red dot / «مباشر» to see).

## 4. Games: partial
- The remote lobby page of a phones game says **«بالريموت: كم فريق يلعب؟»** (seen on «سباق الحساب», the page where OK on remote-play opens: shot games-remote-lobby-text.png). Emoji: I started the emoji game with the remote and it played (question + 4 choices); I did not open its lobby page.
- «نلعب بالريموت» only on remote games / 2+ phones / each phone its own word: **NOT tested** (no phone available).
- Note: while navigating, the «سباق الحساب» mode was switched to «ريموت واحد»; it is left that way.

## 5. Doctor in suggested apps: FAIL
«تطبيقات مقترحة» still lists SmartTube, TV Bro, VLC, Open Shelf only (the doctor and code 6932655 are not there), with doctor 1008 installed. No doctor report sent.

## 6. Design fixes
- Couch home: the pill does not touch «الصلاة القادمة»; the date has a space before the year ("١ ديسمبر ٢٠٢٦"): PASS (shot has the city, kept local).
- «كل التطبيقات» scrolled: the three side cards are gone, the first column is clear: PASS (all-apps-scrolled-side-cards-gone.png).
- «كامل» at 720p with large text; settings search «الأذان» with the adhan part off: **NOT done**.

## 7. Reboots x2: PASS (with the known density issue)
After each: up 4 min, sa.urtv crashes 0, home on top, saver = sa.urtv.screensaver/.ScreenDream, muted, 18 disabled packages (same count). **Density override 640 came back after both** (the TV, as found earlier); fixed with `wm density reset` after each.

## 8. OLD-ISSUES: NOT run (tester/OLD-ISSUES-TV.md not looked at).

## Settings changes by rc5 itself (saver.sh show before vs after)
`pagesdark: on → off`, `formstyle: dots → boxes-letters`, ramtier in use low → mid (new defaults, not my changes). Restored by me: appearance dark, layout couch, idle 45000, no density override, muted.

## FAIL list (5): doctor missing from suggested apps; light mode leaves rescue and games dark; light settings low contrast; several pages still near-black, not slate; home jank 22.39% (red).
Not done: 4 (phones), 6 (720p كامل, search), 8, dialogs/تلاوة/أذان shots.
