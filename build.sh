#!/bin/zsh
# Builds CarHome.apk without Gradle. Needs the Android SDK and any JDK 11+.
# This one is signed with the test key, for trying out.
set -e
cd "${0:A:h}"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; BT="$SDK/build-tools/36.0.0"; JAR="$SDK/platforms/android-36/android.jar"
if [ -z "$JAVA_HOME" ]; then
  for j in /opt/homebrew/opt/openjdk*/bin/javac(N) "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javac"(N) $HOME/Library/Java/JavaVirtualMachines/*/Contents/Home/bin/javac(N); do export JAVA_HOME="${j:h:h}"; break; done
fi
export PATH="$JAVA_HOME/bin:$PATH"
rm -rf build; mkdir -p build/classes build/gen
sed 's/<manifest /<manifest package="app.carhome.launcher" /' AndroidManifest.xml > build/AndroidManifest.xml
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest build/AndroidManifest.xml --rename-manifest-package "$(sed -n 's/.*applicationId = "\(.*\)"/\1/p' build.gradle.kts)" --min-sdk-version 26 --target-sdk-version 36 --version-code "$(sed -n 's/.*versionCode = //p' build.gradle.kts)" --version-name "$(sed -n 's/.*versionName = "\(.*\)"/\1/p' build.gradle.kts)" --java build/gen -o build/base.apk build/res.zip
javac -nowarn --release 11 -cp "$JAR" -d build/classes build/gen/app/carhome/launcher/R.java src/app/carhome/launcher/*.java
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build build/classes/app/carhome/launcher/*.class
(cd build && zip -q base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --out CarHome-test.apk build/aligned.apk
ls -l CarHome-test.apk
