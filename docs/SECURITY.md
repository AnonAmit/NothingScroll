# Security and release review

## Controls in the source

- The manifest requests no internet, storage, contacts, camera, microphone, location, notification, broad package visibility or draw-over permission. AndroidX adds legacy fingerprint compatibility and a private receiver permission.
- The exported service and tile require Android system binding permissions. The launcher accepts no configuration intents or external URLs. The service is declared as a non-accessibility-tool service. No device administrator, root, instrumentation of other apps, VPN or certificate access is used.
- Package checks run before reading child nodes. Missing evidence, keyguard, editable or sensitive interfaces, an incomplete traversal and overlapping masks cancel the intervention. The app never asks for a user's lock code itself.
- Rule matching uses exact application-scoped IDs and bounded literals rather than executing a supplied regular expression. Built-in Android system packages are excluded apart from Chrome. The app excludes its own package. Custom package rules cannot request masks, gestures or arbitrary global actions.
- Preferences and daily aggregates use Android private app storage. They rely on Android sandboxing and device encryption. No separate database encryption key is provisioned. Publisher signing keys remain external to this repository.

## Residual risks and release gates

Accessibility has broad privileges even when app logic limits access. A malicious app can expose misleading labels. A custom rule can interrupt valid content. Sensitive flags depend on third parties. The system can dispatch events late or omit them. Independently review the classification of sensitive screens, supported locales, role and window races, and overlay placement on physical devices. Test notification shade, lock screen, ability to leave a shield, revoke access and uninstall. Do not select banking, password manager, launcher or system management packages for custom rules.

An action cooldown is friction for voluntary use. Device settings, time changes, clearing data and uninstalling are always outside this app's control. Never make service revocation conditional on authentication.

Before distribution, review current Google Play AccessibilityService rules, the automated action restrictions and any required declaration, demonstration video, prominent disclosure, consent, privacy contact and Data safety answers. The app is not marketed as an accessibility tool. Confirm signing ownership, release-key backup, SDK and dependency support, license notices and lint findings. Neither store eligibility nor independent security audit is established by a successful build.
