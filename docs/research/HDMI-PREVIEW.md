# A live HDMI picture in the home (spike)

A user asked for a small live picture of the HDMI input inside the home screen, as LG webOS shows it. Today the home only lists the inputs
(`InputLabels`, through `TvInputManager`), and they can be put in the favourites. This spike asks two questions: can a home that is not a
system app show that picture at all, and on which TVs? It has a hidden test screen, `HdmiPreviewTestActivity`, and tester steps at the end.
**Nothing in the home uses it yet.**

## Verdict

1. **It works in principle.** In AOSP (Android 13), `createSession` and `tune` on a passthrough input check no permission, no system UID,
   no foreground state and no default HOME. Ordinary apps have shown HDMI in a `TvView` (Fire TV Cube, TCL/Realtek).
2. **The at30a7 is a good candidate.** It is a DroidLogic (Amlogic) TV. Amlogic's reference TV input switches to a "preview window" mode
   when the surface is smaller than 720×480, and has a PiP path for its own launcher. The TV's firmware may still differ from that code.
3. **Likely:** Amlogic, Realtek and MediaTek TVs, and the Fire TV Cube. **Unknown:** TCL Google TV, Xiaomi, Hisense Android TV.
   **Never:** boxes and sticks with no HDMI-in (Chromecast/Google TV Streamer, most Android boxes), where the list is empty.
4. **Risks:**
   - The sound may not mute (Amlogic ignores `setStreamVolume` for HDMI), and the input takes no audio focus.
   - The picture is black under a translucent window or overlays on some HWCs.
   - The preview takes the input away from the TV's own player.
   - Vendors may send CEC from `onTune`.
5. **Next step:** run the test screen on the at30a7 and collect the `UrTV-HDMI` log. Build a feature only if the picture shows, stays
   silent or can be silenced, and does not switch the TV's source.

## 1. `TvView.tune(inputId, buildChannelUriForPassthroughInput(id))` from a third-party app

**No permission is checked on this path.** In `TvInputManagerService` (android13-release):

- `createSession` resolves only the calling user. It refuses a session (null token) only when the user is not the current one, the input
  id is unknown, or the service is reconnecting.
- `tune` has no permission check. For a passthrough URI it returns early, before the watch-history log.
- `getTvInputList` has no permission check. The list is built in system_server, so Android 11+ package visibility does not hide inputs
  (inferred).
- There is no package blocklist, and the app does not have to be the default HOME.

**The gated calls are elsewhere:**

- `ACCESS_TUNED_INFO` gates only `getCurrentTunedInfos`.
- `TV_INPUT_HARDWARE` gates `acquireTvInputHardware`, which the vendor's TV input service (TIS) calls, not the app.
- `setMainSession` needs `CHANGE_HDMI_CEC_ACTIVE_SOURCE`. `TvView` calls the `@SystemApi` `setMain()` only when it holds that permission,
  so a third-party `TvView` never makes the TIS's `onSetMain(true)` run.

**The picture is a hardware plane.** The HAL gives the compositor a sideband stream (`TV_STREAM_TYPE_INDEPENDENT_VIDEO_SOURCE`) and sets
no scaling rule. Showing it in a small window depends on the HWC and the vendor TIS. The plane cannot be captured: screencap and PixelCopy
read black, so a tester must look at the screen itself.

Sources:
- https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/services/core/java/com/android/server/tv/TvInputManagerService.java
  (createSession, tune, getTvInputList, getCurrentTunedInfos, setMainSession)
- https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/media/java/android/media/tv/TvView.java (setMain and the
  permission check)
- https://github.com/aosp-mirror/platform_hardware_libhardware/blob/android13-release/include/hardware/tv_input.h
- https://source.android.com/docs/devices/tv (passthrough inputs and `buildChannelUriForPassthroughInput`)

### Vendor limits

