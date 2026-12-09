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

## v0.3 — Offline AI and speech rejection
YAMNet (Google AudioSet, 521 labels, 16 kHz mono, 975 ms window) runs locally with LiteRT 1.4.2. The model is downloaded at build time, SHA-256 pinned, and bundled in the APK. Run `python scripts/fetch-model.py` before building locally. No runtime model download. The DSP volume meter is not allowed to trigger vibration. Only explicit sound-event labels pass the conservative speech/music veto, confidence threshold and overlap deduplication. Bass mode now also requires a confirmed effect; fictional energy and sword sounds are approximations, not dedicated trained classes. If the model cannot start, capture stops rather than falling back to loudness. Input audio is never uploaded. Model inference and capture are separate threads. Device performance and real mixed-film accuracy remain unverified.
Version names use 0.1, 0.2, 0.3, etc. Increase versionCode for each release. Both launcher labels are Sonapt; development and official package IDs remain distinct to preserve signing isolation. Development artifacts are not guaranteed to update over prior debug signatures. Model: https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/latest/yamnet.tflite ; labels: Google AudioSet ontology (CC BY-SA 4.0); YAMNet project: https://github.com/tensorflow/models/tree/master/research/audioset/yamnet (Apache-2.0).

## v0.4 — Native ColorOS-inspired interface
Three tabs: Listen, Haptics and Settings. A live input-level ring and measured recent RMS history replace the plain progress bar; AI readiness, current source, confirmed event text and vibration-request count use the running service state. Select profiles and input sources, adjust persisted tuning, preview all seven effects, choose light/dark/system appearance and check updates. The YAMNet classifier, speech/music veto, capture permissions and signed update protocol are preserved. Changes to input source apply only after stopping the active session. Haptic requests are not a measurement of physical motor output. The effective minimum AI interval is 220 ms. Debug and official variants retain their respective package identities; both are named Sonapt.

## v0.5 — Hybrid low-latency path
10 ms DSP frames detect acoustic onsets using adaptive background, energy rise, crest, bass ratio and spectral-difference proxy. YAMNet retains its 975 ms window but runs at a 100 ms hop with a bounded reusable three-buffer pool. Fresh positive AI context permits strong new onsets; otherwise recent onsets wait at most 260 ms for a classification that contains them. Speech and music vetoes remain; mixed dialogue/impact needs strong independent evidence. No DSP-only vibration. Each accepted onset is consumed once; rapid events use a 65 ms hard minimum, default 80 ms (old default 220 ms migrated). A separate bounded haptic worker drops stale requests. Amplitude comes from acoustic energy rather than classification confidence. Live UI shows software dispatch age and inference time, not physical motor latency. No claim of measured improvement until phone tests. Existing profiles, preview, themes, updater and signing isolation remain. Dynamic motor-specific waveform redesign is deferred to v0.6.
