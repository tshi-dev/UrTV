# adhan-youtube (S-63) — 2 Dec 2026

TV: TCL G08, apk-next installed with install.sh (UrTV 3.731). Volume set to ~10 for the test, then back to 18 and muted; idle timeout 45000; density: no override; size override 1920x1080 as before. Screenshots with the owner's YouTube avatar are NOT pushed.

| Step | Result |
|---|---|
| 1. Quran live video on YouTube, sound on, volume ~10 | PASS (AudioTrack `started`) |
| 2. `music.sh adhan now` | PASS, but only if the home's music service is already running (see finding) |
| 3. YouTube pauses during adhan, resumes by itself within 3 s | PASS. Trigger 03:33:57; YouTube `paused` at 03:33:59 (adhan `started`); adhan ended 03:37:21; YouTube `started` again at 03:37:22 (≤1 s, sampled every ~0.5 s). Adhan ≈ 3 min 23 s. |
| 4. Surah in «تلاوة وأذان» + adhan: surah comes back | PASS. Focus: surah req=1 03:16:46, adhan req=2 (transient) 03:17:09, surah req=1 03:20:32 — gap ≈ 1 s |
| 5. Focus held by sa.urtv.home after adhan | PASS. After `music.sh stop`: focus stack empty, no sa.urtv.home playback |

**PASS 5  FAIL 0**

## Finding (not part of the 5 steps)
`music.sh` commands sent while another app (YouTube) is in front fail silently: system log says "Background start not allowed: service Intent{act=sa.urtv.home.PLAY_ADHAN … MusicService}" (Android 12+ foreground-service restriction) although the script prints "Adhan playing." Two attempts (YouTube in front, service not running) → adhan never started, YouTube stayed `started` for 440 samples. It works when MusicService is already alive (I started a surah from HOME, paused it, then opened YouTube). The real alarm-started adhan path was not exercised; `music.sh status` shows adhan=off (owner's setting, untouched).

Raw: raw/timeline5.txt (YouTube step 3), raw/timeline2.txt (surah step 4), raw/trigger5.txt.
