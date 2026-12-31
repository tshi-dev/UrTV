# اللعب بالجوالات (4.3.3, phase 1)

One row, «كيف تلعبون؟» (ريموت واحد / جوالات), the FIRST row of the setup of the seven older games, **kept per game** like every chip (the list has no phones filter and no extra). «ريموت واحد»: nothing changes, one remote, the hand-over screen, no socket.

## What the person sees
- The games list has no filter: the tile says «ريموت», «جوالات» or «ريموت أو جوالات», and the choice is made on the game's own page (docs/research/GAMES-FLOW.md).
- With the switch on, «ابدأ» opens a lobby: the QR, the four-digit room code, the address, the phones that came in (as many as 12). Start needs 3 phones
  for «واحد مو معنا» (10 at most) and 2 for «بدون كلام». The phones are the players, in the order they came; their names are the players' names.
- **دومينو**, whole on the phone (4.4): each phone holds its own tiles from the deal to the end of the round, also while it waits. On its turn the tiles that fit light up, a tap plays; a tile that fits two different ends asks «أي طرف؟»; with none that fits there is one button, «سحب» or «تمرير». The TV shows the table, the people, how many tiles each one holds and whose turn it is, and never a tile that has not been played. A phone that is gone: OK on the remote plays one move for it.
- **واحد مو معنا**, whole on the phone (4.4): every phone gets its own word at once (the one outside gets «أنت اللي مو معنا»), and the word is on the screen, and in the page, only while the finger holds the box. Then «شفتها». The one who asks picks one of three ready questions or asks aloud, and taps «خلصنا»; the own word stays one press away. The vote is by faces, with «صوّت» to confirm (never your own, or «ما أدري»). The TV counts when all have voted, or on «عدّوا الأصوات»; a tie, or no name, is «ما اتفقنا». After the vote the first connected phone has the button that goes on. The remote can do every step too.
- **بدون كلام**: the turns go round the phones. The actor's phone shows the word (a secret card, «شفتها» starts the clock), then the word with
  «صح», «تخطّي» and, in «وصّف» with fouls on, «مخالفة». The TV never shows the word in this mode, not even on «شوف الكلمة».
- **الكلمة المفقودة**: each phone is a team (1 to 4), named by the phone's name. The statement with its blank goes to the phone of the team whose turn it is, which types the word (a «text» card; spelling variants meet: أ ا، ة ه، ى ي، «ال»، marks). A right word is marked right at once; any other word goes to the host's «صح / خطف / خطأ» buttons with what was typed beside it. Time up, the hint and the steal work as with one remote.
- **خمّن الكلمة**, together on one board (4.4): every phone has the 31 letters, «حذف» and «إدخال» and writes in the SAME line (a `keys` card). The TV keeps the line, shows each letter as it comes and writes it back to all the phones (`more`); a new row is a new card, so a late tap never lands in it. One phone can write while the rest look at the TV, and the remote's keyboard still works. No turns, no winner among them.
- **ركلات الترجيح**: the shooter's and the keeper's phone show the goal in three parts; a tap marks one, «جاهز» sends it, and the choice goes off the phone. The others look at the TV. A page from before this game shows three plain buttons (a `pick` card; `x.goal` is only for the drawing).
- **Every other card** (a word, buttons, a choice, a form, a wait) stands on the ground the game has on the TV (`gd` in the state), with the words at the top and what a thumb taps at the bottom.
- **Each phone reads its own language** (4.4): the phone's page asks with `l=en` or `l=ar` (its browser's language; a phone in neither reads the TV's, `?tv=en` in the code), and every word of the game on it follows that, not the TV: the TV writes both languages into a card (`S.p("…")`, `S.both(() -> …)`) and `stateFor` gives a phone its half. The questions, the words to draw or guess and what people wrote stay in the language of the round; a name the TV gave («الصقور», «لاعب ٢») goes through `phoneName(…)`. `tests/games_last_test.py` refuses a card written with `S.t`.
- **Joining**: a name and one of 52 characters (docs/GAMES-LOOK.md); a character someone has is off, and two people on the same one at once: the second chooses again. With «الشكل البسيط» on the TV: a name and a colour.
- «الأسرع» is unchanged (its own room and page, docs/QUIZ.md).

## The start, a phone that leaves, and old taps

- «ابدأ» goes through `GameActivity.takeSeats` in every game: `GamePhoneRoom.start(min, max)` counts who is here, checks the limits, drops the seats that were left and gives the names, all in one step under the room's lock. The lobby draws and counts `sitting()`, never the seats that were left.
- **Whose turn** («بدون كلام», «على جبيني»; `PhoneTurn`): a phone that left has no turn. One that is only silent still gets it and has about 20 s to wake, then the turn goes to the next phone. In the middle of the acting a sleeping phone keeps the word (the remote marks).
- A phone that left the lobby gets its seat back only while there is room; in play its seat waits for it.
- An answer belongs to one card. `card()` empties the inbox, and a screen that shows a card and reads the answer in the same place keeps the card's number and asks `reply(seat, card)`: an answer from an earlier turn, round or game counts for nothing. New cards go out before anything is read.
- Whoever has the buttons (the host, the judge) is part of what decides that the cards are sent again, so when that phone goes the next one gets the buttons.
- Words with a player's name fit everyone: «الجولة لـ ريم», never a verb of a man («فاز ريم»). `tests/phone_room_test.py` looks for it.

## Next phases
The list in `PHONE_GAMES` grows as each game gets the switch («الكلمة المفقودة», «خلية الحروف», «خمّن الكلمة», «خمس خانات», «دومينو»).

## Security (the same model as docs/QUIZ.md)
- `GamePhoneRoom` is a second `PhoneRoom` behind the same `QuizServer`: the local network only (a private address), a 4-digit random room code from a
  SecureRandom, 16-character tokens, 3 s per request, 1 KB bodies, 4 connections per address, five wrong codes lock an address for a minute, 20 joins a
  minute for the room, 5 answers a second per phone (12 on a `keys` card). No route does anything outside the game. Nothing is written to disk.
- A phone gets only its own card. A card carries an id: an answer for a card the TV has already replaced is refused («stale»). A vote cannot be for
  yourself or out of range, a secret is answered once, an actor's buttons are only the ones the card offers.
- `tiles`, `hold` and `say` cards carry what one phone draws in `x`, written by the TV: a hand goes to its owner alone, and nothing says who the odd one is before the TV shows it. One answer per card, so two taps at once count once.
- Names: letters, digits, single spaces, 12 characters, nothing that reads as a link. Once the game starts nobody new can join; a known phone can come back.
- The room closes with the game's screen (Back from the lobby, leaving the game): first the room, and its server 2 s later, so every phone hears «أُغلقت الغرفة». While the TV shows the code the lobby takes phones with no time limit; behind another screen (HOME) it stops taking new ones after 10 minutes, until the code is shown again. A phone that goes away is not waited for forever: the host can go on.

## Files
`PhoneRoom` (what the server needs), `GamePhoneRoom` (the rules of the room: seats, cards, answers), `PhonePlay` (opens the room and the server),
`assets/quiz/game.html` (the phone page), `GamePeople` (the characters' ids, and the page with the drawings in it), `GameActivity.drawPhoneLobby`. Tests: `tests/phone_room_test.py` (JVM),
`tests/game_phone_page.test.mjs` (the page in a browser against the real room and server).

## Not in phase 1
The other games (the rest stay on one remote), the phone as a keyboard, a different number of players than phones, rejoining a game in play with a new
phone, «الأسرع» inside the new room.
