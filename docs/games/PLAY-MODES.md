# How each game is played: the remote, the phones, or both

The owner's rule (1 Dec 2026):

- **Every game can be played with phones** (the QR room). Each player sees their own secret on their own phone only: a hidden word or role, a hand, who wrote what. The TV never shows it while the round is on.
- **«نلعب بالريموت» shows in the room only for a game that can really be played with one remote.** Most games have the remote.

The registry holds the rule (`GameRegistry.PHONE_GAMES`, `REMOTE_WAY`, `remote(id)`, `SECRET`). The room's button follows the game's `remoteWay()`; it is never a list of its own. `tests/play_modes_test.py` checks each game and mode by its source and checks this table against the registry. `tests/GamesKitTest.java` runs the rules on a JVM. One remote for the party games: docs/GAMES-REMOTE.md.

In the table, «نعم» means yes and «لا» means no. The columns are: الريموت (one remote), الجوالات (phones), سر (a secret: something a player must not see).

| id | اللعبة | الريموت | الجوالات | سر | With one remote | With phones | Missing |
|---|---|---|---|---|---|---|---|
| `quiz` | الأسرع | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the question belongs to one side, the same number each, a tie gets one more question each | each phone answers against the clock; one phone alone plays for its own best | — |
| `khanat` | خمس خانات | نعم | نعم | لا | 2 to 4 teams or 2 to 10 people: answers on paper or aloud, the host marks | 2 to 10 phones, each types its boxes; the switch keeps the points | — |
| `missing-word` | الكلمة المفقودة | نعم | نعم | لا | 2 to 4 teams say the word aloud, the host judges; or alone, the best result kept | each team phone types the word | — |
| `odd-one` | واحد مو معنا | نعم | نعم | نعم | the remote goes round, «غطّوا عيونكم» before each word (`handOver`); the vote is by hands | each phone gets its own word under the finger, or «أنت اللي مو معنا»; the questions; the TV says «شوفوا كلماتكم في جوالاتكم»; the vote is from the phones | — |
| `charades` | بدون كلام | نعم | نعم | نعم | 2 to 4 teams, the actor takes the remote; the next word waits behind a cover | the word is on the actor's phone only, and ▲ never shows it on the TV; the switch keeps the points and the time | — |
| `letter-hive` | خلية الحروف | نعم | نعم | لا | two teams, answers aloud, the host picks who | 2 to 12 phones, a buzzer each; the switch keeps the board | — |
| `word5` | خمّن الكلمة | نعم | نعم | لا | the letter board on the TV, together or alone (the fewest tries are kept as your best) | one board for everyone: every phone writes in the same line; the switch keeps the board | — (the TV picks the word and nobody sees it) |
| `domino` | دومينو | نعم | نعم | نعم | the hand-over: «الباقين: غطّوا عيونكم», then «أظهر أحجاري» | each hand is on its own phone, all the time; the TV shows the table and how many tiles each one holds | — |
| `forehead` | على جبيني | نعم | نعم | نعم | 2 to 4 teams, or everyone together: a mode of «بدون كلام»: the guesser turns their back, the word is on the TV for the describers | one phone is enough: the word is on the guesser's phone, on their forehead; the TV says «الكلمة على الجوال فقط» | — |
| `author` | من كاتبها؟ | لا | نعم | نعم | — | 3 to 10 phones, each writes alone; the answers are shown without names, and every phone votes on the same card | No remote: everyone writes in secret at the same time, which needs a screen for each of them. |
| `closest` | أقرب رقم | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the question belongs to one side, which picks the nearest of four numbers | 1 to 10 phones, each types its number; one phone alone plays for its own best | — |
| `liar` | واحد يكذب | نعم | نعم | نعم | 3 to 10 people: the remote goes round to the three tellers (hand-over), everyone points on three and the host marks it | 3 to 10 phones: the secret on each teller's own phone, a vote on every phone; the switch keeps the points and the round | — |
| `emoji` | اقرأ الإيموجي | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the puzzle belongs to one side | 1 to 10 phones, four answers on each; one phone alone plays for its own best | — |
| `link` | الكلمة المخفية | نعم | نعم | نعم | the captain takes the remote while the others cover their eyes, sees the colour key alone, picks the number and hides it | the colour key is on the two captains' phones only | 4 to 10 people: two captains and at least one who guesses for each, so 4 is its real least. The switch keeps the board. |
| `night` | الذيب بيننا | لا | نعم | نعم | — | the roles, the night's choice and the morning's news, all under the finger on each phone | No remote: the whole game is a secret on every phone, and every night step would need the room's eyes closed. Least number: 3 (the first night takes nobody with 3 or 4). |
| `draw` | ارسم وخمّن | لا | نعم | نعم | — | the word is on the drawer's phone only; you draw with a finger | No remote: the phone is the pen, and a remote cannot draw. 3 people are enough. |
| `quran-verse` | كمّل الآية | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the verse belongs to one side | 1 to 10 phones, four endings on each; one phone alone plays for its own best | — |
| `reciter` | من القارئ؟ | نعم | نعم | لا | teams in turns (`TeamTurns`): one verse for each, four names on the TV, OK marks and a second OK confirms; or one person alone | four names on each phone, each alone or two to four teams; or one phone alone | — (needs its clips: 100 are downloaded after a yes, docs/GAMES-QURAN.md) |
| `who-said` | من قالها؟ | نعم | نعم | لا | teams in turns (`TeamTurns`): the words and four names on the TV, OK marks and a second OK confirms; or one person alone | the words and four names on each phone, each alone or two to four teams; or one phone alone | — |
| `maths` | سباق الحساب | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the sum belongs to one side, with four answers | 1 to 8 phones, each has a number pad; one phone alone plays for its own best | — |
| `logic` | ألغاز المنطق | نعم | نعم | لا | teams in turns (2 to 4), people (2 to 6) or one alone: the puzzle belongs to one side | 1 to 8 phones, four answers on each; one phone alone plays for its own best | — |
| `penalty` | ركلات الترجيح | نعم | نعم | نعم | two people, or two teams: the shooter presses ◀, OK or ▶ (parts 1, 2, 3) with the hand over the remote, then the keeper; the TV shows the same thing for all three keys | 2 phones are two people, 3 to 12 are two teams by turns: the shooter's and the keeper's phone have the goal, the others look at the TV | What somebody chose never leaves the TV before both are ready (`tests/PenaltyRoomTest.java`). Hidden until the release file opens it (`GameRegistry.HELD`). |

