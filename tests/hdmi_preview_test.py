#!/usr/bin/env python3
"""Spike (docs/research/HDMI-PREVIEW.md): the hidden HDMI preview test screen stays hidden and harmless.
- in the manifest: exported only behind android.permission.DUMP (adb shell and the system), no intent filter (no launcher entry, no HOME);
- nothing in the app opens it;
- it logs to UrTV-HDMI, starts muted, and releases the session (TvView.reset) when the screen goes away.
Run: python3 tests/hdmi_preview_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  ({detail})"))
    if not ok:
        failed += 1


man = (HOME / "AndroidManifest.xml").read_text(encoding="utf-8")
m = re.search(r'<activity\s[^>]*android:name="\.HdmiPreviewTestActivity"[^>]*?(/>|>(.*?)</activity>)', man, re.S)
check("the test screen is in the manifest", m is not None)
if m:
    tag = m.group(0)
    check("exported only behind DUMP (the shell holds it, no app can)", 'android:exported="true"' in tag and 'android:permission="android.permission.DUMP"' in tag, tag)
    check("no intent filter: no launcher entry, never a HOME", "<intent-filter" not in tag, tag)

src = (HOME / "java/sa/urtv/home/HdmiPreviewTestActivity.java").read_text(encoding="utf-8")
check("logs to the tag UrTV-HDMI", 'TAG = "UrTV-HDMI"' in src and "Log.i(TAG" in src)
for cb in ("onConnectionFailed", "onDisconnected", "onVideoUnavailable", "onVideoAvailable", "onTracksChanged"):
    check(f"logs {cb}", re.search(r"public void " + cb + r"\(.*?\)\s*\{[^}]*log\(", src, re.S) is not None)
check("tunes the passthrough URI", "TvContract.buildChannelUriForPassthroughInput(id)" in src and "tv.tune(id, uri)" in src)
check("starts muted", re.search(r"private boolean sound;", src) is not None and "setStreamVolume(sound ? 1f : 0f)" in src)
stop = re.search(r"protected void onStop\(\)\s*\{(.*?)\n    \}", src, re.S)
check("the session is released when the screen goes away", stop is not None and "tv.reset()" in stop.group(1))

others = [p.name for p in (ROOT / "android").rglob("*.java") if p.name != "HdmiPreviewTestActivity.java"
          and "HdmiPreviewTestActivity" in p.read_text(encoding="utf-8", errors="replace")]
check("nothing in the apps opens it", not others, others)

sys.exit(1 if failed else 0)
