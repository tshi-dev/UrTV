# The family games' kit: how a game is built

Every family game but «الأسرع» is played with **one remote and no phones** (games/COMMON.md). The kit is what makes them one family in the «ورقة» look (design/43 `quiz-B*`): it was taken out of «الأسرع» (docs/QUIZ.md), which stays as it is, with its own pinned tests. The phone mode is a later phase: it will drive the same engines.

**Where:** package `sa.urtv.screensaver` (the saver app, `android/app`), beside the quiz, because the helpers every screen uses (`S`, `Dir`, `DigitsText`, `Prefs`, `Net`, `MiniJson`, `Bounded`) are package-private there. Every kit class starts with `Game`.

## The classes

| Class | Android | What it is |
|---|---|---|
| `GameRegistry` | no | the games in the list's order: id, Arabic name, one line, activity, `phones`, `ready`. **Adding a game is one line here.** |
| `GameScore` | no | 1 to 10 sides (teams or players), points, `last` (won since `newRound()`), shared places (`rank`, `ranked`), `tie()`, `nobody()`, `after(side)`; the ten default team names |
| `GameChips` | no | the quick setup: rows of chips and the start button, the focus (it starts on the first row, `top`; OK on what is picked goes on to the button, `next`), `move`, `pick`, `setOff`, `offer`, `places`, `save` / `load` |
| `GameClock` | no | a countdown on a clock the caller gives (a test uses a fake one): `start`, `pause`, `resume`, `leftSeconds`, `over`; 0 = no time limit |
| `GameDataCheck` | no | what every data file must pass first (size cap, really JSON of the expected kind) and the small checks (`text`, `whole`, `id`); `Parser<T>` is a game's own whole-file check |
| `GameData` | yes | the loader: the kept copy if it passes, else the bundled starter; the background fetch from `data-games` (docs/GAMES-DATA.md) |
| `GamePrefs` | yes | what is remembered: each game's chips, the game opened last, the sound switch, the last 100 item ids of a game. Never a name or a score |
| `GameLook` | yes | the colours: `paper, ink, tile, deep, tickOff, saff, onSaff, onDeep, onInk, ok, pink`, `ink(alpha)`, `SIDES[10]`; two sets, `PAPER` and `NIGHT` |
| `GameActivity` | yes | the base class a game extends: the screen, the keys, the pause card, the hand-over, and the drawing blocks |
| `QuizGamesActivity` | yes | the games page (the hub's «الألعاب» window): the big scene of the game in focus and the row of cards (docs/GAMES-LOOK.md) |
| `GamePeople` | no | the 20 characters' ids, who is free, the phone page with the drawings in it |
| `GameArt`, `GameScene` | yes | the drawings as bitmaps; the one layer of places, characters and moves that «الشكل البسيط» leaves out |

## GameActivity: what a game writes and what it gets

A game implements:

    protected String id()                                   // its id in GameRegistry
    protected void draw()                                   // draw the current screen; the root is empty
    protected void onKey(boolean back, boolean ok, int dx, int dy)   // dx: toward the END of the line (already turned for Arabic); dy: down
    protected void onTick(long now)                         // optional: 10 times a second, not while the pause card or the hand-over is up
    protected void onPauseChanged(boolean paused, long now) // optional: stop and resume its GameClock
    protected void onEndRound()                             // optional: «إنهاء الجولة» was chosen on the pause card
    protected int[] goesOnWith(boolean toPhones)           // optional: {least, most} phones the round goes on with after the pause card's switch (null: it starts again); then onSwitched(seats)
    protected boolean inPlay()                              // optional: true during a round (HOME then leaves the pause card up)
    protected void onChips(GameChips c)                     // optional: a chip was picked (switch off what cannot be offered)

The base does, the same way for every game: the screen stays on; the language, direction and digits follow UrTV's settings (`en`, `rtl`, `latin`, `num(int)`, `digits(String)`); `tier` (Prefs.ramTier), `animate` (false on a low-RAM TV and with animations off) and `confetti` (also false on a mid TV); **Back never quits a round**: the game calls `openPause()` and the base draws the card (متابعة، إنهاء الجولة، الرئيسية) and takes the keys until it closes; `redraw()` draws again.

Everything is placed on the **1920 x 1080 design**, scaled to the screen; the safe area is 96 px on every side (5 %), spacing in steps of 8, square corners only.

| Block | Call |
|---|---|
| place a view | `at(w, h, x, y)` (x from the start edge: the right in Arabic), `atEnd(w, h, x, y)`, `px(v)` |
| words | `text(s, size, color, display)`, `centered(…)`, `clip(s, size, maxW)`, `measure(s, size)`, `sizeFor(s, big, mid, small, a, b)` |
| shapes | `rect(fill)`, `box(fill, stroke, strokePx, dashed)`, `stamp(…)` (a container) |
| title block | `title(big, small)` (200 px), `band(h)` |
| the question block | `question(meta, words, h)`: the green block, a saffron line («السؤال 3 من 10») and the big words (104 / 88 / 72 by length) |
| the tick timer | `new TickTimer(seconds, ticksY)`, then `set(secondsLeft)` on every tick: the saffron box with the number, one tick a second, the last five coral with the tick sound |
| a hidden word | `blanked(words, "___", word, hint, shown)`: the statement with a dashed box as wide as the word (the hint letter inside), or the word on saffron; give it to `card` |
| an answer stamp | `answer(tab, words, STAMP \| STAMP_FOCUS \| STAMP_RIGHT \| STAMP_WRONG)`: the letter tab is drawn on the glyph's ink (the quiz's `InkLetter`); `letter(i)` gives أ ب ج د or A B C D |
| the sides' bar | `sidesBar(score, names, turn, y)`: colour square, name, points; the side whose turn it is in ink (from seven sides: no name, the tile is too narrow) |
| rank rows | `board(score, names, withLast)`: the place as a big numeral (saffron for first), «+10», the total; shared places; rows of 128 up to 5 sides, 80 up to 8, 64 for 9 and 10 |
| the end | `podium(score, names, sel)`: «خلصت اللعبة», the winner / a tie / nobody, the buttons `endLabels()` (العب من جديد، تغيير الإعدادات، خروج), three blocks (512 / 400 / 300), confetti |
| buttons | `button(label, focused)`, `buttons(labels, sel, w, y)`, `keyButtons(sel, n, ok, d)` (the new focus, or `-1 - index` when OK chose) |
| the answers of a question | `pills(labels, sel, x, w, y)`: which team, right or wrong. Saffron and the ring are both on `sel`, so only one looks chosen. (On the setup, the pause and the end the leading button stays saffron and the ring says where the focus is) |
| Back on the end page | goes to the games in every game (`finish()`); «تغيير الإعدادات» on the page is the way to the setup |
| the bottom line | `hints("▲ ▼", "السطر", …)`: pairs of key and what it does, so every screen says its next key in words |
| quick setup | `setup(chips, startLabel)` draws up to seven rows and the start button; `keySetup(chips, back, ok, dx, dy)` returns true when OK is pressed on the button; `soundChip(chips)` adds «الصوت»; `remembered(chips)` loads last time's |
| the hand-over | `handOver(name, secret, note, done)`: «سلّموا الريموت إلى …» and «الباقين: غطّوا عيونكم», OK, a 2 s count, the secret alone, OK hides it and runs `done`. Back hides it first; it hides by itself after 20 s and when the app leaves the front; `cancelHandOver()` drops it («إنهاء الجولة» on the pause card does) |
| sounds | `play(QuizSound.TICK \| CHIME \| LOW \| FANFARE)`: the existing tones, behind the one sound switch, and silent while the Quran, the radio or an adhan plays or that is not known yet (docs/SOUNDS.md) |
| names | `teamNames(n)`, `gameName()`, `toast(s)` |

