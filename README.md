# FocusLock (Android)

A lightweight, local-only, ad-free focus and app-blocking utility built with **Kotlin** and **Jetpack Compose**.

## Features
- **Allowlist-first blocking:** Blocks everything (social media, browsers, Play Store, Settings) except Phone, Messages, and selected apps.
- **Custom timer:** Defaults to 10 minutes with a slider (1–120 min) and quick presets.
- **Reboot persistence:** Saves the lock end timestamp locally and resumes automatically via `BOOT_COMPLETED`.
- **Zero backend / privacy-first:** Runs 100% on-device with no analytics, ads, or internet access.

## Permissions Required
- `PACKAGE_USAGE_STATS` (Usage Access)
- `SYSTEM_ALERT_WINDOW` (Display over other apps)
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`
- `RECEIVE_BOOT_COMPLETED`