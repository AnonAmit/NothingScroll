# Validation and profiling

## v0.1.5 Facebook Reels and Snapchat Spotlight

Both APKs passed signature, permission and alignment checks. The test-signed Android App Bundle passed bundletool validation. Android lint reported zero errors and eight warnings.

All 49 core tests passed. The new cases in `SocialPlayerTest` cover the wide Facebook carousel, clipped side cards, a single merged list, overlapping controls, duplicate Spotlight labels, nested actions and count-only controls. They exercise all four modes and check ordinary posts, chats, Stories and private screens. A regression case checks that a selected Facebook Reels tab and four numbers without another player cue cannot trigger Back.

All 15 Android host tests passed on Robolectric, with no skipped tests in either suite. The two new tests pass Android accessibility nodes through the inspector and engine. One checks both players using a vertical group of counts, the presence flags in the one-minute check and the exclusion of private labels and chat windows. The other checks that a merged carousel receives a cover within its bounds and the Home list receives the swipe request. The following post remains outside the cover.

An additional local check scaled the 578 × 1280 fixtures to 60 portrait configurations. It combined five widths (360, 578, 720, 1080 and 1440 pixels), four height-to-width ratios (1.78, 2.00, 2.17 and 2.22) and three logical widths (320, 360 and 412 dp). At each size, the detector matched the two players with labeled controls and with counts, rejected each after the control column was removed, covered only the three expected card rectangles and left Facebook Home alone in Auto exit.

The [device checklist](releases/v0.1.5.md) covers Facebook 589.0.0.103.55 and Snapchat 14.35.1.0. These tests use synthetic layouts. Neither app was available here for live testing. Actual node exposure, Back behavior, cover positioning, latency and battery use remain unverified on those versions.

## v0.1.4 Home, Reels and direct playback

The offline Gradle build completed with 42 core tests and 13 Android module host tests passing. No tests were skipped. Android lint reported zero errors and eight warnings. The build uses SDK 37 with an Android Gradle plugin tested through 36.1. Both APKs passed the manifest, signature, permission and ZIP alignment checks. The test-signed bundle passed bundletool validation.

The new core fixtures exercise the reported heading-free YouTube layout at 578 × 1280, raw card bounds extending behind a fixed bar, nested navigation labels, labeled Reels rows, a vertical viewer with Home still selected, app-owned action metadata and negative cases. The Android host suite checks the detection timer, tab window movement, Reels section labels passed through the Android adapter and a real service decision using Robolectric's accessibility service. Three successive synthetic player frames produced one recorded Back request. A different window ID produced none. This checks the app's decisions and API calls. It cannot establish that another app accepts Back, that an OEM compositor positions an overlay correctly or that a particular viewer exposes the required metadata.

No live YouTube, Instagram or Facebook app was available for this build. The Android 10 measurements below are historical. Use the [one-minute detection check and reproduction steps](releases/v0.1.4.md) before reporting device compatibility.

## v0.1.3 YouTube Home scroll and immediate tap

All 36 core tests passed. Eight cover this change. The synthetic 578 × 1280 Home fixture starts with a heading and four portrait cards. A sweep checks actual mask rectangles against the visible area of each card across 234 positions in both directions. Separate checks cover a disappearing heading, a sticky toolbar, a partly visible row, a reverse swipe and the reappearance of the heading-free layout after Back.

The tap tests include a card that moved, an Android click with a missing source and a player transition with no click event. A missing source or scroll alone cannot trigger navigation. Tests also exercise ordinary videos, unrelated grids, window changes, private screens, expired motion hints and incomplete lists.

All 10 Android host tests passed on Robolectric API 35. ShelfWindowTest checks that the same card windows move in place, use the updated swipe handler and leave the stationary tab attached when the cards depart. It verifies the requested window positions and window reuse. It does not measure the timing of a device display or the system touch dispatcher.

Use the [phone checklist](releases/v0.1.3.md) to reproduce the fast tap. No phone with YouTube was connected for this run. The fixture checks behavior against synthetic events and geometry. Device latency, energy use and compatibility with actual YouTube versions remain unmeasured.

## v0.1.2 Home and One clip

