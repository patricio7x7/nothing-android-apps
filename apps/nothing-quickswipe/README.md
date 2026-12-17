# Nothing QuickSwipe

Minimal, privacy-first Android app (Kotlin, `minSdk 28`, `targetSdk 35`) built for Nothing Phone (3) to replace the double-swipe notification shade with a single-swipe gesture for full Quick Settings.

## Privacy & Permissions

- **Zero internet/network permissions** (`android.permission.INTERNET` is NOT declared).
- `SYSTEM_ALERT_WINDOW` — draws the slim transparent edge swipe handle.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` — keeps the handle alive on Android 14/15 (`targetSdk 35`).
- `BIND_ACCESSIBILITY_SERVICE` — used **only** for `GLOBAL_ACTION_QUICK_SETTINGS` and `GLOBAL_ACTION_NOTIFICATIONS` (`canRetrieveWindowContent="false"`, zero event listeners).

## Gestures

- **Swipe down once** on the handle → expands full Quick Settings immediately.
- **Swipe left or right** on the handle → opens Notifications.

## Build

With Gradle (Android Studio / CLI):

```bash
./gradlew assembleDebug
# or
./gradlew assembleRelease
```

With direct SDK tools (`build.sh`):

```bash
chmod +x build.sh
./build.sh
```
