# NothingScroll privacy policy

NothingScroll works locally without an account, internet permission, ads, tracking or a backend. NothingScroll does not upload or sell data.

## Accessibility access

Only enable the Android accessibility service if you are comfortable with the access described here. Android permits the service to observe interface events, read displayed control information including potentially private text, press Back and draw accessibility overlays. NothingScroll uses these capabilities to recognize short video interfaces in selected apps and to perform the configured action.

The service checks foreground package and window information. When a mask or shield is visible, window changes from other apps can trigger cleanup. The service checks ownership before walking a tree. It discards password fields, sensitive nodes flagged by Android and unsafe windows. It processes limited labels, IDs, positions and other properties temporarily in memory. On YouTube Home the service compares visible card positions, temporary accessibility node keys and reported scroll movement in memory. It can use a recent scroll for 800 ms or a card tap for 1.8 seconds to help identify a newly opened player. It can briefly keep the card positions and keys to check the return to Home. It never saves click history. To find a Shorts shelf, the service can compare compact YouTube headings in the middle of the page with a small set of exact names. Swiping a covered card requests a single scroll of the matching Home list. In One clip mode, a visible touch lock blocks taps and swipes over the viewer. Touch coordinates are used in memory for the current gesture. The service does not save them or attempt to identify who sent a clip. A collapsed reply field on a shared Reel is skipped without reading its contents. The browser detector can examine a displayed address. Some apps may expose sensitive information without marking it. A user should leave those apps unselected.

NothingScroll does not capture screenshots, record video or audio, save messages, passwords, page addresses, accessibility trees or screen text, or transmit them to a developer. Device authentication is handled by Android. The app does not receive biometric templates or unlock codes.

## Optional one-minute device check

When you start a check for a protected app, NothingScroll keeps its package, a deadline and a set of yes/no results in memory. These include whether an event arrived, the app exposed a readable window, a tab, cards or player matched and a cover or navigation action succeeded. For Facebook and Snapchat, a flag can also indicate that a known public heading or a vertical group of action controls was present. The check saves no actual labels, counts, captions, account details, node trees or tap locations. It does not request additional access. Recording stops after one minute. Clear results in Apps or start another check to replace them. The service clears results on disconnection and process exit.

## Local storage and control

The app stores protection settings, app selections, user-entered rule patterns, schedules and bypass deadlines in private app storage. Use only public control labels in custom rules. It stores counts by calendar day and package. These aggregates can reveal which apps were involved on a given day. Time saved is an estimate derived from counts. There is no usage history service.

Records are retained until cleared. Clear counts from Settings, delete individual rules under Apps or delete all app data in Android Settings. Backups and device transfer of app data are disabled in the manifest and extraction rules. You can revoke access or uninstall at any time. This policy covers the app, not Android system diagnostics or services provided by the device manufacturer.
