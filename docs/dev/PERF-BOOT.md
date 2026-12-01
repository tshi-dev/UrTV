# After a boot: what UrTV runs, what it costs, what changed (4.4, work/44-perf-a)

Users: «لمن أشغل الجهاز صار فيه ثقل شوي». After the TV is turned on it feels sluggish for a while. The owner's TV (round rc7-725,
tester/rc7/auto/report.md on work/tester-report): home janky frames 22.18% (limit 15), p90 69 ms, p99 77 ms; PSS home 55 MB, saver 25 MB;
switch_jank_pct 100%.

This page is a reading of the code (every module), the fixes made from it, and what only the tester's TV can confirm. The measured boot round
(CPU per process for 3 minutes after a boot, bisecting the add-on's service, the home card, the saver and UrTV as the home) goes to
tester/perf/REPORT.md; the «Open» section below says what to look for in it.

## 1. What runs at or soon after a boot

Cost: **tiny** = a few preference reads or one system call; **small** = a few binder calls or a small file; **medium** = many binder calls,
a bitmap decode or a cross-process start; **heavy** = a process or a renderer starting, or a page with scripts and fetches.
«Main» = on the app's main thread (the home's main thread draws the screen; the add-on's main thread answers the remote's keys while its
key filter is on).

### The home (sa.urtv.home): boot receivers

