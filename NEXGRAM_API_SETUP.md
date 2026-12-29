# NEXGRAM Telegram API credentials

NEXGRAM is a third-party Telegram client and must use its own Telegram API application credentials. The official Telegram Android `APP_ID=4` credentials must not be reused by this fork.

1. Sign in to https://my.telegram.org using the phone number for the developer account.
2. Open **API development tools** and create an application for NEXGRAM.
3. In the GitHub repository, open **Settings → Secrets and variables → Actions → New repository secret**.
4. Add:
   - `NEXGRAM_API_ID`: the numeric API ID from the app you created.
   - `NEXGRAM_API_HASH`: the API hash from the same app.
5. Keep the API hash private. Do not paste it into chat, issues, commits, or public workflow logs.
6. Re-run the **NEXGRAM Android APK** workflow on `nexgram-dev`.

The Gradle build injects these values into the app at build time. If either secret is missing or malformed, CI stops before building an APK rather than publishing a client that cannot authenticate.

The normal Telegram phone-number, login-code, and two-step-verification flow remains implemented by Telegram's existing `LoginActivity`; this configuration supplies the app identity required to use Telegram's API.
