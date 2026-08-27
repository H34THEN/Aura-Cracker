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

When the Aura-Cracker server runs on the dev host (example port 8878):

```bash
adb reverse tcp:8878 tcp:8878
```

Configure the Android app Setup screen with:

- Server URL: `http://127.0.0.1:8878` (uses reverse tunnel)
- API token: matching `AURA_API_TOKEN`

Do **not** hard-code dev ports in production source.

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
