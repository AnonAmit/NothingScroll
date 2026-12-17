# Limits and troubleshooting

| Symptom | What to check |
|---|---|
| Permission required | Verify the service in Android Accessibility, return to NothingScroll and wait for Android to bind. Some work profiles, parental controls or restricted installations do not allow this permission. Respect those controls. |
| Protection paused | Check the master switch, selected installed apps, custom rules, allowlist, pause expiry, local clock, selected days and schedule. A device restart may require unlocking before Android restores access. |
| Shared clip closes immediately | In v0.1.2 choose **One clip** for the app that opens the video. Check individual mode overrides and custom rules. In Hide and Auto exit modes a detected shared clip still closes. |
| No One clip badge | Verify the app, mode, master switch, Accessibility connection and schedule. A video inside another app or private window may be skipped. See the [phone checklist](releases/v0.1.2.md). |
| Cannot scroll Home over a cover | Begin a swipe on an uncovered part of Home if the app does not expose a Home list scroll action. |
| Home Shorts or a shared Reel opens | Check the installed version, enable the individual app and confirm the actual viewer opened in YouTube, Instagram or Facebook. A Home grid and chat previews remain visible. See the [direct entry checklist](releases/v0.1.1.md). |
| No block | The target may hide its active tab, labels, URL, selection, action rail, window or viewer bounds. A keyboard, sensitive input, overlay, multiple windows or incomplete tree can also prevent detection. High confidence suppresses heading-only evidence. Test an ordinary screen before changing a rule. |
| Unintended exit | Disable that package, allowlist it, remove its rule or raise its threshold. Record the package version, language, navigation steps and mode without sharing private content. Never use sensitive fields in a rule. |
| Mask missing or black patch | Hiding is a black rectangle, not a modification to another app. Unsafe, clipped, ambiguous, large, nested or overlapping controls are skipped. On a layout change the mask may briefly lag the UI. Leave the app, rotate back, disable protection or revoke Accessibility access. |
| Shield / Back did not close a viewer | Return uses system Back. A feed may consume Back, open a dialog or leave the package. The service avoids a second automatic Back. A viewer that remains recognized can be covered with a shield. Home, Recents, notification shade and Android Settings remain available. |
| Missing or low counts | Counts intentionally omit failed and unconfirmed exits, duplicate events, unused masks and time outside protection. A blank or inaccessible return screen can prevent confirmation. The streak counts consecutive days with recorded blocks, not days of uptime. |
| Tile missing | Edit the Quick Settings panel and drag in NothingScroll. Certain Android skins restrict tiles. The tile opens the app for setup or strict-mode changes. |
| Service stops | Confirm Android still shows it as enabled. Some vendors stop non-system services under battery restrictions. If confirmed on that device, review the vendor’s per-app battery settings. No exemption is requested automatically. |
| Strict confirmation unavailable | Configure biometrics or a device lock through Android. If the device lock was removed, revoke accessibility access in Android Settings. Clearing app data also resets settings and counts. |
| Install fails | If Android or Play Protect blocks the install, keep protections enabled and stop. Confirm Android 10 or newer and compare the installed signing certificate. An update must use the same signing identity. Uninstalling first removes data. The AAB is a distribution format and cannot be installed directly. |

The service does not inspect PiP, split-screen, most floating windows or keyboards. It cannot guarantee immediate dismissal during every transition. It has no network rule updater. App UI changes may require an app update or a carefully scoped custom rule. Dynamic time changes can lengthen or shorten a pause, and Android sleep can delay a deadline until wake.
