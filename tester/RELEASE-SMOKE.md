# Release smoke test (15 minutes, on a real TV)

Run before every push to master (docs/dev/RELEASE.md, step 4), on the build that will be published (`apk-next` of the release commit),
on a **TCL** (the TV that froze in 4.3.3) and, when there is time, a second make. Use the remote, not ADB, except where a line says so.

Write one line per check in the run's report: `S-nn PASS` or `S-nn FAIL <what you saw> (R-xxx)`. A FAIL names the register row
(docs/dev/REGRESSIONS.md) it brought back; any FAIL stops the release. Every row a person can see on the TV (On TV = Y) is under one check
here (`tests/regressions/regressions_index_test.py` keeps it so): when a check lists many rows, look at each thing it names, quickly.

Before you start: the TV on the release build, a city chosen, two favourites cards on, the adhan on, «النسخ التجريبية» off, a phone on
the same network. Note the build in the report's first line.

## Keys and speed (4 min)

- **S-01 Remote latency, minute tick and after Home.** Wait for the clock's minute to turn while pressing ◀▶ on the favourites: no stall
  over about half a second. Open an app, press Home, press ▶ at once and keep moving: the focus follows every press. Press Back on the
  home 5 times quickly: each answers at once. Repeat once after `optimize/tv.py` force-stops the screensaver app (the TCL case).
  Also: switch «اللغة» and back, then move at once (the home made again answers at once); open a reminder card and press OK.
  On a TV with the add-on: the same at the minute tick; open «مركز التحكم», press the adhan preview; open «المباريات».
  Rows: R-269, R-270, R-271, R-272, R-001, R-002, R-042, R-254, R-255.
- **S-02 Return to the home.** From YouTube, Home: the photo is there at once (no black, no blur), all favourites (not five), the tray's
  tiles inside it, the name under the focused tile, no other app comes to the front afterwards; «كل التطبيقات» lists the store and the
  maker's apps, no «تلفزيونك UrTV» tile, app names in one language.
  Rows: R-028, R-030, R-039, R-152, R-089, R-157, R-158, R-159, R-127, R-117, R-164.
- **S-03 Long-press menu, hidden apps, edit modes.** Long-press an app with a short name: every option's words whole. Hide an app,
  then settings ← «ترتيب كل التطبيقات» ← «التطبيقات المخفية» brings it back. In «تعديل المفضلة» press a colour key and a channel key:
  they act (the mode does not swallow them); Back ends the mode.
  In «ترتيب المفضلة» move an app and press a colour key (it acts); Menu inside an edit mode opens nothing over it; cancel the PIN on
  «التطبيقات المخفية», then long-press «انقل» on an app: it moves that app.
  Rows: R-005, R-008, R-010, R-256, R-257, R-258.