Colours come only from `L` (`L.paper`, `L.ink`, `L.deep`, `L.saff`…): a game writes no colour of its own (the test refuses a `0xFF……` literal in a game's activity).

## How to add a game

1. **The rules**, a pure-Java class (`<Name>Engine`, no Android, no `S`): phases, whose turn, points through a `GameScore`. Randomness comes in as a `Random`, time as a `long`, so a test is exact.
2. **The data** (if any): a parser `GameDataCheck.Parser<T>` that returns null for anything outside the limits of docs/GAMES-DATA.md, one for a download and one for the starter (the same form, a lower floor of items). Load with `GameData.load(this, "<file>", PUBLISHED, STARTER)` and `GameData.refresh(this, "<file>", PUBLISHED, BYTES_MAX)`.
3. **The screen**: `public class <Name>Activity extends GameActivity`. Keep one `enum Screen` and a `draw()` that switches on it; start on the setup (`setup(chips, S.t("ابدأ"))`), so tile, OK, OK starts a round. Every word through `S.t("…")` with its English in `i18n/en/saver.tsv`; words picked from a list are marked with `S.n` and shown with `S.tv`.
4. **The manifest** (`android/app/src/main/AndroidManifest.xml`), beside the other games: `android:exported="false"`, `android:screenOrientation="landscape"`, the quiz's `configChanges`.
5. **The registry**: set `ready` to true on the game's line in `GameRegistry` (the name and the line are already there and already marked for English in `QuizGamesActivity.WORDS`; change both places together).
6. **The tests**: add the engine to `ENGINES` in `tests/games_kit_test.py` and its checks to `tests/GamesKitTest.java` (or a test of its own, listed in `tests/run.sh` under the games block). `KhanatActivity` and `MissingWordActivity` are the two examples: one with a clock and marking, one with items, turns and a verdict.

## Night mode (4.3.3)
Picture buttons at the top of the games list, beside the switch «الشكل البسيط» (no words; TalkBack reads them): a moon, «وضع ليلي», dark or light only (off is the default; there is no automatic state, an old «automatic» value reads as off); a palette, «ألوان الليل», shown only while the night is on: three palettes (A «فحم دافئ», B «ليل أزرق», C «بيج خافت» the default; games/design/night-4-palettes.png). It is remembered per TV (`GamePrefs`: `night`, `palette`). `GameLook.of` decides in one place and every game, the list, the podium and the TV side of «الأسرع» read the colours from `GameLook` (the shared views through `QuizActivity.applyLook`); a phone's page follows the phone's own setting. `tests/games_kit_test.py` pins the contrast floors of every set (words 7:1; words on the green block and on saffron 4.5:1; the ten dimmed team colours 5:1 on every night ground) and `SunPos` against Riyadh and Mecca sunsets.

## Two rules the games share since 4.3.2

- **«خلية الحروف»**: after «اكشف الجواب» the host chooses WHO answered (team 1, team 2, or «ما أحد»); the hexagon and the point go to that team. «من يختار الحرف»: by default the team that answered right picks the next letter (nobody answered: the turn passes to the other team); «بالتناوب» keeps the old alternation.
- **«خمس خانات»**: «نوع اللعب» is «فرق» (2 to 4) or «أفراد» (2 to 10 players, `GameScore.MAX`), players numbered «لاعب ١» (no names are typed on a TV). From six sides the marking screen puts the tiles in two rows of at most five and «من خلّص أول؟» in two rows of buttons (`KhanatLayout`, pure Java, tested for 2 to 10 sides: inside the 96 px safe area, no overlap, 300 px wide at least), so ten players read at 1080p and 720p alike.

## The test pattern

`python3 tests/games_kit_test.py`: compiles the kit's pure classes and every engine with `javac` alone (so nothing of Android can slip in), runs `tests/GamesKitTest.java` (a fixed `Random`, a fake clock, the bundled starters as the data), then pins the Android side by reading the source: the registry against the list's marked words and the English table, a ready game's activity and manifest entry, Back and the pause card, the hand-over, low-RAM and reduced motion, the data loader's order, no «·» or «•», no rounded shape, no colour literal in a game.

## Decisions and open points

- **Dark and light.** `GameLook` has the two sets and every block draws from it, but `GameLook.of` gives `PAPER` to every UrTV look for now: «الأسرع» has shipped on paper under the dark home, and the owner approved that look. Switching the dark looks to `NIGHT` is that one line (the quiz keeps its own constants and would stay on paper).
- **«الأسرع» stands on the kit** (23 Dec 2026): `QuizActivity` extends `GameActivity` and keeps its own room (`QuizRoom`, `QuizServer`), whose people it hands to `drawRoom` as `Sitter`s. `InkLetter`, `CheckView`, `ConfettiView` and `QuizSound` still live there and the kit uses them. It is in the registry like the others.
- **The frame of a round** (4.4): `middle(line, score, names, who, turn, face)` draws the ground, the sides (one side alone: its character with the points) and the line, and returns {x, width} of the middle; `cast(n, seats)` gives the sides' characters, `pills(labels, sel, x, w, y)` a row of buttons, `finale(score, names, who, more, sel)` the end on the blocks.
- **The pieces for a question game**: `gameGround()` (the game's own ground), `card` (the question or the answer), `choice(tab, words, state, w, h)` with `MARKED` for «waiting for the second OK», `sides(...)` (2 to 6 team cards, the one whose turn it is lit), `stage(...)` (the first three on their blocks and the three buttons), `TimeBar`, `pointsWord`, `bestLine(variant, value, words)` (the best result of someone alone, kept on this TV), `drawRoom` (the room for people from anywhere), `onRows` (rows that depend on another row), `phonesHere()` (who is in and who answers now, for «ما بقي جوال»).
- **The games list** keeps the class name `QuizGamesActivity` (the hub and its tests point at it). Takka's small banner stands beside its title.md](ADS.md)); the first focus is still a game.
- **Seven rows of chips at most** fit the setup screen (from the seventh the rows are 76 px instead of 88); a game with more settings groups them.

## What needs a real TV

The look at 3 m with the real fonts (the kit loads `fonts/ThmanyahDisplay-Bold.otf` and `fonts/Thmanyah-Medium.otf`); the focus on every screen with the remote; the hand-over's timing with real people; the tick and the fanfare through the TV's speakers; a 1.5 GB TV (no animation) and a 2.4 GB one (no confetti).

## Names written by the people playing (4.3.3)
Every game with teams or named players (`namesKind()`: "teams" or "players", `namesCount()`) shows a «الأسماء» button beside «ابدأ». It opens the list of names (one field per team or player, the game's suggestion shown dim when empty) and, on OK, an on-screen keyboard (Arabic and English, letters, digits, space, delete, «تم»). A name is at most 14 characters: letters, digits and single spaces, nothing that reads as a link (`GameNames.clean`). The names are kept on this TV only (`GamePrefs.names`, kind "teams" or "players"), used everywhere the game says a team or a player (`teamNames`, `playerNames`), and «أسماء جديدة» forgets them. Beside each name stands its character, which the remote can change (docs/GAMES-LOOK.md): a game takes its people from `cast` or `GamePeople.cast(chosenFaces(kind), n, each)`, never from `GamePeople.seat`. An empty slot keeps the suggestion («الصقور»، «لاعب 1»); two the same get a number. With the phones on, the players' names are their phones' names (docs/GAMES-PHONES.md).

The night colours start on **dim beige** (the third palette, the owner's choice); warm charcoal and blue night stay selectable («ألوان الليل»). A TV that already picked one keeps it.

## The games list (owner's notes on build 413)

- The two header buttons are pictures only (`GameIcons`): a moon (filled = night on) and a palette (1 to 3 dots filled = the palette). There is no sentence under the title and no phones filter: how a game is played is chosen on the game's own page. Every name is lowered to fit before it is cut, in a box taller than its line, so the dots of a last «ي» stay whole.
- The big scene says in a few words how many play and with what: «ريموت» (one remote), «جوالات» (phones only: `GameRegistry.needsPhones`) or «ريموت أو جوالات» (the older games, which have both: «واحد مو معنا», «بدون كلام», «الكلمة المفقودة», «خلية الحروف», «خمّن الكلمة», «خمس خانات», دومينو; `PHONE_GAMES` and `GameRegistry.way`). Those seven games ask «كيف تلعبون؟» (ريموت واحد / جوالات) as the FIRST row of their setup page, kept per game (`modeChip`); with phones the rows the phones decide (the number of players) and «الأسماء» are not offered (`phoneHidden`), but their places stay and say what is true then (`phoneWhy`, `GameChips.hide` with its words, R-1052): the page is measured from `GameChips.places`, as many whatever is picked, so nothing moves. Two rows that take turns in one place are hidden without words. Numbers one way of playing never has are not drawn (`GameChips.offer`, R-1053).
- A setup page lists only the rows that fit above the start button; with more rows the list scrolls with the focus and shows ▲ or ▼.
- «ابدأ» always starts the game. The names are the optional «الأسماء» button beside it (the page keeps them per TV); nothing asks for them first.
- Every tile and every setup page says in a word how the game is played (the big scene, not the small card; the setup page's corner shows «جوالات» or «ريموت» as the first row is picked). Every row of a setup page fits above the start button (96 down to 66 px a row, nine at most), so «الصوت» is never under the fold. The phone room is the tent of docs/GAMES-LOOK.md: the seats, the code with its address, «ابدأ».

## «طريقة اللعب»: the small «!» and the panel behind it (4.4)
Every game has a **«!»**, a small mark (48 x 48) at the top end corner of its start screen, quiet like a hint key. **Up** from the first row of chips reaches it (a saffron ring, the same size), **OK** opens «طريقة اللعب», **down** leaves it. **Menu** opens the panel from the start screen, and in a round pauses the game first (the clocks stop; a secret on the screen or the names page keeps it closed). **Back** or Menu closes it, **▲ ▼** scroll (▲ ▼ show at the edges when there is more). «الأسرع» (its own screen, `QuizActivity`) has the same «!» on its setup.

The panel stands on the game's own page (`page`: its colour, the band of patterns, the title), with the game's name and two of its people at the end side and the key line at the bottom, like every page of the games; in the simple look one colour and no people. Its body (`GameHowToView`) is cards of paper in five blocks: **هدف اللعبة**, **كيف تلعب** (3 to 5 numbered steps, the remote's keys named as the bottom line names them), **بالجوالات** (only «الأسرع» and the seven older games that can be played either way; the ten party games are phone-only and their steps say so), **النقاط**, **النهاية**. Body text is 36 design pixels, 42 on a 720p screen (28 px real) and larger with the system font (to 1.3 times).

- **The texts** are `GameRegistry.HOWTO` (one row a game, Arabic), written from each game's rules and kept in `docs/mockups/howto/TEXTS.md` (Arabic and English side by side, for review). The English is in `i18n/en/saver.tsv` and each Arabic text is marked once in `Words.java`; `tests/howto_test.py` keeps the registry, the table, the marks and TEXTS.md the same. `GameRegistry.howto(id)` finds a row; «حزم المحتوى» has none.
- **A game whose rules are in its data file** (the engine games) can give an optional `howto` block there: `{"goal": …, "steps": […], "phones": …, "scoring": …, "end": …}`, each a text or `{"ar": …, "en": …}`; `GameHowTo.fromJson` reads it with the same limits (a text 1 to 400 characters with no control character, at most 8 steps, anything else is no block), and the game returns it from `howtoContent()`. Without a block, the registry's row is used; with neither there is no «!».
- **An engine game with no `howto` block** gets its words from its own definition (`EngineHowTo`): its line, a step for each kind of question, its points and its end.
- **The moving part** (4.4 beta 3; every game): the panel opens on three steps, what you see, what you do, how you win, one large line each (42 letters at most). No video and no picture file: `HowToScene` has a window in which the game draws its OWN screen from a round that is only for show, and beside it the phone or the remote with the key that is pressed, each with its name over it («على التلفزيون», «على جوالك», «بالريموت»). The TV, the phone and the remote have ONE size and ONE place in every step (R-1265). It goes round by itself and in silence, 15 seconds at most; ◀ ▶ go through the steps, OK plays (from the pause it goes on), ▼ is «كل القواعد» (the panel above), Back or up from there comes back. In the simple look and on a weak TV each step is one still picture.
  **To give a game its moving part:** (1) its lines in `HowToScript.LINES`, a row for the phones and one for the remote, as it can be played, from the real rules in the code; (2) for the phones the beats in `HowToShow.of(id)`: how long, what the page draws as the TV and what is on the phone (the same beats drive the TV's scene); for the remote `howtoRemote()` (the beats in milliseconds, the last of a step is the still picture); (3) `howtoPose(script, scene)` in the game's activity: set the fields for the beat, call `draw()`, put the fields back in `finally` (`posing()` is true meanwhile; `showNames`, `teamNames` and `showHand` give names and the hand-over page), and for a clock that runs `howtoTick`; (4) the words in `Words.java` and `saver.tsv`. A pose never plays a sound, saves, counts or starts a delayed step. Where one player acts, the TV shows who: the game's own turn or name page, or `HowToShow.turn(question, name)` on the phone page.
  **A game of the engine** needs nothing: `EngineGameActivity.howtoKey()` is `engine:<its most common kind>:<its scoring>` and the lines and pictures of that kind are in `HowToScript.KINDS`, `WINS` and `HowToShow`. A new kind or scoring needs its row there; `tests/HowToTest.java` fails without it.
- **The first time**: «شوفوا كيف تنلعب» stands beside «ابدأ» until the steps were seen or a round was started (`GamePrefs.learnt`, once a game). Nothing opens by itself.
- **On the phones**: the TV's server puts a small «!» on the page it serves (`PhoneHowTo.mark`: at joining, in the lobby, at the pause, while a card waits) and has the steps in `assets/quiz/howto.js`, fetched only when the «!» is pressed; the words come from the TV. The page files themselves have nothing of it, so urtv.tv/play and older versions show no «!». When a question or a button comes, the panel closes by itself.
- Mockups: `docs/mockups/howto/`. The pure parts (`GameHowTo`, the «!» focus in `GameChips`) run on a plain JVM in `tests/HowToTest.java`; `tests/howto_pages.test.mjs` opens the panel of every game and every kind in a browser, picture by picture, in both languages.
