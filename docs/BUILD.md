# Build and test NothingScroll

Open the repository root in Android Studio with JDK 21, Android SDK platform 37.0 and Build Tools 37.0.0. Install those components through the SDK Manager and configure the SDK path using Android Studio or `ANDROID_HOME`. The first Gradle sync downloads dependencies. The installed app works offline.

```sh
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:lintDebug
```

Use `gradlew.bat` on Windows. The host suite uses Robolectric with API 35 and downloads Android test libraries on first run. The connected tests require a disposable unlocked device or emulator. They exercise local preferences and onboarding. Do not use personal app data. The installable build appears in `app/build/outputs/apk/debug/app-debug.apk`.

## Signing for release

Provide `NS_KEYSTORE` (absolute path), `NS_KEY_ALIAS`, `NS_STORE_PASSWORD` and `NS_KEY_PASSWORD` as private environment variables. Use a publisher-controlled keystore and protect its backup. No keystore or credentials belong in source control.

```sh
./gradlew :app:assembleRelease :app:bundleRelease
```

Outputs are under `app/build/outputs/apk/release` and `app/build/outputs/bundle/release`. Without these variables the release variants are unsigned. The v0.1.5 preview builds use a local test certificate and cannot serve as publisher-signed uploads. Production signing, device validation and policy review remain release gates.
