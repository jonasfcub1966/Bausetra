name: UniversalSign APK erstellen

on:
  workflow_dispatch:
  push:
    paths:
      - 'UniversalSign_Android_0.2.1_mit_APK_Build.zip'
      - '.github/workflows/android-build.yml'

permissions:
  contents: read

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

      # GitHub-hosted Ubuntu runners already include the Android SDK.
      # Do not install the obsolete SDK package named "tools".
      - name: Android SDK Pakete installieren
        shell: bash
        run: |
          set -euxo pipefail
          SDKMANAGER="${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager"
          if [ ! -x "$SDKMANAGER" ]; then
            SDKMANAGER="$(find "${ANDROID_HOME}/cmdline-tools" -type f -name sdkmanager | head -n 1)"
          fi
          test -x "$SDKMANAGER"
          yes | "$SDKMANAGER" --licenses || true
          "$SDKMANAGER" --install "platform-tools" "platforms;android-35" "build-tools;35.0.0"

      - name: Projekt aus ZIP entpacken
        shell: bash
        run: |
          set -euxo pipefail
          mkdir -p build-source
          unzip -q UniversalSign_Android_0.2.1_mit_APK_Build.zip -d build-source
          find build-source -maxdepth 4 -type f | sort | head -200
          test -f build-source/settings.gradle.kts
          test -f build-source/app/build.gradle.kts

      - name: Gradle einrichten
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: APK bauen
        working-directory: build-source
        run: gradle --no-daemon assembleDebug

      - name: APK als Download bereitstellen
        uses: actions/upload-artifact@v4
        with:
          name: UniversalSign-Android-APK
          path: build-source/app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error
