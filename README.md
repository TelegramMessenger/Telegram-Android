## Unofficial Telegram for Kids

`telegramforkids` is a fork of [Telegram for Android](https://github.com/DrKLO/Telegram). It uses the Telegram API and is part of the Telegram ecosystem. The Android application ID is `org.telegramforkids.messenger`.

The source is distributed under the existing [GNU GPL license](LICENSE).

## Creating your Telegram Application

We welcome all developers to use our API and source code to create applications on our platform.
There are several things we require from **all developers** for the moment.

1. [**Obtain your own api_id**](https://core.telegram.org/api/obtaining_api_id) for your application.
2. Follow the [Telegram API Terms of Service](https://core.telegram.org/api/terms) for third-party app naming and disclosure.
3. Kindly **do not** use our standard logo (white paper plane in a blue circle) as your app's logo.
3. Please study our [**security guidelines**](https://core.telegram.org/mtproto/security_guidelines) and take good care of your users' data and privacy.
4. Please remember to publish **your** code too in order to comply with the licences.

### API, Protocol documentation

Telegram API manuals: https://core.telegram.org/api

MTproto protocol manuals: https://core.telegram.org/mtproto

### Compilation Guide

You will require Android Studio 2025.1.4, Android NDK 27.2.12479018 and Android SDK 36.

1. Clone this repository with its submodules.

   ```bash
   git clone --recursive --shallow-submodules https://github.com/jamol91/telegramforkids.git
   cd telegramforkids
   ```

   For an existing checkout, run `git submodule update --init --recursive --depth=1`.

2. Obtain your application's Telegram API credentials and export `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` in the shell or build environment. The ID must be a positive 32-bit integer and the hash must be 32 hexadecimal characters. Gradle validates their format before running build tasks. Telegram validates the credential pair when the app connects. [Obtain Telegram API credentials](https://core.telegram.org/api/obtaining_api_id)

3. Build the standalone variant from that environment.

   ```bash
   ./gradlew --no-configuration-cache :TMessagesProj_AppStandalone:assembleAfatStandalone
   ```

   For builds run from Android Studio, launch it from the same environment. When running the supplied Docker image, forward the variables with `--env TELEGRAM_API_ID --env TELEGRAM_API_HASH`.

The manual **Build baseline standalone APK** GitHub Actions workflow reads the same variables from repository secrets. Keep their values out of source control and logs. The API credentials are compiled into the app and can be extracted from generated build files and APKs. The build uses the checked-in test signing key.

### Sign-in and notifications

The app requires no Firebase project or `google-services.json`. Use Telegram's standard sign-in, the verification methods Telegram offers to this client, and your two-step verification password when prompted. Google Sign-In, SafetyNet, passkeys, Firebase phone verification, and SMS autofill tied to upstream app signatures are disabled. You can enter verification codes manually.

Telegram's native background connection and foreground synchronization remain enabled. Without Google or Huawei push delivery, Android may delay background message notifications and incoming calls or prevent them from arriving while the app is closed. Open the app to synchronize messages with Telegram. Embedded Google and Huawei maps are unavailable because they require provider credentials.

### Localization

We moved all translations to https://translations.telegram.org/en/android/. Please use it.
