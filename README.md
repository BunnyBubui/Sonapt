# Sonapt
Native Android audio-driven haptics for films, wuxia and games. Android 10+; no root.
## Features
- Internal audio via user-approved MediaProjection or microphone; foreground service with Stop action.
- 20 ms streaming DSP, seven estimated effects, five profiles, intensity, sensitivity and cooldown.
- Local-only processing; no recording storage or analytics. Network access is used only for user-initiated update downloads.
- Amplitude control when supported, timed-pulse fallback otherwise, light/dark UI and effect previews.
## Install / build
Use the official signed APK in GitHub Releases. The separate Sonapt Test debug APK (package suffix .debug) is for diagnostics only and cannot update into the official app. On a computer install JDK 17, Android SDK 35 and Gradle 8.9, then run gradle :app:assembleDebug.
## OPPO / ColorOS testing
First test a preview button; then start Internal audio, approve capture, and play unprotected media. If the level is silent, try another app or microphone. Allow background activity for Sonapt if ColorOS suspends it. Android can still suppress media vibration in the background; proprietary O-Haptics APIs are not used. Do not disable security protections. Stop via app or notification.
## Limitations
DSP labels are heuristic estimates, not a trained classifier. Speech/music may trigger effects; real latency, accuracy, thermal and battery behavior require physical device measurements. Protected audio may be unavailable. Debug signing, not production distribution.
## CI
GitHub Actions compiles both variants, runs lint and synthetic detector tests, and uploads the test APK. Official publishing requires a persistent private signing key.

## In-app updates
Check for updates → Download → Android install confirmation. The app validates the APK SHA-256, package ID, increasing versionCode and matching signing certificate. If needed, enable Install unknown apps specifically for Sonapt; then tap Install downloaded update. No root, no uninstall; silent installation is not supported. The network is used for updates, not audio.
## One-time official signing (repository owner)
Install JDK and GitHub CLI, authenticate with `gh auth login`, clone the repo and run `powershell -ExecutionPolicy Bypass -File scripts/setup-signing.ps1`. The script creates a PKCS12 signing key outside the repository, uploads its base64 and password as GitHub Actions secrets, and starts CI. Keep an encrypted backup of the key and password. Never commit either. If you already have the signing key, reuse it. For every new release increment versionCode and versionName in app/build.gradle. Official releases are immutable by version; never change signing keys. Debug builds are separate and do not share the release app's settings.
