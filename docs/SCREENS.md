# NothingScroll UI mockups

These phone frames contain the first-run screens from [PreviewTest](../app/src/test/kotlin/dev/nothingscroll/PreviewTest.kt). Robolectric rendered the app in dark mode at 412 × 916 dp on Android API 35. The test starts with no protected packages or saved history and continues without granting Accessibility. The device frames and gesture bars are illustrative.

| [Onboarding](images/onboarding.png) | [Home](images/home.png) |
| --- | --- |
| ![Disclosure showing what the accessibility service can read and a choice to continue without access](images/onboarding.png) | ![Power control requesting permission with zero blocks and app switches off](images/home.png) |
| Read about access before deciding whether to enable it. | Check service status, choose a pause or review the daily count. |

| [Apps](images/apps.png) | [Analytics](images/analytics.png) | [Settings](images/settings.png) |
| --- | --- | --- |
| ![YouTube configuration with action choices, allowlist and high confidence switch](images/apps.png) | ![Empty seven-day history with zero estimated minutes saved](images/analytics.png) | ![Default action, temporary bypass and schedule controls](images/settings.png) |
| Set a mode for each app. | Review measured counts and estimated time separately. | Choose a pause length or schedule. |

[One clip on the Apps screen](images/one-clip.png) shows the per-app setting for playing a shared clip with touch input locked. See the [One clip guide](releases/v0.1.2.md) for details.

## Reproduce the screens

Run the following from the root after [setting up the Android build](BUILD.md).

```sh
./gradlew :app:testDebugUnitTest --tests dev.nothingscroll.PreviewTest --rerun-tasks
```

The raw PNG files appear in `app/build/previews`. This host test draws the app's own views. The installed app has no screen recording feature.
