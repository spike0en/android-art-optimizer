# ART Optimizer

Optimize selected Android apps with Android's built-in ART compiler.
Connect with Shizuku, Wireless Debugging, or supported Ethernet ADB on the same device.
Choose your apps and run optimization from a phone, tablet, or TV remote.

## What it does

- Compiles Java and Kotlin code in selected apps with `speed` or `speed-profile` mode.
- Recommends `speed` on Android TV and `speed-profile` on phones and tablets. You can switch modes on either device.
- Supports optional Shizuku local Binder mode on phones so optimization works without Wi-Fi when Shizuku runs.
- Checks live ART compiler status (`speed`, `speed-profile`, `verify`) for each package.
- Connects with one probe request and scans app statuses in bulk (`dumpsys package dexopt`) for quick startup and refresh.
- Skips already-optimized apps with **Optimize needed**, or recompiles every configured app with **Optimize all**.
- Lists user-installed apps by default in **Discovered**, with a separate **System** filter.
- Filters configured and discovered apps by name or package ID, without case sensitivity.
- Adds single package IDs or comma-separated bulk lists directly.
- Adds all discovered user apps or removes all configured apps in one action.
- Shows a numeric badge on the **Apps** icon when apps need optimization.
- Turns on Wireless Debugging automatically on launch after you grant permission over local ADB.
- Disconnects the session and turns off Wireless Debugging from the **Device** screen with **Disconnect ADB**.
- Adapts its Material 3 Expressive layout to each screen: a bottom bar on portrait phones, and a scrollable side rail on landscape phones and Android TV.
- Draws steady D-pad focus outlines without shifting buttons on Android TV.
- Shows wavy progress animations during scans and compilation, plus a loading indicator during reconnects.
- Keeps text input responsive on phones and hides the bottom bar while the keyboard stays open.
- Supports two pairing methods: reply to a notification, or scan a local QR code from another device.
- Includes an isolated **Console** tab for one-shot local shell commands that you enter manually.

Optimization targets managed Java and Kotlin code only.
It does not compile native libraries, graphics, or video decoders.
Android stops each app during compilation, and you can open it right after.

## Supported devices

| Device | Requirements |
|---|---|
| Phone or tablet | Android 11 or later with **Wireless Debugging** |
| Android TV or Google TV | **Wireless Debugging**, or firmware with Ethernet ADB (Android 13 or later is the intended baseline) |

The app tests command support at runtime.
OEM behavior varies, and root is not required.

## Install

1. Download the APK from [GitHub Releases](https://github.com/spike0en/android-art-optimizer/releases).
2. Open the APK on your device and allow **Install unknown apps** if Android asks.
3. On Android TV, transfer the APK by USB or local file share, open it in a file manager, and launch **ART Optimizer**.

## First use

1. Enable **Developer Options** and **Wireless Debugging** in Android Settings.
2. Open ART Optimizer and choose a pairing method.
3. In Settings, open **Wireless Debugging > Pair device with pairing code** and leave that screen open.
4. Submit the six-digit code:
   - Notification method: reply to the app notification while the Settings screen stays open.
   - QR code method: scan the QR code with another device on the same Wi-Fi network and submit the code in the browser page.
5. After the app connects, it requests secure settings permission over local ADB so future launches can enable Wireless Debugging automatically.
6. Open **Apps**, add your apps from **Discovered**, and press **Optimize needed**.

When you finish, select **Disconnect ADB** on the **Device** screen to close the connection and disable Wireless Debugging.

## Results and status

| Status | Meaning |
|---|---|
| speed | The app uses full Ahead-Of-Time compilation. |
| speed-profile | The app compiles only methods seen in runtime profiles. |
| verify / quicken / run-from-apk | The app is not compiled ahead of time yet. |
| Updated since optimization | The app version changed after the last run, so compile it again. |

## Help and project information

- [Detailed user guide](docs/USER_GUIDE.md)
- [Report a problem](https://github.com/spike0en/android-art-optimizer/issues)
- [Build and contribute](docs/CONTRIBUTING.md)
- [Dependency licenses](docs/DEPENDENCIES.md)
- [License and notices](THIRD_PARTY_NOTICES.md)

Licensed under [GPLv3](LICENSE).
Originally created by daermond.
Maintained and extended by Spike (spike0en).
