# Helping with MendMi

You don't need to write code to help. Testing on a different phone or pair of earbuds and [saying how it went](../../issues/new/choose) is just as useful, because MendMi has only been tested on one phone so far.

## Changing the code

1. For anything bigger than a small fix, [open a request](../../issues/new/choose) first so we can agree on it before you spend time on it.
2. Fork the project and make your change.
3. Run `./build.sh fast` while you work. It also runs the tests. Run `./build.sh` before you finish, because that's the smaller version people download.
4. Try it on a real phone. For anything that touches calls, make a real WhatsApp call.
5. Open a pull request. Say what you changed, and which phone, HyperOS version and earbuds you tested with.

The build script is written for a Mac with Android Studio. Help making it work on Linux or Windows is welcome.

## Rules the app must keep

- Never answer a call by itself.
- No ads, no tracking and no internet permission.
- Never silence the phone or change its ringtone.
- Don't write caller names or numbers to the troubleshooting log.
- Never make MendMi's own call active. WhatsApp puts its call on hold or drops it. The comment in `Bridge.answered` explains why.
- Only promise fixes that an app can really make.

## Where things are

| File | What it does |
|---|---|
| `CallWatcher` | Notices calls from notifications |
| `Bridge`, `BridgeService`, `BridgeConnection` | Make the earbuds ring and pass on the answer |
| `Buttons` | Finds the call's Answer, Decline and Hang up buttons |
| `HangUp` | Hanging up from the earbuds |
| `CallerCard`, `Labels` | The caller's name on a smartwatch |
| `HomeActivity`, `CallsActivity`, `Ui` | The screens |

By contributing, you agree to share your work under the same licence as MendMi, [GPL-3.0](LICENSE).
