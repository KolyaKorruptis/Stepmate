<div align="center">
  <h1>StepMate</h1>
</div>

<div align="center">

[![GitHub latest ver](https://img.shields.io/github/v/release/KolyaKorruptis/StepMate.svg?label=latest&labelColor=AF234D&color=EE2447&style=for-the-badge)](https://github.com/KolyaKorruptis/StepMate/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/KolyaKorruptis/StepMate/total?label=downloads&logo=GitHub&link=https%3A%2F%2Fgithub.com%2FKolyaKorruptis%2FStepMate%2Freleases&labelColor=AF234D&color=EE2447&style=for-the-badge)](https://github.com/KolyaKorruptis/StepMate/releases)
[![License](https://img.shields.io/github/license/KolyaKorruptis/StepMate.svg?labelColor=AF234D&color=EE2447&style=for-the-badge)](LICENSE)

</div>

A simple, private step counter for Android.

StepMate brings together two step counters, and its name says so: the simplicity of [MotionMate](https://github.com/0xf4b1/motionmate) and the technical improvements of [Stepsy](https://github.com/nvllz/stepsy), such as more reliable sensor handling and optional filtering of steps while cycling or driving (Activity Recognition API). The goal is to keep what makes step counting reliable and drop the features and UI clutter that don't help with it.

- **Privacy-first**: works completely offline, no internet access in any build
- **Easy on battery**: uses the phone's low-power step sensor
- **Your data stays yours**: backups and export as JSON or CSV

> StepMate is at an early stage. It still contains most of Stepsy's features and UI; the cleanup is in progress.

&nbsp;

## Step filtering

StepMate uses the [Activity Recognition API](https://developers.google.com/location-context/activity-recognition/) from Google Play Services to filter out steps detected while cycling or riding in a car or bus. It works offline and can be turned off in Settings. On phones without Play Services, StepMate still counts steps; only the filter is unavailable.

## Screenshots

<div align="center">
  <img src="images/1.png" width="31%" alt="screenshot_1" />
  <img src="images/2.png" width="31%" alt="screenshot_2" />
  <img src="images/3.png" width="31%" alt="screenshot_3" />
</div>
<div align="center">
  <img src="images/4.png" width="31%" alt="screenshot_4" />
  <img src="images/5.png" width="31%" alt="screenshot_5" />
  <img src="images/6.png" width="31%" alt="screenshot_6" />
</div>
<div align="center">
  <img src="images/7.png" width="31%" alt="screenshot_7" />
  <img src="images/8.png" width="31%" alt="screenshot_8" />
  <img src="images/9.png" width="31%" alt="screenshot_9" />
</div>

## Download

<div align=center>
  <a href='https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/{"id":"io.github.kolyakorruptis.stepmate","url":"https://github.com/KolyaKorruptis/StepMate","author":"KolyaKorruptis","name":"StepMate","additionalSettings":"{\"apkFilterRegEx\":\"^StepMate-[0-9].*[.]apk$\",\"appName\":\"StepMate\",\"appAuthor\":\"KolyaKorruptis\",\"about\":\"Reliable step counter.\"}"}'><img src="images/badge_obtainium.png" alt="Obtainium" width="31%"></a>
</div>

## Custom intents

You can automate StepMate using apps such as Tasker with broadcast intents.

| Field | Value |
| :---: | :---: |
|Intent type| broadcast|
|Package|io.github.kolyakorruptis.stepmate|
|Activity/Action|io.github.kolyakorruptis.stepmate.action.PAUSE (or RESUME)|

## Dependencies

- [Chivo](https://fonts.google.com/specimen/Chivo) – SIL OFL
- [Tabler Icons](https://github.com/tabler/tabler-icons) – MIT
- Google Play Services (used only when step filtering is turned on in Settings)

## Credits

StepMate is a fork of [Stepsy](https://github.com/nvllz/stepsy) by [nvllz](https://github.com/nvllz), which started as a fork of [Motionmate](https://github.com/0xf4b1/motionmate) by [0xf4b1](https://github.com/0xf4b1).
