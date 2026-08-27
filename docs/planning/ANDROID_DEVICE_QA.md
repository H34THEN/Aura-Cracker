# Android device QA workflow (W6)

Physical device **A024 (Nothing Phone, Android 16)** verified via ADB.

## Prerequisites

```bash
adb devices
cd android && ./gradlew assembleDebug
```

## Install / update

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

## Local server bridge

When the Aura-Cracker server runs on the dev host default port **8000**:

```bash
adb reverse --remove-all
adb reverse tcp:8000 tcp:8000
```

Configure the Android app Setup screen with:

- Server URL: `http://127.0.0.1:8000` (uses reverse tunnel on physical device)
- API token: matching `AURA_API_TOKEN`

On the **Android emulator**, the default development URL is `http://10.0.2.2:8000`.

If you intentionally run the QA server on another host port (example 8878), reverse that same port:

```bash
adb reverse tcp:8878 tcp:8878
```

and configure `http://127.0.0.1:8878` on the device. The reverse mapping and configured URL **must use the same device-side port**.

## Debug token prefill (W6R, debug APK only)

For physical-device QA you can avoid retyping the bearer token on every fresh debug install:

1. Set the same token in your **untracked** repo-root `.env` as `AURA_API_TOKEN=...` for the local server.
2. Add the matching value to **untracked** `android/local.properties` as `AURA_DEV_API_TOKEN=...`.
3. Rebuild the debug APK. First-run Setup prefills the token field when no token is already stored in `SecureTokenStore`.
4. The field remains editable; Save & Continue persists through secure storage. Release builds never embed this token.

Do **not** commit real tokens to Git, `.env.example`, or Kotlin/Gradle source.

## Launch / logcat

```bash
adb shell am start -n com.h34then.auracracker/.MainActivity
adb logcat -c
# exercise flows on device
adb logcat -d | rg -i 'FATAL|AndroidRuntime|auracracker'
```

## Instrumented tests on device

```bash
cd android && ./gradlew connectedDebugAndroidTest
```

## Synthetic Oura QA ZIP

Generate:

```bash
python3 scripts/generate_synthetic_qa_oura_zip.py -o /tmp/synthetic-qa-oura-2026-08-27.zip
```

Import on desktop via **Settings → Import** or `POST /api/ingest/zip`, then sync Android.

Expected **2026-08-27** daily summary scores: Sleep **86**, Readiness **84**, Activity **79**, Steps **9876**.
