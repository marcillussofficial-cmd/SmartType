# SmartType

Version 1.3 · Developed by Exofy LLC

SmartType is a real Android keyboard (an input method), not a web page. Once installed, you turn it on in Android and it types into any app.

## Install

1. Push this folder to a GitHub repository (branch `main`).
2. The workflow in `.github/workflows/build.yml` builds `SmartType-v1.3.apk` on every push. Download it from the run's **Artifacts** section (unzip it to get the APK).
3. Install the APK on your phone (allow "install unknown apps" if asked).
4. Open **SmartType**, then:
   - **Step 1**: Open keyboard settings and switch SmartType on.
   - **Step 2**: Choose keyboard and pick SmartType.
5. Tap the "Try it" box, or any text field in any app.

The APK is signed with the key in `app/smarttype.keystore`, so new builds install over old ones.

## Features

- Letters, numbers and symbols layers, shift and caps lock (double-tap shift)
- Delete key with press-and-hold repeat
- Auto-capitalize, double-space period, key preview, vibrate on key press, text size
- Dark, White or follow-the-phone theme
- Return key shows the field's action (go, search, send, next, done)
- Number pad layout for number and phone fields; no auto-capitals in password, email and web address fields

## Change the version

Update `versionName` and `versionCode` in `app/build.gradle`, and `APP_VERSION` in `build.yml`.
