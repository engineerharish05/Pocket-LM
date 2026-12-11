# Pocket LM

Run open-source AI models on your Android phone, fully offline, with a simple neubrutalist UI.

**Status:** Phase 2. Runs on-device through [llama.cpp](https://github.com/ggml-org/llama.cpp).

## What works now
- Chat with any GGUF model, streamed word by word, with stop, retry, edit, copy and read aloud
- "Thinking" models (Qwen 3, DeepSeek R1) show their thoughts in a fold-out chip
- Voice typing with the phone's built-in speech recogniser
- Models tab: starter models from Hugging Face (download keeps going in the background), import any `.gguf` file, delete
- Per-model settings: personality, creativity, reply length, memory length, temperature, top-p, top-k, repeat penalty, threads
- App settings: offline only, read replies aloud, Wi-Fi-only downloads, default model, storage

## Also working now
Image chat (vision models), Characters and store, Hugging Face search, Benchmark, Prompt Lab,
Audio Scribe, Skills (date, calculator, Wikipedia), Phone actions, Tiny Garden, LoRA fine-tune adapters.

## Still to do
GPU acceleration (Vulkan), letting the AI trigger phone actions itself, loading skills from a URL.

## Get the app
Every push to `main` builds an APK with GitHub Actions.
Open the repo's **Releases** page on your phone and download the APK from **Latest test build**.

Test builds are signed with a throwaway key in `app/signing/`, so new builds install over old ones
and keep your models. Use a private key for a Play Store release.

## Project layout
```
app/src/main/cpp/          llama.cpp JNI bridge (C++), llama.cpp is fetched at build time
app/src/main/java/.../
  engine/                  LlamaBridge (JNI) + LlamaEngine (background thread, token stream)
  data/                    model files, downloads, settings, loaded-model session, text-to-speech
  ui/                      navigation, view models, theme, neubrutalist components, screens
```

## Build it yourself
Needs Android Studio (or the SDK) with NDK 27.2.12479018 and CMake 3.22.1.
```
./gradlew assembleRelease
```
The first build downloads and compiles llama.cpp, so it takes a while.
Only `arm64-v8a` phones are supported (almost every phone from 2018 onwards).