All 28 core tests and 9 Robolectric API 35 checks passed. The [phone checklist](releases/v0.1.2.md) covers real-device validation. No live target app was available for this run.

The new coverage includes a synthetic 578 × 1280 layout with an ordinary video and a Shorts header in the middle of the page, two complete upper cards and a lower pair clipped by the navigation bar. The tests also check overlapping controls, missing headings, stale scroll paths, shared links, the per-app action and mode persistence. A synthetic Android node tree verifies the scroll request and the exclusion of unrelated body text. Touch tests deliver upward and downward sequences to the lock, exercise its Back button, and distinguish a card tap from a request to scroll Home. The Compose test selects One clip and changes an individual override.

These checks do not prove real-world overlay placement, control visibility or the timing of player detection. No user screenshot or private message is included in the fixtures.

## v0.1.1 direct entry checks

See the [test checklist](releases/v0.1.1.md) for phone validation. The additional Kotlin tests cover Home shelf taps, nested action labels, inactive navigation buttons, viewers opened from a message, conflicting ordinary screens and a single Back followed by Shield. They use synthetic elements and no private messages or screenshots.

All 23 Kotlin tests and 5 Robolectric API 35 checks passed for v0.1.1. The new Android adapter test creates synthetic accessibility windows with nested controls, Android scroll actions and simulated reply inputs. It checks all three native package rules through the inspector and detection engine. It also checks package filtering, private fields, focused inputs and messaging activity exclusion. It does not measure detection rates, issue Back in another app or exercise actual links on a device.

## v0.1.0 build results

| Check | Result | Scope |
|---|---|---|
| JVM | 16 passed | Final detection and policy source with synthetic fixtures |
| Robolectric API 35 | 4 passed | UI, DataStore, Room and first-run preview capture |
| Android 10 emulator | 3 passed | Same three test methods on an earlier debug build |
| Android lint | 0 errors, 18 warnings | 17 version notices and one accessibility attribute used from API 31 onward |
| Debug and release APK | Verified | Android signatures, alignment, SDK versions, service permissions and no internet permission |
| QA App Bundle | Verified | Test certificate, JAR signature, bundletool validation and unchanged Gradle payload |
| Target apps | No verified versions | None installed on the emulator |

The final build uses AndroidX TileServiceCompat to open the app and LocalActivity for authentication and status bar integration. Overlay callbacks retain window metadata without retaining the node list. The full build and host suites passed after these changes.

## Environment

The build environment used Linux x86-64, JDK 21, Gradle 8.14.3, Kotlin 2.2.21, Android SDK platform 37.0 and Build Tools 37.0.0. Android Gradle Plugin 8.13.2 warns that it was tested through compile SDK 36.1. The warning is visible and the target remains 37. Upgrade to a validated toolchain before a production rollout.

The Android test environment is an API 29 x86 AOSP emulator running without KVM. No physical Android device or installed target app was available. This environment does not represent user-device performance.

## Automated checks

Run `./gradlew :core:test` for synthetic positive and negative screens, per-package gating, allowlists, rules, browser route validation, mask geometry, duplicate suppression, navigation cooldowns, overnight schedules, bypass boundaries, strict-mode changes, aggregate statistics and session restart/revocation. Sixteen JVM tests passed during development.

One host run alternated positive and negative 108-element synthetic screens for 5,000 calls after 1,000 warm-ups. The median classifier call was 56,936 ns and the 95th percentile was 183,403 ns. The test thread consumed 382,618,328 ns of CPU across the timed sample, including assertions and measurement overhead. This is a single JVM sample under concurrent load. It does not include IPC, node inspection, event coalescing, Back or drawing.

Android tests are in app/src/androidTest. They cover in-memory Room insert, increment and clear, policy round trip through DataStore, malformed input recovery, onboarding and four-tab navigation. Run `./gradlew :app:connectedDebugAndroidTest` on a disposable unlocked device.

## Physical device release gates