| What | Trigger | Thread | Cost | Network | Must it run at boot? |
|---|---|---|---|---|---|
| `AdhanReceiver`: `AdhanScheduler.schedule`, `DuaScheduler.schedule` | BOOT_COMPLETED, QUICKBOOT, TIME_SET, zone, update | main | small (prayer maths, prefs, 2 alarms) | none | yes: the next adhan's alarm |
| `AdhanReceiver`: `PrayerTimes.refresh` (Aladhan, today's minute) | the same | own thread | small CPU, 1 request a day | api.aladhan.com | no: **now waits out the boot's first 90 s** (fix 1) |
| `ReminderReceiver` → `ReminderScheduler.schedule` | boot, clock, update | main | small (the tasks file, 1 alarm) | none | yes (a reminder due soon) |
| `KickoffReceiver` → `KickoffScheduler.schedule` | boot, clock, update | main | small (the kept matches, alarms) | none | yes (a kick-off alarm) |
| `A11yHeal` (boot): `BootRecheck.arm` (alarms at +25 s and +60 s), `check` after its settle delay | BOOT_COMPLETED | main, then a delayed post | small (secure settings) | none | yes (R-500, R-502) |
| `BootRecheck.look` at +25 s and +60 s: `SetupHook.roleAtBoot`, `A11yHeal.check`, the add-on's Home catch judged again | its alarms | own thread | small (package manager, settings, one call into the add-on) | none | yes (R-502) |
| `SleepBootReceiver`: the sleep timer forgotten, a cut Family DNS check undone | boot | main | tiny | none | yes |
| `SetupBootReceiver`: factory and home guards, the role read and given back once, `SaverKeep.atBoot`, `BootHome` (+DELAY_MS, own thread), a setup resumed | boot | main + threads (goAsync, `AsyncCount`) | small–medium (package manager, files) | none (a resumed setup may download, on its own thread) | yes (R-401, R-410, R-475, the setup) |

### The home: its process and first screen (it is the HOME, so it starts at every boot)

| What | Thread | Cost | Network | Before the first frame? |
|---|---|---|---|---|
| `HomeApp.onCreate`: crash hook, `Extras.init`, `MuteKeep`, `LedgerPush.maybe`, `SaverSettingsCopy.refreshSoon` (thread) | main | small | none | yes (process start) |
| `MainActivity.onCreate`: `buildUi`, the dock from prefs, fonts (`Typeface.createFromAsset`, once per family, cached) | main | medium (layout of the whole home; a few .otf) | none | yes (it is the screen) |
| The last picture of the home (`HomeSnapshot.load`, a 300 KB WebP) | `clockReads` thread | medium (decode) | none | shown when ready (≤ 400 ms) |
| The first photo (`firstFrameWallpaper`, small copy then the full one) | photo thread | medium (decode at screen size) | none | the small copy |
| The screensaver's settings (`ConfigSnapshot.read`: a provider query into sa.urtv.screensaver) | `home-config` thread | medium: **starts the saver's process** at a boot | none | no (the kept copy draws first) |
| The card's address (`HomeCard.readUrl`, the same provider) | `homecard-url` thread | small | none | no |
| The card's page (`HomeCard.create`: a WebView, Chromium's renderer, `dist/tv.html`, its scripts and fetches) | main (the WebView) + renderer process | **heavy** | the card's hosts (prayers, weather, matches, markets…) | was: within the first second; **now after the first frame + 1.5 s at a boot** (fix 2) |
| Side cards, TV rows (`TvRows.load`: the TV provider), the apps list | `loader`, `tvLoader` threads; the list built on main | medium | TV rows' images | no |
| The greeting's weather (`Greeting`) | own thread | small | api.open-meteo.com | **now after the boot's first 90 s** (fix 1) |
| The photo list and a missing hosted photo (`refreshPhotoIndex`, download) | photo thread | small–medium | raw.githubusercontent.com | **now after 90 s** (fix 1) |
| The photo's cut-out for the glass clock (`PhotoGlass`, only with «الساعة: زجاجية») | own thread | small | raw.githubusercontent.com | **a kept one is used; download after 90 s** (fix 1) |
| The update check (`UpdateNotice.checkIfDue`, every 6 h) | own thread | small | github.com releases | **now after 90 s** (fix 1) |
| Data files (`ContentFile.refresh`: notices 3 h, device defaults 24 h, doctor offer 6 h, stations 6 h) | own thread | tiny | the data host | unchanged (the twin of the screensaver's file, kept identical by tests/device_rule_test.py) |
| The glass backdrop (`GlassSource.update`): the photo at 1/8, blurred **once per photo** and kept as `glass/backdrop.png`; `PhotoGlass` uses the photo at 160×90 | photo thread | small, once per photo | none | already cached (no live blur: tests/glass_test.py) |
| The minute tick (`ACTION_TIME_TICK` → `updateClock`: the settings read on a thread, then applied) | read: thread; apply: main | small | via the gates above | no |

### The screensaver app (sa.urtv.screensaver)

| What | Trigger | Thread | Cost | Network | Must it run at boot? |
|---|---|---|---|---|---|
| `BootReceiver` → `UpdateJob.schedule` | boot, update | main | tiny (job system) | none | kept: some TVs (TCL) need the process woken after a power cycle |
| `BootFirst.atBoot`, `IdleKeep.atBoot` | BOOT_COMPLETED, QUICKBOOT | own thread (goAsync) | small (prefs, one system setting; rarely a call into the home) | none | yes (R-400, R-470) |
| `UpdateJob` (periodic 6 h, persisted, no flex) | the job system, possibly soon after a boot | — | a process start; `onStartJob` returns false at once | none | as above |
| The dream, its page, `Updater.checkIfDue`, `ClockCheck` | only when the screensaver starts | — | heavy (a WebView) | yes | not at boot |

No Application class, no alarms, no WorkManager; nothing in this app goes online until the screensaver or one of its screens shows. At a
boot its process is usually started by the home's settings read (above), not by its own work.

### The add-on (sa.urtv.extras: ExtrasA11yService) and the rescue app

| What | Thread | Cost | Must it run at boot? |
|---|---|---|---|
| Bound by Android at boot (directBootAware, R-500); a locked boot waits for the unlock | — | a process start | yes, when the person turned it on |
| `onServiceConnected`: prefs, the HOME activities (one package query), `filterKeys` (package queries), a thread asking the home for its choices and its role | main (queries) + 2 threads | small | yes |
| Events: **`typeWindowStateChanged` only** (`res/xml/extras_service.xml`), no content events, `notificationTimeout` 100 ms. Per event: a few string compares; only on a stock home's window: prefs, one `resolveActivity`, log lines | main | tiny per event (a window change, not a content change) | — |
| The key filter (`FLAG_REQUEST_FILTER_KEY_EVENTS`): asked at run time only while needed (the Home catch on a Google TV while our home is the person's; a remote button given an app; the Settings key; R-406/R-407); every key of the TV then goes through the add-on's main thread before the app in front gets it | main | one binder round trip per key, TV-wide | while needed; the person can turn it off («فلتر أزرار الريموت», R-408) |
| `ExtrasReplaced` | MY_PACKAGE_REPLACED only | tiny | — |
| Rescue (sa.urtv.rescue): one receiver, `LEDGER_COPY`, sent by the home only when the ledger changed | — | tiny | nothing at boot |

The service already asks for the narrowest events Android offers. `packageNames` cannot be narrowed: the Home watch must see every app's window
come to the front to know that ours left it, and which app was in front (R2g). Its per-key path for a D-pad, OK or Back is a few compares and
one preference read (no thread, no package query; on two remotes, ONN and SABRINA, Android's own cached input-device lookup), so the key
filter's cost is the round trip itself, which only turning it off removes.

## 2. The home's main thread

**First frames (cold start):** `buildUi` (the whole home in one layout), the kept config drawn at once (`ConfigSnapshot.known/ui`), the
favourites from prefs. Everything that reads another app, a file or the network was already moved off the main thread or after the first
frame (G4, QA-10, QA-11, QA-13: `AfterFrame`). Left on it before the first frame: the layout itself and the fonts' first load. The one heavy
thing left in the first second was the card's WebView (fix 2).

**Each D-pad move:** the tile's focus listener (a spring scale, translationY and Z animations, the label's alpha, the options hint's
preference read and alpha), `placeName` (an animator only when the name row must change), two global focus listeners (the top row; the
frozen-screen watch's timestamp), one `postDelayed` for the frozen-screen check, the tray's scroll. No layout pass, no card refresh, no
blur on a move. On a weak TV (LOW tier) the lift's shadow and the shine are off and the scale is set at once.

**Each minute:** the settings read on a thread, then `updateClock(cfg)` on main: text, pills (`applyQuickPill`), the scene and glass clock
tick, `UpdateNotice.checkIfDue` (a thread). The card's page has its own timers (live scores every 2 min while the home is in front).

**Numbers here:** this container has no emulator (no KVM). The automatic round on the CI emulator (`auto-round.yml`, steps switch and health)
was run on the base and on this branch (below); the emulator boots long before its walk, so the boot quiet and the card's wait are not in
these numbers by design: they only show that the walk did not get worse.

## 3. The fixes (each its own commit)

1. **The boot's quiet for the home's refreshes** (`NetGate.settled`, `NetGateAndroid.settled()`, 90 s of `elapsedRealtime`: a real boot,
   never a wake from standby). The weather, the photo list and downloads, the photo cut-outs and the update check are asked again by their
   own retry after it (the minute tick, the next photo, the next read); the prayer times asked at the boot wait on their thread, then go.
   Never held: a data file the TV does not have, the adhan's alarm and recordings, playback. Tests: `tests/netgate_test.py` (pure cases
   `settled`, `quiet` in `tests/netgate_cases.tsv`, and source checks per call site). docs/NETWORK.md says it.
2. **The home card's first page after a boot comes after the home's first frame** (`HomeCard.bootWait`: the first page of a process started
   in the quiet, after `AfterFrame` + 1.5 s; it counts as loading, so the home's last picture stays over the card as before). Every later
   page, and a home started later, as before. Test: `tests/perf_boot_test.py`.
3. **The add-on's service pinned narrow** (no code change: it already was). `tests/perf_boot_test.py` keeps it to one event type, no
   content events, no run-time widening, early returns before anything is read, and no thread or package query on a key's path before its
   decision, so a later change cannot widen it unnoticed.

Not changed, on purpose: the saver's `UpdateJob` (it exists to wake the process after a power cycle on TCL; its run does nothing), the
data files (`ContentFile`, twin of the saver's), the add-on's key filter (the owner's Home catch, R3; the person's switch exists, R-408),
and anything in a layout file (the design branches work/44-design-* own them).

## 4. Before and after

| Number | Base a0562984 | This branch | Where |
|---|---|---|---|
| (filled from the CI rounds below) | | | auto-round.yml, emulator |

## 5. Open: what needs the tester's TV (tester/perf/REPORT.md)

- **The add-on's key filter** is the first suspect for a TV-wide lag (every key through one more process), most of all in the first minute,
  when that process and the TV are cold. In the bisect: the D-pad feel and `dumpsys input` latency with the service on, with
  `dock.sh` key filter off (R-408), and off. If the filter alone makes the difference, the next step is moving `filterKeys`' package
  queries off the add-on's main thread (they run on every change of the app in front) — a change to the Home catch that needs the TV.
- **The home card**: CPU of the home and of its WebView renderer (`sandboxed_process`) in the first 3 minutes with a card on and off. With
  this branch the renderer starts about 1.5 s after the home's first frame instead of with it.
- **The network in the first 90 s**: `logcat -s UrTVNet` after a boot: the home's first line should start after the quiet (the card's page
  aside).
- **jank_home_pct 22%** is from the walk after the round's warm-up, not from a boot; the card's page draws in the same window (its live
  timers), so the bisect with the card off tells how much is the page. **switch_jank_pct 100%** is over the 3 s after a return
  (tester/perf/switch.sh), in which an idle home draws only a few frames and the first frame after a resume is always counted janky:
  the frame count of raw/switch/gfx-*.txt is needed before reading it as a problem.
- **The saver's process at boot** is started by the home's first settings read; its own boot work is light. The CPU table will show
  whether its start, or the job's, lands in the busy first minute.
