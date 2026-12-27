# The link: phones that are not on the TV's Wi-Fi

`RelayLink` opens one connection out to a relay (urtv.tv) and answers the game's five questions over it, closed with a key that is only in the code on the screen. The relay cannot read a
message. There is no way over it to anything but the game (`QuizServer.api`). The whole text of the protocol lives with the website: `website/RELAY-PROTOCOL.txt`.

**Not connected to a screen yet**: nothing in the app starts it. It will be off until the person turns it on, and same Wi-Fi play stays as it is.

Who was first: a phone says how long its words are on their way (`w`, at most `PhoneRoom.AGO_MAX`), the TV moves the press back by that much, never before its card. With phones from outside
(`GamePhoneRoom.far`) the first press waits 400 ms for one that was pressed earlier. It is the phone's own word: enough for a game at home, not for prizes.

Tests: `tests/relay_link.test.mjs` (needs the website's folder beside the repo, else it says SKIP), «fair» in `tests/PhoneRoomTest.java`.
