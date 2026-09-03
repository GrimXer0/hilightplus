# HiLight+

HiLight+ is an open-source, privacy-first controller for the eight-LED rear HiLight array on Pixel 11 series devices.

[![License: MIT](https://img.shields.io/badge/license-MIT-2f81f7.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%2017%20(API%2037)-blue.svg)](https://developer.android.com)
[![Device Support](https://img.shields.io/badge/devices-Pixel%2011%20Pro%20%7C%20XL%20%7C%20Fold-brightgreen.svg)](#supported-devices)

> [!IMPORTANT]
> HiLight+ is designed specifically for Pixel 11 series hardware running Android 17 (API 37). It requires privileged access (Root or Shizuku) to interact with the Android lights service. HiLight+ is not affiliated with or endorsed by Google.

---

## What's New in v2.0

- **Unified Presets Dashboard**: Replaced the previous multi-tab navigation with a streamlined, single-screen dashboard featuring a live LED status hero, quick toggles, and instant preset configuration.
- **Smart Presets**:
  - **Google Recorder**: Breathes red dynamically while recording audio in Google Recorder.
  - **Charging Alert**: Displays battery-percentage color feedback when connected to a charger.
  - **Battery Saver Alert**: Visual warning pulse when Battery Saver turns on.
  - **Alarm Alert**: High-visibility strobe effect when system alarms fire.
- **Bluetooth Device Rules**: Trigger custom LED patterns and colors on connect/disconnect for any Bluetooth device or specific paired accessories (headphones, smartwatch, car audio).
- **Face-Down Detection**: Intelligent sensor gating using accelerometer data—lights only illuminate when the phone is resting face down on a surface.
- **Enhanced Notifications & Contact Rules**: Assign custom lighting rules per app or per contact across messaging apps (WhatsApp, Telegram, Signal, Discord, Google Messages) without needing Android Contacts permissions.
- **Material 3 Interface**: Modern Pixel-inspired design with adaptive icons, Japanese localization, and refined dark theme.

---

## Supported Devices

- Google Pixel 11 Pro
- Google Pixel 11 Pro XL
- Google Pixel 11 Pro Fold

Requires Android 17 (API 37).

---

## Features

### Unified Dashboard & Presets
- Master switch with real-time connection status and LED driver indicator.
- Instant access to built-in presets: Google Recorder, Charging, Battery Saver, and Alarms.
- Live preview cards and color pickers for custom alert configurations.

### Notifications & Per-Contact Rules
- **All Notifications**: Catch-all lighting rule for incoming alerts.
- **Per-App Customization**: Set unique colors, brightness, and animations per installed application.
- **Per-Contact Messaging Alerts**: Differentiate messages from specific people or channels across WhatsApp, Telegram, Signal, Slack, Discord, and Google Messages.
- **Notification Inspector**: Built-in debugging tool to test notification triggers safely without exposing message content.

### Bluetooth Device Automation
- Automatic trigger rules upon connecting to Bluetooth devices.
- Configure rules for any Bluetooth device or choose from paired device lists.

### Face-Down Intelligent Gating
- Restricts LED illumination to when the device is resting face-down.
- Integrated gravity and accelerometer hysteresis prevents false triggers while handling the phone.
### Privacy by Design
- **Completely Offline**: Zero internet permissions (`android.permission.INTERNET` is neither requested nor used).
- **No Analytics / No Telemetry**: No trackers, ads, accounts, or background data collection.
- **Zero Content Storage**: Message bodies, notification text, audio, and camera feeds are never stored, inspected, or logged.

---

## Privileged Access Setup

Because Android limits raw LED array control to system-level services, HiLight+ requires privileged access via one of the following methods:

### 1. Root (Magisk / KernelSU / APatch) - Recommended for rooted devices
- Open HiLight+ and turn the master toggle on.
- Grant the one-time Superuser prompt from your root manager.
- No computer or additional configuration required.

### 2. Shizuku - Recommended for unrooted devices
1. Install [Shizuku](https://shizuku.rikka.app/) (v12 or newer).
2. Start Shizuku using Wireless debugging.
3. Open HiLight+ -> tap Settings (gear icon in the top app bar).
4. Tap Request access and approve Shizuku permissions.
5. Re-open HiLight+ after a reboot once Shizuku is started.

---

## Installation

1. Download the latest release APK (`com.grimxero.hilightplus`).
2. Install via ADB or your preferred package manager:
```bash
adb install -r HiLightPlus-v2.0.apk
```
3. Grant **Notification Access** when prompted to enable notification and per-contact alerts.
4. (Optional) Grant **Bluetooth permission** to enable Bluetooth connection alerts.

---

## Building from Source

### Prerequisites
- JDK 17 or JDK 21
- Android SDK Platform 37 (Android 17)
- Android Studio or Gradle CLI

### Build Commands
Clone the repository and build using the Gradle wrapper:

```bash
# Clone the repository
git clone https://github.com/GrimXer0/hilightplus.git
cd hilightplus

# Run unit tests
./gradlew testDebugUnitTest

# Assemble Debug APK
./gradlew :app:assembleDebug
```

The output APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Localization

HiLight+ includes full language support for:
- English (en-US)
- Japanese (ja-JP)

Per-app language preferences can be changed directly in **Android Settings -> System -> Languages -> App Languages -> HiLight+**.

---

## Contributing

Issues and pull requests are welcome. When filing hardware reports, please include:
- Pixel model & Android build version
- Transport method (Root or Shizuku)
- Steps to reproduce
- Output of **Copy LED diagnostics** (from Settings)

Please review [CONTRIBUTING.md](CONTRIBUTING.md) and our [Security Policy](SECURITY.md).

---

## License

This project is licensed under the [MIT License](LICENSE).

Based on the original [HiLight Studio](https://github.com/DhananjayBhosale/hilight-studio) project by Dhananjay Bhosale.
