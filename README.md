# FLOAT — Universal Floating Multitasking for Android

FLOAT is an offline-first Android multitasking assistant in development. Its goal is a real installed-app launcher and permission-aware floating control bubble, with honest per-app Picture-in-Picture guidance. It does not claim it can force other apps into PiP or create fake interactive windows.

## Current implementation status

Phase 1 and Phase 2 are implemented and CI-verified. Phase 3 now adds a user-started Android foreground overlay service, a real draggable `TYPE_APPLICATION_OVERLAY` bubble, a compact favorites/recents/searchable-app panel, saved bubble geometry/settings, and dashboard controls. Phase 3 is awaiting GitHub Actions verification and physical-device testing; do not assume OEM behavior until tested. Accessibility service and Android package-metadata integration for per-app PiP classification are not implemented. A standalone PiP classification rule exists; it does not inspect installed apps or claim FLOAT can start PiP.

See [ARCHITECTURE.md](ARCHITECTURE.md) for the audit, Android platform limitations and phased plan.

## Android requirements

- Application ID: `com.float.multitasking`
- Minimum SDK: 26; target SDK: 35; compile SDK: 36
- Kotlin + Jetpack Compose; JDK 17; Gradle 8.11.1 / Android Gradle Plugin 8.10.1
- No account, network backend, analytics, ads, root, or paid service

`QUERY_ALL_PACKAGES` is declared for the general-purpose app drawer. Android package visibility otherwise hides many installed applications. Package discovery is used locally to show launchable apps; installed-app inventory is not uploaded. The permission can trigger distribution-policy review and does not guarantee Google Play approval.

To try the Phase 3 overlay, install the debug APK, open FLOAT, grant **Display over other apps**, return to the visible FLOAT dashboard, and tap **Start floating controls**. Tap or drag the bubble to open or reposition it; use the foreground notification or dashboard to stop. Android and device-manufacturer background limits may stop the service. The debug APK is for testing and is not a production-signed release.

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

- Overlay access is a special user-granted permission. The planned bubble will only run after explicit enablement and will use a visible foreground notification where required.
- Accessibility is optional, requires explicit enablement in Android Settings, and will only be used for local app/window change assistance. It will not read messages, passwords, keystrokes, or transmit screen/accessibility data.
- Native PiP is controlled by the target app and Android. FLOAT may inspect available public metadata and explain what it can detect, but cannot force an arbitrary app into PiP.
- Stock Android does not grant ordinary apps authority to embed arbitrary apps in independently interactive freeform windows. FLOAT will launch apps normally when no supported windowing mode is available.
- Android and device vendors can stop background services; uninterrupted availability is not guaranteed.

See [PRIVACY.md](PRIVACY.md).
