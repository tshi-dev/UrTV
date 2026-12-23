#!/bin/bash
# the CI apps of the fake TVs, with the SDK's own tools: build.sh OUT.apk [SOURCE_DIR [PACKAGE]]
set -euo pipefail
here=$(cd "${2:-$(dirname "$0")}" && pwd); name=${3:+--rename-manifest-package $3}; out=$(realpath -m "$1")
bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); jar=$(ls -d "$ANDROID_HOME"/platforms/android-3[3-9]/android.jar | sort -V | tail -1)
t=$(mktemp -d)
mapfile -t src < <(find "$here/src" -name "*.java")
javac -nowarn -source 8 -target 8 -bootclasspath "$jar" -d "$t/c" "${src[@]}"
mapfile -t cls < <(find "$t/c" -name "*.class")
"$bt/d8" --release --min-api 26 --lib "$jar" --output "$t" "${cls[@]}"
"$bt/aapt" package -f $name -M "$here/AndroidManifest.xml" -I "$jar" -F "$t/a.apk"
(cd "$t" && "$bt/aapt" add a.apk classes.dex > /dev/null)
"$bt/zipalign" -f 4 "$t/a.apk" "$t/b.apk"
keytool -genkeypair -keystore "$t/k" -storepass android -keypass android -alias ci -dname CN=ci -keyalg RSA -validity 3650 2> /dev/null
"$bt/apksigner" sign --ks "$t/k" --ks-pass pass:android --out "$out" "$t/b.apk"
"$bt/apksigner" verify "$out" && ls -l "$out"
