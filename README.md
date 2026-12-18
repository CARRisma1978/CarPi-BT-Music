# CarPi BT Music

Bluetooth music from the phone to the CarPi car stereo (Raspberry Pi 4, KonstaKANG LineageOS 24).
A companion to [CarPi](https://github.com/CARRisma1978/CarPi) and
[CarPi Radio](https://github.com/CARRisma1978/CarPi-Radio).

![CarPi BT Music: phone in the top bar, spectrum analyser on the left, track and controls on the right](docs/carpi-bt-music.png)

The Pi receives the music as an A2DP sink and gets track info and controls as an AVRCP controller.
Both are built into Android's Bluetooth app on this LineageOS build
(`bluetooth.profile.a2dp.sink.enabled` and `bluetooth.profile.avrcp.controller.enabled` are on).
This app shows them: the connected phone, title, artist, album and progress, with previous,
play/pause and next.

## Features

| Item | Detail |
|---|---|
| Layout | Connected phone in a top bar; spectrum analyser on the left; track, progress and controls on the right |
| Spectrum analyser | 24 bands, 50 Hz–16 kHz, of what is playing. **Tap** to switch style (classic bars, LED segments, mirrored, smooth line); **long-press** for a colour picker (nine colours). Album art joins the cycle if the phone sends any (a Pixel 9 Pro doesn't) |
| Audio focus | Poweramp, CarPi Radio and the phone's music pause for each other (handled by Android's Bluetooth app) |
| Steering wheel | Media keys from [CarPi](https://github.com/CARRisma1978/CarPi)'s steering-wheel controls play/pause and skip on the phone when it is the active player |
| Titles | Shown as the phone's player sends them; a file extension at the end (`.mp3`, `.m4a` …) is hidden, as some players send the file name |
| Volume | The phone's volume controls the Pi's (Bluetooth absolute volume) |
| Connecting | Done from the phone (Bluetooth settings → the Pi → Media audio): Android doesn't let an app connect or disconnect Bluetooth music |
| About | ⓘ in the top bar |

## Setting up

| Step | Detail |
|---|---|
| Install | Download `CarPi-BT-Music-….apk` from the [Releases](https://github.com/CARRisma1978/CarPi-BT-Music/releases/latest) page and install it on the Pi. New builds install over old ones |
| Pair | Pair the phone with the Pi |
| Phone | Bluetooth → the Pi → **Media audio** on, **Phone calls off** (the Pi has no hands-free role; with it on the phone says "Problem connecting") |
| Permissions | "Nearby devices" and microphone, asked for on first start (the analyser reads what is playing, not the mic). No root needed |
| Wi-Fi | Use **5 GHz** Wi-Fi on the Pi: 2.4 GHz shares the Pi 4's radio chip with Bluetooth and causes short gaps in the music. On a phone hotspot, choose a band setting that includes 5 GHz |

## Building from source

Every push builds an APK with GitHub Actions (`.github/workflows/build.yml`). To build
locally you need JDK 17 and the Android SDK (34):

```
gradle assembleDebug
```

The APK is signed with the same fixed key as CarPi, kept in the repository
(`app/carpi-debug.keystore`), so every build installs over the previous one.

## Licence

CarPi BT Music is free software under the **GNU General Public License v3.0** (see `LICENSE`).
It comes with ABSOLUTELY NO WARRANTY.

## Thank you

| Code | Used for |
|---|---|
| Material Design icons by Google (Apache-2.0) | The player buttons |
