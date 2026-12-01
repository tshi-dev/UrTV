# UrTV design direction (4.5)

The owner's ask after reading REVIEW-44: «by design I meant deep». This is the direction for UrTV as a product: who it is, how it is
organised, what each section becomes. Mockups are in [`direction/`](direction/) (1920×1080; the source HTML in `direction/src`, one
token file `ds.css`), with three rendered again at 720p with the large font. The owner's Arabic page (the same content, Arabic first):
https://claude.ai/artifact/NbY2WkSsw6jJ7SD4JqwaK8

Docs and mockups only. Nothing here ships until it is built and passes `tests/run.sh`.

**The owner's answers (1 Dec), which this builds on.** Dark by default: a good dark, not too dark, the same everywhere, always. No automatic
or night rules, and no per-section themes. Live games get a red dot and «مباشر». «آخر خمس» uses the letters ف ت خ by default. Club-page actions
become buttons. The focus treatment is ours to choose.

---

## 1. The idea

**UrTV is the TV that keeps a Gulf home's time.** Every launcher shows apps; Apple TV and Google TV also show what to watch. None of them
knows that the day turns on five prayers, that the Hilal game starts after Isha, or that تلاوة plays at Fajr. UrTV already knows all of
this, in prayer times, kick-off alerts, the adhan, and «يُتلى الآن». What it lacks is a face that says so. Today it borrows faces instead:
a «tvOS» preset, a «glass» look, five card styles, seven presets.

Four things make UrTV look like UrTV, and only UrTV:

1. **«ليل»: one soft, warm dark.** The warm charcoal the games already chose for their night, lifted one step. It is a living room, not a server room.
2. **Thmanyah.** A Saudi type family. The app already ships it, and no other TV interface uses it. It is the voice.
3. **One accent: dusk gold.** The gold of تلاوة's sunset, the best-looking section today. Gold is the only accent; green and red mean
   something (fine/up/win, live/down/loss) and are never decoration.
4. **The prayer line («خط الصلوات»).** The day drawn as its six times, with the next one in gold and a mark for now. It is the one recurring
   graphic: on the home, on the match-day page (with the prayer that falls in a game), and in تلاوة («تتوقف للأذان: المغرب بعد ٢٣ دقيقة»).

Everything else should be quiet.

---

## 2. Visual identity

### Colour: «ليل» (`direction/src/ds.css`, board `direction/00-identity.jpg`)

| Token | Arabic | Hex | Use | On «ليل» |
|---|---|---|---|---|
| `night` | ليل | `#1E1C19` | the background of every screen | |
| `surface` | سطح | `#272420` | rows, cards, panels | |
| `raised` | مرتفع | `#312D28` | a quiet button; «your club»'s row | |
| `line` | خط | `#45403A` | dividers only, never a box outline | |
| `ink` | حبر | `#F3EEE4` | text, and the focus | 14.7:1 |
| `sub` | ثانوي | `#BDB4A5` | second lines | 8.3:1 |
| `faint` | باهت | `#948B7C` | what is past; large text only | 5.1:1 |
| `gold` | ذهبي | `#E2B262` | the one accent: the next prayer, the current tab, a progress bar | 8.7:1 |
| `green` | أخضر | `#74C996` | fine, win, up | 8.5:1 |
| `red` | أحمر | `#F2735F` | live, loss, down, a problem | 6.0:1 |

- «ليل» is about 2× the luminance of `#121212` and close to the games' night A (`#1C1A17`, `GameLook.java:36`). That is the owner's «not too dark».
- Every text colour passes 4.5:1 on `surface` and `raised`. The exception is `faint` on `raised` (4.1:1), which is why `faint` is large text only.
- A light set exists for the person who switches («فاتح»): paper `#EFE9DD`, card `#FBF8F2`, ink `#1E1B16`, sub `#5B5347`, gold `#8A5A0E`,
  green `#1B6F44`, red `#B3261E`. All pass 4.5:1. It is a choice, not a default, and nothing switches by itself.

### Type: Thmanyah, seven sizes

| Role | px at 1080 | dp (density 2) | Weight |
|---|---|---|---|
| Clock | 168 | 84 | Display Bold |
| Page title | 60 | 30 | Display Bold |
| Section title | 42 | 21 | Bold |
| Row name / card title | 34 | 17 | Medium |
| Body | 30 | 15 | Regular |
| Second line | 26 | 13 | Regular, `sub` |
| Smallest | 24 | 12 | Regular, `sub` |

- **Nothing under 24 px at 1080.** Today's football page has 18 px (the channel) and 14 px (the credit), and تلاوة's key line is about 14 px.
- **At the large font (×1.3), show fewer things, never smaller text.** See `01-home-a-720-large.jpg` (two «now» cards, no date line) and
  `03-football-a-720-large.jpg` (two games, five table rows).
