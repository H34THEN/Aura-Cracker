# Android setup

## Requirements

- JDK 17
- Android SDK (API 35 platform, build-tools 35.x)
- `sdk.dir` in `android/local.properties` (see `local.properties.example`)

## Build

```bash
cd android
./gradlew assembleDebug
./gradlew test
./gradlew connectedAndroidTest   # device/emulator required
```

## Application

- **ID:** `com.h34then.auracracker`
- **minSdk:** 26
- **targetSdk:** 35
- **Stack:** Kotlin, Jetpack Compose, Room, Retrofit, WorkManager

## Server pairing

1. Run Aura-Cracker backend in server mode with bearer token.
2. In app Setup: enter `http://<host>:8000` (use `10.0.2.2` for emulator → host loopback).
3. Enter API token (stored in EncryptedSharedPreferences).
4. Test connection → bootstrap populates Room.

Cleartext HTTP allowed only for localhost/LAN via `network_security_config.xml`.
