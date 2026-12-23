#!/bin/bash
# Usage: ./build.sh [fast]. Builds build/MendMi.apk without Gradle: SDK tools, Android Studio's Kotlin compiler, and the Material 3 files in libs/.
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}; BT=$SDK/build-tools/37.0.0; JAR=$SDK/platforms/android-37.0/android.jar
KT="${STUDIO:-/Applications/Android Studio.app}/Contents/plugins/Kotlin/kotlinc"
X=.cache/libs
rm -rf build; mkdir -p build/gen build/classes build/test build/dex
# Unpack the libraries once; delete .cache after changing libs/.
if [ ! -d $X ]; then
  mkdir -p $X
  for f in libs/*.aar; do n=$(basename "$f" .aar); mkdir -p "$X/$n"; unzip -qo "$f" -d "$X/$n"
    [ -d "$X/$n/res" ] && [ -n "$(ls "$X/$n/res")" ] && "$BT/aapt2" compile --dir "$X/$n/res" -o "$X/$n/res.zip"; done
fi
LIBS=$(ls libs/*.jar $X/*/classes.jar | tr '\n' ':')
PKGS=$(cat $X/*/AndroidManifest.xml | grep -oE 'package="[^"]+"' | cut -d'"' -f2 | sort -u | paste -sd: -)
( javac -d build/test src/app/mendme/Buttons.java src/app/mendme/Labels.java test/*.java
  java -cp build/test app.mendme.ButtonsTest; java -cp build/test app.mendme.LabelsTest ) & TESTS=$!
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --java build/gen --extra-packages "$PKGS" --auto-add-overlay --proguard build/aapt.pro \
  --manifest AndroidManifest.xml $(ls $X/*/res.zip | sed 's/^/-R /') -R build/res.zip
JAVA_OPTS=-Xmx1500m sh "$KT/bin/kotlinc" -no-stdlib -no-reflect -jvm-target 17 -opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi \
  -Xplugin="$KT/lib/compose-compiler-plugin.jar" -cp "$JAR:$LIBS" -d build/classes src build/gen
javac -nowarn -source 17 -target 17 -classpath "$JAR:build/classes:$LIBS" -d build/classes src/app/mendme/*.java $(find build/gen -name R.java)
wait $TESTS
if [ "${1:-}" = fast ]; then  # quick look at a change: no shrinking, libraries converted once
  [ -d .cache/dex ] || { mkdir -p .cache/dex; java -Xmx1500m -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 34 --lib "$JAR" --output .cache/dex $(ls libs/*.jar $X/*/classes.jar); }
  (cd build/classes && zip -qr ../app.jar .)
  java -Xmx1g -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 34 --lib "$JAR" $(ls libs/*.jar $X/*/classes.jar | sed 's/^/--classpath /') --output build/dex build/app.jar
  n=$(ls build/dex/classes*.dex | wc -l); for f in .cache/dex/classes*.dex; do n=$((n+1)); cp "$f" "build/dex/classes$n.dex"; done
else
(cd build/classes && zip -qr ../app.jar .)
java -Xmx2g -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 34 --lib "$JAR" --output build/dex \
  --pg-conf rules.pro --pg-conf build/aapt.pro $(ls $X/*/proguard.txt | sed 's/^/--pg-conf /') build/app.jar $(ls libs/*.jar $X/*/classes.jar)
fi
(cd build/dex && zip -q ../base.apk classes*.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
# Back up .private: without this key, updates can't be installed over an existing copy.
mkdir -p .private && chmod 700 .private
[ -f .private/pass ] || (umask 077; openssl rand -hex 24 > .private/pass)
[ -f .private/signing.jks ] || keytool -genkeypair -keystore .private/signing.jks -storepass:file .private/pass -alias key -keyalg RSA -keysize 4096 -validity 10000 -dname CN=MendMi 2>/dev/null
"$BT/apksigner" sign --ks .private/signing.jks --ks-pass file:.private/pass --out build/MendMi.apk build/aligned.apk
"$BT/apksigner" verify build/MendMi.apk && ls -l build/MendMi.apk
"$BT/aapt2" dump permissions build/MendMi.apk
