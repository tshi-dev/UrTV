# The link: phones that are not on the TV's Wi-Fi

`RelayLink` opens one connection out to a relay (urtv.tv) and answers the game's five questions over it, closed with a key that is only in the code on the screen. The relay cannot read a
message. There is no way over it to anything but the game (`QuizServer.api`). The whole text of the protocol lives with the website: `website/RELAY-PROTOCOL.txt`.

**In the room** (`GameActivity.lobbyOutside`, `OutsideRoom`): one choice, «جوالات من برا البيت بعد», off for every new room and remembered nowhere. While it has the focus the gold band says what
it does: the room goes through urtv.tv, closed, nobody in between can read it. On: the TV opens `wss://urtv.tv/r/<room>`, and once the relay has the room the code becomes
`https://urtv.tv/play#K`; the home's own address stays written under it. Not there after ten seconds: the home's code stays and one calm line says so, and the TV goes on trying. It ends with
the room, by the same choice, or five minutes after another app came in front. It is not offered in kids mode or behind the family lock (`AdGate.free`; no answer counts as locked).

**Whoever comes from outside is a guest.** `/api/hello` gives the room's number, the kind of page, the look, the TV's language and the game's name. The people of the home
(docs/GAMES-NUMBERS.md) are never sent, and a join that claims to be one of them loses that word (`OutsideRoom.guest`).

**The page** is `website/relay/play-page/`: its own small shell (`play.html`, `play.js`, `play.css`) and the TV's two phone pages, made into plain files by `node build.mjs <this repo>`. After a change
in `assets/quiz/play.html`, `assets/quiz/game.html` or `assets/art/people.json` run it again; `tests/play_page.test.mjs` fails while it is old.

Who was first: a phone says how long its words are on their way (`w`, at most `PhoneRoom.AGO_MAX`), the TV moves the press back by that much, never before its card. With phones from outside
(`GamePhoneRoom.far`) the first press waits 400 ms for one that was pressed earlier. It is the phone's own word: enough for a game at home, not for prizes.

Tests: `tests/outside_room_test.py`, `tests/play_page.test.mjs` and `tests/quiz_crowd.test.mjs` (twelve phones, five from outside, 60 ms on every message's way), `tests/relay_link.test.mjs` (needs the website's folder beside the repo, else it says SKIP), «fair» in `tests/PhoneRoomTest.java`.