## Three people (the owner, 23 Dec 2026)

| game | the least | with three |
|---|---|---|
| «الأسرع» | 1 | three people in turns on the remote («أفراد»), or three phones |
| «خمس خانات» | 2 | «أفراد» with 3, or three phones |
| «الكلمة المفقودة» | 1 | three teams of one, or three phones |
| «خلية الحروف» | 2 | two against one, or three phones (two in one team) |
| «خمّن الكلمة» | 1 | together on one board |
| «سباق الحساب»، «ألغاز المنطق»، «اقرأ الإيموجي»، «كمّل الآية»، «أقرب رقم» | 1 | three people in turns on the remote, or three phones |
| «بدون كلام»، «على جبيني» | 2 | «كلكم سوا»: one acts (or guesses), the others guess (or describe) against the clock, in turns; the TV keeps their best result |
| «ركلات الترجيح» | 2 | two against one: each of the two shoots and keeps in turns |
| «واحد يكذب» | 3 | all three tell, and all three vote |
| «الذيب بيننا» | 3 | three phones, one wolf; the first night takes nobody |
| «ارسم وخمّن» | 3 | three phones: one draws, two guess |
| «من كاتبها؟» | 3 | three phones: two guess, the third wrote it |

The engine games (ids `e:…`, turned on by the release file) are played with phones only. They have no remote way, so their room has no «نلعب بالريموت».

The count: 19 of the 22 games can be played with one remote, and all 22 with phones. Each of the 10 secret games keeps the secret on the player's own phone. The 7 secret games that also have a remote way pass the secret round behind «غطّوا عيونكم» or a cover. The other 3 secret games (`author`, `night`, `draw`) stay phones only.

