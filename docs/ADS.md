# The two ads · الإعلانان (4.4)

Two friends' websites have a small ad in UrTV: **Takka** (takkagames.com) in the games list, and **Zadhm** (zadhm.com) in «تلاوة» and at the top of the settings.
Every ad says «إعلان». Nothing is fetched, counted or sent for them: the TV never opens the website, the person scans a QR code with a phone.

| Where | What | Code |
|---|---|---|
| The games list (`QuizGamesActivity`) | Takka's banner in the first line's place, the games under it | `TakkaBanner`, `TakkaLogo` |
| OK on it | Takka's page: the logo's intro, the slogan, five games' names, the QR code | `TakkaActivity` |
| «تلاوة» (`tilawah.MainActivity`) | Zadhm's banner in the empty corner | `ZadhmBanner` |
| The settings (4.3.2, football, «كنبة») | Zadhm's thin line over everything | `ZadhmLine` (screensaver app) |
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
- an ad is never pushed in once a key was pressed: it waits for the next time the screen opens.

## The remote

The first focus is what it was before: a game, a reciter, a setting. An arrow up reaches the ad, an arrow down gives the focus back, the arrows that lead nowhere stay on it.
On a page the X has the focus; it and Back close the page, and the ad behind it has the focus again.
**No ad's view names a next focus** (`nextFocusUpId` and the rest), itself least of all: that froze Android 8.0 (`FocusLoop`). In the 4.3.2 settings the top buttons lead up to `R.id.ad_line` instead.

## Movement

`AdKit.Move` is the one clock. It sets places, sizes, turns and alpha only. Takka's logo comes once, then its clock turns and rings (in silence) every nine seconds; Zadhm comes once and stands still.

- only while the screen is in front and the view is on it: `onPause` stops it, and so does leaving the window;
- not when the TV's animations are off, not with «الوضع الخفيف» or on a weak TV, not while the Quran, the radio or an adhan plays (asked again every half second of a move): the finished picture stands there instead;
- no sound, ever. The confetti on Takka's page is for TVs with normal memory only.

## The drawing

The sizes are the approved drawing's, in pixels of a 1920 wide screen (`AdKit.Box`), so 720p is the same picture and the TV's large font changes nothing in an ad.
In English the layout mirrors; the ads' own Arabic words stay, and TalkBack reads an English description. The words are vector pictures made from three open fonts by
`.github/tools/make_ad_words.py` (no font is shipped); the QR codes come from the app's own `QrCode`. `AdKit.java` is the same file in both apps.

## The «tvOS» settings

They have no line yet. The hook is `SettingsActivity.adPlace()`: give that screen `ZadhmLine.ROOM` at its top, as `adRoom` does, and take `ts == null` away.

Test: `python3 tests/ads_test.py`.
