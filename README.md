# Pager Companion

![A graphite phone and a pocket pager display matching amber waveforms against a blue topographic landscape.](artwork/cover.webp)

Pager Companion is a free, indie project by **Austin Spraggins** for people who want to use their **WiFi Pineapple Pager** from their phone. The idea is simple: open the app, reach your Pager over its management Wi-Fi, and pick up where you left off.

**Project status:** Early design. Android is the first platform. This repository contains the project brief and original concept artwork. The first installable build and physical phone test are ahead of us.

## Try the connection today

You can try the same connection the app will use with your phone's browser and your own Pager.

1. On the Pager, open **Settings → Network → Management AP Setup** and check that your management network is enabled.
2. Join that network from your phone. Open `http://172.16.52.1:1471/` in the browser, including the port.
3. Sign in with the device password. Open **Settings** using the on-screen buttons. Seeing the same menu on the phone and the Pager is a quick check that both the display and controls work. When finished, close the page and rejoin your usual Wi-Fi.

Hak5 documents the connection and runs the web interface on the Pager itself. [Management Wi-Fi guide](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/connecting-the-wifi-pineapple-pager) · [Virtual Pager manual](https://documentation.hak5.org/wifi-pineapple-pager/connecting-to-the-wifi-pineapple-pager/virtual-pager)

## What we want to build

| | What it should feel like |
| --- | --- |
| **My Pager** | Open the app and see whether your Pager is reachable. If the phone switched networks, get a clear way back. |
| **Live Pager** | Use the familiar Virtual Pager dashboard on a phone. Keep the device's own sign-in and make the screen comfortable to use one-handed. |
| **Session notes** | Save what changed during a bench session and find it again on your phone while the Pager is powered off. |

The first Android milestone is one complete round trip on real hardware: sign in, open a menu, lock the phone, unlock it, and recover the live view. iOS is a possible follow-up once that works reliably.

## Contributing

An especially helpful early contribution is a phone compatibility report. Include the phone model, OS and browser versions, Pager firmware, and what happened during the connection check above. Redact network names, device identifiers and credentials. Design contributions are welcome, especially ideas that make reconnecting easier.

## Credits and license

Created by **[Austin Spraggins](https://github.com/spragginsdesigns)**. You can use, modify, and distribute the project under the [MIT License](LICENSE). Keep the copyright and permission notices with copies or substantial portions.

Pager Companion is an independent community project. Hak5 makes the WiFi Pineapple Pager and maintains Virtual Pager. The [cover illustration](artwork/README.md) is original project concept art.
