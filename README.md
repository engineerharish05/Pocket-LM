<p align="center"><img src="docs/logo.png" width="120" alt="Pocket LM logo"></p>

# Pocket LM

Run open-source AI models on your Android phone, fully offline, with a simple neubrutalist UI (cream, thick borders, hard shadows).

Chat with text or pictures, keep your own characters, and download models straight from Hugging Face. Chatting runs on the phone itself: nothing you type leaves it, unless you switch on a web skill (web search, Wikipedia or a skill from a link).

Built with Kotlin, Jetpack Compose and [llama.cpp](https://github.com/ggml-org/llama.cpp).

## Install the app

1. On your phone, open this repo's **Releases** page and the release called **Latest test build**.
2. Download `app-release.apk` and open it. Allow installs from your browser if Android asks.
3. Open **Pocket LM**, go to **Models, Get more** and download **Qwen 2.5 0.5B** (about 490 MB). It is the fastest, so it is a good first test.

New builds install over old ones and keep your downloaded models. Every push to `main` rebuilds the APK automatically.

**Needs:** Android 9 or newer on a 64-bit phone (almost every phone since 2018). 4 GB of RAM is fine for small models; 8 GB or more suits bigger ones.

## What it does

| Area | Features |
|---|---|
| **Chat** | Side menu navigation, animated thinking dots, pixel progress bar with percentage while a model loads or downloads, streamed replies, stop, retry, edit, copy, read aloud, voice typing, model switcher in the header, thinking models show their thoughts in a fold-out chip |
| **Image chat** | Attach a photo and ask about it with vision models (SmolVLM, or any model plus its mmproj file) |
| **Models** | Thirteen starter models with "Runs well / Might be slow / Too big" labels, Hugging Face GGUF search, import any `.gguf` file in place (no copy, no extra space), background downloads, delete |
| **Model setup** | Memory length, personality, creativity, reply length, thinking on/off, temperature, Top-P, Top-K, repeat penalty, max tokens, CPU threads, reset |
| **Fine-tune** | Add LoRA adapters (`.gguf`) per model and set each one's strength |
| **Characters** | Create assistant or roleplay personas, seven general-purpose ones in the store (Teacher, Friendly Chat, Writing Helper and more), first message on new chats |
| **Tools** | Prompt Lab, Benchmark (saved leaderboard), Audio Scribe (speech to text and translate), Skills (date and time, calculator, web search, Wikipedia, load from a web link), Phone actions (buttons, and ask in Chat: "set a timer for 10 minutes", "navigate to ..."; you confirm each one) |
| **Chat history** | Chats saved only on your phone, recent chats in the side menu, full history page, long-press a chat to rename or delete, switch off in Settings |
| **Welcome & Help** | First-launch welcome tour, Help page with common questions, splash screen, back-twice-to-exit |
| **Settings** | Offline only, read replies aloud, Wi-Fi-only downloads, default model, storage, permissions summary |
| **About** | Privacy policy, licences, "AI can be wrong" notice, Report a bug (opens a pre-filled GitHub issue) |

### Starter models

| Model | Size | Notes |
|---|---|---|
| Qwen 2.5 0.5B | 490 MB | Tiny and very fast |
| Gemma 3 1B | 806 MB | Friendly all-rounder |
| Llama 3.2 1B | 808 MB | Everyday chat and summaries |
| Qwen 3 1.7B | 1.1 GB | Thinks before answering |
| SmolVLM 500M | 545 MB | Sees images, tiny |
| SmolVLM2 2.2B | 1.7 GB | Sees images, better answers |

## Not done yet

- GPU acceleration (Vulkan). The "Use GPU" switch is greyed out.
- Exporting chats for training.

## Project layout

```
app/src/main/cpp/            llama.cpp JNI bridge (C++). llama.cpp is fetched at build time.
app/src/main/java/com/engineerharish/pocketlm/
  engine/                    LlamaBridge (JNI) and LlamaEngine (background thread, token stream)
  data/                      model files, downloads, settings, characters, skills, Hugging Face client
  ui/                        navigation and side menu, view models, theme, neubrutalist components
  ui/screens/                Chat, History, Models, Model setup, Tools, Characters, Settings, Help, About
app/src/test/                unit tests for the pure logic (phone actions, calculator)
docs/                        ARCHITECTURE.md and PRIVACY.md
.github/workflows/build.yml  runs the tests, builds the APK and publishes it to Releases
CHANGELOG.md                 what changed in each version
CONTRIBUTING.md              how to build, test and send a change
```

## Build it yourself

You need Android Studio (or the Android SDK), JDK 17, NDK `27.2.12479018` and CMake `3.22.1`.

```
./gradlew assembleRelease
```

The APK appears in `app/build/outputs/apk/release/`. The first build downloads and compiles llama.cpp, so it takes several minutes. To change the llama.cpp version, edit `LLAMA_CPP_TAG` in `app/src/main/cpp/CMakeLists.txt`.

## Signing

Official releases (tags like `v0.3.0`) are signed with the maintainer's private key, kept in GitHub secrets. Other builds from this repo are signed with a throwaway test key in `app/signing/`. It is public on purpose so anyone can build and install the app. That also means these builds are **not official releases**: anyone could sign an app with the same key. If you publish your own version, create your own private key and update `signingConfigs` in `app/build.gradle.kts` first.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md).

## Security

No backend, one permission in use by default (Internet; optional All files access to avoid copying models), https only, size-limited web requests, cleaned file names, no backups. Details, known limits and how to report a problem are in [SECURITY.md](SECURITY.md).

## Privacy

Chats, models and settings stay on the device. The app uses the internet only to download models, search Hugging Face, and the optional web skills (web search, Wikipedia, skills from a link). Read the full text in [docs/PRIVACY.md](docs/PRIVACY.md). Turn on **Offline only** in Settings to block all of it.

## Licence

MIT. See [LICENSE](LICENSE). Models and llama.cpp have their own licences.

## Credits

Models belong to their makers and are licensed separately; check each model's page on Hugging Face.
