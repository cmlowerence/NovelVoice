# NovelVoice — Android local AI audiobook reader

A personal, no-subscription Android app starter using Kokoro-82M via Google's MediaPipe Tasks Audio / LiteRT-LM. The model runs on-device; the app does not send novel text to a server.

## Target device

Designed for modern ARM64 Android phones with 8 GB RAM, including the Samsung Galaxy A37 5G. The model bundle is about 295 MB. Actual generation speed and GPU delegate compatibility vary by firmware and device. If GPU initialization fails, change `Delegate.GPU` to `Delegate.CPU` in `MainActivity.kt` and rebuild.

## What this first build includes

- Local Kokoro model download (one-time; about 295 MB)
- Hindi and English voice choices (4 voices each in the bundled model)
- Text paste/edit, chapter title, TXT and DOCX import
- Long text split into bounded utterances
- Generate speech locally and queue WAV chunks
- Media3 MediaSessionService for background playback / media notification
- Speed setting, pause/resume, previous item
- WAV audio chunks retained in app-private storage

## Important current limitations

This is a first functional project foundation, not a tested APK. It has not been compiled or run on a Galaxy A37 in this environment. The initial UI imports TXT; DOCX is accepted by the picker but DOCX parsing is not implemented yet. The first version exports/retains WAV chunks rather than MP3. It generates the selected chapter before starting playback, so very long chapters may take time and need free storage. Resume position, chapter library management, sleep timer, next/previous chapter navigation and MP3 conversion are planned follow-up work.

## Build

1. Open this folder in Android Studio (Jellyfish or newer) on a computer.
2. Let Gradle sync and install Android SDK 35 if prompted.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Install `app/build/outputs/apk/debug/app-debug.apk` on your Android phone.
5. Open NovelVoice, download the model on Wi-Fi, paste a chapter, select a voice and generate.

You can also use the included GitHub Actions workflow: upload this project to a GitHub repository, then run the `Build NovelVoice APK` workflow. Download the generated APK artifact and install it on your phone. No paid GitHub plan is required for a small personal build within free Actions limits.

## Model

The app downloads the official LiteRT bundle from:
`https://huggingface.co/litert-community/Kokoro-82M/resolve/main/kokoro_int8_fp16.litertlm`

Keep the filename unchanged. The model is licensed Apache-2.0. MediaPipe Tasks Audio is an Android dependency. See `THIRD_PARTY_NOTICES.md`.

## Troubleshooting

- **GPU delegate/model init error:** rebuild with `Delegate.CPU` instead of `Delegate.GPU`.
- **Download interrupted:** tap download again; incomplete `.part` file is overwritten.
- **No audio:** check media volume and ensure Android has not restricted NovelVoice background activity.
- **App closes during generation:** shorten the chapter, close other apps, and keep the phone cool.

## Privacy

Novel text and generated audio are stored in app-private storage. The only network transfer in this starter is the one-time model download. No analytics, account, ads, cloud TTS, or API key are included.
