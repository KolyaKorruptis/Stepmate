<div align="center">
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
- **Your history at a glance**: today, this week, this month, the last 7 or 30 days, or a whole year, as a bar chart and a calendar.
- **Daily goal**: each day is coloured by how close it came to your goal, from red to orange, yellow, green and blue.
- **Notification** with today's step count, if you want one.
- **Widgets**: today's step count, or a ring showing progress towards your goal.
- **Quick Settings tile** to pause and resume counting.
- **Backups**: automatic daily or weekly backups to a folder of your choice, backups on demand, and CSV export. Stepmate can import its own backups, Stepsy backups and CSV files.
- **Fits your phone**: Material You colours, light and dark theme, and dates and the first day of the week as set on your phone.

## Screenshots

<div align="center">
  <img src="images/1.png" width="31%" alt="The last 7 days: total steps, a bar chart and the calendar" />
  <img src="images/2.png" width="31%" alt="This week" />
  <img src="images/3.png" width="31%" alt="This month with daily averages" />
</div>
<div align="center">
  <img src="images/4.png" width="31%" alt="Daily goal" />
  <img src="images/5.png" width="31%" alt="Settings" />
  <img src="images/6.png" width="31%" alt="Backup" />
</div>

## Step filtering

Stepmate uses the [Activity Recognition API](https://developers.google.com/location-context/activity-recognition/) from Google Play Services to filter out steps detected while cycling or riding in a car or bus. It works offline and can be turned off in Settings. On phones without Play Services, Stepmate still counts steps; only the filter is unavailable.

## Requirements

Android 8.0 or newer, on a phone with a step counter sensor.

## Download

Get the APK from the [releases page](https://github.com/KolyaKorruptis/Stepmate/releases), or let Obtainium keep it up to date:

<div align=center>
  <a href='https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/{"id":"io.github.kolyakorruptis.stepmate","url":"https://github.com/KolyaKorruptis/Stepmate","author":"KolyaKorruptis","name":"Stepmate","additionalSettings":"{\"apkFilterRegEx\":\"^Stepmate-[0-9].*[.]apk$\",\"appName\":\"Stepmate\",\"appAuthor\":\"KolyaKorruptis\",\"about\":\"Simple, private step counter.\"}"}'><img src="images/badge_obtainium.png" alt="Get it on Obtainium" width="31%"></a>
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

It uses [Tabler Icons](https://github.com/tabler/tabler-icons) (MIT) and, for step filtering only, Google Play Services.

## License

[GNU GPL v3.0](LICENSE)
