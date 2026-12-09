# Working on Pager Companion

Pager Companion is an independent, Android-first mobile companion for the WiFi Pineapple Pager. Read [README.md](README.md) for the current milestone. Keep these instructions useful to contributors on a fresh clone.

## Device integration

- Start with Hak5's [Virtual Pager manual](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/virtual-pager) and [connection guide](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/connecting-the-wifi-pineapple-pager). Record which firmware and mobile OS a result applies to.
- Keep device access local and user-initiated. Use the device's own sign-in. Keep credentials out of app logs, screenshots, issue reports, and source control.
- Use owned or expressly authorized devices for physical checks. Keep raw captures, identifying network details, local SDK configuration, and signing material out of Git.
- Treat the illustrated devices as concept art. Describe a feature as tested on hardware only after recording an actual run and its result.

## Development

The repository starts with documentation and artwork. Update this file with the actual build and test commands when the Android project lands. Keep links relative for repository files and verify the README renders on GitHub. Preserve Austin Spraggins's copyright and the MIT permission notice.
