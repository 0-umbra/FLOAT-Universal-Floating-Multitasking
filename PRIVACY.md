# FLOAT privacy

## Current behavior

FLOAT has no account, network client, analytics, advertising SDK, or telemetry. It reads installed launchable package names and icons locally to populate the app drawer and floating panel, and reads overlay permission state for the dashboard and service gate. The app drawer's installed-app inventory is not transmitted off-device.

## Local data and minimization

Installed launchable-app names, icons, favorites, recent-launch history, bubble placement, size, opacity, and display preferences remain on-device in app-private storage. Recent history records only apps launched through FLOAT. The app drawer requires package visibility (`QUERY_ALL_PACKAGES`) to serve its core function. The project does not upload the installed-app list.

FLOAT does not request or use an accessibility service. It does not capture other apps' screens or infer app activity globally; recents are limited to launches initiated by FLOAT.

The floating feature will use Android's visible overlay permission and a foreground notification as required. No hidden overlay behavior is intended. Users can turn the feature off and revoke permissions in Android Settings.

## Android limitations

Android does not let FLOAT force arbitrary third-party activities into native PiP or fabricate a separately interactive copy of an app. Compatibility indicators will describe metadata-based detection, not guarantee that PiP will activate. Android/OEM battery management may stop a background service.

This notice describes the intended product. It will be updated if implementation behavior or requested permissions change.
