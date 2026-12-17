# Pocket LM: working plan (maintainer reference)

Not linked from the README. Kept in a dot-folder so it stays out of the way.

## What the app is
Android app that runs open-source GGUF models offline (text and image chat). Kotlin, Compose, llama.cpp. Neubrutalist UI: cream page (#F4E8CC), no white, 3dp ink borders, hard shadows. Package `com.engineerharish.pocketlm`.

## Rules from the owner (must stay true)
- Privacy first: INTERNET permission by default; optional All files access (off until the user turns it on) only to avoid copying models; files via Android pickers; the user decides what is on.
- No extras the owner did not ask for. No donate button (his coffee link stays outside the app).
- General-purpose home screen and characters (teacher, etc.), never VLSI-specific.
- Do not commit secrets. Release key lives only in GitHub secrets (RELEASE_KEYSTORE_BASE64, RELEASE_KEYSTORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD).

## Screens and layout
- Left slide-out menu (no bottom tabs). Order: logo + name, New chat, Recent chats (curved boxes, long-press = rename or delete), All chats, Tools, Models, Settings, Help, About. No "Chat" item.
- Chat header: menu button in a curved box, logo in a curved box, model picker stretched across the rest, 3dp divider under it. No "New" button (New chat is in the menu and the picker list).
- Home (empty chat): greeting changes every time the app is opened.
- Models: search bar on top, results on a full-screen page. No "Get models" tile, no "See models" button.
- Downloads: pixel progress bar with %, last pixel blinks when slow; Cancel button next to Downloading.
- Loading a model: same pixel bar with real %.
- Thinking: three waving dots.
- About: simple-words permissions, Report a bug, privacy policy, terms. No "Open app permissions" buttons anywhere. No "Inspired by" line.
- First launch: welcome tour. Also Help/FAQ, splash, Share, Star, back-twice-to-exit, Reset settings.

## Not built yet (be honest)
GPU/Vulkan, chat export for training, model checksums, in-place model import, web-hosted privacy page.

## Release
Tag `v*` on main builds a signed release in CI. Pushes to main publish the `latest-build` prerelease. Screenshots go in `docs/screenshots/` and the README once the owner sends them.

## Before every push
Run the checklist in the audit: each rule above is verified in source, CI must pass.