- Arabic line height 1.45 for running text, 1.1 for display; digits tabular.

### Numbers (a new rule found while drawing)

- **Never «·» next to Arabic-Indic digits.** At 10 ft «·» looks like «٠», so «٢–٤ فرق · ١٥ د» reads as a number. Use «،» or space. The app
  uses «·» widely today (the tilawah key line, card subtitles).
- **«٫» and «٬» need a test in Thmanyah at 10 ft.** In the stand-in font, «٢٥٫٨٠» reads «٢٥ر٨٠». If Thmanyah does the same, the markets should
  default to Latin digits for prices (question Q5).
- A sign is part of its number: «+٢٢» is isolated left-to-right (`<bdi>`), or it renders as «٢٢+».

### Space and shape

- An 8 px step (8, 16, 24, 32, 48, 64, 96), and the 5 % safe area (96 px side, 54 px top and bottom at 1080).
- **Three radii, by the size of the object:** 12 (buttons, rows), 20 (cards, tiles), 32 (panels). Today the code has many more.
- No borders around boxes. Boxes are surfaces on the night; `line` only separates.

### Focus: «اللي عليه التركيز يضوي»

One rule replaces today's five:
- **A row, button, tab, table row or card fills with `ink`, and its text turns `night`.** This is the strongest signal a dark screen can give:
  11.8:1 against a raised box. It needs no ring, so it keeps the owner's earlier «no outline» instinct for rows.
