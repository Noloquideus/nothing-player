# On-demand Whisper.cpp models

## Intent

Whisper.cpp transcription must stay optional: Nothing Player must not download a large model on first launch or when the user only uses Groq/LRCLIB. When the user chooses the offline generator, they can choose a model, download it with visible progress, and remove it later.

## Scope

- Add multilingual `tiny`, `base`, and `small` ggml models from the official whisper.cpp Hugging Face repository.
- Download to private app storage only after an explicit tap.
- Keep partial downloads in a `.part` file and resume when the server supports HTTP ranges.
- Verify a non-empty completed artifact before atomically promoting it to the installed model file.
- Show model status, progress, errors, and delete action in the Lyrics screen.
- Use the installed model for offline LRC generation through the free MIT `whisper-android` wrapper; no API key is required.

## Non-goals

- No automatic model download.
- No cloud fallback from Whisper.cpp to Groq.
- No tests, per project requirement.
- No model binaries committed to the repository.

## Design calls

- `WorkManager` owns downloads and transcription so the UI stays responsive and work survives process restarts.
- Models live under `filesDir/whisper-models`; `.part` files are recoverable and final files are renamed atomically.
- `base` is the default recommendation for Russian lyrics; `tiny` is the fast/low-storage option and `small` is the accuracy option.
- The prebuilt `dev.ffmpegkit-maintained:whisper-android:1.0.0` AAR supplies whisper.cpp for arm64-v8a. MP3 input is decoded with Android `MediaExtractor`/`MediaCodec` to 16 kHz mono WAV before inference.
