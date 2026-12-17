# CarPi BT Music

Bluetooth music from the phone to the CarPi car stereo (Raspberry Pi 4, KonstaKANG LineageOS 24, rooted).
A companion to [CarPi](https://github.com/CARRisma1978/CarPi).

The Pi receives the music as an A2DP sink and gets track info and controls as an AVRCP controller.
Both are built into Android's Bluetooth app on this LineageOS build
(`bluetooth.profile.a2dp.sink.enabled` and `bluetooth.profile.avrcp.controller.enabled` are on).
This app shows the connected phone, title, artist and progress, with a spectrum analyser (four styles, tap to switch; album art joins the cycle if the phone sends any), with previous,
play/pause and next.

| Item | Detail |
|---|---|
| Layout | A: album art on the left, track and controls on the right, phone in a top bar |
| Phone set-up | Pair with the Pi, then on the phone: Bluetooth → Raspberry Pi 4 → Media audio on, Phone calls **off** (the Pi has no hands-free role; with it on the phone says "Problem connecting") |
| Volume | The phone's volume controls the Pi's (Bluetooth absolute volume) |
| Wi-Fi | Use 5 GHz Wi-Fi on the Pi: 2.4 GHz shares the Pi 4's radio chip and causes short gaps |
| Permissions | "Nearby devices" and microphone (the analyser reads what is playing, not the mic), asked for on first start; no root |
| Signing | The same fixed debug key as CarPi, so updates install over each other |
