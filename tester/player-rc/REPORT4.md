# player-rc2 (2 Dec): Player v0.11.0-rc2, versionCode 1192, installed OVER rc1 (1191) with `pm install -r`
APK sha256 `6a940349…5ee2fd0` = the published `.sha256` (checked; the first 3 downloads returned HTTP 500 and a wrong file, then 200 and matched). List used: public `iptv-org…/countries/sa.m3u` (56 channels), typed with the keyboard OPENED (OK on the field, `input text` in small chunks and the scheme key by key: `input keyboard text` typed nothing in a field that was only focused). Removed at the end with `pm clear`. Shots are UI-only (no video frames); map montages are in rc2/.
## D-pad map (RTL), PASS/FAIL with what happened
| area / line | result | what happened |
|---|---|---|
| HOME: on «الرئيسية», Down → first card | PASS | the rightmost card (Al Resalah) |
| HOME: Left/Right walk the row; nothing at the ends | PASS | Left ×3 walks 4 cards, a 4th Left and a Right at the first card change nothing |
| HOME: Up from a first-row card → «الرئيسية», never «خادم المنزل» | PASS | tested from card 1 and card 4 |
| HOME: only OK plays | PASS | arrows never started anything |
| TAB BAR: Right on «الرئيسية» and Up do nothing | PASS | |
| TAB BAR: Left walks the tabs, the page follows, ends on «خادم المنزل»; Down there does nothing; focusing it opens nothing | PASS | the last tab keeps showing the settings page; Down/Up/Right behave |
| CHANNELS: tab → Down = search → Down = ch 1 → Down walks | PASS | |
| CHANNELS: Right from a row → the selected group in the rail; Left from the rail → channel 1 of the group | PASS | |
| CHANNELS: Up from ch 1 → search → Up → «القنوات» tab | PASS | |
| GUIDE (NOW, next/previous channel, Left/Right time) | NOT TESTABLE | the public list has no program guide («لا يوجد دليل برامج»), so there is no NOW row; Down/Up on that empty page change nothing |
| SETTINGS: tab → Down = the selected section; Up/Down walk the sections | PASS | |
| SETTINGS: Left → the first row of that section; Right from a row → the selected section | PASS | |
| SETTINGS: Up at the top → «الإعدادات» tab | PASS | |
| SETTINGS: 20 random Down/Up presses: never Home, never a channel | PASS | after 20 presses (D U D D U U D U D D D U U D U D U D D U) still on the settings page, section «عام», top activity the Player, nothing playing |
| HOME SERVER: «إضافة خادم» focused; Up → «الرئيسية» pill; «البث المباشر» only on OK | NOT TESTED | I could not map this to a screen: the section «خادم المنزل» of the settings shows «وضع خادم المنزل فقط» + «إضافة خادم» but no «البث المباشر», and the tab «خادم المنزل» opens nothing |
| ADD LIST: «من الجوال» focused; Left → «رابط M3U» | PASS | |
| ADD LIST: Down: name → link → guide link → حفظ; nothing sideways; Up from name → «رابط M3U» | PASS | Left/Right on «حفظ» do nothing |
| PLAYER: error text hidden behind a side menu, back when it closes | **PARTIAL FAIL** | the big centre error text and spinner ARE hidden behind the Left options panel and the channel list and come back on close, **but the bottom-right info banner (channel name, «إعادة الاتصال n/8» and the cause line «ليش يقطّع؟ … HTTP 403») stays fully visible next to the options panel, and shows faintly through the channel list (player-options-… and player-channel-list-ghost-banner.png)** |
| PLAYER: OK on «قائمة القنوات» must not jump to another channel | PASS | the list opens on the CURRENT channel (9 Al Resalah); OK on it closes the list, channel unchanged |
## Extra
- **Light mode: PASS.** Home, cards (focus = dark fill), channels, settings and the appearance dialog are readable (rc2/light-*.png); switched back to dark.
- **720p: PASS.** At 1280x720 density 213 settings, home, channels, playback and the options panel fit, nothing cut (rc2/720p-*.png). Display restored.
- **Reboot resume: PASS.** After a reboot (4 min, 0 crashes, muted) the app resumed the last channel on launch.
- **15 min live play: PASS.** Channel 3.16: PSS 46.3 → 54.7 (10 min) → **55.0 MB (15 min)**, flat; Player on top at every sample, 0 crashes, TV muted, the picture changed at every sample (frame change 132-239). (rc2/soak.txt)
## My mistakes (so you can discount them)
1. My first light-mode attempt picked the amber accent by mistake; I put the accent back to «لون النص» and then set light and back to dark.
2. A blind navigation opened the parental-controls «اختر رمزًا من 4 أرقام» PIN dialog; **I entered no digit and cancelled with Back; the page still says «الرمز السري: غير مضبوط»**. Nothing was set.
## State left
`pm clear com.urtv.player` (the test list is gone; the Player is back to the empty first-run screen it had), version stays 1192. Idle 45000, size 1920x1080, density no override, muted.
**Result: 18 PASS, 1 partial FAIL (error banner next to the options panel), 2 NOT TESTABLE/NOT TESTED.**
