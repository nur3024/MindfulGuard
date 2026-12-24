# MindfulGuard

An Android app that pauses distracting apps when you open them and asks whether you meant to.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)

## Features

- **Pause before opening.** Choose which apps to guard. Opening one shows a pause screen first.
- **Intentional sessions.** Pick 1 to 120 minutes, then use the app without interruption.
- **Better alternatives.** Jump from the pause screen to your calendar, reminders or a priority note.
- **Themes.** Change the popup's background, font, card style and entrance animation.
- **Light on battery.** There is no polling and no foreground service.

## Privacy

Your choices stay on the device, and the app does not request internet access. The accessibility service uses window-change events to see which app and screen is open. It is configured without access to window content, so it cannot read what is on your screen.

## Build and install

You need JDK 17 and the Android SDK (platform 35). Open the folder in Android Studio, or connect a phone with USB debugging on and run:

```bash
git clone https://github.com/nur3024/MindfulGuard.git
cd MindfulGuard
./gradlew installDebug
```

On the command line, set `ANDROID_HOME` to your SDK folder first.

## Turn on the guard

1. Open **Settings → Accessibility**.
2. Open **Downloaded apps** (**Installed apps** on Samsung).
3. Tap **MindfulGuard App Guard** and turn it on.

If Android shows **Restricted setting**, open the app's info page, tap **⋮ → Allow restricted settings**, and try again. Menu names vary by phone.

## How it works

| Part | Role |
| --- | --- |
| `AppGuardAccessibilityService` | Notices when a guarded app opens |
| `InterceptionActivity` | Shows the pause and time selection screens |
| `SettingsRepository` | Stores guarded apps, sessions, shortcuts and theme in Preferences DataStore |
| `MainActivity` | Hosts the settings and theme screens |

Known issue: when a session ends while you are still in the app, no reminder appears until you switch windows. Fixed in v1.2.

Built with Kotlin, Jetpack Compose and Material 3.

## Contributing

Issues and pull requests are welcome. For bugs, please include your phone model and Android version.

## License

[MIT](LICENSE)
