# player-side (1 Dec): debug app `com.urtv.player.debug` 0.1.0-debug (next to the owner's Player, which I did not touch)
List used: the public `iptv-org.github.io/iptv/countries/sa.m3u` added with «إضافة قائمة» → «رابط M3U» → «حفظ»: **56 channels loaded**, categories on the side (كل القنوات 56, عام, موسيقى 15, ...). No sources of the owner were used. UI shots only (video frames kept on the PC). Sound was NOT unmuted: the TV stayed muted all the time (see step 4).

| step | result | note |
|---|---|---|
| 2 banner on the stock home | **NOT SEEN** | `am start` of the stock home (launcherx) showed the Player video, not the home; the app icon/name «مشغّل تلفزيونك» is visible in our home's «كل التطبيقات» (earlier shot p8) |
| 3 five channels, 30 s each | PASS (4 of 5 + 1 dead stream) | ch1, 3, 4, 5 played with moving picture (frame changes between 10/15/29 s in side/channel-deltas.txt); **ch2 returned HTTP 404: the app shows «القناة نفسها لا تستجيب (HTTP 404). غالبًا من مصدر القناة» with «إعادة الاتصال 4/8», no crash, the banner still names the channel (e2-c.png)**. Channel up/down: the info banner names the new channel + number each time, no frozen old picture |
| 4 FM / radio | PARTIAL | the list has no separate «راديو» category and no built-in FM seed: I found no built-in FM stations. «Al Riyadh Radio (1080p)» (a radio stream) opened with `AudioTrack state:started` from the app (uid of the Player) and a radio visual; **not heard (TV kept muted, per the standing rule)**; stop (BACK) / start works |
| 5 playback pause/resume | PASS | MEDIA_PLAY_PAUSE pauses and resumes (live) |
| 6 keys on live TV | PASS with notes | number keys «1»«0» jump to channel 10, CHANNEL_UP/DOWN and DPAD_UP/DOWN change channel, OK opens a side panel (add to favourites «إضافة إلى المفضّلة», «إحصاءات التشغيل», «ليش يقطّع؟» with the cause: HTTP 403 / 404 or «البث سليم»), Back closes the panel then the playback. Note: with the panel open the previous channel's error text and banner still show faintly behind it (i6) |
| 7 theme + dialogs | PASS | soft slate dark; «المظهر» page: السمة (داكن الافتراضي، أسود تمامًا، أزرق منتصف الليل، رمل/بني دافئ، فاتح نهاري، تباين عالٍ), لون التمييز, شكل التركيز, الزوايا, الخلفية. **Light («فاتح (نهاري)»): everything light and readable (settings page, tab bar, the guide empty-state «لا يوجد دليل برامج»)**; switched back to «داكن (الافتراضي)» (w1). I accidentally picked the amber accent once and put it back to «لون النص» |
| 7 «حجم الخط» large text | NOT TESTED | |
| 9 720p | PASS | at 1280x720 / density 213 the tab bar, guide page and channels fit, nothing cut (w3); reset to 1920x1080, density no override |
| 10 reboot | PASS | after the reboot (4 min): no crash (`logcat -b crash` 0), after launching the app **it resumed the last channel (Al Arabiya English)** by itself (y1); density 640 came back (the TV, known) and was reset |
| 11 Wi-Fi drop | **NOT TESTED** | my ADB runs over this same Wi-Fi: turning it off would cut my control and nobody is at the TV to turn it on |
| 12 30 min live play | PASS | channel 5, 7 samples (side/soak.txt): PSS 92.7 → 121.7 (10) → 131.2 (15) → 125.4 (20) → 145.9 (25) → 133.4 MB (30): **rises about 40 MB in the first 10 min then wobbles 125-146 MB, no steady climb**; Player on top and no crash at every sample, TV muted, the picture kept changing (live news) at min 0/5/10/15/20/25/30 |
| 8 phone page via QR | PARTIAL | the «من الجوال» tab of the add-list page shows a QR + address + a 6-digit code («الصفحة تعمل على شبكتك فقط وتُغلق بعد الإرسال أو بعد 10 دقائق»); no phone to scan it, the shot is kept off the push (shows the LAN address) |

## Findings for the app
1. **Typing in the add-list form:** `input text` of Latin letters in the «الاسم» field came out as Arabic letters («sa-public» → «سش-حعلامهؤ»): the TV's on-screen keyboard/IME switched layout; the URL field took Latin fine. Pressing ENTER inside a field moved the focus to the next field (and pressed again it reached the on-screen keyboard's gear, which opened the TV's «T-IME Settings»: I left it with Back, nothing was changed).
2. «اسم القائمة» defaulted to the host name «iptv-org.github.io» (fine).
3. No «حفظ» feedback toast seen, but the list opened straight on the channels page.
## State left
Debug app still installed (with the public list, theme back to dark). Idle 45000, size 1920x1080, density no override, muted. Owner's Player untouched.
