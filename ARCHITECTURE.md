# FLOAT architecture and implementation plan

## Repository audit (Phase 0)

- The repository started as a single README and has no existing Android code, Gradle wrapper, tests, or CI.
- The checked-out base is `4dd3fd5` (`main`'s initial commit). At audit time the only local/remote branch was `main`; no `develop` branch exists.
- Arena assigns this work to `arena/98063415-float-universal-floating-multi`. The session branch is fixed, so work stays on that branch rather than switching to or creating `develop`.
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
3. **Overlay:** explicit permission flow, notification-backed foreground service, draggable/snap bubble, persistent position and control panel.
4. **Compatibility and permissions:** connect the tested classifier to public per-app PiP metadata, optional local-only accessibility service, permission dashboard and guidance.
5. **Persistence and reliability:** DataStore-backed display preferences, theme/layout controls, lifecycle recovery, privacy/about views.
6. **Quality and release:** unit/UI coverage, lint/build checks, device validation and signed APK publishing.

The app drawer source is implemented, but it has not yet passed an Android build in GitHub Actions or been exercised on a device. The overlay service, accessibility service and Android PiP-metadata integration are still not implemented.
