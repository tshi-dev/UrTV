# The day's sums · إحصائية الاستخدام (4.4)

So that we know which games people play, and what the two ads (docs/ADS.md) are worth, a TV adds up a few numbers and sends the sums once a day.

**What is sent** (`CountRule.body`, one small `POST https://c.urtv.tv/c`), whole numbers only:

| Name | What |
|---|---|
| `play.<game>` | how many times the game began |
| `people.<game>` | how many phones were in it, all rounds together (nothing with the remote alone) |
| `ad.takka.shown`, `ad.zadhm.shown` | how many times the ad came on the screen |
| `ad.takka.open`, `ad.zadhm.open` | how many times its page was opened |

**What is not:** no id of the TV or of a person, no name, no answer, no score, no city, no model, no version, no time of anything. The request carries the TV's IP address, as every request
does: our service uses it to refuse a flood and does not store it, and it passes through Cloudflare's network. The service also adds one to `tvs` for each day's sums that come in, so that we know how many TVs the numbers are from. What is kept is one sum a day of all TVs together, so what one TV did cannot be read from it.

**When:** the first time the screensaver starts or the games page opens on a new day (`Counts.sendIfDue`), so the display is on. Nothing to say, nothing is sent. With no answer the sums wait on the
TV, and it tries again after six hours at the earliest. If an answer is lost on its way, that day's sums may be counted twice.

**The switch:** «إحصائية الاستخدام» in the settings, under «تحديث تلفزيوني», on by default. Off throws away what is on the TV, in both apps, and from then on
nothing is added and nothing is sent.

**The QR codes:** the codes on the two ads' pages lead to `https://c.urtv.tv/a/takka` and `/a/zadhm`, which add one to `ad.<name>.scan` and send the phone on to the website. With the switch off
they lead to the website itself.

**The service** is ours, on Cloudflare: one table of (day, name, sum). No public address reads the numbers; only the owner sees them, on a page of their own that opens to nobody else. The betas of 4.4 knew it as `c.zadhm.com`, which stays the same service. It takes known names only, with a
limit for each (what is over it is not counted), so a faked request stays small; the numbers are still what TVs say, not a proof.

Zadhm's banner in «تلاوة» and its page are in the home app: it keeps two sums that only grow, and the screensaver app reads them with the ads' answer (`zadhm_shown`, `zadhm_open`). A new game is
counted by its id in `GameRegistry` (`countId`), once from its first screen to its result (a switch between the phones and the remote in the middle is the same round, `GameActivity.restart`); the service must know the id too. The downloaded engine games are not counted.

Code: `CountRule`, `Counts` (screensaver app), `Ads.count` (home app). Test: `tests/counts_test.py`.
