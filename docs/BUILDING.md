# Build from source

## Requirements

- JDK 17.
- Android SDK Platform 36, Build Tools 36.0.0, and Platform Tools.
- Windows or another environment supported by the Gradle Wrapper.

## Local checks

~~~powershell
.\gradlew.bat :app:testManualDebugUnitTest
.\gradlew.bat :app:lintManualRelease
.\gradlew.bat :app:assembleManualRelease
~~~

A release build from source produces an unsigned APK; it is not the official signed artifact. Never store release keys or passwords in this repository. The official APK is available through the GitHub Release.

Pro Presets provides manual recommendations and does not control camera settings automatically.
