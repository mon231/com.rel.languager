# Languager - Language Spoofing Xposed Module

## Overview
Languager is an Xposed module that allows you to change the language of Android applications, without changing your system language. This is particularly useful against apps that enforce system language settings or buggy apps that fail to show the selected language from app's settings.

## Features
- **Global language**: pick one language once and it is applied to every hooked app — no per-app configuration required
- **Per-app overrides**: any app can still override the global language, or be reset to follow it
- **Instant application**: settings are stored in framework-managed remote preferences and pushed to running processes over binder, so changes take effect without restarting the target app or the device
- **Comprehensive Language Support**: every locale available on the device is selectable
- **User-Friendly Interface**: app search, a global-language card and an override list
- **Efficient Hooking Mechanism**: hooks all locale-related methods to ensure complete language spoofing

## Technical Details
- **Modern Xposed API**: built against the [libxposed](https://github.com/libxposed/api) API
  (`io.github.libxposed:api:102`, `targetApiVersion=102`). The legacy `de.robv.android.xposed`
  API is no longer used.
- **Module entry**: declared in `META-INF/xposed/java_init.list` (class extending
  `io.github.libxposed.api.XposedModule`) with module metadata in
  `META-INF/xposed/module.prop`.
- **Language spoofing mechanism** — the following are intercepted with the modern
  `XposedInterface.hook(Executable)` API and return the forced locale while active:
  - `Locale.getDefault()` and `Locale.getDefault(Category)`
  - `Configuration.getLocales()` / `setLocales()` (API 24+) and the `Configuration.locale` field
  - `Resources.getConfiguration()`, `Resources.updateConfiguration()`, `Resources.getSystem()`
  - `Configuration` constructors and `setLocale()`
  - `LocaleList.getDefault()` / `getAdjustedDefault()`
- **Configuration storage**: framework-managed **remote preferences**
  (`XposedInterface.getRemotePreferences` in hooked processes, `XposedService` in the module app)
  replace the old world-readable `XSharedPreferences`/`MODE_WORLD_READABLE` mechanism, including
  its `chmod` workaround. The hooked side is read-only and receives live updates.

## Requirements
- An Xposed-compatible framework implementing the modern libxposed API (recent LSPosed builds)
- Android 8.0+ (API 26+)

## Installation
1. Install the Languager APK
2. Enable the module in LSPosed Manager and select the apps it should hook (the module scope)
3. Open Languager, choose a global language and, optionally, per-app overrides
4. No reboot is required — changes propagate to already running apps automatically

## Usage
1. Open the Languager app
2. Tap the **Global language** card and pick a language (or *System Default*); every app without
   an override follows it immediately
3. Optionally tap any app in the list to give it a specific language; choosing
   *Follow global language* removes its override
4. Use the search bar to filter apps

## Supported Languages
All languages available on the system are supported by Languager. Note that Languager only spoofs
the system locale; it does not translate app strings. Some split-APK apps ship only the system
language — for those, temporarily switch the system language and reinstall the app so the needed
language resources are downloaded.

## Building from Source

### Prerequisites
- JDK 17+
- Android SDK with platform 37 (the libxposed libraries require `compileSdk 37`)
- Gradle 9.5+ (the wrapper downloads it automatically)

### Build
```
./gradlew assembleDebug
```
The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Release artifacts used by CI:
```
./gradlew assembleRelease bundleRelease
```

## Troubleshooting
- **"Module is not enabled" dialog**: the module app cannot reach the Xposed framework service.
  Enable the module in LSPosed Manager, make sure at least one app is selected in its scope, then
  reopen Languager.
- **Language not changing**: confirm the target app is inside the module scope. Preference changes
  are delivered live, but an app that already rendered its UI may need to recreate its activity to
  re-read resources.

## Acknowledgements
- [libxposed API](https://github.com/libxposed/api) and [libxposed service](https://github.com/libxposed/service)
- [LSPosed Framework](https://github.com/LSPosed/LSPosed)