| Platform | What is known | Source |
|---|---|---|
| **Amlogic / DroidLogic** (the at30a7: «DroidLogic at30a7», sold as JPE/DANSAT, Daewoo, Skytech; docs/TVS.md) | The reference TIS switches to `SetPreviewWindowMode(true)` for a surface under 720×480. `Hdmi1InputService` takes an `is_pip` tune parameter, and the CEC manager knows a "droidlogic launcher pip" mode. **HDMI ignores `setStreamVolume`** ("used for parental control, so HDMI source don't need it"). The hardware is acquired with a BACKGROUND priority hint. The at30a7's own firmware is not checked. | https://github.com/khadas/android_vendor_amlogic_reference_apps_TvInput (TvInputBaseSession.java, Hdmi1InputService.java, DroidLogicTvInputService.java); https://github.com/udhaykumarbala/cleanyourtv-app/issues/4242 |
| **TCL with a Realtek RTD2851** (Android 9) | Works full screen in a sideloaded `TvView` launcher. The picture is black under a translucent activity (HWC: "invalid sideband 0/0"). Fading overlays leave ghost rectangles. `reset()` right before a new tune froze the picture. | https://github.com/ianlyo/TCL-Android-TV-HDMI-R851T02 |
| **Fire TV Cube 3** (Fire OS 7) | An ordinary app lists the input and plays it in a `TvView`, full screen or in a zone, with views over it. `setStreamVolume` mutes it. | https://github.com/screentinker/screentinker (LiveInput.kt, LiveInputPlayer.kt) |
| **AOSP "Wisdom" boards** | The Glassio launcher opens inputs full screen in its own `TvView`. | https://github.com/mohammadmrh12/glassio (InputActivity.kt) |
| TCL Google TV, Xiaomi (PatchWall), Hisense Android TV, generic MediaTek | No report either way. Play Store "Go to HDMI" apps only switch the source. Test before promising anything. | https://www.appbrain.com/app/go-to-hdmi2-input/com.mpiero.android.tvhdmi2 |
| Hisense VIDAA, LG webOS, Samsung Tizen | Not Android: out of scope. | |

## 2. Boxes with no HDMI-in

`TvInputManagerService` starts on any device with `FEATURE_LIVE_TV` or `FEATURE_LEANBACK`, so every Android TV device has it (SystemServer).
On a box without HDMI-in:

- `getTvInputList()` is empty, or holds only third-party inputs. The test screen shows «listed: 0 (no HDMI input…)».
- Tuning an id that is not there logs "Failed to find input state". The session token is null and `TvView` calls `onConnectionFailed`.
  Nothing throws.

The home must therefore hide the preview when there is no passthrough input.

Source: https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/services/java/com/android/server/SystemServer.java

## 3. Audio focus and CEC

**CEC.** `HdmiControlService.deviceSelect` and `portSelect` need the `HDMI_CEC` permission, so only the vendor TIS calls them. In the
Amlogic reference, the TIS switches the active source only in `onSetMain(true)` ("Only in here should the TvInput switch to the active
source"). A third-party `TvView` never triggers that, so on Amlogic a preview **should not** send Routing Change or Set Stream Path, and
should not wake the device. The tune still moves the TV's internal HDMI switch, and other vendors may send CEC from `onTune`. This is
inferred from the code and **not yet checked on the at30a7**: tester step 6 checks it.

**Audio.** In AOSP the HDMI sound is an AudioPatch from the HDMI source to the speakers, with its gain set from `setStreamVolume`. It does
not request audio focus, so the preview plays over the home's own sound (the adhan, a station). `setStreamVolume(0)` mutes it on Fire TV,
but the Amlogic reference ignores it for HDMI. The test screen starts with volume 0; the tester reports whether that was silent.

**Contention.** A vendor HDMI TIS usually keeps one current session, and a new `acquireTvInputHardware` releases the previous holder. A
preview in the home can take the input from the TV's own player, and the player can take it back. The test screen calls `TvView.reset()`
in `onStop`, so it never keeps the session when it goes away. Per the TCL report, it never resets right before a new tune.

Sources:
- https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/services/core/java/com/android/server/hdmi/HdmiControlService.java
- https://github.com/aosp-mirror/platform_frameworks_base/blob/android13-release/services/core/java/com/android/server/tv/TvInputHardwareManager.java
- https://github.com/khadas/android_vendor_amlogic_reference_tv (DroidLogicHdmiCecManager.java, `onSetMain`)

## 4. Other launchers

| Launcher | What it does with inputs | Source |
|---|---|---|
| Projectivy | 4.70-beta01 added "Live Tv support (probably imperfect as it's often depending on the OEM)" through an app like Live Channels; later notes mention an "internal tv view". No live HDMI thumbnail and no system/ADB variant documented. | https://github.com/spocky/miproja1/releases |
| Glassio | Opens an input full screen in its own `TvView`; no preview. | https://github.com/mohammadmrh12/glassio |
| TCL HDMI launcher (ianlyo) | Full-screen `TvView`; no preview. | https://github.com/ianlyo/TCL-Android-TV-HDMI-R851T02 |
| ATV Launcher, FLauncher, Wolf, Dispatch | Input shortcuts only; no live picture found. | https://www.xda-developers.com/flauncher-android-tv/, https://www.androidauthority.com/projectivy-launcher-android-tv-3684205/ |

No third-party launcher we found ships a small live HDMI picture. Vendors' own launchers do: Amlogic's "launcher pip", and webOS.

## Tester steps

The test screen is in this branch's home APK (the Build run's `apks` artifact, signed with our key, so it installs over the home as an
update). It has no launcher entry and only `adb shell` can open it: it is exported behind `android.permission.DUMP`. Use the TV's ADB
connection from the setup (`optimize/`). Replace `<TV>` below with that connection; do not write it into a report.

