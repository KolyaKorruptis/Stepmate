<div align="center">
  <img src="images/logo.svg" width="120" alt="Stepmate logo: a blue running shoe">
  <h1>Stepmate</h1>
</div>

<div align="center">

[![GitHub latest ver](https://img.shields.io/github/v/release/KolyaKorruptis/Stepmate.svg?label=latest&labelColor=AF234D&color=EE2447&style=for-the-badge)](https://github.com/KolyaKorruptis/Stepmate/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/KolyaKorruptis/Stepmate/total?label=downloads&logo=GitHub&link=https%3A%2F%2Fgithub.com%2FKolyaKorruptis%2FStepmate%2Freleases&labelColor=AF234D&color=EE2447&style=for-the-badge)](https://github.com/KolyaKorruptis/Stepmate/releases)
[![License](https://img.shields.io/github/license/KolyaKorruptis/Stepmate.svg?labelColor=AF234D&color=EE2447&style=for-the-badge)](LICENSE)

</div>

A simple, private step counter for Android.

Stepmate brings together two step counters, and its name says so: the simplicity of [MotionMate](https://github.com/0xf4b1/motionmate) and the technical improvements of [Stepsy](https://github.com/nvllz/stepsy), such as more reliable sensor handling and optional filtering of steps while cycling or driving. It keeps what makes step counting reliable and leaves out everything else.

## Features

- **Offline**: Stepmate has no internet permission. Your steps never leave your phone.
- **Easy on battery**: counts with the phone's low-power step sensor.
- **Your history at a glance**: a day, a week, a month, a year or all time, as a bar chart and a calendar. Switching between them keeps the date you're looking at, and you can swipe the chart to earlier periods.
- **Over time or by weekday**: a month shows its weeks, a year its months and all time its years, each as a daily average. Or see which weekdays you walk most.
- **Daily goal**: a ring around the step count fills up as you walk, with a soft ripple at every step, and each day is coloured by how close it came to your goal: red, orange and yellow below it, green when you reach it, then turquoise, blue, purple and magenta up to three times your goal.
- **Notification** with today's step count, if you want one.
- **Widgets**: today's step count, or the goal ring, each with an optional transparent background and white or black text.
- **Quick Settings tile** to pause and resume counting.
- **Backups**: automatic daily or weekly backups to a folder of your choice, backups on demand, and CSV export. Stepmate can import its own backups, Stepsy backups and CSV files.
- **Fits your phone**: Material You colours, light and dark theme, and dates and the first day of the week as set on your phone.

## Screenshots

<div align="center">
  <img src="images/1.png" width="31%" alt="A day: the step count inside the goal ring, the week's bars and the calendar" />
  <img src="images/2.png" width="31%" alt="A month: the daily average of each week" />
  <img src="images/3.png" width="31%" alt="A year: the daily average of each month" />
</div>
<div align="center">
  <img src="images/4.png" width="31%" alt="The menu: pause, daily goal, personal details, theme, settings and about" />
  <img src="images/5.png" width="31%" alt="Personal details: height and a step length calculated from it" />
  <img src="images/6.png" width="31%" alt="Backup" />
</div>

## Step filtering

Stepmate uses the [Activity Recognition API](https://developers.google.com/location-context/activity-recognition/) from Google Play Services to filter out steps detected while cycling or riding in a car or bus. It works offline and can be turned off in Settings. On phones without Play Services, Stepmate still counts steps; only the filter is unavailable.

## Requirements

Android 8.0 or newer, on a phone with a step counter sensor.

## Download

Get the APK from the [releases page](https://github.com/KolyaKorruptis/Stepmate/releases), or let Obtainium keep it up to date. If the button doesn't open Obtainium, add `https://github.com/KolyaKorruptis/Stepmate` in Obtainium by hand.

<div align=center>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22io.github.kolyakorruptis.stepmate%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FKolyaKorruptis%2FStepmate%22%2C%22author%22%3A%22KolyaKorruptis%22%2C%22name%22%3A%22Stepmate%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5EStepmate-%5B0-9%5D.%2A%5B.%5Dapk%24%5C%22%2C%5C%22appName%5C%22%3A%5C%22Stepmate%5C%22%2C%5C%22appAuthor%5C%22%3A%5C%22KolyaKorruptis%5C%22%2C%5C%22about%5C%22%3A%5C%22Simple%2C%20private%20step%20counter.%5C%22%7D%22%7D"><img src="images/badge_obtainium.png" alt="Get it on Obtainium" width="31%"></a>
</div>

## Automation

Apps such as Tasker can pause and resume step counting with a broadcast intent:

| Field | Value |
| :---: | :---: |
| Intent type | Broadcast |
| Package | io.github.kolyakorruptis.stepmate |
| Action | io.github.kolyakorruptis.stepmate.action.PAUSE (or RESUME) |

## Building

```sh
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`.

## Credits

Stepmate is a fork of [Stepsy](https://github.com/nvllz/stepsy) by [nvllz](https://github.com/nvllz), which started as a fork of [MotionMate](https://github.com/0xf4b1/motionmate) by [0xf4b1](https://github.com/0xf4b1).

The app icon is the running shoe from [Noto Emoji](https://github.com/googlefonts/noto-emoji) (Apache 2.0). Stepmate also uses [Tabler Icons](https://github.com/tabler/tabler-icons) (MIT) and, for step filtering only, Google Play Services.

## License

[GNU GPL v3.0](LICENSE)
