# Quran games

## كمّل الآية (Finish the Verse): in the games list

One to ten phones, or one remote with a question for each side in turn. The start of a verse is shown on the TV and on every phone; each phone picks its end among four. The ends of the wrong options are the ends of other verses of about the same length. The first right pick scores 3, the second 2, the others 1; a wrong pick scores nothing. With one remote a right end is 1 point. No sound is played over the verses, right or wrong. The TV shows the surah and the verse number at the end of each question.

- Text: only `assets/shared/verses.json`, field `uthmani`, the mushaf text the project already checks against the KFGQPC / QPC Hafs text in CI (`.github/tools/verify_uthmani.py`). A verse is cut at a space only (the tests check that start + space + end is exactly the stored verse); nothing is edited, shortened or re-spelled. Ranges (`112:1-4`) are skipped; 389 of the 500 stored verses (6 to 24 words) qualify, and the game asks the ones whose end is at most 7 words (`WORDS_MOST`), so that four ends are readable from the sofa.
- No pack for the text: it is already in the app (about 500 verses). A larger text pack («quran-text», all the surahs) waits for the text to be verified in CI like these.
- Rules: the shared multiple-choice engine `EmojiGame`; items: `games/quran/QuranItems.java`; screen: `QuranVerseActivity`.
- Tester: check on a TV that the marks (waqf signs, small letters) render in the question and on the phones; a missing mark would be a font problem, report it, do not edit the text.

## من القارئ؟ (The Reciter): in the games list (4.4)

One whole verse is heard, and everyone says who recites it. One to ten people: phones or one remote.

### Respect first

- **A verse is never cut.** It plays to its end. OK on the TV, a last answer from a phone, the time: nothing stops it, and the answer waits for its end. After the pause card, an adhan or another app's sound the verse starts again from its beginning, never from the middle.
- **Nothing sounds but the verse.** The game has no tone, no music and no switch for them (`sound = false` in the activity, whatever the other games' switch says), no confetti, no jumping. The characters are calm, also at the end (`GameActivity.calm`).
- «نعيدها» plays the verse once more, before the answer or after it.
- No verse of sajdah is used. The verses were picked by hand; verses of punishment were left out.
- The card and the picture on the games page have a mushaf on its stand and no people.

### How it is played

| Way | Rules |
|---|---|
| Phones, «كل واحد لحاله» | Four names on every phone. First right 3, second 2, the others 1; wrong nothing |
| Phones, «فريقين» | Split evenly as people come in, and shown in the room. Two people are two names, not two teams (R-1843). The team's answer is what most of it chose; a tie is the one of the tied that was chosen first. A point for each right team |
| One remote, 2 to 4 teams | In turns, one verse for each, four names on the TV. Right: a point; wrong: nothing. A draw at the end: one more verse for each of the tied (docs/GAMES-REMOTE.md, «Teams in turns») |
| Alone, remote or one phone | How many you knew, and «أفضل نتيجة لك» is kept on this TV (`bestLine`) |

- «سهل» asks the best known reciters only, «صعب» all of them. The wrong names come from reciters who have the same surah in the table when there are enough, so the surah gives nothing away.
- The time to answer starts after the verse: 15 or 30 seconds, or none.
- The pause card's switch between the phones and the remote keeps the points, the teams and what is left of the round; only the question in hand is asked again.
- Rules: `games/reciter/ReciterGame` (phones), `games/remote/TeamTurns` (remote), `games/reciter/VerseGate` (the sound); screen: `QuranReciterActivity`, `ReciterVoice`. Tests: `tests/reciter_test.py`.

### The clips

- **Nothing of the recitations is in the app, in our repositories or on a server of ours.** The app has a small table of numbers (`assets/quran/reciter-clips.txt`: reciter, surah, verse, where it starts and how long it is, the file's size and rate). The TV asks mp3quran's own file for the verse's bytes only (`Range`), and keeps whole mp3 frames. The files are constant bit rate, so a time is a place in the file.
- The times come from mp3quran's own API (`api/v3/ayat_timing`), read once in development on 23 Dec 2026. Every clip of the table was then fetched once and decoded, and both cuts were moved to the quietest place of the pause beside them; a clip without a clear pause at both ends was left out, and so were surahs whose times do not follow the other reciters'.
- The table as it stands: 1080 clips of 39 reciters (674 of them of 15 of the best known), 8 to 16 seconds each verse, 14 KB packed; a hundred is about 18 MB. Proof: 120 of its clips were fetched afresh with the very bytes a TV asks for and decoded: the first and last tenth of a second are at least 13 dB under the voice in every one. Left out: files with a variable rate (one reciter whole) and three reciters with too few clear pauses.
- **Asked first.** The first time the game opens it says how many clips and how many megabytes (worked out from the table). Nothing comes before «نزّل». One hundred at a time; a stop or a cut goes on where it was; play starts as soon as the round's clips are there.
- A clip that was played is not asked again. When the hundred is finished: «نزّل الجديدة» or «احذفها بس». The first new clip is fetched before the old ones are deleted, so without a network nothing is lost, and the two hundreds are never on the TV together. When every clip of the table was used the order starts again, mixed.
- Room, 14 days unused, «خلّه دايم» and «حذف الآن»: as every pack (docs/GAMES-PACKS.md).
- A file that has changed (another size), a server that ignores `Range`, a variable rate, a page instead of sound: the clip is refused and another one takes its place. No more than 700 KB are ever read for one clip.

### The adhan and the TV's sound

The launcher is asked first whether an adhan or its dua is on; then the audio focus is asked for. When it is lost the verse stops at once and the screen says why; it comes back by itself after an adhan. When another app keeps the sound, OK asks for it again.

### The terms of mp3quran.net

Read on 23 Dec 2026 at `mp3quran.net/eng/privacy`: «we allow any visitor or developer to copy any material or use any link on the websites».

What it does **not** say: it does not name apps, or playing one verse out of a file, and it is a line of a privacy page, not a licence. So the game takes the files as they are from their own place, publishes no copy, changes nothing in the sound, names the source on its setup page and before the download («التلاوات من mp3quran.net»), and asks for one clip at a time. If they ever object, take the row `reciter` out of `GameRegistry`: nothing else depends on it.
