# Theme audit of the UrTV family (1 Dec 2026)

> The owner: «make sure the interface theme is always the same across all of our apps. We go for light mode always unless it's switched to another.
> All install pages and anything to have the same theme and the same box size.» Then, the same day: the default is a **soft dark** (slate, not
> black, no glare), the same everywhere; light only when the person switches.

What every app and page had before the theme family, what it has now, and what is left. The token set is [THEME.md](THEME.md).
Shots: [shots/](shots/) (`before-*` / `after-*`; the after shots are the soft dark default, each with the phone or browser set to light (`oslight`) and to dark (`osdark`), drawn with Playwright
from the files in this repository). The Android screens cannot be drawn here (no emulator in the cloud session): their last shots, all dark, are in
[../mockups/compact-setup-v2/](../mockups/compact-setup-v2/); the next emulator run (`screens.yml`) draws them light.

«الوضع الخفيف» is UrTV's **lite (performance) mode**, not the light theme: it was not touched.

## The pages and screens we have

Install and setup surfaces a person meets, found by reading the code and the docs:

| Surface | Where | Reached by |
|---|---|---|
| Downloader codes (9378345 UrTV, 8042301 rescue, the saver's 2927902) | GitHub release links, no landing page of ours | Downloader on the TV |
| «إعداد تلفزيوني» setup screens | `launcher/.../setup/SetupActivity.java`, `FactoryActivity.java` | the first run, `install.sh` |
| «ثبّت الجزء الثاني» (install the screensaver) | `InstallSaverActivity.java` | a TV with only the home |
| «إضافات تلفزيونك» offer | `ExtrasActivity.java` | a feature that needs the add-on |
| Player update install | `InstallPlayerActivity.java` | the Player asks the home |
| Update screen | `UpdateActivity.java` | the bell, an update |
| «إنقاذ تلفزيونك» and its fallback home | `android/rescue/.../RescueActivity.java`, `FallbackHomeActivity.java` | Downloader 8042301 |
| Phone control (QR room) and its pages | `launcher/src/main/assets/phone/*.html` | the QR on the TV |
| Party games' phone page | `assets/quiz/game.html`, `play.html` | the game's QR |
| Report share page | `docs/share/index.html` (GitHub Pages `/UrTV/share/`) | `share.sh`, the doctor |
| Doctor share page | urtv-doctor `docs/share/index.html` | the doctor's QR |
| Data site | urtv-data `docs/index.html` | developers (not a person's page) |
| Docs a person reads | `README.md`, `docs/PHONE-SETUP.md`, `docs/RESCUE.md` | GitHub (GitHub's own theme) |

## Before → after, per app

| App / page | Default before | Switch | Colours before | Box / corners | Focus | Fonts | After |
|---|---|---|---|---|---|---|---|
| Home (launcher) | **dark** (`Look.mode`: unknown = dark) | «المظهر ← الإضاءة» dark/light/auto, in the saver | `Look.DARK_LOOK` / `LIGHT_LOOK`; glass `GlassStyle.DARK` (#17181B, black veil, pure white) / `LIGHT` + 8 looks | tile 304×170 px r16, card 461×250, surfaces r24 | solid fill (`focus`/`onFocus`), 3 px ring styles | Thmanyah | dark by default, the glass now the **soft dark** (#1E2126, slate veil, #EEF0F2) |
| Screensaver + settings (app) | **dark** (`Prefs.appearance` = "dark") | same switch | `GlassStyle` (app copy), `UrDialog` / `UrDialogLight` | settings rows per style | solid fill | Thmanyah | **soft dark** by default, dialogs too |
| «تلاوة وأذان» | dark when the look can't be read; base theme `App` dark glass | follows the home | `Tilawah.*.Dark/Light` styles | — | solid fill | Thmanyah | **soft dark** fallback and base theme |
| Markets & matches pages | **dark** whatever the home («صفحات الأسهم والمباريات داكنة» on) | that row | `GlassStyle.DARK`; matches page `#pagedark=1` | as the home | as the home | Thmanyah | **follow the home** (off by default; the matches page too, not the sand page on a dark home) → soft dark |
| Setup, update, factory step | the look of now (dark by default) | follows | look's dialog over base | **560×600 dp box, r22, buttons 44 dp r14** | `GlassPaint.card` | Thmanyah | soft dark (follows the glass) |
| Install the screensaver | **fixed dark** `#1A1C20` box on `#101216` | none | gold `#D6AF6B` button, white text | 560×600 box, **r22**, button no radius | white fill | Thmanyah | **the look of now** (soft dark unless switched), box/button as setup |
| Add-on offer | **fixed dark** `#1A1C20` | none | `#F2F2F2` button, **blue `#7FB2FF` ring** | 560×600, r22, buttons r16 | 2 px blue ring | Thmanyah | **the look of now**, `GlassPaint.card` r14 |
| Player install line | **fixed dark** `#101216` | none | white text | full screen line | — | Thmanyah | the look of now |
| Rescue + fallback home | **fixed dark** `#1A1C20` on `#151619` | none (separate app, no settings) | `#F2F2F2` buttons, gold notes, **blue 4 dp ring** | 560×600, r22, buttons **r12** | 4 dp blue ring | system bold | **Theme.DARK**, the soft dark (copied `Theme.java`), buttons r14, solid focus fill |
| Phone page (`index`) | **dark** unless `urtvTheme=light` | «الوضع الفاتح/الداكن», kept in `urtvTheme` | glass dark/light per TV look (`data-look`) | cards r16 | 3 px outline | Thmanyah | **soft dark** unless the person chose light |
| Phone sub-pages (prayers, audio, photos, draw, adb, portfolio) | **the phone's OS** (`prefers-color-scheme`) | reads `urtvTheme` | sand light `#F6F4EF` / dark `#17181B` | r10–18 | 3 px outline | Thmanyah | **soft dark** whatever the phone says; light only with `urtvTheme=light` |
| Party games phone page | **the phone's OS** | `?theme=` | cream `#EFE8DA` / `#14130F` | r0 (square, its own design) | 4 px saffron outline | Thmanyah | **soft dark** (slate ground, its own cream words) unless `?theme=light` |
| Sports TV page (`dist/tv.html`) | sand light; dark only with `#pagedark=1` | the markets/matches row | `#F4F2EC` / `#17181B` | `calc(var(--u)*24)` | ring | Thmanyah | the dark theme is the soft dark; shown dark whenever the home is dark |
| Report share page | **the phone's OS** | none | `#F6F4EF` / `#151513` | r12–14 | browser | system-ui | **soft dark** always (light kept for `data-theme="light"`) |
| Doctor app (urtv-doctor) | **dark only** (`Ui.java`: «UrTV's dark look») | none | `#F4F2EE` on warm brown gradient `#3B2A1C→#100D0B` | r22 px@1920, buttons 92 px | `GlassStyle.DARK` focus fill | Thmanyah | **not changed: no push access** (below) |
| Doctor share page | **dark only** | none | `#100D0B` | r16 | browser | system-ui | **not changed: no push access** |
| Player (UrTV-Player-new) | not read | — | — | — | — | — | **not audited: no access** (below) |
| Data site (urtv-data) | the browser's OS | none | `#FAFAF7` / `#141413` | r10 | — | system | not changed: a developer page, read-only access |

## What could not be unified, and why

1. **urtv-doctor and UrTV-Player-new: not changed.** This session was refused push access to both (and read access to the private Player repo),
   so there is no branch for them here (a separate session does them from THEME.md). The doctor needs: `Ui.java` FG/DIM/ROW/PRIMARY/FOCUS from
   `Theme.DARK`, the soft dark (text `#EEF0F2`, sub `#C4C9D0`, button `#2A2E35` 55 %, focus `#EEF0F2` 95 % with `#1E2126` ink), `root()` a solid
   `#1E2126` instead of the brown-to-black gradient, RADIUS 22 px → 22 dp equivalent, light only behind a switch kept in its own prefs;
   `docs/share/index.html` the soft dark tokens of THEME.md §6. The Player: to be
   audited against THEME.md by a session with access.
2. **Existing TVs stay dark, in the new soft dark.** A TV whose owner never touched «الإضاءة» stays dark, now slate instead of near black; a person
   who chose light or auto keeps it. (The first draft of this branch made light the default; the owner turned that round the same day.)
3. **The presets that are dark by design stay dark** («كنبة»، «مباريات اليوم»، «ليل هادئ»): choosing a preset is the person switching.
4. **The other looks of «المظهر ← الشكل»** (graphite, navy, sand, cinema…) keep their own palettes: they are the person's choice, not a default.
5. **Overlays over a video** (match kickoff and iqama notices from the add-on, `KickoffOverlay`, the adhan bar) stay on their dark fill: they sit
   on top of whatever is playing and must read over any picture. Not a page or a box.
6. **The phone sub-pages keep their sand palette in light** (`#F6F4EF`, green accent) while the main phone page follows the TV's look.
   Both are the soft dark by default now; aligning their light side to the TV's look is a palette change, left for a design pass.
7. **The party games' page keeps its square cream design** (radius 0, saffron focus): it is the games' own look (docs/GAMES-*.md); only its default
   changed.
8. **GitHub-rendered docs** (README, RESCUE, PHONE-SETUP) take GitHub's theme; we cannot set it.
9. **Downloader codes have no landing page**: they point straight at the APK, so there is nothing to theme.
