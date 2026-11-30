# Icons check, all our apps (30 Nov) — read-only, TV muted

TV: 3840×2160 physical (override 1920×1080), **density 320 (xhdpi)**. A TV banner slot is 320×180 dp = **640×360 px at xhdpi**. Installed APKs pulled with `--pull` (read-only), image sizes listed with tester/icons/dims.py; manifest `android:banner` / `android:icon` resource ids read from the binary manifest (aapt2/apksigner not available on this PC).

| App (package, version) | Launcher activity | Banner | Verdict |
|---|---|---|---|
| **Rescue** sa.urtv.rescue 4.3.3 | RescueActivity | `android:banner` = **0x7f010000 = the same resource as `android:icon`** (0x7f010000). The APK has only 3 images: res/g4.png **96×96**, res/p0.png **144×144**, res/O4.png **192×192** (all square launcher icon, rounded dark-green tile). **No banner image exists.** | **PROBLEM — this is the owner's complaint.** The TV puts a square 96–192 px icon into a 16:9 banner slot (640×360 px at xhdpi): it is not a rectangle, it is upscaled ~1.9× and so looks pixelated (shots/rescue-icon-as-banner-vs-home-banner.png, left). Fix: ship a real banner (drawable-xhdpi/xxhdpi 640×360 or 1280×720, separate `android:banner`). |
| Home sa.urtv.home 4.3.7 | via the system chooser (several MAIN/LEANBACK activities) | banner 0x7f060002, images **320×180 and 480×270 only** | Correct 16:9 design, **soft**: no 640×360 / 1280×720 variant, so at xhdpi (density 320) the 480×270 is upscaled 1.33× (more on the 4K panel). Minor. Also `resolve-activity -c LEANBACK_LAUNCHER` answers with the Android ResolverActivity (two launcher entries), not our activity. |
| Screensaver sa.urtv.screensaver 4.3.7 | YourTvHubActivity («تلفزيونك», shown in Settings → All apps) | banner 0x7f020000, **320×180, 480×270 only** (same as home) | Same as home: right shape, no xhdpi variant. |
| Player com.urtv.player 0.9.16-beta17 | MainActivity | banner 0x7f040005, one **640×360 webp** | OK size/shape. |
| Doctor sa.urtv.doctor 1.0.0.1007 | MainActivity | banner 0x7f010004, **320×180, 480×270, 640×360** | OK (clean 16:9 green card, shots in tester/doctor/shots-1007/banner-640x360.png). |
| Extras sa.urtv.extras **4.4** (beta) | none (accessibility service, «No activity found») | none needed | OK. Note: still at 4.4 (654) while home/screensaver are 4.3.7 (690) — the 4.3.7 `install.sh all` did not change it. |

Where the TV shows them: Android TV Settings → All apps lists (shots/android-all-apps-our-four.png) draw square icons only: «إنقاذ تلفزيونك» (rescue), «تلفزيونك» and «شاشة تلفزيونك» (white rounded square + dark monitor), «فحص تلفزيونك» (green square) — all clean at list size, no bars. The banner itself is drawn only by a banner launcher; this TV's home does not draw our apps (our home row shows third-party tiles only, shots/our-home-apps-row.png), so the rescue's banner can only be seen on a stock Google TV launcher (launcherx) — which I did not switch to. I did not reach the «كل التطبيقات» page of our home with the D-pad this time (focus went to the header chips).

Summary: **1 real problem (rescue banner = square icon, 96–192 px)**, 2 minor (home/screensaver banners lack xhdpi 640×360), rest OK.
