# «من قالها؟» (`who-said`, "Who said it?")

A known saying or a line of verse, and who said it among four names. One to ten players.

- **The ways to play**: phones (each alone, or two teams; a team's answer is the one most of it chose), one remote with two to four teams in turns, and one person alone with a phone or the remote (own best per kind and number of questions). The switch between phones and remote keeps the points and asks only the question in hand again. The rules are the shared ones: `games/remote/PhoneChoice` and `games/remote/TeamTurns`; the screens' shared part is `ChoiceActivity` (docs/GAMES-REMOTE.md).
- **Points**: with the remote, right is one point and wrong is nothing. On phones each alone, the quickest right answers get 3, 2, 1; a team gets one.
- **What is asked** is chosen on its own page after «ابدأ» («وش تبون؟»): Saudi words, poetry, proverbs, the world, or a mix. It is remembered.
- **The question fits the item** (`WhoSaidGame`): a saying asks «من قالها؟», a verse «من قائل البيت؟», a proverb «من قالها أول؟» and its answer is «يقال إن أول من قالها», a song «من كتب الكلمات؟», a line from a book «من كتبها؟». The bank decides, never the screen.
- **Respect**: kings, scholars and poets are here by name only: no picture or drawing of a real person, no joke, no sad sound, no mark of a mistake. A wrong answer shows the right name and the line about it, in silence. Keep this when you change the screens.
- **No repeats** (`Deal`): one person is the answer once in a round while the chosen kind still has somebody else (17 of the 71 verses are al-Mutanabbi's). Inside that, what this TV has not asked comes first, then what was asked longest ago; so a question comes back early only when every new one is by somebody the round already had. The right name stands equally often in each of the four places.
- **In English** the words and names stay Arabic, and the setup says so.

## The content

`assets/games/who-said.gb` is packed as every other game's data (docs/GAMES-DATA.md): `q` the words (a verse has ` / ` between its halves), `a` the right name, `w` three others, `k` the kind, `about` one line. It is made by `games/tools/build_who_said.py`, which also writes `docs/games/WHO-SAID-SOURCES.md` (number, kind and source, not in the app). Fewer than 20 good items means a broken file, and the game says «قريبًا».

Tests: `tests/who_said_test.py` (the rules on a JVM, the bank, the wiring).
