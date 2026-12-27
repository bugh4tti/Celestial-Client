#!/usr/bin/env bash
# Compila Celestial Client sin Gradle, con las herramientas de Android de Ubuntu.
set -euo pipefail
cd "$(dirname "$0")"

ANDROID_JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
VERSION_NAME=0.4.0
VERSION_CODE="${BUILD_NUMBER:-1}"

rm -rf build && mkdir -p build/gen build/classes build/test out

aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$ANDROID_JAR" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  -A assets -F build/base.apk

javac --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d build/classes \
  $(find src build/gen -name '*.java')

# Pruebas de la logica de Modrinth
javac --release 8 -encoding UTF-8 -cp /usr/share/java/json-android.jar -d build/test \
  src/com/celestial/client/Modrinth.java src/com/celestial/client/Installer.java \
  test/ModrinthTest.java test/InstallerTest.java
java -cp build/test:/usr/share/java/json-android.jar com.celestial.client.ModrinthTest
java -cp build/test:/usr/share/java/json-android.jar com.celestial.client.InstallerTest

dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -q base.apk classes.dex)

zipalign -f 4 build/base.apk build/aligned.apk
# Clave publica SOLO para pruebas: se guarda en el repo para poder actualizar sin desinstalar.
apksigner sign --ks prueba.keystore --ks-pass pass:celestial --key-pass pass:celestial \
  --out "out/Celestial-Client-$VERSION_NAME-b$VERSION_CODE.apk" build/aligned.apk
apksigner verify "out/Celestial-Client-$VERSION_NAME-b$VERSION_CODE.apk"
rm -f out/*.idsig
ls -l out
