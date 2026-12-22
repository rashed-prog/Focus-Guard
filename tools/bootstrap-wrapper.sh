#!/usr/bin/env sh
# Generates the REAL Gradle wrapper files that are missing from this repository:
#   gradlew, gradlew.bat, gradle/wrapper/gradle-wrapper.jar
# (gradle/wrapper/gradle-wrapper.properties already exists and pins Gradle 8.9.)
# They cannot be produced without a Gradle installation and network access, so they are not faked here.
set -eu
cd "$(dirname "$0")/.."

if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle is not installed on this machine." >&2
  echo "Install Gradle 8.9+ (https://gradle.org/install) and run this script again," >&2
  echo "or open the project in Android Studio and generate the wrapper from there." >&2
  exit 1
fi

gradle wrapper --gradle-version 8.9 --distribution-type bin
echo "Created: gradlew, gradlew.bat, gradle/wrapper/gradle-wrapper.jar"
echo "Next: ./gradlew clean assembleDebug testDebugUnitTest"
