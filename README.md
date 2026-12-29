<div align="center">
<a href="https://carhome.bytanmay.com"><img src="docs/banner.jpg" alt="Car Home: a light home screen for slow car displays. Free, with no ads and no accounts" width="100%"></a>
<br><br>
<a href="https://carhome.bytanmay.com/download"><img src="docs/button-download.png" height="56" alt="Download the newest version of Car Home"></a>
<a href="https://carhome.bytanmay.com/setup"><img src="docs/button-setup.png" height="56" alt="Open the setup guide"></a>
<br><br>
<a href="https://github.com/mrtanmaypandey/car-home/releases"><img src="https://img.shields.io/github/downloads/mrtanmaypandey/car-home/total?color=c0222d&labelColor=1a1415&label=downloads" alt="Total downloads"></a>
<a href="https://github.com/mrtanmaypandey/car-home/releases/latest"><img src="https://img.shields.io/github/v/release/mrtanmaypandey/car-home?color=c0222d&labelColor=1a1415&label=version" alt="Newest version"></a>
<img src="https://img.shields.io/badge/Android-5.0%2B-c0222d?labelColor=1a1415&logo=android&logoColor=white" alt="Android 5.0 or newer">
<img src="https://img.shields.io/badge/price-free-c0222d?labelColor=1a1415" alt="Free">
</div>

Car Home is a free home screen for aftermarket Android car displays. I made it because the one on my second-hand display was slow. It is under 1 MB, works on displays with little memory, and has no ads, accounts or tracking. If you don't like it, uninstall it and your old home screen comes back.

<table>
<tr><td width="50%" align="center"><img src="docs/before.webp" alt="The home screen the display came with: a clock, a record player and a car on a road"><br><b>Before:</b> as my display came</td><td width="50%" align="center"><img src="docs/after.webp" alt="Car Home: fuel gauge around a car, maps, music, weather, Mute and six buttons"><br><b>After:</b> with Car Home</td></tr>
</table>

