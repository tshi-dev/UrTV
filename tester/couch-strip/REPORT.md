# Home card strip runs under the app bar (4.4, build 731) — reported by the owner, 9 Dec

![overlap](overlap.png)

**Seen:** layout «كنبة», glass clock, apps style «تكبير وظل» (tiles), 5 tiles, 1080p. The card above the apps reaches under the tray,
and the focused (enlarged) tile touches it. Same before and after 438-test.

**Cause:** CardBox.row (big-clock path) ends the strip for the icons' row (112 px icons). The tiles' tray is 58 px taller at 1080p.

**Fix:** branch work/couch-strip-tiles, commit 2260b4571 (from next). The strip ends higher by the difference; the icons' row is unchanged.
New case in tests/glass_clock_rule_test.py. glass_clock_rule, card_box, clean_prayer_card, apps_look pass.
glass_dock_test fails with and without the change.

**Not checked:** no APK built, not seen on a TV. The strip becomes shorter (about 208 to 150 px at 1080p), so a card may be cramped.
Also: CardFit marks «stocks» as not fitting «كنبة», yet this TV shows it there (set by command or settings import).
On Windows glass_clock_rule_test needs JAVA_TOOL_OPTIONS=-Dstdout.encoding=UTF-8.
