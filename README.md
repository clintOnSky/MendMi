<img src="docs/icon.svg" width="96" alt="MendMi icon: a smiling phone with a plaster">

# MendMi

Small fixes for annoying problems on Xiaomi, Redmi and POCO phones.

**First fix: answer WhatsApp calls from your earbuds.** On some of these phones, double tapping your earbuds works for normal calls, but on a WhatsApp call it hangs up or does nothing. MendMi makes it answer.

**[Download the latest version](../../releases/latest)** · [Report a problem or ask for a fix](../../issues/new/choose)

## What it does

- Answer or decline WhatsApp calls from your earbuds
- Hang up from your earbuds (optional)
- Answer from your smartwatch, with the caller's name and app (optional)
- Works if you put your earbuds in while the phone is already ringing

It is built to work with other calling apps too, but only WhatsApp has been tested.

MendMi never answers a call by itself. It has no ads and no internet access, so nothing leaves your phone.

## What you need

- A Xiaomi, Redmi or POCO phone with **Android 14 or newer**
- Bluetooth earbuds that can answer normal calls

So far it has only been tested on a POCO X6 5G (Android 16, HyperOS 3) with EDIFIER X5 Pro earbuds and a Redmi Watch 5 Active. If you try it on something else, please [say how it went](../../issues/new/choose).

## Install

1. Open the download page on your phone and tap **MendMi.apk**.
2. If your phone asks, allow your browser to install apps.
3. Open MendMi and follow the steps. It explains each permission as it asks.
4. Tap **Start test ring**, then double tap your earbuds.

**Is a permission greyed out?** Android does this to apps from outside the Play Store. Open **Settings > Apps > Manage apps > MendMi**, tap the three dots at the top, then **Allow restricted settings**. If you don't see it, try to turn on the permission once first.

**Did your phone block the install?** Google Play Protect blocks some downloaded apps that can read notifications, in some countries. MendMi needs that access to notice a call. Please don't turn off your phone's protection for an app you aren't sure about.

## Why it needs these permissions

| Permission | Why |
|---|---|
| Notification access | To notice an incoming call and press its Answer button |
| Phone | To stay out of the way of normal calls |
| Display over other apps | To open the call when you answer |
| No battery limits, Autostart | So your phone doesn't close MendMi between calls |
| Contacts (only with a smartwatch) | To show the caller on your watch, using one contact MendMi adds. It doesn't change your other contacts |

## Known limits

- A smartwatch may list a call as missed after you answer it. Phones have no way to tell the watch without WhatsApp dropping the call.
- **Don't call back a MendMi entry on your watch.** It uses a stand-in number, and your phone would really dial it.
- "Hang up from my earbuds" works by timing, so it could end a call by mistake. It is off unless you turn it on.
- MendMi can't fix Bluetooth dropouts, battery drain or screen problems. Those need an update from Xiaomi.

## Build it yourself

You need a Mac with Android Studio, Android build tools 37.0.0 and platform 37.0. Then run `./build.sh`. It signs the app with a new key of its own, so uninstall the downloaded version before installing yours.

## Help improve it

MendMi is open source, and help is welcome. Start with the [contributing guide](CONTRIBUTING.md).

## Licence

MendMi is free software under the [GNU General Public License, version 3](LICENSE). You can use, change and share it. If you release your own version, you must share its code under the same licence.

Copyright © 2026 clintOnSky. It comes with no warranty.

The files in `libs/` and the icons inside the app are from Google and JetBrains, under the [Apache License 2.0](licenses/APACHE-2.0.txt).

MendMi is an independent app. It is not made by, or connected to, Xiaomi or WhatsApp.
