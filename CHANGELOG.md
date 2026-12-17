# Changelog

## 0.3.1
- Fix: Audio Scribe and the chat mic said "Voice typing isn't available" on phones without a voice typing screen. They now listen inside the app instead, asking for the microphone only when you tap Record (you can refuse), with clearer messages when a language pack or internet is missing.

## 0.3.0
- Repo: issue templates, Dependabot, CODEOWNERS, release-notes config, .editorconfig, .gitattributes, README badges and a full model table.
- Seven more models in Get more: Qwen 2.5 1.5B and 3B, Qwen 3 4B, Llama 3.2 3B, Phi 3.5 mini, Qwen 2.5 Coder 1.5B, and Gemma 3 4B (sees images).
- Downloads now show the percentage, a pixel bar and "X of Y" right on the model's card in Get more and in search results, not only in the Downloading list.
- Web search tries Google first and falls back to DuckDuckGo when Google blocks the app.
- Fixes: only one reply can run at a time across Chat, Prompt Lab and Benchmark (Stop can no longer hit the wrong one); a second message can't slip in while a phone command is checked; clearer message when a model is too big for the phone's memory; privacy texts and Help match the optional All files access.
- Removed the small logo box from the chat header (the menu button and model picker remain).
- Models and image files are no longer copied: when Android blocks using a file in place, the app asks you to either turn on the optional All files access (file is then used where it sits) or copy it. Nothing is copied unless you choose that.
- Fix: removing one model no longer breaks another that shares the same image file; a model whose file can't be reached now frees the previously loaded model.
- Import .gguf files in place: the model stays where you keep it and uses no extra space. If Android does not allow that for a file, it is copied as before. Image (mmproj) files can stay in place too. Removing such a model never deletes your original files.
- Cancel button while a model is loading. Downloads from Hugging Face are checked against the published SHA-256 and deleted if damaged. Importing checks free space first. Reset settings keeps your characters, added skills and scores. Update check and opt-in crash report in About. Long-press a chat to export it as text.
- Editing a message keeps the chat on screen (no jump to the home screen); a yellow bar shows you are editing, with Cancel. Help and About now highlight in the side menu. Benchmark leaderboard shows long model names.
- Cancel button next to a downloading model (Models and search results). A new greeting on the home screen each time the app is opened. Logo back in a curved box on the chat header. Model settings examples are general, not VLSI.
- Signed with a private release key for official releases; added logo, code of conduct and third-party notices.
- Chat history: long-press a chat (side menu or history page) to rename or delete it. Chats now sit in curved boxes.
- Pixel progress bar with a percentage for model downloads and model loading. The filling pixel blinks when things are slow or waiting.
- Animated thinking dots while the model is working.
- Audit fixes: model no longer reloads on every message when its image file fails to load; second message can't be sent while a model loads; phone actions only trigger on real commands; calculator handles brackets and ignores dates, phone numbers and ranges; split Hugging Face model parts are hidden; image (mmproj) files can't be imported as models; Lab and Benchmark can't double-run; duplicate skill links are refused; saved chats open at the newest message; a note explains when a character overrides the model's Personality text; deleting the open chat starts a fresh one.
- Reset settings no longer shows the welcome tour again. Downloads that are not real GGUF files are discarded.
- Unit tests for phone actions and the calculator, run in CI.

## 0.2.0
- Side menu replaces the bottom tabs. Chat history. Welcome tour, Help page, splash screen, Terms, Share and Star.
- Security hardening (https only, no cleartext, no backups, cleaned file names). See SECURITY.md.

## 0.1.0
- First version: chat, image chat, models, Hugging Face search, characters, tools, benchmark, skills, phone actions.
