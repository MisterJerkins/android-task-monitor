# Task Monitor

Task manager for Android, like the one in Windows, just with fewer features. It shows what is running and what eats your CPU, memory and disk, and lets you stop it.

Android doesn't let an app see other apps' processes, so you need root or [Shizuku](https://github.com/RikkaApps/Shizuku). Root can do everything, Shizuku most of it. Without them you still get memory, network and battery charts, app history (once you allow usage access) and the list of startup apps.

![Task Monitor](assets/overview.png)

## What it can do

- **Processes.** Apps, background and system, with CPU, memory and disk. Search, sorting, and a pause button so the list stops jumping.
- **Stopping things.** Stop an app, end one process or its whole tree, pause it, change its priority. It asks before stopping or pausing a part of the system and warns you if the phone would restart.
- **Performance.** Live charts for CPU, memory, disk, network, GPU and battery. With root or Shizuku you can touch the CPU, memory or disk chart and see who was busy at that moment.
- **History.** Screen time and traffic per app for today, 7 days or about a month.
- **Startup.** Apps that start together with the phone. You can turn them off, and one button turns on again everything you turned off here.
- **Look.** Material You (Android 12 and newer) or your own color, dark and black themes, phones, tablets and foldables. English and Russian.

## What needs what

| | Nothing | Shizuku | Root |
|---|:---:|:---:|:---:|
| Other apps' processes | – | yes | yes |
| Stop an app | – | yes | yes |
| End a process or tree, pause, priority | – | – | yes |
| Limit an app in the background | – | yes | yes |
| CPU load | core clocks only | yes | yes |
| Disk usage | – | per app, not on every phone | per process |
| Memory, network, battery | yes | yes | yes |
| Turn off autostart | – | no, only limits background work, messages may come late | yes |
| History | with usage access | with usage access, one tap | with usage access, one tap |

## What it can't do

- It doesn't watch anything in the background. Leave the app and it stops reading, so no floating window and no notification with numbers.
- No live network usage per process, Android doesn't share it.
- GPU load and CPU and GPU temperatures depend on the chip, and most phones show them only with root or Shizuku. If a number is missing, the app says so or leaves it out. An estimate is marked "about".
- No RAM booster, those don't help anyway.

This is the first version. So far it has only run on an emulator, not on a real phone and not with the real Shizuku app. If something looks wrong on yours, open an issue and tell me the model and Android version.

## Screenshots

| Process | Memory | Disk | Battery |
|:---:|:---:|:---:|:---:|
| <img src="assets/process.png" alt="Process" width="180"> | <img src="assets/memory.png" alt="Memory" width="180"> | <img src="assets/disk.png" alt="Disk" width="180"> | <img src="assets/battery.png" alt="Battery" width="180"> |
| **Traffic** | **Startup** | **Warning** | **Look** |
| <img src="assets/traffic.png" alt="Traffic" width="180"> | <img src="assets/startup.png" alt="Startup" width="180"> | <img src="assets/warning.png" alt="Warning" width="180"> | <img src="assets/look.png" alt="Look" width="180"> |

## Install

Get the APK from [Releases](https://github.com/MisterJerkins/android-task-monitor/releases). Android 8.0 or newer.

For root or Shizuku, open Settings → Root and Shizuku and turn on the one you have. The app has no internet permission.

A few things to know:

- Shizuku has to be started again after every reboot. Version 13.6.0 and older can't give access on Android 17, so use root there or wait for an update.
- On Android 15 and newer you may have to choose "Allow restricted settings" on the app's page in Android settings before it can read the history.
- On Android 8 the history counts only Wi-Fi traffic.
- Before you uninstall the app, turn everything back on in Startup and lift the background limits you set. Otherwise they stay.

## Build

You need JDK 21 and Android SDK 37. The path to the SDK goes into `ANDROID_HOME` or `local.properties`.

```bash
git clone --recurse-submodules https://github.com/MisterJerkins/android-task-monitor.git
cd android-task-monitor
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
```

The folder `base` is a submodule with the design and the build setup that my apps share, so the ZIP from the green button is not enough.

`./gradlew ktlint` checks the code style. `:app:assembleRelease` signs with the debug key unless `local.properties` has `signing.file`, `signing.alias` and `signing.password`.

## Other apps

- [File Manager](https://github.com/MisterJerkins/android-file-manager), a two-panel file manager like MT Manager
- [Device Info](https://github.com/MisterJerkins/android-device-info), hardware and system info like AIDA64

## License

[GPL-3.0](LICENSE). The libraries it uses are listed in the app under Settings → About.
