# Test plan — شاشة تلفزيونك

For a tester (human or agent) with a Linux/macOS machine, `adb`, and an Android TV on the same network.
Every step has an exact action and the expected result. Record **PASS / FAIL + note + screenshot** for each ID.

Screenshots: `adb exec-out screencap -p > ID.png`
Logs on failure: `adb logcat -d -t 300 | grep -iE "urtv|chromium|AndroidRuntime" > ID.log`

---

## 0. Setup

| ID | Action | Expected |
|---|---|---|
| S1 | On the TV: Settings → Device preferences → About → press Build 7× → Developer options → enable **USB/Network debugging**. Note the TV's IP. | Debugging on |
| S2 | `adb connect <TV_IP>:5555` then `adb devices` | Device listed as `device` |
| S3 | `curl -L -o urtv-screensaver.apk https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-screensaver.apk` | ~2–5 MB file. To test the `next` branch, use the tag `apk-next` in the URL instead of `apk-latest` (with the scripts: `APK_TAG=apk-next optimize/install.sh saver`) |
| S4 | `adb uninstall sa.yourtv.screensaver` and `adb uninstall com.abdullah.tvsaver` (ignore "not installed") | The pre-rename app is gone (it would show twice) |
| S5 | `adb install urtv-screensaver.apk` | `Success` |
| S6 | `adb shell dumpsys package sa.urtv.screensaver \| grep versionName` | `versionName=3.<number>` |

## 1. Settings screen

Open: `adb shell am start -n sa.urtv.screensaver/.SettingsActivity`
Navigate with the remote, or `adb shell input keyevent DPAD_DOWN|DPAD_UP|DPAD_CENTER|BACK`.

| ID | Action | Expected |
|---|---|---|
| A1 | Open the app from the TV launcher | Banner «شاشة تلفزيونك»; the settings open on «الأذان» wide on top (focused, «مفعّل» or «متوقف» under it, three green triangles when on), then the other buttons two to a row, the first of each pair on the right; each shows its current value under its name |
| A1b | ◀▶▲▼ on the buttons, OK on «تحديث تلفزيوني», Back; OK on «البطاقات», OK on «شاشة التوقف», Back, Back; OK on «الأذان» | ▼ from «الأذان» goes to the right one under it, ▲ from the first pair back to it; ▶ goes to the right one of a pair, ◀ to the left one; nothing wraps. «تحديث تلفزيوني» opens its rows (first focused); Back returns with the focus on it. «البطاقات» opens two buttons; Back from «شاشة التوقف» lands on it, Back again on «البطاقات». «الأذان» opens the home's adhan page on its switch: OK flips it (behind the family lock if set), and back in the settings the button says so |
| A2 | Open every tile and move through every row with D-pad | Every row focusable and highlighted; nothing unreachable; each row is in exactly one tile (the list in FEATURES.md) |
| A2b | In «الصلاة والأذان», change «طريقة الحساب» | The focus stays on that row after the change, as before |
| A3 | المدينة → open | First item «بحث عن مدينة أو قرية», then 13 regions with counts |
| A4 | Region «منطقة الرياض» → pick «الخرج» | Dialog closes, row shows «المدينة: الخرج» |
| A5 | المدينة → search → type `ابها` or `Abha` | Results list from the internet; pick one → row updates |
| A6 | المدينة → search → type `zzzzqq` | Toast «ما فيه نتائج» |
| A7 | الفرق المتابعة → «تصفح الدوريات» → each league one by one, and «المنتخبات» | Each opens at once, even offline, with every club of the last two seasons in Arabic (MLS: 30). **Record any league that is short or shows «ما فيه نتائج»** |
| A8 | الفرق المتابعة → «تصفح الدوريات» → دوري روشن → pick «النصر» | Toast «تمت متابعة النصر» right away (no network needed), row shows «النصر» |
| A9 | الفرق المتابعة → «بحث عن أي فريق أو منتخب» → `Real Madrid`, then `الاهلي`, `العربي`, `atletico` | Results at once: «ريال مدريد»; the Saudi «الأهلي» first, then «الأهلي المصري»; the Saudi «العربي» before «العربي القطري»; «أتلتيكو مدريد». Pick one → row shows its Arabic name |
| A10 | الفرق المتابعة → دوري يلو | Every club of the league, «الزلفي» among them |
| A10b | «المباريات والأسواق» › «الدوريات كاملة»: ▼ through the whole list, tick two leagues, ▼ on the last league, then OK on «حفظ» | The list is shorter than the screen and scrolls; «حفظ» and «إلغاء» are visible under it the whole time; ▼ on the last league puts the focus on «حفظ», ▲ from a button goes back to the list; after «حفظ» the row lists the two leagues |
| A10c | «الدوريات كاملة» again: untick one, then press Back (not «حفظ»); open it again, tick one, then «إلغاء» | Back saves like «حفظ» (the row now has one league); «إلغاء» leaves without saving (still one). The same in «الفرق المتابعة», «التصنيفات», «اللغات», «رياضات أخرى», «الأسواق» and «مسلسلات مختارة»: buttons on screen, ▼ from the last row to «حفظ», Back saves |
| A11 | التصنيفات → tick دراما + كوميديا → حفظ | Row lists both |
| A12 | اللغات → tick الإنجليزية → حفظ | Row shows it |
| A13 | مسلسلات مختارة → «إضافة مسلسل» → `The Last of Us` → pick | Toast «تمت إضافة …», row lists the show (English title) |
| A14 | مسلسلات مختارة → untick it → حفظ | Removed |
| A15 | أقل تقييم → 8 | Row shows 8 |
| A16 | التحديث التلقائي → press | Toggles يعمل/متوقف; set back to يعمل |
| A17 | تحديث صفحة شاشة التوقف | Toast «تم التحديث» or «الصفحة محدثة» (not «ما فيه اتصال») |
| A17b | The lines under «تحديث صفحة شاشة التوقف» (focus that row: the list scrolls to them) | Plain text, in no button: «الإصدار الحالي: ٣٫N», «الإصدار المتاح: …» (the number, «لا يوجد أحدث» or «لم يُفحص بعد»), «طريقة التحديث: …حدّث تلفزيوني…»; the row itself says only «ينزّل أحدث صفحة للشاشة فقط · لتحديث التطبيقين: «تحديث تلفزيوني» في نفس القسم» |
| A18 | بدء شاشة التوقف بعد (TV without «Modify system settings» for the app, the usual case) | The row shows the TV's current delay (e.g. «١٠ دقائق»); pressing it shows the toast «غيّرها بأمر من مساعدك، إعدادات التلفاز ما فيها مؤقت لها» and opens nothing else (never the maker's settings: they have no such timer); the delay is unchanged. A TV that wrote 2147483647: the row says «أبداً (التلفزيون أوقف شاشة التوقف)» |
| A18b | بدء شاشة التوقف بعد, after `adb shell appops set sa.urtv.screensaver WRITE_SETTINGS allow` | Pressing it lists دقيقة واحدة, دقيقتان, ٥ دقائق, ١٠ دقائق, ١٥ دقيقة, ٣٠ دقيقة with the current one selected; pick ٥ دقائق → the row says «٥ دقائق» and `adb shell settings get system screen_off_timeout` prints `300000`; set it back afterwards |
| A18c | الأرقام → عربية 123, then preview; then back to هندية ١٢٣ | With 123 the clock, both dates, prayer times, countdowns, weather, scores and the home screen card show 0-9; with ١٢٣ they show ٠-٩ as before; the row shows the choice |
| A18d | شكل البطاقة → each of الحالية, داكنة, زجاجية, داكنة بإطار, زجاجية بإطار, then preview and wait over a minute | الحالية is the card as before. The others change the card's tint and corners; داكنة has a thin gold line on the side facing the clock; the «بإطار» ones have an inner gold frame with a diamond top and bottom and the header centred. For the first minute (the photo is still drifting) the card is a plain tint; after it the photo behind the card is blurred, lined up with the photo around it, and nothing on screen moves or flickers. The home screen card keeps its own look |
| A18c | تبديل الصورة كل | Row shows «٣٠ دقيقة» on a fresh install; the list has ٥ دقائق, ١٠ دقائق, ١٥ دقيقة, ٣٠ دقيقة, ٦٠ دقيقة; pick ٥ دقائق → the row shows it, and in the preview the photo changes at the next five-minute mark (hh:00, :05, …) |
| A19 | Force-close and reopen: `adb shell am force-stop sa.urtv.screensaver` then A1 | All choices from A4–A15 kept |

