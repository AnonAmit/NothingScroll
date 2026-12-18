# Application compatibility

No row is certified. The stock Android 10 AOSP test image included none of the eight target packages. JVM tests use synthetic element descriptions and bounds, never a captured user screen. These rules are deliberately narrow. The examples below describe what the code requires and do not assert how a vendor implements its UI.

| App and package | Examples of viewer evidence | Navigation mask | Verified versions |
|---|---|---|---|
| YouTube · com.google.android.youtube | Selected tab, Shorts player controls, or a Home shelf tap followed by viewer evidence | Conditional | None |
| Instagram · com.instagram.android | Reels tab, heading or shared player with side controls and additional viewer cues | Conditional | None |
| Facebook · com.facebook.katana | Wide Reels carousel or a lower column of reactions, comments, shares and saves with additional player evidence | Conditional | None |
| Snapchat · com.snapchat.android | Spotlight heading or selected tab with an aligned group of player actions | Conditional | None |
| Reddit · com.reddit.frontpage | Selected dedicated short video or clips tab. Generic Watch, post playback and ordinary videos are excluded | Dedicated tab only | None |
| TikTok · com.zhiliaoapp.musically | Selected feed header with another recognized feed header under the same parent | No | None |
| Chrome · com.android.chrome | Unfocused native address field outside WebView with a supported host and path | No | None |
| YouTube Music · com.google.android.apps.youtube.music | Samples tab or heading | Conditional | None |
| Other, explicitly configured packages | Exact view ID, labels and required state. Viewer optional when selection is required | No | None |

Chrome checks HTTPS or a displayed host with an omitted scheme. Recognized paths are YouTube `/shorts/<id>` and Instagram or Facebook `/reel/<id>` or `/reels/<id>`. Hosts are exact entries in Chrome.kt. A hidden URL, alternate port, embedded web input, unrecognized host, ordinary watch URL or missing action rail fails open.

Native viewer detection generally requires three separate vertically arranged controls for reactions, comments and sharing. YouTube can also combine Like, Dislike and Comments with a pager and a heading or a recent shelf tap. [Direct entry tests and limits](releases/v0.1.1.md) cover the three updated detectors. Only a small set of labels in English, French, German, Spanish, Portuguese and Hindi is recognized. Some apps expose icons without labels, nested tab wrappers, an incomplete tree, or different controls. The conservative result is a missed block. No third-party resource name is assumed. Custom rule IDs must be verified by the person creating them.

## One clip and YouTube Home

[One clip](releases/v0.1.2.md) uses the existing built-in viewer rules. The user can watch a detected clip while touch scrolling and player taps are locked. It cannot control app-driven autoplay. A Shorts title and a matching portrait pair can anchor a YouTube Home section. The second pair can be partly visible above navigation. [Version 0.1.3](releases/v0.1.3.md) can continue tracking previously verified pairs within the same window when the heading scrolls out of view. This depends on accessible controls, with no screen capture or OCR.

## Device checks for v0.1.5

A device owner reported that v0.1.4 worked for YouTube and Instagram. The same device showed readable windows without feed recognition on Facebook 589.0.0.103.55 and Snapchat 14.35.1.0. The [v0.1.5 checklist](releases/v0.1.5.md) covers those two layouts. These reports do not establish compatibility for other devices, versions or modes.

## Device checks for v0.1.4

The [device checklist](releases/v0.1.4.md) addresses reports on YouTube 21.49.127 and Instagram 458.0.0.58.163. A heading-free YouTube Home grid now has its own detection path. Labeled Reels rows on Instagram and Facebook are eligible for covers. A single standalone Reel, private message, unsupported layout or missing card bounds may remain visible. These are experimental rules. A screenshot does not expose the Android accessibility tree, and the reported versions remain unverified.

## Promote a version only after testing

Record package, version name and code, Android API, device, locale, orientation and mode. Check navigation from Home, a shared link and an already open viewer. Repeat with an ordinary post or video, private messaging, profile, search, comment input, keyboard, app switching, split screen, PiP and screen lock. Compare exact tap areas before and after masking. Confirm Back never repeats and no unrelated controls are covered. Record misses, false positives and how navigation was verified. Keep only redacted observations and synthetic regression fixtures.
