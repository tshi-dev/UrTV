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
for p in "com.google.android.youtube.tv:YouTube" "com.crunchyroll.crunchyroid:Crunchyroll" "com.netflix.ninja:Netflix" "com.apple.atve.androidtv.appletv:Apple TV" "com.disney.disneyplus:Disney+" "com.spotify.tv.android:Spotify"; do
  i=$((i+1)); pkg=${p%%:*}; label=${p#*:}
  d=$(mktemp -d)
  cat > "$d/AndroidManifest.xml" <<M
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30"/>
  <application android:label="$label" android:hasCode="false">
    <activity android:name="android.app.Activity" android:exported="true">
      <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
    </activity>
  </application>
</manifest>
M
  "$BT/aapt2" link -o "$d/stub.apk" --manifest "$d/AndroidManifest.xml" -I "$JAR" >/dev/null
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android "$d/stub.apk"
  cp "$d/stub.apk" "$OUT/app$i.apk"
done
ls "$OUT"
