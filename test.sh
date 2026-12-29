#!/bin/zsh
# Checks the home screen's rules on this computer. Uses the JUnit files Gradle already downloaded.
set -e; cd "${0:A:h}"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"; export PATH="$JAVA_HOME/bin:$PATH"
CP="$(find ~/.gradle/caches -name 'junit-4.13.2.jar' | head -1):$(find ~/.gradle/caches -name 'hamcrest-core-1.3.jar' | head -1)"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
javac -nowarn -d "$T" -cp "$CP" src/app/carhome/launcher/{Logic,Elm,Faults,Cutout}.java test/unit/app/carhome/launcher/*.java && java -cp "$T:$CP" org.junit.runner.JUnitCore app.carhome.launcher.LogicTest app.carhome.launcher.ElmTest | grep -vE '^\s+at (org.junit|java|jdk)'