**On this page:** [Features](#features) | [Video](#video) | [Install](#install) | [AI assistant install](#or-let-an-ai-assistant-install-it) | [Fixes](#if-something-doesnt-work) | [Privacy](#privacy) | [Support](#-support-the-developer)

## Features

<table>
<tr><td width="50%"><img src="docs/driving.webp" alt="Car Home while driving: the speed takes the car's place in the gauge"></td><td width="50%"><h3>Your speed when you drive</h3>The car slides away and your speed takes its place. Set a limit if you like, and the number turns red above it.</td></tr>
<tr><td width="50%"><h3>Engine data</h3>Engine temperature, battery, fuel use and fault codes, if you add a small OBD-II plug. <a href="#engine-data">What you need</a>.</td><td width="50%"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7-engine-data.png" alt="The Engine data page"></td></tr>
</table>

| | |
|---|---|
| **Maps** | One tap to your maps app, Work and Home |
| **Music** | One panel that controls whichever app is playing, and a big Mute button |
| **Weather** | Air quality and weather, with alerts for fog, rain, snow, ice and storms |
| **Android Auto** | A button for it if you want one, using the separate app [Open Headunit](#android-auto) |
| **Your buttons** | Four buttons for the apps you choose. Hold one to change it |
| **Your car** | Its shape and colour, or your own picture. A plain background is removed |
| **Day and night** | Light by day and dark by night |
| **Start-up screen** | Each time the car starts, your car drives in, the dots light up and it all moves into place. Tap to skip it, or switch it off in Settings |
| **Welcome voice** | Optional, each time the car starts: the recorded one, your display's own voice, or your own recording |
| **Free apps** | A page that installs and updates [a few apps](#recommended-apps) for videos, music and file sharing |
| **Fuel** | Fuel left, mileage and monthly cost, if you also install my other app, **[Fuel Log](https://github.com/mrtanmaypandey/fuel-log)** |

Without Fuel Log, Car Home shows a clock and the distance you have driven. The layout adjusts to wide and upright screens:

| Without Fuel Log | Upright displays |
|---|---|
| ![Without Fuel Log](fastlane/metadata/android/en-US/images/phoneScreenshots/5-no-fuel-log.png) | ![Upright](fastlane/metadata/android/en-US/images/phoneScreenshots/6-upright.png) |

The app's own code drew the pictures of Car Home, with sample data.

## Video

[![Play the video: My Car Screen Was Terrible. Here's How I Fixed It](https://i.ytimg.com/vi/Q1OTPQ7tX4A/maxresdefault.jpg)](https://www.youtube.com/watch?v=Q1OTPQ7tX4A)

▶ **[Watch on YouTube](https://www.youtube.com/watch?v=Q1OTPQ7tX4A)** (17 minutes, in Hindi). It shows the version I made for my own car, so yours will look a little different.

Jump to: [the developer options password](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=193s), [wireless debugging with Termux](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=279s), [removing the old home screen](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=312s), [Car Home in the car](https://www.youtube.com/watch?v=Q1OTPQ7tX4A&t=553s).

## Install

You need a car display that runs Android 5.0 or newer. The layout adjusts to wide and upright screens of any size.
Do this while parked. These are the basic steps. The [setup guide](https://carhome.bytanmay.com/setup) also covers USB, phone and computer.

1. On the display, open **carhome.bytanmay.com/download** in the browser. It downloads the newest version. You can also get the file from [Releases](https://github.com/mrtanmaypandey/car-home/releases/latest) and copy it to a USB stick.
2. Open the file and allow installing from that source when asked.
3. Open Car Home. The **Set up Car Home** page opens by itself.
4. Follow its five steps, starting with the home screen. Each one gets a tick when it is done, and you can skip any of them. The page stays in Settings.

### Or let an AI assistant install it

You need a Mac, Windows or Linux computer and an AI assistant that can run commands on it, such as Claude Code, Codex, Gemini CLI or Cursor. Paste this:

```
Install Car Home on my car display. Read https://raw.githubusercontent.com/mrtanmaypandey/car-home/main/AI-INSTALL.md and follow it one step at a time. Ask me before each change.
```

It gets the computer ready, notes your original home screen, installs Car Home and checks the result. You park the car, turn on USB debugging on the display and answer its questions. You can read [the guide it follows](AI-INSTALL.md) first.

To go back, open the assistant in the same folder and ask it to bring back the original home screen:

```
Bring back the original home screen on my car display. Read https://raw.githubusercontent.com/mrtanmaypandey/car-home/main/AI-INSTALL.md and follow the part "Going back".
```

### Update

From version 1.1.0, open **Settings** in Car Home and tap **Update Car Home**. If there is a newer version, Car Home downloads it from this project's releases and Android asks you to confirm. Your settings stay. The first time, Android also asks you to allow Car Home to install apps.

Version 1.0.1 doesn't have this button. Install the newest file over it once, as above.

### Android Auto

Car Home can show an Android Auto button next to Map and bring up your phone's maps, music and calls when the phone connects. The button is off until you switch it on. Car Home doesn't contain Android Auto itself. That part comes from [Open Headunit](https://github.com/andreknieriem/open-headunit), a separate free app by André Rinas (AGPL-3.0). You need an Android phone.

In Car Home's Settings, open **Android Auto** and tap **Install**. Car Home downloads Open Headunit 4.2.3 (23 MB) from its author's GitHub page and checks that it is exactly that file. Android then asks you before it installs. If your display already has an app for this, such as ZLink or AutoKit, choose **Use another app** instead. The [step-by-step page](https://carhome.bytanmay.com/android-auto) covers the first connection.

If you have an older Open Headunit, the same page shows **Update**. Version 4.2.3 fixes a wireless connection that dropped after a second. Open Headunit can also look for newer versions in its own settings.

### Recommended apps

In Settings, open **Recommended apps**. Tap **Install** and Car Home downloads the app's newest version from its maker's own GitHub page. Android then asks you before it installs. When there is a newer version of one you have, the button changes to **Update**.

| App | For | Licence |
|---|---|---|
| [NewPipe](https://github.com/TeamNewPipe/NewPipe) | Online videos, for when you are parked | GPL-3.0 |
| [Metrolist](https://github.com/MetrolistGroup/Metrolist) | Online music | GPL-3.0 |
| [Auxio](https://github.com/OxygenCobalt/Auxio) | Music saved on the display | GPL-3.0 |
| [LocalSend](https://github.com/localsend/localsend) | Files from your phone over Wi-Fi | Apache-2.0 |

These are separate apps by other people, and Car Home contains none of their code. NewPipe and Metrolist are not made by YouTube and may break its terms, so decide for yourself.

If you got one of them from another store, such as F-Droid, Android may refuse the update. Update it in that store, or remove it and install it here.

### Engine data

![Engine data](fastlane/metadata/android/en-US/images/phoneScreenshots/7-engine-data.png)

With an ELM327 plug in the car's OBD-II socket, Car Home shows engine temperature, battery voltage, engine speed, load, fuel use, speed and fault codes. It warns you when the engine is too hot or the battery is low or not charging.

1. Get an ELM327 plug with Wi-Fi or classic Bluetooth. Bluetooth LE plugs, often sold for iPhone, don't work.
2. Plug it into the OBD-II socket, usually under the steering wheel, and turn on the ignition.
3. Pair it in Android's Bluetooth settings, or join its Wi-Fi.
4. In Car Home's Settings, open **Engine data** and choose the plug.

After that, tap the car on the home screen to open the page. Tap a fault code to see what it means, what often causes it and whether you can drive on. About 200 standard codes are explained, plus those that name a cylinder. Codes made up by the car's maker are not. A code tells what the car noticed, not which part is broken, so have it checked before you buy parts.

Car Home only reads. It never clears fault codes or changes anything in the car. Many small petrol cars don't report their fuel use. You can then choose your engine size, and Car Home estimates it.

This is new, and I have tested it only with a simulated Wi-Fi plug, not in a real car. Some displays don't let apps use their Bluetooth, and then only a Wi-Fi plug can work. While the display is on the plug's Wi-Fi, it can't use another Wi-Fi network for internet.

### If something doesn't work

- **"App blocked to protect your device":** that is Google Play Protect. In India and some other countries it blocks apps from outside the Play Store that can ask for notification access. Car Home can, to show song names. It doesn't read your notifications, and you can check that in this code.
- **"There was a problem parsing the package":** the download was probably cut off. Delete the file and download it again. Car Home needs Android 5.0, and Fuel Log needs 7.0.
- **Something doesn't work:** open All apps, Settings, **Diagnostics**. It names what it finds wrong, and most lines open the right setting. Still stuck? [Open an issue](https://github.com/mrtanmaypandey/car-home/issues) with a photo of that page. It leaves out your position, saved places and network names.
- **The welcome voice doesn't play:** Car Home must open when the display starts. In Settings, **Home screen** or **Open at every start** must say On. If you hear only the end of it, choose a longer wait on the **Welcome voice** page.
- **"Song names" can't be switched on (Android 13 or newer):** open the display's Settings, then Apps, Car Home, the three-dot menu, and **Allow restricted settings**. Then try again.
- **The display has no page for notification access:** on Android 8.1 or newer, connect a computer with adb and run
  `adb shell cmd notification allow_listener carhome.launcher/app.carhome.launcher.MediaAccess`
- **The old home screen keeps coming back:** in Car Home's Settings, switch on **Open at every start**. Or make Car Home the home screen for good: some displays hide that choice. Try Settings, Apps, Default apps, Home app. With adb:
  `adb shell cmd package set-home-activity carhome.launcher/app.carhome.launcher.HomeActivity`
- **Fuel figures don't show:** get Fuel Log from [its own project](https://github.com/mrtanmaypandey/fuel-log). It needs Android 7.0 or newer. Car Home can't read a copy from anywhere else.
- **Mute doesn't stop the FM radio or AUX:** on many displays those don't go through Android, so an app can't mute them. Android Auto also keeps playing on displays that don't let apps change the volume.
- **The play sign is wrong during Android Auto:** in Open Headunit's settings, switch on **AA now playing on media session**. It also brings song names.
- **Go back to the old home screen:** uninstall Car Home.
- **Something else:** open an [issue](https://github.com/mrtanmaypandey/car-home/issues) with your display's Android version and screen size.

## Privacy

To get the weather, Car Home sends your position to Open-Meteo, rounded to about 1 km. Everything else stays on the display. Pictures and sounds you choose never leave it. It contacts GitHub only when you tap **Update** or **Install**, or open the **Recommended apps** page. See [PRIVACY.md](PRIVACY.md).

## Build it yourself

You need the Android SDK (platform 36) and JDK 21.

- `./build.sh` makes a test version without Gradle, and `./gradlew assembleRelease` an unsigned release.
- `./test.sh` checks the rules.
- `./preview.sh` draws the screen at 15 display sizes without a device.

To show figures from Fuel Log in your own build, sign both apps with the same key.

## Credits

Weather and air quality data by [Open-Meteo.com](https://open-meteo.com/), licence CC BY 4.0.

[Open Headunit](https://github.com/andreknieriem/open-headunit) by André Rinas, licence AGPL-3.0, shows Android Auto. It is a separate app, and Car Home contains none of its code. Android Auto is a trademark of Google LLC. Car Home and Open Headunit are not made, approved or supported by Google.

Speed and distance come from GPS and fuel figures are estimates. Trust your car's own instruments, and don't use the display while driving.

## ☕ Support the Developer

I make Car Home on my own and give it away for free. If it made your drive better, you can donate any amount. All of it goes into two things:

- **Car Home on the Play Store.** Google charges a one-time $25 for a developer account. I also have to make a separate version, because Google doesn't allow the app's own update and install buttons there.
- **A Claude subscription.** Claude is the AI assistant I build Car Home with. With it, I can do months of work in hours, so fixes and new features reach your display sooner.

The app stays free and complete whether you donate or not.

<a href="https://carhome.bytanmay.com/#donate"><img src="docs/button-donate.png" height="56" alt="Donate with UPI"></a>

The button opens my UPI ID and its QR code on the Car Home website.

## Licence

You can read this code, and use the official app for free, at work too. You can't sell Car Home, publish a copy of it, or make your own version from the code. The exact terms are in [LICENSE](LICENSE): PolyForm Strict 1.0.0, plus a permission to use the official app anywhere.

Versions up to 1.3.0 were released under the MIT licence and stay under it.

To suggest a change or report a problem, please open an [issue](https://github.com/mrtanmaypandey/car-home/issues).
