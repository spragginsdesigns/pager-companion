# Working on Pager Companion

Pager Companion is an independent, Android-first mobile companion for the WiFi Pineapple Pager. Read [README.md](README.md) for the current milestone. Keep these instructions useful to contributors on a fresh clone.

## Device integration

- Start with Hak5's [Virtual Pager manual](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/virtual-pager) and [connection guide](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/connecting-the-wifi-pineapple-pager). Record which firmware and mobile OS a result applies to.
- Keep device access local and user-initiated. Use the device's own sign-in. Keep credentials out of app logs, screenshots, issue reports, and source control.
- Use owned or expressly authorized devices for physical checks. Keep raw captures, identifying network details, local SDK configuration, and signing material out of Git.
- Treat the illustrated devices as concept art. Describe a feature as tested on hardware only after recording an actual run and its result.

## Development

Use the Gradle wrapper with JDK 17 or 21 and Android SDK Platform 36. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` from the repository root. For Android instrumentation, build the test APK and use the targeted adb install and runner commands in [README.md](README.md). Keep links relative for repository files and verify the README renders on GitHub. Preserve Austin Spraggins's copyright and the MIT permission notice.
