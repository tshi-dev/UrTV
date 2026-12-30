# TVs seen in the field

If your TV isn't here, add a row from your run.

What the first reports from real TVs showed. «Home switch» is `optimize/install.sh launcher`;
«Screensaver from ADB» is whether Android starts our screensaver over ADB (where it doesn't, `shot.sh` shows our
app's preview of the same page and `measure.sh` writes «not measured»). Times are the whole `optimize/run.sh`.
«N reports» is how many setup reports that model appeared in; every one of them switched the home screen.

| TV | Android | Home switch | Screensaver from ADB | ADB | Watch out for | Typical time |
|---|---|---|---|---|---|---|
| TCL with Android 14 (seen on the owner's TV; model not recorded) | 14 | works | not reported | 5555 | background jobs started over ADB end the moment the ADB session closes (nohup and setsid too), so the 5-minute on-TV safety switch cannot stay alive: `install.sh launcher` says so and relies on this computer plus the journal; the stock home is still put back at once if Home does not open ours; it also refuses to start a killed app from the background while another app starts (`TclAppBoot … callee_doesn't_have_OP_ASSOC_START_permission`, «Failed to find provider info» for the screensaver's settings): the home keeps the last good settings and prayer place meanwhile (log tag `UrTVAdhan`); YouTube's profile picker takes no accessibility arrows or OK from the phone remote (they log `route=global result=done` and nothing moves; inside YouTube they work, and the TV's own remote works on the picker) | not reported |
| TCL 55C655 (Smart TV Pro, security patch June 2026) · 1 report | 14 | works | not reported | not reported | set up with Downloader (the user turned on developer options and USB debugging first); restarted several times, all fine | not reported |
| TCL Smart TV Pro (G05) · 8 reports | 11 | works | yes | 5555 | `com.tcl.smartalexa` ships off outside Alexa's regions, expected | 14 min |
| TCL Smart TV Pro (G07) · 8 reports | 11 | works | yes | 5555 | sometimes slow to come back after a restart; `com.tcl.smartalexa` ships off outside Alexa's regions, expected | 14 min |
| TCL Smart TV Pro (C05) · 2 reports | 11 | works | not reported | not reported | the remote's Guard (cleaner) button opens only `com.tcl.guard`, so that package stays on unless picked | not reported |
| TCL Smart TV Pro (BeyondTV4) · 9 reports | 11 | works | yes | 5555 | `com.tcl.smartalexa` ships off outside Alexa's regions, expected | 14 min |
| TCL BeyondTV · 6 reports | 9 and 11 | works | not reported | 5555 | – | not reported |
| TCL BeyondTV2 | 9 | works | not reported | not reported | – | not reported |
| TCL UnionTV | 9 | works | yes | 5555 | – | 15 min |
| TCL Smart TV Pro (G08) · 18 reports | 14 | works (launcherx + setupwraith off) | no, preview only | 5555; the first probe may hang, run it again | a Wi-Fi drop during the switch: the safety switch restores the stock home and `optimize/install.sh launcher` retries the switch by itself (once); Play Protect refused the home APK over ADB at first (`install.sh` now turns that check off for the install only and puts it back) | 11 min |
| TCL Smart TV Pro (G08) | 12 | works | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| TCL Smart TV Pro (G10) | 12 | works | not reported | not reported | SmartTube install timed out on every run (see the G08 row, Android 12); Play Protect refused the home APK over ADB at first (`install.sh` now turns that check off for the install only and puts it back) | not reported |
| TCL 65C7K (Google TV) | not reported | not reported | no: this firmware refuses third-party dreams, even Android's own «Colors» (`com.android.dreams.basic`): with Projectivy as the launcher the system logs «Entering dreamland» and closes the dream at once; with the stock launcher starting it over ADB (`com.android.systemui/.Somnambulator`) shows nothing and logs nothing. Only Google's own Backdrop ambient mode runs, and neither ours nor «Colors» is in the TV's Ambient mode list (`dumpsys dreams`: no current dream, dreaming enabled, no doze component) | not reported | the UrTV home screen works; the screensaver does not run on this model (one report). A later report (issue #42, **a user's steps, not verified by us**) got it running with `adb shell appops set sa.urtv.screensaver SYSTEM_ALERT_WINDOW allow` and opening the screensaver app once, and had to do both again after any power loss. 4.4 does not solve this: the app does not declare that permission, so the TV forgets it at every power loss and it has to be given again (`optimize/saver.sh overlay allow` from a computer) | not reported |
| Xiaomi Mi Box S (MIBOX4), stock Android TV home · 6 reports | 9 | works | not reported | 5555 | – | not reported |
| Xiaomi MiTV-AESP0 · 4 reports | 9 and 10 | works | not reported | not reported | – | not reported |
| Xiaomi MiTV-MOOR2 · 3 reports | 11 | works | no | 5555 | screenshots may fail | 17 min |
| Xiaomi MiTV-AFKR0 · 3 reports | 11 | works | not reported | not reported | – | not reported |
| Xiaomi MiTV-AYFR0 | 11 | works | not reported | not reported | – | not reported |
| Xiaomi MiTV-AFMU0 | 14 | works | not reported | not reported | Play Protect refused the home APK over ADB at first (`install.sh` now turns that check off for the install only and puts it back); SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Xiaomi MiTV-AXTU0 | 14 | works | not reported | not reported | – | not reported |
| Xiaomi MiTV-MZTU0 · 2 reports | 14 | works | not reported | not reported | – | not reported |
| Xiaomi MiTV-AXFU0 | 14 | skipped: Google TV, Home stayed with launcherx (one report); Home through the add-on | not reported | not reported | the switch ends in «Home switch skipped» there: take the add-on path (`install.sh addon`, `dock.sh extras-setup`, `dock.sh home-watch on`) | not reported |
| Xiaomi MiTV-MOOQ0 | not reported | not reported | not reported | not reported | – | not reported |
| Sony BRAVIA 4K UR3 (BRAVIA_UR3) · 5 reports | 10 | works, first time | yes | turn on USB debugging and network debugging first | one TV showed up only as a Cast device until it was unplugged and plugged in again; SmartTube upload over Wi-Fi is slow but completes | 14 min |
| Sony BRAVIA VH1 | 12 | works | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Sony BRAVIA 4K VH2 | not reported | not reported | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (the install is now watched with short looks, and an extra that still fails is skipped by itself; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Sony BRAVIA 4K VH22 | not reported | not reported | not reported | not reported | – | not reported |
| Sony BRAVIA 4K GB ATV3 | 9 | works | not reported | not reported | – | not reported |
| Sony BRAVIA 4K GB ATV2 | 9 | works | not reported | not reported | – | not reported |
| Skyworth SWTV-20AE-PRO | 11 | works (tvlauncher off) | no | 5555, an occasional timeout that retries by itself | – | 14 min |
| Skyworth SWTV-20AE | 10 | works | not reported | not reported | – | not reported |
| Skyworth SWTV-22AE | 11 | works | not reported | not reported | – | not reported |
| Skyworth SWTV-22AE-FHD (umeda) | not reported | not reported | not reported | not reported | – | not reported |
| Skyworth IRIS 2K (beomil) | 14 | not reported | not reported | not reported | – | not reported |
| Skyworth SWTV SW3_ATV | 9 | not reported | not reported | not reported | – | not reported |
| Skyworth SWTV-24AE-4K NF | 14 | works | no | port 5555 closed: pair once through Wireless debugging, then `adb tcpip 5555`; the port disappears after every reboot | reconnect after each restart; APK uploads slow | 39 min |
| Skyworth TORNADO 4K | 11 | works | not reported | not reported | – | not reported |
| SHARP Android TV (Skyworth SW4H_FF) · 2 reports | 11 | works | not reported | not reported | – | not reported |
| Skyworth JAWWY TV 2.0 (HP40A, JAWWY-TV-2.0) | 12 | works | not reported | 5555 | operator image: a system service removed every app installed with a plain `pm install` about 2 s later, so `install.sh` installs it again with the Play Store as the installer when that happens; its own launcher keeps coming back; SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Skyworth, Google TV (model not given) | 14 | not reported | not reported | port 5555 closed: pair through Wireless debugging; the port disappears after every reboot | reconnect after each restart | not reported |
| Changhong AI PONT (Wansa / Classpro) | 11 | works | not reported | not reported | seen on several sites | not reported |
| Changhong AI PONT (central) | 14 | works | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Changhong AI PONT (longshan) | not reported | not reported | not reported | not reported | – | not reported |
| Changhong AI PONT (samseong) | not reported | not reported | not reported | not reported | – | not reported |
| Haier Android TV FF Pro | 14 | works | not reported | not reported | – | not reported |
| Haier Android TV DVB (dupont) | not reported | not reported | not reported | not reported | – | not reported |
| Haier MatrixTV BE · 2 reports | 14 | works | not reported | not reported | Play Protect refused the home APK over ADB at first (`install.sh` now turns that check off for the install only and puts it back); SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Hisense HiSmartTV A4 (Toshiba) | 9 | works | not reported | not reported | – | not reported |
| Hisense SmartTV 4K FFM (hengshan) | 12 | not reported | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (the install is now watched with short looks, and an extra that still fails is skipped by itself; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Hisense HiSmartTV A4 | 11 | not reported | not reported | not reported | – | not reported |
| Chromecast with Google TV (sabrina) · 2 reports | 14 | works (casting: see below) | not reported | no Network debugging, only Wireless debugging: `adb pair`, then `adb tcpip 5555`; every restart turns it off and closes 5555 | pair and run `adb tcpip 5555` again after each restart (wireless debugging must be paired again after a reboot); SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Chromecast HD (boreal) | 14 | works (casting: see below) | not reported | same as the sabrina: Wireless debugging only, `adb pair`, then `adb tcpip 5555`; closes at every restart | pair again after each restart; SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Google TV Streamer (kirkwood) | not reported | not reported | not reported | not reported | – | not reported |
| SCBC R4 | 11 | works | not reported | 5555 | the TV's IP changed mid-setup: rediscovery (`optimize/find-tv.sh`) fixed it | not reported |
| SCBC ATV R2 | not reported | not reported | not reported | not reported | – | not reported |
| JPE at30a7 (DANSAT) | 13 | works | not reported | not reported | SmartTube (about 25 MB) uploaded to 100%, then the install ended in a read timeout on the TV (slow steps now run in the background on the TV; `SKIP_EXTRAS=1` skips the extras) | not reported |
| Philips 4K (Funai guui) | 11 | works | not reported | not reported | – | not reported |
| Philips PH1M_EA_9970A | not reported | not reported | not reported | not reported | – | not reported |
| H96_Max_X3 | not reported | not reported | not reported | not reported | – | not reported |
| KTC mt5867 | not reported | not reported | not reported | not reported | – | not reported |
| UGOOS AM8 | not reported | not reported | not reported | not reported | – | not reported |
| Vestel | not reported | not reported | not reported | not reported | – | not reported |
| SEI A1 | not reported | not reported | not reported | not reported | – | not reported |
| MOKA R3G | not reported | not reported | not reported | not reported | – | not reported |
| xangshi XS97 | not reported | not reported | not reported | not reported | – | not reported |
| SHARP AQUOS | not reported | not reported | not reported | not reported | – | not reported |

Chromecast with Google TV (sabrina, boreal) and the Google TV Streamer (kirkwood): the cast receiver reads its device credentials from the setup wizard (setupwraith). Setups before 4.2 turned the wizard off with the home switch, and after the next restart casting from a phone and the Google Home remote said «جهاز غير موثوق فيه» (untrusted device): the earlier «works» rows were never checked with a cast after a restart. From 4.2 the wizard stays on there; `optimize/dock.sh cast on|off` chooses between casting and our home as Home when the wizard keeps Home. Such a device is told by the wizard's cast provider AND a Google maker (`ro.product.manufacturer` Google, or the codename sabrina, boreal or kirkwood): other makers' Google TV builds share the wizard and its provider (a TCL G07 has it), and there the setup turns the wizard off as before.

## Google TV: Home works through the add-on

User reports (and the tester's own TV) since 4.3: on TCL G10/G08, Changhong (Android 14), Sony BRAVIA VH21, Xiaomi MiTV-AFMU0/1 the home switch fails: the HOME role
is ours, yet the Home key opens Google TV's home (`launcherx`), which the firmware starts by name. The add-on «إضافات تلفزيونك» is the
answer: its Home watch brings UrTV forward after each Home press («the person's home is ours», set by «ابدأ» or
`optimize/dock.sh home-watch on`). The in-TV setup's report says `Google TV: Home works through the add-on's watch…` (or that the
watch is NOT bound). Never turn `launcherx` off (some Google TVs then cannot start). On Xiaomi the add-on's Home key catch is off (R-310: its remote's app buttons and volume), except on the Xiaomi Google TVs listed in `RemoteButtons.XIAOMI_GTV_HOME_CATCH` (MiTV-AFMU0/1, MiTV-AXTU0, MiTV-MZTU0, MiTV-AXFU0; R-405, R-566): add a model there only from a report of that TV.

