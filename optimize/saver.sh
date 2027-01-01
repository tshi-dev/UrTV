#!/usr/bin/env bash
# شاشة تلفزيونك's settings, for agents: no remote, no menus.
#   optimize/saver.sh show                         current settings, and last which screensaver is active (ours or the TV's own)
#   optimize/saver.sh off                          the TV's own screensaver back (the one from before setup; else a stock one; else none);
#                                                  ours stays installed, with its settings
#   optimize/saver.sh on                           ours again
#   optimize/saver.sh cities                       built-in Saudi cities by region
#   optimize/saver.sh city الرس                    a built-in city (Arabic name as listed, or a short form of it: مكة; says if it fits several)
#   optimize/saver.sh city 'اسم' 25.86 43.49 Asia/Riyadh   any place: name, latitude, longitude and its time zone (refused without the zone
#                                                      unless the name is a built-in city; a built-in city is always Asia/Riyadh)
#   optimize/saver.sh city 'الكويت' 29.37 47.98 Asia/Kuwait
#   optimize/saver.sh find-team الهلال             a club's id (Arabic or English name): id:Name | league
#   optimize/saver.sh teams 136013:Al-Hilal 150643:Al-Zulfi    followed teams in order (up to the TV's limit, 40 unless teamcap raised it; more are left out and listed; past 20 the TV warns once when the person adds one, an agent's list is taken as it is);
#                                                  `teams none` (or `teams ""`) follows no team: the defaults (الهلال، المنتخب السعودي) go
#   optimize/saver.sh card prayers                 beside the clock: shows prayers forecast hourly prayerrow matches nextmatch matchday livenow minitable nextmatches yesterday weekend cuppath formula national verse wisdom adhkar stocks tasks year smart today album countdown khatma fasting none
#   optimize/saver.sh card2 hourly                 a second card beside the clock, shown only while the clock is small (clocksize small):
#                                                  the same choices but nextprayer and the first card; card2 none = one card (default)
#   optimize/saver.sh home-card verse,hourly,year  on the home screen (launcher): up to 3 cards, same choices and nextprayer (home only), in this order
#                                                  (one value works too; none = off). Two sit side by side, a third under them
#   optimize/saver.sh greetingname علاء|off         home screen: a name after the greeting, «صباح الخير، علاء» (off, the default: the greeting alone)
#   optimize/saver.sh greeting off                 home screen: the greeting (by prayer time) and the weather line under it: on (default) or off
#   optimize/saver.sh listenpill off               home screen: the «تلاوة وأذان» button: on (default) or off. Off removes only the button: the adhan, its alarm and bar, the
#                                                  any-key stop, the «يُتلى الآن» card and the Quran stay; the screen opens from the app menu (long OK on an app) or the card
#   optimize/saver.sh watchnext off                home screen: «كمّل المشاهدة» under the favourites: on (default) or off. It shows once the home app may
#                                                  read the TV's Watch Next list (the owner allows it once from the settings row)
#   optimize/saver.sh homerows on                  home screen: «صفوف تحت المفضلة», the apps by kind (video, sports, kids…) that ▼ past the favourites
#                                                  shows: on or off; until chosen, on in «رَحب», off in the first look. Built only when ▼ is pressed there; ▲ goes back to the favourites
#   optimize/saver.sh updatebell off               home screen: the «جرس التحديثات» bell: on (default) or off. It shows only while the Play Store has app updates waiting;
#                                                  off removes only the bell
#   optimize/saver.sh pillshidden markets,matches   home screen: hide quick buttons at the top (markets, matches, center, phone, inputs; a comma list), or none (default)
#   optimize/saver.sh homephotos own               home screen: the wallpaper's photos: same (default, the screensaver's packs) or own (its own set, below)
#   optimize/saver.sh homepacks nature,sea         home screen, with homephotos own: the photo packs it rotates (their ids, a comma list), or none
#   optimize/saver.sh matchapp auto               «تطبيق المباريات»: «شاهد المباراة» opens it; auto (UrTV Player when installed, the default), none, or an app's package
#   optimize/saver.sh accent teal                  all our screens: «لون التمييز», default (the look's own) or amber gold green teal sky violet rose coral
#   optimize/saver.sh baropacity 70                home: «شفافية الشريط», the tray's and cards' fill, 30 to 100 (100 = as it was, the default)
#   optimize/saver.sh walldim 30                   «تعتيم الخلفية»: more black over the photo, 0 to 90 (0 = as it was, the default)
#   optimize/saver.sh focusstyle frame             «شكل التركيز»: solid (the default), frame or glow
#   optimize/saver.sh looksync off                 home: «توحيد المظهر», the upper buttons, the cards and the apps bar as one material: on (default) or off
#   optimize/saver.sh surface tray 100 graphite    home, with looksync off: one surface (quick, cards or tray) on its own: its strength 30 to 100, its fill look, glass or graphite
#   optimize/saver.sh albummode ten                «ألبوم صوري» (card album): a photo every 4 s (seconds, default), every 10 s (ten) or one a minute (minute)
#   optimize/saver.sh glow off|light|on            «توهّج لون التطبيق»: the coloured wash behind the focused app on the home: off (default) | light (a third of the strength) | on
#   optimize/saver.sh photoplace on                «مكان الصورة»: where the screensaver's photo was taken, one small line when its list has it: on or off (default)
#   optimize/saver.sh sit far                      «مكان جلوسك»: how far the person sits; words, cards and icons of our screens follow: near, usual (default), far or farther
#   optimize/saver.sh iconlook calm                «ألوان الأيقونات»: the home's apps in one calm form, white on a dark tile: own (default) or calm
#   optimize/saver.sh cardglass clear              «زجاج البطاقات»: the home's cards in every look: dark, clear or liquid glass; look (default) = each look's own (the matches: clear)
#   optimize/saver.sh kahf on                      «تذكير سورة الكهف»: on a Friday, one quiet line in the adhkar card: on or off (default)
#   optimize/saver.sh cleartext on                 «نص أوضح»: the grey words and numbers on the home and the screensaver in the look's full text colour (white, or the dark ink on a light look): on | off (default off)
#   optimize/saver.sh albumtitle off               «ألبوم صوري»: the title above the photo: on (default) or off
#   optimize/saver.sh albumfit fill                «ألبوم صوري»: fit (the whole photo, default) or fill (the card is filled, the top third kept so faces stay in)
#   optimize/saver.sh albumsize tall               «ألبوم صوري»: normal (default) or tall (about twice the height; the page steps it down where it does not fit)
#   optimize/saver.sh albumdate off                «ألبوم صوري»: the day each photo was added, under it: on (default) or off
#   optimize/saver.sh homeours off                 home screen, with homephotos own: «صورنا» among its photos: on (default) or off
#   optimize/saver.sh homemine only                home screen: «صوري» with ours (mix), only them (only), none (off), or as the screensaver's (same, the default)
#   optimize/saver.sh appearance auto              home screen: «المظهر ← الإضاءة», dark (default: the soft dark), light, or auto (light from sunrise until Maghrib in the city)
#   optimize/saver.sh look navy                    all our screens: «المظهر ← الشكل», glass (default), graphite, navy, clean, or sand
#   optimize/saver.sh preset family               4.4 «المظهر ← أشكال جاهزة»: tv (تلفزيونك: the person's own values back, the default), couch (رَحب),
#                                                 sport (الملعب), family (إسلامي), calm (ليل هادئ) or clean (صورة وساعة); show says "preset: family" or
#                                                 "family (custom)" once a row was changed after. The city, the adhan, the teams and the locks are never touched.
#                                                 The four mixes too: couch-prayers, clean-icons, sport-night, tv-glass (a look and a row or two)
#   optimize/saver.sh couch on                    4.4 the same as "preset couch" (on) or "preset tv" (off)
#   optimize/saver.sh homelayout football         the home's layout («التخطيط»): classic (our layout, the default), couch (the cards in a row above the apps, the big clock centred) or football (weather, prayers, today's games)
#   optimize/saver.sh background scenes           the home's background («الخلفية»): photos (the photos and photo packs, the default) or scenes
#   optimize/saver.sh clock glass                 the home's clock («الساعة»): plain (the default) or glass (behind the photo's scenery where the photo has a cut-out)
#   optimize/saver.sh appsstyle icons             «شكل التطبيقات»: tiles (the default: today's tray), banners (each app's TV banner) or icons (each app's icon); A and B no tray, centred
#   optimize/saver.sh scenepacks saudi,couch      the scene home's packs («المظهر ← حزم الآفاق»): saudi (default, in the app), couch (downloaded once), or both
#   optimize/saver.sh scenestay 60                how long each scene stays («بقاء كل أفق»): 10, 20 (default), 60 or 300 seconds
#   optimize/saver.sh scenetime on                «الأفق يتبع الوقت»: the night scenes from Maghrib to Fajr, the others by day (off by default)
#   optimize/saver.sh sceneweather on             «الأفق يتبع الطقس»: the fog scenes while the city is foggy (off by default)
#   optimize/saver.sh adhanlead 15                 how early the slim bar starts: 10 minutes before the adhan (default) or 15; it stays until the adhan (the bar must be on)
#   optimize/saver.sh adhanbar off                 the slim bar before the adhan (last 10 minutes, then until the iqama) on the screensaver and the home screen: on (default) or off
#   optimize/saver.sh updatechannel next          TESTING ONLY (agents; no screen shows it): «تحديث تلفزيوني» reads the version and the APKs from the apk-next release instead
#                                                  of apk-latest: next or latest (default). `beta` is the same as the row «النسخ التجريبية» (the apk-beta release). Same signature, newer-version and permission checks. Put it back to latest after
#   optimize/saver.sh reciter-fav add sudais      the ★ of a reciter in «تلاوة وأذان ← القرّاء» (`remove` takes it off): favourites are listed first under «المفضلون»; ids are `optimize/music.sh reciters`'s
#   optimize/saver.sh overlay allow               4.4 GitHub #42: lets the screensaver draw over apps (appops SYSTEM_ALERT_WINDOW). Only on a TV whose screensaver
#                                                  flashes and closes (a Google TV such as TCL 65C7K) and whose own screen hides «الظهور فوق التطبيقات»; `overlay` alone says the state
#   optimize/saver.sh teamcap 80                  «حد الفرق»: how many teams can be followed: 40 (the default), 80, or 0 = no limit. Only when the person asked,
#                                                  after telling them «كثرة الفرق ممكن تبطّئ التلفزيون» (many teams can slow the TV down); going back down removes no team
#   optimize/saver.sh matchestoday on             «بطاقة المباريات لليوم فقط»: the «المباريات» card shows only today's games (off, the default: the week's)
#   optimize/saver.sh pagesdark off               «صفحات الأسهم والمباريات داكنة» (الشاشة الرئيسية): the home's markets and matches pages in the dark look (on) or in the home's look (off, the default)
#   optimize/saver.sh favbar 7                    the favourites bar's size («التطبيقات والمفضلة ← تطبيقات في الشريط»): how many apps show whole at once, 5 (default) to 10, or all (every favourite, 8 in view and the rest scroll); 9 and 10 are taken as 8
#   optimize/saver.sh yearstrip on                 the slim year strip under the screensaver's clock (365 dots in 7 rows, today lit, no words): on or off (default)
#   optimize/saver.sh sunrise on                   the prayer panel counts to the sunrise after Fajr's iqama, and tells it for 30 minutes: on or off (default)
#   optimize/saver.sh prayerbar on                 a thin bar under the prayer panel, how far it is from the last prayer to the next: on or off (default)
#   optimize/saver.sh wxmore on                    the humidity and the wind under the city at the top left: on or off (default)
#   optimize/saver.sh months levant                the Gregorian month's names on both screens: default (يناير…) or levant (كانون الثاني…)
#   optimize/saver.sh occasion off                 «المناسبة القادمة» at the bottom middle of the screensaver (the countdown to Ramadan and the feasts, the iftar and
#                                                  suhoor in Ramadan): on (default) or off (the place stays empty)
#   optimize/saver.sh ayah off                     «إظهار الآية والحديث», the ayah or the hadith in the screensaver's designs: on (default) or off
#   optimize/saver.sh nightdim off                 «تعتيم الليل», the screensaver darker at night (from 21:00, most 23:00-05:00, normal at 07:00): on (default) or off
#   optimize/saver.sh nightpics on                 «صور ليلية», only dark pictures and soft words on the home and the screensaver from Isha to Fajr: on or off (default)
#   optimize/saver.sh searchpill on               home screen: a «بحث» button for the TV's own search inside the apps (off = the default; only where the TV has that search)
#   optimize/saver.sh hijri off                   the Gregorian date alone, with no Hijri line, on the screensaver, the home's cards and the home (on = the default)
#   optimize/saver.sh datenum on                  the dates as day/month/year, Hijri and Gregorian, on the screensaver and the home (off = the default: in words); the digits stay `digits`
#   optimize/saver.sh fbhide on                   the football home: hide the games that ended (off = the default: they show with their score)
#   optimize/saver.sh kickoff on                  4.4 the kick-off alert of the followed clubs (off = the default; on = with the whistle, silent = without)
#   optimize/saver.sh kickoffgoal on              …a goal's score in the corner too (off = the default); kickoffend on: the final score
#   optimize/saver.sh kickoffover on              …over another app too (off = the default; needs the add-on «إضافات تلفزيونك» (optimize/install.sh addon) with its «الظهور فوق التطبيقات»: optimize/dock.sh overlay on)
#   optimize/saver.sh taskspill off                home screen: the «المهام» button: on (default) or off. Off removes only the button: the tasks stay, in the «المهام» card and on the phone
#   optimize/saver.sh backtwice off                home screen: «رجوع مرتين يفتح شاشة التوقف», Back twice within a second starts the screensaver: on or off (default)
#   optimize/saver.sh homepass on                 «حركة فتح شاشة التوقف»: opened from the home's button, the photo stays and the clock grows into its place: on or off (default)
#   optimize/saver.sh verse 3                      the verse-or-hadith card (card verse): day (default: a verse one day, a hadith the next), 3 or 10 (a new one every 3 or 10 minutes)
#   optimize/saver.sh versekind verse              what that card shows: both (default: a verse, then a hadith), verse (verses only) or hadith (hadith only)
#   optimize/saver.sh genres Drama,Comedy          episodes card: Drama Comedy Action Crime Thriller Mystery
#                                                  Science-Fiction Fantasy Adventure Romance Family History Horror
#                                                  Anime Documentary Sports  ("" = all)
#   optimize/saver.sh langs Arabic,English         episodes card: English Arabic Korean Japanese Turkish Spanish
#                                                  French Hindi German  ("" = all)
#   optimize/saver.sh minrating 7                  episodes card: lowest rating shown: 0 6 6.5 7 7.5 8
#   optimize/saver.sh photos 15                    change the photo every N minutes: 1 5 10 15 30 60 (default 30), or 30s (every 30 seconds:
#                                                  only on a TV with 2 GB of memory; a smaller one refuses it, 1 minute is its shortest)
#   optimize/saver.sh idle 10                      the TV starts the screensaver after N idle minutes: 1 2 5 10 15 30 (a Google TV: 6 at least, R-474)
#                                                  (the TV's own timer; left alone unless you run this)
#   optimize/saver.sh cardstyle glass1             look of the card beside the clock: current dark1 glass1 dark3 glass3 boxes classic
#   optimize/saver.sh matchbig on                 «تكبير مباراة فريقك»: the live game big and the card's other games under it (off, the default: alone)
#   optimize/saver.sh nightline mid               «أوقات الليل» under today's prayers: mid («منتصف الليل»), third («الثلث الأخير»), off (default)
#   optimize/saver.sh iftar 15                    «رمضان في البيت»: the countdown over the screen in the last minutes before Maghrib in Ramadan (off = the default, 5, 10, 15, 20, 30)
#   optimize/saver.sh cannon on                   its one soft boom just before that Maghrib adhan (off by default; never without the adhan)
#   optimize/saver.sh suhoor 30                   the same screen before the imsak, only while the TV is on (off by default; 15, 30, 45, 60)
#   optimize/saver.sh taraweeh 20:15              the taraweeh's time at their mosque, on that screen (isha = «بعد العشاء», the default)
#   optimize/saver.sh duaadhan on                 «دعاء الوسيلة»: its card for a few minutes after the adhan (off by default)
#   optimize/saver.sh goldcard only               «الذهب بالعيار» in the stocks card: with (your stocks), only (gold alone), off (default)
#   optimize/saver.sh formstyle boxes              «شكل آخر المباريات», a club's last five in the league's table: boxes-letters (default) dots boxes
#   optimize/saver.sh cardsize l                   the cards' size: s m (default) l
#   optimize/saver.sh cardcorner soft              the cards' corners: style (default, each card style's own) sharp soft round
#   optimize/saver.sh simple on|off|status          4.4 «الوضع البسيط»: a clock and the apps; off = the person's own home exactly as it was. What stays and how many apps:
#   optimize/saver.sh simple extras weather,match,scenes|none      optimize/saver.sh simple apps 3|5|7
#   optimize/saver.sh simple prayer none|line|card [center|below|opposite]    «الصلاة القادمة»: nothing, one line, or today's five in one strip and where it is
#   optimize/saver.sh simple ticks wifi,greeting,settings|none     4.3's three ticks («أشياء ثانية»): the Wi-Fi mark, the greeting, the settings button
#   optimize/saver.sh simple look new|own          «الشكل»: the big clock, or the person's own look without its buttons and cards (4.3's «UrTV النظيف»)
#   optimize/saver.sh start full                   4.4 «ابدأ بـ»: how the TV starts: clean or simple (= simple on), full (كامل), couch (رَحب), prayer (مصلّي), sport (رياضة),
#                                                 kids (للصغار: then dock.sh pin set), or same (خلّه مثل ما هو: nothing changes, the welcome is
#                                                 not shown). A look and the parts; the city, the teams, the locks and each part's own settings are kept
#   optimize/saver.sh part matches off            4.4 «أجزاء UrTV»: a part off disappears from the home, the screensaver, the settings and their search; on
#                                                 brings it back as it was. prayer off silences the adhan too; saver off gives the TV its own screensaver
#   optimize/saver.sh cards-place one              «ترتيب الشاشة»: «رَحب»'s cards in a row (row, the default), one big card (one), at the side (side) or not there (none); another look turns to «رَحب»
#   optimize/saver.sh room cards hidden            «شكل الشاشة», the choices of «رَحب»: cards shown|hidden, clock tall|natural, bar wide|fit, glass dark|clear|liquid (the cards' glass too),
#                                                 icons wide|square; room reset («رجّع الأصل») puts them all back; another look turns to «رَحب»
#   optimize/saver.sh sidecards a                  «رَحب»'s small cards on the left: off, a (prayer, weather) or b (and the next match, the default)
#   optimize/saver.sh design clean                 the screensaver's design: info (default, as it always was) clean big frame dayline
#   optimize/saver.sh bar prayers                  a centred bar: none (default) prayers slot (the left slot's item) weather
#   optimize/saver.sh barat clock                  where the bar goes: bottom (default) clock (under the clock)
#   optimize/saver.sh wx corner                    the weather's place: auto (default, as the design has it) usual clock corner off
#   optimize/saver.sh national off                 the quiet green look on National Day (21-25 Sep) and Founding Day (20-24 Feb): auto (default) or off
#   optimize/saver.sh digits latin                 numbers: hindi = ١٢٣ (default), latin = 123
#   optimize/saver.sh hijrioffset -1               the Hijri date moved by whole days, -2..2 (default 0 = Umm al-Qura as it is): where the month
#                                                  starts by moon sighting (Egypt, Jordan, the Levant, Morocco); the page and the home screen both follow
#   optimize/saver.sh lite on                      «الوضع الخفيف»: auto (default: never on by itself since 4.4; the home offers it on a weak TV, and a TV that had it on keeps it) | on | off: fewer animations, slower refresh, smaller photos, no blur
#   optimize/saver.sh ramtier low|mid|normal|auto   a test switch: the memory tier the screensaver uses (auto = the TV's real one); counts from the next start of the app
#   optimize/saver.sh clock24 on                   every time of day as 24-hour (١٩:٣٠) instead of 12-hour (٧:٣٠ م): on | off (default off)
#   optimize/saver.sh clockface hands              «شكل الساعة»: a dial with hands on the screensaver and in «رَحب» (hands), or the digits (digits, the default)
#   optimize/saver.sh seconds on                   the seconds on the screensaver's clock, small beside the minutes: on | off (default off)
#   optimize/saver.sh backexit hold                «الخروج من تلفزيونك», where the TV keeps its own home: press (default: one Back leaves ours), hold (a long Back) or three (three Backs)
#   optimize/saver.sh lang en                      «اللغة»: ar (default) | en: the home, the screensaver, the settings and the phone page in English, left to right
#                                                  (verses, hadith and adhkar stay Arabic)
#   optimize/saver.sh markets tasi,gold,btc        top left, up to 4 in order: tasi aramco spx btc gold gold21 silver oil xrp (default tasi,spx,btc; gold21 = the 21-carat gram)
#   optimize/saver.sh markets off                  hide the markets line at the top (only the weather stays; the list is kept and nothing is fetched for it); `markets on` brings it back
#   optimize/saver.sh clocksize medium             the screensaver's clock: large (default) medium small
#   optimize/saver.sh mkstyle prices               markets: arrows (▲▼ only, default) or prices (price and day's change)
#   optimize/saver.sh stocks-page line             the home's stocks page: line,companies (the default), line (the moving line on top), companies (the 30 at the bottom) or none
#   optimize/saver.sh stocks 2222 1120 AAPL        watchlist of the stocks card (card stocks): up to 8 Tadawul codes (4 digits) or US tickers
#   optimize/saver.sh stkchg amount                every stock's change as an amount (pct = a percentage, the default)
#   optimize/saver.sh tasks list                   «المهام» kept on the TV; N = the number list shows
#   optimize/saver.sh tasks add 'نص'               (up to 12, 60 characters each)  |  done N  |  del N  |  clear
#   optimize/saver.sh tasks add 'نص' --at '2026-11-05 17:00' [--before 30] [--repeat daily|weekly] [--sound on] [--where saver|home]
#                                                  a reminder: a silent card at that time (the TV's city time), 0/10/30/60 minutes before; OK dismisses it
#   optimize/saver.sh slot fasting                 the bottom-left slot: matches (default; the weather when no team is followed)
#                                                  weather fasting countdown markets none
#   optimize/saver.sh countdown 2026-12-01 'رحلة الصيف'    the date and name slot=countdown counts down to ("clear" removes it)
#   optimize/saver.sh countdown more salary,citizen,school  what the card counts to beside it: the salary (the 27th; salary-25 = the 25th), حساب المواطن (the 10th),
#                                                  the next school break ("none" = nothing more). A Friday goes to Thursday, a Saturday to Sunday
#   optimize/saver.sh leagues 'Saudi-Arabian Pro League'   whole leagues, up to 24 (the TV warns once past 8 when the person adds one), by English or Arabic name (دوري روشن السعودي) or a catalogue id (id4719);
#                                                  every game of every club in them joins the teams' games ("" = none)
#   optimize/saver.sh events f1,ufc               other sports beside the teams' games: f1 ufc boxing  ("" = none)
#   optimize/saver.sh prayermethod jafari|gulf|auto  «طريقة الحساب»: auto (the default) = the city's country's own, gulf = the Gulf method (Fajr 19.5°, Isha 90 min) for any place, jafari = Shia Ithna-Ashari (Leva, Qum)
#   optimize/saver.sh prayermethod 5               any other authority's calculation for any city, by its number: 4 Umm al-Qura, 3 Muslim World League, 5 Egypt, 9 Kuwait, 10 Qatar, 16 UAE,
#                                                  100 Oman, 23 Jordan, 21 Morocco, 19 Algeria, 18 Tunisia, 101 Libya, 13 Turkey, 1 Karachi, 20 Indonesia, 17 Malaysia, 11 Singapore, 2 North America, 12 France, 14 Russia, 15 Moonsighting
#   optimize/saver.sh asr standard|hanafi          «وقت العصر»: standard (the majority, the default), hanafi = when a thing's shadow is twice as long as the thing
#   optimize/saver.sh prayeradj on|off             «تعديل وقت الصلاة» (off by default): each prayer moved by its own whole minutes, -20..20
#   optimize/saver.sh prayeradj fajr +2 maghrib -1   the minutes of fajr dhuhr asr maghrib isha (the others stay); sunrise is never moved
#   optimize/saver.sh export > settings.json       the settings to move to a second TV (city, prayer method, cards, markets, teams, adhan…;
#                                                  never tasks, photos, the person's own adhan, Wi-Fi or keys): one JSON file, {"schema":1,…}
#   optimize/saver.sh import settings.json         what it would change on this TV (old → new), nothing is sent; add --yes to apply it: all or
#                                                  nothing, and the settings from before are saved in optimize/run/settings-before-import.json
#                                                  (`import optimize/run/settings-before-import.json --yes` undoes it)
#   optimize/saver.sh update                       download the latest screen now
# Only ADB can change these (sa.urtv.screensaver/.SaverReceiver needs the shell's DUMP).
set -euo pipefail
cd "$(dirname "$0")/.."
PY="${PY:-optimize/venv/bin/python}"
simple() {   # $1 extras; «الوضع البسيط» lives in the home app
  local out
  out=$("$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SIMPLE $1" | tr -d '\r' | sed -n 's/.*data="\(.*\)".*/\1/p') || out=""
  [ -n "$out" ] || { echo "!! saver.sh: no answer from the TV's home app (it is not installed, or older than 4.4)" >&2; return 1; }
  echo "$out"
  [[ "$out" != error:* ]]
}
send() {   # $1 action, $2 extras; prints the receiver's answer (the "data" of am broadcast); exit 1 on "error:" or when there is no answer
  local raw out
  raw=$("$PY" -I optimize/tv.py "am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.$1 ${2:-}" | tr -d '\r') || raw=""
  # no «data=» at all = the receiver never ran (app missing, another signature, just updated): that is not «done»
  if ! grep -q 'data=' <<< "$raw"; then
    if [ "$1" = UPDATE ]; then   # the download can still be running: no answer yet is not «not installed»
      echo "!! saver.sh: no answer to the update (it may still be downloading): wait a minute, then optimize/saver.sh show says the version; if it did not change, run the same command again." >&2
      return 1
    fi
    echo "!! saver.sh: no answer from the TV's screensaver app (it is not installed, was just updated, or the connection dropped), so nothing is known to have changed. Run optimize/install.sh saver, then the same command again." >&2
    return 1
  fi
  out=$(sed -n '/data="/,$p' <<< "$raw" | sed '1s/.*data="//; $s/"$//')
  echo "$out"
  [[ "$out" != error:* ]]
}
OURS=sa.urtv.screensaver/.ScreenDream
BACKUP="${SAVER_BACKUP:-optimize/run/backup.txt}"   # optimize/backup.sh's copy of the TV as it came
active() {   # one line: which screensaver the TV uses now
  local out comp en
  out=$(printf '%s\n' "settings get secure screensaver_components" "settings get secure screensaver_enabled" \
    | "$PY" -I optimize/tv.py --batch | tr -d '\r' | grep -v '^\$ ' || true)
  comp=$(sed -n 1p <<< "$out"); en=$(sed -n 2p <<< "$out"); comp="${comp%%,*}"
  if [ "$en" = 0 ]; then echo "screensaver now: off (the TV's screensaver switch is off)"
  elif [ -z "$comp" ] || [ "$comp" = null ]; then echo "screensaver now: the TV's own default"
  elif [[ "$comp" == sa.urtv.screensaver/* ]]; then echo "screensaver now: ours (شاشة تلفزيونك)"
  else echo "screensaver now: the TV's own, $comp"; fi
}
stock_dream() {   # a screensaver this TV lists besides ours: component, or nothing; returns 2 when the TV did not list its screensavers at all
  local raw list
  raw=$("$PY" -I optimize/tv.py "(cmd package query-services --brief -a android.service.dreams.DreamService || pm query-services --brief -a android.service.dreams.DreamService) 2> /dev/null" \
    | tr -d '\r' | sed 's/^[[:space:]]*//' | grep -E '^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+$' || true)   # the real output is indented under «Service #N:»
  # a TV that answered lists at least one screensaver (ours, if it is installed); an empty answer is «the TV did not say», not «it has none of its own»
  [ -n "$raw" ] || return 2
  list=$(grep -v '^sa\.urtv\.' <<< "$raw" || true)
  { grep -iE 'backdrop|dream|ambient|photo' <<< "$list" || true; echo "$list"; } | grep -m1 . || true
}
keeper() {   # 4.4 (R-475): the home's screensaver keeper: «the person chose ours» on or off (an older home or none: nothing to tell)
  "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SAVER_KEEP --es mode $1" > /dev/null 2>&1 || true
}
quote() {  # one shell-safe argument for the TV's shell
  case "$1" in *"'"*) echo "no apostrophes please: $1" >&2; exit 1 ;; esac
  printf "'%s'" "$1"
}
# One extra for a SET: the value quoted FIRST, so an apostrophe stops the command. (Inside "$(quote ...)" in the middle of a
# word the failure was lost and an empty value was sent.)
set1() {   # $1 the extra's name, $2 its value
  local v
  v=$(quote "$2") || exit 1
  send SET "--es $1 $v"
}
case "${1:-}" in
  show)   rc=0; send GET || rc=$?; active; exit "$rc" ;;   # the version line stays first
  on)
    "$PY" -I optimize/tv.py "pm list packages sa.urtv.screensaver" | tr -d '\r' | grep -x 'package:sa.urtv.screensaver' > /dev/null \
      || { echo "!! Our screensaver is not installed on this TV: optimize/install.sh saver"; exit 1; }
    printf '%s\n' "settings put secure screensaver_enabled 1" "settings put secure screensaver_components $OURS" \
      "settings put secure screensaver_default_component $OURS" | "$PY" -I optimize/tv.py --batch > /dev/null
    keeper on
    active ;;
  off)
    keeper off   # first: the keeper must not put ours back as it goes
    prev=; enabled=
    if [ -f "$BACKUP" ]; then   # what the TV had before setup: components, enabled, screen_off_timeout (backup.sh)
      vals=$(tr -d '\r' < "$BACKUP" | awk '/^== /{s=($2=="screensaver")} s&&!/^==/{print}')
      prev=$(sed -n 1p <<< "$vals"); enabled=$(sed -n 2p <<< "$vals")
    fi
    prev="${prev%%,*}"
    case "$prev" in ""|null|sa.urtv.screensaver/*) prev= ;; esac   # none then, or a backup taken with ours already set
    if [ -n "$prev" ]; then why="the one from before setup"; else
      why="a stock one"; prev=$(stock_dream) || {
        echo "!! saver.sh off: the TV did not list its screensavers, so nothing was changed. Run the same command again."; exit 1; }
    fi
    if [ -n "$prev" ] && [[ "$prev" =~ ^[A-Za-z0-9_.]+/[A-Za-z0-9_.\$]+$ ]]; then
      [ -f "$BACKUP" ] || enabled=1   # no backup at all: the stock screensaver is switched on, as before
      case "$enabled" in 0|1) ;; "") ;; *) enabled=1 ;; esac   # a backup whose line is empty (it could not read it): the switch is left as it is
      {
        [ -z "$enabled" ] || echo "settings put secure screensaver_enabled $enabled"
        echo "settings put secure screensaver_components '$prev'"
        echo "settings delete secure screensaver_default_component"
      } | "$PY" -I optimize/tv.py --batch > /dev/null
      echo "Ours is off ($why is back). It stays installed: optimize/saver.sh on turns it on again."
    else
      printf '%s\n' "settings put secure screensaver_enabled 0" "settings delete secure screensaver_components" \
        "settings delete secure screensaver_default_component" | "$PY" -I optimize/tv.py --batch > /dev/null
      echo "Ours is off, and this TV lists no screensaver of its own, so screensavers are off. It stays installed: optimize/saver.sh on turns it on again."
    fi
    active ;;
  cities) send CITIES ;;
  update) send UPDATE ;;
  city)
    [ $# -eq 2 ] || [ $# -eq 4 ] || [ $# -eq 5 ] || [ $# -eq 6 ] || { echo "usage: optimize/saver.sh city NAME [LAT LON [TIMEZONE [COUNTRY]]]"; exit 1; }
    v=$(quote "$2") || exit 1
    extra="--es city $v"
    if [ $# -ge 4 ]; then
      v=$(quote "$3") || exit 1; w=$(quote "$4") || exit 1
      extra="$extra --es lat $v --es lon $w"
    fi
    if [ $# -ge 5 ]; then v=$(quote "$5") || exit 1; extra="$extra --es tz $v"; fi
    if [ $# -eq 6 ]; then v=$(quote "$6") || exit 1; extra="$extra --es country $v"; fi
    send SET "$extra" ;;
  teams)
    shift
    [ $# -gt 0 ] || { echo "usage: optimize/saver.sh teams ID:EnglishName ... | none"; exit 1; }
    if [ $# -eq 1 ] && { [ "$1" = none ] || [ -z "$1" ]; }; then   # no team at all: an empty list (the app keeps it empty)
      set1 teams ""; exit $?
    fi
    [ "$1" != none ] || { echo "usage: optimize/saver.sh teams none   (alone: it clears the followed teams)"; exit 1; }
    cap=40   # 4.4 the ceiling (FollowLimit): 40, unless the person raised it (teamcap 80, or 0 = none; R-472); say here which are left out
    if [ $# -gt 40 ]; then cap=$(send GET 2> /dev/null | sed -n 's/^teamcap: *//p' || true); case "$cap" in 80|0) ;; *) cap=40 ;; esac; fi
    if [ "$cap" != 0 ] && [ $# -gt "$cap" ]; then
      echo "At most $cap teams can be followed (optimize/saver.sh teamcap raises it). Kept: ${*:1:$cap}"
      echo "Left out (${#} given): ${*:$((cap + 1))}"
      set -- "${@:1:$cap}"
    fi
    set1 teams "$(IFS=,; echo "$*")" ;;
  card)     [ "${2:-}" = nextprayer ] && { echo "!! nextprayer is a home-screen card only (the screensaver's bottom-right panel already shows the next prayer): optimize/saver.sh home-card nextprayer"; exit 1; }
            set1 panel "${2:?usage: optimize/saver.sh card prayers}" ;;
  card2)    [ "${2:-}" = nextprayer ] && { echo "!! nextprayer is a home-screen card only (the screensaver's bottom-right panel already shows the next prayer): pick another card2, or card2 none"; exit 1; }
            set1 panel2 "${2:?usage: optimize/saver.sh card2 hourly | none   (shown beside the small clock: optimize/saver.sh clocksize small)}" ;;
  home-card)set1 home_panel "${2?usage: optimize/saver.sh home-card verse,hourly,year | none}" ;;
  greetingname) set1 greetingname "${2:?usage: optimize/saver.sh greetingname NAME|off   (the name after the greeting on the home, at most 30 letters)}" ;;
  greeting) set1 greeting "${2:?usage: optimize/saver.sh greeting on|off}" ;;
  listenpill) set1 listenpill "${2:?usage: optimize/saver.sh listenpill on|off}" ;;
  updatebell) set1 updatebell "${2:?usage: optimize/saver.sh updatebell on|off}" ;;
  watchnext) set1 watchnext "${2:?usage: optimize/saver.sh watchnext on|off}" ;;
  homerows) set1 homerows "${2:?usage: optimize/saver.sh homerows on|off}" ;;
  pillshidden) set1 pillshidden "${2:?usage: optimize/saver.sh pillshidden markets,matches,center,phone,inputs | none}" ;;
  homephotos) set1 homephotos "${2:?usage: optimize/saver.sh homephotos same|own}" ;;
  homepacks) set1 homepacks "${2:?usage: optimize/saver.sh homepacks nature,sea | none   (pack ids: docs/PHOTO-PACKS.md; a pack is downloaded on the TV)}" ;;
  matchapp) set1 matchapp "${2:?usage: optimize/saver.sh matchapp auto|none|<package>}" ;;
  accent) set1 accent "${2:?usage: optimize/saver.sh accent default|amber|gold|green|teal|sky|violet|rose|coral}" ;;
  baropacity) set1 baropacity "${2:?usage: optimize/saver.sh baropacity 30..100}" ;;
  walldim) set1 walldim "${2:?usage: optimize/saver.sh walldim 0..90}" ;;
  focusstyle) set1 focusstyle "${2:?usage: optimize/saver.sh focusstyle solid|frame|glow}" ;;
  looksync) set1 looksync "${2:?usage: optimize/saver.sh looksync on|off}" ;;
  surface) set1 surface "${2:?usage: optimize/saver.sh surface quick|cards|tray 30..100 look|glass|graphite}:${3:?usage: optimize/saver.sh surface quick|cards|tray 30..100 look|glass|graphite}:${4:?usage: optimize/saver.sh surface quick|cards|tray 30..100 look|glass|graphite}" ;;
  albummode) case "${2:-}" in seconds|ten|minute) set1 albummode "$2" ;; *) echo "usage: optimize/saver.sh albummode seconds|ten|minute"; exit 1 ;; esac ;;
  glow) case "${2:-}" in off|light|on) set1 glow "$2" ;; *) echo "usage: optimize/saver.sh glow off|light|on"; exit 1 ;; esac ;;
  cardglass) case "${2:-}" in dark|clear|liquid|look) set1 cardglass "$2" ;; *) echo "usage: optimize/saver.sh cardglass dark|clear|liquid|look"; exit 1 ;; esac ;;
  kahf) case "${2:-}" in on|off) set1 kahf "$2" ;; *) echo "usage: optimize/saver.sh kahf on|off"; exit 1 ;; esac ;;
  sit) case "${2:-}" in near|usual|far|farther) set1 sit "$2" ;; *) echo "usage: optimize/saver.sh sit near|usual|far|farther"; exit 1 ;; esac ;;
  iconlook) case "${2:-}" in own|calm) set1 iconlook "$2" ;; *) echo "usage: optimize/saver.sh iconlook own|calm"; exit 1 ;; esac ;;
  photoplace) case "${2:-}" in on|off) set1 photoplace "$2" ;; *) echo "usage: optimize/saver.sh photoplace on|off"; exit 1 ;; esac ;;
  cleartext) case "${2:-}" in on|off) set1 cleartext "$2" ;; *) echo "usage: optimize/saver.sh cleartext on|off"; exit 1 ;; esac ;;
  albumtitle) case "${2:-}" in on|off) set1 albumtitle "$2" ;; *) echo "usage: optimize/saver.sh albumtitle on|off"; exit 1 ;; esac ;;
  albumfit) case "${2:-}" in fit|fill) set1 albumfit "$2" ;; *) echo "usage: optimize/saver.sh albumfit fit|fill"; exit 1 ;; esac ;;
  albumsize) case "${2:-}" in normal|tall) set1 albumsize "$2" ;; *) echo "usage: optimize/saver.sh albumsize normal|tall"; exit 1 ;; esac ;;
  albumdate) set1 albumdate "${2:?usage: optimize/saver.sh albumdate on|off}" ;;
  homeours) set1 homeours "${2:?usage: optimize/saver.sh homeours on|off}" ;;
  homemine) set1 homemine "${2:?usage: optimize/saver.sh homemine same|mix|only|off}" ;;
  appearance) set1 appearance "${2:?usage: optimize/saver.sh appearance dark|light|auto}" ;;
  look) set1 look "${2:?usage: optimize/saver.sh look glass|graphite|navy|clean|sand}" ;;
  homelayout) set1 homelayout "${2:?usage: optimize/saver.sh homelayout classic|couch|football}" ;;
  preset)     set1 preset "${2:?usage: optimize/saver.sh preset tv|couch|clean|family|sport|calm|couch-prayers|clean-icons|sport-night|tv-glass}" ;;
  couch)      set1 couch "${2:?usage: optimize/saver.sh couch on|off}" ;;
  lookback)   set1 lookback restore ;;
  lookpanel)  set1 lookpanel open ;;
  appsalign) set1 appsalign "${2:?usage: optimize/saver.sh appsalign center|right|left}" ;;   # 4.4 beta 2 «محاذاة التطبيقات» (center by default)
  settingsstyle) set1 settingsstyle "${2:?usage: optimize/saver.sh settingsstyle buttons|couch|tvos}" ;;   # 4.4 beta 2 «شكل شاشة الإعدادات» (buttons by default)
  lookpanelrow) set1 lookpanelrow "${2:?usage: optimize/saver.sh lookpanelrow on|off}" ;;   # «لوحة المظهر على الرئيسية» (off by default)
  lookundo)   set1 lookundo "${2:?usage: optimize/saver.sh lookundo on|off}" ;;   # «زر رجّع الشكل السابق» (off by default)
  smoothlook) set1 smoothlook "${2:?usage: optimize/saver.sh smoothlook on|off}" ;;   # «تبديل الشكل بدون وميض» (off by default)   # 4.5 «المظهر على الرئيسية»: the panel over the home (the looks and parts shown before they are kept)   # 4.5 «رجّع الشكل السابق»: the look before the last change, put back whole (again: the other way)
  background) set1 background "${2:?usage: optimize/saver.sh background photos|scenes}" ;;
  clock)      set1 clock "${2:?usage: optimize/saver.sh clock plain|glass}" ;;
  appsstyle)  set1 appsstyle "${2:?usage: optimize/saver.sh appsstyle tiles|banners|icons|glass}" ;;
  glasssize)  case "${2:-}" in 50|60|70|80|90|100|110|120|130|140|150) set1 glasssize "$2" ;; *) echo "usage: optimize/saver.sh glasssize 50..150 (steps of 10; 100 the default)"; exit 1 ;; esac ;;
  glassrows)  case "${2:-}" in 1|2|3) set1 glassrows "$2" ;; *) echo "usage: optimize/saver.sh glassrows 1|2|3"; exit 1 ;; esac ;;
  scenepacks) set1 scenepacks "${2:?usage: optimize/saver.sh scenepacks saudi|couch|saudi,couch}" ;;
  scenestay)  set1 scenestay "${2:?usage: optimize/saver.sh scenestay 10|20|60|300}" ;;
  scenetime)  set1 scenetime "${2:?usage: optimize/saver.sh scenetime on|off}" ;;
  sceneweather) set1 sceneweather "${2:?usage: optimize/saver.sh sceneweather on|off}" ;;
  adhanbar) set1 adhanbar "${2:?usage: optimize/saver.sh adhanbar on|off}" ;;
  iftar)    set1 iftar "${2:?usage: optimize/saver.sh iftar off|5|10|15|20|30}" ;;   # 4.5 «رمضان في البيت» (off by default)
  cannon)   set1 cannon "${2:?usage: optimize/saver.sh cannon on|off}" ;;
  suhoor)   set1 suhoor "${2:?usage: optimize/saver.sh suhoor off|15|30|45|60}" ;;
  taraweeh) set1 taraweeh "${2:?usage: optimize/saver.sh taraweeh isha|HH:MM}" ;;
  adhanlead) set1 adhanlead "${2:?usage: optimize/saver.sh adhanlead 10|15}" ;;
  updatechannel) ch="${2:?usage: optimize/saver.sh updatechannel beta|latest|next   (stable is another word for latest; next is testing only)}"; [ "$ch" != stable ] || ch=latest; set1 updatechannel "$ch" ;;
  reciter-fav)
    op="${2:?usage: optimize/saver.sh reciter-fav add|remove <reciter id>}"; id="${3:?usage: optimize/saver.sh reciter-fav add|remove <reciter id>}"
    case "$op" in add|remove) ;; *) echo "usage: optimize/saver.sh reciter-fav add|remove <reciter id>" >&2; exit 2 ;; esac
    case "$id" in *[!A-Za-z0-9_-]*|"") echo "!! a reciter id is letters, digits, - and _ (optimize/music.sh reciters lists them)" >&2; exit 2 ;; esac
    out=$("$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.RECITER_FAV --es op $op --es id $id" | tr -d '\r') || out=""
    case "$out" in *'data="saved'*) echo "reciter-fav $op $id: saved" ;; *error:*) echo "!! $(printf '%s\n' "$out" | sed -n 's/.*data="\(error:[^"]*\)".*/\1/p' | sed -n 1p)"; exit 1 ;; *) echo "!! the home app did not answer (is it installed and up to date?)"; exit 1 ;; esac ;;
  overlay) case "${2:-}" in   # 4.4 GitHub #42 (R-473): the app declares no such permission (R-473 follow-up, F134), so this appop is not kept across a power cut
      allow) "$PY" -I optimize/tv.py "appops set sa.urtv.screensaver SYSTEM_ALERT_WINDOW allow" > /dev/null || exit 1
             "$PY" -I optimize/tv.py "appops get sa.urtv.screensaver SYSTEM_ALERT_WINDOW" | tr -d '\r' ;;
      ""|status) "$PY" -I optimize/tv.py "appops get sa.urtv.screensaver SYSTEM_ALERT_WINDOW" | tr -d '\r' ;;
      *) echo "usage: optimize/saver.sh overlay [allow]   (only on a TV whose screensaver flashes and closes, GitHub #42)"; exit 1 ;;
    esac ;;
  teamcap) case "${2:-}" in   # 4.4 the owner (R-472) «حد الفرق»
      40) set1 teamcap 40 ;;
      80|0) echo "Many teams can slow the TV down («كثرة الفرق ممكن تبطّئ التلفزيون»): raise it only when the person asked, after telling them."; set1 teamcap "$2" ;;
      *) echo "usage: optimize/saver.sh teamcap 40|80|0   (40 the default; 0 = no limit)"; exit 1 ;;
    esac ;;
  matchestoday) case "${2:-}" in on|off) set1 matchestoday "$2" ;; *) echo "usage: optimize/saver.sh matchestoday on|off"; exit 1 ;; esac ;;
  pagesdark) set1 pagesdark "${2:?usage: optimize/saver.sh pagesdark on|off}" ;;
  favbar)    set1 favbar "${2:?usage: optimize/saver.sh favbar 5|6|7|8|9|10|all}" ;;
  yearstrip)set1 yearstrip "${2:?usage: optimize/saver.sh yearstrip on|off}" ;;
  sunrise)  set1 sunrise "${2:?usage: optimize/saver.sh sunrise on|off}" ;;
  prayerbar)set1 prayerbar "${2:?usage: optimize/saver.sh prayerbar on|off}" ;;
  wxmore)   set1 wxmore "${2:?usage: optimize/saver.sh wxmore on|off}" ;;
  months)   set1 months "${2:?usage: optimize/saver.sh months default|levant}" ;;
  occasion) set1 occasion "${2:?usage: optimize/saver.sh occasion on|off}" ;;
  ayah)     set1 ayah "${2:?usage: optimize/saver.sh ayah on|off}" ;;
  nightpics) set1 nightpics "${2:?usage: optimize/saver.sh nightpics on|off}" ;;
  nightdim) set1 nightdim "${2:?usage: optimize/saver.sh nightdim on|off}" ;;
  taskspill) set1 taskspill "${2:?usage: optimize/saver.sh taskspill on|off}" ;;
  backtwice) set1 backtwice "${2:?usage: optimize/saver.sh backtwice on|off}" ;;
  homepass) set1 homepass "${2:?usage: optimize/saver.sh homepass on|off}" ;;
  fbhide)   set1 fbhide "${2:?usage: optimize/saver.sh fbhide on|off}" ;;
  kickoff)  set1 kickoff "${2:?usage: optimize/saver.sh kickoff on|off|silent|whistle}" ;;
  kickoffgoal) set1 kickoffgoal "${2:?usage: optimize/saver.sh kickoffgoal on|off}" ;;
  kickoffend) set1 kickoffend "${2:?usage: optimize/saver.sh kickoffend on|off}" ;;
  kickoffover) set1 kickoffover "${2:?usage: optimize/saver.sh kickoffover on|off}" ;;
  datenum)  set1 datenum "${2:?usage: optimize/saver.sh datenum on|off}" ;;
  hijri)    set1 hijriline "${2:?usage: optimize/saver.sh hijri on|off}" ;;   # GitHub #15: off = the Gregorian date alone
  searchpill) set1 searchpill "${2:?usage: optimize/saver.sh searchpill on|off}" ;;
  verse)    set1 verse "${2:?usage: optimize/saver.sh verse day|3|10}" ;;
  versekind) case "${2:-}" in both|verse|hadith) set1 versekind "$2" ;; *) echo "usage: optimize/saver.sh versekind both|verse|hadith"; exit 1 ;; esac ;;
  seconds)  case "${2:-}" in on|off) set1 seconds "$2" ;; *) echo "usage: optimize/saver.sh seconds on|off"; exit 1 ;; esac ;;
  backexit) case "${2:-}" in press|hold|three) set1 backexit "$2" ;; *) echo "usage: optimize/saver.sh backexit press|hold|three"; exit 1 ;; esac ;;
  genres)   set1 genres "${2-}" ;;
  # no value at all is a question, not a change: it used to clear them (`""` still means none)
  leagues)  [ $# -ge 2 ] || { echo "usage: optimize/saver.sh leagues 'دوري روشن السعودي' ('' = none; optimize/saver.sh show lists the ones set)"; exit 1; }
            set1 leagues "$2" ;;
  events)   [ $# -ge 2 ] || { echo "usage: optimize/saver.sh events f1,ufc,boxing ('' = none)"; exit 1; }
            set1 events "$2" ;;
  langs)    [ $# -ge 2 ] || { echo "usage: optimize/saver.sh langs Arabic,English"; exit 1; }
            set1 langs "$2" ;;
  minrating)set1 minrating "${2:?usage: optimize/saver.sh minrating 7}" ;;
  photos)   set1 photos "${2:?usage: optimize/saver.sh photos 30s|1|5|10|15|30|60 (minutes; 30s = every 30 seconds)}" ;;
  cardstyle)set1 cardstyle "${2:?usage: optimize/saver.sh cardstyle current|dark1|glass1|dark3|glass3|boxes}" ;;
  matchbig) case "${2:-}" in on|off) set1 matchbig "$2" ;; *) echo "usage: optimize/saver.sh matchbig on|off"; exit 1 ;; esac ;;
  duaadhan) case "${2:-}" in on|off) set1 duaadhan "$2" ;; *) echo "usage: optimize/saver.sh duaadhan on|off"; exit 1 ;; esac ;;
  nightline) case "${2:-}" in off|mid|third) set1 nightline "$2" ;; *) echo "usage: optimize/saver.sh nightline off|mid|third"; exit 1 ;; esac ;;
  goldcard) case "${2:-}" in off|with|only) set1 goldcard "$2" ;; *) echo "usage: optimize/saver.sh goldcard off|with|only"; exit 1 ;; esac ;;
  formstyle)set1 formstyle "${2:?usage: optimize/saver.sh formstyle dots|boxes|boxes-letters}" ;;
  cardsize)set1 cardsize "${2:?usage: optimize/saver.sh cardsize s|m|l}" ;;
  cardcorner)set1 cardcorner "${2:?usage: optimize/saver.sh cardcorner style|sharp|soft|round}" ;;
  cards-place) set1 cards_place "${2:?usage: optimize/saver.sh cards-place row|one|side|none}" ;;
  room)     case "${2:-} ${3:-}" in
              "cards shown"|"cards hidden"|"clock tall"|"clock natural"|"bar wide"|"bar fit"|"glass dark"|"glass clear"|"glass liquid"|"icons wide"|"icons square") set1 "room_$2" "$3" ;;
              "reset ") set1 room_reset on ;;
              *) echo "usage: optimize/saver.sh room cards shown|hidden, clock tall|natural, bar wide|fit, glass dark|clear|liquid, icons wide|square, or reset"; exit 1 ;; esac ;;
  sidecards)set1 sidecards "${2:?usage: optimize/saver.sh sidecards off|a|b}" ;;
  start)    case "${2:-}" in
              clean|simple) [ $# -eq 2 ] || { echo "usage: optimize/saver.sh start clean|full|couch|prayer|sport|kids|simple|same"; exit 1; }
                            simple "--es mode on" || exit 1; set1 start same > /dev/null ;;   # «الوضع البسيط» is the home's; and the first screen is not shown again
              *) set1 start "${2:?usage: optimize/saver.sh start clean|full|couch|prayer|sport|kids|simple|same}" ;;
            esac ;;
  simple)   # 4.4 «الوضع البسيط»: the home's switch (DockReceiver checks every word before it writes)
    case "${2:-}:$#" in
      on:2|off:2|status:2) simple "--es mode $2" ;;
      apps:3) case "$3" in 3|5|7) simple "--es mode status --es apps $3" ;; *) echo "usage: optimize/saver.sh simple apps 3|5|7"; exit 1 ;; esac ;;
      extras:3) [[ "$3" =~ ^[a-z,]+$ ]] || { echo "usage: optimize/saver.sh simple extras weather,match,scenes|none"; exit 1; }
                simple "--es mode status --es extras $3" ;;
      prayer:3|prayer:4) case "$3:${4:-center}" in none:center|line:center|card:center|card:below|card:opposite) simple "--es mode status --es prayer $3${4:+ --es place $4}" ;;
                         *) echo "usage: optimize/saver.sh simple prayer none|line|card [center|below|opposite]"; exit 1 ;; esac ;;
      ticks:3) [[ "$3" =~ ^[a-z,]+$ ]] || { echo "usage: optimize/saver.sh simple ticks wifi,greeting,settings|none"; exit 1; }
               simple "--es mode status --es ticks $3" ;;
      look:3) case "$3" in new|own) simple "--es mode status --es look $3" ;; *) echo "usage: optimize/saver.sh simple look new|own"; exit 1 ;; esac ;;
      *) echo "usage: optimize/saver.sh simple on|off|status | extras weather,match,scenes|none | apps 3|5|7 | prayer none|line|card [center|below|opposite] | ticks wifi,greeting,settings|none | look new|own"; exit 1 ;;
    esac ;;
  part)     set1 part "${2:?usage: optimize/saver.sh part prayer|tilawah|matches|markets|weather|cards|saver|games|tasks|duas off|on}:${3:?usage: optimize/saver.sh part ID off|on}" ;;
  design)   set1 design "${2:?usage: optimize/saver.sh design info|clean|big|frame|dayline}" ;;
  bar)      set1 bar "${2:?usage: optimize/saver.sh bar none|prayers|slot|weather}" ;;
  barat)    set1 barat "${2:?usage: optimize/saver.sh barat bottom|clock}" ;;
  wx)       set1 wx "${2:?usage: optimize/saver.sh wx auto|usual|clock|corner|off}" ;;
  markets)  case "${2:?usage: optimize/saver.sh markets tasi,gold,btc | off | on}" in
              off|on) set1 mkbar "$2" ;;
              *) set1 markets "$2" && set1 mkbar on > /dev/null ;;   # choosing markets shows the line
            esac ;;
  clockface) case "${2:-}" in digits|hands) set1 clockface "$2" ;; *) echo "usage: optimize/saver.sh clockface digits|hands"; exit 1 ;; esac ;;
  clocksize)set1 clocksize "${2:?usage: optimize/saver.sh clocksize large|medium|small}" ;;
  stkchg)   set1 stkchg "${2:?usage: optimize/saver.sh stkchg pct|amount}" ;;
  mkstyle)  set1 mkstyle "${2:?usage: optimize/saver.sh mkstyle prices}" ;;
  stocks-page) set1 stocks_page "${2:?usage: optimize/saver.sh stocks-page line,companies|line|companies|none}" ;;
  stocks)
    shift
    [ $# -gt 0 ] || { echo "usage: optimize/saver.sh stocks 2222 1120 AAPL"; exit 1; }
    set1 stocks "$(IFS=,; echo "$*")" ;;
  slot)     set1 slot "${2:?usage: optimize/saver.sh slot fasting}" ;;
  countdown)
    [ $# -ge 2 ] && [ $# -le 3 ] || { echo "usage: optimize/saver.sh countdown 2026-12-01 'name' | school | clear | more salary,citizen,school"; exit 1; }
    if [ "$2" = more ]; then set1 cdmore "${3:?usage: optimize/saver.sh countdown more salary,citizen,school (salary-25 = the 25th) | none}"
    else
      v=$(quote "$2") || exit 1
      extra="--es countdown $v"
      if [ $# -eq 3 ]; then v=$(quote "$3") || exit 1; extra="$extra --es cdname $v"; fi
      send SET "$extra"
    fi ;;
  national) set1 national "${2:?usage: optimize/saver.sh national auto|off}" ;;
  digits)   set1 digits "${2:?usage: optimize/saver.sh digits hindi|latin}" ;;
  hijrioffset)
    [[ "${2:-}" =~ ^[+-]?[012]$ ]] || { echo "usage: optimize/saver.sh hijrioffset -2|-1|0|+1|+2   (days; 0 = Umm al-Qura as it is)"; exit 1; }
    v=$(quote "$2") || exit 1
    send SET "--es hijrioffset $v" ;;   # the offset moves what is shown, never a prayer time: no adhan alarm to set again
  lite)     case "${2:-}" in auto|on|off) set1 lite "$2" ;; *) echo "usage: optimize/saver.sh lite auto|on|off"; exit 1 ;; esac ;;
  ramtier)  case "${2:-}" in low|mid|normal|auto) set1 ramtier "$2" ;; *) echo "usage: optimize/saver.sh ramtier low|mid|normal|auto"; exit 1 ;; esac ;;
  clock24)  case "${2:-}" in on|off) set1 clock24 "$2" ;; *) echo "usage: optimize/saver.sh clock24 on|off"; exit 1 ;; esac ;;
  lang)     case "${2:-}" in ar|en) set1 lang "$2" ;; *) echo "usage: optimize/saver.sh lang ar|en"; exit 1 ;; esac ;;
  idle)
    # the app may change the TV's timer only if the owner allowed it; the shell always may
    min="${2:?usage: optimize/saver.sh idle 1|2|5|10|15|30 (minutes; 6 at least on a Google TV)}"
    v=$(quote "$min") || exit 1   # an apostrophe stops it first, as every value
    case "$min" in 1|2|5|6|10|15|30) ;; *) echo "error: idle is one of 1 2 5 10 15 30 (6 on a Google TV)"; exit 1 ;; esac
    # 4.4 (R-474): Google TV ignores a delay under 6 minutes (the screensaver never starts): raised to 6 there, said here
    gtv=no
    if "$PY" -I optimize/tv.py "pm list packages com.google.android.apps.tv.launcherx" | tr -d '\r' | grep -x 'package:com.google.android.apps.tv.launcherx' > /dev/null; then gtv=yes; fi
    if [ "$gtv" = yes ] && [ "$min" -lt 6 ]; then echo "Google TV: the least delay this TV keeps is 6 minutes («أقل وقت في هالتلفزيون ٦ دقايق»); set to 6."; min=6; fi
    [ "$gtv" = yes ] || [ "$min" != 6 ] || { echo "error: idle is one of 1 2 5 10 15 30"; exit 1; }
    v=$(quote "$min") || exit 1
    out=$(send SET "--es idle $v") || true
    case "$out" in
      "error: idle not allowed"*)
        "$PY" -I optimize/tv.py "settings put system screen_off_timeout $((min * 60000))"
        send SET "--es idlekept $v" >/dev/null || true   # R-400: the app keeps it, to put it back if the firmware resets it to «never» at boot
        echo "idle: $min (set from the shell)" ;;
      error:*) echo "$out"; exit 1 ;;
      *) echo "$out" ;;
    esac ;;
  tasks)
    case "${2:-}" in
      list)  send TASKS "--es op list" ;;
      clear) send TASKS "--es op clear" ;;
      add)   [ $# -ge 3 ] || { echo "usage: optimize/saver.sh tasks add 'نص' [--at 'YYYY-MM-DD HH:MM' [--before 0|10|30|60] [--repeat daily|weekly] [--sound on] [--where saver|home]]"; exit 1; }
             text=$(quote "$3") || exit 1   # refuse before anything is sent
             extra=""; shift 3
             while [ $# -gt 0 ]; do
               [ $# -ge 2 ] || { echo "usage: optimize/saver.sh tasks add 'نص' --at 'YYYY-MM-DD HH:MM' [--before 30] [--repeat daily|weekly] [--sound on] [--where saver|home]   ($1 needs a value)"; exit 1; }
               case "$1" in
                 --at)     [[ "$2" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}[\ T][0-9]{2}:[0-9]{2}$ ]] || { echo "usage: --at 'YYYY-MM-DD HH:MM' (the TV's city time, e.g. '2026-11-05 17:00')"; exit 1; }
                           extra="$extra --es at $(quote "$2")" ;;
                 --before) [[ "$2" =~ ^(0|10|30|60)$ ]] || { echo "usage: --before 0, 10, 30 or 60 (minutes)"; exit 1; }
                           extra="$extra --ei before $2" ;;
                 --repeat) [[ "$2" =~ ^(no|daily|weekly)$ ]] || { echo "usage: --repeat no, daily or weekly"; exit 1; }
                           extra="$extra --es repeat $2" ;;
                 --sound)  [[ "$2" =~ ^(on|off)$ ]] || { echo "usage: --sound on or off"; exit 1; }
                           extra="$extra --es sound $2" ;;
                 --where)  [[ "$2" =~ ^(saver|home|both)$ ]] || { echo "usage: --where saver, home or both"; exit 1; }
                           extra="$extra --es where $2" ;;
                 *) echo "usage: optimize/saver.sh tasks add 'نص' [--at ... --before ... --repeat ... --sound ... --where ...]   (unknown: $1)"; exit 1 ;;
               esac
               shift 2
             done
             [[ "$extra" == *"--es at "* || -z "$extra" ]] || { echo "usage: --before, --repeat, --sound and --where need --at 'YYYY-MM-DD HH:MM'"; exit 1; }
             send TASKS "--es op add --es text $text$extra" || exit 1
             # the home's alarm for the next reminder follows the tasks (the receiver ignores it when there is none)
             [ -z "$extra" ] || "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.ReminderReceiver -a sa.urtv.home.REMINDER_RESCHEDULE" > /dev/null 2>&1 || true ;;
      done|del)
             [[ "${3:-}" =~ ^[0-9]+$ ]] || { echo "usage: optimize/saver.sh tasks $2 N   (N from 'tasks list')"; exit 1; }
             send TASKS "--es op $2 --ei n $3" ;;
      *) echo "usage: optimize/saver.sh tasks list | add 'نص' | done N | del N | clear"; exit 1 ;;
    esac ;;
  prayermethod)
    shift
    case "${1:-}" in
      jafari|gulf|auto|4|3|5|9|10|16|100|23|21|19|18|101|13|1|20|17|11|2|12|14|15) [ $# -eq 1 ] || { echo "usage: optimize/saver.sh prayermethod jafari|gulf|auto|NUMBER"; exit 1; } ;;
      *) echo "usage: optimize/saver.sh prayermethod jafari|gulf|auto|NUMBER   (auto = the city's country's own method; the numbers are at the top of this file)"; exit 1 ;;
    esac
    rc=0; send SET "--es prayermethod $1" || rc=$?
    # the home app's adhan alarm was set for the old times: set it again now (no launcher, no harm)
    [ "$rc" != 0 ] || "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_RESCHEDULE" > /dev/null 2>&1 || true
    exit "$rc" ;;
  asr)
    case "${2:-}" in standard|hanafi) ;; *) echo "usage: optimize/saver.sh asr standard|hanafi"; exit 1 ;; esac
    rc=0; send SET "--es asr $2" || rc=$?
    [ "$rc" != 0 ] || "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_RESCHEDULE" > /dev/null 2>&1 || true   # as after prayermethod
    exit "$rc" ;;
  prayeradj)
    shift
    [ $# -gt 0 ] || { echo "usage: optimize/saver.sh prayeradj on|off | fajr +2 | maghrib -1 …   (fajr dhuhr asr maghrib isha; minutes -20..20)"; exit 1; }
    case "$1" in
      on|off) [ $# -eq 1 ] || { echo "usage: optimize/saver.sh prayeradj on|off"; exit 1; }
              extra="--es prayeradj $1" ;;
      *) extra=
         while [ $# -gt 0 ]; do
           [ $# -ge 2 ] || { echo "usage: optimize/saver.sh prayeradj fajr +2 maghrib -1 …   (each prayer, then its minutes)"; exit 1; }
           case "$1" in
             fajr|الفجر) key=fajr ;; dhuhr|الظهر) key=dhuhr ;; asr|العصر) key=asr ;; maghrib|المغرب) key=maghrib ;; isha|العشاء) key=isha ;;
             *) echo "error: $1 is not a prayer: fajr dhuhr asr maghrib isha"; exit 1 ;;
           esac
           v=$(quote "$2") || exit 1
           extra="$extra --es adj_$key $v"
           shift 2
         done ;;
    esac
    rc=0; send SET "${extra# }" || rc=$?
    # the home app's adhan alarm was set for the old minutes: set it again now (no launcher, no harm)
    [ "$rc" != 0 ] || "$PY" -I optimize/tv.py "am broadcast -n sa.urtv.home/.tilawah.MusicReceiver -a sa.urtv.home.ADHAN_RESCHEDULE" > /dev/null 2>&1 || true
    exit "$rc" ;;
  export|import) SAVER_CALLER_DIR="${OLDPWD:-}" "$PY" -I optimize/settings_move.py "$@" ;;   # the logic is in Python: validated before anything is sent
  find-team) shift; "$PY" -I optimize/find-team.py "$@" ;;   # Arabic or English name
  *) sed -n '2,/^# Only ADB/p' "$0"; exit 1 ;;
esac
