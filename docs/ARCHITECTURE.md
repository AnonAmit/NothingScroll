# Architecture

Two Gradle projects keep Android IPC separate from deterministic rules. The source directories under core, detectors, features and design-system are wired explicitly in the module build files.

| Area | Responsibilities |
|---|---|
| :core, common | Immutable policy, schedule arithmetic, strict-change decision, reports |
| :core, detection | Screen model, geometry, viewer predicates, registry, action and event guards, session lifecycle |
| :core, detectors | Package-specific detector objects, exact browser routes and custom rule matching |
| :app, accessibility | Android binding, active-window checks, bounded node traversal, verification and cancellation |
| :app, blocking | Accessibility windows and Quick Settings tile |
| :app, database and security | Room DAO, DataStore policy and Android biometric or credential prompt |
| :app, features and design-system | Compose tabs, onboarding, controls, dialogs and theme |

## State flow

Hilt injects the Room DAO and DataStore wrapper into the service and a lifecycle-owned ViewModel. The tile shares the same store. The ViewModel exposes flows of immutable settings and counts. Compose collects them with lifecycle awareness and sends change functions to DataStore. Its edit transaction applies changes to the latest state. Strict mode checks reductions in protection before committing. Pending operations expire with the UI or a changed policy. A pause deadline is computed at confirmation time.

DataStore holds a versioned configuration value. Invalid serialized policies fail closed for inspection and return the user to setup. Room holds one row per local epoch day and package with a composite primary key. Counting uses insert-or-increment in one transaction. No row is created for a failed or unconfirmed exit. Reports compute today, last seven calendar days, current month, all-time package totals, consecutive days with recorded blocks through today, and a two-minute-per-block estimate. They cannot determine how much time the service was actually enabled.

## Accessibility path

1. The system binds the service only after the device owner enables it. Consent, master state, current schedule and bypass restrict the inspection session. Package event filters narrow normal operation. During an overlay, broader window notifications allow immediate cleanup on departure. Other packages' event text is never used.
2. A monotonic event gate ignores duplicates. Android coalesces events with a 40 ms notification timeout. Ordinary scans use a 120 ms delay. A scroll over a recognized section or a click in YouTube, Instagram or Facebook can interrupt that wait and request a scan after 16 ms. Follow-up checks at 100 ms and 340 ms from the last such event catch settling layouts. These values are scheduling delays. Actual latency depends on Android and the app. App changes, configuration changes, screen-off, interruption, unbinding and destruction cancel work and remove the overlay.
3. A worker checks keyguard and window conditions. It requires a single focused active application window, no input method and matching package and window IDs. It rejects sensitive and over-budget traversals. It skips children that have detached during recycling while preserving the Android indices of surviving nodes. It limits depth to 42, nodes to 480, children per node to 160 and labels to 160 or 120 characters. Framework nodes are released on older Android versions. No tree is written to disk.
4. Detectors work on short-lived values. A normal native feed needs a sizeable scrolling region and three distinct action controls in a side column. A selected tab with a matching viewer scores 98, direct player evidence 96, an isolated heading with a matching viewer 89 and a safe navigation mask 96. Normal and high thresholds are 85 and 95. Scores are deterministic rule weights, not calibrated probabilities. Each new detector implements Detector or specializes FeedDetector. Register it in Detection.kt, declare package visibility for installation checks and add positive and negative fixtures.
5. The service rechecks foreground ownership before acting. Auto exit sends one Back, waits 500 ms and checks the same package. The guard imposes a 1.8 second cooldown and requires stable ordinary content to rearm. The shield is non-focusable and includes a user-initiated Return. A mask requires an exact tab label, two distinct navigation peers, a plausible density-adjusted size and no overlapping clickable controls. Windows begin transparent and non-touchable. A layout check rejects mismatched coordinates before enabling touch.
6. Android 10+ schedules are evaluated in local civil time. One-shot coroutine deadlines cover bypass, period boundaries, midnight and timezone offset changes. User-present and clock broadcasts re-evaluate state. Each scan checks the live time as well. During deep sleep or process death restoration may wait for wake-up or rebinding. No continuous polling loop, exact alarm, foreground notification or periodic WorkManager job is required.

## Direct entries in v0.1.1

YouTube, Instagram and Facebook check for a viewer before covering an unselected tab. A compact vertical column of accessible controls must agree with additional evidence such as an explicit player label, heading and paging surface, an ordered YouTube dislike button, or the return control and paging or audio controls on a Reel. The detector accepts labels on nested controls and numeric counts on action labels. It reads no text from click events. A click schedules one delayed rescan to catch an incoming player whose first layout was incomplete.

