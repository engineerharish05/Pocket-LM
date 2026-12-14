# Architecture

- **UI**: Jetpack Compose, one `MainShell` with a left side menu (`ui/AppRoot.kt`) and a NavHost. Neubrutalist components live in `ui/components/`.
- **View models** (`ui/ViewModels.kt`) talk to a hand-made `AppContainer` (`PocketLmApp.kt`): settings (DataStore), model files and downloads, chat history, the model session.
- **Engine**: `LlamaEngine` runs everything on one dedicated thread and calls llama.cpp through JNI (`app/src/main/cpp/llama_jni.cpp`). Loading reports a real 0 to 1 progress; replies stream token by token.
- **Models**: GGUF files in the app's private folder. A vision model is `X.gguf` plus `mmproj-X.gguf` in the same folder.
- **Chat history**: one JSON file per chat (and one JPEG per picture) in the app's private storage (`data/ChatStore.kt`).
- **Network**: only through `data/SafeHttp.kt` (https, timeouts, size cap) and the system DownloadManager (https only).
