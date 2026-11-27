# Shiori

Android-only personal notes app, built with Kotlin and Jetpack Compose.

## Build a debug APK

Open the repository in GitHub Codespaces and run:

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The Codespaces dev container installs JDK 17 and Android SDK Platform 36 /
Build Tools 36.0.0. No emulator is required.

## Phase 1 security boundary

The app declares no `INTERNET` or platform permissions. AndroidX adds an
app-local signature permission to isolate internal dynamic receivers. The
launcher activity is exported only because Android requires it for the
launcher; it enables `FLAG_SECURE`. Android cloud backup and device transfer
are disabled.

Room currently contains only a metadata table; no user data is stored.
Encrypted database storage and Keystore-backed key management must be
completed and tested before adding any feature that persists personal
information.
This project does not yet implement notes, password storage, reminders, or
notifications.