1. Plug a source that is on into an HDMI port (a game console or a receiver; not a TV stick that sleeps). **Turn the TV's volume down to
   about 10 first**: the sound may not mute.
2. Install the home from the artifact:
   `adb -s <TV> install -r urtv-home.apk`
   If it says the signature does not match, stop and ask; do not uninstall anything.
3. Start the log, in a second window:
   `adb -s <TV> logcat -c && adb -s <TV> logcat -v time UrTV-HDMI:V TvView:V TvInputManagerService:V HdmiControlService:V *:E | tee hdmi-preview.log`
4. Open the screen:
   `adb -s <TV> shell am start -n sa.urtv.home/.HdmiPreviewTestActivity`
   - The first line is `start sdk=… live_tv=… tvInputManager=true`.
   - On the left, one row per input: its name, type, passthrough or not, state (`CONNECTED`, `CONNECTED_STANDBY`, `DISCONNECTED`) and id.
5. With the D-pad, go to the HDMI row with the source and press OK. Write down:
   - **a.** Is there a picture in the 640×360 box, or is it black? Does it fill the box, or does the TV switch to full screen?
   - **b.** Which callbacks came: `onVideoAvailable`, or `onVideoUnavailable reason=…` (with the reason name), `onConnectionFailed`,
     `onDisconnected`, `onTracksChanged` (the video size)?
   - **c.** Is there sound, though the screen says «muted»? Press OK on «Sound» twice (on, then muted again): did the sound change?
6. Side effects (CEC):
   - Did the source device wake up, or the receiver switch to it, when you pressed OK?
   - Press BACK: does the TV stay on the home, or switch to the HDMI input?
   - When you open the TV's own HDMI input afterwards, does it show at once?
7. Choose another HDMI port, with nothing plugged in. Press OK and note the callback: `onVideoUnavailable` with `NOT_CONNECTED` or
   `UNKNOWN`, or nothing.
8. Press OK on «Stop (TvView.reset)»: the box goes black and the log says `reset`. Press BACK: the log says
   `onStop: reset (session released)` only if a tune was still on.
9. Stop the log (Ctrl+C). Send `hdmi-preview.log` and the answers to 5–7 with
   `optimize/share.sh --preview --problem --owner "HDMI preview test" "<answers>"`, then `optimize/share.sh --send`. A phone photo of the
   screen at step 5 helps, because the picture cannot be screenshotted.

On a box without HDMI-in, step 4 shows «listed: 0 (no HDMI input: a box without HDMI-in?)», and that is the whole result.
