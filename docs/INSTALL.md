# Installing and running the app

Where the build the testers try comes from, how to build the APK yourself, and how the app finds its Diet App server.
[running-locally.md](running-locally.md) covers the whole local loop with a backend of your own.

## Install

There is no release yet. The build the testers try, **Diet App Edge**, is on the project's
[Pages](https://whiteravens20.github.io/diet-app-android/) with the steps to install it: an
application of its own, which installs beside a later release, and each edge build over the
one before. Otherwise the APK is built from source. You need Android Studio, or the Android
SDK with JDK 17 or newer, and a device or emulator with Android 10 (API 29) or newer.

```bash
git clone https://github.com/whiteravens20/diet-app-android
cd diet-app-android
./gradlew assembleDebug            # -> app/build/outputs/apk/debug/app-debug.apk
```

Without a local toolchain, run the **Build debug APK** workflow in your fork and download the
`diet-app-debug-apk` artifact.

## Run

The app needs a running [Diet App](https://github.com/whiteravens20/diet-app) backend.
A debug build's address is `http://10.0.2.2:4000/api/` by default, which is the host
machine as the Android emulator sees it; a release build starts with none and asks for one
on its first screen. For a phone on your network, set another one at build time:

```bash
./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.20:4000/api/
```

or change it in the app, with the **Server** button on the sign-in screen or under
More → Account settings. You type the server's address alone, such as `diet.example.org`: the app talks
HTTPS to it, finds its API under it, leaves out whatever follows the address in something pasted from a
browser, refuses an address with a user name or a password in it, and asks the server at once whether a Diet App API
answers there; one where none does is named, and kept only if you save it anyway.
Changing the server signs you out and clears the offline cache.

A debug build accepts a plain `http://` address, which a backend on your own network
usually has. A release build accepts HTTPS only, and trusts a certificate from an authority
you installed on the phone as well as the usual public ones. On Android 17 and later a
server on your own network also needs the permission for nearby devices, which the app asks
for before it talks to the server.

[docs/running-locally.md](running-locally.md) covers the whole local loop: starting
the backend, installing on a physical device and what the emulator needs.
