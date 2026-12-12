# Application compatibility

No row is certified. The stock Android 10 AOSP test image included none of the eight target packages. JVM tests use synthetic element descriptions and bounds, never a captured user screen. These rules are deliberately narrow. The examples below describe what the code requires and do not assert how a vendor implements its UI.

| App and package | Evidence in addition to a large scrollable viewer and action rail | Navigation mask | Verified versions |
|---|---|---|---|
| YouTube · com.google.android.youtube | Shorts tab selected or isolated Shorts heading | Conditional | None |
| Instagram · com.instagram.android | Reels or Réels tab or heading | Conditional | None |
| Facebook · com.facebook.katana | Reels or Réels tab or heading | Conditional | None |
| Snapchat · com.snapchat.android | Spotlight tab or heading | Conditional | None |
| Reddit · com.reddit.frontpage | Selected dedicated short video or clips tab. Generic Watch, post playback and ordinary videos are excluded | Dedicated tab only | None |
| TikTok · com.zhiliaoapp.musically | Selected feed header with another recognized feed header under the same parent | No | None |
| Chrome · com.android.chrome | Unfocused native address field outside WebView with a supported host and path | No | None |
| YouTube Music · com.google.android.apps.youtube.music | Samples tab or heading | Conditional | None |
| Other, explicitly configured packages | Exact view ID, labels and required state. Viewer optional when selection is required | No | None |

Chrome checks HTTPS or a displayed host with an omitted scheme. Recognized paths are YouTube `/shorts/<id>` and Instagram or Facebook `/reel/<id>` or `/reels/<id>`. Hosts are exact entries in Chrome.kt. A hidden URL, alternate port, embedded web input, unrecognized host, ordinary watch URL or missing action rail fails open.

The native viewer requires three separate vertically arranged action controls for reactions, comments and sharing. Only a small set of labels in English, French, German, Spanish and Portuguese is recognized. Some apps expose icons without labels, nested tab wrappers, an incomplete tree, or different controls. The conservative result is a missed block. No third-party resource name is assumed. Custom rule IDs must be verified by the person creating them.

## Promote a version only after testing

Record package, version name and code, Android API, device, locale, orientation and mode. Check navigation from Home, a shared link and an already open viewer. Repeat with an ordinary post or video, private messaging, profile, search, comment input, keyboard, app switching, split screen, PiP and screen lock. Compare exact tap areas before and after masking. Confirm Back never repeats and no unrelated controls are covered. Record misses, false positives and how navigation was verified. Keep only redacted observations and synthetic regression fixtures.
