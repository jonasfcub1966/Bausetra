name: Android APK Build

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest

    steps:
      - name: Repository auschecken
        uses: actions/checkout@v4

      - name: Java 17 einrichten
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Android SDK Pakete installieren
        shell: bash
        run: |
          set -euxo pipefail
          SDKMANAGER="${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager"
          if [ ! -x "$SDKMANAGER" ]; then
            SDKMANAGER="$(find "${ANDROID_HOME}/cmdline-tools" -type f -name sdkmanager | head -n 1)"
          fi
          test -x "$SDKMANAGER"

          set +o pipefail
          yes | "$SDKMANAGER" --licenses > /dev/null
          set -o pipefail

          "$SDKMANAGER" --install "platform-tools" "platforms;android-35" "build-tools;35.0.0"

      - name: Projekt aus ZIP entpacken
        shell: bash
        run: |
          set -euxo pipefail
          mkdir -p build-source
          unzip -q UniversalSign_Android_0.2.1_mit_APK_Build.zip -d build-source

          # Falls die ZIP einen einzelnen umschließenden Hauptordner enthält, Inhalt nach oben verschieben
          if [ ! -f build-source/settings.gradle.kts ] && [ "$(find build-source -mindepth 1 -maxdepth 1 -type d | wc -l)" -eq 1 ]; then
            SUBDIR=$(find build-source -mindepth 1 -maxdepth 1 -type d)
            mv "$SUBDIR"/* "$SUBDIR"/.[!.]* build-source/ 2>/dev/null || true
            rmdir "$SUBDIR"
          fi

          find build-source -maxdepth 4 -type f | sort | head -200
          test -f build-source/settings.gradle.kts
          test -f build-source/app/build.gradle.kts

      - name: Gradle einrichten
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: APK bauen
        working-directory: build-source
        env:
          GRADLE_OPTS: "-Dorg.gradle.jvmargs=-Xmx3g -XX:MaxMetaspaceSize=1g"
        run: gradle --no-daemon --stacktrace assembleDebug

      - name: APK als Download bereitstellen
        uses: actions/upload-artifact@v4
        with:
          name: UniversalSign-Android-APK
          path: build-source/app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error