## 2. Preview / screen content

Open: «معاينة الشاشة» row, or `adb shell am start -n sa.urtv.screensaver/.MainActivity`. Wait 60 s for data.

| ID | Check | Expected |
|---|---|---|
| B1 | Overall | Full screen, photo background, no white flash, no scrollbars, no cursor, all text Arabic except show titles and «S&P 500» |
| B2 | Clock | 12-hour Arabic digits, no two digits touching (e.g. ٤٨), gold colon, small gold ص/م at the **upper left**; centred between the card and the right edge; matches the real Riyadh time |
| B3 | Under clock | «بتوقيت <chosen city>» |
| B4 | Top right | Hijri date (with هـ) over Gregorian date (Gregorian month name, e.g. أكتوبر) |
| B5 | Top left (no boxes) | Temperature ° + condition word, with «غبار» in gold beside it (never instead of it); city · high/low; a small «Open-Meteo · قبل ١٥ د» line under the city; city · high/low; gold line from the left edge; تاسي / S&P 500 / بيتكوين each with ▲ green or ▼ red (or no arrow — never a dash) |
| B5b | Settings → المباريات والأسواق → الأسواق على شاشة التوقف → أسواق الشريط → pick 4 (e.g. تاسي, الذهب, الفضة, نفط برنت) and «السعر أو الاتجاه» → السعر والنسبة, then preview | The four in the order of the list, each with its price (index and bitcoin with no decimals; gold and silver per gram with 2 decimals in ريال; Brent per barrel in dollars), ▲ green / ▼ red and the day's % change; under them «آخر تحديث ٩:١٥ م». Picking a fifth is refused with a message. Offline the last values stay; a market the TV cannot read shows no number and no arrow |
| B6 | Markets accuracy | Compare arrows with today's TASI, S&P 500 and BTC 24h direction on any finance site |
| B7 | هذا الأسبوع (set «بجانب الساعة» to المسلسلات first: the default card is the verse card) | Up to 5 shows matching A11–A15 filters, with season/episode, rating, weekday. Changes page every 25 s |
| B7b | Settings → بجانب الساعة → each option, then preview | مواقيت الصلاة: 6 rows, next prayer gold, past ones dim · طقس الأيام القادمة: اليوم, غداً, then weekdays with condition and high/low · مباريات فرقك: every followed team's games this week in time order, four to a page; an upcoming game has «بعد ٣ أيام» on the left and under its teams, small, «السبت ٢٤ أكتوبر · ٩:١٦ م» (fits with every card style) · آية أو حديث اليوم: a verse with surah and ayah, or a hadith with its source; no empty boxes (a long verse or hadith is set a step smaller, never cut) · حكمة اليوم: a proverb with its source (مثل عربي), a new one each day · لا شيء: no card |
| B7c | Settings → بجانب الساعة → أذكار الصباح والمساء, then preview (needs the adhkar checked by CI: `apply_adhkar_report.py`) | Between Fajr and Dhuhr: «أذكار الصباح» with a sun icon and «حتى الظهر»; between Asr and Maghrib: «أذكار المساء», a moon and «حتى المغرب». Each dhikr 20 s + 0.1 s per character (at most 60 s), then the next with the soft page turn; footer: source on the right, the count in words in the middle, dots (the current one gold) on the left. Any other time: the adhkar said morning and evening alike, in turn, under «أذكار المساء · مع العصر ٣:٠٠ م» (or «الآيتان من آخر سورة البقرة · بعد العشاء …» after Maghrib); from Maghrib to Fajr, when the night verse is not on screen, the evening adhkar under «أذكار المساء · حتى الفجر»; never «آية اليوم» or «حديث اليوم», never an empty card. Works with every card style |
| B7d | `optimize/saver.sh card stocks`, then `optimize/saver.sh stocks 2222 1120 AAPL NVDA`, then preview | «الأسهم»: a row for each, Arabic names for Saudi codes (أرامكو, الراجحي), the ticker for US ones; the price, ▲ green / ▼ red with the day's %, and a small line of the day. «السوق مغلق» in the header when every market listed is closed (Tadawul Sun–Thu 10:00–15:00, the US Mon–Fri 16:30–23:00, Riyadh time), the last close shown; with a mix, the closed rows say «مغلق». More than 5 stocks turn pages every 25 s. Fits with every card style. Settings → الأسهم → قائمة الأسهم edits the list |
| B8 | الصلاة القادمة | Next prayer name + time + «بعد …». Compare with https://www.ummulqura.org.sa or the Aladhan site for the chosen city: within 1–2 min |
| B9 | المناسبة القادمة panel (middle of the bottom row) | The next occasion's name, days left, and its expected date with «متوقّع» (عاشوراء adds «ويُستحب صيام التاسع»). On the day itself «اليوم …», during Eid «عيد مبارك», no countdown. (In Ramadan: الإفطار/الإمساك instead) |
| B10a | الخانة اليسرى (`slot`) | `matches` as B10 (with no team followed: the weather, «الطقس», the next three days). `weather`: «الجمعة ٣٤° · السبت ٣٣° · الأحد ٣٥°» as three small blocks with their weather words. `fasting` «الصيام»: «صيام الخميس» / «غدًا الخميس», «الأيام البيض» / «بعد ٣ أيام», «يوم عرفة» / «اليوم»; never the two Eids or أيام التشريق; in Ramadan «صيام رمضان» / «اليوم ٧ من رمضان». `countdown` «عدّ تنازلي»: «٤٠ يوم» and the name, «اليوم» on the day, the weather after it. `none`: the slot is gone and the other two panels share the row |
| B10b | المناسبات الوطنية (`national`) | Fake the date or wait for the days. 21–25 September (Riyadh): the gold accents are Saudi green, a small «اليوم الوطني السعودي ٩٦» (year − 1930) under the dates at the top right; on 23 September the middle panel says «كل عام والوطن بخير» instead of the countdown. 20–24 February: the same with «يوم التأسيس ٢٩٩ عامًا» (year − 1727), the greeting on the 22nd. No flag anywhere. Other days, or `national off`: nothing changes |
| B10 | المباريات | Team 1 on the right, team 2 on the left, side by side, divider between. Slot hidden if no match within 7 days. Both hidden → «لا شيء هذا الأسبوع»; an upcoming match shows «بعد ٣ أيام» and under it, smaller, its date and time: «السبت ٢٤ أكتوبر · ٩:١٦ م» |
| B11 | Team names | Arabic for all clubs. A non-preset club may show a rough spelling for a few seconds, then the official Arabic name |
| B12 | No credit on screen | Photo credits are only in docs/PHOTO-CREDITS.md |
| B13 | Any remote key | Preview closes |
| B14 | Change city to جدة (A4/A5), reopen preview | Prayer times, weather and «بتوقيت جدة» change |

## 3. Time-based behaviour

Use the TV's clock or wait for the real moment; take a screenshot at each.

| ID | When | Expected |
|---|---|---|
| C1 | Within 25 min after any adhan (10 min after Maghrib) | Prayer panel glows gold: «حان الآن», prayer name, «الإقامة بعد … دقيقة» |
| C2 | Friday before Dhuhr | Prayer name «الجمعة»; no iqama countdown after it |
| C3 | Between 21:00 and 07:00 | Screen gradually dimmer; darkest 23:00–05:00 |
| C4 | During a live match of a chosen team | Score + «مباشر · الدقيقة …», updates within ~2 min of real goals |
| C5 | Within 24 h after that match | «النتيجة النهائية · <day>» with the final score |
| C6 | After midnight | New background photo; dates, prayers, shows refreshed |
| C7 | Leave it running 2+ hours | Text shifts a few pixels every 4 min (burn-in protection); no freeze; clock still correct |

