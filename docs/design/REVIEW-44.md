# UrTV 4.4: design review (football, games, تلاوة, markets, the home, the theme, the parts)

Base: `work/44-beta4` at 8de65f4. Read on 1 December 2026, the day before 4.4 ships (Wed 2 Dec). Reviewer: the product-design session.
Nothing in the apps was changed. Fixes go through the supervisor.

**Sources.** The code on this branch. The football pages rendered offline in Chromium (`dist/tv.html#matchpage=1`, with the same fixtures
as `tests/league_table.test.mjs` and `tests/club_page.test.mjs`), light and dark, at 1080p and 720p. The owner's TV shots on
`work/tester-report` (`tester/44rc2rest`, `tester/looks`, `tester/games`, `tester/owner-notes`, `tester/beta4`), and the tester's own
`tester/GAMES-REVIEW.md` (build 629). The browser renders use IBM Plex Sans Arabic in place of Thmanyah, which is private, so the letter shapes
differ from the TV but the sizes, colours and layout do not. Native screens (games, تلاوة, markets, the chooser) were not run on a device; for
them the evidence is the code and the TV shots. The theme session's branch (`work/theme-family`) was not on the remote, so its direction is
judged from the brief and from that session's test lines.

Shots are in [`review-44/`](review-44/). The same review in Arabic for a phone: https://claude.ai/artifact/U191WjB1jRUebeFajuCP6g

---

## 1. Verdict in one paragraph

