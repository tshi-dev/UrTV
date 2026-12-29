# The two ads · الإعلانان (4.4)

Two friends' websites have a small ad in UrTV: **Takka** (takkagames.com) in the games list, and **Zadhm** (zadhm.com) in «تلاوة» and at the top of the settings.
Neither is paid for, so nothing says «إعلان» (the owner, 23 Dec 2026); should one ever be paid for, its label comes back first. Nothing is fetched for them and the TV never opens the website: the person scans a QR code with a phone. How often they are shown,
opened and scanned is added up without a name or an id, and has a switch: [COUNTS.md](COUNTS.md).

| Where | What | Code |
|---|---|---|
| The games page (`QuizGamesActivity`) | Takka's small banner beside the title, 800 x 128: the whole logo with its clock, «ألعاب تفهمك», «اضغط لمزيد من التفاصيل», and a game's name in the website's own box | `TakkaStrip` |
| OK on it | Takka's page: the logo's intro, the slogan, nine games' names in the order its owner gave, the QR code | `TakkaActivity` |
| «تلاوة» (`tilawah.MainActivity`) | Zadhm's banner in the empty corner | `ZadhmBanner` |
| The settings (4.3.2, football, «رَحب», «قائمة وصورة») | Zadhm's thin line over everything | `ZadhmLine` (screensaver app) |
| OK on either | Zadhm's page: the logo, the slogan, a phone's picture, the QR code | `ZadhmActivity` (home app) |

## Leave one out of a release

One constant each. `false` takes the ad out of every place, its page too:

- Takka: `AdGate.TAKKA` (`android/app/.../AdGate.java`)
- Zadhm: `AdRule.ZADHM` (`android/launcher/.../AdRule.java`), the settings' line with it

## Who sees them

`AdRule` (no Android in it) decides, in the home app, from the family's own settings. The screensaver app asks for it: one row (`takka`, `zadhm`, `playing`) at
`content://sa.urtv.home.nowplaying/ads`, read only, behind the permission the two apps already share.

- never in kids mode;
- Takka: not when the family lock closes «تلفزيونك» (the games are inside it); Zadhm: not when it closes «تلاوة», and not in a build without «تلاوة». A lock opened with the PIN still counts;
- the home app is there but gives no answer: no ad. No home app on this TV at all: no kids mode and no lock exist, so the games list may have its ad;
- «الوضع البسيط» (until 4.3 «UrTV النظيف») on: no line in the settings (`AdRule.line`). The ads in the games list and in «تلاوة» stay;
- a page asks again at every return to it and closes at once when it may no longer be there;
- an ad is never pushed in once a key was pressed: it waits for the next time the screen opens.

## The remote

The settings open on their ad (the owner, 27 Dec 2026), once for each opening and only when no key was pressed yet; opened at one place of theirs (a card, a search) they stay there.
The games page opens on a game, the one played last (since 29 Dec 2026, R-1367: OK right after it opened started the ad); its banner comes a moment later and never takes the focus, and a return from a game stays on that game. «تلاوة» opens on its reciter. An arrow up reaches the ad, an arrow down gives the focus back, the arrows that lead nowhere stay on it.
On a page the X has the focus; it and Back close the page, and the ad behind it has the focus again.
**No ad's view names a next focus** (`nextFocusUpId` and the rest), itself least of all: that froze Android 8.0 (`FocusLoop`). In the 4.3.2 and the «قائمة وصورة» settings the top buttons lead up to `R.id.ad_line` instead,
and no button there names itself: at an edge the way is empty and the key ends (`TvosHub.ends`).

## Movement

`AdKit.Move` is the one clock. It sets places, sizes, turns and alpha only. Takka's logo comes once on its page; on the small banner it comes once, then its clock's hands spin, stop on 12 exactly and its bells ring every 6 seconds (`TakkaStrip.EVERY`) and the next game's name comes into the box, each time after a fresh question. Zadhm comes once and stands still.

- only while the screen is in front and the view is on it: `onPause` stops it and takes back a start that still waits, and so does leaving the window;
- not when the TV's animations are off, not with «الوضع الخفيف» or on a weak TV, not while the Quran, the radio or an adhan plays: the finished picture stands there instead;
- what plays is never remembered. A move first asks (`AdKit.Quiet`) and starts only when a fresh answer says nothing plays; no answer in 1.5 s, or nobody to ask: it stays still. `MusicService.announce` tells every change
  (`Ads.playbackChanged`: in the home app directly, to the screensaver app by a notification on the `ads` address), and the change itself stops the move;
- no sound, ever. The confetti on Takka's page is 12 small views that are only moved, turned and faded, for TVs with normal memory only.

## The drawing

The sizes are the approved drawing's, in pixels of a 1920 wide screen (`AdKit.Box`), so 720p is the same picture and the TV's large font changes nothing in an ad.
In English the layout mirrors; the ads' own Arabic words stay, and TalkBack reads an English description. The words are vector pictures made from three open fonts by
`.github/tools/make_ad_words.py` (no font is shipped); the QR codes come from the app's own `QrCode`. `AdKit.java` is the same file in both apps.

## The settings «قائمة وصورة»

There the line is a row of that screen: its width (the list and the preview together), a row's height and glass, white with dark words in focus, dark in its day look. The title, the list and the preview start 92 lower.

## The small banner on the games page

`TakkaStrip(context, display, medium)` takes the page's two fonts. It stands at the drawn place less `PAD` on each side, `W + 2 * PAD` by `H + 2 * PAD` (its ring needs the room), only when `AdGate.ask` answered `takka`.
It is the last of the title's buttons: up from the games, then along the line. The page keeps the keys: `focus(has, ring)` shows the ring, OK opens `TakkaActivity`, and `start()` / `stop()` say whether the page is in front. Its two ends lie side by side, each round at its own corners.

Test: `python3 tests/ads_test.py`.
