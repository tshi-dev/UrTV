# The games' look: characters, scenes, and «الشكل البسيط» (4.4)

The owner approved one drawing for the games page, the room, «دومينو» and «واحد مو معنا», 52 characters (32 at first), and a simple version of all of it. This page says how it is built. The kit's blocks are in docs/GAMES-KIT.md, the phones in docs/GAMES-PHONES.md.

## Where the drawings come from
- `games/art/people.js` is the ONE source of who the characters are: id, Arabic and English name, the colour behind them, the six tones, and `CUTS`, the parts of a picture each size shows. What they look like is a picture each, drawn on white, 1024 x 1024, kept outside the repository. Five faces: calm `n`, won `h`, thinking `t`, lost `s`, a wink `w`. `things.js` and `scenes.js` hold the places, the cards and the signs.
- **The careers are couples**: 12 of them, each the same invented man and the same invented woman in other clothes (24 characters: `g` in `people.js`). In English the two share one name; the list says man or woman only for a screen reader. On the phone the others stand four in a row and a couple has a row of two wide tiles, so a new career comes as a pair, and the people before the careers and after them stay a number that four divides.
- **From a picture to the app, one command**: `node games/art/people_pics.mjs <folder>` reads `set/ID.png` and `moods/ID-win.png` (win, think, sad, wink), and writes `assets/art/people`: the white ground is cut away along the outline (a white thobe stays whole, the edge is soft and has no rim), heads are brought to one place, the skin is found and written once as a small grey mask, and everything becomes WebP: 576 px for the figure, 256 for its mask, 240 for the head of the small places. Then `node games/art/make_art.mjs`. It says WARN where an eye is wanted (cloth in the skin's colour, a hand it did not find, white that may be ground, a head of another size) and writes `<folder>/check/ID.png` to look at: light, dark, six tones, 60, 96 and 160 px. What it cannot know goes into `hands.json` and `fix.json` (the top of the script).
- `<folder>/standin/` holds drawings that take the place of a picture that is not made yet. They never go out: `python3 tests/game_people_test.py --ready` fails while there is one, and `games/art/people_pics.json` says which.
- The characters live inside the games only (the owner, R-1079): the home's tile, the control centre and every other page have our joystick with the red ball (`GamesMark.java`; on the wide Arabic tile it is the first alef of «الألعاب»).
- `node games/art/make_art.mjs` writes `assets/art/people.json` (the list: 5 KB, which faces there are, the skin's own colour in each) and `assets/art/scenes.json` (the places as plain drawing steps: a path, a colour, a line's width). `--check` fails when they are not what the source gives. The tables under the games are a file of their own, `tables.json`, written by `.github/tools/make_game_tables.py`. The pictures stay under 6 MB in the APK.
- **On the TV** (`GameArt.person`): under 131 design px a character is its head, under 250 head and chest, from there the half figure, whose lower end goes out softly. A picture is read no larger than it is shown, on the pictures' own thread (`GameScene.fill`); the screen shows a place first and the person a moment later, and what is ready is kept (8 MB on a small TV). A face without a picture is the calm one.
- **On a phone**: the TV puts the list into the page it serves (`GamePeople.page`), and the page asks for the pictures it shows, `/p/NAME.webp`, two at a time, as they come into sight; `?v=` changes with the pictures, so a phone may keep them. Until one is there, and for a character the page does not know (another version of the app), a quiet shape stands in the place. `man()` is the same text in both pages. The site's page does the same with `"at"` in its list.
- **Adding a character**: in `people.js` before the falcon (the three animals and the computer stay last), its id at the same place in `GamePeople.IDS`, its picture through `people_pics.mjs`, then `make_art.mjs`. An id is never renamed: phones remember theirs. A character is a name and nothing more: no region stands in an id, a name, a hint or a page, and nobody looks like one real person.
- **Skin tone**: a phone chooses one of six tones or keeps the character's own. The tone is laid on the finished picture, as much as the mask says: the skin's own colour becomes the tone, darker stays darker (shadows, lips), lighter goes on to white. One rule, written three times (`people_cut.js`, `GameArt.toned`, `man()` of the two pages) and compared by the test. On the wire it is `saad.3`; on the TV `GamePeople.look` holds both in one number. Two players cannot be the same character in two tones.
- A player with no character (an older phone page, an unknown id) gets the first free one. With the remote, people get theirs by their place, the computer players get the computer and the animals.

## One layer for everything that is only decoration
«وش نلعب؟» (4.4) is a box of the row and no game: it has a card, a scene and a sign of its own in `assets/art/play.json` (the app's alone: the phones never see it, so it is not in `games/art`), its page is `PlayPickActivity`, and which game it offers is `PlayRule` with three facts of
each game in `GameRegistry`: `players`, `minutes` and `small`. A new game needs its line in all three (`tests/play_pick_test.py`).

`GameScene` holds the place behind, the characters, the cushions and the small moves. With the simple look on, each of its calls adds nothing; the words, the tiles and the buttons are the screen's own and stay. Two calls are the exception: `ground(name)`, the stars and the band on a game's colours, and `table(name)`, which draws the place a game is played ON (a table, a board) in both looks, because the simple look loses the people and not the place (the owner, 27 Dec 2026). A game never draws a character or a place around it.
- Moves stand still when the TV's animations are off, on a weak TV (`Prefs.ramTier`), or with the light mode; they stop in `onPause`. The bitmaps go when the screen closes.
- Nothing in the layer takes the focus or is read aloud. The games move their own focus by keys: no view is ever told its next focus.

## «الشكل البسيط»
A switch beside the page's title: ▲ from the games reaches it, it is never the first focus, it is kept per TV (`GamePrefs.simple`), and the full look is the default. It covers the page, the room, both games and every game that comes later. The phones follow it: a name on its own colour in place of a character. The room keeps each player's character, so switching back shows the same one.

## The games page (`QuizGamesActivity`)
- The big scene of the game in focus (its people, name, one line, «ابدأ», how many play and with what), then one row of cards. Five are whole; the row moves with the focus. It takes any number of games. Which games show is `GameRegistry` and the release file, as before.
- From one game to the next (`GameShelf`, pure Java; R-1054): the choice is made at the press; the row glides, the card grows by a tenth, and the scene's people and words cross over with a short slide, 260 ms on the curve of `Motion`. The box, the wall and the band stand still. A press in the middle starts from where everything is; a held key changes the coming scene in its place. Nothing moves where `GameScene.moves` is false.
- How many play comes from `GameRegistry.players`; the test compares it with each game's own room.
- **The banner's place** is beside the title, `SLOT_W` x `SLOT_H` = 800 x 128 on the 1920 x 1080 design. `banner(view, open)` fills it; `banner(null, null)` empties it, and then it takes no room and no focus. Takka's small banner stands there (docs/ADS.md).

## The kit's own pages (`GameActivity`)
- The setup, the names and their keyboard, the pause card and the hand-over have one ground: the game's colours from the games list (`page`), stars, the sadu band, and two of the game's people (`company`). The simple look is the same ground and the same words in the same places, without the people.
- **The character beside the name** (`GameFaces`, R-927): on the names' page each team's or player's character stands in its own colour beside the name. ◀ ▶ go to it and OK opens «اختر شخصيتك»: the 52 in rows of eight, five on the page and the rest slides in by whole rows (`GamePeople.top`, small ▲ ▼ beside them say there is more), a career's man and woman always side by side (R-1428), the one in focus on a soft white block and large beside them, the chosen one on saffron with a check, and under them its own skin and the six tones a phone offers (none for an animal or the computer). OK takes a character and goes down to the tones, OK on a tone closes; Back closes at any time. One that another side chose is dim. Nobody has to: a side that chose nothing keeps the one of the list (`GamePeople.cast`). It is the first character of its team in every game on the remote, and it is kept and forgotten with the name (`GamePrefs.faces`). Not in the two games about the Quran (`facesOn`), nor in the simple look, which draws no people.
- Setup rows are 96 down to 76 px high and a choice's words are always 42 (R-1460); eight fit above «ابدأ», more scroll. A row wider than the page slides with the focus and shows an arrow where more waits. The focus is a white ring with a dark gap; what is picked is saffron.

## «الأسرع» (`QuizActivity`, `assets/quiz/play.html`)
- One blue ground (its colour in the games list) for the question, the answer, the points and the end; the room is the tent. The question is the biggest thing on the screen, on a white card; the answers are dark tiles with a letter, the right one turns saffron with a check.
- With phones: everyone in the round stands along the bottom, dim until their phone has answered. The answer has the fastest standing beside the question, and who chose what as faces on the answers.
- With one remote: the team cards stand at the two sides, the one whose turn it is lit, the others dim. Someone alone stands beside the question.
- Every phone page (R-1305): one edge colour per state, in the table LOOK of play.html and game.html. look() gives it to html, body and theme-color, so the bars of the phone and the page are one surface; the lighter colour is only in the middle. Nothing with a colour of its own touches the upper or the lower edge: the sadu band is a ribbon inside the page, the turn in dominoes a card. A new state gets a line in LOOK and a row in tests/phone_bars.test.mjs.
- On the phone: the question at the top, four big answers at the bottom where the thumb is. Green ground and a check for right, brick ground and a cross for wrong: never the colour alone.

## «خمّن الكلمة» (`Word5Activity`)
- The board at the start side, the keyboard at the end side, on the game's own green. In its place: leaf green; elsewhere in the word: saffron; not in it: dark. `cell(fill, focus, radius)` draws a square of a board or a keyboard.
- With phones the faces of everyone who writes stand over the keyboard, and the one who has just written pops.

## «الكلمة المفقودة» (`MissingWordActivity`)
- The statement on a card of paper between the teams, a dashed box for the hidden word; shown, the word stands on saffron. The time is a bar under the card, the buttons under it.
- With phones every team is one phone and its character. Alone: one character with the points beside the card, and the best result at the end.

## «خمس خانات» (`KhanatActivity`)
- The letter on a saffron tile between the sides, its boxes as cards under it, the time as a bar. The host's two screens have one card per side (`KhanatLayout`): right is leaf green, the same as another's is saffron, none is dark, and the word says it too.
- After each round the whole list with what everyone won, the leader large beside it.

## «خلية الحروف» (`LetterHiveActivity`)
- The whole screen is the hive (the owner's drawing, R-1175 to R-1181): blue cells right and left are team 1's sides, red ones above and below team 2's, the 25 letters in the middle. Every cell has a soft edge of its own colour and the dark between it and the next. English is the mirror.
- **Drawn cheaply**: the outer cells and the band go once into one picture (`outer`, 16 bits a pixel, about 4 MB at 1080p; its colours are ones such a picture holds); the letters are one view (`HexBoard`) that is painted only when a key moves the focus. People stand still: nothing is painted at rest.
- A team's card stands on its side: name, number, a few words, two people (three with phones). Whose turn it is is taller, under a saffron tag: «دوركم» or the seconds, red in the last five.
- **The question**: the letter's cell on top of the card, under it the choices or the answer, a line on a dark plate, the buttons. These places never change from step to step; the hive is dark behind them.
- **The end**: every cell goes dark in its own colour, the chain is bright, each cell in a white edge of its own, over a light that is blurred once into a small picture. The winner's card is large at its side with the one button under it; nothing stands over the board. OK is another round, Back the games.
- A cell that is won turns to its team's colour in 600 ms, once; at once on a weak TV, in the light mode or with animations off.
- The setup and the pause stand on the same hive, dark (`ownGround`). The simple look: the same places without the band and the people.

## «بدون كلام» (`CharadesActivity`)
- Between the teams: what the actor does on a card, how many are right on saffron and the seconds beside it, large enough for whoever acts. A word stands on saffron only while the rules show it (`CharadesGame.wordVisible`); the cover is paper and says who must not look.
- With phones the actor stands in the middle by name while their phone shows the word.

## A phone never gives its owner away
What a phone shows in secret has one look for every player: the same colours, sizes, lines and buttons, whatever the word or the role. Every secret game follows it, and the page's test compares the outsider's open card with another player's.

## Moves stop behind another screen

Every move goes through `GameScene`: `sway` (breathing, a jump), `pop` (someone sits down) and `once` (a tile that slides). `rest()` in onPause ends them all and puts each thing in its place; until `wake()` in onResume a late redraw draws still pictures.

## Checks
`tests/game_people_test.py` (the list, the pictures, the tones, the switch, the numbers, a weak TV), `tests/phone_room_test.py`, `tests/domino_test.py`, `tests/game_phone_page.test.mjs` (the real page and room in a browser).

Not checked by these: a real TV at 3 m, Android 8.0, a 1 GB TV, and real old phones.

## The question games (`AskActivity`, `GameTurns`)

«سباق الحساب», «ألغاز المنطق», «اقرأ الإيموجي», «كمّل الآية» and «أقرب رقم» share one set of screens. A game gives its questions, its rules (`games/AskRound`) and what is special about its look.

- **Phones** (`AskActivity`): the question on a card over the whole width, the four answers under it (or «اكتبوا الجواب في جوالاتكم»), everyone along the bottom, dim until their phone has answered. A phone that left is not waited for. The answer shows who was first and who chose what, then the points. One phone alone skips the points and plays for its own best result.
- **How large the words are** is the game's own (`Look.size`): 62 for sentences, 96 to 108 for numbers, 70 for the verses. Where the phones write the answer the question takes the room of the four answers, and the people below stand large.
- **One remote** (`GameTurns` over `QuizTeams`, also «الأسرع»): the teams at the sides, the one whose question it is lit. OK marks, OK again confirms.
- **The time** is a row of the setup page; its last choice is «بدون وقت».
- **«الفئة» and «المستوى»** (R-1263) are rows of every question game, with the words of «الأسرع» (`QuizPick.LEVELS`). A game names its `kinds()` and says how `many` questions there are of a kind and a level; a chip with fewer than the round needs (the sides count) is dashed and says why, and a level that no longer has enough goes to «متنوع». «ألغاز المنطق» and «كمّل الآية» have one level in their data, and the row says that. Kinds: maths plus and minus / times and divide; the closest number general knowledge / sizes of countries; emoji food, animals, things, places; logic riddles / numbers / taller and older; the verses by juz. The best result of a kind and a level is its own; «مزيج» with «متنوع» keeps the one it had.
- **The switch** starts the round again, and the pause card says so: the two ways do not score alike.

## The party games (`PartyActivity`)

«واحد يكذب», «من كاتبها؟», «ارسم وخمّن», «على جبيني», «الكلمة المخفية» and the games of the release file share the clock of a screen (it stands still on the pause card), the people in a row with their names (`people`, `row`; `bigRow` on a page that has the room), the points after a round and the keys of the end. The drawing is one part too: a square paper, as on the phone, at the end side.

- **Pairs** (a game of the release file): the numbered things and what fits them face each other in two columns down the page; the answer puts each beside its own, joined in saffron.
- **«الكلمة المخفية»** (`LinkTable`): a wooden table from above. The words are cream cards, the word large and, from 1080 up, once more faint, small and turned for whoever sits across; an opened word has the card of an agent laid over it: people of our own cast in one colour (the passers-by with a cup of coffee, the forbidden one all dark), and the word at its foot. Every kind has its own mark as well (a ring, a diamond, a cup, a cross), so nobody needs the colour. Beside the table lies each team's pile that is still to be laid, the captain, the clock and the key in its stand (closed while anybody plays). The forbidden word has a moment of its own before the whole key is shown. The simple look has the same table and cards without people and without movement.