## 4. Screensaver (dream)

| ID | Action | Expected |
|---|---|---|
| D1 | TV Settings → screensaver → choose «شاشة تلفزيونك», or `adb shell settings put secure screensaver_components sa.urtv.screensaver/.ScreenDream` | Selected |
| D2 | Start now: `adb shell am start -n "com.android.systemui/.Somnambulator"` (or wait for the idle timer) | The screen appears full screen |
| D3 | Press any remote key | Screensaver exits |
| D4 | Leave the TV idle for the timer set in TV settings | Starts by itself |

## 5. Offline

| ID | Action | Expected |
|---|---|---|
| E1 | Disconnect the TV from Wi-Fi/Ethernet, open preview | Clock, both dates, prayer countdown (computed on device), Ramadan panel all shown. Markets arrows hidden, no dash; weather shows only the city; no error text |
| E2 | Reconnect, wait 2 min, reopen | Live data returns |

## 6. Auto-update

| ID | Action | Expected |
|---|---|---|
| F1 | Press A17 twice in a row | First «تم التحديث», second «الصفحة محدثة» (the page is cached and unchanged) |
| F2 | Ask the developer to push a visible change (or note the latest commit), then A17 | Toast «تم التحديث»; preview shows the change |
| F3 | `adb shell dumpsys jobscheduler \| grep -A3 urtv` | A periodic, persisted job listed (it only starts the app; it does no network work) |
| F4 | Idle TV, network traffic watched (router or `adb shell dumpsys netstats`): leave it 7 hours without the screensaver starting | No request to GitHub from the app; the 6-hour job runs and ends at once |
| F5 | With the last check 6 hours old or more, start the screensaver (preview or the idle timer), watching the network; then start it again | One request to GitHub at the first start, none at the second; a start 6 hours after the first checks again |
| F6 | Turn A16 to متوقف, wait out 6 hours, start the screensaver | No page request; A17 still works |

## 7. Power cycle (TCL)

| ID | Action | Expected |
|---|---|---|
| G1 | Unplug the TV for 30 s, power on, **do not open the app**, wait for the idle timer | Screensaver starts. If not: note it, open the app once, retest D4 |
| G2 | `adb logcat -d \| grep -iE "dream\|urtv" > G1.log` after G1 | Attach the log |

## 8. Browser (no app)