**With Google TV's home off, Google's voice commands open nothing.** Seen on a TCL 65Q6C (Smart TV Pro G08, Android 14, build AU02, 2.4 GB, remote BT_RC813A, Google app
7.55.87, UrTV 4.3.8, an old setup's `launcherx` off, 28 Dec 2026): the remote's microphone hears «افتح يوتيوب» and «ابحث في أفلام كوميدية» right, Google sends its `provider.OPEN`
answer and marks it done, and no activity starts: our home stays in front, with no message. With `launcherx` turned on for three minutes and nothing else changed, the same
commands started `launcherx/.gateway.LauncherDeepLink` in half a second and Google TV's screen came up. The answer names `launcherx`, so no other home can take it. An old setup's
TV gets that home back once «إضافات تلفزيونك» runs (`SetupHook.migrate`); until then the home says so once (`StockMigration.VOICE_OFF`). With the add-on running, its Home watch
leaves that screen alone when it comes through Google's `GatewayActivity`, the voice's way in (`HomeWatch.answer`); before, it would have put UrTV over the answer.

## When the setup wizard owns the Wi-Fi (TCL G08/G10/G14, Google TV sets)

On many TCL sets (G08, G10, G14; Android 12–14) and other Google TV sets (a G7max), the Wi-Fi network was saved during the
first-run wizard, so `dumpsys wifi` names the wizard (`cname=…setupwraith`) as its creator. Turning the wizard off would
delete the network, and with the wizard on, Home mostly stays with the stock home: the home switch used to end in «Home
switch skipped». Seen on a TCL G08 (Android 14, AU02 firmware): forgetting the network and joining it again in the TV's
Settings moved the creator to `com.android.tv.settings` at once (`android.uid.system` after a restart), the TV stayed on
Wi-Fi, and the switch in the order wizard → Wi-Fi check → new home in front → stock home off held Home, Wi-Fi and the
disabled packages through three restarts (the order is CleanYourTV's, MIT).

From 4.2 the run waits for the person (about 27 reports on 4.1 stopped at this pause and needed a second run): it reads the
owner again every 15 s for up to 10 minutes (`URTV_WIFI_WAIT`, seconds; 0 stops at once as before) and goes on in the safe
order as soon as the network is no longer the wizard's. **Fallback** when it still ends with exit 5: the TV took a new address
when it rejoined (`optimize/find-tv.sh`, then the same command), or the person could not forget the network (run the same
command anyway: it never asks twice, keeps the wizard on, and the TV may keep its own home, with UrTV on its «تلفزيونك» tile).

So `install.sh launcher` now pauses once (`Home switch paused`, exit 5) and asks the person to forget the network and join it
again; after «كمّل» it reads the owner again and switches in that order if the network moved. If it did not move (a person who forgot only the network in use), 4.3.8 asks again, up to 3 asks in all, and only then goes on as before (or at once with `URTV_WIFI_KEEP=1`).
Read only, on any set: `optimize/venv/bin/python -I optimize/tv.py "dumpsys wifi" | grep -o 'cname=[^ ]*' | sort | uniq -c`
says who owns the saved networks (no names are printed).

**Home opens by itself from the TV's settings** (a TCL on Android 11, R-412): `adb logcat -s UrTVHomeCaller` right after it says who started HOME (`system` for the Home key or Android itself, `the TV's settings`, `a maker's app`); send that line with the option's name in a report.

## The remote's shortcut keys

**The key filter** (4.4, `KeyFilterRule`). The add-on can ask Android for every key of the remote before the app in front gets it. On cheap boxes that froze the whole remote, so it is asked for only on a TV of the list: the brands and models of `RemoteButtons.tv` (TCL, Sony, Hisense, Philips Google TV, Vestel, Formovie, KTC, onn, Chromecast, Google TV Streamer, the listed Xiaomis) and the Xiaomi Google TVs of `XIAOMI_GTV_HOME_CATCH`. Never below Android 9, never on a Xiaomi of Android 11. On every other TV (Skyworth, Changhong, Haier, HKC, no-name boxes) there is no filter for anything: the Settings key and taught buttons work on our home only, and Home comes back by the window watch. A TV is added only after its real remote was tested with the filter on. Even there it is off while the screen is off and for the first seconds after a wake, while a mouse or a gamepad is connected, and where the TV's firmware runs the buttons itself (the service `HOTKEYSERVICE` answers). An add-on that freezes with it on ends itself after some ten seconds and Android starts it again; after three such ends in ten minutes the filter stays off until the TV starts again (R-730, `StuckWatch`; the log: `UrTVWatch: main thread stuck at ...`).

**A key remapper of the person's** (an accessibility service that filters keys, like Button Mapper) and the add-on «إضافات تلفزيونك» both ask Android for the remote's keys; Android gives a key to each in turn, and a key the first one keeps never reaches the other. Where the remapper stops working, `optimize/dock.sh key-filter off` turns our filter off (R-408): the remapper gets every key, and the add-on's Home catch, Settings key and app buttons over other apps stop.

After the home switch the stock launcher is switched off, and the remote's shortcut keys (Settings, YouTube, Netflix, the star)
stopped working. Six reports: Haier MatrixTV (A14), TCL G08 (three), Xiaomi MiTV-MZTU0, Changhong dangni (A14). A report found the
cause: YouTube and Netflix arrive as `KEYCODE_BUTTON_3` and `KEYCODE_BUTTON_4`, and the only receiver of Android's global-button
broadcast on these TVs is in the stock Google TV launcher (`com.google.android.apps.tv.launcherx`, its `GlobalKeyListener_Receiver`),
which is off with it. Our home now answers these keys **while it is in front**:

| Key | Android key | What our home does | Reported on | Verified |
|---|---|---|---|---|
| YouTube | `KEYCODE_BUTTON_3` (190) | opens `com.google.android.youtube.tv`, only if installed | the six reports above | key number from the report and Android's reference; needs a TV |
| Netflix | `KEYCODE_BUTTON_4` (191) | opens `com.netflix.ninja`, only if installed | the six reports above | same; needs a TV |
| TCL Netflix / YouTube / Prime Video | vendor keycodes 4062 / 4065 / 4099 (1000 and up: they reach only the window in front, so the home answers them; over other apps «إضافات تلفزيونك» opens them while UrTV is the home, except on TCL's Android 11 where no key filter is asked for; R-406) | open `com.netflix.ninja` / `com.google.android.youtube.tv` / `com.amazon.amazonvideo.livingroom`, only if installed; otherwise the key is passed on | the 2 Nov reports (`UrTVKeys`: `key=4065`) | key numbers from the reports; needs a TCL |
| TCL Guard | vendor keycode 4140 | nothing: the press, its repeats and its release are consumed (it would open TCL's memory cleaner, `com.tcl.guard`, which kills apps in the background, our adhan among them) | a TCL 65P735 in the Clean Your TV notes (`TclPhoneWindowManager`) | needs a TCL with a Guard key |
| TCL Settings (G05) | vendor keycode 4077 | like 176 and 83: a short press the TV's own settings, a long press **our** settings | the 2 Nov report (`UrTVKeys`: `key=4077`) | needs a TCL G05 |
| Settings | `KEYCODE_SETTINGS` (176), and on a TCL (seen on the owner's, build 144) `KEYCODE_NOTIFICATION` (83) | a short press opens the TV's own settings (behind `@tvsettings`); a long press (half a second) opens **our** settings (the screensaver app's `SettingsActivity`, the same screen as the «إعدادات تلفزيونك» tile of «مركز التحكم»), behind «قفل الإعدادات» (`@urtv`) | the six reports above; the TCL's own log line (`UrTVKeys`) said 83; the step-6 test of 3.145 found the key opened Android's own settings (`com.android.tv.settings`), which was the old rule, not a missed key | 176 is Android's reference number; 83 is what a TCL sends. The YouTube and Netflix keys never reach the app there (the system takes them first: they open, our log shows nothing) |
| Star | Linux `KEY_JOURNAL`, scan code 0x242 (578); Android's generic key map has no name for it, so the keycode may be `KEYCODE_UNKNOWN` (0) | what the Menu key does: the «المصادر» list (our choice: the star is the nearest thing to Menu) | TCL G08 | scan code from the report and the Linux headers; the keycode is not known, so the scan code is matched; needs a TV |

How: a key acts on the first press only; its repeats and its release are consumed, so nothing else reacts. An app that is not
installed (or that kids mode hides) leaves the key as it was. Every open goes through the family lock, so a locked app stays locked from
its key. The adhan's any-key rule is asked first.

What we did **not** find a source for, so did not map: `KEYCODE_BUTTON_1`, `_2`, `_5` and up, `KEYCODE_PROG_*`, `KEYCODE_TV_*` and the
`KEYCODE_MEDIA_*` shortcut variants on these remotes (Android's reference gives the numbers, not which TV puts an app on them). Add a key
only with a report that names it.

Honest notes:
- We do **not** register a receiver for the global-button action: the system sends it as an explicit broadcast to the component named
  in the framework's `global_keys` list, so a third-party receiver for the action is never called.
- Seen on a real TV (TCL 65Q6C, Smart TV Pro G08, Android 14, remote BT_RC813A, UrTV 4.3.8, `launcherx` off, 28 Dec 2026): `dumpsys window policy` lists
  `KEYCODE_BUTTON_3` for `launcherx`'s `GlobalKeyListener_Receiver`, and two presses of YouTube on our home went to no window (no `UrTVKeys` line, nothing opened). Prime
  Video (4099) on the same screen left `UrTVKeys: key=4099` and opened. So there a `KEYCODE_BUTTON_3` YouTube button works only through «إضافات تلفزيونك», on our home too.
- On other TVs still unverified, and possibly against us: AOSP's `PhoneWindowManager.interceptKeyBeforeDispatching` calls `GlobalKeyManager.handleGlobalKey`
  **before** the key is dispatched, and consumes the keys listed in `global_keys` even when the receiver it names is disabled. So on a TV that
  lists these keys in `global_keys` the key is probably taken **before our home sees it**, and the handling in our home does nothing there.
  The code stays (it costs nothing and acts only on these keys); **verify on the TV** whether the key reaches `dispatchKeyEvent` at all:
  `adb logcat -s UrTVKeys` prints `key=<keycode> scan=<scancode>` for every first press that reaches our home. Inside other apps only the
  Settings key is ours (below, «The Settings key outside our home»); YouTube, Netflix and the star are not seen there.
- A short press of the Settings key on our home opens the TV's own settings on purpose; a long press opens ours. If a long press still opens Android's own settings, the TV took the key before our home saw it (no `UrTVKeys` line with `key=83` or `key=176` appears while the key is pressed on our home): then nothing in the app can change it; use the «إعدادات تلفزيونك» tile of «مركز التحكم» instead.
- Apart from what the notes above say was seen on a TV, nothing here is checked on a real one yet: each row needs one press on each of the six models.

### The Settings key outside our home

The report: on a TCL with a receiver on HDMI, the Settings key did nothing, so the picture mode («توفير الطاقة» → قياسي، رياضة، حيوي),
which the TV keeps per input, could not be changed. The key's handler is a receiver inside the stock launcher, which the home switch turns
off. The stock launcher stays off (the owner's decision: speed); the accessibility service of the add-on «إضافات تلفزيونك» (UrTV Extras) answers the key
instead (`SettingsKey.java`, tests/settings_key_test.py). It is `ExtrasA11yService` since 4.3.3; `TypeService`, below, is its old name from when it was in the home app:

| In front | Settings key (176, or 83 on a TCL) | Any other key |
|---|---|---|
| our home | the home's own path (RemoteKeys): a short press the TV's own settings (`@tvsettings`), a long press (500 ms) **our** settings (`@urtv`) | the home's own; the service does not even ask for keys then |
| another app (HDMI, Live TV, Netflix, our settings app, the screensaver) | the TV's settings (`SettingsKey.TV_SETTINGS_ACTIONS`: `android.settings.SETTINGS` for now), behind `@tvsettings` (with the PIN wanted the home comes up and asks it); its repeats and release are consumed | passed on at once, untouched, not kept, not logged |
| anything, while a stock home is enabled (a TV that kept it) | left to the TV (its own receiver answers it) | untouched; the service does not ask for keys |

How: the service's xml (`extras_service.xml`) declares `canRequestFilterKeyEvents` (the right to ask); `TypeService` sets `FLAG_REQUEST_FILTER_KEY_EVENTS` with
`setServiceInfo` only while our home is not resumed and no stock home answers HOME, and clears it when the home comes back. While it is
set every key passes through `onKeyEvent`, which returns at once for anything but 176/83; the TV's settings open after the key is
answered (posted), so the TV never waits on us. Log (tag `UrTVType`): `settings key=watch|off|open|panel|pin|failed`, fixed words only.

**TCL, Android 14: the key opens TCL's own quick settings** (`SettingsKey.tclPanel`). TCL's settings app has an exported service with no
permission, `com.tcl.settings.SHOW_WINDOW` in `com.android.tv.settings`; started with `Type=quicksettings` it draws TCL's quick settings (energy
saving and picture, sound preset, light sensor, Wi-Fi, and the way to all the settings) as a window over whatever is in front. Checked on a TCL
Smart TV Pro (G08), Android 14, over a playing streaming app: the player stayed the focused app, its sound went on, and the focus came back to it when the
panel closed. So the film keeps its HDR while the picture is changed, which `android.settings.SETTINGS` (another screen) cannot do (issue #37).
The key itself arrives as 83 with a streaming app in front, and an accessibility key filter there does get it (checked on the same TV with another app's
service). Not checked: over HDMI and Live TV, and other TCL models. To look, from the computer, with a film on:
`am startservice -a com.tcl.settings.SHOW_WINDOW -p com.android.tv.settings --es Type quicksettings`. An older TCL, a TV without the service
or a refusal: the TV's settings page, as before.

Updating a TV where the service is already on: the enabled list (`enabled_accessibility_services`) names the component only, and Android
re-reads the service's xml when the package is replaced, so the new capability comes with the update; **no one turns the service on
again** (only touch exploration has a grant list of its own; the consent dialog with its capability list is shown only when the service is
turned on in the TV's settings). What the update does need is the rebind Android sometimes skips after replacing a package: `A11yHeal`
(with `WRITE_SECURE_SETTINGS`, granted with Family DNS) or the next restart. Where the service was never on: `optimize/dock.sh extras-setup`
once, or the person in the TV's accessibility settings.

What is not known yet (needs the TV): whether a TCL lets the accessibility filter see 83 while `com.tcl.tv` / the HDMI input is in front
(a key the system consumes before apps is never given to the filter: Android passes only keys meant for the user); whether the TV's
settings opened over HDMI change that input's picture mode. A known intent for the TV's own picture / quick settings of the input in front
is not in our lists (TCL's `com.tcl.settings.SHOW_WINDOW` service in docs/dev/VERIFY-2026-10.md is known for «Audio Only» only, and is not used
for anything else here): to look on the TV, `cmd package query-activities --brief -a android.intent.action.MAIN com.tcl.settings` and
`dumpsys package com.tcl.settings | grep -iE 'picture|quick'`. A found action goes in front of `SettingsKey.TV_SETTINGS_ACTIONS` (one
line) and in the manifest's `<queries>`.

### «وضع الرسيفر» (the stock launcher kept on): design only, not built

The owner's fallback, for a TV where the key above cannot work: an opt-in setting (off by default) that keeps the stock launcher enabled
so its receiver answers the Settings key, while our home stays Home, the stock launcher's background work is reduced, and its home window
is sent to ours. Studied, and not built now, because on a TCL the middle part cannot hold:

- **Our home cannot stay Home with `launcherx` enabled on a TCL.** «Why Home can't simply be changed on a TCL» (docs/OPTIMIZE.md): the
  HOME role, `set-home-activity` and the picker all report success and change nothing; the firmware starts `launcherx` by name on every
  Home press and at boot (`startDockOrHome`, `TclBootAppManager`). Enabling it is the same as `optimize/restore-home.sh`.
- **Keeping only its receiver is not possible from ADB.** Turning off just the stock launcher's home activity (`pm disable
  <pkg>/<activity>`) is refused to the shell for any app that is not a test build (Android's PackageManager:
  «Shell cannot change component state for …»; the shell may only switch whole packages). The app itself cannot change another app's components at all.
- **"Its home window redirected to ours"** would need `TypeService` to read the package of every window change (today it reads none) and
  start our home each time Google TV's comes up: Google TV loads first on every Home press (the slowness the owner wants to avoid), with a
  risk of a loop against the firmware's own `startDockOrHome`.
- What the agent could do safely: the standby bucket (`am set-standby-bucket com.google.android.apps.tv.launcherx restricted`, recorded and
  restored like the Play Store's in tweaks.sh); an app that is Home is still made active by every Home press, so it saves little.

What exists today for such a TV, with its honest cost: `optimize/restore-home.sh` (the stock home back, with the journal) turns «receiver
mode» on, and Home then opens Google TV (ours from its «تلفزيونك» tile); `optimize/install.sh launcher` switches back. If it is wanted as
a setting later: `optimize/dock.sh receiver-mode on|off`, written on top of `home-journal.sh` (`jwrite`/`jrestore`, the same journal and
exact restore as the home switch, plus the bucket line), the setting row only showing the state and the command, because enabling or
disabling a package needs the shell (the TV's own local ADB of «إعداد تلفزيوني» could run it). First on the TV: with `launcherx` enabled and
ours holding the HOME role, does Home open ours on this firmware at all? If not, the mode is the stock home and nothing more.

## When there is no ADB in the TV's own menus

Three kinds of set came up in reports where `optimize/find-tv.sh` found nothing because ADB could not be turned on the usual way
(Settings → Device preferences → About → press «Build» 7 times → Developer options → USB debugging / Network debugging):

- **Droidlogic (Amlogic) and CVTE boards** (many unbranded TVs and the TVs built on them for small brands): Developer options may be
  missing or show no debugging switch. On these boards ADB is in the **factory (service) menu**, opened with a remote key sequence that
  differs by board and maker (look it up for the exact model, never guess). There, turn on only the ADB item («ADB», «USB debug»,
  «Network ADB» or similar) and leave the menu: **change nothing else there** (the panel, white balance and region values have no undo
  for a person). Then `optimize/find-tv.sh` as usual. The person does this with the remote; the agent only says the steps.
- **An operator's box** (an IPTV or OTT box from a telecom, with the operator's own image, such as the JAWWY row above): the operator may
  lock Developer options, remove apps installed over ADB (`install.sh` then installs with the Play Store as the installer, once), and
  keep its own launcher. The limit is the operator's: where Developer options are locked there is no ADB and no setup from a computer;
  UrTV can still be installed from the box's own store or a downloader app and used as an app (and as the screensaver where the box lets
  a third-party screensaver run). Never try to unlock or root an operator's box.
- **A Mi Box with no ADB route** (a Xiaomi Mi Box whose firmware has no Network debugging, only USB debugging, and Android 9, so no
  Wireless debugging either): its USB port is a host port, so a computer cannot reach adbd over a cable, and there is no way in over
  the network. There the setup cannot run, from a computer or on the TV («إعداد تلفزيوني» also talks to the TV's adbd): install UrTV with
  a downloader app and use it from the apps row; say so to the person plainly instead of retrying the scan.

## D-pad direction on the home screen and its rows

The home screen reads right to left. The favourites row (the app tiles under the pills) puts the **first favourite at the right edge**:
**right** moves toward the first favourite, **left** moves away from it, toward the last. The pills row above reads the same way
(«المصادر» at the right end, or «يُتلى الآن» when it shows). On a TV whose own D-pad feels reversed (four reports, a Sony and a TCL),
the key is not swapped: the row simply starts on the right, like Arabic text, so «right» is «back toward the start». The first fix
(a held key walks the row by hand) is in; the screens built in code now pin their own direction, and the surah grid keeps a key at
its end instead of handing it to Android.

## On the computer

- **macOS:** Homebrew's Python 3.12 or 3.13 (`brew install python@3.12`). python.org's Python has no certificates
  and the system 3.9 can't load the ADB package; `optimize/setup.sh` picks a good one and sets up the certificates.
- **Windows:** clone into a short folder such as `C:\UrTV`; Git and Python come from winget
  (`winget install -e --id Git.Git --source winget`, `winget install -e --id Python.Python.3.12 --source winget`); run every script in Git Bash.