## «نلعب بالريموت» in the room

OK on the button closes the room. Then the game goes its remote way:

- **The older games** (khanat, missing-word, odd-one, charades, letter-hive, word5, domino) start at once on the remote, with the setup page's choices.
- **«الأسرع»** starts at once too, with the teams of its setup page.
- **«واحد يكذب» and «الكلمة المخفية»** start at once too, with the hand-over (the tellers' secrets, the captain's key).
- **«على جبيني»** opens «بدون كلام» behind the cover.
- **The question games** («أقرب رقم», «اقرأ الإيموجي», «كمّل الآية», «سباق الحساب», «ألغاز المنطق») start at once with who plays on their setup page: alone, teams or individuals, one question for one side in turn.

## The switch while playing (the owner, 23 Dec 2026)

The phones and the remote are changed in one way everywhere: the first row of the setup page, «نلعب بالريموت» in the room, and the pause card (Back while playing): «كمّلوا بالريموت» or «كمّلوا بالجوالات». The choice is remembered like the setup row. It is all in `GameActivity`; a game with `remoteWay()` and `lobbyChips()` has the line with nothing more to write.

- **All eighteen games with both ways keep the round** (since R-920 to R-924): names or teams, points and the place in the round. A new game that does not answer `goesOnWith` starts again, and the card says so beside the button: «الجولة تبدأ من جديد».
- **A game that can keep its round** answers `goesOnWith(toPhones)` with the least and the most phones that fit it. The card then says «بنفس النقاط», and `onSwitched(seats)` is called with the names on the phones (null: the remote). The game keeps its points, sides and questions there and asks only the question in hand again. Going to the phones opens the room over the paused round (`placeFor(i)` names the side a free seat is for); Back returns to the round as it was, and «نلعب بالريموت» in that room goes straight on with it.
- **The same name has the same points**: a phone whose name is a name of the round sits in that place, whatever order the phones come in (`GamePhoneRoom.sit`, `QuizRoom.order`); a new name takes the first free place, the one its empty seat showed. So a game must give `placeFor(i)`.
- **The card is true for each game** (`switchNote`): domino, from the phones to one remote with two people or more, says «بنفس النقاط، وأحجار جديدة»: the hands were secret, so the finished rounds keep their points and the round in hand is dealt again (`DominoGame.redeal`). Odd-one, to the phones before the vote is closed, says «بنفس النقاط، وكلمة جديدة» (`OddOneGame.again`): nobody knows whose phone would hold which word.
- **The question games and «الأسرع»**: the question that is open is asked again, one whose answer was shown is over and is not counted twice, and more questions are never ones of this round. Teams of the remote go on as teams: the phones play for them in turn and read their team; a team is right when most of its phones are (`AskRound.right`, `QuizRoom.goOn`).
- **«الأسرع» counts as the round began**: one that began on the phones counts in hundreds, so a right answer on the remote is worth 500 (`QuizTeams.worth`); one that began on the remote goes on with 3, 2 and 1. Its places without a phone stay in the list with their points and wait for that name (`QuizRoom.Player.absent`).
- **«على جبيني» and «بدون كلام»** are two screens of one round: `HeadRound` carries it in the Intent, with the turn's own words and the time that is left.
- **A round played both ways is no best result** of one of them.
- **Every phone gone is no dead end**: when they all left, or are silent for a minute, the card opens by itself on «كمّلوا بالريموت» (a game with phones only opens it too, without that line, so it never plays on alone). It closes by itself when a phone is back. When they all left there is no «متابعة» and Back stays on the card: nobody is there to go on with.
- **«العب من جديد» on the phones** starts at once only when everyone is still here (`allHere()`); else the room opens anew.
- **A draw on the remote that goes on on the phones** is one more question there: only the tied can win it, one point (`TeamTurns.forAll`, `drawn`).
- **A remote way on a screen of its own** («على جبيني») gives `phonesWay()`, which opens the game with the extra `room`.

The phone room on a phone is per token: a phone gets only its own seat's card (`GamePhoneRoom.stateFor`), so a player cannot read another player's secret.