- **S-04 The remote's own buttons.** On the home and in an app: Netflix, YouTube, Prime (when the remote has them), the mic, a colour
  key, Settings (the TV's settings or ours, as the row says), the TV/Live key (the tuner, not the last HDMI), the input key.
  On a Google TV: Home from an app, quickly, five times: UrTV each time; after a restart the add-on works (Home, sleep). Apps
  installed outside the store are on the home.
  Rows: R-263, R-264, R-266, R-268, R-009, R-054, R-058, R-069, R-121, R-122, R-139, R-046, R-055.

## Settings and update (4 min)

- **S-05 «مركز التحكم».** Open it; it is one page over the home's photo, four large blocks and eight small, all seen at once (also at 720p when a TV has it); the sound tile names the real output; «الألعاب»
  opens the games (not settings, not an old preview) and Back returns to the home; «أطفئ الآن» says what it needs. After playing a
  game, Home, then «تلفزيونك» in it: the hub, not the game left on top.
  Rows: R-007, R-095, R-096, R-093, R-246, R-290.
- **S-06 Settings, single press.** Open the screensaver settings and press OK on 5 rows in a row, fast: each opens on the first press.
  The focused row is readable, the list does not slide sideways, dialogs are not see-through, no second line ends with «..», hints and
  footers inside the screen, the month names whole, the version with its build, focus stays on «UrTV النظيف» after it, «صوري» once,
  «إعداد تلفزيوني» findable, «قبل ما تحذف التطبيق» there, «بدء شاشة التوقف بعد» says a real time or «أبداً», «تطبيقات مقترحة» and
  the hub inside the screen.
  Rows: R-006, R-090, R-091, R-092, R-137, R-138, R-146, R-147, R-149, R-150, R-235, R-223, R-224, R-248, R-019, R-014, R-215, R-221.
- **S-07 «تحديث تلفزيوني», focus order and beta.** Down from the top visits every row in order, «تحديث صفحة شاشة التوقف» included
  (none skipped); the version line reads well; a stray OK under the auto-update row does not flip it. Turn «النسخ التجريبية» on:
  «تحقق من التحديث» says «لا يوجد أحدث» or offers the beta (never «ما يشتغل على هذا الجهاز»); turn it off: back on the normal channel.
  Rows: R-004, R-003, R-015, R-251, R-066, R-125, R-234, R-016.

## The home's cards and the screensaver (3 min)

- **S-08 Card toggles.** From the phone page turn one home card off and one on, «حفظ البطاقات» once: the home follows within seconds,
  an off card is not drawn; the prayer card and adhan times there; the greeting fits the hour; the city's clock right; the stocks card
  without a dark box or bright rim; clean mode on then off: the quick-buttons box as wide as before, the prayer card centred; the
  «خلّ تلفزيونك يفتح على UrTV» line never over a card; the quick buttons all in the look's fill; adhkar digits as set.
  On the football home, «بدون» turns its cards off too, and the usual header comes back. Start the screensaver after a few minutes idle: no
  old picture with an old time first (the dark ground until the page is up, then the real time).
  Rows: R-289, R-252, R-022, R-029, R-050, R-085, R-123, R-199, R-233, R-242, R-243, R-225, R-188, R-196, R-035, R-082, R-087, R-205.
- **S-09 Screensaver.** Start it (`optimize/saver.sh` preview or wait): no black/blank second, the photo visible (never solid black),
  photos of several packs mixed, the bottom strip steady across two slot turns, weather and prices current, Arabic joined, «حقوق الصور»
  names readable and «إغلاق» visible; the English page with no dark patch.
  Rows: R-011, R-013, R-204, R-206, R-207, R-209, R-210, R-211, R-097, R-098, R-099, R-119, R-049, R-112.
- **S-10 Looks.** «المظهر»: mocks drawn, pack tiles named, «رجوع» inside the screen. Rows: R-212, R-213.

## Pages (3 min)

- **S-11 Markets.** «الأسواق»: names (not codes) for 4164, 4002, 4349; Arabic digits accepted in «قائمة الأسهم»; tabs stay put on
  «أخفِ المبالغ»; labels whole; signs on the right side; gold and oil names on one line; the number pad's last row visible; a stock card
  fits with «رجوع» reachable; header follows the live market; currency picker keeps its place and marks the picks; rates there; saving
  a holding with 0 says why; language change followed; no screensaver over live mode.
  Rows: R-012, R-018, R-051, R-154, R-156, R-160, R-161, R-163, R-166, R-167, R-171, R-174, R-178, R-180, R-181, R-182, R-186, R-187,
  R-194, R-195, R-197, R-198, R-208.
- **S-12 Matches and leagues.** «المباريات»: source line clear of the title; each game once; postponed games not live; names whole;
  «المباريات القادمة» over tomorrow's games; the card opens with focus; one OK on the team button changes nothing by itself; no player
  installed: the sheet still offers something; «الدوريات كاملة» opens in seconds, Arabic country names, «حفظ» reachable.
  Rows: R-021, R-031, R-033, R-155, R-165, R-170, R-189, R-193, R-218, R-236, R-247, R-249, R-216, R-217, R-219, R-088.
- **S-13 Tilawah, radio and adhan.** Play a surah and a station (the Saudi and Cairo ones): they start; level close to the TV's; no
  notifications question each time; reciter index readable; rows on the 8 px scale. ADB: `optimize/music.sh adhan test` on a muted TV:
  heard, then the TV muted again at its old volume; the sleep pill right after a restart.
  Rows: R-036, R-047, R-113, R-115, R-068, R-140, R-191, R-203, R-190, R-045, R-151, R-129, R-175, R-176, R-104.

## Phone, tasks, setup, games (1 min each, quick)

- **S-14 Phone.** Pair the phone page (the screensaver coming during pairing keeps it on); one swipe moves one tile; type into YouTube;
  an empty send says so; the screensaver times in the right units; the title inside the safe area.
  Rows: R-070, R-077, R-083, R-084, R-128, R-130, R-131, R-132, R-214, R-067, R-020, R-148.
- **S-15 Tasks.** «المهام»: focus on the text field; add one by typing; «🎤 تكلّم» says what it can.
  Rows: R-059, R-060, R-135, R-177.
- **S-16 «إعداد تلفزيوني».** Open it (do not run «جهّز كل شي» on the owner's TV): the language follows the home, «ابدأ» takes the first
  OK, the language switch labels whole, the screen stays for the run, the factory page keeps the screen on; on a test TV a full run
  passes the USB question and ends with UrTV as the home, casting, the remote keys, USB viewer and inputs still working.
  Rows: R-259, R-260, R-262, R-265, R-267, R-017, R-040, R-052, R-061, R-073, R-133, R-134, R-145, R-162, R-173, R-244, R-169, R-043, R-172, R-041, R-038, R-283, R-285, R-287 (on a Google TV: update the home over the last build with `pm install -r`, then the FIRST Home press opens UrTV), R-304 (on a TV with only wireless debugging, «جهّز كل شي» pairs once, and when pairing is refused it says why).
- **S-17 English.** «اللغة» English for a minute: app captions, the grid heading, Tilawah footers, the favourites left to right, the
  long-press hint. Back to Arabic. Rows: R-142, R-143, R-144, R-185.
- **S-18 Games.** «الأسرع» with one phone: room code shown, digits as set, the podium right; «خمّن الكلمة» takes a common word and has
  ة ى ء; a round of «واحد مو معنا» ends on «إنهاء الجولة».
  Rows: R-226, R-227, R-228, R-229, R-230, R-231, R-232, R-237, R-238, R-239, R-241.
- **S-19 UrTV Player tile.** «تطبيقات مقترحة»: its real icon. Rows: R-245.

## When a Sony TV is at hand

- **S-20 Sony remote after the setup.** After «جهّز كل شي» with the clean-up: APPS, GUIDE, Netflix, YouTube, Input, the mic and the colour
  keys each do what they did before the setup. A dead one is a FAIL naming the button (docs/dev/REGRESSIONS.md «Watch»: the candidates).
  Rows: R-009.

## When a test TV is at hand (never the owner's TV)

- **S-21 Removing UrTV after «عطّل واجهة المصنع».** One Android 9 TV and one Android 11 or newer: without «إنقاذ تلفزيونك» the step refuses and
  changes nothing; with it, after the step Home still opens UrTV; uninstall UrTV from the TV's Settings: the TV opens «تلفزيونك بدون شاشة
  رئيسية» by itself (never a black screen, never a chooser); «افتح الإعدادات» and an app of the list open; turn the stock home on by hand:
  the next Home opens it, and the rescue screen does not come back. The full steps are in tester/STEP.md. Rows: R-282.
- **S-22 Beta 3 field reports.** On a TCL Smart TV (Android 14): the remote's YouTube button opens YouTube with UrTV as the home. After a
  restart no «السماح بتصحيح USB؟» shows over the home by itself. A Bahrain place of one's own keeps Bahrain's prayer method after a restart. On a
  Xiaomi box the app buttons and the volume work after the setup and the Wi-Fi keeps its saved networks; «المصادر» lists HDMI 1, HDMI 2 and
  the aerial where the TV has them; an app installed from outside the store that declares HOME (cinemana) is in «كل التطبيقات»; after a
  week the home is not heavier (the card's page is let go). «رجوع مرتين يفتح شاشة التوقف» is off on a fresh install and sits in the screensaver's settings; turned on, two Backs within a second on the home start the screensaver.
  Rows: R-306, R-307, R-308, R-309, R-310, R-311, R-312, R-313, R-315.

## The report

```
build <N> on <TV model>, <date>
S-01 PASS
S-02 FAIL the favourites showed five apps after Home (R-030)
...
```
- **S-23 Match page channels.** On a match of a league with a verified broadcaster, «شاهد المباراة» opens UrTV Player with the broadcaster's name (Arabic and English) in the channel search, not the club's. Rows: R-314
- **S-24 The bar 15 minutes before the adhan.** In the screensaver's settings press OK on «تنبيه قبل الأذان» until it says 15 minutes: 15 minutes before a prayer the bar shows on the home and on the screensaver and stays until the adhan; on 10 (the default) it starts at 10. Rows: R-316
- **S-26 A stalled radio station takes its alt.** Play the Saudi Quran radio; when it runs dry for about 12 seconds the line «يعيد الاتصال…» shows and it comes back (logcat: `stall: source 2 of`), not silent. Rows: R-318
- **S-25 An input in the favourites.** In «أسماء المصادر» choose an input, press «أضفه للمفضلة»: its tile (the input's name) is in the favourites row on the home; OK switches to that input (a kids lock on «المصادر» stops it); a long OK opens no app menu; «شيله من المفضلة» takes it off. Rows: R-317
- **S-27 «الآفاق» never black.** With the background on «الآفاق» the home shows a scene; if the TV cannot draw one, the home shows its photos instead of black, and `logcat | grep -i scene` says which scene failed. Rows: R-319
- **S-28 Matches card, today only.** In Settings, المباريات, turn on «بطاقة المباريات لليوم فقط»: the «المباريات» card beside the clock is titled «مباريات اليوم» and shows only today's games (a game earlier today keeps its result), «لا مباريات اليوم» when none; off, it is the week's games as before. Rows: R-320
- **S-29 The big clock with no card.** With `optimize/saver.sh home-card none` and «الساعة: زجاجية»: the big glass clock is in the middle and the date above it (`logcat | grep -i scene` says «scene 1 of N» for each scene). With a card on, the small clock stays, as the owner chose. Rows: R-321
- **S-30 The home at 720p.** With the home up, `wm size 1280x720`: the home lays itself out again in a second (apps row and card present); `wm size reset` brings it back. A round of keys in «كل التطبيقات» logs no «frozen-screen recovered» while the focus moves. Rows: R-322
- **S-31 A silent ready station restarts.** Play a station while another app holds the sound (or when the TV refuses it): after about 20 seconds the station starts again by itself and plays (logcat: «station ready but not playing for 20 s»), not «state 0» for minutes. Rows: R-323
- **S-32 The date under the greeting.** With `optimize/saver.sh home-card none` and «الساعة: زجاجية» the date sits under the greeting row, never over «مساء الخير» or the Wi-Fi icon. Rows: R-324
- **S-33 «كنبة»: the big clock stays.** With the couch preset and a card (`saver.sh home-card stocks`): the big glass clock is in the middle with the date over it and the strip under it, no small clock top right; `home-card none`: the clock is in the same place. At `wm size 1280x720` (density 213) the clock, the strip and the apps row all fit. Rows: R-326
- **S-34 Club logos stay.** With several whole leagues followed, the matches card and the league pages keep every club's logo while the page refreshes for a few minutes (none disappears and comes back). Rows: R-327
- **S-35 The Ja'fari calculation is back.** Settings, «طريقة الحساب»: «تلقائي»، «جعفري (شيعة)» and every other authority by name. Choosing «جعفري» changes the prayer times on the home, the screensaver and the adhan (Fajr about 16°, Isha 14°), and the line under the clock says «الحساب الجعفري»; `saver.sh prayermethod auto` brings the country's own back. «وقت العصر» under it: «المذهب الحنفي» makes the Asr later and moves nothing else, «جمهور العلماء» is as it was. Rows: R-328, R-1031
- **S-36 The adhan per prayer: sound and screen apart.** Settings, «الأذان لكل صلاة»: five prayers, each «صوت وشاشة»، «صوت فقط»، «شاشة فقط»، «لا شيء». Set Maghrib to «صوت فقط» (`optimize/music.sh adhan state maghrib sound`): before Maghrib no bar and no notice, the adhan still plays. Set it to «شاشة فقط»: the bar shows and no sound. The other prayers stay as they were. Rows: R-329
- **S-37 «أذاني من ملف».** تلاوة ← الأذان ← «المؤذن»: the last row is «أذاني من ملف». OK opens «صوتياتي» on «أضف من فلاشة أو التنزيلات» (the TV's «التنزيلات» and a stick if one is in). Pick an mp3: it says «صار أذانك ✓», the screen closes, and «المؤذن» now has «أذاني الخاص» chosen. The same from «مؤذن الفجر» makes the Fajr adhan. Rows: R-330
- **S-38 Add photos from a stick or Downloads.** Settings › شاشة التوقف › «أضف من فلاشة أو التنزيلات» (below «صوري»): the first time it asks to read photos; allow. A grid of the photos on the stick, in Downloads, Pictures and DCIM appears. OK on one: «أضيفت إلى صوري ✓»; back, and «صوري» counts one more. A photo straight from a camera is added too (no location data). Rows: R-331
- **S-39 The muezzin, the duas and my sounds have rows.** الإعدادات ← الصلاة والأذان: «المؤذن» (the muezzin's name under it) opens the voices, the last row «أذاني من ملف»؛ «الأدعية والتذكيرات» opens the duas; «صوتياتي» opens the list of files. Send a sound from the phone page («صوتياتي» ← «دعاء»): the duas row says «جديد من الجوال: ١» until its time is set. Searching «دعاء» finds the duas row, «اذاني» the muezzin. Rows: R-332
- **S-40 Cancel on the USB debugging question, and a big photo from a stick.** «جهّز كل شي» (the factory page): when «Allow USB debugging?» comes press «إلغاء»: the screen says «ضغطت «إلغاء»…» and offers to try again (also with «إضافات تلفزيونك» installed). Then الإعدادات ← صوري والخلفيات ← «أضف من فلاشة أو التنزيلات»: a photo straight from a phone camera (12 MP or more) is added («أضيفت إلى صوري ✓»), and «صوري» counts one more. Rows: R-334, R-336
- **S-41 The home's tray jank (a re-check of «Known bugs», tester step 71, 73, 76).** `tester/auto/round.sh` on the owner's PC, the `health` part: `raw/gfxinfo.txt` of the home is kept; the report's jank number must be under 15 % (the limit in `tester/auto/thresholds.tsv`). If it is over, send `raw/gfxinfo.txt` and `raw/start-home.txt` (the cause is found from the framestats; «الوضع الخفيف» already lowers it). The round counts only the walk after a warm-up.
- **S-42 The control centre (a re-check, step 46).** «مركز التحكم»: no name is cut, nothing has to be slid. «المزيد» opens the rest; Back from it, from a long press's menu or from moving a block goes back to the page, and the next Back to the home. «الإعدادات» is the fourth large block (R-346 and the settings entry).
- **S-43 Setup «Done» and the mute after a restart (a re-check, step 39).** «جهّز كل شي» to its end: «تم» closes the page; after a TV restart the music stream is not unmuted about 20 seconds later (`logcat -s UrTVMute` says who; empty is fine when nothing changed). The Home step says it worked when Home works (R-358: the add-on is waited for 30 s).
- **S-44 The old visual notes (re-checks, steps 27, 28, 34, 35, 37, 38).** One look each, on 1080p and with English: the matches page's source line does not touch its big title (R-021); the home's stocks card has the same inner padding as the matches card; the converter shows «0» for zero and the amount line has separators; the markets header does not say «أسعار متأخرة» for five-minute-old data; English: «Started 4:25…» is not cut and a three-button stock card is even; «رملي»: the reciter letters are readable and the reminder card is not over the clock; the screensaver's matches card does not show last evening's game after midnight. A FAIL names the line.
- **S-45 The league chooser's tick boxes (R-350).** «الدوريات كاملة» with «كل البطولات الكبرى» on: the ticked ones show a ✓ in a filled box, the others an empty box; pressing a tournament while the switch is off turns it on with that one ticked.
- **S-46 A sound cut off comes back on request (R-357).** Play a station, then `adb shell am kill sa.urtv.home` (or update System WebView): the sound stops; the home's top bar says «وقفت الإذاعة» with «كمّل الإذاعة» and «لاحقاً». OK starts the station again; «لاحقاً» drops the offer; nothing starts by itself.
- **S-47 The Gregorian date alone (R-355).** Settings › اللغة والموقع › «التاريخ الهجري»: «ما يظهر» removes the Hijri line on the home, its cards and the screensaver; «يظهر» brings it back; with «التاريخ بالأرقام» on it is the Gregorian numbers alone.
- **S-48 «كمّل المشاهدة» on a TV that shares nothing (R-354).** Where the row stays empty (a Xiaomi TV): the row says «ما يشارك» (and does nothing on OK), and `adb logcat -s UrTVRows` prints `watchnext epg=… provider_rows=N shown=M`. Send that line with a report.
- **S-49 The rescue keeps a copy (R-359).** After «جهّز كل شي» and one start of the home, uninstall UrTV (not the rescue app) and open «إنقاذ تلفزيونك»: it turns back on what the setup turned off and says it used the saved copy.
- **S-50 The remote on an Android 8 box (R-362, report row 765).** On a TV of Android 8 (a TCL or another OTT box) after the install, press the D-pad 30 times in the home: the focus moves on every press and never stops. Then turn on «إضافات تلفزيونك» in the TV's accessibility settings and press 30 times again. PASS = the focus moves both times. FAIL = the remote moves briefly and then nothing: write the TV's name and the firmware, and whether the add-on was on.
- **S-58 The accounts page after the setup (R-450).** After «جهّز كل شي» on a Google TV: Settings › Accounts & sign-in opens the Google account with no sync or sign-in error, and the remote's Assistant button answers. `adb shell pm list packages -d` names none of com.google.android.partnersetup, com.google.android.syncadapters.calendar, com.google.android.syncadapters.contacts, com.tcl.usercenter.
- **S-59 The focus stays on its app when the row is built again (R-451).** Move to the third favourite (or an app in the grid) and leave the home in front; from a computer, update any app (`adb install -r` of a small APK). The focus stays on the same app and OK opens it.
- **S-60 The screensaver starts with the home stopped (R-452).** `adb shell am force-stop sa.urtv.home`, then `optimize/start-saver.sh`, and press keys during its first 3 s: no «لا يستجيب» dialog, the page shows within about 2 s, and `adb logcat -d -s ActivityManager | grep -c ANR` stays 0.
- **S-61 The screensaver's settings survive its reinstall (R-453).** Change the city and the clock size, go back to the home and wait a minute; `adb uninstall sa.urtv.screensaver`, install its APK again, open the home: within a minute `optimize/saver.sh show` gives the same city and clock size (`adb logcat -d -s UrTVSaver` says «settings restored from the home's copy»).
- **S-62 The doctor offer after an update (R-382).** On a TV that has UrTV 4.3.6 or older, update to this build, with urtv-data's release/doctor.json (its main keeps it as release/doctor.json) on (`{"v":1,"on":true,"code":"…"}`) and the doctor not installed: the top bar says «ساعدنا نحسّن UrTV، ثبّت فحص تلفزيونك، مجاني» with «ثبّته» and «لاحقاً»; «ثبّته» shows Downloader's code on the bar; «لاحقاً» hides it for this build. With the flag off, the doctor installed, or on a fresh install: no bar. «تطبيقات مقترحة» lists «فحص تلفزيونك» only while the flag is on. PASS = all of that. FAIL = a bar on a fresh install or with the flag off.
- **S-51 The Home role at boot (R-401).** On a TV whose Home is UrTV, `optimize/venv/bin/python -I optimize/tv.py --reboot`, then `adb logcat -d -s UrTVSetup | grep 'home role at boot'`: one line names the holder (ours, setup wizard, settings, a known stock home's package or «another app») and never another app's name. Where the TV took Home back after the boot: the role is given back once; a second time, the home shows «التلفزيون رجّع زر الرئيسية لشاشته الأصلية…» once, and not at the next start.
- **S-52 The voice key after a favourites change (R-404).** On the home, open «تعديل المفضلة», move one app, leave it, then press the remote's voice (mic) or search key: the TV's voice search opens. Do the same over YouTube with «إضافات تلفزيونك» on. PASS = it opens both times.
- **S-53 Home on a Xiaomi Google TV (R-405).** On a MiTV-MZTU0 (or AFMU0/1, AXTU0) after «جهّز كل شي», press Home 5 times over YouTube and 5 times on the home: UrTV every time, Google TV's home never shows; `adb logcat -s UrTVWatch` says «home key caught ours opened». Then a remote app button (YouTube) and the volume: they work as before.
- **S-54 The app buttons over another app (R-406).** On a TCL (Android 12 or newer) with UrTV as the home and «إضافات تلفزيونك» on: open YouTube, press the remote's Netflix button: Netflix opens; press Prime Video: Prime Video opens (where installed). An app that is not installed: nothing changes, and `adb logcat -s UrTVType` says «key app=noyoutube».
- **S-55 The Settings key on a weak TV (R-407).** On a TV of 2 GB or less whose stock home the setup turned off, with «إضافات تلفزيونك» on: open YouTube, press the remote's Settings key: Android's settings open (the PIN first when «قفل إعدادات التلفزيون» is on). Then move around YouTube for a minute: no key is slower than before.
- **S-56 A TV whose setup wizard keeps Home (R-409).** On a TCL or Xiaomi where the setup said «وسيط إعداد التلفزيون ماسك زر الرئيسية»: press the remote's Home over YouTube and on the TV's settings, 5 times each: UrTV every time. The report has a «Setup wizard:» line. The «تلفزيونك» tile opens UrTV too.
- **S-57 Boot to UrTV (R-410).** On a Changhong or Skyworth with UrTV as the home: `optimize/dock.sh boot-home status` says on (this TV's default); pull the power, plug it back: within about 10 s of the TV's own screen, UrTV is in front (`adb logcat -s UrTVBoot`). On another brand it says off and nothing changes at boot.

- **S-63 YouTube comes back after the adhan (R-549).** Play a YouTube video (or a live Quran channel there) with sound on the TV, then `optimize/music.sh adhan now`. The video pauses by itself when the adhan starts and plays again on its own within 3 s of the adhan ending (the same for Shahid and other players); `adb shell dumpsys audio | grep -i "focus"` shows no focus held by sa.urtv.home after it. Then play a surah from «تلاوة وأذان», run `music.sh adhan now`: the surah comes back after the adhan as before (R-543 of 4.3.3). YouTube must NOT stay stopped for good.
- **S-64 Apps moved to «كل التطبيقات» are named once (R-552).** Choose the look «كنبة» (or «كنبة» in «ابدأ بـ»): back on the home, a note says «باقي تطبيقاتك في «كل التطبيقات» آخر الصف» once; «كل التطبيقات» at the row's end lists every app. Go back to «تلفزيونك» and to «كنبة» again: no second note.
- **S-65 The Doctor's after-restart check on a TCL (R-568).** With «فحص تلفزيونك» installed, restart the TV (`optimize/venv/bin/python -I optimize/tv.py --reboot`); about 25 s after boot `adb logcat -d -s UrTVDoctorPoke` shows «after boot: the Doctor asked» (or «the Doctor's receiver asked»), and the Doctor's after-restart check runs without the person opening it. Without the Doctor installed the log has no such line.
- **S-66 The settings say when our screensaver cannot start by itself (R-937).** Choose another screensaver in the TV's own settings, then open «شاشة التوقف» in ours: «بدء شاشة التوقف بعد» says «التلفزيون يشغّل شاشة توقف ثانية», and choosing a time says how to get ours. Turn the TV's screensaver off: the row says «أبداً». Put ours back: the minutes again.
- **S-67 Champions and titles are the real ones (R-957).** Open المباريات والأسواق ← a match of Al-Hilal ← the club's page: its titles name the King's Cup of 2025-26 and the count is the federation's (league 21). The Saudi league's page: the champion of each past season is named, none says «لم يُحدد بعد» for a season that ended.
- **S-68 A team followed a moment ago is there (R-963).** Follow a team from its page, go straight back to the home and open the matches page at once: its games are in the list the first time.
- **S-69 The setup beside another app that listens to the remote (R-1021).** On an Android 11 or newer TV paired by code (no USB debugging), with a key mapper or «Launcher Manager» turned on in the TV's accessibility settings, run «إعداد تلفزيوني» to its end: «إضافات تلفزيونك شغّالة», the other app is still on in the same list, and Home opens UrTV from YouTube.
- **S-70 A dead remote needs no press (R-1022).** With UrTV as the home, touch no key at all: pull the TV's plug and start it again. From the second start on, twenty seconds after our home is there, a line on it says how often more; after that many the TV's own home opens by itself (on some TVs after a page with the seconds). Then press any key on UrTV: the line is gone. In «إعداد تلفزيوني» there is no «ريموتي ما يشتغل» until a mouse moves.
- **S-72 An update leaves UrTV the main screen where the TV's own home was off (R-1036).** On a TV set up long ago from a computer (4.3.8 is the home, the TV's own home is turned off, no «إضافات تلفزيونك»): install the new home over it, open UrTV, wait a minute, restart the TV twice. UrTV is in front after both, and Home opens it. With «إضافات تلفزيونك» on, the TV's own home may be on again; UrTV is in front all the same.
- **S-73 A slow TV: the setup reaches its end, and UrTV is there after a start (R-1037, R-1038).** On a TV with 1 GB and Android TV's own home (Android 8 or 9), run «إعداد تلفزيوني» to its end: no «انقطع الاتصال بالتلفزيون», also when the step that speeds up our apps takes minutes. Then restart the TV twice and touch nothing: UrTV comes to the front by itself both times.
- **S-74 What you type can be seen (R-1044).** إعدادات تلفزيونك, the greeting's name (اسمك في التحية): type a word. The letters are dark on the white block while you type, and light on the dark box after DOWN. The same in the stocks list, and once in the light look (light letters on the black block).
- **S-75 A game's setup page stands still (R-1052, R-1053).** «خمس خانات»: go between «ريموت واحد» and «جوالات» with ◀ ▶ and OK a few times: no row changes its size or its place; with «جوالات», «العدد» says «على عدد الجوالات» and beside «ابدأ» stands «كل واحد يكتب اسمه في جواله». Between «فرق» and «أفراد» only the numbers change (teams: 2, 3, 4). The same in «الأسرع», where all nine rows are on the page.
- **S-76 From one game to the next (R-1054).** «الألعاب»: press ◀ slowly, then quickly, then hold it, then turn back in the middle: the ring is on the next game at once, the row glides, the big scene crosses over, nothing blinks and nothing goes on after you stop. With the light mode on, the next game is simply there. OK right after ◀ opens the game that has the ring.
- **S-77 The stocks page changes its tab at the press (R-1060).** Open the stocks page, wait two seconds, go from أسهمي to محفظتي to العملات and back, slowly and then as fast as you can: the page is there with the press, one page at a time, and DOWN goes into the page whose word is lit. Take a stock off أسهمي with a long press, go to العملات and back: the change is there. On a 1 GB TV the first visit of محفظتي may take a moment, its word lights at once.
- **S-78 An app whose picture is small in its box (R-1061).** With an app of that kind installed (SmartTube has a drawing of its own now: S-84), on the home's tiles, icons and glass (شكل التطبيقات), and in كل التطبيقات: its picture is large and whole, as clear as the apps beside it; the other apps look as before.
- **S-79 Another card, from the card itself (R-1062).** In the classic look with one, two and three cards, in كنبة, tvOS and the football look: UP from the apps reaches a card, the ring is on it, the arrows reach every card, DOWN is the apps again and UP from the cards the buttons. Hold OK on a card: بطاقاتك opens and says which place is being changed (كنبة: the card is in the hand first; press OK without moving it). Choose a card, Back: the new card is there and has the focus. In kids mode nothing opens, and with the menu locked the PIN is asked once.
- **S-80 The football home (R-1090 to R-1096).** Choose the look الملعب: your team's game is large, beside it what is live and the table with your team's row lit, the apps under them; the greeting, the weather and the next prayer at one end of the top line, the buttons and the clock at the other. UP from the apps is the game, the arrows reach the live card and the table, UP again the buttons; the focus is a solid light block and nothing jumps. OK on each opens the matches page there, Back returns to the same card. During a match the score and the minute move by themselves. Follow no team: the day's biggest game and «اختر فريقك» in it. Cards on «بدون»: none, and the usual clock is back. The cards are glass (R-1110): the photo of the home seen soft and dark through them, nothing green, every word easy to read over a dark and over a bright photo; when the photo changes the glass turns with it, with no empty moment; hide a card and its glass goes with it. On a 1 GB TV: plain dark blocks.
- **S-81 «أشكال جاهزة» is a page (R-1080).** الشكل, أشكال جاهزة: it opens at once on the look that is on, marked «الحالي». Walk down and up the seven, quickly too: the block and its line answer at every press, the title and the picture's place never move, the picture and the photo behind cross over softly (on a 1 GB TV they just change). OK on «الملعب», then come back and OK on «تلفزيونك»: the home is as it was, cards and all. Back changes nothing.
- **S-82 What can be changed on the football home (R-1098, R-1099).** On «الملعب» hold اختيار on the big game: another team, and the next prayer out of the top line and back. On the live card: hide it, the table takes its room; on the table: another of your leagues, then hide it too, the game is wide. Hold on the game: both come back from the same menu. The settings' «بطاقاتك» opens that menu. Choose another look and come back: as you left it. With the menu's lock on, the PIN is asked first; in kids mode the hold does nothing.
- **S-83 Nothing of theirs is lost in a ready look (R-1083 to R-1085, R-1115).** Before: one own photo on the home, a card of your choice on the screensaver, five favourites in your order, two cards, a name in the greeting. Choose the seven looks one after another. In each: the same apps in the same order with none added, your photo behind the home in كنبة too, the greeting's name where the look has a greeting, the screensaver with your card. On كنبة choose another card for the screensaver, then tvOS: it is still that card. تلفزيونك at the end: the home as it was before, cards and all. Then with كنبة on save a backup, change the cards and the look, restore it: كنبة is back, and تلفزيونك gives the home from under it (R-1115). Hold OK on an app, الاسم والأيقونة: write a name with the remote (dark letters on white), choose a picture, save. In each of the seven looks and in كل التطبيقات: that name and that picture, whole, not stretched. Open the page again and press تكبير: still their picture, never the app's own icon (R-1121). Then الاسم الأصلي and الأيقونة الأصلية: as the app came (R-1086 to R-1089).
- **S-84 SmartTube beside YouTube (R-1063).** With SmartTube or its beta among the favourites: in شكل التطبيقات بطاقات, أيقونات and زجاجي, in كنبة and in كل التطبيقات it is a red screen on a small foot, on the tile with the word SmartTube beside it, on the same near white and as large as YouTube's; nowhere the word beta, not in the name either. Give it a picture or a colour of your own (الاسم والأيقونة): yours is shown; الأيقونة الأصلية brings the drawing back.
- **S-85 The control centre is one page (R-1070).** Open it in Arabic and in English, once in the light look and once on a 1 GB TV: every block is whole, the arrows reach each, the values are right (the network's name, the sound's output, the sleep timer after setting it), the focus comes back to the button it was opened from. Hold OK on a block: move it with the arrows and OK, hide another, close and open: they are as you left them; «المزيد» has the hidden one, dim, and brings it back. R-1072: the matches' block shows the followed team's next game (crests, time) or the live score, the same as the home's card; the round buttons are gold only for what is on (pull the network, connect Bluetooth headphones, set the sleep timer: each follows within a minute or at the next opening), and the button with the focus is white, never gold; R-1078: the blocks are glass with the photo soft behind them, no line round them, the clubs' crests stand free with no white disc and are seen on a dark and on a bright photo, and are sharp a few seconds after the first opening and at once at the next (R-1120; in the light mode they stay the small ones); when the live game ends and the home's page has let it go, «مباشر الآن» goes within a minute; move a large block to a round place and a round one to a large: both are whole. On a TV that had hidden something in the old panel, it is still hidden.
- **S-86 «الألعاب» beside the apps (R-1071).** After the update the games' tile is second in the apps row in every look (tiles, icons, glass, كنبة, tvOS) and in كل التطبيقات, a joystick with a red ball on near white, on a wide tile the first letter of «الألعاب» (in English beside «Games»), and no character of the games (R-1079), and the other apps are in their old order; in Arabic the row starts at its first app. OK opens the games, Back the home. Hold OK on it: move it, then hide it, restart the TV: it stays hidden, and «التطبيقات المخفية» brings it back. Turn the games off in «أجزاء UrTV», or kids mode on: the tile is gone. Lock only «مركز التحكم»: the tile asks for the PIN (R-1073). With four apps and the tile in the row, take the tile out: four stay (R-1075). Restore a backup made on 4.3.8: the tile is second in its row (R-1077).
- **S-90 The stocks page is one room, and stays light (R-1100, R-1101, R-1102, R-1104, R-1105, R-1106).** Open the stocks page: the list has the remote, the big chart shows the first stock. Go down the list and through the blocks at the bottom, slowly and then as fast as you can: name, price and chart change with every press, nothing beside them moves. The line on top glides evenly; open a card with OK: it stops, and goes on when the card closes. Long press a stock: move it two places, press OK, leave the page and come back: it is where you put it. Open and close the page ten times: the tenth opens as fast as the second, and `dumpsys meminfo sa.urtv.home` after them is within 10 MB of the second. During trading hours leave it 25 minutes without a key: the screensaver comes by itself; on the page before that the last point of the chart breathes slowly. On a 1 GB TV the line on top stands still. In «محفظتي» and in «العملات» press up from every button: it ends on that page's own word, and a side arrow at the end of a row stays; the last currency of the list can be seen. With «اقفل محفظتي» on and a PIN: from «أسهمي» two arrows reach «العملات» with no question; on «محفظتي» OK and down ask for it. Long press a stock and hide «الشريط المتحرك», then «الشركات الكبيرة»: the list and the chart take the room at once, the remote stays on the same stock, down from the last row stays there; close the page and open it: it is as you left it; the settings' «صفحة الأسواق» shows the same two, and turning them back there brings both back.
