# Tee times

Android voice front end for [tee-time-bot](https://github.com/JayConnelly/tee-time-bot). This repository, tee-time-android, is only the phone. The PC keeps Playwright, the Invited login, wake-mypc, and the booking races.

The phone talks HTTP to the PC over Tailscale. It caches the tee-time snapshot and can read that cache out loud without opening the club site.

## Contract

[`api/openapi.yaml`](api/openapi.yaml) is the API the phone is built against. Copy it to `docs/phone-api.yaml` in tee-time-bot and implement it there. The two copies have to stay the same.

`GET /api/tee-times` is the body this app stores. "When are we playing?" reads that file. `POST /api/tee-times/refresh` is the slow call that asks the PC to log into the club again.

## Open it

1. Open this folder in Android Studio and let it install the SDK and Gradle.
2. Run it on your phone (USB debugging, or build an APK and install it).
3. In Settings, set the PC address (`http://your-pc.tailnet.ts.net:8765`) and the shared API token. The token is not the club password. The PC does not serve this API until tee-time-bot implements the contract.

Sync pulls the snapshot into the phone. Read speaks whatever is already saved, using the phone's own voice. Talk starts Gemini Live, which can book only by calling the PC.

## Gemini voice

Talk uses the Gemini Live API through Firebase AI Logic. Until you connect Firebase, Talk explains that it is not set up, and Read still works from the cache.

1. Create a Firebase project and turn on Firebase AI Logic / Gemini Developer API.
2. Add an Android app with package `com.jayconnelly.teetime`.
3. Download `google-services.json` into `app/`. It is gitignored.
4. Rebuild. The Google services plugin turns on only when that file is present.
5. For a debug build, register the App Check debug token Firebase prints in Logcat.

The Live model name is in `GeminiVoice`. It follows the current Android sample (`gemini-2.5-flash-native-audio-preview-12-2025`).

## What is not in this repo

The PC routes are not implemented yet. tee-time-bot still serves the HTML page on port 8765 and has no `/api` routes. This app will get a connection error until those routes exist and `TEE_TIME_API_TOKEN` is set on the PC.
