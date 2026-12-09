# Pager Companion

![A graphite phone and pocket pager show matching amber waveforms against a blue topographic landscape.](artwork/cover.webp)

Pager Companion is a free Android app by **Austin Spraggins** for getting back to your WiFi Pineapple Pager. Tap **Connect** in **My Pager** to open Hak5's own Virtual Pager. The Pager serves the dashboard, handles sign-in, and mirrors its physical controls and screen.

Download the installable debug APK from the [Android v0.1.0 release](https://github.com/spragginsdesigns/pager-companion/releases/tag/v0.1.0). The published build uses the standard Pager management address.

## Connect your phone

1. If your personal build includes the Pager’s home-network address, keep the phone and Pager on that Wi-Fi. For a direct USB-C connection, plug the phone into the Pager with a data-capable cable. For management Wi-Fi, enable **Settings → Network → Management AP Setup** on the Pager.
2. In **My Pager**, tap **Connect to Pager**. The app checks the Pager itself. If it shows **Pager unreachable**, tap **Open Wi-Fi settings**, join the Pager’s management Wi-Fi, and return. Choose to stay connected if Android reports no internet.
3. Sign in on Hak5’s page when prompted. If the responding page doesn’t identify itself as a Pager, the app shows the address for you to confirm first.

The standard build looks for `http://172.16.52.1:1471/` over Wi-Fi, Ethernet, or an existing VPN route. A personal build can also try a private home-network address on port 1471, as described below. Hak5 documents management Wi-Fi and USB-C. USB Ethernet on Android depends on the phone and cable. [Connection guide](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/connecting-the-wifi-pineapple-pager) · [Virtual Pager manual](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/virtual-pager)

Live Pager embeds Hak5’s dashboard. Android Back closes the current dashboard dialog or drawer. The official Pager Manual opens in your browser. Returning from another app checks the connection and keeps your place when the same Pager route is available. Rotating the phone keeps the page open. If Wi-Fi drops, the app checks again when the network returns.

A fully native live remote is a future possibility. Current development focuses on the embedded Virtual Pager.

## Appearance

The default theme pairs graphite and deep blue with an amber action button. Open **Themes** to search 374 bundled Base16 palettes, including Nord and Catppuccin, or use **Import Base16** to choose a local theme YAML file. Your selection persists on the phone. Hak5 controls the appearance of the dashboard. Bundled Base16 palettes include the upstream authors and license. [Palette credits](app/src/main/assets/base16-notice.txt)

## Build and install

Use JDK 17 or 21, Android SDK Platform 36, Android SDK Build Tools 36.0.0, and Android SDK Platform-Tools. Set `ANDROID_HOME` to your SDK directory or put `sdk.dir=/absolute/path/to/sdk` in an untracked `local.properties`. The first build downloads the pinned Gradle distribution and Android dependencies. The APK runs on Android 8.0 (API 26) and newer.

For a personal build with home Wi-Fi support, read **Settings → About → WAN IP** on the Pager. Set `pagerLanHost` to that private IPv4 address in the root `local.properties`, alongside any SDK setting. Rebuild and reinstall if the address changes. Android’s cleartext allowlist includes only the management address and this optional address. The WebView stays on the selected origin. Personal builds embed the configured address in the APK.

From the repository root, run:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The installable debug APK is **`app/build/outputs/apk/debug/app-debug.apk`**. On your Galaxy, enable USB debugging, connect a data-capable cable, and accept the computer's authorization prompt. Install and open the app with:

```sh
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -n dev.pager.companion/.MainActivity
```

For wireless debugging, pair and connect using the addresses and ports shown in Android's **Wireless debugging** settings. Select that device with `adb -s SERIAL` in place of `adb -d`. Wireless debugging connects your development computer to your phone. The phone still needs a route to the Pager.

Unlock the USB-connected phone and keep its display on for the foreground UI test. Run:

```sh
./gradlew :app:assembleDebugAndroidTest
adb -d install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w dev.pager.companion.test/androidx.test.runner.AndroidJUnitRunner
```

## Verification for 0.1.0

- **Android 16 emulator (API 36)** — With a local dashboard test page, entered text and the same page instance survived an app switch and rotation. Disabling Wi-Fi showed **Pager unreachable**. Enabling it restored **Live Pager** automatically. All four instrumented tests passed.
- **Android 17 emulator (API 37)** — The app opened My Pager, handled an unreachable endpoint, opened Android Wi-Fi settings and retried on return. A theme selection survived a cold launch. All three Android tests passed, including activity recreation and a WebView reload with a local test page.
- **Galaxy S26 Ultra (Android 17, WebView 158.0.8127.92)** — The earlier management-address-only build reported **Pager unreachable** on home Wi-Fi. The personal LAN build reached the real **Virtual Pager** page on the same Wi-Fi. All four instrumented tests passed, including checks for the real dashboard before and after activity recreation, and for a touchable full-height drawer in the Compose-hosted WebView. A first connection attempt can time out; Connect retries the preferred local route once.
- **Galaxy resume and rotation** — All four Android tests passed against the home-network Pager after installing the updated APK over the existing app. The signed-in dashboard kept the same page and the open theme picker through Home, return, and landscape rotation. Selecting Nord Dark changed the background. After restoring the original theme, Down changed the streamed menu and Up restored its earlier appearance.
- **On-phone interactions** — On the Galaxy, the drawer measured 688 CSS pixels in a 688-pixel viewport. Tapping its Virtual Pager and Files links worked. Android Back returned from Files, dismissed the drawer, and closed nested theme/settings dialogs while the session stayed live. The official manual opened in the phone’s browser. Selecting a dashboard color scheme changed its rendered background. Directional taps changed the streamed screen.
- **Direct USB-C on Galaxy S26 Ultra** — The tester connected the Galaxy directly to the Pager with a USB-C cable and reported that the app worked with the phone’s Wi-Fi off. The Pager was still joined to home Wi-Fi during this check.
- **Hardware** — The supplied desktop dashboard showed **v2.1.0 · Stable**. On home Wi-Fi, one sign-in request hit the dashboard’s six-second timeout. A manual retry opened the live dashboard on the Galaxy. Its signed-in session check returned HTTP 200, and the screen and button WebSockets both reported OPEN. The tester opened Settings from the Galaxy and confirmed the physical Pager followed the on-screen highlight both before locking and after unlocking the phone.

## Check a physical Pager

1. Note the phone model, Android version, Android System WebView version, and Pager firmware version.
2. Start on your usual Wi-Fi. Tap **Connect**. If the dashboard is unreachable, use the Wi-Fi action to join the Pager's management network. Return to the app and look for the Pager's sign-in page or your existing session.
3. Sign in on the device page. Use its on-screen directional buttons to highlight **Settings** and select it. Confirm the **Settings** menu appears on the physical Pager as well. Move the highlight once and verify both displays follow.
4. Lock the phone, unlock it, and return to Pager Companion. If the Pager asks you to sign in again, do so. Move the highlight once more and confirm both screens update.
5. Leave the management network while the live view is open. Return to it through Wi-Fi settings and confirm the app recovers live controls.

The remaining travel check uses a direct USB-C cable. Turn off the phone’s Wi-Fi, leave mobile data on, and disconnect the Pager from its home Wi-Fi in **Settings → Network → Client Mode Setup**. Reconnect in My Pager and move the Settings highlight on the physical device using the phone. Then load a fresh webpage in the phone’s browser to verify cellular internet at the same time.

When reporting a result, omit Wi-Fi names, device identifiers, credentials and raw captures. Session notes and iOS are future work.

## Credits and license

Created by **[Austin Spraggins](https://github.com/spragginsdesigns)** and distributed under the [MIT License](LICENSE). Keep the copyright and permission notices with copies or substantial portions. Pager Companion is an independent community project. Hak5 makes the WiFi Pineapple Pager and maintains Virtual Pager. The [cover illustration](artwork/README.md) is original project concept art.
