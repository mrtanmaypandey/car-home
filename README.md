# Car Home

A free, fast home screen for aftermarket Android car displays. It is under 1 MB and made for slow displays with little memory. No ads, no accounts, no tracking.

**Website: [carhome.bytanmay.com](https://carhome.bytanmay.com)**, with step-by-step setup, a check for your display, and tips for making a slow one faster.

![Car Home](fastlane/metadata/android/en-US/images/phoneScreenshots/1-home.png)

- Fuel left, consumption and monthly cost, with the optional Fuel Log app
- Speed while driving, with an optional warning above a limit you choose
- One tap to your maps app, Work and Home
- An optional Android Auto button, with the separate app Open Headunit
- One music panel that controls whichever app is playing, and a big Mute button
- Air quality and weather, with alerts for fog, rain, snow, ice and storms
- Four buttons you can point at any app: hold one to change it
- Your car's shape and colour, or your own picture
- Light by day and dark by night
- An optional welcome message when the car starts

Car Home works by itself. If you also want fuel figures on it, install **[Fuel Log](https://github.com/mrtanmaypandey/fuel-log)**, a separate app. Without it, Car Home shows a clock and the distance you have driven.

| Without Fuel Log | Upright displays |
|---|---|
| ![Without Fuel Log](fastlane/metadata/android/en-US/images/phoneScreenshots/5-no-fuel-log.png) | ![Upright](fastlane/metadata/android/en-US/images/phoneScreenshots/6-upright.png) |

Pictures are drawn from the app's own code with sample data.

## Video

[![Play the video: My Car Screen Was Terrible. Here's How I Fixed It](https://i.ytimg.com/vi/Q1OTPQ7tX4A/maxresdefault.jpg)](https://www.youtube.com/watch?v=Q1OTPQ7tX4A)

▶ **[Watch on YouTube](https://www.youtube.com/watch?v=Q1OTPQ7tX4A)** (17 minutes, in Hindi). It shows the version made for one car, so yours will look a little different.

Jump to: [the developer options password](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=193s), [wireless debugging with Termux](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=279s), [removing the old home screen](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=312s), [Car Home in the car](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=553s).

## Install

You need a car display that runs Android 8.0 or newer. The layout adjusts to wide and upright screens of any size.
Do this while parked. The [setup guide](https://carhome.bytanmay.com/setup) shows every way to install it, including USB, phone and computer. In short:

1. On the display, download the `.apk` file from [Releases](https://github.com/mrtanmaypandey/car-home/releases/latest), or copy it to a USB stick.
2. Open the file and allow installing from that source when asked.
3. Open Car Home. Its **Settings** page shows what to allow: location, song names, and using it as the home screen.

### Update

From version 1.1.0, open **Settings** in Car Home and tap **Update Car Home**. If there is a newer version, Car Home downloads it from this project's releases and Android asks you to confirm. Your settings stay. The first time, Android also asks you to allow Car Home to install apps.

Version 1.0.1 has no such button, so install the newest file over it once, as above.

### Android Auto

Car Home doesn't contain Android Auto. It can put a button for it next to Map, which is off until you switch it on, and bring up your phone's maps, music and calls when the phone connects. The work is done by [Open Headunit](https://github.com/andreknieriem/open-headunit), a separate free app by André Rinas (AGPL-3.0). You need an Android phone.

In Car Home's Settings, open **Android Auto** and tap **Install**. Car Home downloads Open Headunit 4.2.2 (23 MB) from its author's GitHub page and checks that it is exactly that file. Android then asks you before it installs. If your display already has an app for this, such as ZLink or AutoKit, choose **Use another app** instead. The [step-by-step page](https://carhome.bytanmay.com/android-auto) covers the first connection.

Open Headunit has its own settings, where you can also check for newer versions of it.

### If something doesn't work

- **"Song names" can't be switched on (Android 13 or newer):** open the display's Settings, then Apps, Car Home, the three-dot menu, and **Allow restricted settings**. Then try again.
- **The display has no page for notification access:** connect a computer with adb and run
  `adb shell cmd notification allow_listener carhome.launcher/app.carhome.launcher.MediaAccess`
- **The old home screen keeps coming back:** some displays hide the choice. Try Settings, Apps, Default apps, Home app. With adb:
  `adb shell cmd package set-home-activity carhome.launcher/app.carhome.launcher.HomeActivity`
- **Fuel figures don't show:** get Fuel Log from [its own project](https://github.com/mrtanmaypandey/fuel-log). Car Home can't read a copy from anywhere else.
- **Mute doesn't stop the FM radio or AUX:** on many displays those don't go through Android, so no app can mute them. Android Auto also keeps playing on displays that don't let apps change the volume.
- **The play sign is wrong during Android Auto:** in Open Headunit's settings, switch on **AA now playing on media session**. It also brings song names.
- **Go back to the old home screen:** uninstall Car Home.
- **Something else:** open an [issue](https://github.com/mrtanmaypandey/car-home/issues) with your display's Android version and screen size.

## Privacy

Everything stays on the display, except that your position, rounded to about 1 km, is sent to Open-Meteo to get the weather. Car Home contacts GitHub only when you tap **Update Car Home**, or **Install** for Open Headunit. See [PRIVACY.md](PRIVACY.md).

## Build it yourself

You need the Android SDK (platform 36) and JDK 21.

- `./build.sh` makes a test version without Gradle, and `./gradlew assembleRelease` an unsigned release.
- `./test.sh` checks the rules.
- `./preview.sh` draws the screen at 15 display sizes without a device.

To show figures from Fuel Log in your own build, sign both apps with the same key.

## Credits

Weather and air quality data by [Open-Meteo.com](https://open-meteo.com/), licence CC BY 4.0.

Android Auto is shown by [Open Headunit](https://github.com/andreknieriem/open-headunit) by André Rinas, licence AGPL-3.0, a separate app whose code is not part of Car Home. Android Auto is a trademark of Google LLC. Car Home and Open Headunit are not made, approved or supported by Google.

Speed and distance come from GPS and fuel figures are estimates. Trust your car's own instruments, and don't use the display while driving.

## ☕ Support the Developer

If you find Car Home helpful, consider supporting its continued development:

[![Buy Me A Tea](https://img.shields.io/badge/Support-Buy%20Me%20A%20Tea-ffd500?style=for-the-badge&logoColor=black)](https://buymeatea.in/bytanmay)

## Licence

[MIT](LICENSE)
