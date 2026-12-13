# NetPulse

Turn an Android phone into a desk clock with a Bengali date display and a live network meter. See the time from across your desk and check your hotspot usage without switching windows on your computer.

[বাংলা নির্দেশিকা](README.bn.md) · [Download the v1.1 test build](https://github.com/rhythmkhan/NetPulse/releases/tag/v1.1) · [Portrait view](docs/portrait.png)

![NetPulse showing a large clock with seconds, Bengali weekday and date, live network traffic and battery status](docs/landscape.png)

## Get started

1. Use **Android 12 or later**. Automatic detection of hotspot and USB sharing requires **Android 16 or later**.
2. Download `NetPulse-v1.1-debug.apk` and its SHA-256 checksum from the [v1.1 pre-release](https://github.com/rhythmkhan/NetPulse/releases/tag/v1.1). This is a debuggable build for testing. You can also [build it locally](#build).
3. Open NetPulse and leave it visible. Tap the dashboard to reveal the controls. They hide after about six seconds.
4. Choose **Rotate** for a desk stand and **Dim** for a darker room. **Close** returns the phone to normal screen behavior.

### Power settings in the 1.2 source build

Dim defaults to Eco. Select **Options → Dim brightness → switch to standard** for the previous brightness. Tap **Bright** for normal viewing. This adjusts only the dashboard. It does not control USB current, battery charging, hotspot or tethering.

The clock and meter share one update per second. NetPulse saves totals approximately every 30 seconds, at a session or date change and when the dashboard stops. A sudden shutdown can lose the most recent unsaved readings. Battery balance depends on the power source, screen, radio signal and shared traffic. The linked 1.1 test build predates these changes.

## Dashboard

| Display | What it shows |
| --- | --- |
| Clock | Hours, minutes, seconds and a minute progress track. Follows the phone's time zone and 12/24-hour preference. |
| Date | Weekday, day, month and year in Bengali by default. Choose **Options → Date in English** to switch. |
| Network | Download and upload in Mbps or MB/s, with a graph of the last 60 samples. Minimal mode hides the graph. |
| Usage | Session time, today's data, peak and average download, recent sessions and rolling 7- and 30-day totals. |
| Battery | Charge percentage, external power indicator and temperature. Dim changes only this window. |

**Options → Daily data budget** sets a visual warning at 80% and 100% of your daily limit. Enter 0 to disable it. **Start new session** resets the session while keeping today's total.

## How the meter works

NetPulse reads Android traffic counters about once a second and averages up to ten samples. It shows current traffic without downloading test files.

- Sessions start at the first sample, a detected network or sharing change, or a manual reset. The app cannot reconstruct usage from before monitoring began.
- Mobile totals can include the phone and all connected clients. Android may delay or omit tethered traffic, especially with hardware offload. Use your carrier's records for billing.
- Closing the app stops live sampling. Changes while closed may be missed. Data units are decimal, so 1 GB equals 1,000 MB.

## Privacy and screen behavior

The manifest requests only `ACCESS_NETWORK_STATE`. Settings and usage history stay on the device. There is no account, analytics, cloud sync or background monitoring service.

The dashboard can appear over the lock screen. People nearby can see the time, battery and usage totals. Unlock the phone to open Options. Keeping an LCD awake uses power even with a dark background.

## Build

Use JDK 17, Android SDK Platform 36, Build Tools 36.0.0 and the included Gradle 9.3.1 wrapper. Set `ANDROID_HOME` to the SDK directory and run from the repository root.

| Platform | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat assembleDebug` |
| macOS / Linux | `./gradlew assembleDebug` |

The APK is written to `build/outputs/apk/debug/NetPulse-debug.apk`. Install on an authorized test device with `adb install -r build/outputs/apk/debug/NetPulse-debug.apk`. Android requires matching signing keys for an in-place update. A local build normally has a different debug signature from the published APK.

## Source guide

- [Main.kt](src/main/java/com/netpulse/desk/Main.kt) handles the activity, network callbacks, power and controls.
- [Panel.kt](src/main/java/com/netpulse/desk/Panel.kt) draws the clock, date, moving graph and responsive layouts.
- [Meter.kt](src/main/java/com/netpulse/desk/Meter.kt) calculates throughput and stores session and daily totals.

[Release notes](CHANGELOG.md) · [Device test checklist](docs/TESTING.md) · [Report an issue](https://github.com/rhythmkhan/NetPulse/issues)
