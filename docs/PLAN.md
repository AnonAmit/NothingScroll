# Implementation plan

1. Build a Kotlin/JVM policy library with typed, bounded input. Keep the Android adapter, Room, DataStore, Hilt and Compose in one installable module. Start with YouTube and Instagram, a consent gate, per-package selection, Back with verification and a local counter. Compile and exercise this slice first.
2. Add independent feed signatures, a guarded navigation mask, a dismissible shield and a tile. Check window ownership and visibility before each intervention. Fail open on uncertain evidence, interruption or missing bounds.
3. Add offline rules, daily schedules, strict controls and bypass deadlines. Use Android device authentication. Derive analytics from daily counts and distinguish estimates. Re-evaluate deadlines with one-shot timers and clock broadcasts. WorkManager cannot guarantee an exact minute.
4. Run JVM checks, compile instrumented checks and run them if a device is available. Inspect merged permissions, package artifacts and signing. Require device validation for third-party compatibility and performance. Document open release gates.

## Platform constraints

The minimum API is 29. Target the latest stable major SDK in the package index, 37. Apps cannot remove third-party views. Accessibility overlays require a connected user-enabled service. Android controls Back routing, tree exposure, process restarts and tile listening. Sideloaded apps may encounter restricted settings. No global overlay permission, broad package query, foreground service, exact alarm, network, or notification permission is required. Only a publisher-controlled key should be used for distribution.
