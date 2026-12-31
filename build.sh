#!/bin/bash
# Builds and signs "IVY Halo.apk" without Android Studio. Needs a Java kit (JAVA_BIN) and, in tools/,
# Google's build-tools 36 (bt) and platform 36 (pf).
set -e
cd "$(dirname "$0")"
J="${JAVA_BIN:-$LOCALAPPDATA/Packages/Microsoft.4297127D64EC6_8wekyb3d8bbwe/LocalCache/Local/runtime/java-runtime-epsilon/windows-x64/java-runtime-epsilon/bin}"
BT=$(dirname "$(find tools/bt -name aapt2.exe | head -1)"); AJ=$(find tools/pf -name android.jar | head -1)
rm -rf build; mkdir -p build/classes build/test build/dex signing
"$J/javac" --release 17 -d build/test src/com/ivy/halo/Light.java test/LightTest.java
"$J/java" -cp build/test com.ivy.halo.LightTest
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/raw.apk -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 33 --target-sdk-version 36 --version-code 2 --version-name 1.1 --java build/gen build/res.zip
"$J/javac" --release 17 -Xlint:deprecation -cp "$AJ" -d build/classes src/com/ivy/halo/*.java $(find build/gen -name "*.java")
"$J/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 33 --lib "$AJ" --output build/dex $(find build/classes -name "*.class")
"$J/jar" --update --file build/raw.apk -C build/dex classes.dex
"$BT/zipalign" -f -P 16 4 build/raw.apk build/aligned.apk
# The key stays on this PC. Updates only install if they are signed with the same one.
if [ ! -f signing/ivy.p12 ]; then
  head -c 24 /dev/urandom | base64 | tr -d '\r\n' > signing/password.txt
  "$J/keytool" -genkeypair -keystore signing/ivy.p12 -storetype PKCS12 -storepass:file signing/password.txt -alias ivy -keyalg RSA -keysize 3072 -validity 12000 -dname "CN=IVY Halo"
fi
"$J/java" -jar "$BT/lib/apksigner.jar" sign --ks signing/ivy.p12 --ks-pass file:signing/password.txt --min-sdk-version 33 --out "IVY Halo.apk" build/aligned.apk
rm -f "IVY Halo.apk.idsig"
"$J/java" -jar "$BT/lib/apksigner.jar" verify --verbose --min-sdk-version 33 "IVY Halo.apk" | head -5
"$BT/zipalign" -c -P 16 4 "IVY Halo.apk" && echo aligned
"$BT/aapt2" dump badging "IVY Halo.apk" | grep -E "^(package|sdk|target|uses-perm|launch|application:)"
ls -l "IVY Halo.apk"
