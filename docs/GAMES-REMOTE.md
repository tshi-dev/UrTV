# «ريموت واحد»: the one-remote way of the games

The first row of a game's setup page is «كيف تلعبون؟» (**ريموت واحد** / جوالات), kept per game like any chip. The same game goes on the other way from the phone room («نلعب بالريموت») and from the pause card («كمّلوا بالريموت» / «كمّلوا بالجوالات»); docs/games/PLAY-MODES.md says for each game whether the points stay. Nothing here adds content: every question comes from the game's own bank, verses file or generator, read in memory through `GameBundles` as before.

The owner's rule of 23 Dec 2026 for the question games: **the question belongs to ONE team**. Its card is lit and the others are dim. The first OK marks an answer, the second on the same one confirms it (moving or Back takes the mark away): the same key does both, nothing opens over the question, and a slip of the thumb costs nothing. Right is one point; wrong costs nothing and shows the right answer. Every side gets the same number of questions; a tie at the top gets one more each, up to three times. The time is a guide with one soft tone, or off («بدون وقت»). «لحالي» plays alone for the best result kept on this TV; «أفراد» is two to six people in turns.

| Game | One-remote way | Code |
|---|---|---|
| الأسرع, سباق الحساب, ألغاز المنطق, اقرأ الإيموجي, كمّل الآية | the question belongs to one team, four answers | `GameTurns` over `QuizTeams`; `QuizActivity`, `AskActivity` |
| أقرب رقم | the same, with the nearest of four numbers (from small to big; the answer shown is the exact one) | `ClosestActivity`, `ClosestGame.options` |
| على جبيني | «ولّ ظهرك للتلفزيون» (the guesser), then the word stays on the TV for everyone else and the clock starts; OK = «صح» and the next word, ◀ = «تخطّي» | `CharadesActivity` (`behind`), `CharadesGame.behind` |
| واحد يكذب | the remote goes to each of the three tellers (the kit's hand-over: «احكِ قصة حقيقية» or «اكذب»), they tell, the room points on three and the host marks who has the most fingers, or «ما اتفقنا». One verdict for everyone but the liar | `LiarActivity`, `LiarGame.room` |

This replaced «نادوا الجواب» (everybody called the answer, the host picked who was first) and the paper of «أقرب رقم»: the host had to judge and one loud person played alone.

**Constants the owner may change** (one line each): `LiarGame.FOUND` (1), `LiarGame.HIDDEN` (2), `LiarGame.MIN_PLAYERS` (3), `QuranVerseActivity.WORDS_MOST` (7: a verse whose end is longer is not asked, it would not stand on one line).

Look: docs/GAMES-LOOK.md. Tests: `tests/remote_modes_test.py`, `tests/quiz_test.py` (the turns), `tests/new_games_test.py` (each game's rules).
