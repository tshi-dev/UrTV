# The theme family: one token set for every UrTV app and page

> The owner, 1 Dec 2026: «make sure the interface theme is always the same across all of our apps. All install pages and anything to have the same
> theme and the same box size.» Then, the same day: the default is **dark**, but a good, not-too-dark dark (a soft dark: deep slate and charcoal,
> not pure black, comfortable contrast, no glare), the same in every app and page; light only when the person switches. No special night or
> per-section rules.

Every app and page of ours (the home, the screensaver and its settings, «تلاوة وأذان», the games, the sports pages, the setup, update, install,
add-on and rescue screens, the doctor, the player, the phone pages, the share pages) takes its colours, corners, box and focus from this page.
The default side is the **soft dark** (`GlassStyle.DARK`, softened for the family: slate instead of black, soft white instead of pure white); the
switched side is the home's light glass (`GlassStyle.LIGHT`). In code: `android/launcher/.../home/Theme.java` (plain Java, the rescue app copies it).
`tests/theme_family_test.py` holds this page, Theme.java, GlassStyle and Compact to the same numbers, and `tests/glass_test.py` every copy of
GlassStyle's colours (dialogs, «تلاوة وأذان», the phone page).

The other looks of «المظهر ← الشكل» (graphite, navy, clean, sand, cinema, horizon, dawn, minimal) stay as they are: they are the person's choice. This
page is what every screen is when nobody chose anything, and what a screen without the look (rescue, doctor, player, web pages) always uses.

## 1. The default

| Rule | What it means |
|---|---|
| **The soft dark by default** | A new install, a missing or unknown setting, an older app that says nothing: the soft dark. A TV that never chose stays dark, now this dark. |
| **Light only by the person** | Light appears only when the person picks it: «المظهر ← الإضاءة» on the TV (`saver.sh appearance light`, or `auto`: light by day), the «الوضع الفاتح» button on the phone page. |
| **Remembered per app** | Each app keeps its own switch: the TV in the screensaver's settings (shared by the home, the settings, «تلاوة وأذان» and the markets and matches pages, which are one product), the phone page in its own storage (`urtvTheme`). Never taken from the phone's or the TV's system dark mode. |
| **No OS following, no section rules** | No page uses `prefers-color-scheme`. A page with no switch is always the soft dark. The markets and matches pages follow the home (`pagesdark on` keeps them dark even on a light home). |

«الوضع الخفيف» in UrTV is the **lite (performance) mode**, not the light theme. Nothing here touches it.

## 2. Colours

ARGB as the code writes them; `#RRGGBB` with the alpha in words for web.

| Token | Soft dark (default) | Light (switched) | Used for |
|---|---|---|---|
| `page` | `#1E2126` (slate) | `#ECEDEF` | the screen behind everything; also the veil's colour over the home's photo |
| `box` | `#25292F` (`#262A30` at 85 % over `page`) | `#FCFCFD` (`#FFFFFF` at 85 % over `page`) | the one box, dialogs |
| `line` | `#FFFFFF` at 16 % | `#14161A` at 12 % | not drawn on any page since R-968 (no line round a box, a row or a tab): half of its light goes into a see-through fill (`GlassStyle.lit`); the home's frosted cards keep it as their glass edge |
| `text` | `#EEF0F2` (soft white) | `#14161A` | titles, body |
| `sub` | `#C4C9D0` | `#3A3E46` | second lines, hints |
| `accent` | `#EEF0F2` | `#14161A` | the glass look's accent (the ink itself) |
| `warn` | `#FFC2B3` | `#8E2A10` | a warning or a need («يحتاج تصحيح USB») |
| `button` | `#2A2E35` at 55 % | `#FFFFFF` at 62 % | a button or row at rest |
| `focus` | `#EEF0F2` at 95 % | `#14161A` at 95 % | the focused button, row or tile: a solid fill |
| `onFocus` | `#1E2126` | `#FFFFFF` | words on the focus fill |

Contrast: `text` on `box` is about 13:1 and `sub` on `box` about 9:1 in the soft dark (white on near-black was 18:1: the glare the owner meant).
Every text keeps 4.5:1 against what it stands on (GlassStyle.MIN_CONTRAST, `tests/glass_test.py`).

## 3. Sizes

| Token | Value | Where it comes from |
|---|---|---|
| The one box | **864 dp wide** (the 90 % safe area of a TV), as low as its words, never taller than the safe area, in the middle; a second column beside the words for what the person does | `Compact.BOX_W_DP`, `Box.side()` |
| Box corners | **22 dp** | `Theme.RADIUS_BOX_DP` (the setup's box) |
| Button / row corners | **14 dp** | `Theme.RADIUS_BUTTON_DP` (`GlassPaint.card(…, 14)`) |
| Button height | **44 dp** | `Compact.BUTTON_DP` |
| Home surface / tile corners | **24 px / 16 px** of the 1080p screen | `GlassStyle.RADIUS_OUTER`, `RADIUS_INNER` |
| Home app tile | 304 × 170 px, gap 24 px | `FavBar.TILE_W`, `TILE_H`, `GAP` |
| Home card | 461 × 250 px | `CardBox.ONE_W`, `ONE_H` |
| Spacing | 8 / 16 / 24 dp | `Theme.SPACE_*` |
| Phone page card corners | 16 px | the phone pages' `.card` |

## 4. Focus

The focus is a **solid fill** in `focus` with the words in `onFocus` (the home's own way, `GlassPaint.card`). Where a ring is drawn (a look's
«شكل التركيز» frame or glow, the phone page's keyboard focus) it is **3 px** (`Theme.FOCUS_RING_PX`; the phone pages' `outline: 3px solid`).
Where the owner's rule says «scale and shadow, never an outline» (the league table's rows), the focus also has a **6 px bar** in the focus green at
the row's start edge, at least 3:1 against both neighbours (design review B2). No other focus colour (the old blue `#7FB2FF` ring of the rescue
and add-on screens is gone).

## 5. Type

| Style | Size | Font |
|---|---|---|
| Title | 22 sp | Thmanyah Medium |
| Body, rows, buttons | 17 sp | Thmanyah Regular / Medium |
| Secondary | 14 sp | Thmanyah Regular |

(`Compact.TITLE_SP`, `BODY_SP`, `SECONDARY_SP`.) The rescue app ships without our fonts: it uses the system's bold for the same sizes.

## 6. Web pages

```css
:root, :root:not([data-theme="light"]) {   /* the soft dark: the default */
  --bg:#1e2126; --card:rgba(42,46,53,.86); --line:rgba(255,255,255,.16); --text:#eef0f2; --dim:#c4c9d0;
  --warn:#ffc2b3; --focus:#eef0f2; --on-focus:#1e2126; --radius:16px; --ring:3px;
}
:root[data-theme="light"] {   /* only when the person switches */
  --bg:#ecedef; --card:rgba(255,255,255,.9); --line:rgba(20,22,26,.12); --text:#14161a; --dim:#3a3e46;
  --warn:#8e2a10; --focus:#14161a; --on-focus:#ffffff;
}
```

No `data-theme` in the markup means the soft dark; the switch sets `data-theme` and keeps it in `localStorage` (`urtvTheme`).
