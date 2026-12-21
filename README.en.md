# EAB – Tachograph and rest time

[Norsk](README.md) · **English**

Free, open source Android app that helps truck drivers keep track of **driving and rest times** under EU Regulation 561/2006 and **working time** under the Norwegian regulation on working time for drivers (FATS).

- No ads, no tracking and no account.
- All data is stored only on the phone.
- Available in English and Norwegian. More languages are welcome (see [Translating](#translating)).
- Licensed under GNU GPL v3.

> **Note:** The app is an aid. It does not replace the tachograph in the vehicle, and the tachograph and the regulations always apply.

Website: [eabapp.no/en](https://eabapp.no/en/)

## About the name

EAB are the initials of Evald Atle Bekkenes, who worked for many years in the transport industry, from Norske Godslinjer to Bring. The app is made in his memory.

## What it does

The driver records activity with the buttons **Driving**, **Work**, **Available** and **Break / rest**. The app does not read the driver card.

Optionally, **Automatic with GPS** can be turned on under Settings. The app then switches to Driving when the vehicle has been moving at more than about 10 km/h for a short while, and when the vehicle has been stationary for 3 minutes it asks whether you are working or on a break (the answer applies from when the vehicle stopped). The app does not guess. The buttons always take priority: if you choose break or rest while the vehicle is moving, for example on a ferry, the app does not switch back until the vehicle has stopped. Only the speed is used; the location is not stored and never leaves the phone.

### Tabs

- **Overview** – activity buttons, countdown to the next required break (4h 30m driving or 6h work), driving time, working time (FATS), breaks and rest, and infringements in the last 28 days with Article 12 notes.
- **Log** – 00–24 timeline for the selected day, events (can be adjusted or deleted) and a 28-day history.
- **Rules** – a searchable summary of the regulations and which rules version the app uses.
- **Settings** – company, driver, images, advance alerts 30 and 15 min before the limits, Automatic with GPS, FATS on/off (for drivers who do not work in Norway), and language.

### Which rules

- **EU 561/2006** (driving times, breaks, daily and weekly rest) applies in the whole EU/EEA. Infringements are graded MI, SI, VSI or MSI under Commission Regulation (EU) 2016/403.
- **FATS** is the Norwegian working time regulation for road transport and applies to work done in Norway. Drivers who do not work in Norway can turn it off under Settings.

## Permissions

| Permission | Why |
|---|---|
| Notifications | Advance alert before a break, and the question when stopped if GPS automation is on |
| Alarms and reminders | So alerts arrive on the minute (optional) |
| Location (only when GPS automation is on) | To read the speed. Not stored |
| Foreground service | Keeps GPS automation running while the screen is off |
| Internet (GitHub version only) | Check for a new version on GitHub. No data is sent |

The internet is only used for the update check: the app fetches `versjon.json` from the `utvikling` release on GitHub. If there is a newer version, “Update” opens the APK download in the browser, and Android installs it from there. The check can be turned off under Settings.

The app has two flavours: `github` (with the update check) and `fdroid` (no update check and no internet access). F-Droid builds the `fdroid` flavour.

## Translating

All text in the app is in Android string resources:

- `app/src/main/res/values/strings.xml` – English (the default, used when the phone's language is not translated)
- `app/src/main/res/values-nb/strings.xml` – Norwegian Bokmål

To add a language:

1. Copy `values/strings.xml` to `values-xx/strings.xml`, where `xx` is the language code (for example `pl` for Polish, `lt` for Lithuanian, `sv` for Swedish).
2. Translate the text between the tags. Keep placeholders such as `%1$s` and `%1$d` as they are.
3. Add the language to `Sprak.Stottede` in `app/src/main/java/io/github/bekkenes/eab/sprak/Sprak.kt`, and its name in its own language to both `strings.xml` files.
4. Open a pull request, or send the file in an [issue](https://github.com/Bekkenes/eab-fartsskriver/issues).

The rules texts are legal summaries, so please be precise. If you are unsure, write a note in the pull request.

## Building

Requires JDK 17 and the Android SDK (easiest via Android Studio).

```sh
./gradlew assembleGithubDebug
```

The APK ends up in `app/build/outputs/apk/github/debug/`.

## Technology

Kotlin, Jetpack Compose and Material 3. The rules engine is a pure Kotlin module in `regelmotor/` with its own tests. Code, comments and internal docs are in Norwegian.

## License

Copyright © 2026 Thomas Bekkenes and contributors.

This program is free software: you can redistribute it and/or modify it under the terms of the [GNU General Public License version 3](LICENSE).
