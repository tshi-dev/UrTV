# Layout: the grid, the rhythm and the focus of the 10-foot screens

> The owner, 1 Dec 2026, with two shots of build 3.725 in light mode: they look like AI slop. [THEME.md](THEME.md) holds the colours, corners and
> box sizes, and the theme audit checked those. Nobody had checked the screens as a designer would: alignment, hierarchy, density, focus. This page
> is the rules THEME.md lacks. Every rule here is measured on the emulator by `.github/layout/measure.py` (the «Layout shots» workflow) or held by
> `tests/layout_grid_test.py` and `tests/frost_layout.test.mjs`. The shots and the critique of each are in [LAYOUT-QA.md](LAYOUT-QA.md).

The numbers are pixels of the 1920 × 1080 screen ("1080p px"). The home scales them with the screen's height (`FavBar.px`), the cards' page with
`--u` (one 1080p px in its own px, `#u=` from the launcher). They come from the conventions of the TV launchers people already know: Android TV's
5 % overscan-safe area and 48 dp side margins, Google TV's and tvOS's focus scale of about 1.05 to 1.1, and 10-foot legibility (text read from 3 m on
a 55" panel: about 22 px at 1080p is the floor for anything a person must read; under it a line is decoration).

> **«كنبة» has its own whole look since 22 December 2026: §10.** Where a line below speaks of «كنبة»'s side column, its strip or its clock, §10 replaces it.

## 1. One grid

| Rule | Value | In code |
|---|---|---|
| Safe area | 96 px each side, 54 top and bottom (5 %): nothing a person must see outside it | `FavBar.BOTTOM` |
| **The edge** | **x 122 and x 1798** (6.4 %): the safe area and 26 px to spare for a focus | `HomeGrid.EDGE` = `FavBar.SIDE` |
| Columns | 12 columns of 114 with gutters of 28 (12 × 114 + 11 × 28 = 1676, the dock's width) | `HomeGrid.COLS`, `COL`, `GUTTER` |
| A card | 3 columns: **398 px** wide | `HomeGrid.span(3)` |

**Every block starts on one left edge and ends on one right edge**, within 2 px: the buttons' panel and the greeting (the header), «كنبة»'s side
column, the strip of cards, the classic cards, the dock. The *panel's* edge is on the grid, not the buttons inside it (the panel is drawn 4 dp round
them: `PillBar`). A block is sized to its content; sharing an edge does not mean sharing a width (the buttons' panel is as wide as its two buttons).

In «كنبة» the side column is columns 1 to 3 (x 122 to 520) and the strip is columns 4 to 12 (x 548 to 1798): three slots of 398, the same width as
the side cards. Without the column the strip is the whole width (three slots of 540).

## 2. Vertical rhythm

| Between | Gap |
|---|---|
| cards in a column | **24** (`HomeGrid.GAP`) |
| rows (the buttons' panel and the column; the strip and the dock; the classic cards and the dock) | **32** (`HomeGrid.ROW_GAP`) |
| the big clock's digits and the strip | 32 (`CardBox.GAP_CLOCK`) |
| inside a card: its edge and its words | 24 at the sides, 20 above and below (`HomeGrid.PAD`) |

The strip used to end at the icons' row's top (y 782) while the tiles' tray starts at 760: it lay 6 px over the dock. A row now ends `ROW_GAP` above
the dock's *measured* top (`HomeGrid.aboveDock`).

**«كنبة»'s shelf.** The strip's cards and the side column's last card stand on **one line, 32 above the dock** (both pages align their cards to their
bottom). Cards are their content's height, so their tops differ; the shared bottom line is what makes them one row, the way apps stand on a shelf.
The column's cards keep 24 between them and grow upward from that line; the first card's top floats (never higher than 24 under the buttons' panel).
A card that does not fit whole, in the column or in the strip (a long verse at the 22 px floor), is left out, never cut through the shelf (`frostColumn`).

**The dock is centred** in «كنبة» (icons) and on the grid in the other ways (tiles). A row of icons on «كنبة» stands under the big clock, which is centred
on the screen's axis with the date over it: the row is part of that axis (the owner's 4.4 decision, «the row centred in every way»). Its band, the
dock block, spans the grid's edges 122 to 1798 (measured), so it shares the edges like every other block; only its icons sit in the middle of it.

## 3. Type for 3 m

| Role | Size (1080p px) | Ink |
|---|---|---|
| Card label («الصلاة القادمة») | 24, medium | the second ink (`sub`), never the accent, no rule beside it |
| Primary (the prayer and its time, the clubs, a ticker) | 30 to 44 | `text`; a name may take the accent |
| Secondary («بعد ٣٨ دقيقة»، «الإقامة ٥:٢٤ م»، «بعد يومين») | 24 | `sub` |
| Anything a person reads | **never under 22** | |

The page's shrink-to-fit (`fitCards`, the `--z` steps) still pages a long list, but a frosted card's rows have a floor of 22 (`max(22u, …)`): a
card shows fewer rows rather than smaller ones. Before this, the side cards' secondary lines were 11 to 13 px at 1080p (the side column's page used
`vw` of a 340 px view).

### The TV's large font

A user on 4.4 beta: «الخط كبير يضيع جزء من النص في المستطيل». Every card, row, button and tile fits its words **at the TV's font size 1.15 and
1.3**: no word cut, no «…» on a label, no line hidden; **the box grows instead** (a settings button's summary wraps to more lines). The cards'
page keeps its own sizes (the WebView's text zoom is 100); the native screens scale with the font. The shots run at 1.3 in both modes, and a
debug build logs any shown TextView whose text is cut (`LayoutProbe.clipped`, `SettingsActivity.probeClips`), which fails the run.

With the big clock, the date's stack (the date, the zone line, the prayer line) must fit between the buttons' panel (16 under it) and the digits
(12 over them, 24 when there is room), and keep 32 clear of the greeting's lines beside it. When the font is so large that it cannot, the stack is
drawn smaller as one block (never under 0.75, every word whole) rather than cutting or overlapping anything (`applyLift`, measured).

## 4. A card

One anatomy for every kind: **label, primary, secondary**. No hairline after the label (it was a gold rule running across the card), no corner
diamonds, no frame inside the edge: the card's edge is the only line.

**Material: frosted glass** (a user who compared us with Glassio and Projectivy; the owner's own «زجاجي» bar). Behind each card the launcher draws
`CardFrost`: the piece of the home's photo behind it from the backdrop blurred once (`GlassSource`, as the «زجاجي» bar: never a live blur, so a weak
TV pays nothing per frame), the cards' material over it, and a 1 px edge in its line colour. The page draws only the words (`html.frost`).

* Transparency and tint are **the settings that already exist** under «المظهر ← توحيد المظهر»: «شفافية الشريط» (30 to 100) sets how much of the
  material lies over the photo; with the switch off, «البطاقات» has its own strength and its fill (the look's own, white glass, charcoal), and the
  accent tints the focus. No new setting was added; the glass follows those in both modes.
* A weak TV («الوضع الخفيف») and a TV with no backdrop yet draw the material alone (flat), as the bar does.
* It costs nothing per frame (the perf review, work/44-perf-a): no `clipPath` (costly, and not anti-aliased on many TVs' GPUs). The backdrop is a
  `BitmapShader` under three `drawRoundRect` a card, drawn only when invalidated. It holds no bitmap of its own: GlassSource's one small blurred
  copy. Its poll stops while the home is behind an app, and the home's `onTrimMemory` lets the cards' pages and their glass go.
* Light: the light look's panel (white at 62 %) over the photo, dark ink. Dark: the soft dark's slate at 55 %, soft white ink.

### The stocks card

A card is sized to its content. **The stocks card is one slot** (one third of the strip, 398 px beside the side column), the same size as the other
cards, from the strip's start edge. It used to be the whole strip (1640 × 180) holding one ticker: the name floating in the middle, the price 1000 px
away from it, a sea of empty glass. One slot holds the label and up to three tickers, a line each: name, the day's line, price, change, on one
baseline. More than three tickers: the card is no longer a short list and takes the slots left (`frostSlots`), and still pages through the rest as before.

The alternative, a compact multi-ticker band across the strip, was rejected: with one or two tickers (the common case: the default list is one) it
is the same slab again, and it would make the stocks card the only card of a different size.

### The strip

The strip has three slots. A short list (`stocks` with up to three tickers, `tasks`, `nextprayer`, `nextmatch`, `matchday`, `livenow`) takes one;
the first card that is not one takes the slots left; nothing stretches one card across the screen (`frostSlots`). Empty slots at the end edge show
the photo: empty space is a place, not a gap to fill.

## 5. Focus

| Rule | Why |
|---|---|
| **The shape never changes on focus**: the same radius, the same box; focus is a fill and a scale (THEME.md §4) | a row that turns square when focused looks like a different control |
| **Nothing escapes its container**: a focused view, as drawn (scale included), stays inside its parent with at least 12 px to spare | the focused YouTube tile came within 9 px of the tray's edge, and its shadow was cut there: it read as breaking out |
| Scale **1.10** for the dock's tiles (`FavBar.FOCUS_SCALE`, `ZOOM_SCALE`; was 1.14), 1.02 for a settings row, 1.035 for a tvOS row | Google TV and tvOS: 1.05 to 1.1 |
| A card's focus is **one solid block** (R-1383): soft white with dark words, dark with white words on pale glass; 8 px larger than the card on every side (14 in the hand), never a line round it | the owner's rule: no outlines. The page cannot draw past its box, so the launcher lays the larger block behind it (`HomeCard.block`) |
| **A card hugs its content**: the same 24 px on all four sides, from its edge to its first and last line of words (or picture, or lit box), ±4 | the prayer and hours cards had 70 to 100 px of empty glass under their words (the owner: «Empty spots.»); measured on every card (`cardPads`, `UrTVLayout pad`) |
| **The label stays readable in both modes** | «يوتيوب» under the tray was white with a dark halo on the light veil; it is now the light's ink with a white halo |
| Motion: the dock's spring (damping 0.74, a slight bounce) with the soft lift and shadow (`Spring`, `GlowLook`); everything else `Motion.MS` on couch-tv's curve | the Apple TV feel a user asked for; a weak TV moves nothing |
| Every dock tile has an edge (1.5 px, `MainActivity.tileEdge`) | a white Netflix tile on the white dock had none |

The dock's icon size (the user's second idea) is «تطبيقات في الشريط» (5 to 10, or all) already; icon packs are 4.5 (noted, not done).

## 6. Empty space and edges

* A card is sized to its content; no one-item slab (§4).
* A list that goes on past the screen's edge **fades out** there (56 dp, the scroll view's own fading edge, top and bottom, only while there is more
  that way): never a row cut hard at the bottom edge (the settings, every style).
## 7. The big clock

* The big clock's digits follow **the picture behind them**, not the home's light: on a pale sky they are **solid deep ink** (#14161A with only a
  breath of the picture, no white sheen: `SceneClock.ink`); on a night sky an **opaque near-white frost** (the picture's colour at a quarter, three
  quarters white: `frost`). Both are opaque. Measured: the old night frost (72 % picture + 30 % white, see-through) 2.2 to 2.6:1, the dark ink over
  the night skyline in light mode 2.45:1, the frost 4.67:1.
* **The big clock's digits stand at least 3:1 against the photo behind them**, measured as the screen shows them: the debug build copies the
  window's pixels (PixelCopy) and compares the digits' own pixels (the clock's glyph mask) with the band of the picture 12 px round them, what the
  eye reads a glyph's edge against (`LayoutProbe.clockContrast`).
  The veil over the photo is what sank them (1.45:1 in light, 2.5:1 in dark, measured): while the big clock is on, the veil's middle band, where the
  digits stand, is thinned to 8 % (`Look.scrim`, `CLOCK_BAND`); the top and the bottom, where the words are, keep their veil.
* The date, the city's zone line and the prayer line over the big clock end **24 above its digits** as one stack (`applyLift`): «بتوقيت الرياض» ran into
  them.

## 8. No placeholder ever reaches the screen

The owner, on the green Android robots in the dock: «Nothing should be like this. Never.»

| Never on the screen | Instead | In code |
|---|---|---|
| The system's default app icon (the robot) | the app's **monogram**: its name's first letter (after «ال»), large, in Thmanyah, on the theme's box, its name under it on a wide tile; the same size, corners and focus as every tile, light and dark | `Monogram`, `AppArt` (the dock, «كل التطبيقات», the glass bar, the lists of apps in «المفضلة» and the family's, the suggested apps, the phone page, the icon editor) |
| An empty square where a picture failed | the monogram, or the theme's box | `AppArt.monogram` |
| A short name cut with «…» (a ticker, a club, an app) | the name whole: the line of the day gives way first; a name that is long gets a smaller size, never «…» on a monogram | `html.frost li.stk`, `AppArt.monogram` |
| An empty card, or a card's empty half | the card is its content's size (§4); with nothing to say it says so in one line («لا مباريات هذا الأسبوع»), never a blank box | `cardPads`, the page's empty lines |
| Placeholder text (lorem, «Stub 1», «TODO») | real words, or nothing | the shots' stub apps carry real names, icons and banners (`.github/layout/stub_art.py`) |
| A decorative mark that reads as a stray glyph (the «—» under «الإقامة») | removed, or labelled | the day's bar in the next prayer card is gone (`li.np .pb`) |

The layout check fails a run on a dock tile drawn from the default icon (`UrTVLayout tile … default`), and the shots include one app with no icon at all,
which must show as its monogram.

## 9. What is not here

The football home «الملعب» (4.4, the owner's picture of 26 December 2026; its page's own layout, `fs*` in src/sports.js): on the grid's edges (122), the cards from
176 to 716, the side column 558 at the reading start, the team's game 1094 after it (1676 when nothing stands beside it), 24 between them, radius 36; the
top line on the buttons' row (SportTop: words 32, the clock 60, × the TV's letters up to 1.15); the tray on FavBar.BOTTOM (y 800 to 1026). A home of 4.3
that opens this page still gets its three widgets (`fb*`). «tvOS» (the layout) shows one card at a time (§11). Rows on ↓ and settings backup are another
session's.

## 10. The look «كنبة», whole

Approved on four pictures, 22 December 2026 (night, golden hour, Riyadh, the settings). Every number is px of the 1920 x 1080 screen, scaled by the
screen's height, and lives in **one file with no Android in it**, `CouchPlan` (the home) and `CouchStyle` (the settings). The other looks use none of it.

| Part | Numbers | In code |
|---|---|---|
| **The two edges** | 186 at each side; the row of cards and the tray start and end on them | `CouchPlan.SIDE`, `WIDTH` |
| **The clock** | the light face, ٨ (or 8) 288 high and 1.3 times as tall as the font, top 137 (112 at the least), in the middle | `CouchClock`, `CouchPlan.DIGIT` |
| **The date** | 34, over the clock on its axis; it gives way while the buttons' row is open | `CouchHome` |
| **The greeting / the button** | 28 at the start side; one round button of 72 at the end side, the others come out beside it | `CouchHome`, `PillBar.couch` |
| **The cards** | one row, three at most, 128 high, 28 between, radius 28, their foot 242 over the screen's | `CouchPlan.card`, `cardLeft` |
| **The tray** | icons of 112 (radius 28), 26 between, 28 and 22 inside, radius 44, 54 from the foot; settings and all apps last; more than eleven scroll | `CouchPlan.tray` |
| **The rows under it** (▼) | from 186 to 1734 like the tray, 24 between the cards; the focused row whole, its title and its app's name with it, 54 clear of the screen's edges; the clock leaves meanwhile | `CouchPlan.rowsY`, `CouchStage.away` |
| **The focus** | 1.16, 8 up, a white ring of 4 outside the icon, the name under the tray; 240 ms | `MainActivity.couchFocus`, `CouchRing` |
| **The settings** | two columns: a plain list of sections, rows of 86; the focus a white row | `CouchStyle` |

**One picture.** The digits, their shadow, their light edge and the mountain in front of them are **one finished bitmap**, drawn by the CPU off the UI thread
(`CouchClock.draw`): the digits as outlines filled with the scene's own blurred copy made light, then the scenery's cut-out erased from them (`DST_OUT`). The
view copies it to the screen pixel for pixel. A minute makes a new bitmap and swaps it whole; the old one stays until then. A scene is shown only when its photo
and its clock are both ready, and it leaves as a whole (`CouchShow`, 1600 ms). There is no slow zoom: the clock would be scaled.

**Behind the mountain, decided here and not on the TV.** `assets/scenes/couch-clock.tsv` has a line a scene: the photo's size in bytes, the digits' top, the cut-out
or none, and the scene's dark. `tests/couch_clock_test.py` proves it for 1440 minutes, Arabic and Latin digits, 12 and 24 hours: the scenery hides the lowest
fifth at most, and at least half of what tells one digit from another is seen. A scene that is not in the table, or whose photo is another file, has the clock in
front. A cut-out that does not open: once more, then the next scene; never the scene without its mountain. Weak TVs have the mountain too.

**White digits, always readable.** Every part of every digit has 3 to 1 at least with what is behind it, in all 16 scenes, at every minute. When a scene (or a
photo of the person's own) is brighter than that, one measured number, `lift`, makes the sky under the digits darker with the scene's own dark (whole down to
their foot, gone at 720), the digits a little whiter and their shadow stronger: as much as the scene needs, and nothing where it needs nothing
(`CouchPlan.sky`; `tests/couch_plan_test.py` measures the 16 scenes and even greys up to white). The date and the greeting are white with them (4.5 to 1). In
the fog the digits and the words are dark, and the sky is left as it is. The darker sky is drawn by the clock's own view: it comes and goes with the digits.

**One kind of digits.** The clock, the date and the cards follow «الأرقام»; when nothing says which, 123 in English and ١٢٣ in Arabic (`Tr.latinDigits`, the
pages' own rule).

**One glass.** The scene is made small and blurred once when it comes (`CouchGlass.bake`); the cards, the tray and the button draw their own piece of it under the
scene's dark (0.50, 0.46, 0.42) and a fine line. A weak TV (`Ram.low`): a flat tint, no picture.

**The cards.** Every kind of card has the same low form: a label, one strong line, two short lines at the side; a verse or a dhikr its text, whole (the page's
`#couch=1`, `couchForm`). Never chosen a card: the next prayer, the team's match, the weather. The home's question (the city, an update) is the row's last card
while it is there. One card alone is one of the three, in the middle, and the tray then hugs its icons.

**OK on a card.** OK opens its page, where it has one. OK held opens a small menu above the card: change it («بطاقاتك» at its place), or move it. In the hand the
arrows move it; OK or Back puts it down (`CardsPlan.page`, `MainActivity.cardMenu`).

**Light.** The same picture with light cards and dark words on them. Never a white wash over the photo.

**A large font** makes the words at the top and the names 1.15 times as large at most; the clock and the boxes stay.

## 11. The look «tvOS», whole

Approved on three pictures, 22 December 2026 (the prayer, the match, the settings). Every number is px of the 1920 x 1080 screen, scaled by the screen's height,
in **one file with no Android in it**, `TvosPlan` (the home), and in `TvosHub` (the settings). The backdrop and the glass are «كنبة»'s (`CouchStage`,
`CouchGlass`) with this look's skin; the other looks use none of the numbers.

| Part | Numbers | In code |
|---|---|---|
| **The two edges** | 122 at each side | `TvosPlan.SIDE` |
| **The top** | 54 down, 76 high: a glass pill with the temperature, one word and the city at the start side; the clock (32) and the one button at the end side | `TvosHome`, `PillBar.at` |
| **The card** | one at a time, words only, on the photo: a label (28), one strong line (84), one line (30), and up to five small columns; 316 from the top | `src/template.html` `#hero=1`, `HomeCard` |
| **The dots** | 716: 9 wide, 26 for the card that shows, 12 between | `TvosPlan.dots` |
| **The tray** | nine square icons of 148 (radius 0.24 of the side, the icon bar's), 36 between, 28 inside, 200 high at 752, radius 36; near: ten of 126, far: eight of 164; with fewer the tray hugs them in the middle | `TvosPlan.tile`, `tiles`, `TRAY_TOP` |
| **The rest of the apps** | the same squares in the same columns, from 988, the focused one's name under it; the page scrolls; under the rows by kind the list has its own title, like theirs | `MainActivity` |
| **The focus** | an icon 1.14, its name under the tray; the card gets the glass under its words; 240 ms | `TvosPlan.FOCUS`, `TvosHome.Plate` |
| **The settings** | a list of 860 and a preview of 760; rows of 74 in groups; the focus a white row, 1.035 | `TvosHub` |

**Whose turn.** The order: a match on now, a prayer within 60 minutes, then the person's own cards in their order. Only cards the person chose; three at most, as
in every look. Never chosen a card: the next prayer, the team's match, the weather. The card changes every 12 seconds by itself, only while no key was pressed for
a whole turn, the card has no focus, the home is in front and Android's animations are on (`TvosPlan.turns`). With the focus on it, right and left change it by
hand; OK opens the page of what the card is about (matches, stocks, tasks, khatma); a card without one stays, and one short word says that OK held changes it. OK held opens
its small menu («غيّر البطاقة»), over the card (under it in the classic look). The home asks and the page answers (`heroTurn`): there is no timer in the page.

**Words on any photo.** The approved pictures' two gradients are always there. The photo is measured once at 240 x 135 off the UI thread, and where a line of words
has less than 4.5 to 1 (the dots 3 to 1) more of the same dark comes, as dark as it takes: one wide even fade from the start side for the card, one from the top
for the clock, one from the foot for the dots, never a spot behind a word (`TvosPlan.patches`). It changes with the
card and the scene. The temperature's glass gets its dark the same way (`TvosPlan.under`). `tests/tvos_plan_test.py` measures all 16 scenes and even greys up to white.

**Focus.** The card is one target over its words. A lone card is a target too, for its menu. With no card it is not there at all: hidden, its arrows point nowhere, and the
focus goes to the tray first (`TvosCards.hide`; Android 8.0 follows a hidden view's arrows for ever).

**The icons** are the same pictures as the small icon bar's (`glassIcon`): an app that has only a wide banner gets its square from there. The films of «كمّل المشاهدة»
keep their wide pictures (`TvosPlan.wides`).

**The settings' preview** is the last picture the home took of itself (`HomeSnapshot`, through the launcher's provider, read only), and only when it is newer than
the last change of look; else the ready look's own picture. OK on «الشكل» shows the ready looks, each with its picture before it is chosen.

**A weak TV** (`Ram.low`): flat glass, nothing grows in the settings. **Light:** the same photo and white words on it; the glass is light with dark words.
