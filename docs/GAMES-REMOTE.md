# «ريموت واحد»: the one-remote way of the games

The first row of a game's setup page is «كيف تلعبون؟» (**ريموت واحد** / جوالات), kept per game like any chip. The same game goes on the other way from the phone room («نلعب بالريموت») and from the pause card («كمّلوا بالريموت» / «كمّلوا بالجوالات»); docs/games/PLAY-MODES.md says for each game whether the points stay. Nothing here adds content: every question comes from the game's own bank, verses file or generator, read in memory through `GameBundles` as before.

The owner's rule of 23 Dec 2026 for the question games: **the question belongs to ONE team**. Its card is lit and the others are dim. The first OK marks an answer, the second on the same one confirms it (moving or Back takes the mark away): the same key does both, nothing opens over the question, and a slip of the thumb costs nothing. Right is one point; wrong costs nothing and shows the right answer. Every side gets the same number of questions; a tie at the top gets one more each, up to three times. The time is a guide with one soft tone, or off («بدون وقت»). «لحالي» plays alone for the best result kept on this TV; «أفراد» is two to six people in turns.

| Game | One-remote way | Code |
|---|---|---|
| الأسرع, سباق الحساب, ألغاز المنطق, اقرأ الإيموجي, كمّل الآية | the question belongs to one team, four answers | `GameTurns` over `QuizTeams`; `QuizActivity`, `AskActivity` |
| أقرب رقم | the same, with the nearest of four numbers (from small to big; the answer shown is the exact one) | `ClosestActivity`, `ClosestGame.options` |
| على جبيني | «ولّ ظهرك للتلفزيون» (the guesser), then the word stays on the TV for everyone else and the clock starts; OK = «صح» and the next word, ◀ = «تخطّي» | `CharadesActivity` (`behind`), `CharadesGame.behind` |
| واحد يكذب | the remote goes to each of the three tellers (the kit's hand-over: «احكِ قصة حقيقية» or «اكذب»), they tell, the room points on three and the host marks who has the most fingers, or «ما اتفقنا». One verdict for everyone but the liar. Two people: the one who tells chooses in secret with the remote which of three stories is made up, the other picks one | `LiarActivity`, `LiarGame.room` |
| ركلات الترجيح | the shooter chooses with ◀, OK or ▶ under the hand, then the keeper; the TV gives nothing away until both have | `PenaltyActivity`, `PenaltyGame` |

This replaced «نادوا الجواب» (everybody called the answer, the host picked who was first) and the paper of «أقرب رقم»: the host had to judge and one loud person played alone.

**Constants the owner may change** (one line each): `LiarGame.FOUND` (1), `LiarGame.HIDDEN` (2), `LiarGame.MIN_PLAYERS` (3), `QuranVerseActivity.WORDS_MOST` (7: a verse whose end is longer is not asked, it would not stand on one line).

## Teams in turns: `TeamTurns` and `TeamTurnView` (4.4)

For a game with a few answers to choose from. «من القارئ؟» and «من قالها؟» (docs/GAMES-WHO-SAID.md) use it.

- **The rules** (`games/remote/TeamTurns`, plain Java): the sides take turns, one question each, the same number for every side. Right is one point, wrong is nothing. The first OK marks an answer and a second OK on the same one confirms it: no extra window opens, and a slip costs nothing. When the time is over what was marked counts. A draw for the first place: one more question for each of the tied, once. One side alone has no draw.
- **An answer that has to wait**: `ask(options, right, true)` holds the answer (a verse that is still heard), `release()` lets it come, `hold()` holds it again.
- **The picture** (`TeamTurnView`): the sides at the two edges with their characters, the one whose question it is lit, the others dim; the head line, up to four options, one line that says what to do, one extra button. The game draws its ground and its own piece between `TOP` and `FOOT`, then calls `ask(...)` or `answer(...)`, and gives its keys to `keyAsk` / `keyAnswer`.
- **The switch** (docs/games/PLAY-MODES.md): `new TeamTurns(sides, each, points, first)` starts from the points the phones had.
- **The same game on phones** (`games/remote/PhoneChoice`, plain Java): everyone answers on their own phone, alone (3, 2, 1 for the quickest right ones) or in two teams (the answer most chose, one point).
- **The screens' shared part** (`ChoiceActivity`): the sides, the two rule engines and the move from one to the other, who plays at the foot. The ground, the team cards, the setup, the pause card, the end on its blocks and the best result are the kit's (`gameGround`, `sides`, `stage`, `bestLine`).
- **`QuizTeams` (under `GameTurns`) stays beside `TeamTurns`**: it keeps its own questions and clock, its draw goes on up to three times and also at nil-nil, and it cannot wait for a verse to end; one class for both would need a switch for each of these. A new game of four choices extends `AskActivity`.
- Tests: `tests/reciter_test.py`, `tests/who_said_test.py`.

Look: docs/GAMES-LOOK.md. Tests: `tests/remote_modes_test.py`, `tests/quiz_test.py` (the turns), `tests/new_games_test.py` (each game's rules).
