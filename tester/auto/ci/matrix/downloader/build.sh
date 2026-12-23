#!/bin/bash
# the CI downloader's APK, with the SDK's own tools: build.sh OUT.apk
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); out=$(realpath -m "$1")
bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); jar=$(ls -d "$ANDROID_HOME"/platforms/android-3[3-9]/android.jar | sort -V | tail -1)
t=$(mktemp -d)
javac -nowarn -source 8 -target 8 -bootclasspath "$jar" -d "$t/c" "$here"/src/ci/urtv/downloader/*.java
"$bt/d8" --release --min-api 26 --lib "$jar" --output "$t" "$t"/c/ci/urtv/downloader/*.class
"$bt/aapt" package -f -M "$here/AndroidManifest.xml" -I "$jar" -F "$t/a.apk"
(cd "$t" && "$bt/aapt" add a.apk classes.dex > /dev/null)
"$bt/zipalign" -f 4 "$t/a.apk" "$t/b.apk"
keytool -genkeypair -keystore "$t/k" -storepass android -keypass android -alias ci -dname CN=ci -keyalg RSA -validity 3650 2> /dev/null
"$bt/apksigner" sign --ks "$t/k" --ks-pass pass:android --out "$out" "$t/b.apk"
"$bt/apksigner" verify "$out" && ls -l "$out"