| ID | Action | Expected |
|---|---|---|
| H1 | On a computer run `python3 src/build.py` and open `dist/urtv.html` (double-click | Same screen in the browser; `F` toggles full screen |
| H2 | Add `#city=جدة&lat=21.5433&lon=39.1728&teams=136013` to the URL | Jeddah times; only one match slot |
| H3 | Resize the window to 1280×720 | Layout holds, nothing overlaps |

## 9. Home-screen card (launcher)

| ID | Action | Expected |
|---|---|---|
| L1 | Fresh install of both apps, press Home | No card on the home screen (the screensaver's card choice is «لا شيء» by default) |
| L2 | Screensaver settings → «بطاقة على الشاشة الرئيسية» → مواقيت الصلاة, then Home | Card under the pills on the left: today's prayers, next one gold. D-pad never lands on it |
| L3 | Repeat L2 with each option, then «لا شيء» | Card follows the choice; «لا شيء» removes it |
| L4 | On the home screen, look at the top bar and the app rows, then press ▶ and ◀ on the pills and on the favourites | Everything reads from the right (المصادر، واي فاي، الإعدادات، شاشة التوقف، تلاوة; the first app of a row on the right); the right arrow always moves the highlight to the right and the left arrow to the left |
| L6 | Look at the clock in the top corner | The time on the right and the «ص» / «م» on its left (١٢:٣٣ ص) |
| L7 | Build the launcher with another key (a test build) and press Home | The card on the home screen falls back to «مواقيت اليوم» for the default city, because the screensaver's settings cannot be read |
| L8 | Screensaver settings → «ترتيب المفضلة» (the long-press menu no longer has it) | List of favourites, numbered, first one focused |
| L8b | Long-press OK on a favourite → «تعديل المفضلة» (also: settings → «تعديل المفضلة»); OK picks up, ◀▶ move (in Arabic ▶ goes toward the right end), ▲ to the start, OK drops, Back puts back; ▼ then OK on «×» removes, «تراجع» for 5 s: ▲ from the tile reaches it (▼ back to the tile), and Back within the 5 s undoes too; Back leaves | Hint line on top, × on each tile, lifted tile with a gold outline; the order stays after leaving and in `dock.sh show`; the adhan stops on any key; with a PIN and «قفل الإعدادات» the PIN is asked first |
| L8c | Settings → الشاشة الرئيسية → «كمّل المشاهدة» (on; the first time «السماح», Android's dialog: allow), then watch half an episode in Netflix and come back to the home | One row «كمّل المشاهدة» right under the favourites, its cards a favourite's width under them, none cut; the clock and the photo stay while ▼ goes onto it, and the episode's name is the line above the favourites; a gold line of how far in. ▼ from it reaches «كل التطبيقات». No other rows. OK opens the episode in its own app; a locked app asks its PIN first. OK on the settings row again turns it off: the row goes |
| L8d | Settings → المظهر → «الساعة» → زجاجية خلف الصورة (الخلفية: صوري وحزم الصور); wait for a photo of ours from «الطبيعة» or «مدن السعودية», then a «الحرمين» photo and one of your own | The header clock goes; a big glass clock (the photo inside the digits, a light edge) stands on the photo. On a photo of ours with a clean sky (the Riyadh skyline, the blue mountains) the buildings or hills come in front of the lower part of the digits within a few seconds; on others, «الحرمين» and your own photos the clock stays fully in front. Nothing flickers when the photo changes |
| L8e | Same, then «الساعة» → عادية | The glass clock goes and the header clock is back at once; `optimize/saver.sh show` says `clock: plain` |
| L8f | Settings → المظهر → «التخطيط» → كنبة, with two or three home cards chosen | The cards leave the clock's side and sit in one low strip the screen's width, just above the focused app's name; all the same height, nothing cut. With «الخلفية: الآفاق» and the glass clock, the big clock is alone in the middle. ▲ from the apps reaches «المهام» on its card as before. Back to «تلفزيونك»: the cards return beside the clock |
| L8g | Settings → المظهر → «شكل البطاقة» → مربعات, with «مواقيت اليوم» as a home card (try «تلفزيونك» and «كنبة», a photo and a glass-clock scene) | Today's six times as separate boxes in one row, no card round them, each on the bar's glass; the next prayer's box is light, a little larger, with «بعد … » under its time, and it moves on when the time comes. Every box reads over a bright photo. Any other card beside it keeps its usual card. `saver.sh show` says `cardstyle: boxes` |
| L8h | Phone page → «صوري» → «صورة مع قناعها»: pick a photo with a clear sky, then a mask made as in docs/OWN-PHOTO-MASK.md; then try a mask of another shape. With «الساعة: زجاجية» and «الخلفية: صوري وحزم الصور», wait for that photo on the home | The good mask: three ✓ lines, a preview with the clock behind the scenery, «أرسلها مع القناع», then «وصلت الصورة وقناعها للتلفزيون ✓». On the TV the photo's buildings or hills stand in front of the lower digits. The other shape: a red line that says why, and «أرسل الصورة بدون قناع» sends the photo alone (the clock in front). Deleting the photo on the TV deletes its mask |
| L8i | Settings → المظهر → «شكل التطبيقات» → تكبير وظل; move along the apps tray; then «شكل كنبة» on, then off | The focused app grows a little with a soft shadow and no coloured ring; its name is under the tray, centred on it, and follows it; the name above the tray is gone. «شكل كنبة» on turns it on, off puts the ring back. `saver.sh show` says `appsstyle:` |
| L8j | «شكل كنبة» on, with the home cards on; let the scenes turn (night, golden, Riyadh) | The cards' heading, main line and line under it are centred. The big clock is in the same place on every scene; on the night lake the mountain now crosses only the lower part of the digits (most of each digit above it), the picture fills the screen with no empty band at the top, and the cut-out lines up with the photo exactly |
| L8k | Settings → المظهر: choose your own «التخطيط» (كرة القدم) and «الساعة» (عادية); then «شكل كنبة» on; then change «الساعة» to عادية; then «شكل كنبة» off | On: the couch layout, the horizons, the glass clock and the larger apps at once, the line says what it set. After the clock change it stays on and says «مخصّص». Off: the football layout and your plain clock are back exactly as before. `saver.sh show` says `couch: on`, `on (custom)`, `off` in turn |
| L8l | Settings with «شكل كنبة» off (a fresh TV): look at the first screen, open «المظهر والخلفيات», search for «كنبة»; turn «شكل كنبة» on; then off again | Off: the 4.3.2 settings screen with its buttons, «شكل كنبة» the first row of «المظهر والخلفيات», the 4.4 rows (شكل التطبيقات، وضع الألوان…) in their sections, the search finds it. On: the screen reopens at once as the side list on the right, the focus on «شكل كنبة» in «المظهر». Off: back to the buttons, focus on the switch. A city chosen in one screen shows in the other |
| L8m | «الساعة: زجاجية خلف الصورة» on the night lake horizon, on Riyadh, and on a photo of ours that has a cut-out; look closely at the edge where the scenery crosses the digits; then send your own photo with an all-white mask, then with a ragged one, from the phone page | The digits are frosted glass (no pink or washed cast, a thin bright rim, a soft shadow) and read on a bright and a dark sky. The scenery's edge over the digits is clean: no light or dark outline, no stair steps, the peak and the trees in front of the digits' lower part, sky through the tower's opening. The all-white and the ragged masks are refused: the phone says why, the photo shows with the clock in front |
| L9 | OK on the 3rd app, ▲ twice, OK; then Back | It turns gold, moves to the top, drops; home row shows it first |
| L10 | «إزالة» beside an app (▶/◀ to reach it); then «+» on an app under «إضافة تطبيق» | Removed / added at the end; never below 5 or above 10 (a message says so) |
| L12 | `optimize/saver.sh tasks add 'اشتري خبز'`, then press Home and the «المهام» pill | The pill is there; the list shows «اشتري خبز» with a gold dot; OK on it → «تم: اشتري خبز», it turns to ✓ |
| L13 | In «المهام» press «تكلّم» and say «أضف مهمة موعد الطبيب» (a TV with a speech recognizer) | «أضيف «موعد الطبيب»؟» with نعم / لا; «لا» changes nothing, «نعم» adds it. Then «خلصت الطبيب» and «احذف الطبيب» each ask first |
| L14 | Same on a TV with no recognizer | No «تكلّم» button; «الإدخال الصوتي غير متاح في هذا التلفزيون» once; OK and «حذف» still work |
| L14b | In «المهام» (focus on the field, gold): OK opens the TV keyboard; type or dictate with the keyboard's mic «اشتري حليب»; the action key says «إضافة»; press it. Also: leave the field empty and press «إضافة» | The task appears in the list and the field empties and keeps the focus; the toast «أُضيفت: اشتري حليب»; empty: «اكتب المهمة أولاً». ▼ from the field → «إضافة», ◀ from it → «تكلّم» (when shown). The text reads from the right |
| L14c | Google TV (Xiaomi MiTV, Chromecast with Google TV): open «المهام» and, if «تكلّم» is shown, press it | Either it listens, or the window closes at once and the button goes with «الإدخال الصوتي غير متاح في هذا التلفزيون …» and the focus on the field; no button that does nothing. `adb shell am start -a android.speech.action.RECOGNIZE_SPEECH` shows whether the TV has a recognizer |
| L15 | On a TCL (com.tcl.miracast on): Home › «مركز التحكم» | One page, nothing scrolls: four big blocks, eight small ones, «المزيد» at the bottom. «المزيد» has «انعكاس الشاشة», its line «من الجوال: شارك الشاشة واختر التلفزيون»; the D-pad reaches every block on both pages, Back from «المزيد» is the first page |
| L16 | OK on «انعكاس الشاشة»; then on an Android phone: «Smart View» / «عرض الشاشة» / «Screen cast», choose the TV | TCL's screen-mirroring app opens and waits; the phone's screen shows on the TV. Back to the home: the focus on the pill |
| L17 | On a TV with none of those apps (a Chromecast with Google TV), or any TV where `optimize/venv/bin/python -I optimize/tv.py pm list packages -e` lists none of com.tcl.miracast, com.softwinner.miracastReceiver, com.homwee.mmp.screenshare, com.xiaomi.mitv.smartshare, com.mediatek.wfd: Home › «مركز التحكم» | No «انعكاس الشاشة» on «المزيد»; the first page as before |
| L18 | `optimize/dock.sh pin lock com.tcl.miracast` (PIN set), then OK on «انعكاس الشاشة» | The PIN is asked, as on that app's own tile; `pin unlock` to undo |
| L5 | `optimize/dock.sh apps`, then `optimize/dock.sh set <3 packages from that list>`, then `optimize/dock.sh show` | Home screen redraws at once with those three first, topped up to 5; `show` lists them |
| L6 | `optimize/dock.sh set com.not.installed` | `error: none of these apps are on this TV's home screen`; row unchanged |
| L7 | `optimize/dock.sh reset` | Row back to the defaults |
| L4 | Open any app with the card on, then `adb shell top -n 1 \| grep urtv.home` | Launcher idle while the app is in front (card paused) |
| L11 | An app with only a phone launcher activity (an OEM store or settings app, Aptoide): `adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.LAUNCHER` lists it, the LEANBACK_LAUNCHER query doesn't | It is in the grid once, opens with OK, and can be added to the favourites; TV apps are not listed twice; the stock home and its setup app are not in the grid |

## 10. Command-line tools (agents; run in the UrTV folder, after `optimize/run.sh`)

| ID | Action | Expected |
|---|---|---|
| T1 | `optimize/dock.sh hidden` | One `package \| reason` line per app the home screen leaves out, or «nothing left out» |
| T2 | `optimize/dock.sh hide <pkg of an app in the grid>`, look at the home screen, then `optimize/dock.sh show <pkg>` | `hidden: <pkg>` and the app leaves the grid; `shown: <pkg>` and it is back |
| T3 | `optimize/check-home.sh` | «OK: Home opens تلفزيونك»; if no app can be opened: a `!!` line and exit 1 |
| T4 | `optimize/share.sh --send` first (no report yet), then `optimize/share.sh --preview --agent "tester" "test note"`, then `optimize/share.sh --send` | The first stops with «Nothing to send»; `--preview` prints the report and «NOT sent» (nothing reaches the author); `--send` then gives «Sent to the author», or a QR code opens; `optimize/run/share.md` holds no IP address and no user folder (`grep` for the TV's IP and your user name prints nothing) |
| T5 | `optimize/saver.sh find-team الأهلي` | The Saudi club first, then «الأهلي المصري»; each line `id:Name \| league` |
| T6 | `optimize/saver.sh minrating 7`, then `optimize/saver.sh show` | `saved`; `show` lists `minrating: 7` |
| T7 | `optimize/selftest.sh` | `OK upload`, `OK Arabic`, then the screensaver and the app counts; no `FAILED` |
| T8 | `optimize/venv/bin/python -I optimize/random-clubs.py 8 1` | `seed: 1` and 8 names; the same on every run |
| T9 | `optimize/reset.sh`, then `optimize/venv/bin/python -I optimize/tv.py pm list packages sa.urtv` and `optimize/venv/bin/python -I optimize/tv.py settings get secure screensaver_enabled` | The package list is empty; `screensaver_enabled` is the value in `optimize/run-*/backup.txt` (under «== screensaver»: the components line, then this one; `null` means unset) |
| T10 | Put a `!!` line in `optimize/run/report.md` and run `optimize/run.sh` | It ends with «Done, with problems:» and that line, exit code 1; no «All steps done» |
| T11 | `optimize/saver.sh photos 15`, then `optimize/saver.sh show`; then `optimize/saver.sh photos 7` | `saved`, `show` lists `photos: 15`; the second prints `error: photos is one of 5 10 15 30 60` and changes nothing; put it back with `photos 30` |
| T12 | `optimize/saver.sh idle 10`, then `optimize/saver.sh show` and `optimize/venv/bin/python -I optimize/tv.py settings get system screen_off_timeout`; then `optimize/saver.sh idle 3` | `idle: 10` (set by the app, or «set from the shell» when the app may not), `show` lists `idle: 10`, the setting prints `600000`; `idle 3` prints `error: idle is one of 1 2 5 10 15 30`; put the TV's old value back afterwards |
| T13 | `optimize/saver.sh digits latin`, then `optimize/saver.sh show`; then `optimize/saver.sh digits arabic` | `saved`, `show` lists `digits: latin`; the second prints `error: digits is one of hindi latin` and changes nothing; put it back with `digits hindi` |
| T13a | `optimize/saver.sh clock24 on`, then `optimize/saver.sh show`; then `optimize/saver.sh clock24 yes` | `saved`, `show` lists `clock24: on`; the screensaver's clock reads «٠٧:٣٠» style with no ص or م, the prayer times and the hours card too (no ص / م anywhere), and so do the home screen's clock, its sunrise or sunset line and the adhan times in «تلاوة وأذان»; the second command prints `usage: optimize/saver.sh clock24 on|off` and sends nothing; put it back with `clock24 off` (the 12-hour clock with ص and م returns everywhere) |
| T13c | On the TV: settings › «شاشة التوقف» › «نظام الساعة» (right after «حجم الساعة»); choose «٢٤ ساعة»; then preview the screen, go Home, open «تلاوة وأذان»; then back to «١٢ ساعة» | the row shows «١٢ ساعة» before and «٢٤ ساعة» after (with «الأرقام» on 123: «24 ساعة»); `optimize/saver.sh show` lists `clock24: on`; the screensaver's clock, prayer times and hours card have no ص / م; the home's clock (within a minute), its cards and the adhan times in «تلاوة وأذان» are 24-hour too; «١٢ ساعة» brings ص and م back everywhere |
| T13b | `optimize/saver.sh national off`, then `optimize/saver.sh show`; then `optimize/saver.sh national always` | `saved`, `show` lists `national: off`; the second prints `error: national is one of auto off` and changes nothing; put it back with `national auto`. In the app, «المناسبات الوطنية» shows تلقائي / إيقاف |
| T14 | `optimize/saver.sh cardstyle glass1`, then `optimize/saver.sh show`; then `optimize/saver.sh cardstyle shiny` | `saved`, `show` lists `cardstyle: glass1`; the second prints `error: cardstyle is one of current dark1 glass1 dark3 glass3` and changes nothing; put it back with `cardstyle current` |
| T15 | `optimize/saver.sh markets tasi,gold,btc` and `optimize/saver.sh mkstyle prices`, then `optimize/saver.sh show`; then `optimize/saver.sh markets tasi,tasi` and `optimize/saver.sh markets foo` | `saved`, `show` lists `markets: tasi,gold,btc` and `mkstyle: prices`; the last two print `error:` and change nothing; put it back with `markets tasi,spx,btc` and `mkstyle arrows` |
| T16 | `optimize/saver.sh stocks 2222 1120 AAPL`, then `optimize/saver.sh show`; then `optimize/saver.sh stocks 2222 2222` and `optimize/saver.sh stocks 12345` | `saved`, `show` lists `stocks: 2222,1120,AAPL`; the last two print `error:` and change nothing |
| T17 | `optimize/saver.sh tasks add 'اختبار'`, `tasks list`, `tasks done 1`, `tasks del 1`, `tasks del 9`, `tasks clear` | `saved` and the numbered list; `1. [done] اختبار`; `no tasks`; then `error: no task number 9 …` |
| T18 | `optimize/saver.sh slot fasting`, then `optimize/saver.sh show`; then `optimize/saver.sh slot tennis` | `saved`, `show` lists `slot: fasting`; the second prints `error: slot is one of matches weather fasting countdown none` and changes nothing; put it back with `slot matches` |
| T19 | `optimize/saver.sh countdown 2026-12-01 'رحلة الصيف'`, then `optimize/saver.sh show`; then `countdown 2026-02-30`, then `countdown clear` | `show` lists `countdown: 2026-12-01 رحلة الصيف`; the second prints `error: countdown is a date like 2026-12-01, or clear` and changes nothing; `clear` gives `countdown: none`. With `slot countdown` the settings row «العدّ التنازلي» shows the date and name and offers «مسح» |

## 11. The «تلاوة» screen — the Quran, the radio and the adhan (inside the home app)

Install: `optimize/install.sh launcher` (or `all`). «تلاوة» is the leftmost pill in the home screen's
top bar (the row reads from the right: المصادر، واي فاي، الإعدادات، شاشة التوقف، تلاوة); it is not
in «كل التطبيقات». Full reference: [TILAWAH.md](TILAWAH.md).

| ID | Action | Expected |
|---|---|---|
| W1 | Press «تلاوة» in the top bar | The «تلاوة» screen opens with a tab bar read from the right — «القرّاء» (active, on the right), «الإذاعات», «الأذان» (on the left); the title is on the right; the first reciter is focused, not the top row |
| W2 | Compare the five times with the screensaver's prayer panel | Same times (within a minute); Isha = Maghrib + 90 min (120 in Ramadan) |
| W3 | Left/Right from the list, then Up from the first row, then Down | The section changes and its list starts at the top; the right arrow always moves the highlight to the right and the left arrow to the left; Up reaches the tab bar (solid gold on the active tab), Down returns to the first row; the selected row always has a solid dark card, thick gold frame and gold chevron |
| W4 | OK on a reciter, then OK on الفاتحة | 114-surah grid in reading order; the player shows the surah and reciter; audio plays; Back returns |
| W5 | Play, press Home, wait for the screensaver | Audio continues; the media play/pause key controls it; «تلاوة» shows «متابعة التلاوة» again |
| W6 | OK on «إذاعة القرآن الكريم - السعودية» | Live player, long title fits, audio plays within a few seconds, no error (the Saudi Broadcasting Authority's https HLS, step 182) |
| W7 | OK on a prayer row (e.g. المغرب) | That adhan plays now through the player screen («الأذان» + the muezzin's name); the previous/next buttons are gone and Left/Right do nothing; Back leaves it playing |
| W8 | The «الأذان» tab, untouched after a fresh install | «الأذان التلقائي» reads «متوقف» (off by default); OK switches it to «مفعّل» and back, and the state survives a reboot |
| W9 | OK on «المؤذن» | 21 recordings by name (الحرم المكي، المسجد الأقصى، عبدالملك الملا…), the chosen one in gold with its city; OK picks one and plays 12 seconds of it; the list scrolls and the selected row keeps its gold frame at the bottom |
| W10 | Play a surah, then `optimize/music.sh adhan now 3` | The surah pauses, the adhan plays, then the surah resumes at the same position (status: `source=adhan` during it, `adhan_last` updated) |
| W11 | `optimize/music.sh adhan voice 7` then `adhan now` | Voice 7 plays; `optimize/music.sh status` shows `voice=7` |
| W12 | Set the TV clock a few minutes before a prayer time, wait for the alarm; then reboot the TV and check `optimize/music.sh status` | The adhan plays by itself at the exact minute with no app on screen; after the reboot `adhan_next` is a future timestamp (the alarm was put back) |
| W13 | Note the TV's volume, play a prayer adhan manually, then end it (OK on the player) | The adhan plays clearly at 30% whatever the TV was on; the TV's volume is back to what it was afterwards (check with the TV's volume bar) |
| W14 | OK on «صوت الأذان» a few times, then `optimize/music.sh adhan now` | The value cycles ٣٠٪ → ٤٠٪ … → ١٠٠٪ → ١٠٪ and the adhan plays at the chosen level; put it back to ٣٠٪ afterwards |
| W15 | Put the TV in standby (power key) a minute before a prayer time, leave it off through the prayer, then wake it | Nothing plays at the prayer time and nothing plays when the TV wakes: no catch-up of a missed adhan |
| W16 | Start an adhan manually, then press the power key (screen off) | The adhan stops (a paused surah resumes only if it was playing before); nothing keeps playing to a dark screen |
| W17 | `optimize/music.sh status`, `surah sudais 1`, `pause`, `radio 0`, `sleep 1`, `stop` | Status line has `playing`, `source`, names, `pos`, `dur`, `sleep`, `adhan`, `voice`, `adhan_next`, `error`; each command acts on the TV |

---

## 12. The owner's asks (year strip, dates beside clubs, own adhan, compact pills, the tasks card)

| ID | Action | Expected |
|---|---|---|
| Y1 | `optimize/saver.sh yearstrip on`, `optimize/shot.sh screensaver` | Under «بتوقيت الرياض» a slim strip of 365 dots in 7 rows of 53 (from the right, top row first), today white and glowing, the passed days gold, and no text under it; the clock has not moved and the strip is no wider than it; at 10:00–12:59 it still clears the bottom row or is not there |
| Y2 | `optimize/saver.sh yearstrip off`, then the settings row «شريط السنة تحت الساعة» on and off | Off (the default): nothing under the clock; the row toggles it and the screen follows |
| Y3 | `optimize/saver.sh home-card matches` with a game this week (the wide card), look at the home screen | Each game is one line: clubs, then the date in the middle, then «بعد …» on the far left; a game whose names need the whole line has its date under it; crests stay; the screensaver's own matches card still has two lines |
| Y4 | Make a short clip (with a reciter's adhan you own) and `optimize/music.sh adhan add clip.mp3` | «prepared … KB», «added …: it is the adhan now»; `optimize/music.sh adhan` shows `voice=own` and `own=… KB`; a file over 5 minutes is cut at 5:00 and it says so; with no ffmpeg it says what to install |
| Y5 | `optimize/music.sh adhan now`, then «تلاوة» ← الأذان ← المؤذن | Your recording plays from the TV (no network needed); «أذان من ملفي» is the first row, in gold; picking one of the 21 switches back (`voice=N`) and `adhan voice own` returns |
| Y6 | `optimize/music.sh adhan own-clear` | `own=none`; the list has no «أذان من ملفي»; the alarm uses the numbered voice |
| Y7 | The home screen's top row, all seven pills | Each shows its icon only; the one with the focus widens (~150 ms) to its name, the others stay icons; nothing else moves, the row only grows sideways; ◀ ▶ walk them in the old order, to the ends |
| Y8 | Focus the Wi-Fi pill; start the sleep timer (15 min) and focus its pill | Wi-Fi: the network's name (or «شبكة سلكية»/«غير متصل»); sleep: «مؤقت النوم ١٥ د», and its icon is gold when not focused |
| Y9 | `optimize/saver.sh home-card tasks,prayerrow,hourly` (then with tasks second and third), look at the home screen | A small mic mark in the «المهام» card's corner, none on the other cards |
| Y10 | ▼ from the pills | The «المهام» card takes the focus with a gold ring; ▼ goes to the dock, ▲ from the dock to the card, ▲ again to the pill; ◀ ▶ stay on it; the other cards never take the focus |
| Y11 | OK on the card | «المهام» opens with the focus on «تكلّم»; OK again starts the voice adding («أضف مهمة …»); Back returns to the home screen with the card still focused |
| Y12 | `optimize/music.sh surah sudais 1`, then look at the top row of the home screen; ▶ from the first pill | The pill's name is «تلاوة وأذان» (when focused) and the screen's title too; a small card at the right end of the pills row: «سورة الفاتحة», «يُتلى الآن · عبدالرحمن السديس» and a pause mark; the pills did not move; the card takes the focus and shows the keys under it |
| Y13 | On the card: OK; ◀ and ▶; a long OK | OK pauses (the mark becomes play) and resumes; ◀ ▶ previous and next surah; a long OK opens the player; `optimize/music.sh sleep 30` adds «نوم ٣٠ د» to its second line |
| Y14 | `optimize/music.sh radio 0`, then `stop` | A station shows its name and «يُتلى الآن · بث مباشر», ◀ ▶ do nothing to the playback (◀ goes back to the pills); after `stop` the card is gone and the focus is back on a pill; no card during an adhan |
| Y15 | Walk the home screen's pills with ◀ ▶ (all seven, «تلاوة وأذان» included) | Every pill is 34 dp tall with an 18 dp icon; the focused one widens to the name (14 sp, Thmanyah Medium) and stays on the same centre line as the circles: it does not grow up or down, and no pill is scaled |
| Y16 | Read every hint line: the home screen's «يُتلى الآن» card when focused, «تلاوة وأذان» (all tabs, the surah grid, the player, the adhan list), «المهام», «ترتيب المفضلة» | No Latin «OK» anywhere: «اختيار», and the hint font is Thmanyah (no system-font words) |
| Y17 | Look at «تلاوة وأذان» (readers, stations, a surah grid, the player's sleep-timer pill and dialog, the adhan list and its volume row) | The panels are dark green glass: translucent, lighter than before, with a thin light edge and a brighter line along the top; the focused row is gold-tinted glass with a gold edge (no solid green or brown block) |
| Y18 | Open the screensaver's settings from the home screen's «شاشة التوقف» pill with a long OK (a short OK starts the screensaver; the focused pill reads «شاشة التوقف · مطوّلًا: الإعدادات») | The same design as «تلاوة وأذان»: a big title with «إعدادات شاشة التوقف» beside it, a dimmed photo behind, glass rows with the gold-tinted one under the focus, the hint line at the bottom in Thmanyah; the same rows in the same order |
| Y19 | In the settings: «المحتوى» (بجانب الساعة), then «شكل البطاقة», then one of the home card places | No grey system dialog and no brown block: a glass dialog; the list on one side with the focused choice in gold glass, the preview on the other: the card over a dimmed photo in a box only as tall as the card (nothing empty), changing as the focus moves |
| Y20 | `optimize/music.sh surah sudais 18`, then start the screensaver (the «شاشة التوقف» pill) | A small card at the top centre: «يُتلى الآن · سورة الكهف · …القارئ», in the card style chosen in «شكل البطاقة»; the screensaver starts as usual; after `optimize/music.sh stop` it is gone within a minute; with a station on: its name and «بث مباشر» |
| Y21 | `optimize/saver.sh home-card matches`, `teams 136013:Al-Hilal`, look at the card (with and without a score) | One line per game: «الهلال [شعار] ٢ - ١ [شعار] النصر», or «الأهلي [شعار] × [شعار] الاتحاد», the crests close to the names; then the date and «بعد …» (a finished game: «انتهت» and its day); space above and below each row; no «…» |
| Y22 | The same with three cards on the home screen, and the screensaver's card (`saver.sh panel matches`, which shows the crests too) | Still one line per game; a long line first loses its crests (that row only, the full names stay), then takes the clubs' short names, then the short date («الجمعة ٩:٠٠ م» / «٢٤ أكتوبر»), then a slightly smaller size, never «…»; a live game stays big, with the crests in the same order |

## 13. 4.3.2 «the stock home stays on» (branch work/432-stockhome; the owner's TCL Google TV, launcherx)

The home switch of «إعداد تلفزيوني» now makes UrTV the HOME role and turns NOTHING off: the stock home (launcherx), the setup wizard (setupwraith) and the stock home's
helpers stay on, because a Google TV with them off can fail to start (a blank screen, a restart loop) and the wizard owning the Wi-Fi stopped the switch. «تخلّص من واجهة المصنع»
is the one place that still turns the stock home off, only when the person asks. A TV switched the old way gets what that switch turned off back, once, at the first start of the home
(one toast). The scripts (`optimize/install.sh launcher`) are NOT changed in this build. Check with ADB before and after: `adb shell pm list packages -d` (what is off),
`adb shell cmd role get-role-holders android.app.role.HOME`, `adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN`.

| ID | Do | Expect |
|---|---|---|
| S1 | A TV switched the old way (launcherx and setupwraith in `pm list packages -d`): install this build, open the home | One toast: «رجّعنا تشغيل الشاشة الأصلية ووسيط الإعداد…»; afterwards launcherx, setupwraith and the helpers are NOT in `pm list packages -d` (packages the TV had off by itself, e.g. com.tcl.bi, stay off); the HOME role is still sa.urtv.home. Open the home again: no second toast |
| S2 | On a TV never switched: «إعداد تلفزيوني» → the home step | No Wi-Fi question (even where the wizard owns the Wi-Fi), the step says UrTV is the home; `pm list packages -d` shows NO launcherx / setupwraith / helpers; role = sa.urtv.home. Write down what the Home key opens now (UrTV or Google's home) and what it opens from an app |
| S3 | After S2: reboot with `optimize/venv/bin/python -I optimize/tv.py --reboot` | The TV starts normally (no blank screen, no restart loop); write down which home is in front after the start; the TV's own settings and the Wi-Fi are as before |
| S4 | Start the home step and cut the connection (unplug the network cable / turn the Wi-Fi off) while it runs | After 5 minutes the safety switch puts the stock home back by itself (journal «restored», Home = launcherx); nothing was turned off in between |
| S5 | «تراجع» (the setup's undo) after S2 | The role goes back to launcherx, Home opens Google's home, the journal says «restored»; nothing is left off except what the TV had off itself |
| S6 | «تخلّص من واجهة المصنع» (still explicit), then «رجّع واجهة المصنع» | The first turns the stock home off (with its two confirmations) and the second turns it back on and gives it Home; the migration of S1 does NOT turn the stock home on while the factory step is on |
| S7 | A TV that had launcherx off BEFORE UrTV (a hotel/operator TV): install, open the home | Nothing is turned on, no toast (the journal says it was off before) |

## 14. 4.3.3 «setup and system robustness» (branch work/433-setup)

Before and after each: `adb shell pm list packages -d`, `adb shell cmd role get-role-holders android.app.role.HOME`, `adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN`. The app needs this branch's home build (CI apk of the branch) for T3, T6–T9.

| ID | Do | Expect |
|---|---|---|
| T1 | A TV never switched: `optimize/install.sh launcher` | No «Home switch paused», no Wi-Fi or cast question; ends «Launcher is home; the stock home and the setup wizard stay on…»; `pm list packages -d` has NO launcherx / tvlauncher / setupwraith / helpers; role = sa.urtv.home |
| T2 | A TV switched by an OLD install.sh (launcherx and setupwraith in `pm list packages -d`, `optimize/run/home-switch.json` says state done): `optimize/install.sh launcher` | «Turned back on what an older home switch turned off (…)»; afterwards both are on; Home still UrTV; run it again: the line does not come back (`optimize/run/stock-migrated.txt` exists) |
| T3 | As T2 but first «تخلّص من واجهة المصنع» in the app; check `adb shell content query --uri content://sa.urtv.home.setupstate/factory` says `off=1`; then `optimize/install.sh launcher` | The wizard comes back on, launcherx stays off, the line names «تخلّص من واجهة المصنع» |
| T4 | After T1: `optimize/venv/bin/python -I optimize/tv.py --reboot` | The TV starts normally, Wi-Fi as before; write down which home is in front |
| T5 | `optimize/disable.sh` with a list that names the TV's own home package (copy a community list and add it) | «Left on, the TV starts with them (they answer Home): …»; that package not in `pm list packages -d` |
| T6 | A TV whose setup wizard owns the saved Wi-Fi (TCL G08/G10/G14): «إعداد تلفزيوني» → «ابدأ» | The start screen does NOT say we will ask to forget the Wi-Fi; no Wi-Fi question at the home step; «تخلّص من واجهة المصنع» is offered (not refused for the Wi-Fi); the Wi-Fi stays connected after a restart |
| T7 | `optimize/install.sh saver` (and `extras`) on Android 7+ | «Installed urtv-screensaver.apk by streaming it (no copy on the TV)»; `adb shell ls /data/local/tmp` has no urtv apk. Again with `URTV_STREAM=0`: the old upload (percent lines) and install, same result |
| T8 | «ابدأ» and, while the precheck or the backup runs, cut the TV's own adb once: Settings → Developer options → «تصحيح USB» off and on again within ~10 s (the key stays allowed: no new prompt) | A line «انقطع الاتصال بالتلفزيون؛ نعيد الاتصال ونعيد هذه الخطوة.», the step runs again and the run goes on; steps.log in the report has «reconnect …» |
| T9 | «ابدأ», and at ~20–30 % pull the TV's power for 10 s, plug in | After the start the setup screen comes back by itself and goes on from the step it was on (a cut home switch is put back first); a second power cut does the same; a third does not resume by itself (press «ابدأ») |
| T10 | Chromecast/Google TV paired by Wireless debugging (`optimize/find-tv.sh pair`): `optimize/venv/bin/python -I optimize/tv.py --reboot`, then `optimize/run.sh` | It finds the TV's new port by itself («TV is back») and goes on from its step; if Wireless debugging is off after the start, the !! line says to read «IP address & Port» and `optimize/find-tv.sh connect` |


### 14b. «إضافات تلفزيونك» (UrTV Extras, the add-on; branch work/433-setup, its CI artifact «apks» has urtv-extras.apk)

Install the branch's home first (`adb install -r urtv-home.apk`). The add-on: `adb install -r urtv-extras.apk` (or `optimize/install.sh addon` once it is in a release; Play Protect may ask: «تثبيت على أي حال»). Turn its service on: `optimize/dock.sh extras-setup`, or by hand: `adb shell settings put secure enabled_accessibility_services sa.urtv.extras/sa.urtv.home.ExtrasA11yService` (keep any entry already there, joined with «:») and `adb shell settings put secure accessibility_enabled 1`. Check it runs: `adb shell dumpsys accessibility | grep -i ExtrasA11yService` (in «Bound services»).

| ID | Do | Expect |
|---|---|---|
| X1 | Install the branch's home on a TV where Play Protect blocked 4.3.x («بيانات حساسة») | It installs with no «sensitive data» block; `adb shell dumpsys package sa.urtv.home \| grep -i accessibility` shows no service |
| X2 | Without the add-on: «مركز التحكم» → «أطفئ التلفزيون» | The block says «يحتاج تفعيل، اضغط للتفعيل»; OK opens «إضافات تلفزيونك» (the screen of the mockup: title, three numbered lines, the Play Protect box, «ثبّت الإضافة» focused, «مو الحين»). «مو الحين» closes it |
| X3 | On that screen: «ثبّت الإضافة» (the TV online; the release must have urtv-extras.apk, else install it with adb and go to X4) | «ينزّل…», «يثبّت…», Android's install screen (and Play Protect's, press «تثبيت على أي حال»); back on the screen the button says «شغّلها في «تسهيل الاستخدام»» |
| X4 | Press it, turn «إضافات تلفزيونك» on in the TV's accessibility settings, come back | The screen closes with «إضافات تلفزيونك» شغّالة; «أطفئ التلفزيون» now turns the screen off |
| X5 | «مؤقت النوم» 15 min (or `optimize/dock.sh sleep 1` if allowed) | At the end the screen turns off (not the screensaver) |
| X6 | Phone page («تحكم من الجوال») with YouTube or Netflix in front: arrows, OK, Back, Home, then type text in a search field | They act in that app; the text lands in the field. With the add-on off: the phone says to turn on «إضافات تلفزيونك» and the TV shows the offer (at most once in 2 minutes) |
| X7 | GitHub #37: play a video (HDR if you have one) in an app, press the remote's Settings key | The TV's settings open over the video (picture/brightness can be changed) — on the owner's TCL with the stock home on, the TV's own handler may answer first: write down which |
| X8 | Google TV (launcherx installed), UrTV the Home app: open an app, press Home | UrTV comes to the front (if Google TV's home flashes first, write down how long). `adb logcat -s UrTVWatch` shows «home=brought» |
| X9 | X8 but press Home 4 times quickly while Google TV keeps winning | After the third bring within 20 s it stops for 5 minutes (Google TV's home stays) — no loop |
| X10 | `adb shell am force-stop sa.urtv.extras` then use the phone keys | Android restarts the service by itself (Bound services); if not, a home start or `optimize/dock.sh extras-setup` binds it again |
| X11 | «تحديث تلفزيونك» on a TV with the add-on installed (a newer build in apk-next with `saver.sh updatechannel next`) | The steps show «تحديث إضافات تلفزيونك» between the screensaver and the home; all three update |
| X12 | `optimize/reset.sh` | sa.urtv.extras is removed with the others, its entry leaves enabled_accessibility_services |


## 15. 4.4 «update notice, the home switch not pushed, the add-on's bind» (branch work/44-update)

Builds: `adb shell dumpsys package sa.urtv.home | grep versionCode` (and sa.urtv.screensaver, sa.urtv.extras). To force a fresh release check: `adb shell pm clear sa.urtv.home` is NOT allowed (it wipes the person's settings); instead wait 6 h, or install a build older than apk-latest.

| ID | Do | Expect |
|---|---|---|
| U1 | Install this branch's home and an OLDER screensaver (e.g. apk-latest's, if older), open the home | The top bar: «فيه تحديث لـ شاشة التوقف» with «حدّث الآن» and «لاحقاً»; the «تحديث» pill in the top row. OK opens «تحديث تلفزيوني» |
| U2 | Back to the home again (no update done) | The card does not come back (one-time); the pill stays |
| U3 | All three apps the same build, apk-latest newer (or `optimize/saver.sh updatechannel next` with a newer apk-next) | Within 6 h of the last check (or at the next start of the home after it): «فيه تحديث لـ الشاشة الرئيسية وشاشة التوقف وإضافات تلفزيونك» (the add-on only if installed) |
| U4 | Play a surah («تلاوة») and wait for U1/U3's condition, or start the adhan preview | No card while it plays; it appears on the next return to the home after |
| U5 | Kids mode on | No card, no pill |
| U6 | Wi-Fi off, open the home | Nothing said, no error |
| U7 | Uninstall the screensaver app (test TV only) and open «تلفزيونك» | «ثبّت الجزء الثاني» as before; no «في تحديث» card for it |
| H1 | On a TV where UrTV is NOT the home: open the home | No bar «خلّ تلفزيونك يفتح على UrTV» any more, ever. The settings' row «إعداد تلفزيوني» (التطبيقات والأزرار) says «خلّ UrTV هي الشاشة الرئيسية» in its line |
| H2 | A TV where the switch fails (Home keeps opening the stock home): «إعداد تلفزيوني» → «ابدأ» twice | Each home step fails; after the second, the start screen (and the done screen) show «جرّب الإعداد بمساعد ذكي من الكمبيوتر», the guide line and a QR to docs/SETUP-PROMPT.md; a third run skips the home step with that line (the rest still runs) |
| H3 | After H2 (test TV): `adb shell run-as sa.urtv.home cat files/setup/home-fails.txt` is not possible on a release build; instead make the switch succeed once (e.g. on another TV) | A successful switch starts the count again (no QR) |
| E1 | TCL (TclAppBoot): install the add-on, `optimize/dock.sh extras-setup` | It says «Android runs it (Bound services).»; if the TV refused the first bind, one or two lines «… the list was turned off and on again (n)» before it. `adb shell dumpsys accessibility \| grep -i ExtrasA11yService` is in Bound services |
| E2 | Then `adb shell am force-stop sa.urtv.extras`, wait 2 minutes, open the home | The bar says «إضافات تلفزيونك مفعّلة لكن التلفزيون ما شغّلها: أطفئها وشغّلها من جديد…» with «أصلحها». OK: where UrTV holds WRITE_SECURE_SETTINGS (Family DNS set up) it re-binds by itself (toast «شغّلنا…»), else the TV's accessibility settings open; turn it off and on there. Bound again afterwards |
| E3 | E2's state, then «أطفئ التلفزيون» in «مركز التحكم» | The offer screen says the same one fix (not «ثبّت») |
| E4 | `optimize/dock.sh extras-setup` on E2's state | It turns the list off and on itself and confirms «Android runs it» |


### 15b. 4.4 the home switch on a Google TV, and the ways back (from a FRESH state: UrTV removed, `optimize/reset.sh` or uninstall all sa.urtv.* by hand)

Install only the branch's home (`adb install -r urtv-home.apk`); the setup downloads the screensaver and «إضافات تلفزيونك» itself (from apk-latest; apk-next while apk-latest has no urtv-extras.apk yet: for the test, push the branch build to apk-next or install urtv-extras.apk by adb first).

| ID | Do | Expect |
|---|---|---|
| G1 | «إعداد تلفزيوني» → the start screen | «قبل ما نبدأ: لو صار شي», three steps, a QR (scan it: docs/RESCUE.md opens), «صوّر هذه الشاشة بجوالك…» |
| G2 | «ابدأ» on a Google TV (launcherx) | The home step: if Home already opens UrTV, done; else the line «زر الرئيسية ما زال يفتح الشاشة الأصلية…: نجرّب «إضافات تلفزيونك»…», the add-on installed (Play Protect: «تثبيت على أي حال»), «إضافات تلفزيونك» شغّالة (or «…أطفأناها وشغّلناها من جديد» on a TCL), then «زر الرئيسية يفتح تلفزيونك الآن…». `adb shell dumpsys accessibility \| grep -i ExtrasA11yService` in Bound services; `pm list packages -d` has NO launcherx / setupwraith |
| G3 | After G2: open YouTube, press Home on the remote (5 times, a few seconds apart) | UrTV every time (Google TV's home may flash first: write down how long) |
| G4 | The report (QR on the done screen) | «Home: sa.urtv.home/.MainActivity» only if G3 is true; on a TV where it did not work, the stock home's component (never a false pass) |
| G5 | A TV where it does not work (or the add-on's service turned off right before the check) | «ما قدرنا نخلي زر الرئيسية يفتح تلفزيونك على هذا التلفزيون…»; Home = the stock home; everything else of the setup done. A second «ابدأ» with the same result: the start screen then shows «جرّب الإعداد بمساعد ذكي من الكمبيوتر» + QR, and a third run skips the home step |
| G6 | «تراجع» after G2 | The role back to the stock home, «إضافات تلفزيونك» out of enabled_accessibility_services (the list and accessibility_enabled as before the setup) |
| R1 | Install urtv-rescue.apk (`adb install -r`, or Downloader with its code 8042301) and open «إنقاذ تلفزيونك» from the apps row (with UrTV still the home after G2) | One big button. Press it: the TV asks «السماح بتصحيح USB؟» → «السماح دائماً»; it says what it turned on, «زر الرئيسية يفتح الشاشة الأصلية الآن», «أطفأنا «إضافات تلفزيونك»». Home now opens the stock home; nothing uninstalled |
| R2 | Turn launcherx off by hand (`adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx`, test TV only), uninstall sa.urtv.home, reach Downloader with the remote's Settings key → Apps → Downloader → Open, install and run the rescue app | launcherx back on, Home opens it (no ledger: it says it turned on what it knows) |
| R3 | The phone route of docs/RESCUE.md (Bugjaeger or Remote ADB Shell), the one line pasted | No error that stops it; Home opens the stock home |
| R4 | The home's own check: hard to force; on a test TV, make our home crash at start twice in a row after a restart (not possible on a release build) — at least check that after two normal restarts no bar «رجّع الواجهة الأصلية» appears | No false offer |

## Report format

```
ID | PASS/FAIL | note | screenshot file
A7 | FAIL | "الدوري الهولندي" shows ما فيه نتائج | A7.png
```

Send back the table plus every FAIL screenshot/log.
