# FLOAT architecture and implementation plan

## Repository audit (Phase 0)

- The repository started as a single README and has no existing Android code, Gradle wrapper, tests, or CI.
- The implementation is maintained on the Arena-assigned branch `arena/98063415-float-universal-floating-multi`; PR #1 targets `develop` and must remain unmerged until reviewed.
- This sandbox has no Java, Gradle, or Android SDK installed. GitHub Actions is therefore configured as the authoritative Android build environment; a local Android build cannot currently be verified here.
- Runtime application ID: `com.float.multitasking`; Kotlin source namespace: `com.floating.multitasking` because `float` is a reserved Java/Kotlin identifier and cannot be a source package. Kotlin, Compose, MVVM/repository direction, min SDK 26, target SDK 35, compile SDK 36.

## Architecture

- **UI:** Jetpack Compose screens and a small shared Material 3 design system. Screen state will be exposed from ViewModels as lifecycle-aware state.
- **Domain:** platform-independent filtering, sorting, compatibility classification, favorites, and permission-state rules suitable for unit testing.
- **Data:** repositories wrapping Android package metadata, local preferences/DataStore, launch history, and device capability/permission state. Installed-app data remains local.
- **Platform adapters:** narrowly scoped Android components for package launching, overlay window/service lifecycle, optional accessibility events, and PiP metadata inspection. No hidden APIs or remote services.
- **Overlay safety:** the service only starts after explicit user action and overlay permission. Android 13 foreground-service notification and lifecycle rules are respected. Android/OEM battery policy can still stop it.

## Platform constraints

- A third-party app cannot convert an arbitrary other app's Activity into a native PiP window or force the target to enter PiP. FLOAT can inspect discoverable metadata and launch the target normally; PiP remains controlled by the target app and Android.
- A regular third-party app cannot create a genuine, independently interactive window for another app on stock Android. Freeform behavior is not assumed, and no fake window/screenshot will be presented as one.
- `QUERY_ALL_PACKAGES` is declared because discovering a general-purpose launchable app drawer is the product's core function. Distribution review may impose policy requirements; approval by Google Play is not implied.
- Overlay and notification behavior may vary by Android version and OEM. The app must show actual permission/service state and explain limitations rather than claiming continuous availability.

## Phased implementation

1. **Foundation:** Gradle/Compose identity, theme, truthful starter dashboard, CI and release workflows, project docs, plus a pure PiP compatibility classifier with unit coverage.
2. **App drawer (implemented and CI-verified):** package repository, icons/names, search/sorting, DataStore favorites and FLOAT-launched recents, actual launch intents, and rule/repository tests. At commit `c1d2cee`, Android CI and Development APK workflows passed unit tests, lint, debug build, APK signature verification, and artifact upload; device installation has not been tested.
3. **Overlay (implemented, verification pending):** explicit permission gate, notification-backed foreground service, draggable/snapping bubble, persisted geometry and appearance, configuration-change handling, and compact actionable favorites/recents/search/app-launch panel. Unit coverage includes geometry, preferences, service/permission state, and panel projection/launch rules. GitHub Actions and physical-device verification are still required.
4. **Compatibility and permissions (later):** connect the tested classifier to public per-app PiP metadata if viable; no accessibility service is included or needed for overlays and launching.
5. **Quality and release:** complete CI verification, device validation, privacy review, and signed APK publishing only when explicitly requested.

Phase 2 has passed GitHub Actions previously; the Phase 3 Android build has not yet run in this branch. No physical-device result is claimed.