The sections are individually careful, and in places very good: تلاوة's sunset glass, the games' paper look with an automatic night, the full
league table. As a family they are not yet one product. There are **four theme switches** (the home's «المظهر» dark/light/auto, the games'
own night with three palettes, «صفحات الأسهم والمباريات داكنة» for two pages, تلاوة's theme attributes) and **five focus styles**. Moving
everything to one theme is right. Moving everything to **light by default the night before release** is not. It changes every existing
TV's look on update, against AGENTS.md's «defaults unchanged». It makes focus effectively invisible on the league table (1.22:1). It also lands
on native screens whose colours assume a dark background: about 150 translucent-white literals in 45 files. The right answer is one theme
system with one setting, **«الإضاءة: تلقائي / فاتح / داكن»**. «تلقائي» (light from sunrise to Maghrib, dark after) is the default for new
TVs, and existing TVs keep what they have. The home and the games already have this logic.

---

## 2. Findings, ranked

Severity: **Blocker**: must be settled before 4.4 ships. **Should**: next build or 4.5. **Nice**: polish.
"TV" means the shot is from the owner's TV; "render" means my browser render of this branch.

### Blockers (only for 4.4, and all three come from the light-default change)

**B1. Light by default changes every existing TV on update.**
Today the home is dark unless the person chose otherwise (`Look.mode`, `android/launcher/.../home/Look.java:15`: anything unset is
`DARK`), and the stocks and matches pages are dark by default (`ConfigSnapshot.java:53`, `pagesDark = true`; `SaverReceiver.java:51` «on, the
default»). A new default read from an unset preference flips every TV that never touched the setting, which is most of them, the morning after
the update. AGENTS.md: «defaults unchanged unless it is a bug».
*Fix:* the new default applies to fresh installs only. The app already tells them apart: `MainActivity` passes `welcome = !fresh` to the
chooser, and `startSeen()` exists. At the first 4.4 start on an updated TV, write the look it has now as an explicit value, so nothing moves. If the owner
wants existing TVs to try light, offer it once as a choice, the way the «ابدأ بـ» welcome already works with the focus on «خلّه مثل ما هو».

**B2. In light, focus on the league table cannot be seen.** (render: `01-league-light.jpg`, `02-league-light-focus-crop.jpg`)
`.mpt li.f` (`src/template.html:901`) is a 1.2 % scale, a soft shadow and a pale green fill, «never an outline (the owner's rule)». Measured on
the render: the focused row against a plain row is **1.22:1**, and against the person's own club row (`li.mine`) **1.04:1**, so the focus and
«my club» look the same. Dark is 1.92:1, which is weak but findable. WCAG 2.2's focus appearance asks for 3:1 against what is next to it. From 3 m with a
remote, a row you cannot find is a row you cannot press. The same table is on the club page («في الترتيب»).
*Fix:* keep the fill and add what the match rows above it already have (`04-matches-light.jpg`): a solid ring in the focus green, or a
6 px bar at the row's start edge. Then give «mine» a different signal (bold name and a small mark), not a second tint. This needs the
owner's OK on the «no outline» rule (question Q2).

**B3. Native screens drawn for dark, reached by the light look.**
`AllAppsActivity.java:244-247`: the focused app's frame is 90 % white (`0xE6FFFFFF`) on a panel that is 55 % white in the light look
(`:87`), so in light the focus on «كل التطبيقات» is white on white. `StartActivity.java:110,129,218,221` («ابدأ بـ», the first screen a new
TV sees): tiles and rows are `0x14FFFFFF` (8 % white) at rest, and the page takes the home's look (`GlassSource.page`), so in light the rows
have no visible box and only the focused one shows. In all, 151 translucent-white literals in 45 files (59 in the screensaver app, 92 in the
home), among them `DuaCard`, `MessageActivity`, `QuizActivity`, `IconEditorActivity` and `SetupProgressView`.
*Fix:* before light ships as anyone's default, every activity must take its colours from the look (`look.focus`, `look.box`, `look.line`), and
each one needs a light screenshot test. If `work/theme-family` already covers these files, check them by name; I could not see that branch.

### Should

**S1. Four theme switches, five focus styles.** Home: `Look` (dark/light/auto by the sun). Games: `GameLook.of` (paper by day, NIGHTS A/B/C
by «وضع ليلي» or the sun). Markets and matches: `pagesDark`. تلاوة: `Ui.theme`. Focus is a scale and shadow (league table, chooser tiles,
`StartActivity.java:128`), a green ring and fill (match rows), a filled light button or a thin orange ring on an already-orange option (games,
tester: «hard to see from 3 m»), or a gold outline (تلاوة). *Fix:* one token set (surface, box, line, ink, sub, accent, focus, onFocus, live,
up, down) and one focus rule everywhere: **the fill plus a ring of at least 3 px in the focus colour, at least 3:1 against both neighbours**.
The theme family's same box sizes are the right start; add the focus rule to it.

**S2. Green does four jobs on «المباريات».** (render: `04-matches-light.jpg`) The focus ring, the followed club's name, the live minute
(«الدقيقة ٧١») and the selected tab are all the same green, so a live game in a followed club's row has no colour of its own. *Fix:* live gets its own
token and a word, a red dot with «مباشر» before the minute. Followed clubs get weight, not colour.

**S3. The channel is the smallest thing on the row.** «ثمانية» is 18 px grey at the row's far end (measured at 1920×1080), under the 24 px floor,
and it answers the second question after «متى؟», which is «وين أشوفها؟». *Fix:* 24 px or more, in ink, next to the time.

**S4. The same league twice in one list.** «دوري روشن ☆» (a pinned league: OK opens its table, `template.html:5436`, `6114`) sits above
«فرقك» and «دوري روشن ٦» (today's games of the league). The only difference is a small star. *Fix:* call the pinned one «جدول دوري روشن», or
put the pins in their own group, «الدوريات».

**S5. Two different league tables depending on the data.** (TV: `07-tv-league-fallback.jpg`) On the owner's TV (rc2) the table is five
rows of «١. الهلال · ٣٣ نقطة» with a side box «جدول الترتيب ٥» that repeats the tab. That is the TheSportsDB fallback (`template.html:5479`).
With the archive file it is the full 13-column table (`01-league-light.jpg`). The person cannot tell which one they got or why. *Fix:* the
fallback says one quiet line («الجدول المختصر، التفاصيل غير متاحة الآن»), and the side box that repeats the active tab goes.

**S6. Form as red and green dots by default.** (`01`, `03`) The «آخر خمس مباريات» default is `dots` (`template.html:1392`). Red against green is
the worst pair for the 6 to 8 % of men with red-green colour blindness, and the dots are about 14 px. `boxes-letters` (ف ت خ) already exists.
*Fix:* make it the default for new TVs.

**S7. Club page: actions sit in the tab row; names are cut.** (TV: `08-tv-club-page.jpg`) The tabs are «النادي، المباريات، النتائج،
المواجهات، **تابع كاشيوا ريسول**، **صفحة كونغ آن هانوي**». Two of the six are actions, not places. The last-five tiles cut names («جونبوك هي...»),
and «تبدأ بعد الظهر بساعة و٥ دقائق» reads as one hour after Dhuhr. *Fix:* put «تابع» as a button under the title and «صفحة الخصم» on the next-game
card, wrap names to two lines, and write «بعد ساعة و٥ دقائق».

**S8. The couch home: the control pill covers the first card; the date loses its space.** (TV, rc2, 1 Dec: `09-tv-couch-overlap.jpg`)
The phone/sliders pill overlaps the top of «الصلاة القادمة» by about 15 px, and the date reads «١ ديسمبر٢٠٢٦». *Fix:* start the card column
below the pill's bottom plus the standard gap, and fix the date separator. This is probably bidi: the Latin-digit year next to Arabic text needs a space or an
isolate.

**S9. The sport look: the card title runs into the date.** (TV, 19 Nov: `10-tv-sport-overlap.jpg`) «المباريات القادمة» is drawn over
«الخميس ٩ جمادى الآخرة… ١٩ نوفمبر ٢٠٢٦» and the «م» of the clock. rc2 fixed a related «tall header» case (081bd13); check this one on rc2.

**S10. Games: the remote-only promise is broken by half the list.** (TV: `11-tv-games-list.jpg`; tester table) Nine of the sixteen games
cannot start without phones (الأسرع, على جبيني, من كاتبها؟, أقرب رقم, واحد يكذب, اقرأ الإيموجي, اربط الكلمات, ليل القرية, ارسم وخمّن). In
«بدون جوالات» mode every tile still carries the same small badge, and you only find out at the room («ابدأ» greyed). *Fix:* in remote-only
mode, put those games last with «يحتاج جوالات» on the tile in words, and keep the badge only on the ones that need phones.

**S11. Games: the setup page.** (TV: `13-tv-game-setup.jpg`; tester) «ابدأ» takes two presses (the first opens the names), «اللعب بالجوالات»
and «الصوت» are below the fold with only a ▼, the selected option and the focused option are both orange (focus is a thin ring), the hive letters are
dark on dark, and the Arabic Wordle accepts non-words. *Fix:* one OK on «ابدأ» starts the game; selected = filled, focused = filled + ring
(S1); fit the rows into 720p or move «ابدأ» to the top; raise the hive's letter contrast to 4.5:1.

**S12. Games header: the mode line runs into the three buttons.** (TV, owner note: `12-tv-games-header.jpg`) «كل واحد بجواله، والريموت
للمضيف» overlaps «عرض: بالجوالات / ألوان الليل / وضع ليلي». The shot is from build 413, so check it on rc2 with the long mode line and large text.

**S13. The phone page ignores «أجزاء UrTV».** `assets/phone/index.html:199,257-263,414` always shows «الأذان لكل صلاة», the adhan switches
and «تلاوة وأذان». Nothing under `home/phone/` reads the parts. With «المواقيت والأذان» off, the phone still offers «الأذان في أوقات
الصلاة»; turning it on does nothing, because `AdhanReceiver` returns early while the part is off. A setting that looks on but never fires is the worst
kind. *Fix:* the phone reads the same `off=` the home reads, and hides those rows or shows «الجزء متوقف، شغّله من الشكل».

**S14. A part that is off disappears from the settings search, and so does the way back.** `Parts.visible` drops the rows of parts that are
off (`Parts.java:104`). After «نظيف», someone who searches «الأذان» finds nothing. *Fix:* one result instead of none: «الأذان: في جزء
«المواقيت والأذان»، متوقف. شغّله». OK on it opens «أجزاء UrTV» on that part.

**S15. «كامل: وش تبي فيه؟» says «شيل الصح» but draws no ticks.** `StartActivity.java:159-188`: a part's state is only «(متوقف)» after its
name and 60 % opacity. *Fix:* draw a box with a tick (as in mockup 02), and keep the word «متوقف».

**S16. «للصغار» says «والباقي مقفول» before anything is locked.** `StartActivity.java:151-154` applies the start (`prefs.applyStart`), then
opens «الرقابة الأبوية». Back from there leaves the parts changed and no PIN, so nothing is locked. *Fix:* apply «للصغار» only when a PIN is set,
or change the line to «تحط رمزًا بعدها عشان يتقفل».

**S17. Two parts both claim the adhan.** «المواقيت والأذان» and «تلاوة وأذان» (`Parts.java:20-21`); «مصلّي» says «المواقيت والأذان وتلاوة
وأذان». Turning «تلاوة وأذان» off does not stop the adhan, but its name says it would. *Fix:* call the part and the pill «تلاوة».

**S18. The parts are tied to settings rows by their visible label** (`Parts.ROWS`). `tests/parts_test.py` checks that every listed label exists,
but not the reverse: a new row in a part's section that nobody adds to `ROWS` stays visible when the part is off. A wording change also breaks the
link without warning. *Fix:* tie rows to stable keys, and add a test that every row in the matches, markets, prayer, تلاوة, games, tasks and duas
sections is either in `ROWS` or on a short allow-list.

**S19. «كامل»'s list has no scroll.** `drawFull` puts ten rows, a title, a line and «كمّل» in a plain `LinearLayout` with a weight spacer.
At 720p (density 1.33, about 540 dp tall) with large text, «كمّل» can fall off the screen, and Back throws the choices away. Mockup 08 only checked
the four-tile page. *Fix:* a `ScrollView` and «كمّل» pinned, or three columns; add a 720p large-text check.

**S20. The phone page in light «whatever the phone is set to».** The theme session's phone tests assert light on a phone set to dark. A
phone at 11 pm in a dark room is the case where forcing light hurts most. *Fix:* follow `prefers-color-scheme` unless the person used the page's
own switch.

### Nice

- **N1.** تلاوة's player shows «0:36 / 0:04» in Latin digits (`tilawah/Ui.java:108-113`, `Locale.US`) while every other number in the app is
  ١٢٣ (`14-tilawah-player.jpg`). Run it through `Ui.num`/`DigitsText`.
- **N2.** تلاوة's key line («يمين/يسار بين الأقسام · OK اختيار · رجوع للواجهة») is about 14 px and uses «OK». Use the words the games'
  key bar uses («اختيار»), at 20 px or more.
- **N3.** League table: the movement column shows «–» on every unchanged row. Show nothing; keep ▲/▼ only.
- **N4.** League and club pages repeat the active tab's name as a heading under the tabs («جدول الترتيب» twice). Drop the heading.
- **N5.** The quick card's help line («أعلى وأسفل: النادي الذي فوقه وتحته، رجوع: الجدول») is small and long. Replace it with «▲▼ الأندية · رجوع».
- **N6.** The football page's TheSportsDB credit is 14 px; fine as a credit, but put «قبل دقيقة» in ink, because it tells you whether a score is fresh.

### What is good and should stay

- تلاوة's look (`15-tilawah-reciters.jpg`): calm, one accent (gold), a clear outline focus, made for night. It is the best-themed section.
- The games' **paper by day, night after sunset** (`GameLook.of`). It is the right model, and it already exists.
- The full league table: zones from the file, real form, the club window on the club page, quick card on OK. Well structured.
- «أجزاء UrTV» keeps settings when a part is off and never uninstalls; «خلّه مثل ما هو» on Back and on update; the screensaver hand-off to
  the TV's own. These are the right instincts.

---

## 3. The theme question

**Options considered.** (a) One light theme for everything, dark by a switch: the theme session's direction. (b) A theme per section in
the settings. (c) All dark. (d) **One theme system, one setting with «تلقائي» by the sun.**

**Recommendation: (d).**

1. **One system, not per-section settings.** Per-section themes multiply the settings (ten parts × three choices) for a choice nobody makes
   per section. They also make the hand-off between sections jarring: the home in dark, OK on the matches card, a white page. One set of
   tokens, one box size, one focus rule. The theme family is right about that.
2. **One setting: «الإضاءة»: تلقائي / فاتح / داكن.** «تلقائي» is light from sunrise to Maghrib in the TV's city and dark after. The home's
   `Look.light(AUTO…)` and the games' `GamePrefs.nightNow` already compute this from the prayer times. Use one function for all.
3. **Default: «تلقائي» for new TVs; existing TVs keep what they see** (B1).
4. **The games' three night palettes** stay as a sub-choice under «الإضاءة» («ألوان الليل»), not as a second switch.

**Where forced light would hurt:**

- **تلاوة and the adhan.** Fajr, Isha and the hours after are when they are used most, often in a dark room. A cream screen there is a
  lightbox on the wall. Recommendation: they go dark after Maghrib with «تلقائي», like everything else. The adhan's full screen and the
  black-screen mode stay dark always.
- **Live football.** Saudi league games mostly kick off after Maghrib or Isha (19:00 to 22:00), so dark is the right look then. «تلقائي» gives it
  for free; forced light gives a white table at 10 pm.
- **Games nights.** Family games are evening play. The games' own night look exists because the tester and the owner saw this; forcing light
  undoes it.
- **Charts.** Up/down green and red, and the price line, must reach 3:1 on both grounds. `MarketChart`'s fill is the line colour at 22 % to 3 %
  alpha, which holds on both grounds. The axis labels and grid need checking in light.

**For 4.4 tomorrow:** ship the theme family's tokens and box sizes, but with these defaults: **new TVs «تلقائي», updated TVs unchanged.** If
«تلقائي» across all apps cannot be tested by Wednesday, ship **dark as the default with light as a choice**, and move «تلقائي» to 4.5. Do not ship
light-for-everyone with B2 and B3 open.

---

## 4. Downloader, «ابدأ بـ», «أجزاء UrTV»: risk list

How it works today: Downloader installs one app (`urtv-home.apk`, code 9378345). «إعداد تلفزيوني» downloads the screensaver and the optional
apps (TV Bro and SmartTube ticked; «إضافات تلفزيونك»; the doctor while `doctor.json` says on). The first time the home shows, it opens «ابدأ بـ»
(StartActivity). Its choices turn **parts** off and on (`Parts.java`). Parts hide things; nothing is uninstalled.

| # | Question | Finding | Risk |
|---|---|---|---|
| R1 | Can anything become unreachable? | «أجزاء UrTV» and «ابدأ من جديد» are in «الإعدادات ← الشكل». They belong to no part, so they always show, and «شاشة التوقف» off hides only its own section. The control centre hides only the games, screensaver and adhan tiles. | Low. But see R2. |
| R2 | Can a person remove something and lose the way back? | The search no longer finds a part's rows (S14), and the phone page still shows them as if on (S13). | **Should** |
| R3 | Do settings show options for parts that are off, or not installed? | TV settings: no (tested by `parts_test.py`). Phone page: yes (S13). Optional apps (extras, player, doctor): not verified on a TV without them. | Should |
| R4 | Messy with many parts? | Ten parts in two columns. «كامل»'s list has no scroll (S19). The names overlap («تلاوة وأذان» vs «المواقيت والأذان», S17). | Should |
| R5 | Weak TVs | Parts reach the page as `&off=`, so an off part's cards and fetches do not run. The chooser decodes eight small JPGs off the UI thread. | OK |
| R6 | On update | `partsOff` empty = everything on; the welcome chooser shows once with focus on «خلّه مثل ما هو»; Back = «خلّه». Not OK: the **theme** default change (B1). | **Blocker (theme)** |
| R7 | On a reset | `optimize/reset.sh` removes our apps and their data; a new install shows «ابدأ بـ» again with focus on «كامل» (F147). | OK |
| R8 | A part fails to install | The screensaver missing: the home offers `InstallSaverActivity`. An optional app failing: the setup shows a ✕ line with the reason. The parts are code that is already installed, so they cannot fail to install. | OK |
| R9 | «للصغار» | It applies before a PIN exists (S16). | Should |
| R10 | Keys tied to labels | A renamed or new row escapes its part (S18). | Should |

---

## 5. Questions for the owner (each with my recommendation)

1. **Default look in 4.4.** Light for everyone, «تلقائي» for new TVs with existing ones unchanged, or dark with light as a choice?
   *Recommend:* «تلقائي» for new TVs, existing unchanged. If that can't be tested by Wednesday, dark default with light as a choice, and «تلقائي» in 4.5.
2. **The «no outline» focus rule.** May focus be the fill plus a 3 px ring (or a start-edge bar) in the focus colour?
   *Recommend:* yes, everywhere. Without it, light cannot ship (B2).
3. **تلاوة and the adhan at night.** Always dark after Maghrib, whatever the setting? *Recommend:* yes for the adhan screen and the player; the
   lists follow «تلقائي».
4. **A theme per section in the settings?** *Recommend:* no. One «الإضاءة» with three choices; the games' night colours stay as a sub-choice.
5. **The phone page.** Follow the phone's own dark mode? *Recommend:* yes, unless the person pressed the page's switch.
6. **Live games.** A red dot and «مباشر» before the minute, with green kept for focus only? *Recommend:* yes.
7. **Games that need phones, in «بدون جوالات» mode.** Hide them, or show them last with «يحتاج جوالات»? *Recommend:* last, with the words.
8. **«للصغار» without a PIN.** Apply anyway, or wait for the PIN? *Recommend:* wait; until then nothing changes.
9. **«آخر خمس مباريات».** Default to the boxes with ف ت خ instead of the coloured dots? *Recommend:* yes, for new TVs.
10. **Club page tabs.** Move «تابع» and «صفحة الخصم» out of the tab row? *Recommend:* yes, as buttons.

---

## 6. Method notes

- Renders: `dist/tv.html` built with `python3 src/build.py`, opened in Playwright's Chromium with the network routed to fixtures (18 clubs,
  zones, form, two live games, a followed club with six results and three fixtures), `Asia/Riyadh`, clock fixed at 4 Nov 2026 19:30.
  Contrast was measured on the PNG pixels (WCAG relative luminance); font sizes from `getComputedStyle` on every visible text node.
- Counts of colour literals: `grep -E '0x[0-9A-F]{2}FFFFFF'` without `0xFFFFFFFF` over the two apps' Java sources.
- Not done: a native run on a TV or emulator (games, تلاوة, markets, chooser), a 4K check, and the light build of `work/theme-family`.
