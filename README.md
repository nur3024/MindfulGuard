# MindfulGuard

An Android app that pauses distracting apps when you open them, asks whether you meant to, and tells you when the time you chose is up.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)

## Features

- **Pause before opening.** Choose which apps to guard. Opening one shows a pause screen first.
- **Intentional sessions.** Pick 1 to 120 minutes, then use the app without interruption.
- **Time's up reminder.** When the session ends and you are still in the app, MindfulGuard offers to step back or add a few minutes.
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
| `AppGuardAccessibilityService` | Notices when a guarded app opens and holds one delayed callback for the end of the current session |
| `InterceptionActivity` | Shows the pause, time selection and time's up screens |
| `SettingsRepository` | Stores guarded apps, sessions, shortcuts and theme in Preferences DataStore |
| `MainActivity` | Hosts the settings and theme screens |

If the phone is locked when a session ends, the check runs again after unlock. In split screen or picture-in-picture, the app may misjudge which app is in use.

Built with Kotlin, Jetpack Compose and Material 3.

## Contributing

Issues and pull requests are welcome. For bugs, please include your phone model and Android version.

## License

[MIT](LICENSE)