1. Use a non-personal test account and pinned target versions. Execute the matrix in COMPATIBILITY.md on API 29 and current releases. Test portrait, landscape, large text, light and dark themes, tablets, split windows, keyboards, lock and unlock, system settings, reboot and service interruptions. Validate custom rules against a controlled app with known accessible nodes.
2. Compare equal-duration runs with protection disabled and enabled. Keep brightness, thermal state, app versions, scroll scripts and network conditions matched. Separate idle screen-off, ordinary app use, active viewer and repeated switching workloads. Repeat after warm-up.
3. Record the process CPU time and PSS using Android Studio Profiler, Perfetto and `adb shell dumpsys meminfo dev.nothingscroll`. Compare snapshots and retained memory after 100 window changes and rotations. Confirm no attached overlays remain on unrelated apps.
4. Use Android battery statistics or a calibrated power monitor for matched screen-off and screen-on runs. Inspect wakeups and thermal throttling. Emulator energy estimates cannot establish phone battery impact.
5. In a diagnostic build instrument elapsed real time at event receipt, completed traversal, decision, overlay attachment or Back and verification. Collect only anonymous duration histograms. Report median and p95 separately for misses and hits. Retain no text or screen captures.
6. Review merged permissions, exported components, backups, release shrinking, signatures, restricted settings and Play policy before publishing. Verify key ownership and updates on a clean device.

No physical-device battery result, sustained service CPU or memory result, end-to-end detection latency, or third-party accuracy claim is available.

## Android 10 diagnostic snapshot

A development debug build and test APK installed on the API 29 emulator. A single Android top sample during test process startup showed 29.0% CPU for dev.nothingscroll on a two-vCPU guest, with VmRSS 110,160 kB reported by procfs. This includes the instrumentation runner and startup work. It is neither a peak bound nor an estimate of idle or continuous protection cost. A separate dumpsys meminfo request timed out. The software emulator experienced a system process restart and slow framework calls. Use physical devices for product performance decisions.

The packaged debug APK was inspected with aapt2 and apksigner. The manifest reports minimum API 29 and target 37. It contains USE_BIOMETRIC, USE_FINGERPRINT and a private AndroidX receiver permission. The two services have BIND_ACCESSIBILITY_SERVICE and BIND_QUICK_SETTINGS_TILE guards. The debug APK verified with APK Signature Scheme v2.

## Release checks

The Gradle release build ran R8 and the release lint gate. Both APKs were checked for version, permissions, binding guards, signature and ZIP alignment including 16 KiB native library alignment. The QA bundle was signed using the local Android test identity. A second JDK signing pass with that same identity placed the signature manifest first for streaming JAR readers. The payload outside META-INF was compared byte for byte against the Gradle bundle. Bundletool 1.18.1 validated the result. A self-signed, untimestamped test certificate is expected here. Keep the test signing key private and do not submit these builds to app stores.

Use `ANDROID_SERIAL=<device> ./tests/device-check.sh` for a read-only version and process snapshot. No automated check installs third-party apps or enables accessibility access.

## Integration results

All three Android test methods passed on the API 29 development debug install. The AndroidJUnitRunner reported 3 tests in 276.689 seconds. The two storage tests and the Compose onboarding and four-tab navigation test also passed under Robolectric API 35 with the final source. The emulator's Quickstep launcher displayed a non-responsive dialog during the run. The system was allowed to wait. The runner completed successfully. Robolectric printed an invalid resource ID diagnostic without failing the UI test.

The emulator used an intermediate debug build. After its installation, the Chrome package exception, inspection-session gating, window cleanup, status and sensitive-activity filtering were updated. The packaged builds were compiled from the updated source. The connected tests did not activate Accessibility, visit another app's viewer, exercise system Back or prove overlay placement. The 16 JVM tests cover the pure decision logic. Real application testing and a device run of the final optimized binary remain outstanding.

After a signed build, run `./tests/verify-build.sh` with the JDK tools on PATH and ANDROID_HOME configured. This checks both signatures, alignment, the expected SDK levels, service guards, disabled backup, the permission allowlist and the AAB archive and signature. It does not replace Play Console or bundletool validation.

## Preview images

An additional host-only Compose test renders onboarding, the permission-required dashboard, app configuration, empty analytics and default settings. The four Robolectric checks include this capture test. Phone frames are illustrative. No target apps or accessibility permissions were present during these captures.
