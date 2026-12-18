# Install and configure NothingScroll

Use a dedicated test device with Android 10 or newer. The v0.1.5 APKs use a test certificate. [Read the privacy policy](PRIVACY.md) before enabling Accessibility. You can explore the screens without granting access.

> If Play Protect blocks installation, keep it enabled and stop. Android can also restrict Accessibility for sideloaded apps. See [Google’s warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance#app-blocked).

## Setup

1. Download the QA APK and `SHA256SUMS.txt` from the [same release](https://github.com/AnonAmit/NothingScroll/releases/tag/v0.1.5). If you chose a ZIP, extract the APK first. Compare its SHA-256 with the APK entry in that file. Open the verified APK in the Android package installer only if you trust its source.
2. Read the access disclosure. Choose **Agree and open Accessibility**. In Android Settings open **Accessibility → Installed apps** or **Downloaded apps → NothingScroll** and turn on the service. Android may restrict accessibility for sideloaded apps. Follow your device's security policy. No root, global draw-over permission or battery exemption is needed.
3. Return to **Apps**. YouTube and Instagram are initially selected if present at consent. Enable the packages you want and open **Configure** to override a mode, allowlist an app, or require stronger evidence. Settings can be saved for an uninstalled package. An allowlist entry takes precedence until re-enabled.
4. On **Home**, the switch enables or disables the master policy. Tap the power circle to pause for your chosen duration or resume. Without access it opens Android Settings. If you chose to continue with protection off, select apps, enable the switch and grant access when ready.
5. Under **Settings**, choose a default mode, bypass duration, hours and optional strict confirmation. Pull down Quick Settings, edit tiles and add **NothingScroll**. An active tile pauses protection. An inactive tile resumes or enables it. Strict, off-schedule and setup cases may open the app.
6. To stop all access, turn off the service in Android Settings. To erase history, use **Settings → Clear statistics**. Clearing app data or uninstalling also erases rules and preferences.

## Actions

See the [One clip setup guide](releases/v0.1.2.md), [one-minute device check](releases/v0.1.4.md) and [Facebook and Snapchat steps](releases/v0.1.5.md). The original v0.1.0 downloads do not have this option.

- **Auto exit** issues at most one automatic Back per recognized episode. A second inspection checks for a return to an ordinary screen in the same app. Unconfirmed exits do not count.
- **One clip** leaves a recognized viewer visible and blocks touch input with a labelled overlay. Use the overlay Back button to return. This mode applies to all recognized viewers in a selected app, including shared links. Player taps are locked too.
- **Hide** covers a navigation cell, short video cards or a recognized Facebook Reels carousel only when their geometry is unambiguous. Following a link directly to a detected feed invokes Auto exit. Only taps on a mask count, with duplicate suppression.
- **Shield** covers the app window with the reason and a Return button. It counts a newly shown shield. A pause button is available outside strict mode. System navigation and Android settings remain available.
- **Strict mode** delays disabling, pausing and changes to protected settings. Optional authentication uses the system prompt and screen lock. It does not control the OS or prevent uninstallation.

## Rules and schedules

Use **Apps → Create custom rule** with a verified `package:id/name` and at least one public text or description pattern. Match all supplied fields on one element. A leading or trailing asterisk means suffix or prefix, and both mean contains. The default is literal case-insensitive equality. Selection, viewer evidence or both are required. Do not enter private labels. Custom rules can interrupt normal content if too broad. Start with Shield. Delete a rule under its package's **Configure** panel.

Weekly schedules use local time with an inclusive start and exclusive end. The selected day is the start day of overnight hours. Multiple periods form a union. Removing the last period restores always-on behavior. A pause is a wall-clock deadline. Resume is subject to the master switch, schedule and Android binding.
