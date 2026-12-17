# Contributing

1. Build: `./gradlew assembleRelease` (needs JDK 17, Android SDK 35, NDK 27.2.12479018, CMake 3.22.1). CI does the same on every push.
2. Test: `./gradlew testDebugUnitTest`. Put tests for pure logic in `app/src/test/`.
3. Keep the app privacy-first: no new permissions (the optional All files access exists only to avoid copying models), no tracking, nothing leaves the phone without the user switching it on.
4. Keep the neubrutalist look (cream page, 3dp ink borders, hard shadows, no white). Use the tokens in `ui/theme/Theme.kt`.
5. Use the bug-report button in About, or open an issue, for problems. Security problems: see SECURITY.md.
