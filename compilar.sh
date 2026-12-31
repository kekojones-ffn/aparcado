#!/usr/bin/env bash
# Compila y firma aparcado.apk. Necesita JDK 17 y Android SDK 35 en .herramientas/ (o JAVA_HOME y ANDROID_HOME).
# Para publicar una actualización: subir VERSION (1.N con novedades, 1.N.C si solo corrige). La clave de firma/ debe ser siempre la misma.
set -euo pipefail
VERSION=1.12.2
IFS=. read -r _ N C <<< "$VERSION"; CODIGO=$((N * 1000 + ${C:-0})) # solo lo usa Android; hasta la 1.12.10 era N * 100 + C
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$PWD/.herramientas/jdk}"; SDK="${ANDROID_HOME:-$PWD/.herramientas/sdk}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$SDK/build-tools/35.0.0"; JAR="$SDK/platforms/android-35/android.jar"
if [ ! -f firma/clave.jks ]; then
  mkdir -p firma; chmod 700 firma
  (umask 077; openssl rand -hex 24 > firma/clave.txt
   keytool -genkeypair -keystore firma/clave.jks -alias aparcado -keyalg RSA -keysize 3072 -validity 20000 \
     -dname CN=Aparcado -storepass:file firma/clave.txt)
fi
rm -rf build; mkdir -p build/gen build/clases
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link build/res.zip -A novedades -I "$JAR" --manifest AndroidManifest.xml --java build/gen \
  --min-sdk-version 33 --target-sdk-version 35 --version-code $CODIGO --version-name $VERSION -o build/base.apk
javac --release 17 -Xlint:all -cp "$JAR" -d build/clases $(find src build/gen -name '*.java')
"$BT/d8" --release --min-api 33 --lib "$JAR" --output build $(find build/clases -name '*.class')
(cd build && python3 -I -c 'import zipfile; zipfile.ZipFile("base.apk","a",zipfile.ZIP_DEFLATED).write("classes.dex")')
"$BT/zipalign" -f 4 build/base.apk build/alineado.apk
"$BT/apksigner" sign --ks firma/clave.jks --ks-pass file:firma/clave.txt --out aparcado.apk build/alineado.apk
"$BT/apksigner" verify --verbose aparcado.apk | head -5
rm -rf build aparcado.apk.idsig
ls -l aparcado.apk
