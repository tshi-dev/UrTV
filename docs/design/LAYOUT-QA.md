# Layout QA: every shot of the layout pass, and what a picky designer would still say

The rules are [LAYOUT.md](LAYOUT.md). The shots come from the «Layout shots» workflow (`.github/workflows/layout-shots.yml`): an emulator at
1920 × 1080, both apps' debug builds, and the owner's apps as stubs under their real names with their own icons and TV banners
(`.github/layout/stub_art.py`). They are on the `data-layout` branch, one folder per commit, with `latest/` the newest. Each shot comes with its
measurements in `measure.txt`. **A run fails** when a rule is broken or when a shot logged nothing (`.github/layout/require`).

The rules are measured from what the debug apps log (`LayoutProbe`, the page's `cardRects` and `cardPads`):

| Rule | Measured as |
|---|---|
| one left and one right edge (§1) | every block's edge, ±2 px |
| a row's gap above the dock (§2) | ≥ 24 px |
| «كنبة»'s shelf (§2) | the strip's cards and the side column's last card end within 2 px |
| a card hugs its content (§4) | the space above its first line equals the space under its last, ±4 px, on every card |
| nothing escapes its container (§5) | each focused view as drawn, scale included, inside its parent |
| the shape never changes on focus (§5) | the settings row's corner radius, focused against unfocused |
| the date's stack clear of the big clock (§7) | ≥ 12 px above the digits |
| the big clock's contrast (§7) | ≥ 3:1: the digits' own pixels against the 12 px band round them, from the screen's pixels (PixelCopy) |
| no placeholder (§8) | a dock tile drawn from the system's default icon fails the run |
| no word cut, at font size 1.0 and 1.3 (§3) | any shown TextView ended with «…», with lines hidden, or taller than its box fails the run |
| the date's stack at the large font (§3) | ≥ 16 px under the buttons' panel, ≥ 32 px from the greeting's lines beside it |

## The sets

| Set | Folder | What changed |
|---|---|---|
| Before | `1201-1615-14b04ad` | base rc8 (a0562984), measuring nothing |
| Round 1 | `1201-1628-662456c` | the grid, frosted cards, the dock's focus, the settings' fade (the logs were not read yet) |
| Rounds 2–4 | `…-2f20122`, `…-63f7d55`, `…-592ea92` | cards sized to content, stocks in a slot, the column never cuts a card, the light dock's own tiles |
| Rounds 5–14 | `…-3baa9ec` to `1202-0043-e9aa904` (= `latest`, with the 1.3 font size shots `font13-*`) | the supervisor's list (below): no robots, the owner's graphite TV, cards that hug, the shelf, the clock at 3:1, the classic hours, the football's words. **Final: 0 rules broken, 536 checks, 52 shots** |

## The supervisor's list (1 Dec, 16:33 and 18:19), item by item

| Item | Where it stands, measured |
|---|---|
| The measurements did not land | They land on every shot; a run with a silent shot fails. |
| The Android robots in the dock and the wide robot banners | Gone. An app with no picture of its own is its **monogram** (§8) everywhere app art is drawn. The stubs have real icons and banners, and the run fails on a default-icon tile (0 in every shot). |
| Cards with empty bottoms; the stray «—» | Every card has 24 px top and bottom, within 4, measured on every card in every shot. The progress dash is gone. |
| The stocks card lines up with nothing | «كنبة»'s shelf: the strip's cards and the column's last card end on one line (0 px apart, measured). The column grows up from it in 24 px steps. |
| «أ...» cut | The ticker's name is whole; the line of the day gives way first (§8). |
| «بتوقيت الرياض» on the digits | The date's stack ends 24 px above them (measured ≥ 12 in every couch shot). |
| The clock's contrast | Measured from the screen in every couch shot. Before: 1.45 to 2.6:1. Now: the digits follow the picture behind them (§7), at 4 to 4.7:1. |
| The light dock's own tiles white on white | They are in the light's ink. |
| The dock is centred | Justified in LAYOUT.md §2: the icons row stands on the centred clock's axis, and its band spans 122 to 1798. |
| The owner's square brown focus | Reproduced with his exact settings (graphite, light, tvOS settings, solid focus, «صوري والخلفيات» focused): `settings-owner-graphite-light-tvos`. On rc8 the brown is graphite light's own focus fill (#8A4F00), and the corners are **rounded**: 28 px focused and unfocused, measured. The square corners were build 3.725's. |
| The classic hours card, a 1100 px slab | One column, like the two cards above it. |
| The football home's words under 22 px | Floored at 22 px in the launcher's page (`html.frost #fb`). The prayers sit in two columns of three, so all of them fit and a time never breaks from its «ص»/«م». |
| The TV's large font (a user's report, the 22:22 message) | Shots at font size 1.3 in both modes (the home and every settings style), with any cut word failing the run. At 1.0 the «أزرار» hub summary ended in «…»: it wraps now. At 1.3 the date over the big clock ran into the weather lines and up to the buttons' panel: it keeps 32 px and 16 px, drawn smaller as one block only when it must. |
| The light clock under the veil | The veil's middle band is thinned while the big clock is on (`Look.scrim`), and the digits follow the picture. |

## What a picky designer would still say

| Shot | Still to say | Why it stays |
|---|---|---|
| `home-couch-*` | The column's first card starts lower than the buttons' panel's rhythm would put it: it floats above the shelf. | Deliberate. The shelf is the line the whole row shares; the column's top follows its content (§2). |
| `home-couch2-*` | On the TV's full verse list, the long verse is left out of the strip when it cannot fit whole at 22 px. | Deliberate (§2, §8): a card is never cut through the shelf. The verse shows in «كلاسيكي», which has the room. |
| `home-classic-*` | The hours card sits under the matches card. The prayers card beside it is taller, so there is a gap under the matches card. | A CSS grid cannot pack it tighter without a masonry layout (none on WebView 66). Noted. |
| `home-couch-*` in light | With a night scene, the light home's digits are the near-white frost (they follow the picture). | Deliberate (§7): ink digits on a night skyline measured 2.45:1. |
| Every shot | The icon-less stub is not among the dock's first five, so its monogram shows in «كل التطبيقات», not in the dock's shot. | The monogram's code path and letters are tested (`tests/layout_grid_test.py`, `Monogram`). |
| `home-football-*` | A long club name («نيوكاسل يونايتد جتس») takes two lines in the games widget, and the «TheSportsDB» credit beside its title stays small. | A club's name is never cut (§8). The credit is the data source's attribution, not something a person reads from 3 m. |
| tvOS as a home layout | Not shot. | It was not one of this job's three layouts. |

## Open when the work stopped (2 Dec, the owner asked to cut usage)

The head's code was measured green: Layout shots 0 rules broken on e9aa9049, Checks green on 1f39384. Screens was re-dispatched for
1f39384 after another session's run cancelled the first; its result is not in this record. Left open, from the supervisor's last review of
`1201-2148-fcf0688`:

1. **Classic: an empty quadrant** (x 122–660, y 370–630) under the prayers card and beside the hours card. Either the hours card takes the
   width under both cards, or the prayers card's column continues. Not done.
2. **Classic: the matches card's second lines.** «· بعد يوم» and «· بعد ٥ أيام» stand on their own row with a leading dot, away from the date at
   the far end. Each fixture should have one secondary line, «غداً ٨:٣٠ م · بعد يوم», at the start edge. Not done.
3. The points under «What a picky designer would still say» above.
