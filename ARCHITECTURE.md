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
- **Platform adapters:** narrowly scoped Android components for package launching, overlay window/service lifecycle, and public-API multitasking diagnostics. No hidden APIs or remote services.
- **Multitasking diagnostics:** a read-only Android adapter inspects public `PackageManager` feature flags, FLOAT's own PiP manifest declaration, `Activity` current windowing state, `ActivityManager.isLowRamDevice`, and public build information. Public `ActivityInfo` does not expose third-party `supportsPictureInPicture` declarations, so installed-app PiP support remains NOT VERIFIED. Pure classifiers map missing data and exceptions to NOT VERIFIED rather than an unsupported conclusion.
- **Overlay safety:** the service only starts after explicit user action and overlay permission. Android 13 foreground-service notification and lifecycle rules are respected. Android/OEM battery policy can still stop it.

## Platform constraints

- A third-party app cannot convert an arbitrary other app's Activity into a native PiP window or force the target to enter PiP. FLOAT can inspect discoverable metadata and launch the target normally; PiP remains controlled by the target app and Android.
- A regular third-party app cannot create a genuine, independently interactive window for another app on stock Android. Freeform behavior is not assumed, and no fake window/screenshot will be presented as one.
- `QUERY_ALL_PACKAGES` is declared because discovering a general-purpose launchable app drawer is the product's core function. Distribution review may impose policy requirements; approval by Google Play is not implied.
- Overlay and notification behavior may vary by Android version and OEM. The app must show actual permission/service state and explain limitations rather than claiming continuous availability.

## Phased implementation

1. **Foundation:** Gradle/Compose identity, theme, truthful starter dashboard, CI and release workflows, project docs, plus a pure PiP compatibility classifier with unit coverage.
2. **App drawer (implemented and CI-verified):** package repository, icons/names, search/sorting, DataStore favorites and FLOAT-launched recents, actual launch intents, and rule/repository tests. At commit `c1d2cee`, Android CI and Development APK workflows passed unit tests, lint, debug build, APK signature verification, and artifact upload; device installation has not been tested.
3. **Overlay and compatibility mode (implemented and CI-verified):** detect runtime `Settings.canDrawOverlays`, query the package-scoped overlay Settings route through PackageManager, handle route-launch failures, and gate a foreground service and real draggable/snapping bubble on actual permission. If the route is absent, checks fail, or the user reports the control missing, remain in Compatibility Mode with no overlay while preserving drawer/favorites/recents, quick launch, and optional notification shortcuts. Unit coverage includes the pure capability resolver, geometry, preferences, service/permission state, and panel projection/launch rules. The user physically confirmed FLOAT's overlay works on their Moto E13 Android 13 Go Edition; PiP/freeform feature flags remain to be checked on-device.
4. **Read-only multitasking diagnostics:** the dashboard exposes a diagnostic screen for Android device feature flags, FLOAT's own PiP manifest declaration, current FLOAT activity window state, and device/API information. Public Android APIs do not expose arbitrary installed apps' PiP declarations through `ActivityInfo`, so those remain NOT VERIFIED. Results distinguish device flags from runtime behavior. Missing metadata and query exceptions report NOT VERIFIED. `ActivityOptions.setLaunchBounds(Rect)` is documented as a bounds request, not a freeform-mode selector; no public API guarantees that arbitrary third-party apps open in freeform windows. Physical Moto E13 testing remains necessary to verify the live firmware results and observed system behavior. No accessibility service is included.
5. **Quality and release:** complete device validation, privacy review, and signed APK publishing only when explicitly requested.

Android's [Go edition guidance](https://developer.android.com/guide/topics/androidgo) lists System alert window as disabled by default, and the [Android 10 Go behavior note](https://developer.android.com/about/versions/10/behavior-changes-all) documents a hard denial for that release. Neither source proves the exact Moto E13 / Android 13 Go firmware result. The sandbox has no connected Android device, so this build cannot query live device state. The user reports FLOAT's overlay physically works on the Moto E13 Android 13 Go Edition; this report does not verify the PiP, freeform, or secondary-display feature flags. The dashboard and diagnostic display results queried at runtime; no windowing result for that physical device is claimed until the diagnostic is run there.
