#!/bin/zsh
# Draws the home screen at many screen sizes on this computer, without a device: ./preview.sh [folder]
# Needs the Roboto fonts (Android's own) in ~/Library/Fonts, or set FONTS to their folder.
set -e; cd "${0:A:h}"
OUT="${${1:-build/previews}:A}"; JAR="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-36/android.jar"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"; export PATH="$JAVA_HOME/bin:$PATH"
[ -f build/gen/app/carhome/launcher/R.java ] || ./build.sh >/dev/null
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
python3 test/preview/shims.py "$T/src"; python3 test/preview/stand-ins.py "$T/src"
A=src/app/carhome/launcher
javac -nowarn -XDignore.symbol.file -d "$T/out" -cp "$JAR" $(find "$T/src" -name '*.java') $A/{HomeActivity,Intro,Gauge,CarArt,Logic,Cutout,Palette,Store,Elm,Faults}.java build/gen/app/carhome/launcher/R.java test/preview/Preview.java 2>&1 | grep -vE '^Note|warning|sun.misc|\^|^$' || true
fail=0; pids=()
for i in 0 1 2 3; do java -Djava.awt.headless=true -Dfonts="${FONTS:-$HOME/Library/Fonts}" -cp "$T/out:$JAR" app.carhome.launcher.Preview "$OUT" $i 4 & pids+=($!); done
for p in $pids; do wait $p || fail=1; done
[ $fail = 0 ] && echo "Every word fits" || echo "Something is wrong: see above"; exit $fail
