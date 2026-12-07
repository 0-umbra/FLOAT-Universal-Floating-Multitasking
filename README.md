# FLOAT — Universal Floating Multitasking for Android

FLOAT is an offline-first Android multitasking assistant in development. Its goal is a real installed-app launcher and permission-aware floating control bubble, with honest per-app Picture-in-Picture guidance. It does not claim it can force other apps into PiP or create fake interactive windows.

## Current implementation status

Phase 1 and Phase 2 are implemented and CI-verified. Phase 3 adds a permission-gated Android foreground overlay service, a real draggable `TYPE_APPLICATION_OVERLAY` bubble, and a compact favorites/recents/searchable-app panel. Runtime detection checks `Settings.canDrawOverlays` and whether Android resolves the package-scoped overlay Settings intent. If the standard route is absent, checks fail, or the user reports the setting is missing, FLOAT stays in Compatibility Mode: no bubble/service is shown, while the drawer, favorites, FLOAT-launched recents, quick-launch buttons, and optional notification shortcuts remain available. Android's [Go edition guidance](https://developer.android.com/guide/topics/androidgo) lists System alert window as disabled by default, and Android's [Android 10 Go behavior documentation](https://developer.android.com/about/versions/10/behavior-changes-all) describes a hard denial on that release; this does not establish the exact Moto E13 / Android 13 Go firmware result. FLOAT does not infer capability from the Go label: its live `Settings.canDrawOverlays` and Settings-route checks, plus the user's report if the control is missing, determine the displayed state. The user has physically confirmed that FLOAT's overlay works on their Moto E13 Android 13 Go Edition. PiP/freeform/secondary-display feature flags and windowing behavior on that firmware remain unverified until the new diagnostic is run there. Accessibility service is not implemented. FLOAT's read-only Multitasking Diagnostics screen checks public device feature flags and FLOAT's own PiP manifest declaration. Android's public `ActivityInfo` API does not expose other apps' `supportsPictureInPicture` declaration, so installed-app PiP metadata is explicitly shown as NOT VERIFIED; FLOAT does not use hidden fields or inspect other apps' APK internals.

See [ARCHITECTURE.md](ARCHITECTURE.md) for the audit, Android platform limitations and phased plan.

## Android requirements

- Application ID: `com.float.multitasking`
- Minimum SDK: 26; target SDK: 35; compile SDK: 36
- Kotlin + Jetpack Compose; JDK 17; Gradle 8.11.1 / Android Gradle Plugin 8.10.1
- No account, network backend, analytics, ads, root, or paid service

`QUERY_ALL_PACKAGES` is declared for the general-purpose app drawer. Android package visibility otherwise hides many installed applications. Package discovery is used locally to show launchable apps; installed-app inventory is not uploaded. The permission can trigger distribution-policy review and does not guarantee Google Play approval.

On a device that exposes the overlay control, install the debug APK, open FLOAT, review the displayed runtime checks, open **Overlay permission settings**, grant **Display over other apps**, and return. FLOAT re-checks `Settings.canDrawOverlays`; it does not infer permission from the Settings page opening. If the setting is missing, choose **I cannot find this permission on my device** to persist Compatibility Mode. The app drawer and quick-launch controls remain usable; notification shortcuts are optional and require notification permission. The Moto E13 Android 13 Go Edition result is not known until tested on that physical device. The debug APK is for testing and is not a production-signed release.

## Build using GitHub Actions (phone-friendly)

The `Android CI` workflow runs unit tests, lint and a debug build for pushes and pull requests, then attaches a test APK artifact. GitHub Actions currently is the supported build route because this repository environment has no installed JDK/Android SDK.

For a release, push a version tag such as `v0.1.0` or open **Actions → Android APK Release → Run workflow** and provide a new `vX.Y.Z` tag. The workflow verifies tests and lint, creates an APK and SHA-256 checksum, uploads both as an Actions artifact, then attaches both to a GitHub Release.

### Optional release signing secrets

For a consistently signed release, add these repository Actions secrets under **Settings → Secrets and variables → Actions**:

- `FLOAT_KEYSTORE_BASE64` — base64-encoded private `.jks`/`.keystore` file
- `FLOAT_KEYSTORE_PASSWORD` — keystore password
- `FLOAT_KEY_ALIAS` — key alias
- `FLOAT_KEY_PASSWORD` — key password

Never commit the keystore or passwords. If the four secrets are not all configured, the release workflow deliberately creates an **installable debug-signed testing APK**, labels it with `-debug`, and identifies it as a fallback in release notes. It is not suitable for seamless upgrades to a properly signed release. To update an installed app without uninstalling it, all releases need the same signing key. A missing/malformed APK stops the workflow before publishing.

The release workflow uses the repository-provided `GITHUB_TOKEN` with `contents: write`; no paid service is required.

## Android behavior and privacy

- Overlay access is a special user-granted permission. The bubble only starts after Android currently reports `Settings.canDrawOverlays(context) == true` and the user taps Start while FLOAT is visible. A foreground notification is used where required.
- FLOAT does not request or use an accessibility service.
- Native PiP is controlled by the target app and Android. The read-only Multitasking Diagnostics screen checks `FEATURE_PICTURE_IN_PICTURE`, FLOAT's own `ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE`, and that flag on launcher activities returned by `PackageManager`; it cannot force an arbitrary app into PiP.
- The same diagnostic checks `FEATURE_FREEFORM_WINDOW_MANAGEMENT` and `FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS`, reports `Activity.isInMultiWindowMode()` / `isInPictureInPictureMode()` as current activity state, and displays the `ActivityManager.isLowRamDevice` result. These checks do not infer support from a missing Recent Apps menu item.
- `ActivityOptions.setLaunchBounds(Rect)` can request preferred bounds but does not select or guarantee freeform mode. FLOAT does not claim that bounds requests enable arbitrary independent app windows.
- Stock Android does not grant ordinary apps authority to embed arbitrary apps in independently interactive freeform windows. FLOAT will launch apps normally when no supported windowing mode is available.
- Android and device vendors can stop background services; uninterrupted availability is not guaranteed.

See [PRIVACY.md](PRIVACY.md).
