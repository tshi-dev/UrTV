# Layout QA: every shot of the layout pass, and what a picky designer would still say

The rules are [LAYOUT.md](LAYOUT.md). The shots are the «Layout shots» workflow's (`.github/workflows/layout-shots.yml`, emulator 1920 × 1080,
both apps' debug builds, the owner's apps as stubs under their real names). They are on the `data-layout` branch, one folder per commit:

| Set | Folder | What it is |
|---|---|---|
| Before | `data-layout/1201-1615-14b04ad` | base rc8 (a0562984) with only the workflow added |
| After, round 1 | `data-layout/1201-1628-662456c` | the grid, the frosted cards, the dock, the settings' fade |
| After, round 2 | `data-layout/1201-1643-2f20122` | the side cards sized to content, the stocks in their slot, the light clock as ink |
| After, round 4 | `data-layout/1201-1657-63f7d55` | the column never cuts a card; the next game on one line. **0 rules broken (228 checks)** |
| After, final | `data-layout/1201-1710-592ea92` (and `latest`) | the dock's two own tiles in ink on the light veil. **0 rules broken** |

Each shot comes with its measurements in `measure.txt`: the blocks' edges, the gap above the dock, every focused view against its container, and
the settings rows' corner radius. The before set measured nothing (its apps had no probe). The 1 Dec shots from the owner's TV (build 3.725)
match the before set.

Each critique below is what is left after the last round. "Deliberate" marks something that was weighed and kept, with the reason.

## The home, «كنبة» (couch), light and dark

| Shot | Before | After: what a picky designer would still say |
|---|---|---|
| `home-couch-light`, `-dark` | Four left edges (112, 125, 140, 123). The stocks slab was 1640 × 180 holding one ticker. The side cards had 11 to 13 px secondary lines and gold hairlines. **The light mode did not even apply** (the «كنبة» preset set dark again), and on the owner's TV it was pale digits on a pale veil. | Every block is on 122 / 1798 (measured 0 px apart). The column is three frosted cards with type at 24 to 40 px. The stocks card is one slot. The light clock is dark glass. **Still to say:** the column ends at y ≈ 800 while the strip's lone card ends at ≈ 760, so the two bottoms differ. *Deliberate:* each card is its content's height (§4), and stretching the stocks card to the column's bottom would give back the empty slab. |
| `home-couch-light-strip` | The 1.03 scale grew the slab out of its box. | The focused stocks card keeps its corners and box; its ring is 3 px inside its edge. **Still to say:** the ring is the ink colour on a light glass card, readable but quiet. *Deliberate:* THEME.md §4 sets the focus colour; a card is not a tile, and it does not grow. |
| `home-couch-light-dock3`, `-dark-dock3` | The focused tile came within 9 px of the tray's edge, its shadow cut there. «يوتيوب» was white on the light veil. | Focus 1.10, at least 12 px clear (measured: inside its tray in every shot). The name is the light's ink with a white halo. **Still to say:** «كنبة» shows the dock as icons (no tray), so «nothing escapes its container» is measured against the icons row there. On the owner's TV (banners, «تكبير») it is the tray; `home-classic-*` measures that one. |
| `home-couch2-light`, `-dark` (two cards in the strip, the column's A option) | The verse and the stocks were two equal halves of a 1640 px strip, and the stocks half was mostly empty. | The stocks card is one slot and the verse takes the other two, both on the grid. **Still to say:** the verse's text is centred while the label is at the start. *Deliberate:* that is the verse card's own rule (a quotation is centred), kept across every layout. |
| all couch shots | The big clock's digits are 680 to 1240 px wide over the skyline. | **Still to say:** in light, the clock is now dark glass under the veil, readable but mid-grey, not black, because the veil lies over the scene layer that draws the digits. Drawing the clock above the veil would need the scene's cut-out (the scenery in front of the digits) moved too: noted, not done. |

## The home, «كلاسيكي» (classic) and «مباريات» (football)

| Shot | Before | After: what a picky designer would still say |
|---|---|---|
| `home-classic-light`, `-dark`, `-card` | The card box started 96 px from the edge (48 dp) and ended 8 px above the tray. | The cards are on 122 (`CardBox`, `HomeCard`), 32 px above the tray, frosted. The tray's tiles have a 1.5 px edge (the white Netflix and YouTube tiles on the light tray). **Still to say:** the prayer row card's six times are 22 to 24 px, at the floor. *Deliberate:* six columns in one card. |
| `home-football-light`, `-dark` | The widgets were on the edges already. | Unchanged (its page's own `fb*` widgets, not cards). **Still to say:** the prayer-times widget's rows are about 16 px, under the 22 px floor, and the source credit «TheSportsDB · مباريات» sits close to the next widget's title. **Open point:** the football page's widgets need the same type pass. |

## The settings: «أزرار» (buttons), «كنبة» (couch), tvOS; light and dark

| Shot | Before | After: what a picky designer would still say |
|---|---|---|
| `settings-*-row3` | On rc8, every style already kept the focused row's corners (the owner's square brown row was build 3.725). Measured now, focused against unfocused: buttons 28/28, couch 24/24, tvOS 28/28 px. | No change needed; the check now holds it. |
| `settings-tvos-*-accent` (the owner's amber accent with the framed focus) | — | Rounded, a 4 dp accent frame round the solid focus. **Still to say:** the frame is brown on the light glass, the owner's chosen accent. |
| `settings-*-end`, `settings-*-row3` | The last row was cut hard at the screen's bottom. | The list fades over 56 dp where more is beyond, at the top once scrolled; at the list's real end it does not fade (nothing more). **Still to say:** «كنبة»'s side list (the sections) is not a scroll view and keeps its own end; it fits the screen today. |

## What is left (open points)

1. The football home's widgets: type under 22 px, the credit's place (above).
2. The big clock in light mode: drawing it above the light veil (above).
3. «tvOS» as a home layout keeps its own row (`CardBox.tvosRow`). It was not in this job's three layouts and was not shot.
4. The stocks card in one slot hides the per-line «مغلق» when the markets are mixed (the label says it when every market is closed), and with more
   than one ticker it drops the day's line to keep the names whole.
5. The dock's icon size: «تطبيقات في الشريط» (5 to 10). Icon packs are 4.5.
