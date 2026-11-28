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

## Local memo storage and security

Memo titles, content, categories, tags, favorite state, and timestamps are
serialized together and encrypted with AES-GCM before being written to Room.
The AES-256 key is created and protected by Android Keystore. Each database
row stores only a random memo ID, the unique GCM IV, and ciphertext; the memo
ID is authenticated as additional data. Search decrypts records in memory.
Encryption or decryption failures are surfaced and never fall back to storing
plaintext.

The SQLite database is not encrypted as a whole; memo payloads are encrypted
at the application layer. The app declares no `INTERNET` permission. Android
cloud backup and device transfer are disabled, and the launcher activity
enables `FLAG_SECURE`. AndroidX's internal signature permission and
non-exported library components appear in the merged manifest.

Password management uses a separate AES-GCM encrypted payload and Android
Keystore key. Password entries are stored in the local Room database with
only a random ID, IV, and ciphertext in each database row. Reminders and
notifications are not implemented.

Unit tests for memo encryption and payload encoding can be run with:

```sh
./gradlew testDebugUnitTest
```

## Export

The home screen can export all memo titles, content, categories, favorite
state, and timestamps as a JSON file through Android's system file picker.