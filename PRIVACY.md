# FLOAT privacy

## Current behavior

FLOAT has no account, network client, analytics, advertising SDK, or telemetry. It reads installed launchable package names and icons locally to populate the app drawer, and reads overlay permission state for the dashboard. The app drawer's installed-app inventory is not transmitted off-device.

## Planned behavior and data minimization

Installed launchable-app names, icons, favorites, hidden-app choices, recent-launch history, and preferences are intended to remain on-device. The future app drawer requires package visibility (`QUERY_ALL_PACKAGES`) to serve its core function. The project will not upload the installed-app list.

The optional accessibility feature is intended only to observe permitted foreground app/window changes needed to update local recent-app information. It will not inspect or store passwords, messages, typed text, or private screen content, and it will not send accessibility events off-device. It will never click controls or bypass Android security.

The floating feature will use Android's visible overlay permission and a foreground notification as required. No hidden overlay behavior is intended. Users can turn the feature off and revoke permissions in Android Settings.

## Android limitations

Android does not let FLOAT force arbitrary third-party activities into native PiP or fabricate a separately interactive copy of an app. Compatibility indicators will describe metadata-based detection, not guarantee that PiP will activate. Android/OEM battery management may stop a background service.

This notice describes the intended product. It will be updated if implementation behavior or requested permissions change.
