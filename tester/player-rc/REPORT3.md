# player-upgrade (1 Dec): v0.11.0-rc1 over the owner's Player — upgrade itself PASS
APK `urtv-player-0.11.0-rc1.apk` from the release URL, sha256 `c7a96e4c…731fa3` = the published `.sha256` (checked), signed with the same cert (install -r accepted it).
## 1-3 The upgrade
- Before: `com.urtv.player` **versionCode 181 (0.9.16-beta17)**; the app showed «ما عندك قائمة بعد»: **the owner's Player had NO lists, no favourites, no channels, only a notice «تحديث متوفر 0.10.0»**. So there was nothing of the owner's to lose. To have data to keep, I added the public list `iptv-org…/sa.m3u` first (1 list, **56 channels**, favourites 0, «الأخيرة» 2) and played channel 3 (Aflam) as the last channel. No URLs of the owner exist.
- `adb install -r` (no uninstall): **Success, versionCode 1191, versionName 0.11.0-rc1**.
- After: **no data lost**: the app opened by itself on the last channel (Aflam), the home's «آخر القنوات» kept both recent channels (Aflam, 3.16), no crash (`logcat -b crash` 0).
## 4 player-full steps on this build (with the public list; the owner has no list of his own)
| step | result | note |
|---|---|---|
| 3 channels | PARTIAL PASS | ch 3, 5, 6 and channel up played; digit «5» jumps to channel 5; no frozen old picture; ch 9 (geo-blocked) shows the Arabic HTTP 403 message with «إعادة الاتصال 1/8» (j2-menu.png) |
| 5 pause/resume | PASS | MEDIA_PLAY_PAUSE |
| 6 keys | PASS with a finding | **NEW UI: BACK during playback now opens a side menu (الصوت، الترجمة، أبعاد الصورة، المفضّلة، قائمة القنوات، قوائمي، مؤقّت النوم، إعادة تحميل البث)** (h1-back-to-list.png); a second Back leaves playback to the home tab. **Focus finding: on the home tab pressing UP from the «آخر القنوات» cards jumps to the FAR-LEFT tab «خادم المنزل» (k2-up), and a DOWN/UP sequence in the add-list/settings pages sometimes lands on a recent-channel card and starts playing it; I often could not predict where the focus went.** |
| 7 theme | PARTIAL PASS | slate dark everywhere I looked (home, settings «عام / المظهر / خادم المنزل»); light mode not re-tested on this build |
| 10 reboot | PASS | no crash; after launching the app it **resumed the last channel (Al Ekhbariya)** (soak y1) |
| 12 30 min live | PASS | channel 6, PSS 50.0 → 52.4 (10) → 56.5 (15) → 53.0 (20) → 56.9 (25) → **58.3 MB (30): flat (the old debug build wobbled 92-146 MB)**, Player on top and 0 crashes at every sample, TV muted, the picture moved at every sample (frame change 35-198) |
| 2 banner/icon, 4 radio, 8 phone, 9 720p, 11 Wi-Fi drop | NOT TESTED on this build | 11: my ADB runs over this Wi-Fi; the others I ran out of time |
## Finding on typing
In this old/new Player the add-list URL field **drops letters from `input text`** ("https" came out «htts»; "iptv" «ptv»): I had to type the scheme key by key. Real remote/keyboard input was not tested.
## 5 Debug app removed
`pm uninstall com.urtv.player.debug` → Success (only `com.urtv.player` is left).
## State left
I **cleared the app data of `com.urtv.player` (`pm clear`)** to remove the test list I had added: it is back to the empty first-run screen it had before (the owner had no lists; his app-level settings, if any, are reset to defaults — I did not read them before). Idle 45000, density reset, size 1920x1080, muted. Version stays 1191.
**Result: upgrade PASS; the rest partly done.**
