# Sonapt
Native Android audio-driven haptics for films, wuxia and games. Android 10+; no root.
## Features
- Internal audio via user-approved MediaProjection or microphone; foreground service with Stop action.
- 20 ms streaming DSP, seven estimated effects, five profiles, intensity, sensitivity and cooldown.
- Local-only processing; no recording storage, network permission or analytics.
- Amplitude control when supported, timed-pulse fallback otherwise, light/dark UI and effect previews.
## Install / build
Use the APK attached to a successful GitHub Actions run or prerelease. This is a debug-signed test APK, not a Play Store release. On a computer install JDK 17, Android SDK 35 and Gradle 8.9, then run gradle :app:assembleDebug.
## OPPO / ColorOS testing
First test a preview button; then start Internal audio, approve capture, and play unprotected media. If the level is silent, try another app or microphone. Allow background activity for Sonapt if ColorOS suspends it. Android can still suppress media vibration in the background; proprietary O-Haptics APIs are not used. Do not disable security protections. Stop via app or notification.
## Limitations
DSP labels are heuristic estimates, not a trained classifier. Speech/music may trigger effects; real latency, accuracy, thermal and battery behavior require physical device measurements. Protected audio may be unavailable. Debug signing, not production distribution.
## CI
GitHub Actions compiles the Android app, runs lint and synthetic detector tests, uploads the APK and publishes a prerelease only on success.
