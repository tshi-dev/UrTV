# The theme family: one token set for every UrTV app and page

> The owner, 1 Dec 2026: «make sure the interface theme is always the same across all of our apps. We go for light mode always unless it's switched to
> another. All install pages and anything to have the same theme and the same box size.»

Every app and page of ours (the home, the screensaver and its settings, «تلاوة وأذان», the games, the sports pages, the setup, update, install,
add-on and rescue screens, the doctor, the player, the phone pages, the share pages) takes its colours, corners, box and focus from this page.
The numbers are the home's own light glass look (`GlassStyle.LIGHT`), so nothing new is invented; the dark side is `GlassStyle.DARK`.
In code: `android/launcher/.../home/Theme.java` (plain Java, the rescue app copies it). `tests/theme_family_test.py` holds this page, Theme.java,
GlassStyle and Compact to the same numbers.

The per-look palettes of «المظهر ← الشكل» (graphite, navy, clean, sand, cinema, horizon, dawn, minimal) stay as they are: they are the person's
choice. This page is what every screen is when nobody chose anything, and what a screen without the look (rescue, doctor, player, web pages)
always uses.

## 1. The default

| Rule | What it means |
|---|---|
| **Light by default** | A new install, a missing or unknown setting, an older app that says nothing: light. |
| **Dark only by the person** | Dark appears only when the person picks it: «المظهر ← الإضاءة» on the TV (`saver.sh appearance dark`), the «الوضع الداكن» button on the phone page. `auto` (light by day) stays available. |
| **Remembered per app** | Each app keeps its own switch: the TV in the screensaver's settings (shared by the home, the settings and «تلاوة وأذان», which are one product), the phone page in its own storage (`urtvTheme`). A switch is never taken from the phone's or TV's system dark mode. |
| **No OS following** | No page uses `prefers-color-scheme` to go dark. A page with no switch is always light. |

«الوضع الخفيف» in UrTV is the **lite (performance) mode**, not the light theme. Nothing here touches it.

## 2. Colours

ARGB as the code writes them; `#RRGGBB` with the alpha in brackets for web.

| Token | Light (default) | Dark (switched) | Used for |
|---|---|---|---|
| `page` | `#ECEDEF` | `#17181B` | the screen behind everything (under the photo veil on the home) |
| `box` | `#FCFCFD` (`#FFFFFF` at 85 % over `page`) | `#18191C` (`#18191D` at 70 % over `page`) | the one box, dialogs |
| `line` | `#14161A` at 12 % | `#FFFFFF` at 14 % | hairlines round the box, buttons and cards |
| `text` | `#14161A` | `#FFFFFF` | titles, body |
| `sub` | `#3A3E46` | `#DADCE0` | second lines, hints |
| `accent` | `#14161A` | `#FFFFFF` | the glass look's accent (the ink itself) |
| `warn` | `#8E2A10` | `#FFC2B3` | a warning or a need («يحتاج تصحيح USB») |
| `button` | `#FFFFFF` at 62 % | `#14161A` at 42 % | a button or row at rest |
| `focus` | `#14161A` at 95 % | `#FFFFFF` at 95 % | the focused button, row or tile: a solid fill |
| `onFocus` | `#FFFFFF` | `#14161A` | words on the focus fill |

Every text keeps 4.5:1 against what it stands on (GlassStyle.MIN_CONTRAST, checked by `tests/glass_test.py`).

## 3. Sizes

| Token | Value | Where it comes from |
|---|---|---|
| The one box | **560 × 600 dp**, never more than the 90 % safe area, in the middle | `Compact.BOX_W_DP`, `BOX_H_DP` |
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
No other focus colour (the old blue `#7FB2FF` ring of the rescue and add-on screens is gone).

## 5. Type

| Style | Size | Font |
|---|---|---|
| Title | 22 sp | Thmanyah Medium |
| Body, rows, buttons | 17 sp | Thmanyah Regular / Medium |
| Secondary | 14 sp | Thmanyah Regular |

(`Compact.TITLE_SP`, `BODY_SP`, `SECONDARY_SP`.) The rescue app ships without our fonts: it uses the system's bold for the same sizes.

## 6. Web pages

```css
:root, :root[data-theme="light"] {
  --bg:#ecedef; --card:rgba(255,255,255,.9); --line:rgba(20,22,26,.12); --text:#14161a; --dim:#3a3e46;
  --warn:#8e2a10; --focus:#14161a; --on-focus:#ffffff; --radius:16px; --ring:3px;
}
:root[data-theme="dark"] {
  --bg:#17181b; --card:rgba(30,33,39,.86); --line:rgba(255,255,255,.14); --text:#ffffff; --dim:#dadce0;
  --warn:#ffc2b3; --focus:#ffffff; --on-focus:#14161a;
}
```

`<html data-theme="light">` in the markup so nothing flashes dark; the switch sets `data-theme` and keeps it in `localStorage` (`urtvTheme`).
