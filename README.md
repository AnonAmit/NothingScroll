![NothingScroll. Scroll Less. Live More.](docs/images/nothingscroll-android.png)

# NothingScroll · Android Shorts and Reels blocker

NothingScroll is an offline Android app for people who want to skip **YouTube Shorts**, **Instagram and Facebook Reels** and **Snapchat Spotlight** while keeping search, messages and regular videos available. Choose the apps and hours you want to protect. When NothingScroll recognizes a short video feed, it can press Back, cover the viewer or mask an eligible navigation button.

**Android 10+** · **No root** · **No internet permission** · **No ads or account**

**[Download APK ZIP][qa-zip]**  ·  [v0.1.5 preview](https://github.com/AnonAmit/NothingScroll/releases/tag/v0.1.5)  ·  [Setup](docs/SETUP.md)  ·  [Compatibility](docs/COMPATIBILITY.md)  ·  [Privacy](docs/PRIVACY.md)  ·  [Build](docs/BUILD.md)

> [!IMPORTANT]
> **Experimental preview.** No third-party app version has passed device validation yet. Interface changes can cause missed feeds or unintended exits. These downloads use a test certificate. If Google Play Protect blocks an installation, keep it enabled and stop.

## Testing v0.1.5

The [Facebook Reels and Snapchat Spotlight guide](docs/releases/v0.1.5.md) covers wide Facebook carousels, Spotlight navigation, player recognition and the optional one-minute check.

Choose **Apps → Configure → Hide** to cover recognized Shorts and Reels rows. **One clip** also lets a shared video play with touch scrolling locked. **Auto exit** acts on the player and leaves Home thumbnails visible. Try **Check detection for 1 minute** to see what the accessibility service actually recognized on your device. [Setup, device checks and limits](docs/releases/v0.1.4.md) explain each result.

Try **Hide** on Facebook Home and **Auto exit** in Snapchat Spotlight. For shared videos, see the [One clip setting](docs/images/one-clip.png) and [touch lock guide](docs/releases/v0.1.2.md).

## Inside the app

[![NothingScroll UI mockups with the Home power control, YouTube app rules, empty Analytics and Settings](docs/images/android-ui-mockups.png)](docs/SCREENS.md)

[Onboarding](docs/images/onboarding.png) · [Home](docs/images/home.png) · [Apps](docs/images/apps.png) · [Analytics](docs/images/analytics.png) · [Settings](docs/images/settings.png)

These phone mockups show the actual Jetpack Compose screens rendered on a clean test install. Accessibility is off and there is no usage history.

## Choose what happens when a feed opens

| Mode | What it does |
| --- | --- |
| **Auto exit** | Sends Back once after recognizing a viewer. A follow-up check must see an ordinary screen in the same app before the exit counts. |
| **One clip** | Keeps the detected clip visible with a touch lock and a Back button. Covers recognized tabs and eligible short video cards. |
| **Hide** | Covers recognized tab buttons and eligible short video cards when their boundaries are clear. A direct link into a detected viewer triggers Auto exit. |
| **Shield** | Covers the viewer with a reason and a Return button. Start here when testing a new rule. |

You can set a different mode for each app, allowlist a package or require stronger evidence. Use **Settings** for weekly schedules, overnight hours, temporary pauses and optional strict mode. A Quick Settings tile lets you pause and resume. Android Settings always controls access.

**Analytics** shows counts by day and app, weekly and monthly totals and consecutive days with recorded blocks. Time saved is a rough estimate of two minutes per recorded block. NothingScroll does not measure time spent watching videos.

## Which apps can it recognize?

The experimental detectors target YouTube Shorts, Instagram and Facebook Reels, Snapchat Spotlight, dedicated Reddit Clips, TikTok feeds, YouTube Music Samples and specific short video URLs in Chrome. You can also define a rule for a verified control in another app.

A message mentioning “Reels” alone cannot trigger a built-in viewer rule. The app looks for several clues together, including the active package, selected tab or heading, scrollable area and positions of viewer controls. If evidence is incomplete, it leaves the screen alone. See the [app and language matrix](docs/COMPATIBILITY.md) for exact limits.

## Download the Android preview

Choose **one APK** for testing. The ZIP links contain the same APKs for convenience. Extract the file before installation.

| v0.1.5 file | Use |
| --- | --- |
| [Optimized QA APK][qa] · [ZIP][qa-zip] | Smaller Android test build |
| [Debug APK][debug] · [ZIP][debug-zip] | Debugger and development tests |
| [Android Studio project][source] | Source, Gradle wrapper, tests and documentation |
| [QA Android App Bundle][bundle] | Developer inspection with bundletool. Android cannot install an AAB directly. |
| [SHA-256 checksums][checksums] | Check the downloaded files against this release |

1. Compare your download with the corresponding line in [SHA256SUMS.txt][checksums]. On Linux use `sha256sum NothingScroll-release-QA.apk`. On macOS use `shasum -a 256 NothingScroll-release-QA.apk`. On Windows use `Get-FileHash .\NothingScroll-release-QA.apk -Algorithm SHA256`.
2. On a test device, open the verified APK only if Android permits installation and you trust the source. Choose **Continue with protection off** to explore the interface.
3. Read the [access disclosure](docs/PRIVACY.md). To test detection, enable NothingScroll in Android Accessibility, choose your apps under **Apps** and turn on protection from **Home**. See the [setup guide](docs/SETUP.md) for controls and schedules.
4. Disable the service in Android Settings at any time to stop access. **Settings → Clear statistics** erases local counts.

## What can Accessibility see?

Android can expose private on-screen text to an accessibility service. NothingScroll examines controls in selected apps in memory, skips password fields and avoids sensitive screens it can recognize. The app stores preferences, rules you enter and daily counts by package. It has no internet permission and does not save screenshots or messages. Leave sensitive apps unselected.

[Privacy policy](docs/PRIVACY.md) · [Security review](docs/SECURITY.md) · [Troubleshooting](docs/TROUBLESHOOTING.md)

## Build and test

Use JDK 21, Android SDK Platform 37.0 and Build Tools 37.0.0. Open the project in Android Studio or run these commands from the repository root.

```sh
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:lintDebug
```

The APK appears at `app/build/outputs/apk/debug/app-debug.apk`. Use `gradlew.bat` on Windows. The first build downloads dependencies. The installed app works offline.

- [Build, signing and device tests](docs/BUILD.md)
- [Architecture and detector design](docs/ARCHITECTURE.md) · Kotlin, Jetpack Compose, Hilt, Room and DataStore
- [Test results and outstanding device checks](docs/QA.md)
- [Release notes](docs/releases/v0.1.5.md) · [Report a compatibility issue](https://github.com/AnonAmit/NothingScroll/issues/new?template=compatibility.yml)

---

Owned and maintained by [AnonAmit](https://github.com/AnonAmit). NothingScroll is independent and has no affiliation with Nothing or the apps named here. The [Doto typeface](docs/Doto-OFL.txt) is distributed under the SIL Open Font License.

[qa]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-release-QA.apk
[qa-zip]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-v0.1.5-APK.zip
[debug]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-debug.apk
[debug-zip]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-v0.1.5-debug-APK.zip
[source]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-AndroidStudio.zip
[bundle]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/NothingScroll-release-QA.aab
[checksums]: https://github.com/AnonAmit/NothingScroll/releases/download/v0.1.5/SHA256SUMS.txt
