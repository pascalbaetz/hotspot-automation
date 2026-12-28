<img src="docs/assets/hotspot-logo.svg" alt="" width="96" align="right">

# Hotspot Automation

[![CI](https://github.com/pascalbaetz/hotspot-automation/actions/workflows/ci.yml/badge.svg)](https://github.com/pascalbaetz/hotspot-automation/actions/workflows/ci.yml)

An Android app that turns the phone's Wi-Fi hotspot on while a chosen Bluetooth device is connected, for example your car, and off again afterwards. It also works while the phone is locked in your pocket.

The app leaves a hotspot alone that it did not turn on itself, and once you turn the hotspot off yourself, it leaves it alone until the next Session. The exact rules are in the [glossary](GLOSSARY.md), the full specification is [issue #1](https://github.com/pascalbaetz/hotspot-automation/issues/1).

## Features

- **Automatic hotspot:** turns on when your Trigger Device connects, and off 30 seconds after it disconnects.
- **Leaves you in control:** the app only turns off a hotspot that it turned on itself, and you can pause the Automation at any time.
- **Test:** checks whether switching the hotspot still works, for example after an Android update.
- **Session History:** shows when each Session ran and whether the hotspot could be switched, with filters.
- **Reminders:** for things to do every week, every 2 months, every year and so on, such as charging the car to 100%. They notify you when you get in, when you get out or at a set time, in the last days of that time.
- **Notifications:** tell you when the hotspot was switched and when that failed.
- **English and German**, with a light and a dark theme.

<p>
  <img src="docs/assets/screenshot-start.png" alt="The Start page during a Session, with the Trigger Device, the last Session and the switch for the Automation" width="260">
  &nbsp;
  <img src="docs/assets/screenshot-reminders.png" alt="The Reminders page with two open and two done Reminders" width="260">
</p>

## Before you install

- **Android 16 or newer.** The app has only been tested on a Pixel 10 Pro with Android 17. It switches the hotspot by tapping the tile in Quick Settings, so it depends on how the phone's maker built Quick Settings and may not work on other phones.
- **The screen turns on briefly** each time the app switches the hotspot, and Quick Settings opens for a few seconds.
- **The hotspot tile works on the lock screen.** The app needs that, so anyone holding your locked phone can switch the hotspot too.

Why it works this way, and what else follows from it, is in [ADR 0001](docs/adr/0001-toggle-hotspot-through-accessibility.md).

## Install

1. Download `hotspot-automation-vX.Y.Z.apk` from the [latest GitHub-Release](https://github.com/pascalbaetz/hotspot-automation/releases/latest) and install it. To get updates automatically, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium) instead.

   Every GitHub-Release is signed with the same certificate. Its SHA-256 fingerprint is

   ```
   F8:C1:8A:15:76:3A:91:AE:6A:F4:C3:DD:50:05:3D:68:FA:5C:5E:5B:66:7F:AB:14:06:6E:19:51:31:CE:CA:19
   ```

   Google Play Protect may block the installation with "App blocked to protect your device", because the app asks for an accessibility service. To install it anyway, turn off *Scan apps with Play Protect* in the Play Store (profile picture → Play Protect → settings), install the APK, and turn it back on.

2. Open the app. It lists what is still missing and takes you to the right settings. Because the app does not come from an app store, Android may grey out its accessibility service until you allow restricted settings; the app explains how.

The app is not on Google Play, which restricts accessibility services to approved uses.

## Privacy

The app has no internet permission. Nothing leaves the phone, except in Android's own backup. The app stores your Sessions with their start and end times, and your Reminders with the dates you last did them. Both can end up in that backup.

## Development

Build with `./gradlew assembleDebug`. The checks to run before committing are in [AGENTS.md](AGENTS.md). Domain language is in [GLOSSARY.md](GLOSSARY.md), architecture decisions are in [docs/adr](docs/adr).

To publish a GitHub-Release, push a tag `vX.Y.Z` on `main`. The [workflow](.github/workflows/github-release.yml) builds and signs the APK and creates a draft. Install the APK from the draft on a phone, check that the hotspot still switches, then publish the draft.

## License

[MIT](LICENSE). The search, dropdown, arrow, plus, delete and navigation bar icons are [Material Symbols](https://github.com/google/material-design-icons) (Apache License 2.0). The files in [docs/agents](docs/agents) are based on [mattpocock/skills](https://github.com/mattpocock/skills) (MIT).
