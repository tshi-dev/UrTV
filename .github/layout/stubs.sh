#!/usr/bin/env bash
# The owner's dock on the emulator: launchable stub apps under the real package names CouchFaces knows (their faces are drawn), so the tiles
# in the shots are the ones on the owner's TV (a white Netflix tile on a light dock among them). Built like .github/screens/make_stubs.sh.
#   stubs.sh OUT_DIR
set -euo pipefail
OUT=$1
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
JAR=$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)/android.jar
KS="$HOME/.android/debug.keystore"
if [ ! -f "$KS" ]; then mkdir -p "$HOME/.android"; keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1; fi
mkdir -p "$OUT"
i=0
# each with its own icon and TV banner (stub_art.py: its colour and name), like a real app; the last has neither on purpose: it must show as its
# monogram (docs/design/LAYOUT.md §8), never the system's robot, and measure.py fails the run on a tile drawn from the default icon
for p in "com.google.android.youtube.tv:YouTube:FF0033" "com.crunchyroll.crunchyroid:Crunchyroll:F47521" "com.netflix.ninja:Netflix:FFFFFF" "com.apple.atve.androidtv.appletv:Apple TV:111111" "com.disney.disneyplus:Disney+:0B1F59" "com.spotify.tv.android:Spotify:1DB954" "tv.shahid.stub:Shahid:00A99D" "org.example.bare:قناة الأخبار:-"; do
  i=$((i+1)); pkg=${p%%:*}; rest=${p#*:}; label=${rest%%:*}; colour=${rest##*:}
  d=$(mktemp -d)
  art=""
  if [ "$colour" != "-" ]; then
    python3 "$(dirname "$0")/stub_art.py" "$d/res" "$label" "$colour"
    "$BT/aapt2" compile --dir "$d/res" -o "$d/res.zip" >/dev/null
    art='android:icon="@mipmap/icon" android:banner="@drawable/banner"'
  fi
  cat > "$d/AndroidManifest.xml" <<M
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30"/>
  <application android:label="$label" android:hasCode="false" $art>
    <activity android:name="android.app.Activity" android:exported="true">
      <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
    </activity>
  </application>
</manifest>
M
  if [ -n "$art" ]; then "$BT/aapt2" link -o "$d/stub.apk" --manifest "$d/AndroidManifest.xml" -I "$JAR" "$d/res.zip" >/dev/null
  else "$BT/aapt2" link -o "$d/stub.apk" --manifest "$d/AndroidManifest.xml" -I "$JAR" >/dev/null; fi
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android "$d/stub.apk"
  cp "$d/stub.apk" "$OUT/app$i.apk"
done
ls "$OUT"