- **A picture (an app banner, a photo) cannot be filled, so it gets a 4 px `ink` ring, 4 px out, a 5 % scale and a shadow.**
- A selected value that is not focused gets a gold ring (the game setup's chosen option, a chip), so «selected» and «focused» never look alike.
- **Focus starts on the current value** and is remembered per screen. Back always goes up one level and never asks.

### Motion

- Focus: 120 ms ease-out (fill and scale together). A page: 180 ms fade with an 8 px move from the reading side.
- Nothing loops. The live dot does not pulse; the word «مباشر» carries it.
- Weak TVs (`Ram.low`): no scale and no shadow, and the fill is instant. The fill alone is enough, which is why the rule is built on it.

### Icons

- One line family on a 24 grid: 2.5 stroke, round caps and joins, `ink`, filled only for a selected state. About 30 glyphs cover the product
  (the board shows eight). The football page's `fbGlyph` SVGs and the `ic_*` drawables move into this set.
- No emoji, no multicolour icons, no mosque or crescent clichés. App icons are the apps' own banners, never redrawn.

### Imagery

- **Photos belong to the home and the screensaver only** (the NEOM set, `photos/`, Unsplash licence): a landscape with the scrim token over it.
- **Pages where you work (tables, settings, the surah index, the markets) sit on plain «ليل».** تلاوة's listening page keeps its sunset,
  because there the picture is the mood.
- Club crests come from the data source or not at all: no placeholders and no letters (already the rule).

---

## 3. Information architecture

### What the home is for

**A glance and a launch.** Three questions, answered in that order without pressing anything: *what time is it in my day* (the clock and
the prayer line), *what is happening now* (at most three «now» cards), and *what do I want to open* (apps). Everything else is one press down.

```
الرئيسية
├─ glance: clock, Hijri + Gregorian date, weather, the prayer line         (no press)
├─ الحين: up to 3 cards, by urgency: live game of your team > adhan soon >
│         يُتلى الآن > market open > reminder                              (no press; OK opens it)
├─ apps: the favourites row (the person's order)                          (focus starts here)
└─ sections: المباريات، تلاوة، الألعاب، الأسواق، صوري، كل التطبيقات      (one press down)
   only the parts that are on; a part off leaves no hole
```

Two home options (`01-home-a.jpg`, `02-home-b.jpg`):
- **A, «الحين»:** the layout above. **Recommended.** It replaces the side cards, the card styles and most presets with one structure.
- **B, «المجلس»:** clock first. The prayer times as six columns, one «now» line, the apps as icons, the sections as a top bar. Calmer, but it
  shows less at once. It could be the one alternative layout (it replaces «كنبة»).

**Retire:** the «tvOS» preset and its name (it copies another company's product, and it is the opposite of an identity), «glass» and «sand»
as separate looks, and the five card styles. That leaves **two layouts (الحين / المجلس) × one look (ليل, or فاتح if chosen)**, down from
seven presets × five card styles × three looks.

### One press, two presses, buried

| Distance | What |
|---|---|
| 0 (glance) | time, date, weather, next prayer, live score of your team, «يُتلى الآن», TASI open/closed |
| 1 | your apps; a «now» card's page; each section |
| 2 | a league table, a club page, a game, a reciter or surah, a stock |
| Settings | everything that is set once: city, adhan voice, teams, watchlist, look |
| Buried on purpose | reset, beta channel, data sources, the report: under «التلفزيون والتحديث» |

### One model: the part

Today a part is a key in `Parts.ALL`. Its settings rows are tied by their visible labels (`Parts.ROWS`), the home and the screensaver read
`&off=`, and the phone page does not know parts exist. **Make the part the unit everything hangs on**, one registry with, for each part:
- its home section tile and its «now» card;
- its settings page (one page per part);
- its rows on the phone page;
- its background work (alarms, fetches);
- its place in the picker.

Then:
- **The picker in setup (after Downloader) and «الإعدادات ← أجزاء تلفزيونك» are the same screen** (`13-parts.jpg`): ticks, one line each,
  «كمّل» at the top so it never falls off at 720p (`13-parts-720-large.jpg`). «الساعة والتطبيقات والإعدادات» is shown as always there,
  so nobody fears losing the way back.
- **A part that is off stays in the settings list with «متوقف».** Its page opens, and its first row turns it on (`11-settings-a.jpg`).
  Nothing disappears from search: searching «الأذان» lands on the prayer page and its off switch.
- Suggested apps (SmartTube, TV Bro) are not parts. They come after the setup, as apps.

### Settings: by part, then general

Today: 10 sections, 195 entries, with matches and markets sharing a section and the parts hidden inside «الشكل».
Proposed (`11-settings-a.jpg` and `12-settings-b.jpg`):

```
الإعدادات
├─ ابحث
├─ أجزاء تلفزيونك:  الصلاة والأذان · تلاوة · المباريات · الأسواق · الألعاب · شاشة التوقف · صوري
│                    (each: first row = on/off, then its own rows; «متوقف» shown in the list)
└─ عام:              الشكل والإضاءة · المدينة واللغة · العائلة · التلفزيون والتحديث
```

- **A, a side list with the page beside it.** **Recommended:** two levels, both visible, and the part's own switch on top.
- **B, the parts as cards first, the search above them.** Friendlier the first time, slower the hundredth.
- Each section also opens its own settings from inside (the remote's menu key, or a long press on its title), so nobody has to go through the hub.

---

## 4. Sections

Each has two options. «Keep» lists what stays from today.

### المباريات (`03-football-a.jpg`, `04-football-b.jpg`)
- **A, «يوم المباراة»: recommended for the section's first page.** Your team's game is the hero: the score, a red dot and «مباشر» with the
  minute, then the channel, the stadium and **the prayer that falls in the game** («العصر ٢:٥٢، الشوط الثاني»). One primary action, «شاهد على
  ثمانية». Below it, today's other games; beside it, the league around your club.
- **B, «الجدول أولًا»: recommended for the «الجدول» tab.** The full table with zones as a start-edge bar plus a legend in words, ▲▼ movement
  only where it moved, form as ف ت خ boxes, your club on `raised` with a gold dot, and the focus as a lit row. Beside it, the round's games.
- Keep: the archive table, the club window, the quick card, the kick-off alert, the prayer-conflict hint (now promoted).
- Change: green stops meaning «followed»; the channel at 24 px or more; club actions become buttons; tabs are places only.

### الألعاب (`05-games-a.jpg`, `06-games-b.jpg`)
- **A, «رف الألعاب»: recommended.** A clear two-state switch («ريموت واحد / كل واحد بجواله»), then the games that need only the remote, then
  the ones that need phones (labelled in words and faded below the fold). Tiles: name, one line, players and time. No badge that means nothing.
- **B, «كم أنتم؟».** Three questions (how many, phones, children) and four suggestions. Good for a first visit, so offer it as the «كل
  الألعاب» companion, not as the front.
- Keep: the paper look for play screens is replaced by «ليل» (the owner: one dark everywhere). The games' three night palettes go.
- Change: one OK on «ابدأ» starts; selected = gold ring, focused = lit.

### تلاوة (`07-tilawah-a.jpg`, `08-tilawah-b.jpg`)
- **A, «يُتلى الآن»: recommended.** The sunset stays. The surah in display type, the reciter and riwaya, progress in Arabic-Indic digits,
  four controls including the sleep timer, and the adhan pause said in advance. Reciters below as name cards (no photos).
- **B, «الفهرس».** The surah index on plain «ليل»: number, name, verse count, Makki or Madani; chips for جزء عمّ, تبارك, the Friday surahs;
  type a number to jump. Use it as the «السور» tab.
- Keep: the look (it is where the identity's gold comes from), the radio, the adhan, «يُتلى الآن».

### الأسواق (`09-stocks-a.jpg`, `10-stocks-b.jpg`)
- **A, «السوق اليوم»: recommended as the first tab.** TASI as the hero: value, change in colour plus arrow, open or closed, «متأخرة ١٥
  دقيقة» said once. An intraday chart with its own scale, yesterday's close dashed, and the end point marked. Risers and fallers, and
  «قائمتي» beside it.
- **B, «قائمتي».** Eight cards with price, change and sparkline, and the portfolio's value **hidden by default** (a TV is in a majlis).
- Keep: the delayed-data honesty, no news until licensed, the portfolio lock.

### الإعدادات (`11-settings-a.jpg`, `12-settings-b.jpg`). See section 3.

---

## 5. Benchmark: where UrTV stands

| | Apple TV (tvOS) | Google TV | FLauncher (open source), Projectivy | UrTV today |
|---|---|---|---|---|
| Focus and motion | The best: the lifted, tilting tile; every screen the same | Good, Material | Simple scale | Five styles, some invisible in light |
| Content from apps | Top Shelf, «Up Next» | «For you» rows, with sponsored rows | None or little | «كمّل المشاهدة» row, off by default, needs a permission |
| Consistency | One system font, one icon grid | Good | Depends on the user | Seven presets, five card styles, three looks |
| Arabic and RTL | Good mirroring, system font | Mirrored, English-first content | Basic | **Arabic-first, Thmanyah, Hindi digits** |
| Local life | Nothing | Nothing | Nothing | **Prayers, adhan, تلاوة, Saudi league, Tadawul** |
| Family | Profiles | Kids profile | Nothing | **Games, parental PIN, kids mode** |
| Ads and privacy | No ads on the home | Ads | None | **No ads, no account** |

**Where UrTV is behind:** motion polish, one consistent face, and content from inside apps (what to resume).
**How to beat them without copying:**
- Own the one thing they cannot do: time. The prayer line and the prayer-aware «now» cards are something no global launcher will build.
- Be more opinionated than FLauncher and calmer than Google TV: two layouts and one look, nothing sponsored.
- Match Apple on focus by making it simple and strong (the lit fill) rather than physical (tilt), which also suits weak boxes.
- Fold «كمّل المشاهدة» (already in the code, as an optional row) into «الحين» as one card in 4.6, after the structure settles.

---

## 6. What can go into 4.4, and what is 4.5

**4.4 (tomorrow): small and safe, each behind its existing tests.**
1. Keep dark as the default (nothing to build: it is today's default). Do not ship the light flip.
2. Live: a red dot and «مباشر» before the minute on the matches page and the home's cards (template CSS and one word).
3. «آخر خمس»: default `boxes-letters` for new TVs (`formStyle` default).
4. League-table focus: the lit fill (`.mpt li.f`: `background: var(--fi)`, text `var(--fbg)`) or the same inset ring as `.mpg.f`. One rule.
5. The channel name at 24 px or more, in ink, on match rows.
6. The couch-home overlap (the control pill over the first card) and the missing space in «ديسمبر٢٠٢٦», if the fix is a margin and a separator.

**4.5: the direction.**
- The «ليل» tokens in one shared place for both apps and the web page, replacing the 151 hard-coded white-alpha colours.
- The focus rule everywhere; three radii; seven type sizes with the 24 px floor; the «·» rule.
- Home A, with the prayer line and «الحين»; retire «tvOS», «glass», «sand» and the card styles.
- Football A and B, Games A, تلاوة A with B as its tab, Markets A with B as its tab, Settings A.
- The part registry: one picker for setup and settings, the phone page by part, search that finds parts that are off.
- The club page's buttons.

---

## 7. Questions for the owner

1. **Home:** A «الحين» as the one home, with B «المجلس» as the only alternative layout? *Recommend:* yes.
2. **Retire the «tvOS» preset, «glass» and «sand» looks, and the five card styles?** *Recommend:* yes. They are why UrTV has no face of its own.
3. **The prayer line as the identity's recurring mark** (home, match day, تلاوة)? *Recommend:* yes.
4. **Games lose the paper look and the three night palettes for «ليل»**, as «one dark everywhere» implies? *Recommend:* yes.
5. **Prices in the markets: Arabic-Indic or Latin digits by default?** *Recommend:* test «٫» in Thmanyah on a TV first; if it reads like «ر»,
   use Latin digits for prices only.
6. **The portfolio value hidden by default on the TV?** *Recommend:* yes.
7. **Settings as «a page per part» (A)?** *Recommend:* yes, with the part's switch as the first row.
