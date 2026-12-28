# The games' sound effects

Short real effects, no music and nothing like it. Every one is cut from a recording whose own page gives it away (**CC0 1.0**, https://creativecommons.org/publicdomain/zero/1.0/): each page was opened and read on **23 December 2026**. No account, no payment, no «royalty free», nothing made by a voice or sound service. CC0 asks for no credit; the names are here so that anyone can check.

| Our file | What it is | Recording, author, date | Page | Where it plays |
|---|---|---|---|---|
| `tile1` `tile2` `tile3` | a stone domino put on a table | «domino stone on the table.WAV», Millavsb, 27 Aug 2013 | https://freesound.org/s/197867/ | «دومينو»: a tile is placed; never the same one twice running |
| `shuffle` | dominoes shuffled | «domino shuffle.WAV», Millavsb, 27 Aug 2013 | https://freesound.org/s/197868/ | «دومينو»: a round is dealt |
| `draw` | one domino slides over the others | the same recording | https://freesound.org/s/197868/ | «دومينو»: a tile is drawn |
| `howl` | one real wolf, far away | «Cooper Creek 20160313_014852 solitary wolf howl very clear», betchkal, 30 Dec 2019 (Wrangell-St. Elias, Alaska) | https://freesound.org/s/500646/ | «الذيب بيننا»: the night begins |
| `crickets` | crickets at night | «Crickets Ambient Noise - Loopable», Wolfgang_, 3 Sep 2021 | https://opengameart.org/content/crickets-ambient-noise-loopable | «الذيب بيننا»: after the howl |
| `rooster` | a rooster | «Rooster Crow 1», BenjaminNelan, 26 Jul 2018 | https://freesound.org/s/435508/ | «الذيب بيننا»: the morning |
| `flip` | a card put on a table | `card-place-1` of «Casino Audio» 1.1, Kenney | https://kenney.nl/assets/casino-audio | «واحد مو معنا» and «الذيب بيننا»: who it was; «الأسرع», «من قالها؟», the question games and the party games: a new question, turn or answer; the five older games: a new letter, statement, word or turn, a hexagon's question, an answer turned over, a guess taken (at half volume) |
| `tap` | a knock on wood, soft | «Wood Knock», Mrguff, 2 Dec 2016 | https://freesound.org/s/369710/ | «واحد مو معنا» and «الذيب بيننا»: a vote came in; «من قالها؟», the party games and the question games with phones: an answer came in; «الكلمة المفقودة», «خمس خانات» and «بدون كلام»: a phone sent its word or is ready (at two fifths); «خلية الحروف»: the first phone on the buzzer (at seven tenths) |

The Freesound recordings were taken from the page's own public preview (the site's high-quality ogg, the same licence): the original files need an account, and we made none.

## What was done to them
`games/sounds/make_sounds.py` cuts them (the seconds of every cut are in it) and writes `assets/sounds/*.ogg`: one channel, 32 kHz, a low cut, faded in and out, and one loudness (the loudest tenth of a second at -20 dBFS RMS, no peak over -3 dBFS before encoding). The wolf's howl is about eight seconds long; its beginning and its end are joined over half a second, the beginning played 6 % slower so that both have the same pitch there. The recordings themselves are not in the repo.

| File | Seconds | Peak dBFS | Loudest 100 ms, dBFS RMS | Bytes |
|---|---|---|---|---|
| `tile1` | 0.32 | -3.1 | -20.9 | 6176 |
| `tile2` | 0.35 | -2.9 | -21.8 | 6167 |
| `tile3` | 0.33 | -2.8 | -20.9 | 6255 |
| `shuffle` | 1.50 | -3.4 | -20.3 | 18561 |
| `draw` | 0.52 | -3.6 | -20.3 | 8866 |
| `howl` | 3.06 | -15.1 | -20.0 | 23913 |
| `crickets` | 1.70 | -8.5 | -20.3 | 15660 |
| `rooster` | 2.10 | -10.2 | -20.0 | 19431 |
| `flip` | 0.43 | -3.5 | -20.2 | 6600 |
| `tap` | 0.30 | -4.6 | -20.0 | 5356 |

Together 116985 bytes (the limit is 250 KB, `tests/game_sounds_test.py`).

## When they play
- `GameSounds.java`: a SoundPool with the usage GAME. A game names its effects (`GameActivity.effects()`); they are read when it opens and freed when it closes. Another screen in front stops them.
- The game's own «الصوت» switch rules them, with the older tones.
- **Never while the Quran, the radio or an adhan plays.** That is asked each time the game comes to the front, the same way the ads ask (`AdGate.quiet`); until the answer is «nothing plays» all is silent, and a change while the game is open silences them at once.
- **Never in the Quran games** (`quran-verse`, the reciter): they name no effect, and the test keeps it so.
- **Silent on a wrong answer** in «الأسرع», «من قالها؟», the question games and the party games.
- The four tones of `QuizSound` stay where no effect fits: the clock's tick, the pass in dominoes, the points and the end; in «خمس خانات», «الكلمة المفقودة», «بدون كلام», «خلية الحروف» and «خمّن الكلمة» also a right answer, a key that does nothing, and the end of the time. They keep every rule above, in every game: only `GameSounds.tone` plays them (`GameActivity.play`).

## The iftar cannon (4.5)
`android/launcher/src/main/res/raw/iftar_cannon.ogg`, made from nothing by `.github/tools/make_iftar_cannon.py`: a soft, far boom. 2.5 seconds, peak -14 dBFS, its loudest 100 ms
about -23 dBFS RMS, silent by 2.4 s (`tests/iftar_cannon_test.py` measures the file itself). It is not a game's sound and `GameSounds` never plays it: only `tilawah/MusicService`
does, once an evening in Ramadan, just before a Maghrib adhan that sounds, at that adhan's own volume (`IftarPlan.cannon`, `IftarCannon`).

## Recordings (none yet)
A person's voice is not an effect: it has its own folder, `assets/recordings/`, one mp3 file each. The app shows no sound button until the file is there.
- `waseela.mp3`: «دعاء الوسيلة», the button on its card after the adhan (the screensaver and the home).
- `adhkar.mp3`: «أذكار الصباح والمساء», the same player; its button on the adhkar card comes with the file.

Only a recording whose reader or publisher allows it in a free, public app. Write here who reads it, where it is from and its licence. After adding one: `python3 src/build.py`, then the two apps.