Only YouTube tracks the last verified Shorts section. A scroll can supply an origin hint for 800 ms and a matching tap for 1.8 seconds. If Android has detached the tapped node, a recent scroll in that same window can still provide context. A known tap outside the cards cancels the hint. Only independent viewer evidence can trigger Back. During verification the service can recognize the previous cards again and restore them on return. It clears hints on confirmed return or reset. No title, image or click history is stored.

The return guard can defer action while Back is being verified. If a viewer is recognized again while another automatic Back is suppressed, the service uses Shield. One collapsed bottom reply field on Instagram or Facebook can be skipped without reading its subtree. Only a built-in viewer rule can act in that case. Password fields, active inputs, sensitive windows and recognized messaging activities remain excluded.

## One clip and Home cards

The One clip mode is stored by name alongside the existing choices. Custom rules still allow only Auto exit and Shield. For a recognized viewer, the overlay is a non-focusable, visible touch lock with a Back button. It consumes both touch directions and ordinary taps without dispatching synthetic gestures. A swipe attempt passes through the same cooldown and foreground checks as a mask tap. Simply viewing a clip records nothing.

Hide and One clip can cover separate YouTube cards alongside the navigation button. Only exact short heading labels survive the extra mid-page check. A heading can anchor two matching clickable portrait cells. On YouTube Home the detector can instead recognize two tightly aligned pairs with an independent Home signal and a nearby full-width video, paired menus or matching category controls. Repeated accessible card types can also identify a row. A lower row may be clipped at the navigation boundary. Each mask starts transparent and non-touchable until the layout position is verified. The service moves a matching cover with WindowManager and verifies its on-screen coordinates before drawing. Unchanged tabs stay attached.

When the heading scrolls away, ShortsShelf checks the current clickable pairs in the same list viewport against the last confirmed columns, heights and temporary accessibility node keys. A reported scroll delta can help identify a replacement node. Only fresh visible bounds can become masks. Tracking excludes overlapping controls and clips to the list, toolbar and lower navigation. Unreadable screens lose their masks immediately. A short transition allows re-identification without extending the hint indefinitely on an ordinary list.

A vertical swipe on a card requests one scroll of the enclosing Home list. The service checks the active window, reads a fresh tree, compares the card set and follows the current ancestor path. Only the matching scrollable list may receive the advertised scroll action. No click, replayed touch or global gesture permission is needed.

## Feed recognition in v0.1.4

Instagram and Facebook use section labels and compact aligned portrait cards, or multiple cards with explicit accessible Reel types. The same structure is available for labeled Spotlight, Samples and dedicated Reddit clips. Each covered swipe revalidates the active package, exact cards and enclosing scrollable ancestor before requesting one list scroll. Unlabeled single posts remain available.

Navigation can resolve a label on an icon to its enclosing click target. The same tab window moves on layout changes. A scrolling item whose ancestor clips at the bar can extend beneath it in the tree. A foreground control intersecting the target still prevents attachment. A failed overlay gets one delayed retry for a stable layout.

Viewer detection combines a column of distinct accessible controls with additional evidence such as the selected tab, vertical paging and Back, an explicit player marker, or a YouTube dislike action. Public action names can come from descriptions and semantic words in app-owned resource names. No fixed third-party resource path is required. The opt-in device check listens to these existing decisions and overlay callbacks and holds only status flags in memory.

## Facebook and Snapchat in v0.1.5

The Facebook detector can anchor a large portrait tile to an adjacent Reels heading, check the side tiles or independent section controls and clip partial neighbors to the viewport. A merged carousel requires its own measured horizontal list bounds and no overlapping clickable controls. Forwarding a covered swipe still requires a fresh matching frame and a scrollable ancestor.

The additional Facebook and Snapchat player rules check aligned edge controls and app-specific evidence. Facebook can combine a lower column of reactions, comments, shares and saves with Reels navigation or Follow and navigation peers. Snapchat can use a centered Spotlight heading and Favorite, Comment, Repost and Send actions above the bottom bar. When only counts are exposed, both apps require additional evidence. An otherwise unread noninteractive number becomes a generic count token. The on-device check keeps only presence flags. Unrecognized layouts do not trigger a new action.

## Practical limits

Back is a global action. Android offers no atomic combination of a window ownership test and navigation. Switching apps in that interval is a residual risk. A successful API return alone does not prove the feed closed. Exact mask placement, node descriptions and selection states depend on the app and device. Suppression of uncertain screens deliberately trades coverage for fewer accidental interruptions.
