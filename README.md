![FocusLock App Icon](docs/images/app_icon.png)

# FocusLock (Android)

A lightweight, local-only, ad-free focus and app-blocking utility built with **Kotlin** and **Jetpack Compose**.

## Screenshots

| Focus Timer (Ready) | Permission Setup | Active Lock Overlay |
| :---: | :---: | :---: |
| ![Focus Timer Screen](docs/images/screen_ready.png) | ![Permission Setup Screen](docs/images/screen_setup.png) | ![Active Lock Overlay](docs/images/screen_overlay.png) |

## Features

- **Allowlist-first blocking:** Blocks everything (social media, browsers, Play Store, Settings) except Phone, Messages, WhatsApp, and Gemini.
- **Custom circular focus dial:** Defaults to 30 minutes with a 1–120 min slider, `-5` / `+5` precision controls, quick presets (`10m`, `15m`, `30m`, `1h`, `90m`), and live unlock-time display.
- **Reboot persistence:** Saves the lock end timestamp locally and resumes automatically via `BOOT_COMPLETED`.
- **Zero backend / privacy-first:** Runs 100% on-device with no analytics, ads, or internet access.

## Permissions Required

- `PACKAGE_USAGE_STATS` (Usage Access)
- `SYSTEM_ALERT_WINDOW` (Display over other apps)
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`
- `POST_NOTIFICATIONS`
- `RECEIVE_BOOT_COMPLETED`
